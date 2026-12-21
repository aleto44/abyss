package com.example.abyss.world.gen.island;

import com.badlogic.gdx.utils.IntArray;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

/**
 * Where the island's water is, worked out from rain: a drainage pass over the ground, once per
 * seed. Rain falls everywhere; the water runs downhill, fills the ground's hollows until they
 * overflow, gathers into streams, and pours off wherever a stream reaches an edge. So every pond
 * has the rain to fill it and every waterfall a stream behind it.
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
 *   <li><b>Lakes</b>: a hollow at least a block deep holds water if what drains into it is at
 *       least {@value #LAKE_FEED} times its own area (less, and it dries up); very big ones are
 *       left dry.</li>
 *   <li><b>Streams</b>: wherever at least {@value #STREAM_MIN} blocks² drain through, wider for
 *       more, cut a block into the ground with the banks above cleared.</li>
 *   <li><b>Waterfalls</b>: wherever a stream reaches an edge, a sheet of
 *       {@link VoxelType#WATERFALL} pours off as wide as the water it carries, and falls until it
 *       lands (making a pool) or, after {@value #MAX_FALL} blocks, frays into spray. Its water
 *       joins the ledge it lands on, so falls run down the pit from ledge to ledge.</li>
 *   <li><b>Springs</b>: water comes out of the rock only where it has a way out: the grottos at
 *       the back of the ledges, each giving as much as {@value #SPRING} blocks² of rain would.</li>
 * </ul>
 * Kept as lists of blocks per chunk column, so chunks only stamp the water in; lakes also show
 * in distant terrain. Sheets have no faces: the renderer draws them from the same numbers
 * ({@link Waterfalls}). Shared and read-only once built.
 */
final class IslandWater {

    /** Longest fall before the water has all turned to spray, and how long it takes to fray. */
    static final int MAX_FALL = 360;
    static final int FRAY = 140;
    /** Blocks cleared above a stream's or a lake's surface, so no bank or tree stands in it. */
    private static final int STREAM_CLEAR = 14;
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
    /** A hollow holds a lake if this many times its own area drains into it. */
    static final float LAKE_FEED = 3f;
    /** Deepest a cell must be under the overflow height to count as lake, and the largest lake. */
    private static final float LAKE_DEPTH = 2f;
    private static final int LAKE_MIN_CELLS = 8;
    private static final int LAKE_MAX_CELLS = 3000;
    /** What a grotto's spring gives, as blocks² of rain. */
    static final float SPRING = 40_000f;
    /** Lips closer than this on the same grid make one waterfall. */
    private static final float FALL_SPACING = 24f;

    /** One waterfall's sheet. */
    static final class Fall {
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
        /** Whether it frays out instead of landing. */
        boolean frays;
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
            if (l > hw - 1.5f) {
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
            if (!frays || y >= bottom + FRAY) {
                return false;
            }
            float keep = (y - bottom) / (float) FRAY;
            int h = IslandShape.mix(IslandShape.mix(x * 31 + z, y, 0xFA11), x, z);
            return ((h >>> 8) & 1023) / 1023f > keep * keep;
        }
    }

    /** All of one island's water. */
    static final class Hydrology {
        final List<Fall> falls;
        /** Still water and cleared blocks, per chunk column: see {@link #pack}. */
        private final Map<Long, int[]> water;
        private final Map<Long, int[]> carve;
        /** The town slope's lakes for distant terrain: water's top block per cell, or MIN_VALUE. */
        private final int[] lakeTop;
        private final int surfaceCells;
        final int lakes;
        final int springs;
        final int streamBlocks;

        Hydrology(List<Fall> falls, Map<Long, int[]> water, Map<Long, int[]> carve, int[] lakeTop, int surfaceCells,
                  int lakes, int springs, int streamBlocks) {
            this.falls = falls;
            this.water = water;
            this.carve = carve;
            this.lakeTop = lakeTop;
            this.surfaceCells = surfaceCells;
            this.lakes = lakes;
            this.springs = springs;
            this.streamBlocks = streamBlocks;
        }

        /** Whether the generator puts still water at block (x, y, z). */
        boolean isWater(int x, int y, int z) {
            int[] list = water.get(columnKey(Math.floorDiv(x, 32), Math.floorDiv(z, 32)));
            if (list == null) {
                return false;
            }
            int want = pack(x, y, z);
            for (int e : list) {
                if (e == want) {
                    return true;
                }
            }
            return false;
        }

        /** The top block of a town-slope lake at column (x, z), or MIN_VALUE: for distant terrain. */
        int lakeTop(int x, int z) {
            int i = Math.floorDiv(x + (int) SURFACE_REACH, SURFACE_CELL);
            int j = Math.floorDiv(z + (int) SURFACE_REACH, SURFACE_CELL);
            if (i < 0 || j < 0 || i >= surfaceCells || j >= surfaceCells) {
                return Integer.MIN_VALUE;
            }
            return lakeTop[j * surfaceCells + i];
        }
    }

    private static final Map<Long, Hydrology> BY_SEED = new ConcurrentHashMap<>();

    private IslandWater() {
    }

    /** The water of the island with this seed, worked out on first use. */
    static Hydrology forSeed(long seed) {
        return BY_SEED.computeIfAbsent(seed, s -> new Builder(new IslandProcessor(s, false)).build());
    }

    /** The waterfalls of the island with this seed, the biggest first. */
    static List<Fall> falls(long seed) {
        return forSeed(seed).falls;
    }

    // ------------------------------------------------------------------ packing

    private static long columnKey(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
    }

    /** x and z within their chunk column, y with an offset: one int per block. */
    private static int pack(int x, int y, int z) {
        return (x & 31) | (z & 31) << 5 | (y + 8192) << 10;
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

    /** Builds one island's water. */
    private static final class Builder {
        private final IslandProcessor island;
        private final IslandShape shape;
        private final List<Fall> falls = new ArrayList<>();
        private final Map<Long, IntArray> water = new HashMap<>();
        private final Map<Long, IntArray> carve = new HashMap<>();
        /** Water arriving at each ledge level from falls above: x, z, blocks² per entry. */
        private final List<List<float[]>> inflow = new ArrayList<>();
        private final float[] ledgeOut = new float[2];
        private int lakes;
        private int springs;
        private int streamBlocks;
        private int[] lakeTop = new int[0];
        private int surfaceCells;

        Builder(IslandProcessor island) {
            this.island = island;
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
            Map<Long, int[]> w = new HashMap<>();
            water.forEach((k, v) -> w.put(k, v.toArray()));
            Map<Long, int[]> c = new HashMap<>();
            carve.forEach((k, v) -> c.put(k, v.toArray()));
            falls.sort((a, b) -> Float.compare(b.flow, a.flow));
            return new Hydrology(List.copyOf(falls), w, c, lakeTop, surfaceCells, lakes, springs, streamBlocks);
        }

        private void addWater(int x, int y, int z) {
            water.computeIfAbsent(columnKey(Math.floorDiv(x, 32), Math.floorDiv(z, 32)), k -> new IntArray(64))
                    .add(pack(x, y, z));
        }

        private void addCarve(int x, int y, int z) {
            carve.computeIfAbsent(columnKey(Math.floorDiv(x, 32), Math.floorDiv(z, 32)), k -> new IntArray(256))
                    .add(pack(x, y, z));
        }

        /** A stream block: water in place of the ground's top block, the banks above it cleared. */
        private void streamBlock(int x, int ground, int z) {
            addWater(x, ground, z);
            for (int up = 1; up <= STREAM_CLEAR; up++) {
                addCarve(x, ground + up, z);
            }
            streamBlocks++;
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
            Flow f = flow(grid, rain);
            boolean[] lake = surfaceLakes(grid, f, n, h);
            // Streams: from each cell with enough water to the cell it drains to.
            for (int c = 0; c < n * n; c++) {
                if (kind[c] != 1 || f.acc[c] < STREAM_MIN || lake[c]) {
                    continue;
                }
                int d = f.down[c] >= 0 ? f.down[c] : f.exitVia[c];
                if (d < 0 || (f.down[c] >= 0 && lake[d]) || (f.down[c] == Flow.OUT && kind[d] != 2)) {
                    continue; // into a lake, to the sea or over the crest: not drawn further
                }
                float hw = streamHalfWidth(f.acc[c]);
                if (f.down[c] == Flow.OUT) {
                    continue; // the last stretch to the lip is drawn with its waterfall
                }
                forSegment(surfaceX(c, n), surfaceZ(c, n), surfaceX(d, n), surfaceZ(d, n), hw,
                        (x, z) -> streamBlock(x, (int) Math.floor(shape.height(x, z)), z));
            }
            // Waterfalls over the pit's lip.
            List<float[]> lips = new ArrayList<>();
            for (int c = 0; c < n * n; c++) {
                if (kind[c] == 1 && f.down[c] == Flow.OUT && kind[f.exitVia[c]] == 2 && f.acc[c] >= STREAM_MIN) {
                    lips.add(new float[]{surfaceX(c, n), surfaceZ(c, n), f.acc[c]});
                }
            }
            for (float[] lip : mergeLips(lips)) {
                if (lip[2] >= FALL_MIN) {
                    pourFrom(lip[0], lip[1], lip[2], -1);
                }
            }
        }

        /** Marks the town slope's lakes, writes their water, and keeps their tops for distant terrain. */
        private boolean[] surfaceLakes(Grid g, Flow f, int n, float[] h) {
            boolean[] deep = new boolean[n * n];
            for (int c = 0; c < n * n; c++) {
                deep[c] = g.land(c) && f.filled[c] - h[c] >= LAKE_DEPTH;
            }
            boolean[] lake = new boolean[n * n];
            boolean[] done = new boolean[n * n];
            boolean[] inRing = new boolean[n * n];
            lakeTop = new int[n * n];
            Arrays.fill(lakeTop, Integer.MIN_VALUE);
            int[] nb = new int[8];
            IntArray part = new IntArray();
            IntArray stack = new IntArray();
            for (int s = 0; s < n * n; s++) {
                if (!deep[s] || done[s]) {
                    continue;
                }
                part.clear();
                stack.clear();
                stack.add(s);
                done[s] = true;
                float spill = Float.MAX_VALUE;
                float fed = 0f;
                while (stack.size > 0) {
                    int c = stack.pop();
                    part.add(c);
                    fed = Math.max(fed, f.acc[c]);
                    int k = g.neighbours(c, nb);
                    for (int i = 0; i < k; i++) {
                        int m = nb[i];
                        if (m < 0) {
                            continue;
                        }
                        if (deep[m] && !done[m]) {
                            done[m] = true;
                            stack.add(m);
                        }
                    }
                    spill = Math.min(spill, f.filled[c]);
                }
                float area = part.size * (float) (SURFACE_CELL * SURFACE_CELL);
                if (part.size > LAKE_MAX_CELLS || part.size < LAKE_MIN_CELLS || fed < LAKE_FEED * area) {
                    continue; // too big to fill, a puddle, or not enough rain: dry
                }
                lakes++;
                // The water stands level with where it overflows.
                int top = (int) Math.floor(spill);
                IntArray cells = new IntArray(part);
                for (int i = 0; i < part.size; i++) {
                    lake[part.get(i)] = true;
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
                            for (int y = ground + 1; y <= top; y++) {
                                addWater(x, y, z);
                            }
                            for (int up = 1; up <= STREAM_CLEAR; up++) {
                                addCarve(x, top + up, z);
                            }
                        }
                    }
                }
            }
            return lake;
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
            // Springs where a grotto opens at the back of the ledge (counted once, at its first cell).
            for (int a = 0; a < na; a++) {
                if (!land[a]) {
                    continue;
                }
                float floor = top0[a];
                int y = (int) Math.floor(floor) + 3;
                float angle = (float) (-Math.PI + (a + 0.5) * 2 * Math.PI / na);
                float prev = angle - (float) (2 * Math.PI / na);
                if (shape.grotto(k, angle, edge[a] + 4f, 4f, y, floor)
                        && !shape.grotto(k, prev, edge[a] + 4f, 4f, y, floor)) {
                    rain[a] += SPRING;
                    springs++;
                }
            }
            // The falls from above that land here.
            for (float[] in : inflow.get(k)) {
                int c = ledgeCell(in[0], in[1], na, ns, land, edge);
                if (c >= 0) {
                    rain[c] += in[2];
                }
            }
            Flow f = flow(grid, rain);
            for (int c = 0; c < n; c++) {
                if (land[c] && f.acc[c] >= STREAM_MIN && f.down[c] >= 0) {
                    int d = f.down[c];
                    forSegment(cellX(c, na, edge, dxs), cellZ(c, na, edge, dzs),
                            cellX(d, na, edge, dxs), cellZ(d, na, edge, dzs), streamHalfWidth(f.acc[c]),
                            (x, z) -> streamBlock(x, ledgeGround(k, x, z), z));
                }
            }
            List<float[]> lips = new ArrayList<>();
            for (int c = 0; c < n; c++) {
                if (land[c] && f.down[c] == Flow.OUT && f.acc[c] >= STREAM_MIN) {
                    lips.add(new float[]{cellX(c, na, edge, dxs), cellZ(c, na, edge, dzs), f.acc[c]});
                }
            }
            for (float[] lip : mergeLips(lips)) {
                if (lip[2] >= FALL_MIN) {
                    pourFrom(lip[0], lip[1], lip[2], k);
                }
            }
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

        /** The top block of ledge k's ground at column (x, z), as the generator makes it. */
        private int ledgeGround(int k, int x, int z) {
            float r = (float) Math.sqrt((float) x * x + (float) z * z);
            float inv = 1f / Math.max(r, 1f);
            float dx = x * inv;
            float dz = z * inv;
            float pitR = shape.pitRadius(dx, dz);
            shape.ledge(k, (float) Math.atan2(z, x), dx, dz, pitR, ledgeOut);
            float top = ledgeOut[1] + shape.ledgeSurface(x, z);
            float s = IslandShape.wallRadius((int) Math.floor(top), pitR) - r;
            return (int) Math.floor(top - 0.04f * Math.max(s, 0f));
        }

        // -------------------------------------------------------------- waterfalls

        /**
         * A waterfall from the stream ending near (x, z) on level k (-1 the town slope): the
         * stream is carried on out to the lip, and the sheet falls from there; its water goes to
         * the ledge it lands on.
         */
        private void pourFrom(float x, float z, float flow, int k) {
            float r = (float) Math.sqrt(x * x + z * z);
            float ux = -x / r;
            float uz = -z / r;
            // Walk out towards the axis until the ground ends.
            int ground = k < 0 ? (int) Math.floor(shape.height(x, z)) : ledgeGround(k, Math.round(x), Math.round(z));
            float lx = x;
            float lz = z;
            int lipTop = Integer.MIN_VALUE;
            for (float t = 0f; t < 40f; t += 0.5f) {
                float px = x + ux * t;
                float pz = z + uz * t;
                int top = topAround(island, island.column((int) Math.floor(px), (int) Math.floor(pz), 1), ground);
                if (top == Integer.MIN_VALUE) {
                    break;
                }
                ground = top;
                lipTop = top;
                lx = px;
                lz = pz;
            }
            if (lipTop == Integer.MIN_VALUE) {
                return;
            }
            final int lipLevel = lipTop;
            forSegment(x, z, lx, lz, streamHalfWidth(flow), (bx, bz) -> {
                int t = topAround(island, island.column(bx, bz, 1), lipLevel);
                if (t != Integer.MIN_VALUE) {
                    streamBlock(bx, t, bz);
                }
            });
            Fall fall = new Fall();
            fall.flow = flow;
            fall.level = k;
            fall.top = lipTop;
            fall.ox = lx + ux * 0.5f;
            fall.oz = lz + uz * 0.5f;
            fall.ux = ux;
            fall.uz = uz;
            fall.px = -uz;
            fall.pz = ux;
            fall.halfWidth = Math.min(9f, 0.6f * streamHalfWidth(flow) + 0.8f);
            // Follow the middle of the sheet down until it hits something.
            int land = Integer.MIN_VALUE;
            int floor = Math.max(fall.top - MAX_FALL, IslandShape.FLOOR_Y + 1);
            int cx = 0;
            int cz = 0;
            IslandProcessor.Column c = null;
            for (int yy = fall.top; yy >= floor; yy--) {
                float drop = fall.top - yy;
                float out = Fall.arc(drop) + Fall.thickness(drop) / 2f;
                int bx = Math.round(fall.ox + fall.ux * out);
                int bz = Math.round(fall.oz + fall.uz * out);
                if (c == null || bx != cx || bz != cz) {
                    cx = bx;
                    cz = bz;
                    c = island.column(bx, bz, 1);
                }
                if (island.typeAt(c, yy, 1) != VoxelType.AIR) {
                    land = yy;
                    break;
                }
            }
            if (land == Integer.MIN_VALUE) {
                fall.frays = floor == fall.top - MAX_FALL;
                fall.bottom = floor;
            } else {
                fall.bottom = land + 1;
                pool(cx, land, cz, (int) fall.spread(fall.top - land) + 3);
                int onto = levelAt(cx, land, cz, k);
                if (onto >= 0) {
                    inflow.get(onto).add(new float[]{cx, cz, flow});
                }
            }
            if (fall.top - fall.bottom < 6) {
                return; // hardly a fall: the water just runs on, to the level below if any
            }
            float drop = fall.top - fall.bottom;
            float far = Fall.arc(drop) + Fall.thickness(drop);
            float spread = fall.spread(drop);
            for (float a : new float[]{0f, far}) {
                for (float l : new float[]{-spread, spread}) {
                    fall.grow((int) Math.floor(fall.ox + fall.ux * a + fall.px * l), fall.top,
                            (int) Math.floor(fall.oz + fall.uz * a + fall.pz * l));
                    fall.grow((int) Math.ceil(fall.ox + fall.ux * a + fall.px * l), fall.bottom,
                            (int) Math.ceil(fall.oz + fall.uz * a + fall.pz * l));
                }
            }
            falls.add(fall);
        }

        /** The ledge level below {@code above} whose top is block y at column (x, z), or -1. */
        private int levelAt(int x, int y, int z, int above) {
            for (int k = above + 1; k < IslandShape.LEDGES; k++) {
                int top = IslandShape.ledgeLevel(k);
                if (y > top + 60 || y < top - 80) {
                    continue;
                }
                if (Math.abs(ledgeGround(k, x, z) - y) <= 3) {
                    return k;
                }
            }
            return -1;
        }

        /** Fills the dips of the ground around where a fall lands with water, one block deep. */
        private void pool(int cx, int land, int cz, int radius) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                for (int x = cx - radius; x <= cx + radius; x++) {
                    int ddx = x - cx;
                    int ddz = z - cz;
                    if (ddx * ddx + ddz * ddz > radius * radius) {
                        continue;
                    }
                    int top = topAround(island, island.column(x, z, 1), land);
                    if (top != Integer.MIN_VALUE && Math.abs(top - land) <= 1) {
                        addWater(x, top, z);
                    }
                }
            }
        }
    }

    /** Lips within {@link #FALL_SPACING} of a bigger one join it: x, z, flow each. */
    private static List<float[]> mergeLips(List<float[]> lips) {
        lips.sort((a, b) -> Float.compare(b[2], a[2]));
        List<float[]> kept = new ArrayList<>();
        outer:
        for (float[] lip : lips) {
            for (float[] k : kept) {
                float dx = k[0] - lip[0];
                float dz = k[1] - lip[1];
                if (dx * dx + dz * dz < FALL_SPACING * FALL_SPACING) {
                    k[2] += lip[2];
                    continue outer;
                }
            }
            kept.add(lip);
        }
        return kept;
    }

    /** Half the width of a stream carrying {@code flow} blocks² of rain. */
    static float streamHalfWidth(float flow) {
        return Math.min(7f, 0.6f + 0.9f * (float) Math.sqrt(flow / STREAM_MIN));
    }

    private interface BlockVisitor {
        void visit(int x, int z);
    }

    /** Visits every block column whose middle is within hw of the segment (x0, z0)–(x1, z1). */
    private static void forSegment(float x0, float z0, float x1, float z1, float hw, BlockVisitor v) {
        int bx0 = (int) Math.floor(Math.min(x0, x1) - hw);
        int bx1 = (int) Math.ceil(Math.max(x0, x1) + hw);
        int bz0 = (int) Math.floor(Math.min(z0, z1) - hw);
        int bz1 = (int) Math.ceil(Math.max(z0, z1) + hw);
        float sx = x1 - x0;
        float sz = z1 - z0;
        float len2 = Math.max(sx * sx + sz * sz, 1e-6f);
        for (int z = bz0; z <= bz1; z++) {
            for (int x = bx0; x <= bx1; x++) {
                float cx = x + 0.5f - x0;
                float cz = z + 0.5f - z0;
                float t = Math.max(0f, Math.min(1f, (cx * sx + cz * sz) / len2));
                float ex = cx - sx * t;
                float ez = cz - sz * t;
                if (ex * ex + ez * ez <= hw * hw) {
                    v.visit(x, z);
                }
            }
        }
    }

    /**
     * The highest solid block with open air above it within 4 blocks of height {@code y} in
     * column c, or {@link Integer#MIN_VALUE} if there is none.
     */
    private static int topAround(IslandProcessor island, IslandProcessor.Column c, int y) {
        boolean airAbove = island.typeAt(c, y + 5, 1) == VoxelType.AIR;
        for (int yy = y + 4; yy >= y - 4; yy--) {
            boolean solid = VoxelType.isSolid(island.typeAt(c, yy, 1).id());
            if (solid && airAbove) {
                return yy;
            }
            airAbove = !solid;
        }
        return Integer.MIN_VALUE;
    }

    // ------------------------------------------------------------------ stamping

    /**
     * Writes the water into rows {@code fromRow} to {@code toRow} of a chunk's blocks (index
     * {@code y << 10 | z << 5 | x}): the banks cleared, still water in, the sheets through open air.
     */
    static void stamp(Hydrology hydrology, byte[] blocks, int baseX, int baseY, int baseZ, int fromRow, int toRow) {
        long key = columnKey(Math.floorDiv(baseX, 32), Math.floorDiv(baseZ, 32));
        byte air = VoxelType.AIR.id();
        int[] cleared = hydrology.carve.get(key);
        if (cleared != null) {
            for (int e : cleared) {
                int y = (e >>> 10) - 8192 - baseY;
                if (y >= fromRow && y < toRow) {
                    blocks[(y << 10) | (((e >>> 5) & 31) << 5) | (e & 31)] = air;
                }
            }
        }
        int[] still = hydrology.water.get(key);
        if (still != null) {
            byte water = VoxelType.WATER.id();
            for (int e : still) {
                int y = (e >>> 10) - 8192 - baseY;
                if (y >= fromRow && y < toRow) {
                    blocks[(y << 10) | (((e >>> 5) & 31) << 5) | (e & 31)] = water;
                }
            }
        }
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
