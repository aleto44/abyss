package com.example.abyss.play;

/** Something that runs while it is on, and fills up again while it isn't. */
final class Charge {

    final float most;
    private final float fills;
    float left;
    boolean on;

    /** @param fills seconds until it is full again from nothing */
    Charge(float most, float fills) {
        this.most = most;
        this.fills = fills;
        left = most;
    }

    void tick(float dt) {
        if (on) {
            left -= dt;
            if (left <= 0) {
                left = 0;
                on = false;
            }
        } else {
            left = Math.min(most, left + dt * most / fills);
        }
    }

    /** Turns it on or off. It doesn't start on the last drop. */
    boolean set(boolean to) {
        on = to && (on || left > most * 0.15f);
        return on == to;
    }
}
