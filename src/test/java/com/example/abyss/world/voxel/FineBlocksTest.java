package com.example.abyss.world.voxel;

import com.example.abyss.entity.BlockRaycast;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.model.FineModel;
import com.example.abyss.model.ModelMesher;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.FineShapes;
import com.example.abyss.world.mesh.ChunkMeshData;
import com.example.abyss.world.mesh.GreedyMesher;
import org.junit.jupiter.api.Test;

import java.util.function.IntPredicate;

import static org.junit.jupiter.api.Assertions.*;

class FineBlocksTest {

    /** The bottom half of a block: cubes in the lower two layers. */
    private static final IntPredicate BOTTOM_HALF = sub -> sub / (FineBlocks.N * FineBlocks.N) < 2;

    /** Chunk (0, 0, 0): a stone floor at y = 0 and the given fine blocks, all of one material. */
    private static Chunk chunk(int[][] fine, IntPredicate filled, VoxelType material, boolean floor) {
        byte[] blocks = new byte[Chunk.VOLUME];
        if (floor) {
            for (int z = 0; z < Chunk.SIZE; z++) {
                for (int x = 0; x < Chunk.SIZE; x++) {
                    blocks[Chunk.index(x, 0, z)] = VoxelType.STONE.id();
                }
            }
        }
        FineGrid grid = new FineGrid();
        grid.begin(0, 0, 0);
        try {
            for (int[] p : fine) {
                int slot = grid.fresh(blocks, Chunk.index(p[0], p[1], p[2]));
                for (int sub = 0; sub < FineBlocks.CUBES; sub++) {
                    if (filled.test(sub)) {
                        grid.set(slot, sub, material.id());
                    }
                }
            }
        } finally {
            FineGrid.end();
        }
        return Chunk.fromBlocks(0, 0, 0, blocks, grid.finish(blocks));
    }

    private static Chunk[] airAround(Chunk center) {
        Chunk[] hood = new Chunk[27];
        for (int i = 0; i < 27; i++) {
            hood[i] = Chunk.uniform(0, 0, 0, VoxelType.AIR);
        }
        hood[13] = center;
        return hood;
    }

    private static World worldWith(Chunk chunk) {
        World world = new World();
        for (int cx = -1; cx <= 1; cx++) {
            for (int cy = -1; cy <= 1; cy++) {
                for (int cz = -1; cz <= 1; cz++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, VoxelType.AIR));
                }
            }
        }
        world.putChunk(chunk);
        return world;
    }

    @Test
    void aFineBlockOfOneMaterialBecomesAWholeBlock() {
        Chunk chunk = chunk(new int[][]{{3, 3, 3}, {4, 3, 3}}, sub -> true, VoxelType.WOOD, false);
        assertEquals(VoxelType.WOOD.ordinal(), chunk.get(3, 3, 3));
        assertTrue(chunk.fine().isEmpty());
    }

    @Test
    void aMixedFineBlockKeepsItsCubesUntilEdited() {
        Chunk chunk = chunk(new int[][]{{3, 3, 3}}, BOTTOM_HALF, VoxelType.WOOD, false);
        assertEquals(VoxelType.FINE.ordinal(), chunk.get(3, 3, 3));
        assertEquals(VoxelType.WOOD.ordinal(), chunk.cubeAt(3, 3, 3, FineBlocks.sub(1, 0, 2)));
        assertEquals(VoxelType.AIR.ordinal(), chunk.cubeAt(3, 3, 3, FineBlocks.sub(1, 3, 2)));
        chunk.set(3, 3, 3, VoxelType.AIR.id());
        assertTrue(chunk.fine().isEmpty(), "mining it drops its cubes");
    }

    @Test
    void aHalfBlockSlabMeshesToSixFineQuadsAndNoWholeCube() {
        Chunk chunk = chunk(new int[][]{{5, 5, 5}}, BOTTOM_HALF, VoxelType.STONE, false);
        chunk.set(6, 5, 5, VoxelType.STONE.id());
        ChunkMeshData mesh = new GreedyMesher().mesh(airAround(chunk));
        assertEquals(6, mesh.opaqueQuads(), "the stone block keeps its face towards the fine block");
        // The slab's face against the stone is hidden; its 5 others, the top split by AO
        // where it meets the stone's side, the side faces darkened at that edge too.
        assertTrue(mesh.fineQuads() >= 5 && mesh.fineQuads() <= 9, "fine quads: " + mesh.fineQuads());
        // Fine positions are in quarter blocks: the slab's top is at 5 * 4 + 2.
        int top = 0;
        int[] v = mesh.vertices();
        for (int q = mesh.fineStart() * 8; q < v.length; q += 2) {
            top = Math.max(top, (v[q] >> 8) & 0xFF);
        }
        assertEquals(22, top);
    }

    /** A pool of water, {@code from} to {@code to} each way but only up to {@code top}, with a post a quarter block thick standing in it at x, z = 5. */
    private static Chunk postInAPool(int from, int to, int top, int postTop, VoxelType water, IntPredicate dry) {
        byte[] blocks = new byte[Chunk.VOLUME];
        for (int y = from; y <= top; y++) {
            for (int z = from; z <= to; z++) {
                for (int x = from; x <= to; x++) {
                    blocks[Chunk.index(x, y, z)] = water.id();
                }
            }
        }
        FineGrid grid = new FineGrid();
        grid.begin(0, 0, 0);
        try {
            for (int y = from; y <= postTop; y++) {
                int slot = grid.edit(blocks, Chunk.index(5, y, 5));
                for (int sub = 0; sub < FineBlocks.CUBES; sub++) {
                    if (sub % (FineBlocks.N * FineBlocks.N) == 5) {
                        grid.set(slot, sub, VoxelType.WOOD.id());
                    } else if (dry.test(sub)) {
                        grid.set(slot, sub, VoxelType.AIR.id());
                    }
                }
            }
        } finally {
            FineGrid.end();
        }
        return Chunk.fromBlocks(0, 0, 0, blocks, grid.finish(blocks));
    }

    @Test
    void waterRunsOnRoundWhatStandsInIt() {
        for (VoxelType water : new VoxelType[]{VoxelType.WATER, VoxelType.BRINE}) {
            Chunk chunk = postInAPool(4, 6, 6, 8, water, sub -> false);
            assertTrue(chunk.fine().anyInWater());
            assertEquals(water.id(), chunk.fine().water(chunk.fine().find(Chunk.index(5, 5, 5))));
            assertEquals(VoxelType.AIR.id(), chunk.fine().water(chunk.fine().find(Chunk.index(5, 8, 5))), "the post's top, out of the water");
            ChunkMeshData mesh = new GreedyMesher().mesh(airAround(chunk));
            assertEquals(6, mesh.transparentQuads(), water + ": the pool's six sides, and none round the post");
            assertTrue(mesh.fineQuads() >= 6, "the post itself");
        }
        // Nor does water show on the outside of a wall that holds it in: here the pool's side at x = 6, a quarter block thick.
        byte[] blocks = new byte[Chunk.VOLUME];
        for (int k = 0; k < 27; k++) {
            blocks[Chunk.index(4 + k % 3, 4 + k / 9, 4 + k / 3 % 3)] = VoxelType.WATER.id();
        }
        FineGrid grid = new FineGrid();
        grid.begin(0, 0, 0);
        try {
            for (int k = 0; k < 9; k++) {
                int slot = grid.edit(blocks, Chunk.index(6, 4 + k / 3, 4 + k % 3));
                for (int sub = 3; sub < FineBlocks.CUBES; sub += FineBlocks.N) {
                    grid.set(slot, sub, VoxelType.OBSIDIAN.id());
                }
            }
        } finally {
            FineGrid.end();
        }
        assertEquals(5, new GreedyMesher().mesh(airAround(Chunk.fromBlocks(0, 0, 0, blocks, grid.finish(blocks)))).transparentQuads(), "a side of glass or stone");
        // Or where the wall leans, from the outside of one block to the inside of the next: neither shows any.
        for (int k = 0; k < 9; k++) {
            blocks[Chunk.index(6, 4 + k / 3, 4 + k % 3)] = VoxelType.WATER.id();
        }
        FineGrid leaning = new FineGrid();
        leaning.begin(0, 0, 0);
        try {
            for (int k = 0; k < 9; k++) {
                int slot = leaning.edit(blocks, Chunk.index(6, 4 + k / 3, 4 + k % 3));
                int beyond = leaning.fresh(blocks, Chunk.index(7, 4 + k / 3, 4 + k % 3));
                for (int sub = 0; sub < FineBlocks.CUBES; sub++) {
                    boolean low = sub / (FineBlocks.N * FineBlocks.N) < 2;
                    if (low && sub % FineBlocks.N == 0) {
                        leaning.set(beyond, sub, VoxelType.OBSIDIAN.id());
                    }
                    if (!low && sub % FineBlocks.N == 3) {
                        leaning.set(slot, sub, VoxelType.OBSIDIAN.id());
                    }
                }
            }
        } finally {
            FineGrid.end();
        }
        assertEquals(5, new GreedyMesher().mesh(airAround(Chunk.fromBlocks(0, 0, 0, blocks, leaning.finish(blocks)))).transparentQuads(), "a leaning side");
        // A wall with air on one side of it doesn't let the water through.
        Chunk wall = postInAPool(4, 6, 6, 8, VoxelType.WATER, sub -> (sub & 3) > 1);
        assertFalse(wall.fine().anyInWater());
        assertTrue(new GreedyMesher().mesh(airAround(wall)).transparentQuads() > 6);
    }

    @Test
    void waterMeetsAPostInTheNextChunkWithoutAFace() {
        // The pool goes on past the chunk's side at x = 31, and the post stands just over there.
        byte[] blocks = new byte[Chunk.VOLUME];
        for (int y = 4; y <= 6; y++) {
            for (int z = 4; z <= 6; z++) {
                for (int x = 28; x < Chunk.SIZE; x++) {
                    blocks[Chunk.index(x, y, z)] = VoxelType.WATER.id();
                }
            }
        }
        Chunk[] hood = airAround(Chunk.fromBlocks(0, 0, 0, blocks));
        byte[] next = new byte[Chunk.VOLUME];
        FineGrid grid = new FineGrid();
        grid.begin(0, 0, 0);
        try {
            for (int y = 4; y <= 6; y++) {
                for (int z = 4; z <= 6; z++) {
                    next[Chunk.index(0, y, z)] = VoxelType.WATER.id();
                }
                grid.set(grid.edit(next, Chunk.index(0, y, 5)), 5, VoxelType.WOOD.id());
            }
        } finally {
            FineGrid.end();
        }
        hood[14] = Chunk.fromBlocks(1, 0, 0, next, grid.finish(next));
        GreedyMesher mesher = new GreedyMesher();
        assertEquals(5, mesher.mesh(hood).transparentQuads(), "all sides but the one that goes on");
        // The mesher forgets it: the same pool with plain air next door has all its sides again.
        assertEquals(6, mesher.mesh(airAround(hood[13])).transparentQuads());
    }

    @Test
    void thePlayerStandsOnAFineSlab() {
        int[][] slabs = new int[9][];
        for (int i = 0; i < 9; i++) {
            slabs[i] = new int[]{i % 3, 1, i / 3};
        }
        World world = worldWith(chunk(slabs, BOTTOM_HALF, VoxelType.STONE, true));
        Player player = new Player(1.5, 4, 1.5);
        for (int i = 0; i < 180; i++) {
            player.tick(world, new PlayerInput(), 1f / 60f);
        }
        assertEquals(1.5, player.y, 1e-6);
        assertTrue(player.onGround);
    }

    @Test
    void aRayPassesOverAFineSlabAndHitsItsTop() {
        World world = worldWith(chunk(new int[][]{{4, 1, 4}}, BOTTOM_HALF, VoxelType.STONE, false));
        assertNull(BlockRaycast.cast(world, 0.5, 1.75, 4.5, 1, 0, 0, 10), "over the slab");
        BlockRaycast.Hit side = BlockRaycast.cast(world, 0.5, 1.25, 4.5, 1, 0, 0, 10);
        assertNotNull(side);
        assertEquals(4, side.x());
        assertEquals(-1, side.normalX());
        BlockRaycast.Hit top = BlockRaycast.cast(world, 4.5, 3.0, 4.5, 0, -1, 0, 10);
        assertNotNull(top);
        assertEquals(1, top.normalY(), "the slab's top, half way down the block");
    }

    @Test
    void aModelOfOneBoxMeshesToSixQuads() {
        FineModel box = FineModel.builder("box", 1f, 0.5f, 0.75f)
                .fill((x, y, z) -> -1f, VoxelType.STONE)
                .build();
        assertEquals(4 * 2 * 3, box.filled());
        assertEquals(6 * ChunkMeshData.INTS_PER_QUAD, ModelMesher.mesh(box).length);
    }

    @Test
    void aThinRodInAChunkIsMadeOfCubes() {
        byte[] blocks = new byte[Chunk.VOLUME];
        FineGrid grid = new FineGrid();
        grid.begin(0, 0, 0);
        try {
            FineShapes.fill(blocks, 0, 0, 0, 1, Chunk.SIZE, 0, Chunk.SIZE, 2, 9.6f, 9.6f, 20, 10.4f, 10.4f,
                    (x, y, z) -> FineShapes.rod(x, y, z, 2, 10, 10, 0.3f, 20, 10, 10, 0.3f), VoxelType.WOOD, 0);
        } finally {
            FineGrid.end();
        }
        Chunk chunk = Chunk.fromBlocks(0, 0, 0, blocks, grid.finish(blocks));
        assertEquals(VoxelType.FINE.ordinal(), chunk.get(10, 9, 9), "a 0.6-thick rod through block corners");
        assertEquals(VoxelType.WOOD.ordinal(), chunk.cubeAt(10, 9, 9, FineBlocks.sub(1, 3, 3)));
        assertEquals(VoxelType.AIR.ordinal(), chunk.cubeAt(10, 9, 9, FineBlocks.sub(1, 0, 0)));
    }
}
