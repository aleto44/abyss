package com.example.abyss.life;

import com.example.abyss.lib.LongTable;
import com.example.abyss.lib.MinQueue;
import com.example.abyss.world.World;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Finds ways for people on foot through the world as it is generated: down streets, up steps, through doorways and round
 * the furniture. It looks at the real blocks, generating what chunks it needs, so whatever is built can be walked as it
 * stands. Ground is taken in squares of half a block, heights in quarters.
 * <p>
 * One for each thread; those of one world share the {@link Blocks}, which can be let go once every way is found.
 * {@link KeptWalks} is one that remembers what it said the last time.
 */
class Walks {

    /** The world's blocks as generated, a chunk at a time; or as they are now ({@link Now}). */
    static class Blocks {
        private record Cells(long key, byte[] blocks, FineBlocks fine) {
        }

        private final long seed;
        private final ConcurrentHashMap<Long, Cells> chunks = new ConcurrentHashMap<>();
        /** The ones asked for last, by a few bits of where they are: nearly always it is one of those again. */
        private final Cells[] recent = new Cells[256];
        private final ThreadLocal<ProceduralGenerator> generators;
        private final ThreadLocal<VoxelData> data = ThreadLocal.withInitial(VoxelData::new);

        Blocks(long seed) {
            this.seed = seed;
            generators = ThreadLocal.withInitial(() -> new ProceduralGenerator(this.seed));
        }

        private Cells cells(int cx, int cy, int cz) {
            long key = (cx & 0x1FFFFFL) << 42 | (cz & 0x1FFFFFL) << 21 | cy & 0x1FFFFFL;
            int slot = (cx & 7) << 5 | (cz & 7) << 2 | cy & 3;
            Cells c = recent[slot];
            if (c != null && c.key == key) {
                return c;
            }
            c = chunks.get(key);
            if (c == null) {
                VoxelData d = data.get();
                generators.get().generateInto(d, cx, cy, cz);
                byte[] blocks = d.getBlocks().clone();
                c = new Cells(key, blocks, d.fine().finish(blocks));
                chunks.putIfAbsent(key, c);
            }
            recent[slot] = c;
            return c;
        }

        /** What is at a quarter cube. */
        int cube(int qx, int qy, int qz) {
            int x = qx >> 2;
            int y = qy >> 2;
            int z = qz >> 2;
            Cells c = cells(x >> 5, y >> 5, z >> 5);
            int i = (y & 31) << 10 | (z & 31) << 5 | x & 31;
            int id = c.blocks[i] & 0xFF;
            return id == VoxelType.FINE.ordinal() ? c.fine.cubeAt(i, FineBlocks.sub(qx & 3, qy & 3, qz & 3)) : id;
        }

        /** What block is there. */
        int block(int x, int y, int z) {
            return cells(x >> 5, y >> 5, z >> 5).blocks[(y & 31) << 10 | (z & 31) << 5 | x & 31] & 0xFF;
        }

        /** Which of the sixteen quarter cubes from one up are solid, a bit for each, and in sixteen more bits which are water. */
        final int column(int qx, int qy, int qz) {
            int out = 0;
            for (int k = 0; k < 16; ) {
                int id = block(qx >> 2, qy + k >> 2, qz >> 2);
                int n = Math.min(16 - k, 4 - (qy + k & 3));
                for (int to = k + n; k < to; k++) {
                    int c = id == VoxelType.FINE.ordinal() ? cube(qx, qy + k, qz) : id;
                    out |= VoxelType.isSolid(c) ? 1 << k : VoxelType.isWater(c) ? 0x10000 << k : 0;
                }
            }
            return out;
        }

        int chunks() {
            return chunks.size();
        }
    }

    /** The world as it stands, with all that was dug and built. What isn't loaded counts as rock. Main thread only. */
    static final class Now extends Blocks {
        private final World world;
        /** The doors that players built: a shut one is no wall to who can open it. */
        Gates gates;
        /** The town's doors: one that is locked is a wall while it is shut. */
        Doors doors;

        Now(World world) {
            super(0);
            this.world = world;
        }

        @Override
        int cube(int qx, int qy, int qz) {
            if (doors != null && doors.bars(qx, qy, qz)) {
                return VoxelType.STONE.ordinal();
            }
            int id = world.getCube(qx >> 2, qy >> 2, qz >> 2, FineBlocks.sub(qx & 3, qy & 3, qz & 3));
            return id == World.UNLOADED ? VoxelType.STONE.ordinal() : gates != null && VoxelType.isSolid(id) && gates.gives(qx, qy, qz, true) ? VoxelType.AIR.ordinal() : id;
        }

        @Override
        int block(int x, int y, int z) {
            int id = world.getBlock(x, y, z);
            return id == World.UNLOADED ? VoxelType.STONE.ordinal() : doors != null && doors.barsBlock(x, y, z) ? VoxelType.FINE.ordinal() : id;
        }
    }

    private static final int NONE = Integer.MIN_VALUE;
    /** Quarter blocks of room a person needs over their feet. */
    private static final int ROOM = 7;
    /** Squares looked at before a way is given up: enough for the furthest station. */
    private static final int MOST = 1_200_000;
    /** A place from which one gets to fewer squares than this is shut in. */
    private static final int SHUT = 1500;
    private static final int[][] STEPS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    /** The world, for whoever wants to know what is somewhere; and the same for itself. */
    final Blocks blocks;
    private final Blocks rock;
    /** What was found out so far: the floor of a square from a height, and whether a place is shut in, 1 or 0. */
    private final LongTable floors = new LongTable(1, 1 << 14);
    private final LongTable shutIn = new LongTable(1, 1 << 8);
    /** For one search at a time: what it costs to get to a square, and from which one; and who has been seen. */
    private final LongTable reached = new LongTable(2, 1 << 13);
    private final LongTable seen = new LongTable(0, 1 << 12);
    private final long[] waiting = new long[SHUT + 4];
    private final int[] columns = new int[4];
    int searched;

    Walks(Blocks blocks) {
        this(blocks, blocks);
    }

    /** @param rock the same world, for itself: what others ask of {@code blocks} can be told from what it asks */
    Walks(Blocks blocks, Blocks rock) {
        this.blocks = blocks;
        this.rock = rock;
    }

    /** What was found out about the ground is found out again: for a world that changes. */
    void forget() {
        floors.clear();
        shutIn.clear();
    }

    /**
     * The way towards a place, or as near to it as one gets after so many squares; null for nowhere at all. For those who don't
     * go by a plan.
     *
     * @param most how many squares to look at
     */
    Route toward(double x, double y, double z, double toX, double toY, double toZ, int most) {
        long from = stand(x, y, z, 1.2);
        if (from < 0) {
            return null;
        }
        long to = stand(toX, toY, toZ, 1.6);
        if (to < 0) {
            to = key((int) Math.floor(toX * 2), (int) Math.floor(toZ * 2), (int) Math.round(toY * 4));
        }
        List<Long> way = search(from, to, most, true);
        return way == null || way.size() < 2 ? null : trace(way);
    }

    private static long key(int i, int j, int h) {
        return (i + (1L << 20)) << 42 | (j + (1L << 20)) << 21 | h + (1L << 20);
    }

    private static int i(long key) {
        return (int) (key >>> 42) - (1 << 20);
    }

    private static int j(long key) {
        return (int) (key >>> 21 & 0x1FFFFF) - (1 << 20);
    }

    private static int h(long key) {
        return (int) (key & 0x1FFFFF) - (1 << 20);
    }

    /** What one would stand on in square (i, j) coming from height h, all in quarter blocks: no more than a block up or down. */
    private int floor(int i, int j, int h) {
        long k = key(i, j, h);
        int at = floors.find(k);
        if (at < 0) {
            int found = findFloor(i, j, h);
            at = floors.put(k);
            floors.cells[at + 1] = found;
        }
        return (int) floors.cells[at + 1];
    }

    private int findFloor(int i, int j, int h) {
        // Each of its four columns from under the lowest floor there could be to over the head of who stands on the highest.
        int from = h - 5;
        int high = 0;
        for (int q = 0; q < 4; q++) {
            int x = i * 2 + (q & 1);
            int z = j * 2 + (q >> 1);
            if (atPost(x, z)) {
                return NONE;
            }
            int c = columns[q] = rock.column(x, from, z);
            int at = 9;
            while (at > 0 && ((c >> at - 1 & 1) == 0 || !roomy(c, at))) {
                at--;
            }
            if (at == 0) {
                return NONE;
            }
            high = Math.max(high, at);
        }
        for (int c : columns) {
            if (!roomy(c, high)) {
                return NONE;
            }
        }
        return from + high;
    }

    /** Room for a body so far up a column ({@link Blocks#column}), and dry feet. */
    private static boolean roomy(int column, int at) {
        return (column >> at & (1 << ROOM) - 1) == 0 && (column >>> 16 + at & 1) == 0;
    }

    private boolean atPost(int x, int z) {
        return post > 0 && Math.abs((x + 0.5) / 4 - postX) < post && Math.abs((z + 0.5) / 4 - postZ) < post;
    }

    /** Something round that stands there and is no block, if anything: its middle, and how far to stay from it. */
    private double postX;
    private double postZ;
    private double post = -1;

    /** Nobody walks through the town's blood relic. */
    Walks round(TownMap map) {
        double[] at = map.relic();
        if (at != null) {
            postX = at[0];
            postZ = at[2];
            post = 0.8;
        }
        return this;
    }

    /** Room for a body, and dry feet. */
    private boolean roomy(int x, int y, int z) {
        if (atPost(x, z)) {
            return false;
        }
        for (int k = 0; k < ROOM; k++) {
            int c = rock.cube(x, y + k, z);
            if (VoxelType.isSolid(c) || k == 0 && c != VoxelType.AIR.ordinal() && VoxelType.isWater((byte) c)) {
                return false;
            }
        }
        return true;
    }

    /** The place nearest to one where a person can stand, within some blocks: a key, or -1. */
    long stand(double x, double y, double z, double within) {
        int ci = (int) Math.floor(x * 2);
        int cj = (int) Math.floor(z * 2);
        int h = (int) Math.round(y * 4);
        int reach = (int) Math.ceil(within * 2);
        long best = -1;
        double least = within * 2 + 0.01;
        for (int j = -reach; j <= reach; j++) {
            for (int i = -reach; i <= reach; i++) {
                double d = Math.hypot(ci + i + 0.5 - x * 2, cj + j + 0.5 - z * 2);
                if (d >= least) {
                    continue;
                }
                int f = floor(ci + i, cj + j, h);
                if (f != NONE) {
                    least = d + Math.abs(f - h) * 0.2;
                    best = key(ci + i, cj + j, f);
                }
            }
        }
        return best;
    }

    /** The height of the floor at an exact spot, a block up or down from where it is thought to be, if a body fits there; NaN if not. */
    double exact(double x, double y, double z) {
        int qx = (int) Math.floor(x * 4);
        int qz = (int) Math.floor(z * 4);
        int h = (int) Math.round(y * 4);
        for (int off = 0; off <= 8; off++) {
            int f = h + (off % 2 == 0 ? off / 2 : -(off + 1) / 2);
            if (VoxelType.isSolid(rock.cube(qx, f - 1, qz)) && roomy(qx, f, qz)) {
                return f / 4.0;
            }
        }
        return Double.NaN;
    }

    static double[] place(long key) {
        return new double[]{(i(key) + 0.5) / 2, h(key) / 4.0, (j(key) + 0.5) / 2};
    }

    /** Where a way starts, and which way it goes from there. */
    static double[] start(Route r) {
        double[] out = new double[4];
        r.point(0, out);
        return out;
    }

    /** Where things swing by overhead: x, z, a half length one way and the other. */
    private final List<double[]> swings = new ArrayList<>();

    /** From now on people go round here if they can. */
    void avoid(double x, double z, double wide, double deep) {
        swings.add(new double[]{x, z, wide, deep});
    }

    /** How hard a square is to walk on, for what is underfoot. */
    private double effort(int i, int j, int h) {
        for (double[] s : swings) {
            if (Math.abs(i * 0.5 - s[0]) < s[2] && Math.abs(j * 0.5 - s[1]) < s[3]) {
                return 9;
            }
        }
        int id = rock.cube(i * 2, h - 1, j * 2);
        VoxelType t = VoxelType.byId(id);
        return switch (t) {
            case GRASS, LEAVES -> 1.9;
            case CROP, MOSS -> 3;
            case SAND, DIRT -> 1.25;
            default -> 1;
        };
    }

    /** The way from one place to another, or null. */
    Route find(double[] from, double[] to) {
        long a = stand(from[0], from[1], from[2], 1.6);
        long b = stand(to[0], to[1], to[2], 1.6);
        return a < 0 || b < 0 ? null : find(a, b);
    }

    /** Ways found, by where they start: the way back is the same squares. */
    private Map<Long, Map<Long, List<Long>>> found = new HashMap<>();
    /** The same for carts, and whether one of those is being looked for. */
    private Map<Long, Map<Long, List<Long>>> foundWide = new HashMap<>();
    private boolean wide;

    /** A way for a cart, which needs room to both sides: further from walls and banks where it can be. */
    Route wide(double[] from, double[] to) {
        flip();
        try {
            return find(from, to);
        } finally {
            flip();
        }
    }

    private void flip() {
        wide = !wide;
        Map<Long, Map<Long, List<Long>>> other = foundWide;
        foundWide = found;
        found = other;
    }

    /** How much of what is one and a half blocks around a square would be in the way of a cart's wheels. */
    private int narrow(long at) {
        int out = 0;
        for (int s = 0; s < 12; s++) {
            int[] step = STEPS[s % 8];
            int far = s < 4 ? 3 : 2;
            int f = floor(i(at) + step[0] * far, j(at) + step[1] * far, h(at));
            out += f != NONE && Math.abs(f - h(at)) <= 2 ? 0 : s < 4 ? 1 : 2;
        }
        return out;
    }

    /** The top of what is under a point, from a block over it to two below, or NaN: a wall, or nothing. */
    double ground(double x, double y, double z) {
        int cx = (int) Math.floor(x * 4);
        int cz = (int) Math.floor(z * 4);
        int top = (int) Math.floor(y * 4) + 4;
        for (int k = top; k > top - 13; k--) {
            if (VoxelType.isSolid(rock.cube(cx, k, cz))) {
                return k == top ? Double.NaN : (k + 1) / 4.0;
            }
        }
        return Double.NaN;
    }

    Route find(long from, long to) {
        List<Long> way = squares(from, to);
        return way == null ? null : trace(way);
    }

    private List<Long> squares(long from, long to) {
        Map<Long, List<Long>> there = found.getOrDefault(from, Map.of());
        if (there.containsKey(to)) {
            return there.get(to);
        }
        Map<Long, List<Long>> back = found.getOrDefault(to, Map.of());
        if (back.containsKey(from)) {
            List<Long> way = back.get(from);
            return way == null ? null : way.reversed();
        }
        List<Long> way = byStreet(from, to);
        way = way == null ? search(from, to) : way;
        found.computeIfAbsent(from, k -> new HashMap<>()).put(to, way);
        return way;
    }

    /** How far it is on foot, in blocks, or infinitely far: takes much less time than the way itself. */
    double far(long from, long to) {
        List<Long> way = from == to ? List.of() : squares(from, to);
        if (way == null) {
            return Double.POSITIVE_INFINITY;
        }
        double sum = 0;
        for (int k = 1; k < way.size(); k++) {
            sum += Math.hypot(i(way.get(k)) - i(way.get(k - 1)), j(way.get(k)) - j(way.get(k - 1))) / 2;
        }
        return sum;
    }

    // ------------------------------------------------------------------ by the streets

    /** Blocks: from how far apart two places are reached by the streets, how far those may be from either, and between their corners. */
    private static final double LONG_WAY = 45;
    private static final double TO_STREET = 60;
    private static final double APART = 9;
    private static final double JOINED = 12;

    private final List<Long> joints = new ArrayList<>();
    private final List<List<Link>> links = new ArrayList<>();
    private final Set<Long> broken = new HashSet<>();

    /** From one joint of the streets to another, and how far that is. */
    private record Link(int to, double far) {
    }

    /** Adds a street or a path: long ways go by these, instead of being looked for all over the hills. */
    void street(TownMap.Way w) {
        int before = -1;
        double since = APART;
        int n = w.x().length;
        for (int k = 0; k < n; k++) {
            since += k == 0 ? 0 : Math.hypot(w.x()[k] - w.x()[k - 1], w.z()[k] - w.z()[k - 1]);
            if (since < APART && k < n - 1) {
                continue;
            }
            long at = -1;
            // It may lie higher than the ground it was planned on, or lower.
            for (int off = 0; off < 7 && (at < 0 || shut(at)); off++) {
                at = stand(w.x()[k], w.y()[k] + (off % 2 == 0 ? off : -off - 1) * 0.75, w.z()[k], 0.8);
            }
            if (at < 0 || shut(at)) {
                continue;
            }
            int me = joints.size();
            joints.add(at);
            links.add(new ArrayList<>());
            for (int other = 0; other < me; other++) {
                double far = apart(at, joints.get(other));
                if (other == before || far < JOINED) {
                    links.get(me).add(new Link(other, other == before ? far : far * 1.3 + 1));
                    links.get(other).add(new Link(me, other == before ? far : far * 1.3 + 1));
                }
            }
            before = me;
            since = 0;
        }
    }

    /** The same for points of x, y and z. */
    void street(List<double[]> points) {
        int n = points.size();
        TownMap.Way w = new TownMap.Way(new float[n], new float[n], new float[n]);
        for (int k = 0; k < n; k++) {
            w.x()[k] = (float) points.get(k)[0];
            w.y()[k] = (float) points.get(k)[1];
            w.z()[k] = (float) points.get(k)[2];
        }
        street(w);
    }

    private static double apart(long a, long b) {
        return Math.hypot(i(a) - i(b), j(a) - j(b)) / 2 + Math.abs(h(a) - h(b)) / 2.0;
    }

    /** To the nearest street, by the streets, and from there on; null if they don't lead there. */
    private List<Long> byStreet(long from, long to) {
        if (joints.isEmpty() || Math.hypot(i(from) - i(to), j(from) - j(to)) < LONG_WAY * 2 || shut(from) || shut(to)) {
            return null;
        }
        for (int attempt = 0; attempt < 40; attempt++) {
            List<Long> stops = corners(from, to);
            if (stops == null) {
                return null;
            }
            List<Long> way = new ArrayList<>(List.of(from));
            for (int k = 1; way != null && k < stops.size(); k++) {
                long a = stops.get(k - 1);
                long b = stops.get(k);
                List<Long> leg = a == b ? List.of(a) : leg(a, b);
                if (leg == null) {
                    broken.add(a * 31 + b);
                    broken.add(b * 31 + a);
                    way = null;
                } else {
                    way.addAll(leg.subList(1, leg.size()));
                }
            }
            if (way != null) {
                return way;
            }
        }
        return null;
    }

    private List<Long> leg(long a, long b) {
        List<Long> back = found.getOrDefault(b, Map.of()).get(a);
        if (back != null) {
            return back.reversed();
        }
        Map<Long, List<Long>> known = found.computeIfAbsent(a, k -> new HashMap<>());
        if (!known.containsKey(b)) {
            known.put(b, search(a, b));
        }
        return known.get(b);
    }

    /** The shortest way over the joints, as far as is known. */
    private List<Long> corners(long from, long to) {
        int n = joints.size();
        double[] cost = new double[n + 1];
        int[] before = new int[n + 1];
        Arrays.fill(cost, Double.POSITIVE_INFINITY);
        PriorityQueue<double[]> open = new PriorityQueue<>((p, q) -> Double.compare(p[0], q[0]));
        for (int k = 0; k < n; k++) {
            long at = joints.get(k);
            double d = apart(from, at);
            if (d < TO_STREET && !broken.contains(from * 31 + at)) {
                cost[k] = d * 2;
                before[k] = -1;
                open.add(new double[]{cost[k], k});
            }
        }
        while (!open.isEmpty()) {
            double[] o = open.poll();
            int k = (int) o[1];
            if (k == n) {
                List<Long> stops = new ArrayList<>(List.of(to));
                for (int at = before[n]; at >= 0; at = before[at]) {
                    stops.add(joints.get(at));
                }
                stops.add(from);
                return stops.reversed();
            }
            if (o[0] > cost[k]) {
                continue;
            }
            long at = joints.get(k);
            for (Link l : links.get(k)) {
                if (o[0] + l.far < cost[l.to] && !broken.contains(at * 31 + joints.get(l.to))) {
                    cost[l.to] = o[0] + l.far;
                    before[l.to] = k;
                    open.add(new double[]{cost[l.to], l.to});
                }
            }
            double last = apart(at, to);
            if (last < TO_STREET && o[0] + last * 2 < cost[n] && !broken.contains(at * 31 + to)) {
                cost[n] = o[0] + last * 2;
                before[n] = k;
                open.add(new double[]{cost[n], n});
            }
        }
        return null;
    }

    /** The corner of a street nearest to a place, or -1 if there is none within {@value #TO_STREET} blocks. */
    long joint(double x, double y, double z) {
        long best = -1;
        double least = TO_STREET;
        for (long k : joints) {
            double[] p = place(k);
            double d = Math.hypot(p[0] - x, p[2] - z) + Math.abs(p[1] - y) * 2;
            if (d < least && !shut(k)) {
                least = d;
                best = k;
            }
        }
        return best;
    }

    /** Whether a place is shut in: a roof, a cellar, a rock in a stream. Found out from its side, that takes no time. */
    private boolean shut(long at) {
        int known = shutIn.find(at);
        if (known >= 0) {
            return shutIn.cells[known + 1] != 0;
        }
        seen.clear();
        seen.put(at);
        waiting[0] = at;
        int next = 0;
        while (next < seen.size() && seen.size() < SHUT) {
            long k = waiting[next++];
            for (int s = 0; s < 4; s++) {
                int f = floor(i(k) + STEPS[s][0], j(k) + STEPS[s][1], h(k));
                long n = f == NONE ? -1 : key(i(k) + STEPS[s][0], j(k) + STEPS[s][1], f);
                if (n >= 0 && seen.find(n) < 0) {
                    waiting[seen.size()] = n;
                    seen.put(n);
                }
            }
        }
        boolean shut = next == seen.size();
        int here = shutIn.put(at);
        shutIn.cells[here + 1] = shut ? 1 : 0;
        return shut;
    }

    private List<Long> search(long from, long to) {
        double crow = Math.hypot(i(from) - i(to), j(from) - j(to));
        return search(from, to, (int) Math.min(MOST, 60_000 + 6 * crow * crow));
    }

    /** A way over open ground, given up soon: for somewhere that is as good as any other. */
    Route easy(long from, long to) {
        Map<Long, List<Long>> back = found.getOrDefault(to, Map.of());
        if (back.containsKey(from)) {
            List<Long> way = back.get(from);
            return way == null ? null : trace(way.reversed());
        }
        Map<Long, List<Long>> there = found.computeIfAbsent(from, k -> new HashMap<>());
        if (!there.containsKey(to)) {
            there.put(to, search(from, to, 25_000));
        }
        List<Long> way = there.get(to);
        return way == null ? null : trace(way);
    }

    private List<Long> search(long from, long to, int most) {
        return shut(to) || shut(from) ? null : search(from, to, most, false);
    }

    /** @param near whether the nearest that was found will do */
    private List<Long> search(long from, long to, int most, boolean near) {
        long nearest = from;
        double least = Double.POSITIVE_INFINITY;
        reached.clear();
        reached.put(from);
        MinQueue open = new MinQueue();
        open.add(0, 0, from);
        int ti = i(to);
        int tj = j(to);
        int done = 0;
        long[] next = new long[8];
        while (!open.isEmpty() && done < most) {
            long at = open.poll();
            double sofar = open.cost();
            if (at == to) {
                searched += done;
                return back(to);
            }
            if (sofar > Double.longBitsToDouble(reached.cells[reached.find(at) + 1])) {
                continue;
            }
            done++;
            int i = i(at);
            int j = j(at);
            int h = h(at);
            if (near) {
                double left = Math.hypot(i - ti, j - tj) + 0.4 * Math.abs(h - h(to));
                if (left < least) {
                    least = left;
                    nearest = at;
                }
            }
            int tight = 0;
            for (int s = 0; s < 8; s++) {
                int f = floor(i + STEPS[s][0], j + STEPS[s][1], h);
                next[s] = f == NONE ? -1 : key(i + STEPS[s][0], j + STEPS[s][1], f);
                tight += f == NONE ? 1 : 0;
            }
            for (int s = 0; s < 8; s++) {
                if (next[s] < 0 || s > 3 && (next[STEPS[s][0] > 0 ? 0 : 1] < 0 || next[STEPS[s][1] > 0 ? 2 : 3] < 0)) {
                    continue; // blocked, or cutting a corner
                }
                int rise = Math.abs(h(next[s]) - h);
                double c = sofar + (s > 3 ? 1.414 : 1) * effort(i(next[s]), j(next[s]), h(next[s])) + 0.3 * tight
                        + (rise > 2 ? 2.5 * rise : 0.35 * rise) + (wide ? 1.2 * narrow(next[s]) : 0);
                int old = reached.find(next[s]);
                if (old < 0 || c < Double.longBitsToDouble(reached.cells[old + 1])) {
                    old = old < 0 ? reached.put(next[s]) : old;
                    reached.cells[old + 1] = Double.doubleToRawLongBits(c);
                    reached.cells[old + 2] = at;
                    double away = Math.hypot(i(next[s]) - ti, j(next[s]) - tj);
                    open.add(c + away * 1.15, c, next[s]);
                }
            }
        }
        searched += done;
        return near ? back(nearest) : null;
    }

    /** The way the last search came to a square. */
    private List<Long> back(long to) {
        List<Long> way = new ArrayList<>();
        for (long k = to; k != 0; k = reached.cells[reached.find(k) + 2]) {
            way.add(k);
        }
        return way.reversed();
    }

    private Route trace(List<Long> way) {
        int n = way.size();
        float[] x = new float[n];
        float[] y = new float[n];
        float[] z = new float[n];
        for (int k = 0; k < n; k++) {
            double[] p = place(way.get(k));
            x[k] = (float) p[0];
            y[k] = (float) p[1];
            z[k] = (float) p[2];
        }
        return finish(x, y, z);
    }

    /** Rounds a way off and keeps it to the right, where there is room. */
    private Route finish(float[] x, float[] y, float[] z) {
        int n = x.length;
        float[] ax = x.clone();
        float[] az = z.clone();
        for (int pass = 0; pass < 3; pass++) {
            float[] bx = ax.clone();
            float[] bz = az.clone();
            for (int k = 1; k < n - 1; k++) {
                float mx = (ax[k - 1] + 2 * ax[k] + ax[k + 1]) / 4;
                float mz = (az[k - 1] + 2 * az[k] + az[k + 1]) / 4;
                if (free(mx, y[k], mz)) {
                    bx[k] = mx;
                    bz[k] = mz;
                }
            }
            ax = bx;
            az = bz;
        }
        float[] side = new float[n];
        for (int k = 2; k < n - 2; k++) {
            float dx = ax[k + 2] - ax[k - 2];
            float dz = az[k + 2] - az[k - 2];
            float d = (float) Math.max(0.01, Math.hypot(dx, dz));
            for (float s = 0.75f; s > 0.2f; s -= 0.25f) {
                if (free(ax[k] - dz / d * (s + 0.25f), y[k], az[k] + dx / d * (s + 0.25f)) && free(ax[k] - dz / d * s, y[k], az[k] + dx / d * s)) {
                    side[k] = s;
                    break;
                }
            }
        }
        for (int pass = 0; pass < 4; pass++) {
            float[] s = side.clone();
            for (int k = 1; k < n - 1; k++) {
                s[k] = Math.min(side[k], (side[k - 1] + 2 * side[k] + side[k + 1]) / 4);
            }
            side = s;
        }
        float[] ox = ax.clone();
        float[] oz = az.clone();
        for (int k = 1; k < n - 1; k++) {
            float dx = ax[k + 1] - ax[k - 1];
            float dz = az[k + 1] - az[k - 1];
            float d = (float) Math.max(0.01, Math.hypot(dx, dz));
            ox[k] = ax[k] - dz / d * side[k];
            oz[k] = az[k] + dx / d * side[k];
        }
        // Whatever cuts a corner after all goes back to the middle of its square, and so does what is next to it.
        for (int pass = 0; pass < 3; pass++) {
            for (int k = 1; k < n; k++) {
                if (!clear(ox[k - 1], y[k - 1], oz[k - 1], ox[k], y[k], oz[k])) {
                    ox[k - 1] = x[k - 1];
                    oz[k - 1] = z[k - 1];
                    ox[k] = x[k];
                    oz[k] = z[k];
                }
            }
        }
        return new Route(ox, y, oz);
    }

    /** Whether nothing is in the way of somebody's chest and head from one point to the next. */
    private boolean clear(float x, float y, float z, float toX, float toY, float toZ) {
        for (int k = 0; k <= 4; k++) {
            float t = k / 4f;
            int qx = (int) Math.floor((x + (toX - x) * t) * 4);
            int qz = (int) Math.floor((z + (toZ - z) * t) * 4);
            float up = y + (toY - y) * t;
            if (VoxelType.isSolid(rock.cube(qx, (int) Math.floor((up + 1.1) * 4), qz)) || VoxelType.isSolid(rock.cube(qx, (int) Math.floor((up + 1.6) * 4), qz))) {
                return false;
            }
        }
        return true;
    }

    private boolean free(double x, double y, double z) {
        int h = (int) Math.round(y * 4);
        int f = findFloor((int) Math.floor(x * 2), (int) Math.floor(z * 2), h);
        return f != NONE && Math.abs(f - h) <= 2;
    }

    /** A way by points, and how far along each is. */
    static final class Route {
        final float[] x;
        final float[] y;
        final float[] z;
        final float[] at;

        Route(float[] x, float[] y, float[] z) {
            this.x = x;
            this.y = y;
            this.z = z;
            at = new float[x.length];
            for (int k = 1; k < x.length; k++) {
                at[k] = at[k - 1] + (float) Math.hypot(x[k] - x[k - 1], z[k] - z[k - 1]);
            }
        }

        float length() {
            return at[at.length - 1];
        }

        /** Where one is after so many blocks: x, y, z and the way it goes there, in radians. */
        void point(double s, double[] out) {
            int i = Arrays.binarySearch(at, (float) s);
            i = Math.clamp(i < 0 ? -i - 2 : i, 0, Math.max(0, at.length - 2));
            int j = Math.min(at.length - 1, i + 1);
            double t = at[j] > at[i] ? Math.clamp((s - at[i]) / (at[j] - at[i]), 0, 1) : 0;
            out[0] = x[i] + (x[j] - x[i]) * t;
            out[1] = y[i] + (y[j] - y[i]) * t;
            out[2] = z[i] + (z[j] - z[i]) * t;
            // The way it goes over a block or so, not from one point to the next.
            int a = Math.max(0, i - 1);
            int b = Math.min(at.length - 1, j + 1);
            out[3] = Math.atan2(z[b] - z[a], x[b] - x[a]);
        }

        Route then(Route o) {
            float[] nx = join(x, o.x);
            float[] ny = join(y, o.y);
            float[] nz = join(z, o.z);
            return new Route(nx, ny, nz);
        }

        private static float[] join(float[] a, float[] b) {
            float[] out = Arrays.copyOf(a, a.length + b.length);
            System.arraycopy(b, 0, out, a.length, b.length);
            return out;
        }

        /** Whether some of it is as steep as stairs: nothing for a cart. */
        boolean steep() {
            double[] a = new double[4];
            double[] b = new double[4];
            for (double d = 0; d + 8 < length(); d += 2) {
                point(d, a);
                point(d + 8, b);
                if (Math.abs(b[1] - a[1]) > 4) {
                    return true;
                }
            }
            return false;
        }

        /** Along a path that is already there, a little to the right of its middle. */
        static Route path(float[] px, float[] py, float[] pz, boolean back, float right) {
            int n = px.length;
            float[] x = new float[n];
            float[] y = new float[n];
            float[] z = new float[n];
            for (int k = 0; k < n; k++) {
                int i = back ? n - 1 - k : k;
                int a = Math.max(0, i - 1);
                int b = Math.min(n - 1, i + 1);
                float dx = (px[b] - px[a]) * (back ? -1 : 1);
                float dz = (pz[b] - pz[a]) * (back ? -1 : 1);
                float d = (float) Math.max(0.01, Math.hypot(dx, dz));
                x[k] = px[i] - dz / d * right;
                y[k] = py[i];
                z[k] = pz[i] + dx / d * right;
            }
            return new Route(x, y, z);
        }
    }
}
