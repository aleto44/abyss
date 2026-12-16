package com.example.abyss.core;

import com.example.abyss.entity.Player;
import com.example.abyss.render.RenderStats;
import com.example.abyss.world.stream.ChunkStreamer;
import com.example.abyss.world.stream.StreamerStats;

import java.util.Arrays;

/**
 * Scripted camera run for measuring real frame times: spirals down the abyss from the
 * surface to the deepest layer at high speed, then prints frame-time percentiles.
 * Start with {@code ./gradlew run --args=--flythrough}.
 */
final class FlythroughBenchmark {

    private static final double START_Y = 150;
    private static final double END_Y = -6900;
    private static final double DESCENT_SPEED = 140;
    private static final double SPIRAL_RADIUS = 260;
    private static final double ANGULAR_SPEED = 0.25;
    private static final float WARMUP_SECONDS = 3f;
    private static final float REPORT_INTERVAL = 4f;

    private float[] frameMs = new float[1 << 14];
    private int frames;
    private float elapsed;
    private float sinceReport;
    private boolean started;
    private double angle;

    /** Moves the player along the path. Returns true when the run is over. */
    boolean update(Player player, float dt, ChunkStreamer streamer, RenderStats render) {
        elapsed += dt;
        if (!started) {
            player.teleport(SPIRAL_RADIUS, START_Y, 0);
            boolean warm = elapsed > WARMUP_SECONDS && streamer.isSettled();
            if (warm) {
                started = true;
                elapsed = 0;
                System.out.println("[flythrough] start: spiral descent at " + DESCENT_SPEED + " blocks/s");
            }
            return false;
        }
        record(dt * 1000f);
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
            StreamerStats s = streamer.stats();
            System.out.printf("[flythrough] y=%6.0f  loaded %5d  meshed %5d  backlog %4d  gen in flight %3d  GPU %6.1f MB  drawn %4d  quads %,9d  | distant GPU %5.1f MB  drawn %4d  quads %,9d%n",
                    y, s.loadedChunks(), s.meshedChunks(), s.meshBacklog(), s.genInFlight(),
                    render.gpuBytes() / 1048576.0, render.drawnChunks(), render.drawnQuads(),
                    render.lodGpuBytes() / 1048576.0, render.lodDrawnChunks(), render.lodDrawnQuads());
        }
        boolean done = y <= END_Y;
        if (done) {
            printSummary();
        }
        return done;
    }

    private void record(float ms) {
        if (frames == frameMs.length) {
            frameMs = Arrays.copyOf(frameMs, frames * 2);
        }
        frameMs[frames++] = ms;
    }

    private void printSummary() {
        float[] sorted = Arrays.copyOf(frameMs, frames);
        Arrays.sort(sorted);
        double total = 0;
        int over16 = 0;
        int over33 = 0;
        for (float ms : sorted) {
            total += ms;
            over16 += ms > 16.7f ? 1 : 0;
            over33 += ms > 33.3f ? 1 : 0;
        }
        System.out.printf("[flythrough] done: %d frames in %.1f s, avg %.2f ms (%.0f fps)%n",
                frames, total / 1000, total / frames, 1000 * frames / total);
        System.out.printf("[flythrough] p50 %.2f  p95 %.2f  p99 %.2f  p99.9 %.2f  max %.2f ms%n",
                pct(sorted, 0.50), pct(sorted, 0.95), pct(sorted, 0.99), pct(sorted, 0.999), sorted[frames - 1]);
        System.out.printf("[flythrough] frames over 16.7 ms: %d   over 33.3 ms: %d%n", over16, over33);
    }

    private static float pct(float[] sorted, double p) {
        return sorted[Math.min(sorted.length - 1, (int) (p * sorted.length))];
    }
}
