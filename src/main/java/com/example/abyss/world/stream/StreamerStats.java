package com.example.abyss.world.stream;

/** Snapshot of streaming state for the debug overlay. */
public record StreamerStats(
        int wantedChunks,
        int loadedChunks,
        int genInFlight,
        int meshInFlight,
        int meshBacklog,
        int meshedChunks,
        long chunkBytes,
        double avgGenMs,
        double avgMeshMs,
        long totalGenerated,
        long totalMeshed
) {
}
