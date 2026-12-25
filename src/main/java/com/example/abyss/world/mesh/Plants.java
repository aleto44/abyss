package com.example.abyss.world.mesh;

import com.example.abyss.world.voxel.VoxelType;

/**
 * Small plants on top of blocks: tufts of grass, a few flowers and low tufts of moss, built from
 * cubes a sixteenth of a block across (drawn by {@code PlantRenderer}). They are decoration only:
 * not blocks, not solid, not stored. The mesher lists where they grow in each near chunk
 * ({@link ChunkMeshData#plants}), so they follow edits like the chunk's faces do.
 * <p>
 * One int per plant:
 * <pre>
 *   x | y &lt;&lt; 5 | z &lt;&lt; 10        the block it stands on, chunk-local
 *   | kind &lt;&lt; 15                 which model ({@link #KINDS})
 *   | dark &lt;&lt; 18                 how closed in the spot is, 0 (open) to 7, as faces store it
 *   | seed &lt;&lt; 21                 11 random bits: turn, height, offset, tint
 * </pre>
 */
public final class Plants {

    public static final int KINDS = 7;
    public static final int GRASS_SHORT = 0;
    public static final int GRASS_TALL = 1;
    public static final int GRASS_SPARSE = 2;
    public static final int FLOWER_YELLOW = 3;
    public static final int FLOWER_WHITE = 4;
    public static final int FLOWER_VIOLET = 5;
    /** Low, dense, in the moss's own colour. */
    public static final int MOSS_TUFT = 6;

    private Plants() {
    }

    public static int x(int plant) {
        return plant & 31;
    }

    public static int y(int plant) {
        return (plant >>> 5) & 31;
    }

    public static int z(int plant) {
        return (plant >>> 10) & 31;
    }

    public static int kind(int plant) {
        return (plant >>> 15) & 7;
    }

    public static int dark(int plant) {
        return (plant >>> 18) & 7;
    }

    /** 0..2047. */
    public static int seed(int plant) {
        return plant >>> 21;
    }

    static int pack(int x, int y, int z, int kind, int dark, int seed) {
        return x | y << 5 | z << 10 | kind << 15 | dark << 18 | (seed & 2047) << 21;
    }

    /**
     * What grows on the block at world (x, y, z), of material {@code block}, with air above it: a
     * kind, or -1 for nothing. Grass grows a tuft on most blocks and a flower on a few, in
     * patches, so flowers come in drifts; moss grows its own tufts on about half.
     */
    public static int kindFor(int block, int x, int y, int z) {
        int h = hash(x, y, z);
        int pick = h & 1023;
        if (block == VoxelType.MOSS.ordinal()) {
            return pick < 480 ? -1 : MOSS_TUFT;
        }
        if (block != VoxelType.GRASS.ordinal()) {
            return -1;
        }
        if (pick < 300) {
            return -1;
        }
        // Flowers in drifts: only where a coarse cell says so.
        int patch = hash(Math.floorDiv(x, 9), 7, Math.floorDiv(z, 9));
        if ((patch & 7) == 0 && pick < 420) {
            return FLOWER_YELLOW + (patch >>> 3) % 3;
        }
        if (pick < 520) {
            return GRASS_SPARSE;
        }
        return pick < 800 ? GRASS_SHORT : GRASS_TALL;
    }

    public static int seedFor(int x, int y, int z) {
        return hash(x * 7 + 3, y, z * 5 + 1) >>> 8;
    }

    private static int hash(int x, int y, int z) {
        int h = x * 0x27d4eb2d ^ y * 0x165667b1 ^ z * 0x5bd1e995;
        h ^= h >>> 15;
        h *= 0x2c1b3c6d;
        h ^= h >>> 12;
        return h & 0x7fffffff;
    }
}
