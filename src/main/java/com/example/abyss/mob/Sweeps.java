package com.example.abyss.mob;

import com.example.abyss.life.Sculpt;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ShaftLight;
import com.example.abyss.world.gen.gardens.Floaters;
import com.example.abyss.world.gen.gardens.GardensShape;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import java.util.ArrayList;
import java.util.List;

/**
 * The Sweeps: small dark birds in their tens of thousands, that ride the breath up the shaft and down again. They sit on the wall until just before the wind changes,
 * and then all of them leave within half a minute, one after the other, along one way. In the Throat and right above it the out-breath is no wind for a bird: there they
 * cling to the wall while it blows with all it has, and let what is left of it carry them up. That way, and where on it each of them is, is a formula of the clock: what
 * draws them ({@code render/SwarmRenderer}) and what they do to somebody who stands in it go by the same one.
 */
public final class Sweeps {

    /** Places a way is given by. */
    public static final int POINTS = 32;
    /** Seconds it takes until the last of them has left, and so also how long they pour past anything. */
    private static final float LEAVES = 30;
    /** Seconds before the wind changes that the first are off. */
    private static final float EARLY = 9;
    private static final double SPEED = 19;
    /** Seconds after the eruption that those leave who sit out the worst of it, in how many they all have, and how long it takes them at the most: before it goes down again they are there. */
    private static final double LATE = 72;
    private static final float LATE_LEAVES = 22;
    private static final double LATE_FLIES = 44;
    /** When they go out over the island, and come back in. */
    private static final double DUSK = 20.3;
    private static final double DAWN = 4.9;

    /** Where each flock sits: how deep below, how high above, and how near the wall they keep on their way. */
    private record Flock(double low, double high, double off, double wide, int many) {
    }

    private static final List<Flock> FLOCKS = List.of(
            new Flock(-705, -64, 46, 24, 20000),
            new Flock(-1455, -850, 40, 22, 16000),
            new Flock(-2440, -1590, 52, 24, 16000),
            new Flock(-3960, -2570, 24, 15, 18000),
            new Flock(-7130, -6660, 60, 22, 9000),
            new Flock(-11240, -10360, 17, 11, 9000));

    /** One flight of a flock. */
    public static final class Stream {
        /** The way: x, y, z, and how far from it they spread. */
        public final float[] way = new float[POINTS * 4];
        /** Seconds since the first of them left, and in how many all have. */
        public double since;
        public float leaves = LEAVES;
        /** Seconds one is on its way; round and round if it is a round. */
        public float flies;
        public boolean round;
        /** Seconds since the first of them left the round again, below 0 before that. */
        public double over = -1;
        public int many;
        public int seed;
        /** Which party of its flock it is; and if it sits somewhere, or is about to: where, which part of that is its own, for how long it has come down there and been off again. */
        public int party;
        Wheels.Site site;
        int of;
        double lands = -1;
        double off = -1;
        /** Whether they keep to their places in the flock whichever way that goes; not so if they pour along a way that is there before them. */
        public boolean loose;
        /** Seconds since this was worked out: they have flown on that far along it. */
        public double flown;
        /** What they sit on; null while that isn't known, or nobody is near. */
        public Seats seats;

        /** They fly on along the way as it is. */
        void flown(double seconds) {
            double more = seconds - flown;
            flown = seconds;
            since += more;
            lands += site == null ? 0 : more;
            off += site == null ? 0 : more;
        }

        /** Seconds since the first of them came down, and since the first were off again. */
        public double landed() {
            return lands;
        }

        public double up() {
            return off;
        }

        /** Whether they sit just now, all that are going to. */
        boolean sits() {
            return site != null && lands > 1 && off < 0;
        }

        /** Which part of the way one is at that left as the o-th of all, 0 to 1; NaN when it isn't on it. */
        public double at(double o) {
            double t = since - o * leaves;
            if (t < 0 || round && over - o * leaves > 0 || !round && t > flies) {
                return Double.NaN;
            }
            return round ? t / flies % 1 : t / flies;
        }

        void place(double u, double[] out) {
            double s = Math.clamp(u, 0, 1) * (POINTS - 1);
            int i = Math.min(POINTS - 2, (int) s);
            double f = s - i;
            for (int k = 0; k < 4; k++) {
                double a = way[(round && i == 0 ? POINTS - 2 : Math.max(0, i - 1)) * 4 + k];
                double b = way[i * 4 + k];
                double c = way[(i + 1) * 4 + k];
                double d = way[(round && i == POINTS - 2 ? 1 : Math.min(POINTS - 1, i + 2)) * 4 + k];
                out[k] = b + 0.5 * f * (c - a + f * (2 * a - 5 * b + 4 * c - d + f * (3 * (b - c) + d - a)));
            }
        }

        private double length() {
            double l = 0;
            for (int i = 1; i < POINTS; i++) {
                l += Deep.far(way[i * 4] - way[i * 4 - 4], way[i * 4 + 1] - way[i * 4 - 3], way[i * 4 + 2] - way[i * 4 - 2]);
            }
            return l;
        }
    }

    /** Where a flock sits just now, and which share of it has already left. */
    record Roost(int flock, double x, double y, double z, double angle, boolean high, double gone, double back) {
    }

    private final long seed;
    /** When something put a flock up, by its number. */
    private final double[] startled = new double[FLOCKS.size()];

    private final IslandShape island;
    private final GardensShape hall;
    /** What floats in the hall, that they go round. */
    private final List<Floaters.Island> islands;
    /** The ways of the last few flights: they stay the same for as long as one lasts. */
    private final java.util.Map<Long, float[]> ways = new java.util.concurrent.ConcurrentHashMap<>();
    /** The leg whose ways are known already, or being worked out. */
    private long known = Long.MIN_VALUE;

    Sweeps(long seed) {
        this.seed = seed;
        island = new IslandShape(seed);
        hall = new GardensShape(seed, island);
        islands = new Floaters(seed).islands(8, 400);
        java.util.Arrays.fill(startled, -1e9);
    }

    private double dice(long a, long b, int about) {
        return new Home(0, Home.Kind.GOATS, 0, 0, 0, 0, seed * 31 + a * 7919 + b * 104729).dice(about);
    }

    private double angle(int k, boolean high) {
        return dice(k, high ? 1 : 0, 3) * 2 * Math.PI;
    }

    /** How far out the wall is at a height, in one direction. */
    double radius(double y, double angle) {
        float dx = (float) Math.cos(angle);
        float dz = (float) Math.sin(angle);
        return switch (Layer.forY((int) y)) {
            case SURFACE, THE_EDGE, FOREST_DEPTHS -> ledges(y, (float) angle, dx, dz);
            case HANGING_GARDENS -> hall.wallRadius((int) y, dx, dz, island.pitRadius(dx, dz));
            case THE_THROAT -> ThroatGenerator.wallAt((int) y, (float) angle);
            default -> ShaftLight.radius((float) y);
        };
    }

    /** On the Edge and in the forest the ledges reach out from the wall, and what grows on them stands on those. */
    private double ledges(double y, float angle, float dx, float dz) {
        float p = island.pitRadius(dx, dz);
        double r = IslandShape.wallRadius((int) y, p);
        float[] out = new float[2];
        for (int k = 0; k < IslandShape.LEDGES; k++) {
            if (Math.abs(IslandShape.ledgeLevel(k) - y) > 90) {
                continue;
            }
            island.ledge(k, (float) Math.IEEEremainder(angle, 2 * Math.PI), dx, dz, p, out);
            if (out[0] > 0 && y < out[1] + 34 && y > out[1] - 42) {
                r = Math.min(r, IslandShape.wallRadius((int) out[1], p) - out[0] - 4);
            }
        }
        return r;
    }

    private static long key(int k, long n, boolean up, boolean out) {
        return (n * 2 + (up ? 1 : 0)) * 16 + k * 2L + (out ? 1 : 0);
    }

    /** Their way from one place on the wall to the other, on the n-th breath. */
    Stream flight(int k, long n, boolean up, boolean out) {
        Flock f = FLOCKS.get(k);
        Stream s = new Stream();
        long key = key(k, n, up, out);
        float[] known = ways.get(key);
        if (known != null) {
            System.arraycopy(known, 0, s.way, 0, known.length);
            s.many = f.many;
            s.seed = k;
            paced(s, k, up);
            return s;
        }
        double from = angle(k, !up);
        double to = angle(k, up);
        double d = Math.IEEEremainder(to - from, 2 * Math.PI) + (dice(k, n, up ? 5 : 6) < 0.45 ? 0 : dice(k, n, 7) < 0.5 ? 2 * Math.PI : -2 * Math.PI);
        double wave = dice(k, n, 8) * 6.28;
        for (int i = 0; i < POINTS; i++) {
            double u = i / (POINTS - 1.0);
            double y = up ? f.low + (f.high - f.low) * u : f.high + (f.low - f.high) * u;
            double off = Math.min(1, Math.min(u, 1 - u) * 7);
            off = off * off * (3 - 2 * off);
            double a = from + d * u + 0.12 * Math.sin(u * 7 + wave * 2);
            double r = radius(y, a) - 1 - off * f.off * (1 + 0.35 * Math.sin(u * 9 + wave));
            set(s, i, Math.cos(a) * r, y + 9 * Math.sin(u * 13 + wave), Math.sin(a) * r, f.wide * (0.75 + 0.35 * off + 0.2 * Math.sin(u * 17 + wave)));
        }
        if (out) {
            // Not to the wall but over the rim, on to their round there.
            double[] on = new double[4];
            Stream round = round();
            for (int i = POINTS - 9; i < POINTS; i++) {
                double e = (i - POINTS + 9) / 8.0;
                int o = i * 4;
                double b = Math.pow(e, 0.8);
                round.place(0, on);
                double y = s.way[o + 1] + (on[1] - s.way[o + 1]) * b;
                double a = Math.atan2(s.way[o + 2], s.way[o]);
                double r = Math.hypot(s.way[o], s.way[o + 2]) * (1 - 0.25 * e);
                double w = Math.max(0, (e - 0.5) * 2);
                w = w * w * (3 - 2 * w);
                set(s, i, Math.cos(a) * r * (1 - w) + on[0] * w, y, Math.sin(a) * r * (1 - w) + on[2] * w, f.wide);
            }
        }
        if (k == 1 || k == 2) {
            round(s, f.wide);
        }
        if (ways.size() > 40) {
            ways.keySet().removeIf(o -> Math.abs(o / 16 - key / 16) > 14); // a night still asks for its evening's
        }
        ways.put(key, s.way.clone());
        s.many = f.many;
        s.seed = k;
        paced(s, k, up);
        return s;
    }

    /** Bends their way round what floats in it. */
    private void round(Stream s, double wide) {
        double[] p = new double[4];
        for (int pass = 0; pass < 3; pass++) {
            for (Floaters.Island i : islands) {
                double deep = 8 + i.radius() * 0.8;
                for (int n = 1; n < POINTS - 2; n++) {
                    for (double part = 0; part < 1; part += 0.2) {
                        s.place((n + part) / (POINTS - 1), p);
                        double dy = p[1] - (i.top() - deep / 2);
                        double d = Math.hypot(p[0] - i.x(), p[2] - i.z());
                        double least = i.radius() * 1.2 + wide * 0.9 + 4;
                        if (Math.abs(dy) > deep / 2 + 14 + wide * 0.7 || d >= least) {
                            continue;
                        }
                        // To the side it is on already, towards the middle rather than into the wall.
                        double ox = (p[0] - i.x()) / Math.max(1, d) - p[0] / Math.max(1, Math.hypot(p[0], p[2])) * 0.4;
                        double oz = (p[2] - i.z()) / Math.max(1, d) - p[2] / Math.max(1, Math.hypot(p[0], p[2])) * 0.4;
                        double l = Math.max(0.01, Math.hypot(ox, oz));
                        for (int e = 0; e < 2; e++) {
                            double share = (e == 0 ? 1 - part : part) * (least - d);
                            s.way[(n + e) * 4] += (float) (ox / l * share);
                            s.way[(n + e) * 4 + 2] += (float) (oz / l * share);
                        }
                    }
                }
            }
        }
    }

    /** What they fly over the island at night: round the mouth of the shaft, wide and never quite the same. */
    private Stream round() {
        Stream s = new Stream();
        Flock f = FLOCKS.getFirst();
        double r = ShaftLight.radius(-30);
        double from = angle(0, true);
        for (int i = 0; i < POINTS; i++) {
            double u = i / (POINTS - 1.0);
            double a = from + u * 4 * Math.PI;
            double far = r * (0.62 + 0.3 * Math.sin(u * 2 * Math.PI + 1) * Math.cos(u * 6 * Math.PI));
            set(s, i, Math.cos(a) * far, 74 + 34 * Math.sin(u * 4 * Math.PI) + 14 * Math.cos(u * 6 * Math.PI), Math.sin(a) * far, f.wide * 1.2);
        }
        s.round = true;
        s.many = f.many;
        s.flies = (float) (s.length() / SPEED);
        return s;
    }

    private static void set(Stream s, int i, double x, double y, double z, double wide) {
        s.way[i * 4] = (float) x;
        s.way[i * 4 + 1] = (float) y;
        s.way[i * 4 + 2] = (float) z;
        s.way[i * 4 + 3] = (float) wide;
    }

    /** One that turns from its way back to where it came from. */
    private static Stream back(Stream there) {
        Stream s = new Stream();
        for (int i = 0; i < POINTS; i++) {
            System.arraycopy(there.way, (POINTS - 1 - i) * 4, s.way, i * 4, 4);
        }
        s.many = there.many;
        s.seed = there.seed;
        s.flies = there.flies;
        return s;
    }

    /** Whether a flock sits out the worst of the out-breath: what of its way is in the Throat, or in the jet over it. */
    private static boolean late(int k) {
        Flock f = FLOCKS.get(k);
        return f.low < ThroatGenerator.TOP + 110 && f.high > ThroatGenerator.BOTTOM;
    }

    /** The same as {@link #leg(double)} for one flock, and {@link #left(long)}. */
    private static long leg(int k, double age) {
        long leg = leg(age);
        return age < left(k, leg) ? leg - 1 : leg;
    }

    private static double left(int k, long leg) {
        return late(k) && Math.floorMod(leg, 2L) == 0 ? leg * (Breath.PERIOD / 2.0) + LATE : left(leg);
    }

    /** How long they take on a way, and in how many seconds all are off. */
    private static void paced(Stream s, int k, boolean up) {
        boolean late = up && late(k);
        s.flies = (float) Math.min(late ? LATE_FLIES : 84, s.length() / SPEED);
        s.leaves = late ? LATE_LEAVES : LEAVES;
    }

    /** When, in the world's seconds, they last left before a moment: up on even numbers, down on odd ones. */
    private static long leg(double age) {
        double p = (age + EARLY) / (Breath.PERIOD / 2);
        return (long) Math.floor(p);
    }

    private static double left(long leg) {
        return leg * (Breath.PERIOD / 2.0) - EARLY;
    }

    private static boolean out(double hour) {
        return hour >= DUSK || hour < DAWN;
    }

    /** Finds the ways of everybody who flies on a leg. */
    private void ways(long leg) {
        boolean up = Math.floorMod(leg, 2L) == 0;
        for (int k = 0; k < FLOCKS.size(); k++) {
            flight(k, Math.floorDiv(leg, 2L), up, false);
        }
        if (up) {
            flight(0, Math.floorDiv(leg, 2L), true, true);
        }
    }

    /** Whether all the ways of a leg are known. */
    boolean knows(long leg) {
        boolean up = Math.floorMod(leg, 2L) == 0;
        long n = Math.floorDiv(leg, 2L);
        return java.util.stream.IntStream.range(0, FLOCKS.size()).allMatch(k -> ways.containsKey(key(k, n, up, false))) && (!up || ways.containsKey(key(0, n, true, true)));
    }

    /** Everything of them that flies just now. @param age the world's seconds, @param now its time of day in seconds */
    public List<Stream> flying(double age, double now) {
        long next = leg(age) + 1;
        if (known != next) {
            // A way takes some milliseconds to find, and all of them set out at the same moment: so it is known a breath ahead.
            known = next;
            Thread.ofPlatform().name("sweeps").daemon().priority(Thread.MIN_PRIORITY).start(() -> ways(next));
        }
        List<Stream> all = new ArrayList<>(4);
        for (int k = 0; k < FLOCKS.size(); k++) {
            long leg = leg(k, age);
            double since = age - left(k, leg);
            boolean up = leg % 2 == 0;
            if (k == 0) {
                island(all, age, now, leg);
            } else if (since < LEAVES + 84) {
                Stream s = flight(k, leg / 2, up, false);
                s.since = since;
                if (since < s.leaves + s.flies) {
                    all.add(s);
                }
            }
            double risen = age - startled[k];
            if (risen >= 0 && risen < 60) {
                Stream s = flurry(k, sits(k, startled[k], now - risen));
                s.since = risen;
                if (risen < s.leaves + s.flies) {
                    all.add(s);
                }
            }
        }
        return all;
    }

    /** The night that is, or was just now: when they left for it, when their round began, and when the first of them turned home again; null by day. */
    private double[] night(double age, double now) {
        long first = leg(age);
        first -= Math.floorMod(first, 2L);
        if (!out(hour(first, age, now))) {
            first -= 2;
            if (!out(hour(first, age, now))) {
                return null;
            }
        }
        while (out(hour(first - 2, age, now))) {
            first -= 2;
        }
        Stream round = round();
        double begun = left(first) + flight(0, first / 2, true, true).flies;
        double morning = age + Math.IEEEremainder((DAWN - Day.hourOf(now)) * Day.HOUR, Day.LENGTH);
        double ends = begun + Math.max(1, Math.ceil((morning - begun) / round.flies)) * round.flies;
        return new double[]{first, left(first), begun, ends};
    }

    private static double hour(long leg, double age, double now) {
        return Day.hourOf(now - (age - left(leg)));
    }

    /** Whether the topmost flock flies like the others on a leg: not in a night, nor on the first breath after it. */
    private static boolean flies(long leg, double age, double now) {
        return leg % 2 == 0 ? !out(hour(leg - 2, age, now)) : !out(hour(leg - 1, age, now)) && !out(hour(leg - 3, age, now));
    }

    /** The topmost: by day like the others, at dusk out over the rim, and in again in the morning. */
    private void island(List<Stream> all, double age, double now, long leg) {
        if (flies(leg, age, now)) {
            boolean up = leg % 2 == 0;
            Stream s = flight(0, Math.floorDiv(leg, 2), up, up && out(hour(leg, age, now)));
            s.since = age - left(leg);
            if (s.since < LEAVES + s.flies) {
                all.add(s);
            }
        }
        double[] night = night(age, now);
        if (night == null) {
            return;
        }
        Stream round = round();
        round.since = age - night[2];
        round.over = age - night[3];
        if (round.since > 0 && round.over < LEAVES) {
            all.add(round);
        }
        if (round.over > 0) {
            Stream home = back(flight(0, (long) night[0] / 2, true, true));
            home.since = round.over;
            if (home.since < LEAVES + home.flies) {
                all.add(home);
            }
        }
    }

    /** Something frightened them off the wall: all at once, round, and back again. */
    private Stream flurry(int k, Roost at) {
        Flock f = FLOCKS.get(k);
        Stream s = new Stream();
        double r = radius(at.y, at.angle);
        double far = Math.min(r * 0.75, 90);
        for (int i = 0; i < POINTS; i++) {
            double u = i / (POINTS - 1.0);
            double a = u * 4 * Math.PI;
            double o = far * (0.5 - 0.5 * Math.cos(a));
            double out = Math.sin(Math.PI * u);
            double px = Math.cos(at.angle) * (r - 1 - o) - Math.sin(at.angle) * far * 0.6 * Math.sin(a) * out;
            double pz = Math.sin(at.angle) * (r - 1 - o) + Math.cos(at.angle) * far * 0.6 * Math.sin(a) * out;
            set(s, i, px, at.y + 26 * out * Math.sin(u * 9 + k), pz, f.wide * (0.7 + 0.5 * out));
        }
        s.leaves = 5;
        s.many = f.many;
        s.seed = k;
        s.flies = (float) (s.length() / (SPEED * 0.9));
        return s;
    }

    /** Where the k-th flock sits, or last sat. */
    Roost sits(int k, double age, double now) {
        Flock f = FLOCKS.get(k);
        long leg = leg(k, age);
        double since = age - left(k, leg);
        boolean up = leg % 2 == 0;
        double leaves = up && late(k) ? LATE_LEAVES : LEAVES;
        double there = up && late(k) ? 42 : 60; // when the first are where they go
        boolean high = up == since > there - 8;
        double y = high ? f.high : f.low;
        double a = angle(k, high);
        double r = radius(y, a) - 1;
        // Of those that sit here: which share left already, and which came.
        double gone = high == up ? 0 : Math.clamp(since / leaves, 0, 1);
        double back = high == up ? Math.clamp((since - there) / leaves, 0, 1) : 1;
        if (k == 0) {
            double[] night = night(age, now);
            if (night != null && age > night[1]) {
                high = false;
                gone = age < night[3] + 60 ? Math.clamp((age - night[1]) / LEAVES, 0, 1) : 0;
                back = age < night[3] ? 1 : Math.clamp((age - night[3] - 60) / LEAVES, 0, 1);
                y = f.low;
                a = angle(k, false);
                r = radius(y, a) - 1;
            }
        }
        double risen = age - startled[k];
        if (risen >= 0 && risen < 50) {
            gone = 1;
        }
        return new Roost(k, Math.cos(a) * r, y, Math.sin(a) * r, a, high, gone, back);
    }

    int nearest(double y) {
        int best = 0;
        for (int k = 0; k < FLOCKS.size(); k++) {
            Flock f = FLOCKS.get(k);
            best = Math.abs((f.low + f.high) / 2 - y) < Math.abs((FLOCKS.get(best).low + FLOCKS.get(best).high) / 2 - y) ? k : best;
        }
        return best;
    }

    /** Where they sit that are near a height. */
    List<Roost> roosts(double y, double within, double age, double now) {
        List<Roost> out = new ArrayList<>(2);
        for (int k = 0; k < FLOCKS.size(); k++) {
            Roost r = sits(k, age, now);
            if (Math.abs(r.y - y) < within) {
                out.add(r);
            }
        }
        return out;
    }

    /** A blast: whoever sits within hearing of it is off, if it isn't flying as it is. */
    void blast(double x, double y, double z, double age, double now) {
        for (Roost r : roosts(y, 260, age, now)) {
            if (r.gone < 0.1 && r.back > 0.9 && Deep.far(r.x - x, r.y - y, r.z - z) < 380) {
                startled[r.flock] = age;
            }
        }
    }

    /**
     * How thick they fly at a place, 0 to 1, and which way.
     *
     * @param to x, y and z they fly in blocks a second, and where the middle of them is
     */
    static double thick(List<Stream> flying, double x, double y, double z, double[] to) {
        double most = 0;
        double[] p = new double[4];
        double[] q = new double[4];
        for (Stream s : flying) {
            double u = near(s, x, y, z);
            s.place(u, p);
            double d = Deep.far(p[0] - x, p[1] - y, p[2] - z);
            if (d > p[3] * 1.15) {
                continue;
            }
            // Somebody has to be just there: the o-th of them.
            double o = s.round ? (((s.since / s.flies - u) % 1 + 1) % 1) * s.flies / s.leaves : (s.since - u * s.flies) / s.leaves;
            if (o < 0 || o > 1 || Double.isNaN(s.at(o))) {
                continue;
            }
            double k = (s.sits() ? 0.15 : 1) * (1 - Math.pow(d / Math.max(0.1, p[3] * 1.15), 3)) * Math.min(1, Math.min(o, 1 - o) * 7);
            if (k > most) {
                most = k;
                s.place(Math.min(1, u + 0.01), q);
                double l = Math.max(1e-3, Deep.far(q[0] - p[0], q[1] - p[1], q[2] - p[2]));
                for (int i = 0; i < 3; i++) {
                    to[i] = (q[i] - p[i]) / l * SPEED;
                    to[i + 3] = p[i];
                }
            }
        }
        return most;
    }

    /** The part of a way that is nearest to a place. */
    static double near(Stream s, double x, double y, double z) {
        double best = 0;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < POINTS - 1; i++) {
            int o = i * 4;
            double ax = s.way[o];
            double ay = s.way[o + 1];
            double az = s.way[o + 2];
            double dx = s.way[o + 4] - ax;
            double dy = s.way[o + 5] - ay;
            double dz = s.way[o + 6] - az;
            double t = Math.clamp(((x - ax) * dx + (y - ay) * dy + (z - az) * dz) / Math.max(1e-6, dx * dx + dy * dy + dz * dz), 0, 1);
            double d = Deep.far(ax + dx * t - x, ay + dy * t - y, az + dz * t - z);
            if (d < least) {
                least = d;
                best = (i + t) / (POINTS - 1);
            }
        }
        return best;
    }

    /** One that sits: its body along the wall, head up. */
    static final Anatomy BIRD = bird();

    private static Anatomy bird() {
        Anatomy.Draft d = new Anatomy.Draft();
        d.joint(-1, Hurtable.TRUNK, com.example.abyss.life.Hide.FEATHERS, 0, 0, 0);
        d.put(Sculpt.rod(0, 2.4f, 1, 0, -2.4f, 1.6f, 1.5f, 1), 0x3a3a40).put(Sculpt.ball(0, 1.4f, 2.6f, 0.9f), 0xefe3c8);
        d.put(Sculpt.rod(1.2f, 1.5f, 1, 0.7f, -4.2f, 0.7f, 0.7f, 0.4f), 0x565458).put(Sculpt.rod(-1.2f, 1.5f, 1, -0.7f, -4.2f, 0.7f, 0.7f, 0.4f), 0x565458);
        return d.done(ThroatBodies.CUBE);
    }

    /** Deeper than this there are none. */
    static boolean below(double y) {
        return y < Layer.THE_DRAIN.getYEnd() - 50;
    }
}
