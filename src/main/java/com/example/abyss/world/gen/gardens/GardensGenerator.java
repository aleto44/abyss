package com.example.abyss.world.gen.gardens;

import com.example.abyss.world.gen.LayerGenerator;
import com.example.abyss.world.gen.Strands;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.gen.island.Waterfalls;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

/**
 * The generator of the Hanging Gardens: the chamber ({@link GardensShape}) with the floating
 * islands in it ({@link Floaters}).
 * <ul>
 *   <li>Rock outside the chamber's wall, with vines hanging down its face.</li>
 *   <li>The dome's ceiling, the underside of the forest above, has vines and roots hanging from
 *       it, up to about 60 blocks long.</li>
 *   <li>The foot's slope faces up, so it has grass over dirt.</li>
 *   <li>Then the islands, into whatever is still open.</li>
 * </ul>
 * Chunks and distant terrain come from the same {@link #fill}, so they agree; distant terrain
 * leaves out vines and roots, and trees past 8-block voxels. Not thread-safe: one per worker.
 */
public final class GardensGenerator implements LayerGenerator {

    private static final int SIZE = VoxelData.SIZE;
    /** Hanging strands from the dome's ceiling: the longest, and the share of columns with one. */
    private static final int STRAND_MAX = 62;
    private static final float STRAND_SHARE = 0.3f;

    private final GardensShape shape;
    private final IslandShape island;
    private final Floaters floaters;
    private final int seed;
    private final long worldSeed;

    /** Per grid column: distance from the axis, unit direction, the island's pit radius there. */
    private final float[] colR = new float[34 * 34];
    private final float[] colDx = new float[34 * 34];
    private final float[] colDz = new float[34 * 34];
    private final float[] colPitR = new float[34 * 34];

    public GardensGenerator(long seed, IslandShape island) {
        this.island = island;
        this.shape = new GardensShape(seed, island);
        this.floaters = new Floaters(seed);
        this.seed = (int) (seed ^ 0x6A4D2L);
        this.worldSeed = seed;
    }

    public GardensShape shape() {
        return shape;
    }

    @Override
    public void generate(VoxelData data, int baseX, int baseY, int baseZ, int fromRow, int toRow) {
        byte[] blocks = data.getBlocks();
        fill(blocks, baseX, baseY, baseZ, 1, SIZE, fromRow, toRow);
        hangFromCeiling(blocks, baseX, baseY, baseZ, 1, SIZE, fromRow, toRow);
        floaters.stamp(blocks, baseX, baseY, baseZ, 1, SIZE, fromRow, toRow);
        Waterfalls.stamp(worldSeed, blocks, baseX, baseY, baseZ, fromRow, toRow);
    }

    @Override
    public int sample(int baseX, int baseY, int baseZ, int stride, int n, int fromRow, int toRow, byte[] out) {
        int ox = LayerGenerator.sampleCoord(baseX, stride, 0);
        int oy = LayerGenerator.sampleCoord(baseY, stride, 0);
        int oz = LayerGenerator.sampleCoord(baseZ, stride, 0);
        fill(out, ox, oy, oz, stride, n, fromRow, toRow);
        hangFromCeiling(out, ox, oy, oz, stride, n, fromRow, toRow);
        floaters.stamp(out, ox, oy, oz, stride, n, fromRow, toRow);
        int visible = 0;
        for (int i = fromRow * n * n; i < toRow * n * n; i++) {
            if (VoxelType.isVisible(out[i])) {
                visible++;
            }
        }
        return visible;
    }

    // ------------------------------------------------------------------ the chamber

    /**
     * The chamber without the islands, into rows {@code fromRow} to {@code toRow} of an
     * {@code n}³ grid whose sample (a, b, c) is the block at
     * {@code (ox + a * stride, oy + c * stride, oz + b * stride)}.
     */
    private void fill(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        for (int b = 0; b < n; b++) {
            for (int a = 0; a < n; a++) {
                float x = ox + a * stride;
                float z = oz + b * stride;
                int col = b * n + a;
                float r = (float) Math.sqrt(x * x + z * z);
                float inv = 1f / Math.max(r, 1f);
                colR[col] = r;
                colDx[col] = x * inv;
                colDz[col] = z * inv;
                colPitR[col] = island.pitRadius(colDx[col], colDz[col]);
            }
        }
        for (int c = fromRow; c < toRow; c++) {
            int y = oy + c * stride;
            float mean = GardensShape.meanRadius(y);
            boolean foot = y < GardensShape.FOOT_TOP + 60;
            for (int b = 0; b < n; b++) {
                int wz = oz + b * stride;
                for (int a = 0; a < n; a++) {
                    int wx = ox + a * stride;
                    int col = b * n + a;
                    out[(c * n + b) * n + a] = blockAt(col, wx, y, wz, mean, foot, stride).id();
                }
            }
        }
    }

    /** Margin around the mean radius outside which a block is surely open or surely rock. */
    private static final float SURE = GardensShape.BULGE + 22f + 40f;

    private VoxelType blockAt(int col, int x, int y, int z, float mean, boolean foot, int stride) {
        float r = colR[col];
        if (r < mean - SURE) {
            return VoxelType.AIR;
        }
        if (r > mean + SURE) {
            return VoxelType.STONE;
        }
        float into = depthInto(col, x, y, z);
        if (into < 0f) {
            return VoxelType.AIR;
        }
        if (foot && depthInto(col, x, y + stride, z) < 0f) {
            return VoxelType.GRASS;
        }
        if (foot && stride <= 2 && depthInto(col, x, y + 4, z) < 0f) {
            return VoxelType.DIRT;
        }
        if (into < Math.max(1.5f, stride) && shape.curtain(colDx[col], colDz[col], y)) {
            return VoxelType.VINE;
        }
        return VoxelType.STONE;
    }

    /** How far into the wall's rock the block at height y of a grid column is (negative: open). */
    private float depthInto(int col, int x, int y, int z) {
        float wallR = shape.wallRadius(y, colDx[col], colDz[col], colPitR[col]);
        return shape.wallDepth(x, y, z, colR[col], wallR);
    }

    // ------------------------------------------------------------------ the dome's ceiling

    /** Length of the strand hanging in a column under the dome's ceiling, 0 for none. */
    private int strand(int x, int z) {
        int h = Floaters.mix(Floaters.mix(seed, x), z);
        return Floaters.unit(h, 0) >= STRAND_SHARE ? 0
                : 4 + (int) (STRAND_MAX * Floaters.unit(h, 10) * Floaters.unit(h, 20));
    }

    /**
     * Vines and roots hanging from the dome's ceiling: in a share of the columns under it, a
     * strand from the lowest rock above down for its length, into open blocks only. The grid is
     * as for {@link #fill}.
     */
    private void hangFromCeiling(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        int top = oy + (toRow - 1) * stride;
        int bottom = oy + fromRow * stride;
        if (bottom > GardensShape.TOP || top < GardensShape.TOP - GardensShape.FLARE - STRAND_MAX) {
            return;
        }
        float inner = IslandShape.FUNNEL_RADIUS * 0.9f - 30f;
        float outer = GardensShape.WIDE_RADIUS + GardensShape.BULGE + 30f;
        for (int b = 0; b < n; b++) {
            for (int a = 0; a < n; a++) {
                int col = b * n + a;
                float r = colR[col];
                if (r < inner || r > outer) {
                    continue;
                }
                int x = ox + a * stride;
                int z = oz + b * stride;
                int length = Strands.longest(x, z, stride, this::strand);
                if (length == 0) {
                    continue;
                }
                VoxelType type = (Floaters.mix(Floaters.mix(seed, x), z) >>> 30) == 0 ? VoxelType.WOOD : VoxelType.VINE;
                int rockAt = Integer.MIN_VALUE;
                int from = oy + Math.floorDiv(Math.min(GardensShape.TOP + 40, top + length) - oy, stride) * stride;
                for (int y = from; y >= bottom; y -= stride) {
                    if (depthInto(col, x, y, z) >= 0f) {
                        rockAt = y;
                        continue;
                    }
                    if (rockAt - y > length) {
                        if (y <= top) {
                            break;
                        }
                        continue;
                    }
                    if (y <= top && rockAt != Integer.MIN_VALUE) {
                        int i = ((y - oy) / stride * n + b) * n + a;
                        if (out[i] == VoxelType.AIR.id()) {
                            out[i] = type.id();
                        }
                    }
                }
            }
        }
    }
}
