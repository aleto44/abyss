package com.example.abyss.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.world.MovingGround;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.water.Rafts;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Records a scripted clip of play: the real game loop, run at a fixed {@link #FRAME} of game
 * time per frame however long a frame takes to draw, with the player's input read from a script
 * instead of the keyboard, and a film camera circling the player. Every frame is saved as
 * {@code DIR/NAME/00000.png}, ... ; {@code ./gradlew recordClip} then makes them into a video
 * with ffmpeg. It waits for the terrain to finish loading before the first frame.
 * <p>
 * The clips stand the player on one of Oceania's floating logs ({@link #CLIPS}).
 */
final class ClipRecorder {

    /** Game time per frame: 30 frames a second. */
    static final float FRAME = 1f / 30f;
    /** Frames in a row the scene must be loaded before the clip starts. */
    private static final int SETTLE_FRAMES = 30;
    /** Where to look for a log: near the {@code oceania-rafts} view. */
    private static final float LOOK_X = -430f;
    private static final float LOOK_Z = -5100f;

    /** What the player does for {@code seconds}: input held, and turning (degrees a second). */
    record Step(float seconds, float forward, float strafe, boolean jump, boolean sprint, float turn) {

        static Step stand(float seconds) {
            return new Step(seconds, 0, 0, false, false, 0);
        }

        static Step walk(float seconds) {
            return new Step(seconds, 1, 0, false, false, 0);
        }

        static Step hop() {
            return new Step(0.1f, 0, 0, true, false, 0);
        }

        static Step walkingHop() {
            return new Step(0.1f, 1, 0, true, false, 0);
        }
    }

    /**
     * A clip: the world time it starts at; how much clear log (no mushrooms) it needs behind and
     * ahead of where the player starts, along the log; which way the player faces (degrees from
     * along it); the script; and the film camera: its bearing from the log's direction, height
     * (pitch, down is negative), distance, and how fast it circles (degrees a second).
     */
    record Clip(String name, float startTime, float clearBehind, float clearAhead, float face, List<Step> script,
                float cameraBearing, float cameraPitch, float cameraDistance, float cameraSpin) {

        float seconds() {
            float s = 0;
            for (Step step : script) {
                s += step.seconds;
            }
            return s;
        }
    }

    static final List<Clip> CLIPS = List.of(
            new Clip("raft-ride", 120f, 8f, 8f, 90f, List.of(Step.stand(14f)),
                    100f, -14f, 6f, 6f),
            new Clip("raft-walk", 120f, 6f, 26f, 0f, List.of(
                    Step.stand(1.5f),
                    Step.walk(2.5f),
                    Step.walkingHop(),
                    Step.walk(1.2f),
                    Step.walkingHop(),
                    Step.walk(1.0f),
                    Step.stand(0.6f),
                    Step.hop(),
                    Step.stand(1.0f),
                    Step.hop(),
                    Step.stand(1.0f),
                    new Step(1.5f, 0, 0, false, false, 120f), // turn round
                    new Step(2.5f, 1, 0, false, true, 0),     // run back
                    new Step(0.1f, 1, 0, true, true, 0),
                    new Step(1.0f, 1, 0, false, true, 0),
                    new Step(0.45f, 0, 1, false, false, 0),   // towards the edge
                    Step.stand(0.5f),
                    new Step(0.45f, 0, -1, false, false, 0),  // and back to the middle
                    Step.hop(),
                    Step.stand(2.0f)),
                    150f, -15f, 6.5f, -3f));
    /** A clump of mushrooms keeps this far from the path, middle to middle (its big cap spreads). */
    private static final float CLUMP_CLEARANCE = Rafts.CLUMP_HALF + 3f;

    private final Clip clip;
    private final Path dir;
    private Rafts.Log log;
    private float startAlong;
    private int settled;
    private boolean recording;
    private int frame;
    private float tickTime;

    ClipRecorder(String name, Path outDir) {
        this.clip = CLIPS.stream().filter(c -> c.name.equals(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No clip " + name + "; there are "
                        + CLIPS.stream().map(Clip::name).toList()));
        this.dir = outDir.resolve(clip.name);
        try {
            Files.createDirectories(dir);
            try (var old = Files.list(dir)) {
                for (Path p : old.filter(p -> p.toString().endsWith(".png")).toList()) {
                    Files.delete(p);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        List<Rafts.Log> logs = new ArrayList<>();
        new Rafts(AbyssGame.SEED).floatingNear(LOOK_X, LOOK_Z, 800f, logs);
        // The roomiest log, thickest then longest, with a stretch clear of mushrooms for the clip.
        logs.sort((a, b) -> a.radius() != b.radius() ? Float.compare(b.radius(), a.radius())
                : Float.compare(b.length(), a.length()));
        float[] along = new float[Rafts.MAX_CLUMPS];
        int[] hashes = new int[Rafts.MAX_CLUMPS];
        for (Rafts.Log l : logs) {
            int n = Rafts.clumps(l, along, hashes);
            float half = 0.5f * l.length();
            for (float s = -half + clip.clearBehind + 2; s <= half - clip.clearAhead - 2; s += 1f) {
                boolean clear = true;
                for (int m = 0; m < n; m++) {
                    clear &= along[m] < s - clip.clearBehind - CLUMP_CLEARANCE
                            || along[m] > s + clip.clearAhead + CLUMP_CLEARANCE;
                }
                if (clear) {
                    log = l;
                    startAlong = s;
                    break;
                }
            }
            if (log != null) {
                break;
            }
        }
        if (log == null) {
            throw new IllegalStateException("No floating log with room near " + LOOK_X + ", " + LOOK_Z);
        }
    }

    boolean recording() {
        return recording;
    }

    /**
     * Before the frame's ticks. While the terrain loads, holds the player flying over the start;
     * once it has loaded for {@link #SETTLE_FRAMES}, sets the clock and stands the player on the
     * log to begin.
     */
    void beforeFrame(Player player, Air air, MovingGround ground, boolean loaded) {
        if (recording) {
            return;
        }
        double x = log.x() + Math.cos(log.angle()) * startAlong;
        double z = log.z() + Math.sin(log.angle()) * startAlong;
        settled = loaded ? settled + 1 : 0;
        if (settled < SETTLE_FRAMES) {
            player.flying = true;
            player.teleport(x, Rafts.FREEBOARD + com.example.abyss.world.water.OceaniaSea.LEVEL + 8, z);
            player.yaw = yaw();
            return;
        }
        air.setTime(clip.startTime);
        double top = ground.top(log, x, z, Player.HALF_WIDTH, air.time());
        player.flying = false;
        player.noclip = false;
        player.teleport(x, top, z);
        player.yaw = yaw();
        player.pitch = 0;
        recording = true;
        tickTime = 0;
        Gdx.app.log("Clip", String.format(Locale.ROOT, "%s: log at %.0f, %.0f, radius %.2f, length %.0f, from %.0f along",
                clip.name, log.x(), log.z(), log.radius(), log.length(), startAlong));
    }

    private float yaw() {
        return (float) Math.toDegrees(log.angle()) + clip.face;
    }

    /** The script's input for the next tick, and the player's turning. */
    void input(PlayerInput input, Player player, float dt) {
        input.clear();
        if (!recording) {
            return;
        }
        float t = tickTime;
        tickTime += dt;
        for (Step step : clip.script) {
            if (t < step.seconds) {
                input.forward = step.forward;
                input.strafe = step.strafe;
                input.jump = step.jump;
                input.sprint = step.sprint;
                player.yaw += step.turn * dt;
                return;
            }
            t -= step.seconds;
        }
    }

    /** The film camera for this frame: circling the player's eyes, looking at them. */
    void placeCamera(Vector3 eye, com.example.abyss.render.Camera camera) {
        float t = frame * FRAME;
        float yaw = (float) Math.toDegrees(log.angle()) + clip.cameraBearing + clip.cameraSpin * t;
        float yr = yaw * MathUtils.degreesToRadians;
        float pr = clip.cameraPitch * MathUtils.degreesToRadians;
        float dx = MathUtils.cos(pr) * MathUtils.cos(yr);
        float dy = MathUtils.sin(pr);
        float dz = MathUtils.cos(pr) * MathUtils.sin(yr);
        camera.yawDegrees = yaw;
        camera.pitchDegrees = clip.cameraPitch;
        camera.position.set(eye.x - dx * clip.cameraDistance, eye.y - dy * clip.cameraDistance,
                eye.z - dz * clip.cameraDistance);
    }

    /** Saves the drawn frame; returns true once the clip is over. */
    boolean save(int width, int height) {
        Pixmap pixmap = ViewCapture.readFrame(width, height);
        try {
            PixmapIO.writePNG(Gdx.files.absolute(dir.resolve(String.format(Locale.ROOT, "%05d.png", frame)).toString()),
                    pixmap, -1, false);
        } finally {
            pixmap.dispose();
        }
        frame++;
        boolean done = frame * FRAME >= clip.seconds();
        if (done) {
            Gdx.app.log("Clip", clip.name + ": " + frame + " frames in " + dir);
        }
        return done;
    }
}
