package com.example.abyss.render;

import com.badlogic.gdx.utils.FloatArray;
import com.example.abyss.world.mesh.Plants;
import com.example.abyss.world.voxel.VoxelType;
import org.lwjgl.BufferUtils;

import java.nio.FloatBuffer;
import java.util.Random;

import static org.lwjgl.opengl.GL33.*;

/**
 * Draws the small plants ({@link Plants}) near the camera: one model per kind, built once from
 * cubes a sixteenth of a block across (the size of a texel on a block's face), drawn instanced at
 * every plant within {@value #RADIUS} blocks.
 * <p>
 * Each instance is turned by a quarter turn and mirrored as its seed says, so cubes stay on the
 * block grid; it is moved off the block's centre by whole texels, made a little taller or shorter
 * and tinted. Near the end of the range plants sink into the ground, so they don't pop. The tips
 * bend with the wind at the camera ({@link com.example.abyss.world.air.Wind}): broad gusts cross a
 * meadow at the wind's speed, plants bow as one passes and straighten behind it, and each quivers a
 * little on its own (on the world's clock, {@link com.example.abyss.world.air.Air}, so still for
 * pictures). How far the gusts have come is added up frame by frame ({@link #blow}), never worked
 * out as time × speed: late in the hour that jumps by whole gusts whenever the speed changes. Light, shadows and
 * air are the terrain's ({@link WorldShaders#COMMON}); a plant takes the darkness of the spot it
 * stands in, worked out by the mesher.
 * <p>
 * Plants don't cast shadows.
 */
final class PlantRenderer {

    /** Blocks from the camera within which plants are drawn. */
    static final float RADIUS = 44f;
    private static final float T = 1f / 16f;
    /** Floats per model vertex: position, normal index, colour, whether the colour tints the grass. */
    private static final int VERTEX_FLOATS = 8;
    /** Floats per instance: block top centre from the camera, seed, darkness. */
    private static final int INSTANCE_FLOATS = 5;

    private static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec3 a_pos;
            layout(location = 1) in float a_normal;
            layout(location = 2) in vec3 a_color;
            layout(location = 3) in float a_grass;
            layout(location = 4) in vec4 i_at;
            layout(location = 5) in float i_dark;

            uniform mat4 u_viewProj;
            uniform vec3 u_camera;
            uniform float u_time;
            uniform float u_radius;
            uniform vec2 u_wind;
            uniform vec2 u_gusts; // how far the gusts have come, wrapped at GUST_WRAP

            centroid out vec3 v_rel;
            centroid out vec3 v_world;
            centroid out vec3 v_normal;
            centroid out vec3 v_color;
            centroid out float v_grass;
            centroid out float v_open;
            centroid out float v_dist;
            centroid out float v_tint;

            const vec3 NORMALS[6] = vec3[](
                vec3(1, 0, 0), vec3(-1, 0, 0), vec3(0, 1, 0),
                vec3(0, -1, 0), vec3(0, 0, 1), vec3(0, 0, -1));
            const float TAU = 6.2831853;

            float hash(vec2 c) {
                c = mod(c, 256.0); // repeats, so u_gusts can wrap
                return fract(sin(c.x * 12.9898 + c.y * 78.233) * 43758.5453);
            }

            float gustNoise(vec2 p) {
                vec2 c = floor(p);
                vec2 f = p - c;
                f = f * f * (3.0 - 2.0 * f);
                return mix(mix(hash(c), hash(c + vec2(1, 0)), f.x),
                        mix(hash(c + vec2(0, 1)), hash(c + vec2(1, 1)), f.x), f.y);
            }

            // About this many radians a second, in whole turns an hour: the clock starts over then.
            float turns(float rate) {
                return floor(rate * 3600.0 / TAU) * TAU / 3600.0;
            }

            void main() {
                float seed = i_at.w;
                int bits = int(seed);
                // A quarter turn and a mirror, so cubes stay on the grid.
                int turn = bits & 3;
                bool mirror = (bits & 4) != 0;
                vec3 p = a_pos;
                vec3 n = NORMALS[int(a_normal)];
                if (mirror) { p.x = -p.x; n.x = -n.x; }
                for (int i = 0; i < turn; i++) { p.xz = vec2(-p.z, p.x); n.xz = vec2(-n.z, n.x); }
                float height = 0.80 + 0.45 * float((bits >> 3) & 7) / 7.0;
                // Off the block's centre by whole texels.
                vec2 shift = (vec2(float((bits >> 6) & 7), float((bits >> 9) & 3) * 2.0) - 3.0) / 16.0;
                float dist = length(i_at.xyz);
                float sink = 1.0 - smoothstep(0.75 * u_radius, u_radius, dist);
                p.y *= height * sink;
                p.xz += shift;
                // Bent by the gust passing over, along the wind, each blade in an arc that keeps its
                // length; and quivering a little at a pace of its own, more in the gust.
                vec2 at = u_camera.xz + i_at.xz;
                float speed = length(u_wind);
                vec2 dir = speed > 0.01 ? u_wind / speed : vec2(0.8, 0.6);
                float strength = 1.0 - exp(-speed / 5.0);
                float gust = 0.6 * gustNoise((at - u_gusts) / 24.0) + 0.4 * gustNoise((at - u_gusts) / 8.0);
                gust = smoothstep(0.22, 0.72, gust);
                float own = fract(seed * 0.61803 + 0.37 * at.x + 0.71 * at.y);
                float quiver = (0.012 + 0.07 * strength * (0.3 + 0.7 * gust));
                float lean = strength * (0.16 + 0.62 * gust) * mix(0.8, 1.2, own)
                        + quiver * sin(u_time * turns(2.4 + 1.6 * own) + own * 40.0);
                float across = 0.6 * quiver * sin(u_time * turns(1.7 + 1.3 * own) + own * 90.0);
                float curve = lean * 2.0; // radians a block
                float up = p.y;
                p.xz += dir * (0.5 * curve * up * up) + vec2(-dir.y, dir.x) * (across * up * up);
                p.y = up * (1.0 - curve * curve * up * up / 6.0);
                vec3 rel = i_at.xyz + p;
                gl_Position = u_viewProj * vec4(rel, 1.0);
                v_rel = rel;
                v_world = u_camera + rel;
                v_normal = n;
                v_color = a_color;
                v_grass = a_grass;
                v_open = 1.0 - i_dark / 7.0;
                v_dist = length(rel);
                v_tint = fract(seed * 0.61803);
            }
            """;

    private static final String FRAGMENT = WorldShaders.COMMON + """
            centroid in vec3 v_rel;
            centroid in vec3 v_world;
            centroid in vec3 v_normal;
            centroid in vec3 v_color;
            centroid in float v_grass;
            centroid in float v_open;
            centroid in float v_dist;
            centroid in float v_tint;
            uniform int u_grassMaterial;
            out vec4 fragColor;

            void main() {
                vec3 albedo = v_color;
                if (v_grass > 0.5) {
                    // The ground's grass colour, with its broad patches, so tufts match the ground.
                    vec3 base = u_materials[u_grassMaterial].rgb;
                    vec2 xz = floor(v_world.xz);
                    float patches = 0.80 + 0.30 * vnoise(xz / 41.0) + 0.10 * vnoise(xz / 11.0);
                    base = mix(base, base * vec3(1.10, 1.0, 0.72), vnoise(xz / 97.0 + 17.0));
                    albedo = base * v_color * patches * mix(0.92, 1.10, v_tint);
                }
                // A thin blade gets light from all round and through itself: no ambient occlusion,
                // and lit as if it faced half up, so tufts are about as bright as the ground they stand on.
                vec3 lightNormal = normalize(v_normal + vec3(0.0, 1.2, 0.0));
                vec3 light = lightAt(v_world, lightNormal, 1.0, v_open, shadowsAt(v_rel, v_normal, v_dist));
                fragColor = vec4(throughAir(albedo * light, v_world, v_rel, v_dist), 1.0);
            }
            """;

    private final GlShader shader = new GlShader(VERTEX, FRAGMENT);
    private final WorldUniforms uniforms = new WorldUniforms(shader);
    private final int uViewProj = shader.uniform("u_viewProj");
    private final int uCamera = shader.uniform("u_camera");
    private final int uRadius = shader.uniform("u_radius");
    private final int uWind = shader.uniform("u_wind");
    private final int uGusts = shader.uniform("u_gusts");
    private final int uGrassMaterial = shader.uniform("u_grassMaterial");
    private final int vao = glGenVertexArrays();
    private final int modelVbo = glGenBuffers();
    private final int instanceVbo = glGenBuffers();
    private final int[] first = new int[Plants.KINDS];
    private final int[] count = new int[Plants.KINDS];
    private final FloatArray[] instances = new FloatArray[Plants.KINDS];
    private FloatBuffer staging = BufferUtils.createFloatBuffer(1 << 16);
    int drawn;

    /** The gust pattern repeats after this many blocks (256 cells of 24, and of 8, both fit). */
    private static final float GUST_WRAP = 6144f;
    /** Seconds over which the plants follow a change of the wind at the camera. */
    private static final float WIND_EASE = 2.5f;
    private boolean blowing;
    private float lastSeconds;
    private float lastX;
    private float lastZ;
    private float windX;
    private float windZ;
    private float gustX;
    private float gustZ;

    PlantRenderer() {
        FloatArray model = new FloatArray(1 << 14);
        for (int kind = 0; kind < Plants.KINDS; kind++) {
            first[kind] = model.size / VERTEX_FLOATS;
            buildModel(kind, model);
            count[kind] = model.size / VERTEX_FLOATS - first[kind];
            instances[kind] = new FloatArray(1024);
        }
        FloatBuffer data = BufferUtils.createFloatBuffer(model.size);
        data.put(model.items, 0, model.size).flip();
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, modelVbo);
        glBufferData(GL_ARRAY_BUFFER, data, GL_STATIC_DRAW);
        int stride = VERTEX_FLOATS * Float.BYTES;
        glVertexAttribPointer(0, 3, GL_FLOAT, false, stride, 0L);
        glVertexAttribPointer(1, 1, GL_FLOAT, false, stride, 3L * Float.BYTES);
        glVertexAttribPointer(2, 3, GL_FLOAT, false, stride, 4L * Float.BYTES);
        glVertexAttribPointer(3, 1, GL_FLOAT, false, stride, 7L * Float.BYTES);
        for (int a = 0; a < 6; a++) {
            glEnableVertexAttribArray(a);
        }
        glVertexAttribDivisor(4, 1);
        glVertexAttribDivisor(5, 1);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glBindVertexArray(0);
    }

    /** Clears the instances gathered for the last frame. */
    void beginGather() {
        for (FloatArray list : instances) {
            list.clear();
        }
    }

    /**
     * Adds a chunk's plants that lie within range; {@code ox, oy, oz} is the chunk's origin minus
     * the camera's position.
     */
    void gather(int[] plants, float ox, float oy, float oz) {
        float r2 = RADIUS * RADIUS;
        for (int plant : plants) {
            float x = ox + Plants.x(plant) + 0.5f;
            float y = oy + Plants.y(plant) + 1f;
            float z = oz + Plants.z(plant) + 0.5f;
            if (x * x + y * y + z * z > r2) {
                continue;
            }
            FloatArray list = instances[Plants.kind(plant)];
            list.add(x, y, z, Plants.seed(plant));
            list.add(Plants.dark(plant));
        }
    }

    /** Adds one that grows on something that moves; its place is from the camera. */
    void gather(float x, float y, float z, int kind, int dark, int seed) {
        if (x * x + y * y + z * z <= RADIUS * RADIUS) {
            instances[kind].add(x, y, z, seed);
            instances[kind].add(dark);
        }
    }

    /**
     * Moves the wind on to this frame's time: eases it towards the wind at the camera and carries
     * the gusts along with it. After a jump (first frame, the clock set, a teleport) it starts
     * afresh, so a held picture depends only on its time and place.
     */
    private void blow(Camera camera, float seconds, float x, float z) {
        float dt = seconds - lastSeconds;
        boolean moved = Math.hypot(camera.position.x - lastX, camera.position.z - lastZ) > 16f;
        lastSeconds = seconds;
        lastX = camera.position.x;
        lastZ = camera.position.z;
        if (!blowing || dt < 0f || dt > 1f || moved) {
            blowing = true;
            windX = x;
            windZ = z;
            if (dt == 0f) {
                gustX = gustZ = 0f;
            }
            return;
        }
        float k = 1f - (float) Math.exp(-dt / WIND_EASE);
        windX += (x - windX) * k;
        windZ += (z - windZ) * k;
        gustX = (gustX + windX * dt) % GUST_WRAP;
        gustZ = (gustZ + windZ * dt) % GUST_WRAP;
    }

    /** Draws what was gathered. The caller has set up depth testing and culling for opaque terrain. */
    void draw(Camera camera, Atmosphere atmosphere, float seconds, float cameraWindX, float cameraWindZ,
              ShadowMap shadows, boolean shadowsDrawn) {
        blow(camera, seconds, cameraWindX, cameraWindZ);
        int total = 0;
        for (FloatArray list : instances) {
            total += list.size;
        }
        drawn = total / INSTANCE_FLOATS;
        if (total == 0) {
            return;
        }
        if (staging.capacity() < total) {
            staging = BufferUtils.createFloatBuffer(Integer.highestOneBit(total) * 2);
        }
        staging.clear();
        for (FloatArray list : instances) {
            staging.put(list.items, 0, list.size);
        }
        staging.flip();
        shader.use();
        glUniformMatrix4fv(uViewProj, false, camera.viewProjection.val);
        glUniform3f(uCamera, camera.position.x, camera.position.y, camera.position.z);
        glUniform1f(uRadius, RADIUS);
        glUniform2f(uWind, windX, windZ);
        glUniform2f(uGusts, gustX, gustZ);
        uniforms.set(atmosphere, seconds, shadows, shadowsDrawn);
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, instanceVbo);
        glBufferData(GL_ARRAY_BUFFER, staging, GL_STREAM_DRAW);
        // Thin blades are seen from both sides.
        glDisable(GL_CULL_FACE);
        int stride = INSTANCE_FLOATS * Float.BYTES;
        long offset = 0;
        for (int kind = 0; kind < Plants.KINDS; kind++) {
            int n = instances[kind].size / INSTANCE_FLOATS;
            if (n > 0) {
                glVertexAttribPointer(4, 4, GL_FLOAT, false, stride, offset);
                glVertexAttribPointer(5, 1, GL_FLOAT, false, stride, offset + 4L * Float.BYTES);
                glUniform1i(uGrassMaterial, kind == Plants.MOSS_TUFT ? VoxelType.MOSS.ordinal() : VoxelType.GRASS.ordinal());
                glDrawArraysInstanced(GL_TRIANGLES, first[kind], count[kind], n);
            }
            offset += (long) instances[kind].size * Float.BYTES;
        }
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glBindVertexArray(0);
    }

    void dispose() {
        glDeleteBuffers(modelVbo);
        glDeleteBuffers(instanceVbo);
        glDeleteVertexArrays(vao);
        shader.dispose();
    }

    // ------------------------------------------------------------------
    // Models: boxes in texels, centred on the block's top
    // ------------------------------------------------------------------

    private static void buildModel(int kind, FloatArray out) {
        Random random = new Random(1000L + kind * 7919L);
        switch (kind) {
            case Plants.GRASS_SHORT -> blades(out, random, 9, 2, 6, 5);
            case Plants.GRASS_TALL -> blades(out, random, 12, 4, 11, 6);
            case Plants.GRASS_SPARSE -> blades(out, random, 4, 2, 5, 4);
            case Plants.MOSS_TUFT -> blades(out, random, 22, 1, 2, 7);
            default -> flower(out, random, kind);
        }
    }

    /** {@code n} blades from {@code minH} to {@code maxH} texels tall, spread up to {@code spread} texels from the centre. */
    private static void blades(FloatArray out, Random random, int n, int minH, int maxH, int spread) {
        for (int b = 0; b < n; b++) {
            int x = random.nextInt(2 * spread + 1) - spread;
            int z = random.nextInt(2 * spread + 1) - spread;
            int h = minH + random.nextInt(maxH - minH + 1);
            // Some blades dry, some darker.
            float pick = random.nextFloat();
            float r = 1f, g = 1f, bl = 1f;
            if (pick < 0.15f) {
                r = 1.25f;
                g = 1.12f;
                bl = 0.55f;
            } else if (pick < 0.30f) {
                r = g = bl = 0.85f;
            }
            blade(out, x, z, h, random, r, g, bl);
        }
    }

    /** A blade: a column of cubes leaning one texel every few, darker at the root. */
    private static void blade(FloatArray out, int x, int z, int h, Random random, float r, float g, float b) {
        int dx = random.nextInt(3) - 1;
        int dz = random.nextInt(3) - 1;
        int every = 2 + random.nextInt(3);
        int y = 0;
        while (y < h) {
            int top = Math.min(h, y + every);
            float shadeLow = 0.70f + 0.50f * y / h;
            float shadeHigh = 0.70f + 0.50f * top / h;
            box(out, x, y, z, x + 1, top, z + 1, r, g, b, shadeLow, shadeHigh, true);
            y = top;
            x += dx;
            z += dz;
        }
    }

    private static void flower(FloatArray out, Random random, int kind) {
        float[] petal = switch (kind) {
            case Plants.FLOWER_YELLOW -> new float[]{0.95f, 0.78f, 0.18f};
            case Plants.FLOWER_WHITE -> new float[]{0.92f, 0.92f, 0.88f};
            default -> new float[]{0.62f, 0.38f, 0.80f};
        };
        float[] middle = kind == Plants.FLOWER_WHITE ? new float[]{0.95f, 0.80f, 0.25f} : new float[]{0.55f, 0.40f, 0.18f};
        blades(out, random, 4, 2, 4, 4);
        // Two or three stems with a head each.
        int heads = 2 + random.nextInt(2);
        for (int f = 0; f < heads; f++) {
            int x = random.nextInt(9) - 4;
            int z = random.nextInt(9) - 4;
            int h = 5 + random.nextInt(4);
            box(out, x, 0, z, x + 1, h, z + 1, 0.85f, 1f, 0.85f, 0.6f, 1f, true);
            // Petals round a middle.
            box(out, x - 1, h, z, x + 2, h + 1, z + 1, petal[0], petal[1], petal[2], 1f, 1f, false);
            box(out, x, h, z - 1, x + 1, h + 1, z + 2, petal[0], petal[1], petal[2], 1f, 1f, false);
            box(out, x, h + 1, z, x + 1, h + 2, z + 1, middle[0], middle[1], middle[2], 1f, 1f, false);
        }
    }

    /**
     * A box from texel (x0, y0, z0) to (x1, y1, z1), without its bottom. {@code grass}: the colour
     * tints the grass's; otherwise it is the colour. Shade runs from {@code shadeLow} at its bottom
     * to {@code shadeHigh} at its top.
     */
    private static void box(FloatArray out, int x0, int y0, int z0, int x1, int y1, int z1,
                            float r, float g, float b, float shadeLow, float shadeHigh, boolean grass) {
        float ax = x0 * T, ay = y0 * T, az = z0 * T, bx = x1 * T, by = y1 * T, bz = z1 * T;
        float gr = grass ? 1f : 0f;
        // +x, -x, +y, +z, -z (no bottom)
        quad(out, 0, bx, ay, az, bx, ay, bz, bx, by, bz, bx, by, az, r, g, b, shadeLow, shadeHigh, gr);
        quad(out, 1, ax, ay, bz, ax, ay, az, ax, by, az, ax, by, bz, r, g, b, shadeLow, shadeHigh, gr);
        quad(out, 2, ax, by, az, bx, by, az, bx, by, bz, ax, by, bz, r, g, b, shadeHigh, shadeHigh, gr);
        quad(out, 4, bx, ay, bz, ax, ay, bz, ax, by, bz, bx, by, bz, r, g, b, shadeLow, shadeHigh, gr);
        quad(out, 5, ax, ay, az, bx, ay, az, bx, by, az, ax, by, az, r, g, b, shadeLow, shadeHigh, gr);
    }

    /** Two triangles; corners 0 and 1 at the bottom (shadeLow), 2 and 3 at the top (shadeHigh). */
    private static void quad(FloatArray out, int normal,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3,
                             float r, float g, float b, float shadeLow, float shadeHigh, float grass) {
        float[][] c = {{x0, y0, z0}, {x1, y1, z1}, {x2, y2, z2}, {x3, y3, z3}};
        int[] order = {0, 1, 2, 0, 2, 3};
        for (int i : order) {
            float shade = i < 2 ? shadeLow : shadeHigh;
            out.add(c[i][0], c[i][1], c[i][2], normal);
            out.add(r * shade, g * shade, b * shade, grass);
        }
    }
}
