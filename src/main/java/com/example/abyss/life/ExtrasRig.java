package com.example.abyss.life;

/**
 * Puts pieces of a figure between places that move: a bone from here to there, an arm with its elbow, a skin between three points. Places are float triples in
 * blocks from the camera; how a body stands is given by the matrix of one of its joints.
 */
final class ExtrasRig {

    private ExtrasRig() {
    }

    /** Where a point of the body is that was made there, on a joint made at {@code (px, py, pz)}. */
    static float[] spot(Affine a, float px, float py, float pz, float x, float y, float z) {
        a = Cloth.near(a, x, y, z);
        return go(new float[]{a.x, a.y, a.z}, a, x - px, y - py, z - pz);
    }

    static float[] onChest(Affine[] at, float x, float y, float z) {
        return spot(at[Look.WAIST], 0, 30, 0, x, y, z);
    }

    static float[] onHips(Affine[] at, float x, float y, float z) {
        return spot(at[Look.HIPS], 0, 28, 0, x, y, z);
    }

    /** On the forearm of one side, 1 for the left. */
    static float[] onForearm(Affine[] at, int s, float x, float y, float z) {
        return spot(at[s > 0 ? Look.ELBOW_L : Look.ELBOW_R], s * 8.6f, 34, 0.4f, x, y, z);
    }

    /** So many units on from a place, along the axes of something. */
    static float[] go(float[] from, Affine a, float x, float y, float z) {
        return new float[]{from[0] + a.ax * x + a.bx * y + a.cx * z, from[1] + a.ay * x + a.by * y + a.cy * z, from[2] + a.az * x + a.bz * y + a.cz * z};
    }

    /** What way something is in the world that is given along the axes of something, in units. */
    static float[] way(Affine a, float x, float y, float z) {
        return go(new float[3], a, x, y, z);
    }

    /** The other way round: a way in the world as something sees it, in its units. */
    static float[] as(Affine a, float x, float y, float z) {
        float n = 1 / Math.max(1e-9f, a.bx * a.bx + a.by * a.by + a.bz * a.bz);
        return new float[]{(a.ax * x + a.ay * y + a.az * z) * n, (a.bx * x + a.by * y + a.bz * z) * n, (a.cx * x + a.cy * y + a.cz * z) * n};
    }

    static float[] mix(float[] a, float[] b, float t) {
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    static float[] minus(float[] a, float[] b) {
        return new float[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    static float[] plus(float[] a, float[] b, float times) {
        return new float[]{a[0] + b[0] * times, a[1] + b[1] * times, a[2] + b[2] * times};
    }

    static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    static float[] cross(float[] a, float[] b) {
        return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    static float far(float[] a) {
        return (float) Math.sqrt(dot(a, a));
    }

    static float[] unit(float[] a) {
        float n = far(a);
        return n < 1e-7f ? new float[]{0, 1, 0} : new float[]{a[0] / n, a[1] / n, a[2] / n};
    }

    static float ramp(float t, float from, float to) {
        return ease((t - from) / (to - from));
    }

    static float ease(float t) {
        t = Math.clamp(t, 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    /** Whether something is still on the body: what somebody has lost is made as small as nothing. */
    static boolean there(Affine a) {
        return a.bx * a.bx + a.by * a.by + a.bz * a.bz > 1e-9f;
    }

    /**
     * Lays a piece that was made along +y from its pivot, so many units long, from one place to another; it is stretched if that is further.
     *
     * @param unit   blocks a unit is across it
     * @param before what its +z goes towards, as far as that is square to it
     */
    static void bone(Affine a, float[] from, float[] to, float long_, float unit, float[] before) {
        float[] y = minus(to, from);
        float n = Math.max(1e-6f, far(y));
        float[] u = {y[0] / n, y[1] / n, y[2] / n};
        float[] z = unit(plus(before, u, -dot(before, u)));
        float[] x = cross(u, z);
        set(a, from, x, unit, u, n / long_, z, unit);
    }

    private static void set(Affine a, float[] at, float[] x, float sx, float[] y, float sy, float[] z, float sz) {
        a.ax = x[0] * sx;
        a.ay = x[1] * sx;
        a.az = x[2] * sx;
        a.bx = y[0] * sy;
        a.by = y[1] * sy;
        a.bz = y[2] * sy;
        a.cx = z[0] * sz;
        a.cy = z[1] * sz;
        a.cz = z[2] * sz;
        a.x = at[0];
        a.y = at[1];
        a.z = at[2];
    }

    /**
     * Stretches a flat piece over three places. It was made in x and y with its first corner at its pivot, the second one so far along x, the third at
     * {@code (cx, cy)}.
     */
    static void skin(Affine a, float[] p, float[] q, float[] r, float along, float cx, float cy, float unit) {
        float[] x = minus(q, p);
        for (int k = 0; k < 3; k++) {
            x[k] /= along;
        }
        float[] y = minus(r, p);
        for (int k = 0; k < 3; k++) {
            y[k] = (y[k] - x[k] * cx) / cy;
        }
        float[] n = cross(x, y);
        if (far(n) < 1e-9f) {
            a.set(HIDDEN);
            a.x = p[0];
            a.y = p[1];
            a.z = p[2];
            return;
        }
        set(a, p, x, 1, y, 1, unit(n), unit);
    }

    /** A flat piece in x and y, one cube thick in every size of cubes; its middle is at z of half a {@link Look#CUBE}. */
    static Sculpt.Form sheet(float x0, float y0, float x1, float y1, Sculpt.Where w) {
        return new Sculpt.Form((x, y, z) -> w.at(x, y, z) ? Math.abs(z - Look.CUBE / 2) - 0.52f : 1, x0, y0, 0, x1, y1, 0.6f);
    }

    private static final Affine HIDDEN = new Affine().hide();

    /**
     * Where the elbow is of an arm of two bones between two places. If they are too far apart for it the hand comes short.
     *
     * @param aside which way the elbow goes
     * @return the elbow, and the hand
     */
    static float[][] elbow(float[] from, float[] to, float upper, float fore, float[] aside) {
        float[] d = minus(to, from);
        float n = Math.max(1e-6f, far(d));
        float reach = Math.clamp(n, Math.abs(upper - fore) + 0.02f * upper, 0.995f * (upper + fore));
        d = new float[]{d[0] / n, d[1] / n, d[2] / n};
        float along = (upper * upper - fore * fore + reach * reach) / (2 * reach);
        float out = (float) Math.sqrt(Math.max(0, upper * upper - along * along));
        float[] side = unit(plus(aside, d, -dot(aside, d)));
        return new float[][]{plus(plus(from, d, along), side, out), plus(from, d, reach)};
    }
}
