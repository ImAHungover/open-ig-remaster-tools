package hu.openig.model;

import hu.openig.utils.WipPort;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The whole world of the old game, but without pictures. In this package because the old game keeps its loading steps to itself. */
public class Galaxy extends World {
    public Galaxy(GameEnvironment env) {
        super(env);
    }

    /** Finds the files of the old game, but gives a small empty picture for each picture. */
    public static class Files extends ResourceLocator {
        /** The old game cuts it into up to 64 parts. */
        static final BufferedImage DOT = new BufferedImage(64, 16, BufferedImage.TYPE_BYTE_BINARY);

        public Files(String... folders) {
            super("en");
            setContainers(List.of(folders));
            scanResources();
        }

        @Override
        public BufferedImage getImage(String name, boolean optional) {
            return DOT;
        }
    }

    static Tile plain(int width, int height) {
        return new PlainTile(width, height, 8, 8);
    }

    /** The same steps as in World, without what is only for the eyes. */
    @Override
    public void loadCampaign(ResourceLocator r) {
        rl = r;
        name = definition.name;
        level = definition.level;
        params().load(definition.parameters);
        processResearches(rl.getXML(definition.tech));
        battle = new BattleModel();
        processBattle(rl.getXML(definition.battle));
        processPlayers(rl.getXML(definition.players));
        Set<String> races = new HashSet<>();
        players.values().forEach(p -> races.add(p.race));
        researches.map().values().removeIf(t -> t.race.stream().noneMatch(races::contains));
        talks = new Talks();
        talks.load(rl, definition.talks);
        walks = new Walks();
        walks.load(rl, definition.walks);
        bridge = new Bridge();
        processBridge(rl, definition.bridge);
        test = new LinkedHashMap<>();
        TestQuestion.parse(rl.getXML(definition.test), test);
        diplomacy = new LinkedHashMap<>();
        Diplomacy.parse(rl.getXML(definition.diplomacy), diplomacy);
        chats = new Chats();
        if (definition.chats != null) {
            chats.load(rl.getXML(definition.chats));
        }
        buildingModel = new BuildingModel(config, false, races) {
            @Override
            protected Tile newTile(int w, int h, BufferedImage image, BufferedImage light) {
                return plain(w, h);
            }
        };
        galaxyModel = new GalaxyModel(config) {
            @Override
            protected Tile newTile(int w, int h, BufferedImage image, BufferedImage light) {
                return plain(w, h);
            }
        };
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            WipPort wip = new WipPort(1);
            buildingModel.processBuildings(rl, definition.buildings, researches.map(), labels, pool, wip);
            galaxyModel.processGalaxy(rl, definition.galaxy, pool, wip, labels);
            wip.dec();
            wip.await();
        } catch (InterruptedException ex) {
            throw new IllegalStateException(ex);
        } finally {
            pool.shutdown();
        }
        Map<List<Object>, SurfaceEntity> same = new HashMap<>(); // 200,000 cells, but only few that differ
        for (PlanetType t : galaxyModel.planetTypes.values()) {
            for (int i = t.start; i <= t.end; i++) {
                PlanetSurface s = new PlanetSurface();
                s.variant = i;
                s.parseMap(rl.getXML(String.format(t.pattern, i)), galaxyModel, buildingModel, newIdFunc);
                s.basemap.replaceAll((at, e) -> same.computeIfAbsent(java.util.Arrays.asList(e.type, e.tile, e.virtualRow, e.virtualColumn), k -> e));
                t.surfaces.put(i, s);
            }
        }
        processPlanets(rl.getXML(definition.planets));
        for (Player p : players.values()) {
            p.ai = env.getAI(p);
            p.ai.init(p);
            p.populateProductionHistory();
        }
        applyTraits();
        processScripting(rl.getXML(definition.scripting));
    }
}
