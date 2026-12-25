package com.example.abyss.mob;

import com.example.abyss.life.Affine;
import com.example.abyss.life.Stage;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.gen.Layer;

/**
 * The Risers: millions of small lit things that go up the shaft at dusk to feed, and sink again at dawn. Where they are and how thick is a formula of the day's clock
 * alone, the same for everybody: those from the deepest set out first, and pass one height after the other. Only the big ones among them are here one by one; the rest
 * is drawn as dust is ({@code render/SwarmRenderer}).
 */
public final class Risers {

    /** How deep they live by day: nothing of them comes from under the sea. */
    public static final double DEEPEST = -9380;
    /** Blocks a second they go up and down in the thick of it. */
    private static final double RISES = 2.1;
    private static final double SINKS = 1.7;
    private static final Anatomy BELL = ThroatBodies.bell();
    private static final int BELLS = 26;
    private static final double WIDE = 84;
    private static final double TALL = 66;

    private final Rig rig = BELL.rig();

    private static double smooth(double from, double to, double x) {
        double t = Math.clamp((x - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Of a day begun at noon: how many hours since. */
    private static double since(double hour) {
        return (hour + 12) % 24;
    }

    /** The hour, counted from noon, when the thick of them passes a height on the way up; and on the way down. */
    private static double up(double y) {
        return 7.35 + 2.6 * Math.clamp(1 + y / 7600, 0, 1);
    }

    private static double down(double y) {
        return 15.6 + 1.7 * Math.clamp(-y / 7600, 0, 1);
    }

    /** How many of them there are at a height at an hour of the day: 0 for none, 1 in the thick of their going up. */
    public static double thick(double y, double hour) {
        if (y < DEEPEST || y > -6) {
            return 0;
        }
        double h = since(hour);
        double u = (h - up(y)) / 0.95;
        double d = (h - down(y)) / 0.8;
        double feeds = 0.26 * smooth(up(y) - 0.4, up(y) + 0.6, h) * (1 - smooth(down(y) - 0.3, down(y) + 0.8, h));
        double all = Math.max(feeds, Math.max(Math.exp(-u * u), 0.7 * Math.exp(-d * d)));
        all *= smooth(-6, -40, y);
        if (y < Layer.THE_THROAT.getYStart() + 60 && y > Layer.THE_THROAT.getYEnd() - 60) {
            all *= 1.5; // they squeeze through
        } else if (y < Layer.UPSIDE_DOWN_FOREST.getYStart()) {
            all *= 0.6;
        }
        return all < 0.02 ? 0 : Math.min(1.4, all);
    }

    /** How far they have gone up by an hour of the day, in blocks: what moves them all, up at dusk and as far down again at dawn. */
    public static double risen(double hour) {
        double h = since(hour);
        // The speed goes up and down softly; this is that, summed up.
        double up = RISES * Day.HOUR * ramp(h, 6.6, 11.3);
        double down = SINKS * Day.HOUR * ramp(h, 14.9, 14.9 + (11.3 - 6.6) * RISES / SINKS);
        return up - down;
    }

    /** The integral of a speed that swells to 1 and dies away between two hours. */
    private static double ramp(double h, double from, double to) {
        double w = to - from;
        double t = Math.clamp((h - from) / w, 0, 1);
        return w * (t - Math.sin(2 * Math.PI * t) / (2 * Math.PI));
    }

    /** How fast they go up just then, in blocks a second; below 0 down. */
    public static double speed(double hour) {
        return (risen((hour + 0.05) % 24) - risen((hour + 23.95) % 24)) / (0.1 * Day.HOUR);
    }

    /** Puts the big ones on the stage that are near who looks. @param holes where none of them go: x, y, z from the world and how wide, four each */
    void show(Stage stage, double cx, double cy, double cz, double hour, double t, float[] holes, int count, Pit pit) {
        double much = thick(cy, hour);
        if (much <= 0) {
            return;
        }
        double risen = risen(hour);
        int many = (int) (BELLS * Math.min(1, much));
        for (int i = 0; i < many; i++) {
            double a = com.example.abyss.life.Sculpt.hash(i, 3, 41);
            double b = com.example.abyss.life.Sculpt.hash(i, 5, 41);
            double c = com.example.abyss.life.Sculpt.hash(i, 7, 41);
            double beat = t * (0.9 + 0.5 * a) + i;
            double px = wrap(a * WIDE + 1.4 * Math.sin(t * 0.13 + i) - cx, WIDE);
            double pz = wrap(b * WIDE + 1.4 * Math.cos(t * 0.11 + i * 2) - cz, WIDE);
            double py = wrap(c * TALL + risen * (0.8 + 0.4 * b) + 0.35 * Math.sin(beat) - cy, TALL);
            float edge = (float) Math.min(1, 4 * (1 - Math.max(Math.hypot(px, pz) / (WIDE / 2), Math.abs(py) / (TALL / 2))));
            if (edge <= 0.05f || pit.blocked(px + cx, py + cy, pz + cz) || pit.blocked(px + cx, py + cy - 0.6, pz + cz)) {
                continue;
            }
            for (int k = 0; k < count; k++) {
                double dx = px + cx - holes[k * 4];
                double dy = py + cy - holes[k * 4 + 1];
                double dz = pz + cz - holes[k * 4 + 2];
                double d = Math.max(0.01, Math.sqrt(dx * dx + dy * dy + dz * dz));
                double r = holes[k * 4 + 3] + 1;
                if (d < r * 1.6) {
                    double off = r + d * 0.375 - d;
                    px += dx / d * off;
                    py += dy / d * off;
                    pz += dz / d * off;
                }
            }
            float s = ThroatBodies.BIG * (0.5f + 0.7f * (float) c) * edge;
            float squeeze = (float) Math.sin(beat);
            Affine at = rig.at[0].stand((float) px, (float) py, (float) pz, i * 1.7f, s).pitch(0.25f * (float) Math.sin(t * 0.3 + i)).roll(0.2f * (float) Math.cos(t * 0.23 + i));
            at.scale(1 + 0.07f * squeeze);
            rig.joint(1).pitch(0.18f * (float) Math.sin(beat - 0.9)).roll(0.12f * (float) Math.cos(beat * 0.7));
            stage.add(BELL.figure(), BELL.figure().colours(), px * px + py * py + pz * pz < 15 * 15 ? 0 : 1, rig.at, 1, (float) px, (float) py, (float) pz, 1.6f);
        }
    }

    private static double wrap(double v, double tile) {
        return v - tile * Math.floor(v / tile + 0.5);
    }
}
