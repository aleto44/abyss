package com.example.abyss.world.air;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The sun, the moon and the hour. */
class DayTest {

    private static double at(double day, double hour) {
        return (day * 24 + hour) * Day.HOUR;
    }

    @Test
    void itBeginsInTheMorningAndADayIsAsLongAsItSays() {
        Day d = new Day();
        assertEquals(Day.STARTS, d.hour(0), 1e-9);
        assertEquals(Day.STARTS, d.hour(Day.LENGTH), 1e-9);
        assertEquals(Day.STARTS + 1, d.hour(Day.HOUR), 1e-9);
    }

    @Test
    void aThirdOfItIsNight() {
        int night = 0;
        for (int i = 0; i < 2400; i++) {
            night += Day.isNight(at(3, i / 100.0)) ? 1 : 0;
        }
        assertEquals(1 / 3.0, night / 2400.0, 0.02);
        assertTrue(Day.light(at(3, 12)) > 0.98f);
        assertTrue(Day.light(at(3, 0)) < 0.35f);
    }

    /** No jump anywhere through nine days: neither in how light it is nor in where the sun is. */
    @Test
    void lightComesAndGoesByAndBy() {
        float last = Day.light(0);
        for (double t = 0; t < 9 * Day.LENGTH; t += 0.5) {
            float now = Day.light(t);
            assertTrue(now >= 0 && now <= 1, now + " at " + t);
            assertTrue(Math.abs(now - last) < 0.01, "jumps at the hour " + Day.hourOf(t));
            last = now;
        }
    }

    @Test
    void aFullMoonIsLighterThanNone() {
        Day d = new Day();
        d.hold(23, false);
        float full = Day.light(d.now(0));
        d.hold(23, true);
        float none = Day.light(d.now(0));
        assertTrue(full > none * 2, full + " and " + none);
        assertTrue(d.isHeld());
        assertEquals(23, d.hour(12345), 1e-6);
        d.hold(Double.NaN, false);
        assertFalse(d.isHeld());
    }

    @Test
    void settingTheHourKeepsTheDay() {
        Day d = new Day();
        double age = 5.2 * Day.LENGTH;
        long day = Day.dayOf(d.now(age));
        d.set(22, age);
        assertEquals(22, d.hour(age), 1e-6);
        assertEquals(day, Day.dayOf(d.now(age)));
        assertEquals(7 * Day.HOUR, Day.until(d.now(age), 5), 1e-6);
    }
}
