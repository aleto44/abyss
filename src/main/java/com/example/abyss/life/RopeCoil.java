package com.example.abyss.life;

import com.example.abyss.item.Kind;

import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.rod;

/** A coil of rope: slung over one shoulder and across the body, or lying by itself. Both are the same few turns of one rope, tied round in a place or two. */
final class RopeCoil {

    private static final int TURNS = 4, STEPS = 40;
    private static final float THICK = 0.92f;
    private static final int LAID = 0x8f7647;

    /** How much further out it goes than on their own coat: over nothing else, over armor, and over a long coat. */
    private static final float[] OUT = {0, 1.9f, 4.2f};
    private static final Figure[] WORN = new Figure[OUT.length];

    private RopeCoil() {
    }

    /** As it is worn over that, on one joint at the waist. */
    static synchronized Figure worn(Kind body) {
        int i = body == null ? 0 : switch (body) {
            case PLATES, QUILT, BOILED -> 1;
            default -> 2;
        };
        if (WORN[i] == null) {
            Sculpt q = new Sculpt();
            q.joint(0, 30, 0);
            sling(q, OUT[i]);
            WORN[i] = q.finish(Look.CUBE);
        }
        return WORN[i];
    }

    /**
     * Over the right shoulder, down across the chest and the back, and round the left hip. The turns lie side by side on the shoulder and one under
     * the other on the hip.
     *
     * @param out how much further out than on a coat
     */
    static void sling(Sculpt q, float out) {
        float[][][] turns = new float[TURNS][][];
        for (int i = 0; i < TURNS; i++) {
            float sx = -7.8f + 1.8f * i;
            float sy = 46.3f + Math.min(out, 1.9f) * 0.5f - (i == 0 ? 0.5f : 0);
            float hx = 7.7f + out * 0.7f - 0.25f * Math.abs(i - 1);
            float hy = 24.8f + 1.95f * i;
            float deep = 5.6f + 0.5f * (i % 2);
            turns[i] = new float[STEPS + 1][];
            for (int k = 0; k <= STEPS; k++) {
                double a = 2 * Math.PI * k / STEPS;
                float along = (1 - (float) Math.cos(a)) / 2;
                float sin = (float) Math.sin(a);
                float z = 0.2f + Math.signum(sin) * (float) Math.pow(Math.abs(sin), 0.85) * (deep + (sin > 0 ? out : Math.min(out, 2.9f))); // behind, it stays under a pack
                turns[i][k] = new float[]{sx + (hx - sx) * along, sy + (hy - sy) * along, z};
            }
            rope(q, turns[i], i);
        }
        // Tied together low on the chest, and the end hangs from there.
        tie(q, turns, 12, 3);
        tie(q, turns, 29, 3);
        float[] low = turns[0][13];
        rope(q, new float[][]{{low[0], low[1], low[2] + 0.6f}, {low[0] - 0.6f, low[1] - 2.4f, low[2] + 1}, {low[0] - 0.3f, low[1] - 5, low[2] + 0.7f}}, 7);
    }

    /** Flat on the ground, about its middle. */
    static void lying(Sculpt q) {
        q.joint(0, 0, 0);
        float[][][] turns = new float[5][][];
        for (int i = 0; i < turns.length; i++) {
            // Three below, two in the furrows over them; none quite round.
            float r = i < 3 ? 5.6f + 1.8f * i : 6.5f + 1.8f * (i - 3);
            float y = i < 3 ? THICK : THICK + 1.5f;
            turns[i] = new float[STEPS + 1][];
            for (int k = 0; k <= STEPS; k++) {
                double a = 2 * Math.PI * k / STEPS;
                float wide = r + 0.35f * (float) Math.sin(2 * a + i * 1.9);
                turns[i][k] = new float[]{wide * 1.08f * (float) Math.cos(a), y, wide * 0.94f * (float) Math.sin(a)};
            }
            rope(q, turns[i], i);
        }
        tie(q, turns, 6, 3);
        tie(q, turns, 27, 3);
        rope(q, new float[][]{{-3.4f, THICK, 8.4f}, {-6.6f, THICK, 9.6f}, {-9.6f, THICK, 8.6f}, {-11.4f, THICK, 6}}, 7);
    }

    /** Hung up by the top of its turns, long and narrow, tied round under that; flat against what is behind it. */
    static void hanging(Sculpt q) {
        q.joint(0, 17.5f, 0);
        float[][][] turns = new float[6][][];
        for (int i = 0; i < turns.length; i++) {
            float z = THICK + 1.5f * (i / 2) + (i % 2) * 0.4f;
            float in = i % 2 == 0 ? 0 : 1.7f;
            turns[i] = new float[STEPS + 1][];
            for (int k = 0; k <= STEPS; k++) {
                double a = 2 * Math.PI * k / STEPS;
                float up = (1 + (float) Math.cos(a)) / 2;
                float low = 0.7f * hash(i, 3, 5) + in;
                // Heavy at the bottom, and drawn together where it is tied.
                float wide = (4.9f - in) * (1 - 0.5f * (float) Math.exp(-(up - 0.72f) * (up - 0.72f) * 30));
                turns[i][k] = new float[]{wide * (float) Math.sin(a) + 0.3f * (hash(i, 1, 2) - 0.5f), low + (17 - in - low) * up, z};
            }
            rope(q, turns[i], i);
        }
        // Its own end, a few times round all of them.
        for (int i = 0; i < 4; i++) {
            float y = 10.6f + 1.55f * i;
            float[][] round = new float[17][];
            for (int k = 0; k <= 16; k++) {
                double a = 2 * Math.PI * k / 16;
                round[k] = new float[]{3.5f * (float) Math.cos(a), y + 0.09f * k, 2.4f + 3.1f * (float) Math.sin(a)};
            }
            rope(q, round, i + 1);
        }
        rope(q, new float[][]{{2.6f, 10.8f, 5}, {3.4f, 8, 5.4f}, {3, 4.6f, 5.2f}}, 7);
    }

    /** One length of rope through these points, its strands running round it slantwise. */
    private static void rope(Sculpt q, float[][] p, int nr) {
        float gone = nr * 1.3f;
        for (int k = 0; k + 1 < p.length; k++) {
            float[] a = p[k];
            float dx = p[k + 1][0] - a[0];
            float dy = p[k + 1][1] - a[1];
            float dz = p[k + 1][2] - a[2];
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            float ux = dx / len;
            float uy = dy / len;
            float uz = dz / len;
            float from = gone;
            q.put(rod(a[0], a[1], a[2], p[k + 1][0], p[k + 1][1], p[k + 1][2], THICK), (x, y, z) -> {
                float px = x - a[0];
                float py = y - a[1];
                float pz = z - a[2];
                float along = px * ux + py * uy + pz * uz;
                // Slantwise: what is to one side of its middle, seen from outside, is a little further on.
                float aside = (px * uy - py * ux) + (pz * ux - px * uz) + (py * uz - pz * uy);
                float t = (from + along + aside * 0.5f) / 3.8f;
                boolean furrow = t - Math.floor(t) < 0.3;
                return nr % 2 == 0 ? furrow ? 0xa3874f : Look.ROPE : furrow ? 0x75603a : 0x866f44; // every other turn darker, to tell them apart
            });
            gone += len;
        }
    }

    /** A few turns of the same rope round all of them, from one of their points on. */
    private static void tie(Sculpt q, float[][][] turns, int from, int steps) {
        for (float[][] t : turns) {
            for (int k = from; k < from + steps; k++) {
                float[] a = t[k];
                float[] b = t[k + 1];
                int shade = hash(k, from, 3) < 0.5f ? LAID : 0xa68a55;
                q.put(rod(a[0], a[1], a[2], b[0], b[1], b[2], THICK + 0.4f), k % 2 == 0 ? shade : 0x7d653b);
            }
        }
    }
}
