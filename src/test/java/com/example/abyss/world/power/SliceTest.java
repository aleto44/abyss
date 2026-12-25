package com.example.abyss.world.power;

import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A blade that nothing stops, and what it does to the world: thin slits, and whatever hangs on nothing after it comes down. */
class SliceTest {

    private static final int FLOOR = -320;

    private World world;
    private Powers powers;

    @BeforeEach
    void make() {
        world = new World();
        WorldEdits edits = new WorldEdits();
        Air air = new Air(42);
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        powers = new Powers(world, air, regrowth, (x, y, z) -> false, regrowth::changed);
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                for (int cy = -1; cy <= 1; cy++) {
                    world.putChunk(Chunk.uniform(cx, FLOOR / 32 + cy, cz, cy < 0 ? VoxelType.STONE : VoxelType.AIR));
                }
            }
        }
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, VoxelType type) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    world.setBlock(x, FLOOR + y, z, type);
                }
            }
        }
    }

    private int count(int y0, int y1, VoxelType type) {
        int n = 0;
        for (int x = -40; x < 40; x++) {
            for (int z = -40; z < 40; z++) {
                for (int y = y0; y <= y1; y++) {
                    for (int s = 0; s < 64; s++) {
                        n += world.getCube(x, FLOOR + y, z, s) == type.id() ? 1 : 0;
                    }
                }
            }
        }
        return n;
    }

    /** From the side, level, at a height over the ground: along +x, from their right to their left. */
    private Slice.Done level(double x, double up, double z, double reach) {
        return powers.slice().fan(x, FLOOR + up, z, new float[]{1, 0, 0}, new float[]{0, 0, -1}, -1, 1, 0.4, reach, new float[]{1, 0});
    }

    private void run(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            powers.tick(1 / 60f);
        }
    }

    @Test
    void aWallKeepsAThinSlitAndStands() {
        fill(1, 0, -10, 3, 6, 10, VoxelType.STONE);
        int before = count(0, 8, VoxelType.STONE);
        Slice.Done done = level(0, 1.6, 0.5, 2.5);
        assertTrue(done.any());
        assertEquals(VoxelType.STONE, done.of());
        assertTrue(done.freed().isEmpty(), "it holds at both ends");
        assertEquals(before - done.cubes(), count(0, 8, VoxelType.STONE));
        // One cube thick, and not a tunnel.
        for (int y = 0; y < 24; y++) {
            int cube = world.getCube(1, FLOOR + y / 4, 0, 1 + 4 + y % 4 * 16);
            assertEquals(y == 6 ? VoxelType.AIR.id() : VoxelType.STONE.id(), cube, "at " + y / 4.0);
        }
    }

    @Test
    void aTreeGoesOverTheWayItWasPushedAndLiesThere() {
        fill(1, 0, 0, 1, 11, 0, VoxelType.BARK);
        fill(-1, 9, -2, 3, 12, 2, VoxelType.LEAVES);
        fill(1, 0, 0, 1, 11, 0, VoxelType.BARK);
        int before = count(0, 14, VoxelType.BARK);
        Slice.Done done = level(-0.5, 1.1, 0.5, 2.6);
        assertEquals(1, done.freed().size());
        assertTrue(powers.fell().getFirst().seen().size() > 20);
        assertEquals(0, count(2, 14, VoxelType.BARK) + count(3, 14, VoxelType.LEAVES), "all of it is in the air now");
        run(8);
        assertTrue(powers.fell().isEmpty(), "it lies by now");
        int stump = count(0, 1, VoxelType.BARK);
        assertTrue(count(3, 14, VoxelType.BARK) < 40, "none of it stands any more");
        assertTrue(stump > before * 0.7, stump + " of " + before + " are there still, lying");
        int ahead = 0;
        for (int x = 4; x < 14; x++) {
            for (int s = 0; s < 64; s++) {
                ahead += world.getCube(x, FLOOR, 0, s) == VoxelType.BARK.id() ? 1 : 0;
            }
        }
        assertTrue(ahead > 200, "it lies ahead of whoever cut it: " + ahead);
    }

    @Test
    void whatIsSquatStaysWhereItIs() {
        fill(1, 0, -1, 3, 2, 1, VoxelType.STONE);
        Slice.Done done = level(-0.6, 1.1, 0.5, 6);
        assertTrue(done.any());
        assertTrue(done.freed().isEmpty(), "a boulder cut through the middle lies on its own lower half");
    }

    @Test
    void whatHangsFalls() {
        fill(2, 8, 0, 2, 8, 0, VoxelType.STONE);
        fill(2, 6, 0, 2, 7, 0, VoxelType.STONE);
        fill(-3, 9, -3, 5, 9, 3, VoxelType.STONE);
        fill(-3, 0, 3, -3, 8, 3, VoxelType.STONE); // what the roof stands on
        Slice.Done done = powers.slice().fan(0, FLOOR + 8.4, 0.5, new float[]{1, 0, 0}, new float[]{0, 0, -1}, -1, 1, 0.4, 4, new float[]{1, 0});
        assertEquals(1, done.freed().size());
        run(5);
        assertEquals(0, count(6, 7, VoxelType.STONE) - 2 * 64, "only the pillar is up there still");
        int below = count(0, 2, VoxelType.STONE) + count(0, 2, VoxelType.RUBBLE) - 3 * 64;
        assertTrue(below > 50, "it lies below: " + below);
    }

    @Test
    void theCoreHolds() {
        fill(1, 0, -3, 3, 4, 3, VoxelType.CORE);
        assertFalse(level(0, 1.6, 0.5, 2.5).any());
    }
}
