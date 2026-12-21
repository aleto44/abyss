package com.example.abyss.world.gen.roots;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.dome.DomeGenerator;

/**
 * The Upside-Down Forest's canopy: the crowns of all its trees grown together at the bottom of
 * the forest into one roof of leaves, 30–90 thick, lumpy on both faces. Trees grow towards the
 * light, and the light is the core's, below; so they crowd down to the same level and close it.
 * <p>
 * It is what keeps the forest and Oceania two places: from among the trunks you look down onto
 * a sea of leaves, not the sea, and under it Oceania lies in green dark. You drop through it to
 * go on. The few holes in it are small.
 * <p>
 * Thread-safe (noise only reads its settings); {@link RootedForest} and {@link DomeGenerator}
 * each build one from the seed and get the same canopy.
 */
public final class Canopy {

    /** Middle of the canopy, well away from the wall. */
    public static final float MID = Layer.UPSIDE_DOWN_FOREST.getYStart() - 650f;

    private final FastNoiseLite mid;
    private final FastNoiseLite top;
    private final FastNoiseLite under;
    private final FastNoiseLite holes;

    public Canopy(long seed) {
        mid = GridGenerator.noise(seed ^ 0xCA01L, 1f / 320f, 2);
        top = GridGenerator.noise(seed ^ 0xCA02L, 1f / 48f, 2);
        under = GridGenerator.noise(seed ^ 0xCA03L, 1f / 38f, 2);
        holes = GridGenerator.noise(seed ^ 0xCA04L, 1f / 60f, 1);
    }

    /** Middle of the canopy at (x, z): rising a little near the wall, always under the ceiling. */
    public float mid(float x, float z) {
        float r = (float) Math.sqrt(x * x + z * z);
        float m = MID + 60f * mid.GetNoise(x, z) + 50f * GridGenerator.smoothstep(DomeGenerator.RADIUS - 900f, DomeGenerator.RADIUS - 10f, r);
        return Math.min(m, DomeGenerator.ceiling(r) - 60f);
    }

    /** Top face: crowns bulging up. */
    public float top(float x, float z, float mid) {
        float t = 0.5f + 0.5f * top.GetNoise(x, z);
        return mid + 10f + 24f * t * t;
    }

    /** Underside: crowns hanging down in lobes. */
    public float bottom(float x, float z, float mid) {
        float t = 0.5f + 0.5f * under.GetNoise(x, z);
        return mid - 12f - 30f * (float) Math.pow(t, 1.4);
    }

    /** A gap in the canopy: rare and small. */
    public boolean hole(float x, float z) {
        return holes.GetNoise(x, z) > 0.78f;
    }
}
