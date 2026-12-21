package com.example.abyss.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CameraHeightTest {

    private static final float DT = 1f / 60f;

    /** A jump from the ground and back: the feet's height a tick at a time, from 0. */
    private static double[] jump() {
        double[] feet = new double[40];
        double y = 0;
        double vy = 8.6;
        for (int i = 0; i < feet.length; i++) {
            vy -= Body.GRAVITY * DT;
            y = Math.max(0, y + vy * DT);
            feet[i] = y;
        }
        return feet;
    }

    @Test
    void aJumpDoesNotMoveIt() {
        CameraHeight h = new CameraHeight();
        h.update(0, false, false, DT);
        for (double feet : jump()) {
            assertEquals(0, h.update(feet, feet > 0, false, DT), 1e-9);
        }
    }

    @Test
    void fallingBelowWhereTheJumpStartedFollowsAtOnce() {
        CameraHeight h = new CameraHeight();
        h.update(10, false, false, DT);
        h.update(11, true, false, DT);
        assertEquals(10, h.update(11, true, false, DT), 1e-9);
        assertEquals(7, h.update(7, true, false, DT), 1e-9);
    }

    @Test
    void aBigRiseInTheAirIsFollowedPastItsAllowance() {
        CameraHeight h = new CameraHeight();
        h.update(0, false, false, DT);
        assertEquals(5 - CameraHeight.RISE_ALLOWED, h.update(5, true, false, DT), 1e-9);
    }

    @Test
    void standingOnRisingGroundItKeepsCloseAndSmooth() {
        CameraHeight h = new CameraHeight();
        double last = h.update(0, false, false, DT);
        double worstStep = 0;
        double worstLag = 0;
        for (int i = 1; i < 600; i++) {
            double feet = Math.sin(i * DT * 1.2); // a swell of a block each way, about 5 s round
            double y = h.update(feet, false, false, DT);
            worstStep = Math.max(worstStep, Math.abs(y - last));
            worstLag = Math.max(worstLag, Math.abs(y - feet));
            last = y;
        }
        assertTrue(worstLag < 0.15, "lags the feet by " + worstLag);
        assertTrue(worstStep < 0.03, "moves " + worstStep + " in a tick");
    }

    @Test
    void aStepUpGlides() {
        CameraHeight h = new CameraHeight();
        h.update(0, false, false, DT);
        double first = h.update(1, false, false, DT);
        assertTrue(first > 0 && first < 0.25, "first frame after the step: " + first);
        double y = first;
        for (int i = 0; i < 30; i++) {
            y = h.update(1, false, false, DT);
        }
        assertEquals(1, y, 0.01);
    }

    @Test
    void flyingAndTeleportsFollowExactly() {
        CameraHeight h = new CameraHeight();
        h.update(0, false, false, DT);
        assertEquals(3, h.update(3, false, true, DT), 1e-9);
        assertEquals(500, h.update(500, false, false, DT), 1e-9);
    }
}
