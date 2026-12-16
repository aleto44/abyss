package com.example.abyss.world.gen;

import com.example.abyss.world.gen.features.AbyssRimProcessor;
import com.example.abyss.world.gen.features.EdgeFeatureProcessor;
import com.example.abyss.world.gen.features.HangingGardensFeatureProcessor;
import com.example.abyss.world.gen.features.SurfaceFeatureProcessor;
import com.example.abyss.world.voxel.VoxelType;

/**
 * Samples the world at a coarse stride for distant terrain: one sample per coarse voxel,
 * taken at the voxel's centre, using the same density, type and large-feature rules as full
 * chunk generation.
 * <p>
 * Small decorations (trees, mushrooms, ruins, ledges, crystal recolouring) are skipped: they
 * are smaller than a coarse voxel. Shapes that matter at a distance are kept: the density
 * field with its shaft, the surface mountain ring, the Edge cliff, the rim trim and the
 * Hanging Gardens islands.
 * <p>
 * Caves are left out, and outside the shaft the terrain is biased towards solid by
 * {@link #SOLID_BIAS_PER_LEVEL} per level (at most {@link #MAX_SOLID_BIAS}), which closes
 * pockets smaller than a coarse voxel.
 * Seen from a distance the deep layers are a sponge of small caves: point-sampled, they turn
 * into speckle with tens of thousands of faces per chunk, none of which can be seen from
 * outside. Large open spaces (the shaft, wide caverns, open layers) stay open: an open area
 * meant to be seen from afar needs density well below {@code -MAX_SOLID_BIAS}.
 * <p>
 * Terrain and cave noise are evaluated on a grid at every second sample and interpolated, as
 * {@link DensityLerpCache} does for full chunks. Not thread-safe: one per worker.
 */
final class LodSampler {

    /** Density added outside the shaft per level (stride doubling), closing small pockets. */
    static final float SOLID_BIAS_PER_LEVEL = 0.25f;
    static final float MAX_SOLID_BIAS = 0.5f;

    /** Samples per axis: 32 coarse voxels plus one border sample on each side. */
    static final int N = 34;
    private static final int NODES = N / 2 + 1;

    private final DensityFunction density;
    private final VoxelTypeResolver types;
    private final GenConfigResolver resolver;
    private final SurfaceFeatureProcessor surface;
    private final EdgeFeatureProcessor edge;
    private final HangingGardensFeatureProcessor gardens;
    private final AbyssRimProcessor rim;

    private final float[] terrainNodes = new float[NODES * NODES * NODES];
    private final float[] dist = new float[N * N];
    private final float[] shaftNoise = new float[N * N];
    private final float[] effBoundary = new float[N * N];
    private final float[] boundary = new float[N * N];
    private final float[] jitter = new float[N * N];
    private final ColumnVoxelEvaluator.ColumnContext[] surfaceCtx = new ColumnVoxelEvaluator.ColumnContext[N * N];
    private final ColumnVoxelEvaluator.ColumnContext[] edgeCtx = new ColumnVoxelEvaluator.ColumnContext[N * N];
    private final ColumnVoxelEvaluator.ColumnContext[] rimCtx = new ColumnVoxelEvaluator.ColumnContext[N * N];
    private final LayerGenConfig[] rowCfg = new LayerGenConfig[N];
    private final Layer[] rowLayer = new Layer[N];
    private final boolean[] rowNeedsDensity = new boolean[N];
    private float solidBias;

    LodSampler(DensityFunction density, VoxelTypeResolver types, GenConfigResolver resolver,
               SurfaceFeatureProcessor surface, EdgeFeatureProcessor edge,
               HangingGardensFeatureProcessor gardens, AbyssRimProcessor rim) {
        this.density = density;
        this.types = types;
        this.resolver = resolver;
        this.surface = surface;
        this.edge = edge;
        this.gardens = gardens;
        this.rim = rim;
    }

    /** World coordinate of sample {@code r} (0..33) along an axis. */
    private static int sampleCoord(int base, int stride, int r) {
        return base + (r - 1) * stride + stride / 2;
    }

    /**
     * Fills {@code out} (34³ block ids, x fastest, then z, then y) with the coarse voxels of
     * the region starting at block {@code (baseX, baseY, baseZ)}, one voxel per
     * {@code stride} blocks, plus a one-voxel border.
     *
     * @return the number of non-air samples
     */
    int sample(int baseX, int baseY, int baseZ, int stride, byte[] out) {
        int surfaceFloor = Layer.SURFACE.getYEnd();
        int edgeTop = Layer.THE_EDGE.getYStart();
        int edgeBottom = Layer.THE_EDGE.getYEnd();
        int rimBottom = Layer.SURFACE.getYEnd();
        int rimTop = rimBottom + AbyssRimProcessor.TRIM_DEPTH;

        solidBias = Math.min(MAX_SOLID_BIAS, SOLID_BIAS_PER_LEVEL * Integer.numberOfTrailingZeros(stride));
        int minY = sampleCoord(baseY, stride, 0);
        int maxY = sampleCoord(baseY, stride, N - 1);
        boolean hasSurface = maxY >= surfaceFloor;
        boolean hasEdge = maxY > edgeBottom && minY <= edgeTop;
        boolean hasRim = maxY >= rimBottom && minY <= rimTop;

        boolean anyDensity = false;
        for (int r = 0; r < N; r++) {
            int wy = sampleCoord(baseY, stride, r);
            Layer layer = Layer.forY(wy);
            rowLayer[r] = layer;
            rowCfg[r] = resolver.resolve(wy, layer);
            // The surface and Edge feature passes decide every voxel in their layers.
            boolean overridden = wy >= surfaceFloor || (wy <= edgeTop && wy > edgeBottom);
            rowNeedsDensity[r] = !overridden;
            anyDensity |= !overridden;
        }

        fillColumns(baseX, baseZ, stride, hasSurface, hasEdge, hasRim);
        if (anyDensity) {
            fillNodes(baseX, baseY, baseZ, stride);
        }

        int solid = 0;
        int i = 0;
        for (int ry = 0; ry < N; ry++) {
            int wy = sampleCoord(baseY, stride, ry);
            LayerGenConfig cfg = rowCfg[ry];
            Layer layer = rowLayer[ry];
            boolean inSurface = wy >= surfaceFloor;
            boolean inEdge = wy <= edgeTop && wy > edgeBottom;
            boolean inRim = wy >= rimBottom && wy <= rimTop;
            boolean inGardens = layer == Layer.HANGING_GARDENS;
            for (int rz = 0; rz < N; rz++) {
                int wz = sampleCoord(baseZ, stride, rz);
                for (int rx = 0; rx < N; rx++, i++) {
                    int wx = sampleCoord(baseX, stride, rx);
                    int col = rz * N + rx;
                    VoxelType type;
                    if (inSurface) {
                        type = surface.evaluateVoxelType(wx, wy, wz, surfaceCtx[col]);
                    } else if (inEdge) {
                        type = edge.evaluateVoxelType(wx, wy, wz, edgeCtx[col]);
                    } else {
                        float d = densityAt(rx, ry, rz, cfg, col);
                        type = types.resolve(wy, d, cfg, layer, jitter[col], dist[col], effBoundary[col]);
                    }
                    if (inGardens && type == VoxelType.AIR) {
                        VoxelType island = gardens.islandAt(wx, wy, wz);
                        if (island != null) {
                            type = island;
                        }
                    }
                    if (inRim) {
                        VoxelType trimmed = rim.evaluateVoxelType(wx, wy, wz, rimCtx[col]);
                        if (trimmed != null) {
                            type = trimmed;
                        }
                    }
                    if (type == null) {
                        type = VoxelType.AIR;
                    }
                    out[i] = type.id();
                    if (type != VoxelType.AIR) {
                        solid++;
                    }
                }
            }
        }
        return solid;
    }

    private void fillColumns(int baseX, int baseZ, int stride, boolean hasSurface, boolean hasEdge, boolean hasRim) {
        for (int rz = 0; rz < N; rz++) {
            int wz = sampleCoord(baseZ, stride, rz);
            for (int rx = 0; rx < N; rx++) {
                int wx = sampleCoord(baseX, stride, rx);
                int col = rz * N + rx;
                float d = (float) Math.sqrt((double) wx * wx + (double) wz * wz);
                dist[col] = d;
                shaftNoise[col] = density.shaftNoiseAt(wx, wz);
                float eb = DensityFunction.effectiveBoundary(density.boundaryNoiseAt(wx, wz));
                effBoundary[col] = eb;
                boundary[col] = DensityFunction.boundaryTerm(d, eb);
                jitter[col] = types.typeJitterAt(wx, wz);
                surfaceCtx[col] = hasSurface ? surface.prepareColumn(wx, wz, resolver) : null;
                edgeCtx[col] = hasEdge ? edge.prepareColumn(wx, wz, resolver) : null;
                rimCtx[col] = hasRim ? rim.prepareColumn(wx, wz, resolver) : null;
            }
        }
    }

    /** Node k sits at sample position 2k, so samples interpolate between nodes r/2 and r/2+1. */
    private void fillNodes(int baseX, int baseY, int baseZ, int stride) {
        for (int ky = 0; ky < NODES; ky++) {
            int r = 2 * ky;
            boolean needed = rowNeeds(r - 1) || rowNeeds(r) || rowNeeds(r + 1);
            if (!needed) {
                continue;
            }
            int wy = sampleCoord(baseY, stride, r);
            LayerGenConfig cfg = resolver.resolve(wy, Layer.forY(wy));
            for (int kz = 0; kz < NODES; kz++) {
                int wz = sampleCoord(baseZ, stride, 2 * kz);
                for (int kx = 0; kx < NODES; kx++) {
                    int wx = sampleCoord(baseX, stride, 2 * kx);
                    int n = (ky * NODES + kz) * NODES + kx;
                    terrainNodes[n] = density.terrainAt(wx, wy, wz, cfg);
                }
            }
        }
    }

    private boolean rowNeeds(int r) {
        return r >= 0 && r < N && rowNeedsDensity[r];
    }

    private float densityAt(int rx, int ry, int rz, LayerGenConfig cfg, int col) {
        float terrain = interpolate(terrainNodes, rx, ry, rz);
        float shaft = DensityFunction.shaftTerm(dist[col], shaftNoise[col], cfg);
        return terrain + solidBias * (1f - shaft) - shaft + boundary[col];
    }

    private static float interpolate(float[] nodes, int rx, int ry, int rz) {
        int x0 = rx >> 1;
        int y0 = ry >> 1;
        int z0 = rz >> 1;
        float tx = (rx & 1) * 0.5f;
        float ty = (ry & 1) * 0.5f;
        float tz = (rz & 1) * 0.5f;
        int x1 = tx == 0f ? x0 : x0 + 1;
        int y1 = ty == 0f ? y0 : y0 + 1;
        int z1 = tz == 0f ? z0 : z0 + 1;
        float c000 = nodes[(y0 * NODES + z0) * NODES + x0];
        float c100 = nodes[(y0 * NODES + z0) * NODES + x1];
        float c010 = nodes[(y1 * NODES + z0) * NODES + x0];
        float c110 = nodes[(y1 * NODES + z0) * NODES + x1];
        float c001 = nodes[(y0 * NODES + z1) * NODES + x0];
        float c101 = nodes[(y0 * NODES + z1) * NODES + x1];
        float c011 = nodes[(y1 * NODES + z1) * NODES + x0];
        float c111 = nodes[(y1 * NODES + z1) * NODES + x1];
        float c00 = c000 + tx * (c100 - c000);
        float c10 = c010 + tx * (c110 - c010);
        float c01 = c001 + tx * (c101 - c001);
        float c11 = c011 + tx * (c111 - c011);
        float c0 = c00 + ty * (c10 - c00);
        float c1 = c01 + ty * (c11 - c01);
        return c0 + tz * (c1 - c0);
    }
}
