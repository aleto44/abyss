package com.example.abyss.world.gen.boiler;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.drain.DrainGenerator;
import com.example.abyss.world.voxel.VoxelType;

/**
 * The Boiler: where the sea's water, coming down the Drain, meets the core's heat. It erupts
 * on a cycle like a geyser and drives the breath (not modelled yet: the world doesn't change
 * over time). Everything here is ordered by distance from the core, which lies below the pit in
 * the middle of the floor, as around real hot springs and deep-sea vents:
 * <ul>
 *   <li>a ring of falling water from the Drain's mouth in the ceiling, fraying as it falls;</li>
 *   <li>the pit down to the Source, {@value #PIT_RADIUS} in radius, its rim of obsidian with
 *       channels of lava;</li>
 *   <li>then black basalt with pools of hot water and vent towers (black smokers): chimneys of
 *       rock built up by the minerals the hot water drops, 20–140 tall;</li>
 *   <li>and near the wall, where it is coolest, giant crystals growing out of the wall and the
 *       floor, as in the Naica cave, and mineral crust.</li>
 * </ul>
 * Life here runs on chemistry, not light (creatures are for later).
 */
public final class BoilerGenerator extends GridGenerator {

    public static final int TOP = Layer.THE_BOILER.getYStart();
    public static final int BOTTOM = Layer.THE_BOILER.getYEnd();
    public static final float RADIUS = 750f;
    public static final float PIT_RADIUS = 260f;
    static final int FLOOR = BOTTOM + 100;
    static final int FLARE = 130;
    private static final int VENT_CELL = 60;
    private static final int CRYSTAL_CELL = 70;
    /** Coarsest distant terrain that keeps the falling ring. */
    static final int FALL_MAX_STRIDE = 8;

    private final int seed;
    private final FastNoiseLite bulge;
    private final FastNoiseLite rough;
    private final FastNoiseLite floorNoise;
    private final FastNoiseLite channels;
    private final FastNoiseLite bands;

    private final float[] colFloor = new float[34 * 34];
    private final float[] colChannel = new float[34 * 34];
    private final float[] colFall = new float[34 * 34];

    public BoilerGenerator(long seed) {
        this.seed = (int) (seed ^ 0xB011L);
        bulge = noise(seed ^ 0xB012L, 1f, 2);
        rough = noise(seed ^ 0xB013L, 1f / 25f, 2);
        floorNoise = noise(seed ^ 0xB014L, 1f / 30f, 2);
        channels = noise(seed ^ 0xB015L, 1f / 90f, 2);
        bands = noise(seed ^ 0xB016L, 1f / 12f, 1);
    }

    /** The chamber's radius: the Drain's at the ceiling, flaring out; the pit's below the floor. */
    public static float meanRadius(int y) {
        if (y < FLOOR) {
            return PIT_RADIUS;
        }
        float t = clamp01((TOP - y) / (float) FLARE);
        float e = 1f - (1f - t) * (1f - t) * (1f - t);
        return DrainGenerator.RADIUS + (RADIUS - DrainGenerator.RADIUS) * e;
    }

    /** How high the floor is some way from the axis, give or take the lumps on it. */
    public static float floorAt(float r) {
        return FLOOR + 70f * smoothstep(560f, RADIUS, r);
    }

    @Override
    protected void columns(int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        for (int col = 0; col < n * n; col++) {
            int x = colX[col];
            int z = colZ[col];
            float r = colR[col];
            // Pillow-lava lumps near the pit, rising towards the wall.
            float lumps = floorNoise.GetNoise(x, z);
            colFloor[col] = FLOOR + 6f * lumps + 70f * smoothstep(560f, RADIUS, r);
            colChannel[col] = Math.abs(channels.GetNoise(x, z));
            int h = mix(seed, x, z);
            // The falling ring: each column falls its own way before fraying.
            colFall[col] = r > DrainGenerator.RADIUS - 14f && r < DrainGenerator.RADIUS + 2f && unit(h, 0) < 0.85f ? TOP - 150f - 330f * unit(h, 10) : 1e9f;
        }
    }

    /** How far from the axis the wall is at some height, in the direction (dx, dz) of length one, but for how rough it is. */
    public float wallAt(int y, float dx, float dz) {
        float wall = meanRadius(y);
        if (y >= FLOOR - 20) {
            float hall = smoothstep(TOP, TOP - FLARE, y);
            wall += 50f * hall * bulge.GetNoise(dx * 3f, y / 250f, dz * 3f);
        }
        return wall;
    }

    @Override
    protected VoxelType block(int col, int x, int y, int z, int stride) {
        float r = colR[col];
        if (y < FLOOR && y + stride > FLOOR && r > PIT_RADIUS + 10f && colFloor[col] >= FLOOR) {
            y = FLOOR; // a distant voxel the floor's surface runs through, though its middle lies under it
        }
        float wall = wallAt(y, colDx[col], colDz[col]);
        if (r > wall + 40f) {
            return VoxelType.BASALT;
        }
        float into = r - wall - 10f * rough.GetNoise(x, y, z);
        if (into >= 0f) {
            // Mineral crust and streaks down the wall.
            if (into < Math.max(3f, 1.6f * stride) && y > FLOOR) {
                float b = bands.GetNoise(x * 0.3f, y, z * 0.3f);
                return b > 0.35f ? VoxelType.OCHRE : b < -0.5f ? VoxelType.SALT : VoxelType.BASALT;
            }
            return y < FLOOR ? VoxelType.OBSIDIAN : VoxelType.BASALT;
        }
        if (y < FLOOR) {
            return VoxelType.AIR; // the pit
        }
        float floor = colFloor[col];
        if (r > PIT_RADIUS && y <= floor) {
            float d = floor - y;
            if (r < 420f) {
                // Obsidian with lava channels winding through it.
                if (colChannel[col] < 0.07f && d < Math.max(3f, stride)) {
                    return VoxelType.LAVA;
                }
                return VoxelType.OBSIDIAN;
            }
            if (r < 640f) {
                if (d < Math.max(2f, stride) && floorNoise.GetNoise(x + 700f, z) > 0.55f) {
                    return VoxelType.WATER; // a hot pool
                }
                return VoxelType.BASALT;
            }
            return d < Math.max(1f, stride) ? VoxelType.SALT : VoxelType.BASALT;
        }
        // The ring is 16 blocks wide, so distant terrain up to 8-block voxels still catches it.
        if (stride <= FALL_MAX_STRIDE && y > colFall[col]) {
            return VoxelType.FALLING_WATER;
        }
        return VoxelType.AIR;
    }

    @Override
    protected void stamp(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        int last = (n - 1) * stride;
        if (oy + fromRow * stride > FLOOR + 750) {
            return;
        }
        vents(out, ox, oy, oz, stride, n, fromRow, toRow, last);
        crystals(out, ox, oy, oz, stride, n, fromRow, toRow, last);
    }

    /** Vent towers on the basalt ring. */
    private void vents(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow, int last) {
        int i0 = Math.floorDiv(ox - 20, VENT_CELL);
        int i1 = Math.floorDiv(ox + last + 20, VENT_CELL);
        int k0 = Math.floorDiv(oz - 20, VENT_CELL);
        int k1 = Math.floorDiv(oz + last + 20, VENT_CELL);
        float[] v = new float[6];
        for (int k = k0; k <= k1; k++) {
            for (int i = i0; i <= i1; i++) {
                if (!vent(seed, i, k, v)) {
                    continue;
                }
                float x = v[0];
                float z = v[1];
                float base = v[2];
                float top = base + v[3];
                float rb = v[4];
                float rt = v[5];
                float mid = base + v[3] * 0.55f;
                rod(out, ox, oy, oz, stride, n, fromRow, toRow, x, base, z, x, mid, z, rb, VoxelType.BASALT, 1);
                rod(out, ox, oy, oz, stride, n, fromRow, toRow, x, mid, z, x, top - 5f, z, (rb + rt) * 0.5f, VoxelType.BASALT, 1);
                rod(out, ox, oy, oz, stride, n, fromRow, toRow, x, top - 5f, z, x, top, z, rt + 0.8f, VoxelType.OCHRE, 1);
            }
        }
    }

    /**
     * The vent tower in grid cell (i, k), if it has one: x, z, base, height, radius at the base
     * and at the top, into {@code out}.
     */
    private static boolean vent(int seed, int i, int k, float[] out) {
        int h = mix(seed, i, k, 0x7E47);
        if (unit(h, 0) >= 0.6f) {
            return false;
        }
        float x = (i + 0.2f + 0.6f * unit(h, 10)) * VENT_CELL;
        float z = (k + 0.2f + 0.6f * unit(h, 20)) * VENT_CELL;
        float r = (float) Math.sqrt(x * x + z * z);
        if (r < 430f || r > 630f) {
            return false;
        }
        int h2 = mix(h, 1);
        out[0] = x;
        out[1] = z;
        out[2] = FLOOR - 4f;
        out[3] = 20f + 120f * unit(h2, 0) * unit(h2, 10);
        out[4] = 4f + 5f * unit(h2, 20);
        out[5] = 1.8f + 2f * unit(mix(h2, 2), 0);
        return true;
    }

    /** Where the vent towers' mouths are, x, top, z each, for the steam over them. */
    public static java.util.List<float[]> ventMouths(long worldSeed) {
        int seed = (int) (worldSeed ^ 0xB011L);
        java.util.List<float[]> mouths = new java.util.ArrayList<>();
        float[] v = new float[6];
        int reach = 700 / VENT_CELL + 1;
        for (int k = -reach; k <= reach; k++) {
            for (int i = -reach; i <= reach; i++) {
                if (vent(seed, i, k, v)) {
                    mouths.add(new float[]{v[0], v[2] + v[3], v[1]});
                }
            }
        }
        return mouths;
    }

    /** Giant crystals from the wall and the floor near it. */
    private void crystals(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow, int last) {
        float reach = 200f;
        int i0 = Math.floorDiv(ox - (int) reach, CRYSTAL_CELL);
        int i1 = Math.floorDiv(ox + last + (int) reach, CRYSTAL_CELL);
        int k0 = Math.floorDiv(oz - (int) reach, CRYSTAL_CELL);
        int k1 = Math.floorDiv(oz + last + (int) reach, CRYSTAL_CELL);
        for (int k = k0; k <= k1; k++) {
            for (int i = i0; i <= i1; i++) {
                int h = mix(seed, i, k, 0xC257);
                float x = (i + 0.5f) * CRYSTAL_CELL;
                float z = (k + 0.5f) * CRYSTAL_CELL;
                float r = (float) Math.sqrt(x * x + z * z);
                if (r < 560f || r > RADIUS + 60f) {
                    continue;
                }
                int count = 1 + (h >>> 30);
                for (int c = 0; c < count; c++) {
                    int hc = mix(h, c + 3);
                    float a = (float) Math.atan2(z, x) + 0.06f * (unit(hc, 0) - 0.5f);
                    float ca = (float) Math.cos(a);
                    float sa = (float) Math.sin(a);
                    boolean fromFloor = unit(hc, 10) < 0.45f;
                    float sr = fromFloor ? 600f + 120f * unit(hc, 20) : RADIUS + 15f;
                    float sy = fromFloor ? FLOOR + 50f * smoothstep(560f, RADIUS, sr) : FLOOR + 30f + 520f * unit(hc, 20);
                    float sx = sr * ca;
                    float sz = sr * sa;
                    int h2 = mix(hc, 7);
                    float len = 40f + 130f * unit(h2, 0);
                    float rad = 2.5f + 4.5f * unit(h2, 10);
                    // Inwards and tilted; up and out from the floor.
                    float tilt = (unit(h2, 20) - 0.5f) * 1.1f;
                    float side = (unit(mix(h2, 1), 0) - 0.5f) * 0.9f;
                    float dx = -ca + side * -sa;
                    float dz = -sa + side * ca;
                    float dy = fromFloor ? 0.9f + 0.6f * unit(mix(h2, 1), 10) : tilt;
                    float norm = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                    float ex = sx + len * dx / norm;
                    float ey = sy + len * dy / norm;
                    float ez = sz + len * dz / norm;
                    rod(out, ox, oy, oz, stride, n, fromRow, toRow, sx, sy, sz, ex, ey, ez, rad, VoxelType.CRYSTAL, 1);
                }
            }
        }
    }
}
