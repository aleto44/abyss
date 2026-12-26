package com.example.abyss.render;

import com.badlogic.gdx.utils.FloatArray;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.air.Eruption;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.boiler.BoilerGenerator;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import com.example.abyss.world.water.OceaniaSea;
import org.lwjgl.BufferUtils;

import java.nio.FloatBuffer;
import java.util.List;
import java.util.Random;

import static org.lwjgl.opengl.GL33.*;

/**
 * Steam and mist, in the game's effect style: tiny voxel cubes, instanced, that grow as they
 * rise and shrink away. Like the spray ({@link SprayRenderer}), each cube is a formula of its
 * seed and the world's clock, and the breath's eruption ({@link Breath}) drives them all:
 * <ul>
 *   <li><b>Vents</b>: steam off the mouths of the Boiler's vent towers, a wisp most of the time,
 *       a plume during an eruption.</li>
 *   <li><b>The eruption</b>: a column of steam boiling up out of the Boiler's pit to its ceiling
 *       and up the Drain, for the eruption's twelve seconds and a little after.</li>
 *   <li><b>The geyser</b>: the same eruption arriving in Oceania: steam shooting up the
 *       whirlpool's air core and out above the sea, swirling with it, spreading and falling back.
 *       It slackens with the whirlpool as the eruption nears ({@link Breath#warning}) and fires
 *       at the eruption.</li>
 *   <li><b>The geyser over the sea</b>, as a real one behaves, on a huge scale: ragged spouts of
 *       water thrown up in uneven bursts, that slow, hang and break up as they fall; steam boiling
 *       off them in clouds that swell, roll and lean away on the wind; and spray rolling out over
 *       the sea where the water comes down. All white water and steam; the only colour is the
 *       core's glow, lighting the steam from inside low down. Thickening steam out of the
 *       whirlpool gives the warning before it.</li>
 *   <li><b>Sea mist</b>: wisps of tiny cubes drifting low over Oceania's sea, in a tile that
 *       repeats round the camera but stays put in the world.</li>
 *   <li><b>Grit in the Throat</b>: dust and sand that the breath carries, in rows drawn out along the way it goes; none hangs there while it holds its breath.</li>
 *   <li><b>Water coming down</b>: the masses the geyser threw up ({@link Eruption.Slug}), which hit like rock.</li>
 *   <li><b>Specks in the water</b>: with the camera under any water, tiny motes hanging in it,
 *       in a tile like the mist's.</li>
 * </ul>
 * Nothing here may read the wind at the camera: a cube's drift is the wind times its age, so
 * every cube would shift whenever the player moved. Each group has a fixed place it reads it at.
 */
final class SteamRenderer {

    private static final int INSTANCE_FLOATS = 8;
    private static final int VENT = 0;
    private static final int ERUPTION = 1;
    private static final int GEYSER = 2;
    private static final int MIST = 3;
    private static final int MOTES = 4;
    private static final int SPOUTS = 5;
    private static final int CLOUDS = 6;
    private static final int SURGE = 7;
    private static final int WISPS = 8;
    private static final int GRIT = 9;
    private static final int FALLS = 10;
    /** The tile the grit repeats in, and how many rows of how many cubes it has. */
    private static final float GRIT_TILE = 140f;
    private static final int GRIT_ROWS = 3600;
    private static final int GRIT_CUBES = 6;
    /** How fast it goes with the breath at its strongest, in blocks a second. */
    private static final float GRIT_FLIES = 95f;
    /** Seconds after an eruption starts below until its blast comes through the sea. */
    private static final float SEA_DELAY = (OceaniaSea.LEVEL - DomeGenerator.BOTTOM) / Eruption.GEYSER_CLIMB;
    /** Seconds after an eruption starts until the last of its cloud over the sea is gone. */
    private static final float CLOUD_LASTS = 100f;
    /** The mist's tile: cubes repeat every this many blocks, round the camera. */
    private static final float MIST_TILE = 480f;
    private static final int MIST_WISPS = 150;
    private static final int WISP_CUBES = 80;
    /** The tile of the specks in the water, and how many it holds. */
    private static final float MOTE_TILE = 36f;
    private static final int MOTE_COUNT = 1600;

    private static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec4 i_origin; // where the cube starts; w its seed
            layout(location = 1) in vec4 i_param;  // x kind, y rise (blocks), z radius, w size

            uniform mat4 u_viewProj;
            uniform vec3 u_camera;
            uniform float u_time;
            uniform vec3 u_wind;
            uniform float u_period;
            uniform float u_eruptionEnd;
            uniform float u_warning;
            uniform float u_seaLevel;
            uniform float u_tile;
            uniform float u_moteTile;
            uniform float u_waterTop;
            uniform float u_blown; // how far the breath has carried the grit
            uniform float u_blows; // how hard it blows here, -1 to 1

            out vec3 v_rel;
            out vec3 v_world;
            flat out vec3 v_normal;
            flat out float v_alpha;
            flat out float v_shade;
            flat out float v_soft;
            uniform vec3 u_daylight;
            flat out vec3 v_glow; // light let through it: the air's, and low down the core's
            out float v_dist;

            const vec3 CORNERS[36] = vec3[](
                    vec3(1, -1, -1), vec3(1, 1, -1), vec3(1, 1, 1), vec3(1, -1, -1), vec3(1, 1, 1), vec3(1, -1, 1),
                    vec3(-1, -1, -1), vec3(-1, -1, 1), vec3(-1, 1, 1), vec3(-1, -1, -1), vec3(-1, 1, 1), vec3(-1, 1, -1),
                    vec3(-1, 1, -1), vec3(-1, 1, 1), vec3(1, 1, 1), vec3(-1, 1, -1), vec3(1, 1, 1), vec3(1, 1, -1),
                    vec3(-1, -1, -1), vec3(1, -1, -1), vec3(1, -1, 1), vec3(-1, -1, -1), vec3(1, -1, 1), vec3(-1, -1, 1),
                    vec3(-1, -1, 1), vec3(1, -1, 1), vec3(1, 1, 1), vec3(-1, -1, 1), vec3(1, 1, 1), vec3(-1, 1, 1),
                    vec3(-1, -1, -1), vec3(-1, 1, -1), vec3(1, 1, -1), vec3(-1, -1, -1), vec3(1, 1, -1), vec3(1, -1, -1));
            const vec3 NORMALS[6] = vec3[](vec3(1, 0, 0), vec3(-1, 0, 0), vec3(0, 1, 0), vec3(0, -1, 0), vec3(0, 0, 1), vec3(0, 0, -1));

            const float SEA_DELAY = %s;
            const float SPOUT = %s;
            const float VORTEX = %s;
            const float PULL = %s;
            const float SLUG_FALLS = %s;

            vec3 hash3(float s) {
                return fract(sin(vec3(s * 12.9898, s * 78.233, s * 37.719)) * 43758.5453);
            }

            // How hard the eruption was blowing at this time: 0, rising to 1 in its first
            // seconds, dying away over the half minute after it.
            float eruption(float time) {
                float p = fract(time / u_period);
                float e = u_eruptionEnd;
                if (p < e) {
                    return smoothstep(0.0, 0.15 * e, p);
                }
                return exp(-(p - e) * u_period / 9.0);
            }

            // Noise in time, 0..1: what makes the bursts uneven.
            float gusty(float t) {
                float i = floor(t);
                float f = fract(t);
                return mix(hash3(i * 0.137 + 0.5).x, hash3(i * 0.137 + 0.637).x, f * f * (3.0 - 2.0 * f));
            }

            void main() {
                float seed = i_origin.w;
                int kind = int(i_param.x + 0.5);
                vec3 h = hash3(seed * 1.37 + 0.11);
                vec3 p = i_origin.xyz;
                float rise = i_param.y;
                float radius = i_param.z;
                float size;
                float alpha;
                float shade = 0.1 + 0.35 * h.z;
                // Blocks over which a cube fades out against whatever it meets.
                float soft = 1.5;
                vec3 glow = vec3(0.0);
                float own = fract(seed * 91.7);
                // Cubes over the sea belong to a clump (a spout, a cloud): its own numbers, the same
                // for all its cubes. Never quite 0, or a few would show with no eruption at all.
                float clump = i_param.y;
                vec3 k = max(hash3(clump * 7.91 + 2.3), 0.004);
                vec3 k2 = hash3(clump * 3.17 + 5.9);
                // Bigger from far off, or it would be too fine to see across the sea. By the distance
                // to the axis, so the whole geyser changes together.
                float reach = clamp(length(u_camera.xz) / 600.0, 1.0, 2.2);
                if (kind == 0) {
                    // Vent steam: rises, widens, blows off; a few wisps always, a plume in an eruption.
                    float life = 6.0;
                    float t = fract(u_time / life + seed);
                    float age = t * life;
                    float strength = eruption(u_time - age);
                    float shown = step(h.x, 0.15 + 0.85 * strength);
                    float up = (3.0 + 9.0 * strength) * age;
                    vec2 out2 = (h.xy - 0.5) * (1.0 + age * 0.9);
                    p += vec3(out2.x, up, out2.y) + u_wind * age * 0.7;
                    size = (0.10 + 0.55 * t) * (0.5 + 0.8 * h.z) * (1.0 - t * t) * shown;
                    alpha = 0.32;
                } else if (kind == 1 || kind == 2) {
                    // A column boiling up, fed by the eruption: each cube leaves the bottom when
                    // it would and goes up at the speed of the blast when it left.
                    float life = kind == 1 ? 10.0 : 18.0;
                    float t = fract(u_time / life + seed);
                    float age = t * life;
                    float strength = eruption(u_time - age);
                    float speed = (kind == 1 ? 90.0 : 120.0) * (0.6 + 0.4 * h.y);
                    float height = min(speed * age, rise);
                    // Over the top it spreads out and drifts back down.
                    float over = max(speed * age - rise, 0.0) / speed;
                    float ang = 6.2831853 * h.x;
                    float r = radius * sqrt(h.z) + over * (10.0 + 30.0 * h.y);
                    if (kind == 2) {
                        // Turning with the whirlpool.
                        ang += age * 0.35 * (1.0 - 0.7 * u_warning);
                    }
                    p += vec3(cos(ang) * r, height - over * over * 6.0, sin(ang) * r) + u_wind * over * 2.0;
                    // Mostly small cubes, a few big ones.
                    float puff = kind == 1 ? 1.9 : 1.4;
                    size = puff * (0.25 + 0.75 * own * own) * (0.5 + 0.8 * t) * (1.0 - t * t) * strength;
                    alpha = 0.34;
                } else if (kind == 3) {
                    // Sea mist: wisps going steadily the way the layer's wind blows, a whole number
                    // of tiles an hour, so they carry on unbroken when the clock starts over.
                    float t = fract(u_time / 40.0 + seed);
                    vec2 xz = p.xz + u_tile * vec2(-11.0, 8.0) * (u_time / 3600.0);
                    vec2 off = mod(xz - u_camera.xz + 0.5 * u_tile, u_tile) - 0.5 * u_tile;
                    xz = u_camera.xz + off;
                    float r = length(xz);
                    float inSea = step(%s, r) * step(r, %s);
                    p = vec3(xz.x, u_seaLevel + 1.2 + rise + 0.4 * sin(u_time * 0.3 + 6.28 * h.x), xz.y);
                    size = (0.04 + 0.10 * h.y * h.y) * smoothstep(0.0, 0.2, t) * (1.0 - smoothstep(0.8, 1.0, t)) * inSea;
                    // Gone by the edge of the tile, where they come round again.
                    alpha = 0.34 * (1.0 - smoothstep(0.30, 0.48, length(off) / u_tile))
                            * smoothstep(2.0, 14.0, distance(p, u_camera));
                    shade = 0.2 + 0.2 * h.z;
                    soft = 0.5;
                } else if (kind == %d) {
                    // A spout: a clump of water strung out along its way up, thrown as hard as the
                    // burst it left in, hanging at the top, then falling back as spray.
                    float life = 15.0;
                    float whole = fract(u_time / life + clump) * life;
                    float left = u_time - whole - SEA_DELAY;
                    float strength = eruption(left);
                    float burst = 0.30 + 0.70 * smoothstep(0.25, 0.80, gusty(left * 0.8));
                    float top = SPOUT * burst * (0.45 + 0.55 * k.y) * sqrt(strength);
                    float age = max(whole - 0.9 * own * own, 0.0);
                    float v0 = sqrt(2.0 * 24.0 * (top + 40.0));
                    float apex = v0 / 24.0;
                    float rising = min(age, apex);
                    float fall = max(age - apex, 0.0);
                    // The air holds the spray back as it falls.
                    float drop = 45.0 * (fall - (1.0 - exp(-0.55 * fall)) / 0.55);
                    float ang = 6.2831853 * k2.x;
                    float lean = 1.0 + 9.0 * k2.y * k2.y;
                    p = vec3(cos(ang), 0.0, sin(ang)) * (14.0 * sqrt(k2.z) + lean * age);
                    p.y = u_seaLevel - 40.0 + v0 * rising - 12.0 * rising * rising - drop;
                    // Tight as it leaves, tearing apart as it slows.
                    p += i_origin.xyz * vec3(1.0, 1.5, 1.0) * (2.0 + 1.5 * rising + 2.6 * fall);
                    p += u_wind * (0.3 * rising + 1.1 * fall);
                    float shown = step(k.x, strength) * step(u_seaLevel - 60.0, p.y);
                    size = (0.35 + 0.95 * h.y * h.y) * reach * shown * smoothstep(0.0, 0.3, age)
                            * (1.0 - 0.85 * smoothstep(0.5, 4.0 + 4.0 * h.x, fall));
                    alpha = 0.80;
                    shade = 0.05 + 0.25 * h.z;
                    glow = vec3(0.30, 0.33, 0.35) * (1.0 - shade) * u_daylight;
                } else if (kind == %d) {
                    // A cloud of steam: shot up, slowing, swelling, rolling outwards over itself, then
                    // leaning away downwind and thinning.
                    float life = 30.0;
                    float t = fract(u_time / life + clump);
                    float age = t * life;
                    float left = u_time - age - SEA_DELAY;
                    float strength = eruption(left);
                    float burst = 0.45 + 0.55 * gusty(left * 0.8);
                    float slowed = 1.0 - exp(-age / 4.5);
                    float ang = 6.2831853 * k2.x;
                    vec3 away = vec3(cos(ang), 0.0, sin(ang));
                    float up = (170.0 + 420.0 * k.y) * burst * (0.4 + 0.6 * strength);
                    float wide = 15.0 + 62.0 * (1.0 - exp(-age / 7.0)) * (0.45 + 0.85 * k.z * k.z);
                    // Rolling: the outside sinks as the middle rises.
                    float roll = 2.6 * (1.0 - exp(-age / 6.0)) * (0.5 + k2.z);
                    vec3 o = i_origin.xyz;
                    float a = dot(o, away);
                    o += away * (a * cos(roll) + o.y * sin(roll) - a);
                    o.y = i_origin.y * cos(roll) - a * sin(roll);
                    // Lumpy, never a ball.
                    o *= 0.72 + 0.40 * sin(o.x * 4.1 + 40.0 * clump) * sin(o.z * 3.7 + o.y * 2.9 + 23.0 * clump);
                    p = away * (6.0 + 60.0 * k2.y * slowed) + o * wide * vec3(1.0, 0.85, 1.0);
                    p.y += u_seaLevel - 140.0 + up * slowed + 2.2 * age;
                    p += vec3(u_wind.x, 0.0, u_wind.z) * age * 1.1;
                    float shown = step(k.x, strength);
                    size = (0.9 + 2.3 * own * own) * (0.55 + 0.45 * slowed) * reach * shown
                            * smoothstep(0.0, 0.04, t) * (1.0 - smoothstep(0.45 + 0.35 * h.x, 1.0, t));
                    alpha = 0.50 * (1.0 - 0.55 * t);
                    // Lit from above, in shade underneath.
                    shade = clamp(0.36 - 0.50 * o.y + 0.16 * (h.z - 0.5), 0.0, 1.0);
                    // The core's light shining up through it, low down in the thick of it.
                    float over = max(p.y - u_seaLevel, 0.0);
                    glow = vec3(1.0, 0.46, 0.14) * 0.62 * exp(-over / 75.0) * exp(-length(p.xz) / 40.0)
                            * smoothstep(-0.3, 0.9, -o.y) * eruption(u_time - SEA_DELAY) + 0.34 * (1.0 - 0.75 * shade);
                } else if (kind == %d) {
                    // Spray and mist rolling out over the sea from where the water comes down: far
                    // one way, hardly at all another.
                    float life = 24.0;
                    float t = fract(u_time / life + clump);
                    float age = t * life;
                    float strength = eruption(u_time - age - SEA_DELAY - 4.0);
                    float ang = 6.2831853 * k2.x;
                    float far = (70.0 + 380.0 * k.y * k.z) * (1.0 - exp(-age / 8.0));
                    vec3 away = vec3(cos(ang), 0.0, sin(ang));
                    float wide = 10.0 + 42.0 * (1.0 - exp(-age / 6.0)) * (0.5 + 0.8 * k2.z);
                    p = away * (20.0 + 30.0 * k2.y + far) + i_origin.xyz * wide * vec3(1.25, 0.0, 1.25);
                    p += vec3(u_wind.x, 0.0, u_wind.z) * age * 0.8;
                    float r2 = max(dot(p.xz, p.xz), 1.0);
                    p.y = u_seaLevel - min(VORTEX / r2, 120.0) + 1.0
                            + (i_origin.y + 0.8) * wide * 0.42 * (0.6 + 0.6 * sin(3.1416 * min(age / 9.0, 1.0)));
                    size = (0.5 + 1.3 * own * own) * reach * step(k.x, strength)
                            * smoothstep(0.0, 0.08, t) * (1.0 - smoothstep(0.35 + 0.4 * h.x, 1.0, t));
                    alpha = 0.34 * (1.0 - 0.6 * t);
                    shade = clamp(0.32 - 0.40 * i_origin.y + 0.16 * (h.z - 0.5), 0.0, 1.0);
                    glow = vec3(0.26, 0.28, 0.30) * (1.0 - 0.75 * shade) * u_daylight;
                } else if (kind == %d) {
                    // The warning: steam seeping up out of the core, thicker and thicker, until the
                    // blast comes through the sea.
                    float life = 12.0;
                    float t = fract(u_time / life + clump);
                    float age = t * life;
                    float since = fract(u_time / u_period) * u_period;
                    float near = max(u_warning, 1.0 - smoothstep(SEA_DELAY - 2.0, SEA_DELAY + 2.0, since));
                    float ang = 6.2831853 * k2.x + 0.12 * age;
                    float wide = 5.0 + 17.0 * t * (0.6 + 0.8 * k.z);
                    p = vec3(cos(ang), 0.0, sin(ang)) * (28.0 * sqrt(k2.y)) + i_origin.xyz * wide * vec3(1.0, 1.3, 1.0);
                    p.y += u_seaLevel - 150.0 + (150.0 + 90.0 * k.y) * t;
                    p += vec3(u_wind.x, 0.0, u_wind.z) * age * 0.8 * smoothstep(0.4, 1.0, t);
                    size = (0.4 + 0.9 * own * own) * reach * smoothstep(0.0, 0.15, t) * (1.0 - smoothstep(0.4, 1.0, t))
                            * smoothstep(k.x - 0.15, k.x + 0.05, near);
                    alpha = 0.36;
                    shade = clamp(0.45 - 0.4 * i_origin.y, 0.0, 1.0);
                    glow = 0.2 * u_daylight + vec3(1.0, 0.50, 0.18) * 0.25 * near * exp(-max(p.y - u_seaLevel + 110.0, 0.0) / 50.0);
                } else if (kind == %d) {
                    // Grit: a row of cubes one behind the other, as far apart as it is fast.
                    vec3 at = p + vec3(1.6 * sin(u_time * 0.7 + 6.28 * h.x), u_blown, 1.6 * cos(u_time * 0.6 + 6.28 * h.x));
                    vec3 off = mod(at - u_camera + 0.5 * u_tile, u_tile) - 0.5 * u_tile;
                    p = u_camera + off;
                    p.y -= i_param.y * 1.5 * u_blows;
                    float far = length(off) / (0.5 * u_tile);
                    float r = length(p.xz);
                    size = (0.045 + 0.12 * h.y * h.y * h.y) * (1.0 - 0.11 * i_param.y) * smoothstep(0.02, 0.3, abs(u_blows)) * (1.0 - smoothstep(46.0, 59.0, r)) * step(h.z * 0.9, abs(u_blows));
                    alpha = 0.85 * (1.0 - smoothstep(0.7, 1.0, far)) * smoothstep(0.01, 0.05, far);
                    shade = h.x < 0.45 ? 0.1 : 1.3 + 0.5 * h.x;
                    soft = 0.1;
                } else if (kind == %d) {
                    // A mass of water: Eruption.Slug.over. Origin: where it comes down, how high it gets; when it leaves; how large it is.
                    float since = fract(u_time / u_period) * u_period - i_param.y;
                    float v0 = sqrt(2.0 * PULL * p.y);
                    float up = v0 / PULL;
                    float fast = SLUG_FALLS / PULL;
                    float dropped = 0.5 * SLUG_FALLS * fast;
                    float lasts = up + fast + max(p.y - dropped, 0.0) / SLUG_FALLS;
                    float t = clamp(since, 0.0, lasts);
                    float down = max(t - up, 0.0);
                    float over = t < up ? v0 * t - 0.5 * PULL * t * t
                            : p.y - (down < fast ? 0.5 * PULL * down * down : dropped + SLUG_FALLS * (down - fast));
                    // Its cubes keep together, drawn out behind it as it falls.
                    vec3 o = normalize(h - 0.5 + 1e-3) * pow(own, 0.4) * i_param.z;
                    o.y *= 1.0 + 0.5 * min(down, 2.0) * step(0.0, o.y);
                    p = vec3(p.x * t / lasts, u_seaLevel + over, p.z * t / lasts) + o;
                    size = (0.35 + 0.45 * h.y) * step(0.0, since) * step(since, lasts) * smoothstep(0.0, 0.6, since);
                    alpha = 0.92;
                    shade = 0.12 + 0.4 * h.z;
                    soft = 0.4;
                } else {
                    // Specks hanging in the water, drifting and sinking slowly.
                    vec3 at = p + u_moteTile * vec3(14.0, -5.0, -11.0) * (u_time / 3600.0)
                            + 0.35 * sin(u_time * vec3(0.31, 0.23, 0.27) + 6.28 * h);
                    vec3 off = mod(at - u_camera + 0.5 * u_moteTile, u_moteTile) - 0.5 * u_moteTile;
                    p = u_camera + off;
                    float far = length(off) / (0.5 * u_moteTile);
                    size = (0.010 + 0.030 * h.y * h.y * h.y) * step(p.y, u_waterTop - 0.2);
                    alpha = 0.60 * (1.0 - smoothstep(0.55, 1.0, far)) * smoothstep(0.02, 0.08, far);
                    soft = 0.1;
                }
                // Thin right in front of the eyes, so standing in steam isn't a wall of white.
                if (kind != 3 && kind != 4 && kind < 9) {
                    alpha *= mix(0.15, 1.0, smoothstep(1.0, 9.0, distance(p, u_camera)));
                }
                int face = gl_VertexID / 6;
                vec3 rel = p - u_camera + CORNERS[gl_VertexID] * size;
                gl_Position = u_viewProj * vec4(rel, 1.0);
                v_rel = rel;
                v_world = u_camera + rel;
                v_normal = NORMALS[face];
                v_alpha = alpha;
                v_shade = shade;
                v_soft = soft;
                v_glow = glow;
                v_dist = length(rel);
            }
            """.formatted(SEA_DELAY, Eruption.GEYSER_TOP - OceaniaSea.LEVEL, OceaniaSea.VORTEX, Eruption.PULL, Eruption.SLUG_FALLS,
                    OceaniaSea.DRAIN_RADIUS * 3f, DomeGenerator.SEA_RADIUS - 150f,
                    SPOUTS, CLOUDS, SURGE, WISPS, GRIT, FALLS);

    private static final String FRAGMENT = WorldShaders.COMMON + """
            in vec3 v_rel;
            in vec3 v_world;
            flat in vec3 v_normal;
            flat in float v_alpha;
            flat in float v_shade;
            flat in float v_soft;
            flat in vec3 v_glow;
            in float v_dist;
            uniform sampler2D u_depth;
            uniform int u_hasDepth;
            uniform vec2 u_viewport;
            uniform vec3 u_camForward;
            uniform float u_near;
            out vec4 fragColor;

            void main() {
                // Soft where it meets the ground, the sea or anything else: fades out over the
                // last blocks before what is behind it, so no cube shows a hard line there.
                float soft = 1.0;
                if (u_hasDepth == 1) {
                    float d = texture(u_depth, gl_FragCoord.xy / u_viewport).r;
                    if (d > 1e-7) {
                        float behind = u_near / d - dot(v_rel, u_camForward);
                        soft = clamp(behind / v_soft, 0.0, 1.0);
                    }
                }
                if (soft <= 0.0) {
                    discard;
                }
                vec3 n = v_normal;
                vec3 light = lightAt(v_world, n, 1.0, 1.0, vec3(1.0));
                // White to warm grey, flat per cube; steam is lit through, so it glows a little.
                vec3 albedo = mix(vec3(1.0, 1.0, 0.99), vec3(0.50, 0.54, 0.59), v_shade);
                vec3 color = albedo * (light * 0.8 + 0.35 * u_daylight);
                color += v_glow;
                fragColor = vec4(throughAir(color, v_world, v_rel, v_dist), v_alpha * soft);
            }
            """;

    /**
     * One group of cubes drawn together, with the box it stays in (null for those round the camera)
     * and the place its wind is read at (null for those that drift by the clock alone).
     */
    private record Group(int first, int count, float[] bounds, float minY, float maxY, float[] windAt) {
    }

    private final GlShader shader = new GlShader(VERTEX, FRAGMENT);
    private final WorldUniforms uniforms = new WorldUniforms(shader);
    private final int uViewProj = shader.uniform("u_viewProj");
    private final int uCamera = shader.uniform("u_camera");
    private final int uWind = shader.uniform("u_wind");
    private final int uPeriod = shader.uniform("u_period");
    private final int uEruptionEnd = shader.uniform("u_eruptionEnd");
    private final int uWarning = shader.uniform("u_warning");
    private final int uSeaLevel = shader.uniform("u_seaLevel");
    private final int uTile = shader.uniform("u_tile");
    private final int uMoteTile = shader.uniform("u_moteTile");
    private final int uWaterTop = shader.uniform("u_waterTop");
    private final int uDepth = shader.uniform("u_depth");
    private final int uHasDepth = shader.uniform("u_hasDepth");
    private final int uViewport = shader.uniform("u_viewport");
    private final int uCamForward = shader.uniform("u_camForward");
    private final int uNear = shader.uniform("u_near");
    /** The unit the scene's depth copy is bound to (the see-through water's). */
    private static final int DEPTH_UNIT = 5;
    private final int vao = glGenVertexArrays();
    private final int vbo = glGenBuffers();
    private final Group[] groups;
    /** Where the geyser over the sea and its warning are in {@link #groups}; the mist and the specks are at their kind. */
    private static final int OVER_SEA = 5;
    private static final int WARNING = 6;
    private static final int IN_THROAT = 7;
    private static final int COMING_DOWN = 8;
    private final float[] wind = new float[3];
    private final int uBlown = shader.uniform("u_blown");
    private final int uBlows = shader.uniform("u_blows");
    /** How far the breath has carried the grit, and when that was so. */
    private float blown;
    private float blownAt = -1;

    SteamRenderer(long seed) {
        FloatArray data = new FloatArray(1 << 16);
        Random random = new Random(0x57EA3L);
        groups = new Group[9];

        // Vents.
        int first = 0;
        List<float[]> mouths = BoilerGenerator.ventMouths(seed);
        for (float[] m : mouths) {
            for (int i = 0; i < 160; i++) {
                data.addAll(m[0], m[1] + 0.5f, m[2], random.nextFloat(), VENT, 0f, 0f, 1f);
            }
        }
        float boilerFloor = BoilerGenerator.BOTTOM;
        groups[0] = group(first, data, boilerFloor, BoilerGenerator.TOP + 50f, BoilerGenerator.RADIUS,
                BoilerGenerator.RADIUS * 0.6f, boilerFloor + 150f);

        // The eruption, up from the Boiler's pit to its ceiling.
        first = data.size / INSTANCE_FLOATS;
        float pitTop = BoilerGenerator.BOTTOM + 100f;
        for (int i = 0; i < 7000; i++) {
            data.addAll(0f, pitTop - 60f, 0f, random.nextFloat(), ERUPTION, BoilerGenerator.TOP - pitTop + 60f,
                    BoilerGenerator.PIT_RADIUS * 0.6f, 1f);
        }
        groups[1] = group(first, data, boilerFloor, BoilerGenerator.TOP + 50f, BoilerGenerator.PIT_RADIUS + 60f,
                0f, BoilerGenerator.TOP - 20f);

        // The geyser, up the whirlpool's core from the Drain to above the sea.
        first = data.size / INSTANCE_FLOATS;
        float drain = DomeGenerator.BOTTOM;
        float geyserTop = Eruption.GEYSER_TOP;
        for (int i = 0; i < 8000; i++) {
            data.addAll(0f, drain, 0f, random.nextFloat(), GEYSER, OceaniaSea.LEVEL + 40f - drain,
                    OceaniaSea.DRAIN_RADIUS * 0.7f, 1f);
        }
        groups[2] = group(first, data, drain, geyserTop + 60f, OceaniaSea.DRAIN_RADIUS + 120f, 0f, geyserTop);

        // What comes out over the sea. Drawn only while there is any, so it costs nothing between eruptions.
        first = data.size / INSTANCE_FLOATS;
        clumps(data, random, SPOUTS, 260, 80);
        clumps(data, random, CLOUDS, 210, 200);
        clumps(data, random, SURGE, 120, 100);
        groups[OVER_SEA] = group(first, data, OceaniaSea.LEVEL - 100f, geyserTop + 250f, 700f, 0f, OceaniaSea.LEVEL + 150f);

        // The steam that warns of it.
        first = data.size / INSTANCE_FLOATS;
        clumps(data, random, WISPS, 45, 80);
        groups[WARNING] = group(first, data, OceaniaSea.LEVEL - 200f, OceaniaSea.LEVEL + 160f, 130f, 0f, OceaniaSea.LEVEL + 50f);

        // Sea mist, in long thin wisps scattered over one tile, thickest along their middles.
        first = data.size / INSTANCE_FLOATS;
        for (int w = 0; w < MIST_WISPS; w++) {
            float cx = random.nextFloat() * MIST_TILE;
            float cz = random.nextFloat() * MIST_TILE;
            float angle = (float) (-0.63 + 0.5 * random.nextGaussian());
            float ux = (float) Math.cos(angle);
            float uz = (float) Math.sin(angle);
            float length = 5f + 11f * random.nextFloat();
            float height = 5f * random.nextFloat() * random.nextFloat();
            for (int i = 0; i < WISP_CUBES; i++) {
                float along = (float) random.nextGaussian() * length;
                float bend = 2.5f * (float) Math.sin(along * 0.25f + w);
                float across = bend + (float) random.nextGaussian() * 1.3f;
                data.addAll(cx + ux * along - uz * across, 0f, cz + uz * along + ux * across, random.nextFloat(), MIST,
                        Math.max(0f, height + (float) random.nextGaussian() * 0.45f), 0f, 1f);
            }
        }
        groups[MIST] = new Group(first, data.size / INSTANCE_FLOATS - first, null,
                OceaniaSea.LEVEL - 200f, Layer.OCEANIA.getYStart() + 100f, null);

        // Specks in the water, scattered through one tile.
        first = data.size / INSTANCE_FLOATS;
        for (int i = 0; i < MOTE_COUNT; i++) {
            data.addAll(random.nextFloat() * MOTE_TILE, random.nextFloat() * MOTE_TILE, random.nextFloat() * MOTE_TILE,
                    random.nextFloat(), MOTES, 0f, 0f, 1f);
        }
        groups[MOTES] = new Group(first, MOTE_COUNT, null, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, null);

        // Grit, a few and a few together.
        first = data.size / INSTANCE_FLOATS;
        for (int i = 0; i < GRIT_ROWS; i++) {
            float x = random.nextFloat() * GRIT_TILE;
            float y = random.nextFloat() * GRIT_TILE;
            float z = random.nextFloat() * GRIT_TILE;
            float seed1 = random.nextFloat();
            for (int j = 0; j < GRIT_CUBES; j++) {
                float loose = 2.6f * (float) Math.sqrt(j);
                data.addAll(x + loose * (float) random.nextGaussian(), y + 2 * loose * (float) random.nextGaussian(), z + loose * (float) random.nextGaussian(), seed1, GRIT,
                        (GRIT_CUBES - 1) * random.nextFloat(), 0f, 1f);
            }
        }
        groups[IN_THROAT] = new Group(first, GRIT_ROWS * GRIT_CUBES, null, ThroatGenerator.BOTTOM - 60f, ThroatGenerator.TOP + 60f, null);

        // The water that comes down.
        first = data.size / INSTANCE_FLOATS;
        for (Eruption.Slug s : Eruption.SLUGS) {
            for (int j = 0; j < 22; j++) {
                data.addAll(s.x(), s.top(), s.z(), random.nextFloat(), FALLS, s.leaves(), s.size(), 1f);
            }
        }
        groups[COMING_DOWN] = group(first, data, OceaniaSea.LEVEL - 20f, geyserTop + 40f, 200f, 0f, OceaniaSea.LEVEL + 50f);

        FloatBuffer buffer = BufferUtils.createFloatBuffer(Math.max(1, data.size));
        buffer.put(data.items, 0, data.size).flip();
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, buffer, GL_STATIC_DRAW);
        int stride = INSTANCE_FLOATS * Float.BYTES;
        glVertexAttribPointer(0, 4, GL_FLOAT, false, stride, 0L);
        glVertexAttribPointer(1, 4, GL_FLOAT, false, stride, 4L * Float.BYTES);
        glEnableVertexAttribArray(0);
        glEnableVertexAttribArray(1);
        glVertexAttribDivisor(0, 1);
        glVertexAttribDivisor(1, 1);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glBindVertexArray(0);
    }

    /**
     * Adds clumps of cubes of one kind, over the axis. A cube's origin is its place in its clump, in a
     * ball of radius 1, thicker towards the outside, where a cloud is seen; its rise is its clump's seed.
     */
    private static void clumps(FloatArray data, Random random, int kind, int clumps, int cubes) {
        for (int i = 0; i < clumps; i++) {
            float seed = random.nextFloat();
            for (int j = 0; j < cubes; j++) {
                float x = (float) random.nextGaussian();
                float y = (float) random.nextGaussian();
                float z = (float) random.nextGaussian();
                float r = (float) (Math.sqrt(random.nextFloat()) / Math.max(1e-3, Math.sqrt(x * x + y * y + z * z)));
                data.addAll(x * r, y * r, z * r, random.nextFloat(), kind, seed, 0f, 1f);
            }
        }
    }

    private static Group group(int first, FloatArray data, float bottom, float top, float radius,
                               float windX, float windY) {
        float[] b = {-radius, bottom, -radius, radius, top, radius};
        return new Group(first, data.size / INSTANCE_FLOATS - first, b, bottom - 3000f, top + 3000f,
                new float[] {windX, windY, 0f});
    }

    /**
     * Draws the steam and mist, see-through. The caller has set up blending, depth testing
     * without writing depth, and no face culling.
     *
     * @param depthTexture copy of the scene's depth so far, or 0 when there is none: cubes fade
     *                     out where they meet it
     */
    void draw(Camera camera, Atmosphere atmosphere, Air air, int depthTexture, ShadowMap shadows, boolean shadowsDrawn) {
        float seconds = air.drawTime();
        shader.use();
        glUniformMatrix4fv(uViewProj, false, camera.viewProjection.val);
        glUniform3f(uCamera, camera.position.x, camera.position.y, camera.position.z);
        glUniform1f(uPeriod, Breath.PERIOD);
        glUniform1f(uEruptionEnd, Breath.eruptionEnd());
        glUniform1f(uWarning, Breath.warning(seconds));
        glUniform1f(uSeaLevel, OceaniaSea.LEVEL + OceaniaSea.tide(seconds));
        glUniform1f(uTile, MIST_TILE);
        glUniform1f(uMoteTile, MOTE_TILE);
        glUniform1f(uWaterTop, atmosphere.waterSurface);
        float blows = Breath.flow(seconds, Math.clamp((camera.position.y - ThroatGenerator.BOTTOM) / (ThroatGenerator.TOP - ThroatGenerator.BOTTOM), 0f, 1f));
        float since = seconds - blownAt;
        blownAt = seconds;
        if (since > 0f && since < 1f) { // summed up as it goes: the front is somewhere else for every height, and grit mustn't jump when whoever looks goes up or down
            blown = (blown + blows * GRIT_FLIES * since) % GRIT_TILE;
        }
        glUniform1f(uBlown, blown);
        glUniform1f(uBlows, blows);
        uniforms.set(atmosphere, seconds, shadows, shadowsDrawn);
        glUniform1i(uHasDepth, depthTexture != 0 ? 1 : 0);
        glUniform2f(uViewport, camera.viewportWidth, camera.viewportHeight);
        glUniform3f(uCamForward, camera.direction.x, camera.direction.y, camera.direction.z);
        glUniform1f(uNear, camera.near);
        glUniform1i(uDepth, DEPTH_UNIT);
        glActiveTexture(GL_TEXTURE0 + DEPTH_UNIT);
        glBindTexture(GL_TEXTURE_2D, depthTexture);
        glActiveTexture(GL_TEXTURE0);
        glBindVertexArray(vao);
        for (Group g : groups) {
            if (visible(g, camera, atmosphere, seconds)) {
                if (g.windAt() != null) {
                    air.wind(g.windAt()[0], g.windAt()[1], g.windAt()[2], wind);
                    glUniform3f(uWind, wind[0], wind[1], wind[2]);
                }
                glUniform1f(uTile, g == groups[IN_THROAT] ? GRIT_TILE : MIST_TILE);
                glDrawArraysInstancedBaseInstance(g);
            }
        }
        glBindVertexArray(0);
    }

    /** Draws one group: its instances are a range of the buffer, so the attributes are pointed at it. */
    private void glDrawArraysInstancedBaseInstance(Group g) {
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        int stride = INSTANCE_FLOATS * Float.BYTES;
        long offset = (long) g.first() * stride;
        glVertexAttribPointer(0, 4, GL_FLOAT, false, stride, offset);
        glVertexAttribPointer(1, 4, GL_FLOAT, false, stride, offset + 4L * Float.BYTES);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glDrawArraysInstanced(GL_TRIANGLES, 0, 36, g.count());
    }

    /** Whether any of it may be in view: if not, it needn't be drawn. */
    boolean inView(Camera camera, Atmosphere atmosphere, Air air) {
        for (Group g : groups) {
            if (visible(g, camera, atmosphere, air.drawTime())) {
                return true;
            }
        }
        return false;
    }

    private boolean visible(Group g, Camera camera, Atmosphere atmosphere, float seconds) {
        float since = Breath.phase(seconds) * Breath.PERIOD;
        if (g == groups[IN_THROAT] && Math.abs(Breath.flow(seconds, Math.clamp((camera.position.y - ThroatGenerator.BOTTOM) / (ThroatGenerator.TOP - ThroatGenerator.BOTTOM), 0f, 1f))) < 0.02f
                || g == groups[COMING_DOWN] && (since < SEA_DELAY || since > 50f)) {
            return false;
        }
        if (g == groups[OVER_SEA] && (since < SEA_DELAY - 1f || since > CLOUD_LASTS)
                || g == groups[WARNING] && since > SEA_DELAY + 3f && Breath.warning(seconds) <= 0f) {
            return false;
        }
        // The mist is over the water and the specks in it: only one of them can be round the camera.
        if (g == groups[MOTES] && !atmosphere.underwater || g == groups[MIST] && atmosphere.underwater) {
            return false;
        }
        if (g.count() == 0 || camera.position.y < g.minY() || camera.position.y > g.maxY()) {
            return false;
        }
        if (g.bounds() == null) {
            return true;
        }
        float[] b = g.bounds();
        float hx = (b[3] - b[0]) / 2f;
        float hy = (b[4] - b[1]) / 2f;
        float hz = (b[5] - b[2]) / 2f;
        return camera.frustum.boundsInFrustum(b[0] + hx - camera.position.x, b[1] + hy - camera.position.y,
                b[2] + hz - camera.position.z, hx, hy, hz);
    }

    void dispose() {
        glDeleteBuffers(vbo);
        glDeleteVertexArrays(vao);
        shader.dispose();
    }
}
