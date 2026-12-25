package com.example.abyss.art;

import com.example.abyss.life.Stage;
import com.example.abyss.sound.Sound;

import java.util.ArrayList;
import java.util.List;

/**
 * A line of silk out of a wrist: it flies to what its owner looked at and holds there. What it does to whoever hangs on it is up to them; this knows where it is held,
 * goes round corners, and lets go when what it stuck to isn't there any more.
 */
public final class Silk implements Going {

    /** How fast it flies, in blocks a second. */
    private static final double FAST = 85;

    /** Whether something is still there to hold on to. */
    public interface Holds {
        boolean holds(double x, double y, double z);
    }

    private final Field field;
    private final User by;
    private final Holds wall;
    private final Dots dots = new Dots(0xe9ecf2, 0.18f);
    /** Where it is held, and where it goes round something, from the far end to the near one. */
    private final List<double[]> corners = new ArrayList<>();
    private final double most;
    private final boolean sticks;
    private double out;
    private boolean lets;
    private float loose;
    private int ticks;
    private double[] end;
    /** How long it hangs at the most between them and where it is held: what is more than that sags. */
    private double slack;

    /**
     * @param far    how far it is to where it goes
     * @param sticks whether there is anything there
     */
    public Silk(Field field, User by, float[] ray, double far, boolean sticks, Holds wall) {
        this.field = field;
        this.by = by;
        this.wall = wall;
        this.sticks = sticks;
        double x = by.x();
        double y = by.y() + by.eyes();
        double z = by.z();
        corners.add(new double[]{x + ray[0] * far, y + ray[1] * far, z + ray[2] * far});
        most = distance(corners.getFirst(), wrist());
        field.heard(Sound.BOW_LOOSE, x, y - 0.4, z, 0.5f, 1.7f);
    }

    private double[] seen;

    /** That is where the hand is seen that it comes out of. */
    public void from(double x, double y, double z) {
        seen = new double[]{x, y, z};
    }

    private double[] wrist() {
        if (seen != null && Math.abs(seen[0] - by.x()) + Math.abs(seen[1] - by.y() - by.eyes()) + Math.abs(seen[2] - by.z()) < 2.2) {
            return seen;
        }
        double yaw = by.yaw();
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        double tall = by.eyes();
        return new double[]{by.x() + c * 0.32 + s * 0.24, by.y() + tall * 0.95, by.z() + s * 0.32 - c * 0.24};
    }

    private static double distance(double[] a, double[] b) {
        return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }

    /** Whether it has got there and holds. */
    public boolean held() {
        return !lets && sticks && out >= most;
    }

    /** The place it is held at that is nearest to them. */
    public double[] at() {
        return corners.getLast();
    }

    /** They let it be so long, from the last corner on. */
    public void hangs(double how) {
        slack = Math.max(0, how - distance(corners.getLast(), wrist()));
    }

    public void lets() {
        if (!lets) {
            lets = true;
            end = wrist();
        }
    }

    public boolean gone() {
        return lets;
    }

    @Override
    public boolean tick(float dt) {
        ticks++;
        if (lets) {
            loose += dt;
            return loose < 0.55f;
        }
        if (!by.there()) {
            lets();
            return true;
        }
        if (out < most) {
            out += FAST * dt;
            if (out >= most) {
                double[] at = corners.getFirst();
                if (sticks) {
                    field.heard(Sound.SUCKERS, at[0], at[1], at[2], 1, 1.4f);
                } else {
                    lets();
                }
            }
            return true;
        }
        if (ticks % 6 == 0) {
            double[] first = corners.getFirst();
            if (!wall.holds(first[0], first[1], first[2])) {
                lets();
                return true;
            }
        }
        rounds();
        return true;
    }

    /** It lies against what comes between: there is a corner then, and it hangs from that. Seen past it again it is straight again. */
    private void rounds() {
        double[] me = {by.x(), by.y() + by.eyes() * 0.95, by.z()};
        double[] last = corners.getLast();
        double far = distance(me, last);
        if (far > 1.2) {
            float[] d = {(float) ((last[0] - me[0]) / far), (float) ((last[1] - me[1]) / far), (float) ((last[2] - me[2]) / far)};
            double free = field.free(me[0], me[1], me[2], d, far);
            if (free < far - 0.7 && free > 0.6 && corners.size() < 6) {
                corners.add(new double[]{me[0] + d[0] * (free - 0.05), me[1] + d[1] * (free - 0.05), me[2] + d[2] * (free - 0.05)});
                return;
            }
        }
        if (corners.size() > 1 && ticks % 4 == 0) {
            double[] old = corners.get(corners.size() - 2);
            double to = distance(me, old);
            float[] d = {(float) ((old[0] - me[0]) / to), (float) ((old[1] - me[1]) / to), (float) ((old[2] - me[2]) / to)};
            if (field.free(me[0], me[1], me[2], d, to) > to - 0.35) {
                corners.removeLast();
            }
        }
    }

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        double[] hand = lets ? end : wrist();
        dots.begin(stage);
        double[] p = corners.getFirst();
        if (!lets && out < most) {
            double k = out / most;
            p = new double[]{hand[0] + (p[0] - hand[0]) * k, hand[1] + (p[1] - hand[1]) * k, hand[2] + (p[2] - hand[2]) * k};
        }
        for (int i = 1; i <= corners.size(); i++) {
            double[] q = i == corners.size() ? hand : corners.get(i);
            sags(p, q, i == corners.size() ? slack : 0, cx, cy, cz);
            p = q;
        }
        if (!lets && out >= most) {
            double[] a = corners.getFirst(); // where it sticks it is spread out a little
            for (int i = 0; i < 7; i++) {
                double w = i * 2.4;
                dots.dot(a[0] - cx + 0.07 * Math.cos(w), a[1] - cy + 0.07 * Math.sin(w * 1.7), a[2] - cz + 0.07 * Math.sin(w), 0.03f);
            }
        }
        dots.end();
    }

    private void sags(double[] a, double[] b, double extra, double cx, double cy, double cz) {
        double far = distance(a, b);
        double sag = Math.min(1.6, Math.sqrt(extra * far) * 0.55) + (lets ? 5 * loose * loose : 0);
        // As thick as a cord where it is near, and never thinner than can be made out; every cube touches the next.
        double at = 0;
        for (int i = 0; i < 700 && at <= far; i++) {
            double k = at / Math.max(0.01, far);
            double x = a[0] + (b[0] - a[0]) * k - cx;
            double y = a[1] + (b[1] - a[1]) * k - sag * 4 * k * (1 - k) - cy;
            double z = a[2] + (b[2] - a[2]) * k - cz;
            double near = Math.sqrt(x * x + y * y + z * z);
            float size = (float) Math.clamp(near * 0.0045, 0.009, 0.07);
            dots.dot(x, y, z, lets ? size * (1 - loose / 0.55f) : size, 0);
            at += size * 1.25;
        }
    }
}
