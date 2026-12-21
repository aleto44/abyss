package com.example.abyss.world.water;

import com.example.abyss.world.air.Breath;
import com.example.abyss.world.air.Wind;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.drain.DrainGenerator;

/**
 * Oceania's sea surface as formulas of position and the world's time: rolling waves, the
 * whirlpool's funnel, the tide, and the currents under it. The renderer draws exactly this
 * surface (the same numbers, written out as GLSL in {@link #GLSL}), and swimmers and floating
 * things read it, so what pushes you is what you see. Nothing is simulated or stored, so every
 * machine agrees.
 * <ul>
 *   <li><b>Waves</b>: {@value #WAVES} Gerstner waves, 23 to 150 blocks long, from one
 *       prevailing direction give or take; their height grows with the wind over the sea
 *       ({@link #strength}), from a gentle swell in a calm to about 1.5 blocks.</li>
 *   <li><b>The funnel</b>: the whirlpool, {@code VORTEX / r²} below the sea, reaching the bed at
 *       the Drain's edge. It slackens as the eruption nears ({@link Breath#warning}): a fifth
 *       shallower and turning at a third of the speed. The waves die away towards it.</li>
 *   <li><b>The tide</b>: the sea rises and falls {@value #TIDE} blocks with each breath, high
 *       just after the out-breath, low as the in-breath peaks.</li>
 *   <li><b>Currents</b>: the whirlpool's swirl (counter-clockwise seen from above, as the air in
 *       its core turns), {@code 400 / r} blocks a second capped at {@value #MAX_SWIRL}, drawing
 *       slightly inwards; plus a slow drift that wanders across the sea.</li>
 * </ul>
 * The generator fills the sea with water to the funnel's level ({@link DomeGenerator}); its top
 * few blocks are {@code SEA}, which has no faces, so this surface is the only one drawn.
 */
public final class OceaniaSea {

    public static final float LEVEL = DomeGenerator.SEA;
    public static final float BOTTOM = DomeGenerator.BOTTOM;
    public static final float DRAIN_RADIUS = DrainGenerator.RADIUS;
    public static final float VORTEX = (LEVEL - BOTTOM) * DRAIN_RADIUS * DRAIN_RADIUS;
    /** How far the sea rises and falls with each breath, either way. */
    public static final float TIDE = 1.5f;
    /** Fastest the swirl gets, blocks a second, and its strength (speed × radius). */
    public static final float MAX_SWIRL = 6f;
    public static final float SWIRL = 400f;

    /** The waves: direction x, z (unit), length, height at strength 1, steepness. */
    static final int WAVES = 5;
    static final float[] WAVE = {
            0.80f, 0.60f, 150f, 0.75f, 0.55f,
            0.97f, 0.24f, 91f, 0.45f, 0.60f,
            0.55f, 0.83f, 61f, 0.30f, 0.65f,
            0.99f, -0.12f, 37f, 0.17f, 0.70f,
            0.34f, 0.94f, 23f, 0.10f, 0.70f,
    };

    private OceaniaSea() {
    }

    /** How strong the waves are for a wind of this speed (blocks a second): 0.35 to 1.6. */
    public static float strength(float windSpeed) {
        return Math.max(0.35f, Math.min(1.6f, 0.35f + windSpeed / 6f));
    }

    /** Where {@link #strength(Wind, float)} reads the wind: a ring over the open sea. */
    private static final float STATE_RING = 0.5f * (Rafts.INNER + Rafts.OUTER);
    private static final int STATE_SAMPLES = 8;

    /**
     * How strong the waves are at a time, the same over the whole sea: from the wind's mean speed
     * around a ring over the open water. It depends on the time alone, never on where it is asked
     * from, so everything reading the waves (the sea drawn, a swimmer, the logs drawn and stood
     * on) sees the same water.
     */
    public static float strength(Wind wind, float seconds) {
        float[] w = new float[3];
        float sum = 0f;
        for (int i = 0; i < STATE_SAMPLES; i++) {
            double a = 2 * Math.PI * i / STATE_SAMPLES;
            wind.at((float) (Math.cos(a) * STATE_RING), LEVEL + 4f, (float) (Math.sin(a) * STATE_RING), seconds, w);
            sum += (float) Math.sqrt(w[0] * w[0] + w[2] * w[2]);
        }
        return strength(sum / STATE_SAMPLES);
    }

    /** The tide's rise above {@link #LEVEL} at this time, ±{@value #TIDE}. */
    public static float tide(float seconds) {
        return TIDE * (float) Math.cos(2 * Math.PI * (Breath.phase(seconds) - 0.08));
    }

    /** How far the funnel is below the sea at distance r from the axis. */
    public static float funnel(float r, float seconds) {
        float slack = 1f - 0.2f * Breath.warning(seconds);
        return VORTEX * slack / Math.max(r * r, DRAIN_RADIUS * DRAIN_RADIUS);
    }

    /** How much of the waves' height there is at distance r: none in the funnel. */
    static float calm(float r) {
        float t = Math.max(0f, Math.min(1f, (r - DRAIN_RADIUS * 3f) / (DRAIN_RADIUS * 5f)));
        return t * t * (3f - 2f * t);
    }

    /**
     * The surface's height over column (x, z) at this time, for waves of this strength. Waves
     * move the water sideways too; this is the height at (x, z) itself, near enough for
     * floating and swimming.
     */
    public static float height(float x, float z, float seconds, float strength) {
        float r = (float) Math.sqrt(x * x + z * z);
        float y = LEVEL + tide(seconds) - funnel(r, seconds);
        float waves = 0f;
        for (int i = 0; i < WAVES; i++) {
            int o = 5 * i;
            float k = (float) (2 * Math.PI / WAVE[o + 2]);
            float w = (float) Math.sqrt(9.8f * k);
            float theta = k * (WAVE[o] * x + WAVE[o + 1] * z) - w * seconds + 1.7f * i;
            waves += WAVE[o + 3] * (float) Math.cos(theta);
        }
        return y + waves * strength * calm(r);
    }

    /** The current at the surface over (x, z), blocks a second, into out[0] (x) and out[1] (z). */
    public static void current(float x, float z, float seconds, float[] out) {
        float r = Math.max((float) Math.sqrt(x * x + z * z), 1f);
        float swirl = Math.min(MAX_SWIRL, SWIRL / r) * (1f - 0.7f * Breath.warning(seconds));
        float cx = -z / r * swirl - 0.25f * x / r * swirl;
        float cz = x / r * swirl - 0.25f * z / r * swirl;
        cx += 0.3f * (float) Math.sin(z / 900f + seconds * 0.010f);
        cz += 0.3f * (float) Math.cos(x / 1100f - seconds * 0.013f);
        out[0] = cx;
        out[1] = cz;
    }

    /**
     * The same as GLSL, for a shader that declares {@code u_time}, {@code u_seaStrength},
     * {@code u_tide} and {@code u_warning}: {@code seaWave(p, fade, out normalSlope)} gives the
     * displacement of the surface point over p (with waves shorter than {@code fade} blocks left
     * out), {@code seaFunnel(r)} and {@code seaCurrent(p)}.
     */
    public static final String GLSL = buildGlsl();

    private static String buildGlsl() {
        StringBuilder w = new StringBuilder();
        for (int i = 0; i < WAVE.length; i++) {
            w.append(i == 0 ? "" : ", ").append(WAVE[i]);
        }
        return """
                const float SEA_LEVEL = %s;
                const float SEA_DRAIN = %s;
                const float SEA_VORTEX = %s;
                const float SEA_SWIRL = %s;
                const float SEA_MAX_SWIRL = %s;
                const float SEA_WAVE[%d] = float[](%s);

                float seaFunnel(float r) {
                    return SEA_VORTEX * (1.0 - 0.2 * u_warning) / max(r * r, SEA_DRAIN * SEA_DRAIN);
                }

                float seaCalm(float r) {
                    return smoothstep(SEA_DRAIN * 3.0, SEA_DRAIN * 8.0, r);
                }

                // The point of the surface over p (world xz), relative to (p, SEA_LEVEL); waves
                // shorter than 'shortest' blocks are left out. slope gets d(height)/dx, dz.
                vec3 seaWave(vec2 p, float shortest, out vec2 slope) {
                    float r = length(p);
                    float calm = seaCalm(r) * u_seaStrength;
                    vec3 d = vec3(0.0, u_tide - seaFunnel(r), 0.0);
                    // The funnel's own slope, pointing outwards (down towards the axis).
                    slope = (2.0 * seaFunnel(r) / max(r, SEA_DRAIN)) * (p / max(r, 1.0));
                    for (int i = 0; i < %d; i++) {
                        int o = 5 * i;
                        vec2 dir = vec2(SEA_WAVE[o], SEA_WAVE[o + 1]);
                        float len = SEA_WAVE[o + 2];
                        float fade = smoothstep(shortest, shortest * 2.0, len);
                        if (fade <= 0.0) {
                            continue;
                        }
                        float k = 6.2831853 / len;
                        float w = sqrt(9.8 * k);
                        float a = SEA_WAVE[o + 3] * calm * fade;
                        float th = k * dot(dir, p) - w * u_time + 1.7 * float(i);
                        float q = SEA_WAVE[o + 4] / (k * max(SEA_WAVE[o + 3], 1e-3) * %d.0);
                        d.y += a * cos(th);
                        d.xz -= dir * (q * a * sin(th));
                        slope -= dir * (a * k * sin(th));
                    }
                    return d;
                }

                vec2 seaCurrent(vec2 p) {
                    float r = max(length(p), 1.0);
                    float swirl = min(SEA_MAX_SWIRL, SEA_SWIRL / r) * (1.0 - 0.7 * u_warning);
                    vec2 c = vec2(-p.y, p.x) / r * swirl - 0.25 * p / r * swirl;
                    c += 0.3 * vec2(sin(p.y / 900.0 + u_time * 0.010), cos(p.x / 1100.0 - u_time * 0.013));
                    return c;
                }
                """.formatted(LEVEL, DRAIN_RADIUS, VORTEX, SWIRL, MAX_SWIRL, WAVE.length, w, WAVES, WAVES);
    }
}
