package com.example.abyss.play;

import com.example.abyss.art.Grapnel;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Gifts;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Device;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Water;
import com.example.abyss.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * How a rope hangs that is set up somewhere ({@link Device}): from what holds it to the edge, over that and down close along the wall, with whatever is left of it in loops at the foot.
 * Whoever climbs on it draws it out to themselves, tight above them, and it hangs down loose from their hands.
 */
final class Hung {

    /** How far from the wall it hangs, and how far from their middle, towards that, a climber has it in their hands: seen from outside, and through their own eyes. */
    private static final double OFF = 0.07;
    static final double HELD = 0.2, HELD_EYES = 0.33;
    private static final double[][] WAYS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /** Somebody who hangs on one now: where their feet are, and until when that is known. */
    private record Grip(double x, double y, double z, double until, double held) {
    }

    private final Play play;
    private final List<Grip> grips = new ArrayList<>();

    Hung(Play play) {
        this.play = play;
    }

    /** Somebody else climbs there. */
    void grips(double x, double y, double z, double age) {
        grips.removeIf(g -> age > g.until || Math.abs(g.x - x) + Math.abs(g.z - z) + Math.abs(g.y - y) < 0.5);
        grips.add(new Grip(x, y, z, age + 0.12, HELD));
    }

    /** Which way from the middle of the column it hangs in the wall is that it comes over, as {x, z}; zeros for none. */
    static double[] side(World world, Device d) {
        boolean tied = d.kind() != Kind.ENDLESS_ROPE;
        double best = -9;
        double[] to = {0, 0};
        for (double[] w : WAYS) {
            if (Body.overlapsSolid(world, d.x + w[0] * 0.62 - 0.05, d.y - 0.4, d.z + w[1] * 0.62 - 0.05, d.x + w[0] * 0.62 + 0.05, d.y - 0.2, d.z + w[1] * 0.62 + 0.05)) {
                double s = -(Math.cos(d.yaw) * w[0] + Math.sin(d.yaw) * w[1]) * (tied || d.yaw != 0 ? 1 : 0);
                if (s > best) {
                    best = s;
                    to = w;
                }
            }
        }
        return to;
    }

    void show(Stage stage, Device d, double cx, double cy, double cz, boolean eyes, float open) {
        double far = Math.hypot(d.x - cx, d.z - cz);
        if (far > 60) {
            return;
        }
        boolean grapnel = d.kind() == Kind.GRAPNEL;
        boolean tied = d.kind() != Kind.ENDLESS_ROPE;
        double[] w = side(play.world, d);
        double y = d.y + (grapnel ? 0 : 0.04);
        double dx = d.x + w[0] * (0.5 - OFF);
        double dz = d.z + w[1] * (0.5 - OFF);
        // Where it comes from: what it is tied to, or a little way in over the edge.
        double tx = tied ? d.x - Math.cos(d.yaw) * (d.since - (grapnel ? 0.24 : 0)) : d.x + w[0] * 0.8;
        double tz = tied ? d.z - Math.sin(d.yaw) * (d.since - (grapnel ? 0.24 : 0)) : d.z + w[1] * 0.8;
        List<double[]> at = new ArrayList<>();
        at.add(new double[]{tx, y, tz});
        if (Math.hypot(tx - dx, tz - dz) > 0.1) {
            double n = Math.hypot(tx - dx, tz - dz);
            double ex = dx + (tx - dx) / n * Math.min(n, 0.12);
            double ez = dz + (tz - dz) / n * Math.min(n, 0.12);
            at.add(new double[]{ex, y, ez}); // round the edge, not in a corner
        }
        Grip g = held(d, eyes);
        double foot = d.extent;
        double left = tied ? Play.ropeLong(d.item) - d.since - (d.y - d.extent) : 0;
        if (g == null) {
            at.add(new double[]{dx, y - 0.08, dz});
            down(stage, at, dx, dz, foot, cx, cy, cz, open);
        } else {
            double hx = d.x + w[0] * g.held;
            double hz = d.z + w[1] * g.held;
            double top = Math.min(y - 0.12, g.y + 1.95);
            at.add(new double[]{dx, y - 0.08, dz});
            at.add(new double[]{hx, top - 0.35, hz});
            down(stage, at, hx, hz, foot, cx, cy, cz, open);
        }
        if (left > 0.8 && Body.overlapsSolid(play.world, d.x - 0.1, foot - 0.2, d.z - 0.1, d.x + 0.1, foot - 0.01, d.z + 0.1)) {
            Grapnel.loops(stage, d.x + w[0] * 0.12, foot, d.z + w[1] * 0.12, left, (int) Math.floor(d.x * 3 + d.z * 7) & 31, cx, cy, cz);
        }
    }

    /** Through those places, and from the last of them straight down. */
    private static void down(Stage stage, List<double[]> at, double x, double z, double foot, double cx, double cy, double cz, float open) {
        float[] to = new float[3 * at.size()];
        for (int i = 0; i < at.size(); i++) {
            to[3 * i] = (float) (at.get(i)[0] - cx);
            to[3 * i + 1] = (float) (Math.max(foot, at.get(i)[1]) - cy);
            to[3 * i + 2] = (float) (at.get(i)[2] - cz);
        }
        Water.through(stage, to, at.size(), false, open);
        Water.rope(stage, (float) (x - cx), (float) (at.getLast()[1] - cy), (float) (foot - cy), (float) (z - cz), open);
    }

    /** Who hangs highest on it, or null. */
    private Grip held(Device d, boolean eyes) {
        Player p = play.player;
        Grip best = null;
        if ((p.gifts.way == Gifts.Way.CLIMB || p.gifts.way == Gifts.Way.OVER && p.over() < 0.12f) && on(d, p.x, p.y, p.z)) {
            best = new Grip(p.x, p.y, p.z, 0, eyes ? HELD_EYES : HELD);
        }
        for (Grip g : grips) {
            if (play.air.age() <= g.until && on(d, g.x, g.y, g.z) && (best == null || g.y > best.y)) {
                best = g;
            }
        }
        return best;
    }

    private static boolean on(Device d, double x, double y, double z) {
        return Math.abs(x - d.x) < 0.9 && Math.abs(z - d.z) < 0.9 && y > d.extent - 1.5 && y < d.y + 0.5;
    }
}
