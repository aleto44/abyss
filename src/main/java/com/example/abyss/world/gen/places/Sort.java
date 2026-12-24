package com.example.abyss.world.gen.places;

/**
 * A sort of place: what it is called, how much room it may take, and who builds it.
 *
 * @param side how far from its spot it may reach to the sides, in blocks; {@code up} and {@code down} likewise
 * @param seen the furthest voxels it shows in, in blocks: what stands up against the sky or has a great lamp shows from further off
 * @param want the hollow it is built in, where there is no cave already; null for what finds its own cover
 */
record Sort(String label, int side, int up, int down, int seen, Work.Builder builder, Hollow.Want want) {

    Sort(String label, int side, int up, int down, int seen, Work.Builder builder) {
        this(label, side, up, down, seen, builder, null);
    }

    /** Furthest any that may be built a little off its spot may reach from there. */
    static final int REACH = 40;

    /** The same, if it doesn't reach further than something may. */
    Sort within(int most) {
        if (side > most || up > most || down > most) {
            throw new IllegalArgumentException(label + " reaches too far");
        }
        return this;
    }
}
