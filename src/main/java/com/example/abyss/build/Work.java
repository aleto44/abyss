package com.example.abyss.build;

import com.example.abyss.item.Bag;
import com.example.abyss.item.Item;
import com.example.abyss.item.Stuff;
import com.example.abyss.world.voxel.VoxelType;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * One thing somebody built: a beam, what fills a gap, a door in it, a ladder. It is as many quarter cubes as it takes, and
 * those are in the world's blocks ({@link Works}), so one walks on it and sees it like anything else.
 */
public final class Work {

    /** Saved by name. */
    public enum Sort {
        BEAM("Beam"), PLANKS("Planks"), WOVEN("Woven branches"), STONES("Stones"), DOOR("Door"), WINDOW("Window"), LADDER("Ladder"),
        LIFT("Lift"), CHEST("Chest"), SHELF("Shelf"), LAMP("Lamp"), BANNER("Banner"),
        /** An artifact unfolded it ({@link Stair}): never built. */
        STAIR("Folding Stair"),
        /** What the layer grew over something: never built. */
        GROWTH("Overgrown");

        public final String label;

        Sort(String label) {
            this.label = label;
        }

        /** Whether it closes a gap. */
        public boolean fills() {
            return this == PLANKS || this == WOVEN || this == STONES;
        }

        /** Whether it opens one again. */
        public boolean opens() {
            return this == DOOR || this == WINDOW;
        }

        /** Whether it goes up or down from where it begins. */
        public boolean climbs() {
            return this == LADDER || this == LIFT;
        }

        /** Whether it is part of something else, that goes with it. */
        boolean on() {
            return opens() || this == GROWTH;
        }
    }

    public final Sort sort;
    /** What it took, of each {@link Stuff}. */
    public final int[] cost = new int[Stuff.values().length];
    /** What it is made of right now: a door's are elsewhere when it is open. */
    Cubes cubes = new Cubes();
    /** How many there were when it was built. */
    int whole;
    /** Its number, from when it stands. */
    int id;

    /** The ends of what is stretched, or the middle of what stands or hangs, in blocks. */
    public double ax;
    public double ay;
    public double az;
    public double bx;
    public double by;
    public double bz;

    /** The sheet something closes, or is cut into. */
    Plane plane;
    /** The cells of the sheet a door or a window takes up. */
    int b0;
    int c0;
    int b1;
    int c1;
    /** Which way off the sheet a door opens, and whether it is hung on the far side of the grid. */
    int side = 1;
    boolean far;
    /** How far open it is, in quarters, and where it is going. */
    int swing;
    int wants;
    /** Seconds since it moved last. */
    float swings;
    /** What was cut out of the fill for it: more than one cube to a cell where the sheet makes a step. */
    Cubes hole = new Cubes();
    /** The number of the fill it is cut into. */
    int in;

    /** What is in a chest, and what is on show on a shelf. */
    public Bag bag;
    public Item shown;
    /** Which colour a lamp or a banner has, and which way it looks, in radians. */
    public int colour;
    public float yaw;
    /** What grew over it carried it off its rock. */
    boolean carried;
    /** The world's age when it was built or last cut free, when something was last cut off it, and how far what grows on it was when it was looked at last. */
    double tended;
    double cut = -1e9;
    double grown;

    public Work(Sort sort) {
        this.sort = sort;
    }

    public int id() {
        return id;
    }

    public Cubes cubes() {
        return cubes;
    }

    /** The number of what it is part of, or grows on. */
    public int in() {
        return in;
    }

    /** Whether a lift is up. */
    public boolean atTop() {
        return swing == c1 - c0;
    }

    /** How far over its lowest a lift is, in quarter blocks. */
    public int height() {
        return swing;
    }

    public boolean open() {
        return wants > 0;
    }

    /** How far open it is, 0 to 1. */
    public float ajar() {
        return (float) swing / Works.OPEN;
    }

    /** What was cut out of the wall for it. */
    public Cubes hole() {
        return hole;
    }

    /** Whether a door is one to walk through: in a wall, and as high as a person. */
    public boolean upright() {
        return !plane.floor() && c1 - c0 >= 7;
    }

    /** What to call it. */
    public String name() {
        return sort != Sort.DOOR ? sort.label : plane.floor() ? "Hatch" : (c1 - c0) >= 7 ? "Door" : "Shutter";
    }

    void costs(Stuff s, double n) {
        cost[s.ordinal()] += (int) Math.max(1, Math.ceil(n - 0.05));
    }

    // ------------------------------------------------------------------ keeping

    void write(DataOutput out) throws IOException {
        out.writeUTF(sort.name());
        out.writeInt(id);
        for (int c : cost) {
            out.writeInt(c);
        }
        for (double d : new double[]{ax, ay, az, bx, by, bz}) {
            out.writeDouble(d);
        }
        out.writeBoolean(plane != null);
        if (plane != null) {
            out.writeByte(plane.axis());
            out.writeDouble(plane.at());
            out.writeDouble(plane.along());
            out.writeDouble(plane.up());
        }
        for (int i : new int[]{b0, c0, b1, c1, side, swing, wants, colour, whole, in}) {
            out.writeInt(i);
        }
        out.writeBoolean(far);
        out.writeBoolean(carried);
        out.writeFloat(yaw);
        out.writeDouble(tended);
        out.writeDouble(cut);
        out.writeDouble(grown);
        out.writeBoolean(shown != null);
        if (shown != null) {
            shown.write(out);
        }
        out.writeInt(cubes.size());
        for (int i = 0; i < cubes.size(); i++) {
            out.writeLong(cubes.at.get(i));
            out.writeByte(cubes.what.get(i));
        }
        out.writeInt(hole.size());
        for (int i = 0; i < hole.size(); i++) {
            out.writeLong(hole.at.get(i));
        }
        out.writeInt(bag == null ? 0 : bag.high);
        if (bag != null) {
            bag.write(out);
        }
    }

    static Work read(DataInput in) throws IOException {
        Work w = new Work(Sort.valueOf(in.readUTF()));
        w.id = in.readInt();
        for (int i = 0; i < w.cost.length; i++) {
            w.cost[i] = in.readInt();
        }
        w.ax = in.readDouble();
        w.ay = in.readDouble();
        w.az = in.readDouble();
        w.bx = in.readDouble();
        w.by = in.readDouble();
        w.bz = in.readDouble();
        if (in.readBoolean()) {
            w.plane = new Plane(in.readByte(), in.readDouble(), in.readDouble(), in.readDouble());
        }
        w.b0 = in.readInt();
        w.c0 = in.readInt();
        w.b1 = in.readInt();
        w.c1 = in.readInt();
        w.side = in.readInt();
        w.swing = in.readInt();
        w.wants = in.readInt();
        w.colour = in.readInt();
        w.whole = in.readInt();
        w.in = in.readInt();
        w.far = in.readBoolean();
        w.carried = in.readBoolean();
        w.yaw = in.readFloat();
        w.tended = in.readDouble();
        w.cut = in.readDouble();
        w.grown = in.readDouble();
        if (in.readBoolean()) {
            w.shown = Item.read(in);
        }
        for (int n = in.readInt(); n > 0; n--) {
            long key = in.readLong();
            w.cubes.put(key, in.readByte());
        }
        for (int n = in.readInt(); n > 0; n--) {
            w.hole.put(in.readLong(), VoxelType.PLANK.id());
        }
        int high = in.readInt();
        if (high > 0) {
            w.bag = new Bag(CHEST_WIDE, high, true);
            w.bag.read(in);
        }
        return w;
    }

    /** How many slots a chest has. */
    public static final int CHEST_WIDE = 8;
    public static final int CHEST_HIGH = 8;

    static VoxelType type(byte id) {
        return VoxelType.byId(id & 0xFF);
    }
}
