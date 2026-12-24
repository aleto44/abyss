package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * What a layer has done to a place since it was left, more the longer that is ago: each in its own way, as {@code docs/game/destruction_and_regrowth.md} has
 * it. Vines and roots where there is light, grit and limpets in the Throat, cracks and fungus in the Splinters, salt and silt by the sea, crystal below it.
 */
final class Reclaim {

    private final Work w;
    private final Canvas on;
    private final Work.Body body;
    private final Dice d;
    private final long grain;
    /** How far it has got, 0 to 1. */
    private final double much;
    /** Which way the light comes from: things grow in from there. */
    private final double lx;
    private final double lz;
    private final double[] middle;

    private Reclaim(Work w, double much) {
        this.w = w;
        this.much = much;
        on = w.on;
        body = w.body;
        d = w.dice.fork(70);
        grain = d.next();
        lx = Math.cos(w.spot.facing());
        lz = Math.sin(w.spot.facing());
        middle = body.p().world(0, 0, 0);
    }

    static void of(Work w) {
        double much = Math.clamp(w.story.old() * w.reclaim, 0, 1);
        if (w.body == null || much < 0.05) {
            return;
        }
        Reclaim r = new Reclaim(w, much);
        switch (w.spot.layer()) {
            case SURFACE, THE_EDGE, FOREST_DEPTHS -> {
                r.tree(0.3);
                r.vines(false);
                r.drifts(DIRT, 0.7);
                r.tufts();
                r.lift();
                r.roots(w.spot.lie() == Spot.Lie.CAVE ? 0.4 : 1, 0.16, 0.34);
            }
            case HANGING_GARDENS -> {
                r.tree(0.2);
                r.vines(true);
                r.adrift();
                r.tufts();
                r.roots(0.4, 0.12, 0.2);
            }
            case THE_THROAT -> {
                r.scour();
                r.drifts(RUBBLE, 1.2);
                r.bumps(SHELL, 26);
            }
            case CLOUD_FLOOR -> {
                r.tree(0.25);
                r.drifts(RUBBLE, 0.5);
                r.vines(true);
                r.tufts();
                r.lift();
                r.roots(1, 0.2, 0.45);
            }
            case THE_SPLINTERS -> {
                r.crack();
                r.brackets(14);
                r.drifts(RUBBLE, 0.6);
                r.roots(0.5, 0.15, 0.35);
            }
            case UPSIDE_DOWN_FOREST -> r.hanging();
            case OCEANIA -> {
                boolean under = w.spot.lie() == Spot.Lie.DROWNED || w.spot.lie() == Spot.Lie.BED;
                if (w.spot.lie() == Spot.Lie.BOUGH || w.spot.lie() == Spot.Lie.TUNNEL) {
                    r.hanging(); // what reaches down over the sea is still the forest's, and no salt gets up there
                } else if (under) {
                    r.drifts(SAND, 1.4);
                    r.reef();
                } else {
                    r.drifts(SAND, 0.8);
                    r.crust(SALT, 1.4, 0.5);
                }
            }
            case THE_DRAIN -> {
                // Spray, not standing water: a rime along the foot of things, and a crystal here and there.
                r.crust(SALT, 0.5, 0.7);
                r.crystals(0.2);
            }
            case THE_BOILER, THE_SOURCE -> {
                r.crust(SALT, 0.6, 0.6);
                r.crystals(1);
            }
        }
    }

    /** What the hanging forest does with a place on its limbs. */
    private void hanging() {
        brackets(8);
        vines(true);
        tufts();
        // The hollow roots are dry inside.
        if (w.spot.lie() != Spot.Lie.TUNNEL) {
            lift();
            roots(1, 0.14, 0.3);
        }
    }

    // ------------------------------------------------------------------ what there is to grow on

    /** A cube of what was built and an open side of it. */
    private record Face(int x, int y, int z, int nx, int ny, int nz) {
    }

    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}};

    private interface Which {
        boolean has(int x, int y, int z, int id, int nx, int ny, int nz);
    }

    /** The open sides of what was built that somebody asks for. */
    private List<Face> faces(Which which) {
        List<Face> out = new ArrayList<>();
        on.drawn((x, y, z, id) -> {
            for (int[] s : SIDES) {
                if (on.open(x + s[0], y + s[1], z + s[2]) && which.has(x, y, z, id, s[0], s[1], s[2])) {
                    out.add(new Face(x, y, z, s[0], s[1], s[2]));
                }
            }
        });
        return out;
    }

    private void grow(int x, int y, int z, VoxelType type) {
        if (on.open(x, y, z) && !on.isWay(x, y, z)) {
            on.set(x, y, z, type);
        }
    }

    private double patch(int which, double x, double y, double z, double wide) {
        return Dice.patch(grain + which, x / 4 / wide, y / 4 / wide, z / 4 / wide);
    }

    private double speck(int which, int x, int y, int z) {
        return Dice.speck(grain + which, x, y, z);
    }

    /** How much a spot is on the side the light comes from: from 0 on the far side to 1 on the near one. */
    private double lit(double x, double z) {
        double s = (x / 4 - middle[0]) * lx + (z / 4 - middle[2]) * lz;
        return Math.clamp(0.5 + s / (2 * Math.max(body.hx(), body.hz())), 0, 1);
    }

    // ------------------------------------------------------------------ plants

    /** Curtains hanging from eaves and lintels, and streaks up the walls. */
    private void vines(boolean everywhere) {
        for (Face f : faces((x, y, z, id, nx, ny, nz) -> id != VINE.ordinal() && id != LEAVES.ordinal())) {
            double light = everywhere ? 0.6 : lit(f.x, f.z) * lit(f.x, f.z);
            if (f.ny < 0) {
                double clump = patch(1, f.x, 0, f.z, 1.1);
                if (clump > 0.95 - 0.5 * much * light && speck(1, f.x, f.y, f.z) < 0.34) {
                    int many = 2 + (int) (speck(2, f.x, 0, f.z) * (3 + 11 * much));
                    for (int k = 1; k <= many && on.open(f.x, f.y - k, f.z); k++) {
                        grow(f.x, f.y - k, f.z, speck(3, f.x, f.y - k, f.z) < 0.12 ? LEAVES : VINE);
                    }
                }
            } else if (f.ny == 0) {
                double toLight = everywhere ? 0.55 : Math.max(0, f.nx * lx + f.nz * lz) * light + 0.15 * light;
                double streak = Dice.patch(grain + 4, f.x / 3.5, f.y / 14.0, f.z / 3.5);
                if (streak > 1.02 - 0.62 * much * toLight - 0.1 * speck(5, f.x, f.y, f.z)) {
                    grow(f.x + f.nx, f.y, f.z + f.nz, speck(6, f.x, f.y, f.z) < 0.25 ? LEAVES : VINE);
                }
            }
        }
    }

    /** Moss on whatever lies open to the sky, and small green things in it. */
    private void tufts() {
        for (Face f : faces((x, y, z, id, nx, ny, nz) -> ny > 0)) {
            double p = patch(7, f.x, f.y, f.z, 1.4);
            if (p > 0.98 - 0.55 * much) {
                on.set(f.x, f.y, f.z, MOSS);
                if (speck(8, f.x, f.y, f.z) < 0.05 * much) {
                    grow(f.x, f.y + 1, f.z, LEAVES);
                    if (speck(9, f.x, f.y, f.z) < 0.5) {
                        grow(f.x, f.y + 2, f.z, LEAVES);
                    }
                    int[] s = SIDES[(int) (speck(10, f.x, f.y, f.z) * 4)];
                    grow(f.x + s[0], f.y + 1, f.z + s[2], LEAVES);
                }
            }
        }
    }

    /**
     * Roots that came for the damp at the foot of its walls: along there with their backs showing, in under the wall, and down into the ground again.
     *
     * @param share how many, beside the usual
     */
    private void roots(double share, double thin, double thick) {
        int many = (int) Math.round((0.6 + 3 * much * much) * share * d.between(0.4, 1.3));
        VoxelType bark = w.spot.layer() == Layer.THE_EDGE || w.spot.layer() == Layer.HANGING_GARDENS ? WOOD : BARK;
        for (int k = 0; k < many; k++) {
            boolean flank = d.chance(0.5);
            double side = d.sign();
            double x = flank ? side * (body.hx() + 0.3) : body.hx() * d.between(-0.9, 0.9);
            double z = flank ? body.hz() * d.between(-0.9, 0.9) : side * (body.hz() + 0.3);
            double[] m = body.p().world(x, 0, z);
            double[] in = body.p().world(flank ? x - side : x, 0, flank ? z : z - side);
            double heading = Math.atan2(in[2] - m[2], in[0] - m[0]) + d.sign() * d.between(1, 2.1);
            root(m[0], m[2], heading, d.between(2.2, 5.5), d.between(thin, thick) * (0.6 + 0.6 * much), bark, true, 1);
        }
    }

    /**
     * One root, feeling its way over the ground and what lies on it.
     *
     * @param buried whether it comes out of the ground where it starts, or off a trunk; either way it ends in the ground
     */
    private void root(double x, double z, double heading, double far, double thick, VoxelType bark, boolean buried, int forks) {
        double y = on.floor(x, z, middle[1] + 0.3, 3, 6);
        if (Double.isNaN(y)) {
            return;
        }
        double step = 0.3;
        List<double[]> path = new ArrayList<>();
        path.add(new double[]{x, y, z});
        int stuck = 0;
        for (double s = 0; s < far; s += step) {
            heading += d.between(-0.32, 0.32);
            double nx = x + step * Math.cos(heading);
            double nz = z + step * Math.sin(heading);
            double ny = on.floor(nx, nz, y + 0.4, 1.3, 2.5);
            if (Double.isNaN(ny)) {
                heading += d.sign() * 0.9;
                if (++stuck > 6) {
                    break;
                }
                continue;
            }
            if (Math.abs(ny - y) > 0.6) {
                path.add(new double[]{x, ny, z});
            }
            x = nx;
            y = ny;
            z = nz;
            path.add(new double[]{x, y, z});
        }
        int n = path.size();
        for (int i = 1; i < n; i++) {
            double t = i / (double) n;
            double r = Math.max(0.13, thick * (buried ? 0.55 + 0.45 * Math.sin(Math.PI * t) : 1 - 0.65 * t));
            double up = r * (buried ? 1.6 * Math.sin(Math.PI * t) - 1.15 : 0.35 - 1.5 * t * t);
            double[] a = path.get(i - 1);
            double[] b = path.get(i);
            wood(a[0], a[1] + up, a[2], b[0], b[1] + up, b[2], r, bark);
        }
        if (forks > 0 && n > 9 && d.chance(0.6)) {
            double[] f = path.get(n / 2);
            root(f[0], f[2], heading + d.sign() * d.between(0.5, 1.1), far * 0.5, thick * 0.6, bark, false, 0);
        }
    }

    /** Where a house stands at a slant there is something under its high side: one great root, on its way through. */
    private void lift() {
        double[] up = body.p().world(0, 1, 0);
        double hx = middle[0] - up[0];
        double hz = middle[2] - up[2];
        double lean = Math.hypot(hx, hz);
        if (lean < 0.07 || body.high() < 2) {
            return;
        }
        hx /= lean;
        hz /= lean;
        double[] ax = body.p().world(1, 0, 0);
        double[] az = body.p().world(0, 0, 1);
        double e = Math.min(body.hx() / Math.max(0.01, Math.abs(hx * (ax[0] - middle[0]) + hz * (ax[2] - middle[2]))),
                body.hz() / Math.max(0.01, Math.abs(hx * (az[0] - middle[0]) + hz * (az[2] - middle[2])))) - 0.5;
        double cx = middle[0] + hx * e;
        double cz = middle[2] + hz * e;
        double floor = middle[1] + e * lean;
        double gap = floor - ground(cx, cz, floor);
        if (Double.isNaN(gap) || gap < 0.45) {
            return;
        }
        double thick = Math.clamp(0.5 * gap, 0.3, 0.8);
        double half = Math.max(body.hx(), body.hz()) + d.between(1.5, 3);
        double sway = d.between(0.3, 0.8);
        double[] last = null;
        for (double s = -half; s <= half; s += 0.5) {
            double off = sway * Math.sin(s * 0.7 + cx);
            double x = cx - hz * s + hx * off;
            double z = cz + hx * s + hz * off;
            double g = ground(x, z, floor + 0.5);
            if (Double.isNaN(g)) {
                last = null;
                continue;
            }
            double t = s / half;
            double r = thick * (1 - 0.3 * (s + half) / (2 * half));
            double[] at = {x, g + Math.max(0, gap - r) * (1 - t * t) - r * 1.1 * t * t, z};
            if (last != null) {
                wood(last[0], last[1], last[2], at[0], at[1], at[2], r, BARK);
            }
            last = at;
        }
    }

    /** How high the ground is under a spot, whatever was built on it; NaN if it is far down. */
    private double ground(double x, double z, double from) {
        int cx = Canvas.cube(x);
        int cz = Canvas.cube(z);
        for (int cy = Canvas.cube(from); cy > Canvas.cube(from) - 24; cy--) {
            if (on.bare(cx, cy, cz)) {
                return (cy + 1) / 4.0;
            }
        }
        return Double.NaN;
    }

    /** A piece of wood between two spots of the world, wherever there is room. */
    private void wood(double ax, double ay, double az, double bx, double by, double bz, double r, VoxelType bark) {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double l2 = Math.max(1e-6, dx * dx + dy * dy + dz * dz);
        for (int y = Canvas.cube(Math.min(ay, by) - r); y <= Canvas.cube(Math.max(ay, by) + r); y++) {
            for (int z = Canvas.cube(Math.min(az, bz) - r); z <= Canvas.cube(Math.max(az, bz) + r); z++) {
                for (int x = Canvas.cube(Math.min(ax, bx) - r); x <= Canvas.cube(Math.max(ax, bx) + r); x++) {
                    double px = (x + 0.5) / 4 - ax;
                    double py = (y + 0.5) / 4 - ay;
                    double pz = (z + 0.5) / 4 - az;
                    double t = Math.clamp((px * dx + py * dy + pz * dz) / l2, 0.0, 1.0);
                    if (Math.hypot(Math.hypot(px - t * dx, py - t * dy), pz - t * dz) <= Math.max(r, 0.15)) {
                        grow(x, y, z, speck(11, x, y, z) < 0.08 && Stuff.green(w.spot.layer()) ? MOSS : bark);
                    }
                }
            }
        }
    }

    /** A tree that came up through the floor of an old one and has its crown over what is left of the roof. */
    private void tree(double chance) {
        if (much < 0.55 || body.high() < 1.5 || w.spot.lie() == Spot.Lie.CAVE || !d.chance(chance + 0.4 * (much - 0.55))) {
            return;
        }
        double x = d.between(0.1, 0.5) * body.hx() * d.sign();
        double z = d.between(0.05, 0.55) * body.hz();
        double[] m = body.p().world(x, 0, z);
        double g = on.floor(m[0], m[2], m[1] + 0.3, 1, 5);
        double r = d.between(0.3, 0.5);
        double high = Math.min(d.between(5, 8), on.y1 / 4.0 - g - 3);
        if (Double.isNaN(g) || high < 3.5) {
            return;
        }
        Pen t = Pen.at(on, grain, m[0], g, m[2], w.spot.facing());
        // It leans to the light, in front of the frame.
        double lean = d.between(0.3, 1.2);
        t.wipe(-r - 0.5, 0, -r - lean - 0.5, r + 0.5, high, r + 0.5, (px, py, pz) -> Math.hypot(px, pz + lean * py / high) < r + 0.2);
        t.beam(0, -1, 0, r * 1.25, 0, high * 0.5, -lean * 0.5, r, Paint.of(WOOD));
        t.beam(0, high * 0.5, -lean * 0.5, r, 0, high, -lean, r * 0.6, Paint.of(WOOD));
        for (int k = 0; k < 4; k++) {
            double a = k * Math.PI / 2 + d.between(-0.4, 0.4);
            double out = d.between(1, 1.9);
            t.beam(0, high * 0.8, -lean * 0.8, 0.2, out * Math.cos(a), high + d.between(-0.2, 0.9), -lean + out * Math.sin(a), 0.14, Paint.of(WOOD));
            root(m[0], m[2], a, d.between(1.5, 3.5), r * 0.8, WOOD, false, 0);
        }
        long leaves = d.next();
        for (int k = 0; k < 5; k++) {
            double a = k * 1.3 + d.unit();
            double out = k == 0 ? 0 : d.between(0.9, 1.7);
            double cx = out * Math.cos(a);
            double cy = high + d.between(0, 0.8);
            double cz = -lean + out * Math.sin(a);
            double cr = d.between(1.1, 1.8);
            t.fill(cx - cr, cy - cr * 0.7, cz - cr, cx + cr, cy + cr * 0.8, cz + cr, (px, py, pz) -> {
                double q = Math.hypot(Math.hypot(px - cx, pz - cz), (py - cy) * 1.4) / cr;
                return q < 0.75 + 0.35 * Dice.patch(leaves, px * 2, py * 2, pz * 2) && t.speck(px, py, pz) > 0.18 * q ? LEAVES : null;
            });
        }
    }

    // ------------------------------------------------------------------ what drifts and settles

    /**
     * Earth, grit or sand left by wind and rain against whatever stands there: deepest at the foot of a wall and in the corners, more on one side than on
     * the other.
     */
    private void drifts(VoxelType what, double share) {
        double deep = share * (0.3 + 0.8 * much);
        int reach = 5 + (int) (5 * much);
        int r = (int) Math.ceil((Math.max(body.hx(), body.hz()) + 3.5) * 4);
        int n = 2 * r + 1;
        int mx = Canvas.cube(middle[0]) - r;
        int mz = Canvas.cube(middle[2]) - r;
        int low = Canvas.cube(middle[1]) - 3;
        boolean[] built = new boolean[n * n];
        on.drawn((x, y, z, id) -> {
            if (y >= low && y < low + 11 && x >= mx && z >= mz && x < mx + n && z < mz + n) {
                built[(z - mz) * n + x - mx] = true;
            }
        });
        // How high one stands in each column; where one can't, because something was built there, a wall.
        double[] floor = new double[n * n];
        int[] from = new int[n * n];
        int[] far = new int[n * n];
        List<Integer> next = new ArrayList<>();
        for (int i = 0; i < n * n; i++) {
            floor[i] = on.floor((mx + i % n + 0.5) / 4, (mz + i / n + 0.5) / 4, middle[1] + 0.1, 0.9, 4);
            far[i] = -1;
            if (built[i] && (Double.isNaN(floor[i]) || floor[i] > middle[1] + 0.6)) {
                far[i] = 0;
                from[i] = i;
                next.add(i);
            }
        }
        for (int k = 0; k < next.size(); k++) {
            int i = next.get(k);
            for (int s = 0; s < 4; s++) {
                int a = i % n + SIDES[s][0];
                int b = i / n + SIDES[s][2];
                int j = b * n + a;
                if (a >= 0 && b >= 0 && a < n && b < n && far[j] < 0 && far[i] < reach && !Double.isNaN(floor[j])) {
                    far[j] = far[i] + 1;
                    from[j] = from[i];
                    next.add(j);
                }
            }
        }
        double wind = d.unit() * 2 * Math.PI;
        boolean green = what == DIRT;
        for (int i : next) {
            if (far[i] == 0) {
                continue;
            }
            int x = i % n;
            int z = i / n;
            double lee = 0.6 + 0.4 * Math.cos(Math.atan2(z - from[i] / n, x - from[i] % n) - wind);
            double top = deep * lee * Math.pow(1 - far[i] / (reach + 1.0), 1.3) * 1.9 * (patch(12, mx + x, 0, mz + z, 1.5) - 0.12);
            int many = (int) Math.round(top * 4);
            int cy = Canvas.cube(floor[i] + 0.01);
            for (int k = 0; k < many; k++) {
                grow(mx + x, cy + k, mz + z, green && k == many - 1 && patch(13, mx + x, 0, mz + z, 0.7) > 0.45 ? GRASS : what);
            }
        }
    }

    /** Wind with grit in it: what stands up is worn down to stumps, more the higher. */
    private void scour() {
        int floor = Canvas.cube(middle[1]);
        double keeps = 2.6 - 2.1 * much;
        on.drawn((x, y, z, id) -> {
            double up = (y - floor) / 4.0;
            if (up > keeps * (0.35 + 1.3 * patch(14, x, 0, z, 1.2)) && id != IRON.ordinal()) {
                on.clear(x, y, z);
            }
        });
        on.settle(14);
    }

    // ------------------------------------------------------------------ what grows on walls

    /** Domes as big as a fist or a head, in crowds, on whatever is hard. */
    private void bumps(VoxelType what, int most) {
        List<Face> all = faces((x, y, z, id, nx, ny, nz) -> ny >= 0 && id != RUBBLE.ordinal());
        int crowds = (int) Math.round(most * much / 5);
        for (int c = 0; c < crowds && !all.isEmpty(); c++) {
            Face at = all.get(d.below(all.size()));
            for (int k = 0; k < 6; k++) {
                Face f = all.get(d.below(all.size()));
                if (Math.abs(f.x - at.x) + Math.abs(f.y - at.y) + Math.abs(f.z - at.z) < 14 || k == 0) {
                    ball(k == 0 ? at : f, d.between(0.9, 2.1), 0.6, what);
                }
            }
        }
    }

    /** A flat or round lump on a face, {@code r} cubes in radius, {@code out} of that as far out as it is wide. */
    private void ball(Face f, double r, double out, VoxelType what) {
        int q = (int) Math.ceil(r);
        for (int k = -q; k <= q; k++) {
            for (int j = -q; j <= q; j++) {
                for (int i = 0; i <= q; i++) {
                    double t = Math.hypot(Math.hypot(j, k), i / out);
                    if (t > r) {
                        continue;
                    }
                    int x = f.x + f.nx * (i + 1) + (f.nx == 0 ? j : 0);
                    int y = f.y + f.ny * (i + 1) + (f.ny == 0 ? k : 0);
                    int z = f.z + f.nz * (i + 1) + (f.nz != 0 ? 0 : f.nx == 0 ? k : j);
                    grow(x, y, z, what);
                }
            }
        }
    }

    /** Shelves of fungus on wood, one over the other. */
    private void brackets(int most) {
        List<Face> all = faces((x, y, z, id, nx, ny, nz) -> ny == 0 && (id == PLANK.ordinal() || id == DEADWOOD.ordinal() || id == ROTWOOD.ordinal() || id == TIMBER.ordinal()
                || id == MOSS.ordinal() || id == WOOD.ordinal()));
        int many = (int) Math.round(most * much * d.between(0.6, 1.1));
        for (int c = 0; c < many && !all.isEmpty(); c++) {
            Face f = all.get(d.below(all.size()));
            int tiers = 1 + d.below(3);
            for (int t = 0; t < tiers; t++) {
                double r = d.between(1.4, 3.2);
                int up = f.y + t * 3;
                for (int j = -4; j <= 4; j++) {
                    for (int i = 1; i <= 4; i++) {
                        double q = Math.hypot(j, i * 1.15);
                        if (q <= r + 0.4 && !on.open(f.x + (f.nx == 0 ? j : 0), up, f.z + (f.nx == 0 ? 0 : j))) {
                            grow(f.x + f.nx * i + (f.nx == 0 ? j : 0), up, f.z + f.nz * i + (f.nx == 0 ? 0 : j), q > r - 0.9 ? STEM : q < 1.6 ? OCHRE : FUNGUS);
                        }
                    }
                }
            }
        }
    }

    /**
     * What water left as it dried or drew back, up to so high over the floor, and about twice that over the water where a place stands out of it on a foot:
     * thick at the bottom, less and less further up.
     *
     * @param thick how much of the oldest places it covers there, from 0 to 1
     */
    private void crust(VoxelType what, double high, double thick) {
        int floor = Canvas.cube(middle[1]);
        for (Face f : faces((x, y, z, id, nx, ny, nz) -> ny >= 0)) {
            boolean over = f.y >= floor - 1;
            double up = over ? (f.y - floor) / 4.0 : drop(f);
            double line = high * (over ? 1 : 2.2) * (0.6 + 0.8 * patch(15, f.x, 0, f.z, 1.5));
            if (up < line && !on.isWay(f.x + f.nx, f.y + f.ny, f.z + f.nz) && patch(16, f.x, f.y * 2, f.z, 0.9) > 0.95 - thick * much * (1 - 0.6 * Math.max(0, up) / line)) {
                on.set(f.x, f.y, f.z, what);
                if (speck(17, f.x, f.y, f.z) < 0.25 * much) {
                    grow(f.x + f.nx, f.y + f.ny, f.z + f.nz, what);
                }
            }
        }
    }

    /** How high an open side of what was built is over the water or the ground under it, in blocks; for the top of something, over what is beside it. */
    private double drop(Face f) {
        double least = 6;
        for (int[] s : SIDES) {
            if (s[1] != 0 || f.ny == 0 && (s[0] != f.nx || s[2] != f.nz)) {
                continue;
            }
            int far = f.ny == 0 ? 1 : 3;
            int x = f.x + far * s[0];
            int z = f.z + far * s[2];
            for (int k = 0; k < 4 * least && on.open(x, f.y - k, z); k++) {
                if (VoxelType.isWater(on.at(x, f.y - k - 1, z)) || !on.open(x, f.y - k - 1, z)) {
                    least = k / 4.0;
                }
            }
        }
        return least;
    }

    /** Coral and shells on what the sea has had for long. */
    private void reef() {
        for (Face f : faces((x, y, z, id, nx, ny, nz) -> true)) {
            double p = patch(18, f.x, f.y, f.z, 1.1);
            if (p < 1 - 0.55 * much) {
                continue;
            }
            double s = speck(19, f.x, f.y, f.z);
            VoxelType what = patch(20, f.x, f.y, f.z, 0.7) > 0.55 ? SHELL : patch(21, f.x, f.y, f.z, 0.7) > 0.5 ? CORAL : MUSHROOM;
            if (s < 0.5) {
                grow(f.x + f.nx, f.y + f.ny, f.z + f.nz, what);
            }
            if (f.ny > 0 && s < 0.08 && what != SHELL) {
                int high = 2 + (int) (s * 50);
                for (int k = 1; k <= high; k++) {
                    grow(f.x, f.y + k, f.z, what);
                    if (k == high - 1) {
                        int[] n = SIDES[(int) (speck(22, f.x, k, f.z) * 4)];
                        grow(f.x + n[0], f.y + k, f.z + n[2], what);
                    }
                }
            }
        }
    }

    /** Crystal over what hot water reached: shards in bunches, out of the floor, the walls and whatever lay there. */
    private void crystals(double share) {
        List<Face> all = faces((x, y, z, id, nx, ny, nz) -> ny >= 0);
        // As many as there is room for: a cairn doesn't vanish under what a house can wear.
        double room = Math.clamp(all.size() / 2500.0, 0.12, 1.3);
        int many = (int) Math.round((2 + 9 * much) * share * room);
        for (int c = 0; c < many && !all.isEmpty(); c++) {
            Face f = all.get(d.below(all.size()));
            double big = d.between(0.5, 1) * (0.5 + 1.3 * much) * Math.clamp(Math.sqrt(room), 0.5, 1);
            for (int k = 0; k < 5; k++) {
                double x = (f.x + 0.5) / 4 + d.between(-0.3, 0.3);
                double y = (f.y + 0.5) / 4;
                double z = (f.z + 0.5) / 4 + d.between(-0.3, 0.3);
                double long1 = big * (k == 0 ? 1.5 : d.between(0.4, 1.1));
                shard(x, y, z, f.nx + d.between(-0.6, 0.6), Math.max(f.ny, 0.4) + d.between(-0.2, 0.5), f.nz + d.between(-0.6, 0.6), long1, 0.1 + 0.16 * long1);
            }
        }
    }

    private void shard(double x, double y, double z, double dx, double dy, double dz, double far, double thick) {
        double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int n = (int) Math.ceil(far * 8);
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            double r = thick * (t < 0.7 ? 1 : (1 - t) / 0.3);
            double px = x + dx / l * far * t;
            double py = y + dy / l * far * t;
            double pz = z + dz / l * far * t;
            for (int c = Canvas.cube(py - r); c <= Canvas.cube(py + r); c++) {
                for (int b = Canvas.cube(pz - r); b <= Canvas.cube(pz + r); b++) {
                    for (int a = Canvas.cube(px - r); a <= Canvas.cube(px + r); a++) {
                        if (Math.hypot(Math.hypot((a + 0.5) / 4 - px, (c + 0.5) / 4 - py), (b + 0.5) / 4 - pz) <= Math.max(r, 0.14)) {
                            grow(a, c, b, CRYSTAL);
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ what the ground does

    /** The stone went on splitting: a crack right through the place, floor, walls and all. */
    private void crack() {
        if (much < 0.3 || !d.chance(0.4 + 0.5 * much)) {
            return;
        }
        double a = d.unit() * Math.PI;
        double c = Math.cos(a);
        double s = Math.sin(a);
        double off = d.between(-0.5, 0.5) * body.hx();
        double wide = 0.15 + 0.3 * much;
        double deep = d.between(1.5, 3.5);
        double far = Math.max(body.hx(), body.hz()) + d.between(3, 6);
        int r = (int) (far * 4);
        int mx = Canvas.cube(middle[0]);
        int my = Canvas.cube(middle[1]);
        int mz = Canvas.cube(middle[2]);
        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                double along = (dx * c + dz * s) / 4;
                double side = (dz * c - dx * s) / 4 - off - 1.5 * (Dice.patch(grain + 23, along / 2.5, 0, 0) - 0.5) - 0.5 * (Dice.patch(grain + 24, along * 1.4, 0, 0) - 0.5);
                double w1 = wide * (1 - Math.abs(along) / far);
                if (Math.abs(side) > w1) {
                    continue;
                }
                double g = on.floor((mx + dx + 0.5) / 4, (mz + dz + 0.5) / 4, middle[1] + 0.3, 1, 4);
                if (Double.isNaN(g) || g > middle[1] + 1) {
                    continue;
                }
                int from = Canvas.cube(g) - (int) (4 * deep * (1 - Math.abs(side) / w1) * (1 - Math.abs(along) / far));
                for (int y = from; y < my + (int) (4 * body.high()) + 12; y++) {
                    if (y < Canvas.cube(g) || on.at(mx + dx, y, mz + dz) != on.was(mx + dx, y, mz + dz)) {
                        on.set(mx + dx, y, mz + dz, AIR);
                    }
                }
            }
        }
        on.settle(6);
    }

    /** In the Gardens what breaks off doesn't come down: it hangs about the place, each piece with a bit of moss on it. */
    private void adrift() {
        int many = (int) Math.round((2 + 7 * much) * (0.4 + w.story.wreck()));
        for (int k = 0; k < many; k++) {
            double a = d.unit() * 2 * Math.PI;
            double r = Math.max(body.hx(), body.hz()) + d.between(-0.5, 3.5);
            double[] m = {middle[0] + r * Math.cos(a), middle[1] + d.between(1.4, body.high() + 3), middle[2] + r * Math.sin(a)};
            Pen p = Pen.at(on, grain + k, m[0], m[1], m[2], d.unit() * 6).leaning(d.between(-0.7, 0.7), d.between(-0.7, 0.7));
            boolean board = d.chance(0.6);
            double hx = board ? d.between(0.4, 1.1) : d.between(0.2, 0.4);
            double hy = board ? 0.13 : d.between(0.2, 0.35);
            double hz = board ? 0.22 : hx;
            Paint of = board ? w.stuff.sound(Stuff.Way.Z) : w.stuff.stones();
            Paint pinned = (x, y, z) -> {
                double[] q = p.world(x, y, z);
                int cx = Canvas.cube(q[0]);
                int cy = Canvas.cube(q[1]);
                int cz = Canvas.cube(q[2]);
                if (on.isWay(cx, cy, cz)) {
                    return null;
                }
                on.pin(cx, cy, cz);
                return of.at(x, y, z);
            };
            p.fill(-hx, -hy, -hz, hx, hy, hz, pinned);
        }
    }
}
