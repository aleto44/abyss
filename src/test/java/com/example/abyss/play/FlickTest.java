package com.example.abyss.play;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which way a blow is meant to go, from how the look moves round the click. */
class FlickTest {

    private final Flick flick = new Flick();
    private double now;
    private float yaw;
    private float pitch;

    /** The look moves so many degrees a second for a while. */
    private void moves(double seconds, float right, float up) {
        for (int i = 0; i < Math.round(seconds * 144); i++) {
            now += 1 / 144.0;
            yaw += right / 144;
            pitch += up / 144;
            flick.looks(now, yaw, pitch);
        }
    }

    /** They look about like that, click as it says, and go on with the flick. */
    private float[] flicks(float right, float up) {
        moves(0.04, right, up);
        double click = now;
        moves(0.08, right, up);
        return flick.way(click, now);
    }

    @Test
    void theBladeGoesTheWayTheMouseDoes() {
        moves(1, 0, 0);
        assertArrayEquals(new float[]{1, 0}, flicks(-60, 0), 0.02f, "to the left is from right to left");
        moves(1, 0, 0);
        assertArrayEquals(new float[]{-1, 0}, flicks(60, 0), 0.02f);
        moves(1, 0, 0);
        assertArrayEquals(new float[]{0, -1}, flicks(0, -60), 0.02f, "down is from above");
        moves(1, 0, 0);
        assertArrayEquals(new float[]{0, 1}, flicks(0, 60), 0.02f);
        moves(1, 0, 0);
        assertArrayEquals(new float[]{0.707f, -0.707f}, flicks(-60, -60), 0.02f, "and between them it slants");
    }

    @Test
    void aSmallOneCountsAsMuchAsALargeOne() {
        moves(1, 0, 0);
        float[] small = flicks(-15, 0);
        moves(1, 0, 0);
        assertArrayEquals(flicks(-600, 0), small, 0.02f);
    }

    @Test
    void aStillMouseStabsAndSoDoesOneThatOnlyFollowsSomebody() {
        moves(1, 0, 0);
        assertNull(flicks(0, 0));
        moves(1, 0, 0);
        assertNull(flicks(4, -3), "a hand is never quite still");
        moves(1.5, 45, 0);
        assertNull(flicks(45, 0), "they were turning with somebody all along");
    }

    @Test
    void aFlickCountsWhileTheyFollowSomebodyToo() {
        moves(1.5, 30, 0);
        float[] way = flicks(30, -80);
        assertNotNull(way);
        assertTrue(way[1] < -0.95f, "down, though they were going right: " + way[0]);
    }
}
