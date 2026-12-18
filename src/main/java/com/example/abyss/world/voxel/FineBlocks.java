package com.example.abyss.world.voxel;

import java.util.Arrays;

/**
 * The small cubes of a chunk's {@link VoxelType#FINE} blocks: for each, 4×4×4 cubes a quarter
 * block wide, one material byte each (air for none), indexed {@link #sub}. Kept beside the
 * chunk's block array, sorted by block index ({@code y << 10 | z << 5 | x}).
 * <p>
 * Immutable: an edit makes a new one ({@link #without}), so worker threads can read it while
 * the main thread edits the chunk.
 */
public final class FineBlocks {

    /** Cubes per block along an axis. */
    public static final int N = 4;
    /** Cubes per block. */
    public static final int CUBES = N * N * N;
    /** Width of a cube in blocks. */
    public static final float CUBE = 1f / N;

    public static final FineBlocks NONE = new FineBlocks(new int[0], new byte[0]);

    private final int[] keys;
    private final byte[] cubes;

    /** {@code keys} sorted, and {@code cubes} {@value #CUBES} bytes per key, in the same order. */
    FineBlocks(int[] keys, byte[] cubes) {
        this.keys = keys;
        this.cubes = cubes;
    }

    /** Index of cube (x, y, z), each 0..3, within its block: x fastest, then z, then y. */
    public static int sub(int x, int y, int z) {
        return (y * N + z) * N + x;
    }

    public int count() {
        return keys.length;
    }

    public boolean isEmpty() {
        return keys.length == 0;
    }

    /** Block index of the i-th fine block. */
    public int key(int i) {
        return keys[i];
    }

    /** Which fine block holds block index {@code index}, or -1. */
    public int find(int index) {
        int k = Arrays.binarySearch(keys, index);
        return k >= 0 ? k : -1;
    }

    /** Material of cube {@code sub} of the i-th fine block. */
    public int cube(int i, int sub) {
        return cubes[i * CUBES + sub] & 0xFF;
    }

    /** Material of cube {@code sub} of the block at {@code index}, or -1 if it isn't fine. */
    public int cubeAt(int index, int sub) {
        int i = find(index);
        return i < 0 ? -1 : cube(i, sub);
    }

    /**
     * What the i-th fine block mostly is: its commonest material other than air, if at least
     * {@code minCubes} cubes are not air, else air. For drawing it as one block.
     */
    public int dominant(int i, int minCubes) {
        int[] counts = new int[256];
        int solid = 0;
        int best = VoxelType.AIR.ordinal();
        for (int k = 0; k < CUBES; k++) {
            int m = cube(i, k);
            if (m == VoxelType.AIR.ordinal()) {
                continue;
            }
            solid++;
            if (++counts[m] > counts[best] || best == VoxelType.AIR.ordinal()) {
                best = m;
            }
        }
        return solid >= minCubes ? best : VoxelType.AIR.ordinal();
    }

    /** These fine blocks without the one at {@code index}. */
    public FineBlocks without(int index) {
        int i = find(index);
        if (i < 0) {
            return this;
        }
        int[] k = new int[keys.length - 1];
        byte[] c = new byte[cubes.length - CUBES];
        System.arraycopy(keys, 0, k, 0, i);
        System.arraycopy(keys, i + 1, k, i, keys.length - i - 1);
        System.arraycopy(cubes, 0, c, 0, i * CUBES);
        System.arraycopy(cubes, (i + 1) * CUBES, c, i * CUBES, cubes.length - (i + 1) * CUBES);
        return k.length == 0 ? NONE : new FineBlocks(k, c);
    }

    /** Heap bytes held. */
    public int storageBytes() {
        return keys.length * (Integer.BYTES + CUBES);
    }
}
