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
 * openness for the same block. Not thread-safe: one per mesher.
 */
final class Openness {

    /** How far a ray goes before it counts as escaped. */
    static final int REACH = 24;
    static final int DIRECTIONS = 26;

    private static final int S = Chunk.SIZE;
    /** The neighbourhood is 3 chunks across. */
    private static final int N = 3 * S;
    private static final int P = S + 2;

    private final byte[] blocks = new byte[N * N * N];
    /** Openness of each block of the chunk and its border (mesher index), or -1 when unknown. */
    private final float[] cache = new float[P * P * P];
    private final int[] delta = new int[DIRECTIONS];
    private final int[] steps = new int[DIRECTIONS];
    private Chunk[] neighbours;
    private boolean filled;

    Openness() {
        int d = 0;
        // Upward rays first: they are the likeliest to escape, which lets at() stop early.
        for (int dy = 1; dy >= -1; dy--) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    delta[d] = (dy * N + dz) * N + dx;
                    steps[d] = Math.round(REACH / (float) Math.sqrt(dx * dx + dy * dy + dz * dz));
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
        int start = ((y + S) * N + (z + S)) * N + (x + S);
        int open = 0;
        int stopAt = (int) Math.ceil(enough * DIRECTIONS);
        for (int d = 0; d < DIRECTIONS && open < stopAt; d++) {
            int i = start;
            int step = delta[d];
            int n = steps[d];
            boolean blocked = false;
            for (int k = 0; k < n; k++) {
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

    private void fill() {
        for (int cy = 0; cy < 3; cy++) {
            for (int cz = 0; cz < 3; cz++) {
                for (int cx = 0; cx < 3; cx++) {
                    Chunk chunk = neighbours[cx + cz * 3 + cy * 9];
                    byte[] source = chunk == null ? null : chunk.blocksOrNull();
                    byte uniform = chunk == null ? VoxelType.AIR.id() : (byte) chunk.uniformBlock();
                    for (int y = 0; y < S; y++) {
                        for (int z = 0; z < S; z++) {
                            int dest = ((cy * S + y) * N + (cz * S + z)) * N + cx * S;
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
