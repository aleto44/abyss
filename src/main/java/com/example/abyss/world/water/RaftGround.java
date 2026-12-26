package com.example.abyss.world.water;

import com.example.abyss.world.MovingGround;
import com.example.abyss.world.air.Wind;

import java.util.ArrayList;
import java.util.List;

/**
 * Oceania's floating logs as ground a body stands on ({@link MovingGround}).
 * <p>
 * A log here is exactly the log drawn ({@code render/RaftRenderer}): its top is the top of the cubes it is drawn with
 * ({@link Drift.Shape#top}). It is carried by the same rigid tilt about its middle, at the same sea state
 * ({@link OceaniaSea#strength(Wind, float)}), and drifts with the same tide, so feet rest on the drawn wood to the cube at every
 * moment of the swell.
 * <p>
 * A body stands where that is level enough: the round top, not the flanks. Anything else it overlaps it is pushed out of, rod by rod: sideways out of a flank or an
 * end, or, if its middle is under the log (a diver), down. Swimming into a log stops at its side, and whoever walks along one
 * goes round the limbs that stand up from it.
 * <p>
 * Not thread-safe: one for the simulation.
 */
public final class RaftGround implements MovingGround {

    /** Cubes per block in a smooth log, as the renderer builds it. */
    private static final float QUARTER = 4f;
    /** Thinner than this, blocks, it gives way: nobody is stopped by a twig. */
    private static final double TWIG = 0.3;
    /** What rises less than this over where one stands on a log is stepped over. */
    private static final double STEP = 0.55;
    /** Logs are gathered within this of where a body is, and again once it is {@link #REGATHER} away. */
    private static final float GATHER = Rafts.REACH + 60f + Rafts.ASIDE;
    private static final float REGATHER = 40f;
    /** The most that the tide has carried one from where it rests. */
    private static final float DRIFTS = 190f;
    /** A box this far from the sea's level can't touch a floating log. */
    private static final float BAND = 30f;
    /** Closer than this is touching, not overlapping. */
    private static final double TOUCH = 1e-6;

    private final Rafts rafts;
    private final Wind wind;
    private final List<Rafts.Log> near = new ArrayList<>();
    private float gatheredX = Float.NaN;
    private float gatheredZ;
    // The sea state at the last two times asked: a tick asks about now and a tick ago.
    private float stateTimeA = Float.NaN;
    private float stateA;
    private float stateTimeB = Float.NaN;
    private float stateB;
    private boolean nextA;
    private final float[] pose = new float[2];
    private final double[] push = new double[3];

    public RaftGround(Rafts rafts, Wind wind) {
        this.rafts = rafts;
        this.wind = wind;
    }

    @Override
    public boolean floor(double x, double z, double halfWidth, double minTop, double maxTop, float seconds,
                         Contact out) {
        if (maxTop < OceaniaSea.LEVEL - BAND || minTop > OceaniaSea.LEVEL + BAND) {
            return false;
        }
        gather(x, z, seconds);
        Rafts.Log best = null;
        double bestTop = 0;
        for (Rafts.Log log : near) {
            double top = top(log, x, z, halfWidth, seconds, minTop, maxTop);
            if (top >= minTop && top <= maxTop && (best == null || top > bestTop)) {
                best = log;
                bestTop = top;
            }
        }
        if (best == null) {
            return false;
        }
        out.piece = best;
        out.top = bestTop;
        return true;
    }

    @Override
    public double top(Object piece, double x, double z, double halfWidth, float seconds) {
        return piece instanceof Rafts.Log log ? top(log, x, z, halfWidth, seconds) : Double.NaN;
    }

    @Override
    public boolean pushOut(double x, double y, double z, double halfWidth, double height, Object standing,
                           float seconds, double[] out) {
        out[0] = 0;
        out[1] = 0;
        out[2] = 0;
        if (y + height < OceaniaSea.LEVEL - BAND || y > OceaniaSea.LEVEL + BAND) {
            return false;
        }
        gather(x, z, seconds);
        boolean any = false;
        for (Rafts.Log place : near) {
            Rafts.Log log = rafts.now(place, seconds);
            Drift.Shape looks = log.looks();
            double dirX = Math.cos(log.angle());
            double dirZ = Math.sin(log.angle());
            double dx = x - log.x();
            double dz = z - log.z();
            double a0 = dx * dirX + dz * dirZ;
            double c0 = -dx * dirZ + dz * dirX;
            double e = halfWidth * (Math.abs(dirX) + Math.abs(dirZ));
            if (Math.abs(c0) - e >= looks.beam || Math.abs(a0) - e >= looks.reach) {
                continue;
            }
            Rafts.pose(log, seconds, state(seconds), pose);
            // The body as the log sees it: its feet over the log's own level there.
            double feet = y - pose[0] - pose[1] * a0;
            double stands = Double.NaN;
            if (place.equals(standing)) {
                stands = feet;
            } else {
                // Feet on or over the top the body can stand on there: that is for standing, not
                // pushing. A body coming down through a sliver of a round flank was pushed sideways as it landed.
                double top = top(place, x, z, halfWidth, seconds);
                if (!Double.isNaN(top) && y >= top - TOUCH) {
                    stands = feet;
                }
            }
            for (Drift.Rod rod : looks.rods) {
                if (Math.max(rod.r0(), rod.r1()) >= TWIG) {
                    any |= against(rod, a0, feet, c0, e, height, stands, push);
                    if (push[0] != 0 || push[2] != 0) {
                        out[0] += push[0] * dirX - push[2] * dirZ;
                        out[2] += push[0] * dirZ + push[2] * dirX;
                        a0 += push[0];
                        c0 += push[2];
                    }
                    out[1] += push[1];
                    feet += push[1];
                }
            }
        }
        return any;
    }

    /**
     * A body against one length of a log's wood, as the log sees both: how far that pushes it, into out. {@code stands} is where the feet are of one that stands on the
     * log, else not a number: what is no higher than a step over them doesn't push.
     */
    private static boolean against(Drift.Rod rod, double x, double feet, double z, double e, double height, double stands, double[] out) {
        out[0] = out[1] = out[2] = 0;
        double wide = Math.max(rod.r0(), rod.r1()) + e;
        double head = feet + height;
        if (x < Math.min(rod.x0(), rod.x1()) - wide || x > Math.max(rod.x0(), rod.x1()) + wide || z < Math.min(rod.z0(), rod.z1()) - wide || z > Math.max(rod.z0(), rod.z1()) + wide
                || head < Math.min(rod.y0(), rod.y1()) - wide || feet > Math.max(rod.y0(), rod.y1()) + wide) {
            return false;
        }
        double dx = rod.x1() - rod.x0();
        double dy = rod.y1() - rod.y0();
        double dz = rod.z1() - rod.z0();
        // The place on it nearest to the body's middle line, found in a few steps from one to the other.
        double t = 0.5;
        double up = 0;
        double l2 = Math.max(1e-9, dx * dx + dy * dy + dz * dz);
        for (int i = 0; i < 4; i++) {
            up = clamp(rod.y0() + dy * t, feet, head);
            t = clamp(((x - rod.x0()) * dx + (up - rod.y0()) * dy + (z - rod.z0()) * dz) / l2, 0, 1);
        }
        double r = rod.r0() + (rod.r1() - rod.r0()) * t;
        double ox = x - rod.x0() - dx * t;
        double oy = rod.y0() + dy * t;
        double oz = z - rod.z0() - dz * t;
        double flat = Math.hypot(ox, oz);
        double off = Math.max(0, flat - e);
        if (off >= r - TOUCH) {
            return false;
        }
        double h = Math.sqrt(r * r - off * off);
        if (feet >= oy + h - TOUCH || head <= oy - h + TOUCH || !Double.isNaN(stands) && oy + h < stands + STEP) {
            return false;
        }
        double level = feet > oy ? feet - oy : head < oy ? oy - head : 0;
        double width = Math.sqrt(Math.max(0, r * r - level * level));
        // A body whose middle is under the log there goes down, out from under it (a diver);
        // any other goes out sideways, so swimming into a flank is stopped, not slipped under.
        if (flat < width && feet + 0.5 * height < oy && dy * dy < 0.25 * l2) {
            out[1] = -(head - (oy - h));
            return true;
        }
        double side = width - off;
        if (side <= TOUCH) {
            return false;
        }
        if (flat > 1e-6) {
            out[0] = side * ox / flat;
            out[2] = side * oz / flat;
        } else {
            double l = Math.max(1e-6, Math.hypot(dx, dz));
            out[0] = -side * dz / l;
            out[2] = side * dx / l;
        }
        return true;
    }

    /** A log takes along who stands on it, wherever the tide or something that pushes it takes it. */
    @Override
    public void carried(Object piece, double x, double z, float from, float to, double[] out) {
        out[0] = out[1] = 0;
        if (!(piece instanceof Rafts.Log place)) {
            return;
        }
        Rafts.Log a = rafts.now(place, from);
        Rafts.Log b = rafts.now(place, to);
        double dx = x - a.x();
        double dz = z - a.z();
        double turn = b.angle() - a.angle();
        double c = Math.cos(turn);
        double s = Math.sin(turn);
        out[0] = b.x() + dx * c - dz * s - x;
        out[1] = b.z() + dx * s + dz * c - z;
    }

    @Override
    public long name(Object piece) {
        return piece instanceof Rafts.Log log ? (log.hash() & 0xFFFFFFFFL) << 2 | 2 : 0;
    }

    @Override
    public Object named(long name, double x, double z) {
        if ((name & 3) != 2) {
            return null;
        }
        List<Rafts.Log> logs = new ArrayList<>();
        rafts.floatingNear((float) x, (float) z, Rafts.REACH + Rafts.ASIDE + DRIFTS, logs);
        for (Rafts.Log log : logs) {
            if (name(log) == name) {
                return log;
            }
        }
        return null;
    }

    @Override
    public boolean spot(Object piece, double x, double z, float seconds, double[] out) {
        if (!(piece instanceof Rafts.Log place)) {
            return false;
        }
        Rafts.Log log = rafts.now(place, seconds);
        double dx = x - log.x();
        double dz = z - log.z();
        out[0] = dx * log.dirX() + dz * log.dirZ();
        out[1] = -dx * log.dirZ() + dz * log.dirX();
        out[2] = log.angle();
        return true;
    }

    @Override
    public boolean place(Object piece, double a, double b, double halfWidth, float seconds, double[] out) {
        if (!(piece instanceof Rafts.Log place)) {
            return false;
        }
        Rafts.Log log = rafts.now(place, seconds);
        out[0] = log.x() + a * log.dirX() - b * log.dirZ();
        out[2] = log.z() + a * log.dirZ() + b * log.dirX();
        out[1] = top(place, out[0], out[2], halfWidth, seconds);
        out[3] = log.angle();
        return !Double.isNaN(out[1]);
    }

    /** The highest standable top of one log under the box, or NaN (see {@link #top(Object, double, double, double, float)}). */
    private double top(Rafts.Log place, double x, double z, double halfWidth, float seconds) {
        return top(place, x, z, halfWidth, seconds, -1e9, 1e9);
    }

    /** The highest between two heights. */
    private double top(Rafts.Log place, double x, double z, double halfWidth, float seconds, double lowest, double highest) {
        Rafts.Log log = rafts.now(place, seconds);
        Drift.Shape looks = log.looks();
        double dirX = Math.cos(log.angle());
        double dirZ = Math.sin(log.angle());
        double dx = x - log.x();
        double dz = z - log.z();
        double a0 = dx * dirX + dz * dirZ;
        double c0 = -dx * dirZ + dz * dirX;
        // The box's footprint seen along and across the log.
        double e = halfWidth * (Math.abs(dirX) + Math.abs(dirZ));
        if (Math.abs(c0) - e >= looks.beam || Math.abs(a0) - e >= looks.reach) {
            return Double.NaN;
        }
        Rafts.pose(log, seconds, state(seconds), pose);
        double slope = pose[1];
        double cos = 1 / Math.sqrt(1 + slope * slope);
        double sin = slope * cos;
        // The model is tilted about the log's middle: a cube so far up sits a little back along the log from where it would untilted.
        double back = log.radius() * sin;
        double best = Double.NaN;
        int many = (int) Math.ceil(2 * e * QUARTER) + 1;
        for (int i = 0; i < many; i++) {
            double along = (a0 - e + 2 * e * i / Math.max(1, many - 1) + back) / cos;
            for (int k = 0; k < many; k++) {
                short h = looks.top(along, c0 - e + 2 * e * k / Math.max(1, many - 1));
                if (h != Drift.NONE) {
                    double top = pose[0] + along * sin + h / QUARTER * cos;
                    best = top >= lowest && top <= highest ? higher(best, top) : best;
                }
            }
        }
        return best;
    }

    /** The logs near (x, z), gathered again once it has moved on, or the tide has moved them on. */
    private void gather(double x, double z, float seconds) {
        float k = Rafts.rests((float) x, (float) z, seconds);
        float rx = (float) x * k;
        float rz = (float) z * k;
        if (Float.isNaN(gatheredX) || Math.abs(rx - gatheredX) > REGATHER || Math.abs(rz - gatheredZ) > REGATHER) {
            near.clear();
            gatheredX = rx;
            gatheredZ = rz;
            rafts.floatingNear(rx, rz, GATHER, near);
        }
    }

    /** The sea state at a time, remembered for the last two times asked. */
    private float state(float seconds) {
        if (seconds == stateTimeA) {
            return stateA;
        }
        if (seconds == stateTimeB) {
            return stateB;
        }
        float s = OceaniaSea.strength(wind, seconds);
        if (nextA) {
            stateTimeA = seconds;
            stateA = s;
        } else {
            stateTimeB = seconds;
            stateB = s;
        }
        nextA = !nextA;
        return s;
    }

    private static double higher(double a, double b) {
        return Double.isNaN(a) ? b : Double.isNaN(b) ? a : Math.max(a, b);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
