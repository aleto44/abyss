package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.places.Place.Pose;
import com.example.abyss.world.gen.places.Place.Role;
import com.example.abyss.world.gen.places.Story.Ending;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.*;

/** Where somebody stopped for a night or a season: tents round a fire, a sheet hung from a wall. */
final class Camps {

    private Camps() {
    }

    /** One to three tents facing a fire, what they had with them, and logs to sit on. */
    static boolean camp(Work w) {
        Dice d = w.dice.fork(10);
        Work.Site s = w.level(7, 7, 3.5, 15, 1.5, 0.9);
        if (s == null) {
            return false;
        }
        Pen p = w.pen(s.x(), s.y() - s.rough() / 2, s.z(), s.facing());
        w.door(p, 0, 0, -4);
        w.body(p, 3.5, 2.5, 3.5);
        p.way(-0.7, 0.3, -4.5, 0.7, 2.3, -1.6);
        int tents = 1 + d.below(3);
        double first = d.between(-0.9, -0.5) * (tents - 1) + (tents == 1 ? d.between(-0.6, 0.6) : 0);
        hearthAt(w, p, 0, -0.6);
        for (int k = 0; k < tents; k++) {
            double a = first + k * d.between(1.15, 1.35);
            double r = d.between(2.4, 3);
            Pen t = p.at(r * Math.sin(a), 0, -0.6 + r * Math.cos(a)).turned(-a + d.between(-0.2, 0.2));
            double g = t.ground(0, 1);
            if (Double.isNaN(g)) {
                continue;
            }
            double wreck = w.story.wreck() * d.between(0.4, 1.3) + 0.5 * Math.max(0, w.story.old() - 0.3);
            tent(w, t.at(0, g, 0).grained(k), d.between(2.5, 3), d.between(2.75, 3.3), 2.25, wreck, k);
            if (k == 0 && w.story.ending() == Ending.WAITED) {
                w.dead(t, 0, g + 0.25, 1.4, 0, d.chance(0.5) ? Pose.BACK : Pose.SIDE);
            }
        }
        // What they had, by the tents.
        double b = first - 0.75;
        thing(w, p, d, 3.1 * Math.sin(b), -0.6 + 3.1 * Math.cos(b), b);
        if (d.chance(0.45)) {
            b = first + tents * 1.25;
            thing(w, p, d, 3.3 * Math.sin(b), -0.6 + 3.3 * Math.cos(b), b);
        }
        // To sit on, round the front of the fire.
        for (int k = 0; k < 2; k++) {
            if (d.chance(0.7)) {
                double a = Math.PI + (k == 0 ? -1 : 1) * d.between(0.5, 1.1);
                Pen l = p.at(1.7 * Math.sin(a), 0, -0.6 + 1.7 * Math.cos(a)).turned(-a);
                double g = l.ground(0, 0);
                if (!Double.isNaN(g)) {
                    l.beam(-0.8, g + 0.2, 0, 0.8, g + 0.2, 0, 0.27, w.stuff.logs());
                }
            }
        }
        if (d.chance(0.6)) {
            pole(w, p, d.between(-3.4, -2.4) * d.sign(), d.between(-2.2, -1), 2.75);
        }
        leftLying(w, p, d);
        return true;
    }

    /** A sheet hung between two poles, or from a wall, with a bed and a fire under it. */
    static boolean leanTo(Work w) {
        Dice d = w.dice.fork(11);
        Work.Site s = w.level(4.5, 5, 3, 12, 1.25, 0.6);
        if (s == null) {
            return false;
        }
        Pen p = w.pen(s.x(), s.y() - s.rough() / 2, s.z(), s.facing());
        w.door(p, 0, 0, -3);
        w.body(p, 2, 2.5, 2);
        double wide = d.between(3, 4);
        double h = wide / 2;
        double fallen = w.story.wreck() * 1.2 + 0.5 * Math.max(0, w.story.old() - 0.35);
        double hl = 2.4 * (d.chance(fallen) ? 0.2 : 1);
        double hr = 2.4 * (hl < 1 || d.chance(fallen * 0.6) ? 0.35 : 1);
        double gl = zero(p.ground(-h, -0.75));
        double gr = zero(p.ground(h, -0.75));
        double bl = zero(p.ground(-h, 2));
        double br = zero(p.ground(h, 2));
        p.line(-h, gl - 0.3, -0.75, -h, gl + hl + 0.3, -0.75, 0, w.stuff.beams());
        p.line(h, gr - 0.3, -0.75, h, gr + hr + 0.3, -0.75, 0, w.stuff.beams());
        p.line(-h, gl + hl, -0.75, h, gr + hr, -0.75, 0.05, TIMBER);
        p.sheet(new double[]{-h, gl + hl, -0.75}, new double[]{h, gr + hr, -0.75}, new double[]{h, br + 0.1, 2}, new double[]{-h, bl + 0.1, 2}, 0.35, w.stuff.canvas());
        p.room(-h + 0.3, Math.max(gl, gr), -0.4, h - 0.3, Math.max(gl, gr) + 1.2, 1);
        for (int k = 0; k < 2; k++) {
            double x = k == 0 ? -h : h;
            double g = zero(p.ground(x * 1.3, -1.9));
            p.line(x, (k == 0 ? gl + hl : gr + hr), -0.75, x * 1.3, g, -1.9, 0.05, CANVAS);
        }
        double g = zero(p.ground(-0.5, 0.5));
        Pen bed = p.at(d.between(-0.6, 0), g, 0.2).turned(Math.PI / 2 * d.sign() + d.between(-0.2, 0.2));
        Parts.bedroll(w, bed.at(0, 0, -1));
        if (w.story.ending() == Ending.WAITED) {
            w.dead(bed, 0, 0.25, 0, 0, Pose.BACK);
        }
        hearthAt(w, p, d.between(-0.5, 0.5), -2.1);
        thing(w, p, d, h - 0.4, 0.4, d.between(-0.3, 0.3));
        leftLying(w, p, d);
        return true;
    }

    /** Somebody who died alone in a nook, with a ring of stones or a candle's end. */
    static boolean alone(Work w) {
        Dice d = w.dice.fork(12);
        // With something at their back if there is anything: looks for a wall close by.
        Pen p = null;
        double g = Double.NaN;
        for (int k = 0; k < 60 && p == null; k++) {
            double r = 10 * Math.sqrt(d.unit());
            double a = d.unit() * 2 * Math.PI;
            double x = w.spot.x() + r * Math.cos(a);
            double z = w.spot.z() + r * Math.sin(a);
            Work.Site s = w.look(x, z, d.unit() * 2 * Math.PI, 1.5, 2, 2, 0.75);
            if (s == null) {
                continue;
            }
            for (int t = 0; t < 12 && p == null; t++) {
                Pen q = w.pen(s.x(), s.y(), s.z(), s.facing() + t * Math.PI / 6);
                if (backed(q) && !Double.isNaN(q.ground(0, -1.4, 0.8, 0.8))) {
                    p = q;
                }
            }
            if (k > 40 && p == null) {
                p = w.pen(s.x(), s.y(), s.z(), s.facing());
            }
        }
        if (p == null) {
            return false;
        }
        w.door(p, 0, 0, -2);
        w.body(p, 1.2, 1.2, 1.2);
        p.way(-0.6, 0.3, -2.3, 0.6, 2, 0.4);
        boolean sat = backed(p);
        g = zero(p.ground(0, sat ? 0.35 : 0));
        w.dead(p, 0, g, sat ? 0.35 : 0.1, 0, sat ? Pose.SAT : d.chance(0.5) ? Pose.BACK : Pose.SIDE);
        switch (d.below(3)) {
            case 0 -> hearthAt(w, p, d.between(0.9, 1.4) * d.sign(), -1.1);
            case 1 -> Parts.candles(w, p.at(0.9 * d.sign(), 0, -0.2), 3 + d.below(5));
            default -> {
                Parts.candles(w, p.at(0.9 * d.sign(), 0, -0.2), 2);
                Parts.rubble(w, p, 0, -1.2, 1.6, 5, w.stuff.stones());
            }
        }
        if (d.chance(0.5)) {
            double x = d.between(0.9, 1.3) * d.sign();
            w.loose(p, Role.LIGHT, x, zero(p.ground(x, 0)), 0);
        }
        return true;
    }

    /**
     * Stores somebody meant to come back for: a box and what stood beside it, under a cloth held down with stones, and a pole to find them by. The first
     * ones shut theirs in between slabs, with a ring of stones round it.
     */
    static boolean cache(Work w) {
        Dice d = w.dice.fork(13);
        Work.Site s = w.level(2.75, 2.5, 2.5, 10, 0.8, 3.1);
        if (s == null) {
            return false;
        }
        Pen p = w.pen(s.x(), s.y() - s.rough() / 2, s.z(), s.facing());
        w.door(p, 0, 0, -2);
        w.body(p, 1.5, 1.4, 1.2);
        p.way(-0.7, 0.3, -2.3, 0.7, 2, -0.6);
        if (w.story.maker() == Story.Maker.FIRST) {
            cist(w, p, d);
            return true;
        }
        boolean robbed = w.story.ending() == Ending.ROBBED;
        double side = d.sign();
        Pen box = p.at(-0.65 * side, zero(p.ground(-0.65 * side, 0.4)), -0.1).turned(d.between(-0.15, 0.15));
        if (d.chance(0.3)) {
            Parts.chest(w, box);
        } else {
            Parts.crate(w, box, 1);
        }
        Pen beside = p.at(0.65 * side, zero(p.ground(0.65 * side, 0.4)), 0.05).turned(d.between(-0.25, 0.25));
        int what = d.below(3);
        if (what == 0) {
            Parts.barrel(w, beside);
        } else if (what == 1) {
            Parts.crate(w, beside, 1);
        } else {
            Parts.sacks(w, beside, 1);
        }
        Paint stones = w.stuff.stones();
        Paint cloth = w.stuff.canvas();
        double top = zero(p.ground(0, 0.5)) + (what == 0 ? 1.4 : 1.12);
        if (robbed) {
            // Pulled off and left in a heap.
            p.heap(2 * side, 0.3, 0.9, 0.5, (x, y, z) -> CANVAS);
            Parts.boards(w, p, 0, -0.8, 1.6, 3);
        } else {
            // Its front is thrown back over the rest: somebody took what they needed, and meant to shut it.
            p.sheet(new double[]{-1.3, top, 0.1}, new double[]{1.3, top, 0.1}, new double[]{1.3, top, 1.1}, new double[]{-1.3, top, 1.1}, 0.12, cloth);
            p.sheet(new double[]{-1.3, top, 1.1}, new double[]{1.3, top, 1.1}, new double[]{1.6, zero(p.ground(1.6, 1.6)) + 0.1, 1.6},
                    new double[]{-1.6, zero(p.ground(-1.6, 1.6)) + 0.1, 1.6}, 0.05, (x, y, z) -> cloth.at(x + 7, y, z));
            for (int k = -1; k <= 1; k += 2) {
                double foot = zero(p.ground(1.7 * k, 0.4)) + 0.1;
                double open = k == side ? 0.5 : 0.1;
                p.sheet(new double[]{1.3 * k, top, open}, new double[]{1.3 * k, top, 1.1}, new double[]{1.65 * k, foot, 1.5}, new double[]{1.65 * k, foot, open}, 0.05,
                        (x, y, z) -> cloth.at(x + 13, y, z));
            }
            Parts.stone(p.at(d.between(-0.6, 0.6), top + 0.1, 0.7).turned(d.unit() * 3), 0.25, d, stones);
        }
        double[][] held = {{-1.75, 1.1}, {1.75, 1.1}, {d.between(-0.5, 0.5), 1.8}, {-1.8, 0.3}, {1.8, 0.3}};
        for (double[] at : held) {
            double g = p.ground(at[0], at[1]);
            if (!Double.isNaN(g) && d.chance(0.8)) {
                Parts.stone(p.at(at[0], g, at[1]).turned(d.unit() * 3), d.between(0.25, 0.4), d, stones);
            }
        }
        double z = d.between(1.4, 2);
        if (d.chance(0.2 + 0.5 * w.story.old())) {
            // The pole has come down since.
            double g = zero(p.ground(-1.6 * side, z));
            p.line(-1.6 * side, g + 0.1, z, 1.1 * side, zero(p.ground(1.1 * side, z + 0.6)) + 0.1, z + 0.6, 0, w.stuff.beams());
        } else {
            pole(w, p, -1.9 * side, z - 0.4, d.between(2.4, 3.2));
        }
        if (robbed) {
            leftLying(w, p, d);
        }
        return true;
    }

    private static void cist(Work w, Pen p, Dice d) {
        Paint stones = w.stuff.stones();
        Pen q = p.at(0, zero(p.ground(0, 0.5)), 0).turned(d.between(-0.15, 0.15));
        q.fill(-0.75, -0.25, 0, 0.75, 0.75, 1, (x, y, z) -> Math.abs(x) < 0.5 && y > 0 && z > 0.25 && z < 0.75 ? AIR : stones.at(x, y, z));
        double aside = w.story.ending() == Ending.ROBBED ? 0.8 * d.sign() : 0;
        q.at(aside, 0.75, 0).turned(aside * 0.5).fill(-0.875, 0, -0.125, 0.875, 0.25, 1.125, stones);
        w.holder(q, Place.What.STONE_BOX, 0, 0.5, 0.5, 1.75, 1, 1.25, 0);
        int many = 7 + d.below(4);
        for (int k = 0; k < many; k++) {
            double a = 2 * Math.PI * (k + d.between(-0.25, 0.25)) / many;
            double r = d.between(1.65, 2);
            double x = r * Math.sin(a);
            double z = 0.5 + r * Math.cos(a);
            double g = p.ground(x, z);
            // They left a gap to come in by.
            if (!Double.isNaN(g) && (Math.abs(x) > 0.9 || z > 0)) {
                Parts.stone(p.at(x, g, z).turned(d.unit() * 3), d.between(0.28, 0.5), d, stones);
            }
        }
        // One on its end, to find it by.
        double x = d.between(-0.6, 0.6);
        double high = d.between(1.5, 2.3);
        double lean = 0.4 * w.story.old() * d.between(-1, 1);
        p.at(x, zero(p.ground(x, 2.2)), 2.2).turned(d.between(-0.3, 0.3)).leaning(lean, 0.5 * lean).fill(-0.5, -0.5, -0.25, 0.5, high, 0.25,
                (a, b, c) -> Math.abs(a) < 0.5 - 0.25 * Math.max(0, b) / high ? stones.at(a, b, c) : null);
    }

    /** Whether there is a wall or a trunk right behind, up to the shoulders. */
    private static boolean backed(Pen p) {
        for (double y = 0.4; y < 1.6; y += 0.4) {
            double[] a = p.world(0, y, 0.75);
            double[] b = p.world(0, y, 1.1);
            if (p.on.open(Canvas.cube(a[0]), Canvas.cube(a[1]), Canvas.cube(a[2])) && p.on.open(Canvas.cube(b[0]), Canvas.cube(b[1]), Canvas.cube(b[2]))) {
                return false;
            }
        }
        double[] c = p.world(0, 0.6, 0.2);
        return p.on.open(Canvas.cube(c[0]), Canvas.cube(c[1]), Canvas.cube(c[2]));
    }

    // ------------------------------------------------------------------ parts of them

    /**
     * A tent: two poles crossed at each end, one along the top, sailcloth over it, open at the front.
     *
     * @param fallen how likely an end of it has come down
     */
    static void tent(Work w, Pen p, double wide, double deep, double high, double fallen, int which) {
        Dice d = w.dice.fork(20 + which);
        double h = wide / 2;
        boolean front = d.chance(fallen);
        boolean back = d.chance(fallen * 0.7);
        double hf = front ? 0.3 : high;
        double hb = back ? 0.35 : high * d.between(0.85, 1);
        double aside = front || back ? d.between(-0.6, 0.6) : 0;
        double fl = zero(p.ground(-h, 0));
        double fr = zero(p.ground(h, 0));
        double bl = zero(p.ground(-h, deep));
        double br = zero(p.ground(h, deep));
        Paint poles = w.stuff.beams();
        Paint cloth = w.stuff.cloth(d.chance(0.15) ? CLOTH : CANVAS);
        Paint side = (x, y, z) -> cloth.at(x + which * 9, y, z);
        double[] ridge = {front ? aside : 0, hf, -0.1};
        double[] end = {back ? aside : 0, hb, deep + 0.1};
        if (!front) {
            p.line(-h, fl - 0.2, 0, 0.2, high + 0.35, 0, 0, poles);
            p.line(h, fr - 0.2, 0, -0.2, high + 0.35, 0, 0, poles);
        } else {
            // They lie where they fell.
            p.line(-h, fl + 0.1, -0.3, h * 0.8, fr + 0.15, -0.9, 0, poles);
        }
        if (!back) {
            p.line(-h, bl - 0.2, deep, 0.2, hb + 0.35, deep, 0, poles);
            p.line(h, br - 0.2, deep, -0.2, hb + 0.35, deep, 0, poles);
        }
        p.line(ridge[0], ridge[1], -0.35, end[0], end[1], deep + 0.35, 0.05, poles);
        double sag = front || back ? 0.1 : 0.12;
        p.sheet(ridge, end, new double[]{h, br + 0.1, deep + 0.1}, new double[]{h, fr + 0.1, -0.1}, sag, side);
        p.sheet(ridge, end, new double[]{-h, bl + 0.1, deep + 0.1}, new double[]{-h, fl + 0.1, -0.1}, sag, (x, y, z) -> side.at(x + 5, y, z));
        p.sheet(end, end, new double[]{h, br + 0.1, deep + 0.1}, new double[]{-h, bl + 0.1, deep + 0.1}, 0, (x, y, z) -> side.at(x + 11, y, z));
        // Ropes from both ends to pegs.
        for (int k = 0; k < 2; k++) {
            double z = k == 0 ? -1.4 : deep + 1.3;
            double g = p.ground(0, z);
            if (!Double.isNaN(g) && !(k == 0 ? front : back)) {
                p.line(0, k == 0 ? hf : hb, k == 0 ? -0.35 : deep + 0.35, 0, g, z, 0.05, CANVAS);
                p.dot(0, g + 0.1, z, IRON);
            }
        }
        if (!front && !back) {
            p.room(-h * 0.55, 0, 0.2, h * 0.55, high * 0.6, deep - 0.2);
        }
        if (!front && d.chance(0.8)) {
            Parts.bedroll(w, p.at(d.between(-0.25, 0.25), zero(p.ground(0, 1)), Math.max(0.5, deep - 2.4)));
        }
    }

    private static void hearthAt(Work w, Pen p, double x, double z) {
        double g = p.ground(x, z);
        if (!Double.isNaN(g)) {
            Parts.hearth(w, p.at(x, g, z), 0.75);
        }
    }

    /** A crate, a chest, a barrel or some sacks, standing on the ground there. */
    private static void thing(Work w, Pen p, Dice d, double x, double z, double angle) {
        double g = p.ground(x, z);
        if (Double.isNaN(g)) {
            return;
        }
        Pen q = p.at(x, g, z).turned(-angle + d.between(-0.4, 0.4)).at(0, 0, -0.4);
        double t = d.unit();
        boolean over = w.story.ending() == Ending.ROBBED && d.chance(0.6);
        if (over) {
            q = q.at(0, 0.5, 0.5).leaning(Math.PI / 2 * d.sign(), 0).at(0, -0.5, -0.5);
        }
        if (t < 0.4) {
            Parts.crate(w, q, 1);
        } else if (t < 0.65) {
            Parts.chest(w, q);
        } else if (t < 0.85) {
            Parts.barrel(w, q);
        } else {
            Parts.sacks(w, q, 2);
        }
    }

    /** A pole with a hook for a lamp, or with a rag on it. */
    private static void pole(Work w, Pen p, double x, double z, double high) {
        double g = p.ground(x, z);
        if (Double.isNaN(g)) {
            return;
        }
        Dice d = w.dice.fork(21);
        double lean = d.between(-0.1, 0.1) + 0.5 * w.story.old() * d.between(-1, 1);
        Pen q = p.at(x, g, z).leaning(lean, lean * 0.6);
        q.line(0, -0.4, 0, 0, high, 0, 0, w.stuff.beams());
        if (d.chance(0.5)) {
            q.line(0, high, 0, 0.6, high, 0, 0, w.stuff.beams());
            if (d.chance(0.7 - 0.5 * w.story.old())) {
                Lodges.hung(w, q, 0.6, high - 0.125, 0, 0);
            }
        } else {
            VoxelType colour = CLOTH;
            Paint rag = w.stuff.cloth(colour);
            q.fill(0.1, high - 0.9, -0.125, 1.3, high - 0.1, 0.125, (a, b, c) -> a > 0.9 - 0.3 * p.speck(0, b, 0) + 0.3 ? null : rag.at(a, b, c));
        }
    }

    /** Small things nobody picked up. */
    private static void leftLying(Work w, Pen p, Dice d) {
        double many = w.story.ending() == Ending.LEFT ? 0.3 : 0.7;
        for (int k = 0; k < 2; k++) {
            if (d.chance(many)) {
                double x = d.between(-2, 2);
                double z = d.between(-2.6, 1);
                double g = p.ground(x, z);
                if (!Double.isNaN(g)) {
                    w.loose(p, d.chance(0.35) ? Role.LIGHT : d.chance(0.5) ? Role.TOOL : Role.STUFF, x, g, z);
                }
            }
        }
    }

    static double zero(double g) {
        return Double.isNaN(g) ? 0 : g;
    }
}
