package com.example.abyss.world.voxel;

import com.badlogic.gdx.utils.IntMap;

import java.util.Arrays;

/**
 * The small cubes of a chunk's {@link VoxelType#FINE} blocks: for each, 4×4×4 cubes a quarter
 * block wide, one material byte each (air for none), indexed {@link #sub}. Kept beside the
 * chunk's block array, sorted by block index ({@code y << 10 | z << 5 | x}).
 * <p>
 * Immutable: an edit makes a new one ({@link #without}, {@link #with}), so worker threads can read it while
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

    /**
     * The water the i-th fine block stands in: its id, if all of the block's cubes that aren't solid are water (or brine), else
     * air's. So a post on a lake's bed stands in water, and a wall with water on one side and air on the other doesn't.
     */
    public byte water(int i) {
        byte water = VoxelType.AIR.id();
        for (int k = i * CUBES; k < (i + 1) * CUBES; k++) {
            byte m = cubes[k];
            if (VoxelType.isSolid(m & 0xFF)) {
                continue;
            }
            if (!VoxelType.isWater(m & 0xFF) && m != VoxelType.BRINE.id()) {
                return VoxelType.AIR.id();
            }
            water = m;
        }
        return water;
    }

    /** Whether any of these blocks stands in water ({@link #water}). */
    public boolean anyInWater() {
        if (inWater == 0) {
            byte found = 1;
            for (int i = 0; i < keys.length && found == 1; i++) {
                found = (byte) (water(i) == VoxelType.AIR.id() ? 1 : 2);
            }
            inWater = found;
        }
        return inWater == 2;
    }

    /** {@link #anyInWater}: 0 while nobody has asked, 1 for no, 2 for yes. Two threads asking at once find the same. */
    private byte inWater;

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

    /**
     * These fine blocks with the ones in {@code added} (block index to {@value #CUBES} cubes) put
     * in, replacing any already there.
     */
    public FineBlocks with(IntMap<byte[]> added) {
        if (added.size == 0) {
            return this;
        }
        int[] extra = added.keys().toArray().toArray();
        Arrays.sort(extra);
        int[] k = new int[keys.length + extra.length];
        byte[] c = new byte[k.length * CUBES];
        int n = 0;
        int i = 0;
        int j = 0;
        while (i < keys.length || j < extra.length) {
            boolean mine = j == extra.length || (i < keys.length && keys[i] < extra[j]);
            if (mine) {
                k[n] = keys[i];
                System.arraycopy(cubes, i * CUBES, c, n * CUBES, CUBES);
                i++;
            } else {
                k[n] = extra[j];
                System.arraycopy(added.get(extra[j]), 0, c, n * CUBES, CUBES);
                if (i < keys.length && keys[i] == extra[j]) {
                    i++;
                }
                j++;
            }
            n++;
        }
        return new FineBlocks(Arrays.copyOf(k, n), Arrays.copyOf(c, n * CUBES));
    }

    /** Heap bytes held. */
    public int storageBytes() {
        return keys.length * (Integer.BYTES + CUBES);
    }
}
