package hu.openig.mechanics;

import hu.openig.core.Difficulty;
import hu.openig.core.Pair;
import hu.openig.model.AIManager;
import hu.openig.model.Building;
import hu.openig.model.BuildingModel;
import hu.openig.model.BuildingType;
import hu.openig.model.Configuration;
import hu.openig.model.GalaxyModel;
import hu.openig.model.GameEnvironment;
import hu.openig.model.Planet;
import hu.openig.model.PlanetStatistics;
import hu.openig.model.PlanetSurface;
import hu.openig.model.PlanetType;
import hu.openig.model.Player;
import hu.openig.model.ResourceAllocationStrategy;
import hu.openig.model.TaxLevel;
import hu.openig.model.Trait;
import hu.openig.model.TraitKind;
import hu.openig.model.World;
import hu.openig.scripting.EmptyScripting;
import hu.openig.utils.XElement;

import java.lang.reflect.Proxy;
import java.util.List;

/**
 * One planet in an otherwise empty world of the old game, so that its own code builds, repairs, shares
 * workers and energy and counts the money. In this package because the old game keeps its simulation step to itself.
 */
public class Rules {
    /** The old game counts in steps of ten minutes. */
    public static final int STEPS_A_DAY = 144;

    public final Planet planet;
    public final Player player;
    /** What the other planets of the player bring in a day. shortcut: as it was in the saved game, run them too once there is a star map. */
    public final double others;
    public final World world;
    private final Configuration config;
    final int planets;

    public Rules(XElement xplanet, PlanetSurface surface, BuildingModel model, XElement galaxy) {
        XElement xworld = xplanet.parent;
        config = new Configuration("");
        world = new World(nobody(GameEnvironment.class, config)) {
            {
                idSequence.set(xworld.getInt("id-sequence"));
            }
        };
        world.difficulty = Difficulty.valueOf(xworld.get("difficulty"));
        world.level = xworld.getInt("level");
        world.scripting = new EmptyScripting();
        world.buildingModel = model;
        world.galaxyModel = new GalaxyModel(null) {
            {
                for (XElement g : galaxy.childElement("population-growths").childrenWithName("growth")) {
                    populationGrowth.put(Pair.of(g.get("type"), g.get("race")), g.getDouble("value"));
                }
            }
        };

        player = somebody(xworld.get("player"), "human"); // the campaign knows no other player
        player.isMainPlayer = true;
        player.policeRatio = 5;
        world.player = player;
        for (XElement p : xworld.childrenWithName("player")) {
            if (p.get("id").equals(player.id)) {
                player.money(p.getLong("money"));
            }
        }

        planet = new Planet(xplanet.get("id"), world);
        planet.type = new PlanetType();
        planet.type.type = xplanet.get("surface-type");
        planet.surface = surface;
        planet.race = xplanet.get("race");
        planet.owner = player.id.equals(xplanet.get("owner")) ? player : somebody(xplanet.get("owner"), planet.race);
        planet.quarantineTTL = xplanet.getInt("quarantine-ttl", 0);
        planet.allocation = ResourceAllocationStrategy.valueOf(xplanet.get("allocation"));
        planet.tax = TaxLevel.valueOf(xplanet.get("tax"));
        planet.morale(xplanet.getDouble("morale", 50));
        planet.lastMorale(xplanet.getDouble("morale-last", 50));
        planet.population(xplanet.getDouble("population"));
        planet.lastPopulation(xplanet.getDouble("population-last", planet.population()));
        planet.taxIncome(xplanet.getDouble("tax-income"));
        planet.tradeIncome(xplanet.getDouble("trade-income"));

        int n = 0;
        double income = 0;
        for (XElement p : xworld.childrenWithName("planet")) {
            if (p != xplanet && player.id.equals(p.get("owner", null))) {
                n++;
                income += p.getDouble("tax-income") + p.getDouble("trade-income");
            }
        }
        planets = n + 1;
        others = income;
    }

    /** Another player. shortcut: of the traits only the one that counts on the ground, read them all when a planet of such a player is simulated. */
    public Player somebody(String id, String race) {
        Player p = new Player(world, id);
        p.ai = nobody(AIManager.class, config);
        p.race = race;
        if (List.of("Garthog", "Sullep", "Dargslan").contains(id)) { // players.xml: they never surrender
            Trait t = new Trait();
            t.kind = TraitKind.SURRENDER;
            p.traits.add(t);
        }
        return p;
    }

    /** Somebody who does nothing and only knows the settings. */
    static <T> T nobody(Class<T> who, Configuration config) {
        return who.cast(Proxy.newProxyInstance(who.getClassLoader(), new Class<?>[] { who }, (p, m, a) -> {
            Class<?> r = m.getReturnType();
            return r == Configuration.class ? config : r == String.class ? "" : r == boolean.class ? (Object) false : r == int.class ? (Object) 0 : null;
        }));
    }

    /** False once the planet has revolted or died out. */
    public boolean mine() {
        return planet.owner == player;
    }

    /** Ten minutes pass. At midnight the money comes in. */
    public void step(boolean midnight) {
        if (mine()) {
            PlanetStatistics ps = planet.getStatistics();
            ps.planetCount = planets;
            Simulator.progressPlanet(world, planet, midnight, ps, midnight ? Simulator.taxCompensation(player, planets) : 1);
            if (midnight) {
                player.addMoney(others);
            }
        }
    }

    public void share() {
        Allocator.computeNow(planet);
    }

    /** Why this can't be built anywhere on the planet now, or null. */
    public String refusal(BuildingType t) {
        return !mine() ? "This planet is not yours."
            : planet.canBuild(t) ? player.money() < t.cost ? "Not enough money." : null
            : t.research != null ? "Not researched yet."
            : t.kind.equals(BuildingType.KIND_MAIN_BUILDING) ? "There is a colony hub already."
            : planet.getStatistics().canBuildAnything() ? "No more of these on one planet." : "The colony hub must stand first.";
    }

    /** Can the old game's player do this now? */
    public boolean canUpgrade(Building b) {
        return mine() && b.canUpgrade() && b.isComplete() && !b.isSeverlyDamaged() && player.money() >= b.type.cost;
    }
}
