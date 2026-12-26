package com.example.abyss.delve;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Places;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where delvers go about whom one only sees from afar. */
class RoundTest {

    @Test
    @Tag("slow")
    void mostGoSomewhereAndNobodyJumps() {
        ProceduralGenerator generator = new ProceduralGenerator(42);
        for (Layer layer : List.of(Layer.THE_EDGE, Layer.FOREST_DEPTHS, Layer.HANGING_GARDENS)) {
            List<double[]> spots = Places.of(42).spots(layer, generator);
            int go = 0;
            long t0 = System.nanoTime();
            StringBuilder long_ = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                int dice = i * 5003 + 1;
                Round r = Round.of(generator, List.of(spots.get(dice % spots.size()), spots.get((dice + 7919) % spots.size()), spots.get((dice + 2 * 7919) % spots.size())), false, dice);
                go += r.length() > 12 ? 1 : 0;
                long_.append(String.format(" %.0f", r.length()));
                double[] was = new double[4];
                double[] now = new double[4];
                r.at(0, was);
                for (double t = 0.1; t < 300; t += 0.1) {
                    r.at(t, now);
                    assertTrue(Math.hypot(now[0] - was[0], now[2] - was[2]) < 0.25 && Math.abs(now[1] - was[1]) < 1.6, layer + " " + i + " jumps at " + t);
                    System.arraycopy(now, 0, was, 0, 4);
                }
                r.at(12345, was);
                r.at(12345, now);
                assertEquals(was[0], now[0]);
            }
            System.out.printf("ROUNDS %s: %d of 8 go,%s; %.0f ms each%n", layer, go, long_, (System.nanoTime() - t0) / 8e6);
            assertTrue(go >= 4, layer + ": " + go);
        }
    }
}
