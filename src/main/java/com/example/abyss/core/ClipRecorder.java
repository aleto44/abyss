package com.example.abyss.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.play.Play;
import com.example.abyss.world.MovingGround;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.gen.island.Lift;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownPlan;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.water.Rafts;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Records a scripted clip of play: the real game loop, run at a fixed {@link #FRAME} of game
 * time per frame however long a frame takes to draw, with the player's input read from a script
 * instead of the keyboard, and a film camera circling the player. Every frame is saved as
 * {@code DIR/NAME/00000.png}, ... ; {@code ./gradlew recordClip} then makes them into a video
 * with ffmpeg. It waits for the terrain to finish loading before the first frame.
 * <p>
 * The clips ({@link #CLIPS}) stand the player on one of Oceania's floating logs, or fly them at a fixed place,
 * seen through their own eyes.
 */
final class ClipRecorder {

    /** Game time per frame: 30 frames a second. */
    static final float FRAME = 1f / 30f;
    /** Frames in a row the scene must be loaded before the clip starts. */
    private static final int SETTLE_FRAMES = 30;
    /** Where to look for a log: near the {@code oceania-rafts} view. */
    private static final float LOOK_X = -430f;
    private static final float LOOK_Z = -5100f;

    /**
     * What the player does for {@code seconds}: input held, and turning (degrees a second, {@code tilt} up);
     * and the power they use as it begins, or null.
     */
    record Step(float seconds, float forward, float strafe, boolean jump, boolean sprint, float turn, float tilt,
                Powers.Power use, boolean descend, Boolean fly, boolean roll) {

        Step(float seconds, float forward, float strafe, boolean jump, boolean sprint, float turn, float tilt, Powers.Power use) {
            this(seconds, forward, strafe, jump, sprint, turn, tilt, use, false, null, false);
        }

        Step(float seconds, float forward, float strafe, boolean jump, boolean sprint, float turn) {
            this(seconds, forward, strafe, jump, sprint, turn, 0, null);
        }

        static Step use(Powers.Power power, float seconds) {
            return new Step(seconds, 0, 0, false, false, 0, 0, power);
        }

        static Step look(float seconds, float turn, float tilt) {
            return new Step(seconds, 0, 0, false, false, turn, tilt, null);
        }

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

        /** The same with the key held that takes them up, or down; turning so many degrees a second; and beginning or ending to fly. */
        Step up() {
            return new Step(seconds, forward, strafe, true, sprint, turn, tilt, use, false, fly, roll);
        }

        Step down() {
            return new Step(seconds, forward, strafe, false, sprint, turn, tilt, use, true, fly, roll);
        }

        /** The same, beginning with a roll. */
        Step rolls() {
            return new Step(seconds, forward, strafe, jump, sprint, turn, tilt, use, descend, fly, true);
        }

        Step turns(float by) {
            return new Step(seconds, forward, strafe, jump, sprint, by, tilt, use, descend, fly, roll);
        }

        Step flies(boolean on) {
            return new Step(seconds, forward, strafe, jump, sprint, turn, tilt, use, descend, on, roll);
        }
    }

    /**
     * A clip: the world time it starts at; how much clear log (no mushrooms) it needs behind and
     * ahead of where the player starts, along the log; which way the player faces (degrees from
     * along it); the script; and the film camera: its bearing from the log's direction, height
     * (pitch, down is negative), distance, and how fast it circles (degrees a second). Or a {@code site}
     * ({@link #at}) in place of the log and the camera; {@code behind}: seen with the game's own third-person camera there;
     * {@code filmed}: with the film camera there, its bearing counted from the way they face at the start.
     */
    record Clip(String name, float startTime, float clearBehind, float clearAhead, float face, List<Step> script,
                float cameraBearing, float cameraPitch, float cameraDistance, float cameraSpin, float[] site, boolean behind, boolean filmed) {

        Clip(String name, float startTime, float clearBehind, float clearAhead, float face, List<Step> script,
             float cameraBearing, float cameraPitch, float cameraDistance, float cameraSpin, float[] site, boolean behind) {
            this(name, startTime, clearBehind, clearAhead, face, script, cameraBearing, cameraPitch, cameraDistance,
                    cameraSpin, site, behind, false);
        }

        /** The same clip seen with the film camera. */
        Clip filmed(float bearing, float pitch, float distance, float spin) {
            return new Clip(name, startTime, clearBehind, clearAhead, face, script, bearing, pitch, distance, spin, site, false, true);
        }

        Clip(String name, float startTime, float clearBehind, float clearAhead, float face, List<Step> script,
             float cameraBearing, float cameraPitch, float cameraDistance, float cameraSpin) {
            this(name, startTime, clearBehind, clearAhead, face, script, cameraBearing, cameraPitch, cameraDistance,
                    cameraSpin, null, false);
        }

        /** A clip flown at x, y, z (feet), yaw, pitch, seen through the player's eyes; on foot with a 1 after those. */
        static Clip at(String name, List<Step> script, float... site) {
            return new Clip(name, 120f, 0, 0, 0, script, 0, 0, 0, 0, site, false);
        }

        /** The same clip seen from behind the player, as in third person. */
        Clip fromBehind() {
            return new Clip(name, startTime, clearBehind, clearAhead, face, script, cameraBearing, cameraPitch, cameraDistance,
                    cameraSpin, site, true);
        }

        /** The same clip starting at another world time. */
        Clip from(float seconds) {
            return new Clip(name, seconds, clearBehind, clearAhead, face, script, cameraBearing, cameraPitch, cameraDistance,
                    cameraSpin, site, behind);
        }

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
                    150f, -15f, 6.5f, -3f),
            Clip.at("powers", List.of(
                    Step.stand(0.5f),
                    Step.use(Powers.Power.BLAST, 3f),
                    Step.look(0.8f, 0f, 13f),
                    Step.use(Powers.Power.CUT, 1.6f),
                    Step.look(0.8f, 45f, -73f),
                    Step.use(Powers.Power.LIFT, 0.8f),
                    Step.look(1.2f, 20f, 45f),
                    Step.use(Powers.Power.LIFT, 1f),
                    Step.look(0.8f, 40f, -68f),
                    Step.use(Powers.Power.DISSOLVE, 3f)),
                    921, -378, -3, 0, -10),
            // The knowledge book is taken out, read and written in (BookScenes.film).
            Clip.at("book", List.of(Step.stand(15f)), 0, -433, 870, 30, -14, 1),
            // On, to the right, back towards the camera; the view round them; a run and a jump; and the view up from the ground.
            Clip.at("third-person", List.of(
                    Step.stand(1f),
                    Step.walk(1.2f),
                    new Step(1f, 0, 1, false, false, 0),
                    new Step(1.4f, -1, 0, false, false, 0),
                    Step.stand(0.6f),
                    Step.look(2f, 80, 0),
                    new Step(1.2f, 1, 0, false, true, 0),
                    new Step(0.1f, 1, 0, true, true, 0),
                    new Step(1f, 1, 0, false, true, 0),
                    Step.stand(0.6f),
                    Step.look(1f, 0, 75),
                    Step.stand(0.5f),
                    Step.look(1f, 0, -75)),
                    0, -433, 870, 30, -14, 1).fromBehind(),
            Clip.at("floating-rubble", List.of(
                    Step.stand(0.4f),
                    Step.use(Powers.Power.BLAST, 16f)),
                    222, -1721.6f, 140, 0, -7),
            Clip.at("falling-rubble", List.of(
                    Step.stand(0.4f),
                    Step.use(Powers.Power.BLAST, 1.2f),
                    Step.look(1.5f, 0f, -70f),
                    Step.stand(7f)),
                    18, -3000, 0, 0, 0),
            // Oceania's whirlpool: the last of the warning, then the eruption (it starts below at 600 s).
            Clip.at("eruption", List.of(Step.stand(32f)),
                    -640, -9352, 0, 0, 15).from(606f),
            // Down the Throat as the lull ends: the roar, then the breath's front, which takes them back up.
            Clip.at("breath-front", List.of(Step.look(1.5f, 0, -20), Step.stand(4), Step.look(2, 0, 25), Step.stand(8.5f)),
                    14, -2860, 8, 200, -30, 1).fromBehind().from(605f),
            // In the whirlpool's core when it erupts: up with the geyser, and down again with its water.
            Clip.at("geyser-up", List.of(Step.look(2, 0, -10), Step.look(4, 0, 0), Step.look(5, 0, -6), Step.stand(15)),
                    3, -9720, 2, 60, -15, 1).fromBehind().from(603.5f),
            // Late in the clock's hour, when a mistake that grows with the time would show.
            Clip.at("meadow-wind", List.of(Step.stand(8f)),
                    -414, 71.5f, 958, 125, -12).from(2900f),
            Clip.at("waterfall", List.of(Step.stand(6f)),
                    309, 51, 967, -54, -34).from(2900f));
    private final Clip clip;
    /** What is heard, for a film that makes a noise. */
    com.example.abyss.sound.Noises noises;
    private final Path dir;
    private Rafts.Log log;
    private float startAlong;
    private int settled;
    private boolean recording;
    private boolean prepared;
    private int frame;
    private float tickTime;
    private Step current;
    private Powers.Power use;

    /** Clips of the town: their places depend on where the seed puts it. */
    private static final List<String> TOWN = List.of("station-ride", "ship-comes", "square");

    private static Optional<Clip> town(String name) {
        if (!TOWN.contains(name)) {
            return Optional.empty();
        }
        TownMap map = TownMap.of(AbyssGame.SEED);
        return Optional.of(switch (name) {
            case "station-ride" -> {
                // Into the first car a few seconds before it leaves, and down with it.
                Lift l = map.lifts.getFirst();
                float t = 120;
                while (l.at(t) > 1) {
                    t += 0.5f;
                }
                t += Math.max(0, l.pause() - 6);
                double side = Lift.side(0) - 0.55;
                double s = l.along(0, t);
                yield Clip.at(name, List.of(Step.look(4, 0, -3), Step.look(8, 4, 0), Step.look(16, -4, 0), Step.look(8, 4, 0), Step.look(l.trip() - 20, 0, 0.3f)),
                        (float) l.x(s, side), l.topY + 0.05f, (float) l.z(s, side), (float) Math.toDegrees(Math.atan2(l.dirZ, l.dirX)), -2, 1).from(t);
            }
            case "ship-comes" -> {
                double dx = map.site.mooring().x() - map.site.quay().x();
                double dz = map.site.mooring().z() - map.site.quay().z();
                double d = Math.hypot(dx, dz);
                double x = map.site.mooring().x() - dx / d * 26 - dz / d * 17;
                double z = map.site.mooring().z() - dz / d * 26 + dx / d * 17;
                yield Clip.at(name, List.of(Step.stand(32)), (float) x, 5, (float) z,
                        (float) Math.toDegrees(Math.atan2(map.site.mooring().z() + dz / d * 6 - z, map.site.mooring().x() + dx / d * 6 - x)), 3).from(580);
            }
            default -> {
                TownMap.Building square = map.all(TownPlan.Kind.SQUARE).getFirst();
                double[] from = square.at(62, 8);
                double[] to = square.at(56, 54);
                yield Clip.at(name, List.of(Step.look(8, 3, 0), Step.look(8, -3, 0)), (float) from[0], square.y() + 0.7f, (float) from[1],
                        (float) Math.toDegrees(Math.atan2(to[1] - from[1], to[0] - from[0])) - 12, -4);
            }
        });
    }

    ClipRecorder(String name, Path outDir) {
        this.clip = CLIPS.stream().filter(c -> c.name.equals(name)).findFirst()
                .or(() -> town(name))
                .or(() -> MoveClips.of(name))
                .or(() -> NightClips.of(name))
                .or(() -> WildClips.of(name))
                .or(() -> DeepClips.of(name))
                .or(() -> DelverClips.of(name))
                .or(() -> SoundClips.of(name))
                .or(() -> ColdClips.of(name))
                .or(() -> WayClips.of(name))
                .or(() -> SwordClips.of(name))
                .or(() -> FightClips.of(name))
                .or(() -> ArtClips.of(name))
                .orElseThrow(() -> new IllegalArgumentException("No clip " + name + "; there are "
                        + CLIPS.stream().map(Clip::name).toList() + " and " + TOWN + " and " + MoveClips.NAMES + " and " + NightClips.NAMES + " and " + WildClips.NAMES + " and " + DelverClips.NAMES + " and " + DeepClips.NAMES + " and " + SoundClips.NAMES + " and " + ColdClips.NAMES + " and " + SwordClips.NAMES + " and " + FightClips.NAMES + " and " + WayClips.NAMES + " and " + ArtClips.NAMES));
        this.dir = outDir.resolve(clip.name);
        try {
            Files.createDirectories(dir);
            try (var old = Files.list(dir)) {
                for (Path p : old.filter(p -> p.toString().endsWith(".png") || p.toString().endsWith("sound.wav") || p.toString().endsWith(".txt")).toList()) {
                    Files.delete(p);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (clip.site != null) {
            return;
        }
        List<Rafts.Log> logs = new ArrayList<>();
        new Rafts(AbyssGame.SEED).floatingNear(LOOK_X, LOOK_Z, 800f, logs);
        // The roomiest log, thickest then longest, with a stretch clear of limbs and mushrooms for the clip.
        logs.sort((a, b) -> a.radius() != b.radius() ? Float.compare(b.radius(), a.radius())
                : Float.compare(b.length(), a.length()));
        for (Rafts.Log l : logs) {
            float half = 0.5f * l.length();
            for (float s = -half + clip.clearBehind + 2; s <= half - clip.clearAhead - 2; s += 1f) {
                if (l.looks().clear(s - clip.clearBehind, s + clip.clearAhead)) {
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

    /** Where its pictures and its sound go. */
    Path folder() {
        return dir;
    }

    private SoundClips sounds;

    /** After {@link #beforeFrame}: what happens in a clip made to be listened to. */
    void acts(World world, Air air, Player player, Play play, Powers powers, com.example.abyss.life.Life life) {
        if (clip.name.startsWith("sound-")) {
            sounds = sounds == null ? new SoundClips(world, air, player, play, powers, life) : sounds;
            sounds.act(clip, recording ? frame : -1);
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
    void beforeFrame(Player player, Air air, MovingGround ground, boolean loaded, World world, Play play) {
        NightClips.act(clip, recording ? frame : -1, play, player, air);
        WildClips.act(clip, recording ? frame : -1, play, player, air, world);
        DeepClips.act(clip, recording ? frame : -1, play, player, air, world, noises);
        DelverClips.act(clip, recording ? frame : -1, play, player, air, world);
        ColdClips.act(clip, recording ? frame : -1, play, player, air, world);
        WayClips.act(clip, recording ? frame : -1, play, air);
        SwordClips.act(clip, recording ? frame : -1, play, player);
        FightClips.act(clip, recording ? frame : -1, play, player, air);
        ArtClips.act(clip, recording ? frame : -1, play, player);
        if (recording) {
            return;
        }
        if (clip.site != null) {
            if ((clip.filmed || ArtClips.ours(clip)) && loaded && !prepared) {
                MoveClips.prepare(clip, world, play);
                SwordClips.prepare(clip, world);
                FightClips.prepare(clip, world);
                ArtClips.prepare(clip, world);
                prepared = true;
                return; // what was built loads first
            }
            player.flying = true;
            player.teleport(clip.site[0], clip.site[1], clip.site[2]);
            player.yaw = clip.site[3];
            player.pitch = clip.site[4];
            settled = loaded ? settled + 1 : 0;
            recording = settled >= SETTLE_FRAMES && (prepared || !clip.filmed && !ArtClips.ours(clip));
            player.flying = !recording || clip.site.length < 6;
            player.setTurnsWithMoves(recording && (clip.behind || clip.filmed)); // facing the way they look until it begins
            air.setTime(clip.startTime);
            return;
        }
        Rafts.Log now = new Rafts(AbyssGame.SEED).now(log, clip.startTime);
        double x = now.x() + Math.cos(log.angle()) * startAlong;
        double z = now.z() + Math.sin(log.angle()) * startAlong;
        settled = loaded ? settled + 1 : 0;
        if (settled < SETTLE_FRAMES) {
            player.flying = true;
            player.teleport(x, com.example.abyss.world.water.OceaniaSea.LEVEL + 12, z);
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
                use = step != current ? step.use : use;
                input.roll = step.roll && step != current;
                current = step;
                input.forward = step.forward;
                input.strafe = step.strafe;
                input.jump = step.jump;
                input.sprint = step.sprint;
                input.descend = step.descend;
                if (step.fly != null) {
                    player.flying = step.fly;
                }
                player.yaw += step.turn * dt;
                player.pitch += step.tilt * dt;
                ArtClips.keys(clip, input);
                return;
            }
            t -= step.seconds;
        }
    }

    /** The power the script wants used now, once, or null. */
    Powers.Power takeUse() {
        Powers.Power now = use;
        use = null;
        return now;
    }

    /** Whether the clip is about the knowledge book. */
    boolean reads() {
        return clip.name.equals("book");
    }

    /** Whether what they feel is part of the film: the edges of the view, and the words. */
    boolean feels() {
        return clip.name.equals("cold-run-eyes") || clip.name.equals("mending-eyes") || ArtClips.ours(clip) && !clip.filmed || ArtClips.own(clip) || DeepClips.eyes(clip) || DelverClips.ours(clip) && !clip.filmed;
    }

    private static final int PACKS = 4;
    private final java.util.concurrent.ExecutorService packs = java.util.concurrent.Executors.newFixedThreadPool(PACKS, r -> {
        Thread t = new Thread(r, "packs pictures");
        t.setDaemon(true); // a clip that fails ends at once; one that is done waits for them
        return t;
    });
    private final java.util.concurrent.Semaphore room = new java.util.concurrent.Semaphore(PACKS * 2);

    int frame() {
        return frame;
    }

    /** Whether the clip is seen through the player's eyes, so they aren't drawn. */
    boolean firstPerson() {
        return clip.site != null && !clip.behind && !(DeepClips.own(clip) && !DeepClips.alone(clip) && !DeepClips.eyes(clip)) && (!clip.filmed || SwordClips.own(clip) || FightClips.own(clip) || ArtClips.own(clip));
    }

    /** Whether a camera of its own films whoever meets one of those below the forest. */
    boolean fromOutside() {
        return DeepClips.own(clip) && !DeepClips.eyes(clip);
    }

    /** Whether the clip is seen with the game's own third-person camera. */
    boolean behind() {
        return clip.behind;
    }

    /** The film camera for this frame: circling the player's eyes, looking at them. */
    void placeCamera(Vector3 eye, com.example.abyss.render.Camera camera) {
        if (DeepClips.sees(clip, camera)) {
            return;
        }
        if (firstPerson()) {
            camera.position.set(eye);
            return;
        }
        float t = frame * FRAME;
        SwordClips.between(clip, eye);
        FightClips.between(clip, eye);
        ArtClips.between(clip, eye);
        if (MeetClips.sees(clip, eye, camera)) {
            return;
        }
        float yaw = (clip.filmed ? clip.site[3] : (float) Math.toDegrees(log.angle())) + clip.cameraBearing + clip.cameraSpin * t;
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
        com.badlogic.gdx.files.FileHandle to = Gdx.files.absolute(dir.resolve(String.format(Locale.ROOT, "%05d.png", frame)).toString());
        // Packing a picture takes longer than drawing it: a few at a time beside the game.
        room.acquireUninterruptibly();
        packs.execute(() -> {
            try {
                PixmapIO.writePNG(to, pixmap, 1, false);
            } finally {
                pixmap.dispose();
                room.release();
            }
        });
        frame++;
        boolean done = frame * FRAME >= clip.seconds();
        if (done) {
            packs.close(); // waits for the last of them
            Gdx.app.log("Clip", clip.name + ": " + frame + " frames in " + dir);
        }
        return done;
    }
}
