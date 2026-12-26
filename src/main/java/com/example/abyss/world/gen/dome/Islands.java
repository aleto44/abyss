package com.example.abyss.world.gen.dome;

import com.example.abyss.world.gen.PerSeed;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.example.abyss.world.gen.GridGenerator.mix;
import static com.example.abyss.world.gen.GridGenerator.unit;

/**
 * The few islands in Oceania's sea: giants that fell out of the forest above crown first, rammed into the bed, and stand there on their heads yet, held by what came down after
 * them and by the salt that has grown over all of it. What comes out of the water when the tide is low is the underside of one: its roots, with the soil and the stones still
 * between them that they once held on to. Each is as high as it happens to be, so that one is dry for longer than another; at high tide there is none.
 * <p>
 * Where they stand is a formula of the seed. The logs on the sea ({@link com.example.abyss.world.water.Rafts}) and the Old One keep clear of them.
 */
public final class Islands {

    /** How many there are on that sea at most, and how far apart at least. */
    private static final int MANY = 15;
    private static final float APART = 1250f;
    private static final float INNER = 1000f;
    private static final float OUTER = 4650f;
    /** The height of their ground against the sea's level: from dry for most of two minutes in five to dry for not one. */
    static final float HIGHEST = -2.4f;
    static final float LOWEST = -5.4f;

    /**
     * One of them.
     *
     * @param top    how high its ground is
     * @param radius how far its ground reaches from (x, z), about
     * @param leanX  how far its foot on the sea's bed is from there
     * @param holds  whether something hangs in its roots that somebody has lost
     */
    public record Island(float x, float z, float top, float radius, float leanX, float leanZ, int hash, boolean holds) {
    }

    private static final Map<Long, List<Island>> BY_SEED = PerSeed.map();

    private Islands() {
    }

    /** All of them, for the seed the rafts are placed with ({@link DomeGenerator#raftSeed}). */
    public static List<Island> of(int seed) {
        return BY_SEED.computeIfAbsent((long) seed, s -> List.copyOf(place(seed)));
    }

    private static List<Island> place(int seed) {
        List<Island> all = new ArrayList<>();
        for (int i = 0; i < 400 && all.size() < MANY; i++) {
            int h = mix(seed, i, 0x15A);
            int h2 = mix(h, 3);
            float r = (float) Math.sqrt(INNER * INNER + (OUTER * OUTER - INNER * INNER) * unit(h, 0));
            double a = 2 * Math.PI * (unit(h, 10) + unit(h, 20) / 1024.0);
            float x = (float) Math.cos(a) * r;
            float z = (float) Math.sin(a) * r;
            if (all.stream().anyMatch(o -> Math.hypot(o.x - x, o.z - z) < APART)) {
                continue;
            }
            float top = DomeGenerator.SEA + LOWEST + (HIGHEST - LOWEST) * unit(h2, 0);
            float radius = 21f + 21f * unit(h2, 10) * unit(h2, 20) + 5f * unit(h2, 5);
            double lean = 2 * Math.PI * unit(mix(h2, 7), 0);
            float far = 30f + 70f * unit(mix(h2, 7), 10);
            all.add(new Island(x, z, top, radius, (float) Math.cos(lean) * far, (float) Math.sin(lean) * far, h2, all.size() % 3 == 1));
        }
        return all;
    }

    /** Those that hold something: where it lies, x, y and z, by the world's seed. */
    public static List<float[]> caught(long worldSeed) {
        int seed = DomeGenerator.raftSeed(worldSeed);
        SeaBed bed = new SeaBed(seed);
        return of(seed).stream().filter(Island::holds).map(bed::caught).toList();
    }

    /** How far a place is from the nearest of them, in blocks from its middle. */
    public static float off(int seed, float x, float z) {
        double best = 1e9;
        for (Island i : of(seed)) {
            best = Math.min(best, Math.hypot(i.x - x, i.z - z));
        }
        return (float) best;
    }
}
