package com.example.abyss.world.gen;

import com.example.abyss.world.gen.features.HangingGardensFeatureProcessor;
import com.example.abyss.world.voxel.VoxelType;

/**
 * Distant-terrain samples for {@link NoiseLayers}: one sample per coarse voxel, taken at the
 * voxel's centre, using the same density, type and large-feature rules as full chunks.
 * <p>
 * Small decorations (mushrooms, ruins, crystal recolouring) are skipped: they are smaller than
 * a coarse voxel. The density field with its shaft and the Hanging Gardens islands are kept.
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

    /** Most samples per axis: 32 coarse voxels plus one border sample on each side. */
    static final int N = 34;
    private static final int NODES = N / 2 + 1;

    private final DensityFunction density;
    private final VoxelTypeResolver types;
    private final GenConfigResolver resolver;
    private final HangingGardensFeatureProcessor gardens;

    private final float[] terrainNodes = new float[NODES * NODES * NODES];
    private final float[] dist = new float[N * N];
    private final float[] shaftNoise = new float[N * N];
    private final float[] boundary = new float[N * N];
    private final float[] jitter = new float[N * N];
    private final LayerGenConfig[] rowCfg = new LayerGenConfig[N];
    private final Layer[] rowLayer = new Layer[N];
    private final boolean[] rowNeedsDensity = new boolean[N];
    private float solidBias;
    /** Samples per axis in the current call, and terrain nodes per axis. */
    private int n = N;
    private int nodes = NODES;

    LodSampler(DensityFunction density, VoxelTypeResolver types, GenConfigResolver resolver,
               HangingGardensFeatureProcessor gardens) {
        this.density = density;
        this.types = types;
        this.resolver = resolver;
        this.gardens = gardens;
    }

    private static int sampleCoord(int base, int stride, int r) {
        return LayerGenerator.sampleCoord(base, stride, r);
    }

    /** {@link LayerGenerator#sample}: rows {@code fromRow} to {@code toRow} of a {@code count}³ grid. */
    int sample(int baseX, int baseY, int baseZ, int stride, int count, int fromRow, int toRow, byte[] out) {
        n = count;
        nodes = count / 2 + 1;
        solidBias = Math.min(MAX_SOLID_BIAS, SOLID_BIAS_PER_LEVEL * Integer.numberOfTrailingZeros(stride));
        for (int r = 0; r < n; r++) {
            int wy = sampleCoord(baseY, stride, r);
            Layer layer = Layer.forY(wy);
            rowLayer[r] = layer;
            rowCfg[r] = resolver.resolve(wy, layer);
            rowNeedsDensity[r] = r >= fromRow && r < toRow;
        }

        fillColumns(baseX, baseZ, stride);
        fillNodes(baseX, baseY, baseZ, stride);

        int solid = 0;
        for (int ry = fromRow; ry < toRow; ry++) {
            int wy = sampleCoord(baseY, stride, ry);
            LayerGenConfig cfg = rowCfg[ry];
            Layer layer = rowLayer[ry];
            boolean inGardens = layer == Layer.HANGING_GARDENS;
            int i = ry * n * n;
            for (int rz = 0; rz < n; rz++) {
                int wz = sampleCoord(baseZ, stride, rz);
                for (int rx = 0; rx < n; rx++, i++) {
                    int wx = sampleCoord(baseX, stride, rx);
                    int col = rz * n + rx;
                    float d = densityAt(rx, ry, rz, cfg, col);
                    VoxelType type = types.resolve(wy, d, cfg, layer, jitter[col]);
                    if (inGardens && type == VoxelType.AIR) {
                        VoxelType island = gardens.islandAt(wx, wy, wz);
                        if (island != null) {
                            type = island;
                        }
                    }
                    out[i] = type.id();
                    if (VoxelType.isVisible(type.id())) {
                        solid++;
                    }
                }
            }
        }
        return solid;
    }

    private void fillColumns(int baseX, int baseZ, int stride) {
        for (int rz = 0; rz < n; rz++) {
            int wz = sampleCoord(baseZ, stride, rz);
            for (int rx = 0; rx < n; rx++) {
                int wx = sampleCoord(baseX, stride, rx);
                int col = rz * n + rx;
                float d = (float) Math.sqrt((double) wx * wx + (double) wz * wz);
                dist[col] = d;
                shaftNoise[col] = density.shaftNoiseAt(wx, wz);
                float eb = DensityFunction.effectiveBoundary(density.boundaryNoiseAt(wx, wz));
                boundary[col] = DensityFunction.boundaryTerm(d, eb);
                jitter[col] = types.typeJitterAt(wx, wz);
            }
        }
    }

    /** Node k sits at sample position 2k, so samples interpolate between nodes r/2 and r/2+1. */
    private void fillNodes(int baseX, int baseY, int baseZ, int stride) {
        for (int ky = 0; ky < nodes; ky++) {
            int r = 2 * ky;
            boolean needed = rowNeeds(r - 1) || rowNeeds(r) || rowNeeds(r + 1);
            if (!needed) {
                continue;
            }
            int wy = sampleCoord(baseY, stride, r);
            LayerGenConfig cfg = resolver.resolve(wy, Layer.forY(wy));
            for (int kz = 0; kz < nodes; kz++) {
                int wz = sampleCoord(baseZ, stride, 2 * kz);
                for (int kx = 0; kx < nodes; kx++) {
                    int wx = sampleCoord(baseX, stride, 2 * kx);
                    int k = (ky * nodes + kz) * nodes + kx;
                    terrainNodes[k] = density.terrainAt(wx, wy, wz, cfg);
                }
            }
        }
    }

    private boolean rowNeeds(int r) {
        return r >= 0 && r < n && rowNeedsDensity[r];
    }

    private float densityAt(int rx, int ry, int rz, LayerGenConfig cfg, int col) {
        float terrain = interpolate(terrainNodes, rx, ry, rz);
        float shaft = DensityFunction.shaftTerm(dist[col], shaftNoise[col], cfg);
        return terrain + solidBias * (1f - shaft) - shaft + boundary[col];
    }

    private float interpolate(float[] grid, int rx, int ry, int rz) {
        int x0 = rx >> 1;
        int y0 = ry >> 1;
        int z0 = rz >> 1;
        float tx = (rx & 1) * 0.5f;
        float ty = (ry & 1) * 0.5f;
        float tz = (rz & 1) * 0.5f;
        int x1 = tx == 0f ? x0 : x0 + 1;
        int y1 = ty == 0f ? y0 : y0 + 1;
        int z1 = tz == 0f ? z0 : z0 + 1;
        float c000 = grid[(y0 * nodes + z0) * nodes + x0];
        float c100 = grid[(y0 * nodes + z0) * nodes + x1];
        float c010 = grid[(y1 * nodes + z0) * nodes + x0];
        float c110 = grid[(y1 * nodes + z0) * nodes + x1];
        float c001 = grid[(y0 * nodes + z1) * nodes + x0];
        float c101 = grid[(y0 * nodes + z1) * nodes + x1];
        float c011 = grid[(y1 * nodes + z1) * nodes + x0];
        float c111 = grid[(y1 * nodes + z1) * nodes + x1];
        float c00 = c000 + tx * (c100 - c000);
        float c10 = c010 + tx * (c110 - c010);
        float c01 = c001 + tx * (c101 - c001);
        float c11 = c011 + tx * (c111 - c011);
        float c0 = c00 + ty * (c10 - c00);
        float c1 = c01 + ty * (c11 - c01);
        return c0 + tz * (c1 - c0);
    }
}
