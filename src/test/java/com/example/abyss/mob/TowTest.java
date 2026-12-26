package com.example.abyss.mob;

import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.voxel.VoxelType;
import com.example.abyss.world.water.OceaniaSea;
import com.example.abyss.world.water.Wash;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Old One takes the water along, and whoever is in it. */
class TowTest {

    private static final float DT = 1 / 60f;
    private static final double AGE = 20000;
    private static Wilds wilds;
    // Each test its own: they run side by side, and each sets its clock.
    private final Parting parting = new Parting(wilds.pit);
    private final Tow tow = new Tow(parting);

    @BeforeAll
    static void finds() {
        wilds = new Wilds(42);
        wilds.homes(Layer.OCEANIA);
    }

    @BeforeEach
    void settles() {
        parting.settle();
    }

    /** How the water goes there: along with it, to its left, up; for a speed of 1. */
    private static double[] flow(double ahead, double left, double under) {
        double[] out = new double[5];
        Tow.round(ahead, left, SeaBodies.OLD_SEA - under, out);
        return out;
    }

    @Test
    void theWaterGoesAsItDoesRoundALargeBody() {
        double[] bow = flow(130, 0, 20);
        assertTrue(bow[0] > 0.4, "pushed on ahead of it: " + bow[0]);
        assertTrue(flow(112, 25, 1)[1] > 0.05 && flow(112, -25, 1)[1] < -0.05, "and to both sides: " + flow(112, 25, 1)[1]);
        double w = SeaBodies.beam(0);
        assertTrue(flow(0, w + 2, 1)[0] > 0.5, "its side takes it along: " + flow(0, w + 2, 1)[0]);
        assertTrue(flow(0, w + 2, 1)[0] > flow(0, w + 12, 1)[0] + 0.2, "less further off");
        assertTrue(flow(40, 90, 1)[0] < 0, "far beside it, the water goes back to where it was: " + flow(40, 90, 1)[0]);
        assertTrue(flow(-140, 0, 1)[0] > 0.7, "behind it, it follows: " + flow(-140, 0, 1)[0]);
        assertTrue(flow(-140, 30, 1)[1] < -0.02, "and comes in from the sides: " + flow(-140, 30, 1)[1]);
        double far = flow(-400, 0, 1)[0];
        assertTrue(far > 0.15 && far < 0.5, "it dies down slowly: " + far);
        for (double l = -120; l <= 120; l += 10) {
            assertEquals(flow(20, l, 1)[0], flow(20, -l, 1)[0], 1e-9);
            assertEquals(flow(-200, l, 1)[1], -flow(-200, -l, 1)[1], 1e-9);
        }
        assertEquals(0, flow(20, 10, 0)[2], 0.02, "the surface stays where it is");
    }

    @Test
    void nothingJumps() {
        double most = 0;
        for (double under = 0; under < 70; under += 23) {
            for (double a = -645; a < 265; a += 1) {
                for (double l = -130; l < 130; l += 2) {
                    if (Math.abs(l) < SeaBodies.half((float) Math.clamp((112 - a) / 236, 0, 1)) + 1) {
                        continue; // in it there is no water
                    }
                    double[] p = flow(a, l, under);
                    double[] q = flow(a + 0.5, l, under);
                    double[] r = flow(a, l + 0.5, under);
                    for (int k = 0; k < 3; k++) {
                        most = Math.max(most, Math.max(Math.abs(p[k] - q[k]), Math.abs(p[k] - r[k])));
                    }
                }
            }
        }
        assertTrue(most < 0.12, "over half a block it changes by " + most);
    }

    private static World sea(Player p, Set<Long> there, World world) {
        int s = Chunk.SIZE;
        int cx = Math.floorDiv((int) p.x, s);
        int cy = Math.floorDiv((int) OceaniaSea.LEVEL, s);
        int cz = Math.floorDiv((int) p.z, s);
        for (int x = cx - 1; x <= cx + 1; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
                if (there.add((long) x << 32 ^ z & 0xffffffffL)) {
                    for (int y = cy - 3; y <= cy + 1; y++) {
                        world.putChunk(Chunk.uniform(x, y, z, y <= cy ? VoxelType.WATER : VoxelType.AIR));
                    }
                }
            }
        }
        return world;
    }

    /** Somebody floats there and does nothing, for so long: how far along its way they came, how far aside and up, and what the least and the most speed up was. */
    private double[] floats(double ahead, double left, double under, double seconds, boolean dragged) {
        Air air = new Air(42);
        air.setTime(300);
        air.setAge(AGE);
        parting.at(300, AGE);
        air.wash = dragged ? tow : null;
        double[] g = new double[Wash.SIZE];
        tow.where(300, g);
        double c = g[Wash.COS];
        double k = g[Wash.SIN];
        Player p = new Player(g[0] + c * ahead + k * left, OceaniaSea.LEVEL - 1.2 - under, g[1] + k * ahead - c * left);
        p.air = air;
        double x = p.x;
        double z = p.z;
        World world = new World();
        Set<Long> there = new HashSet<>();
        double low = 0;
        double high = 0;
        for (int i = 0; i < seconds * 60; i++) {
            air.tick(DT);
            parting.at(air.time(), air.age());
            sea(p, there, world);
            if (under > 0) {
                p.y = OceaniaSea.LEVEL - 1.2 - under; // held at that depth, to see how it is pulled
            }
            p.tick(world, new PlayerInput(), DT);
            if (i == 60) {
                low = high = p.vy; // it has settled by now
            }
            low = Math.min(low, p.vy);
            high = Math.max(high, p.vy);
        }
        return new double[]{(p.x - x) * c + (p.z - z) * k, (p.x - x) * k - (p.z - z) * c, low, high};
    }

    @Test
    void whoeverFloatsThereIsDraggedAlong() {
        double w = 32; // as wide as it is under the water
        String all = "";
        for (double[] at : new double[][]{{60, w + 1}, {-20, w + 3}, {-60, w + 8}, {-150, 0}, {-250, 8}, {-400, 0}, {0, 110}}) {
            double[] with = floats(at[0], at[1], 0, 60, true);
            double[] without = floats(at[0], at[1], 0, 60, false);
            all += String.format(Locale.ROOT, "%.0f ahead, %.0f aside: %.0f blocks on and %.0f aside in a minute, it %.0f%n", at[0], at[1], with[0] - without[0], with[1] - without[1], parting.way().speed() * 60);
        }
        System.out.println(all);
        double beside = floats(-20, w + 3, 0, 60, true)[0] - floats(-20, w + 3, 0, 60, false)[0];
        double after = floats(-150, 0, 0, 60, true)[0] - floats(-150, 0, 0, 60, false)[0];
        double off = floats(0, 110, 0, 60, true)[0] - floats(0, 110, 0, 60, false)[0];
        assertTrue(beside > 30, all);
        assertTrue(after > 40 && after < 85, all);
        assertTrue(Math.abs(off) < 8, all);
    }

    @Test
    void itsFinsThrowADiverUpAndDown() {
        double[] by = floats(20, 40, 45, 16, true);
        double[] still = floats(20, 40, 45, 16, false);
        assertTrue(by[3] > still[3] + 0.8 && by[2] < still[2] - 0.8, "up " + by[3] + " and down " + by[2] + " where it would be " + still[2] + " to " + still[3]);
    }

    @Test
    void whatIsDrawnIsWhatPulls() {
        float[] map = tow.map();
        assertEquals(Wash.LONG * Wash.WIDE * 4, map.length);
        double[] g = new double[Wash.SIZE];
        parting.at(300, AGE);
        assertTrue(tow.where(300, g));
        double y = OceaniaSea.LEVEL + OceaniaSea.tide(300) - 0.8;
        for (int i = 0; i < 200; i++) {
            double ahead = -600 + i * 4;
            double left = (i * 37 % 200) - 100;
            double past = Math.min(0, ahead + Wash.TAIL);
            double out = left + g[Wash.BEND] * past * past;
            float[] v = new float[4];
            tow.at(g[0] + g[2] * ahead + g[3] * out, y, g[1] + g[3] * ahead - g[2] * out, 300, v);
            // As the shader does it.
            int o = ((int) Math.round((left + Wash.ASIDE) / Wash.STEP) * Wash.LONG + (int) Math.round((ahead + Wash.BEHIND) / Wash.STEP)) * 4;
            double turn = 2 * Math.PI * (g[Wash.COME] + ahead) / Wash.EDDY;
            double go = map[o] + map[o + 3] * Wash.TURNS * Math.cos(turn) * left / 20;
            assertEquals(go * g[Wash.SPEED], v[0] * g[2] + v[2] * g[3], 0.12, "at " + ahead + " " + left);
        }
        // It bends as its way does: the stream lies where it was.
        double[] was = new double[4];
        parting.way().place(parting.way().along(AGE) - 380, was);
        double k = Parting.drifts(was[0], was[2], 300);
        was[0] *= k;
        was[2] *= k;
        double dx = was[0] - g[0];
        double dz = was[2] - g[1];
        double past = dx * g[2] + dz * g[3] + Wash.TAIL;
        assertEquals(dx * g[3] - dz * g[2], g[Wash.BEND] * past * past, 6);
        assertFalse(tow.at(g[0] + 3000, y, g[1], 300, new float[4]));
    }
}
