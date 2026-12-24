package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.Kept;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.FineGrid;
import com.example.abyss.world.voxel.VoxelData;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A town that comes from a file is the one that was planned: in every piece, and in every block it puts into the world. */
@Tag("slow")
class KeptTownTest {

    private static final int SIZE = VoxelData.SIZE;

    @TempDir
    Path dir;

    @ParameterizedTest
    @ValueSource(longs = {42, 1749940626, -1155869325, 431529176})
    void fromAFileItIsTheSame(long seed) {
        same("water", seed, IslandWater.forSeed(seed));
        same("site", seed, IslandSites.forSeed(seed));
        same("plan", seed, TownPlan.forSeed(seed));
        Town planned = Town.forSeed(seed);
        Town read = same("town", seed, planned);
        int built = 0;
        for (TownGround g : planned.grounds()) {
            for (int z = Math.floorDiv(g.fromZ, SIZE) * SIZE; z < g.toZ; z += SIZE) {
                for (int x = Math.floorDiv(g.fromX, SIZE) * SIZE; x < g.toX; x += SIZE) {
                    int y = Math.floorDiv(g.lowest + ((x ^ z) >> 5 & 3) * 12, SIZE) * SIZE; // not every chunk, but every column
                    assertEquals(planned.clear(x, y, z), read.clear(x, y, z));
                    assertEquals(planned.inTheWay(x, y, z), read.inTheWay(x, y, z));
                    byte[] a = near(planned, x, y, z);
                    assertArrayEquals(a, near(read, x, y, z), "chunk at " + x + " " + y + " " + z);
                    for (byte b : a) {
                        built += b == 0 ? 0 : 1;
                    }
                    if ((x >> 5 & 3) == 0 && (z >> 5 & 3) == 0) {
                        assertArrayEquals(far(planned, x, y, z), far(read, x, y, z), "distant voxels at " + x + " " + y + " " + z);
                    }
                }
            }
        }
        assertTrue(built > 10_000, "nothing was built to compare: " + built);
    }

    @SuppressWarnings("unchecked")
    private <T> T same(String name, long seed, T planned) {
        Kept files = new Kept(dir);
        files.keep(name, seed, planned, planned.getClass());
        assertTrue(Kept.settle(60));
        T read = files.look(name, seed, (Class<T>) planned.getClass(), planned.getClass());
        assertNotNull(read, name + " can't be kept: see what it says above");
        assertEquals(List.of(), Pieces.different(planned, read), name + " of seed " + seed);
        return read;
    }

    private static final Town.Ground FLAT = new Town.Ground() {
        @Override
        public int top(int column) {
            return 0;
        }

        @Override
        public boolean bare(int column) {
            return false;
        }
    };

    private static byte[] near(Town town, int x, int y, int z) {
        byte[] blocks = new byte[SIZE * SIZE * SIZE];
        FineGrid fine = new FineGrid();
        fine.begin(x, y, z);
        try {
            town.stamp(blocks, x, y, z, 0, SIZE - 1, FLAT);
        } finally {
            FineGrid.end();
        }
        // The blocks, and behind them the quarter blocks.
        ByteBuffer out = ByteBuffer.allocate(blocks.length + fine.count() * (Integer.BYTES + FineBlocks.CUBES)).put(blocks);
        for (int slot = 0; slot < fine.count(); slot++) {
            out.putInt(fine.key(slot));
            for (int sub = 0; sub < FineBlocks.CUBES; sub++) {
                out.put((byte) fine.cube(slot, sub));
            }
        }
        return out.array();
    }

    private static byte[] far(Town town, int x, int y, int z) {
        int n = SIZE + 2;
        byte[] out = new byte[n * n * n];
        town.sample(out, x, y, z, 4, n, 0, n - 1, FLAT);
        return out;
    }
}
