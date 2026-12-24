package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;

/**
 * Somewhere in a layer that something could stand, as the layer's own shape says ({@link Lies}): about where, for the exact
 * ground is looked at only when something is built there.
 *
 * @param lie    what sort of spot
 * @param x      the middle, in blocks
 * @param y      about how high the ground is
 * @param facing which way is open: to the shaft, down the valley, out to sea, in radians
 * @param room   how far from the middle there is ground, about
 * @param hash   the spot's own number, which all chance there comes from
 * @param of     what the spot is on, if whoever builds there needs to know: an island, a limb
 */
record Spot(Lie lie, Layer layer, double x, double y, double z, double facing, double room, long hash, Object of) {

    /** Sorts of spots. */
    enum Lie {
        /** At the foot of a wall: at the back of the pit's ledges, and of a spire. */
        WALL,
        /** On a ledge with another over it. */
        TERRACE,
        /** In a cave at the back of a ledge, or in the Throat's wall. */
        CAVE,
        /** Bare rock, upright, with nothing before it. */
        FACE,
        /** On a floating island. */
        ISLE,
        /** On open land, and at the edge of a gorge in it. */
        LAND, GORGE,
        /** On a ledge of a spire. */
        SPIRE,
        /** In a tunnel or a crack. */
        TUNNEL,
        /** On a shelf of fungus in the Hollow. */
        SHELF,
        /** Under a limb with a drop below it, and on top of the Hollow's great dead ones. */
        LIMB, BOUGH,
        /** On one of Oceania's old shorelines: over the sea, at it, or under it. */
        SHORE, BEACH, DROWNED,
        /** On the sea's bed round the hole. */
        BED,
        /** On one of the Drain's winding ledges. */
        WINDING,
        /** On the Boiler's floor: on obsidian, on basalt, among the crystals. */
        OBSIDIAN, BASALT, CRYSTALS
    }

    /** The same spot with something else it is on. */
    Spot on(Object of) {
        return new Spot(lie, layer, x, y, z, facing, room, hash, of);
    }

    /** The same spot, looked at more closely. */
    Spot moved(double x, double y, double z, double facing) {
        return new Spot(lie, layer, x, y, z, facing, room, hash, of);
    }

    Spot as(Lie lie) {
        return new Spot(lie, layer, x, y, z, facing, room, hash, of);
    }
}
