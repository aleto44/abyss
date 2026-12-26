package com.example.abyss.render;

import com.badlogic.gdx.graphics.Color;
import com.example.abyss.world.voxel.VoxelType;

import static org.lwjgl.opengl.GL33.*;

/**
 * The uniforms of {@link WorldShaders#COMMON} in one program: materials, haze, light, shaft,
 * veil, glow and shadows. Terrain and plants share them.
 */
final class WorldUniforms {

    /** Texture unit the shadow map is bound to while the world is drawn. */
    static final int SHADOW_UNIT = 3;
    static final int ISLES_UNIT = 9;

    private static final float[] MATERIAL_COLORS = new float[WorldShaders.MATERIALS * 4];
    private static final float[] SHAFT_RADII = Atmosphere.shaftRadii();

    static {
        for (int id = 0; id < VoxelType.count(); id++) {
            Color c = VoxelType.byId(id).getBaseColor();
            MATERIAL_COLORS[id * 4] = c.r;
            MATERIAL_COLORS[id * 4 + 1] = c.g;
            MATERIAL_COLORS[id * 4 + 2] = c.b;
            MATERIAL_COLORS[id * 4 + 3] = c.a;
        }
    }

    private final int materials;
    private final int time;
    private final int fogColor;
    private final int fogDensity;
    private final int underwater;
    private final int fadeStart;
    private final int fadeEnd;
    private final int light;
    private final int sunDir;
    private final int sunColor;
    private final int skyAmbient;
    private final int daylight;
    private final int night;
    private final int dark;
    private final int groundAmbient;
    private final int shaftRadius;
    private final int shaftColor;
    private final int veilUp;
    private final int veilDown;
    private final int glowColor;
    private final int shadow;
    private final int shadowMat;
    private final int shadowRadius;
    private final int shadowKind;
    private final int shadowCascades;
    private final LampTextures.Uniforms lamps;
    private final int islesLight;
    private final int islesEye;
    private final int islesOn;
    private final int breath;
    /** How hard the breath blows at so many heights of the Throat, from its lower end to its upper. */
    private final float[] flows = new float[WorldShaders.BREATHS];

    WorldUniforms(GlShader shader) {
        materials = shader.uniform("u_materials");
        time = shader.uniform("u_time");
        fogColor = shader.uniform("u_fogColor");
        fogDensity = shader.uniform("u_fogDensity");
        underwater = shader.uniform("u_underwater");
        fadeStart = shader.uniform("u_fadeStart");
        fadeEnd = shader.uniform("u_fadeEnd");
        light = shader.uniform("u_light");
        sunDir = shader.uniform("u_sunDir");
        sunColor = shader.uniform("u_sunColor");
        daylight = shader.uniform("u_daylight");
        night = shader.uniform("u_night");
        dark = shader.uniform("u_dark");
        skyAmbient = shader.uniform("u_skyAmbient");
        groundAmbient = shader.uniform("u_groundAmbient");
        shaftRadius = shader.uniform("u_shaftRadius");
        shaftColor = shader.uniform("u_shaftColor");
        veilUp = shader.uniform("u_veilUp");
        veilDown = shader.uniform("u_veilDown");
        glowColor = shader.uniform("u_glowColor");
        shadow = shader.uniform("u_shadow");
        shadowMat = shader.uniform("u_shadowMat");
        shadowRadius = shader.uniform("u_shadowRadius");
        shadowKind = shader.uniform("u_shadowKind");
        shadowCascades = shader.uniform("u_shadowCascades");
        lamps = new LampTextures.Uniforms(shader);
        islesLight = shader.uniform("u_islesLight");
        islesEye = shader.uniform("u_islesEye");
        islesOn = shader.uniform("u_islesOn");
        breath = shader.uniform("u_breath");
    }

    /**
     * Sets them all for the program in use and binds the shadow map. {@code shadows} null, or
     * {@code shadowsDrawn} false, draws without shadows.
     */
    void set(Atmosphere atmosphere, float seconds, ShadowMap shadows, boolean shadowsDrawn) {
        glUniform4fv(materials, MATERIAL_COLORS);
        glUniform1f(time, seconds);
        for (int i = 0; i < flows.length; i++) {
            flows[i] = com.example.abyss.world.air.Breath.flow(seconds, i / (flows.length - 1f));
        }
        glUniform1fv(breath, flows);
        glUniform3f(fogColor, atmosphere.fogColor.r, atmosphere.fogColor.g, atmosphere.fogColor.b);
        glUniform1f(fogDensity, atmosphere.fogDensity);
        glUniform1i(underwater, atmosphere.underwater ? 1 : 0);
        glUniform1f(fadeStart, atmosphere.fadeStart);
        glUniform1f(fadeEnd, atmosphere.fadeEnd);
        glUniform1f(light, atmosphere.light);
        lamps.set(atmosphere.lamps, seconds);
        Heavens h = atmosphere.heavens;
        float[] sd = h.key, sc = h.keyColor, sa = h.skyAmbient, ga = h.groundAmbient, dl = atmosphere.daylight;
        glUniform3f(daylight, dl[0], dl[1], dl[2]);
        glUniform1f(night, h.night);
        glUniform4fv(dark, atmosphere.dark);
        glUniform3f(sunDir, sd[0], sd[1], sd[2]);
        glUniform3f(sunColor, sc[0], sc[1], sc[2]);
        glUniform3f(skyAmbient, sa[0], sa[1], sa[2]);
        glUniform3f(groundAmbient, ga[0], ga[1], ga[2]);
        glUniform1fv(shaftRadius, SHAFT_RADII);
        float[] shc = Atmosphere.SHAFT_COLOR;
        glUniform3f(shaftColor, shc[0], shc[1], shc[2]);
        glUniform3f(veilUp, atmosphere.veilUp.r, atmosphere.veilUp.g, atmosphere.veilUp.b);
        glUniform3f(veilDown, atmosphere.veilDown.r, atmosphere.veilDown.g, atmosphere.veilDown.b);
        glUniform3f(glowColor, atmosphere.glowColor.r, atmosphere.glowColor.g, atmosphere.glowColor.b);
        glUniform1i(shadow, SHADOW_UNIT);
        glUniform1fv(shadowRadius, ShadowMap.RADIUS);
        glUniform1i(islesLight, ISLES_UNIT);
        glUniform1i(islesOn, shadows != null && shadowsDrawn && shadows.bindIsles(ISLES_UNIT) ? 1 : 0);
        if (shadows != null) {
            float[] eye = shadows.eye();
            glUniform3f(islesEye, eye[0], eye[1], eye[2]);
        }
        int kind = -1;
        glUniform1i(shadowCascades, shadows != null ? shadows.cascades() : 0);
        if (shadows != null) {
            shadows.bind(SHADOW_UNIT);
            glUniformMatrix4fv(shadowMat, false, shadows.matrices());
            if (shadowsDrawn) {
                kind = shadows.light();
            }
        }
        glUniform3f(shadowKind, kind == ShadowMap.SUN ? 1f : 0f, kind == ShadowMap.SHAFT ? 1f : 0f,
                kind == ShadowMap.DECK ? 1f : 0f);
    }
}
