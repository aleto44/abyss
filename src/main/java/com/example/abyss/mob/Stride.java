package com.example.abyss.mob;

import com.example.abyss.life.Affine;

/**
 * Many legs on anything there is to step on, whichever way up: a body somewhere over it, and feet that stand each in a place of their own until the body has gone on,
 * and then look for the next. A foot that finds nothing feels about in the air. {@link Legs} is for what goes on the ground.
 */
final class Stride {

    /** What there is to stand on near a place, or null for nothing within reach. */
    interface Finds {
        double[] foot(double x, double y, double z);
    }

    private final Legs.Leg[] legs;
    private final float scale;
    final double[][] at;
    private final double[][] was;
    private final double[][] from;
    private final double[][] to;
    private final float[] step;
    private final float[] again;
    /** Whether a foot has hold of something. */
    final boolean[] holds;
    private boolean placed;
    private int down;

    /** Out of what it stands on, and ahead: both of length one, now and a tick ago. */
    final double[] up = {0, 1, 0};
    final double[] ahead = {1, 0, 0};
    private final double[] wasUp = {0, 1, 0};
    private final double[] wasAhead = {1, 0, 0};

    Stride(float scale, Legs.Leg... legs) {
        this.legs = legs;
        this.scale = scale;
        int n = legs.length;
        at = new double[n][3];
        was = new double[n][3];
        from = new double[n][3];
        to = new double[n][3];
        step = new float[n];
        again = new float[n];
        holds = new boolean[n];
        java.util.Arrays.fill(step, -1);
    }

    /** Turns a direction towards another by at most so much, and makes it one. */
    static void turns(double[] d, double x, double y, double z, double most) {
        double l = Math.max(1e-9, Deep.far(x, y, z));
        x /= l;
        y /= l;
        z /= l;
        double dot = Math.clamp(d[0] * x + d[1] * y + d[2] * z, -1, 1);
        double a = Math.min(most, Math.acos(dot));
        // Square to it, on the side it turns to.
        x -= dot * d[0];
        y -= dot * d[1];
        z -= dot * d[2];
        l = Deep.far(x, y, z);
        if (l < 1e-3) {
            if (dot > 0) {
                return;
            }
            // Straight about: any way round, but as slowly as any other.
            boolean flat = Math.abs(d[1]) < 0.9;
            x = flat ? d[2] : 0;
            y = flat ? 0 : d[2];
            z = flat ? -d[0] : -d[1];
            l = Deep.far(x, y, z);
        }
        double c = Math.cos(a);
        double s = Math.sin(a) / l;
        d[0] = d[0] * c + x * s;
        d[1] = d[1] * c + y * s;
        d[2] = d[2] * c + z * s;
        one(d);
    }

    private static void one(double[] d) {
        double l = Math.max(1e-9, Deep.far(d[0], d[1], d[2]));
        d[0] /= l;
        d[1] /= l;
        d[2] /= l;
    }

    /** Before the body moves. */
    void begins() {
        System.arraycopy(up, 0, wasUp, 0, 3);
        System.arraycopy(ahead, 0, wasAhead, 0, 3);
        for (int i = 0; i < at.length; i++) {
            System.arraycopy(at[i], 0, was[i], 0, 3);
        }
    }

    /** Its front stays square to what is up. */
    void squares() {
        double dot = ahead[0] * up[0] + ahead[1] * up[1] + ahead[2] * up[2];
        for (int i = 0; i < 3; i++) {
            ahead[i] -= dot * up[i];
        }
        if (Deep.far(ahead[0], ahead[1], ahead[2]) < 1e-3) {
            ahead[0] = up[1];
            ahead[1] = -up[0];
            ahead[2] = 0;
        }
        one(ahead);
    }

    /** Where a foot belongs with the body at a place, in the world. */
    double[] home(int i, double x, double y, double z) {
        double side = legs[i].sx() * scale;
        double fore = legs[i].sz() * scale;
        // Left is up times ahead.
        double lx = up[1] * ahead[2] - up[2] * ahead[1];
        double ly = up[2] * ahead[0] - up[0] * ahead[2];
        double lz = up[0] * ahead[1] - up[1] * ahead[0];
        return new double[]{x + lx * side + ahead[0] * fore, y + ly * side + ahead[1] * fore, z + lz * side + ahead[2] * fore};
    }

    /** How many of its feet would find something to stand on with the body at a place. */
    int finds(double x, double y, double z, Finds on) {
        int n = 0;
        for (int i = 0; i < legs.length; i++) {
            double[] h = home(i, x, y, z);
            n += on.foot(h[0], h[1], h[2]) != null ? 1 : 0;
        }
        return n;
    }

    /**
     * After the body has moved.
     *
     * @param far  how far a foot may be from where it belongs before it steps
     * @param lift how high it comes up
     */
    void tick(double x, double y, double z, double vx, double vy, double vz, float dt, double far, double lift, Finds on) {
        if (!placed || Deep.far(at[0][0] - x, at[0][1] - y, at[0][2] - z) > 30 * scale * 3) {
            placed = true;
            for (int i = 0; i < legs.length; i++) {
                double[] h = home(i, x, y, z);
                double[] f = on.foot(h[0], h[1], h[2]);
                holds[i] = f != null;
                at[i] = f == null ? h : f;
                was[i] = at[i].clone();
                step[i] = -1;
            }
        }
        double speed = Deep.far(vx, vy, vz);
        float takes = (float) Math.clamp(far * 1.1 / Math.max(1.5, speed), 0.12, 0.34);
        int[] moving = new int[2];
        for (int i = 0; i < legs.length; i++) {
            if (step[i] >= 0) {
                step[i] += dt / takes;
                float u = Math.min(1, step[i]);
                float e = u * u * (3 - 2 * u);
                double h = Math.sin(Math.PI * u) * lift;
                for (int k = 0; k < 3; k++) {
                    at[i][k] = from[i][k] + (to[i][k] - from[i][k]) * e + up[k] * h;
                }
                if (u >= 1) {
                    step[i] = -1;
                    down += holds[i] ? 1 : 0;
                } else {
                    moving[legs[i].group()]++;
                }
            }
        }
        for (int i = 0; i < legs.length; i++) {
            if (step[i] >= 0) {
                continue;
            }
            again[i] -= dt;
            double[] h = home(i, x, y, z);
            double off = Deep.far(h[0] - at[i][0], h[1] - at[i][1], h[2] - at[i][2]);
            if (!holds[i]) {
                // It hangs over a gap: it goes along, and feels for something now and then.
                double t = i * 1.7 + x + z;
                for (int k = 0; k < 3; k++) {
                    double air = h[k] + (x * (k == 0 ? 1 : 0) + y * (k == 1 ? 1 : 0) + z * (k == 2 ? 1 : 0) - h[k]) * 0.3 + up[k] * (lift * 0.7 + 0.2 * Math.sin(t));
                    at[i][k] += (air - at[i][k]) * Math.min(1, dt * 9);
                }
            }
            // One group waits for the other; what is stretched too far goes in any case.
            boolean may = moving[1 - legs[i].group()] == 0 || off > far * 2.1;
            if (!may || (holds[i] ? off < far * (moving[legs[i].group()] > 0 ? 0.6 : 1) : again[i] > 0)) {
                continue;
            }
            again[i] = 0.22f;
            double lead = takes * 1.4;
            double[] f = on.foot(h[0] + vx * lead, h[1] + vy * lead, h[2] + vz * lead);
            f = f == null ? on.foot(h[0], h[1], h[2]) : f;
            if (f == null) {
                holds[i] = off < far * 2.3 && holds[i];
                continue;
            }
            if (holds[i] && Deep.far(f[0] - at[i][0], f[1] - at[i][1], f[2] - at[i][2]) < 0.12) {
                continue; // that is where it stands
            }
            holds[i] = true;
            System.arraycopy(at[i], 0, from[i], 0, 3);
            System.arraycopy(f, 0, to[i], 0, 3);
            step[i] = 0;
            moving[legs[i].group()]++;
        }
    }

    int landed() {
        int n = down;
        down = 0;
        return n;
    }

    double[] foot(int i, float alpha) {
        return new double[]{was[i][0] + (at[i][0] - was[i][0]) * alpha, was[i][1] + (at[i][1] - was[i][1]) * alpha, was[i][2] + (at[i][2] - was[i][2]) * alpha};
    }

    /** Stands the first joint over the feet. */
    Affine body(Deep m, double cx, double cy, double cz, float alpha) {
        double[] u = new double[3];
        double[] a = new double[3];
        for (int k = 0; k < 3; k++) {
            u[k] = wasUp[k] + (up[k] - wasUp[k]) * alpha;
            a[k] = wasAhead[k] + (ahead[k] - wasAhead[k]) * alpha;
        }
        Affine b = Hold.basis(m.rig.at[0], Mob.mix(m.wasX, m.x, alpha) - cx, Mob.mix(m.wasY, m.y, alpha) - cy, Mob.mix(m.wasZ, m.z, alpha) - cz, a[0], a[1], a[2], u[0], u[1], u[2], scale);
        float[] p = m.rig.figure.pivot(0);
        return b.move(p[0], p[1], p[2]);
    }

    /** Bends every leg to where its foot is. @param curled 0 to 1: drawn in under the body, as a dead one's are */
    void reach(Deep m, double cx, double cy, double cz, float alpha, float curled) {
        Rig r = m.rig;
        for (int i = 0; i < legs.length; i++) {
            Legs.Leg l = legs[i];
            double[] f = foot(i, alpha);
            float tx = (float) (f[0] - cx);
            float ty = (float) (f[1] - cy);
            float tz = (float) (f[2] - cz);
            boolean lost = m.flesh != null && m.flesh.level(Hurtable.LEGS + i) > 2;
            float k = lost ? 1 : curled;
            if (k > 0) {
                float[] w = r.where(0, l.sx() * (lost ? 0.8f : 0.3f), l.sy() + (lost ? 6 : 1), l.sz() * (lost ? 0.9f : 0.35f));
                tx += (w[0] - tx) * k;
                ty += (w[1] - ty) * k;
                tz += (w[2] - tz) * k;
            }
            // The tip of the claw is a little over the middle of the strand.
            r.reach(l.upper(), l.lower(), new float[]{l.sx(), l.sy(), l.sz()}, tx, ty, tz, l.bx(), l.by(), l.bz());
        }
    }
}
