package com.example.abyss.mob;

import com.example.abyss.life.Footing;

import java.util.Arrays;
import java.util.PriorityQueue;

/**
 * What a pack knows of its own ground: from every place on it, which way something that can only roll gets to where the ground ends. First the ground is walked out from
 * the middle, a few steps in each moment, and then the way is worked out backwards from the edges: along the flat and downhill, over a ledge of one block if it must be,
 * and not close along a wall.
 */
final class Brink {

    private static final int HALF = 54;
    private static final int WIDE = HALF * 2 + 1;
    /** How many places are walked in one moment. */
    private static final int PACE = 55;
    /** Ground so far below isn't a way down any more: that is the edge. */
    private static final int DEEP = 10;
    /** And so far is a fall that opens anything. */
    private static final int GULF = 26;
    private static final double AGAIN = 60;

    private final Pit pit;
    private final int midX;
    private final int midZ;
    private float[] high = new float[WIDE * WIDE];
    private int[] next;
    private float[] dear;
    private float[] walked;
    private int[] line = new int[WIDE * WIDE];
    private int from;
    private int to;
    private double since = -999;
    private boolean cut;

    /** What isn't known, what is a wall, and what is air down to far below. */
    private static final float NEW = Float.NaN;
    private static final float WALL = 1e6f;
    private static final float AIR = -1e6f;

    Brink(Pit pit, Home home) {
        this.pit = pit;
        midX = (int) Math.floor(home.x());
        midZ = (int) Math.floor(home.z());
    }

    /** Goes on finding out, from where one of them stands; to be called in every moment somebody needs to know. */
    void looks(double px, double py, double pz) {
        if (from == to) {
            if (pit.age - since < (cut ? 4 : AGAIN)) {
                return;
            }
            since = pit.age;
            cut = false;
            Arrays.fill(high, NEW);
            from = to = 0;
            double g = Footing.ground(pit.world, px, py, pz, 1, 2);
            int mid = cell(px, pz);
            if (Double.isNaN(g) || mid < 0) {
                cut = true;
                return;
            }
            high[mid] = (float) g;
            line[to++] = mid;
        }
        for (int i = 0; i < PACE && from < to; i++) {
            int at = line[from++];
            for (int side = 0; side < 4; side++) {
                int n = beside(at, side);
                if (n >= 0 && Float.isNaN(high[n])) {
                    high[n] = ground(n, high[at]);
                    if (Math.abs(high[n]) < 1e5) {
                        line[to++] = n;
                    }
                }
            }
        }
        if (from == to) {
            works();
        }
    }

    private static int beside(int at, int side) {
        int x = at % WIDE + (side == 0 ? 1 : side == 1 ? -1 : 0);
        int z = at / WIDE + (side == 2 ? 1 : side == 3 ? -1 : 0);
        return x < 0 || z < 0 || x >= WIDE || z >= WIDE ? -1 : z * WIDE + x;
    }

    private double x(int at) {
        return midX - HALF + at % WIDE + 0.5;
    }

    private double z(int at) {
        return midZ - HALF + at / WIDE + 0.5;
    }

    private float ground(int at, float g) {
        double px = x(at);
        double pz = z(at);
        if (pit.missing(px, g, pz)) {
            cut = true;
            return WALL;
        }
        for (int up = 2; up >= 0; up--) {
            double n = Footing.ground(pit.world, px, g, pz, up, DEEP);
            if (!Double.isNaN(n)) {
                return (float) n;
            }
        }
        for (int up = 1; up < 3; up++) {
            if (pit.blocked(px, g + up - 0.5, pz)) {
                return WALL;
            }
        }
        return gulf(px, g, pz) ? AIR : WALL;
    }

    /** Whether there is nothing for a long way down: not only a crack. */
    private boolean gulf(double px, double g, double pz) {
        if (pit.missing(px, g - GULF, pz)) {
            cut = true;
            return false;
        }
        for (int h = 0; h <= GULF; h++) {
            if (pit.blocked(px, g - h - 0.5, pz)) {
                return false;
            }
        }
        return true;
    }

    /** Whether it is as deep a little further on as well. */
    private boolean opens(int at, int n) {
        double dx = x(n) - x(at);
        double dz = z(n) - z(at);
        return gulf(x(n) + dx, high[at], z(n) + dz) && gulf(x(n) + 2 * dx, high[at], z(n) + 2 * dz);
    }

    /** From the edges back. */
    private void works() {
        int[] way = new int[WIDE * WIDE];
        float[] cost = new float[WIDE * WIDE];
        Arrays.fill(way, -1);
        Arrays.fill(cost, Float.MAX_VALUE);
        PriorityQueue<long[]> open = new PriorityQueue<>((a, b) -> Long.compare(a[0], b[0]));
        for (int i = 0; i < to; i++) {
            int at = line[i];
            for (int side = 0; side < 4; side++) {
                int n = beside(at, side);
                if (n >= 0 && high[n] == AIR && opens(at, n)) {
                    way[at] = n;
                    cost[at] = 1;
                    open.add(new long[]{1000, at});
                    break;
                }
            }
        }
        while (!open.isEmpty()) {
            long[] top = open.poll();
            int at = (int) top[1];
            if (top[0] > (long) (cost[at] * 1000) + 1) {
                continue;
            }
            for (int side = 0; side < 4; side++) {
                int c = beside(at, side);
                if (c < 0 || Float.isNaN(high[c]) || Math.abs(high[c]) > 1e5) {
                    continue;
                }
                float up = high[at] - high[c];
                if (up > 1.05f) {
                    continue; // too high to get it over
                }
                float k = cost[at] + 1 + (up > 0.3f ? 5 : 0);
                for (int s = 0; s < 4; s++) {
                    int w = beside(c, s);
                    k += w >= 0 && (high[w] == WALL || high[w] - high[c] > 1.05f && high[w] < 1e5) ? 1.6f : 0;
                }
                if (k < cost[c] - 1e-3f) {
                    cost[c] = k;
                    way[c] = at;
                    open.add(new long[]{(long) (k * 1000), c});
                }
            }
        }
        next = way;
        dear = cost;
        walked = high.clone();
    }

    private int cell(double px, double pz) {
        int cx = (int) Math.floor(px) - midX + HALF;
        int cz = (int) Math.floor(pz) - midZ + HALF;
        return cx < 0 || cz < 0 || cx >= WIDE || cz >= WIDE ? -1 : cz * WIDE + cx;
    }

    /** For checks: how many places it walked, and from how many of them there is a way. */
    int[] knows() {
        int all = 0;
        int with = 0;
        for (int i = 0; next != null && i < next.length; i++) {
            all += Math.abs(walked[i]) < 1e5 ? 1 : 0;
            with += next[i] >= 0 ? 1 : 0;
        }
        return new int[]{all, with, cut ? 1 : 0};
    }

    /** How far it is to the edge from there for something that rolls, the hard places counted for more; a great number if it doesn't get there at all. */
    float far(double px, double py, double pz) {
        int at = next == null ? -1 : cell(px, pz);
        return at < 0 || next[at] < 0 || Math.abs(walked[at] - py) > 3 ? Float.MAX_VALUE : dear[at];
    }

    /** The way to go from there, as an angle; NaN if there is none, or nobody knows. */
    double from(double px, double py, double pz) {
        if (far(px, py, pz) == Float.MAX_VALUE) {
            return Double.NaN;
        }
        int at = cell(px, pz);
        int was = at;
        float h = walked[at];
        for (int i = 0; i < 3 && next[at] >= 0; i++) {
            was = at;
            at = next[at];
            if (high(at) - h > 0.3f) {
                break; // straight at the ledge, not past it
            }
        }
        double tx = x(at);
        double tz = z(at);
        if (walked[at] == AIR) { // and out over it
            tx += (x(at) - x(was)) * 4;
            tz += (z(at) - z(was)) * 4;
        }
        return Math.atan2(tz - pz, tx - px);
    }

    /** Whether the way from there goes over a ledge at once. */
    boolean ledge(double px, double pz) {
        int at = next == null ? -1 : cell(px, pz);
        for (int i = 0; i < 2 && at >= 0 && next[at] >= 0; i++) {
            if (high(next[at]) - walked[at] > 0.3f) {
                return true;
            }
            at = next[at];
        }
        return false;
    }

    private float high(int at) {
        return walked[at] == AIR ? -1e6f : walked[at];
    }
}
