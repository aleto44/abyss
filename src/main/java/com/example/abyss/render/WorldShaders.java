package com.example.abyss.render;

import com.example.abyss.world.gen.ShaftLight;
import com.example.abyss.world.voxel.VoxelType;

/**
 * GLSL for chunk geometry, near and distant. Vertex format is described in
 * {@code ChunkMeshData}; distant terrain uses the same format with {@code u_scale} blocks per
 * voxel.
 * <p>
 * Haze is aerial perspective rather than a wall of fog: {@code 1 - exp(-distance * density)},
 * so far terrain fades towards the haze colour but its shape stays readable, plus a fade to
 * the haze colour over the last stretch before the end of distant terrain.
 * <p>
 * Light near the surface: sunlight from {@code Atmosphere.SUN_DIR} plus sky and ground light,
 * faded out by the surface's own height: fully lit above y = {@value #SUN_FULL_Y}, gone below
 * y = {@value #SUN_GONE_Y}.
 * <p>
 * Light below that comes from the force field, which carries light down the central shaft
 * (centred on x = z = 0): terrain inside the shaft's radius at its height
 * ({@code u_shaftRadius}, a table from {@code Atmosphere.shaftRadii}) is lit as brightly at
 * -6000 as at -600: a strong warm key light from high above, slanted like the sun, and a weaker
 * cool fill from the shaft's open air, so faces turned from the light fall into blue-grey shade. The light fades out over a short
 * distance past the shaft's edge, so caves and rock away from the shaft are dark.
 * <p>
 * Sunlight and the shaft's light are scaled by how open the space in front of the surface is
 * (darkness from the mesher, see {@code GreedyMesher}), down to {@link #CLOSED_LIGHT} where
 * nothing is open: light reaches a cave's mouth and fades as it goes in, and a closed pocket is
 * dark even in the shaft. The dim light of rock away from the shaft is left as it is, so the
 * mesher skips chunks the light can't reach ({@code ShaftLight.reaches}).
 * <p>
 * The veil: the force field also blocks the view straight up and down. Terrain far above or
 * below the camera fades into a veil, bright looking up (towards the light) and dark looking
 * down, by vertical distance alone: {@code 1 - exp(-(|dy| - VEIL_CLEAR) / VEIL_DEPTH)}. So from
 * the rim the pit sinks into darkness, and from the depths the surface is never visible. The
 * field fills the abyss only: between two points both above y = 0 there is no veil.
 * <p>
 * The glow: the air in the shaft glows with the light it carries. The part of each view ray
 * that runs through the shaft below y = 0 ({@value #GLOW_SAMPLES} samples), past the first
 * {@value #GLOW_CLEAR} blocks, tints the terrain behind it towards {@code u_glowColor}, up to
 * {@link #GLOW_MAX}, so far across the shaft the air glows while nearby rock keeps its contrast
 * and colour.
 */
final class WorldShaders {

    static final int SUN_FULL_Y = ShaftLight.SUN_FULL_Y;
    static final int SUN_GONE_Y = ShaftLight.SUN_GONE_Y;
    /** Vertical distance that stays fully clear of the veil. */
    static final int VEIL_CLEAR = 150;
    /** Vertical distance past {@link #VEIL_CLEAR} at which the veil is 63% thick. */
    static final int VEIL_DEPTH = 450;
    /** Samples along each view ray for the shaft's glow. */
    static final int GLOW_SAMPLES = 8;
    /** Blocks of shaft a view ray crosses for the glow to reach 63% of {@link #GLOW_MAX}. */
    static final int GLOW_DEPTH = 1400;
    static final String GLOW_MAX = "0.40";
    /** Blocks of shaft a view ray crosses before it glows at all, so nearby terrain stays crisp. */
    static final int GLOW_CLEAR = 300;
    /** Light left where the mesher finds no open space at all (a closed pocket), of full. */
    static final String CLOSED_LIGHT = "0.03";
    /** Entries in the shaft radius table and the blocks between them, from y = 0 down. */
    static final int SHAFT_TABLE = ShaftLight.TABLE;
    static final int SHAFT_STEP = ShaftLight.STEP;

    static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec4 a_pos;
            layout(location = 1) in vec4 a_data;

            uniform mat4 u_viewProj;
            uniform vec3 u_chunkOffset;
            uniform float u_scale;
            uniform vec4 u_materials[32];

            out vec4 v_color;
            flat out int v_material;
            out float v_shade;
            out float v_ao;
            out float v_open;
            out vec3 v_local;
            out vec3 v_normal;
            out float v_dist;
            out vec3 v_rel;

            const vec3 NORMALS[6] = vec3[](
                vec3(1, 0, 0), vec3(-1, 0, 0), vec3(0, 1, 0),
                vec3(0, -1, 0), vec3(0, 0, 1), vec3(0, 0, -1));
            const float FACE_SHADE[6] = float[](0.80, 0.80, 1.00, 0.55, 0.68, 0.68);

            void main() {
                int face = int(a_pos.w);
                vec3 rel = a_pos.xyz * u_scale + u_chunkOffset;
                gl_Position = u_viewProj * vec4(rel, 1.0);
                v_material = int(a_data.x);
                v_color = u_materials[v_material];
                float ao = a_data.y / 3.0;
                v_shade = FACE_SHADE[face] * mix(0.40, 1.0, ao);
                v_ao = ao;
                v_open = 1.0 - a_data.z / 252.0;
                v_normal = NORMALS[face];
                v_local = a_pos.xyz;
                v_dist = length(rel);
                v_rel = rel;
            }
            """;

    static final String FRAGMENT = ("""
            #version 330 core
            const float SUN_FULL_Y = %d.0;
            const float SUN_GONE_Y = %d.0;
            const float VEIL_CLEAR = %d.0;
            const float VEIL_DEPTH = %d.0;
            const int SHAFT_TABLE = %d;
            const float SHAFT_STEP = %d.0;
            const vec3 SHAFT_KEY_DIR = normalize(vec3(0.52, 0.74, 0.29));
            const vec3 SHAFT_FILL = vec3(0.40, 0.45, 0.55);
            const int GLOW_SAMPLES = %d;
            const float GLOW_DEPTH = %d.0;
            const float GLOW_MAX = %s;
            const float GLOW_CLEAR = %d.0;
            const float CLOSED_LIGHT = %s;
            const float FADE_BASE = %s;
            const float FADE_SLOPE = %s;
            const int WATER = %d;
            const int FALLING_WATER = %d;
            uniform float u_time;
            in vec4 v_color;
            flat in int v_material;
            in float v_shade;
            in float v_ao;
            in float v_open;
            in vec3 v_local;
            in vec3 v_normal;
            in float v_dist;
            in vec3 v_rel;

            uniform vec3 u_chunkOrigin;
            uniform vec3 u_fogColor;
            uniform float u_fogDensity;
            uniform float u_fadeStart;
            uniform float u_fadeEnd;
            uniform float u_light;
            uniform float u_scale;
            uniform vec3 u_sunDir;
            uniform vec3 u_sunColor;
            uniform vec3 u_skyAmbient;
            uniform vec3 u_groundAmbient;
            uniform float u_shaftRadius[SHAFT_TABLE];
            uniform vec3 u_shaftColor;
            uniform vec3 u_veilUp;
            uniform vec3 u_veilDown;
            uniform vec3 u_glowColor;

            out vec4 fragColor;

            float hash2(vec2 p) {
                p = fract(p * vec2(0.1031, 0.1030));
                p += dot(p, p.yx + 33.33);
                return fract((p.x + p.y) * p.x);
            }

            // Smooth value noise, 0..1.
            float vnoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                float a = hash2(i), b = hash2(i + vec2(1, 0)), c = hash2(i + vec2(0, 1)), d = hash2(i + vec2(1, 1));
                return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
            }

            float hash(vec3 p) {
                p = fract(p * 0.3183099 + 0.1);
                p *= 17.0;
                return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
            }

            // Radius of the shaft at a height, from the table.
            float shaftRadius(float y) {
                float f = clamp(-y / SHAFT_STEP, 0.0, float(SHAFT_TABLE - 1));
                int i = min(int(f), SHAFT_TABLE - 2);
                return mix(u_shaftRadius[i], u_shaftRadius[i + 1], f - float(i));
            }

            // Light carried down the shaft, fading out past its edge: a strong warm key light from
            // high above (tops and ledges bright) and a weaker cool fill from the shaft's open air
            // (walls facing the axis), so faces turned away fall into blue-grey shade.
            vec3 shaftLight(vec3 world) {
                float r = length(world.xz);
                float edge = shaftRadius(world.y);
                float inShaft = 1.0 - smoothstep(edge, edge + FADE_BASE + FADE_SLOPE * edge, r);
                vec2 toAxis = r > 1.0 ? -world.xz / r : vec2(0.0);
                float key = max(dot(v_normal, SHAFT_KEY_DIR), 0.0);
                float open = 0.55 + 0.45 * max(dot(v_normal, vec3(toAxis.x, 0.0, toAxis.y)), 0.0)
                        + 0.25 * max(v_normal.y, 0.0);
                vec3 lit = (u_shaftColor * key * 1.15 * mix(0.55, 1.0, v_ao)
                        + SHAFT_FILL * open * mix(0.40, 1.0, v_ao)) * mix(CLOSED_LIGHT, 1.0, v_open);
                vec3 dark = vec3(v_shade * 0.20);
                return mix(dark, lit, inShaft);
            }

            // Blocks of the view ray from the camera to this point that pass through the shaft below y = 0.
            float throughShaft(vec3 cam) {
                float inside = 0.0;
                for (int i = 0; i < GLOW_SAMPLES; i++) {
                    vec3 p = cam + v_rel * ((float(i) + 0.5) / float(GLOW_SAMPLES));
                    float edge = shaftRadius(p.y);
                    inside += (1.0 - smoothstep(0.8 * edge, edge, length(p.xz))) * smoothstep(0.0, -200.0, p.y);
                }
                return inside / float(GLOW_SAMPLES) * v_dist;
            }

            void main() {
                vec3 voxel = floor(v_local - v_normal * 0.5) + u_chunkOrigin;
                float grain = 0.92 + 0.16 * hash(voxel);
                // Broad patches of lighter and darker ground, so big areas of one block aren't flat.
                vec2 xz = (floor(v_local.xz - v_normal.xz * 0.5) + u_chunkOrigin.xz) * u_scale;
                grain *= 0.80 + 0.30 * vnoise(xz / 41.0) + 0.10 * vnoise(xz / 11.0);
                vec3 world = (v_local + u_chunkOrigin) * u_scale;
                float worldY = world.y;
                float sun = smoothstep(SUN_GONE_Y, SUN_FULL_Y, worldY);
                vec3 light = sun < 1.0 ? shaftLight(world) : vec3(0.0);
                if (sun > 0.0) {
                    float ndl = max(dot(v_normal, u_sunDir), 0.0);
                    vec3 ambient = mix(u_groundAmbient, u_skyAmbient, v_normal.y * 0.5 + 0.5);
                    vec3 lit = (ambient * mix(0.45, 1.0, v_ao) + u_sunColor * ndl * mix(0.65, 1.0, v_ao))
                            * mix(CLOSED_LIGHT, 1.0, v_open);
                    light = mix(light, lit, sun);
                }
                // ...and patches that lean warmer (drier grass, redder rock).
                vec3 albedo = mix(v_color.rgb, v_color.rgb * vec3(1.10, 1.0, 0.72), vnoise(xz / 97.0 + 17.0));
                float alpha = v_color.a;
                if (v_material == FALLING_WATER) {
                    // Streaks running down the sheet, thick and thin, faster in the middle.
                    float across = abs(v_normal.x) > 0.5 ? world.z : world.x;
                    float streak = 0.6 * vnoise(vec2(across * 1.1, (world.y + u_time * 16.0) * 0.08))
                            + 0.4 * vnoise(vec2(across * 2.9, (world.y + u_time * 26.0) * 0.30));
                    albedo = v_color.rgb;
                    grain = 0.78 + 0.55 * streak;
                    alpha = mix(0.40, 0.92, streak);
                } else if (v_material == WATER) {
                    // A slow ripple on still water.
                    float ripple = vnoise(world.xz * 0.45 + u_time * vec2(0.35, 0.22))
                            + vnoise(world.xz * 0.9 - u_time * vec2(0.27, 0.41));
                    albedo = v_color.rgb;
                    grain = 0.86 + 0.14 * ripple;
                }
                vec3 color = albedo * grain * light * u_light;
                float haze = 1.0 - exp(-v_dist * u_fogDensity);
                float fog = max(haze, smoothstep(u_fadeStart, u_fadeEnd, v_dist));
                color = mix(color, u_fogColor, fog);
                float glow = GLOW_MAX * (1.0 - exp(-max(throughShaft(world - v_rel) - GLOW_CLEAR, 0.0) / GLOW_DEPTH));
                color = mix(color, u_glowColor, glow);
                float dy = v_rel.y;
                // The field fills the abyss: no veil between points that are both above y = 0.
                float inAbyss = smoothstep(0.0, -150.0, min(worldY, worldY - dy));
                float veil = inAbyss * (1.0 - exp(-max(abs(dy) - VEIL_CLEAR, 0.0) / VEIL_DEPTH));
                color = mix(color, dy > 0.0 ? u_veilUp : u_veilDown, veil);
                fragColor = vec4(color, alpha);
            }
            """).formatted(SUN_FULL_Y, SUN_GONE_Y, VEIL_CLEAR, VEIL_DEPTH, SHAFT_TABLE, SHAFT_STEP,
                    GLOW_SAMPLES, GLOW_DEPTH, GLOW_MAX, GLOW_CLEAR, CLOSED_LIGHT,
                    Float.toString(ShaftLight.FADE_BASE), Float.toString(ShaftLight.FADE_SLOPE),
                    VoxelType.WATER.ordinal(), VoxelType.FALLING_WATER.ordinal());

    private WorldShaders() {
    }
}
