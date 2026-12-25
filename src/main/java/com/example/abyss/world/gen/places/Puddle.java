package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.places.Place.Role;
import com.example.abyss.world.gen.places.Place.Works;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * A puddle one block wide that is as deep as a lake: whoever steps in sinks into a pool that is somewhere else ({@link Elsewhere}), with the hole they came by
 * as a spot of light over them. What fell in lies at the bottom.
 */
final class Puddle {

    /** How deep the hole is that one sees from outside, in blocks, and how far down the one inside goes before it opens out. */
    static final int HOLE = 5;
    private static final int NECK = 3;
    /** Half as wide as the pool is at most, and how deep from the top of its water. */
    private static final double WIDE = 21;
    private static final double DEEP = 34;

    private Puddle() {
    }

    // ------------------------------------------------------------------ outside

    static boolean outside(Work w) {
        Dice d = w.dice.fork(10);
        Work.Site s = w.level(3.5, 3.5, 3, 14, 1, 0.7);
        if (s == null) {
            return false;
        }
        int bx = (int) Math.floor(s.x());
        int bz = (int) Math.floor(s.z());
        // As high as the lowest of the ground round it, so that nothing holds water up.
        double low = Double.MAX_VALUE;
        for (int k = 0; k < 9; k++) {
            double g = w.on.floor(bx + k % 3 - 0.5, bz + k / 3 - 0.5, s.y() + 0.1, 1, 2);
            low = Double.isNaN(g) ? -1e9 : Math.min(low, g);
        }
        int top = (int) Math.floor(low);
        if (!holds(w, bx, top, bz)) {
            return false;
        }
        Pen p = Pen.at(w.on, d.next(), bx + 0.5, top, bz + 0.5, w.spot.facing());
        Pen square = Pen.at(w.on, p.grain, bx + 0.5, top, bz + 0.5, 0);
        banks(w, p, d);
        // Down to where it is too dark to see that it ends.
        square.blocks(-0.5, -HOLE - 1, -0.5, 0.5, -HOLE, 0.5, Paint.of(BASALT));
        square.blocks(-0.5, -HOLE, -0.5, 0.5, 0, 0.5, Paint.of(WATER));
        square.through().fill(-0.5, 0, -0.5, 0.5, 3, 0.5, AIR);
        square.way(-0.75, 0, -0.75, 0.75, 2.25, 0.75);
        w.moving(square, Works.DEEP, 0, 0, 0, 0, (Integer) w.spot.of());
        // One walks up to it, and not into it, to see whether one can.
        w.door(p, 0, 0, -1.5);
        w.body(p, 2, 1, 2);
        w.reclaim = 0.5;
        return true;
    }

    /** Whether there is solid ground round the hole and under it, all the way down. */
    private static boolean holds(Work w, int bx, int top, int bz) {
        for (int y = top - HOLE - 2; y < top; y++) {
            for (int k = 0; k < 9; k++) {
                if (!w.on.bare(4 * (bx + k % 3 - 1) + 2, 4 * y + 2, 4 * (bz + k / 3 - 1) + 2)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The ground round it, dark and slimy where it splashes, with stones and moss up to the edge, so that nobody sees how square a hole it is. */
    private static void banks(Work w, Pen p, Dice d) {
        boolean green = Stuff.green(w.spot.layer());
        VoxelType[] rock = Stuff.rock(w.spot.layer());
        VoxelType wet = rock[0] == COBBLE || rock[0] == WINDSTONE ? SHALE : BASALT;
        long grain = d.next();
        for (int cz = -11; cz <= 11; cz++) {
            for (int cx = -11; cx <= 11; cx++) {
                double x = cx / 4.0 + 0.1;
                double z = cz / 4.0 + 0.1;
                double r = Math.hypot(x, z) + 0.9 * Dice.patch(grain, x * 0.8, 0, z * 0.8);
                double g = p.ground(x, z, 1.2, 1);
                if (Double.isNaN(g) || r > 2.6) {
                    continue;
                }
                double h = Dice.patch(grain + 1, x * 1.1, 0, z * 1.1);
                VoxelType of = green && h > 0.5 ? MOSS : h > 0.33 ? wet : null;
                if (of != null) {
                    p.through().dot(x, g - 0.1, z, of);
                }
                if (green && of == MOSS && r < 1.9 && Dice.patch(grain + 2, x * 2, 0, z * 2) > 0.62) {
                    p.dot(x, g + 0.1, z, MOSS);
                }
            }
        }
        for (int k = 0; k < 8; k++) {
            double a = d.unit() * 2 * Math.PI;
            double r = d.between(0.95, 2.3);
            double g = p.ground(r * Math.cos(a), r * Math.sin(a), 1, 1);
            if (!Double.isNaN(g)) {
                Parts.stone(p.at(r * Math.cos(a), g, r * Math.sin(a)).turned(d.unit() * 6), d.between(0.16, 0.42), d, Paint.of(d.chance(0.5) ? wet : rock[0]));
            }
        }
    }

    // ------------------------------------------------------------------ inside

    /**
     * The pool: a cave full of water in the shape rain left it, wide below and drawn together to a hole at its top. It is drawn in whole blocks, like all water,
     * and square to the world, as the hole one falls through is.
     */
    static boolean pool(Work w) {
        Dice d = w.dice.fork(30);
        Pen p = Pen.at(w.on, d.next(), w.spot.x(), w.spot.y(), w.spot.z(), 0);
        long grain = d.next();
        VoxelType silt = Stuff.drift(w.spot.layer());
        VoxelType[] rock = Stuff.rock(w.spot.layer());
        double lean = d.unit() * 2 * Math.PI;
        // Water below its floor's height is silt, some of it stones.
        p.blocks(-WIDE - 5, -DEEP - 4, -WIDE - 5, WIDE + 5, -NECK, WIDE + 5, (x, y, z) -> {
            if (Math.hypot(x, z) > side(grain, lean, x, y, z)) {
                return null;
            }
            double floor = floor(grain, x, z);
            if (y >= floor) {
                return WATER;
            }
            return y < floor - 2 ? null : Dice.patch(grain + 9, x / 3, 0, z / 3) > 0.66 ? rock[1] : silt;
        });
        p.blocks(-0.5, -NECK - 3, -0.5, 0.5, 0, 0.5, Paint.of(WATER));
        // It widens downwards, more to one side, so that the light falls on its walls and one sees from far below where it is.
        p.blocks(-6, -NECK - 4, -6, 6, -2, 6, (x, y, z) -> {
            double deep = -2 - y;
            double from = Math.hypot(x - 0.55 * deep * Math.cos(lean), z - 0.55 * deep * Math.sin(lean));
            return from < 0.45 + 0.8 * deep + 1.7 * (Dice.patch(grain + 4, x * 0.6, y * 0.6, z * 0.6) - 0.35) ? WATER : null;
        });
        // What one sees of the world outside from down there: a spot of light, and nothing in it.
        p.through().fill(-0.5, 0, -0.5, 0.5, 2, 0.5, AIR);
        p.through().fill(-0.5, 2, -0.5, 0.5, 2.25, 0.5, CORE);
        boulders(p, d, grain, rock);
        boat(w, p, d, grain);
        for (int k = 0; k < 7; k++) {
            double a = lean + k * 2.4 + d.between(-0.4, 0.4);
            double r = d.between(0.1, 0.62) * WIDE;
            double x = r * Math.cos(a);
            double z = r * Math.sin(a);
            Role role = k == 0 ? Role.PRIZE : k == 1 ? Role.LIGHT : k < 4 ? Role.TOOL : Role.STUFF;
            w.loose(p, role, x, Camps.zero(p.at(0, floor(grain, x, z), 0).ground(x, z, 4, 4)) + floor(grain, x, z), z);
        }
        w.moving(p, Works.DEEP, 0, 0, 0, 0, (Integer) w.spot.of());
        w.door(p, 0, 0, 0);
        w.sealed = true;
        return true;
    }

    /** How far out the pool's wall is that way, at a height: like a flask, with folds in it. */
    private static double side(long grain, double lean, double x, double y, double z) {
        double down = Math.clamp((-y - NECK) / (DEEP - NECK), 0.0, 1.0);
        double wide = WIDE * (down < 0.45 ? 0.07 + 0.93 * Math.sin(down / 0.45 * Math.PI / 2) : 1 - 0.35 * Math.pow((down - 0.45) / 0.55, 2));
        double a = Math.atan2(z, x);
        double folds = 1 + 0.13 * Math.cos(2 * (a - lean)) - 0.06 * Math.cos(3 * (a + lean));
        return wide * folds + (Dice.patch(grain + 1, x / 5, y / 5, z / 5) - 0.5) * 7 * Math.min(1, down * 4);
    }

    /** How high its floor is: a hollow with mounds in it. */
    private static double floor(long grain, double x, double z) {
        double r = Math.hypot(x, z) / WIDE;
        return -DEEP + 5 * r * r + 4.5 * (Dice.patch(grain + 2, x / 8, 0, z / 8) - 0.4) + 1.5 * (Dice.patch(grain + 3, x / 3, 0, z / 3) - 0.5);
    }

    /** What came off its walls. */
    private static void boulders(Pen p, Dice d, long grain, VoxelType[] rock) {
        for (int k = 0; k < 9; k++) {
            double a = d.unit() * 2 * Math.PI;
            double r = WIDE * d.between(0.35, 0.8);
            double x = r * Math.cos(a);
            double z = r * Math.sin(a);
            double size = d.between(1.1, 2.6);
            double y = floor(grain, x, z);
            long own = d.next();
            VoxelType of = rock[k % 2];
            p.blocks(x - size - 1, y - 2, z - size - 1, x + size + 1, y + size + 1, z + size + 1, (px, py, pz) ->
                    Math.hypot(Math.hypot(px - x, pz - z), 1.3 * (py - y)) < size * (0.7 + 0.6 * Dice.patch(own, px / 2, py / 2, pz / 2)) ? of : null);
        }
    }

    /** A small boat on its side, half in the silt. Nobody could say how it got in. */
    private static void boat(Work w, Pen p, Dice d, long grain) {
        double a = d.unit() * 2 * Math.PI;
        double x = 7 * Math.cos(a);
        double z = 7 * Math.sin(a);
        Pen q = p.at(x, floor(grain, x, z) + 0.4, z).turned(d.unit() * 6).leaning(d.sign() * 0.5, 0.12);
        Paint boards = w.stuff.sound(Stuff.Way.Y);
        q.fill(-1.2, -0.3, -2.8, 1.2, 1.2, 2.8, (px, py, pz) -> {
            double t = Math.abs(pz) / 2.8;
            double half = 1.15 * Math.sqrt(Math.max(0, 1 - t * t)) * (0.65 + 0.35 * Math.min(1, (py + 0.3) / 0.9));
            double keel = 0.35 * t * t - 0.3;
            if (Math.abs(px) > half || py < keel) {
                return null;
            }
            boolean bench = Math.abs(Math.abs(pz) - 0.9) < 0.2 && py > 0.55 && py < 0.8;
            return Math.abs(px) > half - 0.27 || py < keel + 0.27 || bench ? (p.speck(px, py, pz) < 0.12 ? null : boards.at(px, py, pz)) : null;
        });
    }
}
