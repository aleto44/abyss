package com.example.abyss.delve;

import com.example.abyss.item.Kind;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The lives of the other delvers over thousands of hours, on a few seeds. */
class CareersTest {

    private static final int SEEDS = 12;
    private static final int DAYS = 100;

    private static long of(Careers c, int from, int to) {
        return c.lives.stream().filter(l -> l.rank() >= from && l.rank() <= to).count();
    }

    @Test
    void thereAreAlwaysSomeOfEveryKind() {
        double hostile = 0;
        double all = 0;
        for (int s = 0; s < SEEDS; s++) {
            Careers c = Careers.of(s);
            for (int d = 0; d <= DAYS; d++) {
                c.until((Careers.BEFORE + d) * 24);
                int day = d;
                int seed = s;
                assertTrue(of(c, 0, 1) >= 5, () -> "beginners: " + of(c, 0, 1) + " on day " + day + " of seed " + seed);
                assertTrue(of(c, 2, 4) >= 9 && of(c, 3, 4) >= 3 && of(c, 4, 4) >= 1, () -> "of rank 2 to 4 " + of(c, 2, 4) + ", 3 and 4 " + of(c, 3, 4) + ", 4 " + of(c, 4, 4) + " on day " + day + " of seed " + seed);
                assertTrue(c.lives.size() <= Careers.MANY + Careers.ROOKIES, () -> c.lives.size() + " of them");
                assertTrue(c.lives.stream().filter(l -> l.has.contains(Kind.THIN_EDGE)).count() < 2, "one Thin Edge at a time");
                hostile += c.lives.stream().filter(Life::hostile).count();
                all += c.lives.size();
            }
        }
        double part = hostile / all;
        assertTrue(part > 0.25 && part < 0.5, () -> "hostile: " + part);
    }

    @Test
    void whoeverThePlayerKillsIsGoneAndBeginnersKeepComing() {
        for (int s = 0; s < SEEDS; s++) {
            Careers c = Careers.of(s);
            List.copyOf(c.lives).stream().filter(l -> l.rank() > 0).forEach(c::killed);
            assertEquals(0, of(c, 1, 4), "nothing holds up what the player does");
            int came = 0;
            for (int d = 1; d <= 40; d++) {
                came += c.lives.size();
                List.copyOf(c.lives).forEach(c::killed);
                c.until((Careers.BEFORE + d) * 24);
            }
            int n = came;
            assertTrue(n > 25, () -> n + " came in 40 days");
            c.until((Careers.BEFORE + 40 + 120) * 24);
            assertTrue(of(c, 3, 4) > 0, "in time some have come far again");
        }
    }

    /** However it is cut up, the same comes of it: the player's comings and goings make no difference to those far away. */
    @Test
    void itGoesTheSameWayInOneGoOrInMany() {
        Careers one = new Careers(7);
        one.until(3000);
        Careers many = new Careers(7);
        for (double h = 0; h <= 3000; h += 0.37) {
            many.until(h);
        }
        many.until(3000);
        assertEquals(one.lives.stream().map(l -> l.name + l.rank() + l.at + l.has + l.story).toList(), many.lives.stream().map(l -> l.name + l.rank() + l.at + l.has + l.story).toList());
    }

    @Test
    void whoGoesTogetherIsInOnePlaceAndNobodyDeadGoesOn() {
        Careers c = Careers.of(3);
        for (int h = 0; h < 2400; h += 6) {
            c.until(Careers.BEFORE * 24 + h);
            for (Life l : c.lives) {
                assertTrue(l.active() && l.health > 0 && l.health <= 1, () -> l.name + " " + l.health);
                assertTrue(l.with == null || l.with.with == l && l.with.active(), () -> l.name + " and " + l.with.name);
            }
        }
    }
}
