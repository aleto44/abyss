package com.example.abyss.art;

/** Whoever or whatever stands in an artifact's way: the player, a person, a creature, alive or not. */
public interface Being {

    /** Whether they are out to hurt somebody just now. */
    default boolean means(User u) {
        return false;
    }

    /** They are no more, by {@code by}'s doing: nothing is left of them, and what they had with them lies there if {@code leaves}. */
    default void gone(User by, boolean leaves) {
    }

    /** Itself, the same as {@link User#self()} for whoever that is. */
    Object self();

    double x();

    double y();

    double z();

    double tall();

    double wide();

    boolean dead();

    boolean flies();

    /** What it weighs against a person. */
    double weight();

    /** Throws it, in blocks a second for something as heavy as a person, and dazes it for so long. */
    void flings(double vx, double vy, double vz, double dazed);

    /** Pulls it, at that speed, for this one step. */
    void drags(double vx, double vy, double vz);

    /** It is held where it is: within {@code at[3]} of a place; null lets it go. */
    void nails(double[] at);

    /** It sees nothing but light for so long. */
    void blinds(double seconds);

    /** Whether it can hear, and does what it does by what it hears; and whether it goes by its eyes. */
    default boolean hears() {
        return true;
    }

    default double distance(double px, double py, double pz) {
        double dx = Math.max(0, Math.hypot(px - x(), pz - z()) - wide());
        double dy = Math.max(0, Math.max(y() - py, py - y() - tall()));
        return Math.hypot(dx, dy);
    }
}
