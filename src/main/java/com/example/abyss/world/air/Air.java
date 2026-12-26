package com.example.abyss.world.air;

/**
 * The world's clock for everything that moves on its own (water, waves, wind, the breath), and
 * the wind it drives. Renderers read the time from here instead of keeping their own, so water,
 * waves, plants and the breath stay in step, and pictures can hold all of them still at once.
 * <p>
 * It is the simulation's clock: it advances with the fixed ticks ({@link #tick}), so a body and
 * the waves under it are always worked out at the same moment. Drawing uses {@link #drawTime},
 * the moment between the last two ticks that the bodies are drawn at too ({@link #frame}), so
 * a body standing on a log is drawn on it, never a frame ahead or behind.
 * <p>
 * The time runs to an hour and starts over, which keeps it precise in shaders; the breath's
 * cycle divides the hour, so it carries on unbroken. The world's {@link #age} never starts over:
 * it is what edits are stamped with and what regrowth runs on.
 */
public final class Air {

    static final float WRAP = 3600f;

    public final Wind wind;
    public final Eruption eruption;
    /** What time of day it is: {@link #now} says so in seconds since the first midnight. */
    public final Day day = new Day();
    /** The water a giant takes along with it as it swims, or null. */
    public com.example.abyss.world.water.Wash wash;
    private float seconds;
    private float previous;
    private float drawn;
    private double age;

    public Air(long seed) {
        wind = new Wind(seed);
        eruption = new Eruption(seed);
    }

    /** One fixed tick of the simulation. */
    public void tick(float dt) {
        age += dt;
        previous = seconds;
        seconds = (seconds + dt) % WRAP;
        drawn = seconds;
    }

    /**
     * Sets the time to draw this frame at: between the last tick and this one, as the bodies are
     * drawn ({@code alpha} 0 is the last tick, as in {@code Body.lerpX}).
     */
    public void frame(float alpha) {
        float span = seconds - previous;
        if (span < 0f) {
            span += WRAP; // the clock started over between the two ticks
        }
        drawn = (previous + span * alpha) % WRAP;
    }

    /** Sets the time directly: for pictures that must come out the same every run. */
    public void setTime(float seconds) {
        this.seconds = seconds % WRAP;
        previous = this.seconds;
        drawn = this.seconds;
    }

    /** Seconds of play since the world was new: only while the game runs, never while it is shut. */
    public double age() {
        return age;
    }

    public void setAge(double seconds) {
        age = seconds;
    }

    /** Seconds since the first midnight, for all that goes by the hour ({@link Day}). */
    public double now() {
        return day.now(age);
    }

    /** The hour, 0 to 24. */
    public double hour() {
        return day.hour(age);
    }

    /** The simulation's time: what bodies, swimming and pushes are worked out at. */
    public float time() {
        return seconds;
    }

    /** The time to draw at this frame ({@link #frame}). */
    public float drawTime() {
        return drawn;
    }

    /** The wind at a point now, blocks per second, into {@code out}. */
    public void wind(float x, float y, float z, float[] out) {
        wind.at(x, y, z, seconds, out);
    }

    /**
     * The eruption's push at a point now: the velocity it carries a body to in out[0..2], how
     * strongly in out[3] ({@link Eruption#push}). False where nothing pushes.
     */
    public boolean push(float x, float y, float z, float[] out) {
        return eruption.push(x, y, z, seconds, out);
    }
}
