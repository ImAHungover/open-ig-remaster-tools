import hu.openig.core.Location;
import hu.openig.core.Pair;
import hu.openig.core.Pathfinding;
import hu.openig.core.RoadType;
import hu.openig.mechanics.Rules;
import hu.openig.model.Building;
import hu.openig.model.BuildingModel;
import hu.openig.model.BuildingType;
import hu.openig.model.GalaxyModel;
import hu.openig.model.GroundwarObject;
import hu.openig.model.PlainTile;
import hu.openig.model.PlanetSurface;
import hu.openig.model.PlanetType;
import hu.openig.model.ResearchType;
import hu.openig.model.Resource;
import hu.openig.model.SurfaceEntity;
import hu.openig.model.SurfaceEntityType;
import hu.openig.model.Tile;
import hu.openig.model.TileSet;
import hu.openig.model.Upgrade;
import hu.openig.utils.XElement;

import java.awt.Point;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** One colony, a planet of a saved game or the showcase city, with the old game's rules and data. Knows nothing about drawing. */
class Colony {
    static final File ROOT = new File(System.getProperty("game", ".."));
    static final File DATA = new File(ROOT, "open-ig/data/generic/campaign/main");
    /** The saved games of the player; they are only read. */
    static final File SAVES = new File(System.getProperty("saves",
        System.getProperty("user.home") + "/Documents/Games/Open-Imperium-Galactica/Documents/save/default"));
    static final String TECH = "human";
    /** The buildings of the showcase city. */
    static final String[] BUILDINGS = { "ColonyHub", "TradeCenter", "FusionPlant", "Stadium", "PoliceStation", "Bank",
        "Park", "MilitarySpaceport", "Hospital", "Church", "RadarTelescope", "NuclearPlant", "Arcology", "MesonProjector" };
    /** What the attackers want. It stands at the edge of the city, with open ground in front. */
    static final String TARGET = "FusionPlant";
    /** The cells where the attackers appear. */
    static final int[][] ATTACKERS = { { 0, -57 }, { 2, -56 }, { 0, -55 }, { 3, -54 }, { -2, -58 } };
    static final int DEFENDERS = 6;
    /** The pictures a tank has for turning. */
    static final int TANK_ANGLES = 16;

    final String name;
    final PlanetSurface surface = new PlanetSurface();
    /** All buildings; their place in this list is their number on the screen. */
    final List<Building> houses = new ArrayList<>();
    /** The picture of each tile. */
    final Map<Tile, File> images = new HashMap<>();
    /** Night light pictures, by building or road tile. */
    final Map<Tile, File> lights = new HashMap<>();
    /** Paved ground in place of rocks and trees. */
    final Tile pavement = tile(1, 1, "colony/tile_1x1_pavement");
    /** The defenders first, then the attackers. The dead stay in the list until the next battle. */
    final List<Tank> tanks = new ArrayList<>();
    final List<Shot> shots = new ArrayList<>();
    final XElement medium = medium();
    Building target;
    /** From the start of a battle until one side has lost. */
    boolean fighting;
    /** How the last battle ended. */
    String result = "";
    int fired;
    Show show = new Show() { };
    /** Building, money and energy on a planet of the player; null everywhere else. */
    Rules rules;
    BuildingModel model;
    /** What the player wants to build next: its picture must be there before it stands anywhere. */
    BuildingType wanted;
    /** The most buildings that can be shown. */
    static final int MOST = 64;
    /** The part of the next step of the old rules that has passed, and their steps since the first midnight. */
    double clock;
    int steps;

    /** Whoever draws the battle hears here what happens. */
    interface Show {
        default void fired(Shot s) { }

        default void hit(Shot s) { }

        default void died(Tank t) { }

        default void fell(Building b) { }
    }

    /** A shell on its way. As in the old game it never misses; it only takes a moment to arrive. */
    static class Shot {
        Tank from, tank;
        Building building;
        double x0, y0, x1, y1, age, time;
        int number;
    }

    /** The showcase city, with tanks and a battle. */
    Colony() throws Exception {
        name = "Showcase city";
        surface("earth", 1);
        BuildingModel bm = buildings(Collections.singleton(TECH));
        // The old game takes a tenth of the price in a battle: a power plant is then stronger than a fortress and one tank
        // shoots at it for six minutes. So the target gets the strength of barracks.
        bm.buildings.values().forEach(t -> t.hitpoints = t.id.equals(TARGET) ? 900 : t.hitpoints / 10);
        int id = 0;
        for (String type : BUILDINGS) {
            place(new Building(++id, bm.buildings.get(type), TECH));
        }
        surface.placeRoads(TECH, bm);
        surface.buildings.iterable().forEach(houses::add);
        target = houses.stream().filter(b -> b.type.id.equals(TARGET)).findFirst().get();
        defenders();
    }

    /** A planet of a saved game. */
    Colony(XElement planet) throws Exception {
        name = planet.get("id");
        surface(planet.get("surface-type"), planet.getInt("surface-variant"));
        Set<String> races = new HashSet<>();
        races.add(planet.get("race"));
        for (XElement b : planet.childrenWithName("building")) {
            races.add(b.get("race"));
        }
        model = buildings(races);
        PlainTile.load(surface, model, planet);
        surface.buildings.iterable().forEach(houses::add);
        surface.features.removeIf(f -> surface.surfaceCells.hasPavement(f.location));
        for (Map.Entry<Location, SurfaceEntity> e : surface.basemap.entrySet()) {
            if (surface.surfaceCells.hasPavement(e.getKey())) {
                SurfaceEntity se = new SurfaceEntity();
                se.type = SurfaceEntityType.BASE;
                se.tile = pavement;
                e.setValue(se);
            }
        }
        if (planet.get("owner").equals(planet.parent.get("player"))) {
            for (XElement p : planet.parent.childrenWithName("player")) {
                if (p.get("id").equals(planet.get("owner"))) {
                    Set<String> known = new HashSet<>();
                    for (XElement t : p.childElement("available").children()) {
                        known.add(t.get("id"));
                    }
                    for (BuildingType t : model.buildings.values()) { // what has been researched needs no research any more
                        t.research = t.research == null || known.contains(t.research.id) || houses.stream().anyMatch(b -> b.type == t) ? null : t.research;
                    }
                }
            }
            rules = new Rules(planet, surface, model, XElement.parseXML(new File(DATA, "galaxy.xml")));
        }
    }

    // ---- building ----

    /** What can be built on this planet at all, in the order of the old game. */
    List<BuildingType> choice() {
        List<BuildingType> all = new ArrayList<>();
        for (BuildingType t : model.buildings.values()) {
            Set<String> except = t.raceExcept.getOrDefault(rules.planet.race, t.except);
            if (t.tileset.containsKey(rules.planet.race) && t.research == null && !except.contains(rules.planet.type.type)) {
                all.add(t);
            }
        }
        return all;
    }

    /** The cell for a building whose middle is here. */
    static Location around(BuildingType t, String race, Location middle) {
        Tile n = t.tileset.get(race).normal;
        return Location.of(middle.x - n.width / 2, middle.y + n.height / 2);
    }

    /** Builds here, or says why not. */
    String build(BuildingType t, Location at) {
        String no = rules.refusal(t);
        if (no == null && !rules.planet.canPlace(t.id, rules.planet.race, at.x, at.y)) {
            no = "It can't stand here.";
        }
        if (no == null && surface.buildings.size() >= MOST) {
            no = "This view shows " + MOST + " buildings at most.";
        }
        if (no == null) {
            rules.planet.build(t.id, rules.planet.race, at.x, at.y);
            rules.share();
        }
        return no;
    }

    /** The building on this cell, or null. */
    Building at(Location l) {
        SurfaceEntity se = surface.buildingmap.get(l);
        return se == null ? null : se.building;
    }

    boolean upgrade(Building b) {
        boolean done = rules.canUpgrade(b) && rules.planet.upgrade(b, b.upgradeLevel + 1);
        rules.share();
        return done;
    }

    void demolish(Building b) {
        rules.planet.demolish(b);
        rules.share();
    }

    void turn(Building b, boolean on) {
        b.enabled = on;
        rules.share();
    }

    /** Lets a part of a day pass for the old rules. */
    void pass(double days) {
        if (rules != null) {
            for (clock += days * Rules.STEPS_A_DAY; clock >= 1; clock--) {
                rules.step(++steps % Rules.STEPS_A_DAY == 0);
            }
        }
    }

    /** Changes when a building comes or goes, is finished or switched: then the picture must be put together again. */
    int look() {
        int h = 0;
        for (Building b : surface.buildings.iterable()) {
            h = h * 31 + b.id * 4 + (b.isConstructing() ? 0 : 2) + (b.enabled ? 1 : 0);
        }
        return h;
    }

    /** All saved games, the newest first. */
    static List<File> saves() {
        File[] found = SAVES.listFiles((d, n) -> n.endsWith(".xml.gz"));
        List<File> all = new ArrayList<>(found == null ? Collections.emptyList() : java.util.Arrays.asList(found));
        all.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return all;
    }

    /** The settled planets of a saved game: those of the player first. */
    static List<XElement> planets(File save) throws Exception {
        XElement world = XElement.parseXMLGZ(save);
        String player = world.get("player");
        List<XElement> all = new ArrayList<>();
        for (XElement p : world.childrenWithName("planet")) {
            if (p.has("owner") && p.childElement("building") != null) {
                all.add(p);
            }
        }
        all.sort(java.util.Comparator.comparing((XElement p) -> p.get("owner").equals(player) ? "" : p.get("owner")).thenComparing(p -> p.get("id")));
        return all;
    }

    static XElement medium() throws Exception {
        XElement units = XElement.parseXML(new File(DATA, "battle.xml")).childElement("ground-vehicles");
        XElement found = null;
        for (XElement u : units.childrenWithName("tech")) {
            found = u.get("id").equals("MediumTank") ? u : found;
        }
        return found;
    }

    /** Repairs the tanks of the colony and replaces the lost ones. */
    void defenders() {
        tanks.removeIf(t -> t.side == 1 || t.hp <= 0);
        for (Tank t : tanks) {
            t.hp = t.maxHp;
            t.prey = null;
            t.guard = false;
        }
        while (tanks.size() < DEFENDERS) {
            tanks.add(new Tank(0, parking()));
        }
    }

    /** Starts a new battle, also in the middle of another one. */
    void battle() {
        defenders();
        shots.clear();
        for (Building b : surface.buildings.iterable()) {
            b.hitpoints = b.type.hitpoints;
        }
        for (int[] a : ATTACKERS) {
            Location at = Location.of(a[0], a[1]);
            for (int i = 1; !isPassable(at, null); i++) {
                at = Location.of(a[0] + i, a[1]);
            }
            tanks.add(new Tank(1, at));
        }
        fighting = true;
        result = "";
    }

    long alive(int side) {
        return tanks.stream().filter(t -> t.side == side && t.hp > 0).count();
    }

    void damage(Building b, int points) {
        if (b.hitpoints > 0) {
            b.hitpoints = Math.max(0, b.hitpoints - points);
            if (b.hitpoints == 0) {
                show.fell(b);
            }
        }
    }

    /** How far the next living tank is; far away in peace. */
    double danger(Location l) {
        double d = 99;
        for (Tank t : tanks) {
            if (fighting && t.hp > 0) {
                d = Math.min(d, Math.hypot(t.x - l.x, t.y - l.y));
            }
        }
        return d;
    }

    /** The HD picture if there is one, else the 1996 picture. */
    static File image(String name) {
        File hd = new File(ROOT, "assets-hd/images/generic/" + name + ".png");
        return hd.exists() ? hd : new File(ROOT, "open-ig/images/generic/" + name + ".png");
    }

    /** The sharper picture from make_details.py if there is one. */
    static File detail(File f) {
        File d = new File("details/" + f.getParentFile().getName() + "_" + f.getName());
        return d.exists() ? d : f;
    }

    /** Width and height of a PNG picture, from its first bytes. */
    static int[] size(File png) {
        try (java.io.DataInputStream in = new java.io.DataInputStream(new java.io.FileInputStream(png))) {
            in.readFully(new byte[16]);
            return new int[] { in.readInt(), in.readInt() };
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(png + ": " + ex.getMessage(), ex);
        }
    }

    final Tile tile(int width, int height, String name) {
        int[] size = size(image(name));
        int scale = Math.max(1, Math.round((float) size[0] / ((width - 1) * 30 + (height - 1) * 28 + 56))); // as in Tile
        Tile t = new PlainTile(width, height, size[0] / scale, size[1] / scale);
        images.put(t, image(name));
        File light = image(name + "_lights");
        if (light.exists()) {
            lights.put(t, light);
        }
        return t;
    }

    /** Loads the map with only the tiles that it uses. */
    void surface(String type, int variant) throws Exception {
        XElement map = XElement.parseXML(new File(DATA, "surfaces/" + type + "_" + variant + ".xml"));
        Map<String, Set<Integer>> used = new HashMap<>();
        for (XElement t : map.childElement("surface").childrenWithName("tile")) {
            used.computeIfAbsent(t.get("type"), k -> new HashSet<>()).add(t.getInt("id"));
        }
        GalaxyModel gm = new GalaxyModel(null);
        for (XElement p : XElement.parseXML(new File(DATA, "galaxy.xml")).childElement("planets").childrenWithName("planet")) {
            if (used.containsKey(p.get("type"))) {
                PlanetType pt = new PlanetType();
                pt.type = p.get("type");
                gm.planetTypes.put(pt.type, pt);
                XElement ts = p.childElement("tileset");
                for (XElement e : ts.children()) {
                    int from = e.name.equals("tile") ? e.getInt("id") : e.getInt("start");
                    int to = e.name.equals("tile") ? from : e.getInt("end");
                    for (int i = from; i <= to; i++) {
                        if (used.get(pt.type).contains(i)) {
                            pt.tiles.put(i, tile(e.getInt("width", 1), e.getInt("height", 1), String.format(ts.get("pattern"), i)));
                        }
                    }
                }
            }
        }
        surface.parseMap(map, gm, null, null);
    }

    /** The building types and roads of these peoples. */
    BuildingModel buildings(Set<String> races) throws Exception {
        XElement xml = XElement.parseXML(new File(DATA, "buildings.xml"));
        BuildingModel bm = new BuildingModel(null, false, races);
        Map<String, String> names = new HashMap<>();
        for (XElement e : XElement.parseXML(new File(ROOT, "open-ig/data/en/labels.xml")).childrenWithName("entry")) {
            if (e.get("key").startsWith("buildings.")) {
                names.put(e.get("key"), e.content);
            }
        }
        for (String race : races) {
            loadRoads(xml, bm, race);
        }
        for (XElement b : xml.childrenWithName("building")) {
            BuildingType bt = new BuildingType();
            bt.id = b.get("id");
            bt.name = names.get(b.get("name"));
            bt.scaffoldings = Collections.emptyMap();
            XElement build = b.childElement("build");
            bt.cost = build.getInt("cost");
            bt.hitpoints = bt.cost;
            bt.kind = build.get("kind");
            bt.limit = build.get("limit").equals("*") ? Integer.MAX_VALUE : build.getInt("limit");
            bt.except.addAll(list(build.get("except", "")));
            if (build.has("research")) {
                bt.research = new ResearchType();
                bt.research.id = build.get("research");
            }
            resources(b.childElement("operation"), bt.resources);
            for (XElement r : b.childElement("operation").childrenWithName("resource")) {
                bt.primary = r.get("display", "false").equals("true") ? r.get("type") : bt.primary;
            }
            for (XElement u : b.childElement("upgrades").childrenWithName("upgrade")) {
                Upgrade up = new Upgrade();
                resources(u, up.resources);
                bt.upgrades.add(up);
            }
            for (XElement t : b.childElement("graphics").childrenWithName("tech")) {
                if (races.contains(t.get("id")) && !t.getBoolean("skirmish-only", false)) {
                    if (t.has("except")) {
                        bt.raceExcept.put(t.get("id"), new HashSet<>(list(t.get("except"))));
                    }
                    TileSet ts = new TileSet();
                    ts.normal = tile(t.getInt("width"), t.getInt("height"), t.get("image"));
                    bt.tileset.put(t.get("id"), ts);
                }
            }
            bm.buildings.put(bt.id, bt);
        }
        return bm;
    }

    static List<String> list(String text) {
        return text.isEmpty() ? Collections.emptyList() : java.util.Arrays.asList(text.trim().split("\\s*,\\s*"));
    }

    static void resources(XElement from, Map<String, Resource> to) {
        for (XElement e : from.childrenWithName("resource")) {
            Resource r = new Resource();
            r.type = e.get("type");
            r.amount = Float.parseFloat(e.content);
            to.put(r.type, r);
        }
    }

    void loadRoads(XElement xml, BuildingModel bm, String race) {
        XElement roads = xml.childElement("roads");
        Map<RoadType, Tile> tiles = new HashMap<>();
        Map<Tile, RoadType> types = new HashMap<>();
        for (XElement e : roads.childrenWithName("layout")) {
            RoadType rt = RoadType.getByIndex(e.getInt("index"));
            String name = String.format(roads.childElement("graphics").get("base"), race, e.get("id"));
            Tile t = tile(1, 1, name);
            tiles.put(rt, t);
            types.put(t, rt);
        }
        bm.roadTiles.put(race, tiles);
        bm.tileRoads.put(race, types);
    }

    /** Find a free place near the middle, with a one cell border for the road. */
    void place(Building b) {
        Tile t = b.tileset.normal;
        Point p = surface.placement.findLocation(t.width + 2, t.height + 2);
        if (p == null) {
            throw new IllegalStateException("No room for " + b.type.id);
        }
        b.location = Location.of(p.x + 1, p.y - 1);
        b.hitpoints = b.type.hitpoints;
        b.buildProgress = b.type.hitpoints;
        surface.placeBuilding(t, b.location.x, b.location.y, b);
    }

    boolean isRoad(Location l) {
        SurfaceEntity se = surface.buildingmap.get(l);
        return se != null && se.type == SurfaceEntityType.ROAD;
    }

    /** A road cell in front of the colony hub, away from the other tanks. */
    Location parking() {
        Building hub = surface.buildings.iterable().iterator().next();
        int first = 1 + 2 * tanks.size();
        for (int i = 0; i < 400; i++) { // to the right of the last tank, then from the left end of the road
            Location l = Location.of(hub.location.x + (i < 200 ? first + i : first + i - 400), hub.location.y - hub.tileset.normal.height);
            if (isRoad(l) && isPassable(l, null)) {
                return l;
            }
        }
        throw new IllegalStateException("No free road at the colony hub");
    }

    boolean isPassable(Location l, Tank who) {
        if (!surface.placement.canPlaceBuilding(l.x, l.y)) {
            return false;
        }
        for (Tank t : tanks) {
            if (t != who && t.occupies(l)) {
                return false;
            }
        }
        return true;
    }

    void update(float seconds) {
        for (Tank t : tanks) {
            t.update(seconds);
        }
        for (Shot s : new ArrayList<>(shots)) {
            s.age += seconds;
            if (s.tank != null) {
                s.x1 = s.tank.x;
                s.y1 = s.tank.y;
            }
            if (s.age >= s.time) {
                shots.remove(s);
                show.hit(s);
                if (s.building != null) {
                    damage(s.building, s.from.damage);
                } else if (s.tank.hp > 0) {
                    s.tank.hp -= s.from.damage;
                    if (s.tank.hp <= 0) {
                        s.tank.path.clear();
                        show.died(s.tank);
                    }
                }
            }
        }
        if (fighting && alive(1) == 0) {
            fighting = false;
            result = target.hitpoints > 0 ? "The attack is beaten back." : "The attackers are destroyed, but the fusion plant is lost.";
        } else if (fighting && alive(0) == 0 && target.hitpoints <= 0) {
            fighting = false;
            result = "The colony has lost the fusion plant and all its tanks.";
        }
    }

    /** Moves and fights like the old GroundwarManager: turn on the spot, then drive from cell to cell, or stop and fire. */
    class Tank {
        /** 0 = the colony, 1 = the attackers. */
        final int side;
        final int maxHp, damage;
        /** In cells. */
        final double range;
        /** Seconds from shot to shot. */
        final double delay;
        int hp;
        /** The enemy the player has chosen. */
        Tank prey;
        /** Stay where the player has sent it. */
        boolean guard;
        /** Seconds until the gun is loaded, and until the next look at the map. */
        double load, think;
        /** Seconds since it was destroyed. */
        double dead;
        /** Cells per second. */
        final double speed;
        /** Radians per second. */
        final double turnSpeed;
        double x, y, angle;
        List<Location> path = new ArrayList<>();

        Tank(int side, Location at) {
            this.side = side;
            maxHp = medium.getInt("hp");
            hp = maxHp;
            damage = medium.getInt("damage");
            range = medium.getDouble("max-range");
            delay = medium.getInt("delay") / 1000d + .5; // the old game also waits for its five fire pictures
            speed = 1000d / medium.getInt("movement-speed") / 28;
            turnSpeed = 2 * Math.PI * medium.getInt("rotation-time") / TANK_ANGLES / 100 * 10;
            think = tanks.size() * .11; // so that they do not all search their way in the same frame
            angle = side == 1 ? Math.PI : 0;
            x = at.x;
            y = at.y;
        }

        Location cell() {
            return Location.of((int) Math.round(x), (int) Math.round(y));
        }

        boolean occupies(Location l) {
            return hp > 0 && (cell().equals(l) || (!path.isEmpty() && path.get(0).equals(l)));
        }

        /** The free cell nearest to this one: the search looks at the whole map when it can never arrive. */
        Location free(Location goal) {
            Location best = goal;
            double nearest = 1e9;
            for (int r = 0; r < 12 && nearest == 1e9; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dy = -r; dy <= r; dy++) {
                        Location l = Location.of(goal.x + dx, goal.y + dy);
                        double d = Math.hypot(dx, dy) + .1 * Math.hypot(l.x - x, l.y - y);
                        if (Math.max(Math.abs(dx), Math.abs(dy)) == r && d < nearest && isPassable(l, this)) {
                            nearest = d;
                            best = l;
                        }
                    }
                }
            }
            return best;
        }

        /** The player sends it somewhere. */
        void order(Location l) {
            prey = null;
            guard = true;
            goTo(l);
        }

        /** The player picks its enemy. */
        void hunt(Tank enemy) {
            prey = enemy;
            guard = false;
            think = 0;
        }

        double distance(Tank t) {
            return Math.hypot(t.x - x, t.y - y);
        }

        /** The nearest living enemy that is not further away than this. */
        Tank nearest(double max) {
            Tank best = null;
            for (Tank t : tanks) {
                if (t.side != side && t.hp > 0 && distance(t) <= max) {
                    max = distance(t);
                    best = t;
                }
            }
            return best;
        }

        /** Fires at whoever is in range, else looks for a way to the enemy. True when it stands still for that. */
        boolean fight(double seconds) {
            load -= seconds;
            think -= seconds;
            if (!fighting) {
                return false;
            }
            Tank enemy = prey != null && prey.hp > 0 && distance(prey) <= range ? prey : nearest(range);
            Building b = target;
            // the nearest wall, a little to the side each time
            double wx = Math.max(b.location.x, Math.min(b.location.x + b.tileset.normal.width - 1, x + fired % 3 - 1));
            double wy = Math.max(b.location.y - b.tileset.normal.height + 1, Math.min(b.location.y, y + fired / 3 % 3 - 1));
            boolean wall = enemy == null && side == 1 && b.hitpoints > 0 && Math.hypot(wx - x, wy - y) <= range;
            if (enemy == null && !wall) {
                boolean alarm = side == 1 || prey != null || target.hitpoints < target.type.hitpoints;
                if (think <= 0 && !guard && alarm) {
                    think = 1.5;
                    Tank next = prey != null && prey.hp > 0 ? prey : nearest(99);
                    if (side == 1 && b.hitpoints > 0) {
                        goTo(Location.of(b.location.x + b.tileset.normal.width / 2, b.location.y - b.tileset.normal.height));
                    } else if (next != null) {
                        goTo(next.cell());
                    }
                }
                return false;
            }
            if (!path.isEmpty()) {
                if (!guard) { // an order of the player comes first, everybody else stops at the next cell
                    path.subList(1, path.size()).clear();
                }
                return false;
            }
            double tx = wall ? wx : enemy.x;
            double ty = wall ? wy : enemy.y;
            if (turn(tx - x, ty - y, seconds) > 0 && load <= 0) {
                load = delay;
                Shot s = new Shot();
                s.from = this;
                s.tank = enemy;
                s.building = wall ? b : null;
                s.x0 = x;
                s.y0 = y;
                s.x1 = tx;
                s.y1 = ty;
                s.time = Math.hypot(tx - x, ty - y) / 13;
                s.number = fired++;
                shots.add(s);
                show.fired(s);
            }
            return true;
        }

        /** Turns towards a direction on the map and returns the time that is left. */
        double turn(double dx, double dy, double seconds) {
            double want = Math.atan2(Tile.toScreenY(dx, dy), Tile.toScreenX(dx, dy));
            double diff = Math.IEEEremainder(want - angle, 2 * Math.PI);
            double turn = Math.min(Math.abs(diff), turnSpeed * seconds);
            angle += Math.signum(diff) * turn;
            return seconds - turn / turnSpeed;
        }

        void goTo(Location goal) {
            Location target = free(goal);
            Pathfinding pf = new Pathfinding();
            pf.isPassable = l -> isPassable(l, this);
            pf.isBlocked = l -> !isPassable(l, this);
            Location from = path.isEmpty() ? cell() : path.get(0);
            Pair<Boolean, List<Location>> r = pf.searchApproximate(from, target);
            // finish the current step first, so the tank never cuts a corner
            path = new ArrayList<>(r.first ? r.second : Collections.singletonList(from));
        }

        void update(double seconds) {
            if (hp <= 0) {
                dead += seconds;
                return;
            }
            if (fight(seconds)) {
                return;
            }
            while (seconds > 0 && !path.isEmpty()) {
                Location next = path.get(0);
                double dx = next.x - x;
                double dy = next.y - y;
                double dist = Math.hypot(dx, dy);
                if (dist < 1e-6) {
                    x = next.x;
                    y = next.y;
                    path.remove(0);
                    if (!path.isEmpty() && !isPassable(path.get(0), this)) {
                        Location goal = path.get(path.size() - 1);
                        path.clear();
                        goTo(goal);
                        if (path.size() < 2) {
                            path.clear();
                        }
                    }
                    continue;
                }
                seconds = turn(dx, dy, seconds);
                double step = Math.min(dist, speed * seconds);
                x += dx / dist * step;
                y += dy / dist * step;
                seconds -= step / speed;
                if (step < dist) {
                    return;
                }
            }
        }

        /** The picture column that fits the direction best. */
        int column() {
            int best = 0;
            double bestDiff = 9;
            double[] a = GroundwarObject.computeAngles(TANK_ANGLES);
            for (int i = 0; i < TANK_ANGLES; i++) {
                double d = Math.abs(Math.IEEEremainder(a[i] * 2 * Math.PI - angle, 2 * Math.PI));
                if (d < bestDiff) {
                    bestDiff = d;
                    best = i;
                }
            }
            return best;
        }
    }

    /** Self-check without a window: gradlew -p colony-test selfCheck. */
    public static void main(String[] args) throws Exception {
        Colony c = new Colony();
        assert c.surface.buildings.size() == BUILDINGS.length;
        assert c.tanks.size() == DEFENDERS && !c.tanks.get(0).cell().equals(c.tanks.get(1).cell());
        List<Location> roads = new ArrayList<>();
        for (Location l : c.surface.buildingmap.keySet()) {
            if (c.isRoad(l)) {
                roads.add(l);
            }
        }
        java.util.Random rnd = new java.util.Random(1);
        int arrived = 0;
        for (int i = 0; i < 60; i++) {
            Location goal = roads.get(rnd.nextInt(roads.size()));
            c.tanks.get(i % 2).goTo(goal);
            for (int k = 0; k < 30 * 60; k++) {
                c.update(1 / 30f);
                for (Tank t : c.tanks) {
                    assert c.surface.placement.canPlaceBuilding(t.cell().x, t.cell().y) : "tank inside something at " + t.cell();
                }
                assert Math.hypot(c.tanks.get(0).x - c.tanks.get(1).x, c.tanks.get(0).y - c.tanks.get(1).y) > .5 : "tanks overlap";
            }
            arrived += c.tanks.get(i % 2).cell().equals(goal) ? 1 : 0;
        }
        assert arrived >= 50 : arrived + " of 60 arrived";
        for (int round = 0; round < 2; round++) { // one battle left alone, one in which the player only runs away
            c.battle();
            assert c.alive(0) == DEFENDERS && c.alive(1) == ATTACKERS.length && c.target.hitpoints == c.target.type.hitpoints;
            int[] falls = { 0 };
            c.show = new Show() {
                @Override
                public void fell(Building b) {
                    falls[0]++;
                }
            };
            int before = c.fired;
            double seconds = 0;
            for (; c.fighting && seconds < 600; seconds += 1 / 30d) {
                if (round == 1 && seconds == 0) {
                    for (Tank t : c.tanks.subList(0, DEFENDERS)) {
                        t.order(roads.get(0));
                    }
                }
                c.update(1 / 30f);
                for (Tank a : c.tanks) {
                    for (Tank b : c.tanks) {
                        assert a == b || a.hp <= 0 || b.hp <= 0 || Math.hypot(a.x - b.x, a.y - b.y) > .5 : "tanks overlap in battle at " + a.cell();
                    }
                }
            }
            assert !c.fighting : "the battle does not end";
            assert falls[0] == (c.target.hitpoints > 0 ? 0 : 1);
            System.out.printf("battle %d: %.0f s, %d shots, alive %d : %d, plant %d of %d. %s%n", round + 1, seconds, c.fired - before,
                c.alive(0), c.alive(1), c.target.hitpoints, c.target.type.hitpoints, c.result);
        }
        System.out.println("OK: " + BUILDINGS.length + " buildings, " + roads.size() + " road cells, " + arrived + " of 60 drives arrived");
        if (saves().isEmpty()) {
            System.out.println("NOT CHECKED: no saved games in " + SAVES);
            return;
        }
        int planets = 0;
        int most = 0;
        int mine = 0;
        for (XElement p : planets(saves().get(0))) {
            Colony k = new Colony(p);
            if (k.rules != null) {
                checkRules(k, p);
                k = new Colony(p);
                mine++;
            }
            int wanted = 0;
            for (XElement b : p.childrenWithName("building")) {
                wanted++;
            }
            assert k.houses.size() == wanted : k.name + " has " + k.houses.size() + " of " + wanted + " buildings";
            assert k.surface.buildingmap.keySet().stream().anyMatch(k::isRoad) : k.name + " has no roads";
            for (Building b : k.houses) {
                assert detail(k.images.get(b.tileset.normal)).getPath().startsWith("details") : "no sharp picture of " + b.type.id + " " + b.race;
                assert k.surface.basemap.containsKey(b.location) : k.name + ": " + b.type.id + " is outside of the map";
            }
            planets++;
            most = Math.max(most, wanted);
        }
        System.out.println("OK: " + planets + " planets of the newest saved game, up to " + most + " buildings; built on " + mine + " of the player");
        assert mine > 0 : "no planet of the player";
    }

    /** Builds, upgrades, repairs, switches and demolishes on a planet of the player and counts the money. */
    static void checkRules(Colony k, XElement saved) {
        Rules r = k.rules;
        // the shares worked out here must be those that the old game has saved
        Map<Integer, int[]> before = new HashMap<>();
        for (Building b : k.houses) {
            before.put(b.id, new int[] { b.assignedEnergy, b.assignedWorker });
        }
        r.share();
        for (Building b : k.houses) {
            int[] s = before.get(b.id);
            assert Math.abs(b.assignedEnergy - s[0]) <= 2 + .03 * Math.abs(s[0]) && Math.abs(b.assignedWorker - s[1]) <= 2 + .03 * Math.abs(s[1])
                : k.name + ", " + b.type.id + ": energy " + b.assignedEnergy + ", saved " + s[0] + "; workers " + b.assignedWorker + ", saved " + s[1];
        }
        double day = 1d / Rules.STEPS_A_DAY;
        BuildingType plant = k.model.get("NuclearPlant");
        r.player.money(plant.cost - 1);
        Point free = k.surface.placement.findLocation(plant.tileset.get("human").normal.width + 2, plant.tileset.get("human").normal.height + 2);
        assert free != null : "no room on " + k.name;
        Location at = Location.of(free.x + 1, free.y - 1);
        int look = k.look();
        assert "Not enough money.".equals(k.build(plant, at)) && k.look() == look && r.player.money() == plant.cost - 1;
        r.player.money(1000000);
        assert "It can't stand here.".equals(k.build(plant, k.houses.get(0).location));
        assert k.build(plant, at) == null && r.player.money() == 1000000 - plant.cost && k.look() != look;
        assert "It can't stand here.".equals(k.build(plant, at)) : "two buildings on one place";
        assert k.build(k.model.get("ColonyHub"), at) != null : "a second colony hub";
        Building b = k.at(at);
        assert b != null && b.isConstructing() && b.getEnergy() == 0 && !r.canUpgrade(b);
        int energy = r.planet.getStatistics().energyAvailable;
        int n = 0;
        for (; b.isConstructing(); n++) {
            k.pass(day * 1.0000001);
        }
        assert n == plant.cost / 200 : n + " steps for " + plant.id;
        assert r.planet.getStatistics().energyAvailable > energy : "a new plant gives no energy";
        double money = r.player.money();
        assert k.upgrade(b) && r.player.money() == money - plant.cost && b.upgradeLevel == 1 && b.hitpoints == plant.cost / 4 && !k.upgrade(b);
        while (b.isConstructing()) {
            k.pass(day * 1.0000001);
        }
        b.hitpoints = b.type.hitpoints * 9 / 10;
        b.repairing = true;
        k.pass(3 * day * 1.0000001);
        assert b.hitpoints > b.type.hitpoints * 9 / 10 : "no repair";
        k.turn(b, false);
        assert b.getEnergy() == 0 && b.assignedWorker == 0;
        k.turn(b, true);
        assert b.getEnergy() > 0;
        money = r.player.money();
        k.demolish(b);
        assert r.player.money() == money + plant.cost && k.at(at) == null && k.surface.buildings.size() == before.size(); // half of twice the price
        money = r.player.money();
        k.pass(1);
        System.out.printf("  %s: %,.0f cr a day, %,.0f of it from the other planets; saved %,.0f%n", k.name, r.player.money() - money, r.others,
            saved.getDouble("tax-income") + saved.getDouble("trade-income"));
        assert r.player.money() > money && r.mine();
    }
}
