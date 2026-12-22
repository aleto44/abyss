package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Look.Held;
import com.example.abyss.life.Walks.Route;

import java.util.List;

/**
 * Someone who goes to and fro with a cart: pulls it to a place, steps out from between the shafts and loads or unloads it, steps
 * back in and turns it round. The cart has a time of its own ({@link Machines.Cart}), for it stays where it is meanwhile.
 */
final class Carter {

    /** Seconds a cart stands to be loaded or unloaded, and to be turned. */
    private static final double STANDS = 16;
    private static final double TURNS = 3.2;
    /** Blocks from the puller's place to where one reaches into the cart: to the side, and back. */
    private static final double ASIDE = 1.35;
    private static final double BACK = 2.6;
    private static final float STEP = 1.5f;

    private final Walks walks;
    private final Timeline.Builder cart = Timeline.builder();
    private final Timeline.Builder person = Timeline.builder();

    private Carter(Walks walks) {
        this.walks = walks;
    }

    /**
     * Adds a carter and their cart.
     *
     * @param out    the ways there, one after another
     * @param back   the ways back
     * @param there  what is in it on the way there, {@code home} on the way back
     * @param offset how far into their round they are at the start, from 0 to 1
     */
    static void add(Cast cast, List<Mover> movers, String role, Look look, float speed, List<Route> out, List<Route> back, Held there, Held home, double offset) {
        Carter c = new Carter(cast.walks);
        c.go(out, speed, there);
        c.stop(end(out), Walks.start(back.getFirst())[3], there, home);
        c.go(back, speed, home);
        c.stop(end(back), Walks.start(out.getFirst())[3], home, there);
        Timeline line = c.person.build();
        double ahead = line.length * offset;
        Machines.Cart cart = new Machines.Cart(c.cart.build(), ahead, cast.walks);
        cast.minding(role, look, (t, m) -> {
            line.at(t + ahead, m);
            if (m.doing == Doing.HAUL) {
                m.yaw = cart.yaw(t + ahead);
            }
        });
        movers.add(cart);
    }

    private static double[] end(List<Route> ways) {
        double[] p = new double[4];
        Route last = ways.getLast();
        last.point(last.length(), p);
        return p;
    }

    private void go(List<Route> ways, float speed, Held load) {
        for (Route r : ways) {
            cart.walk(r, speed, load);
            person.haul(r, speed);
        }
    }

    private void stop(double[] p, double then, Held from, Held to) {
        cart.hand(p[0], p[1], p[2], p[3], from, to, STANDS);
        double fx = Math.cos(p[3]);
        double fz = Math.sin(p[3]);
        int side = free(p, fx, fz, 1) ? 1 : free(p, fx, fz, -1) ? -1 : 0;
        if (side == 0) {
            person.stay(p[0], p[1], p[2], p[3], Doing.LOOK_OUT, null, STANDS);
        } else {
            float[] x = {(float) p[0], (float) (p[0] - fz * side * ASIDE), (float) (p[0] - fz * side * ASIDE - fx * BACK)};
            float[] y = {(float) p[1], (float) p[1], (float) p[1]};
            float[] z = {(float) p[2], (float) (p[2] + fx * side * ASIDE), (float) (p[2] + fx * side * ASIDE - fz * BACK)};
            Route round = new Route(x, y, z);
            Route in = new Route(new float[]{x[2], x[1], x[0]}, y, new float[]{z[2], z[1], z[0]});
            double work = STANDS - 2 * round.length() / STEP;
            person.walk(round, STEP, null).stay(x[2], y[2], z[2], Math.atan2(-fx * side, fz * side), Doing.LIFT, null, work).walk(in, STEP, null);
        }
        double turn = Math.IEEEremainder(then - p[3], 2 * Math.PI);
        int steps = 8;
        for (int k = 1; k <= steps; k++) {
            double yaw = p[3] + turn * k / steps;
            cart.stay(p[0], p[1], p[2], yaw, Doing.HAUL, to, TURNS / steps);
            person.stay(p[0], p[1], p[2], yaw, Doing.HAUL, null, TURNS / steps);
        }
    }

    private boolean free(double[] p, double fx, double fz, int side) {
        for (double back : new double[]{0, BACK}) {
            double y = walks.exact(p[0] - fz * side * ASIDE - fx * back, p[1], p[2] + fx * side * ASIDE - fz * back);
            if (Double.isNaN(y) || Math.abs(y - p[1]) > 0.4) {
                return false;
            }
        }
        return true;
    }
}
