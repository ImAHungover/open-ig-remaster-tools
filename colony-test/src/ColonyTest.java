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
import com.badlogic.gdx.graphics.g2d.PixmapPacker;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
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
import hu.openig.model.SurfaceEntity;
import hu.openig.model.SurfaceFeature;
import hu.openig.model.Tile;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Draws the colony: old pictures, new light and shadows. World units are the pixels of 1996, y points down. */
public class ColonyTest extends ApplicationAdapter {
    /** Seconds for a whole day. */
    static final float DAY = 90;

    static final int HOUSES = Colony.BUILDINGS.length;
    /** The headlights of the tanks and the lights of a battle come first. */
    static final int MOVING = Colony.DEFENDERS + Colony.ATTACKERS.length + Effects.LIGHTS;
    /** These and the street lamps; known after load(). */
    static int lamps = MOVING;
    /** Headlights first, then street lamps. */
    static final float[][] LAMP_COLORS = { { 1, .95f, .8f }, { 1, .68f, .32f }, { .30f, .85f, 1 }, { 1, .62f, .28f }, { 1, .78f, .45f }, { .55f, .55f, 1 } };
    /** Ships that pass: picture, scale, height, picture column (64 for a full turn), speed, distance to the middle, delay. */
    static final Object[][] SHIPS = {
        { "cruisers/traders_freight_1_rotate", 2.2f, 230f, 60, 46f, -120f, 900f },
        { "fighters/fighter_1_rotate", 1.5f, 150f, 4, 210f, 60f, 800f },
        { "fighters/fighter_1_rotate", 1.5f, 150f, 4, 210f, 120f, 730f },
    };
    /** Steam: building, place in its picture, size. */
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
        /** The highest point of the picture, from its left edge. */
        float topX;
        /** Places in its picture where it can burn. */
        List<float[]> solid;
        final List<float[]> steam = new ArrayList<>();
    }

    final File shots;
    Colony colony;
    TextureAtlas atlas;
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
    float left = 1e9f, top = 1e9f, east = -1e9f, bottom = -1e9f;
    BitmapFont font;
    final OrthographicCamera cam = new OrthographicCamera();
    final OrthographicCamera hud = new OrthographicCamera();
    final List<Cell> cells = new ArrayList<>();
    final List<Block> blocks = new ArrayList<>();
    TextureRegion white;
    float[] lamp, color;
    final List<Post> posts = new ArrayList<>();
    TextureRegion post;
    final TextureRegion[] smoke = new TextureRegion[3];
    int water;
    /** By side and direction. */
    TextureRegion[][] tankImages;
    final Effects effects = new Effects(this);
    final Block[] houses = new Block[HOUSES];
    int selected;
    /** Orders go to all tanks of the colony. */
    boolean all;
    float zoomTarget = .5f;
    /** 0 = midnight, .5 = noon. */
    float time = .45f;
    boolean timeRuns = true;

    ColonyTest(File shots) {
        this.shots = shots;
    }

    @Override
    public void create() {
        try {
            colony = new Colony("earth", 1);
            load();
            colony.show = effects;
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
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
        font = new BitmapFont();
        Building hub = colony.surface.buildings.iterable().iterator().next();
        cam.position.set(px(hub.location.x + 4, hub.location.y - 4), py(hub.location.x + 4, hub.location.y - 4), 0);
        Gdx.input.setInputProcessor(new Controls());
        if (shots != null) {
            colony.tanks.get(0).goTo(road(0));
            colony.tanks.get(1).goTo(road(60));
            timeRuns = false;
        }
    }

    static ShaderProgram shader(String name) {
        ShaderProgram p = new ShaderProgram(Gdx.files.classpath("quad.vert").readString(), Gdx.files.classpath("noise.glsl").readString()
            + "#define HOUSES " + HOUSES + "\n#define LAMPS " + lamps + "\n" + Gdx.files.classpath(name + ".frag").readString());
        if (!p.isCompiled()) {
            throw new IllegalStateException(name + ": " + p.getLog());
        }
        return p;
    }

    /** A street lamp on the pavement in front of a building. */
    static class Post {
        float x, y, radius;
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

    /** Hover cars: they follow the roads at random and wait behind tanks. */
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
                    if (colony.isRoad(l) && !l.equals(from) && colony.isPassable(l, null)) {
                        next.add(l);
                    }
                }
                if (colony.danger(to) < 8 && next.size() > 1) { // away from the fight
                    next.sort((a, b) -> Double.compare(colony.danger(b), colony.danger(a)));
                    next.subList(1, next.size()).clear();
                }
                if (next.isEmpty()) {
                    t = Math.min(t, 1);
                    if (colony.isPassable(from, null)) {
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
            TextureRegion r = atlas.findRegion("ship_" + new File(name).getName() + column);
            image = new TextureRegion(r);
            image.flip(false, true);
            size = r.getRegionWidth() / 4f * scale;
            this.height = height;
            this.speed = speed;
            this.delay = delay;
            angle = column * 360f / 64;
            Block hub = blocks.stream().filter(b -> b.building && b.number == 0).findFirst().get();
            startX = hub.x + hub.w / 2 - MathUtils.sinDeg(angle) * offset - MathUtils.cosDeg(angle) * length / 2;
            startY = hub.y + hub.h / 2 + MathUtils.cosDeg(angle) * offset - MathUtils.sinDeg(angle) * length / 2 + height;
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

    /** Packs all pictures of this colony into a few big textures; the copies in main memory are dropped. */
    void load() {
        if (!new File("details/lamp.png").exists()) {
            throw new IllegalStateException("Run make_details.py first, see its first lines");
        }
        PixmapPacker packer = new PixmapPacker(8192, 3456, Pixmap.Format.RGBA8888, 4, false, new PixmapPacker.SkylineStrategy());
        Pixmap dot = new Pixmap(4, 4, Pixmap.Format.RGBA8888);
        dot.setColor(Color.WHITE);
        dot.fill();
        packer.pack("white", dot);
        dot.dispose();
        Map<String, File> files = new java.util.HashMap<>();
        List<SurfaceEntity> all = new ArrayList<>(colony.surface.basemap.values());
        all.addAll(colony.surface.buildingmap.values());
        for (SurfaceEntity se : all) {
            files.put(key(se.tile), Colony.detail(colony.images.get(se.tile)));
            if (colony.lights.containsKey(se.tile)) {
                files.put(key(se.tile) + "L", Colony.detail(colony.lights.get(se.tile)));
            }
        }
        for (File f : new File("details").listFiles((d, n) -> n.matches("(car|smoke|ship_|lamp).*"))) {
            files.put(f.getName().replace(".png", ""), f);
        }
        String[] tankPictures = { colony.medium.get("normal"), colony.medium.get("alternative") };
        for (String t : tankPictures) {
            files.put(t, new File("details/tank_" + new File(t).getName() + ".png"));
        }
        Map<String, Integer> heights = new java.util.HashMap<>();
        files.forEach((name, f) -> heights.put(name, height(f)));
        List<String> names = new ArrayList<>(files.keySet());
        names.sort((a, b) -> heights.get(b) - heights.get(a)); // high ones first, or they do not fit
        Map<String, Float> tops = new java.util.HashMap<>();
        Map<String, List<float[]>> solids = new java.util.HashMap<>();
        for (String name : names) {
            Pixmap image = new Pixmap(new FileHandle(files.get(name)));
            if (!name.endsWith("L")) { // light pictures are multiplied already
                image = multiplied(image);
                tops.put(name, top(image));
                solids.put(name, solid(image));
            }
            pack(packer, name, image);
        }
        Pixmap soft = new Pixmap(64, 64, Pixmap.Format.RGBA8888);
        soft.setBlending(Pixmap.Blending.None);
        for (int i = 0; i < 64 * 64; i++) {
            float d = 1 - Math.min(1, (float) Math.hypot(i % 64 - 31.5, i / 64 - 31.5) / 31.5f);
            float a = d * d * (3 - 2 * d);
            soft.setColor(a, a, a, a);
            soft.drawPixel(i % 64, i / 64);
        }
        pack(packer, "puff", soft);
        if (packer.getPages().size != 1) {
            throw new IllegalStateException("lit.frag needs all pictures in one texture");
        }
        PixmapPacker.Page page = packer.getPages().first();
        atlasTexture = drawn(page.getPixmap());
        atlas = new TextureAtlas();
        for (com.badlogic.gdx.utils.ObjectMap.Entry<String, PixmapPacker.PixmapPackerRectangle> e : page.getRects()) {
            atlas.addRegion(e.key, atlasTexture, e.value.getX(), e.value.getY(), e.value.getWidth(), e.value.getHeight());
        }
        puff = atlas.findRegion("puff");
        white = atlas.findRegion("white");
        for (int i = 0; i < carImages.length; i++) {
            TextureRegion r = atlas.findRegion("car" + i);
            for (int k = 0; k < 32; k++) {
                carImages[i][k] = new TextureRegion(r, k % 8 * 96, k / 8 * 96, 96, 96);
                carImages[i][k].flip(false, true);
            }
        }
        post = region("lamp");
        for (int i = 0; i < smoke.length; i++) {
            smoke[i] = region("smoke" + i);
        }
        tankImages = new TextureRegion[2][Colony.TANK_ANGLES];
        for (int i = 0; i < tankImages.length; i++) {
            TextureRegion r = atlas.findRegion(tankPictures[i]);
            int w = r.getRegionWidth() / Colony.TANK_ANGLES;
            for (int k = 0; k < Colony.TANK_ANGLES; k++) {
                tankImages[i][k] = new TextureRegion(r, k * w, 0, w, r.getRegionHeight());
                tankImages[i][k].flip(false, true);
            }
        }
        addBorder();
        addCells(colony.surface.basemap);
        addCells(colony.surface.buildingmap);
        for (SurfaceFeature f : colony.surface.features) {
            blocks.add(block(f.tile, f.location));
        }
        int number = 0;
        for (Building b : colony.surface.buildings.iterable()) {
            Block k = block(b.tileset.normal, b.location);
            k.building = true;
            k.number = number++;
            houses[k.number] = k;
            k.solid = solids.get(key(b.tileset.normal));
            k.topX = tops.get(key(b.tileset.normal)) * k.w;
            for (Object[] st : STEAM) {
                if (st[0].equals(b.type.id)) {
                    k.steam.add(new float[] { (float) st[1], (float) st[2], (float) st[3] });
                }
            }
            k.light = region(key(b.tileset.normal) + "L");
            blocks.add(k);
            int n = k.number;
            System.arraycopy(new float[] { k.x, k.y, k.w, k.h }, 0, rect, n * 4, 4);
            place(k.image, uv, n);
            place(k.light == null ? new TextureRegion(puff, 0, 0, 1, 1) : k.light, uvLight, n);
            System.arraycopy(new float[] { k.corners[0], k.corners[1], k.corners[6], k.corners[7] }, 0, base, n * 4, 4);
            System.arraycopy(k.corners, 4, right, n * 2, 2);
        }
        sortBlocks();
        for (Block b : blocks) {
            if (b.building) {
                posts(b);
            }
        }
        lamps += posts.size();
        lamp = new float[lamps * 4];
        color = new float[lamps * 3];
        water = Arrays.asList(Colony.BUILDINGS).indexOf("Park");
        for (int i = 0; i < 22; i++) {
            cars.add(new Car(road(i * 37)));
        }
        for (Object[] f : SHIPS) {
            ships.add(new Ship((String) f[0], (float) f[1], (float) f[2], (int) f[3], (float) f[4], (float) f[5], (float) f[6]));
        }
    }

    /** A texture of this picture. It is drawn strip by strip, because the driver keeps two more copies of whatever is uploaded. */
    static Texture drawn(Pixmap picture) {
        int w = picture.getWidth();
        int h = picture.getHeight();
        int rows = 256;
        GLFrameBuffer.FrameBufferBuilder b = new GLFrameBuffer.FrameBufferBuilder(w, h);
        b.addColorTextureAttachment(GL20.GL_RGBA, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE);
        FrameBuffer to = b.build(); // never disposed: it owns the texture
        Texture strip = new Texture(w, rows, Pixmap.Format.RGBA8888);
        SpriteBatch copy = new SpriteBatch(1);
        copy.disableBlending();
        copy.getProjectionMatrix().setToOrtho2D(0, 0, w, h);
        to.begin();
        for (int y = 0; y < h; y += rows) {
            java.nio.ByteBuffer part = picture.getPixels().duplicate();
            part.position(y * w * 4);
            strip.bind();
            Gdx.gl.glTexSubImage2D(GL20.GL_TEXTURE_2D, 0, 0, 0, w, Math.min(rows, h - y), GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, part.slice());
            copy.begin();
            copy.draw(strip, 0, y, w, rows, 0, 0, 1, 1);
            copy.end();
        }
        to.end();
        copy.dispose();
        strip.dispose();
        picture.dispose();
        Texture t = to.getColorBufferTexture();
        t.bind();
        Gdx.gl.glGenerateMipmap(GL20.GL_TEXTURE_2D);
        t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        return t;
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

    /** The height of a PNG picture, from its first bytes. */
    static int height(File png) {
        try (java.io.DataInputStream in = new java.io.DataInputStream(new java.io.FileInputStream(png))) {
            in.skipBytes(20);
            return in.readInt();
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(png + ": " + ex.getMessage(), ex);
        }
    }

    static void pack(PixmapPacker packer, String name, Pixmap p) {
        packer.pack(name, p);
        p.dispose();
    }

    static String key(Tile t) {
        return "t" + System.identityHashCode(t);
    }

    TextureRegion region(String name) {
        TextureRegion r = atlas.findRegion(name);
        if (r != null) {
            r = new TextureRegion(r);
            r.flip(false, true);
        }
        return r;
    }

    /** Multiply the colors with alpha: the clear parts of the pictures still hold white or old colors. */
    static Pixmap multiplied(Pixmap src) {
        Pixmap p = new Pixmap(src.getWidth(), src.getHeight(), Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < p.getHeight(); y++) {
            for (int x = 0; x < p.getWidth(); x++) {
                int c = src.getPixel(x, y);
                int a = c & 0xFF;
                p.drawPixel(x, y, (c >>> 24) * a / 255 << 24 | (c >>> 16 & 0xFF) * a / 255 << 16 | (c >>> 8 & 0xFF) * a / 255 << 8 | a);
            }
        }
        src.dispose();
        return p;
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
                c.road = map == colony.surface.buildingmap;
                c.image = region(key(t));
                c.light = region(key(t) + "L");
                c.w = t.imageWidth + 2.6f;
                c.h = t.imageHeight + 1.6f;
                c.x = px(e.getKey().x, e.getKey().y) - .3f;
                c.y = py(e.getKey().x, e.getKey().y) + 27.8f - c.h;
                if (c.road) { // drawn by make_details.py, a hair larger than the cell on every side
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

    /** Ground beyond the map border and below the big pieces of landscape, so no black edge shows. */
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
                if ((map.containsKey(l) && map.get(l).tile.width * map.get(l).tile.height == 1 && !tall(map.get(l).tile)) || sx < left - 700 || sx > east + 700 || sy < top - 500 || sy > bottom + 500) {
                    continue;
                }
                for (float k = map.containsKey(l) ? .99f : .97f; k > 0 && !more.containsKey(l); k -= .02f) {
                    float wx = mx + (sx - mx) * k;
                    float wy = my + (sy - my) * k;
                    double ty = -(30 * wy + 12 * wx) / 786f;
                    SurfaceEntity se = map.get(Location.of((int) Math.round((wx + 28 * ty) / 30), (int) Math.round(ty)));
                    if (se != null && se.tile.width == 1 && se.tile.height == 1 && se.tile.imageHeight <= 28) {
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
        float dt = Math.min(.1f, Gdx.graphics.getDeltaTime());
        if (timeRuns) {
            time = (time + dt / DAY) % 1;
        }
        colony.update(dt);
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
        if (shots != null) {
            script();
        }
        draw();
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
        shadow.getColorBufferTexture().bind(1);
        atlasTexture.bind(2);
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        lit.setUniformi("u_shadow", 1);
        lit.setUniformi("u_atlas", 2);
        lit.setUniformi("u_noise", 3);
        lit.setUniformf("u_screen", scene.getWidth(), scene.getHeight());
        lit.setUniformf("u_view", cam.viewportWidth * cam.zoom, cam.viewportHeight * cam.zoom);
        lit.setUniformf("u_texel", 1f / atlasTexture.getWidth(), 1f / atlasTexture.getHeight());
        lit.setUniformf("u_sun", sunX, sunY);
        lit.setUniformf("u_time", seconds);
        lit.setUniformf("u_fx", fx);
        lit.setUniformf("u_water", water);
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
        lamps(night);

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
        effects.shells();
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

    /** Buildings, landscape, tanks and cars from back to front. */
    void objects(float night) {
        int n = colony.tanks.size();
        int[] slot = new int[n + cars.size() + posts.size()];
        for (int i = 0; i < slot.length; i++) {
            slot[i] = i < n ? slot(colony.tanks.get(i).x, colony.tanks.get(i).y) : i < n + posts.size() ? slot(posts.get(i - n).x, posts.get(i - n).y)
                : slot(cars.get(i - n - posts.size()).x, cars.get(i - n - posts.size()).y);
        }
        for (int i = 0; i <= blocks.size(); i++) {
            for (int k = 0; k < slot.length; k++) {
                if (slot[k] == i) {
                    if (k < n) {
                        tank(colony.tanks.get(k), night);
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
            // trees lean a little in the wind
            float sway = b.building || b.height < 8 ? 0 : fx * (1 + 2 * rain) * .8f * MathUtils.sin(seconds * 1.7f + b.x * .05f);
            draw(b.image, b.x, b.y, b.w, b.h, sway);
            float whole = b.building ? Math.max(0, 1 - 1.5f * effects.hurt[b.number]) : 1; // the light goes out bit by bit
            if (b.light != null && night * whole > .05f) {
                glow(1 + 1.1f * fx, 1);
                float k = night * night * whole;
                batch.setColor(k, k, k, k);
                batch.draw(b.light, b.x, b.y, b.w, b.h);
            }
            if (b.building) {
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
            if (b.building && effects.hurt[b.number] > .25f) {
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

    /** Street lamps at the front walls of the buildings, and the headlights of the tanks. */
    void lamps(float night) {
        int n = 0;
        for (Colony.Tank t : colony.tanks) {
            if (t.hp > 0) {
                n = lamp(n, px(t.x, t.y) + 28 + (float) Math.cos(t.angle) * 62, py(t.x, t.y) + 13 + (float) Math.sin(t.angle) * 48, 62, 1.3f * night, LAMP_COLORS[0]);
            }
        }
        n = effects.lamps(n, MOVING, night);
        while (n < MOVING) {
            n = lamp(n, 0, 0, 1, 0, LAMP_COLORS[0]);
        }
        for (Post p : posts) {
            n = lamp(n, gx(p.x, p.y), gy(p.x, p.y, 0), p.radius, 1.3f * night, p.color);
        }
        lit.setUniform4fv("u_lamp", lamp, 0, lamp.length);
        lit.setUniform3fv("u_lampColor", color, 0, color.length);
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

    void tank(Colony.Tank t, float night) {
        float gone = MathUtils.clamp((float) t.dead - 15, 0, 1); // the wreck fades away when it has burnt out
        if (gone == 1) {
            return;
        }
        TextureRegion r = tankImages[t.side][t.column()];
        float w = r.getRegionWidth() / 4f;
        float h = Math.abs(r.getRegionHeight()) / 4f;
        float c = (float) Math.cos(t.angle);
        float s = (float) Math.sin(t.angle);
        float back = t.hp > 0 ? 3 * MathUtils.clamp((float) (t.load - t.delay) * 5 + 1, 0, 1) : 0; // the gun pushes it back
        float x = px(t.x, t.y) + 28 - c * back;
        float y = py(t.x, t.y) + 14 - s * back * .6f;
        batch.setShader(lit);
        float whole = t.hp > 0 ? .55f + .45f * t.hp / t.maxHp : .16f;
        batch.setColor(1, 1, whole, 1 - gone);
        batch.draw(r, x - w / 2, y - h / 2, w, h);
        if (t.hp <= 0) {
            effects.burning(t);
        } else if (night > .05f) {
            glow(1.6f * night, 0);
            for (int side = -5; side <= 5; side += 10) {
                spot(x + c * 21 - s * side, y + s * 14 + c * side * .6f - 1, 5, 1, .93f, .75f);
            }
        }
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
        for (Colony.Tank t : colony.tanks) {
            if (t.dead > 15) {
                continue;
            }
            shapes.ellipse(px(t.x, t.y) + 28 - 15 + sunX * 6, py(t.x, t.y) + 14 - 7 + sunY * 6, 30, 16);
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
        batch.setProjectionMatrix(hud.combined);
        batch.begin();
        for (int i = 0; i < colony.tanks.size(); i++) {
            Colony.Tank t = colony.tanks.get(i);
            boolean mine = t.side == 0 && (all || i == selected);
            if (t.hp > 0 && (mine || colony.fighting)) {
                Vector3 p = cam.project(new Vector3(px(t.x, t.y) + 28, py(t.x, t.y) - 4, 0));
                float part = (float) t.hp / t.maxHp;
                batch.setColor(0, 0, 0, .6f);
                batch.draw(white, p.x - 15, p.y - 1, 30, mine ? 6 : 4);
                batch.setColor(t.side == 1 ? 1 : .3f, t.side == 1 ? .3f : 1, .3f, 1);
                batch.draw(white, p.x - 14, p.y, 28 * part, mine ? 4 : 2);
            }
        }
        batch.setColor(Color.WHITE);
        if (shots == null) {
            Runtime rt = Runtime.getRuntime();
            font.draw(batch, String.format("%d frames/s   Java memory %d MB   %02d:%02d", Gdx.graphics.getFramesPerSecond(),
                (rt.totalMemory() - rt.freeMemory()) >> 20, (int) (time * 24), (int) (time * 1440) % 60), 12, hud.viewportHeight - 12);
            font.draw(batch, "Drag: move    Wheel: zoom    Click tank: select    Right click: drive there    T: stop/start time    N: +2 hours    R: rain    E: effects on/off", 12, 44);
            font.draw(batch, "B: attack on the fusion plant    A: orders for all tanks or one    Right click on an enemy: attack it        " + (colony.fighting
                ? String.format("Tanks %d : %d    Fusion plant %d%%", colony.alive(0), colony.alive(1), (100 * colony.target.hitpoints + colony.target.type.hitpoints - 1) / colony.target.type.hitpoints)
                : colony.result), 12, 24);
        }
        batch.end();
    }

    void battle() {
        effects.reset();
        colony.battle();
        all = true;
        zoomTarget = Math.min(zoomTarget, .55f);
        cam.position.set(gx(-5, -52), gy(-5, -52, 0), 0);
    }

    // ---- mouse and keys ----

    class Controls extends InputAdapter {
        int lastX, lastY;

        @Override
        public boolean touchDown(int x, int y, int pointer, int button) {
            lastX = x;
            lastY = y;
            Vector3 w = cam.unproject(new Vector3(x, y, 0));
            int hit = -1; // the nearest tank under the mouse
            for (int i = 0; i < colony.tanks.size(); i++) {
                Colony.Tank t = colony.tanks.get(i);
                if (t.hp > 0 && t.side == (button == Input.Buttons.LEFT ? 0 : 1) && Math.abs(px(t.x, t.y) + 28 - w.x) < 24 && Math.abs(py(t.x, t.y) + 14 - w.y) < 16
                        && (hit < 0 || distance(t, w) < distance(colony.tanks.get(hit), w))) {
                    hit = i;
                }
            }
            if (button == Input.Buttons.LEFT && hit >= 0) {
                selected = hit;
                all = false;
            }
            if (button == Input.Buttons.RIGHT) {
                float ty = -(30 * (w.y - 14) + 12 * (w.x - 28)) / 786f;
                float tx = (w.x - 28 + ty * 28) / 30f;
                Location l = Location.of(Math.round(tx), Math.round(ty));
                for (int i = 0; i < colony.tanks.size(); i++) {
                    Colony.Tank t = colony.tanks.get(i);
                    if (t.side == 0 && t.hp > 0 && (all || i == selected)) {
                        if (hit >= 0) {
                            t.hunt(colony.tanks.get(hit));
                        } else if (colony.surface.cellInMap(l.x, l.y)) {
                            t.order(l);
                        }
                    }
                }
            }
            return true;
        }

        float distance(Colony.Tank t, Vector3 w) {
            return Math.abs(px(t.x, t.y) + 28 - w.x) + 2 * Math.abs(py(t.x, t.y) + 14 - w.y);
        }

        @Override
        public boolean touchDragged(int x, int y, int pointer) {
            cam.position.add((lastX - x) * cam.zoom, (lastY - y) * cam.zoom, 0);
            lastX = x;
            lastY = y;
            return true;
        }

        @Override
        public boolean scrolled(float dx, float dy) {
            zoomTarget = MathUtils.clamp(zoomTarget * (1 + dy * .1f), .2f, 2);
            return true;
        }

        @Override
        public boolean keyDown(int key) {
            if (key == Input.Keys.T) {
                timeRuns = !timeRuns;
            } else if (key == Input.Keys.N) {
                time = (time + 2 / 24f) % 1;
            } else if (key == Input.Keys.R) {
                rainTarget = 1 - rainTarget;
            } else if (key == Input.Keys.E) {
                fx = 1 - fx;
            } else if (key == Input.Keys.A) {
                all = !all;
            } else if (key == Input.Keys.B) {
                battle();
            }
            return true;
        }
    }

    // ---- pictures and numbers without a player: run --args="shots" ----

    int frame, shot;
    final FloatArray frameMs = new FloatArray();
    long last;

    /** As the views below, but looking at a cell. */
    static final float[][] BATTLE = { { .42f, .3f, 0, 1, -2, -55 }, { .735f, .5f, 0, 1, -7, -52 }, { .735f, .42f, 0, 1, -10, -50 }, { .45f, .42f, 0, 1, -10, -50 }, { 0, .42f, 0, 1, -10, -50 },
        { .92f, .5f, 1, 1, -9, -51 } };
    static final int LAST = 8 + BATTLE.length;

    /** Lets time run without drawing, until something happens or the seconds are over. */
    void forward(double most, java.util.function.BooleanSupplier until) {
        for (double t = 0; t < most && (until == null || !until.getAsBoolean()); t += 1 / 60d) {
            colony.update(1 / 60f);
            effects.update(1 / 60f);
            seconds += 1 / 60f;
        }
    }

    /** Goes on to the next moment of the battle: the fight, the plant on fire, its fall, the ruin. */
    void battlePictures() {
        int next = shot - 8;
        if (next == 1) {
            checkAttack();
            forward(7, null);
        } else if (next == 2) {
            colony.damage(colony.target, colony.target.hitpoints * 6 / 10);
            forward(6, null);
        } else if (next == 3) {
            colony.damage(colony.target, 9999);
            forward(1.35, null);
        } else if (next == 4) {
            forward(14, null);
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
            Building hub = colony.surface.buildings.iterable().iterator().next();
            cam.position.set(px(hub.location.x + 4, hub.location.y - 4) + v[4], py(hub.location.x + 4, hub.location.y - 4) + v[5], 0);
            if (shot >= views.length) {
                cam.position.set(gx(v[4], v[5]), gy(v[4], v[5], 0), 0);
                if (shot == views.length) {
                    cam.position.set(gx(effects.last.x, effects.last.y), gy(effects.last.x, effects.last.y, 1), 0);
                }
            }
            if (frame % (shot < views.length ? 40 : 2) == 0) {
                draw();
                Pixmap p = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
                PixmapIO.writePNG(new FileHandle(new File(shots, "shot_" + ++shot + ".png")), p, 1, true);
                p.dispose();
                if (shot == views.length) {
                    checkClicks();
                    MathUtils.random.setSeed(5);
                    colony.battle();
                    forward(600, () -> colony.alive(0) + colony.alive(1) < colony.tanks.size());
                    forward(.3, null);
                } else if (shot > views.length) {
                    battlePictures();
                }
                if (shot == LAST) {
                    colony.battle(); // back to a whole city in peace
                    colony.fighting = false;
                    colony.defenders();
                    effects.reset();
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
        if (part == 3 && !colony.fighting) {
            effects.reset();
            colony.battle();
            forward(16, null);
            last = System.nanoTime();
        }
        cam.zoom = zoomTarget = .8f;
        time = part == 0 || part == 3 ? .73f : 0;
        rain = rainTarget = part == 1 ? 1 : 0;
        fx = part == 2 ? 0 : 1;
        for (Colony.Tank t : colony.tanks) {
            if (t.path.isEmpty() && part < 3) {
                t.goTo(road(MathUtils.random(200)));
            }
        }
        long now = System.nanoTime();
        if (frame % 700 > 60) {
            frameMs.add((now - last) / 1e6f);
        }
        last = now;
        if (frame % 700 == 699) {
            float[] f = frameMs.toArray();
            frameMs.clear();
            Arrays.sort(f);
            float sum = 0;
            for (float v : f) {
                sum += v;
            }
            System.out.printf("%s: frames %d, mean %.2f ms (%.0f/s), slowest 1%% %.2f ms, slowest %.2f ms%n", names[part], f.length, sum / f.length,
                1000 * f.length / sum, f[f.length * 99 / 100], f[f.length - 1]);
        }
        if (frame == 2799) {
            Runtime rt = Runtime.getRuntime();
            System.gc();
            System.out.printf("%dx%d pixels, %s%n", Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight(), Gdx.gl.glGetString(GL20.GL_RENDERER));
            System.out.printf("Java memory %d MB%n", (rt.totalMemory() - rt.freeMemory()) >> 20);
            try {
                new ProcessBuilder("footprint", String.valueOf(ProcessHandle.current().pid())).inheritIO().start().waitFor();
            } catch (Exception ex) {
                System.out.println("footprint not available: " + ex);
            }
            Gdx.app.exit();
        }
    }

    /** A right click on a road cell must send the selected tank there; a left click must select the tank. */
    /** Every living enemy can be chosen with a right click, by one tank or with A by all. */
    void checkAttack() {
        Controls mouse = new Controls();
        List<Colony.Tank> mine = colony.tanks.stream().filter(t -> t.side == 0 && t.hp > 0).toList();
        selected = colony.tanks.indexOf(mine.get(0));
        for (Colony.Tank enemy : colony.tanks) {
            for (int n = 0; n < 2 && enemy.side == 1 && enemy.hp > 0; n++) {
                all = n == 1;
                Vector3 p = cam.project(new Vector3(px(enemy.x, enemy.y) + 28, py(enemy.x, enemy.y) + 14, 0));
                mouse.touchDown((int) p.x, Gdx.graphics.getHeight() - (int) p.y, 0, Input.Buttons.RIGHT);
                long sent = mine.stream().filter(t -> t.prey == enemy).count();
                if (sent != (all ? mine.size() : 1)) {
                    throw new IllegalStateException(sent + " tanks sent against the enemy at " + enemy.cell());
                }
                mine.forEach(t -> t.prey = null);
            }
        }
        all = false;
        System.out.println("clicks OK on enemies");
    }

    void checkClicks() {
        Controls mouse = new Controls();
        int tried = 0;
        for (int i = 0; i < 300; i++) {
            Location l = road(i);
            Vector3 p = cam.project(new Vector3(px(l.x, l.y) + 29, py(l.x, l.y) + 14, 0));
            if (p.x > 0 && p.y > 0 && p.x < Gdx.graphics.getWidth() && p.y < Gdx.graphics.getHeight() && colony.isPassable(l, null)
                    && colony.tanks.stream().noneMatch(t -> Math.hypot(t.x - l.x, t.y - l.y) < 2)) { // between two parked tanks there is no way in
                mouse.touchDown((int) p.x, Gdx.graphics.getHeight() - (int) p.y, 0, Input.Buttons.RIGHT);
                List<Location> path = colony.tanks.get(selected).path;
                if (path.isEmpty() || !path.get(path.size() - 1).equals(l)) {
                    throw new IllegalStateException("Clicked " + l + ", tank goes to " + path);
                }
                tried++;
            }
        }
        for (int i = colony.tanks.size() - 1; i >= 0; i--) {
            Colony.Tank t = colony.tanks.get(i);
            Vector3 p = cam.project(new Vector3(px(t.x, t.y) + 28, py(t.x, t.y) + 14, 0));
            mouse.touchDown((int) p.x, Gdx.graphics.getHeight() - (int) p.y, 0, Input.Buttons.LEFT);
            if (selected != i) {
                throw new IllegalStateException("Tank " + i + " not selected");
            }
        }
        System.out.println("clicks OK on " + tried + " road cells");
    }

    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration c = new Lwjgl3ApplicationConfiguration();
        c.setTitle("Colony test");
        c.setWindowedMode(1280, 720);
        c.useVsync(true);
        c.setHdpiMode(com.badlogic.gdx.graphics.glutils.HdpiMode.Logical);
        new Lwjgl3Application(new ColonyTest(args.length > 0 ? new File(args[0]) : null), c);
    }
}
