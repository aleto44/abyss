package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.places.Place.Good;
import com.example.abyss.world.gen.places.Place.Role;
import com.example.abyss.world.gen.places.Stuff.Way;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * The two shelters furthest down, which have to keep out what would kill whoever sleeps in them: the Waiting Bell the eruption, the Last House the heat. Both
 * are built round water. In the bell one sees where it ends, so there whatever holds it in or out is made of whole blocks ({@link Pen#blocks}).
 */
final class Deeps {

    private Deeps() {
    }

    // ------------------------------------------------------------------ the Waiting Bell

    /** Widest the pool is from its middle, the bell inside it, and how far under the pool's level the bell's mouth is. */
    private static final double POOL = 5.25;
    private static final double IRONWORK = 3.1;
    private static final int MOUTH = 2;
    private static final int DEPTH = 5;
    /** The chamber round it, from the pool's middle: to each side, to its back, to its front where one comes in, and up. */
    private static final double ASIDE = 7.25;
    private static final double BEHIND = 6.75;
    private static final double BEFORE = 9.5;
    private static final double VAULT = 10;
    /** Where the beam is that the bell hangs from, over the pool. */
    private static final double BEAM = 8.6;

    /**
     * An iron bell let down on a chain into a pool, in a chamber behind the wall over one of the Drain's winding ledges. One goes in by a hole and round a
     * corner, for all of the shaft looks at that wall. The boiling column that comes up the shaft gets in there too, but not into the bell: its mouth is under
     * water, and its air can't get out. One dives under its rim and climbs up inside, onto a bench, to wait.
     */
    static boolean waitingBell(Work w) {
        Pen in = Cells.behind(w, w.dice.fork(10), 5, true, room -> massive(w, room.at(0, 0, BEFORE)));
        if (in == null) {
            return false;
        }
        Pen p = in.at(0, 0, BEFORE);
        chamber(p);
        pool(w, p);
        bell(w, p);
        tackle(w, p);
        landing(w, p);
        Cells.outside(w);
        w.body(p, POOL + 1, 3, POOL);
        return true;
    }

    /** Whether there is nothing but rock where the chamber is to be, and round it. */
    private static boolean massive(Work w, Pen p) {
        int n = 0;
        int rock = 0;
        for (double y = -DEPTH - 2; y < VAULT + 1.5; y += 1.5) {
            for (double x = -ASIDE - 1; x < ASIDE + 1.5; x += 1.5) {
                for (double z = 1 - BEFORE; z < BEHIND + 1.5; z += 1.5) {
                    double[] m = p.world(x, y, z);
                    n++;
                    rock += w.on.bare(Canvas.cube(m[0]), Canvas.cube(m[1]), Canvas.cube(m[2])) ? 1 : 0;
                }
            }
        }
        return rock == n;
    }

    /** Dug with picks, as high as the bell and what it hangs from, its roof arched so that it stays up. */
    private static void chamber(Pen p) {
        double mid = (BEHIND - BEFORE) / 2;
        double half = (BEHIND + BEFORE) / 2;
        p.through().fill(-ASIDE, 0, -BEFORE, ASIDE, VAULT, BEHIND, (x, y, z) -> {
            double rough = p.patch(x, y, z, 1.8) + 0.3 * p.patch(x, y + 40, z, 0.7);
            double r = Math.hypot(x / ASIDE, (z - mid) / half);
            double roof = 4 + (VAULT - 4) * Math.sqrt(Math.max(0, 1 - r * r));
            return r > 1 - 0.075 * rough || y > roof - 0.8 * rough ? null : AIR;
        });
        p.through().fill(-0.95, 0, -BEFORE - 0.6, 0.95, 2.4, 2 - BEFORE, AIR);
    }

    /** The pool: fed by what comes through the roof, and a step along its front to climb out by. */
    private static void pool(Work w, Pen p) {
        p.blocks(-POOL, -DEPTH, -POOL, POOL, 0, POOL, (x, y, z) -> {
            double r = Math.hypot(x, z);
            return r < POOL && (y > -1 || z > -1.5 || r < POOL - 1.3) ? WATER : null;
        });
        p.blocks(-3.1, 0, 3.6, -2.1, VAULT, 4.6, (x, y, z) -> Lodges.solid(w, p, x, y, z) ? null : FALLING_WATER);
        // Flat stones along its front, where everybody gets wet feet.
        Paint cap = w.stuff.stones();
        p.fill(-3.5, -0.25, -POOL - 1.4, 3.5, 0, -2, (x, y, z) -> {
            double r = Math.hypot(x, z);
            return r > POOL + 0.75 && r < POOL + 1.3 && Lodges.solid(w, p, x, y, z) ? cap.at(x, y, z) : null;
        });
    }

    /** The bell itself: whole blocks of iron as far as it is in the water, a dome over that, round windows, and a bench inside. */
    private static void bell(Work w, Pen p) {
        double in = 2.2;
        p.blocks(-IRONWORK - 1, -MOUTH, -IRONWORK - 1, IRONWORK + 1, 0, IRONWORK + 1, (x, y, z) -> {
            double r = Math.hypot(x, z);
            return r > IRONWORK ? null : r > in ? IRON : y < 1 - MOUTH ? WATER : AIR;
        });
        // A sill level with the water, and a board hung a step under it for the feet: nobody gets out of deep water by swimming. The sill last: were the
        // straps let into it, it would be of small cubes there, and the water would sag towards it as towards a gap.
        p.own().fill(-1.3, -MOUTH - 0.25, -0.5, 1.3, -MOUTH, 0.7, w.stuff.sound(Way.X));
        for (int side = -1; side <= 1; side += 2) {
            p.own().line(side * 1.3, -MOUTH - 0.1, -0.4, side * 1.3, 0.9 - MOUTH, 0.6, 0, IRON);
        }
        p.blocks(-1.7, -MOUTH, 0.5, 1.7, 1 - MOUTH, in, (x, y, z) -> Math.hypot(x, z) < in ? PLANK : null);
        double high = 1.75;
        double round = 2.9;
        Paint iron = w.stuff.iron();
        // The straps and hoops that hold its plates together have rusted in the spray.
        Paint rust = (x, y, z) -> p.patch(x, y, z, 0.9) < 0.62 ? OCHRE : IRON;
        p.own().fill(-round - 0.3, 0, -round - 0.3, round + 0.3, high + round + 0.75, round + 0.3, (x, y, z) -> {
            double r = Math.hypot(x, z);
            double up = Math.max(0, y - high);
            double at = Math.hypot(r, up);
            if (at < round - 0.4) {
                return AIR;
            }
            // Hoops round it, and straps up over it to the eye at the top.
            boolean hoop = y < 0.25 || Math.abs(y - high) < 0.13;
            double a = Math.atan2(x, z);
            boolean strap = Math.abs(Math.IEEEremainder(a, Math.PI / 4)) * r < 0.2;
            if (at >= round + (hoop || strap ? 0.25 : 0)) {
                return r < 0.35 && y > high + round - 0.2 ? IRON : null;
            }
            double port = Math.hypot(Math.IEEEremainder(a - Math.PI / 8, Math.PI / 2) * r, y - 1.1);
            return port < 0.4 ? GLASS : port < 0.7 && at >= round - 0.2 ? OCHRE : (hoop || strap) && at >= round ? rust.at(x, y, z) : iron.at(x, y, z);
        });
        // The bench goes round it but for the side one comes up on; it hangs from straps, just out of the water.
        double seat = 0.25 - (MOUTH - 1);
        Paint boards = w.stuff.sound(Way.X);
        p.own().fill(-in - 0.5, seat - 0.25, -in - 0.5, in + 0.5, seat, in + 0.5, (x, y, z) -> {
            double r = Math.hypot(x, z);
            return r < in + 0.45 && (z > 0.6 || r > 1.45 && z > -0.9) ? boards.at(x, y, z) : null;
        });
        Pen b = p.at(0, seat, 0);
        Lodges.hung(w, p, 0, high + round - 0.5, 0.4, 0.5);
        b.fill(-1.5, 0, 1.2, 1.5, 0.25, 1.9, (x, y, z) -> x < 0 ? CLOTH : CANVAS);
        Parts.chest(w, b.at(-1.95, 0, 0.2).turned(Math.PI / 2 + 0.2).at(0, 0, -0.75));
        Parts.sacks(w, b.at(1.7, 0, 0.3), 1);
        w.loose(b, Role.LIGHT, 0.9, 0.25, 1.5);
        // How many times somebody sat here and counted.
        for (int k = 0; k < 23; k++) {
            double a = -0.5 + 0.045 * k;
            if (k % 5 != 4) {
                p.own().dot(2.45 * Math.sin(a), 0.6 + 0.25 * (k % 2), 2.45 * Math.cos(a), OCHRE);
            }
        }
        // Up to where the dome is no wider than that: whoever stands on its shoulder is out in the open.
        w.refuge(p, Good.AIR, in, 1 - MOUTH, high + 1.9);
        w.refuge(p, Good.ROOF, in, 1 - MOUTH, high + 1.9);
    }

    /** What it hangs from: a beam right across the chamber, let into the rock at both ends, and a wheel under it; and the chain from there to the windlass. */
    private static void tackle(Work w, Pen p) {
        Paint beams = w.stuff.beams();
        Paint iron = w.stuff.iron();
        p.through().beam(-ASIDE - 0.5, BEAM, 0, ASIDE + 0.5, BEAM, 0, 0.37, beams);
        for (int side = -1; side <= 1; side += 2) {
            p.through().beam(side * (ASIDE - 0.2), BEAM - 4, 0, side * 3.2, BEAM - 0.3, 0, 0.25, beams);
            p.fill(side * 1.4 - 0.13, BEAM - 0.5, -0.5, side * 1.4 + 0.12, BEAM + 0.5, 0.5, iron);
        }
        p.fill(-0.13, BEAM - 1.6, -0.9, 0.12, BEAM - 0.3, 0.6, (x, y, z) -> {
            double q = Math.hypot(y - BEAM + 0.95, z + 0.1);
            return q < 0.62 && q > 0.35 || q < 0.15 || q < 0.62 && Math.abs(z + 0.1) < 0.13 ? IRON : null;
        });
        double eye = 1.75 + 2.9 + 0.5;
        Parts.chain(w, p, 0, BEAM - 1.4, -0.5, BEAM - 1.4 - eye);
        // Over the wheel and down to the drum of the windlass, on this side of the pool.
        Pen m = p.at(-2.9, 0, -7);
        Works.rope(w.pen(0, 0, 0, 0), p.world(0, BEAM - 0.4, 0.2), m.world(0, 1.3, 0.2), 0.15, iron);
        windlass(w, m);
        Lodges.hung(w, p, 3.4, BEAM - 0.37, 0, 4.4);
    }

    /** A drum on two legs with a crank at each end. */
    private static void windlass(Work w, Pen m) {
        Paint beams = w.stuff.beams();
        Paint iron = w.stuff.iron();
        for (int k = -1; k <= 1; k += 2) {
            m.fill(k * 0.9 - 0.13, 0, -0.5, k * 0.9 + 0.12, 1, 0.5, (x, h, z) -> Math.abs(z) < 0.45 - 0.3 * h ? beams.at(x, h, z) : null);
            m.line(k * 1.05, 1, 0, k * 1.3, 1, 0, 0, iron);
            m.line(k * 1.3, 1, 0, k * 1.3, 1.45, 0.3, 0, iron);
            m.line(k * 1.3, 1.45, 0.3, k * 1.6, 1.45, 0.3, 0, beams);
        }
        m.fill(-0.8, 0.7, -0.35, 0.8, 1.3, 0.35, (x, h, z) -> Math.hypot(h - 1, z) < 0.33 ? Math.abs(x) < 0.5 ? iron.at(x, h, z) : beams.at(x, h, z) : null);
    }

    /** What is kept on the dry side: rope, a crate and a barrel, and a lamp where one comes in. */
    private static void landing(Work w, Pen p) {
        put(w, p, 3.3, 0, -6.9, c -> Parts.crate(w, c.turned(0.35), 1.25));
        // Whoever tends the lamp has a bed there, which has been under boiling water more often than they can say, so it is iron and stone; and what grows out of the wall.
        put(w, p.turned(2.2), 0, 0, 6.5, c -> Parts.bed(w, c, 0, IRON, SALT, SHALE));
        put(w, p, 1.7, 0, -6.6, c -> {
            c.fill(-0.3, 0, -0.3, 0.3, 0.5, 0.3, IRON);
            w.post(c, Place.Task.MENDS, 0, 0, 0, 0, Math.PI);
        });
        put(w, p, 0.4, 0, -7.4, c -> w.post(c, Place.Task.STANDS, 0, 0, 0, 0, 0));
        put(w, p, -2.9, 0, -8, c -> w.post(c, Place.Task.HAMMERS, 0, 0, 0, 0, Math.PI));
        w.post(p, Place.Task.WAY, 0, 1.1, 0.25 - (MOUTH - 1) - 0.5, 1.55, 0); // on the bench in the bell, for as long as it takes
        Dice d = w.dice.fork(91);
        for (double[] c : new double[][]{{6.3, 0.5, 1.3}, {5.9, -4.2, 0.9}, {-6.4, -0.6, 1.6}, {-5.7, 3.4, 1.1}, {4.6, 4.6, 1.5}}) {
            Parts.crystals(w, p.at(c[0], 0, c[1]), c[2], d);
        }
        put(w, p, 1.9, 0, -8.3, c -> Parts.barrel(w, c));
        put(w, p, 4.4, 0, -5.4, c -> Parts.coil(w, c));
        Lodges.hung(w, p, 1.35, 4, -BEFORE + 1.6, 0.6);
    }

    private interface Put {
        void at(Pen q);
    }

    /** Puts something down at a spot of a floor, unless there is rock in the way. */
    private static void put(Work w, Pen p, double x, double y, double z, Put what) {
        double[] a = p.world(x, y + 0.5, z);
        if (w.on.open(Canvas.cube(a[0]), Canvas.cube(a[1]), Canvas.cube(a[2]))) {
            what.at(p.at(x, y, z));
        }
    }

    // ------------------------------------------------------------------ the Last House

    /** How far to turn it so that its door looks out over open floor, not at a lump of rock or into a hollow. */
    private static double clear(Work w, Work.Site s, double floor, double r) {
        double best = 0;
        double least = Double.MAX_VALUE;
        for (int k = 0; k < 18; k++) {
            double turn = (k + 1) / 2 * 0.35 * (k % 2 == 0 ? 1 : -1);
            double off = 0.25 * Math.abs(turn);
            for (double far = r + 1.5; far < r + 9; far += 1.5) {
                double x = s.x() + far * Math.cos(s.facing() + turn);
                double z = s.z() + far * Math.sin(s.facing() + turn);
                double g = w.on.floor(x, z, floor, 6, 8);
                off += Double.isNaN(g) ? 6 : Math.max(0, g - floor - 0.5) * 2 + Math.max(0, floor - g - 1.5);
            }
            if (off < least) {
                least = off;
                best = turn;
            }
        }
        return best;
    }

    /**
     * Two domes of obsidian, one inside the other, with water between them: as long as there is any left, it can't get hotter inside than water boils. A glass
     * by the door shows how much there is, and steps go up the outside to the eye where it is filled.
     */
    static boolean lastHouse(Work w) {
        double r = 8;
        Work.Site s = null;
        for (int t = 0; t < 3 && s == null; t++) {
            s = w.level(2 * r - 1, 2 * r, 8, 22, 2 + t, 0.8);
        }
        if (s == null) {
            return false;
        }
        // Not where the floor is on fire, or near it.
        for (int k = 0; k < 90; k++) {
            double a = 2.4 * k;
            double far = 13 * Math.sqrt((k + 0.5) / 90);
            double x = s.x() + far * Math.cos(a);
            double z = s.z() + far * Math.sin(a);
            double g = w.on.floor(x, z, s.y(), 7, 9);
            if (Double.isNaN(g) || w.on.at(Canvas.cube(x), Canvas.cube(g - 0.4), Canvas.cube(z)) == LAVA.id()) {
                return false;
            }
        }
        int floor = (int) Math.ceil(s.y() - s.rough() / 2);
        Pen p = w.pen(s.x(), floor, s.z(), s.facing() + clear(w, s, floor, r));
        Paint glassy = blocks(w, false);
        Paint outside = blocks(w, true);
        double high = 6.25;
        double wide = r;
        double inWide = 5.3;
        double inHigh = 3.9;
        // A footing down into the floor, and on it the two domes and the water between them.
        p.through().fill(-r - 0.3, -3, -r - 0.3, r + 0.3, 0, r + 0.3, (x, y, z) -> Math.hypot(x, z) < r + 0.25 ? glassy.at(x, y, z) : null);
        p.through().fill(-r, 0, -r, r, high, r, (x, y, z) -> {
            double q = Math.hypot(x, z);
            if (Math.hypot(q / wide, y / high) >= 1) {
                return null;
            }
            if (Math.hypot(q / (wide - 0.75), y / (high - 0.6)) >= 1) {
                // The eye at the top, and joints between the blocks it is laid of.
                return q < 2.4 && y > 4.5 ? AIR : outside.at(x, y, z);
            }
            if (Math.hypot(q / inWide, y / inHigh) >= 1) {
                return y < 5 ? WATER : AIR;
            }
            return Math.hypot(q / (inWide - 0.7), y / (inHigh - 0.6)) >= 1 ? glassy.at(x, y, z) : AIR;
        });
        p.room(-inWide, 0, -inWide, inWide, inHigh, inWide);
        w.on.skin = Skin.glass();
        kerb(w, p, high);
        passage(w, p, wide, inWide, glassy);
        glass(w, p, wide, high);
        p.seal(-r, 0, -r, r, 5, r, glassy);
        stair(w, p, wide, high, glassy);
        home(w, p, inHigh);
        Pen o = p.at(0, 0, -r - 2.6);
        w.door(o, 0, Camps.zero(o.ground(0, 0, 3, 6)), 0);
        w.body(p, r, high, r);
        w.refuge(p, Good.COOL, inWide - 0.7, 0, inHigh);
        w.refuge(p, Good.ROOF, inWide - 0.7, 0, inHigh);
        return true;
    }

    /** Obsidian laid in blocks, a crust of white here and there where water has run down it for years. */
    private static Paint blocks(Work w, boolean wet) {
        return (x, y, z) -> {
            double q = Math.hypot(x, z);
            int row = (int) Math.floor(y / 1.25);
            double a = Math.atan2(x, z) * 8 / 1.9 + (row & 1) * 0.5;
            boolean joint = q > 3 && (y - row * 1.25 < 0.25 || Math.abs(a - Math.rint(a)) * 1.9 * q / 8 < 0.13);
            // Runs down from the eye, no wider than a hand and one after the other giving out, more of them on the side one spills on.
            double way = Math.atan2(x, z);
            double run = Dice.patch(w.spot.hash(), way * 9 + 0.25 * Dice.patch(w.spot.hash(), 7, y, 0), 0, 0) - 0.12 * (1 - Math.cos(way - 2));
            boolean white = wet && run > 0.62 && y > 6.4 - 14 * (run - 0.62) && Dice.patch(w.spot.hash(), way * 12, 1.5 * y, 3) > 0.3;
            return white ? SALT : joint ? BASALT : OBSIDIAN;
        };
    }

    /** A rim round the eye at the top, a frame over it with a wheel, and a pail on its rope. */
    private static void kerb(Work w, Pen p, double high) {
        Paint iron = w.stuff.iron();
        p.fill(-3, 4.5, -3, 3, high + 0.25, 3, (x, y, z) -> {
            double q = Math.hypot(x, z);
            return q > 2.3 && q < 2.8 && y > 5.4 ? iron.at(x, y, z) : null;
        });
        for (int k = -1; k <= 1; k += 2) {
            p.line(k * 2.5, high, 0, 0, high + 2.75, 0, 0, iron);
            p.line(k * 2.5, high, 0.15, 0, high + 2.75, 0.15, 0, iron);
        }
        p.line(0.6, high + 2.4, 0.1, 0.6, high + 0.2, 0.1, 0, THATCH);
        Parts.bucket(w, p.at(0.6, high - 0.6, 0.1));
        // And a lamp that is seen from far off, by whoever lands down here.
        Lodges.hung(w, p, -0.5, high + 2, 0.1, 0);
    }

    /** The way in: low, through both domes, and through the water between them. */
    private static void passage(Work w, Pen p, double wide, double inWide, Paint glassy) {
        double from = -wide - 0.9;
        double to = -inWide + 0.9;
        Paint.Shape hollow = (x, y, z) -> Math.abs(x) < 0.8 && y < 2.4 - 0.6 * x * x;
        p.through().fill(-1.35, 0, from, 1.35, 2.85, to, (x, y, z) -> hollow.has(x, y, z) ? AIR : y > 2.85 - 0.3 * x * x ? null : glassy.at(x, y, z));
        // The inner dome leans in over the end of it.
        p.through().fill(-1.35, 0, to, 1.35, 2.85, to + 1.6, (x, y, z) -> hollow.has(x, y, z) ? AIR : null);
        // A step before it, and as many more as the floor there takes.
        for (int k = 0; k < 8; k++) {
            double z = from - 1.1 - 0.75 * k;
            p.fill(-1.3, -4, z, 1.3, -0.5 * k, z + (k == 0 ? 1.1 : 0.75), glassy);
            double g = p.ground(0, z - 0.4, 1, 6);
            if (Double.isNaN(g) || g > -0.5 * k - 0.75) {
                break;
            }
        }
        // A door as thick as an arm is long, leaning open, and a hide before the room.
        Pen d = p.at(0.8, 0, from - 0.05).turned(-2);
        d.fill(-1.5, 0, 0, 0, 2.2, 0.4, (x, y, z) -> Math.abs(y - 0.5) < 0.13 || Math.abs(y - 1.6) < 0.13 ? IRON : OBSIDIAN);
        p.fill(-0.8, 1.9, to - 0.35, 0.8, 2.2, to - 0.1, w.stuff.beams());
        p.fill(-0.8, 0.2, to - 0.35, -0.35, 2, to - 0.1, Paint.of(BARK));
        w.doorway(p, 0, 0, from);
        p.way(-0.35, 0, from, 0.5, 2.25, to + 1.6);
    }

    /** Beside the door a slot of glass up the outer dome, and marks along it for how much is left. */
    private static void glass(Work w, Pen p, double wide, double high) {
        double a = 0.33;
        p.own().fill(-wide, 0.5, -wide, wide, 4.75, 0, (x, y, z) -> {
            double q = Math.hypot(x, z);
            double at = (Math.atan2(x, -z) - a) * q;
            boolean shell = Math.hypot(q / wide, y / high) < 1 && Math.hypot(q / (wide - 0.75), y / (high - 0.6)) >= 1;
            return !shell ? null : Math.abs(at) < 0.27 ? GLASS : at > 0 && at < 0.7 && Math.abs(Math.IEEEremainder(y, 1)) < 0.13 ? OCHRE : Math.abs(at) < 0.5 ? IRON : null;
        });
    }

    /** Steps up the outside to the eye. */
    private static void stair(Work w, Pen p, double wide, double high, Paint glassy) {
        double turn = Math.PI * 0.62;
        Pen s = p.turned(turn);
        for (int k = 0; k < 13; k++) {
            double top = 0.5 * (k + 1);
            double q = top >= high ? 0 : wide * Math.sqrt(1 - top * top / (high * high));
            double z = -q - 0.55;
            if (top > high - 0.3) {
                break;
            }
            s.fill(-0.8, top - 1, z - 0.2, 0.8, top, -q + 0.6, glassy);
        }
    }

    /** What is in it: four beds round the wall, a table, stores, water to drink; and nothing that burns but one small lamp. */
    private static void home(Work w, Pen p, double high) {
        w.post(p, Place.Task.RELIC, 0, 0, 0, 3.6, 0);
        Parts.bed(w, p.turned(-0.75).at(0, 0, 3.5), 0, OBSIDIAN, SALT, BARK);
        Dice d = w.dice.fork(92);
        Parts.crystals(w, p.turned(0.55).at(0, 0, 4), 1.4, d);
        Parts.crystals(w, p.turned(1).at(0, 0, 4.1), 0.8, d);
        // All there is in the house from above: the helmet they came down in, on a stone of its own.
        Pen h = p.turned(-1.75).at(0, 0, 3.9);
        h.fill(-0.35, 0, -0.35, 0.35, 0.75, 0.35, BASALT);
        h.fill(-0.38, 0.75, -0.38, 0.38, 1.4, 0.38, (x, y, z) -> {
            double q = Math.hypot(Math.hypot(x, z), Math.max(0, y - 1));
            return q > 0.42 ? null : z < -0.1 && Math.abs(x) < 0.26 && y > 0.8 && y < 1.2 ? GLASS : IRON;
        });
        w.post(p, Place.Task.MENDS, 0, 0.2, 0, -0.4, Math.PI);
        w.post(p, Place.Task.SITS, -1, 1.5, 0, 0.8, -Math.PI / 2);
        w.post(p, Place.Task.STANDS, 0, -1.4, 0, -0.9, 0);
        w.post(p, Place.Task.LOOKS_OUT, 0, 0, 0, -3, 0);
        w.post(p, Place.Task.STIRS, 0, -1.9, 0, -1.8, 0);
        for (int k = 3; k < 4; k++) {
            Pen b = p.turned(k - 1.5).at(0, 0, 3.55);
            VoxelType blanket = BARK;
            b.fill(-0.95, 0, -0.4, 0.95, 0.25, 0.4, w.stuff.beams());
            b.fill(-0.95, 0.25, -0.4, 0.95, 0.5, 0.4, (x, y, z) -> x < -0.1 ? CANVAS : blanket);
        }
        Parts.chest(w, p.at(3.7, 0, 0.4).backed(1).at(0, 0, -0.75));
        Parts.table(w, p.at(0.2, 0, 0.3), 1.5, 1);
        Parts.stool(w, p.at(0.2, 0, -0.4));
        Parts.stool(w, p.at(1.5, 0, 0.8));
        w.loose(p, Role.LIGHT, 0.4, 0.75, 0.8);
        Parts.crate(w, p.at(3.3, 0, -1.6).turned(-0.6), 1);
        Parts.barrel(w, p.at(-3.1, 0, -1.9));
        Parts.pot(w, p.at(-2.2, 0, -2.6));
        Parts.sacks(w, p.at(2.2, 0, -2.6), 2);
        Lodges.hung(w, p, 0, high - 0.6, 0.2, 0.25);
    }
}
