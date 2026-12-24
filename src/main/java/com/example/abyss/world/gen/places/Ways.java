package com.example.abyss.world.gen.places;

/**
 * Where somebody can get to on foot, and back from, cube by cube: a body 0.6 wide and 1.8 high that steps a block up or down, leaps over gaps and swims, as the
 * player's does. What nobody can get into this way isn't built ({@link Rest#enter}).
 */
final class Ways {

    /** What there is, in cubes a quarter block wide. */
    interface Land {
        boolean solid(int x, int y, int z);

        boolean wet(int x, int y, int z);
    }

    interface Stop {
        /** Somebody can stand or swim with their feet in this cube. False to look no further. */
        boolean at(int x, int y, int z);
    }

    /** Cubes of room over somebody's feet, and up or down at one step. */
    private static final int TALL = 8;
    private static final int STEP = 4;
    /** Cubes over a gap: onto something as high, and onto something up to a step higher or lower. */
    private static final int FAR = 12;
    private static final int UP = 8;
    private static final int HOP = 3;
    /** Somebody with nothing under their feet gets out of the water only onto what is so many cubes under its surface: a stroke lifts them no higher. */
    private static final int LOW = 2;

    private final Land land;
    private final int x0;
    private final int y0;
    private final int z0;
    private final int wide;
    private final int high;
    private final int deep;
    /** For each column, one bit a cube from below: rock, water, room for a body from there up, and where one can be. Worked out as they are asked for. */
    private final long[][] rock;
    private final long[][] water;
    private final long[][] room;
    private final long[][] spots;
    private final long[][] been;
    private int[] next = new int[1024];
    private int end;
    private int done;

    /** For the box of cubes from the first corner up to but not including the second. */
    Ways(Land land, int x0, int y0, int z0, int x1, int y1, int z1) {
        this.land = land;
        this.x0 = x0;
        this.y0 = y0;
        this.z0 = z0;
        wide = x1 - x0;
        high = y1 - y0;
        deep = z1 - z0;
        rock = new long[wide * deep][];
        water = new long[wide * deep][];
        room = new long[wide * deep][];
        spots = new long[wide * deep][];
        been = new long[wide * deep][];
    }

    // ------------------------------------------------------------------ columns

    private boolean out(int cx, int cz) {
        return cx < 1 || cz < 1 || cx >= wide - 1 || cz >= deep - 1;
    }

    private long[] rock(int c) {
        if (rock[c] == null) {
            long[] r = new long[(high + 63) / 64];
            long[] w = new long[r.length];
            int x = x0 + c % wide;
            int z = z0 + c / wide;
            for (int k = 0; k < high; k++) {
                if (land.solid(x, y0 + k, z)) {
                    r[k >> 6] |= 1L << k;
                } else if (land.wet(x, y0 + k, z)) {
                    w[k >> 6] |= 1L << k;
                }
            }
            rock[c] = r;
            water[c] = w;
        }
        return rock[c];
    }

    /** Works out where there is room for a body in a column that isn't at the edge, and where it can be: on something, or in water up to its waist. */
    private void look(int c) {
        long[] all = new long[(high + 63) / 64];
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                long[] r = rock(c + dz * wide + dx);
                for (int k = 0; k < all.length; k++) {
                    all[k] |= r[k];
                }
            }
        }
        long[] free = all.clone();
        for (int by = 1; by < TALL; by *= 2) {
            or(free, free.clone(), -by);
        }
        for (int k = 0; k < high; k++) {
            if (k > high - TALL) {
                free[k >> 6] |= 1L << k;
            }
        }
        long[] on = new long[all.length];
        or(on, all, 1);
        or(on, water[c], -3);
        for (int k = 0; k < free.length; k++) {
            free[k] = ~free[k];
            on[k] &= free[k];
        }
        room[c] = free;
        spots[c] = on;
    }

    /** Adds bits to others, moved so many up. */
    private static void or(long[] to, long[] from, int up) {
        for (int k = 0; k < to.length; k++) {
            if (up > 0) {
                to[k] |= from[k] << up | (k > 0 ? from[k - 1] >>> 64 - up : 0);
            } else {
                to[k] |= from[k] >>> -up | (k + 1 < from.length ? from[k + 1] << 64 + up : 0);
            }
        }
    }

    private static boolean has(long[] bits, int k) {
        return (bits[k >> 6] >>> k & 1) != 0;
    }

    /** Whether a body has room in a column at all heights from one up to another. */
    private boolean free(int c, int from, int to) {
        if (from < 0 || to >= high) {
            return false;
        }
        if (room[c] == null) {
            look(c);
        }
        for (int k = from; k <= to; k++) {
            if (!has(room[c], k)) {
                return false;
            }
        }
        return true;
    }

    private boolean spot(int c, int k) {
        return free(c, k, k) && has(spots[c], k);
    }

    private boolean swims(int c, int k) {
        return k + 3 < high && has(water[c], k + 3);
    }

    /** Whether they swim there with nothing under their feet. */
    private boolean floats(int c, int k) {
        if (!swims(c, k)) {
            return false;
        }
        for (int n = 0; n < 9 && k > 0; n++) {
            if (has(rock(c + (n / 3 - 1) * wide + n % 3 - 1), k - 1)) {
                return false;
            }
        }
        return true;
    }

    /** Whether somebody who floats in a column gets their feet up to there. */
    private boolean lifts(int c, int k) {
        return k + LOW - 1 < high && has(water[c], k + LOW - 1);
    }

    // ------------------------------------------------------------------ going

    /** Starts here too, if somebody can be there. */
    boolean from(int x, int y, int z) {
        return !out(x - x0, z - z0) && go((z - z0) * wide + x - x0, y - y0);
    }

    boolean been(int x, int y, int z) {
        int c = (z - z0) * wide + x - x0;
        return !out(x - x0, z - z0) && y >= y0 && y < y0 + high && been[c] != null && has(been[c], y - y0);
    }

    /** Forgets where it has been, but not what it knows of the ground. */
    void anew() {
        java.util.Arrays.fill(been, null);
        end = 0;
        done = 0;
    }

    private boolean go(int c, int k) {
        if (k < 0 || k >= high || !spot(c, k)) {
            return false;
        }
        if (been[c] == null) {
            been[c] = new long[(high + 63) / 64];
        }
        if (!has(been[c], k)) {
            been[c][k >> 6] |= 1L << k;
            if (end == next.length) {
                next = java.util.Arrays.copyOf(next, 2 * end);
            }
            next[end++] = c * high + k;
        }
        return true;
    }

    /** Goes everywhere that can be got to from where it starts, and wasn't yet. How many different spots that were by now. */
    int walk(Stop each) {
        while (done < end) {
            int c = next[done] / high;
            int k = next[done++] % high;
            int cx = c % wide;
            int cz = c / wide;
            if (!each.at(x0 + cx, y0 + k, z0 + cz)) {
                return done;
            }
            boolean swims = swims(c, k);
            if (swims) {
                go(c, k + 1);
                go(c, k - 1);
            }
            boolean floats = swims && floats(c, k);
            int rise = 0;
            while (rise < STEP && free(c, k + rise + 1, k + rise + 1) && (!floats || lifts(c, k + rise + 1))) {
                rise++;
            }
            for (int way = 0; way < 8; way++) {
                int dx = way == 0 || way == 4 || way == 5 ? 1 : way == 1 || way == 6 || way == 7 ? -1 : 0;
                int dz = way == 2 || way == 4 || way == 6 ? 1 : way == 3 || way == 5 || way == 7 ? -1 : 0;
                if (way < 4 && !out(cx + dx, cz + dz)) {
                    step(c + dz * wide + dx, k, rise);
                }
                if (swims || goesOn(cx, cz, k, rise, dx, dz)) {
                    continue;
                }
                for (int up = 0; up <= rise; up++) {
                    leap(cx, cz, k, up, dx, dz);
                }
            }
        }
        return end;
    }

    /** The spots it went to from the so-manieth on, in the order it got to them. */
    void again(int first, Stop each) {
        for (int n = first; n < end; n++) {
            int c = next[n] / high;
            if (!each.at(x0 + c % wide, y0 + next[n] % high, z0 + c / wide)) {
                return;
            }
        }
    }

    /** One cube to a side, and up or down what one gets up at once. */
    private void step(int c, int k, int rise) {
        for (int up = 0; up <= rise; up++) {
            go(c, k + up);
        }
        for (int down = 1; down <= STEP && free(c, k - down, k); down++) {
            // Not into water that nobody gets out of again there.
            if (!floats(c, k - down) || lifts(c, k)) {
                go(c, k - down);
            }
        }
    }

    private boolean floor(int cx, int cz, int k) {
        int c = cz * wide + cx;
        return !out(cx, cz) && spot(c, k) && !swims(c, k);
    }

    /**
     * Whether the floor goes on to a side, so that no leap that way gets anywhere that steps and the same leap from the next spot don't. Only the edges of
     * floors are leapt from, or this would take several times as long.
     */
    private boolean goesOn(int cx, int cz, int k, int rise, int dx, int dz) {
        if (!floor(cx + dx, cz + dz, k)) {
            return false;
        }
        if (dx == 0 || dz == 0) {
            return true;
        }
        // Corner to corner there are no steps, so there has to be floor beside that as well, on the way to it and on from it.
        return (floor(cx + dx, cz, k) || floor(cx, cz + dz, k)) && (floor(cx + 2 * dx, cz + dz, k) && free((cz + dz) * wide + cx + 2 * dx, k, k + rise)
                || floor(cx + dx, cz + 2 * dz, k) && free((cz + 2 * dz) * wide + cx + dx, k, k + rise));
    }

    /**
     * Over a gap, so high over where it starts and no higher than a jump over where it ends: whoever got over it one way gets back over it the other. That is
     * why nobody leaps into water here: they do, but nobody leaps out of it.
     */
    private void leap(int cx, int cz, int k, int up, int dx, int dz) {
        // Cubes lie further apart corner to corner.
        boolean slant = dx != 0 && dz != 0;
        // Every other height will do, but for a hop: a low doorway can be so that there is just one height to get through it at.
        int far = up % 2 != 0 ? HOP : slant ? FAR * 2 / 3 : FAR;
        int rises = slant ? UP * 2 / 3 : UP;
        int over = k + up;
        for (int n = 1; n <= far; n++) {
            int x = cx + n * dx;
            int z = cz + n * dz;
            int c = z * wide + x;
            if (out(x, z) || !free(c, over, over)) {
                return;
            }
            // Nobody slips through between two corners that are nearer together than they are wide.
            if (slant && !free(c - dx, over, over) && !free(c - dz * wide, over, over)) {
                return;
            }
            int most = n > rises ? 1 : STEP;
            for (int at = over; at >= Math.max(over - STEP, k - most) && free(c, at, at); at--) {
                if (n > 1 && at <= k + most && !swims(c, at)) {
                    go(c, at);
                }
            }
        }
    }

    // ------------------------------------------------------------------ seeing

    /** Whether nothing is between two spots, in blocks, up to so far before the second. */
    static boolean sees(Land land, double x, double y, double z, double tx, double ty, double tz, double but) {
        double d = Math.sqrt((tx - x) * (tx - x) + (ty - y) * (ty - y) + (tz - z) * (tz - z));
        for (double t = 0; t < d - but; t += 0.06) {
            double k = 4 * t / d;
            if (land.solid((int) Math.floor(4 * x + (tx - x) * k), (int) Math.floor(4 * y + (ty - y) * k), (int) Math.floor(4 * z + (tz - z) * k))) {
                return false;
            }
        }
        return true;
    }
}
