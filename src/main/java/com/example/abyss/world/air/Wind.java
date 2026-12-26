package com.example.abyss.world.air;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ShaftLight;
import com.example.abyss.world.gen.drain.DrainGenerator;
import com.example.abyss.world.gen.throat.ThroatGenerator;

/**
 * The air's movement anywhere in the world, in blocks per second, as a function of position and
 * world time only (so it needs no saving and no sending between players). Everything that
 * drifts, sways or is pushed reads it: plants now; spray, mist, steam, rain, waves and the
 * player later. Three parts are added together:
 * <ul>
 *   <li><b>The breath</b> ({@link Breath}) up and down the central shaft. The same air has to
 *       pass every height, so it is fastest where the shaft is narrowest: its speed goes as
 *       {@code 1 / radius²} ({@link ShaftLight#radius}), {@value #BREATH_FLOW} / r² at full flow.
 *       In the Throat (radius 60) that is 95 blocks a second, more than anybody falls: it carries
 *       them up. It blows like that in the middle; along the wall there is less of it, and next to
 *       none in the hollows and caves. There it has a front too, that runs up the tube or down it
 *       ({@link Breath#flow(float, float)}). The wide chambers are nearly still. From the sea down water takes
 *       the brunt of it, and it stays under {@value #MAX_BELOW}.</li>
 *   <li><b>Each layer's own drift</b>: a prevailing wind, its direction veering slowly, with
 *       gusts that travel along with it (so a gust crosses a meadow as a wave).</li>
 *   <li><b>The whirlpool's spin</b>: air in its core and down the Drain turns with the water.</li>
 * </ul>
 */
public final class Wind {

    /** Volume of the breath at full flow, as speed × radius² (so 60² × 95 in the Throat). */
    static final float BREATH_FLOW = 342_000f;
    static final float MAX_UPDRAFT = 95f;
    static final float MAX_BELOW = 24f;
    /** Of the wind in the middle of the Throat, how much there is right at its wall; how far out from it all of it blows; and how far into the rock there is any. */
    static final float AT_WALL = 0.3f;
    static final float LEE = 22f;
    static final float INTO = 7f;
    /** How far past either end of the Throat its jet reaches. */
    static final float JET = 110f;
    /** How fast the air turns round the whirlpool's axis at the Drain's wall. */
    static final float SPIN = 5f;

    private final FastNoiseLite gusts;
    private final FastNoiseLite veer;

    public Wind(long seed) {
        gusts = GridGenerator.noise(seed ^ 0x3A1DL, 1f / 160f, 2);
        veer = GridGenerator.noise(seed ^ 0x3A1EL, 1f / 240f, 1);
    }

    /** Prevailing speed per layer, blocks a second, in {@link Layer} order. */
    private static final float[] DRIFT = {
            7f,   // SURFACE: sea breeze over the island
            3f,   // THE_EDGE: sheltered more the further into the pit (see drift())
            1.2f, // FOREST_DEPTHS
            1.5f, // HANGING_GARDENS
            0.6f, // THE_THROAT: the breath is everything here
            4f,   // CLOUD_FLOOR: air spreading out from the Throat's mouth
            0.4f, // THE_SPLINTERS
            1.2f, // UPSIDE_DOWN_FOREST
            3f,   // OCEANIA: over open water
            0.5f, // THE_DRAIN
            1.5f, // THE_BOILER: heat rising off the floor
            0.5f, // THE_SOURCE
    };

    /**
     * The wind at a point, blocks per second, into {@code out} (x, y, z). {@code seconds} is
     * world time.
     */
    public void at(float x, float y, float z, float seconds, float[] out) {
        Layer layer = Layer.forY((int) Math.floor(y));
        float r = (float) Math.sqrt(x * x + z * z);
        float wx = 0f;
        float wy = 0f;
        float wz = 0f;

        // The breath, inside the shaft, fading out past its edge as the light does.
        float shaft = ShaftLight.radius(y);
        float inside = 1f - smoothstep(shaft, shaft + ShaftLight.fadeWidth(shaft), r);
        if (inside > 0f && y < 0f) {
            float speed = Math.min(y < Layer.OCEANIA.getYStart() ? MAX_BELOW : MAX_UPDRAFT, BREATH_FLOW / (shaft * shaft));
            float up = (y - ThroatGenerator.BOTTOM) / (ThroatGenerator.TOP - ThroatGenerator.BOTTOM);
            float flow = y < Layer.OCEANIA.getYStart() ? Breath.flow(seconds) : Breath.flow(seconds, Math.clamp(up, 0f, 1f));
            wy += flow * speed * inside;
        }
        // Out of the Throat it goes on for a way as a jet, wider and weaker, before the open air has all of it.
        float past = Math.max(ThroatGenerator.BOTTOM - y, y - ThroatGenerator.TOP);
        if (past < JET) {
            float up = (y - ThroatGenerator.BOTTOM) / (ThroatGenerator.TOP - ThroatGenerator.BOTTOM);
            float tube = BREATH_FLOW / (ThroatGenerator.RADIUS * ThroatGenerator.RADIUS) * open(x, y, z, r) * Breath.flow(seconds, Math.clamp(up, 0f, 1f));
            float k = past <= 0f ? 1f : 1f - smoothstep(0f, JET, past);
            wy += (tube - wy) * k;
        }

        // The layer's drift: a direction that veers slowly over the hours, gusts riding on it.
        float drift = drift(layer, y);
        if (drift > 0f) {
            int i = layer.ordinal();
            float angle = 1.1f * i + 1.6f * veer.GetNoise(i * 1000f, seconds * 0.05f);
            float dx = (float) Math.cos(angle);
            float dz = (float) Math.sin(angle);
            // Gust fronts are carried along the layer's prevailing direction at its prevailing speed.
            // Both are fixed: the way they have come grows with the time, so anything that varied
            // (the veering angle, the speed at this height) would sweep the whole field about.
            float base = 1.1f * i;
            float travel = seconds * DRIFT[i];
            float g = gusts.GetNoise(x - (float) Math.cos(base) * travel, y * 0.5f, z - (float) Math.sin(base) * travel);
            float speed = drift * Math.max(0.1f, 1f + 0.9f * g);
            wx += dx * speed;
            wz += dz * speed;
        }

        // The whirlpool's core and the Drain, turning with the water (anticlockwise from above).
        if (y < Layer.OCEANIA.getYStart() - 500 && y > Layer.THE_DRAIN.getYEnd() && r > 1f) {
            float spin = SPIN * Math.min(1f, DrainGenerator.RADIUS / r) * (1f - 0.7f * Breath.warning(seconds));
            if (r > DrainGenerator.RADIUS * 4f) {
                spin *= Math.max(0f, 1f - (r - DrainGenerator.RADIUS * 4f) / (DrainGenerator.RADIUS * 4f));
            }
            wx += -z / r * spin;
            wz += x / r * spin;
        }

        out[0] = wx;
        out[1] = wy;
        out[2] = wz;
    }

    /** How far the breath at full flow lifts the middle of a net across the Throat, in blocks; how far out from the axis nets are fast; and how near to whoever looks they lie still. */
    public static final float BELLY = 5.5f;
    public static final float FAST = 57f;
    public static final float STILL = 6f;
    public static final float MOVES = 28f;

    /**
     * How far a net across the Throat bellies up there, or down, for eyes that are {@code far} from it. It is drawn so and no more: near by it hangs where it is spun, for that
     * is where it holds whoever is in it. The same in GLSL: {@code render/WorldShaders}.
     */
    public static float belly(float x, float y, float z, float seconds, float far) {
        float up = (y - ThroatGenerator.BOTTOM) / (ThroatGenerator.TOP - ThroatGenerator.BOTTOM);
        if (up <= 0f || up >= 1f) {
            return 0f;
        }
        return BELLY * Breath.flow(seconds, up) * Math.max(0f, 1f - (x * x + z * z) / (FAST * FAST)) * smoothstep(STILL, MOVES, far);
    }

    /** How fast the breath goes up the middle of the Throat at a height, blocks a second; less than 0 for down, and 0 outside it. */
    public float throat(float y, float seconds) {
        if (y < ThroatGenerator.BOTTOM || y > ThroatGenerator.TOP) {
            return 0f;
        }
        float up = (y - ThroatGenerator.BOTTOM) / (ThroatGenerator.TOP - ThroatGenerator.BOTTOM);
        return MAX_UPDRAFT * Breath.flow(seconds, up);
    }

    /** How much of the wind in the middle of the Throat there is so far from its axis. */
    private static float open(float x, float y, float z, float r) {
        float off = ThroatGenerator.wallAt((int) Math.floor(y), (float) Math.atan2(z, x)) - r;
        return off >= 0f ? AT_WALL + (1f - AT_WALL) * smoothstep(0f, LEE, off) : AT_WALL * (1f - smoothstep(0f, INTO, -off));
    }

    /** A layer's prevailing speed at height y; in the Edge it dies away going down into the pit. */
    static float drift(Layer layer, float y) {
        float d = DRIFT[layer.ordinal()];
        if (layer == Layer.THE_EDGE) {
            d *= 1f - 0.8f * smoothstep(0f, -300f, y);
        }
        return d;
    }

    private static float smoothstep(float a, float b, float v) {
        float t = Math.max(0f, Math.min(1f, (v - a) / (b - a)));
        return t * t * (3f - 2f * t);
    }
}
