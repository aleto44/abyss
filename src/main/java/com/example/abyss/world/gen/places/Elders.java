package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.places.Place.Good;
import com.example.abyss.world.gen.places.Place.Role;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * The works of the people who lived beside the core and followed it down: great dressed blocks, always round. Their sign is a ring with its hole off the middle,
 * towards the core: low in one that stands, towards the shaft in one that lies flat. High up they are worn to boulders, far down they still have their edges.
 */
final class Elders {

    private Elders() {
    }

    /** How deep time has bitten into it, in blocks. */
    private static double worn(Work w) {
        return 0.1 + 0.62 * w.story.old() * w.story.old();
    }

    // ------------------------------------------------------------------ rings

    static boolean ring(Work w) {
        Dice d = w.dice.fork(10);
        boolean wide = switch (w.spot.lie()) {
            case LAND, SHORE, BEACH, DROWNED, BASALT, CRYSTALS, OBSIDIAN -> true;
            default -> false;
        };
        double r = wide ? d.between(3.2, 6.5) : d.between(2.6, 4.2);
        boolean flat = wide && d.chance(0.45);
        Work.Site s = null;
        for (int t = 0; t < 3 && s == null; t++) {
            s = flat ? w.level(2 * r, 2 * r, 3, 18, 1.5, 0) : w.level(2 * r, 3, 2 * r * 0.8, 18, 1.75, 0.8);
            r *= s == null ? 0.75 : 1;
        }
        if (s == null || r < 1.7) {
            return false;
        }
        double thick = r * 0.2 + 0.45;
        double hole = r * d.between(0.36, 0.44);
        double off = r * 0.3;
        // Which way the core is from here: the shaft's middle, at the world's axis.
        double toAxis = Math.atan2(-s.z(), -s.x());
        Pen p;
        if (flat) {
            boolean turned = w.spot.layer() == Layer.CLOUD_FLOOR && d.chance(0.12);
            // Its up is away from the hole: laid down with that end from the shaft, a third of it in the ground.
            p = w.pen(s.x(), s.y() + thick * d.between(-0.1, 0.25), s.z(), turned ? toAxis + 2.2 : toAxis).leaning(d.between(-0.04, 0.04), Math.PI / 2 + d.between(-0.05, 0.05));
        } else {
            double lean = (0.06 + 0.3 * w.story.old()) * d.between(-1, 1);
            double tip = (0.05 + 0.25 * w.story.old()) * d.between(-1, 1);
            double sunk = r * (0.1 + 0.35 * w.story.old() * d.unit());
            p = w.pen(s.x(), s.y() + r - sunk, s.z(), s.facing()).leaning(lean, tip);
        }
        disc(w, p, r, thick, hole, off, flat ? 2.5 : 0, d);
        w.reclaim = 0.6;
        Pen g = w.pen(s.x(), s.y() - s.rough() / 2, s.z(), s.facing());
        w.door(g, 0, 0, -(flat ? r + 1.5 : 3));
        w.body(g, r, flat ? 1 : r * 1.6, flat ? r : 1.5);
        w.seen = r > 4.4 ? 8 : 4;
        // Low stones in a wide round about it, some of them gone.
        if (d.chance(0.4)) {
            double far = r + d.between(2, 3.5);
            int n = 6 + d.below(5);
            for (int k = 0; k < n; k++) {
                if (d.chance(0.25 + 0.3 * w.story.old())) {
                    continue;
                }
                double a = 2 * Math.PI * k / n;
                double x = far * Math.sin(a);
                double z = -far * Math.cos(a);
                double y = g.ground(x, z);
                if (!Double.isNaN(y) && (Math.abs(x) > 1 || z > 0)) {
                    block(w, g.at(x, y - 0.4, z).turned(a), 0.55, d.between(0.7, 1.5), 0.5, d);
                }
            }
        }
        offering(w, g, d, flat ? r + 0.9 : 1.6);
        if (w.spot.layer().ordinal() < Layer.OCEANIA.ordinal() && d.chance(0.3)) {
            slept(w, g, d, flat ? r + 0.7 : 1.7);
        }
        return true;
    }

    /**
     * The ring itself, in the frame's upright plane: its hole {@code off} under its middle. Made of blocks round it, each worn on its own, and some gone.
     *
     * @param foot how much further back it goes: what a flat one lies on
     */
    static void disc(Work w, Pen p, double r, double thick, double hole, double off, double foot, Dice d) {
        Paint stone = w.stuff.dressed();
        double worn = worn(w);
        int n = Math.max(7, (int) Math.round(r * 2.6));
        double first = d.unit();
        long lost = d.next();
        double gone = 0.5 * w.story.wreck() + 0.25 * Math.max(0, w.story.old() - 0.4);
        p.fill(-r, -r, -thick / 2, r, r, thick / 2 + foot, (x, y, z) -> {
            double turn = (Math.atan2(x, y) / (2 * Math.PI) + 0.5) * n + first;
            int which = Math.floorMod((int) Math.floor(turn), n);
            // The lowest ones carry the rest and are always there.
            if (Dice.speck(lost, which, 0, 0) < gone && y > -r * 0.35) {
                return null;
            }
            double joint = Math.abs(turn - Math.rint(turn)) / n * 2 * Math.PI * Math.hypot(x, y);
            // How far in from its rim, its hole and its faces: time takes more off the first two, so that it stays a ring.
            double near = Math.min(r - Math.hypot(x, y), Math.hypot(x, y + off) - hole);
            double face = foot > 0 ? z + thick / 2 : thick / 2 - Math.abs(z);
            double bite = worn * Math.max(0, 1.5 * p.patch(x, y, z, 1.3) - 0.45) + (joint < 0.13 ? 0.2 : 0);
            return near < bite * (0.6 + 0.12 * r) || face < Math.min(bite, 0.3 * thick) || near + face < worn * 0.5 ? null : stone.at(x, y, z);
        });
        if (w.story.old() < 0.45) {
            p.fill(-r, -r, -thick / 2 - 0.25, r, r, thick / 2 + 0.25, (x, y, z) -> {
                double q = Math.hypot(x, y + off);
                return Math.abs(z) > thick / 2 - 0.05 && q > hole + 0.1 && q < hole + 0.5 && Math.hypot(x, y) < r - 0.1 ? stone.at(x, y, z) : null;
            });
        }
    }

    /** One dressed block, standing or lying, as worn as the rest. */
    private static void block(Work w, Pen p, double wide, double high, double deep, Dice d) {
        double worn = worn(w);
        Paint stone = w.stuff.dressed();
        Pen q = p.leaning(0.3 * w.story.old() * d.between(-1, 1), 0.3 * w.story.old() * d.between(-1, 1));
        q.fill(-wide, -0.5, -deep, wide, high, deep, (x, y, z) -> {
            double in = Math.min(Math.min(wide - Math.abs(x), deep - Math.abs(z)), high - y);
            double second = Math.max(Math.min(wide - Math.abs(x), high - y), Math.min(deep - Math.abs(z), high - y));
            return in < worn * (q.patch(x, y, z, 0.8) - 0.35) * 0.7 || second < worn * 0.3 ? null : stone.at(x, y, z);
        });
    }

    /** What was laid down before it: a stone box sunk to its lid, or something small on the ground, or nothing any more. */
    private static void offering(Work w, Pen g, Dice d, double far) {
        double t = d.unit();
        double x = d.between(-0.8, 0.8);
        double y = g.ground(x, -far);
        if (Double.isNaN(y)) {
            return;
        }
        if (t < 0.42) {
            Pen q = g.at(x, y - 0.5, -far - 0.5).turned(d.between(-0.2, 0.2));
            q.through().fill(-0.75, 0, 0, 0.75, 0.75, 1, AIR);
            Parts.stoneBox(w, q);
        } else if (t < 0.65) {
            w.loose(g, Role.PRIZE, x, y, -far);
        } else if (t < 0.8) {
            Parts.pot(w, g.at(x, y, -far));
        }
    }

    /** Somebody much later slept in its lee. */
    private static void slept(Work w, Pen g, Dice d, double far) {
        double x = d.between(1.6, 2.6) * d.sign();
        double y = g.ground(x, -far);
        if (Double.isNaN(y)) {
            return;
        }
        Parts.bedroll(w, g.at(x, y, -far - 1).turned(d.between(-0.4, 0.4)));
        double h = g.ground(x * 0.45, -far - 1.6);
        if (!Double.isNaN(h)) {
            Parts.hearth(w, g.at(x * 0.45, h, -far - 1.6), 0.6);
        }
    }

    // ------------------------------------------------------------------ houses

    /** A round house half in the ground, with a low dome and an eye in it that isn't over the middle. */
    static boolean house(Work w) {
        Dice d = w.dice.fork(10);
        double r = d.between(3.6, 4.8);
        Work.Site s = w.level(2 * r, 2 * r, 4, 18, 2.5, 0.7);
        if (s == null) {
            r = 3;
            s = w.level(2 * r, 2 * r, 3.5, 18, 2.5, 0.7);
        }
        if (s == null) {
            return false;
        }
        Pen p = w.pen(s.x(), s.y() - s.rough() - 1, s.z(), s.facing());
        round(w, p, r, d, 1 + s.rough(), true);
        return true;
    }

    /** How high the doors of their round houses are, the walls under the dome and the bench along them, in the Edge and in the Boiler: the deeper they had come, the less it is made for such as us. */
    private static final double[] DOOR = {2.2, 3.4};
    private static final double[] WALL = {2.4, 2.9};
    private static final double[] BENCH = {0.5, 0.75};
    /** The same of the rings in the wall, which are at the height of whoever cut them. */
    private static final double[] EYES = {1.4, 2.2};

    /** What something measures in a layer that measures so much in the Edge and so much in the Boiler. */
    static double grown(Work w, double[] from) {
        double k = (w.spot.layer().ordinal() - Layer.THE_EDGE.ordinal()) / (double) (Layer.THE_BOILER.ordinal() - Layer.THE_EDGE.ordinal());
        return Math.round((from[0] + (from[1] - from[0]) * Math.clamp(k, 0, 1)) * 4) / 4.0;
    }

    /** How high the dome of one so wide is. */
    private static double dome(double r) {
        return (r - Math.max(0.75, r * 0.2)) * 0.55;
    }

    /**
     * @param deep how far its floor (the frame's) lies under the ground before the door
     * @param full with everything in it: a bench round the wall, niches, a basin
     */
    static void round(Work w, Pen p, double r, Dice d, double deep, boolean full) {
        double thick = Math.max(0.75, r * 0.2);
        double in = r - thick;
        double high = grown(w, WALL);
        double tall = grown(w, DOOR);
        double bench = grown(w, BENCH);
        double dome = dome(r);
        double worn = worn(w);
        Paint stone = w.stuff.dressed();
        double fallen = Math.clamp(0.8 * w.story.wreck() + 1.1 * (w.story.old() - 0.45) + d.between(-0.15, 0.2), 0, 0.95);
        double gap = d.between(0.9, 2 * Math.PI - 0.9);
        // Which way the core is, seen from the frame: the eye in the roof is on that side.
        double eye = -0.35 * in;
        double hole = in * 0.3;
        p.through().fill(-in, 0, -in, in, high + dome, in, (x, y, z) -> Math.hypot(x, z) < in ? AIR : null);
        p.fill(-r, -0.75, -r, r, 0, r, (x, y, z) -> Math.hypot(x, z) < r ? (Math.hypot(x, z) % 1 < 0.26 && y > -0.25 ? OCHRE : stone.at(x, y, z)) : null);
        p.own().fill(-r, 0, -r, r, high + dome + 0.8, r, (x, y, z) -> {
            double at = Math.hypot(x, z);
            boolean wall = y < high && at >= in && at < r;
            double up = (y - high) / dome;
            double shell = Math.hypot(at / in, Math.max(0, up));
            boolean roof = y >= high && shell >= 1 && Math.hypot(at / (in + thick), Math.max(0, y - high) / (dome + 0.7)) < 1;
            if (!wall && !roof || roof && Math.hypot(x, z - eye) < hole) {
                return null;
            }
            if (Math.abs(x) < 0.75 && z < 0 && y < tall) {
                return null;
            }
            double turn = Math.abs(Math.IEEEremainder(Math.atan2(x, -z) - gap, 2 * Math.PI)) / Math.PI;
            double keeps = (high + dome + 0.8) * (1.15 - fallen * (1.3 - 0.8 * turn) * (0.6 + 0.8 * p.patch(x, 0, z, 1.1)));
            if (y > keeps) {
                return null;
            }
            double skin = r - at;
            return wall && y > deep && skin < worn * (p.patch(x, y, z, 1) - 0.3) * 0.6 ? null : stone.at(x, y, z);
        });
        boolean sunk = deep > high + dome;
        if (sunk) {
            // The eye looks up out of the ground, in a ring of stone that lies flush with it.
            p.through().fill(-hole, high, eye - hole, hole, deep + 1.5, eye + hole, (x, y, z) -> Math.hypot(x, z - eye) < hole ? AIR : null);
            double rim = hole + 0.8;
            double low = Math.min(Math.min(p.ground(rim, eye, deep + 5, 0), p.ground(-rim, eye, deep + 5, 0)),
                    Math.min(p.ground(0, eye - rim, deep + 5, 0), p.ground(0, eye + rim, deep + 5, 0)));
            if (!Double.isNaN(low)) {
                p.own().fill(-rim, low - 1, eye - rim, rim, low + 0.25, eye + rim, (x, y, z) -> {
                    double at = Math.hypot(x, z - eye);
                    return at < hole || at > rim - worn * 0.5 * p.patch(x, y, z, 0.8) ? null : stone.at(x, y, z);
                });
            }
        }
        p.room(-in, 0, -in, in, high, in);
        w.main(p, -0.8 * in, 0, -0.8 * in, 0.8 * in, high, 0.8 * in);
        // Steps down to the door between two low walls.
        double run = 0.6;
        double first = p.ground(0, -r - 2.5, sunk ? deep + 5 : 6, 3);
        double up = Double.isNaN(first) ? deep : first;
        int many = (int) Math.ceil(Math.max(0, up) / 0.5);
        for (int k = 4; sunk && k < 26; k++) {
            // Right up to wherever the ground is by then.
            double g = p.ground(0, -r - k * run - 0.7, deep + 5, 3);
            if (0.5 * k >= g) {
                up = g;
                many = k;
                break;
            }
        }
        double from = up;
        int steps = many;
        Paint tread = w.stuff.dressed();
        p.through().fill(-0.75, 0, -r - steps * run - 0.4, 0.75, tall + from, -in + 0.1, (x, y, z) -> {
            double step = 0.5 * Math.ceil((-r - z) / run - 1e-6);
            // Under the ground for as long as there is enough of it overhead.
            boolean lid = z > -r ? y > tall : sunk && y > step + tall && step + tall < from - 1.2;
            return y >= step && !lid ? AIR : null;
        });
        p.own().fill(-0.75, -0.5, -r - steps * run - 0.4, 0.75, from, -r, (x, y, z) -> y < 0.5 * Math.ceil((-r - z) / run - 1e-6) ? tread.at(x, y, z) : null);
        double curb = sunk ? 0 : 0.5;
        for (int k = -1; k <= 1; k += 2) {
            double x = k < 0 ? -1.25 : 0.75;
            p.own().fill(x, 0, -r - steps * run, x + 0.5, from + curb, -r + 0.3, (a, y, z) -> y > from + curb - 0.7 * worn * p.patch(a, y, z, 0.7) ? null : tread.at(a, y, z));
        }
        w.doorway(p, 0, 0, -r);
        p.way(-0.5, 0.5, -r - steps * run - 1, 0.5, from + 2, -r);
        w.door(p, 0, from, -r - steps * run - 1);
        w.body(p, r, 3, r);
        if (fallen > 0.2) {
            double x = in * 0.6 * Math.sin(gap);
            double z = -in * 0.6 * Math.cos(gap);
            for (int k = 0; k < 2 + (int) (9 * fallen); k++) {
                double a = d.unit() * 2 * Math.PI;
                double q = in * 0.55 * d.unit();
                double g = p.ground(x + q * Math.cos(a), z + q * Math.sin(a), 1, 1.5);
                if (!Double.isNaN(g)) {
                    block(w, p.own().at(x + q * Math.cos(a), g, z + q * Math.sin(a)).turned(d.unit() * 6).leaning(d.between(-0.5, 0.5), d.between(-0.5, 0.5)), d.between(0.3, 0.6),
                            d.between(0.3, 0.6), d.between(0.25, 0.5), d);
                }
            }
        } else {
            w.refuge(p, Good.ROOF, in, 0, high);
        }
        if (!full) {
            return;
        }
        // A bench round the wall, broken by the door; niches over it; and in the floor a basin, its own middle where the eye looks down.
        p.own().fill(-in, 0, -in, in, bench, in, (x, y, z) -> Math.hypot(x, z) > in - 0.75 && (Math.abs(x) > 1 || z > 0) ? stone.at(x, y, z) : null);
        p.own().fill(-1.5, -0.5, eye - 1.5, 1.5, 0.25, eye + 1.5, (x, y, z) -> {
            double q = Math.hypot(x, z - eye);
            return q > 1.4 ? null : q > 1 ? stone.at(x, y, z) : y > -0.25 ? AIR : OCHRE;
        });
        frieze(w, p, in, d);
        int boxes = 1 + d.below(2);
        for (int k = 0; k < boxes; k++) {
            // Its back to the wall, so that it looks to the middle.
            Pen b = p.own().turned((k == 0 ? -1 : 1) * d.between(0.5, 1.5));
            if (k == 0) {
                Parts.stoneBox(w, b.at(0, 0, in - 1.45));
            } else {
                Parts.pot(w, b.at(0, bench, in - 1.05));
            }
        }
        if (d.chance(0.35)) {
            w.loose(p, Role.PRIZE, 0, 0.25, eye);
        }
    }

    /** Small rings cut into the wall in a row right round, each with its hole a little further on than the last; the row was never finished. */
    static void frieze(Work w, Pen p, double in, Dice d) {
        if (w.story.old() > 0.75) {
            return;
        }
        int n = (int) (2 * Math.PI * in / 1.25);
        int cut = (int) (n * d.between(0.55, 0.9));
        for (int k = 0; k < cut; k++) {
            double a = 0.45 + 2 * Math.PI * k / n;
            Pen q = p.at((in + 0.13) * Math.sin(a), grown(w, EYES), -(in + 0.13) * Math.cos(a)).turned(a);
            double turn = 2 * Math.PI * k / cut;
            for (int j = 0; j < 10; j++) {
                double b = j * Math.PI / 5;
                q.mark(0.38 * Math.cos(b), 0.38 * Math.sin(b), 0, OCHRE);
            }
            q.mark(0.15 * Math.sin(turn), -0.15 * Math.cos(turn), 0, OBSIDIAN);
        }
    }

    // ------------------------------------------------------------------ stairs

    /** A flight of great steps that comes out of the ground, turns, and stops in the air. */
    static boolean stair(Work w) {
        Dice d = w.dice.fork(10);
        Work.Site s = w.level(10, 5, 8, 16, 3, 0.9);
        if (s == null) {
            return false;
        }
        Pen p = w.pen(s.x(), s.y() - s.rough() / 2 - 0.25, s.z(), s.facing()).at(-4, 0, 0);
        Pen q = d.chance(0.5) ? p : w.pen(s.x(), s.y() - s.rough() / 2 - 0.25, s.z(), s.facing()).at(4, 0, 0).mirrored();
        Paint stone = w.stuff.dressed();
        double worn = worn(w);
        double wide = d.between(2.8, 3.8);
        double middle = d.between(8, 13);
        int steps = 13 + d.below(7);
        // As deep a step as whoever climbed it needed.
        double tread = grown(w, new double[]{0.75, 1.5});
        double each = tread / middle;
        int last = steps - (int) (steps * 0.4 * Math.max(w.story.wreck(), 0.6 * w.story.old() * d.unit()));
        q.fill(-1, -3, -middle - 1, steps * tread + 2, steps * 0.5, 4, (x, y, z) -> {
            // Round a middle out in front of it.
            double cz = z + middle;
            double at = Math.hypot(x, cz);
            double turn = Math.atan2(x, cz);
            int k = (int) Math.floor(turn / each);
            if (turn < 0 || k >= last || Math.abs(at - middle) > wide / 2) {
                return null;
            }
            double top = 0.5 * (k + 1);
            double edge = Math.max(0, 0.5 - (turn / each - k)) * 0.35 * worn + worn * 0.8 * Math.max(0, q.patch(x, y, z, 1.2) - 0.45);
            double side = wide / 2 - Math.abs(at - middle);
            // Behind the first few it stands on piers, with an arch between them.
            double under = k < 5 ? -3 : top - 1.25 - 1.6 * Math.pow(Math.abs(Math.sin((k - 5) * 0.62)), 2);
            boolean pier = k >= 5 && Math.floorMod(k - 5, 5) == 0;
            if (y > top - edge || side < worn * 0.4 * q.patch(x, y + 9, z, 0.8) || !pier && y < under) {
                return null;
            }
            return stone.at(x, y, z);
        });
        double[] foot = q.world(0.6, 0.5, -0.1);
        Pen f = w.pen(foot[0], foot[1], foot[2], s.facing());
        // One comes to it along the way it starts.
        w.door(q.at(-1.5, 0, 0).turned(-Math.PI / 2), 0, 0, 0);
        w.reclaim = 0.7;
        Pen g = w.pen(s.x(), s.y() - s.rough() / 2, s.z(), s.facing());
        w.body(g, 4.5, 4, 2);
        double end = last * each;
        double x = middle * Math.sin(end);
        double z = middle * Math.cos(end) - middle;
        // What came off its end lies below it.
        for (int k = 0; k < 3 + (int) (6 * w.story.old()); k++) {
            double bx = x + d.between(-0.5, 3);
            double bz = z + d.between(-1.8, 1.8);
            double y = q.ground(bx, bz, 4, 6);
            if (!Double.isNaN(y) && y < 1.5) {
                block(w, q.at(bx, y, bz).turned(d.unit() * 6).leaning(d.between(-0.6, 0.6), d.between(-0.6, 0.6)), d.between(0.35, 0.8), d.between(0.3, 0.7), d.between(0.3, 0.6), d);
            }
        }
        // Under it is the driest place for a long way: somebody always thinks so.
        double t = d.unit();
        double ux = middle * Math.sin(end * 0.75);
        double uz = middle * Math.cos(end * 0.75) - middle;
        double y = q.ground(ux, uz, 0.5, 3);
        if (!Double.isNaN(y)) {
            Pen u = q.at(ux, y, uz);
            if (t < 0.4) {
                Parts.stoneBox(w, u.at(0, -0.25, -0.5));
            } else if (t < 0.75 && w.spot.layer().ordinal() < Layer.OCEANIA.ordinal()) {
                Parts.bedroll(w, u.at(0.4, 0, -1));
                w.loose(u, Role.TOOL, -0.5, 0, 0);
                Parts.hearth(w, f.at(0, Camps.zero(f.ground(0, -2.4)), -2.4), 0.6);
            } else {
                Parts.pot(w, u);
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ the town round the hole

    /**
     * One house of the town round the whirlpool's mouth. They lie in rings about it, all of them dug into the ground, for there is no wall to go into there:
     * from above there is a ring of stone in the sea bed with a hole in it, which is the eye in the roof. The stair down to the door is on the far side.
     */
    static boolean about(Work w) {
        Dice d = w.dice.fork(10);
        double r = d.between(2.8, 4.4);
        Work.Site s = w.level(2 * r, 2 * r, 5, 7, 3.5, 0.12);
        if (s == null) {
            r = 2.6;
            s = w.level(2 * r, 2 * r, 5, 9, 4, 0.12);
        }
        if (s == null) {
            return false;
        }
        double deep = grown(w, WALL) + dome(r) + 0.8 + d.between(1.1, 2.2) + s.rough();
        round(w, w.pen(s.x(), s.y() - deep, s.z(), s.facing()), r, d, deep, d.chance(0.55));
        return true;
    }
}
