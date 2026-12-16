package com.example.abyss.world.lod;

/**
 * Snapshot of distant-terrain streaming for the debug overlay. Arrays are indexed by level
 * (index 0 unused).
 *
 * @param queued wanted chunks not yet submitted
 */
public record LodStats(
        boolean enabled,
        int[] loaded,
        int[] built,
        int[] withGeometry,
        int inFlight,
        int queued,
        double avgBuildMs,
        long totalBuilt
) {
}
