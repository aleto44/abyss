package com.example.abyss.world.edit;

import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegrowthTest {

    /** In The Edge; the floor of open air is the top of chunk row -11. */
    private static final int EDGE = -10;
    private static final int THROAT = -100;
    private static final int CLOUD = -160;
    private static final int HANGING_FOREST = -240;
    private static final int SOURCE = -395;

    private double now;
    private int row;
    private World world;
    private WorldEdits edits = new WorldEdits();
    private Regrowth regrowth;

    /** Rock below the row, open air from it up. */
    private void make(int row, VoxelType rock) {
        this.row = row;
        world = new World();
        world.keepEdits(edits, () -> now);
        regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        world.setLoadListener(regrowth::chunkLoaded);
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                for (int cy = -2; cy <= 1; cy++) {
                    world.putChunk(Chunk.uniform(cx, row + cy, cz, cy < 0 ? rock : VoxelType.AIR));
                }
            }
        }
    }

    private int floor() {
        return row * Chunk.SIZE;
    }

    private void set(int x, int y, int z, VoxelType type) {
        assertTrue(world.setBlock(x, y, z, type));
        regrowth.changed(x, y, z);
    }

    private void pit(int depth) {
        for (int y = 1; y <= depth; y++) {
            for (int x = 4; x < 7; x++) {
                for (int z = 4; z < 7; z++) {
                    set(x, floor() - y, z, VoxelType.AIR);
                }
            }
        }
    }

    private int open(int depth) {
        int open = 0;
        for (int y = 1; y <= depth; y++) {
            for (int x = 4; x < 7; x++) {
                for (int z = 4; z < 7; z++) {
                    open += world.getBlock(x, floor() - y, z) == VoxelType.AIR.id() ? 1 : 0;
                }
            }
        }
        return open;
    }

    /** Goes to a day of the world's age, in one jump. */
    private void toDay(double day) {
        now = day * Habit.DAY;
        for (int i = 0; i < 200; i++) {
            regrowth.update(now + i * 1e-6);
            now += 2.01;
        }
        now = day * Habit.DAY;
    }

    @Test
    void aPitFillsSlowlyAndThenCloses() {
        make(EDGE, VoxelType.STONE);
        pit(4);
        toDay(0.5);
        assertEquals(36, open(4), "nothing grows at once");
        toDay(8);
        int partly = open(4);
        assertTrue(partly > 0 && partly < 36, "partly grown: " + partly);
        toDay(80);
        assertEquals(0, open(4));
    }

    @Test
    void aSealedRoomInRockStaysClear() {
        make(EDGE, VoxelType.STONE);
        set(5, floor() - 10, 5, VoxelType.AIR);
        toDay(500);
        assertEquals(VoxelType.AIR.id(), world.getBlock(5, floor() - 10, 5));
    }

    @Test
    void catchingUpEndsAsIfWatched() {
        make(EDGE, VoxelType.STONE);
        pit(3);
        for (double day = 1; day <= 20; day++) {
            toDay(day);
        }
        World watched = world;
        now = 0;
        edits = new WorldEdits();
        make(EDGE, VoxelType.STONE);
        pit(3);
        toDay(20);
        for (int x = 0; x < 12; x++) {
            for (int z = 0; z < 12; z++) {
                for (int y = -8; y < 2; y++) {
                    assertEquals(watched.getBlock(x, floor() + y, z), world.getBlock(x, floor() + y, z));
                }
            }
        }
    }

    @Test
    void aPlaceNobodyIsAtGrowsWhenItLoadsAgain() {
        make(EDGE, VoxelType.STONE);
        pit(3);
        make(EDGE, VoxelType.STONE); // the same edits, every chunk loaded afresh
        assertEquals(27, open(3), "the hole is still there");
        toDay(80);
        assertEquals(0, open(3));
    }

    @Test
    void aTunnelAwayFromTheShaftStaysOpenLonger() {
        make(EDGE, VoxelType.AIR);
        // Two rock faces each side of open air: one hole looks in at the shaft, the other away.
        for (int x = 30; x < 50; x++) {
            for (int y = 0; y < 30; y++) {
                for (int z = -10; z < 10; z++) {
                    world.setBlock(x, floor() + y, z, VoxelType.STONE, 0);
                }
            }
        }
        edits = new WorldEdits(); // the rock counts as made with the world
        world.keepEdits(edits, () -> now);
        regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        set(30, floor() + 5, 0, VoxelType.AIR);
        set(49, floor() + 5, 0, VoxelType.AIR);
        toDay(7);
        assertEquals(VoxelType.FINE.id(), world.getBlock(30, floor() + 5, 0));
        assertEquals(VoxelType.AIR.id(), world.getBlock(49, floor() + 5, 0));
    }

    @Test
    void obsidianHoldsAndWoodDoesNot() {
        make(EDGE, VoxelType.DIRT);
        set(5, floor(), 5, VoxelType.OBSIDIAN);
        set(9, floor(), 5, VoxelType.WOOD);
        toDay(100);
        assertEquals(VoxelType.OBSIDIAN.id(), world.getBlock(5, floor(), 5));
        assertFalse(world.getBlock(9, floor(), 5) == VoxelType.WOOD.id());
    }

    @Test
    void theThroatsWindTakesWhatSticksOut() {
        make(THROAT, VoxelType.WINDSTONE);
        set(5, floor(), 5, VoxelType.WOOD);
        toDay(100);
        assertEquals(VoxelType.AIR.id(), world.getBlock(5, floor(), 5));
        assertNull(edits.get(5, floor(), 5), "as it was made, so no longer an edit");
    }

    @Test
    void nothingGrowsWhereSomebodyStands() {
        make(EDGE, VoxelType.DIRT);
        boolean[] there = {true};
        regrowth = new Regrowth(world, edits, (x, y, z) -> there[0], (x, y, z) -> { });
        set(5, floor() - 1, 5, VoxelType.AIR);
        toDay(50);
        assertEquals(VoxelType.AIR.id(), world.getBlock(5, floor() - 1, 5));
        there[0] = false;
        toDay(51);
        assertFalse(world.getBlock(5, floor() - 1, 5) == VoxelType.AIR.id());
    }

    @Test
    void theCoreCannotBeBroken() {
        make(EDGE, VoxelType.CORE);
        assertFalse(world.setBlock(0, floor() - 1, 0, VoxelType.AIR));
    }

    @Test
    void aSavedWorldComesBack(@TempDir Path dir) throws Exception {
        make(EDGE, VoxelType.STONE);
        now = 123.5;
        pit(2);
        set(-40, floor(), -3, VoxelType.WOOD);
        LongMap<Integer> water = new LongMap<>();
        water.put(-77L, 5);
        SaveFile.State state = new SaveFile.State(42, 1e6, 12f, 1, -2, 3, 4, 5, true);
        List<SaveFile.Lying> lying = List.of(new SaveFile.Lying(1, 2, 3, 90, 77));
        Path file = dir.resolve("saves/world.abyss");
        List<SaveFile.Falling> falling = List.of(new SaveFile.Falling(VoxelType.RUBBLE, 1, -2, 3, 4, -5, 6,
                7, 8, 9, 12, 4000, 0.5f, 3, 4, 99));
        SaveFile.write(file, SaveFile.encode(state, edits, water, List.of(), List.of()));
        SaveFile.write(file, SaveFile.encode(state, edits, water, lying, falling, Map.of("player", new byte[]{1, 2, 3}))); // over the old one
        SaveFile.Loaded back = SaveFile.read(file);
        assertEquals(state, back.state());
        assertEquals(lying, back.lying());
        assertEquals(falling, back.falling());
        assertArrayEquals(new byte[]{1, 2, 3}, back.sections().get("player"));
        assertEquals(5, back.water().get(-77L));
        assertEquals(edits.size(), back.edits().size());
        WorldEdits.Edit wood = back.edits().get(-40, floor(), -3);
        assertEquals(VoxelType.WOOD.id(), wood.now);
        assertEquals(VoxelType.AIR.id(), wood.was);
        assertEquals(123.5, wood.time);
        Chunk chunk = Chunk.uniform(0, row - 1, 0, VoxelType.STONE);
        back.edits().applyTo(chunk);
        assertEquals(ChunkPos.pack(0, row - 1, 0), chunk.pos());
        assertEquals(VoxelType.AIR.id(), chunk.get(5, 31, 5));
    }

    private WorldEdits.Edit edit(int x, int up, int z) {
        return edits.get(x, floor() + up, z);
    }

    @Test
    void youngGrowthIsThinThenThickThenGround() {
        make(EDGE, VoxelType.DIRT);
        set(5, floor() - 1, 5, VoxelType.AIR);
        List<Integer> stages = new ArrayList<>();
        for (double day = 0; day < 30; day += 0.25) {
            toDay(day);
            WorldEdits.Edit e = edit(5, -1, 5);
            int stage = e == null ? WorldEdits.GROWN : e.stage; // dirt again: forgotten
            if (stages.isEmpty() || stages.getLast() != stage) {
                stages.add(stage);
            }
        }
        assertEquals(List.of((int) WorldEdits.BY_HAND, (int) WorldEdits.THIN, (int) WorldEdits.THICK,
                (int) WorldEdits.GROWN), stages);
    }

    @Test
    void thinGrowthIsKeptWithItsCubes(@TempDir Path dir) throws Exception {
        make(EDGE, VoxelType.STONE);
        pit(3);
        toDay(9);
        Path file = dir.resolve("w.abyss");
        SaveFile.write(file, SaveFile.encode(new SaveFile.State(1, now, 0, 0, 0, 0, 0, 0, false), edits,
                new LongMap<>(), List.of(), List.of()));
        World before = world;
        edits = SaveFile.read(file).edits();
        make(EDGE, VoxelType.STONE);
        int fine = 0;
        for (int y = 1; y <= 3; y++) {
            for (int x = 4; x < 7; x++) {
                for (int z = 4; z < 7; z++) {
                    fine += world.getBlock(x, floor() - y, z) == VoxelType.FINE.id() ? 1 : 0;
                    for (int sub = 0; sub < 64; sub++) {
                        assertEquals(before.getCube(x, floor() - y, z, sub), world.getCube(x, floor() - y, z, sub));
                    }
                }
            }
        }
        assertTrue(fine > 0);
    }

    @Test
    void aHutInTheOpenFillsUpInsideButNotOutside() {
        make(EDGE, VoxelType.DIRT);
        for (int x = 0; x < 6; x++) {
            for (int z = 0; z < 6; z++) {
                for (int y = 0; y < 5; y++) {
                    boolean wall = x == 0 || z == 0 || x == 5 || z == 5 || y == 4;
                    if (wall && !(x == 0 && z == 2 && y < 2)) {
                        set(x, floor() + y, z, VoxelType.WOOD);
                    }
                }
            }
        }
        toDay(150);
        int inside = 0;
        for (int x = 1; x < 5; x++) {
            for (int z = 1; z < 5; z++) {
                for (int y = 0; y < 4; y++) {
                    inside += world.getBlock(x, floor() + y, z) != VoxelType.AIR.id() ? 1 : 0;
                }
            }
        }
        assertTrue(inside > 50, "filled inside: " + inside + " of 64");
        for (int x = -4; x < 10; x++) {
            assertEquals(VoxelType.AIR.id(), world.getBlock(x, floor() + 5, 2), "nothing on the roof");
            assertEquals(VoxelType.AIR.id(), world.getBlock(x, floor() + 1, 8), "nothing beside it");
        }
    }

    @Test
    void growthCutBackStartsItsTimeAgain() {
        make(EDGE, VoxelType.DIRT);
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                set(x, floor() + 1, z, VoxelType.DIRT);
                if (x != 1 || z != 1) {
                    set(x, floor(), z, VoxelType.DIRT);
                }
            }
        }
        toDay(60);
        assertFalse(world.getBlock(1, floor(), 1) == VoxelType.AIR.id(), "the room closed");
        set(1, floor(), 1, VoxelType.AIR);
        toDay(60.1);
        assertEquals(VoxelType.AIR.id(), world.getBlock(1, floor(), 1), "not grown back at once");
        toDay(120);
        assertFalse(world.getBlock(1, floor(), 1) == VoxelType.AIR.id());
    }

    @Test
    void limpetsMoveIntoANewHollow() {
        make(THROAT, VoxelType.WINDSTONE);
        pit(3);
        toDay(4);
        int tenants = 0;
        for (IntMap.Entry<WorldEdits.Edit> e : edits.in(ChunkPos.pack(0, row - 1, 0))) {
            tenants += e.value.stage == WorldEdits.TENANT ? 1 : 0;
        }
        assertTrue(tenants >= 3 && tenants < 20, "limpets: " + tenants);
    }

    @Test
    void rootsLiftWhatIsBuiltOnThemAndNotWhatIsOnBareStone() {
        make(CLOUD, VoxelType.STONE);
        for (int x = 0; x < 40; x++) {
            world.setBlock(x, floor() - 3, 0, VoxelType.BARK);
        }
        for (int x = 0; x < 40; x++) {
            for (int z = 0; z < 20; z += 19) {
                set(x, floor(), z, VoxelType.OBSIDIAN);
                set(x, floor() + 1, z, VoxelType.OBSIDIAN);
            }
        }
        toDay(60);
        int lifted = 0;
        for (int x = 0; x < 40; x++) {
            lifted += world.getBlock(x, floor(), 0) == VoxelType.BARK.id() ? 1 : 0;
            int obsidian = 0;
            for (int y = 0; y < 8; y++) {
                obsidian += world.getBlock(x, floor() + y, 0) == VoxelType.OBSIDIAN.id() ? 1 : 0;
            }
            assertEquals(2, obsidian, "lifted, not lost");
            assertEquals(VoxelType.OBSIDIAN.id(), world.getBlock(x, floor() + 1, 19));
            assertEquals(VoxelType.AIR.id(), world.getBlock(x, floor() + 2, 19));
        }
        assertTrue(lifted > 0 && lifted < 40, "some patches lifted: " + lifted);
    }

    @Test
    void aPlatformAmongTheHangingTreesIsGraftedIn() {
        make(HANGING_FOREST, VoxelType.BARK); // the row's floor stands in for a trunk
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                set(x, floor() + 5, z, VoxelType.STONE);
            }
        }
        toDay(200);
        int grafted = 0;
        int limb = 0;
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                grafted += world.getBlock(x, floor() + 5, z) == VoxelType.BARK.id() ? 1 : 0;
                limb += world.getBlock(x, floor() + 2, z) != VoxelType.AIR.id() ? 1 : 0;
            }
        }
        assertEquals(64, grafted);
        assertTrue(limb > 0 && limb < 40, "limbs under it: " + limb);
    }

    @Test
    void theSourceRewritesWhatIsLeftThere() {
        make(SOURCE, VoxelType.BASALT);
        for (int x = 0; x < 10; x++) {
            set(x, floor(), 3, VoxelType.OBSIDIAN);
        }
        toDay(4);
        int other = 0;
        for (int x = 0; x < 10; x++) {
            other += world.getBlock(x, floor(), 3) != VoxelType.OBSIDIAN.id() ? 1 : 0;
        }
        assertTrue(other > 5, "rewritten: " + other);
        toDay(100);
        assertEquals(0, edits.size(), "in the end nothing is left of it");
    }

    @Test
    void whatIsLeftLyingIsBuriedButNotGrownThrough() {
        make(EDGE, VoxelType.DIRT);
        regrowth = new Regrowth(world, edits, (x, y, z) -> x == 5 && z == 5 && y == floor(), (x, y, z) -> { });
        regrowth.lay(5.5, floor(), 5.5, 0.8, 0.9, 0);
        toDay(1);
        assertEquals(0, edits.size());
        toDay(40);
        assertEquals(VoxelType.AIR.id(), world.getBlock(5, floor(), 5), "the thing itself is still there");
        for (int[] at : new int[][]{{4, 0, 5}, {6, 0, 5}, {5, 0, 4}, {5, 0, 6}, {5, 1, 5}}) {
            assertFalse(world.getBlock(at[0], floor() + at[1], at[2]) == VoxelType.AIR.id());
        }
        assertEquals(VoxelType.AIR.id(), world.getBlock(5, floor() + 2, 5));
        assertEquals(VoxelType.AIR.id(), world.getBlock(8, floor(), 5));
    }

    @Test
    void distantTerrainSeesTheChanges() {
        make(EDGE, VoxelType.STONE);
        DistantEdits distant = new DistantEdits(edits);
        assertNull(distant.patch(1, ChunkPos.pack(0, (row - 1) >> 1, 0)));
        set(5, floor() - 1, 5, VoxelType.AIR);
        int stride = 2;
        int baseY = ((row - 1) >> 1) * 64;
        byte[] samples = new byte[34 * 34 * 34];
        java.util.Arrays.fill(samples, VoxelType.STONE.id());
        int less = distant.patch(1, ChunkPos.pack(0, (row - 1) >> 1, 0)).applyTo(0, baseY, 0, stride, 34, samples);
        assertEquals(-1, less);
        // Samples are the odd blocks at this level (LayerGenerator.sampleCoord).
        int a = (5 + 1) / 2;
        int c = (floor() - 1 - baseY + 1) / 2;
        assertEquals(VoxelType.AIR.id(), samples[(c * 34 + a) * 34 + a]);
        assertTrue(distant.takeChanged(1).size > 0);
        assertEquals(0, distant.takeChanged(1).size);
    }
}
