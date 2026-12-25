package com.example.abyss.mob;

import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.voxel.VoxelType;
import com.example.abyss.world.water.OceaniaSea;

/** Something that lives in the sea. Where it was put without one it makes do with the air. */
abstract class Swimmer extends Deep {

    /** There was no water where it was put. */
    boolean dry;

    Swimmer(Pit pit, Home home, int slot, Anatomy body, float unit) {
        super(pit, home, slot, body, unit);
        wings = true;
    }

    /** How high the sea stands over a place just now, with half its waves: what is large doesn't go up and down with each. */
    final double sea(double px, double pz) {
        return dry ? home.y() : OceaniaSea.height((float) px, (float) pz, pit.keeper.seconds(), 0.5f);
    }

    /** Whether there is a sea there at all. */
    final boolean atSea() {
        return home.y() > DomeGenerator.BOTTOM - 40 && home.y() < DomeGenerator.SEA + 30;
    }

    @Override
    boolean lives(double px, double py, double pz) {
        int b = block(px, py, pz);
        return dry || VoxelType.isWater(b) || b == VoxelType.BRINE.id();
    }

    @Override
    float rides() {
        return 0;
    }

    /** Whether somebody is in the water, or on it in something. */
    static boolean swims(Quarry q) {
        return q.way() == Quarry.Way.WATER;
    }

    /** The last loud thing it heard, of what frightens anything that size: a blast, a rockfall. */
    final Pit.Heard blast(double within) {
        Pit.Heard h = pit.heard(this, 1, 260);
        return h != null && far(h.x() - x, h.y() - y, h.z() - z) < within ? h : null;
    }

    /** Sea thrown up where something comes through it. */
    final void splash(double px, double pz, int many, float fast) {
        double py = sea(px, pz);
        pit.bits.burst(px, py + 0.3, pz, FOAM, many, fast, random);
    }

    static final int[] FOAM = {Inks.FOAM, Inks.SEA1, Inks.BROOK, Inks.FOAM};
}
