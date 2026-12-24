package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.places.Place.Good;
import com.example.abyss.world.gen.places.Place.Pose;
import com.example.abyss.world.gen.places.Place.Role;
import com.example.abyss.world.gen.places.Story.Ending;
import com.example.abyss.world.gen.places.Stuff.Way;
import com.example.abyss.world.gen.roots.RootedForest;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * What the companies put up to get themselves and their stores down, all of it worked by hand: baskets under a limb, holes in a sheer wall and the ropes to
 * them. And a boat.
 */
final class Works {

    private Works() {
    }

    /** Where the rock begins going some way from a spot, x and z, or null if it doesn't within {@code most}. */
    static double[] wall(Canvas on, double x, double y, double z, double heading, double most) {
        double c = Math.cos(heading);
        double s = Math.sin(heading);
        boolean out = false;
        for (double r = 0; r < most; r += 0.25) {
            int cx = Canvas.cube(x + r * c);
            int cz = Canvas.cube(z + r * s);
            boolean open = on.open(cx, Canvas.cube(y), cz) && on.open(cx, Canvas.cube(y + 1), cz);
            if (open) {
                out = true;
            } else if (out && !on.open(cx, Canvas.cube(y), cz) && !on.open(cx, Canvas.cube(y + 1), cz)) {
                return new double[]{x + r * c, z + r * s};
            }
        }
        return null;
    }

    /** A rope or chain between two spots of the world. */
    static void rope(Pen world, double[] a, double[] b, double sag, Paint paint) {
        double[] o = world.world(0, 0, 0);
        // The frame only gives the axes: spots of the world are asked for in it.
        double[] x = world.world(1, 0, 0);
        double[] z = world.world(0, 0, 1);
        double[] p = into(a, o, x, z);
        double[] q = into(b, o, x, z);
        world.line(p[0], p[1], p[2], q[0], q[1], q[2], sag, paint);
    }

    private static double[] into(double[] at, double[] o, double[] x, double[] z) {
        double dx = at[0] - o[0];
        double dz = at[2] - o[2];
        return new double[]{dx * (x[0] - o[0]) + dz * (x[2] - o[2]), at[1] - o[1], dx * (z[0] - o[0]) + dz * (z[2] - o[2])};
    }

    // ------------------------------------------------------------------ in a wall

    /**
     * A hole that somebody scraped into a sheer wall to sleep in, hardly higher than they were, a rag of canvas over half its mouth, and the pins that they
     * came down by. From out in the shaft it is one more shadow in the rock.
     */
    static boolean hole(Work w) {
        Dice d = w.dice.fork(10);
        double back = w.spot.facing() + Math.PI;
        double ox = w.spot.x() - 9 * Math.cos(back);
        double oz = w.spot.z() - 9 * Math.sin(back);
        // Where they lay is round to the side the middle of the shaft is on: whoever looks in from there looks past it.
        int round = Cover.middle(w.spot.x(), w.spot.z(), w.spot.facing());
        double[] best = null;
        double least = 1.8;
        for (int t = 0; t < 40; t++) {
            double aside = d.between(-9, 9);
            double y = w.spot.y() + d.between(-4, 6);
            double x = ox - Math.sin(back) * aside;
            double z = oz + Math.cos(back) * aside;
            // As even a bit of wall as there is, with rock enough behind it.
            double near = 99;
            double far = 0;
            for (int k = 0; k < 9 && near > 0; k++) {
                double u = 1.2 * (k % 3 - 1);
                double r = depth(w.on, x - Math.sin(back) * u, y + 1.2 * (k / 3), z + Math.cos(back) * u, back, 22);
                near = Math.min(near, r);
                far = Math.max(far, r);
            }
            if (near > 0 && far - near < least && Digs.rock(w, w.pen(x + far * Math.cos(back), y, z + far * Math.sin(back), w.spot.facing()).at(1.9 * round, 0, 0), 3.6, 3.2, 0.6, 4.4)) {
                least = far - near;
                best = new double[]{x + far * Math.cos(back), y, z + far * Math.sin(back)};
            }
        }
        if (best == null) {
            return false;
        }
        Paint iron = w.stuff.iron();
        Paint canvas = w.stuff.cloth(d.chance(0.35) ? CLOTH : CANVAS);
        VoxelType rope = w.story.old() > 0.5 ? ROTWOOD : THATCH;
        Pen wall = w.pen(best[0], best[1], best[2], w.spot.facing());
        double deep = d.between(2, 2.5);
        double creep = 1.2;
        // As high as somebody is at the least, and as wide as they are with the rag to get by.
        wall.through().fill(-1.3, 0, -1.2, 1.3, 2.5, creep + deep, (x, y, z) -> {
            double rough = 0.3 * wall.patch(x, y, z, 0.8);
            return Math.abs(x) > 1.2 - rough - 0.1 * y || y > 2.35 - rough || z > creep + deep - 0.2 - rough ? null : AIR;
        });
        wall.way(-1, 0, -0.5, 1, 2, creep + deep - 0.5);
        Pen in = wall.at(2.9 * round, 0, creep - 0.3);
        in.through().fill(-2.4, 0, 0, 2.4, 2.75, deep + 0.4, (x, y, z) -> {
            double rough = 0.35 * in.patch(x, y, z, 0.8);
            return x * round > 1.7 - rough - 0.1 * y || y > 2.65 - rough || z > deep - rough || z < 0.3 + rough ? null : AIR;
        });
        in.room(-1.4, 0, 0.5, 1.4, 2.2, deep - 0.3);
        // Poles in a trough in the rock, and canvas over the poles.
        in.through().fill(-1.4, -0.25, 0.5, 1.4, 0, deep - 0.25, (x, y, z) -> AIR);
        for (int k = 0; k < 6; k++) {
            double x = -1.25 + 0.5 * k + d.between(-0.1, 0.1);
            if (!d.chance(0.4 * w.story.old())) {
                in.line(x, -0.15, 0.55, x + d.between(-0.15, 0.15), -0.15, deep - 0.3, 0, w.stuff.beams());
            }
        }
        in.fill(-1.3, 0, 0.7, 1.3, 0.25, deep - 0.4, (x, y, z) -> in.patch(x, 0, z, 0.6) < 0.55 * w.story.old() ? null : canvas.at(x, z, 0));
        boolean there = w.story.ending() == Ending.WAITED;
        if (there) {
            boolean sat = d.chance(0.5);
            w.dead(in, sat ? 0.7 : 0, 0.1, sat ? deep - 0.7 : deep * 0.5 + 0.2, sat ? 0 : Math.PI / 2, sat ? Pose.SAT : Pose.BACK);
        }
        // The rag at its mouth: from the pins at its top as far down as there is anything left of it.
        double keeps = 1 - 0.75 * w.story.old();
        int way = d.sign();
        wall.fill(-1.25, 0.2, 0.05, 1.25, 2.35, 0.25, (x, y, z) -> x * way > 0.45 && 2.35 - y < 2.3 * keeps - 1.3 * wall.patch(x, 0, 0, 0.45) ? canvas.at(x, y, 0) : null);
        for (int k = -1; k <= 1; k++) {
            pin(wall, k, 2.4, iron);
        }
        // What they had.
        Pen sack = in.at(0.95 * round, 0, deep - 0.75);
        sack.fill(-0.38, 0, -0.38, 0.38, 0.9, 0.38, (x, y, z) -> Math.hypot(x, z) < 0.4 - (y > 0.6 ? 0.15 : 0) ? CANVAS : null);
        w.holder(sack, Place.What.SACK, 0, 0.45, 0, 0.75, 0.9, 0.75, 0);
        if (d.chance(0.6)) {
            w.loose(in, d.chance(0.6) ? Role.LIGHT : Role.TOOL, -0.6 * way, 0, 0.75);
        }
        // The way they came: pin after pin down from above, and what is left of the rope between them.
        double x = 0.6 * way;
        double y = 2.4;
        double[] last = wall.world(x, y, -0.2);
        int many = 3 + d.below(5);
        double gone = 0.15 + 0.6 * w.story.old();
        for (int k = 0; k < many; k++) {
            x += d.between(-0.8, 0.8);
            y += d.between(1.2, 1.9);
            double[] o = wall.world(x, y, -6);
            double r = depth(w.on, o[0], o[1], o[2], back, 14);
            if (r <= 0) {
                break;
            }
            Pen q = wall.at(x, 0, r - 6);
            pin(q, 0, y, iron);
            double[] at = q.world(0, y, -0.2);
            if (!d.chance(gone)) {
                rope(w.pen(0, 0, 0, 0), last, at, 0.1, Paint.of(rope));
            }
            last = at;
        }
        w.door(wall, 0, 0.25, -1.4);
        w.body(in.at(0, 0, 1), 1.6, 2, 1.2);
        w.refuge(in, Place.Good.ROOF, -1.4, 0, 0.4, 1.4, 2.2, deep);
        double[] m = wall.world(0, 0, -0.5);
        w.mouth = new Place.Mouth(m[0], m[1], m[2], w.spot.facing(), 1.1, true);
        w.climbed = true;
        w.reclaim = 0.3;
        return true;
    }

    private static void pin(Pen p, double x, double y, Paint iron) {
        p.through().fill(x - 0.125, y - 0.125, -0.4, x + 0.125, y + 0.125, 0.75, iron);
    }

    /** How far off the rock is going some way from an open spot; 0 if the spot isn't open or there is none within {@code most}. */
    private static double depth(Canvas on, double x, double y, double z, double heading, double most) {
        double c = Math.cos(heading);
        double s = Math.sin(heading);
        for (double r = 0; r < most; r += 0.25) {
            if (!on.open(Canvas.cube(x + r * c), Canvas.cube(y), Canvas.cube(z + r * s))) {
                return r;
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------ under a limb

    /**
     * A basket hung under a limb in the thick of its leaves, long ago, with a hollow cut out of them to hang in: whoever slept in it saw out through one hole
     * and was seen by nobody. The limb has grown round its ropes since and is taking the rest.
     */
    static boolean basket(Work w) {
        Dice d = w.dice.fork(10);
        RootedForest.Span span = (RootedForest.Span) w.spot.of();
        double along = Math.atan2(span.z1() - span.z0(), span.x1() - span.x0());
        double r = d.between(1.7, 2.1);
        double high = 2.4;
        double hang = d.between(1.2, 2.4);
        // Only where leaves close it in on all sides, and nothing harder is in the way.
        int leaves = 0;
        int wood = 0;
        for (int k = 0; k < 128; k++) {
            double far = k % 2 == 0 ? 4.4 : 2.4;
            int x = Canvas.cube(w.spot.x() + far * Math.cos(k));
            int y = Canvas.cube(w.spot.y() - 0.6 - 0.045 * k);
            int z = Canvas.cube(w.spot.z() + far * Math.sin(k));
            leaves += k % 2 == 0 && w.on.was(x, y, z) != 0 ? 1 : 0;
            wood += k % 2 == 1 && !w.on.open(x, y, z) ? 1 : 0;
        }
        if (leaves < 50 || wood > 4) {
            return false;
        }
        // Right under the wood, which isn't quite where the limb's line says.
        double under = w.spot.y() + 3;
        for (int k = 0; k < 40 && !w.on.open(Canvas.cube(w.spot.x()), Canvas.cube(under), Canvas.cube(w.spot.z())); k++) {
            under -= 0.25;
        }
        if (Math.abs(under - w.spot.y()) > 4) {
            return false;
        }
        double tip = 0.1 + 0.3 * w.story.wreck();
        // It looks out where the leaves are thinnest.
        double out = 15;
        double way = 0;
        for (int k = 0; k < 24; k++) {
            double a = along + Math.PI / 2 + k * Math.PI / 12;
            double t = 3;
            while (t < out && !clear(w.on, w.spot, under - hang - high + 1.5, a, t)) {
                t += 0.5;
            }
            if (t < out) {
                out = t;
                way = a;
            }
        }
        if (out >= 15) {
            return false;
        }
        double far = out + 1;
        Pen nest = w.pen(w.spot.x(), under - hang - high, w.spot.z(), way);
        double wide = r + 0.7;
        nest.mow(-wide - 0.6, -1.4, -wide - 0.6, wide + 0.6, high + hang + 0.5, wide + 0.6, (x, y, z) -> {
            double up = Math.max(0, Math.abs(y - high * 0.5) - high * 0.6) * 0.7;
            return Math.sqrt(x * x + z * z + up * up) < wide + 0.6 * nest.patch(x, y, z, 1.1) - 0.2;
        });
        // The hole one looks out of.
        nest.mow(-1.1, 0.4, -far, 1.1, 2.6, -r, (x, y, z) -> Math.hypot(x, y - 1.5) < 0.75 + 0.5 * nest.patch(x, y, z, 0.8));
        Pen p = nest.at(0, high, 0).leaning(tip * d.between(-1, 1), tip * d.between(-1, 1)).at(0, -high, 0);
        weave(w, p, r, high, d);
        // Ropes up to the limb; bark has closed over their upper ends.
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3 + 0.3;
            if (d.chance(0.25 * w.story.old())) {
                continue;
            }
            double[] from = p.world(r * 0.85 * Math.sin(a), high, r * 0.85 * Math.cos(a));
            Pen up = w.pen(from[0], from[1], from[2], 0);
            up.line(0, 0, 0, 0, hang + 0.6, 0, 0, w.story.old() > 0.5 ? BARK : THATCH);
            up.beam(0, hang * (1 - 0.6 * w.story.old()), 0, 0.14, 0, hang + 0.8, 0, 0.4, Paint.of(BARK));
        }
        if (w.story.ending() == Ending.WAITED) {
            boolean sat = d.chance(0.5);
            w.dead(p, 0.2, 0.25, r * (sat ? 0.55 : 0.35), sat ? 0 : Math.PI / 2, sat ? Pose.SAT : Pose.SIDE);
        }
        Parts.chest(w, p.at(-r * 0.45, 0.25, r * 0.2).turned(-0.8));
        if (d.chance(0.6)) {
            w.loose(p, d.chance(0.5) ? Role.LIGHT : Role.STUFF, 0.3, 0.25, -r * 0.4);
        }
        // Down from the limb there was a ladder of rope to the hole in its side.
        double[] top = p.world(0, 0, -r - 0.4);
        Pen l = w.pen(top[0], top[1], top[2], way);
        for (double y = 0.4; y < high + hang + 0.6; y += 0.5) {
            if (!d.chance(0.35 * w.story.old())) {
                l.line(-0.4, y, 0, 0.4, y, 0, 0, w.stuff.beams());
            }
        }
        for (int k = -1; k <= 1; k += 2) {
            l.line(k * 0.4, 0.2, 0, k * 0.4, high + hang + 0.8, 0, 0, w.story.old() > 0.5 ? BARK : THATCH);
        }
        w.door(p, 0, 0.25, -r - 0.3);
        p.way(-0.5, 0.5, -r - 0.3, 0.5, 2.25, 0);
        w.body(p, r, high, r);
        w.climbed = true;
        return true;
    }

    /** Whether the open begins so far from a spot in some direction. */
    private static boolean clear(Canvas on, Spot s, double y, double heading, double far) {
        for (double t = far; t < far + 4; t += 0.5) {
            if (on.was(Canvas.cube(s.x() + t * Math.cos(heading)), Canvas.cube(y), Canvas.cube(s.z() + t * Math.sin(heading))) != 0) {
                return false;
            }
        }
        return true;
    }

    /** The basket itself: withies woven round upright stakes, a floor of poles, a lid of thatch. */
    static void weave(Work w, Pen p, double r, double high, Dice d) {
        Paint cane = (x, y, z) -> {
            double a = Math.atan2(x, z) * r;
            int row = (int) Math.floor(y * 4);
            boolean in = ((int) Math.floor(a / 0.5) + row & 1) == 0;
            double at = Math.hypot(x, z);
            if (at < r - (in ? 0.35 : 0.1) || at > r + (in ? 0 : 0.2)) {
                return null;
            }
            if (Math.abs(x) < 0.55 && z < 0 && y > 0.25 && y < 2.1) {
                return null;
            }
            if (Math.abs(z) < 0.45 && y > 1 && y < 1.6) {
                return null;
            }
            double holes = 0.55 * Math.max(0, w.story.old() - 0.2);
            if (Dice.patch(p.grain, x * 1.2, y * 1.2, z * 1.2) < holes) {
                return null;
            }
            return row % 4 == 3 ? TIMBER : w.story.old() > 0.45 ? DEADWOOD : THATCH;
        };
        p.fill(-r - 0.3, 0, -r - 0.3, r + 0.3, high, r + 0.3, cane);
        p.fill(-r, 0, -r, r, 0.25, r, (x, y, z) -> Math.hypot(x, z) < r ? w.stuff.sound(Way.X).at(x, y, z) : null);
        Paint thatch = w.stuff.roofing(THATCH);
        p.fill(-r - 0.4, high - 0.1, -r - 0.4, r + 0.4, high + 1.2, r + 0.4, (x, y, z) -> {
            double q = Math.hypot(x, z) / (r + 0.4);
            double at = high + 1.1 * (1 - q * q);
            return q < 1 && y < at && y > at - 0.45 ? thatch.at(x, z, 3) : null;
        });
        p.room(-r, 0.25, -r, r, high, r);
        w.refuge(p, Good.ROOF, r, 0.25, high);
    }

    // ------------------------------------------------------------------ the boat

    /** A boat dragged up the beach and tipped on its side, open to the front, its upper side propped on the oars: somebody lived in it for a while. */
    static boolean boat(Work w) {
        Dice d = w.dice.fork(10);
        Work.Site s = w.level(7, 4, 3, 16, 1.75, 0.5);
        if (s == null) {
            return false;
        }
        Pen p = w.pen(s.x(), s.y() - s.rough() / 2, s.z(), s.facing());
        double half = d.between(3.1, 3.8);
        double wide = d.between(1.35, 1.55);
        double deep = d.between(1.3, 1.5);
        boolean propped = w.story.wreck() < 0.6;
        // Its keel is at the back; tipped a little further over, so that it makes a roof.
        double tilt = Math.PI / 2 + (propped ? 0.26 : -0.1);
        Pen b = p.at(d.between(-0.2, 0.2), wide - 0.3, 1.35).leaning(d.between(-0.06, 0.06), -tilt);
        Paint boards = w.stuff.boards(Way.Z, Way.X, 2 * half);
        Paint ribs = w.stuff.beams();
        VoxelType paint = d.chance(0.5) ? CLOTH : TIMBER;
        boolean fresh = w.story.old() < 0.45;
        double seat = d.between(1.1, 1.7) * d.sign();
        b.fill(-half - 0.3, -0.4, -wide - 0.2, half + 0.3, deep * 1.35, wide + 0.2, (x, y, z) -> {
            double t = x / half;
            if (Math.abs(t) > 1) {
                return null;
            }
            // Sharp at the bow, cut off at the stern, its sides rising to both.
            double beam = wide * (t > 0 ? Math.sqrt(1 - Math.pow(t, 1.9)) : 1 - 0.3 * t * t);
            double top = deep * (1 + (t > 0 ? 0.28 : 0.1) * t * t);
            double bottom = (t > 0.6 ? 1.4 * (t - 0.6) * (t - 0.6) * deep : 0);
            if (Math.abs(z) < 0.14 && y < bottom + 0.1) {
                return y > bottom - 0.3 ? ribs.at(x, y, z) : null;
            }
            double up = (y - bottom) / (top - bottom);
            if (up < 0 || up > 1) {
                return null;
            }
            double side = beam * Math.pow(up, 0.38);
            double in = side - Math.abs(z);
            double thick = 0.3;
            boolean stern = t < -1 + 0.28 / half;
            if (in < 0) {
                return null;
            }
            if (in < thick || y - bottom < 0.28 || stern) {
                return up > 0.86 ? ribs.at(x, y, z) : fresh && up > 0.62 && in < 0.26 ? paint : boards.at(x + half, z, y);
            }
            boolean rib = Math.abs(Math.IEEEremainder(x + 0.4, 1.1)) < 0.13;
            if (in < thick + 0.25 && rib || y - bottom < 0.5 && rib) {
                return ribs.at(x, y, z);
            }
            return Math.abs(x - seat) < 0.18 && Math.abs(up - 0.62) < 0.1 ? boards.at(z, x, y) : null;
        });
        if (propped) {
            for (int k = -1; k <= 1; k += 2) {
                double[] rim = b.world(k * half * 0.45, deep, wide * 0.8);
                double top = rim[1] - p.world(0, 0, 0)[1];
                double x = k * half * 0.5;
                double g = Camps.zero(p.ground(x, -2.1));
                p.line(x, g - 0.2, -2.1, k * half * 0.45, top + 0.25, -0.75, 0, ribs);
            }
            if (d.chance(0.6)) {
                // A bit of sail let down over one end.
                double e = -seat / Math.abs(seat);
                double[] a = {e * 0.3, wide * 2 - 0.55, -0.6};
                double[] c = {e * half * 0.8, wide * 2 - 1.1, -0.5};
                double low = Camps.zero(p.ground(e * half * 0.6, -1.3)) + 0.1;
                p.sheet(a, c, new double[]{c[0], low, -1.4}, new double[]{a[0] + e * 0.5, low, -1.7}, -0.1, w.stuff.cloth(CANVAS));
            }
        }
        double side = seat > 0 ? -1 : 1;
        double g = Camps.zero(p.ground(side * 0.3, 0.3));
        Pen bed = p.at(side * 1.2, g, 0.2).turned(-side * Math.PI / 2);
        Parts.bedroll(w, bed);
        if (w.story.ending() == Ending.WAITED) {
            w.dead(bed, 0, 0.25, 1, 0, Pose.BACK);
        }
        double c = p.ground(-side * 1.1, 0);
        if (!Double.isNaN(c)) {
            Pen q = p.at(-side * 1.1, c, -0.3);
            if (d.chance(0.5)) {
                Parts.chest(w, q);
            } else {
                Parts.crate(w, q, 0.75);
            }
        }
        double h = p.ground(0.3, -2.6);
        if (!Double.isNaN(h)) {
            Parts.hearth(w, p.at(0.3, h, -2.6), 0.7);
        }
        // Its other oar and a net left to dry.
        double n = p.ground(half * 0.6, -2.2);
        if (!Double.isNaN(n)) {
            p.line(half * 0.4, n + 0.1, -1.9, half * 0.4 + 2.6, n + 0.15, -2.6, 0, w.stuff.beams());
        }
        if (d.chance(0.6)) {
            w.loose(p, d.chance(0.5) ? Role.TOOL : Role.LIGHT, -0.4, Camps.zero(p.ground(-0.4, -1.4)), -1.4);
        }
        w.door(p, 0, 0, -3.5);
        w.body(p, half, 1.8, 1.6);
        return true;
    }
}
