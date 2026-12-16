package com.example.abyss.debug;

import com.example.abyss.WorldConstants;
import com.example.abyss.engine.jobs.JobSystem;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.mesh.ChunkMeshData;
import com.example.abyss.world.mesh.GreedyMesher;
import com.example.abyss.world.stream.ChunkMeshSink;
import com.example.abyss.world.stream.ChunkStreamer;
import com.example.abyss.world.stream.StreamerStats;
import com.example.abyss.world.voxel.VoxelData;

/**
 * Headless engine benchmark, run with {@code ./gradlew bench}. No window or GPU needed.
 * <ol>
 *   <li>Single-thread cost of generating and meshing chunks at several depths, and the
 *       resulting mesh size.</li>
 *   <li>The real streamer on the worker pool: time until everything in render range is
 *       generated and meshed, starting from nothing, at each depth.</li>
 * </ol>
 */
public final class EngineBenchmark {

    private static final long SEED = 42L;
    private static final int[][] SPOTS = {
            {700, 160, 0},
            {500, -400, 0},
            {300, -1900, 200},
            {100, -3900, 100},
            {0, -6200, 300},
    };

    private EngineBenchmark() {
    }

    public static void main(String[] args) {
        System.out.printf("Workers: %d   cores: %d   max heap: %d MB%n",
                WorldConstants.WORKER_THREADS, Runtime.getRuntime().availableProcessors(),
                Runtime.getRuntime().maxMemory() / 1048576);
        warmUp();
        System.out.println();
        System.out.println("Single thread, 5x5x5 chunks per spot:");
        System.out.println("  spot (x, y, z)          gen ms  mesh ms  quads/chunk  KB/chunk(GPU)  uniform%");
        for (int[] spot : SPOTS) {
            singleThread(spot);
        }
        System.out.println();
        System.out.println("Distant terrain, single thread, 4x3x4 coarse chunks per level around each spot:");
        System.out.println("  spot (x, y, z)          level  block  sample ms  mesh ms  quads/chunk  KB/chunk  empty%");
        for (int[] spot : SPOTS) {
            for (int level = 1; level <= 5; level++) {
                coarse(spot, level);
            }
        }
        System.out.println();
        System.out.printf("Streaming from empty, render distance %d x %d:%n",
                WorldConstants.DEFAULT_RENDER_RADIUS_H, WorldConstants.DEFAULT_RENDER_RADIUS_V);
        System.out.println("  spot (x, y, z)          settle s  loaded  meshed  GPU MB  heap MB(chunks)");
        for (int[] spot : SPOTS) {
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

    private static void singleThread(int[] spot) {
        ProceduralGenerator generator = new ProceduralGenerator(SEED);
        VoxelData voxels = new VoxelData();
        GreedyMesher mesher = new GreedyMesher();
        int baseX = Math.floorDiv(spot[0], 32);
        int baseY = Math.floorDiv(spot[1], 32);
        int baseZ = Math.floorDiv(spot[2], 32);
        int r = 2;
        int side = 2 * r + 1;
        Chunk[] chunks = new Chunk[side * side * side];
        int uniform = 0;
        long genStart = System.nanoTime();
        for (int y = 0; y < side; y++) {
            for (int z = 0; z < side; z++) {
                for (int x = 0; x < side; x++) {
                    generator.generateInto(voxels, baseX + x - r, baseY + y - r, baseZ + z - r);
                    Chunk chunk = Chunk.fromBlocks(baseX + x - r, baseY + y - r, baseZ + z - r, voxels.getBlocks());
                    chunks[(y * side + z) * side + x] = chunk;
                    uniform += chunk.isUniform() ? 1 : 0;
                }
            }
        }
        double genMs = (System.nanoTime() - genStart) / 1e6 / chunks.length;
        long meshStart = System.nanoTime();
        long quads = 0;
        long bytes = 0;
        int meshed = 0;
        Chunk[] hood = new Chunk[27];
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
                    ChunkMeshData mesh = mesher.mesh(hood);
                    quads += mesh.totalQuads();
                    bytes += mesh.byteSize();
                    meshed++;
                }
            }
        }
        double meshMs = (System.nanoTime() - meshStart) / 1e6 / meshed;
        System.out.printf("  %-22s  %6.2f  %7.2f  %11d  %13.1f  %7.0f%%%n",
                "(" + spot[0] + ", " + spot[1] + ", " + spot[2] + ")", genMs, meshMs,
                quads / meshed, bytes / 1024.0 / meshed, 100.0 * uniform / chunks.length);
    }

    private static void coarse(int[] spot, int level) {
        ProceduralGenerator generator = new ProceduralGenerator(SEED);
        GreedyMesher mesher = new GreedyMesher();
        int stride = 1 << level;
        int size = Chunk.SIZE * stride;
        int cx = Math.floorDiv(spot[0], size);
        int cy = Math.floorDiv(spot[1], size);
        int cz = Math.floorDiv(spot[2], size);
        long sampleNanos = 0;
        long meshNanos = 0;
        long quads = 0;
        long bytes = 0;
        int count = 0;
        int empty = 0;
        for (int y = -1; y <= 1; y++) {
            for (int z = -2; z <= 1; z++) {
                for (int x = 2; x <= 5; x++) {
                    long t0 = System.nanoTime();
                    int solid = generator.sampleCoarse((cx + x) * size, (cy + y) * size, (cz + z) * size, stride,
                            mesher.borderedBuffer());
                    long t1 = System.nanoTime();
                    sampleNanos += t1 - t0;
                    count++;
                    boolean trivially = solid == 0 || solid == 34 * 34 * 34;
                    if (trivially) {
                        empty++;
                        continue;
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
        System.out.printf("  %-22s  %5d  %5d  %9.2f  %7.2f  %11d  %8.1f  %5.0f%%%n",
                "(" + spot[0] + ", " + spot[1] + ", " + spot[2] + ")", level, stride,
                sampleNanos / 1e6 / count, meshNanos / 1e6 / count, quads / count, bytes / 1024.0 / count,
                100.0 * empty / count);
    }

    private static void streaming(int[] spot) {
        World world = new World(SEED);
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
            streamer.update(spot[0], spot[1], spot[2]);
            sleepQuietly();
        } while (!streamer.isSettled() && System.nanoTime() - start < 120_000_000_000L);
        double seconds = (System.nanoTime() - start) / 1e9;
        StreamerStats stats = streamer.stats();
        System.out.printf("  %-22s  %8.2f  %6d  %6d  %6.1f  %15.1f%n",
                "(" + spot[0] + ", " + spot[1] + ", " + spot[2] + ")", seconds,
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
