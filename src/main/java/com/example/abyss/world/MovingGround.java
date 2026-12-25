package com.example.abyss.world;

/**
 * Ground that moves on its own, as a formula of the world's time rather than blocks: Oceania's
 * floating logs. A body stands on it and rides it, and is pushed out of it
 * ({@code entity/Riding}). Because it is a formula, a body can ask where any piece of it was a
 * tick ago as well as now, which is how the body learns the speed of what it stands on.
 * <p>
 * The pieces are whatever the ground hands back in a {@link Contact}, compared with
 * {@code equals}.
 */
public interface MovingGround {

    /** What a body's feet found: which piece, and the height of its top under them. */
    final class Contact {
        public Object piece;
        public double top;
    }

    /**
     * The highest top a box (feet centred at x, z, {@code halfWidth} each way) could stand on at
     * {@code seconds}, among tops between {@code minTop} and {@code maxTop}, into {@code out}.
     * Only spots gentle enough to stand on count. False for none.
     */
    boolean floor(double x, double z, double halfWidth, double minTop, double maxTop, float seconds, Contact out);

    /**
     * The top of one piece under the box at {@code seconds}, or NaN where the box is off it or
     * on a spot too steep to stand on: to follow the ground a body stands on through time.
     */
    double top(Object piece, double x, double z, double halfWidth, float seconds);

    /**
     * How far the spot (x, z) of a piece, as it was at {@code from}, has gone by {@code to}, into out[0] (x) and out[1] (z): 0 for ground
     * that only rises and falls.
     */
    default void carried(Object piece, double x, double z, float from, float to, double[] out) {
        out[0] = 0;
        out[1] = 0;
    }

    /** A number by which a piece is found again, also in another sitting; 0 for one that isn't. */
    default long name(Object piece) {
        return 0;
    }

    /** The piece of that name, last seen near (x, z), or null while there is none. */
    default Object named(long name, double x, double z) {
        return null;
    }

    /** Where on a piece the spot (x, z) of the world is, in the piece's own directions, into out[0] and out[1], and which way the piece is turned, in radians, into out[2]. */
    default boolean spot(Object piece, double x, double z, float seconds, double[] out) {
        return false;
    }

    /** Where such a spot of a piece is in the world, on top of it: x, y, z and how the piece is turned, into out; false where nothing lies on it any more. */
    default boolean place(Object piece, double a, double b, double halfWidth, float seconds, double[] out) {
        return false;
    }

    /**
     * The move that takes a box (feet at y, {@code height} tall) out of every piece it overlaps,
     * but the one it stands on ({@code standing}, or null), into out[0..2] (x, y, z): out of a
     * side, or down from under a piece the box's middle is under.
     * False where it overlaps nothing.
     */
    boolean pushOut(double x, double y, double z, double halfWidth, double height, Object standing, float seconds,
                    double[] out);
}
