package com.example.abyss.world.gen.island;

import com.example.abyss.lib.MinQueue;
import com.example.abyss.world.gen.island.IslandSites.Spot;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The path between the town and the port, for people on foot, with loads on their backs or pulling a cart, from the end of one's street to the other's. {@link IslandSites}
 * says roughly where it goes; within {@value #ASIDE} blocks of that it is looked for again in finer steps,
 * paying for steepness and for sharp turns, so that where the ground is too steep to go straight up it
 * climbs in switchbacks. Then it is given a height all along: gentle enough to pull a cart up if it can be, as
 * little as possible in cuttings and on banks. Where that still leaves much to dig or to fill, the way is
 * looked for again round those places, a few times; it goes on a bridge over streams and what
 * gaps remain, and through a crest in a tunnel.
 * <p>
 * Its ground is a {@link TownGround} for every tile of {@value #TILE} blocks it touches. Read-only once made.
 */
final class Road implements Serializable {

    static final int WIDTH = 3;
    static final int TILE = 128;
    /** How far it may stray from the rough way. */
    static final int ASIDE = 88;
    /** The most it climbs a block: the first of these with which it needs no long, tall bridges. */
    private static final float[] STEEPEST = {0.3f, 0.38f, 0.46f};
    /** How far a tile looks past its edges, for the banks of what lies there. */
    static final int MARGIN = 14;

    private static final int CELL = 6;
    /** A gradient that doubles the cost, and one past which it costs far more. */
    private static final double EASY = 0.1;
    private static final double STEEP = 0.18;

    /** The highest bank and the deepest cutting there should be; above a bank that high it is a bridge. */
    private static final float BANK = 4f;
    private static final float CUTTING = 5f;
    /** Deeper below the ground than this it is a tunnel. */
    private static final float TUNNEL = 7f;
    /** The longest tunnel dug to save a climb, in blocks. */
    private static final int CREST = 36;
    /** What earthworks a gentler path is worth (see {@link #earthworks}). */
    private static final double WORTH = 3000;
    /** Times the way is looked for, for each steepness. */
    private static final int TRIES = 3;

    /** Ground the road keeps off. */
    interface Taken {
        boolean at(int x, int z);
    }

    /** Corners of its middle line, and a point every block or so along it with the surface's height there. */
    List<Spot> path;
    float[] x;
    float[] z;
    float[] surface;
    boolean[] bridge;
    boolean[] tunnel;
    /** The ground there. */
    float[] ground;

    private final Map<Long, TownGround> tiles = new HashMap<>();

    /** Only for the making: not there in one that comes out of a file ({@link com.example.abyss.world.gen.Kept}). */
    private final transient Streets streets;
    private final transient IslandShape shape;
    private final transient IslandWater.Hydrology water;
    private final int lip;

    /**
     * @param rough   the way in big steps, starting and ending where the streets do
     * @param streets what it joins at both ends
     */
    private Road(long seed, List<Spot> rough, Streets streets, Taken taken) {
        this(seed, rough, streets, taken, 25);
    }

    /** @param lip how far it keeps from the pit, in blocks */
    private Road(long seed, List<Spot> rough, Streets streets, Taken taken, int lip) {
        this.streets = streets;
        this.lip = lip;
        shape = new IslandShape(seed);
        water = IslandWater.forSeed(seed);
        Search search = new Search(rough, taken);
        List<Spot> best = null;
        double least = Double.MAX_VALUE;
        float steepest = 0;
        for (int i = 0; i < TRIES * STEEPEST.length && least > (i < TRIES ? 0 : WORTH); i++) {
            lay(search.route());
            grade(STEEPEST[i / TRIES]);
            double worse = earthworks(search);
            if (worse < least) {
                least = worse;
                best = path;
                steepest = STEEPEST[i / TRIES];
            }
        }
        lay(best);
        grade(steepest);
        int n = x.length;
        for (int i = 0; i < n; i++) {
            bridge[i] |= surface[i] - 1 - ground[i] > BANK;
            tunnel[i] = ground[i] - surface[i] > TUNNEL;
        }
        Set<Long> touched = new HashSet<>();
        int reach = WIDTH / 2 + 10;
        for (int i = 0; i < n; i++) {
            for (int k = 0; k < 4; k++) {
                touched.add(key((int) x[i] + ((k & 1) == 0 ? reach : -reach), (int) z[i] + (k < 2 ? reach : -reach)));
            }
        }
        touched.parallelStream().map(k -> new TownGround(seed, this, (int) (k >> 32) * TILE, (int) (long) k * TILE)).toList()
                .forEach(g -> tiles.put(key(g.fromX, g.fromZ), g));
    }

    /**
     * The road between two places whose own streets go some of the way: from where the town's "Port Road" ends
     * to where the port's does.
     *
     * @param feet what stands in the open: towers, to go round
     */
    static Road between(long seed, List<Spot> rough, TownPlan.Plan plan, TownGround town, TownGround port, List<Spot> feet) {
        List<Spot> out = portRoad(plan.town());
        List<Spot> in = portRoad(plan.port());
        Spot a = out == null ? rough.getFirst() : out.getLast();
        Spot b = in == null ? rough.getLast() : in.getLast();
        // What of the rough way is left between them: from its point nearest one to its point nearest the other.
        int i = nearest(rough, a);
        int j = nearest(rough, b);
        List<Spot> way = new ArrayList<>(List.of(a));
        way.addAll(rough.subList(Math.min(i + 1, j), j));
        way.add(b);
        Taken taken = (x, z) -> {
            Spot at = new Spot(x, 0, z);
            return feet.stream().anyMatch(f -> f.distance(at) < 12) || plot(town, x, z) || plot(port, x, z)
                    || built(town, x, z) && at.distance(a) > 24 || built(port, x, z) && at.distance(b) > 24;
        };
        return new Road(seed, way, (x, z) -> {
            float h = height(town, x, z);
            return Float.isNaN(h) ? height(port, x, z) : h;
        }, taken);
    }

    /** A path from one of the town's streets, where the rough way starts, to the back of a lift's platform, where it ends. */
    static Road toLift(long seed, List<Spot> rough, TownGround town, Lift lift, IslandShape shape) {
        Spot a = rough.getFirst();
        Taken taken = (x, z) -> {
            Spot at = new Spot(x, 0, z);
            return plot(town, x, z) || built(town, x, z) && at.distance(a) > 24 || at.distance(rough.getLast()) > 9 && Lift.cut(shape, x, z, 5);
        };
        // It may come right up to the lip, but there it is the ground that says how far.
        return new Road(seed, rough, (x, z) -> lift.arriving(x, z) ? lift.topY : height(town, x, z), taken, -60);
    }

    private static List<Spot> portRoad(TownPlan.Place place) {
        return place.streets().stream().filter(s -> s.name().equals("Port Road")).map(TownPlan.Street::path).findFirst().orElse(null);
    }

    private static int nearest(List<Spot> way, Spot to) {
        int best = 0;
        for (int i = 1; i < way.size(); i++) {
            best = way.get(i).distance(to) < way.get(best).distance(to) ? i : best;
        }
        return best;
    }

    /** Whether there is a building or a field at a place or a step from it: no way through, even next to the street it leaves. */
    static boolean plot(TownGround g, int x, int z) {
        for (int k = 0; k < 9; k++) {
            int c = g.column(x + 3 * (k % 3 - 1), z + 3 * (k / 3 - 1));
            if (c >= 0 && g.kind(c) != TownGround.WILD && g.kind(c) != TownGround.BANK && !g.paved(c)
                    && g.kind(c) != TownGround.DECK && g.kind(c) != TownGround.PILE) {
                return true;
            }
        }
        return false;
    }

    private static boolean built(TownGround g, int x, int z) {
        for (int k = 0; k < 9; k++) {
            int c = g.column(x + 5 * (k % 3 - 1), z + 5 * (k / 3 - 1));
            if (c >= 0 && g.kind(c) != TownGround.WILD && g.kind(c) != TownGround.BANK) {
                return true;
            }
        }
        return false;
    }

    /** The street's surface at a place on it; NaN off the streets. */
    private static float height(TownGround g, float x, float z) {
        int c = g.column((int) Math.floor(x), (int) Math.floor(z));
        if (c < 0 || !g.paved(c) && g.kind(c) != TownGround.DECK && g.kind(c) != TownGround.PILE) {
            return Float.NaN;
        }
        // Along its edge a street covers only part of a block.
        int q = g.quarter(c, ((int) Math.floor(z * 4) & 3) * 4 + ((int) Math.floor(x * 4) & 3));
        return q == TownGround.NONE ? Float.NaN : q / 4f;
    }

    /** The streets' surface at a place; NaN off them. */
    private interface Streets {
        float at(float x, float z);
    }

    /** The longest loop cut out of the way, in points. */
    private static final int LOOP = 150;
    /** How far in from its ends the path may still run along a street, in points. */
    private static final int JOINING = 60;

    private static long key(int x, int z) {
        return (long) Math.floorDiv(x, TILE) << 32 | Math.floorDiv(z, TILE) & 0xFFFFFFFFL;
    }

    /** The road's ground at a column, or null where it has none. */
    TownGround tile(int x, int z) {
        return tiles.get(key(x, z));
    }

    Iterable<TownGround> tiles() {
        return tiles.values();
    }

    /** Follows a way: a point every block or so along it. */
    private void lay(List<Spot> way) {
        path = way;
        List<float[]> points = new ArrayList<>();
        for (int i = 1; i < path.size(); i++) {
            Spot a = path.get(i - 1);
            Spot b = path.get(i);
            int steps = Math.max(1, (int) Math.ceil(a.distance(b)));
            for (int k = i == 1 ? 0 : 1; k <= steps; k++) {
                points.add(new float[]{a.x() + 1 + (b.x() - a.x()) * k / (float) steps, a.z() + 1 + (b.z() - a.z()) * k / (float) steps});
            }
        }
        // It starts where it leaves the street for good, and ends where it first meets the other.
        int first = 0;
        int last = points.size() - 1;
        for (int i = Math.min(JOINING, last / 2); i > 0 && first == 0; i--) {
            first = street(points.get(i)) ? i : 0;
        }
        for (int i = Math.max(last - JOINING, last / 2 + 1); i < points.size() && last == points.size() - 1; i++) {
            last = street(points.get(i)) ? i : last;
        }
        points = unknotted(points.subList(first, last + 1));
        int n = points.size();
        x = new float[n];
        z = new float[n];
        surface = new float[n];
        bridge = new boolean[n];
        tunnel = new boolean[n];
        ground = new float[n];
        for (int i = 0; i < n; i++) {
            x[i] = points.get(i)[0];
            z[i] = points.get(i)[1];
        }
    }

    /**
     * The way without the little loops it makes to turn round where a hairpin would be too tight for the search, or
     * places where it all but touches itself: one leg would cut into the other.
     */
    private static List<float[]> unknotted(List<float[]> way) {
        List<float[]> out = new ArrayList<>();
        for (int i = 0; i < way.size(); i++) {
            float[] at = way.get(i);
            out.add(at);
            for (int k = Math.min(way.size() - 1, i + LOOP); k > i + 1; k--) {
                float[] to = way.get(k);
                double gap = Math.hypot(to[0] - at[0], to[1] - at[1]);
                if (gap < (k > i + 5 ? WIDTH - 0.5 : 1)) {
                    for (int s = 1; s < gap; s++) {
                        out.add(new float[]{at[0] + (to[0] - at[0]) * s / (float) Math.ceil(gap), at[1] + (to[1] - at[1]) * s / (float) Math.ceil(gap)});
                    }
                    i = k - 1;
                    break;
                }
            }
        }
        return out;
    }

    private boolean street(float[] at) {
        return !Float.isNaN(streets.at(at[0], at[1]));
    }

    /** How much more there is to dig and to fill than there should be, for which the search will pay from now on. */
    private double earthworks(Search search) {
        double sum = 0;
        for (int i = 0; i < x.length; i++) {
            float up = surface[i] - 1 - ground[i];
            // A tunnel is work too, but no worse the higher the rock over it.
            float over = Math.max(up - BANK - 2, Math.min(-up - CUTTING, 4));
            if (over > 0 && !bridge[i]) {
                sum += over * over;
                search.avoid(x[i], z[i], 4 + 2 * over);
            }
        }
        return sum;
    }

    // ------------------------------------------------------------------ the way


    /** The ground near the rough way, in cells of {@value #CELL} blocks, to look for the way on. */
    private final class Search {
        private final List<Spot> rough;
        private final int x0;
        private final int z0;
        private final int w;
        /** Cells near the rough way have numbers, the rest of the box, which is most of it, -1. */
        private final int[] number;
        private int n;
        private final int[] all;
        private final int start;
        private final int end;
        private final float[] height;
        /** 1: a stream, 2: not here. */
        private final byte[] kind;
        /** What a block of way costs more here than its steepness says. */
        private final float[] extra;

        Search(List<Spot> rough, Taken taken) {
            this.rough = rough;
            x0 = rough.stream().mapToInt(Spot::x).min().orElseThrow() - ASIDE - 8;
            z0 = rough.stream().mapToInt(Spot::z).min().orElseThrow() - ASIDE - 8;
            w = (rough.stream().mapToInt(Spot::x).max().orElseThrow() + ASIDE + 8 - x0) / CELL + 1;
            int d = (rough.stream().mapToInt(Spot::z).max().orElseThrow() + ASIDE + 8 - z0) / CELL + 1;
            number = new int[w * d];
            Arrays.fill(number, -1);
            int[] cells = new int[1 << 12];
            n = 0;
            for (int i = 1; i < rough.size(); i++) {
                Spot a = rough.get(i - 1);
                Spot b = rough.get(i);
                int steps = Math.max(1, (int) (a.distance(b) / 16));
                for (int k = 0; k <= steps; k++) {
                    int ci = (a.x() + (b.x() - a.x()) * k / steps - x0) / CELL;
                    int cj = (a.z() + (b.z() - a.z()) * k / steps - z0) / CELL;
                    int r = ASIDE / CELL;
                    for (int j = Math.max(1, cj - r); j <= Math.min(d - 2, cj + r); j++) {
                        for (int c = Math.max(1, ci - r); c <= Math.min(w - 2, ci + r); c++) {
                            if (number[j * w + c] < 0 && (c - ci) * (c - ci) + (j - cj) * (j - cj) <= r * r) {
                                if (n == cells.length) {
                                    cells = Arrays.copyOf(cells, 2 * n);
                                }
                                cells[n] = j * w + c;
                                number[j * w + c] = n++;
                            }
                        }
                    }
                }
            }
            start = number[(rough.getFirst().z() - z0) / CELL * w + (rough.getFirst().x() - x0) / CELL];
            end = number[(rough.getLast().z() - z0) / CELL * w + (rough.getLast().x() - x0) / CELL];
            all = Arrays.copyOf(cells, n);
            height = new float[n];
            kind = new byte[n];
            extra = new float[n];
            java.util.stream.IntStream.range(0, n).parallel().forEach(c -> {
                int px = x0 + all[c] % w * CELL;
                int pz = z0 + all[c] / w * CELL;
                float sum = 0;
                for (int k = 0; k < 9; k++) {
                    sum += shape.height(px + 5 * (k % 3 - 1), pz + 5 * (k / 3 - 1));
                }
                height[c] = sum / 9;
                double r = Math.hypot(px, pz);
                boolean near = c == start || c == end;
                boolean lake = false;
                boolean wet = false;
                for (int k = 0; k < 9; k++) {
                    int qx = px + 5 * (k % 3 - 1);
                    int qz = pz + 5 * (k / 3 - 1);
                    lake |= water.lakeTop(qx, qz) != Integer.MIN_VALUE;
                    wet |= water.touches(qx, (int) Math.floor(shape.height(qx, qz)), qz);
                }
                kind[c] = (byte) (!near && (height[c] < 2 || lake || taken.at(px, pz)
                        || r < 1200 && r < shape.pitRadius((float) (px / r), (float) (pz / r)) + lip) ? 2 : wet ? 1 : 0);
            });
        }

        void avoid(float x, float z, float by) {
            int i = ((int) x - x0) / CELL;
            int j = ((int) z - z0) / CELL;
            for (int k = 0; k < 9; k++) {
                int c = (j + k / 3 - 1) * w + i + k % 3 - 1;
                if (c >= 0 && c < number.length && number[c] >= 0) {
                    extra[number[c]] = Math.max(extra[number[c]], Math.min(60, extra[number[c]] * 0.5f + by));
                }
            }
        }

        List<Spot> route() {
            int[][] steps = directions();
            double[] cost = new double[n * 16];
            int[] from = new int[n * 16];
            Arrays.fill(cost, Double.MAX_VALUE);
            MinQueue next = new MinQueue();
            for (int s = 0; s < 16; s++) {
                cost[start * 16 + s] = 0;
                from[start * 16 + s] = -1;
                next.add(0, start * 16 + s);
            }
            int last = -1;
            while (!next.isEmpty()) {
                int state = (int) next.poll();
                double sofar = next.cost();
                if (sofar > cost[state]) {
                    continue;
                }
                int c = state / 16;
                if (c == end) {
                    last = state;
                    break;
                }
                for (int s = 0; s < 16; s++) {
                    int turn = Math.abs(s - state % 16);
                    turn = Math.min(turn, 16 - turn);
                    int m = number[all[c] + steps[s][1] * w + steps[s][0]];
                    if (turn > 6 || m < 0 || kind[m] == 2) {
                        continue;
                    }
                    double run = CELL * Math.hypot(steps[s][0], steps[s][1]);
                    double grade = Math.abs(height[m] - height[c]) / run;
                    double by = run * (1 + Math.pow(grade / EASY, 2) + 60 * Math.max(0, grade - STEEP) / STEEP + (kind[m] == 1 ? 5 : 0) + extra[m])
                            + (turn < 2 ? 0.5 * turn : turn == 2 ? 3 : 14 * (turn - 2));
                    if (sofar + by < cost[m * 16 + s]) {
                        cost[m * 16 + s] = sofar + by;
                        from[m * 16 + s] = state;
                        next.add(sofar + by, m * 16 + s);
                    }
                }
            }
            if (last < 0) {
                return List.copyOf(rough);
            }
            List<double[]> corners = new ArrayList<>();
            for (int s = last; s >= 0; s = from[s]) {
                corners.addFirst(new double[]{x0 + all[s / 16] % w * CELL, z0 + all[s / 16] / w * CELL});
            }
            corners.set(0, new double[]{rough.getFirst().x(), rough.getFirst().z()});
            corners.set(corners.size() - 1, new double[]{rough.getLast().x(), rough.getLast().z()});
            List<Spot> out = new ArrayList<>();
            for (int k = 0; k < corners.size(); k++) {
                // Each drawn towards its neighbours, which rounds the grid's corners.
                int reach = Math.min(2, Math.min(k, corners.size() - 1 - k));
                double sx = 0;
                double sz = 0;
                for (int q = k - reach; q <= k + reach; q++) {
                    sx += corners.get(q)[0] / (2 * reach + 1);
                    sz += corners.get(q)[1] / (2 * reach + 1);
                }
                int px = (int) Math.round(sx);
                int pz = (int) Math.round(sz);
                Spot spot = new Spot(px, (int) Math.floor(shape.height(px, pz)), pz);
                if (out.isEmpty() || !out.getLast().equals(spot)) {
                    out.add(spot);
                }
            }
            return List.copyOf(out);
        }
    }

    /** Steps to 16 directions, in order round the circle. */
    private static int[][] directions() {
        int[][] eighth = {{1, 0}, {2, 1}, {1, 1}, {1, 2}};
        int[][] out = new int[16][];
        for (int q = 0; q < 4; q++) {
            for (int k = 0; k < 4; k++) {
                int a = eighth[k][0];
                int b = eighth[k][1];
                out[q * 4 + k] = q == 0 ? new int[]{a, b} : q == 1 ? new int[]{-b, a} : q == 2 ? new int[]{-a, -b} : new int[]{b, -a};
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ its height

    private void grade(float steepest) {
        int n = x.length;
        float from = streets.at(x[0], z[0]);
        float to = streets.at(x[n - 1], z[n - 1]);
        from = Float.isNaN(from) ? shape.height(x[0], z[0]) + 1 : from;
        to = Float.isNaN(to) ? shape.height(x[n - 1], z[n - 1]) + 1 : to;
        float[] want = new float[n];
        float[] least = new float[n];
        for (int i = 0; i < n; i++) {
            int px = (int) Math.floor(x[i]);
            int pz = (int) Math.floor(z[i]);
            float sum = 0;
            for (int k = 0; k < 9; k++) {
                sum += shape.height(px + 2 * (k % 3 - 1), pz + 2 * (k / 3 - 1));
            }
            ground[i] = sum / 9;
            want[i] = ground[i] + 1;
            least[i] = 2;
            for (int k = 0; k < 9; k++) {
                int w = TownGround.waterAt(shape, water, px + k % 3 - 1, pz + k / 3 - 1);
                if (w != Integer.MIN_VALUE && w > 0) {
                    bridge[i] = true;
                    least[i] = Math.max(least[i], w + 2.5f);
                }
            }
        }
        // Over a stream the ground says nothing: from bank to bank.
        for (int i = 0; i < n; i++) {
            if (bridge[i]) {
                int a = i;
                int b = i;
                while (a > 0 && bridge[a]) {
                    a--;
                }
                while (b < n - 1 && bridge[b]) {
                    b++;
                }
                want[i] = Math.max(least[i], want[a] + (want[b] - want[a]) * (i - a) / Math.max(1f, b - a));
            }
        }
        want[0] = from;
        want[n - 1] = to;
        // A crest too thin to climb over is bored through: the line takes no notice of it.
        want = reach(reach(want, -1), 1);
        want[0] = from;
        want[n - 1] = to;
        // Midway between the lowest such line above the ground and the highest below it: as little to dig and to fill as can be.
        float[] above = lines(want, 1, steepest);
        float[] below = lines(want, -1, steepest);
        for (int i = 0; i < n; i++) {
            surface[i] = (above[i] + below[i]) / 2;
        }
        for (int pass = 0; pass < 20; pass++) {
            for (int i = 1; i < n - 1; i++) {
                surface[i] = (surface[i - 1] + 2 * surface[i] + surface[i + 1]) / 4;
            }
        }
        float[] over = lines(least, 1, steepest);
        // The ends meet the streets, whatever that takes.
        float a = from - surface[0];
        float b = to - surface[n - 1];
        for (int i = 0; i < n; i++) {
            surface[i] = Math.max(over[i], surface[i] + a * Math.max(0, 1 - i / (8 + 5 * Math.abs(a)))
                    + b * Math.max(0, 1 - (n - 1 - i) / (8 + 5 * Math.abs(b))));
        }
    }

    /** Each point's highest ({@code sign} 1) or lowest neighbour within half the thickest crest there is a tunnel for. */
    private static float[] reach(float[] of, int sign) {
        float[] out = new float[of.length];
        for (int i = 0; i < of.length; i++) {
            out[i] = of[i];
            for (int k = Math.max(0, i - CREST / 2); k <= Math.min(of.length - 1, i + CREST / 2); k++) {
                out[i] = sign * Math.max(sign * out[i], sign * of[k]);
            }
        }
        return out;
    }

    /** The tightest line no steeper than allowed that stays on one side ({@code sign} 1: above) of the given heights. */
    private float[] lines(float[] of, int sign, float steepest) {
        float[] out = of.clone();
        for (int i = 1; i < out.length; i++) {
            float step = steepest * (float) Math.hypot(x[i] - x[i - 1], z[i] - z[i - 1]);
            out[i] = sign * Math.max(sign * out[i], sign * out[i - 1] - step);
        }
        for (int i = out.length - 2; i >= 0; i--) {
            float step = steepest * (float) Math.hypot(x[i] - x[i + 1], z[i] - z[i + 1]);
            out[i] = sign * Math.max(sign * out[i], sign * out[i + 1] - step);
        }
        return out;
    }
}
