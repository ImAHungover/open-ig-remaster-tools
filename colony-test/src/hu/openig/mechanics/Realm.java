package hu.openig.mechanics;

import hu.openig.core.Action0;
import hu.openig.model.AIManager;
import hu.openig.model.BattleInfo;
import hu.openig.model.Building;
import hu.openig.model.Configuration;
import hu.openig.model.Fleet;
import hu.openig.model.Galaxy;
import hu.openig.model.GameDefinition;
import hu.openig.model.GameEnvironment;
import hu.openig.model.InventoryItem;
import hu.openig.model.Labels;
import hu.openig.model.Message;
import hu.openig.model.PlainTile;
import hu.openig.model.Planet;
import hu.openig.model.PlanetKnowledge;
import hu.openig.model.Player;
import hu.openig.model.Profile;
import hu.openig.model.ResearchSubCategory;
import hu.openig.model.ResourceLocator;
import hu.openig.model.Traits;
import hu.openig.model.World;
import hu.openig.utils.Exceptions;
import hu.openig.utils.XElement;

import java.io.File;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Set;

/**
 * A saved game that goes on: all planets, fleets, radars and computer players, with the old game's own code. The file is only
 * read; whatever happens stays in memory. In this package because the old game keeps its simulation step to itself.
 */
public class Realm {
    /** Fleets move once a game minute. */
    public static final int STEPS_A_DAY = 1440;
    /** The old game looks at the radars and shares the workers about once a second. */
    static final int RADAR = 16;
    static final PrintStream SILENT = new PrintStream(OutputStream.nullOutputStream());

    public final World world;
    public final Player player;
    /** What has happened, the newest first. */
    public final List<String> news = new ArrayList<>();
    /** Battles so far, and those in which a planet changed hands. */
    public int battles, conquests;
    private final List<Player> players;
    private int steps;
    private final ArrayDeque<Action0> ended = new ArrayDeque<>();

    public Realm(File save, File game) throws Exception {
        ResourceLocator files = new Galaxy.Files(new File(game, "open-ig/data").getPath(), new File(game, "open-ig/images").getPath());
        XElement x = XElement.parseXMLGZ(save);
        Configuration config = new Configuration("");
        config.automaticBattle = true; // shortcut: the old rules work out all battles of fleets, ask the player when there is a space battle
        Labels labels = new Labels();
        Traits traits = new Traits();
        traits.load(files.getXML("traits"));
        Profile profile = new Profile() {
            @Override
            public void save() { // the old one writes a file each time a script unlocks a film
            }
        };
        World[] w = new World[1];
        w[0] = new Galaxy((GameEnvironment) Proxy.newProxyInstance(Realm.class.getClassLoader(), new Class<?>[] { GameEnvironment.class }, (p, m, a) -> {
            switch (m.getName()) {
            case "config":
                return config;
            case "world":
                return w[0];
            case "labels":
                return labels;
            case "traits":
                return traits;
            case "profile":
                return profile;
            case "version":
                return "0.95";
            case "simulationSpeed":
                return 1000;
            case "achievementQueue":
                return new ArrayDeque<String>();
            case "getAI":
                return leader((Player) a[0]);
            default: // films, sounds and screens are not shown, but the missions wait for their end
                for (Object o : a == null ? new Object[0] : a) {
                    if (o instanceof Action0 end) {
                        ended.add(end);
                    }
                }
                Class<?> r = m.getReturnType();
                return r == boolean.class ? (Object) false : r == int.class ? (Object) 0 : null;
            }
        }));
        world = w[0];
        world.definition = GameDefinition.parse(files, x.get("game"));
        world.labels = labels;
        List<String> names = new ArrayList<>(List.of("labels"));
        names.addAll(world.definition.labels);
        labels.load(files, names);
        world.loadCampaign(files);
        world.loadState(x);
        player = world.player;
        players = new ArrayList<>(world.players.values());
        player.clearMessages(); // known already
        look();
    }

    static AIManager leader(Player p) {
        switch (p.aiMode) {
        case TRADERS:
            return new AITrader();
        case PIRATES:
            return new AIPirate();
        case NONE:
            return new AIUser();
        default:
            return new AI();
        }
    }

    /** The part of the day that has passed. */
    public double day() {
        return (world.time.get(Calendar.HOUR_OF_DAY) * 60 + world.time.get(Calendar.MINUTE) + steps % world.params().simulationRatio()) / 1440d;
    }

    private void look() {
        player.ownPlanets().forEach(Planet::getStatistics); // this also notes how far each radar reaches
        player.ownFleets().forEach(Fleet::getStatistics);
        for (Planet p : world.planets.values()) {
            if (p.owner != null) {
                Allocator.computeNow(p);
            }
        }
        Radar.compute(world);
    }

    /** A minute passes, as in CommonResources.simulation(). */
    public void step() {
        PrintStream out = System.out;
        System.setOut(SILENT); // the computer players and the scripts talk a lot
        try {
            minute();
        } finally {
            System.setOut(out);
        }
    }

    private void minute() {
        for (int i = ended.size(); i > 0; i--) {
            ended.poll().invoke();
        }
        int ratio = world.params().simulationRatio();
        if (steps % ratio == 0) {
            Simulator.compute(world);
        }
        for (int i = steps % ratio; i < players.size(); i += ratio) { // not all in the same picture
            Player p = players.get(i);
            if (!p.isDefeated()) {
                try {
                    p.ai.prepare();
                    p.ai.manage();
                    p.ai.apply();
                } catch (RuntimeException ex) { // like the old game: this one does nothing more in this round
                    Exceptions.add(ex);
                }
            }
        }
        Simulator.moveFleets(world);
        steps++;
        for (BattleInfo b = world.pendingBattles.poll(); b != null; b = world.pendingBattles.poll()) {
            battle(b);
        }
        if (steps % RADAR == 0) {
            look();
            tell();
        }
    }

    /** The same questions as in GameWindow.startBattle(). */
    private void battle(BattleInfo b) {
        b.attacker.stop();
        Player owner = b.targetPlanet != null ? b.targetPlanet.owner : b.targetFleet.owner;
        if (!b.attacker.exists() || b.targetFleet != null && !b.targetFleet.exists()
            || b.targetPlanet != null && (owner == null || owner == b.attacker.owner || b.attacker.owner.knowledge(b.targetPlanet, PlanetKnowledge.OWNER) < 0)) {
            return;
        }
        b.originalTargetPlanetOwner = b.targetPlanet == null ? null : owner;
        new BattleSimulator(world, b).autoBattle();
        battles++;
        boolean taken = b.targetPlanet != null && b.targetPlanet.owner == b.attacker.owner;
        conquests += taken ? 1 : 0;
        if (b.attacker.owner == player || owner == player) {
            String target = b.targetPlanet != null ? b.targetPlanet.name() : b.targetFleet.name();
            news(String.format("%s (%s) attacked %s (%s): %s", b.attacker.name(), b.attacker.owner.shortName, target, owner.shortName,
                taken ? "the planet was conquered" : !b.attacker.exists() ? "the attackers were destroyed"
                    : b.targetFleet != null && !b.targetFleet.exists() ? "the defenders were destroyed" : "the attack was beaten off"));
        }
    }

    /** The old game's messages for the player. */
    private void tell() {
        for (Message m = player.peekMessage(); m != null; m = player.peekMessage()) {
            player.removeMessage(m);
            String about = m.targetPlanet != null ? m.targetPlanet.name() : m.targetFleet != null ? m.targetFleet.name()
                : m.targetProduct != null ? m.targetProduct.name : m.targetResearch != null ? m.targetResearch.name
                : m.value != null ? m.value : m.label != null ? world.labels.get(m.label) : "";
            if (m.text.contains("yesterday")) { // the money stands at the top anyway
                continue;
            }
            news(world.labels.get(m.text).replace("%s", about));
        }
    }

    public void news(String line) {
        news.add(0, String.format("%tb %<td, %<tH:%<tM   %s", world.time, line));
        if (news.size() > 50) {
            news.remove(50);
        }
    }

    // ---- one planet ----

    /** A planet as it would be in a saved game now. */
    public XElement planet(Planet p) {
        XElement all = world.saveState();
        XElement found = null;
        for (XElement x : new ArrayList<>(all.children())) {
            if (x.name.equals("planet") && x.get("id").equals(p.id)) {
                found = x;
                x.parent = all; // Colony looks up the owner there
            } else if (x.name.equals("planet")) {
                x.clear(); // of the others only the income counts
            } else if (!x.name.equals("player")) {
                all.remove(x);
            }
        }
        return found;
    }

    /** Brings back what was built, fought and earned on a planet while it was open. fought: its vehicles may have changed, too. */
    public void put(Rules r, boolean fought) {
        Planet from = r.planet;
        Planet to = world.planets.get(from.id);
        Player owner = from.owner == null ? null : world.players.get(from.owner.id);
        if (owner == null) {
            to.die();
        } else {
            if (to.owner == null) {
                to.owner = owner;
                owner.planets.put(to, PlanetKnowledge.BUILDING);
            } else if (to.owner != owner) {
                to.takeover(owner);
            }
            to.race = from.race;
            to.allocation = from.allocation;
            to.tax = from.tax;
            to.quarantineTTL = from.quarantineTTL;
            to.population(from.population());
            to.lastPopulation(from.lastPopulation());
            to.morale(from.morale());
            to.lastMorale(from.lastMorale());
            to.taxIncome(from.taxIncome());
            to.tradeIncome(from.tradeIncome());
            XElement x = new XElement("planet");
            for (Building b : from.surface.buildings.iterable()) {
                XElement xb = x.add("building");
                Object[] about = { "id", b.id, "x", b.location.x, "y", b.location.y, "type", b.type.id, "race", b.race, "enabled", b.enabled,
                    "repairing", b.repairing, "hp", b.hitpoints, "build", b.buildProgress, "level", b.upgradeLevel, "energy", b.assignedEnergy, "worker", b.assignedWorker };
                for (int i = 0; i < about.length; i += 2) {
                    xb.set((String) about[i], about[i + 1]);
                }
            }
            PlainTile.load(to.surface, world.buildingModel, x);
            if (fought) {
                Set<ResearchSubCategory> vehicles = Set.of(ResearchSubCategory.WEAPONS_TANKS, ResearchSubCategory.WEAPONS_VEHICLES);
                to.inventory.removeIf(i -> vehicles.contains(i.type.category));
                for (InventoryItem i : from.inventory.iterable()) {
                    if (i.owner == from.owner && vehicles.contains(i.type.category)) {
                        InventoryItem n = new InventoryItem(world.newId(), owner, world.researches.get(i.type.id));
                        n.count = i.count;
                        n.init();
                        to.inventory.add(n);
                    }
                }
            }
        }
        player.money(r.player.money());
        look();
    }

    /** Whether this is a fleet that the player leads. */
    public boolean mine(Fleet f) {
        return f.owner == player && world.scripting.mayControlFleet(f);
    }
}
