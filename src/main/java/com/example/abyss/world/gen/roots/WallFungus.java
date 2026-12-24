package com.example.abyss.world.gen.roots;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Arrays;

/**
 * The small bracket fungus on the inside of the Hollow ({@link HollowTree}), as it grows on a dead trunk: thin pale fans, most of them one
 * or two blocks wide, one over the other in uneven stacks up the furrows of the wood. The stacks stand bunched in colonies, with strays round
 * them and long bare stretches between.
 * <p>
 * Nothing is kept per seed, since there are tens of thousands: the wall is cut into cells by angle and height, each stack starts in a cell and
 * hangs down from there, and the brackets that reach into a cell are worked out when it is first asked for. The cells asked for last are kept,
 * so an instance is for one thread.
 */
final class WallFungus {

    /** Furthest a bracket stands out from the wood, and furthest any of it is from the point it grows from. */
    static final float REACH = 2.6f;
    private static final float ROOT = 2.5f;
    /** Cells round the hollow, and their height. */
    private static final int ROUND = 240;
    private static final int TALL = 12;
    /** A stack hangs at most this many cells down from the one it starts in. */
    private static final int DOWN = 3;
    private static final int KEPT = 1 << 12;

    /** Numbers per bracket: where it grows from (x, y, z), the way out (x, z), half its width, reach, thickness, droop, tilt, looks. */
    private static final int N = 11;

    private final HollowTree tree;
    private final int seed;
    private final FastNoiseLite colony;
    private final FastNoiseLite size;
    private final long[] keys = new long[KEPT];
    private final float[][] cells = new float[KEPT][];
    private float[] found = new float[N * 32];
    private int count;
    private int lastX;
    private int lastY;
    private int lastZ;
    private float[] last;

    WallFungus(HollowTree tree, long seed) {
        this.tree = tree;
        this.seed = (int) (seed ^ seed >>> 32) ^ 0x5F06;
        colony = colonies(seed);
        size = GridGenerator.noise(seed ^ 0x401DL, 1f / 130f, 1);
        Arrays.fill(keys, Long.MIN_VALUE);
    }

    /** Whether any bracket may reach into the box {@code wide} across that is centred at (x, y, z), in the world; false for certain only. */
    boolean near(float x, float y, float z, float wide) {
        float[] c = cell(x, y, z);
        float half = 0.5f * wide;
        float pad = 0.71f * wide;
        for (int i = 0; i < c.length; i += N) {
            float v = y - c[i + 1];
            // It tilts up or down by a fifth of its half width at most, droops and is so thick.
            float tilt = 0.21f * c[i + 5];
            if (v > tilt + half || v < -tilt - c[i + 8] - Math.max(0.25f * wide, c[i + 7]) - half) {
                continue;
            }
            float dx = x - c[i];
            float dz = z - c[i + 2];
            float out = dx * c[i + 3] + dz * c[i + 4];
            float along = dz * c[i + 3] - dx * c[i + 4];
            if (out > -ROOT - pad && out < c[i + 6] * 1.15f + pad && Math.abs(along) < c[i + 5] * 1.15f + pad) {
                return true;
            }
        }
        return false;
    }

    /** What of a bracket is at (x, y, z) in the world, in a cube this wide, or null. */
    VoxelType at(float x, float y, float z, float cube) {
        float[] c = cell(x, y, z);
        for (int i = 0; i < c.length; i += N) {
            float v = y - c[i + 1];
            if (v > 0.21f * c[i + 5] || v < -0.21f * c[i + 5] - c[i + 8] - Math.max(cube, c[i + 7])) {
                continue;
            }
            float dx = x - c[i];
            float dz = z - c[i + 2];
            float out = dx * c[i + 3] + dz * c[i + 4];
            float along = dz * c[i + 3] - dx * c[i + 4];
            float half = c[i + 5];
            float reach = c[i + 6];
            if (out < -ROOT || out > reach * 1.15f || Math.abs(along) > half * 1.15f) {
                continue;
            }
            int looks = Float.floatToRawIntBits(c[i + 10]);
            float o = Math.max(0f, out) / reach;
            float w = along / half;
            float flat = o * o + w * w;
            if (flat >= 1.3f) {
                continue;
            }
            // The rim is wavy, each in its own way.
            float wave = 1f + 0.13f * (float) Math.sin(4f * Math.atan2(o, w) + 6.28f * GridGenerator.unit(looks, 0));
            float t = (float) Math.sqrt(flat) / wave;
            if (t >= 1f) {
                continue;
            }
            // Humped where it grows from the wood, drooping to a thin rim.
            float top = c[i + 9] * along - c[i + 8] * t * t;
            float thick = Math.max(cube, c[i + 7] * (1f - 0.45f * t));
            if (v > top || v <= top - thick) {
                continue;
            }
            if (v < top - Math.max(cube, 0.5f * thick) || t > 0.84f) {
                return VoxelType.STEM;
            }
            // Rings: the years it grew, pale and tan by turns; the oldest wood by the wall is dark, or green with algae.
            if (t < 0.3f) {
                return cube > 0.4f ? VoxelType.STEM : (looks >>> 20 & 7) == 0 ? VoxelType.MOSS : (looks >>> 20 & 7) < 4 ? VoxelType.ROTWOOD : VoxelType.FUNGUS;
            }
            float ring = t * (2f + 1.5f * half) + GridGenerator.unit(looks, 10);
            return ring - (float) Math.floor(ring) < (cube > 0.4f ? 0.2f : 0.38f) ? VoxelType.FUNGUS : VoxelType.STEM;
        }
        return null;
    }

    /** How thickly the stacks stand at a spot on the wall, from the hollow's middle: 0 where there are only strays, to 1. */
    float dense(float x, float y, float z) {
        return dense(colony, x, y, z);
    }

    /** What {@link #dense} goes by, for a seed. */
    static FastNoiseLite colonies(long seed) {
        return GridGenerator.noise(seed ^ 0x401CL, 1f / 75f, 3);
    }

    static float dense(FastNoiseLite colony, float x, float y, float z) {
        // Colonies are taller than they are wide: the rot runs along the grain.
        return GridGenerator.clamp01(2.6f * (colony.GetNoise(x, y * 0.55f, z) - 0.02f));
    }

    /** The brackets that reach into the cell (x, y, z) is in. */
    private float[] cell(float x, float y, float z) {
        // By the block it is in, so all of a block's cubes ask once.
        int bx = (int) Math.floor(x);
        int row = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        if (last != null && bx == lastX && row == lastY && bz == lastZ) {
            return last;
        }
        double a = Math.atan2(bz + 0.5 - Math.round(HollowTree.wanderZ(row)), bx + 0.5 - Math.round(HollowTree.wanderX(row)));
        int ca = Math.floorMod((int) Math.floor(a / (2 * Math.PI) * ROUND), ROUND);
        int cy = Math.floorDiv(row, TALL);
        long key = (long) cy * ROUND + ca;
        int slot = GridGenerator.mix(ca, cy) & KEPT - 1;
        if (keys[slot] != key) {
            count = 0;
            for (int da = -1; da <= 1; da++) {
                for (int up = 0; up <= DOWN; up++) {
                    stacks(Math.floorMod(ca + da, ROUND), cy + up, ca, cy);
                }
            }
            cells[slot] = Arrays.copyOf(found, count);
            keys[slot] = key;
        }
        lastX = bx;
        lastY = row;
        lastZ = bz;
        last = cells[slot];
        return last;
    }

    /** The stacks that start in cell (ca, cy): those of their brackets that reach into cell (ia, iy) are added to what was found. */
    private void stacks(int ca, int cy, int ia, int iy) {
        double mid = (ca + 0.5) / ROUND * 2 * Math.PI;
        float my = (cy + 0.5f) * TALL;
        if (my > RootedForest.SUMMIT - 20f || my < HollowTree.BREAK_TOP + 90f) {
            return;
        }
        float hr = HollowTree.hollowRadius(my);
        float cx = (float) Math.cos(mid) * hr;
        float cz = (float) Math.sin(mid) * hr;
        float dense = dense(cx, my, cz);
        float big = 1f + 0.45f * size.GetNoise(cx, my, cz);
        int h = GridGenerator.mix(seed, ca, cy);
        // The trunk's wall is wider than the root's, and so are its cells.
        float share = hr / HollowTree.INNER;
        int many = (int) (share * (0.035f + 1.9f * dense) + GridGenerator.unit(h, 0));
        for (int s = 0; s < many; s++) {
            stack(GridGenerator.mix(h, s + 1), ca, cy, hr, dense, big, ia, iy);
        }
    }

    private void stack(int h, int ca, int cy, float hr, float dense, float big, int ia, int iy) {
        float arc = (float) (2 * Math.PI) * hr / ROUND;
        // Measured along the wall from the cell's edge.
        float u = GridGenerator.unit(h, 0) * arc;
        float y = (cy + GridGenerator.unit(h, 10)) * TALL;
        float floor = (cy - DOWN + 1) * TALL;
        // Many short ones and strays, few long; most brackets small.
        float roll = GridGenerator.unit(h, 20);
        int long0 = 1 + (int) ((3f + 30f * dense) * roll * roll);
        int g = GridGenerator.mix(h, 77);
        float s = big * (0.62f + 0.85f * (float) Math.pow(GridGenerator.unit(g, 0), 2.6));
        float lean = 0.35f * (GridGenerator.unit(g, 10) - 0.5f);
        for (int k = 0; k < long0 && y > floor; k++) {
            int b = GridGenerator.mix(h, k, 5);
            int b2 = GridGenerator.mix(b, 9);
            // Smaller towards the stack's ends, but no two alike.
            float end = Math.min(1f, 0.6f + 0.25f * Math.min(k, long0 - 1 - k));
            float half = s * end * (0.7f + 0.6f * GridGenerator.unit(b, 0));
            bracket(b, ca, u + 0.8f * s * (GridGenerator.unit(b, 10) - 0.5f), y, half, hr, ia, iy);
            if (GridGenerator.unit(b2, 0) < 0.28f) {
                // One beside it, a bit higher or lower.
                float side = (b2 & 1024) == 0 ? 1f : -1f;
                bracket(b2, ca, u + side * half * (1.1f + 0.5f * GridGenerator.unit(b2, 12)), y - s * (GridGenerator.unit(b2, 20) - 0.4f),
                        half * (0.5f + 0.4f * GridGenerator.unit(b, 20)), hr, ia, iy);
            }
            float step = s * (0.45f + 0.4f * GridGenerator.unit(b, 20));
            if (GridGenerator.unit(b2, 6) < 0.09f) {
                step += s * 2.5f; // a gap
            }
            y -= Math.max(0.5f, step);
            u += lean * step + 0.35f * s * (GridGenerator.unit(b2, 16) - 0.5f);
        }
    }

    private void bracket(int looks, int ca, float u, float y, float half, float hr, int ia, int iy) {
        half = Math.clamp(half, 0.32f, 1.9f);
        int l = GridGenerator.mix(looks, 3);
        float reach = Math.min(REACH / 1.15f, half * (0.85f + 0.55f * GridGenerator.unit(l, 0)));
        double a = (double) ca / ROUND * 2 * Math.PI + u / hr;
        // Out of the cell asked for, and all it covers with it.
        double off = Math.IEEEremainder(a - (ia + 0.5) / ROUND * 2 * Math.PI, 2 * Math.PI) * hr;
        if (Math.abs(off) > Math.PI * hr / ROUND + half + 3f || y > (iy + 1) * TALL + 3f || y < iy * TALL - 3f) {
            return;
        }
        float dx = (float) Math.cos(a);
        float dz = (float) Math.sin(a);
        int row = (int) Math.floor(y);
        float face = tree.face(row, dx, dz);
        if (Float.isNaN(face)) {
            return;
        }
        if (count + N > found.length) {
            found = Arrays.copyOf(found, 2 * found.length);
        }
        float[] f = found;
        int i = count;
        f[i] = dx * face + Math.round(HollowTree.wanderX(row));
        f[i + 1] = y;
        f[i + 2] = dz * face + Math.round(HollowTree.wanderZ(row));
        f[i + 3] = -dx;
        f[i + 4] = -dz;
        f[i + 5] = half;
        f[i + 6] = reach;
        f[i + 7] = 0.38f + 0.3f * half;
        f[i + 8] = half * (0.15f + 0.35f * GridGenerator.unit(l, 10));
        f[i + 9] = 0.35f * (GridGenerator.unit(l, 20) - 0.5f);
        f[i + 10] = Float.intBitsToFloat(looks & 0x3FFFFFFF);
        count += N;
    }
}
