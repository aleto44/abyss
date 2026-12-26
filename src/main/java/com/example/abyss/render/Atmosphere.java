package com.example.abyss.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ShaftLight;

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
 * and colours go by the hour ({@link Heavens}), shared by the sky, the terrain shader and the sea. All other light is the
 * sky's too, carried down, so every colour here is taken by {@link #daylight}: at night it is dark on every layer. Sunlight on
 * terrain depends on the terrain's own depth, not the camera's (see {@link WorldShaders}); the
 * sky fades into the layer's haze as the camera goes down the pit. Under the sea the haze turns
 * to murky blue-green and closes in, darker the deeper the camera is; nothing past four times
 * its visibility shows at all ({@link WorldShaders#WATER_HAZE}).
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

    /**
     * @param visibility blocks at which terrain has faded 63% into the haze
     * @param own        how much of its light and of its haze's colour is there without the sky: near the core all of it
     */
    private record Mood(Color fog, float light, float visibility, float own) {
        Mood(Color fog, float light, float visibility) {
            this(fog, light, visibility, 0);
        }
    }

    private static final Mood[] MOODS = new Mood[Layer.values().length];

    /** What Risers add to the light at the most: a night among them is one of deep water. */
    private static final float[] RISERS = {0.012f, 0.055f, 0.066f};
    /** The sun, the moon and the colours of the sky at this hour. */
    public final Heavens heavens = new Heavens();

    /** Light carried down the shaft by the force field: pale, slightly warm. */
    public static final float[] SHAFT_COLOR = {1.00f, 0.96f, 0.86f};
    /** Extra light level with the camera in the shaft. */
    private static final float IN_SHAFT_LIGHT = 0.20f;

    private static final Mood UNDERWATER = new Mood(new Color(0.05f, 0.24f, 0.30f, 1f), 0.75f, 30f);
    /** Water darkens towards this share of its light, by 63% of the way in the second number of blocks. */
    private static final float DEEP_LIGHT = 0.50f;
    private static final float DEEP_BLOCKS = 45f;
    /** How far one sees in Oceania's deep water, and in the brine under it. */
    private static final float CLEAR = 130f;
    private static final float IN_BRINE = 150f;
    /** The sky shows fully above this camera height and is gone below the second. */
    private static final float SKY_FULL_Y = -150f;
    private static final float SKY_GONE_Y = -900f;

    static {
        MOODS[Layer.SURFACE.ordinal()] = new Mood(new Color(0.74f, 0.82f, 0.90f, 1f), 1.00f, 7000f);
        MOODS[Layer.THE_EDGE.ordinal()] = new Mood(new Color(0.50f, 0.66f, 0.82f, 1f), 0.95f, 7000f);
        MOODS[Layer.FOREST_DEPTHS.ordinal()] = new Mood(new Color(0.50f, 0.62f, 0.64f, 1f), 0.90f, 3000f);
        MOODS[Layer.HANGING_GARDENS.ordinal()] = new Mood(new Color(0.30f, 0.52f, 0.48f, 1f), 0.82f, 4000f);
        MOODS[Layer.THE_THROAT.ordinal()] = new Mood(new Color(0.46f, 0.47f, 0.50f, 1f), 0.80f, 2500f);
        MOODS[Layer.CLOUD_FLOOR.ordinal()] = new Mood(new Color(0.80f, 0.84f, 0.90f, 1f), 1.00f, 6000f);
        MOODS[Layer.THE_SPLINTERS.ordinal()] = new Mood(new Color(0.22f, 0.24f, 0.26f, 1f), 0.60f, 900f);
        MOODS[Layer.UPSIDE_DOWN_FOREST.ordinal()] = new Mood(new Color(0.12f, 0.20f, 0.18f, 1f), 0.60f, 3500f);
        MOODS[Layer.OCEANIA.ordinal()] = new Mood(new Color(0.10f, 0.18f, 0.26f, 1f), 0.58f, 4000f);
        MOODS[Layer.THE_DRAIN.ordinal()] = new Mood(new Color(0.14f, 0.20f, 0.26f, 1f), 0.60f, 1500f, 0.04f);
        MOODS[Layer.THE_BOILER.ordinal()] = new Mood(new Color(0.42f, 0.24f, 0.14f, 1f), 0.85f, 1800f, 0.55f);
        MOODS[Layer.THE_SOURCE.ordinal()] = new Mood(new Color(0.85f, 0.55f, 0.30f, 1f), 1.10f, 1200f, 1f);
    }

    /**
     * Under the Cloud Floor's deck: endless rain and grey light, the haze paler than the rock so
     * rock further off stands out paler behind nearer ones.
     */
    private static final Mood UNDER_CLOUD = new Mood(new Color(0.52f, 0.55f, 0.59f, 1f), 0.85f, 1100f);
    /** Inside the cloud: almost nothing to see. */
    private static final Mood IN_CLOUD = new Mood(new Color(0.86f, 0.88f, 0.90f, 1f), 0.95f, 22f);
    /** Below the deck's underside and above its top, in blocks. */
    private static final float DECK_UNDER = com.example.abyss.world.gen.cloud.CloudFloorGenerator.DECK_BASE - 25f;
    private static final float DECK_TOP = com.example.abyss.world.gen.cloud.CloudFloorGenerator.DECK_TOP + 10f;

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
    /** All light that isn't the sky's; null for none. */
    public LampTextures lamps;
    /** A dark that somebody carries about: where its middle is and how far it goes, in blocks; nothing for 0. */
    public final float[] dark = new float[4];
    /** Most lanterns that turn rock to glass at once ({@link GlassRock}). */
    public static final int GLASSES = 4;
    /** Those lanterns: where each is and how far it reaches, four numbers each; and how many there are. */
    public final float[] glass = new float[4 * GLASSES];
    public int glasses;
    /** With the camera under water, the height of the surface over it. */
    public float waterSurface;
    /** What terrain far above the camera fades into: the shaft's light seen through the field. */
    public final Color veilUp = new Color();
    /** What terrain far below the camera fades into. */
    public final Color veilDown = new Color();
    /** Colour of the glowing air in the shaft. */
    public final Color glowColor = new Color();
    /** 1 when the camera is inside the shaft below y = 0, falling to 0 just past its edge. */
    public float inShaft;
    /** The light of the sky where the camera is, against that of the afternoon, with whatever light the depths have of their own. */
    public final float[] daylight = {1f, 1f, 1f};
    /** How much light the Risers give where the camera is, 0 to 1: set before {@link #update}. */
    public float risers;
    /** Distance to the end of drawn terrain. */
    public float reach;

    /**
     * Recomputes for a camera at ({@code worldX}, {@code worldY}, {@code worldZ}), with terrain
     * drawn out to {@code reachBlocks}; {@code inSea} when the camera is in water
     * whose surface over it is at {@code surface},
     * {@code inCloud} when it is in the Cloud Floor's cloud; {@code now} the seconds since the first midnight ({@link Day#now}).
     */
    public void update(double now, float worldX, float worldY, float worldZ, float reachBlocks, boolean inSea, float surface,
                       boolean inCloud) {
        heavens.at(now);
        reach = reachBlocks;
        underwater = inSea;
        waterSurface = surface;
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
        if (layer == Layer.CLOUD_FLOOR || layer == Layer.THE_SPLINTERS) {
            // Bright over the cloud deck, grey under it.
            float under = smoothstep(DECK_TOP, DECK_UNDER, worldY);
            fogColor.lerp(UNDER_CLOUD.fog, under);
            light = MathUtils.lerp(light, UNDER_CLOUD.light, under * (layer == Layer.CLOUD_FLOOR ? 1f : 0f));
            visibility = MathUtils.lerp(visibility, UNDER_CLOUD.visibility, under * (layer == Layer.CLOUD_FLOOR ? 1f : 0f));
        }
        if (inCloud) {
            fogColor.set(IN_CLOUD.fog);
            light = IN_CLOUD.light;
            visibility = IN_CLOUD.visibility;
        }
        // Drawn for the afternoon, and at other hours as much of it as there is light. What is near the core has its own.
        float own = MathUtils.lerp(current.own, blended.own, t);
        for (int i = 0; i < 3; i++) {
            daylight[i] = heavens.lit(1f, i, own) + risers * RISERS[i];
        }
        fogColor.r *= daylight[0];
        fogColor.g *= daylight[1];
        fogColor.b *= daylight[2];
        if (skyAmount > 0 && !inCloud) {
            // Up here the haze is the sky's own colour at its foot, or the sea would end in a line.
            float[] h = heavens.horizon;
            float[] d = Heavens.DAY_HORIZON;
            fogColor.lerp(fogColor.r / daylight[0] * h[0] / d[0], fogColor.g / daylight[1] * h[1] / d[1], fogColor.b / daylight[2] * h[2] / d[2], 1f, skyAmount);
        }
        fogDensity = 1f / visibility;
        fadeStart = reachBlocks * FADE_START;
        fadeEnd = reachBlocks * FADE_END;
        if (inSea) {
            float lit = MathUtils.lerp(DEEP_LIGHT, 1f, (float) Math.exp(-Math.max(0f, surface - worldY) / DEEP_BLOCKS));
            fogColor.set(UNDERWATER.fog).mul(lit * daylight[0], lit * daylight[1], lit * daylight[2], 1f);
            fogColor.a = 1f;
            light = UNDERWATER.light * lit;
            fogDensity = 1f / UNDERWATER.visibility;
            if (layer == Layer.OCEANIA) {
                // Under what lives and drifts near the top the sea is clear, down to the brine: great things show in it from far off, as shapes. The brine is darker, but nothing lives in it to cloud it.
                float clear = MathUtils.lerp(UNDERWATER.visibility, CLEAR, smoothstep(10f, 110f, surface - worldY));
                float brine = 1f - smoothstep(DomeGenerator.HALOCLINE - 3f, DomeGenerator.HALOCLINE + 3f, worldY);
                fogDensity = 1f / MathUtils.lerp(clear, IN_BRINE, brine);
                float glows = 1f + 0.35f * smoothstep(60f, 200f, surface - worldY); // so much light as there is hangs in all that water, and what is in it stands dark against it
                fogColor.mul(glows * (1f - 0.35f * brine), glows, glows * (1f - 0.18f * brine), 1f);
            }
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
        glowColor.set(fogColor).lerp(SHAFT_COLOR[0] * daylight[0], SHAFT_COLOR[1] * daylight[1], SHAFT_COLOR[2] * daylight[2], 1f, 0.85f).mul(1.05f).clamp();
        glowColor.a = 1f;
        veilUp.set(fogColor).lerp(SHAFT_COLOR[0] * daylight[0], SHAFT_COLOR[1] * daylight[1], SHAFT_COLOR[2] * daylight[2], 1f, 0.65f).mul(1.15f);
        veilUp.clamp();
        veilUp.a = 1f;
        veilDown.set(fogColor).mul(0.30f);
        // Near the bottom what lies below is the core's glow, not darkness.
        float hot = smoothstep(Layer.THE_DRAIN.getYEnd() + 400f, Layer.THE_BOILER.getYEnd(), worldY);
        veilDown.lerp(1.0f, 0.62f, 0.30f, 1f, hot);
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
