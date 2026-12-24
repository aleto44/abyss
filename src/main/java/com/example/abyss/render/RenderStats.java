package com.example.abyss.render;

/** Per-frame renderer counters for the debug overlay. */
public record RenderStats(
        int gpuChunks,
        long gpuBytes,
        int visitedChunks,
        int drawnChunks,
        int drawCalls,
        long drawnQuads,
        int pendingUploads,
        int uploadsThisFrame,
        boolean caveCulling,
        int lodGpuChunks,
        long lodGpuBytes,
        int lodDrawnChunks,
        int lodDrawCalls,
        long lodDrawnQuads,
        int lodPendingUploads,
        int shadowDrawCalls,
        long shadowQuads
) {
}
