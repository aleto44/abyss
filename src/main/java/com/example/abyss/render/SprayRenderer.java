package com.example.abyss.render;

import com.badlogic.gdx.utils.FloatArray;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.gen.gardens.Floaters;
import com.example.abyss.world.gen.island.Waterfalls;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import static org.lwjgl.opengl.GL33.*;
import static org.lwjgl.opengl.GL40.GL_DRAW_INDIRECT_BUFFER;
import static org.lwjgl.opengl.GL43.glMultiDrawArraysIndirect;

/**
 * Spray and mist off the pit's waterfalls, in the game's effect style: tiny voxel cubes,
 * instanced, flat-shaded, shrinking away at the end of their lives.
 * They are a tenth of a block or so close by, and drawn bigger with distance so the spray still shows
 * from across the pit. Two kinds:
 * <ul>
 *   <li><b>Landing</b>: where a sheet hits a ledge, droplets are thrown up and out, fall back and
 *       drift off downwind, every few seconds per droplet.</li>
 *   <li><b>Fraying</b>: where a sheet's water thins out ({@link Waterfalls.Sheet#left}) it turns to
 *       mist: see-through cubes that sink slowly and blow away. In the Hanging Gardens' thin gravity
 *       they are fatter drops that hardly sink, wandering off to all sides.</li>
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
            layout(location = 1) in vec4 i_param;  // x which fall, y kind (0 landing, 1 fray), z spread, w scale (landing) or how thin gravity is (fray)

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
                // Tiny close by; further off bigger, or spray would be too fine to see across the pit.
                float far = clamp(length(p - u_camera) / 90.0, 1.0, 3.5);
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
                    size = (0.05 + 0.10 * h.y * h.y) * min(k, 1.3) * far * (1.0 - t * t);
                    alpha = 0.9;
                } else {
                    // Mist: bigger, paler cubes, sinking slowly, blown away, shrinking out.
                    float thin = i_param.w;
                    p += wind * age * mix(1.0, 0.6, thin)
                            + vec3((h.x - 0.5) * 2.0, mix(-2.5 - 1.5 * h.y, -0.8 - 1.2 * h.y, thin), (h.z - 0.5) * 2.0)
                            * (1.0 + 0.8 * thin) * age;
                    size = (0.08 + 0.20 * h.y * mix(1.0, 1.5 * h.x + 0.3, thin)) * far * smoothstep(0.0, 0.1, t) * (1.0 - t);
                    alpha = 0.6;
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
    /** Where the spray of each fall begins among all of it, and at last where it ends. */
    private final int[] starts;
    /** The box round where each fall's starts: its lowest corner and its highest. */
    private final float[] bounds;
    /** How far a bit gets from there on its own, more than any does; the wind takes it further by what it blows in {@link #FRAY_LIFE}. */
    private static final float DRIFT = 45f;
    /** Whether the card takes a list of the falls in view (OpenGL 4.3); if not, it is given all of them. */
    private final boolean lists = GL.getCapabilities().OpenGL43;
    private final IntBuffer seen;
    private final int seenBuffer = lists ? glGenBuffers() : 0;
    /** Numbers a list has for each: corners, how many, 0, the first. */
    private static final int ORDER = 4;

    SprayRenderer(List<Waterfalls.Sheet> all) {
        // Rapids only have the foam at their foot.
        // Tallest first: if there are more falls than fit, the ones that go without are the least.
        List<Waterfalls.Sheet> sheets = all.stream().filter(s -> !s.rapid())
                .sorted(Comparator.comparingDouble(s -> s.bottom() - s.top())).toList();
        FloatArray data = new FloatArray(1 << 14);
        int falls = Math.min(sheets.size(), MAX_FALLS);
        windAt = new float[falls * 3];
        starts = new int[falls + 1];
        bounds = new float[falls * 6];
        seen = BufferUtils.createIntBuffer(falls * ORDER);
        Random random = new Random(0x5B7A1L);
        for (int f = 0; f < falls; f++) {
            Waterfalls.Sheet s = sheets.get(f);
            float lip = s.top() + 1f;
            float height = lip - s.bottom();
            boolean mist = s.bottom() < s.end() + s.fray();
            if (!s.frays()) {
                // Bursting up where it lands, across the sheet's width.
                float half = s.halfWidth(height);
                float a = (s.back(height) + s.front(height)) / 2f;
                // A short fall in a cascade throws up little.
                int n = (int) ((300 + 90 * half) * Math.max(0.3f, Math.min(1f, height / 60f)) * s.left(s.bottom()));
                for (int i = 0; i < n; i++) {
                    float l = (2f * random.nextFloat() - 1f) * half;
                    float out = a + (random.nextFloat() - 0.5f) * (s.front(height) - s.back(height));
                    add(data, s.ox() + s.ux() * out + s.px() * l, s.bottom() + 0.3f, s.oz() + s.uz() * out + s.pz() * l,
                            random.nextFloat(), f, 0, 2.5f + 0.15f * half, Math.max(0.35f, Math.min(1.8f, (float) Math.sqrt(height / 90f))));
                }
                windAt[3 * f + 1] = s.bottom() + 4f;
                windAt[3 * f] = s.ox() + s.ux() * a;
                windAt[3 * f + 2] = s.oz() + s.uz() * a;
            }
            if (mist) {
                // Mist off the sheet all the way down from where it starts to part.
                float from = Math.min(lip, s.end() + s.fray());
                int n = (int) Math.min(2400f, 6.4f * (from - s.bottom()));
                for (int i = 0; i < n; i++) {
                    float y = s.bottom() + (from - s.bottom()) * (float) Math.pow(random.nextFloat(), 0.8);
                    float drop = lip - y;
                    float half = s.halfWidth(drop);
                    float out = s.back(drop) + random.nextFloat() * (s.front(drop) - s.back(drop));
                    float l = (2f * random.nextFloat() - 1f) * half;
                    add(data, s.ox() + s.ux() * out + s.px() * l, y, s.oz() + s.uz() * out + s.pz() * l,
                            random.nextFloat(), f, 1, 0f, Floaters.lift(y));
                }
            }
            if (s.frays()) {
                float a = s.outer(height);
                windAt[3 * f] = s.ox() + s.ux() * a;
                windAt[3 * f + 1] = s.end() + s.fray() / 2f;
                windAt[3 * f + 2] = s.oz() + s.uz() * a;
            }
            starts[f + 1] = data.size / INSTANCE_FLOATS;
            for (int c = 0; c < 3; c++) {
                float low = Float.MAX_VALUE;
                float high = -Float.MAX_VALUE;
                for (int i = starts[f] * INSTANCE_FLOATS + c; i < data.size; i += INSTANCE_FLOATS) {
                    low = Math.min(low, data.items[i]);
                    high = Math.max(high, data.items[i]);
                }
                bounds[f * 6 + c] = low;
                bounds[f * 6 + 3 + c] = high;
            }
        }
        count = data.size / INSTANCE_FLOATS;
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
    }

    /** Whether any of a fall's spray may be in view. */
    private boolean inView(int f, Camera camera) {
        float wx = winds[3 * f] * FRAY_LIFE;
        float wy = winds[3 * f + 1] * FRAY_LIFE;
        float wz = winds[3 * f + 2] * FRAY_LIFE;
        float x0 = bounds[6 * f] - DRIFT + Math.min(0f, wx);
        float y0 = bounds[6 * f + 1] - DRIFT + Math.min(0f, wy);
        float z0 = bounds[6 * f + 2] - DRIFT + Math.min(0f, wz);
        float hx = (bounds[6 * f + 3] + DRIFT + Math.max(0f, wx) - x0) / 2f;
        float hy = (bounds[6 * f + 4] + DRIFT + Math.max(0f, wy) - y0) / 2f;
        float hz = (bounds[6 * f + 5] + DRIFT + Math.max(0f, wz) - z0) / 2f;
        return camera.seesFar(x0 + hx - camera.position.x, y0 + hy - camera.position.y, z0 + hz - camera.position.z, hx, hy, hz);
    }

    /** Lists the falls whose spray is in view, in their order; those that follow one another as one piece. */
    private void gather(Camera camera) {
        seen.clear();
        int from = -1;
        for (int f = 0; f < starts.length; f++) {
            boolean in = f < starts.length - 1 && starts[f + 1] > starts[f] && inView(f, camera);
            if (in && from < 0) {
                from = starts[f];
            } else if (!in && from >= 0) {
                seen.put(36).put(starts[f] - from).put(0).put(from);
                from = -1;
            }
        }
        seen.flip();
    }

    /**
     * Draws the spray, see-through. The caller has set up blending, depth testing without
     * writing depth, and no face culling.
     */
    void draw(Camera camera, Atmosphere atmosphere, Air air, ShadowMap shadows, boolean shadowsDrawn) {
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
        gather(camera);
        if (!seen.hasRemaining()) {
            return;
        }
        shader.use();
        glUniformMatrix4fv(uViewProj, false, camera.viewProjection.val);
        glUniform3f(uCamera, camera.position.x, camera.position.y, camera.position.z);
        glUniform3fv(uWind, winds);
        uniforms.set(atmosphere, air.drawTime(), shadows, shadowsDrawn);
        glBindVertexArray(vao);
        if (lists) {
            glBindBuffer(GL_DRAW_INDIRECT_BUFFER, seenBuffer);
            glBufferData(GL_DRAW_INDIRECT_BUFFER, seen, GL_STREAM_DRAW);
            glMultiDrawArraysIndirect(GL_TRIANGLES, 0L, seen.remaining() / ORDER, 0);
        } else {
            glDrawArraysInstanced(GL_TRIANGLES, 0, 36, count);
        }
        glBindVertexArray(0);
    }

    void dispose() {
        glDeleteBuffers(vbo);
        if (lists) {
            glDeleteBuffers(seenBuffer);
        }
        glDeleteVertexArrays(vao);
        shader.dispose();
    }
}
