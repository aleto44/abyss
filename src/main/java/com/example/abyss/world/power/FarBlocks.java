package com.example.abyss.world.power;

import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.engine.jobs.JobSystem;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Iterator;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Supplier;

/**
 * Blocks outside the loaded world, for the few things still going on there: rubble falling down the
 * shaft ({@link Debris}). Chunks are generated on the workers when asked for and dropped when nobody
 * has asked for a few seconds; edits are looked up as they are now. Main thread only, apart
 * from the jobs.
 */
public final class FarBlocks {

    /** Among the streamer's jobs: after the chunks close to the player, before the rest. */
    private static final long PRIORITY = 50;
    /** Looks round for chunks to drop this often, in ticks, and drops those not used since the last time. */
    private static final int SWEEP_TICKS = 300;

    private static final class Entry {
        Chunk chunk;
        boolean used;
    }

    private record Scratch(ProceduralGenerator generator, VoxelData voxels) {
    }

    private final World world;
    private final WorldEdits edits;
    private final JobSystem jobs;
    private final ThreadLocal<Scratch> scratch;
    private final LongMap<Entry> chunks = new LongMap<>();
    private final ConcurrentLinkedQueue<Chunk> finished = new ConcurrentLinkedQueue<>();
    private int ticks;

    public FarBlocks(World world, WorldEdits edits, JobSystem jobs, Supplier<ProceduralGenerator> generators) {
        this.world = world;
        this.edits = edits;
        this.jobs = jobs;
        scratch = ThreadLocal.withInitial(() -> new Scratch(generators.get(), new VoxelData()));
    }

    /** Takes in what the workers finished and drops what isn't used. Once a tick. */
    void tick() {
        for (Chunk c; (c = finished.poll()) != null; ) {
            chunks.get(c.pos()).chunk = c;
        }
        if (++ticks % SWEEP_TICKS == 0) {
            for (Iterator<Entry> all = chunks.values().iterator(); all.hasNext(); ) {
                Entry e = all.next();
                if (!e.used && e.chunk != null) {
                    all.remove();
                }
                e.used = false;
            }
        }
    }

    /** Whether the blocks close round a point are known. Asks for those that aren't. */
    boolean ready(double x, double y, double z) {
        boolean ready = true;
        for (int cy = chunkAt(y - 3); cy <= chunkAt(y + 2); cy++) {
            for (int cz = chunkAt(z - 2); cz <= chunkAt(z + 2); cz++) {
                for (int cx = chunkAt(x - 2); cx <= chunkAt(x + 2); cx++) {
                    ready &= has(cx, cy, cz);
                }
            }
        }
        return ready;
    }

    private static int chunkAt(double v) {
        return (int) Math.floor(v) >> Chunk.SHIFT;
    }

    private boolean has(int cx, int cy, int cz) {
        long pos = ChunkPos.pack(cx, cy, cz);
        if (world.getChunk(pos) != null) {
            return true;
        }
        Entry e = chunks.get(pos);
        if (e == null) {
            e = new Entry();
            chunks.put(pos, e);
            jobs.submit(new JobSystem.Job(PRIORITY) {
                @Override
                protected void execute() {
                    Scratch s = scratch.get();
                    s.generator.generateInto(s.voxels, cx, cy, cz);
                    byte[] blocks = s.voxels.getBlocks();
                    finished.add(Chunk.fromBlocks(cx, cy, cz, blocks, s.voxels.fine().finish(blocks)));
                }
            });
        }
        e.used = true;
        return e.chunk != null;
    }

    /** Block id at world coordinates, loaded or not, or {@link World#UNLOADED} if not known yet. */
    int block(int x, int y, int z) {
        int loaded = world.getBlock(x, y, z);
        if (loaded != World.UNLOADED) {
            return loaded;
        }
        WorldEdits.Edit edit = edits.get(x, y, z);
        return edit != null ? edit.now & 0xFF : generated(x, y, z);
    }

    /** Like {@link World#getCube}. */
    int cube(int x, int y, int z, int sub) {
        int loaded = world.getCube(x, y, z, sub);
        if (loaded != World.UNLOADED) {
            return loaded;
        }
        WorldEdits.Edit edit = edits.get(x, y, z);
        if (edit != null) {
            return edit.cubes != null ? edit.cubes[sub] & 0xFF : edit.now & 0xFF;
        }
        Entry e = chunks.get(ChunkPos.pack(x >> Chunk.SHIFT, y >> Chunk.SHIFT, z >> Chunk.SHIFT));
        return e == null || e.chunk == null ? World.UNLOADED
                : e.chunk.cubeAt(x & Chunk.MASK, y & Chunk.MASK, z & Chunk.MASK, sub);
    }

    private int generated(int x, int y, int z) {
        Entry e = chunks.get(ChunkPos.pack(x >> Chunk.SHIFT, y >> Chunk.SHIFT, z >> Chunk.SHIFT));
        return e == null || e.chunk == null ? World.UNLOADED
                : e.chunk.get(x & Chunk.MASK, y & Chunk.MASK, z & Chunk.MASK);
    }

    /**
     * Puts a block in open space outside the loaded world, as an edit that is there when its chunk
     * loads. False if something is in the way, or the place is loaded by now.
     */
    boolean settle(int x, int y, int z, VoxelType type, double time) {
        int block = block(x, y, z);
        if (world.getBlock(x, y, z) != World.UNLOADED || block != VoxelType.AIR.id() && !VoxelType.isWater(block) && block != VoxelType.BRINE.id()) {
            return false;
        }
        edits.record(x, y, z, generated(x, y, z), type.id(), null, WorldEdits.BY_HAND, time);
        return true;
    }
}
