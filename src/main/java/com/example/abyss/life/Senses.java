package com.example.abyss.life;

import com.example.abyss.light.Lights;

/**
 * How well somebody can be made out, and how well heard, by whoever has eyes and ears: guards, townspeople and animals alike. By day anybody is seen as far as
 * one sees. In the dark what counts is how much light falls on them, and a light they carry open shows from a long way off, to all it has a clear way to. A
 * covered one doesn't. What they make for noise is told apart from that: who runs is heard in the dark as well as by day.
 */
public final class Senses {

    /** With no light at all somebody is still seen from this share of how far one sees by day. */
    private static final float PITCH_DARK = 0.16f;
    /** As light as this, of 1, is as good as day. */
    private static final float PLAIN = 0.35f;
    /** A light shows from this many times as far as it lights. */
    private static final float SHOWS = 2.6f;

    private Senses() {
    }

    /** From what share of how far one sees by day somebody is made out in that much light, by eyes that keep {@code dark} of their sight without any. */
    public static float seen(float lit, float dark) {
        float least = Math.max(PITCH_DARK, dark);
        return least + (1 - least) * Math.clamp(lit / PLAIN, 0f, 1f);
    }

    /** From how far off, in blocks, a light that reaches so far shows in the dark; by day none does. */
    public static float shows(float far, float day) {
        return far * SHOWS * Math.clamp(1.2f - day * 2, 0f, 1f);
    }

    /** How much of a small light is still to be seen from right across the abyss, 0 to 1: all of it by night, nothing by day. */
    public static float glimmers(float day) {
        return Math.clamp((0.75f - day) / 0.35f, 0f, 1f);
    }

    /** How light it is by somebody, 0 to 1: by the sky, as far as that is open, and by whatever burns near. */
    public static float lit(Lights lights, Lights.Lit into, float day, float open, double x, double y, double z) {
        float sky = day * (0.25f + 0.75f * open);
        return Math.min(1, sky + (lights == null ? 0 : lights.at(x, y + 1.1, z, into).level));
    }

    /** How far somebody is heard who crouches, of what they would be going as fast upright. */
    private static final float CROUCHED = 0.6f;

    /** How far somebody is heard who goes so fast, crouched or not. */
    public static float steps(double speed, boolean crouched) {
        return steps(speed) * (crouched ? CROUCHED : 1);
    }

    /** How far somebody is heard who goes so fast, in blocks: standing still not at all. */
    public static float steps(double speed) {
        return speed < 0.3 ? 0 : speed < 2.6 ? 3 : speed < 5 ? 6 : 13;
    }
}
