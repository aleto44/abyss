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
    final long seed;
    final List<Person> people = new ArrayList<>();
    /** Goats that are tied up somewhere to be milked: x, y, z and which way they stand. */
    final List<double[]> tied = new ArrayList<>();
    /** Ways looked for and not found, for tests. */
    final List<String> lost = new ArrayList<>();
    /** Where somebody would only look about: it is no matter if there is no way there. */
    private final Set<Double> anywhere = new HashSet<>();
    private final Map<Long, Map<Long, Route>> known = new HashMap<>();

    Cast(TownMap map, Walks walks, long seed) {
        this.map = map;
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

    // ------------------------------------------------------------------ people

    /** All that anybody picks up or puts down in an hour. */
    private final List<Stock.Hand> hands = new ArrayList<>();
    /** The same by who does it, for when one of them can't: {@link Piles}. */
    final List<Piles.Act> acts = new ArrayList<>();
    /** Lengths of a day of which a whole number makes an hour, in seconds. */
    private static final int[] DAYS = {20, 24, 30, 36, 40, 45, 48, 50, 60, 72, 75, 80, 90, 100, 120, 144, 150, 180, 200, 225, 240, 300, 360, 400, 450, 600, 720, 900, 1200, 1800, 3600, 7200, 10800, 14400};

    /**
     * Counts what somebody does with their hands, for the piles they do it at: their line starts over at {@code start}, and again
     * after its length. Whoever is added next is the one who does it.
     */
    void hands(Timeline line, double start) {
        int times = (int) Math.round(3600 / line.length);
        double hours = Math.rint(line.length / 3600);
        if (Math.abs(line.length - hours * 3600) < 0.5 || Math.abs(times * line.length - 3600) < 0.5) {
            for (Stock.Hand h : line.hands()) {
                acts.add(new Piles.Act(people.size(), start + h.time(), line.length, h));
            }
        }
        if (hours > 1 && Math.abs(line.length - hours * 3600) < 0.5) {
            // One of a few who do the same, each an hour after the last: this is what each does of it.
            for (Stock.Hand h : line.hands()) {
                double t = (start + h.time()) % line.length;
                t = t < 0 ? t + line.length : t;
                if (t < 3600) {
                    hands.add(new Stock.Hand(t, h.x(), h.y(), h.z(), h.from(), h.to()));
                }
            }
            return;
        }
        if (Math.abs(times * line.length - 3600) > 0.5) {
            return; // never at the same time in two hours running
        }
        for (Stock.Hand h : line.hands()) {
            for (int k = 0; k < times; k++) {
                double t = (start + h.time() + k * line.length) % 3600;
                hands.add(new Stock.Hand(t < 0 ? t + 3600 : t, h.x(), h.y(), h.z(), h.from(), h.to()));
            }
        }
    }

    /** The same for whoever was added last, once an hour. */
    void hand(Stock.Hand h) {
        hands.add(h);
        acts.add(new Piles.Act(people.size() - 1, h.time(), 3600, h));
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

    /** Whether one can walk from one stop to another. */
    boolean reaches(Stop from, Stop to) {
        long a = walks.stand(from.x, from.y, from.z, 2.2);
        long b = walks.stand(to.x, to.y, to.z, 2.2);
        return a >= 0 && b >= 0 && route(a, b) != null;
    }

    private void add(String role, Look look, Person.Doings doings, boolean waits) {
        Figure f = look.finish();
        Person p = new Person(role, look, f, f.colours(), doings, waits);
        p.id = role + " " + people.stream().filter(o -> o.role.equals(role)).count();
        p.moves();
        people.add(p);
    }

    /** Someone whose work goes by a machine's time. */
    void minding(String role, Look look, Person.Doings doings) {
        add(role, look, doings, false);
    }

    /** Someone who does the same few things on the spot. */
    void idle(String role, Look look, Timeline line) {
        idle(role, look, line, random.nextDouble() * line.length);
    }

    void idle(String role, Look look, Timeline line, double start) {
        hands(line, start);
        add(role, look, (t, out) -> line.at(t - start, out), true);
    }

    /** Someone whose round takes a set time and starts at one: for those who go by the ship, or go together. */
    boolean timed(String role, Look look, double speed, double every, double start, List<Stop> stops) {
        Timeline line = line(role, speed, stops);
        if (line == null) {
            return false;
        }
        idle(role, look, line.stretched(line.length <= every ? every : day(line.length)), start);
        return true;
    }

    /** The shortest day that has room for so many seconds, of which a whole number makes an hour. */
    static double day(double secs) {
        for (int d : DAYS) {
            if (d >= secs) {
                return d;
            }
        }
        return secs;
    }

    /** Someone with a round of places to go; false if there was no way to any. */
    boolean round(String role, Look look, double speed, List<Stop> stops) {
        Timeline line = line(role, speed, stops);
        if (line == null) {
            return false;
        }
        idle(role, look, line.stretched(day(line.length)));
        return true;
    }

    /** The same, by as many as it takes for one of them to be round every hour, however far it is. */
    void relay(String role, java.util.function.Supplier<Look> look, List<Stop> stops) {
        Timeline line = line(role, 1.25 + random.nextDouble() * 0.25, stops);
        if (line == null) {
            return;
        }
        line = line.stretched(day(line.length));
        double start = random.nextDouble() * line.length;
        for (int k = 0; k < Math.max(1, Math.rint(line.length / 3600)); k++) {
            idle(role, look.get(), line, start + k * 3600);
        }
    }

    boolean round(String role, Look look, List<Stop> stops) {
        return round(role, look, 1.25 + random.nextDouble() * 0.25, stops);
    }

    /** The round of stops as a timeline, or null. */
    Timeline line(String role, double speed, List<Stop> stops) {
        List<Stop> can = new ArrayList<>();
        List<Long> feet = new ArrayList<>();
        boolean loose = false; // so far only somewhere that may as well be left out
        for (Stop s : stops) {
            long at = walks.stand(s.x, s.y, s.z, 2.2);
            if (loose && can.size() == 1 && at >= 0 && !anywhere.contains(s.x) && route(feet.getLast(), at) == null) {
                // Nobody gets out of there: it goes, not the place that matters.
                can.clear();
                feet.clear();
            }
            if (at < 0 && !anywhere.contains(s.x)) {
                lost.add(role + ": nowhere to stand at " + (int) s.x + ", " + (int) s.y + ", " + (int) s.z + " for " + s.doing);
            } else if (at >= 0 && (can.isEmpty() || route(feet.getLast(), at) != null)) {
                loose = can.isEmpty() && anywhere.contains(s.x);
                can.add(settled(s, at));
                feet.add(at);
            } else if (!anywhere.contains(s.x)) {
                lost.add(role + ": no way to " + (int) s.x + ", " + (int) s.y + ", " + (int) s.z + " for " + s.doing);
            }
        }
        // No further than there is a way back from.
        while (can.size() > 1 && route(feet.getLast(), feet.getFirst()) == null) {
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
            if (can.size() > 1 && !feet.get(i).equals(feet.get(next))) {
                float fast = (float) (speed * pace(s.carry));
                double[] a = Walks.place(feet.get(i));
                double[] b = Walks.place(feet.get(next));
                Stop n = can.get(next);
                step(t, s.x, s.y, s.z, a[0], a[1], a[2], fast, s.carry);
                t.walk(route(feet.get(i), feet.get(next)), fast, s.carry);
                step(t, b[0], b[1], b[2], n.x, n.y, n.z, fast, s.carry);
            }
        }
        return t.build();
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
                    far -= Actor.BACK;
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
