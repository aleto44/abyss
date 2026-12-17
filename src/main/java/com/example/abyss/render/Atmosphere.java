package com.example.abyss.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.example.abyss.world.gen.GenConfigResolver;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ShaftLight;
import com.example.abyss.world.gen.island.IslandShape;

/**
 * Haze colour, haze thickness and light level for the camera's depth. Each layer has its own
 * mood, and values blend across the 96 blocks either side of a layer boundary.
 * <p>
 * Haze is set by a layer's <em>visibility</em>: the distance at which terrain has faded 63% of
 * the way to the haze colour. Terrain never vanishes into it, so the shape of the abyss stays
 * readable kilometres away; only the last stretch before the end of distant terrain fades out
 * fully.
 * <p>
 * Near the surface there is also a sky ({@link SkyRenderer}) and sunlight: the sun's direction
 * and colours are fixed here, shared by the sky, the terrain shader and the sea. Sunlight on
 * terrain depends on the terrain's own depth, not the camera's (see {@link WorldShaders}); the
 * sky fades into the layer's haze as the camera goes down the pit. Under the sea the haze turns
 * to murky blue-green and closes in.
 * <p>
 * Deeper down, light comes from the force field, which carries it down the central shaft
 * ({@link #SHAFT_COLOR}, {@link #shaftRadii()}), and veils the view straight up and down:
 * {@link #veilUp} is the glow of the light above, {@link #veilDown} the darkness below. How the
 * terrain uses them is in {@link WorldShaders}. The air in the shaft glows ({@link #glowColor}),
 * and with the camera inside the shaft ({@link #inShaft}) the light level rises by
 * {@value #IN_SHAFT_LIGHT}.
 */
public final class Atmosphere {

    private static final float BLEND_HALF_WIDTH = 96f;

    private static final float FADE_START = 0.80f;
    private static final float FADE_END = 0.98f;

    /** @param visibility blocks at which terrain has faded 63% into the haze */
    private record Mood(Color fog, float light, float visibility) {
    }

    private static final Mood[] MOODS = new Mood[Layer.values().length];

    /** Towards the sun: low in the west-south-west, late afternoon. */
    public static final float[] SUN_DIR = normalize(0.62f, 0.50f, 0.34f);
    public static final float[] SUN_COLOR = {1.00f, 0.86f, 0.68f};
    /** Light from the open sky on surfaces facing up, and bounced light on those facing down. */
    public static final float[] SKY_AMBIENT = {0.50f, 0.60f, 0.74f};
    public static final float[] GROUND_AMBIENT = {0.40f, 0.37f, 0.32f};
    public static final float[] HORIZON = {0.74f, 0.82f, 0.90f};
    public static final float[] ZENITH = {0.27f, 0.50f, 0.84f};

    /** Light carried down the shaft by the force field: pale, slightly warm. */
    public static final float[] SHAFT_COLOR = {1.00f, 0.96f, 0.86f};
    /** Extra light level with the camera in the shaft. */
    private static final float IN_SHAFT_LIGHT = 0.20f;

    private static final Mood UNDERWATER = new Mood(new Color(0.05f, 0.24f, 0.30f, 1f), 0.75f, 40f);
    /** The sky shows fully above this camera height and is gone below the second. */
    private static final float SKY_FULL_Y = -150f;
    private static final float SKY_GONE_Y = -900f;

    private static float[] normalize(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[]{x / l, y / l, z / l};
    }

    static {
        MOODS[Layer.SURFACE.ordinal()] = new Mood(new Color(0.74f, 0.82f, 0.90f, 1f), 1.00f, 7000f);
        MOODS[Layer.THE_EDGE.ordinal()] = new Mood(new Color(0.50f, 0.66f, 0.82f, 1f), 0.95f, 7000f);
        MOODS[Layer.FOREST_DEPTHS.ordinal()] = new Mood(new Color(0.50f, 0.62f, 0.64f, 1f), 0.90f, 3000f);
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
    /** How much of the sky shows, 1 at the surface down to 0 deep in the pit. */
    public float skyAmount;
    public boolean underwater;
    /** What terrain far above the camera fades into: the shaft's light seen through the field. */
    public final Color veilUp = new Color();
    /** What terrain far below the camera fades into. */
    public final Color veilDown = new Color();
    /** Colour of the glowing air in the shaft. */
    public final Color glowColor = new Color();
    /** 1 when the camera is inside the shaft below y = 0, falling to 0 just past its edge. */
    public float inShaft;
    /** Distance to the end of drawn terrain. */
    public float reach;

    /**
     * Recomputes for a camera at ({@code worldX}, {@code worldY}, {@code worldZ}), with terrain
     * drawn out to {@code reachBlocks}; {@code inSea} when the camera is in sea water.
     */
    public void update(float worldX, float worldY, float worldZ, float reachBlocks, boolean inSea) {
        reach = reachBlocks;
        underwater = inSea;
        skyAmount = MathUtils.clamp((worldY - SKY_GONE_Y) / (SKY_FULL_Y - SKY_GONE_Y), 0f, 1f);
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
        if (inSea) {
            fogColor.set(UNDERWATER.fog);
            light = UNDERWATER.light;
            fogDensity = 1f / UNDERWATER.visibility;
            skyAmount = 0f;
        }
        float edge = shaftRadius(worldY);
        float r = (float) Math.sqrt(worldX * worldX + worldZ * worldZ);
        inShaft = (1f - smoothstep(0.8f * edge, edge, r)) * smoothstep(0f, -200f, worldY);
        if (inSea) {
            inShaft = 0f;
        }
        // Inside the shaft everything is a little brighter.
        light *= 1f + IN_SHAFT_LIGHT * inShaft;
        glowColor.set(fogColor).lerp(SHAFT_COLOR[0], SHAFT_COLOR[1], SHAFT_COLOR[2], 1f, 0.85f).mul(1.05f).clamp();
        glowColor.a = 1f;
        veilUp.set(fogColor).lerp(SHAFT_COLOR[0], SHAFT_COLOR[1], SHAFT_COLOR[2], 1f, 0.65f).mul(1.15f);
        veilUp.clamp();
        veilUp.a = 1f;
        veilDown.set(fogColor).mul(0.30f);
        veilDown.a = 1f;
    }

    /** Shaft radius at a height ({@link ShaftLight#radius}). */
    public static float shaftRadius(float y) {
        return ShaftLight.radius(y);
    }

    private static float smoothstep(float e0, float e1, float x) {
        float t = MathUtils.clamp((x - e0) / (e1 - e0), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    /** Radius of the central shaft every {@code ShaftLight.STEP} blocks from y = 0 down. */
    public static float[] shaftRadii() {
        return ShaftLight.radii();
    }
}
