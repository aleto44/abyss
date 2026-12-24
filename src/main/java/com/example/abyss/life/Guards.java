package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Cast.Stop;
import com.example.abyss.life.Look.Held;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownPlan.Kind;
import com.example.abyss.world.gen.island.TownPlan.Street;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.example.abyss.life.Cast.in;

/** The town's guards: the watch on its rounds through the streets of the town and the port, one at the market, and the hall's own by the seat. */
final class Guards {

    /** Places a watchman comes by, and how far apart these are. */
    private static final int STOPS = 5;
    private static final double APART = 26;

    private Guards() {
    }

    static void gather(Cast cast) {
        watch(cast, cast.map.townStreets, 5);
        watch(cast, cast.map.portStreets, 2);
        List<Building> markets = cast.map.all(Kind.MARKET);
        if (!markets.isEmpty()) {
            Building b = markets.getFirst();
            cast.round("guard", Looks.guard(cast.dice(), 1), List.of(in(b, 4, -5, 4, -40, Doing.STAND, Held.SPEAR, 30).then(Held.SPEAR),
                    in(b, b.front() - 4, -5, b.front() - 4, -40, Doing.LOOK_OUT, Held.SPEAR, 22).then(Held.SPEAR)));
        }
        for (Building hall : cast.map.all(Kind.TOWN_HALL)) {
            int cx = hall.front() / 2;
            for (int k = 0; k < 4; k++) {
                int s = k % 2 == 0 ? -1 : 1;
                double u = cx + s * (k < 2 ? 15 : 24);
                double v = k < 2 ? 73 : 46;
                cast.hours(k < 2 ? 6 : 18, k < 2 ? 18 : 6);
                cast.round("guard", Looks.guard(cast.dice(), 2), List.of(in(hall, u, v, u, 0, Doing.STAND, Held.SPEAR, 45).then(Held.SPEAR),
                        in(hall, u, v - 6, cx, v - 30, Doing.LOOK_OUT, Held.SPEAR, 12).then(Held.SPEAR)));
                cast.hours();
            }
        }
    }

    /** Where one can stand by a point of a street: that lies as high as it was planned, and the ground there may be a little higher or lower. Null if nowhere. */
    private static double[] onGround(Cast cast, double[] p) {
        for (double off : new double[]{0, 1, -1, 2, -2}) {
            long at = cast.walks.stand(p[0], p[1] + off, p[2], 2.2);
            if (at >= 0) {
                return Walks.place(at);
            }
        }
        return null;
    }

    /** Rounds through the streets, each of the watch with a part of them. */
    private static void watch(Cast cast, List<Street> streets, int many) {
        List<double[]> places = new ArrayList<>();
        for (Street s : streets) {
            if (s.name().startsWith("Port Road")) {
                continue; // it goes up over the pass, where nobody lives
            }
            for (double[] p : TownMap.along(s, APART)) {
                double[] on = onGround(cast, p);
                if (on != null && places.stream().noneMatch(o -> Math.hypot(o[0] - on[0], o[2] - on[2]) < APART * 0.7)) {
                    places.add(on);
                }
            }
        }
        double[] last = null;
        for (int k = 0; k < many && !places.isEmpty(); k++) {
            // From as far as can be from where the one before them goes, always on to the nearest.
            double[] from = last;
            double[] at = from == null ? places.getFirst() : places.stream().max(Comparator.comparingDouble(p -> Math.hypot(p[0] - from[0], p[2] - from[2]))).get();
            last = at;
            List<Stop> round = new ArrayList<>();
            for (int i = 0; i < STOPS && !places.isEmpty(); i++) {
                double[] here = at;
                at = places.stream().min(Comparator.comparingDouble(p -> Math.hypot(p[0] - here[0], p[2] - here[2]))).get();
                places.remove(at);
                round.add(cast.anywhere(new Stop(at[0], at[1], at[2], cast.random.nextDouble() * 6.28, i % 2 == 0 ? Doing.LOOK_OUT : Doing.STAND, Held.SPEAR, Held.SPEAR, cast.about(9), Held.SPEAR)));
            }
            // One goes by day, the next by night; there are more of them about at night.
            cast.hours(k % 2 == 0 ? 18 : 6, k % 2 == 0 ? 6 : 18);
            cast.round("guard", Looks.guard(cast.dice(), k == 1 ? 1 : 0), 1.35, round);
            cast.hours();
        }
    }
}
