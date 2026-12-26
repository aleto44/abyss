package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;

import java.util.Arrays;
import java.util.List;

/**
 * A shelter, or a place somebody left behind, as it stands on the ground of a seed: the blocks that differ from the bare ground, and what is in it for
 * whoever comes by. Made once ({@link Places}) and never changed: what a player takes or breaks is kept elsewhere.
 */
public final class Place {

    /** Something with things in it. */
    public enum What {CRATE, CHEST, BARREL, SHELF, SACK, STONE_BOX, POT}

    /**
     * A box, a shelf, a pot: where its middle is, how far it reaches from there, and which way its front looks.
     *
     * @param hash its own number: what is in it comes from that
     * @param worth how much of what it held is left, 0 to 1
     */
    public record Holder(What what, double x, double y, double z, double halfWidth, double halfHeight, double halfDepth, double facing, long hash, double worth) {
    }

    /** How the dead lie. */
    public enum Pose {BACK, SIDE, SAT}

    /**
     * Somebody who died there.
     *
     * @param x      what they sit or lie on, under their hips
     * @param facing which way they look, or, if they lie, their feet point
     */
    public record Dead(double x, double y, double z, double facing, Pose pose, long hash) {
    }

    /** What sort of thing lies about; which it is, the loot table says. */
    public enum Role {LIGHT, TOOL, STUFF, PRIZE}

    public record Loose(Role role, double x, double y, double z, float yaw, long hash) {
    }

    /**
     * What moves in it: the disc of stone that the breath shuts, the float whose hammer the tide lifts to a bell, a bell, and the handle by which one is rung. And
     * what one goes through to be somewhere else ({@link Elsewhere}): the hide in the old hut's doorway, and the top of a deep puddle, whose size is its number. And
     * a mule in its stall, for as long as it isn't on its way.
     */
    public enum Works {WIND_DOOR, TIDE_HAMMER, BELL, PULL, HIDE, DEEP, MULE}

    /**
     * @param x    where it turns, hangs or is taken hold of
     * @param size how big, in blocks: a door's or a bell's radius, how high the hammer is over the water
     */
    public record Moving(Works what, double x, double y, double z, double facing, double size) {
    }

    /** What a place does for whoever is in it. */
    public enum Good {
        /** Air to breathe, under water. */
        AIR,
        /** Never too hot. */
        COOL,
        /** Out of the wind, the rain and what falls. */
        ROOF
    }

    /**
     * A room that does that good.
     *
     * @param round  whether its wall goes round the middle, so that it has no corners
     * @param x      the middle of its floor
     * @param facing which way its front looks
     */
    public record Refuge(Good good, boolean round, double x, double y, double z, double halfWidth, double high, double halfDepth, double facing) {

        public boolean has(double px, double py, double pz) {
            double c = Math.cos(facing);
            double s = Math.sin(facing);
            double out = ((px - x) * c + (pz - z) * s) / halfDepth;
            double right = ((px - x) * s - (pz - z) * c) / halfWidth;
            return py >= y && py < y + high && (round ? out * out + right * right < 1 : Math.abs(out) < 1 && Math.abs(right) < 1);
        }

        /** Whether somebody with their feet there is in it, and not up on what came down in it. */
        public boolean holds(double px, double py, double pz) {
            return has(px, py + 0.4, pz) && has(px, py + Math.min(1.2, 0.75 * high), pz);
        }
    }

    /**
     * A flame that burns there, in a place that is kept: how far it lights, in blocks.
     *
     * @param fire whether one gets warm by it, and it isn't only a lamp
     */
    public record Lit(double x, double y, double z, double far, boolean fire) {
    }

    /** What there is to do at a spot for whoever lives there; {@link #RELIC} is where a blood relic of theirs stands, and {@link #WAY} only a spot they come through. */
    public enum Task {STANDS, SITS, SLEEPS, STIRS, SWEEPS, MENDS, WRITES, LEANS, LOOKS_OUT, HAMMERS, SCRAPES, READS, RELIC, WAY}

    /**
     * A spot in a place that is kept, for somebody of the house.
     *
     * @param who    which of them it is for, from 0; -1 for a guest
     * @param x      where their feet are, or what they sit or lie on begins under
     * @param facing which way they look there, or, if they lie, their feet point
     */
    public record Post(Task task, int who, double x, double y, double z, double facing) {
    }

    /**
     * Where one comes out of the hollow that a place is in, and which way that looks.
     *
     * @param deep how far in the place itself begins
     * @param dug  whether whoever stayed there dug it, and nothing else would have made it
     */
    public record Mouth(double x, double y, double z, double facing, double deep, boolean dug) {

        /** How much higher or lower than it somebody may stand right outside, in blocks. */
        static final double LEVEL = 3;

        /** Whether somebody with their feet there is outside, and came by it: not through a crack that leads somewhere else far below. */
        public boolean outside(double px, double py, double pz) {
            return out(px, pz) > -0.5 && Math.abs(py - y) < LEVEL;
        }

        /** Whether something is further in than what lies in the mouth itself; what somebody dug is no higher than they were, and over it is only rock. */
        public boolean inside(double px, double py, double pz) {
            return out(px, pz) < -deep && (!dug || py < y + LEVEL);
        }

        private double out(double px, double pz) {
            return (px - x) * Math.cos(facing) + (pz - z) * Math.sin(facing);
        }
    }

    /** Which of all places it is: always the same for the same one, and no two alike. */
    public final long key;
    /** What it is called: a shelter's name, or what sort of place it is ("camp"). */
    public final String name;
    public final Layer layer;
    public final Story story;
    /** Where one gets in, and which way it faces. */
    public final double x;
    public final double y;
    public final double z;
    public final double facing;
    /** Null where there was no need to cut a hollow, as in a cave. */
    public final Mouth mouth;
    public final List<Holder> holders;
    public final List<Dead> dead;
    public final List<Loose> loose;
    public final List<Moving> moving;
    public final List<Refuge> refuges;
    public final List<Lit> lit;
    /** Where those who keep it stand, sit and sleep; none in what was left behind. */
    public final List<Post> posts;
    /** All it changes lies between these blocks, both included: x, y, z of the lowest corner, then of the highest. */
    final int[] box;
    final List<Canvas.Piece> pieces;
    final List<Canvas.Far> far;

    Place(long key, String name, Layer layer, Story story, double[] door, double facing, Mouth mouth, List<Holder> holders, List<Dead> dead, List<Loose> loose,
          List<Moving> moving, List<Refuge> refuges, List<Lit> lit, List<Post> posts, int[] box, List<Canvas.Piece> pieces, List<Canvas.Far> far) {
        this.key = key;
        this.name = name;
        this.layer = layer;
        this.story = story;
        x = door[0];
        y = door[1];
        z = door[2];
        this.facing = facing;
        this.mouth = mouth;
        this.holders = List.copyOf(holders);
        this.dead = List.copyOf(dead);
        this.loose = List.copyOf(loose);
        this.moving = List.copyOf(moving);
        this.refuges = List.copyOf(refuges);
        this.lit = List.copyOf(lit);
        this.posts = List.copyOf(posts);
        this.box = box;
        this.pieces = pieces;
        this.far = far;
    }

    /** Whether somebody keeps it up. */
    public boolean kept() {
        return story.kept();
    }

    /** The lowest block of what it changed, and the highest: x, y, z each. */
    public int[] box() {
        return box.clone();
    }

    /** Whether whoever built it had a hand in a block: put something there, or cleared it. */
    public boolean built(int bx, int by, int bz) {
        int key = (by & 31) << 10 | (bz & 31) << 5 | bx & 31;
        for (Canvas.Piece p : pieces) {
            if (p.cx() == bx >> 5 && p.cy() == by >> 5 && p.cz() == bz >> 5) {
                return Arrays.binarySearch(p.keys(), key) >= 0;
            }
        }
        return false;
    }

    /** Whether a block is within the box it stands in. */
    public boolean around(int bx, int by, int bz) {
        return bx >= box[0] && by >= box[1] && bz >= box[2] && bx <= box[3] && by <= box[4] && bz <= box[5];
    }

    /** How many blocks it is made of. */
    public int size() {
        int n = 0;
        for (Canvas.Piece p : pieces) {
            n += p.keys().length;
        }
        return n;
    }
}
