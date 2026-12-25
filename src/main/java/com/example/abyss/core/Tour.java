package com.example.abyss.core;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.example.abyss.engine.Failures;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Party;
import com.example.abyss.world.edit.SaveFile;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

import static org.lwjgl.opengl.GL11.GL_NO_ERROR;
import static org.lwjgl.opengl.GL11.glGetError;

/**
 * Goes everywhere once and fails if anything breaks: {@code ./gradlew tour}. It plays the game as {@link Start} starts it, in a hidden window and a folder of
 * its own: the shelf, the first minute of a new world, then a few seconds in the town, in every layer, and in each piece of play of {@link BenchmarkScenes}, looking
 * straight up and down, from behind and with F3. It leaves the world and comes back, and last it breaks the game on purpose, to see that the world is
 * saved and a report written. Then it takes a few pictures the way {@code captureViews} does. It says nothing of how things look or how fast they are.
 */
public final class Tour extends ApplicationAdapter {

    /** What it goes to, in this order: as few as touch everything. The wild forest makes it night, and it stays night. */
    private static final String SCENES = "square,station,port,walk,bag,book,edge,forest,gardens,throat,rubble,clouds,splinters,ruin,giants,oceania,shelter,eruption,base,drain,boiler,source,fast-rock,sky,wild-forest";
    /** Pictures by name: of the town, of people and of play, whose scenes are made in ways of their own. */
    private static final List<String> VIEWS = List.of("life-square", "inside-inn", "hands-crate", "mend-splint", "find-splinters", "meet-body", "cold-freezing-before", "crater");
    private static final float BEAT = 1 / 30f;
    private static final int FRAMES = 75;
    private static final double LONGEST_WAIT = 90;
    /** So many seconds for the terrain far off, once what is near is there. */
    private static final double FAR_WAIT = 5;
    private static final String ON_PURPOSE = "The tour breaks the game here, on purpose";

    private enum Part { SHELF, OPENING, SCENES, AWAY, AGAIN, BREAKS }

    private final Path dir;
    private final Start start;
    private final List<BenchmarkScenes.Scene> scenes;
    private final List<String> wrong = new ArrayList<>();
    private Part part = Part.SHELF;
    private int nr;
    private boolean begun;
    private int frame;
    private long since = System.nanoTime();
    private boolean breaks;
    private double leftAt;
    private Path save;

    private Tour(Path dir, String scenes) {
        this.dir = dir;
        this.scenes = BenchmarkScenes.named(scenes);
        start = new Start(dir.resolve("home"), null, Party.ALONE, null, Double.NaN);
    }

    public static void main(String[] args) throws IOException {
        Path dir = Files.createDirectories(Path.of(args[0]));
        empty(dir); // pictures of the last time
        empty(dir.resolve("views"));
        empty(dir.resolve("home/saves"));
        empty(dir.resolve("home/crashes"));
        long began = System.nanoTime();
        Tour tour = new Tour(dir, args.length > 1 ? args[1] : SCENES);
        try {
            new Lwjgl3Application(tour, hidden());
        } catch (Throwable t) {
            tour.start.crashed(t); // as Main does
            tour.ended(t);
        }
        if (tour.wrong.isEmpty()) {
            tour.pictures();
        }
        System.out.printf(Locale.ROOT, "[tour] %s after %.0f s%n", tour.wrong.isEmpty() ? "nothing broke" : tour.wrong.size() + " WRONG", (System.nanoTime() - began) / 1e9);
        tour.wrong.forEach(w -> System.out.println("[tour]   " + w));
        System.exit(tour.wrong.isEmpty() ? 0 : 1);
    }

    /** Takes {@link #VIEWS} in a process of their own: a window can't be opened in one whose game has crashed. */
    private void pictures() throws IOException {
        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        command.addAll(ManagementFactory.getRuntimeMXBean().getInputArguments());
        command.addAll(List.of("-cp", System.getProperty("java.class.path"), "com.example.abyss.Main", "--capture=" + dir.resolve("views"), "--only=" + String.join(",", VIEWS)));
        try {
            int code = new ProcessBuilder(command).inheritIO().start().waitFor();
            if (code != 0) {
                wrong.add("captureViews ended with " + code + "; what it says is above");
            }
        } catch (InterruptedException e) {
            wrong.add("captureViews was interrupted");
        }
    }

    private static Lwjgl3ApplicationConfiguration hidden() {
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(1280, 720);
        config.setInitialVisible(false);
        config.disableAudio(true);
        config.useVsync(false);
        config.setForegroundFPS(0);
        return config;
    }

    /** Deletes the files right in a folder, none in folders below. */
    private static void empty(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            return;
        }
        try (Stream<Path> files = Files.list(folder)) {
            for (Path f : files.filter(Files::isRegularFile).toList()) {
                Files.delete(f);
            }
        }
    }

    @Override
    public void create() {
        start.create();
    }

    @Override
    public void resize(int width, int height) {
        start.resize(width, height);
    }

    @Override
    public void render() {
        start.render();
        frame++;
        switch (part) {
            case SHELF -> {
                if (frame == 30) {
                    picture("shelf");
                }
                if (frame > 30 && within("the page of a new world") && start.lets("42", 0)) {
                    start.makes("Tour", "42", false, Party.ALONE);
                    start.drives(this::drives, BEAT);
                    goesOn(Part.OPENING);
                }
            }
            case OPENING -> {
                AbyssGame game = start.game();
                if (!begun) {
                    begun = start.seen() || !within("the opening");
                    frame = 0;
                    return;
                }
                game.player().pitch = frame < 150 ? 0 : -89.5f; // at their feet while the helmet is buckled
                if (frame == 140) {
                    picture("opening");
                }
                if (frame == 300) {
                    game.play().opening.up();
                }
                if (frame == 330) {
                    goesOn(Part.SCENES);
                }
            }
            case SCENES -> scene(start.game());
            case AWAY -> {
                if (frame == 10) {
                    picture("shelf-again");
                }
                if (frame > 10 && within("the page of the world that was left") && start.lets(null, 0)) {
                    start.again(0);
                    start.drives(this::drives, BEAT);
                    goesOn(Part.AGAIN);
                }
            }
            case AGAIN -> {
                AbyssGame game = start.game();
                game.player().pitch = -10;
                if (frame == 1 && Math.abs(game.player().y - leftAt) > 20) {
                    wrong.add("again: the player was at y " + leftAt + " and came back at " + game.player().y);
                }
                if (frame > 10 && (arrived(game) || !within("the world that was left"))) {
                    picture("again");
                    save = start.save();
                    game.save(); // so that there is one to keep
                    goesOn(Part.BREAKS);
                }
            }
            case BREAKS -> {
                breaks = true;
                Gdx.app.postRunnable(() -> { // outside a frame, where a key press would break it: the harder way
                    throw new IllegalStateException(ON_PURPOSE);
                });
            }
        }
    }

    private void goesOn(Part to) {
        part = to;
        frame = 0;
        begun = false;
        since = System.nanoTime();
    }

    /** Whether what is waited for may still come; says once if it took too long. */
    private boolean within(String what) {
        if ((System.nanoTime() - since) / 1e9 < LONGEST_WAIT) {
            return true;
        }
        wrong.add(what + " didn't come within " + (int) LONGEST_WAIT + " s");
        since = System.nanoTime();
        Gdx.app.exit();
        return false;
    }

    /** Whether there is enough round the player to begin: all of it, or what is near and some of the rest. */
    private boolean arrived(AbyssGame game) {
        return game.settled() || game.life().ready() && game.built() && (System.nanoTime() - since) / 1e9 > FAR_WAIT;
    }

    private void drives(PlayerInput input, Player player) {
        if (part == Part.SCENES && begun && nr < scenes.size()) {
            scenes.get(nr).input(input, player, 1 / 60f);
        }
    }

    private void scene(AbyssGame game) {
        BenchmarkScenes.Scene s = scenes.get(nr);
        if (!begun) {
            s.hold(game);
            if (frame < 10 || !arrived(game) && within(s.name + ": its terrain")) {
                return;
            }
            game.renderer().swarming = true;
            s.begin(game);
            begun = true;
            frame = 0;
            return;
        }
        s.frame(game, frame * BEAT, BEAT);
        if (frame == 25) {
            picture(s.name);
        }
        game.setThirdPerson(frame > 30 && frame < 45);
        game.setDebug(frame > 40 && frame < 50);
        if (frame > 55 && !s.name.equals("walk")) {
            game.player().pitch = frame < 65 ? -89.5f : 89.5f;
        }
        if (frame < FRAMES) {
            return;
        }
        s.end(game);
        int error = glGetError();
        if (error != GL_NO_ERROR) {
            wrong.add(s.name + ": the graphics driver says error " + error);
        }
        if (Failures.background() > 0) {
            wrong.add(s.name + ": " + Failures.background() + " jobs failed in the background; the reports are in " + dir.resolve("home/crashes"));
            Failures.in(dir.resolve("home/crashes"), List::of);
        }
        System.out.printf(Locale.ROOT, "[tour] %-14s %.1f s%n", s.name, (System.nanoTime() - since) / 1e9);
        frame = 0;
        begun = false;
        since = System.nanoTime();
        if (++nr == scenes.size()) {
            leftAt = game.player().y;
            start.back();
            goesOn(Part.AWAY);
        }
    }

    /** Keeps a picture of the frame, and says so if there is nothing on it. */
    private void picture(String name) {
        int w = Gdx.graphics.getBackBufferWidth();
        int h = Gdx.graphics.getBackBufferHeight();
        Pixmap p = Pixmap.createFromFrameBuffer(0, 0, w, h);
        Set<Integer> colours = new HashSet<>();
        for (int i = 0; i < 4000; i++) {
            colours.add(p.getPixel((int) (i * 7919L % w), (int) (i * 104729L % h)) >>> 11);
        }
        PixmapIO.writePNG(Gdx.files.absolute(dir.toAbsolutePath().resolve(name + ".png").toString()), p, -1, true);
        p.dispose();
        if (colours.size() < 12) {
            wrong.add(name + ": the picture is empty, or nearly");
        }
    }

    /** The game broke, as it was to at the end, or before that. */
    private void ended(Throwable t) {
        if (!breaks || !String.valueOf(t.getMessage()).contains(ON_PURPOSE)) {
            t.printStackTrace();
            wrong.add("the game crashed at " + (part == Part.SCENES ? scenes.get(Math.min(nr, scenes.size() - 1)).name : part.name().toLowerCase(Locale.ROOT)) + ": " + t);
            return;
        }
        try (Stream<Path> reports = Files.list(dir.resolve("home/crashes"))) {
            List<Path> crashes = reports.filter(f -> f.getFileName().toString().startsWith("crash-")).toList();
            if (crashes.size() != 1 || !Files.readString(crashes.getFirst()).contains(ON_PURPOSE)) {
                wrong.add("breaking it on purpose left " + crashes.size() + " reports, not one that says so");
            }
            if (!Files.exists(WorldSaver.beforeCrash(save))) {
                wrong.add("breaking it on purpose didn't keep the save from before");
            }
            double saved = SaveFile.read(save).state().age();
            double before = SaveFile.read(WorldSaver.beforeCrash(save)).state().age();
            if (saved <= before) {
                wrong.add("breaking it on purpose didn't save the world: it is " + saved + " s old, and was " + before);
            }
        } catch (IOException | RuntimeException e) {
            wrong.add("what breaking it on purpose left can't be read: " + e);
        }
    }
}
