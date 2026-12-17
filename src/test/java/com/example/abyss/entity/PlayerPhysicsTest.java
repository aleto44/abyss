package com.example.abyss.entity;

import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlayerPhysicsTest {

    /** Air world around the origin with a stone floor at y = 0 (top surface at y = 1). */
    private static World flatWorld() {
        World world = new World();
        for (int cx = -1; cx <= 1; cx++) {
            for (int cy = -1; cy <= 1; cy++) {
                for (int cz = -1; cz <= 1; cz++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, VoxelType.AIR));
                }
            }
        }
        for (int x = -20; x < 20; x++) {
            for (int z = -20; z < 20; z++) {
                world.setBlock(x, 0, z, VoxelType.STONE);
            }
        }
        return world;
    }

    private static void run(Player player, World world, PlayerInput input, int ticks) {
        for (int i = 0; i < ticks; i++) {
            player.tick(world, input, 1f / 60f);
        }
    }

    @Test
    void fallsAndLandsOnFloor() {
        World world = flatWorld();
        Player player = new Player(0.5, 10, 0.5);
        run(player, world, new PlayerInput(), 180);
        assertEquals(1.0, player.y, 1e-6);
        assertTrue(player.onGround);
    }

    @Test
    void wallStopsHorizontalMovement() {
        World world = flatWorld();
        for (int y = 1; y <= 3; y++) {
            for (int z = -5; z <= 5; z++) {
                world.setBlock(3, y, z, VoxelType.STONE);
            }
        }
        Player player = new Player(0.5, 1, 0.5);
        player.yaw = 0;
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        run(player, world, input, 120);
        assertEquals(3 - Player.HALF_WIDTH, player.x, 1e-6);
    }

    @Test
    void walksUpOneBlockStepsWithoutJumping() {
        World world = flatWorld();
        for (int z = -5; z <= 5; z++) {
            for (int x = 2; x < 15; x++) {
                world.setBlock(x, 1, z, VoxelType.STONE);
            }
            for (int x = 5; x < 15; x++) {
                world.setBlock(x, 2, z, VoxelType.STONE);
            }
        }
        Player player = new Player(0.5, 1, 0.5);
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        run(player, world, input, 120);
        assertEquals(3.0, player.y, 1e-6, "on top of the second step");
        assertTrue(player.x > 6);
        run(player, world, new PlayerInput(), 60);
        assertEquals(0f, player.stepOffset, 1e-3f, "the camera has caught up");
    }

    @Test
    void doesNotWalkUpTwoBlockWall() {
        World world = flatWorld();
        for (int z = -5; z <= 5; z++) {
            for (int y = 1; y <= 2; y++) {
                world.setBlock(3, y, z, VoxelType.STONE);
            }
        }
        Player player = new Player(0.5, 1, 0.5);
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        run(player, world, input, 120);
        assertEquals(1.0, player.y, 1e-6);
        assertEquals(3 - Player.HALF_WIDTH, player.x, 1e-6);
    }

    @Test
    void canJumpOntoOneBlockStep() {
        World world = flatWorld();
        for (int z = -5; z <= 5; z++) {
            for (int x = 2; x < 10; x++) {
                world.setBlock(x, 1, z, VoxelType.STONE);
            }
        }
        Player player = new Player(0.5, 1, 0.5);
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        input.jump = true;
        run(player, world, input, 10);
        input.jump = false;
        run(player, world, input, 80);
        assertEquals(2.0, player.y, 1e-6, "standing on top of the step");
        assertTrue(player.x > 2);
    }

    @Test
    void doesNotMoveWhileChunksAreMissing() {
        World world = new World();
        Player player = new Player(0.5, 10, 0.5);
        run(player, world, new PlayerInput(), 60);
        assertEquals(10.0, player.y, 1e-9);
        assertTrue(player.waitingForChunks);
    }

    @Test
    void raycastHitsFloorFromAbove() {
        World world = flatWorld();
        BlockRaycast.Hit hit = BlockRaycast.cast(world, 0.5, 2.6, 0.5, 0, -1, 0, 7);
        assertNotNull(hit);
        assertEquals(0, hit.y());
        assertEquals(1, hit.normalY());
        assertNull(BlockRaycast.cast(world, 0.5, 2.6, 0.5, 0, 1, 0, 7), "nothing above");
    }
}
