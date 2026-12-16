package com.example.abyss.engine.profile;

import static org.lwjgl.opengl.GL33.*;

/**
 * Measures GPU time between {@link #begin()} and {@link #end()} with timestamp queries.
 * Results are read a few frames later so the CPU never waits on the GPU.
 */
public final class GpuTimer {

    private static final int RING = 4;

    private final int[] startQueries = new int[RING];
    private final int[] endQueries = new int[RING];
    private final boolean[] issued = new boolean[RING];
    private int index;
    private double averageMs;

    public GpuTimer() {
        glGenQueries(startQueries);
        glGenQueries(endQueries);
    }

    public void begin() {
        collect(index);
        glQueryCounter(startQueries[index], GL_TIMESTAMP);
    }

    public void end() {
        glQueryCounter(endQueries[index], GL_TIMESTAMP);
        issued[index] = true;
        index = (index + 1) % RING;
    }

    private void collect(int slot) {
        if (!issued[slot]) {
            return;
        }
        boolean ready = glGetQueryObjecti(endQueries[slot], GL_QUERY_RESULT_AVAILABLE) == GL_TRUE;
        if (!ready) {
            return;
        }
        long start = glGetQueryObjecti64(startQueries[slot], GL_QUERY_RESULT);
        long end = glGetQueryObjecti64(endQueries[slot], GL_QUERY_RESULT);
        double ms = (end - start) / 1e6;
        averageMs = averageMs * 0.9 + ms * 0.1;
        issued[slot] = false;
    }

    public double averageMs() {
        return averageMs;
    }

    public void dispose() {
        glDeleteQueries(startQueries);
        glDeleteQueries(endQueries);
    }
}
