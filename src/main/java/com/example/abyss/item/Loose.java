package com.example.abyss.item;

import com.example.abyss.entity.Body;

/** A thing lying about, or falling: whoever left it there, it stays until somebody picks it up. */
public final class Loose extends Body {

    public final Item item;
    /** Radians. */
    public float yaw;
    /** It lies still: nothing is spent on it until something near it changes. */
    boolean rests;
    /** Whether it was seen to be clear of the ground since something near it changed. */
    boolean checked;
    /** It flew there and sticks, its point in what it met: how steeply down it points, in radians. */
    public boolean sticks;
    public float pitch;
    /** The world's age when it was put there. */
    public final double since;

    public Loose(Item item, double x, double y, double z, float yaw, double wide, double tall, double since) {
        super(Math.clamp(wide / 2, 0.05, 0.45), Math.clamp(tall, 0.08, 1.2), x, y, z);
        this.item = item;
        this.yaw = yaw;
        this.since = since;
    }

    /** Whether it has come to lie still. */
    public boolean rests() {
        return rests;
    }

    /** Something moves it: it falls and flies again as anything does. */
    public void wakes() {
        rests = checked = sticks = false;
    }

    /** It stays where it is, as it flew. */
    public void stick(float yaw, float pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
        sticks = rests = checked = true;
        vx = vy = vz = 0;
    }

    /** Something came up under it: it lies on that now. */
    public void lift(double to) {
        y = Math.max(y, to);
        prevY = y;
        vy = 0;
        rests = false;
        checked = false;
    }
}
