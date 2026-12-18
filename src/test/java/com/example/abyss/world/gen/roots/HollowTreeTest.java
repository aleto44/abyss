package com.example.abyss.world.gen.roots;

import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The dead tree the shaft runs through, and the canopy: each layer hides the next. */
class HollowTreeTest {

    private static final int SIZE = VoxelData.SIZE;
    private final ProceduralGenerator generator = new ProceduralGenerator(42L);

    private final java.util.Map<Long, byte[]> chunks = new java.util.HashMap<>();

    private VoxelType at(int x, int y, int z) {
        int cx = Math.floorDiv(x, SIZE);
        int cy = Math.floorDiv(y, SIZE);
        int cz = Math.floorDiv(z, SIZE);
        long key = ((long) cx & 0xFFFFF) << 40 | ((long) cy & 0xFFFFF) << 20 | ((long) cz & 0xFFFFF);
        byte[] blocks = chunks.computeIfAbsent(key, k -> generator.generateChunk(cx, cy, cz).getBlocks().clone());
        int lx = Math.floorMod(x, SIZE);
        int ly = Math.floorMod(y, SIZE);
        int lz = Math.floorMod(z, SIZE);
        return VoxelType.byId(blocks[(ly * SIZE + lz) * SIZE + lx]);
    }

    /** Whether something solid lies in the column at (x, z) between y0 (above) and y1. */
    private boolean blocked(int x, int z, int y0, int y1) {
        for (int y = y0; y >= y1; y--) {
            if (at(x, y, z).isSolid()) {
                return true;
            }
        }
        return false;
    }

    @Test
    void noStraightViewDownTheHollowFromOneLayerToTheNext() {
        int open = 0;
        int total = 0;
        for (int x = -80; x <= 80; x += 16) {
            for (int z = -80; z <= 80; z += 16) {
                if (x * x + z * z > 80 * 80) {
                    continue;
                }
                total++;
                // From the Cloud Floor through the stone, and from the forest's ceiling out of the trunk's end.
                if (!blocked(x, z, -4810, -5790)) {
                    open++;
                }
                if (!blocked(x, z, -5810, HollowTree.BOTTOM + 60)) {
                    open++;
                }
            }
        }
        assertEquals(0, open, "straight views down the hollow, of " + 2 * total);
    }

    @Test
    void theTrunkIsMostlyWoodRoundTheHollow() {
        float ring = HollowTree.ring(-6100);
        int wood = 0;
        int n = 72;
        for (int k = 0; k < n; k++) {
            double a = Math.PI * 2 * k / n;
            VoxelType t = at((int) Math.round(Math.cos(a) * ring), -6100, (int) Math.round(Math.sin(a) * ring));
            if (t == VoxelType.DEADWOOD || t == VoxelType.BARK || t == VoxelType.ROTWOOD || t == VoxelType.MOSS) {
                wood++;
            }
        }
        assertTrue(wood >= 0.7 * n, "wood at " + wood + " of " + n + " points round the trunk");
        assertEquals(VoxelType.AIR, at(0, -6100, 0), "the hollow inside");
    }

    @Test
    void fromTheForestYouSeeTheCanopyNotTheSea() {
        int seen = 0;
        int total = 0;
        for (int x = -1500; x <= 1500; x += 150) {
            for (int z = -1500; z <= 1500; z += 150) {
                double r = Math.hypot(x, z);
                if (r < 400 || r > 1700) {
                    continue;
                }
                total++;
                if (!blocked(x, z, -6200, com.example.abyss.world.gen.dome.DomeGenerator.SEA)) {
                    seen++;
                }
            }
        }
        assertTrue(seen <= 0.05 * total, "columns open to the sea: " + seen + " of " + total);
    }
}
