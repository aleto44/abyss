package com.example.abyss.delve;

import com.example.abyss.world.gen.Layer;

/**
 * A delver there is on a seed, met or not: settled before anybody comes by, so that coming back doesn't make somebody else of them.
 *
 * @param id   what they are kept under
 * @param nr   which of their layer
 * @param rank how far they have come, from 0 to 4 ({@code life/Looks})
 * @param dice their own number: how they look, what they have, how they go about things
 * @param x    where they mostly are, about: somewhere on the way
 */
public record Who(String id, Layer layer, int nr, int rank, Temper temper, int dice, double x, double y, double z) {

    /** What they want of whoever comes by. */
    public enum Temper {
        /** Glad of the company: their lamp is open, they call out, and both their hands are to be seen. */
        FRIEND,
        /** Means no harm and trusts nobody: their lamp is covered as well, but they stand where they are and say so. */
        WARY,
        /** Hurt, and in no state to go on by themselves: they call for whoever has a light. */
        NEEDY,
        /** After what is in somebody's bag: their lamp is covered, they say nothing, and they come nearer when nobody looks. */
        ROBBER,
        /** As glad of company as a friend, until somebody turns their back on them. There are other people's lamps on their hooks. */
        FALSE;

        public boolean hostile() {
            return this == ROBBER || this == FALSE;
        }
    }

    public Who(Layer layer, int nr, int rank, Temper temper, int dice, double x, double y, double z) {
        this("delver " + layer.name().toLowerCase(java.util.Locale.ROOT) + " " + nr, layer, nr, rank, temper, dice, x, y, z);
    }

    /** One of the {@link Careers}, as they are now. */
    public static Who of(Life l, double[] at) {
        return new Who(id(l), l.at(), l.nr, l.rank(), l.seems(), l.dice, at[0], at[1], at[2]);
    }

    public static String id(Life l) {
        return LIFE + l.nr;
    }

    public static final String LIFE = "delver life ";
}
