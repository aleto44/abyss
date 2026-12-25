package com.example.abyss.life;

import com.example.abyss.item.Kind;
import com.example.abyss.life.Sculpt.Paint;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.example.abyss.life.ExtrasRig.ease;
import static com.example.abyss.life.ExtrasRig.minus;
import static com.example.abyss.life.ExtrasRig.mix;
import static com.example.abyss.life.ExtrasRig.plus;
import static com.example.abyss.life.ExtrasRig.unit;
import static com.example.abyss.life.ExtrasRig.way;
import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/**
 * A scorpion's tail from the small of the back: seven plated segments and a bulb with a sting. It hangs while it is small, and curls up behind them once it is strong
 * enough. A strike takes its point to a place and back, and the segments follow.
 */
final class ExtrasTail {

    private static final int INK = 0x1d1b22, MAROON = 0x6a2f2f, RED = 0x7e2430, BULB = 0xa5323b, CREAM = 0xefe3c8, DROP = glow(0xd8ff7a, 0.7f);
    private static final int SEGMENTS = 7, PIECES = SEGMENTS + 1;
    /** Where its joints are when it is grown in and rests, as the hips have it: the workshop's drawing. */
    private static final float[][] CURLED = {{0, 28, -5}, {0, 23, -13}, {1, 20, -23}, {4, 24, -33}, {8, 34, -39}, {10, 46, -38}, {10, 57, -31}, {8, 63, -21}};
    /** Which way each segment goes while the tail is too weak to be held up; the last is the bulb's. */
    private static final float[][] HANGS = {{0, -0.7f, -0.75f}, {0.03f, -0.9f, -0.5f}, {0.06f, -0.95f, -0.35f}, {0.1f, -0.8f, -0.6f},
            {0.14f, -0.35f, -0.9f}, {0.14f, 0.25f, -0.95f}, {0.1f, 0.75f, -0.65f}, {0, 1, 0.1f}};
    private static final float[] POINTS = {0.04f, 0.1f, 1};
    /** How long the bulb is with its sting, and how thick the tail at its root. */
    private static final float BULBS = 16.5f, WIDE = 4;

    private static final Map<Integer, Figure> MADE = new ConcurrentHashMap<>();
    private static final Affine[] AT = Extras.places(PIECES);

    private ExtrasTail() {
    }

    static Figure figure(Outfit o) {
        return MADE.computeIfAbsent(Extras.step(o.grown(Kind.STING)), ExtrasTail::make);
    }

    private static float size(float g) {
        return 0.2f + 0.8f * (float) Math.pow(g, 0.9);
    }

    private static float length(int i) {
        return i == SEGMENTS ? BULBS : ExtrasRig.far(minus(CURLED[i + 1], CURLED[i]));
    }

    private static Figure make(int step) {
        float g = step / (float) Outfit.STEPS;
        float k = size(g);
        float thick = 0.3f + 0.7f * g;
        Sculpt q = new Sculpt();
        for (int i = 0; i < SEGMENTS; i++) {
            q.joint(0, 0, 0);
            segment(q, i, length(i) * k, thick);
        }
        q.joint(0, 0, 0);
        bulb(q, k, 0.35f + 0.65f * g, g);
        return q.finish(Look.CUBE);
    }

    /** Two rings of plate, each wider where the next goes into it, with a thorn at either side. */
    private static void segment(Sculpt q, int i, float n, float thick) {
        Paint plate = (x, y, z) -> noise(x * 0.7f, (y + i * 9) * 0.7f, z * 0.7f) > 0.56f ? RED : MAROON;
        q.put(rod(0, 0, 0, 0, n, 0, Math.max(0.6f, (WIDE - 1.9f - i * 0.17f) * thick)), INK);
        for (int r = 0; r < 2; r++) {
            float wide = (WIDE - (i + r * 0.5f) / SEGMENTS * 1.7f) * thick;
            float from = n * r / 2;
            float half = n / 2;
            q.put(field(-6, from, -6, 6, from + half, 6, (x, y, z) -> {
                float h = (y - from) / half;
                return Math.hypot(x / 1.12f, z) < wide * (0.8f + 0.2f * h) && h < 0.93f;
            }), (x, y, z) -> (y - from) / half > 0.72f ? INK : plate.at(x, y, z));
            for (int s = -1; s <= 1 && thick > 0.5f; s += 2) {
                q.put(rod(s * wide * 1.02f, from + half * 0.55f, 0, s * (wide * 1.1f + 1.7f * thick), from + half * 0.95f, -0.6f, 0.75f * thick, 0.45f), INK);
            }
        }
    }

    private static void bulb(Sculpt q, float k, float thick, float g) {
        Paint skin = (x, y, z) -> noise(x * 0.6f, y * 0.6f, z * 0.6f) > 0.6f ? MAROON : BULB;
        q.put(rod(0, 0, 0, 0, 3 * k, 0, 2 * thick, 1.8f * thick), INK);
        q.put(egg(0, 5 * k, 0, 3.7f * thick, 4.4f * k, 3.8f * thick), skin);
        q.put(rod(0, 8.4f * k, -0.4f, 0, 12.6f * k, 0.4f * k, 1.7f * thick, 1.1f * thick), CREAM);
        q.put(rod(0, 12.6f * k, 0.4f * k, 0, BULBS * k, 2.6f * k, 1.1f * thick, 0.45f), INK);
        if (g > 0.85f) {
            q.put(ball(0, BULBS * k + 0.4f, 2.8f * k, 0.72f), DROP);
        }
    }

    static void show(Stage stage, Outfit o, Affine[] at, Extras.Doing doing, int lod, float x, float y, float z, float open) {
        float g = Extras.step(o.grown(Kind.STING)) / (float) Outfit.STEPS;
        Affine hips = at[Look.HIPS];
        float unit = Wield.scale(hips);
        float k = size(g);
        float[] root = ExtrasRig.onHips(at, 0, 28, -4.4f);
        float[][] d = rests(hips, doing, g);
        if (doing.sting >= 0 && doing.sting < 1) {
            strikes(d, root, new float[]{x + doing.stung[0], y + doing.stung[1], z + doing.stung[2]}, hips, k * unit, doing.sting);
        }
        float[][] p = new float[PIECES + 1][];
        p[0] = root;
        for (int i = 0; i < PIECES; i++) {
            p[i + 1] = plus(p[i], d[i], length(i) * k * unit);
            if (i < SEGMENTS) {
                p[i + 1] = off(p[i + 1], hips, i);
                p[i + 1][1] = Math.max(p[i + 1][1], y + (WIDE - i * 0.25f) * unit * (0.3f + 0.7f * g)); // it lies on the ground, not in it
            }
            ExtrasRig.bone(AT[i], p[i], p[i + 1], length(i) * k, unit, i < SEGMENTS ? way(hips, 0, 0.7f, 0.7f) : way(hips, -0.1f, -1, 0.6f));
        }
        Figure f = figure(o);
        stage.add(f, f.colours(), lod, AT, open, x, y + 1, z, 3.4f);
    }

    /** How far it holds itself up by then. */
    private static float up(float g) {
        return ExtrasRig.ramp(g, 0.12f, 0.7f);
    }

    /** Which way its pieces go as it rests, swaying from the root on, each a moment after the one before. */
    private static float[][] rests(Affine hips, Extras.Doing doing, float g) {
        float t = doing.seconds;
        float[][] d = new float[PIECES][];
        for (int i = 0; i < PIECES; i++) {
            float[] e = mix(HANGS[i], unit(i < SEGMENTS ? minus(CURLED[i + 1], CURLED[i]) : POINTS), up(g));
            float side = (0.03f + 0.028f * i) * (float) Math.sin(t * 0.9f - i * 0.55f) - 0.03f * i * doing.sways();
            float rise = (0.02f + 0.014f * i) * (float) Math.sin(t * 0.63f - i * 0.4f + 1);
            d[i] = unit(way(hips, e[0] + side, e[1] + rise, e[2]));
        }
        return d;
    }

    /** How far out a strike is: there in no time, and slowly back. */
    private static float out(float t) {
        float in = 1 - Math.max(0, t) / 0.24f;
        return t < 0.24f ? 1 - in * in * in : t < 0.38f ? 1 : 1 - ease((t - 0.38f) / 0.56f);
    }

    /**
     * Turns its pieces towards a strike. Out, they lie on an arc that ends at the place: from behind the pack on to what is behind them, and round their side to what
     * is before them. If that is so near that the arc would be a loop the plates slide into each other. The root goes first, and the rest follows like a whip.
     */
    private static void strikes(float[][] d, float[] root, float[] goal, Affine hips, float size, float t) {
        float[] l = ExtrasRig.as(hips, goal[0] - root[0], goal[1] - root[1], goal[2] - root[2]);
        float side = l[0] < 0 ? -1 : 1;
        float ahead = ExtrasRig.ramp(l[2], -8, 8);
        int first = ahead > 0.5f ? 0 : 2;
        if (first > 0) {
            d[1] = unit(mix(d[1], unit(minus(goal, root)), 0.45f * out(t)));
            root = plus(plus(root, d[0], length(0) * size), d[1], length(1) * size);
        }
        float all = 0;
        for (int i = first; i < PIECES; i++) {
            all += length(i) * size;
        }
        float[] to = minus(goal, root);
        float far = ExtrasRig.far(to) / all;
        float tight = Math.clamp(far / 0.7f, 0.6f, 1f);
        float loop = 1 - ExtrasRig.ramp(far, 0.3f, 0.7f);
        float half = bent(Math.min(0.999f, far / tight));
        float[] aloft = way(hips, side * (0.12f + 1.2f * Math.max(ahead, loop)), 1 - 0.4f * ahead, -0.3f * (1 - ahead));
        to = unit(to);
        aloft = unit(plus(aloft, to, -ExtrasRig.dot(aloft, to)));
        float gone = 0;
        for (int i = first; i < PIECES; i++) {
            float n = length(i) * size / all;
            float a = half * (1 - 2 * gone - n);
            gone += n;
            float[] e = plus(plus(new float[3], to, (float) Math.cos(a)), aloft, (float) Math.sin(a));
            float out = out(t - 0.05f * i / PIECES);
            d[i] = unit(plus(mix(d[i], e, out), aloft, 0.5f * out * (1 - out)));
            for (int k = 0; k < 3; k++) {
                d[i][k] *= 1 + (tight - 1) * out;
            }
        }
    }

    /** Half the angle an arc goes round whose ends are this far apart, of its length. */
    private static float bent(float chord) {
        float low = 0;
        float high = (float) Math.PI;
        for (int i = 0; i < 18; i++) {
            float mid = (low + high) / 2;
            if (Math.sin(mid) / mid > chord) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return Math.min(low, 2.5f);
    }

    /** Keeps a joint of it out of the body. */
    private static float[] off(float[] p, Affine hips, int i) {
        float[] l = ExtrasRig.as(hips, p[0] - hips.x, p[1] - hips.y, p[2] - hips.z);
        float r = (float) Math.hypot(l[0], l[2] + 2);
        if (i < 2 || r > 12 || l[1] < -22 || l[1] > 32) {
            return p;
        }
        float by = (12 - r) / Math.max(0.5f, r);
        return ExtrasRig.go(p, hips, l[0] * by, 0, (l[2] + 2) * by);
    }
}
