package com.example.abyss.mob;

/** Where somebody has been, step by step, as it can be smelt: the last {@value #MOST} steps, up to a quarter of an hour back. Steps are numbered from the first. */
final class Trail {

    private static final int MOST = 3000;
    static final double LASTS = 900;
    private static final double APART = 1.25;

    record Step(double x, double y, double z, double age, Quarry.Way way) {
    }

    final Quarry of;
    private final Step[] steps = new Step[MOST];
    private long count;
    private double since = Double.NaN;

    Trail(Quarry of) {
        this.of = of;
    }

    void tick(double age) {
        if (!of.there() || !of.leavesTrail()) {
            return;
        }
        Step last = count == 0 ? null : at(count - 1);
        double x = of.x();
        double y = of.y();
        double z = of.z();
        if (last != null) {
            double dx = x - last.x;
            double dy = y - last.y;
            double dz = z - last.z;
            if (dx * dx + dy * dy + dz * dz < APART * APART) {
                return;
            }
        }
        if (of.way() == Quarry.Way.AIR) {
            return; // nothing is left in the air; the gap tells
        }
        if (Double.isNaN(since)) {
            since = age;
        }
        steps[(int) (count++ % MOST)] = new Step(x, y, z, age, of.way());
    }

    /** One of them, or null if it isn't made yet or long gone. */
    Step at(long nr) {
        return nr < 0 || nr >= count || nr < count - MOST ? null : steps[(int) (nr % MOST)];
    }

    long count() {
        return count;
    }

    /** For how many seconds they have been about. */
    double long_() {
        return count == 0 ? 0 : at(count - 1).age - since;
    }

    /** The number of the one nearest to a place that is no older than so many seconds, or -1. */
    long nearest(double x, double y, double z, double within, double age, double old) {
        long best = -1;
        double least = within * within;
        for (long i = count - 1; i >= Math.max(0, count - MOST); i--) {
            Step s = at(i);
            if (age - s.age > Math.min(old, LASTS)) {
                break;
            }
            double dx = s.x - x;
            double dy = (s.y - y) * 1.5;
            double dz = s.z - z;
            double d = dx * dx + dy * dy + dz * dz;
            if (d < least) {
                least = d;
                best = i;
            }
        }
        return best;
    }

    void forget() {
        count = 0;
        since = Double.NaN;
    }
}
