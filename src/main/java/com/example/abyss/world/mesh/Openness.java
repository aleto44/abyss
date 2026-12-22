package com.example.abyss.world.mesh;

import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Arrays;

/**
 * How open the space around an air block is: the share of {@value #DIRECTIONS} rays, spread
 * evenly over all directions, that travel {@value #REACH} blocks without hitting an opaque
 * block. It stands in for how much light reaches a spot: out in the open about half the rays
 * get away (the other half hit the ground or the wall the spot sits on), at a cave's mouth
 * fewer, deeper in fewer still, and in a closed pocket none, wherever the pocket is.
 * <p>
 * Reads the chunk and its 26 neighbours ({@link #reset}), so the rays from any block of the
 * chunk or its one-block border stay inside what it was given, and every chunk sees the same
 * openness for the same block. For a distant chunk it reads the chunk's voxels and, past them, ones twice
 * as wide, so two neighbours may differ slightly along their join. Not thread-safe: one per mesher.
 */
final class Openness {

    /** How far a ray goes before it counts as escaped. */
    static final int REACH = 24;
    static final int DIRECTIONS = 26;

    private static final int S = Chunk.SIZE;
    /** The largest neighbourhood: 3 chunks across. */
    private static final int MAX = 3 * S;
    private static final int P = S + 2;

    private final byte[] blocks = new byte[MAX * MAX * MAX];
    /** Openness of each block of the chunk and its border (mesher index), or -1 when unknown. */
    private final float[] cache = new float[P * P * P];
    private final int[] delta = new int[DIRECTIONS];
    private final int[] steps = new int[DIRECTIONS];
    private Chunk[] neighbours;
    /** Blocks (or voxels) across the neighbourhood, and how far into it the chunk starts. */
    private int n;
    private int margin;
    /** For a distant chunk: its bordered voxels, and the ones twice as wide around it. */
    private byte[] padded;
    private byte[] around;
    private int aroundMargin;
    private boolean filled;

    /** Aims the rays through a neighbourhood {@code across} blocks wide, of blocks {@code size} wide. */
    private void aim(int across, int margin, int size) {
        this.margin = margin;
        if (across == n) {
            return;
        }
        n = across;
        int d = 0;
        // Upward rays first: they are the likeliest to escape, which lets at() stop early.
        for (int dy = 1; dy >= -1; dy--) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    delta[d] = (dy * n + dz) * n + dx;
                    steps[d] = Math.max(1, Math.round(REACH / size / (float) Math.sqrt(dx * dx + dy * dy + dz * dz)));
                    d++;
                }
            }
        }
    }

    /**
     * Starts a new chunk: the 27 chunks around and including it, indexed as for
     * {@link GreedyMesher#mesh}; missing ones count as air. Nothing is copied until needed.
     */
    void reset(Chunk[] neighbours) {
        this.neighbours = neighbours;
        aim(MAX, S, 1);
        filled = false;
        Arrays.fill(cache, -1f);
    }

    /**
     * Starts a distant chunk of voxels {@code stride} blocks wide: its bordered voxels as in the mesher, and the
     * voxels twice as wide in and {@code aroundMargin} of them around it. A ray goes as many blocks as near by,
     * through the chunk's own voxels and then the wider ones.
     */
    void reset(byte[] padded, byte[] around, int aroundMargin, int stride) {
        this.neighbours = null;
        this.padded = padded;
        this.around = around;
        this.aroundMargin = aroundMargin;
        aim(S + 4 * aroundMargin, 2 * aroundMargin, stride);
        filled = false;
        Arrays.fill(cache, -1f);
    }

    /**
     * Openness of the block at mesher index {@code pi} (chunk-local x, y, z each from -1 to 32,
     * stored as {@code ((y + 1) * 34 + (z + 1)) * 34 + (x + 1)}), 0..{@code enough}: rays stop
     * being cast once that share has escaped, since more light than full is no use. Values are
     * cached per chunk, so pass the same {@code enough} every time.
     */
    float at(int pi, float enough) {
        float cached = cache[pi];
        if (cached >= 0f) {
            return cached;
        }
        if (!filled) {
            fill();
        }
        int x = pi % P - 1;
        int z = (pi / P) % P - 1;
        int y = pi / (P * P) - 1;
        int start = ((y + margin) * n + (z + margin)) * n + (x + margin);
        int open = 0;
        int stopAt = (int) Math.ceil(enough * DIRECTIONS);
        for (int d = 0; d < DIRECTIONS && open < stopAt; d++) {
            int i = start;
            int step = delta[d];
            int count = steps[d];
            boolean blocked = false;
            for (int k = 0; k < count; k++) {
                i += step;
                if (VoxelType.isOpaque(blocks[i])) {
                    blocked = true;
                    break;
                }
            }
            if (!blocked) {
                open++;
            }
        }
        float value = Math.min(open / (float) DIRECTIONS, enough);
        cache[pi] = value;
        return value;
    }

    private void fillDistant() {
        int wide = n / 2;
        for (int y = 0; y < n; y++) {
            for (int z = 0; z < n; z++) {
                int from = (y / 2 * wide + z / 2) * wide;
                int to = (y * n + z) * n;
                for (int x = 0; x < wide; x++) {
                    byte id = around[from + x];
                    blocks[to++] = id;
                    blocks[to++] = id;
                }
            }
        }
        for (int y = 0; y < P; y++) {
            for (int z = 0; z < P; z++) {
                System.arraycopy(padded, (y * P + z) * P, blocks,
                        ((y + margin - 1) * n + z + margin - 1) * n + margin - 1, P);
            }
        }
        filled = true;
    }

    private void fill() {
        if (neighbours == null) {
            fillDistant();
            return;
        }
        for (int cy = 0; cy < 3; cy++) {
            for (int cz = 0; cz < 3; cz++) {
                for (int cx = 0; cx < 3; cx++) {
                    Chunk chunk = neighbours[cx + cz * 3 + cy * 9];
                    byte[] source = chunk == null ? null : chunk.blocksOrNull();
                    byte uniform = chunk == null ? VoxelType.AIR.id() : (byte) chunk.uniformBlock();
                    for (int y = 0; y < S; y++) {
                        for (int z = 0; z < S; z++) {
                            int dest = ((cy * S + y) * MAX + (cz * S + z)) * MAX + cx * S;
                            if (source == null) {
                                Arrays.fill(blocks, dest, dest + S, uniform);
                            } else {
                                System.arraycopy(source, Chunk.index(0, y, z), blocks, dest, S);
                            }
                        }
                    }
                }
            }
        }
        filled = true;
    }
}
