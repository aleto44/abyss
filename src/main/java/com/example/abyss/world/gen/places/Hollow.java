package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.places.Spot.Lie;
import com.example.abyss.world.gen.roots.HollowTree;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;

import static com.example.abyss.world.voxel.VoxelType.AIR;

/**
 * A hollow that rain, waves or rot made in rock or in the Hollow's dead wood, with room in it for what somebody built there. Nothing down in the abyss stands
 * out in the open: whoever stayed looked for a roof, a wall at their back and one way in that nobody sees from across the shaft. Where the layer has no cave
 * of its own ({@link Lies}), this cuts one out of the ground as it was made, in whole blocks like the rest of its walls, with what fell from its roof lying
 * about. Its way in turns a corner, or goes round behind what came down before it, always so that nothing can be looked at from the middle of the abyss.
 * <p>
 * Its frame has the wall's face for a front and the ground before it for a floor; for a sinkhole the opening in the ground is where the front is.
 */
final class Hollow {

    /** How it came about, and so what it looks like. */
    enum Shape {
        /** Under the brow of a wall, behind what fell from the brow: that lies nearly as high as the brow is, but for a gap at one end. */
        ALCOVE,
        /** A cave much bigger than its mouth, and round a corner from it. */
        CAVERN,
        /** A crack in a wall, much higher than it is wide, that winds inwards. */
        CLEFT,
        /** Worn out by waves at the foot of a wall: wide and low. */
        UNDERCUT,
        /** Where the ground fell in over a cave: one climbs down over what fell. */
        SINK
    }

    /**
     * What a sort of place needs round it.
     *
     * @param wide   how wide, deep and high its level floor is at least, in blocks
     * @param mouth  whether it stands in the way in, instead of in the middle; in a sinkhole, whether the roof is gone right over it as well
     * @param shapes any of these
     */
    record Want(double wide, double deep, double high, boolean mouth, Shape... shapes) {

        Want(double wide, double deep, double high, Shape... shapes) {
            this(wide, deep, high, false, shapes);
        }
    }

    /** So much of what is round it has to be rock or wood, and so much of what is taken out. */
    private static final double SHELL = 0.93;
    private static final double INSIDE = 0.7;
    /** Rock left over the roof of a sinkhole's cave, at least. */
    private static final double LID = 2.6;
    /** How much of a sinkhole's roof is gone where it is open right over what stands in it, and how much higher than its edge the ground there may be. */
    private static final double SKY = 0.8;
    private static final double SLOPE = 11;
    /** How many bits of wall or ground are looked at for each shape. */
    private static final int TRIES = 32;
    /** How far in front of the wall's face it starts, for that is never even. */
    private static final double BEFORE = 3;
    /** How wide the gap at the end of an alcove's fallen rock is, and how far in its floor is clear of that. */
    private static final double GAP = 2.9;
    private static final double CLEAR = 2;

    final Shape shape;
    private final double x;
    private final double y;
    private final double z;
    private final double facing;
    private final long seed;
    /** Half as wide as it is at most, how far it goes in, and how high it is. */
    private final double half;
    private final double deep;
    private final double high;
    /** Half as wide as the way in and as high, and how much rock is in front of a cavern. */
    private final double mouth;
    private final double lintel;
    private final double thick;
    /** The middle of a cavern; which side of an alcove one gets in at, the one away from the middle of the abyss; or which way a crack winds first, towards that. */
    private final double cx;
    private final double cz;
    private final int side;
    /** How far under the ground's top the floor is. */
    private final double drop;
    private final boolean atMouth;
    /** What it is in, most of it first. */
    private VoxelType[] rock = {VoxelType.STONE};

    private Hollow(Shape shape, double[] at, double facing, Want want, Dice d) {
        this.shape = shape;
        x = at[0];
        y = Math.rint(at[1]);
        z = at[2];
        this.facing = facing;
        seed = d.next();
        int middle = Cover.middle(x, z, facing);
        side = shape == Shape.ALCOVE ? -middle : middle;
        atMouth = want.mouth;
        double hx = want.wide / 2;
        double hz = want.deep / 2;
        switch (shape) {
            case ALCOVE, UNDERCUT -> {
                half = hx * d.between(1.42, 1.7) + 0.6;
                deep = (want.deep + clear()) * d.between(1.34, 1.55);
                high = want.high * d.between(1.55, 1.8);
                mouth = 1.5;
                lintel = 2.6;
                thick = 0;
                cx = 0;
                cz = 0;
                drop = 0;
            }
            case CAVERN -> {
                boolean big = want.wide > 6;
                half = hx * d.between(1.36, 1.6) + 0.5;
                double b = hz * d.between(1.36, 1.6) + 0.5;
                high = want.high * d.between(1.4, 1.65);
                mouth = big ? d.between(2, 2.9) : d.between(1.5, 2.1);
                lintel = Math.min(big ? d.between(3.8, 5.2) : d.between(3, 3.6), high);
                thick = atMouth ? d.between(6, 7.5) : big ? d.between(3, 4.5) : d.between(3.5, 5.5);
                // So far to the side that whoever looks straight in sees the wall and nothing of what stands in there.
                cx = side * (mouth + (atMouth ? mouth : hx) + d.between(0.4, 1.3));
                cz = thick + b;
                deep = thick + 2 * b;
                drop = 0;
            }
            case CLEFT -> {
                half = hx * d.between(1.2, 1.5) + 0.5;
                deep = want.deep * d.between(1.3, 1.7) + 3;
                high = Math.max(want.high * 1.8, d.between(9, 15));
                mouth = half * 0.75;
                lintel = 0;
                thick = 0;
                cx = 0;
                cz = 0;
                drop = 0;
            }
            default -> {
                half = hx * d.between(1.36, 1.55) + 1;
                double b = hz * d.between(1.36, 1.55) + 1;
                high = want.high * d.between(1.4, 1.55);
                mouth = d.between(2.5, 3.5);
                lintel = d.between(3.2, 4.2);
                thick = 0;
                drop = Math.ceil(high + LID + d.between(0, 1));
                cx = side * half * d.between(0, 0.3);
                // Level where the slope of what fell ends.
                cz = drop - lintel + hz + 0.4;
                deep = cz + b;
            }
        }
    }

    // ------------------------------------------------------------------ where there is one

    /**
     * Whether a spot isn't in one already: caves are, and hollow limbs, and on the Drain's ledges whoever stayed dug in. The cracks of the Splinters are too
     * steep to stay in, but not their walls.
     */
    static boolean missing(Spot s) {
        return s.lie() == Lie.TUNNEL ? s.layer() == Layer.THE_SPLINTERS : s.lie() != Lie.CAVE && s.lie() != Lie.WINDING;
    }

    /** Whether there could be such a one at a sort of spot. */
    private static boolean fits(Lie lie, Shape shape) {
        return switch (lie) {
            case BEACH, DROWNED -> shape != Shape.SINK;
            case LAND, GORGE, ISLE, SPIRE, OBSIDIAN, BASALT, BOUGH -> shape == Shape.SINK;
            case TUNNEL -> shape != Shape.UNDERCUT;
            default -> shape != Shape.UNDERCUT && shape != Shape.SINK;
        };
    }

    /** One near a spot with as much room as somebody wants, not cut out yet; null if the ground there won't have it. */
    static Hollow near(Canvas on, Spot s, Want want) {
        Dice d = new Dice(Dice.of(s.hash(), 0x4011L, 0, 0));
        List<Shape> shapes = new ArrayList<>();
        for (Shape shape : want.shapes) {
            if (fits(s.lie(), shape)) {
                shapes.add(d.below(shapes.size() + 1), shape);
            }
        }
        for (Shape shape : shapes) {
            for (int t = 0; t < TRIES; t++) {
                // Round a corner or up a crack it needn't be square to the wall; whatever looks out of it that way doesn't look at the middle.
                double turn = shape == Shape.CAVERN || shape == Shape.CLEFT ? d.sign() * d.between(0.15, 0.7) : d.between(-0.35, 0.35);
                double[] at = shape != Shape.SINK ? wall(on, s, turn, d) : s.lie() == Lie.SPIRE ? edge(on, s, d) : ground(on, s, d);
                if (at != null) {
                    Hollow h = new Hollow(shape, at, at[3], want, d);
                    if (h.stands(on) && (h.open() || h.hides(on, want))) {
                        return h;
                    }
                }
            }
        }
        return null;
    }

    /** A few steps from there at most, for whoever has looked at the ground already, and more or less with its facing. */
    private static double[] edge(Canvas on, Spot s, Dice d) {
        double gx = s.x() + d.between(-4, 4);
        double gz = s.z() + d.between(-4, 4);
        double gy = on.floor(gx, gz, s.y(), 5, 5);
        return Double.isNaN(gy) ? null : new double[]{gx, gy, gz, s.facing() + d.between(-0.7, 0.7)};
    }

    /** A spot of ground somewhere near, and which way one comes to it. */
    private static double[] ground(Canvas on, Spot s, Dice d) {
        double r = 16 * Math.sqrt(d.unit());
        double a = d.unit() * 2 * Math.PI;
        double gx = s.x() + r * Math.cos(a);
        double gz = s.z() + r * Math.sin(a);
        double gy = on.floor(gx, gz, s.y(), 7, 9);
        // One climbs down into it with the middle of the abyss before them, so from there it is a hole in the ground and no more.
        double facing = Math.atan2(gz, gx) + d.between(-1.3, 1.3);
        double[] h = new double[4];
        for (int k = 0; k < 4 && !Double.isNaN(gy); k++) {
            h[k] = on.floor(gx + (k == 0 ? 6 : k == 1 ? -6 : 0), gz + (k == 2 ? 6 : k == 3 ? -6 : 0), gy + 0.5, 6, 6);
        }
        double dx = h[0] - h[1];
        double dz = h[2] - h[3];
        if (Math.hypot(dx, dz) > 1.5) {
            // On a slope it goes into the hill.
            facing = Math.atan2(-dz, -dx) + d.between(-0.5, 0.5);
        }
        return Double.isNaN(gy) ? null : new double[]{gx, gy, gz, facing};
    }

    /** The foot of the wall near a spot, over whatever the ground does on the way there, and which way it looks out from there, turned so far from the wall. */
    private static double[] wall(Canvas on, Spot s, double off, Dice d) {
        boolean crack = s.lie() == Lie.TUNNEL;
        double back = crack ? d.unit() * 2 * Math.PI : s.facing() + Math.PI;
        double aside = crack ? d.between(-3, 3) : d.between(-14, 14);
        double turn = back + off;
        double wx = s.x() - Math.sin(back) * aside;
        double wz = s.z() + Math.cos(back) * aside;
        double wy = s.y();
        if (s.of() instanceof HollowTree.Shelf f) {
            // It may reach far out from the wall it grows on, and be narrow there.
            aside *= Math.min(1, f.half() * Math.sqrt(Math.max(0.05, 0.75 - Math.pow(9 / f.reach(), 2))) / 14);
            wx = f.x() + 9 * Math.cos(f.out()) - aside * Math.sin(f.out());
            wz = f.z() + 9 * Math.sin(f.out()) + aside * Math.cos(f.out());
            wy = f.top(9, (float) aside) + 1;
        }
        wy = on.floor(wx, wz, wy, 7, 9);
        if (Double.isNaN(wy)) {
            return null;
        }
        for (int k = 0; k < 72; k++) {
            double nx = wx + 0.5 * Math.cos(turn);
            double nz = wz + 0.5 * Math.sin(turn);
            double ny = on.floor(nx, nz, wy + 0.6, 1.6, 3);
            if (Double.isNaN(ny)) {
                // A wall, and not just a block that lies there.
                for (double up = 1; up < 6; up += 1.5) {
                    if (on.open(Canvas.cube(nx + 2 * Math.cos(turn)), Canvas.cube(wy + up), Canvas.cube(nz + 2 * Math.sin(turn)))) {
                        return null;
                    }
                }
                return new double[]{wx, wy, wz, turn + Math.PI};
            }
            wx = nx;
            wy = ny;
            wz = nz;
        }
        return null;
    }

    /** Whether there is rock all round it, and ground to come in over. */
    private boolean stands(Canvas on) {
        Pen p = Pen.at(on, seed, x, y, z, facing);
        // Level enough outside to walk in, and rock where its middle is to be.
        double from = shape == Shape.SINK ? -lintel - 0.6 : -0.6;
        double last = y;
        for (int k = 0; k < 4; k++) {
            double[] m = p.world(0, 0, from - 0.9 * k);
            double g = on.floor(m[0], m[2], last + 0.3, k == 0 ? 1.6 : 1.1, k == 0 ? 2 : 1.4);
            if (Double.isNaN(g) || on.over(m[0], g, m[2], 2.2) < 2.2) {
                return false;
            }
            last = g;
        }
        for (int k = 0; k < 5 && open(); k++) {
            double[] m = p.world(cx + (k == 1 ? 1 : k == 2 ? -1 : 0) * SKY * half, SLOPE, cz + (k == 3 ? 1 : k == 4 ? -1 : 0) * SKY * (deep - cz));
            if (!on.open(Canvas.cube(m[0]), Canvas.cube(m[1]), Canvas.cube(m[2]))) {
                return false;
            }
        }
        int bad = 0;
        for (int k = 0; k < 12; k++) {
            double[] m = p.world(middle()[0] + (k % 3 - 1) * 0.6 * half, high * (k % 2 == 0 ? 0.25 : 0.6) - drop, middle()[1] + (k / 3 - 1) * 0.25 * deep);
            bad += on.bare(Canvas.cube(m[0]), Canvas.cube(m[1]), Canvas.cube(m[2])) ? 0 : 1;
        }
        if (bad > 4) {
            return false;
        }
        int[] seen = new int[VoxelType.values().length];
        int in = 0;
        int solid = 0;
        int round = 0;
        int shut = 0;
        double step = 1.75;
        double wide = half + Math.abs(cx) + step;
        for (double a = -drop - step; a < high - drop + 2 * step; a += step) {
            for (double c = shape == Shape.SINK ? -lintel : 1; c < deep + 2 * step; c += step) {
                for (double b = -wide; b <= wide; b += step) {
                    boolean out = !has(b, a, c, false);
                    if (out && !(has(b + step, a, c, false) || has(b - step, a, c, false) || has(b, a + step, c, false) || has(b, a - step, c, false)
                            || has(b, a, c + step, false) || has(b, a, c - step, false))) {
                        continue;
                    }
                    if (shape == Shape.SINK && a > -LID && (Math.abs(b) < mouth + 2 && c < lintel + 2 || open())) {
                        continue; // the opening's edge
                    }
                    double[] m = p.world(b, a, c);
                    int qx = Canvas.cube(m[0]);
                    int qy = Canvas.cube(m[1]);
                    int qz = Canvas.cube(m[2]);
                    boolean bare = on.bare(qx, qy, qz);
                    if (bare) {
                        seen[on.was(qx, qy, qz)]++;
                    }
                    if (out) {
                        round++;
                        shut += bare ? 1 : 0;
                    } else {
                        in++;
                        solid += bare ? 1 : 0;
                    }
                }
            }
            if (round > 40 && shut < 0.8 * round) {
                return false;
            }
        }
        if (shut < SHELL * round || solid < INSIDE * in) {
            return false;
        }
        rock = most(seen);
        return true;
    }

    /** Whether nothing that is built in there will be in view from the middle of the abyss. */
    private boolean hides(Canvas on, Want want) {
        Pen p = pen(null);
        double c = Math.cos(facing);
        double s = Math.sin(facing);
        Cover.Rock around = (bx, by, bz) -> {
            double dx = bx + 0.5 - x;
            double dz = bz + 0.5 - z;
            double u = dx * s - dz * c;
            double v = by + 0.5 - y;
            double w = -dx * c - dz * s;
            return shape == Shape.ALCOVE && v < bank(u, w) || !has(u, v, w, true) && !on.open(4 * bx + 2, 4 * by + 2, 4 * bz + 2);
        };
        int shown = 0;
        for (int k = 0; k < 27; k++) {
            double u = middle()[0] + (k % 3 - 1) * want.wide / 2;
            double v = (0.1 + 0.4 * (k / 3 % 3)) * want.high - drop;
            double w = middle()[1] + (k / 9 - 1) * want.deep / 2;
            double[] m = p.world(u, v, w);
            shown += has(u, v, w, false) && Cover.shown(around, m[0], m[1], m[2]) ? 1 : 0;
        }
        return shown < 2;
    }

    /** What there is most of, and what there is second most of if that is a good part. */
    private static VoxelType[] most(int[] seen) {
        int first = 0;
        int second = 0;
        int all = 0;
        for (int k = 0; k < seen.length; k++) {
            all += seen[k];
            if (seen[k] > seen[first]) {
                second = first;
                first = k;
            } else if (k != first && (seen[k] > seen[second] || second == first)) {
                second = k;
            }
        }
        VoxelType[] types = VoxelType.values();
        return seen[second] > 0.12 * all ? new VoxelType[]{types[first], types[first], types[second]} : new VoxelType[]{types[first]};
    }

    // ------------------------------------------------------------------ what it is like

    /** From -1 to 1, in lumps about so many blocks across. */
    private double lumps(int which, double a, double b, double c, double wide) {
        return 2 * Dice.patch(seed + which, a / wide, b / wide, c / wide) - 1;
    }

    /**
     * Whether a spot of its frame is inside.
     *
     * @param rough with all its lumps, or only about
     */
    private boolean has(double a, double b, double c, boolean rough) {
        if (b < -drop || b > top() || Math.abs(a) > half + Math.abs(cx) + 3 || c > deep + 3) {
            return false;
        }
        return switch (shape) {
            case ALCOVE, UNDERCUT -> brow(a, b, c, rough);
            case CAVERN -> chamber(a, b, c, rough) || c > -BEFORE && c < thick + 3 && passage(a, b, c, rough);
            case CLEFT -> crack(a, b, c, rough);
            case SINK -> b > slope(c) && (chamber(a, b + drop, c, rough) || shaft(a, b, c, rough) || c > 0 && c < cz && slide(a, b, c, rough) || open() && sky(a, b, c, rough));
        };
    }

    private boolean brow(double a, double b, double c, boolean rough) {
        if (c < -BEFORE) {
            return false;
        }
        double u = Math.abs(a) / half;
        double v = Math.max(0, c) / deep;
        double q = u * u * u + Math.pow(v, 2.6);
        if (q > 1.4) {
            return false;
        }
        double low = shape == Shape.UNDERCUT ? 0.35 : 0.5;
        double roof = high * (1 - low * Math.pow(Math.min(1, v), 1.6)) * (1 - 0.35 * Math.min(1, u * u * u * u));
        // Before the wall's face it only takes off what sticks out there.
        roof -= c < 0 ? 0.5 * -c : 0;
        return round(q, roof, a, b, c, rough);
    }

    private boolean chamber(double a, double b, double c, boolean rough) {
        double u = Math.abs(a - cx) / half;
        double v = Math.abs(c - cz) / (deep - cz);
        double q = u * u * u + v * v * v;
        return q <= 1.4 && round(q, high * (1 - 0.42 * Math.min(1, q * q)), a, b, c, rough);
    }

    /** Inside where {@code q} is under 1, more or less, and under the roof; what crumbled off lies along the foot of its walls. */
    private boolean round(double q, double roof, double a, double b, double c, boolean rough) {
        if (!rough) {
            return q < 1 && b > 0 && b < roof;
        }
        if (q > 0.55) {
            q += 0.2 * lumps(1, a, 0.6 * b, c, 4.5) + 0.12 * lumps(2, a, b, c, 2);
        }
        if (q > 1 || b < Math.max(0, q - 0.8) * 9 * Dice.patch(seed + 3, a / 2.5, 0, c / 2.5)) {
            return false;
        }
        return b < roof + 0.1 * high * lumps(4, a, 0, c, 4) + 0.6 * lumps(5, a, b, c, 1.7);
    }

    /** How far to the side the way in to a cavern is, so far in: it bends towards the cavern's middle. */
    private double bends(double c) {
        double t = Math.clamp(c / (thick + 1.5), 0, 1);
        return (atMouth ? 1 : 0.7) * cx * t * t * (3 - 2 * t);
    }

    private boolean passage(double a, double b, double c, boolean rough) {
        double at = (a - bends(c)) / mouth;
        if (rough) {
            at *= 1 + 0.22 * lumps(6, 0, b, c, 2.5);
        }
        return Math.abs(at) < 1 && b > 0 && b < lintel * (1 - 0.4 * at * at) + (rough ? 0.6 * lumps(7, a, 0, c, 2) : 0) - (c < 0 ? 0.5 * -c : 0);
    }

    private boolean crack(double a, double b, double c, boolean rough) {
        if (c < -BEFORE || c > deep) {
            return false;
        }
        double at = a - winds(c);
        double up = b / high;
        double w = half * (1 - Math.pow(Math.min(1, up), 1.4)) * (1 - Math.pow(c < 0 ? 0 : c / deep, 4)) * (c < 2.5 ? 0.75 + 0.1 * Math.max(0, c) : 1);
        if (rough) {
            w *= 1 + 0.3 * lumps(1, side, 0.5 * b, c, 3) + 0.15 * lumps(2, Math.signum(at), b, c, 1.8);
        }
        return b > 0 && up < 1 && Math.abs(at) < w;
    }

    /** How far to the side a crack is, so far in. */
    private double winds(double c) {
        double t = Math.max(0, c);
        return side * 0.55 * half * (1 - Math.cos(t * 0.42)) * Math.min(1, t / 4);
    }

    /** The opening in the ground, down to the slope of what fell in. */
    private boolean shaft(double a, double b, double c, boolean rough) {
        double q = Math.hypot(a / mouth, c / lintel);
        if (rough) {
            q += 0.16 * lumps(6, a, 0, c, 2.5);
        }
        // Wider at its foot than where the ground broke off.
        return q < 1 + 0.12 * Math.min(4, -b) && b < 3 && b > slope(c) + (rough && Math.abs(a) > 1.4 ? 1.2 * Math.max(0, lumps(7, a, 0, c, 2)) : 0);
    }

    /** Where the roof is gone over the middle of the cave too. */
    private boolean sky(double a, double b, double c, boolean rough) {
        double q = Math.hypot((a - cx) / half, (c - cz) / (deep - cz)) / SKY;
        if (rough) {
            q += 0.18 * lumps(10, a, 0.4 * b, c, 3.5) + 0.06 * lumps(11, a, b, c, 1.6);
        }
        return q < 1;
    }

    /** On down from there to the middle of the cave, under its roof. */
    private boolean slide(double a, double b, double c, boolean rough) {
        double at = (a - cx * c / cz) / (0.85 * mouth);
        if (rough) {
            at *= 1 + 0.22 * lumps(8, 0, b, c, 2.5);
        }
        return Math.abs(at) < 1 && b < slope(c) + 3.6 * (1 - 0.35 * at * at) + (rough ? 0.6 * lumps(9, a, 0, c, 2) : 0);
    }

    /** How high what fell in lies: a block down with each step. */
    private double slope(double c) {
        return Math.max(-drop, -Math.max(0, Math.floor(c + lintel)));
    }

    // ------------------------------------------------------------------ cutting it out

    /** The middle of what somebody builds there: where, and looking out. */
    Spot spot(Spot s) {
        double[] m = Pen.at(null, seed, x, y, z, facing).world(middle()[0], -drop, middle()[1]);
        Lie lie = switch (s.lie()) {
            case BEACH, DROWNED, WINDING -> s.lie();
            default -> Lie.CAVE;
        };
        return s.as(lie).moved(m[0], m[1], m[2], facing);
    }

    private double[] middle() {
        return switch (shape) {
            case ALCOVE, UNDERCUT -> new double[]{0, (deep / 1.45 - clear()) / 2 + clear()};
            case CAVERN -> atMouth ? new double[]{bends(thick - 0.4), thick - 0.4} : new double[]{cx, cz};
            case CLEFT -> new double[]{winds(deep * 0.5), deep * 0.5};
            case SINK -> new double[]{cx, cz};
        };
    }

    /** Nothing of it is higher than this: a sinkhole goes on up through whatever ground there is over its edge. */
    private double top() {
        return shape != Shape.SINK ? high + 2 : open() ? SLOPE + 1 : 3;
    }

    private double clear() {
        return shape == Shape.ALCOVE ? CLEAR : 1.2;
    }

    /** Right outside it. */
    Place.Mouth before() {
        double[] m = pen(null).world(0, 0, -out() - 1);
        double in = shape == Shape.SINK ? lintel + 1 : shape == Shape.CAVERN ? 0.6 * thick : CLEAR;
        return new Place.Mouth(m[0], m[1], m[2], facing, out() + 1 + in, false);
    }

    /** Whether somebody with their feet there has come out of it, past what lies in its mouth, and that way: {@link Place.Mouth#outside} of {@link #before}. */
    boolean left(double px, double py, double pz) {
        return (px - x) * Math.cos(facing) + (pz - z) * Math.sin(facing) > out() + 0.5 && Math.abs(py - y) < Place.Mouth.LEVEL;
    }

    private double out() {
        return shape == Shape.SINK ? lintel + 0.9 : 1.5;
    }

    /** How far it all goes to the sides of there, over it and under it, in blocks. */
    int side() {
        double front = Math.max(middle()[1] + (shape == Shape.SINK ? lintel : 0), deep - middle()[1]);
        double wide = Math.max(half + Math.abs(cx - middle()[0]), shape == Shape.CAVERN ? Math.abs(middle()[0]) + mouth + 1 : 0);
        return (int) Math.ceil(Math.hypot(wide, front)) + 4;
    }

    int up() {
        return (int) Math.ceil(Math.max(high, drop + 1) + (open() ? SLOPE : 0)) + 3;
    }

    /** What it is in: rock from its walls, as it lies about. */
    Paint rock() {
        VoxelType[] r = rock;
        return (a, b, c) -> r[(int) (r.length * Dice.speck(seed, (int) Math.floor(a / 1.5), (int) Math.floor(b / 1.5), (int) Math.floor(c / 1.5)))];
    }

    /** Its frame on what somebody draws on. */
    private Pen pen(Canvas on) {
        return Pen.at(on, seed, x, y, z, facing);
    }

    /** Cuts it out, and leaves what fell from its roof. Whether that can be done without leaving something in the air. */
    boolean cut(Canvas on) {
        Pen p = pen(on);
        Paint stone = rock();
        // Where it is under water, so is all of it.
        double[] m = p.world(0, 1.5, shape == Shape.SINK ? -lintel - 2 : -2.5);
        int there = on.at(Canvas.cube(m[0]), Canvas.cube(m[1]), Canvas.cube(m[2]));
        VoxelType with = VoxelType.isWater(there) ? VoxelType.values()[there] : AIR;
        double wide = half + Math.abs(cx) + 3;
        double from = shape == Shape.SINK ? -lintel - 2 : -BEFORE;
        p.blocks(-wide, -drop - 2, from, wide, top() + 1, deep + 3, (a, b, c) -> {
            if (has(a, b, c, true)) {
                return with;
            }
            // A floor where there was a hole under it.
            return b < -drop && has(a, 0.5 - drop, c, false) && !solid(on, p, a, b, c) ? stone.at(a, b, c) : null;
        });
        double[] at = p.world(middle()[0], 0, middle()[1]);
        int far = side();
        if (!on.crumble(Math.max(on.x0 >> 2, (int) at[0] - far), Math.max(on.y0 >> 2, (int) Math.floor(y - drop) - 4), Math.max(on.z0 >> 2, (int) at[2] - far),
                Math.min((on.x1 >> 2) - 1, (int) at[0] + far), Math.min((on.y1 >> 2) - 1, (int) Math.ceil(y + top()) + 3), Math.min((on.z1 >> 2) - 1, (int) at[2] + far), with)) {
            return false;
        }
        Dice d = new Dice(seed);
        switch (shape) {
            case ALCOVE -> bank(p, d, stone);
            case SINK -> {
                // What fell in, as it lies on the way down.
                for (int k = 0; k < 3; k++) {
                    double s = d.sign() * (mouth - d.between(0.2, 0.9));
                    double c = d.between(-lintel + 1, lintel);
                    p.heap(s, c, d.between(0.9, 1.5), d.between(0.5, 1), stone);
                }
            }
            default -> {
            }
        }
        litter(p, d, stone);
        way(p);
        return true;
    }

    private static boolean solid(Canvas on, Pen p, double a, double b, double c) {
        double[] m = p.world(a, b, c);
        return !on.open(Canvas.cube(m[0]), Canvas.cube(m[1]), Canvas.cube(m[2]));
    }

    /** How high what came down from the brow lies along under it: nearly up to the brow, but for the gap at one end where one gets in. */
    private double bank(double a, double c) {
        double along = half - GAP - a * side;
        if (along < 0 || c < -4 || c > 3) {
            return 0;
        }
        double u = Math.min(1, Math.abs(a) / half);
        double t = (c + 0.6 - 0.7 * lumps(11, a, 0, 0, 4)) / (1.9 + 0.5 * lumps(12, a, 0, 0, 3));
        return (high * (1 - 0.35 * u * u * u * u) - 0.4) * (0.9 + 0.1 * lumps(13, a, 0, 0, 2.5)) * Math.min(1, along / 1.5) * (1 - t * t);
    }

    private void bank(Pen p, Dice d, Paint stone) {
        p.blocks(-half - 2, -2, -4, half + 2, high + 1, 3, (a, b, c) -> b < bank(a, c) ? stone.at(a, b, c) : null);
        for (int k = 0; k < 4; k++) {
            double a = d.between(-half, half - GAP - 1) * side;
            p.heap(a, d.between(-3.4, 0.4), d.between(1, 1.8), d.between(0.4, 0.9), stone);
        }
    }

    /** Blocks that came off the walls, near them, as they lie. */
    private void litter(Pen p, Dice d, Paint stone) {
        double b0 = -drop;
        double most = Math.min(1.7, 0.33 * half);
        for (int k = 0; k < 2 + (int) (half / 2.5); k++) {
            double t = d.unit() * 2 * Math.PI;
            double a;
            double c;
            switch (shape) {
                case ALCOVE, UNDERCUT -> {
                    // Not where one gets in.
                    double round = shape == Shape.ALCOVE ? 0.45 + 0.428 * t : t / 2;
                    a = half * 0.92 * Math.cos(round) * side;
                    c = deep * 0.9 * Math.sin(round);
                }
                case CLEFT -> {
                    c = d.between(2, deep * 0.9);
                    a = winds(c) + d.sign() * 0.85 * half;
                }
                default -> {
                    a = cx + half * 0.88 * Math.cos(t);
                    c = cz + (deep - cz) * 0.88 * Math.sin(t);
                }
            }
            Pen q = p.at(a, b0, c);
            q.heap(0, 0, d.between(0.5, most), d.between(0.35, 1), stone);
        }
    }

    /** Nothing may grow or drift into the way in. */
    private void way(Pen p) {
        switch (shape) {
            case ALCOVE -> {
                double a = side * (half - 0.5 * GAP);
                p.way(a - 0.9, 0.25, -4, a + 0.9, 2.5, 2.5);
            }
            case UNDERCUT -> p.way(-1, 0.25, -4, 1, 2.5, 1.5);
            case CLEFT -> p.way(-0.6, 0.25, -3, 0.6, 2.5, 2);
            case CAVERN -> {
                for (double c = -4; c < thick + 2; c += 1) {
                    double at = bends(c);
                    p.way(at - 0.7, 0.25, c, at + 0.7, 2.5, c + 1);
                }
            }
            case SINK -> {
                for (double c = -lintel - 2; c < drop - lintel; c += 1) {
                    p.way(-0.9, slope(c) + 0.25, c, 0.9, slope(c) + 2.75, c + 1);
                }
            }
        }
    }

    /** Whether it has no roof over what stands in it. */
    boolean open() {
        return atMouth && shape == Shape.SINK;
    }

    /** How far over its floor the ground is that one comes in from. */
    double rim() {
        return drop;
    }

    /** Just outside it, where one comes in: x, y, z. */
    double[] outside() {
        double a = shape == Shape.ALCOVE ? side * (half - 0.5 * GAP) : 0;
        return Pen.at(null, seed, x, y, z, facing).world(a, 0, shape == Shape.SINK ? -lintel - 2.5 : -4);
    }
}
