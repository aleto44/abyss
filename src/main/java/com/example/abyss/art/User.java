package com.example.abyss.art;

/**
 * Whoever uses an artifact: the player, or anybody else who has one in their hand. What an artifact does is written against this and {@link Field}, so that it does
 * the same whoever holds it.
 */
public interface User {

    /** Themselves, as everything else knows them: what a blow of theirs must never land on, and what time doesn't slow. */
    Object self();

    /** Where their feet are. */
    double x();

    double y();

    double z();

    /** How far over their feet their eyes are. */
    double eyes();

    /** Which way they look, in radians: 0 along +x, and up is positive. */
    double yaw();

    double pitch();

    /** Where the hand is that holds it, in the world: a new array. */
    double[] hand();

    /** Where the hand is that has a coil of rope, and the end of what is out: the other one than that which throws it, unless they have only one. */
    default double[] cord() {
        return hand();
    }

    /** Whether they are still there and can still do something: not dead, not knocked out, not far away. */
    boolean there();

    /** They are moved along, by so many blocks a second more than now. */
    void pushed(double vx, double vy, double vz);

    /** They are drawn along at that speed, for this one step: by a line, by the wind. */
    void drawn(double vx, double vy, double vz);

    /** What they weigh against a person: far more while something holds them fast. */
    default double weight() {
        return 1;
    }

    /** Something comes back into their hands. Whether they could take it: else it falls before them. */
    boolean gets(com.example.abyss.item.Item i);

    /** The way they look, of length one. */
    default float[] looks() {
        double yaw = yaw();
        double pitch = pitch();
        return new float[]{(float) (Math.cos(pitch) * Math.cos(yaw)), (float) Math.sin(pitch), (float) (Math.cos(pitch) * Math.sin(yaw))};
    }
}
