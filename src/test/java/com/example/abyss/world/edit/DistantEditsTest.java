package com.example.abyss.world.edit;

import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.gen.LayerGenerator;
import com.example.abyss.world.lod.LodLayout;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What was changed shows in distant terrain, where a block of it is looked at. */
class DistantEditsTest {

    private static final int N = 34;

    private final Random random = new Random(3);
    private final WorldEdits edits = new WorldEdits();

    private void change(int times) {
        for (int i = 0; i < times; i++) {
            int x = random.nextInt(150) - 75;
            int y = random.nextInt(90) - 340;
            int z = random.nextInt(100) - 20;
            if (i % 4 == 0) { // one that even the coarsest level looks at
                x = (x & -32) + 16;
                y = (y & -32) + 16;
                z = (z & -32) + 16;
            }
            switch (random.nextInt(6)) {
                case 0 -> edits.forget(x, y, z);
                case 1 -> {
                    byte[] cubes = new byte[FineBlocks.CUBES];
                    int filled = random.nextInt(cubes.length + 1);
                    Arrays.fill(cubes, 0, filled, VoxelType.STONE.id());
                    edits.record(x, y, z, 0, VoxelType.FINE.id(), cubes, random.nextInt(3), i);
                }
                default -> edits.record(x, y, z, VoxelType.STONE.id(), random.nextInt(9), null, 0, i);
            }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void everyLevelShowsWhatIsThereNow(int level) {
        DistantEdits distant = new DistantEdits(edits);
        int size = LodLayout.chunkSize(level);
        int seen = 0;
        for (int round = 0; round < 3; round++) {
            change(20_000);
            for (int cy = Math.floorDiv(-345, size); cy <= Math.floorDiv(-245, size); cy++) {
                for (int cz = Math.floorDiv(-25, size); cz <= Math.floorDiv(85, size); cz++) {
                    for (int cx = Math.floorDiv(-80, size); cx <= Math.floorDiv(80, size); cx++) {
                        byte[] expected = stone();
                        int more = oneByOne(cx * size, cy * size, cz * size, 1 << level, expected);
                        byte[] samples = stone();
                        DistantEdits.Patch patch = distant.patch(level, ChunkPos.pack(cx, cy, cz));
                        assertEquals(more, patch == null ? 0 : patch.applyTo(cx * size, cy * size, cz * size, 1 << level, N, samples));
                        assertArrayEquals(expected, samples, "chunk " + cx + " " + cy + " " + cz);
                        seen += Arrays.equals(expected, stone()) ? 0 : 1;
                    }
                }
            }
        }
        assertTrue(seen > 0, "nothing was changed to compare");
    }

    @Test
    void aJobSeesTheWorldAsItWasWhenItWasGivenOut() {
        change(20_000);
        DistantEdits distant = new DistantEdits(edits);
        long pos = ChunkPos.pack(0, -5, 0);
        byte[] expected = stone();
        oneByOne(0, -5 * 64, 0, 2, expected);
        DistantEdits.Patch patch = distant.patch(1, pos);
        change(20_000);
        byte[] samples = stone();
        patch.applyTo(0, -5 * 64, 0, 2, N, samples);
        assertArrayEquals(expected, samples);
    }

    private static byte[] stone() {
        byte[] samples = new byte[N * N * N];
        Arrays.fill(samples, VoxelType.STONE.id());
        return samples;
    }

    /** The same the plain way: every edit there is, laid over the samples if it is on one. */
    private int oneByOne(int baseX, int baseY, int baseZ, int stride, byte[] samples) {
        int more = 0;
        for (LongMap.Entry<IntMap<WorldEdits.Edit>> chunk : new LongMap.Entries<IntMap<WorldEdits.Edit>>(edits.chunks())) {
            for (IntMap.Entry<WorldEdits.Edit> e : new IntMap.Entries<WorldEdits.Edit>(chunk.value)) {
                int a = ChunkPos.x(chunk.key) * Chunk.SIZE + (e.key & Chunk.MASK) - LayerGenerator.sampleCoord(baseX, stride, 0);
                int c = ChunkPos.y(chunk.key) * Chunk.SIZE + (e.key >> 10) - LayerGenerator.sampleCoord(baseY, stride, 0);
                int b = ChunkPos.z(chunk.key) * Chunk.SIZE + (e.key >> 5 & Chunk.MASK) - LayerGenerator.sampleCoord(baseZ, stride, 0);
                if (Math.floorMod(a, stride) != 0 || Math.floorMod(b, stride) != 0 || Math.floorMod(c, stride) != 0
                        || Math.min(a, Math.min(b, c)) < 0 || Math.max(a, Math.max(b, c)) >= N * stride) {
                    continue;
                }
                byte type = e.value.now;
                if (e.value.cubes != null) {
                    int filled = 0;
                    for (byte cube : e.value.cubes) {
                        filled += cube == VoxelType.AIR.id() ? 0 : 1;
                    }
                    type = filled * (e.value.stage == WorldEdits.BY_HAND ? 5 : 2) >= FineBlocks.CUBES ? VoxelType.STONE.id() : VoxelType.AIR.id();
                }
                int s = (c / stride * N + b / stride) * N + a / stride;
                more += (VoxelType.isVisible(type) ? 1 : 0) - (VoxelType.isVisible(samples[s]) ? 1 : 0);
                samples[s] = type;
            }
        }
        return more;
    }
}
