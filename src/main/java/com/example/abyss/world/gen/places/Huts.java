package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.places.Place.Good;
import com.example.abyss.world.gen.places.Place.Pose;
import com.example.abyss.world.gen.places.Place.Role;
import com.example.abyss.world.gen.places.Story.Ending;
import com.example.abyss.world.gen.places.Story.Maker;
import com.example.abyss.world.gen.places.Stuff.Way;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;

import static com.example.abyss.world.voxel.VoxelType.*;

/** Houses of posts and boards: a town delver's hut, and the way stations of the companies, on footings of stone. */
final class Huts {

    private Huts() {
    }

    /**
     * How a house is laid out: its middle is the frame's, its floor at y = 0, its front looks out of the frame.
     *
     * @param hx     half its width along the front, and half its depth
     * @param high   from its floor to its eaves
     * @param pitch  how much its roof rises for each block back from the eaves
     * @param stone  on a footing of stone right round, instead of posts
     * @param skin   what the roof is covered with
     * @param porch  how far a roof on posts reaches out over the way in, 0 for none
     * @param door   where the door is along the front
     * @param chimney at which end there is a fireplace: -1 left, 1 right, 0 for a stove or nothing
     */
    record Plan(double hx, double hz, double high, double pitch, boolean stone, VoxelType skin, double porch, double door, int chimney) {
    }

    static boolean hut(Work w) {
        Dice d = w.dice.fork(10);
        boolean company = w.story.maker() == Maker.COMPANY;
        double wide = d.between(4.25, company ? 6 : 5.25);
        double deep = d.between(3.75, company ? 4.75 : 4.25);
        double porch = d.chance(0.5) ? d.between(1.25, 1.75) : 0;
        Work.Site s = w.level(wide + 0.5, deep + porch + 0.5, 4.5, 15, 2.25, 0.7);
        if (s == null) {
            return false;
        }
        // On the Cloud Floor the roots lift one end of whatever stands there.
        double tip = w.story.wreck() * 0.12 + (w.spot.layer() == Layer.CLOUD_FLOOR ? 0.2 : 0.06) * w.story.old();
        Pen p = w.pen(s.x(), s.y() + 0.25, s.z(), s.facing()).at(0, 0, porch / 2).leaning(tip * d.between(-1, 1), tip * d.between(-1, 1));
        VoxelType skin = company ? (d.chance(0.7) ? SLATE : PLANK) : d.chance(0.6) ? PLANK : THATCH;
        double hx = wide / 2;
        house(w, p, new Plan(hx, deep / 2, company ? 3 : 2.75, d.between(0.65, 1), company, skin, porch, d.between(-hx + 1.1, hx - 1.1),
                company && d.chance(0.6) ? d.sign() : 0), d);
        w.body(p, hx, 3, deep / 2);
        return true;
    }

    /** Two or three rooms in a row, bunks in one and stores in the other: where a company kept what it needed for going deeper. */
    static boolean station(Work w) {
        Dice d = w.dice.fork(10);
        double hx = d.between(3.1, 3.7);
        double hz = d.between(2.3, 2.7);
        double sx = d.between(1.9, 2.4);
        double sz = d.between(1.8, hz - 0.2);
        Work.Site s = w.level(2 * hx + 2 * sx + 0.5, 2 * hz + 2, 4.5, 18, 3, 0.7);
        if (s == null) {
            return false;
        }
        int side = d.sign();
        double tip = (w.spot.layer() == Layer.CLOUD_FLOOR ? 0.12 : 0.04) * w.story.old();
        Pen p = w.pen(s.x(), s.y() + 0.25, s.z(), s.facing()).at(-side * sx, 0, 0.7).leaning(tip * d.between(-1, 1), tip * d.between(-1, 1));
        // The store first: its front stands back from the hall's, and one wall is the hall's own.
        Pen store = p.at(side * (hx + sx - 0.25), 0, hz - sz);
        boxes(w, store, new Plan(sx, sz, 2.35, d.between(0.5, 0.7), true, SLATE, 0, d.between(-sx + 1, sx - 1), 0), d.fork(1));
        house(w, p.grained(3), new Plan(hx, hz, 2.75, d.between(0.7, 0.95), true, SLATE, d.between(1.4, 1.9), -side * d.between(0.2, hx - 1.2), -side), d.fork(2));
        w.body(p, hx, 3.2, hz);
        yard(w, p.at(0, 0, -hz - 2.4), d);
        return true;
    }

    /** The shell of a house and all that belongs in it. */
    static void house(Work w, Pen p, Plan h, Dice d) {
        shell(w, p, h, d);
        w.main(p, -h.hx + 0.25, 0, -h.hz + 0.25, h.hx - 0.25, h.high, h.hz - 0.25);
        furnish(w, p, h, d);
        w.doorway(p, h.door, 0, -h.hz);
    }

    /** A store: a shell with crates, barrels and shelves. */
    private static void boxes(Work w, Pen p, Plan h, Dice d) {
        shell(w, p, h, d);
        double back = h.hz - 0.3;
        Parts.shelves(w, p.at(0, 0, back - 0.5), 2 * h.hx - 0.9, 3);
        double far = h.door > 0 ? -1 : 1;
        Parts.barrel(w, p.at(far * (h.hx - 0.85), 0, -0.4).turned(d.between(-0.3, 0.3)));
        if (d.chance(0.7)) {
            Parts.crate(w, p.at(-far * (h.hx - 0.9), 0, 0).turned(d.between(-0.3, 0.3)), 1);
        }
        if (w.story.ending() == Ending.ROBBED) {
            Parts.litter(w, p, h.hx - 0.4, h.hz - 0.4, 12);
        }
        p.way(h.door - 0.5, 0.25, -h.hz - 1, h.door + 0.5, 2.25, -h.hz + 1);
    }

    // ------------------------------------------------------------------ the shell

    private static void shell(Work w, Pen p, Plan h, Dice d) {
        double hx = h.hx;
        double hz = h.hz;
        double high = h.high;
        Stuff stuff = w.stuff;
        Paint beams = stuff.beams();
        if (h.stone) {
            Paint stones = stuff.stones();
            for (double x = -hx; x < hx; x += 0.25) {
                footing(p, x, -hz, stones);
                footing(p, x, hz - 0.5, stones);
            }
            for (double z = -hz + 0.5; z < hz - 0.5; z += 0.25) {
                footing(p, -hx, z, stones);
                footing(p, hx - 0.5, z, stones);
            }
        } else {
            for (int k = 0; k < 6; k++) {
                Parts.post(w, p, (k % 3 - 1) * (hx - 0.25), k < 3 ? -hz + 0.25 : hz - 0.25, 0, 5, 0.5);
            }
        }
        // The floor, on its sills; whatever ground stood higher was dug out.
        p.fill(-hx, -0.5, -hz, hx, -0.25, hz, (x, y, z) -> Math.abs(z) > hz - 0.5 || Math.abs(x) > hx - 0.5 || Math.abs(z) < 0.25 ? beams.at(x, y, z) : null);
        p.fill(-hx, -0.25, -hz, hx, 0, hz, stuff.boards(Way.Z, Way.X, 99));
        p.through().fill(-hx + 0.25, 0, -hz + 0.25, hx - 0.25, high, hz - 0.25, AIR);
        p.room(-hx, 0, -hz, hx, high, hz);
        walls(w, p, h, d);
        porch(w, p, h, d);
        gable(w, p.at(0, high, 0), h, d);
        // A step up to the door, or a few.
        double out = h.porch > 0 ? h.porch : 0;
        double g = p.ground(h.door, -hz - out - 0.4, 0.5, 4);
        if (!Double.isNaN(g) && g < -0.3) {
            int n = (int) Math.ceil(-g / 0.5);
            for (int k = 0; k < n; k++) {
                double top = -0.25 - k * 0.5;
                p.fill(h.door - 0.75, top - 1.2, -hz - out - 0.5 * (k + 1), h.door + 0.75, top, -hz - out - 0.5 * k, h.stone ? stuff.stones() : stuff.sound(Way.Z));
            }
        }
        w.refuge(p, Good.ROOF, -hx, 0, -hz, hx, high, hz);
    }

    private static void walls(Work w, Pen p, Plan h, Dice d) {
        double hx = h.hx;
        double hz = h.hz;
        double high = h.high;
        Stuff stuff = w.stuff;
        Paint beams = stuff.beams();
        double door = h.door;
        double pane = door > 0 ? door - d.between(1.6, 2.4) : door + d.between(1.6, 2.4);
        boolean window = Math.abs(pane) < hx - 0.75;
        int look = h.chimney == 0 ? d.sign() : -h.chimney;
        // Boards laid upright in the town's; the companies laid theirs over one another, on stone to the knee.
        double base = h.stone ? 0.75 : 0;
        Paint stones = stuff.stones();
        Way course = h.stone ? Way.Y : Way.X;
        Paint front = h.stone ? stuff.boards(Way.Y, Way.X, 2 * hx) : stuff.boards(Way.X, Way.Y, high);
        Paint sides = h.stone ? stuff.boards(Way.Y, Way.Z, 2 * hz) : stuff.boards(Way.Z, Way.Y, high);
        Paint.Shape doorway = (x, y, z) -> Math.abs(x - door) < 0.625 && y < 2.25;
        Paint.Shape opening = (x, y, z) -> window && Math.abs(x - pane) < 0.5 && y > 1 && y < 1.9;
        p.fill(-hx, 0, -hz, hx, high, -hz + 0.25, (x, y, z) -> doorway.has(x, y, z) || opening.has(x, y, z) ? null : y < base ? stones.at(x, y, z) : front.at(x + (course == Way.Y ? hx : 0), y, z));
        p.grained(1).fill(-hx, 0, hz - 0.25, hx, high, hz, (x, y, z) -> y < base ? stones.at(x, y, z) : front.at(x + 40, y + (course == Way.Y ? 20 : 0), z));
        for (int k = 0; k < 2; k++) {
            int side = k == 0 ? -1 : 1;
            double x = k == 0 ? -hx : hx - 0.25;
            int shift = 20 * (k + 1);
            p.fill(x, 0, -hz + 0.25, x + 0.25, high, hz - 0.25, (a, y, z) -> side == look && Math.abs(z) < 0.45 && y > 1 && y < 1.9 ? null
                    : y < base ? stones.at(a, y, z) : course == Way.Y ? sides.at(a, y + shift, z + hz) : sides.at(a, y, z + shift));
        }
        // The frame, standing when the boards are gone.
        Pen o = p.own();
        for (int k = 0; k < 4; k++) {
            double x = (k & 1) == 0 ? -hx : hx - 0.5;
            double z = k < 2 ? -hz : hz - 0.5;
            boolean broken = d.chance(0.25 * w.story.wreck());
            o.fill(x, 0, z, x + 0.5, broken ? high * d.between(0.2, 0.7) : high, z + 0.5, beams);
        }
        for (int k = 0; k < 2; k++) {
            double z = k == 0 ? -hz : hz - 0.25;
            o.fill(-hx, high - 0.25, z, hx, high, z + 0.25, beams);
            double x = k == 0 ? -hx : hx - 0.25;
            o.fill(x, high - 0.25, -hz, x + 0.25, high, hz, beams);
            // Braces, on the gable ends.
            double at = k == 0 ? -hx - 0.06 : hx + 0.06;
            for (int j = -1; j <= 1; j += 2) {
                o.line(at, h.stone ? 0.9 : 0.4, j * (hz - 0.35), at, high - 0.2, j * (hz - 1.35), 0, beams);
            }
        }
        for (int k = 0; k < 2; k++) {
            double x = door + (k == 0 ? -0.875 : 0.625);
            o.fill(x, 0, -hz, x + 0.25, 2.5, -hz + 0.25, beams);
        }
        o.fill(door - 0.875, 2.25, -hz, door + 0.875, 2.5, -hz + 0.25, beams);
        if (window) {
            frame(w, o, pane, -hz, d, 1);
        }
        frame(w, o.at(look * hx, 0, 0).looking(look), 0, 0, d, 2);
        // The door hangs open, or lies in the room, or is long gone.
        double t = d.unit() + 0.4 * w.story.old();
        if (w.story.kept() || t < 0.62) {
            // On the outside of its post, so that it isn't in the way.
            double a = d.between(1.55, 2.4);
            p.at(door - 0.875, 0, -hz).turned(-a).fill(0, 0, 0, 1.2, 2.2, 0.25, (x, y, z) -> Math.abs(y - 0.5) < 0.13 || Math.abs(y - 1.8) < 0.13 ? beams.at(x, y, z) : stuff.sound(Way.X).at(x, y, z));
        } else if (t < 1) {
            p.at(door, 0, -hz + 0.6).turned(d.between(-0.5, 0.5)).fill(-0.6, 0, 0, 0.6, 0.25, 2.2, stuff.sound(Way.X));
        }
    }

    /** The posts and sill of a window in a wall whose outside is at {@code z}, with what is left of its shutters. */
    private static void frame(Work w, Pen o, double x, double z, Dice d, int which) {
        Paint beams = w.stuff.beams();
        o.fill(x - 0.75, 0.75, z, x + 0.75, 1, z + 0.25, beams);
        o.fill(x - 0.75, 1.9, z, x + 0.75, 2.15, z + 0.25, beams);
        o.fill(x - 0.75, 1, z, x - 0.5, 1.9, z + 0.25, beams);
        o.fill(x + 0.5, 1, z, x + 0.75, 1.9, z + 0.25, beams);
        Paint boards = w.stuff.sound(Way.X);
        for (int k = -1; k <= 1; k += 2) {
            if (d.chance(0.8 - 0.6 * w.story.old())) {
                // Folded back against the wall, or hanging by one hinge.
                boolean loose = !w.story.kept() && d.chance(0.3 + 0.4 * w.story.old());
                Pen s = o.at(x + k * 0.75, loose ? 1.85 : 1.95, z - 0.2);
                (loose ? s.leaning(k * d.between(0.25, 0.6), 0) : s).fill(k < 0 ? -0.6 : 0, -1, 0, k < 0 ? 0 : 0.6, 0, 0.25, (a, y, c) -> boards.at(a + which * 9, y, c));
            }
        }
    }

    /** A block's worth of wall from the floor down to the ground. */
    private static void footing(Pen p, double x, double z, Paint stones) {
        double g = p.at(0, -0.25, 0).ground(x + 0.12, z + 0.25, 0.3, 5);
        if (!Double.isNaN(g)) {
            p.fill(x, g - 0.75, z, x + 0.25, 0, z + 0.5, stones);
        }
    }

    static void porch(Work w, Pen p, Plan h, Dice d) {
        if (h.porch <= 0) {
            return;
        }
        double out = -h.hz - h.porch;
        Paint beams = w.stuff.beams();
        p.fill(-h.hx, -0.25, out, h.hx, 0, -h.hz, w.stuff.boards(Way.X, Way.Z, 99));
        p.fill(-h.hx, -0.5, out, h.hx, -0.25, out + 0.25, beams);
        boolean down = d.chance(0.35 * w.story.old() + 0.4 * w.story.wreck());
        int n = h.hx > 2.6 ? 4 : 3;
        for (int k = 0; k < n; k++) {
            double x = -h.hx + 0.125 + (2 * h.hx - 0.25) * k / (n - 1);
            if (Math.abs(x - h.door) < 0.75) {
                x = h.door + (x < h.door ? -0.9 : 0.9);
            }
            Parts.post(w, p, x, out + 0.125, 0, 5, 0.25);
            if (!down || k == 0 || k == n - 1 && d.chance(0.5)) {
                p.fill(x - 0.125, 0, out, x + 0.125, h.high - 0.35, out + 0.25, beams);
            }
        }
        // Its roof: one slope, from under the eaves; when a post went it came down on that side.
        double drop = down ? h.high - 0.7 : 0;
        double[] a = {-h.hx - 0.3, h.high - 0.1, -h.hz};
        double[] b = {h.hx + 0.3, h.high - 0.1, -h.hz};
        double[] c = {h.hx + 0.3, h.high - 0.4 - (h.door < 0 ? drop : 0), out - 0.3};
        double[] e = {-h.hx - 0.3, h.high - 0.4 - (h.door < 0 ? 0 : drop), out - 0.3};
        p.line(-h.hx, h.high - 0.4 - (h.door < 0 ? 0 : drop), out + 0.12, h.hx, h.high - 0.4 - (h.door < 0 ? drop : 0), out + 0.12, 0, beams);
        p.sheet(a, b, c, e, 0.05 * w.story.old(), w.stuff.roofing(h.skin == SLATE ? PLANK : h.skin));
        if (d.chance(0.6)) {
            double x = h.door > 0 ? -h.hx + 1 : h.hx - 1;
            Parts.bench(w, p.at(x, 0, -h.hz - 0.6), 1.5);
        }
    }

    /** A gable roof, its ridge the long way, its eaves at y = 0: rafters, and what is left of the skin, sagging where it is old. */
    static void gable(Work w, Pen p, Plan h, Dice d) {
        double hx = h.hx;
        double hz = h.hz;
        double pitch = h.pitch;
        double over = 0.6;
        double thick = 0.25 * Math.sqrt(1 + pitch * pitch) + 0.05;
        double sag = 0.75 * Math.max(0, w.story.old() - 0.15) * d.between(0.4, 1);
        Paint cover = w.stuff.roofing(h.skin);
        Paint beams = w.stuff.beams();
        Pen o = p.own();
        java.util.function.DoubleUnaryOperator low = x -> sag * Math.max(0, 1 - x * x / (hx * hx));
        int n = (int) Math.round(2 * hx / 1.2);
        for (int k = 0; k <= n; k++) {
            double x = -hx + 0.125 + (2 * hx - 0.25) * k / n;
            if (k > 0 && k < n && d.chance(0.35 * w.story.wreck() + 0.2 * w.story.old())) {
                continue;
            }
            for (int side = -1; side <= 1; side += 2) {
                o.line(x, -over * pitch + 0.1, side * (hz + over), x, hz * pitch + 0.1 - low.applyAsDouble(x), 0, 0, beams);
            }
        }
        for (double x = -hx - 0.3; x < hx + 0.3; x += 0.2) {
            o.dot(x, hz * pitch + 0.1 - low.applyAsDouble(x), 0, beams.at(x, 0, 0));
        }
        double top = hz * pitch + 0.25;
        VoxelType patch = d.chance(0.5) && h.skin != CANVAS ? CANVAS : h.skin;
        double px = d.between(-0.6, 0.6) * hx;
        double pz = d.between(0.3, 0.7) * hz * d.sign();
        p.fill(-hx - over, -over * pitch, -hz - over, hx + over, top + thick + 0.1, hz + over, (x, y, z) -> {
            double t = 1 - Math.abs(z) / hz;
            double at = (hz - Math.abs(z)) * pitch + 0.25 - low.applyAsDouble(x) * Math.max(0, t);
            // Laid in courses: each a finger's breadth over the next one down.
            double step = h.skin == THATCH ? 0.08 * Math.abs(Math.IEEEremainder(z, 1)) : 0;
            if (y < at || y >= at + thick + step) {
                return null;
            }
            if (patch == CANVAS && Math.abs(x - px) < 0.9 && Math.abs(z - pz) < 0.7) {
                return w.story.old() > 0.5 && p.speck(x, 0, z) < 0.5 ? null : CANVAS;
            }
            return cover.at(x, z, z > 0 ? 7 : 0);
        });
        for (int k = 0; k < 2; k++) {
            double x = k == 0 ? -hx : hx - 0.25;
            int shift = 60 + 20 * k;
            Paint end = w.stuff.boards(Way.Z, Way.Y, 9);
            p.fill(x, 0, -hz, x + 0.25, top, hz, (a, y, z) -> y < (hz - Math.abs(z)) * pitch + 0.2 ? end.at(a, y, z + shift) : null);
        }
        p.room(-hx, 0, -hz, hx, hz * pitch * 0.5, hz);
        if (h.chimney != 0) {
            chimney(w, p, h, d, top);
        }
        if (w.story.old() > 0.35 || w.story.wreck() > 0.4) {
            // What came off lies below, in the room and round it.
            Parts.boards(w, p.at(0, -h.high + 0.1, 0), 0, 0, hx, 2 + d.below(4));
        }
    }

    /** A stack of stones up the outside of one end, a fireplace at its foot inside. */
    private static void chimney(Work w, Pen p, Plan h, Dice d, double top) {
        int side = h.chimney;
        double x = side * (h.hx + 0.35);
        Paint stones = w.stuff.stones();
        double g = p.at(0, -h.high, 0).ground(x + side * 0.4, 0, 1, 6);
        double from = Double.isNaN(g) ? -h.high - 1 : g - h.high - 0.5;
        double up = top + 0.9 - (w.story.old() > 0.4 ? d.between(0, 1.6) : 0);
        Pen o = p.own();
        o.fill(x - 0.625, from, -0.75, x + 0.625, -h.high + 2, 0.75, stones);
        o.fill(x - 0.5, -h.high + 2, -0.5, x + 0.5, up, 0.5, (a, y, z) -> Math.abs(a - x) < 0.25 && Math.abs(z) < 0.25 ? AIR : stones.at(a, y, z));
        // The fireplace, open to the room.
        double inner = side * (h.hx - 0.25);
        double lo = Math.min(inner - side * 0.25, x + side * 0.12);
        double hi = Math.max(inner - side * 0.25, x + side * 0.12);
        o.fill(lo, -h.high, -0.5, hi, -h.high + 1.25, 0.5, AIR);
        o.fill(lo, -h.high, -0.5, hi, -h.high + 0.25, 0.5, (a, y, z) -> w.story.kept() && p.speck(a, 0, z) < 0.6 ? LAMP : p.speck(a, 1, z) < 0.5 ? BASALT : SHALE);
        o.fill(Math.min(inner, inner - side * 0.25), -h.high + 1.25, -0.9, Math.max(inner, inner - side * 0.25), -h.high + 1.5, 0.9, w.stuff.beams());
    }

    // ------------------------------------------------------------------ what is in it

    /** A bit of wall that something can stand against: its middle there, which way the wall is, and how wide it is free. */
    private record Stand(double x, double z, double turn, double wide) {
        Pen at(Pen p, double deep) {
            return p.at(x, 0, z).turned(turn).at(0, 0, -deep);
        }
    }

    private static void furnish(Work w, Pen p, Plan h, Dice d) {
        double ix = h.hx - 0.3;
        double iz = h.hz - 0.3;
        boolean waited = w.story.ending() == Ending.WAITED;
        boolean robbed = w.story.ending() == Ending.ROBBED;
        int away = h.door > 0 ? -1 : 1;
        // Stands along the walls, the best for a bed first: far from the door.
        List<Stand> stands = new ArrayList<>();
        stands.add(new Stand(away * (ix - 1.1), iz, 0, 2.2));
        stands.add(new Stand(-away * (ix - 1.1), iz, 0, 2.2));
        if (h.hx > 3) {
            stands.add(new Stand(0, iz, 0, 1.6));
        }
        if (h.chimney != -1) {
            stands.add(new Stand(-ix, away < 0 ? -0.2 : 0.1, Math.PI / 2, 1.6));
        }
        if (h.chimney != 1) {
            stands.add(new Stand(ix, away > 0 ? -0.2 : 0.1, -Math.PI / 2, 1.6));
        }
        stands.add(new Stand(away * (ix - 0.7), -iz, Math.PI, 1.2));
        // The bed lies along the back wall.
        Pen bed = p.at(away * (ix - 2.05), 0, iz - 0.5).backed(away);
        boolean two = h.stone && d.chance(0.6);
        Parts.bunk(w, bed.at(0, 0, 0.05), two);
        stands.removeFirst();
        if (waited) {
            if (d.chance(0.5)) {
                w.dead(bed, 0, two ? 0.5 : 0.75, 1.05, 0, Pose.BACK);
            } else {
                Stand s = stands.get(d.below(Math.min(2, stands.size())));
                stands.remove(s);
                w.dead(s.at(p, 0.35), 0, 0, 0, 0, Pose.SAT);
                Parts.candles(w, s.at(p, 0.6).at(0.8, 0, 0), 5);
            }
            Parts.tally(w, p.at(-away * 0.8, 0, h.hz - 0.5), 20 + d.below(60), h.stone ? PLASTER : TIMBER);
        }
        for (int k = 0; k < 4 && !stands.isEmpty(); k++) {
            Stand s = stands.remove(d.below(Math.min(3, stands.size())));
            Pen at = s.at(p, 0);
            switch (k) {
                case 0 -> {
                    if (d.chance(0.55)) {
                        Pen box = at.at(d.between(-0.2, 0.2), 0, -0.8).turned(d.between(-0.12, 0.12));
                        if (robbed && d.chance(0.5)) {
                            box = box.at(0, 0.4, 0.3).leaning(Math.PI / 2 * d.sign(), 0).at(0, -0.4, -0.3);
                        }
                        Parts.chest(w, box);
                    } else {
                        Parts.shelves(w, at.at(0, 0, -0.5), Math.min(2, s.wide), 3);
                    }
                }
                case 1 -> {
                    if (h.chimney == 0 && (d.chance(0.6) || h.stone)) {
                        Parts.stove(w, at.at(0, 0, -0.75), h.high + (h.hz - Math.abs(s.z)) * h.pitch + 0.9);
                    } else {
                        Parts.barrel(w, at.at(0, 0, -1.05));
                    }
                }
                case 2 -> {
                    Pen t = at.at(0, 0, -1.05);
                    if (robbed && d.chance(0.6)) {
                        t.at(0, 0.6, 0.5).leaning(Math.PI / 2 * d.sign(), 0).at(0, -0.4, -0.5).fill(-0.7, 0.5, 0, 0.7, 0.75, 1, w.stuff.sound(Way.Z));
                    } else {
                        Parts.table(w, t, 1.4, 1);
                        Parts.stool(w, t.at(d.between(-0.4, 0.4), 0, -0.45));
                        if (d.chance(0.6)) {
                            w.loose(t, d.chance(0.5) ? Role.LIGHT : Role.STUFF, 0.2, 0.75, 0.5);
                        } else {
                            Parts.candles(w, t.at(0, 0.75, 0.5), 2);
                        }
                    }
                }
                default -> {
                    if (d.chance(0.5)) {
                        Parts.sacks(w, at.at(0, 0, -1), 2);
                    } else {
                        Parts.tool(w, at.at(0, 0, -0.6));
                        Parts.coil(w, at.at(0.8, 0, -0.6));
                    }
                }
            }
        }
        if (robbed) {
            Parts.litter(w, p, ix, iz, 14);
            stash(w, p, h, d);
        }
        // Firewood under the eaves outside.
        if (d.chance(0.6)) {
            int side = h.chimney == 0 ? d.sign() : -h.chimney;
            Pen o = p.at(side * (h.hx + 0.1), 0, 0.4).looking(side);
            double g = o.ground(0, -0.6, 1, 5);
            if (!Double.isNaN(g) && Math.abs(o.ground(-0.8, -0.6, 1, 5) - g) < 0.6 && Math.abs(o.ground(0.8, -0.6, 1, 5) - g) < 0.6) {
                Parts.woodstack(w, o.at(0, g, -1.1), 2, 3);
            }
        }
    }

    /** What the thieves missed: a box under the floor, the board over it a little up. */
    private static void stash(Work w, Pen p, Plan h, Dice d) {
        if (!d.chance(0.45)) {
            return;
        }
        double x = d.between(-0.4, 0.4) * h.hx;
        double z = d.between(-0.2, 0.3) * h.hz;
        p.through().fill(x - 0.75, -1, z - 0.5, x + 0.75, 0, z + 0.5, (a, y, c) -> y < -0.75 || Math.abs(a - x) > 0.5 || Math.abs(c - z) > 0.25 ? w.stuff.beams().at(a, y, c) : AIR);
        p.own().fill(x - 0.45, -0.75, z - 0.25, x + 0.45, -0.3, z + 0.25, (a, y, c) -> Math.abs(Math.abs(a - x) - 0.25) < 0.13 ? IRON : BARK);
        p.at(x - 0.6, 0, z).leaning(-0.3, 0).fill(0, 0, -0.25, 1.4, 0.25, 0.25, w.stuff.sound(Way.Z));
        w.stash(p, x, -0.5, z, 0.9, 0.5, 0.5);
    }

    /** What stands about before a station: a post with a hook, a trough, a barrel. */
    private static void yard(Work w, Pen p, Dice d) {
        double x = d.between(1.5, 3) * d.sign();
        double g = p.ground(x, 0);
        if (!Double.isNaN(g)) {
            Parts.bucket(w, p.at(x, g, 0));
            Parts.coil(w, p.at(x + 1, Camps.zero(p.ground(x + 1, 0.3)), 0.3));
        }
        double y = p.ground(-x, -0.5);
        if (!Double.isNaN(y)) {
            Pen q = p.at(-x, y, -0.5).leaning(0.25 * w.story.old() * d.between(-1, 1), 0);
            q.fill(-0.125, -0.75, -0.125, 0.125, 3, 0.125, w.stuff.beams());
            q.fill(0.125, 2.6, -0.125, 0.9, 2.85, 0.125, w.stuff.beams());
            q.line(0.1, 2, 0, 0.7, 2.6, 0, 0, w.stuff.beams());
            if (w.story.old() < 0.7) {
                Lodges.hung(w, q, 0.75, 2.6, 0, 0.5);
            }
        }
    }
}
