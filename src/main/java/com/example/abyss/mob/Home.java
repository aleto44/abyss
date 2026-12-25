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
        GOATS(4), TERNS(12), SNUFFER(1), PACKWEARER(1), OXEN(4), MOTHS(12), CAT(1), STUMP(1), FOLLOWER(1), GLIMS(11),
        // Below the forest ({@link Dens}).
        KNOCKER(1), ISLEHOPPERS(6), TUMBLERS(7), LIMPETS(22), GLIDERS(5), NETSPINNER(1), LISTENER(1), HEELERS(5), TRUNDLERS(3), STILTWALKER(1), FLOATERS(4), SEAMSNAKE(1), FALSESHELF(2),
        BORERS(3), UNDERSWINGERS(6), PODFALL(1), UNDERSHADOW(1), LOGBACK(1), LEAFWHALE(3), EELS(5), OLDONE(1), HOLDFASTS(5), CLIMBERS(7), VENTWORMS(1), GLASSCRABS(3), KETTLEBACK(1),
        // A new kind goes at the end: where the others live, and what they are like, is drawn from their place here.
        KITES(8);

        /** The most there are of them. */
        final int most;

        Kind(int most) {
            this.most = most;
        }

        /** Whether it lives below the forest: where, is with {@link Dens}, and how, with {@link Deep}. */
        boolean deep() {
            return ordinal() > GLIMS.ordinal();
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
            case ISLEHOPPERS -> 3 + (int) (dice(1) * 4);
            case TUMBLERS -> 3 + (int) (dice(1) * 5);
            case LIMPETS -> 9 + (int) (dice(1) * 14);
            case GLIDERS -> 2 + (int) (dice(1) * 4);
            case KITES -> 5 + (int) (dice(1) * 4);
            case HEELERS -> 4 + (int) (dice(1) * 2);
            case TRUNDLERS -> 1 + (int) (dice(1) * 3);
            case FLOATERS -> 1 + (int) (dice(1) * 4);
            case FALSESHELF -> 1 + (int) (dice(1) * 2);
            case BORERS -> 1 + (int) (dice(1) * 3);
            case UNDERSWINGERS -> 3 + (int) (dice(1) * 4);
            case LEAFWHALE -> 1 + (int) (dice(1) * 3);
            case EELS -> 3 + (int) (dice(1) * 3);
            case HOLDFASTS -> 2 + (int) (dice(1) * 4);
            case CLIMBERS -> 3 + (int) (dice(1) * 5);
            case GLASSCRABS -> 1 + (int) (dice(1) * 3);
            default -> 1;
        };
    }
}
