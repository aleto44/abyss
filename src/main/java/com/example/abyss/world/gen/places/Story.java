package com.example.abyss.world.gen.places;

/**
 * What came of a place, from which everything seen there follows: who made it, how it ended, and how much its layer has done to it
 * since. The history behind it is in {@code docs/game/shelters.md}.
 *
 * @param old   how long ago, 0 for last year to 1 for as good as gone: how rotten, how worn, how overgrown
 * @param wreck how much was broken when it ended, 0 to 1
 */
public record Story(Maker maker, Ending ending, double old, double wreck) {

    /** Who built it. */
    public enum Maker {
        /** Delvers of the town there is now. */
        TOWN,
        /** The companies, some centuries ago, who meant to stay. */
        COMPANY,
        /** The first who went down, a thousand years ago and more. */
        FIRST,
        /** The people who lived beside the core and followed it. */
        ELDER
    }

    /** How it ended. */
    public enum Ending {
        /** It hasn't: somebody keeps it up. */
        KEPT,
        /** They went, and meant to come back. */
        LEFT,
        ROBBED,
        FLOODED,
        /** Something came down on it. */
        CRUSHED,
        /** Somebody waited here for whoever didn't come. */
        WAITED
    }

    static final Story KEPT = new Story(Maker.TOWN, Ending.KEPT, 0.1, 0);

    boolean kept() {
        return ending == Ending.KEPT;
    }
}
