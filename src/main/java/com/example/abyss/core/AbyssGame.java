package com.example.abyss.core;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.example.abyss.WorldConstants;
import com.example.abyss.debug.DebugOverlay;
import com.example.abyss.engine.jobs.JobSystem;
import com.example.abyss.engine.profile.FrameProfiler;
import com.example.abyss.engine.profile.GpuTimer;
import com.example.abyss.entity.BlockRaycast;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.model.Models;
import com.example.abyss.render.Atmosphere;
import com.example.abyss.render.Camera;
import com.example.abyss.render.ModelRenderer;
import com.example.abyss.render.OceanRenderer;
import com.example.abyss.render.RenderStats;
import com.example.abyss.render.SceneTarget;
import com.example.abyss.render.SkyRenderer;
import com.example.abyss.render.WorldRenderer;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.lod.LodLayout;
import com.example.abyss.world.lod.LodStats;
import com.example.abyss.world.lod.LodStreamer;
import com.example.abyss.world.stream.ChunkStreamer;
import com.example.abyss.world.stream.StreamerStats;
import com.example.abyss.world.voxel.VoxelType;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

/**
 * The game: owns the world, streaming, rendering and the player, and runs the frame.
 * Simulation runs at a fixed 60 ticks per second; rendering interpolates between ticks.
 */
public final class AbyssGame extends ApplicationAdapter {

    public static final long SEED = 42L;
    private static final float TICK_SECONDS = 1f / 60f;
    private static final int MAX_TICKS_PER_FRAME = 5;
    private static final float REACH = 7f;
    private static final float MOUSE_SENSITIVITY = 0.12f;
    private static final double SPAWN_X = 1250.5;
    private static final double SPAWN_Y = 160;
    private static final double SPAWN_Z = 0.5;

    private static final VoxelType[] HOTBAR = {
            VoxelType.STONE, VoxelType.DIRT, VoxelType.GRASS, VoxelType.WOOD, VoxelType.MUSHROOM,
            VoxelType.CORAL, VoxelType.CRYSTAL, VoxelType.OBSIDIAN, VoxelType.WATER
    };

    private final FlythroughBenchmark flythrough;
    private final ViewCapture capture;

    private World world;
    private JobSystem jobs;
    private ChunkStreamer streamer;
    private LodStreamer lodStreamer;
    private WorldRenderer renderer;
    private SceneTarget sceneTarget;
    private SkyRenderer sky;
    private OceanRenderer ocean;
    private final Camera camera = new Camera();
    private final Atmosphere atmosphere = new Atmosphere();
    private Player player;
    private final PlayerInput input = new PlayerInput();

    private final FrameProfiler profiler = new FrameProfiler();
    private final FrameProfiler.Scope tickScope = profiler.scope("tick");
    private final FrameProfiler.Scope streamScope = profiler.scope("stream");
    private final FrameProfiler.Scope uploadScope = profiler.scope("upload");
    private final FrameProfiler.Scope renderScope = profiler.scope("render");
    private final FrameProfiler.Scope hudScope = profiler.scope("hud");
    private GpuTimer gpuTimer;

    private SpriteBatch batch;
    private BitmapFont font;
    private ShapeRenderer shapes;
    private DebugOverlay overlay;
    private final Matrix4 screenMatrix = new Matrix4();

    private float accumulator;
    private int radiusH = WorldConstants.DEFAULT_RENDER_RADIUS_H;
    private int radiusV = WorldConstants.DEFAULT_RENDER_RADIUS_V;
    private boolean showDebug = true;
    private boolean vsync = true;
    private int hotbarIndex;
    private BlockRaycast.Hit target;

    private final float[] startPose;

    /**
     * @param startPose x, y, z, yaw, pitch to start at (flying, no collision), or null for spawn
     */
    public AbyssGame(boolean flythroughBenchmark, float[] startPose) {
        this(flythroughBenchmark, startPose, null);
    }

    private AbyssGame(boolean flythroughBenchmark, float[] startPose, ViewCapture capture) {
        this.flythrough = flythroughBenchmark ? new FlythroughBenchmark() : null;
        this.startPose = startPose;
        this.capture = capture;
    }

    /**
     * A game that renders each view to {@code outDir/<name>.png} once its terrain has loaded,
     * then exits; see {@link ViewCapture}.
     *
     * @param views name, x, y, z, yaw, pitch per view; null for the standard set
     * @param only   if not null, keep only the standard views whose names contain one of these
     * @param baselineDir pictures to compare against, or null
     */
    public static AbyssGame forCapture(List<String[]> views, List<String> only,
                                       java.nio.file.Path outDir, java.nio.file.Path baselineDir) {
        List<ViewCapture.View> list = new ArrayList<>();
        if (views == null) {
            for (ViewCapture.View view : ViewCapture.standardViews()) {
                if (only == null || only.stream().anyMatch(word -> view.name().contains(word.trim()))) {
                    list.add(view);
                }
            }
        } else {
            for (String[] v : views) {
                list.add(new ViewCapture.View(v[0], Float.parseFloat(v[1]), Float.parseFloat(v[2]),
                        Float.parseFloat(v[3]), Float.parseFloat(v[4]), Float.parseFloat(v[5])));
            }
        }
        return new AbyssGame(false, null, new ViewCapture(list, outDir, baselineDir));
    }

    /** Process exit code after the window closes: non-zero when a capture failed. */
    public int exitCode() {
        return capture != null ? capture.exitCode() : 0;
    }

    @Override
    public void create() {
        world = new World();
        jobs = new JobSystem(WorldConstants.WORKER_THREADS);
        renderer = new WorldRenderer(world);
        streamer = new ChunkStreamer(world, jobs, renderer, () -> new ProceduralGenerator(SEED), radiusH, radiusV);
        renderer.setNearMeshedQuery(streamer::isMeshedInRange);
        lodStreamer = new LodStreamer(jobs, renderer, () -> new ProceduralGenerator(SEED));
        sceneTarget = new SceneTarget();
        sky = new SkyRenderer();
        ocean = new OceanRenderer();
        renderer.setOcean(ocean, sceneTarget);
        camera.reversedZ = sceneTarget.isReversedZ();
        Gdx.app.log("Abyss", "Depth: " + (camera.reversedZ ? "reversed float (clip control)" : "standard"));
        player = new Player(SPAWN_X, SPAWN_Y, SPAWN_Z);
        player.yaw = 180f;
        player.flying = true; // start in fly mode for exploring; F toggles walking
        if (startPose != null) {
            player.teleport(startPose[0], startPose[1], startPose[2]);
            player.yaw = startPose[3];
            player.pitch = startPose[4];
            player.noclip = true;
        }
        gpuTimer = new GpuTimer();

        batch = new SpriteBatch();
        font = new BitmapFont();
        shapes = new ShapeRenderer();
        overlay = new DebugOverlay(batch, font, shapes);

        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean scrolled(float amountX, float amountY) {
                int step = amountY > 0 ? 1 : -1;
                hotbarIndex = Math.floorMod(hotbarIndex + step, HOTBAR.length);
                return true;
            }
        });
        if (flythrough != null || capture != null) {
            vsync = false;
            Gdx.graphics.setVSync(false);
            player.noclip = true;
        }
        if (capture != null) {
            showDebug = false;
            capture.useGenerator(new ProceduralGenerator(SEED));
        }
    }

    @Override
    public void resize(int width, int height) {
        camera.viewportWidth = width;
        camera.viewportHeight = height;
    }

    @Override
    public void render() {
        profiler.beginFrame();
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.25f);

        if (capture == null) {
            handleFrameInput();
        }

        tickScope.begin();
        if (capture != null) {
            capture.placePlayer(player);
            accumulator = 0;
        }
        accumulator += dt;
        int ticks = 0;
        while (accumulator >= TICK_SECONDS && ticks < MAX_TICKS_PER_FRAME) {
            readMovementInput();
            player.tick(world, input, TICK_SECONDS);
            accumulator -= TICK_SECONDS;
            ticks++;
        }
        if (ticks == MAX_TICKS_PER_FRAME) {
            accumulator = 0;
        }
        if (flythrough != null) {
            boolean finished = flythrough.update(player, dt, streamer, renderer.stats());
            if (finished) {
                Gdx.app.exit();
            }
        }
        updateCamera(accumulator / TICK_SECONDS);
        target = capture != null ? null : BlockRaycast.cast(world, camera.position.x, camera.position.y, camera.position.z,
                camera.direction.x, camera.direction.y, camera.direction.z, REACH);
        handleBlockInteraction();
        if (capture == null) {
            faceModels(dt);
        }
        tickScope.end();

        streamScope.begin();
        streamer.update((float) player.x, (float) player.y, (float) player.z);
        lodStreamer.update((float) player.x, (float) player.y, (float) player.z, radiusH, radiusV);
        streamScope.end();

        uploadScope.begin();
        renderer.uploadPending();
        uploadScope.end();

        if (capture != null) {
            captureStep(dt);
            return;
        }

        renderScope.begin();
        ocean.tick(dt);
        renderer.tick(dt);
        atmosphere.update(camera.position.x, camera.position.y, camera.position.z, reachBlocks(), cameraInSea(), cameraInCloud());
        // GPU time from the shadow pass to the end of post-processing.
        gpuTimer.begin();
        renderer.renderShadows(camera);
        sceneTarget.begin(Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight(),
                atmosphere.fogColor.r, atmosphere.fogColor.g, atmosphere.fogColor.b);
        sky.render(camera, atmosphere);
        renderer.render(camera, atmosphere, lodStreamer.layout(), lodStreamer.isEnabled());
        drawTargetOutline();
        sceneTarget.end();
        gpuTimer.end();
        renderScope.end();

        hudScope.begin();
        drawHud();
        if (showDebug) {
            overlay.render(debugLines(), profiler);
        }
        hudScope.end();
    }

    /**
     * Capture mode's frame: streams without drawing until the view has finished loading, then
     * draws it once and saves it. Drawing only the finished frame keeps software rendering
     * (a server with no GPU) from spending minutes on frames nobody sees.
     */
    private void captureStep(float dt) {
        boolean loaded = streamer.isSettled() && lodStreamer.isSettled() && !renderer.hasPendingUploads();
        if (!capture.shouldCapture(dt, loaded)) {
            try {
                Thread.sleep(2); // leave the CPU to the workers
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return;
        }
        int width = Gdx.graphics.getBackBufferWidth();
        int height = Gdx.graphics.getBackBufferHeight();
        ocean.setTime(10f); // the same waves in every run, so pictures can be compared
        renderer.setTime(10f);
        atmosphere.update(camera.position.x, camera.position.y, camera.position.z, reachBlocks(), cameraInSea(), cameraInCloud());
        renderer.models().clear();
        float[] model = capture.model();
        if (model != null) {
            renderer.models().add(new ModelRenderer.Instance(Models.mushroomWalker(), model[0], model[1], model[2], model[3]));
        }
        renderer.renderShadows(camera);
        sceneTarget.begin(width, height, atmosphere.fogColor.r, atmosphere.fogColor.g, atmosphere.fogColor.b);
        sky.render(camera, atmosphere);
        renderer.render(camera, atmosphere, lodStreamer.layout(), lodStreamer.isEnabled());
        float[] figure = capture.figure();
        if (figure != null) {
            drawFigure(figure[0], figure[1], figure[2]);
        }
        sceneTarget.end();
        Gdx.gl.glFinish();
        Pixmap frame = ViewCapture.readFrame(width, height);
        boolean finished;
        try {
            finished = capture.save(frame, renderer.stats());
        } finally {
            frame.dispose();
        }
        if (finished) {
            Gdx.app.exit();
        }
    }

    /** Whether the camera is in the sea or in still water (not a waterfall's thin sheet). */
    private boolean cameraInSea() {
        int block = world.getBlock((int) Math.floor(camera.position.x), (int) Math.floor(camera.position.y),
                (int) Math.floor(camera.position.z));
        return block == VoxelType.SEA.id() || block == VoxelType.WATER.id() || block == VoxelType.BRINE.id();
    }

    private boolean cameraInCloud() {
        return world.getBlock((int) Math.floor(camera.position.x), (int) Math.floor(camera.position.y),
                (int) Math.floor(camera.position.z)) == VoxelType.CLOUD.id();
    }

    private void updateCamera(float alpha) {
        camera.position.set(
                (float) MathUtils.lerp((float) player.prevX, (float) player.x, alpha),
                (float) (MathUtils.lerp((float) player.prevY, (float) player.y, alpha) + Player.EYE_HEIGHT
                        + MathUtils.lerp(player.prevStepOffset, player.stepOffset, alpha)),
                (float) MathUtils.lerp((float) player.prevZ, (float) player.z, alpha));
        camera.yawDegrees = player.yaw;
        camera.pitchDegrees = player.pitch;
        camera.far = Math.max(reachBlocks(), radiusH * Chunk.SIZE) * 1.3f;
        camera.update();
    }

    /** How far terrain is drawn: the end of distant terrain, or the normal range without it. */
    private float reachBlocks() {
        if (lodStreamer.isEnabled()) {
            return lodStreamer.layout().reachBlocks();
        }
        return radiusH * (float) Chunk.SIZE;
    }

    private void handleFrameInput() {
        boolean captured = Gdx.input.isCursorCatched();
        if (!captured && Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
            Gdx.input.setCursorCatched(true);
        } else if (captured && Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            Gdx.input.setCursorCatched(false);
        }
        if (Gdx.input.isCursorCatched()) {
            player.yaw += Gdx.input.getDeltaX() * MOUSE_SENSITIVITY;
            player.pitch = MathUtils.clamp(player.pitch - Gdx.input.getDeltaY() * MOUSE_SENSITIVITY, -89.5f, 89.5f);
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.F3)) {
            showDebug = !showDebug;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.F)) {
            player.flying = !player.flying;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.N)) {
            player.noclip = !player.noclip;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.L)) {
            lodStreamer.setEnabled(!lodStreamer.isEnabled());
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.C)) {
            renderer.setCaveCulling(!renderer.isCaveCulling());
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.G)) {
            renderer.setShadows(!renderer.isShadows());
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.B)) {
            sceneTarget.setBloom(!sceneTarget.isBloom());
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.P)) {
            renderer.setPlants(!renderer.isPlants());
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.M)) {
            placeModel();
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.V)) {
            vsync = !vsync;
            Gdx.graphics.setVSync(vsync);
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.RIGHT_BRACKET)) {
            changeRenderDistance(1);
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.LEFT_BRACKET)) {
            changeRenderDistance(-1);
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.PAGE_DOWN)) {
            player.teleport(player.x, player.y - 256, player.z);
            player.flying = true;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.PAGE_UP)) {
            player.teleport(player.x, player.y + 256, player.z);
            player.flying = true;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.HOME)) {
            player.teleport(SPAWN_X, SPAWN_Y, SPAWN_Z);
        }
        for (int i = 0; i < HOTBAR.length; i++) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1 + i)) {
                hotbarIndex = i;
            }
        }
    }

    private void changeRenderDistance(int delta) {
        radiusH = MathUtils.clamp(radiusH + delta, WorldConstants.MIN_RENDER_RADIUS, WorldConstants.MAX_RENDER_RADIUS);
        radiusV = MathUtils.clamp(Math.round(radiusH * 0.6f), WorldConstants.MIN_RENDER_RADIUS, WorldConstants.MAX_RENDER_RADIUS);
        streamer.setRenderRadius(radiusH, radiusV);
    }

    private void readMovementInput() {
        input.clear();
        if (!Gdx.input.isCursorCatched()) {
            return;
        }
        if (Gdx.input.isKeyPressed(Input.Keys.W)) {
            input.forward += 1;
        }
        if (Gdx.input.isKeyPressed(Input.Keys.S)) {
            input.forward -= 1;
        }
        if (Gdx.input.isKeyPressed(Input.Keys.D)) {
            input.strafe += 1;
        }
        if (Gdx.input.isKeyPressed(Input.Keys.A)) {
            input.strafe -= 1;
        }
        input.jump = Gdx.input.isKeyPressed(Input.Keys.SPACE);
        input.descend = Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT);
        input.sprint = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT);
    }

    /**
     * Puts a mushroom walker ({@link Models#mushroomWalker}) on the ground four blocks in front
     * of the player, facing them. Shows what models built from small cubes look like; nothing
     * moves them yet but {@link #faceModels}.
     */
    private void placeModel() {
        double yaw = Math.toRadians(player.yaw);
        double x = player.x + Math.cos(yaw) * 4;
        double z = player.z + Math.sin(yaw) * 4;
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int y = (int) Math.floor(player.y) + 3;
        for (int k = 0; k < 12; k++, y--) {
            int below = world.getBlock(bx, y - 1, bz);
            if (below == World.UNLOADED || VoxelType.isSolid(below) || below == VoxelType.FINE.ordinal()) {
                break;
            }
        }
        renderer.models().add(new ModelRenderer.Instance(Models.mushroomWalker(), x, y, z, player.yaw + 180f));
    }

    /** Turns every model slowly to face the player. */
    private void faceModels(float dt) {
        for (ModelRenderer.Instance m : renderer.models()) {
            float want = (float) Math.toDegrees(Math.atan2(player.z - m.z, player.x - m.x));
            float turn = ((want - m.yaw) % 360f + 540f) % 360f - 180f;
            m.yaw += turn * Math.min(1f, dt * 2.5f);
        }
    }

    private void handleBlockInteraction() {
        boolean captured = Gdx.input.isCursorCatched();
        if (!captured || target == null) {
            return;
        }
        if (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
            world.setBlock(target.x(), target.y(), target.z(), VoxelType.AIR);
        } else if (Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT)) {
            int px = target.x() + target.normalX();
            int py = target.y() + target.normalY();
            int pz = target.z() + target.normalZ();
            VoxelType block = HOTBAR[hotbarIndex];
            boolean blocksPlayer = block.isSolid() && player.intersectsBlock(px, py, pz) && !player.noclip;
            if (!blocksPlayer) {
                world.setBlock(px, py, pz, block);
            }
        }
    }

    /**
     * A figure the player's size (1.8 tall, 0.6 wide) standing with its feet at (x, y, z), in
     * flat bright colours so it shows against any rock: for judging the size of things in
     * captured views.
     */
    private void drawFigure(float x, float y, float z) {
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDepthFunc(camera.depthFunc());
        shapes.setProjectionMatrix(camera.viewProjection);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        float ox = x - camera.position.x;
        float oy = y - camera.position.y;
        float oz = z - camera.position.z;
        // Legs, body, arms, head: boxes from (x, y, z) to (x + w, y + h, z - d), as ShapeRenderer has it.
        shapes.setColor(0.12f, 0.16f, 0.30f, 1f);
        shapes.box(ox - 0.25f, oy, oz + 0.12f, 0.22f, 0.85f, 0.24f);
        shapes.box(ox + 0.03f, oy, oz + 0.12f, 0.22f, 0.85f, 0.24f);
        shapes.setColor(0.95f, 0.42f, 0.08f, 1f);
        shapes.box(ox - 0.27f, oy + 0.85f, oz + 0.14f, 0.54f, 0.65f, 0.28f);
        shapes.box(ox - 0.39f, oy + 0.80f, oz + 0.11f, 0.12f, 0.68f, 0.22f);
        shapes.box(ox + 0.27f, oy + 0.80f, oz + 0.11f, 0.12f, 0.68f, 0.22f);
        shapes.setColor(0.85f, 0.68f, 0.55f, 1f);
        shapes.box(ox - 0.15f, oy + 1.5f, oz + 0.15f, 0.30f, 0.30f, 0.30f);
        shapes.end();
    }

    private void drawTargetOutline() {
        if (target == null) {
            return;
        }
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDepthFunc(camera.depthFunc());
        Gdx.gl.glLineWidth(2f);
        shapes.setProjectionMatrix(camera.viewProjection);
        shapes.begin(ShapeRenderer.ShapeType.Line);
        shapes.setColor(0f, 0f, 0f, 1f);
        float grow = 0.004f;
        shapes.box(
                target.x() - camera.position.x - grow,
                target.y() - camera.position.y - grow,
                target.z() - camera.position.z + 1 + grow,
                1 + 2 * grow, 1 + 2 * grow, 1 + 2 * grow);
        shapes.end();
        Gdx.gl.glLineWidth(1f);
    }

    private void drawHud() {
        int width = Gdx.graphics.getWidth();
        int height = Gdx.graphics.getHeight();
        screenMatrix.setToOrtho2D(0, 0, width, height);
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        shapes.setProjectionMatrix(screenMatrix);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(1f, 1f, 1f, 0.85f);
        shapes.rect(width / 2f - 9, height / 2f - 1, 18, 2);
        shapes.rect(width / 2f - 1, height / 2f - 9, 2, 18);
        shapes.end();

        batch.setProjectionMatrix(screenMatrix);
        batch.begin();
        String hand = "[" + (hotbarIndex + 1) + "] " + HOTBAR[hotbarIndex] + "   (1-9 / wheel)";
        font.draw(batch, hand, width / 2f - 80, 40);
        if (!Gdx.input.isCursorCatched()) {
            font.draw(batch, "Click to play", width / 2f - 40, height / 2f + 40);
        }
        if (player.waitingForChunks) {
            font.draw(batch, "Loading terrain...", width / 2f - 55, height / 2f - 30);
        }
        batch.end();
    }

    private List<String> debugLines() {
        StreamerStats s = streamer.stats();
        RenderStats r = renderer.stats();
        Runtime rt = Runtime.getRuntime();
        long gcCount = 0;
        long gcMs = 0;
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            gcCount += Math.max(0, gc.getCollectionCount());
            gcMs += Math.max(0, gc.getCollectionTime());
        }
        List<String> lines = new ArrayList<>();
        lines.add(String.format("Abyss engine   FPS %d   frame %.2f ms avg / %.1f ms worst (1s)   vsync %s",
                profiler.fps(), profiler.frameAverageMs(), profiler.frameMaxMs(), vsync ? "on" : "off"));
        StringBuilder cpu = new StringBuilder("CPU ms (avg/worst):");
        for (FrameProfiler.Scope scope : profiler.scopes()) {
            cpu.append(String.format("  %s %.2f/%.1f", scope.name(), scope.averageMs(), scope.maxMs()));
        }
        lines.add(cpu.toString());
        lines.add(String.format("GPU frame (shadows, world, post) %.2f ms", gpuTimer.averageMs()));
        lines.add(String.format("Position %.1f %.1f %.1f   chunk %d %d %d   layer %s",
                player.x, player.y, player.z,
                Math.floorDiv((int) Math.floor(player.x), 32), Math.floorDiv((int) Math.floor(player.y), 32),
                Math.floorDiv((int) Math.floor(player.z), 32), atmosphere.layer));
        lines.add(String.format("Player %s%s%s  velocity %.1f %.1f %.1f",
                player.flying ? "flying " : "", player.noclip ? "noclip " : "",
                player.onGround ? "on ground" : "airborne", player.vx, player.vy, player.vz));
        lines.add(String.format("Chunks wanted %d  loaded %d  meshed %d   in flight: gen %d mesh %d   mesh backlog %d",
                s.wantedChunks(), s.loadedChunks(), s.meshedChunks(), s.genInFlight(), s.meshInFlight(), s.meshBacklog()));
        lines.add(String.format("Workers %d (busy %d, queued %d)   gen %.2f ms/chunk  mesh %.2f ms/chunk   totals %d / %d",
                jobs.threadCount(), jobs.busyCount(), jobs.queuedCount(), s.avgGenMs(), s.avgMeshMs(),
                s.totalGenerated(), s.totalMeshed()));
        lines.add(String.format("GPU chunks %d  %.1f MB   drawn %d of %d walked   draw calls %d   quads %,d",
                r.gpuChunks(), r.gpuBytes() / 1048576.0, r.drawnChunks(), r.visitedChunks(), r.drawCalls(), r.drawnQuads()));
        lines.add(String.format("Uploads pending %d (this frame %d)   cave culling %s   shadows (G) %s   bloom (B) %s   plants (P) %s",
                r.pendingUploads(), r.uploadsThisFrame(), r.caveCulling() ? "on" : "OFF",
                renderer.isShadows() ? "on" : "OFF", sceneTarget.isBloom() ? "on" : "OFF",
                renderer.isPlants() ? renderer.plantsDrawn() + " drawn" : "OFF"));
        lines.add(String.format("Models (M places one) %d placed, %d drawn",
                renderer.models().size(), renderer.modelsDrawn()));
        LodStats l = lodStreamer.stats();
        if (l.enabled()) {
            long[] lodBytes = renderer.lodBytesByLevel();
            StringBuilder levels = new StringBuilder("Distant terrain (L) built/loaded/GPU by level:");
            for (int level = 1; level <= LodLayout.LEVELS; level++) {
                levels.append(String.format("  %d: %d/%d %.0fMB", level, l.built()[level], l.loaded()[level],
                        lodBytes[level] / 1048576.0));
            }
            lines.add(levels.toString());
            lines.add(String.format("Distant: in flight %d  queued %d  build %.2f ms/chunk   GPU %d chunks %.1f MB"
                            + "   drawn %d  draw calls %d  quads %,d  uploads pending %d   reach %.0f blocks",
                    l.inFlight(), l.queued(), l.avgBuildMs(), r.lodGpuChunks(), r.lodGpuBytes() / 1048576.0,
                    r.lodDrawnChunks(), r.lodDrawCalls(), r.lodDrawnQuads(), r.lodPendingUploads(),
                    lodStreamer.layout().reachBlocks()));
        } else {
            lines.add("Distant terrain OFF (L)");
        }
        lines.add(String.format("Heap %d / %d MB   chunk blocks %.1f MB   GC %d runs, %d ms total",
                (rt.totalMemory() - rt.freeMemory()) / 1048576, rt.maxMemory() / 1048576,
                s.chunkBytes() / 1048576.0, gcCount, gcMs));
        lines.add(String.format("Render distance %d x %d chunks   ([ and ])", radiusH, radiusV));
        if (target != null) {
            lines.add(String.format("Target %d %d %d  %s", target.x(), target.y(), target.z(), VoxelType.byId(target.blockId())));
        }
        lines.add("WASD move  Space jump/up  Ctrl down  Shift sprint  F fly  N noclip  PgUp/PgDn +-256  Home spawn");
        lines.add("LMB mine  RMB place  L distant terrain  C cave culling  G shadows  B bloom  P plants  M model  V vsync  F3 overlay  Esc release mouse");
        return lines;
    }

    @Override
    public void dispose() {
        streamer.dispose();
        lodStreamer.dispose();
        jobs.shutdown();
        renderer.dispose();
        sceneTarget.dispose();
        sky.dispose();
        ocean.dispose();
        gpuTimer.dispose();
        batch.dispose();
        font.dispose();
        shapes.dispose();
    }
}
