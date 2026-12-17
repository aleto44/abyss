package com.example.abyss.world.mesh;

import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpennessTest {

    private static final int S = Chunk.SIZE;

    private static int index(int x, int y, int z) {
        return ((y + 1) * (S + 2) + (z + 1)) * (S + 2) + (x + 1);
    }

    /** 27 chunks of one block, with the centre replaced. */
    private static Chunk[] around(Chunk centre, VoxelType rest) {
        Chunk[] n = new Chunk[27];
        for (int i = 0; i < 27; i++) {
            n[i] = Chunk.uniform(i % 3 - 1, i / 9 - 1, (i / 3) % 3 - 1, rest);
        }
        n[13] = centre;
        return n;
    }

    @Test
    void closedPocketSeesNothingEvenWithOpenSpaceNearby() {
        byte[] blocks = new byte[Chunk.VOLUME];
        java.util.Arrays.fill(blocks, VoxelType.STONE.id());
        for (int y = 15; y <= 17; y++) {
            for (int z = 15; z <= 17; z++) {
                for (int x = 15; x <= 17; x++) {
                    blocks[Chunk.index(x, y, z)] = VoxelType.AIR.id();
                }
            }
        }
        Openness openness = new Openness();
        openness.reset(around(Chunk.fromBlocks(0, 0, 0, blocks), VoxelType.AIR));
        assertEquals(0f, openness.at(index(16, 16, 16), 1f));
    }

    @Test
    void openGroundIsOpenEnough() {
        byte[] blocks = new byte[Chunk.VOLUME];
        for (int y = 0; y < 10; y++) {
            for (int z = 0; z < S; z++) {
                for (int x = 0; x < S; x++) {
                    blocks[Chunk.index(x, y, z)] = VoxelType.STONE.id();
                }
            }
        }
        Openness openness = new Openness();
        Chunk[] n = around(Chunk.fromBlocks(0, 0, 0, blocks), VoxelType.AIR);
        for (int i = 0; i < 9; i++) {
            n[i] = Chunk.uniform(0, -1, 0, VoxelType.STONE);
        }
        // A flat floor hides the lower half and grazes the horizontal rays: the 9 upward escape.
        openness.reset(n);
        float open = openness.at(index(16, 10, 16), 1f);
        assertTrue(open > GreedyMesher.OPEN_ENOUGH, "open ground was " + open);
        assertEquals(1f, GreedyMesher.opennessLight(open));
    }
}
