package com.example.abyss.world.chunk;

import com.example.abyss.world.voxel.VoxelType;

/**
 * Which pairs of chunk faces are connected through non-opaque blocks, packed as 15 bits
 * (one per unordered face pair). The renderer's cave culling walks chunks through these
 * connections, so a sealed cave wall hides everything behind it.
 */
public final class ChunkConnectivity {

    public static final int POS_X = 0;
    public static final int NEG_X = 1;
    public static final int POS_Y = 2;
    public static final int NEG_Y = 3;
    public static final int POS_Z = 4;
    public static final int NEG_Z = 5;

    public static final short FULLY_OPEN = (short) 0x7FFF;
    public static final short SEALED = 0;

    /** Unit offsets for each face, indexed by face id. */
    public static final int[][] FACE_DIRS = {
            {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}
    };

    private static final int SIZE = Chunk.SIZE;
    private static final ThreadLocal<int[]> QUEUE = ThreadLocal.withInitial(() -> new int[Chunk.VOLUME]);
    private static final ThreadLocal<long[]> VISITED = ThreadLocal.withInitial(() -> new long[Chunk.VOLUME / 64]);

    private ChunkConnectivity() {
    }

    public static short compute(Chunk chunk) {
        byte[] blocks = chunk.blocksOrNull();
        if (blocks == null) {
            return VoxelType.isOpaque(chunk.uniformBlock()) ? SEALED : FULLY_OPEN;
        }
        long[] visited = VISITED.get();
        java.util.Arrays.fill(visited, 0L);
        int[] queue = QUEUE.get();
        int mask = 0;
        for (int i = 0; i < Chunk.VOLUME; i++) {
            boolean onBorder = isOnBorder(i);
            boolean startable = onBorder && !isVisited(visited, i) && !VoxelType.isOpaque(blocks[i]);
            if (startable) {
                int faces = floodFill(blocks, i, visited, queue);
                mask |= pairsOf(faces);
            }
        }
        return (short) mask;
    }

    public static boolean connects(short mask, int faceA, int faceB) {
        if (faceA == faceB) {
            return true;
        }
        return (mask & (1 << pairIndex(faceA, faceB))) != 0;
    }

    public static int opposite(int face) {
        return face ^ 1;
    }

    private static int floodFill(byte[] blocks, int start, long[] visited, int[] queue) {
        int head = 0;
        int tail = 0;
        queue[tail++] = start;
        markVisited(visited, start);
        int faces = 0;
        while (head < tail) {
            int i = queue[head++];
            int x = i & 31;
            int z = (i >> 5) & 31;
            int y = i >> 10;
            faces |= facesTouched(x, y, z);
            tail = visit(blocks, visited, queue, tail, x + 1, y, z);
            tail = visit(blocks, visited, queue, tail, x - 1, y, z);
            tail = visit(blocks, visited, queue, tail, x, y + 1, z);
            tail = visit(blocks, visited, queue, tail, x, y - 1, z);
            tail = visit(blocks, visited, queue, tail, x, y, z + 1);
            tail = visit(blocks, visited, queue, tail, x, y, z - 1);
        }
        return faces;
    }

    private static int visit(byte[] blocks, long[] visited, int[] queue, int tail, int x, int y, int z) {
        boolean inside = x >= 0 && x < SIZE && y >= 0 && y < SIZE && z >= 0 && z < SIZE;
        if (!inside) {
            return tail;
        }
        int i = Chunk.index(x, y, z);
        if (isVisited(visited, i) || VoxelType.isOpaque(blocks[i])) {
            return tail;
        }
        markVisited(visited, i);
        queue[tail] = i;
        return tail + 1;
    }

    private static int facesTouched(int x, int y, int z) {
        int faces = 0;
        if (x == SIZE - 1) { faces |= 1 << POS_X; }
        if (x == 0) { faces |= 1 << NEG_X; }
        if (y == SIZE - 1) { faces |= 1 << POS_Y; }
        if (y == 0) { faces |= 1 << NEG_Y; }
        if (z == SIZE - 1) { faces |= 1 << POS_Z; }
        if (z == 0) { faces |= 1 << NEG_Z; }
        return faces;
    }

    private static boolean isOnBorder(int i) {
        int x = i & 31;
        int z = (i >> 5) & 31;
        int y = i >> 10;
        return x == 0 || x == SIZE - 1 || y == 0 || y == SIZE - 1 || z == 0 || z == SIZE - 1;
    }

    private static int pairsOf(int faces) {
        int mask = 0;
        for (int a = 0; a < 6; a++) {
            for (int b = a + 1; b < 6; b++) {
                boolean both = (faces & (1 << a)) != 0 && (faces & (1 << b)) != 0;
                if (both) {
                    mask |= 1 << pairIndex(a, b);
                }
            }
        }
        return mask;
    }

    private static int pairIndex(int a, int b) {
        int lo = Math.min(a, b);
        int hi = Math.max(a, b);
        return lo * (11 - lo) / 2 + (hi - lo - 1);
    }

    private static boolean isVisited(long[] visited, int i) {
        return (visited[i >>> 6] & (1L << i)) != 0;
    }

    private static void markVisited(long[] visited, int i) {
        visited[i >>> 6] |= 1L << i;
    }
}
