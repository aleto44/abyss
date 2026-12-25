package com.example.abyss.life;

import com.example.abyss.model.FineModel;
import com.example.abyss.world.MovingGround;

import java.util.List;

/**
 * {@link Mover}s as ground to stand on and walk about on: every cube of them holds a body up or stops it, wherever they are
 * on their way. A body stands on the highest cubes under it that it can step onto, is carried along, and is pushed out of the
 * rest: the rails and the load, also those of the piece it stands on.
 */
final class Decks implements MovingGround {

    /** What one stands on: whose, the mover, and which layer of its cubes. */
    private record Deck(Decks of, Mover mover, int level) {
    }

    /** Lower than this over the feet is stepped onto, not walked into. */
    private static final double STEP = 0.6;
    private static final double TOUCH = 1e-6;

    private final List<Mover> movers;
    private final Clock clock;
    private final int which;
    private final Mover.Pose pose = new Mover.Pose();
    private final Mover.Pose then = new Mover.Pose();
    // A box seen from a mover, in its cubes.
    private double u;
    private double v;
    private double half;

    /** @param which a number of its own among those there are, 0 or 1 */
    Decks(List<Mover> movers, Clock clock, int which) {
        this.which = which;
        this.movers = movers;
        this.clock = clock;
    }

    private boolean near(Mover m, double x, double y, double z) {
        double dx = x - pose.x;
        double dy = y - pose.y;
        double dz = z - pose.z;
        double r = m.reach + 2.5;
        return !pose.gone && dx * dx + dy * dy + dz * dz < r * r;
    }

    /** Sets u, v and half: the box's middle and half width in the mover's cubes. Turned boxes are taken as square to it, no wider. */
    private void see(Mover m, double x, double z, double halfWidth) {
        double c = Math.cos(pose.yaw);
        double s = Math.sin(pose.yaw);
        double dx = x - pose.x;
        double dz = z - pose.z;
        u = (dx * c + dz * s) * 4 + m.pivotX;
        v = (-dx * s + dz * c) * 4 + m.pivotZ;
        half = halfWidth * 4;
    }

    @Override
    public boolean floor(double x, double z, double halfWidth, double minTop, double maxTop, float seconds, Contact out) {
        Mover best = null;
        int level = 0;
        double top = minTop - TOUCH;
        for (Mover m : movers) {
            m.now(seconds + clock.ahead, pose);
            if (!near(m, x, minTop, z)) {
                continue;
            }
            see(m, x, z, halfWidth);
            for (int cz = (int) Math.floor(v - half + TOUCH); cz <= (int) Math.floor(v + half - TOUCH); cz++) {
                for (int cx = (int) Math.floor(u - half + TOUCH); cx <= (int) Math.floor(u + half - TOUCH); cx++) {
                    int from = (int) Math.floor((maxTop - pose.y) * 4 + m.pivotY + TOUCH) - 1;
                    for (int cy = Math.min(from, pose.model.sizeY - 1); cy >= 0; cy--) {
                        double t = pose.y + (cy + 1 - m.pivotY) / 4;
                        if (t <= top) {
                            break;
                        }
                        if (Mover.solid(pose.model, cx, cy, cz) && !Mover.solid(pose.model, cx, cy + 1, cz)) {
                            top = t;
                            best = m;
                            level = cy;
                            break;
                        }
                    }
                }
            }
        }
        if (best == null) {
            return false;
        }
        out.piece = new Deck(this, best, level);
        out.top = top;
        return true;
    }

    @Override
    public double top(Object piece, double x, double z, double halfWidth, float seconds) {
        if (!(piece instanceof Deck d)) {
            return Double.NaN;
        }
        d.mover.now(seconds + clock.ahead, pose);
        see(d.mover, x, z, halfWidth);
        for (int cz = (int) Math.floor(v - half + TOUCH); cz <= (int) Math.floor(v + half - TOUCH) && !pose.gone; cz++) {
            for (int cx = (int) Math.floor(u - half + TOUCH); cx <= (int) Math.floor(u + half - TOUCH); cx++) {
                if (Mover.solid(pose.model, cx, d.level, cz)) {
                    return pose.y + (d.level + 1 - d.mover.pivotY) / 4;
                }
            }
        }
        return Double.NaN;
    }

    @Override
    public void carried(Object piece, double x, double z, float from, float to, double[] out) {
        out[0] = 0;
        out[1] = 0;
        if (!(piece instanceof Deck d)) {
            return;
        }
        d.mover.now(from + clock.ahead, pose);
        d.mover.now(to + clock.ahead, then);
        double turn = then.yaw - pose.yaw;
        double c = Math.cos(turn);
        double s = Math.sin(turn);
        double dx = x - pose.x;
        double dz = z - pose.z;
        out[0] = then.x + dx * c - dz * s - x;
        out[1] = then.z + dx * s + dz * c - z;
    }

    @Override
    public long name(Object piece) {
        return piece instanceof Deck d && d.of == this ? ((long) movers.indexOf(d.mover) << 9 | d.level) << 3 | which << 2 | 3 : 0;
    }

    @Override
    public Object named(long name, double x, double z) {
        int i = (int) (name >> 12);
        return (name & 3) == 3 && (name >> 2 & 1) == which && i < movers.size() ? new Deck(this, movers.get(i), (int) (name >> 3 & 511)) : null;
    }

    @Override
    public boolean spot(Object piece, double x, double z, float seconds, double[] out) {
        if (!(piece instanceof Deck d)) {
            return false;
        }
        d.mover.now(seconds + clock.ahead, pose);
        see(d.mover, x, z, 0);
        out[0] = u;
        out[1] = v;
        out[2] = pose.yaw;
        return true;
    }

    @Override
    public boolean place(Object piece, double a, double b, double halfWidth, float seconds, double[] out) {
        if (!(piece instanceof Deck d)) {
            return false;
        }
        d.mover.now(seconds + clock.ahead, pose);
        if (pose.gone || !Mover.solid(pose.model, (int) Math.floor(a), d.level, (int) Math.floor(b))) {
            return false;
        }
        double c = Math.cos(pose.yaw);
        double s = Math.sin(pose.yaw);
        double du = (a - d.mover.pivotX) / 4;
        double dv = (b - d.mover.pivotZ) / 4;
        out[0] = pose.x + du * c - dv * s;
        out[1] = pose.y + (d.level + 1 - d.mover.pivotY) / 4;
        out[2] = pose.z + du * s + dv * c;
        out[3] = pose.yaw;
        return true;
    }

    @Override
    public boolean pushOut(double x, double y, double z, double halfWidth, double height, Object standing, float seconds, double[] out) {
        out[0] = 0;
        out[1] = 0;
        out[2] = 0;
        boolean any = false;
        for (Mover m : movers) {
            m.now(seconds + clock.ahead, pose);
            if (!near(m, x, y, z)) {
                continue;
            }
            see(m, x + out[0], z + out[2], halfWidth);
            FineModel model = pose.model;
            int y0 = Math.max(0, (int) Math.floor((y + STEP - pose.y) * 4 + m.pivotY + TOUCH));
            int y1 = Math.min(model.sizeY - 1, (int) Math.floor((y + height - pose.y) * 4 + m.pivotY - TOUCH));
            if (!inside(model, u, v, y0, y1)) {
                continue;
            }
            // Out the short way, along or across it, as far as there is something in the way.
            double least = 10;
            double du = 0;
            double dv = 0;
            for (int way = 0; way < 4; way++) {
                double far = way(model, way, y0, y1);
                if (far < least) {
                    least = far;
                    du = way == 0 ? far : way == 1 ? -far : 0;
                    dv = way == 2 ? far : way == 3 ? -far : 0;
                }
            }
            if (least < 10) {
                double c = Math.cos(pose.yaw);
                double s = Math.sin(pose.yaw);
                out[0] += (du * c - dv * s) / 4;
                out[2] += (du * s + dv * c) / 4;
                any = true;
            }
        }
        return any && (out[0] != 0 || out[2] != 0);
    }

    /** How many cubes a box has to go one way to be out of everything; 10 for too far. */
    private double way(FineModel model, int way, int y0, int y1) {
        double gone = 0;
        while (gone < 10) {
            double cu = u + (way == 0 ? gone : way == 1 ? -gone : 0);
            double cv = v + (way == 2 ? gone : way == 3 ? -gone : 0);
            if (!inside(model, cu, cv, y0, y1)) {
                return gone;
            }
            // To the next line between cubes.
            double edge = way == 0 ? cu - half : way == 1 ? cu + half : way == 2 ? cv - half : cv + half;
            double next = way % 2 == 0 ? Math.floor(edge + TOUCH) + 1 - edge : edge - Math.ceil(edge - TOUCH) + 1;
            gone += Math.max(1e-4, next + TOUCH);
        }
        return 10;
    }

    private boolean inside(FineModel model, double cu, double cv, int y0, int y1) {
        for (int cy = y0; cy <= y1; cy++) {
            for (int cz = (int) Math.floor(cv - half + TOUCH); cz <= (int) Math.floor(cv + half - TOUCH); cz++) {
                for (int cx = (int) Math.floor(cu - half + TOUCH); cx <= (int) Math.floor(cu + half - TOUCH); cx++) {
                    if (Mover.solid(model, cx, cy, cz)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Several grounds as one. */
    record Both(MovingGround a, MovingGround b) implements MovingGround {
        @Override
        public boolean floor(double x, double z, double halfWidth, double minTop, double maxTop, float seconds, Contact out) {
            if (!a.floor(x, z, halfWidth, minTop, maxTop, seconds, out)) {
                return b.floor(x, z, halfWidth, minTop, maxTop, seconds, out);
            }
            Object piece = out.piece;
            double top = out.top;
            if (!b.floor(x, z, halfWidth, top, maxTop, seconds, out)) {
                out.piece = piece;
                out.top = top;
            }
            return true;
        }

        @Override
        public double top(Object piece, double x, double z, double halfWidth, float seconds) {
            return whose(piece).top(piece, x, z, halfWidth, seconds);
        }

        @Override
        public void carried(Object piece, double x, double z, float from, float to, double[] out) {
            whose(piece).carried(piece, x, z, from, to, out);
        }

        private MovingGround whose(Object piece) {
            return piece instanceof Deck d ? d.of : a;
        }

        @Override
        public long name(Object piece) {
            return whose(piece).name(piece);
        }

        @Override
        public Object named(long name, double x, double z) {
            Object piece = a.named(name, x, z);
            return piece != null ? piece : b.named(name, x, z);
        }

        @Override
        public boolean spot(Object piece, double x, double z, float seconds, double[] out) {
            return whose(piece).spot(piece, x, z, seconds, out);
        }

        @Override
        public boolean place(Object piece, double u, double v, double halfWidth, float seconds, double[] out) {
            return whose(piece).place(piece, u, v, halfWidth, seconds, out);
        }

        @Override
        public boolean pushOut(double x, double y, double z, double halfWidth, double height, Object standing, float seconds, double[] out) {
            return a.pushOut(x, y, z, halfWidth, height, standing, seconds, out) || b.pushOut(x, y, z, halfWidth, height, standing, seconds, out);
        }
    }
}
