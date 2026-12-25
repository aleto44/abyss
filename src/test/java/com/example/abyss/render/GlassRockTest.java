package com.example.abyss.render;

import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a Rock-sight Lantern's light is told of the rock round it. */
class GlassRockTest {

    @Test
    void itKnowsWhatIsRockWhatIsOpenAndWhatIsWet() {
        World world = new World();
        for (int cx = -1; cx <= 0; cx++) {
            for (int cy = -1; cy <= 0; cy++) {
                for (int cz = -1; cz <= 0; cz++) {
                    if (cx < 0 || cy < 0 || cz < 0) {
                        world.putChunk(Chunk.uniform(cx, cy, cz, VoxelType.BASALT));
                    }
                }
            }
        }
        world.setBlock(-3, -2, -1, VoxelType.AIR);
        world.setBlock(-3, -3, -1, VoxelType.WATER);
        world.setBlock(-3, -4, -1, VoxelType.LAVA);
        world.setBlock(-3, -5, -1, VoxelType.VINE);
        byte[] box = new byte[32 * 32 * 32];
        GlassRock.fill(world, -16, -16, -16, box);
        assertEquals(0, at(box, -3, -2, -1));
        assertEquals(VoxelType.WATER.id(), at(box, -3, -3, -1));
        assertEquals(VoxelType.LAVA.id(), at(box, -3, -4, -1));
        assertEquals(0, at(box, -3, -5, -1), "one sees through a vine as it is");
        assertEquals(VoxelType.BASALT.id(), at(box, -4, -2, -1));
        assertEquals(VoxelType.BASALT.id(), at(box, 15, 15, -16));
        assertEquals(VoxelType.STONE.id(), at(box, 15, 15, 15), "what isn't there yet is taken for rock, not for a cave");
    }

    private static byte at(byte[] box, int x, int y, int z) {
        return box[((z + 16) * 32 + y + 16) * 32 + x + 16];
    }

    @Test
    void rockTurnsToGlassAndWhatIsBuiltOrGrownDoesNot() {
        for (VoxelType t : new VoxelType[]{VoxelType.STONE, VoxelType.BASALT, VoxelType.WINDSTONE, VoxelType.DIRT, VoxelType.RUBBLE}) {
            assertTrue(GlassRock.glassy(t.ordinal()), t + "");
        }
        for (VoxelType t : new VoxelType[]{VoxelType.AIR, VoxelType.WATER, VoxelType.LAVA, VoxelType.WOOD, VoxelType.BARK, VoxelType.FINE}) {
            assertFalse(GlassRock.glassy(t.ordinal()), t + "");
        }
    }
}
