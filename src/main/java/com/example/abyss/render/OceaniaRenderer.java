package com.example.abyss.render;

import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.water.OceaniaSea;
import com.example.abyss.world.water.Wash;
import org.lwjgl.BufferUtils;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

import static org.lwjgl.opengl.GL33.*;

/**
 * Oceania's sea surface, moving: the surface {@link OceaniaSea} describes, drawn as a grid of
 * rings round the camera (close together near it, wide apart far off) whose points the vertex
 * shader lifts by the waves, the tide and the whirlpool's funnel. The sea's top blocks are
 * {@code SEA}, which has no faces, so this is the only surface there is.
 * <p>
 * Per pixel:
 * <ul>
 *   <li>The slope of the waves, plus ripples carried along by the currents (two copies of the
 *       ripples, each dragged along by the current for a while and then reset, faded across so
 *       the reset doesn't show), bends the surface.</li>
 *   <li>Depth: from the scene's depth copy, how far the bed or shore lies below; shallow water
 *       is clear and green, deep water dark; foam laps the shore.</li>
 *   <li>Foam streaks drawn out along the current, in the terrain's texels, gathering into the
 *       whirlpool's spiral; white caps on wave crests when the wind is up.</li>
 *   <li>Where the Old One swims, the water it takes along ({@link Wash}): ripples and strings of
 *       foam go with it.</li>
 *   <li>Light, shadows and air as the terrain's ({@link WorldShaders#COMMON}); from below it is
 *       a bright, murky ceiling.</li>
 * </ul>
 */
final class OceaniaRenderer {

    /** Rings of the grid: the first's radius, the growth from one to the next, how many, and points round each. */
    private static final float FIRST_RING = 0.6f;
    private static final float GROWTH = 1.045f;
    private static final int RINGS = 215;
    private static final int SEGMENTS = 192;
    /** Drawn only with the camera between these heights. */
    private static final float SHOW_TOP = Layer.OCEANIA.getYStart() + 200f;
    private static final float SHOW_BOTTOM = DomeGenerator.BOTTOM - 2500f;
    private static final int DEPTH_UNIT = 6;
    private static final int WASH_UNIT = 7;
    /** How far off the water the Old One stirs is still drawn stirred. */
    private static final double WASH_SEEN = 1800;

    private static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec2 a_polar; // ring radius, angle

            uniform mat4 u_viewProj;
            uniform vec3 u_camera;
            uniform float u_time;
            uniform float u_seaStrength;
            uniform float u_tide;
            uniform float u_warning;

            centroid out vec3 v_rel;
            centroid out vec3 v_world;
            centroid out vec2 v_slope;
            centroid out float v_dist;
            centroid out float v_crest;

            """ + OceaniaSea.GLSL + """

            void main() {
                vec2 p = u_camera.xz + a_polar.x * vec2(cos(a_polar.y), sin(a_polar.y));
                // Waves shorter than a few grid spacings can't be shown by the grid here.
                float spacing = max(a_polar.x * 0.045, 0.3);
                vec2 slope;
                vec3 d = seaWave(p, 3.0 * spacing, slope);
                vec3 world = vec3(p.x + d.x, SEA_LEVEL + d.y, p.y + d.z);
                v_world = world;
                v_rel = world - u_camera;
                v_slope = slope;
                v_dist = length(v_rel);
                v_crest = d.y - u_tide + seaFunnel(length(p));
                gl_Position = u_viewProj * vec4(v_rel, 1.0);
            }
            """;

    private static final String FRAGMENT = WorldShaders.COMMON + """
            centroid in vec3 v_rel;
            centroid in vec3 v_world;
            centroid in vec2 v_slope;
            centroid in float v_dist;
            centroid in float v_crest;

            uniform float u_seaStrength;
            uniform float u_tide;
            uniform float u_warning;
            uniform sampler2D u_depth;
            uniform int u_hasDepth;
            uniform vec2 u_viewport;
            uniform vec3 u_camForward;
            uniform float u_near;
            out vec4 fragColor;

            """ + OceaniaSea.GLSL + """

            """ + Wash.GLSL + """

            const vec3 SHALLOW = vec3(0.22, 0.56, 0.54);
            const vec3 DEEP = vec3(0.05, 0.19, 0.31);
            const float FLOW_CYCLE = 8.0;

            // Ripples dragged along by the current: two copies half a cycle apart, each reset in
            // turn while the other shows. Returns their slope.
            vec2 ripples(vec2 p, vec2 current, float far) {
                float fade = 1.0 - smoothstep(60.0, 220.0, far);
                if (fade <= 0.0) {
                    return vec2(0.0);
                }
                vec2 s = vec2(0.0);
                for (int i = 0; i < 2; i++) {
                    float phase = fract(u_time / FLOW_CYCLE + 0.5 * float(i));
                    float weight = 1.0 - abs(2.0 * phase - 1.0);
                    vec2 q = p - current * phase * FLOW_CYCLE + float(i) * 37.0;
                    float e = 0.35;
                    float h0 = vnoise(q * 0.55);
                    float hx = vnoise((q + vec2(e, 0.0)) * 0.55);
                    float hz = vnoise((q + vec2(0.0, e)) * 0.55);
                    float g0 = vnoise(q * 1.4 + 11.0);
                    float gx = vnoise((q + vec2(e, 0.0)) * 1.4 + 11.0);
                    float gz = vnoise((q + vec2(0.0, e)) * 1.4 + 11.0);
                    s += weight * (vec2(hx - h0, hz - h0) * 0.5 + vec2(gx - g0, gz - g0) * 0.25) / e;
                }
                return s * fade * (0.5 + 0.5 * u_seaStrength);
            }

            void main() {
                vec2 p = v_world.xz;
                float r = length(p);
                if (r < SEA_DRAIN - 1.0) {
                    discard;
                }
                vec3 view = v_rel / v_dist;
                vec2 current = seaCurrent(p);
                // What the Old One takes along: smoother where it has stirred it.
                vec2 on;
                vec4 stirred;
                vec2 drags = wash(p, on, stirred);
                current = mix(current, seaCarries(p), clamp(stirred.x, 0.0, 1.0)) + drags;
                vec2 slope = v_slope + ripples(p, current, v_dist) * (1.0 - 0.6 * stirred.w);
                vec3 n = normalize(vec3(-slope.x, 1.0, -slope.y));

                if (v_rel.y > 0.0) {
                    // From below: a bright, murky ceiling.
                    vec3 under = mix(DEEP * 2.2, SHALLOW * 1.4, pow(max(-view.y, 0.0), 2.0));
                    vec3 lit = under * lightAt(v_world, -n, 1.0, 1.0, vec3(1.0));
                    fragColor = vec4(throughAir(lit, v_world, v_rel, v_dist), 0.93);
                    return;
                }

                // How far below the surface the scene behind each pixel is.
                float floorDepth = 1000.0;
                float thickness = 1000.0;
                if (u_hasDepth == 1) {
                    float d = texture(u_depth, gl_FragCoord.xy / u_viewport).r;
                    if (d > 1e-7) {
                        float ratio = (u_near / d) / max(dot(v_rel, u_camForward), 1e-4);
                        thickness = max(v_dist * (ratio - 1.0), 0.0);
                        floorDepth = max(-(v_rel.y * ratio) + v_rel.y, 0.0);
                    }
                }

                vec3 light = lightAt(v_world, n, 1.0, 1.0, shadowsAt(v_rel, n, v_dist));
                float cosTheta = max(dot(n, -view), 0.0);
                float fresnel = 0.02 + 0.98 * pow(1.0 - cosTheta, 5.0);
                // What it mirrors: the canopy's dim green-grey overhead, lit as the air is.
                vec3 mirror = vec3(0.63, 0.679, 0.742) * u_daylight + u_fogColor * 0.4;
                vec3 body = mix(SHALLOW, DEEP, smoothstep(0.0, 30.0, floorDepth)) * light;
                vec3 color = mix(body, mirror * u_light, fresnel);
                float alpha = mix(1.0 - exp(-thickness * 0.12), 1.0, fresnel);

                // Foam, in the terrain's texels: lapping the shore, white caps on crests, and
                // streaks drawn out along the current into the whirlpool's spiral.
                vec2 texel = floor(p * TEXELS) / TEXELS;
                // The whirlpool's streaks, in the spiral the swirl and the pull inwards draw:
                // long along the flow, short across it, turning with the water.
                float tr = length(texel);
                float angle = atan(texel.y, texel.x);
                float turn = u_time * min(SEA_MAX_SWIRL, SEA_SWIRL / max(tr, 1.0)) * (1.0 - 0.7 * u_warning) / max(tr, 1.0);
                float arm = (angle - turn + 5.0 * log(max(tr, 1.0))) * 7.0;
                // Seven arms (a whole number, so there is no seam where the angle wraps), wound
                // tight, broken into dashes that turn with the water.
                float band = 0.5 + 0.5 * sin(arm + 3.0 * vnoise(vec2(tr * 0.05, 1.0)));
                vec2 round = vec2(cos(angle - turn), sin(angle - turn));
                float dash = vnoise(round * (tr * 0.05) + vec2(tr * 0.03, 5.0));
                // Fades where the arms get finer than a few pixels.
                float fine = 1.0 - smoothstep(0.4, 1.2, fwidth(arm));
                float spiral = smoothstep(0.86, 0.98, band) * smoothstep(0.45, 0.7, dash)
                        * smoothstep(700.0, 120.0, tr) * fine;
                float caps = smoothstep(0.55, 0.95, v_crest / max(u_seaStrength, 0.2))
                        * smoothstep(0.8, 1.4, u_seaStrength) * step(0.55, vnoise(texel * 0.9 + u_time * 0.2));
                // Foam gathers in lines where the streams run together, and goes in and out with them: its flecks lie still in the water.
                vec2 line = seaLine(p);
                float lines = 0.0;
                if (line.y > 0.0 && abs(line.x) < 17.0) { // the noise is worked out only where there can be foam: that is little of the sea
                    vec2 still = floor(p * seaRested(r) / max(r, 1.0) * TEXELS) / TEXELS;
                    float ragged = 9.0 * (vnoise(still * 0.045) - 0.5) + 3.0 * (vnoise(still * 0.21 + 7.0) - 0.5);
                    float wide = 1.0 + 5.5 * vnoise(still * 0.028 + 3.0);
                    lines = line.y * (1.0 - smoothstep(0.4 * wide, wide, abs(line.x + ragged))) * step(0.40, vnoise(still * 0.75 + 5.0));
                    lines = max(lines, line.y * 0.8 * (1.0 - smoothstep(6.0, 17.0, abs(line.x))) * step(0.72, vnoise(still * 0.6 + 19.0)));
                }
                // The eruption's wave breaks along its front, here and there and not everywhere at once.
                vec2 surge = seaSurge(r);
                float breaks = surge.x <= 0.5 || surge.y >= 0.0 ? 0.0 : smoothstep(0.5, 1.5, surge.x) * smoothstep(0.0, 0.03, -surge.y - 0.13 * vnoise(p * 0.045 + u_time * 0.06))
                        * step(0.34 + 0.75 * smoothstep(0.35, 0.75, vnoise(p * 0.013 + 11.0)), 0.65 * vnoise(texel * 0.7 + u_time * 0.5) + 0.35 * vnoise(p * 0.21 - u_time * 0.3));
                float lap = 0.35 * sin(dot(p, vec2(0.21, 0.17)) + u_time * 1.4)
                        + 0.25 * sin(dot(p, vec2(-0.37, 0.29)) - u_time * 1.1);
                float shore = (1.0 - smoothstep(0.0, 1.2, floorDepth + lap)) * step(floorDepth, 3.0)
                        * step(0.35, vnoise(texel * 1.7 + u_time * 0.15));
                // Along the Old One's sides and after it: strings of foam that go with the water.
                float strings = 0.0;
                if (stirred.z > 0.02) {
                    vec2 w;
                    vec4 same;
                    wash(texel, w, same);
                    for (int i = 0; i < 2; i++) {
                        float phase = fract(u_time / FLOW_CYCLE + 0.5 * float(i));
                        vec2 q = w - same.xy * u_washGoes.x * phase * FLOW_CYCLE + float(i) * 37.0;
                        q.y += 3.0 * vnoise(q * 0.07);
                        // Strings that grow and shrink with their copy's share, crumbled into texels.
                        float share = same.z * (1.0 - abs(2.0 * phase - 1.0));
                        float n = 0.6 * vnoise(q * vec2(0.16, 0.95)) + 0.4 * vnoise(q * vec2(0.5, 2.1) + 9.0);
                        strings = max(strings, step(0.92 - 0.42 * share, n) * step(0.34, vnoise(q * 3.1 + 5.0)));
                    }
                }
                float foam = clamp(max(max(max(spiral * 0.8, caps), shore), strings), 0.0, 1.0)
                        * (1.0 - smoothstep(150.0, 600.0, v_dist) * 0.7);
                foam = max(foam, clamp(max(lines * 0.85, breaks), 0.0, 1.0) * (1.0 - smoothstep(300.0, 1600.0, v_dist) * 0.6));
                color = mix(color, vec3(0.90, 0.93, 0.92) * light, foam * 0.85);
                alpha = max(alpha, foam * 0.85);

                fragColor = vec4(throughAir(color, v_world, v_rel, v_dist), alpha);
            }
            """;

    private final GlShader shader = new GlShader(VERTEX, FRAGMENT);
    private final WorldUniforms uniforms = new WorldUniforms(shader);
    private final int uViewProj = shader.uniform("u_viewProj");
    private final int uCamera = shader.uniform("u_camera");
    private final int uSeaStrength = shader.uniform("u_seaStrength");
    private final int uTide = shader.uniform("u_tide");
    private final int uWarning = shader.uniform("u_warning");
    private final int uDepth = shader.uniform("u_depth");
    private final int uHasDepth = shader.uniform("u_hasDepth");
    private final int uViewport = shader.uniform("u_viewport");
    private final int uCamForward = shader.uniform("u_camForward");
    private final int uNear = shader.uniform("u_near");
    private final int uWash = shader.uniform("u_wash");
    private final int uWashGoes = shader.uniform("u_washGoes");
    private final int uWashMap = shader.uniform("u_washMap");
    private final double[] giant = new double[Wash.SIZE];
    private int washMap;
    private final int vao = glGenVertexArrays();
    private final int vbo = glGenBuffers();
    private final int ibo = glGenBuffers();
    private final int indexCount;

    OceaniaRenderer() {
        FloatArray v = new FloatArray((RINGS + 1) * SEGMENTS * 2 + 2);
        IntArray idx = new IntArray(RINGS * SEGMENTS * 6);
        v.addAll(0f, 0f); // the centre
        float r = FIRST_RING;
        for (int ring = 0; ring < RINGS; ring++) {
            for (int s = 0; s < SEGMENTS; s++) {
                v.addAll(r, (float) (2 * Math.PI * s / SEGMENTS));
            }
            r *= GROWTH;
        }
        for (int s = 0; s < SEGMENTS; s++) {
            idx.addAll(0, 1 + s, 1 + (s + 1) % SEGMENTS);
        }
        for (int ring = 0; ring + 1 < RINGS; ring++) {
            int a = 1 + ring * SEGMENTS;
            int b = a + SEGMENTS;
            for (int s = 0; s < SEGMENTS; s++) {
                int s1 = (s + 1) % SEGMENTS;
                idx.addAll(a + s, b + s, a + s1, a + s1, b + s, b + s1);
            }
        }
        indexCount = idx.size;
        FloatBuffer vb = BufferUtils.createFloatBuffer(v.size);
        vb.put(v.items, 0, v.size).flip();
        IntBuffer ib = BufferUtils.createIntBuffer(idx.size);
        ib.put(idx.items, 0, idx.size).flip();
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, vb, GL_STATIC_DRAW);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo);
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, ib, GL_STATIC_DRAW);
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 2 * Float.BYTES, 0L);
        glEnableVertexAttribArray(0);
        glBindVertexArray(0);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
    }

    /** Whether the sea can be seen from the camera's height. */
    static boolean inView(Camera camera) {
        return camera.position.y < SHOW_TOP && camera.position.y > SHOW_BOTTOM;
    }

    /**
     * Draws the surface into the bound scene, with depth testing and writing, blended over what
     * is there.
     *
     * @param depthTexture copy of the scene's depth so far, or 0 when there is none
     */
    void draw(Camera camera, Atmosphere atmosphere, Air air, int depthTexture, ShadowMap shadows, boolean shadowsDrawn) {
        float seconds = air.drawTime();
        shader.use();
        glUniformMatrix4fv(uViewProj, false, camera.viewProjection.val);
        glUniform3f(uCamera, camera.position.x, camera.position.y, camera.position.z);
        glUniform1f(uSeaStrength, OceaniaSea.strength(air.wind, seconds));
        glUniform1f(uTide, OceaniaSea.tide(seconds));
        glUniform1f(uWarning, Breath.warning(seconds));
        glUniform1i(uHasDepth, depthTexture != 0 ? 1 : 0);
        glUniform2f(uViewport, camera.viewportWidth, camera.viewportHeight);
        glUniform3f(uCamForward, camera.direction.x, camera.direction.y, camera.direction.z);
        glUniform1f(uNear, camera.near);
        uniforms.set(atmosphere, seconds, shadows, shadowsDrawn);
        glUniform1i(uDepth, DEPTH_UNIT);
        wash(camera, air, seconds);
        glActiveTexture(GL_TEXTURE0 + DEPTH_UNIT);
        glBindTexture(GL_TEXTURE_2D, depthTexture);
        glActiveTexture(GL_TEXTURE0);

        glEnable(GL_DEPTH_TEST);
        glDepthFunc(camera.depthFunc());
        glDepthMask(true);
        glDisable(GL_CULL_FACE);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glBindVertexArray(vao);
        glDrawElements(GL_TRIANGLES, indexCount, GL_UNSIGNED_INT, 0L);
        glBindVertexArray(0);
        glDisable(GL_BLEND);
    }

    /** The water the Old One takes along, when it is near enough to be seen. */
    private void wash(Camera camera, Air air, float seconds) {
        glUniform1i(uWashMap, WASH_UNIT);
        if (air.wash == null || !air.wash.where(seconds, giant)
                || Math.hypot(giant[Wash.X] - camera.position.x, giant[Wash.Z] - camera.position.z) > WASH_SEEN) {
            glUniform4f(uWashGoes, 0f, 0f, 0f, 0f);
            return;
        }
        glActiveTexture(GL_TEXTURE0 + WASH_UNIT);
        if (washMap == 0) {
            float[] map = air.wash.map();
            FloatBuffer b = BufferUtils.createFloatBuffer(map.length);
            b.put(map).flip();
            washMap = glGenTextures();
            glBindTexture(GL_TEXTURE_2D, washMap);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA16F, Wash.LONG, Wash.WIDE, 0, GL_RGBA, GL_FLOAT, b);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        } else {
            glBindTexture(GL_TEXTURE_2D, washMap);
        }
        glUniform4f(uWash, (float) giant[Wash.X], (float) giant[Wash.Z], (float) giant[Wash.COS], (float) giant[Wash.SIN]);
        glUniform4f(uWashGoes, (float) giant[Wash.SPEED], (float) giant[Wash.BEND], (float) giant[Wash.COME], 0f);
    }

    void dispose() {
        if (washMap != 0) {
            glDeleteTextures(washMap);
        }
        glDeleteBuffers(vbo);
        glDeleteBuffers(ibo);
        glDeleteVertexArrays(vao);
        shader.dispose();
    }
}
