package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Cast.Stop;
import com.example.abyss.life.Look.Held;
import com.example.abyss.world.gen.island.Lift;

import java.util.ArrayList;
import java.util.List;

/**
 * Delvers of the first ranks: a few about each lower station, a long way from each other, who look over the ledges of The Edge
 * for what the abyss has left there. They dig where something shows, look at what they have, and bring it to the station, where
 * it is sorted, booked and sent up; then they drink something and go again.
 */
final class Delvers {

    /** How many go out from a station, and the nearest and furthest they look, in blocks. */
    private static final int EACH = 3;
    private static final double NEAR = 28;
    private static final double FAR = 130;

    private final Cast cast;

    private Delvers(Cast cast) {
        this.cast = cast;
    }

    static void gather(Cast cast) {
        Delvers d = new Delvers(cast);
        for (Lift l : cast.map.lifts) {
            d.from(l);
        }
    }

    /** On the lower platform, as in {@link LiftCrew}: blocks towards the car, and to the right of that. */
    private static double[] platform(Lift l, double a, double b) {
        return new double[]{l.x(l.length - a, -b), l.footY, l.z(l.length - a, -b)};
    }

    private void from(Lift l) {
        double[] bench = platform(l, -2.3, 3);
        double[] to = platform(l, -2.6, 5);
        double[] rest = platform(l, -6.4, -1.5);
        double[] view = platform(l, 0, -1.5);
        long home = cast.walks.stand(bench[0], bench[1], bench[2], 1.5);
        if (home < 0) {
            cast.lost.add("young delver: no place at the bench of lift " + l.number);
            return;
        }
        List<double[]> taken = new ArrayList<>();
        for (int k = 0; k < EACH; k++) {
            List<Stop> day = new ArrayList<>();
            Held find = k == 1 ? Held.PACK : Held.FIND;
            // What they have goes onto the bench; if it is much, it takes longer.
            day.add(new Stop(bench[0], bench[1], bench[2], Math.atan2(to[2] - bench[2], to[0] - bench[0]), Doing.LIFT, find, null, 2.4, null));
            day.add(new Stop(rest[0], rest[1], rest[2], Math.atan2(view[2] - rest[2], view[0] - rest[0]), k == 0 ? Doing.DRINK : Doing.TALK, k == 0 ? Held.MUG : null, k == 0 ? Held.MUG : null,
                    cast.about(16), Held.PICK));
            List<double[]> spots = spots(l, home, taken);
            for (int i = 0; i < spots.size(); i++) {
                double[] p = spots.get(i);
                boolean last = i == spots.size() - 1;
                double yaw = cast.random.nextDouble() * 6.28;
                day.add(cast.anywhere(new Stop(p[0], p[1], p[2], yaw, i % 2 == 0 ? Doing.LOOK_OUT : Doing.PICK, i % 2 == 0 ? null : Held.PICK, i % 2 == 0 ? null : Held.PICK, cast.about(i % 2 == 0 ? 11 : 26), Held.PICK)));
                if (last) {
                    day.add(cast.anywhere(new Stop(p[0] + 1e-3, p[1], p[2], yaw + 0.5, Doing.PICK, Held.PICK, Held.PICK, cast.about(24), null)));
                    day.add(cast.anywhere(new Stop(p[0] + 2e-3, p[1], p[2], yaw + 0.5, Doing.WEIGH, Held.FIND, Held.FIND, cast.about(9), find)));
                }
            }
            if (spots.isEmpty()) {
                return; // shut in by the rock: whoever works here has the ledge to themselves
            }
            cast.round("young delver", Looks.delver(cast.dice()), 1.2, day);
        }
    }

    /** Two or three places on the ledge, each some way on from the last, that one can walk to and nobody else is at. */
    private List<double[]> spots(Lift l, long home, List<double[]> taken) {
        List<double[]> out = new ArrayList<>();
        long at = home;
        for (int attempt = 0; attempt < 26 && out.size() < 3; attempt++) {
            double a = cast.random.nextDouble() * 2 * Math.PI;
            double r = NEAR + (FAR - NEAR) * cast.random.nextDouble();
            double x = l.footX + Math.cos(a) * r;
            double z = l.footZ + Math.sin(a) * r;
            if (taken.stream().anyMatch(p -> Math.hypot(p[0] - x, p[2] - z) < 22)) {
                continue;
            }
            long spot = -1;
            for (int d = 0; d < 30 && spot < 0; d++) {
                spot = cast.walks.stand(x, l.footY + (d % 2 == 0 ? d / 2 : -(d + 1) / 2) * 1.5, z, 0.8);
            }
            if (spot < 0 || cast.walks.easy(at, spot) == null || cast.walks.easy(spot, home) == null) {
                continue;
            }
            out.add(Walks.place(spot));
            taken.add(Walks.place(spot));
            at = spot;
        }
        return out;
    }
}
