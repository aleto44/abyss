package com.example.abyss.world.voxel;

import java.util.Arrays;

/**
 * The small cubes of the chunk being generated: where generators write {@link VoxelType#FINE}
 * blocks. One per {@link VoxelData}; while a chunk is generated it is this thread's
 * {@link #active()} grid, so stamps deep inside a generator reach it without passing it along.
 * <p>
 * A block is made fine with {@link #edit} (keeping what was there in every cube) or
 * {@link #fresh}, which marks it {@code FINE} in the block array; its cubes are then set one by
 * one. A later generator may overwrite the block with a whole one, which drops its cubes.
 * {@link #finish} turns the result into {@link FineBlocks}, and a fine block whose cubes all came
 * out the same back into a whole block.
 */
public final class FineGrid {

    private static final ThreadLocal<FineGrid> ACTIVE = new ThreadLocal<>();
    private static final int VOLUME = VoxelData.VOLUME;
    private static final byte FINE = VoxelType.FINE.id();

    /** Per block index, its slot or -1; made on the first fine block, since most chunks have none. */
    private int[] slotOf;
    private int[] keys = new int[16];
    private byte[] cubes = new byte[16 * FineBlocks.CUBES];
    private int count;
    private int baseX;
    private int baseY;
    private int baseZ;


    /** The grid of the chunk this thread is generating, or null (distant terrain, or none). */
    public static FineGrid active() {
        return ACTIVE.get();
    }

    /** Starts a chunk whose lowest block is (baseX, baseY, baseZ) and makes this grid active. */
    public void begin(int baseX, int baseY, int baseZ) {
        clear();
        this.baseX = baseX;
        this.baseY = baseY;
        this.baseZ = baseZ;
        ACTIVE.set(this);
    }

    /** Ends generation on this thread: no grid is active. */
    public static void end() {
        ACTIVE.remove();
    }

    /** Goes on with a chunk that was put aside to generate another, or with none if {@code grid} is null. */
    public static void resume(FineGrid grid) {
        if (grid == null) {
            ACTIVE.remove();
        } else {
            ACTIVE.set(grid);
        }
    }

    public void clear() {
        for (int i = 0; i < count; i++) {
            slotOf[keys[i]] = -1;
        }
        count = 0;
    }

    public int baseX() {
        return baseX;
    }

    public int baseY() {
        return baseY;
    }

    public int baseZ() {
        return baseZ;
    }

    /** Block index of world block (x, y, z), or -1 outside the chunk. */
    public int index(int x, int y, int z) {
        int lx = x - baseX;
        int ly = y - baseY;
        int lz = z - baseZ;
        if ((lx | ly | lz) < 0 || lx >= VoxelData.SIZE || ly >= VoxelData.SIZE || lz >= VoxelData.SIZE) {
            return -1;
        }
        return (ly << 10) | (lz << 5) | lx;
    }

    /**
     * Makes block {@code index} fine, keeping what is there: a fine block keeps its cubes, a
     * whole one fills all its cubes with itself. Returns the slot to set cubes in.
     */
    public int edit(byte[] blocks, int index) {
        int slot = slotOf == null ? -1 : slotOf[index];
        if (blocks[index] == FINE && slot >= 0) {
            return slot;
        }
        byte was = blocks[index] == FINE ? VoxelType.AIR.id() : blocks[index];
        slot = slotFor(index);
        Arrays.fill(cubes, slot * FineBlocks.CUBES, (slot + 1) * FineBlocks.CUBES, was);
        blocks[index] = FINE;
        return slot;
    }

    /** Makes block {@code index} fine with every cube air. Returns its slot. */
    public int fresh(byte[] blocks, int index) {
        int slot = slotFor(index);
        Arrays.fill(cubes, slot * FineBlocks.CUBES, (slot + 1) * FineBlocks.CUBES, VoxelType.AIR.id());
        blocks[index] = FINE;
        return slot;
    }

    /**
     * As {@link #fresh}, for voxel {@code index} (as in a chunk) of a distant chunk, whose samples
     * have a border: it is sample {@code i} of {@code samples}.
     */
    public int freshSample(byte[] samples, int i, int index) {
        int slot = slotFor(index);
        Arrays.fill(cubes, slot * FineBlocks.CUBES, (slot + 1) * FineBlocks.CUBES, VoxelType.AIR.id());
        samples[i] = FINE;
        return slot;
    }

    /** How many slots are in use, and the block index each is for. */
    public int count() {
        return count;
    }

    public int key(int slot) {
        return keys[slot];
    }

    /** The slot of block {@code index}, or -1 if it was never made fine. */
    public int find(int index) {
        return slotOf == null ? -1 : slotOf[index];
    }

    private int slotFor(int index) {
        if (slotOf == null) {
            slotOf = new int[VOLUME];
            Arrays.fill(slotOf, -1);
        }
        int slot = slotOf[index];
        if (slot >= 0) {
            return slot;
        }
        if (count == keys.length) {
            keys = Arrays.copyOf(keys, count * 2);
            cubes = Arrays.copyOf(cubes, count * 2 * FineBlocks.CUBES);
        }
        slot = count++;
        keys[slot] = index;
        slotOf[index] = slot;
        return slot;
    }

    public int cube(int slot, int sub) {
        return cubes[slot * FineBlocks.CUBES + sub] & 0xFF;
    }

    public void set(int slot, int sub, byte material) {
        cubes[slot * FineBlocks.CUBES + sub] = material;
    }

    /**
     * The fine blocks still marked {@code FINE} in {@code blocks}, sorted. A block whose cubes
     * are all one material becomes that block in {@code blocks} and is left out.
     */
    public FineBlocks finish(byte[] blocks) {
        if (count == 0) {
            return FineBlocks.NONE;
        }
        int[] order = Arrays.copyOf(keys, count);
        Arrays.sort(order);
        int kept = 0;
        int[] outKeys = new int[count];
        byte[] outCubes = new byte[count * FineBlocks.CUBES];
        for (int index : order) {
            if (blocks[index] != FINE) {
                continue;
            }
            int from = slotOf[index] * FineBlocks.CUBES;
            byte first = cubes[from];
            boolean same = true;
            for (int k = 1; k < FineBlocks.CUBES && same; k++) {
                same = cubes[from + k] == first;
            }
            if (same) {
                blocks[index] = first;
                continue;
            }
            outKeys[kept] = index;
            System.arraycopy(cubes, from, outCubes, kept * FineBlocks.CUBES, FineBlocks.CUBES);
            kept++;
        }
        if (kept == 0) {
            return FineBlocks.NONE;
        }
        return new FineBlocks(Arrays.copyOf(outKeys, kept), Arrays.copyOf(outCubes, kept * FineBlocks.CUBES));
    }
}
