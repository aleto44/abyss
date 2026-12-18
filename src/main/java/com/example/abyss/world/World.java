package com.example.abyss.world;

import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.voxel.VoxelType;

/**
 * The loaded world: the chunk map plus block reads and writes in world coordinates.
 * Main thread only. Chunks are added and removed by the streamer.
 */
public final class World {

    /** Returned by {@link #getBlock} when the chunk is not loaded. */
    public static final int UNLOADED = -1;

    /** Told about every block change, so meshes can be rebuilt. */
    public interface EditListener {
        void onBlockChanged(int wx, int wy, int wz);
    }

    private final LongMap<Chunk> chunks = new LongMap<>(8192);
    private EditListener editListener = (x, y, z) -> { };

    public void setEditListener(EditListener listener) {
        this.editListener = listener;
    }

    public Chunk getChunk(long pos) {
        return chunks.get(pos);
    }

    public Chunk getChunk(int cx, int cy, int cz) {
        return chunks.get(ChunkPos.pack(cx, cy, cz));
    }

    public void putChunk(Chunk chunk) {
        chunks.put(chunk.pos(), chunk);
    }

    public Chunk removeChunk(long pos) {
        return chunks.remove(pos);
    }

    public int chunkCount() {
        return chunks.size;
    }

    public LongMap.Values<Chunk> chunks() {
        return chunks.values();
    }

    /** Block id at world coordinates, or {@link #UNLOADED}. */
    public int getBlock(int wx, int wy, int wz) {
        Chunk chunk = chunks.get(ChunkPos.pack(wx >> Chunk.SHIFT, wy >> Chunk.SHIFT, wz >> Chunk.SHIFT));
        if (chunk == null) {
            return UNLOADED;
        }
        return chunk.get(wx & Chunk.MASK, wy & Chunk.MASK, wz & Chunk.MASK);
    }

    /**
     * Material of cube {@code sub} ({@code FineBlocks.sub}) of the block at world (x, y, z): the
     * block itself unless it is {@code FINE}, or {@link #UNLOADED}.
     */
    public int getCube(int wx, int wy, int wz, int sub) {
        Chunk chunk = chunks.get(ChunkPos.pack(wx >> Chunk.SHIFT, wy >> Chunk.SHIFT, wz >> Chunk.SHIFT));
        if (chunk == null) {
            return UNLOADED;
        }
        return chunk.cubeAt(wx & Chunk.MASK, wy & Chunk.MASK, wz & Chunk.MASK, sub);
    }

    /**
     * True for solid blocks and for unloaded space, so nothing falls out of the world. A
     * {@code FINE} block isn't solid as a whole: its cubes are ({@link #getCube}).
     */
    public boolean isSolidOrUnloaded(int wx, int wy, int wz) {
        int id = getBlock(wx, wy, wz);
        return id == UNLOADED || VoxelType.isSolid(id);
    }

    /** Sets a block. Returns false if its chunk is not loaded or nothing changed. */
    public boolean setBlock(int wx, int wy, int wz, VoxelType type) {
        Chunk chunk = chunks.get(ChunkPos.pack(wx >> Chunk.SHIFT, wy >> Chunk.SHIFT, wz >> Chunk.SHIFT));
        if (chunk == null) {
            return false;
        }
        boolean changed = chunk.set(wx & Chunk.MASK, wy & Chunk.MASK, wz & Chunk.MASK, type.id());
        if (changed) {
            editListener.onBlockChanged(wx, wy, wz);
        }
        return changed;
    }
}
