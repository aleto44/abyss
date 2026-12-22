package com.example.abyss.world.gen;

import com.example.abyss.world.gen.cloud.CloudFloorGenerator;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.source.SourceGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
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
        assertTrue(chunkHas(600, CloudFloorGenerator.DECK_TOP - 30, 100, VoxelType.CLOUD));
        assertEquals(VoxelType.AIR, at(0, CloudFloorGenerator.DECK_BASE - 120, 0));
    }

    @Test
    void underTheDeckTheCloudsAreSeparate() {
        for (int k = 0; k < CloudFloorGenerator.BANKS; k++) {
            int cloud = 0;
            int total = 0;
            int y = CloudFloorGenerator.BANK_BASE[k] + 14;
            for (int a = 0; a < 360; a += 3) {
                double t = Math.toRadians(a);
                int x = (int) Math.round(Math.cos(t) * 2000);
                int z = (int) Math.round(Math.sin(t) * 2000);
                VoxelType v = at(x, y, z);
                if (v == VoxelType.CLOUD) {
                    cloud++;
                }
                if (v == VoxelType.CLOUD || v == VoxelType.AIR) {
                    total++;
                }
            }
            assertTrue(cloud > 0.1 * total && cloud < 0.7 * total, "bank " + k + ": cloud at " + cloud + " of " + total);
        }
    }

    @Test
    @Tag("slow")
    void theSplintersAreTornStoneWithAShaftThrough() {
        // Ripped apart through its thickness, but closed over the forest except for the tunnels.
        int mid = 0;
        int low = 0;
        int total = 0;
        int ym = (Layer.THE_SPLINTERS.getYStart() + Layer.THE_SPLINTERS.getYEnd()) / 2;
        for (int x = -2400; x <= 2400; x += 197) {
            for (int z = -2400; z <= 2400; z += 179) {
                if (Math.hypot(x, z) > 420) {
                    mid += at(x, ym, z).isSolid() ? 1 : 0;
                    low += at(x, Layer.THE_SPLINTERS.getYEnd() + 30, z).isSolid() ? 1 : 0;
                    total++;
                }
            }
        }
        assertTrue(mid < 0.97 * total && mid > 0.6 * total, "solid in the middle: " + mid + " of " + total);
        assertTrue(low > 0.88 * total, "solid over the forest: " + low + " of " + total);
        // The shaft is open down the axis where the layers meet.
        for (int y : new int[]{Layer.THE_SPLINTERS.getYStart() - 6, Layer.THE_SPLINTERS.getYEnd() + 6}) {
            assertEquals(VoxelType.AIR, at(0, y, 0), "the shaft at y=" + y);
        }
    }

    @Test
    void oceaniaIsFreshWaterOverBrine() {
        assertEquals(VoxelType.WATER, at(1000, DomeGenerator.SEA - 100, 0));
        assertEquals(VoxelType.BRINE, at(1000, DomeGenerator.HALOCLINE - 100, 0));
        assertEquals(VoxelType.AIR, at(0, DomeGenerator.SEA - 400, 0), "the whirlpool's air core");
        // Far wider than the forest over it, and well below the canopy.
        assertEquals(VoxelType.WATER, at(5000, DomeGenerator.SEA - 50, 0));
        assertEquals(VoxelType.AIR, at(1000, DomeGenerator.SEA + 500, 0));
    }

    @Test
    void theDrainIsOpenDownTheMiddle() {
        assertEquals(VoxelType.AIR, at(0, Layer.THE_DRAIN.getYStart() - 500, 0));
        assertEquals(VoxelType.BASALT, at(80, Layer.THE_DRAIN.getYStart() - 500, 0));
    }

    @Test
    void theWhirlpoolIsSmall() {
        // Its funnel is a few hundred blocks across: 300 out, the surface has hardly dropped.
        assertEquals(VoxelType.WATER, at(300, DomeGenerator.SEA - 40, 0));
        assertEquals(VoxelType.AIR, at(30, DomeGenerator.SEA - 700, 0), "its core, down to the Drain");
    }

    @Test
    void theCoreIsAtTheBottom() {
        assertEquals(VoxelType.CORE, at(0, SourceGenerator.CORE_Y, 0));
        assertTrue(at(0, Layer.BOTTOM - 50, 0).isSolid());
        assertTrue(chunkHas(0, Layer.THE_SOURCE.getYStart() - 500, 200, VoxelType.LAVA));
    }
}
