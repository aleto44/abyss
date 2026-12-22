package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The forest seen from afar is the one that is there. */
class DistantForestTest {

    private static final int SIZE = VoxelData.SIZE;

    /** A chunk of Forest Depths full of crowns: x, y, z in chunks. */
    private static int[] forestChunk(ProceduralGenerator generator) {
        int[] best = null;
        int most = 0;
        for (int cy = Math.floorDiv(Layer.FOREST_DEPTHS.getYStart(), SIZE) - 6; cy < Math.floorDiv(Layer.FOREST_DEPTHS.getYStart(), SIZE); cy++) {
            for (int cx = 6; cx < 28; cx++) {
                int n = count(generator.generateChunk(cx, cy, 2).getBlocks(), VoxelType.LEAVES);
                if (n > most) {
                    most = n;
                    best = new int[]{cx, cy, 2};
                }
            }
        }
        assertTrue(most > 500, "no forest along +x: " + most);
        return best;
    }

    @Test
    void treesStandInDistantTerrainWhereTheyStandNear() {
        ProceduralGenerator generator = new ProceduralGenerator(42L);
        int[] at = forestChunk(generator);
        byte[] near = generator.generateChunk(at[0], at[1], at[2]).getBlocks();
        byte[] out = new byte[34 * 34 * 34];
        for (int stride : new int[]{2, 4, 8}) {
            int size = SIZE * stride;
            int bx = Math.floorDiv(at[0] * SIZE, size) * size;
            int by = Math.floorDiv(at[1] * SIZE, size) * size;
            int bz = Math.floorDiv(at[2] * SIZE, size) * size;
            new IslandProcessor(42L).sample(bx, by, bz, stride, 34, 0, 34, out);
            int leaves = 0;
            int shown = 0;
            for (int i = 0; i < near.length; i++) {
                if (near[i] == VoxelType.LEAVES.id()) {
                    leaves++;
                    int a = (at[0] * SIZE + (i & 31) - bx) / stride + 1;
                    int b = (at[2] * SIZE + (i >> 5 & 31) - bz) / stride + 1;
                    int c = (at[1] * SIZE + (i >> 10) - by) / stride + 1;
                    // In its voxel or one touching it: coarse voxels can only trace a crown roughly.
                    boolean crown = false;
                    for (int k = 0; k < 27 && !crown; k++) {
                        int j = ((c + k / 9 - 1) * 34 + b + k / 3 % 3 - 1) * 34 + a + k % 3 - 1;
                        crown = out[j] == VoxelType.LEAVES.id();
                    }
                    shown += crown ? 1 : 0;
                }
            }
            System.out.printf("stride %d: %d of %d leaves of a forest chunk lie in a distant crown%n", stride, shown, leaves);
            assertTrue(shown > leaves * 0.8f, "the forest at stride " + stride + " is another one");
        }
    }

    @Test
    void theFurthestTerrainKeepsACanopy() {
        ProceduralGenerator generator = new ProceduralGenerator(42L);
        int[] at = forestChunk(generator);
        byte[] out = new byte[34 * 34 * 34];
        int size = SIZE * 16;
        new IslandProcessor(42L).sample(Math.floorDiv(at[0] * SIZE, size) * size, Math.floorDiv(at[1] * SIZE, size) * size,
                Math.floorDiv(at[2] * SIZE, size) * size, 16, 34, 0, 34, out);
        assertTrue(count(out, VoxelType.LEAVES) > 100, "no forest at stride 16");
    }

    private static int count(byte[] blocks, VoxelType type) {
        int n = 0;
        for (byte b : blocks) {
            n += b == type.id() ? 1 : 0;
        }
        return n;
    }
}
