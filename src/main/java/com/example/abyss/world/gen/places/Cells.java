package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.places.Place.Good;
import com.example.abyss.world.gen.places.Place.Pose;
import com.example.abyss.world.gen.places.Place.Role;
import com.example.abyss.world.gen.places.Story.Ending;
import com.example.abyss.world.gen.places.Story.Maker;
import com.example.abyss.world.gen.places.Stuff.Way;
import com.example.abyss.world.gen.throat.ThroatGenerator;

import java.util.function.Predicate;

import static com.example.abyss.world.voxel.VoxelType.*;

/** Rooms in the rock: cut into a wall, squared and propped by the companies, scraped out low and round by the first; and caves that somebody walled across. */
final class Cells {

    private Cells() {
    }

    // ------------------------------------------------------------------ cut into a wall

    static boolean cell(Work w) {
        Dice d = w.dice.fork(10);
        boolean company = w.story.maker() == Maker.COMPANY;
        double hx = company ? d.between(2.2, 3) : d.between(1.6, 2.2);
        double high = company ? 2.75 : 2.25;
        double deep = company ? d.between(3.6, 4.8) : d.between(2.8, 3.8);
        double way = d.between(1.25, 2.25);
        Pen p = face(w, d, hx, high, way + deep);
        if (p == null) {
            return false;
        }
        if (company) {
            squared(w, p, d, hx, high, way, deep);
        } else {
            scraped(w, p, d, hx, high, way, deep);
        }
        if (w.mouth != null) {
            outside(w);
        }
        return true;
    }

    /**
     * A bit of wall with enough rock behind it for a room, and level ground before it: the frame's front is the rock's face, its floor the ground's.
     */
    static Pen face(Work w, Dice d, double hx, double high, double deep) {
        double back = w.spot.facing() + Math.PI;
        if (w.spot.lie() == Spot.Lie.WINDING) {
            return behind(w, d, hx + 1.7, false, room -> cut(w, room, hx, high, deep));
        }
        for (int t = 0; t < 36; t++) {
            double aside = t == 0 ? 0 : d.between(-13, 13);
            double turn = back + d.between(-0.45, 0.45);
            double x = w.spot.x() - Math.sin(back) * aside;
            double z = w.spot.z() + Math.cos(back) * aside;
            double y = w.on.floor(x, z, w.spot.y(), 6, 8);
            if (Double.isNaN(y)) {
                continue;
            }
            // Up to the wall, over whatever the ground does on the way.
            double step = 0.5;
            boolean at = false;
            for (int k = 0; k < 44 && !at; k++) {
                double nx = x + step * Math.cos(turn);
                double nz = z + step * Math.sin(turn);
                double ny = w.on.floor(nx, nz, y + 0.6, 1.2, 2);
                if (Double.isNaN(ny)) {
                    at = true;
                } else {
                    x = nx;
                    y = ny;
                    z = nz;
                }
            }
            if (!at) {
                continue;
            }
            Pen p = w.pen(x, y, z, turn + Math.PI);
            if (cut(w, p, hx, high, deep) && level(p)) {
                return p;
            }
        }
        return null;
    }

    /** How far behind the wall a room over the stream begins: one goes in, and then along to its door. */
    static final double LANE = 3.2;

    /**
     * A room behind a wall with a stream along its foot, as on the ledges of the Drain. All of the shaft looks at that wall, so the room is round a corner from
     * the hole in it, on the side where nobody sees it. The hole is clear of the water, with steps cut down into that along the wall. The frame's front is
     * the front wall of the room, with the door in its middle.
     *
     * @param along how far along the wall the door is from the hole
     * @param whole whether its floor has to be where whole blocks end, for there is to be water in it
     * @param fits  whether there could be a room in a frame
     */
    static Pen behind(Work w, Dice d, double along, boolean whole, Predicate<Pen> fits) {
        double back = w.spot.facing() + Math.PI;
        double top = w.top(w.spot.x(), w.spot.z(), w.spot.y());
        for (int t = 0; t < 24 && !Double.isNaN(top); t++) {
            double aside = t == 0 ? 0 : d.between(-9, 9);
            double turn = back + d.between(-0.3, 0.3);
            double y = top + d.between(0.5, 1.25);
            y = whole ? Math.ceil(top + 0.25) : y;
            double[] at = Works.wall(w.on, w.spot.x() - Math.sin(back) * aside, y + 1, w.spot.z() + Math.cos(back) * aside, turn, 16);
            if (at == null) {
                continue;
            }
            Pen p = w.pen(at[0], y, at[1], turn + Math.PI);
            int round = Cover.middle(at[0], at[1], turn + Math.PI);
            Pen room = p.at(round * along, 0, LANE);
            int steps = steps(w, p);
            if (steps != 0 && fits.test(room) && Digs.rock(w, p.at(round * 0.5 * along, 0, 0), 0.5 * along + 1.25, 2.7, 1.2, LANE + 0.6)) {
                Paint rock = Paint.of(Stuff.rock(w.spot.layer())[0]);
                lane(p, round, along);
                double[] m = p.world(0, 0, -0.5);
                w.mouth = new Place.Mouth(m[0], m[1], m[2], turn + Math.PI, 1.5, true);
                int side = Integer.signum(steps);
                // The wall bulges over them here and there: that was cut away as well.
                Paint head = (hx, hy, hz) -> Lodges.solid(w, p, hx, hy, hz) ? AIR : null;
                p.through().fill(-1.5, 0, -2.5, 1.5, 2.4, 0, head);
                p.fill(-1.5, -4, -1.25, 1.5, 0, 0.5, rock);
                p.way(-3, 0, -1.25, 3, 2.5, 0.5);
                for (int k = 0; k <= Math.abs(steps); k++) {
                    double from = side * (1.5 + 0.6 * k);
                    double lo = Math.min(from, from + side * 0.6);
                    p.through().fill(lo, -0.5 * (k + 1), -1.6, lo + 0.6, 2.4 - 0.5 * (k + 1), 0.25, head);
                    p.fill(lo, -6, -1.1, lo + 0.6, -0.5 * (k + 1), 0.75, rock);
                }
                p.spill(-7, -5, -4, 7, 2.5, 0.5);
                return room;
            }
        }
        return null;
    }

    /** After how many steps down along the wall one is on the ledge or in the stream, whichever way that is sooner: less than 0 to the left. 0 if neither will do. */
    private static int steps(Work w, Pen p) {
        for (int k = 0; k < 8; k++) {
            for (int side = -1; side <= 1; side += 2) {
                double[] at = p.world(side * (1.8 + 0.6 * k), -0.5 * (k + 1), -1.4);
                double top = w.top(at[0], at[2], at[1] + 1.5);
                if (top > at[1] - 1 && top < at[1] + 1.4) {
                    return side * (k + 1);
                }
            }
        }
        return 0;
    }

    /** One gets to it from outside by the hole, and not by the door of the room. */
    static void outside(Work w) {
        w.doorway(w.pen(w.mouth.x(), w.mouth.y(), w.mouth.z(), w.mouth.facing()).at(0, 0, 0.5), 0, 0, 0);
    }

    /** In by a hole that is just wide enough, and then along behind the wall as far as the door of a room. */
    private static void lane(Pen p, int round, double along) {
        p.through().fill(-1.2, 0, -1, 1.2, 2.5, LANE, (x, y, z) -> {
            double rough = 0.3 * p.patch(x, y, z, 0.8);
            return z < 0 && y < 0.25 || Math.abs(x) > 1 - rough || y > 2.35 - rough ? null : AIR;
        });
        p.through().fill(-along - 1.2, 0, LANE - 1.8, along + 1.2, 2.5, LANE, (x, y, z) -> {
            double rough = 0.3 * p.patch(x, y, z, 0.8);
            return x * round < -0.7 || x * round > along + 1 - rough || z < LANE - 1.7 + rough || y > 2.35 - rough ? null : AIR;
        });
    }

    private static boolean level(Pen p) {
        for (double z = -2.5; z < 0; z += 1.1) {
            double g = p.ground(0, z, 1.2, 1.4);
            if (Double.isNaN(g)) {
                return false;
            }
        }
        return true;
    }

    /** Whether there is only rock where the room is to be, and a good foot of it round that. */
    private static boolean cut(Work w, Pen p, double hx, double high, double deep) {
        int n = 0;
        int rock = 0;
        for (double z = 1.25; z < deep + 1; z += 0.75) {
            for (double x = -hx - 0.75; x <= hx + 0.75; x += 0.75) {
                for (double y = -0.75; y < high + 1; y += 0.75) {
                    double[] m = p.world(x, y, z);
                    n++;
                    rock += w.on.bare(Canvas.cube(m[0]), Canvas.cube(m[1]), Canvas.cube(m[2])) ? 1 : 0;
                }
            }
        }
        return rock >= 0.97 * n;
    }

    /** The companies' way: square, a frame of timber every two steps, boards underfoot. */
    private static void squared(Work w, Pen p, Dice d, double hx, double high, double way, double deep) {
        Paint beams = w.stuff.beams();
        double door = w.spot.lie() == Spot.Lie.WINDING ? 0 : d.between(-hx + 1.1, hx - 1.1) * 0.7;
        p.through().fill(door - 0.75, 0, -1, door + 0.75, 2.4, way + 0.1, (x, y, z) -> z < 0 && y < 0.25 ? null : AIR);
        p.through().fill(-hx, 0, way, hx, high, way + deep, (x, y, z) -> {
            double rough = 0.3 * p.patch(x, y, z, 0.8);
            return hx - Math.abs(x) < rough - 0.1 || way + deep - z < rough - 0.1 || high - y < rough - 0.12 ? null : AIR;
        });
        p.through().fill(-hx, -0.25, way, hx, 0, way + deep, w.stuff.sound(Way.Z));
        p.through().fill(door - 0.75, -0.25, 0, door + 0.75, 0, way, w.stuff.sound(Way.Z));
        boolean fallen = w.story.ending() == Ending.CRUSHED;
        // The mouth, framed and stood out a little from the rock.
        for (int k = 0; k < 2; k++) {
            double z = k == 0 ? -0.3 : way;
            p.own().fill(door - 1, 0, z, door - 0.65, 2.5, z + 0.35, beams);
            p.own().fill(door + 0.65, 0, z, door + 1, 2.5, z + 0.35, beams);
            p.own().fill(door - 1.2, 2.25, z, door + 1.2, 2.6, z + 0.35, beams);
        }
        for (double z = way + 1.3; z < way + deep - 0.4; z += 1.6) {
            boolean down = fallen && z > way + deep * 0.5;
            for (int k = -1; k <= 1; k += 2) {
                double x = k < 0 ? -hx : hx - 0.35;
                p.own().fill(x, 0, z, x + 0.35, down ? high * d.between(0.3, 0.8) : high, z + 0.35, beams);
            }
            if (!down) {
                p.own().fill(-hx, high - 0.3, z, hx, high, z + 0.35, beams);
            }
        }
        // Round a corner there is no room for either to stand open or lie about.
        boolean before = w.mouth == null;
        if (d.chance(0.7 - 0.4 * w.story.old()) && before) {
            p.at(door - 0.65, 0, -0.1).turned(-d.between(1, 1.9)).fill(0, 0, 0, 1.25, 2.2, 0.25, w.stuff.sound(Way.X));
        }
        w.doorway(p, door, 0, 0);
        p.way(door - 0.5, 0.25, 0, door + 0.5, 2.25, way + 1);
        w.body(p.at(0, 0, way + deep / 2), hx, high, deep / 2);
        w.refuge(p, Good.ROOF, -hx, 0, way, hx, high, way + deep);
        p.room(-hx, 0, way, hx, high, way + deep);
        double back = way + deep - 0.25;
        int away = door > 0 ? -1 : 1;
        boolean waited = w.story.ending() == Ending.WAITED;
        Parts.bunk(w, p.at(away * (hx - 2.15), 0, back - 0.55).backed(away), d.chance(0.6));
        Pen shelf = p.at(-away * (hx - 0.15), 0, way + deep * 0.55).backed(-away);
        Parts.shelves(w, shelf.at(0, 0, -0.5), Math.min(2.4, deep - 1.6), 3);
        if (d.chance(0.6)) {
            Parts.chest(w, p.at(-away * (hx - 1.1), 0, back - 0.85).turned(d.between(-0.1, 0.1)));
        } else {
            Parts.crate(w, p.at(-away * (hx - 0.8), 0, back - 1.1), 1);
        }
        if (waited) {
            w.dead(p, -away * 0.18, 0, back - 0.35, 0, Pose.SAT);
            Parts.candles(w, p.at(-away * 0.3, 0, back - 1.6), 5);
            Parts.tally(w, p.at(0, 0, back + 0.05), 25 + d.below(70), PLASTER);
        } else if (d.chance(0.6)) {
            Pen t = p.at(away * (hx - 1), 0, way + 0.7);
            Parts.table(w, t, 1.25, 0.9);
            w.loose(t, d.chance(0.5) ? Role.LIGHT : Role.TOOL, 0.1, 0.75, 0.45);
        }
        if (w.story.ending() == Ending.ROBBED) {
            Parts.litter(w, p.at(0, 0, way + deep / 2), hx - 0.4, deep / 2 - 0.4, 12);
        }
        // What they dug out lies before the door.
        if (before) {
            p.heap(-away * d.between(2.2, 3.2), -1.2, d.between(1.3, 1.9), d.between(0.6, 1), w.stuff.wreckage(0.05));
        }
    }

    /** The first ones' way: as much as one needs to lie down in, its corners round, its roof low, a slab to roll before the hole. */
    private static void scraped(Work w, Pen p, Dice d, double hx, double high, double way, double deep) {
        Paint stones = w.stuff.stones();
        p.through().fill(-0.8, 0, -1, 0.8, 2.4, way + 0.5, (x, y, z) -> z < 0 && y < 0.25 || y > 2.4 - 0.7 * x * x ? null : AIR);
        double mz = way + deep / 2;
        p.through().fill(-hx - 0.4, 0, way, hx + 0.4, high + 0.3, way + deep + 0.3, (x, y, z) -> {
            double q = Math.hypot(x / hx, (z - mz) / (deep / 2));
            double top = high * Math.sqrt(Math.max(0, 1 - 0.55 * q * q * q));
            return q > 0.92 + 0.22 * p.patch(x, y, z, 1) || y > top + 0.3 * (p.patch(x, 5, z, 0.8) - 0.5) ? null : AIR;
        });
        // A place to lie, left standing along one side, and holes for a light.
        double side = d.sign();
        double x0 = side > 0 ? hx * 0.28 : -hx - 0.3;
        double x1 = side > 0 ? hx + 0.3 : -hx * 0.28;
        p.fill(x0, 0, mz - 1.1, x1, 0.5, mz + 1.1, stones);
        p.fill(x0, 0.5, mz - 1, x1, 0.75, mz + 1, (x, y, z) -> p.speck(x, 0, z) < 0.35 * (1.6 - w.story.old()) ? THATCH : null);
        for (int k = 0; k < 2; k++) {
            double a = d.between(-0.9, 0.9) - side * 0.6;
            double[] hole = {hx * 0.98 * Math.sin(a), 1.25 + 0.4 * k, mz + deep / 2 * 0.98 * Math.cos(a)};
            p.through().fill(hole[0] - 0.25, hole[1], hole[2] - 0.35, hole[0] + 0.25, hole[1] + 0.5, hole[2] + 0.35, AIR);
            p.dot(hole[0], hole[1] + 0.05, hole[2], STEM);
        }
        boolean waited = w.story.ending() == Ending.WAITED || w.story.ending() == Ending.LEFT && d.chance(0.3);
        if (waited) {
            w.dead(p, side * hx * 0.62, 0.5, mz, 0, Pose.BACK);
        }
        double x = -side * hx * 0.55;
        if (d.chance(0.55)) {
            Stones.cist(w, p.at(x, 0, mz + 0.2).turned(side * 0.5), stones);
        } else {
            Parts.pot(w, p.at(x, 0, mz));
        }
        if (d.chance(0.5)) {
            w.loose(p, d.chance(0.4) ? Role.PRIZE : Role.STUFF, x * 0.4, 0, mz - 0.4);
        }
        // The slab, beside the hole or rolled half before it.
        double at = (d.chance(0.75) ? d.between(1.65, 2) : 1.35) * d.sign();
        double g = Camps.zero(p.ground(at, -0.5, 1, 1.5));
        Pen q = p.at(at, g + 0.95, -0.45).leaning(0, d.between(-0.12, 0.02));
        if (w.mouth == null) {
            q.fill(-1.05, -1.05, -0.2, 1.05, 1.05, 0.2, (a, y, z) -> Math.hypot(a, y) < 1.02 - 0.2 * q.speck(a, y, z) ? stones.at(a * 0.2, y * 0.2, z) : null);
        }
        w.doorway(p, 0, 0, 0);
        p.way(-0.6, 0.25, -0.5, 0.6, 2.1, way + 0.8);
        w.body(p.at(0, 0, mz), hx, high, deep / 2);
        w.refuge(p, Good.ROOF, -hx, 0, way, hx, high, way + deep);
        p.room(-hx, 0, way, hx, high, way + deep);
    }

    // ------------------------------------------------------------------ walled across

    /** A wall across a cave with a door in it, and behind it whatever they needed to stay. */
    static boolean walled(Work w) {
        Dice d = w.dice.fork(10);
        Pen o;
        if (w.spot.of() instanceof ThroatGenerator.Cave c) {
            // Where the passage bends into the room.
            o = w.pen(c.x(16, 3 * c.bend()), c.floor(), c.z(16, 3 * c.bend()), c.angle() + Math.PI);
        } else {
            o = w.pen(w.spot.x(), w.spot.y(), w.spot.z(), w.spot.facing());
        }
        // The narrowest bit, a few steps either way.
        double best = 99;
        double where = 0;
        double left = 0;
        double right = 0;
        for (double z = -7; z <= 7; z += 1) {
            double g = o.ground(0, z, 3, 4);
            if (Double.isNaN(g)) {
                continue;
            }
            double l = side(w, o, g + 1.2, z, -1);
            double r = side(w, o, g + 1.2, z, 1);
            if (l + r < best && l + r > 2.5) {
                best = l + r;
                where = z;
                left = l;
                right = r;
            }
        }
        if (best > 19) {
            return false;
        }
        double mid = (right - left) / 2;
        double floor = o.ground(mid, where, 3, 4);
        if (Double.isNaN(floor)) {
            return false;
        }
        Pen p = o.at(mid, floor, where);
        boolean company = w.story.maker() == Maker.COMPANY;
        double hx = best / 2 + 1.2;
        double tall = company ? d.between(3.4, 5) : d.between(2.6, 3.4);
        double door = d.between(-0.25, 0.25) * best;
        double fallen = Math.clamp(w.story.wreck() * 0.6 + (w.story.old() - 0.55), 0, 0.7);
        double gap = d.between(-0.4, 0.4) * best;
        Paint stones = w.stuff.stones();
        Paint logs = w.stuff.logs();
        Paint beams = w.stuff.beams();
        long uneven = d.next();
        p.fill(-hx, -2, -0.4, hx, tall, 0.4, (x, y, z) -> {
            if (Math.abs(x - door) < 0.7 && y > 0 && y < 2.3) {
                return null;
            }
            double keeps = tall * (1 - fallen * Math.max(0, 1.4 - Math.abs(x - gap) * 0.45)) * (0.88 + 0.24 * p.patch(x, 0, 0, 1));
            if (company && y > 1) {
                // Logs on end over a footing, each to its own height.
                int k = (int) Math.floor(x / 0.6);
                double in = x - (k + 0.5) * 0.6;
                return Math.hypot(in, z) < 0.32 && y < keeps - 0.5 * Dice.speck(uneven, k, 0, 0) ? logs.at(x, y, z) : null;
            }
            return y < keeps ? stones.at(x, y, z) : null;
        });
        for (int k = -1; k <= 1; k += 2) {
            p.own().fill(door + k * 0.85 - 0.17, 0, -0.5, door + k * 0.85 + 0.17, 2.6, 0.5, company ? beams : stones);
        }
        p.own().fill(door - 1.1, 2.3, -0.5, door + 1.1, 2.65, 0.5, company ? beams : stones);
        if (company && d.chance(0.7 - 0.5 * w.story.old())) {
            p.at(door - 0.65, 0, -0.3).turned(-d.between(0.9, 1.8)).fill(0, 0, 0, 1.25, 2.2, 0.25, w.stuff.sound(Way.X));
        }
        if (fallen > 0.2) {
            p.heap(gap, -0.8, 1.7, 1.3 * fallen, w.stuff.wreckage(company ? 0.5 : 0));
        }
        w.doorway(p, door, 0, -0.4);
        p.way(door - 0.5, 0.25, -0.4, door + 0.5, 2.25, 1.6);
        w.body(p.at(0, 0, 2), Math.min(4, best / 2), 2.5, 2.2);
        behind(w, p, d, left - 0.3 + mid, right - 0.3 - mid, company);
        return true;
    }

    /** How far there is open cave to one side of a frame's middle. */
    private static double side(Work w, Pen o, double y, double z, int way) {
        for (double x = 0; x < 14; x += 0.25) {
            double[] m = o.world(way * x, y, z);
            if (!w.on.open(Canvas.cube(m[0]), Canvas.cube(m[1]), Canvas.cube(m[2]))) {
                return x;
            }
        }
        return 14;
    }

    private static void behind(Work w, Pen p, Dice d, double left, double right, boolean company) {
        int one = d.sign();
        double wide = one < 0 ? left : right;
        double bx = one * Math.min(wide - 1, 3.4);
        double by = p.ground(bx, 2.6, 2, 3);
        boolean waited = w.story.ending() == Ending.WAITED;
        if (!Double.isNaN(by)) {
            Pen b = p.at(bx, by, 1.6);
            if (company) {
                Parts.bunk(w, b, d.chance(0.5));
            } else {
                Parts.bedroll(w, b);
            }
            if (waited) {
                w.dead(b, 0, company ? 0.75 : 0.25, 1, 0, Pose.BACK);
            }
        }
        double hz = d.between(2.6, 3.6);
        double h = p.ground(0, hz, 2, 3);
        if (!Double.isNaN(h)) {
            Parts.hearth(w, p.at(0, h, hz), 0.8);
        }
        double other = -one * Math.min((one < 0 ? right : left) - 0.8, 3.2);
        for (int k = 0; k < 2; k++) {
            double x = other * (1 - 0.35 * k);
            double z = 1.6 + 1.7 * k;
            double y = p.ground(x, z, 2, 3);
            if (Double.isNaN(y)) {
                continue;
            }
            Pen q = p.at(x, y, z).turned(d.between(-0.4, 0.4));
            if (company) {
                if (k == 0) {
                    Parts.crate(w, q, 1);
                } else if (d.chance(0.6)) {
                    Parts.barrel(w, q);
                } else {
                    Parts.chest(w, q);
                }
            } else if (k == 0) {
                Stones.cist(w, q, w.stuff.stones());
            } else if (d.chance(0.6)) {
                Parts.pot(w, q);
            }
        }
        if (d.chance(0.6)) {
            double y = p.ground(0.8, 4.4, 2, 3);
            if (!Double.isNaN(y)) {
                w.loose(p, d.chance(0.5) ? Role.LIGHT : Role.TOOL, 0.8, y, 4.4);
            }
        }
        if (w.story.ending() == Ending.ROBBED) {
            Parts.litter(w, p.at(0, Double.isNaN(h) ? 0 : h, 3), 2.5, 1.6, 10);
        }
    }
}
