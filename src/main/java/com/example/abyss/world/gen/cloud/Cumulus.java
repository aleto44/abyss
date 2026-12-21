package com.example.abyss.world.gen.cloud;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.roots.RootedForest;

import java.util.SplittableRandom;

/**
 * The Cloud Floor's banks of cloud: separate cumulus heaps, each built the way the real ones
 * look, from rounded puffs. A cloud has a flat base (where the air gets cold enough to condense)
 * and is heaped up from it: a broad body of big puffs, towers of smaller ones rising out of the
 * middle, and small puffs on top. Their edges are knobbled, cauliflower-like. Every puff is a
 * sphere cut off at the base, so the sides bulge out over the base as real cumulus do.
 * <p>
 * One cloud at most per {@value #CELL}-block cell of each bank, about two in three cells filled,
 * {@value #MIN_W}–{@value #MAX_W} in half-width and up to about 1.55 × that high, so a bank's
 * clouds stay clear of the bank above. Built once per generator; read-only afterwards.
 */
final class Cumulus {

    static final int CELL = 300;
    static final int MIN_W = 70;
    static final int MAX_W = 190;
    private static final int SPAN = 3300;
    /** How far round the axis the banks that reach the summit stay clear. */
    private static final float SUMMIT_CLEAR = 650f;
    private static final int GRID = 2 * SPAN / CELL + 1;

    /** Per bank and cell: the cloud's base, then its puffs as x, y, z, radius; or null. */
    private final float[][][] clouds;
    private final FastNoiseLite knobs;

    Cumulus(long seed, int[] bankBase, float wall) {
        clouds = new float[bankBase.length][GRID * GRID][];
        knobs = new FastNoiseLite((int) (seed ^ 0xC0B5L));
        knobs.SetNoiseType(FastNoiseLite.NoiseType.OpenSimplex2);
        knobs.SetFrequency(1f / 16f);
        knobs.SetFractalType(FastNoiseLite.FractalType.FBm);
        knobs.SetFractalOctaves(2);
        SplittableRandom rnd = new SplittableRandom(seed ^ 0xC0B6L);
        for (int k = 0; k < bankBase.length; k++) {
            for (int ck = 0; ck < GRID; ck++) {
                for (int ci = 0; ci < GRID; ci++) {
                    // Draw the same numbers whether or not the cell gets a cloud.
                    double fill = rnd.nextDouble();
                    float cx = -SPAN + (ci + 0.2f + 0.6f * (float) rnd.nextDouble()) * CELL;
                    float cz = -SPAN + (ck + 0.2f + 0.6f * (float) rnd.nextDouble()) * CELL;
                    float w = MIN_W + (MAX_W - MIN_W) * (float) Math.pow(rnd.nextDouble(), 1.3);
                    long cloudSeed = rnd.nextLong();
                    double r = Math.hypot(cx, cz);
                    // None hugging the wall, and none where the Hollow's stump stands on its
                    // summit: it rises clear of the lowest bank.
                    boolean summit = bankBase[k] < RootedForest.SUMMIT + 300 && r < SUMMIT_CLEAR + w * 1.3f;
                    if (fill > 0.66 || summit || r > wall - w * 1.2f - 60f) {
                        continue;
                    }
                    float base = bankBase[k] + 30f * ((float) rnd.nextDouble() - 0.5f);
                    clouds[k][ck * GRID + ci] = cloud(new SplittableRandom(cloudSeed), cx, cz, base, w);
                }
            }
        }
    }

    private static float[] cloud(SplittableRandom rnd, float cx, float cz, float base, float w) {
        int body = 4 + (int) (w / 32f);
        int towers = 2 + rnd.nextInt(3);
        int tops = 2 + rnd.nextInt(3);
        float[] c = new float[1 + 4 * (body + towers + tops)];
        c[0] = base;
        int p = 1;
        // Stretched a little along its own heading, as the wind draws a cloud out.
        float head = (float) (rnd.nextDouble() * Math.PI);
        float co = (float) Math.cos(head);
        float si = (float) Math.sin(head);
        for (int j = 0; j < body + towers + tops; j++) {
            float a = (float) (rnd.nextDouble() * Math.PI * 2);
            float u = (float) rnd.nextDouble();
            float d;
            float r;
            float y;
            if (j < body) {
                // The body: big puffs sitting on the base, smaller out to the edge.
                d = w * 0.72f * (float) Math.sqrt(u);
                r = w * (0.36f + 0.2f * (float) rnd.nextDouble()) * (1f - 0.4f * d / w);
                y = base + r * (0.45f + 0.3f * (float) rnd.nextDouble());
            } else if (j < body + towers) {
                // Towers rising out of the middle.
                d = w * 0.35f * u;
                r = w * (0.26f + 0.16f * (float) rnd.nextDouble());
                y = base + w * (0.55f + 0.4f * (float) rnd.nextDouble());
            } else {
                // Small puffs heaped on top.
                d = w * 0.4f * u;
                r = w * (0.14f + 0.1f * (float) rnd.nextDouble());
                y = base + w * (0.95f + 0.35f * (float) rnd.nextDouble());
            }
            float along = (float) Math.cos(a) * d * 1.35f;
            float across = (float) Math.sin(a) * d;
            c[p++] = cx + along * co - across * si;
            c[p++] = y;
            c[p++] = cz + along * si + across * co;
            c[p++] = r;
        }
        return c;
    }

    /**
     * The spans of cloud in the column at (x, z), all banks: pairs of bottom and top into
     * {@code out}, at most {@code out.length / 2} of them, unordered. Returns how many.
     */
    int spans(float x, float z, float[] out) {
        int n = 0;
        int max = out.length / 2;
        int ci = (int) Math.floor((x + SPAN) / CELL);
        int ck = (int) Math.floor((z + SPAN) / CELL);
        // Knobbled edges: each puff a little bigger or smaller here.
        float knob = 1f + 0.09f * knobs.GetNoise(x, z);
        for (float[][] bank : clouds) {
            for (int dk = -1; dk <= 1; dk++) {
                int kk = ck + dk;
                if (kk < 0 || kk >= GRID) {
                    continue;
                }
                for (int di = -1; di <= 1; di++) {
                    int ii = ci + di;
                    if (ii < 0 || ii >= GRID) {
                        continue;
                    }
                    float[] c = bank[kk * GRID + ii];
                    if (c == null) {
                        continue;
                    }
                    float base = c[0];
                    float lo = Float.MAX_VALUE;
                    float hi = -Float.MAX_VALUE;
                    for (int p = 1; p < c.length; p += 4) {
                        float dx = x - c[p];
                        float dz = z - c[p + 2];
                        float r = c[p + 3] * knob;
                        float h2 = r * r - dx * dx - dz * dz;
                        if (h2 <= 0f) {
                            continue;
                        }
                        float h = (float) Math.sqrt(h2);
                        float b = Math.max(base, c[p + 1] - h);
                        float t = c[p + 1] + h;
                        if (t > b) {
                            // The puffs of one cloud overlap: one span, bottom to top, is close
                            // enough (a puff never floats free of the heap under it).
                            lo = Math.min(lo, b);
                            hi = Math.max(hi, t);
                        }
                    }
                    if (hi > lo && n < max) {
                        out[2 * n] = lo;
                        out[2 * n + 1] = hi;
                        n++;
                    }
                }
            }
        }
        return n;
    }
}
