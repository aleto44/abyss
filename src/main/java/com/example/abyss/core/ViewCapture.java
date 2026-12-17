package com.example.abyss.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.example.abyss.entity.Player;
import com.example.abyss.render.RenderStats;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Renders fixed views to PNG files without anyone at the screen, then exits. Each view waits
 * until near and distant terrain have finished loading and uploading, so the picture is the
 * finished scene and not whatever streamed in first.
 * <p>
 * With a baseline folder it also compares each picture against the one of the same name
 * there and fails when too many pixels changed: a quick check that a change didn't break
 * rendering, usable on a machine with no monitor (under {@code xvfb-run} on Linux).
 */
final class ViewCapture {

    /** A camera position to capture. */
    record View(String name, float x, float y, float z, float yaw, float pitch) {
    }

    /**
     * The standard set: the island from the sea and from above, down the pit, then a view across
     * the shaft and one by its wall in each layer below.
     */
    static List<View> standardViews() {
        return List.of(
                new View("island-from-sea", 0, 1700, 7000, 270, -17),
                new View("crater", 0, 1700, 3000, 270, -33),
                new View("ring", 1250, 150, 0, 180, 0),
                new View("coast", 4200, 25, 0, 180, 4),
                new View("open-sea", 4200, 25, 0, 0, -6),
                new View("pit-from-rim", 0, 140, 1080, 270, -35),
                new View("edge-ledges", 0, -380, 350, 90, -8),
                new View("forest-ledges", 0, -1080, 250, 90, -12),
                new View("forest-funnel", 0, -1380, -100, 90, -20),
                new View("edge-path", 0, -436, 870, 30, -4),
                new View("waterfall-spray", 100, -160, -430, 261, -12),
                new View("waterfall-landing", -300, -420, 330, 133, -10),
                new View("waterfall-close", -420, -330, 470, 130, -14),
                new View("waterfall-stream", -560, -240, 640, 312, -62),
                new View("edge-grotto", 626, -222, 644, 47, -6),
                new View("grotto-mouth", 669, -230, 680, 45, -4),
                new View("shaft-upper", 0, -900, 0, 90, -20),
                new View("shaft-middle", 0, -2600, 0, 90, -20),
                new View("shaft-deep", 0, -4500, 0, 90, -20),
                new View("shaft-bottom", 0, -6000, 0, 90, -20),
                new View("looking-up", 0, -3000, 0, 0, 85),
                // One pair per lower layer: across the shaft, and close to its wall.
                new View("gardens-dome", 0, -1720, -250, 90, 25),
                new View("gardens-shaft", 0, -1700, 0, 30, -30),
                new View("gardens-wall", 420, -2000, 0, 0, -8),
                new View("gardens-foot", 0, -2150, -300, 90, -35),
                new View("skywalls-shaft", 0, -2800, 0, 30, -25),
                new View("skywalls-wall", 120, -3000, 0, 0, -8),
                new View("mycelium-shaft", 0, -3700, 0, 30, -40),
                new View("mycelium-wall", 30, -4000, 0, 0, -8),
                new View("oceania-shaft", 0, -4560, 0, 30, -25),
                new View("oceania-wall", 120, -4590, 0, 0, -8),
                new View("deep-shaft", 0, -5700, 0, 30, -40),
                new View("deep-wall", 50, -6500, 0, 0, -8));
    }

    /** Frames in a row the scene must be fully loaded before it counts as finished. */
    private static final int STABLE_FRAMES = 10;
    private static final float MIN_SECONDS = 1.5f;
    private static final float TIMEOUT_SECONDS = 300f;
    /** A channel that moved more than this counts the pixel as changed. */
    private static final int PIXEL_TOLERANCE = 24;
    /** More changed pixels than this fraction fails the comparison. */
    private static final double MAX_CHANGED_FRACTION = 0.02;

    private final List<View> views;
    private final Path outDir;
    private final Path baselineDir;
    private final List<String> report = new ArrayList<>();

    private int index;
    private float elapsed;
    private int stableFrames;
    private boolean failed;

    ViewCapture(List<View> views, Path outDir, Path baselineDir) {
        this.views = views;
        this.outDir = outDir;
        this.baselineDir = baselineDir;
    }

    /** The exit code once finished: 0, or 1 if a view timed out or differed from its baseline. */
    int exitCode() {
        return failed ? 1 : 0;
    }

    /** Puts the player at the current view; call every frame before streaming. */
    void placePlayer(Player player) {
        View view = views.get(index);
        player.flying = true;
        player.noclip = true;
        player.teleport(view.x(), view.y(), view.z());
        player.prevX = player.x;
        player.prevY = player.y;
        player.prevZ = player.z;
        player.vx = 0;
        player.vy = 0;
        player.vz = 0;
        player.yaw = view.yaw();
        player.pitch = view.pitch();
    }

    /**
     * Whether the view has finished loading and should be drawn and saved now. Call every frame.
     *
     * @param loaded true when nothing is left to generate, mesh or upload
     */
    boolean shouldCapture(float dt, boolean loaded) {
        elapsed += dt;
        stableFrames = loaded ? stableFrames + 1 : 0;
        if (elapsed >= MIN_SECONDS && stableFrames >= STABLE_FRAMES) {
            return true;
        }
        if (elapsed >= TIMEOUT_SECONDS) {
            System.out.printf("[capture] %s: terrain still loading after %.0f s, capturing anyway%n",
                    views.get(index).name(), elapsed);
            failed = true;
            return true;
        }
        return false;
    }

    /**
     * Saves the frame read back from the scene and moves to the next view.
     *
     * @return true when every view is done
     */
    boolean save(Pixmap frame, RenderStats stats) {
        View view = views.get(index);
        FileHandle file = Gdx.files.absolute(outDir.resolve(view.name() + ".png").toString());
        PixmapIO.writePNG(file, frame, -1, false);
        String line = String.format(Locale.ROOT,
                "%-20s %6.1f s   near %4d chunks %6.1f MB %,9d quads   distant %4d chunks %5.1f MB %,9d quads",
                view.name(), elapsed, stats.drawnChunks(), stats.gpuBytes() / 1048576.0, stats.drawnQuads(),
                stats.lodDrawnChunks(), stats.lodGpuBytes() / 1048576.0, stats.lodDrawnQuads());
        if (baselineDir != null) {
            line += "   " + compare(view, frame);
        }
        System.out.println("[capture] " + line);
        report.add(line);
        index++;
        elapsed = 0;
        stableFrames = 0;
        boolean done = index >= views.size();
        if (done) {
            writeReport();
        }
        return done;
    }

    private String compare(View view, Pixmap frame) {
        Path path = baselineDir.resolve(view.name() + ".png");
        if (!Files.exists(path)) {
            failed = true;
            return "NO BASELINE";
        }
        Pixmap base = new Pixmap(Gdx.files.absolute(path.toString()));
        try {
            if (base.getWidth() != frame.getWidth() || base.getHeight() != frame.getHeight()) {
                failed = true;
                return String.format(Locale.ROOT, "SIZE DIFFERS (baseline %dx%d)", base.getWidth(), base.getHeight());
            }
            double changed = changedFraction(base, frame);
            boolean ok = changed <= MAX_CHANGED_FRACTION;
            failed |= !ok;
            return String.format(Locale.ROOT, "%s %.2f%% of pixels changed", ok ? "ok" : "CHANGED", changed * 100);
        } finally {
            base.dispose();
        }
    }

    private static double changedFraction(Pixmap a, Pixmap b) {
        int changed = 0;
        int width = a.getWidth();
        int height = a.getHeight();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int pa = a.getPixel(x, y);
                int pb = b.getPixel(x, y);
                for (int shift = 8; shift <= 24; shift += 8) {
                    if (Math.abs(((pa >>> shift) & 0xFF) - ((pb >>> shift) & 0xFF)) > PIXEL_TOLERANCE) {
                        changed++;
                        break;
                    }
                }
            }
        }
        return changed / (double) (width * height);
    }

    private void writeReport() {
        Path file = outDir.resolve("report.txt");
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(file))) {
            for (String line : report) {
                out.println(line);
            }
        } catch (IOException e) {
            System.out.println("[capture] could not write " + file + ": " + e.getMessage());
        }
        System.out.println("[capture] " + (failed ? "FAILED" : "done") + ": " + views.size()
                + " views in " + outDir.toAbsolutePath());
    }

    /** Reads the currently bound framebuffer into a top-down RGBA pixmap. */
    static Pixmap readFrame(int width, int height) {
        Pixmap pixmap = new Pixmap(width, height, Pixmap.Format.RGBA8888);
        ByteBuffer pixels = pixmap.getPixels();
        Gdx.gl.glPixelStorei(com.badlogic.gdx.graphics.GL20.GL_PACK_ALIGNMENT, 1);
        Gdx.gl.glReadPixels(0, 0, width, height, com.badlogic.gdx.graphics.GL20.GL_RGBA,
                com.badlogic.gdx.graphics.GL20.GL_UNSIGNED_BYTE, pixels);
        // OpenGL rows start at the bottom; flip, and force alpha opaque.
        int rowBytes = width * 4;
        byte[] row = new byte[rowBytes];
        byte[] other = new byte[rowBytes];
        for (int y = 0; y < height / 2; y++) {
            int top = y * rowBytes;
            int bottom = (height - 1 - y) * rowBytes;
            pixels.position(top);
            pixels.get(row);
            pixels.position(bottom);
            pixels.get(other);
            pixels.position(top);
            pixels.put(other);
            pixels.position(bottom);
            pixels.put(row);
        }
        for (int i = 3; i < width * height * 4; i += 4) {
            pixels.put(i, (byte) 0xFF);
        }
        pixels.position(0);
        return pixmap;
    }
}
