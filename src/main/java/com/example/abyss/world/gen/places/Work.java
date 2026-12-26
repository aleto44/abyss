package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.places.Place.Dead;
import com.example.abyss.world.gen.places.Place.Good;
import com.example.abyss.world.gen.places.Place.Holder;
import com.example.abyss.world.gen.places.Place.Lit;
import com.example.abyss.world.gen.places.Place.Loose;
import com.example.abyss.world.gen.places.Place.Moving;
import com.example.abyss.world.gen.places.Place.Pose;
import com.example.abyss.world.gen.places.Place.Refuge;
import com.example.abyss.world.gen.places.Place.Role;
import com.example.abyss.world.gen.places.Place.What;
import com.example.abyss.world.gen.places.Place.Works;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;

import static com.example.abyss.world.voxel.VoxelType.AIR;

/** A place while it is being made: the canvas, what is known of it, and what has been put in it so far. */
final class Work {

    /** Builds a sort of place on a spot. */
    interface Builder {
        /** @return whether it could: false if the ground there won't do, and then nothing is built */
        boolean build(Work w);
    }

    final Canvas on;
    final Spot spot;
    final Story story;
    final Dice dice;
    /** Its paints: what its maker built with, as old as it is. */
    final Stuff stuff;
    final List<Holder> holders = new ArrayList<>();
    final List<Dead> dead = new ArrayList<>();
    final List<Loose> loose = new ArrayList<>();
    final List<Moving> moving = new ArrayList<>();
    final List<Refuge> refuges = new ArrayList<>();
    final List<Lit> lit = new ArrayList<>();
    final List<Place.Post> posts = new ArrayList<>();
    /** Where one gets in: x, y, z, and which way that faces. */
    double[] door;
    double facing;
    /** What stands there, for what comes down on it and grows over it: the middle of its floor, half its width and depth, and how high it is. */
    record Body(Pen p, double hx, double high, double hz) {
    }

    /** The furthest voxels it shows in, in blocks. */
    int seen = 4;
    Body body;
    /** The room one comes for, if it has one. */
    Refuge main;
    /** Nobody walks there: it is got to on a rope, or from the air. */
    boolean climbed;
    /** Nobody walks there either, for there is rock all round it: one is taken there from somewhere else ({@link Elsewhere}). */
    boolean sealed;
    /** What its layer does to it, beyond the usual ({@link Reclaim}): 0 for nothing. */
    double reclaim = 1;
    /** The hollow that was cut out for it; null in a cave that was there, and in the open. */
    final Hollow in;
    /** Where one comes out of what somebody dug for themselves; null if they didn't, or if it is in a hollow that has one. */
    Place.Mouth mouth;
    /** Whether it stands only where there is rock or wood overhead. */
    final boolean roofed;

    Work(Canvas on, Spot spot, Story story, Hollow in, boolean roofed) {
        this.on = on;
        this.spot = spot;
        this.story = story;
        this.in = in;
        this.roofed = roofed;
        dice = new Dice(Dice.of(spot.hash(), 0x5707E, 0, 0));
        stuff = new Stuff(story, dice.fork(1).next()).in(spot.layer());
    }

    /** A pen at a spot of the world, its front looking {@code facing}. */
    Pen pen(double x, double y, double z, double facing) {
        return Pen.at(on, dice.fork(2).next(), x, y, z, facing);
    }

    /** One gets in here: a spot of a frame, whose front is the way in. */
    void door(Pen p, double x, double y, double z) {
        door = p.world(x, y, z);
        facing = p.facing(0);
    }

    /** One goes in through here, a doorway in the frame's front wall at {@code z}, standing on {@code y}. */
    void doorway(Pen p, double x, double y, double z) {
        passage(p, x, y, z);
        door(p, x, y, z - 1);
    }

    /** A doorway stays clear, and so does the way up to it. Where the ground before it is higher, it is worn down to it, a step at a time. */
    void passage(Pen p, double x, double y, double z) {
        for (int k = 0; k < 8; k++) {
            double out = z - 0.1 - 0.5 * k;
            double at = y + 0.5 * k;
            double g = p.ground(x, out - 0.25, at + 3, 1);
            if (Double.isNaN(g) || g <= at + 0.1) {
                break;
            }
            p.through().fill(x - 0.65, at, out - 0.5, x + 0.65, at + 2.4, out, AIR);
        }
        p.way(x - 0.5, y + 0.25, z - 1.5, x + 0.5, y + 2.25, z + 1.25);
    }

    void body(Pen p, double hx, double high, double hz) {
        body = new Body(p, hx, high, hz);
    }

    // ------------------------------------------------------------------ what is in it

    /**
     * Something with things in it, already drawn.
     *
     * @param wide  how wide, high and deep it is
     * @param angle which way its front looks, from the frame's front round to the right
     */
    void holder(Pen p, What what, double x, double y, double z, double wide, double high, double deep, double angle) {
        double[] m = p.world(x, y, z);
        double left = switch (story.ending()) {
            case ROBBED -> 0.25;
            case FLOODED -> 0.6;
            case CRUSHED -> 0.8;
            default -> 1;
        };
        holders.add(new Holder(what, m[0], m[1], m[2], wide / 2, high / 2, deep / 2, p.facing(angle), dice.fork(100 + holders.size()).next(), left));
    }

    /** A box that whoever robbed the place missed: nothing of what it held is gone. */
    void stash(Pen p, double x, double y, double z, double wide, double high, double deep) {
        double[] m = p.world(x, y, z);
        holders.add(new Holder(What.CHEST, m[0], m[1], m[2], wide / 2, high / 2, deep / 2, p.facing(0), dice.fork(100 + holders.size()).next(), 1));
    }

    void dead(Pen p, double x, double y, double z, double angle, Pose pose) {
        double[] m = p.world(x, y, z);
        dead.add(new Dead(m[0], m[1], m[2], p.facing(angle), pose, dice.fork(200 + dead.size()).next()));
    }

    void loose(Pen p, Role role, double x, double y, double z) {
        double[] m = p.world(x, y, z);
        Dice d = dice.fork(300 + loose.size());
        loose.add(new Loose(role, m[0], m[1], m[2], (float) (d.unit() * 2 * Math.PI), d.next()));
    }

    void moving(Pen p, Works what, double x, double y, double z, double angle, double size) {
        double[] m = p.world(x, y, z);
        moving.add(new Moving(what, m[0], m[1], m[2], p.facing(angle), size));
    }

    /** A flame at a spot of a frame lights so many blocks round it, if anybody is there to feed it. */
    void lit(Pen p, double x, double y, double z, double far) {
        lit(p, x, y, z, far, false);
    }

    /** The same, of a fire one gets warm by. */
    void fire(Pen p, double x, double y, double z, double far) {
        lit(p, x, y, z, far, true);
    }

    private void lit(Pen p, double x, double y, double z, double far, boolean fire) {
        if (story.kept()) {
            double[] m = p.world(x, y, z);
            lit.add(new Lit(m[0], m[1], m[2], far, fire));
        }
    }

    /**
     * A spot for one of those who keep it, if anybody does.
     *
     * @param who   which of them, or -1 for a guest
     * @param angle which way they look, from the frame's front round to the right; for a bed, where their feet are
     */
    void post(Pen p, Place.Task task, int who, double x, double y, double z, double angle) {
        if (story.kept()) {
            double[] m = p.world(x, y, z);
            posts.add(new Place.Post(task, who, m[0], m[1], m[2], p.facing(angle)));
        }
    }

    /** The room between these spots of a frame is the one somebody comes for, with a roof on it still or without. */
    void main(Pen p, double x0, double y0, double z0, double x1, double y1, double z1) {
        double[] m = p.world((x0 + x1) / 2, y0, (z0 + z1) / 2);
        main = new Refuge(Good.ROOF, false, m[0], m[1], m[2], (x1 - x0) / 2, y1 - y0, (z1 - z0) / 2, p.facing(0));
    }

    /** The room between these spots of a frame does whoever is in it some good. */
    void refuge(Pen p, Good good, double x0, double y0, double z0, double x1, double y1, double z1) {
        double[] m = p.world((x0 + x1) / 2, y0, (z0 + z1) / 2);
        refuges.add(new Refuge(good, false, m[0], m[1], m[2], (x1 - x0) / 2, y1 - y0, (z1 - z0) / 2, p.facing(0)));
    }

    /** The same for a round room, as far out from the middle of a frame. */
    void refuge(Pen p, Good good, double r, double y0, double y1) {
        double[] m = p.world(0, y0, 0);
        refuges.add(new Refuge(good, true, m[0], m[1], m[2], r, y1 - y0, r, p.facing(0)));
    }

    // ------------------------------------------------------------------ the ground

    /** How high one stands or swims at a spot: the ground there, or the top of the water over it. NaN if there is none near. */
    double top(double x, double z, double y) {
        double g = on.floor(x, z, y, 7, 9);
        if (Double.isNaN(g)) {
            return g;
        }
        int cx = Canvas.cube(x);
        int cy = Canvas.cube(g + 0.01);
        int cz = Canvas.cube(z);
        while (cy < on.y1 && VoxelType.isWater(on.at(cx, cy, cz))) {
            cy++;
        }
        return cy / 4.0;
    }

    /** What has rock or wood within so many blocks over it is under a roof. */
    static final double ROOF = 45;

    /** Ground looked over for building on: how high it is, how uneven, and which way is best. */
    record Site(double x, double y, double z, double facing, double rough) {
    }

    /**
     * The flattest ground near the spot for something so wide and deep, clear of trunks and rock, with so much room over it.
     *
     * @param wide  the front's width, and how far back it goes, in blocks
     * @param within how far from the spot to look
     * @param rough how uneven it may be: the most between its highest and lowest, in blocks
     * @param turn  how far it may face from the way the spot does, in radians
     * @return where its middle goes, on the highest of the ground there, or null if there is none
     */
    Site level(double wide, double deep, double high, double within, double rough, double turn) {
        Dice d = dice.fork(3);
        if (in != null) {
            // It was cut out to fit: no need to look far.
            within = Math.min(within, 4);
            turn = Math.min(turn, 0.25);
        }
        Site best = null;
        double least = Double.MAX_VALUE;
        for (int k = 0; k < 40; k++) {
            double r = k == 0 ? 0 : within * Math.sqrt(d.unit());
            double a = d.unit() * 2 * Math.PI;
            double x = spot.x() + r * Math.cos(a);
            double z = spot.z() + r * Math.sin(a);
            double facing = spot.facing() + (k == 0 ? 0 : d.between(-turn, turn));
            Site s = look(x, z, facing, wide, deep, high, rough);
            if (s != null && s.rough + 0.05 * r < least) {
                least = s.rough + 0.05 * r;
                best = s;
            }
        }
        return best;
    }

    /** That ground, if it will do. */
    Site look(double x, double z, double facing, double wide, double deep, double high, double rough) {
        double y = on.floor(x, z, spot.y(), 7, 9);
        if (Double.isNaN(y) || roofed && on.over(x, y, z, ROOF) >= ROOF) {
            return null;
        }
        double c = Math.cos(facing);
        double s = Math.sin(facing);
        double lo = y;
        double hi = y;
        int nx = Math.max(2, (int) Math.round(wide));
        int nz = Math.max(2, (int) Math.round(deep));
        for (int j = 0; j <= nz; j++) {
            for (int i = 0; i <= nx; i++) {
                double u = (i / (double) nx - 0.5) * wide;
                double v = (j / (double) nz - 0.5) * deep;
                double px = x + u * s - v * c;
                double pz = z - u * c - v * s;
                double g = on.floor(px, pz, y + 0.1, rough, rough + 0.1);
                if (Double.isNaN(g)) {
                    return null;
                }
                lo = Math.min(lo, g);
                hi = Math.max(hi, g);
                if (hi - lo > rough) {
                    return null;
                }
                boolean corner = roofed && (i == 0 || i == nx) && (j == 0 || j == nz);
                double most = corner ? ROOF : high;
                double over = on.over(px, g, pz, most);
                if (over < high || corner && over >= ROOF) {
                    return null;
                }
            }
        }
        return new Site(x, hi, z, facing, hi - lo);
    }
}
