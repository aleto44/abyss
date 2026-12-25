package com.example.abyss.life;

import com.example.abyss.item.Kind;
import com.example.abyss.life.Sculpt.Form;
import com.example.abyss.life.Sculpt.Paint;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.example.abyss.life.ExtrasRig.cross;
import static com.example.abyss.life.ExtrasRig.dot;
import static com.example.abyss.life.ExtrasRig.plus;
import static com.example.abyss.life.ExtrasRig.unit;
import static com.example.abyss.life.ExtrasRig.way;
import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/**
 * Mantis arms: shell over the forearms, and a blade of bone on a hinge at each wrist. It is far longer than the forearm, so it lies folded twice, as a mantis folds
 * its forelegs: back to the elbow, and from there forward again. A strike opens both hinges at once.
 */
final class ExtrasBlades {

    private static final int SHELL = 0x8fa06a, SHELLDARK = 0x6d7d4e, CREAM = 0xefe3c8, BONE = 0xd8ccb0;
    /** How long the blade is, and where its second hinge is, in units. */
    private static final float LONG = 31, HALF = 14.5f;
    private static final int PIECES = 3;
    private static final Map<Integer, Figure> MADE = new ConcurrentHashMap<>();
    private static final Affine[] AT = Extras.places(PIECES * 2);

    private ExtrasBlades() {
    }

    static Figure figure(Outfit o) {
        return MADE.computeIfAbsent(Extras.step(o.grown(Kind.MANTIS_ARMS)), ExtrasBlades::make);
    }

    private static float long_(float g) {
        return 0.2f + 0.8f * g;
    }

    /** How far the middle of the blade is off the straight line at a place along it: it bends like a sickle. */
    private static float bow(float h) {
        return (float) Math.sin(Math.max(0, h) / LONG * 2.4f) * 4.6f;
    }

    private static Figure make(int step) {
        float g = step / (float) Outfit.STEPS;
        Sculpt q = new Sculpt();
        for (int s = 1; s >= -1; s -= 2) {
            q.joint(s * 8.6f, 34, 0.4f);
            sleeve(q, s, g);
            q.joint(0, 0, 0);
            blade(q, g, 0);
            q.joint(0, 0, 0);
            blade(q, g, 1);
        }
        return q.finish(Look.CUBE);
    }

    /** Which way the shell and the hinge are from the bone of a forearm, as it was made: outside and ahead. */
    private static float[] outer(int s) {
        float[] d = along(s);
        float[] w = {s * 0.4f, -0.7f, 0.5f};
        return unit(plus(w, d, -dot(w, d)));
    }

    private static float[] along(int s) {
        return unit(new float[]{s * 0.6f, -8.4f, 1.2f});
    }

    private static void sleeve(Sculpt q, int s, float g) {
        float[] d = along(s);
        float[] w = outer(s);
        float[] n = cross(d, w);
        float[] c = {s * 9.2f, 25.6f, 1.6f};
        float from = -1.5f - 8 * Math.min(1, g * 1.4f);
        Paint shell = (x, y, z) -> noise(x * 0.5f, y * 0.35f, z * 0.5f) > 0.55f ? SHELLDARK : SHELL;
        q.put(field(s * 9 - 5, 21, -5, s * 9 + 5, 37, 8, (x, y, z) -> {
            float[] p = {x - c[0], y - c[1], z - c[2]};
            float h = dot(p, d);
            float v = dot(p, w);
            float k = dot(p, n);
            // In plates, each over the next.
            float r = 2.35f + 0.45f * g + 0.3f * (float) Math.abs(((h + 12) / 2.8f) % 1);
            return h > from && h < 0.8f && Math.hypot(v, k) < r && v > 0.5f - 0.8f * g;
        }), (x, y, z) -> {
            float h = (x - c[0]) * d[0] + (y - c[1]) * d[1] + (z - c[2]) * d[2];
            return ((h + 12) / 2.8f) % 1 > 0.74f ? SHELLDARK : shell.at(x, y, z);
        });
        float[] hinge = hinge(s, g);
        q.put(ball(hinge[0], hinge[1], hinge[2], 1.2f + 0.7f * g), SHELLDARK);
        for (int i = 0; i < 3 && g > 0.35f + i * 0.2f; i++) {
            float h = -7.6f + 2.4f * i;
            float side = i % 2 == 0 ? 1.5f : -1.5f;
            float[] a = plus(plus(plus(c, d, h), w, 2), n, side);
            float[] b = plus(plus(plus(c, d, h - 1.6f), w, 3.6f), n, side * 1.6f);
            q.put(rod(a[0], a[1], a[2], b[0], b[1], b[2], 0.75f, 0.45f), SHELLDARK);
        }
    }

    private static float[] hinge(int s, float g) {
        float[] d = along(s);
        float[] w = outer(s);
        float out = 1.7f + 0.9f * g;
        return new float[]{s * 9.2f - d[0] * 0.4f + w[0] * out, 25.6f - d[1] * 0.4f + w[1] * out, 1.6f - d[2] * 0.4f + w[2] * out};
    }

    /** Half of the blade, along y from its hinge, its back towards +z: 0 the one at the wrist, 1 the one with the point. */
    private static void blade(Sculpt q, float g, int half) {
        float k = long_(g);
        float from = half == 0 ? 0 : HALF;
        float to = half == 0 ? HALF : LONG;
        float thick = 0.62f + 0.38f * g;
        float base = half == 0 ? 0 : bow(HALF);
        q.put(new Form((x, y, z) -> {
            float h = from + y / k;
            float v = z / k - bow(h) + base;
            boolean in = h > from - 0.3f && h < to + (half == 0 ? 0.4f : 0) && v > (h * 0.075f - 3) * thick && v < (1.5f - h * 0.03f) * thick;
            return in ? Math.abs(x) - Math.max(0.36f, (1.05f - h * 0.018f) * thick) : 1;
        }, -1.6f, -0.6f, -5 * k - 1, 1.6f, (to - from) * k + 0.6f, 7 * k + 2), (x, y, z) -> {
            float h = from + y / k;
            float v = z / k - bow(h) + base;
            boolean edge = h > 25 || v > (0.4f - h * 0.03f) * thick || v < (-2.2f + h * 0.05f) * thick;
            return edge ? CREAM : noise(h * 0.35f, v * 0.5f, x) > 0.55f ? SHELLDARK : h > 17 ? BONE : SHELL;
        });
        for (int i = 0; i < 8 && g > 0.3f; i++) {
            float h = 3 + 2.9f * i;
            if (h < from + 1 || h > to - 1.6f) {
                continue;
            }
            float a = bow(h) - base + 1.1f * thick;
            q.put(rod(0, (h - from) * k, a * k, 0, (h - from + 1.4f) * k, (a + (2.4f - 0.16f * i) * thick) * k, 0.62f, 0.45f), CREAM);
        }
        if (half == 0) {
            q.put(ball(0, (to - from) * k, bow(HALF) * k, 1 * thick + 0.3f), SHELLDARK);
        }
    }

    static void show(Stage stage, Outfit o, Affine left, Affine right, Extras.Doing doing, int lod, float x, float y, float z, float open) {
        float g = Extras.step(o.grown(Kind.MANTIS_ARMS)) / (float) Outfit.STEPS;
        for (int i = 0; i < 2; i++) {
            side(i * PIECES, i == 0 ? 1 : -1, g, i == 0 ? left : right, Math.clamp(doing.blades[i], 0f, 1f), doing.points[i]);
        }
        Figure f = figure(o);
        stage.add(f, f.colours(), lod, AT, open, x, y, z, 2);
    }

    private static void side(int first, int s, float g, Affine fore, float open, float[] points) {
        AT[first].set(fore);
        if (!ExtrasRig.there(fore)) {
            AT[first + 1].set(fore);
            AT[first + 2].set(fore);
            return;
        }
        float unit = Wield.scale(fore);
        float k = long_(g);
        float[] m = hinge(s, g);
        float[] hinge = ExtrasRig.spot(fore, s * 8.6f, 34, 0.4f, m[0], m[1], m[2]);
        float[] d = unit(way(fore, along(s)[0], along(s)[1], along(s)[2]));
        float[] w = unit(way(fore, outer(s)[0], outer(s)[1], outer(s)[2]));
        float[] p = unit(points.clone());
        // Its back ends up where the first hinge takes it: turned with it, from outside the arm on over the hand.
        float[] back = plus(plus(new float[3], w, -dot(p, d)), d, dot(p, w));
        if (ExtrasRig.far(back) < 0.15f) {
            back = new float[]{0, 1, 0};
        }
        back = unit(back);
        float over = (float) Math.sin(Math.PI * open);
        float[] in = unit(plus(plus(plus(new float[3], d, -(1 - open)), p, open), w, 0.9f * over - 0.24f * (1 - open)));
        float[] inBack = plus(plus(plus(new float[3], w, 1 - open), back, open), d, 0.5f * over);
        bone(AT[first + 1], hinge, in, HALF * k, unit, inBack);
        Affine a = AT[first + 1];
        float[] middle = ExtrasRig.go(hinge, a, 0, HALF * k, bow(HALF) * k);
        float[] on = unit(plus(plus(plus(new float[3], d, 1 - open), p, open), w, 0.25f * over + 0.08f * (1 - open)));
        // Folded it lies beside the first half, not in it.
        middle = plus(middle, new float[]{a.ax, a.ay, a.az}, 1.1f * s * (1 - open));
        bone(AT[first + 2], middle, on, (LONG - HALF) * k, unit, plus(plus(new float[3], w, -(1 - open)), back, open));
    }

    private static void bone(Affine a, float[] from, float[] way, float n, float unit, float[] before) {
        ExtrasRig.bone(a, from, plus(from, way, n * unit), n, unit, before);
    }
}
