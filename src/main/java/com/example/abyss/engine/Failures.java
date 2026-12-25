package com.example.abyss.engine;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * What went wrong: a crash, or a job on another thread that failed while the game goes on. Each is told on the console and, once a folder is
 * given, written to a file there with where the player was, so that it can be found out about later. The checks give none.
 */
public final class Failures {

    /** So many files a run for what failed in the background: the same thing often fails again and again. */
    private static final int MOST = 3;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss");

    private static Path folder;
    private static Supplier<List<String>> stands = List::of;
    private static int background;
    private static Throwable last;

    private Failures() {
    }

    /**
     * @param reports where files are written from now on, or null
     * @param where   lines that say how things stand in the game; asked on whichever thread something fails
     */
    public static synchronized void in(Path reports, Supplier<List<String>> where) {
        folder = reports;
        stands = where;
        background = 0;
        last = null;
    }

    /** How many times something failed in the background since {@link #in}. */
    public static synchronized int background() {
        return background;
    }

    /** Something on another thread failed; the game goes on without it. */
    public static synchronized void inBackground(String what, Throwable t) {
        background++;
        System.err.println("[Abyss] " + what + " failed: " + t);
        t.printStackTrace();
        if (background <= MOST) {
            write("failed", what + " failed, and the game went on.", t, List.of());
        }
    }

    /**
     * The game ends with this. Told only once, however often it is handed on.
     *
     * @param more what became of the world
     * @return the file, or null if there is none
     */
    public static synchronized Path crashed(Throwable t, List<String> more) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c == last) {
                return null;
            }
        }
        last = t;
        Path file = write("crash", "The game crashed.", t, more);
        System.err.println("[Abyss] The game crashed" + (file == null ? "." : "; what is known of it is in " + file));
        more.forEach(line -> System.err.println("[Abyss] " + line));
        return file;
    }

    private static Path write(String kind, String title, Throwable t, List<String> more) {
        if (folder == null) {
            return null;
        }
        StringWriter text = new StringWriter();
        PrintWriter out = new PrintWriter(text);
        out.println(title);
        more.forEach(out::println);
        out.println();
        try {
            stands.get().forEach(out::println);
        } catch (RuntimeException e) {
            out.println("How things stood can't be told: " + e);
        }
        Runtime r = Runtime.getRuntime();
        out.printf("Thread %s, %d of at most %d MB in use%n", Thread.currentThread().getName(), (r.totalMemory() - r.freeMemory()) >> 20, r.maxMemory() >> 20);
        out.printf("Game built %s, Java %s, %s %s%n", built(), System.getProperty("java.version"), System.getProperty("os.name"), System.getProperty("os.version"));
        out.println();
        t.printStackTrace(out);
        try {
            Files.createDirectories(folder);
            String name = kind + "-" + LocalDateTime.now().format(TIME);
            Path file = folder.resolve(name + ".txt");
            for (int i = 2; Files.exists(file); i++) {
                file = folder.resolve(name + "-" + i + ".txt");
            }
            Files.writeString(file, text.toString());
            return file;
        } catch (IOException | RuntimeException e) {
            System.err.println("[Abyss] No report of it could be written: " + e);
            return null;
        }
    }

    /** When what is running was built: its jar, or the newest of its classes. */
    private static String built() {
        try (Stream<Path> files = Files.walk(Path.of(Failures.class.getProtectionDomain().getCodeSource().getLocation().toURI()))) {
            long newest = files.filter(Files::isRegularFile).mapToLong(f -> f.toFile().lastModified()).max().orElseThrow();
            return LocalDateTime.ofInstant(Instant.ofEpochMilli(newest), ZoneId.systemDefault()).format(TIME);
        } catch (Exception e) {
            return "at a time unknown";
        }
    }
}
