package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Places of a layer for tests that look at many: each is built once and kept for all of them. Building one takes far longer than looking at it, and the game
 * keeps only the last few hundred. A place is some 30 KB, so all that the tests look at is about 50 MB.
 */
public final class BuiltPlaces {

    /** The spots of a layer that are looked at, at most. Whoever wants fewer gets some of these, so that they are the same ones. */
    private static final int MOST = 100;

    private record Spot(long seed, Layer layer, int number) {
    }

    /** Empty where it came to nothing. */
    private static final Map<Spot, Optional<Place>> BUILT = new ConcurrentHashMap<>();

    private BuiltPlaces() {
    }

    /** What stands at so many spots at most, from all over the layer: always the same ones for the same number. Only those are built. */
    public static List<Place> some(long seed, Layer layer, ProceduralGenerator generator, int most) {
        Places places = Places.of(seed);
        int all = places.spots(layer, generator).size();
        int looked = Math.min(MOST, all);
        int n = Math.min(most, looked);
        List<Place> out = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            int number = k * looked / n * all / looked;
            Spot spot = new Spot(seed, layer, number);
            Optional<Place> built = BUILT.get(spot);
            if (built == null) {
                // Not within the map: others would wait for it who want another place. Whoever wants this one waits for it in there.
                built = Optional.ofNullable(places.these(layer, List.of(number), () -> generator).getFirst());
                BUILT.put(spot, built);
            }
            built.ifPresent(out::add);
        }
        return out;
    }
}
