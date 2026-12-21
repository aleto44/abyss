package com.example.abyss.world.gen.splinters;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.roots.RootedForest;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The top of the stone broken along its joints, and the blocks over the great roots heaved up.
 * <p>
 * Stone breaks along joints, cracks that cut it into blocks. Here the top of the stone is cut
 * into blocks about {@value #J} across (the cells of jittered points), each as deep as the
 * roots broke it. A block a great root grew under was levered up: hinged on its bottom edge
 * on the side away from the root, its edge over the root lifted until it cleared it, and
 * further the bigger the root, up to standing nearly on end, and pushed a little off its
 * place. So along every great root the blocks on either side stand tipped up over it, their
 * edges leaning over the root like a roof: sheer faces of the stone's broken side with its
 * layers running across them at the block's tilt, overhangs above the root, and the hollow
 * the block left, half filled with rubble, under it. It is the pavement broken by a tree's
 * roots, at the size of the great roots.
 * <p>
 * Built once per seed and shared: read-only after construction.
 */
public final class Joints {

    /** Spacing of the joints: the blocks' size. */
    public static final float J = 80f;
    /** Fields per heaved block. */
    private static final int F = 26;
    private static final int SPAN = 42;
    private static final int GRID = 2 * SPAN + 1;
    private static final Map<Long, Joints> BY_SEED = new ConcurrentHashMap<>();

    public static Joints forSeed(long seed) {
        return BY_SEED.computeIfAbsent(seed, Joints::new);
    }

    private final int seed;
    /** Per heaved block: see {@link #heave}. */
    private final float[] b;
    private final int count;
    /** Heaved block per joint cell, or -1. */
    private final int[] byCell = new int[GRID * GRID];
    /** Heaved blocks whose drawn extent reaches each joint cell. */
    private final int[][] reach = new int[GRID * GRID][];
    private final FastNoiseLite rough;
    /** The joint cells' points, two cells past the grid each way. */
    private static final int PAD = SPAN + 2;
    private static final int SITES = 2 * PAD + 1;
    private final float[] sx = new float[SITES * SITES];
    private final float[] sz = new float[SITES * SITES];
    private final FastNoiseLite patch;

    private Joints(long seed) {
        this.seed = (int) (seed ^ 0x701E7L);
        rough = GridGenerator.noise(seed ^ 0x701E8L, 1f / 9f, 2);
        patch = GridGenerator.noise(seed ^ 0x5B23L, 1f / 30f, 2);
        Arrays.fill(byCell, -1);
        for (int k = -PAD; k <= PAD; k++) {
            for (int i = -PAD; i <= PAD; i++) {
                int h = GridGenerator.mix(this.seed, i, k);
                sx[(k + PAD) * SITES + i + PAD] = (i + 0.15f + 0.7f * GridGenerator.unit(h, 16)) * J;
                sz[(k + PAD) * SITES + i + PAD] = (k + 0.15f + 0.7f * GridGenerator.unit(h, 24)) * J;
            }
        }
        SplintersShape flat = new SplintersShape(seed, false);
        float[] spireAt = new float[4];
        List<float[]> roots = RootedForest.forSeed(seed).greatRoots();
        float[] out = new float[F * 512];
        int n = 0;
        for (int k = -SPAN; k <= SPAN; k++) {
            for (int i = -SPAN; i <= SPAN; i++) {
                float[] site = site(i, k);
                float cx = site[0];
                float cz = site[1];
                float r = (float) Math.hypot(cx, cz);
                if (r < com.example.abyss.world.gen.roots.HollowTree.OUTER + 150f
                        || r > com.example.abyss.world.gen.cloud.CloudFloorGenerator.WALL_RADIUS - 100f) {
                    continue;
                }
                // The nearest great root.
                float[] g = null;
                float best = 0.6f * J;
                for (float[] q : roots) {
                    float d = (float) Math.hypot(q[0] - cx, q[2] - cz);
                    if (d < best) {
                        best = d;
                        g = q;
                    }
                }
                if (g == null || !flat.ground((int) cx, (int) cz)) {
                    continue;
                }
                // Not where a spire stands: it was levered up whole.
                flat.forest().spires().sample(cx, cz, spireAt);
                if (spireAt[0] > 8f) {
                    continue;
                }
                int h = GridGenerator.mix(this.seed, i, k);
                // The stone's top over the block, as a plane.
                float s0 = flat.rock;
                float step = J / 3f;
                float sx = flat.ground((int) (cx + step), (int) cz) ? (flat.rock - s0) / step : 0f;
                float sz = flat.ground((int) cx, (int) (cz + step)) ? (flat.rock - s0) / step : 0f;
                sx = Math.max(-0.6f, Math.min(0.6f, sx));
                sz = Math.max(-0.6f, Math.min(0.6f, sz));
                float rr = g[3];
                float t = Math.min(55f, 14f + 0.9f * rr + 14f * GridGenerator.unit(h, 0));
                // Away from the root.
                float nx = cx - g[0];
                float nz = cz - g[2];
                float len = (float) Math.hypot(nx, nz);
                if (len < 3f) {
                    float a = GridGenerator.unit(h, 4) * 6.2832f;
                    nx = (float) Math.cos(a);
                    nz = (float) Math.sin(a);
                } else {
                    nx /= len;
                    nz /= len;
                }
                // Hinged on its far bottom edge.
                float px = cx + nx * 0.5f * J;
                float pz = cz + nz * 0.5f * J;
                float py = s0 + sx * (px - cx) + sz * (pz - cz) - t;
                float arm = 0.5f * J + best;
                float under = s0 + sx * (g[0] - cx) + sz * (g[2] - cz) - t;
                float need = g[1] + rr + 3f - under;
                float tilt = (float) Math.asin(GridGenerator.clamp01(need / arm) * 0.97f)
                        + 0.4f * Math.min(1f, rr / 22f) * GridGenerator.unit(h, 8);
                tilt = Math.min(tilt, 1.5f);
                int o = n * F;
                if (o + F > out.length) {
                    out = Arrays.copyOf(out, out.length * 2);
                }
                out[o] = cx;
                out[o + 1] = cz;
                out[o + 2] = px;
                out[o + 3] = py;
                out[o + 4] = pz;
                out[o + 5] = nz;     // hinge axis
                out[o + 6] = -nx;
                out[o + 7] = (float) Math.cos(tilt);
                out[o + 8] = (float) Math.sin(tilt);
                out[o + 9] = nx;
                out[o + 10] = nz;
                out[o + 11] = 0.2f * t * GridGenerator.unit(h, 12); // pushed off its place
                out[o + 12] = s0;
                out[o + 13] = sx;
                out[o + 14] = sz;
                out[o + 15] = t;
                out[o + 16] = i;
                out[o + 17] = k;
                out[o + 18] = tilt;
                out[o + 19] = s0 - RootedForest.GROUND;
                n++;
                byCell[(k + SPAN) * GRID + (i + SPAN)] = n - 1;
            }
        }
        b = Arrays.copyOf(out, n * F);
        count = n;
        // Drawn extent: the block's corners moved, as a box in x, y and z.
        List<List<Integer>> lists = new java.util.ArrayList<>();
        for (int c = 0; c < GRID * GRID; c++) {
            lists.add(null);
        }
        float[] p = new float[3];
        for (int m = 0; m < count; m++) {
            int o = m * F;
            float x0 = Float.MAX_VALUE;
            float x1 = -Float.MAX_VALUE;
            float y0 = Float.MAX_VALUE;
            float y1 = -Float.MAX_VALUE;
            float z0 = Float.MAX_VALUE;
            float z1 = -Float.MAX_VALUE;
            for (int c = 0; c < 8; c++) {
                float qx = b[o] + ((c & 1) == 0 ? -0.8f : 0.8f) * J;
                float qz = b[o + 1] + ((c & 2) == 0 ? -0.8f : 0.8f) * J;
                float qy = plane(o, qx, qz) - ((c & 4) == 0 ? 0f : b[o + 15] + 3f) + 3f;
                move(o, qx, qy, qz, 1f, p);
                x0 = Math.min(x0, p[0]);
                x1 = Math.max(x1, p[0]);
                y0 = Math.min(y0, p[1]);
                y1 = Math.max(y1, p[1]);
                z0 = Math.min(z0, p[2]);
                z1 = Math.max(z1, p[2]);
            }
            b[o + 20] = y0;
            b[o + 21] = y1;
            b[o + 22] = x0;
            b[o + 23] = x1;
            b[o + 16 + 8] = z0;
            b[o + 16 + 9] = z1;
            for (int k = cell(z0); k <= cell(z1); k++) {
                for (int i = cell(x0); i <= cell(x1); i++) {
                    if (Math.abs(i) > SPAN || Math.abs(k) > SPAN) {
                        continue;
                    }
                    int c = (k + SPAN) * GRID + (i + SPAN);
                    if (lists.get(c) == null) {
                        lists.set(c, new java.util.ArrayList<>());
                    }
                    lists.get(c).add(m);
                }
            }
        }
        for (int c = 0; c < GRID * GRID; c++) {
            List<Integer> l = lists.get(c);
            reach[c] = l == null ? null : l.stream().mapToInt(Integer::intValue).toArray();
        }
    }

    private static int cell(float v) {
        return (int) Math.floor(v / J);
    }

    /** The jittered point of joint cell (i, k). */
    private float[] site(int i, int k) {
        int h = GridGenerator.mix(seed, i, k);
        return new float[] {(i + 0.15f + 0.7f * GridGenerator.unit(h, 16)) * J,
                (k + 0.15f + 0.7f * GridGenerator.unit(h, 24)) * J};
    }

    private float siteX(int i, int k) {
        if (Math.abs(i) <= PAD && Math.abs(k) <= PAD) {
            return sx[(k + PAD) * SITES + i + PAD];
        }
        return (i + 0.15f + 0.7f * GridGenerator.unit(GridGenerator.mix(seed, i, k), 16)) * J;
    }

    private float siteZ(int i, int k) {
        if (Math.abs(i) <= PAD && Math.abs(k) <= PAD) {
            return sz[(k + PAD) * SITES + i + PAD];
        }
        return (k + 0.15f + 0.7f * GridGenerator.unit(GridGenerator.mix(seed, i, k), 24)) * J;
    }

    /** The stone's top over heaved block o (a field offset) at (x, z), where it lay. */
    private float plane(int o, float x, float z) {
        return b[o + 12] + b[o + 13] * (x - b[o]) + b[o + 14] * (z - b[o + 1]);
    }

    /**
     * Moves (x, y, z) with block o: sign 1 from where it lay to where it is now, -1 back.
     * Rotation about the hinge (Rodrigues), then the push along the way it was levered.
     */
    private void move(int o, float x, float y, float z, float sign, float[] p) {
        float ax = b[o + 5];
        float az = b[o + 6];
        float c = b[o + 7];
        float s = sign * b[o + 8];
        float px = b[o + 2];
        float py = b[o + 3];
        float pz = b[o + 4];
        float slide = b[o + 11];
        if (sign < 0f) {
            x -= b[o + 9] * slide;
            z -= b[o + 10] * slide;
        }
        float vx = x - px;
        float vy = y - py;
        float vz = z - pz;
        // a x v with a = (ax, 0, az)
        float cx = -az * vy;
        float cy = az * vx - ax * vz;
        float cz = ax * vy;
        float dot = ax * vx + az * vz;
        float rx = vx * c + cx * s + ax * dot * (1f - c);
        float ry = vy * c + cy * s;
        float rz = vz * c + cz * s + az * dot * (1f - c);
        p[0] = px + rx;
        p[1] = py + ry;
        p[2] = pz + rz;
        if (sign > 0f) {
            p[0] += b[o + 9] * slide;
            p[2] += b[o + 10] * slide;
        }
    }

    /** The heaved block whose place the column (x, z) is in, or -1. */
    public int at(float x, float z) {
        int i0 = cell(x);
        int k0 = cell(z);
        float best = Float.MAX_VALUE;
        int bi = 0;
        int bk = 0;
        for (int k = k0 - 1; k <= k0 + 1; k++) {
            for (int i = i0 - 1; i <= i0 + 1; i++) {
                float dx = siteX(i, k) - x;
                float dz = siteZ(i, k) - z;
                float d = dx * dx + dz * dz;
                if (d < best) {
                    best = d;
                    bi = i;
                    bk = k;
                }
            }
        }
        if (Math.abs(bi) > SPAN || Math.abs(bk) > SPAN) {
            return -1;
        }
        return byCell[(bk + SPAN) * GRID + (bi + SPAN)];
    }

    /**
     * The bottom of the hollow heaved block m left at (x, z): the stone under it lies this far
     * down. The rubble in it is the caller's.
     */
    public float hollowFloor(int m, float x, float z) {
        int o = m * F;
        return plane(o, x, z) - b[o + 15];
    }

    /** The heaved blocks that may be drawn in column (x, z), or null. */
    public int[] near(float x, float z) {
        int i = cell(x);
        int k = cell(z);
        if (Math.abs(i) > SPAN || Math.abs(k) > SPAN) {
            return null;
        }
        return reach[(k + SPAN) * GRID + (i + SPAN)];
    }

    /** Whether heaved block m may be drawn in column (x, z). */
    public boolean covers(int m, float x, float z) {
        int o = m * F;
        return x >= b[o + 22] && x <= b[o + 23] && z >= b[o + 24] && z <= b[o + 25];
    }

    /** Lowest and highest y heaved block m is drawn at. */
    public float minY(int m) {
        return b[m * F + 20];
    }

    public float maxY(int m) {
        return b[m * F + 21];
    }

    /**
     * What heaved block m is at (x, y, z), or null if it isn't there: stone in its layers,
     * tilted with it, the top grassed where it still faces up; its edges cracked and rounded,
     * its broken underside rough.
     */
    public VoxelType block(int m, int x, int y, int z, int stride, SplintersShape shape, float[] tmp) {
        int o = m * F;
        move(o, x, y, z, -1f, tmp);
        float qx = tmp[0];
        float qy = tmp[1];
        float qz = tmp[2];
        float pad = 0.5f * (stride - 1);
        float depth = plane(o, qx, qz) - qy;
        if (depth < -pad - 1.2f || depth > b[o + 15] + 3f + pad) {
            return null;
        }
        // Inside this block's joint cell, where it lay, and how far in from its edges.
        int i0 = cell(qx);
        int k0 = cell(qz);
        float f1 = Float.MAX_VALUE;
        float f2 = Float.MAX_VALUE;
        int bi = 0;
        int bk = 0;
        for (int k = k0 - 1; k <= k0 + 1; k++) {
            for (int i = i0 - 1; i <= i0 + 1; i++) {
                float dx = siteX(i, k) - qx;
                float dz = siteZ(i, k) - qz;
                float d = (float) Math.sqrt(dx * dx + dz * dz);
                if (d < f1) {
                    f2 = f1;
                    f1 = d;
                    bi = i;
                    bk = k;
                } else if (d < f2) {
                    f2 = d;
                }
            }
        }
        if (bi != (int) b[o + 16] || bk != (int) b[o + 17]) {
            return null;
        }
        float n = rough.GetNoise(qx, qy, qz);
        if (depth < -pad - 1.2f * Math.abs(n) || depth > b[o + 15] + 3f * n + pad) {
            return null;
        }
        float edge = 0.5f * (f2 - f1) + pad;
        if (edge < 1.5f + 1.5f * Math.abs(n)) {
            return null;
        }
        // Rounded where the top meets the sides.
        if (depth + edge < 5f + 2.5f * n) {
            return null;
        }
        if (depth < 1.2f + pad && b[o + 18] < 0.95f && patch.GetNoise(qx, qz) > -0.1f) {
            return VoxelType.GRASS;
        }
        return shape.stone((int) Math.floor(qx), (int) Math.floor(qy), (int) Math.floor(qz), b[o + 19]);
    }
}
