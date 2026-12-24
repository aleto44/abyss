package com.example.abyss.world.gen.island;

import com.example.abyss.lib.MinQueue;
import com.example.abyss.world.gen.Kept;
import com.example.abyss.world.gen.PerSeed;
import java.io.Serializable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Where people would settle on the island: the town, the port, and the ways between them, found
 * from the ground and the water once per seed. Nothing is placed yet; this only says where.
 * <ol>
 *   <li><b>Pit gate</b>: the head of one of the {@value IslandShape#STAIRS} staircases down.</li>
 *   <li><b>Town ground</b>: the plot behind it, {@value #PLOT_WIDTH} along the lip and
 *       {@value #PLOT_DEPTH} back, as much of it as possible dry and gentle enough to build on.</li>
 *   <li><b>Hoist</b>: where the nearest stream falls into the pit, to turn the wheel.</li>
 *   <li><b>Port</b>: a shore with deep water that a ship can reach from the open sea, land round
 *       most of it, and as much flat low ground behind as can be had.</li>
 *   <li><b>Road</b>: the easiest way from the top of the town to the quay, steepness costing extra.</li>
 *   <li><b>Ropeway</b>: straight from the same yard to a low point in the crater wall, and from there
 *       straight to the quay, on towers.</li>
 * </ol>
 * All four staircases are tried, each with several bays, and the best whole is taken. That is judged on the
 * ground as it is without its vales ({@link Vales}): each staircase has one with a stream, so they needn't decide.
 * Everything is then placed on the ground as it really is.
 */
public final class IslandSites {

    /** A block position; y is the ground's height there. */
    public record Spot(int x, int y, int z) implements Serializable {
        double distance(Spot o) {
            return Math.hypot(x - o.x, z - o.z);
        }
    }

    /** A ropeway tower: where it stands, and how far above the ground it holds the rope. */
    public record Tower(Spot foot, int height) implements Serializable {
        int top() {
            return foot.y + height;
        }
    }

    /**
     * @param gate      the head of the staircase, on the pit's lip
     * @param yard      where the road and the ropeway end, at the top of the town
     * @param hoist     where the stream beside the town goes over the lip
     * @param quay      the port's shore
     * @param mooring   deep water just off the quay
     * @param pass      where the ropeway bends, on the crater wall
     * @param buildable share of the town's plot that is dry and gentle enough to build on
     * @param shelter   share of the directions round the mooring in which land breaks the sea
     * @param road      from the yard to the quay
     * @param ropeway   from the yard over the pass to the quay
     */
    public record Settlement(Spot gate, Spot yard, Spot hoist, Spot quay, Spot mooring, Spot pass,
                             float buildable, float shelter, List<Spot> road, List<Tower> ropeway) implements Serializable {
    }

    /** The town's plot, in blocks along the lip and back from it. */
    static final int PLOT_WIDTH = 300;
    static final int PLOT_DEPTH = 230;
    /** The steepest ground to build on, rise over run across 48 blocks. */
    static final float BUILD_SLOPE = 0.35f;

    /** A ship's draught, with room to spare: water at least this deep all the way in from the sea. */
    static final int DRAUGHT = 6;
    /** How deep the water at a mooring is. */
    static final int MOORING = 8;

    /** The rope hangs at least this far over the ground and climbs no steeper; towers stand no taller or further apart. */
    static final int ROPE_CLEARANCE = 8;
    static final int TOWER_MAX = 60;
    static final float ROPE_SLOPE = 1f;
    static final int SPAN_MAX = 240;
    static final int SPAN_MIN = 40;

    /** The search grid: cells of this many blocks, wide enough for the whole coast. */
    private static final int CELL = 16;
    private static final int N = 560;
    /** Steps to 16 directions, so a road needn't zigzag on gentle ground. */
    private static final int[][] STEPS = steps();
    /** A gradient that doubles a road's cost, and the one past which it costs far more. */
    private static final double EASY_GRADE = 0.16;
    private static final double STEEP_GRADE = 0.32;
    /** Bays looked at closely for each staircase. */
    private static final int BAYS = 6;
    /** Cells of flat low ground that a port has room on. */
    private static final int ROOMY = 70;
    /** Passes tried for each ropeway. */
    private static final int PASSES = 40;

    private static final Map<Long, Settlement> BY_SEED = PerSeed.map();

    private final IslandShape shape;
    /** Null while only the ground is judged. */
    private final IslandWater.Hydrology water;
    private final Vales.Ground land;
    private final float[] height = new float[N * N];
    /** Where no road goes: the sea, the pit and lakes. */
    private final boolean[] closed = new boolean[N * N];

    private IslandSites(IslandShape shape, IslandWater.Hydrology water) {
        this.shape = shape;
        this.water = water;
        this.land = water == null ? shape::natural : shape::height;
        IntStream.range(0, N).parallel().forEach(j -> {
            for (int i = 0; i < N; i++) {
                int c = j * N + i;
                height[c] = land.at(at(i), at(j));
                closed[c] = height[c] <= 1f || overPit(i, j) || lake((int) at(i), (int) at(j));
            }
        });
    }

    /** The settlement on the island with this seed, worked out on first use. */
    public static Settlement forSeed(long seed) {
        return BY_SEED.computeIfAbsent(seed, s -> Kept.of("site", s, Settlement.class, () -> find(s), IslandSites.class));
    }

    /** Whether a stream or a lake stands within a few blocks of height y at a column: for maps. */
    public static boolean isWater(long seed, int x, int y, int z) {
        for (int d = -4; d <= 3; d++) {
            if (IslandWater.forSeed(seed).isWater(x, y + d, z)) {
                return true;
            }
        }
        return false;
    }

    /** Whether a column is part of a lake on the town slope: for maps. */
    public static boolean isLake(long seed, int x, int z) {
        return IslandWater.forSeed(seed).lakeTop(x, z) != Integer.MIN_VALUE;
    }

    /** Works the island's water out, if it isn't yet, and says in a line what there is. */
    public static String forWater(long seed) {
        return IslandWater.forSeed(seed).toString();
    }

    /** Works the settlement out afresh. */
    static Settlement find(long seed) {
        IslandShape shape = new IslandShape(seed);
        Choice best = new IslandSites(shape, null).choose();
        IslandSites real = new IslandSites(shape, IslandWater.forSeed(seed));
        return real.best(best.stair, List.of(best.bay)).orElseThrow(() -> new IllegalStateException("no way from the pit to the sea")).site;
    }

    // ------------------------------------------------------------------ choosing

    private record Town(Spot gate, Spot yard, Spot hoist, float buildable) {
    }

    /** A place for a port: its cells on the shore and in deep water, and how many cells of flat low ground it has. */
    private record Bay(int quay, int mooring, float shelter, int flat) {
    }

    private record Choice(Settlement site, int stair, Bay bay, double cost) {
    }

    private Choice choose() {
        List<Bay> bays = bays();
        return IntStream.range(0, IslandShape.STAIRS).parallel()
                .mapToObj(i -> best(i, bays))
                .flatMap(Optional::stream)
                .min(Comparator.comparingDouble(Choice::cost))
                .orElseThrow(() -> new IllegalStateException("no way from the pit to the sea"));
    }

    /** The best port and ways for a town at the head of a staircase, or empty if it has none. */
    private Optional<Choice> best(int stair, List<Bay> bays) {
        Town town = town(stair);
        double[] cost = new double[N * N];
        int[] from = new int[N * N];
        roads(cell(town.yard), cost, from);
        // What the ropeway will cost is at least the straight line; most bays fall out on that.
        List<Bay> near = new ArrayList<>(bays);
        near.removeIf(b -> cost[b.quay] == Double.MAX_VALUE);
        near.sort(Comparator.comparingDouble(b -> cost[b.quay] + ropeCost(town.yard.distance(spot(b.quay)), b)));
        List<Bay> picked = new ArrayList<>();
        for (Bay b : near) {
            if (picked.size() < BAYS && picked.stream().allMatch(p -> spot(p.quay).distance(spot(b.quay)) > 250)) {
                picked.add(b);
            }
        }
        Choice best = null;
        for (Bay b : picked) {
            Spot quay = spot(b.quay);
            List<Tower> ropeway = ropeway(town.yard, quay);
            double c = cost[b.quay]
                    + ropeCost(length(ropeway), b)
                    + (ropeway.isEmpty() ? 20_000 : 0)
                    + 20_000 * Math.max(0, 0.85 - town.buildable)
                    + 10 * Math.max(0, town.gate.distance(town.hoist) - 200);
            if (best == null || c < best.cost) {
                best = new Choice(new Settlement(town.gate, town.yard, town.hoist, quay, spot(b.mooring), pass(ropeway),
                        town.buildable, b.shelter, road(b.quay, from), ropeway), stair, b, c);
            }
        }
        return Optional.ofNullable(best);
    }

    private static double length(List<Tower> ropeway) {
        double length = 0;
        for (int i = 1; i < ropeway.size(); i++) {
            length += ropeway.get(i).foot.distance(ropeway.get(i - 1).foot);
        }
        return length;
    }

    /** The tower on the crater wall, the highest standing, or null. */
    private static Spot pass(List<Tower> ropeway) {
        return ropeway.stream().map(Tower::foot).max(Comparator.comparingInt(Spot::y)).orElse(null);
    }

    /** Goods go by rope, so a block of it matters more than one of road; a harbour open to the sea costs too, and one with nowhere to build. */
    private static double ropeCost(double length, Bay bay) {
        return 2.25 * length + 2500 * (1 - bay.shelter) + 40 * Math.max(0, ROOMY - bay.flat);
    }

    // ------------------------------------------------------------------ the town

    private Town town(int stair) {
        double angle = shape.stairHead(stair);
        float lip = shape.pitRadius((float) Math.cos(angle), (float) Math.sin(angle));
        int fit = 0;
        int all = 0;
        Spot yard = null;
        float gentlest = Float.MAX_VALUE;
        for (int along = -PLOT_WIDTH / 2; along <= PLOT_WIDTH / 2; along += 10) {
            for (int back = 20; back <= 20 + PLOT_DEPTH; back += 10) {
                Spot s = polar(angle + along / lip, lip + back);
                boolean dry = !lake(s.x, s.z);
                float slope = slope(s.x, s.z);
                all++;
                if (dry && slope < BUILD_SLOPE) {
                    fit++;
                }
                // The yard: the gentlest ground along the top of the plot, near its middle.
                float worse = slope + Math.abs(along) / 1000f + (dry ? 0f : 10f);
                if (back >= PLOT_DEPTH - 30 && worse < gentlest) {
                    gentlest = worse;
                    yard = s;
                }
            }
        }
        Spot gate = polar(angle, lip + 12);
        Spot hoist = null;
        for (IslandWater.Fall f : water == null ? List.<IslandWater.Fall>of() : water.falls) {
            // The falls that leave the town slope at the pit's lip, not those further down.
            if (f.level < 0 && f.first) {
                Spot s = new Spot((int) Math.floor(f.ox), f.top, (int) Math.floor(f.oz));
                if (hoist == null || s.distance(gate) < hoist.distance(gate)) {
                    hoist = s;
                }
            }
        }
        return new Town(gate, yard, hoist == null ? gate : hoist, fit / (float) all);
    }

    // ------------------------------------------------------------------ the port

    /** Shores fit for a port. The need, a shore ships reach, stays; the wishes give way if nothing has them. */
    private List<Bay> bays() {
        boolean[] open = navigable();
        for (float ease = 1f; ease >= 0f; ease -= 0.25f) {
            List<Bay> found = bays(open, 0.6f * ease, Math.round(20 * ease));
            if (!found.isEmpty()) {
                return found;
            }
        }
        return List.of();
    }

    private List<Bay> bays(boolean[] open, float minShelter, int minFlat) {
        int rim = 9;
        return IntStream.range(rim, N - rim).parallel().boxed().flatMap(j -> {
            List<Bay> row = new ArrayList<>();
            for (int i = rim; i < N - rim; i++) {
                int c = j * N + i;
                if (height[c] <= 1f || height[c] > 14f || height[c - 1] > 0 && height[c + 1] > 0
                        && height[c - N] > 0 && height[c + N] > 0) {
                    continue;
                }
                int mooring = -1;
                double nearest = 100;
                int flat = 0;
                for (int b = -8; b <= 8; b++) {
                    for (int a = -8; a <= 8; a++) {
                        int k = c + b * N + a;
                        double d = CELL * Math.hypot(a, b);
                        if (open[k] && height[k] < -MOORING && d < nearest && overWater(c, k)) {
                            nearest = d;
                            mooring = k;
                        }
                        if (d <= 130 && height[k] > 3f && height[k] < 26f && Math.hypot(height[k + 1] - height[k - 1],
                                height[k + N] - height[k - N]) < 0.25 * 2 * CELL) {
                            flat++;
                        }
                    }
                }
                if (mooring >= 0 && flat >= minFlat) {
                    float shelter = shelter(mooring);
                    if (shelter >= minShelter) {
                        row.add(new Bay(c, mooring, shelter, flat));
                    }
                }
            }
            return row.stream();
        }).toList();
    }

    /** Whether a jetty from a shore out to a mooring has beach and water under it all the way, not a headland. */
    private boolean overWater(int quay, int mooring) {
        int di = mooring % N - quay % N;
        int dj = mooring / N - quay / N;
        int steps = 2 * Math.max(Math.abs(di), Math.abs(dj));
        for (int s = 1; s < steps; s++) {
            int i = quay % N + Math.round(di * s / (float) steps);
            int j = quay / N + Math.round(dj * s / (float) steps);
            if (height[j * N + i] > (s * 3 <= steps ? height[quay] + 1 : 1.5f)) {
                return false;
            }
        }
        return true;
    }

    /** Water a ship can reach from the edge of the map. */
    private boolean[] navigable() {
        boolean[] open = new boolean[N * N];
        ArrayDeque<Integer> next = new ArrayDeque<>();
        open[0] = true;
        next.add(0);
        while (!next.isEmpty()) {
            int c = next.poll();
            int i = c % N;
            int j = c / N;
            for (int side = 0; side < 4; side++) {
                int a = i + (side == 0 ? 1 : side == 1 ? -1 : 0);
                int b = j + (side == 2 ? 1 : side == 3 ? -1 : 0);
                if (a >= 0 && b >= 0 && a < N && b < N && !open[b * N + a] && height[b * N + a] < -DRAUGHT) {
                    open[b * N + a] = true;
                    next.add(b * N + a);
                }
            }
        }
        return open;
    }

    /** The share of the directions round a cell in which there is land within 700 blocks. */
    private float shelter(int c) {
        int sheltered = 0;
        for (int d = 0; d < 48; d++) {
            double a = d * Math.PI / 24;
            for (int r = 1; r <= 700 / CELL; r++) {
                int i = c % N + (int) Math.round(Math.cos(a) * r);
                int j = c / N + (int) Math.round(Math.sin(a) * r);
                if (i < 0 || j < 0 || i >= N || j >= N) {
                    break;
                }
                if (height[j * N + i] > 0) {
                    sheltered++;
                    break;
                }
            }
        }
        return sheltered / 48f;
    }

    // ------------------------------------------------------------------ the road

    private record Reached(double cost, int cell) {
    }

    /** The cheapest way over land from a cell to every other (Dijkstra). */
    private void roads(int start, double[] cost, int[] from) {
        Arrays.fill(cost, Double.MAX_VALUE);
        MinQueue next = new MinQueue();
        cost[start] = 0;
        from[start] = -1;
        next.add(0, start);
        while (!next.isEmpty()) {
            int c = (int) next.poll();
            double sofar = next.cost();
            if (sofar > cost[c]) {
                continue;
            }
            int i = c % N;
            int j = c / N;
            for (int[] s : STEPS) {
                int a = i + s[0];
                int b = j + s[1];
                if (a < 0 || b < 0 || a >= N || b >= N) {
                    continue;
                }
                int m = b * N + a;
                if (closed[m]) {
                    continue;
                }
                double run = CELL * Math.hypot(s[0], s[1]);
                double grade = Math.abs(height[m] - height[c]) / run;
                double by = sofar + run * (1 + Math.pow(grade / EASY_GRADE, 2.5)
                        + 40 * Math.max(0, grade - STEEP_GRADE) / STEEP_GRADE);
                if (by < cost[m]) {
                    cost[m] = by;
                    from[m] = c;
                    next.add(by, m);
                }
            }
        }
    }

    private boolean overPit(int i, int j) {
        float x = at(i);
        float z = at(j);
        float r = (float) Math.hypot(x, z);
        return r < 1200f && r < shape.pitRadius(x / r, z / r) + 20f;
    }

    private List<Spot> road(int quay, int[] from) {
        List<Spot> road = new ArrayList<>();
        for (int c = quay; c >= 0; c = from[c]) {
            road.add(spot(c));
        }
        return List.copyOf(road.reversed());
    }

    // ------------------------------------------------------------------ the ropeway

    /**
     * The towers from the yard to the quay, bending at a low point of the crater wall: the shortest way
     * round, with nothing higher on either side, over which the rope can be hung. Empty if there is none.
     */
    private List<Tower> ropeway(Spot yard, Spot quay) {
        double straight = yard.distance(quay);
        List<Reached> cells = new ArrayList<>();
        for (int c = 0; c < N * N; c++) {
            double r = Math.hypot(at(c % N), at(c / N));
            if (r < 1550 || r > 2300) {
                continue;
            }
            Spot s = spot(c);
            double way = yard.distance(s) + s.distance(quay);
            if (way < 1.35 * straight) {
                cells.add(new Reached(way + 3 * s.y, c));
            }
        }
        cells.sort(Comparator.comparingDouble(Reached::cost));
        List<Spot> tried = new ArrayList<>();
        for (Reached r : cells) {
            Spot s = spot(r.cell);
            if (tried.stream().anyMatch(t -> t.distance(s) < 60)
                    || highest(yard, s) > s.y + 6 || highest(s, quay) > s.y + 6) {
                continue;
            }
            List<Tower> up = towers(yard, s);
            List<Tower> down = up.isEmpty() ? up : towers(s, quay);
            if (!down.isEmpty()) {
                List<Tower> all = new ArrayList<>(up);
                all.addAll(down.subList(1, down.size()));
                return List.copyOf(all);
            }
            tried.add(s);
            if (tried.size() == PASSES) {
                break;
            }
        }
        return List.of();
    }

    private float highest(Spot a, Spot b) {
        float top = 0;
        int n = Math.max(1, (int) (a.distance(b) / CELL));
        for (int i = 0; i <= n; i++) {
            int x = Math.round(a.x + (b.x - a.x) * i / (float) n);
            int z = Math.round(a.z + (b.z - a.z) * i / (float) n);
            top = Math.max(top, height[cell(new Spot(x, 0, z))]);
        }
        return top;
    }

    private List<Tower> towers(Spot a, Spot b) {
        // Stations at both ends, all of the lowest height, so the two legs meet at the pass.
        return towers(land, new Tower(a, 12), new Tower(b, 12), ROPE_CLEARANCE, ROPE_SLOPE, false, (x, z) -> false);
    }

    /**
     * The fewest, then lowest, towers that hold a straight rope clear of the ground from one to another; empty if
     * there are none.
     *
     * @param low   whether the rope starts lower than it may hang elsewhere, at a station
     * @param taken where no tower can stand
     */
    static List<Tower> towers(Vales.Ground land, Tower first, Tower last, int clearance, float slope, boolean low, Road.Taken taken) {
        Spot a = first.foot;
        Spot b = last.foot;
        int step = 4;
        int n = Math.max(1, (int) Math.ceil(a.distance(b) / step));
        double along = a.distance(b) / n;
        Spot[] ground = new Spot[n + 1];
        // The highest ground of the stretch round each step, block by block: rocks are narrower than a step.
        float[] peak = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            int px = Math.round(a.x + (b.x - a.x) * i / (float) n);
            int pz = Math.round(a.z + (b.z - a.z) * i / (float) n);
            ground[i] = new Spot(px, (int) Math.floor(land.at(px, pz)), pz);
            for (float d = -step / 2f; d <= step / 2f; d++) {
                float t = (i + d / step) / n;
                float px1 = a.x + (b.x - a.x) * t;
                float pz1 = a.z + (b.z - a.z) * t;
                peak[i] = Math.max(peak[i], land.at(px1, pz1));
                // The two sides of the rope hang either side of the line.
                for (int side = -5; low && side <= 5; side += 10) {
                    peak[i] = Math.max(peak[i], land.at(px1 - (float) ((b.z - a.z) / (n * along)) * side, pz1 + (float) ((b.x - a.x) / (n * along)) * side));
                }
            }
        }
        int[] tall = {12, 20, 30, 45, TOWER_MAX};
        int k = tall.length;
        double[] cost = new double[(n + 1) * k];
        int[] from = new int[(n + 1) * k];
        Arrays.fill(cost, Double.MAX_VALUE);
        cost[0] = 0;
        from[0] = -1;
        int reach = (int) (SPAN_MAX / along);
        int least = (int) Math.ceil(SPAN_MIN / along);
        for (int i = 0; i < n; i++) {
            for (int h = 0; h < k; h++) {
                double sofar = cost[i * k + h];
                if (sofar == Double.MAX_VALUE) {
                    continue;
                }
                double y0 = i == 0 ? first.top() : ground[i].y + tall[h];
                // The steepest the rope has to climb to clear the ground passed so far.
                double need = -Double.MAX_VALUE;
                for (int m = i + 1; m <= Math.min(n, i + reach); m++) {
                    double clear = low ? Math.min(clearance, 4 + m * along / 3) : clearance;
                    boolean stands = m == n || !taken.at(ground[m].x, ground[m].z);
                    for (int g = 0; stands && g < (m == n ? 1 : k); g++) {
                        double y1 = m == n ? last.top() : ground[m].y + tall[g];
                        double by = sofar + 60 + tall[g];
                        // The rope has to clear the rock beside the tower too.
                        if (m - i >= (low && i == 0 ? 3 : least) && y1 >= peak[m] + clear
                                && (y1 - y0) / (m - i) >= need && Math.abs(y1 - y0) <= slope * along * (m - i) && by < cost[m * k + g]) {
                            cost[m * k + g] = by;
                            from[m * k + g] = i * k + h;
                        }
                    }
                    need = Math.max(need, (peak[m] + clear - y0) / (m - i));
                }
            }
        }
        if (cost[n * k] == Double.MAX_VALUE) {
            return List.of();
        }
        List<Tower> out = new ArrayList<>();
        for (int t = n * k; t >= 0; t = from[t]) {
            out.add(t == 0 ? first : t == n * k ? last : new Tower(ground[t / k], tall[t % k]));
        }
        return out.reversed();
    }

    // ------------------------------------------------------------------ ground

    private static int[][] steps() {
        List<int[]> out = new ArrayList<>();
        for (int b = -2; b <= 2; b++) {
            for (int a = -2; a <= 2; a++) {
                // One cell away, or two by one: the rest only repeat a direction.
                if ((a & 1) != 0 || (b & 1) != 0) {
                    out.add(new int[]{a, b});
                }
            }
        }
        return out.toArray(int[][]::new);
    }

    private boolean lake(int x, int z) {
        return water != null && water.lakeTop(x, z) != Integer.MIN_VALUE;
    }

    /** Rise over run across 48 blocks: what a building's foundations have to take up. */
    private float slope(int x, int z) {
        return (float) Math.hypot(land.at(x + 24, z) - land.at(x - 24, z),
                land.at(x, z + 24) - land.at(x, z - 24)) / 48f;
    }

    private Spot polar(double angle, double r) {
        return ground((int) Math.round(Math.cos(angle) * r), (int) Math.round(Math.sin(angle) * r));
    }

    private Spot ground(int x, int z) {
        return new Spot(x, (int) Math.floor(land.at(x, z)), z);
    }

    private static float at(int i) {
        return (i - N / 2) * CELL;
    }

    private static int cell(Spot s) {
        return (Math.round(s.z / (float) CELL) + N / 2) * N + Math.round(s.x / (float) CELL) + N / 2;
    }

    private Spot spot(int cell) {
        return new Spot((int) at(cell % N), (int) Math.floor(height[cell]), (int) at(cell / N));
    }
}
