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

    /** How far a thing goes on ahead of the hand, and back behind it, in units: {@code k} of the way from how it is carried to how it is swung, and {@code push} to how it is thrust. */
    static float[] ends(Things.Thing t, Weapon w, float k, float push) {
        float slide = (w.grip.slide() + w.grip.push() * push) * k;
        float[] p = t.figure().pivot(0);
        boolean up = Wield.along(t);
        float back = up ? t.y0() - p[1] : t.z0() - p[2];
        float on = w == Weapon.FIRST_LIGHT ? 5.4f + RelicsHeld.LIGHT / Look.UNIT - p[2] : up ? t.y1() - p[1] : t.z1() - p[2]; // a blade of light is longer than what it comes from
        if (w.grip.turned() && k > 0.5f) {
            float b = back;
            back = -on;
            on = -b;
        }
        return new float[]{back + slide, on + slide};
    }

    /**
     * How far from the hand along what it holds the part is that does the harm, in units: at the nearest, where it is best, and at the furthest.
     *
     * @param stops whether whatever it lands on lets nothing in
     */
    static float[] strikes(Kind kind, Weapon w, Swing s, boolean stops) {
        if (w == Weapon.MANTIS && !s.shoves()) {
            return new float[]{4, 9, 13}; // on from the hand, beside which they come out of the forearm
        }
        if (kind == null || s.shoves() || w.worn() || w.grown() || Things.of(kind).grip() != Things.Grip.HAFT) {
            return new float[]{2, 2, 2}; // the hand itself, or what fills it
        }
        float on = ends(w.eats() ? Things.of(w.item()) : Things.of(kind), w, 1, s.stabs() ? 1 : 0)[1];
        if (w.through()) {
            return new float[]{0.3f * on, s.stabs() ? on - 5 : 0.75f * on, on - 1.5f}; // it goes on through whatever it met
        }
        if (s.stabs()) {
            return w.thrust.opens() && !stops ? new float[]{on - 7, on - 4, on - 1} : new float[]{on, on, on};
        }
        return switch (w.swung) {
            case WEIGHT, AXE, PICK -> new float[]{on - 4, on - 2.2f, on - 1}; // all of it is in its head
            default -> new float[]{0.4f * on, 0.75f * on, on - 1.5f}; // an edge or a stick is one all along
        };
    }

    /** As it was drawn: {@code a} is how the thing was put there, from a place in the world. */
    static double[] drawn(Affine a, Things.Thing t, double x, double y, double z) {
        float[] p = t.figure().pivot(0);
        boolean up = Wield.along(t);
        float[] e = up ? new float[]{t.y0() - p[1], t.y1() - p[1]} : new float[]{t.z0() - p[2], t.z1() - p[2]};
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
    public static double[] held(double x, double y, double z, double yaw, double aims, Swing s, Kind kind, float tall) {
        if (!is(kind)) {
            return null;
        }
        float[] hand = {-9, 27, 8};
        float[] way = {0.08f, 0.15f, 0.98f};
        float k = 0;
        float push = 0;
        if (s != null && s.on()) {
            float[] p = new float[Swing.SIZE];
            s.pose(1, p);
            k = p[Swing.SHARE];
            push = p[Swing.PUSH];
            if (s.leftly()) {
                hand[0] = -hand[0];
            }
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
        float[] e = ends(Things.of(kind), Weapon.of(kind), k, push);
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
