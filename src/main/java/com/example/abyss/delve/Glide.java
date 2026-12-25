package com.example.abyss.delve;

/**
 * How a body really flies on a membrane, as {@link com.example.abyss.entity.Player} comes to a steady flight: gravity and the way it leans pull at it all the while, so it goes down
 * about as fast as it goes on. For whoever has to know beforehand where a jump from an edge ends.
 */
final class Glide {

    private Glide() {
    }

    /** How fast down, for a dive from -0.5, nose up, to 1. */
    static double down(double membrane, boolean sacs, double dive) {
        return sinks(membrane, sacs) * (1 + 1.6 * dive) + 5.75;
    }

    /** How fast on. */
    static double on(double membrane, double dive) {
        return 4.63 + 0.357 * flies(membrane) * (1 + 0.7 * dive);
    }

    private static double sinks(double membrane, boolean sacs) {
        return 2.6 + (1 - membrane) * 9 - (sacs ? 1 : 0);
    }

    private static double flies(double membrane) {
        return 13.5 * (0.55 + 0.45 * membrane);
    }

    /** How many blocks down for each on, at the flattest. */
    static double flattest(double membrane, boolean sacs) {
        return down(membrane, sacs, -0.5) / on(membrane, -0.5);
    }

    /** With what dive somebody goes down so steeply. */
    static double dive(double membrane, boolean sacs, double slope) {
        double f = 0.357 * flies(membrane);
        double s = sinks(membrane, sacs);
        double over = 1.6 * s - slope * 0.7 * f;
        double d = over < 0.05 ? 1 : (slope * (4.63 + f) - s - 5.75) / over;
        return Math.max(-0.5, Math.min(1, d));
    }
}
