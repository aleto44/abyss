package com.example.abyss.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.example.abyss.world.gen.Layer;

/**
 * Fog colour, fog distance and light level for the camera's depth. Each layer has its own
 * mood, and values blend across the 96 blocks either side of a layer boundary.
 */
public final class Atmosphere {

    private static final float BLEND_HALF_WIDTH = 96f;

    private record Mood(Color fog, float light, float fogDistanceScale) {
    }

    private static final Mood[] MOODS = new Mood[Layer.values().length];

    static {
        MOODS[Layer.SURFACE.ordinal()] = new Mood(new Color(0.55f, 0.74f, 0.95f, 1f), 1.00f, 1.00f);
        MOODS[Layer.THE_EDGE.ordinal()] = new Mood(new Color(0.50f, 0.66f, 0.82f, 1f), 0.95f, 0.95f);
        MOODS[Layer.FOREST_DEPTHS.ordinal()] = new Mood(new Color(0.24f, 0.40f, 0.30f, 1f), 0.80f, 0.75f);
        MOODS[Layer.HANGING_GARDENS.ordinal()] = new Mood(new Color(0.30f, 0.52f, 0.48f, 1f), 0.82f, 0.85f);
        MOODS[Layer.SKY_WALLS.ordinal()] = new Mood(new Color(0.58f, 0.64f, 0.78f, 1f), 0.85f, 1.00f);
        MOODS[Layer.MYCELIUM.ordinal()] = new Mood(new Color(0.20f, 0.10f, 0.24f, 1f), 0.62f, 0.60f);
        MOODS[Layer.OCEANIA.ordinal()] = new Mood(new Color(0.05f, 0.14f, 0.30f, 1f), 0.55f, 0.55f);
        MOODS[Layer.DEEP_EXTREMES.ordinal()] = new Mood(new Color(0.10f, 0.02f, 0.04f, 1f), 0.45f, 0.45f);
    }

    public final Color fogColor = new Color();
    public float light;
    public float fogStart;
    public float fogEnd;
    public Layer layer = Layer.SURFACE;

    /** Recomputes for a camera at {@code worldY} with the given render distance in blocks. */
    public void update(float worldY, float renderDistanceBlocks) {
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
        float scale = MathUtils.lerp(current.fogDistanceScale, blended.fogDistanceScale, t);
        fogEnd = renderDistanceBlocks * scale;
        fogStart = fogEnd * 0.45f;
    }
}
