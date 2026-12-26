package com.example.abyss;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.example.abyss.core.AbyssGame;
import com.example.abyss.core.Start;
import com.example.abyss.core.Window;
import com.example.abyss.debug.BusyComputer;
import com.example.abyss.engine.Failures;
import com.example.abyss.engine.FirstTurn;
import com.example.abyss.engine.ReadAhead;
import com.example.abyss.item.Party;
import com.example.abyss.settings.Settings;
import com.example.abyss.world.gen.Kept;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Desktop entry point.
 * <ul>
 *   <li>{@code --flythrough}: scripted dive benchmark; {@code --flythrough=NAME,...}: scenes to time instead, such as {@code town} (or
 *       {@code town-empty}), {@code foot}, {@code layers} or {@code all} ({@code core/BenchmarkScenes}). {@code --gpu}: what drawing costs the
 *       graphics card instead of how long frames take. {@code --frames=DIR}: a table of every frame of each scene. {@code --hidden}: without
 *       showing the window. {@code --busy=N}: beside another program that keeps N of the processor's threads busy. {@code --size=WxH} as below.</li>
 *   <li>{@code --swaps=DIR [--no-fades] [--only=word,...]}: flies fixed paths measuring how much swaps between
 *       levels of detail jump, writes {@code DIR/report.txt} and the worst frames, and exits.</li>
 *   <li>{@code --distant=DIR [--only=word,...]}: draws places in blocks and in distant terrain, writes both side by side to
 *       {@code DIR/<place>.png} with {@code DIR/report.txt}, and exits 1 if one differs too much.</li>
 *   <li>{@code --pose=x,y,z,yaw,pitch}: start there instead of at spawn, flying without
 *       collision (handy for checking a view).</li>
 *   <li>{@code --world=NAME}: go straight into the world saved as that in {@code saves}, without the shelf to choose one from. {@code --pose} saves nothing
 *       unless this is given; {@code --capture} only reads it; the other checks ignore it.</li>
 *   <li>{@code --party=alone|few|many}: how many people the world of {@code --world} is made for, if it is a new one ({@code item/Party}).</li>
 *   <li>{@code --home=DIR}: the game's folder, with its worlds and settings, instead of {@code .abyss} in the home folder.</li>
 *   <li>{@code --capture=DIR}: headless check. Renders views in a hidden window to
 *       {@code DIR/<name>.png} once their terrain has loaded, writes {@code DIR/report.txt}
 *       and exits. Uses the standard views unless {@code --pose} (one view, "pose") or
 *       {@code --views=name:x,y,z,yaw,pitch;name:...} is given. {@code --baseline=DIR}
 *       compares each picture with the one of the same name there and exits 1 if one
 *       changed. {@code --size=WxH} sets the picture size (default 1600x900).
 *       {@code --only=word,...} keeps the standard views whose names contain one of the words.</li>
 *   <li>{@code --clip=NAME [--clips-dir=DIR]}: records a scripted clip of play, every frame a
 *       picture in DIR/NAME (default build/clips), in a hidden window, and exits; see
 *       {@code core/ClipRecorder}. {@code --size} sets the picture size; {@code --near} leaves out all that is far off, which starts
 *       in a few seconds and does for looking at how somebody moves.</li>
 *   <li>{@code --hour=H}: it is always this hour, 0 to 24, with a full moon at night; with -1 time goes on in a timing as well. Without it pictures, clips and timings are of a late
 *       afternoon. A view's name may have its own: {@code crater@22}, or {@code crater@22n} for a night without a moon.</li>
 * </ul>
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        // Streams' shared pool (the island's water, worked out at the start) would take every core. It
        // reads this once, when first used. The checks without a window get it from build.gradle.
        System.setProperty("java.util.concurrent.ForkJoinPool.common.parallelism",
                String.valueOf(WorldConstants.WORKER_THREADS));
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Abyss");
        int width = Window.WIDE;
        int height = Window.HIGH;
        boolean sized = false;
        config.setBackBufferConfig(8, 8, 8, 8, 24, 0, 0);
        config.useVsync(true);
        config.setForegroundFPS(0);
        config.setIdleFPS(30);
        String flythrough = null;
        boolean gpu = false;
        boolean hidden = false;
        int busy = 0;
        Path framesDir = null;
        float[] pose = null;
        String poseText = null;
        Path captureDir = null;
        Path swapsDir = null;
        Path distantDir = null;
        boolean fades = true;
        Path baselineDir = null;
        List<String[]> views = null;
        List<String> only = null;
        String clip = null;
        boolean near = false;
        String worldName = null;
        double hour = Double.NaN;
        Party party = Party.ALONE;
        Path home = Path.of(System.getProperty("user.home"), ".abyss");
        Path clipDir = Path.of("build/clips");
        for (String arg : args) {
            if (arg.equals("--flythrough") || arg.startsWith("--flythrough=")) {
                flythrough = arg.substring(Math.min(arg.length(), "--flythrough=".length()));
            } else if (arg.equals("--gpu")) {
                gpu = true;
            } else if (arg.equals("--hidden")) {
                hidden = true;
            } else if (arg.startsWith("--busy=")) {
                busy = Integer.parseInt(arg.substring("--busy=".length()));
            } else if (arg.startsWith("--frames=")) {
                framesDir = Path.of(arg.substring("--frames=".length()));
            } else if (arg.startsWith("--pose=")) {
                poseText = arg.substring("--pose=".length());
                String[] parts = poseText.split(",");
                pose = new float[5];
                for (int i = 0; i < parts.length && i < 5; i++) {
                    pose[i] = Float.parseFloat(parts[i].trim());
                }
            } else if (arg.startsWith("--swaps")) {
                swapsDir = Path.of(arg.startsWith("--swaps=") ? arg.substring("--swaps=".length()) : "build/swaps");
            } else if (arg.startsWith("--distant=")) {
                distantDir = Path.of(arg.substring("--distant=".length()));
            } else if (arg.equals("--no-fades")) {
                fades = false;
            } else if (arg.startsWith("--capture")) {
                captureDir = Path.of(arg.startsWith("--capture=") ? arg.substring("--capture=".length()) : "build/captures");
            } else if (arg.startsWith("--baseline=")) {
                baselineDir = Path.of(arg.substring("--baseline=".length()));
            } else if (arg.startsWith("--views=")) {
                views = new ArrayList<>();
                for (String view : arg.substring("--views=".length()).split(";")) {
                    String[] nameAndPose = view.split(":", 2);
                    views.add(parseView(nameAndPose[0].trim(), nameAndPose[1]));
                }
            } else if (arg.startsWith("--world=")) {
                worldName = arg.substring("--world=".length());
                if (!worldName.matches("[A-Za-z0-9_-]+")) {
                    throw new IllegalArgumentException("A world's name is letters, digits, - and _: " + worldName);
                }
            } else if (arg.startsWith("--party=")) {
                party = Party.valueOf(arg.substring("--party=".length()).toUpperCase(java.util.Locale.ROOT));
            } else if (arg.startsWith("--home=")) {
                home = Path.of(arg.substring("--home=".length()));
            } else if (arg.startsWith("--clip=")) {
                clip = arg.substring("--clip=".length());
            } else if (arg.equals("--near")) {
                near = true;
            } else if (arg.startsWith("--clips-dir=")) {
                clipDir = Path.of(arg.substring("--clips-dir=".length()));
            } else if (arg.startsWith("--hour=")) {
                hour = Double.parseDouble(arg.substring("--hour=".length()));
            } else if (arg.startsWith("--only=")) {
                only = List.of(arg.substring("--only=".length()).split(","));
            } else if (arg.startsWith("--size=")) {
                String[] parts = arg.substring("--size=".length()).toLowerCase().split("x");
                width = Integer.parseInt(parts[0].trim());
                height = Integer.parseInt(parts[1].trim());
                sized = true;
            } else {
                System.err.println("Unknown argument: " + arg);
            }
        }
        if (swapsDir != null || distantDir != null || clip != null || captureDir != null) {
            config.disableAudio(true); // pictures: nothing to hear, and maybe nothing to play it on
        }
        ReadAhead.classes(Main.class);
        if (swapsDir != null || distantDir != null || clip != null || flythrough != null || captureDir != null) {
            Kept.in(Files.isDirectory(Path.of("build")) ? Path.of("build", "kept") : null); // a check: nothing of it goes into the game's folder
        } else {
            Kept.in(home.resolve("kept"));
        }
        if (swapsDir != null) {
            config.setWindowedMode(960, 540);
            config.setInitialVisible(false);
            config.setResizable(false);
            new Lwjgl3Application(AbyssGame.forSwaps(swapsDir, fades, only).atHour(hour), config);
            return;
        }
        config.setWindowedMode(width, height);
        if (distantDir != null) {
            createFolder(distantDir);
            config.setInitialVisible(false);
            config.setResizable(false);
            AbyssGame game = AbyssGame.forDistant(distantDir, only).atHour(hour);
            new Lwjgl3Application(game, config);
            System.exit(game.exitCode());
        }
        if (clip != null) {
            config.setInitialVisible(false);
            config.setResizable(false);
            new Lwjgl3Application(AbyssGame.forClip(clip, clipDir, near).atHour(hour), config);
            return;
        }
        if (flythrough != null) {
            config.setInitialVisible(!hidden);
            if (busy > 0) {
                BusyComputer.beside(busy);
            }
            FirstTurn.forThisThread();
            new Lwjgl3Application(AbyssGame.forFlythrough(flythrough, gpu, framesDir).atHour(hour), config);
            return;
        }
        if (captureDir == null) {
            FirstTurn.forThisThread();
            boolean looks = pose != null && worldName == null;
            Settings settings = new Settings(home);
            if (!looks && !sized && settings.on(Settings.Switch.FILLS)) {
                config.setFullscreenMode(Lwjgl3ApplicationConfiguration.getDisplayMode());
            }
            Failures.in(home.resolve("crashes"), List::of);
            Thread.setDefaultUncaughtExceptionHandler((thread, t) -> Failures.inBackground("The thread \"" + thread.getName() + "\"", t));
            Start start = looks ? null : new Start(home, settings, worldName, party, pose, hour);
            try {
                new Lwjgl3Application(looks ? new AbyssGame(pose).at(home).likes(settings).atHour(hour) : start, config);
            } catch (Throwable t) {
                if (looks) {
                    Failures.crashed(t, List.of());
                } else {
                    start.crashed(t); // has been told already, unless it broke outside a frame
                }
                t.printStackTrace();
                System.exit(1); // or a thread that is still at something keeps it running without a window
            }
            return;
        }
        if (views == null && poseText != null) {
            views = new ArrayList<>();
            views.add(parseView("pose", poseText));
        }
        createFolder(captureDir);
        config.setInitialVisible(false);
        config.setResizable(false);
        AbyssGame game = AbyssGame.forCapture(views, only, captureDir, baselineDir).atHour(hour);
        if (worldName != null) {
            game.savedAt(home.resolve("saves").resolve(worldName + ".abyss")); // only read
        }
        new Lwjgl3Application(game, config);
        System.exit(game.exitCode());
    }

    private static void createFolder(Path dir) {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String[] parseView(String name, String pose) {
        String[] parts = pose.split(",");
        if (parts.length != 5) {
            throw new IllegalArgumentException("A view needs x,y,z,yaw,pitch: " + pose);
        }
        String[] view = new String[6];
        view[0] = name;
        for (int i = 0; i < 5; i++) {
            view[i + 1] = parts[i].trim();
        }
        return view;
    }
}
