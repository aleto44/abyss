package com.example.abyss.world.chunk;

import com.example.abyss.WorldConstants;
import com.example.abyss.world.voxel.VoxelType;

/**
 * Block storage for one 32³ chunk: one byte per block, or no array at all when every block
 * is the same (all air, all stone), which is most chunks in the shaft and deep underground.
 * <p>
 * Written only on the main thread. Worker threads read it while meshing; a read that races
 * an edit at worst produces a stale mesh, and the edit bumps {@link #version()} so a fresh
 * mesh job (submitted after the edit) replaces it.
 */
public final class Chunk {

    public static final int SIZE = WorldConstants.CHUNK_SIZE;
    public static final int SHIFT = 5;
    public static final int MASK = SIZE - 1;
    public static final int VOLUME = SIZE * SIZE * SIZE;

    private final int cx;
    private final int cy;
    private final int cz;
    private volatile byte[] blocks;
    private volatile byte uniformBlock;
    private volatile short connectivity;
    private volatile int version;

    private Chunk(int cx, int cy, int cz, byte[] blocks, byte uniformBlock) {
        this.cx = cx;
        this.cy = cy;
        this.cz = cz;
        this.blocks = blocks;
        this.uniformBlock = uniformBlock;
        this.connectivity = ChunkConnectivity.compute(this);
    }

    /** Copies generated blocks into a new chunk, dropping the array if every block matches. */
    public static Chunk fromBlocks(int cx, int cy, int cz, byte[] source) {
        byte first = source[0];
        boolean uniform = true;
        for (int i = 1; i < VOLUME; i++) {
            if (source[i] != first) {
                uniform = false;
                break;
            }
        }
        if (uniform) {
            return new Chunk(cx, cy, cz, null, first);
        }
        return new Chunk(cx, cy, cz, source.clone(), first);
    }

    public static Chunk uniform(int cx, int cy, int cz, VoxelType type) {
        return new Chunk(cx, cy, cz, null, type.id());
    }

    public static int index(int x, int y, int z) {
        return (y << 10) | (z << 5) | x;
    }

    /** Block id at local coordinates 0..31. */
    public int get(int x, int y, int z) {
        byte[] data = blocks;
        if (data == null) {
            return uniformBlock & 0xFF;
        }
        return data[index(x, y, z)] & 0xFF;
    }

    /** Sets a block at local coordinates. Returns true if it changed. Main thread only. */
    public boolean set(int x, int y, int z, int id) {
        byte[] data = blocks;
        if (data == null) {
            if ((uniformBlock & 0xFF) == id) {
                return false;
            }
            data = new byte[VOLUME];
            java.util.Arrays.fill(data, uniformBlock);
        }
        int i = index(x, y, z);
        if ((data[i] & 0xFF) == id) {
            return false;
        }
        data[i] = (byte) id;
        blocks = data;
        version++;
        return true;
    }

    /** The block array, or null when the chunk is uniform. Do not modify. */
    public byte[] blocksOrNull() {
        return blocks;
    }

    public int uniformBlock() {
        return uniformBlock & 0xFF;
    }

    public boolean isUniform() {
        return blocks == null;
    }

    /** Uniform air: nothing to mesh, nothing to collide with. */
    public boolean isEmpty() {
        return blocks == null && uniformBlock == VoxelType.AIR.id();
    }

    /** Bumped on every edit, so the streamer can tell whether a mesh is stale. */
    public int version() {
        return version;
    }

    public short connectivity() {
        return connectivity;
    }

    public void setConnectivity(short connectivity) {
        this.connectivity = connectivity;
    }

    public int cx() {
        return cx;
    }

    public int cy() {
        return cy;
    }

    public int cz() {
        return cz;
    }

    public long pos() {
        return ChunkPos.pack(cx, cy, cz);
    }

    /** Heap bytes held by the block array (0 when uniform). */
    public int storageBytes() {
        return blocks == null ? 0 : VOLUME;
    }
}
