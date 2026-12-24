package com.example.abyss.life;

import com.example.abyss.item.Kind;

/**
 * Where a weapon in somebody's hand is, as a line from its one end to its other: x, y, z of both, in the world. A blow that would go through that line on its way
 * meets the weapon and not whoever is behind it. It is the same for every weapon, and for whoever holds it.
 */
public final class Steel {

    /** What is shorter than this, in blocks, is in nobody's way. */
    private static final float SHORT = 0.2f;

    private Steel() {
    }

    /** Whether something is held so that it can stop a blow. */
    public static boolean is(Kind k) {
        return k != null && Things.of(k).grip() == Things.Grip.HAFT && Things.of(k).reach() > SHORT;
    }

    /** How far a thing goes on ahead of the hand, and back behind it, in units. */
    private static float[] ends(Things.Thing t) {
        float[] p = t.figure().pivot(0);
        return along(t) ? new float[]{t.y0() - p[1], t.y1() - p[1]} : new float[]{t.z0() - p[2], t.z1() - p[2]};
    }

    /** Whether it was made standing up. */
    private static boolean along(Things.Thing t) {
        return t.y1() - t.y0() > t.z1() - t.z0();
    }

    /** As it was drawn: {@code a} is how the thing was put there, from a place in the world. */
    static double[] drawn(Affine a, Things.Thing t, double x, double y, double z) {
        float[] e = ends(t);
        boolean up = along(t);
        double dx = up ? a.bx : a.cx;
        double dy = up ? a.by : a.cy;
        double dz = up ? a.bz : a.cz;
        return new double[]{x + a.x + dx * e[0], y + a.y + dy * e[0], z + a.z + dz * e[0], x + a.x + dx * e[1], y + a.y + dy * e[1], z + a.z + dz * e[1]};
    }

    /**
     * As it would be drawn, for whoever isn't: before their hip and pointing ahead, or wherever its blow has it.
     *
     * @param x    where their feet are; {@code yaw} which way they stand, and {@code aims} how far up their blow goes, in radians
     * @param s    their blow, or null
     * @param tall how large they are, 1 for anybody
     */
    public static double[] held(double x, double y, double z, double yaw, double aims, Swing s, Kind k, float tall) {
        if (!is(k)) {
            return null;
        }
        float[] hand = {-9, 27, 8};
        float[] way = {0.08f, 0.15f, 0.98f};
        if (s != null && s.on()) {
            float[] p = new float[Swing.SIZE];
            s.pose(1, p);
            float c = (float) Math.cos(aims);
            float n = (float) Math.sin(aims);
            for (int i = 0; i < 3; i++) {
                hand[i] += (p[Swing.HAND + i] - hand[i]) * p[Swing.SHARE];
            }
            float[] w = {p[Swing.BLADE], p[Swing.BLADE + 1] * c + p[Swing.BLADE + 2] * n, p[Swing.BLADE + 2] * c - p[Swing.BLADE + 1] * n};
            for (int i = 0; i < 3; i++) {
                way[i] += (w[i] - way[i]) * p[Swing.SHARE];
            }
        }
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);
        float[] e = ends(Things.of(k));
        double[] out = new double[6];
        for (int i = 0; i < 2; i++) {
            double left = (hand[0] + way[0] * e[i]) * Look.UNIT * tall;
            double up = (hand[1] + way[1] * e[i]) * Look.UNIT * tall;
            double ahead = (hand[2] + way[2] * e[i]) * Look.UNIT * tall;
            out[i * 3] = x + cos * ahead + sin * left;
            out[i * 3 + 1] = y + up;
            out[i * 3 + 2] = z + sin * ahead - cos * left;
        }
        return out;
    }

    /**
     * Where a line meets a weapon.
     *
     * @param dx   its way, of length one, {@code far} long
     * @param wide how near counts
     * @return how far along the line, or -1
     */
    public static double meets(double[] steel, double x, double y, double z, double dx, double dy, double dz, double far, double wide) {
        if (steel == null) {
            return -1;
        }
        double ex = steel[3] - steel[0];
        double ey = steel[4] - steel[1];
        double ez = steel[5] - steel[2];
        double wx = x - steel[0];
        double wy = y - steel[1];
        double wz = z - steel[2];
        double b = dx * ex + dy * ey + dz * ez;
        double c = ex * ex + ey * ey + ez * ez;
        double d = dx * wx + dy * wy + dz * wz;
        double e = ex * wx + ey * wy + ez * wz;
        double n = c - b * b;
        // The nearest place on the weapon, and then the nearest on the line to that.
        double s = c < 1e-9 ? 0 : Math.clamp(n < 1e-9 ? 0 : (e - b * d) / n, 0, 1);
        double t = Math.clamp(b * s - d, 0, far);
        double gx = wx + dx * t - ex * s;
        double gy = wy + dy * t - ey * s;
        double gz = wz + dz * t - ez * s;
        return gx * gx + gy * gy + gz * gz < wide * wide ? t : -1;
    }

    /**
     * Where a blow at somebody meets the weapon they hold, before it gets to them.
     *
     * @param from  where it comes from, as high as the shoulder; {@code to} where it is meant to land
     * @param swing how it goes round, or null for straight ahead
     * @return the place, or null if nothing stops it
     */
    static double[] stops(double[] steel, double[] from, double[] to, Swing swing) {
        double fx = to[0] - from[0];
        double fy = to[1] - from[1];
        double fz = to[2] - from[2];
        double far = Math.max(0.1, Math.sqrt(fx * fx + fy * fy + fz * fz));
        fx /= far;
        fy /= far;
        fz /= far;
        double level = Math.max(1e-3, Math.hypot(fx, fz));
        boolean round = swing != null && !swing.stabs();
        // To their left and up, square to where they aim.
        double l = round ? swing.left() : 0;
        double u = round ? swing.up() : 0;
        double sx = fz / level * l - fx * fy / level * u;
        double sy = level * u;
        double sz = -fx / level * l - fz * fy / level * u;
        for (double a = round ? -0.9 : 0; a < 0.05; a += 0.05) {
            double c = Math.cos(a);
            double s = Math.sin(a);
            double dx = fx * c + sx * s;
            double dy = fy * c + sy * s;
            double dz = fz * c + sz * s;
            double t = meets(steel, from[0], from[1], from[2], dx, dy, dz, far, 0.09);
            if (t > 0.3) {
                return new double[]{from[0] + dx * t, from[1] + dy * t, from[2] + dz * t};
            }
        }
        return null;
    }
}
