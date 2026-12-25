package com.example.abyss.build;

import com.example.abyss.item.Item;
import com.example.abyss.world.voxel.VoxelType;

/**
 * The Folding Stair, unfolded: twenty steps from where somebody stands to what they look at. Its steps are quarter cubes like whatever is built, so whoever walks there
 * can walk on them, and it hangs by the ground its first step touches. It unfolds one step at a time ({@link Works#tick}), and stops where it meets something.
 */
public final class Stair {

    public static final int STEPS = 20;
    /** From one step to the next, in blocks, along the way it goes. */
    static final double EACH = 0.75;
    /** No steeper than this, up or down: radians. */
    private static final double STEEP = 1.06;
    private static final double WIDE = 0.63;
    /** One that goes up begins so far before their feet. */
    private static final double BEFORE = 0.42;
    /** Seconds from one step to the next as it unfolds. */
    public static final float UNFOLDS = 0.08f;
    /** With fewer than this many it isn't worth calling a stair. */
    private static final int FEWEST = 3;

    private Stair() {
    }

    /**
     * A stair from somebody's feet to a place, as far as it gets; not yet put up. If there is no way for one there, it goes up before them, or to one side.
     *
     * @param yaw  which way they look, in radians
     * @param edge whether that is the edge of something to get up on: then it ends there, and the rest of it stays folded
     * @return null if there is no room for one, or nothing under it
     */
    public static Work towards(Works works, Item item, double x, double y, double z, double toX, double toY, double toZ, double yaw, boolean edge) {
        double flat = Math.hypot(toX - x, toZ - z);
        double way = flat < 0.6 ? yaw : Math.atan2(toZ - z, toX - x);
        double up = Math.clamp(Math.atan2(toY - y, Math.max(0.3, edge ? flat - BEFORE : flat)), -STEEP, STEEP);
        int steps = edge ? Math.clamp(Math.round((toY - y) / (Math.sin(up) * EACH)), FEWEST, STEPS) : STEPS;
        Work best = null;
        int most = FEWEST - 1;
        double[][] ways = {{way, up}, {way, 0.6}, {way, STEEP}, {way + Math.PI / 2, 0.75}, {way - Math.PI / 2, 0.75}};
        for (int i = 0; i < ways.length; i++) {
            Work w = make(item, x, y, z, ways[i][0], ways[i][1]);
            int n = gets(works, w);
            // What they look at comes first, if it gets anywhere near.
            if (n > most) {
                best = w;
                most = n;
            }
            if (i == 0 && n >= Math.min(8, steps)) {
                best.wants = steps;
                break;
            }
        }
        if (best != null) {
            best.swing = 1;
            do { // the first of them may be in the ground they stand on
                best.cubes = steps(works, best, 0, ++best.swing);
            } while (best.cubes.size() < 8 && best.swing < 7);
            best.wants = best.wants == 0 ? STEPS : best.wants;
        }
        return best != null && best.cubes.size() > 0 && holds(works, best) ? best : null;
    }

    private static Work make(Item item, double x, double y, double z, double yaw, double up) {
        Work w = new Work(Work.Sort.STAIR);
        double run = Math.cos(up) * EACH;
        double rise = Math.sin(up) * EACH;
        // One that goes up begins before their feet, and any other under them.
        double from = rise > 0.12 ? BEFORE : -0.3;
        w.ax = x + Math.cos(yaw) * from;
        w.ay = y;
        w.az = z + Math.sin(yaw) * from;
        w.bx = w.ax + Math.cos(yaw) * run * STEPS;
        w.by = w.ay + rise * STEPS;
        w.bz = w.az + Math.sin(yaw) * run * STEPS;
        w.yaw = (float) yaw;
        w.shown = item;
        return w;
    }

    /** The height of a step's top. */
    private static double top(Work w, int step) {
        double rise = (w.by - w.ay) / STEPS;
        return Math.round((w.ay + (rise > 0 ? rise * (step + 1) : rise * step)) * 4) / 4.0;
    }

    /** What some of its steps are made of, wherever there is room for that. */
    static Cubes steps(Works works, Work w, int from, int to) {
        Cubes out = new Cubes();
        for (int i = from; i < to; i++) {
            step(works, w, i, out);
        }
        return out;
    }

    /** Adds one step to {@code out}. How much of it there is room for, 0 to 1. */
    private static double step(Works works, Work w, int step, Cubes out) {
        double run = Math.hypot(w.bx - w.ax, w.bz - w.az) / STEPS;
        double c = Math.cos(w.yaw);
        double s = Math.sin(w.yaw);
        double from = run * step;
        double to = from + Math.max(run, 0.5);
        int y = (int) Math.round(top(w, step) * 4) - 1;
        double mx = w.ax + c * (from + to) / 2;
        double mz = w.az + s * (from + to) / 2;
        int beside = (int) Math.round(top(w, step + (w.by > w.ay ? -1 : 1)) * 4) - 1;
        int deep = Math.max(1, y - beside + 1);
        int all = 0;
        int free = 0;
        for (int qx = (int) Math.floor((mx - 1.2) * 4); qx <= (mx + 1.2) * 4; qx++) {
            for (int qz = (int) Math.floor((mz - 1.2) * 4); qz <= (mz + 1.2) * 4; qz++) {
                double dx = (qx + 0.5) / 4 - w.ax;
                double dz = (qz + 0.5) / 4 - w.az;
                double along = dx * c + dz * s;
                double across = Math.abs(dz * c - dx * s);
                if (along < from || along >= to || across > WIDE) {
                    continue;
                }
                all++;
                if (put(works, w, out, qx, y, qz, across > WIDE - 0.25 ? VoxelType.TIMBER : (step & 1) == 0 ? VoxelType.PLANK : VoxelType.ROTWOOD)) {
                    free++;
                }
                if (across > WIDE - 0.25) {
                    // Where it meets the lower one it reaches down to that.
                    boolean joins = w.by > w.ay ? along < from + 0.36 : along > to - 0.36;
                    for (int down = 1; down < (joins ? deep : Math.min(deep, 2)); down++) {
                        put(works, w, out, qx, y - down, qz, VoxelType.TIMBER); // a string along each side holds them
                    }
                }
            }
        }
        return all == 0 ? 0 : (double) free / all;
    }

    private static boolean put(Works works, Work w, Cubes out, int x, int y, int z, VoxelType what) {
        long key = Cubes.key(x, y, z);
        if (!works.free(x, y, z) && !w.cubes.has(key)) {
            return false;
        }
        out.put(key, what.id());
        return true;
    }

    /** How many steps there is room for, from the first that isn't in the ground. */
    private static int gets(Works works, Work w) {
        int n = 0;
        boolean out = false;
        for (int i = 0; i < STEPS; i++) {
            double room = step(works, w, i, new Cubes());
            if (room >= 0.6) {
                out = true;
                n++;
            } else if (out || i > 5) {
                break;
            }
        }
        return n;
    }

    /** Whether its beginning touches something to hang by. */
    private static boolean holds(Works works, Work w) {
        for (int i = 0; i < w.cubes.size(); i++) {
            for (int side = 0; side < 6; side++) {
                long n = Works.beside(w.cubes.at.get(i), side);
                if (!w.cubes.has(n) && works.bearing(n)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** It unfolds by one step. False once it has all of them, or has come to something. */
    static boolean unfolds(Works works, Work w) {
        if (w.swing >= w.wants) {
            return false;
        }
        Cubes more = new Cubes();
        double room = step(works, w, w.swing, more);
        for (int i = 0; i < more.size(); i++) {
            long c = more.at.get(i);
            if (works.events().inTheWay((Cubes.x(c) + 0.5) / 4, (Cubes.y(c) + 0.5) / 4, (Cubes.z(c) + 0.5) / 4)) {
                return true; // it waits until they are out of the way
            }
        }
        if (room < 0.3 && w.swing > 5) {
            return false; // it has come to a wall, or to the ground there: the rest stays folded
        }
        w.swing++;
        works.reshape(w, () -> {
            for (int i = 0; i < more.size(); i++) {
                w.cubes.put(more.at.get(i), more.what.get(i));
            }
        });
        w.whole = w.cubes.size();
        return w.swing < w.wants;
    }

    /** Where the middle of a step's top is. */
    public static double[] at(Work w, int step) {
        double f = (step + 0.5) / STEPS;
        return new double[]{w.ax + (w.bx - w.ax) * f, top(w, step), w.az + (w.bz - w.az) * f};
    }

    /** It is still in the air: its next step comes so many seconds later than it would. */
    public static void waits(Work w, float seconds) {
        w.swings = -seconds;
    }

    /** How many steps of it are out. */
    public static int out(Work w) {
        return w.swing;
    }

    /** Whether there is anything of a step. */
    private static boolean shows(Work w, int step) {
        double[] at = at(w, step);
        return w.cubes.has(Cubes.key((int) Math.floor(at[0] * 4), (int) Math.round(at[1] * 4) - 1, (int) Math.floor(at[2] * 4)));
    }

    /** Whether a place is on the last step of it, or on the first: that is where it is pulled. */
    public static boolean ends(Work w, double x, double y, double z) {
        int first = 0;
        while (first < w.swing - 1 && !shows(w, first)) { // those in the ground
            first++;
        }
        int last = w.swing - 1;
        while (last > first && !shows(w, last)) {
            last--;
        }
        for (int i : new int[]{first, first + 1, last - 1, last}) {
            double[] at = at(w, Math.clamp(i, 0, STEPS - 1));
            if (Math.hypot(at[0] - x, at[2] - z) < 0.95 && Math.abs(at[1] - y) < 0.7) {
                return true;
            }
        }
        return false;
    }
}
