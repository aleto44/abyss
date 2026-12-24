package com.example.abyss.world.gen.island;

import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.gen.Kept;
import com.example.abyss.world.gen.PerSeed;
import com.example.abyss.world.gen.gardens.Floaters;
import com.example.abyss.world.gen.gardens.GardensShape;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

/**
 * Where the island's water is, worked out from rain: a drainage pass over the ground, once per
 * seed. Rain falls everywhere and the water runs downhill, most of it unseen in the soil. It fills the
 * few big hollows until they overflow; from there it runs on as a stream, and pours off where that
 * reaches an edge. So every stream comes from a lake, a waterfall or a spring, and every waterfall has a
 * stream behind it.
 * <ul>
 *   <li><b>Grids</b>: the town slope round the pit (square cells of {@value #SURFACE_CELL}
 *       blocks), which falls towards the pit's lip, and each ledge level in the pit (a ring of
 *       cells about {@value #LEDGE_CELL} blocks round and out from the wall), whose tops fall
 *       gently towards their edge.</li>
 *   <li><b>Flow</b>: Priority-Flood with a small rise ({@link #EPS}): starting from where water
 *       leaves a grid (the pit, the crest, a ledge's edge), the lowest cell next to what is
 *       known is taken in next, so a hollow is filled to the height it overflows at. Each cell
 *       drains to the cell that took it in, and the water reaching it is added up down that
 *       tree.</li>
 *   <li><b>Lakes</b>: a hollow of the town slope at least {@value #LAKE_MIN_CELLS} cells big holds water if
 *       enough drains into it for a stream to run out again (less, and it is dry). Most lie in the basins
 *       {@link Vales} makes, which water from the foot of the crater wall feeds as well as rain.</li>
 *   <li><b>Streams</b>: below a lake, a fall's landing or a spring, wherever at least {@value #STREAM_MIN}
 *       blocks² drain through, wider for more. Its water is level from bank to bank and only ever steps
 *       down: the ground is cut or built up to fit it ({@link Channel}).</li>
 *   <li><b>Waterfalls</b>: past an edge the water goes on out and down ({@link Builder#cascade}):
 *       down steps as rapids (short sheets), and wherever there is room below as a sheet of
 *       {@link VoxelType#WATERFALL}, as wide as the stream, with a pool where it lands, fall after
 *       fall until it reaches a ledge, whose streams it joins. Water that finds nothing below it
 *       thins out as it falls and is gone after a while, the later the more of it there is
 *       ({@link Builder#dissipate}); what leaves the island's floor does so through the Hanging Gardens.</li>
 *   <li><b>Springs</b>: water comes out of the rock only where it has a way out: one in
 *       {@value #SPRING_ONE_IN} of the grottos at the back of the ledges, each with a pool at its mouth and as much
 *       water as {@value #SPRING} blocks² of rain.</li>
 * </ul>
 * Kept as runs of blocks per column ({@link Hydrology}), so chunks only stamp the water in; lakes
 * and streams also show in distant terrain. Sheets have no faces: the renderer draws them from
 * the same numbers ({@link Waterfalls}). Shared and read-only once built.
 */
final class IslandWater {

    /** Blocks cleared above the water and above cut banks. Trees are never planted there. */
    private static final int CLEAR = 3;
    /** Cell sizes of the town slope's and the ledges' grids, in blocks. */
    static final int SURFACE_CELL = 4;
    static final int LEDGE_CELL = 3;
    /** The town slope's grid reaches this far from the axis: about to the crest. */
    static final float SURFACE_REACH = 1950f;
    /** Ledge cells start this far out from the wall and stop this far short of the edge. */
    private static final float LEDGE_INNER = 3f;
    private static final float LEDGE_MARGIN = 3f;
    /** Rise per cell across filled hollows, so their water still finds the way out. */
    private static final float EPS = 1e-3f;
    /** Catchment, in blocks² of rain, for a stream and for a waterfall. */
    static final float STREAM_MIN = 60_000f;
    static final float FALL_MIN = STREAM_MIN;
    /** How deep a hollow must be under the height it overflows at to hold a lake, and the smallest and largest lake. */
    private static final float LAKE_DEPTH = 2f;
    static final int LAKE_MIN_CELLS = 100;
    private static final int LAKE_MAX_CELLS = 3000;
    /** How far from the pit's lip a lake keeps. */
    private static final float LAKE_OFF_LIP = 80f;
    /** The shortest drop that makes a sheet; anything less is a step in the rapids. */
    static final int FALL_DROP = 7;
    /** What a grotto's spring gives, as blocks² of rain, and how many grottos there are to a spring. */
    static final float SPRING = STREAM_MIN;
    static final int SPRING_ONE_IN = 4;
    /** One waterfall's sheet. */
    static final class Fall implements java.io.Serializable {
        /** Where the water leaves the edge: the middle of the lip, at height {@code top}. */
        float ox;
        float oz;
        /** Unit vectors: out from the lip into the pit, and across the sheet. */
        float ux;
        float uz;
        float px;
        float pz;
        float halfWidth;
        /** The sheet runs from {@code top} down to {@code bottom}. */
        int top;
        int bottom;
        /** Where its water would all have turned to spray, and over how many blocks above that it thins out. */
        int end = Integer.MIN_VALUE / 2;
        int fray = 1;
        /** Whether it frays out instead of landing. */
        boolean frays;
        /** How far past (ox, oz) the ground under the lip can reach: the water drawn starts falling there. */
        float lead = 0.75f;
        /** Whether it lands on a floating island. */
        boolean adrift;
        /** Whether it is the first its stream makes on the way down from its lip. */
        boolean first;
        /** The water it carries, as blocks² of rain, and where it pours from (-1 the town slope). */
        float flow;
        int level;
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;

        /** How far out from the lip the water has been carried after falling {@code drop} blocks. */
        static float arc(float drop) {
            return Math.min(9f, 0.75f * (float) Math.sqrt(drop));
        }

        /** The sheet's thickness and half-width after falling {@code drop} blocks: it spreads. */
        static float thickness(float drop) {
            return 2.5f + Math.min(3.5f, drop / 90f);
        }

        float spread(float drop) {
            return halfWidth + Math.min(7f, drop / 35f);
        }

        /** Whether the sheet fills the point (x, y, z); its sides are ragged. */
        boolean sheetAt(float x, int y, float z) {
            if (y > top || y < bottom) {
                return false;
            }
            float drop = top - y;
            float rx = x - ox;
            float rz = z - oz;
            float a = rx * ux + rz * uz - arc(drop);
            if (a < 0f || a > thickness(drop)) {
                return false;
            }
            float l = Math.abs(rx * px + rz * pz);
            float hw = spread(drop);
            if (l > hw) {
                return false;
            }
            if (l > hw - 1.5f && drop > 4f) { // whole at the lip, where it meets the stream
                int h = IslandShape.mix(IslandShape.mix((int) x * 31 + (int) z, y, 0x5EE7), (int) x, (int) z);
                if ((h & 1) == 0) {
                    return false;
                }
            }
            return !frayedAt((int) x, y, (int) z);
        }

        void grow(int x, int y, int z) {
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
            maxZ = Math.max(maxZ, z);
        }

        boolean overlaps(int x0, int y0, int z0, int x1, int y1, int z1) {
            return maxX >= x0 && minX <= x1 && maxY >= y0 && minY <= y1 && maxZ >= z0 && minZ <= z1;
        }

        /** Whether the sheet's block at height y has frayed away; a hash decides per block. */
        boolean frayedAt(int x, int y, int z) {
            if (y >= end + fray) {
                return false;
            }
            float keep = (y - end) / (float) fray;
            int h = IslandShape.mix(IslandShape.mix(x * 31 + z, y, 0xFA11), x, z);
            return ((h >>> 8) & 1023) / 1023f > keep * keep;
        }
    }

    // What a run of blocks is made into.
    private static final int AIR = 0;
    private static final int WATER = 1;
    private static final int GRASS = 2;
    private static final int DIRT = 3;
    private static final int ROCK = 4;
    private static final int RAPID = 5;

    /** All of one island's water. */
    static final class Hydrology implements java.io.Serializable {
        final List<Fall> falls;
        /** Where water goes down a step of three to six blocks: only their line, width and height count. */
        final List<Fall> rapids;
        /**
         * What the water changes, per chunk column: runs of three ints, x | z &lt;&lt; 5 | kind &lt;&lt; 10
         * (within the chunk column), then the lowest and the highest block. Sorted by x and z; of
         * two runs over one block the later holds.
         */
        private final int[][] runs;
        /** The first chunk column of {@link #runs}, and how many there are along x. */
        private final int firstX;
        private final int firstZ;
        private final int across;
        /** The town slope's lakes for distant terrain: water's top block per cell, or MIN_VALUE. */
        private final int[] lakeTop;
        private final int surfaceCells;
        /** Per distant-terrain level (stride 1 &lt;&lt; level), the streams' surface heights in each voxel column. */
        private transient List<LongMap<IntArray>> distant;
        final int lakes;
        final int springs;
        final int streamBlocks;

        Hydrology(List<Fall> falls, List<Fall> rapids, Map<Long, int[]> runs, int[] lakeTop, int surfaceCells,
                  List<LongMap<IntArray>> distant, int lakes, int springs, int streamBlocks) {
            this.falls = falls;
            this.rapids = rapids;
            // In a plain square of them: they are asked for millions of times while the town is planned.
            int[] x = runs.keySet().stream().mapToInt(k -> (int) (k >> 32)).toArray();
            int[] z = runs.keySet().stream().mapToInt(Long::intValue).toArray();
            firstX = Arrays.stream(x).min().orElse(0);
            firstZ = Arrays.stream(z).min().orElse(0);
            across = Arrays.stream(x).max().orElse(0) - firstX + 1;
            this.runs = new int[across * (Arrays.stream(z).max().orElse(0) - firstZ + 1)][];
            runs.forEach((k, v) -> this.runs[(k.intValue() - firstZ) * across + (int) (k >> 32) - firstX] = v);
            this.lakeTop = lakeTop;
            this.surfaceCells = surfaceCells;
            this.distant = distant;
            this.lakes = lakes;
            this.springs = springs;
            this.streamBlocks = streamBlocks;
        }

        // For a file (Kept): the tables are libGDX's, which don't know how to be written.

        private void writeObject(java.io.ObjectOutputStream out) throws java.io.IOException {
            out.defaultWriteObject();
            out.writeInt(distant.size());
            for (LongMap<IntArray> level : distant) {
                long[] at = level.keys().toArray().toArray();
                out.writeObject(at);
                out.writeObject(Arrays.stream(at).mapToObj(k -> level.get(k).toArray()).toArray(int[][]::new));
            }
        }

        private void readObject(java.io.ObjectInputStream in) throws java.io.IOException, ClassNotFoundException {
            in.defaultReadObject();
            distant = new ArrayList<>();
            for (int n = in.readInt(); n > 0; n--) {
                long[] at = (long[]) in.readObject();
                int[][] heights = (int[][]) in.readObject();
                LongMap<IntArray> level = new LongMap<>(at.length);
                for (int i = 0; i < at.length; i++) {
                    level.put(at[i], new IntArray(heights[i]));
                }
                distant.add(level);
            }
        }

        @Override
        public String toString() {
            return String.format("%d lakes, %d springs, %d waterfalls (%d from the town slope), %d rapids, %d blocks of stream", lakes,
                    springs, falls.size(), falls.stream().filter(f -> f.level < 0).count(), rapids.size(), streamBlocks);
        }

        /** What the water changes in the chunk column block column (x, z) is in, or null. */
        private int[] runsAt(int x, int z) {
            int i = (x >> 5) - firstX;
            int at = ((z >> 5) - firstZ) * across + i;
            return i < 0 || i >= across || at < 0 || at >= runs.length ? null : runs[at];
        }

        /** Whether the generator puts still water at block (x, y, z). */
        boolean isWater(int x, int y, int z) {
            int kind = -1;
            int[] list = runsAt(x, z);
            for (int i = first(list, x, z); i >= 0 && i < list.length && (list[i] & 1023) == at(x, z); i += 3) {
                if (y >= list[i + 1] && y <= list[i + 2]) {
                    kind = list[i] >> 10;
                }
            }
            return kind == WATER;
        }

        /** Whether the ground at column (x, z) was changed for the water near height y: no tree stands there. */
        boolean touches(int x, int y, int z) {
            int[] list = runsAt(x, z);
            for (int i = first(list, x, z); i >= 0 && i < list.length && (list[i] & 1023) == at(x, z); i += 3) {
                if (y >= list[i + 1] - 2 && y <= list[i + 2] + 1) {
                    return true;
                }
            }
            return false;
        }

        private static int at(int x, int z) {
            return (x & 31) | (z & 31) << 5;
        }

        /** Where column (x, z)'s runs start in a chunk column's list, or -1. */
        private static int first(int[] list, int x, int z) {
            if (list == null) {
                return -1;
            }
            int want = at(x, z);
            int lo = 0;
            int hi = list.length / 3;
            while (lo < hi) {
                int mid = (lo + hi) >>> 1;
                if ((list[3 * mid] & 1023) < want) {
                    lo = mid + 1;
                } else {
                    hi = mid;
                }
            }
            return 3 * lo < list.length ? 3 * lo : -1;
        }

        /** The top block of a town-slope lake at column (x, z), or MIN_VALUE: for distant terrain. */
        int lakeTop(int x, int z) {
            return lakeTop(lakeTop, surfaceCells, x, z);
        }

        private static int lakeTop(int[] lakeTop, int surfaceCells, int x, int z) {
            int i = Math.floorDiv(x + (int) SURFACE_REACH, SURFACE_CELL);
            int j = Math.floorDiv(z + (int) SURFACE_REACH, SURFACE_CELL);
            if (i < 0 || j < 0 || i >= surfaceCells || j >= surfaceCells) {
                return Integer.MIN_VALUE;
            }
            return lakeTop[j * surfaceCells + i];
        }

        /** The heights of the streams running through the distant voxel column holding (x, z), or null. */
        IntArray streamsAt(int x, int z, int stride) {
            int level = Integer.numberOfTrailingZeros(stride);
            return level >= distant.size() ? null
                    : distant.get(level).get(columnKey(Math.floorDiv(x, stride), Math.floorDiv(z, stride)));
        }
    }

    private static final Map<Long, Hydrology> BY_SEED = PerSeed.map();

    private IslandWater() {
    }

    /** The water of the island with this seed, worked out on first use. */
    static Hydrology forSeed(long seed) {
        return BY_SEED.computeIfAbsent(seed, s -> Kept.of("water", s, Hydrology.class, () -> new Builder(s).build(), IslandWater.class));
    }

    /** The waterfalls of the island with this seed, the biggest first. */
    static List<Fall> falls(long seed) {
        return forSeed(seed).falls;
    }

    // ------------------------------------------------------------------ packing

    private static long columnKey(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
    }

    // ------------------------------------------------------------------ the flow on a grid

    /**
     * A grid's cells: their heights, which take part ({@code land}), which are where water
     * leaves ({@code exit}; land next to one drains into it), and their neighbours.
     */
    private interface Grid {
        int size();

        boolean land(int c);

        boolean exit(int c);

        float height(int c);

        /** Writes the neighbours of c to out (-1 for none) and returns how many slots. */
        int neighbours(int c, int[] out);
    }

    /** What Priority-Flood found on a grid. */
    private static final class Flow {
        static final int OUT = -2;

        final float[] filled;
        /** Cell each drains to: another cell, {@link #OUT} into an exit, or -1 (never reached). */
        final int[] down;
        /** The exit cell each cell with {@code down == OUT} drains into, else -1. */
        final int[] exitVia;
        /** Water reaching each cell, blocks² of rain. */
        final float[] acc;
        /** The cells reached, each after the one it drains to. */
        int[] order;
        int count;

        Flow(int n) {
            filled = new float[n];
            down = new int[n];
            exitVia = new int[n];
            acc = new float[n];
        }
    }

    /** Priority-Flood+ε on g, with rain and inflow (blocks²) per cell. */
    private static Flow flow(Grid g, float[] rain) {
        int n = g.size();
        Flow f = new Flow(n);
        Arrays.fill(f.down, -1);
        Arrays.fill(f.exitVia, -1);
        boolean[] seen = new boolean[n];
        Heap heap = new Heap(f.filled);
        int[] nb = new int[8];
        for (int c = 0; c < n; c++) {
            if (!g.land(c)) {
                continue;
            }
            int k = g.neighbours(c, nb);
            int via = -1;
            float low = Float.MAX_VALUE;
            for (int i = 0; i < k; i++) {
                if (nb[i] >= 0 && g.exit(nb[i]) && g.height(nb[i]) < low) {
                    via = nb[i];
                    low = g.height(nb[i]);
                }
            }
            if (via >= 0) {
                f.filled[c] = g.height(c);
                f.down[c] = Flow.OUT;
                f.exitVia[c] = via;
                seen[c] = true;
                heap.push(c);
            }
        }
        int[] order = new int[n];
        int count = 0;
        while (!heap.isEmpty()) {
            int c = heap.pop();
            order[count++] = c;
            int k = g.neighbours(c, nb);
            for (int i = 0; i < k; i++) {
                int m = nb[i];
                if (m < 0 || seen[m] || !g.land(m)) {
                    continue;
                }
                seen[m] = true;
                f.filled[m] = Math.max(g.height(m), f.filled[c] + EPS);
                f.down[m] = c;
                heap.push(m);
            }
        }
        f.order = order;
        f.count = count;
        for (int i = 0; i < count; i++) {
            f.acc[order[i]] = rain[order[i]];
        }
        for (int i = count - 1; i >= 0; i--) {
            int c = order[i];
            if (f.down[c] >= 0) {
                f.acc[f.down[c]] += f.acc[c];
            }
        }
        return f;
    }

    /** A binary heap of cells by key, lowest first. */
    private static final class Heap {
        private final float[] key;
        private int[] items = new int[1024];
        private int size;

        Heap(float[] key) {
            this.key = key;
        }

        boolean isEmpty() {
            return size == 0;
        }

        void push(int c) {
            if (size == items.length) {
                items = Arrays.copyOf(items, size * 2);
            }
            int i = size++;
            while (i > 0) {
                int p = (i - 1) >> 1;
                if (key[items[p]] <= key[c]) {
                    break;
                }
                items[i] = items[p];
                i = p;
            }
            items[i] = c;
        }

        int pop() {
            int top = items[0];
            int last = items[--size];
            int i = 0;
            while (true) {
                int l = 2 * i + 1;
                if (l >= size) {
                    break;
                }
                int r = l + 1;
                int m = r < size && key[items[r]] < key[items[l]] ? r : l;
                if (key[items[m]] >= key[last]) {
                    break;
                }
                items[i] = items[m];
                i = m;
            }
            items[i] = last;
            return top;
        }
    }

    // ------------------------------------------------------------------ building

    /**
     * The water's bed on one level, column by column. Stretches of stream, ponds and rapids are laid
     * over each other; each column follows the one it lies deepest inside. {@link Builder#dig}
     * then makes the ground fit.
     */
    private static final class Channel {
        /** How far past the water's edge the ground is shaped into a bank. */
        static final float BANK = 4f;

        static final class Spot {
            /** Distance past the water's edge: negative in the water. */
            float past = Float.MAX_VALUE;
            /** The water's top block, how deep it is, and how far up water pours down on it from a step above. */
            int level;
            int depth;
            int pours;
            /** Whether it is part of the way down a cascade, whose drops have sheets of their own. */
            boolean cascade;
        }

        final LongMap<Spot> spots = new LongMap<>();

        private void lay(int x, int z, float past, int level, int depth, int pours) {
            if (past > BANK) {
                return;
            }
            long key = columnKey(x, z);
            Spot s = spots.get(key);
            if (s == null) {
                spots.put(key, s = new Spot());
            }
            if (past < s.past) {
                s.past = past;
                s.level = level;
                s.depth = depth;
                s.pours = pours;
            }
        }

        /** A stretch of stream from (x0, z0) at level l0 to (x1, z1) at l1. */
        void stretch(float x0, float z0, int l0, float x1, float z1, int l1, float hw) {
            float sx = x1 - x0;
            float sz = z1 - z0;
            float len2 = Math.max(sx * sx + sz * sz, 1e-6f);
            float reach = hw + BANK;
            for (int z = (int) Math.floor(Math.min(z0, z1) - reach); z <= Math.max(z0, z1) + reach; z++) {
                for (int x = (int) Math.floor(Math.min(x0, x1) - reach); x <= Math.max(x0, x1) + reach; x++) {
                    float cx = x + 0.5f - x0;
                    float cz = z + 0.5f - z0;
                    float t = Math.max(0f, Math.min(1f, (cx * sx + cz * sz) / len2));
                    float d = (float) Math.hypot(cx - sx * t, cz - sz * t);
                    lay(x, z, d - hw, Math.round(l0 + (l1 - l0) * t), hw > 4f && d < hw - 2f ? 2 : 1, Integer.MIN_VALUE);
                }
            }
        }

        /** A pond round (px, pz), with a wavering shore and a bed {@code deep} blocks down in the middle. */
        void pond(float px, float pz, int level, float radius, int deep, int hash) {
            float a3 = (hash & 255) / 40f;
            float a5 = ((hash >>> 8) & 255) / 40f;
            float reach = radius * 1.3f + BANK;
            for (int z = (int) Math.floor(pz - reach); z <= pz + reach; z++) {
                for (int x = (int) Math.floor(px - reach); x <= px + reach; x++) {
                    float dx = x + 0.5f - px;
                    float dz = z + 0.5f - pz;
                    float d = (float) Math.hypot(dx, dz);
                    float a = (float) Math.atan2(dz, dx);
                    float rim = radius * (1f + 0.16f * (float) Math.sin(3 * a + a3) + 0.1f * (float) Math.sin(5 * a + a5));
                    float in = Math.min(1f, d / rim);
                    lay(x, z, d - rim, level, 1 + Math.round((deep - 1) * (1f - in * in)), Integer.MIN_VALUE);
                }
            }
        }

        /**
         * Where a column's water stands more than two blocks over its neighbour's, water pours down
         * between them, a rapid one block wide (a cascade's own drops have theirs already); and only a column with water all round it is more than a block deep.
         */
        void join(List<Fall> rapids) {
            for (LongMap.Entry<Spot> e : new LongMap.Entries<Spot>(spots)) {
                Spot s = e.value;
                if (s.past > 0f) {
                    continue;
                }
                int x = (int) (e.key >> 32);
                int z = (int) e.key;
                for (int i = 0; i < 4; i++) {
                    Spot o = spots.get(columnKey(x + (i == 0 ? 1 : i == 1 ? -1 : 0), z + (i == 2 ? 1 : i == 3 ? -1 : 0)));
                    if (o == null || o.past <= 0f && o.level < s.level) {
                        s.depth = 1;
                    }
                    if (o != null && o.past <= 0f && s.level - o.level > 2 && !(s.cascade && o.cascade)) {
                        o.pours = Math.max(o.pours, s.level);
                        int ux = i == 0 ? 1 : i == 1 ? -1 : 0;
                        int uz = i == 2 ? 1 : i == 3 ? -1 : 0;
                        Fall rapid = rapid(x + 0.5f + 0.5f * ux, z + 0.5f + 0.5f * uz, ux, uz, s.level, o.level, 0.5f);
                        rapid.lead = 0.05f;
                        rapids.add(rapid);
                    }
                }
            }
        }

        /** Forgets what lies past a lip: ahead of (x, z) along (ux, uz), within {@code side} of that line. */
        void clearAhead(float x, float z, float ux, float uz, float side) {
            float reach = side + 8f;
            for (int bz = (int) Math.floor(z - reach); bz <= z + reach; bz++) {
                for (int bx = (int) Math.floor(x - reach); bx <= x + reach; bx++) {
                    float cx = bx + 0.5f - x;
                    float cz = bz + 0.5f - z;
                    if (cx * ux + cz * uz > 0.5f && Math.abs(cx * uz - cz * ux) <= side) {
                        spots.remove(columnKey(bx, bz));
                    }
                }
            }
        }

        /**
         * Part of the way down a cascade: the strip from {@code t0} to {@code t1} blocks along
         * (ux, uz) from (x, z), {@code hw} blocks to either side. Water stands at {@code level},
         * and pours down on it from {@code pours}.
         */
        void step(float x, float z, float ux, float uz, float t0, float t1, float hw, int level, int depth, int pours) {
            float mx = x + ux * 0.5f * (t0 + t1);
            float mz = z + uz * 0.5f * (t0 + t1);
            float reach = hw + 2f + 0.5f * (t1 - t0) + 1f;
            for (int bz = (int) Math.floor(mz - reach); bz <= mz + reach; bz++) {
                for (int bx = (int) Math.floor(mx - reach); bx <= mx + reach; bx++) {
                    float cx = bx + 0.5f - x;
                    float cz = bz + 0.5f - z;
                    float t = cx * ux + cz * uz;
                    float side = Math.abs(cx * uz - cz * ux);
                    if (t > t0 && t <= t1 && side <= hw + 2f) {
                        lay(bx, bz, side - hw, level, depth, pours);
                        Spot s = spots.get(columnKey(bx, bz));
                        if (s != null && s.level == level) {
                            s.cascade = true;
                        }
                    }
                }
            }
        }
    }

    /** Where a fall from above comes down on a ledge: the middle, the ground there, the water and the pool. */
    private record Landing(float x, float z, int ground, float flow, float pool) {
    }

    /** Builds one island's water. */
    private static final class Builder {
        private final IslandProcessor island;
        private final GardensShape gardens;
        private final Floaters floaters;
        private final IslandShape shape;
        private final List<Fall> falls = new ArrayList<>();
        private final List<Fall> rapids = new ArrayList<>();
        private final Map<Long, IntArray> runs = new HashMap<>();
        /** Every column with stream or pond water on it, and its level: x, z, level each. */
        private final IntArray wet = new IntArray();
        /** Water arriving at each ledge level from falls above. */
        private final List<List<Landing>> inflow = new ArrayList<>();
        private final ThreadLocal<IslandProcessor> islands;
        private final float[] ledgeOut = new float[2];
        private int lakes;
        private int springs;
        private int streamBlocks;
        private int[] lakeTop = new int[0];
        private int surfaceCells;

        Builder(long seed) {
            this.island = new IslandProcessor(seed, false);
            this.gardens = new GardensShape(seed, island.shape());
            this.floaters = new Floaters(seed);
            this.islands = ThreadLocal.withInitial(() -> new IslandProcessor(seed, false));
            this.shape = island.shape();
            for (int k = 0; k < IslandShape.LEDGES; k++) {
                inflow.add(new ArrayList<>());
            }
        }

        Hydrology build() {
            surface();
            for (int k = 0; k < IslandShape.LEDGES; k++) {
                ledgeLevel(k);
            }
            Map<Long, int[]> sorted = new HashMap<>();
            runs.forEach((k, v) -> sorted.put(k, sort(v)));
            falls.sort((a, b) -> Float.compare(b.flow, a.flow));
            return new Hydrology(List.copyOf(falls), List.copyOf(rapids), sorted, lakeTop, surfaceCells, distant(), lakes, springs,
                    streamBlocks);
        }

        private void run(int x, int z, int kind, int y0, int y1) {
            if (y1 >= y0) {
                runs.computeIfAbsent(columnKey(Math.floorDiv(x, 32), Math.floorDiv(z, 32)), k -> new IntArray(96))
                        .addAll((x & 31) | (z & 31) << 5 | kind << 10, y0, y1);
            }
        }

        /** Runs by column, those of one column in the order they were added. */
        private static int[] sort(IntArray v) {
            int[] start = new int[1025];
            for (int i = 0; i < v.size; i += 3) {
                start[(v.items[i] & 1023) + 1] += 3;
            }
            for (int i = 0; i < 1024; i++) {
                start[i + 1] += start[i];
            }
            int[] out = new int[v.size];
            for (int i = 0; i < v.size; i += 3) {
                int at = start[v.items[i] & 1023];
                System.arraycopy(v.items, i, out, at, 3);
                start[v.items[i] & 1023] += 3;
            }
            return out;
        }

        /** How many of a distant voxel's s × s columns must be wet for it to show as water, per level. */
        private static final int[] DISTANT_MIN = {1, 1, 2, 7, 28, 170};

        private List<LongMap<IntArray>> distant() {
            List<LongMap<IntArray>> out = new ArrayList<>();
            for (int level = 0; level < DISTANT_MIN.length; level++) {
                int s = 1 << level;
                // Per voxel column: height and count for each water surface in it.
                LongMap<IntArray> tally = new LongMap<>();
                for (int i = 0; level > 0 && i < wet.size; i += 3) {
                    long key = columnKey(Math.floorDiv(wet.get(i), s), Math.floorDiv(wet.get(i + 1), s));
                    int y = wet.get(i + 2);
                    IntArray t = tally.get(key);
                    if (t == null) {
                        tally.put(key, t = new IntArray(2));
                    }
                    int j = 0;
                    while (j < t.size && Math.abs(t.get(j) - y) > 24) {
                        j += 2;
                    }
                    if (j == t.size) {
                        t.addAll(y, 1);
                    } else {
                        t.items[j + 1]++;
                    }
                }
                LongMap<IntArray> kept = new LongMap<>();
                for (LongMap.Entry<IntArray> e : new LongMap.Entries<IntArray>(tally)) {
                    IntArray ys = new IntArray(1);
                    for (int j = 0; j < e.value.size; j += 2) {
                        if (e.value.get(j + 1) >= DISTANT_MIN[level]) {
                            ys.add(e.value.get(j));
                        }
                    }
                    if (ys.size > 0) {
                        kept.put(e.key, ys);
                    }
                }
                out.add(kept);
            }
            return out;
        }

        // -------------------------------------------------------------- fitting the ground to the water

        /** Furthest above and below the water its ground is looked for. */
        private static final int GROUND_UP = 16;
        private static final int GROUND_DOWN = 9;
        private static final int CLIFF = 8;

        /**
         * Writes a channel's water, and makes the ground fit it: cut down where it stands higher,
         * with banks sloping up; built up where it is lower, under the water and along its edge,
         * so no water stands with its side bare.
         */
        private void dig(Channel channel) {
            channel.join(rapids);
            long[] keys = channel.spots.keys().toArray().toArray();
            Arrays.sort(keys);
            int[][] made = new int[keys.length][];
            IntStream.range(0, keys.length).parallel().forEach(i -> made[i] =
                    dig(channel.spots.get(keys[i]), (int) (keys[i] >> 32), (int) keys[i]));
            for (int i = 0; i < keys.length; i++) {
                int x = (int) (keys[i] >> 32);
                int z = (int) keys[i];
                for (int j = 0; j < made[i].length; j += 3) {
                    run(x, z, made[i][j], made[i][j + 1], made[i][j + 2]);
                }
                Channel.Spot s = channel.spots.get(keys[i]);
                if (s.past <= 0f) {
                    wet.addAll(x, z, s.level);
                    streamBlocks++;
                }
            }
        }

        /** One column of a channel: kind, lowest and highest block of each run. */
        private int[] dig(Channel.Spot s, int x, int z) {
            IslandProcessor isle = islands.get();
            IslandProcessor.Column c = isle.column(x, z, 1);
            int level = s.level;
            // The ground: the highest solid block with air over it, near the water's level.
            int ground = Integer.MIN_VALUE;
            boolean roofed = isle.typeAt(c, level + GROUND_UP, 1) != VoxelType.AIR;
            for (int y = level + GROUND_UP; y >= level - GROUND_DOWN; y--) {
                if (VoxelType.isSolid(isle.typeAt(c, y, 1).id())) {
                    ground = y;
                    break;
                }
            }
            // Higher than a bank is a cliff: the water runs into its foot and leaves the rest standing.
            roofed |= ground > level + CLIFF;
            boolean soft = ground != Integer.MIN_VALUE && !roofed && isle.typeAt(c, ground, 1) == VoxelType.GRASS;
            IntArray out = new IntArray(12);
            if (s.past <= 0f) {
                int bed = level - s.depth;
                if (ground > bed && !VoxelType.isSolid(isle.typeAt(c, bed, 1).id())) {
                    out.addAll(ROCK, bed - 2, bed); // through a rim that hangs over open air
                }
                if (ground < bed) {
                    // Ground just under it is filled up; over open air, a lip of rock three deep.
                    out.addAll(soft ? DIRT : ROCK, ground == Integer.MIN_VALUE ? bed - 2 : ground, bed);
                }
                out.addAll(AIR, level + 1, (roofed ? level : Math.max(ground, level)) + CLEAR);
                out.addAll(WATER, bed + 1, level);
                if (s.pours > level) {
                    out.addAll(RAPID, level + 1, s.pours);
                }
                return out.toArray();
            }
            int high = level + (int) Math.ceil(1.2f * s.past);
            int low = level - (s.past <= 1.5f ? 0 : (int) Math.ceil(1.5f * (s.past - 1.5f)));
            if (ground > high && !roofed) {
                out.addAll(AIR, high + 1, ground + CLEAR);
                if (soft) {
                    out.addAll(GRASS, high, high);
                }
            } else if (ground < low) {
                if (ground != Integer.MIN_VALUE) {
                    out.addAll(soft ? DIRT : ROCK, ground, low - 1);
                    out.addAll(soft ? GRASS : ROCK, low, low);
                } else if (s.past <= 1.5f) {
                    out.addAll(ROCK, level - 2, level);
                }
            }
            return out.toArray();
        }

        // -------------------------------------------------------------- streams

        /** Ground height at a point, for one grid. */
        private interface Ground {
            float at(float x, float z);
        }

        /**
         * Lays a grid's streams into {@code channel}: the water of every cell that drains
         * {@link #STREAM_MIN} or more and is {@code drawn}, down to the lips. One that no lake and no fall
         * feeds is a spring, and starts in a pool.
         * {@code px} and {@code pz} are the cells' middles, and come back moved to the stream's
         * smoothed course; {@code lake} holds each lake cell's level (MIN_VALUE elsewhere), and
         * {@code from} the level water arrives at from a fall (MAX_VALUE elsewhere). Returns each
         * cell's water level.
         */
        private int[] streams(Channel channel, Flow f, boolean[] drawn, float[] px, float[] pz, int[] lake, int[] from,
                              Ground ground, float pondMin, float pondMax) {
            int n = px.length;
            int[] up = new int[n];
            Arrays.fill(up, -1);
            boolean[] stream = new boolean[n];
            for (int i = 0; i < f.count; i++) {
                int c = f.order[i];
                stream[c] = drawn[c] && f.acc[c] >= STREAM_MIN;
            }
            for (int i = 0; i < f.count; i++) {
                int c = f.order[i];
                int d = f.down[c];
                if (d >= 0 && (stream[c] || lake[c] != Integer.MIN_VALUE) && (up[d] < 0 || f.acc[c] > f.acc[up[d]])) {
                    up[d] = c;
                }
            }
            // The grid only knows eight directions: ease the corners out of the course.
            for (int pass = 0; pass < 3; pass++) {
                float[] ox = px.clone();
                float[] oz = pz.clone();
                for (int i = 0; i < f.count; i++) {
                    int c = f.order[i];
                    int d = f.down[c];
                    if (stream[c] && d >= 0 && up[c] >= 0) {
                        px[c] = 0.25f * ox[up[c]] + 0.5f * ox[c] + 0.25f * ox[d];
                        pz[c] = 0.25f * oz[up[c]] + 0.5f * oz[c] + 0.25f * oz[d];
                    }
                }
            }
            // Levels, from the heads down: as low as the lower bank, and never higher than upstream.
            int[] level = from.clone();
            for (int i = f.count - 1; i >= 0; i--) {
                int c = f.order[i];
                if (lake[c] != Integer.MIN_VALUE) {
                    level[c] = lake[c];
                } else if (stream[c]) {
                    int d = f.down[c] >= 0 ? f.down[c] : c;
                    int e = f.down[d] >= 0 ? f.down[d] : d;
                    int b = up[c] >= 0 ? up[c] : c;
                    float dx = px[e] - px[b];
                    float dz = pz[e] - pz[b];
                    float len = Math.max((float) Math.hypot(dx, dz), 1e-3f);
                    float hw = streamHalfWidth(f.acc[c]) + 1.5f;
                    float middle = ground.at(px[c], pz[c]);
                    float low = middle;
                    for (float l = -hw; l <= hw; l += hw / 3f) {
                        low = Math.min(low, ground.at(px[c] - dz / len * l, pz[c] + dx / len * l));
                    }
                    level[c] = Math.min(level[c], (int) Math.floor(Math.max(low, middle - 3f)));
                } else {
                    continue;
                }
                if (f.down[c] >= 0) {
                    level[f.down[c]] = Math.min(level[f.down[c]], level[c]);
                }
            }
            // A stream never runs up into a lake: near one it stands at least as high.
            for (int i = 0; i < f.count; i++) {
                int c = f.order[i];
                int d = f.down[c];
                if (stream[c] && lake[c] == Integer.MIN_VALUE && d >= 0 && (stream[d] || lake[d] != Integer.MIN_VALUE)) {
                    level[c] = Math.max(level[c], level[d]);
                }
            }
            for (int i = 0; i < f.count; i++) {
                int c = f.order[i];
                int d = f.down[c];
                if (!stream[c]) {
                    continue;
                }
                float hw = streamHalfWidth(f.acc[c]);
                if (d >= 0) {
                    // Between two cells of one lake there is nothing to lay.
                    if (lake[c] == Integer.MIN_VALUE || lake[d] == Integer.MIN_VALUE) {
                        channel.stretch(px[c], pz[c], level[c], px[d], pz[d], level[d], hw);
                    }
                }
                if (lake[c] == Integer.MIN_VALUE && up[c] < 0 && from[c] == Integer.MAX_VALUE) {
                    // A spring: the stream runs out of a pool just uphill, smaller on steep ground.
                    int e = c;
                    for (int k = 0; k < 4 && f.down[e] >= 0; k++) {
                        e = f.down[e];
                    }
                    float dx = px[c] - px[e];
                    float dz = pz[c] - pz[e];
                    float len = Math.max((float) Math.hypot(dx, dz), 1e-3f);
                    int hash = IslandShape.mix(Math.round(px[c]), Math.round(pz[c]), 0x90D);
                    float want = pondMin + (pondMax - pondMin) * ((hash >>> 16) & 255) / 255f;
                    float steep = e == c ? 0f : Math.max(0f, (ground.at(px[c], pz[c]) - ground.at(px[e], pz[e])) / len);
                    float radius = Math.max(pondMin * 0.6f, Math.min(want, 4f / Math.max(steep, 0.05f)));
                    if (e == c) {
                        len = 1f;
                    }
                    channel.pond(px[c] + dx / len * 0.7f * radius, pz[c] + dz / len * 0.7f * radius, level[c], radius,
                            radius > 8f ? 4 : 3, hash);
                }
            }
            return level;
        }

        // -------------------------------------------------------------- the town slope

        private float surfaceX(int c, int n) {
            return -SURFACE_REACH + (c % n + 0.5f) * SURFACE_CELL;
        }

        private float surfaceZ(int c, int n) {
            return -SURFACE_REACH + (c / n + 0.5f) * SURFACE_CELL;
        }

        private void surface() {
            int n = (int) Math.ceil(2 * SURFACE_REACH / SURFACE_CELL);
            surfaceCells = n;
            float[] h = new float[n * n];
            // 0 not in the grid, 1 land, 2 the pit, 3 the sea or past the crest
            byte[] kind = new byte[n * n];
            IntStream.range(0, n).parallel().forEach(j -> {
                for (int i = 0; i < n; i++) {
                    int c = j * n + i;
                    float x = surfaceX(c, n);
                    float z = surfaceZ(c, n);
                    float r = (float) Math.sqrt(x * x + z * z);
                    float inv = 1f / Math.max(r, 1f);
                    float pitR = shape.pitRadius(x * inv, z * inv);
                    if (r < pitR - 30f) {
                        kind[c] = 0;
                    } else if (r < pitR) {
                        kind[c] = 2;
                        h[c] = -1000f;
                    } else {
                        h[c] = shape.height(x, z);
                        kind[c] = (byte) (r > SURFACE_REACH - SURFACE_CELL || h[c] < 1f ? 3 : 1);
                    }
                }
            });
            Grid grid = new Grid() {
                public int size() {
                    return n * n;
                }

                public boolean land(int c) {
                    return kind[c] == 1;
                }

                public boolean exit(int c) {
                    return kind[c] >= 2;
                }

                public float height(int c) {
                    return h[c];
                }

                public int neighbours(int c, int[] out) {
                    int i = c % n;
                    int j = c / n;
                    int k = 0;
                    for (int dj = -1; dj <= 1; dj++) {
                        for (int di = -1; di <= 1; di++) {
                            if (di == 0 && dj == 0) {
                                continue;
                            }
                            int a = i + di;
                            int b = j + dj;
                            out[k++] = a < 0 || b < 0 || a >= n || b >= n ? -1 : b * n + a;
                        }
                    }
                    return k;
                }
            };
            float[] rain = new float[n * n];
            for (int c = 0; c < rain.length; c++) {
                rain[c] = kind[c] == 1 ? SURFACE_CELL * SURFACE_CELL : 0f;
            }
            for (float[] b : shape.lakeBasins()) {
                int c = Math.floorDiv((int) (b[1] + SURFACE_REACH), SURFACE_CELL) * n + Math.floorDiv((int) (b[0] + SURFACE_REACH), SURFACE_CELL);
                rain[c] += STREAM_MIN;
            }
            Flow f = flow(grid, rain);
            // Only what ends in the pit runs as a stream; what goes over the crest is left out.
            boolean[] drawn = new boolean[n * n];
            for (int i = 0; i < f.count; i++) {
                int c = f.order[i];
                drawn[c] = f.down[c] >= 0 ? drawn[f.down[c]] : kind[f.exitVia[c]] == 2;
            }
            int[] lake = surfaceLakes(grid, f, n, h);
            boolean[] fed = below(f, c -> lake[c] != Integer.MIN_VALUE && f.acc[c] >= STREAM_MIN);
            for (int c = 0; c < n * n; c++) {
                drawn[c] &= fed[c];
            }
            float[] px = new float[n * n];
            float[] pz = new float[n * n];
            for (int c = 0; c < n * n; c++) {
                px[c] = surfaceX(c, n);
                pz[c] = surfaceZ(c, n);
            }
            int[] from = new int[n * n];
            Arrays.fill(from, Integer.MAX_VALUE);
            Channel channel = new Channel();
            int[] level = streams(channel, f, drawn, px, pz, lake, from, shape::height, 0f, 0f);
            pour(channel, f, drawn, px, pz, level, -1);
            // In a lake there is water already, and a bank would stand in it.
            for (long key : channel.spots.keys().toArray().toArray()) {
                int x = (int) (key >> 32);
                int z = (int) key;
                int top = lakeTopAt(x, z);
                if (top != Integer.MIN_VALUE && Math.floor(shape.height(x, z)) < top) {
                    channel.spots.remove(key);
                }
            }
            dig(channel);
        }

        private int lakeTopAt(int x, int z) {
            return Hydrology.lakeTop(lakeTop, surfaceCells, x, z);
        }

        /** The cells water from a source runs through: the sources and all below them. */
        private static boolean[] below(Flow f, IntPredicate source) {
            boolean[] fed = new boolean[f.down.length];
            for (int i = f.count - 1; i >= 0; i--) {
                int c = f.order[i];
                fed[c] |= source.test(c);
                if (fed[c] && f.down[c] >= 0) {
                    fed[f.down[c]] = true;
                }
            }
            return fed;
        }

        /** Marks the town slope's lakes, writes their water, and keeps their tops for distant terrain. */
        private int[] surfaceLakes(Grid g, Flow f, int n, float[] h) {
            boolean[] lake = new boolean[n * n];
            int[] level = new int[n * n];
            Arrays.fill(level, Integer.MIN_VALUE);
            boolean[] done = new boolean[n * n];
            boolean[] inRing = new boolean[n * n];
            lakeTop = new int[n * n];
            Arrays.fill(lakeTop, Integer.MIN_VALUE);
            int[] nb = new int[8];
            IntArray part = new IntArray();
            // From where each hollow overflows inwards: the cells it fills are those under that height.
            for (int o = 0; o < f.count; o++) {
                int s = f.order[o];
                if (done[s] || f.filled[s] <= h[s]) {
                    continue;
                }
                float spill = f.filled[f.down[s]];
                part.clear();
                part.add(s);
                done[s] = true;
                float fed = 0f;
                float deepest = 0f;
                for (int at = 0; at < part.size; at++) {
                    int c = part.get(at);
                    fed = Math.max(fed, f.acc[c]);
                    deepest = Math.max(deepest, spill - h[c]);
                    int k = g.neighbours(c, nb);
                    for (int i = 0; i < k; i++) {
                        int m = nb[i];
                        if (m >= 0 && g.land(m) && !done[m] && h[m] < spill && f.filled[m] >= spill) {
                            done[m] = true;
                            part.add(m);
                        }
                    }
                }
                if (deepest < LAKE_DEPTH || part.size < LAKE_MIN_CELLS || part.size > LAKE_MAX_CELLS || fed < STREAM_MIN
                        || !onSlope(s, n)) {
                    continue; // a puddle, too big to fill, too little rain, or a bad place for one: dry
                }
                lakes++;
                // The water stands level with where it overflows.
                int top = (int) Math.floor(spill);
                IntArray cells = new IntArray(part);
                for (int i = 0; i < part.size; i++) {
                    int c = part.get(i);
                    if (Math.floor(h[c]) < top) { // else too shallow for a block of water: the stream out is cut through it
                        lake[c] = true;
                        level[c] = top;
                    }
                }
                // And the ring round it that stands at least as high as that: block by block, some
                // of its columns dip below the water too.
                for (int i = 0; i < part.size; i++) {
                    int k = g.neighbours(part.get(i), nb);
                    for (int q = 0; q < k; q++) {
                        int m = nb[q];
                        if (m >= 0 && g.land(m) && !lake[m] && !inRing[m] && h[m] >= spill - 0.25f) {
                            inRing[m] = true;
                            cells.add(m);
                        }
                    }
                }
                for (int i = 0; i < cells.size; i++) {
                    int c = cells.get(i);
                    lakeTop[c] = top;
                    int bx = (int) -SURFACE_REACH + (c % n) * SURFACE_CELL;
                    int bz = (int) -SURFACE_REACH + (c / n) * SURFACE_CELL;
                    for (int z = bz; z < bz + SURFACE_CELL; z++) {
                        for (int x = bx; x < bx + SURFACE_CELL; x++) {
                            int ground = (int) Math.floor(shape.height(x, z));
                            if (ground >= top) {
                                continue;
                            }
                            run(x, z, AIR, top + 1, top + CLEAR);
                            run(x, z, WATER, ground + 1, top);
                        }
                    }
                }
            }
            return level;
        }

        /** Whether a cell is neither on the crater wall, whose peaks have hollows all over, nor right by the lip. */
        private boolean onSlope(int c, int n) {
            float x = surfaceX(c, n);
            float z = surfaceZ(c, n);
            float r = (float) Math.sqrt(x * x + z * z);
            float pitR = shape.pitRadius(x / r, z / r);
            return r > pitR + LAKE_OFF_LIP && r < shape.wallFoot(x / r, z / r, pitR) + 30f;
        }

        // -------------------------------------------------------------- the ledges

        private void ledgeLevel(int k) {
            int na = (int) Math.ceil(2 * Math.PI * IslandShape.PIT_RADIUS / LEDGE_CELL);
            int ns = (int) Math.ceil(IslandShape.LEDGE_MAX_REACH / LEDGE_CELL);
            float[] reach = new float[na];
            float[] top0 = new float[na];
            float[] edge = new float[na];
            float[] dxs = new float[na];
            float[] dzs = new float[na];
            float[] out = new float[2];
            for (int a = 0; a < na; a++) {
                float angle = (float) (-Math.PI + (a + 0.5) * 2 * Math.PI / na);
                float dx = (float) Math.cos(angle);
                float dz = (float) Math.sin(angle);
                float pitR = shape.pitRadius(dx, dz);
                shape.ledge(k, angle, dx, dz, pitR, out);
                reach[a] = out[0];
                top0[a] = out[1];
                edge[a] = IslandShape.wallRadius((int) Math.floor(out[1]), pitR);
                dxs[a] = dx;
                dzs[a] = dz;
            }
            int n = na * ns;
            float[] h = new float[n];
            boolean[] land = new boolean[n];
            IntStream.range(0, na).parallel().forEach(a -> {
                for (int j = 0; j < ns; j++) {
                    float s = LEDGE_INNER + (j + 0.5f) * LEDGE_CELL;
                    if (reach[a] < 12f || s > reach[a] - LEDGE_MARGIN) {
                        continue;
                    }
                    float r = edge[a] - s;
                    int c = j * na + a;
                    land[c] = true;
                    h[c] = top0[a] - 0.04f * s + shape.ledgeSurface(r * dxs[a], r * dzs[a]);
                }
            });
            Grid grid = new Grid() {
                public int size() {
                    return n;
                }

                public boolean land(int c) {
                    return land[c];
                }

                public boolean exit(int c) {
                    return !land[c];
                }

                public float height(int c) {
                    return land[c] ? h[c] : -1e9f;
                }

                public int neighbours(int c, int[] o) {
                    int a = c % na;
                    int j = c / na;
                    int q = 0;
                    for (int dj = -1; dj <= 1; dj++) {
                        for (int da = -1; da <= 1; da++) {
                            if (da == 0 && dj == 0) {
                                continue;
                            }
                            int b = j + dj;
                            // Towards the wall there is rock, not an edge to pour over.
                            o[q++] = b < 0 || b >= ns ? -1 : b * na + Math.floorMod(a + da, na);
                        }
                    }
                    return q;
                }
            };
            float[] rain = new float[n];
            for (int c = 0; c < n; c++) {
                rain[c] = land[c] ? LEDGE_CELL * LEDGE_CELL : 0f;
            }
            // Springs where some of the grottos open at the back of the ledge (counted once, at a grotto's first cell).
            boolean[] source = new boolean[n];
            for (int a = 0; a < na; a++) {
                if (!land[a]) {
                    continue;
                }
                float floor = top0[a];
                int y = (int) Math.floor(floor) + 3;
                float angle = (float) (-Math.PI + (a + 0.5) * 2 * Math.PI / na);
                float prev = angle - (float) (2 * Math.PI / na);
                if (shape.grotto(k, angle, edge[a] + 4f, 4f, y, floor)
                        && !shape.grotto(k, prev, edge[a] + 4f, 4f, y, floor)
                        && Integer.remainderUnsigned(IslandShape.mix(shape.seed(), k, a) >>> 5, SPRING_ONE_IN) == 0) {
                    rain[a] += SPRING;
                    source[a] = true;
                    springs++;
                }
            }
            // The falls from above that land here, each in its pool.
            Channel channel = new Channel();
            int[] from = new int[n];
            Arrays.fill(from, Integer.MAX_VALUE);
            List<Landing> landings = inflow.get(k);
            int[] into = new int[landings.size()];
            for (int i = 0; i < into.length; i++) {
                Landing in = landings.get(i);
                into[i] = ledgeCell(in.x, in.z, na, ns, land, edge);
                if (into[i] >= 0) {
                    rain[into[i]] += in.flow;
                    source[into[i]] = true;
                    from[into[i]] = Math.min(from[into[i]], in.ground);
                }
            }
            Flow f = flow(grid, rain);
            boolean[] drawn = below(f, c -> source[c]);
            float[] px = new float[n];
            float[] pz = new float[n];
            int[] lake = new int[n];
            Arrays.fill(lake, Integer.MIN_VALUE);
            for (int c = 0; c < n; c++) {
                px[c] = cellX(c, na, edge, dxs);
                pz[c] = cellZ(c, na, edge, dzs);
            }
            int[] level = streams(channel, f, drawn, px, pz, lake, from, (x, z) -> ledgeHeight(k, x, z), 5f, 7f);
            for (int i = 0; i < into.length; i++) {
                Landing in = landings.get(i);
                channel.pond(in.x, in.z, in.ground, in.pool, 3, IslandShape.mix(Math.round(in.x), Math.round(in.z), k));
                if (into[i] >= 0) {
                    channel.stretch(in.x, in.z, in.ground, px[into[i]], pz[into[i]], level[into[i]], streamHalfWidth(in.flow));
                }
            }
            pour(channel, f, drawn, px, pz, level, k);
            dig(channel);
        }

        private static float cellX(int c, int na, float[] edge, float[] dxs) {
            int a = c % na;
            return (edge[a] - LEDGE_INNER - (c / na + 0.5f) * LEDGE_CELL) * dxs[a];
        }

        private static float cellZ(int c, int na, float[] edge, float[] dzs) {
            int a = c % na;
            return (edge[a] - LEDGE_INNER - (c / na + 0.5f) * LEDGE_CELL) * dzs[a];
        }

        /** The ledge cell at (x, z) on a level's grid, or the nearest one nearer the wall; -1 if none. */
        private static int ledgeCell(float x, float z, int na, int ns, boolean[] land, float[] edge) {
            float angle = (float) Math.atan2(z, x);
            int a = Math.floorMod((int) Math.floor((angle + Math.PI) / (2 * Math.PI) * na), na);
            float r = (float) Math.sqrt(x * x + z * z);
            int j = Math.min(ns - 1, Math.max(0, (int) Math.floor((edge[a] - r - LEDGE_INNER) / LEDGE_CELL)));
            for (; j >= 0; j--) {
                if (land[j * na + a]) {
                    return j * na + a;
                }
            }
            return -1;
        }

        /** The height of ledge k's ground at (x, z), as the generator makes it. */
        private float ledgeHeight(int k, float x, float z) {
            float r = (float) Math.sqrt(x * x + z * z);
            float inv = 1f / Math.max(r, 1f);
            float dx = x * inv;
            float dz = z * inv;
            float pitR = shape.pitRadius(dx, dz);
            shape.ledge(k, (float) Math.atan2(z, x), dx, dz, pitR, ledgeOut);
            float top = ledgeOut[1] + shape.ledgeSurface(x, z);
            float s = IslandShape.wallRadius((int) Math.floor(top), pitR) - r;
            ledgeIn = s;
            return top - 0.04f * Math.max(s, 0f);
        }

        /** How far in from the wall the last {@link #ledgeHeight} was. */
        private float ledgeIn;

        // -------------------------------------------------------------- over the edge

        /** Sends every stream that reaches a lip of level k (-1 the town slope) over it. */
        private void pour(Channel channel, Flow f, boolean[] drawn, float[] px, float[] pz, int[] level, int k) {
            List<Lip> lips = new ArrayList<>();
            for (int i = 0; i < f.count; i++) {
                int c = f.order[i];
                if (drawn[c] && f.down[c] == Flow.OUT && f.acc[c] >= STREAM_MIN) {
                    lips.add(new Lip(px[c], pz[c], level[c], f.acc[c]));
                }
            }
            lips.sort((a, b) -> Float.compare(b.flow, a.flow));
            List<Lip> kept = new ArrayList<>();
            outer:
            for (Lip lip : lips) {
                for (int i = 0; i < kept.size(); i++) {
                    Lip big = kept.get(i);
                    if (Math.hypot(big.x - lip.x, big.z - lip.z)
                            < streamHalfWidth(big.flow) + streamHalfWidth(lip.flow) + 4f) {
                        // Side by side: the smaller runs into the bigger, and they fall as one.
                        int low = Math.min(big.level, lip.level);
                        channel.stretch(lip.x, lip.z, lip.level, big.x, big.z, low, streamHalfWidth(lip.flow));
                        kept.set(i, new Lip(big.x, big.z, low, big.flow + lip.flow));
                        continue outer;
                    }
                }
                kept.add(lip);
            }
            for (Lip lip : kept) {
                cascade(channel, lip, k);
            }
        }

        private record Lip(float x, float z, int level, float flow) {
        }

        /** Furthest out from its lip a cascade is followed. */
        private static final int CASCADE_REACH = 260;

        /**
         * Takes a stream from its lip on level k down the pit, straight out towards the axis: along
         * the ground where it is flat, down its steps as rapids, and as a sheet wherever it can fall
         * {@value IslandWater#FALL_DROP} blocks or more, with a pool under it to go on from. It ends
         * on a lower ledge, on the island's floor, or as spray.
         */
        private void cascade(Channel channel, Lip lip, int k) {
            float r = (float) Math.hypot(lip.x, lip.z);
            float ux = -lip.x / r;
            float uz = -lip.z / r;
            float hw = streamHalfWidth(lip.flow);
            channel.clearAhead(lip.x, lip.z, ux, uz, hw + Channel.BANK);
            int y = lip.level;
            float t = 0f;
            boolean first = true;
            while (t < CASCADE_REACH && y > IslandShape.FLOOR_Y) {
                float nx = lip.x + ux * (t + 1f);
                float nz = lip.z + uz * (t + 1f);
                int ground = under(nx, nz, y, 6);
                if (y - ground >= 3 && !covered(nx, nz, y)) {
                    Fall fall = sheet(lip.x + ux * (t + 0.5f), lip.z + uz * (t + 0.5f), ux, uz, y, hw, lip.flow);
                    if (fall != null) {
                        fall.level = k;
                        fall.first = first;
                        first = false;
                        falls.add(fall);
                        clearPath(fall);
                        if (fall.frays || fall.bottom <= IslandShape.FLOOR_Y + 1 || fall.adrift) {
                            return;
                        }
                        int land = fall.bottom - 1;
                        float drop = fall.top - fall.bottom;
                        float out = Fall.arc(drop) + Fall.thickness(drop) / 2f;
                        float cx = fall.ox + ux * out;
                        float cz = fall.oz + uz * out;
                        float pool = Math.min(11f, fall.spread(drop) + 1.5f);
                        if (joins(cx, land, cz, k, lip.flow, pool)) {
                            return;
                        }
                        float lipT = t + 0.5f;
                        t = lipT + out;
                        channel.step(lip.x, lip.z, ux, uz, lipT + 0.5f, t + 2.5f, hw, land, 2, Integer.MIN_VALUE);
                        t = t + 2f;
                        y = land;
                        continue;
                    }
                }
                int level = covered(nx, nz, y) ? y : Math.min(y, Math.max(ground, y - 6));
                channel.step(lip.x, lip.z, ux, uz, t + 0.5f, t + 1.5f, hw, level, 1, y - level > 2 ? y : Integer.MIN_VALUE);
                if (y - level > 2) {
                    rapids.add(rapid(lip.x + ux * (t + 0.5f), lip.z + uz * (t + 0.5f), ux, uz, y, level, hw));
                }
                y = level;
                t += 1f;
                if (joins(nx, y, nz, k, lip.flow, hw + 1.5f)) {
                    return;
                }
            }
        }

        /** How far out from a lip scraps of an overhang are cleared out of the falling water's way, and how high up. */
        private static final float PATH_OUT = 7f;
        private static final int PATH_UP = 8;

        /** Takes away what is left of an overhang just past a fall's lip: rock hanging in front of the water. */
        private void clearPath(Fall f) {
            float side = f.halfWidth + 1f;
            float reach = side + PATH_OUT;
            for (int z = (int) Math.floor(f.oz - reach); z <= f.oz + reach; z++) {
                for (int x = (int) Math.floor(f.ox - reach); x <= f.ox + reach; x++) {
                    float cx = x + 0.5f - f.ox;
                    float cz = z + 0.5f - f.oz;
                    float a = cx * f.ux + cz * f.uz;
                    if (a <= 0f || a > PATH_OUT || Math.abs(cx * f.px + cz * f.pz) > side) {
                        continue;
                    }
                    IslandProcessor.Column c = island.column(x, z, 1);
                    if (!VoxelType.isSolid(island.typeAt(c, f.top + PATH_UP + 1, 1).id())) { // else it is a real roof
                        run(x, z, AIR, f.top, f.top + PATH_UP);
                    }
                }
            }
        }

        /** Whether ground hangs over the water at (x, z): it cuts through that before it falls. */
        private boolean covered(float x, float z, int y) {
            IslandProcessor.Column c = island.column((int) Math.floor(x), (int) Math.floor(z), 1);
            for (int yy = y + 1; yy <= y + 8; yy++) {
                if (VoxelType.isSolid(island.typeAt(c, yy, 1).id())) {
                    return true;
                }
            }
            return false;
        }

        /** The highest solid block at (x, z) no higher than {@code y}, looking at most {@code deep} down, or lower than that. */
        private int under(float x, float z, int y, int deep) {
            IslandProcessor.Column c = island.column((int) Math.floor(x), (int) Math.floor(z), 1);
            for (int yy = y; yy >= y - deep; yy--) {
                if (solid(c, yy)) {
                    return yy;
                }
            }
            return y - deep - 1;
        }

        /** Whether the ground is solid at height y of a column: the island's, or below its floor the Hanging Gardens'. */
        private boolean solid(IslandProcessor.Column c, int y) {
            return y >= IslandShape.FLOOR_Y ? VoxelType.isSolid(island.typeAt(c, y, 1).id()) : gardens.isRock(c.x, y, c.z);
        }

        /**
         * How far a fall can come before its water has all turned to spray: further the more water
         * there is, and never twice the same. What falls past the island's floor comes into the
         * gardens' thin gravity, which can't hold a sheet together: it starts to part soon after
         * and goes on thinning for a few hundred blocks.
         */
        private void dissipate(Fall f) {
            int h = IslandShape.mix((int) f.ox, f.top, (int) f.oz);
            float u = (h >>> 4 & 1023) / 1023f;
            float v = (h >>> 16 & 1023) / 1023f;
            float water = (float) Math.sqrt(f.flow / STREAM_MIN);
            float reach = 230f + (70f + 60f * u) * water;
            if (f.top - reach > IslandShape.FLOOR_Y) {
                f.end = f.top - (int) reach;
                f.fray = (int) (reach * (0.35f + 0.2f * v));
            } else {
                int below = (int) (90f + (110f + 110f * u) * water);
                f.end = IslandShape.FLOOR_Y - below;
                f.fray = (int) (below * (0.75f + 0.3f * v));
            }
        }

        /** The sheet leaving a lip at (x, z) and level y, or null if it would hit something almost at once. */
        private Fall sheet(float x, float z, float ux, float uz, int y, float hw, float flow) {
            Fall fall = new Fall();
            fall.flow = flow;
            fall.top = y;
            fall.ox = x;
            fall.oz = z;
            fall.ux = ux;
            fall.uz = uz;
            fall.px = -uz;
            fall.pz = ux;
            fall.halfWidth = hw;
            // Follow the middle of the sheet down until it hits something.
            dissipate(fall);
            fall.frays = true;
            fall.bottom = fall.end;
            int cx = 0;
            int cz = 0;
            IslandProcessor.Column c = null;
            for (int yy = y; yy >= fall.end; yy--) {
                float drop = y - yy;
                float out = Fall.arc(drop) + Fall.thickness(drop) / 2f;
                int bx = (int) Math.floor(x + ux * out);
                int bz = (int) Math.floor(z + uz * out);
                if (c == null || bx != cx || bz != cz) {
                    cx = bx;
                    cz = bz;
                    c = island.column(bx, bz, 1);
                }
                boolean floating = floaters.isSolid(bx, yy, bz);
                if (floating || solid(c, yy)) {
                    fall.frays = false;
                    fall.adrift = floating;
                    fall.bottom = yy + 1;
                    break;
                }
            }
            if (fall.top - fall.bottom < FALL_DROP) {
                return null;
            }
            float drop = fall.top - fall.bottom;
            float far = Fall.arc(drop) + Fall.thickness(drop);
            float spread = fall.spread(drop);
            for (float a : new float[]{0f, far}) {
                for (float l : new float[]{-spread, spread}) {
                    fall.grow((int) Math.floor(fall.ox + ux * a + fall.px * l), fall.top,
                            (int) Math.floor(fall.oz + uz * a + fall.pz * l));
                    fall.grow((int) Math.ceil(fall.ox + ux * a + fall.px * l), fall.bottom,
                            (int) Math.ceil(fall.oz + uz * a + fall.pz * l));
                }
            }
            return fall;
        }

        /** Hands the water to the ledge below level {@code above} whose top is block y at (x, z), if there is one. */
        private boolean joins(float x, int y, float z, int above, float flow, float pool) {
            for (int k = above + 1; k < IslandShape.LEDGES; k++) {
                int top = IslandShape.ledgeLevel(k);
                if (y > top + IslandShape.LEDGE_MAX_RISE + 10f || y < top - 80) {
                    continue;
                }
                if (Math.abs(Math.floor(ledgeHeight(k, x, z)) - y) <= 3 && ledgeOut[0] >= 12f
                        && ledgeIn > 0f && ledgeIn <= ledgeOut[0] - LEDGE_MARGIN) {
                    inflow.get(k).add(new Landing(x, z, y, flow, pool));
                    return true;
                }
            }
            return false;
        }
    }

    /** A step down from water at level {@code from} to water at {@code to}, past (x, z) along (ux, uz). */
    private static Fall rapid(float x, float z, float ux, float uz, int from, int to, float halfWidth) {
        Fall f = new Fall();
        f.ox = x;
        f.oz = z;
        f.ux = ux;
        f.uz = uz;
        f.px = -uz;
        f.pz = ux;
        f.top = from;
        f.bottom = to + 1;
        f.halfWidth = halfWidth;
        return f;
    }

    /** Half the width of a stream carrying {@code flow} blocks² of rain. */
    static float streamHalfWidth(float flow) {
        return Math.min(7f, 0.6f + 0.9f * (float) Math.sqrt(flow / STREAM_MIN));
    }

    // ------------------------------------------------------------------ stamping

    /**
     * Writes the water into rows {@code fromRow} to {@code toRow} of a chunk's blocks (index
     * {@code y << 10 | z << 5 | x}): the ground cut ({@link #stampStreams} has built it up before), the water in it, the sheets through
     * open air.
     */
    static void stamp(Hydrology hydrology, IslandShape shape, byte[] blocks, int baseX, int baseY, int baseZ, int fromRow,
                      int toRow) {
        stampStreams(hydrology, shape, blocks, baseX, baseY, baseZ, fromRow, toRow, true);
        stampFalls(hydrology, blocks, baseX, baseY, baseZ, fromRow, toRow);
    }

    /** What a stream or lake makes of a block of the bare ground: 1 rock or earth, 0 water or air, −1 nothing. */
    static int cut(Hydrology hydrology, int x, int y, int z) {
        int[] runs = hydrology.runsAt(x, z);
        int column = Hydrology.at(x, z);
        int out = -1;
        for (int i = Hydrology.first(runs, x, z); i >= 0 && i < runs.length && (runs[i] & 1023) == column; i += 3) {
            if (y >= runs[i + 1] && y <= runs[i + 2]) {
                int kind = runs[i] >> 10;
                out = kind == AIR || kind == WATER || kind == RAPID ? 0 : 1;
            }
        }
        return out;
    }

    /** The part of {@link #stamp} that is streams and lakes, with the banks unless {@code cutOnly}, and the room over them. */
    static void stampStreams(Hydrology hydrology, IslandShape shape, byte[] blocks, int baseX, int baseY, int baseZ, int fromRow, int toRow,
                             boolean cutOnly) {
        int[] runs = hydrology.runsAt(baseX, baseZ);
        for (int i = 0; runs != null && i < runs.length; i += 3) {
            int column = runs[i] & 1023;
            int kind = runs[i] >> 10;
            if (cutOnly && kind != AIR && kind != WATER && kind != RAPID) {
                continue;
            }
            int last = Math.min(runs[i + 2] - baseY, toRow - 1);
            for (int y = Math.max(runs[i + 1] - baseY, fromRow); y <= last; y++) {
                blocks[(y << 10) | column] = (switch (kind) {
                    case AIR -> VoxelType.AIR;
                    case WATER -> VoxelType.WATER;
                    case GRASS -> VoxelType.GRASS;
                    case DIRT -> VoxelType.DIRT;
                    case RAPID -> VoxelType.WATERFALL; // drawn as a short sheet
                    default -> shape.rock(baseX + (column & 31), baseY + y, baseZ + (column >> 5));
                }).id();
            }
        }
    }

    /** The part of {@link #stamp} that is falls: also for the layer below, which they fall on into. */
    static void stampFalls(Hydrology hydrology, byte[] blocks, int baseX, int baseY, int baseZ, int fromRow, int toRow) {
        byte air = VoxelType.AIR.id();
        int y0 = baseY + fromRow;
        int y1 = baseY + toRow - 1;
        int x1 = baseX + 31;
        int z1 = baseZ + 31;
        byte falling = VoxelType.WATERFALL.id();
        for (Fall f : hydrology.falls) {
            if (!f.overlaps(baseX, y0, baseZ, x1, y1, z1)) {
                continue;
            }
            int top = Math.min(f.top, y1);
            int bottom = Math.max(f.bottom, y0);
            int fx0 = Math.max(f.minX, baseX);
            int fx1 = Math.min(f.maxX, x1);
            int fz0 = Math.max(f.minZ, baseZ);
            int fz1 = Math.min(f.maxZ, z1);
            for (int wy = bottom; wy <= top; wy++) {
                for (int wz = fz0; wz <= fz1; wz++) {
                    for (int wx = fx0; wx <= fx1; wx++) {
                        int idx = ((wy - baseY) << 10) | ((wz - baseZ) << 5) | (wx - baseX);
                        if (blocks[idx] == air && f.sheetAt(wx + 0.5f, wy, wz + 0.5f)) {
                            blocks[idx] = falling;
                        }
                    }
                }
            }
        }
    }
}
