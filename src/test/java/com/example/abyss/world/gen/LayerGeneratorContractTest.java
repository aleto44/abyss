package com.example.abyss.world.gen;

import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What every {@link LayerGenerator} must do, checked for each layer: a new layer's generator
 * passes these before it replaces the old one.
 */
class LayerGeneratorContractTest {

    private static final long SEED = 42L;
    private static final int SIZE = VoxelData.SIZE;
    /** Chunks looked at from the axis outwards, each way, in a wide shaft. */
    private static final int SPREAD = 6;

    @Test
    void everyLayerHasAGenerator() {
        ProceduralGenerator generator = new ProceduralGenerator(SEED);
        for (Layer layer : Layer.values()) {
            assertNotNull(generator.generatorFor(layer), layer.name());
        }
    }

    /** Chunks across each layer's shaft wall, at its top, middle and bottom. */
    private static List<int[]> sampleChunks() {
        List<int[]> chunks = new ArrayList<>();
        for (Layer layer : Layer.values()) {
            int[] ys = {layer.getYStart() - 1, (layer.getYStart() + layer.getYEnd()) / 2, layer.getYEnd() + 1};
            for (int y : ys) {
                int r = Math.round(ShaftLight.radius(y));
                chunks.add(new int[]{Math.floorDiv(r, SIZE), Math.floorDiv(y, SIZE), 0});
                chunks.add(new int[]{0, Math.floorDiv(y, SIZE), Math.floorDiv(-r, SIZE)});
            }
        }
        return chunks;
    }

    @Test
    void sameBlocksWhateverOrderChunksAreMadeIn() {
        List<int[]> chunks = sampleChunks();
        ProceduralGenerator forward = new ProceduralGenerator(SEED);
        ProceduralGenerator backward = new ProceduralGenerator(SEED);
        List<byte[]> first = new ArrayList<>();
        for (int[] c : chunks) {
            first.add(forward.generateChunk(c[0], c[1], c[2]).getBlocks().clone());
        }
        VoxelData reused = new VoxelData();
        for (int i = chunks.size() - 1; i >= 0; i--) {
            int[] c = chunks.get(i);
            backward.generateInto(reused, c[0], c[1], c[2]);
            assertArrayEquals(first.get(i), reused.getBlocks(),
                    "chunk (" + c[0] + ", " + c[1] + ", " + c[2] + ") depends on what was made before it");
        }
    }

    @Test
    void distantSamplesAreDeterministicToo() {
        ProceduralGenerator a = new ProceduralGenerator(SEED);
        ProceduralGenerator b = new ProceduralGenerator(SEED);
        byte[] outA = new byte[34 * 34 * 34];
        byte[] outB = new byte[34 * 34 * 34];
        for (Layer layer : Layer.values()) {
            int y = (layer.getYStart() + layer.getYEnd()) / 2;
            for (int stride = 2; stride <= 8; stride *= 2) {
                int size = SIZE * stride;
                int baseY = Math.floorDiv(y, size) * size;
                a.sampleCoarse(0, baseY, 0, stride, outA);
                a.sampleCoarse(size, baseY - size, size, stride, outB);
                b.sampleCoarse(0, baseY, 0, stride, outB);
                assertArrayEquals(outA, outB, layer + " stride " + stride);
            }
        }
    }

    /**
     * Where two layers meet, the shaft is mostly open on both sides of the boundary, so neither
     * layer's generator closes it off from the other. Things may hang in it (Hanging Gardens'
     * islands fill about 15%), but it is never walled off.
     */
    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = "THE_SOURCE")
    @Tag("slow")
    void shaftStaysOpenAcrossEveryLayerBoundary(Layer above) {
        ProceduralGenerator generator = new ProceduralGenerator(SEED);
        Layer[] layers = Layer.values();
        int boundary = above.getYEnd();
        for (int y : new int[]{boundary + 4, boundary - 4}) {
            // The narrower side's radius: the light table blends across the boundary.
            float reach = 0.4f * Math.min(ShaftLight.radius(boundary + 150), ShaftLight.radius(boundary - 150));
            int open = 0;
            int total = 0;
            // A wide shaft is judged by a spread of chunks: every one of Oceania's 8,000 took 100 s.
            int every = Math.max(1, (int) (reach / (SIZE * SPREAD)));
            java.util.Map<Integer, VoxelData> chunks = new java.util.HashMap<>();
            for (int x = -(int) reach; x <= reach; x += 4) {
                for (int z = -(int) reach; z <= reach; z += 4) {
                    if (x * x + z * z > reach * reach) {
                        continue;
                    }
                    int cx = Math.floorDiv(x, SIZE);
                    int cz = Math.floorDiv(z, SIZE);
                    if (Math.floorMod(cx, every) != 0 || Math.floorMod(cz, every) != 0) {
                        continue;
                    }
                    int cy = Math.floorDiv(y, SIZE);
                    VoxelData chunk = chunks.computeIfAbsent(cx * 4096 + cz, k -> generator.generateChunk(cx, cy, cz));
                    VoxelType type = chunk.getType(Math.floorMod(x, SIZE), Math.floorMod(y, SIZE), Math.floorMod(z, SIZE));
                    open += type.isSolid() ? 0 : 1;
                    total++;
                }
            }
            assertTrue(open >= 0.75 * total, above + "/" + layers[above.ordinal() + 1] + " at y=" + y + ": only "
                    + open + " of " + total + " points near the axis are open");
        }
    }

    @Test
    void sampleRowsAreSplitBetweenGeneratorsWithoutGaps() {
        // A grid straddling the island's floor: rows above come from the island, rows below from
        // the layer underneath; every row must be written.
        ProceduralGenerator generator = new ProceduralGenerator(SEED);
        byte[] out = new byte[34 * 34 * 34];
        java.util.Arrays.fill(out, (byte) -1);
        generator.sampleCoarse(900, -1600, 0, 8, out);
        for (byte b : out) {
            assertTrue(b >= 0 && b < VoxelType.count(), "unwritten sample");
        }
        assertEquals(34 * 34 * 34, out.length);
    }
}
