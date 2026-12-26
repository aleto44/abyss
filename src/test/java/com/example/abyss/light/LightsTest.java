package com.example.abyss.light;

import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How lit a place is, and by what: over an open floor with a wall across it at x = 8. */
class LightsTest {

    private final World world = new World();
    private final Lights.Lit lit = new Lights.Lit();
    private Lights lights;

    @BeforeEach
    void make() {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                for (int y = -1; y <= 1; y++) {
                    world.putChunk(Chunk.uniform(x, y, z, y < 0 ? VoxelType.STONE : VoxelType.AIR));
                }
            }
        }
        for (int z = -30; z < 30; z++) {
            for (int y = 0; y < 12; y++) {
                world.setBlock(8, y, z, VoxelType.STONE);
            }
        }
        lights = new Lights(world, null, null);
    }

    private float level(double x, double y, double z) {
        return lights.at(x, y, z, lit).level;
    }

    /** One that moves, as the frame after sees it. */
    private void shine(double x, double y, double z, float far, Object by) {
        lights.begin();
        lights.moving(x, y, z, 1, 0.6f, 0.3f, far, by);
        lights.begin();
    }

    @Test
    void aLightThatMovesIsStrongNearAndGoneAtItsReach() {
        shine(0.5, 1.5, 0.5, 16, "torch");
        float near = level(2.5, 1.5, 0.5);
        float off = level(-7.5, 1.5, 0.5);
        assertTrue(near > off && off > 0.02f, near + " and " + off);
        assertEquals("torch", lit.by);
        assertEquals(0, level(-17.5, 1.5, 0.5));
        assertEquals(null, lit.by);
    }

    @Test
    void nothingShinesThroughAWall() {
        shine(5.5, 1.5, 0.5, 20, "torch");
        assertTrue(level(2.5, 1.5, 0.5) > 0.2f);
        assertEquals(0, level(11.5, 1.5, 0.5));
        assertFalse(lights.clear(5.5, 1.5, 0.5, 11.5, 1.5, 0.5));
        world.setBlock(8, 1, 0, VoxelType.AIR);
        assertTrue(lights.clear(5.5, 1.5, 0.5, 11.5, 1.5, 0.5), "but through a hole in it");
        assertTrue(level(11.5, 1.5, 0.5) > 0.02f);
    }

    @Test
    void theStrongestIsNamed() {
        lights.begin();
        lights.moving(0.5, 1.5, 0.5, 1, 0.6f, 0.3f, 14, "one");
        lights.moving(4.5, 1.5, 0.5, 1, 0.6f, 0.3f, 14, "other");
        lights.begin();
        level(1.5, 1.5, 0.5);
        assertEquals("one", lit.by);
        level(4.5, 1.5, 2.5);
        assertEquals("other", lit.by);
    }

    @Test
    void whatIsCarriedShinesFarOffOnlyInTheDark() {
        lights.begin();
        lights.carried(400, 1.5, 0.5, 1, 0.6f, 0.3f, 13, 0, "by day");
        assertEquals(0, lights.chosen(0, 0, 0));
        lights.begin();
        lights.carried(400, 1.5, 0.5, 1, 0.6f, 0.3f, 13, 1, "by night");
        assertEquals(1, lights.chosen(0, 0, 0));
        assertTrue(lights.colours[0] > 1);
        lights.begin();
        for (int i = 0; i < 40; i++) {
            lights.moving(i, 1.5, 0.5, 1, 0.6f, 0.3f, 13, "glowing close by");
        }
        lights.carried(1500, 1.5, 0.5, 1, 0.6f, 0.3f, 13, 1, "by night");
        int n = lights.chosen(0, 0, 0);
        assertEquals(1500, lights.places[(n - 1) * 4], "what glows close by doesn't put it out");
        assertTrue(lights.colours[(n - 1) * 3] > 1);
        lights.begin();
        lights.carried(50, 1.5, 0.5, 1, 0.6f, 0.3f, 13, 0, "by day, near");
        assertEquals(1, lights.chosen(0, 0, 0));
    }

    @Test
    void aLampIsOnlyToldOfWhileItBurns() {
        Lamp lamp = lights.add(0.5, 2.5, 0.5, 1, 0.7f, 0.4f, 15);
        lamp.by = "lamp";
        List<Object> seen = new ArrayList<>();
        lights.light(lamp, true);
        lights.around(0, 0, 0, 20, (x, y, z, far, strong, by) -> seen.add(by));
        assertEquals(List.of((Object) "lamp"), seen);
        assertSame("lamp", seen.getFirst());
        lights.light(lamp, false);
        seen.clear();
        lights.around(0, 0, 0, 20, (x, y, z, far, strong, by) -> seen.add(by));
        assertEquals(List.of(), seen);
    }
}
