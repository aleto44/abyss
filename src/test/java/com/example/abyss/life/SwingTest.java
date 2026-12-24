package com.example.abyss.life;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A blow with a blade: which way it goes, when, and that nothing about it jumps. */
class SwingTest {

    private static final float TICK = 1 / 60f;

    private static float[] at(Swing s) {
        float[] p = new float[Swing.SIZE];
        s.pose(1, p);
        return p;
    }

    /** Where the blade points, sideways and up, at the first and the last tick of its way through. */
    private static float[][] ends(float[] way) {
        Swing s = new Swing();
        s.strike(way, false);
        float[] first = null;
        float[] last = null;
        for (int i = 0; i < 90 && s.coming(); i++) {
            s.tick(TICK);
            if (s.cuts()) {
                float[] p = at(s);
                first = first == null ? p : first;
                last = p;
            }
        }
        return new float[][]{first, last};
    }

    @Test
    void itGoesFromOneSideToTheOther() {
        float[][] left = ends(new float[]{1, 0});
        assertTrue(left[0][Swing.BLADE] < -0.5f && left[1][Swing.BLADE] > 0.5f, "from their right to their left");
        float[][] right = ends(new float[]{-1, 0});
        assertTrue(right[0][Swing.BLADE] > 0.5f && right[1][Swing.BLADE] < -0.5f);
        float[][] down = ends(new float[]{0, -1});
        assertTrue(down[0][Swing.BLADE + 1] > 0.5f && down[1][Swing.BLADE + 1] < -0.5f, "from above");
        float[][] up = ends(new float[]{0, 1});
        assertTrue(up[0][Swing.BLADE + 1] < -0.3f && up[1][Swing.BLADE + 1] > 0.5f, "from below");
        float[][] stab = ends(null);
        assertTrue(stab[0][Swing.BLADE + 2] > 0.95f && stab[1][Swing.HAND + 2] > stab[0][Swing.HAND + 2] + 8, "straight ahead");
    }

    @Test
    void nothingAboutItJumps() {
        for (float[] way : new float[][]{{1, 0}, {-1, 0}, {0, -1}, {0, 1}, {-0.7f, -0.7f}, null}) {
            Swing s = new Swing();
            float[] was = null;
            for (int blow = 0; blow < 3; blow++) {
                s.strike(way, blow == 1);
                for (int i = 0; i < 120 && !(i > 5 && s.ready()); i++) {
                    s.tick(TICK);
                    float[] p = at(s);
                    if (was != null && was[Swing.SHARE] > 0) {
                        double far = Math.sqrt(sq(p[0] - was[0]) + sq(p[1] - was[1]) + sq(p[2] - was[2]));
                        assertTrue(far < 9, "the hand went " + far + " units in a tick");
                        assertTrue(Math.abs(p[Swing.SHARE] - was[Swing.SHARE]) < 0.2f);
                    }
                    was = p;
                }
            }
        }
    }

    private static double sq(double v) {
        return v * v;
    }

    @Test
    void aHeavyOneWaitsForItsHandAndAMissTakesLonger() {
        Swing s = new Swing();
        s.draw();
        s.hold();
        for (int i = 0; i < 300; i++) {
            s.tick(TICK);
        }
        assertTrue(s.holds());
        s.let(new float[]{1, 0});
        int n = 0;
        while (!s.cuts()) {
            s.tick(TICK);
            n++;
        }
        assertTrue(n < 12 && s.heavy(), n + " ticks");
        assertTrue(takes(false) > takes(true));
    }

    /** Ticks from the beginning of a quick one to where the next can follow. */
    private static int takes(boolean hits) {
        Swing s = new Swing();
        s.strike(new float[]{1, 0}, false);
        int n = 0;
        boolean hit = false;
        while (!s.ready()) {
            s.tick(TICK);
            n++;
            if (hits && s.cuts() && !hit) {
                hit = true;
                s.met(0);
            }
        }
        return n;
    }

    @Test
    void aWallThrowsItBack() {
        Swing s = new Swing();
        s.strike(new float[]{1, 0}, false);
        while (!s.cuts() || s.to() < -0.5f) {
            s.tick(TICK);
        }
        float at = s.to();
        s.bounces();
        assertFalse(s.coming());
        for (int i = 0; i < 8; i++) {
            s.tick(TICK);
        }
        assertTrue(s.to() < at, "back where it came from");
        assertEquals(1, s.left(), 1e-6);
    }
}
