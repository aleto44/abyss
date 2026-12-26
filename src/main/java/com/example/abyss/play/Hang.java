package com.example.abyss.play;

import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.example.abyss.render.Camera;

/**
 * Where what is open hangs: round the player, upright in the world like they are, a wing to either side of them that is turned in
 * towards them. It is as if it hung where they stand, but drawn that much smaller right before the camera, which looks the same and
 * lets no wall come between. Turns slots of a {@link Spread} into places and what the mouse is on back into slots.
 */
final class Hang {

    /** How far before the camera its middle is drawn: nearer than any wall can be. */
    private static final float AWAY = 0.2f;
    /** How far the wings are turned in, in radians. */
    private static final double FOLD = Math.toRadians(16);
    /** It stands upright until they look up or down by more than this; past that it leans with them, or it would be seen from its edge. */
    private static final float LEAN = 24;
    /** Seen from outside, how far over or under the middle of the screen the middle of it hangs at most, in half heights of the screen: they may stand lower, or out of sight. */
    static final float STRAYS = 0.2f;
    /** What is kept free at the screen's edges, in half heights: under it is a line of what the buttons do. */
    private static final float EDGE = 0.04f;
    private static final float UNDER = 0.1f;
    /** How many slots high the screen is, where they stand, when it is as big as usual. */
    private static final double DOWN = 22;

    private final Vector3 ahead = new Vector3();
    private final Vector3 across = new Vector3();
    private final Vector3 over = new Vector3();
    private float tan;
    private final Vector3 middle = new Vector3();
    /** Which way is right on the left wing and on the right one, on neither, and up on all of it. */
    private final float[][] right = new float[2][3];
    final float[] level = new float[3];
    final float[] up = new float[3];
    /** How long a slot is. */
    float cell;
    /** The same once it has all come out. */
    private float full;
    private boolean placed;
    /** Where they are themselves on it, in slots right and down of its middle: 0 and 0 unless it was moved away from them ({@link #keep}). */
    double bodyU;
    double bodyV;

    /** Nothing hangs any more. */
    void down() {
        placed = false;
    }

    boolean hangs() {
        return placed;
    }

    /**
     * Hangs it.
     *
     * @param at  what it hangs round, from the camera
     * @param b    how far it goes: left, up, right and down of its middle, in slots
     * @param size how many times as big as usual it is to be; it is smaller where that has no room
     * @param out  how far it has come out of them, from 0 to 1
     */
    void place(Camera camera, Vector3 at, double[] b, double size, float out) {
        ahead.set(camera.direction);
        across.set(ahead).crs(camera.up).nor();
        over.set(across).crs(ahead);
        tan = (float) Math.tan(Math.toRadians(camera.fovYDegrees) / 2);
        full = (float) Math.min(2 * tan * AWAY / DOWN * size, room(b, (double) camera.viewportWidth / camera.viewportHeight));
        cell = full * out;
        middle.set(at).scl(AWAY / Math.max(0.1f, at.dot(ahead)));

        double pitch = Math.toRadians(camera.pitchDegrees - Math.clamp(camera.pitchDegrees, -LEAN, LEAN));
        // Level, the way they look: across is always level.
        float fx = across.z;
        float fz = -across.x;
        float cos = (float) Math.cos(pitch);
        float sin = (float) Math.sin(pitch);
        up[0] = -fx * sin;
        up[1] = cos;
        up[2] = -fz * sin;
        level[0] = across.x;
        level[1] = 0;
        level[2] = across.z;
        for (int side = 0; side < 2; side++) {
            float c = (float) Math.cos(FOLD);
            float s = (float) Math.sin(FOLD) * (side == 0 ? 1 : -1);
            right[side][0] = across.x * c + fx * cos * s;
            right[side][1] = sin * s;
            right[side][2] = across.z * c + fz * cos * s;
        }
        bodyU = bodyV = 0;
        placed = true;
    }

    /** How long a slot can be at most for all of it to be on the screen: its outer edges are turned in, so they are nearer and look bigger. */
    private double room(double[] b, double aspect) {
        double halfWide = tan * (aspect - EDGE);
        double halfHigh = tan * (1 - (EDGE + UNDER) / 2);
        double u = Math.max(Math.abs(b[0]), Math.abs(b[2]));
        double across = halfWide * AWAY / (u * (Math.cos(FOLD) + halfWide * Math.sin(FOLD)));
        return Math.min(across, halfHigh * AWAY / ((b[3] - b[1]) / 2 + halfHigh * u * Math.sin(FOLD)));
    }

    /** How long a slot is on a screen so many pixels high once it has all come out, at its middle. */
    float pixels(int height) {
        return full * height / (2 * tan * AWAY);
    }

    /**
     * Has it near the middle of the screen, and all of it on there, wherever on the screen they stand themselves, a little smaller if it must be. Where it hangs well as it is, it stays.
     *
     * @param b   how far it goes: left, up, right and down of its middle, in slots
     * @param out as for {@link #place}: how far it has come out doesn't change where it goes
     */
    void keep(Camera camera, double[] b, float out) {
        float half = AWAY * tan;
        double wide = (double) camera.viewportWidth / camera.viewportHeight - EDGE;
        double fromX = middle.dot(across) / half;
        double fromY = middle.dot(over) / half;
        // From far off the screen it would be seen too much askew to tell how far it has to go.
        middle.set(ahead).scl(AWAY).mulAdd(across, (float) Math.clamp(fromX, -1, 1) * half).mulAdd(over, (float) Math.clamp(fromY, -1, 1) * half);
        cell = full;
        Vector3 p = new Vector3();
        for (int again = 0; again < 6; again++) { // what is moved is seen a little differently from there
            double left = 1e9;
            double right = -1e9;
            double low = 1e9;
            double high = -1e9;
            for (int k = 0; k < 4; k++) {
                on(p, b[k % 2 * 2], b[k / 2 * 2 + 1]);
                float far = tan * p.dot(ahead);
                left = Math.min(left, p.dot(across) / far);
                right = Math.max(right, p.dot(across) / far);
                low = Math.min(low, p.dot(over) / far);
                high = Math.max(high, p.dot(over) / far);
            }
            double fits = Math.min((2 - EDGE - UNDER) / (high - low), 2 * wide / (right - left));
            if (fits < 1) { // leaning over as they look far up or down, one end of it is nearer and bigger
                cell = full *= (float) fits;
                continue;
            }
            double at = (low + high) / 2;
            double y = Math.clamp(at, -STRAYS, STRAYS) - at;
            y = Math.max(y, -1 + UNDER - low);
            y = Math.min(y, 1 - EDGE - high);
            double least = -wide - left;
            double most = wide - right;
            double x = least <= most ? Math.clamp(0, least, most) : (least + most) / 2;
            middle.mulAdd(across, (float) x * half).mulAdd(over, (float) y * half);
        }
        cell = full * out;
        double[] body = point(fromX, -fromY);
        bodyU = body[0];
        bodyV = body[1];
    }

    /** Which way is right at so many slots from the middle. */
    float[] right(double u) {
        return right[u < 0 ? 0 : 1];
    }

    /** Where a point of it is from the camera. */
    Vector3 on(Vector3 to, double u, double v) {
        float[] r = right(u);
        float a = (float) u * cell;
        float b = (float) -v * cell;
        return to.set(middle).add(r[0] * a + up[0] * b, r[1] * a + up[1] * b, r[2] * a + up[2] * b);
    }

    /** Where in the look of a point of it something is that stands so many slots out from it: how much nearer than the point. */
    float nearer(Vector3 point, double u, float out) {
        return 1 - out * cell / Math.max(1e-4f, Math.abs(depth(point, right(u))));
    }

    /** How far something is along what stands square on a wing. */
    private float depth(Vector3 p, float[] r) {
        return p.x * (r[1] * up[2] - r[2] * up[1]) + p.y * (r[2] * up[0] - r[0] * up[2]) + p.z * (r[0] * up[1] - r[1] * up[0]);
    }

    /** What the mouse is on: so many half heights of the screen to the right of its middle and down from it. */
    double[] point(double x, double y) {
        double[] on = onto(x, y, right[1]);
        return on[0] >= 0 ? on : onto(x, y, right[0]);
    }

    private double[] onto(double x, double y, float[] r) {
        Vector3 look = new Vector3(ahead).mulAdd(across, (float) x * tan).mulAdd(over, (float) -y * tan);
        float t = depth(middle, r) / depth(look, r);
        if (!(t > 0) || cell <= 0) {
            return new double[]{Math.signum(x) * 1000, 0}; // it goes past
        }
        look.scl(t).sub(middle);
        return new double[]{(look.x * r[0] + look.y * r[1] + look.z * r[2]) / cell, -(look.x * up[0] + look.y * up[1] + look.z * up[2]) / cell};
    }

    /** Where a point of it is on a screen of a size, from its lower left corner. */
    Vector3 screen(Vector3 to, double u, double v, int width, int height) {
        on(to, u, v);
        float half = height / 2f / (tan * to.dot(ahead));
        return to.set(width / 2f + to.dot(across) * half, height / 2f + to.dot(over) * half, 0);
    }

    /** Turns slots right and down of the middle of a wing, and out from it, into places. */
    void onto(Matrix4 m, int side) {
        float[] r = right[side];
        m.idt();
        m.val[Matrix4.M00] = r[0] * cell;
        m.val[Matrix4.M10] = r[1] * cell;
        m.val[Matrix4.M20] = r[2] * cell;
        m.val[Matrix4.M01] = -up[0] * cell;
        m.val[Matrix4.M11] = -up[1] * cell;
        m.val[Matrix4.M21] = -up[2] * cell;
        m.val[Matrix4.M02] = (r[1] * up[2] - r[2] * up[1]) * cell;
        m.val[Matrix4.M12] = (r[2] * up[0] - r[0] * up[2]) * cell;
        m.val[Matrix4.M22] = (r[0] * up[1] - r[1] * up[0]) * cell;
        m.val[Matrix4.M03] = middle.x;
        m.val[Matrix4.M13] = middle.y;
        m.val[Matrix4.M23] = middle.z;
    }
}
