package com.example.abyss.world.gen.roots;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.GeneratedBlocks;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The dead tree the shaft runs through, and the canopy: each layer hides the next. */
@Tag("slow")
class HollowTreeTest {

    private final GeneratedBlocks world = new GeneratedBlocks(42L);

    private VoxelType at(int x, int y, int z) {
        return world.at(x, y, z);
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
        int heights = (RootedForest.SUMMIT - 60 - (HollowTree.BOTTOM + 100) + 3) / 4;
        long n = IntStream.range(0, heights).parallel().filter(k -> {
            int y = RootedForest.SUMMIT - 60 - 4 * k;
            int cx = Math.round(HollowTree.wanderX(y));
            int cz = Math.round(HollowTree.wanderZ(y));
            boolean any = false;
            for (int a = 0; a < 360 && !any; a += 20) {
                double t = Math.toRadians(a);
                float r = HollowTree.hollowRadius(y) - 6f;
                VoxelType v = at(cx + (int) Math.round(Math.cos(t) * r), y, cz + (int) Math.round(Math.sin(t) * r));
                any = v == VoxelType.FUNGUS || v == VoxelType.STEM || v == VoxelType.OCHRE;
            }
            return any;
        }).count();
        assertTrue(n > 30, "fungus at " + n + " heights against the wall");
    }

    @Test
    void fromTheForestYouSeeTheCanopyNotTheSea() {
        List<int[]> columns = new ArrayList<>();
        for (int x = -3600; x <= 3600; x += 300) {
            for (int z = -3600; z <= 3600; z += 300) {
                double r = Math.hypot(x, z);
                if (r >= 1000 && r <= 3700) {
                    columns.add(new int[]{x, z});
                }
            }
        }
        int total = columns.size();
        long seen = columns.parallelStream().filter(c -> !blocked(c[0], c[1], (int) Canopy.MID + 120, DomeGenerator.SEA)).count();
        assertTrue(seen <= 0.05 * total, "columns open to the sea: " + seen + " of " + total);
    }
}
