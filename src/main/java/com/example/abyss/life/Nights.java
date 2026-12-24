package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Cast.Stop;
import com.example.abyss.life.Look.Held;
import com.example.abyss.life.Walks.Route;
import com.example.abyss.world.gen.island.Buildings;
import com.example.abyss.world.gen.island.Lift;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownMap.Flame;
import com.example.abyss.world.gen.island.TownPlan.Kind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * What everybody does when their work is done ({@link Workday}): supper at a table at home, an hour in the tavern or under a street lamp with others, and
 * a bed for the night, or for the day if they work at night. There are fewer beds than people. Two may have one after the other, and who finds none sleeps
 * on straw along a wall. Whoever works at the foot of a lift goes up and down in its cars.
 */
final class Nights {

    /** Most go to bed about now, if their work lets them. */
    private static final double BEDTIME = 21.9;
    private static final double SPEED = 1.55;
    /** Seconds before and after bed that nobody does without, and the share of their own time they sleep at least. */
    private static final double LEAST = 24;
    private static final double SLEEPS = 0.28;

    /** Somewhere to sleep, sit or stand, by one at a time. */
    static final class Place {
        final Building in;
        final double x;
        final double y;
        final double z;
        final double yaw;
        final boolean straw;
        /** Where one stands to lie down on it; null until it was looked for. */
        double[] beside;
        boolean looked;
        /** Whether anybody asked if one can get there, and whether one can. */
        boolean asked;
        boolean open;
        /** From when to when somebody has it, in seconds of the day; over midnight if the first is later. */
        final List<double[]> taken = new ArrayList<>();

        Place(Building in, double x, double y, double z, double yaw, boolean straw) {
            this.in = in;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.straw = straw;
        }

        boolean free(double from, double secs) {
            for (double[] t : taken) {
                double after = mod(from - t[0]);
                if (after < t[1] || after + secs > Clock.DAY) {
                    return false;
                }
            }
            return true;
        }

        void take(double from, double secs) {
            taken.add(new double[]{mod(from), Math.min(Clock.DAY, secs)});
        }
    }

    private final Cast cast;
    private final Random random;
    private final List<Place> beds = new ArrayList<>();
    private final List<Place> seats = new ArrayList<>();
    /** Under street lamps, four to each. */
    private final List<Place> corners = new ArrayList<>();
    private final Timeline.Moment m = new Timeline.Moment();
    private final Map<Lift, Integer> riders = new HashMap<>();

    Nights(Cast cast) {
        this.cast = cast;
        random = new Random(cast.seed * 977 + 5);
    }

    static double mod(double t) {
        double u = t % Clock.DAY;
        return u < 0 ? u + Clock.DAY : u;
    }

    /** Gives everybody of a cast the rest of their day, and finds out when somebody is up in each building. */

    static void give(Cast cast) {
        Nights n = new Nights(cast);
        n.places();
        // Who has far to go in a lift chooses last: they don't mind where.
        for (Person p : cast.people) {
            if (p.doings instanceof Workday w && !w.rests()) {
                n.day(p, w);
            }
        }
        n.up();
    }

    // ------------------------------------------------------------------ places

    private void places() {
        TownMap map = cast.map;
        double[] start = map.start();
        for (TownMap.Bed b : map.beds) {
            // One in the delvers' house is kept for whoever has just come.
            if (start == null || Math.hypot(b.x() - start[0], b.z() - start[2]) > 1.9) {
                boolean free = true; // now and then a shelf hangs too low over one
                for (double a = -0.75; a < 0.8 && free; a += 0.25) {
                    double x = b.x() + Math.cos(b.yaw()) * a;
                    double z = b.z() + Math.sin(b.yaw()) * a;
                    int q = (int) Math.round(b.y() * 4);
                    free = !cast.solid(x, q + 1, z) && !cast.solid(x, q + 2, z);
                }
                if (free) {
                    beds.add(new Place(b.in(), b.x(), b.y(), b.z(), b.yaw(), false));
                }
            }
        }
        for (TownMap.Seat s : map.seats) {
            // The end of the bench in the delvers' house is for whoever gets their helmet there.
            double[] kept = s.in().kind() == Kind.HEADQUARTERS ? s.in().at(Fitter.SEAT, Fitter.ALONG) : null;
            if (kept == null || Math.hypot(s.x() - kept[0], s.z() - kept[1]) > 1.1) {
                seats.add(new Place(s.in(), s.x(), s.y(), s.z(), s.yaw(), false));
            }
        }
        for (Building b : map.buildings) {
            straw(b, switch (b.kind()) {
                case SMALL_HOUSE, FARM, BAKERY -> 2;
                case HOUSE, BOAT_SHED, SMITHY -> 3;
                case LONG_HOUSE, INN, LODGE, HEADQUARTERS, WAREHOUSE, TAVERN -> 4;
                default -> 0;
            });
        }
        for (Flame f : map.flames) {
            if (f.what() != Buildings.Flame.POST || f.way() == null || f.way().way() > 1) {
                continue;
            }
            double turn = random.nextDouble() * 6.28;
            for (int k = 0; k < 4; k++) {
                double a = turn + k * 1.57 + (random.nextDouble() - 0.5) * 0.5;
                double far = 0.75 + random.nextDouble() * 0.25;
                double x = f.x() + Math.cos(a) * far;
                double z = f.z() + Math.sin(a) * far;
                double y = Double.NaN;
                for (double down = 2.5; down < 5 && Double.isNaN(y); down += 0.5) {
                    y = cast.walks.exact(x, f.y() - down, z);
                }
                if (!Double.isNaN(y)) {
                    corners.add(new Place(null, x, y, z, a + Math.PI, false));
                }
            }
        }
        // What somebody sits on at their work isn't free.
        for (Person p : cast.people) {
            if (p.doings instanceof Workday w) {
                for (double u = 5; u < w.secs; u += 20) {
                    w.work.at(w.from + u, m);
                    if (m.doing.sits()) {
                        for (Place s : seats) {
                            if (Math.abs(s.x - m.x) < 0.8 && Math.abs(s.z - m.z) < 0.8 && Math.abs(s.y - m.y) < 1.5) {
                                s.take(w.from + u - 10, 40);
                            }
                        }
                    }
                }
            }
        }
    }

    /** Along the walls inside a building, where nothing is in the way. */
    private void straw(Building b, int most) {
        record Spot(Place at, int walls) {
        }
        List<Spot> spots = new ArrayList<>();
        for (int v = 4; most > 0 && v < b.deep() - 4; v += 2) {
            for (int u = 4; u < b.front() - 4; u += 2) {
                double[] at = b.at(u, v);
                if (v < 14 && Math.abs(u - b.front() / 2.0) < 7 || !roof(at[0], b.y(), at[1]) || !(cast.walks.exact(at[0], b.y(), at[1]) == b.y())) {
                    continue;
                }
                for (int way = 0; way < 2; way++) {
                    double yaw = way == 0 ? b.facing(1, 0) : b.facing(0, 1);
                    int walls = lies(at[0], b.y(), at[1], yaw);
                    if (walls > 0) {
                        // The head goes to where more of a wall is; which end that is doesn't matter much.
                        spots.add(new Spot(new Place(b, at[0], b.y() + 0.07, at[1], random.nextBoolean() ? yaw : yaw + Math.PI, true), walls));
                    }
                }
            }
        }
        spots.sort(Comparator.comparingInt(s -> -s.walls));
        List<Place> chosen = new ArrayList<>();
        for (Spot s : spots) {
            Place p = s.at;
            if (chosen.size() < most && chosen.stream().allMatch(o -> Math.hypot(o.x - p.x, o.z - p.z) > 1.7)
                    && beds.stream().allMatch(o -> o.in != b || Math.hypot(o.x - p.x, o.z - p.z) > 1.9)) {
                chosen.add(p);
            }
        }
        beds.addAll(chosen);
    }

    private boolean roof(double x, double y, double z) {
        for (int q = 9; q < 30; q++) {
            if (cast.solid(x, (int) Math.round(y * 4) + q, z)) {
                return true;
            }
        }
        return false;
    }

    /** Whether somebody could lie there: how much of what is round them is wall; -1 if something is in the way. */
    private int lies(double x, double y, double z, double yaw) {
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        for (double a = -0.95; a < 1; a += 0.38) {
            for (double k = -0.3; k < 0.4; k += 0.3) {
                double px = x + c * a - s * k;
                double pz = z + s * a + c * k;
                if (!(cast.walks.exact(px, y, pz) == y)) {
                    return -1;
                }
            }
        }
        for (Flame f : cast.map.flames) {
            if (Math.abs(f.x() - x) < 1.7 && Math.abs(f.z() - z) < 1.7 && f.y() - y < 1.8 && f.y() > y - 0.5) {
                return -1;
            }
        }
        for (Place t : seats) {
            if (Math.abs(t.x - x) < 1.3 && Math.abs(t.z - z) < 1.3 && Math.abs(t.y - y) < 1) {
                return -1;
            }
        }
        int walls = 0;
        int q = (int) Math.round(y * 4) + 2;
        for (int side = -1; side <= 1; side += 2) {
            for (double a = -0.8; a < 1; a += 0.4) {
                walls += cast.solid(x + c * a - s * 0.62 * side, q, z + s * a + c * 0.62 * side) ? 1 : 0;
            }
            walls += cast.solid(x + c * 1.2 * side, q, z + s * 1.2 * side) ? 2 : 0;
        }
        return walls;
    }

    /** Finds where one stands beside a bed. */
    private double[] beside(Place b) {
        if (!b.looked) {
            b.looked = true;
            double floor = b.y - (b.straw ? 0.07 : 0.75);
            for (double off : new double[]{0, -0.5, 0.5, -1}) {
                for (int side = -1; side <= 1 && b.beside == null; side += 2) {
                    double x = b.x - Math.sin(b.yaw) * 0.9 * side + Math.cos(b.yaw) * off;
                    double z = b.z + Math.cos(b.yaw) * 0.9 * side + Math.sin(b.yaw) * off;
                    double y = cast.walks.exact(x, floor, z);
                    if (Math.abs(y - floor) < 0.3) {
                        long at = cast.walks.stand(x, y, z, 0.6);
                        if (at >= 0 && Math.abs(Walks.place(at)[1] - floor) < 0.3) {
                            b.beside = Walks.place(at);
                        }
                    }
                }
            }
        }
        return b.beside;
    }

    /** Whether one gets from a place to the street and back. Where there is no street near nobody knows. */
    private boolean out(long at) {
        double[] p = Walks.place(at);
        long street = cast.walks.joint(p[0], p[1], p[2]);
        return street < 0 || cast.walks.far(at, street) < 1e9;
    }

    /** Whether one gets there from outside: looked for once. */
    private boolean open(Place p, double x, double y, double z) {
        if (!p.asked) {
            p.asked = true;
            long at = cast.walks.stand(x, y, z, p.in == null ? 0.8 : 2.2);
            p.open = at >= 0 && out(at);
        }
        return p.open;
    }

    // ------------------------------------------------------------------ who sleeps where

    private void day(Person p, Workday w) {
        w.work.at(w.from + w.secs - 0.02, m);
        double[] end = {m.x, m.y, m.z, m.yaw};
        Held after = m.held;
        w.work.at(w.from, m);
        double[] start = {m.x, m.y, m.z, m.yaw};
        Held before = m.held;
        for (Lift l : cast.map.lifts) {
            if (Math.abs(end[1] - l.footY) < 30 && Math.hypot(end[0] - l.footX, end[2] - l.footZ) < 120) {
                // Delvers stay below, and whoever has too far to go once they are up.
                if (p.look.rank < 0 && below(p, w, l, end, start)) {
                    return;
                }
                Timeline camps = home(p, end, after, start, before, w.from + w.secs, w.free(), camp(start));
                if (camps == null) {
                    cast.homeless.add(p.id + " at the foot of lift " + l.number + ": " + why);
                } else {
                    w.rest(new Person.Doings[]{camps::at}, new double[]{w.free()});
                }
                return;
            }
        }
        // Whoever works up on something, or down in a pit, climbs off it first.
        double[] off = foot(end);
        double[] on = foot(start);
        double down = off == end ? 0 : climbs(end, off);
        double back = on == start ? 0 : climbs(start, on);
        Timeline line = off == null || on == null ? null : home(p, off, after, on, before, w.from + w.secs + down, w.free() - down - back);
        if (line == null) {
            cast.homeless.add(p.id + ": " + why);
            return;
        }
        if (down + back == 0) {
            w.rest(new Person.Doings[]{line::at}, new double[]{w.free()});
        } else {
            w.rest(new Person.Doings[]{climb(end, off, down), line::at, climb(on, start, back)}, new double[]{Math.max(1e-3, down), w.free() - down - back, Math.max(1e-3, back)});
        }
    }

    private static double climbs(double[] a, double[] b) {
        return Math.hypot(apart(a, b), a[1] - b[1]) / 0.9 + 0.5;
    }

    /** Hand over hand from one place to another, up or down. */
    private static Person.Doings climb(double[] a, double[] b, double secs) {
        return (u, out) -> {
            double k = secs == 0 ? 1 : Math.clamp(u / secs, 0, 1);
            // First over the edge, then down; or up first, and then onto it.
            double over = a[1] > b[1] ? Math.min(1, k * 3) : Math.max(0, k * 3 - 2);
            double rise = a[1] > b[1] ? Math.max(0, k * 1.5 - 0.5) : Math.min(1, k * 1.5);
            out.x = a[0] + (b[0] - a[0]) * over;
            out.y = a[1] + (b[1] - a[1]) * rise;
            out.z = a[2] + (b[2] - a[2]) * over;
            out.yaw = a[1] > b[1] ? Math.atan2(a[2] - b[2], a[0] - b[0]) : Math.atan2(b[2] - a[2], b[0] - a[0]);
            out.doing = Doing.WALK;
            out.held = null;
            out.since = (float) u;
            out.speed = 0.6f;
            out.step = (float) (u * 4 % (2 * Math.PI));
            out.pace = 0.6f;
            out.into = 1;
        };
    }

    /** Where one gets to the street from: the place itself, or the ground nearest to it. */
    private double[] foot(double[] at) {
        long stands = cast.walks.stand(at[0], at[1], at[2], 2.2);
        if (stands >= 0 && out(stands)) {
            return at;
        }
        for (double far = 1; far < 5; far++) {
            for (double up = 0; up > -5; up -= 0.75) {
                for (int k = 0; k < 8; k++) {
                    double x = at[0] + Math.cos(k * 0.785) * far;
                    double z = at[2] + Math.sin(k * 0.785) * far;
                    for (double y : new double[]{at[1] + up, at[1] - up}) {
                        double floor = cast.walks.exact(x, y, z);
                        long key = Double.isNaN(floor) ? -1 : cast.walks.stand(x, floor, z, 0.6);
                        if (key >= 0 && tried.add(key) && out(key)) {
                            double[] p = Walks.place(key);
                            tried.remove(key);
                            return new double[]{p[0], p[1], p[2], at[3]};
                        }
                    }
                }
            }
        }
        return null;
    }

    /** Places found to be cut off. */
    private final Set<Long> tried = new HashSet<>();

    private boolean suits(Person p, Place b) {
        Kind k = b.in == null ? null : b.in.kind();
        if (p.look.rank >= 0) {
            return k == Kind.HEADQUARTERS || k == Kind.LODGE || k == Kind.INN || k == Kind.TENT || k == Kind.TAVERN || k == Kind.LONG_HOUSE;
        }
        if (p.guard() >= 1) {
            return k == Kind.HEADQUARTERS || k == Kind.HOUSE || k == Kind.LONG_HOUSE;
        }
        if (p.isChild()) {
            return k == Kind.HOUSE || k == Kind.SMALL_HOUSE || k == Kind.FARM;
        }
        return k == Kind.HOUSE || k == Kind.SMALL_HOUSE || k == Kind.LONG_HOUSE;
    }

    /**
     * From one place to another by way of supper and a bed.
     *
     * @param at   the time that begins, and {@code free} how long there is
     * @param held what they have in their hands as they leave their work, and {@code then} what as they come back to it
     */
    private Timeline home(Person p, double[] from, Held held, double[] to, Held then, double at, double free) {
        Timeline line = home(p, from, held, to, then, at, free, beds);
        return line != null ? line : home(p, from, held, to, then, at, free, camp(to));
    }

    /** Where one can roll out a blanket near a place, for whoever has too far to go to a bed. */
    List<Place> camp(double[] by) {
        // Those somebody has don't count, or there would be none for whoever comes after the first ten.
        List<Place> out = new ArrayList<>(camps.stream().filter(c -> c.taken.isEmpty() && Math.hypot(c.x - by[0], c.z - by[2]) < 40 && Math.abs(c.y - by[1]) < 6).toList());
        for (int k = 0; k < 700 && out.size() < 10; k++) {
            double a = random.nextDouble() * 6.28;
            double far = 4 + 18 * random.nextDouble() + k * 0.05;
            double x = by[0] + Math.cos(a) * far;
            double z = by[2] + Math.sin(a) * far;
            double y = cast.walks.ground(x, by[1] + 1, z);
            y = Double.isNaN(y) ? cast.walks.ground(x, by[1] - 1, z) : y;
            double yaw = random.nextDouble() * 6.28;
            if (!Double.isNaN(y) && lies(x, y, z, yaw) >= 0 && camps.stream().allMatch(c -> Math.hypot(c.x - x, c.z - z) > 1.9)) {
                Place p = new Place(null, x, y + 0.07, z, yaw, true);
                camps.add(p);
                out.add(p);
            }
        }
        return out;
    }

    private final List<Place> camps = new ArrayList<>();

    private Timeline home(Person p, double[] from, Held held, double[] to, Held then, double at, double free, List<Place> beds) {
        double sleeps = Math.min(free * 0.62, (p.isChild() ? 950 : 690) + random.nextInt(70));
        double hour = mod(at) / Clock.HOUR;
        // As near to bedtime as their work lets them; whoever has been up all night goes soon, whoever has to be up before the others early.
        double least = Math.min(free * 0.2, 45 + random.nextInt(70));
        double most = free - sleeps - 50;
        double bed = Clock.between(hour, (p.isChild() ? 19.6 : BEDTIME) + (random.nextDouble() - 0.5) * 2.2);
        double lies = bed >= least && bed <= most ? bed : hour > 21 || hour < 13 ? least : Math.max(least, most);
        List<Place> near = new ArrayList<>(beds);
        near.removeIf(b -> !b.free(at + lies - 20, sleeps + 40));
        Map<Place, Double> cost = new HashMap<>();
        for (Place b : near) {
            boolean own = b.in != null && b.in.kind() != Kind.TENT && Math.hypot(b.x - to[0], b.z - to[2]) < 9;
            cost.put(b, Math.hypot(b.x - to[0], b.z - to[2]) + Math.hypot(b.x - from[0], b.z - from[2]) + (b.straw ? 45 : 0) + (own ? -40 : suits(p, b) ? 0 : 60) + random.nextDouble() * 50);
        }
        near.sort(Comparator.comparingDouble(cost::get));
        int tries = 0;
        long comes = cast.walks.stand(from[0], from[1], from[2], 2.2);
        long goes = cast.walks.stand(to[0], to[1], to[2], 2.2);
        if (comes < 0 || goes < 0) {
            why = "nowhere to stand";
            return null;
        }
        int shut = 0;
        for (Place b : near) {
            double[] beside = beside(b);
            if (beside == null || !open(b, beside[0], beside[1], beside[2])) {
                shut++;
                continue;
            }
            if (++tries > 12) {
                break;
            }
            long bedside = cast.walks.stand(beside[0], beside[1], beside[2], 0.6);
            double walks = (cast.walks.far(comes, bedside) + cast.walks.far(bedside, goes)) / (SPEED * Math.min(1, 0.6 + 0.4 * p.look.tall));
            if (walks > free * (1 - SLEEPS) - 2 * LEAST) {
                continue;
            }
            for (int plain = walks > free * 0.35 ? 1 : 0; plain < 3; plain++) {
                List<Place> used = new ArrayList<>();
                Timeline line = line(p, from, held, to, then, at, free, sleeps, lies, b, plain, used);
                if (line == null) {
                    used.forEach(s -> s.taken.removeLast()); // they won't be there
                } else {
                    p.straw = b.straw;
                    return line;
                }
            }
        }
        why = near.size() + " free, " + shut + " shut, " + tries + " tried, evening " + (int) lies + " of " + (int) free + " sleeps " + (int) sleeps + " " + why;
        return null;
    }

    private String why = "";

    private Stop exact(double[] p, Held held) {
        return new Stop(p[0], p[1], p[2], p[3], Doing.STAND, held, held, Cast.EXACT, held);
    }

    private Timeline line(Person p, double[] from, Held held, double[] to, Held then, double at, double free, double sleeps, double lies, Place bed, int plain, List<Place> used) {
        List<Stop> evening = leisure(p, bed, at, lies, plain, used);
        List<Stop> morning = leisure(p, bed, at + lies + sleeps, free - lies - sleeps, plain, used);
        Timeline line = null;
        double a = 1;
        double b = 1;
        for (int k = 0; k < 2; k++) {
            List<Stop> stops = new ArrayList<>();
            stops.add(exact(from, held));
            for (Stop s : evening) {
                stops.add(lasting(s, s.secs() * a));
            }
            double[] side = beside(bed);
            stops.add(new Stop(side[0], side[1], side[2], Math.atan2(bed.z - side[2], bed.x - side[0]), Doing.STAND, null, null, 1.2, null));
            stops.add(new Stop(bed.x, bed.y, bed.z, bed.yaw + Math.PI, Doing.SLEEP, null, null, sleeps, null));
            for (Stop s : morning) {
                stops.add(lasting(s, s.secs() * b));
            }
            Stop last = stops.removeLast();
            stops.add(last.then(then));
            stops.add(exact(to, then));
            line = cast.line(p.role, SPEED * Math.min(1, 0.6 + 0.4 * p.look.tall), stops, false);
            if (line == null) {
                why = "no way";
                return null;
            }
            double[] nap = line.first(Doing.SLEEP);
            double early = evening.stream().mapToDouble(Stop::secs).sum();
            double late = morning.stream().mapToDouble(Stop::secs).sum();
            double walkA = nap[0] - early * a;
            double walkB = line.length - nap[0] - sleeps - late * b;
            if (k == 0) {
                // Whoever has far to walk sleeps less.
                double few = LEAST * (plain == 0 ? 2 : plain == 1 ? 1.5 : 1);
                double left = free - walkA - walkB - 2 * few;
                if (left < Math.min(sleeps, free * (plain == 0 ? 0.45 : SLEEPS))) {
                    why = "walks " + (int) walkA + " and " + (int) walkB;
                    return null;
                }
                sleeps = Math.min(sleeps, left);
                lies = Math.max(walkA + few, Math.min(lies, free - walkB - few - sleeps));
                if (!bed.free(at + lies - 10, sleeps + 20)) {
                    return null;
                }
                a = (lies - walkA) / early;
                b = (free - lies - sleeps - walkB) / late;
            }
        }
        bed.take(at + lies - 10, sleeps + 20);
        return line;
    }

    private static Stop lasting(Stop s, double secs) {
        return new Stop(s.x(), s.y(), s.z(), s.yaw(), s.doing(), s.held(), s.later(), secs, s.carry());
    }

    /**
     * What somebody does with some time of their own: a few things one after another, none for very long.
     *
     * @param plain 0 for whatever they like, 1 if they have little time to walk about, 2 for only being at home
     */
    private List<Stop> leisure(Person p, Place bed, double at, double secs, int plain, List<Place> used) {
        List<Stop> out = new ArrayList<>();
        int n = plain > 0 ? 1 : (int) Math.clamp(Math.round(secs / 150), 1, 5);
        double each = secs / n;
        Place last = null;
        for (int k = 0; k < n; k++) {
            double begins = at + k * each;
            double hour = mod(begins + each / 2) / Clock.HOUR;
            double dice = random.nextDouble();
            boolean night = Clock.within(hour, 23.5, 5);
            Place s = null;
            if (plain < 2 && !(night && plain == 0 && dice > 0.5)) {
                // First something to eat, at home if there is a table; then where the others are.
                if (k > 0 || dice > 0.6) {
                    s = dice < 0.55 && !p.isChild() ? near(seats, bed, begins, each, 130, last, b -> b.in.kind() == Kind.TAVERN || b.in.kind() == Kind.INN)
                            : night ? null : near(corners, bed, begins, each, 110, last, b -> true);
                }
                s = s != null ? s : near(seats, bed, begins, each, 40, last, b -> b.in == bed.in);
                // Not in plate armour: they stand.
                s = p.guard() >= 0 && s != null && s.in != null ? null : s;
                s = s != null ? s : dice < 0.8 || night ? null : near(corners, bed, begins, each, 90, last, b -> true);
            }
            last = s;
            if (s == null) {
                out.add(about(p, bed, each));
                continue;
            }
            s.take(begins, each);
            used.add(s);
            if (s.in == null) {
                out.add(new Stop(s.x, s.y, s.z, s.yaw, random.nextInt(3) == 0 ? Doing.TALK : Doing.LISTEN, null, null, each, null));
            } else {
                // Not through a helmet.
                boolean eats = p.look.outfit == null && (k == 0 || random.nextInt(3) == 0);
                out.add(new Stop(s.x, s.y, s.z, s.yaw, eats ? Doing.SIT_EAT : Doing.SIT, eats ? Held.MUG : null, eats ? Held.MUG : null, each, null));
            }
        }
        return out;
    }

    /** By their bed or their door, at nothing much. */
    private Stop about(Person p, Place bed, double secs) {
        double[] s = beside(bed);
        if (bed.in != null && random.nextInt(3) > 0) {
            double[] door = bed.in.at(bed.in.front() / 2.0 + (random.nextBoolean() ? 6 : -6), -4);
            double y = cast.walks.exact(door[0], bed.in.y(), door[1]);
            if (!Double.isNaN(y) && y == bed.in.y()) {
                return cast.anywhere(new Stop(door[0], y, door[1], bed.in.facing(0, -1), Doing.LEAN, null, null, secs, null));
            }
        }
        return new Stop(s[0], s[1], s[2], bed.yaw + Math.PI, Doing.STAND, null, null, secs, null);
    }

    private Place near(List<Place> of, Place bed, double at, double secs, double within, Place not, java.util.function.Predicate<Place> which) {
        while (true) {
            Place best = null;
            double least = within;
            for (Place s : of) {
                double d = Math.hypot(s.x - bed.x, s.z - bed.z) + random.nextDouble() * within * 0.35;
                if (s != not && d < least && (!s.asked || s.open) && which.test(s) && s.free(at, secs)) {
                    least = d;
                    best = s;
                }
            }
            if (best == null || open(best, best.x, best.y, best.z)) {
                return best;
            }
        }
    }

    // ------------------------------------------------------------------ those who work below

    /** Where one stands in a car, from its middle: along the way down, and towards the line's middle. The load has the other side. */
    private static final double[][] IN_CAR = {{0, 1.05}, {1.45, 0.9}, {0.05, 0.2}, {-1.45, 0.95}, {1.4, 0.1}, {-1.4, 0.15}};

    /** A spot in a car, at one end or the other. */
    private double[] inCar(Lift l, int car, boolean foot, int who) {
        double[] k = IN_CAR[who % IN_CAR.length];
        double s = (foot ? l.length - Lift.DOCK : Lift.DOCK) + k[0];
        double side = Lift.side(car) - Math.signum(Lift.side(car)) * k[1];
        return new double[]{l.x(s, side), foot ? l.footY : l.topY, l.z(s, side)};
    }

    /** Where one waits for it on the platform. */
    private double[] atEdge(Lift l, int car, boolean foot, int who) {
        // One behind the other, and beside.
        double ahead = 2.1 - who / 2 % 3 * 0.75;
        double s = foot ? l.length - ahead : ahead;
        double side = Lift.side(car) * (who % 2 == 0 ? 0.85 : 0.55);
        double[] out = {l.x(s, side), foot ? l.footY : l.topY, l.z(s, side), 0};
        double[] in = inCar(l, car, foot, 0);
        out[3] = Math.atan2(in[2] - out[2], in[0] - out[0]);
        return out;
    }

    /** When a car next leaves, at the soonest at a time. */
    private static double leaves(Lift l, double after) {
        double half = l.cycle() / 2;
        double into = l.at(after) % half;
        return after + (l.pause() - into + half) % half;
    }

    private static int carAt(Lift l, boolean foot, double t) {
        boolean firstDown = l.gone(l.at(t)) > 0.5;
        return firstDown == foot ? 0 : 1;
    }

    private static Route straight(double[] a, double[] b) {
        return new Route(new float[]{(float) a[0], (float) b[0]}, new float[]{(float) a[1], (float) b[1]}, new float[]{(float) a[2], (float) b[2]});
    }

    private static double apart(double[] a, double[] b) {
        return Math.hypot(a[0] - b[0], a[2] - b[2]);
    }

    /** Steps into a car as it comes in, and stands there until it goes: from {@code from} to {@code leaves}. */
    private Timeline boards(Lift l, boolean foot, int car, int who, double from, double leaves) {
        double[] edge = atEdge(l, car, foot, who);
        double[] in = inCar(l, car, foot, who);
        double walk = apart(edge, in) / 1.5;
        double comes = leaves - l.pause() + 1 + who * 0.8;
        double waits = Math.max(0.3, Math.min(comes, leaves - walk - 1) - from);
        return Timeline.builder().stay(edge[0], edge[1], edge[2], edge[3], Doing.STAND, null, waits).walk(straight(edge, in), 1.5f, null)
                .stay(in[0], in[1], in[2], edge[3], Doing.STAND, null, leaves - from - waits - walk).build().once();
    }

    private Person.Doings rides(Lift l, int car, int who, double leaves, double yaw) {
        double[] k = IN_CAR[who % IN_CAR.length];
        double side = Lift.side(car) - Math.signum(Lift.side(car)) * k[1];
        Doing doing = who % 3 == 0 ? Doing.LOOK_OUT : who % 3 == 1 ? Doing.TALK : Doing.LISTEN;
        return (u, out) -> {
            double s = l.along(car, leaves + u);
            out.x = l.x(s + k[0], side);
            out.z = l.z(s + k[0], side);
            out.y = l.rope(s) - Lift.HANG;
            out.yaw = yaw + 0.5 * Math.sin(u * 0.07 + who);
            out.doing = doing;
            out.held = null;
            out.since = (float) (u + who * 3.1);
            out.step = 0;
            out.pace = 0;
            out.into = 1;
        };
    }

    private boolean below(Person p, Workday w, Lift l, double[] end, double[] start) {
        int who = riders.merge(l, 1, Integer::sum) - 1;
        double e = w.from + w.secs;
        double trip = l.trip();
        // Up: from their post to the car that leaves first once they can be in it.
        double leaves = leaves(l, e + 8);
        int car = 0;
        Timeline out = null;
        for (int k = 0; k < 6 && out == null; k++) {
            car = carAt(l, true, leaves - 0.5);
            double[] edge = atEdge(l, car, true, who);
            out = cast.line(p.role, 1.6, List.of(exact(end, null), new Stop(edge[0], edge[1], edge[2], edge[3], Doing.STAND, null, null, 0.4, null)), false);
            if (out == null) {
                return false;
            }
            if (e + out.length > leaves - 5) {
                out = null;
                leaves += l.cycle() / 2;
            }
        }
        if (out == null) {
            return false;
        }
        Timeline in = boards(l, true, car, who, e + out.length, leaves);
        double yaw = Math.atan2(l.dirZ, l.dirX);
        double top = leaves + trip;
        double[] edge = atEdge(l, car, false, who);
        double[] stood = inCar(l, car, false, who);
        Timeline off = Timeline.builder().walk(straight(stood, edge), 1.5f, null).build().once();

        // Down again, in good time: the last car that has them at their post when they are due.
        double due = w.from + w.every;
        Timeline back = null;
        double again = leaves(l, due - trip - 20);
        int then = 0;
        for (int k = 0; k < 8 && back == null; k++) {
            then = carAt(l, false, again - 0.5);
            double[] foot = atEdge(l, then, true, who);
            back = cast.line(p.role, 1.5, List.of(new Stop(foot[0], foot[1], foot[2], foot[3] + Math.PI, Doing.LISTEN, null, null, 2, null), exact(start, null)), false);
            if (back == null) {
                return false;
            }
            double walk = apart(inCar(l, then, true, who), foot) / 1.5;
            if (again + trip + walk + back.length > due) {
                back = null;
                again -= l.cycle() / 2;
            } else {
                // They wait their turn at the edge.
                double[] f = foot;
                double left = due - again - trip - walk - back.length;
                back = cast.line(p.role, 1.5, List.of(new Stop(f[0], f[1], f[2], f[3] + Math.PI, who % 2 == 0 ? Doing.TALK : Doing.LISTEN, null, null, 2 + left, null), exact(start, null)), false);
            }
        }
        if (back == null) {
            return false;
        }
        double[] from = atEdge(l, then, false, who);
        double[] foot = atEdge(l, then, true, who);
        double begins = again - l.pause() - 3;
        double at = top + off.length;
        if (begins - at < 300) {
            return false;
        }
        Timeline home = home(p, new double[]{edge[0], edge[1], edge[2], edge[3] + Math.PI}, null, from, null, at, begins - at);
        if (home == null) {
            return false;
        }
        Timeline board = boards(l, false, then, who, begins, again);
        Timeline down = Timeline.builder().walk(straight(inCar(l, then, true, who), foot), 1.5f, null).build().once();
        w.rest(new Person.Doings[]{out::at, in::at, rides(l, car, who, leaves, yaw + Math.PI), off::at, home::at, board::at, rides(l, then, who, again, yaw), down::at, back::at},
                new double[]{out.length, in.length, trip, off.length, begins - at, board.length, trip, down.length, back.length});
        return true;
    }

    // ------------------------------------------------------------------ whose light is on

    /** Finds out when somebody is about in each building and awake: from what they do, all through the day. */
    private void up() {
        int steps = (int) (Clock.DAY / 20);
        Map<Building, boolean[]> awake = new HashMap<>();
        Map<Long, List<Building>> grid = new HashMap<>();
        for (Building b : cast.map.buildings) {
            if (b.kind().open) {
                continue;
            }
            for (int x = b.x() >> 4; x <= b.x() + b.width() >> 4; x++) {
                for (int z = b.z() >> 4; z <= b.z() + b.depth() >> 4; z++) {
                    grid.computeIfAbsent((long) x << 32 | z & 0xFFFFFFFFL, k -> new ArrayList<>()).add(b);
                }
            }
        }
        Set<Building> anybody = new HashSet<>();
        for (Person p : cast.people) {
            double days = p.doings instanceof Workday w ? w.every : Clock.DAY;
            for (double t = 10; t < days; t += 20) {
                p.doings.at(t, m);
                for (Building b : grid.getOrDefault((long) ((int) Math.floor(m.x) >> 4) << 32 | (int) Math.floor(m.z) >> 4 & 0xFFFFFFFFL, List.of())) {
                    if (m.x > b.x() - 0.5 && m.x < b.x() + b.width() + 0.5 && m.z > b.z() - 0.5 && m.z < b.z() + b.depth() + 0.5 && Math.abs(m.y - b.y()) < 9) {
                        anybody.add(b);
                        if (m.doing != Doing.SLEEP && m.doing != Doing.WALK) {
                            awake.computeIfAbsent(b, k -> new boolean[steps])[(int) (t % Clock.DAY / 20)] = true;
                        }
                    }
                }
            }
        }
        for (Building b : cast.map.buildings) {
            if (b.kind().open) {
                continue;
            }
            List<TownLamps.Up> spans = new ArrayList<>();
            boolean[] on = awake.getOrDefault(b, new boolean[steps]);
            // Nobody puts a lamp out for a few minutes.
            boolean[] full = new boolean[steps];
            for (int i = 0; i < steps; i++) {
                boolean before = false;
                boolean after = false;
                for (int k = 0; k <= 2; k++) {
                    before |= on[Math.floorMod(i - k, steps)];
                    after |= on[(i + k) % steps];
                }
                full[i] = before && after;
            }
            int first = 0;
            while (first < steps && full[first]) {
                first++;
            }
            if (first == steps) {
                spans.add(new TownLamps.Up(0, 24));
            } else {
                int since = -1;
                for (int i = 0; i <= steps; i++) {
                    boolean now = i < steps && full[(first + i) % steps];
                    if (now && since < 0) {
                        since = i;
                    } else if (!now && since >= 0) {
                        spans.add(new TownLamps.Up((first + since) % steps * 0.2, (first + i) % steps * 0.2));
                        since = -1;
                    }
                }
            }
            cast.up.put(b, spans);
        }
    }
}
