package com.example.abyss.world.gen.island;

import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The pit's waterfalls. A stream rises at the back of a ledge, by the wall, runs out along the
 * ledge's top to its edge and pours off it as a sheet of {@link VoxelType#FALLING_WATER}. The
 * sheet falls until it lands, making a pool where it hits a ledge below, or, after
 * {@value #MAX_FALL} blocks without landing, frays into spray and is gone.
 * <p>
 * Everything is worked out once per seed from the finished island (its blocks, without water)
 * and kept as lists of blocks, so chunks and distant terrain only stamp the water in. Shared and
 * read-only once built.
 */
final class IslandWater {

    /** Ledge sites tried per level, and the most waterfalls a level gets. */
    private static final int TRIES_PER_LEVEL = 8;
    private static final int FALLS_PER_LEVEL = 2;
    /** A ledge must reach this far out from the wall to carry a stream. */
    private static final float MIN_REACH = 70f;
    /** Longest fall before the water has all turned to spray, and how long it takes to fray. */
    static final int MAX_FALL = 360;
    private static final int FRAY = 140;
    /** Blocks cleared above a stream's surface, so no bank or tree stands in it. */
    private static final int STREAM_CLEAR = 14;
    /** Coarsest distant-terrain voxel that still shows the sheets. */
    static final int MAX_STRIDE = 8;

    /** One waterfall: its stream and pool blocks, and its sheet. */
    static final class Fall {
        /** Still water: the stream along the ledge and the pool below, as block coordinates. */
        int[] water = new int[0];
        int waterCount;
        /** Where the water leaves the ledge: the middle of the lip, at height {@code top}. */
        float ox;
        float oz;
        /** Unit vectors: out from the lip into the pit, and across the sheet. */
        float ux;
        float uz;
        float px;
        float pz;
        float halfWidth;
        /** The sheet runs from {@code top} down to {@code bottom}. */
        int top;
        int bottom;
        /** Whether it frays out instead of landing. */
        boolean frays;
        /** The ledge level it pours from, and its direction from the axis. */
        int level;
        float angle;
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;

        /** Blocks cleared above the stream: its banks and anything growing in it. */
        int[] carve = new int[0];
        int carveCount;

        void addCarve(int x, int y, int z) {
            if (carveCount * 3 == carve.length) {
                carve = java.util.Arrays.copyOf(carve, Math.max(48, carve.length * 2));
            }
            carve[carveCount * 3] = x;
            carve[carveCount * 3 + 1] = y;
            carve[carveCount * 3 + 2] = z;
            carveCount++;
            grow(x, y, z);
        }

        void addWater(int x, int y, int z) {
            if (waterCount * 3 == water.length) {
                water = java.util.Arrays.copyOf(water, Math.max(48, water.length * 2));
            }
            water[waterCount * 3] = x;
            water[waterCount * 3 + 1] = y;
            water[waterCount * 3 + 2] = z;
            waterCount++;
            grow(x, y, z);
        }

        /** How far out from the lip the water has been carried after falling {@code drop} blocks. */
        static float arc(float drop) {
            return Math.min(9f, 0.75f * (float) Math.sqrt(drop));
        }

        /** The sheet's thickness and half-width after falling {@code drop} blocks: it spreads. */
        static float thickness(float drop) {
            return 2.5f + Math.min(3.5f, drop / 90f);
        }

        float spread(float drop) {
            return halfWidth + Math.min(7f, drop / 35f);
        }

        /**
         * Whether the sheet fills the point (x, y, z), counting it in if it comes within
         * {@code pad} blocks (half a distant-terrain voxel). Up close its sides are ragged.
         */
        boolean sheetAt(float x, int y, float z, float pad) {
            if (y > top || y < bottom) {
                return false;
            }
            float drop = top - y;
            float rx = x - ox;
            float rz = z - oz;
            float a = rx * ux + rz * uz - arc(drop);
            if (a < -pad || a > thickness(drop) + pad) {
                return false;
            }
            float l = Math.abs(rx * px + rz * pz);
            float hw = spread(drop);
            if (l > hw + pad) {
                return false;
            }
            if (pad == 0f && l > hw - 1.5f) {
                int h = IslandShape.mix(IslandShape.mix((int) x * 31 + (int) z, y, 0x5EE7), (int) x, (int) z);
                if ((h & 1) == 0) {
                    return false;
                }
            }
            return !frayedAt((int) x, y, (int) z);
        }

        void grow(int x, int y, int z) {
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
            maxZ = Math.max(maxZ, z);
        }

        boolean overlaps(int x0, int y0, int z0, int x1, int y1, int z1) {
            return maxX >= x0 && minX <= x1 && maxY >= y0 && minY <= y1 && maxZ >= z0 && minZ <= z1;
        }

        /** Whether the sheet's block at height y has frayed away; a hash decides per block. */
        boolean frayedAt(int x, int y, int z) {
            if (!frays || y >= bottom + FRAY) {
                return false;
            }
            float keep = (y - bottom) / (float) FRAY;
            int h = IslandShape.mix(IslandShape.mix(x * 31 + z, y, 0xFA11), x, z);
            return ((h >>> 8) & 1023) / 1023f > keep * keep;
        }
    }

    private static final Map<Long, List<Fall>> BY_SEED = new ConcurrentHashMap<>();

    private IslandWater() {
    }

    /** The waterfalls of the island with this seed, worked out on first use. */
    static List<Fall> forSeed(long seed) {
        return BY_SEED.computeIfAbsent(seed, s -> build(new IslandProcessor(s, false)));
    }

    // ------------------------------------------------------------------ building

    private static List<Fall> build(IslandProcessor island) {
        IslandShape shape = island.shape();
        List<Fall> falls = new ArrayList<>();
        float[] ledge = new float[2];
        for (int k = 0; k < IslandShape.LEDGES; k++) {
            int made = 0;
            for (int t = 0; t < TRIES_PER_LEVEL && made < FALLS_PER_LEVEL; t++) {
                int hash = IslandShape.mix(IslandShape.mix(shape.seed(), k, 0x57EA), t, 0xF411);
                if (((hash >>> 4) & 255) > 150) {
                    continue;
                }
                float angle = (float) (((hash >>> 12) & 4095) / 4096.0 * 2 * Math.PI - Math.PI);
                float dx = (float) Math.cos(angle);
                float dz = (float) Math.sin(angle);
                float pitR = shape.pitRadius(dx, dz);
                shape.ledge(k, angle, dx, dz, pitR, ledge);
                if (ledge[0] < MIN_REACH || tooClose(falls, k, angle)) {
                    continue;
                }
                float halfWidth = 3f + ((hash >>> 24) & 7) * 0.9f;
                Fall fall = make(island, k, dx, dz, pitR, ledge[1], halfWidth);
                if (fall != null) {
                    fall.level = k;
                    fall.angle = angle;
                    falls.add(fall);
                    made++;
                }
            }
        }
        return List.copyOf(falls);
    }

    private static boolean tooClose(List<Fall> falls, int k, float angle) {
        for (Fall f : falls) {
            if (Math.abs(f.level - k) <= 1 && Math.abs(IslandShape.wrapAngle(f.angle - angle)) < 0.25f) {
                return true;
            }
        }
        return false;
    }

    /**
     * Lays a stream along ledge k's top in direction (dx, dz), from the wall out to the ledge's
     * edge, and the fall from there. Null if there is no clear edge to pour from.
     */
    private static Fall make(IslandProcessor island, int k, float dx, float dz, float pitR, float levelTop,
                             float halfWidth) {
        float px = -dz;
        float pz = dx;
        int y = (int) Math.floor(levelTop);
        float edge = IslandShape.wallRadius(y, pitR);
        // Walk out from the wall along the centre line to the last column with ledge on top.
        int lastTop = Integer.MIN_VALUE;
        int lastS = -1;
        int[] tops = new int[(int) IslandShape.LEDGE_MAX_REACH + 30];
        for (int s = 2; s < tops.length; s++) {
            // Ledge tops fall gently towards their edge: look near the last top found.
            int expect = lastS >= 0 ? lastTop : y - Math.round(0.04f * s);
            int top = topAround(island, Math.round((edge - s) * dx), Math.round((edge - s) * dz), expect);
            tops[s] = top;
            if (top == Integer.MIN_VALUE) {
                if (lastS > 20) {
                    break;
                }
                continue;
            }
            if (lastS >= 0 && Math.abs(top - lastTop) > 2) {
                break; // a step: a ramp or the wall, not a stream bed
            }
            lastTop = top;
            lastS = s;
        }
        if (lastS < 30) {
            return null;
        }
        Fall fall = new Fall();
        // Every block whose middle lies on the stream's strip, from the wall out to the lip.
        float inner = edge - 2f;
        float outer = edge - lastS;
        int bx0 = (int) Math.floor(Math.min(inner * dx, outer * dx) - halfWidth - 1);
        int bx1 = (int) Math.ceil(Math.max(inner * dx, outer * dx) + halfWidth + 1);
        int bz0 = (int) Math.floor(Math.min(inner * dz, outer * dz) - halfWidth - 1);
        int bz1 = (int) Math.ceil(Math.max(inner * dz, outer * dz) + halfWidth + 1);
        for (int z = bz0; z <= bz1; z++) {
            for (int x = bx0; x <= bx1; x++) {
                float cx = x + 0.5f;
                float cz = z + 0.5f;
                int s = Math.round(edge - (cx * dx + cz * dz));
                float l = cx * px + cz * pz;
                if (s < 2 || s > lastS || Math.abs(l) > halfWidth || tops[s] == Integer.MIN_VALUE) {
                    continue;
                }
                // A level surface across the stream at the middle's height, cut into the ground
                // around it, filling any dip below it.
                int level = tops[s];
                fall.addWater(x, level, z);
                for (int up = 1; up <= STREAM_CLEAR; up++) {
                    fall.addCarve(x, level + up, z);
                }
                IslandProcessor.Column col = island.column(x, z, 1);
                for (int down = 1; down <= 3 && island.typeAt(col, level - down, 1) == VoxelType.AIR; down++) {
                    fall.addWater(x, level - down, z);
                }
            }
        }
        // The sheet leaves the lip just past the last column of ledge, as wide as the stream.
        fall.top = lastTop;
        fall.ox = (edge - lastS - 0.5f) * dx;
        fall.oz = (edge - lastS - 0.5f) * dz;
        fall.ux = -dx;
        fall.uz = -dz;
        fall.px = px;
        fall.pz = pz;
        fall.halfWidth = halfWidth;
        // Follow the middle of the sheet down until it hits something.
        int land = Integer.MIN_VALUE;
        int floor = Math.max(fall.top - MAX_FALL, IslandShape.FLOOR_Y + 1);
        int cx = 0;
        int cz = 0;
        IslandProcessor.Column c = null;
        for (int yy = fall.top; yy >= floor; yy--) {
            float drop = fall.top - yy;
            float out = Fall.arc(drop) + Fall.thickness(drop) / 2f;
            int x = Math.round(fall.ox + fall.ux * out);
            int z = Math.round(fall.oz + fall.uz * out);
            if (c == null || x != cx || z != cz) {
                cx = x;
                cz = z;
                c = island.column(x, z, 1);
            }
            if (island.typeAt(c, yy, 1) != VoxelType.AIR) {
                land = yy;
                break;
            }
        }
        if (land == Integer.MIN_VALUE) {
            // Nothing to land on: spray after a long drop, or cut off at the island's floor.
            fall.frays = floor == fall.top - MAX_FALL;
            fall.bottom = floor;
        } else {
            fall.bottom = land + 1;
            pool(island, fall, cx, land, cz, (int) fall.spread(fall.top - land) + 3);
        }
        if (fall.top - fall.bottom < 6) {
            return null;
        }
        // Bounds: the sheet at its top and at its widest, furthest-out bottom.
        float drop = fall.top - fall.bottom;
        float far = Fall.arc(drop) + Fall.thickness(drop);
        float hw = fall.spread(drop);
        for (float a : new float[]{0f, far}) {
            for (float l : new float[]{-hw, hw}) {
                fall.grow((int) Math.floor(fall.ox + fall.ux * a + fall.px * l), fall.top,
                        (int) Math.floor(fall.oz + fall.uz * a + fall.pz * l));
                fall.grow((int) Math.ceil(fall.ox + fall.ux * a + fall.px * l), fall.bottom,
                        (int) Math.ceil(fall.oz + fall.uz * a + fall.pz * l));
            }
        }
        return fall;
    }

    /** Fills the dips of the ground around where a fall lands with water, one block deep. */
    private static void pool(IslandProcessor island, Fall fall, int cx, int land, int cz, int radius) {
        for (int z = cz - radius; z <= cz + radius; z++) {
            for (int x = cx - radius; x <= cx + radius; x++) {
                int ddx = x - cx;
                int ddz = z - cz;
                if (ddx * ddx + ddz * ddz > radius * radius) {
                    continue;
                }
                int top = topAround(island, x, z, land);
                if (top != Integer.MIN_VALUE && Math.abs(top - land) <= 1) {
                    fall.addWater(x, top, z);
                }
            }
        }
    }

    /**
     * The highest solid block with open air above it within 4 blocks of height {@code y} in
     * column (x, z), or {@link Integer#MIN_VALUE} if there is none.
     */
    private static int topAround(IslandProcessor island, int x, int z, int y) {
        IslandProcessor.Column c = island.column(x, z, 1);
        boolean airAbove = island.typeAt(c, y + 5, 1) == VoxelType.AIR;
        for (int yy = y + 4; yy >= y - 4; yy--) {
            boolean solid = VoxelType.isSolid(island.typeAt(c, yy, 1).id());
            if (solid && airAbove) {
                return yy;
            }
            airAbove = !solid;
        }
        return Integer.MIN_VALUE;
    }

    // ------------------------------------------------------------------ stamping

    /**
     * Writes the water into rows {@code fromRow} to {@code toRow} of a chunk's blocks (index
     * {@code y << 10 | z << 5 | x}): still water replaces the ledge's top block, the sheet fills
     * open air.
     */
    static void stamp(List<Fall> falls, byte[] blocks, int baseX, int baseY, int baseZ, int fromRow, int toRow) {
        int y0 = baseY + fromRow;
        int y1 = baseY + toRow - 1;
        int x1 = baseX + 31;
        int z1 = baseZ + 31;
        byte water = VoxelType.WATER.id();
        byte falling = VoxelType.FALLING_WATER.id();
        byte air = VoxelType.AIR.id();
        for (Fall f : falls) {
            if (!f.overlaps(baseX, y0, baseZ, x1, y1, z1)) {
                continue;
            }
            byte clear = VoxelType.AIR.id();
            for (int i = 0; i < f.carveCount; i++) {
                int x = f.carve[3 * i] - baseX;
                int y = f.carve[3 * i + 1] - baseY;
                int z = f.carve[3 * i + 2] - baseZ;
                if (x >= 0 && x < 32 && z >= 0 && z < 32 && y >= fromRow && y < toRow) {
                    blocks[(y << 10) | (z << 5) | x] = clear;
                }
            }
            for (int i = 0; i < f.waterCount; i++) {
                int x = f.water[3 * i] - baseX;
                int y = f.water[3 * i + 1] - baseY;
                int z = f.water[3 * i + 2] - baseZ;
                if (x >= 0 && x < 32 && z >= 0 && z < 32 && y >= fromRow && y < toRow) {
                    blocks[(y << 10) | (z << 5) | x] = water;
                }
            }
            int top = Math.min(f.top, y1);
            int bottom = Math.max(f.bottom, y0);
            int fx0 = Math.max(f.minX, baseX);
            int fx1 = Math.min(f.maxX, x1);
            int fz0 = Math.max(f.minZ, baseZ);
            int fz1 = Math.min(f.maxZ, z1);
            for (int wy = bottom; wy <= top; wy++) {
                for (int wz = fz0; wz <= fz1; wz++) {
                    for (int wx = fx0; wx <= fx1; wx++) {
                        int idx = ((wy - baseY) << 10) | ((wz - baseZ) << 5) | (wx - baseX);
                        if (blocks[idx] == air && f.sheetAt(wx + 0.5f, wy, wz + 0.5f, 0f)) {
                            blocks[idx] = falling;
                        }
                    }
                }
            }
        }
    }

    /**
     * Distant terrain: a coarse voxel that the sheet passes through becomes falling water if it is
     * open air. Streams and pools are smaller than a coarse voxel and left out.
     */
    static void stampCoarse(List<Fall> falls, int baseX, int baseY, int baseZ, int stride, int n,
                            int fromRow, int toRow, byte[] out) {
        if (stride > MAX_STRIDE) {
            return;
        }
        int x0 = baseX - stride;
        int y0 = baseY - stride + fromRow * stride;
        int z0 = baseZ - stride;
        int x1 = x0 + n * stride - 1;
        int y1 = baseY - stride + toRow * stride - 1;
        int z1 = z0 + n * stride - 1;
        byte falling = VoxelType.FALLING_WATER.id();
        byte air = VoxelType.AIR.id();
        for (Fall f : falls) {
            if (!f.overlaps(x0, y0, z0, x1, y1, z1)) {
                continue;
            }
            int rx0 = Math.max(0, Math.floorDiv(f.minX - x0, stride));
            int rx1 = Math.min(n - 1, Math.floorDiv(f.maxX - x0, stride));
            int rz0 = Math.max(0, Math.floorDiv(f.minZ - z0, stride));
            int rz1 = Math.min(n - 1, Math.floorDiv(f.maxZ - z0, stride));
            int ry0 = Math.max(fromRow, Math.floorDiv(f.bottom - (baseY - stride), stride));
            int ry1 = Math.min(toRow - 1, Math.floorDiv(f.top - (baseY - stride), stride));
            float pad = stride / 2f;
            for (int ry = ry0; ry <= ry1; ry++) {
                int wy = baseY + (ry - 1) * stride + stride / 2;
                for (int rz = rz0; rz <= rz1; rz++) {
                    float wz = z0 + rz * stride + stride / 2f;
                    for (int rx = rx0; rx <= rx1; rx++) {
                        float wx = x0 + rx * stride + stride / 2f;
                        int idx = (ry * n + rz) * n + rx;
                        if (out[idx] == air && f.sheetAt(wx, Math.min(f.top, Math.max(f.bottom, wy)), wz, pad)) {
                            out[idx] = falling;
                        }
                    }
                }
            }
        }
    }
}
