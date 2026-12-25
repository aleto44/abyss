package com.example.abyss.art;

import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.sound.Sound;

import java.util.HashMap;
import java.util.Map;

/** A whole wind let out of a Bottle of Breath at once: it goes the way whoever let it out looks, and takes along what stands in it; and pushes them back as hard. */
public final class Gale implements Going {

    private static final double LASTS = 1.25;

    private final Field field;
    private final User by;
    private final double x;
    private final double y;
    private final double z;
    private final float[] ray;
    private final double full;
    private final double far;
    private double t;
    private final Map<Object, Boolean> met = new HashMap<>();

    /** @param full how much wind was in it, 0 to 1 */
    public Gale(Field field, User by, double full) {
        this.field = field;
        this.by = by;
        this.full = full;
        ray = by.looks();
        far = 6 + 12 * full;
        x = by.x();
        y = by.y() + by.eyes() - 0.2;
        z = by.z();
        hand = by.hand().clone();
        field.heard(Sound.GUST, x, y, z, 1, 0.85f);
        field.heard(Sound.SWISH, x, y, z, 1, 0.4f);
        by.pushed(-ray[0] * 11 * full, -ray[1] * 13 * full, -ray[2] * 11 * full);
    }

    public Field field() {
        return field;
    }

    private final double[] hand;

    @Override
    public boolean tick(float dt) {
        t += dt;
        double front = far * Math.min(1, t / 0.45);
        for (Being b : field.near(x + ray[0] * far / 2, y + ray[1] * far / 2, z + ray[2] * far / 2, far * 0.62)) {
            if (b.self() == by.self() || met.containsKey(b.self())) {
                continue;
            }
            double k = in(b.x(), b.y() + b.tall() / 2, b.z(), front);
            if (k > 0 && field.free(x, y, z, way(b), Math.max(0.1, b.distance(x, y, z))) >= b.distance(x, y, z) - 0.5) {
                met.put(b.self(), true);
                double v = (7 + 13 * full) * k;
                b.flings(ray[0] * v, ray[1] * v + 2.2 + 3 * full * k, ray[2] * v, 0.8);
            }
        }
        field.gusts(x, y, z, ray, front, full);
        return t < LASTS;
    }

    private float[] way(Being b) {
        double dx = b.x() - x;
        double dy = b.y() + b.tall() / 2 - y;
        double dz = b.z() - z;
        double n = Math.max(1e-3, Math.sqrt(dx * dx + dy * dy + dz * dz));
        return new float[]{(float) (dx / n), (float) (dy / n), (float) (dz / n)};
    }

    /** How hard it blows somewhere, 0 to 1: a cone, weaker further off. */
    private double in(double px, double py, double pz, double front) {
        double dx = px - x;
        double dy = py - y;
        double dz = pz - z;
        double a = dx * ray[0] + dy * ray[1] + dz * ray[2];
        if (a < 0.1 || a > front) {
            return 0;
        }
        double off = Math.sqrt(Math.max(0, dx * dx + dy * dy + dz * dz - a * a));
        return off > 0.9 + a * 0.35 ? 0 : 1 - 0.6 * a / far;
    }

    private static final Dots AIR = new Dots(0xdfeaf2, 0.12f);
    /** What it picks up off the ground. */
    private static final Dots DUST = new Dots(0x8d8a62, 0);

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        shows(stage, AIR, 0, 460, cx, cy, cz);
        shows(stage, DUST, 460, 630, cx, cy, cz);
    }

    private void shows(Stage stage, Dots of, int from, int to, double cx, double cy, double cz) {
        of.begin(stage);
        double level = Math.max(1e-3, Math.hypot(ray[0], ray[2]));
        double sx = -ray[2] / level;
        double sz = ray[0] / level;
        for (int i = from; i < to; i++) {
            double late = 0.75 * Math.pow(Sculpt.hash(i, 4, 2), 1.4); // hardest at first, and then it runs out
            double k = (t - late) / 0.5;
            if (k < 0 || k > 1) {
                continue;
            }
            double a = 0.35 + far * k;
            double w = Sculpt.hash(i, 1, 2) * 6.283 + a * 0.35; // it turns as it goes
            double r = (0.02 + a * 0.33) * Math.sqrt(Sculpt.hash(i, 2, 2));
            double ox = sx * Math.cos(w) * r;
            double oy = Math.sin(w) * r;
            double oz = sz * Math.cos(w) * r;
            // Tiny where it comes out, and never big: it is air, with a little dust in it.
            float size = (float) ((0.011 + 0.04 * Math.min(1, a / 4)) * (1 - k * 0.6) * (0.5 + Sculpt.hash(i, 3, 2)));
            double on = Math.min(1, a / 3); // from the hand to where they aim
            of.dot(hand[0] + (x - hand[0]) * on + ray[0] * a + ox - cx, hand[1] + (y - hand[1]) * on + ray[1] * a + oy - cy, hand[2] + (z - hand[2]) * on + ray[2] * a + oz - cz, size);
        }
        of.end();
    }
}
