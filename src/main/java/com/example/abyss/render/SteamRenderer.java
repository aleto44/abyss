package com.example.abyss.render;

import com.badlogic.gdx.utils.FloatArray;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.boiler.BoilerGenerator;
import com.example.abyss.world.gen.dome.DomeGenerator;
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
 *   <li><b>Sea mist</b>: banks of big, faint cubes drifting low over Oceania's sea with the
 *       wind, in a tile that moves with the camera but stays put in the world.</li>
 * </ul>
 */
final class SteamRenderer {

    private static final int INSTANCE_FLOATS = 8;
    private static final int VENT = 0;
    private static final int ERUPTION = 1;
    private static final int GEYSER = 2;
    private static final int MIST = 3;
    /** The mist's tile: cubes repeat every this many blocks, round the camera. */
    private static final float MIST_TILE = 600f;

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

            out vec3 v_rel;
            out vec3 v_world;
            flat out vec3 v_normal;
            flat out float v_alpha;
            flat out float v_shade;
            flat out float v_soft;
            out float v_dist;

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

            void main() {
                float seed = i_origin.w;
                int kind = int(i_param.x + 0.5);
                vec3 h = hash3(seed * 1.37 + 0.11);
                vec3 p = i_origin.xyz;
                float rise = i_param.y;
                float radius = i_param.z;
                float size;
                float alpha;
                float shade = h.z;
                // Blocks over which a cube fades out against whatever it meets.
                float soft = 1.5;
                if (kind == 0) {
                    // Vent steam: rises, widens, blows off; a few wisps always, a plume in an eruption.
                    float life = 6.0;
                    float t = fract(u_time / life + seed);
                    float age = t * life;
                    float strength = eruption(u_time - age);
                    float shown = step(h.x, 0.15 + 0.85 * strength);
                    float up = (3.0 + 9.0 * strength) * age;
                    vec2 out2 = (h.xy - 0.5) * (1.0 + age * 1.2);
                    p += vec3(out2.x, up, out2.y) + u_wind * age * 0.7;
                    size = (0.25 + 1.6 * t) * (1.0 - t * t) * shown * i_param.w;
                    alpha = 0.40;
                } else if (kind == 1 || kind == 2) {
                    // A column boiling up, fed by the eruption: each cube leaves the bottom when
                    // it would and goes up at the speed of the blast when it left.
                    float life = kind == 1 ? 10.0 : 14.0;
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
                    float puff = kind == 1 ? 3.5 : 2.6;
                    size = puff * (0.4 + 0.6 * h.y) * (0.5 + 0.8 * t) * (1.0 - t * t) * strength * i_param.w;
                    alpha = 0.55;
                } else {
                    // Sea mist: drifting with the wind in a tile round the camera.
                    float life = 40.0;
                    float t = fract(u_time / life + seed);
                    float age = t * life;
                    vec2 xz = p.xz + u_wind.xz * age * 0.6;
                    xz = u_camera.xz + mod(xz - u_camera.xz + 0.5 * u_tile, u_tile) - 0.5 * u_tile;
                    // Banks: thick in some places, none in others.
                    vec2 cell = floor(xz / 140.0);
                    float bank = fract(sin(dot(cell, vec2(12.9898, 78.233))) * 43758.5453);
                    float r = length(xz);
                    float inSea = step(%s, r) * step(r, %s);
                    p = vec3(xz.x, u_seaLevel + 1.5 + rise, xz.y);
                    // Faded out close by, where a cube would show as a box rather than haze.
                    float near = smoothstep(12.0, 40.0, distance(p, u_camera));
                    size = (0.8 + 1.2 * h.y) * smoothstep(0.0, 0.2, t) * (1.0 - smoothstep(0.7, 1.0, t))
                            * smoothstep(0.45, 0.75, bank) * inSea * near;
                    alpha = 0.13;
                    shade = 0.3 + 0.4 * h.z;
                    soft = 3.0;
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
                v_dist = length(rel);
            }
            """.formatted(OceaniaSea.DRAIN_RADIUS * 3f, DomeGenerator.SEA_RADIUS - 150f);

    private static final String FRAGMENT = WorldShaders.COMMON + """
            in vec3 v_rel;
            in vec3 v_world;
            flat in vec3 v_normal;
            flat in float v_alpha;
            flat in float v_shade;
            flat in float v_soft;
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
                vec3 albedo = mix(vec3(0.96, 0.96, 0.94), vec3(0.78, 0.78, 0.76), v_shade);
                vec3 color = albedo * (light * 0.8 + 0.35);
                fragColor = vec4(throughAir(color, v_world, v_rel, v_dist), v_alpha * soft);
            }
            """;

    /** One group of cubes drawn together, with the box it stays in (or none for the mist). */
    private record Group(int first, int count, float[] bounds, float minY, float maxY) {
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
    private final float[] wind = new float[3];

    SteamRenderer(long seed) {
        FloatArray data = new FloatArray(1 << 16);
        Random random = new Random(0x57EA3L);
        groups = new Group[4];

        // Vents.
        int first = 0;
        List<float[]> mouths = BoilerGenerator.ventMouths(seed);
        for (float[] m : mouths) {
            for (int i = 0; i < 90; i++) {
                data.addAll(m[0], m[1] + 0.5f, m[2], random.nextFloat(), VENT, 0f, 0f, 1f);
            }
        }
        float boilerFloor = BoilerGenerator.BOTTOM;
        groups[0] = group(first, data, boilerFloor, BoilerGenerator.TOP + 50f, BoilerGenerator.RADIUS);

        // The eruption, up from the Boiler's pit to its ceiling.
        first = data.size / INSTANCE_FLOATS;
        float pitTop = BoilerGenerator.BOTTOM + 100f;
        for (int i = 0; i < 5000; i++) {
            data.addAll(0f, pitTop - 60f, 0f, random.nextFloat(), ERUPTION, BoilerGenerator.TOP - pitTop + 60f,
                    BoilerGenerator.PIT_RADIUS * 0.6f, 1f);
        }
        groups[1] = group(first, data, boilerFloor, BoilerGenerator.TOP + 50f, BoilerGenerator.PIT_RADIUS + 60f);

        // The geyser, up the whirlpool's core from the Drain to above the sea.
        first = data.size / INSTANCE_FLOATS;
        float drain = DomeGenerator.BOTTOM;
        float geyserTop = OceaniaSea.LEVEL + 160f;
        for (int i = 0; i < 6000; i++) {
            data.addAll(0f, drain, 0f, random.nextFloat(), GEYSER, geyserTop - drain,
                    OceaniaSea.DRAIN_RADIUS * 0.7f, 1f);
        }
        groups[2] = group(first, data, drain, geyserTop + 60f, OceaniaSea.DRAIN_RADIUS + 120f);

        // Sea mist, scattered over one tile.
        first = data.size / INSTANCE_FLOATS;
        for (int i = 0; i < 2500; i++) {
            data.addAll(random.nextFloat() * MIST_TILE, 0f, random.nextFloat() * MIST_TILE, random.nextFloat(), MIST,
                    8f * random.nextFloat() * random.nextFloat(), 0f, 1f);
        }
        groups[3] = new Group(first, data.size / INSTANCE_FLOATS - first, null,
                OceaniaSea.LEVEL - 200f, Layer.OCEANIA.getYStart() + 100f);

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

    private static Group group(int first, FloatArray data, float bottom, float top, float radius) {
        float[] b = {-radius, bottom, -radius, radius, top, radius};
        return new Group(first, data.size / INSTANCE_FLOATS - first, b, bottom - 3000f, top + 3000f);
    }

    /**
     * Draws the steam and mist, see-through. The caller has set up blending, depth testing
     * without writing depth, and no face culling.
     *
     * @param depthTexture copy of the scene's depth so far, or 0 when there is none: cubes fade
     *                     out where they meet it
     */
    void draw(Camera camera, Atmosphere atmosphere, Air air, int depthTexture, ShadowMap shadows, boolean shadowsDrawn) {
        boolean any = false;
        for (Group g : groups) {
            any |= visible(g, camera);
        }
        if (!any) {
            return;
        }
        float seconds = air.drawTime();
        air.wind(camera.position.x, camera.position.y, camera.position.z, wind);
        shader.use();
        glUniformMatrix4fv(uViewProj, false, camera.viewProjection.val);
        glUniform3f(uCamera, camera.position.x, camera.position.y, camera.position.z);
        glUniform3f(uWind, wind[0], wind[1], wind[2]);
        glUniform1f(uPeriod, Breath.PERIOD);
        glUniform1f(uEruptionEnd, Breath.eruptionEnd());
        glUniform1f(uWarning, Breath.warning(seconds));
        glUniform1f(uSeaLevel, OceaniaSea.LEVEL + OceaniaSea.tide(seconds));
        glUniform1f(uTile, MIST_TILE);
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
            if (visible(g, camera)) {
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

    private static boolean visible(Group g, Camera camera) {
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
