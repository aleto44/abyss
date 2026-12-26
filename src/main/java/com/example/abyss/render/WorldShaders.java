package com.example.abyss.render;

import com.example.abyss.world.air.Wind;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import com.example.abyss.world.gen.ShaftLight;
import com.example.abyss.world.gen.gardens.IslandShade;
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
 * <b>Light</b> near the surface: sunlight, or at night the moon's, from {@code Heavens.key} plus sky and ground light,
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
            case DIRT, MUD -> P_DIRT;
            case SAND, SALT, PLASTER, CANVAS, CLOTH, MARBLE -> P_SAND;
            case WOOD, BARK, DEADWOOD, ROTWOOD, PLANK, TIMBER, THATCH, WICKER, LASHING -> P_WOOD;
            case LEAVES, VINE, MOSS, CROP -> P_LEAVES;
            case SANDSTONE, OCHRE, WINDSTONE, SHALE, SHELL, TILE, SLATE -> P_STRATA;
            case RUBBLE, COBBLE -> P_COBBLE;
            case MUSHROOM, FUNGUS, CORAL, STEM, CAP, GOLD, IRON, FLESH, BRUISE -> P_SOFT;
            case CRYSTAL -> P_CRYSTAL;
            default -> P_PLAIN;
        };
    }

    /** GLSL telling the blocks that are solid but drawn see-through (vines, crystal, silk) from the rest. */
    private static String solidSeeThrough() {
        StringBuilder test = new StringBuilder("bool isSolidSeeThrough(int m) {\n    return false");
        for (int id = 0; id < VoxelType.count(); id++) {
            if (VoxelType.isSolid(id) && !VoxelType.isOpaque(id)) {
                test.append(" || m == ").append(id);
            }
        }
        return test.append(";\n}\n").toString();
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

    /** At how many heights of the Throat the breath is given to the shader. */
    static final int BREATHS = 25;

    /** How far the breath bellies a net: {@code Wind.belly}, with a shiver in it. */
    private static final String BELLY = """
            uniform float u_time;
            uniform float u_breath[%d];
            float belly(vec3 rel) {
                vec3 w = rel + u_camera;
                float up = (w.y - (%s)) / %s;
                if (up <= 0.0 || up >= 1.0) {
                    return 0.0;
                }
                float at = up * %s;
                int i = int(at);
                float blows = mix(u_breath[i], u_breath[i + 1], at - float(i));
                float r2 = dot(w.xz, w.xz);
                float shiver = 0.05 * sin(u_time * 9.0 + 0.21 * w.x + 0.13 * w.z) + 0.03 * sin(u_time * 14.3 - 0.17 * w.x + 0.29 * w.z);
                return %s * blows * (1.0 + shiver) * max(0.0, 1.0 - r2 / %s) * smoothstep(%s, %s, length(rel));
            }
            """.formatted(BREATHS, (float) ThroatGenerator.BOTTOM, (float) (ThroatGenerator.TOP - ThroatGenerator.BOTTOM), BREATHS - 1 - 0.001f, Wind.BELLY, Wind.FAST * Wind.FAST,
            Wind.STILL, Wind.MOVES);

    static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec4 a_pos;
            layout(location = 1) in vec4 a_data;

            uniform mat4 u_viewProj;
            uniform vec3 u_camera;
            // 0 for terrain, whose meshes lie in a pool (MeshPool) and are all drawn so many times as big; 1 for models (Movers).
            uniform int u_model;
            uniform float u_scale;
            """ + MeshPool.GLSL + Movers.GLSL + """
            uniform vec4 u_materials[64];
            """ + BELLY + """

            centroid out vec4 v_color;
            flat out int v_material;
            centroid out float v_ao;
            centroid out float v_open;
            centroid out vec3 v_local;
            // Flat: interpolated, it came out a hair off 1 at some pixels, and the texel hash made
            // another colour of that.
            flat out vec3 v_normal;
            centroid out float v_dist;
            centroid out vec3 v_rel;
            centroid out float v_belly;
            flat out vec3 v_origin;
            flat out float v_scale;
            flat out int v_turn;

            const vec3 NORMALS[6] = vec3[](
                vec3(1, 0, 0), vec3(-1, 0, 0), vec3(0, 1, 0),
                vec3(0, -1, 0), vec3(0, 0, 1), vec3(0, 0, -1));

            void main() {
                int face = int(a_pos.w);
                // A sloping water surface's corner sits off the block grid by whole quarters.
                float lift = a_data.w >= 128.0 ? a_data.w - 256.0 : a_data.w;
                vec3 pos = vec3(a_pos.x, a_pos.y + 0.25 * lift, a_pos.z);
                vec3 rel;
                v_belly = 0.0;
                if (u_model == 1) {
                    rel = moved(pos, 0.0);
                    v_origin = vec3(0.0);
                    v_scale = i_mesh.w;
                    v_turn = int(i_who.x) * 3;
                } else {
                    vec4 place = placeOf(u_scale, v_origin);
                    rel = pos * place.w + place.xyz;
                    v_scale = place.w;
                    v_turn = 0;
                    if (int(a_data.x) == """ + VoxelType.SILK.ordinal() + """
            ) {
                        v_belly = belly(rel);
                        rel.y += v_belly;
                    }
                }
                gl_Position = u_viewProj * vec4(rel, 1.0);
                v_material = int(a_data.x);
                v_color = u_materials[v_material];
                v_ao = a_data.y / 3.0;
                v_open = 1.0 - a_data.z / 252.0;
                v_normal = NORMALS[face];
                v_local = pos;
                v_dist = length(rel);
                v_rel = rel;
            }
            """;

    /**
     * What water between the camera and a point does to its colour, with the camera under water:
     * takes the red first, then hides it, all of it by four times the visibility. The water's own
     * colour goes by the direction looked in only, brighter up and darker down, so whatever is far
     * off ends in the same colour as the water beside it and leaves no outline.
     */
    static final String WATER_HAZE = """
            vec3 throughWater(vec3 color, vec3 waterColor, float density, vec3 rel, float dist) {
                // On a surface seen from its very edge, dist can come out below 0: unchecked, the red would then grow without end.
                dist = max(dist, 0.0);
                float up = clamp(rel.y / max(dist, 1e-3), -1.0, 1.0);
                vec3 water = waterColor * (up > 0.0 ? 1.0 + 1.1 * up * up : 1.0 - 0.65 * smoothstep(0.0, 1.0, -up));
                float d = dist * density;
                float haze = max(1.0 - exp(-d), smoothstep(2.0, 4.0, d));
                return mix(color * exp(-d * vec3(1.2, 0.25, 0.15)), water, haze);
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
            const int LAMP = %d;
            const int GLASS = %d;
            const int LAVA = %d;
            const int CORE = %d;
            const int DIRT = %d;
            const int FUNGUS = %d;
            const int STEM = %d;
            const int CAP = %d;
            const int CLOUD = %d;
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
            uniform int u_underwater;
            uniform float u_fadeStart;
            uniform float u_fadeEnd;
            uniform float u_light;
            uniform vec3 u_sunDir;
            uniform vec3 u_sunColor;
            uniform vec3 u_skyAmbient;
            // The light of the sky at this hour, against that of the afternoon the colours were made for; and how much night it is.
            uniform vec3 u_daylight;
            uniform float u_night;
            // A lantern that gives off dark: where, and how far it goes.
            uniform vec4 u_dark;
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
            // The floating islands' shade (IslandShade), and where the camera is.
            uniform sampler3D u_islesLight;
            uniform vec3 u_islesEye;
            uniform int u_islesOn;
            const vec3 ISLES_FROM = vec3(%d.0, %d.0, %d.0);
            const vec3 ISLES_SIZE = vec3(%d.0, %d.0, %d.0);

            """ + WATER_HAZE + LampTextures.GLSL + "#ifdef PEEL\n" + GlassRock.GLSL + "#endif\n" + """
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
                lit *= mix(1.0, 0.10, smoothstep(-6550.0, -6950.0, world.y));
                return lit * mix(CLOSED_LIGHT, 1.0, open);
            }

            // How much of a point's light is the deck's: under it, over the Cloud Floor and its gorges, off the axis.
            float underDeck(vec3 world) {
                return (1.0 - smoothstep(-4415.0, -4385.0, world.y)) * smoothstep(-7250.0, -7150.0, world.y)
                        * smoothstep(260.0, 320.0, length(world.xz));
            }

            // How far a point is in the dark of a Dark Lantern: 1 well inside, 0 outside. Its edge is ragged, a texel at a time.
            float inDark(vec3 world) {
                vec3 at = floor(world * 8.0);
                float far = distance(at / 8.0, u_dark.xyz) + 0.35 * sin(dot(at, vec3(1.7, 2.3, 1.1)));
                return u_dark.w > 0.0 ? 1.0 - smoothstep(0.80 * u_dark.w, u_dark.w, far) : 0.0;
            }

            // The light on a point: the sun near the surface, the shaft's light below, the deck's
            // under the Cloud Floor. shadow holds how much of each one's key light gets there
            // (x sun, y shaft, z deck).
            vec3 lightAt(vec3 world, vec3 n, float ao, float open, vec3 shadow) {
                float sun = smoothstep(SUN_GONE_Y, SUN_FULL_Y, world.y);
                vec3 light = sun < 1.0 ? shaftLight(world, n, ao, open, shadow.y) * u_daylight : vec3(0.0);
                if (sun > 0.0) {
                    float ndl = max(dot(n, u_sunDir), 0.0) * shadow.x;
                    vec3 ambient = mix(u_groundAmbient, u_skyAmbient, n.y * 0.5 + 0.5);
                    vec3 lit = (ambient * mix(0.45, 1.0, ao) + u_sunColor * SUN_STRENGTH * ndl * mix(0.65, 1.0, ao))
                            * mix(CLOSED_LIGHT, 1.0, open);
                    light = mix(light, lit, sun);
                }
                float deck = underDeck(world);
                if (deck > 0.0) {
                    light = mix(light, deckLight(world, n, ao, open, shadow.z) * u_daylight, deck);
                }
                light *= u_light;
                light += lampLight(world, n) * mix(0.5, 1.0, ao) * (1.0 - 0.8 * min(1.0, light.g));
            #ifdef PEEL
                light = max(light, glassLight(world, n) * mix(0.5, 1.0, ao));
            #endif
                if (u_dark.w > 0.0) {
                    // In it there is dusk, however bright or dark it is outside: a little of what light there was, and a dim blue of its own.
                    vec3 dusk = 0.10 * light + vec3(0.165, 0.200, 0.265) * (0.60 + 0.40 * n.y) * mix(0.45, 1.0, ao);
                    light = mix(light, dusk, inDark(world));
                }
                return light;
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

            // How much of the shaft's light the islands overhead leave, as far off as they can be seen.
            float islesLight(vec3 rel, vec3 n) {
                vec3 p = (u_islesEye + rel + n * 2.0 - ISLES_FROM) / ISLES_SIZE;
                if (u_islesOn == 0 || any(lessThan(p, vec3(0.0))) || any(greaterThan(p, vec3(1.0)))) {
                    return 1.0;
                }
                return texture(u_islesLight, p.xzy).r;
            }

            // shadowAt for the light the map is made for, 1 for the others (as lightAt takes it), and the islands' shade.
            vec3 shadowsAt(vec3 rel, vec3 n, float dist) {
                vec3 lit = vec3(1.0);
                if (dot(u_shadowKind, vec3(1.0)) > 0.0) {
                    lit = mix(lit, vec3(shadowAt(rel, n, dist)), u_shadowKind);
                }
                lit.y = min(lit.y, islesLight(rel, n));
                return lit;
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
            // its colour: haze, the Cloud Floor's mist, the shaft's glow and the veil. Under water it
            // is only the water: glow and veil on top would draw far things back over its haze.
            vec3 throughAir(vec3 color, vec3 world, vec3 rel, float dist) {
                if (u_underwater == 1) {
                    return throughWater(color, u_fogColor, u_fogDensity, rel, dist);
                }
                float haze = 1.0 - exp(-dist * u_fogDensity);
                float fog = max(haze, smoothstep(u_fadeStart, u_fadeEnd, dist));
                color = mix(color, u_fogColor, fog);
                // Mist lying low among the Cloud Floor's rocks and in its gorges, seen from under the deck.
                float midY = world.y - 0.5 * rel.y;
                float camY = world.y - rel.y;
                float mistZone = smoothstep(-6300.0, -6550.0, midY) * smoothstep(-7250.0, -7050.0, midY)
                        * (1.0 - smoothstep(-4415.0, -4385.0, camY));
                color = mix(color, MIST_COLOR * u_daylight, mistZone * (1.0 - exp(-dist / MIST_DISTANCE)));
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
                    VoxelType.LAMP.ordinal(), VoxelType.GLASS.ordinal(), VoxelType.LAVA.ordinal(), VoxelType.CORE.ordinal(), VoxelType.DIRT.ordinal(),
                    VoxelType.FUNGUS.ordinal(), VoxelType.STEM.ordinal(), VoxelType.CAP.ordinal(),
                    VoxelType.CLOUD.ordinal(), TEXELS,
                    ShadowMap.CASCADES, ShadowMap.SIZE,
                    IslandShade.FROM, IslandShade.BOTTOM, IslandShade.FROM,
                    IslandShade.WIDE * IslandShade.CELL, IslandShade.HIGH * IslandShade.CELL, IslandShade.WIDE * IslandShade.CELL,
                    vec(ShadowMap.BREAK_DIR));

    /**
     * The surface patterns. A texel is addressed by integer coordinates in world texels on the
     * face's plane ({@code q}, already offset per block layer so faces at different depths
     * differ). {@code texelHeight} is its height 0..1, which sets both its shade and its bumps.
     */
    static final String PATTERNS = ("""
            const int P_PLAIN = %d, P_ROCK = %d, P_GRASS = %d, P_DIRT = %d, P_SAND = %d, P_WOOD = %d,
                    P_LEAVES = %d, P_STRATA = %d, P_COBBLE = %d, P_SOFT = %d, P_CRYSTAL = %d;
            """.formatted(P_PLAIN, P_ROCK, P_GRASS, P_DIRT, P_SAND, P_WOOD, P_LEAVES, P_STRATA, P_COBBLE,
                    P_SOFT, P_CRYSTAL)) + patternTable() + solidSeeThrough() + """

            // How much of the texel-to-texel noise shows, 0..1: set per pixel before the patterns
            // are asked, falling as a pixel's footprint grows past a texel. Each pixel shows one
            // texel, so noise that changes every texel would flicker as the view turns once a
            // pixel spans more than one.
            float g_fine = 1.0;

            // Per-texel noise 0..1 for texel q: a smooth noise that changes slowly from texel to
            // texel, plus a speckle of mean zero that fades with g_fine. Fading only takes the
            // speckle away and leaves the same smooth noise under it, as a mipmap's coarser level
            // is a blur of the finer one. (Fading from one pattern to an unrelated one changed
            // every texel's colour whenever the angle to a face changed: a tilting log, or the
            // ground as the camera turned, seemed to boil.)
            float texelNoise(vec2 q, float salt) {
                return clamp(vnoise(q / 3.0 + salt) + 0.8 * g_fine * (hash2(q + salt) - 0.5), 0.0, 1.0);
            }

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
                float r = texelNoise(q, 0.0);
                if (kind == P_ROCK) {
                    return 0.35 * vnoise(q / 4.0) + 0.20 * vnoise(q / 9.0 + 3.7) + 0.45 * r;
                } else if (kind == P_GRASS || kind == P_SAND) {
                    return r;
                } else if (kind == P_DIRT) {
                    return 0.35 * vnoise(q / 3.0) + 0.45 * r + 0.20 * g_fine * step(0.93, hash2(q + 5.3));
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
                // Speckles (dry and shaded blades) are single texels: they go with the fine noise.
                float r2 = mix(0.5, hash2(q + 41.3), g_fine);
                if (kind == P_GRASS) {
                    // Blades of different greens, some dry, some in shadow.
                    vec3 c = base * (0.68 + 0.60 * h);
                    // The same texels at any distance, fading out together rather than one by one.
                    float speck = hash2(q + 41.3);
                    c = mix(c, base * vec3(1.25, 1.12, 0.55), step(0.86, speck) * g_fine);
                    c = mix(c, base * 0.62, step(speck, 0.10) * g_fine);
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

            // The shade of one cell of distant grain, for a pattern: the darks and lights its texels have.
            float grainShade(int kind, vec3 cell) {
                float r = hash(cell);
                if (kind == P_LEAVES) {
                    // Clumps, and the dark gaps between them.
                    return r < 0.28 ? 0.48 : 0.86 + 0.46 * (r - 0.28);
                }
                float strength = kind == P_WOOD ? 0.55 : kind == P_GRASS ? 0.42 : kind == P_SAND ? 0.14 : 0.36;
                return 1.0 + strength * (r - 0.5);
            }

            // What takes over where texels get too small to draw: the same light and dark in cells of
            // whole blocks, always a pixel or two across, fixed to the world. Without it a distant
            // surface is one flat colour, and a forest of them looks like a cartoon of one. The cells'
            // size goes by distance only, so turning the view changes nothing; between two sizes the
            // one fades into the other. foot: blocks a pixel spans, to fade it out at grazing angles.
            float distantGrain(int kind, vec3 at, float dist, float foot) {
                float size = max(0.0, log2(max(dist, 1.0) * 0.0026));
                float c = exp2(floor(size));
                // Bark runs up the trunk.
                vec3 p = kind == P_WOOD ? at * vec3(1.0, 0.25, 1.0) : at;
                float shade = mix(grainShade(kind, floor(p / c)), grainShade(kind, floor(p / (2.0 * c)) + 0.5),
                        fract(size));
                return mix(1.0, shade, 1.0 - smoothstep(1.2, 3.5, foot / c));
            }

            // How strongly the slope between texels tilts the normal.
            float bumpOf(int kind) {
                const float BUMP[11] = float[](0.0, 1.1, 0.5, 0.7, 0.3, 0.9, 1.0, 0.9, 1.3, 0.5, 0.6);
                return BUMP[kind];
            }
            """;

    static final String FRAGMENT = COMMON + PATTERNS + """
            centroid in vec4 v_color;
            flat in int v_material;
            centroid in float v_ao;
            centroid in float v_open;
            centroid in vec3 v_local;
            flat in vec3 v_normal;
            centroid in float v_dist;
            centroid in vec3 v_rel;
            centroid in float v_belly;

            // The mesh's corner in the world, in its own units, and how many blocks one of those is.
            flat in vec3 v_origin;
            flat in float v_scale;
            // For a model (u_model 1): where its turn is among the matrices. Its patterns
            // follow it (world below is in its own frame); its light is the world's where it is.
            flat in int v_turn;
            uniform samplerBuffer u_joints;
            uniform int u_model;
            uniform vec3 u_camera;
            // Water's see-through pass (u_seeThrough 1): copies of the scene drawn so far, its
            // colour and depth, to show what is behind the water, bent and tinted, with foam
            // where it is shallow. Off for everything else.
            uniform int u_seeThrough;
            uniform sampler2D u_sceneColor;
            uniform sampler2D u_sceneDepth;
            uniform vec2 u_viewport;
            uniform vec3 u_camForward;
            uniform float u_near;

            out vec4 fragColor;

            // Blocks of water between this pixel's surface and the scene behind it at screen
            // point s (or -1 when the scene there is in front of the water).
            float waterBehind(vec2 s) {
                float d = texture(u_sceneDepth, s).r;
                if (d <= 1e-7) {
                    return 1000.0;
                }
                float ratio = (u_near / d) / max(dot(v_rel, u_camForward), 1e-4);
                return v_dist * (ratio - 1.0);
            }

            // Light patterns on the bed of shallow water: the ripples focus the light into a net
            // of bright lines that wander. Drawn on the bed point below the surface point (world),
            // thick blocks down along the view, in the terrain's texels; strongest in sunlit water
            // a block or two deep, gone by about six.
            float caustics(vec3 world, float thick, vec3 light) {
                vec3 bed = world + (v_rel / v_dist) * thick;
                vec2 q = floor(bed.xz * TEXELS) / TEXELS;
                vec2 warp = vec2(vnoise(q * 0.35 + u_time * vec2(0.11, 0.07)),
                                 vnoise(q * 0.35 - u_time * vec2(0.08, 0.12))) * 2.5;
                float a = vnoise(q * 0.9 + warp + u_time * 0.21);
                float b = vnoise(q * 1.3 - warp.yx - u_time * 0.17);
                float lines = pow(1.0 - abs(a - b), 9.0);
                float strength = smoothstep(0.05, 0.5, thick) * (1.0 - smoothstep(1.5, 6.0, thick));
                float lit = clamp(dot(light, vec3(0.33)), 0.0, 1.5);
                return 1.2 * lines * strength * lit;
            }

            // Water drawn over the scene behind it: that scene, bent by the ripples and tinted
            // the deeper it lies (red goes first), the water's own colour (surface) over it as
            // it gets deep and at grazing angles, and foam in blocky texels where it is shallow.
            // The air in front (what throughAir does) turns a colour c into c * clear + haze.
            vec3 seeThroughWater(vec3 surface, vec3 clear, vec3 haze, vec3 world, vec3 normal, vec3 light, float alpha) {
                vec2 s = gl_FragCoord.xy / u_viewport;
                float thick = max(waterBehind(s), 0.0);
                // Bend: ripples moving across, plus the surface's slope; less far off and in
                // thin water.
                vec2 wob = vec2(vnoise(world.xz * 0.6 + u_time * vec2(0.30, 0.17)),
                                vnoise(world.zx * 0.6 - u_time * vec2(0.21, 0.28))) - 0.5;
                vec2 bend = (wob + normal.xz * 1.5) * 0.35 * min(thick, 3.0) / max(v_dist, 2.0);
                vec2 sb = s + bend;
                float thickBent = waterBehind(sb);
                if (thickBent < 0.0) {
                    // That would show something in front of the water: don't bend here.
                    sb = s;
                } else {
                    thick = thickBent;
                }
                vec3 behind = texture(u_sceneColor, sb).rgb;
                // The scene's copy has the air in it already. That lies in front of the water, which
                // only takes from what is under it: else far streams are dark lines in the haze.
                vec3 bed = max(behind - haze, 0.0) * (1.0 + caustics(world, thick, light));
                vec3 through = bed * exp(-thick * vec3(0.45, 0.16, 0.10)) + min(behind, haze);
                vec3 view = v_rel / v_dist;
                float fresnel = 0.02 + 0.98 * pow(1.0 - max(dot(normal, -view), 0.0), 5.0);
                float body = 1.0 - exp(-thick * 0.45);
                float cover = clamp(mix(0.30, alpha, body) + 0.5 * fresnel, 0.0, 1.0);
                vec3 color = mix(through, surface * clear + haze, cover);
                // Foam along the shore: thick at the edge, breaking up into blocky texels further
                // out, drifting and fizzing slowly.
                float shore = 1.0 - smoothstep(0.0, 0.35, thick);
                vec2 texel = floor(world.xz * TEXELS) / TEXELS;
                float fizz = vnoise(texel * 1.7 + u_time * vec2(0.13, -0.09))
                        + 0.5 * vnoise(texel * 4.1 - u_time * 0.31);
                float foam = step(1.45 - 1.2 * shore, fizz) * smoothstep(0.0, 0.3, shore);
                vec3 foamColor = vec3(0.92, 0.95, 0.97) * light;
                return mix(color, foamColor * clear + haze, foam * 0.9);
            }

            #ifdef FADE
            // Swapping one level of detail for another: x how far along the swap is (0..1), y 1
            // for the mesh coming in, 0 for the one going out. Each pixel has a fixed threshold,
            // so the two show complementary pixels and together cover the surface every frame.
            uniform vec2 u_fade;
            #endif

            void main() {
            #ifdef FADE
                float threshold = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
                if ((threshold < u_fade.x) != (u_fade.y > 0.5)) {
                    discard;
                }
            #endif
            #ifdef PEEL
                if (!behindGlass(v_rel)) {
                    discard;
                }
            #endif
                // See-through blocks are drawn without culling, for water seen from below. The far
                // sides of solid ones (vines) would cover their near sides, lit as facing away: dark from
                // one side of the world, bright from the other. Blended away, not discarded: a
                // discard here would cost every opaque block its early depth test.
                if (!gl_FrontFacing && isSolidSeeThrough(v_material)) {
                    fragColor = vec4(0.0);
                    return;
                }
                vec3 world = (v_local + v_origin) * v_scale;
                vec3 n = v_normal;
                // The face's plane: u and v run along tangent t and bitangent b (v up a wall).
                bool top = abs(n.y) > 0.5;
                vec3 t = abs(n.x) > 0.5 ? vec3(0, 0, 1) : vec3(1, 0, 0);
                vec3 b = top ? vec3(0, 0, 1) : vec3(0, 1, 0);
                vec2 uv = vec2(dot(world, t), dot(world, b)) * TEXELS;
                // Texels a pixel spans along its longer side (the ground at a low angle stretches
                // a pixel's footprint far along one axis). Texel-to-texel noise is gone by 1.5
                // texels (g_fine); what is left changes over about three texels and fades as a
                // footprint grows past that, gone by 24. Both follow the longer side, as a
                // mipmap would, so nothing flickers when the view turns.
                vec2 fw = fwidth(uv);
                float foot = max(max(fw.x, fw.y), 1e-4);
                g_fine = 1.0 - smoothstep(0.6, 1.5, foot);
                float detail = min(1.0, 3.0 / foot) * (1.0 - smoothstep(8.0, 24.0, foot));

                // The block the face belongs to (for a fine block's cube, the block holding it).
                vec3 block = floor(world - n * 0.5 * min(v_scale, 1.0));
                int kind = PATTERN[v_material];
                vec3 albedo = v_color.rgb;
                vec3 normal = n;
                if (detail > 0.0 && kind != P_PLAIN && v_material != CLOUD) {
                    // Faces at different depths along the normal get different texels.
                    // q has to be whole numbers: hash2 gives an unrelated value for one a hair off.
                    vec2 q = floor(uv) + round(dot(block, n)) * vec2(17.0, 31.0);
                    float h = texelHeight(kind, q, !top);
                    float fromTop = TEXELS - 1.0 - floor(fract(world.y - 0.001) * TEXELS);
                    vec3 textured = texelColor(kind, v_color.rgb, q, h, !top, fromTop);
                    albedo = mix(v_color.rgb, textured, detail);
                    float du = texelHeight(kind, q + vec2(1, 0), !top) - texelHeight(kind, q - vec2(1, 0), !top);
                    float dv = texelHeight(kind, q + vec2(0, 1), !top) - texelHeight(kind, q - vec2(0, 1), !top);
                    float k = bumpOf(kind) * detail;
                    normal = normalize(n - k * (du * t + dv * b));
                }

                if (v_material == WATER && n.y > 0.5) {
                    // A surface that slopes (see GreedyMesher) is lit as it lies.
                    vec3 slope = cross(dFdx(world), dFdy(world));
                    if (abs(slope.y) > 1e-6) {
                        normal = normalize(slope * sign(slope.y));
                    }
                }
                if (kind == P_LEAVES) {
                    // Trees of slightly different greens, some yellowing, some in the dark.
                    float hue = vnoise((block.xz + block.y * 0.6) / 7.0);
                    albedo *= mix(vec3(0.80, 0.90, 0.85), vec3(1.16, 1.06, 0.90), hue);
                }
                if (detail < 1.0 && kind != P_PLAIN && v_material != CLOUD) {
                    albedo *= mix(1.0, distantGrain(kind, world - n * 0.5 * min(v_scale, 1.0), v_dist, foot / TEXELS),
                            1.0 - detail);
                }
                float grain = 0.95 + 0.10 * hash(block);
                // Broad patches of lighter and darker ground, so big areas of one block aren't flat.
                vec2 xz = (floor(v_local.xz - v_normal.xz * 0.5) + v_origin.xz) * v_scale;
                grain *= 0.80 + 0.30 * vnoise(xz / 41.0) + 0.10 * vnoise(xz / 11.0);
                vec3 place = world;
                vec3 bumpy = normal;
                vec3 even = v_normal;
                if (u_model == 1) {
                    place = u_camera + v_rel;
                    // Its rows, so turned by it from the right.
                    mat3 turn = mat3(texelFetch(u_joints, v_turn).xyz, texelFetch(u_joints, v_turn + 1).xyz,
                            texelFetch(u_joints, v_turn + 2).xyz);
                    bumpy = normal * turn;
                    even = v_normal * turn;
                }
                vec3 light = lightAt(place, bumpy, v_ao, v_open, shadowsAt(v_rel - vec3(0.0, v_belly, 0.0), even, v_dist)); // a net's shadow stays where it is spun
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
                if (v_material == CLOUD) {
                    // Cloud: white, lit softly through itself. Tops catch the light, the flat
                    // undersides go a cool grey, cavities between puffs (the faces' occlusion)
                    // shade the heap; no grain, no texture. Drawn opaque: see-through, its faces
                    // showed through each other in whatever order they were drawn.
                    float lum = clamp(dot(light, vec3(0.299, 0.587, 0.114)), 0.0, 1.4);
                    float up = 0.5 + 0.5 * n.y;
                    vec3 tint = mix(vec3(0.80, 0.84, 0.90), vec3(1.0, 0.995, 0.98), up);
                    float soft = mix(0.82, 1.0, smoothstep(0.0, 1.0, v_ao));
                    color = tint * soft * (0.78 * u_daylight + 0.32 * lum);
                    alpha = 1.0;
                }
                if (v_material == GLASS && u_model == 0) {
                    // A pane with a light behind it.
                    vec3 behind = lampLight(world - n * 0.6, -n);
                    // However near the lamp: a pane is never a lamp itself.
                    behind /= 1.0 + 0.9 * max(behind.r, max(behind.g, behind.b));
                    color += vec3(0.95, 0.80, 0.55) * behind * (0.75 + 0.35 * grain);
                    alpha = mix(alpha, 0.80, min(1.0, 1.6 * behind.r));
                }
                if (v_material == LAVA || v_material == CORE || v_material == LAMP) {
                    // Hot enough to glow: its own light, whatever falls on it.
                    vec3 glows = albedo * (v_material == CORE ? 1.3 : 1.0) * (0.80 + 0.35 * grain);
                    float burns = v_material == LAMP && u_model == 0 ? lampBurns(world - n * 0.03) : 1.0;
                    // Sooty glass with a wick in it.
                    color = mix(vec3(0.42, 0.36, 0.28) * grain * light, glows, burns);
                }
                if (world.y < -5000.0 && (v_material == FUNGUS || v_material == STEM || v_material == CAP)) {
                    // Foxfire: what grows on dead wood has a light of its own, too faint to be seen by day. False shelves have none.
                    color += vec3(0.10, 0.34, 0.24) * u_night * u_night * (0.45 + 0.75 * grain) * (v_material == CAP ? 1.6 : 0.62);
                }
                // Only a top face seen from above: behind a side face, or the surface seen from below,
                // is often open air, not water.
                if (v_material == WATER && u_seeThrough == 1 && u_model == 0 && n.y > 0.5 && v_rel.y < 0.0) {
                    vec3 haze = throughAir(vec3(0.0), place, v_rel, v_dist);
                    vec3 clear = throughAir(vec3(1.0), place, v_rel, v_dist) - haze;
                    fragColor = vec4(seeThroughWater(color, clear, haze, world, normal, light, alpha), 1.0);
                    return;
                }
                fragColor = vec4(throughAir(color, place, v_rel, v_dist), alpha);
            }
            """;

    /**
     * {@link #FRAGMENT} for meshes in the middle of a swap between levels of detail: it discards
     * the pixels {@code u_fade} leaves to the other mesh. A shader of its own, because a shader
     * that can discard loses the early depth test, which every other draw keeps.
     */
    static final String FRAGMENT_FADE = FRAGMENT.replaceFirst("#version 330 core\n", "#version 330 core\n#define FADE\n");

    private static String vec(float[] v) {
        return v[0] + ", " + v[1] + ", " + v[2];
    }

    private WorldShaders() {
    }
}
