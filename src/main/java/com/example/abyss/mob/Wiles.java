package com.example.abyss.mob;

import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Footing;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.sound.Sound;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** What somebody can put in the way of what lives down there: thorns, a stone that skips, a bone to fight over, and thunder. It is the world's, whoever threw it. */
final class Wiles {

    /** How fast a stone goes from one to the next, and how fast bodies fall. */
    private static final double SKIP_SPEED = 15;
    private static final double GRAVITY = 30;
    /** Seconds a thicket takes to come up, and to wither. */
    private static final float GROWS = 0.7f;
    private static final float WITHERS = 2.5f;

    /** A stone on its way. */
    private static final class Skipping {
        int skips;
        Mob last;
        Quarry by;
        double vx;
        double vz;
        float since;
    }

    /** One stem of a thicket, where it stands and how large it gets. */
    private record Stem(double x, double y, double z, float yaw, float size, float late, int which) {
    }

    private static final class Thicket {
        double x;
        double y;
        double z;
        double born;
        double until;
        double pricks;
        final List<Stem> stems = new ArrayList<>();
    }

    private final Pit pit;
    private final Random random = new Random(5);
    private final Map<Loose, Skipping> stones = new IdentityHashMap<>();
    private final Map<Loose, Double> seeds = new IdentityHashMap<>();
    private final Map<Loose, Thicket> thickets = new IdentityHashMap<>();
    private float asks;

    Wiles(Pit pit) {
        this.pit = pit;
    }

    // ------------------------------------------------------------------ what is thrown

    void thrown(Loose l, Quarry by) {
        if (l.item.kind() == Kind.QUICKTHORN) {
            seeds.put(l, pit.age);
        } else if (l.item.kind() == Kind.SKIPSTONE) {
            Skipping s = new Skipping();
            s.by = by;
            s.vx = l.vx;
            s.vz = l.vz;
            stones.put(l, s);
        }
    }

    void tick(float dt) {
        List<Loose> lying = pit.keeper.lying();
        for (Iterator<Map.Entry<Loose, Double>> it = seeds.entrySet().iterator(); it.hasNext(); ) {
            Loose l = it.next().getKey();
            if (!lying.contains(l)) {
                it.remove();
            } else if (l.onGround || l.rests() || pit.blocked(l.x + Math.signum(l.vx) * 0.3, l.y + 0.1, l.z)) {
                it.remove();
                grows(l);
            }
        }
        for (Iterator<Map.Entry<Loose, Skipping>> it = stones.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Loose, Skipping> e = it.next();
            if (!lying.contains(e.getKey()) || skips(e.getKey(), e.getValue(), dt)) {
                it.remove();
            }
        }
        for (Iterator<Map.Entry<Loose, Thicket>> it = thickets.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Loose, Thicket> e = it.next();
            Thicket h = e.getValue();
            if (!lying.contains(e.getKey())) {
                h.until = Math.min(h.until, pit.age); // the seed is gone, and the rest goes with it
            }
            if (pit.age > h.until + WITHERS) {
                it.remove();
            } else {
                pricks(h);
            }
        }
        asks -= dt;
        if (asks <= 0) {
            asks = 0.4f;
            for (Loose l : lying) {
                if (l.item.kind() == Kind.BONE_OF_CONTENTION && l.rests()) {
                    tempts(l);
                }
            }
        }
    }

    // ------------------------------------------------------------------ thorns

    private void grows(Loose l) {
        Thicket h = new Thicket();
        h.x = l.x;
        h.y = l.y;
        h.z = l.z;
        h.born = pit.age;
        h.until = pit.age + Numbers.THORN_LASTS;
        for (int i = 0; i < 15; i++) {
            double a = i * 2.4 + random.nextDouble() * 0.7;
            double d = i == 0 ? 0 : Numbers.THORN_WIDE * 0.86 * Math.sqrt(i / 15.0);
            double x = l.x + Math.cos(a) * d;
            double z = l.z + Math.sin(a) * d;
            double g = Footing.ground(pit.world, x, l.y + 0.1, z, 1, 2);
            if (!Double.isNaN(g)) {
                h.stems.add(new Stem(x, g, z, random.nextFloat() * 6.28f, (0.75f + 0.5f * random.nextFloat()) * (float) (1.15 - 0.3 * d / Numbers.THORN_WIDE), (float) (d * 0.16) + random.nextFloat() * 0.15f, i % BRIARS));
            }
        }
        thickets.put(l, h);
        pit.keeper.sound(Sound.THORNS_GROW, l.x, l.y + 0.5, l.z, 1, 1);
        pit.bits.burst(l.x, l.y + 0.4, l.z, Bits.THORN, 14, 3, random);
    }

    private void pricks(Thicket h) {
        if (pit.age < h.pricks || pit.age > h.until) {
            return;
        }
        h.pricks = pit.age + 0.6;
        for (Mob m : List.copyOf(pit.mobs())) {
            if (in(h, m.x, m.y, m.z, m.wide()) && !m.dead && !m.wings && Math.hypot(m.vx, m.vz) > 0.25) {
                m.hurt(Numbers.THORN_HARM * 0.6f, h.x - m.x, h.z - m.z, null);
                pit.keeper.sound(Sound.THORNS_TEAR, m.x, m.y + 0.5, m.z, 0.8f, 0.9f + random.nextFloat() * 0.2f);
            }
        }
    }

    private static boolean in(Thicket h, double x, double y, double z, double wide) {
        double r = Numbers.THORN_WIDE + wide * 0.6;
        return (x - h.x) * (x - h.x) + (z - h.z) * (z - h.z) < r * r && y > h.y - 1.6 && y < h.y + 1.3;
    }

    /** How fast one gets on there, of how fast they would. */
    float pace(double x, double y, double z) {
        for (Thicket h : thickets.values()) {
            if (pit.age < h.until && in(h, x, y, z, 0)) {
                return Numbers.THORN_PACE;
            }
        }
        return 1;
    }

    // ------------------------------------------------------------------ a stone that skips

    /** Whether it has done with it. */
    private boolean skips(Loose l, Skipping s, float dt) {
        s.since += dt;
        for (Mob m : pit.mobs()) {
            if (m == s.last || m.dead || !m.solid() || m.gone()) {
                continue;
            }
            if (Math.hypot(m.x - l.x, m.z - l.z) < m.wide() + 0.3 && l.y > m.y - 0.3 && l.y < m.y + m.tall() + 0.25) {
                float harm = Numbers.SKIP_HARM + Numbers.SKIP_MORE * s.skips;
                s.last = m;
                m.hurt(harm, s.vx, s.vz, s.by);
                return on(l, s);
            }
        }
        double now = Math.hypot(l.vx, l.vz);
        boolean met = l.onGround || l.rests() || now < 0.5 * Math.hypot(s.vx, s.vz);
        if (met && s.since > 0.05f) {
            s.last = s.skips % 2 == 0 ? s.last : null; // off the ground it finds the same one again
            return on(l, s);
        }
        return false;
    }

    private boolean on(Loose l, Skipping s) {
        s.since = 0;
        pit.keeper.sound(Sound.STONE_SKIPS, l.x, l.y, l.z, Math.min(1, 0.55f + 0.07f * s.skips), 0.85f + 0.09f * s.skips);
        pit.bits.burst(l.x, l.y + 0.1, l.z, Bits.SPARK, 3 + s.skips, 2, random);
        if (++s.skips > Numbers.SKIPS) {
            l.vx *= 0.2f;
            l.vz *= 0.2f;
            return true;
        }
        Mob to = null;
        double least = Numbers.SKIPS_FAR;
        for (Mob m : pit.mobs()) {
            double d = Math.sqrt((m.x - l.x) * (m.x - l.x) + (m.y - l.y) * (m.y - l.y) + (m.z - l.z) * (m.z - l.z));
            if (m != s.last && d < least && !m.dead && m.solid() && !m.gone() && pit.clear(l.x, l.y + 0.35, l.z, m.x, m.y + m.tall() * 0.6, m.z)) {
                least = d;
                to = m;
            }
        }
        l.lift(l.y + 0.05);
        l.onGround = false;
        if (to != null) {
            double takes = Math.max(0.12, least / SKIP_SPEED);
            l.vx = (float) ((to.x + to.vx * takes - l.x) / takes);
            l.vz = (float) ((to.z + to.vz * takes - l.z) / takes);
            l.vy = (float) ((to.y + to.tall() * 0.55 - l.y) / takes + GRAVITY / 2 * takes);
        } else {
            // Nobody to go to: on, a little aside, or back from what it struck.
            double v = Math.max(1, Math.hypot(s.vx, s.vz));
            double a = Math.atan2(s.vz, s.vx) + (random.nextDouble() - 0.5) * 0.5;
            if (pit.blocked(l.x + Math.cos(a) * 0.5, l.y + 0.2, l.z + Math.sin(a) * 0.5)) {
                a += Math.PI;
            }
            v = Math.min(v, 9) * 0.86;
            l.vx = (float) (Math.cos(a) * v);
            l.vz = (float) (Math.sin(a) * v);
            l.vy = 4.6f;
        }
        s.vx = l.vx;
        s.vz = l.vz;
        return false;
    }

    // ------------------------------------------------------------------ a bone, and thunder

    private void tempts(Loose bone) {
        for (Mob m : pit.mobs()) {
            double d = Math.sqrt((m.x - bone.x) * (m.x - bone.x) + (m.y - bone.y) * (m.y - bone.y) + (m.z - bone.z) * (m.z - bone.z));
            if (d < Numbers.BONE_FAR && m.covets() && !m.dead && m.dazed <= 0 && pit.fooled.add(Pit.slot(m))) {
                m.tempted(bone);
            }
        }
    }

    void thunder(double x, double y, double z, double dx, double dy, double dz) {
        for (Mob m : List.copyOf(pit.mobs())) {
            double ox = m.x - x;
            double oy = m.y + m.tall() * 0.5 - y;
            double oz = m.z - z;
            double d = Math.max(0.1, Math.sqrt(ox * ox + oy * oy + oz * oz));
            if (d > Numbers.THUNDER_FAR || m.dead || d > 1.5 && (ox * dx + oy * dy + oz * dz) / d < 0.45) {
                continue;
            }
            float near = (float) (1 - d / (Numbers.THUNDER_FAR * 1.4));
            m.hurt(12 * near, ox, oz, null);
            if (!m.dead) {
                m.dazes(Numbers.THUNDER_DAZES, (float) (ox / d) * 15 * near, 5 * near, (float) (oz / d) * 15 * near);
            }
        }
        for (int i = 0; i < 70; i++) {
            double a = random.nextGaussian() * 0.35;
            double up = random.nextGaussian() * 0.22;
            double c = Math.cos(a);
            double s = Math.sin(a);
            double tx = dx * c - dz * s;
            double tz = dz * c + dx * s;
            double far = 3 + random.nextDouble() * 9;
            pit.bits.draw(x + tx * 0.6, y - 0.2, z + tz * 0.6, x + tx * far, y - 0.2 + (dy + up) * far, z + tz * far, 0.25f + random.nextFloat() * 0.3f, Bits.STORM[i % Bits.STORM.length]);
        }
        pit.keeper.sound(Sound.THUNDER, x, y, z, 1, 1);
    }

    // ------------------------------------------------------------------ being seen

    private static final int BRIARS = 3;
    private static final Figure[] BRIAR = new Figure[BRIARS];
    private static final int[] WOOD = {0x4f3423, 0x5c3b25, 0x6d4a35};
    private final Affine[] at = {new Affine()};

    static void all() {
        for (int i = 0; i < BRIARS; i++) {
            briar(i);
        }
    }

    /** Bent stems that come up out of one root and down again, thorns all along them. */
    static synchronized Figure briar(int which) {
        if (BRIAR[which] == null) {
            Sculpt q = new Sculpt();
            q.joint(0, 0, 0);
            Random r = new Random(which * 31 + 3);
            for (int i = 0; i < 5; i++) {
                double a = i * 1.257 + r.nextDouble();
                float high = 15 + r.nextFloat() * 12;
                float out = 9 + r.nextFloat() * 8;
                float px = 0;
                float py = -3;
                float pz = 0;
                for (int k = 1; k <= 9; k++) {
                    double t = k / 9.0;
                    float x = (float) (Math.cos(a + t * 0.8) * out * t);
                    float z = (float) (Math.sin(a + t * 0.8) * out * t);
                    float y = (float) (high * Math.sin(t * 2.5));
                    q.put(Sculpt.rod(px, py, pz, x, y, z, 1.25f - 0.09f * k, 1.16f - 0.09f * k), WOOD[(i + k / 4) % 3]);
                    double b = k * 2.1 + i;
                    float n = 2.6f + r.nextFloat() * 1.5f;
                    q.put(Sculpt.rod(x, y, z, x + (float) Math.cos(b) * n, y + (float) (Math.sin(b * 1.3) * n * 0.8), z + (float) Math.sin(b) * n, 0.75f, 0.35f), 0xcbb78f);
                    if (k % 3 == 1) {
                        q.put(Sculpt.egg(x - (float) Math.cos(b) * 1.7f, y + 1, z - (float) Math.sin(b) * 1.7f, 1.5f, 0.6f, 1.2f), k % 2 == 0 ? 0x6b8c3b : 0x557330);
                    }
                    px = x;
                    py = y;
                    pz = z;
                }
            }
            BRIAR[which] = q.finish(1);
        }
        return BRIAR[which];
    }

    void show(Stage stage, double cx, double cy, double cz) {
        for (Thicket h : thickets.values()) {
            double old = pit.age - h.born;
            double ends = (pit.age - h.until) / WITHERS;
            for (Stem s : h.stems) {
                float up = (float) Math.clamp((old - s.late) / GROWS, 0, 1);
                up = up * (2 - up) * (ends <= 0 ? 1 : (float) Math.max(0, 1 - ends));
                if (up <= 0.02f) {
                    continue;
                }
                float x = (float) (s.x - cx);
                float y = (float) (s.y - cy);
                float z = (float) (s.z - cz);
                Figure f = briar(s.which);
                int lod = x * x + y * y + z * z < 20 * 20 ? 0 : 1;
                if (stage.sees(f, lod, x, y, z, 1.6f)) {
                    at[0].stand(x, y, z, s.yaw, s.size * up / 26);
                    stage.add(f, f.colours(), lod, at, 1, x, y, z, 1.6f);
                }
            }
        }
    }
}
