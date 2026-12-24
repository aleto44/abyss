package com.example.abyss.world.power;

import com.example.abyss.world.voxel.VoxelType;

/** Told of what powers and the rubble they throw would sound like, as it happens. It knows nothing of {@code sound/}, which decides what each is. */
public interface Crash {

    enum What {
        /** Powder goes off. */
        BLAST,
        /** Rock opens along a joint. */
        SPLITS,
        /** It crumbles to dust, for a second or two. */
        CRUMBLES,
        /** A boulder is torn loose, and put down again. */
        TEARS, SET_DOWN,
        /** Growth is hurried on. */
        GROWS,
        /** A piece of rubble comes down on something, or into water. */
        LANDS, PLUNGES,
        /** Chips rattle down. */
        PATTERS
    }

    /**
     * @param type what it is made of
     * @param big  how much of it, 0 to 1: for a blast how wide it is, for rubble how hard it hits, for chips how many there are
     */
    void heard(What what, VoxelType type, double x, double y, double z, float big);
}
