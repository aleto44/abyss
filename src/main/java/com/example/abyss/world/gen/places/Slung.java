package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.places.Place.Good;
import com.example.abyss.world.gen.places.Place.Role;
import com.example.abyss.world.gen.places.Stuff.Way;
import com.example.abyss.world.gen.roots.RootedForest;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * Shelters that live by rope: the house in the Gardens that is tied down lest it drift off, the camp in the Splinters whose three shelves are tied to each
 * other, and the baskets under a limb of the Upside-Down Forest.
 */
final class Slung {

    private Slung() {
    }

    // ------------------------------------------------------------------ ropes

    /**
     * Boards on two ropes from one spot of the world to another, and a rope to hold on each side. Steep ones are walked like stairs.
     *
     * @param sag how far it hangs through in its middle, in blocks
     */
    static void bridge(Work w, double[] a, double[] b, double wide, double sag, boolean posts) {
        double far = Math.hypot(b[0] - a[0], b[2] - a[2]);
        double rise = b[1] - a[1];
        Pen p = w.pen(a[0], a[1], a[2], Math.atan2(a[2] - b[2], a[0] - b[0]));
        java.util.function.DoubleUnaryOperator high = z -> rise * z / far - sag * 4 * z / far * (1 - z / far);
        Paint boards = w.stuff.sound(Way.Z);
        Paint beams = w.stuff.beams();
        VoxelType rope = THATCH;
        double half = wide / 2;
        for (double z = 0; z < far; z += 0.5) {
            double y = Math.round(high.applyAsDouble(Math.min(far, z + 0.25)) * 4) / 4.0;
            p.fill(-half, y - 0.25, z, half, y, z + 0.5, boards);
        }
        for (int side = -1; side <= 1; side += 2) {
            double x = side * (half + 0.12);
            for (double z = 0; z <= far; z += 0.1) {
                double y = high.applyAsDouble(z);
                p.dot(side * (half - 0.12), y - 0.4, z, rope);
                // The hand rope hangs between its own ties.
                p.dot(x, y + 1.05 - 0.12 * Math.abs(Math.sin(Math.PI * z / 2)), z, rope);
            }
            for (double z = 0; z <= far + 0.01; z += 2) {
                double y = high.applyAsDouble(z);
                p.line(x, y - 0.4, z, x, y + 1.05, z, 0, rope);
            }
            for (int end = 0; end < 2 && posts; end++) {
                double z = end == 0 ? -0.3 : far + 0.3;
                double y = end == 0 ? 0 : rise;
                p.fill(x - 0.17, y - 1.5, z - 0.17, x + 0.17, y + 1.4, z + 0.17, beams);
            }
        }
    }

    /** An iron pin in the ground with a stone or two on it, and the rope that comes down to it from a spot of the frame. */
    private static void tie(Work w, Pen p, double x, double y, double z, double tx, double tz, Dice d) {
        double g = p.ground(tx, tz, 4, 9);
        if (Double.isNaN(g)) {
            return;
        }
        p.through().fill(tx - 0.13, g - 0.6, tz - 0.13, tx + 0.12, g + 0.5, tz + 0.12, w.stuff.iron());
        p.line(x, y, z, tx, g + 0.35, tz, 0, THATCH);
        if (d.chance(0.5)) {
            double a = d.unit() * 6;
            double sx = tx + 0.5 * Math.cos(a);
            double sz = tz + 0.5 * Math.sin(a);
            double sg = p.ground(sx, sz, 2, 3);
            if (!Double.isNaN(sg)) {
                Parts.stone(p.at(sx, sg, sz).turned(d.unit() * 6), d.between(0.3, 0.45), d, w.stuff.stones());
            }
        }
    }

    /** A strip of canvas to lie in, slung from one spot of a frame to another. */
    static void hammock(Work w, Pen p, double x0, double y0, double z0, double x1, double y1, double z1, VoxelType cloth) {
        double far = Math.hypot(x1 - x0, z1 - z0);
        double nx = -(z1 - z0) / far * 0.4;
        double nz = (x1 - x0) / far * 0.4;
        for (double t = 0; t <= 1; t += 0.03) {
            double in = Math.min(t, 1 - t);
            double x = x0 + (x1 - x0) * t;
            double y = y0 + (y1 - y0) * t - 2.6 * t * (1 - t);
            double z = z0 + (z1 - z0) * t;
            if (in < 0.17) {
                p.dot(x, y, z, THATCH);
                continue;
            }
            for (double s = -1; s <= 1; s += 0.25) {
                p.dot(x + nx * s, y + 0.2 * Math.abs(s), z + nz * s, cloth);
            }
        }
    }

    // ------------------------------------------------------------------ the tethered house

    /**
     * A round house of poles and sailcloth, its roof filled like a sail, floating a man's height over the floor of a hole in its island: here nothing weighs
     * enough to stay where it is put, and whatever is up on the grass is seen by all that flies. A net of ropes goes over the roof and down to iron pins all
     * round, and from the hoop at its top more of them go out to the walls.
     */
    static boolean tethered(Work w) {
        Dice d = w.dice.fork(10);
        double r = 4.6;
        Work.Site s = w.level(2 * r + 1, 2 * r + 1, 9, 0.5 * w.spot.room(), 2.5, 0.4);
        if (s == null) {
            s = w.level(2 * r, 2 * r, 8, 0.7 * w.spot.room(), 4, 0.8);
        }
        if (s == null) {
            return false;
        }
        w.on.skin = Skin.vine();
        double up = 1.25;
        Pen p = w.pen(s.x(), s.y() + up, s.z(), s.facing());
        p.mow(-r - 2, -up, -r - 4, r + 2, 9, r + 2);
        int n = 10;
        double turn = 2 * Math.PI / n;
        double high = 2.75;
        Paint beams = w.stuff.beams();
        Paint boards = w.stuff.boards(Way.X, Way.Z, 99);
        // How far out the wall is in a direction: straight from pole to pole, a door's width at the front.
        java.util.function.DoubleUnaryOperator wall = a -> r * Math.cos(turn / 2) / Math.cos(Math.IEEEremainder(a, turn));
        p.fill(-r, -0.5, -r, r, 0, r, (x, y, z) -> {
            double q = Math.hypot(x, z);
            double a = Math.atan2(x, -z);
            if (q > wall.applyAsDouble(a)) {
                return null;
            }
            if (y > -0.25) {
                return boards.at(x, y, z);
            }
            double off = Math.abs(Math.IEEEremainder(a - turn / 2, turn)) * q;
            return q > wall.applyAsDouble(a) - 0.4 || off < 0.2 || q < 0.8 ? beams.at(x, y, z) : null;
        });
        Paint sail = patched(d.fork(1).next());
        p.fill(-r - 0.1, 0, -r - 0.1, r + 0.1, high, r + 0.1, (x, y, z) -> {
            double q = Math.hypot(x, z);
            double a = Math.atan2(x, -z);
            double at = wall.applyAsDouble(a);
            if (q > at || q < at - 0.27) {
                return null;
            }
            int k = Math.floorMod((int) Math.rint(a / turn), n);
            double off = Math.abs(Math.IEEEremainder(a - turn / 2, turn)) * q;
            if (off < 0.18) {
                return beams.at(x, y, z);
            }
            double across = Math.IEEEremainder(a, turn) * q;
            if (k == 0 && Math.abs(across) < 0.85 && y < 2.3) {
                return null;
            }
            // Every third panel is rolled up from the elbow for the light, its roll tied under the eaves.
            if (k % 3 == 1 && y > 1.1) {
                return y > 2.2 ? CANVAS : null;
            }
            return y < 0.25 ? THATCH : sail.at(k * 3 + across, y, 0);
        });
        p.room(-r + 0.5, 0, -r + 0.5, r - 0.5, high + 1.5, r - 0.5);
        // The roof stands off the walls by a hand and pulls at its ropes.
        double eaves = r + 0.8;
        double full = 3.4;
        double base = high + 0.35;
        p.fill(-eaves, base - 0.3, -eaves, eaves, base + full + 0.6, eaves, (x, y, z) -> {
            double q = Math.hypot(x, z);
            double a = Math.atan2(x, -z);
            double t = q / eaves;
            if (t > 1 || t < 0.13) {
                return null;
            }
            double rib = Math.abs(Math.sin((a - turn / 2) * n / 2));
            double top = base + full * Math.pow(1 - t * t, 0.62) + 0.45 * rib * Math.sin(Math.PI * Math.min(1, 1.15 * t));
            double slope = Math.min(3, full * 1.24 * t / Math.pow(Math.max(0.05, 1 - t * t), 0.38) / eaves);
            double thick = 0.16 * Math.sqrt(1 + slope * slope) + 0.1;
            if (y > top || y < top - 2 * thick) {
                return null;
            }
            int k = Math.floorMod((int) Math.rint(a / turn), n);
            return t > 0.95 ? THATCH : sail.at(40 + k * 5 + Math.IEEEremainder(a, turn) * q, t * eaves, 0);
        });
        // Its mast, and a hoop of iron round it where the ropes meet.
        double crown = base + full;
        p.own().fill(-0.2, 0, -0.2, 0.2, crown + 0.3, 0.2, beams);
        p.own().fill(-0.8, crown - 0.3, -0.8, 0.8, crown - 0.05, 0.8, (x, y, z) -> Math.abs(Math.hypot(x, z) - 0.62) < 0.17 ? IRON : null);
        for (int k = 0; k < 7; k++) {
            double a = 0.4 + k * 2 * Math.PI / 7 + d.between(-0.2, 0.2);
            double x = Math.sin(a);
            double z = -Math.cos(a);
            for (double far = eaves; far < 14; far += 0.25) {
                double y = crown + 0.12 * far;
                double[] m = p.world(x * far, y, z * far);
                if (!w.on.open(Canvas.cube(m[0]), Canvas.cube(m[1]), Canvas.cube(m[2]))) {
                    p.through().fill(x * far - 0.13, y - 0.13, z * far - 0.13, x * far + 0.12, y + 0.12, z * far + 0.12, IRON);
                    p.line(0.6 * x, crown - 0.15, 0.6 * z, x * far, y, z * far, 0.08, THATCH);
                    break;
                }
            }
        }
        Pen net = p.own();
        for (int k = 0; k < n; k++) {
            double a = (k + 0.5) * turn;
            double c = Math.sin(a);
            double e = -Math.cos(a);
            double lx = 0;
            double ly = 0;
            double lz = 0;
            for (double t = 0.14; t <= 1.0001; t += 0.043) {
                double x = c * t * eaves;
                double z = e * t * eaves;
                double y = base + full * Math.pow(Math.max(0, 1 - t * t), 0.62) + 0.2;
                if (t > 0.15) {
                    net.line(lx, ly, lz, x, y, z, 0, THATCH);
                }
                lx = x;
                ly = y;
                lz = z;
            }
            double out = eaves + d.between(0.7, 1.4);
            double skew = a + d.between(-0.1, 0.1);
            tie(w, p, lx, ly, lz, out * Math.sin(skew), -out * Math.cos(skew), d);
            if (k % 2 == 1) {
                tie(w, p, c * (r - 0.2), -0.45, e * (r - 0.2), c * (r - 1.6), e * (r - 1.6), d);
            }
        }
        // A plank up to the door, with cleats, that rides on its own two ropes.
        double g = p.ground(0, -r - 3.6, 3, 5);
        double foot = Double.isNaN(g) ? -up : g;
        double[] a = p.world(0, 0, -r * Math.cos(turn / 2) + 0.1);
        double[] b = p.world(0, foot, -r - 3.6);
        bridge(w, a, b, 1.5, 0.05, false);
        inside(w, p, d, r, high);
        w.doorway(p, 0, 0, -r * Math.cos(turn / 2));
        w.door(p, 0, foot, -r - 4.2);
        w.body(p, r, high + full, r);
        w.refuge(p, Good.ROOF, r - 0.5, 0, high + 1);
        return true;
    }

    /** Sailcloth that has been mended with whatever there was: a sheet across and down, in blocks. */
    private static Paint patched(long seed) {
        return (x, y, z) -> {
            int i = (int) Math.floor(x / 1.25);
            int j = (int) Math.floor(y / 1.1 + 0.4 * Dice.speck(seed, i, 7, 0));
            double u = x / 1.25 - i;
            double h = Dice.speck(seed, i, j, 1);
            boolean in = u > 0.1 && u < 0.5 + 0.5 * Dice.speck(seed, i, j, 2);
            return !in || h > 0.24 ? CANVAS : h < 0.06 ? CLOTH : h < 0.15 ? THATCH : PLASTER;
        };
    }

    /** What is in it: everything tied to something. */
    private static void inside(Work w, Pen p, Dice d, double r, double high) {
        double turn = Math.PI / 5;
        VoxelType[] cloth = {CLOTH, CANVAS, THATCH};
        // Whoever lives there has given up on swinging, and sleeps on the floor, strapped to it.
        Parts.bed(w, p.turned(-0.85).at(0, 0, 3.25), 0, WICKER, MOSS, CLOTH);
        Parts.stool(w, p.at(-2, 0, -0.9));
        w.post(p, Place.Task.MENDS, 0, -2, 0, -0.9, Math.PI / 2);
        w.post(p, Place.Task.LOOKS_OUT, 0, 0.1, 0, -3.5, 0);
        w.post(p, Place.Task.STANDS, 0, 0.3, 0, -2, Math.PI);
        w.post(p, Place.Task.STIRS, 0, 2, 0, -0.6, -Math.PI / 2);
        Lodges.kettle(p.at(0.9, 0.75, -0.5)); // the one thing there from home
        for (int k = 1; k < 3; k++) {
            double a0 = (3.5 + 1.0 * k) * turn;
            double a1 = a0 + turn;
            // From pole to pole along the wall, one behind the other.
            double q = r - 0.7;
            hammock(w, p, q * Math.sin(a0), 1.7, -q * Math.cos(a0), q * Math.sin(a1 + 0.1), 1.7, -q * Math.cos(a1 + 0.1), cloth[k]);
        }
        // A round table about the mast, with a rim so that nothing leaves it.
        p.own().fill(-1.4, 0.5, -1.4, 1.4, 1, 1.4, (x, y, z) -> {
            double q = Math.hypot(x, z);
            return q > 1.35 ? null : y < 0.75 ? w.stuff.sound(Way.X).at(x, y, z) : q > 1.1 ? TIMBER : null;
        });
        VoxelType[] set = {TILE, IRON, GLASS, STEM};
        for (int k = 0; k < 6; k++) {
            double a = d.unit() * 6.3;
            p.dot(0.75 * Math.cos(a), 0.85, 0.75 * Math.sin(a), set[k % 4]);
        }
        w.loose(p, Role.LIGHT, 0.75, 0.75, 0.3);
        for (int k = -1; k <= 1; k += 2) {
            Pen c = p.at(k * (r - 0.8), 0, k * 0.4).backed(k).at(0, 0, k < 0 ? -0.75 : -1);
            if (k < 0) {
                Parts.chest(w, c);
            } else {
                Parts.crate(w, c, 1);
            }
            // A strap over it to the floor.
            c.own().fill(-0.12, 0, -0.25, 0.13, 1.25, 1.25, (x, y, z) -> z < 0 || z > 1 || y > 1 ? THATCH : null);
        }
        Parts.sacks(w, p.at(-2.4, 0, -2.6).turned(-0.8), 2);
        for (int k = 0; k < 2; k++) {
            double a = (k == 0 ? 1.5 : 8.5) * turn;
            Lodges.hung(w, p, (r - 1) * Math.sin(a), high + 0.4, -(r - 1) * Math.cos(a), 0.5);
        }
        Lodges.hung(w, p, 0.9, high + 2.6, 0.9, 1.25);
    }

    // ------------------------------------------------------------------ Bracket camp

    /** What Bracket camp is built on: where each of its three parts is, and the ends of the bridges between them, all in the world. */
    record Shelves(double[][] ends) {
    }

    /**
     * Three shelves of fungus with ropes between them, since a shelf gives way all at once and whatever is on it goes too: the beds on one, the stores on
     * the next, and a lookout on the third. All that goes up or down the Hollow comes past here, so young shelves have been grown on end round each of them,
     * higher than the tents, and others in over them: from out there it is a clump of fungus like any other.
     */
    static boolean brackets(Work w) {
        Dice d = w.dice.fork(10);
        double[][] ends = ((Shelves) w.spot.of()).ends();
        double[][] at = new double[ends.length][];
        for (int k = 0; k < ends.length; k += 2) {
            at[k] = lip(w, ends[k], ends[k + 1]);
            at[k + 1] = lip(w, ends[k + 1], ends[k]);
            if (at[k] == null || at[k + 1] == null) {
                return false;
            }
            double far = Math.hypot(at[k][0] - at[k + 1][0], at[k][2] - at[k + 1][2]);
            if (far < 4 || far > 36 || Math.abs(at[k][1] - at[k + 1][1]) > 0.95 * far || !clear(w, at[k], at[k + 1])) {
                return false;
            }
        }
        for (int k = 0; k + 1 < at.length; k += 2) {
            double far = Math.hypot(at[k][0] - at[k + 1][0], at[k][2] - at[k + 1][2]);
            bridge(w, at[k], at[k + 1], 1.5, Math.min(0.09 * far, 1.4), true);
        }
        // Each part stands where its bridge comes in, back from it.
        w.on.skin = Skin.fungus();
        Pen beds = off(w, at[0], at[1], 4.2, 3.2);
        Pen store = off(w, at[1], at[0], at.length > 2 ? 3.4 : 4, 2.4);
        double[] last = at[at.length - 1];
        Pen look = off(w, last, at[at.length - 2], 3, 2);
        if (beds == null || store == null) {
            return false;
        }
        sleep(w, beds, d);
        hedge(w, beds, 5.2, 4.4, d);
        hood(beds, 5.2, 3.3, d);
        stores(w, store, d);
        hedge(w, store, 4.3, 4.7, d);
        hood(store, 4.3, 3.6, d);
        if (at.length == 2) {
            // Only two would do: the lookout is on the far side of the stores.
            look = off(w, store.world(0, 0, 0), at[0], 8, 2);
        }
        if (look != null) {
            lookout(w, look, d);
            hedge(w, look, 3, 1.7, d);
        }
        // The way in is wherever one lands: by the beds.
        w.door(beds, 0, Camps.zero(beds.ground(0, -4)), -4);
        w.body(beds, 3, 3, 3);
        return true;
    }

    /** Where a shelf really ends towards a spot off it, near where its own shape says: the blocks lie a little otherwise. Null if it doesn't. */
    private static double[] lip(Work w, double[] end, double[] to) {
        double far = Math.hypot(to[0] - end[0], to[2] - end[2]);
        double dx = (to[0] - end[0]) / far;
        double dz = (to[2] - end[2]) / far;
        double[] last = null;
        for (double t = -7; t < far * 0.6; t += 0.5) {
            double y = w.on.floor(end[0] + dx * t, end[2] + dz * t, last == null ? end[1] : last[1], last == null ? 4 : 1.2, last == null ? 4 : 1.2);
            if (Double.isNaN(y)) {
                if (last != null) {
                    break;
                }
            } else {
                last = new double[]{end[0] + dx * t, y, end[2] + dz * t};
            }
        }
        // Half a step back, to have something to drive the posts into.
        return last == null ? null : new double[]{last[0] - dx, last[1], last[2] - dz};
    }

    /** Whether somebody could walk straight from one spot to another in the air. */
    private static boolean clear(Work w, double[] a, double[] b) {
        for (double t = 0.12; t < 0.9; t += 0.04) {
            for (double y = 0.1; y < 2.2; y += 0.4) {
                if (!w.on.open(Canvas.cube(a[0] + (b[0] - a[0]) * t), Canvas.cube(a[1] + (b[1] - a[1]) * t + y), Canvas.cube(a[2] + (b[2] - a[2]) * t))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** A frame on the shelf some way on from a bridge's end, its front to the bridge, somewhere level enough; null if there is nowhere. */
    private static Pen off(Work w, double[] end, double[] other, double far, double half) {
        double on = Math.atan2(end[2] - other[2], end[0] - other[0]);
        Pen best = null;
        double least = 2.6;
        for (int k = 0; k < 40; k++) {
            double a = on + (k % 8 - 3.5) * 0.3;
            double r = far + (k / 8) * 1.2;
            double x = end[0] + r * Math.cos(a);
            double z = end[2] + r * Math.sin(a);
            double y = w.on.floor(x, z, end[1] + 0.5, 4, 5);
            if (Double.isNaN(y)) {
                continue;
            }
            Pen p = w.pen(x, y, z, Math.atan2(end[2] - z, end[0] - x));
            double lo = 0;
            double hi = 0;
            for (int i = 0; i < 9; i++) {
                double g = p.ground((i % 3 - 1) * half, (i / 3 - 1) * half, 2.5, 2.5);
                lo = Math.min(lo, Double.isNaN(g) ? -9 : g);
                hi = Math.max(hi, Double.isNaN(g) ? 9 : g);
            }
            double rough = hi - lo + 0.12 * (k / 8) + 0.05 * Math.abs(k % 8 - 3.5);
            if (rough < least && w.on.over(x, y + 0.5, z, 3.5) >= 3.5) {
                least = rough;
                best = p.at(0, (lo + hi) / 2, 0);
            }
        }
        return best;
    }

    /**
     * Young shelves grown on end in a bow round a frame's middle, one overlapping the next, on whatever side of it the middle of the shaft is.
     *
     * @param r    how far off they stand
     * @param high about how high they are
     */
    private static void hedge(Work w, Pen p, double r, double high, Dice d) {
        double[] o = p.world(0, 0, 0);
        double middle = middle(p);
        double step = 2.3 / r;
        int many = (int) Math.round(2.3 / step);
        for (int k = -many; k <= many; k++) {
            double a = Math.IEEEremainder(middle + (k + d.between(-0.15, 0.15)) * step, 2 * Math.PI);
            double wide = d.between(1.7, 2.2);
            if (Math.abs(a) < 1.1 / r) {
                continue; // where one comes in
            }
            // None hangs over that from beside it.
            a = Math.copySign(Math.max(Math.abs(a), (wide + 1.1) / r), a);
            double far = r + (k % 2 == 0 ? 0.35 : -0.25);
            double g = p.ground(far * Math.sin(a), -far * Math.cos(a), 2.5, 3);
            for (double in = far - 0.5; Double.isNaN(g) && in > 0.68 * r; in -= 0.5) {
                // The shelf ends before that: they stand along its rim.
                far = in;
                g = p.ground(far * Math.sin(a), -far * Math.cos(a), 2.5, 3);
            }
            if (Double.isNaN(g)) {
                continue;
            }
            double top = high * d.between(0.95, 1.25) - g;
            Pen q = p.at(far * Math.sin(a), g, -far * Math.cos(a)).turned(a);
            double[] from = q.world(0, 0, 0);
            double[] in = q.world(0, 0, 1);
            double out = Math.signum((in[0] - from[0]) * (from[0] - o[0]) + (in[2] - from[2]) * (from[2] - o[2]));
            q.fill(-wide, -0.6, -0.8, wide, top, 0.8, (b, y, c) -> {
                double t = Math.max(0, y) / top;
                // A fan: narrow where it grows from, round at its top, curling out over that.
                double half = wide * (0.4 + 0.6 * Math.min(1, 2 * t)) * Math.sqrt(Math.max(0, 1 - Math.pow(Math.max(0, 2 * t - 1), 2)));
                double at = c * out + 0.2 - 0.55 * t * t + 0.12 * b * b / wide;
                double zone = t + 0.1 * q.patch(b, y, 0, 0.8);
                return Math.abs(b) > half || Math.abs(at) > 0.36 - 0.1 * t ? null : at < 0 ? STEM : zone < 0.36 ? OCHRE : zone < 0.55 ? ROTWOOD : FUNGUS;
            });
        }
    }

    /** Shelves let grow in from the hedge over all that, one above and beside another as they do: a roof on the side that the middle of the shaft is on. */
    private static void hood(Pen p, double r, double high, Dice d) {
        double middle = middle(p);
        for (int k = 0; k < 6; k++) {
            double a = middle + (k * 0.62 - 1.55) + d.between(-0.16, 0.16);
            if (Math.abs(Math.IEEEremainder(a, 2 * Math.PI)) < 2 / r) {
                continue; // where one comes in
            }
            double sin = Math.sin(a);
            double cos = -Math.cos(a);
            double out = r + d.between(-0.1, 0.4);
            double g = p.ground(out * sin, out * cos, 2.5, 3);
            if (Double.isNaN(g)) {
                continue;
            }
            double foot = high * d.between(0.86, 0.98) + (k % 2) * 0.75;
            double far = r * d.between(1.35, 1.75);
            double wide = d.between(2.5, 3.4);
            double tilt = d.between(0.05, 0.16);
            double grain = 9 * k;
            // The old stock that it grows from, thick at its foot and leaning in.
            p.beam(out * sin, g - 0.6, out * cos, 0.75, (out - 0.5) * sin, foot + 0.4, (out - 0.5) * cos, 0.5, Paint.of(OCHRE));
            double reach = far + wide + 1;
            p.fill(-reach, foot - 1, -reach, reach, foot + 2, reach, (x, y, z) -> {
                double in = out - (x * sin + z * cos);
                double side = x * cos - z * sin;
                double t = in / far;
                double w = wide * (1 + 0.35 * p.patch(x, grain, z, 1.4) - 0.17);
                double edge = t < 0.45 ? Math.abs(side) / (w * (0.45 + 1.22 * Math.max(0, t))) : Math.hypot((t - 0.45) / 0.55, side / w);
                double top = foot + 0.6 + tilt * in - 0.35 * t * t - 0.04 * side * side;
                double zone = Math.max(t, edge) + 0.16 * p.patch(x, 20 + grain, z, 0.9);
                return t < -0.06 || edge > 1 || y > top || y < top - 0.7 + 0.4 * edge ? null : y < top - 0.42 + 0.24 * edge ? STEM : zone < 0.5 ? OCHRE : zone < 0.72 ? ROTWOOD : FUNGUS;
            });
        }
    }

    /** Which way of a frame the middle of the shaft is, as an angle from its front to its right. */
    private static double middle(Pen p) {
        double[] o = p.world(0, 0, 0);
        double[] x = p.world(1, 0, 0);
        double[] z = p.world(0, 0, 1);
        return Math.atan2(-o[0] * (x[0] - o[0]) - o[2] * (x[2] - o[2]), o[0] * (z[0] - o[0]) + o[2] * (z[2] - o[2]));
    }

    /** Two tents, back to back against the wind that comes up the Hollow, on a floor of poles; a fire on a slab. */
    private static void sleep(Work w, Pen p, Dice d) {
        p.mow(-4, -0.5, -4, 4, 4, 5);
        for (int k = -1; k <= 1; k += 2) {
            Pen t = p.at(k * 1.75, 0, 0.6).turned(-k * 0.16).grained(k);
            double g = Camps.zero(t.ground(0, 1.2));
            t.fill(-1.5, g - 1, -0.2, 1.5, g + 0.25, 3, w.stuff.sound(Way.Z));
            Camps.tent(w, t.at(0, g + 0.25, 0), 2.75, 3, 2.25, 0, k < 0 ? 0 : 1);
            for (int j = 0; j < (k < 0 ? 2 : 1); j++) {
                Pen b = t.at(k < 0 ? j * 1.1 - 0.55 : 0, g + 0.25, 1.7);
                b.fill(-0.45, 0, -1, 0.45, 0.25, 1, (x, y, z) -> z > 0.5 ? STEM : b.patch(x, 0, z, 0.5) < 0.3 ? OCHRE : CLOTH);
                w.post(b, Place.Task.SLEEPS, k < 0 ? j : 2, 0, 0.25, 0, 0);
            }
        }
        double g = Camps.zero(p.ground(0, -1.7));
        p.fill(-0.9, g - 0.5, -2.6, 0.9, g + 0.1, -0.8, w.stuff.stones());
        Parts.hearth(w, p.at(0, g + 0.1, -1.7), 0.7);
        // Young caps, cut level, to sit on.
        for (int k = 0; k < 3; k++) {
            double x = k == 0 ? -1.5 : k == 1 ? 1.5 : 0;
            double z = k == 2 ? -3.1 : -1.5;
            double y = p.ground(x, z);
            if (!Double.isNaN(y)) {
                p.at(x, y, z).fill(-0.4, -0.25, -0.4, 0.4, 0.5, 0.4, (a, b, c) -> Math.hypot(a, c) < (b > 0.25 ? 0.4 : 0.2) ? b > 0.25 ? CAP : STEM : null);
                w.post(p, k == 0 ? Place.Task.SITS : k == 1 ? Place.Task.MENDS : Place.Task.SITS, k == 0 ? 1 : k == 1 ? 2 : -1, x, y, z, k == 0 ? Math.PI / 2 : k == 1 ? -Math.PI / 2 : Math.PI);
            }
        }
        w.post(p, Place.Task.STIRS, 1, 0, Camps.zero(p.ground(0, -0.4)), -0.4, 0);
        w.post(p, Place.Task.STANDS, 0, -1.4, Camps.zero(p.ground(-1.4, -2.9)), -2.9, 0);
        double c = p.ground(2.9, -1.4);
        if (!Double.isNaN(c)) {
            Parts.chest(w, p.at(2.9, c, -1.8).turned(0.4));
        }
        post(w, p, -2.6, -2.2, d);
        w.refuge(p, Good.ROOF, -3, 0, 0.6, 3, 2, 3.6);
    }

    /** Stores under a sheet on poles: what they can least afford to lose, so a shelf to itself. */
    private static void stores(Work w, Pen p, Dice d) {
        p.mow(-3.5, -0.5, -3, 3.5, 4, 4);
        Paint beams = w.stuff.beams();
        double g = Camps.zero(p.ground(0, 0.6));
        p.fill(-2, g - 1, -0.6, 2, g + 0.25, 1.8, w.stuff.sound(Way.Z));
        double y = g + 0.25;
        for (int k = 0; k < 4; k++) {
            double x = (k & 1) == 0 ? -2.1 : 2.1;
            double z = k < 2 ? -0.8 : 2;
            Parts.post(w, p, x, z, y + (k < 2 ? 2.75 : 2), 9, 0.3);
        }
        p.sheet(new double[]{-2.6, y + 2.85, -1.3}, new double[]{2.6, y + 2.85, -1.3}, new double[]{2.6, y + 2, 2.4}, new double[]{-2.6, y + 2, 2.4}, 0.25, w.stuff.canvas());
        Parts.shelves(w, p.at(0, y, 1.3), 2.5, 2);
        Parts.crate(w, p.at(-1.4, y, 0.2).turned(0.15), 1);
        Parts.barrel(w, p.at(1.45, y, 0.1));
        Parts.coil(w, p.at(0.2, y, -0.1));
        p.line(-2.1, y + 2.6, -0.8, 2.1, y + 2.6, -0.8, 0, beams);
        Lodges.hung(w, p, -1.2, y + 2.5, -0.8, 0);
        w.post(p, Place.Task.STANDS, 0, 0.3, Camps.zero(p.ground(0.3, -1.6)), -1.6, 0);
        w.post(p, Place.Task.SCRAPES, 1, -0.4, y, 0.65, Math.PI);
        w.refuge(p, Good.ROOF, -2, y, -0.6, 2, y + 2, 1.8);
    }

    /** A floor with a rail, right out at the lip, with a stool to sit on. */
    private static void lookout(Work w, Pen p, Dice d) {
        p.mow(-2.5, -0.5, -2.5, 2.5, 5, 3);
        double g = Camps.zero(p.ground(0, 0));
        double y = g + 0.5;
        p.fill(-1.75, g - 1.5, -1.5, 1.75, y, 1.75, (x, py, z) -> py > y - 0.25 || Math.abs(Math.abs(x) - 1.5) < 0.2 && Math.abs(Math.abs(z - 0.12) - 1.4) < 0.25 ? w.stuff.sound(Way.X).at(x, py, z) : null);
        Pen q = p.at(0, y, 0);
        Lodges.rail(w, q, -1.6, 1.6, 1.6, 1.6, 9, 9);
        Lodges.rail(w, q, -1.6, -1.35, -1.6, 1.4, 9, 9);
        Lodges.rail(w, q, 1.6, -1.35, 1.6, 1.4, 9, 9);
        Parts.stool(w, q.at(0.4, 0, 0.4));
        w.loose(q, Role.TOOL, 0.9, 0, 0.9);
        w.post(q, Place.Task.SITS, 0, 0.4, 0, 0.4, Math.PI);
        w.post(q, Place.Task.LOOKS_OUT, 2, -0.7, 0, 0.9, Math.PI);
    }

    /** A lamp on a post, wherever there is ground for it. */
    static void post(Work w, Pen p, double x, double z, Dice d) {
        double g = p.ground(x, z, 2, 4);
        if (Double.isNaN(g)) {
            return;
        }
        Paint beams = w.stuff.beams();
        Pen q = p.at(x, g, z);
        q.fill(-0.13, -1, -0.13, 0.12, 2.75, 0.12, beams);
        double side = d.sign();
        q.fill(side < 0 ? -0.75 : 0, 2.5, -0.13, side < 0 ? 0 : 0.75, 2.75, 0.12, beams);
        Lodges.hung(w, q, side * 0.6, 2.5, 0, 0);
    }

    // ------------------------------------------------------------------ the Hangers

    /**
     * Three baskets under a limb, woven like the companies' were, with a gangway slung under them: the way in is up through the floor, and that is where the
     * windows are, for the light comes from below. Steps on ropes go down to it from the top of the limb.
     */
    static boolean hangers(Work w) {
        Dice d = w.dice.fork(10);
        Crown crown = (Crown) w.spot.of();
        RootedForest.Span span = crown.limb();
        double along = Math.atan2(span.z1() - span.z0(), span.x1() - span.x0());
        double thick = span.radius();
        Pen o = w.pen(w.spot.x(), w.spot.y(), w.spot.z(), along + Math.PI / 2);
        double[] under = new double[3];
        for (int k = 0; k < 3; k++) {
            under[k] = under(w, o, (k - 1) * 9, thick);
            if (Double.isNaN(under[k])) {
                return false;
            }
        }
        double r = 3;
        double high = 3;
        // All at one height, under the lowest of the wood.
        double floor = Math.min(under[0], Math.min(under[1], under[2])) - 2.6 - high;
        double way = floor + GANGWAY;
        // In the thick of its crown: leaves close them in on all sides, and there is no wood where they are to hang.
        int leaves = 0;
        int all = 0;
        for (double x = -19; x <= 19; x += 3.8) {
            for (double z = -11; z <= thick + 10; z += 3) {
                for (double y = way - 5; y < floor + high; y += 2) {
                    boolean in = Math.abs(x) < 15 && z > -6 && z < thick + 4 && y > way - 1;
                    double[] m = o.world(x, y, z);
                    int cx = Canvas.cube(m[0]);
                    int cy = Canvas.cube(m[1]);
                    int cz = Canvas.cube(m[2]);
                    if (in) {
                        if (!w.on.open(cx, cy, cz)) {
                            return false;
                        }
                    } else {
                        all++;
                        leaves += w.on.was(cx, cy, cz) != 0 ? 1 : 0;
                    }
                }
            }
        }
        if (leaves < crown.leaves() * all) {
            return false;
        }
        Pen p = o.at(0, floor, 0);
        w.on.skin = Skin.grown();
        // The room they have made themselves in there, and under each basket a hole down through the leaves: that is where the light is.
        double middle = (thick - 1) / 2;
        p.mow(-16, GANGWAY - 2, -7, 16, high + 4, thick + 6, (x, y, z) -> {
            double q = Math.hypot(Math.max(0, Math.abs(x) - 9) / 5.6, (z - middle) / (middle + 5.4));
            double up = Math.max(0, Math.abs(y) - 2.6) / 3;
            return q * q + up * up < 0.8 + 0.4 * p.patch(x, y, z, 1.6);
        });
        for (int k = -1; k <= 1; k++) {
            double x0 = 9 * k;
            p.mow(x0 - 3, GANGWAY - 24, -3, x0 + 3, GANGWAY, 3, (x, y, z) -> Math.hypot(x - x0, z) < 1.5 + 0.02 * (GANGWAY - y) + 0.8 * p.patch(x, y, z, 1.4));
        }
        for (int k = 0; k < 3; k++) {
            // Its steps come down across the way it hangs, onto the gangway.
            Pen b = p.at((k - 1) * 9, 0, 0).turned(Math.PI / 2).grained(k);
            pod(w, b, r, high, under[k] - floor, d.fork(k), k);
        }
        // The gangway, along the front of them, on ropes that go up past the baskets.
        double low = GANGWAY;
        double end = 13;
        double z = ALONG;
        Paint boards = w.stuff.sound(Way.X);
        Paint beams = w.stuff.beams();
        p.fill(-end, low - 0.25, z - 0.75, end, low, z + 0.75, boards);
        for (int side = -1; side <= 1; side += 2) {
            p.fill(-end, low - 0.5, z + side * 0.75 - 0.13, end, low - 0.25, z + side * 0.75 + 0.12, beams);
        }
        for (double x = -end + 0.2; x <= end; x += 2.6) {
            double u = under(w, o, x, thick);
            double to = Double.isNaN(u) ? high + 3 : u - floor + 0.6;
            boolean basket = Math.abs(Math.IEEEremainder(x, 9)) < r + 0.4;
            p.line(x, low - 0.4, z - 0.87, x, high + 0.7, z - 0.95, 0, THATCH);
            p.line(x, high + 0.7, z - 0.95, x, to, -0.6, 0, THATCH);
            p.line(x, low - 0.4, z + 0.87, x, basket ? low + 1.05 : to, basket ? z + 0.87 : -0.3, 0, THATCH);
        }
        p.line(-end, low + 1, z - 0.87, end, low + 1, z - 0.87, 0, THATCH);
        // On this side one goes in, up the steps of each.
        for (int k = 0; k < 4; k++) {
            p.line(k == 0 ? -end : 9 * k - 17.2, low + 1, z + 0.87, k == 3 ? end - 1.8 : 9 * k - 9.8, low + 1, z + 0.87, 0, THATCH);
        }
        steps(w, o, p, d, thick, low, end, floor);
        for (int k : new int[]{0, -1, 1}) {
            w.refuge(p.at(9 * k, 0, 0), Good.ROOF, r, 0, high);
        }
        w.body(p, 12, 3, 3);
        return true;
    }

    /** A limb for the Hangers, and how much of what is round them there has to be leaves. */
    record Crown(RootedForest.Span limb, double leaves) {
    }

    /** How far under the baskets' floors one walks, upright, and the line of that in the frame, a little out in front of them. */
    private static final double GANGWAY = -3;
    private static final double ALONG = -2.65;

    /** How high the underside of the limb is over a spot of its line, in the frame; NaN if there is no wood there. */
    private static double under(Work w, Pen o, double x, double thick) {
        for (double y = -6; y < 6; y += 0.25) {
            double[] m = o.world(x, y, 0);
            int cx = Canvas.cube(m[0]);
            int cy = Canvas.cube(m[1]);
            int cz = Canvas.cube(m[2]);
            if (!w.on.open(cx, cy, cz) && !w.on.open(cx, cy + 3, cz)) {
                return y;
            }
        }
        return Double.NaN;
    }

    /** One basket: woven sides, a lid of thatch, a hatch in the floor with steps down to the gangway, and panes in the floor round it. */
    private static void pod(Work w, Pen p, double r, double high, double up, Dice d, int which) {
        Paint cane = (x, y, z) -> {
            double a = Math.atan2(x, z) * r;
            int row = (int) Math.floor(y * 4);
            boolean in = ((int) Math.floor(a / 0.5) + row & 1) == 0;
            double q = Math.hypot(x, z);
            // Rounder in the middle than at its floor and lid.
            double at = r - 0.45 * Math.pow((y - high / 2) / (high / 2), 2);
            if (q < at - (in ? 0.35 : 0.1) || q > at + (in ? 0 : 0.2)) {
                return null;
            }
            boolean pane = Math.abs(Math.IEEEremainder(Math.atan2(x, z) + 0.4, Math.PI / 2)) * r < 0.5 && y > 1.2 && y < 1.9;
            return pane ? null : row % 5 == 4 ? TIMBER : THATCH;
        };
        p.fill(-r - 0.3, 0, -r - 0.3, r + 0.3, high, r + 0.3, cane);
        Paint boards = w.stuff.boards(Way.Z, Way.X, 99);
        p.fill(-r, -0.25, -r, r, 0, r, (x, y, z) -> {
            double q = Math.hypot(x, z);
            if (q > r - 0.4) {
                return q < r ? TIMBER : null;
            }
            if (x > -2.6 && x < 0.95 && Math.abs(z) < 0.7) {
                return null;
            }
            // Panes let into the floor, four to each side of the hatch.
            boolean glass = Math.abs(Math.abs(z) - 1.6) < 0.38 && (Math.abs(Math.abs(x) - 0.55) < 0.38) || Math.abs(z) < 0.38 && Math.abs(x - 1.7) < 0.38;
            return glass ? GLASS : boards.at(x, y, z);
        });
        for (int k = 0; k < 6; k++) {
            double top = -0.5 * k - 0.5;
            if (top < GANGWAY + 0.1) {
                break;
            }
            double x = 0.9 - 0.55 * k;
            p.fill(x - 0.6, top - 0.25, -0.55, x, top, 0.55, w.stuff.sound(Way.X));
        }
        for (int side = -1; side <= 1; side += 2) {
            p.line(0.9, -0.4, side * 0.65, -1.85, GANGWAY - 0.1, side * 0.65, 0, TIMBER);
        }
        // The hatch, propped open.
        p.at(-2.45, 0, 0).leaning(-0.12, 0).fill(-0.25, 0, -0.7, 0, 1.4, 0.7, w.stuff.sound(Way.Z));
        Paint thatch = w.stuff.roofing(THATCH);
        p.fill(-r - 0.5, high - 0.2, -r - 0.5, r + 0.5, high + 1.4, r + 0.5, (x, y, z) -> {
            double q = Math.hypot(x, z) / (r + 0.45);
            double at = high + 1.25 * (1 - q * q);
            return q < 1 && y < at && y > at - 0.5 ? thatch.at(x, z, 3) : null;
        });
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4 + 0.39;
            double x = r * 0.93 * Math.sin(a);
            double z = r * 0.93 * Math.cos(a);
            p.line(x, 0, z, x * 0.4, up + 0.6, z * 0.55, 0, THATCH);
        }
        p.room(-r, 0, -r, r, high, r);
        // A lamp under each, for whoever looks up from below.
        Lodges.hung(w, p, 1.6, -0.25, -1.2, 0.25);
        switch (which) {
            case 0 -> {
                hammock(w, p, 0.9, 1.7, 2.3, 2.45, 1.7, -0.2, CANVAS);
                hammock(w, p, -2.2, 1.8, 1.4, 0.3, 1.8, 2.5, CLOTH);
                Parts.bed(w, p.at(-0.2, 0, -1.65), 0, WICKER, MOSS, LEAVES);
                w.post(p, Place.Task.STANDS, 0, 1.6, 0, 0.2, 0);
                Parts.chest(w, p.at(2, 0, -1.2).turned(-1.1).at(0, 0, -0.55));
            }
            case 1 -> {
                Parts.table(w, p.at(1.7, 0, -0.6).turned(Math.PI / 2).at(-0.6, 0, -0.5), 1.4, 1);
                Parts.stool(w, p.at(1.4, 0, 1.4));
                Parts.stool(w, p.at(1.2, 0, -1.7));
                Parts.shelves(w, p.at(-0.9, 0, 1.9), 1.75, 2);
                Parts.sacks(w, p.at(-0.9, 0, -2.3).turned(Math.PI).at(0, 0, -0.9), 2);
                w.loose(p, Role.LIGHT, 1.9, 0.75, 0.1);
                w.post(p, Place.Task.MENDS, 0, 1.4, 0, 1.4, 0);
                w.post(p, Place.Task.SITS, -1, 1.2, 0, -1.7, Math.PI);
                w.post(p, Place.Task.SCRAPES, 0, -0.9, 0, 1.3, Math.PI);
                w.post(p, Place.Task.STANDS, 0, 0.6, 0, 1.2, 0);
            }
            default -> {
                Parts.crate(w, p.at(1.9, 0, 0.3).turned(-1.2).at(0, 0, -0.5), 1);
                Parts.barrel(w, p.at(0.2, 0, 1.5));
                Parts.coil(w, p.at(0.5, 0, -1.8));
                Parts.bench(w, p.at(-1, 0, -2.2), 1.5);
                w.loose(p, Role.TOOL, 1.5, 0, -1.3);
                w.post(p, Place.Task.SITS, 0, -1, 0, -2.2, Math.PI);
            }
        }
        Lodges.hung(w, p, 0.9, high + 0.6, 0.6, 0.4);
    }

    /** From the top of the limb down its side and under it: steps on ropes, a landing, and so to the end of the gangway. */
    private static void steps(Work w, Pen o, Pen p, Dice d, double thick, double low, double end, double floor) {
        // Where one can still stand on the limb's shoulder.
        double from = -11;
        double shoulder = 0.45 * thick;
        double top = Double.NaN;
        for (double y = 2.6 * thick + 4; y > 0; y -= 0.25) {
            double[] m = o.world(from, y, shoulder);
            if (!w.on.open(Canvas.cube(m[0]), Canvas.cube(m[1]), Canvas.cube(m[2]))) {
                top = y + 0.25;
                break;
            }
        }
        double side = thick + 1.6;
        if (Double.isNaN(top)) {
            top = thick * 1.8;
        }
        double head = top - floor;
        Paint boards = w.stuff.sound(Way.X);
        Paint beams = w.stuff.beams();
        // Out from the shoulder over the side.
        p.mow(from - 1.2, head - 0.5, shoulder - 1, from + 1.2, head + 2.5, side + 1);
        p.own().fill(from - 0.9, head - 0.25, shoulder - 0.5, from + 0.9, head, side + 0.8, boards);
        for (int k = -1; k <= 1; k += 2) {
            p.own().fill(from + k * 0.8 - 0.13, head - 0.6, shoulder - 1.5, from + k * 0.8 + 0.12, head - 0.25, side + 0.8, beams);
        }
        Lodges.rail(w, p.at(0, head, 0), from - 0.8, shoulder + 0.4, from - 0.8, side + 0.7, 9, 9);
        Lodges.rail(w, p.at(0, head, 0), from - 0.8, side + 0.7, from + 0.8, side + 0.7, 9, 9);
        double[] a = p.world(from + 0.9, head, side);
        double[] b = p.world(end - 0.9, low, side);
        p.mow(from, low, side - 1, end, head + 2, side + 1);
        bridge(w, a, b, 1.5, 0.3, false);
        // What it hangs by: ropes round the limb.
        for (double t = 0.12; t < 0.99; t += 0.145) {
            double x = from + 0.9 + (end - from - 1.8) * t;
            double y = head + (low - head) * t;
            double u = under(w, o, x, thick);
            double hold = (Double.isNaN(u) ? 0 : u) + thick * 0.75 - floor;
            for (int k = -1; k <= 1; k += 2) {
                if (y < hold + thick * 0.6) {
                    p.line(x, y - 0.3, side + k * 0.87, x, Math.max(y, hold), thick * 0.9, 0, THATCH);
                }
            }
        }
        // The landing at the foot, round to the gangway's end.
        p.fill(end - 1.8, low - 0.25, ALONG - 0.75, end, low, side + 0.9, boards);
        for (int k = 0; k < 2; k++) {
            double x = k == 0 ? end - 1.7 : end - 0.1;
            p.fill(x - 0.13, low - 0.5, ALONG - 0.75, x + 0.12, low - 0.25, side + 0.9, beams);
        }
        Lodges.rail(w, p.at(0, low, 0), end - 0.12, ALONG - 0.7, end - 0.12, side + 0.8, 9, 9);
        for (int k = 0; k < 2; k++) {
            double u = under(w, o, end - 0.2, thick);
            p.line(end - 0.12, low, k == 0 ? 0.4 : side + 0.8, end - 0.4, (Double.isNaN(u) ? high(p) : u - floor) + 0.8, k == 0 ? 0.3 : thick * 0.8, 0, THATCH);
        }
        Pen q = p.at(from + 0.75, head, side + 0.65);
        q.fill(-0.13, 0, -0.13, 0.12, 2.5, 0.12, beams);
        q.fill(-0.75, 2.25, -0.13, 0.12, 2.5, 0.12, beams);
        Lodges.hung(w, q, -0.6, 2.25, 0, 0);
        w.door(p.at(from, head, shoulder - 0.5).turned(0), 0, 0, 0);
    }

    private static double high(Pen p) {
        return 6;
    }
}
