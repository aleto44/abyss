package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import java.util.List;

/** Where in a layer something could stand, for whoever isn't a building: the same spots shelters and ruins are chosen from ({@link Lies}). */
public final class Grounds {

    private Grounds() {
    }

    /**
     * One such spot.
     *
     * @param sort   what it is: the name of one of {@link Spot.Lie}
     * @param facing which way is open, in radians
     * @param room   how far from its middle there is ground, about
     * @param hash   its own number, from the seed
     * @param of     what it is on, if there is anything to know of that: an island, a limb, a shelf
     */
    public record Ground(String sort, double x, double y, double z, double facing, double room, long hash, Object of) {
    }

    /** All of a layer's, always the same for a seed. Takes a moment: not for the main thread. */
    public static List<Ground> of(long seed, Layer layer) {
        return Lies.of(seed, layer, new ProceduralGenerator(seed)).stream().map(s -> new Ground(s.lie().name(), s.x(), s.y(), s.z(), s.facing(), s.room(), s.hash(), s.of())).toList();
    }
}
