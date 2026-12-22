package com.example.abyss.world.mesh;

import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Distant terrain is dark where it is closed in, as near blocks are, and nowhere else. */
class DistantDarknessTest {

    private static final int P = 34;
    private static final byte STONE = (byte) VoxelType.STONE.ordinal();

    @Test
    void aDeepHoleIsDarkInDistantTerrainAndTheGroundRoundItIsNot() {
        for (int stride : new int[]{2, 4}) {
            int[] dark = darkness(stride);
            assertTrue(dark[0] > 200, "the hole's floor at " + stride + "-block voxels is only " + dark[0] + " dark");
            assertEquals(0, dark[1], "open ground at " + stride + "-block voxels");
        }
    }

    @Test
    void theFurthestTerrainIsFullyLit() {
        assertEquals(0, darkness(8)[0]);
    }

    /** Darkness, 0 to 252, of the floor of a hole 2 voxels wide and 14 deep in flat ground, and of the ground. */
    private static int[] darkness(int stride) {
        GreedyMesher mesher = new GreedyMesher();
        byte[] own = mesher.borderedBuffer();
        Arrays.fill(own, (byte) 0);
        for (int y = 0; y < P; y++) {
            for (int z = 0; z < P; z++) {
                for (int x = 0; x < P; x++) {
                    boolean hole = y > 6 && x >= 17 && x < 19 && z >= 17 && z < 19;
                    own[(y * P + z) * P + x] = y <= 20 && !hole ? STONE : 0;
                }
            }
        }
        int margin = ProceduralGenerator.aroundMargin(stride);
        int wide = 16 + 2 * margin;
        byte[] around = new byte[32 * 32 * 32];
        Arrays.fill(around, 0, (margin + 10) * wide * wide, STONE);
        // High above the land, where the sun reaches.
        mesher.setAround(around, margin, stride, 0, 4096, 0);
        SectionedMeshData mesh = mesher.meshOctants();
        int[] v = mesh.vertices();
        int[] dark = {-1, 0};
        for (int i = 0; i < mesh.opaqueQuads() * ChunkMeshData.INTS_PER_QUAD; i += ChunkMeshData.INTS_PER_VERTEX) {
            int y = v[i] >> 8 & 0xFF;
            int level = v[i + 1] >> 16 & 0xFF;
            if (v[i] >>> 24 == 2 && y == 6) {
                dark[0] = Math.max(dark[0], level);
            } else if (v[i] >>> 24 == 2 && y == 20) {
                dark[1] = Math.max(dark[1], level);
            }
        }
        return dark;
    }
}
