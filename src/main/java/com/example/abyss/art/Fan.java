package com.example.abyss.art;

/**
 * What a blade sweeps over: a flat piece of a disc round whoever swings it. {@code f} is ahead and {@code d} the way it goes, both of length one and square to each other;
 * it goes from the angle {@code from} to {@code to}, and is there from {@code near} to {@code far} off.
 */
public record Fan(double x, double y, double z, float[] f, float[] d, double from, double to, double near, double far) {

    /** Square to it. */
    public float[] square() {
        return new float[]{f[1] * d[2] - f[2] * d[1], f[2] * d[0] - f[0] * d[2], f[0] * d[1] - f[1] * d[0]};
    }

    /** How far along from a to b a line goes through it, 0 to 1; below 0 if it doesn't. */
    public double crosses(double ax, double ay, double az, double bx, double by, double bz) {
        float[] n = square();
        double a = (ax - x) * n[0] + (ay - y) * n[1] + (az - z) * n[2];
        double b = (bx - x) * n[0] + (by - y) * n[1] + (bz - z) * n[2];
        if (a > 0 == b > 0) {
            return -1;
        }
        double k = a / (a - b);
        return holds(ax + (bx - ax) * k, ay + (by - ay) * k, az + (bz - az) * k) ? k : -1;
    }

    /** Whether a place in its plane is in it. */
    public boolean holds(double px, double py, double pz) {
        px -= x;
        py -= y;
        pz -= z;
        double r = Math.sqrt(px * px + py * py + pz * pz);
        if (r < near || r > far) {
            return false;
        }
        double a = Math.atan2(px * d[0] + py * d[1] + pz * d[2], px * f[0] + py * f[1] + pz * f[2]);
        return a >= from && a <= to;
    }

    /** The way it points that far round. */
    public float[] ray(double a) {
        float c = (float) Math.cos(a);
        float s = (float) Math.sin(a);
        return new float[]{f[0] * c + d[0] * s, f[1] * c + d[1] * s, f[2] * c + d[2] * s};
    }

    /** The way the blade goes there. */
    public float[] moves(double a) {
        float c = (float) Math.cos(a);
        float s = (float) Math.sin(a);
        return new float[]{d[0] * c - f[0] * s, d[1] * c - f[1] * s, d[2] * c - f[2] * s};
    }
}
