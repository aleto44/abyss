package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.gardens.Floaters;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IslandTest {

    private static final int SIZE = VoxelData.SIZE;
    private final ProceduralGenerator generator = new ProceduralGenerator(42L);

    @Test
    void pitCentreIsOpenAirFromTheRingDownToWhereRockFloats() {
        for (int cy = Math.floorDiv(Floaters.LIFT_START, SIZE) + 1; cy <= 4; cy++) {
            VoxelData chunk = generator.generateChunk(0, cy, 0);
            for (byte b : chunk.getBlocks()) {
                assertEquals(VoxelType.AIR.id(), b, "pit centre chunk y=" + cy * SIZE + " should be all air, not rock or sea");
            }
        }
    }

    @Test
    void townSlopeIsGroundWellAboveTheSea() {
        IslandProcessor island = new IslandProcessor(42L);
        for (int angle = 0; angle < 360; angle += 30) {
            double a = Math.toRadians(angle);
            int x = (int) Math.round(Math.cos(a) * 1300);
            int z = (int) Math.round(Math.sin(a) * 1300);
            float h = island.column(x, z, 1).height();
            assertTrue(h > 60 && h < 250, "town slope height at angle " + angle + " was " + h);
        }
    }

    @Test
    void openSeaIsSeaBelowSeaLevelAndAirAbove() {
        int cx = 6000 / SIZE;
        VoxelData below = generator.generateChunk(cx, -1, 0);
        VoxelData above = generator.generateChunk(cx, 0, 0);
        int sea = 0;
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                boolean floorReached = false;
                for (int y = SIZE - 1; y >= 0; y--) {
                    VoxelType t = below.getType(x, y, z);
                    if (t.isSolid()) {
                        floorReached = true;
                    } else {
                        assertTrue(!floorReached || t == VoxelType.SEA, "open block under the sea floor");
                        assertEquals(VoxelType.SEA, t, "open water below sea level should be sea");
                        sea++;
                    }
                }
                for (int y = 0; y < SIZE; y++) {
                    assertEquals(VoxelType.AIR, above.getType(x, y, z), "above sea level offshore should be air");
                }
            }
        }
        assertTrue(sea > SIZE * SIZE * SIZE / 2, "the top 32 blocks offshore should be mostly sea");
    }

    @Test
    void distantSamplingAtStrideOneMatchesChunksApartFromTrees() {
        int[][] chunks = {{40, 3, 0}, {0, 4, -40}, {-56, 6, 10}, {100, 0, 3}, {31, -2, 0}};
        byte[] sample = new byte[34 * 34 * 34];
        for (int[] c : chunks) {
            VoxelData chunk = generator.generateChunk(c[0], c[1], c[2]);
            generator.sampleCoarse(c[0] * SIZE, c[1] * SIZE, c[2] * SIZE, 1, sample);
            for (int y = 0; y < SIZE; y++) {
                for (int z = 0; z < SIZE; z++) {
                    for (int x = 0; x < SIZE; x++) {
                        VoxelType near = chunk.getType(x, y, z);
                        if (near == VoxelType.WOOD || near == VoxelType.LEAVES || near == VoxelType.FINE) {
                            near = VoxelType.AIR;
                        }
                        int i = ((y + 1) * 34 + (z + 1)) * 34 + (x + 1);
                        assertEquals(near, VoxelType.byId(sample[i]),
                                "chunk " + c[0] + "," + c[1] + "," + c[2] + " at " + x + "," + y + "," + z);
                    }
                }
            }
        }
    }
}
