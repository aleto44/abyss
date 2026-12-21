package com.example.abyss.world.power;

import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PowersTest {

    private World world;
    private WorldEdits edits;
    private Powers powers;
    private int floor;

    /** Rock below a chunk row, open air above. */
    private void make(int row, VoxelType rock) {
        floor = row * Chunk.SIZE;
        world = new World();
        edits = new WorldEdits();
        Air air = new Air(42);
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        powers = new Powers(world, air, regrowth, (x, y, z) -> false, regrowth::changed);
        for (int cx = -3; cx <= 3; cx++) {
            for (int cz = -3; cz <= 3; cz++) {
                for (int cy = -2; cy <= 1; cy++) {
                    world.putChunk(Chunk.uniform(cx, row + cy, cz, cy < 0 ? rock : VoxelType.AIR));
                }
            }
        }
    }

    private boolean down(Powers.Power power) {
        return powers.use(power, 0.5f, floor + 4, 0.5f, 0, -1, 0, floor);
    }

    private void run(float seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            powers.tick(1 / 60f);
        }
    }

    private int dug() {
        int n = 0;
        for (int x = -12; x <= 12; x++) {
            for (int z = -12; z <= 12; z++) {
                for (int y = -40; y < 0; y++) {
                    n += world.getBlock(x, floor + y, z) == VoxelType.AIR.id() ? 1 : 0;
                }
            }
        }
        return n;
    }

    @Test
    void aBlastLeavesACraterAndSomeRubble() {
        make(-10, VoxelType.STONE);
        assertTrue(down(Powers.Power.BLAST));
        int crater = dug();
        assertTrue(crater > 200 && crater < 700, "broke " + crater);
        assertTrue(powers.debris().pieces().size() > 100);
        run(20);
        assertEquals(0, powers.debris().pieces().size(), "everything came down or was gone");
        int rubble = 0;
        for (int x = -60; x <= 60; x++) {
            for (int z = -60; z <= 60; z++) {
                for (int y = -12; y < 12; y++) {
                    rubble += world.getBlock(x, floor + y, z) == VoxelType.RUBBLE.id() ? 1 : 0;
                }
            }
        }
        assertTrue(rubble > 20 && rubble < crater / 2, "rubble " + rubble + " of " + crater);
    }

    @Test
    void harderRockStandsUpBetter() {
        make(-10, VoxelType.DIRT);
        down(Powers.Power.BLAST);
        int soft = dug();
        make(-10, VoxelType.OBSIDIAN);
        down(Powers.Power.BLAST);
        assertTrue(dug() * 4 < soft, dug() + " against " + soft);
        make(-10, VoxelType.CORE);
        assertFalse(down(Powers.Power.BLAST));
        assertEquals(0, dug());
    }

    @Test
    void rubbleHangsInTheHangingGardensAndDriftsBack() {
        make(-66, VoxelType.STONE); // gravity is thinnest in the hall
        down(Powers.Power.BLAST);
        run(4);
        long hanging = powers.debris().pieces().stream().filter(p -> p.kind == Debris.Kind.RUBBLE && p.y > floor).count();
        assertTrue(hanging > 20, "hanging " + hanging);
        int open = dug();
        run(16);
        assertEquals(0, powers.debris().pieces().size(), "all of it at rest again");
        assertTrue(open - dug() > 20, "back in the crater: " + (open - dug()));
    }

    @Test
    void aCutIsAStraightCleanTunnel() {
        make(-10, VoxelType.STONE);
        down(Powers.Power.CUT);
        run(3);
        for (int y = 1; y <= 25; y++) {
            assertEquals(VoxelType.AIR.id(), world.getBlock(0, floor - y, 0));
            assertEquals(VoxelType.STONE.id(), world.getBlock(3, floor - y, 0));
        }
        assertEquals(VoxelType.STONE.id(), world.getBlock(0, floor - 35, 0));
    }

    @Test
    void dissolvingSpreadsFromTheTouch() {
        make(-10, VoxelType.STONE);
        down(Powers.Power.DISSOLVE);
        assertEquals(0, dug());
        run(1);
        int early = dug();
        run(5);
        assertTrue(early > 0 && early < dug(), early + " then " + dug());
    }

    @Test
    void aBoulderIsMovedAndNothingOfItIsLost() {
        make(-10, VoxelType.STONE);
        assertTrue(down(Powers.Power.LIFT));
        int torn = dug();
        assertEquals(torn, powers.carried().size());
        powers.hold(20.5f, floor + 12.5f, 0.5f, 1, 0, 0);
        assertTrue(down(Powers.Power.LIFT));
        assertTrue(powers.carried().isEmpty());
        assertEquals(VoxelType.STONE.id(), world.getBlock(27, floor + 12, 0));
        assertEquals(2 * torn, edits.size(), "each block gone from one place and in another");
    }

    @Test
    void aBoulderPutBackLeavesNoTrace() {
        make(-10, VoxelType.STONE);
        down(Powers.Power.LIFT);
        powers.putBack();
        assertEquals(0, dug());
        assertEquals(0, edits.size());
    }

    @Test
    void aRootBridgeReachesTheFeet() {
        make(-10, VoxelType.STONE);
        for (int y = 0; y < 20; y++) {
            for (int z = -5; z <= 5; z++) {
                world.setBlock(30, floor + y, z, VoxelType.STONE);
            }
        }
        // From a ledge 10 up, towards the wall 30 away.
        assertTrue(powers.use(Powers.Power.GROW, 0.5f, floor + 11.6f, 0.5f, 1, 0, 0, floor + 10));
        run(4);
        for (int x = 1; x < 30; x++) {
            boolean root = false;
            for (int y = 4; y < 14; y++) {
                root |= world.getBlock(x, floor + y, 0) == VoxelType.BARK.id();
            }
            assertTrue(root, "gap at " + x);
        }
        assertEquals(VoxelType.BARK.id(), world.getBlock(0, floor + 9, 0), "under the feet");
    }
}
