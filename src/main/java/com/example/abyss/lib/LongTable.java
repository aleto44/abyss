package com.example.abyss.lib;

import java.util.Arrays;

/**
 * Numbers by a key, a few to each: a hash table for path searches, which ask one millions of times, without an object for
 * anything. A key and what belongs to it lie side by side in {@link #cells}. Not for several threads at once.
 */
public final class LongTable {

    /** Each key, or 0 where there is none, and its numbers after it. Another array once a key was put: never {@code cells[put(key)]}, which takes the old one. */
    public long[] cells;
    private final int width;
    private final int least;
    private int slots;
    private int size;

    /**
     * @param numbers how many belong to a key
     * @param slots   room for keys to start with, a power of two: there is more when half of it is taken
     */
    public LongTable(int numbers, int slots) {
        width = numbers + 1;
        least = slots;
        this.slots = slots;
        cells = new long[slots * width];
    }

    public int size() {
        return size;
    }

    /** Where in {@link #cells} a key is, anything but 0, or -1. */
    public int find(long key) {
        int at = place(key);
        return cells[at] == key ? at : -1;
    }

    /** Where a key is from now on, with zeros for its numbers if it wasn't there. */
    public int put(long key) {
        int at = place(key);
        if (cells[at] == key) {
            return at;
        }
        if (++size * 2 > slots) {
            grow();
            at = place(key);
        }
        cells[at] = key;
        return at;
    }

    public void clear() {
        size = 0;
        if (slots > least) {
            slots = least;
            cells = new long[slots * width];
        } else {
            Arrays.fill(cells, 0);
        }
    }

    /** Where a key is, or would be. */
    private int place(long key) {
        long mixed = key * 0x9E3779B97F4A7C15L;
        int slot = (int) (mixed ^ mixed >>> 32) & slots - 1;
        while (true) {
            long there = cells[slot * width];
            if (there == key || there == 0) {
                return slot * width;
            }
            slot = slot + 1 & slots - 1;
        }
    }

    private void grow() {
        long[] old = cells;
        slots *= 2;
        cells = new long[slots * width];
        for (int from = 0; from < old.length; from += width) {
            if (old[from] != 0) {
                System.arraycopy(old, from, cells, place(old[from]), width);
            }
        }
    }
}
