package com.example.abyss.render;

import com.badlogic.gdx.utils.LongArray;
import com.badlogic.gdx.utils.LongMap;
import com.badlogic.gdx.utils.Queue;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkConnectivity;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.lod.LodLayout;
import com.example.abyss.world.lod.LodStreamer;
import com.example.abyss.world.mesh.ChunkMeshData;
import com.example.abyss.world.mesh.SectionedMeshData;
import com.example.abyss.world.stream.ChunkMeshSink;
import com.example.abyss.world.voxel.VoxelType;
import org.lwjgl.BufferUtils;

import java.nio.IntBuffer;
import java.util.function.LongPredicate;

import static org.lwjgl.opengl.GL33.*;

/**
 * Draws chunk meshes. Each chunk has one VAO and one VBO (opaque quads, then transparent
 * quads); all chunks share one index buffer, because every quad uses the same 6-index
 * pattern.
 * <p>
 * Visibility is a breadth-first walk outward from the camera's chunk that only crosses
 * chunk faces connected through open space ({@link ChunkConnectivity}) and only moves
 * away from the camera. Underground, that skips everything behind solid rock.
 * <p>
 * Distant terrain ({@link LodMeshes}) is drawn after the near chunks with the same shader,
 * scaled up per level, skipping every part that finer terrain already covers.
 */
public final class WorldRenderer implements ChunkMeshSink, LodStreamer.Sink {

    /** Size of a fine block's cube: what fine quads' positions are counted in. */
    static final float FINE_SCALE = 0.25f;
    /** Worst case: a 3D checkerboard exposes 6 faces on half the blocks of a chunk. */
    private static final int MAX_QUADS_PER_CHUNK = Chunk.VOLUME / 2 * 6;
    private static final long UPLOAD_BUDGET_NANOS = 2_000_000L;

    private static final class GpuChunk {
        final long pos;
        final int originX;
        final int originY;
        final int originZ;
        int vao;
        int vbo;
        int opaqueQuads;
        int[] borderStart = new int[7];
        int transparentQuads;
        /** Quads of the chunk's fine blocks, from {@code fineStart}: positions in quarter blocks. */
        int fineStart;
        int fineQuads;
        int bytes;
        int[] plants = new int[0];

        GpuChunk(long pos) {
            this.pos = pos;
            this.originX = ChunkPos.x(pos) * Chunk.SIZE;
            this.originY = ChunkPos.y(pos) * Chunk.SIZE;
            this.originZ = ChunkPos.z(pos) * Chunk.SIZE;
        }
    }

    private final World world;
    private final GlShader shader;
    private final int indexBuffer;
    private final LongMap<GpuChunk> gpuChunks = new LongMap<>(4096);
    private final LongMap<ChunkMeshData> pendingUploads = new LongMap<>();
    private final Queue<Long> uploadOrder = new Queue<>();
    private IntBuffer staging = BufferUtils.createIntBuffer(1 << 16);
    private long gpuBytes;

    private final int uViewProj;
    private final int uChunkOffset;
    private final int uChunkOrigin;
    /** Seconds, for moving water. */
    private float time;
    private final int uScale;
    private final int uRotation;
    private final int uPivot;
    private final int uModel;
    private final int uCamera;
    private final ModelRenderer models;
    /** Models further than this aren't drawn. */
    private static final float MODEL_DISTANCE = 320f;
    private final ShadowMap shadows = new ShadowMap();
    private final WorldUniforms uniforms;
    private final PlantRenderer plants = new PlantRenderer();
    private boolean plantsOn = true;
    private boolean shadowsOn = true;
    private boolean shadowsDrawn;
    private OceanRenderer ocean;
    private SceneTarget sceneTarget;
    private final LodMeshes lod;

    private final VisibilityWalk walk = new VisibilityWalk();
    private final LongArray visible = new LongArray(4096);
    private boolean caveCulling = true;
    private RenderStats lastStats = new RenderStats(0, 0, 0, 0, 0, 0, 0, 0, true, 0, 0, 0, 0, 0, 0);
    private int uploadsThisFrame;

    public WorldRenderer(World world) {
        this.world = world;
        shader = new GlShader(WorldShaders.VERTEX, WorldShaders.FRAGMENT);
        uViewProj = shader.uniform("u_viewProj");
        uChunkOffset = shader.uniform("u_chunkOffset");
        uChunkOrigin = shader.uniform("u_chunkOrigin");
        uScale = shader.uniform("u_scale");
        uRotation = shader.uniform("u_rotation");
        uPivot = shader.uniform("u_pivot");
        uModel = shader.uniform("u_model");
        uCamera = shader.uniform("u_camera");
        uniforms = new WorldUniforms(shader);
        indexBuffer = createQuadIndexBuffer();
        models = new ModelRenderer(indexBuffer);
        lod = new LodMeshes(indexBuffer);
        lod.setL0Displayed(this::isNearChunkDisplayed);
    }

    private LongPredicate nearMeshed = pos -> false;

    /** Draws the sea between the opaque and see-through passes, reading depth from {@code target}. */
    public void setOcean(OceanRenderer ocean, SceneTarget target) {
        this.ocean = ocean;
        this.sceneTarget = target;
    }

    /**
     * Tells the renderer which normal chunks are in render range and meshed (the chunk
     * streamer knows), so distant terrain can step aside for them.
     */
    public void setNearMeshedQuery(LongPredicate nearMeshed) {
        this.nearMeshed = nearMeshed;
    }

    /** In range, meshed, and not still waiting for its first upload. */
    private boolean isNearChunkDisplayed(long pos) {
        if (!nearMeshed.test(pos)) {
            return false;
        }
        boolean awaitingFirstUpload = pendingUploads.containsKey(pos) && !gpuChunks.containsKey(pos);
        return !awaitingFirstUpload;
    }

    // ------------------------------------------------------------------
    // LodStreamer.Sink
    // ------------------------------------------------------------------

    @Override
    public void acceptLod(int level, long pos, SectionedMeshData mesh) {
        lod.accept(level, pos, mesh);
    }

    @Override
    public void removeLod(int level, long pos) {
        lod.remove(level, pos);
    }

    @Override
    public boolean isCoveredByFiner(int level, long pos) {
        return lod.isCoveredByFiner(level, pos);
    }

    private static int createQuadIndexBuffer() {
        IntBuffer indices = BufferUtils.createIntBuffer(MAX_QUADS_PER_CHUNK * 6);
        for (int q = 0; q < MAX_QUADS_PER_CHUNK; q++) {
            int v = q * 4;
            indices.put(v).put(v + 1).put(v + 2).put(v).put(v + 2).put(v + 3);
        }
        indices.flip();
        int buffer = glGenBuffers();
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, buffer);
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, indices, GL_STATIC_DRAW);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, 0);
        return buffer;
    }

    public void setShadows(boolean enabled) {
        shadowsOn = enabled;
    }

    public boolean isShadows() {
        return shadowsOn;
    }

    /**
     * Draws the shadow map for this frame (see {@link ShadowMap}): near chunks and, in the outer
     * cascades, distant terrain. Call before the scene target is bound; it leaves framebuffer 0
     * bound and the viewport changed.
     */
    public void renderShadows(Camera camera) {
        shadowsDrawn = false;
        if (!shadowsOn) {
            return;
        }
        shadows.update(camera);
        shadows.begin();
        float half = Chunk.SIZE / 2f;
        float radius = half * 1.7321f;
        for (int i = 0; i < shadows.cascades(); i++) {
            shadows.beginCascade(i);
            glUniform1f(shadows.uScale, 1f);
            for (GpuChunk chunk : gpuChunks.values()) {
                if (chunk.opaqueQuads == 0 && chunk.fineQuads == 0) {
                    continue;
                }
                float cx = chunk.originX + half - camera.position.x;
                float cy = chunk.originY + half - camera.position.y;
                float cz = chunk.originZ + half - camera.position.z;
                if (!shadows.touches(i, cx, cy, cz, radius)) {
                    continue;
                }
                glBindVertexArray(chunk.vao);
                glUniform3f(shadows.uChunkOffset, chunk.originX - camera.position.x,
                        chunk.originY - camera.position.y, chunk.originZ - camera.position.z);
                drawQuads(0, chunk.opaqueQuads);
                if (chunk.fineQuads > 0) {
                    glUniform1f(shadows.uScale, FINE_SCALE);
                    drawQuads(chunk.fineStart, chunk.fineStart + chunk.fineQuads);
                    glUniform1f(shadows.uScale, 1f);
                }
            }
            models.draw(camera, shadows.uChunkOffset, -1, shadows.uScale, shadows.uRotation, shadows.uPivot, -1,
                    ShadowMap.RADIUS[i] * 1.5f);
            // Distant terrain casts too where the cascade reaches past near chunks.
            if (ShadowMap.RADIUS[i] > 200f) {
                lod.drawShadowCasters(camera, shadows, i);
            }
        }
        shadows.end();
        shadowsDrawn = true;
    }

    /** Models placed in the world, drawn every frame (see {@link ModelRenderer}). */
    public java.util.List<ModelRenderer.Instance> models() {
        return models.instances();
    }

    /** Models drawn last frame. */
    public int modelsDrawn() {
        return models.drawn;
    }

    public void setPlants(boolean enabled) {
        plantsOn = enabled;
    }

    public boolean isPlants() {
        return plantsOn;
    }

    /** Plants drawn last frame. */
    public int plantsDrawn() {
        return plantsOn ? plants.drawn : 0;
    }

    public void setCaveCulling(boolean enabled) {
        caveCulling = enabled;
    }

    public boolean isCaveCulling() {
        return caveCulling;
    }

    /** Distant-terrain GPU bytes per level (index 0 unused). */
    public long[] lodBytesByLevel() {
        return lod.gpuBytesByLevel.clone();
    }

    public RenderStats stats() {
        return lastStats;
    }

    /** Whether any near or distant mesh is still waiting to go to the GPU, as of now. */
    public boolean hasPendingUploads() {
        return pendingUploads.size > 0 || lod.pendingCount() > 0;
    }

    // ------------------------------------------------------------------
    // ChunkMeshSink: called by the streamer on the main thread
    // ------------------------------------------------------------------

    @Override
    public void acceptMesh(long pos, ChunkMeshData mesh) {
        if (mesh.isEmpty()) {
            pendingUploads.remove(pos);
            deleteGpuChunk(pos);
            return;
        }
        boolean alreadyQueued = pendingUploads.put(pos, mesh) != null;
        if (!alreadyQueued) {
            uploadOrder.addLast(pos);
        }
    }

    @Override
    public void removeMesh(long pos) {
        pendingUploads.remove(pos);
        deleteGpuChunk(pos);
    }

    private void deleteGpuChunk(long pos) {
        GpuChunk chunk = gpuChunks.remove(pos);
        if (chunk != null) {
            glDeleteVertexArrays(chunk.vao);
            glDeleteBuffers(chunk.vbo);
            gpuBytes -= chunk.bytes;
        }
    }

    /** Uploads queued meshes until the time budget runs out, then distant-terrain meshes. */
    public void uploadPending() {
        uploadNear();
        lod.uploadPending();
    }

    private void uploadNear() {
        uploadsThisFrame = 0;
        long start = System.nanoTime();
        while (!uploadOrder.isEmpty() && System.nanoTime() - start < UPLOAD_BUDGET_NANOS) {
            long pos = uploadOrder.removeFirst();
            ChunkMeshData mesh = pendingUploads.remove(pos);
            if (mesh != null) {
                upload(pos, mesh);
                uploadsThisFrame++;
            }
        }
    }

    private void upload(long pos, ChunkMeshData mesh) {
        GpuChunk chunk = gpuChunks.get(pos);
        if (chunk == null) {
            chunk = new GpuChunk(pos);
            chunk.vao = glGenVertexArrays();
            chunk.vbo = glGenBuffers();
            glBindVertexArray(chunk.vao);
            glBindBuffer(GL_ARRAY_BUFFER, chunk.vbo);
            glVertexAttribPointer(0, 4, GL_UNSIGNED_BYTE, false, ChunkMeshData.BYTES_PER_VERTEX, 0L);
            glEnableVertexAttribArray(0);
            glVertexAttribPointer(1, 4, GL_UNSIGNED_BYTE, false, ChunkMeshData.BYTES_PER_VERTEX, 4L);
            glEnableVertexAttribArray(1);
            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, indexBuffer);
            glBindVertexArray(0);
            gpuChunks.put(pos, chunk);
        }
        int[] vertices = mesh.vertices();
        if (staging.capacity() < vertices.length) {
            staging = BufferUtils.createIntBuffer(Integer.highestOneBit(vertices.length) * 2);
        }
        staging.clear();
        staging.put(vertices).flip();
        glBindBuffer(GL_ARRAY_BUFFER, chunk.vbo);
        glBufferData(GL_ARRAY_BUFFER, staging, GL_STATIC_DRAW);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        gpuBytes += mesh.byteSize() - chunk.bytes;
        chunk.bytes = mesh.byteSize();
        chunk.opaqueQuads = mesh.opaqueQuads();
        chunk.borderStart = mesh.borderStart();
        chunk.transparentQuads = mesh.transparentQuads();
        chunk.fineStart = mesh.fineStart();
        chunk.fineQuads = mesh.fineQuads();
        chunk.plants = mesh.plants();
    }

    // ------------------------------------------------------------------
    // Drawing
    // ------------------------------------------------------------------

    /** Moves water on. */
    public void tick(float dt) {
        time = (time + dt) % 3600f;
    }

    /** Sets the water's time directly (for pictures that must come out the same every run). */
    public void setTime(float seconds) {
        time = seconds;
    }

    /**
     * Draws near chunks inside {@code layout}'s level-0 range and, when {@code drawLod} is
     * set, the distant terrain beyond it.
     */
    public void render(Camera camera, Atmosphere atmosphere, LodLayout layout, boolean drawLod) {
        lod.setLayout(layout);
        collectVisible(camera, layout);
        if (drawLod) {
            lod.collectVisible(camera);
        }

        shader.use();
        glUniformMatrix4fv(uViewProj, false, camera.viewProjection.val);
        uniforms.set(atmosphere, time, shadows, shadowsDrawn);
        glUniform1f(uScale, 1f);
        glUniformMatrix3fv(uRotation, false, ShadowMap.IDENTITY);
        glUniform3f(uPivot, 0f, 0f, 0f);
        glUniform1i(uModel, 0);
        glUniform3f(uCamera, camera.position.x, camera.position.y, camera.position.z);

        glEnable(GL_DEPTH_TEST);
        glDepthFunc(camera.depthFunc());
        glDepthMask(true);
        glEnable(GL_CULL_FACE);
        glCullFace(GL_BACK);
        glFrontFace(GL_CCW);
        glDisable(GL_BLEND);

        int drawCalls = 0;
        long quads = 0;
        int drawn = 0;
        for (int i = 0; i < visible.size; i++) {
            GpuChunk chunk = gpuChunks.get(visible.get(i));
            if (chunk == null) {
                continue;
            }
            int[] border = chunk.borderStart;
            int sides = drawLod && border[6] > border[0] ? distantSides(chunk.pos, layout) : 0;
            if (chunk.opaqueQuads == 0 && sides == 0) {
                continue;
            }
            bindChunk(chunk, camera);
            // The chunk's own faces, then the borders of sides that meet distant terrain;
            // a side's border directly after the previous range joins it in one call.
            int runStart = 0;
            int runEnd = chunk.opaqueQuads;
            for (int d = 0; d < 6; d++) {
                if ((sides & (1 << d)) == 0 || border[d] == border[d + 1]) {
                    continue;
                }
                if (border[d] != runEnd) {
                    drawCalls += drawQuads(runStart, runEnd);
                    quads += runEnd - runStart;
                    runStart = border[d];
                }
                runEnd = border[d + 1];
            }
            drawCalls += drawQuads(runStart, runEnd);
            quads += runEnd - runStart;
            drawn++;
        }
        // Fine blocks' cubes: positions in quarter blocks.
        glUniform1f(uScale, FINE_SCALE);
        for (int i = 0; i < visible.size; i++) {
            GpuChunk chunk = gpuChunks.get(visible.get(i));
            if (chunk == null || chunk.fineQuads == 0) {
                continue;
            }
            glBindVertexArray(chunk.vao);
            glUniform3f(uChunkOffset, chunk.originX - camera.position.x,
                    chunk.originY - camera.position.y, chunk.originZ - camera.position.z);
            glUniform3f(uChunkOrigin, chunk.originX / FINE_SCALE, chunk.originY / FINE_SCALE, chunk.originZ / FINE_SCALE);
            drawCalls += drawQuads(chunk.fineStart, chunk.fineStart + chunk.fineQuads);
            quads += chunk.fineQuads;
        }
        glUniform1f(uScale, 1f);
        models.draw(camera, uChunkOffset, uChunkOrigin, uScale, uRotation, uPivot, uModel, MODEL_DISTANCE);
        if (drawLod) {
            lod.drawOpaque(camera, uChunkOffset, uChunkOrigin, uScale);
            glUniform1f(uScale, 1f);
        }
        if (plantsOn) {
            drawPlants(camera, atmosphere);
        }
        shader.use();
        if (ocean != null) {
            ocean.draw(camera, atmosphere, sceneTarget.copyDepth());
            shader.use();
            glDepthFunc(camera.depthFunc());
        }

        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glDepthMask(false);
        glDisable(GL_CULL_FACE);
        if (drawLod) {
            lod.drawTransparent(camera, uChunkOffset, uChunkOrigin, uScale);
            glUniform1f(uScale, 1f);
        }
        for (int i = visible.size - 1; i >= 0; i--) {
            GpuChunk chunk = gpuChunks.get(visible.get(i));
            if (chunk == null || chunk.transparentQuads == 0) {
                continue;
            }
            bindChunk(chunk, camera);
            glDrawElementsBaseVertex(GL_TRIANGLES, chunk.transparentQuads * 6, GL_UNSIGNED_INT, 0L,
                    chunk.borderStart[6] * 4);
            drawCalls++;
            quads += chunk.transparentQuads;
        }
        glDepthMask(true);
        glDisable(GL_BLEND);
        // LibGDX's 2D batches assume culling is off.
        glDisable(GL_CULL_FACE);
        glBindVertexArray(0);
        glUseProgram(0);

        boolean lodDrawn = drawLod;
        lastStats = new RenderStats(gpuChunks.size, gpuBytes, walk.visitedCount, drawn, drawCalls, quads,
                pendingUploads.size, uploadsThisFrame, caveCulling,
                lod.gpuChunks, lod.gpuBytes,
                lodDrawn ? lod.drawnChunks : 0, lodDrawn ? lod.drawCalls : 0, lodDrawn ? lod.drawnQuads : 0,
                lod.pendingCount());
    }

    /** Gathers the plants of visible chunks within reach and draws them. */
    private void drawPlants(Camera camera, Atmosphere atmosphere) {
        plants.beginGather();
        float reach = PlantRenderer.RADIUS + Chunk.SIZE;
        float half = Chunk.SIZE / 2f;
        for (int i = 0; i < visible.size; i++) {
            GpuChunk chunk = gpuChunks.get(visible.get(i));
            if (chunk == null || chunk.plants.length == 0) {
                continue;
            }
            float ox = chunk.originX - camera.position.x;
            float oy = chunk.originY - camera.position.y;
            float oz = chunk.originZ - camera.position.z;
            float cx = ox + half, cy = oy + half, cz = oz + half;
            if (cx * cx + cy * cy + cz * cz > reach * reach) {
                continue;
            }
            plants.gather(chunk.plants, ox, oy, oz);
        }
        plants.draw(camera, atmosphere, time, shadows, shadowsDrawn);
    }

    /**
     * Bit d set when the neighbour of a near chunk on side d is not drawn as a near chunk, so
     * distant terrain is there and the chunk's border on that side must be drawn.
     */
    private int distantSides(long pos, LodLayout layout) {
        int x = ChunkPos.x(pos);
        int y = ChunkPos.y(pos);
        int z = ChunkPos.z(pos);
        int sides = 0;
        for (int d = 0; d < 6; d++) {
            int[] step = ChunkConnectivity.FACE_DIRS[d];
            int nx = x + step[0];
            int ny = y + step[1];
            int nz = z + step[2];
            if (!layout.inRegion(0, nx, ny, nz) || !isNearChunkDisplayed(ChunkPos.pack(nx, ny, nz))) {
                sides |= 1 << d;
            }
        }
        return sides;
    }

    /** Draws quads [start, end) of the bound chunk; returns the number of draw calls. */
    private static int drawQuads(int start, int end) {
        if (end <= start) {
            return 0;
        }
        glDrawElementsBaseVertex(GL_TRIANGLES, (end - start) * 6, GL_UNSIGNED_INT, 0L, start * 4);
        return 1;
    }

    private void bindChunk(GpuChunk chunk, Camera camera) {
        glBindVertexArray(chunk.vao);
        glUniform3f(uChunkOffset,
                chunk.originX - camera.position.x,
                chunk.originY - camera.position.y,
                chunk.originZ - camera.position.z);
        glUniform3f(uChunkOrigin, chunk.originX, chunk.originY, chunk.originZ);
    }

    private void collectVisible(Camera camera, LodLayout layout) {
        visible.clear();
        int camCx = Math.floorDiv((int) Math.floor(camera.position.x), Chunk.SIZE);
        int camCy = Math.floorDiv((int) Math.floor(camera.position.y), Chunk.SIZE);
        int camCz = Math.floorDiv((int) Math.floor(camera.position.z), Chunk.SIZE);
        if (caveCulling) {
            walk.run(camera, camCx, camCy, camCz, layout);
            return;
        }
        walk.visitedCount = 0;
        for (LongMap.Entry<GpuChunk> e : gpuChunks) {
            walk.visitedCount++;
            int x = ChunkPos.x(e.key);
            int y = ChunkPos.y(e.key);
            int z = ChunkPos.z(e.key);
            if (layout.inRegion(0, x, y, z) && isInFrustum(camera, x, y, z)) {
                visible.add(e.key);
            }
        }
    }

    private static boolean isInFrustum(Camera camera, int cx, int cy, int cz) {
        float half = Chunk.SIZE / 2f;
        float centerX = cx * Chunk.SIZE + half - camera.position.x;
        float centerY = cy * Chunk.SIZE + half - camera.position.y;
        float centerZ = cz * Chunk.SIZE + half - camera.position.z;
        return camera.frustum.boundsInFrustum(centerX, centerY, centerZ, half + 0.5f, half + 0.5f, half + 0.5f);
    }

    /** Breadth-first cave-visibility walk; fills {@link #visible} near to far. */
    private final class VisibilityWalk {
        private int[] stamps = new int[0];
        private int stamp;
        private int sizeH;
        private int sizeV;
        private int[] queueX = new int[0];
        private int[] queueY = new int[0];
        private int[] queueZ = new int[0];
        private byte[] queueEntry = new byte[0];
        private byte[] queueDirs = new byte[0];
        int visitedCount;

        /**
         * Walks out from the camera's chunk, staying inside the level-0 range of
         * {@code layout} (centred on the player's chunk, which can differ from the camera's).
         */
        void run(Camera camera, int camCx, int camCy, int camCz, LodLayout layout) {
            int radiusH = layout.radiusH(0);
            int radiusV = layout.radiusV(0);
            int offX = camCx - layout.centerX(0);
            int offY = camCy - layout.centerY(0);
            int offZ = camCz - layout.centerZ(0);
            // The camera chunk is at most a chunk or two from the player chunk.
            ensureCapacity(radiusH + 2, radiusV + 2);
            stamp++;
            int head = 0;
            int tail = 0;
            queueX[tail] = 0;
            queueY[tail] = 0;
            queueZ[tail] = 0;
            queueEntry[tail] = -1;
            queueDirs[tail] = 0;
            tail++;
            mark(0, 0, 0);
            float scale = radiusH / (float) radiusV;
            float limit = radiusH * radiusH + 0.5f;

            while (head < tail) {
                int dx = queueX[head];
                int dy = queueY[head];
                int dz = queueZ[head];
                int entryFace = queueEntry[head];
                int dirs = queueDirs[head];
                head++;
                long pos = ChunkPos.pack(camCx + dx, camCy + dy, camCz + dz);
                visible.add(pos);
                Chunk chunk = world.getChunk(pos);
                short connectivity = chunk == null ? ChunkConnectivity.FULLY_OPEN : chunk.connectivity();

                for (int face = 0; face < 6; face++) {
                    boolean goesBack = (dirs & (1 << ChunkConnectivity.opposite(face))) != 0;
                    if (goesBack) {
                        continue;
                    }
                    boolean passes = entryFace < 0 || ChunkConnectivity.connects(connectivity, entryFace, face);
                    if (!passes) {
                        continue;
                    }
                    int[] step = ChunkConnectivity.FACE_DIRS[face];
                    int nx = dx + step[0];
                    int ny = dy + step[1];
                    int nz = dz + step[2];
                    int rx = nx + offX;
                    int rz = nz + offZ;
                    float scaledY = (ny + offY) * scale;
                    boolean inRange = rx * rx + rz * rz + scaledY * scaledY <= limit;
                    if (!inRange || isMarked(nx, ny, nz)) {
                        continue;
                    }
                    mark(nx, ny, nz);
                    if (!isInFrustum(camera, camCx + nx, camCy + ny, camCz + nz)) {
                        continue;
                    }
                    queueX[tail] = nx;
                    queueY[tail] = ny;
                    queueZ[tail] = nz;
                    queueEntry[tail] = (byte) ChunkConnectivity.opposite(face);
                    queueDirs[tail] = (byte) (dirs | (1 << face));
                    tail++;
                }
            }
            visitedCount = tail;
        }

        private void ensureCapacity(int radiusH, int radiusV) {
            int h = 2 * radiusH + 3;
            int v = 2 * radiusV + 3;
            if (h != sizeH || v != sizeV) {
                sizeH = h;
                sizeV = v;
                int cells = h * h * v;
                stamps = new int[cells];
                queueX = new int[cells];
                queueY = new int[cells];
                queueZ = new int[cells];
                queueEntry = new byte[cells];
                queueDirs = new byte[cells];
                stamp = 0;
            }
        }

        private int cell(int dx, int dy, int dz) {
            int hx = dx + sizeH / 2;
            int hz = dz + sizeH / 2;
            int hy = dy + sizeV / 2;
            boolean outside = hx < 0 || hz < 0 || hy < 0 || hx >= sizeH || hz >= sizeH || hy >= sizeV;
            if (outside) {
                return -1;
            }
            return (hy * sizeH + hz) * sizeH + hx;
        }

        private boolean isMarked(int dx, int dy, int dz) {
            int c = cell(dx, dy, dz);
            return c < 0 || stamps[c] == stamp;
        }

        private void mark(int dx, int dy, int dz) {
            int c = cell(dx, dy, dz);
            if (c >= 0) {
                stamps[c] = stamp;
            }
        }
    }

    public void dispose() {
        for (GpuChunk chunk : gpuChunks.values()) {
            glDeleteVertexArrays(chunk.vao);
            glDeleteBuffers(chunk.vbo);
        }
        gpuChunks.clear();
        lod.dispose();
        shadows.dispose();
        plants.dispose();
        models.dispose();
        glDeleteBuffers(indexBuffer);
        shader.dispose();
    }
}
