package com.example.abyss.item;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/**
 * Something set up in the world that does its work there: a rope hanging down, a peg in the rock, half a door standing, a boulder nailed in the
 * air, a jar open, a keg with its fuse burning. It is there for everybody and saved with the world.
 */
public final class Device {

    public Item item;
    public final double x;
    public final double y;
    public final double z;
    /** Radians. */
    public final float yaw;
    /** The world's age when it was set up; for a rope that is tied or hooked to something, how far behind it that is. */
    public final double since;
    /** What is particular to its kind: how far down a rope has got, how high a column of water stands, whether a keg has gone off, whether a peg is in a wall (0), the ground (1) or overhead (-1). */
    public double extent;

    public Device(Item item, double x, double y, double z, float yaw, double since, double extent) {
        this.item = item;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.since = since;
        this.extent = extent;
    }

    /** Whether it is a rope that hangs down, and can be climbed. */
    public boolean rope() {
        return kind() == Kind.ENDLESS_ROPE || kind() == Kind.COIL || kind() == Kind.GRAPNEL;
    }

    public Kind kind() {
        return item.kind();
    }

    public void write(DataOutput out) throws IOException {
        item.write(out);
        out.writeDouble(x);
        out.writeDouble(y);
        out.writeDouble(z);
        out.writeFloat(yaw);
        out.writeDouble(since);
        out.writeDouble(extent);
    }

    public static Device read(DataInput in) throws IOException {
        Item item = Item.read(in);
        double x = in.readDouble();
        double y = in.readDouble();
        double z = in.readDouble();
        float yaw = in.readFloat();
        double since = in.readDouble();
        double extent = in.readDouble();
        return item == null ? null : new Device(item, x, y, z, yaw, since, extent);
    }
}
