package com.example.abyss.engine.profile;

import java.util.ArrayList;
import java.util.List;

/**
 * Named CPU timing scopes plus a frame-time history. Each scope keeps a smoothed average
 * and the worst time over the last second, which is what shows up as a hitch.
 */
public final class FrameProfiler {

    public static final int HISTORY = 240;

    /** One timed section of the frame. */
    public static final class Scope {
        private final String name;
        private long startNanos;
        private double averageMs;
        private double windowMaxMs;
        private double shownMaxMs;

        private Scope(String name) {
            this.name = name;
        }

        public void begin() {
            startNanos = System.nanoTime();
        }

        public void end() {
            double ms = (System.nanoTime() - startNanos) / 1e6;
            averageMs = averageMs * 0.95 + ms * 0.05;
            windowMaxMs = Math.max(windowMaxMs, ms);
        }

        public String name() {
            return name;
        }

        public double averageMs() {
            return averageMs;
        }

        public double maxMs() {
            return shownMaxMs;
        }
    }

    private final List<Scope> scopes = new ArrayList<>();
    private final float[] frameMs = new float[HISTORY];
    private int frameIndex;
    private long lastFrameNanos;
    private long windowStartNanos;
    private double frameAverageMs;
    private float frameWindowMax;
    private float frameShownMax;
    private int framesInWindow;
    private int fps;

    public Scope scope(String name) {
        Scope scope = new Scope(name);
        scopes.add(scope);
        return scope;
    }

    public List<Scope> scopes() {
        return scopes;
    }

    /** Call once at the start of each frame. */
    public void beginFrame() {
        long now = System.nanoTime();
        if (lastFrameNanos != 0) {
            float ms = (now - lastFrameNanos) / 1e6f;
            frameMs[frameIndex] = ms;
            frameIndex = (frameIndex + 1) % HISTORY;
            frameAverageMs = frameAverageMs * 0.95 + ms * 0.05;
            frameWindowMax = Math.max(frameWindowMax, ms);
        }
        lastFrameNanos = now;
        framesInWindow++;
        boolean windowDone = now - windowStartNanos >= 1_000_000_000L;
        if (windowDone) {
            fps = framesInWindow;
            framesInWindow = 0;
            windowStartNanos = now;
            frameShownMax = frameWindowMax;
            frameWindowMax = 0;
            for (Scope scope : scopes) {
                scope.shownMaxMs = scope.windowMaxMs;
                scope.windowMaxMs = 0;
            }
        }
    }

    public int fps() {
        return fps;
    }

    public double frameAverageMs() {
        return frameAverageMs;
    }

    public float frameMaxMs() {
        return frameShownMax;
    }

    /** Frame times, oldest first. */
    public float frameMsAt(int ageFromOldest) {
        return frameMs[(frameIndex + ageFromOldest) % HISTORY];
    }
}
