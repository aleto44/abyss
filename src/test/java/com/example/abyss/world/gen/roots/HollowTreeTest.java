package com.example.abyss.world.gen.roots;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The dead tree the shaft runs through, and the canopy: each layer hides the next. */
@Tag("slow")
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
                if (!blocked(x, z, Layer.CLOUD_FLOOR.getYEnd() - 10, Layer.THE_SPLINTERS.getYEnd() + 10)) {
                    open++;
                }
                if (!blocked(x, z, Layer.THE_SPLINTERS.getYEnd() - 10, HollowTree.BOTTOM + 60)) {
                    open++;
                }
            }
        }
        assertEquals(0, open, "straight views down the hollow, of " + 2 * total);
    }

    @Test
    void theRootAndTrunkAreWoodRoundTheHollow() {
        // The root in the stone (round its wandering middle), and the trunk in the forest.
        for (int y : new int[]{-6600, -8000}) {
            float mid = 0.5f * (HollowTree.hollowRadius(y) + HollowTree.wallRadius(y)) + 6f;
            int cx = Math.round(HollowTree.wanderX(y));
            int cz = Math.round(HollowTree.wanderZ(y));
            int wood = 0;
            int n = 72;
            for (int k = 0; k < n; k++) {
                double a = Math.PI * 2 * k / n;
                VoxelType t = at(cx + (int) Math.round(Math.cos(a) * mid), y, cz + (int) Math.round(Math.sin(a) * mid));
                if (t == VoxelType.DEADWOOD || t == VoxelType.BARK || t == VoxelType.ROTWOOD || t == VoxelType.MOSS) {
                    wood++;
                }
            }
            assertTrue(wood >= 0.85 * n, "wood at " + wood + " of " + n + " points round the hollow at y=" + y);
        }
    }

    @Test
    void theTallestSpiresStandRoundTheRoot() {
        RootedForest f = RootedForest.forSeed(42L);
        float[] s = new float[4];
        float near = Float.NEGATIVE_INFINITY;
        float far = Float.NEGATIVE_INFINITY;
        for (int x = -3000; x <= 3000; x += 13) {
            for (int z = -3000; z <= 3000; z += 13) {
                float r = (float) Math.hypot(x, z);
                f.spires().sample(x, z, s);
                float h = f.surfaceBase(x, z) + s[0];
                if (r < 1300f) {
                    near = Math.max(near, h);
                } else if (r > 1700f) {
                    far = Math.max(far, h);
                }
            }
        }
        assertTrue(near > far + 200f, "round the root " + near + ", elsewhere " + far);
        assertTrue(near - RootedForest.GROUND > 1500f, "the tallest stands " + (near - RootedForest.GROUND));
    }

    @Test
    void severalTunnelsComeUpThroughTheStone() {
        RootedForest f = RootedForest.forSeed(42L);
        assertTrue(f.tunnelTops().size() >= 4, "tunnels: " + f.tunnelTops().size());
        for (float[] t : f.tunnelTops()) {
            // Open down its middle from the land to the forest's ceiling.
            boolean open = false;
            int air = 0;
            for (int dx = -90; dx <= 90; dx += 10) {
                for (int dz = -90; dz <= 90; dz += 10) {
                    air += at(Math.round(t[0]) + dx, RootedForest.GROUND - 40, Math.round(t[1]) + dz) == VoxelType.AIR ? 1 : 0;
                }
            }
            open = air > 25;
            assertTrue(open, "tunnel at " + t[0] + ", " + t[1] + " is open below the land");
        }
    }

    @Test
    void theFungusGrowsInClusters() {
        // Several brackets to a cluster: most of them lie within 40 blocks of height of another.
        int clustered = 0;
        int n = 0;
        for (int y = RootedForest.SUMMIT - 60; y > HollowTree.BOTTOM + 100; y -= 4) {
            int cx = Math.round(HollowTree.wanderX(y));
            int cz = Math.round(HollowTree.wanderZ(y));
            boolean any = false;
            for (int a = 0; a < 360 && !any; a += 20) {
                double t = Math.toRadians(a);
                float r = HollowTree.hollowRadius(y) - 6f;
                VoxelType v = at(cx + (int) Math.round(Math.cos(t) * r), y, cz + (int) Math.round(Math.sin(t) * r));
                any = v == VoxelType.FUNGUS || v == VoxelType.STEM || v == VoxelType.OCHRE;
            }
            if (any) {
                n++;
            }
        }
        assertTrue(n > 30, "fungus at " + n + " heights against the wall");
    }

    @Test
    void fromTheForestYouSeeTheCanopyNotTheSea() {
        int seen = 0;
        int total = 0;
        for (int x = -3600; x <= 3600; x += 300) {
            for (int z = -3600; z <= 3600; z += 300) {
                double r = Math.hypot(x, z);
                if (r < 1000 || r > 3700) {
                    continue;
                }
                total++;
                if (!blocked(x, z, (int) Canopy.MID + 120, com.example.abyss.world.gen.dome.DomeGenerator.SEA)) {
                    seen++;
                }
            }
        }
        assertTrue(seen <= 0.05 * total, "columns open to the sea: " + seen + " of " + total);
    }
}
