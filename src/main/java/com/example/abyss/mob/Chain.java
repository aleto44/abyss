package com.example.abyss.mob;

import com.example.abyss.life.Affine;

/** A long body: each piece goes where the one before it went, and so round every corner the head went round. Places are the world's. */
final class Chain {

    final double[] x;
    final double[] y;
    final double[] z;
    private final double[] wasX;
    private final double[] wasY;
    private final double[] wasZ;
    /** How far apart two pieces are, in blocks. */
    final double gap;

    Chain(int n, double gap) {
        x = new double[n];
        y = new double[n];
        z = new double[n];
        wasX = new double[n];
        wasY = new double[n];
        wasZ = new double[n];
        this.gap = gap;
    }

    /** Stretches it out behind its head, along a direction of length one that looks ahead. */
    void lay(double hx, double hy, double hz, double dx, double dy, double dz) {
        for (int i = 0; i < x.length; i++) {
            x[i] = hx - dx * gap * i;
            y[i] = hy - dy * gap * i;
            z[i] = hz - dz * gap * i;
        }
        remember();
    }

    void remember() {
        System.arraycopy(x, 0, wasX, 0, x.length);
        System.arraycopy(y, 0, wasY, 0, x.length);
        System.arraycopy(z, 0, wasZ, 0, x.length);
    }

    /** The head is there now: the rest comes after it. */
    void pull(double hx, double hy, double hz) {
        remember();
        x[0] = hx;
        y[0] = hy;
        z[0] = hz;
        for (int i = 1; i < x.length; i++) {
            double dx = x[i] - x[i - 1];
            double dy = y[i] - y[i - 1];
            double dz = z[i] - z[i - 1];
            double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (d < 1e-6) {
                continue;
            }
            double k = gap / d;
            x[i] = x[i - 1] + dx * k;
            y[i] = y[i - 1] + dy * k;
            z[i] = z[i - 1] + dz * k;
        }
    }

    double at(double[] was, double[] now, int i, float alpha) {
        return was[i] + (now[i] - was[i]) * alpha;
    }

    double x(int i, float alpha) {
        return at(wasX, x, i, alpha);
    }

    double y(int i, float alpha) {
        return at(wasY, y, i, alpha);
    }

    double z(int i, float alpha) {
        return at(wasZ, z, i, alpha);
    }

    /** Puts a joint on one of its pieces, looking to the one before it, with its top towards u. */
    Affine stand(Affine a, int i, double cx, double cy, double cz, double ux, double uy, double uz, float scale, float alpha) {
        int p = Math.max(0, i - 1);
        int n = Math.min(x.length - 1, i + 1);
        return Hold.basis(a, x(i, alpha) - cx, y(i, alpha) - cy, z(i, alpha) - cz, x(p, alpha) - x(n, alpha), y(p, alpha) - y(n, alpha), z(p, alpha) - z(n, alpha), ux, uy, uz, scale);
    }
}
