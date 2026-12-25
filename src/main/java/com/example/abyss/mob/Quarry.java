package com.example.abyss.mob;

import com.example.abyss.item.Creature;

/** Somebody who came down, as what lives there knows them: what of them can be seen, heard and followed, and what can be done to them. One for each player. */
public interface Quarry {

    double x();

    /** Where their feet are. */
    double y();

    double z();

    /** How tall they are now, in blocks: less when they crouch. */
    default double height() {
        return 1.8;
    }

    /** Which way their eyes go: radians, 0 along +x, and up. */
    double yaw();

    double pitch();

    /** Blocks a second. */
    double speed();

    /** Whether there is anybody to be met: not dead, not asleep in a closed room, not flying about as a builder does. */
    boolean there();

    /** Whether they stand in mist, or make no sound whatever they do. */
    boolean hidden();

    boolean quiet();

    /** How light it is where they are, 0 to 1, and from how far off an open light they carry gives them away, in blocks. */
    float lit();

    float glare();

    /** Whether they hold something over their head, or something long: what comes down on them meets that. */
    boolean covered();

    enum Way {GROUND, ROPE, AIR, WATER}

    Way way();

    /** Whether their feet leave a trail that can be smelt. */
    boolean leavesTrail();

    /**
     * They are hit.
     *
     * @param a    with what, and how
     * @param how  how much of that is left, 1 for all
     * @param push how hard it throws them, in blocks a second, away from where it comes from
     * @return how much of it comes back to whoever did it, in the same measure as blows
     */
    float struck(Attack a, float how, double fromX, double fromZ, float push);

    /**
     * What they hold in the way of something that comes at them.
     *
     * @param with    what it is
     * @param braced  whether they stand still and hold a point out against it: what comes running runs onto that
     * @param strewn  where what drips and flies about goes
     */
    record Ward(com.example.abyss.item.Kind with, boolean braced, com.example.abyss.life.Strewn strewn) {
    }

    /** Whether what they hold is in the way of an attack that comes from there; or null. */
    default Ward wards(Attack a, double fromX, double fromY, double fromZ) {
        return null;
    }

    /** How far before them, in blocks, the point stands that something big would run onto if it came at them from there; 0 if they hold out none. */
    default double braces(Attack a, double fromX, double fromZ) {
        return 0;
    }

    /**
     * Something has hold of them, or sweeps them along: they go as fast as it does.
     *
     * @param firm how much of what they do themselves it leaves them no choice in: 1 for all
     */
    default void hauled(float vx, float vy, float vz, float firm) {
    }

    /** How far they are wound in silk: 0 for not at all, from 0.8 on they can't move their arms, and at 1 nothing. */
    default float swathed() {
        return 0;
    }

    /** More silk goes round them, by so much. */
    default void swathe(float by) {
    }

    /** How far they lie, bound hand and foot, in the net that has hold of them, 0 to 1; which way their feet are then, in radians, and how high the middle of them is over where they would stand. */
    default float laid() {
        return 0;
    }

    default double along() {
        return yaw();
    }

    double LIES = 0.62;

    /** How hard they twist and pull to get loose of what holds them: 0 for not at all, 1 for all they have. */
    default float struggles() {
        return 0;
    }

    /** Whether they hold something in their hand that burns with an open flame. */
    default boolean flame() {
        return false;
    }

    /** The light they hold in their hand is taken from them: what it is, or null if there is none. */
    com.example.abyss.item.Item snuffed();

    /** So many wings are before their light. */
    void dimmed(int wings);

    /** They have one before them; or see it do what it does. */
    void meets(Creature c, boolean does);

    /** Whether whatever looks at them sees one of its own. */
    default boolean disguised() {
        return false;
    }

    /** Something is said, as they would say it to themselves. */
    void notes(String words);
}
