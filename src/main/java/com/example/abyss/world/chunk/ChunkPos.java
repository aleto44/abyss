package com.example.abyss.world.chunk;

/**
 * Chunk coordinates packed into one {@code long} (21 bits per axis, signed), so chunk maps
 * can key on primitives instead of allocating key objects.
 */
public final class ChunkPos {

    private static final int BITS = 21;
    private static final long MASK = (1L << BITS) - 1;
    private static final int SIGN_SHIFT = 64 - BITS;

    private ChunkPos() {
    }

    public static long pack(int cx, int cy, int cz) {
        return ((cx & MASK) << (2 * BITS)) | ((cy & MASK) << BITS) | (cz & MASK);
    }

    public static int x(long pos) {
        return (int) ((pos << (SIGN_SHIFT - 2 * BITS)) >> SIGN_SHIFT);
    }

    public static int y(long pos) {
        return (int) ((pos << (SIGN_SHIFT - BITS)) >> SIGN_SHIFT);
    }

    public static int z(long pos) {
        return (int) ((pos << SIGN_SHIFT) >> SIGN_SHIFT);
    }

    public static long offset(long pos, int dx, int dy, int dz) {
        return pack(x(pos) + dx, y(pos) + dy, z(pos) + dz);
    }

    public static String toString(long pos) {
        return "(" + x(pos) + ", " + y(pos) + ", " + z(pos) + ")";
    }
}
