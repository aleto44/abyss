package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Look.Held;
import com.example.abyss.life.Walks.Route;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownMap.Building;

import java.util.List;

/**
 * Who works a station of the long rope. Four walk the bars under the wheel round until a crate has come to its end, then let the
 * rope stand; one hand carries goods between it and the stack along one wall, the other boards between it and the stack along the
 * other; and when both have stepped back the rope goes on. Goods go up to the town, boards down to the port. All of it goes by
 * the rope's own time, so what leaves a crate appears in somebody's arms.
 */
final class RopeCrew {

    /** Quarter blocks from the wheel's middle to a crate that stands at its end, from there to whoever reaches into it, and to where they wait while it swings in. */
    private static final double RIM = 14;
    private static final double REACH = 6.2;
    private static final double CLEAR = 9.6;
    private static final double PACE = 1.55;

    private final Building b;
    private final double middle;
    /** Along the building: the crate that stands, and which end of the building it is towards. */
    private final double at;
    private final int side;
    private final Timeline goods;
    private final Timeline boards;

    RopeCrew(TownMap.Rope rope, Building b, List<Mover> movers, Cast cast) {
        this.b = b;
        middle = b.front() / 2.0;
        double[] end = rope.end(b.inPort());
        double half = b.deep() / 2.0;
        side = away(end, half - RIM) < away(end, half + RIM) ? -1 : 1;
        at = half + side * RIM;
        goods = b.inPort() ? putGoods(rope.every()) : takeGoods(rope.every());
        boards = b.inPort() ? takeBoards(rope.every()) : putBoards(rope.every());
        cast.crew("rope loader", Looks.docker(cast.dice()), Looks::docker, (t, out) -> goods.at(t, out));
        cast.crew("rope loader", Looks.docker(cast.dice()), Looks::docker, (t, out) -> boards.at(t, out));

        double[] c = b.at(middle, half);
        double ox = end[0] - c[0];
        double oz = end[2] - c[1];
        int way = ox * Math.sin(end[3]) - oz * Math.cos(end[3]) > 0 ? 1 : -1;
        Machines.Turning turning = t -> way * rope.turned(t);
        movers.add(new Machines.Bars(c[0], b.y(), c[1], 2.5f, turning));
        for (int k = 0; k < 4; k++) {
            cast.crew("rope hand", Looks.crew(cast.dice()), Looks::crew, Person.pushing(c[0], b.y(), c[1], 1.95, k, turning));
        }
    }

    private double away(double[] end, double v) {
        double[] p = b.at(middle, v);
        return Math.hypot(p[0] - end[0], p[1] - end[2]);
    }

    /** What is in the crate that stands here, some seconds after it came: see {@link Machines.Handling}. */
    int inCrate(double since) {
        if (b.inPort()) {
            int put = since < goods.when(Held.SACK, null, 0) ? 0 : since < goods.when(Held.CRATE, null, 0) ? 1 : 2;
            return put + (since < boards.when(null, Held.BOARDS, 0) ? 4 : 0);
        }
        int left = since < goods.when(null, Held.SACK, 0) ? 2 : since < goods.when(null, Held.CRATE, 0) ? 1 : 0;
        return left + (since < boards.when(Held.BOARDS, null, 0) ? 0 : 4);
    }

    // ------------------------------------------------------------------ places in the station

    private double[] crate(boolean ofGoods, double out) {
        return new double[]{middle + (ofGoods ? -2.6 : 2.6), at + side * out};
    }

    private double[] stack(boolean ofGoods) {
        return new double[]{ofGoods ? 11.5 : b.front() - 13, side < 0 ? 11 : b.deep() - 11};
    }

    private double yaw(double[] from, double u, double v) {
        double[] a = b.at(from[0], from[1]);
        double[] c = b.at(u, v);
        return Math.atan2(c[1] - a[1], c[0] - a[0]);
    }

    private double toStack(boolean ofGoods) {
        double[] s = stack(ofGoods);
        return yaw(s, ofGoods ? 0 : b.front(), s[1]);
    }

    private double toCrate(boolean ofGoods, double out) {
        double[] p = crate(ofGoods, out);
        return yaw(p, p[0], at);
    }

    private Route way(double[] from, double[] to) {
        int n = (int) Math.max(2, Math.hypot(to[0] - from[0], to[1] - from[1]) / 2);
        float[] x = new float[n];
        float[] y = new float[n];
        float[] z = new float[n];
        for (int k = 0; k < n; k++) {
            double f = k / (n - 1.0);
            double[] p = b.at(from[0] + (to[0] - from[0]) * f, from[1] + (to[1] - from[1]) * f);
            x[k] = (float) p[0];
            y[k] = b.y();
            z[k] = (float) p[1];
        }
        return new Route(x, y, z);
    }

    // ------------------------------------------------------------------ what they do from one stop to the next

    /** One line of work: the steps in it, in quarter blocks of the building. */
    private final class Work {
        private final Timeline.Builder t = Timeline.builder();
        private final boolean ofGoods;

        Work(boolean ofGoods) {
            this.ofGoods = ofGoods;
        }

        Work go(double[] from, double[] to, Held held) {
            t.walk(way(from, to), (float) PACE, held);
            return this;
        }

        Work atCrate(Held from, Held to) {
            return hand(crate(ofGoods, REACH), toCrate(ofGoods, REACH), from, to);
        }

        Work atStack(Held from, Held to) {
            return hand(stack(ofGoods), toStack(ofGoods), from, to);
        }

        private Work hand(double[] p, double yaw, Held from, Held to) {
            double[] w = b.at(p[0], p[1]);
            t.hand(w[0], b.y(), w[1], yaw, from, to, 1.25);
            return this;
        }

        Work stay(double[] p, double yaw, Doing doing, Held held, double secs) {
            double[] w = b.at(p[0], p[1]);
            t.stay(w[0], b.y(), w[1], yaw, doing, held, secs);
            return this;
        }

        /** Waits for the next crate where it doesn't swing, until the time is up. */
        Timeline await(Held held, double until) {
            return stay(crate(ofGoods, CLEAR), toCrate(ofGoods, CLEAR), held == null ? Doing.LOOK_OUT : Doing.STAND, held, until - t.length()).t.build();
        }
    }

    private Timeline takeGoods(double every) {
        double[] wait = crate(true, CLEAR);
        double[] near = crate(true, REACH);
        double[] stack = stack(true);
        return new Work(true).go(wait, near, null).atCrate(null, Held.SACK).go(near, stack, Held.SACK).atStack(Held.SACK, null).go(stack, near, null)
                .atCrate(null, Held.CRATE).go(near, stack, Held.CRATE).atStack(Held.CRATE, null).stay(stack, toStack(true) + 2, Doing.LEAN, null, 6)
                .go(stack, wait, null).await(null, every);
    }

    private Timeline putBoards(double every) {
        double[] wait = crate(false, CLEAR);
        double[] near = crate(false, REACH);
        double[] stack = stack(false);
        // Once it is empty.
        double empty = goods.when(null, Held.CRATE, 0);
        return new Work(false).stay(wait, toCrate(false, CLEAR), Doing.STAND, Held.BOARDS, empty - 0.5).go(wait, near, Held.BOARDS).atCrate(Held.BOARDS, null)
                .go(near, wait, null).stay(wait, toCrate(false, CLEAR), Doing.WAVE, null, 1.5).go(wait, stack, null).atStack(null, Held.BOARDS).go(stack, wait, Held.BOARDS)
                .await(Held.BOARDS, every);
    }

    private Timeline takeBoards(double every) {
        double[] wait = crate(false, CLEAR);
        double[] near = crate(false, REACH);
        double[] stack = stack(false);
        return new Work(false).go(wait, near, null).atCrate(null, Held.BOARDS).go(near, stack, Held.BOARDS).atStack(Held.BOARDS, null)
                .stay(stack, toStack(false) - 2, Doing.LOOK_OUT, null, 9).go(stack, wait, null).await(null, every);
    }

    private Timeline putGoods(double every) {
        double[] wait = crate(true, CLEAR);
        double[] near = crate(true, REACH);
        double[] stack = stack(true);
        return new Work(true).stay(wait, toCrate(true, CLEAR), Doing.STAND, Held.SACK, 1.4).go(wait, near, Held.SACK).atCrate(Held.SACK, null).go(near, stack, null)
                .atStack(null, Held.CRATE).go(stack, near, Held.CRATE).atCrate(Held.CRATE, null).go(near, wait, null).stay(wait, toCrate(true, CLEAR), Doing.WAVE, null, 1.5)
                .go(wait, stack, null).atStack(null, Held.SACK).go(stack, wait, Held.SACK).await(Held.SACK, every);
    }

    // ------------------------------------------------------------------ for those who bring and fetch

    /** Where one takes from a station's stack, or adds to it: at the end the rope's own hands don't use. */
    static Cast.Stop stack(Building b, boolean goods, boolean farEnd, Held from, Held to) {
        double u = goods ? 11.5 : b.front() - 13;
        double v = farEnd ? b.deep() - 10 : 10;
        return Cast.hand(b, u, v, goods ? 0 : b.front(), v, from, to);
    }

    /** Whether the end those use is the building's back. */
    static boolean free(TownMap.Rope rope, Building b) {
        double[] end = rope.end(b.inPort());
        double[] front = b.at(b.front() / 2.0, 0);
        double[] back = b.at(b.front() / 2.0, b.deep());
        return Math.hypot(front[0] - end[0], front[1] - end[2]) < Math.hypot(back[0] - end[0], back[1] - end[2]);
    }
}
