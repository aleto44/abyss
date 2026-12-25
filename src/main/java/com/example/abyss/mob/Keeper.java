package com.example.abyss.mob;

import com.example.abyss.item.Item;
import com.example.abyss.item.Loose;
import com.example.abyss.sound.Sound;
import java.util.List;
import java.util.function.Supplier;

/** What creatures can find out about the world besides its blocks, and what they can leave in it. */
public interface Keeper {

    /** A light that burns by itself: where, how far it lights, and how to have it; null if it is fixed there. */
    record Bait(double x, double y, double z, float far, Supplier<Item> take) {
    }

    /** How light it is somewhere, 0 to 1. */
    float lit(double x, double y, double z);

    /** Whether people live or lived there, or somebody has built there: nothing makes its home in it. */
    boolean kept(double x, double y, double z);

    /** Whether people keep watch there: nothing sets a foot in it. */
    boolean safe(double x, double y, double z);

    /** Whether a rope hangs there that somebody could climb. */
    boolean roped(double x, double y, double z);

    void sound(Sound s, double x, double y, double z, float loud, float pitch);

    Loose drop(Item item, double x, double y, double z, float vx, float vy, float vz);

    List<Loose> lying();

    boolean take(Loose l);

    /** The clock all wind and water go by, in seconds ({@code world/air/Air}). */
    default float seconds() {
        return 0;
    }

    /** What blows at a place, in blocks a second, into the first three; and what an eruption drives through there. */
    default void wind(double x, double y, double z, float[] out) {
        out[0] = out[1] = out[2] = 0;
    }

    /** Something digs a block away; false if it can't be dug, or somebody has a claim to it. */
    default boolean dig(int x, int y, int z) {
        return false;
    }

    /** Something spins there, or takes that away: a block of so many small cubes, or none at all. False where people are. */
    default boolean weave(int x, int y, int z, byte[] cubes) {
        return false;
    }

    /** The lights that lie or stand about near a place. */
    List<Bait> burning(double x, double y, double z, double within);
}
