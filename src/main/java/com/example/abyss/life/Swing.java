package com.example.abyss.life;

import static com.example.abyss.life.Pose.ease;
import static com.example.abyss.life.Pose.ramp;

/**
 * A blow with a blade, from the moment it is drawn back until the arm hangs again. What it looks like in either view and when it meets something come from
 * the same numbers, so the blade does what it is seen to do. It goes round in an arc through the middle, whichever way it was meant to go, or straight ahead.
 * It runs in ticks; {@link #pose} says how it is between two of them.
 */
public final class Swing {

    enum Phase {REST, DRAW, HOLD, TURN, CUT, AFTER}

    /** How far round it is drawn back and carried through, in radians from straight ahead. */
    private static final float BACK = -1.75f;
    private static final float FAR_BACK = -2.1f;
    private static final float THROUGH = 1.4f;

    /** What {@link #pose} gives, all for a body that looks along z: where the hand is, x to the left. */
    static final int HAND = 0;
    /** Which way the blade points, and its back. */
    static final int BLADE = 3;
    static final int SPINE = 6;
    static final int TWIST = 9, BEND = 10, LEAN = 11, HIPS = 12, AHEAD = 13, DROP = 14, STEP = 15;
    /** The other hand, which keeps the balance. */
    static final int OTHER = 16;
    /** How much of all this there is, from 0 for how they held themselves before to 1. */
    static final int SHARE = 19;
    static final int SIZE = 20;

    private Phase phase = Phase.REST;
    private float since;
    private float dx;
    private float dy;
    private boolean stab;
    private boolean heavy;
    private boolean aimed;
    private boolean missed;
    private boolean bounced;
    private float phi;
    private float wasPhi;
    /** Where a blade that was stopped began to go back. */
    private float turned;
    /** Seconds it is held up by what it is in. */
    private float stops;
    private float share;
    private double t;

    private final float[] now = new float[SIZE];
    private final float[] was = new float[SIZE];
    private final float[] want = new float[SIZE];
    private final float[] off = new float[SIZE];
    private boolean jumps;

    // ------------------------------------------------------------------ what is done with it

    /** Whether another blow can begin: the last one is through, or far enough on its way back. */
    public boolean ready() { // a miss carries them a step too far
        return phase == Phase.REST || phase == Phase.AFTER && since > (bounced ? 0.3f : heavy ? missed ? 0.4f : 0.24f : missed ? 0.18f : 0.11f);
    }

    /** Whether there is anything of it to be seen. */
    public boolean on() {
        return phase != Phase.REST;
    }

    /** Whether it is still to land. */
    public boolean coming() {
        return phase == Phase.DRAW || phase == Phase.HOLD || phase == Phase.TURN || phase == Phase.CUT;
    }

    public boolean holds() {
        return phase == Phase.HOLD;
    }

    /** Whether the blade is on its way through, now or since the last tick. */
    public boolean cuts() {
        return phase == Phase.CUT;
    }

    /** Whether it is settled which way it goes. */
    public boolean aimed() {
        return aimed;
    }

    public boolean stabs() {
        return stab;
    }

    public boolean heavy() {
        return heavy;
    }

    /** How far round it was at the last tick, and is now: below 0 before the middle. */
    public float from() {
        return wasPhi;
    }

    public float to() {
        return phi;
    }

    /** To the left and up: which way the blade goes. */
    public float left() {
        return dx;
    }

    public float up() {
        return dy;
    }

    /** It is drawn back; which way it will go isn't known yet. */
    public void draw() {
        begin(Phase.DRAW);
        heavy = false;
        aimed = false;
        missed = true;
        bounced = false;
        stab = false;
        dx = 0.45f;
        dy = -0.89f;
        phi = wasPhi = -0.9f;
    }

    /** It will go to the left and up so far; or straight ahead for null. */
    public void aim(float[] way) {
        if (aimed) {
            return;
        }
        aimed = true;
        jumps = true;
        stab = way == null;
        dx = way == null ? 0 : way[0];
        dy = way == null ? 0 : way[1];
    }

    /** It is drawn back further, and stays there until {@link #let}. */
    public void hold() {
        if (phase == Phase.DRAW) {
            begin(Phase.HOLD);
            heavy = true;
            aimed = false;
            stab = false;
            dx = 0.45f;
            dy = -0.89f;
        }
    }

    /** Lets a blow go that was held, that way. */
    public void let(float[] way) {
        if (phase == Phase.HOLD) {
            aim(way);
            begin(Phase.TURN);
        }
    }

    /** A whole quick or heavy blow at once, for whoever has no mouse. */
    void strike(float[] way, boolean heavily) {
        draw();
        aim(way);
        heavy = heavily;
    }

    /** It went through something, which takes some of its way. */
    public void met(float hard) {
        missed = false;
        stops = Math.max(stops, 0.035f + 0.075f * hard);
    }

    /** It was stopped by something it doesn't go through, and jumps back. */
    public void bounces() {
        missed = false;
        bounced = true;
        turned = phi;
        begin(Phase.AFTER);
    }

    public void drop() {
        phase = Phase.REST;
        share = 0;
        now[SHARE] = was[SHARE] = 0;
    }

    private void begin(Phase p) {
        phase = p;
        since = 0;
        jumps = true;
    }

    // ------------------------------------------------------------------ time

    /** @param dt seconds; fewer than went by for whoever is hurt */
    public void tick(float dt) {
        System.arraycopy(now, 0, was, 0, SIZE);
        t += dt;
        wasPhi = phi;
        if (phase == Phase.REST) {
            return;
        }
        if (stops > 0) {
            stops -= dt;
            return; // in it
        }
        since += dt;
        switch (phase) {
            case DRAW -> {
                float k = since / (heavy ? 0.42f : 0.17f);
                phi = -0.9f + ((heavy ? FAR_BACK : BACK) + 0.9f) * ramp(k, 0, 1);
                if (k >= 1 && aimed) {
                    begin(Phase.CUT);
                }
            }
            case HOLD -> phi = BACK + (FAR_BACK - BACK) * ease(since * 3) + 0.02f * (float) Math.sin(t * 31) * Math.min(1, since * 0.6f);
            case TURN -> {
                phi = FAR_BACK;
                if (since >= 0.11f) {
                    begin(Phase.CUT);
                    wasPhi = phi;
                }
            }
            case CUT -> {
                float k = Math.min(1, since / (heavy ? 0.19f : 0.155f));
                float from = heavy ? FAR_BACK : BACK;
                phi = from + (THROUGH - from) * (float) Math.pow(k, 1.55);
                if (k >= 1) {
                    begin(Phase.AFTER);
                    jumps = false;
                }
            }
            default -> {
                float lasts = lasts();
                phi = bounced ? turned + (-1.1f - turned) * ease(since / 0.16f) : THROUGH + (missed ? 0.42f : 0.16f) * ease(since / 0.18f);
                if (since >= lasts) {
                    phase = Phase.REST;
                }
            }
        }
        share = phase == Phase.AFTER ? 1 - ramp(since / lasts(), 0.32f, 1) : phase == Phase.REST ? 0 : Math.min(1, share + dt / 0.1f);
        path(want);
        float quick = phase == Phase.CUT ? 34 : 21;
        float e = (float) Math.exp(-quick * dt);
        for (int i = 0; i < SHARE; i++) {
            // Where it goes on from another place than it was, what is between them dies away.
            off[i] = was[SHARE] <= 0 ? 0 : jumps ? now[i] - want[i] : off[i] * e;
            now[i] = want[i] + off[i];
        }
        jumps = false;
        now[SHARE] = share;
    }

    private float lasts() {
        return heavy ? missed ? 0.72f : 0.52f : missed ? 0.4f : 0.32f;
    }

    /** How it is between the last tick and this one. */
    void pose(float alpha, float[] out) {
        for (int i = 0; i < SIZE; i++) {
            out[i] = was[SHARE] <= 0 && i != SHARE ? now[i] : was[i] + (now[i] - was[i]) * alpha;
        }
        square(out);
    }

    /** Makes the blade and its back of length one, and square to each other. */
    private static void square(float[] p) {
        float n = length(p, BLADE);
        for (int k = 0; k < 3; k++) {
            p[BLADE + k] /= n;
        }
        float dot = p[BLADE] * p[SPINE] + p[BLADE + 1] * p[SPINE + 1] + p[BLADE + 2] * p[SPINE + 2];
        for (int k = 0; k < 3; k++) {
            p[SPINE + k] -= dot * p[BLADE + k];
        }
        n = length(p, SPINE);
        for (int k = 0; k < 3; k++) {
            p[SPINE + k] /= n;
        }
    }

    private static float length(float[] p, int at) {
        return Math.max(1e-4f, (float) Math.sqrt(p[at] * p[at] + p[at + 1] * p[at + 1] + p[at + 2] * p[at + 2]));
    }

    // ------------------------------------------------------------------ the way it goes

    private void path(float[] p) {
        if (stab) {
            thrust(p);
            return;
        }
        // The hand goes first, and the blade comes after it.
        float h = 0.7f * phi + 0.14f;
        float sh = Pose.sin(h);
        float ch = Pose.cos(h);
        float s = Pose.sin(phi);
        float c = Pose.cos(phi);
        float wide = Math.abs(dx);
        p[HAND] = -4 + dx * 12.5f * sh;
        p[HAND + 1] = 40 + dy * (dy * sh > 0 ? 17 : 12) * sh;
        // An arm across the chest is held out before it.
        p[HAND + 2] = 2.5f + 10.5f * ch + 5 * ramp(p[HAND], -5, 5);
        // Drawn back to the side it stands up a little, clear of them.
        float lift = 0.55f * wide * Math.max(0, -s);
        p[BLADE] = dx * s;
        p[BLADE + 1] = dy * s + lift;
        p[BLADE + 2] = c;
        p[SPINE] = -dx * c;
        p[SPINE + 1] = -dy * c;
        p[SPINE + 2] = s;
        p[TWIST] = (dx * 0.62f + Math.abs(dy) * 0.3f) * sh;
        p[BEND] = 0.08f - dy * 0.34f * sh;
        p[LEAN] = -dx * 0.12f * sh;
        body(p, sh, ramp(phi, -1.3f, 0.2f));
    }

    private void thrust(float[] p) {
        float q = ramp(phi, -1.5f, 0.1f);
        p[HAND] = -10 + 7 * q;
        p[HAND + 1] = 35 + 6 * q;
        p[HAND + 2] = -5 + 21.5f * q;
        p[BLADE] = 0.12f * (1 - q);
        p[BLADE + 1] = 0.1f * (1 - q);
        p[BLADE + 2] = 1;
        p[SPINE] = 0.5f;
        p[SPINE + 1] = 1;
        p[SPINE + 2] = 0;
        p[TWIST] = -0.55f + 1.05f * q;
        p[BEND] = 0.02f + 0.24f * q;
        p[LEAN] = 0;
        body(p, 2 * q - 1, q);
    }

    /** The rest of them: the hips go before the shoulders, the weight comes onto the left foot, and the other arm goes the other way. */
    private void body(float[] p, float round, float into) {
        float more = heavy ? 1.35f : 1;
        p[TWIST] *= more;
        p[BEND] *= more;
        p[HIPS] = 0.42f * p[TWIST];
        p[AHEAD] = 5.5f * more * into - 1.5f * (1 - into);
        p[DROP] = (1 + 2.2f * into) * more;
        p[STEP] = 7.5f * more * into;
        p[OTHER] = 8 + 2 * into;
        p[OTHER + 1] = 36 - 3 * into;
        p[OTHER + 2] = 6 - 7 * round;
    }
}
