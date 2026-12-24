package com.example.abyss.life;

import com.example.abyss.world.air.Day;

/**
 * The time a town lives by: seconds since the first midnight, so that ships, lifts, shifts and beds all go by one clock and none of them drifts
 * against the others, however the hour is changed. Where the hour is held still (pictures, clips) machines and hands go on by the time that is
 * given, and only what hour it is stays.
 */
final class Clock {

    /** Seconds in a day and in an hour of it. */
    static final double DAY = Day.LENGTH;
    static final double HOUR = Day.HOUR;
    /** When most of the town begins its work, and for how long. Every round of work fits into that a whole number of times. */
    static final double MORNING = 6 * HOUR;
    static final double SHIFT = 12 * HOUR;

    /** The hour that is held, or NaN. */
    private double held = Double.NaN;
    /** What the town's time is ahead of the simulation's, which starts over every so often. */
    double ahead;

    /** Takes note of the hour; says what the town's time is at a frame drawn at {@code time}. */
    double set(Day day, double time, double age) {
        held = day.isHeld() ? day.hour(age) : Double.NaN;
        // Which of its rounds the simulation's clock is in, only the age tells.
        double t = Math.rint((age - time) / 3600) * 3600 + time + (day.isHeld() ? 0 : day.shift());
        ahead = t - time;
        return t;
    }

    /** The hour of the day at a time, 0 to 24. */
    double hour(double t) {
        if (!Double.isNaN(held)) {
            return held;
        }
        double h = t / HOUR % 24;
        return h < 0 ? h + 24 : h;
    }

    boolean held() {
        return !Double.isNaN(held);
    }

    /** The time for what is only worked by day: it goes from the morning on, and stands where it began from the evening to the next. */
    double byDay(double t) {
        double h = hour(t) * HOUR - MORNING;
        // With the hour held the time says nothing about it, and may be before the first morning.
        return h < 0 || h >= SHIFT ? 0 : t - MORNING + (held() ? DAY : 0);
    }

    /** Seconds from one hour to the next time it is another. */
    static double between(double from, double to) {
        double h = (to - from) % 24;
        return (h < 0 ? h + 24 : h) * HOUR;
    }

    /** Whether an hour is from one to another, over midnight if need be. */
    static boolean within(double hour, double from, double to) {
        return between(from, hour) < between(from, to);
    }
}
