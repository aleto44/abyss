package com.example.abyss.render;

import com.example.abyss.world.mesh.ChunkMeshData;
import org.lwjgl.BufferUtils;
import org.lwjgl.PointerBuffer;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import static org.lwjgl.opengl.GL33.*;

/**
 * The meshes of many chunks in a few big buffers, so that any number of them is drawn with one call a buffer. Binding each chunk's own
 * buffer and telling the shader where the chunk belongs cost the processor more than all else about drawing the world.
 * <p>
 * A buffer is shared out in stretches of {@value #STRETCH} vertices, and a mesh gets as many in a row as it needs. What the shader has to
 * know of a mesh, its corner in the world and how many blocks a unit of its vertices is, lies in a table with an entry for each stretch,
 * and the number of a vertex tells where to look ({@link #GLSL}). So nothing has to be said between one mesh and the next.
 * <p>
 * What is sent goes into a buffer of its own first and is copied from there by the card, in turn with what it draws: nothing waits.
 */
final class MeshPool {

    private static final int STRETCH_BITS = 8;
    private static final int STRETCH = 1 << STRETCH_BITS;
    /** Stretches in a buffer: 64 MB of vertices. The table's size is within what every driver takes. */
    private static final int STRETCHES = 1 << 15;
    /** The table's entries: x, y, z, scale. */
    private static final int ENTRY_BYTES = 16;
    /** The texture unit the tables are bound to. */
    private static final int TABLE_UNIT = 10;

    /**
     * For a vertex shader that has {@code u_camera}: where the mesh of a vertex belongs. {@code placeOf} gives the corner's place from the
     * camera and the scale, times what the whole draw is scaled by; the corner in the world counted in the mesh's units goes to {@code origin}.
     */
    static final String GLSL = """
            uniform samplerBuffer u_places;
            vec4 placeOf(float scale, out vec3 origin) {
                vec4 place = texelFetch(u_places, gl_VertexID >> %d);
                float s = place.w * scale;
                origin = place.xyz / s;
                return vec4(place.xyz - u_camera, s);
            }
            """.formatted(STRETCH_BITS);

    /** Where a mesh lies. */
    static final class Place {
        private final Page page;
        private final int stretch;
        private final int stretches;

        private Place(Page page, int stretch, int stretches) {
            this.page = page;
            this.stretch = stretch;
            this.stretches = stretches;
        }
    }

    /** One of the big buffers. */
    private final class Page {
        final int vao = glGenVertexArrays();
        final int vertices = glGenBuffers();
        final int entries = glGenBuffers();
        final int table = glGenTextures();
        final BitSet used = new BitSet(STRETCHES);
        int free = STRETCHES;
        /** No stretch before this one is free. */
        int from;
        /** What is to be drawn of it: how many indices from which vertex on. */
        IntBuffer counts = BufferUtils.createIntBuffer(1024);
        IntBuffer bases = BufferUtils.createIntBuffer(1024);

        Page() {
            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER, vertices);
            glBufferData(GL_ARRAY_BUFFER, (long) STRETCHES * STRETCH * ChunkMeshData.BYTES_PER_VERTEX, GL_STATIC_DRAW);
            glVertexAttribPointer(0, 4, GL_UNSIGNED_BYTE, false, ChunkMeshData.BYTES_PER_VERTEX, 0L);
            glEnableVertexAttribArray(0);
            glVertexAttribPointer(1, 4, GL_UNSIGNED_BYTE, false, ChunkMeshData.BYTES_PER_VERTEX, 4L);
            glEnableVertexAttribArray(1);
            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, indexBuffer);
            glBindVertexArray(0);
            glBindBuffer(GL_ARRAY_BUFFER, 0);
            glBindBuffer(GL_TEXTURE_BUFFER, entries);
            glBufferData(GL_TEXTURE_BUFFER, (long) STRETCHES * ENTRY_BYTES, GL_STATIC_DRAW);
            glActiveTexture(GL_TEXTURE0 + TABLE_UNIT);
            glBindTexture(GL_TEXTURE_BUFFER, table);
            glTexBuffer(GL_TEXTURE_BUFFER, GL_RGBA32F, entries);
            glBindTexture(GL_TEXTURE_BUFFER, 0);
            glActiveTexture(GL_TEXTURE0);
            glBindBuffer(GL_TEXTURE_BUFFER, 0);
        }

        /** The first of so many free stretches in a row, now used, or -1. */
        int take(int stretches) {
            if (free < stretches) {
                return -1;
            }
            int at = used.nextClearBit(from);
            from = at;
            while (at + stretches <= STRETCHES) {
                int end = used.nextSetBit(at);
                if (end < 0 || end - at >= stretches) {
                    used.set(at, at + stretches);
                    free -= stretches;
                    return at;
                }
                at = used.nextClearBit(end);
            }
            return -1;
        }

        void bind() {
            glBindVertexArray(vao);
            glActiveTexture(GL_TEXTURE0 + TABLE_UNIT);
            glBindTexture(GL_TEXTURE_BUFFER, table);
            glActiveTexture(GL_TEXTURE0);
        }

        void dispose() {
            glDeleteVertexArrays(vao);
            glDeleteBuffers(vertices);
            glDeleteBuffers(entries);
            glDeleteTextures(table);
        }
    }

    private final int indexBuffer;
    private final int staging = glGenBuffers();
    private ByteBuffer data = BufferUtils.createByteBuffer(1 << 18);
    private final List<Page> pages = new ArrayList<>();
    /** The buffer bound for {@link #drawNow}, and the one {@link #addInTurn} adds to. */
    private Page bound;
    private Page turn;
    /** As many noughts as a call takes meshes: they all begin at the start of the index buffer. */
    private PointerBuffer starts = BufferUtils.createPointerBuffer(1024);
    /** Calls made and quads drawn; whoever wants to know sets them back. */
    int calls;
    long quads;

    /** @param indexBuffer of quads, from the first vertex on */
    MeshPool(int indexBuffer) {
        this.indexBuffer = indexBuffer;
    }

    /** Tells a program that has {@link #GLSL} in it where the tables are. Once, whatever else is in use. */
    static void link(GlShader shader) {
        shader.use();
        glUniform1i(shader.uniform("u_places"), TABLE_UNIT);
        glUseProgram(0);
    }

    // ------------------------------------------------------------------ what is there

    /** Sends a mesh whose corner is at (x, y, z) in the world, with so many blocks to a unit of its vertices. It isn't empty. */
    Place put(int[] vertices, int x, int y, int z, float scale) {
        int count = vertices.length / ChunkMeshData.INTS_PER_VERTEX;
        int stretches = (count + STRETCH - 1) >> STRETCH_BITS;
        Page page = null;
        int at = -1;
        for (int i = 0; i < pages.size() && at < 0; i++) {
            page = pages.get(i);
            at = page.take(stretches);
        }
        if (at < 0) {
            page = new Page();
            pages.add(page);
            at = page.take(stretches);
        }
        int vertexBytes = vertices.length * Integer.BYTES;
        int entryBytes = stretches * ENTRY_BYTES;
        if (data.capacity() < vertexBytes + entryBytes) {
            data = BufferUtils.createByteBuffer(Integer.highestOneBit(vertexBytes + entryBytes) * 2);
        }
        data.clear();
        data.asIntBuffer().put(vertices);
        data.position(vertexBytes);
        for (int i = 0; i < stretches; i++) {
            data.putFloat(x).putFloat(y).putFloat(z).putFloat(scale);
        }
        data.flip();
        glBindBuffer(GL_COPY_READ_BUFFER, staging);
        glBufferData(GL_COPY_READ_BUFFER, data, GL_STREAM_DRAW);
        glBindBuffer(GL_COPY_WRITE_BUFFER, page.vertices);
        glCopyBufferSubData(GL_COPY_READ_BUFFER, GL_COPY_WRITE_BUFFER, 0, ((long) at << STRETCH_BITS) * ChunkMeshData.BYTES_PER_VERTEX, vertexBytes);
        glBindBuffer(GL_COPY_WRITE_BUFFER, page.entries);
        glCopyBufferSubData(GL_COPY_READ_BUFFER, GL_COPY_WRITE_BUFFER, vertexBytes, (long) at * ENTRY_BYTES, entryBytes);
        return new Place(page, at, stretches);
    }

    /** Gives a mesh's room back: it isn't drawn any more. */
    void free(Place place) {
        Page page = place.page;
        page.used.clear(place.stretch, place.stretch + place.stretches);
        page.free += place.stretches;
        page.from = Math.min(page.from, place.stretch);
        if (page.free == STRETCHES && hasOtherEmpty(page)) {
            pages.remove(page);
            page.dispose();
        }
    }

    /** One empty buffer is kept, or they would come and go with a single mesh. */
    private boolean hasOtherEmpty(Page page) {
        for (Page p : pages) {
            if (p != page && p.free == STRETCHES) {
                return true;
            }
        }
        return false;
    }

    /** Memory the buffers take on the card. */
    long bytes() {
        return (long) pages.size() * STRETCHES * (STRETCH * ChunkMeshData.BYTES_PER_VERTEX + ENTRY_BYTES);
    }

    // ------------------------------------------------------------------ drawing

    /**
     * Adds quads {@code start} to {@code end} of a mesh to what {@link #draw} draws. Only those from one buffer are drawn in the order added: whoever
     * wants the nearest first, so that the card needn't paint what they hide, draws in between.
     */
    void add(Place place, int start, int end) {
        if (end <= start) {
            return;
        }
        Page page = place.page;
        if (!page.counts.hasRemaining()) {
            page.counts = grown(page.counts);
            page.bases = grown(page.bases);
        }
        page.counts.put((end - start) * 6);
        page.bases.put((place.stretch << STRETCH_BITS) + start * 4);
        quads += end - start;
    }

    /** As {@link #add}, but everything added is drawn in just this order: for what is seen through. */
    void addInTurn(Place place, int start, int end) {
        if (end > start && turn != place.page) {
            draw();
            turn = place.page;
        }
        add(place, start, end);
    }

    private static IntBuffer grown(IntBuffer full) {
        full.flip();
        return BufferUtils.createIntBuffer(full.capacity() * 2).put(full);
    }

    /** Draws what was added, with the program in use. */
    void draw() {
        for (Page page : pages) {
            int n = page.counts.position();
            if (n == 0) {
                continue;
            }
            if (starts.capacity() < n) {
                starts = BufferUtils.createPointerBuffer(Integer.highestOneBit(n) * 2);
            }
            starts.clear().limit(n);
            page.counts.flip();
            page.bases.flip();
            page.bind();
            glMultiDrawElementsBaseVertex(GL_TRIANGLES, page.counts, GL_UNSIGNED_INT, starts, page.bases);
            page.counts.clear();
            page.bases.clear();
            calls++;
        }
        bound = null;
        turn = null;
    }

    /** Draws quads {@code start} to {@code end} of a mesh at once: for one the program has to be told something of. */
    void drawNow(Place place, int start, int end) {
        if (end <= start) {
            return;
        }
        if (bound != place.page) {
            bound = place.page;
            bound.bind();
        }
        glDrawElementsBaseVertex(GL_TRIANGLES, (end - start) * 6, GL_UNSIGNED_INT, 0L, (place.stretch << STRETCH_BITS) + start * 4);
        calls++;
        quads += end - start;
    }

    /** Something else has been bound since the last {@link #drawNow}. */
    void unbound() {
        bound = null;
    }

    void dispose() {
        for (Page page : pages) {
            page.dispose();
        }
        pages.clear();
        glDeleteBuffers(staging);
    }
}
