package com.example.abyss.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.utils.BufferUtils;
import com.example.abyss.entity.Player;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Measures how much the picture jumps when terrain is swapped for a finer or coarser version
 * (pop-in), with the camera's own movement taken out. Flies fixed paths at playing speeds on a
 * fixed 60 frames a second, and each frame draws the scene twice at the same camera: once
 * before the frame's new meshes and fade progress, once after. The pixels that differ between
 * the two are what the swaps changed that frame; a pop shows as one frame with many of them, a
 * fade as the same change spread over many frames.
 * <p>
 * Writes {@code report.txt} and, for the worst frames, the picture before and after with the
 * changed pixels marked. Start with {@code ./gradlew swaps [-Pfades=off]}.
 */
final class SwapRecorder {

    static final float STEP = 1f / 60f;
    /** A pixel counts as changed when a colour channel moved by more than this (of 255). */
    private static final int CHANGE = 32;
    /** Frames at a segment's start left out: the first draws after a jump settle shadows and such. */
    private static final int WARMUP_FRAMES = 5;
    /** How many of the worst frames get pictures. */
    private static final int WORST = 6;
    /** How long to let a segment's start load before flying it. */
    private static final float SETTLE_LIMIT = 30f;

    /** A straight flight at a fixed speed, the camera turning at a fixed rate. */
    record Segment(String name, float x, float y, float z, float vx, float vy, float vz,
                   float yaw, float yawRate, float pitch, float seconds) {
    }

    /** Heights from the layer table, so the paths follow the layers when they move. */
    private static final float CLOUD_TOP = com.example.abyss.world.gen.Layer.CLOUD_FLOOR.getYStart();
    private static final float DRAIN_TOP = com.example.abyss.world.gen.Layer.THE_DRAIN.getYStart();

    static List<Segment> segments() {
        return List.of(
                // Flying over the island toward the pit, a bit faster than sprinting.
                new Segment("island-fly", 1500, 230, 200, -14, 0, 0, 180, 0, -12, 20),
                // Falling through the Hanging Gardens beside the shaft, slowly turning.
                new Segment("gardens-fall", 150, -1500, 0, 0, -30, 0, 30, 6, -25, 22),
                // The same at terminal velocity (Body.TERMINAL_VELOCITY), looking out and down.
                new Segment("gardens-dive", 150, -1450, 0, 0, -70, 0, 30, 6, -35, 12),
                // Walking pace along the Gardens' wall.
                new Segment("gardens-walk", 380, -1900, -300, 0, 0, 7, 0, 0, -10, 20),
                // Fast flying across the Gardens.
                new Segment("gardens-cross", -500, -1800, 300, 60, 0, 0, 90, 0, -15, 12),
                // Falling out of the Throat through the cloud deck and the banks under it.
                new Segment("cloud-fall", 300, CLOUD_TOP - 60, 0, 0, -30, 0, 0, 6, -30, 22),
                // Flying level through the first bank of clouds, turning; then climbing at a slant
                // through the banks into the deck.
                new Segment("cloud-cross", 2400, CLOUD_TOP - 620, -500, -50, 0, 25, 160, 5, -6, 16),
                new Segment("cloud-climb", 1500, CLOUD_TOP - 1500, 900, 20, 60, -20, 40, 6, 10, 18),
                // Falling down the Drain, then the same at terminal velocity (both stay inside it).
                new Segment("drain-fall", 40, DRAIN_TOP - 100, 0, 0, -30, 0, 0, 9, -40, 22),
                new Segment("drain-dive", 40, DRAIN_TOP - 50, 0, 0, -70, 0, 0, 9, -40, 12));
    }

    private final List<Segment> segments;
    private final Path outDir;
    private final String label;
    private final boolean fades;
    private int segment = -1;
    private boolean flying;
    private float waited;
    private int frame;
    private int frames;
    private float clock = 100f;

    private ByteBuffer before;
    private ByteBuffer after;
    private int width;
    private int height;

    private final List<Worst> worst = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    private final float[] scores = new float[1 << 12];
    private int scoreCount;
    private double total;
    private float max;

    private record Worst(String segment, int frame, float score, byte[] before, byte[] after, String events) {
    }

    /** Flies the paths whose name contains one of {@code only}'s words; every path when it is null. */
    SwapRecorder(Path outDir, boolean fades, List<String> only) {
        this.segments = segments().stream()
                .filter(s -> only == null || only.stream().anyMatch(s.name()::contains)).toList();
        if (segments.isEmpty()) {
            throw new IllegalArgumentException("No path's name contains any of " + only);
        }
        this.outDir = outDir;
        this.label = fades ? "fades on" : "fades off";
        this.fades = fades;
    }

    boolean fades() {
        return fades;
    }

    /** The fade clock for this frame: fixed steps, so runs compare. */
    float clock() {
        return clock;
    }

    /**
     * Moves the player for this frame. Returns false while waiting for a segment's start to
     * load (nothing is recorded then); {@code loaded} says whether it has.
     */
    boolean place(Player player, boolean loaded, float realDt) {
        if (segment < 0 || (flying && frame * STEP >= segments.get(segment).seconds())) {
            if (segment >= 0) {
                finishSegment();
            }
            segment++;
            if (segment == segments.size()) {
                return false;
            }
            flying = false;
            waited = 0;
            frame = 0;
        }
        Segment s = segments.get(segment);
        if (!flying) {
            pose(player, s, 0);
            waited += realDt;
            clock += 1f; // whatever loads meanwhile has finished fading when flying starts
            if ((loaded && waited > 1f) || waited > SETTLE_LIMIT) {
                flying = true;
                System.out.printf(Locale.ROOT, "[swaps] %s (%s)%n", s.name(), label);
            }
            return false;
        }
        player.prevX = player.x;
        player.prevY = player.y;
        player.prevZ = player.z;
        pose(player, s, frame * STEP);
        frame++;
        clock += STEP;
        return true;
    }

    boolean finished() {
        return segment >= segments.size();
    }

    private static void pose(Player player, Segment s, float t) {
        player.x = s.x() + s.vx() * t;
        player.y = s.y() + s.vy() * t;
        player.z = s.z() + s.vz() * t;
        player.prevX = player.x;
        player.prevY = player.y;
        player.prevZ = player.z;
        player.yaw = s.yaw() + s.yawRate() * t;
        player.pitch = s.pitch();
    }

    /** Reads the frame just drawn as the picture before this frame's swaps. */
    void readBefore() {
        before = read(before);
    }

    /** Reads the frame just drawn as the one after, and scores the difference. */
    void readAfter(String events) {
        after = read(after);
        int changed = 0;
        int n = width * height * 4;
        for (int i = 0; i < n; i += 4) {
            if (differs(before, after, i)) {
                changed++;
            }
        }
        float score = 100f * changed / (width * height);
        dumpFrame();
        if (frame <= WARMUP_FRAMES) {
            return;
        }
        record(score);
        if (score > 0.05f && (worst.size() < WORST || score > worst.get(worst.size() - 1).score())) {
            byte[] b = new byte[n];
            byte[] a = new byte[n];
            before.get(0, b);
            after.get(0, a);
            worst.add(new Worst(segments.get(segment).name(), frame, score, b, a, events));
            worst.sort(Comparator.comparingDouble(w -> -w.score()));
            if (worst.size() > WORST) {
                worst.remove(worst.size() - 1);
            }
        }
    }

    /**
     * With {@code ABYSS_SWAP_FRAMES=segment:from-to:step} in the environment, saves those frames
     * of that segment to {@code frames/}, to watch a stretch as a clip.
     */
    private void dumpFrame() {
        String spec = System.getenv("ABYSS_SWAP_FRAMES");
        if (spec == null) {
            return;
        }
        String[] parts = spec.split(":");
        String[] range = parts[1].split("-");
        int step = parts.length > 2 ? Integer.parseInt(parts[2]) : 1;
        int from = Integer.parseInt(range[0]);
        int to = Integer.parseInt(range[1]);
        if (!segments.get(segment).name().equals(parts[0]) || frame < from || frame > to || (frame - from) % step != 0) {
            return;
        }
        byte[] a = new byte[width * height * 4];
        after.get(0, a);
        try {
            Files.createDirectories(outDir.resolve("frames"));
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        save(a, outDir.resolve("frames").resolve(String.format(Locale.ROOT, "%s-%04d.png", parts[0], frame)), null);
    }

    private static boolean differs(ByteBuffer x, ByteBuffer y, int i) {
        for (int c = 0; c < 3; c++) {
            if (Math.abs((x.get(i + c) & 0xFF) - (y.get(i + c) & 0xFF)) > CHANGE) {
                return true;
            }
        }
        return false;
    }

    private ByteBuffer read(ByteBuffer buffer) {
        width = Gdx.graphics.getBackBufferWidth();
        height = Gdx.graphics.getBackBufferHeight();
        if (buffer == null || buffer.capacity() != width * height * 4) {
            buffer = BufferUtils.newByteBuffer(width * height * 4);
        }
        buffer.clear();
        Gdx.gl.glPixelStorei(GL20.GL_PACK_ALIGNMENT, 1);
        Gdx.gl.glReadPixels(0, 0, width, height, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, buffer);
        return buffer;
    }

    private void record(float score) {
        scores[scoreCount++] = score;
        frames++;
        total += score;
        max = Math.max(max, score);
    }

    /** Distances at which near chunks first arrived during the current segment. */
    final com.badlogic.gdx.utils.FloatArray arrivals = new com.badlogic.gdx.utils.FloatArray();

    private void finishSegment() {
        Segment s = segments.get(segment);
        float[] sorted = java.util.Arrays.copyOf(scores, scoreCount);
        java.util.Arrays.sort(sorted);
        int over05 = 0;
        int over2 = 0;
        double sum = 0;
        for (float v : sorted) {
            over05 += v > 0.5f ? 1 : 0;
            over2 += v > 2f ? 1 : 0;
            sum += v;
        }
        String line = String.format(Locale.ROOT,
                "%-14s %5d frames  changed %% of picture per frame: mean %.3f  p99 %.2f  max %.2f   frames over 0.5%%: %3d  over 2%%: %3d",
                s.name(), scoreCount, sum / Math.max(1, scoreCount),
                sorted.length == 0 ? 0 : sorted[Math.min(sorted.length - 1, (int) (0.99 * sorted.length))],
                sorted.length == 0 ? 0 : sorted[sorted.length - 1], over05, over2);
        if (arrivals.size > 0) {
            float[] d = arrivals.toArray();
            java.util.Arrays.sort(d);
            int under96 = 0;
            for (float v : d) {
                under96 += v < 96 ? 1 : 0;
            }
            line += String.format(Locale.ROOT, "\n               near chunks arrived: %d, distance p5 %.0f  p50 %.0f, closer than 96 blocks: %d",
                    d.length, d[(int) (d.length * 0.05)], d[d.length / 2], under96);
            arrivals.clear();
        }
        System.out.println("[swaps] " + line);
        lines.add(line);
        scoreCount = 0;
    }

    /** Writes the report and the worst frames' pictures. */
    void write() {
        try {
            Files.createDirectories(outDir);
            try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(outDir.resolve("report.txt")))) {
                out.println("Swap pop-in, " + label + ", " + width + "x" + height + ", a pixel changed = a channel moved > " + CHANGE);
                for (String line : lines) {
                    out.println(line);
                }
                out.printf(Locale.ROOT, "all            %5d frames  mean %.3f  max %.2f%n", frames, total / Math.max(1, frames), max);
                out.println("worst frames:");
                for (int i = 0; i < worst.size(); i++) {
                    Worst w = worst.get(i);
                    out.printf(Locale.ROOT, "  %d: %s frame %d (%.1f s), %.2f%% changed   %s%n", i + 1, w.segment(), w.frame(), w.frame() * STEP, w.score(), w.events());
                    save(w.before(), outDir.resolve(String.format(Locale.ROOT, "worst%d-before.png", i + 1)), null);
                    save(w.after(), outDir.resolve(String.format(Locale.ROOT, "worst%d-after.png", i + 1)), null);
                    save(w.after(), outDir.resolve(String.format(Locale.ROOT, "worst%d-marked.png", i + 1)), w.before());
                }
            }
            System.out.println("[swaps] report in " + outDir.resolve("report.txt").toAbsolutePath());
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Saves a picture, flipped upright; with {@code against}, changed pixels are marked red. */
    private void save(byte[] pixels, Path file, byte[] against) {
        Pixmap pixmap = new Pixmap(width, height, Pixmap.Format.RGBA8888);
        try {
            ByteBuffer out = pixmap.getPixels();
            ByteBuffer a = ByteBuffer.wrap(pixels);
            ByteBuffer b = against == null ? null : ByteBuffer.wrap(against);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int src = ((height - 1 - y) * width + x) * 4;
                    int dst = (y * width + x) * 4;
                    int r = pixels[src] & 0xFF;
                    int g = pixels[src + 1] & 0xFF;
                    int bl = pixels[src + 2] & 0xFF;
                    if (b != null) {
                        if (differs(a, b, src)) {
                            r = 255;
                            g = 0;
                            bl = 0;
                        } else {
                            r /= 2;
                            g /= 2;
                            bl /= 2;
                        }
                    }
                    out.put(dst, (byte) r);
                    out.put(dst + 1, (byte) g);
                    out.put(dst + 2, (byte) bl);
                    out.put(dst + 3, (byte) 0xFF);
                }
            }
            PixmapIO.writePNG(Gdx.files.absolute(file.toAbsolutePath().toString()), pixmap);
        } finally {
            pixmap.dispose();
        }
    }
}
