import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector3;

import hu.openig.core.Location;
import hu.openig.mechanics.Rules;
import hu.openig.model.Building;
import hu.openig.model.BuildingType;
import hu.openig.model.PlanetStatistics;
import hu.openig.model.Tile;

import java.util.ArrayList;
import java.util.List;

/** Building on a planet of the player: the list of buildings, the one in the hand, the selected one, money and supplies. */
class Panels {
    static final int ROW = 19, TOP = 110, WIDE = 290;
    static final Color GOOD = new Color(.55f, .95f, .6f, 1), BAD = new Color(1, .48f, .4f, 1), DIM = new Color(.55f, .57f, .62f, 1);

    /** What the old game calls the main use of a building, where that is no good English. */
    static final java.util.Map<String, String> GIVES = java.util.Map.of("house", "Homes", "credit", "Income a day", "multiply", "Trade times", "hospital", "Patients",
        "spaceship", "Ships", "weapon", "Weapons", "ai", "AI research", "mechanical", "Mechanics", "gun", "Guns");

    /** A line that can be clicked. x, y from the upper left corner of the window. */
    static class Button {
        float x, y;
        Runnable action;
        BuildingType type;
    }

    final ColonyTest view;
    final List<Button> buttons = new ArrayList<>();
    /** The panels in the pictures of the check, too. */
    boolean show;
    /** The list of buildings is open. */
    boolean open;
    /** What will be built with the next click. */
    BuildingType hand;
    Building selected;
    float speed = 1;
    PlanetStatistics now;
    int steps = -1;

    Panels(ColonyTest view) {
        this.view = view;
    }

    void reset() {
        open = false;
        hand = null;
        selected = null;
        steps = -1;
        view.battle.choice = null;
    }

    Rules rules() {
        return view.colony.rules;
    }

    // ---- what the player does ----

    void take(BuildingType t) {
        String no = rules().refusal(t);
        view.note = no == null ? "" : t.name + ": " + no;
        if (no == null) {
            open = false;
            selected = null;
            hand = t;
            view.colony.wanted = t;
            if (!view.regions.containsKey(ColonyTest.key(picture(t)))) {
                view.load();
            }
        }
    }

    Tile picture(BuildingType t) {
        return t.tileset.get(rules().planet.race).normal;
    }

    /** A click on the map: puts the building down or selects one. */
    void map(Vector3 w) {
        view.note = "";
        open = false;
        if (hand == null) {
            selected = view.house(w);
            return;
        }
        String no = view.colony.build(hand, Colony.around(hand, rules().planet.race, ColonyTest.cell(w)));
        if (no != null) {
            view.note = hand.name + ": " + no;
        } else if (!Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) && !Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT) || rules().refusal(hand) != null) {
            hand = null;
        }
        steps = -1;
    }

    /** True when the click hit a line of a panel. */
    boolean click(int x, int y) {
        for (Button b : new ArrayList<>(buttons)) {
            if (x >= b.x && x < b.x + WIDE && y >= b.y && y < b.y + ROW) {
                b.action.run();
                steps = -1;
                return true;
            }
        }
        return open && x < columns() * WIDE && y >= TOP - ROW; // between the lines
    }

    boolean key(int key) {
        if (key == Input.Keys.ESCAPE) {
            reset();
        } else if (key == Input.Keys.B) {
            boolean was = open;
            reset();
            open = !was && rules().mine();
        } else if (selected != null && key == Input.Keys.U) {
            upgrade();
        } else if (selected != null && key == Input.Keys.H) {
            repair();
        } else if (selected != null && key == Input.Keys.O) {
            turn();
        } else if (selected != null && (key == Input.Keys.FORWARD_DEL || key == Input.Keys.BACKSPACE)) {
            demolish();
        } else {
            return false;
        }
        steps = -1;
        return true;
    }

    void upgrade() {
        Building b = selected;
        view.note = view.colony.upgrade(b) ? "" : !b.canUpgrade() ? "There is no higher level." : b.isConstructing() ? "It must be finished first."
            : b.isSeverlyDamaged() ? "It must be repaired first." : "Not enough money.";
    }

    void repair() {
        selected.repairing = selected.isDamaged() && !selected.repairing;
    }

    void turn() {
        view.colony.turn(selected, !selected.enabled);
    }

    void demolish() {
        view.effects.dust(selected);
        view.colony.demolish(selected);
        selected = null;
    }

    // ---- drawing ----

    String help() {
        return rules() == null ? "" : "B: build    Click: select or put down    Shift+click: put down more    Right click or Esc: cancel    U: upgrade    H: repair    O: on/off    Backspace: demolish";
    }

    /** On the map: the floor of the selected building, or the building in the hand with its road. */
    void world() {
        if (rules() == null || hand == null && selected == null) {
            return;
        }
        ShapeRenderer s = view.shapes;
        Location at = null;
        boolean ok = false;
        if (hand != null) {
            at = Colony.around(hand, rules().planet.race, ColonyTest.cell(view.cam.unproject(mouse())));
            ok = rules().planet.canPlace(hand.id, rules().planet.race, at.x, at.y);
        }
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        s.setProjectionMatrix(view.cam.combined);
        s.begin(ShapeRenderer.ShapeType.Filled);
        if (hand != null) {
            Tile t = picture(hand);
            for (int x = at.x - 1; x <= at.x + t.width; x++) {
                for (int y = at.y + 1; y >= at.y - t.height; y--) {
                    boolean free = view.colony.surface.placement.canPlaceBuilding(x, y);
                    boolean road = x < at.x || x == at.x + t.width || y > at.y || y == at.y - t.height;
                    s.setColor(free ? .3f : 1, free ? .9f : .25f, free ? .6f : .2f, free && road ? .22f : .42f);
                    float px = ColonyTest.px(x, y);
                    float py = ColonyTest.py(x, y);
                    s.triangle(px + 1, py + 12, px + 30, py + 1, px + 57, py + 15);
                    s.triangle(px + 1, py + 12, px + 57, py + 15, px + 28, py + 26);
                }
            }
        } else if (view.colony.houses.contains(selected)) {
            float[] c = view.houses[view.colony.houses.indexOf(selected)].corners;
            s.setColor(.35f, .9f, 1, .9f);
            for (int i = 0; i < 8; i += 2) {
                s.rectLine(c[i], c[i + 1], c[(i + 2) % 8], c[(i + 3) % 8], 2.4f * view.cam.zoom);
            }
        }
        s.end();
        if (hand != null) {
            ColonyTest.Block b = view.block(picture(hand), at);
            view.batch.setProjectionMatrix(view.cam.combined);
            view.batch.begin();
            float k = .8f;
            view.batch.setColor(k * (ok ? .8f : 1), k * (ok ? 1 : .45f), k * (ok ? .92f : .4f), k);
            view.batch.draw(b.image, b.x, b.y, b.w, b.h);
            view.batch.end();
        }
    }

    /** Where the mouse is; the check puts it somewhere else. */
    Vector3 pointer;

    Vector3 mouse() {
        return pointer == null ? new Vector3(Gdx.input.getX(), Gdx.input.getY(), 0) : pointer.cpy();
    }

    /** Lines of text, one below the other. */
    float x, y;

    /** Writes a piece of a line and moves to its end. y from the top. */
    void write(Color c, String text) {
        BitmapFont f = view.font;
        f.setColor(c);
        x += f.draw(view.batch, text, x, view.hud.viewportHeight - y).width;
        f.setColor(Color.WHITE);
    }

    void box(float bx, float by, float w, float h) {
        view.batch.setColor(.02f, .03f, .05f, .84f);
        view.batch.draw(view.white, bx, view.hud.viewportHeight - by - h, w, h);
        view.batch.setColor(Color.WHITE);
    }

    void button(float bx, float by, BuildingType type, Runnable action) {
        Button b = new Button();
        b.x = bx;
        b.y = by;
        b.type = type;
        b.action = action;
        buttons.add(b);
        Vector3 m = mouse();
        if (m.x >= bx && m.x < bx + WIDE && m.y >= by && m.y < by + ROW) {
            view.batch.setColor(.12f, .2f, .28f, .9f);
            view.batch.draw(view.white, bx, view.hud.viewportHeight - by - ROW, WIDE, ROW);
            view.batch.setColor(Color.WHITE);
        }
        x = bx + 10;
        y = by + 3;
    }

    void draw() {
        buttons.clear();
        if (view.battle.choice != null) {
            view.battle.list();
        }
        if (rules() == null || view.colony.war.fighting()) {
            return;
        }
        if (!rules().mine()) {
            view.note = "You have lost this planet.";
            open = false;
            hand = null;
            selected = null;
            return;
        }
        if (steps != view.colony.steps || now == null) {
            steps = view.colony.steps;
            now = rules().planet.getStatistics();
        }
        supplies();
        if (open) {
            choice();
        }
        if (selected != null && view.colony.houses.contains(selected)) {
            details(selected);
        }
    }

    void supplies() {
        double people = rules().planet.population();
        box(0, 70, view.hud.viewportWidth, 22);
        x = 12;
        y = 75;
        write(Color.WHITE, String.format("%,d cr (+%,.0f a day)   ", rules().player.money(), rules().planet.taxIncome() + rules().planet.tradeIncome() + rules().others));
        need("Energy", now.energyDemand, now.energyAvailable);
        need("Workers", now.workerDemand, people);
        need("Homes", people, now.houseAvailable);
        need("Food", people, now.foodAvailable);
        need("Hospital", people, now.hospitalAvailable);
        need("Police", people, now.policeAvailable);
        write(rules().planet.morale() < 40 ? BAD : Color.WHITE, String.format("Morale %.0f%%", rules().planet.morale()));
        if (speed > 1) {
            write(GOOD, "    FAST");
        }
    }

    void need(String name, double needed, double there) {
        write(Color.WHITE, name + " ");
        write(there < needed ? BAD : GOOD, String.format("%,.0f / %,.0f   ", needed, there));
    }

    int lines() {
        return Math.max(1, (int) (view.hud.viewportHeight - TOP - 70) / ROW);
    }

    int columns() {
        return (view.colony.choice().size() + lines() - 1) / lines();
    }

    void choice() {
        List<BuildingType> all = view.colony.choice();
        box(0, TOP - ROW + 4, columns() * WIDE, Math.min(lines(), all.size()) * ROW + ROW + 4);
        x = 10;
        y = TOP - ROW + 9;
        write(DIM, "Click what you want to build");
        for (int i = 0; i < all.size(); i++) {
            BuildingType t = all.get(i);
            String no = rules().refusal(t);
            button(i / lines() * WIDE, TOP + 4 + i % lines() * ROW, t, () -> take(t));
            write(no == null ? Color.WHITE : DIM, t.name);
            x = i / lines() * WIDE + 175;
            write(no == null ? GOOD : rules().planet.canBuild(t) ? BAD : DIM, String.format("%,d cr", t.cost));
        }
    }

    void details(Building b) {
        float left = view.hud.viewportWidth - WIDE;
        box(left, TOP - ROW + 4, WIDE, 15 * ROW);
        x = left + 10;
        y = TOP - ROW + 10;
        write(Color.WHITE, b.type.name + (b.upgradeLevel > 0 ? ", level " + b.upgradeLevel + " of " + b.type.upgrades.size() : ""));
        double works = b.getEfficiency();
        line(left);
        if (b.isConstructing()) {
            write(GOOD, String.format("Being built: %d%%", 100L * b.buildProgress / b.type.hitpoints));
        } else {
            write(b.enabled && works > .99 ? GOOD : BAD, !b.enabled ? "Switched off" : b.isSeverlyDamaged() ? "Too damaged to work" : String.format("Works at %.0f%%", 100 * works));
        }
        line(left);
        write(b.isDamaged() ? BAD : DIM, String.format("Condition %.0f%%%s", 100 * b.health(), b.repairing ? ", is being repaired" : ""));
        line(left);
        int energy = (int) b.getResource("energy");
        write(DIM, energy > 0 ? String.format("Gives %,d of %,d energy", b.getEnergy(), energy) : String.format("Gets %,d of %,d energy", -b.assignedEnergy, -energy));
        line(left);
        write(DIM, String.format("Has %,d of %,d workers", -b.assignedWorker, -b.getWorkers()));
        line(left);
        if (b.type.primary != null && b.hasResource(b.type.primary) && !b.type.primary.equals("energy")) {
            write(DIM, String.format("%s: %,.0f of %,.0f", GIVES.getOrDefault(b.type.primary, b.type.primary.substring(0, 1).toUpperCase() + b.type.primary.substring(1)), b.getPrimary(), b.getResource(b.type.primary)));
        }
        float top = y + 2 * ROW - 3;
        button(left, top, null, this::upgrade);
        write(rules().canUpgrade(b) ? Color.WHITE : DIM, b.canUpgrade() ? String.format("U    Upgrade for %,d cr", b.type.cost) : "U    Highest level");
        button(left, top + ROW, null, this::repair);
        write(b.isDamaged() ? Color.WHITE : DIM, b.repairing ? "H    Stop the repair" : "H    Repair");
        button(left, top + 2 * ROW, null, this::turn);
        write(Color.WHITE, b.enabled ? "O    Switch off" : "O    Switch on");
        button(left, top + 3 * ROW, null, this::demolish);
        write(Color.WHITE, String.format("Backspace    Demolish, %,d cr back", b.sellPrice()));
    }

    void line(float left) {
        x = left + 10;
        y += ROW;
    }
}
