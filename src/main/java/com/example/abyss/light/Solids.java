package com.example.abyss.light;

import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

/**
 * Which blocks of a chunk stop light, a bit each: {@code bits[y * 32 + z]} has x from the lowest bit up. A block of small cubes stops it if
 * it is closed from one side to the other, as a wall of boards or a floor is, and not if it is a post or a rail.
 */
final class Solids {

    static final int INTS = Chunk.SIZE * Chunk.SIZE;
    static final int[] NONE = new int[INTS];
    static final int[] ALL = new int[INTS];
    /** Of the 16 lines through a block of small cubes, so many must meet something. */
    private static final int CLOSED = 14;

    private static final boolean[] STOPS = new boolean[256];

    static {
        java.util.Arrays.fill(ALL, -1);
        for (int id = 0; id < VoxelType.count(); id++) {
            // Flames don't stand in their own light.
            STOPS[id] = VoxelType.isOpaque(id) && id != VoxelType.LAMP.ordinal();
        }
    }

    private Solids() {
    }

    /** Any thread: a change made meanwhile may or may not be in it. */
    static int[] of(Chunk chunk) {
        byte[] blocks = chunk.blocksOrNull();
        if (blocks == null) {
            return STOPS[chunk.uniformBlock()] ? ALL : NONE;
        }
        int[] bits = new int[INTS];
        int fine = VoxelType.FINE.ordinal();
        FineBlocks cubes = chunk.fine();
        for (int row = 0, i = 0; row < INTS; row++) {
            int line = 0;
            for (int x = 0; x < Chunk.SIZE; x++, i++) {
                int id = blocks[i] & 0xFF;
                if (STOPS[id] || id == fine && closed(cubes, i)) {
                    line |= 1 << x;
                }
            }
            bits[row] = line;
        }
        return bits;
    }

    /** Whether one block of a chunk does. */
    static boolean stops(Chunk chunk, int x, int y, int z) {
        int id = chunk.get(x, y, z);
        return STOPS[id] || id == VoxelType.FINE.ordinal() && closed(chunk.fine(), Chunk.index(x, y, z));
    }

    private static boolean closed(FineBlocks cubes, int index) {
        int f = cubes.find(index);
        if (f < 0) {
            return false;
        }
        int alongX = 0;
        int alongY = 0;
        int alongZ = 0;
        for (int sub = 0; sub < FineBlocks.CUBES; sub++) {
            if (STOPS[cubes.cube(f, sub)]) {
                int x = sub & 3;
                int z = sub >> 2 & 3;
                int y = sub >> 4;
                alongX |= 1 << y * 4 + z;
                alongY |= 1 << z * 4 + x;
                alongZ |= 1 << y * 4 + x;
            }
        }
        return Integer.bitCount(alongX) >= CLOSED || Integer.bitCount(alongY) >= CLOSED || Integer.bitCount(alongZ) >= CLOSED;
    }

    static boolean at(int[] bits, int x, int y, int z) {
        return (bits[(y & 31) << 5 | z & 31] >> (x & 31) & 1) != 0;
    }
}
