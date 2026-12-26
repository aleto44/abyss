package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Cast.Stop;
import com.example.abyss.life.Look.Held;
import com.example.abyss.life.Walks.Route;
import com.example.abyss.world.gen.island.Buildings;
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

    private final Stores stores;
    private final Building square;
    private final Building hall;
    private final Building yard;
    private final List<double[]> townStreets = new ArrayList<>();
    private final List<double[]> portStreets = new ArrayList<>();

    private Townsfolk(Cast cast, List<Mover> movers) {
        this.cast = cast;
        this.movers = movers;
        map = cast.map;
        stores = new Stores(cast, movers);
        square = stores.square;
        hall = stores.hall;
        yard = stores.yard;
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
        Works.gather(cast, t.stores);
        Timber.gather(cast, movers);
        Delvers.gather(cast);
        Food.gather(cast, movers, t.stores);
        t.port();
        Trade.gather(cast, movers, t.stores);
        t.roads();
        t.homes();
        t.children();
        Guards.gather(cast);
        Smugglers.gather(cast, t.townStreets, t.portStreets);
        t.headquarters(); // last, so that everybody else stays who they were
        Lamplighters.gather(cast);
    }

    private Building first(Kind kind) {
        List<Building> all = map.all(kind);
        return all.isEmpty() ? null : all.getFirst();
    }

    // ------------------------------------------------------------------ the long rope

    private void rope() {
        Building top = first(Kind.ROPE_STATION);
        Building foot = map.all(Kind.ROPE_STATION).stream().filter(b -> b.inPort()).findFirst().orElse(null);
        if (map.rope == null || top == null || foot == null) {
            return;
        }
        RopeCrew town = new RopeCrew(map.rope, top, movers, cast);
        RopeCrew port = new RopeCrew(map.rope, foot, movers, cast);
        for (int i = 0; i < map.rope.crates(); i++) {
            movers.add(new Machines.RopeCrate(map.rope, i, town::inCrate, port::inCrate));
        }
        for (Building b : List.of(top, foot)) {
            double[] c = b.at(b.front() / 2.0, b.deep() / 2.0);
            cast.walks.avoid(c[0], c[1], b.faceX() == 0 ? 5 : 26, b.faceX() == 0 ? 26 : 5);
        }
        // What came up goes on to the yard; what is to go up comes out of the stores.
        boolean back = RopeCrew.free(map.rope, top);
        if (yard != null) {
            for (int k = 0; k < 2; k++) {
                Held load = k == 0 ? Held.CRATE : Held.SACK;
                cast.round("rope porter", Looks.porter(cast.dice()), List.of(RopeCrew.stack(top, true, back, null, load), (k == 0 ? stores.yardCrates : stores.yardSacks).put(), RopeCrew.stack(top, true, back, null, null)));
            }
        }
        boolean behind = RopeCrew.free(map.rope, foot);
        if (stores.store != null) {
            for (int k = 0; k < 2; k++) {
                Held load = k == 0 ? Held.CRATE : Held.SACK;
                cast.timed("rope porter", Looks.docker(cast.dice()), 1.3, 180, cast.random.nextDouble() * 180, List.of((k == 0 ? stores.storeCrates : stores.storeSacks).take(),
                        RopeCrew.stack(foot, true, behind, load, null), stroll(true, 7)));
            }
        }
        // The boards are for boats, and for whoever builds down there.
        Building boats = first(Kind.BOAT_SHED);
        if (boats != null) {
            cast.round("board carrier", Looks.docker(cast.dice()), List.of(RopeCrew.stack(foot, false, behind, null, Held.BOARDS),
                    hand(boats, boats.front() / 2.0 + 10, 8, boats.front() / 2.0, 8, Held.BOARDS, null), stroll(true, 9)));
        }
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
            day.add(stall(k, true, Doing.TALK, null, cast.about(9), -3));
            day.add(stall(k, true, Doing.WEIGH, null, cast.about(7), -5));
            if (k == 3 && stores.yardFish != null) {
                // What came up from the port waits for her in the yard.
                day.add(stores.yardFish.take());
                day.add(stores.stalls[k].put());
            }
            day.add(stall(k, true, Doing.STAND, null, cast.about(8), -2));
            cast.round("stallholder", k == 3 ? Looks.fisher(cast.dice()) : Looks.seller(cast.dice()), day);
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
                cast.byDay("talker", Looks.townsfolk(cast.dice()), (t, out) -> line.at(t + start, out));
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
        cast.finds = stores.pile(hall, Held.TRAY, cx + 20, 66, cx + 13, 66, 2, 2, 8);
        cast.packed = stores.pile(hall, Held.CASE, cx + 19, 26, cx + 12, 26, 2, 2, 8);
        for (int s = -1; s <= 1; s += 2) {
            List<Stop> gate = List.of(in(hall, cx + s * 17, -3, cx + s * 14, -40, Doing.STAND, Held.SPEAR, 40),
                    in(hall, cx + s * 20, -8, cx + s * 40, -30, Doing.LOOK_OUT, Held.SPEAR, 9));
            cast.round("guard", Looks.guard(cast.dice(), 1), gate);
            // Somebody stands before the hall at night too.
            cast.hours(18, 6);
            cast.round("guard", Looks.guard(cast.others.nextInt() & 0xFFFFFF, 1), gate);
            cast.hours();
        }
        for (int k = 0; k < 3; k++) {
            int side = k % 2 == 0 ? -1 : 1;
            int z = 28 + k / 2 * 18;
            cast.round("scribe", Looks.clerk(cast.dice()), List.of(in(hall, cx + side * 42, z + 13, cx + side * 42, z + 6, Doing.WEIGH, Held.LEDGER, 14),
                    in(hall, cx + side * 30, z + 20, cx, z + 30, Doing.TALK, Held.LEDGER, 6)));
        }
        // Whoever comes up in the middle of the night finds somebody to write it down, and pay.
        cast.hours(18, 6);
        cast.round("scribe", Looks.clerk(cast.others.nextInt() & 0xFFFFFF), List.of(in(hall, cx - 42, 41, cx - 42, 34, Doing.WEIGH, Held.LEDGER, 14),
                in(hall, cx - 30, 48, cx, 58, Doing.LOOK_OUT, Held.LEDGER, 9)));
        cast.hours();
        // He himself: his middle over the seat, looking down the hall.
        double[] seat = hall.at(cx, Buildings.THRONE);
        double looks = hall.facing(0, 1) + Math.PI;
        double sits = hall.y() + Buildings.SEAT / 4.0;
        cast.minding("leader", Looks.leader(), (t, out) -> {
            out.x = seat[0];
            out.y = sits;
            out.z = seat[1];
            out.yaw = looks;
            out.doing = Doing.STAND;
            out.held = null;
            out.since = (float) (t % 600);
            out.into = 1;
        });
        // One of his people looks after the rest of him: in with a full tray by the door that only they have the key to, and out again.
        map.doors.stream().filter(d -> d.locked() && d.in().equals(hall)).findFirst().ifPresent(d -> {
            double up = (d.y() - hall.y()) * 4;
            cast.round("servant", Looks.caretaker(), 1.1, List.of(in(hall, cx + 22, 70, cx, 100, Doing.PRAY, Held.TRAY, 6).then(Held.TRAY),
                    Cast.up(in(hall, cx + 42, 122, cx - 6, 150, Doing.PRAY, Held.TRAY, 9), up), Cast.up(in(hall, cx + 43, 140, cx + 43, 160, Doing.SWEEP, Held.BROOM, 16), up)));
        });
        // The leader's people carry what the lifts bring up to the seat at the far end, and go back for more.
        for (Lift l : map.lifts) {
            double[] p = landing(l);
            double[] in = {l.x(-4.4, 3), l.z(-4.4, 3)};
            for (int k = 0; k < 2; k++) {
                cast.round("servant", Looks.servant(), 1.3, List.of(hand(in[0], l.topY, in[1], Math.atan2(l.dirX, -l.dirZ), null, Held.TRAY),
                        in(hall, cx + (k * 2 - 1) * 7, 73, cx, 100, Doing.PRAY, Held.TRAY, 8).then(Held.TRAY),
                        cast.finds.put(), in(hall, cx + (k * 2 - 1) * 10, 40, cx, 100, Doing.PRAY, null, 4),
                        at(p[0], p[1], p[2], Math.atan2(l.dirZ, l.dirX), Doing.STAND, null, 5 + k * 9)));
            }
            // Goods for the ledges, from the yard.
            if (yard != null) {
                cast.timed("lift porter", Looks.porter(cast.dice()), 1.3, 300, cast.random.nextDouble() * 300, List.of(stores.yardCrates.take(),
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

        for (Building b : map.all(Kind.WASH_HOUSE)) {
            double[] basin = b.at(b.front() / 2.0, 14);
            movers.add(Machines.Still.water(b.front() - 16, 4, basin[0], b.y() + 0.7, basin[1], b.facing(0, 1)));
            for (int k = 0; k < 2; k++) {
                cast.round("washer", Looks.washer(cast.dice()), List.of(in(b, 10 + k * 11, 21.5, 10 + k * 11, 14, Doing.SCRUB, null, 24), in(b, 10 + k * 11, 21.5, 16, 15, Doing.TALK, null, 7),
                        in(b, 9 + k * 13, 2, 9 + k * 13, 6, Doing.WEIGH, Held.BASKET, 8).then(Held.BASKET)));
            }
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
            cast.round("map keeper", Looks.mapKeeper(), List.of(in(b, 16.5, 19.5, 16.5, 25, Doing.WEIGH, Held.QUILL, 16), in(b, 12, back - 7, 12, back, Doing.READ, Held.BOOK, 9),
                    door(b, true, Doing.LOOK_OUT, null, 9)));
        }
        for (Building b : map.all(Kind.HOIST_HOUSE)) {
            double[] drum = Buildings.HOIST_DRUM;
            Food.winds(cast, movers, b, drum, Buildings.HOIST_CRANK, Buildings.HOIST_CRANK_AT, 4, "hoist keeper", Looks.hand(cast.dice()), (day, at) -> {
                double[] out = b.at(Buildings.HOIST_CRANK[0], -30);
                double y = b.y() + 0.25;
                day.stay(at[0], y, at[1], Math.atan2(out[1] - at[1], out[0] - at[0]), Doing.LOOK_OUT, null, 17);
            });
            double[] wheel = b.at(-4, drum[1]);
            double[] along = b.at(-4, drum[1] + 1);
            movers.add(Machines.Windlass.wheel(wheel[0], b.y() + Buildings.DRUM / 4.0, wheel[1], Math.atan2(along[1] - wheel[1], along[0] - wheel[0])));
            double[] hook = b.at(b.front() - 1.5, -6.5);
            movers.add(new Machines.Hook(hook[0], b.y() + 8, hook[1]));
        }
        for (Building b : map.all(Kind.WALL_OF_NAMES)) {
            // They come to sit with the names: an old delver nearly always, others for a while; and some stand close, to find one.
            for (int k = 0; k < SITTERS.length; k++) {
                int[] bench = Buildings.WALL_BENCHES[SITTERS[k][0]];
                double u = bench[0] + SITTERS[k][1];
                Stop sits = in(b, u, bench[1] + 1.5, u, b.deep(), Doing.SIT, null, k == 0 ? 90 : cast.about(60));
                double x = 12 + 15 * k;
                Stop stands = in(b, x, b.deep() - 14, x, b.deep(), Doing.PRAY, null, cast.about(20));
                cast.round(k == 0 ? "old delver" : "mourner", k == 0 ? Looks.oldDelver() : Looks.townsfolk(cast.dice()), k < 2 ? List.of(sits, stands) : List.of(stands, sits, stroll(false, 8), shoppingOr(12)));
            }
        }
    }

    /** Which bench each of those at the wall of names sits on, and how far from its middle, in quarter blocks. */
    private static final int[][] SITTERS = {{1, -3}, {1, 3}, {0, 0}, {4, 2}};

    /** The guests come and go, and the delvers among them only sit: their helmets feed them. Who pours and who cooks is with the food ({@link Food}). */
    private void inn(Building b) {
        int back = b.deep() - 6;
        boolean port = b.inPort();
        // They sit there until late.
        cast.hours(13.5, 25.5 % 24);
        // Two at the tables, one on the bench outside.
        cast.round("guest", port ? Looks.sailor(cast.dice()) : Looks.delver(cast.dice(), 3), List.of(in(b, 13, 19, 18, 19, port ? Doing.SIT_EAT : Doing.SIT, null, 1e3)));
        cast.round("guest", Looks.delver(cast.dice(), port ? 1 : 2), List.of(in(b, 23, 19, 18, 19, Doing.SIT, null, cast.about(60)), in(b, b.front() / 2.0 + 2, back - 11, b.front() / 2.0, back, Doing.TALK, null, 12),
                stroll(port, 9)));
        cast.round("guest", Looks.delver(cast.dice(), port ? 2 : 4), List.of(in(b, 10, 2, 10, -20, Doing.SIT, null, cast.about(70)), stroll(port, 14), stroll(port, 8)));
        cast.hours();
    }

    // ------------------------------------------------------------------ the delvers' house

    /** Somebody is always there. They sit by the fire and at the table, read what is on the walls, and keep out of the room at the back. */
    private void headquarters() {
        Building b = map.headquarters();
        if (b == null) {
            return;
        }
        List<Stop> ledger = List.of(in(b, 55.5, 47.5, 55.5, 40, Doing.WEIGH, Held.QUILL, 18), in(b, 63, 50, 66, 20, Doing.LOOK_OUT, null, 9),
                in(b, 18, 63, 18, 70, Doing.READ, null, 8), in(b, 48, 48, 30, 40, Doing.TALK, null, 8));
        cast.round("ledger keeper", Looks.oldDelver(), ledger);
        // At night somebody younger has the ledger.
        cast.hours(18, 6);
        cast.round("ledger keeper", Looks.delver(cast.others.nextInt() & 0xFFFFFF, 3), ledger);
        cast.hours(12, 24);
        cast.round("delver", Looks.delver(cast.dice(), 3), List.of(in(b, 23.5, 40, 8, 40, Doing.SIT, null, 1e3)));
        cast.hours();
        cast.round("delver", Looks.delver(cast.dice(), 1), List.of(in(b, 18, 28.5, 18, 40, Doing.SIT, null, cast.about(70)), in(b, 28, 18, 28, 10, Doing.READ, null, 12), stroll(false, 10)));
        cast.round("delver", Looks.delver(cast.dice(), 2), List.of(in(b, 74.5, 30, 81, 30, Doing.SIT, null, 1e3)));
        cast.hours(15, 3);
        cast.round("delver", Looks.delver(cast.dice(), 0), List.of(in(b, 88.5, 27, 81, 27, Doing.SIT, null, cast.about(50)), in(b, 97, 28, 104, 28, Doing.READ, null, 14), in(b, 83, 16.5, 83, 10, Doing.READ, null, 11)));
        cast.round("delver", Looks.delver(cast.dice(), 4), List.of(in(b, 37, 24, 60, 24, Doing.LEAN, null, cast.about(80)), in(b, 40, 58, 20, 58, Doing.STAND, null, cast.about(40))));
        cast.hours(8, 20);
        cast.round("delver", Looks.delver(cast.dice(), 0), List.of(in(b, 55.5, 63, 55.5, 85, Doing.PRAY, null, cast.about(24)), in(b, 78, 62, 78, 70, Doing.READ, null, 12), stroll(false, 8), shoppingOr(12)));
        cast.round("delver", Looks.delver(cast.dice(), 2), List.of(in(b, 18, 4.5, 18, -20, Doing.SIT, null, cast.about(80)), stroll(false, 12)));
        cast.hours();
        // Sees to the helmets, at the end of the long table, and to whoever gets one ({@link Fitter}): at night they are called out of their bed for it.
        cast.round(Fitter.ROLE, Looks.fitter(), List.of(in(b, 81, 48.5, 81, 40, Doing.SCRUB, null, 1e3)));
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
        List<Building> houses = map.all(Kind.WAREHOUSE);
        for (int i = 0; i < houses.size(); i++) {
            Building b = houses.get(i);
            cast.round("storekeeper", Looks.docker(cast.dice()), List.of(hand(b, b.front() / 2.0 + 6, 27, b.front() / 2.0 + 13, 27, null, Held.CRATE),
                    hand(b, b.front() / 2.0 - 5, 25, b.front() / 2.0 - 12, 25, Held.CRATE, null), door(b, true, Doing.LEAN, null, cast.about(10))));
        }
        for (Building b : map.all(Kind.HARBOUR_OFFICE)) {
            double[] p = jetty(0.8, 0.5);
            cast.round("harbour clerk", Looks.harbourClerk(), List.of(in(b, 14.5, b.deep() - 18, 14.5, b.deep() - 12, Doing.WEIGH, Held.LEDGER, 24).then(Held.LEDGER),
                    at(p[0], p[1], p[2], p[3], Doing.LOOK_OUT, null, 14).then(Held.LEDGER), at(p[0], p[1], p[2], p[3] + 2, Doing.WEIGH, Held.LEDGER, 8).then(Held.LEDGER)));
        }
        for (Building b : map.all(Kind.BOAT_SHED)) {
            int m = b.deep() / 2;
            int c = b.front() / 2;
            cast.round("boat builder", Looks.builder(cast.dice()), List.of(in(b, c - 9.5, m - 8, c, m - 8, Doing.NAIL, Held.HAMMER, 20), in(b, c - 3, 12, c - 3, 8, Doing.PLANE, null, 14)));
            cast.round("boat builder", Looks.builder(cast.dice()), List.of(in(b, c + 9.5, m, c, m, Doing.NAIL, Held.HAMMER, 16), hand(b, c + 9.5, 8.5, c, 8.5, null, Held.BOARDS),
                    hand(b, c + 13, m - 6, c, m - 6, Held.BOARDS, null)));
        }
        Food.fishing(cast, movers, stores, this::jetty);
        for (Building b : map.all(Kind.FISH_RACKS).stream().skip(1).toList()) {
            cast.round("fish drier", Looks.fisher(cast.dice()), List.of(in(b, 14, 10, 14, 5, Doing.WEIGH, Held.FISH, 13).then(Held.FISH), in(b, 32, 20, 32, 25, Doing.WEIGH, Held.FISH, 12).then(Held.FISH),
                    in(b, b.front() - 5, b.deep() - 10, b.front() - 3, b.deep() - 3, Doing.LIFT, null, 2.6)));
        }
        for (Building b : map.all(Kind.LIGHTHOUSE)) {
            cast.hours(18, 6);
            cast.round("light keeper", Looks.lightKeeper(), List.of(door(b, true, Doing.LOOK_OUT, null, 20), door(b, false, Doing.SWEEP, Held.BROOM, 14)));
            cast.hours();
        }
        double[] p = jetty(0.12, 0);
        cast.round("old captain", Looks.captain(), List.of(at(p[0], p[1], p[2], p[3], Doing.LOOK_OUT, null, 26), stroll(true, 9), stroll(true, 12)));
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
        if (hall != null && at != null && cast.packed != null) {
            Route[] legs = legs(spot(cast.packed), Walks.start(down), Walks.start(up), spot(stores.cases), false);
            if (legs != null) {
                Trade.convoy(cast, cast.packed, stores.cases, List.of(legs[0], down, legs[1], legs[2], up, legs[3]));
            }
        }

        int sent = 0;
        for (int k = 0; k < 7; k++) {
            boolean cart = k >= 5;
            if (!cart && sent >= 5) {
                continue; // on a long path fewer set out at a time, and there are as many on it
            }
            boolean fish = k % 2 == 0 && !cart && stores.driedFish != null;
            Look look = Looks.porter(cast.dice());
            float speed = cart ? 1.05f : 1.15f + 0.05f * k;
            Held load = fish ? Held.CATCH : Held.SACK;
            double offset = k * 0.383 % 1;
            Route[] legs = null;
            if (yard != null && at != null) {
                double[] y = yard.at(yard.front() / 2.0 + k * 5 - 28, yard.deep() / 2.0 - 1);
                double[] s = at.at(at.front() / 2.0 + k * 5 - 28, -9);
                legs = cart ? legs(new double[]{y[0], yard.y(), y[1]}, Walks.start(down), Walks.start(up), new double[]{s[0], at.y(), s[1]}, true)
                        : legs(spot(fish ? stores.yardFish : stores.yardSacks), Walks.start(down), Walks.start(up), spot(fish ? stores.driedFish : stores.storeSacks), false);
            }
            if (cart) {
                // Two that go together, one behind the other: the path has no room for carts to pass. Their wheels stay off the banks.
                Route middle = Route.path(w.x(), w.y(), w.z(), false, 0.15f);
                Route again = Route.path(w.x(), w.y(), w.z(), true, 0.15f);
                List<Route> out = new ArrayList<>(List.of(middle));
                List<Route> back = new ArrayList<>(List.of(again));
                // Where the streets go on in steps, the cart stays at the end of the path, and what is in it is carried from there.
                if (legs != null && !legs[0].steep() && !legs[3].steep()) {
                    out.addFirst(legs[0]);
                    back.addLast(legs[3]);
                }
                if (legs != null && !legs[1].steep() && !legs[2].steep()) {
                    out.addLast(legs[1]);
                    back.addFirst(legs[2]);
                }
                Carter.add(cast, movers, "carter", look, speed, out, back, null, load, 5.2 * Clock.HOUR + (k - 5) * 9);
                continue;
            }
            if (legs != null) {
                // At whatever pace in reason leaves the shortest wait before they go again.
                Timeline best = null;
                for (float s = 1.05f; s < 1.45f; s += 0.05f) {
                    Timeline line = porter(legs, down, up, s, fish ? stores.yardFish : stores.yardSacks, fish ? stores.driedFish : stores.storeSacks, load);
                    if (best == null || Cast.every(line.length) < Cast.every(best.length) || Cast.every(line.length) == Cast.every(best.length) && line.length > best.length) {
                        best = line;
                    }
                }
                // As many as it takes for one to set out every day. Some go in the afternoon, and are on the path at night with a lantern.
                for (int m = 0; m < Cast.every(best.length) / Clock.DAY; m++) {
                    cast.haul("porter", m == 0 ? look : Looks.porter(cast.dice()), best, (4.5 + 11 * offset) * Clock.HOUR + m * Clock.DAY, false);
                    sent++;
                }
            } else {
                double[] a = Walks.start(down);
                double[] b = Walks.start(up);
                Timeline line = Timeline.builder().stay(a[0], a[1], a[2], a[3], Doing.STAND, null, 6).walk(down, speed, null).stay(b[0], b[1], b[2], b[3], Doing.STAND, load, 6).walk(up, speed, load).build();
                cast.haul("porter", look, line, (4.5 + 11 * offset) * Clock.HOUR, false);
            }
        }
        // The rope's towers and the way are looked after by one who walks it with a staff.
        Timeline watch = Timeline.builder().walk(down, 1.5f, Held.STAFF).stay(Walks.start(up)[0], Walks.start(up)[1], Walks.start(up)[2], Walks.start(up)[3], Doing.LOOK_OUT, null, 12)
                .walk(up, 1.4f, Held.STAFF).stay(Walks.start(down)[0], Walks.start(down)[1], Walks.start(down)[2], Walks.start(down)[3], Doing.LOOK_OUT, null, 12).build();
        cast.haul("way warden", Looks.warden(), watch, 5 * Clock.HOUR, true);
    }

    /** Down with nothing but a stick of bread, up with a load. */
    private static Timeline porter(Route[] legs, Route down, Route up, float speed, Stores.Pile yard, Stores.Pile store, Held load) {
        Stop put = yard.put();
        Stop take = store.take();
        return Timeline.builder().hand(put.x(), put.y(), put.z(), put.yaw(), load, null, 2).stay(put.x(), put.y(), put.z(), put.yaw() + 1.5, Doing.DRINK, null, 8)
                .walk(legs[0], speed * 1.05f, null).walk(down, speed * 1.1f, null).walk(legs[1], speed * 1.05f, null).hand(take.x(), take.y(), take.z(), take.yaw(), null, load, 2)
                .walk(legs[2], speed, load).walk(up, speed, load).walk(legs[3], speed, load).build();
    }

    private static double[] spot(Stores.Pile p) {
        return new double[]{p.standX(), p.standY(), p.standZ()};
    }

    /** From a place in town to the path, from the path to one in the port, and both back; null if there is no way. */
    private Route[] legs(double[] from, double[] top, double[] foot, double[] to, boolean cart) {
        double[][] ways = {from, top, foot, to, to, foot, top, from};
        Route[] out = new Route[4];
        for (int i = 0; i < 4; i++) {
            out[i] = cart ? cast.walks.wide(ways[i * 2], ways[i * 2 + 1]) : cast.walks.find(ways[i * 2], ways[i * 2 + 1]);
        }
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
        for (int i = 0; i < Math.min(most, homes.size()); i++) {
            Building b = homes.get(i);
            boolean tent = b.kind() == Kind.TENT;
            Building well = i % 5 == 1 && !tent ? stores.nearest(Kind.WELL, b) : null;
            if (well != null) {
                // Water, on a yoke.
                cast.round("water carrier", Looks.waterCarrier(cast.dice()), List.of(Food.drawn(well, i / 5), Food.poured(b), door(b, true, Doing.LEAN, null, 12)));
                continue;
            }
            List<Stop> day = new ArrayList<>();
            day.add(door(b, true, i % 3 == 0 ? Doing.SWEEP : Doing.LOOK_OUT, i % 3 == 0 && !tent ? Held.BROOM : null, cast.about(16)));
            if (!tent && i % 2 == 0) {
                day.add(in(b, 14, b.deep() - 11, 14, b.deep(), Doing.WEIGH, null, cast.about(20)));
            }
            List<Stop> shopping = b.inPort() || i % 3 == 2 || tent ? List.of() : stores.shopping();
            if (!shopping.isEmpty()) {
                // Home with it.
                day.addAll(shopping);
                Stop home = door(b, false, Doing.LIFT, Held.BASKET, 1.3);
                day.add(new Stop(home.x(), home.y(), home.z(), home.yaw(), Doing.LIFT, Held.BASKET, null, 1.3, null));
                day.add(stroll(false, 8));
            } else {
                day.add(stroll(b.inPort(), 10));
                day.add(stroll(b.inPort(), 12));
            }

            cast.round(tent ? "delver" : "townsperson", tent ? Looks.delver(cast.dice(), 1 + i % 3) : Looks.townsfolk(cast.dice()), day);
        }
    }

    private void children() {
        cast.hours(8, 18);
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
        cast.hours();
    }
}
