package com.example.abyss.world.air;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AirTest {

    private static final float P = Breath.PERIOD;

    @Test
    void theBreathGoesOutThenIn() {
        assertEquals(Breath.Stage.ERUPTION, Breath.stage(0.01f * P));
        assertEquals(1f, Breath.flow(Breath.ERUPTION_END * P), 1e-4f, "full flow as the eruption ends");
        assertTrue(Breath.flow(0.2f * P) > 0.2f, "out-breath");
        assertEquals(0f, Breath.flow(0.45f * P), 1e-6f, "lull");
        assertTrue(Breath.flow(0.68f * P) < -0.5f, "in-breath");
        assertEquals(0f, Breath.warning(0.5f * P));
        assertEquals(1f, Breath.warning(0.99999f * P), 1e-3f);
        assertEquals(Breath.flow(0.3f * P), Breath.flow(0.3f * P + 7 * P), 1e-4f, "repeats");
    }

    @Test
    void theBreathFlowsSmoothly() {
        // No jumps anywhere but at an eruption's start, where it starts from nothing anyway.
        float last = Breath.flow(0f);
        for (int i = 1; i <= 3000; i++) {
            float f = Breath.flow(i * P / 3000f);
            assertTrue(Math.abs(f - last) < 0.05f, "jump at " + i);
            last = f;
        }
    }

    @Test
    void theHourHoldsWholeBreaths() {
        assertEquals(0f, Air.WRAP % Breath.PERIOD);
    }

    @Test
    void theUpdraftIsStrongestWhereTheShaftIsNarrow() {
        Wind wind = new Wind(42);
        float out = Breath.ERUPTION_END * P;
        float[] w = new float[3];
        wind.at(0f, -3200f, 0f, out, w);
        float throat = w[1];
        assertEquals(Wind.BREATH_FLOW / (ThroatGenerator.RADIUS * ThroatGenerator.RADIUS), throat, 1f);
        wind.at(0f, -8000f, 1000f, out, w);
        assertTrue(Math.abs(w[1]) < 0.5f, "the dome's air hardly moves up: " + w[1]);
        wind.at(0f, -3200f, 0f, 0.68f * P, w);
        assertTrue(w[1] < -5f, "the in-breath goes down the Throat: " + w[1]);
    }

    @Test
    void theSurfaceIsBreezyAndTheDrainSpins() {
        Wind wind = new Wind(42);
        float[] w = new float[3];
        wind.at(1200f, 80f, 0f, 100f, w);
        assertTrue(Math.hypot(w[0], w[2]) > 0.5f, "a breeze on the island");
        // In the Drain the air turns round the axis: at +x it blows towards +z.
        wind.at(30f, Layer.THE_DRAIN.getYStart() - 400, 0f, 0.45f * P, w);
        assertTrue(w[2] > 2f, "spin: " + w[2]);
    }

    @Test
    void lateInTheHourTheWindStillChangesSmoothly() {
        // The gusts' way so far grows with the time: nothing that varies may multiply it.
        Wind wind = new Wind(42);
        float[] a = new float[3];
        float[] b = new float[3];
        for (int i = 0; i < 300; i++) {
            float t = 3300f + 0.5f * i;
            float y = i % 2 == 0 ? 80f : -150f; // the island, and the Edge where the wind dies away going down
            wind.at(1200f, y, 40f, t, a);
            wind.at(1200f, y - 1f, 40f, t + 0.1f, b);
            assertTrue(Math.hypot(a[0] - b[0], a[2] - b[2]) < 0.35f, "the wind jumps at " + t + " s");
        }
    }
}
