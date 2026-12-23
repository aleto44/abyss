package com.example.abyss.world.gen;

import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A chunk closes its border with coarser terrain by its own sample of that terrain
 * ({@code ProceduralGenerator.sampleCoarser}), so that must hold the leaves the coarser chunk itself is
 * built from: where the two differ, a face is missing from both or drawn by both.
 */
@Tag("slow")
class DistantSeamsTest {

    private static final int CHUNKS = 100;

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 4, 8})
    void chunksSeeTheTreesOfTheCoarserTerrainBesideThem(int stride) {
        ProceduralGenerator generator = new ProceduralGenerator(42);
        IslandShape shape = new IslandShape(42);
        Random random = new Random(stride);
        byte[] near = new byte[18 * 18 * 18];
        byte[] coarse = new byte[34 * 34 * 34];
        int size = 32 * stride;
        int leaves = 0;
        for (int k = 0; k < CHUNKS; k++) {
            // The woods round the pit: chunks holding the tops of trees.
            double angle = random.nextDouble() * 2 * Math.PI;
            double r = 950 + 900 * random.nextDouble();
            int blockX = (int) (Math.cos(angle) * r);
            int blockZ = (int) (Math.sin(angle) * r);
            int x = Math.floorDiv(blockX, size);
            int y = Math.floorDiv((int) shape.height(blockX, blockZ) + 8, size);
            int z = Math.floorDiv(blockZ, size);
            int px = Math.floorDiv(x, 2);
            int py = Math.floorDiv(y, 2);
            int pz = Math.floorDiv(z, 2);
            generator.sampleCoarser(x * size, y * size, z * size, stride, near);
            generator.sampleCoarse(px * 2 * size, py * 2 * size, pz * 2 * size, 2 * stride, coarse);
            int lowX = (x - 2 * px) * 16;
            int lowY = (y - 2 * py) * 16;
            int lowZ = (z - 2 * pz) * 16;
            for (int i = 0; i < near.length; i++) {
                int a = i % 18;
                int b = i / 18 % 18;
                int row = i / (18 * 18);
                boolean here = near[i] == VoxelType.LEAVES.id();
                boolean there = coarse[((row + lowY) * 34 + b + lowZ) * 34 + a + lowX] == VoxelType.LEAVES.id();
                assertEquals(there, here, "leaves in voxel " + a + ", " + row + ", " + b + " of chunk " + x + ", " + y + ", " + z);
                leaves += here ? 1 : 0;
            }
        }
        assertTrue(leaves > 1000, "too few trees to tell: " + leaves);
    }
}
