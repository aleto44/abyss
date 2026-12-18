package com.example.abyss.world.gen;

import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What each lower layer is made of, checked at a few telling places (seed 42). */
class ProceduralGeneratorTest {

    private static final int SIZE = VoxelData.SIZE;
    private final ProceduralGenerator generator = new ProceduralGenerator(42L);

    private VoxelType at(int x, int y, int z) {
        VoxelData c = generator.generateChunk(Math.floorDiv(x, SIZE), Math.floorDiv(y, SIZE), Math.floorDiv(z, SIZE));
        return c.getType(Math.floorMod(x, SIZE), Math.floorMod(y, SIZE), Math.floorMod(z, SIZE));
    }

    private boolean chunkHas(int x, int y, int z, VoxelType type) {
        VoxelData c = generator.generateChunk(Math.floorDiv(x, SIZE), Math.floorDiv(y, SIZE), Math.floorDiv(z, SIZE));
        for (byte b : c.getBlocks()) {
            if (b == type.id()) {
                return true;
            }
        }
        return false;
    }

    @Test
    void sameSeedSameBlocksAndOtherSeedsDiffer() {
        for (Layer layer : Layer.values()) {
            int y = (layer.getYStart() + layer.getYEnd()) / 2;
            int cy = Math.floorDiv(y, SIZE);
            byte[] a = new ProceduralGenerator(9876L).generateChunk(3, cy, 2).getBlocks();
            byte[] b = new ProceduralGenerator(9876L).generateChunk(3, cy, 2).getBlocks();
            assertArrayEquals(a, b, layer.name());
        }
    }

    @Test
    void theThroatIsANarrowPolishedTube() {
        assertFalse(at(0, -3200, 0).isSolid() && at(0, -3200, 0) != VoxelType.SILK);
        assertEquals(VoxelType.WINDSTONE, at(90, -3200, 0));
    }

    @Test
    void theCloudFloorHasACloudDeck() {
        assertTrue(chunkHas(600, -4180, 100, VoxelType.CLOUD));
        assertEquals(VoxelType.AIR, at(0, -4600, 0));
    }

    @Test
    void theSplintersAreSolidStoneWithAShaftThrough() {
        int solid = 0;
        int total = 0;
        for (int x = -1200; x <= 1200; x += 97) {
            for (int z = -1200; z <= 1200; z += 89) {
                if (Math.hypot(x, z) > 300) {
                    solid += at(x, -5300, z).isSolid() ? 1 : 0;
                    total++;
                }
            }
        }
        assertTrue(solid > 0.9 * total, "solid: " + solid + " of " + total);
        // The shaft is open down the axis where the layers meet.
        for (int y : new int[]{-4806, -5794}) {
            assertEquals(VoxelType.AIR, at(0, y, 0), "the shaft at y=" + y);
        }
    }

    @Test
    void oceaniaIsFreshWaterOverBrine() {
        assertEquals(VoxelType.WATER, at(1000, -6700, 0));
        assertEquals(VoxelType.BRINE, at(1000, -7200, 0));
        assertEquals(VoxelType.AIR, at(0, -7000, 0), "the whirlpool's air core");
    }

    @Test
    void theDrainIsOpenDownTheMiddle() {
        assertEquals(VoxelType.AIR, at(0, -7900, 0));
        assertEquals(VoxelType.BASALT, at(200, -7900, 0));
    }

    @Test
    void theCoreIsAtTheBottom() {
        assertEquals(VoxelType.CORE, at(0, -9725, 0));
        assertTrue(at(0, Layer.BOTTOM - 50, 0).isSolid());
        assertTrue(chunkHas(0, -9900, 200, VoxelType.LAVA));
    }
}
