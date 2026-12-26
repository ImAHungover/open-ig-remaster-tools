import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.GL30;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.GLFrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.ConvexHull;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.FloatArray;

import hu.openig.core.Location;
import hu.openig.model.Building;
import hu.openig.model.Planet;
import hu.openig.model.SurfaceEntity;
import hu.openig.model.SurfaceFeature;
import hu.openig.model.Tile;
import hu.openig.utils.XElement;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Draws the colony: old pictures, new light and shadows. World units are the pixels of 1996, y points down. */
public class ColonyTest extends ApplicationAdapter {
    /** Seconds for a whole day. */
    static final float DAY = 90;

    /** The most buildings and lamps of one colony; lit.frag keeps their data in uniforms, of which there are 1024. */
    static final int HOUSES = Colony.MOST, LAMPS = 200;
    /** lit.frag looks only at the buildings and lamps near its patch of the screen. */
    static final int PATCHES_X = 40, PATCHES_Y = 24, NEAR_HOUSES = 24, NEAR_LAMPS = 32, NEAR = NEAR_HOUSES + NEAR_LAMPS;
    /** The headlights of vehicles and the lights of a battle come first. */
    static final int MOVING = 16 + Effects.LIGHTS;
    /** These and the street lamps. */
    int lamps;
    /** Headlights first, then street lamps. */
    static final float[][] LAMP_COLORS = { { 1, .95f, .8f }, { 1, .68f, .32f }, { .30f, .85f, 1 }, { 1, .62f, .28f }, { 1, .78f, .45f }, { .55f, .55f, 1 } };
    /** Ships that pass: picture, scale, height, picture column (64 for a full turn), speed, distance to the middle, delay. */
    static final Object[][] SHIPS = {
        { "cruisers/traders_freight_1_rotate", 2.2f, 230f, 60, 46f, -120f, 900f },
        { "fighters/fighter_1_rotate", 1.5f, 150f, 4, 210f, 60f, 800f },
        { "fighters/fighter_1_rotate", 1.5f, 150f, 4, 210f, 120f, 730f },
    };
    /** Steam of human buildings: building, place in its picture, size. */
    static final Object[][] STEAM = { { "NuclearPlant", .60f, .30f, 20f }, { "FusionPlant", .27f, .17f, 14f } };

    /** One flat piece of ground or road. */
    static class Cell {
        TextureRegion image, light;
        float x, y, w, h;
        boolean road;
    }

    /** Something that stands on the ground: a building or a big piece of landscape. */
    static class Block {
        TextureRegion image, light;
        float x, y, w, h;
        /** The footprint in cells: x0..x1 to the upper right, y0..y1 with y1 at the back. */
        int x0, x1, y0, y1;
        float height;
        float[] corners;
        boolean building;
        int number;
        boolean water;
        /** The highest point of the picture, from its left edge. */
        float topX;
        /** Places in its picture where it can burn. */
        List<float[]> solid;
        final List<float[]> steam = new ArrayList<>();
    }

    final File shots;
    Colony colony;
    /** All pictures of this colony in one texture, and where each one is. */
    FrameBuffer atlas;
    /** How much of its height is used. */
    int needed;
    final Map<String, TextureRegion> regions = new java.util.HashMap<>();
    SpriteBatch batch;
    ShapeRenderer shapes;
    ShaderProgram lit, glow, blur, bright, film, fire;
    FrameBuffer shadow, shadow2, ground, scene;
    final FrameBuffer[] bloom = new FrameBuffer[4];
    Texture atlasTexture, noise;
    TextureRegion puff;
    final TextureRegion[][] carImages = new TextureRegion[4][32];
    final List<Car> cars = new ArrayList<>();
    final List<Ship> ships = new ArrayList<>();
    final ConvexHull hull = new ConvexHull();
    /** The buildings for lit.frag: place, picture, night picture, left and front corner, right corner. */
    final float[] rect = new float[HOUSES * 4], uv = new float[HOUSES * 4], uvLight = new float[HOUSES * 4], base = new float[HOUSES * 4];
    final float[] right = new float[HOUSES * 2];
    final float[] sky = new float[3];
    /** 1 = all new effects, 0 = the plain pictures. */
    float fx = 1;
    float rain, rainTarget;
    float seconds;
    float left, top, east, bottom;
    /** The middle of the city. */
    float middleX, middleY;
    BitmapFont font;
    final OrthographicCamera cam = new OrthographicCamera();
    final OrthographicCamera hud = new OrthographicCamera();
    final List<Cell> cells = new ArrayList<>();
    final List<Block> blocks = new ArrayList<>();
    TextureRegion white;
    final float[] lamp = new float[LAMPS * 4], color = new float[LAMPS * 3];
    Pixmap near;
    Texture lists;
    /** The longest lists so far, for the check. */
    int mostHouses, mostLamps;
    final List<Post> posts = new ArrayList<>();
    TextureRegion post;
    final TextureRegion[] smoke = new TextureRegion[3];
    final Effects effects = new Effects(this);
    final Battle battle = new Battle(this);
    final Block[] houses = new Block[HOUSES];
    float zoomTarget = .5f;
    /** 0 = midnight, .5 = noon. */
    float time = .45f;
    boolean timeRuns = true;

    /** The saved game whose planets can be chosen; 0 is the newest. */
    int save;
    List<File> saves = List.of();
    List<XElement> planets = List.of();
    boolean choosing;
    /** A line for the player, for example why something could not be opened. */
    String note = "";
    /** What to load after the next picture, so that the word "Loading" can be seen. */
    XElement next;
    /** Pictures until it is loaded. */
    int loading;
    /** The picture run of planets or of battles on them; null is the showcase city. */
    String tour;
    /** The top of each picture and the solid places in it, by its name in the atlas; only for buildings. */
    final Map<String, Float> tops = new java.util.HashMap<>();
    final Map<String, List<float[]>> solids = new java.util.HashMap<>();
    /** Where a building's picture is solid, in MASK x MASK parts, for clicks. */
    final Map<String, boolean[]> masks = new java.util.HashMap<>();
    static final int MASK = 64;
    /** What colony.look() said when the scene was put together. */
    int look;
    /** The panels of a planet of the player. */
    final Panels panels = new Panels(this);
    final StarMap map = new StarMap(this);
    /** The planet of the star map that is open now; what happens on it goes back to the map. */
    Planet visited;
    /** Who owned it at that time. */
    hu.openig.model.Player host;
    /** The planet of the star map that is opened after the next picture. */
    Planet arrival;

    ColonyTest(File shots, String tour) {
        this.shots = shots;
        this.tour = tour;
    }

    /** Reads the list of planets from the n-th newest saved game. */
    void readSave(int n) {
        try {
            saves = Colony.saves();
            save = MathUtils.clamp(n, 0, Math.max(0, saves.size() - 1));
            boolean here = !saves.isEmpty() && saves.get(save).equals(map.file);
            planets = saves.isEmpty() ? List.of() : Colony.planets(here ? map.realm.world.saveState() : XElement.parseXMLGZ(saves.get(save)));
            note = saves.isEmpty() ? "No saved games found in " + Colony.SAVES : "";
        } catch (Exception ex) {
            planets = List.of();
            note = "This saved game can't be read: " + ex.getMessage();
        }
    }

    /** The built-in font of libGDX lacks letters such as the o with two strokes, and it is blurred on this screen: this one is drawn twice as big. */
    static BitmapFont font() {
        int side = 1024;
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(side, side / 2, java.awt.image.BufferedImage.TYPE_BYTE_GRAY);
        java.awt.Graphics2D g = image.createGraphics();
        g.setFont(new java.awt.Font("Helvetica Neue", java.awt.Font.PLAIN, 28));
        g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        java.awt.FontMetrics m = g.getFontMetrics();
        BitmapFont.BitmapFontData d = new BitmapFont.BitmapFontData();
        int cell = m.getHeight() + 2;
        int x = 1;
        int y = 1;
        for (char c = ' '; c < 0x180; c++) {
            int w = m.charWidth(c);
            if (x + w + 5 > side) {
                x = 1;
                y += cell + 1;
            }
            g.drawString(String.valueOf(c), x + 2, y + m.getAscent());
            BitmapFont.Glyph l = new BitmapFont.Glyph();
            l.id = c;
            l.srcX = x;
            l.srcY = y;
            l.width = w + 4;
            l.height = cell;
            l.xoffset = -2;
            l.yoffset = -cell;
            l.xadvance = w;
            d.setGlyph(c, l);
            x += w + 5;
        }
        g.dispose();
        d.missingGlyph = d.getGlyph('?');
        d.capHeight = 20;
        d.xHeight = 15;
        d.lineHeight = cell;
        d.ascent = m.getAscent() - d.capHeight;
        d.descent = -m.getDescent();
        d.down = -cell;
        d.spaceXadvance = m.charWidth(' ');
        Pixmap p = new Pixmap(side, side / 2, Pixmap.Format.RGBA8888);
        byte[] gray = ((java.awt.image.DataBufferByte) image.getRaster().getDataBuffer()).getData();
        for (byte b : gray) {
            p.getPixels().put(b).put(b).put(b).put(b); // the batch wants colours that are multiplied with alpha
        }
        p.getPixels().rewind();
        Texture t = new Texture(p);
        p.dispose();
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        BitmapFont f = new BitmapFont(d, new TextureRegion(t), false);
        f.getData().setScale(.5f);
        return f;
    }

    /** The galaxy goes on around the planets. */
    boolean living() {
        return shots == null || "map".equals(tour);
    }

    /** The star map of a saved game; the one that goes on already just goes on. */
    void toMap(File from) {
        if (!map.on && colony != null && colony.war.fighting()) {
            note = "First end the battle.";
            return;
        }
        leave();
        try {
            map.load(from);
            note = "";
        } catch (Exception ex) {
            note = "This saved game can't be read: " + ex.getMessage();
        }
        if (map.realm != null) {
            choosing = false;
            planets = List.of();
            map.show();
        } else if (map.on || colony == null) {
            openPlanet(null);
        }
    }

    /** Brings back to the star map what has happened on the planet that is open. */
    void leave() {
        if (visited != null) {
            map.realm.put(colony.ground, !colony.war.result.isEmpty());
            visited = null;
        }
    }

    /** Opens a planet of the star map after the next picture. */
    void arrive(Planet p) {
        arrival = p;
        loading = 2;
    }

    void openVisited(Planet p) {
        leave();
        openPlanet(map.realm.planet(p));
        if (!map.on) {
            visited = p;
            host = p.owner;
            time = map.day();
            colony.steps = (int) (time * hu.openig.mechanics.Rules.STEPS_A_DAY);
        }
    }

    /** Opens a planet of the saved game, or the showcase city for null. */
    void openPlanet(XElement planet) {
        try {
            leave();
            Colony c = planet == null ? new Colony() : new Colony(planet);
            note = "";
            map.hide();
            open(c);
        } catch (Exception ex) {
            if (map.on) {
                note = "This planet can't be opened: " + ex.getMessage();
                return;
            }
            if (colony == null || atlas == null || cells.isEmpty()) {
                throw new IllegalStateException(ex); // nothing left that could be shown
            }
            note = "This planet can't be opened: " + ex.getMessage();
        }
    }

    @Override
    public void create() {
        saves = Colony.saves();
        if (!living()) {
            readSave(0);
        }
        batch = new SpriteBatch(4000);
        batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes = new ShapeRenderer();
        Pixmap random = new Pixmap(256, 256, Pixmap.Format.RGB888);
        byte[] values = new byte[256 * 256 * 3];
        new java.util.Random(1).nextBytes(values);
        random.getPixels().put(values).rewind();
        noise = new Texture(random);
        random.dispose();
        noise.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        noise.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        ShaderProgram.pedantic = false;
        lit = shader("lit");
        glow = shader("glow");
        blur = shader("blur");
        bright = shader("bright");
        film = shader("final");
        fire = shader("fire");
        font = font();
        near = new Pixmap(PATCHES_X * NEAR, PATCHES_Y, Pixmap.Format.Alpha);
        lists = new Texture(near); // nearest dot, no mixing
        Gdx.input.setInputProcessor(new Controls());
        if (!living() || saves.isEmpty()) {
            openPlanet(null);
        } else {
            resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
            toMap(saves.get(0));
        }
        if (shots != null) {
            timeRuns = false;
        }
        if (tour != null) {
            Gdx.graphics.setVSync(false);
            Gdx.graphics.setForegroundFPS(0);
        }
    }

    /** Shows this colony instead of the last one. */
    void open(Colony next) {
        cars.clear();
        panels.reset();
        left = top = 1e9f;
        east = bottom = -1e9f;
        colony = next;
        effects.reset();
        load();
        battle.reset();
        colony.war.show = battle;
        cam.position.set(middleX, middleY, 0);
    }

    static ShaderProgram shader(String name) {
        ShaderProgram p = new ShaderProgram(Gdx.files.classpath("quad.vert").readString(), Gdx.files.classpath("noise.glsl").readString()
            + "#define HOUSES " + HOUSES + "\n#define LAMPS " + LAMPS + "\n#define PATCHES_X " + PATCHES_X + "\n#define PATCHES_Y " + PATCHES_Y
            + "\n#define NEAR_HOUSES " + NEAR_HOUSES + "\n#define NEAR_LAMPS " + NEAR_LAMPS + "\n" + Gdx.files.classpath(name + ".frag").readString());
        if (!p.isCompiled()) {
            throw new IllegalStateException(name + ": " + p.getLog());
        }
        return p;
    }

    /** A street lamp on the pavement in front of a building. */
    static class Post {
        float x, y, radius;
        int slot;
        float[] color;
    }

    /** Lamps along both front walls, one for every six cells. */
    void posts(Block b) {
        for (int wall = 0; wall < 2; wall++) {
            int cells = wall == 0 ? b.y1 - b.y0 + 1 : b.x1 - b.x0 + 1;
            int n = (cells + 5) / 6;
            for (int i = 0; i < n; i++) {
                Post p = new Post();
                float along = (i + .5f) * cells / n - .5f;
                p.x = wall == 0 ? b.x0 - .565f : b.x0 + along;
                p.y = wall == 0 ? b.y0 + along : b.y0 - .565f;
                p.radius = 74 + 7 * (float) cells / n;
                p.color = LAMP_COLORS[1 + b.number % (LAMP_COLORS.length - 1)];
                posts.add(p);
            }
        }
    }

    /** Screen place of a point on the ground; whole numbers are the middle of a cell, up is in cells. */
    static float gx(double x, double y) {
        return px(x, y) + 29;
    }

    static float gy(double x, double y, float up) {
        return py(x, y) + 13.5f - 27 * up;
    }

    /** Hover cars: they follow the roads at random and wait behind vehicles. */
    class Car {
        Location from, to;
        float t, angle;
        double x, y;
        final float speed = MathUtils.random(1.3f, 2.1f);
        final int color = MathUtils.random(3);

        Car(Location at) {
            from = at;
            to = at;
            update(0);
        }

        void update(float dt) {
            t += dt * speed;
            if (t >= 1 || from.equals(to)) {
                List<Location> next = new ArrayList<>();
                for (Location l : new Location[] { Location.of(to.x + 1, to.y), Location.of(to.x - 1, to.y), Location.of(to.x, to.y + 1), Location.of(to.x, to.y - 1) }) {
                    if (colony.isRoad(l) && !l.equals(from) && colony.isFree(l)) {
                        next.add(l);
                    }
                }
                if (colony.danger(to) < 8 && next.size() > 1) { // away from the fight
                    next.sort((a, b) -> Double.compare(colony.danger(b), colony.danger(a)));
                    next.subList(1, next.size()).clear();
                }
                if (next.isEmpty()) {
                    t = Math.min(t, 1);
                    if (colony.isFree(from)) {
                        next.add(from);
                    }
                }
                if (!next.isEmpty()) {
                    Location now = to;
                    to = next.get(MathUtils.random(next.size() - 1));
                    from = now;
                    t = 0;
                }
            }
            x = MathUtils.lerp(from.x, to.x, t);
            y = MathUtils.lerp(from.y, to.y, t);
            if (!from.equals(to)) {
                float want = MathUtils.atan2(to.y - from.y, to.x - from.x) * MathUtils.radiansToDegrees;
                angle = MathUtils.lerpAngleDeg(angle, want, dt == 0 ? 1 : Math.min(1, dt * 9));
            }
        }

        /** Keeps to the right side of the road. */
        float screenX() {
            return gx(groundX(0), groundY(0));
        }

        float screenY() {
            return gy(groundX(0), groundY(0), 0);
        }

        /** A point in front of the car's middle, in cells. The angle is on the ground, not on the screen. */
        float groundX(float ahead) {
            return (float) x + MathUtils.sinDeg(angle) * .145f + MathUtils.cosDeg(angle) * ahead;
        }

        float groundY(float ahead) {
            return (float) y - MathUtils.cosDeg(angle) * .145f + MathUtils.sinDeg(angle) * ahead;
        }
    }

    /** Flies over the colony on a straight line, again and again. */
    class Ship {
        final TextureRegion image;
        final float size, height, angle, speed, startX, startY, length = 2600;
        final float delay;

        Ship(String name, float scale, float height, int column, float speed, float offset, float delay) {
            TextureRegion r = regions.get("ship_" + new File(name).getName() + column);
            image = new TextureRegion(r);
            image.flip(false, true);
            size = r.getRegionWidth() / 4f * scale;
            this.height = height;
            this.speed = speed;
            this.delay = delay;
            angle = column * 360f / 64;
            startX = middleX - MathUtils.sinDeg(angle) * offset - MathUtils.cosDeg(angle) * length / 2;
            startY = middleY + MathUtils.cosDeg(angle) * offset - MathUtils.sinDeg(angle) * length / 2 + height;
        }

        float way(float seconds) {
            return (seconds * speed + delay) % (length * 1.6f);
        }

        float x(float seconds) {
            return startX + MathUtils.cosDeg(angle) * way(seconds);
        }

        float y(float seconds) {
            return startY + MathUtils.sinDeg(angle) * way(seconds);
        }
    }

    /** The n-th road cell, always the same one. */
    Location road(int n) {
        List<Location> r = new ArrayList<>();
        for (Location l : colony.surface.buildingmap.keySet()) {
            if (colony.isRoad(l)) {
                r.add(l);
            }
        }
        r.sort((a, b) -> a.x != b.x ? Integer.compare(a.x, b.x) : Integer.compare(a.y, b.y));
        return r.get(n % r.size());
    }

    static float px(double x, double y) {
        return (float) Tile.toScreenX(x, y);
    }

    static float py(double x, double y) {
        return (float) Tile.toScreenY(x, y);
    }

    // ---- pictures ----

    /** The name and file of every picture that a colony needs. */
    static Map<String, File> files(Colony colony) {
        Map<String, File> files = new java.util.HashMap<>();
        java.util.Set<Tile> all = new java.util.HashSet<>();
        colony.surface.basemap.values().forEach(se -> all.add(se.tile));
        colony.surface.buildingmap.values().forEach(se -> all.add(se.tile));
        // new roads need other pieces, also after a battle, and a building site is paved
        all.addAll(colony.model.roadTiles.get(colony.ground.planet.race).values());
        all.add(colony.pavement);
        colony.war.ruins.keySet().forEach(b -> all.add(b.tileset.normal));
        if (colony.wanted != null) {
            all.add(colony.wanted.tileset.get(colony.ground.planet.race).normal);
        }
        for (Tile t : all) {
            files.put(key(t), Colony.detail(colony.images.get(t)));
            if (colony.lights.containsKey(t)) {
                files.put(key(t) + "L", Colony.detail(colony.lights.get(t)));
            }
        }
        for (File f : new File("details").listFiles((d, n) -> n.matches("(car|smoke|ship_|lamp).*"))) {
            files.put(f.getName().replace(".png", ""), f);
        }
        return files;
    }

    void load() {
        pictures();
        scene();
    }

    /** Puts all pictures of this colony into one texture; no copies stay in main memory. */
    void pictures() {
        if (!new File("details/lamp.png").exists()) {
            throw new IllegalStateException("Run make_details.py first, see its first lines");
        }
        Map<String, File> files = files(colony);
        regions.clear();
        fill(files);
        puff = regions.get("puff");
        white = regions.get("white");
        for (int i = 0; i < carImages.length; i++) {
            TextureRegion r = regions.get("car" + i);
            for (int k = 0; k < 32; k++) {
                carImages[i][k] = new TextureRegion(r, k % 8 * 96, k / 8 * 96, 96, 96);
                carImages[i][k].flip(false, true);
            }
        }
        post = region("lamp");
        for (int i = 0; i < smoke.length; i++) {
            smoke[i] = region("smoke" + i);
        }
        ships.clear();
        for (Object[] f : SHIPS) {
            ships.add(new Ship((String) f[0], (float) f[1], (float) f[2], (int) f[3], (float) f[4], (float) f[5], (float) f[6]));
        }
    }

    /** Puts together what is drawn: ground, roads, buildings, lamps and cars. */
    void scene() {
        for (java.util.Collection<?> c : List.of(cells, blocks, posts, colony.houses)) {
            c.clear();
        }
        colony.surface.buildings.iterable().forEach(colony.houses::add);
        colony.houses.addAll(colony.war.ruins.keySet());
        colony.houses.sort(java.util.Comparator.comparingInt(b -> b.id)); // the order stays when one falls
        look = colony.look();
        addBorder();
        addCells(colony.surface.basemap);
        addCells(colony.surface.buildingmap);
        for (SurfaceFeature f : colony.surface.features) {
            blocks.add(block(f.tile, f.location));
        }
        if (colony.houses.size() > HOUSES) {
            throw new IllegalStateException(colony.name + " has more than " + HOUSES + " buildings");
        }
        middleX = middleY = 0;
        Map<Location, SurfaceEntity> site = new java.util.HashMap<>();
        for (Building b : colony.houses) {
            Block k = block(b.tileset.normal, b.location);
            k.building = true;
            k.number = colony.houses.indexOf(b);
            houses[k.number] = k;
            k.solid = solids.get(key(b.tileset.normal));
            k.topX = tops.get(key(b.tileset.normal)) * k.w;
            boolean human = b.race.equals(Colony.TECH);
            k.water = human && b.type.id.equals("Park");
            for (Object[] st : STEAM) {
                if (human && st[0].equals(b.type.id)) {
                    k.steam.add(new float[] { (float) st[1], (float) st[2], (float) st[3] });
                }
            }
            k.light = b.enabled && b.buildProgress >= b.type.hitpoints ? region(key(b.tileset.normal) + "L") : null;
            blocks.add(k);
            for (int i = 0; b.isConstructing() && i < b.width() * b.height(); i++) { // the site
                Location l = Location.of(b.location.x + i % b.width(), b.location.y - i / b.width());
                SurfaceEntity se = new SurfaceEntity();
                se.tile = colony.pavement;
                site.put(l, se);
            }
            int n = k.number;
            System.arraycopy(new float[] { k.x, k.y, k.w, k.h }, 0, rect, n * 4, 4);
            place(k.image, uv, n);
            place(k.light == null ? new TextureRegion(puff, 0, 0, 1, 1) : k.light, uvLight, n);
            System.arraycopy(new float[] { k.corners[0], k.corners[1], k.corners[6], k.corners[7] }, 0, base, n * 4, 4);
            System.arraycopy(k.corners, 4, right, n * 2, 2);
            middleX += (k.corners[0] + k.corners[4]) / 2 / colony.houses.size();
            middleY += (k.corners[3] + k.corners[7]) / 2 / colony.houses.size();
        }
        addCells(site);
        sortBlocks();
        for (Block b : blocks) {
            if (b.building) {
                posts(b);
            }
        }
        // shortcut: lamps above the limit are left out, put them into a texture when a city needs more
        posts.subList(Math.min(posts.size(), LAMPS - MOVING), posts.size()).clear();
        for (Post p : posts) {
            p.slot = slot(p.x, p.y);
        }
        lamps = MOVING + posts.size();
        long roads = colony.surface.buildingmap.keySet().stream().filter(colony::isRoad).count();
        cars.removeIf(c -> !colony.isRoad(c.from) || !colony.isRoad(c.to));
        for (int i = cars.size(); i < Math.min(22, roads / 8); i++) {
            cars.add(new Car(road(i * 37)));
        }
    }

    /** The building whose picture or floor is at this point, the nearest to the viewer first. */
    Building house(Vector3 w) {
        for (int i = blocks.size() - 1; i >= 0; i--) {
            Block b = blocks.get(i);
            int x = (int) ((w.x - b.x) / b.w * MASK);
            int y = (int) ((w.y - b.y) / b.h * MASK);
            if (b.building && w.x >= b.x && x < MASK && w.y >= b.y && y < MASK) {
                Building h = colony.houses.get(b.number);
                boolean there = h.hitpoints > 0 && (float) y / MASK >= 1 - (float) h.buildProgress / h.type.hitpoints; // the rest is not built yet
                if (there && masks.get(key(h.tileset.normal))[y * MASK + x]) {
                    return h;
                }
            }
        }
        return colony.at(cell(w));
    }

    /** The cell at a point of the picture. */
    static Location cell(Vector3 w) {
        float ty = -(30 * (w.y - 14) + 12 * (w.x - 28)) / 786f;
        return Location.of(Math.round((w.x - 28 + ty * 28) / 30f), Math.round(ty));
    }

    /** What fills the atlas. */
    Texture strip;
    SpriteBatch copy;
    /** The atlas also has smaller versions for a far view; the last one is 32 times smaller. */
    static final int SMALLER = 5;
    /** The atlas is made once and used again for each planet: the driver gives old ones back much too late. */
    static final int ATLAS = 8192, ATLAS_HEIGHT = 3776, GAP = 4;

    /** Draws all pictures into the atlas, strip by strip, because the driver keeps two more copies of whatever is uploaded. */
    void fill(Map<String, File> files) {
        Map<String, int[]> places = new java.util.HashMap<>();
        needed = arrange(files, places, ATLAS, ATLAS_HEIGHT);
        if (atlas == null) {
            atlas = atlas(ATLAS, ATLAS_HEIGHT);
            atlasTexture = atlas.getColorBufferTexture();
        }
        paint(atlas, files, places, regions);
    }

    /** An empty texture with room for its smaller versions. */
    static FrameBuffer atlas(int width, int height) {
        GLFrameBuffer.FrameBufferBuilder b = new GLFrameBuffer.FrameBufferBuilder(width, height);
        b.addColorTextureAttachment(GL20.GL_RGBA, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE);
        FrameBuffer f = b.build();
        f.getColorBufferTexture().bind();
        for (int i = 1; i <= SMALLER; i++) { // now, while it is empty: later the driver would copy it all to main memory and leave it there
            Gdx.gl.glTexImage2D(GL20.GL_TEXTURE_2D, i, GL20.GL_RGBA, width >> i, height >> i, 0, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, null);
        }
        Gdx.gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL30.GL_TEXTURE_MAX_LEVEL, SMALLER);
        f.getColorBufferTexture().setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        return f;
    }

    /** Draws the pictures to their places in an atlas and notes where each one is. */
    void paint(FrameBuffer atlas, Map<String, File> files, Map<String, int[]> places, Map<String, TextureRegion> regions) {
        int rows = 256;
        int wide = 4096;
        if (strip == null) {
            strip = new Texture(wide, rows, Pixmap.Format.RGBA8888);
            strip.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            copy = new SpriteBatch(1);
        }
        copy.getProjectionMatrix().setToOrtho2D(0, 0, atlas.getWidth(), atlas.getHeight());
        atlas.begin();
        clear();
        java.util.Set<String> buildings = new java.util.HashSet<>();
        if (atlas == this.atlas) {
            colony.surface.buildings.iterable().forEach(b -> buildings.add(key(b.tileset.normal)));
            colony.war.ruins.keySet().forEach(b -> buildings.add(key(b.tileset.normal)));
            if (colony.wanted != null) {
                buildings.add(key(colony.wanted.tileset.get(colony.ground.planet.race).normal));
            }
            tops.clear();
            solids.clear();
            masks.clear();
        }
        for (String name : places.keySet()) {
            Pixmap p = picture(name, files.get(name));
            int w = p.getWidth();
            int h = p.getHeight();
            int[] at = places.get(name);
            if (buildings.contains(name)) {
                tops.put(name, top(p));
                solids.put(name, solid(p));
                boolean[] mask = new boolean[MASK * MASK];
                for (int i = 0; i < mask.length; i++) {
                    mask[i] = (p.getPixel((i % MASK * 2 + 1) * w / MASK / 2, (i / MASK * 2 + 1) * h / MASK / 2) & 0xFF) > 100;
                }
                masks.put(name, mask);
            }
            // multiply the colours with alpha: the clear parts still hold white or old colours; light pictures and our own are done already
            boolean ready = name.endsWith("L") || !files.containsKey(name);
            copy.setBlendFunctionSeparate(ready ? GL20.GL_ONE : GL20.GL_SRC_ALPHA, GL20.GL_ZERO, GL20.GL_ONE, GL20.GL_ZERO);
            for (int y = 0; y < h; y += rows) {
                int n = Math.min(rows, h - y);
                java.nio.ByteBuffer part = p.getPixels().duplicate();
                part.position(y * w * 4);
                strip.bind();
                Gdx.gl.glTexSubImage2D(GL20.GL_TEXTURE_2D, 0, 0, 0, w, n, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, part.slice());
                copy.begin();
                copy.draw(strip, at[0], at[1] + (float) y * at[3] / h, at[2], (float) n * at[3] / h, 0, 0, (float) w / wide, (float) n / rows);
                copy.end();
            }
            regions.put(name, new TextureRegion(atlas.getColorBufferTexture(), at[0], at[1], at[2], at[3]));
            p.dispose();
        }
        atlas.end();
        atlas.getColorBufferTexture().bind();
        Gdx.gl.glGenerateMipmap(GL20.GL_TEXTURE_2D);
    }

    /** Finds a place for each picture, the highest first, always where it can lie lowest. Returns the height that is needed. */
    static int arrange(Map<String, File> files, Map<String, int[]> places, int width, int most) {
        // the few planets with too much landscape and the few battles with too many kinds of vehicles get their big pictures a little smaller
        for (float scale = 1; scale > .4f; scale *= .95f) {
            int height = arrange(files, places, width, scale);
            if (height <= most) {
                return height;
            }
        }
        throw new IllegalStateException("lit.frag needs all pictures in one texture");
    }

    static int arrange(Map<String, File> files, Map<String, int[]> places, int width, float scale) {
        Map<String, int[]> sizes = new java.util.HashMap<>();
        files.forEach((name, f) -> {
            int[] size = Colony.size(f);
            if (name.matches("t\\d+L?|unit_.*matrix") && size[0] > 240) { // only buildings and landscape; roads and the rest are used by their size
                size = new int[] { Math.round(size[0] * scale), Math.round(size[1] * scale) };
            }
            sizes.put(name, size);
        });
        if (width == ATLAS) {
            sizes.put("white", new int[] { 4, 4 });
            sizes.put("puff", new int[] { 64, 64 });
        }
        int step = 8;
        int[] skyline = new int[width / step];
        List<String> names = new ArrayList<>(sizes.keySet());
        names.sort((a, b) -> sizes.get(b)[1] - sizes.get(a)[1]);
        for (String name : names) {
            int n = (sizes.get(name)[0] + GAP + step - 1) / step;
            int best = -1;
            int low = Integer.MAX_VALUE;
            for (int i = 0; i + n <= skyline.length; i++) {
                int y = 0;
                for (int k = i; k < i + n && y < low; k++) {
                    y = Math.max(y, skyline[k]);
                }
                if (y < low) {
                    low = y;
                    best = i;
                }
            }
            places.put(name, new int[] { best * step, low, sizes.get(name)[0], sizes.get(name)[1] });
            Arrays.fill(skyline, best, best + n, low + sizes.get(name)[1] + GAP);
        }
        return Arrays.stream(skyline).max().getAsInt();
    }

    /** A picture from its file, or one of our own: a white dot and a soft round spot. */
    static Pixmap picture(String name, File f) {
        if (f != null) {
            Pixmap p = new Pixmap(new FileHandle(f));
            if (p.getFormat() != Pixmap.Format.RGBA8888) {
                Pixmap q = new Pixmap(p.getWidth(), p.getHeight(), Pixmap.Format.RGBA8888);
                q.setBlending(Pixmap.Blending.None);
                q.drawPixmap(p, 0, 0);
                p.dispose();
                return q;
            }
            return p;
        }
        int n = name.equals("white") ? 4 : 64;
        Pixmap p = new Pixmap(n, n, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        for (int i = 0; i < n * n; i++) {
            float d = 1 - Math.min(1, (float) Math.hypot(i % n - 31.5, i / n - 31.5) / 31.5f);
            float a = n == 4 ? 1 : d * d * (3 - 2 * d);
            p.setColor(a, a, a, a);
            p.drawPixel(i % n, i / n);
        }
        return p;
    }

    /** Left, top, width and height of a picture in the atlas. */
    static void place(TextureRegion r, float[] to, int n) {
        float top = Math.min(r.getV(), r.getV2());
        System.arraycopy(new float[] { r.getU(), top, r.getU2() - r.getU(), Math.max(r.getV(), r.getV2()) - top }, 0, to, n * 4, 4);
    }

    /** The x of the highest solid pixel, as a part of the width. */
    static float top(Pixmap p) {
        for (int i = 0; i < p.getWidth() * p.getHeight(); i++) {
            if ((p.getPixel(i % p.getWidth(), i / p.getWidth()) & 0xFF) > 200) {
                return (float) (i % p.getWidth()) / p.getWidth();
            }
        }
        return 0;
    }

    /** Eight solid places in the middle of a picture, as parts of its width and height. */
    static List<float[]> solid(Pixmap p) {
        List<float[]> found = new ArrayList<>();
        for (int i = 0; i < 400 && found.size() < 8; i++) {
            float x = .12f + .76f * (i * .618034f % 1);
            float y = .12f + .62f * (i * .7548777f % 1);
            if ((p.getPixel((int) (x * p.getWidth()), (int) (y * p.getHeight())) & 0xFF) > 200) {
                found.add(new float[] { x, y });
            }
        }
        return found;
    }

    static String key(Tile t) {
        return "t" + System.identityHashCode(t);
    }

    TextureRegion region(String name) {
        TextureRegion r = regions.get(name);
        if (r != null) {
            r = new TextureRegion(r);
            r.flip(false, true);
        }
        return r;
    }

    /** All flat pieces of the map. They are drawn a little bigger, so that no gap shows between them. */
    void addCells(Map<Location, SurfaceEntity> map) {
        for (Map.Entry<Location, SurfaceEntity> e : map.entrySet()) {
            Tile t = e.getValue().tile;
            if (tall(t)) {
                if (!colony.surface.buildingmap.containsKey(e.getKey())) { // the city has cleared the others
                    blocks.add(block(t, e.getKey()));
                }
            } else if (t.width == 1 && t.height == 1) {
                Cell c = new Cell();
                boolean street = map == colony.surface.buildingmap;
                c.road = street || t == colony.pavement;
                c.image = region(key(t));
                c.light = region(key(t) + "L");
                c.w = t.imageWidth + 2.6f;
                c.h = t.imageHeight + 1.6f;
                c.x = px(e.getKey().x, e.getKey().y) - .3f;
                c.y = py(e.getKey().x, e.getKey().y) + 27.8f - c.h;
                if (street && c.image.getRegionWidth() == 240) { // drawn by make_details.py, a hair larger than the cell on every side
                    c.x = px(e.getKey().x, e.getKey().y) - 1;
                    c.y = py(e.getKey().x, e.getKey().y) - 1;
                    c.w = 60;
                    c.h = 29;
                }
                cells.add(c);
            }
        }
    }

    /** A tree or rock on one cell: it stands up, so it is not part of the flat ground. */
    static boolean tall(Tile t) {
        return t.width == 1 && t.height == 1 && t.imageHeight > 30;
    }

    /** Ground beyond the map border and below pavement and big pieces of landscape, so no black edge shows. */
    void addBorder() {
        Map<Location, SurfaceEntity> map = colony.surface.basemap;
        for (Location l : map.keySet()) {
            left = Math.min(left, px(l.x, l.y));
            east = Math.max(east, px(l.x, l.y) + 58);
            top = Math.min(top, py(l.x, l.y));
            bottom = Math.max(bottom, py(l.x, l.y) + 27);
        }
        Map<Location, SurfaceEntity> more = new java.util.HashMap<>();
        float mx = (left + east) / 2;
        float my = (top + bottom) / 2;
        for (int x = -120; x < 120; x++) {
            for (int y = -160; y < 60; y++) {
                Location l = Location.of(x, y);
                float sx = px(x, y);
                float sy = py(x, y);
                if ((map.containsKey(l) && map.get(l).tile.width * map.get(l).tile.height == 1 && !tall(map.get(l).tile) && map.get(l).tile != colony.pavement) || sx < left - 700 || sx > east + 700 || sy < top - 500 || sy > bottom + 500) {
                    continue;
                }
                for (float k = map.containsKey(l) ? .99f : .97f; k > 0 && !more.containsKey(l); k -= .02f) {
                    float wx = mx + (sx - mx) * k;
                    float wy = my + (sy - my) * k;
                    double ty = -(30 * wy + 12 * wx) / 786f;
                    SurfaceEntity se = map.get(Location.of((int) Math.round((wx + 28 * ty) / 30), (int) Math.round(ty)));
                    if (se != null && se.tile.width == 1 && se.tile.height == 1 && se.tile.imageHeight <= 28 && se.tile != colony.pavement) {
                        more.put(l, se);
                    }
                }
            }
        }
        addCells(more);
    }

    Block block(Tile t, Location at) {
        Block b = new Block();
        b.image = region(key(t));
        b.x0 = at.x;
        b.x1 = at.x + t.width - 1;
        b.y1 = at.y;
        b.y0 = at.y - t.height + 1;
        b.w = t.imageWidth;
        b.h = t.imageHeight;
        b.x = px(b.x0, b.y1);
        b.y = py(b.x0, b.y0) + 27 - b.h;
        b.height = Math.max(0, b.h - (t.width * 12 + t.height * 15));
        float lx = b.x;
        float ly = py(b.x0, b.y1) + 12;
        b.corners = new float[] { lx, ly, lx + t.width * 30, ly - t.width * 12,
            lx + t.width * 30 + t.height * 28, ly - t.width * 12 + t.height * 15, lx + t.height * 28, ly + t.height * 15 };
        return b;
    }

    /** Does a stand behind b? Smaller x and smaller y are nearer to the viewer. */
    static boolean behind(Block a, double x0, double y0, double x1, double y1) {
        return a.x0 > x1 || a.y0 > y1;
    }

    /** Back to front. Only blocks that touch on the screen need an order. */
    void sortBlocks() {
        List<Block> rest = new ArrayList<>(blocks);
        blocks.clear();
        while (!rest.isEmpty()) {
            int pick = 0;
            search:
            for (int i = 0; i < rest.size(); i++) {
                Block a = rest.get(i);
                for (Block b : rest) {
                    boolean touch = a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h;
                    if (a != b && touch && behind(b, a.x0, a.y0, a.x1, a.y1)) {
                        continue search;
                    }
                }
                pick = i;
                break;
            }
            blocks.add(rest.remove(pick));
        }
    }

    // ---- frame ----

    @Override
    public void resize(int width, int height) {
        Vector3 at = cam.position.cpy();
        cam.setToOrtho(true, width, height);
        cam.position.set(at);
        map.resize();
        hud.setToOrtho(false, width, height);
        for (FrameBuffer f : new FrameBuffer[] { shadow, shadow2, ground, scene, bloom[0], bloom[1], bloom[2], bloom[3] }) {
            if (f != null) {
                f.dispose();
            }
        }
        shadow = buffer(2, false);
        shadow2 = buffer(2, false);
        ground = buffer(1, false);
        scene = buffer(1, true);
        for (int i = 0; i < 4; i++) {
            bloom[i] = buffer(i < 2 ? 4 : 16, true);
        }
    }

    /** A picture to draw into, as big as the window divided by part; bright = colours may go over white. */
    static FrameBuffer buffer(int part, boolean bright) {
        int w = Math.max(1, Gdx.graphics.getBackBufferWidth() / part);
        int h = Math.max(1, Gdx.graphics.getBackBufferHeight() / part);
        GLFrameBuffer.FrameBufferBuilder b = new GLFrameBuffer.FrameBufferBuilder(w, h);
        b.addColorTextureAttachment(bright ? GL30.GL_RGBA16F : GL20.GL_RGBA, GL20.GL_RGBA, bright ? GL20.GL_FLOAT : GL20.GL_UNSIGNED_BYTE);
        return b.build();
    }

    @Override
    public void render() {
        if (loading > 0 && --loading == 0) {
            if (arrival != null) {
                openVisited(arrival);
            } else {
                openPlanet(next);
            }
            arrival = null;
        }
        float dt = Math.min(.1f, Gdx.graphics.getDeltaTime());
        if (timeRuns) {
            pass(dt / DAY * panels.speed);
        }
        if (map.on) {
            if (tour != null) {
                mapTour();
            }
            noise.bind(3);
            Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
            seconds += dt;
            map.draw(dt);
            map.text();
            return;
        }
        colony.update(dt);
        battle.update(dt);
        if (colony.look() != look) {
            scene();
        }
        noise.bind(3);
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        seconds += dt;
        rain += MathUtils.clamp(rainTarget - rain, -dt / 3, dt / 3);
        for (Car c : cars) {
            c.update(dt);
        }
        effects.update(dt);
        float halfW = Math.min(cam.viewportWidth * cam.zoom, east - left) / 2;
        float halfH = Math.min(cam.viewportHeight * cam.zoom, bottom - top) / 2;
        cam.position.x = MathUtils.clamp(cam.position.x, left + halfW, east - halfW);
        cam.position.y = MathUtils.clamp(cam.position.y, top + halfH, bottom - halfH);
        cam.zoom += (zoomTarget - cam.zoom) * Math.min(1, dt * 10);
        if ("map".equals(tour)) {
            mapTour();
        } else if (tour != null) {
            tour();
        } else if (shots != null) {
            script();
        }
        draw();
    }

    /** Lets a part of a day pass, for the light, for the old rules and for the whole galaxy, but not for the galaxy during a battle. */
    void pass(float days) {
        time = (time + days) % 1;
        if (map.on || visited != null && !colony.war.fighting()) {
            map.pass(days);
        }
        if (visited != null && visited.owner != host) { // shortcut: the old rules fight for it, let the player do that when fleets fight here
            Planet p = visited;
            visited = null;
            map.realm.player.money(colony.ground.player.money());
            toMap(map.file);
            note = p.name() + (p.owner == null ? " is deserted." : " belongs to " + p.owner.name + " now.");
        }
        if (!map.on) {
            colony.pass(days);
        }
    }

    /** 0 at night, 1 by day. */
    float sun() {
        return MathUtils.clamp(MathUtils.sin((time - .25f) * MathUtils.PI2) * 2.2f + .25f, 0, 1);
    }

    /** Where the shadow of one unit of height falls; never straight from above. */
    float sunX, sunY;

    void draw() {
        cam.update();
        float s = sun();
        float low = 4 * s * (1 - s);
        float night = 1 - s;
        float a = (time - .25f) * MathUtils.PI2;
        float up = Math.max(.35f, MathUtils.sin(a));
        sunX = -MathUtils.cos(a) * .9f / up - .3f;
        sunY = .42f / up;
        // mornings are golden and blue, evenings red and violet
        float evening = time > .5f ? low : 0;
        float morning = low - evening;
        sky[0] = MathUtils.lerp(.21f, .42f, s) + .12f * evening + .04f * morning;
        sky[1] = MathUtils.lerp(.26f, .46f, s) + .03f * evening + .10f * morning;
        sky[2] = MathUtils.lerp(.44f, .54f, s) + .10f * evening + .12f * morning;
        float flash = shots == null && rain > .5f ? lightning() : 0;

        drawShadows();
        ground.begin();
        clear();
        batch.setProjectionMatrix(cam.combined);
        batch.setShader(null);
        batch.begin();
        for (Cell c : cells) {
            if (!c.road && visible(c.x, c.y, c.w, c.h)) {
                batch.draw(c.image, c.x, c.y, c.w, c.h);
            }
        }
        batch.end();
        ground.end();

        scene.begin();
        clear();
        batch.setShader(lit);
        batch.begin();
        lamps(night);
        lists.bind(4); // first: writing the lists needs the texture in the active unit
        lists(s * (1 - rain * .5f) > .02f);
        shadow.getColorBufferTexture().bind(1);
        atlasTexture.bind(2);
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        lit.setUniformi("u_shadow", 1);
        lit.setUniformi("u_atlas", 2);
        lit.setUniformi("u_noise", 3);
        lit.setUniformi("u_lists", 4);
        lit.setUniformf("u_screen", scene.getWidth(), scene.getHeight());
        lit.setUniformf("u_view", cam.viewportWidth * cam.zoom, cam.viewportHeight * cam.zoom);
        lit.setUniformf("u_texel", 1f / atlasTexture.getWidth(), 1f / atlasTexture.getHeight());
        lit.setUniformf("u_sun", sunX, sunY);
        lit.setUniformf("u_time", seconds);
        lit.setUniformf("u_fx", fx);
        lit.setUniformf("u_night", night);
        lit.setUniformf("u_rain", rain);
        lit.setUniformf("u_flash", flash);
        float dawn = (time - .27f) / .04f;
        lit.setUniformf("u_mist", Math.min(1, .85f * (float) Math.exp(-dawn * dawn) + .3f * rain + .12f * night));
        lit.setUniformf("u_day", MathUtils.lerp(.20f, 1.03f, s) + .10f * low, MathUtils.lerp(.25f, 1, s) - .04f * low,
            MathUtils.lerp(.42f, .96f, s) - .10f * low);
        lit.setUniformf("u_sunColor", MathUtils.lerp(.08f, .92f, s) + .50f * evening + .42f * morning,
            MathUtils.lerp(.11f, .84f, s) + .13f * evening + .28f * morning, MathUtils.lerp(.20f, .68f, s) - .13f * evening);
        lit.setUniformf("u_shadows", s * (1 - rain * .5f) > .02f ? 1 : 0);
        lit.setUniformf("u_skyColor", sky[0], sky[1], sky[2]);
        lit.setUniformf("u_mistColor", sky[0] * 1.3f + .16f * low, sky[1] * 1.3f + .08f * low, sky[2] * 1.25f);
        lit.setUniform4fv("u_rect", rect, 0, rect.length);
        lit.setUniform4fv("u_uv", uv, 0, uv.length);
        lit.setUniform4fv("u_uvLight", uvLight, 0, uvLight.length);
        lit.setUniform4fv("u_base", base, 0, base.length);
        lit.setUniform2fv("u_right", right, 0, right.length);
        lit.setUniform1fv("u_hurt", effects.hurt, 0, HOUSES);
        lit.setUniform4fv("u_lamp", lamp, 0, lamps * 4);
        lit.setUniform3fv("u_lampColor", color, 0, lamps * 3);

        kind(0, 255);
        float w = cam.viewportWidth * cam.zoom;
        float h = cam.viewportHeight * cam.zoom;
        batch.draw(ground.getColorBufferTexture(), cam.position.x - w / 2, cam.position.y - h / 2, w, h);
        kind(1, 255);
        for (Cell c : cells) {
            if (c.road && visible(c.x, c.y, c.w, c.h)) {
                batch.draw(c.image, c.x, c.y, c.w, c.h);
            }
        }
        effects.burnt();
        battle.ground();
        if (night > .05f) {
            glow(1 + .2f * fx, 0);
            batch.setColor(night * night, night * night, night * night, night * night);
            for (Cell c : cells) {
                if (c.light != null && visible(c.x, c.y, c.w, c.h)) {
                    batch.draw(c.light, c.x, c.y, c.w, c.h);
                }
            }
        }
        objects(night);
        battle.flying();
        smoke();
        ships(night);
        batch.end();
        scene.end();
        finish(night, flash);
        text();
    }

    static void clear() {
        Gdx.gl.glClearColor(0, 0, 0, 0);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
    }

    /** One soft flash every 11 seconds; never flicker, that can harm people. */
    float lightning() {
        float t = seconds % 11;
        return t < .6f ? .7f * (1 - t / .6f) * (1 - t / .6f) : 0;
    }

    boolean visible(float x, float y, float w, float h) {
        return cam.frustum.boundsInFrustum(x + w / 2, y + h / 2, 0, w / 2, h / 2, 0);
    }

    /** The next pictures are 0 ground, 1 road, 2 building number i, 3 landscape or 4 vehicle, for lit.frag. */
    void kind(int kind, int i) {
        batch.setShader(lit);
        batch.setColor(i / 255f, kind / 4f, 1, 1);
    }

    /** The next pictures are lamps. */
    void glow(float power, float twinkle) {
        batch.setShader(glow);
        batch.flush();
        glow.setUniformi("u_noise", 3);
        glow.setUniformf("u_time", seconds);
        glow.setUniformf("u_power", power);
        glow.setUniformf("u_twinkle", twinkle * fx);
        batch.setColor(Color.WHITE);
    }

    /** A round spot of light; color alpha 0 adds light and hides nothing. */
    void spot(float x, float y, float size, float r, float g, float b) {
        batch.setColor(r, g, b, 0);
        batch.draw(puff, x - size / 2, y - size / 2, size, size);
    }

    /** Buildings, landscape, vehicles and cars from back to front. */
    void objects(float night) {
        List<hu.openig.model.GroundwarUnit> units = colony.war.units().stream().filter(u -> !u.isDestroyed()).toList();
        List<Battle.Wreck> wrecks = battle.wrecks;
        int w = units.size();
        int n = w + wrecks.size();
        effects.sort();
        int[] slot = new int[n + cars.size() + posts.size()];
        for (int i = 0; i < slot.length; i++) {
            slot[i] = i < w ? slot(colony.war.x(units.get(i)), colony.war.y(units.get(i))) : i < n ? slot(wrecks.get(i - w).x, wrecks.get(i - w).y) : i < n + posts.size() ? posts.get(i - n).slot
                : slot(cars.get(i - n - posts.size()).x, cars.get(i - n - posts.size()).y);
        }
        for (int i = 0; i <= blocks.size(); i++) {
            for (int k = 0; k < slot.length; k++) {
                if (slot[k] == i) {
                    if (k < w) {
                        battle.vehicle(units.get(k), night);
                    } else if (k < n) {
                        battle.wreck(wrecks.get(k - w));
                    } else if (fx > 0 && k < n + posts.size()) {
                        post(posts.get(k - n), night);
                    } else if (fx > 0) {
                        car(cars.get(k - n - posts.size()), night);
                    }
                }
            }
            effects.draw(i, night);
            if (i == blocks.size()) {
                break;
            }
            Block b = blocks.get(i);
            if (!visible(b.x, b.y, b.w, b.h)) {
                continue;
            }
            kind(b.building ? 2 : 3, b.building ? b.number : 254);
            if (b.water) {
                batch.setColor(b.number / 255f, .5f, 0, 1);
            }
            // trees lean a little in the wind
            float sway = b.building || b.height < 8 ? 0 : fx * (1 + 2 * rain) * .8f * MathUtils.sin(seconds * 1.7f + b.x * .05f);
            draw(b.image, b.x, b.y, b.w, b.h, sway);
            float whole = b.building ? Math.max(0, 1 - 1.5f * Math.abs(effects.hurt[b.number])) : 1; // the light goes out bit by bit
            if (b.light != null && night * whole > .05f) {
                glow(1 + 1.1f * fx, 1);
                float k = night * night * whole;
                batch.setColor(k, k, k, k);
                batch.draw(b.light, b.x, b.y, b.w, b.h);
            }
            if (b.building) {
                battle.guns(colony.houses.get(b.number));
                effects.burning(b.number);
            }
            if (b.building && b.height > 60 && fx > 0 && whole > .5f) {
                float blink = Math.max(0, MathUtils.sin(seconds * 2.4f + b.number));
                glow((.6f + 2 * night) * blink * blink, 0);
                spot(b.x + b.topX, b.y + 2, 14, 1, .12f, .08f);
                spot(b.x + b.topX, b.y + 2, 5, 1, .6f, .5f);
            }
        }
    }

    final float[] quad = new float[20];

    /** A picture whose upper edge is moved to the side. */
    void draw(TextureRegion r, float x, float y, float w, float h, float sway) {
        float c = batch.getPackedColor();
        float[] q = { x + sway, y, c, r.getU(), r.getV2(), x, y + h, c, r.getU(), r.getV(),
            x + w, y + h, c, r.getU2(), r.getV(), x + w + sway, y, c, r.getU2(), r.getV2() };
        System.arraycopy(q, 0, quad, 0, 20);
        batch.draw(r.getTexture(), quad, 0, 20);
    }

    void post(Post p, float night) {
        float x = gx(p.x, p.y);
        float y = gy(p.x, p.y, 0);
        kind(4, 255);
        batch.draw(post, x - 10, y - 33, 20, 36);
        if (night > .05f) {
            glow(1.5f * night, 0);
            float[] c = p.color;
            for (int side = -5; side <= 5; side += 10) {
                spot(x + side, y - 28.2f, 7, c[0], c[1], c[2]);
                spot(x + side, y - 28.2f, 3, 1, 1, 1);
                spot(x + side, y - 26, 30, c[0] * .16f, c[1] * .16f, c[2] * .16f);
            }
        }
    }

    void car(Car c, float night) {
        float x = c.screenX();
        float y = c.screenY();
        if (night > .05f) { // the light on the road in front
            float fx = gx(c.groundX(.62f), c.groundY(.62f));
            float fy = gy(c.groundX(.62f), c.groundY(.62f), 0);
            glow(.6f * night, 0);
            batch.setColor(1, .92f, .75f, 0);
            batch.draw(puff, fx - 15, fy - 6, 15, 6, 30, 12, 1, 1, MathUtils.atan2(fy - y, fx - x) * MathUtils.radiansToDegrees);
        }
        kind(4, 255);
        int k = Math.floorMod(Math.round(c.angle / 360 * 32), 32);
        batch.draw(carImages[c.color][k], x - 12, y - 14.4f, 24, 24);
        glow(.35f + 1.5f * night, 0);
        for (float side = -.06f; side < .07f; side += .12f) {
            float sx = MathUtils.sinDeg(c.angle) * side;
            float sy = -MathUtils.cosDeg(c.angle) * side;
            spot(gx(c.groundX(.21f) + sx, c.groundY(.21f) + sy), gy(c.groundX(.21f) + sx, c.groundY(.21f) + sy, .075f), 2.2f + night, 1, .95f, .8f);
            spot(gx(c.groundX(-.2f) + sx, c.groundY(-.2f) + sy), gy(c.groundX(-.2f) + sx, c.groundY(-.2f) + sy, .085f), 1.8f + night, 1, .08f, .04f);
        }
    }

    /** Steam over the power plants. */
    void smoke() {
        if (fx == 0) {
            return;
        }
        batch.setShader(null);
        for (Block b : blocks) {
            if (b.building && Math.abs(effects.hurt[b.number]) > .25f) {
                continue;
            }
            for (float[] p : b.steam) {
                for (int k = 0; k < 26; k++) {
                    float age = (seconds * .085f + k / 26f) % 1;
                    float wobble = MathUtils.sin(k * 2.4f + seconds * .3f) * 9 * age;
                    float size = p[2] * (1.1f + 4.2f * age);
                    float alpha = .42f * (1 - age) * (1 - age) * Math.min(1, age * 8);
                    float light = 1.5f * alpha;
                    batch.setColor(sky[0] * light + sun() * .5f * alpha, sky[1] * light + sun() * .45f * alpha, sky[2] * light + sun() * .4f * alpha, alpha);
                    batch.draw(smoke[k % 3], b.x + b.w * p[0] + wobble + age * age * 55 - size / 2, b.y + b.h * p[1] - age * 105 - size / 2,
                        size / 2, size / 2, size, size, 1, 1, k * 77 + age * 50);
                }
            }
        }
        batch.setColor(Color.WHITE);
    }

    void ships(float night) {
        if (fx == 0) {
            return;
        }
        for (Ship s : ships) {
            float x = s.x(seconds);
            float y = s.y(seconds) - s.height;
            float dx = MathUtils.cosDeg(s.angle);
            float dy = MathUtils.sinDeg(s.angle);
            kind(4, 255);
            batch.draw(s.image, x - s.size / 2, y - s.size / 2, s.size, s.size);
            glow(1.6f, 0);
            for (int k = 0; k < 7; k++) {
                float back = s.size * (.36f + k * .07f);
                spot(x - dx * back, y - dy * back, s.size * (.26f - k * .025f), .35f - k * .04f, .6f - k * .06f, 1 - k * .1f);
            }
            if (seconds * 1.5f % 1 < .2f) {
                spot(x + dy * s.size * .2f, y - dx * s.size * .2f, 9, 1, .2f, .1f);
                spot(x - dy * s.size * .2f, y + dx * s.size * .2f, 9, .2f, 1, .3f);
            }
        }
    }

    /** Street lamps at the front walls of the buildings, and the headlights of vehicles. */
    void lamps(float night) {
        int n = 0;
        n = battle.lamps(n, MOVING, night);
        n = effects.lamps(n, MOVING, night);
        while (n < MOVING) {
            n = lamp(n, 0, 0, 1, 0, LAMP_COLORS[0]);
        }
        for (Post p : posts) {
            n = lamp(n, gx(p.x, p.y), gy(p.x, p.y, 0), p.radius, 1.3f * night, p.color);
        }
    }

    /** Writes down for each patch of the screen which buildings and lamps can reach it. */
    void lists(boolean shadows) {
        java.nio.ByteBuffer to = near.getPixels();
        for (int i = 0; i < to.capacity(); i++) {
            to.put(i, (byte) 255);
        }
        int[] houseCount = new int[PATCHES_X * PATCHES_Y];
        int[] lampCount = new int[PATCHES_X * PATCHES_Y];
        for (Block b : blocks) {
            if (b.building) {
                // mirrored below itself; the shadow is the picture pushed along (sunX, sunY + 1) by up to its height
                float reach = shadows ? 14 : 4;
                float x = b.x + (shadows ? Math.min(0, sunX * b.h) : 0) - reach;
                float x1 = b.x + b.w + (shadows ? Math.max(0, sunX * b.h) : 0) + reach;
                float y1 = b.y + b.h * (shadows ? Math.max(2, 1 + sunY) : 2) + reach;
                enter(b.number, x, b.y - reach, x1, y1, b, houseCount, 0, NEAR_HOUSES);
            }
        }
        for (int i = 0; i < lamps; i++) {
            float r = lamp[i * 4 + 2];
            if (lamp[i * 4 + 3] > 0) {
                enter(i, lamp[i * 4] - r, lamp[i * 4 + 1] - 1.9f * r, lamp[i * 4] + r, lamp[i * 4 + 1] + .75f * r, null, lampCount, NEAR_HOUSES, NEAR_LAMPS);
            }
        }
        Gdx.gl.glPixelStorei(GL20.GL_UNPACK_ALIGNMENT, 1);
        Gdx.gl.glTexSubImage2D(GL20.GL_TEXTURE_2D, 0, 0, 0, near.getWidth(), near.getHeight(), near.getGLFormat(), near.getGLType(), to);
        mostHouses = Math.max(mostHouses, Arrays.stream(houseCount).max().getAsInt());
        mostLamps = Math.max(mostLamps, Arrays.stream(lampCount).max().getAsInt());
        if (shots != null && (mostHouses > NEAR_HOUSES || mostLamps > NEAR_LAMPS)) {
            throw new IllegalStateException("too many near one spot: " + mostHouses + " buildings, " + mostLamps + " lamps");
        }
    }

    /** Puts a number into the lists of all patches that this box touches; for a building only between the two edges of its shadow. */
    void enter(int number, float x0, float y0, float x1, float y1, Block b, int[] count, int first, int room) {
        float w = cam.viewportWidth * cam.zoom / PATCHES_X;
        float h = cam.viewportHeight * cam.zoom / PATCHES_Y;
        float west = cam.position.x - w * PATCHES_X / 2;
        float south = cam.position.y + h * PATCHES_Y / 2; // patches count from below, like gl_FragCoord
        for (int i = Math.max(0, (int) ((x0 - west) / w)); i < PATCHES_X && west + i * w < x1; i++) {
            for (int j = Math.max(0, (int) ((south - y1) / h)); j < PATCHES_Y && south - j * h > y0; j++) {
                float px = west + i * w;
                float py = south - (j + 1) * h;
                boolean below = b != null && px < b.x + b.w && px + w > b.x; // here it can be mirrored
                if (b != null && !below) {
                    // across the direction of the shadow
                    float nx = -(sunY + 1);
                    float ny = sunX;
                    float middle = nx * (px + w / 2 - b.x - b.w / 2) + ny * (py + h / 2 - b.y - b.h / 2);
                    if (Math.abs(middle) > (Math.abs(nx) * (w + b.w) + Math.abs(ny) * (h + b.h)) / 2 + 14 * (Math.abs(nx) + Math.abs(ny))) {
                        continue;
                    }
                }
                int patch = j * PATCHES_X + i;
                if (count[patch] < room) {
                    near.getPixels().put(patch * NEAR + first + count[patch], (byte) number);
                }
                count[patch]++;
            }
        }
    }

    int lamp(int n, float x, float y, float radius, float power, float[] rgb) {
        System.arraycopy(new float[] { x, y, radius, power }, 0, lamp, n * 4, 4);
        System.arraycopy(rgb, 0, color, n * 3, 3);
        return n + 1;
    }

    /** The position in the drawing order: before the first block that stands in front of this vehicle. */
    int slot(double x, double y) {
        for (int i = 0; i < blocks.size(); i++) {
            Block b = blocks.get(i);
            boolean front = b.x1 < x - .3 || b.y1 < y - .3;
            if (front && b.x < px(x, y) + 56 && b.x + b.w > px(x, y) && b.y < py(x, y) + 27 && b.y + b.h > py(x, y) - 10
                    && !(b.x0 > x + .3 || b.y0 > y + .3)) {
                return i;
            }
        }
        return blocks.size();
    }

    /** The place in the drawing order for the smoke of a building: after it, but before whatever hides it. */
    int after(int house) {
        Block b = houses[house];
        int i = blocks.indexOf(b) + 1;
        while (i < blocks.size()) {
            Block f = blocks.get(i);
            if ((f.x1 < b.x0 || f.y1 < b.y0) && f.height > 8 && f.x < b.x + b.w && f.x + f.w > b.x && f.y < b.y + b.h) {
                break;
            }
            i++;
        }
        return i;
    }

    /** Soft shadows that lit.frag does not work out itself: red landscape and vehicles, green ships, blue the foot of walls. */
    void drawShadows() {
        shadow.begin();
        clear();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE);
        shapes.setProjectionMatrix(cam.combined);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        for (Block b : blocks) {
            if (b.building) {
                shapes.setColor(0, 0, .8f, 1);
                hull(b, 1.03f, 1.03f, 0, 3);
            } else if (b.height > 5) {
                shapes.setColor(Color.RED);
                hull(b, .5f, .3f, sunX * b.height * .7f, sunY * b.height * .7f);
            }
        }
        shapes.setColor(Color.RED);
        for (hu.openig.model.GroundwarUnit u : colony.war.units()) {
            shapes.ellipse(battle.x(u) - 17 + sunX * 3, battle.y(u) - 8 + sunY * 3, 34, 18);
        }
        for (Battle.Wreck w : battle.wrecks) {
            if (w.age < Battle.GONE - 1) {
                shapes.ellipse(gx(w.x, w.y) - 16 + sunX * 6, gy(w.x, w.y, 0) - 7 + sunY * 6, 30, 16);
            }
        }
        for (hu.openig.model.GroundwarRocket k : colony.war.rockets()) {
            float[] at = battle.place(k);
            shapes.ellipse(at[0] - 6 + sunX * 14, at[1] - 3 + sunY * 14, 12, 6);
        }
        for (Post p : posts) {
            float x = gx(p.x, p.y);
            float y = gy(p.x, p.y, 0);
            shapes.rectLine(x, y, x + sunX * 27, y + sunY * 27, 1.3f);
        }
        for (Car c : cars) {
            shapes.ellipse(c.screenX() - 6 + sunX * 2, c.screenY() - 2 + sunY * 2, 12, 6);
        }
        shapes.end();
        batch.setProjectionMatrix(cam.combined);
        batch.setShader(null);
        batch.begin();
        batch.setColor(0, 0, 0, 1);
        for (Ship s : ships) {
            // the picture itself in green: tint cannot make it bright, so draw it a few times
            batch.setColor(0, 1, 0, 0);
            for (int k = 0; k < 4; k++) {
                batch.draw(s.image, s.x(seconds) + sunX * s.height - s.size / 2, s.y(seconds) + sunY * s.height - s.size / 2, s.size, s.size);
            }
        }
        batch.end();
        shadow.end();
        blur(shadow, shadow2, 1, 0);
        blur(shadow2, shadow, 0, 1);
    }

    /** The floor of a block, together with the same floor moved by dx, dy. */
    void hull(Block b, float size, float size2, float dx, float dy) {
        float mx = (b.corners[0] + b.corners[4]) / 2;
        float my = (b.corners[3] + b.corners[7]) / 2;
        float[] pts = new float[16];
        for (int i = 0; i < 8; i += 2) {
            pts[i] = mx + (b.corners[i] - mx) * size;
            pts[i + 1] = my + (b.corners[i + 1] - my) * size;
            pts[i + 8] = mx + (b.corners[i] - mx) * size2 + dx;
            pts[i + 9] = my + (b.corners[i + 1] - my) * size2 + dy;
        }
        FloatArray h = hull.computePolygon(pts, false);
        for (int i = 2; i + 3 < h.size; i += 2) {
            shapes.triangle(h.get(0), h.get(1), h.get(i), h.get(i + 1), h.get(i + 2), h.get(i + 3));
        }
    }

    /** Copy a whole buffer through a shader; to == null is the window. */
    void copy(FrameBuffer from, FrameBuffer to, ShaderProgram with, Runnable uniforms) {
        if (to != null) {
            to.begin();
        }
        batch.setProjectionMatrix(batch.getProjectionMatrix().idt());
        batch.setShader(with);
        batch.setColor(Color.WHITE);
        batch.disableBlending();
        batch.begin();
        uniforms.run();
        batch.draw(from.getColorBufferTexture(), -1, -1, 2, 2, 0, 0, 1, 1);
        batch.end();
        batch.enableBlending();
        if (to != null) {
            to.end();
        }
    }

    void blur(FrameBuffer from, FrameBuffer to, float x, float y) {
        copy(from, to, blur, () -> blur.setUniformf("u_step", x / from.getWidth(), y / from.getHeight()));
    }

    /** Glow around bright spots, rain and film colours, then to the window. */
    void finish(float night, float flash) {
        copy(scene, bloom[0], bright, () -> bright.setUniformf("u_limit", MathUtils.lerp(1.0f, .62f, night)));
        blur(bloom[0], bloom[1], 1, 0);
        blur(bloom[1], bloom[0], 0, 1);
        blur(bloom[0], bloom[2], 1, 0);
        blur(bloom[2], bloom[3], 0, 1.4f);
        blur(bloom[3], bloom[2], 1.4f, 0);
        copy(scene, null, film, () -> {
            bloom[0].getColorBufferTexture().bind(1);
            bloom[2].getColorBufferTexture().bind(2);
            Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
            film.setUniformi("u_bloom", 1);
            film.setUniformi("u_bloomWide", 2);
            film.setUniformf("u_screen", scene.getWidth(), scene.getHeight());
            film.setUniformf("u_time", seconds);
            film.setUniformf("u_fx", fx);
            film.setUniformf("u_night", night);
            film.setUniformf("u_rain", rain);
            film.setUniformf("u_flash", flash);
            film.setUniformf("u_skyColor", sky[0], sky[1], sky[2]);
        });
    }

    void text() {
        batch.setShader(null);
        if (!choosing) {
            panels.world();
        }
        batch.setProjectionMatrix(hud.combined);
        batch.begin();
        battle.bars();
        batch.setColor(Color.WHITE);
        if (shots == null || choosing || panels.show) {
            Runtime rt = Runtime.getRuntime();
            font.draw(batch, String.format("%d frames/s   Java memory %d MB   %02d:%02d", Gdx.graphics.getFramesPerSecond(),
                (rt.totalMemory() - rt.freeMemory()) >> 20, (int) (time * 24), (int) (time * 1440) % 60), 12, hud.viewportHeight - 12);
            font.draw(batch, colony.name, 12, hud.viewportHeight - 32);
            font.draw(batch, note, 12, hud.viewportHeight - 52);
            font.draw(batch, "M: star map    P: choose a planet    Drag: move    Wheel: zoom    T: stop/start time    N: +2 hours    F: fast    R: rain    E: effects on/off", 12, 44);
            font.draw(batch, battle.help() + (colony.war.fighting() ? "" : panels.help()), 12, 24);
            if (choosing) {
                list();
            } else {
                panels.draw();
            }
            if (loading > 0) {
                font.draw(batch, "Loading...", hud.viewportWidth / 2 - 30, hud.viewportHeight / 2);
            }
        }
        batch.end();
    }

    // shortcut: lines that don't fit into a small window are cut off, scroll when that annoys
    static final int ROW = 18, COLUMN = 335, LIST_TOP = 110;

    int rows() {
        return Math.max(1, (int) (hud.viewportHeight - LIST_TOP - 60) / ROW);
    }

    /** The planets of the saved game, in columns. The first one is the showcase city. */
    void list() {
        batch.setColor(0, 0, 0, .82f);
        batch.draw(white, 0, 60, hud.viewportWidth, hud.viewportHeight - 60);
        batch.setColor(Color.WHITE);
        String when = saves.isEmpty() ? "" : String.format("Saved game %d of %d, %tF %<tR    Left/Right: older/newer    ", save + 1, saves.size(), saves.get(save).lastModified());
        font.draw(batch, when + "Click: open    M: star map of this game    P or Esc: close    " + note, 12, hud.viewportHeight - 72);
        for (int i = 0; i <= planets.size(); i++) {
            String line = "Showcase city";
            if (i > 0) {
                XElement p = planets.get(i - 1);
                int n = 0;
                for (XElement b : p.childrenWithName("building")) {
                    n++;
                }
                line = p.get("id") + "   " + p.get("owner") + ", " + p.get("surface-type") + ", " + n + (n == 1 ? " building" : " buildings");
            }
            boolean mine = i > 0 && planets.get(i - 1).get("owner").equals(planets.get(0).get("owner"));
            font.setColor(i == 0 || mine ? Color.WHITE : Color.LIGHT_GRAY);
            font.draw(batch, line, 12 + i / rows() * COLUMN, hud.viewportHeight - LIST_TOP - i % rows() * ROW);
        }
        font.setColor(Color.WHITE);
    }

    /** Opens the line of the list under the mouse. */
    void choose(int x, int y) {
        int row = (y - LIST_TOP) / ROW;
        int i = x / COLUMN * rows() + row;
        if (y >= LIST_TOP && row < rows() && i <= planets.size()) {
            next = i == 0 ? null : planets.get(i - 1);
            loading = 2;
            choosing = false;
            if (i > 0 && living()) { // the other picture runs open planets without the galaxy around them
                leave();
                try {
                    map.load(saves.get(save));
                    arrival = map.realm.world.planets.get(next.get("id"));
                    next = null;
                    planets = List.of();
                } catch (Exception ex) {
                    loading = 0;
                    note = "This saved game can't be read: " + ex.getMessage();
                }
            }
        }
    }

    // ---- mouse and keys ----

    static boolean shift() {
        return Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
    }

    class Controls extends InputAdapter {
        int lastX, lastY;
        /** The mouse went down on the map; it counts as a click when it goes up before it has moved far. */
        boolean press;
        int moved;

        @Override
        public boolean touchUp(int x, int y, int pointer, int button) {
            if (map.on) {
                if (press && moved < 6) {
                    map.click(map.cam.unproject(new Vector3(x, y, 0)), button, shift());
                }
                press = false;
                return true;
            }
            if (press && moved < 6) {
                Vector3 w = cam.unproject(new Vector3(x, y, 0));
                if (button == Input.Buttons.RIGHT && panels.hand == null && !battle.picked().isEmpty()) {
                    battle.order(w);
                } else if (button == Input.Buttons.RIGHT || panels.hand == null && battle.select(w)) {
                    panels.reset();
                } else if (colony.rules != null) {
                    panels.map(w);
                }
            }
            press = false;
            return true;
        }

        @Override
        public boolean touchDown(int x, int y, int pointer, int button) {
            lastX = x;
            lastY = y;
            moved = 0;
            if (choosing) {
                choose(x, y);
                return true;
            }
            press = !panels.click(x, y);
            if (press && !map.on) {
                battle.choice = null;
            }
            return true;
        }

        @Override
        public boolean touchDragged(int x, int y, int pointer) {
            moved += Math.abs(lastX - x) + Math.abs(lastY - y);
            OrthographicCamera c = map.on ? map.cam : cam;
            c.position.add((lastX - x) * c.zoom, (lastY - y) * c.zoom, 0);
            lastX = x;
            lastY = y;
            return true;
        }

        @Override
        public boolean scrolled(float dx, float dy) {
            if (map.on) {
                map.zoom(dy, Gdx.input.getX(), Gdx.input.getY());
                return true;
            }
            zoomTarget = MathUtils.clamp(zoomTarget * (1 + dy * .1f), .2f, 2);
            return true;
        }

        @Override
        public boolean keyDown(int key) {
            if (key == Input.Keys.P || key == Input.Keys.ESCAPE && choosing) {
                choosing = !choosing;
                if (choosing) {
                    readSave(save); // the planets as they are now
                } else if (living()) {
                    planets = List.of();
                }
            } else if (key == Input.Keys.M && !saves.isEmpty() && (choosing || !map.on)) {
                toMap(choosing || map.file == null ? saves.get(save) : map.file);
            } else if (choosing && (key == Input.Keys.LEFT || key == Input.Keys.RIGHT)) {
                readSave(save + (key == Input.Keys.LEFT ? 1 : -1));
            } else if (key == Input.Keys.T) {
                timeRuns = !timeRuns;
            } else if (key == Input.Keys.N) {
                pass(2 / 24f);
            } else if (key == Input.Keys.F) {
                panels.speed = panels.speed == 1 ? 6 : 1;
            } else if (map.on) {
                return choosing || map.key(key);
            } else if (!choosing && (battle.key(key) || colony.rules != null && !colony.war.fighting() && panels.key(key))) {
                return true;
            } else if (key == Input.Keys.R) {
                rainTarget = 1 - rainTarget;
            } else if (key == Input.Keys.E) {
                fx = 1 - fx;
            }
            return true;
        }
    }

    // ---- pictures and numbers without a player: run --args="shots" ----

    int frame, shot;
    final FloatArray frameMs = new FloatArray();
    long last;

    /** Time, zoom, rain and effects of the battle pictures. */
    static final float[][] BATTLE = { { .42f, .3f, 0, 1 }, { .735f, .5f, 0, 1 }, { .735f, .42f, 0, 1 }, { .45f, .42f, 0, 1 }, { 0, .42f, 0, 1 }, { .92f, .5f, 1, 1 } };
    static final int LAST = 8 + BATTLE.length;

    /** Lets time run without drawing, until something happens or the seconds are over. */
    void forward(double most, java.util.function.BooleanSupplier until) {
        for (double t = 0; t < most && (until == null || !until.getAsBoolean()); t += 1 / 60d) {
            colony.update(1 / 60f);
            battle.update(1 / 60f);
            if (colony.look() != look) {
                scene();
            }
            effects.update(1 / 60f);
            seconds += 1 / 60f;
        }
    }

    /** This people attacks, or this army of the player; the computer leads both sides until the first vehicle is lost. */
    void fight(int army) {
        effects.last = null;
        battle.start(colony.armies().get(army), null);
        colony.war.auto = true;
        forward(600, () -> effects.last != null);
        look(effects.last[0], effects.last[1]);
    }

    void look(double x, double y) {
        cam.position.set(gx(x, y), gy(x, y, 0), 0);
    }

    /** Goes on to the next moment of the battle: the fight, the plant on fire, its fall, the ruin. */
    void battlePictures() {
        int next = shot - 8;
        Building plant = colony.houses.stream().filter(b -> b.type.id.equals("FusionPlant")).findFirst().get();
        int points = colony.war.world().getHitpoints(plant.type, colony.ground.planet.owner, false);
        if (next == 1) {
            checkAttack();
            forward(5, null);
            look(effects.last[0], effects.last[1]);
            return;
        } else if (next == 2) {
            colony.war.damageBuilding(plant, points * .6);
            forward(6, null);
        } else if (next == 3) {
            colony.war.damageBuilding(plant, points);
            forward(1.35, null);
        } else if (next == 4) {
            forward(14, null);
        }
        look(plant.location.x + 1, plant.location.y - 1);
    }

    List<XElement> stops;

    /** Pictures, speed and memory of some planets of the newest saved game: run --args="shots planets". */
    void tour() {
        int each = 420;
        if (stops == null) {
            if (planets.isEmpty()) {
                throw new IllegalStateException(note);
            }
            java.util.function.ToIntFunction<XElement> size = p -> {
                int n = 0;
                for (XElement b : p.childrenWithName("building")) {
                    n++;
                }
                return n;
            };
            java.util.Comparator<XElement> most = java.util.Comparator.comparingInt(size);
            stops = new ArrayList<>();
            stops.add(planets.stream().max(most).get());
            stops.add(planets.stream().filter(p -> p.get("owner").equals(planets.get(0).get("owner"))).max(most).get());
            for (int i = 0; i <= planets.size(); i++) {
                choose(12 + i / rows() * COLUMN + 100, LIST_TOP + i % rows() * ROW + 6);
                if (loading == 0 || next != (i == 0 ? null : planets.get(i - 1))) {
                    throw new IllegalStateException("a click on line " + i + " of the list opens something else");
                }
                loading = 0;
            }
            System.out.printf("clicks OK on %d lines of the list%n", planets.size() + 1);
            choosing = true;
            draw();
            choosing = false;
            picture("planet_list");
            // the biggest one of each kind of ground that is still missing
            for (int i = 0; i < 6; i++) {
                planets.stream().filter(p -> stops.stream().noneMatch(q -> q.get("surface-type").equals(p.get("surface-type"))
                    || !q.get("race").equals("human") && q.get("race").equals(p.get("race")))).max(most).ifPresent(stops::add);
            }
        }
        int stop = frame / each + (tour.equals("battles") ? stops.size() : 0);
        int f = frame++ % each;
        if (tour.equals("battles") && stop < stops.size() + FIGHTS.length) {
            if (stop == stops.size() && f == 0) {
                battle.sounds();
                memory();
            }
            planetBattle(stop - stops.size(), f, f == each - 1);
            return;
        }
        if (stop >= stops.size()) {
            if (tour.equals("planets")) {
                building(stops.get(1));
            }
            System.out.printf("longest lists: %d buildings of %d, %d lamps of %d%n", mostHouses, NEAR_HOUSES, mostLamps, NEAR_LAMPS);
            footprint();
            Gdx.app.exit();
            return;
        }
        if (f == 0) {
            long start = System.nanoTime();
            openPlanet(stops.get(stop));
            Gdx.gl.glFinish();
            System.out.printf("%d %s: %s, %s, %d buildings, %d lamps, %d blocks, atlas %d high, opened in %.1f s%n", stop + 1, colony.name, stops.get(stop).get("race"),
                stops.get(stop).get("surface-type"), colony.houses.size(), posts.size(), blocks.size(), needed, (System.nanoTime() - start) / 1e9);
        }
        boolean night = f >= 30 && f < 60;
        time = f < 30 ? .42f : night ? .93f : .73f;
        rain = rainTarget = 0;
        cam.zoom = zoomTarget = f >= 240 ? 1.6f : .8f;
        cam.position.set(middleX, middleY, 0);
        if (f >= 60 && f < 80) { // the longest lists: far away, sun in 20 places between morning and evening
            cam.zoom = zoomTarget = 2;
            time = .24f + (f - 60) * .026f;
        }
        if (f == 29 || f == 59) {
            draw();
            picture("planet_" + (stop + 1) + (night ? "_night" : "_day"));
        }
        long now = System.nanoTime();
        if (f > 80 && f != 240 && f != 241) {
            frameMs.add((now - last) / 1e6f);
        }
        last = now;
        if (f == 239 || f == each - 1) {
            speed(f == 239 ? "  evening" : "  evening, far away");
        }
    }

    static void check(boolean ok, String what) {
        if (!ok) {
            throw new IllegalStateException(what);
        }
    }

    Vector3 onMap(double x, double y) {
        map.cam.zoom = map.zoomTarget;
        map.cam.update();
        Vector3 p = map.cam.project(new Vector3((float) x, (float) y, 0));
        return new Vector3(p.x, Gdx.graphics.getHeight() - p.y, 0);
    }

    void mapPicture(String name) {
        map.cam.zoom = map.zoomTarget;
        for (int i = 0; i < 2; i++) {
            noise.bind(3);
            Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
            map.draw(0);
            map.text();
        }
        picture("map_" + name);
    }

    int before;

    /** The star map of the newest saved game with clicks, a visit to a planet, pictures, speed and memory: run --args="shots map". */
    void mapTour() {
        int f = frame++;
        Controls mouse = new Controls();
        hu.openig.model.Player me = map.realm.player;
        long now = System.nanoTime();
        if (f > 60 && f < 400 || f > 460 && f < 700 || f > 1040 && f < 1300) {
            frameMs.add((now - last) / 1e6f);
        }
        last = now;
        if (f == 1) {
            timeRuns = false;
            System.out.printf("map: %d planets known, %d fleets seen%n", me.planets.size(), map.realm.world.fleets.values().stream().filter(map::seen).count());
            map.zoomTarget = .85f;
            map.cam.position.set(504, 331, 0);
            mapPicture("all");
            mouse.keyDown(Input.Keys.P);
            check(choosing && !planets.isEmpty(), "no list of planets");
            mapPicture("list");
            mouse.keyDown(Input.Keys.P);
            map.zoomTarget = .22f;
            Planet p = me.ownPlanets().get(0);
            map.cam.position.set(p.x, p.y, 0);
            mapPicture("home");
            click(mouse, onMap(p.x, p.y));
            check(map.planet == p, "a click on " + p.name() + " chooses " + map.planet);
            map.zoomTarget = .045f;
            mapPicture("planet");
            // the farthest own planet, with the first fleet
            check(!me.ownFleets().isEmpty(), "no fleet");
            map.zoomTarget = .16f;
            mouse.keyDown(Input.Keys.ESCAPE);
            mouse.keyDown(Input.Keys.TAB);
            hu.openig.model.Fleet g = map.fleet;
            check(g != null, "Tab chooses no fleet");
            mouse.keyDown(Input.Keys.ESCAPE);
            click(mouse, onMap(g.x, g.y));
            if (map.fleet == null) { // it is over a planet: the second click takes the other one
                click(mouse, onMap(g.x, g.y));
            }
            check(map.fleet == g, "clicks choose no fleet");
            Planet to = me.ownPlanets().stream().max(java.util.Comparator.comparingDouble(q -> Math.hypot(q.x - g.x, q.y - g.y))).get();
            click(mouse, onMap(to.x, to.y), Input.Buttons.RIGHT);
            check(g.targetPlanet() == to, "the fleet is not sent to " + to.name());
            timeRuns = true;
            panels.speed = 6;
            map.zoomTarget = .2f;
            System.out.printf("clicks OK: %s flies from %.0f,%.0f to %s%n", g.name(), g.x, g.y, to.name());
        } else if (f == 59) {
            mapPicture("fleet");
        } else if (f == 400) {
            speed("map, near");
            map.zoomTarget = .8f;
        } else if (f == 700) {
            speed("map, far");
            timeRuns = false;
            hu.openig.model.Fleet g = map.fleet;
            Planet to = g.targetPlanet();
            for (int i = 0; i < 20 * 24 && g.targetPlanet() != null; i++) {
                mouse.keyDown(Input.Keys.N);
            }
            check(to == null || Math.hypot(g.x - to.x, g.y - to.y) < 1, "the fleet does not arrive");
            memory();
            // not allowed: out of the limits, and an attack on an own planet
            Planet p = me.ownPlanets().get(0);
            map.cam.position.set(p.x, p.y, 0);
            map.zoomTarget = .2f;
            mouse.keyDown(Input.Keys.A);
            click(mouse, onMap(p.x, p.y));
            check(note.contains("your own planet") && g.targetPlanet() == null, "a fleet attacks its own planet");
            if (me.explorationOuterLimit != null) {
                map.cam.position.set(me.explorationOuterLimit.x, me.explorationOuterLimit.y, 0);
                click(mouse, onMap(me.explorationOuterLimit.x - 20, me.explorationOuterLimit.y - 20), Input.Buttons.RIGHT);
                check(note.contains("may not leave") && g.waypoints.isEmpty(), "a fleet leaves the marked part");
            }
            mouse.keyDown(Input.Keys.ESCAPE);
            map.cam.position.set(p.x, p.y, 0);
            click(mouse, onMap(p.x, p.y));
            click(mouse, onMap(p.x, p.y));
            check(arrival == p, "a double click does not open " + p.name());
        } else if (f == 720) {
            Planet p = visited;
            check(p != null && !map.on && colony.rules != null, "no planet is open");
            colony.rules.player.money(1000000);
            before = p.surface.buildings.size();
            hu.openig.model.BuildingType t = colony.model.get("Bank");
            t = colony.rules.refusal(t) == null ? t : colony.model.get("NuclearPlant");
            Tile n = t.tileset.get(colony.ground.planet.race).normal;
            java.awt.Point at = colony.surface.placement.findLocation(n.width + 2, n.height + 2);
            check(at != null, "no room on " + p.name());
            String no = colony.build(t, Location.of(at.x + 1, at.y - 1));
            check(no == null, t.id + ": " + no);
            memory();
            long day = map.realm.world.time.getTimeInMillis();
            mouse.keyDown(Input.Keys.N);
            check(map.realm.world.time.getTimeInMillis() - day == 2 * 3600 * 1000, "the galaxy stands still during a visit");
            long money = colony.rules.player.money();
            check(money == 1000000 - t.cost, "wrong price");
            mouse.keyDown(Input.Keys.M);
            check(map.on && visited == null && p.surface.buildings.size() == before + 1 && me.money() == money, "the visit is lost: " + p.surface.buildings.size() + " buildings, " + me.money() + " cr");
            map.planet = p;
            mouse.keyDown(Input.Keys.ENTER);
        } else if (f == 740) {
            check(visited != null && colony.houses.size() == before + 1, "the new building is gone: " + colony.houses.size());
            System.out.printf("visit OK: a new building on %s is still there after a look at the star map%n", colony.name);
            timeRuns = true;
        } else if (f == 850) {
            fight(0);
        } else if (f == 1000) {
            memory();
            Planet p = visited;
            mouse.keyDown(Input.Keys.M);
            check(!map.on && note.contains("battle"), "away from a battle");
            boolean mute = battle.mute;
            mouse.keyDown(Input.Keys.L);
            check(battle.mute != mute, "L does not switch the sound");
            mouse.keyDown(Input.Keys.L);
            forward(1800, () -> !colony.war.fighting());
            check(!colony.war.fighting(), "the battle does not end");
            String winner = colony.ground.planet.owner.id;
            int left = colony.surface.buildings.size();
            boolean lost = !winner.equals(me.id);
            mouse.keyDown(Input.Keys.M);
            check(map.on && p.owner.id.equals(winner) && p.surface.buildings.size() == left && me.ownPlanets().contains(p) != lost, "the battle is not on the map: " + p.owner.id + ", " + winner);
            System.out.printf("battle OK: %s belongs to %s now, on the map too, %d of %d buildings left%n", p.name(), winner, left, before + 1);
        } else if (f == 1300) {
            speed("map, after a visit");
            // a planet falls while it is visited
            Planet p = me.ownPlanets().get(0);
            openVisited(p);
            colony.ground.player.money(777);
            p.takeover(map.realm.world.players.get("Garthog"));
            mouse.keyDown(Input.Keys.N);
            check(map.on && visited == null && me.money() >= 777 && p.owner.id.equals("Garthog") && note.contains("belongs to"), "a lost planet comes back: " + note);
            mapPicture("lost");
            if (saves.size() > 1) {
                mouse.keyDown(Input.Keys.P);
                mouse.keyDown(Input.Keys.LEFT);
                mouse.keyDown(Input.Keys.M);
                check(map.on && map.file.equals(saves.get(1)) && map.realm.player != me, "an older saved game does not open: " + note);
                System.out.println("OK: a planet that falls during a visit is lost, and an older saved game opens");
            }
            footprint();
            Gdx.app.exit();
        }
    }

    /** Owner of the planet, line in the list of armies, time of the day, rain. The biggest planet of that owner is taken. */
    static final Object[][] FIGHTS = { { "Garthog", 2, .42f, 0f }, { "", 2, .73f, 0f }, { "Sullep", 1, .93f, 1f }, { "Dribs", 2, .73f, 0f } };

    /** Battles on real planets: chosen with the mouse, then led by the computer. Two pictures and the speed of each. */
    void planetBattle(int n, int f, boolean end) {
        if (f == 0) {
            String owner = n == 1 ? planets.get(0).get("owner") : (String) FIGHTS[n][0];
            openPlanet(planets.stream().filter(p -> p.get("owner").equals(owner)).max(java.util.Comparator.comparingInt(p -> p.childrenWithName("building").toString().length())).get());
            time = (float) FIGHTS[n][2];
            rain = rainTarget = (float) FIGHTS[n][3];
            Controls mouse = new Controls();
            panels.show = true;
            mouse.keyDown(Input.Keys.G);
            draw();
            if (n < 2) {
                picture("war_list_" + (n + 1));
            }
            Panels.Button line = panels.buttons.get((int) FIGHTS[n][1]);
            effects.last = null;
            click(mouse, new Vector3(line.x + 50, line.y + 5, 0));
            if (!colony.war.fighting() || colony.war.attacking() != (n != 1)) {
                throw new IllegalStateException("no battle on " + colony.name);
            }
            colony.war.auto = false;
            checkOrders(mouse);
            colony.war.auto = true;
            forward(600, () -> effects.last != null);
            forward(.5, null);
            cam.zoom = zoomTarget = .45f;
            look(effects.last[0], effects.last[1]);
            draw();
            picture("war_" + (n + 1) + "_a");
            panels.show = false;
            if (!colony.war.guns().isEmpty()) {
                hu.openig.model.GroundwarGun g = colony.war.guns().get(0);
                forward(5, () -> g.fireAnimPhase == 1 || g.building.hitpoints <= 0 || !colony.war.fighting());
                cam.zoom = zoomTarget = .2f;
                cam.position.set(Battle.x(g), Battle.y(g), 0);
                draw();
                picture("war_" + (n + 1) + "_guns");
                cam.zoom = zoomTarget = .45f;
            }
            forward(8, null);
            look(effects.last[0], effects.last[1]);
        }
        if (f == 40) {
            draw();
            picture("war_" + (n + 1) + "_b");
        }
        long now = System.nanoTime();
        if (f > 60) {
            frameMs.add((now - last) / 1e6f);
        }
        last = now;
        if (end) {
            speed("  battle on " + colony.name + ", " + colony.war.units().size() + " vehicles, " + effects.puffs.size() + " puffs");
            forward(1200, () -> !colony.war.fighting());
            System.out.println("  " + note);
            if (colony.war.fighting()) {
                throw new IllegalStateException("the battle on " + colony.name + " does not end");
            }
            forward(3, null);
            draw();
            picture("war_" + (n + 1) + "_c");
            memory();
        }
    }

    /** All vehicles are sent against each building with guns, then against each enemy, then to a road; then they stop. */
    void checkOrders(Controls mouse) {
        cam.zoom = zoomTarget = .5f;
        if (battle.picked().size() != battle.mine().size()) {
            mouse.keyDown(Input.Keys.A);
        }
        int walls = 0;
        for (Building b : colony.war.attacking() ? List.copyOf(colony.houses) : List.<Building>of()) {
            look(b.location.x, b.location.y);
            Vector3 at = screen(cam.position.x, cam.position.y);
            if (house(cam.unproject(at.cpy())) == b) {
                click(mouse, at, Input.Buttons.RIGHT);
                long sent = battle.mine().stream().filter(u -> u.attackBuilding == b).count();
                if (sent == 0) {
                    throw new IllegalStateException("nobody attacks " + b);
                }
                walls++;
            }
        }
        int enemies = 0;
        for (hu.openig.model.GroundwarUnit e : colony.war.units()) {
            if (e.owner != colony.ground.player) {
                cam.position.set(battle.x(e), battle.y(e), 0);
                Vector3 at = screen(cam.position.x, cam.position.y);
                hu.openig.model.GroundwarUnit there = battle.unit(cam.unproject(at.cpy()), false);
                click(mouse, at, Input.Buttons.RIGHT);
                if (battle.mine().stream().noneMatch(u -> u.attackUnit == there)) {
                    throw new IllegalStateException("nobody attacks " + e.model.id);
                }
                enemies++;
            }
        }
        mouse.keyDown(Input.Keys.S);
        if (battle.mine().stream().anyMatch(u -> u.attackUnit != null || u.attackBuilding != null)) {
            throw new IllegalStateException("S does not stop them");
        }
        System.out.printf("%s: %d vehicles against %d, clicks OK on %d buildings and %d enemies%n", colony.name, battle.mine().size(), enemies, walls, enemies);
    }

    /** Builds on a planet of the player like the mouse would, with pictures. */
    void building(XElement planet) {
        openPlanet(planet);
        Controls mouse = new Controls();
        panels.show = true;
        colony.rules.player.money(400000);
        time = .42f;
        cam.zoom = zoomTarget = .62f;
        cam.position.set(middleX, middleY, 0);
        panels.pointer = new Vector3(60, Panels.TOP + 4 + 8 * Panels.ROW + 5, 0);
        mouse.keyDown(Input.Keys.B);
        draw();
        picture("build_1");
        int lines = panels.buttons.size();
        double slowest = 0;
        for (int i = 0; i < lines; i++) {
            Panels.Button b = panels.buttons.get(i);
            long start = System.nanoTime();
            mouse.touchDown((int) b.x + 50, (int) b.y + 8, 0, Input.Buttons.LEFT);
            Gdx.gl.glFinish();
            slowest = Math.max(slowest, (System.nanoTime() - start) / 1e6);
            if (panels.hand != b.type && (panels.hand != null || colony.rules.refusal(b.type) == null || note.isEmpty())) {
                throw new IllegalStateException("a click on " + b.type.name + " takes " + panels.hand);
            }
            click(mouse, new Vector3(700, 300, 0), Input.Buttons.RIGHT);
            mouse.keyDown(Input.Keys.B);
            draw();
        }
        System.out.printf("clicks OK on %d buildings of the list, slowest %.0f ms%n", lines, slowest);
        mouse.keyDown(Input.Keys.ESCAPE);

        List<Building> made = new ArrayList<>();
        double scene = 0;
        for (String type : new String[] { "Arcology", "FusionPlant", "Stadium", "Hospital", "NuclearPlant", "Church" }) {
            hu.openig.model.BuildingType t = colony.model.get(type);
            if (!colony.choice().contains(t) || colony.rules.refusal(t) != null) {
                continue;
            }
            panels.take(t);
            Tile n = panels.picture(t);
            java.awt.Point p = colony.surface.placement.findLocation(n.width + 2, n.height + 2);
            if (p == null) {
                panels.reset();
                continue;
            }
            Location at = Location.of(p.x + 1, p.y - 1);
            Location middle = Location.of(at.x + n.width / 2, at.y - n.height / 2);
            cam.position.set(gx(middle.x, middle.y), gy(middle.x, middle.y, 0), 0);
            draw();
            if (made.size() == 1) {
                Location taken = made.get(0).location;
                panels.pointer = screen(gx(taken.x, taken.y), gy(taken.x, taken.y, 0));
                draw();
                picture("build_3");
            }
            panels.pointer = screen(gx(middle.x, middle.y), gy(middle.x, middle.y, 0));
            draw();
            if (made.isEmpty()) {
                picture("build_2");
            }
            long money = colony.rules.player.money();
            int before = colony.surface.buildings.size();
            click(mouse, panels.pointer);
            if (colony.surface.buildings.size() != before + 1 || colony.at(at) == null || colony.rules.player.money() != money - t.cost) {
                throw new IllegalStateException(t.name + " was not built: " + note);
            }
            made.add(colony.at(at));
            long start = System.nanoTime();
            scene();
            scene = Math.max(scene, (System.nanoTime() - start) / 1e6);
        }
        int own = 0;
        for (Building b : colony.houses) { // the front corner of each floor
            Block k = houses[colony.houses.indexOf(b)];
            Building hit = house(new Vector3(k.corners[6], k.corners[7] - 8, 0));
            own += hit == b ? 1 : 0;
            if (hit != b && (hit == null || !behind(k, 0, 0, 0, 0) && blocks.indexOf(houses[colony.houses.indexOf(hit)]) < blocks.indexOf(k))) {
                throw new IllegalStateException("a click on " + b + " selects " + hit);
            }
        }
        System.out.printf("%s: %d buildings put down, scene made again in %.0f ms, clicks OK on %d buildings, %d of them hidden%n", colony.name, made.size(), scene,
            colony.houses.size(), colony.houses.size() - own);
        colony.pass(.35);
        effects.update(.05f);
        forward(4, null);
        Block k = houses[colony.houses.indexOf(made.get(0))];
        panels.pointer = new Vector3(5, 5, 0);
        click(mouse, screen(k.corners[6], k.corners[7] - 8));
        cam.zoom = zoomTarget = .42f;
        cam.position.set(k.corners[6] + 40, k.corners[7] - 60, 0);
        draw();
        picture("build_4");
        colony.pass(3);
        scene();
        effects.update(.05f);
        forward(3, null);
        time = .9f;
        draw();
        draw();
        picture("build_5");
        Building gone = panels.selected;
        mouse.keyDown(Input.Keys.U);
        if (gone.upgradeLevel + (gone.type.upgrades.isEmpty() ? 1 : 0) != 1) {
            throw new IllegalStateException("U does not upgrade " + gone + ": " + note);
        }
        time = .42f;
        mouse.keyDown(Input.Keys.BACKSPACE);
        scene();
        forward(.5, null);
        draw();
        picture("build_6");
        if (colony.houses.contains(gone) || panels.selected != null) {
            throw new IllegalStateException("still there: " + gone);
        }
        panels.show = false;
        panels.pointer = null;
    }

    /** Where a point of the map is in the window, from its upper left corner. */
    Vector3 screen(float x, float y) {
        cam.update();
        Vector3 p = cam.project(new Vector3(x, y, 0));
        return new Vector3(p.x, Gdx.graphics.getHeight() - p.y, 0);
    }

    void click(Controls mouse, Vector3 at) {
        click(mouse, at, Input.Buttons.LEFT);
    }

    void click(Controls mouse, Vector3 at, int button) {
        mouse.touchDown(Math.round(at.x), Math.round(at.y), 0, button);
        mouse.touchUp(Math.round(at.x), Math.round(at.y), 0, button);
    }

    void picture(String name) {
        Pixmap p = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        PixmapIO.writePNG(new FileHandle(new File(shots, name + ".png")), p, 1, true);
        p.dispose();
    }

    void speed(String name) {
        float[] f = frameMs.toArray();
        frameMs.clear();
        Arrays.sort(f);
        float sum = 0;
        for (float v : f) {
            sum += v;
        }
        System.out.printf("%s: frames %d, mean %.2f ms (%.0f/s), slowest 1%% %.2f ms, slowest %.2f ms%n", name, f.length, sum / f.length,
            1000 * f.length / sum, f[f.length * 99 / 100], f[f.length - 1]);
    }

    void memory() {
        try {
            Process p = new ProcessBuilder("footprint", String.valueOf(ProcessHandle.current().pid())).start();
            p.inputReader().lines().filter(l -> l.contains("phys_")).forEach(System.out::println);
        } catch (java.io.IOException ex) {
            System.out.println("footprint not available: " + ex);
        }
    }

    void footprint() {
        Runtime rt = Runtime.getRuntime();
        System.gc();
        System.out.printf("%dx%d pixels, %s%n", Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight(), Gdx.gl.glGetString(GL20.GL_RENDERER));
        System.out.printf("Java memory %d MB%n", (rt.totalMemory() - rt.freeMemory()) >> 20);
        try {
            new ProcessBuilder("footprint", String.valueOf(ProcessHandle.current().pid())).inheritIO().start().waitFor();
        } catch (Exception ex) {
            System.out.println("footprint not available: " + ex);
        }
    }

    void script() {
        // time, zoom, rain, effects, camera moved by x, y
        float[][] views = { { .42f, .62f, 0, 1, 0, 0 }, { .42f, .62f, 0, 0, 0, 0 }, { .735f, .62f, 0, 1, 0, 0 }, { .275f, .62f, 0, 1, 0, 0 },
            { .0f, .62f, 0, 1, 0, 0 }, { .93f, .5f, 1, 1, 60, 60 }, { .9f, .27f, 1, 1, 0, 90 }, { .42f, .27f, 0, 1, 40, 110 } };
        frame++;
        if (shot < LAST) {
            float[] v = shot < views.length ? views[shot] : BATTLE[shot - views.length];
            time = v[0];
            cam.zoom = zoomTarget = v[1];
            rain = rainTarget = v[2];
            fx = v[3];
            if (shot < views.length) {
                Building hub = colony.houses.get(0);
                cam.position.set(px(hub.location.x + 4, hub.location.y - 4) + v[4], py(hub.location.x + 4, hub.location.y - 4) + v[5], 0);
            }
            if (frame % (shot < views.length ? 40 : 2) == 0) {
                draw();
                picture("shot_" + ++shot);
                if (shot == views.length) {
                    checkClicks();
                    fight(5);
                    forward(.3, null);
                } else if (shot > views.length) {
                    battlePictures();
                }
                if (shot == LAST) {
                    openPlanet(null); // back to a whole city in peace
                    Gdx.graphics.setVSync(false);
                    Gdx.graphics.setForegroundFPS(0);
                    frame = 0;
                }
            }
            return;
        }
        // speed without a limit: evening with long shadows, night with rain and mirrors, and the plain pictures
        String[] names = { "evening", "night, rain", "effects off", "battle, evening" };
        int part = Math.min(3, frame / 700);
        if (part == 3 && !colony.war.fighting()) {
            fight(4);
            last = System.nanoTime();
        }
        cam.zoom = zoomTarget = .8f;
        time = part == 0 || part == 3 ? .73f : 0;
        rain = rainTarget = part == 1 ? 1 : 0;
        fx = part == 2 ? 0 : 1;
        for (hu.openig.model.GroundwarUnit u : part < 3 ? battle.mine() : List.<hu.openig.model.GroundwarUnit>of()) {
            if (u.path.isEmpty() && frame % 20 == 0) {
                battle.mine().forEach(o -> o.selected = o == u);
                colony.war.drive(road(MathUtils.random(200)), false);
                u.selected = false;
            }
        }
        long now = System.nanoTime();
        if (frame % 700 > 60) {
            frameMs.add((now - last) / 1e6f);
        }
        last = now;
        if (frame % 700 == 699) {
            speed(names[part]);
        }
        if (frame == 2799) {
            System.out.printf("longest lists: %d buildings of %d, %d lamps of %d%n", mostHouses, NEAR_HOUSES, mostLamps, NEAR_LAMPS);
            footprint();
            Gdx.app.exit();
        }
    }

    /** Every living enemy can be chosen with a right click, by one vehicle or by all. */
    void checkAttack() {
        Controls mouse = new Controls();
        List<hu.openig.model.GroundwarUnit> mine = battle.mine();
        colony.war.units().forEach(u -> u.selected = false);
        for (int n = 1; n <= mine.size(); n += Math.max(1, mine.size() - 1)) {
            mine.subList(0, n).forEach(u -> u.selected = true);
            for (hu.openig.model.GroundwarUnit e : colony.war.units()) {
                if (!e.isDestroyed() && e.owner != colony.ground.player) {
                    look(e.x, e.y);
                    mine.forEach(colony.war::stop);
                    click(mouse, screen(battle.x(e), battle.y(e)), Input.Buttons.RIGHT);
                    long sent = mine.stream().filter(u -> u.attackUnit != null && Math.hypot(u.attackUnit.x - e.x, u.attackUnit.y - e.y) < 1).count();
                    if (sent < 1 || n == 1 && sent != 1) {
                        throw new IllegalStateException(sent + " vehicles sent against the enemy at " + e.location());
                    }
                }
            }
        }
        System.out.println("clicks OK on enemies");
    }

    /** A left click must select a vehicle, a right click on a road cell must send it there. */
    void checkClicks() {
        Controls mouse = new Controls();
        hu.openig.model.GroundwarUnit first = battle.mine().get(0);
        int tried = 0;
        int blocked = 0;
        for (hu.openig.model.GroundwarUnit u : battle.mine()) {
            look(u.x, u.y);
            click(mouse, screen(battle.x(u), battle.y(u)));
            if (battle.picked().size() != 1 || battle.picked().get(0) != battle.unit(new Vector3(battle.x(u), battle.y(u), 0), true)) {
                throw new IllegalStateException(u.model.id + " at " + u.location() + " not selected");
            }
        }
        look(first.x, first.y);
        click(mouse, screen(battle.x(first), battle.y(first)));
        first = battle.picked().get(0);
        for (int i = 0; i < 300; i += 5) {
            Location l = road(i);
            look(l.x, l.y);
            Vector3 p = screen(gx(l.x, l.y), gy(l.x, l.y, 0));
            if (p.x > 0 && p.y > 0 && p.x < Gdx.graphics.getWidth() && p.y < Gdx.graphics.getHeight() && colony.isFree(l)) {
                click(mouse, p, Input.Buttons.RIGHT);
                forward(.25, null);
                tried++;
                blocked += first.path.isEmpty() && !l.equals(first.location()) ? 1 : 0; // parked vehicles can close a road
                if (!first.path.isEmpty() && !l.equals(first.path.peekLast()) || blocked > 6) {
                    throw new IllegalStateException("Clicked " + l + ", the vehicle goes to " + first.path.peekLast() + ", no way " + blocked + " times");
                }
            }
        }
        System.out.println("clicks OK on " + battle.mine().size() + " vehicles and " + tried + " road cells");
    }

    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration c = new Lwjgl3ApplicationConfiguration();
        c.setTitle("Colony test");
        c.setWindowedMode(1280, 720);
        c.useVsync(true);
        c.setHdpiMode(com.badlogic.gdx.graphics.glutils.HdpiMode.Logical);
        new Lwjgl3Application(new ColonyTest(args.length > 0 ? new File(args[0]) : null, args.length > 1 ? args[1] : null), c);
    }
}
