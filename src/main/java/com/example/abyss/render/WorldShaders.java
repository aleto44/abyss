package com.example.abyss.render;

import com.example.abyss.world.gen.ShaftLight;
import com.example.abyss.world.voxel.VoxelType;

/**
 * GLSL for chunk geometry, near and distant. Vertex format is described in
 * {@code ChunkMeshData}; distant terrain uses the same format with {@code u_scale} blocks per
 * voxel. The light and the air ({@link #COMMON}) are shared with the plants ({@code PlantRenderer}).
 * <p>
 * <b>Surfaces.</b> Each face of a block is drawn {@value #TEXELS} texels across with a pattern
 * for its material ({@link #patternOf}): speckled grass with a fringe hanging over the sides,
 * blotchy rock, cobbles, bands in layered stone, grain in wood, clumps in leaves. The pattern is
 * worked out from the world position, so merged quads need nothing extra. Each texel also has a
 * height, and the slope between texels tilts the normal the light sees, so the texels read as
 * tiny bumps of their own. Where a texel gets smaller than a pixel the pattern and its bumps fade
 * to the material's plain colour, so distant terrain doesn't shimmer.
 * <p>
 * <b>Haze</b> is aerial perspective rather than a wall of fog: {@code 1 - exp(-distance * density)},
 * so far terrain fades towards the haze colour but its shape stays readable, plus a fade to
 * the haze colour over the last stretch before the end of distant terrain.
 * <p>
 * <b>Light</b> near the surface: sunlight from {@code Atmosphere.SUN_DIR} plus sky and ground light,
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
 * The key light of each (the sun, the shaft's light, the light breaking through the Cloud Floor's
 * deck) casts shadows when the shadow map is made for it ({@link ShadowMap}).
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
    /** Texels across one block face. */
    static final int TEXELS = 16;

    /** Surface patterns; {@link #patternOf} gives each material one. */
    static final int P_PLAIN = 0, P_ROCK = 1, P_GRASS = 2, P_DIRT = 3, P_SAND = 4, P_WOOD = 5,
            P_LEAVES = 6, P_STRATA = 7, P_COBBLE = 8, P_SOFT = 9, P_CRYSTAL = 10;

    static int patternOf(VoxelType type) {
        return switch (type) {
            case STONE, BASALT, OBSIDIAN -> P_ROCK;
            case GRASS -> P_GRASS;
            case DIRT -> P_DIRT;
            case SAND, SALT -> P_SAND;
            case WOOD, BARK, DEADWOOD, ROTWOOD -> P_WOOD;
            case LEAVES, VINE, MOSS -> P_LEAVES;
            case SANDSTONE, OCHRE, WINDSTONE, SHALE -> P_STRATA;
            case RUBBLE -> P_COBBLE;
            case MUSHROOM, FUNGUS, CORAL, STEM, CAP -> P_SOFT;
            case CRYSTAL -> P_CRYSTAL;
            default -> P_PLAIN;
        };
    }

    private static String patternTable() {
        StringBuilder table = new StringBuilder("const int PATTERN[").append(VoxelType.count()).append("] = int[](");
        for (int id = 0; id < VoxelType.count(); id++) {
            table.append(id == 0 ? "" : ", ").append(patternOf(VoxelType.byId(id)));
        }
        return table.append(");\n").toString();
    }

    /** Size of the material colour table ({@code u_materials}): room for every {@code VoxelType}. */
    static final int MATERIALS = 64;

    static {
        if (VoxelType.count() > MATERIALS) {
            throw new IllegalStateException("u_materials holds " + MATERIALS + " materials");
        }
    }

    static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec4 a_pos;
            layout(location = 1) in vec4 a_data;

            uniform mat4 u_viewProj;
            uniform vec3 u_chunkOffset;
            uniform float u_scale;
            // A model's turn about its pivot (in its own units); identity and zero for terrain.
            uniform mat3 u_rotation;
            uniform vec3 u_pivot;
            uniform vec4 u_materials[64];

            out vec4 v_color;
            flat out int v_material;
            out float v_ao;
            out float v_open;
            out vec3 v_local;
            out vec3 v_normal;
            out float v_dist;
            out vec3 v_rel;

            const vec3 NORMALS[6] = vec3[](
                vec3(1, 0, 0), vec3(-1, 0, 0), vec3(0, 1, 0),
                vec3(0, -1, 0), vec3(0, 0, 1), vec3(0, 0, -1));

            void main() {
                int face = int(a_pos.w);
                vec3 rel = u_rotation * ((a_pos.xyz - u_pivot) * u_scale) + u_chunkOffset;
                gl_Position = u_viewProj * vec4(rel, 1.0);
                v_material = int(a_data.x);
                v_color = u_materials[v_material];
                v_ao = a_data.y / 3.0;
                v_open = 1.0 - a_data.z / 252.0;
                v_normal = NORMALS[face];
                v_local = a_pos.xyz;
                v_dist = length(rel);
                v_rel = rel;
            }
            """;

    /**
     * Constants, uniforms, noise, light and air, for any surface in the world. A shader using it
     * calls {@code lightAt} for the light on a point and {@code throughAir} for what the air between
     * the camera and the point does to its colour.
     */
    static final String COMMON = ("""
            #version 330 core
            const float SUN_FULL_Y = %d.0;
            const float SUN_GONE_Y = %d.0;
            const float VEIL_CLEAR = %d.0;
            const float VEIL_DEPTH = %d.0;
            const int SHAFT_TABLE = %d;
            const float SHAFT_STEP = %d.0;
            const vec3 SHAFT_KEY_DIR = vec3(%s);
            const vec3 SHAFT_FILL = vec3(0.40, 0.45, 0.55);
            const vec3 MIST_COLOR = vec3(0.62, 0.65, 0.68);
            const float MIST_DISTANCE = 1100.0;
            const int GLOW_SAMPLES = %d;
            const float GLOW_DEPTH = %d.0;
            const float GLOW_MAX = %s;
            const float GLOW_CLEAR = %d.0;
            const float CLOSED_LIGHT = %s;
            const float FADE_BASE = %s;
            const float FADE_SLOPE = %s;
            const int WATER = %d;
            const int FALLING_WATER = %d;
            const int LAVA = %d;
            const int CORE = %d;
            const int DIRT = %d;
            const float TEXELS = %d.0;
            // Sunlight on terrain, of the sun's colour: past white on faces turned to it, which the
            // tone curve rolls off, so they stand out from the shade.
            const float SUN_STRENGTH = 1.30;
            const int SHADOW_CASCADES = %d;
            const float SHADOW_SIZE = %d.0;

            uniform float u_time;
            uniform vec4 u_materials[64];
            uniform vec3 u_fogColor;
            uniform float u_fogDensity;
            uniform float u_fadeStart;
            uniform float u_fadeEnd;
            uniform float u_light;
            uniform vec3 u_sunDir;
            uniform vec3 u_sunColor;
            uniform vec3 u_skyAmbient;
            uniform vec3 u_groundAmbient;
            uniform float u_shaftRadius[SHAFT_TABLE];
            uniform vec3 u_shaftColor;
            uniform vec3 u_veilUp;
            uniform vec3 u_veilDown;
            uniform vec3 u_glowColor;
            uniform sampler2DArrayShadow u_shadow;
            uniform mat4 u_shadowMat[SHADOW_CASCADES];
            uniform float u_shadowRadius[SHADOW_CASCADES];
            // Which light the shadow map is for: one of x sun, y shaft, z deck; all 0 for none.
            uniform vec3 u_shadowKind;
            // Cascades in use: all for the sun, the near ones for the shaft's and the deck's light.
            uniform int u_shadowCascades;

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
            vec3 shaftLight(vec3 world, vec3 n, float ao, float open, float shadow) {
                float r = length(world.xz);
                float edge = shaftRadius(world.y);
                float inShaft = 1.0 - smoothstep(edge, edge + FADE_BASE + FADE_SLOPE * edge, r);
                vec2 toAxis = r > 1.0 ? -world.xz / r : vec2(0.0);
                float key = max(dot(n, SHAFT_KEY_DIR), 0.0) * shadow;
                float fill = 0.55 + 0.45 * max(dot(n, vec3(toAxis.x, 0.0, toAxis.y)), 0.0)
                        + 0.25 * max(n.y, 0.0);
                vec3 lit = (u_shaftColor * key * 1.15 * mix(0.55, 1.0, ao)
                        + SHAFT_FILL * fill * mix(0.40, 1.0, ao)) * mix(CLOSED_LIGHT, 1.0, open);
                vec3 a = abs(n);
                float faceShade = a.y >= max(a.x, a.z) ? (n.y > 0.0 ? 1.00 : 0.55) : (a.x >= a.z ? 0.80 : 0.68);
                vec3 dark = vec3(faceShade * mix(0.40, 1.0, ao) * 0.20);
                return mix(dark, lit, inShaft);
            }

            // Under the Cloud Floor's deck the light comes down through the cloud: overcast from
            // above (tops bright, walls less, undersides dark); patches where it breaks through
            // the deck, lit warm from one side, so some rocks stand in light and others in
            // shade; and less of it the deeper a point lies below the land, so gorges fall dark.
            const vec3 BREAK_DIR = vec3(%s);
            vec3 deckLight(vec3 world, vec3 n, float ao, float open, float shadow) {
                float up = n.y * 0.5 + 0.5;
                vec3 overcast = mix(vec3(0.15, 0.17, 0.20), vec3(0.80, 0.82, 0.86), up * up) * mix(0.50, 1.0, ao);
                float breaks = smoothstep(0.50, 0.70,
                        0.75 * vnoise(world.xz / 330.0 + vec2(3.1, 7.7)) + 0.25 * vnoise(world.xz / 90.0));
                float key = max(dot(n, BREAK_DIR), 0.0) * shadow;
                vec3 lit = overcast + vec3(1.05, 0.92, 0.72) * key * (0.15 + 1.15 * breaks) * mix(0.6, 1.0, ao);
                lit *= mix(1.0, 0.10, smoothstep(-4700.0, -5000.0, world.y));
                return lit * mix(CLOSED_LIGHT, 1.0, open);
            }

            // How much of a point's light is the deck's: under it, over the Cloud Floor and its gorges, off the axis.
            float underDeck(vec3 world) {
                return (1.0 - smoothstep(-4215.0, -4185.0, world.y)) * smoothstep(-5090.0, -5010.0, world.y)
                        * smoothstep(150.0, 200.0, length(world.xz));
            }

            // The light on a point: the sun near the surface, the shaft's light below, the deck's
            // under the Cloud Floor. shadow holds how much of each one's key light gets there
            // (x sun, y shaft, z deck).
            vec3 lightAt(vec3 world, vec3 n, float ao, float open, vec3 shadow) {
                float sun = smoothstep(SUN_GONE_Y, SUN_FULL_Y, world.y);
                vec3 light = sun < 1.0 ? shaftLight(world, n, ao, open, shadow.y) : vec3(0.0);
                if (sun > 0.0) {
                    float ndl = max(dot(n, u_sunDir), 0.0) * shadow.x;
                    vec3 ambient = mix(u_groundAmbient, u_skyAmbient, n.y * 0.5 + 0.5);
                    vec3 lit = (ambient * mix(0.45, 1.0, ao) + u_sunColor * SUN_STRENGTH * ndl * mix(0.65, 1.0, ao))
                            * mix(CLOSED_LIGHT, 1.0, open);
                    light = mix(light, lit, sun);
                }
                float deck = underDeck(world);
                if (deck > 0.0) {
                    light = mix(light, deckLight(world, n, ao, open, shadow.z), deck);
                }
                return light * u_light;
            }

            // How much of the key light reaches a point (rel from the camera, face normal n): the
            // first cascade that holds it, four taps a texel and a half apart, each filtered by
            // the hardware, for a soft edge. The point is pushed off its face by a texel and a half
            // so faces don't shadow themselves. The last cascade in use fades out towards its edge;
            // past it there are no shadows.
            float shadowAt(vec3 rel, vec3 n, float dist) {
                const vec2 TAPS[4] = vec2[](vec2(-0.5, -1.5), vec2(1.5, -0.5), vec2(0.5, 1.5), vec2(-1.5, 0.5));
                for (int i = 0; i < u_shadowCascades; i++) {
                    float r = u_shadowRadius[i];
                    if (dist < 0.92 * r) {
                        vec3 p = rel + n * (3.0 * r / SHADOW_SIZE);
                        vec3 s = (u_shadowMat[i] * vec4(p, 1.0)).xyz * 0.5 + 0.5;
                        float sum = 0.0;
                        for (int k = 0; k < 4; k++) {
                            sum += texture(u_shadow, vec4(s.xy + TAPS[k] / SHADOW_SIZE, float(i), s.z));
                        }
                        float lit = sum * 0.25;
                        return i == u_shadowCascades - 1 ? mix(lit, 1.0, smoothstep(0.7 * r, 0.92 * r, dist)) : lit;
                    }
                }
                return 1.0;
            }

            // shadowAt for the light the map is made for, 1 for the others (as lightAt takes it).
            vec3 shadowsAt(vec3 rel, vec3 n, float dist) {
                if (dot(u_shadowKind, vec3(1.0)) == 0.0) {
                    return vec3(1.0);
                }
                return mix(vec3(1.0), vec3(shadowAt(rel, n, dist)), u_shadowKind);
            }

            // Blocks of the view ray from cam to cam + rel that pass through the shaft below y = 0.
            float throughShaft(vec3 cam, vec3 rel, float dist) {
                float inside = 0.0;
                for (int i = 0; i < GLOW_SAMPLES; i++) {
                    vec3 p = cam + rel * ((float(i) + 0.5) / float(GLOW_SAMPLES));
                    float edge = shaftRadius(p.y);
                    inside += (1.0 - smoothstep(0.8 * edge, edge, length(p.xz))) * smoothstep(0.0, -200.0, p.y);
                }
                return inside / float(GLOW_SAMPLES) * dist;
            }

            // What the air between the camera and a point at world (rel from the camera) does to
            // its colour: haze, the Cloud Floor's mist, the shaft's glow and the veil.
            vec3 throughAir(vec3 color, vec3 world, vec3 rel, float dist) {
                float haze = 1.0 - exp(-dist * u_fogDensity);
                float fog = max(haze, smoothstep(u_fadeStart, u_fadeEnd, dist));
                color = mix(color, u_fogColor, fog);
                // Mist lying low among the Cloud Floor's rocks and in its gorges, seen from under the deck.
                float midY = world.y - 0.5 * rel.y;
                float camY = world.y - rel.y;
                float mistZone = smoothstep(-4540.0, -4760.0, midY) * smoothstep(-5150.0, -4950.0, midY)
                        * (1.0 - smoothstep(-4215.0, -4185.0, camY));
                color = mix(color, MIST_COLOR, mistZone * (1.0 - exp(-dist / MIST_DISTANCE)));
                float glow = GLOW_MAX * (1.0 - exp(-max(throughShaft(world - rel, rel, dist) - GLOW_CLEAR, 0.0) / GLOW_DEPTH));
                color = mix(color, u_glowColor, glow);
                float dy = rel.y;
                // The field fills the abyss: no veil between points that are both above y = 0.
                float inAbyss = smoothstep(0.0, -150.0, min(world.y, world.y - dy));
                float veil = inAbyss * (1.0 - exp(-max(abs(dy) - VEIL_CLEAR, 0.0) / VEIL_DEPTH));
                return mix(color, dy > 0.0 ? u_veilUp : u_veilDown, veil);
            }
            """).formatted(SUN_FULL_Y, SUN_GONE_Y, VEIL_CLEAR, VEIL_DEPTH, SHAFT_TABLE, SHAFT_STEP,
                    vec(ShadowMap.SHAFT_KEY_DIR),
                    GLOW_SAMPLES, GLOW_DEPTH, GLOW_MAX, GLOW_CLEAR, CLOSED_LIGHT,
                    Float.toString(ShaftLight.FADE_BASE), Float.toString(ShaftLight.FADE_SLOPE),
                    VoxelType.WATER.ordinal(), VoxelType.FALLING_WATER.ordinal(),
                    VoxelType.LAVA.ordinal(), VoxelType.CORE.ordinal(), VoxelType.DIRT.ordinal(), TEXELS,
                    ShadowMap.CASCADES, ShadowMap.SIZE, vec(ShadowMap.BREAK_DIR));

    /**
     * The surface patterns. A texel is addressed by integer coordinates in world texels on the
     * face's plane ({@code q}, already offset per block layer so faces at different depths
     * differ). {@code texelHeight} is its height 0..1, which sets both its shade and its bumps.
     */
    static final String PATTERNS = ("""
            const int P_PLAIN = %d, P_ROCK = %d, P_GRASS = %d, P_DIRT = %d, P_SAND = %d, P_WOOD = %d,
                    P_LEAVES = %d, P_STRATA = %d, P_COBBLE = %d, P_SOFT = %d, P_CRYSTAL = %d;
            """.formatted(P_PLAIN, P_ROCK, P_GRASS, P_DIRT, P_SAND, P_WOOD, P_LEAVES, P_STRATA, P_COBBLE,
                    P_SOFT, P_CRYSTAL)) + patternTable() + """

            // Cobbles about 5 texels across with mortar between: 1 in a stone's middle, 0 in the mortar.
            float cobble(vec2 q) {
                vec2 cell = floor(q / 5.0);
                float d1 = 9.0, d2 = 9.0;
                for (int j = -1; j <= 1; j++) {
                    for (int i = -1; i <= 1; i++) {
                        vec2 c = cell + vec2(i, j);
                        vec2 p = (c + 0.2 + 0.6 * vec2(hash2(c), hash2(c + 19.7))) * 5.0;
                        float d = length(q + 0.5 - p);
                        if (d < d1) { d2 = d1; d1 = d; } else if (d < d2) { d2 = d; }
                    }
                }
                return smoothstep(0.4, 1.6, d2 - d1) * (0.75 + 0.25 * hash2(floor(q / 5.0) + 7.1));
            }

            // Height 0..1 of texel q for a pattern. side: the face is a wall (v runs up it).
            float texelHeight(int kind, vec2 q, bool side) {
                float r = hash2(q);
                if (kind == P_ROCK) {
                    return 0.35 * vnoise(q / 4.0) + 0.20 * vnoise(q / 9.0 + 3.7) + 0.45 * r;
                } else if (kind == P_GRASS || kind == P_SAND) {
                    return r;
                } else if (kind == P_DIRT) {
                    return 0.35 * vnoise(q / 3.0) + 0.45 * r + 0.20 * step(0.93, hash2(q + 5.3));
                } else if (kind == P_WOOD) {
                    // Grain running up the trunk: long ridges with grooves between.
                    vec2 g = side ? vec2(q.x / 1.6, q.y / 10.0) : q / 3.0;
                    return 0.60 * vnoise(g) + 0.40 * r;
                } else if (kind == P_LEAVES) {
                    return 0.65 * vnoise(q / 2.2) + 0.35 * r;
                } else if (kind == P_STRATA) {
                    // Thin layers lying flat, wavering a little.
                    vec2 s = side ? vec2(q.x / 12.0, q.y / 1.7 + 1.5 * vnoise(q / 14.0)) : q / 4.0;
                    return 0.50 * vnoise(s) + 0.15 * vnoise(q / 3.0) + 0.35 * r;
                } else if (kind == P_COBBLE) {
                    return 0.80 * cobble(q) + 0.20 * r;
                } else if (kind == P_SOFT) {
                    return 0.70 * vnoise(q / 5.0) + 0.30 * r;
                } else if (kind == P_CRYSTAL) {
                    return vnoise(q / 6.0);
                }
                return 0.5;
            }

            // The colour of texel q of a face, from the material's colour and the texel's height.
            // fringe: texels from the top of a grass block's wall, for the grass hanging over it.
            vec3 texelColor(int kind, vec3 base, vec2 q, float h, bool side, float fromTop) {
                float r2 = hash2(q + 41.3);
                if (kind == P_GRASS) {
                    // Blades of different greens, some dry, some in shadow.
                    vec3 c = base * (0.68 + 0.60 * h);
                    c = mix(c, base * vec3(1.25, 1.12, 0.55), step(0.86, r2));
                    c = mix(c, base * 0.62, step(r2, 0.10));
                    if (side) {
                        float hang = 2.0 + floor(3.0 * hash2(vec2(q.x, 3.3)));
                        if (fromTop >= hang) {
                            vec3 dirt = u_materials[DIRT].rgb;
                            c = dirt * (0.65 + 0.65 * h);
                        }
                    }
                    return c;
                } else if (kind == P_LEAVES) {
                    // Clumps of leaves, dark gaps between them.
                    float gap = smoothstep(0.28, 0.40, h);
                    return base * mix(0.40, 0.85 + 0.40 * r2, gap);
                } else if (kind == P_SAND) {
                    return base * (0.90 + 0.18 * h);
                } else if (kind == P_COBBLE) {
                    return base * (0.55 + 0.60 * h);
                } else if (kind == P_WOOD) {
                    return base * (0.60 + 0.70 * h);
                } else if (kind == P_DIRT) {
                    return base * (0.62 + 0.70 * h);
                } else if (kind == P_PLAIN) {
                    return base;
                }
                // Rock, layered stone, fungus, crystal: shade by height, crevices darker.
                return base * (0.62 + 0.70 * h) * mix(0.75, 1.0, smoothstep(0.15, 0.28, h));
            }

            // How strongly the slope between texels tilts the normal.
            float bumpOf(int kind) {
                const float BUMP[11] = float[](0.0, 1.1, 0.5, 0.7, 0.3, 0.9, 1.0, 0.9, 1.3, 0.5, 0.6);
                return BUMP[kind];
            }
            """;

    static final String FRAGMENT = COMMON + PATTERNS + """
            in vec4 v_color;
            flat in int v_material;
            in float v_ao;
            in float v_open;
            in vec3 v_local;
            in vec3 v_normal;
            in float v_dist;
            in vec3 v_rel;

            uniform vec3 u_chunkOrigin;
            uniform float u_scale;
            // For a model (u_model 1): its turn, and the camera's world position. Its patterns
            // follow it (world below is in its own frame); its light is the world's where it is.
            uniform mat3 u_rotation;
            uniform int u_model;
            uniform vec3 u_camera;

            out vec4 fragColor;

            void main() {
                vec3 world = (v_local + u_chunkOrigin) * u_scale;
                vec3 n = v_normal;
                // The face's plane: u and v run along tangent t and bitangent b (v up a wall).
                bool top = abs(n.y) > 0.5;
                vec3 t = abs(n.x) > 0.5 ? vec3(0, 0, 1) : vec3(1, 0, 0);
                vec3 b = top ? vec3(0, 0, 1) : vec3(0, 1, 0);
                vec2 uv = vec2(dot(world, t), dot(world, b)) * TEXELS;
                // Texels a pixel covers: past one, the pattern's contrast falls as an average of that
                // many texels would (1 / sqrt), so far and low-angle faces keep some texture without
                // much shimmer; past 64 it is gone.
                vec2 fw = fwidth(uv);
                float covered = fw.x * fw.y;
                float detail = min(1.0, 1.2 / sqrt(max(covered, 1e-4))) * (1.0 - smoothstep(32.0, 64.0, covered));

                // The block the face belongs to (for a fine block's cube, the block holding it).
                vec3 block = floor(world - n * 0.5 * min(u_scale, 1.0));
                int kind = PATTERN[v_material];
                vec3 albedo = v_color.rgb;
                vec3 normal = n;
                if (detail > 0.0 && kind != P_PLAIN) {
                    // Faces at different depths along the normal get different texels.
                    vec2 q = floor(uv) + dot(block, n) * vec2(17.0, 31.0);
                    float h = texelHeight(kind, q, !top);
                    float fromTop = TEXELS - 1.0 - floor(fract(world.y - 0.001) * TEXELS);
                    vec3 textured = texelColor(kind, v_color.rgb, q, h, !top, fromTop);
                    albedo = mix(v_color.rgb, textured, detail);
                    float du = texelHeight(kind, q + vec2(1, 0), !top) - texelHeight(kind, q - vec2(1, 0), !top);
                    float dv = texelHeight(kind, q + vec2(0, 1), !top) - texelHeight(kind, q - vec2(0, 1), !top);
                    float k = bumpOf(kind) * detail;
                    normal = normalize(n - k * (du * t + dv * b));
                }

                float grain = 0.95 + 0.10 * hash(block);
                // Broad patches of lighter and darker ground, so big areas of one block aren't flat.
                vec2 xz = (floor(v_local.xz - v_normal.xz * 0.5) + u_chunkOrigin.xz) * u_scale;
                grain *= 0.80 + 0.30 * vnoise(xz / 41.0) + 0.10 * vnoise(xz / 11.0);
                vec3 place = u_model == 1 ? u_camera + v_rel : world;
                vec3 light = lightAt(place, u_rotation * normal, v_ao, v_open,
                        shadowsAt(v_rel, u_rotation * v_normal, v_dist));
                // ...and patches that lean warmer (drier grass, redder rock).
                albedo = mix(albedo, albedo * vec3(1.10, 1.0, 0.72), vnoise(xz / 97.0 + 17.0));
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
                vec3 color = albedo * grain * light;
                if (v_material == LAVA || v_material == CORE) {
                    // Hot enough to glow: its own light, whatever falls on it.
                    color = albedo * (v_material == CORE ? 1.3 : 1.0) * (0.80 + 0.35 * grain);
                }
                fragColor = vec4(throughAir(color, place, v_rel, v_dist), alpha);
            }
            """;

    private static String vec(float[] v) {
        return v[0] + ", " + v[1] + ", " + v[2];
    }

    private WorldShaders() {
    }
}
