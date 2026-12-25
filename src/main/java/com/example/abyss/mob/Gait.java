package com.example.abyss.mob;

import com.example.abyss.life.Footing;
import com.example.abyss.world.World;

/**
 * Feet that stand where they were put until the body has gone on, and then step: nothing slides. They step in groups, the others standing meanwhile, and
 * each finds its own ground.
 */
final class Gait {

    private final float[] side;
    private final float[] ahead;
    private final int[] group;
    private final int groups;
    final double[] x;
    final double[] y;
    final double[] z;
    private final double[] wasX;
    private final double[] wasY;
    private final double[] wasZ;
    private final double[] fromX;
    private final double[] fromY;
    private final double[] fromZ;
    private final double[] toX;
    private final double[] toY;
    private final double[] toZ;
    /** How far through a step, or -1 where it stands. */
    private final float[] step;
    private float takes = 0.3f;
    private boolean placed;
    /** The longest a step takes, and how far up and down a foot finds ground: more for what is large. */
    float longest = 0.42f;
    int climbs = 1;
    /** Feet put down since somebody last asked. */
    private int down;

    /** @param feet per foot how far to the left of the middle and how far ahead it stands, in blocks, and which group it steps with */
    Gait(float... feet) {
        int n = feet.length / 3;
        side = new float[n];
        ahead = new float[n];
        group = new int[n];
        int most = 0;
        for (int i = 0; i < n; i++) {
            side[i] = feet[i * 3];
            ahead[i] = feet[i * 3 + 1];
            group[i] = (int) feet[i * 3 + 2];
            most = Math.max(most, group[i]);
        }
        groups = most + 1;
        x = new double[n];
        y = new double[n];
        z = new double[n];
        wasX = new double[n];
        wasY = new double[n];
        wasZ = new double[n];
        fromX = new double[n];
        fromY = new double[n];
        fromZ = new double[n];
        toX = new double[n];
        toY = new double[n];
        toZ = new double[n];
        step = new float[n];
        java.util.Arrays.fill(step, -1);
    }

    int feet() {
        return x.length;
    }

    /** Puts every foot where it belongs, at once. */
    void place(World world, double cx, double cy, double cz, double yaw) {
        for (int i = 0; i < x.length; i++) {
            x[i] = cx + home(i, yaw, true);
            z[i] = cz + home(i, yaw, false);
            y[i] = ground(world, x[i], cy, z[i]);
            step[i] = -1;
        }
        placed = true;
        remember();
    }

    private void remember() {
        System.arraycopy(x, 0, wasX, 0, x.length);
        System.arraycopy(y, 0, wasY, 0, x.length);
        System.arraycopy(z, 0, wasZ, 0, x.length);
    }

    /** Where a foot is between two ticks. */
    double[] foot(int i, float alpha) {
        return new double[]{wasX[i] + (x[i] - wasX[i]) * alpha, wasY[i] + (y[i] - wasY[i]) * alpha, wasZ[i] + (z[i] - wasZ[i]) * alpha};
    }

    private double home(int i, double yaw, boolean along) {
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        return along ? s * side[i] + c * ahead[i] : -c * side[i] + s * ahead[i];
    }

    private double ground(World world, double x, double y, double z) {
        double g = world == null ? y : Footing.ground(world, x, y, z, climbs, climbs);
        return Double.isNaN(g) ? y : g;
    }

    /**
     * A moment of walking.
     *
     * @param vx     how fast the body goes, in blocks a second
     * @param stride how far it goes in a whole step of all its feet, in blocks
     * @param lift   how high a foot comes up
     */
    void tick(World world, double cx, double cy, double cz, double yaw, double vx, double vz, float dt, float stride, float lift) {
        if (!placed || Math.abs(x[0] - cx - home(0, yaw, true)) + Math.abs(z[0] - cz - home(0, yaw, false)) > 8 * climbs) {
            place(world, cx, cy, cz, yaw);
        }
        remember();
        double speed = Math.hypot(vx, vz);
        takes = (float) Math.clamp(stride / groups / Math.max(0.2, speed), 0.09, longest);
        int stepping = -1;
        for (int i = 0; i < x.length; i++) {
            if (step[i] >= 0) {
                step[i] += dt / takes;
                float u = Math.min(1, step[i]);
                float e = u * u * (3 - 2 * u);
                x[i] = fromX[i] + (toX[i] - fromX[i]) * e;
                z[i] = fromZ[i] + (toZ[i] - fromZ[i]) * e;
                y[i] = fromY[i] + (toY[i] - fromY[i]) * e + Math.sin(Math.PI * u) * (lift + Math.abs(toY[i] - fromY[i]) * 0.4);
                if (u >= 1) {
                    step[i] = -1;
                    y[i] = toY[i];
                    down++;
                } else {
                    stepping = group[i];
                }
            }
        }
        // The group that is furthest from where it belongs goes next.
        int next = -1;
        double worst = Math.max(0.05, Math.min(0.5, speed * 0.4) * stride * 0.4);
        if (stepping < 0) {
            for (int i = 0; i < x.length; i++) {
                double off = Math.hypot(cx + home(i, yaw, true) - x[i], cz + home(i, yaw, false) - z[i]);
                if (off > worst) {
                    worst = off;
                    next = group[i];
                }
            }
        }
        if (next < 0) {
            return;
        }
        double lead = takes * 1.5;
        for (int i = 0; i < x.length; i++) {
            if (group[i] == next) {
                fromX[i] = x[i];
                fromY[i] = y[i];
                fromZ[i] = z[i];
                toX[i] = cx + home(i, yaw, true) + vx * lead;
                toZ[i] = cz + home(i, yaw, false) + vz * lead;
                toY[i] = ground(world, toX[i], cy, toZ[i]);
                step[i] = 0;
            }
        }
    }

    /** Goes with something that carries the body along, or lets every foot hang where it would be: for what is in the air. */
    void hang(double cx, double cy, double cz, double yaw, float below, float dt) {
        remember();
        float k = Math.min(1, dt * 14);
        for (int i = 0; i < x.length; i++) {
            x[i] += (cx + home(i, yaw, true) * 0.8 - x[i]) * k;
            y[i] += (cy - below - y[i]) * k;
            z[i] += (cz + home(i, yaw, false) * 0.8 - z[i]) * k;
            step[i] = -1;
        }
        placed = true;
    }

    /** How high the feet stand on the average, from one end to the other or from side to side: for how the body leans. */
    double height(boolean front, boolean back) {
        double sum = 0;
        int n = 0;
        for (int i = 0; i < x.length; i++) {
            if (ahead[i] >= 0 ? front : back) {
                sum += step[i] >= 0 ? toY[i] : y[i];
                n++;
            }
        }
        return n == 0 ? 0 : sum / n;
    }

    /** Whether any foot is up. */
    boolean stepping() {
        for (float s : step) {
            if (s >= 0) {
                return true;
            }
        }
        return false;
    }

    /** Whether one foot is in the air. */
    boolean up(int i) {
        return step[i] >= 0;
    }

    /** How many feet came down since the last time. */
    int landed() {
        int n = down;
        down = 0;
        return n;
    }
}
