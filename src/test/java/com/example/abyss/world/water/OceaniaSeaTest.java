package com.example.abyss.world.water;

import com.example.abyss.world.air.Breath;
import com.example.abyss.world.gen.dome.DomeGenerator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OceaniaSeaTest {

    @Test
    void theFunnelReachesTheBedAtTheDrain() {
        float calmTime = 0.5f * Breath.PERIOD;
        assertEquals(OceaniaSea.LEVEL - OceaniaSea.BOTTOM, OceaniaSea.funnel(OceaniaSea.DRAIN_RADIUS, calmTime), 1f);
        assertTrue(OceaniaSea.funnel(3000f, calmTime) < 1f, "flat far out");
    }

    @Test
    void wavesStayWithinAFewBlocks() {
        float lowest = Float.MAX_VALUE;
        float highest = -Float.MAX_VALUE;
        for (int i = 0; i < 2000; i++) {
            float x = 1500f + (37.3f * i) % 3000f;
            float t = 13.7f * i;
            float h = OceaniaSea.height(x, 2500f, t, 1.6f) - OceaniaSea.tide(t) - OceaniaSea.LEVEL;
            lowest = Math.min(lowest, h);
            highest = Math.max(highest, h);
        }
        assertTrue(highest < 3.5f && lowest > -3.5f, lowest + " .. " + highest);
        assertTrue(highest > 1f, "the waves are there: " + highest);
    }

    @Test
    void theCurrentSwirlsRoundTheWhirlpool() {
        float[] c = new float[2];
        OceaniaSea.current(200f, 0f, 0.5f * Breath.PERIOD, c);
        assertTrue(c[1] > 1f, "counter-clockwise from above: " + c[1]);
        assertTrue(c[0] < 0f, "drawn in");
    }

    @Test
    void theGlslNamesItsFunctions() {
        assertTrue(OceaniaSea.GLSL.contains("vec3 seaWave("));
        assertTrue(OceaniaSea.GLSL.contains("vec2 seaCurrent("));
        assertTrue(OceaniaSea.GLSL.contains("const float SEA_LEVEL = " + (float) DomeGenerator.SEA));
    }
}
