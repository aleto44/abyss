package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Cast.Stop;
import com.example.abyss.life.Look.Held;
import com.example.abyss.life.Machines.Load;
import com.example.abyss.life.Walks.Route;
import com.example.abyss.world.gen.island.Lift;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownPlan.Kind;
import com.example.abyss.world.gen.island.TownPlan.Street;

import java.util.ArrayList;
import java.util.List;

import static com.example.abyss.life.Cast.at;
import static com.example.abyss.life.Cast.door;
import static com.example.abyss.life.Cast.hand;
import static com.example.abyss.life.Cast.in;

/**
 * Who lives in a town and its port, and what each of them does all day. The work follows from what is there: a smith where there
 * is a smithy, hands at each end of the rope, someone to carry what one place makes to where it is wanted. Goods come from the
 * port and go down the pit; finds come up and go to the hall.
 */
final class Townsfolk {

    private final Cast cast;
    private final TownMap map;
    private final List<Mover> movers;

    private final Building square;
    private final Building hall;
    private final Building yard;
    private final List<double[]> townStreets = new ArrayList<>();
    private final List<double[]> portStreets = new ArrayList<>();

    private Townsfolk(Cast cast, List<Mover> movers) {
        this.cast = cast;
        this.movers = movers;
        map = cast.map;
        square = first(Kind.SQUARE);
        hall = first(Kind.TOWN_HALL);
        yard = first(Kind.YARD);
        for (Street s : map.townStreets) {
            if (!s.name().startsWith("Port Road")) {
                townStreets.addAll(TownMap.along(s, 9));
            }
        }
        for (Street s : map.portStreets) {
            if (!s.name().startsWith("Port Road")) {
                portStreets.addAll(TownMap.along(s, 9));
            }
        }
    }

    /** Fills a cast with everybody, and the list with the machines they work. */
    static void gather(Cast cast, List<Mover> movers) {
        Townsfolk t = new Townsfolk(cast, movers);
        for (Lift l : cast.map.lifts) {
            new LiftCrew(l, movers, cast);
        }
        t.rope();
        t.market();
        t.hall();
        t.trades();
        t.farms();
        t.port();
        t.roads();
        t.homes();
        t.children();
    }

    private Building first(Kind kind) {
        List<Building> all = map.all(kind);
        return all.isEmpty() ? null : all.getFirst();
    }

    // ------------------------------------------------------------------ the long rope

    private void rope() {
        if (map.rope == null) {
            return;
        }
        for (int i = 0; i < map.rope.crates(); i++) {
            movers.add(new Machines.RopeCrate(map.rope, i));
        }
        for (Building b : map.all(Kind.ROPE_STATION)) {
            double[] c = b.at(b.front() / 2.0, b.deep() / 2.0);
            double[] end = map.rope.end(b.inPort());
            double ox = end[0] - c[0];
            double oz = end[2] - c[1];
            double r = Math.hypot(ox, oz);
            ox /= r;
            oz /= r;
            int way = ox * Math.sin(end[3]) - oz * Math.cos(end[3]) > 0 ? 1 : -1;
            // A whole number of turns an hour, for when the clock starts over.
            double turn = way * Math.rint(map.rope.turning() * 3600 / (2 * Math.PI)) * 2 * Math.PI / 3600;
            Machines.Turning turning = t -> t * turn;
            movers.add(new Machines.Bars(c[0], b.y(), c[1], 2.5f, turning));
            for (int k = 0; k < 4; k++) {
                cast.minding("rope hand", Looks.crew(cast.dice()), Person.pushing(c[0], b.y(), c[1], 1.95, k, turning));
            }
            loader(b, end, ox, oz);
        }
    }

    /** Takes a sack out of each crate as it comes round, or puts one in, and has the time until the next to carry it a few steps. */
    private void loader(Building b, double[] end, double ox, double oz) {
        double yaw = Math.atan2(-oz, -ox);
        double x = end[0] + ox * 1.4;
        double z = end[2] + oz * 1.4;
        double px = x + ox * 2.6;
        double pz = z + oz * 2.6;
        long far = cast.walks.stand(px, b.y(), pz, 1.2);
        double every = map.rope.every();
        Timeline.Builder t = Timeline.builder();
        double secs = 1.8;
        boolean port = b.inPort();
        t.hand(x, b.y(), z, yaw, port ? Held.SACK : null, port ? null : Held.SACK, secs);
        double[] p = far < 0 ? new double[]{x, b.y(), z} : Walks.place(far);
        double d = Math.hypot(p[0] - x, p[2] - z);
        if (d > 0.8) {
            Route there = new Route(new float[]{(float) x, (float) p[0]}, new float[]{b.y(), (float) p[1]}, new float[]{(float) z, (float) p[2]});
            Route back = new Route(new float[]{(float) p[0], (float) x}, new float[]{(float) p[1], b.y()}, new float[]{(float) p[2], (float) z});
            double out = Math.atan2(oz, ox);
            t.walk(there, 1.2f, port ? null : Held.SACK);
            t.hand(p[0], p[1], p[2], out + 0.7, port ? null : Held.SACK, port ? Held.SACK : null, 1.4);
            t.walk(back, 1.2f, port ? Held.SACK : null);
            double s = 0.95;
            movers.add(new Machines.Waiting(p[0] + Math.cos(out + 0.7) * s, p[1], p[2] + Math.sin(out + 0.7) * s, out, w -> Load.GOODS));
        }
        t.stay(x, b.y(), z, yaw, port ? Doing.STAND : Doing.LOOK_OUT, port ? Held.SACK : null, Math.max(0.5, every - t.length()));
        Timeline line = t.build();
        // The hands are at the crate when it is at the end of its turn.
        double start = map.rope.first(port) - secs / 2;
        cast.minding("loader", Looks.docker(cast.dice()), (w, out) -> line.at(w - start, out));
    }

    // ------------------------------------------------------------------ the square

    /** Where one stands behind and before a stall, 0 to 3. */
    private Stop stall(int k, boolean behind, Doing doing, Held held, double secs, double aside) {
        int x = (k & 1) == 0 ? 5 : square.front() - 21;
        int z = k < 2 ? 5 : square.deep() - 16;
        return in(square, x + 8 + aside, behind ? z + 11.5 : z - 2, x + 8, z + 5, doing, held, secs);
    }

    private Stop shopping(double secs) {
        return stall(cast.random.nextInt(4), false, cast.random.nextBoolean() ? Doing.TALK : Doing.LISTEN, null, cast.about(secs), cast.random.nextInt(9) - 4);
    }

    private void market() {
        if (square == null) {
            return;
        }
        for (int k = 0; k < 4; k++) {
            List<Stop> day = new ArrayList<>();
            day.add(stall(k, true, Doing.TALK, null, cast.about(9), 0));
            day.add(stall(k, true, Doing.WEIGH, null, cast.about(7), -4));
            day.add(stall(k, true, Doing.STAND, null, cast.about(8), 3));
            day.add(stall(k, true, Doing.LIFT, null, 2.4, 4));
            cast.round("stallholder", Looks.seller(cast.dice()), day);
        }
        double u = square.front() / 2.0;
        double v = square.deep() / 2.0;
        Look assayer = Looks.assayer();
        cast.round("weigher", assayer, List.of(in(square, u - 14, v - 7, u - 14, v, Doing.WEIGH, Held.FIND, 9), in(square, u + 14, v - 7, u + 14, v, Doing.WEIGH, null, 6),
                in(square, u - 3, v - 9, u, v, Doing.LOOK_OUT, null, 5)));
        // A few who stand and talk, in twos, never quite where the last pair did.
        for (int k = 0; k < 2; k++) {
            double a = u + (k == 0 ? -21 : 20);
            double b = v + (k == 0 ? 9 : -10);
            pair(square, a, b, a + 4.4, b + 1);
        }
    }

    /** Two in talk: one speaks while the other listens, then the other way round. */
    private void pair(Building b, double u0, double v0, double u1, double v1) {
        double secs = cast.about(6);
        double start = cast.random.nextDouble() * 20;
        for (int k = 0; k < 2; k++) {
            Doing first = k == 0 ? Doing.TALK : Doing.LISTEN;
            Doing then = k == 0 ? Doing.LISTEN : Doing.TALK;
            double u = k == 0 ? u0 : u1;
            double v = k == 0 ? v0 : v1;
            double tu = k == 0 ? u1 : u0;
            double tv = k == 0 ? v1 : v0;
            Timeline line = cast.line("talker", 1, List.of(in(b, u, v, tu, tv, first, null, secs), in(b, u, v, tu, tv, then, null, secs)));
            if (line != null) {
                cast.minding("talker", Looks.townsfolk(cast.dice()), (t, out) -> line.at(t + start, out));
            }
        }
    }

    // ------------------------------------------------------------------ the hall

    /** The end of a lift's path: where one steps onto its platform. */
    private static double[] landing(Lift l) {
        return new double[]{l.x(-5.2, 0), l.topY, l.z(-5.2, 0)};
    }

    private void hall() {
        if (hall == null) {
            return;
        }
        int cx = hall.front() / 2;
        for (int s = -1; s <= 1; s += 2) {
            cast.round("guard", Looks.guard(), List.of(in(hall, cx + s * 17, -3, cx + s * 14, -40, Doing.STAND, Held.STAFF, 40),
                    in(hall, cx + s * 20, -8, cx + s * 40, -30, Doing.LOOK_OUT, Held.STAFF, 9)));
        }
        for (int k = 0; k < 3; k++) {
            int side = k % 2 == 0 ? -1 : 1;
            int z = 28 + k / 2 * 18;
            cast.round("scribe", Looks.clerk(cast.dice()), List.of(in(hall, cx + side * 42, z + 13, cx + side * 42, z + 6, Doing.WEIGH, Held.LEDGER, 14),
                    in(hall, cx + side * 30, z + 20, cx, z + 30, Doing.TALK, Held.LEDGER, 6)));
        }
        // The leader's people carry what the lifts bring up to the seat at the far end, and go back for more.
        for (Lift l : map.lifts) {
            double[] p = landing(l);
            double[] in = {l.x(-4.4, 3), l.z(-4.4, 3)};
            for (int k = 0; k < 2; k++) {
                cast.round("servant", Looks.servant(), 1.3, List.of(hand(in[0], l.topY, in[1], Math.atan2(l.dirX, -l.dirZ), null, Held.TRAY),
                        in(hall, cx + (k * 2 - 1) * 7, 73, cx, 100, Doing.PRAY, Held.TRAY, 8).then(Held.TRAY),
                        hand(hall, cx + (k * 2 - 1) * 25, 76, cx + (k * 2 - 1) * 32, 84, Held.TRAY, null),
                        in(hall, cx + (k * 2 - 1) * 10, 40, cx, 100, Doing.PRAY, null, 4),
                        at(p[0], p[1], p[2], Math.atan2(l.dirZ, l.dirX), Doing.STAND, null, 5 + k * 9)));
            }
            // Goods for the ledges, from the yard.
            if (yard != null) {
                cast.round("lift porter", Looks.porter(cast.dice()), List.of(hand(yard, 24, 20, 22, 12, null, Held.CRATE),
                        hand(in[0], l.topY, in[1], Math.atan2(l.dirX, -l.dirZ), Held.CRATE, null), at(p[0], p[1], p[2], Math.atan2(l.dirZ, l.dirX), Doing.LOOK_OUT, null, 9),
                        shoppingOr(8)));
            }
        }
    }

    private Stop shoppingOr(double secs) {
        if (square != null) {
            return shopping(secs);
        }
        double[] p = cast.beside(townStreets, 1);
        return at(p[0], p[1], p[2], p[3], Doing.LOOK_OUT, null, secs);
    }

    // ------------------------------------------------------------------ trades

    private void trades() {
        for (Building b : map.all(Kind.SMITHY)) {
            int back = b.deep() - 1;
            cast.round("smith", Looks.smith(), List.of(in(b, 25, 10.5, 25, 15, Doing.HAMMER, Held.HAMMER, 21), in(b, 14, back - 16, 14, back - 9, Doing.STIR, Held.TONGS, 7),
                    in(b, 25, 10.5, 25, 15, Doing.HAMMER, Held.HAMMER, 15), in(b, b.front() - 8, back - 13, b.front() - 8, back - 8, Doing.WEIGH, Held.TONGS, 4)));
            cast.round("smith's boy", Looks.apprentice(), List.of(in(b, 23, back - 9, 17, back - 9, Doing.CRANK, null, 26), in(b, 30, 19, 25, 15, Doing.STAND, null, 9)));
        }
        for (Building b : map.all(Kind.SAWMILL)) {
            int m = b.front() / 2;
            cast.round("sawyer", Looks.sawyer(cast.dice()), List.of(in(b, m - 9, 12, m - 9, 18, Doing.SAW, Held.SAW, 24), in(b, m - 9, 12, m + 6, 18, Doing.STAND, null, 6)));
            cast.round("sawyer", Looks.sawyer(cast.dice()), List.of(in(b, m - 7, 24, m - 7, 18, Doing.SAW, Held.SAW, 24), in(b, m - 7, 24, m + 6, 18, Doing.LEAN, null, 6)));
            cast.round("board carrier", Looks.sawyer(cast.dice()), List.of(hand(b, b.front() - 12, 24, b.front() - 12, 18, null, Held.BOARDS),
                    hand(b, 16, b.deep() - 14, 16, b.deep() - 8, Held.BOARDS, null), in(b, b.front() - 12, 24, b.front() - 12, 18, Doing.LOOK_OUT, null, 8)));
        }
        for (Building b : map.all(Kind.WASH_HOUSE)) {
            for (int k = 0; k < 2; k++) {
                cast.round("washer", Looks.washer(cast.dice()), List.of(in(b, 10 + k * 11, 21.5, 10 + k * 11, 14, Doing.SCRUB, null, 24), in(b, 10 + k * 11, 21.5, 16, 15, Doing.TALK, null, 7),
                        in(b, 9 + k * 13, 2, 9 + k * 13, 6, Doing.WEIGH, Held.BASKET, 8).then(Held.BASKET)));
            }
        }
        for (Building b : map.all(Kind.BAKERY)) {
            int back = b.deep() - 6;
            List<Stop> day = new ArrayList<>(List.of(in(b, 12, 14, 11, 9, Doing.KNEAD, null, 18), hand(b, 19, back - 6, 13, back - 6, null, Held.LOAF)));
            if (square != null) {
                day.add(stall(0, true, Doing.TALK, Held.LOAF, 7, 5).then(Held.LOAF));
                Stop s = stall(0, true, Doing.LIFT, Held.LOAF, 1.3, 5);
                day.add(new Stop(s.x(), s.y(), s.z(), s.yaw(), Doing.LIFT, Held.LOAF, null, 1.3, null));
            } else {
                day.add(hand(b, 12, 14, 11, 9, Held.LOAF, null));
            }
            cast.round("baker", Looks.baker(), day);
        }
        for (Building b : map.all(Kind.INN, Kind.TAVERN)) {
            inn(b);
        }
        for (Building b : map.all(Kind.OUTFITTER, Kind.CHANDLER)) {
            int back = b.deep() - 6;
            cast.round("outfitter", Looks.outfitter(cast.dice()), List.of(in(b, b.front() / 2.0, back - 3.5, b.front() / 2.0, 0, Doing.TALK, null, 12),
                    in(b, b.front() / 2.0 - 4, back - 3.5, 10, back, Doing.WEIGH, Held.LEDGER, 8), in(b, b.front() / 2.0 + 6, 0, b.front() / 2.0, -20, Doing.SWEEP, Held.BROOM, 14)));
        }
        for (Building b : map.all(Kind.ASSAYER)) {
            int back = b.deep() - 6;
            int x = b.front() / 2 - 2;
            cast.round("assayer", Looks.assayer(), List.of(in(b, x, back - 4, x, back - 8, Doing.WEIGH, Held.FIND, 16), in(b, x + 4, back - 4, x + 4, back, Doing.READ, null, 7),
                    in(b, x, back - 4, x, 0, Doing.TALK, null, 6)));
        }
        for (Building b : map.all(Kind.MAP_HOUSE)) {
            int back = b.deep() - 1;
            int x = b.front() / 2;
            cast.round("map keeper", Looks.mapKeeper(), List.of(in(b, x, back - 20, x, back - 14, Doing.WEIGH, Held.QUILL, 16), in(b, x - 8, back - 14, x, back - 14, Doing.READ, Held.BOOK, 9),
                    door(b, true, Doing.LOOK_OUT, null, 9)));
        }
        for (Building b : map.all(Kind.HOIST_HOUSE)) {
            int x = b.front() / 2;
            cast.round("hoist keeper", Looks.hand(cast.dice()), List.of(in(b, x, 9.5, x, 16, Doing.CRANK, null, 20), cast.anywhere(in(b, x + 6, -2, x + 12, -20, Doing.LOOK_OUT, null, 8)),
                    in(b, 10, 1, 8, 7, Doing.LIFT, null, 2.6)));
        }
        for (Building b : map.all(Kind.WALL_OF_NAMES)) {
            cast.round("old delver", Looks.oldDelver(), List.of(in(b, b.front() / 2.0, 1.8, b.front() / 2.0, 8, Doing.SIT, null, 60), in(b, b.front() / 2.0 + 14, 0.5, b.front() / 2.0 + 14, 8, Doing.PRAY, null, 20)));
            for (int k = 0; k < 2; k++) {
                cast.round("mourner", Looks.townsfolk(cast.dice()), List.of(in(b, 14 + k * 28, 0, 14 + k * 28, 8, Doing.PRAY, null, 40), stroll(false, 8), shoppingOr(12)));
            }
        }
    }

    /** Behind the bar one pours, another takes it round; the guests come and go. */
    private void inn(Building b) {
        int back = b.deep() - 6;
        boolean port = b.inPort();
        cast.round("innkeeper", Looks.innkeeper(port), List.of(in(b, b.front() / 2.0, back - 3.6, b.front() / 2.0, 0, Doing.POUR, Held.MUG, 9).then(Held.MUG),
                in(b, 24, 24, 17, 19, Doing.TALK, Held.MUG, 6), in(b, b.front() / 2.0 - 5, back - 3.6, b.front() / 2.0 - 5, 0, Doing.STAND, null, 8)));
        cast.round("cook", Looks.cook(), List.of(in(b, 11, b.deep() / 2.0, 6, b.deep() / 2.0, Doing.STIR, Held.SPOON, 22), in(b, b.front() / 2.0 + 5, back - 3.6, b.front() / 2.0 + 5, 0, Doing.WEIGH, null, 7)));
        // Two at the tables, one on the bench outside.
        cast.round("guest", port ? Looks.sailor(cast.dice()) : Looks.delver(cast.dice()), List.of(in(b, 13, 19, 18, 19, Doing.SIT_EAT, port ? null : Held.MUG, 1e3)));
        cast.round("guest", Looks.delver(cast.dice()), List.of(in(b, 23, 19, 18, 19, Doing.SIT_EAT, Held.MUG, cast.about(60)), in(b, b.front() / 2.0 + 2, back - 11, b.front() / 2.0, back, Doing.TALK, null, 12),
                stroll(port, 9)));
        cast.round("guest", Looks.delver(cast.dice()), List.of(in(b, 10, 2, 10, -20, Doing.SIT, Held.MUG, cast.about(70)), stroll(port, 14), stroll(port, 8)));
    }

    // ------------------------------------------------------------------ farms

    private void farms() {
        List<Building> fields = map.all(Kind.FIELD);
        List<Building> farms = map.all(Kind.FARM);
        Building granary = first(Kind.GRANARY);
        for (int i = 0; i < fields.size(); i++) {
            Building f = fields.get(i);
            for (int k = 0; k < (i < 4 ? 2 : 1); k++) {
                List<Stop> day = new ArrayList<>();
                for (int n = 0; n < 3; n++) {
                    double u = 14 + cast.random.nextInt(f.front() - 28);
                    double v = 14 + cast.random.nextInt(f.deep() - 28);
                    Stop s = in(f, u, v, u + 5, v + 9, Doing.HOE, Held.HOE, cast.about(22)).then(Held.HOE);
                    day.add(grounded(s));
                }
                if (!farms.isEmpty() && k == 0) {
                    Building home = farms.get(i % farms.size());
                    day.add(door(home, true, Doing.LOOK_OUT, Held.HOE, 8).then(Held.HOE));
                }
                cast.round("farmer", Looks.farmer(cast.dice()), day);
            }
        }
        if (granary != null && yard != null) {
            for (int k = 0; k < 2; k++) {
                cast.round("grain porter", Looks.farmer(cast.dice()), List.of(hand(yard, 24 + k * 5, 20, 24 + k * 5, 12, null, Held.SACK),
                        door(granary, false, Doing.LIFT, Held.SACK, 2.6), shoppingOr(9)));
            }
        }
    }

    /** The same stop, at the height of the ground there: fields follow the slope. */
    private Stop grounded(Stop s) {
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

    // ------------------------------------------------------------------ the port

    /** On the jetty, from the land end (0) to the ship's (1), some blocks to a side. */
    private double[] jetty(double along, double side) {
        double dx = map.site.mooring().x() - map.site.quay().x();
        double dz = map.site.mooring().z() - map.site.quay().z();
        double d = Math.max(1, Math.hypot(dx, dz));
        double x = map.site.quay().x() + 0.5 + dx * along - dz / d * side;
        double z = map.site.quay().z() + 0.5 + dz * along + dx / d * side;
        double y = 2;
        // From a high quay it comes down to the water first.
        while (y < 12 && cast.walks.stand(x, y, z, 0.8) < 0) {
            y++;
        }
        return new double[]{x, y < 12 ? y : 2, z, Math.atan2(dz, dx)};
    }

    private void port() {
        List<Building> stores = map.all(Kind.WAREHOUSE);
        for (int i = 0; i < stores.size(); i++) {
            Building b = stores.get(i);
            double[] p = jetty(0.55 + 0.1 * i, i % 2 == 0 ? 1.5 : -1.5);
            cast.round("docker", Looks.docker(cast.dice()), List.of(hand(b, b.front() / 2.0, 16, b.front() / 2.0 - 8, 22, null, Held.CRATE),
                    hand(p[0], p[1], p[2], p[3] + (i % 2 == 0 ? 1 : -1), Held.CRATE, null), at(p[0], p[1], p[2], p[3], Doing.LOOK_OUT, null, cast.about(10))));
            cast.round("storekeeper", Looks.docker(cast.dice()), List.of(hand(b, b.front() / 2.0 + 6, 30, b.front() / 2.0 + 13, 30, null, Held.SACK),
                    hand(b, b.front() / 2.0 - 5, 34, b.front() / 2.0 - 12, 36, Held.SACK, null), door(b, true, Doing.LEAN, null, cast.about(10))));
        }
        for (Building b : map.all(Kind.HARBOUR_OFFICE)) {
            double[] p = jetty(0.8, 0.5);
            cast.round("harbour clerk", Looks.harbourClerk(), List.of(in(b, 14.5, b.deep() - 18, 14.5, b.deep() - 12, Doing.WEIGH, Held.LEDGER, 24).then(Held.LEDGER),
                    at(p[0], p[1], p[2], p[3], Doing.LOOK_OUT, null, 14).then(Held.LEDGER), at(p[0], p[1], p[2], p[3] + 2, Doing.WEIGH, Held.LEDGER, 8).then(Held.LEDGER)));
        }
        for (Building b : map.all(Kind.BOAT_SHED)) {
            int m = b.deep() / 2;
            int c = b.front() / 2;
            cast.round("boat builder", Looks.builder(cast.dice()), List.of(in(b, c - 13, m - 4, c, m - 4, Doing.HAMMER, Held.HAMMER, 20), in(b, c - 13, m + 8, c, m + 8, Doing.PLANE, null, 14)));
            cast.round("boat builder", Looks.builder(cast.dice()), List.of(in(b, c + 13, m + 4, c, m + 4, Doing.HAMMER, Held.HAMMER, 16), hand(b, c + 10, 8, c, 8, null, Held.BOARDS),
                    hand(b, c + 13, m - 6, c, m - 6, Held.BOARDS, null)));
        }
        for (Building b : map.all(Kind.FISH_RACKS)) {
            cast.round("fish drier", Looks.fisher(cast.dice()), List.of(in(b, 14, 10, 14, 5, Doing.WEIGH, Held.FISH, 13).then(Held.FISH), in(b, 32, 20, 32, 25, Doing.WEIGH, Held.FISH, 12).then(Held.FISH),
                    in(b, b.front() - 5, b.deep() - 10, b.front() - 3, b.deep() - 3, Doing.LIFT, null, 2.6)));
        }
        for (Building b : map.all(Kind.LIGHTHOUSE)) {
            cast.round("light keeper", Looks.lightKeeper(), List.of(door(b, true, Doing.LOOK_OUT, null, 20), door(b, false, Doing.SWEEP, Held.BROOM, 14)));
        }
        // Fishing off both sides of the jetty, where the ship doesn't lie.
        for (int k = 0; k < 3; k++) {
            double side = k % 2 == 0 ? 2.4 : -2.4;
            double[] p = jetty(0.25 + 0.14 * k, side);
            cast.round("fisher", Looks.fisher(cast.dice()), List.of(at(p[0], p[1], p[2], p[3] + (side > 0 ? 1.4 : -1.4), Doing.FISH, Held.ROD, 1e3)));
        }
        double[] p = jetty(0.12, 0);
        cast.round("old captain", Looks.captain(), List.of(at(p[0], p[1], p[2], p[3], Doing.LOOK_OUT, null, 26), stroll(true, 9), stroll(true, 12)));
        for (int k = 0; k < 2; k++) {
            cast.round("net carrier", Looks.fisher(cast.dice()), List.of(stroll(true, 8).then(Held.NET), new Stop(p[0], p[1], p[2], p[3] + k, Doing.STAND, Held.NET, Held.NET, 7, Held.NET), stroll(true, 6)));
        }
    }

    // ------------------------------------------------------------------ the paths

    private void roads() {
        TownMap.Way w = map.portRoad;
        int n = w.x().length;
        if (n < 20) {
            return;
        }
        // Between the last streets the path is known already; its ends are where people come from and go to.
        Route down = Route.path(w.x(), w.y(), w.z(), false, 0.85f);
        Route up = Route.path(w.x(), w.y(), w.z(), true, 0.85f);
        Building at = first(Kind.WAREHOUSE);
        for (int k = 0; k < 7; k++) {
            boolean cart = k >= 5;
            Look look = Looks.porter(cast.dice());
            float speed = cart ? 1.05f : 1.15f + 0.05f * k;
            Held load = cart ? null : k % 3 == 0 ? Held.PACK : k % 3 == 1 ? Held.SACK : Held.PACK;
            Timeline.Builder t = Timeline.builder();
            double[] a = Walks.start(down);
            double[] b = Walks.start(up);
            boolean ends = false;
            if (yard != null && at != null) {
                Route[] legs = legs(k, a, b, at);
                if (legs != null) {
                    ends = true;
                    double[] y = Walks.start(legs[0]);
                    double[] s = Walks.start(legs[2]);
                    t.stay(y[0], y[1], y[2], y[3], cart ? Doing.HAUL : Doing.DRINK, null, 8);
                    t.walk(legs[0], speed * 1.05f, null).walk(down, speed * 1.1f, null).walk(legs[1], speed * 1.05f, null);
                    if (cart) {
                        t.stay(s[0], s[1], s[2], s[3], Doing.HAUL, null, 9);
                    } else {
                        t.hand(s[0], s[1], s[2], s[3], null, load, 2);
                    }
                    t.walk(legs[2], speed, load).walk(up, speed, load).walk(legs[3], speed, load);
                }
            }
            if (!ends) {
                t.stay(a[0], a[1], a[2], a[3], Doing.STAND, null, 6).walk(down, speed, null).stay(b[0], b[1], b[2], b[3], Doing.STAND, load, 6).walk(up, speed, load);
            }
            Timeline line = t.build();
            double offset = line.length * (k * 0.383 % 1);
            Person.Doings doings = (time, out) -> {
                line.at(time + offset, out);
                if (cart) {
                    out.doing = Doing.HAUL;
                    out.before = Doing.HAUL;
                }
            };
            cast.minding(cart ? "carter" : "porter", look, doings);
            if (cart) {
                movers.add(new Machines.Cart(line, offset));
            }
        }
        // The rope's towers and the way are looked after by one who walks it with a staff.
        Timeline watch = Timeline.builder().walk(down, 1.5f, Held.STAFF).stay(Walks.start(up)[0], Walks.start(up)[1], Walks.start(up)[2], Walks.start(up)[3], Doing.LOOK_OUT, null, 12)
                .walk(up, 1.4f, Held.STAFF).stay(Walks.start(down)[0], Walks.start(down)[1], Walks.start(down)[2], Walks.start(down)[3], Doing.LOOK_OUT, null, 12).build();
        cast.idle("way warden", Looks.guard(), watch);
    }

    /** From the yard to the path, from the path to a warehouse, and both back; null if there is no way. */
    private Route[] legs(int k, double[] top, double[] foot, Building store) {
        double[] y = yard.at(yard.front() / 2.0 + k * 2 - 6, yard.deep() / 2.0 - 1);
        double[] s = store.at(store.front() / 2.0 + k * 1.5 - 5, -9);
        double[] from = {y[0], yard.y(), y[1]};
        double[] to = {s[0], store.y(), s[1]};
        Route[] out = {cast.walks.find(from, top), cast.walks.find(foot, to), cast.walks.find(to, foot), cast.walks.find(top, from)};
        for (Route r : out) {
            if (r == null) {
                cast.lost.add("porter: no way to the path");
                return null;
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ everyone else

    /** Somewhere on a street, to look about. */
    private Stop stroll(boolean port, double secs) {
        double[] p = cast.beside(port ? portStreets : townStreets, cast.random.nextBoolean() ? 1.2 : -1.2);
        Doing d = switch (cast.random.nextInt(4)) {
            case 0 -> Doing.TALK;
            case 1 -> Doing.LOOK_OUT;
            default -> Doing.STAND;
        };
        return cast.anywhere(at(p[0], p[1], p[2], p[3] + cast.random.nextDouble() * 6, d, null, cast.about(secs)));
    }

    private void homes() {
        List<Building> homes = new ArrayList<>(map.all(Kind.HOUSE, Kind.LONG_HOUSE, Kind.SMALL_HOUSE, Kind.TENT));
        java.util.Collections.shuffle(homes, cast.random);
        int most = 34;
        Building wash = first(Kind.WASH_HOUSE);
        for (int i = 0; i < Math.min(most, homes.size()); i++) {
            Building b = homes.get(i);
            boolean tent = b.kind() == Kind.TENT;
            List<Stop> day = new ArrayList<>();
            day.add(door(b, true, i % 3 == 0 ? Doing.SWEEP : Doing.LOOK_OUT, i % 3 == 0 && !tent ? Held.BROOM : null, cast.about(16)));
            if (!tent && i % 2 == 0) {
                day.add(in(b, b.front() / 2.0 + 1, b.deep() - 20, b.front() / 2.0 + 1, b.deep() - 10, Doing.WEIGH, null, cast.about(20)));
            }
            if (!b.inPort() && square != null && i % 2 == 0) {
                day.add(shopping(12).then(Held.BASKET));
                day.add(stroll(false, 8).then(Held.BASKET));
            } else {
                day.add(stroll(b.inPort(), 10));
                day.add(stroll(b.inPort(), 12));
            }
            if (i % 5 == 1 && wash != null && !b.inPort() && !tent) {
                // Water, on a yoke.
                Stop full = in(wash, wash.front() / 2.0, -3, wash.front() / 2.0, 10, Doing.STAND, Held.YOKE, 6).then(Held.YOKE);
                cast.round("water carrier", Looks.porter(cast.dice()), List.of(full, door(b, false, Doing.STAND, Held.YOKE, 7).then(Held.YOKE)));
                continue;
            }
            cast.round(tent ? "delver" : "townsperson", tent ? Looks.delver(cast.dice()) : Looks.townsfolk(cast.dice()), day);
        }
    }

    private void children() {
        for (int k = 0; k < 6; k++) {
            boolean port = k > 3 || square == null;
            List<Stop> day = new ArrayList<>();
            double secs = cast.about(8);
            if (!port) {
                double u = square.front() / 2.0 + 24 * Math.cos(k * 1.7);
                double v = square.deep() / 2.0 + 24 * Math.sin(k * 1.7);
                day.add(in(square, u, v, u + 5, v + 4, Doing.PLAY, null, secs));
                day.add(in(square, u + 14 * Math.cos(k), v + 10, u, v, Doing.WAVE, null, 3));
            }
            for (int n = 0; n < 2; n++) {
                Stop s = stroll(port, 7);
                day.add(new Stop(s.x(), s.y(), s.z(), s.yaw(), Doing.PLAY, null, null, s.secs(), null));
            }
            cast.round("child", Looks.child(cast.dice()), 2.3, day);
        }
    }
}
