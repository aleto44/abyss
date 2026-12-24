package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Cast.Stop;
import com.example.abyss.life.Look.Held;
import com.example.abyss.life.Walks.Route;
import com.example.abyss.life.Stores.Pile;
import com.example.abyss.world.gen.island.Buildings;
import com.example.abyss.world.gen.island.IslandProcessor;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownPlan.Kind;

import java.util.ArrayList;
import java.util.List;

import static com.example.abyss.life.Cast.at;
import static com.example.abyss.life.Cast.door;
import static com.example.abyss.life.Cast.hand;
import static com.example.abyss.life.Cast.in;

/**
 * What the town eats and drinks, from where it grows to where it is eaten. Grain is sown, cut, beaten out, stored, ground and
 * baked; greens are picked for the stall; hunters bring game to the lodge, where it is cut up and the skins are dressed; the
 * fishers' catch is dried on the racks and goes to the tavern and up to town; water is drawn at the wells and carried to whoever needs it.
 */
final class Food {

    private final Cast cast;
    private final List<Mover> movers;
    private final Stores stores;

    private Food(Cast cast, List<Mover> movers, Stores stores) {
        this.cast = cast;
        this.movers = movers;
        this.stores = stores;
    }

    static void gather(Cast cast, List<Mover> movers, Stores stores) {
        Food f = new Food(cast, movers, stores);
        f.water();
        f.fields();
        f.hunting();
        for (Building b : cast.map.all(Kind.INN, Kind.TAVERN)) {
            f.kitchen(b);
        }
    }

    // ------------------------------------------------------------------ water

    private void water() {
        for (Building w : cast.map.all(Kind.WELL)) {
            windlass(w);
            List<Building> thirsty = new ArrayList<>(cast.map.all(Kind.INN, Kind.TAVERN, Kind.BAKERY, Kind.SMITHY, Kind.FARM, Kind.LODGE).stream()
                    .filter(b -> b.inPort() == w.inPort() && stores.nearest(Kind.WELL, b) == w).toList());
            for (int k = 0; k < 2 && !thirsty.isEmpty(); k++) {
                List<Stop> day = new ArrayList<>();
                for (int n = k; n < thirsty.size() && n < k + 5; n += 2) {
                    day.add(drawn(w, k));
                    day.add(poured(thirsty.get(n)));
                }
                if (!day.isEmpty()) {
                    cast.round("water carrier", Looks.waterCarrier(cast.dice()), day);
                }
            }
        }
    }

    /** The drum, the pail, and whoever winds it up, takes it off and empties it into the trough: all by one time. */
    private void windlass(Building w) {
        double[] rim = w.at(Buildings.SHAFT[0], 6.9);
        double[] corner = w.at(18.5, 6.9);
        double[] shaft = w.at(Buildings.SHAFT[0], Buildings.SHAFT[1]);
        double in = Math.atan2(shaft[1] - rim[1], shaft[0] - rim[0]);
        float y = (float) w.y();
        Timeline line = winds(cast, movers, w, Buildings.SHAFT, Buildings.CRANK, Buildings.CRANK_AT, 2, "well keeper", Looks.wellKeeper(cast.dice()), (day, stands) -> {
            float step = y + 0.25f;
            day.walk(new Route(new float[]{(float) stands[0], (float) corner[0], (float) rim[0]}, new float[]{step, y, y}, new float[]{(float) stands[1], (float) corner[1], (float) rim[1]}), 1.2f, null)
                    .hand(rim[0], y, rim[1], in, null, Held.PAIL, 2.4).stay(rim[0], y, rim[1], in + Math.PI, Doing.TIP, Held.PAIL, 4.5).hand(rim[0], y, rim[1], in, Held.PAIL, null, 2.4)
                    .walk(new Route(new float[]{(float) rim[0], (float) corner[0], (float) stands[0]}, new float[]{y, y, step}, new float[]{(float) rim[1], (float) corner[1], (float) stands[1]}), 1.2f, null);
        });
        double[] trough = w.at(10, 2.5);
        movers.add(Machines.Still.water(11, 3, trough[0], y + 0.5, trough[1], in));
        cast.byDay(movers, new Machines.Bucket(shaft[0], y + Buildings.DRUM / 4.0 - 0.25, shaft[1], in, line.when(null, Held.PAIL, 0), line.when(Held.PAIL, null, 0)));
    }

    /**
     * A drum with a crank, and who turns it: down, up again, and then something else until it is time.
     *
     * @param shaft the middle of the drum, {@code crank} where they stand, a board above the floor, {@code at} where the crank begins, all from the front's corner
     */
    static Timeline winds(Cast cast, List<Mover> movers, Building b, double[] shaft, double[] crank, double at, int thick, String role, Look look,
                          java.util.function.BiConsumer<Timeline.Builder, double[]> then) {
        double[] middle = b.at(shaft[0], shaft[1]);
        double[] stands = b.at(crank[0], crank[1]);
        double[] arm = b.at(at, shaft[1]);
        double[] ahead = b.at(crank[0], crank[1] + 1);
        double yaw = Math.atan2(ahead[1] - stands[1], ahead[0] - stands[0]);
        // Their left is a quarter turn back from where they look.
        boolean left = (arm[0] - middle[0]) * Math.sin(yaw) - (arm[1] - middle[1]) * Math.cos(yaw) > 0;
        double step = b.y() + 0.25;
        Timeline.Builder day = Timeline.builder().stay(stands[0], step, stands[1], yaw, Doing.UNWIND, null, Machines.DOWN).stay(stands[0], step, stands[1], yaw, Doing.STAND, null, Machines.DIPS)
                .stay(stands[0], step, stands[1], yaw, Doing.WIND, null, Machines.UP - Machines.DOWN - Machines.DIPS);
        then.accept(day, stands);
        Timeline line = day.stay(stands[0], step, stands[1], yaw, Doing.STAND, null, Machines.DRAWS - day.length()).build();
        cast.byDay(role, look, line);
        double axis = b.y() + Buildings.DRUM / 4.0;
        cast.byDay(movers, Machines.Windlass.drum(middle[0], axis, middle[1], yaw, thick));
        cast.byDay(movers, Machines.Windlass.crank(arm[0], axis, arm[1], yaw, left));
        return line;
    }

    /** Two pails filled at a well's trough. */
    static Stop drawn(Building well, int k) {
        return hand(well, 6 + 6 * (k % 3), -2.5, 6 + 6 * (k % 3), 3, Held.PAILS, Held.YOKE);
    }

    /** And emptied by somebody's door. */
    static Stop poured(Building b) {
        double u = b.front() / 2.0 + 5;
        return hand(b, u, -4, u - 5, 10, Held.YOKE, Held.PAILS);
    }

    // ------------------------------------------------------------------ the fields

    private void fields() {
        List<Building> fields = cast.map.all(Kind.FIELD);
        List<Building> farms = cast.map.all(Kind.FARM);
        Building mill = stores.first(Kind.MILL);
        Pile sheaves = stores.pile(mill, Held.SHEAF, 8.5, 9.5, 15, 10, 3, 3, 9);
        for (int i = 0; i < fields.size(); i++) {
            Building f = fields.get(i);
            // Each at its own point of the year: some is being cut while other is sown.
            switch (i % 3) {
                case 0 -> reap(f, sheaves, i);
                case 1 -> pick(f, i);
                default -> sow(f, farms.isEmpty() ? null : farms.get(i % farms.size()));
            }
        }
        if (mill != null) {
            mill(mill, sheaves);
        }
        // Milk from the herd above the fields, for whoever bakes and cooks.
        Building wants = stores.first(Kind.BAKERY);
        if (!farms.isEmpty() && wants != null) {
            Building farm = stores.nearest(Kind.FARM, wants);
            // The one that is milked stands tied before the house, its side to whoever does it.
            double by = farm.front() - 11;
            double off = -8;
            while (off > -14 && Double.isNaN(cast.walks.exact(farm.at(by, off)[0], farm.y(), farm.at(by, off)[1]))) {
                off--;
            }
            double[] goat = farm.at(by + 0.6, off + 2.3);
            cast.tied.add(new double[]{goat[0], farm.y(), goat[1], farm.facing(1, 0)});
            List<Stop> day = new ArrayList<>(List.of(in(farm, by, off, by, 0, Doing.MILK, null, 24), hand(farm, by, off, by, 0, null, Held.PAIL),
                    changing(door(wants, false, Doing.LIFT, null, 1.3), Held.PAIL, Held.STAFF)));
            fields.stream().max(java.util.Comparator.comparingInt(Building::y)).ifPresent(f ->
                    day.add(cast.anywhere(stores.grounded(in(f, f.front() / 2.0, f.deep() + 18, f.front() / 2.0, f.deep() + 40, Doing.LOOK_OUT, Held.STAFF, 30)))));
            cast.round("goatherd", Looks.goatherd(), day);
        }
    }

    private static Stop changing(Stop s, Held from, Held to) {
        return new Stop(s.x(), s.y(), s.z(), s.yaw(), Doing.LIFT, from, to, 1.3, to);
    }

    /** Somewhere among the furrows. */
    private Stop furrow(Building f, Doing doing, Held held, double secs) {
        double u = 14 + cast.random.nextInt(f.front() - 28);
        double v = 26 + cast.random.nextInt(f.deep() - 40);
        return stores.grounded(in(f, u, v, u + 5, v + 9, doing, held, secs)).then(held);
    }

    private void reap(Building f, Pile sheaves, int i) {
        Pile stook = stores.outside(f, Held.SHEAF, f.front() / 2.0 + 8, 12, 3, 3, 9);
        for (int k = 0; k < 2; k++) {
            Stop last = furrow(f, Doing.REAP, Held.SICKLE, cast.about(50));
            List<Stop> day = new ArrayList<>(List.of(furrow(f, Doing.REAP, Held.SICKLE, cast.about(50)), furrow(f, Doing.REAP, Held.SICKLE, cast.about(50)), last));
            if (stook != null) {
                day.add(changing(last, Held.SICKLE, Held.SHEAF));
                day.add(stook.put(Held.SICKLE));
            }
            cast.round("reaper", Looks.farmer(cast.dice()), day);
        }
        if (stook != null && sheaves != null) {
            for (int k = 0; k < 2; k++) {
                cast.round("sheaf carrier", Looks.grainCarrier(cast.dice()), List.of(stook.take(), sheaves.put(), sheaves.by(Doing.TALK, null, 5)));
            }
        }
    }

    private void pick(Building f, int i) {
        Pile baskets = stores.outside(f, Held.BASKET, f.front() / 2.0 - 8, 12, 2, 2, 4);
        Stop last = furrow(f, Doing.REAP, null, cast.about(26));
        List<Stop> day = new ArrayList<>(List.of(furrow(f, Doing.REAP, null, cast.about(30)), last));
        if (baskets != null) {
            day.add(changing(last, null, Held.BASKET));
            day.add(baskets.put());
        }
        cast.round("picker", Looks.farmer(cast.dice()), day);
        if (baskets != null && stores.stalls[1] != null) {
            cast.round("greens carrier", Looks.carrier(cast.dice()), List.of(baskets.take(), stores.stalls[1].put(), stores.stalls[1].by(Doing.TALK, null, 6)));
        }
    }

    private void sow(Building f, Building home) {
        List<Stop> hoes = new ArrayList<>();
        for (int n = 0; n < 3; n++) {
            hoes.add(furrow(f, Doing.HOE, Held.HOE, cast.about(24)));
        }
        if (home != null) {
            // Unless their field is shut in by others.
            hoes.add(cast.anywhere(door(home, true, Doing.LOOK_OUT, Held.HOE, 8).then(Held.HOE)));
        }
        cast.round("farmer", Looks.farmer(cast.dice()), hoes);
        cast.round("sower", Looks.farmer(cast.dice()), 0.9, List.of(furrow(f, Doing.SOW, Held.BASKET, 16), furrow(f, Doing.SOW, Held.BASKET, 14), furrow(f, Doing.SOW, Held.BASKET, 16)));
    }

    // ------------------------------------------------------------------ grain, flour, bread

    private void mill(Building mill, Pile sheaves) {
        Pile beaten = stores.pile(mill, Held.SACK, 30, 13, 30, 19, 2, 1, 6);
        Pile hopper = stores.pile(mill, Held.SACK, 64, 7, 59, 7, 1, 2, 6);
        Pile flour = stores.pile(mill, Held.FLOUR, 41.4, 41, 41, 36, 2, 1, 6);
        Stop floor = in(mill, 19, 31, 19, 22, Doing.THRESH, Held.FLAIL, 60);
        cast.round("thresher", Looks.millhand(cast.dice()), List.of(sheaves.take(), changing(floor, Held.SHEAF, Held.FLAIL), floor.then(Held.FLAIL)));
        Stop other = in(mill, 12.5, 18, 18, 22, Doing.THRESH, Held.FLAIL, 40);
        cast.round("thresher", Looks.millhand(cast.dice()), List.of(other, in(mill, 24, 29, 19, 22, Doing.SWEEP, Held.BROOM, 9), changing(in(mill, 24, 29, 19, 22, Doing.LIFT, null, 1), null, Held.SACK), beaten.put()));

        Building granary = stores.first(Kind.GRANARY);
        List<Stop> day = new ArrayList<>(List.of(beaten.take()));
        if (granary != null) {
            // Up its steps, to where it is dry; and what has lain long enough back down with them.
            double mid = granary.front() / 2;
            Pile[] kept = {stores.pile(granary, Held.SACK, Held.SACK, 1, 6, mid + 9, 11, mid + 3, 11, 1, 3, 9)};
            Pile k = new Pile(Held.SACK, kept[0].x(), kept[0].y(), kept[0].z(), kept[0].standX(), granary.y() + 1.5, kept[0].standZ());
            day.add(k.put());
            day.add(k.by(Doing.WEIGH, null, 6));
            day.add(k.take());
        }
        day.add(hopper.put());
        cast.round("grain porter", Looks.grainCarrier(cast.dice()), day);

        double[] c = mill.at(Buildings.STONES[0], Buildings.STONES[1]);
        cast.byDay(movers, new Machines.Bars(c[0], mill.y(), c[1], 2.3f, Machines::millstones));
        for (int k = 0; k < 2; k++) {
            cast.byDay("mill hand", Looks.millhand(cast.dice()), Person.pushing(c[0], mill.y(), c[1], 2.4, k * 2, Machines::millstones));
        }
        // While the stones stand still: more in at the top, and what came out into sacks.
        double u = Buildings.STONES[0];
        double v = Buildings.STONES[1];
        cast.timed("miller", Looks.miller(), 1.3, 120, Clock.MORNING + Machines.TURNS_FOR + 1, List.of(hand(mill, u + 7, v - 7, u, v, Held.SACK, null), in(mill, u + 9, v - 10, u, v, Doing.STAND, null, 20), hopper.by(Doing.WEIGH, null, 9), hopper.take()));
        cast.round("mill hand", Looks.millhand(cast.dice()), List.of(in(mill, 53, 36.5, 53, 42, Doing.STIR, null, 50), hand(mill, 53, 36.5, 53, 42, null, Held.FLOUR), flour.put()));

        Building bakery = stores.first(Kind.BAKERY);
        if (bakery != null) {
            bakery(bakery, flour);
        }
    }

    private void bakery(Building b, Pile flour) {
        int back = b.deep() - 6;
        Pile sacks = stores.pile(b, Held.FLOUR, 25, back - 2, 25, back - 8, 2, 1, 6);
        Pile bread = stores.pile(b, Held.LOAF, 29, 7, 25, 12, 1, 1, 4);
        List<Stop> day = new ArrayList<>(List.of(sacks.take(), changing(in(b, 12, 14, 11, 9, Doing.LIFT, null, 1), Held.FLOUR, null)));
        for (int k = 0; k < 3; k++) {
            // A sack makes more than one batch.
            day.addAll(List.of(in(b, 12, 14, 11, 9, Doing.KNEAD, null, 26), in(b, 19, back - 6, 13, back - 6, Doing.STIR, null, 18), hand(b, 19, back - 6, 13, back - 6, null, Held.LOAF), bread.put()));
        }
        // There is bread before anybody else is up.
        cast.hours(2.5, 14.5);
        cast.round("baker", Looks.baker(), day);
        cast.hours();
        for (int k = 0; k < 2; k++) {
            cast.round("flour carrier", Looks.grainCarrier(cast.dice()), List.of(flour.take(), sacks.put(), sacks.by(Doing.TALK, null, 6)));
            if (stores.stalls[0] != null) {
                cast.round("bread carrier", Looks.carrier(cast.dice()), List.of(bread.take(), stores.stalls[0].put(), stores.stalls[0].by(Doing.TALK, null, 7)));
            }
        }
    }

    // ------------------------------------------------------------------ game

    private void hunting() {
        Building b = stores.first(Kind.LODGE);
        if (b == null) {
            return;
        }
        Pile game = stores.pile(b, Held.GAME, 41, 5, 40, 0, 1, 2, 6);
        Pile meat = stores.pile(b, Held.MEAT, 19, 4, 20, 10, 1, 2, 2);
        Pile hides = stores.pile(b, Held.HIDE, 10, 4, 10, -1, 1, 1, 5);
        List<double[]> woods = woods(b);
        for (int k = 0; k < 2; k++) {
            List<Stop> day = new ArrayList<>();
            for (int n = k; n < woods.size(); n += 2) {
                double[] p = woods.get(n);
                double yaw = Math.atan2(p[2] - b.z(), p[0] - b.x()) + cast.random.nextDouble() - 0.5;
                day.add(cast.anywhere(new Stop(p[0], p[1], p[2], yaw, Doing.AIM, Held.BOW, Held.BOW, 27, Held.BOW)));
            }
            if (day.isEmpty()) {
                cast.lost.add("hunter: no wood to hunt in");
                break;
            }
            Stop last = day.getLast();
            double[] by = woods.get(k + (day.size() - 1) * 2);
            day.add(cast.anywhere(changing(new Stop(by[0] + 1e-3, by[1], by[2], last.yaw(), Doing.LIFT, null, null, 1, null), Held.BOW, Held.GAME)));
            day.add(game.put(Held.BOW));
            day.add(game.by(Doing.TALK, Held.BOW, 12).then(Held.BOW));
            cast.round("hunter", Looks.hunter(cast.dice()), 1.35, day);
        }
        // At the block: joints for the stall, and the skin goes to whoever dresses it.
        // What is on the block is there until the second half of it is carried off.
        stores.pile(b, Held.GAME, Held.MEAT, 2, 3, 31.5, 6.6, 31.5, 3.7, 1, 1, 1, 0);
        Stop block = in(b, 31.5, 3.7, 31.5, 7, Doing.CLEAVE, Held.CLEAVER, 38);
        Stop done = changing(block, null, Held.HIDE);
        cast.round("butcher", Looks.butcher(), List.of(game.take(), changing(block, Held.GAME, Held.CLEAVER), block.then(Held.CLEAVER), changing(block, Held.CLEAVER, Held.MEAT), meat.put(Held.CLEAVER),
                block.then(Held.CLEAVER), changing(block, Held.CLEAVER, Held.MEAT), meat.put(), done, hides.put(), in(b, 24, -2, 30, -20, Doing.LEAN, null, 24)));
        cast.round("tanner", Looks.tanner(), List.of(in(b, 6, 7.5, 6, 11, Doing.SCRAPE, null, 30), in(b, 21, 14.5, 15, 15, Doing.WEIGH, null, 14), in(b, 7, 7.5, 6, 11, Doing.SCRAPE, null, 18)));
        if (stores.stalls[2] != null) {
            cast.round("meat carrier", Looks.carrier(cast.dice()), List.of(meat.take(), stores.stalls[2].put(), stores.stalls[2].by(Doing.TALK, null, 8)));
        }
        // Skins are boots and packs before long.
        Building shop = stores.first(Kind.OUTFITTER);
        if (shop != null) {
            Pile skins = stores.pile(shop, Held.HIDE, 40, 2, 36, -3, 1, 1, 5);
            cast.round("hide carrier", Looks.carrier(cast.dice()), List.of(hides.take(), skins.put(), skins.by(Doing.TALK, null, 9)));
            Stop bench = in(shop, shop.front() / 2.0, shop.deep() - 19.5, shop.front() / 2.0, shop.deep() - 13, Doing.WEIGH, null, 20);
            Stop front = in(shop, shop.front() / 2.0 + 6, 0, shop.front() / 2.0, -20, Doing.SWEEP, Held.BROOM, 14);
            cast.timed("outfitter", Looks.outfitter(cast.dice()), 1.3, 360, 0, List.of(skins.take(), changing(bench, Held.HIDE, null), bench, front, bench, front));
        }
    }

    /** Up to six places between the trees, not far from the lodge, that one can walk to. */
    private List<double[]> woods(Building b) {
        double[] m = b.door();
        long home = cast.walks.stand(m[0], b.y(), m[1], 2.2);
        List<int[]> trees = new ArrayList<>(IslandProcessor.trees(cast.seed, (int) m[0] - 90, (int) m[1] - 90, (int) m[0] + 90, (int) m[1] + 90));
        java.util.Collections.shuffle(trees, cast.random);
        List<double[]> out = new ArrayList<>();
        int tries = 0;
        for (int[] t : trees) {
            double x = t[0] + 2.5 + t[4];
            double z = t[2] + 1.5;
            double d = Math.hypot(x - m[0], z - m[1]);
            // Where the trees stand close, and nobody lives.
            if (d < 30 || d > 85 || trees.stream().filter(o -> Math.hypot(o[0] - x, o[2] - z) < 14).count() < 4 || out.stream().anyMatch(o -> Math.hypot(o[0] - x, o[2] - z) < 14)
                    || cast.map.buildings.stream().anyMatch(o -> o.kind() != Kind.CUTTING && Math.hypot(o.x() + o.width() / 2.0 - x, o.z() + o.depth() / 2.0 - z) < 22)) {
                continue;
            }
            long spot = cast.walks.stand(x, t[1] + 1, z, 1.2);
            if (++tries > 24 || out.size() == 6) {
                break;
            }
            if (spot >= 0 && home >= 0 && cast.walks.easy(home, spot) != null && cast.walks.easy(spot, home) != null) {
                out.add(Walks.place(spot));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ where it is cooked

    /** An inn's larder by the door: a boy fills it, and the cook and the innkeeper empty it. */
    private void kitchen(Building b) {
        int back = b.deep() - 6;
        double mid = b.front() / 2;
        boolean port = b.inPort();
        Held food = port ? Held.CATCH : Held.BASKET;
        Pile larder = stores.pile(b, food, mid - 10, 2, mid - 10, -4, 2, 1, 2);
        Stop stirs = in(b, 11, b.deep() / 2.0, 6, b.deep() / 2.0, Doing.STIR, Held.SPOON, 40);
        Stop serves = in(b, b.front() / 2.0 + 5, back - 3.6, b.front() / 2.0 + 5, 0, Doing.WEIGH, null, 9);
        // They are open until late.
        cast.hours(9.5, 21.5);
        cast.round("cook", Looks.cook(), List.of(larder.take(), changing(stirs, food, Held.SPOON), stirs, serves, stirs, serves, stirs, serves));
        Stop pours = in(b, b.front() / 2.0, back - 3.6, b.front() / 2.0, 0, Doing.POUR, Held.MUG, 14).then(Held.MUG);
        Stop talks = in(b, 24, 24, 17, 19, Doing.TALK, Held.MUG, 6);
        cast.hours(13, 1);
        if (port) {
            cast.round("innkeeper", Looks.innkeeper(true), List.of(pours, talks, in(b, b.front() / 2.0 - 5, back - 3.6, b.front() / 2.0 - 5, 0, Doing.STAND, null, 8)));
            cast.hours();
            if (stores.driedFish != null) {
                cast.round("kitchen boy", Looks.carrier(cast.dice()), List.of(stores.driedFish.take(), larder.put(), door(b, true, Doing.LEAN, null, 9)));
            }
            return;
        }
        List<Stop> errands = new ArrayList<>();
        if (stores.market != null) {
            Pile cellar = stores.pile(b, Held.KEG, mid + 9, 2, mid + 9, -4, 2, 1, 4);
            errands.addAll(List.of(stores.customer(5, 0).take(), cellar.put()));
            cast.round("innkeeper", Looks.innkeeper(false), List.of(cellar.take(), changing(pours, Held.KEG, null), pours, talks, pours, talks, pours, talks, pours, talks, pours));
        } else {
            cast.round("innkeeper", Looks.innkeeper(false), List.of(pours, talks));
        }
        cast.hours();
        // What the stalls have, a different one each time.
        for (int k = 0; k < 2 && stores.square != null; k++) {
            errands.addAll(stores.food());
            errands.add(larder.put());
        }
        if (!errands.isEmpty()) {
            cast.round("kitchen boy", Looks.carrier(cast.dice()), errands);
        }
    }

    // ------------------------------------------------------------------ fish

    /** The fisherfolk of the port, and those who hang up what they catch. */
    static void fishing(Cast cast, List<Mover> movers, Stores stores, java.util.function.BiFunction<Double, Double, double[]> jetty) {
        Building b = stores.first(Kind.FISH_RACKS);
        if (b != null) {
            Stop hangs = in(b, 14, 10, 14, 5, Doing.WEIGH, Held.FISH, 30).then(Held.FISH);
            Stop takes = in(b, 28, 20, 28, 25, Doing.WEIGH, null, 22);
            cast.round("fish drier", Looks.fisher(cast.dice()), List.of(stores.wetFish.take(), changing(hangs, Held.CATCH, Held.FISH), hangs, in(b, 24, 10, 24, 5, Doing.WEIGH, Held.FISH, 26), takes,
                    changing(takes, null, Held.CATCH), stores.driedFish.put()));
        }
        // Off both sides of the jetty, where the ship doesn't lie: some stand, some sit with their legs over the water.
        for (int k = 0; k < 5; k++) {
            boolean sits = k % 2 == 1;
            double side = (k % 4 < 2 ? 1 : -1) * (sits ? 2.1 : 2.4);
            double[] p = jetty.apply(0.2 + 0.1 * k, side);
            double yaw = p[3] + (side > 0 ? Math.PI / 2 : -Math.PI / 2);
            for (double off = 0; off < 0.3 && sits && !cast.edge(p[0], p[1], p[2], yaw); off += 0.004) {
                // Where the boards end in a straight line, with nothing under their legs.
                p = jetty.apply(0.2 + 0.1 * k + off, side);
                sits = off < 0.29;
            }
            cast.round("fisher", Looks.fisher(cast.dice()), List.of(at(p[0], p[1], p[2], yaw, sits ? Doing.SIT_FISH : Doing.FISH, Held.ROD, 1e3)));
        }
        for (int k = 0; k < 2; k++) {
            // They haul their nets in by hand, and what is in them goes straight to the racks.
            double side = k == 0 ? -2.2 : 2.2;
            double[] p = jetty.apply(0.36 + 0.2 * k, side);
            double yaw = p[3] + (side > 0 ? Math.PI / 2 : -Math.PI / 2);
            Stop hauls = at(p[0], p[1], p[2], yaw, Doing.HAUL_IN, null, 26);
            movers.add(Machines.Still.over(Machines.Still.net(), 10, p[0] + Math.cos(yaw) * 0.5, p[1], p[2] + Math.sin(yaw) * 0.5, yaw - Math.PI / 2));
            List<Stop> day = new ArrayList<>(List.of(hauls));
            if (stores.wetFish != null) {
                day.add(changing(hauls, null, Held.CATCH));
                day.add(stores.wetFish.put(Held.NET));
                day.add(changing(hauls, Held.NET, null));
            }
            cast.round("net fisher", Looks.fisher(cast.dice()), day);
        }
    }
}
