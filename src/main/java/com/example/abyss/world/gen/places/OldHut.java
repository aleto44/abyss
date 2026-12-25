package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.places.Place.Good;
import com.example.abyss.world.gen.places.Place.Works;
import com.example.abyss.world.gen.places.Spot.Lie;
import com.example.abyss.world.gen.places.Stuff.Way;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * The hut whose door is in many places while its room is only in one. Outside it is a low, crooked thing of stones and old boards under turf, its back in the
 * ground, too small for what is in it. A heavy hide hangs in the doorway; whoever goes through it is in the room ({@link Elsewhere}).
 */
final class OldHut {

    /** How thick its front is, and how far behind the hide the boards are that close it off. */
    private static final double FRONT = 0.5;
    private static final double BEHIND = 1.1;
    /** Half as wide as the way in, and as high. */
    static final double HALF = 0.625;
    static final double TALL = 2.25;

    private OldHut() {
    }

    // ------------------------------------------------------------------ outside

    /** How it leans, how high its ridge and its eaves are, and how the ridge runs. */
    private record Frame(double hx, double hz, double ridge, double eaves, double sag, double bend, double door) {

        /** Where the ridge is, so far back: it isn't straight, and it has sunk in the middle. */
        double middle(double z) {
            return bend * Math.sin((z + hz) / (2 * hz) * 2.6);
        }

        double top(double x, double z) {
            double from = Math.abs(x - middle(z)) / (hx - Math.signum(x - middle(z)) * middle(z));
            double low = sag * (1 - z * z / (hz * hz));
            // A little round over the ridge, as turf lies.
            return ridge - low - (ridge - eaves) * Math.pow(from, 1.15);
        }
    }

    static boolean outside(Work w) {
        Dice d = w.dice.fork(10);
        double hx = d.between(1.85, 2.2);
        double hz = d.between(1.7, 2.05);
        Pen p = w.spot.lie() == Lie.WINDING ? behind(w, d, hx, hz) : sunk(w, hx, hz);
        if (p == null) {
            return false;
        }
        Frame f = new Frame(hx, hz, d.between(3.2, 3.6), d.between(1.1, 1.4), d.between(0.1, 0.35), d.between(0.15, 0.4) * d.sign(), d.between(-0.25, 0.25));
        Pen lean = p.leaning(d.sign() * d.between(0.035, 0.08), d.between(-0.02, 0.05));
        shell(w, p, lean, f);
        roof(w, lean, f, d);
        doorway(w, p, lean, f, d);
        banks(w, p, f, d);
        // Whatever rolled into the doorway is out of it again: people went in and out here.
        p.through().fill(f.door - HALF, 0, -hz - 0.3, f.door + HALF, TALL, -hz + FRONT + BEHIND, AIR);
        w.body(p, hx, f.ridge, hz);
        w.main(p, f.door - HALF, 0, -hz + FRONT, f.door + HALF, 2.2, -hz + FRONT + BEHIND);
        w.moving(p, Works.HIDE, f.door, 0, -hz + FRONT / 2, 0, 0);
        // A step down before it, trodden as wide as one needs to get under the lintel.
        p.through().fill(f.door - 0.7, 0, -hz - 1.1, f.door + 0.7, 2.5, -hz, (x, y, z) -> y < TALL || y < f.top(x, -hz) - 0.45 ? AIR : null);
        w.passage(p, f.door, 0, -hz - 1);
        p.way(f.door - HALF, 0, -hz - 0.7, f.door + HALF, TALL, -hz + FRONT + BEHIND);
        w.door(p, f.door, 0, -hz - 0.8);
        // What grows over it is the turf's, not a tree through its roof.
        w.reclaim = 0.5;
        return true;
    }

    /** On ground that is level enough, and into it by a step: it has been sinking for a long time. */
    private static Pen sunk(Work w, double hx, double hz) {
        Work.Site s = w.level(2 * hx + 0.6, 2 * hz + 1, 4.4, 14, 2.25, 0.7);
        return s == null ? null : w.pen(s.x(), Math.floor(4 * s.y()) / 4 - 0.25, s.z(), s.facing());
    }

    /** The Drain's ledges are under water all the way down. There it stands in a hole in the wall over the stream, dry, and round a corner. */
    private static Pen behind(Work w, Dice d, double hx, double hz) {
        double wide = hx + 0.9;
        double high = 4;
        double deep = 2 * hz + 2.5;
        double along = wide + 1.7;
        Pen cave = Cells.behind(w, d, along, false, room -> !wet(w, room, along) && Cells.cut(w, room, wide, high, deep));
        if (cave == null) {
            return null;
        }
        cave.through().fill(-wide, 0, -0.4, wide, high, deep, (x, y, z) -> {
            double rough = cave.patch(x, y, z, 0.8);
            boolean in = Math.abs(x) < wide - 0.7 * rough && z < deep - 0.7 * rough && y < high - 0.5 * rough - 1.2 * Math.pow(Math.abs(x) / wide, 3);
            return in ? AIR : null;
        });
        return cave.at(0, -0.25, 1.8 + hz);
    }

    /** Whether the stream, which comes down along the wall, would run in at the hole before a room, on whichever side of it that is. */
    private static boolean wet(Work w, Pen room, double along) {
        for (int side = -1; side <= 1; side += 2) {
            for (double x = -2.25; x <= 2.25; x += 0.25) {
                for (double z = -2.75; z <= 0.5; z += 0.25) {
                    double[] m = room.world(side * along + x, 0.1, z - Cells.LANE);
                    if (VoxelType.isWater(w.on.at(Canvas.cube(m[0]), Canvas.cube(m[1]), Canvas.cube(m[2])))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Walls of stones to the knee and boards above, with nothing inside but the dark. */
    private static void shell(Work w, Pen p, Pen lean, Frame f) {
        double hx = f.hx;
        double hz = f.hz;
        Paint stones = w.stuff.stones();
        Paint boards = w.stuff.sound(Way.Y);
        Paint dark = Paint.of(BASALT);
        p.through().fill(-hx, 0, -hz, hx, 1, hz, AIR);
        p.own().fill(-hx - 0.1, -1.6, -hz - 0.1, hx + 0.1, 0, hz + 0.1, (x, y, z) -> y > -0.25 && Math.abs(x) < hx - 0.4 && Math.abs(z) < hz - 0.4 ? DIRT : stones.at(x, y, z));
        lean.through().fill(-hx - 0.1, 0, -hz, hx + 0.1, f.ridge, hz, (x, y, z) -> {
            double under = f.top(x, z) - 0.4;
            if (y >= under) {
                return null;
            }
            // Stones that bulge, and boards that don't quite meet them.
            double rough = 0.16 * p.patch(x, y, z, 0.9);
            double side = hx - Math.abs(x);
            double back = hz - z;
            double front = z + hz;
            boolean low = y < 0.75 + 0.5 * p.patch(x, 3, z, 1.5);
            if (side < (low ? 0.5 : 0.3) + rough || back < (low ? 0.5 : 0.3) || front < (low ? FRONT : 0.36)) {
                return low ? stones.at(x, y, z) : boards.at(x, y + 0.12 * x, z);
            }
            return AIR;
        });
        // Boards shut it off right behind the hide: there is nothing to see in there, but they are what one sees past it.
        double from = -hz + FRONT + BEHIND;
        p.own().fill(-hx + 0.3, 0, from, hx - 0.3, f.eaves + 1.2, from + 0.25, (x, y, z) -> y < f.top(x, z) - 0.4 ? dark.at(x, y, z) : null);
        p.room(-hx, 0, -hz, hx, f.eaves + 0.5, hz);
    }

    /** Turf over boards, ragged along its edges, down to where one can reach it; stones on it where there is no turf to be had. */
    private static void roof(Work w, Pen p, Frame f, Dice d) {
        boolean green = Stuff.green(w.spot.layer());
        VoxelType[] rock = Stuff.rock(w.spot.layer());
        Paint boards = w.stuff.sound(Way.Z);
        Paint beams = w.stuff.beams();
        double out = 0.45;
        long grain = d.next();
        p.own().fill(-f.hx - 0.7, 0, -f.hz - out - 0.2, f.hx + 0.7, f.ridge + 0.8, f.hz + 0.5, (x, y, z) -> {
            double lumps = Dice.patch(grain, x * 0.9, 0, z * 0.9);
            double top = f.top(x, Math.clamp(z, -f.hz, f.hz)) + (green ? 0.1 + 0.4 * lumps : 0.05);
            double from = f.top(x, Math.clamp(z, -f.hz, f.hz)) - 0.42;
            double ragged = 0.3 * Dice.patch(grain + 1, x * 1.7, 0, z * 1.7);
            if (y < from || y >= top || z < -f.hz - out + ragged || Math.abs(x) > f.hx + 0.62 - ragged) {
                return null;
            }
            if (y < from + 0.25) {
                return boards.at(x, y, z);
            }
            if (!green) {
                return y > top - 0.3 && lumps > 0.62 ? rock[1] : boards.at(x + 7, y, z);
            }
            double bare = Dice.patch(grain + 2, x * 0.7, 0, z * 0.7);
            return z < -f.hz - out + ragged + 0.25 || bare > 0.74 ? DIRT : bare > 0.4 ? MOSS : GRASS;
        });
        // The ends of the ridge pole and of two more look out of the front.
        for (int k = -1; k <= 1; k++) {
            double x = k * f.hx * 0.62;
            double y = f.top(x, -f.hz) - 0.42;
            p.own().beam(x, y, -f.hz - out - d.between(0.05, 0.3), x, y, -f.hz + 0.6, 0.2, beams);
        }
        if (!green) {
            // Stones keep the boards down.
            for (int k = 0; k < 7; k++) {
                double x = d.between(-0.9, 0.9) * f.hx;
                double z = d.between(-0.9, 0.9) * f.hz;
                Parts.stone(p.at(x, f.top(x, z) + 0.05, z).turned(d.unit() * 6), d.between(0.25, 0.45), d, Paint.of(rock[k % 2]));
            }
        }
    }

    /** Two posts that have given way to one side, a lintel that has cracked, and a stone to step on. */
    private static void doorway(Work w, Pen p, Pen lean, Frame f, Dice d) {
        Paint beams = w.stuff.beams();
        double z = -f.hz;
        double x = f.door;
        p.through().fill(x - HALF, 0, z - 0.3, x + HALF, TALL, z + FRONT + BEHIND, AIR);
        Pen o = p.own();
        double tip = d.between(0.05, 0.16) * d.sign();
        for (int side = -1; side <= 1; side += 2) {
            double foot = x + side * (HALF + 0.14);
            o.beam(foot, -0.4, z + 0.1, foot + Math.max(0, tip * side) * side, TALL + 0.2, z + 0.1, 0.2, beams);
        }
        double slope = d.between(-0.12, 0.12);
        o.beam(x - HALF - 0.45, TALL + 0.24 - slope, z + 0.1, x + HALF + 0.45, TALL + 0.24 + slope, z + 0.1, 0.2, beams);
        p.fill(x - 0.7, -0.25, z - 0.7, x + 0.6, 0, z, Paint.of(Stuff.rock(w.spot.layer())[0]).in((a, b, c) -> Math.hypot(a - x + 0.05, 1.3 * (c - z)) < 0.8));
    }

    /** Earth and stones that came down against its sides and its back, till it looks like part of the slope. */
    private static void banks(Work w, Pen p, Frame f, Dice d) {
        VoxelType drift = Stuff.drift(w.spot.layer());
        VoxelType[] rock = Stuff.rock(w.spot.layer());
        boolean green = Stuff.green(w.spot.layer());
        long grain = d.next();
        Paint earth = (x, deep, z) -> green && deep < 0.25 && Dice.patch(grain, x, 0, z) > 0.45 ? MOSS : Dice.patch(grain + 1, 2 * x, deep, 2 * z) > 0.7 ? rock[1] : drift;
        for (int side = -1; side <= 1; side += 2) {
            for (int k = 0; k < 3; k++) {
                double z = f.hz * (-0.55 + 0.75 * k) + d.between(-0.3, 0.3);
                p.heap(side * (f.hx + d.between(0.1, 0.5)), z, d.between(1, 1.6), d.between(0.5, 0.9) + 0.25 * k, earth);
            }
        }
        p.heap(d.between(-0.8, 0.8), f.hz + 0.4, 1.9, d.between(1.1, 1.6), earth);
        p.heap(d.between(-1.6, 1.6), f.hz + 0.6, 1.5, d.between(0.7, 1.3), earth);
        Parts.rubble(w, p, d.sign() * f.hx, -f.hz - 0.4, 1.7, 7, Paint.of(rock[0]));
        if (d.chance(0.6)) {
            int side = f.door > 0 ? -1 : 1;
            Parts.woodstack(w, p.at(side * (f.hx + 0.2), Camps.zero(p.ground(side * (f.hx + 0.2), -f.hz - 0.7)), -f.hz - 0.9), 1.1, 2);
        }
    }

    // ------------------------------------------------------------------ inside

    /** Half as wide and as deep as the room is, and how high to its eaves and its ridge. */
    private static final double WIDE = 4.5;
    private static final double DEEP = 3.5;
    private static final double EAVES = 2.6;
    private static final double RIDGE = 4.4;
    /** Where the chest is that was always there: beside the bed, its back to the wall, as {@code play} puts it in. */
    static final double CHEST_X = -0.6;
    static final double CHEST_IN = 2 * DEEP - 0.5 - FRONT / 2;

    static boolean room(Work w) {
        Pen p = w.pen(w.spot.x(), w.spot.y(), w.spot.z(), w.spot.facing());
        Dice d = w.dice.fork(20);
        cave(w, p, d);
        frame(w, p, d);
        gap(w, p);
        hearth(w, p, d);
        lived(w, p, d);
        w.refuge(p, Good.ROOF, -WIDE, 0, -DEEP, WIDE, RIDGE, DEEP);
        w.body(p, WIDE, RIDGE, DEEP);
        w.moving(p, Works.HIDE, 0, 0, -DEEP + FRONT / 2, 0, 0);
        w.door(p, 0, 0, -DEEP - 1);
        w.sealed = true;
        return true;
    }

    /** How high the roof is at so far from the middle, on its underside: it has sunk a little on one side. */
    private static double under(double x, double z) {
        double sag = 0.22 * (1 - Math.pow(x / WIDE, 2)) + 0.08 * Math.sin(1.3 * x + 0.6);
        return EAVES + (RIDGE - EAVES) * (1 - Math.abs(z) / DEEP) - sag;
    }

    /** The room itself, with a floor of boards, walls of stones and logs, and boards for a roof. All round it there is rock and nothing else. */
    private static void cave(Work w, Pen p, Dice d) {
        Paint stones = w.stuff.stones();
        Paint boards = w.stuff.sound(Way.X);
        Paint roof = w.stuff.sound(Way.X);
        long grain = d.next();
        p.through().fill(-WIDE - 0.5, -0.5, -DEEP - 0.5, WIDE + 0.5, RIDGE + 0.6, DEEP + 0.5, (x, y, z) -> {
            boolean in = Math.abs(x) < WIDE && Math.abs(z) < DEEP;
            if (y < 0) {
                return in && y >= -0.25 ? boards.at(x, y, z) : TIMBER;
            }
            double top = under(x, z);
            if (y >= top) {
                return y < top + 0.5 ? roof.at(x + 30, y, z) : null;
            }
            double rough = 0.2 * Dice.patch(grain, x * 1.4, y * 1.4, z * 1.4);
            double wall = Math.min(WIDE - Math.abs(x), DEEP - Math.abs(z));
            boolean low = y < 0.8 + 0.45 * Dice.patch(grain + 1, x * 0.6, 0, z * 0.6);
            if (in && wall >= (low ? 0.12 + rough : 0)) {
                return AIR;
            }
            return low ? stones.at(x, y, z) : logs(w, x, y, z);
        });
        p.room(-WIDE, 0, -DEEP, WIDE, EAVES, DEEP);
    }

    /** Logs on one another, earth and clay stuffed in between: nothing green is left in there, and nothing green comes in. */
    private static VoxelType logs(Work w, double x, double y, double z) {
        double at = (y + 0.02 * x) / 0.5;
        int log = (int) Math.floor(at);
        return at - log > 0.55 ? Dice.speck(w.spot.hash(), (int) Math.floor(4 * x), log, (int) Math.floor(4 * z)) < 0.7 ? DIRT : OCHRE
                : Dice.speck(w.spot.hash() + 1, log, (int) Math.floor((x + z) / 2.5), 0) < 0.6 ? DEADWOOD : BARK;
    }

    /** Posts along the walls, beams across from one to the other, and a pole along the ridge. */
    private static void frame(Work w, Pen p, Dice d) {
        Paint beams = w.stuff.beams();
        Pen o = p.own();
        for (int k = 0; k < 4; k++) {
            double x = -WIDE + 0.15 + (2 * WIDE - 0.3) * k / 3 + (k == 0 || k == 3 ? 0 : d.between(-0.25, 0.25));
            for (int side = -1; side <= 1; side += 2) {
                double foot = side * (DEEP - 0.12);
                o.beam(x + d.between(-0.08, 0.08), 0, foot, x, EAVES + 0.1, foot, 0.2, beams);
                o.beam(x, under(x, DEEP) - 0.05, side * DEEP, x, under(x, 0) - 0.08, 0, 0.16, beams);
            }
            if (k == 1 || k == 2) {
                o.beam(x, EAVES + 0.02, -DEEP, x, EAVES - 0.1, DEEP, 0.2, beams);
            }
        }
        for (double x = -WIDE; x < WIDE; x += 0.25) {
            o.fill(x, under(x, 0) - 0.25, -0.13, x + 0.25, under(x, 0) + 0.1, 0.13, beams);
        }
    }

    /** The doorway, and a bit of dark behind the hide, as deep as one gets before one is outside. */
    private static void gap(Work w, Pen p) {
        Paint beams = w.stuff.beams();
        double z = -DEEP;
        // The front's outer face is where the outside's is, half a block of wall on this side of it.
        p.through().fill(-1.1, -0.25, z - 1.75, 1.1, TALL + 0.6, z, BASALT);
        p.through().fill(-HALF, 0, z - 1.5, HALF, TALL, z + 0.6, AIR);
        p.through().fill(-1.1, 0, z, 1.1, TALL + 0.6, z + FRONT, (x, y, c) -> Math.abs(x) < HALF && y < TALL ? AIR : y > TALL || Math.abs(x) < HALF + 0.3 ? beams.at(x, y, c) : null);
        p.through().fill(-HALF, -0.25, z - 1.5, HALF, 0, z + FRONT, w.stuff.sound(Way.X));
    }

    /** A fireplace of stones against one end, its chimney going up through the roof to nowhere. */
    private static void hearth(Work w, Pen p, Dice d) {
        Paint stones = w.stuff.stones();
        Pen q = p.at(WIDE, 0, 0.3).backed(1);
        q.own().fill(-1.15, 0, -0.95, 1.15, 5, 0.2, (x, y, z) -> {
            double half = y < 1.5 ? 1.15 : Math.max(0.55, 1.15 - 0.55 * (y - 1.5));
            double out = y < 1.5 ? -0.95 : Math.min(-0.45, -0.95 + 0.4 * (y - 1.5));
            if (Math.abs(x) > half + 0.1 * p.patch(x, y, z, 0.7) || z < out || y > under(0.99 * WIDE, x + 0.3) + 0.3) {
                return null;
            }
            double arch = 1.05 - 0.45 * x * x;
            return Math.abs(x) < 0.7 && y < arch && z < -0.1 ? AIR : stones.at(x, y, z);
        });
        q.own().fill(-1.3, 1.25, -1.05, 1.3, 1.5, 0, w.stuff.beams());
        q.own().fill(-1.25, 0, -1.5, 1.25, 0.1, -0.95, stones);
        // The fire.
        q.own().fill(-0.55, 0, -0.75, 0.55, 0.25, -0.1, (x, y, z) -> p.speck(x, 0, z) < 0.45 ? LAMP : p.speck(x, 1, z) < 0.5 ? BASALT : SHALE);
        q.own().beam(-0.5, 0.3, -0.35, 0.45, 0.4, -0.5, 0.16, Paint.of(BARK));
        q.own().beam(-0.3, 0.3, -0.6, 0.3, 0.45, -0.2, 0.16, Paint.of(BASALT));
        q.own().dot(0, 0.6, -0.45, LAMP);
        w.fire(q, 0, 0.7, -0.9, 20);
        Parts.woodstack(w, q.at(-1.95, 0, -1), 1.1, 3);
        // A pot, and a few things on the shelf over the fire.
        Parts.bucket(w, q.at(1.6, 0, -0.55));
        for (int k = 0; k < 5; k++) {
            VoxelType[] of = {TILE, STEM, IRON, GLASS, TILE};
            double x = -1 + 0.5 * k + d.between(-0.1, 0.1);
            q.own().fill(x, 1.5, -0.98, x + 0.25, k % 2 == 0 ? 1.75 : 2, -0.73, of[k]);
        }
    }

    /** What there is to live with: a bed, a table under a lamp, and walls left free for what somebody brings. */
    private static void lived(Work w, Pen p, Dice d) {
        Parts.bunk(w, p.at(-WIDE + 0.7, 0, DEEP - 2.4), false);
        Parts.table(w, p.at(0.3, 0, -0.4).turned(0.12), 1.5, 1);
        Parts.stool(w, p.at(-0.2, 0, -0.85).turned(0.4));
        Parts.stool(w, p.at(1.5, 0, 0.2).turned(-0.3));
        Parts.candles(w, p.at(0.4, 0.75, 0.2), 3);
        // From the ridge, over the table, where nobody walks into it.
        double over = under(0.4, 0) - 0.25;
        Parts.chain(w, p, 0.4, over, -0.05, 0.9);
        Parts.lamp(w, p.at(0.4, over - 1.7, -0.05));
        // A mat, worn through where one comes in.
        p.fill(-0.9, 0, -DEEP + 0.8, 0.9, 0.1, -DEEP + 2.2, w.stuff.cloth(WICKER));
        Parts.tool(w, p.at(1.5, 0, -DEEP + 0.55).turned(Math.PI));
        Parts.coil(w, p.at(2.3, 0, -DEEP + 0.7));
    }
}
