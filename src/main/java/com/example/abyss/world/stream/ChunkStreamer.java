package com.example.abyss.world.stream;

import com.badlogic.gdx.utils.LongArray;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.engine.jobs.JobSystem;
import com.example.abyss.entity.Course;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkConnectivity;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.edit.DistantEdits;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.mesh.ChunkMeshData;
import com.example.abyss.world.mesh.GreedyMesher;
import com.example.abyss.world.voxel.VoxelData;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Keeps the chunks around the player generated and meshed, nearest first.
 * <p>
 * Each chunk moves through one state machine: requested (generation job queued) →
 * loaded (in the {@link World}) → meshed (mesh handed to the {@link ChunkMeshSink}).
 * Only a few jobs are in flight at a time, so when the player moves, new nearby work is
 * picked up within a frame or two instead of waiting behind a long queue.
 * <p>
 * A chunk inside the render range is meshed once all 26 neighbours are loaded, so meshes
 * never have seams or wrong ambient occlusion at chunk borders. The load range is the render
 * range grown by one chunk to provide those neighbours.
 * <p>
 * Main thread only, apart from the jobs it submits.
 */
public final class ChunkStreamer {

    private static final int UNLOAD_MARGIN = 2;
    /** How far ahead of a moving player chunks are wanted first, in seconds of travel. */
    private static final float AHEAD_SECONDS = 1f;
    /** The same for the path of a player who is turning: further on, it would be other chunks a moment later. */
    private static final float TURNING_AHEAD_SECONDS = 0.4f;
    /** From this speed, in blocks per second, the chunks a player will pass through go before everything else. */
    private static final float PATH_FROM = 40f;
    /** Jobs in flight for the path, per worker. */
    private static final int PATH_IN_FLIGHT = 4;
    /** How long a chunk stays loaded after the path left it, or a wavering turn would load the same ones again and again. */
    private static final long LINGER_NANOS = 1_000_000_000L;
    /** Puts the path's jobs in front of all others, whose priorities start at 0. */
    private static final long PATH_PRIORITY = 1_000_000;
    /** How far to each side of the straight way its chunks are loaded, in blocks: the body and a little steering. */
    private static final float PATH_MARGIN = 4f;
    /** How that grows along the path of a turning player, in blocks per second ahead, and the most it grows to. */
    private static final float MARGIN_PER_SECOND = 150f;
    private static final float MOST_MARGIN = 20f;

    private final World world;
    private DistantEdits edits;
    private final JobSystem jobs;
    private final ChunkMeshSink meshSink;
    private final ThreadLocal<WorkerScratch> scratch;

    private final LongMap<Entry> entries = new LongMap<>(8192);
    private final ConcurrentLinkedQueue<GenJob> finishedGen = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<MeshJob> finishedMesh = new ConcurrentLinkedQueue<>();
    /** Generation jobs submitted since the wanted list was last sorted, and those still running then. */
    private final List<GenJob> submittedGen = new ArrayList<>();
    /** The chunks a fast player is about to pass through, nearest first; they may lie past the load range. */
    private final LongArray path = new LongArray(256);
    private final LongMap<Boolean> onPath = new LongMap<>();
    private final Course straight = new Course();
    /** When the path was last laid; 0 once what lingers from it has been looked through. */
    private long pathAt;
    /** The chunks a fast player passes in a second, squared; 0 when slow. */
    private long passing;
    private final LongArray meshCandidates = new LongArray(1024);
    private final LongArray readyScratch = new LongArray(256);

    private long[] wanted = new long[0];
    private int genCursor;
    private int centerX = Integer.MIN_VALUE;
    private int centerY;
    private int centerZ;
    /** Where the player is heading, in chunks from the centre and within range; 0 when slow. */
    private int aheadX;
    private int aheadY;
    private int aheadZ;
    private int radiusH;
    private int radiusV;
    private boolean rangeDirty = true;

    private int genInFlight;
    private int meshInFlight;
    private int meshedCount;
    private final AtomicLong genNanos = new AtomicLong();
    private final AtomicLong genCount = new AtomicLong();
    private final AtomicLong meshNanos = new AtomicLong();
    private final AtomicLong meshCount = new AtomicLong();

    /**
     * Lists the chunks on the way ahead, a second of travel long. However fast that is they are few,
     * a chunk or two for every 32 blocks, so a player can outrun the scenery but not the ground.
     */
    private void layPath(Course course) {
        path.clear();
        onPath.clear();
        passing = 0;
        float speed = (float) course.speed();
        if (speed < PATH_FROM) {
            return;
        }
        pathAt = System.nanoTime();
        passing = (long) (speed / Chunk.SIZE * (speed / Chunk.SIZE));
        float length = course.isTurning() ? TURNING_AHEAD_SECONDS : AHEAD_SECONDS;
        for (double ahead = 0; ahead <= length; ) {
            double x = course.x;
            double y = course.y;
            double z = course.z;
            double seconds = Chunk.SIZE / 4.0 / Math.max(PATH_FROM, course.speed());
            course.advance(seconds);
            ahead += seconds;
            // Turning, what is expected is some blocks off, the more the further ahead.
            double side = course.isTurning() ? Math.min(MOST_MARGIN, PATH_MARGIN + ahead * MARGIN_PER_SECOND) : PATH_MARGIN;
            for (int cy = chunkAt(y - PATH_MARGIN); cy <= chunkAt(y + PATH_MARGIN); cy++) {
                for (int cz = chunkAt(z - side); cz <= chunkAt(z + side); cz++) {
                    for (int cx = chunkAt(x - side); cx <= chunkAt(x + side); cx++) {
                        long pos = ChunkPos.pack(cx, cy, cz);
                        if (!onPath.containsKey(pos)) {
                            onPath.put(pos, Boolean.TRUE);
                            path.add(pos);
                            Entry entry = entries.get(pos);
                            if (entry != null) {
                                entry.onPathAt = pathAt;
                            }
                        }
                    }
                }
            }
        }
    }

    private static int chunkAt(double block) {
        return Math.floorDiv((int) Math.floor(block), Chunk.SIZE);
    }

    /**
     * Submits what the path still lacks, ahead of every other job, on top of the usual number in flight. Only a few
     * at a time, the nearest: a turn sweeps the far end over chunks that nobody will reach.
     */
    private void submitPath() {
        int waitingOnPath = dropOldPath();
        int most = PATH_IN_FLIGHT * jobs.threadCount();
        for (int i = 0; i < path.size && waitingOnPath < most; i++) {
            long pos = path.get(i);
            Entry entry = entries.get(pos);
            if (entry != null) {
                boolean waiting = entry.genJob != null && !entry.genJob.onPath && !entry.genJob.isStarted();
                if (!waiting) {
                    continue;
                }
                entry.genJob.cancel(); // queued as scenery: again, in front
                entries.remove(pos);
                genInFlight--;
            }
            submitGeneration(pos, i - PATH_PRIORITY, true);
            waitingOnPath++;
        }
    }

    /** Takes back what was submitted for a path the player has turned away from; returns how many jobs remain. */
    private int dropOldPath() {
        int remaining = 0;
        int kept = 0;
        for (int i = 0; i < submittedGen.size(); i++) {
            GenJob job = submittedGen.get(i);
            Entry entry = entries.get(job.pos);
            if (entry == null || entry.genJob != job) {
                continue; // finished or unloaded
            }
            if (job.onPath && !job.isStarted() && !onPath.containsKey(job.pos)) {
                job.cancel();
                entries.remove(job.pos);
                genInFlight--;
                genCursor = 0; // it may be wanted as scenery
                continue;
            }
            remaining += job.onPath ? 1 : 0;
            submittedGen.set(kept++, job);
        }
        submittedGen.subList(kept, submittedGen.size()).clear();
        return remaining;
    }

    private static final class Entry {
        final long pos;
        GenJob genJob;
        MeshJob meshJob;
        Chunk chunk;
        boolean inRenderRange;
        boolean meshCandidate;
        boolean forceRemesh;
        int meshedVersion = -1;
        /** When it was last on the path, or 0. */
        long onPathAt;

        Entry(long pos) {
            this.pos = pos;
        }
    }

    private static final class WorkerScratch {
        final ProceduralGenerator generator;
        final VoxelData voxels = new VoxelData();
        final GreedyMesher mesher = new GreedyMesher();
        final byte[] coarser = new byte[ProceduralGenerator.COARSER_SIZE * ProceduralGenerator.COARSER_SIZE
                * ProceduralGenerator.COARSER_SIZE];

        WorkerScratch(ProceduralGenerator generator) {
            this.generator = generator;
        }
    }

    public ChunkStreamer(World world, JobSystem jobs, ChunkMeshSink meshSink,
                         Supplier<ProceduralGenerator> generatorFactory, int radiusH, int radiusV) {
        this.world = world;
        this.jobs = jobs;
        this.meshSink = meshSink;
        this.scratch = ThreadLocal.withInitial(() -> new WorkerScratch(generatorFactory.get()));
        this.radiusH = radiusH;
        this.radiusV = radiusV;
        world.setEditListener(this::onBlockChanged);
    }

    /** What was changed in the world, for the borders where chunks meet distant terrain. */
    public void setEdits(DistantEdits edits) {
        this.edits = edits;
    }

    public void setRenderRadius(int horizontal, int vertical) {
        if (horizontal != radiusH || vertical != radiusV) {
            radiusH = horizontal;
            radiusV = vertical;
            rangeDirty = true;
        }
    }

    public int radiusH() {
        return radiusH;
    }

    public int radiusV() {
        return radiusV;
    }

    /**
     * Whether a chunk is inside the render range and has been meshed at least once, so the
     * renderer has (or knows it needs no) geometry for it.
     */
    public boolean isMeshedInRange(long pos) {
        Entry entry = entries.get(pos);
        return entry != null && entry.inRenderRange && entry.meshedVersion >= 0;
    }

    /** Advances streaming round a player who stands still, or is moved about by a check. */
    public void update(float px, float py, float pz) {
        update(px, py, pz, 0f, 0f, 0f);
    }

    /**
     * Advances streaming. Call once per frame with the player's position and velocity in blocks
     * per second: the way ahead of a fast one is loaded before what is beside and behind.
     */
    public void update(float px, float py, float pz, float vx, float vy, float vz) {
        update(px, py, pz, vx, vy, vz, straight.from(px, py, pz, vx, vy, vz));
    }

    /** As above, for a player who may be turning: the chunks to pass through are those on the course. */
    public void update(float px, float py, float pz, float vx, float vy, float vz, Course course) {
        int cx = Math.floorDiv((int) Math.floor(px), Chunk.SIZE);
        int cy = Math.floorDiv((int) Math.floor(py), Chunk.SIZE);
        int cz = Math.floorDiv((int) Math.floor(pz), Chunk.SIZE);
        boolean moved = cx != centerX || cy != centerY || cz != centerZ;
        boolean turned = aim(vx, vy, vz);
        layPath(course);
        if (moved || turned || rangeDirty) {
            centerX = cx;
            centerY = cy;
            centerZ = cz;
            rangeDirty = false;
            withdrawWaiting();
            rebuildWanted();
            unloadOutOfRange();
        }
        if (pathAt != 0 && path.isEmpty() && System.nanoTime() - pathAt > LINGER_NANOS) {
            pathAt = 0;
            unloadOutOfRange();
        }
        drainFinishedGeneration();
        drainFinishedMeshes();
        submitPath();
        submitGeneration();
        submitMeshing();
    }

    // ------------------------------------------------------------------
    // Range
    // ------------------------------------------------------------------

    /** Squared ellipsoid distance in units of horizontal chunks. */
    private float rangeMetric(int dx, int dy, int dz) {
        float scaledY = dy * (radiusH / (float) radiusV);
        return dx * dx + dz * dz + scaledY * scaledY;
    }

    /**
     * Sets the way ahead from the velocity. Returns whether it changed enough to sort the chunks
     * again; small changes wait, or speeding up would sort them every frame.
     */
    private boolean aim(float vx, float vy, float vz) {
        float perChunk = AHEAD_SECONDS / Chunk.SIZE;
        float x = vx * perChunk;
        float y = vy * perChunk;
        float z = vz * perChunk;
        float scaledY = y * (radiusH / (float) radiusV);
        float reach = (float) Math.sqrt(x * x + z * z + scaledY * scaledY);
        float fit = reach > radiusH ? radiusH / reach : reach < 1f ? 0f : 1f;
        int ax = Math.round(x * fit);
        int ay = Math.round(y * fit);
        int az = Math.round(z * fit);
        int change = Math.max(Math.abs(ax - aheadX), Math.max(Math.abs(ay - aheadY), Math.abs(az - aheadZ)));
        boolean stopped = fit == 0f && change > 0;
        if (change < 2 && !stopped) {
            return false;
        }
        aheadX = ax;
        aheadY = ay;
        aheadZ = az;
        return true;
    }

    private boolean withinRange(int dx, int dy, int dz, int shrink) {
        int ax = Math.max(Math.abs(dx) - shrink, 0);
        int ay = Math.max(Math.abs(dy) - shrink, 0);
        int az = Math.max(Math.abs(dz) - shrink, 0);
        return rangeMetric(ax, ay, az) <= radiusH * radiusH + 0.5f;
    }

    private void rebuildWanted() {
        int h = radiusH + 1;
        int v = radiusV + 1;
        long[] candidates = new long[(2 * h + 1) * (2 * h + 1) * (2 * v + 1)];
        long[] sortKeys = new long[candidates.length];
        int count = 0;
        for (int dy = -v; dy <= v; dy++) {
            for (int dz = -h; dz <= h; dz++) {
                for (int dx = -h; dx <= h; dx++) {
                    if (!withinRange(dx, dy, dz, 1)) {
                        continue;
                    }
                    long pos = ChunkPos.pack(centerX + dx, centerY + dy, centerZ + dz);
                    sortKeys[count] = (priorityOf(dx, dy, dz) << 32) | count;
                    candidates[count] = pos;
                    count++;
                    Entry entry = entries.get(pos);
                    if (entry != null) {
                        updateRenderRange(entry, withinRange(dx, dy, dz, 0));
                    }
                }
            }
        }
        Arrays.sort(sortKeys, 0, count);
        long[] sorted = new long[count];
        for (int i = 0; i < count; i++) {
            sorted[i] = candidates[(int) sortKeys[i]];
        }
        wanted = sorted;
        genCursor = 0;
    }

    /**
     * Takes back the chunks no worker has started on: what was next from the last place may be
     * beside or behind the way now, and would hold up what is needed first.
     */
    private void withdrawWaiting() {
        int kept = 0;
        for (int i = 0; i < submittedGen.size(); i++) {
            GenJob job = submittedGen.get(i);
            Entry entry = entries.get(job.pos);
            if (entry == null || entry.genJob != job) {
                continue; // finished or unloaded
            }
            if (job.isStarted() || job.onPath && onPath.containsKey(job.pos)) {
                submittedGen.set(kept++, job);
                continue;
            }
            job.cancel();
            entries.remove(job.pos);
            genInFlight--;
        }
        submittedGen.subList(kept, submittedGen.size()).clear();
    }

    private void updateRenderRange(Entry entry, boolean inRange) {
        boolean entered = inRange && !entry.inRenderRange;
        entry.inRenderRange = inRange;
        if (entered) {
            addMeshCandidate(entry);
        }
    }

    private void unloadOutOfRange() {
        LongArray toRemove = new LongArray();
        long now = System.nanoTime();
        for (LongMap.Entry<Entry> e : entries) {
            long pos = e.key;
            int dx = ChunkPos.x(pos) - centerX;
            int dy = ChunkPos.y(pos) - centerY;
            int dz = ChunkPos.z(pos) - centerZ;
            boolean keep = withinRange(dx, dy, dz, 1 + UNLOAD_MARGIN) || onPath.containsKey(pos)
                    || e.value.chunk != null && e.value.onPathAt != 0 && now - e.value.onPathAt < LINGER_NANOS;
            if (!keep) {
                toRemove.add(pos);
            } else {
                boolean inRender = withinRange(dx, dy, dz, 0);
                if (!inRender && e.value.inRenderRange) {
                    e.value.inRenderRange = false;
                }
            }
        }
        for (int i = 0; i < toRemove.size; i++) {
            unload(toRemove.get(i));
        }
    }

    private void unload(long pos) {
        Entry entry = entries.remove(pos);
        if (entry == null) {
            return;
        }
        if (entry.genJob != null) {
            entry.genJob.cancel();
            genInFlight--;
        }
        if (entry.meshJob != null) {
            entry.meshJob.cancel();
            meshInFlight--;
        }
        if (entry.chunk != null) {
            world.removeChunk(pos);
        }
        if (entry.meshedVersion >= 0) {
            meshedCount--;
            meshSink.removeMesh(pos);
        }
    }

    // ------------------------------------------------------------------
    // Generation
    // ------------------------------------------------------------------

    private int maxGenInFlight() {
        return jobs.threadCount() * 8; // topped up once a frame: enough that no worker runs dry
    }

    private void submitGeneration() {
        while (genInFlight < maxGenInFlight() && genCursor < wanted.length) {
            long pos = wanted[genCursor];
            genCursor++;
            if (entries.containsKey(pos)) {
                continue;
            }
            // As in LodStreamer: the more chunks are passed in a second, the later their detail comes.
            submitGeneration(pos, priorityOf(ChunkPos.x(pos) - centerX, ChunkPos.y(pos) - centerY,
                    ChunkPos.z(pos) - centerZ) + passing, false);
        }
    }

    private void submitGeneration(long pos, long priority, boolean onPath) {
        Entry entry = new Entry(pos);
        entry.inRenderRange = withinRange(ChunkPos.x(pos) - centerX, ChunkPos.y(pos) - centerY,
                ChunkPos.z(pos) - centerZ, 0);
        entry.genJob = new GenJob(pos, priority, onPath);
        entries.put(pos, entry);
        genInFlight++;
        submittedGen.add(entry.genJob);
        if (onPath) {
            jobs.submitUrgent(entry.genJob);
        } else {
            jobs.submit(entry.genJob);
        }
    }

    /**
     * How soon a chunk is worth loading, lower first: its squared distance from the player, or for
     * a fast one from the way ahead, so a corridor along it comes first and what is behind last.
     */
    private long priorityOf(int dx, int dy, int dz) {
        long distance = (long) dx * dx + (long) dy * dy + (long) dz * dz;
        int length = aheadX * aheadX + aheadY * aheadY + aheadZ * aheadZ;
        if (length == 0) {
            return distance;
        }
        int along = dx * aheadX + dy * aheadY + dz * aheadZ;
        if (along <= 0) {
            return distance * 2;
        }
        float t = Math.min(1f, along / (float) length);
        float x = dx - t * aheadX;
        float y = dy - t * aheadY;
        float z = dz - t * aheadZ;
        // The far end of the way counts a fifth of its distance, so nearer parts still come first.
        return Math.round(x * x + y * y + z * z + t * t * length / 25f);
    }

    private void drainFinishedGeneration() {
        GenJob job;
        while ((job = finishedGen.poll()) != null) {
            Entry entry = entries.get(job.pos);
            boolean stale = entry == null || entry.genJob != job;
            if (stale) {
                continue;
            }
            entry.genJob = null;
            genInFlight--;
            entry.chunk = job.result;
            world.putChunk(job.result);
            markNeighbourhoodForMeshing(job.pos);
        }
    }

    private final class GenJob extends JobSystem.Job {
        final long pos;
        volatile Chunk result;

        /** Whether it was submitted for the path, in front of the rest. */
        final boolean onPath;

        GenJob(long pos, long priority, boolean onPath) {
            super(priority * 2);
            this.pos = pos;
            this.onPath = onPath;
        }

        @Override
        protected void execute() {
            long start = System.nanoTime();
            WorkerScratch s = scratch.get();
            int cx = ChunkPos.x(pos);
            int cy = ChunkPos.y(pos);
            int cz = ChunkPos.z(pos);
            s.generator.generateInto(s.voxels, cx, cy, cz);
            byte[] blocks = s.voxels.getBlocks();
            result = Chunk.fromBlocks(cx, cy, cz, blocks, s.voxels.fine().finish(blocks));
            genNanos.addAndGet(System.nanoTime() - start);
            genCount.incrementAndGet();
            finishedGen.add(this);
        }
    }

    // ------------------------------------------------------------------
    // Meshing
    // ------------------------------------------------------------------

    private int maxMeshInFlight() {
        return jobs.threadCount() * 5;
    }

    private void addMeshCandidate(Entry entry) {
        if (!entry.meshCandidate) {
            entry.meshCandidate = true;
            meshCandidates.add(entry.pos);
        }
    }

    private void markNeighbourhoodForMeshing(long pos) {
        int x = ChunkPos.x(pos);
        int y = ChunkPos.y(pos);
        int z = ChunkPos.z(pos);
        for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    Entry neighbour = entries.get(ChunkPos.pack(x + dx, y + dy, z + dz));
                    if (neighbour != null && neighbour.chunk != null) {
                        addMeshCandidate(neighbour);
                    }
                }
            }
        }
    }

    private void onBlockChanged(int wx, int wy, int wz) {
        int lx = wx & Chunk.MASK;
        int ly = wy & Chunk.MASK;
        int lz = wz & Chunk.MASK;
        int cx = wx >> Chunk.SHIFT;
        int cy = wy >> Chunk.SHIFT;
        int cz = wz >> Chunk.SHIFT;
        for (int dy = edgeLow(ly); dy <= edgeHigh(ly); dy++) {
            for (int dz = edgeLow(lz); dz <= edgeHigh(lz); dz++) {
                for (int dx = edgeLow(lx); dx <= edgeHigh(lx); dx++) {
                    Entry entry = entries.get(ChunkPos.pack(cx + dx, cy + dy, cz + dz));
                    if (entry != null && entry.chunk != null) {
                        entry.forceRemesh = true;
                        addMeshCandidate(entry);
                    }
                }
            }
        }
    }

    /** A changed block also changes the light of faces up to {@link GreedyMesher#LIGHT_REACH} away. */
    private static int edgeLow(int local) {
        return local <= GreedyMesher.LIGHT_REACH ? -1 : 0;
    }

    private static int edgeHigh(int local) {
        return local >= Chunk.MASK - GreedyMesher.LIGHT_REACH ? 1 : 0;
    }

    private boolean needsMesh(Entry entry) {
        return entry.chunk != null && entry.inRenderRange && entry.meshJob == null
                && (entry.forceRemesh || entry.meshedVersion != entry.chunk.version());
    }

    private boolean neighboursLoaded(long pos) {
        int x = ChunkPos.x(pos);
        int y = ChunkPos.y(pos);
        int z = ChunkPos.z(pos);
        for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (world.getChunk(x + dx, y + dy, z + dz) == null) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * Looks at every candidate once. Ready ones are meshed nearest first; ones still missing
     * a neighbour are dropped, because that neighbour's arrival will add them back.
     */
    private void submitMeshing() {
        readyScratch.clear();
        for (int i = 0; i < meshCandidates.size; i++) {
            long pos = meshCandidates.get(i);
            Entry entry = entries.get(pos);
            if (entry == null) {
                continue;
            }
            if (!needsMesh(entry)) {
                entry.meshCandidate = false;
                continue;
            }
            if (!neighboursLoaded(pos)) {
                entry.meshCandidate = false;
                continue;
            }
            readyScratch.add(pos);
        }
        meshCandidates.clear();

        sortByDistance(readyScratch);
        for (int i = 0; i < readyScratch.size; i++) {
            long pos = readyScratch.get(i);
            Entry entry = entries.get(pos);
            boolean hasCapacity = meshInFlight < maxMeshInFlight();
            if (hasCapacity) {
                submitMeshJob(entry);
                entry.meshCandidate = false;
            } else {
                meshCandidates.add(pos);
            }
        }
    }

    private void sortByDistance(LongArray positions) {
        long[] keys = new long[positions.size];
        for (int i = 0; i < positions.size; i++) {
            long pos = positions.get(i);
            int dx = ChunkPos.x(pos) - centerX;
            int dy = ChunkPos.y(pos) - centerY;
            int dz = ChunkPos.z(pos) - centerZ;
            keys[i] = (priorityOf(dx, dy, dz) << 32) | i;
        }
        Arrays.sort(keys);
        long[] sorted = new long[positions.size];
        for (int i = 0; i < keys.length; i++) {
            sorted[i] = positions.get((int) keys[i]);
        }
        positions.clear();
        positions.addAll(sorted);
    }

    private void submitMeshJob(Entry entry) {
        long pos = entry.pos;
        int x = ChunkPos.x(pos);
        int y = ChunkPos.y(pos);
        int z = ChunkPos.z(pos);
        Chunk[] neighbourhood = new Chunk[27];
        for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    neighbourhood[(dx + 1) + (dz + 1) * 3 + (dy + 1) * 9] = world.getChunk(x + dx, y + dy, z + dz);
                }
            }
        }
        int dx = x - centerX;
        int dy = y - centerY;
        int dz = z - centerZ;
        MeshJob job = new MeshJob(pos, neighbourhood, entry.chunk.version(), priorityOf(dx, dy, dz),
                edits == null ? null : edits.patch(0, pos));
        entry.meshJob = job;
        entry.forceRemesh = false;
        meshInFlight++;
        jobs.submit(job);
    }

    private void drainFinishedMeshes() {
        MeshJob job;
        while ((job = finishedMesh.poll()) != null) {
            Entry entry = entries.get(job.pos);
            boolean stale = entry == null || entry.meshJob != job;
            if (stale) {
                continue;
            }
            entry.meshJob = null;
            meshInFlight--;
            if (entry.meshedVersion < 0) {
                meshedCount++;
            }
            entry.meshedVersion = job.version;
            if (job.connectivity != null) {
                entry.chunk.setConnectivity(job.connectivity);
            }
            meshSink.acceptMesh(job.pos, job.result);
            if (needsMesh(entry)) {
                addMeshCandidate(entry);
            }
        }
    }

    private final class MeshJob extends JobSystem.Job {
        final long pos;
        final Chunk[] neighbourhood;
        final int version;
        volatile ChunkMeshData result;
        volatile Short connectivity;

        final DistantEdits.Patch patch;

        MeshJob(long pos, Chunk[] neighbourhood, int version, long priority, DistantEdits.Patch patch) {
            // Meshing a chunk is worth more than generating one at the same distance.
            super(priority * 2 - 1);
            this.pos = pos;
            this.neighbourhood = neighbourhood;
            this.patch = patch;
            this.version = version;
        }

        @Override
        protected void execute() {
            long start = System.nanoTime();
            WorkerScratch s = scratch.get();
            // Distant terrain's finest level around the chunk, for the chunk's borders.
            s.generator.sampleCoarser(ChunkPos.x(pos) * Chunk.SIZE, ChunkPos.y(pos) * Chunk.SIZE,
                    ChunkPos.z(pos) * Chunk.SIZE, 1, s.coarser);
            if (patch != null) {
                patch.applyTo(ChunkPos.x(pos) * Chunk.SIZE, ChunkPos.y(pos) * Chunk.SIZE,
                        ChunkPos.z(pos) * Chunk.SIZE, 2, ProceduralGenerator.COARSER_SIZE, s.coarser);
            }
            s.mesher.setCoarser(s.coarser);
            result = s.mesher.mesh(neighbourhood);
            if (version > 0) {
                connectivity = ChunkConnectivity.compute(neighbourhood[13]);
            }
            meshNanos.addAndGet(System.nanoTime() - start);
            meshCount.incrementAndGet();
            finishedMesh.add(this);
        }
    }

    // ------------------------------------------------------------------
    // Stats / lifecycle
    // ------------------------------------------------------------------

    /** True once every chunk in render range has been meshed at least once. */
    public boolean isSettled() {
        return genCursor >= wanted.length && genInFlight == 0 && meshInFlight == 0 && meshCandidates.size == 0;
    }

    public StreamerStats stats() {
        long bytes = 0;
        for (Chunk chunk : world.chunks()) {
            bytes += chunk.storageBytes();
        }
        long gens = genCount.get();
        long meshes = meshCount.get();
        return new StreamerStats(
                wanted.length,
                world.chunkCount(),
                genInFlight,
                meshInFlight,
                meshCandidates.size,
                meshedCount,
                bytes,
                gens == 0 ? 0 : genNanos.get() / 1e6 / gens,
                meshes == 0 ? 0 : meshNanos.get() / 1e6 / meshes,
                gens,
                meshes
        );
    }

    public void dispose() {
        for (LongMap.Entry<Entry> e : entries) {
            if (e.value.genJob != null) {
                e.value.genJob.cancel();
            }
            if (e.value.meshJob != null) {
                e.value.meshJob.cancel();
            }
        }
        entries.clear();
    }
}
