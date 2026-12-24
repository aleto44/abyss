package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Cast.Stop;
import com.example.abyss.life.Look.Held;
import com.example.abyss.world.gen.island.Buildings;
import com.example.abyss.world.gen.island.TownMap.Flame;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Those who go from post to post at dusk with a flame on a pole, and once more at first light to put them all out. What is between lies the night, which
 * they spend near one of their lamps.
 */
final class Lamplighters {

    /** When they set out, when they begin to put the lamps out, and how many posts one has. */
    private static final double DUSK = 18.9;
    private static final double DAWN = 4.5;
    private static final int EACH = 15;
    /** Seconds one may walk from a post to the next, and until the last of them burns: beyond that somebody else sees to the rest. */
    private static final double APART = 45;
    private static final double DONE = 215;
    private static final double SPEED = 1.95;

    private Lamplighters() {
    }

    static void gather(Cast cast) {
        for (int way = 0; way < 2; way++) {
            int which = way;
            List<Flame> left = new ArrayList<>(cast.map.flames.stream().filter(f -> f.what() == Buildings.Flame.POST && f.way() != null && f.way().way() == which)
                    .sorted(Comparator.comparingDouble((Flame f) -> f.way().number() * 1e4 + f.way().along())).toList());
            while (!left.isEmpty()) {
                List<Flame> round = new ArrayList<>();
                Flame at = left.removeFirst();
                round.add(at);
                while (round.size() < EACH && !left.isEmpty()) {
                    Flame a = at;
                    Flame next = left.stream().min(Comparator.comparingDouble(f -> Math.hypot(f.x() - a.x(), f.z() - a.z()) + Math.abs(f.y() - a.y()) * 3)).orElseThrow();
                    if (Math.hypot(next.x() - at.x(), next.z() - at.z()) > 110) {
                        break;
                    }
                    left.remove(next);
                    round.add(at = next);
                }
                if (round.size() > 2) {
                    light(cast, round);
                }
            }
        }
    }

    /** Which post somebody is at. */
    private static Flame nearest(List<Flame> round, double[] at) {
        return round.stream().min(Comparator.comparingDouble(o -> Math.hypot(o.x() - at[1], o.z() - at[2]))).orElseThrow();
    }

    private static void light(Cast cast, List<Flame> round) {
        List<Stop> stops = new ArrayList<>();
        for (Flame f : round) {
            double ground = f.y() - 3.2;
            long at = cast.walks.stand(f.x(), ground, f.z(), 1.6);
            for (int k = 1; k < 5 && at < 0; k++) {
                at = cast.walks.stand(f.x(), ground + (k % 2 == 0 ? -1 : 1) * (k + 1) / 2 * 0.75, f.z(), 1.6);
            }
            if (at >= 0) {
                double[] p = Walks.place(at);
                stops.add(cast.anywhere(new Stop(p[0], p[1], p[2], Math.atan2(f.z() - p[2], f.x() - p[0]), Doing.LIGHT, Held.TAPER, Held.TAPER, 1.7, Held.TAPER)));
            }
        }
        if (stops.size() < 2) {
            return;
        }
        Timeline once = cast.line("lamplighter", SPEED, stops);
        if (once == null) {
            return;
        }
        double was = 0;
        for (double[] t : once.all(Doing.LIGHT)) {
            if (t[0] > DONE || was > 0 && t[0] - was > APART) {
                double end = was;
                Flame last = nearest(round, once.all(Doing.LIGHT).stream().filter(o -> o[0] == end).findFirst().orElse(t));
                int cut = round.indexOf(last) + 1;
                if (was > 0 && cut < round.size()) {
                    light(cast, round.subList(0, cut));
                    light(cast, round.subList(cut, round.size()));
                    return;
                }
            }
            was = t[0];
        }
        double between = Clock.between(DUSK, DAWN);
        List<Stop> night = new ArrayList<>(stops);
        Stop rest = stops.getFirst();
        // Back where they began, under the first of them.
        double waits = Math.max(20, between - once.length);
        night.add(new Stop(rest.x() + 1e-3, rest.y(), rest.z(), rest.yaw() + 2.4, Doing.LEAN, Held.TAPER, Held.TAPER, waits * 0.5, Held.TAPER));
        night.add(cast.anywhere(new Stop(stops.get(stops.size() / 2).x() + 1e-3, stops.get(stops.size() / 2).y(), stops.get(stops.size() / 2).z(), rest.yaw(), Doing.LOOK_OUT, Held.TAPER, Held.TAPER, waits * 0.2, Held.TAPER)));
        night.add(new Stop(rest.x() + 2e-3, rest.y(), rest.z(), rest.yaw() + 2.4, Doing.LEAN, Held.TAPER, Held.TAPER, waits * 0.15, Held.TAPER));
        night.addAll(stops);
        Timeline line = cast.line("lamplighter", SPEED, night);
        if (line == null) {
            return;
        }
        double begin = DUSK * Clock.HOUR;
        for (double[] t : line.all(Doing.LIGHT)) {
            Flame f = nearest(round, t);
            double hour = (begin + t[0] + 0.9) / Clock.HOUR % 24;
            double[] both = cast.rounds.computeIfAbsent(f, k -> new double[]{Double.NaN, Double.NaN});
            both[Clock.within(hour, 12, 0) ? 0 : 1] = hour;
        }
        cast.haul("lamplighter", Looks.lamplighter(cast.others.nextInt() & 0xFFFFFF), line, begin, true);
    }
}
