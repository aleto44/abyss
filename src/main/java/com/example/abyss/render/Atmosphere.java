package com.example.abyss.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.example.abyss.world.gen.Layer;

/**
 * Haze colour, haze thickness and light level for the camera's depth. Each layer has its own
 * mood, and values blend across the 96 blocks either side of a layer boundary.
 * <p>
 * Haze is set by a layer's <em>visibility</em>: the distance at which terrain has faded 63% of
 * the way to the haze colour. Terrain never vanishes into it, so the shape of the abyss stays
 * readable kilometres away; only the last stretch before the end of distant terrain fades out
 * fully.
 */
public final class Atmosphere {

    private static final float BLEND_HALF_WIDTH = 96f;

    private static final float FADE_START = 0.80f;
    private static final float FADE_END = 0.98f;

    /** @param visibility blocks at which terrain has faded 63% into the haze */
    private record Mood(Color fog, float light, float visibility) {
    }

    private static final Mood[] MOODS = new Mood[Layer.values().length];

    static {
        MOODS[Layer.SURFACE.ordinal()] = new Mood(new Color(0.55f, 0.74f, 0.95f, 1f), 1.00f, 9000f);
        MOODS[Layer.THE_EDGE.ordinal()] = new Mood(new Color(0.50f, 0.66f, 0.82f, 1f), 0.95f, 7000f);
        MOODS[Layer.FOREST_DEPTHS.ordinal()] = new Mood(new Color(0.24f, 0.40f, 0.30f, 1f), 0.80f, 3000f);
        MOODS[Layer.HANGING_GARDENS.ordinal()] = new Mood(new Color(0.30f, 0.52f, 0.48f, 1f), 0.82f, 4000f);
        MOODS[Layer.SKY_WALLS.ordinal()] = new Mood(new Color(0.58f, 0.64f, 0.78f, 1f), 0.85f, 9000f);
        MOODS[Layer.MYCELIUM.ordinal()] = new Mood(new Color(0.20f, 0.10f, 0.24f, 1f), 0.62f, 1500f);
        MOODS[Layer.OCEANIA.ordinal()] = new Mood(new Color(0.05f, 0.14f, 0.30f, 1f), 0.55f, 2000f);
        MOODS[Layer.DEEP_EXTREMES.ordinal()] = new Mood(new Color(0.10f, 0.02f, 0.04f, 1f), 0.45f, 1600f);
    }

    public final Color fogColor = new Color();
    public float light;
    /** Haze per block: 1 / visibility. */
    public float fogDensity;
    /** The fade to the haze colour at the end of drawn terrain starts and ends here. */
    public float fadeStart;
    public float fadeEnd;
    public Layer layer = Layer.SURFACE;

    /** Recomputes for a camera at {@code worldY}, with terrain drawn out to {@code reachBlocks}. */
    public void update(float worldY, float reachBlocks) {
        layer = Layer.forY((int) Math.floor(worldY));
        Mood current = MOODS[layer.ordinal()];
        Mood blended = current;
        float t = 0f;
        Layer[] layers = Layer.values();
        float toBottom = worldY - layer.getYEnd();
        float toTop = layer.getYStart() - worldY;
        boolean nearBottom = toBottom < BLEND_HALF_WIDTH && layer.ordinal() + 1 < layers.length;
        boolean nearTop = toTop < BLEND_HALF_WIDTH && layer.ordinal() > 0;
        if (nearBottom) {
            blended = MOODS[layer.ordinal() + 1];
            t = 0.5f * (1f - toBottom / BLEND_HALF_WIDTH);
        } else if (nearTop) {
            blended = MOODS[layer.ordinal() - 1];
            t = 0.5f * (1f - toTop / BLEND_HALF_WIDTH);
        }
        fogColor.set(current.fog).lerp(blended.fog, t);
        light = MathUtils.lerp(current.light, blended.light, t);
        float visibility = MathUtils.lerp(current.visibility, blended.visibility, t);
        fogDensity = 1f / visibility;
        fadeStart = reachBlocks * FADE_START;
        fadeEnd = reachBlocks * FADE_END;
    }
}
