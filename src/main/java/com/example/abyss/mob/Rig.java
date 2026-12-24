package com.example.abyss.mob;

import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;

/**
 * A figure whose joints hang on one another, and legs that reach for where the feet stand: what makes something look as if it had weight. Places are in
 * blocks from the camera, everything inside the figure in its own units.
 */
final class Rig {

    final Figure figure;
    final Affine[] at;
    /** Per joint what it hangs on; -1 for the first. */
    private final int[] on;

    Rig(Figure figure, int... on) {
        this.figure = figure;
        this.on = on;
        at = new Affine[figure.joints()];
        if (on.length != at.length) {
            throw new IllegalArgumentException(on.length + " of " + at.length + " joints");
        }
        for (int i = 0; i < at.length; i++) {
            at[i] = new Affine();
        }
    }

    /** Stands the first joint over a place on the ground. */
    Affine stand(double x, double y, double z, double yaw, float scale) {
        return at[0].stand((float) x, (float) y, (float) z, (float) yaw, scale).move(0, figure.pivot(0)[1], figure.pivot(0)[2]);
    }

    /** A joint where it is on the one it hangs on, not turned yet. */
    Affine joint(int j) {
        float[] a = figure.pivot(on[j]);
        float[] b = figure.pivot(j);
        return at[j].set(at[on[j]]).move(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
    }

    /** Where a point of the figure is now, as it goes with a joint. */
    float[] where(int j, float x, float y, float z) {
        float[] p = figure.pivot(j);
        Affine a = at[j];
        x -= p[0];
        y -= p[1];
        z -= p[2];
        return new float[]{a.x + a.ax * x + a.bx * y + a.cx * z, a.y + a.ay * x + a.by * y + a.cy * z, a.z + a.az * x + a.bz * y + a.cz * z};
    }

    /**
     * Bends a leg of two parts so that its foot is at a place, as near as it gets.
     *
     * @param upper the joint at the hip; the lower one turns at the knee
     * @param foot  where the foot is in the figure as it was made
     * @param bend  which way the knee goes, in the space of what the leg hangs on
     */
    void reach(int upper, int lower, float[] foot, float tx, float ty, float tz, float bendX, float bendY, float bendZ) {
        Affine u = joint(upper);
        float n = 1 / (u.ax * u.ax + u.ay * u.ay + u.az * u.az);
        float wx = tx - u.x;
        float wy = ty - u.y;
        float wz = tz - u.z;
        float gx = (u.ax * wx + u.ay * wy + u.az * wz) * n;
        float gy = (u.bx * wx + u.by * wy + u.bz * wz) * n;
        float gz = (u.cx * wx + u.cy * wy + u.cz * wz) * n;
        float[] h = figure.pivot(upper);
        float[] k = figure.pivot(lower);
        float ax = k[0] - h[0], ay = k[1] - h[1], az = k[2] - h[2];
        float bx = foot[0] - k[0], by = foot[1] - k[1], bz = foot[2] - k[2];
        float la = length(ax, ay, az);
        float lb = length(bx, by, bz);
        float d = Math.max(1e-3f, length(gx, gy, gz));
        float far = Math.clamp(d, Math.abs(la - lb) + 0.05f * la, (la + lb) * 0.997f);
        gx /= d;
        gy /= d;
        gz /= d;
        float along = (la * la + far * far - lb * lb) / (2 * far);
        float aside = (float) Math.sqrt(Math.max(0, la * la - along * along));
        float dot = bendX * gx + bendY * gy + bendZ * gz;
        float px = bendX - gx * dot, py = bendY - gy * dot, pz = bendZ - gz * dot;
        float pl = Math.max(1e-3f, length(px, py, pz));
        float kx = gx * along + px / pl * aside;
        float ky = gy * along + py / pl * aside;
        float kz = gz * along + pz / pl * aside;
        at[lower].set(u).move(kx, ky, kz).swing(bx / lb, by / lb, bz / lb, (gx * far - kx) / lb, (gy * far - ky) / lb, (gz * far - kz) / lb);
        u.swing(ax / la, ay / la, az / la, kx / la, ky / la, kz / la);
    }

    private static float length(float x, float y, float z) {
        return (float) Math.sqrt(x * x + y * y + z * z);
    }
}
