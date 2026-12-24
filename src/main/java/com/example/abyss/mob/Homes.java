package com.example.abyss.mob;

import com.example.abyss.mob.Home.Kind;
import com.example.abyss.world.gen.island.IslandShape;
import java.util.ArrayList;
import java.util.List;

/**
 * Which creatures belong where on the ledges of The Edge and the terraces of the Forest Depths. Every level of them is cut into stretches of about
 * {@value #STRETCH} blocks; what lives in one is drawn from the seed: something that is about by day, perhaps something for the night, and glims in the caves.
 */
final class Homes {

    private static final double STRETCH = 84;
    /** The first level of the Forest Depths; above it is The Edge. */
    static final int FOREST = 10;

    private final long seed;
    private final IslandShape shape;

    Homes(long seed) {
        this.seed = seed;
        shape = new IslandShape(seed);
    }

    private static double dice(long key, int about) {
        return new Home(key, Kind.GOATS, 0, 0, 0, 0, key).dice(about);
    }

    /** All homes near a place, further off and further up or down than whoever asks will look. */
    List<Home> near(double x, double y, double z, double within, double high) {
        List<Home> out = new ArrayList<>();
        for (int k = 0; k < IslandShape.ledges(); k++) {
            if (Math.abs(IslandShape.ledgeHeight(k) - y) > high + 30) {
                continue;
            }
            level(k, x, y, z, within, high, out);
        }
        return out;
    }

    private void level(int k, double x, double y, double z, double within, double high, List<Home> out) {
        double r = Math.hypot(x, z);
        if (r < 1) {
            return;
        }
        double angle = Math.atan2(z, x);
        float pit = shape.pitRadius((float) (x / r), (float) (z / r));
        double wall = IslandShape.wallRadius(IslandShape.ledgeHeight(k), pit);
        if (r < wall - within - 120 || r > wall + within + 60) {
            return;
        }
        int cells = Math.max(8, (int) Math.round(2 * Math.PI * wall / STRETCH));
        double each = 2 * Math.PI / cells;
        int span = (int) Math.ceil((within + STRETCH) / Math.max(40, Math.min(r, wall)) / each);
        int mid = (int) Math.floor((angle + Math.PI) / each);
        float[] ledge = new float[2];
        for (int d = -Math.min(span, cells / 2); d <= Math.min(span, cells / 2 - 1); d++) {
            int cell = Math.floorMod(mid + d, cells);
            long key = mix(k, cell);
            double[] rolls = rolls(k, key);
            for (int i = 0; i < Kind.values().length; i++) {
                if (rolls[i] <= 0) {
                    continue;
                }
                Kind kind = Kind.values()[i];
                double a = -Math.PI + (cell + 0.12 + 0.76 * dice(key, 200 + i)) * each;
                float dx = (float) Math.cos(a);
                float dz = (float) Math.sin(a);
                float p = shape.pitRadius(dx, dz);
                shape.ledge(k, (float) a, dx, dz, p, ledge);
                if (ledge[0] < needs(kind)) {
                    continue;
                }
                double out0 = kind == Kind.TERNS ? 0.72 : kind == Kind.MOTHS || kind == Kind.STUMP ? 0.4 : 0.3 + 0.35 * dice(key, 300 + i);
                double rr = IslandShape.wallRadius((int) ledge[1], p) - ledge[0] * out0;
                add(out, new Home(key * 16 + i, kind, dx * rr, ledge[1] + 1, dz * rr, a + Math.PI / 2, key * 31 + i * 7919L), x, y, z, within, high);
            }
        }
        // Glims have the caves at the back of the ledges.
        float[][] caves = shape.grottosAt(k);
        for (int j = 0; j < caves.length; j++) {
            float[] c = caves[j];
            long key = mix(k, 100_000 + j);
            if (dice(key, 1) > (k < FOREST ? 0.45 : 0.75)) {
                continue;
            }
            float dx = (float) Math.cos(c[0]);
            float dz = (float) Math.sin(c[0]);
            float p = shape.pitRadius(dx, dz);
            shape.ledge(k, c[0], dx, dz, p, ledge);
            double rr = IslandShape.wallRadius((int) ledge[1], p) + c[3] * 0.4;
            add(out, new Home(key * 16 + Kind.GLIMS.ordinal(), Kind.GLIMS, dx * rr, ledge[1] + 1, dz * rr, c[0] + Math.PI / 2, key), x, y, z, within, high);
        }
    }

    private static void add(List<Home> out, Home h, double x, double y, double z, double within, double high) {
        if (Math.hypot(h.x() - x, h.z() - z) < within && Math.abs(h.y() - y) < high) {
            out.add(h);
        }
    }

    private long mix(int k, int cell) {
        long h = seed * 0x9E3779B97F4A7C15L + k * 0xC2B2AE3D27D4EB4FL + cell * 0x165667B19E3779F9L;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        return (h ^ h >>> 31) >>> 12; // room for the kind and the slot
    }

    /** How far a ledge has to reach out for one of them to live there. */
    private static double needs(Kind kind) {
        return switch (kind) {
            case OXEN -> 15;
            case TERNS -> 7;
            case CAT, STUMP, MOTHS, FOLLOWER -> 10;
            default -> 8;
        };
    }

    /** Which kinds live in a stretch: above 0 for each that does. */
    private static double[] rolls(int k, long key) {
        double[] out = new double[Kind.values().length];
        double day = dice(key, 11);
        double night = dice(key, 12);
        double also = dice(key, 13);
        if (k == 0) {
            // The way in: nothing that could frighten anybody on their first morning.
            set(out, Kind.GOATS, day < 0.45);
            set(out, Kind.PACKWEARER, night > 0.93);
            return out;
        }
        if (k < FOREST) {
            set(out, Kind.GOATS, day < 0.4);
            set(out, Kind.TERNS, k > 1 && day > 0.76);
            set(out, Kind.SNUFFER, k > 1 && night < 0.24);
            set(out, Kind.PACKWEARER, night > 0.86);
            return out;
        }
        set(out, Kind.OXEN, day < 0.26);
        set(out, Kind.CAT, day > 0.7);
        set(out, Kind.GOATS, day > 0.6 && day < 0.68);
        set(out, Kind.STUMP, night < 0.34);
        set(out, Kind.FOLLOWER, night > 0.9);
        set(out, Kind.SNUFFER, night > 0.62 && night < 0.7);
        set(out, Kind.PACKWEARER, night > 0.7 && night < 0.78);
        set(out, Kind.MOTHS, also < 0.42);
        return out;
    }

    private static void set(double[] out, Kind kind, boolean lives) {
        out[kind.ordinal()] = lives ? 1 : 0;
    }
}
