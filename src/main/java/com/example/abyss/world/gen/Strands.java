package com.example.abyss.world.gen;

/**
 * Thin things hanging in one-block columns (vines, roots, moss) in the voxels of distant terrain.
 * <p>
 * Leaving them out empties whole scenes: under the Hanging Gardens' islands they are most of what is
 * seen from the side. A voxel {@code stride} blocks wide stands for {@code stride} rows of columns one
 * behind the other, and seen from the side the longest of them hides the rest; so its strand is as long
 * as the longest of a few of its real columns, taken across it: all rows of a small voxel, fewer of a
 * big one's, or there would be no gaps left between strands seen from below.
 */
public final class Strands {

    /** How long the strand in a one-block column is, 0 where there is none. */
    @FunctionalInterface
    public interface Length {
        int at(int x, int z);
    }

    private Strands() {
    }

    /** Length of the strand for the voxel of size {@code stride} whose middle column is (x, z); at 1 the column's own. */
    public static int longest(int x, int z, int stride, Length length) {
        return longest(x, z, stride, Math.clamp(1 + stride / 3, 2, 5), length);
    }

    /** The same, looking at {@code rows} of the voxel's columns: more for strands so sparse that gaps are no worry. */
    public static int longest(int x, int z, int stride, int rows, Length length) {
        if (stride == 1) {
            return length.at(x, z);
        }
        int best = 0;
        int half = stride / 2;
        for (int i = 0; i < rows; i++) {
            // Spread across the voxel both ways.
            best = Math.max(best, length.at(x - half + i * stride / rows, z - half + (i * 5 + 3) % stride));
        }
        return best;
    }
}
