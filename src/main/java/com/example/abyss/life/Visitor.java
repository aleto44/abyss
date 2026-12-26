package com.example.abyss.life;

/** Somebody who isn't of the island and does as they please there: a player, as the town sees them. */
public interface Visitor {

    /** Whose doings the town remembers under this. */
    String id();

    double x();

    double y();

    double z();

    /** Whether they are throwing themselves out of the way: nothing swung or shot at them hits. */
    default boolean untouchable() {
        return false;
    }

    /** How tall they are now, in blocks: less when they crouch. */
    default double height() {
        return 1.8;
    }

    /** Radians, 0 along +x. */
    double yaw();

    /** How strong they look: 0 for anybody, over 100 for what no guard would stand up to. By what has grown into them and what they carry. */
    float might();

    /** Whether it is no person at all, but something that lives below: nobody gives up to that, or pushes it over. */
    default boolean beast() {
        return false;
    }

    /** Whether they can't be seen, or not heard. */
    boolean hidden();

    /** Where something stands that whoever is after them takes for them, or null: their feet. */
    default double[] stead() {
        return null;
    }

    /** Somebody has struck at that, or had it in their hands: now they know. */
    default void unmasked(Person by) {
    }

    boolean quiet();

    /** How light it is where they are, 0 to 1 ({@link Senses#lit}): what they are seen by. */
    default float lit() {
        return 1;
    }

    /** From how far off a light they carry gives them away, in blocks; 0 for none, or a covered one. */
    default float glare() {
        return 0;
    }

    /** How far their steps are heard, in blocks. */
    default float steps() {
        return 6;
    }

    /** Whether there is something in their hands that one had better do as told by. */
    boolean armed();

    /** Where the weapon in their hand is, as {@link Steel} has it, or null: a blow that meets it goes no further. */
    default double[] steel() {
        return null;
    }

    /** Somebody's blow met their weapon there, and not them. */
    default void stopped(double x, double y, double z, boolean heavy, Person by) {
    }

    /** Somebody's weapon that nothing stops goes through theirs, there. Whether that is in two: else it stops the blow after all. */
    default boolean parted(double x, double y, double z, Person by) {
        return false;
    }

    /** Whether they hold up what is in their hand, to stop blows with. */
    default boolean wards() {
        return false;
    }

    /** Somebody pushes them with both hands, that way along the ground: 1 is as hard as anybody. */
    default void shoved(double dx, double dz, float how, Person by) {
    }

    /** A blow of somebody's went for the light they carry, and hit it. */
    default void unlit(Person by) {
    }

    /** Whether a blow of theirs is on its way: whoever sees it coming may hold something up. */
    default boolean strikes() {
        return false;
    }

    /** How far along its way something that comes down on them meets what they hold over their head; below 0 if it doesn't. */
    default double lid(double x, double y, double z, double dx, double dy, double dz, double far) {
        return -1;
    }

    /** Whether whoever looks at them sees one of their own: a guard another guard. */
    default boolean disguised() {
        return false;
    }

    /** Whether they lie on the ground. */
    boolean down();

    /** Somebody hit them, from somewhere. Whether what they wear threw it back. */
    boolean hurt(Hit h);

    /** A guard has a hand on their shoulder. */
    void caught(Person by);
}
