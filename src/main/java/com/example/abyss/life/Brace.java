package com.example.abyss.life;

/**
 * How somebody holds The Last Word who means to use it: feet apart, down on their knees and leaning into it, that arm straight out at what is to be gone and the other hand
 * clamped round its wrist. The more light is in it the harder it is to hold; and once it speaks it drives them back, throws the arm up, and leaves them bent over it.
 */
public final class Brace {

    /** How long it holds them while it speaks, in seconds; until when their arm is thrown up after; and when they stand as before. */
    public static final float SPEAKS = 1.15f;
    static final float FLUNG = SPEAKS + 0.3f;
    public static final float OVER = SPEAKS + 1.9f;

    /** How far they are in it, 0 to 1, and how much light is drawn in, 0 to 1. */
    public float how;
    public float charge;
    /** Seconds since it spoke, or -1; and which way it does, radians: that is where they hold it, wherever they look. */
    public float since = -1;
    public float yaw;
    public float pitch;

    /** Whether their arm is still at what it was let go at. */
    public boolean speaks() {
        return since >= 0 && since < SPEAKS;
    }

    /** How hard it is to hold still, 0 to 1. */
    public float shakes() {
        return speaks() ? 1 - 0.35f * since / SPEAKS : since >= 0 ? 0 : charge >= 1 ? 0.55f : 0.45f * charge * charge;
    }

    /** How far their arm is up, thrown there when it stops, 0 to 1. */
    float flung() {
        return since < SPEAKS ? 0 : since < FLUNG ? Pose.ease((since - SPEAKS) / (FLUNG - SPEAKS)) : 1 - Pose.ease((since - FLUNG) / 0.75f);
    }

    /** How far they hang over it with nothing left in them, 0 to 1. */
    float spent() {
        return since < FLUNG ? 0 : Pose.ease((since - FLUNG) / 0.6f) * (1 - Pose.ease((since - OVER + 0.45f) / 0.45f));
    }

    /** The first blow of it, that has them half over backwards for a moment, 0 to 1. */
    float struck() {
        return since < 0 ? 0 : Math.min(1, since / 0.05f) * (float) Math.exp(-since * 3.2f);
    }

    /** Passes the time. {@code on}: whether they mean to use it. */
    public void tick(float dt, boolean on, float drawn) {
        if (since >= 0 && (since += dt) > OVER) {
            since = -1;
        }
        charge = drawn;
        how = Math.clamp(how + (on || since >= 0 && since < OVER - 0.4f ? dt / 0.3f : -dt / 0.4f), 0, 1);
    }

    public void stops() {
        how = charge = 0;
        since = -1;
    }
}
