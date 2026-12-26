package com.example.abyss.entity;

import com.example.abyss.world.World;

/**
 * Getting off a rope or a ladder at the top of it: they take hold of the edge, pull themselves up until they can press down on it, get a foot onto it and stand up. The body goes
 * up beside the edge and then in over it, and through nothing.
 */
final class Ledge {

    /** How long it takes a whole body, in seconds. */
    static final float TAKES = 1.45f;
    /** How high over their feet an edge is that they reach from a rope. */
    private static final double LOW = 1.0, HIGH = 1.98;
    /** How far over the edge or under it what they climb on may end. */
    private static final double NEAR = 0.95;
    /** How high their feet are under the edge, and how far in over it they are, of the way there, from time to time. */
    private static final float[] WHEN = {0, 0.14f, 0.44f, 0.64f, 0.8f, 1};
    private static final float[] IN = {0, 0, 0, 0.02f, 0.2f, 1};

    private boolean on;
    private float u;
    private double fromX;
    private double fromY;
    private double fromZ;
    private double toX;
    private double toZ;
    /** How high the edge is, how far from where they began, and which way. */
    double top;
    double far;
    float wx;
    float wz;

    boolean on() {
        return on;
    }

    /** How far through it they are, 0 to 1. */
    float through() {
        return u;
    }

    void ends() {
        on = false;
    }

    /**
     * Whether there is an edge for them where what they climb on ends, that they can get up onto from there: then they begin.
     *
     * @param end how high up what they climb on goes
     * @param sx  which way it is, if that is known, and {@code sz}; else zeros
     */
    boolean begins(World world, Body b, double end, double sx, double sz, float yaw) {
        double best = -9;
        double cos = Math.cos(Math.toRadians(yaw));
        double sin = Math.sin(Math.toRadians(yaw));
        for (int k = 0; k < 4; k++) {
            int ax = k == 0 ? 1 : k == 1 ? -1 : 0;
            int az = k == 2 ? 1 : k == 3 ? -1 : 0;
            double likes = 2 * (ax * sx + az * sz) + 0.5 * (ax * cos + az * sin);
            if (likes <= best) {
                continue;
            }
            for (double up = Math.floor((b.y + HIGH) * 4) / 4; up >= b.y + LOW; up -= 0.25) {
                double d = Math.abs(up - end) > NEAR ? -1 : at(world, b, up, ax, az);
                if (d >= 0) {
                    best = likes;
                    top = up;
                    far = d;
                    wx = ax;
                    wz = az;
                    break;
                }
            }
        }
        if (best == -9) {
            return false;
        }
        on = true;
        u = 0;
        fromX = b.x;
        fromY = b.y;
        fromZ = b.z;
        toX = b.x + wx * (far + 0.36);
        toZ = b.z + wz * (far + 0.36);
        return true;
    }

    /** How far away the edge of something is that way, so high, with room to come up beside it and to stand on it; -1 for none. */
    private static double at(World world, Body b, double up, int ax, int az) {
        double half = b.halfWidth;
        for (double d = half - 0.05; d < 1; d += 0.05) {
            double x = b.x + ax * (d + 0.05);
            double z = b.z + az * (d + 0.05);
            if (!Body.overlapsSolid(world, x - 0.04, up - 0.2, z - 0.04, x + 0.04, up - 0.02, z + 0.04)) {
                continue;
            }
            double tx = b.x + ax * (d + 0.36);
            double tz = b.z + az * (d + 0.36);
            boolean room = !Body.overlapsSolid(world, tx - half, up + 0.02, tz - half, tx + half, up + Player.HEIGHT, tz + half)
                    && !Body.overlapsSolid(world, b.x - half, b.y + 0.02, b.z - half, b.x + half, up + Player.HEIGHT, b.z + half);
            return room ? d : -1;
        }
        return -1;
    }

    double edgeX() {
        return fromX + wx * far;
    }

    double edgeZ() {
        return fromZ + wz * far;
    }

    /** Has them go on, and says how fast that takes them; false once they are up, or something is in the way. */
    boolean tick(Body b, float dt, float strong) {
        double off = Math.abs(b.y - y(u)) + Math.abs(b.x - x(u)) + Math.abs(b.z - z(u));
        if (off > 0.45) {
            on = false;
            return false;
        }
        u = Math.min(1, u + dt / TAKES * Math.clamp(strong, 0.35f, 1.2f));
        b.vx = (float) ((x(u) - b.x) / dt);
        b.vy = (float) ((y(u) - b.y) / dt);
        b.vz = (float) ((z(u) - b.z) / dt);
        if (u >= 1) {
            on = false;
        }
        return true;
    }

    private double x(float u) {
        return fromX + (toX - fromX) * along(IN, u);
    }

    private double z(float u) {
        return fromZ + (toZ - fromZ) * along(IN, u);
    }

    private double y(float u) {
        double deep = fromY - top;
        float[] by = {(float) deep, (float) deep, -1.02f, -0.45f, 0.03f, 0.01f};
        return top + along(by, u);
    }

    /** Smoothly through some values, slower where it turns. */
    private static double along(float[] v, float u) {
        int i = 0;
        while (i < WHEN.length - 2 && u > WHEN[i + 1]) {
            i++;
        }
        float w = Math.clamp((u - WHEN[i]) / (WHEN[i + 1] - WHEN[i]), 0, 1);
        float h = WHEN[i + 1] - WHEN[i];
        float a = v[i];
        float b = v[i + 1];
        float ma = slope(v, i) * h;
        float mb = slope(v, i + 1) * h;
        float w2 = w * w;
        float w3 = w2 * w;
        return (2 * w3 - 3 * w2 + 1) * a + (w3 - 2 * w2 + w) * ma + (3 * w2 - 2 * w3) * b + (w3 - w2) * mb;
    }

    /** How steep it is at one of them, so that it goes beyond none. */
    private static float slope(float[] v, int i) {
        if (i == 0 || i == v.length - 1) {
            return 0;
        }
        float a = (v[i] - v[i - 1]) / (WHEN[i] - WHEN[i - 1]);
        float b = (v[i + 1] - v[i]) / (WHEN[i + 1] - WHEN[i]);
        return a * b <= 0 ? 0 : 2 * a * b / (a + b);
    }
}
