package com.example.abyss.life;

/** Somebody who isn't of the island and does as they please there: a player, as the town sees them. */
public interface Visitor {

    /** Whose doings the town remembers under this. */
    String id();

    double x();

    double y();

    double z();

    /** Radians, 0 along +x. */
    double yaw();

    /** How strong they look: 0 for anybody, over 100 for what no guard would stand up to. By what has grown into them and what they carry. */
    float might();

    /** Whether they can't be seen, or not heard. */
    boolean hidden();

    boolean quiet();

    /** Whether there is something in their hands that one had better do as told by. */
    boolean armed();

    /** Whether they lie on the ground. */
    boolean down();

    /** Somebody hit them, from somewhere. */
    void hurt(float much, double fromX, double fromZ, Person by);

    /** A guard has a hand on their shoulder. */
    void caught(Person by);
}
