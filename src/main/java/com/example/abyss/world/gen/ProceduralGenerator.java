package com.example.abyss.world.gen;

import com.example.abyss.world.gen.boiler.BoilerGenerator;
import com.example.abyss.world.gen.cloud.CloudFloorGenerator;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.drain.DrainGenerator;
import com.example.abyss.world.gen.gardens.GardensGenerator;
import com.example.abyss.world.gen.island.IslandProcessor;
import com.example.abyss.world.gen.source.SourceGenerator;
import com.example.abyss.world.gen.splinters.SplintersGenerator;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.mesh.GreedyMesher;
import com.example.abyss.world.voxel.FineGrid;
import com.example.abyss.world.voxel.VoxelData;

/**
 * Turns a chunk position and a seed into blocks, and samples the world coarsely for distant
 * terrain.
 * <p>
 * Each {@link Layer} belongs to one {@link LayerGenerator} ({@link #generatorFor}). A chunk or
 * sample grid is split into runs of rows by the generator that owns their height, and each
 * generator fills its own rows. The island ({@link IslandProcessor}) owns the Surface, The Edge
 * and Forest Depths, everything above {@link IslandShape#FLOOR_Y}; below that each layer has a
 * generator of its own, except the Upside-Down Forest and Oceania, which share one
 * ({@link DomeGenerator}) since they are one chamber.
 * <p>
 * Not thread-safe: the streamers keep one per worker thread.
 */
public class ProceduralGenerator {

    private static final int SIZE = VoxelData.SIZE;

    /** Voxels per axis in {@link #sampleCoarser}. */
    public static final int COARSER_SIZE = 18;

    private static final Layer[] LAYERS = Layer.values();

    private final LayerGenerator[] byLayer = new LayerGenerator[LAYERS.length];

    /** Scratch: the generator of each row of the current chunk or sample grid. */
    private final LayerGenerator[] rowOwner = new LayerGenerator[34];

    public ProceduralGenerator(long seed) {
        IslandProcessor island = new IslandProcessor(seed);
        DomeGenerator dome = new DomeGenerator(seed);
        for (Layer layer : LAYERS) {
            byLayer[layer.ordinal()] = switch (layer) {
                case SURFACE, THE_EDGE, FOREST_DEPTHS -> island;
                case HANGING_GARDENS -> new GardensGenerator(seed, island.shape());
                case THE_THROAT -> new ThroatGenerator(seed);
                case CLOUD_FLOOR -> new CloudFloorGenerator(seed);
                case THE_SPLINTERS -> new SplintersGenerator(seed);
                case UPSIDE_DOWN_FOREST, OCEANIA -> dome;
                case THE_DRAIN -> new DrainGenerator(seed);
                case THE_BOILER -> new BoilerGenerator(seed);
                case THE_SOURCE -> new SourceGenerator(seed);
            };
        }
    }

    /** The generator that builds {@code layer}. */
    public LayerGenerator generatorFor(Layer layer) {
        return byLayer[layer.ordinal()];
    }

    private LayerGenerator ownerAt(int y) {
        return byLayer[Layer.forY(y).ordinal()];
    }

    /**
     * Samples a coarse region for distant terrain: 34³ block ids (x fastest, then z, then y)
     * for the 32³ coarse voxels of size {@code stride} starting at block
     * {@code (baseX, baseY, baseZ)}, plus a one-voxel border. Small decorations are skipped.
     *
     * @return the number of visible samples (not air or sea)
     */
    public int sampleCoarse(int baseX, int baseY, int baseZ, int stride, byte[] out) {
        return sample(baseX, baseY, baseZ, stride, 34, out);
    }

    /**
     * The same, with thin things made of smaller cubes (nets): where one runs, the voxel is
     * {@code FINE} and its 4×4×4 cubes, a quarter of the voxel each, go to {@code cubes}. Without
     * it such voxels are left as air.
     */
    public int sampleCoarse(int baseX, int baseY, int baseZ, int stride, byte[] out, FineGrid cubes) {
        cubes.begin(baseX, baseY, baseZ);
        try {
            return sample(baseX, baseY, baseZ, stride, 34, out);
        } finally {
            FineGrid.end();
        }
    }

    /**
     * The coarse voxels one level coarser than a chunk's own, just around it: 18³ voxels of
     * {@code 2 * stride} blocks (x fastest, then z, then y) starting one voxel below block
     * {@code (baseX, baseY, baseZ)}, where {@code stride} is the chunk's own voxel size (1 for a
     * normal chunk). For {@link com.example.abyss.world.mesh.GreedyMesher#setCoarser}.
     */
    public void sampleCoarser(int baseX, int baseY, int baseZ, int stride, byte[] out) {
        sample(baseX, baseY, baseZ, stride * 2, COARSER_SIZE, out);
    }

    /** Voxels {@link #sampleAround} goes past each side of a distant chunk: enough for its light ({@code Openness}), at least one. */
    public static int aroundMargin(int stride) {
        return stride > GreedyMesher.DARK_MAX_STRIDE ? 1 : (GreedyMesher.LIGHT_REACH + 2 * stride - 1) / (2 * stride);
    }

    /**
     * As {@link #sampleCoarser} for a distant chunk, but {@link #aroundMargin} voxels past each side:
     * {@code 16 + 2 * margin} voxels an axis.
     */
    public void sampleAround(int baseX, int baseY, int baseZ, int stride, byte[] out) {
        int margin = aroundMargin(stride);
        int back = (margin - 1) * 2 * stride;
        sample(baseX - back, baseY - back, baseZ - back, stride * 2, 16 + 2 * margin, out);
    }

    private int sample(int baseX, int baseY, int baseZ, int stride, int n, byte[] out) {
        for (int r = 0; r < n; r++) {
            rowOwner[r] = ownerAt(LayerGenerator.sampleCoord(baseY, stride, r));
        }
        int visible = 0;
        for (int from = 0; from < n; ) {
            LayerGenerator owner = rowOwner[from];
            int to = from + 1;
            while (to < n && rowOwner[to] == owner) {
                to++;
            }
            visible += owner.sample(baseX, baseY, baseZ, stride, n, from, to, out);
            from = to;
        }
        return visible;
    }

    /**
     * Generates the chunk at chunk coordinates (x, y, z) (block x = chunkX * 32).
     */
    public VoxelData generateChunk(int chunkX, int chunkY, int chunkZ) {
        VoxelData data = new VoxelData();
        generateInto(data, chunkX, chunkY, chunkZ);
        return data;
    }

    /**
     * Generates into a caller-owned buffer, overwriting every voxel. Workers keep one buffer
     * per thread so generation allocates nothing per chunk.
     */
    public void generateInto(VoxelData data, int chunkX, int chunkY, int chunkZ) {
        int baseX = chunkX * SIZE;
        int baseY = chunkY * SIZE;
        int baseZ = chunkZ * SIZE;
        for (int r = 0; r < SIZE; r++) {
            rowOwner[r] = ownerAt(baseY + r);
        }
        data.fine().begin(baseX, baseY, baseZ);
        try {
            generateRows(data, baseX, baseY, baseZ);
        } finally {
            FineGrid.end();
        }
    }

    private void generateRows(VoxelData data, int baseX, int baseY, int baseZ) {
        // A generator that writes the whole chunk goes first; the others then overwrite their rows.
        for (int pass = 0; pass < 2; pass++) {
            for (int from = 0; from < SIZE; ) {
                LayerGenerator owner = rowOwner[from];
                int to = from + 1;
                while (to < SIZE && rowOwner[to] == owner) {
                    to++;
                }
                if (owner.writesWholeChunk() == (pass == 0)) {
                    owner.generate(data, baseX, baseY, baseZ, from, to);
                }
                from = to;
            }
        }
    }

}
