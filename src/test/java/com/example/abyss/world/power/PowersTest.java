package com.example.abyss.world.power;

import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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

    /** The bang first and once, where it is; then each piece as it hits, on the ground and not in the air, and no more than ears can follow. */
    @Test
    void aBlastAndItsRubbleAreHeardWhereAndWhenTheyHappen() {
        make(-10, VoxelType.STONE);
        List<Crash.What> told = new ArrayList<>();
        List<Integer> lands = new ArrayList<>();
        int[] tick = new int[1];
        powers.setCrash((what, type, x, y, z, big) -> {
            told.add(what);
            assertTrue(big > 0 && big <= 1, what + " " + big);
            if (what == Crash.What.BLAST) {
                assertTrue(Math.hypot(x - 0.5, z - 0.5) < 2 && Math.abs(y - floor) < 3);
            } else if (what == Crash.What.LANDS) {
                lands.add(tick[0]);
                assertTrue(y < floor + 3, "it lands in the air, " + (y - floor) + " up");
            }
        });
        assertTrue(down(Powers.Power.BLAST));
        assertEquals(List.of(Crash.What.BLAST), told);
        for (; tick[0] < 60 * 20; tick[0]++) {
            powers.tick(1 / 60f);
        }
        assertEquals(1, told.stream().filter(w -> w == Crash.What.BLAST).count());
        assertTrue(lands.size() > 10 && told.contains(Crash.What.PATTERS), told::toString);
        assertTrue(lands.getFirst() > 3, "nothing comes down as it goes up");
        for (int i = 25; i < lands.size(); i++) {
            assertTrue(lands.get(i) - lands.get(i - 25) >= 55, "over 25 a second");
        }
        int over = lands.getLast();
        assertTrue(over < 60 * 15, "still coming down after " + over / 60 + " s");
    }

    @Test
    void theOtherPowersAreHeardToo() {
        make(-10, VoxelType.STONE);
        List<Crash.What> told = new ArrayList<>();
        powers.setCrash((what, type, x, y, z, big) -> told.add(what));
        assertTrue(down(Powers.Power.CUT));
        assertEquals(Crash.What.SPLITS, told.getFirst());
        make(-10, VoxelType.STONE);
        powers.setCrash((what, type, x, y, z, big) -> told.add(what));
        told.clear();
        assertTrue(down(Powers.Power.DISSOLVE));
        assertEquals(Crash.What.CRUMBLES, told.getFirst());
        make(-10, VoxelType.STONE);
        powers.setCrash((what, type, x, y, z, big) -> told.add(what));
        told.clear();
        assertTrue(down(Powers.Power.LIFT));
        assertEquals(Crash.What.TEARS, told.getFirst());
        powers.hold(8.5f, floor + 3, 0.5f, 0, 0, 1);
        assertTrue(powers.use(Powers.Power.LIFT, 8.5f, floor + 3, 0.5f, 0, 0, 1, floor));
        assertTrue(told.contains(Crash.What.SET_DOWN), told::toString);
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

    /** At the Gardens' top and foot too, where gravity is only half gone: it gets back to its place, and doesn't hang for good a little under it. */
    @Test
    void rubbleDriftsBackWhereverInTheGardensItHangs() {
        int tried = 0;
        for (int row = Math.floorDiv(Layer.HANGING_GARDENS.getYEnd(), Chunk.SIZE) + 2; row < Math.floorDiv(Layer.HANGING_GARDENS.getYStart(), Chunk.SIZE); row++) {
            if (Debris.weight(row * Chunk.SIZE + 4) >= 0.4f) {
                continue;
            }
            make(row, VoxelType.STONE);
            powers.debris().add(Debris.Kind.RUBBLE, VoxelType.STONE, 0.5, floor + 12.5, 0.5, 1, 2, 0);
            run(20);
            assertEquals(List.of(), powers.falling(), "still in the air at " + floor);
            assertEquals(1, edits.size(), "gone at " + floor);
            // Where gravity is stronger it may be down on the rock before it sets out, and stay there.
            int home = world.getBlock(0, floor + 12, 0);
            boolean lies = false;
            for (int x = -12; x <= 12; x++) {
                for (int z = -12; z <= 12; z++) {
                    lies |= world.getBlock(x, floor, z) == VoxelType.RUBBLE.id();
                }
            }
            assertTrue(home == VoxelType.RUBBLE.id() || lies, "neither at its place nor on the rock at " + floor);
            tried++;
        }
        assertTrue(tried > 10, "only " + tried);
    }

    /** Between strands taller than a block there is nowhere to lie: it slips out beside them, or lies on top where they stand close. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void rubbleDoesNotBounceForeverAmongTallStrands(boolean everywhere) {
        make(-10, VoxelType.STONE);
        byte[] strand = new byte[FineBlocks.CUBES];
        for (int y = 0; y < FineBlocks.N; y++) {
            strand[FineBlocks.sub(0, y, 0)] = VoxelType.VINE.id();
        }
        for (int x = -12; x <= 12; x++) {
            for (int z = -12; z <= 12; z++) {
                for (int y = 0; y < 2; y++) {
                    if (everywhere || Math.floorMod(x + z, 2) == 0) {
                        world.change(x, floor + y, z, VoxelType.FINE, strand.clone(), WorldEdits.BY_HAND, 0);
                    }
                }
            }
        }
        int before = edits.size();
        for (int i = 0; i < 9; i++) {
            powers.debris().add(Debris.Kind.RUBBLE, VoxelType.STONE, i % 3 * 6 - 5.5, floor + 6.5, i / 3 * 6 - 5.5, 0, 0, 0);
        }
        run(8);
        assertEquals(List.of(), powers.falling(), "still moving after 8 s");
        assertEquals(before + 9, edits.size(), "every piece is a block");
    }

    /** A slab, a step or a paved street takes up its block without filling it: rubble comes to rest on top, at once, and doesn't wander about on it or vanish. */
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4})
    void rubbleComesToRestOnWhatIsBuiltOfSmallCubes(int quarters) {
        make(-10, VoxelType.STONE);
        byte[] slab = new byte[FineBlocks.CUBES];
        Arrays.fill(slab, 0, quarters * FineBlocks.N * FineBlocks.N, VoxelType.PLANK.id());
        for (int x = -12; x <= 12; x++) {
            for (int z = -12; z <= 12; z++) {
                world.change(x, floor, z, VoxelType.FINE, slab.clone(), WorldEdits.BY_HAND, 0);
            }
        }
        int before = edits.size();
        for (int i = 0; i < 9; i++) {
            powers.debris().add(Debris.Kind.RUBBLE, VoxelType.STONE, i % 3 * 5 - 4.5, floor + 6.5, i / 3 * 5 - 4.5, 0, 0, 0);
        }
        run(5);
        assertEquals(List.of(), powers.falling(), "still moving after 5 s");
        assertEquals(before + 9, edits.size(), "every piece is a block");
        for (int i = 0; i < 9; i++) {
            assertEquals(VoxelType.RUBBLE.id(), world.getBlock(i % 3 * 5 - 5, floor + 1, i / 3 * 5 - 5), "right on the slab it fell on");
        }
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
