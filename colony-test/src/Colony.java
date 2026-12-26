import hu.openig.core.Location;
import hu.openig.core.Pair;
import hu.openig.core.Pathfinding;
import hu.openig.core.RoadType;
import hu.openig.model.Building;
import hu.openig.model.BuildingModel;
import hu.openig.model.BuildingType;
import hu.openig.model.GalaxyModel;
import hu.openig.model.GroundwarObject;
import hu.openig.model.PlainTile;
import hu.openig.model.PlanetSurface;
import hu.openig.model.PlanetType;
import hu.openig.model.SurfaceEntity;
import hu.openig.model.SurfaceEntityType;
import hu.openig.model.Tile;
import hu.openig.model.TileSet;
import hu.openig.utils.XElement;

import java.awt.Point;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

/** One colony with the old game's rules and data. Knows nothing about drawing. */
class Colony {
    static final File ROOT = new File(System.getProperty("game", ".."));
    static final File DATA = new File(ROOT, "open-ig/data/generic/campaign/main");
    static final String TECH = "human";
    static final String[] BUILDINGS = { "ColonyHub", "TradeCenter", "FusionPlant", "Stadium", "PoliceStation", "Bank",
        "Park", "MilitarySpaceport", "Hospital", "Church", "RadarTelescope", "NuclearPlant", "Arcology", "MesonProjector" };
    /** The pictures a tank has for turning. */
    static final int TANK_ANGLES = 16;

    final PlanetSurface surface = new PlanetSurface();
    /** The picture of each tile. */
    final Map<Tile, File> images = new HashMap<>();
    /** Night light pictures, by building or road tile. */
    final Map<Tile, File> lights = new HashMap<>();
    final List<Tank> tanks = new ArrayList<>();

    Colony(String planet, int variant) throws Exception {
        GalaxyModel gm = new GalaxyModel(null);
        gm.planetTypes.put(planet, planetType(planet));
        surface.parseMap(XElement.parseXML(new File(DATA, "surfaces/" + planet + "_" + variant + ".xml")), gm, null, null);

        XElement xml = XElement.parseXML(new File(DATA, "buildings.xml"));
        BuildingModel bm = new BuildingModel(null, false, Collections.singleton(TECH));
        loadRoads(xml, bm);
        int id = 0;
        for (String type : BUILDINGS) {
            place(new Building(++id, buildingType(xml, type), TECH));
        }
        surface.placeRoads(TECH, bm);
        XElement units = XElement.parseXML(new File(DATA, "battle.xml")).childElement("ground-vehicles");
        for (XElement u : units.childrenWithName("tech")) {
            if (u.get("id").equals("MediumTank")) {
                tanks.add(new Tank(u, u.get("normal"), parking()));
                tanks.add(new Tank(u, u.get("alternative"), parking()));
            }
        }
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

    Tile tile(int width, int height, String name) throws Exception {
        Tile t = new PlainTile(width, height, ImageIO.read(image(name)));
        images.put(t, image(name));
        File light = image(name + "_lights");
        if (light.exists()) {
            lights.put(t, light);
        }
        return t;
    }

    PlanetType planetType(String type) throws Exception {
        PlanetType pt = new PlanetType();
        pt.type = type;
        for (XElement p : XElement.parseXML(new File(DATA, "galaxy.xml")).childElement("planets").childrenWithName("planet")) {
            if (p.get("type").equals(type)) {
                XElement ts = p.childElement("tileset");
                for (XElement e : ts.children()) {
                    int from = e.name.equals("tile") ? e.getInt("id") : e.getInt("start");
                    int to = e.name.equals("tile") ? from : e.getInt("end");
                    for (int i = from; i <= to; i++) {
                        pt.tiles.put(i, tile(e.getInt("width", 1), e.getInt("height", 1), String.format(ts.get("pattern"), i)));
                    }
                }
            }
        }
        return pt;
    }

    void loadRoads(XElement xml, BuildingModel bm) throws Exception {
        XElement roads = xml.childElement("roads");
        Map<RoadType, Tile> tiles = new HashMap<>();
        Map<Tile, RoadType> types = new HashMap<>();
        for (XElement e : roads.childrenWithName("layout")) {
            RoadType rt = RoadType.getByIndex(e.getInt("index"));
            String name = String.format(roads.childElement("graphics").get("base"), TECH, e.get("id"));
            Tile t = tile(1, 1, name);
            tiles.put(rt, t);
            types.put(t, rt);
        }
        bm.roadTiles.put(TECH, tiles);
        bm.tileRoads.put(TECH, types);
    }

    BuildingType buildingType(XElement xml, String id) throws Exception {
        for (XElement b : xml.childrenWithName("building")) {
            if (b.get("id").equals(id)) {
                for (XElement t : b.childElement("graphics").childrenWithName("tech")) {
                    if (t.get("id").equals(TECH)) {
                        BuildingType bt = new BuildingType();
                        bt.id = id;
                        bt.scaffoldings = Collections.emptyMap();
                        TileSet ts = new TileSet();
                        ts.normal = tile(t.getInt("width"), t.getInt("height"), t.get("image"));
                        bt.tileset.put(TECH, ts);
                        return bt;
                    }
                }
            }
        }
        throw new IllegalArgumentException("Unknown building " + id);
    }

    /** Find a free place near the middle, with a one cell border for the road. */
    void place(Building b) {
        Tile t = b.tileset.normal;
        Point p = surface.placement.findLocation(t.width + 2, t.height + 2);
        if (p == null) {
            throw new IllegalStateException("No room for " + b.type.id);
        }
        b.location = Location.of(p.x + 1, p.y - 1);
        surface.placeBuilding(t, b.location.x, b.location.y, b);
    }

    boolean isRoad(Location l) {
        SurfaceEntity se = surface.buildingmap.get(l);
        return se != null && se.type == SurfaceEntityType.ROAD;
    }

    /** A road cell in front of the colony hub, away from the other tanks. */
    Location parking() {
        Building hub = surface.buildings.iterable().iterator().next();
        for (int i = 0; ; i++) {
            Location l = Location.of(hub.location.x + 1 + 2 * tanks.size() + i, hub.location.y - hub.tileset.normal.height);
            if (isRoad(l)) {
                return l;
            }
        }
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
    }

    /** Moves like the old GroundwarManager: turn on the spot, then drive from cell to cell. */
    class Tank {
        final String image;
        final int width;
        /** Cells per second. */
        final double speed;
        /** Radians per second. */
        final double turnSpeed;
        double x, y, angle;
        List<Location> path = new ArrayList<>();

        Tank(XElement data, String image, Location at) {
            this.image = image;
            this.width = data.getInt("width");
            this.speed = 1000d / data.getInt("movement-speed") / 28;
            this.turnSpeed = 2 * Math.PI * data.getInt("rotation-time") / TANK_ANGLES / 100 * 10;
            x = at.x;
            y = at.y;
        }

        Location cell() {
            return Location.of((int) Math.round(x), (int) Math.round(y));
        }

        boolean occupies(Location l) {
            return cell().equals(l) || (!path.isEmpty() && path.get(0).equals(l));
        }

        void goTo(Location target) {
            Pathfinding pf = new Pathfinding();
            pf.isPassable = l -> isPassable(l, this);
            pf.isBlocked = l -> !isPassable(l, this);
            Location from = path.isEmpty() ? cell() : path.get(0);
            Pair<Boolean, List<Location>> r = pf.searchApproximate(from, target);
            // finish the current step first, so the tank never cuts a corner
            path = new ArrayList<>(r.first ? r.second : Collections.singletonList(from));
        }

        void update(double seconds) {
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
                double want = Math.atan2(Tile.toScreenY(dx, dy), Tile.toScreenX(dx, dy));
                double diff = Math.IEEEremainder(want - angle, 2 * Math.PI);
                double turn = Math.min(Math.abs(diff), turnSpeed * seconds);
                angle += Math.signum(diff) * turn;
                seconds -= turn / turnSpeed;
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
        Colony c = new Colony("earth", 1);
        assert c.surface.buildings.size() == BUILDINGS.length;
        assert c.tanks.size() == 2 && !c.tanks.get(0).cell().equals(c.tanks.get(1).cell());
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
        System.out.println("OK: " + BUILDINGS.length + " buildings, " + roads.size() + " road cells, " + arrived + " of 60 drives arrived");
    }
}
