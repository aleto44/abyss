package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.places.Place.Good;
import com.example.abyss.world.gen.places.Place.Pose;
import com.example.abyss.world.gen.places.Place.Role;
import com.example.abyss.world.gen.places.Place.What;
import com.example.abyss.world.gen.places.Story.Ending;
import com.example.abyss.world.gen.places.Story.Maker;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.*;

/** What the first delvers put together from whatever stone lay there, without mortar: round huts, and heaps over their dead. Everybody since has made the heaps too. */
final class Stones {

    private Stones() {
    }

    // ------------------------------------------------------------------ round huts

    /** One to three round huts of stones laid flat, each course a little further in than the one under it, till they meet. */
    static boolean huts(Work w) {
        Dice d = w.dice.fork(10);
        int many = 1 + (d.chance(0.45) ? 1 : 0) + (d.chance(0.3) ? 1 : 0);
        double r = d.between(2.4, 2.9);
        Work.Site s = w.level(2 * r, 2 * r, 4, 15, 1.75, 0.8);
        if (s == null) {
            return false;
        }
        Pen p = w.pen(s.x(), s.y() - 0.25, s.z(), s.facing());
        w.body(p, r, 3, r);
        beehive(w, p, r, d.fork(1), true);
        double side = d.sign();
        for (int k = 1; k < many; k++) {
            // The others stand round the same yard.
            double a = side * (0.95 + 0.25 * d.unit()) * (k == 1 ? 1 : -1);
            double far = r * 2 + d.between(0.4, 1.4);
            double o = d.between(1.9, 2.5);
            double[] at = p.world(far * Math.sin(a), 0, far * (1 - Math.cos(a)) - 0.6);
            Work.Site t = w.look(at[0], at[2], s.facing() - a * 0.5, 2 * o, 2 * o, 3.5, 2.25);
            if (t != null) {
                beehive(w, w.pen(t.x(), t.y() - 0.25, t.z(), t.facing()).grained(k), o, d.fork(k + 1), false);
            }
        }
        if (d.chance(0.6)) {
            double x = d.between(1.5, 2.6) * d.sign();
            double g = p.ground(x, -r - 1.6);
            if (!Double.isNaN(g)) {
                Parts.hearth(w, p.at(x, g, -r - 1.6), 0.7);
            }
        }
        return true;
    }

    private static void beehive(Work w, Pen p, double r, Dice d, boolean first) {
        double high = r * d.between(1.25, 1.4);
        double thick = 0.75;
        Paint stones = w.stuff.stones();
        // How much of it has come down: whole for the few that didn't, else open to the sky with a gap on one side.
        double fallen = Math.clamp(w.story.wreck() * 0.7 + 1.3 * (w.story.old() - 0.72) + d.between(-0.25, 0.3), 0, 0.85);
        double gap = d.between(0.6, 2 * Math.PI - 0.6);
        double floor = Camps.zero(p.ground(0, 0));
        Pen q = p.at(0, floor, 0);
        q.through().fill(-r + thick, 0, -r + thick, r - thick, high, r - thick, (x, y, z) -> Math.hypot(x, z) < inner(r - thick, high, y) ? AIR : null);
        q.fill(-r, -1.5, -r, r, high + 0.3, r, (x, y, z) -> {
            double at = Math.hypot(x, z);
            double in = inner(r - thick, high, y);
            if (at < in || at > (y < 0 ? r : in + thick + 0.12 * q.speck(x, y, z)) || Math.abs(x) < 0.5 && y > 0 && y < 2.25 && z < 0) {
                return null;
            }
            double turn = Math.abs(Math.IEEEremainder(Math.atan2(x, -z) - gap, 2 * Math.PI)) / Math.PI;
            double keeps = high * (1.12 - fallen * (1.35 - turn) * (0.65 + 0.7 * q.patch(x, 0, z, 0.9)));
            return y > keeps ? null : stones.at(x, y, z);
        });
        // The lintel, one long stone.
        q.own().fill(-0.875, 2.25, -r - 0.1, 0.875, 2.5, -r + 0.9, stones);
        q.room(-r + thick, 0, -r + thick, r - thick, high * 0.7, r - thick);
        if (first) {
            w.main(q, 0.7 * (thick - r), 0, 0.7 * (thick - r), 0.7 * (r - thick), high * 0.7, 0.7 * (r - thick));
        }
        if (fallen > 0.25) {
            double x = r * Math.sin(gap);
            double z = -r * Math.cos(gap);
            q.heap(x * 0.7, z * 0.7, r * 0.7, 0.9 * fallen, stones);
            Parts.rubble(w, q, x * 1.2, z * 1.2, 1.8, (int) (14 * fallen), stones);
        } else {
            w.refuge(q, Good.ROOF, r - thick, 0, high * 0.7);
        }
        // Inside: a bench of the same stones to lie on, along the back.
        double in = r - thick;
        q.fill(-in, 0, in * 0.35, in, 0.5, in, (x, y, z) -> Math.hypot(x, z) < in ? (y > 0.25 ? w.story.old() > 0.8 ? stones.at(x, y, z) : THATCH : stones.at(x, y, z)) : null);
        q.way(-0.5, 0.25, -r - 1.4, 0.5, 2.25, 0.2);
        if (first) {
            w.doorway(q, 0, 0, -r);
        } else {
            w.passage(q, 0, 0, -r);
        }
        if (first && w.story.ending() == Ending.WAITED) {
            boolean sat = d.chance(0.6);
            w.dead(q, sat ? d.between(-0.4, 0.4) : 0, 0.5, in * (sat ? 0.75 : 0.62), sat ? 0 : Math.PI / 2, sat ? Pose.SAT : Pose.SIDE);
            Parts.candles(w, q.at(in * 0.5, 0, 0), 4);
        }
        double x = -in * 0.72;
        switch (first ? d.below(2) : d.below(4)) {
            case 0 -> cist(w, q.at(0.9 - in, 0, -0.4).turned(1.2), stones);
            case 1 -> Parts.pot(w, q.at(x + 0.15, 0, -0.5));
            case 2 -> {
                double k = d.between(-0.3, 0.3);
                Parts.hearth(w, q.at(k, 0, -0.1), 0.6);
            }
            default -> {
                if (d.chance(0.5)) {
                    w.loose(q, d.chance(0.5) ? Role.STUFF : Role.TOOL, 0.4, 0.5, in * 0.6);
                }
            }
        }
    }

    /** How wide it is inside at some height. */
    private static double inner(double r, double high, double y) {
        return y <= 0 ? r : y >= high ? 0 : r * Math.sqrt(1 - Math.pow(y / high, 2.3));
    }

    /** A box of flat stones set on edge, with one over it. */
    static void cist(Work w, Pen p, Paint stones) {
        p.own().fill(-0.625, 0, 0, 0.625, 0.75, 0.875, (x, y, z) -> Math.abs(x) < 0.4 && y > 0.25 && z > 0.25 && z < 0.65 ? AIR : stones.at(x, y, z));
        double aside = w.story.ending() == Ending.ROBBED ? 0.6 : 0.06;
        p.own().at(aside, 0.75, 0).turned(aside * 0.5).fill(-0.75, 0, -0.1, 0.75, 0.25, 1, stones);
        w.holder(p, What.STONE_BOX, 0, 0.5, 0.45, 1.5, 1, 1, 0);
    }

    // ------------------------------------------------------------------ graves

    /** One to four heaps of stones, each over somebody, with their helmet on a post at their head. */
    static boolean graves(Work w) {
        Dice d = w.dice.fork(10);
        int many = 1 + (d.chance(0.4) ? 1 + d.below(3) : 0);
        Work.Site s = w.level(1.7 * many + 1, 4, 2.5, 14, 1.25, 1.2);
        if (s == null) {
            return false;
        }
        Pen p = w.pen(s.x(), s.y() - s.rough() / 2, s.z(), s.facing());
        w.door(p, 0, 0, -3);
        w.body(p, 0.9 * many, 1, 1.4);
        for (int k = 0; k < many; k++) {
            double x = (k - (many - 1) / 2.0) * d.between(1.6, 1.8);
            double z = d.between(-0.3, 0.3);
            double g = p.ground(x, z);
            if (Double.isNaN(g)) {
                continue;
            }
            grave(w, p.at(x, g, z).turned(d.between(-0.12, 0.12)).grained(k), d.fork(k));
        }
        if (d.chance(0.5)) {
            double x = d.between(-0.5, 0.5) * many;
            w.loose(p, d.chance(0.4) ? Role.LIGHT : Role.STUFF, x, Camps.zero(p.ground(x, -1.9)), -1.9);
        }
        Parts.candles(w, p.at(0, 0, -1.7), 3 + d.below(5));
        return true;
    }

    private static void grave(Work w, Pen p, Dice d) {
        VoxelType[] rock = Stuff.rock(w.spot.layer());
        // They lie a little under the ground, and the stones over them.
        p.through().fill(-0.5, -0.5, -1, 0.5, 0, 1, AIR);
        w.dead(p, 0, -0.5, 0, 0, Pose.BACK);
        double robbed = w.story.ending() == Ending.ROBBED ? 0.5 : 0;
        int n = 26;
        for (int k = 0; k < n; k++) {
            if (d.chance(robbed)) {
                continue;
            }
            double a = d.unit() * 2 * Math.PI;
            double q = Math.sqrt(d.unit());
            double x = 0.62 * q * Math.cos(a);
            double z = 1.15 * q * Math.sin(a);
            double y = 0.42 * (1 - q * q) + 0.05;
            VoxelType stone = d.chance(0.2 * w.story.old()) && Stuff.green(w.spot.layer()) ? MOSS : rock[d.below(3)];
            Parts.stone(p.own().at(x, y - 0.1, z).turned(d.unit() * 6), d.between(0.24, 0.42), d, Paint.of(stone));
        }
        // So that nothing is seen of whoever lies there.
        p.fill(-0.5, 0, -1, 0.5, 0.25, 1, (x, y, z) -> robbed > 0 && z < -0.2 ? null : rock[p.speck(x, 0, z) < 0.5 ? 0 : 2]);
        double z = 1.35;
        double lean = d.between(-0.12, 0.12) + 0.45 * w.story.old() * d.between(-1, 1);
        if (w.story.maker() == Maker.FIRST || d.chance(0.25)) {
            // One stone on its end.
            Pen q = p.at(0, 0, z).leaning(lean, lean * 0.5);
            double high = d.between(1, 1.6);
            q.fill(-0.375, -0.75, -0.125, 0.375, high, 0.25, (x, y, c) -> y > high - 0.3 && Math.abs(x) > 0.2 ? null : w.stuff.stones().at(x, y * 0.3, c));
        } else {
            Pen q = p.at(0, 0, z).leaning(lean, lean * 0.6);
            q.fill(-0.125, -0.75, -0.125, 0.125, 1.5, 0.125, w.stuff.beams());
            if (d.chance(0.85 - 0.4 * w.story.old())) {
                helmet(w, q.at(0, 1.35, 0));
            }
            if (w.story.maker() == Maker.TOWN && d.chance(0.5)) {
                q.fill(0.125, 0.8, -0.125, 0.6, 1.1, 0.125, w.stuff.cloth(CLOTH));
            }
        }
    }

    /** A delver's helmet, hung on something: a round cap with a brim and the lamp's mount in front. */
    static void helmet(Work w, Pen p) {
        Paint iron = w.stuff.iron();
        p.own().fill(-0.375, 0, -0.375, 0.375, 0.5, 0.375, (x, y, z) -> y < 0.25 ? iron.at(x, y, z) : Math.hypot(x, z) < 0.36 ? iron.at(x, y, z) : null);
        p.own().fill(-0.125, 0.25, -0.5, 0.125, 0.5, -0.25, GLASS);
    }
}
