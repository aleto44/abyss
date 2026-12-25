package com.example.abyss.entity;

import com.example.abyss.world.World;

/**
 * What holding the Breath Anchor does to a body: nothing moves it any more but its own feet and hands. No wind, no current, no blow. Where there is nothing under the
 * feet nothing moves it at all, and it hangs there: pulled out in a fall it stops that on the spot, which is a landing like any other.
 */
final class Anchor {

    /** With this much room under the feet it holds: one who has it out can go down a step without being left in the air. */
    private static final double STEP = 1.2;
    /** Pulled out in the air it holds from here on. */
    private static final double LOW = 0.45;

    private boolean was;
    private boolean hangs;
    /** Whether there was ground under them since they have it out. */
    private boolean stood;
    private float ownX;
    private float ownY;
    private float ownZ;

    /** Before they move: whatever pushed them since the last tick hasn't. */
    void begins(Player p, boolean on) {
        if (on && was) {
            p.vx = ownX;
            p.vy = ownY;
            p.vz = ownZ;
        }
    }

    /**
     * Whether it holds them where they are.
     *
     * @param free whether nothing else does: no ground, no water, no rope and no wall
     */
    boolean holds(World world, Player p, boolean on, boolean free) {
        if (!on || !free) {
            stood = on;
            hangs = false;
            return false;
        }
        if (hangs) {
            return true;
        }
        double room = stood ? STEP : LOW;
        if (stood && p.vy > 0 || Body.overlapsSolid(world, p.x - p.halfWidth, p.y - room, p.z - p.halfWidth, p.x + p.halfWidth, p.y, p.z + p.halfWidth)) {
            return false;
        }
        hangs = true;
        return true;
    }

    /** After they have moved. */
    void ends(Player p, boolean on) {
        was = on;
        if (!on) {
            stood = false;
        }
        ownX = p.vx;
        ownY = p.vy;
        ownZ = p.vz;
    }

    boolean hangs() {
        return hangs;
    }
}
