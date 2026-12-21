package com.example.abyss.world.water;

import com.example.abyss.world.gen.dome.DomeGenerator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RaftsTest {

    private final Rafts rafts = new Rafts(42L);

    private List<Rafts.Log> someLogs() {
        List<Rafts.Log> logs = new ArrayList<>();
        rafts.floatingNear(0f, -3000f, 1500f, logs);
        return logs;
    }

    @Test
    void floatingLogsLieOnTheOpenSea() {
        List<Rafts.Log> logs = someLogs();
        assertTrue(logs.size() > 10, "found " + logs.size());
        for (Rafts.Log log : logs) {
            assertFalse(log.sunk());
            float r = (float) Math.hypot(log.x(), log.z());
            assertTrue(r > 400f && r < DomeGenerator.SEA_RADIUS, "at " + r);
        }
    }

    @Test
    void aLogRidesTheWaterUnderIt() {
        Rafts.Log log = someLogs().get(0);
        float[] pose = new float[2];
        float lowest = Float.MAX_VALUE;
        float highest = -Float.MAX_VALUE;
        for (int i = 0; i < 200; i++) {
            float t = 100f + 0.25f * i;
            Rafts.pose(log, t, 1.4f, pose);
            float water = OceaniaSea.height(log.x(), log.z(), t, 1.4f);
            assertEquals(water + Rafts.FREEBOARD, pose[0], 3f, "near the water under it");
            lowest = Math.min(lowest, pose[0]);
            highest = Math.max(highest, pose[0]);
        }
        assertTrue(highest - lowest > 0.3f, "it bobs: " + lowest + " .. " + highest);
    }

    @Test
    void floatingLogsComeInTheSizesDrawn() {
        for (Rafts.Log log : someLogs()) {
            assertEquals(Rafts.radius(Rafts.radiusIndex(log.radius())), log.radius(), 1e-6f);
            assertEquals(Rafts.length(log.length()), log.length(), 1e-6f);
        }
    }
}
