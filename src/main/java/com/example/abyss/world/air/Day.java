package com.example.abyss.world.air;

import com.example.abyss.WorldConstants;

/**
 * The time of day, and the sun and the moon with it. Hours run from 0 to 24 as they do anywhere, but a whole day goes by in
 * {@link WorldConstants#DAY_SECONDS}. The sun is up from {@value #SUNRISE} to {@value #SUNSET}; all light that comes down the shaft is
 * its light, so the night is dark on every layer. The moon stands over the pit at night and lights it as much as there is of it: it is
 * full every {@value #MOON_DAYS} days, and in between there is a night without any.
 * <p>
 * It is the world's {@link Air#age} and a shift, which is saved with the world: setting the clock changes nothing else. A picture may
 * {@link #hold} an hour. Everything here is worked out of the seconds since the first midnight, so anything may be asked about any time.
 */
public final class Day {

    public static final double LENGTH = WorldConstants.DAY_SECONDS;
    public static final double HOUR = LENGTH / 24;
    public static final double SUNRISE = 5;
    public static final double SUNSET = 21;
    /** The hour at which the sun stands highest. */
    private static final double NOON = (SUNRISE + SUNSET) / 2;
    /** How long the moon is up before and after the middle of the night. */
    private static final double MOON_UP = 5;
    public static final int MOON_DAYS = 8;
    /** The day whose night has the first full moon: the second, so the first night in a new world is a bright one. */
    private static final int FIRST_FULL = 1;
    /** When a new world begins, and what an old one finds the time to be that was saved before there were days. */
    public static final double STARTS = 8;
    /**
     * The hour of late afternoon that all pictures are taken at unless they say otherwise: it was always this time of day before there
     * were others.
     */
    public static final double AFTERNOON = 17.373;

    /** Where the sun stands at noon, 62 degrees up in the south (+z), and where it sets: about west (+x). */
    private static final double HIGH = Math.toRadians(62);
    private static final double WEST = Math.toRadians(6.67);
    private static final double MOON_HIGH = Math.toRadians(56);

    private double shift = STARTS * HOUR;
    private double held = Double.NaN;

    /** Seconds since the first midnight, by the world's age. */
    public double now(double age) {
        return Double.isNaN(held) ? age + shift : held;
    }

    /** The hour, 0 to 24, by the world's age. */
    public double hour(double age) {
        return hourOf(now(age));
    }

    public static double hourOf(double now) {
        double h = now / HOUR % 24;
        return h < 0 ? h + 24 : h;
    }

    /** Which day it is, from 0. Days begin at midnight. */
    public static long dayOf(double now) {
        return (long) Math.floor(now / LENGTH);
    }

    /** Makes it this hour of the day it is, whatever the world's age. */
    public void set(double hour, double age) {
        if (Double.isNaN(held)) {
            shift = (dayOf(now(age)) * 24 + hour) * HOUR - age;
        } else {
            held = (dayOf(held) * 24 + hour) * HOUR;
        }
    }

    /** From now on it is always this hour, of a night with a full moon or with none; or, for NaN, time goes on again. */
    public void hold(double hour, boolean newMoon) {
        // After midnight it is still the moon of the evening before.
        int day = FIRST_FULL + (hour < 12 ? 1 : 0) + (newMoon ? MOON_DAYS / 2 : 0);
        held = Double.isNaN(hour) ? Double.NaN : (day * 24 + hour) * HOUR;
    }

    /** Stops it at the hour it is. */
    public void freeze(double age) {
        held = now(age);
    }

    public boolean isHeld() {
        return !Double.isNaN(held);
    }

    public double shift() {
        return shift;
    }

    public void setShift(double seconds) {
        shift = seconds;
    }

    /** Seconds from now to the next time it is some hour. */
    public static double until(double now, double hour) {
        double to = (hour - hourOf(now)) * HOUR;
        return to <= 0 ? to + LENGTH : to;
    }

    /** Whether the sun is down. */
    public static boolean isNight(double now) {
        double h = hourOf(now);
        return h < SUNRISE || h >= SUNSET;
    }

    // ------------------------------------------------------------------ the sun and the moon

    /** Which way the sun is, into {@code out}; under the horizon at night. */
    public static void sun(double hour, float[] out) {
        double off = hour - NOON;
        off = off > 12 ? off - 24 : off < -12 ? off + 24 : off;
        circle(off / (SUNSET - NOON) * Math.PI / 2, HIGH, out);
    }

    /** Which way the moon is: up from an hour before the sun sets to an hour after it rises. */
    public static void moon(double hour, float[] out) {
        double off = hour - (NOON + 12);
        off = off < -12 ? off + 24 : off;
        circle(Math.clamp(off / MOON_UP * Math.PI / 2, -2.2, 2.2), MOON_HIGH, out);
    }

    /** A place on a circle through the south, {@code high} up there, that meets the horizon in the east and the west. */
    private static void circle(double turned, double high, float[] out) {
        double south = Math.cos(turned) * Math.cos(high);
        double west = Math.sin(turned);
        out[0] = (float) (west * Math.cos(WEST) - south * Math.sin(WEST));
        out[1] = (float) (Math.cos(turned) * Math.sin(high));
        out[2] = (float) (west * Math.sin(WEST) + south * Math.cos(WEST));
    }

    /** How far the moon of a night is through its days: 0 new, 0.5 full. A night has the moon of the evening it began in. */
    public static double moonAge(double now) {
        long evening = (long) Math.floor((now / HOUR - 12) / 24);
        return Math.floorMod(evening - FIRST_FULL + MOON_DAYS / 2, MOON_DAYS) / (double) MOON_DAYS;
    }

    /** How much of the moon is lit, 0 to 1. */
    public static float moonLit(double now) {
        return (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * moonAge(now)));
    }

    /** How light the sky makes it, 0 to 1: 1 with the sun well up, falling while it sets, to what the moon gives at night. */
    public static float light(double now) {
        float[] d = new float[3];
        double hour = hourOf(now);
        sun(hour, d);
        float day = smooth(-0.14f, 0.22f, d[1]);
        moon(hour, d);
        float moon = moonLit(now) * smooth(-0.05f, 0.35f, d[1]);
        return Math.max(day, WorldConstants.NEW_MOON_LIGHT + (WorldConstants.FULL_MOON_LIGHT - WorldConstants.NEW_MOON_LIGHT) * moon);
    }

    static float smooth(float from, float to, float x) {
        float t = Math.clamp((x - from) / (to - from), 0f, 1f);
        return t * t * (3 - 2 * t);
    }
}
