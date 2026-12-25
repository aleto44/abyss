package com.example.abyss.render;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.LongArray;
import com.badlogic.gdx.utils.LongMap;
import com.badlogic.gdx.utils.Queue;
import com.example.abyss.engine.profile.Part;
import com.example.abyss.world.air.Air;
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
 * Draws chunk meshes. They lie in a few big buffers and each pass draws all it needs of one
 * with one call ({@link MeshPool}); all share one index buffer, because every quad uses the same 6-index
 * pattern.
 * <p>
 * Visibility is a breadth-first walk outward from the camera's chunk that only crosses
 * chunk faces connected through open space ({@link ChunkConnectivity}) and only moves
 * away from the camera. Underground, that skips everything behind solid rock.
 * <p>
 * Distant terrain ({@link LodMeshes}) is drawn after the near chunks with the same shader,
 * scaled up per level, skipping every part that finer terrain already covers.
 * <p>
 * A swap between levels of detail fades over {@link #FADE_SECONDS}: a near chunk drawn for the
 * first time, or unloaded, is drawn with the fade shader ({@link WorldShaders#FRAGMENT_FADE}),
 * showing a growing (or shrinking) share of its pixels while the distant terrain it replaces
 * (or that replaces it) shows the rest.
 */
public final class WorldRenderer implements ChunkMeshSink, LodStreamer.Sink {

    /** Size of a fine block's cube: what fine quads' positions are counted in. */
    static final float FINE_SCALE = 0.25f;
    /** Worst case: a 3D checkerboard exposes 6 faces on half the blocks of a chunk. */
    /** How many the index buffer has indices for: whatever has more is drawn in parts. */
    static final int MAX_QUADS_PER_CHUNK = Chunk.VOLUME / 2 * 6;
    private static final long UPLOAD_BUDGET_NANOS = 2_000_000L;
    /** How long a swap between levels of detail takes. */
    static final float FADE_SECONDS = 0.6f;
    /** {@code appearAt} of a chunk that doesn't fade in. */
    private static final float LONG_AGO = -1e9f;

    private static final class GpuChunk {
        final long pos;
        final int originX;
        final int originY;
        final int originZ;
        MeshPool.Place place;
        int opaqueQuads;
        int[] borderStart = new int[7];
        int transparentQuads;
        /** Quads of the chunk's fine blocks, from {@code fineStart}: positions in quarter blocks. */
        int fineStart;
        int fineQuads;
        int bytes;
        int[] plants = new int[0];
        /** When it was first uploaded, and when it was unloaded, on the renderer's clock. */
        float appearAt = LONG_AGO;
        float diedAt;
        /** Whether it was inside the level-0 region at the last check. */
        boolean inRegion = true;
        /** {@link #distantSides} as of those {@link LodMeshes#changes}. */
        int sides;
        int sidesOf = -1;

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
    private final MeshPool pool;
    private final Movers movers;
    /** Which of the movers' orders are for which cascade's shadows, and from where on for the models in view. */
    private final int[] castFrom = new int[ShadowMap.CASCADES + 1];
    private int modelsFrom;
    private int modelsTo;
    private final LongMap<ChunkMeshData> pendingUploads = new LongMap<>();
    private final Queue<Long> uploadOrder = new Queue<>();
    private long gpuBytes;

    private final int uViewProj;
    /** Seconds, for moving water. */
    private float time;
    private Air air;
    private final float[] cameraWind = new float[3];
    /** The pit's waterfall sheets, drawn as ribbons, and their spray; null until {@link #setWaterfalls}. */
    private WaterfallRenderer waterfalls;
    private SprayRenderer spray;
    private com.example.abyss.world.power.Powers powers;
    private DebrisRenderer debris;
    /** Oceania's moving sea surface, made the first time the camera is near it. */
    private OceaniaRenderer oceania;
    private SteamRenderer steam;
    /** What goes up and down the shaft in its thousands; null for none. */
    public com.example.abyss.mob.Swarms swarms;
    /** Whether they are drawn: not in a scene that is measured without them. */
    public boolean swarming = true;
    private SwarmRenderer swarm;
    private RaftRenderer rafts;
    /** People, animals and what they carry; null until {@link #setStage}. */
    private com.example.abyss.life.Stage stage;
    private LifeRenderer life;
    private Sheets sheets;
    private SheetRenderer paper;
    private float windX;
    private float windZ;
    private final int uScale;
    private final int uModel;
    private final int uCamera;
    private final ModelRenderer models;
    /** Half a chunk's diagonal. */
    private static final float CHUNK_RADIUS = Chunk.SIZE / 2f * 1.7321f;
    /** Models further than this aren't drawn. */
    private static final float MODEL_DISTANCE = 320f;
    private final ShadowMap shadows = new ShadowMap();
    private final LampShadows lampShadows = new LampShadows();
    private final WorldUniforms uniforms;
    private final PlantRenderer plants = new PlantRenderer();
    private final GlassRock glass;
    private boolean plantsOn = true;
    private boolean shadowsOn = true;
    private boolean shadowsDrawn;
    private OceanRenderer ocean;
    private SceneTarget sceneTarget;
    private final LodMeshes lod;

    /** The fade shader and its uniforms (see {@link WorldShaders#FRAGMENT_FADE}). */
    private final GlShader fadeShader;
    private final WorldUniforms fadeUniforms;
    private final int fViewProj;
    private final int fScale;
    private final int fModel;
    private final int fCamera;
    private final int fFade;
    /** Water's view of the scene behind it, for each of the two terrain shaders. */
    private final SeeThrough seeThrough;
    private final SeeThrough fadeSeeThrough;
    private int sceneColorCopy;
    private int sceneDepthCopy;
    private boolean fades = true;
    private final long clockStart = System.nanoTime();
    /** Seconds since the renderer was made, read once a frame, for fades. */
    private float clock;
    /** Set by {@link #setClock}: the clock no longer follows real time. */
    private boolean manualClock;
    /** Near chunks drawn this frame that are still fading in. */
    private final Array<GpuChunk> fadingNear = new Array<>(false, 64);
    /** Unloaded near chunks fading out; freed once they have. */
    private final Array<GpuChunk> dyingNear = new Array<>(false, 64);
    /**
     * Near chunks that left the level-0 region: drawn whole until the distant chunk over them
     * has arrived ({@link #KEPT}), then fading out over it.
     */
    private final Array<GpuChunk> leavingNear = new Array<>(false, 64);
    /** Chunks going out this frame and in view: {@link #dyingNear} and {@link #leavingNear}. */
    private final Array<GpuChunk> goingNear = new Array<>(false, 64);
    /** What changed this frame, for {@code SwapRecorder}: counts by kind. */
    final int[] events = new int[16];
    static final String[] EVENT_NAMES = {"nearNew", "nearRemesh", "nearRemoved", "nearLeft", "nearBack",
            "nearHanded", "lodNew", "lodRemesh", "lodRemovedFading", "lodRemovedQuiet", "octIn", "octOut", "lodEmpty"};

    private float lastCamX, lastCamY, lastCamZ;
    /** Distance from the camera of each near chunk uploaded for the first time, for {@code SwapRecorder}. */
    public final com.badlogic.gdx.utils.FloatArray arrivals = new com.badlogic.gdx.utils.FloatArray();

    /** The events since the last upload, as text. */
    public String frameEvents() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < EVENT_NAMES.length; i++) {
            int n = events[i] + lod.events[i];
            if (n > 0) {
                b.append(EVENT_NAMES[i]).append('=').append(n).append(' ');
            }
        }
        return b.toString();
    }

    /** {@code diedAt} of a chunk kept until distant terrain takes over from it. */
    private static final float KEPT = Float.POSITIVE_INFINITY;
    /** Another number whenever a near chunk has been meshed again: its caves may be open to other sides. */
    private int meshed;
    /** The near chunks in view this frame that don't fade, near to far. */
    private final Array<GpuChunk> inView = new Array<>(true, 1024);
    /** What the frame's shadow pass drew of near chunks. */
    private int shadowDrawCalls;
    private long shadowQuads;

    private final VisibilityWalk walk = new VisibilityWalk();
    private final LongArray visible = new LongArray(4096);
    private boolean caveCulling = true;
    private RenderStats lastStats = new RenderStats(0, 0, 0, 0, 0, 0, 0, 0, true, 0, 0, 0, 0, 0, 0, 0, 0);
    private int uploadsThisFrame;

    public WorldRenderer(World world) {
        this.world = world;
        glass = new GlassRock(world);
        shader = new GlShader(WorldShaders.VERTEX, WorldShaders.FRAGMENT);
        uViewProj = shader.uniform("u_viewProj");
        uScale = shader.uniform("u_scale");
        uModel = shader.uniform("u_model");
        uCamera = shader.uniform("u_camera");
        uniforms = new WorldUniforms(shader);
        fadeShader = new GlShader(WorldShaders.VERTEX, WorldShaders.FRAGMENT_FADE);
        fViewProj = fadeShader.uniform("u_viewProj");
        fScale = fadeShader.uniform("u_scale");
        fModel = fadeShader.uniform("u_model");
        fCamera = fadeShader.uniform("u_camera");
        fFade = fadeShader.uniform("u_fade");
        fadeUniforms = new WorldUniforms(fadeShader);
        seeThrough = new SeeThrough(shader);
        fadeSeeThrough = new SeeThrough(fadeShader);
        MeshPool.link(shader);
        MeshPool.link(fadeShader);
        Movers.link(shader);
        Movers.link(fadeShader);
        indexBuffer = createQuadIndexBuffer();
        pool = new MeshPool(indexBuffer);
        movers = new Movers(indexBuffer);
        models = new ModelRenderer(movers);
        lod = new LodMeshes(indexBuffer, shadows);
        lod.setL0Displayed(this::isNearChunkDisplayed);
        lod.setL0Uploaded(gpuChunks::containsKey);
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

    static int createQuadIndexBuffer() {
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
     * Draws the shadow map for this frame (see {@link ShadowMap}): what moves, over near chunks and distant terrain, which are only
     * drawn when they are other than before. Also gathers what moves for {@link #render}, so call it each frame, with shadows or without, once
     * all is in its place and before the scene target is bound; it leaves framebuffer 0
     * bound and the viewport changed. {@code layout} is this frame's, as for {@link #render}.
     */
    public void renderShadows(Camera camera, Atmosphere atmosphere, LodLayout layout) {
        lod.setLayout(layout);
        shadowsDrawn = false;
        shadowDrawCalls = 0;
        shadowQuads = 0;
        lod.shadowDrawCalls = 0;
        lod.shadowQuads = 0;
        Part.SHADOW_LIFE.begins();
        if (shadowsOn) {
            shadows.update(camera, atmosphere.heavens, clock);
        }
        gatherMovers(camera, atmosphere.lamps);
        if (!shadowsOn) {
            return;
        }
        boolean sun = shadows.light() == ShadowMap.SUN;
        Part.SHADOW_FAR.begins();
        if (sun) {
            lod.tellCasters();
        }
        shadows.begin();
        for (int i = 0; i < shadows.cascades(); i++) {
            if (shadows.stale(i, clock)) {
                Part.SHADOW_NEAR.begins();
                shadows.beginStill(i, clock);
                drawNearCasters(camera, i);
                // Distant terrain casts the sun's shadows too: a far mountain shades the ground here.
                Part.SHADOW_FAR.begins();
                if (sun) {
                    lod.drawShadowCasters(camera, shadows, i);
                }
            }
            Part.SHADOW_LIFE.begins();
            shadows.beginMoving(i, castFrom[i + 1] > castFrom[i]);
            movers.draw(castFrom[i], castFrom[i + 1]);
        }
        Part.SHADOW_LAMPS.begins();
        lampShadows.draw(movers);
        Part.OTHER.begins();
        shadows.end();
        shadowsDrawn = true;
    }

    /** Writes down who and what moves about, casts shadows and is in view this frame, and sends it to the card. */
    private void gatherMovers(Camera camera, LampTextures lamps) {
        movers.clear();
        if (stage != null) {
            life.gather(stage);
        }
        models.gather(camera);
        boolean rafting = rafts != null && air != null;
        if (rafting) {
            rafts.gather(camera, air);
        }
        for (int i = 0; i < ShadowMap.CASCADES; i++) {
            castFrom[i] = movers.orders();
            if (!shadowsOn || i >= shadows.cascades()) {
                continue;
            }
            float reach = ShadowMap.RADIUS[i] * 1.5f;
            models.cast(shadows, i, reach);
            if (rafting) {
                rafts.cast(shadows, i, reach);
            }
            if (stage != null) {
                life.cast(stage, shadows, i);
            }
        }
        castFrom[ShadowMap.CASCADES] = movers.orders();
        if (lamps != null) {
            lamps.shadows = lampShadows;
        }
        if (shadowsOn && stage != null && lamps != null) {
            Part.SHADOW_LAMPS.begins();
            lampShadows.gather(stage, life, lamps, camera, movers);
            Part.SHADOW_LIFE.begins();
        } else {
            lampShadows.clear();
        }
        modelsFrom = movers.orders();
        models.show(camera, MODEL_DISTANCE);
        if (rafting) {
            rafts.show(camera);
        }
        modelsTo = movers.orders();
        if (stage != null) {
            life.show(stage, camera);
        }
        movers.send();
    }

    /** Draws the near chunks that cast shadows into a cascade. */
    private void drawNearCasters(Camera camera, int cascade) {
        int calls = pool.calls;
        long quads = pool.quads;
        float half = Chunk.SIZE / 2f;
        casters.clear();
        for (GpuChunk chunk : gpuChunks.values()) {
            if (chunk.opaqueQuads == 0 && chunk.fineQuads == 0) {
                continue;
            }
            float cx = chunk.originX + half - camera.position.x;
            float cy = chunk.originY + half - camera.position.y;
            float cz = chunk.originZ + half - camera.position.z;
            if (!shadows.touches(cascade, cx, cy, cz, CHUNK_RADIUS)) {
                continue;
            }
            pool.add(chunk.place, 0, chunk.opaqueQuads);
            if (chunk.fineQuads > 0) {
                casters.add(chunk);
            }
        }
        glUniform1f(shadows.uScale, 1f);
        pool.draw();
        for (int i = 0; i < casters.size; i++) {
            GpuChunk chunk = casters.get(i);
            pool.add(chunk.place, chunk.fineStart, chunk.fineStart + chunk.fineQuads);
        }
        glUniform1f(shadows.uScale, FINE_SCALE);
        pool.draw();
        glUniform1f(shadows.uScale, 1f);
        shadowDrawCalls += pool.calls - calls;
        shadowQuads += pool.quads - quads;
    }

    /** Those with fine blocks among the near chunks that cast shadows into a cascade, while it is drawn. */
    private final Array<GpuChunk> casters = new Array<>(false, 256);

    /** A near chunk that casts shadows has come, changed or gone. */
    private void touchShadows(GpuChunk chunk) {
        if (chunk.opaqueQuads > 0 || chunk.fineQuads > 0) {
            float half = Chunk.SIZE / 2f;
            shadows.touch(chunk.originX + half, chunk.originY + half, chunk.originZ + half, CHUNK_RADIUS);
        }
    }

    /** Models placed in the world, drawn every frame (see {@link ModelRenderer}). */
    public java.util.List<ModelRenderer.Instance> models() {
        return models.instances();
    }

    /** Models that are placed anew each frame, apart from {@link #models}: clear it and fill it. */
    public java.util.List<ModelRenderer.Instance> movingModels() {
        return models.moving;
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

    /**
     * Whether swaps between levels of detail fade. Captured pictures turn it off, so none is
     * caught halfway.
     */
    public void setFades(boolean fades) {
        this.fades = fades;
        lod.setFades(fades);
        shadows.setPatient(fades);
    }

    /** Whether any near or distant mesh is still waiting to go to the GPU, as of now. */
    public boolean hasPendingUploads() {
        return pendingUploads.size > 0 || lod.pendingCount() > 0 || shadows.waits();
    }

    /** Whether a near chunk's mesh is on its way to the graphics card. */
    public boolean uploads(long pos) {
        return pendingUploads.containsKey(pos);
    }

    // ------------------------------------------------------------------
    // ChunkMeshSink: called by the streamer on the main thread
    // ------------------------------------------------------------------

    @Override
    public void acceptMesh(long pos, ChunkMeshData mesh) {
        lod.changed(0, pos);
        meshed++;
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
        lod.changed(0, pos);
        pendingUploads.remove(pos);
        GpuChunk chunk = gpuChunks.remove(pos);
        if (chunk == null) {
            return;
        }
        touchShadows(chunk);
        // Out of range: the distant terrain taking its place is drawn whole at once, and the
        // chunk fades out over it.
        boolean leaving = leavingNear.removeValue(chunk, true);
        events[2]++;
        if (fades) {
            if (!leaving || chunk.diedAt == KEPT) {
                chunk.diedAt = clock;
            }
            dyingNear.add(chunk);
        } else {
            release(chunk);
        }
    }

    /**
     * Notices near chunks leaving and re-entering the level-0 region. One that leaves stays
     * drawn until the distant chunk over it has arrived, then fades out over it while that
     * fades in; one that comes back fades in while the distant octant over it fades out.
     */
    private void trackRegion(LodLayout layout, boolean drawLod) {
        boolean sure = trackedOf == lod.changes();
        trackedOf = lod.changes();
        for (GpuChunk chunk : sure ? NONE : gpuChunks.values()) {
            boolean in = layout.inRegion(0, ChunkPos.x(chunk.pos), ChunkPos.y(chunk.pos), ChunkPos.z(chunk.pos));
            if (in == chunk.inRegion) {
                continue;
            }
            chunk.inRegion = in;
            if (!in) {
                chunk.diedAt = KEPT;
                leavingNear.add(chunk);
                events[3]++;
            } else if (leavingNear.removeValue(chunk, true)) {
                // Picks up where its fade out had got to (whole, if it hadn't begun).
                chunk.appearAt = clock - (1f - goneShare(chunk)) * FADE_SECONDS;
            } else {
                chunk.appearAt = fades ? clock : LONG_AGO;
            }
            if (in) {
                events[4]++;
            }
        }
        for (int i = leavingNear.size - 1; i >= 0; i--) {
            GpuChunk chunk = leavingNear.get(i);
            if (chunk.diedAt == KEPT && (!drawLod || lod.hasArrived(1, Math.floorDiv(ChunkPos.x(chunk.pos), 2),
                    Math.floorDiv(ChunkPos.y(chunk.pos), 2), Math.floorDiv(ChunkPos.z(chunk.pos), 2)))) {
                chunk.diedAt = fades ? clock : LONG_AGO;
                events[5]++;
            }
            if (chunk.diedAt != KEPT && clock - chunk.diedAt >= FADE_SECONDS) {
                leavingNear.removeIndex(i);
            }
        }
    }

    private static final Iterable<GpuChunk> NONE = java.util.List.of();
    /** The {@link LodMeshes#changes} up to which near chunks were looked through for ones that left the region or came back. */
    private int trackedOf = -1;

    /** How far a going chunk has faded out, 0..1 (0 while kept). */
    private float goneShare(GpuChunk chunk) {
        return chunk.diedAt == KEPT ? 0f : Math.max(0f, Math.min(1f, (clock - chunk.diedAt) / FADE_SECONDS));
    }

    private void deleteGpuChunk(long pos) {
        GpuChunk chunk = gpuChunks.remove(pos);
        if (chunk != null) {
            touchShadows(chunk);
            release(chunk);
        }
    }

    private void release(GpuChunk chunk) {
        pool.free(chunk.place);
        gpuBytes -= chunk.bytes;
    }

    /**
     * Reads the clock for this frame's fades, then uploads queued meshes until the time budget
     * runs out, then distant-terrain meshes.
     */
    public void uploadPending() {
        if (!manualClock) {
            clock = (System.nanoTime() - clockStart) / 1e9f;
        }
        java.util.Arrays.fill(events, 0);
        java.util.Arrays.fill(lod.events, 0);
        Part.UPLOAD_NEAR.begins();
        uploadNear();
        Part.UPLOAD_FAR.begins();
        lod.uploadPending(clock);
    }

    /**
     * Sets the clock fades run on, in seconds, and keeps it there instead of following real
     * time: for recordings that step time by a fixed amount a frame.
     */
    public void setClock(float seconds) {
        manualClock = true;
        clock = seconds;
    }

    /** Whether some swap between levels of detail was still fading in the last frame drawn. */
    public boolean hasFades() {
        return fadingNear.size > 0 || dyingNear.size > 0 || leavingNear.size > 0 || lod.hasFades();
    }

    private boolean isFadingIn(GpuChunk chunk) {
        return chunk.appearAt > clock - FADE_SECONDS;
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
            gpuChunks.put(pos, chunk);
            chunk.appearAt = fades ? clock : LONG_AGO;
            events[0]++;
            float dx = chunk.originX + 16 - lastCamX, dy = chunk.originY + 16 - lastCamY, dz = chunk.originZ + 16 - lastCamZ;
            arrivals.add((float) Math.sqrt(dx * dx + dy * dy + dz * dz));
        } else {
            events[1]++;
            pool.free(chunk.place);
        }
        chunk.place = pool.put(mesh.vertices(), chunk.originX, chunk.originY, chunk.originZ, 1f);
        gpuBytes += mesh.byteSize() - chunk.bytes;
        chunk.bytes = mesh.byteSize();
        lod.changed(0, pos);
        touchShadows(chunk); // what it was
        chunk.opaqueQuads = mesh.opaqueQuads();
        chunk.borderStart = mesh.borderStart();
        chunk.transparentQuads = mesh.transparentQuads();
        chunk.fineStart = mesh.fineStart();
        chunk.fineQuads = mesh.fineQuads();
        chunk.plants = mesh.plants();
        touchShadows(chunk); // and what it is
    }

    // ------------------------------------------------------------------
    // Drawing
    // ------------------------------------------------------------------

    /** Draws these waterfall sheets as ribbons from now on (their blocks have no faces). */
    public void setWaterfalls(java.util.List<com.example.abyss.world.gen.island.Waterfalls.Sheet> sheets) {
        if (waterfalls != null) {
            waterfalls.dispose();
            spray.dispose();
        }
        waterfalls = new WaterfallRenderer(sheets);
        spray = new SprayRenderer(sheets);
    }

    /** Draws what these throw into the air, and the boulder being carried. */
    public void setPowers(com.example.abyss.world.power.Powers powers) {
        this.powers = powers;
        if (debris == null) {
            debris = new DebrisRenderer();
        }
    }

    /** Steam and mist for the world with this seed: the Boiler's vents, the eruption, the geyser, sea mist. */
    public void setSteam(long seed) {
        if (steam != null) {
            steam.dispose();
        }
        steam = new SteamRenderer(seed);
    }

    /** The shade of the floating islands of the world with this seed ({@link IslandShadeTexture}). */
    public void setIsles(long seed) {
        shadows.setIsles(seed);
    }

    /** What pushes the floating logs about. */
    public void wake(com.example.abyss.world.water.Rafts.Wake wake) {
        if (rafts != null) {
            rafts.wake(wake);
        }
    }

    /** Oceania's floating rafts for the world with this seed, riding the waves ({@link RaftRenderer}). */
    public void setRafts(long seed) {
        rafts = new RaftRenderer(seed, movers);
    }

    /** Draws whoever is on this stage each frame; with {@code gradually}, those who come in sight at once appear over some frames. */
    public void setStage(com.example.abyss.life.Stage stage, boolean gradually) {
        this.stage = stage;
        if (life == null) {
            life = new LifeRenderer(movers);
        }
        life.most = gradually ? 3 : Integer.MAX_VALUE;
    }

    /** Tells of anybody on a stage whether they or their shadow can be in view of a camera, as it is when asked. */
    public com.example.abyss.life.Stage.Sight sight(Camera camera) {
        return (x, y, z, reach) -> {
            float[] light = shadowsOn ? shadows.towardsLight(camera.position.x, camera.position.y, camera.position.z) : NO_LIGHT;
            return camera.seesShadowed(x, y, z, reach + SHADOW_EDGE, light)
                    || lampShadows.near && x * x + y * y + z * z < THROWN_FROM * THROWN_FROM && camera.frustum.sphereInFrustum(x, y, z, reach + THROWN);
        };
    }

    private static final float[] NO_LIGHT = {0f, 0f, 0f};
    /** How far a shadow from a lamp falls that somebody would miss, in blocks, and up to where whoever throws one out of view matters. */
    private static final float THROWN = 6f;
    private static final float THROWN_FROM = 24f;
    /** Blocks beside a figure's shadow that it still darkens a little: some texels of the widest cascade it is in. */
    private static final float SHADOW_EDGE = 2f;

    /** Draws what is on these sheets each frame, over all else. */
    public void setSheets(Sheets sheets) {
        this.sheets = sheets;
        if (paper == null) {
            paper = new SheetRenderer();
        }
    }

    /** Figures drawn last frame, and their quads. */
    public long[] lifeDrawn() {
        return life == null ? new long[2] : new long[]{life.drawn, life.quads};
    }

    /**
     * The world's clock and wind ({@link Air}): water, plants and spray move on its time, plants
     * lean with the wind at the camera, spray drifts with the wind where it is.
     */
    public void setAir(Air air) {
        this.air = air;
    }

    /**
     * Draws near chunks inside {@code layout}'s level-0 range and, when {@code drawLod} is
     * set, the distant terrain beyond it.
     */
    public void render(Camera camera, Atmosphere atmosphere, LodLayout layout, boolean drawLod) {
        if (air != null) {
            time = air.drawTime();
            air.wind(camera.position.x, camera.position.y, camera.position.z, cameraWind);
            windX = cameraWind[0];
            windZ = cameraWind[2];
        }
        lod.setLayout(layout);
        lastCamX = camera.position.x;
        lastCamY = camera.position.y;
        lastCamZ = camera.position.z;
        Part.CULL.begins();
        collectVisible(camera, layout);
        if (drawLod) {
            lod.collectVisible(camera, clock);
        }
        fadingNear.clear();
        trackRegion(layout, drawLod);
        goingNear.clear();
        for (int i = 0; i < leavingNear.size; i++) {
            GpuChunk chunk = leavingNear.get(i);
            if (isInFrustum(camera, ChunkPos.x(chunk.pos), ChunkPos.y(chunk.pos), ChunkPos.z(chunk.pos))) {
                goingNear.add(chunk);
            }
        }
        for (int i = dyingNear.size - 1; i >= 0; i--) {
            GpuChunk chunk = dyingNear.get(i);
            if (clock - chunk.diedAt >= FADE_SECONDS) {
                release(chunk);
                dyingNear.removeIndex(i);
            } else if (isInFrustum(camera, ChunkPos.x(chunk.pos), ChunkPos.y(chunk.pos), ChunkPos.z(chunk.pos))) {
                goingNear.add(chunk);
            }
        }

        Part.NEAR.begins();
        shader.use();
        glUniformMatrix4fv(uViewProj, false, camera.viewProjection.val);
        uniforms.set(atmosphere, time, shadows, shadowsDrawn);
        glUniform1f(uScale, 1f);
        glUniform1i(uModel, 0);
        glUniform3f(uCamera, camera.position.x, camera.position.y, camera.position.z);
        seeThrough.set(false, camera, 0, 0);

        glEnable(GL_DEPTH_TEST);
        glDepthFunc(camera.depthFunc());
        glDepthMask(true);
        glEnable(GL_CULL_FACE);
        glCullFace(GL_BACK);
        glFrontFace(GL_CCW);
        glDisable(GL_BLEND);

        pool.calls = 0;
        pool.quads = 0;
        int drawn = 0;
        int rest = 32;
        inView.clear();
        for (int i = 0; i < visible.size; i++) {
            GpuChunk chunk = gpuChunks.get(visible.get(i));
            if (chunk == null) {
                continue;
            }
            if (isFadingIn(chunk)) {
                fadingNear.add(chunk);
                continue;
            }
            inView.add(chunk);
            if (addOpaque(chunk, layout, drawLod, false)) {
                drawn++;
            }
            if (drawn == rest) { // what is near hides much of the rest, if it is there first
                pool.draw();
                rest *= 2;
            }
        }
        pool.draw();
        // Fine blocks' cubes: positions in quarter blocks.
        for (int i = 0; i < inView.size; i++) {
            GpuChunk chunk = inView.get(i);
            pool.add(chunk.place, chunk.fineStart, chunk.fineStart + chunk.fineQuads);
        }
        glUniform1f(uScale, FINE_SCALE);
        pool.draw();
        glUniform1f(uScale, 1f);
        Part.MODELS.begins();
        if (modelsTo > modelsFrom) {
            glUniform1i(uModel, 1);
            movers.draw(modelsFrom, modelsTo);
            glUniform1i(uModel, 0);
        }
        Part.FAR.begins();
        if (drawLod) {
            lod.drawOpaque(uScale);
        }
        Part.FIGURES.begins();
        if (stage != null) {
            life.draw(stage, camera, atmosphere, time, shadows, shadowsDrawn);
            shader.use();
        }
        Part.FADES.begins();
        if (powers != null && air != null) {
            debris.draw(camera, atmosphere, air, powers, shadows, shadowsDrawn);
            shader.use();
        }
        if (swarms != null && air != null && swarming) {
            if (swarm == null) {
                swarm = new SwarmRenderer();
            }
            swarm.draw(camera, atmosphere, air, swarms, shadows, shadowsDrawn);
            shader.use();
        }
        drawFades(camera, atmosphere, layout, drawLod, false);
        if (atmosphere.glasses > 0 && glass.any(camera, atmosphere)) {
            drawGlass(camera, atmosphere, layout, drawLod);
        }
        Part.PLANTS.begins();
        if (plantsOn) {
            drawPlants(camera, atmosphere);
        }
        Part.SEA.begins();
        shader.use();
        if (ocean != null && ocean.inView(camera)) {
            ocean.draw(camera, atmosphere, sceneTarget.copyDepth());
            shader.use();
            glDepthFunc(camera.depthFunc());
        }
        if (air != null && OceaniaRenderer.inView(camera)) {
            if (oceania == null) {
                oceania = new OceaniaRenderer();
            }
            oceania.draw(camera, atmosphere, air, sceneTarget != null ? sceneTarget.copyDepth() : 0, shadows, shadowsDrawn);
            shader.use();
            glDepthFunc(camera.depthFunc());
        }

        Part.WATER.begins();
        // Water shows the scene behind it from copies of what is drawn so far, and steam looks at how far off that is.
        boolean water = seesWater(drawLod);
        boolean steams = steam != null && air != null && steam.inView(camera, atmosphere, air);
        sceneDepthCopy = sceneTarget != null && (water || steams) ? sceneTarget.copyDepth() : 0;
        sceneColorCopy = sceneDepthCopy != 0 && water ? sceneTarget.copyColor() : 0;
        seeThrough.set(sceneColorCopy != 0, camera, sceneColorCopy, sceneDepthCopy);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glDepthMask(false);
        glDisable(GL_CULL_FACE);
        if (drawLod) {
            lod.drawTransparent(camera);
        }
        for (int i = inView.size - 1; i >= 0; i--) {
            GpuChunk chunk = inView.get(i);
            pool.addInTurn(chunk.place, chunk.borderStart[6], chunk.borderStart[6] + chunk.transparentQuads);
        }
        pool.draw();
        drawFades(camera, atmosphere, layout, drawLod, true);
        Part.MIST.begins();
        if (waterfalls != null) {
            waterfalls.draw(camera, atmosphere, time, shadows, shadowsDrawn);
            if (air != null) {
                spray.draw(camera, atmosphere, air, shadows, shadowsDrawn);
            }
        }
        if (steams) {
            steam.draw(camera, atmosphere, air, sceneDepthCopy, shadows, shadowsDrawn);
        }
        Part.PAPER.begins();
        if (sheets != null) {
            paper.draw(sheets, camera, atmosphere, time, shadows, shadowsDrawn);
        }
        Part.OTHER.begins();
        int drawCalls = pool.calls;
        long quads = pool.quads;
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
                lodDrawn ? lod.drawnChunks : 0, lodDrawn ? lod.drawCalls() : 0, lodDrawn ? lod.drawnQuads() : 0,
                lod.pendingCount(), shadowDrawCalls + lod.shadowDrawCalls, shadowQuads + lod.shadowQuads);
    }

    /** Whether any water in view is to be drawn, whole or fading. */
    private boolean seesWater(boolean drawLod) {
        if (fadingNear.size > 0 || goingNear.size > 0) {
            return true;
        }
        for (int i = 0; i < inView.size; i++) {
            if (inView.get(i).transparentQuads != 0) {
                return true;
            }
        }
        return drawLod && lod.seesWater();
    }

    /**
     * Has a near chunk's own opaque faces drawn, then the borders of sides that meet distant
     * terrain; a side's border directly after the previous range joins it in one piece.
     *
     * @param now whether at once, or with the others
     * @return whether there is anything
     */
    private boolean addOpaque(GpuChunk chunk, LodLayout layout, boolean drawLod, boolean now) {
        int[] border = chunk.borderStart;
        int sides = drawLod && border[6] > border[0] ? distantSides(chunk, layout) : 0;
        if (chunk.opaqueQuads == 0 && sides == 0) {
            return false;
        }
        int runStart = 0;
        int runEnd = chunk.opaqueQuads;
        for (int d = 0; d < 6; d++) {
            if ((sides & (1 << d)) == 0 || border[d] == border[d + 1]) {
                continue;
            }
            if (border[d] != runEnd) {
                draw(chunk, runStart, runEnd, now);
                runStart = border[d];
            }
            runEnd = border[d + 1];
        }
        draw(chunk, runStart, runEnd, now);
        return true;
    }

    private void draw(GpuChunk chunk, int start, int end, boolean now) {
        if (now) {
            pool.drawNow(chunk.place, start, end);
        } else {
            pool.add(chunk.place, start, end);
        }
    }

    /**
     * Draws everything in the middle of a swap between levels of detail with the fade shader:
     * near chunks fading in, unloaded near chunks fading out, and distant terrain doing either.
     * With {@code transparent}, their see-through quads instead of their opaque ones. Leaves the
     * normal shader in use.
     */
    private void drawFades(Camera camera, Atmosphere atmosphere, LodLayout layout, boolean drawLod, boolean transparent) {
        boolean distant = drawLod && lod.hasFades();
        if (fadingNear.size == 0 && goingNear.size == 0 && !distant) {
            return;
        }
        fadeShader.use();
        glUniformMatrix4fv(fViewProj, false, camera.viewProjection.val);
        fadeUniforms.set(atmosphere, time, shadows, shadowsDrawn);
        glUniform1i(fModel, 0);
        glUniform3f(fCamera, camera.position.x, camera.position.y, camera.position.z);
        fadeSeeThrough.set(transparent && sceneColorCopy != 0, camera, sceneColorCopy, sceneDepthCopy);
        glUniform1f(fScale, 1f);
        pool.unbound();
        for (int pass = 0; pass < 2; pass++) {
            Array<GpuChunk> chunks = pass == 0 ? fadingNear : goingNear;
            for (int i = 0; i < chunks.size; i++) {
                GpuChunk chunk = chunks.get(i);
                float progress = pass == 0 ? Math.min(1f, (clock - chunk.appearAt) / FADE_SECONDS) : goneShare(chunk);
                glUniform2f(fFade, progress, pass == 0 ? 1f : 0f);
                if (transparent) {
                    pool.drawNow(chunk.place, chunk.borderStart[6], chunk.borderStart[6] + chunk.transparentQuads);
                    continue;
                }
                // A chunk going out draws no borders: the distant terrain now beside it has its own.
                addOpaque(chunk, layout, drawLod && pass == 0, true);
                if (chunk.fineQuads > 0) {
                    glUniform1f(fScale, FINE_SCALE);
                    pool.drawNow(chunk.place, chunk.fineStart, chunk.fineStart + chunk.fineQuads);
                    glUniform1f(fScale, 1f);
                }
            }
        }
        if (distant) {
            lod.drawFades(fScale, fFade, transparent);
        }
        shader.use();
    }

    /** Blocks past a lantern's reach up to which what rock hides is drawn, for whoever looks through it into something larger. */
    private static final float BEHIND = 40f;
    private final Array<GpuChunk> throughGlass = new Array<>(false, 64);

    /** Draws rock near a Rock-sight Lantern as glass, with what is behind it ({@link GlassRock}). Caves nobody can see otherwise are drawn too. */
    private void drawGlass(Camera camera, Atmosphere atmosphere, LodLayout layout, boolean drawLod) {
        int depth = sceneTarget == null ? 0 : sceneTarget.copyDepth();
        if (depth == 0) {
            return;
        }
        GlassRock.Program p = glass.behind(world, camera, atmosphere, depth, sceneTarget.width(), sceneTarget.height(), time, shadows, shadowsDrawn);
        gatherGlass(camera, atmosphere, BEHIND);
        drawGathered(p, layout, drawLod);
        glUniform1i(p.model, 1);
        movers.draw(modelsFrom, modelsTo);
        if (stage != null) {
            life.drawBehind(camera, atmosphere, time, shadows, shadowsDrawn, glass);
        }
        sceneTarget.again();
        p = glass.faces(camera, time, shadows, shadowsDrawn);
        gatherGlass(camera, atmosphere, 1f);
        // Over the same faces, a hair nearer.
        glEnable(GL_POLYGON_OFFSET_FILL);
        glPolygonOffset(camera.reversedZ ? 0.1f : -0.1f, camera.reversedZ ? 4f : -4f);
        glDepthMask(false);
        glEnable(GL_BLEND);
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        drawGathered(p, layout, drawLod);
        glDisable(GL_BLEND);
        glDepthMask(true);
        glDisable(GL_POLYGON_OFFSET_FILL);
        shader.use();
    }

    /** The near chunks in view within so many blocks more than the lanterns reach, whether anything hides them or not. */
    private void gatherGlass(Camera camera, Atmosphere atmosphere, float more) {
        throughGlass.clear();
        float half = Chunk.SIZE / 2f;
        for (GpuChunk chunk : gpuChunks.values()) {
            if (glass.reaches(chunk.originX + half, chunk.originY + half, chunk.originZ + half, half, more) && !isFadingIn(chunk)
                    && isInFrustum(camera, ChunkPos.x(chunk.pos), ChunkPos.y(chunk.pos), ChunkPos.z(chunk.pos))) {
                throughGlass.add(chunk);
            }
        }
    }

    private void drawGathered(GlassRock.Program p, LodLayout layout, boolean drawLod) {
        for (GpuChunk chunk : throughGlass) {
            addOpaque(chunk, layout, drawLod, false);
        }
        pool.draw();
        for (GpuChunk chunk : throughGlass) {
            pool.add(chunk.place, chunk.fineStart, chunk.fineStart + chunk.fineQuads);
        }
        glUniform1f(p.scale, FINE_SCALE);
        pool.draw();
        glUniform1f(p.scale, 1f);
    }

    /** Asked each frame for the plants that grow on what moves. */
    public java.util.function.Consumer<Planting> sown;

    /** Gathers the plants of visible chunks within reach and draws them. */
    private void drawPlants(Camera camera, Atmosphere atmosphere) {
        plants.beginGather();
        float reach = PlantRenderer.RADIUS + Chunk.SIZE;
        float half = Chunk.SIZE / 2f;
        for (int k = 0; k < 2; k++) {
            Array<GpuChunk> some = k == 0 ? inView : fadingNear;
            for (int i = 0; i < some.size; i++) {
                GpuChunk chunk = some.get(i);
                if (chunk.plants.length == 0) {
                    continue;
                }
                float ox = chunk.originX - camera.position.x;
                float oy = chunk.originY - camera.position.y;
                float oz = chunk.originZ - camera.position.z;
                float cx = ox + half, cy = oy + half, cz = oz + half;
                if (cx * cx + cy * cy + cz * cz <= reach * reach) {
                    plants.gather(chunk.plants, ox, oy, oz);
                }
            }
        }
        if (sown != null) {
            sown.accept((x, y, z, kind, dark, seed) ->
                    plants.gather((float) (x - camera.position.x), (float) (y - camera.position.y), (float) (z - camera.position.z), kind, dark, seed));
        }
        plants.draw(camera, atmosphere, time, windX, windZ, shadows, shadowsDrawn);
    }

    /**
     * Bit d set when the neighbour of a near chunk on side d is not drawn as a near chunk, so
     * distant terrain is there and the chunk's border on that side must be drawn.
     */
    private int distantSides(GpuChunk chunk, LodLayout layout) {
        if (chunk.sidesOf == lod.changes()) {
            return chunk.sides;
        }
        int x = ChunkPos.x(chunk.pos);
        int y = ChunkPos.y(chunk.pos);
        int z = ChunkPos.z(chunk.pos);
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
        chunk.sides = sides;
        chunk.sidesOf = lod.changes();
        return sides;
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
        return camera.sees(centerX, centerY, centerZ, half + 0.5f);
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
        private int[] openStamps = new int[0];
        private short[] open = new short[0];
        private int openStamp = 1;
        private int openX;
        private int openY;
        private int openZ;
        private int openComings = -1;
        private int openMeshed;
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
            if (camCx != openX || camCy != openY || camCz != openZ || world.comings() != openComings || meshed != openMeshed) {
                openX = camCx;
                openY = camCy;
                openZ = camCz;
                openComings = world.comings();
                openMeshed = meshed;
                openStamp++;
            }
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
                short connectivity = connectivity(cell(dx, dy, dz), pos);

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
                    boolean inRange = rx * rx + rz * rz + scaledY * scaledY <= limit || layout.isAlso(camCx + nx, camCy + ny, camCz + nz);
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
                openStamps = new int[cells];
                open = new short[cells];
                openStamp = 1;
                queueX = new int[cells];
                queueY = new int[cells];
                queueZ = new int[cells];
                queueEntry = new byte[cells];
                queueDirs = new byte[cells];
                stamp = 0;
            }
        }

        /** Which sides of a chunk are open to which others: looked up once, until chunks come, go or change, or the camera is in another. */
        private short connectivity(int cell, long pos) {
            if (cell >= 0 && openStamps[cell] == openStamp) {
                return open[cell];
            }
            Chunk chunk = world.getChunk(pos);
            short connectivity = chunk == null ? ChunkConnectivity.FULLY_OPEN : chunk.connectivity();
            if (cell >= 0) {
                openStamps[cell] = openStamp;
                open[cell] = connectivity;
            }
            return connectivity;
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
        gpuChunks.clear();
        dyingNear.clear();
        pool.dispose();
        lod.dispose();
        if (debris != null) {
            debris.dispose();
        }
        shadows.dispose();
        lampShadows.dispose();
        glass.dispose();
        plants.dispose();
        if (waterfalls != null) {
            waterfalls.dispose();
            spray.dispose();
        }
        if (oceania != null) {
            oceania.dispose();
        }
        if (steam != null) {
            steam.dispose();
        }
        if (swarm != null) {
            swarm.dispose();
        }
        if (life != null) {
            life.dispose();
        }
        if (paper != null) {
            paper.dispose();
        }
        movers.dispose();
        glDeleteBuffers(indexBuffer);
        shader.dispose();
        fadeShader.dispose();
    }

    /**
     * The uniforms of water's see-through pass in one terrain shader (which must be in use when
     * {@link #set} is called): the scene's colour and depth copies on texture units 4 and 5.
     */
    private static final class SeeThrough {
        static final int COLOR_UNIT = 4;
        static final int DEPTH_UNIT = 5;
        private final int on;
        private final int color;
        private final int depth;
        private final int viewport;
        private final int forward;
        private final int near;

        SeeThrough(GlShader shader) {
            on = shader.uniform("u_seeThrough");
            color = shader.uniform("u_sceneColor");
            depth = shader.uniform("u_sceneDepth");
            viewport = shader.uniform("u_viewport");
            forward = shader.uniform("u_camForward");
            near = shader.uniform("u_near");
        }

        void set(boolean enabled, Camera camera, int colorTexture, int depthTexture) {
            glUniform1i(on, enabled ? 1 : 0);
            glUniform1i(color, COLOR_UNIT);
            glUniform1i(depth, DEPTH_UNIT);
            if (!enabled) {
                return;
            }
            glUniform2f(viewport, camera.viewportWidth, camera.viewportHeight);
            glUniform3f(forward, camera.direction.x, camera.direction.y, camera.direction.z);
            glUniform1f(near, camera.near);
            glActiveTexture(GL_TEXTURE0 + COLOR_UNIT);
            glBindTexture(GL_TEXTURE_2D, colorTexture);
            glActiveTexture(GL_TEXTURE0 + DEPTH_UNIT);
            glBindTexture(GL_TEXTURE_2D, depthTexture);
            glActiveTexture(GL_TEXTURE0);
        }
    }
}
