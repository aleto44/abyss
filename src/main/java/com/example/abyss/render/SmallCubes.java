package com.example.abyss.render;

import org.lwjgl.BufferUtils;

import java.nio.FloatBuffer;

import static org.lwjgl.opengl.GL33.*;

/**
 * Small plain cubes that are in the world and not of it: the edge of a dark ({@link DarkBall}), and what the Early Map says will stand somewhere. They are
 * gathered anew each frame, and drawn over the finished scene, each behind whatever is nearer. They stand straight and have the colour they are given,
 * a little darker on their sides and undersides.
 */
public final class SmallCubes {

    private static final int FLOATS = 8;

    private static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec4 i_place; // from the camera; w half its width
            layout(location = 1) in vec4 i_colour;
            uniform mat4 u_viewProj;
            flat out vec4 v_colour;

            const vec3 NORMALS[6] = vec3[](vec3(1, 0, 0), vec3(-1, 0, 0), vec3(0, 1, 0), vec3(0, -1, 0), vec3(0, 0, 1), vec3(0, 0, -1));
            const vec2 SQUARE[6] = vec2[](vec2(-1, -1), vec2(1, -1), vec2(1, 1), vec2(-1, -1), vec2(1, 1), vec2(-1, 1));

            void main() {
                vec3 n = NORMALS[gl_VertexID / 6];
                vec2 c = SQUARE[gl_VertexID % 6];
                // The three sides that face away are left out, so nothing shows through itself.
                bool away = dot(i_place.xyz + n * i_place.w, n) >= 0.0;
                vec3 at = i_place.xyz + (n + n.yzx * c.x + abs(n.zxy) * c.y) * i_place.w;
                gl_Position = away ? vec4(0.0) : u_viewProj * vec4(at, 1.0);
                v_colour = vec4(i_colour.rgb * (n.y > 0.5 ? 1.0 : n.y < -0.5 ? 0.55 : abs(n.x) > 0.5 ? 0.80 : 0.70), i_colour.a);
            }
            """;

    private static final String FRAGMENT = """
            #version 330 core
            flat in vec4 v_colour;
            out vec4 fragColor;

            void main() {
                fragColor = v_colour;
            }
            """;

    private float[] data = new float[1024 * FLOATS];
    private int count;
    /** Made when there is something to draw for the first time. */
    private GlShader shader;
    private int uViewProj;
    private int vao;
    private int vbo;
    private FloatBuffer room = BufferUtils.createFloatBuffer(0);

    public void clear() {
        count = 0;
    }

    public int count() {
        return count;
    }

    /** Adds one: where its middle is from the camera, half its width, its colour, and how much of it covers what is behind it. */
    public void put(float x, float y, float z, float half, float r, float g, float b, float a) {
        int at = count * FLOATS;
        if (at == data.length) {
            data = java.util.Arrays.copyOf(data, data.length * 2);
        }
        data[at] = x;
        data[at + 1] = y;
        data[at + 2] = z;
        data[at + 3] = half;
        data[at + 4] = r;
        data[at + 5] = g;
        data[at + 6] = b;
        data[at + 7] = a;
        count++;
    }

    /** One number of one cube, in the order they are given in: for tests. */
    float at(int cube, int number) {
        return data[cube * FLOATS + number];
    }

    /** Draws them over the scene. Where they are close together the nearer ones hide the others, so many in a row don't add up to a wall of colour. */
    public void draw(Camera camera) {
        if (count == 0) {
            return;
        }
        if (shader == null) {
            make();
        }
        int floats = count * FLOATS;
        if (room.capacity() < floats) {
            room = BufferUtils.createFloatBuffer(data.length);
        }
        room.clear();
        room.put(data, 0, floats).flip();
        glEnable(GL_DEPTH_TEST);
        glDepthFunc(camera.depthFunc());
        glDepthMask(true);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        boolean culls = glIsEnabled(GL_CULL_FACE);
        glDisable(GL_CULL_FACE);
        shader.use();
        glUniformMatrix4fv(uViewProj, false, camera.viewProjection.val);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, room, GL_STREAM_DRAW);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glBindVertexArray(vao);
        // How near the nearest are comes first, so that only those are seen, whatever order they are in.
        glColorMask(false, false, false, false);
        glDrawArraysInstanced(GL_TRIANGLES, 0, 36, count);
        glColorMask(true, true, true, true);
        glDrawArraysInstanced(GL_TRIANGLES, 0, 36, count);
        glBindVertexArray(0);
        glDisable(GL_BLEND);
        if (culls) {
            glEnable(GL_CULL_FACE);
        }
    }

    private void make() {
        shader = new GlShader(VERTEX, FRAGMENT);
        uViewProj = shader.uniform("u_viewProj");
        vao = glGenVertexArrays();
        vbo = glGenBuffers();
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        for (int i = 0; i < 2; i++) {
            glVertexAttribPointer(i, 4, GL_FLOAT, false, FLOATS * Float.BYTES, i * 4L * Float.BYTES);
            glEnableVertexAttribArray(i);
            glVertexAttribDivisor(i, 1);
        }
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glBindVertexArray(0);
    }

    public void dispose() {
        if (shader != null) {
            glDeleteBuffers(vbo);
            glDeleteVertexArrays(vao);
            shader.dispose();
        }
    }
}
