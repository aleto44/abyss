package com.example.abyss.world.air;

import com.example.abyss.world.gen.boiler.BoilerGenerator;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.drain.DrainGenerator;

import java.util.List;

/**
 * The eruption's blast as a push: the same three places the steam is drawn
 * ({@code render/SteamRenderer}), with the same timing, blow whatever is in them upwards.
 * <ul>
 *   <li><b>The column</b> out of the Boiler's pit to its ceiling.</li>
 *   <li><b>The geyser</b> up the whirlpool's core in Oceania, from the Drain to above the sea,
 *       where it spreads out.</li>
 *   <li><b>The vents</b>: a breath of updraft over each vent tower's mouth always, a strong
 *       one during an eruption.</li>
 * </ul>
 * The blast leaves the bottom of each column at the eruption's strength then and climbs at the
 * steam's speed, so it reaches the top a few seconds after it starts below, and dies away the
 * same way. {@link #push} gives a velocity for a body to be blended towards, and how strongly.
 */
public final class Eruption {

    /** How fast the steam climbs, blocks a second: the column's and the geyser's. */
    static final float COLUMN_CLIMB = 72f;
    public static final float GEYSER_CLIMB = 96f;
    /** The updraft at the axis at full strength, blocks a second. */
    static final float COLUMN_UP = 28f;
    static final float GEYSER_UP = 36f;
    static final float VENT_UP = 14f;
    /** How hard the spread at the geyser's top throws outwards, blocks a second. */
    static final float GEYSER_SPREAD = 10f;

    static final float COLUMN_BOTTOM = BoilerGenerator.BOTTOM + 40f;
    static final float COLUMN_TOP = BoilerGenerator.TOP;
    static final float COLUMN_RADIUS = BoilerGenerator.PIT_RADIUS * 0.6f;
    static final float GEYSER_BOTTOM = DomeGenerator.BOTTOM;
    /** Where the geyser opens out into its crown, high over the sea. */
    public static final float GEYSER_TOP = DomeGenerator.SEA + 420f;
    static final float GEYSER_RADIUS = DrainGenerator.RADIUS * 0.7f;
    static final float VENT_RADIUS = 2.5f;
    static final float VENT_HEIGHT = 24f;

    private final long seed;
    private List<float[]> vents;

    public Eruption(long worldSeed) {
        this.seed = worldSeed;
    }

    /**
     * How hard the eruption blows at the bottom at this time: 0, rising to 1 in its first
     * seconds, dying away over the half minute after it. The same as the steam's.
     */
    public static float strength(float seconds) {
        float p = Breath.phase(seconds);
        float e = Breath.eruptionEnd();
        if (p < e) {
            float t = Math.min(1f, p / (0.15f * e));
            return t * t * (3f - 2f * t);
        }
        return (float) Math.exp(-(p - e) * Breath.PERIOD / 9f);
    }

    /**
     * The velocity the blast would carry a body at (x, y, z) to, into out[0..2], and how strongly
     * it holds it, 0 (no push) to 1, into out[3]. Returns false where nothing pushes.
     */
    public boolean push(float x, float y, float z, float seconds, float[] out) {
        out[0] = 0f;
        out[1] = 0f;
        out[2] = 0f;
        out[3] = 0f;
        float r2 = x * x + z * z;
        if (y >= COLUMN_BOTTOM && y <= COLUMN_TOP && r2 < COLUMN_RADIUS * COLUMN_RADIUS) {
            float s = strength(seconds - (y - COLUMN_BOTTOM) / COLUMN_CLIMB);
            float core = 1f - r2 / (COLUMN_RADIUS * COLUMN_RADIUS);
            out[1] = COLUMN_UP * s;
            out[3] = s * core;
        } else if (y >= GEYSER_BOTTOM && y <= GEYSER_TOP + 40f
                && r2 < GEYSER_RADIUS * GEYSER_RADIUS * 4f) {
            float s = strength(seconds - (y - GEYSER_BOTTOM) / GEYSER_CLIMB);
            float r = (float) Math.sqrt(r2);
            if (y < GEYSER_TOP - 40f) {
                float core = Math.max(0f, 1f - r2 / (GEYSER_RADIUS * GEYSER_RADIUS));
                out[1] = GEYSER_UP * s;
                out[3] = s * core;
            } else {
                // Over the top it opens out: what rides it up is thrown clear of the core.
                float open = (y - (GEYSER_TOP - 40f)) / 80f;
                float reach = Math.max(0f, 1f - r / (GEYSER_RADIUS * 2f));
                float ux = r > 0.5f ? x / r : 1f;
                float uz = r > 0.5f ? z / r : 0f;
                out[0] = ux * GEYSER_SPREAD * s;
                out[2] = uz * GEYSER_SPREAD * s;
                out[1] = GEYSER_UP * s * (1f - open);
                out[3] = s * reach;
            }
        } else if (y > BoilerGenerator.BOTTOM && y < BoilerGenerator.TOP) {
            for (float[] m : vents()) {
                float dx = x - m[0];
                float dz = z - m[2];
                float above = y - m[1];
                float d2 = dx * dx + dz * dz;
                if (above > -1f && above < VENT_HEIGHT && d2 < VENT_RADIUS * VENT_RADIUS) {
                    float s = strength(seconds - above / 10f);
                    float near = 1f - d2 / (VENT_RADIUS * VENT_RADIUS);
                    out[1] = VENT_UP * (0.2f + 0.8f * s);
                    out[3] = (0.25f + 0.75f * s) * near * (1f - above / VENT_HEIGHT);
                    break;
                }
            }
        }
        return out[3] > 0.001f;
    }

    private List<float[]> vents() {
        if (vents == null) {
            vents = BoilerGenerator.ventMouths(seed);
        }
        return vents;
    }
}
