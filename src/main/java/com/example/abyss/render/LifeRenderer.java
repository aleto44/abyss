package com.example.abyss.render;

import com.example.abyss.life.Figure;
import com.example.abyss.life.Stage;
import org.lwjgl.BufferUtils;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import static org.lwjgl.opengl.GL33.*;

/**
 * Draws what is on a {@link Stage}: people, animals and what they carry. Every figure of one kind and one size of cube
 * is drawn in one call; a vertex knows which joint it moves with, and the joints' matrices lie in a buffer the shader
 * reads. Colours are flat, from a table with a row per look, each cube a shade off its neighbours; the light, the
 * shadows and the air are the terrain's ({@link WorldShaders#COMMON}), and they cast shadows.
 */
final class LifeRenderer {

    private static final int JOINT_UNIT = 7;
    private static final int COLOUR_UNIT = 8;

    /** Reads a vertex and its joint; {@code rel} is where it is from the camera. */
    private static final String PLACE = """
            layout(location = 0) in vec4 a_pos;
            layout(location = 1) in vec4 a_data;
            layout(location = 2) in vec4 i_who; // first joint, colours, openness, light of its own or, below 0, how far faded
            uniform samplerBuffer u_joints;
            uniform vec4 u_mesh; // origin, cube
            vec4 j0, j1, j2;
            vec3 place() {
                int j = (int(i_who.x) + int(a_data.z)) * 3;
                j0 = texelFetch(u_joints, j);
                j1 = texelFetch(u_joints, j + 1);
                j2 = texelFetch(u_joints, j + 2);
                vec4 p = vec4(u_mesh.xyz + a_pos.xyz * u_mesh.w, 1.0);
                return vec3(dot(j0, p), dot(j1, p), dot(j2, p));
            }
            """;

    private static final String VERTEX = "#version 330 core\n" + PLACE + """
            uniform mat4 u_viewProj;
            uniform vec3 u_camera;
            out vec3 v_rel;
            out vec3 v_world;
            out vec3 v_normal;
            out vec3 v_cell;
            out float v_ao;
            out float v_open;
            out float v_least;
            out float v_dist;
            flat out ivec2 v_colour;
            const vec3 NORMALS[6] = vec3[](
                vec3(1, 0, 0), vec3(-1, 0, 0), vec3(0, 1, 0),
                vec3(0, -1, 0), vec3(0, 0, 1), vec3(0, 0, -1));
            void main() {
                vec3 rel = place();
                vec3 n = NORMALS[int(a_pos.w)];
                gl_Position = u_viewProj * vec4(rel, 1.0);
                v_rel = rel;
                v_world = u_camera + rel;
                vec3 turned = vec3(dot(j0.xyz, n), dot(j1.xyz, n), dot(j2.xyz, n));
                v_normal = turned / max(1e-6, length(turned));
                v_cell = a_pos.xyz - 0.5 * n;
                v_ao = a_data.y / 3.0;
                v_open = i_who.z;
                v_least = i_who.w;
                v_dist = length(rel);
                v_colour = ivec2(int(a_data.x), int(i_who.y));
            }
            """;

    private static final String FRAGMENT = WorldShaders.COMMON + """
            in vec3 v_rel;
            in vec3 v_world;
            in vec3 v_normal;
            in vec3 v_cell;
            in float v_ao;
            in float v_open;
            in float v_least;
            in float v_dist;
            flat in ivec2 v_colour;
            uniform sampler2D u_colours;
            out vec4 fragColor;
            void main() {
                vec4 c = texelFetch(u_colours, v_colour, 0);
                vec3 albedo = c.rgb * (0.82 + 0.3 * c.rgb); // about as bright as the blocks' colours
                // Each cube a shade of its own, until they are too small to tell apart.
                float grain = hash(floor(v_cell)) - 0.5;
                albedo *= 1.0 + 0.16 * grain * (1.0 - smoothstep(10.0, 28.0, v_dist));
                float ao = mix(0.55, 1.0, v_ao);
                vec3 light = lightAt(v_world, normalize(v_normal), ao, v_open, shadowsAt(v_rel, v_normal, v_dist));
                light = max(light, vec3(v_least * ao * (0.45 + 0.55 * abs(dot(normalize(v_normal), normalize(v_rel))))));
                vec3 colour = albedo * mix(light, vec3(2.2), c.a);
                fragColor = vec4(throughAir(colour, v_world, v_rel, v_dist), 1.0);
            }
            """;

    /**
     * The same for who is fading, right before the camera: a screen door, with more holes the further they have. Apart from
     * the other, because a shader that can discard loses the early depth test.
     */
    private static final String FADING = FRAGMENT.replace("out vec4 fragColor;", """
            uniform vec4 u_mesh;
            out vec4 fragColor;""").replace("vec4 c = texelFetch(u_colours, v_colour, 0);", """
            const float DOOR[16] = float[](
                    0.0, 8.0, 2.0, 10.0, 12.0, 4.0, 14.0, 6.0, 3.0, 11.0, 1.0, 9.0, 15.0, 7.0, 13.0, 5.0);
                ivec2 cell = ivec2(gl_FragCoord.xy) & 3;
                if (v_least > -1.5 && -v_least > (DOOR[cell.y * 4 + cell.x] + 0.5) / 16.0) {
                    discard;
                }
                vec4 c = texelFetch(u_colours, v_colour, 0);
                if (v_least < -1.5) {
                    // Made as far as this: cube by cube from the heart outwards, blood where it goes on, and blood in it.
                    float made = -v_least - 2.0;
                    vec3 cube = floor(v_cell);
                    vec3 off = u_mesh.xyz + (cube + 0.5) * u_mesh.w - vec3(0.0, 38.0, 1.0);
                    float g = min(0.97, length(off * vec3(1.25, 1.0, 1.0)) / 41.0 * 0.9 + hash(floor(cube / 3.0)) * 0.1 + hash(cube) * 0.05);
                    float h = hash(cube.yzx + 7.0);
                    vec4 blood = h < 0.45 ? vec4(1.0, 0.23, 0.27, 0.75) : vec4(0.5, 0.06, 0.1, 0.1);
                    if (g > made + 0.13 || g > made && h > 0.13 * (1.0 - (g - made) / 0.13)) {
                        discard;
                    }
                    if (g > made - 0.07 || !gl_FrontFacing) {
                        c = blood;
                    }
                }""");

    private static final String SHADOW_VERTEX = "#version 330 core\n" + PLACE + """
            uniform mat4 u_lightMat;
            void main() {
                gl_Position = u_lightMat * vec4(place(), 1.0);
            }
            """;
    private static final String SHADOW_FRAGMENT = """
            #version 330 core
            void main() {
            }
            """;

    /** What figures are drawn with. */
    private static final class Program {
        final GlShader shader;
        final WorldUniforms uniforms;
        final int uViewProj;
        final int uCamera;
        final int uMesh;
        final int uJoints;
        final int uColours;

        Program(String fragment) {
            shader = new GlShader(VERTEX, fragment);
            uniforms = new WorldUniforms(shader);
            uViewProj = shader.uniform("u_viewProj");
            uCamera = shader.uniform("u_camera");
            uMesh = shader.uniform("u_mesh");
            uJoints = shader.uniform("u_joints");
            uColours = shader.uniform("u_colours");
        }
    }

    private static final class Gpu {
        int vao;
        int vbo;
        int quads;
    }

    private final int indexBuffer;
    private final Program solid = new Program(FRAGMENT);
    private final Program fading = new Program(FADING);
    private final GlShader shadowShader = new GlShader(SHADOW_VERTEX, SHADOW_FRAGMENT);
    private final int sLightMat = shadowShader.uniform("u_lightMat");
    private final int sMesh = shadowShader.uniform("u_mesh");
    private final int sJoints = shadowShader.uniform("u_joints");
    private final Map<Figure, Gpu[]> meshes = new IdentityHashMap<>();
    private final int members = glGenBuffers();
    private final int jointBuffer = glGenBuffers();
    private final int jointTexture = glGenTextures();
    private final int colourTexture = glGenTextures();
    private int coloursUploaded;
    private int colourRows;
    private FloatBuffer staging = BufferUtils.createFloatBuffer(1 << 14);
    /** What was drawn last frame. */
    int drawn;
    long quads;

    LifeRenderer(int indexBuffer) {
        this.indexBuffer = indexBuffer;
        glBindBuffer(GL_TEXTURE_BUFFER, jointBuffer);
        glBufferData(GL_TEXTURE_BUFFER, 1024, GL_STREAM_DRAW);
        glBindTexture(GL_TEXTURE_BUFFER, jointTexture);
        glTexBuffer(GL_TEXTURE_BUFFER, GL_RGBA32F, jointBuffer);
        glBindTexture(GL_TEXTURE_BUFFER, 0);
        glBindBuffer(GL_TEXTURE_BUFFER, 0);
    }

    /**
     * Most meshes sent to the GPU in a frame: a town come to all at once has dozens. Whoever has none yet appears a
     * few frames later.
     */
    int most = Integer.MAX_VALUE;
    private int room;

    /** Sends the frame's figures to the GPU: once, before their shadows and themselves are drawn. */
    void upload(Stage stage) {
        room = most;
        if (stage.batches().isEmpty()) {
            return;
        }
        colours(stage.palettes());
        FloatBuffer data = staging(stage.jointCount() * Stage.JOINT_FLOATS);
        data.put(stage.joints(), 0, stage.jointCount() * Stage.JOINT_FLOATS).flip();
        glBindBuffer(GL_TEXTURE_BUFFER, jointBuffer);
        glBufferData(GL_TEXTURE_BUFFER, data, GL_STREAM_DRAW);
        glBindBuffer(GL_TEXTURE_BUFFER, 0);
        int n = 0;
        for (Stage.Batch b : stage.batches()) {
            n += b.count * 4;
        }
        data = staging(n);
        for (Stage.Batch b : stage.batches()) {
            data.put(b.members, 0, b.count * 4);
        }
        data.flip();
        glBindBuffer(GL_ARRAY_BUFFER, members);
        glBufferData(GL_ARRAY_BUFFER, data, GL_STREAM_DRAW);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
    }

    private FloatBuffer staging(int floats) {
        if (staging.capacity() < floats) {
            staging = BufferUtils.createFloatBuffer(Integer.highestOneBit(floats) * 2);
        }
        staging.clear();
        return staging;
    }

    private void colours(List<int[]> rows) {
        if (rows.size() == coloursUploaded) {
            return;
        }
        glBindTexture(GL_TEXTURE_2D, colourTexture);
        colourRows = Math.max(64, Integer.highestOneBit(rows.size()) * 2);
        ByteBuffer data = BufferUtils.createByteBuffer(Stage.COLOURS * colourRows * 4);
        for (int r = 0; r < rows.size(); r++) {
            int[] row = rows.get(r);
            for (int i = 0; i < row.length; i++) {
                int at = (r * Stage.COLOURS + i) * 4;
                data.put(at, (byte) (row[i] >> 16)).put(at + 1, (byte) (row[i] >> 8)).put(at + 2, (byte) row[i]);
                data.put(at + 3, (byte) ((row[i] >>> 24) * 2));
            }
        }
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, Stage.COLOURS, colourRows, 0, GL_RGBA, GL_UNSIGNED_BYTE, data);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        glBindTexture(GL_TEXTURE_2D, 0);
        coloursUploaded = rows.size();
    }

    /** Its mesh on the GPU, sent there if there is still room for one this frame; else null. */
    private Gpu gpu(Figure figure, int lod) {
        Gpu[] mine = meshes.computeIfAbsent(figure, f -> new Gpu[Figure.LODS]);
        if (mine[lod] != null) {
            return mine[lod];
        }
        if (room-- <= 0) {
            return null;
        }
        Gpu gpu = mine[lod] = new Gpu();
        int[] vertices = figure.mesh(lod).vertices();
        gpu.quads = vertices.length / 8;
        gpu.vao = glGenVertexArrays();
        gpu.vbo = glGenBuffers();
        glBindVertexArray(gpu.vao);
        glBindBuffer(GL_ARRAY_BUFFER, gpu.vbo);
        IntBuffer data = BufferUtils.createIntBuffer(vertices.length);
        data.put(vertices).flip();
        glBufferData(GL_ARRAY_BUFFER, data, GL_STATIC_DRAW);
        glVertexAttribPointer(0, 4, GL_UNSIGNED_BYTE, false, 8, 0L);
        glVertexAttribPointer(1, 4, GL_UNSIGNED_BYTE, false, 8, 4L);
        for (int a = 0; a < 3; a++) {
            glEnableVertexAttribArray(a);
        }
        glVertexAttribDivisor(2, 1);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, indexBuffer);
        return gpu;
    }

    /** Casts their shadows into the cascade being drawn; the shadow map's own program is in use again after. */
    void drawShadows(Stage stage, ShadowMap shadows, int cascade) {
        if (stage.batches().isEmpty() || cascade > 2) {
            return;
        }
        shadowShader.use();
        glUniformMatrix4fv(sLightMat, false, shadows.matrix(cascade));
        glUniform1i(sJoints, JOINT_UNIT);
        bindJoints(jointTexture);
        // What is laid out before the eyes casts none: it is on the screen, not in the world.
        draw(stage, sMesh, (b, i) -> b.members[i + 3] <= 0 && b.members[i + 3] > -1.5f && shadows.touches(cascade, b.at[i], b.at[i + 1], b.at[i + 2], b.at[i + 3]));
        bindJoints(0);
        shadows.shader.use();
    }

    void draw(Stage stage, Camera camera, Atmosphere atmosphere, float seconds, ShadowMap shadows, boolean shadowsDrawn) {
        drawn = 0;
        quads = 0;
        if (stage.batches().isEmpty()) {
            return;
        }
        for (Program p : new Program[]{solid, fading}) {
            boolean fades = p == fading;
            if (fades && stage.batches().stream().noneMatch(b -> b.fades)) {
                continue;
            }
            p.shader.use();
            glUniformMatrix4fv(p.uViewProj, false, camera.viewProjection.val);
            glUniform3f(p.uCamera, camera.position.x, camera.position.y, camera.position.z);
            p.uniforms.set(atmosphere, seconds, shadows, shadowsDrawn);
            glUniform1i(p.uJoints, JOINT_UNIT);
            glUniform1i(p.uColours, COLOUR_UNIT);
            bindJoints(jointTexture);
            glActiveTexture(GL_TEXTURE0 + COLOUR_UNIT);
            glBindTexture(GL_TEXTURE_2D, colourTexture);
            glActiveTexture(GL_TEXTURE0);
            boolean open = fades && stage.batches().stream().anyMatch(b -> b.fades && b.members[3] < -1.5f); // half made, one sees into them
            if (open) {
                glDisable(GL_CULL_FACE);
            }
            quads += draw(stage, p.uMesh, (b, i) -> b.fades == fades && camera.frustum.sphereInFrustum(b.at[i], b.at[i + 1], b.at[i + 2], b.at[i + 3]));
            if (open) {
                glEnable(GL_CULL_FACE);
            }
        }
        drawn = stage.figures();
        glActiveTexture(GL_TEXTURE0 + COLOUR_UNIT);
        glBindTexture(GL_TEXTURE_2D, 0);
        bindJoints(0);
    }

    private static void bindJoints(int texture) {
        glActiveTexture(GL_TEXTURE0 + JOINT_UNIT);
        glBindTexture(GL_TEXTURE_BUFFER, texture);
        glActiveTexture(GL_TEXTURE0);
    }

    private interface Seen {
        boolean test(Stage.Batch batch, int at);
    }

    /** Draws every batch with anyone in it to be seen. */
    private long draw(Stage stage, int uMesh, Seen seen) {
        long offset = 0;
        long total = 0;
        for (Stage.Batch b : stage.batches()) {
            // From the first in sight to the last: they were added by whoever stands together, so few are drawn in vain.
            int from = 0;
            int to = b.count;
            while (from < to && !seen.test(b, from * 4)) {
                from++;
            }
            while (to > from && !seen.test(b, (to - 1) * 4)) {
                to--;
            }
            if (from < to) {
                Gpu gpu = gpu(b.figure, b.lod);
                if (gpu == null) {
                    offset += b.count * 16L;
                    continue;
                }
                Figure.Mesh m = b.figure.mesh(b.lod);
                glBindVertexArray(gpu.vao);
                glBindBuffer(GL_ARRAY_BUFFER, members);
                glVertexAttribPointer(2, 4, GL_FLOAT, false, 16, offset + from * 16L);
                glUniform4f(uMesh, m.originX(), m.originY(), m.originZ(), m.cube());
                for (int q = 0; q < gpu.quads; q += WorldRenderer.MAX_QUADS_PER_CHUNK) {
                    glDrawElementsInstancedBaseVertex(GL_TRIANGLES, Math.min(gpu.quads - q, WorldRenderer.MAX_QUADS_PER_CHUNK) * 6, GL_UNSIGNED_INT, 0L, to - from, q * 4);
                }
                total += (long) gpu.quads * (to - from);
            }
            offset += b.count * 16L;
        }
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glBindVertexArray(0);
        return total;
    }

    void dispose() {
        for (Gpu[] mine : meshes.values()) {
            for (Gpu gpu : mine) {
                if (gpu != null) {
                    glDeleteVertexArrays(gpu.vao);
                    glDeleteBuffers(gpu.vbo);
                }
            }
        }
        glDeleteBuffers(members);
        glDeleteBuffers(jointBuffer);
        glDeleteTextures(jointTexture);
        glDeleteTextures(colourTexture);
        solid.shader.dispose();
        fading.shader.dispose();
        shadowShader.dispose();
    }
}
