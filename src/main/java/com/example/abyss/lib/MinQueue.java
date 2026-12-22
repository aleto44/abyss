package com.example.abyss.lib;

import java.util.Arrays;

/**
 * A priority queue of numbers for path searches: {@link java.util.PriorityQueue} without an object for each entry.
 * Entries come out in the same order as they do there, ties too, so what is found doesn't depend on which is used.
 */
public final class MinQueue {

    private double[] keys = new double[1024];
    private double[] carried = new double[1024];
    private long[] items = new long[1024];
    private int size;
    private double cost;

    public boolean isEmpty() {
        return size == 0;
    }

    /** Adds an item that costs as much as it is sorted by. */
    public void add(double key, long item) {
        add(key, key, item);
    }

    /** Adds an item sorted by {@code key}, with a cost to remember along with it. */
    public void add(double key, double cost, long item) {
        if (size == keys.length) {
            keys = Arrays.copyOf(keys, size * 2);
            carried = Arrays.copyOf(carried, size * 2);
            items = Arrays.copyOf(items, size * 2);
        }
        int at = size++;
        while (at > 0) {
            int parent = (at - 1) >>> 1;
            if (key >= keys[parent]) {
                break;
            }
            move(parent, at);
            at = parent;
        }
        put(at, key, cost, item);
    }

    /** Takes out the item with the least key; {@link #cost} is then its cost. */
    public long poll() {
        long least = items[0];
        cost = carried[0];
        int n = --size;
        double key = keys[n];
        int at = 0;
        while (at < n >>> 1) {
            int child = 2 * at + 1;
            if (child + 1 < n && keys[child] > keys[child + 1]) {
                child++;
            }
            if (key <= keys[child]) {
                break;
            }
            move(child, at);
            at = child;
        }
        put(at, key, carried[n], items[n]);
        return least;
    }

    /** The cost of the item last taken out. */
    public double cost() {
        return cost;
    }

    private void move(int from, int to) {
        put(to, keys[from], carried[from], items[from]);
    }

    private void put(int at, double key, double cost, long item) {
        keys[at] = key;
        carried[at] = cost;
        items[at] = item;
    }
}
