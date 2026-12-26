package com.example.abyss.world.gen.places;

import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.FineGrid;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A piece of the world to build on, in cubes a quarter block wide: the ground as it was made, chunk by chunk as it is asked
 * for, and what is drawn over it. So a post can reach down to the rock that is really there, rubble can lie on it, and roots
 * can start from the bank. What comes out ({@link #blocks}, {@link #far}) is only what is different from the bare ground.
 * <p>
 * Places are in cubes: a block's lowest cube is four times its position. Nothing is drawn or read outside the box it was made
 * for, which is how whoever stamps it knows which chunks it can't be in.
 */
final class Canvas {

    /** Makes a chunk of the world without anything that people left there. */
    interface Ground {
        void chunk(VoxelData into, int cx, int cy, int cz);
    }

    static final int AIR = VoxelType.AIR.ordinal();
    private static final int LAMP = VoxelType.LAMP.ordinal();
    private static final int FINE = VoxelType.FINE.ordinal();
    private static final int CUBES = FineBlocks.CUBES;
    /** In what is drawn from afar: nothing of this here. */
    static final byte KEEP = 127;

    /** One chunk of it. */
    private static final class Tile {
        final int cx;
        final int cy;
        final int cz;
        final byte[] was;
        final byte[] now;
        final IntMap<byte[]> wasFine;
        final IntMap<byte[]> fine = new IntMap<>();
        /** Blocks drawn on. */
        final BitSet drawn = new BitSet();
        /** Cubes indoors, cubes that stay where they are though nothing holds them, and cubes that must stay open. */
        BitSet rooms;
        BitSet pinned;
        BitSet ways;

        Tile(VoxelData data, int cx, int cy, int cz) {
            this.cx = cx;
            this.cy = cy;
            this.cz = cz;
            was = data.getBlocks().clone();
            now = was.clone();
            wasFine = new IntMap<>();
            FineGrid grid = data.fine();
            for (int slot = 0; slot < grid.count(); slot++) {
                int i = grid.key(slot);
                if (was[i] == FINE) {
                    byte[] cubes = new byte[CUBES];
                    for (int k = 0; k < CUBES; k++) {
                        cubes[k] = (byte) grid.cube(slot, k);
                    }
                    wasFine.put(i, cubes);
                    fine.put(i, cubes);
                }
            }
        }

        /** The same ground with nothing drawn on it. */
        Tile(Tile o) {
            cx = o.cx;
            cy = o.cy;
            cz = o.cz;
            was = o.was;
            now = was.clone();
            wasFine = o.wasFine;
            fine.putAll(wasFine);
        }

        int was(int i, int sub) {
            return was[i] == FINE ? wasFine.get(i)[sub] : was[i];
        }

        int now(int i, int sub) {
            return now[i] == FINE ? fine.get(i)[sub] : now[i];
        }
    }

    private final Ground ground;
    private final VoxelData scratch;
    private final LongMap<Tile> tiles;
    /** One that knows some of the ground already, and that nothing is ever drawn on; or null. */
    private final Canvas under;
    private Tile last;
    final int x0;
    final int y0;
    final int z0;
    final int x1;
    final int y1;
    final int z1;

    /** For the box of blocks from the first corner up to but not including the second. */
    Canvas(Ground ground, VoxelData scratch, int bx0, int by0, int bz0, int bx1, int by1, int bz1) {
        this(ground, scratch, new LongMap<>(), null, bx0, by0, bz0, bx1, by1, bz1);
    }

    /** One for the same box to draw on, while this one stays as it is and knows the ground for the next. */
    Canvas fresh() {
        return new Canvas(ground, scratch, new LongMap<>(), this, x0 / 4, y0 / 4, z0 / 4, x1 / 4, y1 / 4, z1 / 4);
    }

    /** One for another box, that knows the ground this one has seen. Nothing may have been drawn yet. */
    Canvas over(int bx0, int by0, int bz0, int bx1, int by1, int bz1) {
        return new Canvas(ground, scratch, tiles, under, bx0, by0, bz0, bx1, by1, bz1);
    }

    private Canvas(Ground ground, VoxelData scratch, LongMap<Tile> tiles, Canvas under, int bx0, int by0, int bz0, int bx1, int by1, int bz1) {
        this.ground = ground;
        this.scratch = scratch;
        this.tiles = tiles;
        this.under = under;
        x0 = bx0 * 4;
        y0 = by0 * 4;
        z0 = bz0 * 4;
        x1 = bx1 * 4;
        y1 = by1 * 4;
        z1 = bz1 * 4;
    }

    /** The cube a spot in blocks is in. */
    static int cube(double at) {
        return (int) Math.floor(at * 4);
    }

    private static long key(int cx, int cy, int cz) {
        return (cx & 0xFFFFFL) << 40 | (cy & 0xFFFFFL) << 20 | cz & 0xFFFFFL;
    }

    boolean inside(int x, int y, int z) {
        return x >= x0 && x < x1 && y >= y0 && y < y1 && z >= z0 && z < z1;
    }

    private Tile tile(int x, int y, int z) {
        int cx = x >> 7;
        int cy = y >> 7;
        int cz = z >> 7;
        Tile t = last;
        if (t != null && t.cx == cx && t.cy == cy && t.cz == cz) {
            return t;
        }
        long key = key(cx, cy, cz);
        t = tiles.get(key);
        if (t == null) {
            if (under == null) {
                ground.chunk(scratch, cx, cy, cz);
                t = new Tile(scratch, cx, cy, cz);
            } else {
                t = new Tile(under.tile(x, y, z));
            }
            tiles.put(key, t);
        }
        last = t;
        return t;
    }

    /** The same if anybody has looked there, else null. */
    private Tile known(int x, int y, int z) {
        Tile t = last;
        if (t == null || t.cx != x >> 7 || t.cy != y >> 7 || t.cz != z >> 7) {
            t = tiles.get(key(x >> 7, y >> 7, z >> 7));
            last = t == null ? last : t;
        }
        return t;
    }

    private static int block(int x, int y, int z) {
        return (y >> 2 & 31) << 10 | (z >> 2 & 31) << 5 | x >> 2 & 31;
    }

    private static int sub(int x, int y, int z) {
        return (y & 3) << 4 | (z & 3) << 2 | x & 3;
    }

    /** What is there now; air outside. */
    int at(int x, int y, int z) {
        if (!inside(x, y, z)) {
            return AIR;
        }
        return tile(x, y, z).now(block(x, y, z), sub(x, y, z));
    }

    /** What the ground had there. */
    int was(int x, int y, int z) {
        if (!inside(x, y, z)) {
            return AIR;
        }
        return tile(x, y, z).was(block(x, y, z), sub(x, y, z));
    }

    /** What is taken for what as long as it is set; or null. */
    Skin skin;

    void set(int x, int y, int z, VoxelType type) {
        set(x, y, z, (skin == null ? type : skin.of(type, x, y, z)).id());
    }

    void set(int x, int y, int z, byte id) {
        if (!inside(x, y, z)) {
            return;
        }
        Tile t = tile(x, y, z);
        int i = block(x, y, z);
        byte now = t.now[i];
        byte[] cubes;
        if (now != FINE) {
            if (now == id) {
                return;
            }
            cubes = new byte[CUBES];
            Arrays.fill(cubes, now);
            t.fine.put(i, cubes);
            t.now[i] = (byte) FINE;
        } else {
            cubes = t.fine.get(i);
            if (cubes == t.wasFine.get(i)) {
                cubes = cubes.clone();
                t.fine.put(i, cubes);
            }
        }
        cubes[sub(x, y, z)] = id;
        t.drawn.set(i);
    }

    // ------------------------------------------------------------------ the ground

    /** What gives way to whatever is built there: open air, water, and what grows but doesn't stand like a trunk. */
    static boolean soft(int id) {
        return !VoxelType.isSolid(id) || id == VoxelType.LEAVES.ordinal() || id == VoxelType.VINE.ordinal() || id == VoxelType.SILK.ordinal()
                || id == VoxelType.MUSHROOM.ordinal() || id == VoxelType.CAP.ordinal();
    }

    boolean open(int x, int y, int z) {
        return soft(at(x, y, z));
    }

    /** Whether nothing is in the way between two spots of the world, along a line that sags so much; false if either is outside. */
    boolean free(double[] from, double[] to, double sag) {
        if (!inside(cube(from[0]), cube(from[1]), cube(from[2])) || !inside(cube(to[0]), cube(to[1]), cube(to[2]))) {
            return false;
        }
        int steps = (int) Math.ceil(2 * Math.sqrt((to[0] - from[0]) * (to[0] - from[0]) + (to[1] - from[1]) * (to[1] - from[1]) + (to[2] - from[2]) * (to[2] - from[2])));
        for (int k = 0; k <= steps; k++) {
            double t = (double) k / steps;
            double y = from[1] + (to[1] - from[1]) * t - 4 * sag * t * (1 - t);
            if (!open(cube(from[0] + (to[0] - from[0]) * t), cube(y), cube(from[2] + (to[2] - from[2]) * t))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Takes away what a hollow has cut loose: pieces of the ground in a box (of blocks, both corners in it) that lay against what was cut out and hang on nothing now.
     *
     * @return false if a tree stands on one of them, for its crown would stay behind
     */
    boolean crumble(int bx0, int by0, int bz0, int bx1, int by1, int bz1, VoxelType with) {
        int wide = bx1 - bx0 + 1;
        int deep = bz1 - bz0 + 1;
        int high = by1 - by0 + 1;
        int[] step = {1, -1, wide, -wide, wide * deep, -wide * deep};
        boolean[] ground = new boolean[wide * deep * high];
        int[] next = new int[ground.length];
        int end = 0;
        for (int i = 0; i < ground.length; i++) {
            int x = i % wide;
            int z = i / wide % deep;
            int y = i / wide / deep;
            ground[i] = !open(4 * (bx0 + x) + 2, 4 * (by0 + y) + 2, 4 * (bz0 + z) + 2);
            // What goes on beyond the box holds.
            if (ground[i] && (x == 0 || y == 0 || z == 0 || x == wide - 1 || y == high - 1 || z == deep - 1)) {
                next[end++] = i;
                ground[i] = false;
            }
        }
        for (int k = 0; k < end; k++) {
            end = beside(ground, step, next, k, end);
        }
        for (int i = 0; i < ground.length; i++) {
            if (!ground[i]) {
                continue;
            }
            ground[i] = false;
            next[0] = i;
            end = 1;
            boolean cut = false;
            boolean wood = false;
            boolean rock = false;
            for (int k = 0; k < end; k++) {
                end = beside(ground, step, next, k, end);
                int x = 4 * (bx0 + next[k] % wide) + 2;
                int z = 4 * (bz0 + next[k] / wide % deep) + 2;
                int y = 4 * (by0 + next[k] / wide / deep) + 2;
                wood |= at(x, y, z) == VoxelType.WOOD.ordinal();
                rock |= at(x, y, z) != VoxelType.WOOD.ordinal();
                for (int s = 0; s < 6; s++) {
                    int a = 4 * (1 - 2 * (s & 1));
                    int nx = x + (s < 2 ? a : 0);
                    int ny = y + (s >= 4 ? a : 0);
                    int nz = z + (s == 2 || s == 3 ? a : 0);
                    cut |= open(nx, ny, nz) && !soft(was(nx, ny, nz));
                }
            }
            if (cut && wood && rock) {
                return false;
            }
            for (int k = 0; k < end && cut; k++) {
                int x = 4 * (bx0 + next[k] % wide);
                int z = 4 * (bz0 + next[k] / wide % deep);
                int y = 4 * (by0 + next[k] / wide / deep);
                // And what grew on it.
                int most = open(x + 2, y + 6, z + 2) && !VoxelType.isWater(at(x + 2, y + 6, z + 2)) ? 128 : 64;
                for (int c = 0; c < most; c++) {
                    set(x + (c & 3), y + (c >> 4), z + (c >> 2 & 3), with);
                }
            }
        }
        return true;
    }

    /** Adds what of the ground lies against a block of it to those that are looked at. */
    private static int beside(boolean[] ground, int[] step, int[] next, int k, int end) {
        for (int s : step) {
            int n = next[k] + s;
            // Nothing at the edge of the box is left to be found by going round its end.
            if (n >= 0 && n < ground.length && ground[n]) {
                ground[n] = false;
                next[end++] = n;
            }
        }
        return end;
    }

    /** Whether the ground as it was made fills a cube, and nobody has been at it. */
    boolean bare(int x, int y, int z) {
        if (!inside(x, y, z)) {
            return false;
        }
        Tile t = tile(x, y, z);
        int i = block(x, y, z);
        int s = sub(x, y, z);
        int id = t.was(i, s);
        return !soft(id) && (!t.drawn.get(i) || t.now(i, s) == id);
    }

    /**
     * The height one would stand at in a column, in blocks: the top of what is solid nearest to {@code y}, looking up from
     * inside rock and down from the open. NaN if there is none so near.
     */
    double floor(double x, double z, double y, double up, double down) {
        int cx = cube(x);
        int cz = cube(z);
        int cy = cube(y);
        if (!inside(cx, cy, cz)) {
            return Double.NaN;
        }
        if (open(cx, cy, cz)) {
            int least = Math.max(y0, cube(y - down));
            for (int k = cy - 1; k >= least; k--) {
                if (!open(cx, k, cz)) {
                    return (k + 1) / 4.0;
                }
            }
        } else {
            int most = Math.min(y1 - 1, cube(y + up));
            for (int k = cy + 1; k <= most; k++) {
                if (open(cx, k, cz)) {
                    return k / 4.0;
                }
            }
        }
        return Double.NaN;
    }

    /** How much room there is over a spot, in blocks, up to {@code most}. */
    double over(double x, double y, double z, double most) {
        int cx = cube(x);
        int cz = cube(z);
        int cy = cube(y + 0.01);
        int n = (int) (most * 4);
        for (int k = 0; k < n; k++) {
            if (!open(cx, cy + k, cz)) {
                return k / 4.0;
            }
        }
        return most;
    }

    // ------------------------------------------------------------------ marks

    private static int spot(int x, int y, int z) {
        return block(x, y, z) << 6 | sub(x, y, z);
    }

    /** This is indoors: from afar, where walls are too thin to draw, it counts as filled. */
    void room(int x, int y, int z) {
        if (inside(x, y, z)) {
            Tile t = tile(x, y, z);
            if (t.rooms == null) {
                t.rooms = new BitSet();
            }
            t.rooms.set(spot(x, y, z));
        }
    }

    /** This stays where it is though nothing holds it. */
    void pin(int x, int y, int z) {
        if (inside(x, y, z)) {
            Tile t = tile(x, y, z);
            if (t.pinned == null) {
                t.pinned = new BitSet();
            }
            t.pinned.set(spot(x, y, z));
        }
    }

    /** Somebody has to get through here: nothing may grow or drift into it. */
    void way(int x, int y, int z) {
        if (inside(x, y, z)) {
            Tile t = tile(x, y, z);
            if (t.ways == null) {
                t.ways = new BitSet();
            }
            t.ways.set(spot(x, y, z));
        }
    }

    boolean isWay(int x, int y, int z) {
        if (!inside(x, y, z)) {
            return false;
        }
        Tile t = tile(x, y, z);
        return t.ways != null && t.ways.get(spot(x, y, z));
    }

    // ------------------------------------------------------------------ what was built

    interface Cube {
        void at(int x, int y, int z, int id);
    }

    /** Every solid cube that was drawn, in an order that is always the same. What is drawn meanwhile may or may not be among them. */
    void drawn(Cube each) {
        List<Tile> all = new ArrayList<>();
        tiles.values().forEach(all::add);
        all.sort((a, b) -> a.cy != b.cy ? Integer.compare(a.cy, b.cy) : a.cz != b.cz ? Integer.compare(a.cz, b.cz) : Integer.compare(a.cx, b.cx));
        for (Tile t : all) {
            for (int i = t.drawn.nextSetBit(0); i >= 0; i = t.drawn.nextSetBit(i + 1)) {
                int bx = (t.cx << 5 | i & 31) << 2;
                int bz = (t.cz << 5 | i >> 5 & 31) << 2;
                int by = (t.cy << 5 | i >> 10) << 2;
                for (int s = 0; s < CUBES; s++) {
                    int id = t.now(i, s);
                    if (VoxelType.isSolid(id) && id != t.was(i, s)) {
                        each.at(bx + (s & 3), by + (s >> 4), bz + (s >> 2 & 3), id);
                    }
                }
            }
        }
    }

    /** Takes away what was drawn at a cube, if anything was. */
    void clear(int x, int y, int z) {
        if (inside(x, y, z) && at(x, y, z) != was(x, y, z) && VoxelType.isSolid(at(x, y, z))) {
            restore(x, y, z);
        }
    }

    // ------------------------------------------------------------------ what falls

    private int index(int x, int y, int z) {
        return ((y - y0) * (z1 - z0) + z - z0) * (x1 - x0) + x - x0;
    }

    /**
     * Lets fall what nothing holds: each piece of what was drawn that touches neither the ground nor anything that does comes
     * straight down until it lies on something. What finds nothing within {@code depth} blocks is gone, over the edge: for 0, all of it.
     *
     * @return how many cubes fell
     */
    int settle(double depth) {
        IntMap<int[]> loose = new IntMap<>();
        List<int[]> next = new ArrayList<>();
        // All that was drawn, and of that what the ground holds.
        for (Tile t : tiles.values()) {
            for (int i = t.drawn.nextSetBit(0); i >= 0; i = t.drawn.nextSetBit(i + 1)) {
                int bx = (t.cx << 5 | i & 31) << 2;
                int bz = (t.cz << 5 | i >> 5 & 31) << 2;
                int by = (t.cy << 5 | i >> 10) << 2;
                for (int s = 0; s < CUBES; s++) {
                    int id = t.now(i, s);
                    if (VoxelType.isSolid(id) && id != t.was(i, s)) {
                        int[] c = {bx + (s & 3), by + (s >> 4), bz + (s >> 2 & 3), id, t.pinned != null && t.pinned.get(i << 6 | s) ? 1 : 0};
                        if (inside(c[0], c[1], c[2])) {
                            loose.put(index(c[0], c[1], c[2]), c);
                        }
                    }
                }
            }
        }
        // In an order that doesn't depend on how the map keeps them.
        int[] order = new int[loose.size];
        int n = 0;
        for (int k : loose.keys().toArray().toArray()) {
            order[n++] = k;
        }
        Arrays.sort(order);
        for (int k : order) {
            int[] c = loose.get(k);
            if (c[4] == 1 || bare(c[0], c[1] - 1, c[2]) || bare(c[0] - 1, c[1], c[2]) || bare(c[0] + 1, c[1], c[2])
                    || bare(c[0], c[1], c[2] - 1) || bare(c[0], c[1], c[2] + 1) || bare(c[0], c[1] + 1, c[2])) {
                next.add(c);
            }
        }
        for (int[] c : next) {
            loose.remove(index(c[0], c[1], c[2]));
        }
        reach(loose, next);
        int fell = 0;
        for (int k : order) {
            int[] c = loose.remove(k);
            if (c == null) {
                continue;
            }
            // The lowest left: everything it hangs together with comes down as one.
            List<int[]> piece = new ArrayList<>();
            piece.add(c);
            reach(loose, piece);
            fell += piece.size();
            for (int[] p : piece) {
                restore(p[0], p[1], p[2]);
            }
            int most = (int) (depth * 4);
            int gap = most;
            for (int[] p : piece) {
                int d = 0;
                while (d < gap && inside(p[0], p[1] - d - 1, p[2]) && open(p[0], p[1] - d - 1, p[2])) {
                    d++;
                }
                gap = Math.min(gap, inside(p[0], p[1] - d - 1, p[2]) ? d : most);
            }
            if (gap < most) {
                for (int[] p : piece) {
                    set(p[0], p[1] - gap, p[2], (byte) p[3]);
                }
            }
        }
        return fell;
    }

    /** Takes out of {@code loose} all that hangs together with what is in {@code next}, corner to corner, and adds it to that. */
    private void reach(IntMap<int[]> loose, List<int[]> next) {
        for (int i = 0; i < next.size() && loose.size > 0; i++) {
            int[] c = next.get(i);
            for (int k = 0; k < 27; k++) {
                int x = c[0] + k % 3 - 1;
                int y = c[1] + k / 9 - 1;
                int z = c[2] + k / 3 % 3 - 1;
                if (inside(x, y, z)) {
                    int[] o = loose.remove(index(x, y, z));
                    if (o != null) {
                        next.add(o);
                    }
                }
            }
        }
    }

    /** Puts back what was there before anything was drawn; open air where that was solid. */
    private void restore(int x, int y, int z) {
        int id = was(x, y, z);
        set(x, y, z, VoxelType.isSolid(id) && !soft(id) ? VoxelType.AIR.id() : (byte) id);
    }

    private static boolean standing(int id) {
        return id == VoxelType.WATER.ordinal() || id == VoxelType.SEA.ordinal() || id == VoxelType.BRINE.ordinal();
    }

    /**
     * Lets the water in, for what isn't tight any more: where there was standing water and is air now, there is water again, and it runs into
     * whatever has been dug beside it or under it, as high as it stands itself. A stream one block deep stays outside.
     *
     * @param sea how high the sea stands, in cubes, for where rock over the water hides that; less than anything where there is none
     */
    void flood(int sea) {
        List<int[]> next = new ArrayList<>();
        for (Tile t : tiles.values()) {
            for (int i = t.drawn.nextSetBit(0); i >= 0; i = t.drawn.nextSetBit(i + 1)) {
                byte[] c = t.fine.get(i);
                for (int s = 0; s < CUBES; s++) {
                    if (c[s] != AIR) {
                        continue;
                    }
                    int was = t.was(i, s);
                    if (standing(was)) {
                        c[s] = (byte) was;
                    } else if (was != AIR) {
                        next.add(new int[]{(t.cx << 5 | i & 31) << 2 | s & 3, (t.cy << 5 | i >> 10) << 2 | s >> 4, (t.cz << 5 | i >> 5 & 31) << 2 | s >> 2 & 3});
                    }
                }
            }
        }
        // What was dug, or grew there: from the cubes with deep water beside or over them on to all that are open round those, as high as that water stands.
        // Where it stands highest comes first.
        int top = 1 + next.stream().mapToInt(c -> c[1]).max().orElse(0);
        List<int[]> from = new ArrayList<>();
        for (int[] c : next) {
            int best = c[1];
            int in = 0;
            for (int k = 0; k < 5; k++) {
                int x = c[0] + (k == 0 ? 1 : k == 1 ? -1 : 0);
                int y = c[1] + (k == 4 ? 1 : 0);
                int z = c[2] + (k == 2 ? 1 : k == 3 ? -1 : 0);
                int id = at(x, y, z);
                if (standing(id) && standing(at(x, y + 4, z))) {
                    while (y < top && standing(at(x, y, z))) {
                        y++;
                    }
                    y = y < sea && at(x, y, z) != AIR ? sea : y;
                    in = y > best ? id : in;
                    best = Math.max(best, y);
                }
            }
            if (in != 0) {
                from.add(new int[]{c[0], c[1], c[2], in, best});
            }
        }
        from.sort(Comparator.comparingInt(c -> -c[4]));
        List<int[]> wet = new ArrayList<>();
        for (int[] c : from) {
            wet(wet, c[0], c[1], c[2], c);
            while (!wet.isEmpty()) {
                int[] o = wet.removeLast();
                for (int k = 0; k < 6; k++) {
                    wet(wet, o[0] + (k == 0 ? 1 : k == 1 ? -1 : 0), o[1] + (k == 4 ? 1 : k == 5 ? -1 : 0), o[2] + (k == 2 ? 1 : k == 3 ? -1 : 0), c);
                }
            }
        }
        seeps(next, sea);
    }

    /** Room that is shut in under the level of the sea, between stones or behind silt, fills through the joints if there is water within three blocks of it. */
    private void seeps(List<int[]> dug, int sea) {
        LongMap<Boolean> seen = new LongMap<>();
        for (int[] c : dug) {
            if (at(c[0], c[1], c[2]) != AIR || seen.containsKey(key(c[0], c[1], c[2]))) {
                continue;
            }
            List<int[]> room = new ArrayList<>(List.of(c));
            seen.put(key(c[0], c[1], c[2]), true);
            boolean shut = true;
            int water = 0;
            for (int n = 0; n < room.size(); n++) {
                int[] o = room.get(n);
                shut &= o[1] < sea;
                for (int k = 0; k < 6; k++) {
                    int dx = k == 0 ? 1 : k == 1 ? -1 : 0;
                    int dy = k == 4 ? 1 : k == 5 ? -1 : 0;
                    int dz = k == 2 ? 1 : k == 3 ? -1 : 0;
                    int x = o[0] + dx;
                    int y = o[1] + dy;
                    int z = o[2] + dz;
                    if (at(x, y, z) == AIR) {
                        shut &= was(x, y, z) != AIR;
                        if (shut && !seen.containsKey(key(x, y, z))) {
                            seen.put(key(x, y, z), true);
                            room.add(new int[]{x, y, z});
                        }
                    }
                    for (int off = 1; off <= 12 && water == 0; off++) {
                        int id = at(o[0] + dx * off, o[1] + dy * off, o[2] + dz * off);
                        water = standing(id) ? id : 0;
                    }
                }
            }
            if (shut && water != 0) {
                for (int[] o : room) {
                    set(o[0], o[1], o[2], (byte) water);
                }
            }
        }
    }

    /** Lets it into a cube that is open and wasn't, if that is lower than it stands: {@code of} is where it comes from, with what it is and how high. */
    private void wet(List<int[]> wet, int x, int y, int z, int[] of) {
        if (y < of[4] && at(x, y, z) == AIR && was(x, y, z) != AIR) {
            set(x, y, z, (byte) of[3]);
            wet.add(new int[]{x, y, z});
        }
    }

    // ------------------------------------------------------------------ what comes out

    /** What is different in one chunk: block indices, what each is now, and for the {@code FINE} ones, one after the other, their cubes. */
    record Piece(int cx, int cy, int cz, int[] keys, byte[] ids, byte[] cubes) {
    }

    List<Piece> blocks() {
        List<Piece> out = new ArrayList<>();
        for (Tile t : tiles.values()) {
            int[] keys = new int[t.drawn.cardinality()];
            byte[] ids = new byte[keys.length];
            byte[] cubes = new byte[keys.length * CUBES];
            int n = 0;
            int fine = 0;
            for (int i = t.drawn.nextSetBit(0); i >= 0; i = t.drawn.nextSetBit(i + 1)) {
                byte[] c = t.fine.get(i);
                boolean same = true;
                boolean before = true;
                for (int s = 0; s < CUBES; s++) {
                    same &= c[s] == c[0];
                    before &= c[s] == t.was(i, s);
                }
                if (before) {
                    continue;
                }
                keys[n] = i;
                ids[n++] = same ? c[0] : (byte) FINE;
                if (!same) {
                    System.arraycopy(c, 0, cubes, fine, CUBES);
                    fine += CUBES;
                }
            }
            if (n > 0) {
                out.add(new Piece(t.cx, t.cy, t.cz, Arrays.copyOf(keys, n), Arrays.copyOf(ids, n), Arrays.copyOf(cubes, fine)));
            }
        }
        return out;
    }

    /**
     * The same in the voxels of distant terrain, {@code stride} blocks wide: where each is (in voxels), and in the smaller ones what each of
     * its 64 parts is now, {@link #KEEP} for those that are as they were. {@code whole} is what all of one is, or {@link #KEEP} where its parts differ.
     */
    record Far(int stride, int[] x, int[] y, int[] z, byte[] whole, byte[] parts) {
    }

    /** Up to this voxel size a voxel is drawn in quarters. */
    static final int QUARTERS = 4;
    /** What fills so much of a voxel is what it is, whatever its size. */
    private static final double FULL = 0.35;
    /** How many cubes of the box {@link #mostly} looked at last something was built in, or are the inside of it. */
    private int filled;
    /** How many columns of the box {@link #cover} looked at last meet something, along x, y and z. */
    private final int[] across = new int[3];
    /** How many of everything do, or -1 while nobody has counted. */
    private int covers = -1;

    Far far(int stride) {
        LongMap<int[]> voxels = new LongMap<>();
        for (Tile t : tiles.values()) {
            for (int i = t.drawn.nextSetBit(0); i >= 0; i = t.drawn.nextSetBit(i + 1)) {
                int vx = Math.floorDiv(t.cx << 5 | i & 31, stride);
                int vy = Math.floorDiv(t.cy << 5 | i >> 10, stride);
                int vz = Math.floorDiv(t.cz << 5 | i >> 5 & 31, stride);
                long k = key(vx, vy, vz);
                if (!voxels.containsKey(k)) {
                    voxels.put(k, new int[]{vx, vy, vz});
                }
            }
        }
        int size = voxels.size;
        int[] xs = new int[size];
        int[] ys = new int[size];
        int[] zs = new int[size];
        byte[] whole = new byte[size];
        boolean quarters = stride <= QUARTERS;
        byte[] parts = new byte[quarters ? size * CUBES : 0];
        int[] counts = new int[VoxelType.count()];
        int n = 0;
        LongMap<Byte> large = quarters ? null : large(voxels, stride, counts);
        for (int[] v : voxels.values()) {
            int cx = v[0] * stride * 4;
            int cy = v[1] * stride * 4;
            int cz = v[2] * stride * 4;
            if (!quarters) {
                Byte all = large.get(key(v[0], v[1], v[2]));
                if (all == null) {
                    continue;
                }
                whole[n] = all;
            } else {
                boolean any = false;
                boolean same = true;
                for (int k = 0; k < CUBES; k++) {
                    int px = cx + (k & 3) * stride;
                    int py = cy + (k >> 4) * stride;
                    int pz = cz + (k >> 2 & 3) * stride;
                    byte p = mostly(px, py, pz, stride, counts, 0.5);
                    // A floor of boards is thin, and still all there is to see from above.
                    if (p == KEEP && filled > 0) {
                        cover(px, py, pz, stride);
                        if (Math.max(across[0], Math.max(across[1], across[2])) >= 0.75 * stride * stride) {
                            p = most(counts);
                        }
                    }
                    parts[n * CUBES + k] = p;
                    any |= p != KEEP;
                    same &= p == parts[n * CUBES];
                }
                if (!any) {
                    continue;
                }
                whole[n] = same ? parts[n * CUBES] : KEEP;
            }
            xs[n] = v[0];
            ys[n] = v[1];
            zs[n++] = v[2];
        }
        return new Far(stride, Arrays.copyOf(xs, n), Arrays.copyOf(ys, n), Arrays.copyOf(zs, n), Arrays.copyOf(whole, n),
                Arrays.copyOf(parts, quarters ? n * CUBES : 0));
    }

    /**
     * What the voxels bigger than a house are. Hardly one of them is filled by what stands there, and still it mustn't go from sight all at once: so many of
     * them stand for it that they cover about as much as it does, seen from outside, those it covers most of.
     */
    private LongMap<Byte> large(LongMap<int[]> voxels, int stride, int[] counts) {
        record Part(long key, byte of, int covers) {
        }
        LongMap<Byte> out = new LongMap<>();
        List<Part> parts = new ArrayList<>();
        int wide = stride * 4;
        double size = Math.pow(wide, 3);
        for (int[] v : voxels.values()) {
            int cx = v[0] * wide;
            int cy = v[1] * wide;
            int cz = v[2] * wide;
            long key = key(v[0], v[1], v[2]);
            byte now = mostly(cx, cy, cz, wide, counts, 0);
            boolean light = counts[LAMP] * 2 >= FULL * size;
            if (now == AIR || light || filled >= FULL * size) {
                out.put(key, now); // something dug away, a great lamp, or something great
                continue;
            }
            if (now == LAMP) {
                counts[LAMP] = 0;
                now = most(counts);
            }
            if (now == KEEP || now == AIR || stands(cx, cy, cz, wide) >= size / 2) {
                continue; // no more than another colour on rock that is there anyway
            }
            cover(cx, cy, cz, wide);
            parts.add(new Part(key, now, across[0] + across[1] + across[2]));
        }
        parts.sort(Comparator.comparingInt(Part::covers).reversed().thenComparingLong(Part::key));
        int many = (int) Math.round(covers() / (3.0 * wide * wide)) - out.size;
        for (Part p : parts.subList(0, Math.clamp(many, 0, parts.size()))) {
            out.put(p.key, p.of);
        }
        return out;
    }

    /** Whether something was put, or is the inside of what was put, where the ground had nothing. */
    private static boolean added(Tile t, int i, int s) {
        if (t.rooms != null && t.rooms.get(i << 6 | s)) {
            return true;
        }
        if (!t.drawn.get(i)) {
            return false;
        }
        int now = t.now(i, s);
        return VoxelType.isVisible(now) && !VoxelType.isWater(now) && now != t.was(i, s) && soft(t.was(i, s));
    }

    /** How much of a box of cubes {@code wide} along each side is covered, seen along x, y and z, by what was built there: into {@link #across}. */
    private void cover(int cx, int cy, int cz, int wide) {
        BitSet x = new BitSet(wide * wide);
        BitSet y = new BitSet(wide * wide);
        BitSet z = new BitSet(wide * wide);
        for (int b = 0; b < wide; b++) {
            for (int c = 0; c < wide; c++) {
                for (int a = 0; a < wide; a++) {
                    Tile t = known(cx + a, cy + b, cz + c);
                    if (t != null && added(t, block(cx + a, cy + b, cz + c), sub(cx + a, cy + b, cz + c))) {
                        x.set(b * wide + c);
                        y.set(c * wide + a);
                        z.set(b * wide + a);
                    }
                }
            }
        }
        across[0] = x.cardinality();
        across[1] = y.cardinality();
        across[2] = z.cardinality();
    }

    /** The same for everything there is, along x, y and z together. */
    private int covers() {
        if (covers < 0) {
            Set<Long> seen = new HashSet<>();
            for (Tile t : tiles.values()) {
                for (int i = 0; i < t.now.length; i++) {
                    for (int s = 0; s < CUBES && (t.rooms != null || t.drawn.get(i)); s++) {
                        if (added(t, i, s)) {
                            long x = (t.cx << 5 | i & 31) << 2 | s & 3;
                            long y = (t.cy << 5 | i >> 10) << 2 | s >> 4;
                            long z = (t.cz << 5 | i >> 5 & 31) << 2 | s >> 2 & 3;
                            seen.add((y & 0xFFFFFFFL) << 28 | z & 0xFFFFFFFL);
                            seen.add(1L << 60 | (x & 0xFFFFFFFL) << 28 | z & 0xFFFFFFFL);
                            seen.add(2L << 60 | (x & 0xFFFFFFFL) << 28 | y & 0xFFFFFFFL);
                        }
                    }
                }
            }
            covers = seen.size();
        }
        return covers;
    }

    /** How many cubes of a box are ground that was there before, as far as it was ever looked at. */
    private int stands(int cx, int cy, int cz, int wide) {
        int n = 0;
        for (int y = cy; y < cy + wide; y += 4) {
            for (int z = cz; z < cz + wide; z += 4) {
                for (int x = cx; x < cx + wide; x += 4) {
                    Tile t = known(x, y, z);
                    if (t == null) {
                        x |= 127;
                        x -= 3;
                        continue;
                    }
                    n += soft(t.was(block(x, y, z), 0)) ? 0 : CUBES;
                }
            }
        }
        return n;
    }

    /** What a box of cubes {@code wide} along each side has turned into: a material, air, or {@link #KEEP} if too little of it has changed. */
    private byte mostly(int cx, int cy, int cz, int wide, int[] counts, double share) {
        int solid = 0;
        int gone = 0;
        int room = 0;
        int open = AIR;
        Arrays.fill(counts, 0);
        for (int y = cy; y < cy + wide; y++) {
            for (int z = cz; z < cz + wide; z++) {
                for (int x = cx; x < cx + wide; x++) {
                    Tile t = known(x, y, z);
                    if (t == null) {
                        x |= 127;
                        continue;
                    }
                    int i = block(x, y, z);
                    int s = sub(x, y, z);
                    boolean indoors = t.rooms != null && t.rooms.get(i << 6 | s);
                    if (indoors) {
                        room++;
                    }
                    if (!t.drawn.get(i)) {
                        x |= indoors || t.rooms != null ? 0 : 3;
                        continue;
                    }
                    int now = t.now(i, s);
                    int was = t.was(i, s);
                    if (now == was) {
                        continue;
                    }
                    if (VoxelType.isVisible(now) && !VoxelType.isWater(now)) {
                        solid++;
                        // A flame is seen from further than anything else its size.
                        counts[now] += now == LAMP ? 24 : 1;
                        room -= indoors ? 1 : 0;
                    } else {
                        gone++;
                        open = now;
                    }
                }
            }
        }
        int all = wide * wide * wide;
        filled = solid + room;
        if (solid > 0 && (solid + (wide > 2 ? room : 0) >= share * all || counts[LAMP] * 2 >= Math.max(share, FULL) * all)) {
            return most(counts);
        }
        return gone >= 0.5 * all ? (byte) open : KEEP;
    }

    private static byte most(int[] counts) {
        int best = 0;
        for (int k = 1; k < counts.length; k++) {
            if (counts[k] > counts[best]) {
                best = k;
            }
        }
        return (byte) best;
    }

    /** The lowest and highest corner of all chunks that something was drawn in, in blocks, or null for nothing. */
    int[] box() {
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (Tile t : tiles.values()) {
            for (int i = t.drawn.nextSetBit(0); i >= 0; i = t.drawn.nextSetBit(i + 1)) {
                int x = t.cx << 5 | i & 31;
                int y = t.cy << 5 | i >> 10;
                int z = t.cz << 5 | i >> 5 & 31;
                b[0] = Math.min(b[0], x);
                b[1] = Math.min(b[1], y);
                b[2] = Math.min(b[2], z);
                b[3] = Math.max(b[3], x);
                b[4] = Math.max(b[4], y);
                b[5] = Math.max(b[5], z);
            }
        }
        return b[0] > b[3] ? null : b;
    }

    /** Chunks of ground made for it. */
    int chunks() {
        return tiles.size;
    }
}
