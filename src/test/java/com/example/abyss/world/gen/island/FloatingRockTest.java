package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The pit's wall is rough, full of caves and cut by streams, but no piece of it hangs in the air. One seed after another: each keeps
 * every thread busy by itself, and at once they would fill the heap.
 */
@Tag("slow")
class FloatingRockTest {

    private static final int SIZE = VoxelData.SIZE;
    /** Chunks a window is wide, and from where to where: below that the gardens' rocks float, and are meant to. */
    private static final int WIDE = 5;
    private static final int LOWEST = -32;
    private static final int LAYERS = 36;
    private static final int X = WIDE * SIZE;
    private static final int Y = LAYERS * SIZE;

    @ParameterizedTest
    @Execution(ExecutionMode.SAME_THREAD) // on the class it would queue up behind other classes
    @ValueSource(longs = {42, -508950181, 1393})
    void noRockHangsOnNothingAroundThePit(long seed) {
        IslandShape shape = new IslandShape(seed);
        List<String> loose = new ArrayList<>();
        // One for each thread at work, handed on from window to window: each keeps some 100 MB of what it has worked out.
        // The first is made here, not in the loop, where all threads would wait for the seed's water, and that for a free thread.
        Queue<ProceduralGenerator> generators = new ConcurrentLinkedQueue<>(List.of(new ProceduralGenerator(seed)));
        for (int k = 0; k < 4; k++) {
            double a = 2 * Math.PI * k / 4 + 0.4;
            float r = shape.pitRadius((float) Math.cos(a), (float) Math.sin(a)) - 25;
            loose(seed, generators, Math.floorDiv((int) (Math.cos(a) * r), SIZE) - WIDE / 2, Math.floorDiv((int) (Math.sin(a) * r), SIZE) - WIDE / 2, loose);
        }
        assertEquals(List.of(), loose, "seed " + seed);
    }

    private static void loose(long seed, Queue<ProceduralGenerator> generators, int cx, int cz, List<String> out) {
        // 1 rock, 2 what is built: rock that touches that is held by it.
        byte[] is = new byte[X * X * Y];
        IntStream.range(0, WIDE * WIDE * LAYERS).parallel().forEach(i -> {
            int x = i % WIDE;
            int z = i / WIDE % WIDE;
            int y = i / WIDE / WIDE;
            ProceduralGenerator free = generators.poll();
            ProceduralGenerator generator = free == null ? new ProceduralGenerator(seed) : free;
            byte[] blocks = generator.generateChunk(cx + x, LOWEST + y, cz + z).getBlocks();
            generators.add(generator);
            for (int b = 0; b < blocks.length; b++) {
                VoxelType t = VoxelType.byId(blocks[b]);
                boolean rock = VoxelType.isSolid(blocks[b]) && t != VoxelType.LEAVES && t != VoxelType.WOOD && t != VoxelType.VINE;
                is[((y * SIZE + (b >> 10)) * X + z * SIZE + (b >> 5 & 31)) * X + x * SIZE + (b & 31)] = (byte) (t == VoxelType.FINE ? 2 : rock ? 1 : 0);
            }
        });
        BitSet seen = new BitSet(is.length);
        int[] piece = new int[1 << 16];
        for (int start = 0; start < is.length; start++) {
            if (is[start] != 1 || seen.get(start)) {
                continue;
            }
            int n = 0;
            boolean held = false;
            piece[n++] = start;
            seen.set(start);
            for (int i = 0; i < n; i++) {
                int p = piece[i];
                int x = p % X;
                int z = p / X % X;
                int y = p / X / X;
                held |= x == 0 || z == 0 || y == 0 || x == X - 1 || z == X - 1 || y == Y - 1; // it may go on beyond the window
                for (int side = 0; side < 6; side++) {
                    int d = (side & 1) * 2 - 1;
                    int at = d + (side < 2 ? x : side < 4 ? z : y);
                    if (at < 0 || at >= (side < 4 ? X : Y)) {
                        continue;
                    }
                    int q = p + d * (side < 2 ? 1 : side < 4 ? X : X * X);
                    held |= is[q] == 2;
                    if (is[q] == 1 && !seen.get(q)) {
                        seen.set(q);
                        if (n == piece.length) {
                            piece = Arrays.copyOf(piece, n * 2);
                        }
                        piece[n++] = q;
                    }
                }
            }
            if (!held) {
                out.add(n + " blocks at " + (start % X + cx * SIZE) + ", " + (start / X / X + LOWEST * SIZE) + ", " + (start / X % X + cz * SIZE));
            }
        }
    }
}
