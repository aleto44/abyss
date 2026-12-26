package com.example.abyss.world.gen.dome;

import com.example.abyss.item.Finds;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import com.example.abyss.world.water.OceaniaSea;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** What lies on the bed of Oceania's sea, and the islands that stand up from it, on the terrain as it is made. */
class SeaBedTest {

    private static final long SEED = 42;

    private final ProceduralGenerator generator = new ProceduralGenerator(SEED);
    private final Map<Long, byte[]> chunks = new HashMap<>();

    private int block(double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        byte[] b = chunks.computeIfAbsent((long) (bx >> 5) << 42 ^ (long) (by >> 5 & 0x1FFFFF) << 21 ^ bz >> 5 & 0x1FFFFF, k -> {
            VoxelData data = new VoxelData();
            generator.generateInto(data, bx >> 5, by >> 5, bz >> 5);
            return data.getBlocks().clone();
        });
        return b[(by & 31) << 10 | (bz & 31) << 5 | bx & 31] & 0xFF;
    }

    @Test
    void islandsAreFewAndStandOverTheSeaAtLowTideOnly() {
        for (long seed = 1; seed <= 30; seed++) {
            List<Islands.Island> all = Islands.of(DomeGenerator.raftSeed(seed));
            assertTrue(all.size() >= 9 && all.size() <= 15, seed + " has " + all.size());
            for (Islands.Island i : all) {
                assertTrue(i.top() + 2 < DomeGenerator.SEA + OceaniaSea.TIDE, "never seen at high tide");
                assertTrue(i.top() > DomeGenerator.SEA - OceaniaSea.TIDE, "dry at low tide");
            }
        }
    }

    @Test
    void anIslandIsGroundOnATrunkThatStandsOnTheBed() {
        for (Islands.Island i : Islands.of(DomeGenerator.raftSeed(SEED)).subList(0, 3)) {
            int solid = 0;
            for (int k = 0; k < 40; k++) {
                double a = k * 2.4;
                double r = i.radius() * 0.5 * Math.sqrt(k / 40.0);
                solid += VoxelType.isSolid(block(i.x() + Math.cos(a) * r, i.top() - 5, i.z() + Math.sin(a) * r)) ? 1 : 0;
            }
            assertTrue(solid > 28, "ground: " + solid + " of 40");
            for (double t = 0.1; t < 0.95; t += 0.1) {
                double y = i.top() - 10 + (DomeGenerator.BOTTOM + 30 - i.top()) * t;
                boolean wood = false;
                for (int dx = -48; dx <= 48 && !wood; dx += 6) {
                    for (int dz = -48; dz <= 48 && !wood; dz += 6) {
                        wood = VoxelType.isSolid(block(i.x() + i.leanX() * t + dx, y, i.z() + i.leanZ() * t + dz));
                    }
                }
                assertTrue(wood, "its trunk goes on down at " + y);
            }
        }
    }

    @Test
    void nothingOfAnyIslandShowsAtHighTide() {
        double high = DomeGenerator.SEA + OceaniaSea.TIDE - 1.5; // under the waves' troughs as well
        StringBuilder over = new StringBuilder();
        for (Islands.Island i : Islands.of(DomeGenerator.raftSeed(SEED))) {
            int reach = (int) (i.radius() * 2.2f) + 4;
            double most = Double.NEGATIVE_INFINITY;
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    for (double y = high; y < high + 24; y++) {
                        if (VoxelType.isSolid(block(i.x() + dx, y, i.z() + dz))) {
                            most = Math.max(most, y - high + 1);
                        }
                    }
                }
            }
            if (most > 0) {
                over.append(String.format("%.0f, %.0f: %.0f too high%n", i.x(), i.z(), most));
            }
        }
        assertEquals("", over.toString());
    }

    @Test
    void whatIsCaughtInTheRootsLiesOnThem() {
        List<float[]> all = Islands.caught(SEED);
        assertFalse(all.isEmpty());
        Finds finds = new Finds(SEED);
        for (float[] c : all) {
            Finds.Find f = finds.nearest(c[0], c[1], c[2], 0, g -> Math.abs(g.x() - c[0]) < 0.1 && Math.abs(g.z() - c[2]) < 0.1);
            assertNotNull(f, "there is something");
            assertTrue(f.kind().artifact());
            assertTrue(VoxelType.isSolid(block(f.x(), f.y() - 1, f.z())), "it lies on something");
            assertFalse(VoxelType.isSolid(block(f.x(), f.y(), f.z())), "and not in it");
        }
        finds.close();
    }

    @Test
    void oneCanSwimIntoTheMotherTreesCrown() {
        float[] c = new DomeGenerator(SEED).crownEnd();
        double cx = Math.cos(c[3]);
        double cz = Math.sin(c[3]);
        for (int s = -60; s < 420; s += 6) {
            assertFalse(VoxelType.isSolid(block(c[0] + cx * s, c[1], c[2] + cz * s)), "open at " + s);
        }
        int wall = 0;
        for (int k = 0; k < 24; k++) {
            double a = Math.PI * (k / 23.0 - 0.5); // the upper half of it
            for (int r = 120; r < 210; r += 6) {
                double side = Math.sin(a) * r + 26 * Math.sin(300 / 170.0);
                if (VoxelType.isSolid(block(c[0] + cx * 300 - cz * side, c[1] - 6 + Math.cos(a) * r, c[2] + cz * 300 + cx * side))) {
                    wall++;
                    break;
                }
            }
        }
        assertTrue(wall > 15 && wall < 24, "walls round it with holes in them: " + wall + " of 24");
    }
}
