package com.example.abyss.world.voxel;

import com.example.abyss.WorldConstants;

import java.util.Arrays;

/**
 * Working buffer for generating one 32³ chunk. Holds the continuous density the feature
 * processors read and write, plus one block id byte per voxel. Generators reuse one
 * instance per thread; the finished blocks are copied into a {@code Chunk}.
 * Both arrays are indexed {@code y * 1024 + z * 32 + x}.
 */
public class VoxelData {

    public static final int SIZE = WorldConstants.CHUNK_SIZE;
    public static final int VOLUME = SIZE * SIZE * SIZE;

    private final float[] densityField = new float[VOLUME];
    private final byte[] blocks = new byte[VOLUME];
    private final FineGrid fine = new FineGrid();

    /** Resets every voxel to air with zero density. */
    public void clear() {
        Arrays.fill(densityField, 0f);
        Arrays.fill(blocks, VoxelType.AIR.id());
        fine.clear();
    }

    /** The small cubes of this chunk's {@code FINE} blocks, while it is generated. */
    public FineGrid fine() {
        return fine;
    }

    private static int idx(int x, int y, int z) {
        return (y << 10) | (z << 5) | x;
    }

    private static boolean inBounds(int x, int y, int z) {
        return x >= 0 && x < SIZE && y >= 0 && y < SIZE && z >= 0 && z < SIZE;
    }

    public float getDensity(int x, int y, int z) {
        if (!inBounds(x, y, z)) {
            return 0f;
        }
        return densityField[idx(x, y, z)];
    }

    public void setDensity(int x, int y, int z, float density) {
        if (inBounds(x, y, z)) {
            densityField[idx(x, y, z)] = density;
        }
    }

    public VoxelType getType(int x, int y, int z) {
        if (!inBounds(x, y, z)) {
            return VoxelType.AIR;
        }
        return VoxelType.byId(blocks[idx(x, y, z)]);
    }

    public void setType(int x, int y, int z, VoxelType type) {
        if (inBounds(x, y, z)) {
            blocks[idx(x, y, z)] = type.id();
        }
    }

    public float[] getDensityField() {
        return densityField;
    }

    /** Block ids, one byte per voxel. Live array, not a copy. */
    public byte[] getBlocks() {
        return blocks;
    }
}
