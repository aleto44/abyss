package com.example.abyss.mob;

import com.example.abyss.world.water.Rafts;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * What the birds of one party sit on where it comes down: faces of the rock, the tops of trees, a log, the Old One's wood. They are felt for a few at a time as the
 * party is on its way there. A bird that finds none stays in the air over the others.
 */
public final class Seats {

    /** The most of them for one party, and for how many parties at once. */
    public static final int MOST = 2400;
    public static final int ROWS = 24;
    /** From further off than this they are too small for it to matter where they are. */
    private static final double FAR = 480;

    /** For each: a place from {@link #x}, {@link #y}, {@link #z}, which way it looks if that is level; which way is out there, and how long after the first of them came down it was found, if they were there already. */
    public final float[] at = new float[MOST * 8];
    public int many;
    /** Changes with every change to them. */
    public int version;
    /** Which row of all those that are drawn is theirs. */
    public final int row;
    public double x;
    public double y;
    public double z;

    private final Wheels.Flock flock;
    private final Wheels.Site site;
    private final Random dice;
    /** Where the middle of this party's own part of the place is, from that of the place. */
    private double ox;
    private double oz;
    private int tried;
    /** Seconds since they came down, if that is seen while more places are found: whoever gets one flies down to it from then on. */
    private float late;
    private boolean anyLate;
    private long used;
    /** On what moves: how far along and across each sits, and how much over that. */
    private double[] on;

    private Seats(int row, Wheels.Flock flock, Wheels.Site site, int of, int party) {
        this.row = row;
        this.flock = flock;
        this.site = site;
        x = site.x();
        y = site.y();
        z = site.z();
        dice = new Random(flock.nr() * 7919L + site.nr() * 104729L + of * 31L + party);
        if (of > 0) {
            double a = of * 1.257 + flock.nr();
            ox = 19 * Math.cos(a);
            oz = 19 * Math.sin(a);
        }
    }

    /** All that are known, by flock, party and place. */
    static final class All {

        private final Map<Integer, Seats> known = new LinkedHashMap<>();
        private final List<Integer> rows = new ArrayList<>();
        private long frame;
        private int casts;

        All() {
            for (int i = 0; i < ROWS; i++) {
                rows.add(i);
            }
        }

        void begins() {
            frame++;
            casts = 70;
        }

        /** Those of a party that comes down somewhere, sits there or has just left; or null while there are none or nobody is near enough to see. */
        Seats of(Pit pit, Wheels.Flock f, Sweeps.Stream s, double cx, double cy, double cz, double[] home) {
            if (Deep.far(home[0] - cx, home[1] - cy, home[2] - cz) > FAR) {
                return null;
            }
            int key = ((f.nr() * 8 + s.party) * 16 + s.site.nr()) * 8 + s.of;
            Seats seats = known.get(key);
            if (seats == null) {
                if (rows.isEmpty()) {
                    Map.Entry<Integer, Seats> old = Collections.min(known.entrySet(), java.util.Comparator.comparingLong(e -> e.getValue().used));
                    if (old.getValue().used >= frame - 1) {
                        return null;
                    }
                    known.remove(old.getKey());
                    rows.add(old.getValue().row);
                }
                seats = new Seats(rows.removeLast(), f, s.site, s.of, s.party);
                known.put(key, seats);
            }
            seats.used = frame;
            seats.late = s.lands > 0 && Deep.far(home[0] - cx, home[1] - cy, home[2] - cz) < 250 ? (float) s.lands : 0;
            if (seats.anyLate && s.lands < 0) {
                seats.anyLate = false;
                for (int i = 0; i < seats.many; i++) {
                    seats.at[i * 8 + 7] = 0;
                }
                seats.version++;
            }
            seats.anyLate |= seats.late > 0;
            int want = Math.min(MOST, s.many);
            if (f.nr() == Wheels.GUEST) {
                seats.rides(pit, want);
            } else if (s.site.log() != null) {
                seats.floats(pit, s.site.log(), want);
            } else {
                while (casts > 0 && seats.many < want && seats.tried < 3000) {
                    casts--;
                    if (!seats.feels(pit, want)) {
                        break; // nothing is there yet
                    }
                }
            }
            return seats.many == 0 ? null : seats;
        }
    }

    private void put(int i, double px, double py, double pz, float yaw, float nx, float ny, float nz) {
        int k = i * 8;
        at[k] = (float) (px - x);
        at[k + 1] = (float) (py - y);
        at[k + 2] = (float) (pz - z);
        at[k + 3] = yaw;
        at[k + 4] = nx;
        at[k + 5] = ny;
        at[k + 6] = nz;
        at[k + 7] = late;
    }

    /** Which way they look here: about all of them into the wind. */
    private float looks() {
        return (float) (flock.nr() * 1.7 + dice.nextGaussian() * 0.45);
    }

    /** Feels for one more place, and puts as many there as sit on it side by side. False if the world isn't there yet. */
    private boolean feels(Pit pit, int want) {
        if (site.ny() < 0.5) {
            // On ledges and in rows along the wall.
            double side = dice.nextGaussian() * 10 + ox;
            double up = Math.round(dice.nextGaussian() * 3) * 2.4 + 0.3 * dice.nextGaussian() + oz * 0.7;
            double sx = x + site.nx() * 7 - site.nz() * side;
            double sz = z + site.nz() * 7 + site.nx() * side;
            if (pit.missing(sx, y + up, sz)) {
                return false;
            }
            tried++;
            Hold h = Hold.onto(pit, sx, y + up, sz, -site.nx(), 0, -site.nz(), 30);
            if (h != null) {
                put(many++, h.x(), h.y(), h.z(), looks(), h.nx(), h.ny(), h.nz());
                version++;
            }
            return true;
        }
        double a = dice.nextDouble() * 6.2832;
        double r = 15 * Math.pow(dice.nextDouble(), 0.62);
        double sx = Math.floor(x + ox + Math.cos(a) * r);
        double sz = Math.floor(z + oz + Math.sin(a) * r);
        if (pit.missing(sx + 0.5, y + 16, sz + 0.5)) {
            return false;
        }
        tried++;
        Hold h = Hold.onto(pit, sx + 0.5, y + 16, sz + 0.5, 0, -1, 0, 60);
        if (h != null) {
            // As many as there is room for on a block, none of them in line with the others.
            int room = 1 + dice.nextInt(4);
            for (int i = 0; i < room && many < want; i++) {
                put(many++, sx + 0.25 + 0.5 * (i % 2) + 0.2 * (dice.nextDouble() - 0.5), h.y(), sz + 0.25 + 0.5 * (i / 2 ^ i % 2) + 0.2 * (dice.nextDouble() - 0.5), looks(), 0, 1, 0);
            }
            version++;
        }
        return true;
    }

    /** In rows along a log, wherever that has got to. */
    private void floats(Pit pit, Rafts.Log log, int want) {
        int rows = 7;
        if (on == null) {
            int along = (int) (0.9 * log.length() / 0.36);
            List<Integer> all = new ArrayList<>();
            for (int i = 0; i < along * rows; i++) {
                all.add(i);
            }
            Collections.shuffle(all, dice);
            on = new double[Math.min(want, all.size()) * 4];
            for (int i = 0; i < on.length / 4; i++) {
                int n = all.get(i);
                on[i * 4] = n % rows;
                on[i * 4 + 1] = Math.clamp((n / rows + 0.6 * dice.nextDouble()) / along, 0, 1);
                on[i * 4 + 2] = looks();
            }
        }
        double[][] ends = new double[rows * 2][4];
        for (int i = 0; i < rows * 2; i++) {
            double b = (i / 2 - rows / 2) * 0.19 * log.radius();
            if (!pit.ground().place(log, (i % 2 - 0.5) * 0.9 * log.length(), b, 0.05, pit.keeper.seconds(), ends[i])) {
                many = 0;
                return;
            }
        }
        double[] middle = ends[rows / 2 * 2];
        x = middle[0];
        y = middle[1];
        z = middle[2];
        many = on.length / 4;
        for (int i = 0; i < many; i++) {
            int row = (int) on[i * 4];
            double u = on[i * 4 + 1];
            double[] p = ends[row * 2];
            double[] q = ends[row * 2 + 1];
            put(i, p[0] + (q[0] - p[0]) * u, p[1] + (q[1] - p[1]) * u, p[2] + (q[2] - p[2]) * u, (float) on[i * 4 + 2], 0, 1, 0);
        }
        version++;
    }

    /** In the trees on the Old One's back, as it goes. */
    private void rides(Pit pit, int want) {
        Mob host = null;
        for (Mob m : pit.mobs()) {
            host = m instanceof OldOne ? m : host;
        }
        if (host == null) {
            many = 0;
            return;
        }
        int all = Math.min(want, 700);
        if (on == null) {
            on = new double[all * 4];
        }
        for (int n = 0; tried < all && n < 60; n++, tried++) {
            double[] perch = Grove.perch(dice);
            on[tried * 4] = perch[0];
            on[tried * 4 + 1] = perch[2];
            on[tried * 4 + 2] = perch[1];
            on[tried * 4 + 3] = looks();
        }
        double[] p = new double[4];
        many = 0;
        for (int i = 0; i < Math.min(tried, all); i++) {
            if (pit.ground().place(host, on[i * 4], on[i * 4 + 1], 0.05, pit.keeper.seconds(), p)) {
                if (many == 0) {
                    x = p[0];
                    y = p[1];
                    z = p[2];
                }
                put(many++, p[0], p[1] + on[i * 4 + 2], p[2], (float) on[i * 4 + 3], 0, 1, 0);
            }
        }
        version++;
    }

    /** How far the nearest of some of them is from somebody. */
    double near(double px, double py, double pz) {
        double least = 1e9;
        for (int i = 0; i < many; i += 7) {
            least = Math.min(least, Deep.far(at[i * 8] + x - px, at[i * 8 + 1] + y - py, at[i * 8 + 2] + z - pz));
        }
        return least;
    }

    @Override
    public String toString() {
        return many + " seats at " + Arrays.toString(new double[]{x, y, z});
    }
}
