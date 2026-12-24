package com.example.abyss.life;

import com.badlogic.gdx.utils.IntIntMap;
import com.example.abyss.lib.MinQueue;
import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Look.Held;
import com.example.abyss.life.Machines.Load;
import com.example.abyss.life.Walks.Route;
import com.example.abyss.model.FineModel;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.gen.island.TownMap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * What comes over the sea. A trading ship calls three times an hour: it is sighted far out, comes in under sail by deep water,
 * lies across the head of the jetty while its crew carries the cargo off, and goes out again the other way. Between calls the
 * jetty is empty. Where the water at the jetty is too narrow for it, it lies at anchor outside. Two small boats fish off the port. All of it goes by the simulation's hour ({@link Mover}), and people can
 * walk about on the decks.
 */
final class Ships {

    /** Seconds from one ship to the next, and how long one lies at the jetty. */
    static final double EVERY = 1200;
    private static final double MOORED = 300;
    private static final double SPEED = 5;
    /** Blocks over which it loses its way coming in, and gathers it going out. */
    private static final double SLOWING = 70;
    /** How far out it comes from, and is lost to sight. */
    private static final double OUT = 1100;

    /** Cubes: length, width, height, and from the keel up to the water. */
    private static final int LONG = 116;
    private static final int WIDE = 34;
    private static final int TALL = 108;
    private static final int DRAUGHT = 12;
    /** Cubes from the water to the deck: half a block over the jetty. */
    private static final int DECK = 10;
    private static final double DECK_Y = DECK / 4.0;

    private Ships() {
    }

    /** Adds the ships of a port; false if there is no way in for a big one. */
    static boolean launch(Cast cast, List<Mover> movers, long seed) {
        TownMap map = cast.map;
        IslandShape shape = new IslandShape(seed);
        boats(cast, movers, shape);
        Lane lane = Lane.find(cast, shape);
        if (lane == null) {
            cast.lost.add("ship: no deep water from the sea to the jetty");
            return false;
        }
        Ship ship = new Ship(lane);
        movers.add(ship);
        if (lane.atJetty) {
            movers.add(new Plank(ship));
        }
        crew(cast, movers, ship);
        return true;
    }

    /** How far the jetty goes on beyond the middle of its head in a direction, over the length of a ship across that. */
    private static double head(Cast cast, double ox, double oz) {
        double mx = cast.map.site.mooring().x() + 0.5;
        double mz = cast.map.site.mooring().z() + 0.5;
        double far = 0;
        for (double out = 0; out < 9; out += 0.25) {
            for (double side = -LONG / 8.0; side <= LONG / 8.0; side += 0.25) {
                double x = mx + ox * out - oz * side;
                double z = mz + oz * out + ox * side;
                for (double y = 0.1; y < 2.2; y += 0.5) {
                    if (isSolid(cast.walks.blocks.cube((int) Math.floor(x * 4), (int) Math.floor(y * 4), (int) Math.floor(z * 4)))) {
                        far = out + 0.25;
                    }
                }
            }
        }
        return far;
    }

    // ------------------------------------------------------------------ the way in and out

    /**
     * The way in to the berth and out from it, both past the head of the jetty in one direction. Where that leads nowhere, in
     * a narrow inlet, it backs out the way it came, and turns round {@code turn} blocks from the berth; that is below 0 otherwise.
     */
    private record Lane(Route in, Route out, double x, double z, double yaw, double jettyX, double jettyZ, boolean atJetty, double turn) {

        private static final int CELL = 8;
        /** Deep enough for the keel, and for some way round it. */
        private static final float DEEP = -5;
        /** Touching the bottom this often, it had better not come. */
        private static final double AGROUND = 12;
        /** Radians it can turn in a block of its way. */
        private static final double TIGHTEST = 0.05;
        /** Blocks it drifts on while it turns round. */
        private static final double TURNING = 50;

        /** Across the jetty's head, or at an angle to that where the water shoals along it; null where a ship can't get in at all. */
        static Lane find(Cast cast, IslandShape shape) {
            TownMap map = cast.map;
            double x = map.site.mooring().x() - map.site.quay().x();
            double z = map.site.mooring().z() - map.site.quay().z();
            Lane best = find(cast, shape, x, z, DEEP, true);
            // By a narrower way, sounded as it goes.
            return best != null ? best : find(cast, shape, x, z, -DRAUGHT / 4f - 1, false);
        }

        private static Lane find(Cast cast, IslandShape shape, double x, double z, float deep, boolean wide) {
            TownMap map = cast.map;
            double[] least = {AGROUND};
            Lane best = null;
            for (int k = 0; k < 9 && least[0] > 0; k++) {
                double a = Math.atan2(z, x) + Math.toRadians((k + 1) / 2 * (k % 2 == 0 ? 10 : -10));
                double ox = Math.cos(a);
                double oz = Math.sin(a);
                // Alongside the jetty's head, a step from it.
                double off = head(cast, ox, oz) + WIDE / 8.0 + 0.2;
                Lane l = berth(map, shape, map.site.mooring().x() + 0.5 + ox * off, map.site.mooring().z() + 0.5 + oz * off, ox, oz, true, least, deep, wide);
                best = l == null ? best : l;
            }
            // No room at the jetty: at anchor off it, as near as it gets, whichever way it can lie there.
            for (int off = 40; off <= 340 && best == null; off += 30) {
                for (int k = 0; k < 48 && best == null; k++) {
                    double a = Math.atan2(z, x) + Math.toRadians(k / 4 * 30);
                    double lies = Math.toRadians(k % 4 * 45);
                    best = berth(map, shape, map.site.mooring().x() + off * Math.cos(a), map.site.mooring().z() + off * Math.sin(a), Math.cos(lies), Math.sin(lies), false, least, deep, wide);
                }
            }
            return best;
        }

        /**
         * @param x       where it is to lie, and z
         * @param ox      square to the ship: out from the jetty, if it lies at that
         * @param least   how often the best one so far touches the bottom
         * @return one that does so less, or null
         */
        private static Lane berth(TownMap map, IslandShape shape, double x, double z, double ox, double oz, boolean atJetty, double[] least, float depth, boolean wide) {
            Search s = new Search(shape, x, z, depth, wide);
            Lane best = null;
            for (int side = -1; side <= 1; side += 2) {
                double yaw = Math.atan2(ox * side, -oz * side);
                double c = Math.cos(yaw);
                double n = Math.sin(yaw);
                boolean deep = true;
                for (double a = -LONG / 8.0; a <= LONG / 8.0; a += 3) {
                    deep &= shape.height((float) (x + c * a), (float) (z + n * a)) < -DRAUGHT / 4.0 - 0.3;
                }
                if (!deep) {
                    continue;
                }
                Route in = null;
                Route out = null;
                double inWorst = 1e9;
                double outWorst = 1e9;
                // Straight along the head until the last of the hull is clear of it, if there is room; and as rounded as goes.
                for (int ahead = 40; ahead >= 19; ahead -= 7) {
                    List<double[]> a = inWorst > 0 ? s.way(x - c * ahead, z - n * ahead) : null;
                    List<double[]> b = outWorst > 0 ? s.way(x + c * ahead, z + n * ahead) : null;
                    for (int passes = 60; passes > 3; passes /= 3) {
                        if (a != null && inWorst > 0) {
                            List<double[]> way = new ArrayList<>(a.reversed());
                            way.add(new double[]{x - c * 13, z - n * 13});
                            way.add(new double[]{x, z});
                            Route r = smooth(way, false, passes);
                            double worst = new Lane(r, r, x, z, yaw, ox, oz, false, -1).aground(false, shape, map);
                            if (worst < inWorst) {
                                inWorst = worst;
                                in = r;
                            }
                        }
                        if (b != null && outWorst > 0) {
                            List<double[]> way = new ArrayList<>(b);
                            way.addFirst(new double[]{x + c * 13, z + n * 13});
                            way.addFirst(new double[]{x, z});
                            Route r = smooth(way, true, passes);
                            double worst = new Lane(r, r, x, z, yaw, ox, oz, false, -1).aground(true, shape, map);
                            if (worst < outWorst) {
                                outWorst = worst;
                                out = r;
                            }
                        }
                    }
                }
                double worst = inWorst + outWorst;
                if (in != null && out != null && worst < least[0]) {
                    least[0] = worst;
                    best = new Lane(in, out, x, z, yaw, ox, oz, atJetty, -1);
                }
                if (in != null && inWorst + 1 < least[0]) {
                    double turn = new Lane(in, in, x, z, yaw, ox, oz, false, -1).room(shape);
                    if (turn > 0) {
                        least[0] = inWorst + 1;
                        best = new Lane(in, in, x, z, yaw, ox, oz, atJetty, turn);
                    }
                }
            }
            return best;
        }

        /** Rounds a way off, all but the stretch at the jetty. */
        private static Route smooth(List<double[]> points, boolean out, int passes) {
            int n = points.size();
            float[] x = new float[n];
            float[] z = new float[n];
            for (int i = 0; i < n; i++) {
                x[i] = (float) points.get(i)[0];
                z[i] = (float) points.get(i)[1];
            }
            for (int pass = 0; pass < passes; pass++) {
                float[] ax = x.clone();
                float[] az = z.clone();
                for (int i = out ? 3 : 1; i < (out ? n - 1 : n - 3); i++) {
                    x[i] = (ax[i - 1] + ax[i] * 2 + ax[i + 1]) / 4;
                    z[i] = (az[i - 1] + az[i] * 2 + az[i + 1]) / 4;
                }
            }
            return new Route(x, new float[n], z);
        }

        private static boolean inJetty(TownMap map, double x, double z) {
            double ax = map.site.quay().x() + 0.5;
            double az = map.site.quay().z() + 0.5;
            double dx = map.site.mooring().x() + 0.5 - ax;
            double dz = map.site.mooring().z() + 0.5 - az;
            double t = Math.clamp(((x - ax) * dx + (z - az) * dz) / Math.max(1, dx * dx + dz * dz), 0, 1);
            return Math.hypot(x - ax - dx * t, z - az - dz * t) < 3.4;
        }

        /** How far back along the way in there is first room to turn round; -1 for nowhere. */
        private double room(IslandShape shape) {
            double[] at = new double[4];
            for (double from = 40; from < in.length() - TURNING; from += 10) {
                boolean deep = true;
                for (double s = from; s <= from + TURNING && deep; s += 10) {
                    in.point(in.length() - s, at);
                    for (int k = 0; k < 16 && deep; k++) {
                        double r = k % 2 == 0 ? 15 : 8;
                        deep = shape.height((float) (at[0] + r * Math.cos(k * 0.393)), (float) (at[2] + r * Math.sin(k * 0.393))) < -DRAUGHT / 4.0 - 0.6;
                    }
                }
                if (deep) {
                    return from;
                }
            }
            return -1;
        }

        double length(boolean going) {
            return (going ? out : in).length();
        }

        /** How often the hull would touch the bottom or the jetty on a way, sounded along its middle and both sides every few blocks; and how often it would turn as no ship can. */
        private int aground(boolean going, IslandShape shape, TownMap map) {
            double[] at = new double[4];
            double far = (going ? out : in).length();
            int touches = 0;
            double last = yaw;
            for (double from = 0; from < far; from += from < 200 ? 3 : 9) {
                at(going, from, at);
                touches += Math.abs(Math.IEEEremainder(at[3] - last, 2 * Math.PI)) > TIGHTEST * (from < 200 ? 3 : 9) ? 3 : 0;
                last = at[3];
                double c = Math.cos(at[3]);
                double n = Math.sin(at[3]);
                for (int a = -14; a <= 14; a += 4) {
                    for (int b = -4; b <= 4; b += 4) {
                        double px = at[0] + c * a - n * b;
                        double pz = at[2] + n * a + c * b;
                        // Where it lies, it must not touch at all.
                        touches += shape.height((float) px, (float) pz) > -DRAUGHT / 4.0 - 0.6 || from < 60 && inJetty(map, px, pz) ? from == 0 ? 20 : 1 : 0;
                    }
                }
            }
            return touches;
        }

        /** Where on the way the ship is some blocks from the berth, coming or going. */
        void at(boolean going, double from, double[] at) {
            if (going && turn >= 0) {
                at(false, from, at);
                double t = Math.clamp((from - turn) / TURNING, 0, 1);
                at[3] += Math.PI * t * t * (3 - 2 * t);
                return;
            }
            Route r = going ? out : in;
            // Between where the bow and the stern are, so it turns as a ship does.
            double s = going ? from : r.length() - from;
            r.point(Math.min(r.length(), s + 11), at);
            double bx = at[0];
            double bz = at[2];
            if (!going && from < 11) {
                bx = x + Math.cos(yaw) * (11 - from);
                bz = z + Math.sin(yaw) * (11 - from);
            }
            r.point(Math.max(0, s - 11), at);
            double sx = at[0];
            double sz = at[2];
            if (going && from < 11) {
                sx = x - Math.cos(yaw) * (11 - from);
                sz = z - Math.sin(yaw) * (11 - from);
            }
            r.point(s, at);
            at[3] = Math.atan2(bz - sz, bx - sx);
        }
    }

    /** Ways over deep water out to the open sea, on a grid. */
    private static final class Search {
        private final IslandShape shape;
        private final double x0;
        private final double z0;
        private final double far;
        /** The least depth to go by, and whether it must be that deep all round too. */
        private final float deep;
        private final boolean wide;
        private final Map<Long, List<double[]>> ways = new HashMap<>();
        /** The squares come by so far, numbered; and of each by its number, where it is, how deep, how dear, and how it was got to. */
        private final IntIntMap cells = new IntIntMap(1 << 14);
        private long[] keys = new long[1 << 14];
        private float[] depths = new float[1 << 14];
        private double[] prices = new double[1 << 14];
        private double[] costs = new double[1 << 14];
        private int[] before = new int[1 << 14];

        Search(IslandShape shape, double x, double z, float deep, boolean wide) {
            this.deep = deep;
            this.wide = wide;
            this.shape = shape;
            x0 = x;
            z0 = z;
            far = OUT;
        }

        /** The number of a square; they are never as many as 32,768 squares from the berth. */
        private int cell(int i, int j) {
            int key = i << 16 | j & 0xFFFF;
            int n = cells.get(key, -1);
            if (n < 0) {
                n = cells.size;
                cells.put(key, n);
                if (n == keys.length) {
                    keys = Arrays.copyOf(keys, n * 2);
                    depths = Arrays.copyOf(depths, n * 2);
                    prices = Arrays.copyOf(prices, n * 2);
                    costs = Arrays.copyOf(costs, n * 2);
                    before = Arrays.copyOf(before, n * 2);
                }
                keys[n] = key(i, j);
                depths[n] = Float.NaN;
                prices[n] = Double.NaN;
                costs[n] = Double.POSITIVE_INFINITY;
            }
            return n;
        }

        private float height(int cell) {
            float h = depths[cell];
            if (Float.isNaN(h)) {
                h = shape.height((float) (x0 + (int) (keys[cell] >> 32) * Lane.CELL), (float) (z0 + (int) keys[cell] * Lane.CELL));
                depths[cell] = h;
            }
            return h;
        }

        private double price(int cell) {
            double p = prices[cell];
            if (Double.isNaN(p)) {
                p = cost((int) (keys[cell] >> 32), (int) keys[cell]);
                prices[cell] = p;
            }
            return p;
        }

        /** The dearer the shallower it is around; infinite where it would run aground. */
        private double cost(int i, int j) {
            float here = height(cell(i, j));
            float worst = here;
            for (int k = 0; k < 4; k++) {
                worst = Math.max(worst, height(cell(i + (k == 0 ? 1 : k == 1 ? -1 : 0), j + (k == 2 ? 1 : k == 3 ? -1 : 0))));
            }
            return (wide ? worst : here) > deep ? Double.POSITIVE_INFINITY : 1 + 4 * Math.max(0, 1 + worst / 30.0);
        }

        /** From a place out to where the sea is open all round; null if there is no way. */
        List<double[]> way(double x, double z) {
            int si = (int) Math.round((x - x0) / Lane.CELL);
            int sj = (int) Math.round((z - z0) / Lane.CELL);
            // The way in on one side of the berth is the way out on the other.
            List<double[]> cells = ways.computeIfAbsent(key(si, sj), k -> search(si, sj));
            if (cells.isEmpty()) {
                return null;
            }
            List<double[]> out = new ArrayList<>(cells);
            out.set(0, new double[]{x, z});
            return out;
        }

        /** The middles of the squares on the way out from one; empty if there is none. */
        private List<double[]> search(int si, int sj) {
            Arrays.fill(costs, 0, cells.size, Double.POSITIVE_INFINITY);
            MinQueue open = new MinQueue();
            int start = cell(si, sj);
            costs[start] = 0;
            before[start] = -1;
            open.add(0, start);
            int limit = 90_000;
            while (!open.isEmpty() && limit-- > 0) {
                int at = (int) open.poll();
                double sofar = open.cost();
                if (sofar > costs[at]) {
                    continue;
                }
                int i = (int) (keys[at] >> 32);
                int j = (int) keys[at];
                double px = x0 + i * Lane.CELL;
                double pz = z0 + j * Lane.CELL;
                double off = Math.hypot(px - x0, pz - z0);
                if (off > far && Math.hypot(px, pz) > Math.hypot(x0, z0) + far * 0.5) {
                    List<double[]> out = new ArrayList<>();
                    for (int k = at; k >= 0; k = before[k]) {
                        out.add(new double[]{x0 + (int) (keys[k] >> 32) * Lane.CELL, z0 + (int) keys[k] * Lane.CELL});
                    }
                    return out.reversed();
                }
                for (int di = -1; di <= 1; di++) {
                    for (int dj = -1; dj <= 1; dj++) {
                        if (di == 0 && dj == 0) {
                            continue;
                        }
                        int to = cell(i + di, j + dj);
                        double c = price(to);
                        // Near the berth it has been sounded already.
                        if (Double.isInfinite(c) && off > 40) {
                            continue;
                        }
                        c = Double.isInfinite(c) ? height(to) < -3.5f ? 30 : Double.POSITIVE_INFINITY : c;
                        double next = sofar + c * (di != 0 && dj != 0 ? 1.414 : 1);
                        if (next < costs[to]) {
                            costs[to] = next;
                            before[to] = at;
                            open.add(next, to);
                        }
                    }
                }
            }
            return List.of();
        }

        private static long key(int i, int j) {
            return (long) i << 32 | j & 0xFFFFFFFFL;
        }
    }

    // ------------------------------------------------------------------ the ship

    static final class Ship extends Mover {
        private static FineModel sailing;
        private static FineModel furled;
        final Lane lane;
        private final double coming;
        private final double going;
        private final double[] at = new double[4];

        Ship(Lane lane) {
            super(model(true), LONG / 2f, DRAUGHT, WIDE / 2f);
            model(false);
            this.lane = lane;
            coming = secs(lane.length(false));
            going = secs(lane.length(true));
        }

        private static double secs(double far) {
            return (far - SLOWING) / SPEED + 2 * SLOWING / SPEED;
        }

        /** On which side of it the jetty is: 1 to starboard. */
        int side() {
            return lane.jettyX * Math.sin(lane.yaw) - lane.jettyZ * Math.cos(lane.yaw) > 0 ? 1 : -1;
        }

        /** Seconds since it was made fast at the jetty, this time round: below 0 while it comes in. The hour's first is there after ten minutes. */
        double moored(double seconds) {
            double t = (seconds - EVERY / 2) % EVERY;
            t = t < 0 ? t + EVERY : t;
            return t > MOORED + going + 1 ? t - EVERY : t;
        }

        @Override
        void at(double seconds, Pose out) {
            double t = moored(seconds);
            out.gone = t < -coming || t > MOORED + going;
            out.x = lane.x;
            out.z = lane.z;
            out.y = 0;
            out.yaw = lane.yaw;
            boolean still = t >= 0 && t <= MOORED;
            out.model = t > -14 && t < MOORED + 4 ? furled : sailing;
            if (still || out.gone) {
                return;
            }
            double u = t < 0 ? -t : t - MOORED;
            double slow = 2 * SLOWING / SPEED;
            double far = u < slow ? SLOWING * (u / slow) * (u / slow) : SLOWING + (u - slow) * SPEED;
            lane.at(t > 0, far, at);
            if (t > 0 && lane.turn >= 0 && far < lane.turn + Lane.TURNING * 0.7) {
                out.model = furled; // warped out backwards
            }
            out.x = at[0];
            out.z = at[2];
            out.yaw = at[3];
            out.y = 0.12 * Math.sin(seconds * 0.9) * Math.min(1, far / 60);
        }

        private static FineModel model(boolean sails) {
            if (sails ? sailing != null : furled != null) {
                return sails ? sailing : furled;
            }
            FineModel m = build(sails);
            if (sails) {
                sailing = m;
            } else {
                furled = m;
            }
            return m;
        }

        /** Half the hull's width at a place along it, at a height from the keel, in cubes. */
        private static float half(int x, int y) {
            float t = (x + 0.5f) / LONG;
            // Full amidships, fine forward, a flat stern.
            float shape = t > 0.6f ? (float) Math.sqrt(Math.max(0, 1 - Math.pow((t - 0.6f) / 0.4f, 2.2))) : t < 0.15f ? 0.8f + 0.2f * t / 0.15f : 1;
            float side = Math.min(1, (float) Math.pow((y + 1.5f) / (DRAUGHT + 3f), 0.5));
            float keel = t > 0.8f ? (t - 0.8f) * 60 : t < 0.08f ? (0.08f - t) * 80 : 0;
            return y < keel ? 0 : shape * side * (WIDE / 2f - 0.5f);
        }

        private static FineModel build(boolean sails) {
            FineModel.Builder b = FineModel.builderInCubes(sails ? "ship under sail" : "ship", LONG, TALL, WIDE);
            int deck = DRAUGHT + DECK;
            int rail = deck + 4;
            float mid = WIDE / 2f;
            int waist0 = LONG / 2 - 5;
            int waist1 = LONG / 2 + 5;
            int aft = 30;
            int fore = 92;
            for (int x = 0; x < LONG; x++) {
                // A raised deck at the stern, a low one at the bow.
                int floor = x < aft ? deck + 8 : x >= fore ? deck + 4 : deck;
                int top = floor + 4;
                for (int y = 0; y <= top; y++) {
                    float h = half(x, Math.min(y, deck));
                    if (h <= 0.4f) {
                        continue;
                    }
                    int z0 = Math.round(mid - h);
                    int z1 = Math.round(mid + h);
                    boolean gap = x >= waist0 && x < waist1 && y >= deck;
                    if (y < floor - 1) {
                        // The shell, two cubes thick, and all of it at the ends.
                        var skin = y == deck - 1 || y == deck - 5 ? TIMBER : y < DRAUGHT + 1 ? SHALE : (x / 9 + y / 2) % 5 == 0 ? DEADWOOD : PLANK;
                        b.box(x, y, z0, x + 1, y + 1, Math.min(z1, z0 + 2), skin).box(x, y, Math.max(z0, z1 - 2), x + 1, y + 1, z1, skin);
                        if (half(x + 1, Math.min(y, deck)) < 1 || x < 2 || x == aft - 1 && y >= deck || y < 2) {
                            b.box(x, y, z0, x + 1, y + 1, z1, skin);
                        }
                    } else if (y == floor - 1) {
                        b.box(x, y, z0, x + 1, y + 1, z1, x % 7 == 0 ? DEADWOOD : PLANK);
                        b.box(x, y, z0, x + 1, y + 1, z0 + 1, TIMBER).box(x, y, z1 - 1, x + 1, y + 1, z1, TIMBER);
                    } else if (!gap && (y == top - 1 || y == top || x % 6 == 0)) {
                        b.box(x, y, z0, x + 1, y + 1, z0 + 1, y >= top - 1 ? TIMBER : PLANK).box(x, y, z1 - 1, x + 1, y + 1, z1, y >= top - 1 ? TIMBER : PLANK);
                        if (x < 1 || half(x + 1, deck) < 1) {
                            b.box(x, y, z0, x + 1, y + 1, z1, TIMBER);
                        }
                    }
                }
            }
            // The cabin's front under the stern deck: a door, two panes, and steps up on one side.
            b.box(aft, deck, 5, aft + 1, deck + 7, WIDE - 5, PLANK).box(aft, deck, 15, aft + 1, deck + 7, 19, TIMBER).box(aft, deck + 3, 8, aft + 1, deck + 6, 11, GLASS)
                    .box(aft, deck + 3, 23, aft + 1, deck + 6, 26, GLASS);
            for (int k = 0; k < 8; k++) {
                b.box(aft + 1 + k, deck, 2, aft + 2 + k, deck + 8 - k, 7, TIMBER);
                if (k < 4) {
                    b.box(fore - 1 - k, deck, WIDE - 8, fore - k, deck + 4 - k, WIDE - 4, TIMBER);
                }
            }
            b.box(aft - 2, deck + 8, 2, aft, deck + 13, 7, AIR).box(fore, deck + 4, WIDE - 8, fore + 1, deck + 9, WIDE - 4, AIR);
            // The stern's lamps and windows, and the wheel.
            b.box(0, deck + 2, 9, 1, deck + 6, 13, GLASS).box(0, deck + 2, 21, 1, deck + 6, 25, GLASS).box(0, deck + 13, 16, 1, deck + 16, 18, LAMP);
            b.box(12, deck + 8, 15, 14, deck + 12, 19, TIMBER);
            for (int k = 0; k < 40; k++) {
                double a = k * Math.PI / 20;
                b.box(14, (int) Math.round(deck + 13 + 3 * Math.sin(a)), (int) Math.round(16.5 + 3 * Math.cos(a)), 15, (int) Math.round(deck + 13 + 3 * Math.sin(a)) + 1,
                        (int) Math.round(16.5 + 3 * Math.cos(a)) + 1, WOOD);
            }
            // The hatch, and what is stowed on deck.
            b.box(62, deck, 12, 74, deck + 2, 22, TIMBER).box(63, deck + 1, 13, 73, deck + 2, 21, AIR).box(63, deck, 13, 73, deck + 1, 21, CANVAS);
            Machines.crate(b, 78, deck, 24, 4);
            Machines.crate(b, 78, deck, 5, 5);
            b.box(83, deck, 6, 87, deck + 4, 10, PLANK).box(83, deck + 1, 6, 87, deck + 2, 10, IRON).box(39, deck, 25, 44, deck + 3, 30, CANVAS);
            // Masts, yards, shrouds; a spar over the bow.
            mast(b, 52, deck, TALL - 4, 30, sails, true);
            mast(b, 84, deck, TALL - 16, 26, sails, true);
            mast(b, 18, deck + 8, TALL - 30, 20, sails, false);
            Machines.line(b, LONG - 12, deck + 5, WIDE / 2, LONG - 1, deck + 12, WIDE / 2, TIMBER);
            Machines.line(b, LONG - 1, deck + 12, WIDE / 2, 84, TALL - 24, WIDE / 2, DEADWOOD);
            b.box(46, TALL - 3, WIDE / 2, 52, TALL, WIDE / 2 + 1, CLOTH);
            return b.build();
        }

        private static void mast(FineModel.Builder b, int x, int from, int to, int yard, boolean sails, boolean square) {
            int c = WIDE / 2;
            b.box(x, from, c - 1, x + 2, to, c + 1, TIMBER);
            for (int s = -1; s <= 1; s += 2) {
                for (int k = 0; k < 3; k++) {
                    Machines.line(b, x - 4 + k * 4, from + 4, c + s * (c - 2), x, to - 14, c, DEADWOOD);
                }
            }
            int[] heights = {from + (to - from) * 46 / 100, to - 6};
            if (!square) {
                heights = new int[]{to - 5};
            }
            for (int i = 0; i < heights.length; i++) {
                int y = heights[i];
                int half = (i == 0 ? yard : yard * 7 / 10) / 2 + 2;
                b.box(x + 2, y, c - half, x + 3, y + 1, c + half, TIMBER);
                int foot = i == 0 ? from + 10 : heights[0] + 3;
                if (!sails) {
                    // Rolled up along the yard.
                    b.box(x + 2, y - 2, c - half + 1, x + 4, y, c + half - 1, CANVAS);
                    continue;
                }
                for (int k = foot; k < y; k++) {
                    // Full of wind: fuller half way down.
                    double t = (y - k) / (double) (y - foot);
                    for (int z = c - half + 1; z < c + half - 1; z++) {
                        double u = (z + 0.5 - c) / half;
                        int belly = (int) Math.round(6 * Math.sin(Math.PI * Math.min(1, t * 0.9 + 0.05)) * (1 - u * u));
                        b.box(x + 3 + belly, k, z, x + 4 + belly, k + 1, z + 1, i == 0 && square && Math.hypot(z - c, k - (foot + y) / 2.0) < 5 ? CLOTH : CANVAS);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ who sails it

    /** Where something on a deck is: blocks forward from the ship's middle, to its starboard side, and up from the water. */
    private static Person.Doings aboard(Mover ship, Timeline on, double offset) {
        Mover.Pose pose = new Mover.Pose();
        return (t, out) -> {
            on.at(t + offset, out);
            ride(ship, pose, t, out);
        };
    }

    private static void ride(Mover ship, Mover.Pose pose, double t, Timeline.Moment out) {
        ship.at(hour(t), pose);
        double c = Math.cos(pose.yaw);
        double s = Math.sin(pose.yaw);
        double x = pose.x + out.x * c - out.z * s;
        out.z = pose.z + out.x * s + out.z * c;
        out.x = x;
        out.y += pose.gone ? -1e6 : pose.y;
        out.yaw += pose.yaw;
    }

    private static double hour(double t) {
        double h = t % 3600;
        return h < 0 ? h + 3600 : h;
    }

    private static void crew(Cast cast, List<Mover> movers, Ship ship) {
        double high = DECK_Y + 2;
        cast.minding("captain", Looks.captain(), aboard(ship, Timeline.builder().stay(-10.2, high, 0, 0, Doing.CRANK, null, 5).stay(-10.2, high, 0, 0.2, Doing.LOOK_OUT, null, 14)
                .stay(-10.2, high, 0, -0.4, Doing.STAND, null, 9).build(), 0));
        cast.minding("sailor", Looks.sailor(cast.dice()), aboard(ship, Timeline.builder().stay(10.5, DECK_Y + 1, 1, 0.1, Doing.LOOK_OUT, null, 20).stay(10.5, DECK_Y + 1, 1, 2, Doing.STAND, null, 7).build(), 0));
        Route fro = Route.path(new float[]{-5, 4.6f}, new float[]{(float) DECK_Y, (float) DECK_Y}, new float[]{2.2f, 2.2f}, false, 0);
        Route to = Route.path(new float[]{-5, 4.6f}, new float[]{(float) DECK_Y, (float) DECK_Y}, new float[]{2.2f, 2.2f}, true, 0);
        cast.minding("sailor", Looks.sailor(cast.dice()), aboard(ship, Timeline.builder().stay(-5, DECK_Y, 2.2, 1.6, Doing.HAUL, null, 9).walk(fro, 1.2f, null).stay(4.6, DECK_Y, 2.2, 1.4, Doing.SWEEP, Held.BROOM, 14)
                .walk(to, 1.2f, null).build(), 3));

        // The jetty is on one side: that is where the way off is. Seen from the ship, in blocks forward and to starboard.
        double c = Math.cos(ship.lane.yaw);
        double s = Math.sin(ship.lane.yaw);
        int side = ship.side();
        double jetty = 2;
        double round = (MOORED - 30) / EACH;
        Stores.Pile[] landed = new Stores.Pile[2];
        Stores.Pile out = null;
        double[] first = new double[2];
        for (int k = 0; k < 2; k++) {
            Held load = k == 0 ? Held.CRATE : Held.SACK;
            // From the hatch over the side to a stack at the jetty's end and back, as long as she lies there.
            double from = 2.6 - k * 0.2;
            double away = side * (WIDE / 8.0 + 3.3);
            double px = k == 0 ? 1.7 : -1.7;
            double wait = 12 + k * 9;
            Timeline.Builder t = Timeline.builder();
            float plank = 0.45f - k * 0.7f;
            float[] wx = {(float) from, plank, plank, plank, (float) px};
            float[] wy = {(float) DECK_Y, (float) DECK_Y, (float) DECK_Y, (float) jetty, (float) jetty};
            float[] wz = {side * 1.2f, side * (WIDE / 8f - 0.6f), side * (WIDE / 8f + 0.9f), side * (WIDE / 8f + 1.8f), (float) away};
            Route off = Route.path(wx, wy, wz, false, 0);
            Route on = Route.path(wx, wy, wz, true, 0);
            double yaw = Math.PI / 2 * side;
            for (int n = 0; n < EACH; n++) {
                // What goes out is taken aboard with the last of what comes in.
                boolean takes = k == 0 && n == EACH - 2;
                t.hand(from, DECK_Y, side * 1.2, -0.3, null, load, 1.6).walk(off, 1.2f, load).hand(px, jetty, away, yaw, load, null, 1.4);
                if (takes) {
                    t.hand(px, jetty, away, yaw - 0.8 * side, null, Held.CASE, 1.4).walk(on, 1.1f, Held.CASE).hand(from, DECK_Y, side * 1.2, -0.3, Held.CASE, null, 1.6);
                } else {
                    t.walk(on, 1.35f, null);
                }
                t.stay(from, DECK_Y, side * 1.2, -0.3, Doing.STAND, null, Math.max(0.5, round * (n + 1) - t.length()));
            }
            Timeline work = t.build();
            Timeline rest = Timeline.builder().stay(from, DECK_Y, side * 1.2, side * 1.2, Doing.TALK, null, 7).stay(from, DECK_Y, side * 1.2, -0.3, Doing.STAND, null, 11).build();
            Mover.Pose pose = new Mover.Pose();
            cast.minding("sailor", Looks.sailor(cast.dice()), (w, at) -> {
                double m = ship.moored(hour(w)) - wait;
                if (ship.lane.atJetty && m >= 0 && m < work.length) {
                    work.at(m, at);
                } else {
                    rest.at(w, at);
                }
                ride(ship, pose, w, at);
            });
            if (!ship.lane.atJetty) {
                continue;
            }
            // What they put down, until somebody carries it off; and what stands there to go aboard.
            // Where the most of it is over the boards: the ship may lie at an angle to them.
            double at = px;
            int most = -1;
            for (double a = 1; a > 0.7; a -= 0.08) {
                int over = 0;
                for (int n = 0; n < 25; n++) {
                    double lx = px * a + (n % 5 - 2) * (k == 0 ? 0.45 : 0.28);
                    double lz = away + side * (1.25 + (n / 5 - 2) * 0.5);
                    over += cast.solid(ship.lane.x + lx * c - lz * s, (int) jetty * 4 - 1, ship.lane.z + lx * s + lz * c) ? 1 : 0;
                }
                if (over > most) {
                    most = over;
                    at = px * a;
                }
            }
            landed[k] = pile(movers, ship, load, at, away + side * 1.25, away + side * 2.75, k == 0 ? 2 : 1, k == 0 ? 2 : 3, EACH);
            if (k == 0) {
                out = pile(movers, ship, Held.CASE, 0.1, away + side * 0.7, away + side * 2.3, 1, 2, 4);
            }
            first[k] = EVERY / 2 + wait + work.when(load, null, 0);
            for (Stock.Hand h : work.hands()) {
                double x = ship.lane.x + h.x() * c - h.z() * s;
                double z = ship.lane.z + h.x() * s + h.z() * c;
                for (double time = EVERY / 2 + wait + h.time(); time < Clock.DAY + EVERY / 2; time += EVERY) {
                    cast.hand(new Stock.Hand(time % Clock.DAY, x, h.y(), z, h.from(), h.to()));
                }
            }
        }
        if (ship.lane.atJetty) {
            cast.berth = new Trade.Berth(landed[0], landed[1], out, first[0], EVERY);
        }
    }

    /** How many of each kind of thing a ship brings. */
    private static final int EACH = 7;

    /** A pile on the jetty: blocks along the ship from its middle, and across from it, where it lies and where the dockers stand. */
    private static Stores.Pile pile(List<Mover> movers, Ship ship, Held what, double along, double off, double stand, int across, int deep, int most) {
        double c = Math.cos(ship.lane.yaw);
        double s = Math.sin(ship.lane.yaw);
        Stores.Pile p = new Stores.Pile(what, ship.lane.x + along * c - off * s, 2, ship.lane.z + along * s + off * c, ship.lane.x + along * c - stand * s, 2, ship.lane.z + along * s + stand * c);
        movers.add(new Stock(what, p.x(), p.y(), p.z(), ship.lane.yaw, across, deep, most));
        return p;
    }

    /** The way off a ship while it lies at the jetty: from its deck to the boards, a step in the middle. */
    private static final class Plank extends Mover {
        private static final FineModel MODEL = FineModel.builderInCubes("gangplank", 8, 3, 12).box(0, 1, 0, 8, 3, 6, PLANK).box(0, 0, 6, 8, 2, 12, PLANK).box(0, 2, 5, 8, 3, 6, TIMBER).build();
        private final Ship ship;

        Plank(Ship ship) {
            super(MODEL, 4, 1, 0);
            this.ship = ship;
        }

        @Override
        void at(double seconds, Pose out) {
            double t = ship.moored(seconds);
            int side = ship.side();
            double c = Math.cos(ship.lane.yaw);
            double s = Math.sin(ship.lane.yaw);
            double off = side * (WIDE / 8.0 - 0.5);
            out.x = ship.lane.x + 0.1 * c - off * s;
            out.y = 2;
            out.z = ship.lane.z + 0.1 * s + off * c;
            out.yaw = ship.lane.yaw + (side > 0 ? 0 : Math.PI);
            out.model = MODEL;
            out.gone = t < 2 || t > MOORED - 2;
        }
    }

    // ------------------------------------------------------------------ small boats

    /** A small one under a brown sail, with two in it, that goes slowly round a stretch of water and lies there to fish. */
    static final class Boat extends Mover {
        private static final FineModel MODEL = build();
        private final double cx;
        private final double cz;
        private final double r;
        private final double rounds;

        Boat(double cx, double cz, double r, int rounds) {
            super(MODEL, 14, 3, 5.5f);
            this.cx = cx;
            this.cz = cz;
            this.r = r;
            this.rounds = rounds;
        }

        private static FineModel build() {
            FineModel.Builder b = FineModel.builderInCubes("boat", 28, 36, 11);
            for (int x = 0; x < 28; x++) {
                float t = (x + 0.5f) / 28;
                float shape = t > 0.55f ? (float) Math.sqrt(Math.max(0, 1 - Math.pow((t - 0.55f) / 0.45f, 2.4))) : t < 0.12f ? 0.8f : 1;
                for (int y = 0; y < 9; y++) {
                    float h = shape * 5.3f * Math.min(1, (y + 1.6f) / 4);
                    int z0 = Math.round(5.5f - h);
                    int z1 = Math.round(5.5f + h);
                    if (h > 0.5f && y >= (t > 0.85f ? 2 : 0)) {
                        // Its floor is well over the water, or the sea would stand in it.
                        if (y < 5) {
                            b.box(x, y, z0, x + 1, y + 1, z1, y == 4 ? PLANK : TIMBER);
                        } else {
                            b.box(x, y, z0, x + 1, y + 1, z0 + 1, y == 8 ? TIMBER : PLANK).box(x, y, z1 - 1, x + 1, y + 1, z1, y == 8 ? TIMBER : PLANK);
                            if (x == 0 || x == 27) {
                                b.box(x, y, z0, x + 1, y + 1, z1, PLANK);
                            }
                        }
                    }
                }
            }
            b.box(5, 6, 1, 7, 7, 10, PLANK).box(19, 6, 2, 21, 7, 9, PLANK).box(15, 5, 5, 16, 34, 6, TIMBER);
            // A tall sail, brown from the bark it is steeped in.
            for (int y = 13; y < 34; y++) {
                int n = (34 - y) / 2 + 1;
                b.box(15 - n, y, 6, 15, y + 1, 7, y % 7 == 0 ? TILE : OCHRE);
            }
            Machines.line(b, 26, 9, 5, 15, 33, 5, DEADWOOD);
            b.box(9, 5, 3, 12, 7, 7, THATCH);
            return b.build();
        }

        @Override
        void at(double seconds, Pose out) {
            // Slowest where they fish: at both ends of their round.
            double a = seconds / 3600 * rounds * 2 * Math.PI;
            double b = a + 0.45 * Math.sin(2 * a);
            out.x = cx + r * Math.cos(b);
            out.z = cz + r * 0.7 * Math.sin(b);
            out.y = 0.07 * Math.sin(seconds * 2 * Math.PI / 4.5 + cx);
            out.yaw = Math.atan2(0.7 * Math.cos(b), -Math.sin(b));
            out.model = MODEL;
            out.gone = false;
        }
    }

    private static void boats(Cast cast, List<Mover> movers, IslandShape shape) {
        double mx = cast.map.site.mooring().x();
        double mz = cast.map.site.mooring().z();
        double base = Math.atan2(mz - cast.map.site.quay().z(), mx - cast.map.site.quay().x());
        int made = 0;
        for (double far = 90; far < 260 && made < 2; far += 25) {
            for (double turn : new double[]{0.7, -0.7, 1.1, -1.1, 0.35, -0.35}) {
                double x = mx + Math.cos(base + turn) * far;
                double z = mz + Math.sin(base + turn) * far;
                double r = 26 + made * 8;
                boolean deep = made < 2;
                for (int k = 0; k < 48 && deep; k++) {
                    double wide = r + 4 - k % 3 * 4;
                    deep = shape.height((float) (x + wide * Math.cos(k * 0.131)), (float) (z + wide * 0.7 * Math.sin(k * 0.131))) < -2.5f;
                }
                int one = made;
                if (!deep || movers.stream().anyMatch(m -> m instanceof Boat b && Math.hypot(b.cx - x, b.cz - z) < 80 + one * 10)) {
                    continue;
                }
                Boat boat = new Boat(x, z, r, made == 0 ? 12 : 10);
                movers.add(boat);
                double floor = 0.5;
                double thwart = -1.75 - Actor.BACK;
                cast.minding("boatman", Looks.fisher(cast.dice()), aboard(boat, Timeline.builder().stay(thwart, floor, 0, 0, Doing.SIT, null, 14).stay(thwart, floor, 0, 0, Doing.MEND, null, 9).build(), made * 5));
                cast.minding("boatman", Looks.fisher(cast.dice()), aboard(boat, Timeline.builder().stay(1.7, floor, 0.3, 1.5, Doing.FISH, Held.ROD, 40).stay(1.7, floor, 0.3, 0.2, Doing.LIFT, null, 2.6).build(), made * 9));
                made++;
            }
        }
    }}
