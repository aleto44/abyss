package com.example.abyss.world.gen.roots;

import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.GeneratedBlocks;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The dead tree the shaft runs through, what grows in it, and the canopy that hides the sea. */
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
    void shelvesReachOutFromTheWallButTheMiddleStaysOpen() {
        for (long seed : new long[]{42, 7, 431529176L}) {
            List<HollowTree.Shelf> shelves = new HollowTree(seed).shelves();
            int far = 0;
            for (HollowTree.Shelf s : shelves) {
                float hr = HollowTree.hollowRadius(s.y());
                double foot = Math.hypot(s.x() - HollowTree.wanderX(s.y()), s.z() - HollowTree.wanderZ(s.y()));
                assertTrue(foot - 1.12 * s.reach() > 0.45 * hr, "a shelf reaches " + s.reach() + " out at y=" + s.y() + ", seed " + seed);
                far += s.reach() > 20 ? 1 : 0;
            }
            assertTrue(far > 50 && shelves.size() > 2 * far, far + " large of " + shelves.size() + " shelves, seed " + seed);
        }
    }

    @Test
    void shelvesAreWhereTheyAreSaidToBe() {
        // Shelters and abandoned places go by the shape alone.
        HollowTree tree = new HollowTree(42L);
        int right = 0;
        int all = 0;
        for (HollowTree.Shelf s : tree.shelves()) {
            if (s.reach() < 15) {
                continue;
            }
            float out = 0.6f * s.reach();
            float x = (float) (s.x() + Math.cos(s.out()) * out);
            float z = (float) (s.z() + Math.sin(s.out()) * out);
            float top = s.top(out, 0) + 1f;
            all++;
            // Its rings and lobes raise and lower it a little.
            right += tree.cube(x, top - 0.4f, z, 1) != VoxelType.AIR || tree.cube(x, top - 0.9f, z, 1) != VoxelType.AIR ? 1 : 0;
        }
        assertEquals(all, right, "shelves with a floor where their shape has it");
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
    void theFungusGrowsInColoniesOnTheWood() {
        // Patches of the wall, 24 blocks high and as wide, all round and all the way down: how many blocks of each have fungus in them.
        HollowTree tree = new HollowTree(42L);
        List<Integer> patches = new ArrayList<>();
        for (int y0 = RootedForest.SUMMIT - 100; y0 > HollowTree.BOTTOM + 160; y0 -= 150) {
            for (int k = 0; k < 24; k++) {
                double mid = Math.PI * 2 * k / 24;
                int n = 0;
                for (int y = y0; y > y0 - 24; y -= 2) {
                    float hr = HollowTree.hollowRadius(y);
                    for (int s = -12; s < 12; s++) {
                        double a = mid + s / hr;
                        float dx = (float) Math.cos(a);
                        float dz = (float) Math.sin(a);
                        float in = tree.inner(y, dx, dz);
                        for (float out = 1; out < 4; out++) {
                            int x = (int) Math.floor(dx * (in - out)) + Math.round(HollowTree.wanderX(y));
                            int z = (int) Math.floor(dz * (in - out)) + Math.round(HollowTree.wanderZ(y));
                            float r = (float) Math.hypot(x, z);
                            if (tree.block(x, y, z, r, x / r, z / r, 1) == VoxelType.FINE && filled(tree, x, y, z)) {
                                n++;
                            }
                        }
                    }
                }
                patches.add(n);
            }
        }
        // Bare stretches, thick colonies, and what is between.
        long bare = patches.stream().filter(n -> n < 6).count();
        long thick = patches.stream().filter(n -> n > 60).count();
        String all = bare + " bare and " + thick + " thick of " + patches.size();
        assertTrue(bare > 0.2 * patches.size() && thick > 0.08 * patches.size() && thick < 0.6 * patches.size(), all);
    }

    private static boolean filled(HollowTree tree, int x, int y, int z) {
        for (int k = 0; k < 64; k++) {
            if (tree.cube(x + 0.125f + 0.25f * (k & 3), y + 0.125f + 0.25f * (k >> 2 & 3), z + 0.125f + 0.25f * (k >> 4), 1) != VoxelType.AIR) {
                return true;
            }
        }
        return false;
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
