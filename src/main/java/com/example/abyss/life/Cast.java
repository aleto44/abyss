package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Look.Held;
import com.example.abyss.life.Walks.Route;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Finds the people of a town their days: a round of {@link Stop}s for each, with the ways between them found on foot
 * ({@link Walks}). A stop nobody can get to is left out, and so is someone with none left.
 */
final class Cast {

    /**
     * Something to do somewhere.
     *
     * @param x     where, in blocks; they walk to the nearest spot they can stand on and step onto this from there
     * @param yaw   which way they look, or NaN to go on looking as they came
     * @param later what they have in their hands from half way on, if they pick up or put down
     * @param carry what they have on the way to the next
     */
    record Stop(double x, double y, double z, double yaw, Doing doing, Held held, Held later, double secs, Held carry) {

        Stop then(Held load) {
            return new Stop(x, y, z, yaw, doing, held, later, secs, load);
        }
    }

    final TownMap map;
    final Walks walks;
    final Random random;
    /** For whoever came to the town since: so that everybody else stays who they were. */
    final Random others;
    final Clock clock;
    final long seed;
    final List<Person> people = new ArrayList<>();
    /** Goats that are tied up somewhere to be milked: x, y, z and which way they stand. */
    final List<double[]> tied = new ArrayList<>();
    /** Ways looked for and not found, for tests. */
    final List<String> lost = new ArrayList<>();
    /** Where somebody would only look about: it is no matter if there is no way there. */
    private final Set<Double> anywhere = new HashSet<>();
    private final Map<Long, Map<Long, Route>> known = new HashMap<>();

    Cast(TownMap map, Walks walks, long seed, Clock clock) {
        this.map = map;
        this.clock = clock;
        others = new Random(seed * 131 + 3);
        this.walks = walks;
        this.seed = seed;
        random = new Random(seed * 31 + 7);
    }

    int dice() {
        return random.nextInt() & 0xFFFFFF;
    }

    double about(double secs) {
        return secs * (0.75 + 0.5 * random.nextDouble());
    }

    /** A stop that may as well be left out. */
    Stop anywhere(Stop s) {
        anywhere.add(s.x);
        return s;
    }

    /** Where a ship is unloaded, if there is a place for one; where the building site has its boards; what the hall has of finds, and what of them is packed. */
    Trade.Berth berth;
    Stores.Pile boardsFor;
    Stores.Pile finds;
    Stores.Pile packed;

    /** When somebody is up in each building: its lamps go by that. */
    final Map<Building, List<TownLamps.Up>> up = new HashMap<>();
    /** When whoever goes round with the pole lights each lantern in the streets, and when they put it out: hours. */
    final Map<TownMap.Flame, double[]> rounds = new HashMap<>();
    /** Who has no bed they could get to, for tests: they work on. */
    final List<String> homeless = new ArrayList<>();

    // ------------------------------------------------------------------ people

    /** All that anybody picks up or puts down in an hour. */
    private final List<Stock.Hand> hands = new ArrayList<>();
    /** The same by who does it, for when one of them can't: {@link Piles}. */
    final List<Piles.Act> acts = new ArrayList<>();
    /** Seconds nobody does without between one stretch of work and the next: home, a bed, and back. */
    static final double OWN = 640;
    /** When those who are added from now on begin their work, and for how long, in seconds. */
    private double from = Clock.MORNING;
    private double secs = Clock.SHIFT;

    /** Those who are added from now on work from one hour to another. */
    void hours(double from, double to) {
        this.from = from * Clock.HOUR;
        secs = Clock.between(from, to);
    }

    /** They work as most do. */
    void hours() {
        hours(6, 18);
    }

    /**
     * Counts what somebody does with their hands, for the piles they do it at: their line starts over at {@code start}, and again
     * after its length, as long as they work. Whoever is added next is the one who does it.
     */
    private void hands(Timeline line, double start, Workday day) {
        int times = (int) Math.max(1, Math.round(day.secs / line.length));
        for (Stock.Hand h : line.hands()) {
            double first = (start + h.time() - day.from) % line.length;
            first = day.from + (first < 0 ? first + line.length : first);
            for (int k = 0; k < times; k++) {
                double t = first + k * line.length;
                acts.add(new Piles.Act(people.size(), t, day.every, h));
                // One of a few who do the same, each a day after the last: this is what each does of it.
                double in = t % day.every;
                if (in < Clock.DAY) {
                    hands.add(new Stock.Hand(in, h.x(), h.y(), h.z(), h.from(), h.to()));
                }
            }
        }
    }

    /** The same for whoever was added last, once a day. */
    void hand(Stock.Hand h) {
        hands.add(h);
        acts.add(new Piles.Act(people.size() - 1, h.time(), Clock.DAY, h));
    }

    /** Once everybody has their day: how much lies in each pile at what time. */
    void settle(List<Mover> movers) {
        for (Mover m : movers) {
            if (m instanceof Stock s) {
                s.settle(hands);
                for (Piles.Act a : acts) {
                    if (s.change(a.hand()) != 0) {
                        a.at().add(s);
                    }
                }
            }
        }
    }

    /** As long as somebody stands where their work begins or ends, which may be on something that isn't always there. */
    static final double EXACT = 0.75;

    /** Whether one can walk from one stop to another. */
    boolean reaches(Stop from, Stop to) {
        long a = walks.stand(from.x, from.y, from.z, 2.2);
        long b = walks.stand(to.x, to.y, to.z, 2.2);
        return a >= 0 && b >= 0 && route(a, b) != null;
    }

    private void add(String role, Look look, Person.Doings doings, boolean waits) {
        Figure f = look.finish(true); // some four hundred of them, one after the other
        Person p = new Person(role, look, f, f.colours(), doings, waits);
        p.id = role + " " + people.stream().filter(o -> o.role.equals(role)).count();
        p.moves();
        people.add(p);
    }

    /** Someone whose work goes by a machine's time, day and night: they live where it is. */
    void minding(String role, Look look, Person.Doings doings) {
        add(role, look, doings, false);
    }

    /** Someone who works a machine that stands still at night: by its own time ({@link Clock#byDay}). */
    void byDay(String role, Look look, Person.Doings doings) {
        add(role, look, new Workday(clock, (t, out) -> doings.at(t - Clock.MORNING, out), Clock.MORNING, Clock.SHIFT, Clock.DAY), false);
    }

    /** The same by a line that things are moved about in. */
    void byDay(String role, Look look, Timeline line) {
        Workday day = new Workday(clock, (t, out) -> line.at(t - Clock.MORNING, out), Clock.MORNING, Clock.SHIFT, Clock.DAY);
        hands(line, Clock.MORNING, day);
        add(role, look, day, false);
    }

    /** Adds what moves only while such a one is there. */
    void byDay(List<Mover> movers, Mover m) {
        m.byDay = clock;
        movers.add(m);
    }

    /** Two for a machine that never stands still: one has the day, the other the night. {@code look} makes the one who came later. */
    void crew(String role, Look look, java.util.function.IntFunction<Look> other, Person.Doings doings) {
        add(role, look, new Workday(clock, doings, Clock.MORNING, Clock.SHIFT, Clock.DAY), false);
        add(role, other.apply(others.nextInt() & 0xFFFFFF), new Workday(clock, doings, Clock.MORNING + Clock.SHIFT, Clock.SHIFT, Clock.DAY), false);
    }

    /** Someone who does the same few things on the spot. */
    void idle(String role, Look look, Timeline line) {
        idle(role, look, line, Double.NaN);
    }

    /** @param start when they would begin their round, for those who have to keep a time; NaN for whenever */
    void idle(String role, Look look, Timeline line, double start) {
        if (line.length > secs + 0.5) {
            haul(role, look, line, Double.isNaN(start) ? from + (random.nextDouble() - 0.5) * 3 * Clock.HOUR : start, true);
            return;
        }
        line = line.stretched(day(line.length));
        double rest = line.rest();
        // They come and go when it suits their work: whatever they had in their hands is where it should be.
        double begin;
        if (Double.isNaN(start)) {
            begin = from + (random.nextDouble() - 0.5) * Clock.HOUR;
            start = begin - rest;
        } else {
            double u = (start + rest - from) % line.length;
            begin = from + (u < 0 ? u + line.length : u);
        }
        Timeline round = line;
        double starts = start;
        Workday day = new Workday(clock, (t, out) -> round.at(t - starts, out), begin, secs, Clock.DAY);
        hands(line, start, day);
        add(role, look, day, true);
    }

    /** After how many seconds somebody begins again whose round is as long as that: a whole number of days, with a bed in between. */
    static double every(double secs) {
        return Clock.DAY * Math.ceil((secs + OWN) / Clock.DAY);
    }

    /** Someone who is out so long that it takes more than their working hours, once in as many days as it takes; night or day, they go on. */
    void haul(String role, Look look, Timeline line, double begin, boolean waits) {
        haul(role, look, line, begin, waits, null);
    }

    /** @param pulls which way the cart points at a time that they pull; null for whoever has none */
    void haul(String role, Look look, Timeline line, double begin, boolean waits, java.util.function.DoubleUnaryOperator pulls) {
        double every = every(line.length);
        Workday day = new Workday(clock, (t, out) -> {
            // Which day it is they set out on is no part of their round.
            double u = (t - begin) % every;
            line.at(Math.min(u < 0 ? u + every : u, line.length - 1e-3), out);
            if (pulls != null && out.doing == Doing.HAUL) {
                out.yaw = pulls.applyAsDouble(t);
            }
        }, begin, line.length, every);
        hands(line, begin, day);
        add(role, look, day, waits);
    }

    /** Someone whose round takes a set time and starts at one: for those who go by the ship, or go together. */
    boolean timed(String role, Look look, double speed, double every, double start, List<Stop> stops) {
        Timeline line = line(role, speed, stops);
        if (line == null) {
            return false;
        }
        idle(role, look, line.length <= every ? line.stretched(every) : line, start);
        return true;
    }

    /** The shortest round that has room for so many seconds and fits a whole number of times into the hours they work. */
    double day(double length) {
        for (int n = (int) Math.floor(secs / Math.max(15, length) + 1e-6); n > 0; n--) {
            if (Math.abs(secs / n * 2 - Math.rint(secs / n * 2)) < 1e-9 && secs / n >= length - 1e-6) {
                return secs / n;
            }
        }
        return length;
    }

    /** Someone with a round of places to go; false if there was no way to any. */
    boolean round(String role, Look look, double speed, List<Stop> stops) {
        Timeline line = line(role, speed, stops);
        if (line == null) {
            return false;
        }
        idle(role, look, line);
        return true;
    }

    /** The same, by as many as it takes for one of them to be round every day, however far it is. */
    void relay(String role, java.util.function.Supplier<Look> look, List<Stop> stops) {
        Timeline line = line(role, 1.25 + random.nextDouble() * 0.25, stops);
        if (line == null) {
            return;
        }
        if (line.length <= secs) {
            idle(role, look.get(), line);
            return;
        }
        double start = from + (random.nextDouble() - 0.5) * 3 * Clock.HOUR;
        for (int k = 0; k < every(line.length) / Clock.DAY; k++) {
            haul(role, look.get(), line, start + k * Clock.DAY, true);
        }
    }

    boolean round(String role, Look look, List<Stop> stops) {
        return round(role, look, 1.25 + random.nextDouble() * 0.25, stops);
    }

    /** The round of stops as a timeline, or null. */
    Timeline line(String role, double speed, List<Stop> stops) {
        return line(role, speed, stops, true);
    }

    /** @param round whether they go back to the first from the last; else they go to each once, and null is what comes of it if there is one they can't get to */
    Timeline line(String role, double speed, List<Stop> stops, boolean round) {
        List<Stop> can = new ArrayList<>();
        List<Long> feet = new ArrayList<>();
        boolean loose = false; // so far only somewhere that may as well be left out
        for (Stop s : stops) {
            // Into a bed from beside it, wherever that was.
            long at = s.doing == Doing.SLEEP && !feet.isEmpty() ? feet.getLast() : walks.stand(s.x, s.y, s.z, 2.2);
            if (loose && can.size() == 1 && at >= 0 && !anywhere.contains(s.x) && route(feet.getLast(), at) == null) {
                // Nobody gets out of there: it goes, not the place that matters.
                can.clear();
                feet.clear();
            }
            if (at < 0 && !round) {
                return null;
            }
            if (at < 0 && !anywhere.contains(s.x)) {
                lost.add(role + ": nowhere to stand at " + (int) s.x + ", " + (int) s.y + ", " + (int) s.z + " for " + s.doing);
            } else if (at >= 0 && (can.isEmpty() || route(feet.getLast(), at) != null)) {
                loose = can.isEmpty() && anywhere.contains(s.x);
                can.add(settled(s, at));
                feet.add(at);
            } else if (!round) {
                return null;
            } else if (!anywhere.contains(s.x)) {
                lost.add(role + ": no way to " + (int) s.x + ", " + (int) s.y + ", " + (int) s.z + " for " + s.doing);
            }
        }
        // No further than there is a way back from.
        while (round && can.size() > 1 && route(feet.getLast(), feet.getFirst()) == null) {
            can.removeLast();
            feet.removeLast();
            if (can.size() == 1) {
                lost.add(role + ": no way back");
            }
        }
        if (can.isEmpty()) {
            return null;
        }
        near(can);
        Timeline.Builder t = Timeline.builder();
        for (int i = 0; i < can.size(); i++) {
            Stop s = can.get(i);
            double yaw = s.yaw;
            if (s.held != s.later) {
                t.hand(s.x, s.y, s.z, yaw, s.held, s.later, s.secs);
            } else {
                t.stay(s.x, s.y, s.z, yaw, s.doing, s.held, s.secs);
            }
            int next = (i + 1) % can.size();
            if (can.size() > 1 && (round || next > 0) && !feet.get(i).equals(feet.get(next))) {
                float fast = (float) (speed * pace(s.carry));
                double[] a = Walks.place(feet.get(i));
                double[] b = Walks.place(feet.get(next));
                Stop n = can.get(next);
                if (s.doing != Doing.SLEEP) {
                    step(t, s.x, s.y, s.z, a[0], a[1], a[2], fast, s.carry);
                }
                t.walk(route(feet.get(i), feet.get(next)), fast, s.carry);
                step(t, b[0], b[1], b[2], n.x, n.y, n.z, fast, s.carry);
            }
        }
        return round ? t.build() : t.build().once();
    }

    /**
     * Whoever works at something stands as near to it as their hands reach: their spots are in whole quarter blocks at best, and a
     * step off it is hammering at the air. What they pick up and put down on the same spot moves along.
     */
    private void near(List<Stop> stops) {
        for (Stop s : List.copyOf(stops)) {
            double reach = s.doing.reach();
            double far = reach == 0 ? Double.NaN : before(s);
            // Not into what they work at, nor what stands over it.
            double go = far - reach;
            while (go > 0.02 && !fits(s, go)) {
                go -= 0.05;
            }
            if (!(go > 0.02)) {
                continue;
            }
            for (int i = 0; i < stops.size(); i++) {
                Stop o = stops.get(i);
                if (o.x == s.x && o.y == s.y && o.z == s.z && o.yaw == s.yaw) {
                    stops.set(i, new Stop(s.x + Math.cos(s.yaw) * go, s.y, s.z + Math.sin(s.yaw) * go, s.yaw, o.doing, o.held, o.later, o.secs, o.carry));
                }
            }
        }
    }

    /** How far before somebody's middle there is something as high as they work, in blocks; NaN if there is nothing within a step or two. */
    double before(Stop s) {
        for (double far = 0.1; far < 1.7; far += 0.02) {
            for (double up = s.doing.low(); up < s.doing.high(); up += 0.125) {
                if (solid(s.x + Math.cos(s.yaw) * far, (int) Math.floor((s.y + up) * 4), s.z + Math.sin(s.yaw) * far)) {
                    return far;
                }
            }
        }
        return Double.NaN;
    }

    /** Whether somebody could stand some way further on: they, and what they have on. */
    private boolean fits(Stop s, double go) {
        double c = Math.cos(s.yaw);
        double n = Math.sin(s.yaw);
        for (double ahead : new double[]{0, 0.16}) {
            for (double side : new double[]{-0.18, 0, 0.18}) {
                double y = walks.exact(s.x + c * (go + ahead) - n * side, s.y, s.z + n * (go + ahead) + c * side);
                if (!(Math.abs(y - s.y) < 0.01)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** A step or two between a spot and where the way to it ends. */
    private static void step(Timeline.Builder t, double x, double y, double z, double toX, double toY, double toZ, float speed, Held carry) {
        if (Math.hypot(toX - x, toZ - z) > 0.6 && Math.abs(toY - y) < 0.6) {
            t.walk(new Route(new float[]{(float) x, (float) toX}, new float[]{(float) y, (float) toY}, new float[]{(float) z, (float) toZ}), speed, carry);
        }
    }

    /** On the floor that is really there; or next to the spot if somebody standing there would be in something. */
    private Stop settled(Stop s, long at) {
        if (s.doing == Doing.SLEEP || s.doing == Doing.STAND && s.secs == EXACT) {
            return s;
        }
        if (s.doing.sits()) {
            return seated(s);
        }
        double y = walks.exact(s.x, s.y, s.z);
        double[] p = Walks.place(at);
        // Straight from there, with nothing between.
        for (int k = 1; k <= 8 && !Double.isNaN(y); k++) {
            y = walks.exact(p[0] + (s.x - p[0]) * k / 8, y, p[2] + (s.z - p[2]) * k / 8);
        }
        p = Double.isNaN(y) ? p : new double[]{s.x, y, s.z};
        return new Stop(p[0], p[1], p[2], s.yaw, s.doing, s.held, s.later, s.secs, s.carry);
    }

    /** On whatever there is to sit on at the spot: near its front edge, with their feet as far below it as they reach. */
    private Stop seated(Stop s) {
        double ax = Math.cos(s.yaw);
        double az = Math.sin(s.yaw);
        for (int k = 0; k < 9; k++) {
            double off = (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2) * 0.125;
            double x = s.x + ax * off;
            double z = s.z + az * off;
            for (int q = (int) Math.round(s.y * 4) + 3; q >= Math.round(s.y * 4) - 1; q--) {
                if (!solid(x, q, z) || solid(x, q + 1, z)) {
                    continue;
                }
                double far = 0;
                while (far < 1.2 && solid(x + ax * (far + 0.02), q, z + az * (far + 0.02))) {
                    far += 0.02;
                }
                if (far < 1.2 && !solid(x + ax * (far + 0.3), q, z + az * (far + 0.3))) {
                    while (solid(x + ax * (far + 0.002), q, z + az * (far + 0.002))) {
                        far += 0.002;
                    }
                    // Further back where their knees would be in a table.
                    boolean table = false;
                    for (double on = 0.05; on < 0.6 && !table; on += 0.1) {
                        table = solid(x + ax * (far + on), q + 1, z + az * (far + on)) || solid(x + ax * (far + on), q + 2, z + az * (far + on));
                    }
                    far -= table ? 0.165 : Actor.BACK;
                    return new Stop(x + ax * far, (q + 1) / 4.0 - Actor.HIGH, z + az * far, s.yaw, s.doing, s.held, s.later, s.secs, s.carry);
                }
            }
        }
        lost.add("nothing to sit on at " + (int) s.x + ", " + (int) s.y + ", " + (int) s.z);
        return s;
    }

    /** Whether a floor ends in front of a place, straight across, and there is only air beyond and below. */
    boolean edge(double x, double y, double z, double yaw) {
        double ax = Math.cos(yaw);
        double az = Math.sin(yaw);
        int top = (int) Math.round(y * 4) - 1;
        double[] far = new double[5];
        for (int k = 0; k < 5; k++) {
            double side = (k - 2) * 0.18;
            double px = x - az * side;
            double pz = z + ax * side;
            while (far[k] < 1.25 && solid(px + ax * far[k], top, pz + az * far[k])) {
                far[k] += 0.02;
            }
            for (int d = -1; d < 5; d++) {
                for (double on = 0.06; on < 0.7; on += 0.12) {
                    if (solid(px + ax * (far[k] + on), top - d, pz + az * (far[k] + on))) {
                        return false;
                    }
                }
            }
            if (solid(px, top + 1, pz) || far[k] < 0.05 || far[k] > 1.15 || Math.abs(far[k] - far[0]) > 0.09) {
                return false;
            }
        }
        return true;
    }

    boolean solid(double x, int q, double z) {
        return VoxelType.isSolid(walks.blocks.cube((int) Math.floor(x * 4), q, (int) Math.floor(z * 4)));
    }

    private static double pace(Held load) {
        return load == null ? 1 : switch (load) {
            case CRATE, CHEST, SACK, PACK, YOKE, BOARDS, LOG, FLOUR, GAME, STONE, CASE, KEG, BARS -> 0.82;
            case TRAY -> 0.7;
            default -> 0.95;
        };
    }

    private Route route(long a, long b) {
        Map<Long, Route> from = known.computeIfAbsent(a, k -> new HashMap<>());
        if (!from.containsKey(b)) {
            from.put(b, a == b ? new Route(new float[]{0, 0}, new float[2], new float[2]) : walks.find(a, b));
        }
        return from.get(b);
    }

    // ------------------------------------------------------------------ stops

    /** At a spot in a building, looking at another: quarter blocks along its front and back from it. */
    static Stop in(Building b, double u, double v, double tu, double tv, Doing doing, Held held, double secs) {
        double[] at = b.at(u, v);
        double[] to = b.at(tu, tv);
        return new Stop(at[0], b.y(), at[1], Math.atan2(to[1] - at[1], to[0] - at[0]), doing, held, held, secs, null);
    }

    /** The same, raised some quarter blocks: on an upper floor. */
    static Stop up(Stop s, double quarters) {
        return new Stop(s.x, s.y + quarters / 4, s.z, s.yaw, s.doing, s.held, s.later, s.secs, s.carry);
    }

    /** Takes something up there, puts it down, or changes it for something else, and goes on with it. */
    static Stop hand(Building b, double u, double v, double tu, double tv, Held from, Held to) {
        Stop s = in(b, u, v, tu, tv, Doing.LIFT, from, 1.3);
        return new Stop(s.x, s.y, s.z, s.yaw, Doing.LIFT, from, to, 1.3, to);
    }

    static Stop hand(double x, double y, double z, double yaw, Held from, Held to) {
        return new Stop(x, y, z, yaw, Doing.LIFT, from, to, 1.3, to);
    }

    static Stop at(double x, double y, double z, double yaw, Doing doing, Held held, double secs) {
        return new Stop(x, y, z, yaw, doing, held, held, secs, null);
    }

    /** By a building's door, looking out or in. */
    static Stop door(Building b, boolean out, Doing doing, Held held, double secs) {
        double u = b.front() / 2.0 + 5;
        return in(b, u, -4, u + (out ? -2 : -5), out ? -30 : 10, doing, held, secs);
    }

    /** One of the points along a street, some way to its side: x, y, z, yaw. */
    double[] beside(List<double[]> street, double side) {
        for (int k = 0; k < 20; k++) {
            double[] p = spot(street, side);
            if (walks.stand(p[0], p[1], p[2], 1.5) >= 0) {
                return p;
            }
        }
        return spot(street, side);
    }

    private double[] spot(List<double[]> street, double side) {
        double[] p = street.get(random.nextInt(street.size())).clone();
        p[0] -= Math.sin(p[3]) * side;
        p[2] += Math.cos(p[3]) * side;
        return p;
    }

    <T> T any(List<T> from) {
        return from.get(random.nextInt(from.size()));
    }
}
