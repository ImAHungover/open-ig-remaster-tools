import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.GL30;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Align;

import hu.openig.mechanics.Realm;
import hu.openig.model.Fleet;
import hu.openig.model.FleetKnowledge;
import hu.openig.model.FleetMode;
import hu.openig.model.InventoryItem;
import hu.openig.model.Planet;
import hu.openig.model.PlanetKnowledge;
import hu.openig.model.PlanetStatistics;
import hu.openig.model.Player;

import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** The star map of a saved game that goes on: planets, fleets and radar as far as the player knows them. One unit is a pixel of 1996, y points down. */
class StarMap {
    /** Who flies what on the map; all ships of these pictures look to the right. */
    static final String[][] SHIPS = {
        { "Empire", "cruisers/cruiser_1_rotate" }, { "Garthog", "cruisers/garthog_destroyer_rotate" }, { "Morgath", "cruisers/morgath_destroyer_rotate" },
        { "Ychom", "cruisers/ychom_destroyer_rotate" }, { "Dribs", "cruisers/dribs_destroyer_rotate" }, { "Sullep", "cruisers/sullep_destroyer_rotate" },
        { "Dargslan", "cruisers/dargslan_destroyer_rotate" }, { "Ecalep", "cruisers/ecalep_destroyer_rotate" }, { "FreeTraders", "cruisers/destroyer_1_rotate" },
        { "FreeNations", "cruisers/cruiser_2_rotate" }, { "Pirates", "cruisers/pirate_destroyer_rotate" }, { "Traders", "cruisers/traders_freight_1_rotate" },
    };
    /** Kind of planet, its map from make_details.py, its name for the player. */
    static final String[][] KINDS = { { "earth", "earth", "Earth-like" }, { "desert", "desert", "Desert" }, { "rocky", "rocky", "Rocky" },
        { "cratered", "cratered", "Cratered" }, { "frozen", "ice", "Frozen" }, { "liquid", "liquid", "Ocean" }, { "neptoplasm", "alien", "Neptoplasm" } };
    /** Colour of the air of each kind. */
    static final float[] AIR = { .42f, .66f, 1, 1, .78f, .42f, .80f, .74f, .66f, 1, .52f, .42f, .74f, .90f, 1, .30f, .76f, 1, 1, .56f, .42f };
    static final int WIDTH = 1008, HEIGHT = 662;
    /** The planets are drawn so much bigger than in 1996. */
    static final float BIG = 1.5f;

    final ColonyTest view;
    /** The map is what is seen now, not a colony. */
    boolean on;
    Realm realm;
    /** The saved game that goes on here. */
    File file;
    final OrthographicCamera cam = new OrthographicCamera();
    float zoomTarget = .3f;
    Planet planet;
    Fleet fleet;
    /** The next click says what the fleet attacks. */
    boolean attack;
    /** The part of the next minute that has passed. */
    double minutes;
    /** Where the fleets were a minute ago: x, y; and where they look to, in degrees. */
    final Map<Fleet, float[]> marks = new HashMap<>();
    FrameBuffer atlas;
    final Map<String, TextureRegion> regions = new HashMap<>();
    /** Where the maps of the planets and the picture of the sky are in the atlas. */
    final float[] globes = new float[KINDS.length * 4], sheet = new float[4];
    ShaderProgram sky, globe, ring;
    private long lastClick;

    StarMap(ColonyTest view) {
        this.view = view;
    }

    // ---- the saved game ----

    /** Goes on with this saved game, unless it does so already. */
    void load(File save) throws Exception {
        if (!save.equals(file)) {
            realm = null; // first, or both are in memory at once
            planet = null;
            fleet = null;
            marks.clear();
            realm = new Realm(save, Colony.ROOT);
            file = save;
            minutes = 0;
            List<Planet> own = realm.player.ownPlanets();
            cam.position.set(WIDTH / 2f, HEIGHT / 2f, 0);
            if (!own.isEmpty()) {
                cam.position.set((float) own.stream().mapToInt(p -> p.x).average().getAsDouble(), (float) own.stream().mapToInt(p -> p.y).average().getAsDouble(), 0);
            }
            cam.zoom = zoomTarget = .22f;
        }
    }

    /** Lets a part of a day pass for the whole galaxy. */
    void pass(double days) {
        for (minutes += days * Realm.STEPS_A_DAY; minutes >= 1; minutes--) {
            marks.keySet().removeIf(f -> !f.exists());
            for (Fleet f : realm.world.fleets.values()) {
                float[] m = marks.computeIfAbsent(f, k -> new float[3]);
                m[0] = (float) f.x;
                m[1] = (float) f.y;
            }
            realm.step();
            for (Fleet f : marks.keySet()) {
                float[] m = marks.get(f);
                if (Math.hypot(f.x - m[0], f.y - m[1]) > .001) {
                    m[2] = (float) Math.toDegrees(Math.atan2(f.y - m[1], f.x - m[0]));
                }
            }
        }
        if (fleet != null && (!fleet.exists() || !seen(fleet))) {
            fleet = null;
        }
    }

    float day() {
        return (float) (realm.day() + minutes / Realm.STEPS_A_DAY);
    }

    /** Where a fleet is in this moment. */
    float x(Fleet f) {
        float[] m = marks.get(f);
        return (float) (m == null ? f.x : MathUtils.lerp(m[0], (float) f.x, (float) minutes));
    }

    float y(Fleet f) {
        float[] m = marks.get(f);
        return (float) (m == null ? f.y : MathUtils.lerp(m[1], (float) f.y, (float) minutes));
    }

    // ---- what the player knows ----

    boolean knows(Planet p, PlanetKnowledge k) {
        return realm.player.knowledge(p, k) >= 0;
    }

    boolean seen(Fleet f) {
        return f.owner == realm.player || realm.player.fleets.containsKey(f);
    }

    boolean knows(Fleet f, FleetKnowledge k) {
        return realm.player.knowledge(f, k) >= 0;
    }

    static Color color(Player p) {
        return p == null ? Color.LIGHT_GRAY : new Color(p.color << 8 | 0xFF);
    }

    Color color(Planet p) {
        return knows(p, PlanetKnowledge.OWNER) ? color(p.owner) : Color.LIGHT_GRAY;
    }

    String name(Fleet f) {
        return knows(f, FleetKnowledge.COMPOSITION) ? f.name() : "Unknown fleet";
    }

    /** Can this planet be opened? Whoever has not seen the buildings can't. */
    boolean open(Planet p) {
        return p.owner != null && knows(p, PlanetKnowledge.BUILDING) && !p.surface.buildings.isEmpty();
    }

    static int kind(Planet p) {
        for (int i = 0; i < KINDS.length; i++) {
            if (KINDS[i][0].equals(p.type.type)) {
                return i;
            }
        }
        return 0;
    }

    // ---- pictures ----

    /** The map comes on the screen. */
    void show() {
        on = true;
        view.panels.reset();
        Map<String, File> files = new HashMap<>();
        files.put("space", new File("details/space.png"));
        for (String[] k : KINDS) {
            files.put(k[0], new File("details/globe_" + k[1] + ".png"));
        }
        for (String[] s : SHIPS) {
            files.put(s[0], new File("details/ship_" + new File(s[1]).getName() + ".png"));
        }
        for (File f : files.values()) {
            if (!f.exists()) {
                throw new IllegalStateException(f + " is missing, run make_details.py");
            }
        }
        atlas = view.battle.atlas();
        view.battle.sheets.clear();
        Map<String, int[]> places = new HashMap<>();
        int high = ColonyTest.arrange(files, places, atlas.getWidth(), 1f);
        places.put("white", new int[] { 0, high, 4, 4 });
        places.put("puff", new int[] { 8, high, 64, 64 });
        if (high + 64 > atlas.getHeight()) {
            throw new IllegalStateException("the pictures of the star map need more room: " + high);
        }
        view.paint(atlas, files, places, regions);
        for (int i = 0; i < KINDS.length; i++) {
            ColonyTest.place(regions.get(KINDS[i][0]), globes, i);
        }
        ColonyTest.place(regions.get("space"), sheet, 0);
        if (sky == null) {
            sky = ColonyTest.shader("space");
            globe = ColonyTest.shader("globe");
            ring = ColonyTest.shader("ring");
        }
        view.white = regions.get("white");
        view.puff = regions.get("puff");
        resize();
    }

    void hide() {
        on = false;
        attack = false;
    }

    void resize() {
        Vector3 at = cam.position.cpy();
        cam.setToOrtho(true, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        cam.position.set(at);
    }

    void draw(float dt) {
        cam.zoom += (zoomTarget - cam.zoom) * Math.min(1, dt * 10);
        cam.position.x = MathUtils.clamp(cam.position.x, 0, WIDTH);
        cam.position.y = MathUtils.clamp(cam.position.y, 0, HEIGHT);
        cam.update();
        radar();
        SpriteBatch b = view.batch;
        view.copy(view.bloom[1], view.scene, sky, () -> {
            atlas.getColorBufferTexture().bind(1);
            Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
            sky.setUniformi("u_space", 1);
            sky.setUniformi("u_noise", 3);
            sky.setUniform4fv("u_sheet", sheet, 0, 4);
            float w = cam.viewportWidth * cam.zoom;
            float h = cam.viewportHeight * cam.zoom;
            sky.setUniformf("u_rect", cam.position.x - w / 2, cam.position.y - h / 2, w, h);
            sky.setUniformf("u_screen", view.scene.getWidth(), view.scene.getHeight());
            sky.setUniformf("u_unit", view.scene.getWidth() / w);
            limit("u_inner", realm.player.explorationInnerLimit);
            limit("u_outer", realm.player.explorationOuterLimit);
        });
        view.scene.begin();
        b.setProjectionMatrix(cam.combined);
        b.setShader(null);
        b.begin();
        for (Planet p : realm.world.planets.values()) { // who owns it, as a soft light behind it
            if (p.owner != null && knows(p, PlanetKnowledge.OWNER)) {
                Color c = color(p.owner);
                float k = p == planet ? .42f : .26f;
                view.spot(p.x, p.y, size(p) * 3.4f, c.r * k, c.g * k, c.b * k);
            }
        }
        for (Fleet f : realm.player.ownFleets()) {
            path(f);
        }
        globes(cam.combined);
        for (Planet p : realm.world.planets.values()) {
            if (knows(p, PlanetKnowledge.VISIBLE)) {
                globe(p, p.x, p.y, size(p), false);
            }
        }
        b.setShader(null);
        for (Fleet f : realm.world.fleets.values()) {
            if (seen(f)) {
                ships(f);
            }
        }
        chosen();
        b.end();
        view.scene.end();
        view.finish(.8f, 0);
    }

    private void limit(String name, Rectangle r) {
        sky.setUniformf(name, r == null ? 0 : r.x, r == null ? 0 : r.y, r == null ? 0 : r.width, r == null ? 0 : r.height);
    }

    /** The ranges of all radars of the player, joined, into the small picture for space.frag. */
    private void radar() {
        SpriteBatch b = view.batch;
        view.bloom[1].begin();
        ColonyTest.clear();
        b.setProjectionMatrix(cam.combined);
        b.setShader(ring);
        b.begin();
        Gdx.gl.glBlendEquation(GL30.GL_MAX);
        for (Planet p : realm.player.ownPlanets()) {
            ring(p.x, p.y, p.radar);
        }
        for (Fleet f : realm.player.ownFleets()) {
            ring(x(f), y(f), f.radar);
        }
        b.end();
        Gdx.gl.glBlendEquation(GL20.GL_FUNC_ADD);
        view.bloom[1].end();
    }

    private void ring(float x, float y, int radius) {
        if (radius > 0) {
            float r = Math.min(255, radius + 20);
            view.batch.setColor(r / 255, 0, 0, 1);
            view.batch.draw(atlas.getColorBufferTexture(), x - r, y - r, 2 * r, 2 * r, 0, 0, 1, 1);
        }
    }

    /** How wide a planet is, in units. */
    static float size(Planet p) {
        return p.diameter / 4f * BIG;
    }

    /** From now on the batch draws planets. */
    private void globes(Matrix4 where) {
        SpriteBatch b = view.batch;
        b.setProjectionMatrix(where);
        b.setShader(globe);
        globe.setUniformi("u_noise", 3);
        globe.setUniformf("u_time", view.seconds);
        globe.setUniform4fv("u_globes", globes, 0, globes.length);
        globe.setUniform3fv("u_air", AIR, 0, AIR.length);
        globe.setUniformf("u_mapWidth", regions.get("earth").getRegionWidth());
    }

    /** up: y points up where it is drawn. */
    private void globe(Planet p, float x, float y, float size, boolean up) {
        float s = size * 1.4f;
        float lights = p.owner != null && knows(p, PlanetKnowledge.OWNER) ? MathUtils.clamp((float) p.population() / 40000, .35f, 1) : 0;
        view.batch.setColor((p.id.hashCode() & 0xFF) / 255f, kind(p) / 255f, lights, knows(p, PlanetKnowledge.NAME) ? 1 : .72f);
        view.batch.draw(atlas.getColorBufferTexture(), x - s / 2, y - s / 2, s, s, 0, up ? 1 : 0, 1, up ? 0 : 1);
    }

    /** One dash or line. */
    private void line(float x0, float y0, float x1, float y1, float thick) {
        float l = (float) Math.hypot(x1 - x0, y1 - y0);
        view.batch.draw(view.white, x0, y0 - thick / 2, 0, thick / 2, l, thick, 1, 1, (float) Math.toDegrees(Math.atan2(y1 - y0, x1 - x0)));
    }

    /** Where an own fleet flies to, in dashes that move. */
    private void path(Fleet f) {
        float x = x(f);
        float y = y(f);
        boolean war = f.mode == FleetMode.ATTACK;
        view.batch.setColor(war ? .9f : .25f, war ? .28f : .75f, war ? .2f : .5f, f == fleet ? .5f : .2f);
        List<float[]> to = new ArrayList<>();
        if (f.targetFleet != null) {
            to.add(new float[] { x(f.targetFleet), y(f.targetFleet) });
        } else if (f.targetPlanet() != null) {
            to.add(new float[] { f.targetPlanet().x, f.targetPlanet().y });
        } else {
            for (Point2D.Double p : f.waypoints) {
                to.add(new float[] { (float) p.x, (float) p.y });
            }
        }
        float dash = 9 * cam.zoom;
        for (float[] t : to) {
            float l = (float) Math.hypot(t[0] - x, t[1] - y);
            float dx = (t[0] - x) / Math.max(l, .001f);
            float dy = (t[1] - y) / Math.max(l, .001f);
            for (float d = view.seconds * 12 * cam.zoom % (2 * dash); d < l; d += 2 * dash) {
                float e = Math.min(l, d + dash);
                line(x + dx * d, y + dy * d, x + dx * e, y + dy * e, 1.6f * cam.zoom);
            }
            x = t[0];
            y = t[1];
        }
    }

    /** How wide the first ship of a fleet is: it stays visible from far away. */
    float shipSize() {
        return Math.max(5, 38 * cam.zoom);
    }

    private void ships(Fleet f) {
        float[] m = marks.get(f);
        float angle = m == null ? 0 : m[2];
        float x = x(f);
        float y = y(f);
        float s = shipSize();
        TextureRegion r = new TextureRegion(regions.getOrDefault(f.owner.id, regions.get("Pirates")));
        r.flip(false, true);
        Color c = color(f.owner);
        boolean moves = m != null && Math.hypot(f.x - m[0], f.y - m[1]) > .001;
        int n = knows(f, FleetKnowledge.COMPOSITION) ? Math.min(3, f.inventory.size()) : 1;
        float cos = MathUtils.cosDeg(angle);
        float sin = MathUtils.sinDeg(angle);
        view.spot(x, y, s * 2.2f, c.r * .22f, c.g * .22f, c.b * .22f);
        for (int i = n - 1; i >= 0; i--) { // two smaller ones follow the first
            float back = i == 0 ? 0 : -.62f * s;
            float side = i == 0 ? 0 : (i == 1 ? .46f : -.46f) * s;
            float w = i == 0 ? s : s * .58f;
            float sx = x + back * cos - side * sin;
            float sy = y + back * sin + side * cos;
            if (moves) {
                for (int k = 0; k < 4; k++) {
                    float d = w * (.42f + .16f * k);
                    float g = .6f * (1 - k * .22f);
                    view.spot(sx - cos * d, sy - sin * d, w * (.36f - .05f * k), g * .45f, g * .72f, g);
                }
            }
            view.batch.setColor(Color.WHITE);
            view.batch.draw(r, sx - w / 2, sy - w / 2, w / 2, w / 2, w, w, 1, 1, angle);
            view.batch.setColor(.4f + c.r * .5f, .4f + c.g * .5f, .4f + c.b * .5f, 0); // once more as light: the old ships are nearly black
            view.batch.draw(r, sx - w / 2, sy - w / 2, w / 2, w / 2, w, w, 1, 1, angle);
        }
    }

    /** Four corners around what is chosen. */
    private void chosen() {
        if (planet == null && fleet == null) {
            return;
        }
        float x = planet != null ? planet.x : x(fleet);
        float y = planet != null ? planet.y : y(fleet);
        float half = (planet != null ? size(planet) * .5f : shipSize() * .62f) + 5 * cam.zoom;
        float l = half * .4f;
        float t = 1.6f * cam.zoom;
        view.batch.setColor(.85f, .97f, 1, 1);
        for (int i = 0; i < 4; i++) {
            float sx = i % 2 == 0 ? -1 : 1;
            float sy = i < 2 ? -1 : 1;
            line(x + sx * half, y + sy * half, x + sx * (half - l), y + sy * half, t);
            line(x + sx * half, y + sy * half, x + sx * half, y + sy * (half - l), t);
        }
    }

    // ---- text ----

    void text() {
        SpriteBatch b = view.batch;
        b.setShader(null);
        b.setProjectionMatrix(view.hud.combined);
        b.begin();
        float unit = 1 / cam.zoom;
        for (Planet p : realm.world.planets.values()) {
            if (knows(p, PlanetKnowledge.NAME) && (unit > 1.6f || p == planet || p.owner == realm.player)) {
                label(p.x, p.y + size(p) / 2, -5, color(p), p.name());
            }
        }
        for (Fleet f : realm.world.fleets.values()) {
            if (seen(f) && (unit > 1.6f || f == fleet || f.owner == realm.player)) {
                label(x(f), y(f) - shipSize() / 2, 18, color(f.owner), name(f));
            }
        }
        float high = view.hud.viewportHeight;
        view.panels.box(0, 0, view.hud.viewportWidth, 26);
        view.panels.x = 12;
        view.panels.y = 7;
        view.panels.write(Color.WHITE, String.format("%tF %<tH:%02d    ", realm.world.time, (int) (day() * 1440) % 60));
        view.panels.write(Panels.GOOD, String.format("%,d cr", realm.player.money()));
        view.panels.write(Color.WHITE, String.format("    %d planets    %d fleets    ", realm.player.ownPlanets().size(), realm.player.ownFleets().size()));
        view.panels.write(Panels.BAD, !view.timeRuns ? "TIME STANDS STILL    " : view.panels.speed > 1 ? "FAST    " : "");
        view.panels.write(Panels.DIM, String.format("%d frames/s", Gdx.graphics.getFramesPerSecond()));
        view.font.draw(b, view.note, 12, high - 34);
        view.font.setColor(Panels.DIM);
        for (int i = 0; i < Math.min(6, realm.news.size()); i++) {
            view.font.draw(b, realm.news.get(i), 12, 70 + i * 18);
        }
        view.font.setColor(Color.WHITE);
        view.font.draw(b, attack ? "Click what the fleet shall attack    Esc: cancel" : "Click: choose    Double click or Enter: open a planet    Right click: send the fleet    Shift+right click: one more place to fly to    A: attack    S: stop", 12, 44);
        view.font.draw(b, "Tab: next fleet    Drag: move    Wheel: zoom    T: stop/start time    N: +2 hours    F: fast    P: saved games and planets", 12, 24);
        view.panels.buttons.clear();
        if (view.choosing) {
            view.list();
        } else if (planet != null) {
            about(planet);
        } else if (fleet != null) {
            about(fleet);
        }
        if (view.loading > 0) {
            view.font.draw(b, "Loading...", view.hud.viewportWidth / 2 - 30, high / 2);
        }
        b.end();
    }

    private void label(float x, float y, float up, Color c, String text) {
        Vector3 p = cam.project(new Vector3(x, y, 0), 0, 0, view.hud.viewportWidth, view.hud.viewportHeight);
        view.font.setColor(0, 0, 0, .8f);
        view.font.draw(view.batch, text, p.x + 1, p.y + up - 1, 0, Align.center, false);
        view.font.setColor(c);
        view.font.draw(view.batch, text, p.x, p.y + up, 0, Align.center, false);
        view.font.setColor(Color.WHITE);
    }

    static final float LEFT = 10;

    private float panel(int lines) {
        float left = view.hud.viewportWidth - Panels.WIDE;
        view.panels.box(left, 40, Panels.WIDE, lines);
        view.panels.x = left + LEFT;
        return left;
    }

    private void about(Planet p) {
        Panels t = view.panels;
        boolean mine = p.owner == realm.player;
        boolean known = knows(p, PlanetKnowledge.OWNER);
        float left = panel(mine ? 450 : 330);
        globes(view.hud.combined);
        globe(p, left + Panels.WIDE / 2f, view.hud.viewportHeight - 130, 150, true);
        view.batch.setShader(null);
        view.batch.setColor(Color.WHITE);
        t.y = 220;
        t.write(color(p), knows(p, PlanetKnowledge.NAME) ? p.name() : "Unknown planet");
        t.line(left);
        t.write(Panels.DIM, KINDS[kind(p)][2] + " planet");
        t.line(left);
        t.write(Panels.DIM, !known ? "Nobody knows who lives there" : p.owner == null ? "Nobody lives there" : "Belongs to " + (mine ? "you" : p.owner.name));
        if (p.owner != null && knows(p, PlanetKnowledge.STATIONS)) {
            t.line(left);
            t.write(Panels.DIM, String.format("%,.0f people, %d buildings", p.population(), p.surface.buildings.size()));
        }
        if (mine) {
            PlanetStatistics s = p.getStatistics();
            t.line(left);
            t.write(p.morale() < 40 ? Panels.BAD : Panels.DIM, String.format("Morale %.0f%%, %,.0f cr a day", p.morale(), p.taxIncome() + p.tradeIncome()));
            t.line(left);
            t.need("Energy", s.energyDemand, s.energyAvailable);
            t.line(left);
            t.need("Workers", s.workerDemand, p.population());
            t.line(left);
            t.need("Homes", p.population(), s.houseAvailable);
            t.line(left);
            t.need("Food", p.population(), s.foodAvailable);
            t.line(left);
            t.need("Hospital", p.population(), s.hospitalAvailable);
        }
        t.button(left, t.y + 2 * Panels.ROW, null, () -> open());
        t.write(open(p) ? Color.WHITE : Panels.DIM, open(p) ? "Enter    Open the planet" : p.owner == null && known ? "There is nothing to see on it" : "You have not seen its surface yet");
    }

    private void about(Fleet f) {
        Panels t = view.panels;
        boolean mine = realm.mine(f);
        Map<String, Integer> ships = new TreeMap<>();
        if (knows(f, FleetKnowledge.COMPOSITION)) {
            for (InventoryItem i : f.inventory.iterable()) {
                ships.merge(i.type.name, i.count, Integer::sum);
            }
        }
        float left = panel(30 + Panels.ROW * (4 + Math.max(1, Math.min(12, ships.size())) + (mine ? 3 : 0)));
        t.y = 50;
        t.write(color(f.owner), name(f));
        t.line(left);
        t.write(Panels.DIM, "Belongs to " + (f.owner == realm.player ? "you" : f.owner.name));
        t.line(left);
        t.write(Panels.DIM, String.format("Speed %d, %s", f.getSpeed(), f.targetFleet != null ? (f.mode == FleetMode.ATTACK ? "attacks " : "follows ") + name(f.targetFleet)
            : f.targetPlanet() != null ? (f.mode == FleetMode.ATTACK ? "attacks " : "flies to ") + f.targetPlanet().name() : f.waypoints.isEmpty() ? "stands still" : "flies"));
        t.line(left);
        int n = 0;
        for (Map.Entry<String, Integer> e : ships.entrySet()) {
            if (++n <= 12) {
                t.line(left);
                t.write(Color.WHITE, (knows(f, FleetKnowledge.FULL) ? e.getValue() + "  " : "") + e.getKey());
            }
        }
        if (ships.isEmpty()) {
            t.line(left);
            t.write(Panels.DIM, "Too far away to see its ships");
        }
        if (mine) {
            float top = t.y + 1.7f * Panels.ROW;
            t.button(left, top, null, () -> attack = !attack);
            t.write(attack ? Panels.BAD : Color.WHITE, "A    Attack...");
            t.button(left, top + Panels.ROW, null, f::stop);
            t.write(Color.WHITE, "S    Stop");
        }
    }

    // ---- mouse and keys ----

    /** The planet or fleet at a place of the map, or null; the nearest one that the player can see. */
    Planet planetAt(Vector3 w) {
        Planet best = null;
        double near = 1e9;
        for (Planet p : realm.world.planets.values()) {
            double d = Math.hypot(p.x - w.x, p.y - w.y);
            if (knows(p, PlanetKnowledge.VISIBLE) && d < Math.max(size(p) * .6, 12 * cam.zoom) && d < near) {
                best = p;
                near = d;
            }
        }
        return best;
    }

    Fleet fleetAt(Vector3 w, Fleet except) {
        Fleet best = null;
        double near = shipSize() * .55;
        for (Fleet f : realm.world.fleets.values()) {
            double d = Math.hypot(x(f) - w.x, y(f) - w.y);
            if (f != except && seen(f) && d < near) {
                best = f;
                near = d;
            }
        }
        return best;
    }

    void choose(Planet p, Fleet f) {
        planet = p;
        fleet = p == null ? f : null;
        attack = false;
    }

    /** A click that was no drag. */
    void click(Vector3 w, int button, boolean more) {
        view.note = "";
        boolean right = button == Input.Buttons.RIGHT;
        if (fleet != null && realm.mine(fleet) && (right || attack)) {
            order(w, more);
            return;
        }
        if (right) {
            choose(null, null);
            return;
        }
        Planet p = planetAt(w);
        Fleet f = fleetAt(w, null);
        long now = System.nanoTime();
        boolean twice = now - lastClick < 400_000_000L && p != null && p == planet;
        lastClick = now;
        if (twice) {
            open();
            return;
        }
        if (p != null && f != null) { // a fleet over a planet: the nearer one, and with the next click the other one
            boolean nearer = Math.hypot(x(f) - w.x, y(f) - w.y) < Math.hypot(p.x - w.x, p.y - w.y);
            if (fleet == f || !nearer && planet != p) {
                f = null;
            } else {
                p = null;
            }
        }
        choose(p, f);
    }

    /** Sends the chosen fleet. The same rules as in the old star map. */
    void order(Vector3 w, boolean more) {
        Planet p = planetAt(w);
        Fleet f = fleetAt(w, fleet);
        Player me = realm.player;
        f = attack && f != null && f.owner == me && p != null ? null : f; // the planet under it is meant
        if (!me.withinLimits(w.x, w.y, 0) || w.x < 0 || w.y < 0 || w.x > WIDTH || w.y > HEIGHT) {
            view.note = "Your fleets may not leave the marked part of the galaxy yet.";
        } else if (attack && f != null) {
            view.note = f.owner == me ? "That is your own fleet." : me.isStrongAlliance(f.owner) ? "They are your allies." : "";
            if (view.note.isEmpty()) {
                fleet.attack(f);
            }
        } else if (attack && p != null) {
            view.note = !knows(p, PlanetKnowledge.OWNER) ? "Nobody knows yet who lives there." : p.owner == null ? "Nobody lives there."
                : p.owner == me ? "That is your own planet." : me.isStrongAlliance(p.owner) ? "They are your allies." : "";
            if (view.note.isEmpty()) {
                fleet.attack(p);
            }
        } else if (attack) {
            view.note = "There is nothing to attack.";
        } else if (more) {
            fleet.moveNext(w.x, w.y);
        } else if (p != null) {
            fleet.moveTo(p);
        } else if (f != null) {
            fleet.follow(f);
        } else {
            fleet.moveTo(w.x, w.y);
        }
        attack = false;
    }

    /** Goes down to the chosen planet. */
    void open() {
        if (planet == null) {
            return;
        }
        if (open(planet)) {
            view.arrive(planet);
        } else {
            view.note = planet.name() + ": " + (planet.owner == null && knows(planet, PlanetKnowledge.OWNER) ? "there is nothing on it." : "you have not seen its surface yet.");
        }
    }

    boolean key(int key) {
        boolean lead = fleet != null && realm.mine(fleet);
        if (key == Input.Keys.ENTER) {
            open();
        } else if (key == Input.Keys.ESCAPE) {
            if (attack) {
                attack = false;
            } else {
                choose(null, null);
            }
        } else if (key == Input.Keys.A && lead) {
            attack = !attack;
        } else if (key == Input.Keys.S && lead) {
            fleet.stop();
        } else if (key == Input.Keys.TAB && !realm.player.ownFleets().isEmpty()) {
            List<Fleet> all = realm.player.ownFleets();
            choose(null, all.get((all.indexOf(fleet) + 1) % all.size()));
            cam.position.set(x(fleet), y(fleet), 0);
        } else {
            return false;
        }
        return true;
    }

    /** The wheel: what is under the mouse stays there. */
    void zoom(float turn, float x, float y) {
        float before = zoomTarget;
        zoomTarget = MathUtils.clamp(zoomTarget * (1 + turn * .1f), .025f, .85f);
        cam.position.x += (x - cam.viewportWidth / 2) * (before - zoomTarget);
        cam.position.y += (y - cam.viewportHeight / 2) * (before - zoomTarget);
    }
}
