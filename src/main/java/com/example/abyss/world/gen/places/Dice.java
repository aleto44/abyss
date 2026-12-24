package com.example.abyss.world.gen.places;

/**
 * Chance worked out from a number that belongs to a place, so the same place always throws the same. {@link #fork} gives a
 * part of a place its own: what is thrown for one part doesn't change the others.
 */
public final class Dice {

    private final long seed;
    private long state;

    public Dice(long seed) {
        this.seed = mix(seed);
        state = this.seed;
    }

    static long mix(long h) {
        h = (h ^ h >>> 33) * 0xff51afd7ed558ccdL;
        h = (h ^ h >>> 33) * 0xc4ceb9fe1a85ec53L;
        return h ^ h >>> 33;
    }

    /** One number out of several that together say what it is for. */
    public static long of(long a, long b, long c, long d) {
        return mix(mix(mix(mix(a) + b) + c) + d);
    }

    static double unit(long h) {
        return (h >>> 11) * 0x1.0p-53;
    }

    /** The dice of a part of this. */
    public Dice fork(int part) {
        return new Dice(seed * 31 + part);
    }

    public long next() {
        state += 0x9E3779B97F4A7C15L;
        return mix(state);
    }

    /** From 0 up to 1. */
    public double unit() {
        return unit(next());
    }

    public double between(double from, double to) {
        return from + (to - from) * unit();
    }

    /** From 0 up to but not including {@code n}. */
    public int below(int n) {
        return (int) Math.floorMod(next(), (long) n);
    }

    public boolean chance(double share) {
        return unit() < share;
    }

    /** Either way round. */
    public int sign() {
        return (next() & 1) == 0 ? 1 : -1;
    }

    @SafeVarargs
    public final <T> T of(T... some) {
        return some[below(some.length)];
    }

    /** From 0 up to 1 for a cell of a grid: no two beside each other have anything to do with each other. */
    static double speck(long seed, int x, int y, int z) {
        long h = seed * 0x9E3779B97F4A7C15L ^ x * 0xBF58476D1CE4E5B9L ^ y * 0x94D049BB133111EBL ^ z * 0xD6E8FEB86659FD93L;
        return unit(mix(h));
    }

    /** From 0 to 1, in patches about as wide as one: smooth from each to the next. */
    static double patch(long seed, double x, double y, double z) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        int iz = (int) Math.floor(z);
        double fx = smooth(x - ix);
        double fy = smooth(y - iy);
        double fz = smooth(z - iz);
        double out = 0;
        for (int k = 0; k < 8; k++) {
            int dx = k & 1;
            int dy = k >> 1 & 1;
            int dz = k >> 2;
            out += speck(seed, ix + dx, iy + dy, iz + dz) * (dx == 0 ? 1 - fx : fx) * (dy == 0 ? 1 - fy : fy) * (dz == 0 ? 1 - fz : fz);
        }
        return out;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }
}
