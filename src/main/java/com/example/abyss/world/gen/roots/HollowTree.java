package com.example.abyss.world.gen.roots;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Hollow: the first and greatest tree of the forest, which grew right over the core, on the
 * axis. When the core sank on, the geyser it left came up through this tree; the steam killed it
 * and rotted it out from inside, and now it is a tube of dead wood the breath blows through. It
 * is the way down through two layers.
 * <p>
 * Like a fig's, its trunk is many roots grown together: {@value #STRANDS} strands, each 20–50
 * thick, standing in a ring round the hollow, wandering, swelling and parting so that the rot has
 * opened gaps between them. Their bark is furrowed, their insides rotten.
 * <ul>
 *   <li>its broken stump stands in a crater on the Cloud Floor, every strand snapped off at its
 *       own height, so the rim is a ring of splintered columns; its dead roots pour out of it
 *       across the land ({@link RootedForest});</li>
 *   <li>its taproot, the same strands thinner and closer, is the shaft through the Splinters'
 *       stone, the steam's minerals streaking it;</li>
 *   <li>its trunk, about 250 across, hangs from the forest's ceiling, its strands splaying out
 *       into the ceiling at the top and broken off at the bottom, above the whirlpool, where
 *       rootlets hang from the break.</li>
 * </ul>
 * Inside, bracket fungus grows in great shelves out of the rotten wood, every 50–80 blocks, on
 * alternating sides, so there is no straight view down: you drop from shelf to shelf, and you
 * don't see the next layer until you reach it.
 * <p>
 * Each generator that draws it asks {@link #block} first near the axis. The strands' paths are
 * built once per seed and shared; an instance only adds noise, so keep one per generator.
 */
public final class HollowTree {

    /** Radius of the hollow inside. */
    public static final float INNER = 100f;
    /** Where the trunk broke off, above the whirlpool (the strands break within 60 of it). */
    public static final int BOTTOM = -6470;
    /** How many root strands make up the trunk. */
    static final int STRANDS = 30;
    private static final int CEILING = RootedForest.CEILING;
    private static final int GROUND = RootedForest.GROUND;
    /** Shelves stay clear of the layer boundaries, where the shaft must run straight on. */
    private static final int[] BOUNDARIES = {-4800, -5800};
    /** How far the taproot's middle wanders off the axis. */
    private static final float WANDER = 26f;
    /** Rows of the strand table: from the lowest rootlet to above the tallest splinter. */
    private static final int Y_MIN = BOTTOM - 260;
    private static final int Y_MAX = GROUND + 140;

    /** Strand positions and radii per row, built once per seed. */
    private record Strands(float[] x, float[] z, float[] r, float[] ringIn, float[] ringOut,
                           float[] shelfY, float[] shelfX, float[] shelfZ, float[] shelfReach, float[] shelfThick) {
    }

    private static final Map<Long, Strands> BY_SEED = new ConcurrentHashMap<>();

    private final Strands s;
    private final FastNoiseLite inner;
    private final FastNoiseLite holes;
    private final FastNoiseLite streaks;

    public HollowTree(long seed) {
        s = BY_SEED.computeIfAbsent(seed, HollowTree::build);
        inner = GridGenerator.noise(seed ^ 0x4011L, 1f / 40f, 2);
        holes = GridGenerator.noise(seed ^ 0x4013L, 1f / 16f, 2);
        streaks = GridGenerator.noise(seed ^ 0x4015L, 1f / 9f, 1);
    }

    /** How far out from the axis the tree reaches at most: callers check it from here in. */
    public static float reach() {
        return 260f;
    }

    /** Radius of the ring the strands stand on at height y. */
    static float ring(float y) {
        if (y > GROUND) {
            // The stump: strands leaning out a little, as a broken stump's wood splays.
            return INNER + 10f + 18f * GridGenerator.smoothstep(GROUND, GROUND + 120f, y);
        }
        if (y > CEILING) {
            return INNER + 9f;
        }
        // The trunk: thick walls, flaring out into the ceiling at the top.
        return INNER + 26f + 75f * (float) Math.pow(GridGenerator.smoothstep(CEILING - 170f, CEILING, y), 2);
    }

    private static Strands build(long seed) {
        SplittableRandom rnd = new SplittableRandom(seed ^ 0x4016L);
        int rows = Y_MAX - Y_MIN + 1;
        float[] x = new float[rows * STRANDS];
        float[] z = new float[rows * STRANDS];
        float[] r = new float[rows * STRANDS];
        float[] ringIn = new float[rows];
        float[] ringOut = new float[rows];
        for (int i = 0; i < STRANDS; i++) {
            float a0 = (float) (Math.PI * 2 * (i + 0.6 * (rnd.nextDouble() - 0.5)) / STRANDS);
            float wa = 0.04f + 0.08f * (float) rnd.nextDouble();
            float wl = 90f + 220f * (float) rnd.nextDouble();
            float wp = (float) (rnd.nextDouble() * Math.PI * 2);
            float twist = 0.0004f * (float) (rnd.nextDouble() - 0.5);
            float out = 4f + 6f * (float) rnd.nextDouble();
            float ol = 60f + 140f * (float) rnd.nextDouble();
            float op = (float) (rnd.nextDouble() * Math.PI * 2);
            float size = 0.7f + 0.6f * (float) rnd.nextDouble();
            float sl = 40f + 60f * (float) rnd.nextDouble();
            float sp = (float) (rnd.nextDouble() * Math.PI * 2);
            // Each strand snapped at its own height: the stump's splintered rim, the trunk's break.
            float top = GROUND + 25f + 105f * (float) rnd.nextDouble();
            float bottom = BOTTOM + 60f - 70f * (float) rnd.nextDouble();
            boolean rootlet = rnd.nextDouble() < 0.4;
            float rootletEnd = bottom - 50f - 150f * (float) rnd.nextDouble();
            float drift = (float) (rnd.nextDouble() - 0.5) * 40f;
            for (int row = 0; row < rows; row++) {
                int y = Y_MIN + row;
                float a = a0 + wa * (float) Math.sin(y / wl + wp) + twist * (y - GROUND);
                float rc = ring(y) + out * (float) Math.sin(y / ol + op);
                float base = y > CEILING ? 9f : 17f;
                float rad = base * size * (1f + 0.22f * (float) Math.sin(y / sl + sp));
                if (y > top - 14f) {
                    // The splintered end: tapering to a point.
                    rad *= Math.max(0f, (top - y) / 14f);
                }
                if (y < bottom) {
                    if (rootlet && y > rootletEnd) {
                        // A rootlet hanging from the break, thinning and drifting.
                        float f = (bottom - y) / (bottom - rootletEnd);
                        rad = Math.max(1.2f, rad * 0.35f * (1f - f));
                        rc += drift * f;
                    } else {
                        rad = 0f;
                    }
                } else if (y < bottom + 12f) {
                    rad *= 0.6f + 0.4f * (y - bottom) / 12f;
                }
                int k = row * STRANDS + i;
                x[k] = (float) Math.cos(a) * rc;
                z[k] = (float) Math.sin(a) * rc;
                r[k] = Math.max(0f, rad);
            }
        }
        for (int row = 0; row < rows; row++) {
            float lo = Float.MAX_VALUE;
            float hi = 0f;
            for (int i = 0; i < STRANDS; i++) {
                int k = row * STRANDS + i;
                if (r[k] <= 0f) {
                    continue;
                }
                float d = (float) Math.sqrt(x[k] * x[k] + z[k] * z[k]);
                lo = Math.min(lo, d - r[k]);
                hi = Math.max(hi, d + r[k]);
            }
            ringIn[row] = lo;
            ringOut[row] = hi;
        }

        java.util.List<float[]> shelves = new java.util.ArrayList<>();
        float angle = (float) (rnd.nextDouble() * Math.PI * 2);
        for (float y = GROUND - 40; y > BOTTOM + 70; y -= 50f + 30f * (float) rnd.nextDouble()) {
            boolean near = false;
            for (int b : BOUNDARIES) {
                near |= Math.abs(y - b) < 30f;
            }
            if (near) {
                continue;
            }
            // Roughly opposite the last one, so together they cover the whole hollow.
            angle += (float) (Math.PI + (rnd.nextDouble() - 0.5) * 1.6);
            float reach = (1.05f + 0.6f * (float) rnd.nextDouble()) * INNER;
            float thick = 3f + 4f * (float) rnd.nextDouble();
            shelves.add(new float[]{y, (float) Math.cos(angle) * INNER, (float) Math.sin(angle) * INNER, reach, thick});
        }
        int n = shelves.size();
        float[][] sh = new float[5][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < 5; j++) {
                sh[j][i] = shelves.get(i)[j];
            }
        }
        return new Strands(x, z, r, ringIn, ringOut, sh[0], sh[1], sh[2], sh[3], sh[4]);
    }

    /** Radius of the hollow at height y in direction (dx, dz): ragged where it rotted. */
    public float inner(int y, float dx, float dz) {
        return INNER + 9f * inner.GetNoise(dx * 50f, y, dz * 50f);
    }

    /**
     * The block at (x, y, z), r from the axis in direction (dx, dz): the dead wood, the hollow
     * inside it (air, or a fungus shelf), or null outside the tree.
     */
    public VoxelType block(int x, int y, int z, float r, float dx, float dz, int stride) {
        if (r > reach() || y < Y_MIN || y > Y_MAX) {
            return null;
        }
        boolean stone = y < GROUND && y > CEILING;
        if (stone) {
            // The taproot wanders as it climbs, centred again where it meets the trunk and the stump.
            float t = (float) (GROUND - y) / (GROUND - CEILING);
            float amp = WANDER * (float) Math.sin(Math.PI * t);
            float turn = 1.3f + 2.1f * (float) Math.PI * t;
            x -= Math.round(amp * (float) Math.cos(turn));
            z -= Math.round(amp * (float) Math.sin(turn));
            r = (float) Math.sqrt((float) x * x + (float) z * z);
            dx = x / Math.max(r, 1f);
            dz = z / Math.max(r, 1f);
        }
        int row = y - Y_MIN;
        if (r >= s.ringIn[row] && r <= s.ringOut[row]) {
            VoxelType w = strand(x, y, z, row, stone, stride);
            if (w != null) {
                return w;
            }
        }
        if (r < inner(y, dx, dz) && y >= BOTTOM - 60 && y < GROUND + 140) {
            return shelf(x, y, z, stride);
        }
        return null;
    }

    /** The wood of whichever strand is at (x, y, z), or null between them. */
    private VoxelType strand(int x, int y, int z, int row, boolean stone, int stride) {
        int base = row * STRANDS;
        for (int i = 0; i < STRANDS; i++) {
            float sr = s.r[base + i];
            if (sr <= 0f) {
                continue;
            }
            float ex = x - s.x[base + i];
            float ez = z - s.z[base + i];
            float d2 = ex * ex + ez * ez;
            if (d2 >= sr * sr) {
                continue;
            }
            if (stride > 1) {
                return VoxelType.DEADWOOD;
            }
            float skin = sr - (float) Math.sqrt(d2);
            if (!stone && skin < 4f && holes.GetNoise(x, y * 0.5f, z) > 0.55f) {
                // Rotted through.
                return VoxelType.AIR;
            }
            if (skin < 2.2f) {
                // Facing into the hollow, in the stone: the steam's minerals.
                boolean in = ex * x + ez * z < 0f;
                if (stone && in && streaks.GetNoise(x, y * 0.15f, z) > 0.15f) {
                    return Math.floorMod(y, 7) < 2 ? VoxelType.OCHRE : VoxelType.SALT;
                }
                // Bark in furrows running along the strand.
                float a = (float) Math.atan2(ez, ex);
                int furrow = (int) Math.floor(a * sr * 0.33f + 0.04f * y + i * 1.7f);
                if (Math.floorMod(furrow, 3) == 0) {
                    return VoxelType.BARK;
                }
                if (!stone && y > CEILING - 300 && holes.GetNoise(x * 0.4f + 90f, y * 0.2f, z * 0.4f) > 0.35f) {
                    return VoxelType.MOSS;
                }
                return VoxelType.DEADWOOD;
            }
            return VoxelType.ROTWOOD;
        }
        return null;
    }

    /** A fungus shelf at (x, y, z) inside the hollow, ringed on top as brackets are; or air. */
    private VoxelType shelf(int x, int y, int z, int stride) {
        // Shelves run from the top down, at least 50 apart: only the nearest two can reach y.
        float[] shelfY = s.shelfY;
        int lo = 0;
        int hi = shelfY.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (shelfY[mid] > y) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        for (int i = Math.max(0, lo - 1); i < Math.min(shelfY.length, lo + 1); i++) {
            float sy = shelfY[i];
            if (y > sy + 0.5f * stride + 2f || y < sy - s.shelfThick[i] - stride) {
                continue;
            }
            float dx = x - s.shelfX[i];
            float dz = z - s.shelfZ[i];
            float d = (float) Math.sqrt(dx * dx + dz * dz);
            float reach = s.shelfReach[i] * (1f + 0.12f * holes.GetNoise(x * 0.5f, z * 0.5f));
            if (d >= reach) {
                continue;
            }
            // Thick at the wall, thinning to a lip; the top slightly domed.
            float t = d / reach;
            float thick = s.shelfThick[i] * (1f - 0.65f * t) + 1f;
            float topY = sy + 2f * (1f - t * t);
            if (y <= topY && y >= topY - Math.max(thick, stride)) {
                boolean ring = y > topY - 1.5f && Math.floorMod((int) (d / 6f), 3) == 0;
                return ring ? VoxelType.ROTWOOD : VoxelType.FUNGUS;
            }
        }
        return VoxelType.AIR;
    }
}
