package com.example.abyss.entity;

import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;
import com.example.abyss.world.water.OceaniaSea;
import com.example.abyss.world.water.RaftGround;
import com.example.abyss.world.water.Rafts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Standing on Oceania's floating logs, ticked as the game ticks: the air's clock advanced with
 * each fixed tick, then the body.
 */
class RidingTest {

    private static final float DT = 1f / 60f;
    private static final float START = 100f;

    private Air air;
    private RaftGround ground;
    private final Rafts rafts = new Rafts(42L);
    /** As it rests with the tide half way: what the ground knows it by. */
    private Rafts.Log place;
    /** As it lies when a test begins. */
    private Rafts.Log log;
    private World world;

    @BeforeEach
    void setUp() {
        air = new Air(42L);
        air.setTime(START);
        ground = new RaftGround(rafts, air.wind);
        place = com.example.abyss.world.water.SomeLogs.trunk(rafts);
        log = rafts.now(place, START);
        world = sea(log.x(), log.z());
    }

    /**
     * Open sea around (x, z): sea blocks up to the level, as the generator leaves them (the
     * moving surface is the formula's), air above.
     */
    private static World sea(float x, float z) {
        World world = new World();
        int cx0 = Math.floorDiv((int) x, Chunk.SIZE);
        int cz0 = Math.floorDiv((int) z, Chunk.SIZE);
        int water = (int) Math.floor(OceaniaSea.LEVEL);
        int top = Math.floorDiv(water, Chunk.SIZE);
        for (int cx = cx0 - 4; cx <= cx0 + 4; cx++) {
            for (int cz = cz0 - 4; cz <= cz0 + 4; cz++) {
                for (int cy = top - 3; cy <= top + 3; cy++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, cy < top ? VoxelType.SEA : VoxelType.AIR));
                }
            }
        }
        for (int bx = (int) x - 40; bx < (int) x + 40; bx++) {
            for (int bz = (int) z - 40; bz < (int) z + 40; bz++) {
                for (int by = top * Chunk.SIZE; by <= water; by++) {
                    world.setBlock(bx, by, bz, VoxelType.SEA);
                }
            }
        }
        return world;
    }

    private Player playerOnTop(double across) {
        double x = log.x() - Math.sin(log.angle()) * across;
        double z = log.z() + Math.cos(log.angle()) * across;
        double top = ground.top(place, x, z, Player.HALF_WIDTH, air.time());
        Player p = new Player(x, top, z);
        p.air = air;
        p.ground = ground;
        return p;
    }

    private void tick(Player p, PlayerInput input) {
        air.tick(DT);
        p.tick(world, input, DT);
    }

    private double topUnder(Player p, float seconds) {
        return ground.top(place, p.x, p.z, Player.HALF_WIDTH, seconds);
    }

    @Test
    void standingRidesTheSwellExactly() {
        Player p = playerOnTop(0);
        PlayerInput still = new PlayerInput();
        double low = Double.MAX_VALUE;
        double high = -Double.MAX_VALUE;
        for (int i = 0; i < 60 * 20; i++) {
            tick(p, still);
            assertTrue(p.riding() && p.onGround, "on it at tick " + i);
            assertEquals(topUnder(p, air.time()), p.y, 1e-4, "feet on the wood at tick " + i);
            low = Math.min(low, p.y);
            high = Math.max(high, p.y);
        }
        assertTrue(high - low > 0.3, "rode the swell: " + low + " .. " + high);
        Rafts.Log now = rafts.now(place, air.time());
        assertEquals(now.x() - log.x(), p.x - log.x(), 0.02, "it went where the tide took the log");
        assertEquals(now.z() - log.z(), p.z - log.z(), 0.02);
        assertTrue(Math.hypot(now.x() - log.x(), now.z() - log.z()) > 1, "which is somewhere");
    }

    @Test
    void drawnFeetStayOnTheDrawnLogAtAnyFrameRate() {
        for (float frame : new float[]{1f / 144f, 1f / 37f, 1f / 60f}) {
            setUp();
            Player p = playerOnTop(0);
            PlayerInput still = new PlayerInput();
            float accumulator = 0f;
            double worst = 0;
            for (int f = 0; f < 6 / frame; f++) {
                accumulator += frame;
                while (accumulator >= DT) {
                    tick(p, still);
                    accumulator -= DT;
                }
                float alpha = accumulator / DT;
                air.frame(alpha);
                double feet = p.lerpY(alpha);
                double wood = ground.top(place, p.lerpX(alpha), p.lerpZ(alpha), Player.HALF_WIDTH, air.drawTime());
                worst = Math.max(worst, Math.abs(feet - wood));
            }
            assertTrue(worst < 0.005, "at " + Math.round(1 / frame) + " fps the feet were " + worst + " off the wood");
        }
    }

    @Test
    void walkingAlongItStaysOnIt() {
        Player p = playerOnTop(0);
        p.yaw = (float) Math.toDegrees(log.angle());
        PlayerInput input = new PlayerInput();
        input.forward = 1f;
        for (int i = 0; i < 60 * 3; i++) {
            tick(p, input);
            assertTrue(p.riding(), "on it at tick " + i);
            assertEquals(topUnder(p, air.time()), p.y, 1e-3);
        }
        assertTrue(Math.hypot(p.x - log.x(), p.z - log.z()) > 8, "walked");
    }

    @Test
    void walkingOffTheSideFallsIntoTheSea() {
        Player p = playerOnTop(0);
        p.yaw = (float) Math.toDegrees(log.angle()) + 90f;
        PlayerInput input = new PlayerInput();
        input.forward = 1f;
        double start = p.y;
        for (int i = 0; i < 60 * 3; i++) {
            tick(p, input);
        }
        assertFalse(p.riding());
        assertTrue(p.y < start - log.radius(), "fell: " + (start - p.y));
    }

    @Test
    void aJumpAddsTheLogsRise() {
        Player p = playerOnTop(0);
        PlayerInput still = new PlayerInput();
        // Wait for the log to be rising.
        float rise = 0f;
        for (int i = 0; i < 60 * 40 && rise < 0.15f; i++) {
            tick(p, still);
            rise = (float) ((topUnder(p, air.time()) - topUnder(p, air.time() - DT)) / DT);
        }
        assertTrue(rise >= 0.15f, "found it rising");
        PlayerInput jump = new PlayerInput();
        jump.jump = true;
        air.tick(DT);
        float expected = (float) ((topUnder(p, air.time()) - topUnder(p, air.time() - DT)) / DT);
        p.tick(world, jump, DT);
        assertFalse(p.riding());
        assertEquals(expected + 8.6f, p.vy, 1e-2, "the jump plus the log's rise");
    }

    @Test
    void jumpingInPlaceLandsWhereItTookOff() {
        for (double across : new double[]{0, 1.5, -1.5}) {
            setUp();
            Player p = playerOnTop(across);
            PlayerInput still = new PlayerInput();
            PlayerInput jump = new PlayerInput();
            jump.jump = true;
            double x0 = p.x - log.x();
            double z0 = p.z - log.z();
            for (int hop = 0; hop < 8; hop++) {
                tick(p, jump);
                for (int i = 0; i < 90; i++) {
                    tick(p, still);
                }
                assertTrue(p.riding(), "landed on it after hop " + hop + " at " + across);
                Rafts.Log now = rafts.now(place, air.time());
                double drift = Math.hypot(p.x - now.x() - x0, p.z - now.z() - z0);
                assertEquals(0, drift, 0.02 + 0.03 * hop, "drift after hop " + hop + " from " + across + " across");
            }
        }
    }

    @Test
    void aFastFallLandsOnItInsteadOfPassingThrough() {
        Player p = playerOnTop(0);
        p.teleport(p.x, p.y + 80, p.z);
        PlayerInput still = new PlayerInput();
        float fastest = 0f;
        for (int i = 0; i < 60 * 4 && !p.riding(); i++) {
            fastest = Math.min(fastest, p.vy);
            tick(p, still);
        }
        assertTrue(fastest * DT < -0.6f, "fell faster than a step a tick: " + fastest);
        assertTrue(p.riding(), "landed on it");
        assertEquals(topUnder(p, air.time()), p.y, 1e-4);
        assertTrue(p.lastImpactSpeed > 40f, "a hard landing: " + p.lastImpactSpeed);
    }

    @Test
    void swimmingIntoItsFlankIsStopped() {
        double across = log.radius() + 3;
        double x = log.x() - Math.sin(log.angle()) * across;
        double z = log.z() + Math.cos(log.angle()) * across;
        float strength = OceaniaSea.strength(air.wind, air.time());
        Player p = new Player(x, OceaniaSea.height((float) x, (float) z, air.time(), strength) - 1.2, z);
        p.air = air;
        p.ground = ground;
        p.yaw = (float) Math.toDegrees(log.angle()) - 90f; // towards the log's axis
        PlayerInput input = new PlayerInput();
        input.forward = 1f;
        double[] out = new double[3];
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < 60 * 6; i++) {
            tick(p, input);
            assertFalse(ground.pushOut(p.x, p.y, p.z, Player.HALF_WIDTH, Player.HEIGHT, null, air.time(), out),
                    "in the wood after tick " + i);
            Rafts.Log now = rafts.now(place, air.time());
            double c = -(p.x - now.x()) * Math.sin(log.angle()) + (p.z - now.z()) * Math.cos(log.angle());
            nearest = Math.min(nearest, c);
        }
        assertFalse(p.riding(), "too high to climb from the water");
        assertTrue(nearest > log.radius() * 0.5, "stopped at its side: " + nearest + " from the axis, radius " + log.radius());
    }

    @Test
    void aDiverSwimsUnderIt() {
        double across = log.radius() + 3;
        double x = log.x() - Math.sin(log.angle()) * across;
        double z = log.z() + Math.cos(log.angle()) * across;
        Player p = new Player(x, OceaniaSea.LEVEL - 2 * log.radius() - 6, z);
        p.air = air;
        p.ground = ground;
        p.yaw = (float) Math.toDegrees(log.angle()) - 90f;
        PlayerInput input = new PlayerInput();
        input.forward = 1f;
        input.descend = true;
        for (int i = 0; i < 60 * 8; i++) {
            tick(p, input);
            double c = -(p.x - log.x()) * Math.sin(log.angle()) + (p.z - log.z()) * Math.cos(log.angle());
            if (c < -log.radius() - 1) {
                return; // out the other side
            }
        }
        throw new AssertionError("didn't get under it: stopped at " + p.x + ", " + p.z);
    }
}
