package com.example.abyss.life;

/** A place, a turn and a size: maps a point p to its three columns times p, plus (x, y, z). Every operation applies before what is there. */
public sealed class Affine permits Cloth {

    public float ax = 1, ay, az;
    public float bx, by = 1, bz;
    public float cx, cy, cz = 1;
    public float x, y, z;

    public Affine set(Affine o) {
        ax = o.ax;
        ay = o.ay;
        az = o.az;
        bx = o.bx;
        by = o.by;
        bz = o.bz;
        cx = o.cx;
        cy = o.cy;
        cz = o.cz;
        x = o.x;
        y = o.y;
        z = o.z;
        return this;
    }

    /** Stands a figure that looks along +z at a place, facing {@code yaw} radians (0 is +x, a quarter turn +z), each unit {@code scale} blocks. */
    public Affine stand(float px, float py, float pz, float yaw, float scale) {
        float c = (float) Math.cos(yaw) * scale;
        float s = (float) Math.sin(yaw) * scale;
        ax = s;
        ay = 0;
        az = -c;
        bx = 0;
        by = scale;
        bz = 0;
        cx = c;
        cy = 0;
        cz = s;
        x = px;
        y = py;
        z = pz;
        return this;
    }

    public Affine move(float dx, float dy, float dz) {
        x += ax * dx + bx * dy + cx * dz;
        y += ay * dx + by * dy + cy * dz;
        z += az * dx + bz * dy + cz * dz;
        return this;
    }

    /** Turns about its own x: what is up goes forward (+z) for a positive angle. */
    public Affine pitch(float angle) {
        float c = Pose.cos(angle);
        float s = Pose.sin(angle);
        float tx = bx * c + cx * s;
        float ty = by * c + cy * s;
        float tz = bz * c + cz * s;
        cx = cx * c - bx * s;
        cy = cy * c - by * s;
        cz = cz * c - bz * s;
        bx = tx;
        by = ty;
        bz = tz;
        return this;
    }

    /** Turns about its own y: what looks forward (+z) goes to its left (+x) for a positive angle. */
    public Affine turn(float angle) {
        float c = Pose.cos(angle);
        float s = Pose.sin(angle);
        float tx = cx * c + ax * s;
        float ty = cy * c + ay * s;
        float tz = cz * c + az * s;
        ax = ax * c - cx * s;
        ay = ay * c - cy * s;
        az = az * c - cz * s;
        cx = tx;
        cy = ty;
        cz = tz;
        return this;
    }

    /** Turns about its own z: what is up goes to its right (-x) for a positive angle. */
    public Affine roll(float angle) {
        float c = Pose.cos(angle);
        float s = Pose.sin(angle);
        float tx = ax * c + bx * s;
        float ty = ay * c + by * s;
        float tz = az * c + bz * s;
        bx = bx * c - ax * s;
        by = by * c - ay * s;
        bz = bz * c - az * s;
        ax = tx;
        ay = ty;
        az = tz;
        return this;
    }

    /** Makes it so many times as long along its own z. */
    public Affine stretch(float s) {
        cx *= s;
        cy *= s;
        cz *= s;
        return this;
    }

    public Affine scale(float s) {
        ax *= s;
        ay *= s;
        az *= s;
        bx *= s;
        by *= s;
        bz *= s;
        cx *= s;
        cy *= s;
        cz *= s;
        return this;
    }

    /** Turns so that the direction u goes to v, the short way round; both of length one. */
    public Affine swing(float ux, float uy, float uz, float vx, float vy, float vz) {
        float kx = uy * vz - uz * vy;
        float ky = uz * vx - ux * vz;
        float kz = ux * vy - uy * vx;
        float c = ux * vx + uy * vy + uz * vz;
        float h = c > -0.9999f ? 1 / (1 + c) : 0;
        float m00 = c + h * kx * kx, m01 = h * kx * ky - kz, m02 = h * kx * kz + ky;
        float m10 = h * kx * ky + kz, m11 = c + h * ky * ky, m12 = h * ky * kz - kx;
        float m20 = h * kx * kz - ky, m21 = h * ky * kz + kx, m22 = c + h * kz * kz;
        float nax = ax * m00 + bx * m10 + cx * m20, nay = ay * m00 + by * m10 + cy * m20, naz = az * m00 + bz * m10 + cz * m20;
        float nbx = ax * m01 + bx * m11 + cx * m21, nby = ay * m01 + by * m11 + cy * m21, nbz = az * m01 + bz * m11 + cz * m21;
        float ncx = ax * m02 + bx * m12 + cx * m22, ncy = ay * m02 + by * m12 + cy * m22, ncz = az * m02 + bz * m12 + cz * m22;
        ax = nax;
        ay = nay;
        az = naz;
        bx = nbx;
        by = nby;
        bz = nbz;
        cx = ncx;
        cy = ncy;
        cz = ncz;
        return this;
    }

    /** Goes along with something it is fixed to, which was one way and now is another; its units were and are {@code scale} long. */
    Affine along(Affine was, Affine now, float scale) {
        float n = 1 / (scale * scale);
        float[] p = turned(was, now, x - was.x, y - was.y, z - was.z, n);
        float[] a = turned(was, now, ax, ay, az, n);
        float[] b = turned(was, now, bx, by, bz, n);
        float[] c = turned(was, now, cx, cy, cz, n);
        x = now.x + p[0];
        y = now.y + p[1];
        z = now.z + p[2];
        ax = a[0];
        ay = a[1];
        az = a[2];
        bx = b[0];
        by = b[1];
        bz = b[2];
        cx = c[0];
        cy = c[1];
        cz = c[2];
        return this;
    }

    private static float[] turned(Affine was, Affine now, float vx, float vy, float vz, float n) {
        float a = (was.ax * vx + was.ay * vy + was.az * vz) * n;
        float b = (was.bx * vx + was.by * vy + was.bz * vz) * n;
        float c = (was.cx * vx + was.cy * vy + was.cz * vz) * n;
        return new float[]{now.ax * a + now.bx * b + now.cx * c, now.ay * a + now.by * b + now.cy * c, now.az * a + now.bz * b + now.cz * c};
    }

    /** Makes everything it maps vanish to a point. */
    public Affine hide() {
        return scale(0);
    }
}
