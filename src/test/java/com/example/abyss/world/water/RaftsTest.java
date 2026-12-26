package com.example.abyss.world.water;

import com.example.abyss.world.gen.dome.DomeGenerator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
            assertEquals(water + log.looks().sits, pose[0], 3f, "near the water under it");
            lowest = Math.min(lowest, pose[0]);
            highest = Math.max(highest, pose[0]);
        }
        assertTrue(highest - lowest > 0.3f, "it bobs: " + lowest + " .. " + highest);
    }

    @Test
    void theTideCarriesThemOutAndBackAgain() {
        for (float r : new float[]{760, 1500, 4000}) {
            float out = OceaniaSea.drifted(r, OceaniaSea.HIGHEST);
            float in = OceaniaSea.drifted(r, OceaniaSea.LOWEST);
            assertTrue(out > r && r > in, r + " goes from " + in + " to " + out);
            assertEquals(r, OceaniaSea.rested(OceaniaSea.drifted(r, 77), 77), 1.5, "and the other way round");
            // As fast as the water it lies in.
            float at = OceaniaSea.drifted(r, 170);
            float v = (OceaniaSea.drifted(r, 172) - OceaniaSea.drifted(r, 168)) / 4;
            assertEquals(OceaniaSea.stream(at, 170), v, 0.15 * Math.abs(v) + 0.02, "at " + r);
        }
        float far = OceaniaSea.drifted(1000, OceaniaSea.HIGHEST) - OceaniaSea.drifted(1000, OceaniaSea.LOWEST);
        assertTrue(far > 150 && far < 330, "half way in it carries a log " + far);
    }

    @Test
    void theyKeepClearOfOneAnotherAndOfTheIslands() {
        for (float t : new float[]{OceaniaSea.HIGHEST, OceaniaSea.LOWEST}) {
            List<Rafts.Log> now = someLogs().stream().map(l -> rafts.now(l, t)).toList();
            for (int i = 0; i < now.size(); i++) {
                Rafts.Log a = now.get(i);
                for (int j = 0; j < i; j++) {
                    assertTrue(Rafts.apart(a, now.get(j)) > (a.beam() + now.get(j).beam()) * 0.97, a + " in " + now.get(j));
                }
                float off = com.example.abyss.world.gen.dome.Islands.off(DomeGenerator.raftSeed(42), a.x(), a.z());
                assertTrue(off > a.looks().reach + 20, a + " at an island");
            }
        }
    }

    @Test
    void mostLieInLinesAndTheRestIsOpenWater() {
        List<Rafts.Log> logs = new ArrayList<>();
        rafts.floatingNear(0, 0, 6000, logs);
        int lined = 0;
        for (Rafts.Log l : logs) {
            double r = Math.hypot(l.x(), l.z());
            double best = 1e9;
            for (int j = 0; j < OceaniaSea.LINES; j++) {
                best = Math.min(best, Math.abs(Math.IEEEremainder(Math.atan2(l.z(), l.x()) - OceaniaSea.line(j, (float) r), 2 * Math.PI)) * r);
            }
            lined += best < 34 ? 1 : 0;
        }
        String all = logs.size() + " logs, " + lined + " of them in the lines";
        System.out.println(all);
        assertTrue(logs.size() > 700 && logs.size() < 2600, all);
        assertTrue(lined > 0.6 * logs.size(), all);
    }
}
