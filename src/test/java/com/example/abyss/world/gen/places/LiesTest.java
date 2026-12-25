package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Spot.Lie;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The spots that places are built on: there are some of each sort, and there is ground where they say. */
@Tag("slow")
class LiesTest {

    @ParameterizedTest
    @ValueSource(longs = {42, 1749940626L})
    void spotsHaveGround(long seed) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        StringBuilder poor = new StringBuilder();
        for (Layer layer : Layer.values()) {
            long start = System.nanoTime();
            List<Spot> all = Lies.of(seed, layer, generator);
            double ms = (System.nanoTime() - start) / 1e6;
            Map<Lie, List<Spot>> by = new EnumMap<>(Lie.class);
            all.forEach(s -> by.computeIfAbsent(s.lie(), k -> new ArrayList<>()).add(s));
            by.forEach((lie, spots) -> {
                int some = Math.min(24, spots.size());
                int good = 0;
                for (int i = 0; i < some; i++) {
                    good += ground(spots.get((int) ((i + 0.5) * spots.size() / some)), generator) ? 1 : 0;
                }
                System.out.printf(Locale.ROOT, "seed %d %s %s: %d spots, %d of %d have ground (%.0f ms)%n", seed, layer, lie, spots.size(), good, some, ms);
                if (good < 0.6 * some) {
                    poor.append(layer).append(' ').append(lie).append(": ").append(good).append(" of ").append(some).append('\n');
                }
            });
        }
        assertTrue(poor.isEmpty(), poor.toString());
    }

    private static boolean ground(Spot s, ProceduralGenerator generator) {
        int x = (int) Math.floor(s.x());
        int y = (int) Math.floor(s.y());
        int z = (int) Math.floor(s.z());
        Canvas on = new Canvas(generator::ground, generator.scratch(), x - 40, y - 24, z - 40, x + 40, y + 24, z + 40);
        if (s.lie() == Lie.LIMB) {
            // Wood right over it, and nothing for a long way below.
            double under = s.y() - 12 - on.floor(s.x(), s.z(), s.y() - 12, 1, 10);
            return on.over(s.x(), s.y() - 3, s.z(), 6) < 6 && Double.isNaN(under);
        }
        Spot at = Places.open(s, on);
        double floor = on.floor(at.x(), at.z(), at.y(), 7, 9);
        return !Double.isNaN(floor) && on.over(at.x(), floor, at.z(), 2) >= 1.75;
    }
}
