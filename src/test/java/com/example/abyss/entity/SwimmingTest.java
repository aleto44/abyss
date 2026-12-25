package com.example.abyss.entity;

import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SwimmingTest {

    private static final float DT = 1f / 60f;

    /** A pool: stone floor at y = -10, water up to y = 10 (its top at 10), air above. */
    private static World pool() {
        World world = new World();
        for (int cx = -1; cx <= 1; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                world.putChunk(Chunk.uniform(cx, -1, cz, VoxelType.WATER));
                world.putChunk(Chunk.uniform(cx, 0, cz, VoxelType.AIR));
                world.putChunk(Chunk.uniform(cx, 1, cz, VoxelType.AIR));
            }
        }
        for (int x = -20; x < 20; x++) {
            for (int z = -20; z < 20; z++) {
                world.setBlock(x, -10, z, VoxelType.STONE);
                for (int y = 0; y < 10; y++) {
                    world.setBlock(x, y, z, VoxelType.WATER);
                }
            }
        }
        return world;
    }

    @Test
    void aBodyDroppedInFloatsWithItsHeadOut() {
        World world = pool();
        Player p = new Player(0.5, 20, 0.5);
        PlayerInput input = new PlayerInput();
        for (int i = 0; i < 60 * 15; i++) {
            p.tick(world, input, DT);
        }
        float under = Swimming.submersion(10f, p.y, Player.HEIGHT);
        assertEquals(Swimming.FLOATS_AT, under, 0.08f, "floats at y " + p.y);
        assertTrue(Math.abs(p.vy) < 0.3f, "settled: " + p.vy);
        assertTrue(p.y + Player.EYE_HEIGHT > 10.0, "eyes above the water");
    }

    @Test
    void swimmingIsSlowerThanWalking() {
        World world = pool();
        Player p = new Player(0.5, 8.7, 0.5);
        PlayerInput input = new PlayerInput();
        input.forward = 1f;
        for (int i = 0; i < 60 * 3; i++) {
            p.tick(world, input, DT);
        }
        float speed = (float) Math.sqrt(p.vx * p.vx + p.vz * p.vz);
        assertTrue(speed > 2.5f && speed < 4f, "swim speed " + speed);
    }

    @Test
    void inIronTheyGoToTheBottomAndWalkThere() {
        World world = pool();
        Player p = new Player(0.5, 8.7, 0.5);
        p.gifts.sinks = com.example.abyss.life.Armor.PLATES.sinks();
        PlayerInput input = new PlayerInput();
        input.jump = true; // with all they have
        for (int i = 0; i < 60 * 3; i++) {
            p.tick(world, input, DT);
        }
        assertTrue(p.y < 8 && p.y > 4, "strokes only slow it: " + p.y);
        input.jump = false;
        for (int i = 0; i < 60 * 10; i++) {
            p.tick(world, input, DT);
        }
        assertEquals(-9, p.y, 0.1);
        input.forward = 1;
        for (int i = 0; i < 60; i++) {
            p.tick(world, input, DT);
        }
        assertTrue(p.x > 1.5, "they get on: " + p.x);
        input.jump = true;
        double top = p.y;
        for (int i = 0; i < 60; i++) {
            p.tick(world, input, DT);
            top = Math.max(top, p.y);
        }
        assertTrue(top > -8 + 0.05 && top < -6.5, "up a block, and no more: " + top);
    }

    @Test
    void spaceSwimsUpAndCtrlDives() {
        World world = pool();
        Player p = new Player(0.5, 2, 0.5);
        PlayerInput input = new PlayerInput();
        input.descend = true;
        for (int i = 0; i < 60; i++) {
            p.tick(world, input, DT);
        }
        assertTrue(p.y < 1.0, "dived to " + p.y);
        input.descend = false;
        input.jump = true;
        double from = p.y;
        for (int i = 0; i < 60; i++) {
            p.tick(world, input, DT);
        }
        assertTrue(p.y > from + 1.5, "swam up to " + p.y);
    }

    @Test
    void aCoatFullOfWaterMakesItHarderAndNotHopeless() {
        World world = pool();
        double[] up = new double[2];
        for (int k = 0; k < 2; k++) {
            Player p = new Player(0.5, 0.2, 0.5);
            p.gifts.drags = k;
            PlayerInput input = new PlayerInput();
            input.jump = true;
            for (int i = 0; i < 30; i++) {
                p.tick(world, input, DT);
            }
            up[k] = p.y;
        }
        assertTrue(up[1] > 0.4 && up[1] < up[0] - 0.2, "in half a second " + up[0] + " and soaked " + up[1]);
    }
}
