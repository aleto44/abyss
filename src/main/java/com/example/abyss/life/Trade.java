package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Cast.Stop;
import com.example.abyss.life.Look.Held;
import com.example.abyss.life.Stores.Pile;
import com.example.abyss.life.Walks.Route;
import com.example.abyss.world.gen.island.Buildings;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownPlan.Kind;

import java.util.ArrayList;
import java.util.List;

import static com.example.abyss.life.Cast.hand;
import static com.example.abyss.life.Cast.in;
import static com.example.abyss.life.Works.swap;

/**
 * What the island lives off. Artifacts go out: packed in the hall into iron-bound cases, carried down the path between guards, kept
 * in the strong store until a ship lies at the jetty. For them come iron, cloth, salt, rope, glass and wine: off the ship, into the
 * store, up by the long rope and on backs to the yard, and out over the counters of the market.
 */
final class Trade {

    /** What the crew of a ship puts down on the jetty and takes from there, by the time the hour's first is made fast. */
    record Berth(Pile crates, Pile sacks, Pile cases, double landing, double every) {
    }

    private final Cast cast;
    private final Stores stores;
    private final List<Mover> movers;

    private Trade(Cast cast, List<Mover> movers, Stores stores) {
        this.cast = cast;
        this.stores = stores;
        this.movers = movers;
    }

    static void gather(Cast cast, List<Mover> movers, Stores stores) {
        Trade t = new Trade(cast, movers, stores);
        if (cast.berth != null && stores.store != null) {
            t.dockers(cast.berth);
        }
        if (stores.market != null) {
            t.market();
        }
        if (stores.hall != null) {
            t.packing();
        }
    }

    // ------------------------------------------------------------------ at the jetty

    private void dockers(Berth berth) {
        for (int k = 0; k < 4; k++) {
            boolean crates = k % 2 == 0;
            Pile from = crates ? berth.crates : berth.sacks;
            Pile to = crates ? stores.storeCrates : stores.storeSacks;
            // As many times as it takes, between this ship and the next.
            for (int trips = k < 2 ? 4 : 3; trips > 0; trips--) {
                List<Stop> day = new ArrayList<>();
                for (int n = 0; n < trips; n++) {
                    day.add(from.take());
                    day.add(to.put());
                }
                Building b = stores.store;
                double u = b.front() / 2.0 + (k - 1.5) * 9;
                day.add(in(b, u, -6 - k % 2 * 3, b.front() / 2.0, -14, k % 2 == 0 ? Doing.TALK : Doing.DRINK, null, 20));
                Look look = Looks.docker(cast.dice());
                Timeline line = cast.line("docker", 1.45, day);
                if (line != null && line.length < berth.every - 5) {
                    cast.idle("docker", look, line.stretched(berth.every), berth.landing + 6 + k * 13);
                    // Another for the ship that comes in the evening.
                    cast.hours(18, 6);
                    cast.idle("docker", Looks.docker(cast.others.nextInt() & 0xFFFFFF), line.stretched(berth.every), berth.landing + 6 + k * 13);
                    cast.hours();
                    break;
                }
            }
        }
        // What goes out stands ready before the ship is in.
        List<Stop> day = List.of(stores.cases.take(), berth.cases.put(), stores.cases.by(Doing.WEIGH, null, 12));
        cast.timed("strong-room man", Looks.bearer(cast.dice()), 1.3, berth.every, berth.landing - 330, day);
        cast.hours(18, 6);
        cast.timed("strong-room man", Looks.bearer(cast.others.nextInt() & 0xFFFFFF), 1.3, berth.every, berth.landing - 330, day);
        cast.hours();
        Building b = stores.strong;
        List<Stop> keeps = List.of(in(b, b.front() / 2.0 + 9, -5, b.front() / 2.0 + 8, -40, Doing.STAND, Held.SPEAR, 40).then(Held.SPEAR),
                in(b, b.front() / 2.0 - 9, -6, b.front() / 2.0 - 40, -20, Doing.LOOK_OUT, Held.SPEAR, 14).then(Held.SPEAR));
        cast.round("guard", Looks.guard(cast.dice(), 1), keeps);
        cast.hours(18, 6);
        cast.round("guard", Looks.guard(cast.others.nextInt() & 0xFFFFFF, 1), keeps);
        cast.hours();
    }

    // ------------------------------------------------------------------ the market

    private void market() {
        Building b = stores.market;
        Pile goods = stores.pile(b, Held.CRATE, 36, 30, 36, 24.5, 2, 2, 8);
        Pile behind = goods.from(b, 36, 37);
        if (stores.yardCrates != null) {
            for (int k = 0; k < 4; k++) {
                cast.round("market porter", Looks.porter(cast.dice()), List.of(stores.yardCrates.take(), (k % 2 == 0 ? goods : behind).put(), (k % 2 == 0 ? goods : behind).by(Doing.LEAN, null, 5)));
            }
            // Salt comes in sacks, and goes straight to its counter.
            cast.relay("market porter", () -> Looks.porter(cast.dice()), List.of(stores.yardSacks.take(), stores.counters[2].put(), in(b, 80, 31, 70, 31, Doing.LEAN, null, 8)));
        }
        // Opens the crates, and puts what was in them out.
        for (int k = 0; k < 2; k++) {
            List<Stop> day = new ArrayList<>();
            Stop opens = in(b, k == 0 ? 52 : 18, 28, k == 0 ? 52 : 18, 32, Doing.HAMMER, Held.HAMMER, 26);
            // The one that is open stands before them until there is room for the next.
            stores.pile(b, Held.CRATE, Stores.WARES[k == 0 ? 0 : 3], 1, 0, k == 0 ? 52 : 18, 31, k == 0 ? 52 : 18, 28, 1, 1, 1);
            Stop counts = in(b, k == 0 ? 52 : 18, 28, k == 0 ? 52 : 18, 32, Doing.WEIGH, null, 16);
            day.add((k == 0 ? goods : behind).take());
            day.add(swap(opens, Held.CRATE, Held.HAMMER));
            day.add(opens);
            day.add(swap(opens, Held.HAMMER, null));
            for (int c : k == 0 ? new int[]{0, 1, 5} : new int[]{3, 4}) {
                day.add(counts);
                day.add(swap(counts, null, Stores.WARES[c]));
                day.add(stores.counters[c].put());
            }
            cast.round("unpacker", Looks.unpacker(cast.dice()), day);
        }
        for (int k = 0; k < 6; k++) {
            int x = Buildings.COUNTERS[k % 3];
            int[] row = Buildings.COUNTER_ROWS[k / 3];
            cast.round("merchant", Looks.merchant(cast.dice()), List.of(in(b, x - 3, row[1], x - 2, row[0], Doing.TALK, null, cast.about(12)), in(b, x - 5, row[1], x - 5, row[0], Doing.WEIGH, Held.LEDGER, cast.about(9)),
                    in(b, x - 1, row[1], x, row[0], Doing.STAND, null, cast.about(9))));
        }
        // It is all the hall's: somebody from there writes down what goes over the counters, and takes the book back.
        List<Stop> books = new ArrayList<>(List.of(in(b, 22, 27, 17, 20, Doing.WEIGH, Held.LEDGER, 14).then(Held.LEDGER), in(b, 62, 34, 69, 40, Doing.WEIGH, Held.LEDGER, 14).then(Held.LEDGER)));
        if (stores.hall != null) {
            int cx = stores.hall.front() / 2;
            books.add(in(stores.hall, cx + 13, 56, cx + 40, 56, Doing.TALK, Held.LEDGER, 12).then(Held.LEDGER));
        }
        cast.round("market clerk", Looks.clerk(cast.dice()), books);
        // Who works with it comes for it.
        Building smithy = stores.first(Kind.SMITHY);
        if (smithy != null) {
            Pile iron = stores.pile(smithy, Held.BARS, 31, 19, 31, 13, 1, 4, 8);
            int back = smithy.deep() - 1;
            Stop forge = in(smithy, 14, back - 16, 14, back - 9, Doing.STIR, Held.TONGS, 9);
            Stop anvil = in(smithy, 25, 10.5, 25, 15, Doing.HAMMER, Held.HAMMER, 26);
            List<Stop> day = new ArrayList<>(List.of(iron.take(), swap(forge, Held.BARS, Held.TONGS)));
            for (int k = 0; k < 5; k++) {
                // Heated again and again, and cooled in the barrel at last.
                day.addAll(List.of(forge.then(Held.TONGS), swap(anvil, Held.TONGS, Held.HAMMER), anvil, swap(anvil, Held.HAMMER, Held.TONGS)));
            }
            day.add(in(smithy, smithy.front() - 8, back - 13, smithy.front() - 8, back - 8, Doing.WEIGH, Held.TONGS, 5));
            cast.round("smith", Looks.smith(), day);
            // By the clock alone, so that the bellows go with him.
            Timeline boy = cast.line("smith's boy", 1.3, List.of(in(smithy, 26.3, back - 8.5, 20, back - 8.5, Doing.PUMP, null, 34), stores.customer(0, 0).take(), iron.put()));
            if (boy != null) {
                boy = boy.stretched(cast.day(boy.length));
                cast.byDay("smith's boy", Looks.apprentice(), boy);
                double[] hinge = smithy.at(20, back - 8.5);
                double[] end = smithy.at(21, back - 8.5);
                cast.byDay(movers, new Machines.Bellows(boy, hinge[0], smithy.y() + 0.77, hinge[1], Math.atan2(end[1] - hinge[1], end[0] - hinge[0])));
            }
        }
        Building shop = stores.first(Kind.OUTFITTER);
        if (shop != null) {
            Stop counter = in(shop, shop.front() / 2.0 - 4, shop.deep() - 9.5, 10, shop.deep() - 6, Doing.WEIGH, null, 10);
            cast.round("outfitter", Looks.outfitter(cast.dice()), List.of(stores.customer(1, 0).take(), swap(counter, Held.CLOTH, null), counter, in(shop, shop.front() / 2.0, shop.deep() - 9.5, shop.front() / 2.0, 0, Doing.TALK, null, 24)));
        }
        // Rope for whoever goes down.
        cast.map.lifts.stream().limit(2).forEach(l -> {
            double[] p = {l.x(-5.2, 0), l.topY, l.z(-5.2, 0)};
            Pile rope = stores.customer(3, 0);
            cast.relay("delver", () -> Looks.delver(cast.dice(), 2), List.of(rope.by(Doing.TALK, null, 9), rope.take(), new Stop(p[0], p[1], p[2], Math.atan2(l.dirZ, l.dirX), Doing.LOOK_OUT, Held.COIL, Held.COIL, 14, null)));
        });
    }

    // ------------------------------------------------------------------ out of the hall

    private void packing() {
        Building b = stores.hall;
        int cx = b.front() / 2;
        Stop packs = in(b, cx + 20, 50, cx + 20, 55, Doing.HAMMER, Held.HAMMER, 16);
        cast.round("packer", Looks.bearer(cast.dice()), List.of(cast.finds.take(), swap(packs, Held.TRAY, null), cast.finds.take(), swap(packs, Held.TRAY, null), in(b, cx + 20, 50, cx + 20, 55, Doing.WEIGH, null, 40), swap(packs, null, Held.HAMMER), packs,
                swap(packs, Held.HAMMER, Held.CASE), cast.packed.put()));
    }

    /**
     * Down the path with the cases, and back: three who carry, one with a staff before them and one behind.
     *
     * @param ways from the hall to the path, along it, on to the strong store, and the same back
     */
    static void convoy(Cast cast, Pile from, Pile to, List<Route> ways) {
        double far = 0;
        for (Route r : ways) {
            far += r.length();
        }
        // And a second to spare: home on the very stroke, rounding could make it a day more than there are parties for.
        double stands = 2 * 2.4 + 1;
        // At a walk that brings them home in as few days as can be, with a night's sleep before they go again.
        double day = Clock.DAY;
        while (far / (day - Cast.OWN - stands) > 1.45) {
            day += Clock.DAY;
        }
        float speed = (float) Math.max(1.12, far / (day - Cast.OWN - stands));
        double start = (6 + cast.random.nextDouble()) * Clock.HOUR;
        // If it takes them longer than a day there are more such parties, each where the one before it was a day ago.
        int parties = (int) (day / Clock.DAY);
        for (int k = 0; k < 5 * parties; k++) {
            boolean guard = k % 5 % 4 == 0;
            Timeline.Builder t = Timeline.builder();
            for (int half = 0; half < 2; half++) {
                Pile p = half == 0 ? from : to;
                Stop s = p.take();
                if (guard) {
                    t.stay(s.x(), s.y(), s.z(), s.yaw(), Doing.STAND, Held.SPEAR, 2.4);
                } else {
                    t.hand(s.x(), s.y(), s.z(), s.yaw(), half == 0 ? null : Held.CASE, half == 0 ? Held.CASE : null, 2.4);
                }
                for (Route r : ways.subList(half * ways.size() / 2, (half + 1) * ways.size() / 2)) {
                    t.walk(r, speed, guard ? Held.SPEAR : half == 0 ? Held.CASE : null);
                }
            }
            Timeline line = t.build();
            cast.haul(guard ? "guard" : "bearer", guard ? Looks.guard(cast.dice(), 1) : Looks.bearer(cast.dice()), line, start + k % 5 * 2.6 + k / 5 * Clock.DAY, false);
        }
    }
}
