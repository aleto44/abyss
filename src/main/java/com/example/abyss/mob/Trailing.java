package com.example.abyss.mob;

import com.example.abyss.life.Affine;

/** Something long that goes along a {@link Track}, the pieces of its body one after another behind its head. */
abstract class Trailing extends Deep {

    final Track track = new Track();
    /** How far along that its head is, and was a tick ago. */
    double gone;
    private double was;
    private double last;
    /** Blocks between two pieces, and how high over what it lies on its middle is. */
    private final double gap;
    private final float over;
    private final int first;
    private final int many;
    private final double[] p = new double[6];
    private final double[] a = new double[6];
    private final double[] b = new double[6];

    Trailing(Pit pit, Home home, int slot, Anatomy body, float unit, float piece, float over, int first, int many) {
        super(pit, home, slot, body, unit);
        gap = piece * scale;
        this.over = over * scale;
        this.first = first;
        this.many = many;
        wings = true;
    }

    double length() {
        return gap * (many + 0.6);
    }

    /** After it has moved: where its head is now. */
    void moved(float dt) {
        double ox = x;
        double oy = y;
        double oz = z;
        track.at(gone, p);
        x = p[0] + p[3] * over;
        y = p[1] + p[4] * over;
        z = p[2] + p[5] * over;
        track.at(gone - gap * 0.5, a);
        double dx = p[0] - a[0];
        double dz = p[2] - a[2];
        if (Math.abs(dx) + Math.abs(dz) > 1e-3) {
            yaw = Math.atan2(dz, dx);
        }
        if (dt > 0) {
            vx = (float) ((x - ox) / dt);
            vy = (float) ((y - oy) / dt);
            vz = (float) ((z - oz) / dt);
        }
    }

    @Override
    void follows(float dt) {
        was = last;
        last = gone;
    }

    /** What it lies on with its head, for what crawls. */
    Hold on;
    private double owes;
    private double way;
    private double wayY;
    private double wayZ;

    /** Lies at a place on something, the way behind it given by a direction out of which it came. */
    void lies(Hold h, double dx, double dy, double dz) {
        on = h;
        track.clear();
        double l = length() + 1;
        double ux = h.nx();
        double uy = h.ny();
        double uz = h.nz();
        if (Math.abs(ux * dx + uy * dy + uz * dz) > 0.7) { // straight out of it: any side is up
            ux = Math.abs(dy) > 0.7 ? 1 : 0;
            uy = Math.abs(dy) > 0.7 ? 0 : 1;
            uz = 0;
        }
        track.add(h.x() - dx * l, h.y() - dy * l, h.z() - dz * l, ux, uy, uz);
        track.to(h.x(), h.y(), h.z(), ux, uy, uz);
        gone = last = was = track.length();
        owes = 0;
        way = dx;
        wayY = dy;
        wayZ = dz;
    }

    /** Crawls on over what it lies on towards a place, never straight; false where it can't. */
    boolean crawls(double tx, double ty, double tz, double speed, float dt) {
        if (gone < track.length() - Track.STEP * 1.5) {
            track.cut(gone);
            owes = 0;
        }
        owes += speed * lame() * dt;
        while (owes >= Track.STEP) {
            double dx = tx - on.x();
            double dy = ty - on.y();
            double dz = tz - on.z();
            double d = Math.max(0.05, far(dx, dy, dz));
            // It comes round slowly, and winds as it goes.
            double wind = d > 1.5 ? 0.55 * Math.sin(track.length() * 1.7 + slot) : 0;
            double sx = on.ny() * dz - on.nz() * dy;
            double sy = on.nz() * dx - on.nx() * dz;
            double sz = on.nx() * dy - on.ny() * dx;
            way = way * 0.72 + (dx + sx * wind) / d * 0.28;
            wayY = wayY * 0.72 + (dy + sy * wind) / d * 0.28;
            wayZ = wayZ * 0.72 + (dz + sz * wind) / d * 0.28;
            Hold h = null;
            for (int i = 0; i < 9 && h == null; i++) {
                double a = (i + 1) / 2 * (i % 2 == 0 ? 0.5 : -0.5);
                double c = Math.cos(a);
                double s = Math.sin(a);
                double cx = on.ny() * wayZ - on.nz() * wayY;
                double cy = on.nz() * way - on.nx() * wayZ;
                double cz = on.nx() * wayY - on.ny() * way;
                h = on.on(pit, way * c + cx * s, wayY * c + cy * s, wayZ * c + cz * s, Track.STEP);
            }
            if (h == null || far(h.x() - on.x(), h.y() - on.y(), h.z() - on.z()) < 0.02) {
                owes = 0;
                return false;
            }
            on = h;
            track.to(h.x(), h.y(), h.z(), h.nx(), h.ny(), h.nz());
            owes -= Track.STEP;
        }
        gone = track.length() - Track.STEP + owes;
        return true;
    }

    /** Where a piece of it is, 0 for its head. */
    void piece(int i, double[] out) {
        track.at(gone - (i == 0 ? 0 : (i - 0.5) * gap), out);
    }

    /** How far its head is off its way just now, for one that strikes: the front of its body goes with it, less and less further back. */
    double dartX;
    double dartY;
    double dartZ;

    private static double darts(int piece) {
        double k = Math.max(0, 1 - piece / 6.0);
        return k * k;
    }

    /** A little life in it, over what its way does: up and down, and to its side. */
    double sways(int piece) {
        return 0;
    }

    @Override
    Rig pose(double cx, double cy, double cz, float alpha) {
        double at = wasX == x && wasY == y && wasZ == z ? gone : was + (gone - was) * alpha;
        for (int i = 0; i <= many; i++) {
            double s = at - (i == 0 ? 0 : (i - 0.5) * gap);
            track.at(s, p);
            track.at(s + gap * 0.4, a);
            track.at(s - gap * 0.4, b);
            double lift = over + sways(i);
            Affine to = rig.at[i == 0 ? 0 : first + i - 1];
            double k = darts(i);
            double by = darts(Math.max(0, i - 1)) - darts(i + 1);
            Hold.basis(to, p[0] + p[3] * lift + dartX * k - cx, p[1] + p[4] * lift + dartY * k - sinks(i) - cy, p[2] + p[5] * lift + dartZ * k - cz,
                    a[0] - b[0] + dartX * by, a[1] - b[1] + dartY * by, a[2] - b[2] + dartZ * by, p[3], p[4], p[5], scale);
        }
        heads(alpha);
        return rig;
    }

    /** What hangs on its head: jaws and the like. */
    void heads(float alpha) {
    }

    @Override
    float reach() {
        return (float) length() + 1.5f;
    }

    @Override
    boolean solid() {
        return false;
    }

    // ------------------------------------------------------------------ dead: it lies along the way it came, and what hung on a wall comes down

    private double[] under;
    private double sunk;
    private double sinks;

    @Override
    public void dies(Quarry by) {
        prey = null;
        at = null;
        under = new double[many + 1];
        for (int i = 0; i <= many; i++) {
            piece(i, p);
            double d = pit.blocked(p[0] + p[3] * 0.4, p[1] + p[4] * 0.4, p[2] + p[5] * 0.4) ? 0 : pit.cast(p[0] + p[3] * 0.4, p[1] + p[4] * 0.4, p[2] + p[5] * 0.4, 0, -1, 0, 60);
            under[i] = Math.max(0, d - 0.4 * (1 - p[4]) - 0.4 * p[4]);
        }
    }

    private double sinks(int i) {
        return under == null ? 0 : Math.min(under[i], sunk);
    }

    @Override
    boolean drifts(float dt) {
        if (dead && under != null) {
            double before = sinks(0);
            sinks = Math.min(40, sinks + 22 * dt);
            sunk += sinks * dt;
            y -= sinks(0) - before;
        }
        return true;
    }
}
