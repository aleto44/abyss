package com.example.abyss.mob;

/**
 * Where some of a kind belong: worked out from the seed, so it is the same for everybody and needs no saving.
 *
 * @param key   its own number
 * @param along which way the ledge goes on there, radians
 */
record Home(long key, Kind kind, double x, double y, double z, double along, long seed) {

    /** What lives there together. */
    enum Kind {
        GOATS(4), TERNS(12), SNUFFER(1), PACKWEARER(1), OXEN(4), MOTHS(12), CAT(1), STUMP(1), FOLLOWER(1), GLIMS(11);

        /** The most there are of them. */
        final int most;

        Kind(int most) {
            this.most = most;
        }
    }

    /** From 0 to 1, the same for the same home and question. */
    double dice(int about) {
        long h = seed * 0x9E3779B97F4A7C15L + about * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 31) >>> 11) * 0x1.0p-53;
    }

    int many() {
        return switch (kind) {
            case GOATS -> 2 + (int) (dice(1) * 3);
            case TERNS -> 7 + (int) (dice(1) * 6);
            case OXEN -> 2 + (int) (dice(1) * 3);
            case MOTHS -> 7 + (int) (dice(1) * 6);
            case GLIMS -> 6 + (int) (dice(1) * 6);
            default -> 1;
        };
    }
}
