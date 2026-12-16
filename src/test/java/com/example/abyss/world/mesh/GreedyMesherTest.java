package com.example.abyss.world.mesh;

import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GreedyMesherTest {

    private static Chunk[] airAround(Chunk center) {
        Chunk[] hood = new Chunk[27];
        for (int i = 0; i < 27; i++) {
            hood[i] = Chunk.uniform(0, 0, 0, VoxelType.AIR);
        }
        hood[13] = center;
        return hood;
    }

    private static Chunk withBlocks(int[][] positions, VoxelType type) {
        Chunk chunk = Chunk.uniform(0, 0, 0, VoxelType.AIR);
        for (int[] p : positions) {
            chunk.set(p[0], p[1], p[2], type.id());
        }
        return chunk;
    }

    @Test
    void singleBlockHasSixQuads() {
        ChunkMeshData mesh = new GreedyMesher().mesh(airAround(withBlocks(new int[][]{{5, 5, 5}}, VoxelType.STONE)));
        assertEquals(6, mesh.opaqueQuads());
        assertEquals(0, mesh.transparentQuads());
        assertEquals(6 * ChunkMeshData.INTS_PER_QUAD, mesh.vertices().length);
    }

    @Test
    void cubeOfBlocksMergesToSixQuads() {
        int[][] cube = new int[27][];
        int i = 0;
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 3; y++) {
                for (int z = 0; z < 3; z++) {
                    cube[i++] = new int[]{10 + x, 10 + y, 10 + z};
                }
            }
        }
        ChunkMeshData mesh = new GreedyMesher().mesh(airAround(withBlocks(cube, VoxelType.STONE)));
        assertEquals(6, mesh.opaqueQuads(), "faces of a 3x3x3 cube with even AO merge fully");
    }

    @Test
    void differentMaterialsDoNotMerge() {
        Chunk chunk = withBlocks(new int[][]{{4, 4, 4}}, VoxelType.STONE);
        chunk.set(5, 4, 4, VoxelType.DIRT.id());
        ChunkMeshData mesh = new GreedyMesher().mesh(airAround(chunk));
        assertEquals(10, mesh.opaqueQuads(), "2 x 5 exposed faces, shared face hidden");
    }

    @Test
    void buriedSolidChunkIsEmpty() {
        Chunk[] hood = new Chunk[27];
        for (int i = 0; i < 27; i++) {
            hood[i] = Chunk.uniform(0, 0, 0, VoxelType.STONE);
        }
        assertTrue(new GreedyMesher().mesh(hood).isEmpty());
    }

    @Test
    void solidChunkFacingAirOnlyMeshesThatSide() {
        Chunk[] hood = new Chunk[27];
        for (int i = 0; i < 27; i++) {
            hood[i] = Chunk.uniform(0, 0, 0, VoxelType.STONE);
        }
        for (int i = 18; i < 27; i++) {
            hood[i] = Chunk.uniform(0, 1, 0, VoxelType.AIR);
        }
        ChunkMeshData mesh = new GreedyMesher().mesh(hood);
        assertEquals(1, mesh.opaqueQuads(), "top face merges into one 32x32 quad");

        hood[18] = Chunk.uniform(0, 1, 0, VoxelType.STONE);
        ChunkMeshData occluded = new GreedyMesher().mesh(hood);
        assertTrue(occluded.opaqueQuads() > 1, "stone diagonally above darkens one corner, splitting the quad");
    }

    @Test
    void waterGoesToTransparentPassAndHidesInternalFaces() {
        Chunk chunk = withBlocks(new int[][]{{1, 1, 1}, {2, 1, 1}}, VoxelType.WATER);
        ChunkMeshData mesh = new GreedyMesher().mesh(airAround(chunk));
        assertEquals(0, mesh.opaqueQuads());
        assertEquals(6, mesh.transparentQuads());
    }

    @Test
    void cornerAmbientOcclusionDarkensNextToWall() {
        Chunk chunk = withBlocks(new int[][]{{8, 8, 8}, {9, 8, 8}, {9, 9, 8}}, VoxelType.STONE);
        ChunkMeshData mesh = new GreedyMesher().mesh(airAround(chunk));
        int[] v = mesh.vertices();
        boolean sawOccluded = false;
        for (int k = 0; k < v.length; k += 2) {
            int ao = (v[k + 1] >> 8) & 0xFF;
            sawOccluded |= ao < 3;
        }
        assertTrue(sawOccluded, "the top of block (8,8,8) touches the wall at (9,9,8)");
    }
}
