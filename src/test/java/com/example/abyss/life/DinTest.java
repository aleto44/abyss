package com.example.abyss.life;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DinTest {

    @Test
    void feetAreHeardTwiceAStrideAndHammersOnceABlow() {
        int steps = 0;
        long was = Din.beats(Actor.Doing.WALK, 0, 0);
        for (int i = 1; i < 1000; i++) {
            float step = (float) (i * 0.02 % (2 * Math.PI)); // 3.18 strides
            long now = Din.beats(Actor.Doing.WALK, 0, step);
            steps += now > was ? 1 : 0;
            was = now;
        }
        assertEquals(6, steps, 1);
        // The hammer is heard in the same part of every blow.
        for (float t = 1.6f; t < 20; t += 0.01f) {
            if (Din.beats(Actor.Doing.HAMMER, t + 0.01f, 0) > Din.beats(Actor.Doing.HAMMER, t, 0)) {
                assertEquals(0.82, t * 0.75 % 1, 0.01);
            }
        }
    }

    /** Somebody listens at each sort of work and machine in the town: all of it is heard, and no more often than it happens. */
    @Test
    @Tag("slow")
    void aTownAtWorkIsHeard() {
        Din din = new Din();
        Map<Din.Work, Integer> did = new EnumMap<>(Din.Work.class);
        Set<Din.Engine> ran = EnumSet.noneOf(Din.Engine.class);
        int[] people = new int[1];
        din.setEar(new Din.Ear() {
            @Override
            public void did(Din.Work work, double x, double y, double z) {
                did.merge(work, 1, Integer::sum);
            }

            @Override
            public void runs(Din.Engine engine, int which, double x, double y, double z, float speed) {
                assertTrue(speed >= 0 && speed <= 1);
                if (speed > 0.2f) {
                    ran.add(engine);
                }
            }

            @Override
            public void person(double x, double y, double z) {
                people[0]++;
            }
        });
        // Where and when each sort of machine moves, and each sort of work is done.
        List<Mover> movers = new ArrayList<>();
        Cast cast = Life.cast(42, movers, new Clock());
        Map<Object, double[]> places = new HashMap<>();
        Mover.Pose a = new Mover.Pose();
        Mover.Pose b = new Mover.Pose();
        for (Mover m : movers) {
            Din.Engine e = Din.engine(m);
            for (double s = 0; e != null && s < 3600 && !places.containsKey(e); s += 5) {
                m.at(s, a);
                m.at(s + 1, b);
                if (!a.gone && !b.gone && Math.abs(a.x - b.x) + Math.abs(a.y - b.y) + Math.abs(a.z - b.z) + Math.abs(a.yaw - b.yaw) + Math.abs(a.tilt - b.tilt) > 0.05) {
                    places.put(e, new double[]{s, a.x, a.y, a.z});
                }
            }
        }
        Timeline.Moment moment = new Timeline.Moment();
        for (Person p : cast.people) {
            for (double s = 0; s < 3600 && places.size() < Din.Work.values().length + Din.Engine.values().length; s += 20) {
                p.doings.at(s - p.late, moment);
                Din.Work w = Din.work(moment.doing);
                if (w != null) {
                    places.putIfAbsent(w, new double[]{s, moment.x, moment.y, moment.z});
                }
            }
        }
        int frames = 0;
        for (double[] at : places.values()) {
            for (int f = 0; f < 150; f++) {
                double s = at[0] + f / 30.0;
                for (Mover m : movers) {
                    m.at(s, a);
                    if (!a.gone) {
                        din.machine(m, a, away2(at, a.x, a.y, a.z), 1f / 30);
                    }
                }
                for (Person p : cast.people) {
                    p.doings.at(s - p.late, moment);
                    din.person(p, moment, away2(at, moment.x, moment.y, moment.z));
                }
                frames++;
            }
        }
        assertEquals(EnumSet.allOf(Din.Engine.class), ran);
        // Nobody saws by themselves so far: that is two in a pit, and it is their saw that is heard.
        assertEquals(EnumSet.complementOf(EnumSet.of(Din.Work.SAW)), did.keySet(), did::toString);
        assertTrue(people[0] > frames, "people near: " + people[0] + " in " + frames);
        double seconds = frames / 30.0;
        did.forEach((w, n) -> assertTrue(n / seconds < 80, w + " " + n / seconds + " a second"));
        System.out.printf("Heard in %.0f s: %s%n", seconds, did);
    }

    private static double away2(double[] at, double x, double y, double z) {
        return (at[1] - x) * (at[1] - x) + (at[2] - y) * (at[2] - y) + (at[3] - z) * (at[3] - z);
    }
}
