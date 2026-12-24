package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Look.Held;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownPlan.Kind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The two who buy what only the hall may ({@code docs/game/economy.md}): the smuggler, in whatever corner behind the port's houses is furthest from
 * its streets, and their friend by the ropeway station in town. Both are looked for on the town as it stands, so every seed has its own places.
 */
final class Smugglers {

    /** How near a wall they stand, in quarter blocks, and how far from the streets is far enough. */
    private static final double WALL = 4.5;
    private static final double FAR = 26;

    private Smugglers() {
    }

    static void gather(Cast cast, List<double[]> town, List<double[]> harbour) {
        TownMap map = cast.map;
        List<Building> port = new ArrayList<>();
        for (Building b : map.all(Kind.WAREHOUSE, Kind.BOAT_SHED, Kind.TAVERN, Kind.CHANDLER, Kind.HARBOUR_OFFICE)) {
            if (b.inPort()) {
                port.add(b);
            }
        }
        // He does his business in the dark, and is there until the morning's first ship has been emptied; by day he sleeps.
        cast.hours(16, 8);
        place(cast, Folk.SMUGGLER, Looks.smuggler(), Held.WARES, corner(cast, port, harbour));
        Building station = map.all(Kind.ROPE_STATION).stream().filter(b -> !b.inPort()).findFirst().orElse(null);
        double[] by = station == null ? null : corner(cast, List.of(station), town);
        if (by == null) {
            // No room at the station itself: by one of the houses next to it, where the crates go past.
            by = corner(cast, map.buildings.stream().filter(b -> !b.inPort() && !b.kind().open && b.kind() != Kind.TOWN_HALL && b != station)
                    .sorted(Comparator.comparingDouble(b -> station == null ? 0 : Math.hypot(b.x() - station.x(), b.z() - station.z()))).limit(20).toList(), town);
        }
        // Whoever keeps the crates has the day: one of the two is always up.
        cast.hours(6, 22);
        place(cast, Folk.CONTACT, Looks.crateKeeper(), Held.LIDDED, by);
        cast.hours();
    }

    private static void place(Cast cast, String role, Look look, Held shows, double[] at) {
        if (at == null) {
            cast.lost.add(role + ": nowhere to stand");
            return;
        }
        // They don't leave it. Now and then there is nothing to be seen.
        cast.idle(role, look, Timeline.builder().stay(at[0], at[1], at[2], at[3], Doing.SHOW, shows, 50).stay(at[0], at[1], at[2], at[3], Doing.LOOK_OUT, null, 4).build());
    }

    /** The best place by one of some houses, with a wall behind it and a way to it: x, y, z and which way one looks there. Null if there is none. */
    private static double[] corner(Cast cast, List<Building> by, List<double[]> streets) {
        double[] best = null;
        double most = Double.NEGATIVE_INFINITY;
        for (Building b : by) {
            for (int side = 0; side < 4; side++) {
                boolean across = side < 2;
                int long_ = across ? b.front() : b.deep();
                for (double k = 6; k <= long_ - 6; k += 4) {
                    double u = across ? k : side == 2 ? -WALL : b.front() + WALL;
                    double v = across ? side == 0 ? -WALL : b.deep() + WALL : k;
                    double[] p = b.at(u, v);
                    double[] on = b.at(across ? u : side == 2 ? u - 8 : u + 8, across ? side == 0 ? v - 8 : v + 8 : v);
                    double yaw = Math.atan2(on[1] - p[1], on[0] - p[0]);
                    double score = score(cast, p, b.y(), yaw, streets, side == 0);
                    if (score > most) {
                        double y = floor(cast, p[0], b.y(), p[1]);
                        double[] here = {p[0], y, p[1], yaw};
                        double[] street = nearest(streets, p[0], y, p[1]);
                        if (cast.walks.find(street, here) != null && cast.walks.find(here, street) != null) {
                            most = score;
                            best = here;
                        }
                    }
                }
            }
        }
        return best;
    }

    /** The floor at a spot not far over or under a height; NaN if there is no room for somebody. */
    private static double floor(Cast cast, double x, double y, double z) {
        for (int d = 0; d <= 8; d++) {
            for (int s = 1; s >= -1; s -= 2) {
                double f = cast.walks.exact(x, y + s * d / 4.0, z);
                if (!Double.isNaN(f)) {
                    return f;
                }
            }
        }
        return Double.NaN;
    }

    private static double score(Cast cast, double[] p, double y, double yaw, List<double[]> streets, boolean front) {
        double f = floor(cast, p[0], y, p[1]);
        if (Double.isNaN(f)) {
            return Double.NEGATIVE_INFINITY;
        }
        // Room for whoever comes to stand before them, and beside them for what they have there.
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        for (double[] off : new double[][]{{0.8, 0}, {1.5, 0}, {0, 0.7}, {0, -0.7}, {0.6, 0.6}, {0.6, -0.6}}) {
            double g = cast.walks.exact(p[0] + c * off[0] - s * off[1], f, p[1] + s * off[0] + c * off[1]);
            if (!(Math.abs(g - f) < 0.6)) {
                return Double.NEGATIVE_INFINITY;
            }
        }
        double[] street = nearest(streets, p[0], f, p[1]);
        if (street == null) {
            return Double.NEGATIVE_INFINITY;
        }
        double far = Math.hypot(street[0] - p[0], street[2] - p[1]);
        // Out of the way, not looking at the street, and not before anybody's door.
        double toStreet = Math.cos(Math.atan2(street[2] - p[1], street[0] - p[0]) - yaw);
        double busy = 0;
        for (Person o : cast.people) {
            Timeline.Moment m = new Timeline.Moment();
            for (double t = 3; t < 600; t += 97) {
                o.doings.at(t, m);
                double d = Math.hypot(m.x - p[0], m.z - p[1]);
                if (d < 1.4 && Math.abs(m.y - f) < 2) {
                    return Double.NEGATIVE_INFINITY; // somebody's own place
                }
                busy += d < 7 ? 0.3 : 0;
            }
        }
        return Math.min(FAR, far) - 4 * toStreet - (front ? 8 : 0) - Math.min(8, busy);
    }

    private static double[] nearest(List<double[]> streets, double x, double y, double z) {
        double[] best = null;
        double least = Double.POSITIVE_INFINITY;
        for (double[] p : streets) {
            double d = Math.hypot(p[0] - x, p[2] - z) + Math.abs(p[1] - y) * 2;
            if (d < least) {
                least = d;
                best = p;
            }
        }
        return best;
    }
}
