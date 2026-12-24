package com.example.abyss.play;

/**
 * Tells from how the look moves round a click which way a blow is meant to go ({@code docs/game/fighting.md}, "Swinging with the mouse"). Only its direction
 * counts, never how far or how fast. Following somebody with the look isn't a flick: what they did just before is taken off.
 */
final class Flick {

    /** So long before the click it may begin, in seconds. */
    static final double BEFORE = 0.1;
    /** What went on for so long before that is only their looking about. */
    private static final double STEADY = 0.35;
    /** From so many degrees on it is one. */
    static final float LEAST = 1.1f;
    private static final int KEPT = 512;

    private final double[] at = new double[KEPT];
    private final float[] yaws = new float[KEPT];
    private final float[] pitches = new float[KEPT];
    private int next;
    private int count;

    /** They look there now, in degrees: yaw grows to the right, pitch up. */
    void looks(double now, float yaw, float pitch) {
        at[next] = now;
        yaws[next] = yaw;
        pitches[next] = pitch;
        next = (next + 1) % KEPT;
        count = Math.min(KEPT, count + 1);
    }

    /**
     * Which way the blade goes: to the left and up, of length one; or null for nowhere, which is a stab.
     *
     * @param click when it was; {@code now} may be a little later, for a flick that goes on
     */
    float[] way(double click, double now) {
        double from = click - BEFORE;
        float[] end = when(now);
        float[] begin = when(from);
        float[] before = when(from - STEADY);
        // A look that follows somebody goes on at the same pace; one that has only just begun to move doesn't.
        float share = (float) ((now - from) / STEADY);
        float x = end[0] - begin[0] - (begin[0] - before[0]) * share;
        float y = end[1] - begin[1] - (begin[1] - before[1]) * share;
        float far = (float) Math.hypot(x, y);
        return far < LEAST ? null : new float[]{-x / far, y / far};
    }

    /** How fast the look was going before that, in degrees a second: to the right, and up. */
    float[] pace(double click) {
        float[] a = when(click - BEFORE);
        float[] b = when(click - BEFORE - STEADY);
        return new float[]{(a[0] - b[0]) / (float) STEADY, (a[1] - b[1]) / (float) STEADY};
    }

    /** Where they looked then. */
    private float[] when(double time) {
        if (count == 0) {
            return new float[2];
        }
        int later = Math.floorMod(next - 1, KEPT);
        if (time >= at[later]) {
            return new float[]{yaws[later], pitches[later]};
        }
        for (int k = 1; k < count; k++) {
            int i = Math.floorMod(next - 1 - k, KEPT);
            if (at[i] <= time) {
                float s = (float) ((time - at[i]) / Math.max(1e-6, at[later] - at[i]));
                return new float[]{yaws[i] + (yaws[later] - yaws[i]) * s, pitches[i] + (pitches[later] - pitches[i]) * s};
            }
            later = i;
        }
        return new float[]{yaws[later], pitches[later]};
    }
}
