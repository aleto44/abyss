package com.example.abyss.core;

import com.badlogic.gdx.Gdx;
import com.example.abyss.engine.profile.FrameLog;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.render.RenderStats;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.stream.StreamerStats;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Measures real frame times: plays through scenes and prints how long their frames took, what they went on, and the worst of them.
 * Start with {@code ./gradlew run --args=--flythrough}, which spirals down the abyss from the surface to the Splinters at high speed, or
 * {@code --flythrough=NAME,...} for the {@link BenchmarkScenes}. {@code --flythrough=town-empty} is the town with nobody there.
 */
final class FlythroughBenchmark {

    private static final double START_Y = 150;
    private static final double END_Y = -6900;
    private static final double DESCENT_SPEED = 140;
    private static final double SPIRAL_RADIUS = 260;
    private static final double ANGULAR_SPEED = 0.25;
    private static final float WARMUP_SECONDS = 3f;
    private static final float REPORT_INTERVAL = 4f;

    private float elapsed;
    private float sinceReport;
    private boolean started;
    private double angle;

    /** Whether anybody lives in the town. */
    final boolean peopled;
    /** What to play through, one after the other; empty for the way down. */
    private final List<BenchmarkScenes.Scene> scenes;
    private int scene;
    /** When everything was there, of the time it had to be; -1 while something is missing. */
    private float loadedAt = -1;

    private final boolean gpu;
    private final Path frames;
    private FrameLog log;

    /**
     * @param route  "" for the way down, "town-empty", or names of {@link BenchmarkScenes}
     * @param gpu    whether to measure what drawing costs the graphics card instead of how long frames take
     * @param frames where to write a table of all frames of each scene, or null
     */
    FlythroughBenchmark(String route, boolean gpu, Path frames) {
        peopled = !route.equals("town-empty");
        scenes = route.isEmpty() ? List.of() : BenchmarkScenes.named(peopled ? route : "town");
        this.gpu = gpu;
        this.frames = frames;
    }

    /** A frame begins. */
    void frame() {
        if (log == null) {
            log = new FrameLog(gpu);
        }
        log.frame();
    }

    /** What the frame drew. */
    void drew(RenderStats r) {
        log.drew(r.drawCalls() + r.lodDrawCalls(), r.drawnQuads() + r.lodDrawnQuads(), r.shadowDrawCalls(), r.shadowQuads(), r.uploadsThisFrame());
    }

    /** What the player does in a tick. */
    void input(PlayerInput input, Player player, float dt) {
        input.clear();
        if (started && scene < scenes.size()) {
            scenes.get(scene).input(input, player, dt);
        }
    }

    /** The power used in this frame, or null. */
    Powers.Power use() {
        return started && scene < scenes.size() ? scenes.get(scene).use() : null;
    }

    /** Moves the player on. Returns true when the run is over. */
    boolean update(AbyssGame game, float dt, boolean ready) {
        elapsed += dt;
        if (Gdx.input.isCursorCatched()) {
            Gdx.input.setCursorCatched(false); // what is put away again would take the mouse
        }
        return scenes.isEmpty() ? descends(game, dt) : plays(game, dt, ready);
    }

    /** Plays through a scene once it has loaded, then goes to the next. */
    private boolean plays(AbyssGame game, float dt, boolean ready) {
        BenchmarkScenes.Scene s = scenes.get(scene);
        if (!started) {
            loadedAt = !ready ? -1 : loadedAt < 0 ? elapsed : loadedAt;
            s.hold(game);
            if (s instanceof BenchmarkScenes.Start || elapsed > WARMUP_SECONDS && ready) {
                started = true;
                game.renderer().swarming = true;
                s.begin(game);
                elapsed = 0;
                log.clear();
            }
            return false;
        }
        s.frame(game, elapsed, dt);
        if (elapsed < s.seconds) {
            return false;
        }
        String more = s.end(game);
        print(s.name + (peopled ? "" : ", empty") + (more == null ? "" : ": " + more)
                + (loadedAt < 0 ? "" : String.format(Locale.ROOT, "  (loaded in %.1f s)", loadedAt)));
        summary(s.name);
        elapsed = 0;
        loadedAt = -1;
        started = false;
        scene++;
        return scene == scenes.size();
    }

    /** Spirals down the abyss. */
    private boolean descends(AbyssGame game, float dt) {
        Player player = game.player();
        if (!started) {
            player.teleport(SPIRAL_RADIUS, START_Y, 0);
            boolean warm = elapsed > WARMUP_SECONDS && game.streamer().isSettled();
            if (warm) {
                started = true;
                elapsed = 0;
                log.clear();
                print("start: spiral descent at " + DESCENT_SPEED + " blocks/s");
            }
            return false;
        }
        angle += ANGULAR_SPEED * dt;
        double y = START_Y - DESCENT_SPEED * elapsed;
        double x = Math.cos(angle) * SPIRAL_RADIUS;
        double z = Math.sin(angle) * SPIRAL_RADIUS;
        player.prevX = player.x;
        player.prevY = player.y;
        player.prevZ = player.z;
        player.x = x;
        player.y = y;
        player.z = z;
        player.yaw = (float) Math.toDegrees(angle) + 90f;
        player.pitch = -35f;

        sinceReport += dt;
        if (sinceReport >= REPORT_INTERVAL) {
            sinceReport = 0;
            StreamerStats s = game.streamer().stats();
            RenderStats render = game.renderer().stats();
            print(String.format("y=%6.0f  loaded %5d  meshed %5d  backlog %4d  gen in flight %3d  GPU %6.1f MB  drawn %4d  quads %,9d  | distant GPU %5.1f MB  drawn %4d  quads %,9d",
                    y, s.loadedChunks(), s.meshedChunks(), s.meshBacklog(), s.genInFlight(),
                    render.gpuBytes() / 1048576.0, render.drawnChunks(), render.drawnQuads(),
                    render.lodGpuBytes() / 1048576.0, render.lodDrawnChunks(), render.lodDrawnQuads()));
        }
        boolean done = y <= END_Y;
        if (done) {
            print("done:");
            summary("descent");
        }
        return done;
    }

    private void summary(String name) {
        log.summary().forEach(FlythroughBenchmark::print);
        if (frames != null) {
            try {
                log.write(frames.resolve(name + ".csv"));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    private static void print(String line) {
        System.out.println("[flythrough] " + line);
    }
}
