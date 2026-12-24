package com.example.abyss.world.mesh;

import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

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
    void cloudIsDrawnWithTheOpaqueQuadsButHidesNothing() {
        Chunk chunk = withBlocks(new int[][]{{4, 4, 4}}, VoxelType.STONE);
        chunk.set(5, 4, 4, VoxelType.CLOUD.id());
        ChunkMeshData mesh = new GreedyMesher().mesh(airAround(chunk));
        assertEquals(0, mesh.transparentQuads(), "see-through quads aren't depth sorted, so cloud would flicker");
        assertEquals(6 + 5, mesh.opaqueQuads(), "the stone keeps its face against the cloud");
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

    /** Lower half stone, upper half air, with stone below and beside it. */
    private static Chunk[] halfStoneInStone() {
        byte[] blocks = new byte[Chunk.VOLUME];
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 32; z++) {
                for (int x = 0; x < 32; x++) {
                    blocks[Chunk.index(x, y, z)] = VoxelType.STONE.id();
                }
            }
        }
        Chunk[] hood = new Chunk[27];
        for (int i = 0; i < 27; i++) {
            hood[i] = Chunk.uniform(0, 0, 0, i < 18 ? VoxelType.STONE : VoxelType.AIR);
        }
        hood[13] = Chunk.fromBlocks(0, 0, 0, blocks);
        return hood;
    }

    private static byte[] coarserOf(VoxelType type) {
        byte[] coarser = new byte[18 * 18 * 18];
        Arrays.fill(coarser, type.id());
        return coarser;
    }

    private static int side(ChunkMeshData mesh, int face) {
        return mesh.borderStart()[face + 1] - mesh.borderStart()[face];
    }

    @Test
    void noCoarserLevelMeansNoBorders() {
        ChunkMeshData mesh = new GreedyMesher().mesh(halfStoneInStone());
        assertEquals(mesh.opaqueQuads(), mesh.allOpaqueQuads());
    }

    @Test
    void rockMeetingOpenCoarseTerrainGetsLids() {
        GreedyMesher mesher = new GreedyMesher();
        mesher.setCoarser(coarserOf(VoxelType.AIR));
        ChunkMeshData mesh = mesher.mesh(halfStoneInStone());
        // The stone half's faces on the four sides and the bottom are hidden by the
        // neighbouring stone, but beyond them the coarser level is open.
        for (int face : new int[]{0, 1, 3, 4, 5}) {
            assertEquals(1, side(mesh, face), "one lid on side " + face);
        }
        assertEquals(0, side(mesh, 2), "the top is open air: nothing to close");
    }

    @Test
    void cloudSeamsAreClosedLikeRock() {
        Chunk[] cloud = new Chunk[27];
        Arrays.fill(cloud, Chunk.uniform(0, 0, 0, VoxelType.CLOUD));
        GreedyMesher mesher = new GreedyMesher();
        mesher.setCoarser(coarserOf(VoxelType.AIR));
        ChunkMeshData lids = mesher.mesh(cloud);
        Chunk[] air = new Chunk[27];
        Arrays.fill(air, Chunk.uniform(0, 0, 0, VoxelType.AIR));
        mesher.setCoarser(coarserOf(VoxelType.CLOUD));
        ChunkMeshData caps = mesher.mesh(air);
        for (int face = 0; face < 6; face++) {
            assertEquals(1, side(lids, face), "one lid on side " + face);
            assertEquals(1, side(caps, face), "one cap on side " + face);
        }
    }

    @Test
    void openSpaceMeetingCoarseRockGetsCaps() {
        GreedyMesher mesher = new GreedyMesher();
        mesher.setCoarser(coarserOf(VoxelType.STONE));
        ChunkMeshData mesh = mesher.mesh(halfStoneInStone());
        // The air half is open towards the coarser rock on the four sides and the top.
        for (int face : new int[]{0, 1, 2, 4, 5}) {
            assertEquals(1, side(mesh, face), "one cap on side " + face);
        }
        assertEquals(0, side(mesh, 3), "stone meets stone at the bottom");
        int[] v = mesh.vertices();
        int topCap = mesh.borderStart()[2] * ChunkMeshData.INTS_PER_QUAD;
        assertEquals(3, v[topCap] >>> 24, "the top cap faces down, into the chunk");
        assertEquals(32, (v[topCap] >> 8) & 0xFF, "on the chunk's top plane");
        assertEquals(VoxelType.STONE.id(), v[topCap + 1] & 0xFF, "in the coarser level's material");
    }

    /**
     * Where a chunk meets coarser terrain, each face of the coarser rock is drawn once: by that
     * terrain itself where it has open space in front of the rock, else as a cap. Drawn by both, the two
     * lie in one plane and flicker as the view turns.
     */
    @Test
    void coarseRockAtTheBorderIsDrawnOnce() {
        VoxelType[] kinds = {VoxelType.AIR, VoxelType.STONE, VoxelType.CLOUD, VoxelType.VINE};
        java.util.Random random = new java.util.Random(5);
        byte[] voxels = new byte[34 * 34 * 34];
        for (int i = 0; i < voxels.length; i++) {
            voxels[i] = kinds[random.nextInt(kinds.length)].id();
        }
        byte[] coarser = new byte[18 * 18 * 18];
        for (int y = 0; y < 18; y++) {
            for (int z = 0; z < 18; z++) {
                System.arraycopy(voxels, (y * 34 + z) * 34, coarser, (y * 18 + z) * 18, 18);
            }
        }
        GreedyMesher mesher = new GreedyMesher();
        mesher.setCoarser(coarser);
        ChunkMeshData near = mesher.mesh(airAround(Chunk.uniform(0, 0, 0, VoxelType.AIR)));
        System.arraycopy(voxels, 0, mesher.borderedBuffer(), 0, voxels.length);
        SectionedMeshData distant = mesher.meshOctants();

        // The chunk is the coarse one's lowest octant; past its +x side lies octant 1.
        int[] drawn = new int[32 * 32];
        countFaces(near.vertices(), near.borderStart()[0], near.borderStart()[1], 32, 1, drawn);
        countFaces(distant.vertices(), distant.opaqueStart()[1], distant.opaqueStart()[2], 16, 2, drawn);
        for (int y = 0; y < 32; y++) {
            for (int z = 0; z < 32; z++) {
                int beyond = coarser[((y / 2 + 1) * 18 + z / 2 + 1) * 18 + 17] & 0xFF;
                assertEquals(beyond == VoxelType.AIR.id() ? 0 : 1, drawn[y * 32 + z], "faces at y " + y + ", z " + z);
            }
        }
    }

    /** Counts, per block of the plane {@code x}, the quads of {@code [from, to)} in it that face -x. */
    private static void countFaces(int[] v, int from, int to, int x, int scale, int[] drawn) {
        for (int q = from; q < to; q++) {
            int loY = 255, hiY = 0, loZ = 255, hiZ = 0;
            boolean inPlane = true;
            for (int c = 0; c < 4; c++) {
                int p = v[q * ChunkMeshData.INTS_PER_QUAD + 2 * c];
                inPlane &= p >>> 24 == 1 && (p & 0xFF) == x;
                loY = Math.min(loY, (p >> 8) & 0xFF);
                hiY = Math.max(hiY, (p >> 8) & 0xFF);
                loZ = Math.min(loZ, (p >> 16) & 0xFF);
                hiZ = Math.max(hiZ, (p >> 16) & 0xFF);
            }
            for (int y = loY * scale; inPlane && y < hiY * scale; y++) {
                for (int z = loZ * scale; z < hiZ * scale; z++) {
                    drawn[y * 32 + z]++;
                }
            }
        }
    }

    @Test
    void waterStandingHigherThanCoarserWaterIsClosedAtTheSidesOnly() {
        byte[] full = new byte[Chunk.VOLUME];
        Arrays.fill(full, VoxelType.WATER.id());
        Chunk[] lake = new Chunk[27];
        Arrays.fill(lake, Chunk.uniform(0, 0, 0, VoxelType.WATER));
        lake[13] = Chunk.fromBlocks(0, 0, 0, full);
        GreedyMesher mesher = new GreedyMesher();
        mesher.setCoarser(coarserOf(VoxelType.AIR));
        ChunkMeshData above = mesher.mesh(lake);
        Chunk[] air = new Chunk[27];
        Arrays.fill(air, Chunk.uniform(0, 0, 0, VoxelType.AIR));
        mesher.setCoarser(coarserOf(VoxelType.WATER));
        ChunkMeshData below = mesher.mesh(air);
        mesher.setCoarser(coarserOf(VoxelType.WATER));
        ChunkMeshData level = mesher.mesh(lake);
        for (int face = 0; face < 6; face++) {
            // A sheet lying on a surface would look like a bed right under it, and draw the lake as foam.
            int sheets = face == 2 || face == 3 ? 0 : 1;
            assertEquals(sheets, side(above, face), "water beside open coarse terrain, side " + face);
            assertEquals(sheets, side(below, face), "open space beside coarse water, side " + face);
            assertEquals(0, side(level, face), "water meets water on side " + face);
        }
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

    @Test
    void waterCornersJoinSmallStepsOnly() {
        int none = Integer.MIN_VALUE;
        // Level water: the corner stays on the block's top.
        assertEquals(4 * 10, GreedyMesher.waterCorner(new int[]{10, 10, 10, 10}, 10));
        // A step of one down to two lower columns: halfway.
        assertEquals(4 * 10 + 2, GreedyMesher.waterCorner(new int[]{11, 11, 10, 10}, 11));
        assertEquals(4 * 10 + 2, GreedyMesher.waterCorner(new int[]{11, 11, 10, 10}, 10));
        // A drop of five is a cliff: each side keeps its own height.
        assertEquals(4 * 15, GreedyMesher.waterCorner(new int[]{15, 15, 10, 10}, 15));
        assertEquals(4 * 10, GreedyMesher.waterCorner(new int[]{15, 15, 10, 10}, 10));
        // Banks don't count.
        assertEquals(4 * 12, GreedyMesher.waterCorner(new int[]{12, none, none, none}, 12));
        // Down steep steps the corner stays over the bed of the highest, a block under its surface.
        assertEquals(4 * 14 - 3, GreedyMesher.waterCorner(new int[]{14, 12, 12, 10}, 14));
        assertEquals(4 * 14 - 3, GreedyMesher.waterCorner(new int[]{14, 12, 12, 10}, 10));
    }

    @Test
    void poolsOnBothSidesOfAWallStayLevel() {
        // Two pools one block apart in height that touch at a corner only, where the wall between them is.
        Chunk chunk = Chunk.uniform(0, 0, 0, VoxelType.AIR);
        for (int x = 4; x < 12; x++) {
            for (int z = 4; z < 12; z++) {
                boolean low = x < 8 && z < 8;
                boolean high = x >= 8 && z >= 8;
                for (int y = 0; y < 8; y++) {
                    chunk.set(x, y, z, (low && y >= 5 || high && y >= 6 ? y < (low ? 6 : 7) ? VoxelType.WATER : VoxelType.AIR : VoxelType.STONE).id());
                }
            }
        }
        ChunkMeshData mesh = new GreedyMesher().mesh(airAround(chunk));
        assertEquals(0, lifted(mesh), "with a wall on both sides of the corner");
        // Take the wall away on one side of it, and they are one water that steps down.
        for (int y = 5; y < 8; y++) {
            chunk.set(8, y, 7, VoxelType.AIR.id());
        }
        chunk.set(8, 5, 7, VoxelType.WATER.id());
        assertTrue(lifted(new GreedyMesher().mesh(airAround(chunk))) > 0, "round one side");
    }

    /** How many corners of water tops are off their block's top. */
    private static int lifted(ChunkMeshData mesh) {
        int[] v = mesh.vertices();
        int start = mesh.allOpaqueQuads() * ChunkMeshData.INTS_PER_QUAD;
        int n = 0;
        for (int q = start; q < start + mesh.transparentQuads() * ChunkMeshData.INTS_PER_QUAD; q += 2) {
            n += v[q] >>> 24 == 2 && v[q + 1] >>> 24 != 0 ? 1 : 0;
        }
        return n;
    }

    @Test
    void aStreamSteppingDownSlopesWithoutItsStepFace() {
        // Water one deep on two levels of ground, stepping down by one at x = 10.
        Chunk chunk = Chunk.uniform(0, 0, 0, VoxelType.AIR);
        for (int x = 4; x < 16; x++) {
            for (int z = 4; z < 8; z++) {
                int ground = x < 10 ? 6 : 5;
                for (int y = 0; y < ground; y++) {
                    chunk.set(x, y, z, VoxelType.STONE.id());
                }
                chunk.set(x, ground, z, VoxelType.WATER.id());
            }
        }
        ChunkMeshData mesh = new GreedyMesher().mesh(airAround(chunk));
        int[] v = mesh.vertices();
        int start = mesh.allOpaqueQuads() * ChunkMeshData.INTS_PER_QUAD;
        boolean lifted = false;
        for (int q = start; q < start + mesh.transparentQuads() * ChunkMeshData.INTS_PER_QUAD; q += 2) {
            int face = v[q] >>> 24;
            int x = v[q] & 0xFF;
            int y = (v[q] >>> 8) & 0xFF;
            int lift = (byte) (v[q + 1] >>> 24);
            // No face of the upper water looks out over the lower, at x = 10, between y 6 and 7.
            if (face == 1 && x == 10 && y >= 6 && y <= 7) {
                int z = (v[q] >>> 16) & 0xFF;
                assertFalse(z >= 4 && z <= 8, "a step face at z " + z);
            }
            if (face == 2 && x == 10) {
                // Both levels meet halfway: 7 - 0.5 from above, 6 + 0.5 from below.
                assertEquals(26, 4 * y + lift, "corner at x 10");
                lifted = true;
            }
        }
        assertTrue(lifted, "the step's corners are lifted or lowered");
    }
}
