package com.example.abyss;

/**
 * Engine-wide constants. Distances are in chunks (1 chunk = 32 blocks) unless noted.
 */
public final class WorldConstants {

    /** Side length of a chunk in blocks. Chunk code assumes 32 (5-bit local coordinates). */
    public static final int CHUNK_SIZE = 32;

    /** Default horizontal render distance. Adjustable at runtime with [ and ]. */
    public static final int DEFAULT_RENDER_RADIUS_H = 10;

    /** Default vertical render distance. */
    public static final int DEFAULT_RENDER_RADIUS_V = 6;

    public static final int MIN_RENDER_RADIUS = 3;
    public static final int MAX_RENDER_RADIUS = 24;

    /**
     * Background worker threads for generation and meshing. Leaves cores for the render
     * thread, the GL driver thread and the OS.
     */
    public static final int WORKER_THREADS =
            Math.max(2, Math.min(10, Runtime.getRuntime().availableProcessors() - 3));

    private WorldConstants() {
    }
}
