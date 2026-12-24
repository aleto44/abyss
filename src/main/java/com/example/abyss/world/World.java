package com.example.abyss.world;

import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.voxel.VoxelType;

import java.util.function.DoubleSupplier;
import java.util.function.LongConsumer;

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

    /** Told of chunks that have come, with their edits in them, and of blocks that have changed. */
    public interface Watcher {
        void loaded(Chunk chunk);

        void changed(int wx, int wy, int wz);
    }

    private final LongMap<Chunk> chunks = new LongMap<>(8192);
    private final java.util.List<Watcher> watchers = new java.util.ArrayList<>();
    private int comings;
    private EditListener editListener = (x, y, z) -> { };

    private WorldEdits edits;
    private DoubleSupplier age = () -> 0;
    private LongConsumer loadListener = pos -> { };

    /**
     * Keeps every block change in {@code edits}, stamped with the world's age, and puts them back
     * into chunks as they load. Without it (tools, tests) changes last only as long as their chunk.
     */
    public void keepEdits(WorldEdits edits, DoubleSupplier age) {
        this.edits = edits;
        this.age = age;
    }

    /** Every change kept, or null if none are. */
    public WorldEdits edits() {
        return edits;
    }

    /** Puts a block back as it was made, and forgets it was ever anything else. In a chunk that isn't loaded that is enough. */
    public void restore(int wx, int wy, int wz, VoxelType type, byte[] cubes) {
        change(wx, wy, wz, type, cubes, WorldEdits.BY_HAND, age.getAsDouble());
        if (edits != null) {
            edits.forget(wx, wy, wz);
        }
    }

    /** The world's age, in seconds of play. */
    public double age() {
        return age.getAsDouble();
    }

    /** Told the position of every chunk added, once its edits are in it. */
    public void setLoadListener(LongConsumer listener) {
        this.loadListener = listener;
    }

    public void setEditListener(EditListener listener) {
        this.editListener = listener;
    }

    public void watch(Watcher watcher) {
        watchers.add(watcher);
    }

    public Chunk getChunk(long pos) {
        return chunks.get(pos);
    }

    public Chunk getChunk(int cx, int cy, int cz) {
        return chunks.get(ChunkPos.pack(cx, cy, cz));
    }

    public void putChunk(Chunk chunk) {
        if (edits != null) {
            edits.applyTo(chunk);
        }
        chunks.put(chunk.pos(), chunk);
        comings++;
        loadListener.accept(chunk.pos());
        for (Watcher w : watchers) {
            w.loaded(chunk);
        }
    }

    public Chunk removeChunk(long pos) {
        comings++;
        return chunks.remove(pos);
    }

    /** Another number whenever a chunk has come or gone. */
    public int comings() {
        return comings;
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

    /**
     * Sets a block. Returns false if its chunk is not loaded, nothing changed, or it is the
     * core, the one thing that can't be broken.
     */
    public boolean setBlock(int wx, int wy, int wz, VoxelType type) {
        return setBlock(wx, wy, wz, type, age.getAsDouble());
    }

    /** Sets a block, recorded as changed when the world was {@code time} seconds old. */
    public boolean setBlock(int wx, int wy, int wz, VoxelType type, double time) {
        return change(wx, wy, wz, type, null, WorldEdits.BY_HAND, time);
    }

    /**
     * Sets a block to one built of small cubes ({@code FineBlocks.sub} order), or to a whole
     * {@code type} when {@code cubes} is null, and notes what put it there.
     *
     * @param stage how it came to be there, one of {@link WorldEdits}'s stages
     */
    public boolean change(int wx, int wy, int wz, VoxelType type, byte[] cubes, int stage, double time) {
        Chunk chunk = chunks.get(ChunkPos.pack(wx >> Chunk.SHIFT, wy >> Chunk.SHIFT, wz >> Chunk.SHIFT));
        if (chunk == null) {
            return false;
        }
        int before = chunk.get(wx & Chunk.MASK, wy & Chunk.MASK, wz & Chunk.MASK);
        if (before == VoxelType.CORE.id()) {
            return false;
        }
        if (cubes != null) {
            type = VoxelType.FINE;
            IntMap<byte[]> one = new IntMap<>(1);
            one.put(Chunk.index(wx & Chunk.MASK, wy & Chunk.MASK, wz & Chunk.MASK), cubes);
            chunk.setFine(one);
        }
        boolean changed = cubes != null
                || chunk.set(wx & Chunk.MASK, wy & Chunk.MASK, wz & Chunk.MASK, type.id());
        if (changed) {
            if (edits != null) {
                edits.record(wx, wy, wz, before, type.id(), cubes, stage, time);
            }
            editListener.onBlockChanged(wx, wy, wz);
            for (Watcher w : watchers) {
                w.changed(wx, wy, wz);
            }
        }
        return changed;
    }
}
