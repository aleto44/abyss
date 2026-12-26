package com.example.abyss.world.air;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EruptionTest {

    private final Eruption eruption = new Eruption(42L);
    private final float[] out = new float[4];
    /** A few seconds into an eruption: full strength at the bottom. */
    private final float blowing = Breath.PERIOD * Breath.eruptionEnd() * 0.5f;
    private final float lull = Breath.PERIOD * 0.6f;

    @Test
    void strengthRisesAndDiesAway() {
        assertEquals(1f, Eruption.strength(blowing), 1e-3f);
        assertTrue(Eruption.strength(lull) < 1e-3f);
        assertTrue(Eruption.strength(Breath.PERIOD * Breath.eruptionEnd() + 5f) > 0.3f, "dies away after");
    }

    @Test
    void theColumnBlowsUpOutOfThePit() {
        float y = Eruption.COLUMN_BOTTOM + 30f;
        assertTrue(eruption.push(0f, y, 0f, blowing, out));
        assertTrue(out[1] > 20f, "up: " + out[1]);
        assertTrue(out[3] > 0.9f, "at the axis it holds hard: " + out[3]);
        assertFalse(eruption.push(0f, y, 0f, lull, out), "still between eruptions");
        assertFalse(eruption.push(Eruption.COLUMN_RADIUS + 5f, y, 0f, blowing, out), "outside the column");
    }

    @Test
    void theBlastClimbs() {
        // High in the column the blast arrives later than at the bottom.
        float start = 0.5f;
        float high = Eruption.COLUMN_TOP - 50f;
        eruption.push(0f, high, 0f, start, out);
        float early = out[3];
        eruption.push(0f, high, 0f, start + (high - Eruption.COLUMN_BOTTOM) / Eruption.COLUMN_CLIMB + 3f, out);
        assertTrue(out[3] > early + 0.5f, early + " then " + out[3]);
    }

    @Test
    void theGeyserLiftsUpTheWhirlpoolsCore() {
        float y = Eruption.GEYSER_BOTTOM + 200f;
        float t = blowing + 200f / Eruption.GEYSER_CLIMB;
        assertTrue(eruption.push(0f, y, 0f, t, out));
        assertTrue(out[1] > 25f, "up: " + out[1]);
        // At its top it throws outwards.
        assertTrue(eruption.push(20f, Eruption.GEYSER_TOP + 10f, 0f,
                blowing + (Eruption.GEYSER_TOP - Eruption.GEYSER_BOTTOM) / Eruption.GEYSER_CLIMB, out));
        assertTrue(out[0] > 3f, "out: " + out[0]);
    }

    @Test
    void whatTheGeyserThrewUpComesDownHardAndOnlyThen() {
        int struck = 0;
        int places = 0;
        for (int k = 0; k < 400; k++) {
            double a = k * 2.39996;
            double r = 40 + 80 * Math.sqrt(k / 400.0);
            places++;
            boolean hit = false;
            for (float t = 0; t < 60 && !hit; t += 0.1f) {
                float speed = Eruption.strikes(Math.cos(a) * r, com.example.abyss.world.gen.dome.DomeGenerator.SEA + 1, Math.sin(a) * r, t);
                hit = speed > 20;
                assertTrue(speed <= Eruption.SLUG_FALLS);
            }
            struck += hit ? 1 : 0;
        }
        System.out.println("struck " + struck + " of " + places);
        assertTrue(struck > places / 12 && struck < places * 0.7, "a danger, and not certain: " + struck + " of " + places);
        for (Eruption.Slug s : Eruption.SLUGS) {
            assertEquals(0, s.over(s.lasts()), 0.05, "it comes down where the sea is");
            assertEquals(0, Eruption.strikes(s.x(), com.example.abyss.world.gen.dome.DomeGenerator.SEA + 1, s.z(), 100));
        }
    }

    @Test
    void netsBellyWithTheBreathAndLieStillNearBy() {
        float y = com.example.abyss.world.gen.throat.ThroatGenerator.BOTTOM + 200;
        assertTrue(Wind.belly(0, y, 0, 40, 100) > 4);
        assertTrue(Wind.belly(0, y, 0, 200, 100) < -2);
        assertEquals(0, Wind.belly(0, y, 0, 40, 5));
        assertEquals(0, Wind.belly(Wind.FAST, y, 0, 40, 100), 1e-4);
        assertEquals(0, Wind.belly(0, y, 0, 135, 100));
    }
}
