package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.island.IslandSites.Spot;
import com.example.abyss.world.gen.island.TownPlan.Age;
import com.example.abyss.world.gen.island.TownPlan.Kind;
import com.example.abyss.world.gen.island.TownPlan.Plot;
import com.example.abyss.world.gen.island.TownPlan.Street;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;
import java.util.stream.IntStream;

/**
 * The ground {@link TownPlan} draws on: a square of it in cells of {@value #CELL} blocks, what is
 * already taken, and the two things a plan is made of. A street is the easiest way between two places
 * ({@link #street}); a plot is the best free rectangle for a building, on a street ({@link #place}) or
 * anywhere ({@link #placeNear}). Plots keep to the world's axes, as blocks do, whatever way the street runs.
 */
final class Layout {

    static final int CELL = 2;
    static final int N = 320;
    private static final int REACH = N * CELL / 2;

    /** What is on a cell. */
    private static final byte FREE = 0;
    private static final byte STREET = 1;
    private static final byte BUILT = 2;
    /** Under the ropeway: streets only. */
    private static final byte CLEAR = 3;
    /** A stream or its cut banks, or the shallows of the shore: a street can cross on a bridge or a bank of stones. */
    private static final byte WATER = 4;
    /** Sea, lake, or the pit: nothing. */
    private static final byte NOTHING = 5;
    /** A square or a yard: streets may cross it. */
    private static final byte OPEN = 6;

    /** How near the pit's lip a street or a building may come. */
    private static final float LIP = 8f;
    /** The deepest sea a street is carried over. */
    private static final float SHALLOW = 2f;

    private static final int[][] STEPS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1},
            {2, 1}, {2, -1}, {-2, 1}, {-2, -1}, {1, 2}, {1, -2}, {-1, 2}, {-1, -2}};

    final List<Street> streets = new ArrayList<>();
    final List<Plot> plots = new ArrayList<>();

    private final IslandShape shape;
    private final int x0;
    private final int z0;
    private final float[] height = new float[N * N];
    /** The same without its small bumps, which paving a street takes off anyway. */
    private final float[] smooth = new float[N * N];
    private final byte[] on = new byte[N * N];
    /** Within a house's depth of a street: another beside it would leave no room to build. */
    private final boolean[] served = new boolean[N * N];
    /** Where streets can go from the middle of the place, once {@link #from} has said where that is. */
    private boolean[] region;
    /** Blocks to the nearest stream or lake, and to the sea. */
    private final float[] toWater;
    private final float[] toSea;

    Layout(IslandShape shape, IslandWater.Hydrology water, int cx, int cz) {
        this.shape = shape;
        x0 = Math.floorDiv(cx, CELL) * CELL - REACH;
        z0 = Math.floorDiv(cz, CELL) * CELL - REACH;
        IntStream.range(0, N).parallel().forEach(j -> {
            for (int i = 0; i < N; i++) {
                int x = x0 + i * CELL;
                int z = z0 + j * CELL;
                float h = shape.height(x + 1, z + 1);
                height[j * N + i] = h;
                on[j * N + i] = h <= -SHALLOW || back(x, z) < LIP || water.lakeTop(x, z) != Integer.MIN_VALUE ? NOTHING
                        : h <= 1.5f || wet(water, x, z, (int) Math.floor(h)) ? WATER : FREE;
            }
        });
        IntStream.range(0, N).parallel().forEach(j -> {
            for (int i = 0; i < N; i++) {
                float sum = 0;
                int n = 0;
                for (int b = Math.max(0, j - 2); b <= Math.min(N - 1, j + 2); b++) {
                    for (int a = Math.max(0, i - 2); a <= Math.min(N - 1, i + 2); a++) {
                        sum += height[b * N + a];
                        n++;
                    }
                }
                smooth[j * N + i] = sum / n;
            }
        });
        boolean[] fresh = new boolean[N * N];
        boolean[] sea = new boolean[N * N];
        for (int c = 0; c < N * N; c++) {
            sea[c] = height[c] <= 0;
            fresh[c] = height[c] > 1.5f && (on[c] == WATER || water.lakeTop(x(c), z(c)) != Integer.MIN_VALUE);
        }
        toWater = away(fresh);
        toSea = away(sea);
    }

    private static boolean wet(IslandWater.Hydrology water, int x, int z, int y) {
        for (int k = 0; k < CELL * CELL; k++) {
            if (water.touches(x + k % CELL, y, z + k / CELL)) {
                return true;
            }
            for (int d = -4; d <= 3; d++) {
                if (water.isWater(x + k % CELL, y + d, z + k / CELL)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** How far each cell is from the nearest marked one, in blocks, counted cell by cell. */
    private static float[] away(boolean[] from) {
        float[] d = new float[N * N];
        Arrays.fill(d, 1000f);
        ArrayDeque<Integer> next = new ArrayDeque<>();
        for (int c = 0; c < N * N; c++) {
            if (from[c]) {
                d[c] = 0;
                next.add(c);
            }
        }
        while (!next.isEmpty()) {
            int c = next.poll();
            for (int s = 0; s < 4; s++) {
                int i = c % N + STEPS[s][0];
                int j = c / N + STEPS[s][1];
                if (i >= 0 && j >= 0 && i < N && j < N && d[j * N + i] > d[c] + CELL) {
                    d[j * N + i] = d[c] + CELL;
                    next.add(j * N + i);
                }
            }
        }
        return d;
    }

    // ------------------------------------------------------------------ ground

    private int x(int c) {
        return x0 + c % N * CELL;
    }

    private int z(int c) {
        return z0 + c / N * CELL;
    }

    private int cell(double x, double z) {
        int i = Math.clamp((int) Math.floor((x - x0) / CELL), 0, N - 1);
        int j = Math.clamp((int) Math.floor((z - z0) / CELL), 0, N - 1);
        return j * N + i;
    }

    boolean inside(double x, double z, int margin) {
        return x > x0 + margin && z > z0 + margin && x < x0 + N * CELL - margin && z < z0 + N * CELL - margin;
    }

    Spot spot(double x, double z) {
        int c = cell(x, z);
        return new Spot(x(c), Math.max(1, (int) Math.floor(height[c])), z(c));
    }

    float toWater(double x, double z) {
        return toWater[cell(x, z)];
    }

    float toSea(double x, double z) {
        return toSea[cell(x, z)];
    }

    boolean dry(double x, double z) {
        byte b = on[cell(x, z)];
        return b != WATER && b != NOTHING;
    }

    /** How far back from the pit's lip a column is. */
    float back(double x, double z) {
        double r = Math.max(1, Math.hypot(x, z));
        return (float) (r - shape.pitRadius((float) (x / r), (float) (z / r)));
    }

    // ------------------------------------------------------------------ streets

    /**
     * Lays a street from a to b by the easiest way: a gradient of {@code easy} doubles its cost, water
     * must be bridged, and it goes along a street already there for less.
     *
     * @param seaside whether it should keep by the sea
     * @param side    0, or for a side street how many of its points have to be new for it to be worth
     *                laying: it keeps off other streets, and starts where it leaves them
     * @return whether it was laid
     */
    boolean street(String name, int width, Spot a, Spot b, float easy, boolean seaside, int side) {
        int start = cell(a.x(), a.z());
        int end = cell(b.x(), b.z());
        double[] cost = new double[N * N];
        int[] from = new int[N * N];
        Arrays.fill(cost, Double.MAX_VALUE);
        cost[start] = 0;
        from[start] = -1;
        record Reached(double cost, int cell) {
        }
        PriorityQueue<Reached> next = new PriorityQueue<>((p, q) -> Double.compare(p.cost, q.cost));
        next.add(new Reached(0, start));
        while (!next.isEmpty()) {
            Reached r = next.poll();
            int c = r.cell;
            if (c == end) {
                break;
            }
            if (r.cost > cost[c]) {
                continue;
            }
            for (int[] s : STEPS) {
                int i = c % N + s[0];
                int j = c / N + s[1];
                if (i < 1 || j < 1 || i >= N - 1 || j >= N - 1) {
                    continue;
                }
                int m = j * N + i;
                if (m != end && (on[m] == BUILT || on[m] == NOTHING || narrow(m, width))) {
                    continue;
                }
                double run = CELL * Math.hypot(s[0], s[1]);
                double grade = Math.abs(smooth[m] - smooth[c]) / run;
                double by = 1 + Math.pow(grade / easy, 2);
                if (on[m] == WATER) {
                    by = 8;
                } else if (on[m] == STREET) {
                    by *= side > 0 ? 0.4 : 0.6;
                } else if (side > 0 && served[m]) {
                    by *= 2;
                }
                if (seaside) {
                    by *= 1 + Math.max(0, toSea[m] - 14) / 8;
                }
                double sum = r.cost + run * by;
                if (sum < cost[m]) {
                    cost[m] = sum;
                    from[m] = c;
                    next.add(new Reached(sum, m));
                }
            }
        }
        if (cost[end] == Double.MAX_VALUE) {
            return false;
        }
        List<Integer> cells = new ArrayList<>();
        for (int c = end; c >= 0; c = from[c]) {
            cells.addFirst(c);
        }
        if (side > 0) {
            while (cells.size() > 1 && on[cells.get(1)] == STREET) {
                cells.removeFirst();
            }
            while (cells.size() > 1 && on[cells.get(cells.size() - 2)] == STREET) {
                cells.removeLast();
            }
            if (cells.stream().filter(c -> on[c] != STREET).count() < side) {
                return false;
            }
        }
        List<Spot> path = new ArrayList<>();
        for (int k = 0; k < cells.size(); k++) {
            // Each point drawn towards its neighbours, which takes the grid's corners off, unless that runs into something.
            int c = cells.get(k);
            int reach = Math.min(3, Math.min(k, cells.size() - 1 - k));
            double sx = 0;
            double sz = 0;
            for (int q = k - reach; q <= k + reach; q++) {
                sx += x(cells.get(q));
                sz += z(cells.get(q));
            }
            int m = cell(sx / (2 * reach + 1), sz / (2 * reach + 1));
            if (on[m] != BUILT && on[m] != NOTHING && !narrow(m, width)) {
                c = m;
            }
            Spot s = new Spot(x(c), Math.max(1, (int) Math.floor(height[c])), z(c));
            if (path.isEmpty() || !path.getLast().equals(s)) {
                path.add(s);
            }
        }
        pave(new Street(name, width, List.copyOf(path)));
        return true;
    }

    /** Whether a street of this width would run into a building or off the ground here. */
    private boolean narrow(int c, int width) {
        int k = (width + CELL) / 2 / CELL;
        for (int s = 0; s < 8; s++) {
            int i = c % N + STEPS[s][0] * k;
            int j = c / N + STEPS[s][1] * k;
            if (i < 0 || j < 0 || i >= N || j >= N || on[j * N + i] == BUILT || on[j * N + i] == NOTHING) {
                return true;
            }
        }
        return false;
    }

    void pave(Street street) {
        streets.add(street);
        for (int i = 1; i < street.path().size(); i++) {
            Spot a = street.path().get(i - 1);
            Spot b = street.path().get(i);
            mark(a, b, street.width() / 2f, STREET);
        }
        for (Spot s : street.path()) {
            int c = cell(s.x(), s.z());
            for (int j = Math.max(0, c / N - 7); j <= Math.min(N - 1, c / N + 7); j++) {
                for (int i = Math.max(0, c % N - 7); i <= Math.min(N - 1, c % N + 7); i++) {
                    served[j * N + i] = true;
                }
            }
        }
    }

    /** Keeps the ground under a line free of buildings. */
    void keepClear(Spot a, Spot b, float half) {
        mark(a, b, half, CLEAR);
    }

    /** Whether anything but free ground is within a distance of a place. */
    boolean standing(int x, int z, int within) {
        for (int b = -within; b <= within; b += CELL) {
            for (int a = -within; a <= within; a += CELL) {
                byte o = inside(x + a, z + b, 1) ? on[cell(x + a, z + b)] : FREE;
                if (o != FREE && o != CLEAR) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Something stands here from now on that is no building: nothing else can, and streets go round. */
    void keepOff(Spot at, int half) {
        for (int b = -half; b < half; b += CELL) {
            for (int a = -half; a < half; a += CELL) {
                int c = cell(at.x() + a, at.z() + b);
                if (inside(at.x() + a, at.z() + b, 1) && (on[c] == FREE || on[c] == CLEAR)) {
                    on[c] = BUILT;
                }
            }
        }
    }

    private void mark(Spot a, Spot b, float half, byte as) {
        double length = Math.max(1, a.distance(b));
        int around = (int) Math.ceil(half / CELL);
        for (double t = 0; t <= length; t++) {
            double x = a.x() + (b.x() - a.x()) * t / length + 1;
            double z = a.z() + (b.z() - a.z()) * t / length + 1;
            if (!inside(x, z, 0)) {
                continue;
            }
            int c = cell(x, z);
            for (int j = -around; j <= around; j++) {
                for (int i = -around; i <= around; i++) {
                    int p = c % N + i;
                    int q = c / N + j;
                    if (p >= 0 && q >= 0 && p < N && q < N && Math.hypot(i, j) * CELL <= half
                            && (on[q * N + p] == FREE || as == STREET && on[q * N + p] == CLEAR)) {
                        on[q * N + p] = as;
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ plots

    /** How little a place suits a building: lower is better, and infinite is not at all. */
    interface Wish {
        double at(double x, double z);
    }

    /** The best free plot facing one of these streets, taken; or null. */
    Plot place(Kind kind, Age age, List<Street> along, int steepest, Wish wish) {
        return placeFacing(kind, age, along, steepest, p -> wish.at(p.middleX(), p.middleZ()));
    }

    /** As a {@link Wish}, for a building that cares which way it faces. */
    interface PlotWish {
        double at(Plot p);
    }

    Plot placeFacing(Kind kind, Age age, List<Street> along, int steepest, PlotWish wish) {
        Plot best = null;
        double least = Double.POSITIVE_INFINITY;
        for (Street s : along) {
            for (int i = 0; i < s.path().size(); i++) {
                for (int side = -1; side <= 1; side += 2) {
                    Plot p = beside(s, i, side, kind, age, steepest);
                    if (p != null) {
                        double w = wish.at(p) + effort(p);
                        if (w < least) {
                            least = w;
                            best = p;
                        }
                    }
                }
            }
        }
        return take(best);
    }

    /** The plot on one side of a street at its i-th point, as close to it as it fits, or null. */
    Plot beside(Street s, int i, int side, Kind kind, Age age, int steepest) {
        List<Spot> path = s.path();
        Spot a = path.get(Math.max(0, i - 3));
        Spot b = path.get(Math.min(path.size() - 1, i + 3));
        int nx = -(b.z() - a.z()) * side;
        int nz = (b.x() - a.x()) * side;
        if (nx == 0 && nz == 0) {
            return null;
        }
        // Away from the street, along whichever axis is nearer square to it.
        int ux = Math.abs(nx) >= Math.abs(nz) ? Integer.signum(nx) : 0;
        int uz = ux == 0 ? Integer.signum(nz) : 0;
        Spot p = path.get(i);
        for (int gap = 1; gap <= 5; gap++) {
            int off = s.width() / 2 + gap;
            Plot plot = plot(kind, age, p.x() + 1 + ux * off, p.z() + 1 + uz * off, ux, uz);
            if (fits(plot, steepest, false)) {
                return plot;
            }
        }
        return null;
    }

    /** The best free plot within a distance of a place, on a street or not, taken; or null. */
    Plot placeNear(Kind kind, Age age, double x, double z, int within, int steepest, Wish wish) {
        Plot best = null;
        double least = Double.POSITIVE_INFINITY;
        for (int dz = -within; dz <= within; dz += CELL) {
            for (int dx = -within; dx <= within; dx += CELL) {
                for (int s = 0; s < 4; s++) {
                    Plot p = plot(kind, age, (int) x + dx, (int) z + dz, STEPS[s][0], STEPS[s][1]);
                    double w = wish.at(p.middleX(), p.middleZ());
                    if (w >= least || !fits(p, steepest, kind.open) || !kind.open && !reachable(p)) {
                        continue;
                    }
                    w += effort(p);
                    if (w < least) {
                        least = w;
                        best = p;
                    }
                }
            }
        }
        return take(best);
    }

    /** From now on, buildings put anywhere ({@link #placeNear}) go only where a street from here can come. */
    void from(Spot middle) {
        region = new boolean[N * N];
        ArrayDeque<Integer> next = new ArrayDeque<>();
        next.add(cell(middle.x(), middle.z()));
        region[next.peek()] = true;
        while (!next.isEmpty()) {
            int c = next.poll();
            for (int s = 0; s < 4; s++) {
                int i = c % N + STEPS[s][0];
                int j = c / N + STEPS[s][1];
                if (i < 1 || j < 1 || i >= N - 1 || j >= N - 1) {
                    continue;
                }
                int m = j * N + i;
                if (!region[m] && on[m] != BUILT && on[m] != NOTHING && !narrow(m, 4)) {
                    region[m] = true;
                    next.add(m);
                }
            }
        }
    }

    /** Whether a street can come to a door. */
    private boolean reachable(Plot p) {
        Spot door = p.door();
        int c = cell(door.x(), door.z());
        // The door, and the ground in front of it once the building stands.
        int out = cell(door.x() + p.faceX() * CELL, door.z() + p.faceZ() * CELL);
        return region != null && region[c] && region[out] && on[c] != BUILT && on[c] != NOTHING && on[c] != WATER && !narrow(c, 4);
    }

    /** A plot whose front's middle is at (x, z), running back from there in direction (ux, uz). */
    Plot plot(Kind kind, Age age, int x, int z, int ux, int uz) {
        int w = ux != 0 ? kind.deep : kind.front;
        int d = ux != 0 ? kind.front : kind.deep;
        int left = ux > 0 ? x : ux < 0 ? x - w : x - w / 2;
        int top = uz > 0 ? z : uz < 0 ? z - d : z - d / 2;
        float low = Float.MAX_VALUE;
        float high = -Float.MAX_VALUE;
        for (int b = top; b < top + d + CELL; b += CELL) {
            for (int a = left; a < left + w + CELL; a += CELL) {
                float h = height[cell(Math.min(a, left + w - 1), Math.min(b, top + d - 1))];
                low = Math.min(low, h);
                high = Math.max(high, h);
            }
        }
        // Level with the ground at the door.
        int floor = (int) Math.floor(height[cell(x - ux, z - uz)]);
        return new Plot(kind, age, left, top, w, d, floor, (int) Math.floor(low), (int) Math.floor(high), -ux, -uz);
    }

    /** What building on a slope costs, in blocks one would rather go for gentler ground: most for legs. */
    private static double effort(Plot p) {
        return 1.5 * (p.high() - p.low()) + 8 * Math.max(0, p.floor() - p.low() - TownGround.FOOTING);
    }

    /** Whether a plot is on free ground all over, with a block to spare, and not too steep; a home, not too far above it either. */
    boolean fits(Plot p, int steepest, boolean mayMeetStreets) {
        if (p.high() - p.low() > steepest || p.kind().home() && p.floor() - p.low() > TownGround.legs(p.age()) || !inside(p.x(), p.z(), 8) || !inside(p.x() + p.width(), p.z() + p.depth(), 8)) {
            return false;
        }
        for (int z = p.z() - 1; z <= p.z() + p.depth(); z++) {
            for (int x = p.x() - 1; x <= p.x() + p.width(); x++) {
                byte b = on[cell(x, z)];
                if (b != FREE && !(mayMeetStreets && (b == STREET || b == CLEAR))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Gives a building's ground back. */
    void giveUp(Plot p) {
        plots.remove(p);
        for (int z = p.z(); z < p.z() + p.depth(); z++) {
            for (int x = p.x(); x < p.x() + p.width(); x++) {
                on[cell(x, z)] = FREE;
            }
        }
    }

    Plot take(Plot p) {
        if (p != null) {
            plots.add(p);
            for (int z = p.z(); z < p.z() + p.depth(); z++) {
                for (int x = p.x(); x < p.x() + p.width(); x++) {
                    on[cell(x, z)] = p.kind().open ? OPEN : BUILT;
                }
            }
        }
        return p;
    }
}
