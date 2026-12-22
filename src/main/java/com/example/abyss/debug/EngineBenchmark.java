package com.example.abyss.debug;

import com.example.abyss.WorldConstants;
import com.example.abyss.engine.jobs.JobSystem;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.mesh.ChunkMeshData;
import com.example.abyss.world.lod.LodLayout;
import com.example.abyss.world.mesh.GreedyMesher;
import com.example.abyss.world.stream.ChunkMeshSink;
import com.example.abyss.world.stream.ChunkStreamer;
import com.example.abyss.world.stream.StreamerStats;
import com.example.abyss.world.voxel.VoxelData;

/**
 * Headless engine benchmark, run with {@code ./gradlew bench}. No window or GPU needed.
 * <ol>
 *   <li>Single-thread cost of generating and meshing chunks at several depths, and the
 *       resulting mesh size, at one spot in each layer.</li>
 *   <li>The real streamer on the worker pool: time until everything in render range is
 *       generated and meshed, starting from nothing, at each depth.</li>
 * </ol>
 */
public final class EngineBenchmark {

    private static final long SEED = 42L;
    /** One spot per layer, on terrain near the shaft. */
    private static final Spot[] ALL_SPOTS = {
            new Spot(Layer.SURFACE, 1250, 160, 0),
            // The middle of the town.
            new Spot(Layer.SURFACE, -760, 90, 740),
            new Spot(Layer.THE_EDGE, 690, -300, 650),
            new Spot(Layer.FOREST_DEPTHS, 700, -1100, 400),
            new Spot(Layer.HANGING_GARDENS, 300, -1900, 200),
            new Spot(Layer.THE_THROAT, 40, -3200, 20),
            new Spot(Layer.CLOUD_FLOOR, -1000, -6200, 1000),
            new Spot(Layer.THE_SPLINTERS, -300, -6900, 300),
            new Spot(Layer.UPSIDE_DOWN_FOREST, -900, -7500, 900),
            new Spot(Layer.OCEANIA, 900, -9420, 600),
            new Spot(Layer.THE_DRAIN, 130, -10800, 0),
            new Spot(Layer.THE_BOILER, 500, -12150, 200),
            new Spot(Layer.THE_SOURCE, 0, -12550, 120),
    };

    private record Spot(Layer layer, int x, int y, int z) {
        @Override
        public String toString() {
            return String.format("%-18s (%d, %d, %d)", layer, x, y, z);
        }
    }

    private EngineBenchmark() {
    }

    /**
     * @param args optionally {@code --layers=NAME,...} (layer names, any case) to measure only
     *             those layers' spots
     */
    public static void main(String[] args) {
        Spot[] spots = ALL_SPOTS;
        for (String arg : args) {
            if (arg.startsWith("--layers=")) {
                java.util.List<String> names = java.util.Arrays.stream(arg.substring(9).split(","))
                        .map(n -> n.trim().toUpperCase(java.util.Locale.ROOT).replace('-', '_')).toList();
                spots = java.util.Arrays.stream(ALL_SPOTS).filter(sp -> names.contains(sp.layer().name()))
                        .toArray(Spot[]::new);
            }
        }
        System.out.printf("Workers: %d   cores: %d   max heap: %d MB%n",
                WorldConstants.WORKER_THREADS, Runtime.getRuntime().availableProcessors(),
                Runtime.getRuntime().maxMemory() / 1048576);
        warmUp();
        System.out.println();
        System.out.println("Single thread, 5x5x5 chunks per spot:");
        System.out.println("  spot                                    gen ms  mesh ms  quads/chunk  KB/chunk(GPU)  uniform%  fine quads%");
        for (Spot spot : spots) {
            singleThread(spot);
        }
        System.out.println();
        System.out.println("Distant terrain, single thread, 4x3x4 coarse chunks per level around each spot:");
        System.out.println("  spot                                    level  block  sample ms  mesh ms  quads/chunk  KB/chunk  empty%");
        for (Spot spot : spots) {
            for (int level = 1; level <= 5; level++) {
                coarse(spot, level);
            }
        }
        System.out.println();
        System.out.printf("Streaming from empty, render distance %d x %d:%n",
                WorldConstants.DEFAULT_RENDER_RADIUS_H, WorldConstants.DEFAULT_RENDER_RADIUS_V);
        System.out.println("  spot                                    settle s  loaded  meshed  GPU MB  heap MB(chunks)");
        for (Spot spot : spots) {
            streaming(spot);
        }
        System.exit(0);
    }

    private static void warmUp() {
        ProceduralGenerator generator = new ProceduralGenerator(SEED);
        VoxelData voxels = new VoxelData();
        for (int i = 0; i < 60; i++) {
            generator.generateInto(voxels, 20 + i % 4, -10 - i / 4, 0);
        }
    }

    private static void singleThread(Spot spot) {
        ProceduralGenerator generator = new ProceduralGenerator(SEED);
        VoxelData voxels = new VoxelData();
        GreedyMesher mesher = new GreedyMesher();
        int baseX = Math.floorDiv(spot.x(), 32);
        int baseY = Math.floorDiv(spot.y(), 32);
        int baseZ = Math.floorDiv(spot.z(), 32);
        int r = 2;
        int side = 2 * r + 1;
        Chunk[] chunks = new Chunk[side * side * side];
        int uniform = 0;
        long genStart = System.nanoTime();
        for (int y = 0; y < side; y++) {
            for (int z = 0; z < side; z++) {
                for (int x = 0; x < side; x++) {
                    generator.generateInto(voxels, baseX + x - r, baseY + y - r, baseZ + z - r);
                    Chunk chunk = Chunk.fromBlocks(baseX + x - r, baseY + y - r, baseZ + z - r, voxels.getBlocks(),
                            voxels.fine().finish(voxels.getBlocks()));
                    chunks[(y * side + z) * side + x] = chunk;
                    uniform += chunk.isUniform() ? 1 : 0;
                }
            }
        }
        double genMs = (System.nanoTime() - genStart) / 1e6 / chunks.length;
        long meshStart = System.nanoTime();
        long quads = 0;
        long fineQuads = 0;
        long bytes = 0;
        int meshed = 0;
        Chunk[] hood = new Chunk[27];
        byte[] coarser = new byte[18 * 18 * 18];
        for (int y = 1; y < side - 1; y++) {
            for (int z = 1; z < side - 1; z++) {
                for (int x = 1; x < side - 1; x++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            for (int dx = -1; dx <= 1; dx++) {
                                hood[(dx + 1) + (dz + 1) * 3 + (dy + 1) * 9] =
                                        chunks[((y + dy) * side + (z + dz)) * side + (x + dx)];
                            }
                        }
                    }
                    generator.sampleCoarser((baseX + x - r) * Chunk.SIZE, (baseY + y - r) * Chunk.SIZE,
                            (baseZ + z - r) * Chunk.SIZE, 1, coarser);
                    mesher.setCoarser(coarser);
                    ChunkMeshData mesh = mesher.mesh(hood);
                    quads += mesh.totalQuads();
                    fineQuads += mesh.fineQuads();
                    bytes += mesh.byteSize();
                    meshed++;
                }
            }
        }
        double meshMs = (System.nanoTime() - meshStart) / 1e6 / meshed;
        System.out.printf("  %-40s  %6.2f  %7.2f  %11d  %13.1f  %7.0f%%  %10.0f%%%n",
                spot.toString(), genMs, meshMs,
                quads / meshed, bytes / 1024.0 / meshed, 100.0 * uniform / chunks.length,
                100.0 * fineQuads / Math.max(1, quads));
    }

    private static void coarse(Spot spot, int level) {
        ProceduralGenerator generator = new ProceduralGenerator(SEED);
        GreedyMesher mesher = new GreedyMesher();
        int stride = 1 << level;
        int size = Chunk.SIZE * stride;
        int cx = Math.floorDiv(spot.x(), size);
        int cy = Math.floorDiv(spot.y(), size);
        int cz = Math.floorDiv(spot.z(), size);
        long sampleNanos = 0;
        long meshNanos = 0;
        long quads = 0;
        long bytes = 0;
        int count = 0;
        int empty = 0;
        byte[] around = new byte[32 * 32 * 32];
        for (int y = -1; y <= 1; y++) {
            for (int z = -2; z <= 1; z++) {
                for (int x = 2; x <= 5; x++) {
                    long t0 = System.nanoTime();
                    int solid = generator.sampleCoarse((cx + x) * size, (cy + y) * size, (cz + z) * size, stride,
                            mesher.borderedBuffer(), mesher.distantCubes());
                    long t1 = System.nanoTime();
                    sampleNanos += t1 - t0;
                    count++;
                    if (solid == 0) {
                        empty++;
                        continue;
                    }
                    if (level < LodLayout.LEVELS) {
                        generator.sampleAround((cx + x) * size, (cy + y) * size, (cz + z) * size, stride, around);
                        mesher.setAround(around, ProceduralGenerator.aroundMargin(stride), stride, (cx + x) * size, (cy + y) * size, (cz + z) * size);
                    }
                    com.example.abyss.world.mesh.SectionedMeshData mesh = mesher.meshOctants();
                    meshNanos += System.nanoTime() - t1;
                    quads += mesh.opaqueQuads() + mesh.transparentQuads();
                    bytes += mesh.byteSize();
                    if (mesh.isEmpty()) {
                        empty++;
                    }
                }
            }
        }
        System.out.printf("  %-40s  %5d  %5d  %9.2f  %7.2f  %11d  %8.1f  %5.0f%%%n",
                spot.toString(), level, stride,
                sampleNanos / 1e6 / count, meshNanos / 1e6 / count, quads / count, bytes / 1024.0 / count,
                100.0 * empty / count);
    }

    private static void streaming(Spot spot) {
        World world = new World();
        JobSystem jobs = new JobSystem(WorldConstants.WORKER_THREADS);
        long[] gpuBytes = {0};
        ChunkMeshSink sink = new ChunkMeshSink() {
            private final com.badlogic.gdx.utils.LongMap<Integer> sizes = new com.badlogic.gdx.utils.LongMap<>();

            @Override
            public void acceptMesh(long pos, ChunkMeshData mesh) {
                Integer old = sizes.put(pos, mesh.byteSize());
                gpuBytes[0] += mesh.byteSize() - (old == null ? 0 : old);
            }

            @Override
            public void removeMesh(long pos) {
                Integer old = sizes.remove(pos);
                gpuBytes[0] -= old == null ? 0 : old;
            }
        };
        ChunkStreamer streamer = new ChunkStreamer(world, jobs, sink, () -> new ProceduralGenerator(SEED),
                WorldConstants.DEFAULT_RENDER_RADIUS_H, WorldConstants.DEFAULT_RENDER_RADIUS_V);
        long start = System.nanoTime();
        do {
            streamer.update(spot.x(), spot.y(), spot.z());
            sleepQuietly();
        } while (!streamer.isSettled() && System.nanoTime() - start < 120_000_000_000L);
        double seconds = (System.nanoTime() - start) / 1e9;
        StreamerStats stats = streamer.stats();
        System.out.printf("  %-40s  %8.2f  %6d  %6d  %6.1f  %15.1f%n",
                spot.toString(), seconds,
                stats.loadedChunks(), stats.meshedChunks(), gpuBytes[0] / 1048576.0, stats.chunkBytes() / 1048576.0);
        streamer.dispose();
        jobs.shutdown();
    }

    private static void sleepQuietly() {
        try {
            Thread.sleep(2);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
