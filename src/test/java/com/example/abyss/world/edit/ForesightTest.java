package com.example.abyss.world.edit;

import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the Early Map shows is what then comes, and looking doesn't change it. */
class ForesightTest {

    private static final int REACH = 20;

    private double now;

    @ParameterizedTest
    @CsvSource({"-10, STONE", "-160, STONE", "-100, WINDSTONE", "-240, BARK"})
    void whatIsForeseenIsWhatComes(int row, VoxelType rock) {
        World world = new World();
        WorldEdits edits = new WorldEdits();
        world.keepEdits(edits, () -> now);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        world.setLoadListener(regrowth::chunkLoaded);
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                for (int cy = -2; cy <= 1; cy++) {
                    world.putChunk(Chunk.uniform(cx, row + cy, cz, cy < 0 ? rock : VoxelType.AIR));
                }
            }
        }
        int floor = row * Chunk.SIZE;
        regrowth.keepOff((x, y, z) -> x == 6 && z == 6);
        for (int y = 1; y <= 5; y++) {
            for (int x = 3; x < 8; x++) {
                for (int z = 4; z < 8; z++) {
                    set(world, regrowth, x, floor - y, z, VoxelType.AIR);
                }
            }
        }
        for (int y = 0; y < 3; y++) {
            for (int x = -6; x < 0; x++) {
                set(world, regrowth, x, floor + y, 2, x % 2 == 0 ? VoxelType.WOOD : VoxelType.STONE);
            }
        }
        regrowth.lay(-3, floor, -3, 1, 1, 0);
        live(regrowth, 1.3 * Habit.DAY);

        int size = edits.size();
        List<Foresight.Change> said = regrowth.foresee(2, floor, 2, REACH).changes();
        assertEquals(size, edits.size(), "it only looks");
        assertFalse(said.isEmpty());
        Map<Long, Foresight.Change> by = new HashMap<>();
        for (Foresight.Change c : said) {
            by.put(Regrowth.key(c.x(), c.y(), c.z()), c);
            assertEquals(c.was().id() & 0xFF, world.getBlock(c.x(), c.y(), c.z()), "it says what stands there now");
        }
        World before = copy(world, row);
        live(regrowth, 1.3 * Habit.DAY + Foresight.ahead(floor));
        int seen = 0;
        for (int x = 2 - REACH; x <= 2 + REACH; x++) {
            for (int y = floor - REACH; y <= floor + REACH; y++) {
                for (int z = 2 - REACH; z <= 2 + REACH; z++) {
                    if ((x - 2) * (x - 2) + (y - floor) * (y - floor) + (z - 2) * (z - 2) > REACH * REACH) {
                        continue;
                    }
                    Foresight.Change c = by.get(Regrowth.key(x, y, z));
                    int is = world.getBlock(x, y, z);
                    String where = x + " " + (y - floor) + " " + z;
                    assertEquals(c == null ? before.getBlock(x, y, z) : c.then().id() & 0xFF, is, where);
                    for (int sub = 0; sub < FineBlocks.CUBES; sub++) {
                        int cube = c == null ? before.getCube(x, y, z, sub) : c.cubes() == null ? c.then().id() & 0xFF : c.cubes()[sub] & 0xFF;
                        assertEquals(cube, world.getCube(x, y, z, sub), where);
                    }
                    seen += c == null ? 0 : 1;
                }
            }
        }
        assertEquals(said.size(), seen);
        assertTrue(seen > 20, "only " + seen);
    }

    private static void set(World world, Regrowth regrowth, int x, int y, int z, VoxelType type) {
        assertTrue(world.setBlock(x, y, z, type) || world.getBlock(x, y, z) == (type.id() & 0xFF));
        regrowth.changed(x, y, z);
    }

    /** Goes on to an age of the world, in steps such as a game has. */
    private void live(Regrowth regrowth, double until) {
        while (now < until) {
            now = Math.min(until, now + 97);
            for (int i = 0; i < 6; i++) {
                regrowth.finish(now, System.nanoTime() + 1_000_000_000L);
            }
        }
    }

    private static World copy(World world, int row) {
        World out = new World();
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                for (int cy = -2; cy <= 1; cy++) {
                    Chunk c = world.getChunk(cx, row + cy, cz);
                    out.putChunk(c.blocksOrNull() == null ? Chunk.uniform(cx, row + cy, cz, VoxelType.byId(c.uniformBlock()))
                            : Chunk.fromBlocks(cx, row + cy, cz, c.blocksOrNull(), c.fine()));
                }
            }
        }
        return out;
    }
}
