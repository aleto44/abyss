package com.example.abyss.mob;

import com.example.abyss.world.water.OceaniaSea;
import com.example.abyss.world.water.Rafts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the Old One does to the logs it swims into: its bow turns them along its side, they shove those that lie behind them on, it slides past, and long after it has gone
 * the waves have brought them back. Like where it is, that follows from the world's age alone, so that nobody has to be there for it, and whoever comes finds them as they
 * were left. Where each log goes is worked out once for the whole of its way, so that none ends up inside another.
 */
final class Parting implements Rafts.Wake {

    /** So many blocks before it touches one the water it pushes along begins to turn it, and so many after it they are back. */
    private static final double BOW = 75;
    private static final double BACK = 700;
    private static final double HEAD = 126;
    private static final double TAIL = 118;
    /** How far to its side the nearest log ends up. */
    private static final double BEAM = 27;
    /** How far from its way it looks for logs. */
    private static final float ROOM = 290;

    /**
     * What becomes of a log, with those beside it that it has grown together with: where on the way that is and which way it goes there, how far they have to go to the
     * right of that and how far to turn, whether it touches them, how far along the way they reach, and how far this one is from the middle of them.
     */
    private record Goes(double where, double heads, double aside, double turn, boolean touched, double half, double dx, double dz) {
    }

    private final Pit pit;
    private volatile Roams.Round way;
    private volatile Map<Rafts.Log, Goes> goes;
    private boolean asked;
    private float clock;
    private double age;

    Parting(Pit pit) {
        this.pit = pit;
    }

    /** It goes on: the sea's time and the world's, which belong together. */
    void at(float seconds, double age) {
        clock = seconds;
        this.age = age;
    }

    private static double smooth(double u) {
        u = Math.clamp(u, 0, 1);
        return u * u * (3 - 2 * u);
    }

    /** Finds out which way it goes and what lies there; not in the frame that first asks. */
    private boolean known(boolean wait) {
        if (goes != null) {
            return true;
        }
        if (!asked) {
            for (Home h : pit.dens.known(com.example.abyss.world.gen.Layer.OCEANIA)) {
                if (h.kind() == Home.Kind.OLDONE) {
                    asked = true;
                    Roams.Round round = pit.dens.roams.of(h.key());
                    Thread t = Thread.ofPlatform().name("logs").daemon().priority(Thread.MIN_PRIORITY).start(() -> {
                        way = round;
                        goes = lay(round, new Rafts(pit.dens.seed));
                    });
                    if (wait || pit.pictured()) {
                        try {
                            t.join();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    }
                }
            }
        }
        return goes != null;
    }

    void settle() {
        known(true);
    }

    /** Logs side by side as they lie on the way: where along it, how far to the right, how far they are turned from it, and where they end up. */
    private static final class Lies {
        final List<Rafts.Log> logs = new ArrayList<>();
        double x;
        double z;
        double where;
        double off;
        double heads;
        double turn;
        double to;
        double angle;
        boolean touched;

        /** How far they reach along the way and across it, turned so far from it. */
        double along(double t) {
            return reach(t, Math.cos(heads), Math.sin(heads));
        }

        double across(double t) {
            return reach(t, -Math.sin(heads), Math.cos(heads));
        }

        private double reach(double t, double ax, double az) {
            double most = 0;
            double by = turn - t; // so far have they been turned already
            for (Rafts.Log log : logs) {
                double a = log.angle() + by;
                double dx = log.x() - x;
                double dz = log.z() - z;
                double px = dx * Math.cos(by) - dz * Math.sin(by);
                double pz = dx * Math.sin(by) + dz * Math.cos(by);
                most = Math.max(most, Math.abs(px * ax + pz * az) + Math.abs(Math.cos(a) * ax + Math.sin(a) * az) * log.looks().reach + Math.abs(-Math.sin(a) * ax + Math.cos(a) * az) * log.beam());
            }
            return most;
        }
    }

    private static Map<Rafts.Log, Goes> lay(Roams.Round way, Rafts rafts) {
        List<Lies> all = new ArrayList<>();
        Set<Rafts.Log> seen = new HashSet<>();
        List<Rafts.Log> near = new ArrayList<>();
        double[] p = new double[4];
        int steps = (int) (way.length() / 150);
        for (int i = 0; i < steps; i++) {
            double s = i * way.length() / steps;
            way.place(s, p);
            near.clear();
            rafts.floatingNear((float) p[0], (float) p[2], ROOM, near);
            for (Rafts.Log log : near) {
                if (seen.add(log)) {
                    // Those of one raft lie exactly the same way, side by side.
                    Lies l = all.stream().filter(o -> o.logs.getFirst().angle() == log.angle() && o.logs.stream().anyMatch(m -> Deep.far(m.x() - log.x(), 0, m.z() - log.z()) < 60)).findFirst().orElse(null);
                    if (l == null) {
                        all.add(l = new Lies());
                        l.where = s;
                    }
                    l.logs.add(log);
                }
            }
        }
        for (Lies l : all) {
            lies(way, l);
        }
        Map<Rafts.Log, Goes> out = new HashMap<>();
        for (int side = -1; side <= 1; side += 2) {
            List<Lies> here = new ArrayList<>();
            for (Lies l : all) {
                if ((l.off < 0 ? -1 : 1) == side) {
                    here.add(l);
                }
            }
            here.sort(java.util.Comparator.comparingDouble(l -> Math.abs(l.off)));
            List<Lies> put = new ArrayList<>();
            for (Lies l : here) {
                double lies = Math.abs(l.off);
                l.touched = lies - l.across(l.turn) < BEAM + 1;
                double needs = l.touched ? BEAM + 1.5 + l.across(0) : 0;
                boolean moves = l.touched;
                if (!moves) {
                    // Does one that is shoved on come to lie on it?
                    for (Lies o : put) {
                        moves |= along(way, l, o, l.along(l.turn)) && lies - l.across(l.turn) < Math.abs(o.to) + o.across(o.angle) + 0.5;
                    }
                }
                if (!moves) {
                    l.to = l.off;
                    l.angle = l.turn;
                    put.add(l);
                    continue;
                }
                double to = Math.max(needs, lies);
                for (boolean again = true; again; ) {
                    again = false;
                    for (Lies o : put) {
                        double apart = l.across(0) + o.across(o.angle) + 1.2;
                        if (along(way, l, o, l.along(0)) && Math.abs(to - Math.abs(o.to)) < apart - 0.01) {
                            to = Math.abs(o.to) + apart;
                            again = true;
                        }
                    }
                }
                l.to = to * side;
                l.angle = 0;
                put.add(l);
                for (Rafts.Log log : l.logs) {
                    out.put(log, new Goes(l.where, l.heads, l.to - l.off, l.turn, l.touched, l.along(0), log.x() - l.x, log.z() - l.z));
                }
            }
        }
        return Map.copyOf(out);
    }

    /** Whether one that reaches so far along the way is beside another. */
    private static boolean along(Roams.Round way, Lies a, Lies b, double reach) {
        return Math.abs(Math.IEEEremainder(a.where - b.where, way.length())) < reach + b.along(b.angle);
    }

    private static void lies(Roams.Round way, Lies l) {
        double from = l.where;
        for (Rafts.Log log : l.logs) {
            l.x += log.x() / l.logs.size();
            l.z += log.z() / l.logs.size();
        }
        double[] p = new double[4];
        double best = 1e18;
        double where = from;
        for (double s = from - 320; s <= from + 320; s += 20) {
            way.place(s, p);
            double d = Deep.far(p[0] - l.x, 0, p[2] - l.z);
            if (d < best) {
                best = d;
                where = s;
            }
        }
        for (double step = 10; step > 0.02; step /= 2) {
            for (int side = -1; side <= 1; side += 2) {
                way.place(where + side * step, p);
                double d = Deep.far(p[0] - l.x, 0, p[2] - l.z);
                if (d < best) {
                    best = d;
                    where += side * step;
                }
            }
        }
        way.place(where, p);
        l.where = where;
        l.heads = p[3];
        l.off = -(l.x - p[0]) * Math.sin(p[3]) + (l.z - p[2]) * Math.cos(p[3]);
        l.turn = Math.IEEEremainder(p[3] - l.logs.getFirst().angle(), Math.PI);
    }

    /** How far ahead of its middle a place on its way is. */
    private double ahead(Goes g, double age) {
        double ahead = g.where - way.along(age);
        return ahead - Math.floor(ahead / way.length() + 0.5) * way.length();
    }

    /** The way it goes; null while that isn't known. */
    Roams.Round way() {
        known(false);
        return way;
    }

    /** The world's age at a moment of the sea's clock. */
    double age(float seconds) {
        // The sea's clock begins again every hour.
        return age + (Math.abs(seconds - clock) > 10 ? 0 : seconds - clock);
    }

    /** Where it is itself at an age of the world, x and z; null while that isn't known. */
    double[] at(double age) {
        if (!known(false)) {
            return null;
        }
        double[] p = new double[4];
        way.place(way.along(age), p);
        double k = drifts(p[0], p[2], (float) (clock + age - this.age));
        return new double[]{p[0] * k, p[2] * k};
    }

    /** What the tide does to a place on its way, as to all that floats: what to multiply x and z with. The way is, like the logs' places, one with the tide half way. */
    static double drifts(double x, double z, float seconds) {
        float r = (float) Math.max(1, Math.hypot(x, z));
        return OceaniaSea.drifted(r, seconds) / r;
    }

    /** Whether its side is on a log now. */
    boolean touches(Rafts.Log log) {
        Goes g = known(false) ? goes.get(log) : null;
        return g != null && g.touched && Math.abs(ahead(g, age)) < HEAD - 20 + g.half;
    }

    /** When, after an age of the world, it swims into the most of them that lie across its way: for pictures. */
    double busiest(double from) {
        known(true);
        double best = 0;
        double where = way.along(from);
        for (Goes a : goes.values()) {
            double sum = 0;
            for (Goes b : goes.values()) {
                sum += b.touched && Math.abs(a.where - b.where) < 60 ? Math.abs(b.turn) + Math.abs(b.aside) / 20 : 0;
            }
            double ahead = ahead(a, from);
            if (ahead > 300 && ahead < 5000 && sum > best) {
                best = sum;
                where = way.along(from) + ahead;
            }
        }
        return from + (where - 230 - way.along(from)) / way.speed();
    }

    @Override
    public boolean moves(Rafts.Log log, float seconds, double[] out) {
        Goes g = known(false) ? goes.get(log) : null;
        if (g == null) {
            return false;
        }
        double ahead = ahead(g, age(seconds));
        double half = g.half;
        double by = ahead > 0 ? smooth((HEAD + half + BOW - ahead) / BOW) : 1 - smooth((-TAIL - half - ahead) / BACK);
        if (by <= 0) {
            return false;
        }
        double turn = g.turn * by;
        double c = Math.cos(turn) - 1;
        double s = Math.sin(turn);
        out[0] = -Math.sin(g.heads) * g.aside * by + g.dx * c - g.dz * s;
        out[1] = Math.cos(g.heads) * g.aside * by + g.dx * s + g.dz * c;
        out[2] = turn;
        return true;
    }
}
