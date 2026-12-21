package com.example.abyss.world.water;

import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaterFlowTest {

    /**
     * Stone below y = 10. A pond (x 0..4, z 0..4) cut into it, y 6..9, full of water, and a
     * stone wall at x = 5 between it and a ledge of open air at y 10, whose floor is y = 9.
     */
    private static World world() {
        World world = new World();
        for (int cx = -1; cx <= 1; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                world.putChunk(Chunk.uniform(cx, 0, cz, VoxelType.AIR));
                world.putChunk(Chunk.uniform(cx, -1, cz, VoxelType.STONE));
            }
        }
        for (int x = -10; x < 30; x++) {
            for (int z = -10; z < 30; z++) {
                for (int y = 0; y < 10; y++) {
                    world.setBlock(x, y, z, VoxelType.STONE);
                }
            }
        }
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                for (int y = 6; y < 10; y++) {
                    world.setBlock(x, y, z, VoxelType.WATER);
                }
            }
        }
        return world;
    }

    private static void run(WaterFlow flow, int steps) {
        for (int i = 0; i < steps && !flow.asleep(); i++) {
            flow.step();
        }
    }

    @Test
    void aChannelFillsDownAndAlong() {
        World world = world();
        WaterFlow flow = new WaterFlow(world);
        // A trench from the pond out along x, y 8..9, ten blocks long.
        for (int x = 5; x < 15; x++) {
            for (int y = 8; y < 10; y++) {
                world.setBlock(x, y, 2, VoxelType.AIR);
                flow.wake(x, y, 2);
            }
        }
        run(flow, 200);
        assertTrue(flow.asleep(), "settles");
        assertEquals(VoxelType.WATER.id(), world.getBlock(5, 8, 2), "the trench next to the pond fills");
        assertEquals(VoxelType.WATER.id(), world.getBlock(10, 8, 2), "and along it");
        assertEquals(VoxelType.AIR.id(), world.getBlock(14, 8, 2), "but only so far");
    }

    @Test
    void waterFallsIntoAShaftAndDrainsWhenItIsPlugged() {
        World world = world();
        WaterFlow flow = new WaterFlow(world);
        // A shaft under the pond's floor, 5 deep.
        for (int y = 1; y < 6; y++) {
            world.setBlock(2, y, 2, VoxelType.AIR);
            flow.wake(2, y, 2);
        }
        run(flow, 100);
        assertEquals(VoxelType.WATER.id(), world.getBlock(2, 3, 2), "a shaft with a floor fills up");
        assertTrue(flow.flowing() >= 5);
        // Plug the top of the shaft: what is below runs dry.
        world.setBlock(2, 5, 2, VoxelType.STONE);
        flow.wake(2, 5, 2);
        run(flow, 100);
        assertTrue(flow.asleep());
        assertEquals(VoxelType.AIR.id(), world.getBlock(2, 3, 2), "drained");
        assertEquals(0, flow.flowing());
    }

    @Test
    void waterPouringOverAnEdgeFalls() {
        World world = world();
        WaterFlow flow = new WaterFlow(world);
        // A cave beside the pond: its wall at x = 5 opened at y 9, the floor beyond gone to y 3.
        world.setBlock(5, 9, 2, VoxelType.AIR);
        flow.wake(5, 9, 2);
        for (int y = 3; y < 10; y++) {
            for (int z = 0; z < 5; z++) {
                world.setBlock(6, y, z, VoxelType.AIR);
                flow.wake(6, y, z);
            }
        }
        run(flow, 5);
        assertEquals(VoxelType.WATER.id(), world.getBlock(5, 9, 2), "through the gap");
        assertEquals(VoxelType.FALLING_WATER.id(), world.getBlock(6, 8, 2), "over the edge and down");
        run(flow, 300);
        assertTrue(flow.asleep());
        assertEquals(VoxelType.WATER.id(), world.getBlock(6, 3, 0), "the pit beyond fills up");
        assertEquals(VoxelType.WATER.id(), world.getBlock(6, 8, 2));
    }

    @Test
    void packsNegativeCoordinates() {
        long p = WaterFlow.pack(-123, -9000, 456);
        assertEquals(-123, WaterFlow.unpackX(p));
        assertEquals(-9000, WaterFlow.unpackY(p));
        assertEquals(456, WaterFlow.unpackZ(p));
    }
}
