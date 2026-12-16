package com.example.abyss.world.gen;

import com.example.abyss.world.gen.features.AbyssRimProcessor;
import com.example.abyss.world.gen.features.DeepExtremesFeatureProcessor;
import com.example.abyss.world.gen.features.EdgeFeatureProcessor;
import com.example.abyss.world.gen.features.ForestFeatureProcessor;
import com.example.abyss.world.gen.features.HangingGardensFeatureProcessor;
import com.example.abyss.world.gen.features.MyceliumFeatureProcessor;
import com.example.abyss.world.gen.features.OceaniaFeatureProcessor;
import com.example.abyss.world.gen.features.SkyWallsFeatureProcessor;
import com.example.abyss.world.gen.features.SurfaceFeatureProcessor;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Core procedural-generation engine for the Abyss world.
 * <p>
 * For every 32³ chunk requested, this class:
 * <ol>
 *   <li>Identifies the layer(s) that cover the chunk's Y-range</li>
 *   <li>Delegates per-voxel density evaluation and type assignment to
 *       {@link DensityFunction}</li>
 *   <li>Runs the per-layer {@link LayerFeatureProcessor} as a post-processing pass</li>
 * </ol>
 * The main shaft is integrated directly into the density function — there is
 * no separate carving pass.
 * </p>
 */
public class ProceduralGenerator {

    private static final int SIZE = VoxelData.SIZE;

    private final DensityFunction densityFunction;
    private final VoxelTypeResolver typeResolver;
    private final GenConfigResolver resolver;

    /** Per-layer feature processors, applied as a post-processing pass after voxel fill. */
    private final Map<Layer, LayerFeatureProcessor> featureProcessors = new EnumMap<>(Layer.class);

    /**
     * Cross-boundary processors, applied after all layer-specific processors.
     * Each entry declares its own operating bounds via {@link LayerTransitionFeatureProcessor#shouldProcess}
     * so only processors relevant to a given chunk do any work.
     */
    private final List<LayerTransitionFeatureProcessor> transitionProcessors = new ArrayList<>();

    /**
     * Reusable scratch cache for XZ-column noise values. Safe to reuse because
     * {@link ProceduralGenerator} instances are stored in a {@link ThreadLocal}
     * inside {@link com.example.abyss.world.ChunkManager} — never shared across threads.
     */
    private final ColumnNoiseCache columnNoiseCache = new ColumnNoiseCache();

    /**
     * Reusable scratch cache for trilinear-interpolated terrain and cave noise.
     * Populated once per chunk at 9×9×9 grid corners; all 32,768 voxels read from it
     * via lerp instead of calling GetNoise directly.
     */
    private final DensityLerpCache densityLerpCache = new DensityLerpCache();

    private final LodSampler lodSampler;


    public ProceduralGenerator(long seed) {
        this(seed, GenConfigResolver.DEFAULT);
    }

    public ProceduralGenerator(long seed, GenConfigResolver resolver) {
        this.resolver = resolver;
        densityFunction = new DensityFunction(seed);
        typeResolver    = new VoxelTypeResolver(seed);

        featureProcessors.put(Layer.SURFACE,        new SurfaceFeatureProcessor(seed));
        featureProcessors.put(Layer.THE_EDGE,        new EdgeFeatureProcessor(seed));
        featureProcessors.put(Layer.FOREST_DEPTHS,   new ForestFeatureProcessor(seed));
        featureProcessors.put(Layer.HANGING_GARDENS, new HangingGardensFeatureProcessor(seed));
        featureProcessors.put(Layer.SKY_WALLS,       new SkyWallsFeatureProcessor(seed));
        featureProcessors.put(Layer.MYCELIUM,        new MyceliumFeatureProcessor(seed));
        featureProcessors.put(Layer.OCEANIA,         new OceaniaFeatureProcessor(seed));
        featureProcessors.put(Layer.DEEP_EXTREMES,   new DeepExtremesFeatureProcessor(seed));

        AbyssRimProcessor rim = new AbyssRimProcessor(seed);
        transitionProcessors.add(rim);

        lodSampler = new LodSampler(densityFunction, typeResolver, resolver,
                (SurfaceFeatureProcessor) featureProcessors.get(Layer.SURFACE),
                (EdgeFeatureProcessor) featureProcessors.get(Layer.THE_EDGE),
                (HangingGardensFeatureProcessor) featureProcessors.get(Layer.HANGING_GARDENS),
                rim);
    }

    /** Samples per axis written by {@link #sampleCoarse}: 32 coarse voxels plus a border on each side. */
    public static final int COARSE_SAMPLES = LodSampler.N;

    /**
     * Samples a coarse region for distant terrain: 34³ block ids (x fastest, then z, then y)
     * for the 32³ coarse voxels of size {@code stride} starting at block
     * {@code (baseX, baseY, baseZ)}, plus a one-voxel border. Small decorations are skipped.
     *
     * @return the number of non-air samples
     */
    public int sampleCoarse(int baseX, int baseY, int baseZ, int stride, byte[] out) {
        return lodSampler.sample(baseX, baseY, baseZ, stride, out);
    }

    /**
     * Generate voxel data for a single chunk using the baked {@link Layer} configs.
     *
     * @param chunkX chunk coordinate (world x = chunkX * 32)
     * @param chunkY chunk coordinate (world y = chunkY * 32)
     * @param chunkZ chunk coordinate (world z = chunkZ * 32)
     * @return fully populated {@link VoxelData}
     */
    public VoxelData generateChunk(int chunkX, int chunkY, int chunkZ) {
        return generateChunk(chunkX, chunkY, chunkZ, resolver);
    }

    /**
     * @param chunkX   chunk coordinate (world x = chunkX * 32)
     * @param chunkY   chunk coordinate (world y = chunkY * 32)
     * @param chunkZ   chunk coordinate (world z = chunkZ * 32)
     * @param resolver supplies the {@link LayerGenConfig} for each Y-slice
     * @return fully populated {@link VoxelData}
     */
    public VoxelData generateChunk(int chunkX, int chunkY, int chunkZ, GenConfigResolver resolver) {
        VoxelData data = new VoxelData();
        generateInto(data, chunkX, chunkY, chunkZ, resolver);
        return data;
    }

    /**
     * Generates into a caller-owned buffer, overwriting every voxel. Workers keep one buffer
     * per thread so generation allocates nothing per chunk.
     */
    public void generateInto(VoxelData data, int chunkX, int chunkY, int chunkZ) {
        generateInto(data, chunkX, chunkY, chunkZ, resolver);
    }

    private void generateInto(VoxelData data, int chunkX, int chunkY, int chunkZ, GenConfigResolver resolver) {
        int worldBaseX = chunkX * SIZE;
        int worldBaseY = chunkY * SIZE;
        int worldBaseZ = chunkZ * SIZE;

        // Populate the XZ column cache — replaces shaft/boundary/sqrt per voxel with a
        // single 1024-entry sweep. Uses centre-Y config (shaftDiameter is layer-constant).
        int centreY = worldBaseY + SIZE / 2;
        LayerGenConfig centreConfig = resolver.resolve(centreY, Layer.forY(centreY));
        densityFunction.populateColumnCache(worldBaseX, worldBaseZ, centreConfig, columnNoiseCache);
        typeResolver.populateTypeJitter(worldBaseX, worldBaseZ, columnNoiseCache);

        // Populate the lerp cache — samples terrain+cave noise on a 9×9×9 coarse grid.
        // The inner voxel loop reads from this via trilinear interpolation instead of
        // calling GetNoise, cutting terrain+cave evaluations from 32,768 to 729 per chunk.
        densityFunction.populateLerpCache(worldBaseX, worldBaseY, worldBaseZ,
                resolver, densityLerpCache);

        // Step 1–3: fill each voxel with density and type
        for (int ly = 0; ly < SIZE; ly++) {
            int wy = worldBaseY + ly;

            // Step 1: resolve layer gen config once per Y-slice (config only depends on Y)
            Layer primaryLayer = Layer.forY(wy);
            LayerGenConfig cfg = resolver.resolve(wy, primaryLayer);

            // Step 3: evaluate density and assign voxel type using both caches
            for (int lz = 0; lz < SIZE; lz++) {
                for (int lx = 0; lx < SIZE; lx++) {
                    float density = densityFunction.evaluateCached(
                            columnNoiseCache, densityLerpCache, lx, ly, lz);
                    data.setDensity(lx, ly, lz, density);

                    VoxelType type = typeResolver.resolveCached(wy, density, cfg,
                            primaryLayer, columnNoiseCache, lx, lz);
                    data.setType(lx, ly, lz, type);
                }
            }
        }

        // Step 4: apply layer-specific features (post-processing pass)
        Layer chunkCenterLayer = Layer.forY(worldBaseY + SIZE / 2);
        LayerFeatureProcessor processor = featureProcessors.get(chunkCenterLayer);
        if (processor != null) {
            processor.process(data, worldBaseX, worldBaseY, worldBaseZ, resolver);
        }

        // Step 5: apply cross-boundary transition processors that declare they have work
        // to do for this chunk — each processor gates itself via shouldProcess.
        for (LayerTransitionFeatureProcessor transitionProcessor : transitionProcessors) {
            boolean shouldRun = transitionProcessor.shouldProcess(worldBaseX, worldBaseY, worldBaseZ, resolver);
            if (shouldRun) {
                transitionProcessor.process(data, worldBaseX, worldBaseY, worldBaseZ, resolver);
            }
        }
    }

    // ---------------------------------------------------------------
    // Heightmap fast path — avoids full chunk generation
    // ---------------------------------------------------------------

    /**
     * Result of a single-column heightmap scan produced by {@link #scanHeightmapColumn}.
     *
     * @param maxSolidY   highest world Y that is solid, or {@link Integer#MIN_VALUE} if none
     * @param minSolidY   lowest world Y that is solid, or {@link Integer#MAX_VALUE} if none
     * @param densityScore fraction of sampled voxels that are solid [0..1]
     */
    public record HeightmapColumnResult(int maxSolidY, int minSolidY, float densityScore) {}

    /**
     * Scans a single world XZ column from {@code wyMax} down to {@code wyMin} at
     * {@code yStep} intervals, evaluating density directly without generating full chunks.
     * Use this instead of {@link #generateChunk} when only heightmap data is needed —
     * O(H/yStep) noise evaluations vs O(32³ × bandUnits) for the chunk path.
     *
     * @param wx     world X of the column
     * @param wz     world Z of the column
     * @param wyMin  inclusive lower bound (world Y)
     * @param wyMax  inclusive upper bound (world Y)
     * @param yStep  vertical stride between samples (1 = exact, 2–4 = coarse)
     */
    public HeightmapColumnResult scanHeightmapColumn(int wx, int wz, int wyMin, int wyMax, int yStep) {
        int centreY         = (wyMin + wyMax) / 2;
        Layer centreLayer   = Layer.forY(centreY);
        LayerGenConfig centreConfig = resolver.resolve(centreY, centreLayer);

        // Build a per-layer evaluator map so bands that span a layer boundary (e.g. the band
        // straddling the SURFACE/THE_EDGE seam at y=0) use the correct ColumnVoxelEvaluator
        // for every Y sample rather than locking to the band-centre layer.  Without this,
        // SurfaceFeatureProcessor is skipped for any sample in a boundary band whose centre
        // resolves to THE_EDGE, leaving the surface hill invisible in the distant terrain.
        Map<Layer, ColumnVoxelEvaluator>              layerEvaluators = new EnumMap<>(Layer.class);
        Map<Layer, ColumnVoxelEvaluator.ColumnContext> layerCtxs       = new EnumMap<>(Layer.class);
        for (Map.Entry<Layer, LayerFeatureProcessor> entry : featureProcessors.entrySet()) {
            if (entry.getValue() instanceof ColumnVoxelEvaluator eval) {
                layerEvaluators.put(entry.getKey(), eval);
                layerCtxs.put(entry.getKey(), eval.prepareColumn(wx, wz, resolver));
            }
        }

        // Collect transition processors that support column evaluation.
        // They run after the feature processor in generateChunk (step 5), so they are
        // checked last here and can override the feature-processor result — matching the
        // full-chunk generation ordering.
        ColumnVoxelEvaluator[]          transEvals = new ColumnVoxelEvaluator[transitionProcessors.size()];
        ColumnVoxelEvaluator.ColumnContext[] transCtxs = new ColumnVoxelEvaluator.ColumnContext[transitionProcessors.size()];
        int transCount = 0;
        for (LayerTransitionFeatureProcessor tp : transitionProcessors) {
            if (tp instanceof ColumnVoxelEvaluator eval) {
                transEvals[transCount]  = eval;
                transCtxs[transCount]   = eval.prepareColumn(wx, wz, resolver);
                transCount++;
            }
        }

        // XZ-only noise terms (shaft, boundary) — computed once regardless of evaluation path.
        DensityFunction.ColumnTerms colTerms = densityFunction.computeColumnTerms(wx, wz, centreConfig);

        int   foundMaxY    = Integer.MIN_VALUE;
        int   foundMinY    = Integer.MAX_VALUE;
        int   totalSamples = 0;
        int   solidSamples = 0;

        for (int wy = wyMax; wy >= wyMin; wy -= yStep) {
            Layer layer        = Layer.forY(wy);
            LayerGenConfig cfg = resolver.resolve(wy, layer);

            // Ask the per-Y-layer evaluator first. null → fall through to density.
            ColumnVoxelEvaluator evaluator = layerEvaluators.get(layer);
            ColumnVoxelEvaluator.ColumnContext colCtx = layerCtxs.get(layer);
            VoxelType type = (evaluator != null) ? evaluator.evaluateVoxelType(wx, wy, wz, colCtx) : null;

            if (type == null) {
                // Density fallback: accurate for all layers without a ColumnVoxelEvaluator.
                float density = densityFunction.evaluateDirect(wx, wy, wz, cfg, colTerms);
                type = density > 0f ? VoxelType.STONE : VoxelType.AIR;
            }

            // Let transition processor evaluators override (mirrors generateChunk step 5).
            for (int ti = 0; ti < transCount; ti++) {
                VoxelType override = transEvals[ti].evaluateVoxelType(wx, wy, wz, transCtxs[ti]);
                if (override != null) {
                    type = override;
                    break;
                }
            }

            boolean isSolid = type.isSolid();
            totalSamples++;
            if (isSolid) {
                solidSamples++;
                if (wy > foundMaxY) { foundMaxY = wy; }
                if (wy < foundMinY) { foundMinY = wy; }
            }
        }

        float score = totalSamples > 0 ? (float) solidSamples / totalSamples : 0f;
        return new HeightmapColumnResult(foundMaxY, foundMinY, score);
    }

    // ---------------------------------------------------------------
    // Package-private accessors used by tests
    // ---------------------------------------------------------------

    static int getOceaniaWaterlineY() {
        return VoxelTypeResolver.OCEANIA_WATERLINE_Y;
    }

    static float getAbyssBoundaryRadius() {
        return DensityFunction.ABYSS_BOUNDARY_RADIUS;
    }
}
