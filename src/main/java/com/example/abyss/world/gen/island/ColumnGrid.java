package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.island.IslandProcessor.Column;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * What {@link IslandProcessor} works out about an n × n grid of columns, shared by every worker.
 * Chunks standing on one another have the same columns, and a column costs far more noise than
 * reading it back, so whichever chunk comes first works them out for the rest of the stack.
 * <p>
 * Everything here follows from the seed and the position alone, so it never goes out of date;
 * a grid is only dropped when another needs its slot. Safe to use from any thread: the grid's own
 * values are written before it is published.
 */
final class ColumnGrid {

    /** About 45 MB when full: 29 KB for a distant chunk's 34 × 34 columns, 8 KB for its 18 × 18 border grid. */
    private static final int SLOTS = 2048;
    private static final AtomicReferenceArray<ColumnGrid> CACHE = new AtomicReferenceArray<>(SLOTS);

    /** Values kept per column: height, slope, angle, pit radius, ledge surface, trees. */
    private static final int VALUES = 6;

    private final long seed;
    private final int x0;
    private final int z0;
    private final int stride;
    private final int n;
    private final float[] values;
    /** Columns outside the grid that trees reaching into it stand on. */
    private final ConcurrentHashMap<Long, float[]> outside = new ConcurrentHashMap<>();

    ColumnGrid(long seed, int x0, int z0, int stride, int n) {
        this.seed = seed;
        this.x0 = x0;
        this.z0 = z0;
        this.stride = stride;
        this.n = n;
        this.values = new float[n * n * VALUES];
    }

    /** The grid with its first column at (x0, z0), or null if it has to be worked out. */
    static ColumnGrid find(long seed, int x0, int z0, int stride, int n) {
        ColumnGrid g = CACHE.get(slot(x0, z0, stride, n));
        boolean same = g != null && g.x0 == x0 && g.z0 == z0 && g.stride == stride && g.n == n && g.seed == seed;
        return same ? g : null;
    }

    /** Shares the grid, once every column has been {@link #keep kept}. */
    void publish() {
        CACHE.set(slot(x0, z0, stride, n), this);
    }

    private static int slot(int x0, int z0, int stride, int n) {
        int h = IslandShape.mix(IslandShape.mix(x0, z0), stride, n);
        return (h ^ h >>> 16) & (SLOTS - 1);
    }

    void keep(int index, Column c) {
        write(values, index * VALUES, c);
    }

    void restore(int index, Column c) {
        read(values, index * VALUES, c, x0 + index % n * stride, z0 + index / n * stride);
    }

    void keepOutside(Column c) {
        float[] v = new float[VALUES];
        write(v, 0, c);
        outside.put(key(c.x, c.z), v);
    }

    /** Fills {@code c} with the column at (x, z) outside the grid; false if it has to be worked out. */
    boolean restoreOutside(int x, int z, Column c) {
        float[] v = outside.get(key(x, z));
        if (v == null) {
            return false;
        }
        read(v, 0, c, x, z);
        return true;
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    private static void write(float[] v, int at, Column c) {
        v[at] = c.h;
        v[at + 1] = c.slope;
        v[at + 2] = c.angle;
        v[at + 3] = c.pitR;
        v[at + 4] = c.ledgeSurface;
        v[at + 5] = c.trees;
    }

    private static void read(float[] v, int at, Column c, int x, int z) {
        c.place(x, z, v[at], v[at + 1]);
        c.angle = v[at + 2];
        c.pitR = v[at + 3];
        c.ledgeSurface = v[at + 4];
        c.trees = v[at + 5];
    }
}
