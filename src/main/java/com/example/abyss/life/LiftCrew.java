package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Look.Held;
import com.example.abyss.life.Machines.Load;
import com.example.abyss.life.Walks.Route;
import com.example.abyss.world.gen.island.Lift;

import java.util.List;

/**
 * The people of a lift's two stations and all they move. As a car comes in, a hand at each end takes out what came with it
 * and puts in what waits, then clears the platform for the next car; finds go up, goods go down. All of it goes by the
 * lift's own time, so a crate leaves the car as it appears in somebody's arms. A crew walks the capstan round while the cars
 * are on their way.
 */
final class LiftCrew {

    /** Radians the capstan turns a second at full speed, how far out its crew walks, and how many push at the top and at the foot. */
    private static final double TURN = 0.52;
    private static final double RADIUS = 1.85;
    private static final int TOP = 4;
    private static final int FOOT = 2;

    private final Lift lift;
    private final double half;
    private final Timeline[] hands = new Timeline[2];

    LiftCrew(Lift lift, List<Mover> movers, Cast cast) {
        this.lift = lift;
        half = lift.cycle() / 2.0;
        for (int end = 0; end < 2; end++) {
            hands[end] = hand(end == 1);
            station(end == 1, movers, cast);
        }
        for (int car = 0; car < 2; car++) {
            movers.add(new Machines.Car(lift, car, this::load));
        }
    }

    // ------------------------------------------------------------------ places on a platform

    /** The same at both ends: {@code a} blocks towards the car from the platform's middle, {@code b} to the right. */
    private double x(boolean foot, double a, double b) {
        return foot ? lift.x(lift.length - a, -b) : lift.x(a, b);
    }

    private double z(boolean foot, double a, double b) {
        return foot ? lift.z(lift.length - a, -b) : lift.z(a, b);
    }

    private double yaw(boolean foot, double a, double b) {
        return Math.atan2(z(foot, a, b) - z(foot, 0, 0), x(foot, a, b) - x(foot, 0, 0));
    }

    private float y(boolean foot) {
        return foot ? lift.footY : lift.topY;
    }

    private Route way(boolean foot, double... ab) {
        int n = ab.length / 2;
        // A point every half block or so, so that corners are turned, not snapped round.
        java.util.List<double[]> points = new java.util.ArrayList<>();
        for (int i = 1; i < n; i++) {
            double a0 = ab[i * 2 - 2];
            double b0 = ab[i * 2 - 1];
            double a1 = ab[i * 2];
            double b1 = ab[i * 2 + 1];
            int steps = Math.max(1, (int) Math.round(Math.hypot(a1 - a0, b1 - b0) / 0.4));
            for (int k = i == 1 ? 0 : 1; k <= steps; k++) {
                points.add(new double[]{a0 + (a1 - a0) * k / steps, b0 + (b1 - b0) * k / steps});
            }
        }
        float[] x = new float[points.size()];
        float[] y = new float[x.length];
        float[] z = new float[x.length];
        for (int i = 0; i < x.length; i++) {
            double[] p = points.get(i);
            x[i] = (float) x(foot, p[0], p[1]);
            y[i] = y(foot);
            z[i] = (float) z(foot, p[0], p[1]);
        }
        return new Route(x, y, z);
    }

    // ------------------------------------------------------------------ the hand

    private static final double SET_IN = 1.1;
    private static final double SET_OUT = -0.3;
    private static final double SET_SIDE = 3.2;

    /** What a hand does in a whole round: twice the same, once for each side. {@code foot} says which end. */
    private Timeline hand(boolean foot) {
        Held comes = foot ? Held.CRATE : Held.CHEST;
        Held goes = foot ? Held.CHEST : Held.CRATE;
        double store = foot ? -1 : 1;
        Timeline.Builder t = Timeline.builder();
        for (int h = 0; h < 2; h++) {
            double s = h == 0 ? 1 : -1;
            double out = yaw(foot, 0, s);
            double end = half * (h + 1);
            // The car is in: what came with it out, what waits in.
            stay(t, foot, 1.9, 3 * s, yaw(foot, 1, 0), Doing.LOOK_OUT, 0.6);
            t.walk(way(foot, 1.9, 3 * s, 3.2, 2.3 * s, 4.4, 2 * s), 1.8f, null);
            hand(t, foot, 4.4, 2 * s, out, null, comes, 1.3);
            t.walk(way(foot, 4.4, 2 * s, 3, 2.3 * s, 1.6, SET_SIDE * s, SET_OUT, SET_SIDE * s), 1.7f, comes);
            hand(t, foot, SET_OUT, SET_SIDE * s, out, comes, null, 1.1);
            t.walk(way(foot, SET_OUT, SET_SIDE * s, SET_IN, SET_SIDE * s), 1.7f, null);
            hand(t, foot, SET_IN, SET_SIDE * s, out, null, goes, 1.1);
            t.walk(way(foot, SET_IN, SET_SIDE * s, 3, 2.3 * s, 4.4, 2 * s), 1.7f, goes);
            hand(t, foot, 4.4, 2 * s, out, goes, null, 1.3);
            t.walk(way(foot, 4.4, 2 * s, 3.2, 2.3 * s, 1.9, 3 * s), 1.8f, null);
            double off = half * h + lift.pause() + 1.5;
            stay(t, foot, 1.9, 3 * s, yaw(foot, 1, 0.1 * s), Doing.WAVE, Math.max(0.5, off - t.length()));
            // It is off: the platform is cleared, and set for the other side.
            Route first = way(foot, 1.9, 3 * s, SET_OUT, SET_SIDE * s);
            Route in = s == store ? way(foot, SET_OUT, SET_SIDE * s, -4.4, 3 * s) : way(foot, SET_OUT, SET_SIDE * s, 0.7, 2.4 * s, 0.7, -2.4 * s, -0.4, -3.1 * s, -4.4, -3 * s);
            Route back = s == store ? way(foot, -4.4, 3 * s, -0.4, 3.1 * s, 0.7, 2.4 * s, 0.7, -2.4 * s, SET_IN, -SET_SIDE * s) : way(foot, -4.4, -3 * s, SET_IN, -SET_SIDE * s);
            Route last = way(foot, SET_IN, -SET_SIDE * s, 1.9, -3 * s);
            double left = end - t.length() - 4 * 1.1 - 0.8;
            float speed = (float) Math.clamp((first.length() + in.length() + back.length() + last.length()) / left, 1.5, 6);
            t.walk(first, speed, null);
            hand(t, foot, SET_OUT, SET_SIDE * s, out, null, comes, 1.1);
            t.walk(in, speed, comes);
            hand(t, foot, -4.4, 3 * store, yaw(foot, -0.3, store), comes, null, 1.1);
            hand(t, foot, -4.4, 3 * store, yaw(foot, 0.3, store), null, goes, 1.1);
            t.walk(back, speed, goes);
            hand(t, foot, SET_IN, -SET_SIDE * s, -s > 0 ? yaw(foot, 0, 1) : yaw(foot, 0, -1), goes, null, 1.1);
            t.walk(last, speed, null);
            stay(t, foot, 1.9, -3 * s, yaw(foot, 1, 0.4 * s), h == 0 ? Doing.STAND : Doing.LOOK_OUT, end - t.length());
        }
        return t.build();
    }

    private void stay(Timeline.Builder t, boolean foot, double a, double b, double yaw, Doing doing, double secs) {
        t.stay(x(foot, a, b), y(foot), z(foot, a, b), yaw, doing, null, secs);
    }

    private void hand(Timeline.Builder t, boolean foot, double a, double b, double yaw, Held from, Held to, double secs) {
        t.hand(x(foot, a, b), y(foot), z(foot, a, b), yaw, from, to, secs);
    }

    /** What is in a car, by the lift's time: the same moments as in {@link #hand}. */
    Load load(int car, double time) {
        // At the top in the half with the car's own number, at the foot in the other.
        for (int h = 0; h < 2; h++) {
            double t = time - h * half;
            if (t < 0 || t >= half) {
                continue;
            }
            boolean foot = h != car;
            Held comes = foot ? Held.CRATE : Held.CHEST;
            Held goes = foot ? Held.CHEST : Held.CRATE;
            Timeline hand = hands[foot ? 1 : 0];
            return time < hand.when(null, comes, h * 2) ? load(comes) : time < hand.when(goes, null, h * 2) ? Load.NONE : load(goes);
        }
        return Load.NONE;
    }

    private static Load load(Held h) {
        return h == Held.CRATE ? Load.GOODS : Load.FINDS;
    }

    // ------------------------------------------------------------------ a station

    private void station(boolean foot, List<Mover> movers, Cast cast) {
        Held comes = foot ? Held.CRATE : Held.CHEST;
        Held goes = foot ? Held.CHEST : Held.CRATE;
        Timeline hand = hands[foot ? 1 : 0];
        float y = y(foot);
        double angle = yaw(foot, 1, 0);
        for (int side = 0; side < 2; side++) {
            double s = side == 0 ? 1 : -1;
            // Put down in this side's half, taken away in the same.
            double put = hand.when(comes, null, side * 2);
            double gone = hand.when(null, comes, side * 2 + 1);
            movers.add(new Machines.Waiting(x(foot, SET_OUT, 4.4 * s), y, z(foot, SET_OUT, 4.4 * s), angle, t -> {
                double at = lift.at(t);
                return at >= put && at < gone ? load(comes) : Load.NONE;
            }));
            // Taken in this side's half, put there in the one before.
            double taken = hand.when(null, goes, side * 2);
            double set = hand.when(goes, null, (1 - side) * 2 + 1);
            movers.add(new Machines.Waiting(x(foot, SET_IN, 4.4 * s), y, z(foot, SET_IN, 4.4 * s), angle, t -> {
                double at = lift.at(t);
                boolean there = set < taken ? at >= set && at < taken : at >= set || at < taken;
                return there ? load(goes) : Load.NONE;
            }));
        }
        double turns = TURN * lift.trip() * (foot ? 1 : -1);
        Machines.Turning turning = t -> turns * lift.gone(lift.at(t)) + 0.4;
        double cx = x(foot, Lift.CAPSTAN, 0);
        double cz = z(foot, Lift.CAPSTAN, 0);
        movers.add(new Machines.Bars(cx, y, cz, Lift.BARS, turning));
        for (int i = 0; i < (foot ? FOOT : TOP); i++) {
            cast.crew("capstan hand", Looks.crew(cast.dice()), Looks::crew, Person.pushing(cx, y, cz, RADIUS, foot ? i * 2 : i, turning));
        }
        cast.crew(foot ? "ledge hand" : "lift hand", Looks.hand(cast.dice()), Looks::hand, (t, out) -> hand.at(lift.at(t), out));
        if (foot) {
            // Finds from the bench into the crate, and each into the book.
            Timeline sorter = Timeline.builder()
                    .hand(x(true, -3.4, 3.7), y, z(true, -3.4, 3.7), yaw(true, 0.2, 1), null, Held.FIND, 1.8)
                    .stay(x(true, -3.6, 3.6), y, z(true, -3.6, 3.6), yaw(true, 0, 1), Doing.WEIGH, Held.FIND, 3.4)
                    .hand(x(true, -4.3, 3.2), y, z(true, -4.3, 3.2), yaw(true, -1, 1), Held.FIND, null, 1.8)
                    .stay(x(true, -3.9, 3.4), y, z(true, -3.9, 3.4), yaw(true, 0.2, -1), Doing.WEIGH, Held.LEDGER, 5).build();
            cast.idle("finds sorter", Looks.clerk(cast.dice()), sorter);
        } else {
            Timeline keeper = Timeline.builder()
                    .stay(x(false, 1.7, 0), y, z(false, 1.7, 0), yaw(false, 1, 0.1), Doing.LOOK_OUT, Held.LEDGER, 9)
                    .stay(x(false, 1.7, 0), y, z(false, 1.7, 0), yaw(false, 0.4, 1), Doing.WEIGH, Held.LEDGER, 8)
                    .stay(x(false, 1.7, 0), y, z(false, 1.7, 0), yaw(false, 0.4, -1), Doing.TALK, Held.LEDGER, 6).build();
            cast.idle("lift keeper", Looks.keeper(), keeper);
            cast.hours(18, 6);
            cast.idle("lift keeper", Looks.keeper(), keeper);
            cast.hours();
        }
    }
}
