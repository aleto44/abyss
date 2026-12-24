package com.example.abyss.world.gen.island;

import com.example.abyss.WorldConstants;
import com.example.abyss.world.gen.island.IslandSites.Spot;
import com.example.abyss.world.gen.island.TownGround.Site;
import com.example.abyss.world.gen.island.TownPlan.Plot;
import com.example.abyss.world.gen.island.TownPlan.Street;
import com.example.abyss.world.voxel.VoxelType;

import java.util.stream.Collectors;
import java.util.Set;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A ropeway from a station on the pit's lip down to one on a ledge: two cars on one rope, so that the one
 * going down helps the other up, and a crew that walks a capstan round for the rest. The cars wait at the
 * platforms while they are loaded, long enough to step on. {@link #all} finds places for a few of them near
 * the town, each with a path from its streets.
 * <p>
 * Where a car is, is worked out from the time alone ({@link #along}). Read-only once made.
 */
public final class Lift implements java.io.Serializable {

    /** From a station's floor up to the rope, and from the middle of the line to each side of it. */
    public static final float HANG = 5.5f;
    public static final float SIDE = 2.6f;
    /** From the middle of a platform: to its edge, to the middle of a waiting car, and to where the rope bends down. */
    public static final float EDGE = 3f;
    public static final float DOCK = 5.1f;
    static final float LEVEL = 7.75f;
    /** Where the capstan stands on the platform, back from its middle, and how long its bars are. */
    public static final float CAPSTAN = -2.5f;
    public static final float BARS = 2.3f;
    /** Half a car's length and width. */
    public static final float CAR_LONG = 2f;
    public static final float CAR_WIDE = 1.6f;
    /** Blocks a second, and how long a car waits at least. */
    static final float SPEED = 5f;
    private static final float WAIT = 18f;
    /** Seconds over which a car gets up to speed. */
    private static final float EASE = 3f;

    /** How many there are at most, and how many places for them are weighed against each other. */
    private static final int MOST_LIFTS = 3;
    private static final int MOST_OPTIONS = 260;
    /** What having one more is worth, in blocks one would rather not walk. */
    private static final int WORTH = 500;
    /** The furthest along the lip from the pit gate, and between two stations up there at least. */
    private static final int FURTHEST = 520;
    private static final int APART = 40;
    /** How far apart their feet would best be, so each opens up a part of the abyss of its own, and the least that will do. */
    private static final int SPREAD = 600;
    private static final int NEAREST = 260;
    /** Furthest a foot is from the pit gate, along x or z: see Town.REACH. */
    private static final int MOST = 770;
    private static final float LONGEST = 430f;

    /** Blocks a station's model is across, and how far it goes down below the floor. */
    private static final int ACROSS = 28;
    private static final int ROOTS = 12;

    /** The middle of each platform, at its floor. */
    public final float topX;
    public final float topY;
    public final float topZ;
    public final float footX;
    public final float footY;
    public final float footZ;
    /** From the top to the foot: the way there, level, and how far. */
    public final float dirX;
    public final float dirZ;
    public final float length;
    public final int number;
    private final float trip;
    private final float phase;
    private final float wait;

    final List<Site> stations;
    Road road;

    private Lift(int number, Candidate c) {
        this.number = number;
        topX = c.x;
        topY = c.floor;
        topZ = c.z;
        footX = c.toX;
        footY = c.toFloor;
        footZ = c.toZ;
        length = (float) Math.hypot(footX - topX, footZ - topZ);
        dirX = (footX - topX) / length;
        dirZ = (footZ - topZ) / length;
        trip = (length - 2 * DOCK) / SPEED + EASE;
        phase = number * 23f;
        // A whole number of rounds in every twelve hours, so that a shift finds it as the one before it left it.
        wait = (float) (WorldConstants.DAY_SECONDS / 4) / (int) (WorldConstants.DAY_SECONDS / 4 / (trip + WAIT)) - trip;
        stations = List.of(site(c.x, c.floor, c.z, dirX, dirZ, true), site(c.toX, c.toFloor, c.toZ, -dirX, -dirZ, false));
    }

    private static float sag(float length) {
        return Math.min(4f, length / 70);
    }

    // ------------------------------------------------------------------ the cars

    /** The time from one car leaving the top to its leaving it again. */
    public float cycle() {
        return 2 * (trip + wait);
    }

    /** Seconds a car waits at each end. */
    public float pause() {
        return wait;
    }

    /** Seconds one way takes. */
    public float trip() {
        return trip;
    }

    /** Seconds into the cycle: car 0 waits at the top for the first {@link #pause}, goes down, waits, and comes up; car 1 the other way round. */
    public double at(double seconds) {
        double t = (seconds + phase) % cycle();
        return t < 0 ? t + cycle() : t;
    }

    /** How far from the middle of the top platform towards the foot a car is. */
    public double along(int car, double seconds) {
        double t = at(seconds);
        double gone = car == 0 ? gone(t) : 1 - gone(t);
        return DOCK + gone * (length - 2 * DOCK);
    }

    /** How far the first car is down, from 0 to 1, by the time {@link #at} gives. */
    public double gone(double t) {
        return t < wait ? 0 : t < wait + trip ? eased(t - wait) : t < 2 * wait + trip ? 1 : 1 - eased(t - 2 * wait - trip);
    }

    /** The share of the way gone after some seconds: slowly off and slowly in. */
    private double eased(double t) {
        double top = 1 / (trip - EASE);
        double back = trip - t;
        return t < EASE ? top * t * t / (2 * EASE) : back < EASE ? 1 - top * back * back / (2 * EASE) : top * (t - EASE / 2);
    }

    /** The height of the rope {@code s} blocks along. */
    public double rope(double s) {
        return rope(s, topY, footY, length);
    }

    private static double rope(double s, float top, float foot, float length) {
        double t = Math.clamp((s - LEVEL) / (length - 2 * LEVEL), 0, 1);
        return top + HANG + (foot - top) * t - 4 * sag(length) * t * (1 - t);
    }

    /** A place {@code s} blocks along and {@code side} to the right of the way down. */
    public double x(double s, double side) {
        return topX + dirX * s - dirZ * side;
    }

    public double z(double s, double side) {
        return topZ + dirZ * s + dirX * side;
    }

    /** Which side of the middle a car runs on. */
    public static float side(int car) {
        return car == 0 ? SIDE : -SIDE;
    }

    // ------------------------------------------------------------------ finding places

    private record Candidate(float x, float floor, float z, float toX, float toFloor, float toZ, int ledge, double cost) {
    }

    /** The lifts of a town, none on ground that has no place for one. */
    static List<Lift> all(long seed, TownPlan.Plan plan, TownGround town) {
        return new Finder(seed, plan, town).find();
    }

    private static final class Finder {
        private final long seed;
        private final TownPlan.Plan plan;
        private final TownGround town;
        private final IslandShape shape;
        private final IslandProcessor blocks;
        private final IslandWater.Hydrology water;
        private final Spot gate;
        private final java.util.Map<Long, IslandProcessor.Column> columns = new java.util.HashMap<>();

        Finder(long seed, TownPlan.Plan plan, TownGround town) {
            this.seed = seed;
            this.plan = plan;
            this.town = town;
            shape = new IslandShape(seed);
            blocks = new IslandProcessor(seed, false);
            water = IslandWater.forSeed(seed);
            gate = plan.site().gate();
        }

        /** One that looks at the same ground at the same time, for another thread. What looks up blocks works in a buffer of its own, so each has one. */
        private Finder(Finder of) {
            seed = of.seed;
            plan = of.plan;
            town = of.town;
            shape = of.shape;
            blocks = new IslandProcessor(seed, false);
            water = of.water;
            gate = of.gate;
        }

        /** A lift that could be, and the stretch of the lip it is on. */
        private record Option(Candidate at, Lift lift, int lip) {
        }

        /**
         * All of them at once, for the first to be put would often take the place that leaves none for the next: those with ground
         * to stand on, the best of each stretch, then the set of them that costs least together.
         */
        List<Lift> find() {
            Map<Integer, List<Candidate>> stretches = candidates().stream().sorted(Comparator.comparingDouble(Candidate::cost))
                    .collect(Collectors.groupingBy(c -> stretch(c.x, c.z, 30), LinkedHashMap::new, Collectors.toList()));
            List<Option> best = stretches.entrySet().parallelStream().flatMap(e -> new Finder(this).fitting(e.getKey(), e.getValue()).stream()).toList();
            // A stretch of the lip no path comes to is no good to any of them.
            Map<Integer, Option> ways = new LinkedHashMap<>();
            best.forEach(o -> ways.merge(o.lip, o, (p, q) -> q.at.cost < p.at.cost ? q : p));
            Set<Integer> reached = ways.values().parallelStream().filter(o -> path(o.lift) != null).map(Option::lip).collect(Collectors.toSet());
            List<Option> left = new ArrayList<>(best.stream().filter(o -> reached.contains(o.lip))
                    .sorted(Comparator.comparingDouble(o -> o.at.cost)).limit(MOST_OPTIONS).toList());
            while (true) {
                List<Option> chosen = choose(left);
                List<Lift> out = new ArrayList<>();
                Option bad = null;
                for (Option o : chosen) {
                    Lift lift = new Lift(out.size(), o.at);
                    lift.road = path(lift);
                    if (lift.road == null || out.stream().anyMatch(l -> l.onto(lift.road) || lift.onto(l.road))) {
                        bad = o;
                        break;
                    }
                    out.add(lift);
                }
                if (bad == null) {
                    return out;
                }
                left.remove(bad);
            }
        }

        /** The cheapest that fits from a stretch of the lip to each stretch of each ledge. */
        private List<Option> fitting(int lip, List<Candidate> cheapestFirst) {
            Map<List<Integer>, Option> out = new LinkedHashMap<>();
            for (Candidate c : cheapestFirst) {
                List<Integer> to = List.of(stretch(c.toX, c.toZ, 60), c.ledge);
                Candidate fit = out.containsKey(to) ? null : fitted(c);
                if (fit != null) {
                    out.put(to, new Option(fit, new Lift(0, fit), lip));
                }
            }
            return List.copyOf(out.values());
        }

        private static int stretch(double x, double z, int blocks) {
            return (int) Math.floor(Math.atan2(z, x) * IslandShape.PIT_RADIUS / blocks);
        }

        /** The {@value #MOST_LIFTS} or fewer that cost least together: far apart below, on ledges of their own, nearest the gate first. */
        private List<Option> choose(List<Option> from) {
            int n = from.size();
            double[][] pair = new double[n][n];
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    pair[i][j] = pair[j][i] = together(from.get(i), from.get(j));
                }
            }
            double least = 0;
            List<Option> best = List.of();
            for (int i = 0; i < n; i++) {
                double one = from.get(i).at.cost - WORTH;
                if (one < least) {
                    least = one;
                    best = List.of(from.get(i));
                }
                for (int j = i + 1; j < n; j++) {
                    double two = one + from.get(j).at.cost - WORTH + pair[i][j];
                    if (two < least) {
                        least = two;
                        best = List.of(from.get(i), from.get(j));
                    }
                    for (int k = j + 1; k < n && two < Double.POSITIVE_INFINITY; k++) {
                        double three = two + from.get(k).at.cost - WORTH + pair[i][k] + pair[j][k];
                        if (three < least) {
                            least = three;
                            best = List.of(from.get(i), from.get(j), from.get(k));
                        }
                    }
                }
            }
            return best;
        }

        /** What it costs to have both of these. */
        private static double together(Option a, Option b) {
            double feet = Math.hypot(a.at.toX - b.at.toX, a.at.toZ - b.at.toZ);
            if (feet < NEAREST || Math.hypot(a.at.x - b.at.x, a.at.z - b.at.z) < APART || a.lift.crosses(b.lift) || b.lift.crosses(a.lift)) {
                return Double.POSITIVE_INFINITY;
            }
            return Math.max(0, SPREAD - feet) * 0.5 + (a.at.ledge == b.at.ledge ? 70 : 0);
        }

        /** Every pair of a place on the lip and one on a ledge that a rope could join, by what is quick to tell. */
        private List<Candidate> candidates() {
            List<Candidate> out = new ArrayList<>();
            double middle = Math.atan2(gate.z(), gate.x());
            List<float[]> feet = new ArrayList<>();
            double furthest = (FURTHEST + 100) / (double) IslandShape.PIT_RADIUS;
            for (double angle = middle - furthest; angle <= middle + furthest; angle += 0.02) {
                feet(angle, feet);
            }
            for (int along = -FURTHEST; along <= FURTHEST; along += 10) {
                double angle = middle + along / (double) IslandShape.PIT_RADIUS;
                float dx = (float) Math.cos(angle);
                float dz = (float) Math.sin(angle);
                double lip = lip(dx, dz);
                double x = dx * lip;
                double z = dz * lip;
                if (Math.hypot(x - gate.x(), z - gate.z()) < 45) {
                    continue;
                }
                for (float[] f : feet) {
                    double away = Math.hypot(f[0] - x, f[2] - z) + 2;
                    if (away > LONGEST || away < 70 || Math.abs(f[0] - gate.x()) > MOST || Math.abs(f[2] - gate.z()) > MOST) {
                        continue;
                    }
                    double wx = (f[0] - x) / away;
                    double wz = (f[2] - z) / away;
                    // Out over the pit, not along its wall; and as steep as a rope may be.
                    double out0 = -(wx * dx + wz * dz);
                    double drop = shape.height((float) (x + 4 * dx), (float) (z + 4 * dz)) - f[1];
                    double slope = drop / (away - 2 * LEVEL);
                    if (out0 < 0.2 || slope < 0.3 || slope > 1.35) {
                        continue;
                    }
                    // The lip is two blocks out from the middle of the platform.
                    int px = (int) Math.round(x - 2 * wx);
                    int pz = (int) Math.round(z - 2 * wz);
                    double cost = Math.abs(Math.abs(along) - 130) / 3.0 + 90 * Math.abs(slope - 0.8) + Math.abs(away - 300) / 6 + 15 * (1 - out0) + f[4];
                    out.add(new Candidate(px, Float.NaN, pz, f[0], f[1], f[2], (int) f[3], cost));
                }
            }
            return out;
        }

        /** Places on ledges in a direction: x, the ground, z, the ledge, and how much worse than the best. */
        private void feet(double angle, List<float[]> out) {
            float dx = (float) Math.cos(angle);
            float dz = (float) Math.sin(angle);
            float pitR = shape.pitRadius(dx, dz);
            float[] here = new float[2];
            float[] by = new float[2];
            for (int k = 0; k < 4; k++) {
                shape.ledge(k, IslandShape.wrapAngle((float) angle), dx, dz, pitR, here);
                float reach = here[0];
                if (reach < 55) {
                    continue;
                }
                boolean flat = true;
                for (int s = -1; s <= 1; s += 2) {
                    double a = angle + s * 0.016;
                    float ex = (float) Math.cos(a);
                    float ez = (float) Math.sin(a);
                    shape.ledge(k, IslandShape.wrapAngle((float) a), ex, ez, shape.pitRadius(ex, ez), by);
                    flat &= by[0] > 45 && Math.abs(by[1] - here[1]) < 2;
                }
                if (!flat) {
                    continue;
                }
                for (float in = 0.35f; in < 0.7f; in += 0.15f) {
                    float s = in * reach;
                    float r = IslandShape.wallRadius((int) here[1], pitR) - s;
                    int x = Math.round(dx * r);
                    int z = Math.round(dz * r);
                    out.add(new float[]{x, here[1] + shape.ledgeSurface(x, z) - 0.04f * s, z, k, Math.abs(in - 0.5f) * 30});
                }
            }
        }

        /** How far from the axis the ground ends in a direction. */
        private double lip(float dx, float dz) {
            float pitR = shape.pitRadius(dx, dz);
            for (double r = pitR + 34; r > pitR - 40; r--) {
                float x = (float) (dx * r);
                float z = (float) (dz * r);
                if (shape.inPit(x, (int) shape.height(x, z) - 1, z, (float) r, pitR)) {
                    return r + 1;
                }
            }
            return pitR;
        }

        private boolean solid(double x, double y, double z) {
            int bx = (int) Math.floor(x);
            int by = (int) Math.floor(y);
            int bz = (int) Math.floor(z);
            IslandProcessor.Column c = columns.computeIfAbsent((long) bx << 32 | bz & 0xFFFFFFFFL, k -> blocks.column(bx, bz));
            return VoxelType.isSolid(blocks.typeAt(c, by, 1).ordinal());
        }

        /** The highest solid block at a place no higher than a height, or MIN_VALUE if there is none for a while. */
        private int ground(double x, int from, double z) {
            for (int y = from; y > from - 14; y--) {
                if (solid(x, y, z)) {
                    return y;
                }
            }
            return Integer.MIN_VALUE;
        }

        /** The candidate with its floors, if both stations have ground to stand on and nothing is in the way between; else null. */
        private Candidate fitted(Candidate c) {
            double away = Math.hypot(c.toX - c.x, c.toZ - c.z);
            double wx = (c.toX - c.x) / away;
            double wz = (c.toZ - c.z) / away;
            float top = floor(c.x, (int) shape.height(c.x, c.z) + 6, c.z, wx, wz, true);
            float foot = Float.isNaN(top) ? top : floor(c.toX, (int) c.toFloor + 6, c.toZ, -wx, -wz, false);
            if (Float.isNaN(foot)) {
                return null;
            }
            Candidate out = new Candidate(c.x, top, c.z, c.toX, foot, c.toZ, c.ledge, c.cost);
            return open(out, wx, wz, (float) away) ? out : null;
        }

        /** The floor of a platform here that looks a way: a step or two over the highest ground under it. NaN where it can't stand. */
        private float floor(double x, int from, double z, double wx, double wz, boolean lip) {
            int high = Integer.MIN_VALUE;
            int low = Integer.MAX_VALUE;
            for (int a = lip ? -11 : -13; a <= (lip ? 1 : 4); a += 2) {
                for (int b = -6; b <= 6; b += 2) {
                    double px = x + wx * a - wz * b;
                    double pz = z + wz * a + wx * b;
                    int g = ground(px, from, pz);
                    // The corners at the lip may hang over: there is timber under them.
                    if (g == Integer.MIN_VALUE) {
                        if (lip && a > -2) {
                            continue;
                        }
                        return Float.NaN;
                    }
                    int bx = (int) Math.floor(px);
                    int bz = (int) Math.floor(pz);
                    int t = town.column(bx, bz);
                    if (water.touches(bx, g, bz) || water.isWater(bx, g + 1, bz) || t >= 0 && town.kind(t) != TownGround.WILD && lip) {
                        return Float.NaN;
                    }
                    high = Math.max(high, g);
                    low = Math.min(low, g);
                }
            }
            return high == Integer.MIN_VALUE || high - low > (lip ? 7 : 5) ? Float.NaN : high + 2;
        }

        /** Whether cars have room all the way, with their loads and a rider's head. */
        private boolean open(Candidate c, double wx, double wz, float away) {
            for (double s = DOCK - 1; s <= away - DOCK + 1; s += 2) {
                double y = rope(s, c.floor, c.toFloor, away) - HANG;
                boolean docked = s < LEVEL || s > away - LEVEL;
                for (double b = -SIDE - 2; b <= SIDE + 2.1; b += SIDE / 2 + 1) {
                    double x = c.x + wx * s - wz * b;
                    double z = c.z + wz * s + wx * b;
                    for (double up = docked ? -0.4 : -2; up <= 8; up += 1.7) {
                        if (solid(x, y + up, z) || water.isWater((int) Math.floor(x), (int) Math.floor(y + up), (int) Math.floor(z))) {
                            return false;
                        }
                    }
                }
            }
            // It passes close to the lip and the cliff: no bump of the rock between those places either.
            for (double s = DOCK - 1; s <= away - DOCK + 1; s += 0.7) {
                double y = rope(s, c.floor, c.toFloor, away) - HANG - (s < LEVEL || s > away - LEVEL ? 0.2 : 0.7);
                for (double b = -SIDE - 2; b <= SIDE + 2.1; b += 0.7) {
                    for (double up = 0; up < 4; up++) {
                        if (solid(c.x + wx * s - wz * b, y + up, c.z + wz * s + wx * b)) {
                            return false;
                        }
                    }
                }
            }
            return true;
        }

        /** A path from the nearest street to the back of the platform, or null if there is no way. */
        private Road path(Lift l) {
            double bx = l.x(-8, 0);
            double bz = l.z(-8, 0);
            Spot end = new Spot((int) Math.floor(bx), (int) l.topY - 1, (int) Math.floor(bz));
            List<Spot> near = plan.town().streets().stream().filter(t -> !t.name().equals("Steps")).flatMap(t -> t.path().stream())
                    .filter(p -> p.distance(end) >= 16).sorted(Comparator.comparingDouble(p -> p.distance(end))).toList();
            List<Spot> tried = new ArrayList<>();
            // Where the nearest street is shut in by houses, another may not be.
            for (Spot from : near) {
                if (tried.size() < 4 && tried.stream().allMatch(t -> t.distance(from) > 30)) {
                    tried.add(from);
                    Road road = path(l, from, end);
                    if (road != null) {
                        return road;
                    }
                }
            }
            return null;
        }

        private Road path(Lift l, Spot from, Spot end) {
            List<Spot> rough = new ArrayList<>(List.of(from));
            // Round behind the lip, which bends.
            double a = Math.atan2(from.z(), from.x());
            double turn = IslandShape.wrapAngle((float) (Math.atan2(end.z(), end.x()) - a));
            double r0 = Math.hypot(from.x(), from.z());
            double r1 = Math.hypot(end.x(), end.z());
            int steps = (int) (Math.abs(turn) * r1 / 40);
            for (int i = 1; i < steps; i++) {
                double t = i / (double) steps;
                double r = r0 + (r1 - r0) * t + 30 * Math.sin(Math.PI * t);
                int x = (int) (Math.cos(a + turn * t) * r);
                int z = (int) (Math.sin(a + turn * t) * r);
                rough.add(new Spot(x, (int) shape.height(x, z), z));
            }
            rough.add(end);
            Road road = Road.toLift(seed, rough, town, l, shape);
            for (int i = 0; i < road.x.length; i++) {
                int x = (int) Math.floor(road.x[i]);
                int z = (int) Math.floor(road.z[i]);
                double left = Math.hypot(road.x[i] - from.x(), road.z[i] - from.z());
                if (cut(shape, x, z, 1) || left > 10 && Road.plot(town, x, z)) {
                    return null;
                }
            }
            return road;
        }
    }

    /** Whether the pit has taken the ground at a place, or within so many blocks of it. */
    static boolean cut(IslandShape shape, int x, int z, int within) {
        for (int k = 0; k < 9; k++) {
            float px = x + within * (k % 3 - 1);
            float pz = z + within * (k / 3 - 1);
            float r = (float) Math.hypot(px, pz);
            if (r > IslandShape.PIT_RADIUS * 1.2f) {
                return false;
            }
            if (shape.inPit(px, (int) Math.floor(shape.height(px, pz)) - 1, pz, r, shape.pitRadius(px / r, pz / r))) {
                return true;
            }
        }
        return false;
    }

    /** Whether another's rope comes too near this one's. */
    private boolean crosses(Lift o) {
        for (double s = 0; s < length; s += 8) {
            double x = x(s, 0) - o.topX;
            double z = z(s, 0) - o.topZ;
            double t = x * o.dirX + z * o.dirZ;
            if (t > -12 && t < o.length + 12 && Math.abs(-x * o.dirZ + z * o.dirX) < 14) {
                return true;
            }
        }
        return false;
    }

    /** Whether another lift's path runs over the platform on the lip. */
    private boolean onto(Road way) {
        for (int i = 0; i < way.x.length; i++) {
            double a = (way.x[i] - topX) * dirX + (way.z[i] - topZ) * dirZ;
            double b = -(way.x[i] - topX) * dirZ + (way.z[i] - topZ) * dirX;
            if (a > -13 && Math.abs(b) < 9) {
                return true;
            }
        }
        return false;
    }

    /** The back of the top platform, where its path ends. */
    boolean arriving(float x, float z) {
        double a = (x - topX) * dirX + (z - topZ) * dirZ;
        double b = -(x - topX) * dirZ + (z - topZ) * dirX;
        return a > -7.5 && a < 0 && Math.abs(b) < 5;
    }

    /** Whether a tree whose foot is here would be in the way of a station or of a car. */
    boolean clears(int x, int y, int z) {
        double a = (x - topX) * dirX + (z - topZ) * dirZ;
        double b = Math.abs(-(x - topX) * dirZ + (z - topZ) * dirX);
        if (a < -20 || a > length + 20 || b > 18) {
            return false;
        }
        double car = rope(a) - HANG;
        return Math.min(Math.abs(a), Math.abs(a - length)) < 18 && Math.abs(car - y) < 24 || b < 11 && y > car - 34 && y < car + 12;
    }

    // ------------------------------------------------------------------ the stations

    private static Site site(float x, float floor, float z, float wx, float wz, boolean top) {
        Plot p = new Plot(null, TownPlan.Age.PLANK, (int) x - ACROSS / 2, (int) z - ACROSS / 2, ACROSS, ACROSS, (int) floor, (int) floor, (int) floor, 0, -1);
        return new Site(p, (int) floor - 1 - ROOTS, 0, new Station(wx, wz, top).draw(), false);
    }

    /** A place on or over a platform: blocks towards the car, to the right, and up from the floor. */
    private interface Part {
        VoxelType at(float a, float b, float y);
    }

    private static final class Station {
        private final float wx;
        private final float wz;
        private final boolean top;
        private final Model m = new Model(ACROSS, ACROSS, ROOTS + 14);

        Station(float wx, float wz, boolean top) {
            this.wx = wx;
            this.wz = wz;
            this.top = top;
        }

        private void part(float a0, float b0, float y0, float a1, float b1, float y1, Part part) {
            for (int cy = Math.round((y0 + ROOTS) * 4); cy < Math.round((y1 + ROOTS) * 4); cy++) {
                for (int cz = 0; cz < ACROSS * 4; cz++) {
                    for (int cx = 0; cx < ACROSS * 4; cx++) {
                        float px = (cx + 0.5f) / 4 - ACROSS / 2f;
                        float pz = (cz + 0.5f) / 4 - ACROSS / 2f;
                        float a = px * wx + pz * wz;
                        float b = -px * wz + pz * wx;
                        if (a >= a0 && a < a1 && b >= b0 && b < b1) {
                            VoxelType type = part.at(a, b, (cy + 0.5f) / 4 - ROOTS);
                            if (type != null) {
                                m.set(cx, cy, cz, type);
                            }
                        }
                    }
                }
            }
        }

        private void box(float a0, float b0, float y0, float a1, float b1, float y1, VoxelType type) {
            part(a0, b0, y0, a1, b1, y1, (a, b, y) -> type);
        }

        private void beam(float a0, float b0, float y0, float a1, float b1, float y1, float thick, VoxelType type) {
            m.beam((a0 * wx - b0 * wz + ACROSS / 2f) * 4 - 0.5f, (y0 + ROOTS) * 4 - 0.5f, (a0 * wz + b0 * wx + ACROSS / 2f) * 4 - 0.5f,
                    (a1 * wx - b1 * wz + ACROSS / 2f) * 4 - 0.5f, (y1 + ROOTS) * 4 - 0.5f, (a1 * wz + b1 * wx + ACROSS / 2f) * 4 - 0.5f, thick * 4, type);
        }

        /** Something that glows, about half a block wide, with its middle there. */
        private void burn(Buildings.Flame what, float a, float b, float y) {
            int cx = Math.round((a * wx - b * wz + ACROSS / 2f) * 4);
            int cz = Math.round((a * wz + b * wx + ACROSS / 2f) * 4);
            int cy = Math.round((y + ROOTS) * 4);
            m.burn(what, cx - 1, cy - 1, cz - 1, cx, cy, cz);
        }

        Model draw() {
            // What holds it up: posts into the ground, and at the lip struts from the rock out to the edge.
            for (float b : new float[]{-5, 0, 5}) {
                for (float a : new float[]{-6, -1.5f}) {
                    beam(a, b, -ROOTS, a, b, -0.75f, 0.3f, VoxelType.TIMBER);
                }
                if (top) {
                    beam(-2, b, -8, EDGE - 0.4f, b, -0.8f, 0.3f, VoxelType.TIMBER);
                } else {
                    beam(EDGE - 0.4f, b, -ROOTS, EDGE - 0.4f, b, -0.75f, 0.3f, VoxelType.TIMBER);
                }
                beam(-6.3f, b, -0.75f, EDGE - 0.2f, b, -0.75f, 0.3f, VoxelType.TIMBER);
            }
            part(-6.5f, -5.5f, -0.5f, EDGE, 5.5f, 0, (a, b, y) -> Math.floorMod((int) Math.floor(a * 2) * 7 + (int) Math.floor(b / 3) * 3, 9) == 0 ? VoxelType.DEADWOOD : VoxelType.PLANK);
            steps();
            // The frame: a gallows at the edge and one behind, with a beam over each rope that carries it out past a waiting car.
            for (float b : new float[]{-5, 5}) {
                beam(EDGE - 0.4f, b, 0, EDGE - 0.4f, b, HANG + 1.4f, 0.3f, VoxelType.TIMBER);
                beam(-6, b, 0, -6, b, HANG + 1.4f, 0.3f, VoxelType.TIMBER);
                beam(-6, b, HANG + 1.4f, EDGE - 0.4f, b, HANG + 1.4f, 0.3f, VoxelType.TIMBER);
                beam(EDGE - 0.4f, b, HANG - 1, EDGE - 0.4f, b * 0.62f, HANG + 1.2f, 0.25f, VoxelType.TIMBER);
            }
            for (float a : new float[]{-6, EDGE - 0.4f}) {
                beam(a, -5, HANG + 1.4f, a, 5, HANG + 1.4f, 0.3f, VoxelType.TIMBER);
            }
            for (float b : new float[]{-SIDE, SIDE}) {
                beam(-6, b, HANG + 0.9f, LEVEL + 0.8f, b, HANG + 0.9f, 0.3f, VoxelType.TIMBER);
                beam(EDGE - 0.4f, b, HANG + 4, LEVEL, b, HANG + 1.1f, 0.13f, VoxelType.DEADWOOD);
                beam(EDGE - 0.4f, b, HANG + 1.4f, EDGE - 0.4f, b, HANG + 4, 0.25f, VoxelType.TIMBER);
                beam(LEVEL, b - 0.3f, HANG + 0.35f, LEVEL, b + 0.3f, HANG + 0.35f, 0.3f, VoxelType.IRON);
            }
            // The wheel lies flat under the roof, the capstan on its axle.
            part(CAPSTAN - 3, -3, HANG - 0.25f, CAPSTAN + 3, 3, HANG + 0.25f, (a, b, y) -> {
                double d = Math.hypot(a - CAPSTAN, b);
                return d > 2.25 && d < SIDE + 0.1 || d < 2.4 && (Math.abs(a - CAPSTAN) < 0.2 || Math.abs(b) < 0.2) ? VoxelType.IRON : null;
            });
            beam(CAPSTAN, 0, 0, CAPSTAN, 0, HANG + 1.4f, 0.4f, VoxelType.TIMBER);
            // Its bars are turned with the crew, and drawn with them.
            // Over the back half, a roof of split boards.
            part(-7.5f, -6.2f, HANG + 1.6f, EDGE - 1, 6.2f, HANG + 4.4f, (a, b, y) -> {
                float ridge = HANG + 4 - Math.abs(b) * 0.36f;
                return y < ridge && y > ridge - 0.5f ? Math.floorMod((int) Math.floor(b * 1.3f), 5) == 0 ? VoxelType.SHALE : VoxelType.SLATE : null;
            });
            // Rails, open where the cars wait and at the back.
            for (float b : new float[]{-5.3f, 5.3f}) {
                rail(-6, b, EDGE - 0.4f, b);
            }
            rail(EDGE - 0.2f, -0.7f, EDGE - 0.2f, 0.7f);
            rail(EDGE - 0.2f, 4.5f, EDGE - 0.2f, 5.3f);
            rail(EDGE - 0.2f, -5.3f, EDGE - 0.2f, -4.5f);
            rail(-6.2f, 2.4f, -6.2f, 5.3f);
            rail(-6.2f, -5.3f, -6.2f, -2.4f);
            stores();
            return m.finish();
        }

        private void rail(float a0, float b0, float a1, float b1) {
            // Wide enough that a slanting row of cubes has no gaps.
            for (float y : new float[]{0.5f, 1}) {
                box(Math.min(a0, a1) - 0.18f, Math.min(b0, b1) - 0.18f, y - 0.25f, Math.max(a0, a1) + 0.18f, Math.max(b0, b1) + 0.18f, y, VoxelType.TIMBER);
            }
            int n = Math.max(1, Math.round((float) Math.hypot(a1 - a0, b1 - b0) / 1.6f));
            for (int i = 0; i <= n; i++) {
                float a = a0 + (a1 - a0) * i / n;
                float b = b0 + (b1 - b0) * i / n;
                beam(a, b, 0, a, b, 1, 0.13f, VoxelType.TIMBER);
            }
        }

        /** Down off the back, as far as the ground, wherever that is; the path meets the top one level. */
        private void steps() {
            float wide = top ? 1.6f : 2.2f;
            part(-6.5f - 8, -wide, -9, -6.5f, wide, 0, (a, b, y) -> {
                float under = -(float) Math.floor((-6.5f - a) * 2) / 2 - 0.5f;
                return y < under && y > under - 1.5f ? y > under - 0.5f ? VoxelType.PLANK : VoxelType.TIMBER : null;
            });
        }

        /** What waits to go up or down, a bench, a lamp and a bell. */
        private void stores() {
            float s = top ? 1 : -1;
            crate(-5.4f, 4.2f * s, 0, 1.25f);
            crate(-3.9f, 4.4f * s, 0, 1);
            crate(-5.3f, 4.3f * s, 1.25f, 1);
            if (top) {
                part(-5.8f, -4.9f, 0, -4.4f, -3.4f, 1.25f, (a, b, y) -> s * b > 0 || Math.hypot(a + 5.1, b + 4.2) > 0.6 ? null
                        : y > 0.25 && y < 0.5 || y > 0.75 && y < 1 ? VoxelType.IRON : VoxelType.PLANK);
            } else {
                // Finds laid out to be packed, and the crate they go into.
                crate(-5.3f, 4.3f, 0, 1.25f);
                box(-3.6f, 4.75f, 0.5f, -3.35f, 5, 1, VoxelType.CRYSTAL);
                box(-2.9f, 4.9f, 0.5f, -2.4f, 5.2f, 0.75f, VoxelType.GOLD);
                box(-2, 4.8f, 0.5f, -1.75f, 5.05f, 0.75f, VoxelType.LAMP);
                burn(Buildings.Flame.KEPT, -1.9f, 4.9f, 0.65f);
                box(-1.6f, 4.9f, 0.5f, -1.3f, 5.1f, 1, VoxelType.CRYSTAL);
            }
            box(-4, -5 * s - 0.4f, 0.25f, -1, -5 * s + 0.4f, 0.5f, VoxelType.PLANK);
            box(-3.8f, -5 * s - 0.2f, 0, -3.5f, -5 * s + 0.2f, 0.25f, VoxelType.TIMBER);
            box(-1.5f, -5 * s - 0.2f, 0, -1.2f, -5 * s + 0.2f, 0.25f, VoxelType.TIMBER);
            for (float b : new float[]{-3.9f, 3.9f}) {
                box(EDGE - 0.6f, b - 0.25f, HANG - 1.3f, EDGE - 0.1f, b + 0.25f, HANG - 0.8f, VoxelType.LAMP);
                burn(Buildings.Flame.HANGING, EDGE - 0.35f, b, HANG - 1.05f);
                box(EDGE - 0.6f, b - 0.25f, HANG - 0.8f, EDGE - 0.1f, b + 0.25f, HANG - 0.55f, VoxelType.IRON);
                box(EDGE - 0.4f, b - 0.12f, HANG - 0.55f, EDGE - 0.15f, b + 0.13f, HANG + 1.2f, VoxelType.IRON);
            }
            // And one under the roof behind the capstan, for those who push at night.
            box(-5.75f, -0.25f, HANG - 1.6f, -5.25f, 0.25f, HANG - 1.1f, VoxelType.LAMP);
            burn(Buildings.Flame.HANGING, -5.5f, 0, HANG - 1.35f);
            box(-5.75f, -0.25f, HANG - 1.1f, -5.25f, 0.25f, HANG - 0.85f, VoxelType.IRON);
            box(-5.62f, -0.12f, HANG - 0.85f, -5.37f, 0.13f, HANG + 1.2f, VoxelType.IRON);
            box(-6, -0.12f, HANG + 0.95f, -5.37f, 0.13f, HANG + 1.2f, VoxelType.IRON);
            box(EDGE - 0.5f, -0.25f, 2.4f, EDGE, 0.25f, 2.9f, VoxelType.GOLD);
            beam(EDGE - 0.25f, 0, 2.9f, EDGE - 0.25f, 0, HANG + 1.2f, 0.18f, VoxelType.DEADWOOD);
            if (!top) {
                camp();
            }
        }

        /** Behind the lower one: canvas on poles to sleep under, and a fire. */
        private void camp() {
            part(-13, 3.4f, -9, -8, 8.4f, 3, (a, b, y) -> {
                float roof = 2.4f - (b - 3.4f) * 0.55f;
                return y < roof && y > roof - 0.3f ? VoxelType.CANVAS : null;
            });
            for (float a : new float[]{-12.8f, -8.2f}) {
                beam(a, 3.5f, -9, a, 3.5f, 2.3f, 0.15f, VoxelType.TIMBER);
                beam(a, 8.2f, -9, a, 8.2f, -0.3f, 0.15f, VoxelType.TIMBER);
            }
        }

        private void crate(float a0, float b0, float y0, float size) {
            float h = size / 2;
            part(a0 - h, b0 - h, y0, a0 + h, b0 + h, y0 + size, (a, b, y) -> {
                int edges = (Math.abs(a - a0) > h - 0.25f ? 1 : 0) + (Math.abs(b - b0) > h - 0.25f ? 1 : 0) + (Math.abs(y - y0 - h) > h - 0.25f ? 1 : 0);
                return edges > 1 ? VoxelType.TIMBER : VoxelType.PLANK;
            });
        }
    }
}
