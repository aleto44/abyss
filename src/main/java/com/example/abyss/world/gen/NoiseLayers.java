package com.example.abyss.world.gen;

import com.example.abyss.world.gen.features.DeepExtremesFeatureProcessor;
import com.example.abyss.world.gen.features.ForestFeatureProcessor;
import com.example.abyss.world.gen.features.HangingGardensFeatureProcessor;
import com.example.abyss.world.gen.features.MyceliumFeatureProcessor;
import com.example.abyss.world.gen.features.OceaniaFeatureProcessor;
import com.example.abyss.world.gen.features.SkyWallsFeatureProcessor;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.util.EnumMap;
import java.util.Map;

/**
 * The original generic generator, kept for the layers that don't have a generator of their
 * own yet: one density formula for all of them ({@link DensityFunction}: terrain noise, the
 * shaft, the outer boundary and caves), with each layer's numbers ({@link LayerGenConfig})
 * blended across its boundaries, materials by depth below the surface
 * ({@link VoxelTypeResolver}), then a per-layer pass of features ({@link LayerFeatureProcessor}).
 * <p>
 * It writes the whole chunk (the density pass covers every row), so it runs before the
 * other generators of a chunk it shares with them.
 */
final class NoiseLayers implements LayerGenerator {

    private static final int SIZE = VoxelData.SIZE;

    private final DensityFunction densityFunction;
    private final VoxelTypeResolver typeResolver;
    private final GenConfigResolver resolver;
    private final Map<Layer, LayerFeatureProcessor> featureProcessors = new EnumMap<>(Layer.class);
    private final ColumnNoiseCache columnNoiseCache = new ColumnNoiseCache();
    private final DensityLerpCache densityLerpCache = new DensityLerpCache();
    private final LodSampler lodSampler;

    NoiseLayers(long seed, GenConfigResolver resolver) {
        this.resolver = resolver;
        densityFunction = new DensityFunction(seed);
        typeResolver = new VoxelTypeResolver(seed);
        HangingGardensFeatureProcessor gardens = new HangingGardensFeatureProcessor(seed);
        // Forest Depths belongs to the island; its processor only touches the few rows below
        // the island's floor in chunks centred above it.
        featureProcessors.put(Layer.FOREST_DEPTHS, new ForestFeatureProcessor(seed));
        featureProcessors.put(Layer.HANGING_GARDENS, gardens);
        featureProcessors.put(Layer.SKY_WALLS, new SkyWallsFeatureProcessor(seed));
        featureProcessors.put(Layer.MYCELIUM, new MyceliumFeatureProcessor(seed));
        featureProcessors.put(Layer.OCEANIA, new OceaniaFeatureProcessor(seed));
        featureProcessors.put(Layer.DEEP_EXTREMES, new DeepExtremesFeatureProcessor(seed));
        lodSampler = new LodSampler(densityFunction, typeResolver, resolver, gardens);
    }

    @Override
    public boolean writesWholeChunk() {
        return true;
    }

    @Override
    public void generate(VoxelData data, int worldBaseX, int worldBaseY, int worldBaseZ, int fromRow, int toRow) {
        // The XZ column cache replaces shaft/boundary/sqrt per voxel with one 1024-entry sweep,
        // using the config at the chunk's centre (the shaft's diameter is constant in a layer).
        int centreY = worldBaseY + SIZE / 2;
        LayerGenConfig centreConfig = resolver.resolve(centreY, Layer.forY(centreY));
        densityFunction.populateColumnCache(worldBaseX, worldBaseZ, centreConfig, columnNoiseCache);
        typeResolver.populateTypeJitter(worldBaseX, worldBaseZ, columnNoiseCache);

        // Terrain and cave noise on a 9×9×9 grid, interpolated per voxel: 729 noise samples per
        // chunk instead of 32,768.
        densityFunction.populateLerpCache(worldBaseX, worldBaseY, worldBaseZ, resolver, densityLerpCache);

        for (int ly = 0; ly < SIZE; ly++) {
            int wy = worldBaseY + ly;
            Layer primaryLayer = Layer.forY(wy);
            LayerGenConfig cfg = resolver.resolve(wy, primaryLayer);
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

        LayerFeatureProcessor processor = featureProcessors.get(Layer.forY(centreY));
        if (processor != null) {
            processor.process(data, worldBaseX, worldBaseY, worldBaseZ, resolver);
        }
    }

    @Override
    public int sample(int baseX, int baseY, int baseZ, int stride, int n, int fromRow, int toRow, byte[] out) {
        return lodSampler.sample(baseX, baseY, baseZ, stride, n, fromRow, toRow, out);
    }
}
