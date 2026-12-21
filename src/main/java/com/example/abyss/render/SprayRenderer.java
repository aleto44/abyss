package com.example.abyss.render;

import com.badlogic.gdx.utils.FloatArray;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.gen.island.Waterfalls;
import org.lwjgl.BufferUtils;

import java.nio.FloatBuffer;
import java.util.List;
import java.util.Random;

import static org.lwjgl.opengl.GL33.*;

/**
 * Spray and mist off the pit's waterfalls, in the game's effect style: tiny voxel cubes,
 * instanced, flat-shaded, shrinking away at the end of their lives.
 * Two kinds:
 * <ul>
 *   <li><b>Landing</b>: where a sheet hits a ledge, droplets are thrown up and out, fall back and
 *       drift off downwind, every few seconds per droplet.</li>
 *   <li><b>Fraying</b>: over the last {@value Waterfalls#FRAY} blocks of a sheet that never
 *       lands, the water turns to mist: bigger, see-through cubes that sink slowly and blow away.</li>
 * </ul>
 * A bit has no state: where it is and how big comes from its seed and the world's clock
 * ({@link Air}), so pictures held at one time come out the same, and so would every player's
 * view. Each fall's wind is the wind where it lands, worked out once a frame.
 */
final class SprayRenderer {

    static final int MAX_FALLS = 256;
    /** The wind is read again each frame only at falls this near the camera; further off it keeps its last. */
    private static final float WIND_REACH = 700f;
    private static final int INSTANCE_FLOATS = 8;
    private static final float LANDING_LIFE = 3.5f;
    private static final float FRAY_LIFE = 7f;

    private static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec4 i_origin; // where the bit starts; w its seed
            layout(location = 1) in vec4 i_param;  // x which fall, y kind (0 landing, 1 fray), z spread, w scale

            uniform mat4 u_viewProj;
            uniform vec3 u_camera;
            uniform float u_time;
            uniform vec3 u_wind[%d];

            out vec3 v_rel;
            out vec3 v_world;
            flat out vec3 v_normal;
            flat out float v_alpha;
            flat out float v_shade;
            out float v_dist;

            // A cube, 6 faces of two triangles, corners at -1..1.
            const vec3 CORNERS[36] = vec3[](
                    vec3(1, -1, -1), vec3(1, 1, -1), vec3(1, 1, 1), vec3(1, -1, -1), vec3(1, 1, 1), vec3(1, -1, 1),
                    vec3(-1, -1, -1), vec3(-1, -1, 1), vec3(-1, 1, 1), vec3(-1, -1, -1), vec3(-1, 1, 1), vec3(-1, 1, -1),
                    vec3(-1, 1, -1), vec3(-1, 1, 1), vec3(1, 1, 1), vec3(-1, 1, -1), vec3(1, 1, 1), vec3(1, 1, -1),
                    vec3(-1, -1, -1), vec3(1, -1, -1), vec3(1, -1, 1), vec3(-1, -1, -1), vec3(1, -1, 1), vec3(-1, -1, 1),
                    vec3(-1, -1, 1), vec3(1, -1, 1), vec3(1, 1, 1), vec3(-1, -1, 1), vec3(1, 1, 1), vec3(-1, 1, 1),
                    vec3(-1, -1, -1), vec3(-1, 1, -1), vec3(1, 1, -1), vec3(-1, -1, -1), vec3(1, 1, -1), vec3(1, -1, -1));
            const vec3 NORMALS[6] = vec3[](vec3(1, 0, 0), vec3(-1, 0, 0), vec3(0, 1, 0), vec3(0, -1, 0), vec3(0, 0, 1), vec3(0, 0, -1));

            vec3 hash3(float s) {
                return fract(sin(vec3(s * 12.9898, s * 78.233, s * 37.719)) * 43758.5453);
            }

            void main() {
                float seed = i_origin.w;
                bool landing = i_param.y < 0.5;
                float life = landing ? %s : %s;
                float t = fract(u_time / life + seed);
                float age = t * life;
                vec3 h = hash3(seed * 1.37 + 0.11);
                vec3 wind = u_wind[int(i_param.x)];
                vec3 p = i_origin.xyz;
                float size;
                float alpha;
                if (landing) {
                    // Droplets thrown up and out, slowed by the air, falling back, carried off.
                    // Thrown harder under a longer fall (w).
                    float k = i_param.w;
                    vec3 v = (vec3(h.x - 0.5, 0.0, h.z - 0.5) * 3.5 * i_param.z + vec3(0.0, 4.0 + 12.0 * h.y * h.y, 0.0)) * k;
                    float slowed = (1.0 - exp(-1.2 * age)) / 1.2;
                    p += v * slowed + wind * age * 0.8 - vec3(0.0, 1.5 * age * age, 0.0);
                    // A tiny cube that shrinks away.
                    size = (0.15 + 0.35 * h.y * h.y) * (1.0 - t * t);
                    alpha = 0.9;
                } else {
                    // Mist: bigger, paler cubes, sinking slowly, blown away, shrinking out.
                    p += wind * age + vec3((h.x - 0.5) * 2.0, -2.5 - 1.5 * h.y, (h.z - 0.5) * 2.0) * age;
                    size = (0.4 + 0.8 * h.y) * smoothstep(0.0, 0.1, t) * (1.0 - t);
                    alpha = 0.45;
                }
                int face = gl_VertexID / 6;
                vec3 rel = p - u_camera + CORNERS[gl_VertexID] * size;
                gl_Position = u_viewProj * vec4(rel, 1.0);
                v_rel = rel;
                v_world = u_camera + rel;
                v_normal = NORMALS[face];
                v_alpha = alpha;
                v_shade = h.z;
                v_dist = length(rel);
            }
            """.formatted(MAX_FALLS, LANDING_LIFE, FRAY_LIFE);

    private static final String FRAGMENT = WorldShaders.COMMON + """
            in vec3 v_rel;
            in vec3 v_world;
            flat in vec3 v_normal;
            flat in float v_alpha;
            flat in float v_shade;
            in float v_dist;
            out vec4 fragColor;

            void main() {
                vec3 n = v_normal;
                vec3 light = lightAt(v_world, n, 1.0, 1.0, shadowsAt(v_rel, n, v_dist));
                // White to pale blue, each bit a flat colour; a little light of its own so the
                // droplets sparkle in the bloom.
                vec3 albedo = mix(vec3(0.95, 0.97, 1.0), vec3(0.62, 0.80, 0.95), v_shade);
                vec3 color = albedo * (light + 0.25);
                fragColor = vec4(throughAir(color, v_world, v_rel, v_dist), v_alpha);
            }
            """;

    private final GlShader shader = new GlShader(VERTEX, FRAGMENT);
    private final WorldUniforms uniforms = new WorldUniforms(shader);
    private final int uViewProj = shader.uniform("u_viewProj");
    private final int uCamera = shader.uniform("u_camera");
    private final int uWind = shader.uniform("u_wind");
    private final int vao = glGenVertexArrays();
    private final int vbo = glGenBuffers();
    private final int count;
    /** Where each fall's spray is, for the wind there: x, y, z per fall. */
    private final float[] windAt;
    private final float[] winds = new float[MAX_FALLS * 3];
    private final float[] wind = new float[3];
    private boolean windKnown;
    /** The box round all the spray (with room to drift), to skip it when none is in view. */
    private final float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE,
            -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};

    SprayRenderer(List<Waterfalls.Sheet> sheets) {
        FloatArray data = new FloatArray(1 << 14);
        int falls = Math.min(sheets.size(), MAX_FALLS);
        windAt = new float[falls * 3];
        Random random = new Random(0x5B7A1L);
        for (int f = 0; f < falls; f++) {
            Waterfalls.Sheet s = sheets.get(f);
            float lip = s.top() + 1f;
            float height = lip - s.bottom();
            if (!s.frays()) {
                // Bursting up where it lands, across the sheet's width.
                float half = s.halfWidth(height);
                float a = (s.inner(height) + s.outer(height)) / 2f;
                // A short fall in a cascade throws up little.
                int n = (int) ((300 + 90 * half) * Math.max(0.15f, Math.min(1f, height / 60f)));
                for (int i = 0; i < n; i++) {
                    float l = (2f * random.nextFloat() - 1f) * half;
                    float out = a + (random.nextFloat() - 0.5f) * (s.outer(height) - s.inner(height));
                    add(data, s.ox() + s.ux() * out + s.px() * l, s.bottom() + 0.3f, s.oz() + s.uz() * out + s.pz() * l,
                            random.nextFloat(), f, 0, 2.5f + 0.15f * half, Math.max(0.7f, Math.min(2.2f, height / 90f)));
                }
                windAt[3 * f + 1] = s.bottom() + 4f;
                windAt[3 * f] = s.ox() + s.ux() * a;
                windAt[3 * f + 2] = s.oz() + s.uz() * a;
            } else {
                // Mist off the sheet where it frays.
                int n = 900;
                for (int i = 0; i < n; i++) {
                    float y = s.bottom() + Waterfalls.FRAY * (float) Math.sqrt(random.nextFloat());
                    float drop = lip - y;
                    float half = s.halfWidth(drop);
                    float out = s.inner(drop) + random.nextFloat() * (s.outer(drop) - s.inner(drop));
                    float l = (2f * random.nextFloat() - 1f) * half;
                    add(data, s.ox() + s.ux() * out + s.px() * l, y, s.oz() + s.uz() * out + s.pz() * l,
                            random.nextFloat(), f, 1, 0f, 1f);
                }
                float a = s.outer(height);
                windAt[3 * f] = s.ox() + s.ux() * a;
                windAt[3 * f + 1] = s.bottom() + Waterfalls.FRAY / 2f;
                windAt[3 * f + 2] = s.oz() + s.uz() * a;
            }
        }
        count = data.size / INSTANCE_FLOATS;
        // Room for drifting: about a lifetime of a fresh breeze, and the bursts' height.
        float drift = 60f;
        bounds[0] -= drift;
        bounds[1] -= drift;
        bounds[2] -= drift;
        bounds[3] += drift;
        bounds[4] += drift;
        bounds[5] += drift;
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

    private void add(FloatArray data, float x, float y, float z, float seed, int fall, int kind, float spread,
                     float scale) {
        data.addAll(x, y, z, seed, fall, kind, spread, scale);
        bounds[0] = Math.min(bounds[0], x);
        bounds[1] = Math.min(bounds[1], y);
        bounds[2] = Math.min(bounds[2], z);
        bounds[3] = Math.max(bounds[3], x);
        bounds[4] = Math.max(bounds[4], y);
        bounds[5] = Math.max(bounds[5], z);
    }

    /**
     * Draws the spray, see-through. The caller has set up blending, depth testing without
     * writing depth, and no face culling.
     */
    void draw(Camera camera, Atmosphere atmosphere, Air air, ShadowMap shadows, boolean shadowsDrawn) {
        if (count == 0) {
            return;
        }
        float hx = (bounds[3] - bounds[0]) / 2f;
        float hy = (bounds[4] - bounds[1]) / 2f;
        float hz = (bounds[5] - bounds[2]) / 2f;
        if (!camera.frustum.boundsInFrustum(bounds[0] + hx - camera.position.x, bounds[1] + hy - camera.position.y,
                bounds[2] + hz - camera.position.z, hx, hy, hz)) {
            return;
        }
        for (int f = 0; f < windAt.length / 3; f++) {
            float dx = windAt[3 * f] - camera.position.x;
            float dy = windAt[3 * f + 1] - camera.position.y;
            float dz = windAt[3 * f + 2] - camera.position.z;
            if (windKnown && dx * dx + dy * dy + dz * dz > WIND_REACH * WIND_REACH) {
                continue;
            }
            air.wind(windAt[3 * f], windAt[3 * f + 1], windAt[3 * f + 2], wind);
            winds[3 * f] = wind[0];
            winds[3 * f + 1] = wind[1];
            winds[3 * f + 2] = wind[2];
        }
        windKnown = true;
        shader.use();
        glUniformMatrix4fv(uViewProj, false, camera.viewProjection.val);
        glUniform3f(uCamera, camera.position.x, camera.position.y, camera.position.z);
        glUniform3fv(uWind, winds);
        uniforms.set(atmosphere, air.drawTime(), shadows, shadowsDrawn);
        glBindVertexArray(vao);
        glDrawArraysInstanced(GL_TRIANGLES, 0, 36, count);
        glBindVertexArray(0);
    }

    void dispose() {
        glDeleteBuffers(vbo);
        glDeleteVertexArrays(vao);
        shader.dispose();
    }
}
