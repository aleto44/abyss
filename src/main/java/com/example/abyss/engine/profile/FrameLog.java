package com.example.abyss.engine.profile;

import java.io.IOException;
import java.io.PrintWriter;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Every frame of a stretch of play: how long it took, how much of that the main thread worked, and what went to which {@link Part}, on that
 * thread and on the graphics card. For benchmarks; it watches from the moment it is made, and keeps what comes between {@link #clear} and {@link #summary}.
 */
public final class FrameLog {

    /** What a screen at 143 Hz, at 60 Hz and at 30 Hz gives a frame, in milliseconds. */
    private static final float[] LIMITS = {7f, 16.7f, 33.3f};
    private static final int PARTS = Part.ALL.length;

    // The columns of a frame.
    private static final int WALL = 0;
    private static final int BUSY = 1;
    private static final int GPU = 2;
    private static final int GARBAGE = 3;
    private static final int DRAWS = 4;
    private static final int QUADS = 5;
    private static final int SHADOW_DRAWS = 6;
    private static final int SHADOW_QUADS = 7;
    private static final int UPLOADS = 8;
    private static final int WALLS = 9;
    private static final int BUSIES = WALLS + PARTS;
    private static final int GPUS = BUSIES + PARTS;
    private static final int PIXELS = GPUS + PARTS;
    private static final int COLUMNS = PIXELS + PARTS;
    /** How many of the slowest frames are told of. */
    private static final int WORST = 4;
    /** Rows made beforehand. */
    private static final int READY = 1 << 14;

    private final ThreadClock clock = new ThreadClock();
    private final com.sun.management.OperatingSystemMXBean system = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
    private final GpuParts gpu;
    private final boolean ballast;
    /** A row for each frame, and rows for those to come. */
    private final List<float[]> rows = new ArrayList<>();
    private int frames;
    /** The number of the first frame kept, of all there were, and of the one that runs. */
    private long first;
    private long number;

    private float[] row = new float[COLUMNS];
    private Part part = Part.OTHER;
    private long frameStart;
    private long partStart;
    private double frameBusy;
    private double partBusy;
    private long allocated;

    private long sinceNanos;
    private long processNanos;
    private long gcCount;
    private long gcMillis;

    /** @param ballast whether to measure what drawing costs the graphics card, whatever the processor does ({@link GpuParts}); frames take far longer then */
    public FrameLog(boolean ballast) {
        this.ballast = ballast;
        row(READY);
        gpu = new GpuParts(ballast, this::drawn);
        Part.tell(this);
    }

    /** A frame begins, and the one before is over. */
    public void frame() {
        long now = System.nanoTime();
        double busy = clock.millis();
        if (frameStart != 0) {
            close(now, busy);
            row[WALL] = (now - frameStart) / 1e6f;
            row[BUSY] = (float) (busy - frameBusy);
            long bytes = clock.allocated();
            row[GARBAGE] = (bytes - allocated) / 1024f;
            frames++;
            number++;
            row = row(frames);
        }
        allocated = clock.allocated();
        frameStart = partStart = now;
        frameBusy = partBusy = busy;
        part = Part.OTHER;
        gpu.begin(number);
        gpu.mark(Part.OTHER);
    }

    void part(Part next) {
        long now = System.nanoTime();
        double busy = clock.millis();
        close(now, busy);
        part = next;
        partStart = now;
        partBusy = busy;
        gpu.mark(next);
    }

    private void close(long now, double busy) {
        row[WALLS + part.ordinal()] += (now - partStart) / 1e6f;
        row[BUSIES + part.ordinal()] += (float) (busy - partBusy);
    }

    /** What the frame drew, in calls and quads, apart from that what it drew into the shadow map, and how many meshes it sent to the card. */
    public void drew(int calls, long quads, int shadowCalls, long shadowQuads, int uploads) {
        row[DRAWS] = calls;
        row[QUADS] = quads;
        row[SHADOW_DRAWS] = shadowCalls;
        row[SHADOW_QUADS] = shadowQuads;
        row[UPLOADS] = uploads;
    }

    private void drawn(long frame, float[] ms, float[] pixels) {
        if (frame < first) {
            return;
        }
        float[] r = row((int) (frame - first));
        float all = 0;
        for (int p = 0; p < PARTS; p++) {
            r[GPUS + p] = ms[p];
            r[PIXELS + p] = pixels[p];
            all += p == Part.BALLAST.ordinal() || p == Part.SWAP.ordinal() ? 0 : ms[p];
        }
        r[GPU] = all;
    }

    private float[] row(int frame) {
        while (rows.size() <= frame) {
            rows.add(new float[COLUMNS]);
        }
        return rows.get(frame);
    }

    /** Forgets all frames so far, and what this one has done: something new is measured from here. */
    public void clear() {
        for (int i = 0; i <= frames; i++) {
            Arrays.fill(rows.get(i), 0);
        }
        frames = 0;
        first = number;
        row = row(0);
        sinceNanos = frameStart = partStart = System.nanoTime();
        frameBusy = partBusy = clock.millis();
        allocated = clock.allocated();
        processNanos = system.getProcessCpuTime();
        gcCount = gc(true);
        gcMillis = gc(false);
    }

    private static long gc(boolean count) {
        long sum = 0;
        for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans()) {
            // The Z collector tells its work beside the game and the moments it stops it apart.
            boolean pauses = b.getName().contains("Pauses");
            if (count != pauses) {
                sum += Math.max(0, count ? b.getCollectionCount() : b.getCollectionTime());
            }
        }
        return sum;
    }

    public int frames() {
        return frames;
    }

    /** What the frames since {@link #clear} were like, in lines. */
    public List<String> summary() {
        List<String> out = new ArrayList<>();
        if (frames == 0) {
            return List.of("no frames");
        }
        double seconds = (System.nanoTime() - sinceNanos) / 1e9;
        float[] wall = column(WALL);
        out.add(line("%d frames in %.1f s, avg %.2f ms (%.0f fps)", frames, sum(wall) / 1000, sum(wall) / frames, 1000 * frames / sum(wall)));
        out.add(line("p50 %.2f  p95 %.2f  p99 %.2f  p99.9 %.2f  max %.2f ms", at(wall, 0.5), at(wall, 0.95), at(wall, 0.99), at(wall, 0.999), wall[frames - 1]));
        StringBuilder over = new StringBuilder("frames over");
        for (float limit : LIMITS) {
            int n = 0;
            for (float ms : wall) {
                n += ms > limit ? 1 : 0;
            }
            over.append(line(" %s ms: %d (%.1f%%)  ", limit == 7f ? "7" : String.valueOf(limit), n, 100.0 * n / frames));
        }
        out.add(over.toString().stripTrailing());
        float[] busy = column(BUSY);
        float[] garbage = column(GARBAGE);
        Runtime rt = Runtime.getRuntime();
        out.add(line("main thread works %.2f ms a frame (p99 %.2f, max %.2f), leaves %.0f KB of garbage; all threads %.1f cores; %d collections, %d ms of pauses; heap %d MB",
                sum(busy) / frames, at(busy, 0.99), busy[frames - 1], sum(garbage) / frames, (system.getProcessCpuTime() - processNanos) / 1e9 / seconds,
                gc(true) - gcCount, gc(false) - gcMillis, (rt.totalMemory() - rt.freeMemory()) >> 20));
        double waits = (sum(column(WALLS + Part.SWAP.ordinal())) - sum(column(BUSIES + Part.SWAP.ordinal()))) / frames;
        out.add(line("and waits %.2f ms for the graphics card or the screen, %.2f for its turn on a processor and the rest", waits, Math.max(0, (sum(wall) - sum(busy)) / frames - waits)));
        out.add(line("%.0f draw calls, %,.0f quads, and for the shadows %.0f, %,.0f; %.1f uploads a frame", sum(column(DRAWS)) / frames, sum(column(QUADS)) / frames,
                sum(column(SHADOW_DRAWS)) / frames, sum(column(SHADOW_QUADS)) / frames, sum(column(UPLOADS)) / frames));
        if (!ballast) {
            out.add(worst());
        }
        parts(out, "main thread, ms a frame it works on", BUSIES, Part.BALLAST);
        float[] drawn = column(GPU);
        int some = 0;
        for (float ms : drawn) {
            some += ms > 0 ? 1 : 0;
        }
        if (some > 0) {
            float[] known = Arrays.copyOfRange(drawn, frames - some, frames);
            out.add(line("graphics card %.2f ms a frame (half under %.2f, 1 in 100 over %.2f)%s", sum(known) / some, at(known, 0.5), at(known, 0.99),
                    ballast ? "" : ", waiting for the main thread included"));
            if (ballast) {
                parts(out, "graphics card, ms a frame in the middle", GPUS, Part.SWAP);
                parts(out, "pixels shaded, thousands a frame", PIXELS, Part.SWAP);
            }
        }
        return out;
    }

    /** The slowest frames, and the parts in which most of their time went by, with what the thread worked of it. */
    private String worst() {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < frames; i++) {
            order.add(i);
        }
        order.sort((a, b) -> Float.compare(rows.get(b)[WALL], rows.get(a)[WALL]));
        StringBuilder text = new StringBuilder("the worst:");
        for (int i : order.subList(0, Math.min(WORST, frames))) {
            float[] r = rows.get(i);
            List<Part> parts = new ArrayList<>(List.of(Part.ALL));
            parts.sort((a, b) -> Float.compare(r[WALLS + b.ordinal()], r[WALLS + a.ordinal()]));
            text.append(line("  %.1f (", r[WALL]));
            for (int p = 0; p < 2; p++) {
                int at = parts.get(p).ordinal();
                text.append(line("%s%s %.1f, working %.1f", p == 0 ? "" : "; ", parts.get(p).label, r[WALLS + at], r[BUSIES + at]));
            }
            text.append(')');
        }
        return text.toString();
    }

    /** Each part's share, most first; the middle one of all frames for the card, whose clock other programs stretch, else the average. */
    private void parts(List<String> out, String what, int columns, Part without) {
        record Share(Part part, double value) {
        }
        List<Share> shares = new ArrayList<>();
        for (Part p : Part.ALL) {
            if (p != without && p != Part.BALLAST) {
                float[] all = column(columns + p.ordinal());
                shares.add(new Share(p, columns == BUSIES ? sum(all) / frames : at(all, 0.5)));
            }
        }
        shares.sort((a, b) -> Double.compare(b.value, a.value));
        double least = columns == PIXELS ? 1 : 0.005;
        StringBuilder text = new StringBuilder(what).append(':');
        for (Share s : shares) {
            if (s.value >= least) {
                text.append(line(columns == PIXELS ? "  %s %.0f" : "  %s %.2f", s.part.label, s.value));
            }
        }
        out.add(text.toString());
    }

    private static String line(String format, Object... values) {
        return String.format(Locale.ROOT, format, values);
    }

    /** One column of all frames, sorted. */
    private float[] column(int c) {
        float[] out = new float[frames];
        for (int i = 0; i < frames; i++) {
            out[i] = rows.get(i)[c];
        }
        Arrays.sort(out);
        return out;
    }

    private static double sum(float[] values) {
        double sum = 0;
        for (float v : values) {
            sum += v;
        }
        return sum;
    }

    private static float at(float[] sorted, double share) {
        return sorted[Math.min(sorted.length - 1, (int) (share * sorted.length))];
    }

    /** Writes every frame to a file: a row each, a column for each measure and part. */
    public void write(Path file) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(file))) {
            StringBuilder head = new StringBuilder("wall,busy,gpu,garbage,draws,quads,shadow draws,shadow quads,uploads");
            for (String of : new String[]{"wall", "busy", "gpu", "pixels"}) {
                for (Part p : Part.ALL) {
                    head.append(',').append(of).append(' ').append(p.name());
                }
            }
            w.println(head);
            for (int i = 0; i < frames; i++) {
                float[] r = rows.get(i);
                StringBuilder s = new StringBuilder();
                for (int c = 0; c < COLUMNS; c++) {
                    s.append(c == 0 ? "" : ",").append(r[c] == 0 ? "0" : line("%.4g", r[c]));
                }
                w.println(s);
            }
        }
    }
}
