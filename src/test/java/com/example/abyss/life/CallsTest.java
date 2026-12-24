package com.example.abyss.life;

import com.badlogic.gdx.math.Vector3;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownPlan;
import com.example.abyss.world.voxel.VoxelData;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CallsTest {

    private static final float DT = 1 / 30f;

    /** What one calls in so many seconds. */
    private static List<Din.Call> hears(Calls c, double seconds, boolean awake, boolean scared, boolean near) {
        List<Din.Call> out = new ArrayList<>();
        for (int i = 0; i < seconds / DT; i++) {
            Din.Call now = c.tick(DT, awake, scared, near);
            if (now != null) {
                out.add(now);
            }
        }
        return out;
    }

    @Test
    void eachCallsNowAndThenAndNotAsleep() {
        for (String kind : List.of("goat", "sheep", "hen", "dog", "cat", "gull", "swallow", "bonedropper")) {
            int n = 0;
            for (int i = 0; i < 20; i++) {
                n += hears(new Calls(kind, i), 600, true, false, false).size();
                assertEquals(List.of(), hears(new Calls(kind, i), 600, false, true, true), kind + " calls in its sleep");
            }
            double each = 20 * 600.0 / n;
            assertTrue(each > 15 && each < 400, kind + ": every " + each + " s");
        }
        assertEquals(List.of(), hears(new Calls("hare", 1), 600, true, true, true));
        assertNull(new Calls("goat", 1).tick(0, true, true, true), "a still picture is silent");
    }

    @Test
    void someOfThoseThatAreFrightenedCryOutOnceEachAndNotTogether() {
        int cried = 0;
        List<Integer> when = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            Calls c = new Calls("hen", i);
            for (int f = 0; f < 30; f++) {
                if (c.tick(DT, true, true, false) == Din.Call.HEN_SCARED) {
                    cried++;
                    when.add(f);
                }
            }
        }
        assertTrue(cried > 12 && cried < 36, cried + " of 40");
        assertTrue(when.stream().distinct().count() > 8, when::toString);
    }

    @Test
    void aDogBarksAtWhoeverComesAndThenKnowsThem() {
        for (int i = 0; i < 10; i++) {
            Calls c = new Calls("dog", i);
            int n = hears(c, 5, true, false, true).size();
            assertTrue(n >= 2 && n <= 6, "barks " + n);
            assertTrue(hears(c, 60, true, false, true).size() <= 1, "it has seen them now");
            hears(c, 60, true, false, false);
            assertTrue(hears(c, 5, true, false, true).size() >= 2, "they were away a while");
        }
    }

    /** Somebody stands at a farm for some minutes, and then something bangs. */
    @Test
    @Tag("slow")
    void aFarmIsHeard() {
        TownMap map = TownMap.of(42);
        TownMap.Building farm = map.all(TownPlan.Kind.FARM).getFirst();
        double[] at = farm.door();
        World world = new World();
        ProceduralGenerator generator = new ProceduralGenerator(42);
        int bx = (int) Math.floor(at[0]) >> 5;
        int by = farm.y() >> 5;
        int bz = (int) Math.floor(at[1]) >> 5;
        for (int cx = bx - 1; cx <= bx + 1; cx++) {
            for (int cz = bz - 1; cz <= bz + 1; cz++) {
                for (int cy = by - 1; cy <= by + 1; cy++) {
                    VoxelData d = generator.generateChunk(cx, cy, cz);
                    world.putChunk(Chunk.fromBlocks(cx, cy, cz, d.getBlocks(), d.fine().finish(d.getBlocks())));
                }
            }
        }
        Wild wild = new Wild(42, map, List.of());
        wild.around.hour = 11;
        Din din = new Din();
        Map<Din.Call, Integer> calls = new EnumMap<>(Din.Call.class);
        din.setEar(new Din.Ear() {
            @Override
            public void did(Din.Work work, double x, double y, double z) {
            }

            @Override
            public void runs(Din.Engine engine, int which, double x, double y, double z, float speed) {
            }

            @Override
            public void person(double x, double y, double z) {
            }

            @Override
            public void calls(Din.Call call, double x, double y, double z, float size) {
                calls.merge(call, 1, Integer::sum);
                assertTrue(size > 0.5 && size < 2, "size " + size);
            }
        });
        wild.heardBy(din);
        Vector3 eye = new Vector3((float) at[0], farm.y() + 1.6f, (float) at[1]);
        Stage stage = new Stage();
        double t = 0;
        // Out of the dog's sight at first.
        for (; t < 240; t += DT) {
            wild.frame(world, stage, eye, t, DT, at[0] + 60, farm.y(), at[1]);
        }
        System.out.println("At a farm in four minutes: " + calls);
        int clucks = calls.getOrDefault(Din.Call.HEN, 0);
        assertTrue(clucks > 10 && clucks < 240, "clucks " + clucks);
        assertTrue(calls.values().stream().mapToInt(Integer::intValue).sum() < 700, "it doesn't stop: " + calls);
        assertEquals(0, calls.getOrDefault(Din.Call.HEN_SCARED, 0));
        int barks = calls.getOrDefault(Din.Call.DOG, 0);
        for (int i = 0; i < 90; i++, t += DT) {
            wild.frame(world, stage, eye, t, DT, at[0], farm.y(), at[1]);
        }
        assertTrue(calls.getOrDefault(Din.Call.DOG, 0) > barks, "the dog barks at who comes: " + calls);
        wild.around.bang = new double[]{at[0] + 5, farm.y(), at[1], 60};
        wild.frame(world, stage, eye, t, DT, at[0], farm.y(), at[1]);
        wild.around.bang = null;
        for (int i = 0; i < 60; i++, t += DT) {
            wild.frame(world, stage, eye, t, DT, at[0], farm.y(), at[1]);
        }
        assertTrue(calls.getOrDefault(Din.Call.HEN_SCARED, 0) > 0, "the hens don't mind a bang: " + calls);
    }
}
