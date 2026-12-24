package com.example.abyss.life;

import com.example.abyss.entity.Stride;
import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Look.Held;
import com.example.abyss.life.Walks.Route;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * What someone does over and over, by the second: ways they go and places they stay, each with what they are at there and
 * what they have in their hands. Read-only once made, so where somebody is at any time can be asked without having followed
 * them there.
 */
final class Timeline {

    /** Someone at a moment. */
    static final class Moment {
        double x;
        double y;
        double z;
        /** Radians: 0 looks along +x, a quarter turn along +z. */
        double yaw;
        Doing doing = Doing.STAND;
        Held held;
        /** Seconds they have been at it. */
        float since;
        /** Where in a stride they are, in radians, and how long their strides are, from 0 to 1. */
        float step;
        float pace;
        /** What they were at before, and how far they are out of it: 1 is wholly in what they do now. */
        Doing before = Doing.STAND;
        float beforeSince;
        float beforeStep;
        float beforePace;
        float into = 1;
        /** How fast they walk, in blocks a second, and how far a whole stride takes them. */
        float speed = 1.4f;
        double cycle = Stride.length(1.4f);
        /** Whose moment it is: how tall they are, and how they move. Set before it is asked for. */
        float tall = 1;
        Gait.Style style = Gait.Style.PLAIN;
    }

    /** One thing after another: a way, or a place where {@code route} is null. The hands may change {@code when} seconds in. */
    private record Part(Route route, float speed, double x, double y, double z, double yaw, Doing doing, Held held, Held later, float when, double secs) {
    }

    /** Seconds to turn from one thing to the next. */
    private static final double TURNING = 0.45;
    /** And to lie down, or get up. */
    private static final double LYING = 1.6;

    private final Part[] parts;
    private final double[] from;
    final double length;
    private final Moment last = new Moment();

    /** Whether it ends where it starts: else there is nothing to come out of at its start. */
    private boolean round = true;

    /** The same for once: whoever begins it wasn't at its end just before. */
    Timeline once() {
        round = false;
        return this;
    }

    private Timeline(List<Part> all) {
        parts = all.toArray(new Part[0]);
        from = new double[parts.length];
        double t = 0;
        for (int i = 0; i < parts.length; i++) {
            from[i] = t;
            t += parts[i].secs;
        }
        length = t;
    }

    /** Main thread only. */
    void at(double time, Moment out) {
        double t = time % length;
        t = t < 0 ? t + length : t + 0.0; // never -0, which comes before 0
        int i = Arrays.binarySearch(from, t);
        i = i < 0 ? -i - 2 : i;
        double u = t - from[i];
        pose(parts[i], u, out);
        out.into = 1;
        double turning = parts[i].doing == Doing.SLEEP || parts[i == 0 ? parts.length - 1 : i - 1].doing == Doing.SLEEP ? LYING : TURNING;
        if (u < turning && parts.length > 1 && (round || i > 0)) {
            Part b = parts[i == 0 ? parts.length - 1 : i - 1];
            last.tall = out.tall;
            last.style = out.style;
            float speed = out.speed;
            double cycle = out.cycle;
            pose(b, b.secs, last);
            if (parts[i].route == null) {
                // How they came is still to be seen while they stop.
                speed = last.speed;
                cycle = last.cycle;
            }
            out.speed = speed;
            out.cycle = cycle;
            double k = u / turning;
            k = k * k * (3 - 2 * k);
            // A walk starts where the last thing was, a place is stepped onto: both by sliding over from there.
            if (Math.hypot(out.x - last.x, out.z - last.z) < 3) {
                out.x = last.x + (out.x - last.x) * k;
                out.y = last.y + (out.y - last.y) * k;
                out.z = last.z + (out.z - last.z) * k;
            }
            double turn = Math.IEEEremainder(out.yaw - last.yaw, 2 * Math.PI);
            out.yaw = last.yaw + turn * k;
            out.before = last.doing;
            out.beforeSince = last.since;
            out.beforeStep = last.step;
            out.beforePace = last.pace;
            out.into = (float) k;
        }
    }

    private final double[] spot = new double[4];

    private void pose(Part p, double u, Moment out) {
        out.doing = p.doing;
        out.held = p.later != p.held && u >= p.when ? p.later : p.held;
        out.since = (float) u;
        if (p.route == null) {
            out.x = p.x;
            out.y = p.y;
            out.z = p.z;
            out.yaw = p.yaw;
            out.step = 0;
            out.pace = 0;
            return;
        }
        double s = Math.min(p.route.length(), u * p.speed);
        p.route.point(s, spot);
        out.x = spot[0];
        out.y = spot[1];
        out.z = spot[2];
        out.yaw = spot[3];
        out.speed = p.speed;
        out.cycle = stride(p.speed, out.tall, out.style);
        out.step = (float) ((s / out.cycle * 2 * Math.PI + out.style.late()) % (2 * Math.PI));
        out.pace = Math.clamp(p.speed / 1.4f, 0.6f, 1.25f);
    }

    /** Blocks a whole stride takes somebody, two steps: whoever is small takes small ones. */
    static double stride(double speed, float tall, Gait.Style style) {
        return tall * Stride.length((float) speed / tall) * style.length();
    }

    /** The first time from the start on at which the hands change from one thing to another in some part, or NaN. */
    double when(Held from, Held to, int which) {
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].held == from && parts[i].later == to && from != to && which-- == 0) {
                return this.from[i] + parts[i].when;
            }
        }
        return Double.NaN;
    }

    /** When something they do begins, each time, and where: seconds, x and z. */
    List<double[]> all(Doing doing) {
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].route == null && parts[i].doing == doing) {
                out.add(new double[]{from[i], parts[i].x, parts[i].z});
            }
        }
        return out;
    }

    double[] first(Doing doing) {
        return all(doing).getFirst();
    }

    /** A second at which they stand somewhere with nothing in their hands that has to get anywhere: when one can lay down one's work. */
    double rest() {
        double best = 0;
        double most = 0;
        for (int i = 0; i < parts.length; i++) {
            Part p = parts[i];
            if (p.route == null && p.held == p.later && !Piles.goods(p.held) && p.secs > most) {
                most = p.secs;
                best = from[i] + Math.min(p.secs - 0.05, Math.max(TURNING + 0.1, p.secs * 0.5));
            }
        }
        return best;
    }

    /** The same with a while longer spent at each place, so that it takes a set time. */
    Timeline stretched(double to) {
        double stays = 0;
        for (Part p : parts) {
            stays += p.route == null && p.held == p.later ? p.secs : 0;
        }
        List<Part> out = new ArrayList<>();
        double more = to - length;
        for (Part p : parts) {
            boolean waits = p.route == null && p.held == p.later;
            // Where nobody ever stops, they take their time on the way.
            double secs = stays > 0 ? p.secs + (waits ? more * p.secs / stays : 0) : p.secs * to / length;
            float when = stays > 0 ? p.when : (float) (p.when * to / length);
            out.add(new Part(p.route, stays > 0 ? p.speed : (float) (p.speed * length / to), p.x, p.y, p.z, p.yaw, p.doing, p.held, p.later, when, secs));
        }
        return new Timeline(out);
    }

    /** Every time the hands change, some seconds after the start. */
    List<Stock.Hand> hands() {
        List<Stock.Hand> out = new ArrayList<>();
        for (int i = 0; i < parts.length; i++) {
            Part p = parts[i];
            if (p.held != p.later) {
                out.add(new Stock.Hand(from[i] + p.when, p.x, p.y, p.z, p.held, p.later));
            }
        }
        return out;
    }

    static Builder builder() {
        return new Builder();
    }

    static final class Builder {
        private final List<Part> parts = new ArrayList<>();
        private double length;

        private Builder add(Part p) {
            if (p.secs > 1e-3) {
                parts.add(p);
                length += p.secs;
            }
            return this;
        }

        Builder walk(Route r, float speed, Held held) {
            return add(new Part(r, speed, 0, 0, 0, 0, Doing.WALK, held, held, 0, r.length() / speed));
        }

        /** Along a way with a cart behind. */
        Builder haul(Route r, float speed) {
            return add(new Part(r, speed, 0, 0, 0, 0, Doing.HAUL, null, null, 0, r.length() / speed));
        }

        Builder stay(double x, double y, double z, double yaw, Doing doing, Held held, double secs) {
            return add(new Part(null, 0, x, y, z, yaw, doing, held, held, 0, secs));
        }

        /** Picks something up, puts it down, or changes it for something else, half way through. */
        Builder hand(double x, double y, double z, double yaw, Held held, Held later, double secs) {
            return add(new Part(null, 0, x, y, z, yaw, Doing.LIFT, held, later, (float) secs / 2, secs));
        }

        double length() {
            return length;
        }

        boolean isEmpty() {
            return parts.isEmpty();
        }

        Timeline build() {
            return new Timeline(parts);
        }
    }
}
