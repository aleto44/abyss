package com.example.abyss.mob;

import com.example.abyss.life.Figure;
import com.example.abyss.life.Hide;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Sculpt.Form;
import com.example.abyss.life.Sculpt.Paint;
import java.util.ArrayList;
import java.util.List;

/**
 * What one of those below the forest is put together of: its figure, and of every piece of it what it hangs on, which part of the body that is and what it is
 * made of. Whoever draws one has to say all of that for each joint, so what a blow does to it is known from the drawing ({@link Deep}).
 *
 * @param on    per joint what it hangs on, -1 for the first
 * @param parts per joint which part of the body it is, as {@link Hurtable} counts them
 */
record Anatomy(Figure figure, int[] on, int[] parts, Hide[] hides) {

    Rig rig() {
        return new Rig(figure, on);
    }

    /** Whether a joint is that one or hangs on it, over however many others. */
    private boolean under(int j, int top) {
        while (j >= 0 && j != top) {
            j = on[j];
        }
        return j == top;
    }

    /** What comes off with a joint, itself first; null for what is of the body itself. */
    int[] hangs(int joint) {
        if (parts[joint] == Hurtable.TRUNK) {
            return null;
        }
        int[] out = new int[on.length];
        int n = 0;
        out[n++] = joint;
        for (int j = 0; j < on.length; j++) {
            if (j != joint && under(j, joint)) {
                out[n++] = j;
            }
        }
        return java.util.Arrays.copyOf(out, n);
    }

    /** How many legs it has. */
    int legs() {
        int most = 0;
        for (int p : parts) {
            if (p >= Hurtable.LEGS && p < Hurtable.WINGS) {
                most = Math.max(most, p - Hurtable.LEGS + 1);
            }
        }
        return most;
    }

    /** A creature while it is being drawn. Places are in the drawing's units, y up, looking along z. */
    static final class Draft {
        final Sculpt q = new Sculpt();
        private final List<Integer> on = new ArrayList<>();
        private final List<Integer> parts = new ArrayList<>();
        private final List<Hide> hides = new ArrayList<>();

        /** A piece that turns about a place. */
        int joint(int hangs, int part, Hide hide, float x, float y, float z) {
            on.add(hangs);
            parts.add(part);
            hides.add(hide);
            return q.joint(x, y, z);
        }

        Draft on(int joint) {
            q.on(joint);
            return this;
        }

        Draft put(Form f, int colour) {
            q.put(f, colour);
            return this;
        }

        Draft put(Form f, Paint p) {
            q.put(f, p);
            return this;
        }

        Draft paint(Form f, int colour) {
            q.paint(f, colour);
            return this;
        }

        Draft paint(Form f, Paint p) {
            q.paint(f, p);
            return this;
        }

        Draft cut(Form f) {
            q.cut(f);
            return this;
        }

        /** Rods from point to point, getting thinner or thicker. */
        Draft tube(float r0, float r1, Paint p, float... points) {
            int n = points.length / 3 - 1;
            for (int i = 0; i < n; i++) {
                int o = i * 3;
                q.put(Sculpt.rod(points[o], points[o + 1], points[o + 2], points[o + 3], points[o + 4], points[o + 5], r0 + (r1 - r0) * i / n, r0 + (r1 - r0) * (i + 1) / n), p);
            }
            return this;
        }

        Draft tube(float r0, float r1, int colour, float... points) {
            return tube(r0, r1, (x, y, z) -> colour, points);
        }

        /** A shallow dish of a radius about a place, open to where n looks, so much deeper in the middle. */
        Draft dish(float cx, float cy, float cz, float nx, float ny, float nz, float r, Paint p, float bow, float thick) {
            float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            float ax = nx / l;
            float ay = ny / l;
            float az = nz / l;
            float b = r + 2;
            q.put(Sculpt.field(cx - b, cy - b, cz - b, cx + b, cy + b, cz + b, (x, y, z) -> {
                float dx = x - cx;
                float dy = y - cy;
                float dz = z - cz;
                float h = dx * ax + dy * ay + dz * az;
                float o = (float) Math.sqrt(Math.max(0, dx * dx + dy * dy + dz * dz - h * h));
                return o < r && Math.abs(h - o * o * bow) < thick;
            }), p);
            return this;
        }

        /** @param cube the edge of the finest cube, in the drawing's units */
        Anatomy done(float cube) {
            return new Anatomy(q.finish(cube), on.stream().mapToInt(i -> i).toArray(), parts.stream().mapToInt(i -> i).toArray(), hides.toArray(new Hide[0]));
        }
    }

    /** Two colours in patches, as {@code mott} in the drawings. */
    static Paint mott(int a, int b, float size) {
        return mott(a, b, size, 0.5f);
    }

    static Paint mott(int a, int b, float size, float share) {
        return (x, y, z) -> Sculpt.noise(x * size, y * size, z * size) > share ? a : b;
    }

    /** Whether a place is on a thin line where the noise is half: veins and cracks. */
    static boolean vein(float x, float y, float z, float size, float wide) {
        float e = 0.35f;
        float n = at(x, y, z, size) - 0.5f;
        float gx = at(x + e, y, z, size) - at(x - e, y, z, size);
        float gy = at(x, y + e, z, size) - at(x, y - e, z, size);
        float gz = at(x, y, z + e, size) - at(x, y, z - e, size);
        return Math.abs(n) < wide * Math.sqrt(gx * gx + gy * gy + gz * gz) / (2 * e);
    }

    private static float at(float x, float y, float z, float size) {
        return Sculpt.noise(x * size, y * size, z * size);
    }
}
