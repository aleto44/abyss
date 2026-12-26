package com.example.abyss.art;

import com.example.abyss.entity.Body;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Water;
import com.example.abyss.world.World;

/**
 * A rope as it hangs, falls and lies: a chain of points a hand's breadth or two apart that are as heavy as each other, never further from the next than the rope between them is long, and
 * never in anything solid. So it lies over an edge, comes down along a wall and piles up on the ground by itself, however its ends are moved. Its first end is
 * tied to something; the other is held, or falls.
 */
final class Rope {

    /** How far it is from one point to the next, in blocks: one piece of it as it is drawn. */
    static final double PIECE = Water.SHORT;
    /** Half as thick as it is for what it lies on. */
    private static final double THICK = 0.035;
    private static final double FALLS = 9.8;
    /** Into how many steps a tick is cut, and how often in each every piece is made as long as it is. */
    private static final double STEP = 1 / 240.0;
    private static final int TIMES = 12;
    /** How near a point may come to the next but one: a rope lies in bows, and is never folded flat. */
    private static final double BENDS = 1.55 * PIECE;
    /** How much of its speed along something a point keeps a step that lies on it. */
    private static final double RUBS = 0.8;

    private int n;
    private double[] x = new double[64];
    private double[] y = new double[64];
    private double[] z = new double[64];
    /** Where they were a step ago. */
    private double[] ox = new double[64];
    private double[] oy = new double[64];
    private double[] oz = new double[64];
    private double length;
    /** How far its stiffness has moved each of them this step, three for each: that shapes it, and doesn't throw it. */
    private double[] bent = new double[192];

    /** One that runs straight from its tied end to its other. */
    Rope(double ax, double ay, double az, double bx, double by, double bz) {
        double d = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        length = Math.max(PIECE, d);
        n = Math.max(2, (int) Math.ceil(length / PIECE - 1e-6) + 1);
        room(n);
        for (int i = 0; i < n; i++) {
            double k = Math.min(1, i * PIECE / length);
            x[i] = ox[i] = ax + (bx - ax) * k;
            y[i] = oy[i] = ay + (by - ay) * k;
            z[i] = oz[i] = az + (bz - az) * k;
        }
    }

    private void room(int many) {
        if (many > x.length) {
            int to = many * 2;
            x = java.util.Arrays.copyOf(x, to);
            y = java.util.Arrays.copyOf(y, to);
            z = java.util.Arrays.copyOf(z, to);
            ox = java.util.Arrays.copyOf(ox, to);
            oy = java.util.Arrays.copyOf(oy, to);
            oz = java.util.Arrays.copyOf(oz, to);
            bent = new double[3 * to];
        }
    }

    /** How much of it there is between its ends. */
    double length() {
        return length;
    }

    /** More or less of it is out there: it goes through the hand at its other end. */
    void length(double to) {
        length = Math.max(PIECE, to);
        int many = Math.max(2, (int) Math.ceil(length / PIECE - 1e-6) + 1);
        room(many);
        int last = n - 1;
        double hx = x[last], hy = y[last], hz = z[last];
        for (int i = last; i < many; i++) {
            // It comes off a coil, and goes on turning as it falls.
            x[i] = ox[i] = hx + 0.03 * Math.cos(i * 0.95);
            y[i] = oy[i] = hy;
            z[i] = oz[i] = hz + 0.03 * Math.sin(i * 0.95);
        }
        n = many;
        x[n - 1] = ox[n - 1] = hx;
        y[n - 1] = oy[n - 1] = hy;
        z[n - 1] = oz[n - 1] = hz;
    }

    /**
     * Its tied end runs along it as it lies, so far towards the other, and what it has run past is no more of it.
     *
     * @return where that end is now
     */
    double[] comes(double far) {
        while (true) {
            double d = far(0, 1);
            if (d > far || n <= 2) {
                double k = Math.min(1, far / Math.max(d, 1e-6));
                pin(0, x[0] + (x[1] - x[0]) * k, y[0] + (y[1] - y[0]) * k, z[0] + (z[1] - z[0]) * k);
                return at(0);
            }
            far -= d;
            n--;
            length -= PIECE;
            for (double[] of : new double[][]{x, y, z, ox, oy, oz}) {
                System.arraycopy(of, 1, of, 0, n);
            }
        }
    }

    /** It is tight from the one of these places to the next, and quite still: from its tied end to its other. */
    void straight(java.util.List<double[]> path) {
        double all = 0;
        for (int i = 0; i + 1 < path.size(); i++) {
            all += apart(path.get(i), path.get(i + 1));
        }
        length = Math.max(PIECE, all);
        n = Math.max(2, (int) Math.ceil(length / PIECE - 1e-6) + 1);
        room(n);
        int k = 0;
        double before = 0;
        for (int i = 0; i < n; i++) {
            double at = i == n - 1 ? all : Math.min(all, i * PIECE);
            while (k + 2 < path.size() && at > before + apart(path.get(k), path.get(k + 1))) {
                before += apart(path.get(k), path.get(k + 1));
                k++;
            }
            double[] a = path.get(k), b = path.get(k + 1);
            double f = Math.clamp((at - before) / Math.max(1e-6, apart(a, b)), 0, 1);
            pin(i, a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f);
        }
    }

    static double apart(double[] a, double[] b) {
        return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }

    /** Whether the last few blocks of it hang in a bow or lie about before whoever holds it, and could be taken up. */
    boolean slack() {
        int from = Math.max(0, n - 1 - 16);
        double along = 0;
        for (int i = from; i + 1 < n; i++) {
            along += far(i, i + 1);
        }
        return far(from, n - 1) < 0.86 * along;
    }

    /** Whether it draws at its tied end, or at the hand: what of it is next to that is straight. What lies in bows there draws at nothing. */
    boolean pulled(boolean tied) {
        int from = tied ? 0 : Math.max(0, n - 6);
        int to = tied ? Math.min(n - 1, 5) : n - 1;
        double along = 0;
        for (int i = from; i < to; i++) {
            along += far(i, i + 1);
        }
        return far(from, to) > 0.93 * along;
    }

    /** How long the piece from one point to the next is. */
    private double piece(int i) {
        return i < n - 2 ? PIECE : Math.max(0.01, length - (n - 2) * PIECE);
    }

    /** How much further it is along it than it is long: over nothing it is tight. */
    double tight() {
        double sum = 0;
        for (int i = 0; i + 1 < n; i++) {
            sum += far(i, i + 1);
        }
        return sum - length;
    }

    private double far(int i, int j) {
        double dx = x[j] - x[i], dy = y[j] - y[i], dz = z[j] - z[i];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Which way it goes from its tied end, or from its other, one long. */
    double[] way(boolean tied) {
        int from = tied ? 0 : n - 1;
        int to = tied ? Math.min(n - 1, 3) : Math.max(0, n - 5);
        double d = Math.max(1e-6, far(from, to));
        return new double[]{(x[to] - x[from]) / d, (y[to] - y[from]) / d, (z[to] - z[from]) / d};
    }

    /** Where one of its points is, from the tied end. */
    double[] at(int i) {
        i = Math.clamp(i, 0, n - 1);
        return new double[]{x[i], y[i], z[i]};
    }

    int many() {
        return n;
    }

    /**
     * Time goes by.
     *
     * @param tied where its first end is
     * @param held where the other is, or null if nobody has it
     */
    void tick(World world, double dt, double[] tied, double[] held) {
        int steps = Math.clamp(Math.round(dt / STEP), 1, 12);
        double h = dt / steps;
        double fx = x[0], fy = y[0], fz = z[0];
        int l = n - 1;
        double lx = x[l], ly = y[l], lz = z[l];
        for (int s = 1; s <= steps; s++) {
            double k = s / (double) steps;
            for (int i = 1; i < (held == null ? n : l); i++) {
                double vx = (x[i] - ox[i]) * 0.9985, vy = (y[i] - oy[i]) * 0.9985 - FALLS * h * h, vz = (z[i] - oz[i]) * 0.9985;
                ox[i] = x[i];
                oy[i] = y[i];
                oz[i] = z[i];
                x[i] += vx;
                y[i] += vy;
                z[i] += vz;
            }
            pin(0, fx + (tied[0] - fx) * k, fy + (tied[1] - fy) * k, fz + (tied[2] - fz) * k);
            if (held != null) {
                pin(l, lx + (held[0] - lx) * k, ly + (held[1] - ly) * k, lz + (held[2] - lz) * k);
            }
            java.util.Arrays.fill(bent, 0, 3 * n, 0);
            for (int t = 0; t < TIMES; t++) {
                // How long it is has the last word: a bow never makes it longer than it is.
                for (int j = t % 2; t < TIMES - 5 && j + 2 <= l; j++) {
                    bends(j, held != null);
                }
                for (int j = 0; j < l; j++) {
                    draw(t % 2 == 0 ? j : l - 1 - j, held != null);
                }
            }
            for (int i = 1; i < (held == null ? n : l); i++) {
                lies(world, i);
                ox[i] = calmed(ox[i], x[i], bent[3 * i]);
                oy[i] = calmed(oy[i], y[i], bent[3 * i + 1]);
                oz[i] = calmed(oz[i], z[i], bent[3 * i + 2]);
            }
        }
    }

    private void pin(int i, double px, double py, double pz) {
        x[i] = ox[i] = px;
        y[i] = oy[i] = py;
        z[i] = oz[i] = pz;
    }

    /** Two neighbours are drawn together if they are too far apart. Closer than that is slack. */
    private void draw(int i, boolean held) {
        double dx = x[i + 1] - x[i], dy = y[i + 1] - y[i], dz = z[i + 1] - z[i];
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double rest = piece(i);
        if (d < 1e-9 || d <= rest && d > rest * 0.8) {
            return;
        }
        double by = (d - (d > rest ? rest : rest * 0.8)) / d * (d > rest ? 1 : 0.1); // it is a little stiff, and doesn't fold up in itself
        boolean a = i > 0;
        boolean b = i + 1 < n - 1 || !held;
        double ka = a ? b ? 0.5 : 1 : 0;
        double kb = b ? a ? 0.5 : 1 : 0;
        x[i] += dx * by * ka;
        y[i] += dy * by * ka;
        z[i] += dz * by * ka;
        x[i + 1] -= dx * by * kb;
        y[i + 1] -= dy * by * kb;
        z[i + 1] -= dz * by * kb;
    }

    /** It is too stiff to turn back on itself at once: a point and the next but one keep apart. */
    private void bends(int i, boolean held) {
        int j = i + 2;
        double dx = x[j] - x[i], dy = y[j] - y[i], dz = z[j] - z[i];
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double least = j == n - 1 ? BENDS * (PIECE + piece(j - 1)) / (2 * PIECE) : BENDS;
        if (d >= least) {
            return;
        }
        if (d < 0.02) {
            // Quite folded up, there is no telling which way it opens.
            dx = 0.02 * Math.cos(i * 0.95);
            dz = 0.02 * Math.sin(i * 0.95);
            dy = 0;
            d = 0.02;
        }
        double by = 0.12 * (least - d) / d;
        if (i > 0) {
            moves(i, -dx * by, -dy * by, -dz * by);
        }
        if (j < n - 1 || !held) {
            moves(j, dx * by, dy * by, dz * by);
        }
    }

    private void moves(int i, double dx, double dy, double dz) {
        x[i] += dx;
        y[i] += dy;
        z[i] += dz;
        bent[3 * i] += dx;
        bent[3 * i + 1] += dy;
        bent[3 * i + 2] += dz;
    }

    /** Where something was a step ago, but for so much of its way since that is no speed of its own. */
    private static double calmed(double was, double is, double by) {
        double way = is - was;
        return way * by <= 0 ? was : was + Math.copySign(Math.min(Math.abs(way), Math.abs(by)), way);
    }

    /** A point goes where it was drawn to as far as there is room, and along what it meets. */
    private void lies(World world, int i) {
        double tx = x[i], ty = y[i], tz = z[i];
        double px = ox[i], py = oy[i], pz = oz[i];
        if (in(world, px, py, pz)) {
            // Something was put there, or a hand reached into it: out on top, if that isn't far.
            for (int k = 1; k <= 12; k++) {
                if (!in(world, px, py + k * 0.05, pz)) {
                    pin(i, px, py + k * 0.05, pz);
                    return;
                }
            }
            return;
        }
        double dx = tx - px, dy = ty - py, dz = tz - pz;
        double far = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
        if (far < 1e-7) {
            return;
        }
        int m = Math.clamp((int) Math.ceil(far / 0.06), 1, 40);
        double qx = px, qy = py, qz = pz;
        boolean bx = false, by = false, bz = false;
        for (int k = 0; k < m; k++) {
            if (in(world, qx, qy + dy / m, qz)) {
                by = true;
            } else {
                qy += dy / m;
            }
            if (in(world, qx + dx / m, qy, qz)) {
                bx = true;
            } else {
                qx += dx / m;
            }
            if (in(world, qx, qy, qz + dz / m)) {
                bz = true;
            } else {
                qz += dz / m;
            }
        }
        x[i] = qx;
        y[i] = qy;
        z[i] = qz;
        if (bx || by || bz) {
            ox[i] = bx ? qx : qx - (qx - px) * RUBS;
            oy[i] = by ? qy : qy - (qy - py) * RUBS;
            oz[i] = bz ? qz : qz - (qz - pz) * RUBS;
        }
    }

    private static boolean in(World world, double x, double y, double z) {
        return Body.overlapsSolid(world, x - THICK, y - THICK, z - THICK, x + THICK, y + THICK, z + THICK);
    }

    /** Shows it from the camera, in a smooth line through its points, over the edges it goes round and not through them. Marks on it, a block apart, go with it as it runs. */
    void show(Stage stage, World world, double cx, double cy, double cz) {
        double[] was = {x[0], y[0], z[0]};
        for (int i = 0; i + 1 < n; i++) {
            boolean last = i == n - 2;
            for (int half = 1; half <= 2; half++) {
                double[] to = half == 2 ? new double[]{x[i + 1], y[i + 1], z[i + 1]} : middle(i);
                if (half == 1 && !last && in(world, to[0], to[1], to[2])) {
                    outside(world, to);
                }
                Water.piece(stage, (float) (was[0] - cx), (float) (was[1] - cy), (float) (was[2] - cz), (float) (to[0] - cx), (float) (to[1] - cy), (float) (to[2] - cz), half == 2 && i % 4 == 3, 1);
                was = to;
            }
        }
    }

    /** Half way from one point to the next, on a curve through those before and after them. */
    private double[] middle(int i) {
        int a = Math.max(0, i - 1), d = Math.min(n - 1, i + 2);
        return new double[]{(9 * (x[i] + x[i + 1]) - x[a] - x[d]) / 16, (9 * (y[i] + y[i + 1]) - y[a] - y[d]) / 16, (9 * (z[i] + z[i + 1]) - z[a] - z[d]) / 16};
    }

    /** The nearest place to one in a corner that isn't. */
    private static void outside(World world, double[] p) {
        for (int k = 1; k <= 8; k++) {
            double r = k * 0.03;
            for (int w = 0; w < 13; w++) {
                double up = w % 13 < 5 ? 1 : w < 9 ? 0 : -1;
                double a = w * Math.PI / 2;
                double side = w == 0 ? 0 : 1;
                double qx = p[0] + r * side * Math.round(Math.cos(a)), qy = p[1] + r * up, qz = p[2] + r * side * Math.round(Math.sin(a));
                if (!in(world, qx, qy, qz)) {
                    p[0] = qx;
                    p[1] = qy;
                    p[2] = qz;
                    return;
                }
            }
        }
    }
}
