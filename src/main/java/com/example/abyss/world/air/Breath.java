package com.example.abyss.world.air;

/**
 * The abyss's breath: the Boiler erupts on a cycle, and each eruption drives air up the shaft
 * (the out-breath); then the steam cools to rain, the pressure drops and air is drawn back down
 * (the in-breath). See {@code docs/game/lore.md}, "The breath".
 * <p>
 * Everything here is a function of world time alone, so every player sees the same breath
 * without anything being sent between them. One cycle is {@value #PERIOD} seconds, starting with
 * an eruption:
 * <table>
 *   <tr><th>Phase</th><th>Stage</th><th>Flow</th></tr>
 *   <tr><td>0–0.04</td><td>{@link Stage#ERUPTION}</td><td>rises fast to 1</td></tr>
 *   <tr><td>0.04–0.40</td><td>{@link Stage#OUT_BREATH}</td><td>1 until 0.24, a minute of it, then dies away</td></tr>
 *   <tr><td>0.40–0.50</td><td>{@link Stage#LULL}</td><td>about 0</td></tr>
 *   <tr><td>0.50–0.86</td><td>{@link Stage#IN_BREATH}</td><td>down to −0.55 and back</td></tr>
 *   <tr><td>0.86–1</td><td>{@link Stage#WARNING}</td><td>about 0: the whirlpool slows, its core narrows</td></tr>
 * </table>
 */
public final class Breath {

    /** One cycle, in seconds. It divides the renderers' one-hour clock, so the cycle stays whole. */
    public static final float PERIOD = 300f;
    static final float ERUPTION_END = 0.04f;
    /** Until here the out-breath holds: a minute, long enough to carry somebody up the whole Throat. */
    static final float HOLD_END = 0.24f;
    static final float OUT_END = 0.40f;
    static final float IN_START = 0.50f;
    static final float WARNING_START = 0.86f;
    /** The in-breath's strongest flow, against the out-breath's 1. */
    public static final float IN_PEAK = 0.55f;

    public enum Stage { ERUPTION, OUT_BREATH, LULL, IN_BREATH, WARNING }

    private Breath() {
    }

    /** Where in the cycle {@code seconds} falls, 0 (an eruption starts) to 1. */
    public static float phase(float seconds) {
        float p = seconds / PERIOD;
        return p - (float) Math.floor(p);
    }

    /** Where in the cycle the eruption ends (it starts at 0). */
    public static float eruptionEnd() {
        return ERUPTION_END;
    }

    public static Stage stage(float seconds) {
        float p = phase(seconds);
        if (p < ERUPTION_END) {
            return Stage.ERUPTION;
        }
        if (p < OUT_END) {
            return Stage.OUT_BREATH;
        }
        if (p < IN_START) {
            return Stage.LULL;
        }
        return p < WARNING_START ? Stage.IN_BREATH : Stage.WARNING;
    }

    /**
     * How hard the breath blows, −1 to 1: positive is the out-breath, air going up the shaft;
     * negative the in-breath, going down. It changes smoothly except at an eruption's start.
     */
    public static float flow(float seconds) {
        float p = phase(seconds);
        if (p < ERUPTION_END) {
            float t = p / ERUPTION_END;
            return t * t * (3f - 2f * t);
        }
        if (p < OUT_END) {
            return holds(p);
        }
        if (p < IN_START) {
            return 0f;
        }
        if (p < WARNING_START) {
            float t = (p - IN_START) / (WARNING_START - IN_START);
            return -IN_PEAK * (float) Math.sin(Math.PI * t);
        }
        return 0f;
    }

    /** What is left of the out-breath once it blows: all of it for a minute, and then less and less. */
    private static float holds(float p) {
        float t = Math.clamp((p - HOLD_END) / (OUT_END - HOLD_END), 0f, 1f);
        return 1f - t * t * (3f - 2f * t);
    }

    /** How long the front takes from one end of a tube like the Throat to the other, in seconds; how long after the eruption it is at the lower end; and how soon it blows with all it has. */
    static final float FRONT = 10f;
    static final float FRONT_FROM = 4f;
    static final float FRONT_RISES = 2.5f;

    /**
     * How hard it blows in a tube, −1 to 1, some way up it (0 its lower end, 1 its upper): there the breath has a front. The out-breath comes up from below and is there
     * from one moment to the next; the in-breath comes down from above.
     */
    public static float flow(float seconds, float up) {
        float p = phase(seconds);
        if (p >= OUT_END) {
            return p < IN_START ? 0f : Math.min(0f, flow(seconds - FRONT * (1f - up)));
        }
        float since = p * PERIOD - FRONT_FROM - FRONT * up;
        float t = Math.clamp(since / FRONT_RISES, 0f, 1f);
        return t * t * (3f - 2f * t) * holds(p);
    }

    /** How many seconds it is until the out-breath's front gets so far up the tube; 0 or less once it has been there, and in the in-breath. */
    public static float untilFront(float seconds, float up) {
        float left = FRONT_FROM + FRONT * up - phase(seconds) * PERIOD;
        return left < 0f ? 0f : left;
    }

    /** From here on it blows harder than anything with wings holds its own in, in a tube: they sit it out. */
    static final float GALE = 0.4f;

    /** Whether it blows like that some way up a tube, or will within so many seconds (no more than it lasts). */
    public static boolean gale(float seconds, float up, float soon) {
        return Math.abs(flow(seconds, up)) > GALE || Math.abs(flow(seconds + soon * 0.5f, up)) > GALE || Math.abs(flow(seconds + soon, up)) > GALE;
    }

    /**
     * How near the next eruption is, 0 until the warning starts and 1 as it erupts: the
     * whirlpool slows and its core narrows by this much (the warning a player can learn).
     */
    public static float warning(float seconds) {
        float p = phase(seconds);
        if (p < WARNING_START) {
            return 0f;
        }
        float t = (p - WARNING_START) / (1f - WARNING_START);
        return t * t * (3f - 2f * t);
    }

    /** Seconds until the next eruption starts. */
    public static float untilEruption(float seconds) {
        return (1f - phase(seconds)) * PERIOD;
    }
}
