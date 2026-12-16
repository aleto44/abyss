package com.example.abyss.world.chunk;

import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChunkTest {

    @Test
    void packsAndUnpacksNegativeCoordinates() {
        int[][] cases = {{0, 0, 0}, {-1, -1, -1}, {123, -456, 789}, {-1_000_000, 1_000_000, -5}};
        for (int[] c : cases) {
            long pos = ChunkPos.pack(c[0], c[1], c[2]);
            assertEquals(c[0], ChunkPos.x(pos));
            assertEquals(c[1], ChunkPos.y(pos));
            assertEquals(c[2], ChunkPos.z(pos));
        }
        assertNotEquals(ChunkPos.pack(1, 0, 0), ChunkPos.pack(0, 1, 0));
    }

    @Test
    void uniformSourceKeepsNoArray() {
        byte[] stone = new byte[Chunk.VOLUME];
        java.util.Arrays.fill(stone, VoxelType.STONE.id());
        Chunk chunk = Chunk.fromBlocks(0, 0, 0, stone);
        assertTrue(chunk.isUniform());
        assertEquals(0, chunk.storageBytes());
        assertEquals(VoxelType.STONE.id(), chunk.get(5, 6, 7));
    }

    @Test
    void editingUniformChunkAllocatesAndBumpsVersion() {
        Chunk chunk = Chunk.uniform(0, 0, 0, VoxelType.AIR);
        assertTrue(chunk.isEmpty());
        assertTrue(chunk.set(1, 2, 3, VoxelType.DIRT.id()));
        assertFalse(chunk.isUniform());
        assertEquals(VoxelType.DIRT.id(), chunk.get(1, 2, 3));
        assertEquals(VoxelType.AIR.id(), chunk.get(0, 0, 0));
        assertEquals(1, chunk.version());
        assertFalse(chunk.set(1, 2, 3, VoxelType.DIRT.id()), "no-op edit");
        assertEquals(1, chunk.version());
    }

    @Test
    void connectivityOfSolidAndAirChunks() {
        assertEquals(ChunkConnectivity.SEALED, Chunk.uniform(0, 0, 0, VoxelType.STONE).connectivity());
        assertEquals(ChunkConnectivity.FULLY_OPEN, Chunk.uniform(0, 0, 0, VoxelType.AIR).connectivity());
    }

    @Test
    void tunnelConnectsOnlyItsEnds() {
        byte[] blocks = new byte[Chunk.VOLUME];
        java.util.Arrays.fill(blocks, VoxelType.STONE.id());
        for (int x = 0; x < Chunk.SIZE; x++) {
            blocks[Chunk.index(x, 10, 10)] = VoxelType.AIR.id();
        }
        Chunk chunk = Chunk.fromBlocks(0, 0, 0, blocks);
        short mask = chunk.connectivity();
        assertTrue(ChunkConnectivity.connects(mask, ChunkConnectivity.POS_X, ChunkConnectivity.NEG_X));
        assertFalse(ChunkConnectivity.connects(mask, ChunkConnectivity.POS_X, ChunkConnectivity.POS_Y));
        assertFalse(ChunkConnectivity.connects(mask, ChunkConnectivity.POS_Z, ChunkConnectivity.NEG_Z));
    }
}
