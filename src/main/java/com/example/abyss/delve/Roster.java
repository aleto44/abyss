package com.example.abyss.delve;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Places;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Which delvers there are on a seed, layer by layer: the deeper, the fewer, and the further they have come. */
public final class Roster {

    private Roster() {
    }

    /** How many are about in a layer. Past the Throat there are hardly any, and those have what it took to get there. */
    static int many(Layer layer) {
        return switch (layer) {
            case THE_EDGE -> 4;
            case FOREST_DEPTHS -> 6;
            case HANGING_GARDENS -> 5;
            case THE_THROAT -> 3;
            case CLOUD_FLOOR, THE_SPLINTERS, UPSIDE_DOWN_FOREST, OCEANIA -> 2;
            case THE_DRAIN, THE_BOILER -> 1;
            default -> 0;
        };
    }

    /** How far they have come there. */
    static int rank(Layer layer, Random r) {
        return switch (layer) {
            case THE_EDGE -> r.nextInt(2);
            case FOREST_DEPTHS -> 1 + r.nextInt(2);
            case HANGING_GARDENS -> 2;
            case THE_THROAT -> 2 + r.nextInt(2);
            case CLOUD_FLOOR, THE_SPLINTERS -> 3 + r.nextInt(2);
            default -> 4;
        };
    }

    /** Nobody is out for a bag on The Edge, so near the town; below it about two of five are. */
    private static Who.Temper temper(Layer layer, Random r) {
        int d = r.nextInt(20);
        if (layer == Layer.THE_EDGE) {
            return d < 11 ? Who.Temper.FRIEND : d < 16 ? Who.Temper.NEEDY : Who.Temper.WARY;
        }
        return d < 6 ? Who.Temper.FRIEND : d < 10 ? Who.Temper.WARY : d < 12 ? Who.Temper.NEEDY : d < 17 ? Who.Temper.ROBBER : Who.Temper.FALSE;
    }

    /** All of a layer. Takes a moment the first time: call it from a thread of its own. */
    public static List<Who> of(long seed, Layer layer, ProceduralGenerator generator) {
        int many = many(layer);
        List<double[]> spots = many == 0 ? List.of() : Places.of(seed).spots(layer, generator);
        List<Who> out = new ArrayList<>();
        if (spots.isEmpty()) {
            return out;
        }
        Random r = new Random(seed * 0x9E3779B97F4A7C15L + layer.ordinal() * 7919L);
        for (int i = 0; i < many; i++) {
            int rank = rank(layer, r);
            Who.Temper temper = temper(layer, r);
            double[] at = spots.get(r.nextInt(spots.size()));
            out.add(new Who(layer, i, rank, temper, r.nextInt() & 0xFFFFFF, at[0], at[1], at[2]));
        }
        return out;
    }
}
