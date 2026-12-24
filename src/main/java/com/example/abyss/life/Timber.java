package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Cast.Stop;
import com.example.abyss.life.Look.Held;
import com.example.abyss.life.Machines.PitSaw;
import com.example.abyss.life.Walks.Route;
import com.example.abyss.world.gen.island.Buildings;
import com.example.abyss.world.gen.island.IslandProcessor;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownPlan.Kind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.example.abyss.life.Cast.hand;
import static com.example.abyss.life.Cast.in;

/**
 * The town's timber, from the wood to where it is wanted: lumberjacks fell at the edge of the clearing and trim what lies there,
 * carts take the logs to the yard, two saw them into boards with a long saw, and the boards go to the rope, for the port, and to
 * whoever builds in town. What isn't worth sawing is burnt under the bread.
 */
final class Timber {

    private final Cast cast;
    private final List<Mover> movers;
    private final Building cutting;
    private final Building yard;

    private Timber(Cast cast, List<Mover> movers) {
        this.cast = cast;
        this.movers = movers;
        cutting = first(Kind.CUTTING);
        yard = first(Kind.SAWMILL);
    }

    static void gather(Cast cast, List<Mover> movers) {
        Timber t = new Timber(cast, movers);
        double[] pile = null;
        if (t.cutting != null) {
            pile = t.pile();
            t.fell(pile);
        }
        if (t.yard != null) {
            if (pile != null) {
                t.haul(pile);
            }
            t.saw();
            t.deliver();
        }
    }

    private Building first(Kind kind) {
        List<Building> all = cast.map.all(kind);
        return all.isEmpty() ? null : all.getFirst();
    }

    // ------------------------------------------------------------------ in the wood

    /** The height of the ground at a place in the clearing, or NaN. */
    private double ground(double x, double z) {
        return ground(x, cutting.y(), z);
    }

    /** The height of the ground at a place, near a height or the nearest to it, or NaN. */
    private double ground(double x, double near, double z) {
        for (int d = 0; d < 14; d++) {
            for (int sign = -1; sign <= 1; sign += 2) {
                double y = cast.walks.exact(x, near + sign * d, z);
                if (!Double.isNaN(y)) {
                    return y;
                }
            }
        }
        return Double.NaN;
    }

    /** Where the logs lie that wait for the cart: x, y, z and the way they lie, on the most level ground near the clearing's front. */
    private double[] pile() {
        double[] best = null;
        double least = Double.POSITIVE_INFINITY;
        for (double v = 12; v < cutting.deep() - 12; v += 3) {
            for (double u = 14; u < cutting.front() - 14; u += 3) {
                double low = Double.POSITIVE_INFINITY;
                double high = Double.NEGATIVE_INFINITY;
                for (int k = 0; k < 9; k++) {
                    double[] p = cutting.at(u + 11 * (k % 3 - 1), v + 8 * (k / 3 - 1));
                    double y = ground(p[0], p[1]);
                    low = Double.isNaN(y) ? Double.NEGATIVE_INFINITY : Math.min(low, y);
                    high = Math.max(high, y);
                }
                double cost = high - low + v * 0.02;
                if (cost < least) {
                    least = cost;
                    double[] p = cutting.at(u, v);
                    best = new double[]{p[0], low, p[1], cutting.facing(0, 0), u, v};
                }
            }
        }
        if (best != null) {
            double[] a = cutting.at(0, 0);
            double[] b = cutting.at(1, 0);
            best[3] = Math.atan2(b[1] - a[1], b[0] - a[0]);
            movers.add(new Machines.Still(Machines.Still.logs(4, 3), best[0], best[1], best[2], best[3]));
        }
        return best;
    }

    private void fell(double[] pile) {
        double[] m = cutting.at(cutting.front() / 2.0, cutting.deep() / 2.0);
        double wide = Math.hypot(cutting.front(), cutting.deep()) / 8 + 9;
        List<int[]> trees = new ArrayList<>(IslandProcessor.trees(cast.seed, (int) (m[0] - wide), (int) (m[1] - wide), (int) (m[0] + wide), (int) (m[1] + wide)));
        trees.sort(Comparator.comparingDouble(t -> Math.hypot(t[0] - m[0], t[2] - m[1])));
        List<Stop> chops = new ArrayList<>();
        for (int[] t : trees) {
            double tx = t[0] + t[4] / 2.0;
            double tz = t[2] + t[4] / 2.0;
            double d = Math.max(1, Math.hypot(m[0] - tx, m[1] - tz));
            double out = 0.85 + 0.45 * t[4];
            double x = tx + (m[0] - tx) / d * out;
            double z = tz + (m[1] - tz) / d * out;
            double y = cast.walks.exact(x, t[1] + 1, z);
            if (chops.size() < 6 && !Double.isNaN(y) && Math.abs(y - t[1] - 1) < 0.6 && cast.walks.stand(x, y, z, 0.9) >= 0) {
                chops.add(cast.anywhere(new Stop(x, y, z, Math.atan2(tz - z, tx - x), Doing.CHOP, Held.AXE, Held.AXE, cast.about(30), Held.AXE)));
            }
        }
        Stop rest = pile == null ? null : beside(pile, 0, 14, Doing.LEAN, null, 9);
        for (int k = 0; k < 3 && k < chops.size(); k++) {
            List<Stop> day = new ArrayList<>(List.of(chops.get(k)));
            if (k + 3 < chops.size()) {
                day.add(chops.get(k + 3));
            }
            if (rest != null) {
                // One turns to what is down already, and trims it.
                day.add(cast.anywhere(k == 1 ? beside(pile, -7, 10.8, Doing.CHOP, Held.AXE, 18).then(Held.AXE) : beside(pile, 5 * k - 2, 14.5, Doing.DRINK, null, 9).then(Held.AXE)));
            }
            cast.round("lumberjack", Looks.lumberjack(cast.dice()), day);
        }
    }

    /** Next to the pile, some quarter blocks along it and off its middle, looking at it. */
    private Stop beside(double[] pile, double along, double off, Doing doing, Held held, double secs) {
        double cos = Math.cos(pile[3]);
        double sin = Math.sin(pile[3]);
        double x = pile[0] + (along * cos - off * sin) / 4;
        double z = pile[2] + (along * sin + off * cos) / 4;
        double y = ground(x, z);
        return new Stop(x, Double.isNaN(y) ? pile[1] : y, z, Math.atan2(-off * cos, off * sin), doing, held, held, secs, null);
    }

    // ------------------------------------------------------------------ from the wood to the yard

    private void haul(double[] pile) {
        // The cart is left there overnight, so where there is room for all of it, if that is anywhere before the yard.
        for (int k = 0; k < 9; k++) {
            if (haul(pile, new int[]{17, 11, 23}[k % 3], -7 - k / 3 * 4, k == 8)) {
                return;
            }
        }
    }

    private boolean haul(double[] pile, int along, int before, boolean anyway) {
        double[] gate = yard.at(along, before);
        double street = ground(gate[0], yard.y(), gate[1]); // it can run well below the floor
        double[] in = {gate[0], Double.isNaN(street) ? yard.y() : street, gate[1]};
        Stop by = beside(pile, 0, -19, Doing.STAND, null, 1);
        Stop other = beside(pile, 0, 19, Doing.STAND, null, 1);
        for (Stop from : List.of(by, other)) {
            Route out = cast.walks.wide(new double[]{from.x(), from.y(), from.z()}, in);
            Route back = out == null ? null : cast.walks.wide(in, new double[]{from.x(), from.y(), from.z()});
            if (back != null) {
                if (!anyway && !room(Walks.start(back))) {
                    return false;
                }
                // Only one: two would meet on the way, which has room for one.
                Carter.add(cast, movers, "log carter", Looks.lumberjack(cast.dice()), 1.05f, List.of(back), List.of(out), null, Held.LOG, Clock.MORNING);
                return true;
            }
            if (from == other) {
                if (anyway) {
                    cast.lost.add("log carter: no way from the wood to the yard");
                }
            }
        }
        cast.round("log carrier", Looks.lumberjack(cast.dice()), List.of(taking(beside(pile, 6, -13, Doing.LIFT, null, 1.3), null, Held.LOG), hand(yard, 16, 1.5, 16, 8, Held.LOG, null),
                in(yard, 29, 8, 20, 12, Doing.TALK, null, 8)));
        return false;
    }

    /** Whether a cart stands clear of everything behind somebody who stands there and looks along it. */
    private boolean room(double[] at) {
        double axle = 3.4;
        double foot = ground(at[0] - axle * Math.cos(at[3]), at[1], at[2] - axle * Math.sin(at[3]));
        double slope = Double.isNaN(foot) ? 0 : (foot - at[1]) / axle;
        for (double a = -1.2; a > -4.6; a -= 0.25) {
            for (double b = -0.95; b < 1; b += 0.38) {
                double x = at[0] + a * Math.cos(at[3]) - b * Math.sin(at[3]);
                double z = at[2] + a * Math.sin(at[3]) + b * Math.cos(at[3]);
                for (double up = 1.2; up < 1.7; up += 0.2) {
                    if (cast.solid(x, (int) Math.floor((at[1] - a * slope + up) * 4), z)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static Stop taking(Stop s, Held from, Held to) {
        return new Stop(s.x(), s.y(), s.z(), s.yaw(), Doing.LIFT, from, to, 1.3, to);
    }

    // ------------------------------------------------------------------ in the yard

    private void saw() {
        double cut = Buildings.SAW + 0.5;
        double line = Buildings.SAW_LINE + 0.5;
        double[] top = yard.at(cut - 1.6, line);
        double[] foot = yard.at(cut + 1.2, line);
        double[] blade = yard.at(cut, line);
        double yaw = Math.atan2(foot[1] - top[1], foot[0] - top[0]);
        double over = Double.NaN;
        for (int q = 20; q > 8 && Double.isNaN(over); q--) {
            if (com.example.abyss.world.voxel.VoxelType.isSolid(cast.walks.blocks.cube((int) Math.floor(top[0] * 4), (int) Math.floor(yard.y() * 4) + q, (int) Math.floor(top[1] * 4)))) {
                over = (q + 1) / 4.0;
            }
        }
        double high = Double.isNaN(over) ? 3.25 : over;
        double ground = yard.y(); // not the field: what the sawyers' days hold on to stays for good, and this holds all the ways there are
        cast.byDay(movers, new PitSaw(blade[0], yard.y(), blade[1], yaw, high));
        for (int k = 0; k < 2; k++) {
            boolean up = k == 0;
            cast.byDay("sawyer", Looks.sawyer(cast.dice()).size(1.1f, 1), (t, out) -> {
                double u = t % PitSaw.SPELL;
                boolean works = u < PitSaw.WORK;
                Doing saws = up ? Doing.SAW_OVER : Doing.SAW_UNDER;
                Doing rests = up ? Doing.LOOK_OUT : Doing.STAND;
                out.x = up ? top[0] : foot[0];
                out.y = ground + (up ? high : 0);
                out.z = up ? top[1] : foot[1];
                out.yaw = up ? yaw : yaw + Math.PI;
                out.held = null;
                out.step = 0;
                out.pace = 0;
                out.doing = works ? saws : rests;
                out.before = works ? rests : saws;
                out.since = (float) (works ? u : u - PitSaw.WORK);
                out.beforeSince = (float) (works ? PitSaw.SPELL - PitSaw.WORK : PitSaw.WORK);
                out.beforeStep = 0;
                out.beforePace = 0;
                out.into = (float) Math.min(1, out.since / 0.45);
            });
        }
        cast.round("timber master", Looks.timberMaster(), List.of(in(yard, 37.5, 23.5, 37.5, 18, Doing.WEIGH, Held.LEDGER, 18).then(Held.LEDGER),
                in(yard, 29, 30, 22, 38, Doing.WEIGH, Held.LEDGER, 9).then(Held.LEDGER), in(yard, 29, 10, 20, 12, Doing.TALK, Held.LEDGER, 9).then(Held.LEDGER)));
        cast.round("yard hand", Looks.sawyer(cast.dice()), List.of(hand(yard, Buildings.SAW + 8, 23, Buildings.SAW + 8, 30, null, Held.BOARDS), hand(yard, 28.5, 47, 20, 47, Held.BOARDS, null),
                in(yard, 29, 41, 20, 41, Doing.LEAN, null, 7)));
    }

    // ------------------------------------------------------------------ and on

    private void deliver() {
        Stop boards = hand(yard, 28.5, 36, 20, 36, null, Held.BOARDS);
        Building rope = first(Kind.ROPE_STATION);
        if (cast.map.rope != null && rope != null && !rope.inPort()) {
            boolean back = RopeCrew.free(cast.map.rope, rope);
            for (int k = 0; k < 2; k++) {
                cast.round("board carrier", Looks.sawyer(cast.dice()), List.of(boards, RopeCrew.stack(rope, false, back, Held.BOARDS, null), in(yard, 29.5, 39 + k * 4, 20, 40, Doing.STAND, null, 5 + 20 * k)));
            }
        }
        if (cast.boardsFor != null) {
            for (int k = 0; k < 2; k++) {
                cast.round("board carrier", Looks.sawyer(cast.dice()), List.of(boards, cast.boardsFor.put(), in(yard, 29, 33, 20, 36, Doing.LOOK_OUT, null, 9)));
            }
        }
        Building oven = first(Kind.BAKERY);
        if (oven != null) {
            cast.round("firewood carrier", Looks.porter(cast.dice()), List.of(hand(yard, 10, 1.5, 10, 8, null, Held.LOG), Cast.door(oven, false, Doing.LIFT, Held.LOG, 2.6),
                    Cast.door(oven, true, Doing.TALK, null, 7)));
        }
    }
}
