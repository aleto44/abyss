package com.example.abyss.world.gen.gardens;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.gen.throat.ThroatGenerator;

/**
 * The Hanging Gardens' chamber: the hollow the floating islands hang in.
 * <p>
 * From the top down:
 * <ol>
 *   <li><b>The neck</b> at {@value #TOP}: the bottom of Forest Depths' funnel, where the shaft is
 *       {@link IslandShape#FUNNEL_RADIUS} wide and the island's pit wall stops.</li>
 *   <li><b>The dome</b>: over the first {@value #FLARE} blocks the wall flares out to about
 *       {@value #WIDE_RADIUS}, so coming through the neck you come out under a ceiling, the
 *       underside of the forest, with roots and vines hanging from it.</li>
 *   <li><b>The hall</b>, about {@code 2 * WIDE_RADIUS} across, with the wall bulging in and out.</li>
 *   <li><b>The foot</b>: from {@value #FOOT_TOP} the floor funnels in to the shaft of the layer
 *       below ({@link #footRadius}). Its slope faces up, so it is grassy.</li>
 * </ol>
 * Outside the wall is solid rock. Not thread-safe (noise objects): one per generator.
 */
public final class GardensShape {

    public static final int TOP = Layer.HANGING_GARDENS.getYStart();
    public static final int BOTTOM = Layer.HANGING_GARDENS.getYEnd();
    /** The hall's mean radius. */
    public static final float WIDE_RADIUS = 560f;
    /** Blocks below {@link #TOP} over which the wall flares out from the neck. */
    static final int FLARE = 190;
    /** Where the floor starts funnelling in to the shaft below. */
    static final int FOOT_TOP = -2230;
    /** How far the wall bulges in and out of {@link #WIDE_RADIUS}. */
    static final float BULGE = 45f;

    private static final float FOOT_RADIUS = footRadius();

    private final IslandShape island;
    private final FastNoiseLite bulge;
    private final FastNoiseLite curtains;

    public GardensShape(long seed, IslandShape island) {
        this.island = island;
        bulge = new FastNoiseLite((int) (seed ^ 0x6A4D0L));
        bulge.SetNoiseType(FastNoiseLite.NoiseType.OpenSimplex2);
        bulge.SetFrequency(1f);
        bulge.SetFractalType(FastNoiseLite.FractalType.FBm);
        bulge.SetFractalOctaves(2);
        curtains = new FastNoiseLite((int) (seed ^ 0x6A4D1L));
        curtains.SetNoiseType(FastNoiseLite.NoiseType.OpenSimplex2);
        curtains.SetFrequency(1f);
    }

    public IslandShape island() {
        return island;
    }

    /** Radius of the shaft just below the gardens: the Throat's. */
    static float footRadius() {
        return ThroatGenerator.RADIUS;
    }

    /** How far the wall has flared out at height y: 0 at the neck, 1 in the hall and below. */
    static float flare(int y) {
        return smoothstep(TOP, TOP - FLARE, y);
    }

    /** The wall's mean distance from the axis at height y, all the way round. */
    public static float meanRadius(int y) {
        float r = IslandShape.FUNNEL_RADIUS + (WIDE_RADIUS - IslandShape.FUNNEL_RADIUS) * flare(y);
        if (y < FOOT_TOP) {
            float f = smoothstep(FOOT_TOP, BOTTOM, y);
            // Concave: the floor drops away fast from the hall, then runs in gently to the shaft.
            f = 1f - (1f - f) * (1f - f);
            r += (FOOT_RADIUS - r) * f;
        }
        return r;
    }

    /**
     * The wall's mean distance from the axis at height y in direction (dx, dz) (a unit vector),
     * before roughness. {@code pitR} is the island's pit radius in that direction: at the neck
     * the wall follows the pit's funnel exactly, and the bulges fade in below it.
     */
    public float wallRadius(int y, float dx, float dz, float pitR) {
        float f = flare(y);
        float neck = IslandShape.FUNNEL_RADIUS * pitR / IslandShape.PIT_RADIUS;
        float r = meanRadius(y) + (neck - IslandShape.FUNNEL_RADIUS) * (1f - f);
        float hall = f * (1f - smoothstep(FOOT_TOP + 80, BOTTOM + 60, y));
        if (hall > 0f) {
            r += BULGE * hall * bulge.GetNoise(dx * 2.5f, y / 260f, dz * 2.5f);
        }
        return r;
    }

    /** Distance from the rough wall's surface into the rock at (x, y, z) (negative in the open). */
    public float wallDepth(float x, int y, float z, float r, float wallR) {
        if (r < wallR - 40f) {
            return -40f;
        }
        if (r > wallR + 40f) {
            return 40f;
        }
        return r - wallR - island.wallRoughness(x, y, z, r, wallR);
    }

    /** Whether the chamber's own rock (not a floating island) is at block (x, y, z). */
    public boolean isRock(int x, int y, int z) {
        float r = (float) Math.sqrt((float) x * x + (float) z * z);
        float inv = 1f / Math.max(r, 1f);
        float dx = x * inv;
        float dz = z * inv;
        return wallDepth(x, y, z, r, wallRadius(y, dx, dz, island.pitRadius(dx, dz))) >= 0f;
    }

    /** Vines hanging down the wall's face at direction (dx, dz) and height y. */
    public boolean curtain(float dx, float dz, int y) {
        return curtains.GetNoise(dx * 60f, y / 90f, dz * 60f) > 0.05f;
    }

    static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    static float smoothstep(float e0, float e1, float x) {
        float t = clamp01((x - e0) / (e1 - e0));
        return t * t * (3f - 2f * t);
    }
}
