import hu.openig.core.Location;
import hu.openig.core.RoadType;
import hu.openig.mechanics.Realm;
import hu.openig.mechanics.Rules;
import hu.openig.model.Building;
import hu.openig.model.BuildingModel;
import hu.openig.model.BuildingType;
import hu.openig.model.GalaxyModel;
import hu.openig.model.GroundwarUnit;
import hu.openig.model.PlainTile;
import hu.openig.model.PlanetSurface;
import hu.openig.model.PlanetType;
import hu.openig.model.Player;
import hu.openig.model.ResearchType;
import hu.openig.model.Resource;
import hu.openig.model.SurfaceEntity;
import hu.openig.model.SurfaceEntityType;
import hu.openig.model.Tile;
import hu.openig.model.TileSet;
import hu.openig.model.Upgrade;
import hu.openig.screen.items.GroundWar;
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
    /** The peoples who attack, each with the vehicle that only they build. */
    static final String[][] ENEMIES = { { "Garthog", "GarthogRadarJammer" }, { "Morgath", "MorgathKamikazeTank" }, { "Ychom", "YchomMineLayer" },
        { "Dribs", "DribsParalizer" }, { "Sullep", "SullepArtillery" }, { "Dargslan", "DargslanSelfRepairTank" }, { "Ecalep", "EcalepRocketJammer" } };

    final String name;
    /** The planet in the saved game. */
    final XElement saved;
    final PlanetSurface surface = new PlanetSurface();
    /** All buildings; their place in this list is their number on the screen. */
    final List<Building> houses = new ArrayList<>();
    /** The picture of each tile. */
    final Map<Tile, File> images = new HashMap<>();
    /** Night light pictures, by building or road tile. */
    final Map<Tile, File> lights = new HashMap<>();
    /** Paved ground in place of rocks and trees. */
    final Tile pavement = tile(1, 1, "colony/tile_1x1_pavement");
    /** The vehicles and battles of this planet. */
    final GroundWar war;
    /** The old rules for this planet, whoever owns it. */
    final Rules ground;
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

    /** The showcase city, with tanks and a battle. */
    Colony() throws Exception {
        name = "Showcase city";
        surface("earth", 1);
        model = buildings(Collections.singleton(TECH));
        int id = 0;
        for (String type : BUILDINGS) {
            place(new Building(++id, model.buildings.get(type), TECH));
        }
        surface.placeRoads(TECH, model);
        surface.buildings.iterable().forEach(houses::add);
        // the city belongs to a saved game that holds nothing else
        XElement world = new XElement("world");
        world.set("id-sequence", 1000);
        world.set("difficulty", "NORMAL");
        world.set("level", 5);
        world.set("player", "Empire");
        XElement me = world.add("player");
        me.set("id", "Empire");
        me.set("money", 0);
        XElement city = world.add("planet");
        me.parent = world;
        city.parent = world;
        String[] about = { "id", name, "owner", "Empire", "race", TECH, "surface-type", "earth", "allocation", "DEFAULT", "tax", "MODERATE",
            "population", "20000", "tax-income", "0", "trade-income", "0" };
        for (int i = 0; i < about.length; i += 2) {
            city.set(about[i], about[i + 1]);
        }
        XElement tanks = city.add("item");
        tanks.set("type", "MediumTank");
        tanks.set("owner", "Empire");
        tanks.set("count", 6);
        ground = new Rules(city, surface, model, XElement.parseXML(new File(DATA, "galaxy.xml")));
        war = new GroundWar(ground, city, DATA);
        saved = city;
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
        saved = planet;
        Set<String> known = known(planet.parent.get("player"));
        for (BuildingType t : model.buildings.values()) { // what has been researched needs no research any more
            t.research = t.research == null || known.contains(t.research.id) || houses.stream().anyMatch(b -> b.type == t) ? null : t.research;
        }
        ground = new Rules(planet, surface, model, XElement.parseXML(new File(DATA, "galaxy.xml")));
        war = new GroundWar(ground, planet, DATA);
        rules = ground.mine() ? ground : null;
    }

    /** The made-up city has battles, but no building. */
    boolean showcase() {
        return saved.parent.childElement("player").childElement("available") == null;
    }

    /** What a player has researched in the saved game. */
    Set<String> known(String player) {
        Set<String> known = new HashSet<>();
        for (XElement p : saved.parent.childrenWithName("player")) {
            if (p.get("id").equals(player) && p.childElement("available") != null) {
                p.childElement("available").children().forEach(t -> known.add(t.get("id")));
            }
        }
        return known;
    }

    // ---- battles ----

    /** One line of the list of battles. */
    static class Army {
        String text;
        Player owner;
        Map<ResearchType, Integer> vehicles;
        Set<String> defenders;

        int size() {
            return vehicles.values().stream().mapToInt(i -> i).sum();
        }
    }

    /** Who can attack here: other peoples on a planet of the player, the player everywhere else. */
    List<Army> armies() {
        List<Army> all = new ArrayList<>();
        Player owner = ground.planet.owner;
        Set<String> human = new HashSet<>(war.kinds(TECH));
        boolean city = showcase();
        Set<String> mine = city ? human : known(ground.player.id);
        if (ground.mine()) {
            for (String[] e : ENEMIES) {
                Set<String> has = city ? new HashSet<>(war.kinds(e[0].toLowerCase())) : known(e[0]);
                has.retainAll(war.kinds(e[0].toLowerCase()));
                has.add(e[1]);
                all.add(army(e[0], ground.somebody(e[0], e[0].toLowerCase()), has, mine));
            }
        } else {
            Set<String> theirs = known(owner.id);
            theirs.retainAll(war.kinds(owner.race));
            if (theirs.isEmpty()) { // traders
                theirs.addAll(List.of("LightTank", "RadarCar"));
            }
            mine.retainAll(human);
            if (!mine.isEmpty()) {
                all.add(army("What you have researched", ground.player, mine, theirs));
            }
            all.add(army("Everything that humans can build", ground.player, human, theirs));
            for (String[] e : ENEMIES) {
                human.add(e[1]);
            }
            all.add(army("Also the alien machines", ground.player, human, theirs));
        }
        return all;
    }

    private Army army(String text, Player owner, Set<String> kinds, Set<String> defenders) {
        Army a = new Army();
        a.owner = owner;
        a.vehicles = war.fair(kinds, defenders);
        a.defenders = defenders;
        a.text = text + ", " + a.size() + " vehicles";
        return a;
    }

    /** near: the cell next to which they land. */
    void battle(Army a, Location near) {
        war.start(a.owner, a.vehicles, a.defenders, near);
    }

    void update(double seconds) {
        boolean was = war.fighting();
        war.update(seconds);
        if (was && !war.fighting()) { // the planet may have another owner now
            rules = ground.mine() && !showcase() ? ground : null;
            wanted = null;
        }
    }

    /** How far the next living vehicle is; far away in peace. */
    double danger(Location l) {
        double d = 99;
        if (war.fighting()) {
            for (GroundwarUnit u : war.units()) {
                d = u.isDestroyed() ? d : Math.min(d, Math.hypot(u.x - l.x, u.y - l.y));
            }
        }
        return d;
    }

    /** Can something drive here now? */
    boolean isFree(Location l) {
        return surface.placement.canPlaceBuilding(l.x, l.y) && war.units().stream().noneMatch(u -> !u.isDestroyed() && Math.hypot(u.x - l.x, u.y - l.y) < 1);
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
        if (no == null && surface.buildings.size() + war.ruins.size() >= MOST) {
            no = "This view shows " + MOST + " buildings at most.";
        }
        if (no == null) {
            Building b = rules.planet.build(t.id, rules.planet.race, at.x, at.y);
            war.ruins.keySet().removeIf(r -> r.location.x < at.x + b.width() && at.x < r.location.x + r.width()
                && r.location.y > at.y - b.height() && at.y > r.location.y - r.height()); // it stands on what was left of others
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
        if (rules != null && !war.fighting()) {
            for (clock += days * Rules.STEPS_A_DAY; clock >= 1; clock--) {
                rules.step(++steps % Rules.STEPS_A_DAY == 0);
            }
        }
    }

    /** Changes when a building comes or goes, is finished or switched: then the picture must be put together again. */
    int look() {
        int h = war.ruins.size();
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
    static List<XElement> planets(XElement world) {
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

    /** Self-check without a window: gradlew -p colony-test selfCheck. */
    public static void main(String[] args) throws Exception {
        Colony c = new Colony();
        assert c.houses.size() == BUILDINGS.length && c.war.units().size() == 6;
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
            GroundwarUnit u = c.war.units().get(i % 2);
            c.war.units().forEach(o -> o.selected = o == u);
            c.war.drive(goal, false);
            for (int k = 0; k < 10 * 90 && !(k > 9 && goal.equals(u.location()) && u.path.isEmpty()); k++) {
                c.update(.1);
                c.checkPlaces();
            }
            arrived += goal.equals(u.location()) ? 1 : 0;
        }
        System.out.println("OK: " + BUILDINGS.length + " buildings, " + roads.size() + " road cells, " + arrived + " of 60 drives arrived");
        assert arrived >= 50;
        Set<String> seen = new java.util.concurrent.ConcurrentSkipListSet<>();
        for (int i = 0; i < ENEMIES.length; i++) {
            c = new Colony();
            c.checkBattle(c.armies().get(i), seen);
        }
        if (saves().isEmpty()) {
            System.out.println("NOT CHECKED: no saved games in " + SAVES);
            return;
        }
        List<XElement> planets = planets(XElement.parseXMLGZ(saves().get(0)));
        int[] sum = new int[4]; // the most buildings, planets of the player, battles, won by the attackers
        new java.util.concurrent.ForkJoinPool(4).submit(() -> planets.parallelStream().forEach(p -> {
            int[] n = checkPlanet(p, planets.indexOf(p), seen);
            synchronized (sum) {
                sum[0] = Math.max(sum[0], n[0]);
                sum[1] += n[1];
                sum[2] += n[2];
                sum[3] += n[3];
            }
        })).get();
        System.out.println("OK: " + planets.size() + " planets of the newest saved game, up to " + sum[0] + " buildings; built on " + sum[1] + " of the player");
        System.out.println("OK: " + sum[2] + " battles on them, the attackers won " + sum[3] + "; seen: " + seen);
        assert sum[1] > 0 : "no planet of the player";
        checkRealms();
        // can all saved games be read, and is there room for the pictures of each planet and of each building on each own planet?
        List<XElement> all = new ArrayList<>();
        for (File save : saves()) {
            List<XElement> found = save.equals(saves().get(0)) ? planets : planets(XElement.parseXMLGZ(save));
            assert !found.isEmpty() : save;
            all.addAll(found);
        }
        java.util.concurrent.atomic.AtomicInteger highest = new java.util.concurrent.atomic.AtomicInteger();
        new java.util.concurrent.ForkJoinPool(4).submit(() -> all.parallelStream().forEach(p -> {
            try {
                Colony k = new Colony(p);
                List<BuildingType> next = new ArrayList<>(planets.contains(p) && k.rules != null ? k.choice() : List.of());
                next.add(null);
                for (BuildingType t : next) {
                    k.wanted = t;
                    highest.accumulateAndGet(ColonyTest.arrange(ColonyTest.files(k), new HashMap<>(), ColonyTest.ATLAS, ColonyTest.ATLAS_HEIGHT), Math::max);
                }
            } catch (Exception ex) {
                throw new IllegalStateException(p.get("id"), ex);
            }
        })).get();
        System.out.printf("OK: all %d planets of %d saved games can be read and need an atlas up to %d of %d high%n", all.size(), saves().size(), highest.get(), ColonyTest.ATLAS_HEIGHT);
    }

    /** Every saved game goes on for three days as a whole galaxy, and a look at a planet changes nothing. */
    static void checkRealms() throws Exception {
        List<File> before = List.of(new File(".").listFiles());
        System.setOut(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
        int[] sum = new int[4]; // fleets, battles, conquests, fleets that have moved
        new java.util.concurrent.ForkJoinPool(4).submit(() -> saves().parallelStream().forEach(save -> {
            try {
                Realm r = new Realm(save, ROOT);
                Map<hu.openig.model.Fleet, Double> x = new HashMap<>();
                r.world.fleets.values().forEach(f -> x.put(f, f.x));
                for (hu.openig.model.Planet p : r.player.ownPlanets()) {
                    int n = p.surface.buildings.size();
                    double people = p.population();
                    long money = r.player.money();
                    String was = r.planet(p).childrenWithName("building").toString();
                    r.put(new Colony(r.planet(p)).ground, false);
                    assert p.owner == r.player && p.surface.buildings.size() == n && p.population() == people && r.player.money() == money
                        && r.planet(p).childrenWithName("building").toString().equals(was) : save + ": a look changes " + p.id;
                }
                for (int i = 0; i < 3 * Realm.STEPS_A_DAY; i++) {
                    r.step();
                }
                synchronized (sum) {
                    sum[0] += x.size();
                    sum[1] += r.battles;
                    sum[2] += r.conquests;
                    sum[3] += (int) x.keySet().stream().filter(f -> f.x != x.get(f)).count();
                }
            } catch (Exception ex) {
                throw new IllegalStateException(save.getPath(), ex);
            }
        })).get();
        System.setOut(OUT);
        System.out.printf("OK: %d saved games go on for 3 days as whole galaxies: %d of %d fleets have moved, %d battles, %d planets conquered%n", saves().size(), sum[3], sum[0], sum[1], sum[2]);
        assert hu.openig.utils.Exceptions.HISTORY.isEmpty() : "the old rules have failed, see above";
        assert before.containsAll(List.of(new File(".").listFiles())) : "the old rules have written a file";
    }

    static final java.io.PrintStream OUT = System.out;

    /** Reads a planet, builds on it if it is the player's, and fights for it. */
    static int[] checkPlanet(XElement p, int number, Set<String> seen) {
        try {
            Colony k = new Colony(p);
            int mine = k.rules != null ? 1 : 0;
            if (mine > 0) {
                checkRules(k, p);
                k = new Colony(p);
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
            int[] n = { wanted, mine, 0, 0 };
            for (int i = number; i < number + (mine > 0 ? 3 : 1); i++) {
                Colony w = new Colony(p);
                n[2]++;
                n[3] += w.checkBattle(w.armies().get(i % w.armies().size()), seen) ? 1 : 0;
            }
            return n;
        } catch (Exception ex) {
            throw new IllegalStateException(p.get("id"), ex);
        }
    }

    /** Nobody drives through a building. */
    void checkPlaces() {
        for (GroundwarUnit u : war.units()) {
            Location l = u.location();
            assert surface.placement.canPlaceBuilding(l.x, l.y) : u.model.id + " inside something at " + l;
        }
    }

    /** The computer leads both sides. True when the attackers win. */
    boolean checkBattle(Army a, Set<String> seen) {
        war.show = new GroundWar.Show() {
            @Override
            public void fired(GroundwarUnit u) {
                seen.add(u.model.id);
            }

            @Override
            public void fired(hu.openig.model.GroundwarGun g) {
                seen.add(g.building.type.id);
            }

            @Override
            public void burst(float x, float y, boolean rocket) {
                seen.add(rocket ? "rocket" : "mine");
            }
        };
        double strong = war.defence(a.defenders);
        battle(a, null);
        war.auto = true;
        int own = war.alive(true);
        int theirs = war.alive(false);
        double seconds = 0;
        for (; war.fighting() && seconds < 1800; seconds += .1) {
            update(.1);
            checkPlaces();
        }
        System.out.printf("  %-14s %4.0f s  %2d : %2d -> %2d : %2d, %d buildings lost, defence %.0f. %s | %s%n", name, seconds, own, theirs, war.alive(true), war.alive(false),
            war.ruins.size(), strong, a.text, war.result);
        assert !war.fighting() : "the battle does not end: " + war.units().stream().map(u -> u.model.id + " " + u.hp + u.location() + u.attackBuilding + u.attackUnit).toList();
        // a conquest also removes what is not finished
        assert war.ruins.size() == houses.stream().filter(b -> b.isComplete() && !surface.buildings.contains(b)).count() : name + ": " + war.ruins.keySet() + " but gone are "
            + houses.stream().filter(b -> !surface.buildings.contains(b)).map(b -> b.type.id + " " + b.hitpoints).toList();
        return ground.planet.owner == a.owner;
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
