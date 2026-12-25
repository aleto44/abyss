package com.example.abyss.render;

import com.badlogic.gdx.utils.BufferUtils;

import java.nio.FloatBuffer;

import static org.lwjgl.opengl.GL33.*;

/** Draws {@link Sheets}: after all else, since what is round a picture on one is seen through. */
final class SheetRenderer {

    private static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec3 a_pos;
            layout(location = 1) in vec3 a_normal;
            layout(location = 2) in vec2 a_uv;
            layout(location = 3) in vec4 a_colour;
            uniform mat4 u_viewProj;
            uniform vec3 u_camera;
            centroid out vec3 v_rel;
            centroid out vec3 v_world;
            centroid out vec3 v_normal;
            centroid out vec2 v_uv;
            centroid out vec4 v_colour;
            void main() {
                gl_Position = u_viewProj * vec4(a_pos, 1.0);
                v_rel = a_pos;
                v_world = u_camera + a_pos;
                v_normal = a_normal;
                v_uv = a_uv;
                v_colour = a_colour;
            }
            """;

    private static final String FRAGMENT = WorldShaders.COMMON + """
            centroid in vec3 v_rel;
            centroid in vec3 v_world;
            centroid in vec3 v_normal;
            centroid in vec2 v_uv;
            centroid in vec4 v_colour;
            uniform sampler2D u_picture;
            uniform float u_open;
            uniform vec2 u_bright; // at the least, and at the most
            out vec4 fragColor;
            void main() {
                vec4 c = texture(u_picture, v_uv) * v_colour;
                if (c.a < 0.02) {
                    discard;
                }
                vec3 n = normalize(v_normal);
                float dist = length(v_rel);
                vec3 light = lightAt(v_world, n, 1.0, u_open, shadowsAt(v_rel, n, dist));
                float bright = max(max(light.r, light.g), light.b);
                light *= min(1.0, u_bright.y / max(bright, 1e-3));
                // Not lit from the front, it is a little darker where it turns away.
                light = max(light, vec3(u_bright.x * (0.72 + 0.28 * abs(dot(n, normalize(v_rel))))));
                fragColor = vec4(c.rgb * light, c.a);
            }
            """;

    private static final int PICTURE_UNIT = 0;

    private final GlShader shader = new GlShader(VERTEX, FRAGMENT);
    private final WorldUniforms uniforms = new WorldUniforms(shader);
    private final int uViewProj = shader.uniform("u_viewProj");
    private final int uCamera = shader.uniform("u_camera");
    private final int uPicture = shader.uniform("u_picture");
    private final int uOpen = shader.uniform("u_open");
    private final int uBright = shader.uniform("u_bright");
    private final int vao = glGenVertexArrays();
    private final int vbo = glGenBuffers();
    private FloatBuffer staging = BufferUtils.newFloatBuffer(1 << 14);

    SheetRenderer() {
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        int stride = Sheets.CORNER * 4;
        int[] sizes = {3, 3, 2, 4};
        int from = 0;
        for (int i = 0; i < sizes.length; i++) {
            glEnableVertexAttribArray(i);
            glVertexAttribPointer(i, sizes[i], GL_FLOAT, false, stride, from * 4L);
            from += sizes[i];
        }
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glBindVertexArray(0);
    }

    void draw(Sheets s, Camera camera, Atmosphere atmosphere, float time, ShadowMap shadows, boolean shadowsDrawn) {
        var all = s.all();
        if (s.count == 0) {
            return;
        }
        int floats = s.count * Sheets.CORNER;
        if (staging.capacity() < floats) {
            staging = BufferUtils.newFloatBuffer(floats * 2);
        }
        staging.clear();
        staging.put(s.corners, 0, floats).flip();
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, staging, GL_STREAM_DRAW);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        shader.use();
        uniforms.set(atmosphere, time, shadows, shadowsDrawn);
        glUniformMatrix4fv(uViewProj, false, camera.viewProjection.val);
        glUniform3f(uCamera, camera.position.x, camera.position.y, camera.position.z);
        glUniform1i(uPicture, PICTURE_UNIT);
        glEnable(GL_DEPTH_TEST);
        glDepthFunc(camera.depthFunc());
        glDepthMask(true);
        glDisable(GL_CULL_FACE);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glBindVertexArray(vao);
        for (Sheets.Sheet one : all) {
            one.picture().bind(PICTURE_UNIT);
            glUniform1f(uOpen, one.open());
            glUniform2f(uBright, one.least(), one.most());
            glDrawArrays(GL_TRIANGLES, one.from(), one.to() - one.from());
        }
        glBindVertexArray(0);
        glDisable(GL_BLEND);
        glBindTexture(GL_TEXTURE_2D, 0);
    }

    void dispose() {
        shader.dispose();
        glDeleteBuffers(vbo);
        glDeleteVertexArrays(vao);
    }
}
