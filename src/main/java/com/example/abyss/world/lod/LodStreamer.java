package com.example.abyss.world.lod;

import com.badlogic.gdx.utils.LongArray;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.engine.jobs.JobSystem;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.edit.DistantEdits;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.mesh.GreedyMesher;
import com.example.abyss.world.mesh.SectionedMeshData;

import java.util.Arrays;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Keeps the coarse distant-terrain chunks of every {@link LodLayout} level built, nearest
 * first. One job per chunk samples the generator at the level's stride and meshes the result
 * in eight octants; there is no stored voxel data. What was changed in the world is laid over the
 * samples ({@link DistantEdits}), and a built chunk whose blocks change later is built again.
 * <p>
 * Shares the {@link JobSystem} with the chunk streamer, at priorities that interleave by
 * distance in each level's own chunks, with only a few jobs in flight.
 * <p>
 * Main thread only, apart from the jobs it submits.
 */
public final class LodStreamer {

    /** From this speed, in blocks per second, the way ahead decides the order. */
    private static final float FAST_FROM = 40f;
    /** The velocity the order was last made for; 0 when slow. */
    private float headX;
    private float headY;
    private float headZ;

    /** Receives meshes on the main thread and says what finer levels already cover. */
    public interface Sink {
        void acceptLod(int level, long pos, SectionedMeshData mesh);

        void removeLod(int level, long pos);

        /** Whether everything inside this coarse chunk is already drawn by finer levels. */
        boolean isCoveredByFiner(int level, long pos);
    }

    private static final int UNLOAD_MARGIN = 2;
    /** How much further a chunk waiting for its coarser replacement may stay. */
    private static final int KEEP_MARGIN = 3;
    private static final int HOLE_SWEEP_FRAMES = 30;
    private static final int REBUILD_FRAMES = 240;

    private final JobSystem jobs;
    private final Sink sink;
    private final LodLayout layout = new LodLayout();
    private final ThreadLocal<Scratch> scratch;
    @SuppressWarnings("unchecked")
    private final LongMap<Entry>[] entries = new LongMap[LodLayout.LEVELS + 1];
    private final ConcurrentLinkedQueue<LodJob> finished = new ConcurrentLinkedQueue<>();

    private final Range[] ranges = new Range[LodLayout.LEVELS + 1];
    /** What is wanted and not asked for yet, the nearest first, up to {@link #wantedCount}. */
    private int[] wantedLevel = new int[1024];
    private long[] wantedPos = new long[1024];
    private int wantedCount;
    /** For sorting them. */
    private long[] keys = new long[1024];
    private int[] levels = new int[1024];
    private long[] positions = new long[1024];
    private int cursor;
    private int inFlight;
    private int framesSinceHoleSweep;
    private boolean enabled = true;

    /** What was changed in the world, or null: then distant terrain is as generated. */
    private DistantEdits edits;
    /** Built chunks whose blocks changed since. */
    @SuppressWarnings("unchecked")
    private final LongMap<Boolean>[] outdated = new LongMap[LodLayout.LEVELS + 1];
    private int framesSinceRebuild;

    private final AtomicLong buildNanos = new AtomicLong();
    private final AtomicLong buildCount = new AtomicLong();
    private final int[] built = new int[LodLayout.LEVELS + 1];
    private final int[] withGeometry = new int[LodLayout.LEVELS + 1];

    private static final class Entry {
        LodJob job;
        boolean done;
        boolean hasGeometry;
    }

    /**
     * What is known of a level where it is now. Every normal chunk border one crosses asks what is wanted now and what is out of range, of
     * thousands of chunks, though most levels haven't moved; so it is kept until they do.
     */
    private static final class Range {
        /** What it wants, there or not. */
        final LongArray wanted = new LongArray(1024);
        /** {@link LodLayout#version(int)} of the level and of the finer one, which makes its hole, as of that. */
        int own = -1;
        int finer = -1;
        /** Whether all of that has been asked for. */
        boolean asked;
        /** Whether none that is out of range is being kept. */
        boolean tidy;
        /** Whether none that is built lies in the hole. */
        boolean swept;
    }

    private static final class Scratch {
        final ProceduralGenerator generator;
        final GreedyMesher mesher = new GreedyMesher();
        /** The next coarser level in and around the chunk: at most 32 voxels an axis. */
        final byte[] around = new byte[32 * 32 * 32];

        Scratch(ProceduralGenerator generator) {
            this.generator = generator;
        }
    }

    public LodStreamer(JobSystem jobs, Sink sink, Supplier<ProceduralGenerator> generatorFactory) {
        this.jobs = jobs;
        this.sink = sink;
        this.scratch = ThreadLocal.withInitial(() -> new Scratch(generatorFactory.get()));
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            entries[level] = new LongMap<>(2048);
            ranges[level] = new Range();
            outdated[level] = new LongMap<>();
        }
    }

    public void setEdits(DistantEdits edits) {
        this.edits = edits;
    }

    public LodLayout layout() {
        return layout;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** Turning distant terrain off drops every coarse chunk; turning it on rebuilds them. */
    public void setEnabled(boolean enabled) {
        if (this.enabled == enabled) {
            return;
        }
        this.enabled = enabled;
        if (!enabled) {
            for (int level = 1; level <= LodLayout.LEVELS; level++) {
                LongArray all = new LongArray();
                for (LongMap.Entry<Entry> e : entries[level]) {
                    all.add(e.key);
                }
                for (int i = 0; i < all.size; i++) {
                    unload(level, all.get(i));
                }
                ranges[level].asked = false;
            }
            wantedCount = 0;
            cursor = 0;
        } else {
            rebuildWanted();
        }
    }

    /**
     * Advances streaming. Call once per frame with the same position and normal-chunk radii
     * the chunk streamer uses.
     */
    public void update(float px, float py, float pz, int l0RadiusH, int l0RadiusV) {
        update(px, py, pz, 0f, 0f, 0f, l0RadiusH, l0RadiusV);
    }

    /**
     * As {@link #update(float, float, float, int, int)}, for a player moving at this many blocks per second: what
     * lies along the way ahead is built first, and what will be passed in a moment after what stays in sight.
     */
    public void update(float px, float py, float pz, float vx, float vy, float vz, int l0RadiusH, int l0RadiusV) {
        boolean changed = layout.update(px, py, pz, l0RadiusH, l0RadiusV);
        if (!enabled) {
            return;
        }
        if (head(vx, vy, vz) || changed) {
            rebuildWanted();
            unloadOutOfRange();
        }
        drainFinished();
        if (++framesSinceHoleSweep >= HOLE_SWEEP_FRAMES) {
            framesSinceHoleSweep = 0;
            unloadCoveredHoles();
        }
        submit();
        if (edits != null && ++framesSinceRebuild >= REBUILD_FRAMES) {
            rebuildOutdated();
        }
    }

    /** Builds chunks again whose blocks changed; the old mesh is drawn until the new one is there. */
    /** Takes over the velocity if it differs enough from the last to sort by it again. */
    private boolean head(float vx, float vy, float vz) {
        float speed = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (speed < FAST_FROM) {
            vx = vy = vz = 0f;
        }
        float change = Math.abs(vx - headX) + Math.abs(vy - headY) + Math.abs(vz - headZ);
        if (change == 0f || speed >= FAST_FROM && change < Math.max(FAST_FROM, speed / 4f)) {
            return false;
        }
        headX = vx;
        headY = vy;
        headZ = vz;
        return true;
    }

    private void rebuildOutdated() {
        boolean left = false;
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            LongArray changed = edits.takeChanged(level);
            for (int i = 0; i < changed.size; i++) {
                outdated[level].put(changed.get(i), Boolean.TRUE);
            }
            LongArray waiting = outdated[level].keys().toArray();
            for (int i = 0; i < waiting.size; i++) {
                long pos = waiting.get(i);
                Entry entry = entries[level].get(pos);
                if (entry != null && (entry.job != null || inFlight >= maxInFlight())) {
                    left = true; // being built, maybe from before the change: again after that
                    continue;
                }
                outdated[level].remove(pos);
                if (entry != null) {
                    submit(entry, level, pos);
                }
            }
        }
        // What had to wait goes next frame, new changes a while later, all together.
        framesSinceRebuild = left ? REBUILD_FRAMES : 0;
    }

    // ------------------------------------------------------------------
    // Range
    // ------------------------------------------------------------------

    private void rebuildWanted() {
        int count = 0;
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            Range range = ranges[level];
            if (range.own != layout.version(level) || range.finer != layout.version(level - 1)) {
                moved(level, range);
            }
            if (range.asked) {
                continue;
            }
            int cx = layout.centerX(level);
            int cy = layout.centerY(level);
            int cz = layout.centerZ(level);
            int before = count;
            for (int i = 0; i < range.wanted.size; i++) {
                long pos = range.wanted.get(i);
                if (entries[level].containsKey(pos)) {
                    continue;
                }
                if (count == keys.length) {
                    keys = Arrays.copyOf(keys, count * 2);
                    levels = Arrays.copyOf(levels, count * 2);
                    positions = Arrays.copyOf(positions, count * 2);
                }
                keys[count] = (priorityOf(level, ChunkPos.x(pos) - cx, ChunkPos.y(pos) - cy, ChunkPos.z(pos) - cz) << 32) | count;
                levels[count] = level;
                positions[count] = pos;
                count++;
            }
            range.asked = count == before;
        }
        Arrays.sort(keys, 0, count);
        if (wantedPos.length < count) {
            wantedLevel = new int[keys.length];
            wantedPos = new long[keys.length];
        }
        for (int i = 0; i < count; i++) {
            int index = (int) keys[i];
            wantedLevel[i] = levels[index];
            wantedPos[i] = positions[index];
        }
        wantedCount = count;
        cursor = 0;
    }

    /** A level or the finer one in it is somewhere else, or of another size: works out what it wants there. */
    private void moved(int level, Range range) {
        range.own = layout.version(level);
        range.finer = layout.version(level - 1);
        range.asked = range.tidy = range.swept = false;
        range.wanted.clear();
        int h = layout.radiusH(level);
        int v = layout.radiusV(level);
        int cx = layout.centerX(level);
        int cy = layout.centerY(level);
        int cz = layout.centerZ(level);
        for (int y = cy - v; y <= cy + v; y++) {
            for (int z = cz - h; z <= cz + h; z++) {
                for (int x = cx - h; x <= cx + h; x++) {
                    if (layout.isWanted(level, x, y, z)) {
                        range.wanted.add(ChunkPos.pack(x, y, z));
                    }
                }
            }
        }
    }

    /** Same scale as the chunk streamer's priorities, measured in this level's chunks. */
    /** The order to build in: by distance from the next second's travel, all in the level's own chunks. */
    private long priorityOf(int level, int dx, int dy, int dz) {
        float perChunk = 1f / (Chunk.SIZE << level);
        float x = headX * perChunk;
        float y = headY * perChunk;
        float z = headZ * perChunk;
        float length = x * x + y * y + z * z;
        if (length == 0f) {
            return priorityOf(dx, dy, dz);
        }
        float t = Math.max(0f, Math.min(1f, (dx * x + dy * y + dz * z) / length));
        // The chunks passed in a second, squared: the more, the shorter this level's detail is of use.
        return (long) (square(dx - t * x) + square(dy - t * y) + square(dz - t * z) + length);
    }

    private static float square(float v) {
        return v * v;
    }

    private static long priorityOf(int dx, int dy, int dz) {
        return ((long) dx * dx + (long) dy * dy + (long) dz * dz) * 2 + 3;
    }

    private void unloadOutOfRange() {
        LongArray remove = new LongArray();
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            if (ranges[level].tidy) {
                continue;
            }
            boolean tidy = true;
            remove.clear();
            for (LongMap.Entry<Entry> e : entries[level]) {
                int x = ChunkPos.x(e.key);
                int y = ChunkPos.y(e.key);
                int z = ChunkPos.z(e.key);
                // Past the margin a chunk goes once the coarser chunk over it is there to take
                // over (or is never coming), so moving never opens a gap.
                boolean past = !layout.inRegion(level, x, y, z, UNLOAD_MARGIN);
                boolean outside = past
                        && (!e.value.done || !layout.inRegion(level, x, y, z, UNLOAD_MARGIN + KEEP_MARGIN)
                        || parentReady(level, x, y, z));
                // A queued chunk deep in a hole is no longer worth building.
                boolean pendingHole = layout.inHole(level, x, y, z, LodLayout.HOLE_RIM) && !e.value.done;
                if (outside || pendingHole) {
                    remove.add(e.key);
                } else if (past) {
                    tidy = false;
                }
            }
            ranges[level].tidy = tidy;
            for (int i = 0; i < remove.size; i++) {
                unload(level, remove.get(i));
            }
        }
    }

    /** Whether the coarser chunk over this one is built, or will never be (out of its range). */
    private boolean parentReady(int level, int x, int y, int z) {
        if (level == LodLayout.LEVELS) {
            return true;
        }
        int px = Math.floorDiv(x, 2);
        int py = Math.floorDiv(y, 2);
        int pz = Math.floorDiv(z, 2);
        if (!layout.inRegion(level + 1, px, py, pz, UNLOAD_MARGIN)) {
            return true;
        }
        Entry parent = entries[level + 1].get(ChunkPos.pack(px, py, pz));
        return parent != null && parent.done;
    }

    /** Built chunks in a hole stay until finer levels have actually drawn over them. */
    private void unloadCoveredHoles() {
        LongArray remove = new LongArray();
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            if (ranges[level].swept) {
                continue;
            }
            boolean swept = true;
            remove.clear();
            for (LongMap.Entry<Entry> e : entries[level]) {
                if (!layout.inHole(level, ChunkPos.x(e.key), ChunkPos.y(e.key), ChunkPos.z(e.key), LodLayout.HOLE_RIM) || !e.value.done) {
                    continue;
                }
                if (sink.isCoveredByFiner(level, e.key)) {
                    remove.add(e.key);
                } else {
                    swept = false;
                }
            }
            ranges[level].swept = swept;
            for (int i = 0; i < remove.size; i++) {
                unload(level, remove.get(i));
            }
        }
    }

    private void unload(int level, long pos) {
        Entry entry = entries[level].remove(pos);
        if (entry == null) {
            return;
        }
        if (entry.job != null) {
            entry.job.cancel();
            inFlight--;
        }
        if (entry.done) {
            built[level]--;
            if (entry.hasGeometry) {
                withGeometry[level]--;
            }
            sink.removeLod(level, pos);
        }
    }

    // ------------------------------------------------------------------
    // Jobs
    // ------------------------------------------------------------------

    private int maxInFlight() {
        return jobs.threadCount() * 4; // many are empty and done at once, and this is topped up once a frame
    }

    private void submit() {
        while (inFlight < maxInFlight() && cursor < wantedCount) {
            int level = wantedLevel[cursor];
            long pos = wantedPos[cursor];
            cursor++;
            int x = ChunkPos.x(pos);
            int y = ChunkPos.y(pos);
            int z = ChunkPos.z(pos);
            boolean stillWanted = layout.isWanted(level, x, y, z) && !entries[level].containsKey(pos);
            if (!stillWanted) {
                continue;
            }
            Entry entry = new Entry();
            entries[level].put(pos, entry);
            submit(entry, level, pos);
        }
    }

    private void submit(Entry entry, int level, long pos) {
        int dx = ChunkPos.x(pos) - layout.centerX(level);
        int dy = ChunkPos.y(pos) - layout.centerY(level);
        int dz = ChunkPos.z(pos) - layout.centerZ(level);
        entry.job = new LodJob(level, pos, priorityOf(level, dx, dy, dz), edits == null ? null : edits.patch(level, pos));
        inFlight++;
        jobs.submit(entry.job);
    }

    private void drainFinished() {
        LodJob job;
        while ((job = finished.poll()) != null) {
            Entry entry = entries[job.level].get(job.pos);
            boolean stale = entry == null || entry.job != job;
            if (stale) {
                continue;
            }
            entry.job = null;
            if (entry.done) { // built before: count it afresh
                built[job.level]--;
                withGeometry[job.level] -= entry.hasGeometry ? 1 : 0;
            }
            entry.done = true;
            entry.hasGeometry = !job.result.isEmpty();
            inFlight--;
            built[job.level]++;
            if (entry.hasGeometry) {
                withGeometry[job.level]++;
            }
            sink.acceptLod(job.level, job.pos, job.result);
        }
    }

    private final class LodJob extends JobSystem.Job {
        final int level;
        final long pos;
        volatile SectionedMeshData result;

        final DistantEdits.Patch patch;

        LodJob(int level, long pos, long priority, DistantEdits.Patch patch) {
            super(priority);
            this.patch = patch;
            this.level = level;
            this.pos = pos;
        }

        @Override
        protected void execute() {
            long start = System.nanoTime();
            Scratch s = scratch.get();
            int size = LodLayout.chunkSize(level);
            byte[] buffer = s.mesher.borderedBuffer();
            int solid = s.generator.sampleCoarse(ChunkPos.x(pos) * size, ChunkPos.y(pos) * size,
                    ChunkPos.z(pos) * size, 1 << level, buffer, s.mesher.distantCubes());
            if (patch != null) {
                solid += patch.applyTo(ChunkPos.x(pos) * size, ChunkPos.y(pos) * size,
                        ChunkPos.z(pos) * size, 1 << level, 34, buffer);
            }
            if (solid == 0) {
                result = SectionedMeshData.EMPTY;
                s.mesher.distantCubes().clear();
            } else {
                // The next coarser level around the chunk, for its borders; the coarsest has none.
                if (level < LodLayout.LEVELS) {
                    int margin = ProceduralGenerator.aroundMargin(1 << level);
                    int back = (margin - 1) * (2 << level);
                    s.generator.sampleAround(ChunkPos.x(pos) * size, ChunkPos.y(pos) * size,
                            ChunkPos.z(pos) * size, 1 << level, s.around);
                    if (patch != null) {
                        patch.applyTo(ChunkPos.x(pos) * size - back, ChunkPos.y(pos) * size - back,
                                ChunkPos.z(pos) * size - back, 2 << level, 16 + 2 * margin, s.around);
                    }
                    s.mesher.setAround(s.around, margin, 1 << level, ChunkPos.x(pos) * size, ChunkPos.y(pos) * size,
                            ChunkPos.z(pos) * size);
                }
                result = s.mesher.meshOctants();
            }
            buildNanos.addAndGet(System.nanoTime() - start);
            buildCount.incrementAndGet();
            finished.add(this);
        }
    }

    // ------------------------------------------------------------------
    // Stats / lifecycle
    // ------------------------------------------------------------------

    /** True once every wanted coarse chunk is built. */
    public boolean isSettled() {
        return !enabled || (cursor >= wantedCount && inFlight == 0);
    }

    public LodStats stats() {
        int[] loaded = new int[LodLayout.LEVELS + 1];
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            loaded[level] = entries[level].size;
        }
        long count = buildCount.get();
        return new LodStats(enabled, loaded, built.clone(), withGeometry.clone(), inFlight,
                wantedCount - cursor, count == 0 ? 0 : buildNanos.get() / 1e6 / count, count);
    }

    public void dispose() {
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            for (LongMap.Entry<Entry> e : entries[level]) {
                if (e.value.job != null) {
                    e.value.job.cancel();
                }
            }
            entries[level].clear();
        }
    }
}
