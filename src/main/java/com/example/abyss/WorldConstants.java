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
     * Background worker threads for generation and meshing: a quarter of the processor's threads,
     * 2 to 4. Terrain loads somewhat later than with more, but loading never takes over the machine.
     */
    public static final int WORKER_THREADS =
            Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() / 4));

    /** How long a day is, from one midnight to the next, in seconds of play: 40 minutes. A third of it is night ({@code world/air/Day}). */
    public static final double DAY_SECONDS = 40 * 60;

    /** How bright the darkest night is, under a new moon, and the brightest, under a full one: of the light of day. 0 for pitch black. */
    public static final float NEW_MOON_LIGHT = 0.062f;
    public static final float FULL_MOON_LIGHT = 0.30f;

    private WorldConstants() {
    }
}
