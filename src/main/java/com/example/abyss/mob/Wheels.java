package com.example.abyss.mob;

import com.example.abyss.world.air.Day;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.roots.RootedForest;
import com.example.abyss.world.gen.splinters.SplintersShape;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import com.example.abyss.world.water.OceaniaSea;
import com.example.abyss.world.water.Rafts;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * The Sweeps that don't ride up and down with the breath but stay: in the Throat, over the land under the clouds and over the sea, each flock about a place it sleeps
 * at, a wall, a crag, a raft of logs, and one of them in the Old One's wood.
 * <p>
 * A flock is a handful of parties. For a while they fly as one; then this party goes off to sit on a crag, that one wheels about by itself, another stays. They come
 * back one after the other, or they don't until evening; and now and then all of them come down together, and the air is empty. Whoever walks up to one that sits puts
 * it up. In the Throat they go by the breath: all are down on the wall before it blows hard, and hold on there until the worst of it is over. Before dusk all are together, high up, and then they pour down to where they sleep. In the clouds it is too cold for them: there they only come through.
 * <p>
 * Like the others they are a formula of the clock. Their way is the place they have been at in the last few seconds and will be in the next: every bird is a little
 * behind the one before it. What a single bird does besides, straggling, sitting, hopping about, is with whatever draws them ({@code render/SwarmRenderer}).
 */
final class Wheels {

    /** Where the numbers of these flocks begin. */
    static final int FIRST = 20;
    /** The one that sleeps on the Old One. */
    static final int GUEST = FIRST;
    static final int COMING = FIRST + 90;

    /**
     * A flock: where it sleeps, how high over that the middle of its wheeling is and how far up and down it goes, how far out it goes and how far it strays, how long
     * it is drawn out, in seconds, and how thick.
     *
     * @param log   the log it sleeps on, or null
     * @param sites where they come down by day
     */
    record Flock(int nr, double x, double y, double z, double up, double high, double far, double strays, float late, double wide, int many, Rafts.Log log, List<Site> sites) {
    }

    /**
     * Somewhere to sit: about where, and which way is out of it, which on the level is up.
     *
     * @param log what floats there, or null
     */
    record Site(int nr, double x, double y, double z, double nx, double ny, double nz, Rafts.Log log) {
    }

    /** What share of a flock each of its parties is. */
    static final float[] PARTIES = {0.30f, 0.22f, 0.17f, 0.13f, 0.10f, 0.08f};
    /** How long it takes from being together to being together again, in seconds; how long a party is on its way to somewhere, and back. */
    static final double ROUND = 300;
    private static final double GOES = 15;
    private static final double GOES_FAR = 64;

    /** Where it gets too cold for them, on what reaches up from below the clouds. */
    private static final double TOO_HIGH = Layer.CLOUD_FLOOR.getYEnd() + 800;

    private final long seed;
    private final CompletableFuture<List<Flock>> flocks;
    /** What frightened each lately, the last of it at the end: which way it flinches from that, and when. A new one takes nothing back of those before it. */
    private final java.util.Map<Integer, List<double[]>> scares = new java.util.concurrent.ConcurrentHashMap<>();
    /** Where the Old One is at an age of the world, x and z; or null while that isn't known. */
    java.util.function.DoubleFunction<double[]> old = a -> null;
    /** What time it is on the sea at an age of the world: the tide carries the logs they sit on. */
    java.util.function.DoubleUnaryOperator sea = a -> a;

    Wheels(long seed) {
        this.seed = seed;
        flocks = CompletableFuture.supplyAsync(this::settle);
    }

    private double dice(int nr, int about) {
        return new Home(0, Home.Kind.TERNS, 0, 0, 0, 0, seed * 131 + nr * 7919L).dice(about);
    }

    private List<Flock> settle() {
        List<Flock> out = new ArrayList<>();
        int nr = GUEST;
        out.add(new Flock(nr++, 0, OceaniaSea.LEVEL + 14, 0, 56, 20, 66, 40, 7, 13, 6000, null, List.of(level(0, 0, 0), level(1, 0, 0), level(2, 0, 0))));
        for (int i = 0; i < 4; i++) { // the Throat, one over the other
            double y = Layer.THE_THROAT.getYStart() - 190 - i * 350 - 60 * dice(nr, 1);
            double a = dice(nr, 2) * 6.283;
            double r = ThroatGenerator.wallAt((int) y, (float) a) - 1;
            double least = r;
            for (int k = 0; k < 24 * 5; k++) {
                least = Math.min(least, ThroatGenerator.wallAt((int) y - 80 + k / 24 * 40, (float) (k % 24 * Math.PI / 12)));
            }
            List<Site> sites = new ArrayList<>();
            for (int k = 0; k < 9; k++) {
                double b = a + 0.6 + k * 0.62 + 0.4 * dice(nr, 40 + k);
                double sy = y - 52 + 100 * dice(nr, 50 + k);
                double sr = ThroatGenerator.wallAt((int) sy, (float) Math.IEEEremainder(b, 2 * Math.PI));
                sites.add(new Site(k, Math.cos(b) * sr, sy, Math.sin(b) * sr, -Math.cos(b), 0, -Math.sin(b), null));
            }
            out.add(new Flock(nr++, Math.cos(a) * r, y, Math.sin(a) * r, 0, 26, least, 0, 7, Math.min(14, least * 0.22), 6500, null, List.copyOf(sites)));
        }
        SplintersShape land = new SplintersShape(seed);
        for (int i = 0; i < 9; i++) {
            double a = (i + 0.6 * dice(nr, 1)) * 2 * Math.PI / 9;
            double r = i % 3 == 0 ? RootedForest.VENT_RADIUS + 160 : 1750 + 1150 * dice(nr, 2);
            double bx = 0;
            double bz = 0;
            double top = -1e9;
            double most = 0;
            List<Site> sites = new ArrayList<>();
            for (int far = 0; far < 8 && most > TOO_HIGH; far++, r += 190) { // further out, where what stands there goes up into the clouds
                bx = bz = 0;
                top = most = -1e9;
                sites.clear();
                for (int k = 0; k < 60; k++) { // it sleeps on the highest thereabouts, and keeps clear of that and of everything else
                    double x = Math.cos(a) * r + (dice(nr, 100 + k) - 0.5) * 420;
                    double z = Math.sin(a) * r + (dice(nr, 200 + k) - 0.5) * 420;
                    if (!land.ground((int) Math.floor(x), (int) Math.floor(z))) {
                        continue;
                    }
                    most = Math.max(most, land.top);
                    if (k % 6 == 1) { // and by day it sits on whatever there is
                        sites.add(new Site(sites.size(), x, land.top + 1, z, 0, 1, 0, null));
                    }
                    if (land.top > top && Math.abs(x - Math.cos(a) * r) + Math.abs(z - Math.sin(a) * r) < 220) {
                        top = land.top;
                        bx = x;
                        bz = z;
                    }
                }
            }
            if (top > -1e8 && most <= TOO_HIGH) {
                sites.add(new Site(sites.size(), bx, top + 1, bz, 0, 1, 0, null));
                out.add(new Flock(nr++, bx, top + 1, bz, most - top + 66, 30, 88, 90, 8, 17, 8000, null, List.copyOf(sites)));
            }
        }
        Rafts rafts = new Rafts(seed);
        for (int i = 0; i < 16; i++) {
            double a = (i + 0.7 * dice(nr, 1)) * 2 * Math.PI / 16;
            double r = 760 + 4100 * Math.sqrt(dice(nr, 2));
            List<Rafts.Log> logs = new ArrayList<>();
            rafts.floatingNear((float) (Math.cos(a) * r), (float) (Math.sin(a) * r), 420, logs);
            Rafts.Log log = logs.stream().max(java.util.Comparator.comparingDouble(l -> l.length() > 40 ? l.length() * l.radius() : 0)).orElse(null);
            if (log != null) {
                List<Site> sites = new ArrayList<>();
                logs.sort(java.util.Comparator.comparingDouble(l -> Math.hypot(l.x() - log.x(), l.z() - log.z()) - 12 * l.radius()));
                for (Rafts.Log l : logs) {
                    if (sites.size() < 7 && l.length() > 40 && sites.stream().allMatch(o -> Math.hypot(o.x - l.x(), o.z - l.z()) > 24)) {
                        sites.add(new Site(sites.size(), l.x(), OceaniaSea.LEVEL + l.radius() * 0.8, l.z(), 0, 1, 0, l));
                    }
                }
                out.add(new Flock(nr++, log.x(), OceaniaSea.LEVEL + log.radius() * 0.6, log.z(), 40, 24, 90, 130, 8, 15, 7500, log, List.copyOf(sites)));
            }
        }
        return List.copyOf(out);
    }

    private static Site level(int nr, double x, double z) {
        return new Site(nr, x, OceaniaSea.LEVEL + 14, z, 0, 1, 0, null);
    }

    /** All of them, or none as long as it isn't known yet where they live. */
    List<Flock> all() {
        return flocks.getNow(List.of());
    }

    void ready() {
        flocks.join();
    }

    /** How much they are up and about at an hour, from 0, asleep, to 1. */
    static double about(Flock f, double hour) {
        double late = (f.nr % 5) * 0.12;
        return smooth((hour - 4.7 - late) / 0.75) * (1 - smooth((hour - 19.6 - late) / 0.75));
    }

    /** Whether one lives where the breath blows too hard to fly in, and sits it out. */
    static boolean braces(Flock f) {
        return f.strays == 0;
    }

    /** How long its rounds are, in seconds: in the Throat one for the out-breath and one for the in-breath, each with a while on the wall. */
    private static double round(Flock f) {
        return braces(f) ? ROUND / 2 : ROUND;
    }

    /** Seconds before the eruption, and before the in-breath, that a round in the Throat begins. */
    private static final double AHEAD = 30;
    /** Seconds into one when the last have to be down, and when the first may be off, for the out-breath; and for the in-breath. */
    private static final double OUT_DOWN = 26;
    private static final double OUT_OFF = 129;
    private static final double IN_DOWN = 48;
    private static final double IN_OFF = 119;

    /** Whether they sit out a round that begins at an hour where they come down by day; in the dark they do where they sleep. */
    private static boolean light(double starts) {
        return starts > 5.8 && starts + ROUND / 2 / Day.HOUR < 17.6;
    }

    /** How much of a flock is up and about, 0 to 1: not at night, and not in a hard wind between night and day. */
    static double up(Flock f, double age, double hour) {
        double up = about(f, hour);
        if (up <= 0 || !braces(f)) {
            return up;
        }
        double t = shifted(f, age);
        long round = (long) Math.floor(t / round(f));
        t -= round * round(f);
        if (light(hour - t / Day.HOUR)) {
            return up;
        }
        boolean out = Math.floorMod(round, 2L) == 0;
        return up * (1 - smooth((t - (out ? OUT_DOWN : IN_DOWN) + 22) / 20) * (1 - smooth((t - (out ? OUT_OFF : IN_OFF)) / 20)));
    }

    private static double smooth(double u) {
        u = Math.clamp(u, 0, 1);
        return u * u * (3 - 2 * u);
    }

    /** Where it sleeps, at an age of the world: into x and z. */
    void home(Flock f, double age, double[] out) {
        out[0] = f.x;
        out[1] = f.y;
        out[2] = f.z;
        if (f.nr == GUEST) {
            double[] at = old.apply(age);
            out[0] = at == null ? Double.NaN : at[0];
            out[2] = at == null ? Double.NaN : at[1];
        } else if (f.log != null) {
            double k = Parting.drifts(f.x, f.z, (float) sea.applyAsDouble(age));
            out[0] *= k;
            out[2] *= k;
        }
    }

    /** For how long a fright is in them at all, in seconds: after that they are back to within a hand of where they would be. */
    private static final double SCARED = 100;

    /** Whether nothing frightened one within so many seconds. */
    private boolean calm(int nr, double age, double within) {
        List<double[]> all = scares.get(nr);
        return all == null || age > all.getLast()[3] + within || age < all.getLast()[3];
    }

    private void scares(int nr, double dx, double dy, double dz, double age) {
        List<double[]> all = new ArrayList<>();
        for (double[] s : scares.getOrDefault(nr, List.of())) {
            if (age - s[3] < SCARED + 20 && age >= s[3]) {
                all.add(s);
            }
        }
        all.add(new double[]{dx, dy, dz, age});
        scares.put(nr, List.copyOf(all));
        kept.remove(nr);
    }

    /** Where the first of them is at an age of the world, how wide they fly there in the fourth. */
    private void leads(Flock f, double age, double hour, double[] out) {
        home(f, age, out);
        double p = f.nr * 2.399;
        double w = 17.0 / (f.far <= 0 ? 60 : Math.min(110, f.far * 0.62)); // what it flies, in turns
        double up = up(f, age, hour);
        double far = f.strays == 0 ? f.far * 0.56 : f.far;
        double x = far * (0.66 * Math.sin(w * age + p) + 0.34 * Math.sin(w * 0.413 * age + p * 3)) + f.strays * Math.sin(age * 0.017 + p * 2);
        double z = far * (0.66 * Math.cos(w * 0.93 * age + p * 1.7) + 0.34 * Math.sin(w * 0.371 * age + p * 5)) + f.strays * Math.cos(age * 0.013 + p * 4);
        double y = f.up + f.high * (0.6 * Math.sin(w * 0.61 * age + p) + 0.4 * Math.sin(w * 0.27 * age + p * 2));
        for (double[] scare : scares.getOrDefault(f.nr, List.of())) {
            double t = age - scare[3];
            if (t <= 0 || t > SCARED) {
                continue;
            }
            // Away from it all at once, and only slowly back.
            double by = 1.35 * (Math.exp(-t / 11) - Math.exp(-t / 1.4)) * (1 - Math.exp(-t / 0.4));
            x += scare[0] * by;
            y += Math.abs(scare[1]) * by + 0.3 * Math.hypot(scare[0], scare[2]) * by;
            z += scare[2] * by;
        }
        if (f.strays == 0) {
            // About the middle of the shaft, not about the wall they sleep on.
            double l = Math.hypot(x, z);
            double most = f.far * 0.74;
            double k = l > most ? most / l : 1;
            out[0] += (x * k - out[0]) * up;
            out[2] += (z * k - out[2]) * up;
        } else {
            out[0] += x * up;
            out[2] += z * up;
        }
        out[1] += y * up + 30 * 4 * up * (1 - up) * (f.strays == 0 ? 0 : 1);
        double bunch = 0.62 + 0.38 * Math.sin(age * 0.31 + p) * Math.sin(age * 0.173 + p * 2) + 0.25 * Math.sin(age * 0.71 + p);
        out[3] = f.wide * (0.18 + 0.82 * up) * bunch;
    }

    // ------------------------------------------------------------------ what each party does

    /**
     * What a party does in one round: when it leaves the others, when it is where it wanted to, when it is off again from there.
     *
     * @param site where it comes down, or null if it only flies by itself for a while
     * @param of   which part of that place is its own, if others come down there as well; from 0
     */
    record Plan(double leaves, double lands, double off, Site site, int of) {

        double takes() {
            return lands - leaves;
        }
    }

    /** How long a party is on its way to somewhere: no bird goes there faster than a bird does. */
    private static double takes(Flock f, Site site) {
        double d;
        if (f.nr == GUEST) {
            d = 60;
        } else if (site == null) {
            d = f.strays == 0 ? 80 + f.far : 210;
        } else {
            // From wherever the others may be at the time.
            double cx = f.strays == 0 ? 0 : f.x;
            double cz = f.strays == 0 ? 0 : f.z;
            d = Math.hypot(site.x - cx, site.z - cz) + Math.abs(site.y + 13 - f.y - f.up) * 0.6 + f.far * 0.8 + f.strays * 0.7;
        }
        return Math.clamp(d / 6, GOES, GOES_FAR);
    }

    /** From 0 to 1, at one speed most of the way. */
    private static double evenly(double u) {
        u = Math.clamp(u, 0, 1);
        return u < 0.25 ? u * u * 8 / 3 : u > 0.75 ? 1 - (1 - u) * (1 - u) * 8 / 3 : (u - 0.125) * 4 / 3;
    }

    private static final Plan STAYS = new Plan(1e9, 1e9, 1e9, null, 0);

    /** When somebody put a party up, by its flock and its number. */
    private final java.util.Map<Integer, Double> put = new java.util.concurrent.ConcurrentHashMap<>();

    private double dice(Flock f, long round, int about) {
        return new Home(0, Home.Kind.TERNS, 0, 0, 0, 0, seed * 131 + f.nr * 7919L + round * 104729L).dice(about);
    }

    /** Each flock has its rounds at a time of its own. */
    private static double shifted(Flock f, double age) {
        return braces(f) ? age + AHEAD : age + f.nr * 61.7;
    }

    Plan plan(Flock f, int party, long round, double starts) {
        if (braces(f)) {
            return braced(f, party, round, starts);
        }
        // In the evening and in the first light they are together.
        if (starts < 5.8 || starts + ROUND / Day.HOUR > 17.6 || f.sites.isEmpty()) {
            return STAYS;
        }
        double sort = dice(f, round, 1);
        int at = (int) (dice(f, round, 2) * f.sites.size());
        if (sort < 0.3) {
            // All of them, one after the other, and in the end all are off at once.
            boolean small = f.sites.get(at).log != null; // no log has room for all of them
            Site site = f.sites.get(small ? (at + party) % f.sites.size() : at);
            double leaves = 8 + party * 3.5;
            double takes = takes(f, site);
            return new Plan(leaves, leaves + takes, Math.min(ROUND - takes - 4, 140 + 65 * dice(f, round, 3)), site, small ? 0 : party);
        }
        double own = dice(f, round, 10 + party);
        double leaves = 6 + 60 * dice(f, round, 20 + party);
        if (sort > 0.82 && party < 3 || own > 0.86) {
            return STAYS;
        }
        Site site = own < 0.62 ? f.sites.get((at + party) % f.sites.size()) : null;
        double takes = takes(f, site);
        double off = Math.min(ROUND - takes - 4, leaves + takes + 40 + 90 * dice(f, round, 30 + party));
        return new Plan(leaves, leaves + takes, off, site, party < f.sites.size() ? 0 : 1);
    }

    /** In the Throat, whatever else they are at: down on the wall before the wind comes, all in one place or each party in its own, and off again as it dies down. */
    private Plan braced(Flock f, int party, long round, double starts) {
        if (!light(starts)) {
            return STAYS;
        }
        boolean out = Math.floorMod(round, 2L) == 0;
        boolean one = dice(f, round, 1) < 0.3;
        int at = (int) (dice(f, round, 2) * f.sites.size());
        Site site = f.sites.get(one ? at : (at + party) % f.sites.size());
        double takes = Math.min(19, takes(f, site));
        double lands = (out ? OUT_DOWN : IN_DOWN) - 1.2 * party;
        double off = (out ? OUT_OFF : IN_OFF) + 2 * dice(f, round, 30 + party);
        return new Plan(lands - takes, lands, off, site, one ? party : 0);
    }

    /** Which round that is, and how far into it, of a flock at an age of the world; and the hour it began at. */
    private Plan plan(Flock f, int party, double age, double hour, double[] into) {
        double t = shifted(f, age);
        long round = (long) Math.floor(t / round(f));
        into[0] = t - round * round(f);
        return plan(f, party, round, hour - into[0] / Day.HOUR);
    }

    /** How far a party has gone from the others to where it is going, 0 to 1, and when after it left whatever it sat on, in seconds; below 0 for not yet. */
    private double gone(Flock f, int party, Plan p, double t, double age, double[] off) {
        double w = evenly((t - p.leaves) / p.takes()) * (1 - evenly((t - p.off) / p.takes()));
        off[0] = t - p.off;
        Double up = put.get(f.nr * 16 + party);
        if (up != null && age >= up && age < up + round(f)) {
            double at = t - (age - up);
            if (at > p.leaves && at < p.off) {
                w *= 1 - evenly((age - up) / p.takes());
                off[0] = age - up;
            }
        }
        return w;
    }

    /** Where all of a flock come down in the round that begins just then, by day; or null. */
    Site comes(Flock f, double age) {
        double t = shifted(f, age);
        long round = (long) Math.floor(t / round(f));
        if (t - round * round(f) >= 1 || braces(f) && Math.floorMod(round, 2L) == 1) { // in the Throat before the out-breath
            return null;
        }
        Site s = plan(f, 0, round, 11).site;
        for (int k = 1; k < PARTIES.length; k++) {
            s = plan(f, k, round, 11).site == s ? s : null;
        }
        return s;
    }

    /** Whether a flock goes several ways in the round that begins just then, by day: two parties come down in different places, one flies by itself and one stays. */
    boolean splits(Flock f, double age) {
        double t = shifted(f, age);
        long round = (long) Math.floor(t / ROUND);
        if (t - round * ROUND >= 1) {
            return false;
        }
        java.util.Set<Site> sites = new java.util.HashSet<>();
        int alone = 0;
        int stay = 0;
        for (int k = 0; k < PARTIES.length; k++) {
            Plan p = plan(f, k, round, 11);
            if (p == STAYS) {
                stay++;
            } else if (p.site == null) {
                alone++;
            } else if (p.leaves < 40) {
                sites.add(p.site);
            }
        }
        return sites.size() > 1 && alone > 0 && stay > 0;
    }

    /** Whether a party is where the flock is, from the first of them to the last. */
    boolean together(Flock f, int party, double age, double now) {
        double[] into = new double[1];
        for (double t = age - f.late - 4; t < age + 4; t += 2) {
            Plan p = plan(f, party, t, Day.hourOf(now), into);
            if (p != STAYS && gone(f, party, p, into[0], t, new double[1]) > 0) {
                return false;
            }
        }
        return true;
    }

    /** Where a party is that has left the others: it goes round over where it sits, or somewhere by itself. */
    private void apart(Flock f, int party, Plan p, double age, double[] home, double[] out) {
        double turn = age * 1.15 * (party % 2 == 0 ? 1 : -1) + party * 1.9;
        if (p.site != null) {
            double k = p.site.log == null ? 1 : Parting.drifts(p.site.x, p.site.z, (float) sea.applyAsDouble(age));
            double[] c = f.nr == GUEST ? home : new double[]{p.site.x * k, p.site.y, p.site.z * k};
            boolean level = p.site.ny > 0.5;
            double off = level ? 0 : 19;
            out[0] = c[0] + p.site.nx * off + 13 * Math.cos(turn);
            out[1] = c[1] + (f.nr == GUEST ? 34 : level ? 13 : 4) + 2.5 * Math.sin(age * 0.7 + party);
            out[2] = c[2] + p.site.nz * off + 13 * Math.sin(turn);
        } else {
            double a = f.nr * 2.1 + party * 1.7 + Math.floor(shifted(f, age) / ROUND) * 0.9;
            double off = f.strays == 0 ? 0 : 120;
            double far = f.strays == 0 ? f.far * 0.42 : 46;
            double w = 14.0 / far * (party % 2 == 0 ? 1 : -1);
            out[0] = home[0] * (f.strays == 0 ? 0 : 1) + Math.cos(a) * off + far * Math.sin(w * age + a);
            out[1] = home[1] + f.up + (f.strays == 0 ? (party % 2 == 0 ? 42 : -42) : 12) + 9 * Math.sin(w * 0.6 * age + a);
            out[2] = home[2] * (f.strays == 0 ? 0 : 1) + Math.sin(a) * off + far * Math.cos(w * 0.9 * age + a);
        }
    }

    /** How often the middle of a flock is worked out for all its parties, in seconds, and how far back. */
    private static final double EACH = 0.36;

    /** From further off than this a flock's ways are worked out only every so many seconds. In between they fly on along them, as smoothly as any. */
    private static final double DISTANT = 450;
    private static final double MOMENT = 0.2;

    private record Kept(double age, List<Sweeps.Stream> parties) {
    }

    private final java.util.Map<Integer, Kept> kept = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Those that fly within so far of a place, as if they were on a way: the last few seconds of it and the next.
     *
     * @param drawn whether this is for drawing them, every frame: those far off are then worked out less often
     */
    void flying(List<Sweeps.Stream> to, double age, double now, double x, double y, double z, double within, boolean drawn) {
        double hour = Day.hourOf(now);
        double[] at = new double[4];
        for (Flock f : all()) {
            if (Math.abs(f.y + f.up - y) > within || up(f, age, hour) <= 0 && up(f, age - f.late - 2, Day.hourOf(now - f.late - 2)) <= 0) {
                continue;
            }
            home(f, age, at);
            double off = Math.hypot(at[0] - x, at[2] - z) - f.far - f.strays;
            if (Double.isNaN(off) || off > within) {
                continue;
            }
            boolean seldom = drawn && Math.max(off, Math.abs(f.y + f.up - y) - f.high) > DISTANT;
            Kept k0 = seldom ? kept.get(f.nr) : null;
            if (k0 != null && age >= k0.age && age - k0.age < MOMENT) {
                for (Sweeps.Stream s : k0.parties) {
                    s.flown(age - k0.age);
                }
                to.addAll(k0.parties);
                continue;
            }
            int from = to.size();
            // The way of the middle of them all.
            double back = f.late + 4;
            int n = (int) Math.ceil((back + 3) / EACH) + 2;
            double[][] middle = new double[n][4];
            double[] home = new double[4];
            boolean there = true;
            for (int i = 0; i < n; i++) {
                double t = -back + i * EACH;
                leads(f, age + t, Day.hourOf(now + t), middle[i]);
                there &= !Double.isNaN(middle[i][0]);
            }
            home(f, age, home);
            if (!there || Double.isNaN(home[0])) {
                continue;
            }
            for (int k = 0; k < PARTIES.length; k++) {
                double lost = braces(f) ? lost(f.nr, k, age) : 0;
                if (lost < 1) {
                    Sweeps.Stream s = party(f, k, age, now, hour, back, middle, home);
                    s.many = (int) (s.many * (1 - lost));
                    to.add(s);
                }
            }
            if (seldom) {
                kept.put(f.nr, new Kept(age, List.copyOf(to.subList(from, to.size()))));
            }
        }
        comes(to, now, y, within);
    }

    private Sweeps.Stream party(Flock f, int k, double age, double now, double hour, double back, double[][] middle, double[] home) {
        Sweeps.Stream s = new Sweeps.Stream();
        s.leaves = f.late * 0.52f;
        s.flies = s.leaves + 3.4f;
        s.since = s.leaves + 1.7;
        s.many = (int) (f.many * PARTIES[k]);
        s.loose = true;
        s.seed = f.nr;
        s.party = k;
        double shift = (f.late - s.leaves) * k / (PARTIES.length - 1.0); // together they are one long flock
        double[] into = new double[1];
        double[] off = new double[1];
        double[] p = new double[4];
        double own = f.wide * Math.max(0.42, Math.sqrt(PARTIES[k]) * 1.2);
        Plan plan = null;
        long of = 0;
        for (int i = 0; i < Sweeps.POINTS; i++) {
            double t = -s.since + s.flies * i / (Sweeps.POINTS - 1.0);
            double m = Math.clamp((t - shift + back) / EACH, 0, middle.length - 1.001);
            int o = (int) m;
            double u = m - o;
            double r = shifted(f, age + t);
            long round = (long) Math.floor(r / round(f));
            into[0] = r - round * round(f);
            if (plan == null || round != of) {
                plan = plan(f, k, round, hour + (t - into[0]) / Day.HOUR);
                of = round;
            }
            double w = plan == STAYS ? 0 : gone(f, k, plan, into[0], age + t, off);
            if (w > 0) {
                apart(f, k, plan, age + t, home, p);
            }
            // Even among the others it is now on this side of them and now on that, and further off or nearer.
            double loose = f.wide * (0.5 + 0.9 * Math.max(0, Math.sin((age + t) * 0.045 + k * 2.4 + f.nr))) * (k == 0 ? 0.2 : 1);
            double[] a = middle[o];
            double[] b = middle[o + 1];
            double side = (age + t) * 0.13 + k * 1.05;
            double x = a[0] + (b[0] - a[0]) * u + loose * Math.cos(side);
            double yy = a[1] + (b[1] - a[1]) * u + 0.45 * loose * Math.sin(side * 1.7 + k);
            double z = a[2] + (b[2] - a[2]) * u + loose * Math.sin(side);
            double wide = Math.min(f.wide * 0.8, (a[3] + (b[3] - a[3]) * u) * 0.8);
            if (w > 0) {
                x += (p[0] - x) * w;
                yy += (p[1] - yy) * (w + w * w) / 2; // over there first, and then down; and up before all else
                z += (p[2] - z) * w;
                wide += (own * (plan.site == null ? 0.9 : 0.45) - wide) * w;
            }
            if (f.strays == 0) {
                double l = Math.hypot(x, z);
                double most = f.far * 0.94 - wide * 0.6;
                if (l > most) {
                    x *= most / l;
                    z *= most / l;
                }
            }
            s.way[i * 4] = (float) x;
            s.way[i * 4 + 1] = (float) yy;
            s.way[i * 4 + 2] = (float) z;
            s.way[i * 4 + 3] = (float) wide;
        }
        plan = plan(f, k, age, hour, into);
        if (plan.site != null && into[0] > plan.leaves) {
            gone(f, k, plan, into[0], age, off);
            if (off[0] < 8) {
                s.site = plan.site;
                s.of = plan.of;
                s.lands = into[0] - plan.lands;
                s.off = off[0];
            }
        }
        return s;
    }

    Flock flock(int nr) {
        for (Flock f : all()) {
            if (f.nr == nr) {
                return f;
            }
        }
        throw new IllegalArgumentException(nr + "");
    }

    /** Somebody came too near to where a party sits. */
    void puts(Sweeps.Stream s, double age) {
        puts(flock(s.seed), s.party, age);
    }

    /** When the breath took a party, by its flock and its number. */
    private final java.util.Map<Integer, Double> taken = new java.util.concurrent.ConcurrentHashMap<>();
    /** Seconds after the round in which that was until all that are left have found back to the others. */
    private static final double GATHERS = 70;

    /** The breath has a party: it is no party any more. */
    void loses(int nr, int party, double age) {
        taken.put(nr * 16 + party, age);
        kept.remove(nr);
    }

    /** How much of a party is missing, 0 to 1: all of it until the round is over in which the breath took it, and then less and less. */
    double lost(int nr, int party, double age) {
        Double was = taken.get(nr * 16 + party);
        if (was == null || age < was) {
            return 0;
        }
        Flock f = flock(nr);
        double over = (Math.floor(shifted(f, was) / round(f)) + 1) * round(f) - shifted(f, was) + was;
        return age < over ? 1 : 1 - smooth((age - over) / GATHERS);
    }

    /** Puts a party up, unless it was put up in this round already: then it is on its way back to the others as it is. */
    private void puts(Flock f, int party, double age) {
        Double was = put.get(f.nr * 16 + party);
        double[] into = new double[1];
        if (was != null && age >= was && Math.floor(shifted(f, age) / round(f)) == Math.floor(shifted(f, was) / round(f))) {
            into[0] = shifted(f, was) - Math.floor(shifted(f, was) / round(f)) * round(f);
            Plan p = plan(f, party, (long) Math.floor(shifted(f, was) / round(f)), 11);
            if (into[0] > p.leaves && into[0] < p.off) {
                return;
            }
        }
        put.put(f.nr * 16 + party, age);
        kept.remove(f.nr);
    }

    /** Through the clouds, twice a day: down when it gets light, up before it gets dark. */
    private void comes(List<Sweeps.Stream> to, double now, double y, double within) {
        double top = Layer.CLOUD_FLOOR.getYStart() + 260;
        double low = Layer.CLOUD_FLOOR.getYEnd() + 420;
        if (y > top + within || y < low - within) {
            return;
        }
        for (int way = 0; way < 2; way++) {
            boolean down = way == 0;
            double since = Math.IEEEremainder((Day.hourOf(now) - (down ? 6.4 : 17.6)) * Day.HOUR, Day.LENGTH);
            Sweeps.Stream s = new Sweeps.Stream();
            s.leaves = 26;
            s.flies = 118;
            if (since < 0 || since > s.leaves + s.flies) {
                continue;
            }
            s.since = since;
            s.many = 14000;
            s.seed = COMING + way;
            double day = Math.floor((now - since) / Day.LENGTH + 0.5);
            double a0 = dice((int) (day * 2 + way), 9) * 6.283;
            for (int i = 0; i < Sweeps.POINTS; i++) {
                double u = i / (Sweeps.POINTS - 1.0);
                double k = down ? u : 1 - u; // how far down
                double r = 24 + 60 * smooth(k * 2.2);
                double a = a0 + k * 7;
                s.way[i * 4] = (float) (Math.cos(a) * r);
                s.way[i * 4 + 1] = (float) (top + (low - top) * k);
                s.way[i * 4 + 2] = (float) (Math.sin(a) * r);
                s.way[i * 4 + 3] = (float) (13 + 9 * smooth(k * 2) + 3 * Math.sin(u * 23));
            }
            to.add(s);
        }
    }

    /** Something loud: whoever is within hearing of it flinches away. */
    void blast(double x, double y, double z, double age, double now) {
        double[] p = new double[4];
        for (Flock f : all()) {
            if (Math.abs(f.y - y) > 500 || about(f, Day.hourOf(now)) < 0.5) {
                continue;
            }
            leads(f, age, Day.hourOf(now), p);
            double d = Deep.far(p[0] - x, p[1] - y, p[2] - z);
            if (d < 330 && calm(f.nr, age, 25)) {
                double by = (f.strays == 0 ? 30 : 85) / Math.max(1, d);
                scares(f.nr, (p[0] - x) * by, (p[1] - y) * by, (p[2] - z) * by, age);
                for (int k = 0; k < PARTIES.length; k++) {
                    if (!braces(f)) {
                        puts(f, k, age); // whoever sits is off as well, but for those whom the wind would have
                    }
                }
            }
        }
    }

    /** Something came down on them out of the air: they flinch away from that, as one. */
    void stooped(int nr, double dx, double dy, double dz, double age) {
        if (calm(nr, age, 20)) {
            double l = Math.max(0.1, Deep.far(dx, dy, dz));
            scares(nr, dx / l * 22, dy / l * 9, dz / l * 22, age);
        }
    }

    /** The one that lives nearest to a place. */
    Flock nearest(double x, double y, double z) {
        Flock best = null;
        double least = 1e18;
        for (Flock f : all()) {
            double d = f.nr == GUEST ? 1e17 : Deep.far(f.x - x, f.y - y, f.z - z);
            if (d < least) {
                least = d;
                best = f;
            }
        }
        return best;
    }
}
