package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.places.Place.Good;
import com.example.abyss.world.gen.places.Place.Pose;
import com.example.abyss.world.gen.places.Place.Role;
import com.example.abyss.world.gen.places.Story.Ending;
import com.example.abyss.world.gen.places.Story.Maker;
import com.example.abyss.world.gen.places.Stuff.Way;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.AIR;
import static com.example.abyss.world.voxel.VoxelType.OCHRE;
import static com.example.abyss.world.voxel.VoxelType.STEM;

/** What somebody dug into the wall at the back of a cave: after something that lay in the rock, to lay their dead in, or for reasons nobody knows any more. */
final class Digs {

    private Digs() {
    }

    // ------------------------------------------------------------------ after something in the rock

    /** Up to the cap over a gallery, and half as wide as one is at its floor. */
    private static final double HEAD = 2.5;
    private static final double SIDE = 1.2;

    /**
     * A gallery dug by hand after something that lay in the rock, round one bend, shored with timber. At its end is the hollow where that lay, or what came down
     * before anybody got so far. What they dug out lies before it.
     */
    static boolean digging(Work w) {
        Dice d = w.dice.fork(10);
        double one = d.between(3.4, 5);
        Pen f = Cells.face(w, d, 1.2, HEAD + 0.4, one + 1);
        if (f == null) {
            return false;
        }
        int way = d.sign();
        double two = d.between(4.2, 6.5);
        Pen g = f.at(0, 0, one - 0.2).turned(way * d.between(0.45, 0.95));
        if (!rock(w, g, SIDE + 0.9, HEAD + 0.8, 1.6, two + 1.6)) {
            g = f.at(0, 0, one - 0.2).turned(-way * d.between(0.45, 0.95));
            if (!rock(w, g, SIDE + 0.9, HEAD + 0.8, 1.6, two + 1.6)) {
                return false;
            }
        }
        return dug(w, d, f, g, one, two);
    }

    private static boolean dug(Work w, Dice d, Pen f, Pen g, double one, double two) {
        double wreck = w.story.wreck() + 0.4 * Math.max(0, w.story.old() - 0.5);
        gallery(f, -0.6, one + 0.7);
        gallery(g, -0.7, two);
        boolean fell = w.story.ending() == Ending.CRUSHED || d.chance(0.3 * wreck);
        shored(w, f, d, 0.1, one - 1.1, false, wreck);
        shored(w, g, d, 1.3, two - 0.5, fell, wreck);
        f.way(-0.5, 0.25, -3.5, 0.5, 2.1, one);
        g.way(-0.5, 0.25, -0.5, 0.5, 2.1, two - 2.6);
        // A pocket at the bend, for what they needed there.
        int side = d.sign();
        Pen pocket = f.at(0, 0, one * 0.55);
        if (rock(w, pocket.at(side * 2.1, 0, 0), 1, 2.2, -0.8, 1)) {
            pocket.through().fill(Math.min(0.5 * side, 2.7 * side), 0, -0.75, Math.max(0.5 * side, 2.7 * side), 2, 0.75, (x, y, z) -> y > 2 - 0.4 * pocket.patch(x, y, z, 0.7) ? null : AIR);
            Pen q = pocket.at(side * 1.95, 0, 0).backed(side).at(0, 0, -0.55);
            if (d.chance(0.5)) {
                Parts.crate(w, q, 1);
            } else {
                Parts.barrel(w, q);
            }
        }
        if (fell) {
            // It came down on them, and nobody dug any further.
            double at = two - d.between(1.2, 2);
            Paint fallen = w.stuff.wreckage(0.15);
            g.fill(-SIDE - 0.3, 0, at, SIDE + 0.3, HEAD + 0.5, two + 1, (x, y, z) -> y < (z - at) * 1.7 + 1.1 * g.patch(x, 0, z, 0.7) ? fallen.at(x, y, z) : null);
            g.beam(-0.8, 0.2, at - 0.7, 0.5, 1.9, at + 0.6, 0.18, w.stuff.beams());
            double h = Camps.zero(g.ground(0.15, at - 1, 0.6, 0.6));
            w.dead(g, 0.15, h, at - 0.9, d.between(-0.3, 0.3), Pose.SIDE);
            Parts.crate(w, g.at(-0.35, 0, at - 2.4), 0.9);
        } else {
            // Round, and worn smooth by whatever lay in it.
            double r = d.between(1.1, 1.5);
            Pen q = g.at(0, 1.1, two + 0.5);
            q.through().fill(-r - 0.3, -r, -r, r + 0.3, r + 0.3, r + 0.3, (x, y, z) -> {
                double at = Math.sqrt(x * x + y * y + z * z);
                return at < r ? AIR : at < r + 0.26 && z > -0.3 ? OCHRE : null;
            });
            if (d.chance(0.55)) {
                Parts.chest(w, g.at(0, 0, two - 1.4).turned(d.between(-0.25, 0.25)));
            } else {
                Parts.crate(w, g.at(0.1, 0, two - 1.3).turned(d.between(-0.25, 0.25)), 1);
            }
            if (w.story.ending() == Ending.WAITED) {
                w.dead(f, 0.3, Camps.zero(f.ground(0.3, one - 1, 0.5, 0.5)), one - 0.9, 0, Pose.SAT);
            }
        }
        Parts.tool(w, f.at(SIDE - 0.25, 0, 0.9).backed(1));
        spoil(w, f, d);
        w.doorway(f, 0, 0, 0);
        w.main(g, -SIDE, 0, 0.3, SIDE, HEAD - 0.3, two - (fell ? 2.4 : 0));
        w.refuge(g, Good.ROOF, -SIDE, 0, 0.3, SIDE, HEAD - 0.3, two - (fell ? 2.4 : 0));
        f.room(-SIDE, 0, 0, SIDE, HEAD, one);
        g.room(-SIDE, 0, 0, SIDE, HEAD, two);
        w.body(f.at(0, 0, -1), 1.6, 2.4, 1.2);
        return true;
    }

    /** Whether there is only rock in a box of a frame that is as wide to both sides. */
    static boolean rock(Work w, Pen p, double hx, double high, double z0, double z1) {
        int n = 0;
        int rock = 0;
        for (double z = z0; z <= z1; z += 0.8) {
            for (double x = -hx; x <= hx + 0.01; x += hx / 2) {
                for (double y = -0.5; y <= high; y += 0.9) {
                    double[] m = p.world(x, y, z);
                    n++;
                    rock += w.on.bare(Canvas.cube(m[0]), Canvas.cube(m[1]), Canvas.cube(m[2])) ? 1 : 0;
                }
            }
        }
        return rock >= 0.96 * n;
    }

    /** Dug with picks: narrower at its top, no two hand's breadths of it alike. */
    private static void gallery(Pen p, double from, double to) {
        p.through().fill(-SIDE - 0.3, 0, from, SIDE + 0.3, HEAD + 0.4, to, (x, y, z) -> {
            double rough = 0.3 * p.patch(x, y, z, 0.9);
            return Math.abs(x) > SIDE + 0.25 - 0.16 * y - rough || y > HEAD + 0.3 - rough - 0.15 * x * x ? null : AIR;
        });
    }

    /** Legs that lean in to each other under a cap every couple of steps, no two sets alike, and boards over them where the roof was bad. */
    private static void shored(Work w, Pen p, Dice d, double from, double to, boolean fell, double wreck) {
        Paint beams = w.stuff.beams();
        Paint boards = w.stuff.boards(Way.X, Way.Z, 2);
        double step = 0;
        for (double z = from; z < to; z += step) {
            step = d.between(1.3, 2);
            boolean down = d.chance(0.45 * wreck) || fell && z > to - 2.5;
            double sag = d.between(-0.12, 0.12);
            for (int k = -1; k <= 1; k += 2) {
                double high = down && d.chance(0.6) ? d.between(0.5, 1.6) : HEAD - 0.2;
                double in = 0.4 * high / HEAD;
                p.own().beam(k * (SIDE - 0.02), -0.2, z + d.between(-0.1, 0.1), k * (SIDE - in), high, z, 0.17, beams);
            }
            if (down) {
                p.beam(-0.75, HEAD - 0.3, z + 0.1, 0.8, 0.25, z + 0.4, 0.17, beams);
            } else {
                p.own().beam(-SIDE - 0.1, HEAD - 0.1 + sag, z, SIDE + 0.1, HEAD - 0.1 - sag, z, 0.17, beams);
            }
            if (d.chance(0.45)) {
                double wide = d.between(0.5, 1);
                double off = d.between(-0.3, 0.3);
                p.own().fill(off - wide, HEAD, z - 0.1, off + wide, HEAD + 0.25, z + step, boards);
            }
        }
    }

    /** What they dug out, in a heap that runs out into the cave, and the bench they broke it up on. */
    private static void spoil(Work w, Pen p, Dice d) {
        double side = d.sign();
        double x = side * d.between(2.4, 3.2);
        Paint stones = w.stuff.wreckage(0);
        p.heap(x * 1.15, -1.7, d.between(1.7, 2.3), d.between(0.9, 1.4), stones);
        p.heap(x * 1.1, -3.1, d.between(1, 1.6), d.between(0.4, 0.8), stones);
        double y = p.ground(-side * 1.9, -1.7, 0.8, 0.8);
        if (!Double.isNaN(y)) {
            Pen t = p.at(-side * 2.2, y, -1.9).turned(d.between(-0.4, 0.4));
            Parts.table(w, t, 1.5, 0.9);
            w.loose(t, d.chance(0.35) ? Role.PRIZE : d.chance(0.5) ? Role.TOOL : Role.LIGHT, 0.2, 0.75, 0.45);
            if (d.chance(0.6)) {
                Parts.bucket(w, t.at(1.4 * side, 0, 0.2));
            }
        }
    }

    // ------------------------------------------------------------------ to lay their dead in

    /**
     * Niches cut into the walls of a cave, one or two over each other, each as long as somebody is tall: some shut with stones laid one on another, some broken
     * open. Candle ends stand along their foot.
     */
    static boolean niches(Work w) {
        Dice d = w.dice.fork(10);
        Pen p = w.pen(w.spot.x(), w.spot.y(), w.spot.z(), w.spot.facing());
        Paint stones = w.stuff.stones();
        int made = 0;
        int dead = 0;
        boolean robbed = w.story.ending() == Ending.ROBBED;
        for (double a = 0.75 + d.between(0, 0.3); a < 2 * Math.PI - 0.7; ) {
            // Its back to that wall.
            Pen q = p.turned(Math.PI - a);
            double far = Cliffs.reach(q, 0, 1.3, 0, 0, 1, 10);
            if (far < 1.6 || far > 9.5) {
                a += 0.3;
                continue;
            }
            a += 2.75 / far;
            double floor = q.ground(0, far - 0.8, 1.6, 1.6);
            if (Double.isNaN(floor)) {
                continue;
            }
            Pen n = q.at(0, floor, far);
            for (int row = 0; row < 2; row++) {
                double y = 0.5 + 1.35 * row;
                if (!rock(w, n.at(0, y + 0.3, 0), 1.3, 1, 0.6, 1.5) || row == 1 && d.chance(0.35)) {
                    break;
                }
                double t = d.unit();
                n.through().fill(-1.05, y, -0.6, 1.05, y + 0.95, 1, (x, b, z) -> b - y > 0.95 - 0.25 * x * x ? null : AIR);
                made++;
                boolean shut = t < 0.42;
                double broken = shut ? robbed ? 0.7 : 0.25 : 1;
                double gap = d.between(-0.8, 0.8);
                Paint.Shape there = (x, b, z) -> Math.abs(x - gap) > 1.5 * broken * n.patch(x, b, 0, 0.6) + (shut ? 0 : 9);
                n.fill(-1.05, y, 0, 1.05, y + 0.95, 0.3, (x, b, z) -> there.has(x, b, z) ? stones.at(x, b, z) : null);
                if (!shut && dead < 3 && t < 0.8) {
                    w.dead(n, 0, y, 0.55, (d.chance(0.5) ? 1 : -1) * Math.PI / 2, Pose.BACK);
                    dead++;
                }
                if (d.chance(0.35)) {
                    n.dot(d.between(-0.8, 0.8), y + 0.05, 0.1, STEM);
                }
            }
            if (made > 0 && d.chance(0.3)) {
                Parts.pot(w, n.at(d.between(-0.6, 0.6), 0, -0.7));
            }
        }
        if (made < 3) {
            return false;
        }
        // In the middle, where whoever came for them sat.
        double y = Camps.zero(p.ground(0, 0.4, 0.6, 0.6));
        if (w.story.maker() == Maker.COMPANY) {
            p.at(0, y, 0).fill(-1.1, 0, 0, 1.1, 0.5, 0.75, stones);
        } else {
            Stones.cist(w, p.at(0, y, 0), stones);
        }
        Parts.candles(w, p.at(0.4, y, -0.7), 4 + d.below(5));
        if (robbed) {
            Parts.litter(w, p, 2, 2, 8);
        }
        w.door(p, 0, 0, -1.6);
        w.body(p, 1.4, 1.2, 1.2);
        w.refuge(p, Good.ROOF, -1.5, 0, -1.5, 1.5, 2, 1.5);
        return true;
    }

    // ------------------------------------------------------------------ nobody knows what for

    /** A round hall of the older people's in the rock, behind one of their rings: one steps in through its hole. */
    static boolean hall(Work w) {
        Dice d = w.dice.fork(10);
        double r = d.between(4.3, 5.4);
        double way = d.between(1.8, 2.8);
        Pen f = null;
        for (int t = 0; t < 3 && f == null; t++) {
            f = Cells.face(w, d.fork(t), r + 0.2, 5.4, way + 2 * r);
            r -= f == null ? 0.6 : 0;
        }
        if (f == null) {
            return false;
        }
        double ring = 2.65;
        double hole = 1.3;
        double off = 0.8;
        double up = off + hole;
        double at = 0.15;
        Pen p = f;
        // Room for the ring in the face of the rock, the way behind it, and the hall itself: a step deeper.
        p.through().fill(-ring - 0.2, 0, -1.5, ring + 0.2, up + ring + 0.2, at + 0.5, (x, y, z) -> Math.hypot(x, y - up) < ring + 0.15 ? AIR : null);
        p.through().fill(-1.4, 0, at, 1.4, 2.9, way + 1.2, (x, y, z) -> Math.hypot(x, (y - 1.3) * 0.85) < 1.38 ? AIR : null);
        Elders.disc(w, p.at(0, up, at), ring, 0.9, hole, off, 0, d.fork(7));
        double deep = 1;
        double radius = r;
        Pen h = p.at(0, -deep, way + r);
        h.through().fill(-r, 0, -r, r, 5.2, r, (x, y, z) -> {
            double q = Math.hypot(x, z) / radius;
            return q < 1 && y < 2.5 + 2.7 * Math.sqrt(1 - q * q) ? AIR : null;
        });
        Elders.round(w, h, r, d.fork(8), deep, true);
        w.door(p, 0, 0, -1.2);
        p.way(-0.5, 0.25, -1.5, 0.5, 2.25, way + 0.5);
        VoxelType[] rock = Stuff.rock(w.spot.layer());
        double side = d.sign();
        p.heap(side * 2.3, -1.4, 1.2, 0.7, (x, y, z) -> rock[0]);
        w.reclaim = 0.6;
        return true;
    }
}
