package com.example.abyss.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WingsTest {

    private static final double DT = 1 / 60.0;
    private static final float[] STILL = new float[3];

    /** Somebody in the air, how fast they are and how far they have come. */
    private static final class Flown {
        final Wings w = new Wings();
        final double[] v;
        double on;
        double up;
        double highest;

        Flown(double ahead, double up) {
            v = new double[]{ahead, up, 0};
        }

        Flown looks(double pitch, double seconds) {
            return looks(0, pitch, seconds, STILL, 1);
        }

        Flown looks(double yaw, double pitch, double seconds, float[] wind, double grown) {
            for (int i = 0; i < Math.round(seconds / DT); i++) {
                w.fly(v, wind, Math.toRadians(yaw), Math.toRadians(pitch), grown, 1, DT);
                on += v[0] * DT;
                up += v[1] * DT;
                highest = Math.max(highest, up);
            }
            return this;
        }

        double fast() {
            return Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        }
    }

    @Test
    void whoLooksLevelGlidesFarAndGentlyDown() {
        Flown f = new Flown(7, 0).looks(0, 20);
        assertEquals(16, f.fast(), 3);
        assertTrue(f.v[1] > -4.5 && f.v[1] < -1.5, "down at " + f.v[1]);
        assertTrue(f.on > -4 * f.up, f.on + " on for " + f.up);
    }

    @Test
    void noseDownIsFasterTheSteeperItIs() {
        double was = new Flown(14, 0).looks(0, 8).fast();
        for (int pitch : new int[]{-15, -30, -50, -85}) {
            double is = new Flown(14, 0).looks(pitch, 8).fast();
            assertTrue(is > was + 4, "at " + pitch + ": " + is + " after " + was);
            was = is;
        }
        assertTrue(was > 48 && was < Body.TERMINAL_VELOCITY, "straight down " + was);
    }

    @Test
    void speedFromADiveIsSpentGoingUpAgainAndNeverGivesBackAll() {
        Flown f = new Flown(14, 0).looks(-50, 3);
        double fast = f.fast();
        double from = f.up;
        f.looks(30, 1);
        double lowest = f.up;
        f.highest = f.up;
        f.looks(30, 2);
        assertTrue(f.fast() < fast * 0.4, f.fast() + " of " + fast);
        assertTrue(f.highest > lowest + 8 && f.highest < from, "up again by " + (f.highest - lowest) + ", and not as high as they were");
    }

    @Test
    void aLittleUpCostsThemTheirSpeed() {
        Flown f = new Flown(16, -3);
        double was = f.fast();
        for (int i = 0; i < 3; i++) {
            double is = f.looks(12, 0.4).fast();
            assertTrue(is < was - 0.5, is + " after " + was);
            was = is;
        }
    }

    @Test
    void whoStandsUprightInItLosesAllTheirSpeedAndSinks() {
        Flown f = new Flown(35, -10).looks(88, 4);
        assertTrue(Math.abs(f.v[0]) < 3, "on at " + f.v[0]);
        assertEquals(-9, f.v[1], 2);
    }

    @Test
    void aFallBecomesSpeedAhead() {
        for (int falls : new int[]{25, 45, 70}) {
            Flown f = new Flown(0, -falls).looks(-10, 1.6);
            assertTrue(f.v[0] > falls * 0.6, falls + " down gave " + f.v[0] + " on");
        }
    }

    @Test
    void whatABreathGaveThemIsTheirs() {
        Flown f = new Flown(0, -90).looks(0, -15, 1.5, new float[]{0, -60, 0}, 1);
        assertTrue(f.v[0] > 35, "on at " + f.v[0]);
        Flown up = new Flown(0, 0).looks(0, 0, 4, new float[]{0, 40, 0}, 1);
        assertTrue(up.v[1] > 25, "up at " + up.v[1]);
    }

    @Test
    void theyComeRoundInABowThatIsWiderTheFasterTheyAre() {
        Flown slow = new Flown(14, 0).looks(90, 0, 0.4, STILL, 1);
        Flown fast = new Flown(45, 0).looks(90, 0, 0.4, STILL, 1);
        assertTrue(slow.w.heading > fast.w.heading + 0.3, slow.w.heading + " and " + fast.w.heading);
        assertEquals(Math.PI / 2, new Flown(14, 0).looks(90, 0, 4, STILL, 1).w.heading, 0.05);
    }

    @Test
    void ofYoungWingsThereIsLessToHoldThem() {
        assertTrue(Wings.flattest(0.25) > Wings.flattest(1) * 1.5);
    }

    @Test
    void whoDivesStraightDownGoesStraightDownAndDoesNotTurnAbout() {
        for (double pitch : new double[]{-80, -85, -87, -89.5}) {
            for (double wind : new double[]{0, 6}) {
                Flown f = new Flown(14, 0);
                float[] air = {0, 0, (float) wind};
                f.looks(40, pitch, 3, air, 1);
                for (int i = 0; i < 300; i++) {
                    double heading = f.w.heading;
                    double nose = f.w.nose;
                    f.looks(40, pitch, DT, air, 1);
                    double turned = Math.IEEEremainder(f.w.heading - heading, 2 * Math.PI);
                    assertEquals(0, turned, 0.02, "turned about, looking " + pitch + " in a wind of " + wind);
                    assertEquals(nose, f.w.nose, 0.02, "nodded, looking " + pitch);
                }
                assertTrue(f.w.nose >= -Math.PI / 2 - 1e-6, "over onto their back: " + f.w.nose);
                assertTrue(f.v[1] < -45, "down at " + f.v[1]);
            }
        }
    }
}
