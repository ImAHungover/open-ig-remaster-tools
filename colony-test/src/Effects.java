import com.badlogic.gdx.math.MathUtils;

import hu.openig.model.Building;

import java.util.ArrayList;
import java.util.List;

/** What a battle leaves in the air and on the ground: explosions, sparks, smoke, fire, light and burnt earth. */
class Effects implements Colony.Show {
    static final int BALL = 0, WAVE = 1, SMOKE = 2, SPARK = 3;
    /** The strongest lights that lit.frag gets. */
    static final int LIGHTS = 8;
    static final float[] FIRE = { 1, .55f, .2f };

    /** One thing in the air. x, y is the point on the ground below it, up its height; all in the dots of 1996. */
    static class Puff {
        int kind, slot;
        float x, y, up, vx, vy, vup, size, grow, life, seed, tone;
        /** Negative while it waits for its turn. */
        float age;
    }

    static class Light {
        float x, y, radius, power, life, age;
    }

    final ColonyTest view;
    final List<Puff> puffs = new ArrayList<>();
    final List<Light> lights = new ArrayList<>();
    /** Burnt places: x, y, size. */
    final List<float[]> burns = new ArrayList<>();
    /** The damage of each building: 0 = none, 1 = lost, up to 2 while it falls. */
    final float[] hurt = new float[ColonyTest.HOUSES];
    /** The tank that was destroyed last. */
    Colony.Tank last;
    private float emit;

    Effects(ColonyTest view) {
        this.view = view;
    }

    void reset() {
        puffs.clear();
        lights.clear();
        burns.clear();
        java.util.Arrays.fill(hurt, 0);
    }

    static float random(float a, float b) {
        return MathUtils.random(a, b);
    }

    Puff add(int kind, int slot, float x, float y, float up, float size, float grow, float life, float delay) {
        Puff p = new Puff();
        p.kind = kind;
        p.slot = slot;
        p.x = x;
        p.y = y;
        p.up = up;
        p.size = size;
        p.grow = grow;
        p.life = life;
        p.age = -delay;
        p.seed = MathUtils.random();
        if (puffs.size() < 1500) { // shortcut: new ones are dropped when full, raise it for battles with more than about 20 tanks
            puffs.add(p);
        }
        return p;
    }

    void smoke(int slot, float x, float y, float up, float size, float life, float delay, float tone) {
        Puff p = add(SMOKE, slot, x, y, up, size, size * .75f, life, delay);
        p.vup = random(13, 24);
        p.vx = random(-3, 5);
        p.tone = tone;
    }

    void light(float x, float y, float radius, float power, float life) {
        Light l = new Light();
        l.x = x;
        l.y = y;
        l.radius = radius;
        l.power = power;
        l.life = life;
        lights.add(l);
    }

    void sparks(int slot, float x, float y, float up, int n, float speed) {
        for (int i = 0; i < n; i++) {
            Puff p = add(SPARK, slot, x, y, up + 2, random(1.4f, 2.6f), 0, random(.5f, 1.2f), 0);
            float a = random(0, 360);
            float v = random(.25f, 1) * speed;
            p.vx = MathUtils.cosDeg(a) * v;
            p.vy = MathUtils.sinDeg(a) * v * .5f;
            p.vup = random(.4f, 1.5f) * speed;
        }
    }

    /** Size 1 is a tank. */
    void explosion(int slot, float x, float y, float up, float size, float delay) {
        add(BALL, slot, x, y, up + 9 * size, 44 * size, 46 * size, .85f, delay).vup = 14;
        for (int i = 0; i < 5; i++) {
            Puff p = add(BALL, slot, x + random(-16, 16) * size, y + random(-7, 7) * size, up + random(2, 20) * size, random(16, 30) * size, 30 * size,
                random(.45f, .8f), delay + random(0, .22f));
            p.vup = random(10, 30);
        }
        for (int i = 0; i < 9; i++) {
            smoke(slot, x + random(-12, 12) * size, y + random(-5, 5) * size, up + random(4, 18) * size, random(16, 28) * size, random(2.2f, 4.5f), delay + random(.2f, .7f), random(.10f, .2f));
        }
    }

    // ---- what the rules report ----

    /** Where a shell hits or leaves: x, y and height. */
    float[] muzzle(Colony.Tank t) {
        return new float[] { ColonyTest.gx(t.x, t.y) + (float) Math.cos(t.angle) * 25, ColonyTest.gy(t.x, t.y, 0) + (float) Math.sin(t.angle) * 17, 8 };
    }

    float[] goal(Colony.Shot s) {
        float up = s.building == null ? 6 : 6 + s.number * 13 % 40;
        return new float[] { ColonyTest.gx(s.x1, s.y1), ColonyTest.gy(s.x1, s.y1, 0) + (s.building == null ? 0 : 6), up };
    }

    @Override
    public void fired(Colony.Shot s) {
        float[] m = muzzle(s.from);
        int slot = view.slot(s.from.x, s.from.y);
        add(BALL, slot, m[0], m[1], m[2], 13, 60, .16f, 0);
        add(BALL, slot, m[0] + (float) Math.cos(s.from.angle) * 6, m[1] + (float) Math.sin(s.from.angle) * 4, m[2], 8, 40, .13f, 0);
        for (int i = 0; i < 2; i++) {
            smoke(slot, m[0], m[1], m[2], random(6, 10), random(.7f, 1.3f), .05f, .5f);
        }
        light(m[0], m[1], 52, .8f, .16f);
    }

    @Override
    public void hit(Colony.Shot s) {
        float[] g = goal(s);
        int slot = s.building == null ? view.slot(s.x1, s.y1) : view.after(number(s.building));
        add(BALL, slot, g[0], g[1], g[2], s.building == null ? 13 : 18, 44, .34f, 0);
        sparks(slot, g[0], g[1], g[2], 5, 55);
        smoke(slot, g[0], g[1], g[2], random(8, 13), random(1, 1.8f), .08f, s.building == null ? .25f : .45f);
        light(g[0], g[1], 60, .9f, .22f);
    }

    @Override
    public void died(Colony.Tank t) {
        float x = ColonyTest.gx(t.x, t.y);
        float y = ColonyTest.gy(t.x, t.y, 0);
        int slot = view.slot(t.x, t.y);
        explosion(slot, x, y, 0, 1, 0);
        add(WAVE, 0, x, y, 0, 30, 190, .55f, 0);
        sparks(slot, x, y, 4, 22, 95);
        light(x, y, 190, 2.4f, .8f);
        burns.add(new float[] { x, y, random(58, 72) });
        last = t;
    }

    /** The dust of a building that is taken down. */
    void dust(Building b) {
        int slot = view.after(number(b));
        for (int i = 0; i < 5 * b.width() * b.height(); i++) {
            float x = b.location.x + random(-.5f, b.width() - .5f);
            float y = b.location.y - random(-.5f, b.height() - .5f);
            Puff p = add(SMOKE, slot, ColonyTest.gx(x, y), ColonyTest.gy(x, y, 0), random(0, 40), random(20, 38), 22, random(1.6f, 4), random(0, .5f));
            p.vx = random(-20, 26);
            p.vy = random(-6, 6);
            p.vup = random(2, 12);
            p.tone = random(.42f, .66f);
        }
    }

    @Override
    public void fell(Building b) {
        int w = b.tileset.normal.width;
        int h = b.tileset.normal.height;
        int slot = view.after(number(b));
        for (int i = 0; i < 11; i++) {
            float x = b.location.x + random(0, w - 1);
            float y = b.location.y - random(0, h - 1);
            explosion(slot, ColonyTest.gx(x, y), ColonyTest.gy(x, y, 0), random(4, 50), random(.8f, 1.5f), i * .3f); // slowly one after the other: no flashing over a large area
        }
        float mx = ColonyTest.gx(b.location.x + (w - 1) / 2f, b.location.y - (h - 1) / 2f);
        float my = ColonyTest.gy(b.location.x + (w - 1) / 2f, b.location.y - (h - 1) / 2f, 0);
        for (int i = 0; i < 90; i++) { // the dust runs out of the ruin on all sides
            float a = random(0, 360);
            float r = random(.5f, 1);
            Puff p = add(SMOKE, slot, mx + MathUtils.cosDeg(a) * r * w * 26, my + MathUtils.sinDeg(a) * r * h * 13, random(0, 12), random(22, 44), 22, random(2.5f, 6), random(.5f, 2.1f));
            p.vx = MathUtils.cosDeg(a) * random(8, 34);
            p.vy = MathUtils.sinDeg(a) * random(4, 17);
            p.vup = random(2, 14);
            p.tone = random(.42f, .66f);
        }
        add(WAVE, 0, mx, my, 0, 120, 420, .9f, .3f);
        sparks(slot, mx, my, 30, 60, 130);
        light(mx, my, 420, 2.2f, 2.6f);
        burns.add(new float[] { mx, my, w * 78 });
        hurt[number(b)] = 1.001f;
    }

    int number(Building b) {
        return view.colony.houses.indexOf(b);
    }

    // ---- time ----

    void update(float dt) {
        for (int i = puffs.size() - 1; i >= 0; i--) {
            Puff p = puffs.get(i);
            p.age += dt;
            if (p.age >= p.life) {
                puffs.set(i, puffs.get(puffs.size() - 1));
                puffs.remove(puffs.size() - 1);
            } else if (p.age > 0) {
                p.x += p.vx * dt;
                p.y += p.vy * dt;
                p.up += p.vup * dt;
                if (p.kind == SPARK) {
                    p.vup -= 190 * dt;
                    if (p.up < 0) { // bounces once or twice
                        p.up = 0;
                        p.vup *= -.35f;
                        p.vx *= .5f;
                        p.vy *= .5f;
                    }
                } else if (p.kind == SMOKE) {
                    p.vx += (9 - p.vx) * dt * .5f; // the wind takes it
                    p.vy -= p.vy * dt * .9f;
                }
            }
        }
        for (Light l : lights) {
            l.age += dt;
        }
        lights.removeIf(l -> l.age >= l.life);
        emit += dt;
        boolean now = emit > .11f;
        emit = now ? 0 : emit;
        for (int n = 0; n < view.colony.houses.size(); n++) {
            Building b = view.colony.houses.get(n);
            if (b.buildProgress < b.type.hitpoints) {
                float want = (float) b.buildProgress / b.type.hitpoints - 1;
                hurt[n] = hurt[n] >= 0 ? want : hurt[n] + (want - hurt[n]) * Math.min(1, dt * 3); // grows without jumps
                if (now && b.enabled && MathUtils.random() < .16f) { // a little dust from the site
                    float x = b.location.x + random(0, b.width() - 1);
                    float y = b.location.y - random(0, b.height() - 1);
                    smoke(view.after(n), ColonyTest.gx(x, y), ColonyTest.gy(x, y, 0), 2, random(9, 15), random(1.5f, 3), 0, random(.42f, .6f));
                }
            } else if (hurt[n] > 1) {
                hurt[n] = Math.min(2, hurt[n] + dt / 3);
            } else {
                hurt[n] = 1 - (float) b.hitpoints / b.type.hitpoints;
            }
            if (now && hurt[n] > .04f && !fires()) { // damaged long ago: a thin thread of smoke
                if (MathUtils.random() < .25f * hurt[n]) {
                    float[] f = fire(n, 0);
                    smoke(view.after(number(b)), f[0], f[1], f[2] + 12, random(9, 14), random(4, 6), 0, random(.05f, .13f));
                }
            } else if (now && hurt[n] > .04f) {
                int slot = view.after(number(b));
                float[] f = fire(n, MathUtils.random(flames(n) - 1));
                float big = Math.min(1, hurt[n]);
                for (int i = 0; i < 1 + 2 * big; i++) { // most of it from three places, so that it rises in columns
                    f = fire(n, MathUtils.random(Math.min(3, flames(n)) - 1));
                    smoke(slot, f[0] + random(-6, 6), f[1], f[2] + 12, random(15, 21) + 15 * big, random(4, 7), 0, random(.05f, .13f));
                    puffs.get(puffs.size() - 1).vup += 8 + 14 * big;
                }
                if (MathUtils.random() < .3f) {
                    Puff p = add(SPARK, slot, f[0], f[1], f[2] + 5, 1.3f, 0, random(.8f, 1.8f), 0);
                    p.vup = random(90, 130);
                    p.vx = random(-6, 14);
                }
            }
        }
        for (Colony.Tank t : view.colony.tanks) {
            if (now && t.hp <= 0 && t.dead < 13 && MathUtils.random() < .6f) {
                smoke(view.slot(t.x, t.y), ColonyTest.gx(t.x, t.y) + random(-6, 6), ColonyTest.gy(t.x, t.y, 0), 8, random(9, 14), random(2.5f, 4.5f), 0, random(.07f, .15f));
            }
        }
    }

    /** Only a battle sets buildings on fire. In a saved game the damage may be days old. */
    boolean fires() {
        return view.colony.target != null;
    }

    /** How many places of a building burn. */
    int flames(int house) {
        return hurt[house] > 1 ? 9 : Math.max(1, Math.min(8, (int) (Math.sqrt(hurt[house]) * 10)));
    }

    /** The i-th burning place of a building: x, y on the ground and height. After the fall they lie in the rubble. */
    float[] fire(int house, int i) {
        ColonyTest.Block b = view.houses[house];
        if (hurt[house] > 1) {
            float s = i * .618f % 1 * .8f + .1f;
            float t = i * .7548777f % 1 * .8f + .1f;
            float x = MathUtils.lerp(b.x0, b.x1, s);
            float y = MathUtils.lerp(b.y0, b.y1, t);
            return new float[] { ColonyTest.gx(x, y), ColonyTest.gy(x, y, 0), 2 };
        }
        float[] p = b.solid.get(i % b.solid.size());
        float ground = b.corners[7];
        return new float[] { b.x + p[0] * b.w, ground, ground - b.y - p[1] * b.h };
    }

    // ---- drawing ----

    void burnt() {
        view.batch.setShader(null);
        for (float[] b : burns) {
            view.batch.setColor(0, 0, 0, .62f);
            view.batch.draw(view.puff, b[0] - b[2] / 2, b[1] - b[2] * .27f, b[2], b[2] * .54f);
            view.batch.draw(view.puff, b[0] - b[2] * .3f, b[1] - b[2] * .15f, b[2] * .6f, b[2] * .3f);
        }
        waves();
    }

    private void waves() {
        for (Puff p : puffs) {
            if (p.kind == WAVE && p.age > 0) {
                float s = p.size + p.grow * (float) Math.sqrt(p.age / p.life);
                fire(1, p.age / p.life, p.seed, 1, p.x - s / 2, p.y - s / 4, s, s / 2);
            }
        }
    }

    /** All that hangs in the air at this place of the drawing order: first the smoke, then what glows. */
    void draw(int slot, float night) {
        for (Puff p : puffs) {
            if (p.slot == slot && p.kind == SMOKE && p.age > 0) {
                float t = p.age / p.life;
                float s = p.size + p.grow * (float) Math.sqrt(t) * 2;
                float a = .9f * Math.min(1, p.age * 6) * (1 - t) * (float) Math.sqrt(1 - t);
                float sun = view.sun() * .75f;
                float k = p.tone * a * 1.6f;
                view.batch.setShader(null);
                view.batch.setColor((view.sky[0] + sun) * k, (view.sky[1] + sun * .95f) * k, (view.sky[2] + sun * .88f) * k, a);
                view.batch.draw(view.smoke[(int) (p.seed * 2.99f)], p.x - s / 2, p.y - p.up - s / 2, s / 2, s / 2, s, s, 1, 1, p.seed * 360 + p.age * 14);
            }
        }
        for (Puff p : puffs) {
            if (p.slot == slot && p.kind == BALL && p.age > 0) {
                float t = p.age / p.life;
                float s = p.size + p.grow * (float) Math.sqrt(t);
                fire(0, t, p.seed, 1, p.x - s / 2, p.y - p.up - s / 2, s, s);
            }
        }
        boolean glow = false;
        for (Puff p : puffs) {
            if (p.slot == slot && p.kind == SPARK && p.age > 0) {
                if (!glow) {
                    view.glow(2.2f, 0);
                    glow = true;
                }
                float k = 1 - p.age / p.life;
                for (int i = 0; i < 3; i++) { // a short tail
                    float back = i * .014f;
                    view.spot(p.x - p.vx * back, p.y - p.up - (p.vy - p.vup) * back, p.size * (1 - i * .2f), k, k * k * .7f, k * k * k * .3f);
                }
            }
        }
    }

    void fire(float kind, float age, float seed, float power, float x, float y, float w, float h) {
        if (view.batch.getShader() != view.fire) {
            view.batch.setShader(view.fire);
            view.fire.setUniformi("u_noise", 3);
            view.fire.setUniformf("u_time", view.seconds);
            float s = view.sun();
            view.fire.setUniformf("u_ambient", view.sky[0] + s, view.sky[1] + s * .9f, view.sky[2] + s * .8f);
        }
        view.batch.setColor(kind, age, seed, power);
        view.batch.draw(view.atlasTexture, x, y, w, h, 0, 1, 1, 0);
    }

    /** The flames of a building, right after its picture. */
    void burning(int house) {
        if (hurt[house] < .04f || !fires()) {
            return;
        }
        for (int i = 0; i < flames(house); i++) {
            float[] f = fire(house, i);
            float s = (22 + i * 11 % 23) * (hurt[house] > 1 ? .95f : .8f + .8f * hurt[house]);
            fire(.5f, .5f, i * .137f % 1, 1, f[0] - s * .75f, f[1] - f[2] - s * 1.05f, s * 1.5f, s * 1.2f);
            fire(.5f, .5f, (i * .137f + .5f) % 1, .9f, f[0] - s * .1f, f[1] - f[2] - s * .55f, s * .8f, s * .7f);
        }
    }

    /** The flames of a destroyed tank. */
    void burning(Colony.Tank t) {
        float k = MathUtils.clamp((13 - (float) t.dead) / 4, 0, 1);
        float x = ColonyTest.gx(t.x, t.y);
        float y = ColonyTest.gy(t.x, t.y, 0);
        for (int i = 0; i < 2 && k > 0; i++) {
            float s = (34 - i * 12) * (.5f + .5f * k);
            fire(.5f, .5f, (float) (t.x * .13 + i * .31) % 1 * .5f + .4f, k, x + (i * 7 - 3) - s * .6f, y - s * (.95f - i * .35f), s * 1.2f, s);
        }
    }

    /** Shells in flight: a short bright line. */
    void shells() {
        view.glow(2.4f, 0);
        for (Colony.Shot s : view.colony.shots) {
            float[] a = muzzle(s.from);
            float[] b = goal(s);
            for (int i = 0; i < 7; i++) {
                float t = (float) (s.age / s.time) - i * .035f;
                if (t > 0) {
                    float k = 1 - i / 7f;
                    view.spot(MathUtils.lerp(a[0], b[0], t), MathUtils.lerp(a[1] - a[2], b[1] - b[2], t), 3.4f * k + .8f, k, k * .75f, k * .35f);
                }
            }
        }
    }

    /** Hands the newest lights to lit.frag, then the glow of the fires. Returns the next free place. */
    int lamps(int n, int end, float night) {
        for (int i = lights.size() - 1; i >= 0 && n < end; i--) {
            Light l = lights.get(i);
            float k = 1 - l.age / l.life;
            n = view.lamp(n, l.x, l.y, l.radius, l.power * k * k, FIRE);
        }
        float power = .12f + .95f * night;
        for (int h = 0; h < hurt.length && n < end; h++) {
            if (hurt[h] > .04f && fires()) {
                ColonyTest.Block b = view.houses[h];
                // breathes slowly: quick flicker over a large area can harm people
                float breath = .85f + .15f * MathUtils.sin(view.seconds * 5 + h) * MathUtils.sin(view.seconds * 3.1f);
                n = view.lamp(n, b.corners[6], b.corners[7] - 12, 150, power * breath * Math.min(1, .3f + hurt[h]), FIRE);
            }
        }
        for (Colony.Tank t : view.colony.tanks) {
            if (t.hp <= 0 && t.dead < 13 && n < end) {
                n = view.lamp(n, ColonyTest.gx(t.x, t.y), ColonyTest.gy(t.x, t.y, 0), 70, power * MathUtils.clamp((13 - (float) t.dead) / 4, 0, 1), FIRE);
            }
        }
        return n;
    }
}
