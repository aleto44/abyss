package com.example.abyss.entity;

import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the abyss's breath does with a body in the Throat: one rule for everybody, and what they wear and have grown makes the difference. */
class BreathRideTest {

    private static final float DT = 1 / 60f;
    private static final World OPEN = new World();

    @BeforeAll
    static void opens() {
        for (int cy = Math.floorDiv(ThroatGenerator.BOTTOM - 1200, Chunk.SIZE); cy <= Math.floorDiv(ThroatGenerator.TOP + 400, Chunk.SIZE); cy++) {
            for (int cx = -2; cx <= 2; cx++) {
                for (int cz = -2; cz <= 2; cz++) {
                    OPEN.putChunk(Chunk.uniform(cx, cy, cz, VoxelType.AIR));
                }
            }
        }
    }

    private static Player at(double y, Consumer<Gifts> has) {
        Player p = new Player(0.5, y, 0.5);
        has.accept(p.gifts);
        return p;
    }

    /** Lets it blow on them from one moment of the breath to another, and says how high they were at most and how fast they went at most. */
    private static double[] ride(Player p, float from, float to, boolean jump) {
        Air air = new Air(42);
        air.setTime(from);
        p.air = air;
        PlayerInput in = new PlayerInput();
        in.jump = jump;
        double most = p.y;
        double up = 0;
        double down = 0;
        for (float t = from; t < to; t += DT) {
            air.tick(DT);
            p.tick(OPEN, in, DT);
            most = Math.max(most, p.y);
            up = Math.max(up, p.vy);
            down = Math.min(down, p.vy);
        }
        return new double[]{most, up, down};
    }

    private static double climbs(Consumer<Gifts> has) {
        double from = ThroatGenerator.BOTTOM + 40;
        return ride(at(from, has), 5, 125, false)[0] - from;
    }

    @Test
    void theOutBreathCarriesAnybodyUpAndWhoIsLightFaster() {
        double bare = climbs(g -> {
        });
        double iron = climbs(g -> g.heavy = 1);
        assertTrue(bare > 1200, "nearly all of the Throat: " + bare);
        assertTrue(iron > 400 && iron < 0.75 * bare, "less in plate, but up: " + iron + " of " + bare);
        double middle = ThroatGenerator.BOTTOM + 300;
        double b = ride(at(middle, g -> {
        }), 15, 25, false)[1];
        double plate = ride(at(middle, g -> g.heavy = 1), 15, 25, false)[1];
        double sprouts = ride(at(middle, g -> g.sacs = 0.25f), 15, 25, false)[1];
        double sacs = ride(at(middle, g -> g.sacs = 1), 15, 25, false)[1];
        double umbrella = ride(at(middle, g -> g.umbrella = true), 15, 25, false)[1];
        double wings = ride(at(middle, g -> g.membrane = 1), 15, 25, true)[1];
        assertEquals(25, b, 6);
        assertTrue(plate > 5 && plate < b - 5, "plate " + plate);
        assertTrue(sprouts > b + 25 && sprouts < sacs - 10, "young sacs " + sprouts);
        assertEquals(88, sacs, 4);
        assertEquals(92, umbrella, 4);
        assertTrue(wings > 55, "wings " + wings);
    }

    /** A cave's floor over the drop, 12 blocks deep from its edge at x = 0, with a roof six over it. */
    private static World cave(VoxelType floor) {
        World w = new World();
        int cy = Math.floorDiv(LEDGE, Chunk.SIZE);
        for (int x = -3; x <= 3; x++) {
            for (int y = cy - 3; y <= cy + 3; y++) {
                for (int z = -2; z <= 2; z++) {
                    w.putChunk(Chunk.uniform(x, y, z, VoxelType.AIR));
                }
            }
        }
        for (int x = WALL; x < WALL + 12; x++) {
            for (int z = -12; z <= 12; z++) {
                w.setBlock(x, LEDGE - 1, z, floor);
                w.setBlock(x, LEDGE + 6, z, VoxelType.STONE);
            }
        }
        return w;
    }

    private static final int LEDGE = ThroatGenerator.BOTTOM + 320;
    private static final int WALL = 56;

    /** Stands so far from the edge from the lull on, all through an out-breath: how high it lifts them, and how hard they strike anything. */
    private static double[] stands(World w, double in, Consumer<Gifts> has, boolean jump) {
        Player p = new Player(WALL + in, LEDGE, 0.5);
        Air air = new Air(42);
        air.setTime(Breath.PERIOD - 5);
        p.air = air;
        double most = 0;
        double hit = 0;
        PlayerInput input = new PlayerInput();
        for (int i = 0; i < 90 * 60; i++) {
            has.accept(p.gifts);
            input.jump = jump && i % 90 < 5;
            air.tick(DT);
            p.tick(w, input, DT);
            most = Math.max(most, p.y - LEDGE);
            hit = Math.max(hit, p.struck);
        }
        return new double[]{most, hit};
    }

    private static final java.util.Map<String, Consumer<Gifts>> LIGHT = java.util.Map.of("bare", g -> {
    }, "sacs", g -> g.sacs = 1, "young sacs", g -> g.sacs = 0.3f, "tidal blood", g -> g.weight = 0.28f, "umbrella", g -> g.umbrella = true);

    @Test
    void onStoneInACaveItLiftsNobody() {
        World w = cave(VoxelType.STONE);
        LIGHT.forEach((who, has) -> {
            for (double in : new double[]{3.2, 5, 8}) {
                assertEquals(0, stands(w, in, has, false)[0], 0.01, who + " " + in + " blocks in");
            }
            // Their own jump may touch it, light as some are; the wind adds nothing.
            double hop = stands(w, 5, has, true)[1];
            assertTrue(hop < 9, who + " jumps, and strikes the roof at " + hop);
        });
    }

    @Test
    void byTheEdgeItLiftsThemButDoesNotSlamThemIntoTheRoof() {
        World w = cave(VoxelType.STONE);
        LIGHT.forEach((who, has) -> {
            double[] s = stands(w, 0.7, has, false);
            assertTrue(s[0] > 0.8, who + " only " + s[0]);
            assertTrue(s[1] < 7, who + " strikes the roof at " + s[1]);
        });
    }

    @Test
    void inPlateTheEdgeDoesNothing() {
        World w = cave(VoxelType.STONE);
        LIGHT.forEach((who, has) -> {
            for (double in : new double[]{0.1, 0.7, 2}) {
                assertEquals(0, stands(w, in, has.andThen(g -> g.heavy = 1), false)[0], 0.01, who + " in plate " + in);
            }
        });
    }

    @Test
    void aNetIsNoFloorAndTheWindComesThroughIt() {
        assertTrue(stands(cave(VoxelType.SILK), 5, g -> g.sacs = 1, false)[0] > 2);
    }

    @Test
    void theInBreathDragsThemDownFasterThanAFall() {
        double y = ThroatGenerator.TOP - 100;
        float deep = 0.68f * Breath.PERIOD;
        assertEquals(-118, ride(at(y, g -> {
        }), deep, deep + 8, false)[2], 8);
        assertTrue(ride(at(y, g -> g.umbrella = true), deep, deep + 5, false)[2] < -45, "it takes hold of the umbrella and goes down with it");
    }

    @Test
    void inTheLullAFallIsAFallAndSacsHoldThemUp() {
        double y = ThroatGenerator.TOP - 100;
        float still = 0.43f * Breath.PERIOD;
        assertEquals(-Body.TERMINAL_VELOCITY, ride(at(y, g -> {
        }), still, still + 6, false)[2], 0.01);
        assertEquals(-11, ride(at(y, g -> g.sacs = 1), still, still + 6, false)[2], 1);
    }

    @Test
    void dragBringsABodyToWhereItFallsAsFastAsTheWindGoesUpLessItsOwnFall() {
        for (float wind : new float[]{95, 40, -52}) {
            for (float falls : new float[]{70, 82, 6.5f, 2.6f}) {
                float v = 0;
                for (int i = 0; i < 60 * 40; i++) {
                    v = Body.blown(v, wind, falls, DT);
                }
                assertEquals(wind - falls, v, 0.2, wind + " " + falls);
            }
        }
        // From nothing it begins with what drag is over and above gravity.
        assertEquals(30 * (95 * 95 / 4900.0 - 1) * DT, Body.blown(0, 95, 70, DT), 0.02);
    }
}
