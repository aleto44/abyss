package com.example.abyss.render;

import com.example.abyss.WorldConstants;
import com.example.abyss.world.air.Day;

/**
 * What the sky gives at an hour: where the sun and the moon are, which of them lights the world, and the colours of the sky and of all
 * light that comes from it. The colours by day are those the world was painted by, so in the afternoon, with the sun where it always
 * stood ({@link Day#AFTERNOON}), everything looks as it was made to.
 * <p>
 * One light at a time throws shadows ({@link #key}): the sun until it is on the horizon, then the moon. Each is let go to nothing
 * before the other takes over, so the shadows never jump from one to the other.
 */
public final class Heavens {

    private static final float[] SUN_COLOR = {1.00f, 0.86f, 0.68f};
    private static final float[] SUN_NOON = {0.76f, 0.72f, 0.65f};
    private static final float[] SUN_LOW = {1.00f, 0.50f, 0.22f};
    private static final float[] MOON_COLOR = {0.62f, 0.74f, 1.00f};
    private static final float[] SKY_AMBIENT = {0.50f, 0.60f, 0.74f};
    private static final float[] GROUND_AMBIENT = {0.40f, 0.37f, 0.32f};
    static final float[] DAY_HORIZON = {0.74f, 0.82f, 0.90f};
    private static final float[] DAY_ZENITH = {0.27f, 0.50f, 0.84f};
    private static final float[] DUSK_HORIZON = {0.78f, 0.50f, 0.38f};
    private static final float[] DUSK_ZENITH = {0.17f, 0.22f, 0.46f};
    private static final float[] NIGHT_HORIZON = {0.38f, 0.50f, 0.78f};
    private static final float[] NIGHT_ZENITH = {0.13f, 0.20f, 0.44f};

    /** How high the sun stood in the afternoon all was painted in. */
    private static final float PAINTED = 0.577f;

    public final float[] sun = new float[3];
    public final float[] moon = new float[3];
    /** Towards the light that throws shadows, and its colour as it falls on terrain. */
    public final float[] key = new float[3];
    public final float[] keyColor = new float[3];
    /** Light from the open sky on what faces up, and thrown back from the ground on what faces down. */
    public final float[] skyAmbient = new float[3];
    public final float[] groundAmbient = new float[3];
    public final float[] horizon = new float[3];
    public final float[] zenith = new float[3];
    /** The band of colour round the horizon where the sun goes down or comes up. */
    public final float[] glow = new float[3];
    /** All light that comes from the sky, against that of the afternoon: what the shaft carries down, what shines through clouds. */
    public final float[] daylight = new float[3];
    /** The sun's disc, bright past white; black once it is gone. */
    public final float[] disc = new float[3];
    /** How far the stars have turned round the pole, in radians. */
    public float turned;
    /** How much the stars show, 0 to 1. */
    public float stars;
    /** How far the moon is through its days, 0 new and 0.5 full, and how much of it is lit. */
    public float moonAge;
    public float moonLit;
    /** How dark it is: 0 by day, 1 at night whatever the moon does. */
    public float night;
    /** Whether the key light is the moon. */
    public boolean moonlit;

    public Heavens() {
        at((24 + Day.AFTERNOON) * Day.HOUR);
    }

    /** Works all of it out for so many seconds since the first midnight. */
    public void at(double now) {
        double hour = Day.hourOf(now);
        Day.sun(hour, sun);
        Day.moon(hour, moon);
        turned = (float) (hour / 24 * 2 * Math.PI);
        moonAge = (float) Day.moonAge(now);
        moonLit = Day.moonLit(now);
        float high = sun[1];
        float day = smooth(-0.14f, 0.24f, high);
        // 1 with the sun on the horizon, falling to both sides.
        float dusk = smooth(-0.24f, -0.02f, high) * (1 - smooth(0.06f, 0.42f, high));
        night = 1 - smooth(-0.24f, 0.02f, high);
        float moonUp = smooth(0.02f, 0.40f, moon[1]);
        float least = WorldConstants.NEW_MOON_LIGHT;
        float moonShare = (WorldConstants.FULL_MOON_LIGHT - least) * moonLit;
        // By day the sky is as bright as it was painted; a last blue light stays for a while when the sun is gone.
        float twilight = 0.10f * smooth(-0.32f, -0.04f, high) * (1 - day);
        float moonlight = moonShare * (0.35f + 0.65f * moonUp) * night;
        float nightly = (least + moonlight) * (1 - day) + twilight;

        moonlit = high < 0.012f;
        float[] from = moonlit ? moon : sun;
        System.arraycopy(from, 0, key, 0, 3);
        float low = 1 - smooth(0.02f, 0.38f, high);
        float noon = smooth(PAINTED, 0.88f, high);
        for (int i = 0; i < 3; i++) {
            float sunny = mix(mix(SUN_COLOR[i], SUN_NOON[i], noon), SUN_LOW[i], low);
            float up = smooth(0.012f, 0.16f, high);
            keyColor[i] = moonlit ? MOON_COLOR[i] * 1.15f * moonShare * moonUp * smooth(-0.012f, -0.16f, high) : sunny * up;
            float warm = mix(1, new float[]{1.12f, 0.92f, 0.80f}[i], dusk);
            float blue = new float[]{0.62f, 0.82f, 1.22f}[i];
            skyAmbient[i] = SKY_AMBIENT[i] * (day * warm + nightly * blue);
            groundAmbient[i] = GROUND_AMBIENT[i] * (day * warm + nightly * blue);
            daylight[i] = day * mix(1, new float[]{1.02f, 0.80f, 0.62f}[i], dusk) + nightly * blue;
            horizon[i] = mix(DAY_HORIZON[i], DUSK_HORIZON[i], dusk) * day + NIGHT_HORIZON[i] * nightly * 1.1f;
            zenith[i] = mix(DAY_ZENITH[i], DUSK_ZENITH[i], dusk) * day + NIGHT_ZENITH[i] * nightly * 1.1f;
            glow[i] = new float[]{1.00f, 0.42f, 0.14f}[i] * dusk * 0.62f;
            disc[i] = sunny * smooth(-0.05f, 0.02f, high);
        }
        stars = 1 - smooth(-0.22f, -0.06f, high);
    }

    /** What a colour that was painted for the day is now: the light of the sky falls on it. */
    float lit(float colour, int channel, float own) {
        return colour * (daylight[channel] + (1 - daylight[channel]) * own);
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float smooth(float from, float to, float x) {
        float t = Math.clamp((x - from) / (to - from), 0f, 1f);
        return t * t * (3 - 2 * t);
    }
}
