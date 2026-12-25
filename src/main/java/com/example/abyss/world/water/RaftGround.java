package com.example.abyss.world.water;

import com.example.abyss.world.MovingGround;
import com.example.abyss.world.air.Wind;

import java.util.ArrayList;
import java.util.List;

/**
 * Oceania's floating logs as ground a body stands on ({@link MovingGround}).
 * <p>
 * A log here is exactly the log drawn ({@code render/RaftRenderer}). Its smooth model is the
 * quarter-block cubes inside a capsule, so its top here is the top of those cubes, not of the
 * ideal rod. It is carried by the same rigid tilt about its middle, at the same sea state
 * ({@link OceaniaSea#strength(Wind, float)}), so feet rest on the drawn wood to the cube at every
 * moment of the swell.
 * <p>
 * A body stands where the rod's surface is no steeper than {@link #WALKABLE}: the round top, not
 * the flanks. Anything else it overlaps it is pushed out of: sideways out of a flank or an end,
 * or, if its middle is under the log (a diver), down. Swimming into a log stops at its side.
 * <p>
 * Not thread-safe: one for the simulation.
 */
public final class RaftGround implements MovingGround {

    /** Cubes per block in a smooth log, as the renderer builds it. */
    private static final float QUARTER = 4f;
    /** The steepest spot on a log to stand on: the sine of its slope (about 49°). */
    static final double WALKABLE = 0.75;
    /** Logs are gathered within this of where a body is, and again once it is {@link #REGATHER} away. */
    private static final float GATHER = Rafts.REACH + 60f + Rafts.ASIDE;
    private static final float REGATHER = 40f;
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
        gather(x, z);
        Rafts.Log best = null;
        double bestTop = 0;
        for (Rafts.Log log : near) {
            double top = top(log, x, z, halfWidth, seconds);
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
        gather(x, z);
        boolean any = false;
        for (Rafts.Log log : near) {
            if (log.equals(standing)) {
                continue;
            }
            Rafts.Log place = log;
            log = rafts.now(place, seconds);
            double dirX = Math.cos(log.angle());
            double dirZ = Math.sin(log.angle());
            double dx = x - log.x();
            double dz = z - log.z();
            double a0 = dx * dirX + dz * dirZ;
            double c0 = -dx * dirZ + dz * dirX;
            double e = halfWidth * (Math.abs(dirX) + Math.abs(dirZ));
            double half = 0.5 * log.length();
            double r = log.radius();
            if (Math.abs(c0) - e >= r || Math.abs(a0) - e >= half + r) {
                continue;
            }
            // The footprint's point nearest the log's axis, and the axis's point nearest it.
            double c = clamp(0, c0 - e, c0 + e);
            double a = clamp(clamp(a0, -half, half), a0 - e, a0 + e);
            double s = clamp(a, -half, half);
            double da = a - s;
            double rho = Math.sqrt(da * da + c * c);
            if (rho >= r - TOUCH) {
                continue;
            }
            Rafts.pose(log, seconds, state(seconds), pose);
            double axis = pose[0] + pose[1] * s;
            double h = Math.sqrt(r * r - rho * rho);
            if (y >= axis + h - TOUCH || y + height <= axis - h + TOUCH) {
                continue;
            }
            // Feet on or over the top the body can stand on there: that is for standing, not
            // pushing. The drawn top is in quarter cubes and can lie a little inside the round
            // rod, and a body coming down through that sliver was pushed sideways as it landed.
            double standable = top(place, x, z, halfWidth, seconds);
            if (!Double.isNaN(standable) && y >= standable - TOUCH) {
                continue;
            }
            // How wide the rod is at the body's height: at its feet if they are above the axis,
            // at its head if all of it is below, else the full width.
            double head = y + height;
            double level = y > axis ? y - axis : head < axis ? axis - head : 0;
            double width = Math.sqrt(Math.max(0, r * r - level * level));
            // A body whose middle is under the log there goes down, out from under it (a diver);
            // any other goes out sideways, so swimming into a flank is stopped, not slipped under.
            double sc = clamp(a0, -half, half);
            if (Math.hypot(a0 - sc, c0) < width && y + 0.5 * height < axis) {
                out[1] -= head - (axis - h);
                any = true;
                continue;
            }
            double side = width - rho;
            if (side <= TOUCH) {
                continue;
            }
            any = true;
            double na = rho > 1e-6 ? da / rho : 0;
            double nc = rho > 1e-6 ? c / rho : (c0 >= 0 ? 1 : -1);
            out[0] += side * (na * dirX - nc * dirZ);
            out[2] += side * (na * dirZ + nc * dirX);
        }
        return any;
    }

    /** A log that is pushed aside takes along who stands on it. */
    @Override
    public void carried(Object piece, double x, double z, float from, float to, double[] out) {
        out[0] = out[1] = 0;
        if (!(piece instanceof Rafts.Log place) || rafts.wake == null) {
            return;
        }
        Rafts.Log a = rafts.now(place, from);
        Rafts.Log b = rafts.now(place, to);
        if (a == place && b == place) {
            return;
        }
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
        rafts.floatingNear((float) x, (float) z, Rafts.REACH + Rafts.ASIDE + 10, logs);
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
        Rafts.Log log = rafts.now(place, seconds);
        double dirX = Math.cos(log.angle());
        double dirZ = Math.sin(log.angle());
        double dx = x - log.x();
        double dz = z - log.z();
        double a0 = dx * dirX + dz * dirZ;
        double c0 = -dx * dirZ + dz * dirX;
        // The box's footprint seen along and across the log.
        double e = halfWidth * (Math.abs(dirX) + Math.abs(dirZ));
        double half = 0.5 * log.length();
        double r = log.radius();
        if (Math.abs(c0) - e >= r || Math.abs(a0) - e >= half + r) {
            return Double.NaN;
        }
        Rafts.pose(log, seconds, state(seconds), pose);
        // Across, the footprint's row nearest the axis is the highest; along, the highest is at
        // one of the footprint's ends or where the rod ends inside it.
        double c = clamp(0, c0 - e, c0 + e);
        double best = cubeTop(log, a0 - e, c);
        best = higher(best, cubeTop(log, a0 + e, c));
        best = higher(best, cubeTop(log, clamp(half, a0 - e, a0 + e), c));
        best = higher(best, cubeTop(log, clamp(-half, a0 - e, a0 + e), c));
        return best;
    }

    /**
     * The top of the drawn cubes at (along, across) from the log's middle, with {@link #pose}
     * already holding the log's pose, or NaN where there is no cube or the spot is too steep.
     */
    private double cubeTop(Rafts.Log log, double along, double across) {
        double slope = pose[1];
        double cos = 1 / Math.sqrt(1 + slope * slope);
        double sin = slope * cos;
        double r = log.radius();
        double half = 0.5 * log.length();
        double r4 = r * QUARTER;
        // Columns of cubes stand on whole quarters out from the axis, either way.
        double pz = Math.floor(across * QUARTER) + 0.5;
        // The model is tilted about the log's middle: a cube top about r up sits a little
        // back along the log from where it would untilted.
        double along0 = (along + r * sin) / cos;
        double past = Math.abs(along0) - half;
        double px = past <= 0 ? 0 : Math.floor(past * QUARTER) + 0.5;
        double q2 = r4 * r4 - pz * pz - px * px;
        if (q2 <= 0.25) {
            return Double.NaN; // no cube in this column (the renderer's test: centre inside the radius)
        }
        if (pz * pz + px * px > WALKABLE * WALKABLE * r4 * r4) {
            return Double.NaN;
        }
        double up = Math.ceil(Math.sqrt(q2) - 0.5) / QUARTER;
        return pose[0] + along0 * sin + up * cos;
    }

    /** The logs near (x, z), gathered again once it has moved on. */
    private void gather(double x, double z) {
        if (Float.isNaN(gatheredX) || Math.abs(x - gatheredX) > REGATHER || Math.abs(z - gatheredZ) > REGATHER) {
            near.clear();
            gatheredX = (float) x;
            gatheredZ = (float) z;
            rafts.floatingNear(gatheredX, gatheredZ, GATHER, near);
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
