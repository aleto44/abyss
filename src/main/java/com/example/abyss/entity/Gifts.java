package com.example.abyss.entity;

import com.example.abyss.world.World;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

/**
 * What a body can do besides walk, jump and swim: from the artifacts its owner holds and has grown into them. Whoever keeps those
 * sets this before a tick ({@code play/Play}); the {@link Player} only moves by it. All of them work on every surface and every
 * wind, not just where they are most use.
 */
public final class Gifts {

    /** Something to hold on to and climb, or that carries a body up: a rope, a column of water that falls upwards. */
    public interface Climbs {
        /**
         * What there is to climb at a body's middle.
         *
         * @param out where its middle is, x and z, how far up and down it goes, and how fast it carries up by itself; and which way from there the wall is it hangs or stands at,
         *            x and z, 0 for none that is known, and how far that way it is that they hold it
         * @return false for nothing
         */
        boolean at(double x, double y, double z, double[] out);
    }

    /** How far grown in, 0 for not at all: sacs that slow a fall, a membrane to glide on, suckers for any wall, roots for any wood. */
    public float sacs;
    public float membrane;
    public float grip;
    public float roots;
    /** Something holds them so that nothing moves them but their own feet, and nothing at all in the air ({@link Anchor}). */
    public boolean anchored;
    /** Streaming through a wall: nothing stops them, and they go this way. */
    public boolean streaming;
    public float streamX;
    public float streamY;
    public float streamZ;
    public Climbs climbs;
    /** What of that is alive and takes them along: also through water. */
    public Climbs grips;
    /** How far their steps are heard, of what they would be. */
    public float tread = 1;

    // What injuries leave them: all as in a whole body until somebody sets it.
    /** How fast they walk, how high they jump and how fast they climb, of what they could; 0 for not at all. */
    public float pace = 1;
    public float leap = 1;
    public float climb = 1;
    /** How many times as long, on top of the usual, their legs take to get going and to turn. They stop as they always do. */
    public float stiff;
    /** Whether they can run, and whether they have the breath left to go on climbing. */
    public boolean runs = true;
    public boolean breathless;
    /** What iron on them does: how much slower and shorter a roll is, and how much of what holds a swimmer up is lost, 0 for as ever; and how loud it is at a step. */
    public float heavy;
    public float sinks;
    public float clanks;
    /** What cloth full of water does to a swimmer, 0 to 1; and how loud leather creaks at a step. */
    public float drags;
    public float creaks;
    /** They have lost a leg and have nothing to lean on: they go on the ground, or not at all. */
    public boolean crawls;

    // What moves them of what has grown into them, and is at work just now.
    /** Shins that are springs: how high they throw them, in blocks, 0 for none; and how far they are pressed together, 0 to 1. */
    public float springs;
    public float coil;
    /** How hard they sprang this tick, 0 to 1; 0 for not at all. */
    public float sprang;
    /** How many times what they weigh they weigh now: the breath draws at tidal blood. */
    public float weight = 1;
    /** Whether they are a boulder, and lie where they lie or roll where it goes down; and how far they have rolled, in radians. */
    public boolean stone;
    public float turned;
    /** A line that holds them, from where, and how long it is; and how strong it is: how fast it reels them in. */
    public boolean line;
    public double lineX;
    public double lineY;
    public double lineZ;
    public double lineLong;
    public double lineMost = 12;
    /**
     * The line is a rope in their hands that holds somewhere: {@link #line} is only for as long as they hang on it, and {@link Player} sees to that. On their feet it is slack. They climb
     * it by their own strength, and at the top, where it goes over an edge that lies {@link #tiedX} and {@link #tiedZ} from there, get up onto that.
     */
    public boolean tied;
    public float tiedX;
    public float tiedZ;
    public float reels = 4;
    /** Head first into whatever is there, for so many seconds more, and which way. */
    public float rams;
    public float ramX;
    public float ramZ;
    /** Whether there is a hand to catch an edge with, going by. */
    public boolean catches;
    /** Whether they know to keep low by an edge while the breath rushes up round it, so that it doesn't lift them there. */
    public boolean braced;
    /** Whether something threw them that carries on in the air, until they come down. */
    public boolean thrown;
    /** Whether they hold an umbrella up: they fall slowly under it, and the wind takes them. */
    public boolean umbrella;

    /** What they are at, for whoever draws them. */
    public enum Way {FOOT, CLIMB, OVER, CLING, GLIDE, FLOAT, STREAM, SWING, HANG, HELD}

    public Way way = Way.FOOT;
    /** Towards the wall they cling to. */
    public float wallX;
    public float wallZ;

    public final double[] rope = new double[8];

    /**
     * Whether there is something to hold on to within reach of a body's hands: a wall, the one it faces before any other, or for roots a branch overhead. Sets which
     * way it is.
     */
    boolean holds(World world, Body b, float yaw, boolean woodOnly) {
        for (int k = 0; k < 4; k++) {
            int[] w = faced(yaw, k);
            if (hands(world, b, w, woodOnly)) {
                wallX = w[0];
                wallZ = w[1];
                return true;
            }
        }
        if (woodOnly && solid(world, b.x, b.y + b.height + 0.15, b.z, true)) {
            wallX = 0;
            wallZ = 0;
            return true;
        }
        return false;
    }

    private static boolean hands(World world, Body b, int[] w, boolean woodOnly) {
        double x = b.x + w[0] * (b.halfWidth + 0.18);
        double z = b.z + w[1] * (b.halfWidth + 0.18);
        for (double up = 0.5; up <= 1.6; up += 0.35) {
            if (solid(world, x, b.y + up, z, woodOnly)) {
                return true;
            }
        }
        return false;
    }

    private static final int[][] WAYS = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};

    /** The four ways, from the one that a body faces to the one behind it. */
    private static int[] faced(float yaw, int k) {
        int first = Math.floorMod(Math.round(yaw / 90), 4);
        boolean right = yaw - 90 * Math.round(yaw / 90) > 0;
        return WAYS[first + (k == 0 ? 0 : k == 3 ? 2 : k == 1 == right ? 1 : 3) & 3];
    }

    /** Whether the wall they face ends just over their feet: they are at its top, and have only to heave themselves over. Sets which way it is. */
    boolean brink(World world, Body b, float yaw, boolean woodOnly) {
        int[] w = faced(yaw, 0);
        double x = b.x + w[0] * (b.halfWidth + 0.18);
        double z = b.z + w[1] * (b.halfWidth + 0.18);
        if ((solid(world, x, b.y + 0.02, z, woodOnly) || solid(world, x, b.y + 0.26, z, woodOnly)) && !hands(world, b, w, false)) {
            wallX = w[0];
            wallZ = w[1];
            return true;
        }
        return false;
    }

    /** How high over their feet the hands are that hold an edge or a line. */
    static final double HANDS = 2.05;

    /**
     * The edge of something within reach over them, wherever they look: how high it is and which way ({@link #wallX}, {@link #wallZ}); NaN for none.
     *
     * @param from how far over their feet to look for it, and {@code to}
     */
    double edge(World world, Body b, double from, double to) {
        double[][] ways = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (double[] w : ways) {
            double x = b.x + w[0] * (b.halfWidth + 0.24);
            double z = b.z + w[1] * (b.halfWidth + 0.24);
            for (double up = to; up >= from; up -= 0.25) {
                double y = Math.floor((b.y + up) * 4) / 4;
                if (solid(world, x, y - 0.12, z, false) && !Body.overlapsSolid(world, x - 0.1, y + 0.02, z - 0.1, x + 0.1, y + 0.6, z + 0.1)
                        && !Body.overlapsSolid(world, b.x - 0.15, y - 0.3, b.z - 0.15, b.x + 0.15, y + 0.2, b.z + 0.15)) {
                    wallX = (float) w[0];
                    wallZ = (float) w[1];
                    return y;
                }
            }
        }
        return Double.NaN;
    }

    private static boolean solid(World world, double x, double y, double z, boolean woodOnly) {
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        int id = world.getBlock(bx, by, bz);
        if (id == VoxelType.FINE.ordinal()) {
            id = world.getCube(bx, by, bz, FineBlocks.sub((int) ((x - bx) * 4), (int) ((y - by) * 4), (int) ((z - bz) * 4)));
        }
        return id > 0 && VoxelType.isSolid(id) && (!woodOnly || wood(id));
    }

    /** What roots take hold of. */
    public static boolean wood(int id) {
        VoxelType t = VoxelType.byId(id);
        return t == VoxelType.WOOD || t == VoxelType.BARK || t == VoxelType.DEADWOOD || t == VoxelType.ROTWOOD || t == VoxelType.VINE || t == VoxelType.LEAVES;
    }
}
