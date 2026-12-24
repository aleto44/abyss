package com.example.abyss.mob;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Minutes among them on the real ledges: they stand on the ground, get along, and leave whoever goes by alive. */
@Tag("slow")
class RambleTest {

    @ParameterizedTest
    @CsvSource({"42, 0, 1, 8", "42, 5, 2, 19", "7, 8, 4, 23", "42, 12, 5, 19", "7, 14, 1, 22", "7, 11, 3, 9"})
    void nothingFallsSinksOrHangs(long seed, int level, double at, double hour) {
        Ramble r = new Ramble(seed);
        r.walk(level, at, 240, hour);
        String all = r.seen + " " + r.odd + " " + r.told;
        assertTrue(r.seen.size() >= (level == 0 ? 1 : 3), all);
        int bad = r.odd.entrySet().stream().filter(e -> !e.getKey().contains("far below")).mapToInt(java.util.Map.Entry::getValue).sum();
        assertTrue(bad <= 8, all); // half seconds, among some thousands
        assertTrue(r.most < 160, all);
        // The Edge may bruise. Below it is for people who look where they go, and this one doesn't.
        assertTrue(r.hurt < (level < Homes.FOREST ? 2 : 8), r.hurt + " " + all);
    }
}
