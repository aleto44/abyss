package com.example.abyss.entity;

import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CameraBoomTest {

    /** Air around the origin. */
    private static World airWorld() {
        World world = new World();
        for (int cx = -1; cx <= 1; cx++) {
            for (int cy = -1; cy <= 1; cy++) {
                for (int cz = -1; cz <= 1; cz++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, VoxelType.AIR));
                }
            }
        }
        return world;
    }

    @Test
    void fullLengthInTheOpen() {
        assertEquals(CameraBoom.LENGTH, CameraBoom.clearLength(airWorld(), 0.5, 5.5, 0.5, -1, 0, 0), 1e-6);
    }

    @Test
    void stopsShortOfAWallBehind() {
        World world = airWorld();
        for (int y = 0; y < 10; y++) {
            for (int z = -3; z <= 3; z++) {
                world.setBlock(-2, y, z, VoxelType.STONE); // its face towards the eyes is at x = -1
            }
        }
        float length = CameraBoom.clearLength(world, 0.5, 5.5, 0.5, -1, 0, 0);
        // The box's back face may come up to the wall: 1.5 to the wall, less the box's half size.
        assertEquals(1.5 - CameraBoom.RADIUS, length, 0.051);
        assertTrue(length <= 1.5 - CameraBoom.RADIUS + 1e-6);
    }

    @Test
    void keepsTheBoxClearOfRockBesideTheLine() {
        World world = airWorld();
        // A block just beside the line of sight, which a thin ray would pass.
        world.setBlock(-2, 6, 0, VoxelType.STONE);
        float length = CameraBoom.clearLength(world, 0.5, 5.9, 0.5, -1, 0, 0);
        assertTrue(length < 2.5, "pulled in before the block: " + length);
    }

    @Test
    void pullsInAtOnceAndEasesBackOut() {
        World world = airWorld();
        CameraBoom boom = new CameraBoom();
        world.setBlock(-1, 5, 0, VoxelType.STONE);
        float near = boom.update(world, 0.5, 5.5, 0.5, -1, 0, 0, 1f / 60f);
        assertTrue(near < 0.5f, "in at once: " + near);
        world.setBlock(-1, 5, 0, VoxelType.AIR);
        float next = boom.update(world, 0.5, 5.5, 0.5, -1, 0, 0, 1f / 60f);
        assertTrue(next > near && next < 1f, "out gradually: " + next);
        for (int i = 0; i < 120; i++) {
            next = boom.update(world, 0.5, 5.5, 0.5, -1, 0, 0, 1f / 60f);
        }
        assertEquals(CameraBoom.LENGTH, next, 0.01);
    }

    @Test
    void fullLengthWhenTheEyesAreInRock() {
        World world = airWorld();
        world.setBlock(0, 5, 0, VoxelType.STONE);
        assertEquals(CameraBoom.LENGTH, CameraBoom.clearLength(world, 0.5, 5.5, 0.5, -1, 0, 0), 1e-6);
    }

    @Test
    void overlapIsNotTouching() {
        World world = airWorld();
        world.setBlock(1, 0, 0, VoxelType.STONE);
        assertFalse(Body.overlapsSolid(world, 0, 0, 0, 1, 1, 1), "sharing a face");
        assertTrue(Body.overlapsSolid(world, 0.5, 0, 0, 1.5, 1, 1));
    }
}
