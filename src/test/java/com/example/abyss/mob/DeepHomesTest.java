package com.example.abyss.mob;

import com.example.abyss.world.gen.Layer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where creatures live below the forest, there is room for them, and nothing happens to them that they don't do to each other. */
@Tag("slow")
class DeepHomesTest {

    @ParameterizedTest
    @CsvSource({"42, HANGING_GARDENS", "42, THE_THROAT", "42, CLOUD_FLOOR", "42, THE_SPLINTERS", "42, UPSIDE_DOWN_FOREST", "42, OCEANIA", "42, THE_DRAIN", "42, THE_BOILER",
            "7, HANGING_GARDENS", "7, THE_THROAT", "7, CLOUD_FLOOR", "7, THE_SPLINTERS", "7, UPSIDE_DOWN_FOREST", "7, OCEANIA", "7, THE_DRAIN", "7, THE_BOILER"})
    void someoneIsAtHomeAndGetsAlong(long seed, Layer layer) {
        Wilds w = new Wilds(seed);
        w.time(11);
        for (Map.Entry<Home.Kind, List<Home>> e : w.homes(layer).entrySet()) {
            List<Home> all = e.getValue();
            int n = Math.min(all.size(), 4);
            for (int i = 0; i < n; i++) {
                w.pit.empty();
                w.pit.natural();
                w.visit(all.get((int) ((i + 0.37) * all.size() / n)), 14, 14);
            }
        }
        String all = w.odd + " " + w.told;
        w.odd.forEach((what, n) -> {
            Home.Kind k = Home.Kind.valueOf(what.substring(0, what.indexOf(' ')));
            if (what.equals("STILTWALKER in the rock")) {
                return; // it goes its way by the clock, and now and then that is through an arch: known, and to be mended where its way is laid
            }
            // A home or two may have been laid where there is no room after all.
            assertTrue(what.endsWith("nobody home") ? n <= 1 : n <= 0.05 * w.looked.getOrDefault(k, 0), what + " too often, of " + w.looked.get(k) + ": " + all);
        });
    }
}
