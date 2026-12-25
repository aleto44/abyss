package com.example.abyss.mob;

/**
 * The way a long thing came, from where it began: what follows it goes exactly there, and it can go back along it but not turn round in it. Each point has a place
 * and which way is out of what it lies on.
 */
final class Track {

    /** Blocks between two points of it. */
    static final double STEP = 0.2;
    private double[] p = new double[6 * 128];
    private int n;

    void clear() {
        n = 0;
    }

    void add(double x, double y, double z, double nx, double ny, double nz) {
        if (n * 6 == p.length) {
            p = java.util.Arrays.copyOf(p, p.length * 2);
        }
        int i = n++ * 6;
        p[i] = x;
        p[i + 1] = y;
        p[i + 2] = z;
        p[i + 3] = nx;
        p[i + 4] = ny;
        p[i + 5] = nz;
    }

    /** Goes on in a straight line to a place, in steps. */
    void to(double x, double y, double z, double nx, double ny, double nz) {
        if (n == 0) {
            add(x, y, z, nx, ny, nz);
            return;
        }
        int i = (n - 1) * 6;
        double ax = p[i];
        double ay = p[i + 1];
        double az = p[i + 2];
        double d = Deep.far(x - ax, y - ay, z - az);
        int many = (int) (d / STEP);
        double bx = p[i + 3];
        double by = p[i + 4];
        double bz = p[i + 5];
        for (int k = 1; k <= many; k++) {
            double s = k * STEP / d;
            add(ax + (x - ax) * s, ay + (y - ay) * s, az + (z - az) * s, bx + (nx - bx) * s, by + (ny - by) * s, bz + (nz - bz) * s);
        }
    }

    /** What comes after so far along it is forgotten. */
    void cut(double length) {
        n = Math.clamp((int) (length / STEP) + 1, 0, n);
    }

    /** What was before so far along it is forgotten; how much that was. */
    double drop(double length) {
        int k = Math.clamp((int) (length / STEP), 0, Math.max(0, n - 2));
        System.arraycopy(p, k * 6, p, 0, (n - k) * 6);
        n -= k;
        return k * STEP;
    }

    double length() {
        return Math.max(0, n - 1) * STEP;
    }

    /** The place so far along it, and which way is out there; straight on where it hasn't been yet. */
    void at(double s, double[] out) {
        double f = s / STEP;
        int i = Math.clamp((int) Math.floor(f), 0, Math.max(0, n - 2));
        int j = Math.min(n - 1, i + 1);
        f -= i;
        for (int k = 0; k < 6; k++) {
            double a = p[i * 6 + k];
            double b = p[j * 6 + k];
            out[k] = a + (b - a) * (k < 3 ? f : Math.clamp(f, 0, 1));
        }
    }
}
