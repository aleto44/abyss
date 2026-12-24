package com.example.abyss.light;

/** A light that stays where it is, burning or not: a street lamp, a candle on a table, a lantern somebody set down. */
public final class Lamp {

    public final double x;
    public final double y;
    public final double z;
    /** Its colour, and with it how strong it is: 1 for a good lantern's strongest channel. */
    public final float r;
    public final float g;
    public final float b;
    /** How far it reaches, in blocks. */
    public final float far;
    /** Whose it is, for whoever asks what lights a place; may be null. */
    public Object by;

    boolean lit;
    boolean gone;
    /** What it lights, once that has been worked out. */
    volatile Reach reach;
    /** That is being worked out, or is to be: the blocks round it are other than they were. */
    boolean waits;
    boolean working;
    boolean stale = true;

    Lamp(double x, double y, double z, float r, float g, float b, float far) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.r = r;
        this.g = g;
        this.b = b;
        this.far = far;
        glows(x - 0.8, y - 0.8, z - 0.8, x + 0.8, y + 0.8, z + 0.8);
    }

    /** The box of what glows when it burns, in the world: a flame that is part of the world's blocks is only as bright as its lamp says ({@code WorldShaders}). */
    float gx0;
    float gy0;
    float gz0;
    float gx1;
    float gy1;
    float gz1;

    public void glows(double x0, double y0, double z0, double x1, double y1, double z1) {
        gx0 = (float) x0;
        gy0 = (float) y0;
        gz0 = (float) z0;
        gx1 = (float) x1;
        gy1 = (float) y1;
        gz1 = (float) z1;
    }

    public boolean isGone() {
        return gone;
    }

    public boolean isLit() {
        return lit;
    }
}
