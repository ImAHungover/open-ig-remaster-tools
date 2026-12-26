import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

import hu.openig.core.Location;
import hu.openig.model.Building;
import hu.openig.model.GroundwarGun;
import hu.openig.model.GroundwarObject;
import hu.openig.model.GroundwarRocket;
import hu.openig.model.GroundwarUnit;
import hu.openig.model.GroundwarUnitType;
import hu.openig.model.SoundType;
import hu.openig.screen.items.GroundWar;

import java.awt.Point;
import java.io.File;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Vehicles, guns, rockets and mines: their pictures, sounds and orders. The rules are in GroundWar, the explosions in Effects. */
class Battle implements GroundWar.Show {
    static final int WIDTH = 4096, HEIGHT = 2048;
    /** The screen direction of each of the 16 pictures, in radians. */
    static final double[] ANGLES = java.util.Arrays.stream(GroundwarObject.computeAngles(16)).map(a -> a * 2 * Math.PI).toArray();
    static final float[] GREEN = { .35f, 1, .45f }, BLUE = { .4f, .7f, 1 };
    /** Seconds that a wreck burns, and until it is gone. */
    static final float BURNS = 13, GONE = 16;

    /** A shell or beam on its way. As in the old game it never misses; it only takes a moment to arrive. */
    static class Shell {
        float x0, y0, up0, x1, y1, up1, age, time, arc;
        /** The building that is hit, or null. */
        Building building;
        int slot;
        /** Seen, but does nothing: the beam of a paralizer. */
        boolean beam;
        float size;
    }

    /** What is left of a vehicle. */
    static class Wreck {
        GroundwarUnit unit;
        TextureRegion image;
        double x, y;
        float age;
    }

    final ColonyTest view;
    final List<Shell> shells = new ArrayList<>();
    final List<Wreck> wrecks = new ArrayList<>();
    /** The list of armies that can attack, while it is open. */
    List<Colony.Army> choice;
    /** 1 in a battle and just after it; the fires go out with it. */
    float embers;
    boolean mute;
    private boolean fought;
    private float trail;

    private FrameBuffer atlas;
    final Map<String, TextureRegion> sheets = new HashMap<>();
    private final Map<String, TextureRegion[]> turns = new HashMap<>();

    Battle(ColonyTest view) {
        this.view = view;
    }

    GroundWar war() {
        return view.colony.war;
    }

    /** For another colony. */
    void reset() {
        shells.clear();
        wrecks.clear();
        choice = null;
        embers = 0;
        fought = false;
        load();
    }

    // ---- pictures ----

    /** The texture of the vehicles; the star map borrows it, because then no vehicle is seen. Whoever does must clear sheets. */
    FrameBuffer atlas() {
        if (atlas == null) {
            atlas = ColonyTest.atlas(WIDTH, HEIGHT);
        }
        return atlas;
    }

    /** Puts the vehicles and guns that are here now into their own texture, made when it is needed for the first time. */
    void load() {
        Map<String, File> files = new HashMap<>();
        for (GroundwarUnit u : war().units()) {
            add(files, GroundWar.picture(u).sheet);
        }
        if (files.isEmpty()) {
            return;
        }
        for (GroundwarGun g : war().guns()) {
            add(files, GroundWar.picture(g).sheet);
        }
        add(files, "unit_mine");
        add(files, "unit_rocket_matrix");
        if (sheets.keySet().containsAll(files.keySet())) {
            return;
        }
        sheets.clear();
        turns.clear();
        Map<String, int[]> places = new HashMap<>();
        ColonyTest.arrange(files, places, WIDTH, HEIGHT);
        view.paint(atlas(), files, places, sheets);
        sheets.forEach((name, r) -> {
            TextureRegion[] all = new TextureRegion[16];
            float w = (r.getU2() - r.getU()) / 8;
            float h = (r.getV2() - r.getV()) / 2;
            for (int i = 0; i < all.length; i++) {
                float u = r.getU() + i % 8 * w;
                float v = r.getV() + i / 8 * h;
                all[i] = new TextureRegion(r.getTexture(), u, v, u + w, v + h);
                all[i].flip(false, true);
            }
            turns.put(name, all);
        });
        sheets.get("unit_mine").flip(false, true);
    }

    static void add(Map<String, File> files, String sheet) {
        files.put(sheet, new File("details/" + sheet + ".png"));
    }

    TextureRegion image(GroundwarObject o) {
        GroundWar.Cell c = GroundWar.picture(o);
        return turns.get(c.sheet)[c.column];
    }

    static double angle(GroundwarObject o) {
        return ANGLES[GroundWar.picture(o).column];
    }

    // ---- places in the dots of 1996 ----

    float x(GroundwarUnit u) {
        return ColonyTest.px(war().x(u), war().y(u)) + 28;
    }

    float y(GroundwarUnit u) {
        return ColonyTest.py(war().x(u), war().y(u)) + 14;
    }

    static float x(GroundwarGun g) {
        return ColonyTest.px(g.rx, g.ry) - 18 + g.model.px + 45;
    }

    static float y(GroundwarGun g) {
        return ColonyTest.py(g.rx, g.ry) - 13 + g.model.py + 25;
    }

    // ---- what the rules report ----

    @Override
    public void fired(GroundwarUnit u) {
        double a = angle(u);
        float c = (float) Math.cos(a);
        float s = (float) Math.sin(a);
        float x = x(u);
        float y = y(u);
        int slot = view.slot(u.x, u.y);
        GroundwarUnitType type = u.model.type;
        if (type == GroundwarUnitType.MINELAYER) {
            view.effects.smoke(slot, x, y + 8, 0, 10, 1.2f, 0, .5f);
        } else if (type == GroundwarUnitType.ROCKET_JAMMER && u.attackUnit == null && u.attackBuilding == null) {
            view.effects.pulse(x, y, BLUE);
        } else if (type == GroundwarUnitType.ROCKET_SLED) {
            for (int i = 0; i < 4; i++) {
                view.effects.smoke(slot, x - c * 14, y - s * 10, 6, 11, 1.6f, i * .06f, .55f);
            }
            view.effects.light(x, y, 60, .9f, .3f);
        } else {
            boolean beam = type == GroundwarUnitType.PARALIZER;
            Shell k = shell(u.attackUnit, u.attackBuilding, x + c * 25, y + s * 17, 8);
            k.beam = beam;
            k.arc = type == GroundwarUnitType.ARTILLERY ? 90 : 0;
            k.time = type == GroundwarUnitType.ARTILLERY ? .5f : beam ? .8f : k.time;
            k.size = type == GroundwarUnitType.ARTILLERY ? 1.7f : 1;
            if (!beam) {
                view.effects.muzzle(slot, x + c * 25, y + s * 17, 8, c, s, k.size);
            }
        }
    }

    @Override
    public void fired(GroundwarGun g) {
        double a = angle(g);
        float c = (float) Math.cos(a);
        float s = (float) Math.sin(a);
        shell(g.attack, null, x(g) + c * 26, y(g) - 3 + s * 20, 0).size = 1.2f;
        int n = view.colony.houses.indexOf(g.building);
        if (n >= 0) {
            view.effects.muzzle(view.after(n), x(g) + c * 26, y(g) - 3 + s * 20, 0, c, s, 1.2f);
        }
    }

    private Shell shell(GroundwarUnit u, Building b, float x, float y, float up) {
        Shell k = new Shell();
        k.x0 = x;
        k.y0 = y;
        k.up0 = up;
        k.time = .3f; // the old rules count the damage then
        k.size = 1;
        if (u != null) {
            k.x1 = x(u);
            k.y1 = y(u);
            k.up1 = 6;
            k.slot = view.slot(u.x, u.y);
        } else if (b != null && view.colony.houses.contains(b)) {
            k.building = b;
            int n = view.colony.houses.indexOf(b);
            ColonyTest.Block h = view.houses[n];
            float[] p = h.solid.get(MathUtils.random(h.solid.size() - 1));
            k.x1 = h.x + p[0] * h.w;
            k.y1 = h.corners[7];
            k.up1 = k.y1 - h.y - p[1] * h.h;
            k.slot = view.after(n);
        } else {
            k.beam = true; // the target has just gone
            k.x1 = x;
            k.y1 = y;
        }
        shells.add(k);
        return k;
    }

    @Override
    public void died(GroundwarUnit u) {
        if (wrecks.stream().anyMatch(w -> w.unit == u)) {
            return;
        }
        Wreck w = new Wreck();
        w.unit = u;
        w.image = image(u);
        w.x = war().x(u);
        w.y = war().y(u);
        wrecks.add(w);
        u.selected = false;
        view.effects.lost(w.x, w.y);
    }

    @Override
    public void burst(float x, float y, boolean rocket) {
        Location l = ColonyTest.cell(new Vector3(x, y, 0));
        view.effects.burst(view.slot(l.x, l.y), x, y, rocket ? .55f : .8f);
    }

    @Override
    public void fell(Building b) {
        view.effects.fell(b);
    }

    // ---- sounds ----

    private final Map<SoundType, Sound> sounds = new EnumMap<>(SoundType.class);
    private final Map<SoundType, Long> played = new EnumMap<>(SoundType.class);

    Sound sound(SoundType t) {
        return sounds.computeIfAbsent(t, k -> Gdx.audio.newSound(new FileHandle(new File(Colony.ROOT, "open-ig/audio/generic/" + k.resource + ".wav"))));
    }

    /** For the check: every sound of a battle can be loaded and played. */
    void sounds() {
        List<SoundType> all = java.util.Arrays.stream(SoundType.values()).filter(t -> t.resource != null && t.resource.startsWith("groundwar/")).toList();
        all.forEach(this::sound);
        for (SoundType t : new SoundType[] { SoundType.ACKNOWLEDGE_1, SoundType.NOT_AVAILABLE }) {
            sound(t);
        }
        sounds.forEach((t, k) -> {
            if (k.play(0, 1, .5f) == -1) { // silent
                throw new IllegalStateException(t + " can't be played");
            }
        });
        System.out.println("sounds OK, " + sounds.size());
    }

    @Override
    public void sound(SoundType type, Point where) {
        long now = System.currentTimeMillis();
        if (mute || view.shots != null || now - played.getOrDefault(type, 0L) < 70) { // many at once are only loud
            return;
        }
        float volume = .35f;
        float pan = 0;
        if (where != null) { // softer from afar, left and right as on the screen
            float dx = (where.x - view.cam.position.x) / (view.cam.viewportWidth * view.cam.zoom / 2);
            float dy = (where.y - view.cam.position.y) / (view.cam.viewportHeight * view.cam.zoom / 2);
            float far = Math.max(0, (float) Math.hypot(dx, dy) - .6f);
            volume = .5f / (1 + 2.5f * far * far) * MathUtils.clamp(1.25f - view.cam.zoom * .4f, .4f, 1);
            pan = MathUtils.clamp(dx * .7f, -.8f, .8f);
        }
        if (volume > .03f) {
            played.put(type, now);
            sound(type).play(volume, 1, pan);
        }
    }

    // ---- time ----

    void update(float dt) {
        GroundWar war = war();
        if (fought && !war.fighting()) { // it has just ended
            view.panels.reset();
            view.note = war.result;
        }
        fought = war.fighting();
        embers = fought ? 1 : Math.max(0, embers - dt / 60);
        for (Shell s : new ArrayList<>(shells)) {
            s.age += dt;
            if (s.age >= s.time) {
                shells.remove(s);
                if (!s.beam) {
                    view.effects.hit(s.slot, s.x1, s.y1, s.up1, s.building != null, s.size);
                }
            }
        }
        for (Wreck w : wrecks) {
            w.age += dt;
        }
        wrecks.removeIf(w -> w.age > GONE);
        trail += dt;
        if (trail > .045f) {
            trail = 0;
            for (GroundwarRocket r : war.rockets()) {
                float[] p = place(r);
                double a = angle(r);
                view.effects.smoke(view.slot(war.x(r), war.y(r)), p[0] - (float) Math.cos(a) * 12, p[1] - (float) Math.sin(a) * 9, 14, 6, 1.1f, 0, .55f);
            }
            for (Wreck w : wrecks) {
                if (w.age < BURNS && MathUtils.randomBoolean(.25f)) {
                    view.effects.smoke(view.slot(w.x, w.y), ColonyTest.gx(w.x, w.y) + MathUtils.random(-6f, 6f), ColonyTest.gy(w.x, w.y, 0), 8, MathUtils.random(9f, 14f),
                        MathUtils.random(2.5f, 4.5f), 0, MathUtils.random(.07f, .15f));
                }
            }
        }
    }

    /** The ground below a rocket. */
    float[] place(GroundwarRocket r) {
        double x = war().x(r) + .5;
        double y = war().y(r);
        return new float[] { ColonyTest.px(x, y) + 15, ColonyTest.py(x, y) + 15 + 14 };
    }

    // ---- drawing ----

    /** On the ground: mines, and a glow under the vehicles that wait for orders. */
    void ground() {
        view.kind(4, 255);
        for (Location l : war().mines()) {
            TextureRegion r = sheets.get("unit_mine");
            view.batch.draw(r, ColonyTest.px(l.x, l.y) + 21, ColonyTest.py(l.x, l.y) + 12, r.getRegionWidth() / 4f, Math.abs(r.getRegionHeight()) / 4f);
        }
        view.glow(.8f, 0);
        for (GroundwarUnit u : war().units()) {
            if (u.selected && !u.isDestroyed()) {
                view.batch.setColor(.05f, .32f, .13f, 0);
                view.batch.draw(view.puff, x(u) - 36, y(u) - 17, 72, 40);
            }
        }
    }

    /** The recoil of a gun. */
    static float back(GroundwarObject o) {
        return o.fireAnimPhase == 1 ? 3 : o.fireAnimPhase == 2 ? 1.5f : 0;
    }

    void vehicle(GroundwarUnit u, float night) {
        float c = (float) Math.cos(angle(u));
        float s = (float) Math.sin(angle(u));
        float back = directFire(u) ? back(u) : 0;
        float x = x(u) - c * back;
        float y = y(u) - s * back * .6f;
        view.kind(4, 255);
        view.batch.setColor(1, 1, .55f + .45f * (float) (u.hp / u.model.hp), 1);
        view.batch.draw(image(u), x - 21, y - 18, 42, 36);
        if (night > .05f && u.model.type != GroundwarUnitType.MINELAYER) {
            view.glow(1.6f * night, 0);
            for (int side = -5; side <= 5; side += 10) {
                view.spot(x + c * 21 - s * side, y + s * 14 + c * side * .6f - 1, 5, 1, .93f, .75f);
            }
        }
        if (u.paralizedTTL > 0) { // slow green sparks go round it
            view.glow(1.8f, 0);
            for (int i = 0; i < 6; i++) {
                float a = view.seconds * 1.6f + i * MathUtils.PI2 / 6;
                view.spot(x + MathUtils.cos(a) * 20, y - 3 + MathUtils.sin(a) * 9, 7, GREEN[0] * .7f, GREEN[1] * .7f, GREEN[2] * .7f);
            }
        }
    }

    static boolean directFire(GroundwarUnit u) {
        return u.model.type != GroundwarUnitType.MINELAYER && u.model.type != GroundwarUnitType.PARALIZER;
    }

    void wreck(Wreck w) {
        view.kind(4, 255);
        view.batch.setColor(1, 1, .16f, 1 - MathUtils.clamp(w.age - GONE + 1, 0, 1));
        view.batch.draw(w.image, ColonyTest.px(w.x, w.y) + 28 - 21, ColonyTest.py(w.x, w.y) + 14 - 18, 42, 36);
        view.effects.burning(w);
    }

    /** The guns on a building, right after its picture. */
    void guns(Building b) {
        for (GroundwarGun g : war().guns()) {
            if (g.building == b) {
                view.kind(4, 255);
                view.batch.setColor(1, 1, .6f + .4f * (float) b.health(), 1);
                float back = back(g);
                view.batch.draw(image(g), x(g) - 34 - (float) Math.cos(angle(g)) * back, y(g) - 19.5f - (float) Math.sin(angle(g)) * back * .6f, 68, 39);
            }
        }
    }

    /** What flies: over everything on the ground. */
    void flying() {
        for (GroundwarRocket r : war().rockets()) {
            float[] p = place(r);
            view.kind(4, 255);
            view.batch.draw(image(r), p[0] - 15, p[1] - 14 - 15, 30, 30);
            view.glow(1.8f, 0);
            float c = (float) Math.cos(angle(r));
            float s = (float) Math.sin(angle(r));
            view.spot(p[0] - c * 9, p[1] - 14 - s * 9, 16, .9f, .5f, .18f);
            view.spot(p[0] - c * 7, p[1] - 14 - s * 7, 7, 1, .85f, .6f);
        }
        view.glow(2.4f, 0);
        for (Shell s : shells) {
            if (s.beam) {
                float k = MathUtils.sin(MathUtils.PI * s.age / s.time); // comes and goes softly
                for (int i = 0; i <= 24; i++) {
                    float t = i / 24f;
                    float wave = MathUtils.sin(t * 14 - s.age * 16) * 3 * t * (1 - t) * 4;
                    view.spot(MathUtils.lerp(s.x0, s.x1, t), MathUtils.lerp(s.y0 - s.up0, s.y1 - s.up1, t) + wave, 7, GREEN[0] * k * .5f, GREEN[1] * k * .5f, GREEN[2] * k * .5f);
                }
                continue;
            }
            for (int i = 0; i < 7; i++) {
                float t = s.age / s.time - i * .035f;
                if (t > 0) {
                    float k = 1 - i / 7f;
                    float up = MathUtils.lerp(s.up0, s.up1, t) + s.arc * 4 * t * (1 - t);
                    view.spot(MathUtils.lerp(s.x0, s.x1, t), MathUtils.lerp(s.y0, s.y1, t) - up, (3.4f * k + .8f) * s.size, k, k * .75f, k * .35f);
                }
            }
        }
    }

    /** Headlights, but only one where many vehicles stand close together, then all other lights of the battle. Returns the next free lamp. */
    int lamps(int n, int end, float night) {
        List<GroundwarUnit> lit = new ArrayList<>();
        for (GroundwarUnit u : war().units()) {
            if (night > .02f && lit.size() < end - Effects.LIGHTS && !u.isDestroyed() && view.visible(x(u) - 100, y(u) - 100, 200, 200)
                    && lit.stream().noneMatch(o -> Math.hypot(o.x - u.x, o.y - u.y) < 2.2)) {
                lit.add(u);
                n = view.lamp(n, x(u) + (float) Math.cos(angle(u)) * 62, y(u) - 1 + (float) Math.sin(angle(u)) * 48, 62, 1.3f * night, ColonyTest.LAMP_COLORS[0]);
            }
        }
        return n;
    }

    /** In the window, not on the map. */
    void bars() {
        for (GroundwarUnit u : war().units()) {
            if (!u.isDestroyed() && (u.selected || war().fighting())) {
                bar(x(u), y(u) - 18, 15, (float) (u.hp / u.model.hp), u.owner == view.colony.ground.player, u.selected);
            }
        }
        for (Building b : war().hit) {
            int n = view.colony.houses.indexOf(b);
            if (n >= 0 && b.hitpoints > 0 && war().fighting()) {
                bar(view.houses[n].x + view.houses[n].w / 2, view.houses[n].y, 26, (float) b.health(), b == null || !war().attacking(), false);
            }
        }
    }

    private void bar(float x, float y, int half, float part, boolean mine, boolean thick) {
        Vector3 p = view.cam.project(new Vector3(x, y, 0));
        view.batch.setColor(0, 0, 0, .6f);
        view.batch.draw(view.white, p.x - half, p.y - 1, 2 * half, thick ? 6 : 4);
        view.batch.setColor(mine ? .3f : 1, mine ? 1 : .3f, .3f, 1);
        view.batch.draw(view.white, p.x - half + 1, p.y, (2 * half - 2) * part, thick ? 4 : 2);
    }

    // ---- the player ----

    /** What can be done now, for the lowest line of the window. */
    String help() {
        if (war().fighting()) {
            return String.format("%d : %d    Click: select, Shift: more    A: all    Right click: drive or attack, Shift: fight on the way    S: stop    X: mine, blow up    %sK: computer leads%s    L: sound",
                war().alive(true), war().alive(false), war().attacking() ? "Q: leave    " : "", war().auto ? " (on)" : "");
        }
        return "G: battle    ";
    }

    boolean key(int key) {
        GroundWar war = war();
        if (key == Input.Keys.L) {
            mute = !mute;
            view.note = mute ? "Sound off" : "Sound on";
        } else if (key == Input.Keys.G || key == Input.Keys.B && view.colony.showcase()) {
            if (war.fighting()) {
                view.note = war.attacking() ? "The battle is still on. Q leaves the planet." : "The battle is still on.";
            } else {
                boolean was = choice != null;
                view.panels.reset();
                choice = was ? null : view.colony.armies();
            }
        } else if (key == Input.Keys.ESCAPE && choice != null) {
            choice = null;
        } else if (key == Input.Keys.A) {
            boolean all = mine().stream().allMatch(u -> u.selected);
            mine().forEach(u -> u.selected = !all);
        } else if (key == Input.Keys.S && !picked().isEmpty()) {
            war.halt();
        } else if (key == Input.Keys.X && war.fighting()) {
            war.special();
        } else if (key == Input.Keys.K && war.fighting()) {
            war.auto = !war.auto;
        } else if (key == Input.Keys.Q && war.fighting()) {
            war.leave();
        } else {
            return false;
        }
        return true;
    }

    List<GroundwarUnit> mine() {
        return war().units().stream().filter(u -> !u.isDestroyed() && u.owner == view.colony.ground.player).toList();
    }

    List<GroundwarUnit> picked() {
        return mine().stream().filter(u -> u.selected).toList();
    }

    void start(Colony.Army a, Location near) {
        view.panels.reset();
        choice = null;
        view.note = "";
        shells.clear();
        wrecks.clear();
        view.effects.reset();
        view.colony.battle(a, near);
        load();
        if (view.look != view.colony.look()) {
            view.scene();
        }
        List<GroundwarUnit> landed = war().units().stream().filter(u -> u.owner == a.owner).toList();
        view.cam.position.set((float) landed.stream().mapToDouble(this::x).average().orElse(0), (float) landed.stream().mapToDouble(this::y).average().orElse(0), 0);
        view.zoomTarget = Math.min(view.zoomTarget, .6f);
        if (war().attacking()) {
            mine().forEach(u -> u.selected = true);
        }
    }

    /** The nearest living vehicle under the mouse, or null. */
    GroundwarUnit unit(Vector3 w, boolean own) {
        GroundwarUnit best = null;
        float near = 1e9f;
        for (GroundwarUnit u : war().units()) {
            float dx = Math.abs(x(u) - w.x);
            float dy = Math.abs(y(u) - w.y);
            if (!u.isDestroyed() && own == (u.owner == view.colony.ground.player) && dx < 24 && dy < 16 && dx + 2 * dy < near) {
                near = dx + 2 * dy;
                best = u;
            }
        }
        return best;
    }

    static boolean shift() {
        return Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
    }

    /** True when the click was for a vehicle. */
    boolean select(Vector3 w) {
        GroundwarUnit u = unit(w, true);
        if (u != null) {
            boolean was = u.selected;
            if (!shift()) {
                mine().forEach(o -> o.selected = false);
            }
            u.selected = !shift() || !was;
        } else if (!war().fighting()) {
            mine().forEach(o -> o.selected = false);
        }
        return u != null || war().fighting();
    }

    /** A right click: an order for the selected vehicles. */
    void order(Vector3 w) {
        Location l = ColonyTest.cell(w);
        GroundwarUnit enemy = unit(w, false);
        Building b = enemy == null && war().attacking() ? view.house(w) : null;
        if (enemy != null || b != null && b.hitpoints > 0) {
            war().order(enemy, b);
        } else if (view.colony.surface.cellInMap(l.x, l.y)) {
            war().drive(l, shift() && war().fighting());
        }
    }

    /** The list of armies. */
    void list() {
        Panels p = view.panels;
        boolean attack = !view.colony.ground.mine();
        p.box(0, Panels.TOP - Panels.ROW + 4, Panels.WIDE + 60, (choice.size() + 1) * Panels.ROW + 8);
        p.x = 10;
        p.y = Panels.TOP - Panels.ROW + 9;
        p.write(Panels.DIM, attack ? "Which army lands at the edge near here?" : "Who attacks?");
        for (int i = 0; i < choice.size(); i++) {
            Colony.Army a = choice.get(i);
            p.button(0, Panels.TOP + 4 + i * Panels.ROW, null, () -> start(a, attack ? ColonyTest.cell(view.cam.position) : null));
            p.write(Color.WHITE, a.text);
        }
    }
}
