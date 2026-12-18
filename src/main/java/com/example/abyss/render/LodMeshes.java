package com.example.abyss.render;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.LongMap;
import com.badlogic.gdx.utils.Queue;
import com.example.abyss.world.chunk.ChunkConnectivity;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.lod.LodLayout;
import com.example.abyss.world.mesh.ChunkMeshData;
import com.example.abyss.world.mesh.SectionedMeshData;
import org.lwjgl.BufferUtils;

import java.nio.IntBuffer;
import java.util.function.LongPredicate;

import static org.lwjgl.opengl.GL33.*;

/**
 * GPU side of distant terrain: one VAO/VBO per coarse chunk, uploaded within a time budget,
 * and drawn octant by octant so nothing overlaps finer terrain.
 * <p>
 * Each coarse chunk is meshed as eight octants, and each octant covers exactly one chunk of
 * the next finer level. An octant is skipped when that finer chunk is <em>displayed</em>:
 * <ul>
 *   <li>level 0: the normal chunk is in render range, meshed and uploaded;</li>
 *   <li>coarser: the chunk is built and uploaded (it then draws its own octants), or it is a
 *       hole whose eight children are all displayed.</li>
 * </ul>
 * So while finer terrain is still loading, the coarse version fills the gap, and once it has
 * loaded the coarse octant disappears with no overlap.
 * <p>
 * A side of a chunk whose neighbour is drawn by a coarser level also draws its border (see
 * {@code GreedyMesher}), so rock and caves meet the coarser terrain with faces and no holes.
 */
final class LodMeshes {

    private static final long UPLOAD_BUDGET_NANOS = 1_500_000L;

    static final class GpuLod {
        final int level;
        final long pos;
        final int originX;
        final int originY;
        final int originZ;
        int vao;
        int vbo;
        int[] opaqueStart;
        int[] borderStart;
        int[] transparentStart;
        int bytes;
        int drawMask;
        /** {@link #uncoveredOctants} for frame {@link #maskFrame}. */
        int mask;
        int maskFrame = -1;

        GpuLod(int level, long pos) {
            this.level = level;
            this.pos = pos;
            int size = LodLayout.chunkSize(level);
            this.originX = ChunkPos.x(pos) * size;
            this.originY = ChunkPos.y(pos) * size;
            this.originZ = ChunkPos.z(pos) * size;
        }

        boolean hasGeometry() {
            return vao != 0;
        }
    }

    private final int indexBuffer;
    @SuppressWarnings("unchecked")
    private final LongMap<GpuLod>[] slots = new LongMap[LodLayout.LEVELS + 1];
    @SuppressWarnings("unchecked")
    private final LongMap<SectionedMeshData>[] pending = new LongMap[LodLayout.LEVELS + 1];
    @SuppressWarnings("unchecked")
    private final Queue<Long>[] uploadOrder = new Queue[LodLayout.LEVELS + 1];
    private final Array<GpuLod> visible = new Array<>(false, 2048);
    private IntBuffer staging = BufferUtils.createIntBuffer(1 << 16);
    private LongPredicate l0Displayed = pos -> false;
    private LodLayout layout;
    private int frame;

    long gpuBytes;
    final long[] gpuBytesByLevel = new long[LodLayout.LEVELS + 1];
    int gpuChunks;
    int drawnChunks;
    int drawCalls;
    long drawnQuads;
    int uploadsThisFrame;

    LodMeshes(int indexBuffer) {
        this.indexBuffer = indexBuffer;
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            slots[level] = new LongMap<>(2048);
            pending[level] = new LongMap<>();
            uploadOrder[level] = new Queue<>();
        }
    }

    void setLayout(LodLayout layout) {
        this.layout = layout;
    }

    void setL0Displayed(LongPredicate l0Displayed) {
        this.l0Displayed = l0Displayed;
    }

    int pendingCount() {
        int total = 0;
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            total += pending[level].size;
        }
        return total;
    }

    // ------------------------------------------------------------------
    // Mesh arrival
    // ------------------------------------------------------------------

    void accept(int level, long pos, SectionedMeshData mesh) {
        if (mesh.isEmpty()) {
            pending[level].remove(pos);
            delete(level, pos);
            slots[level].put(pos, new GpuLod(level, pos));
            return;
        }
        boolean alreadyQueued = pending[level].put(pos, mesh) != null;
        if (!alreadyQueued) {
            uploadOrder[level].addLast(pos);
        }
    }

    void remove(int level, long pos) {
        pending[level].remove(pos);
        delete(level, pos);
    }

    private void delete(int level, long pos) {
        GpuLod lod = slots[level].remove(pos);
        if (lod != null && lod.hasGeometry()) {
            glDeleteVertexArrays(lod.vao);
            glDeleteBuffers(lod.vbo);
            gpuBytes -= lod.bytes;
            gpuBytesByLevel[level] -= lod.bytes;
            gpuChunks--;
        }
    }

    /** Uploads queued meshes, finest level first, until the time budget runs out. */
    void uploadPending() {
        uploadsThisFrame = 0;
        long start = System.nanoTime();
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            Queue<Long> order = uploadOrder[level];
            while (!order.isEmpty()) {
                if (System.nanoTime() - start >= UPLOAD_BUDGET_NANOS) {
                    return;
                }
                long pos = order.removeFirst();
                SectionedMeshData mesh = pending[level].remove(pos);
                if (mesh != null) {
                    upload(level, pos, mesh);
                    uploadsThisFrame++;
                }
            }
        }
    }

    private void upload(int level, long pos, SectionedMeshData mesh) {
        GpuLod lod = slots[level].get(pos);
        if (lod == null || !lod.hasGeometry()) {
            lod = new GpuLod(level, pos);
            lod.vao = glGenVertexArrays();
            lod.vbo = glGenBuffers();
            glBindVertexArray(lod.vao);
            glBindBuffer(GL_ARRAY_BUFFER, lod.vbo);
            glVertexAttribPointer(0, 4, GL_UNSIGNED_BYTE, false, ChunkMeshData.BYTES_PER_VERTEX, 0L);
            glEnableVertexAttribArray(0);
            glVertexAttribPointer(1, 4, GL_UNSIGNED_BYTE, false, ChunkMeshData.BYTES_PER_VERTEX, 4L);
            glEnableVertexAttribArray(1);
            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, indexBuffer);
            glBindVertexArray(0);
            slots[level].put(pos, lod);
            gpuChunks++;
        }
        int[] vertices = mesh.vertices();
        if (staging.capacity() < vertices.length) {
            staging = BufferUtils.createIntBuffer(Integer.highestOneBit(vertices.length) * 2);
        }
        staging.clear();
        staging.put(vertices).flip();
        glBindBuffer(GL_ARRAY_BUFFER, lod.vbo);
        glBufferData(GL_ARRAY_BUFFER, staging, GL_STATIC_DRAW);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        gpuBytes += mesh.byteSize() - lod.bytes;
        gpuBytesByLevel[level] += mesh.byteSize() - lod.bytes;
        lod.bytes = mesh.byteSize();
        lod.opaqueStart = mesh.opaqueStart();
        lod.borderStart = mesh.borderStart();
        lod.transparentStart = mesh.transparentStart();
    }

    // ------------------------------------------------------------------
    // Coverage
    // ------------------------------------------------------------------

    /** Whether a chunk at {@code level} is fully drawn by itself or finer levels. */
    private boolean isDisplayed(int level, int x, int y, int z) {
        if (level == 0) {
            return l0Displayed.test(ChunkPos.pack(x, y, z));
        }
        if (slots[level].containsKey(ChunkPos.pack(x, y, z))) {
            return true;
        }
        return layout.inHole(level, x, y, z) && childrenDisplayed(level, x, y, z);
    }

    private boolean childrenDisplayed(int level, int x, int y, int z) {
        for (int o = 0; o < 8; o++) {
            if (!isDisplayed(level - 1, 2 * x + (o & 1), 2 * y + ((o >> 1) & 1), 2 * z + ((o >> 2) & 1))) {
                return false;
            }
        }
        return true;
    }

    /** Whether everything inside a coarse chunk is drawn by finer levels. */
    boolean isCoveredByFiner(int level, long pos) {
        return childrenDisplayed(level, ChunkPos.x(pos), ChunkPos.y(pos), ChunkPos.z(pos));
    }

    /** Bit o set when octant o is not drawn by the finer level and must be drawn here. */
    private int uncoveredOctants(GpuLod lod) {
        int x = ChunkPos.x(lod.pos) * 2;
        int y = ChunkPos.y(lod.pos) * 2;
        int z = ChunkPos.z(lod.pos) * 2;
        int finer = lod.level - 1;
        int mask = 0;
        for (int o = 0; o < 8; o++) {
            int cx = x + (o & 1);
            int cy = y + ((o >> 1) & 1);
            int cz = z + ((o >> 2) & 1);
            boolean covered = layout.inRegion(finer, cx, cy, cz) && isDisplayed(finer, cx, cy, cz);
            if (!covered) {
                mask |= 1 << o;
            }
        }
        return mask;
    }

    // ------------------------------------------------------------------
    // Drawing
    // ------------------------------------------------------------------

    /** {@link #uncoveredOctants}, computed once per frame. */
    private int drawnOctants(GpuLod lod) {
        if (lod.maskFrame != frame) {
            lod.mask = uncoveredOctants(lod);
            lod.maskFrame = frame;
        }
        return lod.mask;
    }

    /** Bit d set when the neighbour on side d is drawn by a coarser level, not by this one. */
    private int coarserSides(GpuLod lod) {
        if (lod.level == LodLayout.LEVELS) {
            return 0;
        }
        int x = ChunkPos.x(lod.pos);
        int y = ChunkPos.y(lod.pos);
        int z = ChunkPos.z(lod.pos);
        int sides = 0;
        for (int d = 0; d < 6; d++) {
            int[] step = ChunkConnectivity.FACE_DIRS[d];
            if (!isDisplayed(lod.level, x + step[0], y + step[1], z + step[2])) {
                sides |= 1 << d;
            }
        }
        return sides;
    }

    /** Picks the coarse chunks to draw this frame, finest level first. */
    void collectVisible(Camera camera) {
        visible.clear();
        frame++;
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            float half = LodLayout.chunkSize(level) / 2f;
            for (GpuLod lod : slots[level].values()) {
                if (!lod.hasGeometry()) {
                    continue;
                }
                float cx = lod.originX + half - camera.position.x;
                float cy = lod.originY + half - camera.position.y;
                float cz = lod.originZ + half - camera.position.z;
                if (!camera.frustum.boundsInFrustum(cx, cy, cz, half, half, half)) {
                    continue;
                }
                int mask = drawnOctants(lod);
                if (mask == 0) {
                    continue;
                }
                lod.drawMask = mask;
                visible.add(lod);
            }
        }
    }

    void drawOpaque(Camera camera, int uChunkOffset, int uChunkOrigin, int uScale) {
        drawnChunks = 0;
        drawCalls = 0;
        drawnQuads = 0;
        for (int i = 0; i < visible.size; i++) {
            GpuLod lod = visible.get(i);
            bind(lod, camera, uChunkOffset, uChunkOrigin, uScale);
            drawRuns(lod.drawMask, lod.opaqueStart, 0);
            drawBorders(lod.borderStart, coarserSides(lod));
            drawnChunks++;
        }
    }

    void drawTransparent(Camera camera, int uChunkOffset, int uChunkOrigin, int uScale) {
        for (int i = visible.size - 1; i >= 0; i--) {
            GpuLod lod = visible.get(i);
            if (lod.transparentStart[8] == 0) {
                continue;
            }
            bind(lod, camera, uChunkOffset, uChunkOrigin, uScale);
            drawRuns(lod.drawMask, lod.transparentStart, lod.borderStart[6]);
        }
    }

    /**
     * Draws the opaque octants not covered by finer terrain (as of the last frame drawn) of every
     * coarse chunk that touches shadow cascade {@code cascade}, into the bound shadow map.
     */
    void drawShadowCasters(Camera camera, ShadowMap shadows, int cascade) {
        if (layout == null) {
            return;
        }
        int calls = drawCalls;
        long quads = drawnQuads;
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            float half = LodLayout.chunkSize(level) / 2f;
            float radius = half * 1.7321f;
            for (GpuLod lod : slots[level].values()) {
                if (!lod.hasGeometry() || lod.opaqueStart[8] == 0) {
                    continue;
                }
                float cx = lod.originX + half - camera.position.x;
                float cy = lod.originY + half - camera.position.y;
                float cz = lod.originZ + half - camera.position.z;
                if (!shadows.touches(cascade, cx, cy, cz, radius)) {
                    continue;
                }
                int mask = drawnOctants(lod);
                if (mask == 0) {
                    continue;
                }
                glBindVertexArray(lod.vao);
                glUniform3f(shadows.uChunkOffset, lod.originX - camera.position.x,
                        lod.originY - camera.position.y, lod.originZ - camera.position.z);
                glUniform1f(shadows.uScale, 1 << lod.level);
                drawRuns(mask, lod.opaqueStart, 0);
            }
        }
        // The shadow pass isn't counted in the frame's drawing stats.
        drawCalls = calls;
        drawnQuads = quads;
    }

    /** Draws the borders of the sides set in {@code sides}, merging neighbouring ones. */
    private void drawBorders(int[] borderStart, int sides) {
        int d = 0;
        while (d < 6) {
            if ((sides & (1 << d)) == 0) {
                d++;
                continue;
            }
            int end = d;
            while (end < 6 && (sides & (1 << end)) != 0) {
                end++;
            }
            drawQuads(borderStart[d], borderStart[end], 0);
            d = end;
        }
    }

    private void drawQuads(int start, int end, int quadBase) {
        int quads = end - start;
        if (quads > 0) {
            glDrawElementsBaseVertex(GL_TRIANGLES, quads * 6, GL_UNSIGNED_INT, 0L, (quadBase + start) * 4);
            drawCalls++;
            drawnQuads += quads;
        }
    }

    /** Draws each run of consecutive set octants with one call. */
    private void drawRuns(int mask, int[] start, int quadBase) {
        int o = 0;
        while (o < 8) {
            if ((mask & (1 << o)) == 0) {
                o++;
                continue;
            }
            int end = o;
            while (end < 8 && (mask & (1 << end)) != 0) {
                end++;
            }
            int first = start[o];
            int quads = start[end] - first;
            if (quads > 0) {
                glDrawElementsBaseVertex(GL_TRIANGLES, quads * 6, GL_UNSIGNED_INT, 0L, (quadBase + first) * 4);
                drawCalls++;
                drawnQuads += quads;
            }
            o = end;
        }
    }

    private static void bind(GpuLod lod, Camera camera, int uChunkOffset, int uChunkOrigin, int uScale) {
        glBindVertexArray(lod.vao);
        glUniform3f(uChunkOffset,
                lod.originX - camera.position.x,
                lod.originY - camera.position.y,
                lod.originZ - camera.position.z);
        float scale = 1 << lod.level;
        glUniform3f(uChunkOrigin, lod.originX / scale, lod.originY / scale, lod.originZ / scale);
        glUniform1f(uScale, scale);
    }

    void dispose() {
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            for (GpuLod lod : slots[level].values()) {
                if (lod.hasGeometry()) {
                    glDeleteVertexArrays(lod.vao);
                    glDeleteBuffers(lod.vbo);
                }
            }
            slots[level].clear();
            pending[level].clear();
        }
    }
}
