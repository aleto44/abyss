package com.example.abyss.entity;

/** One tick of movement intent, filled from the keyboard. */
public final class PlayerInput {
    /** -1..1, positive is forward. */
    public float forward;
    /** -1..1, positive is right. */
    public float strafe;
    public boolean jump;
    public boolean descend;
    public boolean sprint;
    /** They throw themselves into a roll: for the one tick it begins in. */
    public boolean roll;

    public void clear() {
        forward = 0;
        strafe = 0;
        jump = false;
        descend = false;
        sprint = false;
        roll = false;
    }
}
