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
