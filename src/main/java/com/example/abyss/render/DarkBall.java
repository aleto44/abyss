package com.example.abyss.render;

/**
 * The edge of the dark a Dark Lantern gives off, as whoever stands outside it sees it: tiny dark cubes, thick in some places and thin in others, that come and go.
 * They keep to their places in the world, so the ball goes through them as its bearer walks. How dark it is in there is the world's light's business
 * ({@link WorldShaders}).
 */
public final class DarkBall {

    /** Blocks between two places where there can be one. */
    private static final double STEP = 0.4;
    /** How thick the edge is, in blocks. */
    private static final double THICK = 1.1;
    /** So far round the line from the camera to the bearer there are none, so that they are seen. */
    private static final double SIGHT = 1.5;
    /** None are so near before the camera. */
    private static final double CLOSE = 2.6;
    private static final float HALF = 0.068f;

    private DarkBall() {
    }

    /** Adds them: where the ball's middle is, how far it goes, where the camera is, and seconds that go by. */
    public static void fill(SmallCubes to, double x, double y, double z, double far, double cx, double cy, double cz, double seconds) {
        // Who looks from in it, as its bearer does from behind too, has none of them before their eyes: there it is the dusk that shows how far it goes.
        double outside = Math.clamp((Math.sqrt(square(cx - x) + square(cy - y) + square(cz - z)) - far) / 3, 0, 1);
        if (outside == 0) {
            return;
        }
        int reach = (int) Math.ceil((far + 0.6) / STEP);
        int mx = (int) Math.floor(x / STEP);
        int my = (int) Math.floor(y / STEP);
        int mz = (int) Math.floor(z / STEP);
        for (int i = -reach; i <= reach; i++) {
            for (int j = -reach; j <= reach; j++) {
                for (int k = -reach; k <= reach; k++) {
                    int gx = mx + i;
                    int gy = my + j;
                    int gz = mz + k;
                    double middle = Math.sqrt(square((gx + 0.5) * STEP - x) + square((gy + 0.5) * STEP - y) + square((gz + 0.5) * STEP - z));
                    if (Math.abs(middle - (far - 0.45)) > THICK / 2 + STEP) {
                        continue;
                    }
                    double px = (gx + 0.15 + 0.7 * hash(gx, gy, gz, 1)) * STEP;
                    double py = (gy + 0.15 + 0.7 * hash(gx, gy, gz, 2)) * STEP;
                    double pz = (gz + 0.15 + 0.7 * hash(gx, gy, gz, 3)) * STEP;
                    double off = Math.sqrt(square(px - x) + square(py - y) + square(pz - z));
                    double edge = 1 - Math.abs(off - (far - 0.45)) / (THICK / 2);
                    if (edge <= 0) {
                        continue;
                    }
                    double clump = 0.5 + 0.5 * Math.sin(px * 1.3 + 2.1 * Math.sin(pz * 0.9 + py * 0.4)) * Math.sin(py * 1.7 + 1.3 * Math.sin(px * 0.7) + 0.13 * seconds);
                    double there = hash(gx, gy, gz, 4) - (0.25 + 0.6 * clump) * outside;
                    double comes = 0.6 + 0.4 * Math.sin(seconds * (0.5 + 0.7 * hash(gx, gy, gz, 5)) + 6.28 * hash(gx, gy, gz, 6));
                    double size = HALF * Math.min(1, 2.2 * edge) * comes * (0.45 + 0.55 * hash(gx, gy, gz, 7)) * clear(px, py, pz, x, y, z, cx, cy, cz);
                    if (there < 0 && size > 0.008) {
                        float shade = 0.006f + 0.010f * (float) hash(gx, gy, gz, 8);
                        to.put((float) (px - cx), (float) (py - cy), (float) (pz - cz), (float) size, shade, shade * 1.1f, shade * 1.6f, 1);
                    }
                }
            }
        }
    }

    /** How much of one is left where it would stand before the bearer, or right before the camera: from 0, for none of it. */
    private static double clear(double px, double py, double pz, double x, double y, double z, double cx, double cy, double cz) {
        double dx = x - cx;
        double dy = y - cy;
        double dz = z - cz;
        double along = Math.clamp(((px - cx) * dx + (py - cy) * dy + (pz - cz) * dz) / Math.max(1e-6, dx * dx + dy * dy + dz * dz), 0, 1);
        double ex = px - cx - along * dx;
        double ey = py - cy - along * dy;
        double ez = pz - cz - along * dz;
        double line = Math.sqrt(ex * ex + ey * ey + ez * ez);
        double camera = Math.sqrt(square(px - cx) + square(py - cy) + square(pz - cz));
        return Math.clamp((line - SIGHT * (0.5 + 0.5 * along)) / 0.5, 0, 1) * Math.clamp((camera - CLOSE) / 3, 0, 1);
    }

    private static double square(double v) {
        return v * v;
    }

    private static double hash(int x, int y, int z, int salt) {
        int h = x * 0x9E3779B1 ^ y * 0x85EBCA77 ^ z * 0xC2B2AE3D ^ salt * 0x27D4EB2F;
        h = (h ^ h >>> 15) * 0x2C1B3C6D;
        h = (h ^ h >>> 12) * 0x297A2D39;
        return ((h ^ h >>> 15) & 0xFFFFFF) / (double) 0x1000000;
    }
}
