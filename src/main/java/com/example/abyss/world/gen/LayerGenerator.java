package com.example.abyss.world.gen;

import com.example.abyss.world.voxel.VoxelData;

/**
 * Builds the blocks of one or more layers. {@link ProceduralGenerator} gives each layer to one
 * generator ({@link ProceduralGenerator#generatorFor}) and asks it for the rows of a chunk, or of
 * a distant-terrain sample grid, that fall in its layers.
 * <p>
 * A generator is a pure function of the seed and the position: the same block comes out
 * whatever order chunks are asked for in, and near chunks and distant samples agree on large
 * shapes (distant terrain may leave out what is smaller than its voxels).
 * <p>
 * Layers meet at their boundaries ({@link Layer#getYEnd}): above it one generator owns the rows,
 * below it the next. Neither blends into the other, so each must leave the shaft at the
 * boundary where its neighbour expects it: {@link ShaftLight#radius} gives the shaft's radius at
 * any height, and a generator keeps to it within a few blocks at its top and bottom.
 * <p>
 * Not thread-safe: each worker thread has its own {@link ProceduralGenerator} and with it its
 * own generators, so they may keep scratch buffers.
 */
public interface LayerGenerator {

    /**
     * Writes every block of rows {@code fromRow} (inclusive) to {@code toRow} (exclusive) of the
     * 32³ chunk whose lowest corner is block {@code (baseX, baseY, baseZ)}.
     * <p>
     * A generator that {@link #writesWholeChunk} may write the other rows too; it runs before the
     * generators of those rows, which then overwrite them.
     */
    void generate(VoxelData data, int baseX, int baseY, int baseZ, int fromRow, int toRow);

    /**
     * Distant terrain: fills rows {@code fromRow} to {@code toRow} (exclusive) of an
     * {@code n}³ grid of coarse voxels {@code stride} blocks wide, x fastest, then z, then y.
     * Sample {@code r} along an axis is the voxel centred at {@code base + (r - 1) * stride +
     * stride / 2}: the grid starts one voxel before {@code base}.
     *
     * @return how many of the samples written are visible ({@code VoxelType.isVisible})
     */
    int sample(int baseX, int baseY, int baseZ, int stride, int n, int fromRow, int toRow, byte[] out);

    /** Whether {@link #generate} writes the whole chunk, whatever rows it is asked for. */
    default boolean writesWholeChunk() {
        return false;
    }

    /** World coordinate of sample {@code r} along an axis of a {@link #sample} grid. */
    static int sampleCoord(int base, int stride, int r) {
        return base + (r - 1) * stride + stride / 2;
    }
}
