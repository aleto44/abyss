package com.example.abyss.render;

import com.example.abyss.world.air.Air;
import com.example.abyss.world.power.Debris;
import com.example.abyss.world.power.Powers;
import org.lwjgl.BufferUtils;

import java.nio.FloatBuffer;
import java.util.List;

import static org.lwjgl.opengl.GL33.*;

/**
 * Draws what destruction throws into the air ({@link Debris}) and the boulder being carried
 * ({@link Powers#carried}): one instanced cube each, turned its own way, with its material's surface
 * pattern at the size it has on a block ({@link WorldShaders#PATTERNS}), in the world's light. They cast no shadows.
 */
final class DebrisRenderer {

    private static final int INSTANCE_FLOATS = 12;

    private static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec4 i_place; // from the camera; w half its width
            layout(location = 1) in vec4 i_turn;  // a quaternion
            layout(location = 2) in vec4 i_look;  // material, texels across, seed, how open it is

            uniform mat4 u_viewProj;
            uniform vec3 u_camera;

            centroid out vec3 v_rel;
            centroid out vec3 v_world;
            centroid out vec3 v_texel;
            flat out vec3 v_face;
            flat out vec4 v_turn;
            flat out vec4 v_look;
            centroid out float v_dist;

            const vec3 NORMALS[6] = vec3[](vec3(1, 0, 0), vec3(-1, 0, 0), vec3(0, 1, 0), vec3(0, -1, 0), vec3(0, 0, 1), vec3(0, 0, -1));
            const vec2 SQUARE[6] = vec2[](vec2(-1, -1), vec2(1, -1), vec2(1, 1), vec2(-1, -1), vec2(1, 1), vec2(-1, 1));

            void main() {
                vec3 n = NORMALS[gl_VertexID / 6];
                vec2 c = SQUARE[gl_VertexID % 6];
                // Both ways round on the far sides, so every face is wound to be seen from outside.
                vec3 corner = n + n.yzx * c.y + abs(n.zxy) * c.x;
                vec3 turned = corner + 2.0 * cross(i_turn.xyz, cross(i_turn.xyz, corner) + i_turn.w * corner);
                vec3 rel = i_place.xyz + turned * i_place.w;
                gl_Position = u_viewProj * vec4(rel, 1.0);
                v_rel = rel;
                v_world = u_camera + rel;
                v_texel = (corner * 0.5 + 0.5) * i_look.y;
                v_face = n;
                v_turn = i_turn;
                v_look = i_look;
                v_dist = length(rel);
            }
            """;

    private static final String FRAGMENT = WorldShaders.COMMON + WorldShaders.PATTERNS + """
            centroid in vec3 v_rel;
            centroid in vec3 v_world;
            centroid in vec3 v_texel;
            flat in vec3 v_face;
            flat in vec4 v_turn;
            flat in vec4 v_look;
            centroid in float v_dist;
            out vec4 fragColor;

            vec3 turn(vec3 v) {
                return v + 2.0 * cross(v_turn.xyz, cross(v_turn.xyz, v) + v_turn.w * v);
            }

            void main() {
                int material = int(v_look.x + 0.5);
                int kind = PATTERN[material];
                vec3 base = u_materials[material].rgb;
                vec3 albedo = base;
                vec3 n = v_face;
                bool top = abs(n.y) > 0.5;
                vec3 t = abs(n.x) > 0.5 ? vec3(0, 0, 1) : vec3(1, 0, 0);
                vec3 b = top ? vec3(0, 0, 1) : vec3(0, 1, 0);
                vec2 uv = vec2(dot(v_texel, t), dot(v_texel, b));
                // As on terrain (WorldShaders.FRAGMENT): the pattern fades where texels get smaller than pixels.
                vec2 fw = fwidth(uv);
                float foot = max(max(fw.x, fw.y), 1e-4);
                g_fine = 1.0 - smoothstep(0.6, 1.5, foot);
                float detail = min(1.0, 3.0 / foot) * (1.0 - smoothstep(8.0, 24.0, foot));
                vec3 normal = n;
                if (detail > 0.0 && kind != P_PLAIN) {
                    vec2 q = min(floor(uv), v_look.y - 1.0) + v_look.z * vec2(7.0, 13.0)
                            + dot(n, vec3(1.0, 2.0, 3.0)) * vec2(17.0, 31.0);
                    // Only a whole block of grass has dirt sides; a clod of it is grass all round.
                    bool side = !top && (kind != P_GRASS || v_look.y > 15.0);
                    float h = texelHeight(kind, q, side);
                    albedo = mix(base, texelColor(kind, base, q, h, side, v_look.y - 1.0 - floor(v_texel.y)), detail);
                    float du = texelHeight(kind, q + vec2(1, 0), side) - texelHeight(kind, q - vec2(1, 0), side);
                    float dv = texelHeight(kind, q + vec2(0, 1), side) - texelHeight(kind, q - vec2(0, 1), side);
                    normal = normalize(n - bumpOf(kind) * detail * (du * t + dv * b));
                }
                // The broad patches of the ground it came from, so it matches it.
                float grain = 0.80 + 0.30 * vnoise(v_world.xz / 41.0) + 0.10 * vnoise(v_world.xz / 11.0);
                albedo = mix(albedo, albedo * vec3(1.10, 1.0, 0.72), vnoise(v_world.xz / 97.0 + 17.0));
                grain *= 0.92 + 0.16 * hash2(vec2(v_look.z, 3.7));
                vec3 light = lightAt(v_world, turn(normal), 1.0, v_look.w, shadowsAt(v_rel, turn(n), v_dist));
                fragColor = vec4(throughAir(albedo * grain * light, v_world, v_rel, v_dist), 1.0);
            }
            """;

    private final GlShader shader = new GlShader(VERTEX, FRAGMENT);
    private final WorldUniforms uniforms = new WorldUniforms(shader);
    private final int uViewProj = shader.uniform("u_viewProj");
    private final int uCamera = shader.uniform("u_camera");
    private final int vao = glGenVertexArrays();
    private final int vbo = glGenBuffers();
    private FloatBuffer data = BufferUtils.createFloatBuffer(512 * INSTANCE_FLOATS);

    DebrisRenderer() {
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        int stride = INSTANCE_FLOATS * Float.BYTES;
        for (int i = 0; i < INSTANCE_FLOATS / 4; i++) {
            glVertexAttribPointer(i, 4, GL_FLOAT, false, stride, (long) i * 4 * Float.BYTES);
            glEnableVertexAttribArray(i);
            glVertexAttribDivisor(i, 1);
        }
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glBindVertexArray(0);
    }

    /** Draws them, solid. The caller has set up depth testing and writing. */
    void draw(Camera camera, Atmosphere atmosphere, Air air, Powers powers, ShadowMap shadows, boolean shadowsDrawn) {
        List<Debris.Piece> pieces = powers.debris().pieces();
        List<Powers.Carried> carried = powers.carried();
        List<Debris.Piece> beyond = powers.debris().beyond();
        int count = pieces.size() + beyond.size() + carried.size();
        for (com.example.abyss.world.power.Fell f : powers.fell()) {
            count += f.seen().size();
        }
        if (count == 0) {
            return;
        }
        if (data.capacity() < count * INSTANCE_FLOATS) {
            data = BufferUtils.createFloatBuffer(Integer.highestOneBit(count) * 2 * INSTANCE_FLOATS);
        }
        data.clear();
        int k = 0;
        put(pieces, camera);
        put(beyond, camera);
        for (Powers.Carried c : carried) {
            data.put(powers.heldX() + c.dx() - camera.position.x).put(powers.heldY() + c.dy() - camera.position.y)
                    .put(powers.heldZ() + c.dz() - camera.position.z).put(c.cubes() == null ? 0.5f : 0.3f);
            data.put(0f).put(0f).put(0f).put(1f);
            data.put(c.type().id()).put(16f).put(k++).put(1f);
        }
        for (com.example.abyss.world.power.Fell f : powers.fell()) {
            put(f, camera);
        }
        data.flip();
        shader.use();
        glUniformMatrix4fv(uViewProj, false, camera.viewProjection.val);
        glUniform3f(uCamera, camera.position.x, camera.position.y, camera.position.z);
        uniforms.set(atmosphere, air.drawTime(), shadows, shadowsDrawn);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, data, GL_STREAM_DRAW);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glBindVertexArray(vao);
        glDrawArraysInstanced(GL_TRIANGLES, 0, 36, count);
        glBindVertexArray(0);
    }

    private void put(List<Debris.Piece> pieces, Camera camera) {
        for (Debris.Piece p : pieces) {
            data.put((float) (p.x - camera.position.x)).put((float) (p.y - camera.position.y))
                    .put((float) (p.z - camera.position.z)).put(p.half);
            data.put(p.qx).put(p.qy).put(p.qz).put(p.qw);
            data.put(p.type.id()).put(p.texels).put(p.seed).put(p.open);
        }
    }

    /** What comes down in one piece: all of it turned the same way, round the same point. */
    private void put(com.example.abyss.world.power.Fell f, Camera camera) {
        float[] q = f.turn();
        float ox = (float) (f.x - camera.position.x);
        float oy = (float) (f.y - camera.position.y);
        float oz = (float) (f.z - camera.position.z);
        for (com.example.abyss.world.power.Fell.Seen s : f.seen()) {
            // v + 2 q x (q x v + w v)
            float cx = q[1] * s.z() - q[2] * s.y() + q[3] * s.x();
            float cy = q[2] * s.x() - q[0] * s.z() + q[3] * s.y();
            float cz = q[0] * s.y() - q[1] * s.x() + q[3] * s.z();
            data.put(ox + s.x() + 2 * (q[1] * cz - q[2] * cy)).put(oy + s.y() + 2 * (q[2] * cx - q[0] * cz)).put(oz + s.z() + 2 * (q[0] * cy - q[1] * cx)).put(s.half());
            data.put(q[0]).put(q[1]).put(q[2]).put(q[3]);
            data.put(s.type().id()).put(s.half() * 32).put(s.seed()).put(1f);
        }
    }

    void dispose() {
        glDeleteBuffers(vbo);
        glDeleteVertexArrays(vao);
        shader.dispose();
    }
}
