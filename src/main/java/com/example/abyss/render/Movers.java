package com.example.abyss.render;

import com.example.abyss.world.mesh.ChunkMeshData;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

import static org.lwjgl.opengl.GL33.*;
import static org.lwjgl.opengl.GL43C.GL_DRAW_INDIRECT_BUFFER;
import static org.lwjgl.opengl.GL43C.glMultiDrawElementsIndirect;

/**
 * Draws what moves, figures ({@link LifeRenderer}) and models ({@link ModelRenderer}), any number of them with one call. They are few beside
 * the chunks, but each is another mesh somewhere else, and most cast shadows into several cascades: a call for each, with all it has to be
 * told, was the most expensive part of a frame in the town.
 * <p>
 * Their meshes lie one after another in one buffer. For each frame it is written down who there is ({@link #someone}) and who of them is drawn
 * in which pass ({@link #order}); that is sent once, before the first ({@link #send}), and a pass then draws its stretch of it ({@link #draw}).
 */
final class Movers {

    /** The texture unit the matrices are bound to. */
    private static final int MATRIX_UNIT = 7;
    static final int MATRIX_FLOATS = 12;
    /** Floats of somebody: attributes 2 and 3. */
    private static final int FLOATS = 8;
    /** Ints of an order: how many indices, how often, from which index, which vertex and whom on. */
    private static final int ORDER = 5;

    /**
     * For a vertex shader: {@code moved} gives where a point of the mesh is from the camera, by one of the matrices of whoever it is, and after
     * it {@code turned} which way a direction is.
     */
    static final String GLSL = """
            layout(location = 2) in vec4 i_who; // its first matrix, and three more for whoever draws it
            layout(location = 3) in vec4 i_mesh; // where the mesh's corner is, and how big its cubes are
            uniform samplerBuffer u_joints;
            const int SKIRT = 11, COLUMNS = 14, ROWS = 7;
            const float TOP = 30.0, APART = 4.8, DEEP = 0.75;
            vec4 j0, j1, j2;
            vec3 moved(vec3 pos, float joint) {
                vec4 p = vec4(i_mesh.xyz + pos * i_mesh.w, 1.0);
                if (int(joint) == SKIRT && fract(i_who.x) > 0.25) {
                    // Cloth that is bent: it goes by the four nodes about it, which are before the first joint (life/Cloth).
                    vec2 on = vec2(p.x == 0.0 && p.z == 0.0 ? 0.0 : atan(p.x * DEEP, p.z) / 6.2831853 * float(COLUMNS), clamp((TOP - p.y) / APART, 0.0, float(ROWS) - 1.001));
                    ivec2 low = ivec2(floor(on));
                    vec2 f = on - vec2(low);
                    j0 = j1 = j2 = vec4(0.0);
                    for (int k = 0; k < 4; k++) {
                        ivec2 to = ivec2(k & 1, k >> 1);
                        float w = (to.x == 1 ? f.x : 1.0 - f.x) * (to.y == 1 ? f.y : 1.0 - f.y);
                        int n = (int(i_who.x) - COLUMNS * ROWS + (low.y + to.y) * COLUMNS + (low.x + to.x + COLUMNS) % COLUMNS) * 3;
                        j0 += w * texelFetch(u_joints, n);
                        j1 += w * texelFetch(u_joints, n + 1);
                        j2 += w * texelFetch(u_joints, n + 2);
                    }
                } else {
                    int j = (int(i_who.x) + int(joint)) * 3;
                    j0 = texelFetch(u_joints, j);
                    j1 = texelFetch(u_joints, j + 1);
                    j2 = texelFetch(u_joints, j + 2);
                }
                return vec3(dot(j0, p), dot(j1, p), dot(j2, p));
            }
            vec3 turned(vec3 way) {
                return vec3(dot(j0.xyz, way), dot(j1.xyz, way), dot(j2.xyz, way));
            }
            """;

    /** Where a mesh lies: from which vertex on, and how many quads. */
    record Mesh(int from, int quads) {
    }

    private final int vao = glGenVertexArrays();
    private int vertices = glGenBuffers();
    private long room = 4 << 20;
    private long used;
    private final int staging = glGenBuffers();
    private final int people = glGenBuffers();
    private final int matrixBuffer = glGenBuffers();
    private final int matrixTexture = glGenTextures();
    /** Whether the card takes a list of orders (OpenGL 4.3); else they are given one by one. */
    private final boolean lists = GL.getCapabilities().OpenGL43;
    private final int orderBuffer = lists ? glGenBuffers() : 0;
    private FloatBuffer matrices = BufferUtils.createFloatBuffer(1 << 14);
    private FloatBuffer who = BufferUtils.createFloatBuffer(1 << 12);
    private IntBuffer orders = BufferUtils.createIntBuffer(1 << 12);

    /** @param indexBuffer of quads */
    Movers(int indexBuffer) {
        glBindVertexArray(vao);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, indexBuffer);
        glBindBuffer(GL_ARRAY_BUFFER, people);
        glVertexAttribPointer(2, 4, GL_FLOAT, false, FLOATS * Float.BYTES, 0L);
        glVertexAttribPointer(3, 4, GL_FLOAT, false, FLOATS * Float.BYTES, 4L * Float.BYTES);
        for (int a = 0; a < 4; a++) {
            glEnableVertexAttribArray(a);
        }
        glVertexAttribDivisor(2, 1);
        glVertexAttribDivisor(3, 1);
        glBindBuffer(GL_ARRAY_BUFFER, vertices);
        glBufferData(GL_ARRAY_BUFFER, room, GL_STATIC_DRAW);
        meshesFrom(vertices);
        glBindBuffer(GL_TEXTURE_BUFFER, matrixBuffer);
        glBufferData(GL_TEXTURE_BUFFER, 1024, GL_STREAM_DRAW);
        glActiveTexture(GL_TEXTURE0 + MATRIX_UNIT);
        glBindTexture(GL_TEXTURE_BUFFER, matrixTexture);
        glTexBuffer(GL_TEXTURE_BUFFER, GL_RGBA32F, matrixBuffer);
        glBindTexture(GL_TEXTURE_BUFFER, 0);
        glActiveTexture(GL_TEXTURE0);
        glBindBuffer(GL_TEXTURE_BUFFER, 0);
    }

    private void meshesFrom(int buffer) {
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, buffer);
        glVertexAttribPointer(0, 4, GL_UNSIGNED_BYTE, false, ChunkMeshData.BYTES_PER_VERTEX, 0L);
        glVertexAttribPointer(1, 4, GL_UNSIGNED_BYTE, false, ChunkMeshData.BYTES_PER_VERTEX, 4L);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glBindVertexArray(0);
    }

    /** Tells a program that has {@link #GLSL} in it where the matrices are. Once, whatever else is in use. */
    static void link(GlShader shader) {
        shader.use();
        glUniform1i(shader.uniform("u_joints"), MATRIX_UNIT);
        glUseProgram(0);
    }

    /** Sends a mesh, in the chunks' format. It stays. */
    Mesh put(int[] mesh) {
        long bytes = (long) mesh.length * Integer.BYTES;
        if (used + bytes > room) {
            grow(Math.max(room * 2, used + bytes));
        }
        int from = (int) (used / ChunkMeshData.BYTES_PER_VERTEX);
        if (bytes > 0) {
            ByteBuffer data = BufferUtils.createByteBuffer((int) bytes);
            data.asIntBuffer().put(mesh);
            glBindBuffer(GL_COPY_READ_BUFFER, staging);
            glBufferData(GL_COPY_READ_BUFFER, data, GL_STREAM_DRAW);
            glBindBuffer(GL_COPY_WRITE_BUFFER, vertices);
            glCopyBufferSubData(GL_COPY_READ_BUFFER, GL_COPY_WRITE_BUFFER, 0, used, bytes);
            used += bytes;
        }
        return new Mesh(from, mesh.length / ChunkMeshData.INTS_PER_QUAD);
    }

    private void grow(long to) {
        int bigger = glGenBuffers();
        glBindBuffer(GL_COPY_WRITE_BUFFER, bigger);
        glBufferData(GL_COPY_WRITE_BUFFER, to, GL_STATIC_DRAW);
        glBindBuffer(GL_COPY_READ_BUFFER, vertices);
        glCopyBufferSubData(GL_COPY_READ_BUFFER, GL_COPY_WRITE_BUFFER, 0, 0, used);
        meshesFrom(bigger);
        glDeleteBuffers(vertices);
        vertices = bigger;
        room = to;
    }

    // ------------------------------------------------------------------ writing down

    /** Nobody, and nothing to draw: for a new frame. */
    void clear() {
        matrices.clear();
        who.clear();
        orders.clear();
    }

    /** Adds matrices, each three rows of four; says the number of the first. */
    int matrices(float[] rows, int count) {
        int floats = count * MATRIX_FLOATS;
        if (matrices.remaining() < floats) {
            matrices.flip();
            matrices = BufferUtils.createFloatBuffer(Integer.highestOneBit(matrices.limit() + floats) * 2).put(matrices);
        }
        int first = matrices.position() / MATRIX_FLOATS;
        matrices.put(rows, 0, floats);
        return first;
    }

    /**
     * Adds somebody.
     *
     * @param matrix  the number of its first matrix
     * @param a       this and the next two are for the shader that draws it
     * @param x       where the mesh's corner is, in the space its matrices turn
     * @param cube    how big a unit of the mesh's is there
     */
    void someone(float matrix, float a, float b, float c, float x, float y, float z, float cube) {
        if (!who.hasRemaining()) {
            who.flip();
            who = BufferUtils.createFloatBuffer(who.capacity() * 2).put(who);
        }
        who.put(matrix).put(a).put(b).put(c).put(x).put(y).put(z).put(cube);
    }

    /** The number of whoever is added next. */
    int next() {
        return who.position() / FLOATS;
    }

    /** Has so many in a row, all with this mesh, drawn. */
    void order(Mesh mesh, int first, int count) {
        for (int q = 0; q < mesh.quads; q += WorldRenderer.MAX_QUADS_PER_CHUNK) {
            if (orders.remaining() < ORDER) {
                orders.flip();
                orders = BufferUtils.createIntBuffer(orders.capacity() * 2).put(orders);
            }
            orders.put(Math.min(mesh.quads - q, WorldRenderer.MAX_QUADS_PER_CHUNK) * 6).put(count).put(0).put(mesh.from + q * 4).put(first);
        }
    }

    /** How many orders there are so far: a pass draws those from one such number to another. */
    int orders() {
        return orders.position() / ORDER;
    }

    /** Sends all that was written down. */
    void send() {
        matrices.flip();
        who.flip();
        orders.flip();
        if (!orders.hasRemaining()) {
            return;
        }
        glBindBuffer(GL_TEXTURE_BUFFER, matrixBuffer);
        glBufferData(GL_TEXTURE_BUFFER, matrices, GL_STREAM_DRAW);
        glBindBuffer(GL_TEXTURE_BUFFER, 0);
        glBindBuffer(GL_ARRAY_BUFFER, people);
        glBufferData(GL_ARRAY_BUFFER, who, GL_STREAM_DRAW);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        if (lists) {
            glBindBuffer(GL_DRAW_INDIRECT_BUFFER, orderBuffer);
            glBufferData(GL_DRAW_INDIRECT_BUFFER, orders, GL_STREAM_DRAW);
        }
    }

    // ------------------------------------------------------------------ drawing

    /** Draws what orders {@code from} to {@code to} say, with the program in use. */
    void draw(int from, int to) {
        if (to > from) {
            bind();
            run(from, to);
            unbind();
        }
    }

    /** Before one {@link #run} after another, which can do with it once; then {@link #unbind}. */
    void bind() {
        glActiveTexture(GL_TEXTURE0 + MATRIX_UNIT);
        glBindTexture(GL_TEXTURE_BUFFER, matrixTexture);
        glActiveTexture(GL_TEXTURE0);
        glBindVertexArray(vao);
        if (lists) {
            glBindBuffer(GL_DRAW_INDIRECT_BUFFER, orderBuffer); // the spray has a list of its own
        }
    }

    void unbind() {
        glBindVertexArray(0);
    }

    void run(int from, int to) {
        if (to <= from) {
            return;
        }
        if (lists) {
            glMultiDrawElementsIndirect(GL_TRIANGLES, GL_UNSIGNED_INT, (long) from * ORDER * Integer.BYTES, to - from, 0);
        } else {
            glBindBuffer(GL_ARRAY_BUFFER, people);
            for (int at = from * ORDER; at < to * ORDER; at += ORDER) {
                long first = (long) orders.get(at + 4) * FLOATS * Float.BYTES;
                glVertexAttribPointer(2, 4, GL_FLOAT, false, FLOATS * Float.BYTES, first);
                glVertexAttribPointer(3, 4, GL_FLOAT, false, FLOATS * Float.BYTES, first + 4L * Float.BYTES);
                glDrawElementsInstancedBaseVertex(GL_TRIANGLES, orders.get(at), GL_UNSIGNED_INT, 0L, orders.get(at + 1), orders.get(at + 3));
            }
            glBindBuffer(GL_ARRAY_BUFFER, 0);
        }
    }

    /** Memory the meshes take on the card. */
    long bytes() {
        return room;
    }

    void dispose() {
        glDeleteVertexArrays(vao);
        glDeleteBuffers(vertices);
        glDeleteBuffers(staging);
        glDeleteBuffers(people);
        glDeleteBuffers(matrixBuffer);
        glDeleteTextures(matrixTexture);
        if (lists) {
            glDeleteBuffers(orderBuffer);
        }
    }
}
