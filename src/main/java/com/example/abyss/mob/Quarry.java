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
     * @param steps how much, in steps of an injury
     * @param high  whether on the head, the arms or the body, or low
     * @param push  how hard it throws them, in blocks a second, away from where it comes from
     * @param words what is said should it kill them
     * @return how much of it comes back to whoever did it, in the same measure as blows
     */
    float struck(float steps, boolean high, double fromX, double fromZ, float push, String words);

    /** The light they hold in their hand is taken from them: what it is, or null if there is none. */
    com.example.abyss.item.Item snuffed();

    /** So many wings are before their light. */
    void dimmed(int wings);

    /** They have one before them; or see it do what it does. */
    void meets(Creature c, boolean does);

    /** Something is said, as they would say it to themselves. */
    void notes(String words);
}
