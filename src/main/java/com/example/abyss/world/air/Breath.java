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
 *   <tr><td>0.04–0.40</td><td>{@link Stage#OUT_BREATH}</td><td>dies away from 1</td></tr>
 *   <tr><td>0.40–0.50</td><td>{@link Stage#LULL}</td><td>about 0</td></tr>
 *   <tr><td>0.50–0.86</td><td>{@link Stage#IN_BREATH}</td><td>down to −0.6 and back</td></tr>
 *   <tr><td>0.86–1</td><td>{@link Stage#WARNING}</td><td>about 0: the whirlpool slows, its core narrows</td></tr>
 * </table>
 */
public final class Breath {

    /** One cycle, in seconds. It divides the renderers' one-hour clock, so the cycle stays whole. */
    public static final float PERIOD = 300f;
    static final float ERUPTION_END = 0.04f;
    static final float OUT_END = 0.40f;
    static final float IN_START = 0.50f;
    static final float WARNING_START = 0.86f;
    /** The in-breath's strongest flow, against the out-breath's 1. */
    static final float IN_PEAK = 0.6f;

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
            // Dies away: fast at first, then slowly to nothing.
            float t = (p - ERUPTION_END) / (OUT_END - ERUPTION_END);
            float left = 1f - t;
            return left * left * (1f + t);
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
