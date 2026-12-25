package com.example.abyss.mob;

import com.example.abyss.life.Affine;

/**
 * A place on something solid, and which way is out of it: for whatever sits on walls, hangs from ceilings and goes along both.
 *
 * @param nx away from the rock there, of length one
 */
record Hold(double x, double y, double z, float nx, float ny, float nz) {

    /** The directions a place is felt all round in. */
    private static final float[][] ROUND = new float[26][];

    static {
        int n = 0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                for (int k = -1; k <= 1; k++) {
                    if (i != 0 || j != 0 || k != 0) {
                        float l = (float) Math.sqrt(i * i + j * j + k * k);
                        ROUND[n++] = new float[]{i / l, j / l, k / l};
                    }
                }
            }
        }
    }

    /** Where a line first meets something solid, up to so far; or null. */
    static Hold onto(Pit pit, double x, double y, double z, double dx, double dy, double dz, double far) {
        if (pit.missing(x, y, z) || pit.blocked(x, y, z)) {
            return null;
        }
        double d = pit.cast(x, y, z, dx, dy, dz, far);
        if (d >= far - 1e-3) {
            return null;
        }
        double hx = x + dx * d;
        double hy = y + dy * d;
        double hz = z + dz * d;
        if (pit.missing(hx + dx * 0.1, hy + dy * 0.1, hz + dz * 0.1)) {
            return null;
        }
        float[] n = out(pit, hx - dx * 0.05, hy - dy * 0.05, hz - dz * 0.05, -dx, -dy, -dz);
        return new Hold(hx, hy, hz, n[0], n[1], n[2]);
    }

    /** Which way it is out into the open from a place on a face; as it was asked from where that can't be told. */
    private static float[] out(Pit pit, double x, double y, double z, double ax, double ay, double az) {
        double bx = ax * 1.5;
        double by = ay * 1.5;
        double bz = az * 1.5;
        for (double r = 0.55; r < 1.4; r += 0.7) {
            for (float[] d : ROUND) {
                int s = pit.blocked(x + d[0] * r, y + d[1] * r, z + d[2] * r) ? -1 : 1;
                bx += d[0] * s;
                by += d[1] * s;
                bz += d[2] * s;
            }
        }
        double l = Math.sqrt(bx * bx + by * by + bz * bz);
        if (l < 0.5 || bx * ax + by * ay + bz * az < 0) {
            return new float[]{(float) ax, (float) ay, (float) az};
        }
        return new float[]{(float) (bx / l), (float) (by / l), (float) (bz / l)};
    }

    /** The nearest face to a place in the open, among so many directions; or null for none within reach. */
    static Hold near(Pit pit, double x, double y, double z, double far) {
        Hold best = null;
        double least = far;
        for (float[] d : ROUND) {
            Hold h = onto(pit, x, y, z, d[0], d[1], d[2], least);
            if (h != null) {
                least = Deep.far(h.x - x, h.y - y, h.z - z);
                best = h;
            }
        }
        return best;
    }

    /** So far on along the face, in a direction, round corners and over edges; or null where it can't go on. */
    Hold on(Pit pit, double dx, double dy, double dz, double step) {
        double dot = dx * nx + dy * ny + dz * nz;
        dx -= nx * dot;
        dy -= ny * dot;
        dz -= nz * dot;
        double l = Deep.far(dx, dy, dz);
        if (l < 1e-4) {
            return null;
        }
        dx /= l;
        dy /= l;
        dz /= l;
        double sx = x + nx * 0.45;
        double sy = y + ny * 0.45;
        double sz = z + nz * 0.45;
        if (pit.blocked(sx, sy, sz)) {
            return null;
        }
        Hold wall = onto(pit, sx, sy, sz, dx, dy, dz, step + 0.3);
        if (wall != null) {
            return wall; // into a corner, and up it
        }
        double tx = sx + dx * step;
        double ty = sy + dy * step;
        double tz = sz + dz * step;
        Hold flat = onto(pit, tx, ty, tz, -nx, -ny, -nz, 1.5);
        if (flat != null) {
            return flat;
        }
        // Over an edge.
        return onto(pit, tx - nx * 0.95, ty - ny * 0.95, tz - nz * 0.95, -dx, -dy, -dz, step + 1);
    }

    /** Stands a figure there with its feet to the rock, looking along a direction, from the camera. */
    Affine stand(Affine a, double cx, double cy, double cz, double fx, double fy, double fz, float scale) {
        return basis(a, x - cx, y - cy, z - cz, fx, fy, fz, nx, ny, nz, scale);
    }

    /** Puts a figure somewhere with its front (+z) along f and its top (+y) as near to u as that leaves it. */
    static Affine basis(Affine a, double x, double y, double z, double fx, double fy, double fz, double ux, double uy, double uz, float scale) {
        double l = Math.max(1e-6, Deep.far(fx, fy, fz));
        fx /= l;
        fy /= l;
        fz /= l;
        double lx = uy * fz - uz * fy;
        double ly = uz * fx - ux * fz;
        double lz = ux * fy - uy * fx;
        l = Deep.far(lx, ly, lz);
        if (l < 1e-4) {
            // It looks straight up along itself: any side will do.
            lx = Math.abs(fy) < 0.9 ? -fz : 1;
            ly = 0;
            lz = Math.abs(fy) < 0.9 ? fx : 0;
            double dot = lx * fx + lz * fz;
            lx -= dot * fx;
            ly -= dot * fy;
            lz -= dot * fz;
            l = Math.max(1e-6, Deep.far(lx, ly, lz));
        }
        lx /= l;
        ly /= l;
        lz /= l;
        a.ax = (float) lx * scale;
        a.ay = (float) ly * scale;
        a.az = (float) lz * scale;
        a.bx = (float) (fy * lz - fz * ly) * scale;
        a.by = (float) (fz * lx - fx * lz) * scale;
        a.bz = (float) (fx * ly - fy * lx) * scale;
        a.cx = (float) fx * scale;
        a.cy = (float) fy * scale;
        a.cz = (float) fz * scale;
        a.x = (float) x;
        a.y = (float) y;
        a.z = (float) z;
        return a;
    }
}
