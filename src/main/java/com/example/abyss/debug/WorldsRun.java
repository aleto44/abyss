package com.example.abyss.debug;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.example.abyss.core.Start;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Goes in and out of several worlds in one run, in a hidden window, as somebody would from the shelf: makes one for every seed, stays in each for some
 * seconds, puts it away, and then goes back into the first. Prints how long each took to begin and what memory is held, and takes a picture in each.
 * Run by {@code gradlew worldsRun}, in a folder of its own.
 */
public final class WorldsRun extends ApplicationAdapter {

    private final Path dir;
    private final String[] seeds;
    private final double stays;
    private final Start start;
    private int nr = -1;
    private double left;
    private int frames;
    private long from;
    private boolean settled;
    /** Whether the page of the next one is open, and it isn't ready yet. */
    private boolean waits;
    /** Whether the dark a world begins with is over. */
    private boolean seen;

    private WorldsRun(Path dir, String[] seeds, double stays) {
        this.dir = dir;
        this.seeds = seeds;
        this.stays = stays;
        start = new Start(dir.resolve("home"), null, com.example.abyss.item.Party.ALONE, null, Double.NaN);
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createDirectories(Path.of(args[0]));
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(1280, 720);
        config.setInitialVisible(false);
        config.disableAudio(true);
        config.useVsync(false);
        new Lwjgl3Application(new WorldsRun(dir, args[1].split(","), Double.parseDouble(args[2])), config);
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
        frames++;
        if (!settled && start.settled()) {
            settled = true;
            System.out.printf(Locale.ROOT, "%d: all there after %d ms%n", nr, (System.nanoTime() - from) / 1_000_000);
        }
        if (waits) {
            if (start.lets(nr < seeds.length ? seeds[nr] : null, 0)) {
                goes();
            }
            return;
        }
        if (!seen && nr >= 0 && start.seen()) {
            seen = true;
            System.out.printf(Locale.ROOT, "%d: seen after %d ms%n", nr, (System.nanoTime() - from) / 1_000_000);
        }
        left -= Math.min(0.25, Gdx.graphics.getDeltaTime());
        if (left > 0) {
            return;
        }
        if (nr >= 0 && nr <= seeds.length) {
            Pixmap p = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
            PixmapIO.writePNG(Gdx.files.absolute(dir.toAbsolutePath().resolve("world-" + nr + ".png").toString()), p, -1, true);
            p.dispose();
            System.gc();
            Runtime r = Runtime.getRuntime();
            System.out.printf(Locale.ROOT, "%d: %s, %d frames, %d MB%n", nr, start.told(), frames, (r.totalMemory() - r.freeMemory()) >> 20);
            start.back();
            held();
        }
        nr++;
        if (nr > seeds.length) {
            // Threads that were still at it when their world was put away end when they are done.
            long until = System.currentTimeMillis() + 60_000;
            while (System.currentTimeMillis() < until && Thread.getAllStackTraces().keySet().stream().anyMatch(t -> t.getName().equals("life"))) {
                java.util.concurrent.locks.LockSupport.parkNanos(200_000_000L);
            }
            System.out.println("at the end:");
            held();
            Gdx.app.exit();
            return;
        }
        from = System.nanoTime();
        waits = true;
    }

    /** Into the next one, once the page of its book would let one in. */
    private void goes() {
        waits = false;
        System.out.printf(Locale.ROOT, "%d: the page waited %d ms%n", nr, (System.nanoTime() - from) / 1_000_000);
        from = System.nanoTime();
        settled = seen = false;
        if (nr < seeds.length) {
            start.makes("Run " + seeds[nr], seeds[nr], nr % 2 == 1, com.example.abyss.item.Party.ALONE);
        } else {
            start.again(0);
        }
        System.out.printf(Locale.ROOT, "%d: begins after %d ms%n", nr, (System.nanoTime() - from) / 1_000_000);
        frames = 0;
        left = stays;
    }

    /** Prints what of the game is still held after a world was put away: of each class that has thousands of them or takes megabytes. */
    private static void held() {
        try {
            String all = (String) java.lang.management.ManagementFactory.getPlatformMBeanServer().invoke(new javax.management.ObjectName("com.sun.management:type=DiagnosticCommand"),
                    "gcClassHistogram", new Object[]{new String[0]}, new String[]{String[].class.getName()});
            all.lines().filter(l -> l.matches("\\s*\\d+:.*")).map(l -> l.trim().split("\\s+")).filter(l -> Long.parseLong(l[2]) > 12_000_000
                    || l[3].matches(".*\\.(AbyssGame|World|Life|Play|ChunkStreamer|LodStreamer|WorldRenderer|Soundscape|Folk|Town|TownMap|IslandWater|HollowTree|RootedForest|ProceduralGenerator)"))
                    .forEach(l -> System.out.printf("      %10s of %6d KB  %s%n", l[1], Long.parseLong(l[2]) >> 10, l[3]));
        } catch (javax.management.JMException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void dispose() {
        start.dispose();
    }
}
