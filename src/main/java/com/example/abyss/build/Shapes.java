package com.example.abyss.build;

import com.badlogic.gdx.utils.LongArray;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.item.Stuff;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * Works out what something would be made of, for how the world is where it is to go: which quarter cubes, of what, and what it takes. Nothing
 * here changes the world ({@link Works#add} does).
 */
public final class Shapes {

    /** How long a beam can be, in blocks, and how much of a gap can be filled at once, in cells. */
    public static final double LONGEST = 12;
    /** From how many cubes off a fill ends at a beam or at another fill. */
    private static final int PASSES = 5;
    static final int BIGGEST = 2600;
    /** How far a beam goes into what it is stretched to, so that it is held there. */
    private static final double INTO = 0.26;
    /** Two beams lie in one plane if none of their ends is further out of it than this. */
    private static final double FLAT = 0.3;

    private Shapes() {
    }

    /** What the wood and the rock of a layer are, each with a second kind for variety. */
    private static VoxelType[] local(double y) {
        return switch (Layer.forY((int) Math.floor(y))) {
            case SURFACE -> new VoxelType[]{TIMBER, BARK, COBBLE, STONE};
            case THE_EDGE -> new VoxelType[]{DEADWOOD, TIMBER, STONE, COBBLE};
            case FOREST_DEPTHS -> new VoxelType[]{DEADWOOD, BARK, STONE, COBBLE};
            case HANGING_GARDENS -> new VoxelType[]{ROTWOOD, BARK, SANDSTONE, OCHRE};
            case THE_THROAT -> new VoxelType[]{DEADWOOD, ROTWOOD, WINDSTONE, SANDSTONE};
            case CLOUD_FLOOR, UPSIDE_DOWN_FOREST -> new VoxelType[]{DEADWOOD, TIMBER, STONE, RUBBLE};
            case THE_SPLINTERS -> new VoxelType[]{TIMBER, DEADWOOD, SHALE, STONE};
            case OCEANIA -> new VoxelType[]{DEADWOOD, TIMBER, SHELL, SANDSTONE};
            default -> new VoxelType[]{DEADWOOD, BARK, BASALT, SHALE};
        };
    }

    static float hash(int x, int y, int z) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 32)) * 0xD6E8FEB86659FD93L;
        h ^= h >>> 32;
        return (h >>> 40) * 0x1p-24f;
    }

    // ------------------------------------------------------------------ beams

    /** A beam between two points, half a block thick, at any angle. */
    public static Work beam(Works works, double ax, double ay, double az, double bx, double by, double bz) {
        Work w = new Work(Work.Sort.BEAM);
        w.ax = ax;
        w.ay = ay;
        w.az = az;
        w.bx = bx;
        w.by = by;
        w.bz = bz;
        double long_ = length(w);
        double[] d = {(bx - ax) / long_, (by - ay) / long_, (bz - az) / long_};
        // Square to it: one way level, and the other.
        double flat = Math.hypot(d[0], d[2]);
        double[] u = flat < 0.05 ? new double[]{1, 0, 0} : new double[]{-d[2] / flat, 0, d[0] / flat};
        double[] v = {u[1] * d[2] - u[2] * d[1], u[2] * d[0] - u[0] * d[2], u[0] * d[1] - u[1] * d[0]};
        VoxelType[] local = local((ay + by) / 2);
        int salt = (int) Math.floor(ax * 4) * 31 + (int) Math.floor(ay * 4) * 7 + (int) Math.floor(az * 4);
        int x0 = (int) Math.floor((Math.min(ax, bx) - 0.8) * 4);
        int y0 = (int) Math.floor((Math.min(ay, by) - 0.8) * 4);
        int z0 = (int) Math.floor((Math.min(az, bz) - 0.8) * 4);
        int x1 = (int) Math.floor((Math.max(ax, bx) + 0.8) * 4);
        int y1 = (int) Math.floor((Math.max(ay, by) + 0.8) * 4);
        int z1 = (int) Math.floor((Math.max(az, bz) + 0.8) * 4);
        boolean lashedA = !joins(works, ax, ay, az).isEmpty();
        boolean lashedB = !joins(works, bx, by, bz).isEmpty();
        for (int y = y0; y <= y1; y++) {
            for (int z = z0; z <= z1; z++) {
                for (int x = x0; x <= x1; x++) {
                    double ox = (x + 0.5) / 4 - ax;
                    double oy = (y + 0.5) / 4 - ay;
                    double oz = (z + 0.5) / 4 - az;
                    double t = ox * d[0] + oy * d[1] + oz * d[2];
                    if (t < -INTO || t > long_ + INTO) {
                        continue;
                    }
                    double a = Math.abs(ox * u[0] + oy * u[1] + oz * u[2]);
                    double b = Math.abs(ox * v[0] + oy * v[1] + oz * v[2]);
                    double out = Math.max(a, b);
                    // Rope wound round it where it meets another, and here and there the stub of a branch.
                    double end = lashedA && t < long_ / 2 ? t : lashedB ? long_ - t : 9;
                    boolean lashed = end > 0.28 && end < 0.8 && long_ > 1.5;
                    boolean stub = out < 0.45 && Math.min(a, b) < 0.2 && t > 1 && t < long_ - 1 && hash((int) (t * 4), salt + (a > b ? 1 : 2), 5) < 0.05;
                    if (out > 0.2501 && !stub || !works.free(x, y, z)) {
                        continue;
                    }
                    int bit = (int) Math.floor(t * 1.3 + hash(salt, 1, 2) * 9);
                    w.cubes.put(x, y, z, lashed && ((int) Math.floor(end * 4 + 0.5) & 1) == 1 ? LASHING : stub || hash(bit, salt, a > b ? 1 : 0) < 0.2 ? local[1] : local[0]);
                }
            }
        }
        w.costs(Stuff.WOOD, long_);
        return w;
    }

    public static double length(Work w) {
        return Math.sqrt((w.bx - w.ax) * (w.bx - w.ax) + (w.by - w.ay) * (w.by - w.ay) + (w.bz - w.az) * (w.bz - w.az));
    }

    /** The beams that go through a point. */
    private static List<Work> joins(Works works, double x, double y, double z) {
        List<Work> out = new ArrayList<>();
        for (Work w : works.all()) {
            if (w.sort == Work.Sort.BEAM && Math.sqrt(off(w, x, y, z)) < 0.4) {
                out.add(w);
            }
        }
        return out;
    }

    /** The square of how far a point is from a beam's middle line. */
    static double off(Work w, double x, double y, double z) {
        double t = along(w, x, y, z);
        double ox = w.ax + (w.bx - w.ax) * t - x;
        double oy = w.ay + (w.by - w.ay) * t - y;
        double oz = w.az + (w.bz - w.az) * t - z;
        return ox * ox + oy * oy + oz * oz;
    }

    /** Where along a beam's middle line a point is nearest to: 0 at its one end, 1 at the other. */
    public static double along(Work w, double x, double y, double z) {
        double dx = w.bx - w.ax;
        double dy = w.by - w.ay;
        double dz = w.bz - w.az;
        return Math.clamp(((x - w.ax) * dx + (y - w.ay) * dy + (z - w.az) * dz) / Math.max(1e-6, dx * dx + dy * dy + dz * dz), 0, 1);
    }

    // ------------------------------------------------------------------ filling a gap

    /** A gap somebody looks into: what would fill it, or why it can't be, and then as much of it as was looked at, if it is open on a side. */
    public record Gap(Work fill, String not, Cubes open) {
    }

    /** What would close the gap that is looked into, between beams and rock; null if there is no beam near to go by. */
    public static Gap fill(Works works, Work.Sort sort, double x, double y, double z, double dx, double dy, double dz) {
        List<Work> near = new ArrayList<>();
        for (Work w : works.all()) {
            if (w.sort == Work.Sort.BEAM && reaches(w, x, y, z, dx, dy, dz) < 5) {
                near.add(w);
            }
        }
        near.sort((a, b) -> Double.compare(reaches(a, x, y, z, dx, dy, dz), reaches(b, x, y, z, dx, dy, dz)));
        if (near.size() > 8) {
            near = near.subList(0, 8);
        }
        Works.Look met = works.look(x, y, z, dx, dy, dz, 14);
        double free = met == null ? 14 : met.far() + 0.3;
        Sheet best = null;
        double bestAt = Double.MAX_VALUE;
        Sheet open = null;
        double openAt = 0;
        for (int i = 0; i < near.size(); i++) {
            for (int j = i; j < near.size() + 2; j++) {
                double[] n = j < near.size() ? j == i ? null : both(near.get(i), near.get(j)) : one(near.get(i), j - near.size(), dx, dz);
                if (n == null) {
                    continue;
                }
                Work b = near.get(i);
                Plane p = Plane.through(b.ax, b.ay, b.az, n[0], n[1], n[2]);
                double t = p.meets(x, y, z, dx, dy, dz);
                if (!(t < free)) {
                    continue;
                }
                Sheet s = flood(works, p, x + dx * t, y + dy * t, z + dz * t);
                if (s == null) {
                    continue;
                }
                double facing = Math.max(0.2, Math.abs(n[0] * dx + n[1] * dy + n[2] * dz));
                if (!s.closed) {
                    if (facing > openAt) {
                        openAt = facing;
                        open = s;
                    }
                    continue;
                }
                double at = s.cells.size * p.area() / (facing * facing) * (j < near.size() ? 1 : 1.5);
                if (at < bestAt) {
                    bestAt = at;
                    best = s;
                }
            }
        }
        if (best == null) {
            if (open == null) {
                return new Gap(null, near.isEmpty() ? "It needs a beam beside it to begin from." : "There is no gap there.", null);
            }
            Cubes shown = new Cubes();
            for (int i = 0; i < Math.min(700, open.cells.size); i++) {
                shown.put(open.plane.cube(Cubes.x(open.cells.get(i)), Cubes.y(open.cells.get(i)), 0), PLANK.id());
            }
            return new Gap(null, "It is open on a side: beams or rock have to go all round it.", shown);
        }
        Work w = new Work(sort);
        w.plane = best.plane;
        w.ax = x;
        w.ay = y;
        w.az = z;
        for (int i = 0; i < best.cells.size; i++) {
            long c = best.cells.get(i);
            lay(works, w, w.cubes, Cubes.x(c), Cubes.y(c));
        }
        for (int i = 0; i < best.edges.size; i++) { // and the step across to what it ends at
            long c = best.edges.get(i);
            int off = Cubes.z(c);
            for (int k = 0; k != off; k += Integer.signum(off)) {
                put(works, w.cubes, best.plane, Cubes.x(c), Cubes.y(c), k, sort == Work.Sort.STONES ? RUBBLE : PLANK);
            }
        }
        double area = best.cells.size * best.plane.area();
        switch (sort) {
            case PLANKS -> w.costs(Stuff.WOOD, area);
            case WOVEN -> {
                w.costs(Stuff.FIBRE, area * 0.75);
                w.costs(Stuff.WOOD, area * 0.25);
            }
            default -> w.costs(Stuff.STONE, area * 2);
        }
        return new Gap(w, null, null);
    }

    /** How far a look passes a beam by, in blocks. */
    private static double reaches(Work w, double x, double y, double z, double dx, double dy, double dz) {
        double best = 99;
        for (double t = 0.5; t < 13; t += 0.5) {
            best = Math.min(best, off(w, x + dx * t, y + dy * t, z + dz * t));
        }
        return Math.sqrt(best);
    }

    /** What is square to the plane two beams lie in; null if they don't lie in one. */
    private static double[] both(Work a, Work b) {
        double[] d = {a.bx - a.ax, a.by - a.ay, a.bz - a.az};
        double[] e = {b.bx - b.ax, b.by - b.ay, b.bz - b.az};
        double[] c = {(b.ax + b.bx - a.ax - a.bx) / 2, (b.ay + b.by - a.ay - a.by) / 2, (b.az + b.bz - a.az - a.bz) / 2};
        double[] n = unit(cross(d, e), 0.15 * size(d) * size(e));
        if (n == null) {
            n = unit(cross(d, c), 0.3 * size(d));
        }
        if (n == null) {
            return null;
        }
        for (double[] p : new double[][]{{b.ax, b.ay, b.az}, {b.bx, b.by, b.bz}}) {
            if (Math.abs((p[0] - a.ax) * n[0] + (p[1] - a.ay) * n[1] + (p[2] - a.az) * n[2]) > FLAT) {
                return null;
            }
        }
        return n;
    }

    /** What is square to a plane one beam lies in: the one that stands, or the one that lies as flat as it can. */
    private static double[] one(Work a, int which, double lookX, double lookZ) {
        double[] d = {a.bx - a.ax, a.by - a.ay, a.bz - a.az};
        double flat = Math.hypot(d[0], d[2]);
        if (flat < 0.2 * size(d)) {
            // A post: the plane that faces whoever looks, in eighths of a turn; and the one after.
            double turn = Math.round(Math.atan2(lookZ, lookX) / (Math.PI / 4)) * Math.PI / 4 + which * Math.PI / 2;
            return unit(cross(cross(d, new double[]{Math.cos(turn), 0, Math.sin(turn)}), d), 1e-6);
        }
        double[] stands = {-d[2], 0, d[0]};
        return unit(which == 0 ? stands : cross(d, stands), 1e-6);
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double size(double[] a) {
        return Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
    }

    private static double[] unit(double[] a, double least) {
        double n = size(a);
        return n < least ? null : new double[]{a[0] / n, a[1] / n, a[2] / n};
    }

    /** The cells of a plane that are reached from one without going through anything; packed as {@link Cubes#key} of (b, c, 0). */
    private record Sheet(Plane plane, LongArray cells, LongArray edges, boolean closed) {
    }

    private static Sheet flood(Works works, Plane p, double x, double y, double z) {
        long at = Cubes.key((int) Math.floor(x * 4), (int) Math.floor(y * 4), (int) Math.floor(z * 4));
        int b = p.bOf(at);
        int c = p.cOf(at);
        if (!free(works, p, b, c) || beside(works, p, b, c) != 0) {
            return null;
        }
        LongArray cells = new LongArray();
        LongArray edges = new LongArray();
        LongMap<Boolean> seen = new LongMap<>();
        cells.add(Cubes.key(b, c, 0));
        seen.put(cells.get(0), Boolean.TRUE);
        for (int i = 0; i < cells.size; i++) {
            if (cells.size > BIGGEST) {
                return new Sheet(p, cells, edges, false);
            }
            long k = cells.get(i);
            for (int s = 0; s < 4; s++) {
                int nb = Cubes.x(k) + (s == 0 ? 1 : s == 1 ? -1 : 0);
                int nc = Cubes.y(k) + (s == 2 ? 1 : s == 3 ? -1 : 0);
                long n = Cubes.key(nb, nc, 0);
                if (!seen.containsKey(n) && free(works, p, nb, nc)) {
                    seen.put(n, Boolean.TRUE);
                    int off = beside(works, p, nb, nc);
                    if (off == 0) {
                        cells.add(n);
                    } else {
                        edges.add(Cubes.key(nb, nc, off));
                    }
                }
            }
        }
        return new Sheet(p, cells, edges, true);
    }

    /**
     * How far off the sheet at a cell, one way or the other, a beam or a fill is that it passes close by; 0 if there is none.
     * A fill ends there: it neither goes past a beam that isn't quite in its plane nor makes a second wall behind one.
     */
    private static int beside(Works works, Plane p, int b, int c) {
        for (int off = 1; off <= PASSES; off++) {
            for (int side = -1; side < 2; side += 2) {
                Work w = works.of(p.cube(b, c, off * side));
                if (w != null && (w.sort == Work.Sort.BEAM || w.sort == Work.Sort.PLANKS || w.sort == Work.Sort.WOVEN || w.sort == Work.Sort.STONES)) {
                    return off * side;
                }
            }
        }
        return 0;
    }

    private static boolean free(Works works, Plane p, int b, int c) {
        long k = p.cube(b, c, 0);
        return works.free(Cubes.x(k), Cubes.y(k), Cubes.z(k));
    }

    /** Lays what a fill is made of at one cell, as it was made by hand: the same each time for the same cell. */
    private static void lay(Works works, Work w, Cubes to, int b, int c) {
        Plane p = w.plane;
        VoxelType[] local = local(Cubes.y(p.cube(b, c, 0)) / 4.0);
        int salt = p.axis() * 17 + (int) Math.floor(p.at()) % 1000;
        switch (w.sort) {
            case PLANKS -> {
                // Boards three or so wide, up a wall and along a floor, no two alike, and here and there one that ends.
                int board = Math.floorDiv(b, 3);
                int piece = Math.floorDiv(c + (int) (hash(board, salt, 1) * 20), 20);
                float h = hash(board, salt, piece);
                boolean nail = Math.floorMod(b, 3) == 1 && Math.floorMod(c + (int) (hash(board, salt, 1) * 20), 20) == 1;
                put(works, to, p, b, c, 0, nail ? TIMBER : (board & 1) == 0 ? h < 0.7f ? PLANK : ROTWOOD : h < 0.6f ? DEADWOOD : h < 0.9f ? PLANK : local[0]);
            }
            case WOVEN -> {
                // Stakes, and branches that go before one and behind the next.
                boolean stake = Math.floorMod(b, 4) == 0;
                boolean before = (Math.floorDiv(b + 2, 4) + c & 1) == 0;
                put(works, to, p, b, c, 0, stake && !before ? local[1] : hash(c, Math.floorDiv(b, 9), salt) < 0.3f ? local[0] : WICKER);
                if (before && Math.floorMod(b + 2, 4) != 0) {
                    put(works, to, p, b, c, 1, hash(c, Math.floorDiv(b, 9), salt) < 0.3f ? local[0] : WICKER);
                }
            }
            default -> {
                // Stones of all sizes, laid as they fit: the nearest of points strewn over it. What is between them lies deeper.
                double best = 9;
                double second = 9;
                float which = 0;
                int row = Math.floorDiv(c, 3);
                for (int r = row - 1; r <= row + 1; r++) {
                    int column = Math.floorDiv(b + (r & 1) * 2, 4);
                    for (int q = column - 1; q <= column + 1; q++) {
                        double sb = q * 4 - (r & 1) * 2 + 0.6 + 2.8 * hash(q, r, salt);
                        double sc = r * 3 + 0.5 + 2 * hash(q, r, salt + 1);
                        double d = Math.hypot((b + 0.5 - sb) * 0.8, c + 0.5 - sc);
                        if (d < best) {
                            second = best;
                            best = d;
                            which = hash(q, r, salt + 2);
                        } else {
                            second = Math.min(second, d);
                        }
                    }
                }
                VoxelType stone = which < 0.55f ? local[2] : which < 0.8f ? local[3] : RUBBLE;
                put(works, to, p, b, c, 0, stone);
                if (second - best > 0.75) {
                    put(works, to, p, b, c, 1, stone);
                }
            }
        }
    }

    private static void put(Works works, Cubes to, Plane p, int b, int c, int off, VoxelType t) {
        long k = p.cube(b, c, off);
        if (works.free(Cubes.x(k), Cubes.y(k), Cubes.z(k))) {
            to.put(k, t.id());
        }
    }

    // ------------------------------------------------------------------ what is cut into it

    /** The cell of a fill's sheet somebody looks at, as a cube of it; 0 if they look past it all. */
    public static long cell(Work in, double x, double y, double z, double dx, double dy, double dz) {
        double t = in.plane.meets(x, y, z, dx, dy, dz);
        if (!(t < 14)) {
            return 0;
        }
        return Cubes.key((int) Math.floor((x + dx * t) * 4), (int) Math.floor((y + dy * t) * 4), (int) Math.floor((z + dz * t) * 4));
    }

    /** A door or a window between two corners on a fill, or null with nothing said; {@code not[0]} says why it can't be. */
    public static Work cut(Works works, Work.Sort sort, Work in, long from, long to, String[] not) {
        Plane p = in.plane;
        Work w = new Work(sort);
        w.plane = p;
        w.in = in.id;
        w.b0 = Math.min(p.bOf(from), p.bOf(to));
        w.b1 = Math.max(p.bOf(from), p.bOf(to));
        w.c0 = Math.min(p.cOf(from), p.cOf(to));
        w.c1 = Math.max(p.cOf(from), p.cOf(to));
        int wide = w.b1 - w.b0 + 1;
        int high = w.c1 - w.c0 + 1;
        if (wide < 2 || high < 2) {
            not[0] = "Draw it bigger.";
            return null;
        }
        if (wide > 16 || high > 16) {
            not[0] = "Four blocks each way is the most.";
            return null;
        }
        for (int c = w.c0; c <= w.c1; c++) {
            for (int b = w.b0; b <= w.b1; b++) {
                if (!in.cubes.has(p.cube(b, c, 0))) {
                    not[0] = "It has to lie all on one wall.";
                    return null;
                }
            }
        }
        w.ax = in.ax;
        w.ay = in.ay;
        w.az = in.az;
        for (int i = 0; i < in.cubes.size(); i++) {
            long c = in.cubes.at.get(i);
            if (within(w, c)) {
                w.hole.put(c, PLANK.id());
            }
        }
        double area = wide * high * p.area();
        if (sort == Work.Sort.WINDOW) {
            window(w);
            w.costs(Stuff.WOOD, area * 0.5);
            return w;
        }
        // It opens to the side, and is hung on the end, where there is the most room for it.
        int best = Integer.MAX_VALUE;
        int leaf = 0;
        for (int k = 0; k < 4; k++) {
            Work t = new Work(sort);
            t.plane = p;
            t.b0 = w.b0;
            t.b1 = w.b1;
            t.c0 = w.c0;
            t.c1 = w.c1;
            t.side = (k & 1) == 0 ? 1 : -1;
            t.far = k > 1;
            Cubes open = leaf(t, Works.OPEN);
            int stuck = 0;
            for (int i = 0; i < open.size(); i++) {
                long c = open.at.get(i);
                stuck += !in.cubes.has(c) && !works.free(Cubes.x(c), Cubes.y(c), Cubes.z(c)) ? 1 : 0;
            }
            if (stuck < best) {
                best = stuck;
                leaf = open.size();
                w.side = t.side;
                w.far = t.far;
            }
        }
        if (best > leaf * 0.3) {
            not[0] = "There is no room for it to open.";
            return null;
        }
        w.cubes = leaf(w, 0);
        w.costs(Stuff.WOOD, area);
        w.costs(Stuff.METAL, area > 1.5 ? 2 : 1);
        return w;
    }

    /** Cuts it out of what it is in, and puts it there. */
    public static Work open(Works works, Work in, Work w) {
        works.reshape(in, () -> {
            for (int i = in.cubes.size() - 1; i >= 0; i--) {
                long c = in.cubes.at.get(i);
                if (within(w, c)) {
                    in.cubes.remove(c);
                }
            }
        });
        in.whole = in.cubes.size();
        return works.add(w);
    }

    static boolean within(Work w, long cube) {
        int b = w.plane.bOf(cube);
        int c = w.plane.cOf(cube);
        return b >= w.b0 && b <= w.b1 && c >= w.c0 && c <= w.c1;
    }

    /** What was cut out of a fill is put back: the door is gone. */
    static void close(Works works, Work in, Work door) {
        works.reshape(in, () -> {
            for (int c = door.c0; c <= door.c1; c++) {
                for (int b = door.b0; b <= door.b1; b++) {
                    lay(works, in, in.cubes, b, c);
                }
            }
        });
        in.whole = in.cubes.size();
    }

    /** A door's leaf when it is so many quarters open. */
    static Cubes leaf(Work w, int swing) {
        Cubes out = new Cubes();
        Plane p = w.plane;
        int wide = w.b1 - w.b0 + 1;
        int high = w.c1 - w.c0 + 1;
        double turn = swing * Math.PI / 2 / Works.OPEN;
        int hinge = w.far ? w.b1 : w.b0;
        int way = w.far ? -1 : 1;
        for (int c = w.c0; c <= w.c1; c++) {
            for (int i = 0; i < wide; i++) {
                int up = c - w.c0;
                boolean bar = high >= 5 ? up == 1 || up == high - 2 : up == high / 2;
                boolean handle = i == wide - 1 - (wide > 3 ? 1 : 0) && up == high / 2 - (high > 6 ? 0 : 1) + (high < 3 ? 1 : 0);
                VoxelType t = handle || bar && i == 0 ? IRON : bar ? TIMBER : hash(i / 2, w.b0, 3) < 0.5f ? PLANK : ROTWOOD;
                if (swing == 0) {
                    out.put(p.cube(hinge + way * i, c, 0), t.id());
                } else {
                    int b = hinge + way * (int) Math.round(i * Math.cos(turn));
                    int a = w.side * (int) Math.round(i * Math.sin(turn));
                    out.put(p.key(p.a(hinge, c) + a, b, c), t.id());
                }
            }
        }
        for (int i = 0; swing == 0 && i < w.hole.size(); i++) { // shut, nothing is left open at a step of the sheet
            if (!out.has(w.hole.at.get(i))) {
                out.put(w.hole.at.get(i), PLANK.id());
            }
        }
        return out;
    }

    /** A frame, round if it is big enough, with bars across. */
    private static void window(Work w) {
        int wide = w.b1 - w.b0 + 1;
        int high = w.c1 - w.c0 + 1;
        for (int c = w.c0; c <= w.c1; c++) {
            for (int b = w.b0; b <= w.b1; b++) {
                double x = (b - w.b0 + 0.5 - wide / 2.0) / (wide / 2.0);
                double y = (c - w.c0 + 0.5 - high / 2.0) / (high / 2.0);
                boolean edge = b == w.b0 || b == w.b1 || c == w.c0 || c == w.c1;
                boolean frame = wide >= 5 && high >= 5 ? x * x + y * y > 0.66 : wide >= 4 && high >= 4 && edge;
                boolean bar = b - w.b0 == wide / 2 || high >= 6 && c - w.c0 == high / 2;
                if (frame || bar) {
                    w.cubes.put(w.plane.cube(b, c, 0), (frame ? TIMBER : LASHING).id());
                }
            }
        }
    }
}
