package com.example.abyss.mob;

import com.example.abyss.world.MovingGround;
import java.util.ArrayList;
import java.util.List;

/** What lives there and is large enough to stand on: ground that goes somewhere, asleep on too. A piece of it is the animal itself. */
final class Backs implements MovingGround {

    private final MovingGround other;
    private final Pit pit;
    /** Those that are about, and the clock's time in the tick they were last moved. */
    final List<Mob> backs = new ArrayList<>();
    float now;
    private float tick = 1 / 60f;

    Backs(Pit pit, MovingGround other) {
        this.pit = pit;
        this.other = other;
    }

    /** After all of them have moved. */
    void moved(float dt, float seconds) {
        tick = dt;
        now = seconds;
        backs.clear();
        for (Mob m : pit.mobs()) {
            if (m.carries() && !m.gone()) {
                backs.add(m);
            }
        }
    }

    /** How far on from its last place one is at a moment: 1 for where it is now, 0 for a tick ago. */
    private double part(float seconds) {
        double p = 1 + (seconds - now) / tick;
        return p > 3 || p < -3 ? 1 : p;
    }

    /** The place of a spot of the world on one of them: to its left and ahead, into out. */
    private static void spot(Mob m, double p, double x, double z, double[] out) {
        double mx = m.wasX + (m.x - m.wasX) * p;
        double mz = m.wasZ + (m.z - m.wasZ) * p;
        double yaw = m.wasYaw + Math.IEEEremainder(m.yaw - m.wasYaw, 2 * Math.PI) * p;
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        double dx = x - mx;
        double dz = z - mz;
        out[0] = s * dx - c * dz;
        out[1] = c * dx + s * dz;
    }

    private static double high(Mob m, double p, double x, double z) {
        double[] at = new double[2];
        spot(m, p, x, z, at);
        double h = m.back(at[0], at[1]);
        return Double.isNaN(h) ? h : m.wasY + (m.y - m.wasY) * p + h;
    }

    @Override
    public boolean floor(double x, double z, double halfWidth, double minTop, double maxTop, float seconds, Contact out) {
        boolean any = other.floor(x, z, halfWidth, minTop, maxTop, seconds, out);
        double p = part(seconds);
        for (Mob m : backs) {
            if (Math.abs(m.x - x) > m.reach() * 1.6 || Math.abs(m.z - z) > m.reach() * 1.6) {
                continue;
            }
            double h = high(m, p, x, z);
            if (h >= minTop && h <= maxTop && (!any || h > out.top)) {
                any = true;
                out.piece = m;
                out.top = h;
            }
        }
        return any;
    }

    @Override
    public double top(Object piece, double x, double z, double halfWidth, float seconds) {
        return piece instanceof Mob m ? backs.contains(m) ? high(m, part(seconds), x, z) : Double.NaN : other.top(piece, x, z, halfWidth, seconds);
    }

    @Override
    public void carried(Object piece, double x, double z, float from, float to, double[] out) {
        if (!(piece instanceof Mob m)) {
            other.carried(piece, x, z, from, to, out);
            return;
        }
        double[] at = new double[2];
        spot(m, part(from), x, z, at);
        double p = part(to);
        double yaw = m.wasYaw + Math.IEEEremainder(m.yaw - m.wasYaw, 2 * Math.PI) * p;
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        out[0] = m.wasX + (m.x - m.wasX) * p + s * at[0] + c * at[1] - x;
        out[1] = m.wasZ + (m.z - m.wasZ) * p - c * at[0] + s * at[1] - z;
    }

    @Override
    public long name(Object piece) {
        return piece instanceof Mob m ? Pit.slot(m) << 2 | 1 : other.name(piece);
    }

    @Override
    public Object named(long name, double x, double z) {
        if ((name & 3) != 1) {
            return other.named(name, x, z);
        }
        for (Mob m : backs) {
            if (name(m) == name) {
                return m;
            }
        }
        return null;
    }

    @Override
    public boolean spot(Object piece, double x, double z, float seconds, double[] out) {
        if (!(piece instanceof Mob m)) {
            return other.spot(piece, x, z, seconds, out);
        }
        double p = part(seconds);
        spot(m, p, x, z, out);
        out[2] = m.wasYaw + Math.IEEEremainder(m.yaw - m.wasYaw, 2 * Math.PI) * p;
        return true;
    }

    @Override
    public boolean place(Object piece, double a, double b, double halfWidth, float seconds, double[] out) {
        if (!(piece instanceof Mob m)) {
            return other.place(piece, a, b, halfWidth, seconds, out);
        }
        double h = backs.contains(m) ? m.back(a, b) : Double.NaN;
        if (Double.isNaN(h)) {
            return false;
        }
        double p = part(seconds);
        double yaw = m.wasYaw + Math.IEEEremainder(m.yaw - m.wasYaw, 2 * Math.PI) * p;
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        out[0] = m.wasX + (m.x - m.wasX) * p + s * a + c * b;
        out[1] = m.wasY + (m.y - m.wasY) * p + h;
        out[2] = m.wasZ + (m.z - m.wasZ) * p - c * a + s * b;
        out[3] = yaw;
        return true;
    }

    @Override
    public boolean pushOut(double x, double y, double z, double halfWidth, double height, Object standing, float seconds, double[] out) {
        double p = part(seconds);
        for (Mob m : backs) {
            if (Math.abs(m.x - x) < m.reach() * 1.6 && Math.abs(m.z - z) < m.reach() * 1.6) {
                double[] at = new double[2];
                spot(m, p, x, z, at);
                double yaw = m.wasYaw + Math.IEEEremainder(m.yaw - m.wasYaw, 2 * Math.PI) * p;
                if (m.trunk(at[0], y - m.wasY - (m.y - m.wasY) * p, at[1], halfWidth, at)) {
                    out[0] = Math.sin(yaw) * at[0] + Math.cos(yaw) * at[1];
                    out[1] = 0;
                    out[2] = -Math.cos(yaw) * at[0] + Math.sin(yaw) * at[1];
                    return true;
                }
            }
            if (m == standing || Math.abs(m.x - x) > m.reach() * 1.6 || Math.abs(m.z - z) > m.reach() * 1.6) {
                continue;
            }
            double top = high(m, p, x, z);
            double low = m.wasY + (m.y - m.wasY) * p + m.belly();
            if (Double.isNaN(top) || y >= top - 0.05 || y + height <= low) {
                continue;
            }
            out[0] = out[1] = out[2] = 0;
            if (top - y < 1.2) {
                out[1] = top - y; // up onto it
            } else if (y + height - low < 1.5) {
                out[1] = low - y - height;
            } else {
                double dx = x - m.x;
                double dz = z - m.z;
                double d = Math.max(0.1, Math.hypot(dx, dz));
                out[0] = dx / d * 0.25;
                out[2] = dz / d * 0.25;
            }
            return true;
        }
        return other.pushOut(x, y, z, halfWidth, height, standing, seconds, out);
    }
}
