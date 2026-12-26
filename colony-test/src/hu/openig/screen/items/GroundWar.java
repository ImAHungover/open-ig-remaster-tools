package hu.openig.screen.items;

import hu.openig.core.Location;
import hu.openig.core.Pair;
import hu.openig.mechanics.AIGroundwar;
import hu.openig.mechanics.BattleSimulator;
import hu.openig.mechanics.GroundWarMovementHandler;
import hu.openig.mechanics.Rules;
import hu.openig.model.BattleGroundTurret;
import hu.openig.model.BattleGroundVehicle;
import hu.openig.model.BattleInfo;
import hu.openig.model.BattleModel;
import hu.openig.model.Building;
import hu.openig.model.ExplosionType;
import hu.openig.model.Fleet;
import hu.openig.model.GroundwarExplosion;
import hu.openig.model.GroundwarGun;
import hu.openig.model.GroundwarObject;
import hu.openig.model.GroundwarRocket;
import hu.openig.model.GroundwarUnit;
import hu.openig.model.GroundwarUnitType;
import hu.openig.model.InventoryItem;
import hu.openig.model.InventoryItems;
import hu.openig.model.Planet;
import hu.openig.model.Player;
import hu.openig.model.ResearchSubCategory;
import hu.openig.model.ResearchType;
import hu.openig.model.SoundType;
import hu.openig.model.Tile;
import hu.openig.model.VehiclePlan;
import hu.openig.model.World;
import hu.openig.ui.UIComponent;
import hu.openig.utils.XElement;

import java.awt.Point;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

/**
 * The ground battles of the old game. Its rules for them are part of its planet screen, so this is that screen
 * without a window, and it tells a {@link Show} what happens. In this package because the screen keeps them to itself.
 */
public class GroundWar extends PlanetScreen {
    /** Whoever draws the battle hears here what happens. All places in the dots of 1996. */
    public interface Show {
        default void fired(GroundwarUnit u) { }

        default void fired(GroundwarGun g) { }

        default void died(GroundwarUnit u) { }

        /** A rocket or a mine goes off. */
        default void burst(float x, float y, boolean rocket) { }

        default void fell(Building b) { }

        /** where is null for the answers to the player's orders. */
        default void sound(SoundType type, Point where) { }
    }

    /** Stands for the picture of a vehicle or gun: which sheet, and which of its 16 directions. */
    public static class Cell extends BufferedImage {
        public final String sheet;
        public final int column;

        Cell(String sheet, int column, int width, int height) {
            super(width, height, TYPE_BYTE_BINARY);
            this.sheet = sheet;
            this.column = column;
        }
    }

    /** The old game has room for so many vehicles on every planet. */
    public static final int GARRISON = 8;
    /** They can't destroy anything alone. */
    static final Set<GroundwarUnitType> HELPERS = Set.of(GroundwarUnitType.RADAR, GroundwarUnitType.RADAR_JAMMER, GroundwarUnitType.MINELAYER,
        GroundwarUnitType.PARALIZER);
    /** Seconds of one step of the old rules. */
    static final double STEP = SIMULATION_DELAY / 1000d;
    /** For path searches. */
    static final ScheduledExecutorService POOL = Executors.newScheduledThreadPool(2, r -> {
        Thread t = new Thread(r, "paths");
        t.setDaemon(true);
        return t;
    });

    public Show show = new Show() { };
    /** The computer also leads the vehicles of the player. */
    public boolean auto;
    /** How the last battle ended. */
    public String result = "";
    /** Seconds since each lost building fell. */
    public final Map<Building, Double> ruins = new LinkedHashMap<>();
    /** What has been hit in this battle. */
    public final Set<Building> hit = new HashSet<>();
    final World world;
    final Planet planet;
    /** Which peoples can build a vehicle. */
    final Map<String, List<String>> makers = new HashMap<>();
    /** Where the thing is that does something right now. */
    private Point at;
    /** The cell of the player's order. */
    private Location goal;
    private double clock;

    /** xplanet: the planet in the saved game, for its vehicles. */
    public GroundWar(Rules rules, XElement xplanet, File data) throws Exception {
        planet = rules.planet;
        world = rules.world;
        config = world.env.config();
        simFrameRatio = 1;
        render = new SurfaceRenderer() {
            @Override
            public Location getLocationAt(int mx, int my) {
                return goal;
            }
        };
        loadVehicles(XElement.parseXML(new File(data, "tech.xml")));
        loadBattle(XElement.parseXML(new File(data, "battle.xml")));
        for (XElement i : xplanet.childrenWithName("item")) {
            if (makers.containsKey(i.get("type")) && i.get("owner").equals(planet.owner.id)) {
                add(planet.inventory, planet.owner, Map.of(world.researches.get(i.get("type")), i.getInt("count")));
            }
        }
        deploy();
    }

    // ---- the data, like World.loadBattle, but without pictures ----

    void loadVehicles(XElement xml) {
        for (XElement x : xml.childrenWithName("item")) {
            ResearchSubCategory c = ResearchSubCategory.valueOf(x.get("category"));
            if (c == ResearchSubCategory.WEAPONS_TANKS || c == ResearchSubCategory.WEAPONS_VEHICLES) {
                ResearchType t = new ResearchType();
                t.id = x.get("id");
                t.category = c;
                t.productionCost = x.getInt("production-cost");
                for (XElement p : x.childrenWithName("property")) {
                    t.properties.put(p.get("name"), p.get("value"));
                }
                world.researches.put(t.id, t);
                makers.put(t.id, List.of(x.get("race").split(",")));
            }
        }
    }

    static Cell[][] cells(String picture, int width, int height) {
        Cell[] row = new Cell[16];
        for (int i = 0; i < row.length; i++) {
            row[i] = new Cell("unit_" + new File(picture).getName(), i, width, height);
        }
        return new Cell[][] { row, row, row, row, row }; // the old rules count the pictures of a shot
    }

    void loadBattle(XElement xml) {
        BattleModel m = new BattleModel();
        world.battle = m;
        for (XElement x : xml.childElement("ground-vehicles").childrenWithName("tech")) {
            BattleGroundVehicle v = new BattleGroundVehicle();
            v.id = x.get("id");
            v.normal = cells(x.get("normal"), 1, 1);
            v.alternative = x.has("alternative") ? cells(x.get("alternative"), 1, 1) : v.normal;
            v.width = 55;
            v.height = 36;
            v.destroy = SoundType.valueOf(x.get("destroy"));
            v.fireSound = x.has("fire") ? SoundType.valueOf(x.get("fire")) : null;
            v.hp = x.getInt("hp");
            v.baseDamage = x.getInt("damage");
            v.type = GroundwarUnitType.valueOf(x.get("type"));
            v.minRange = x.getDouble("min-range");
            v.maxRange = x.getDouble("max-range");
            v.area = x.getInt("area");
            v.movementSpeed = x.getInt("movement-speed");
            v.rotationTime = x.getInt("rotation-time");
            v.delay = x.getInt("delay");
            v.selfRepairTime = x.getInt("repair-time", 0);
            m.groundEntities.put(v.id, v);
        }
        XElement buildings = xml.childElement("buildings");
        Map<String, Cell[][]> guns = new HashMap<>();
        for (XElement x : buildings.childrenWithName("matrix")) {
            guns.put(x.get("id"), cells(x.get("image"), 90, 51));
        }
        for (XElement b : buildings.childrenWithName("building-turret")) {
            for (XElement r : b.childrenWithName("race")) {
                for (XElement x : r.childrenWithName("port")) {
                    BattleGroundTurret t = new BattleGroundTurret();
                    t.rx = x.getInt("rx");
                    t.ry = x.getInt("ry");
                    t.px = x.getInt("px");
                    t.py = x.getInt("py");
                    t.fire = SoundType.valueOf(x.get("fire"));
                    t.maxRange = x.getDouble("max-range");
                    t.baseDamage = x.getInt("damage");
                    t.rotationTime = x.getInt("rotation-time");
                    t.delay = x.getInt("delay");
                    t.matrix = guns.get(x.get("matrix"));
                    m.addTurret(b.get("id"), r.get("id"), t);
                }
            }
        }
        for (XElement x : buildings.childrenWithName("hitpoints")) {
            m.groundHitpoints.put(Pair.of(x.get("id"), x.get("player", null)), x.getInt("ground"));
        }
        for (XElement ps : xml.childrenWithName("properties")) {
            for (XElement p : ps.childrenWithName("property")) {
                if (p.has("self-destruct-multiplier")) {
                    m.addProperty(p.get("id"), p.get("player", null), "self-destruct-multiplier", p.get("self-destruct-multiplier"));
                }
            }
        }
        m.groundRocket = cells("rocket_matrix", 30, 30);
        for (ExplosionType e : ExplosionType.values()) {
            m.explosionAnimations.put(e, new BufferedImage[e.frames]);
        }
    }

    // ---- armies ----

    /** All vehicles that a people can build. */
    public List<String> kinds(String race) {
        return makers.keySet().stream().filter(k -> makers.get(k).contains(race)).sorted().toList();
    }

    /** What the old computer player would buy with n places and these kinds. */
    public Map<ResearchType, Integer> army(Collection<String> kinds, int n) {
        VehiclePlan plan = new VehiclePlan();
        plan.calculate(kinds.stream().filter(makers::containsKey).map(world.researches::get).toList(), world.battle, n, world.difficulty);
        Map<ResearchType, Integer> army = new LinkedHashMap<>(plan.demand);
        army.values().removeIf(count -> count <= 0);
        return army;
    }

    public void add(InventoryItems to, Player owner, Map<ResearchType, Integer> army) {
        army.forEach((type, count) -> {
            InventoryItem i = new InventoryItem(world.newId(), owner, type);
            i.count = count;
            to.add(i);
        });
    }

    /** Fills up the vehicles of the planet, so that there is something to fight with. Returns how many were missing. */
    int garrison(Collection<String> kinds) {
        int n = GARRISON;
        for (InventoryItem i : planet.inventory.iterable()) {
            n -= makers.containsKey(i.type.id) ? i.count : 0;
        }
        if (n > 0) {
            add(planet.inventory, planet.owner, army(kinds, n));
        }
        return Math.max(0, n);
    }

    /** How strong an army is: twice as many vehicles are four times as strong, because they also shoot twice as much. */
    static double strength(double points, double damage) {
        return Math.sqrt(points * damage);
    }

    double strength(Map<ResearchType, Integer> army) {
        double[] sum = new double[2];
        army.forEach((type, count) -> {
            BattleGroundVehicle v = world.battle.groundEntities.get(type.id);
            sum[0] += count * v.hp;
            sum[1] += count * v.baseDamage * 1000d / (v.delay + 400);
        });
        return strength(sum[0], sum[1]);
    }

    /** The strength of whoever holds the planet. */
    public double defence(Collection<String> kinds) {
        Map<ResearchType, Integer> army = new HashMap<>();
        int n = GARRISON;
        for (InventoryItem i : planet.inventory.iterable()) {
            if (makers.containsKey(i.type.id)) {
                army.merge(i.type, i.count, Integer::sum);
                n -= i.count;
            }
        }
        if (n > 0) {
            army(kinds, n).forEach((t, c) -> army.merge(t, c, Integer::sum));
        }
        double forts = 0;
        for (Building b : planet.surface.buildings.iterable()) {
            if (b.type.kind.equals("Defensive") && b.isComplete()) {
                double damage = 0;
                for (BattleGroundTurret t : world.battle.getTurrets(b.type.id, planet.race)) {
                    damage += t.baseDamage * 1000d / (t.delay + 400);
                }
                forts += strength(world.getHitpoints(b.type, planet.owner, false) * b.health(), damage);
            }
        }
        return strength(army) + forts;
    }

    /**
     * An army of these kinds that has a fair chance against the planet. With the computer on both sides an army as strong as
     * the defence wins four of five battles against vehicles, because it comes in one piece, but few against fortresses.
     */
    public Map<ResearchType, Integer> fair(Collection<String> kinds, Collection<String> defenders) {
        double need = defence(defenders) * (planet.owner == player() ? .8 : 1.25);
        int n = 4;
        while (n < 40 && strength(army(kinds, n)) < need) {
            n++;
        }
        return army(kinds, n);
    }

    // ---- the battle ----

    /** An army lands, as near to this cell as the old rules allow, or anywhere for null. The defenders know these kinds of vehicles. */
    public void start(Player attacker, Map<ResearchType, Integer> army, Collection<String> defenders, Location near) {
        clear();
        ruins.clear();
        result = "";
        battle = new BattleInfo();
        battle.attacker = new Fleet(attacker);
        battle.targetPlanet = planet;
        battle.originalTargetPlanetOwner = planet.owner;
        add(battle.attacker.inventory, attacker, army);
        garrison(defenders);
        doInitFortifications();
        deploy();
        LinkedList<GroundwarUnit> landing = new LinkedList<>();
        createGroundUnits(false, battle.attacker.inventory.iterable(), landing);
        Set<Location> free = getDeploymentLocations(false, true);
        units.forEach(u -> free.remove(u.location()));
        Location edge = near == null || free.isEmpty() ? null : free.stream().min(Comparator.comparingDouble(l -> Math.hypot(l.x - near.x, l.y - near.y))).get();
        if (edge == null) {
            placeGroundUnits(false, landing);
        } else {
            placeAroundInCircle(landing, free, edge.x, edge.y, computePlacementCircle(free).rmax);
        }
        ready();
    }

    /** Puts the vehicles of the planet between its buildings. */
    private void deploy() {
        LinkedList<GroundwarUnit> all = new LinkedList<>();
        createGroundUnits(true, planet.inventory.iterable(), all);
        if (!all.isEmpty()) {
            placeGroundUnits(true, all);
        }
        ready();
    }

    private void ready() {
        double x = units.stream().mapToDouble(u -> u.x).average().orElse(0);
        double y = units.stream().mapToDouble(u -> u.y).average().orElse(0);
        for (GroundwarUnit u : units) {
            u.lastX = u.x;
            u.lastY = u.y;
            u.angle = Math.atan2(Tile.toScreenY(x - u.x, y - u.y), Tile.toScreenX(x - u.x, y - u.y)); // all look to the middle
        }
        movementHandler = new GroundWarMovementHandler(POOL, 28, SIMULATION_DELAY, units, planet.surface.width, planet.surface.height, planet.surface.placement);
        movementHandler.initUnits();
    }

    /** Takes all vehicles off the map. */
    public void clear() {
        for (Collection<?> c : List.of(units, guns, rockets, explosions, minelayers, hit)) {
            c.clear();
        }
        mines.clear();
        fortifications.clear();
        battle = null;
        clock = 0;
        ready();
    }

    public void update(double seconds) {
        ruins.replaceAll((b, age) -> age + seconds);
        if (units.isEmpty() && battle == null) {
            return;
        }
        for (clock += seconds / STEP; clock >= 1; clock--) {
            step();
        }
    }

    /** The same as doGroundWarSimulation, without the clock and the pause button of the old game. */
    private void step() {
        if (battle != null) {
            lead(nonPlayer());
            if (auto) {
                lead(player());
            }
            // the old computer player stays for ever with vehicles that can't win
            if ((auto || !attacking()) && units.stream().noneMatch(u -> u.owner == battle.attacker.owner && !u.isDestroyed() && !HELPERS.contains(u.model.type))) {
                battle.groundRetreated = true;
            }
        }
        for (GroundwarExplosion e : new ArrayList<>(explosions)) {
            updateExplosion(e);
        }
        for (GroundwarRocket r : new ArrayList<>(rockets)) {
            r.lastX = r.x;
            r.lastY = r.y;
            at = place(centerOf(r.x, r.y));
            updateRocket(r);
        }
        guns.removeIf(g -> g.building.hitpoints <= 0);
        for (GroundwarGun g : guns) {
            int phase = g.fireAnimPhase;
            at = place(centerOf(g));
            updateGun(g);
            if (phase == 0 && g.fireAnimPhase == 1) {
                show.fired(g);
            }
        }
        for (GroundwarUnit u : units) {
            int phase = u.fireAnimPhase;
            at = place(centerOf(u));
            updateUnit(u);
            if (phase == 0 && u.fireAnimPhase == 1) {
                show.fired(u);
            }
        }
        at = null;
        movementHandler.doPathPlannings();
        moveUnits();
        Player winner = checkWinner();
        if (winner != null) {
            units.forEach(this::stop);
            if (explosions.isEmpty() && rockets.isEmpty()) {
                concludeBattle(winner);
            }
        }
    }

    private void lead(Player p) {
        AIGroundwar ai = new AIGroundwar(p, this);
        ai.run();
        ai.apply();
    }

    /** From the map of the old screen to ours. */
    private Point place(Point p) {
        return new Point(p.x - planet.surface.baseXOffset, p.y - planet.surface.baseYOffset);
    }

    @Override
    void concludeBattle(Player winner) {
        BattleInfo b = battle;
        Player loser = b.enemy(winner);
        boolean conquered = winner == b.attacker.owner;
        for (GroundwarUnit u : b.groundLosses) {
            u.item.count--;
            if (u.item.count <= 0) {
                (u.owner == b.attacker.owner ? b.attacker : planet).inventory().remove(u.item);
            }
        }
        if (conquered) {
            planet.takeover(winner);
            BattleSimulator.applyPlanetConquered(planet, BattleSimulator.PLANET_CONQUER_LOSS);
        } else {
            BattleSimulator.applyPlanetDefended(planet, BattleSimulator.PLANET_DEFENSE_LOSS);
        }
        planet.rebuildRoads();
        world.fleets.remove(b.attacker.id);
        result = winner == player()
            ? conquered ? planet.id + " is yours now." : "The attack of the " + loser.id + " is beaten back."
            : conquered ? "You have lost " + planet.id + " to the " + winner.id + "." : b.groundRetreated ? "Your vehicles have left " + planet.id + "." : "Your landing has failed.";
        for (GroundwarUnit u : new ArrayList<>(units)) {
            if (u.owner == loser) { // radar cars, or all of them after a retreat
                units.remove(u);
                movementHandler.removeUnit(u);
            }
        }
        guns.clear();
        fortifications.clear();
        mines.clear();
        battle = null;
        doAllocation();
    }

    // ---- what the player does ----

    public boolean fighting() {
        return battle != null;
    }

    public boolean attacking() {
        return battle != null && battle.attacker.owner == player();
    }

    public Player enemy() {
        return nonPlayer();
    }

    /** Sends the selected vehicles there; with fight they stop for every enemy on the way. */
    public void drive(Location to, boolean fight) {
        goal = to;
        if (fight) {
            doAttackMoveSelectedUnits(0, 0);
        } else {
            doMoveSelectedUnits(0, 0);
        }
    }

    /** The selected vehicles attack an enemy or a building. */
    public void order(GroundwarUnit enemy, Building b) {
        boolean any = false;
        for (GroundwarUnit u : units) {
            if (u.selected && directAttackUnits.contains(u.model.type) && (b == null || u.model.type != GroundwarUnitType.PARALIZER)) {
                if (b == null) {
                    attack(u, enemy);
                } else {
                    attack(u, b);
                }
                u.guard = false;
                any = true;
            }
        }
        effectSound(any ? SoundType.ACKNOWLEDGE_1 : SoundType.NOT_AVAILABLE);
    }

    public void halt() {
        doStopSelectedUnits();
    }

    /** Mine layers lay a mine, kamikaze tanks blow themselves up. */
    public void special() {
        units.stream().filter(u -> u.selected && !u.isDestroyed()).forEach(this::special);
    }

    public void leave() {
        if (attacking()) {
            battle.groundRetreated = true;
        }
    }

    // ---- what the drawing needs ----

    /** Where it is between two steps, in cells. */
    public double x(GroundwarUnit u) {
        return u.lastX + (u.x - u.lastX) * clock;
    }

    public double y(GroundwarUnit u) {
        return u.lastY + (u.y - u.lastY) * clock;
    }

    public double x(GroundwarRocket r) {
        return r.lastX + (r.x - r.lastX) * clock;
    }

    public double y(GroundwarRocket r) {
        return r.lastY + (r.y - r.lastY) * clock;
    }

    public static Cell picture(GroundwarObject o) {
        return (Cell) o.get();
    }

    public Collection<GroundwarRocket> rockets() {
        return rockets;
    }

    public Set<Location> mines() {
        return mines.keySet();
    }

    /** Living vehicles of the player or of the enemy. */
    public int alive(boolean own) {
        return (int) units.stream().filter(u -> !u.isDestroyed() && own == (u.owner == player())).count();
    }

    // ---- the parts of the old screen that need the rest of the old game ----

    @Override
    public Player player() {
        return world.player;
    }

    @Override
    public World world() {
        return world;
    }

    @Override
    public Planet planet() {
        return planet;
    }

    @Override
    public void askRepaint() { }

    @Override
    void selectCommand(UIComponent component) { }

    @Override
    public void effectSound(SoundType type) {
        if (type != SoundType.EXPLOSION_MEDIUM && type != SoundType.EXPLOSION_MEDIUM_2) { // these come with the explosions
            show.sound(type, at);
        }
    }

    @Override
    void createExplosion(GroundwarUnit target, ExplosionType type) {
        super.createExplosion(target, type);
        show.sound(target.model.destroy, place(centerOf(target)));
        show.died(target);
    }

    @Override
    void createExplosion(int x, int y, ExplosionType type) {
        super.createExplosion(x, y, type);
        boolean rocket = type == ExplosionType.GROUND_ROCKET_2;
        Point p = place(new Point(x, y));
        show.sound(rocket ? SoundType.GROUND_ROCKET_HIT : SoundType.EXPLOSION_MEDIUM, p);
        show.burst(p.x, p.y, rocket);
    }

    @Override
    public void damageBuilding(Building b, double damage) {
        Point before = at;
        at = place(centerOf(centerCellOf(b)));
        hit.add(b);
        boolean stood = b.hitpoints > 0;
        super.damageBuilding(b, damage);
        if (stood && b.hitpoints <= 0) {
            ruins.put(b, 0d);
            show.fell(b);
        }
        at = before;
    }
}
