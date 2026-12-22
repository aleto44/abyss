package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Cast.Stop;
import com.example.abyss.life.Look.Held;
import com.example.abyss.world.gen.island.Buildings;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownPlan.Kind;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Where goods lie between one pair of hands and the next: every link of the town's trades is a {@link Pile} that somebody brings to
 * and somebody else takes from ({@link Stock}). What a building has no room for, or a seed no building, isn't there.
 */
final class Stores {

    /** Some of one thing, and where one stands to put it down or take it up. */
    record Pile(Held what, double x, double y, double z, double standX, double standY, double standZ) {

        private double yaw() {
            return Math.atan2(z - standZ, x - standX);
        }

        Stop take() {
            return take(null, what);
        }

        /** Goes off with some of it as something else: with a basket full. */
        Stop take(Held from, Held as) {
            return Cast.hand(standX, standY, standZ, yaw(), from, as);
        }

        Stop put() {
            return put(null);
        }

        /** Puts one down, and takes up what they need for their next work. */
        Stop put(Held then) {
            return Cast.hand(standX, standY, standZ, yaw(), what, then);
        }

        Stop by(Doing doing, Held held, double secs) {
            return Cast.at(standX, standY, standZ, yaw(), doing, held, secs);
        }

        /** The same pile from another side. */
        Pile from(Building b, double u, double v) {
            double[] s = b.at(u, v);
            return new Pile(what, x, y, z, s[0], b.y(), s[1]);
        }
    }

    private final Cast cast;
    private final List<Mover> movers;

    final Building square;
    final Building hall;
    final Building yard;
    final Building market;
    /** The first store by the quay takes in what the ships bring, the last keeps what goes out. */
    final Building store;
    final Building strong;

    final Pile yardCrates;
    final Pile yardSacks;
    final Pile yardFish;
    final Pile storeCrates;
    final Pile storeSacks;
    final Pile cases;
    /** At the racks: as it was caught, and dry. */
    final Pile wetFish;
    final Pile driedFish;
    /** What lies ready on the stalls of the square: bread, greens, meat, fish; from behind. */
    final Pile[] stalls = new Pile[4];
    /** And on the counters of the market, as {@link Buildings#COUNTERS} has them: iron, cloth, salt, rope, glass, wine; from behind. */
    final Pile[] counters = new Pile[6];
    static final Held[] WARES = {Held.BARS, Held.CLOTH, Held.SACK, Held.COIL, Held.CRATE, Held.KEG};
    /** Who buys there goes off with a basket; or with the thing itself. */
    private static final boolean[] SMALL = {false, true, true, false, true, false};

    Stores(Cast cast, List<Mover> movers) {
        this.cast = cast;
        this.movers = movers;
        square = first(Kind.SQUARE);
        hall = first(Kind.TOWN_HALL);
        yard = first(Kind.YARD);
        market = first(Kind.MARKET);
        List<Building> stores = cast.map.all(Kind.WAREHOUSE);
        store = stores.isEmpty() ? null : stores.getFirst();
        strong = stores.isEmpty() ? null : stores.getLast();
        yardCrates = pile(yard, Held.CRATE, 32, 9, 32, 15.5, 3, 2, 12);
        yardSacks = pile(yard, Held.SACK, 48, 9, 48, 15.5, 2, 2, 10);
        yardFish = pile(yard, Held.CATCH, 62, 9, 62, 15.5, 2, 2, 4);
        storeCrates = pile(store, Held.CRATE, 31, 43, 29, 37, 2, 2, 12);
        storeSacks = pile(store, Held.SACK, 21, 43, 21, 37, 2, 2, 10);
        cases = pile(strong, Held.CASE, 24, strong == store ? 48 : 43, 24, strong == store ? 42 : 37, 2, 2, 6);
        Building racks = first(Kind.FISH_RACKS);
        wetFish = pile(racks, Held.CATCH, 39, 10, 32, 10, 2, 1, 2);
        driedFish = pile(racks, Held.CATCH, 9, 20, 16, 20, 2, 1, 2);
        for (int k = 0; k < 4 && square != null; k++) {
            int x = (k & 1) == 0 ? 5 : square.front() - 21;
            int z = k < 2 ? 5 : square.deep() - 16;
            Held what = new Held[]{Held.LOAF, Held.BASKET, Held.MEAT, Held.CATCH}[k];
            stalls[k] = pile(square, what, Held.BASKET, k == 1 ? 1 : 3, 4, x + 8, z + 5.4, x + 8, z + 11.5, 3, 1, k == 0 ? 6 : 3);
        }
        for (int k = 0; k < 6 && market != null; k++) {
            int x = Buildings.COUNTERS[k % 3];
            int[] row = Buildings.COUNTER_ROWS[k / 3];
            Held what = WARES[k];
            boolean long_ = what == Held.BARS || what == Held.CLOTH;
            counters[k] = pile(market, what, SMALL[k] ? Held.BASKET : what, SMALL[k] ? 4 : 1, 4, x + 5, row[0], x + 4.5, row[1], long_ ? 1 : 2, long_ ? 4 : 1, long_ ? 8 : 4);
        }
    }

    Building first(Kind kind) {
        List<Building> all = cast.map.all(kind);
        return all.isEmpty() ? null : all.getFirst();
    }

    /** The one of a kind that is nearest to another building, of those in the same place. */
    Building nearest(Kind kind, Building to) {
        double[] p = to.door();
        return cast.map.all(kind).stream().filter(b -> b.inPort() == to.inPort()).min(Comparator.comparingDouble(b -> {
            double[] q = b.door();
            return Math.hypot(p[0] - q[0], p[1] - q[1]);
        })).orElse(null);
    }

    /** A pile on a building's floor: its middle, and where one stands by it, in quarter blocks along the front and back from it; null without the building. */
    Pile pile(Building b, Held what, double u, double v, double su, double sv, int across, int deep, int most) {
        return pile(b, what, what, 1, 0, u, v, su, sv, across, deep, most);
    }

    /** @param up how many quarter blocks over the floor it lies: on a counter */
    Pile pile(Building b, Held what, Held as, int parts, double up, double u, double v, double su, double sv, int across, int deep, int most) {
        return pile(b, what, as, parts, up, u, v, su, sv, across, deep, most, 1);
    }

    /** @param least how many there always are: 0 for what is used up */
    Pile pile(Building b, Held what, Held as, int parts, double up, double u, double v, double su, double sv, int across, int deep, int most, int least) {
        if (b == null) {
            return null;
        }
        double[] p = b.at(u, v);
        double[] s = b.at(su, sv);
        double[] q = b.at(u + 1, v);
        Pile out = new Pile(what, p[0], b.y() + up / 4, p[1], s[0], b.y(), s[1]);
        movers.add(new Stock(what, as, parts, out.x, out.y, out.z, Math.atan2(q[1] - p[1], q[0] - p[0]), across, deep, most, least));
        if (up == 0) {
            cast.walks.avoid(p[0], p[1], 0.9, 0.9);
        }
        return out;
    }

    /** The top of the earth at a place, whatever grows on it, in quarter blocks. */
    private int earth(double x, double near, double z) {
        for (int q = (int) (near * 4) + 56; q > near * 4 - 56; q--) {
            int id = cast.walks.blocks.cube((int) Math.floor(x * 4), q - 1, (int) Math.floor(z * 4));
            if (VoxelType.isSolid(id) && VoxelType.byId(id) != VoxelType.CROP) {
                return q;
            }
        }
        return Integer.MIN_VALUE;
    }

    /** One in a field, where its terraces are level, near a place; null if they are nowhere. */
    Pile outside(Building field, Held what, double u, double v, int across, int deep, int most) {
        double best = Double.POSITIVE_INFINITY;
        double bu = 0;
        double bv = 0;
        for (double du = 12; du < field.front() - 12; du += 2) {
            for (double dv = 12; dv < field.deep() - 18; dv += 2) {
                double far = Math.hypot(du - u, dv - v);
                if (far >= best) {
                    continue;
                }
                boolean level = true;
                double[] c = field.at(du, dv);
                int q = earth(c[0], field.y(), c[1]);
                for (int k = 0; k < 12 && level; k++) {
                    double[] p = field.at(du + (k % 3 - 1) * 5, dv + (k / 3 - 1) * 5);
                    level = earth(p[0], field.y(), p[1]) == q;
                }
                if (level) {
                    best = far;
                    bu = du;
                    bv = dv;
                }
            }
        }
        if (best == Double.POSITIVE_INFINITY) {
            return null;
        }
        u = bu;
        v = bv;
        double[] p = field.at(u, v);
        double[] s = field.at(u, v + 6);
        double y = earth(p[0], field.y(), p[1]) / 4.0;
        double stand = ground(s[0], y, s[1]);
        if (Double.isNaN(stand)) {
            return null;
        }
        double[] q = field.at(u + 1, v);
        Pile out = new Pile(what, p[0], y, p[1], s[0], stand, s[1]);
        movers.add(new Stock(what, what, 1, out.x, out.y, out.z, Math.atan2(q[1] - p[1], q[0] - p[0]), across, deep, most, 1));
        return out;
    }

    /** The height of the ground at a place, near a height or the nearest to it, or NaN. */
    double ground(double x, double near, double z) {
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

    /** The same stop, at the height of the ground there: fields follow the slope. */
    Stop grounded(Stop s) {
        for (int d = 0; d < 10; d++) {
            for (int sign = -1; sign <= 1; sign += 2) {
                long at = cast.walks.stand(s.x(), s.y() + sign * d, s.z(), 1);
                if (at >= 0) {
                    return new Stop(s.x(), Walks.place(at)[1], s.z(), s.yaw(), s.doing(), s.held(), s.later(), s.secs(), s.carry());
                }
            }
        }
        return s;
    }

    private int buyers;
    private int cooks;

    /** Buying something, at a stall or a counter, the next one each time: a few words, and off with a full basket. Empty where there is nothing to buy. */
    List<Stop> shopping() {
        return shopping(buyers++, false, cast.dice());
    }

    private List<Stop> shopping(int which, boolean food, int dice) {
        List<Pile> from = new ArrayList<>();
        for (int k = 0; k < 6 && market != null && !food; k++) {
            if (SMALL[k]) {
                from.add(customer(k, Math.floorMod(dice >> 8, 5) - 2));
            }
        }
        // The stalls after the market: they have the kitchens' custom as well.
        for (int k = 0; k < 4 && square != null; k++) {
            int x = (k & 1) == 0 ? 5 : square.front() - 21;
            int z = k < 2 ? 5 : square.deep() - 16;
            from.add(stalls[k].from(square, x + 8 + Math.floorMod(dice >> 8, 5) - 2, z - 1.5));
        }
        if (from.isEmpty()) {
            return List.of();
        }
        Pile p = from.get(which % from.size());
        return List.of(p.by((dice >> 9 & 1) == 0 ? Doing.TALK : Doing.LISTEN, null, cast.about(10)), p.take(null, Held.BASKET));
    }

    /** Something to eat from one of the stalls on the square. */
    List<Stop> food() {
        return square == null ? List.of() : shopping(cooks++, true, cast.dice());
    }

    /** A counter of the market from the buyers' side. */
    Pile customer(int k, double aside) {
        return counters[k].from(market, Buildings.COUNTERS[k % 3] + 4.5 + aside, Buildings.COUNTER_ROWS[k / 3][2]);
    }
}
