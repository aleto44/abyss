package com.example.abyss.sound;

import com.example.abyss.world.gen.throat.ThroatGenerator;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.air.Eruption;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.cloud.CloudFloorGenerator;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.island.Waterfalls;
import com.example.abyss.world.water.OceaniaSea;

import java.util.Arrays;
import java.util.List;

/**
 * What a place sounds like by itself: the background of its layer, the wind and the breath, and the water near it. All of it
 * follows what the world already works out ({@code world/air}, {@link OceaniaSea}, the falls' shapes), so what is heard is what is
 * seen.
 */
final class Ambience {

    /** One layer's background gives way to the next over so many blocks to each side of where they meet, as the haze does. */
    static final float BLEND = 96;
    /** How much of a layer's background is left in a cave, and of the wind. */
    private static final float BED_IN_CAVE = 0.3f;
    private static final float WIND_IN_CAVE = 0.1f;
    /** Horizontal wind that is as loud as it gets, and breath, in blocks a second. */
    private static final float FULL_WIND = 11;
    private static final float FULL_BREATH = 60;
    /** The eruption starts down here. */
    private static final float VENTS = Layer.THE_BOILER.getYEnd() + 300;

    private static final Sound[] SOUNDS = Sound.values();

    private final float[] beds = new float[SOUNDS.length];
    private final float[] wind = new float[3];
    private final double[] spot = new double[3];
    private final List<Waterfalls.Sheet> sheets;
    private float before = -1;

    Ambience(List<Waterfalls.Sheet> sheets) {
        this.sheets = sheets;
    }

    /** The background a layer has at a height. */
    static Sound bed(Layer layer, float y) {
        return switch (layer) {
            case SURFACE -> Sound.BED_SURFACE;
            case THE_EDGE -> Sound.BED_EDGE;
            case FOREST_DEPTHS -> Sound.BED_FOREST;
            case HANGING_GARDENS -> Sound.BED_GARDENS;
            case THE_THROAT -> Sound.BED_THROAT;
            case CLOUD_FLOOR -> y > CloudFloorGenerator.DECK_BASE ? Sound.BED_ABOVE_CLOUD : Sound.BED_UNDER_CLOUD;
            case THE_SPLINTERS -> Sound.BED_SPLINTERS;
            case UPSIDE_DOWN_FOREST -> Sound.BED_HANGING_FOREST;
            case OCEANIA -> Sound.BED_OCEANIA;
            case THE_DRAIN -> Sound.BED_DRAIN;
            case THE_BOILER -> Sound.BED_BOILER;
            case THE_SOURCE -> Sound.BED_SOURCE;
        };
    }

    /** How near something is that hunts, 0 to 1. */
    float dread;

    /** How much of each background there is at a height, by {@link Sound}: 1 in all. */
    static void beds(float y, float[] out) {
        Arrays.fill(out, 0);
        Layer layer = Layer.forY((int) Math.floor(y));
        Layer[] all = Layer.values();
        float toTop = layer.getYStart() - y;
        float toEnd = y - layer.getYEnd();
        Layer next = null;
        float share = 0;
        if (toEnd < BLEND && layer.ordinal() + 1 < all.length) {
            next = all[layer.ordinal() + 1];
            share = 0.5f * (1 - Math.max(0, toEnd) / BLEND);
        } else if (toTop < BLEND && layer.ordinal() > 0) {
            next = all[layer.ordinal() - 1];
            share = 0.5f * (1 - Math.max(0, toTop) / BLEND);
        }
        out[bed(layer, y).ordinal()] += 1 - share;
        if (next != null) {
            out[bed(next, y).ordinal()] += share;
        }
    }

    /**
     * Holds everything that sounds by itself at the ears' place this frame.
     *
     * @param closed     how closed in it is there, 0 to 1 ({@link Enclosure})
     * @param underWater whether the ears are
     */
    void frame(Mixer mixer, Noises noises, Air air, Waters waters, double x, double y, double z, float closed, boolean underWater) {
        float t = air.drawTime();
        float open = 1 - closed;
        float night = Math.clamp((0.55f - Day.light(air.now())) * 4.5f, 0, 1);
        beds((float) y, beds);
        for (int i = 0; i < beds.length; i++) {
            if (beds[i] > 0) {
                // At night whatever sang by day is still, and what is left of it is lower.
                mixer.hold(SOUNDS[i], beds[i] * (BED_IN_CAVE + (1 - BED_IN_CAVE) * open) * (1 - 0.5f * night) * (1 - 0.8f * dread), 1 - 0.12f * night);
            }
        }
        // In the sea's dome and further down there is no telling night from day by the ear.
        float above = ramp((float) y, Layer.HANGING_GARDENS.getYEnd() + BLEND, Layer.HANGING_GARDENS.getYEnd() - BLEND);
        float below = ramp((float) y, Layer.OCEANIA.getYStart() + BLEND, Layer.OCEANIA.getYStart() - BLEND);
        mixer.hold(Sound.BED_NIGHT, night * (1 - above) * open * (underWater ? 0 : 1), 1);
        mixer.hold(Sound.BED_NIGHT_BELOW, night * above * (1 - below) * open, 1);
        mixer.hold(Sound.BED_CAVE, closed, 1);
        mixer.hold(Sound.BED_UNDER_WATER, underWater ? 1 : 0, 1);
        breathing(mixer, noises, air, t, x, y, z, WIND_IN_CAVE + (1 - WIND_IN_CAVE) * open);
        water(mixer, air, waters, t, x, y, z);
    }

    private void breathing(Mixer mixer, Noises noises, Air air, float t, double x, double y, double z, float open) {
        air.wind.at((float) x, (float) y, (float) z, t, wind);
        float level = Math.min(1, (float) Math.hypot(wind[0], wind[2]) / FULL_WIND);
        mixer.hold(Sound.WIND, level * level * open, 1); // never higher as it grows: that is what an engine does
        float up = Math.signum(wind[1]) * (float) Math.sqrt(Math.min(1, Math.abs(wind[1]) / FULL_BREATH)); // a breeze is heard, and a storm roars
        float out = Math.max(0, up);
        // In the Throat it is quiet between one breath and the next; then the front is heard coming up the tube before it is felt.
        float tube = (float) (y - ThroatGenerator.BOTTOM) / (ThroatGenerator.TOP - ThroatGenerator.BOTTOM);
        if (tube > 0 && tube < 1 && Breath.phase(t) < Breath.eruptionEnd() + 0.02f) {
            float left = Breath.untilFront(t, tube);
            out = Math.max(out, left > 0 ? 0.75f * (float) Math.exp(-left / 2.6f) : 0);
        }
        mixer.hold(Sound.BREATH_OUT, out * open, 0.85f + 0.3f * Math.abs(up));
        mixer.hold(Sound.BREATH_IN, Math.max(0, -up) * open, 0.85f + 0.3f * Math.abs(up));
        // From the sea down, where the whirlpool shows it too.
        mixer.hold(Sound.BREATH_WARNING, Breath.warning(t) * ramp((float) y, Layer.OCEANIA.getYStart(), DomeGenerator.SEA), 1);
        float near = ramp((float) y, Layer.CLOUD_FLOOR.getYEnd(), DomeGenerator.SEA);
        float strength = Eruption.strength(t);
        mixer.hold(Sound.ERUPTION, strength > 0.01f ? strength * near : 0, 1);
        float phase = Breath.phase(t);
        if (before >= 0 && phase < before && phase < Breath.eruptionEnd()) {
            mixer.once(Sound.ERUPTION_BURST, 0, VENTS, 0, 1, 1);
            noises.add(Sound.ERUPTION_BURST, 0, VENTS, 0, 1, air.age());
        }
        before = phase;
    }

    /** 0 above a height, 1 below another. */
    private static float ramp(float y, float from, float to) {
        return Math.clamp((from - y) / (from - to), 0, 1);
    }

    private void water(Mixer mixer, Air air, Waters waters, float t, double x, double y, double z) {
        falls(mixer, x, y, z);
        near(mixer, waters, Waters.Kind.FALLS, Sound.WATERFALL, 0.6f, x, y, z);
        near(mixer, waters, Waters.Kind.RUNS, Sound.STREAM, 0.8f, x, y, z);
        near(mixer, waters, Waters.Kind.LIES, Sound.LAPPING, 1, x, y, z);
        near(mixer, waters, Waters.Kind.LAVA, Sound.LAVA, 1, x, y, z);
        float r = (float) Math.hypot(x, z);
        if (y > Layer.THE_EDGE.getYEnd()) {
            near(mixer, waters, Waters.Kind.SEA, Sound.SEA, 1, x, y, z);
        } else if (y < Layer.OCEANIA.getYStart() && y > Layer.THE_DRAIN.getYEnd()) {
            if (r < DomeGenerator.SEA_RADIUS && r > OceaniaSea.DRAIN_RADIUS && y > OceaniaSea.BOTTOM) {
                float strength = OceaniaSea.strength(air.wind, t);
                mixer.hold(Sound.SEA, 1, x, OceaniaSea.height((float) x, (float) z, t, strength), z, 0.4f + 0.4f * strength, 0.9f);
            }
            // It pulls all along its middle, and slackens as the eruption comes.
            mixer.hold(Sound.WHIRLPOOL, 0, 0, Math.clamp(y, OceaniaSea.BOTTOM, OceaniaSea.LEVEL), 0, 1 - 0.7f * Breath.warning(t), 1 - 0.25f * Breath.warning(t));
        }
    }

    private void near(Mixer mixer, Waters waters, Waters.Kind kind, Sound sound, float loud, double x, double y, double z) {
        if (waters.nearest(kind, x, y, z, spot)) {
            mixer.hold(sound, -1, spot[0], spot[1], spot[2], loud, 1);
        }
    }

    /** The pit's falls and rapids, by their shape: the place on each that is nearest. */
    private void falls(Mixer mixer, double x, double y, double z) {
        for (int i = 0; i < sheets.size(); i++) {
            Waterfalls.Sheet s = sheets.get(i);
            Sound sound = s.rapid() ? Sound.STREAM : Sound.WATERFALL;
            double fy = Math.clamp(y, Math.min(s.bottom(), s.top()), s.top());
            float out = s.back((float) (s.top() - fy));
            double fx = s.ox() + s.ux() * out;
            double fz = s.oz() + s.uz() * out;
            double dx = fx - x;
            double dy = fy - y;
            double dz = fz - z;
            if (dx * dx + dy * dy + dz * dz < sound.far * sound.far) {
                // What frays into spray on the way is quieter down there.
                float left = s.rapid() ? 1 : 0.25f + 0.75f * s.left((float) fy);
                mixer.hold(sound, i, fx, fy, fz, Math.min(1, 0.45f + s.startHalfWidth() / 10) * left, s.rapid() ? 1.1f : 1.15f - Math.min(0.35f, s.startHalfWidth() / 20));
            }
        }
    }
}
