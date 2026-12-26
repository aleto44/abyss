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
 *       just after the eruption, low as the in-breath begins. The water comes up out of the Drain and goes
 *       down it again, so all of the sea runs outwards as it rises and to the whirlpool as it falls: as fast as it must for
 *       that much water to get past ({@link #stream}), one block a second half way out, five where a swimmer had better not be.
 *       What floats goes with it, and comes back to where it was ({@link #drifted}).</li>
 *   <li><b>The surge</b>: the wave that an eruption lifts, a ring that runs outwards over the whole sea and shoves what it passes ({@link #surge}).</li>
 *   <li><b>Currents</b>: the whirlpool's swirl (counter-clockwise seen from above, as the air in
 *       its core turns), {@code 400 / r} blocks a second capped at {@value #MAX_SWIRL}, drawing
 *       slightly inwards; the tide's stream, and a slow drift that wanders across the sea. They are the surface's: deeper down
 *       there is less of them, still further down some of the water goes the other way, and the brine lies still ({@link #under}).</li>
 *   <li><b>Foam lines</b>: where the streams run together foam and driftwood gather in long lines, from the middle outwards ({@link #line}).</li>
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
    public static final float TIDE = 6f;
    /** Where the tide is highest, in the breath's cycle. */
    static final float TIDE_HIGH = 0.08f;
    /** A time of high and one of low tide, in seconds. */
    static final float HIGHEST = TIDE_HIGH * Breath.PERIOD;
    static final float LOWEST = (TIDE_HIGH + 0.5f) * Breath.PERIOD;
    /** How deep the sea is, about, and how far out it goes: what the tide has to fill and empty. */
    static final float DEEP = LEVEL - BOTTOM - 130f;
    static final float SHORE = DomeGenerator.SEA_RADIUS;
    /** The tide's stream gets no faster than this, close to the whirlpool. */
    public static final float MAX_STREAM = 8f;
    /** The eruption's wave: when it leaves the whirlpool, from how far out, how fast it runs, how high it is one block from the middle, how thick, and when it is gone. */
    static final float SURGE_FROM = 9f;
    static final float SURGE_OUT = 60f;
    static final float SURGE_RUNS = 30f;
    static final float SURGE_HIGH = 80f;
    static final float SURGE_THICK = 34f;
    static final float SURGE_LASTS = 135f;
    /** How many foam lines go out from the whirlpool, and from how far out to how far. */
    public static final int LINES = 21;
    public static final float LINES_FROM = 640f;
    public static final float LINES_TO = 5000f;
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
        return TIDE * (float) Math.cos(2 * Math.PI * (Breath.phase(seconds) - TIDE_HIGH));
    }

    /**
     * How fast the tide carries the water at distance r outwards, blocks a second; below 0 to the whirlpool. All that rises further out than r has come past there.
     */
    public static float stream(float r, float seconds) {
        r = Math.max(r, 1f);
        float rises = -TIDE * (float) (2 * Math.PI / Breath.PERIOD * Math.sin(2 * Math.PI * (Breath.phase(seconds) - TIDE_HIGH)));
        float v = (SHORE * SHORE - r * r) / (2f * r) * rises / (DEEP + tide(seconds));
        return Math.clamp(v, -MAX_STREAM, MAX_STREAM);
    }

    /** How far out something floats now that is {@code r} out with the tide half way: the tide's stream has carried it there. */
    public static float drifted(float r, float seconds) {
        float beyond = (SHORE * SHORE - r * r) * DEEP / (DEEP + tide(seconds));
        return r >= SHORE ? r : (float) Math.sqrt(Math.max(1f, SHORE * SHORE - beyond));
    }

    /** The other way round: where that lies with the tide half way that is {@code r} out now. */
    public static float rested(float r, float seconds) {
        float beyond = (SHORE * SHORE - r * r) * (DEEP + tide(seconds)) / DEEP;
        return r >= SHORE ? r : (float) Math.sqrt(Math.max(1f, SHORE * SHORE - beyond));
    }

    /** How high the eruption's wave is at distance r. */
    public static float surge(float r, float seconds) {
        float t = Breath.phase(seconds) * Breath.PERIOD - SURGE_FROM;
        if (t <= 0f || t >= SURGE_LASTS) {
            return 0f;
        }
        float at = SURGE_OUT + SURGE_RUNS * t;
        float d = (r - at) / SURGE_THICK;
        return Math.abs(d) > 4f ? 0f : SURGE_HIGH / (float) Math.sqrt(at) * Math.min(1f, t / 3f) * (1f - t / SURGE_LASTS) * (float) Math.exp(-d * d);
    }

    /** What share of the surface's current there is so far under it: below 0 the water goes the other way. */
    public static float under(float depth) {
        if (depth > LEVEL - DomeGenerator.HALOCLINE) {
            return 0f;
        }
        float t = Math.clamp((depth - 10f) / 60f, 0f, 1f);
        float u = Math.clamp((depth - 70f) / 180f, 0f, 1f);
        return 1f - 0.65f * t * t * (3f - 2f * t) - 0.6f * u * u * (3f - 2f * u);
    }

    /** In which direction from the middle foam line {@code j} lies so far out, in radians, with the tide half way: none runs straight. */
    public static float line(int j, float r) {
        float own = 6.2831853f * (0.6180340f * j - (float) Math.floor(0.6180340f * j));
        return 6.2831853f / LINES * (j + 0.35f * (float) Math.sin(own * 3f)) + 0.16f * (float) Math.sin(r / 830f + own) + 420f / r * 0.10f * (float) Math.sin(r / 190f + 2f * own);
    }

    /** How much of foam line {@code j} there is so far out, 0 to 1: they come and go. */
    public static float gathers(int j, float r) {
        float own = 6.2831853f * (0.6180340f * j - (float) Math.floor(0.6180340f * j));
        float t = Math.clamp((0.35f + (float) Math.sin(r / 510f + 5f * own) + 0.45f * (float) Math.sin(r / 173f + own)) / 0.7f, 0f, 1f);
        float ends = Math.clamp((r - LINES_FROM) / 200f, 0f, 1f) * Math.clamp((LINES_TO - r) / 400f, 0f, 1f);
        return t * t * (3f - 2f * t) * ends;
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
        return y + waves * strength * calm(r) + surge(r, seconds);
    }

    /** The current at the surface over (x, z), blocks a second, into out[0] (x) and out[1] (z). */
    public static void current(float x, float z, float seconds, float[] out) {
        float r = Math.max((float) Math.sqrt(x * x + z * z), 1f);
        float swirl = Math.min(MAX_SWIRL, SWIRL / r) * (1f - 0.7f * Breath.warning(seconds));
        float cx = -z / r * swirl - 0.25f * x / r * swirl;
        float cz = x / r * swirl - 0.25f * z / r * swirl;
        cx += 0.3f * (float) Math.sin(z / 900f + seconds * 0.010f);
        cz += 0.3f * (float) Math.cos(x / 1100f - seconds * 0.013f);
        carries(x, z, seconds, out);
        out[0] += cx;
        out[1] += cz;
    }

    /** The part of the current that carries all that floats there, giants too: the tide, and what the eruption's wave throws before it. */
    public static void carries(float x, float z, float seconds, float[] out) {
        float r = Math.max((float) Math.sqrt(x * x + z * z), 1f);
        float v = stream(r, seconds) + 1.3f * surge(r, seconds);
        out[0] = x / r * v;
        out[1] = z / r * v;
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
                const float SEA_PERIOD = %s;
                const float SEA_TIDE = %s;
                const float SEA_HIGH = %s;
                const float SEA_DEEP = %s;
                const float SEA_SHORE = %s;
                const float SEA_STREAM = %s;
                const vec4 SEA_SURGE = vec4(%s, %s, %s, %s);
                const float SEA_THICK = %s;
                const float SEA_LASTS = %s;
                const float SEA_LINES = %s;
                const float SEA_FROM = %s;
                const float SEA_TO = %s;
                const float SEA_WAVE[%d] = float[](%s);

                float seaFunnel(float r) {
                    return SEA_VORTEX * (1.0 - 0.2 * u_warning) / max(r * r, SEA_DRAIN * SEA_DRAIN);
                }

                float seaCalm(float r) {
                    return smoothstep(SEA_DRAIN * 3.0, SEA_DRAIN * 8.0, r);
                }

                // How high the eruption's wave is at r, and how steep.
                vec2 seaSurge(float r) {
                    float t = mod(u_time, SEA_PERIOD) - SEA_SURGE.x;
                    if (t <= 0.0 || t >= SEA_LASTS) {
                        return vec2(0.0);
                    }
                    float at = SEA_SURGE.y + SEA_SURGE.z * t;
                    float d = (r - at) / SEA_THICK;
                    float h = SEA_SURGE.w / sqrt(at) * min(1.0, t / 3.0) * (1.0 - t / SEA_LASTS) * exp(-d * d);
                    return vec2(h, -2.0 * d / SEA_THICK * h);
                }

                float seaStream(float r) {
                    float rises = -SEA_TIDE * 6.2831853 / SEA_PERIOD * sin(6.2831853 * (u_time / SEA_PERIOD - SEA_HIGH));
                    return clamp((SEA_SHORE * SEA_SHORE - r * r) / (2.0 * r) * rises / (SEA_DEEP + u_tide), -SEA_STREAM, SEA_STREAM);
                }

                // Where the water at r lies with the tide half way.
                float seaRested(float r) {
                    return sqrt(max(1.0, SEA_SHORE * SEA_SHORE - (SEA_SHORE * SEA_SHORE - r * r) * (SEA_DEEP + u_tide) / SEA_DEEP));
                }

                // The foam line nearest to p: how far beside it p is, in blocks, and how much of it there is.
                vec2 seaLine(vec2 p) {
                    float r = seaRested(length(p));
                    float a = atan(p.y, p.x);
                    float near = 1e9;
                    float much = 0.0;
                    float k = floor(a / 6.2831853 * SEA_LINES + 0.5);
                    for (int i = -1; i <= 1; i++) {
                        float j = mod(k + float(i), SEA_LINES);
                        float own = 6.2831853 * fract(0.6180340 * j);
                        float at = 6.2831853 / SEA_LINES * (j + 0.35 * sin(own * 3.0)) + 0.16 * sin(r / 830.0 + own) + 42.0 / r * sin(r / 190.0 + 2.0 * own);
                        float off = a - at;
                        off -= 6.2831853 * floor(off / 6.2831853 + 0.5);
                        if (abs(off) * r < abs(near)) {
                            near = off * r;
                            float t = clamp((0.35 + sin(r / 510.0 + 5.0 * own) + 0.45 * sin(r / 173.0 + own)) / 0.7, 0.0, 1.0);
                            much = t * t * (3.0 - 2.0 * t) * clamp((r - SEA_FROM) / 200.0, 0.0, 1.0) * clamp((SEA_TO - r) / 400.0, 0.0, 1.0);
                        }
                    }
                    return vec2(near, much);
                }

                // The point of the surface over p (world xz), relative to (p, SEA_LEVEL); waves
                // shorter than 'shortest' blocks are left out. slope gets d(height)/dx, dz.
                vec3 seaWave(vec2 p, float shortest, out vec2 slope) {
                    float r = length(p);
                    float calm = seaCalm(r) * u_seaStrength;
                    vec2 g = seaSurge(r);
                    vec3 d = vec3(0.0, u_tide - seaFunnel(r) + g.x, 0.0);
                    // The funnel's own slope, pointing outwards (down towards the axis).
                    slope = (2.0 * seaFunnel(r) / max(r, SEA_DRAIN)) * (p / max(r, 1.0)) + g.y * p / max(r, 1.0);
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

                vec2 seaCarries(vec2 p) {
                    float r = max(length(p), 1.0);
                    return p / r * (seaStream(r) + 1.3 * seaSurge(r).x);
                }

                vec2 seaCurrent(vec2 p) {
                    float r = max(length(p), 1.0);
                    float swirl = min(SEA_MAX_SWIRL, SEA_SWIRL / r) * (1.0 - 0.7 * u_warning);
                    vec2 c = vec2(-p.y, p.x) / r * swirl - 0.25 * p / r * swirl;
                    c += 0.3 * vec2(sin(p.y / 900.0 + u_time * 0.010), cos(p.x / 1100.0 - u_time * 0.013));
                    return c + seaCarries(p);
                }
                """.formatted(LEVEL, DRAIN_RADIUS, VORTEX, SWIRL, MAX_SWIRL, Breath.PERIOD, TIDE, TIDE_HIGH, DEEP, SHORE, MAX_STREAM, SURGE_FROM, SURGE_OUT, SURGE_RUNS, SURGE_HIGH,
                SURGE_THICK, SURGE_LASTS, (float) LINES, LINES_FROM, LINES_TO, WAVE.length, w, WAVES, WAVES);
    }
}
