package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.places.Place.Good;
import com.example.abyss.world.gen.places.Place.Role;
import com.example.abyss.world.gen.places.Stuff.Way;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.*;

/** Shelters that the town's delvers built of wood and keep up: the Low Lamp under its overhang and Rain House on its spire, and what such houses are made of. */
final class Lodges {

    private Lodges() {
    }

    // ------------------------------------------------------------------ what they are made of

    /** An opening in a wall: from where to where along it and up it. A door has no sill. */
    record Gap(double x0, double x1, double y0, double y1, boolean door) {

        static Gap door(double x) {
            return new Gap(x - 0.625, x + 0.625, 0, 2.25, true);
        }

        static Gap window(double x, double wide) {
            return new Gap(x - wide / 2, x + wide / 2, 1.25, 2.25, false);
        }

        boolean has(double x, double y) {
            return x > x0 && x < x1 && y > y0 && y < y1;
        }

        boolean frames(double x, double y) {
            return x > x0 - 0.25 && x < x1 + 0.25 && y > y0 - (door ? 0 : 0.25) && y < y1 + 0.25;
        }
    }

    /** A wall in a dark frame along the pen's front, its outside at z = 0: boards up to the rail, plaster over it, panes in its windows. */
    static void framed(Work w, Pen p, double x0, double x1, double high, Gap... gaps) {
        Paint beams = w.stuff.beams();
        Paint low = w.stuff.boards(Way.X, Way.Y, 9);
        int bays = Math.max(1, (int) Math.round((x1 - x0) / 1.8));
        double bay = (x1 - x0 - 0.25) / bays;
        p.own().fill(x0, 0, 0, x1, high, 0.25, (x, y, z) -> {
            for (Gap g : gaps) {
                if (g.has(x, y)) {
                    return g.door ? AIR : Math.abs(x - (g.x0 + g.x1) / 2) < 0.13 && g.x1 - g.x0 > 1 ? beams.at(x, y, z) : GLASS;
                }
                if (g.frames(x, y)) {
                    return beams.at(x, y, z);
                }
            }
            double in = (x - x0 - 0.125) / bay;
            if (Math.abs(in - Math.rint(in)) * bay < 0.13 || y < 0.25 || y > high - 0.25 || Math.abs(y - 1.125) < 0.13) {
                return beams.at(x, y, z);
            }
            // The end bays are braced over the rail.
            int k = (int) Math.floor(in);
            double part = in - k;
            double up = (y - 1.25) / (high - 1.5);
            if (y > 1.25 && (k == 0 && Math.abs(up - part) * bay < 0.2 || k == bays - 1 && Math.abs(up - 1 + part) * bay < 0.2)) {
                return beams.at(x, y, z);
            }
            return y < 1 ? low.at(x, y, z) : PLASTER;
        });
    }

    /** The four walls of a house whose front is the pen's, from the front wall at z = 0 back; the gaps of each as seen from outside. */
    static void walls(Work w, Pen p, double hx, double deep, double high, Gap[] front, Gap[] right, Gap[] back, Gap[] left) {
        framed(w, p, -hx, hx, high, front);
        framed(w, p.at(0, 0, deep).turned(Math.PI).grained(1), -hx, hx, high, back);
        framed(w, p.at(hx, 0, deep / 2).turned(Math.PI / 2).grained(2), -deep / 2, deep / 2, high, right);
        framed(w, p.at(-hx, 0, deep / 2).turned(-Math.PI / 2).grained(3), -deep / 2, deep / 2, high, left);
    }

    /** A rail along a line, on its posts, a gap left in it from {@code g0} to {@code g1}. */
    static void rail(Work w, Pen p, double x0, double z0, double x1, double z1, double g0, double g1) {
        double far = Math.hypot(x1 - x0, z1 - z0);
        int n = Math.max(1, (int) Math.round(far / 1.1));
        Paint beams = w.stuff.beams();
        for (int k = 0; k <= n; k++) {
            double t = far * k / n;
            if (t > g0 && t < g1) {
                continue;
            }
            double x = x0 + (x1 - x0) * k / n;
            double z = z0 + (z1 - z0) * k / n;
            p.fill(x - 0.125, 0, z - 0.125, x + 0.125, 1, z + 0.125, beams);
        }
        for (double t = 0; t < far; t += 0.1) {
            if (t <= g0 || t >= g1) {
                p.dot(x0 + (x1 - x0) * t / far, 0.9, z0 + (z1 - z0) * t / far, beams.at(0, 0, 0));
            }
        }
    }

    /** Open steps from the pen's origin, the top one level with it, down to the front until they reach the ground, a post under every other. */
    static double flight(Work w, Pen p, double wide, double tread) {
        Paint boards = w.stuff.sound(Way.X);
        Paint beams = w.stuff.beams();
        double top = 0;
        double z = 0;
        for (int k = 0; k < 40; k++) {
            z -= tread;
            top -= 0.5;
            double g = p.ground(0, z + tread / 2, 1, 40);
            double l = p.ground(-wide / 2, z + tread / 2, 1, 40);
            double r = p.ground(wide / 2, z + tread / 2, 1, 40);
            if (!Double.isNaN(g) && g >= top + 0.5 - 0.3) {
                return z + tread;
            }
            p.fill(-wide / 2, top - 0.25, z, wide / 2, top, z + tread + 0.25, boards);
            for (int side = -1; side <= 1; side += 2) {
                double x = side * (wide / 2 + 0.125);
                p.fill(x - 0.125, top - 0.5, z, x + 0.125, top + 0.25, z + tread, beams);
                double under = side < 0 ? l : r;
                if (k % 3 == 1 && !Double.isNaN(under) && under < top - 0.75) {
                    p.fill(x - 0.125, under - 0.5, z, x + 0.125, top - 0.4, z + 0.25, beams);
                }
            }
        }
        return z;
    }

    /** A lamp on a chain so long, hanging from a spot, or from what there is over that. */
    static void hung(Work w, Pen p, double x, double y, double z, double chain) {
        double[] at = p.world(x, y - 0.125, z);
        int cx = Canvas.cube(at[0]);
        int cy = Canvas.cube(at[1]);
        int cz = Canvas.cube(at[2]);
        int up = 0;
        boolean held = false;
        while (up < 10 && !held) {
            up++;
            for (int k = 0; k < 9; k++) {
                held |= !w.on.open(cx + k % 3 - 1, cy + up, cz + k / 3 - 1);
            }
        }
        up = held ? up - 1 : 0;
        Parts.chain(w, p, x, y + 0.25 * up, z, chain + 0.25 * up);
        Parts.lamp(w, p.at(x, y - chain - 0.9, z));
    }

    /** Whether there is anything at a spot. */
    static boolean solid(Work w, Pen p, double x, double y, double z) {
        double[] at = p.world(x, y, z);
        return !w.on.open(Canvas.cube(at[0]), Canvas.cube(at[1]), Canvas.cube(at[2]));
    }

    /** A line across a room between two spots at least: on to the wall on each side if one is near, or else to a post there. */
    static double[] strung(Work w, Pen p, double x0, double x1, double y, double z, double sag, VoxelType rope) {
        double[] ends = {x0, x1};
        for (int k = 0; k < 2; k++) {
            int side = k == 0 ? -1 : 1;
            double x = ends[k];
            while (Math.abs(x - ends[k]) < 2.5 && !solid(w, p, x, y, z)) {
                x += 0.25 * side;
            }
            if (Math.abs(x - ends[k]) < 2.5) {
                ends[k] = x;
                continue;
            }
            double g = p.ground(ends[k], z, y, 3);
            p.fill(ends[k] - 0.13, Double.isNaN(g) ? 0 : g - 0.25, z - 0.13, ends[k] + 0.12, y + 0.4, z + 0.12, w.stuff.beams());
        }
        p.line(ends[0], y, z, ends[1], y, z, sag, rope);
        return ends;
    }

    /** A great lantern: a block of flame in a cage of iron under a hood, its foot at the pen's origin; as wide as {@code size}. */
    static void lantern(Work w, Pen p, double size) {
        double h = size / 2;
        Paint iron = w.stuff.iron();
        double high = size * 1.25;
        p.fill(-h - 0.25, 0, -h - 0.25, h + 0.25, high + size, h + 0.25, (x, y, z) -> {
            double at = Math.max(Math.abs(x), Math.abs(z));
            if (y < 0.25) {
                return at < h + 0.25 ? iron.at(x, y, z) : null;
            }
            if (y < high) {
                boolean post = Math.abs(x) > h - 0.25 && Math.abs(z) > h - 0.25 && at < h;
                boolean hoop = Math.abs(y - high / 2) < 0.13 && at > h - 0.25 && at < h;
                return post || hoop ? iron.at(x, y, z) : at < h - 0.25 ? LAMP : null;
            }
            // The hood, in to a point.
            double t = (y - high) / size;
            return at < (h + 0.25) * (1 - t) + 0.13 ? iron.at(x, y, z) : null;
        });
        w.lit(p, 0, high / 2, 0, 24);
    }

    /** A table with a bench along each side, as long as {@code wide}, and what was left on it. */
    static void board(Work w, Pen p, double wide, Dice d) {
        Parts.table(w, p.at(0, 0, -0.625), wide, 1.25);
        Parts.bench(w, p.at(0, 0, -1.5), wide - 0.25);
        Parts.bench(w, p.at(0, 0, 1), wide - 0.25);
        VoxelType[] set = {TILE, IRON, STEM, GLASS};
        for (int k = 0; k < 3 + wide; k++) {
            p.dot(d.between(-0.45, 0.45) * wide, 0.8, d.between(-0.4, 0.4), set[d.below(set.length)]);
        }
    }

    /** A counter with shelves on the wall behind it and barrels lying at its end: the wall is at {@code z = deep}. */
    static void bar(Work w, Pen p, double wide, double deep) {
        Paint beams = w.stuff.beams();
        p.fill(-wide / 2, 0, 0, wide / 2, 0.75, 0.5, w.stuff.boards(Way.X, Way.Y, 9));
        p.fill(-wide / 2 - 0.125, 0.75, -0.125, wide / 2 + 0.125, 1, 0.625, w.stuff.sound(Way.Z));
        Parts.shelves(w, p.at(-0.5, 0, deep - 0.5), wide - 1.5, 3);
        Pen b = p.at(wide / 2 - 0.55, 0, deep - 1.1);
        b.fill(-0.625, 0, 0, 0.625, 0.25, 1, beams);
        Paint boards = w.stuff.sound(Way.X);
        Paint iron = w.stuff.iron();
        // One lying on its side, its tap to the front.
        b.fill(-0.625, 0.25, -0.125, 0.625, 1.5, 1.125, (x, y, z) -> {
            double q = Math.hypot(x, y - 0.875);
            return q > 0.64 ? null : z > 0.1 && z < 0.35 || z > 0.65 && z < 0.9 ? iron.at(x, y, z) : boards.at(x, y, z);
        });
        b.dot(0, 0.6, -0.2, IRON);
        w.holder(b, Place.What.BARREL, 0, 0.875, 0.5, 1.25, 1.25, 1.25, 0);
    }

    // ------------------------------------------------------------------ the Low Lamp

    /**
     * An inn on posts under the rock, where the way down passes over: stairs up to its porch, a common room with a fire, bunks, a loft for the hay and for
     * whoever comes late, and under it a stall for the mule. Before it the lamp it is called after hangs on a chain from the overhang, low over the path.
     */
    static boolean lowLamp(Work w) {
        Dice d = w.dice.fork(10);
        double hx = 7.25;
        double deep = 8;
        double out = 2.5;
        Work.Site s = null;
        for (int t = 0; t < 3 && s == null; t++) {
            s = w.level(15, 11.5, 12.5, 16, 2.5 + t, 0.4);
        }
        if (s == null) {
            return false;
        }
        double high = 3.25;
        Pen p = w.pen(s.x(), s.y() + 2.75, s.z(), s.facing()).at(0, 0, -2.75);
        p.mow(-hx - 1.5, -2.5, -out - 1, hx + 1.5, high + 5.5, deep + 1);
        p.mow(-3, -2.5, -out - 5, 7, high + 1, -out - 1);
        Paint beams = w.stuff.beams();
        Paint stones = w.stuff.stones();
        // Its legs, each on a flat stone, braced where nobody has to pass.
        double[] xs = {-7, -3.5, 0, 3.5, 7};
        double[] zs = {-2.25, 0.25, 4, 7.75};
        for (double z : zs) {
            for (double x : xs) {
                Parts.post(w, p, x, z, -0.5, 9, 0.5);
                double g = p.ground(x + 0.6, z, 1, 9);
                if (!Double.isNaN(g)) {
                    p.fill(x - 0.5, g - 0.5, z - 0.5, x + 0.5, g + 0.25, z + 0.5, stones);
                }
                for (int k = -1; k <= 1; k += 2) {
                    if (Math.abs(x + k) < 7) {
                        p.line(x, -1.4, z, x + k, -0.5, z, 0, beams);
                    }
                }
            }
        }
        p.fill(-hx, -0.5, -out, hx, -0.25, deep, (x, y, z) -> {
            boolean joist = Math.abs(Math.IEEEremainder(x, 1.75)) < 0.13;
            boolean sill = Math.abs(z) < 0.25 || Math.abs(z - 4) < 0.25 || z > deep - 0.5 || z < -out + 0.5;
            return joist || sill || Math.abs(x) > hx - 0.5 ? beams.at(x, y, z) : null;
        });
        p.fill(-hx, -0.25, -out, hx, 0, deep, w.stuff.boards(Way.Z, Way.X, 99));
        p.through().fill(-hx + 0.25, 0, 0.25, hx - 0.25, high, deep - 0.25, AIR);
        p.room(-hx, 0, 0, hx, high, deep);
        double door = -1;
        walls(w, p, hx, deep, high, new Gap[]{Gap.door(door), Gap.window(-5, 1.75), Gap.window(3.2, 1.25), Gap.window(5.6, 1.25)},
                new Gap[]{Gap.window(-1.6, 1.25), Gap.window(1.8, 1.25)}, new Gap[]{Gap.window(-4.6, 1.25), Gap.window(0.4, 1.25)},
                new Gap[]{Gap.window(-2.9, 1), Gap.window(2.9, 1)});
        // The door stands open.
        p.at(door - 0.625, 0, 0.1).turned(1.9).fill(0, 0, 0, 1.2, 2.2, 0.25, w.stuff.sound(Way.X));
        Pen m = p.at(0, 0, deep / 2);
        Huts.Plan plan = new Huts.Plan(hx, deep / 2, high, 0.95, false, THATCH, out, door, -1);
        Huts.porch(w, m, plan, d);
        Huts.gable(w, m.at(0, high, 0), plan, d);
        dormer(w, p, door, high, 0.95);
        rail(w, p, -hx + 0.15, -out + 0.15, hx - 0.15, -out + 0.15, door + hx - 1.35, door + hx + 1.05);
        rail(w, p, -hx + 0.15, -out + 0.2, -hx + 0.15, -0.1, 9, 9);
        rail(w, p, hx - 0.15, -out + 0.2, hx - 0.15, -0.1, 9, 9);
        Pen stairs = p.at(door, 0, -out);
        double foot = flight(w, stairs, 2.25, 0.6);
        common(w, p, d, door, deep);
        bunks(w, p, d, deep, high);
        stall(w, p, d, deep);
        // The lamp itself, from the rock overhead if there is any near enough, from a gallows of beams if not.
        double lx = 4.6;
        double lz = -out - 4.2;
        double g = p.ground(lx, lz, 3, 9);
        if (!Double.isNaN(g)) {
            Pen l = p.at(lx, g + 2.4, lz);
            double[] at = l.world(0, 3.6, 0);
            double free = w.on.over(at[0], at[1], at[2], 30);
            lantern(w, l, 1.5);
            if (free < 30) {
                Parts.chain(w, l, 0, 3.6 + free + 0.3, 0, free + 1);
            } else {
                l.beam(1.6, -2.9, 0.8, 1.6, 4.6, 0.8, 0.26, beams);
                l.beam(1.8, 4.4, 0.9, -0.3, 4.4, -0.1, 0.2, beams);
                Parts.chain(w, l, 0, 4.3, 0, 1.25);
            }
            for (int k = 0; k < 7; k++) {
                double t = (k + 0.5) / 7;
                double x = door + (lx - door) * t + d.between(-0.5, 0.5);
                double z = -out + foot + (lz + out - foot) * t * t - 0.6 + d.between(-0.4, 0.4);
                double y = p.ground(x, z, 2, 6);
                if (!Double.isNaN(y)) {
                    Parts.stone(p.at(x, y - 0.05, z).turned(d.unit() * 3), 0.6, d, stones);
                }
            }
        }
        // Its sign, over the head of the stairs.
        p.fill(door - 0.05 - 1.1, 2.6, -out - 0.3, door + 1.0, 2.85, -out - 0.05, beams);
        p.fill(door - 0.75, 2.05, -out - 0.3, door + 0.65, 2.55, -out - 0.05, (x, y, z) -> Math.hypot(x - door + 0.05, y - 2.25) < 0.2 ? LAMP : PLANK);
        notices(w, p.at(0.95, 0, 0));
        Parts.bench(w, p.at(-4.9, 0, -0.6), 2.2);
        workbench(w, p.at(4.4, 0, -0.85), d);
        poles(w, stairs.at(0, 0, foot), 1);
        // Whose place is where: whoever keeps it, whoever cooks, their eldest, who drives the mule; and guests.
        w.post(p, Place.Task.STANDS, 0, -4, 0, 7, 0);
        w.post(p, Place.Task.WRITES, 0, -5.3, 0, 2, Math.PI);
        w.post(p, Place.Task.LEANS, 0, 1, 0, -1.2, 0);
        w.post(p, Place.Task.SLEEPS, 0, 5.2, 3.25, 5.6, 0);
        w.post(p, Place.Task.STIRS, 1, -5.2, 0, 4, -Math.PI / 2);
        w.post(p, Place.Task.SWEEPS, 1, -3.4, 0, 1.2, Math.PI);
        w.post(p, Place.Task.MENDS, 1, -6, 0, 2, Math.PI);
        w.post(p, Place.Task.SLEEPS, 1, 6.45, 0.75, 6.4, 0);
        w.post(p, Place.Task.SWEEPS, 2, 4, 0, 3, Math.PI);
        w.post(p, Place.Task.SCRAPES, 2, -2.6, 0, 7, 0);
        w.post(p, Place.Task.SITS, 2, -3.1, 0, 4.65, 0);
        w.post(p, Place.Task.SLEEPS, 2, 6.45, 0.75, 1.5, 0);
        w.post(p, Place.Task.SITS, 3, -1.4, 0, 2.15, Math.PI);
        w.post(p, Place.Task.LOOKS_OUT, 3, -4.4, 0, -1.7, 0);
        w.post(p, Place.Task.SLEEPS, 3, 6.45, 2, 1.5, 0);
        w.post(p, Place.Task.SITS, -1, -2.2, 0, 4.65, 0);
        w.post(p, Place.Task.LEANS, -1, -2.8, 0, 5.3, Math.PI);
        double by = under(p, 2.6, 2);
        if (!Double.isNaN(by)) {
            w.post(p, Place.Task.STANDS, 3, 2.7, by, 2, Math.PI / 2);
        }
        double mule = under(p, 5.2, 1.6);
        if (!Double.isNaN(mule)) {
            w.moving(p, Place.Works.MULE, 5.2, mule, 1.5, Math.PI, 1);
        }
        w.doorway(p, door, 0, 0);
        Pen f = stairs.at(0, 0, foot - 1);
        double fy = f.ground(0, 0, 1.5, 3);
        w.door(f, 0, Double.isNaN(fy) ? stairs.ground(0, foot - 1, 4, 9) - 0 : fy, 0);
        w.body(m, hx, high + 2, deep / 2);
        w.refuge(p, Good.ROOF, -hx, 0, 0, hx, high + 2, deep);
        w.refuge(p, Good.ROOF, -hx, -6, 0, hx, -0.5, deep); // down to the ground, wherever that is
        return true;
    }

    /** A small gable with a window in it, over the door on the front slope. */
    private static void dormer(Work w, Pen p, double x, double high, double pitch) {
        double half = 1.25;
        double up = 1.75;
        Pen o = p.own().at(x, high, 0);
        // What is over the room behind it opens into it.
        o.wipe(-half, 0, -1, half, up + half, 3.4, (a, y, z) -> y < up + half - Math.abs(a) && y > z * pitch - 0.3);
        framed(w, o, -half, half, up, new Gap(-0.5, 0.5, 0.5, 1.25, false));
        Paint thatch = w.stuff.roofing(THATCH);
        Paint boards = w.stuff.boards(Way.X, Way.Y, 9);
        o.fill(-half - 0.6, up - 0.75, -0.6, half + 0.6, up + half + 0.8, 3.6, (a, y, z) -> {
            double at = up + half - Math.abs(a);
            if (y >= at && y < at + 0.6 && y > z * pitch) {
                return thatch.at(a, z, 3);
            }
            return y < at && y >= up && z >= 0 && z < 0.25 ? boards.at(a, y, z) : null;
        });
        for (int k = -1; k <= 1; k += 2) {
            o.fill(k < 0 ? -half : half - 0.25, 0, 0.25, k < 0 ? -half + 0.25 : half, up, 2.2, (a, y, z) -> y > z * pitch ? boards.at(z, y, a) : null);
        }
        o.fill(-0.5, 0.25, 0.25, 0.5, 0.5, 0.75, boards);
        o.fill(-0.13, 0.5, 0.3, 0.12, 0.75, 0.55, LAMP);
        w.lit(o, 0, 0.7, 0.5, 8);
    }

    /** The common room: a fire at one end with settles by it, a long table under a lamp, the counter at the back, and stairs up to the loft. */
    private static void common(Work w, Pen p, Dice d, double door, double deep) {
        Paint beams = w.stuff.beams();
        double wall = 1.75;
        // Flat stones under the stove, a settle to each side with a high back against the draught.
        p.through().fill(-7, -0.25, 2.6, -5.6, 0, 5.4, w.stuff.stones());
        // Its pipe goes over into the chimney.
        Parts.stove(w, p.at(-6.4, 0, 4).looking(1), 2.75);
        p.own().fill(-7.6, 2.5, 3.88, -6.4, 2.75, 4.12, w.stuff.iron());
        kettle(p.at(-6.35, 1, 4.15));
        // What hides the boards of the floor where everybody walks, and what hangs beside the windows.
        p.through().fill(-3.9, -0.25, 1.9, -0.7, 0, 4.9, (x, y, z) -> Math.abs(x + 2.3) > 1.35 || Math.abs(z - 3.4) > 1.25 ? BARK : CLOTH);
        for (double x : new double[]{-6.1, -4}) {
            p.fill(x, 0.9, 0.25, x + 0.25, 2.4, 0.5, CLOTH);
        }
        for (int k = -1; k <= 1; k += 2) {
            Pen s = p.at(-5.7, 0, 4 + k * 1.75).turned(k < 0 ? Math.PI : 0);
            s.fill(-0.9, 0, 0, 0.9, 0.5, 0.5, w.stuff.sound(Way.X));
            s.fill(-0.9, 0.5, 0.5, 0.9, 1.5, 0.75, w.stuff.boards(Way.X, Way.Y, 9));
        }
        board(w, p.at(-2.3, 0, 3.4), 3.5, d);
        for (double x = -4.5; x < 1; x += 2.6) {
            p.fill(x, 3, 0.25, x + 0.25, 3.25, deep - 0.25, beams);
        }
        hung(w, p, -2.1, 3.1, 3.4, 0.25);
        w.loose(p, Role.LIGHT, -1.3, 0.75, 3.5);
        bar(w, p.at(-3.6, 0, 6), 4, deep - 6 - 0.3);
        // The wall of the bunk room, up to the loft's floor, its door near the front.
        framed(w, p.at(wall, 0, deep / 2).turned(-Math.PI / 2).grained(4), -deep / 2 + 0.25, deep / 2 - 0.25, 2.75, Gap.door(2.6));
        // Steep stairs along it, from the back towards the middle, and a rail along the loft's edge.
        Paint boards = w.stuff.sound(Way.Z);
        for (int k = 0; k < 6; k++) {
            double top = 0.5 * (k + 1);
            double z = 7.3 - 0.5 * k;
            p.fill(0.3, top - 0.25, z - 0.6, wall, top, z, boards);
            p.fill(0.2, top - 0.6, z - 0.5, 0.45, top - 0.1, z, beams);
        }
        rail(w, p.at(0, 3, 0), wall, 0.4, wall, 4, 9, 9);
        rail(w, p.at(0, 3, 0), wall, 5, wall, deep - 0.4, 9, 9);
        p.fill(wall - 0.1, 0, 4.15, wall + 0.15, 4.2, 4.4, beams);
        // Coats and a coil on pegs by the door.
        for (int k = 0; k < 3; k++) {
            VoxelType cloth = k == 1 ? CLOTH : k == 0 ? BARK : CANVAS;
            p.fill(door + 0.9 + 0.6 * k, 0.9, 0.25, door + 1.3 + 0.6 * k, 1.9, 0.5, (x, y, z) -> y > 1.7 && p.speck(x, 0, z) < 0.5 ? null : cloth);
        }
    }

    /** Six bunks and a chest to every two; over them the loft, under the thatch, with hay and a bed for one more. */
    private static void bunks(Work w, Pen p, Dice d, double deep, double high) {
        double x0 = 1.75;
        double hx = 7.25;
        for (int k = 0; k < 2; k++) {
            Parts.bunk(w, p.at(hx - 0.8, 0, 0.5 + 4.9 * k), true);
        }
        Parts.bunk(w, p.at(3.4, 0, deep - 0.8).turned(-Math.PI / 2), true);
        Parts.chest(w, p.at(hx - 0.35, 0, 4).backed(1).at(0, 0, -0.75));
        Parts.chest(w, p.at(4.6, 0, deep - 1.05));
        Parts.stool(w, p.at(4.4, 0, 3.5));
        hung(w, p, 4.2, 2.75, 3.6, 0.25);
        Paint boards = w.stuff.boards(Way.Z, Way.X, 99);
        Paint beams = w.stuff.beams();
        p.own().fill(x0, 2.75, 0.25, hx - 0.25, 3, deep - 0.25, (x, y, z) -> Math.abs(Math.IEEEremainder(x, 1.4)) < 0.13 ? beams.at(x, y, z) : boards.at(x, y, z));
        // Hay to one side, the bed in the middle where one can stand.
        p.heap(5.6, 1.6, 0.1, 0.1, Paint.of(THATCH));
        p.at(0, 3, 0).fill(3, 0, 0.3, hx - 0.4, 1.5, 2.6, (x, y, z) -> y < 1.2 * (1 - Math.pow((x - 5.2) / 2.2, 2)) * (0.75 + 0.5 * p.patch(x, 0, z, 0.7)) - 0.2 * (z - 0.3) ? THATCH : null);
        Parts.bedroll(w, p.at(5.2, 3, 4.6));
        Parts.crate(w, p.at(3, 3, 5.4), 1);
        hung(w, p, 3.6, high + 3.2, 4, 0.75);
    }

    /** How high the ground is under a floor of the house, NaN for none: from under the boards on down, or it would be the floor. */
    private static double under(Pen p, double x, double z) {
        return p.at(0, -0.75, 0).ground(x, z, 0, 6) - 0.75;
    }

    /** Under the floor: a stall railed off between the legs, with hay and a trough, and the stores that needn't be dry. */
    private static void stall(Work w, Pen p, Dice d, double deep) {
        Paint beams = w.stuff.beams();
        for (int k = 0; k < 2; k++) {
            double z = k == 0 ? 0.25 : 4;
            for (int j = 0; j < 2; j++) {
                double g = under(p, 5.2, z);
                if (!Double.isNaN(g) && k == 1) {
                    p.fill(3.5, g + 0.6 + 0.6 * j, z - 0.1, 7, g + 0.8 + 0.6 * j, z + 0.15, beams);
                }
            }
        }
        double g = under(p, 3.5, 2);
        if (!Double.isNaN(g)) {
            for (int j = 0; j < 2; j++) {
                p.fill(3.4, g + 0.6 + 0.6 * j, 0.25, 3.65, g + 0.8 + 0.6 * j, 4, beams);
            }
        }
        double t = under(p, 5.4, 3.3);
        if (!Double.isNaN(t)) {
            Pen q = p.at(5.4, t, 2.9);
            q.fill(-1, 0, 0, 1, 0.75, 0.75, (x, y, z) -> Math.abs(x) < 0.75 && z > 0.2 && z < 0.55 && y > 0.25 ? y < 0.5 ? THATCH : AIR : beams.at(x, y, z));
        }
        p.heap(6.2, 1.2, 0.9, 0.7, Paint.of(THATCH));
        double b = under(p, -5.6, 5.6);
        if (!Double.isNaN(b)) {
            Parts.crate(w, p.at(-5.8, b, 5.2), 1.25);
        }
        b = under(p, -4.3, 5.3);
        if (!Double.isNaN(b)) {
            Parts.barrel(w, p.at(-4.3, b, 5.3));
        }
        double s = under(p, -1.6, 6.4);
        if (!Double.isNaN(s)) {
            Parts.woodstack(w, p.at(-1.6, s, 5.9), 2.6, 3);
        }
        double c = under(p, 2.6, -0.4);
        if (!Double.isNaN(c)) {
            Parts.bucket(w, p.at(2.6, c, -0.4));
        }
        c = under(p, 1.4, 1);
        if (!Double.isNaN(c)) {
            Parts.coil(w, p.at(1.4, c, 1));
        }
        hung(w, p, 1.75, -0.5, 1.6, 0.25);
    }

    // ------------------------------------------------------------------ what the town's camps have

    /** A kettle on whatever is under it. */
    static void kettle(Pen p) {
        p.fill(-0.25, 0, -0.25, 0.25, 0.25, 0.25, IRON);
        p.dot(0.05, 0.3, 0.05, BASALT);
        p.dot(0.35, 0.2, 0.05, IRON);
    }

    /** A board on the outside of a wall, with papers nailed to it, some over others. */
    static void notices(Work w, Pen p) {
        Dice d = w.dice.fork(61);
        p.fill(-0.75, 1, -0.25, 0.75, 2.25, 0, w.stuff.sound(Way.Y));
        for (int k = 0; k < 5; k++) {
            double x = -0.62 + 0.25 * d.below(5);
            double y = 1.1 + 0.25 * d.below(4);
            p.own().fill(x, y, -0.25, x + 0.25, y + 0.25 + 0.25 * d.below(2), 0, d.chance(0.7) ? PLASTER : CANVAS);
        }
    }

    /** A bench to work at, a vice on its edge, and a grindstone on its trestle beside it. */
    static void workbench(Work w, Pen p, Dice d) {
        Parts.table(w, p, 2.25, 0.75);
        p.fill(0.75, 0.75, 0, 1, 1, 0.25, IRON);
        p.dot(-0.5, 0.8, 0.4, IRON);
        p.fill(-0.4, 0.75, 0.25, 0.3, 0.9, 0.5, PLANK);
        Pen g = p.at(2, 0, 0.1);
        g.fill(-0.375, 0, 0, -0.125, 0.75, 0.75, w.stuff.beams());
        g.fill(0.125, 0, 0, 0.375, 0.75, 0.75, w.stuff.beams());
        g.fill(-0.125, 0.25, -0.125, 0.125, 1.25, 0.875, (x, y, z) -> Math.hypot(y - 0.75, z - 0.375) < 0.5 ? SANDSTONE : null);
        g.dot(0.45, 0.75, 0.35, IRON);
    }

    /** What shows the way to a camp to whoever has never been there: poles with a rag at the top, along the ground from the foot of its stairs to both sides, and a trodden path. */
    static void poles(Work w, Pen p, int side) {
        Dice d = w.dice.fork(62);
        Paint beams = w.stuff.beams();
        for (int s = -1; s <= 1; s += 2) {
            double x = 0;
            double z = -1.5;
            double y = 0;
            for (int k = 0; k < 24; k++) {
                x += s * 0.9;
                z -= k < 5 ? 0.5 : d.between(-0.25, 0.25);
                double g = p.ground(x, z, y + 1.5, 4);
                if (Double.isNaN(g)) {
                    break;
                }
                y = g;
                if (d.chance(0.55)) {
                    double r = d.between(0.35, 0.7);
                    double px = x;
                    double pz = z;
                    p.at(x, g, z).own().fill(-r, -0.25, -r, r, 0, r, (a, b, c) -> Math.hypot(a, c) < r * (0.6 + 0.5 * p.speck(a + px, 1, c + pz)) ? DIRT : null);
                }
                double by = x + d.between(-0.3, 0.3);
                double foot = k % 6 == 5 ? p.ground(by, z - 1.1, y + 1.5, 4) : Double.NaN;
                if (!Double.isNaN(foot)) {
                    Pen q = p.at(by, foot, z - 1.1).leaning(d.between(-0.07, 0.07), d.between(-0.07, 0.07));
                    q.fill(-0.125, -0.75, -0.125, 0.125, 3, 0.125, beams);
                    q.fill(0.125, 2.4, -0.125, 0.875, 2.9, 0.125, (a, b, c) -> a > 0.6 && b < 2.6 ? null : CLOTH);
                }
            }
        }
    }

    // ------------------------------------------------------------------ the Stovepipe

    /** A wall of sawn boards set upright between posts, with panes of glass. */
    private static void sawn(Work w, Pen p, double x0, double x1, double high, Gap... gaps) {
        Paint beams = w.stuff.beams();
        Paint boards = w.stuff.sound(Way.X);
        p.own().fill(x0, 0, 0, x1, high, 0.25, (x, y, z) -> {
            for (Gap g : gaps) {
                if (g.has(x, y)) {
                    return g.door ? AIR : Math.abs(x - (g.x0 + g.x1) / 2) < 0.13 && g.x1 - g.x0 > 1 ? beams.at(x, y, z) : GLASS;
                }
                if (g.frames(x, y)) {
                    return beams.at(x, y, z);
                }
            }
            return x < x0 + 0.25 || x > x1 - 0.25 || y > high - 0.25 || y < 0.25 ? beams.at(x, y, z) : boards.at(x, y, z);
        });
    }

    /**
     * One long room of boards from the town's saws, on short posts under the rock: bunks, a table, a counter with the stores behind it, and an iron stove whose pipe goes
     * up through the roof and stands well over it, so that whoever comes down sees the smoke before anything else. It is called after that.
     */
    static boolean stovepipe(Work w) {
        Dice d = w.dice.fork(10);
        double hx = 5.75;
        double deep = 6.5;
        double out = 2.25;
        double high = 3;
        Work.Site s = null;
        for (int t = 0; t < 3 && s == null; t++) {
            s = w.level(2 * hx + 1, deep + out + 0.5, 6.25, 14, 1.75 + t, 0.4);
        }
        if (s == null) {
            return false;
        }
        Pen p = w.pen(s.x(), s.y() + 0.5, s.z(), s.facing()).at(0, 0, -(deep - out) / 2);
        p.mow(-hx - 1, -0.5, -out - 1, hx + 1, high + 2, deep + 0.5);
        Paint beams = w.stuff.beams();
        for (double z : new double[]{-out + 0.25, 0.25, 3.25, deep - 0.25}) {
            for (int k = -2; k <= 2; k++) {
                Parts.post(w, p, k * (hx - 0.25) / 2, z, -0.25, 6, 0.25);
            }
        }
        p.fill(-hx, -0.5, -out, hx, -0.25, deep, (x, y, z) -> Math.abs(Math.IEEEremainder(x, 1.5)) < 0.13 || Math.abs(x) > hx - 0.25 || z < -out + 0.25 || z > deep - 0.25 ? beams.at(x, y, z) : null);
        p.fill(-hx, -0.25, -out, hx, 0, deep, w.stuff.sound(Way.X));
        p.through().fill(-hx + 0.25, 0, 0.25, hx - 0.25, high, deep - 0.25, AIR);
        p.room(-hx, 0, 0, hx, high, deep);
        double door = -0.5;
        sawn(w, p, -hx, hx, high, Gap.door(door), Gap.window(-3.4, 2), Gap.window(3, 2));
        sawn(w, p.at(0, 0, deep).turned(Math.PI).grained(1), -hx, hx, high);
        sawn(w, p.at(hx, 0, deep / 2).turned(Math.PI / 2).grained(2), -deep / 2, deep / 2, high, Gap.window(-0.6, 1.5));
        sawn(w, p.at(-hx, 0, deep / 2).turned(-Math.PI / 2).grained(3), -deep / 2, deep / 2, high, Gap.window(0, 0.9));
        p.at(door - 0.625, 0, 0.1).turned(1.9).fill(0, 0, 0, 1.2, 2.2, 0.25, w.stuff.sound(Way.X));
        Pen m = p.at(0, 0, deep / 2);
        Huts.Plan plan = new Huts.Plan(hx, deep / 2, high, 0.36, false, PLANK, out, door, 0);
        Huts.porch(w, m, plan, d);
        Huts.gable(w, m.at(0, high, 0), plan, d);
        // Bunks along the left wall for whoever comes by, those of the house on the right.
        for (int k = 0; k < 2; k++) {
            Parts.bunk(w, p.at(-hx + 0.8, 0, 0.5 + 2.9 * k), true);
        }
        Parts.chest(w, p.at(-hx + 0.3, 0, 2.95).backed(-1).at(0, 0, 0));
        Parts.bunk(w, p.at(hx - 0.8, 0, 0.5), true);
        // The stove in the middle of the back wall, stones under it; its pipe goes on over the roof.
        p.through().fill(-3.4, -0.25, 4.9, -1.4, 0, deep - 0.25, w.stuff.stones());
        Parts.stove(w, p.at(-2.4, 0, deep - 0.85), high + 4.25);
        kettle(p.at(-2.6, 1, deep - 0.8));
        for (int k = 0; k < 2; k++) {
            p.fill(-2.7, high + 2.4 + k, deep - 0.97, -2.1, high + 2.65 + k, deep - 0.6, (x, y, z) -> Math.abs(x + 2.4) > 0.13 ? IRON : null);
        }
        Parts.woodstack(w, p.at(-0.7, 0, deep - 0.8), 1.2, 3);
        board(w, p.at(-2.2, 0, 2.7), 2.75, d);
        p.through().fill(-3.8, -0.25, 1.2, -0.7, 0, 4.2, (x, y, z) -> Math.abs(x + 2.25) > 1.3 || Math.abs(z - 2.7) > 1.25 ? BARK : CLOTH);
        bar(w, p.at(3.1, 0, 4), 4, deep - 4 - 0.3);
        Parts.sacks(w, p.at(4.8, 0, 3.2), 2);
        hung(w, p, -2.2, 2.9, 2.7, 0.25);
        hung(w, p, 3, 2.9, 3, 0.25);
        // Before the door: what is written up, what has just come, and where tools are ground.
        notices(w, p.at(1.05, 0, 0));
        workbench(w, p.at(3.2, 0, -0.8), d);
        Parts.barrel(w, p.at(-5, 0, -0.9));
        Parts.crate(w, p.at(-3.7, 0, -1), 1);
        Parts.coil(w, p.at(-2.4, 0, -0.7));
        Pen stairs = p.at(door, 0, -out);
        double foot = flight(w, stairs, 1.75, 0.6);
        poles(w, stairs.at(0, 0, foot), 1);
        // The lamp at the turn, on an arm out over the path.
        double lx = door + 3.6;
        double lz = -out - 2.6;
        double g = p.ground(lx, lz, 3, 6);
        if (!Double.isNaN(g)) {
            Pen l = p.at(lx, g, lz);
            l.fill(-0.125, -0.75, -0.125, 0.125, 3.5, 0.125, beams);
            l.fill(-1.1, 3.25, -0.125, 0.125, 3.5, 0.125, beams);
            l.line(-0.05, 2.6, 0, -0.75, 3.25, 0, 0, beams);
            lantern(w, l.at(-0.9, 1.75, 0), 0.75);
            Parts.chain(w, l, -0.9, 3.3, 0, 0.25);
        }
        w.post(p, Place.Task.STANDS, 0, 2.6, 0, 4.95, 0);
        w.post(p, Place.Task.WRITES, 0, -1.6, 0, 3.95, 0);
        w.post(p, Place.Task.LEANS, 0, 1.9, 0, -1.1, 0);
        w.post(p, Place.Task.SLEEPS, 0, hx - 0.8, 0.75, 1.5, 0);
        w.post(p, Place.Task.STIRS, 1, -2.4, 0, 4.75, Math.PI);
        w.post(p, Place.Task.SWEEPS, 1, 0.6, 0, 2.6, 0);
        w.post(p, Place.Task.SCRAPES, 1, 1.9, 0, 4.95, 0);
        w.post(p, Place.Task.SLEEPS, 1, hx - 0.8, 2, 1.5, 0);
        w.post(p, Place.Task.SITS, 2, -2.9, 0, 1.45, Math.PI);
        w.post(p, Place.Task.HAMMERS, 2, 3.4, 0, -1.35, Math.PI);
        w.post(p, Place.Task.LOOKS_OUT, 2, -1.7, 0, -1.6, 0);
        w.post(p, Place.Task.SLEEPS, 2, -hx + 0.8, 0.75, 1.5, 0);
        w.post(p, Place.Task.SITS, -1, -2.6, 0, 3.95, 0);
        w.post(p, Place.Task.LEANS, -1, 2.8, 0, 3.4, Math.PI);
        w.doorway(p, door, 0, 0);
        Pen f = stairs.at(0, 0, foot - 1);
        double fy = f.ground(0, 0, 1.5, 3);
        w.door(f, 0, Double.isNaN(fy) ? 0 : fy, 0);
        w.body(m, hx, high + 1, deep / 2);
        w.refuge(p, Good.ROOF, -hx, 0, 0, hx, high + 1, deep);
        return true;
    }

    // ------------------------------------------------------------------ Rain House

    /** Where Rain House's bell hangs: on another ledge, over a gap. */
    record Bell(double x, double y, double z) {
    }

    /**
     * A tall narrow house in a hole where the top of a spire fell in, over the floods, its roof so steep that the rain is off it before it can soak in. The gutter fills
     * the tank.
     * From a post before the door a line goes out over the drop to a bell on another ledge: rung from here, it is over there that whatever listens goes.
     */
    static boolean rainHouse(Work w) {
        Dice d = w.dice.fork(10);
        double hx = 2.75;
        double deep = 4.75;
        double low = 2.75;
        double high = 5.25;
        Work.Site s = null;
        for (int t = 0; t < 3 && s == null; t++) {
            s = w.level(9, 7.5, 8, 7, 0.8 + 0.8 * t, 0.9);
        }
        if (s == null) {
            return false;
        }
        Pen p = w.pen(s.x(), s.y() + 0.75, s.z(), s.facing()).at(-1.25, 0, -deep / 2 + 0.75);
        p.mow(-hx - 1.5, -0.75, -4, hx + 4, high + 7, deep + 1);
        w.on.skin = Skin.rain();
        Paint beams = w.stuff.beams();
        Paint stones = w.stuff.stones();
        double door = -0.9;
        // Up off the wet on a foot of stones.
        p.fill(-hx - 0.25, -3, -0.25, hx + 0.25, -0.25, deep + 0.25, stones);
        p.fill(-hx, -0.25, 0, hx, 0, deep, w.stuff.boards(Way.Z, Way.X, 99));
        p.through().fill(-hx + 0.25, 0, 0.25, hx - 0.25, high, deep - 0.25, AIR);
        p.room(-hx, 0, 0, hx, high, deep);
        walls(w, p, hx, deep, low, new Gap[]{Gap.door(door), Gap.window(1.35, 1)}, new Gap[]{Gap.window(0.6, 1)}, new Gap[]{}, new Gap[]{});
        Pen up = p.at(0, low, 0).grained(8);
        walls(w, up, hx, deep, high - low, new Gap[]{Gap.window(-1.2, 1), Gap.window(1.2, 1)}, new Gap[]{Gap.window(0, 1.25)}, new Gap[]{Gap.window(0, 1)}, new Gap[]{});
        // The floor between, with a hatch, and stairs up to it as steep as they can be.
        Paint boards = w.stuff.boards(Way.Z, Way.X, 99);
        p.own().fill(-hx + 0.25, low - 0.25, 0.25, hx - 0.25, low, deep - 0.25, (x, y, z) -> x > 1.1 && z > deep - 3.5 ? null
                : Math.abs(Math.IEEEremainder(x, 1.2)) < 0.13 || Math.abs(x - 1) < 0.13 && z > deep - 3.5 ? beams.at(x, y, z) : boards.at(x, y, z));
        for (int k = 0; k < 5; k++) {
            double top = 0.5 * (k + 1);
            double z = deep - 2.75 + 0.5 * k;
            p.fill(1.15, top - 0.25, z, hx - 0.25, top, z + 0.5, w.stuff.sound(Way.X));
            p.fill(1.15, top - 0.75, z, 1.4, top - 0.25, z + 0.5, beams);
        }
        Pen m = p.at(0, 0, deep / 2);
        Huts.Plan plan = new Huts.Plan(hx, deep / 2, high, 1.75, false, SLATE, 0, door, -1);
        Huts.gable(w, m.at(0, high, 0), plan, d);
        p.at(door - 0.625, 0, 0.1).turned(2.1).fill(0, 0, 0, 1.2, 2.2, 0.25, w.stuff.sound(Way.X));
        // Steps up to the door, under a little roof of its own.
        double foot = flight(w, p.at(door, 0, -0.25), 1.5, 0.5);
        p.sheet(new double[]{door - 1.2, 3.1, 0}, new double[]{door + 1.2, 3.1, 0}, new double[]{door + 1.2, 2.5, -1.3}, new double[]{door - 1.2, 2.5, -1.3}, 0, w.stuff.roofing(SLATE));
        for (int k = -1; k <= 1; k += 2) {
            p.line(door + k, 2.5, -1.15, door + k, 1.8, 0, 0, beams);
        }
        tank(w, p, hx, high, d);
        inRain(w, p, d, hx, deep, low);
        runsOff(m, hx, deep / 2, w.dice.fork(12));
        if (w.spot.of() instanceof Bell b && !overTheEdge(w, p, m, new double[]{b.x, b.y, b.z}, hx, deep, door, foot)) {
            return false;
        }
        Pen f = p.at(door, 0, foot - 1.2);
        w.doorway(p, door, 0, 0);
        w.door(f, 0, Camps.zero(f.ground(0, 0, 2, 4)), 0);
        w.body(m, hx, high + 3, deep / 2);
        w.refuge(p, Good.ROOF, -hx, 0, 0, hx, high + 2, deep);
        return true;
    }

    /** The gutter along the front eave, a chain that the rain runs down by, and the tub it runs into. */
    private static void tank(Work w, Pen p, double hx, double high, Dice d) {
        Paint beams = w.stuff.beams();
        double y = high - 1.35;
        double z = -1;
        double x = hx + 1.6;
        for (double a = -hx - 0.6; a < x + 0.2; a += 0.25) {
            double at = y - 0.05 * (a + hx);
            p.fill(a, at, z - 0.25, a + 0.25, at + 0.25, z + 0.25, beams);
            p.fill(a, at + 0.25, z - 0.38, a + 0.25, at + 0.5, z - 0.12, beams);
        }
        for (double a = -hx + 0.4; a < hx; a += 1.4) {
            p.line(a, y, z + 0.1, a, y - 0.5, 0, 0, beams);
        }
        Pen t = p.at(x, Camps.zero(p.ground(x, z + 0.6, 2, 4)), z + 0.6);
        double r = 1.3;
        double tall = 2.25;
        t.fill(-r, -1, -r, r, 0.25, r, (a, b, c) -> Math.hypot(a, c) < r - 0.1 ? w.stuff.stones().at(a, b, c) : null);
        Paint staves = w.stuff.boards(Way.X, Way.Y, 9);
        Paint iron = w.stuff.iron();
        t.fill(-r - 0.1, 0.25, -r - 0.1, r + 0.1, tall + 0.25, r + 0.1, (a, b, c) -> {
            double q = Math.hypot(a, c);
            if (q > r) {
                return null;
            }
            if (b > tall) {
                // Its lid, with the hole that the chain goes down through.
                return Math.hypot(a, c + 0.5) < 0.4 ? null : w.stuff.sound(Way.X).at(a, b, c);
            }
            return q < r - 0.3 ? b < 1.9 ? GLASS : null : b > 0.6 && b < 0.9 || b > 1.6 && b < 1.9 ? iron.at(a, b, c) : staves.at(a, b, c);
        });
        double g = p.at(x, 0, z + 0.6).world(0, 0, 0)[1] - t.world(0, 0, 0)[1];
        Parts.chain(w, t, 0, y - 0.05 * (x + hx) + g, -0.5, y + g - 2.1);
        // A tap at its foot, and a bucket under that.
        t.fill(-0.13, 0.8, -r - 0.3, 0.12, 1.05, -r + 0.1, IRON);
        double b = t.ground(0, -r - 0.45, 1, 2);
        if (!Double.isNaN(b)) {
            Parts.bucket(w, t.at(0, b, -r - 0.45));
        }
    }

    /** A crack where the floor of the hole is lowest, too narrow to step into, that the rain runs off down: or the house would stand in a pond. */
    private static void runsOff(Pen m, double hx, double hz, Dice d) {
        double low = Double.MAX_VALUE;
        double at = 0;
        double far = 0;
        for (int k = 0; k < 72; k++) {
            double a = k * Math.PI / 12;
            double r = 4.4 + 0.7 * (k / 24);
            double x = r * Math.sin(a);
            double z = r * Math.cos(a);
            // Not under the house, nor by the tank or where one goes in.
            if (Math.abs(x) < hx + 1 && Math.abs(z) < hz + 1 || z < 0.5 && x > -hx - 1) {
                continue;
            }
            double g = m.ground(x, z, 1.5, 3);
            if (g < low) {
                low = g;
                at = a;
                far = r;
            }
        }
        if (low == Double.MAX_VALUE) {
            return;
        }
        Pen c = m.at(far * Math.sin(at), low, far * Math.cos(at)).turned(Math.PI / 2 - at).through();
        double bend = d.unit() * 6;
        for (double t = -2.25; t < 2.25; t += 0.25) {
            double x = 0.4 * Math.sin(1.3 * t + bend);
            double wide = Math.abs(t) < 1.4 ? 0.25 : 0.13;
            double g = c.ground(x, t, 1, 2);
            if (!Double.isNaN(g)) {
                c.fill(x - wide, g - 5 + 0.8 * t * t, t, x + wide, g + 0.1, t + 0.25, AIR);
            }
        }
    }

    /** Below, where things dry, and above, where one sleeps and keeps watch. */
    private static void inRain(Work w, Pen p, Dice d, double hx, double deep, double low) {
        Parts.table(w, p.at(0, 0, 1.6), 1, 1);
        Parts.stool(w, p.at(0.1, 0, 1.1));
        w.loose(p, Role.LIGHT, 0.2, 0.75, 2);
        Parts.shelves(w, p.at(-0.4, 0, deep - 0.75), 1.75, 3);
        Parts.barrel(w, p.at(-hx + 0.75, 0, 0.75));
        hung(w, p, -0.5, low - 0.25, 2.6, 0.25);
        // A line before the fire with whatever got wet today.
        p.line(-hx + 0.3, 2.2, 1.1, -hx + 0.9, 2.2, deep - 0.4, 0.15, THATCH);
        VoxelType[] cloth = {BARK, CLOTH, CANVAS};
        for (int k = 0; k < 3; k++) {
            VoxelType of = cloth[k];
            p.fill(-hx + 0.4, 1.3, 1.4 + 0.9 * k, -hx + 0.65, 2.15, 2 + 0.9 * k, (x, y, z) -> y < 1.55 && p.speck(0, 0, z) < 0.5 ? null : of);
        }
        w.post(p, Place.Task.MENDS, 0, 0.1, 0, 1.1, Math.PI);
        w.post(p, Place.Task.STANDS, 0, -1.1, 0, 3.1, 0);
        w.post(p, Place.Task.LOOKS_OUT, 0, -0.9, 0, 0.7, 0);
        w.post(p, Place.Task.SCRAPES, 0, -0.4, 0, deep - 1.3, Math.PI);
        Pen u = p.at(0, low, 0);
        Parts.bunk(w, u.at(-hx + 0.8, 0, deep - 2.6), false);
        w.post(u, Place.Task.SLEEPS, 0, -hx + 0.8, 0.75, deep - 1.6, 0);
        w.post(u, Place.Task.SITS, 0, 0.5, 0, 0.8, 0);
        Parts.bedroll(w, u.at(-0.4, 0, deep - 2.4));
        Parts.chest(w, u.at(-hx + 0.3, 0, 1.2).backed(-1).at(0, 0, 0));
        Parts.stool(w, u.at(0.5, 0, 0.8));
        hung(w, u, 0.2, 4.2, 1.9, 1.5);
    }

    /** How far the arm of the post on the edge reaches out over the hole. */
    private static final double ARM = 1.75;

    /**
     * The bell's line, from its ledge over the gap to a post on the edge of the hole, and from the end of an arm there down to the house, with a handle on it at the
     * height of a hand. Whether nothing is in its way.
     */
    private static boolean overTheEdge(Work w, Pen p, Pen m, double[] to, double hx, double deep, double door, double foot) {
        double[] at = m.world(0, 0, 0);
        double[] front = p.world(0, 0, 0);
        double[] right = p.world(1, 0, 0);
        double[] back = p.world(0, 0, 1);
        double way = Math.atan2(to[2] - at[2], to[0] - at[0]);
        double over = w.in.rim() + 8;
        for (int k = 0; k < 11; k++) {
            Pen o = w.pen(at[0], at[1], at[2], way + (k + 1) / 2 * (k % 2 == 0 ? 0.2 : -0.2));
            for (double r = 4.5; r < 12; r += 0.25) {
                double edge = o.at(0, over, 0).ground(0, -r, 0, 11) + over;
                double floor = o.ground(0, ARM - r, 1, 2.5);
                if (Double.isNaN(edge) || Double.isNaN(floor)) {
                    continue;
                }
                double[] q = o.world(0, 0, ARM - r);
                double x = (q[0] - front[0]) * (right[0] - front[0]) + (q[2] - front[2]) * (right[2] - front[2]);
                double z = (q[0] - front[0]) * (back[0] - front[0]) + (q[2] - front[2]) * (back[2] - front[2]);
                boolean house = Math.abs(x) < hx + 1 && z > -2 && z < deep + 1;
                boolean tank = x > 0 && x < hx + 3.5 && z > -2.5 && z < 1.5;
                boolean steps = Math.abs(x - door) < 1.4 && z <= -1 && z > foot - 3.5;
                double[] head = o.world(0, edge + 3.45, -r - 0.3);
                double[] bell = {to[0], to[1] + 3.35, to[2]};
                if (!house && !tank && !steps && w.on.free(o.world(0, floor + 0.6, ARM - r), o.world(0, edge + 3, ARM - r), 0) && w.on.free(head, bell, 0.02 * Math.hypot(bell[0] - head[0], bell[2] - head[2]))) {
                    pull(w, o.at(0, edge, -r), floor - edge, head, bell);
                    far(w, to, o.world(0, 0, -r));
                    return true;
                }
            }
        }
        return false;
    }

    /** The post, the wheels the line runs over, and its end with the handle, so far down. */
    private static void pull(Work w, Pen p, double down, double[] head, double[] bell) {
        Paint beams = w.stuff.beams();
        p.fill(-0.25, -1, -0.25, 0.25, 3.5, 0.25, beams);
        p.beam(0, 0.1, -1, 0, 2, -0.1, 0.12, beams);
        p.fill(-0.13, 3, 0.25, 0.12, 3.25, ARM + 0.25, beams);
        p.line(0, 2, 0.3, 0, 3, 1.2, 0, beams);
        p.fill(-0.13, 3, -0.75, 0.12, 3.5, -0.25, (x, y, z) -> Math.hypot(y - 3.25, z + 0.5) < 0.3 ? IRON : null);
        p.fill(-0.13, 2.75, ARM - 0.25, 0.12, 3.25, ARM + 0.25, (x, y, z) -> Math.hypot(y - 3, z - ARM) < 0.3 ? IRON : null);
        p.line(0, 3.4, -0.3, 0, 3.4, ARM, 0, THATCH);
        p.line(0, 2.7, ARM, 0, down + 1.5, ARM, 0, THATCH);
        p.fill(-0.25, down + 1.25, ARM - 0.13, 0.25, down + 1.5, ARM + 0.12, beams);
        w.moving(p, Place.Works.PULL, 0, down + 1.37, ARM, 0, 0.3);
        Works.rope(w.pen(0, 0, 0, 0), head, bell, 0.02 * Math.hypot(bell[0] - head[0], bell[2] - head[2]), Paint.of(THATCH));
    }

    /** The other end: a post with an arm, and the bell under that. */
    private static void far(Work w, double[] to, double[] from) {
        Pen p = w.pen(to[0], to[1], to[2], Math.atan2(from[2] - to[2], from[0] - to[0]));
        Paint beams = w.stuff.beams();
        p.mow(-1.5, 0, -1.5, 1.5, 4, 1.5);
        p.fill(-0.25, -1, 0.5, 0.25, 3.75, 1, beams);
        p.fill(-0.25, 3.25, -0.9, 0.25, 3.5, 1, beams);
        p.line(0, 2.2, 0.6, 0, 3.2, -0.5, 0, beams);
        Dice d = w.dice.fork(77);
        for (int k = 0; k < 5; k++) {
            double a = k * 1.3 + d.unit();
            double x = 0.8 * Math.sin(a);
            double z = 0.75 + 0.8 * Math.cos(a);
            double g = p.ground(x, z, 1.5, 2);
            if (!Double.isNaN(g)) {
                Parts.stone(p.at(x, g - 0.05, z).turned(a), d.between(0.5, 0.8), d, w.stuff.stones());
            }
        }
        w.moving(p, Place.Works.BELL, 0, 3.2, -0.3, 0, 0.45);
    }
}
