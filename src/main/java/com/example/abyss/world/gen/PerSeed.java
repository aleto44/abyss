package com.example.abyss.world.gen;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * What is worked out once for a seed and then shared: the island's water, the town, the great trees. It is some hundred megabytes in all, so whoever goes from one
 * world to another lets that of the last one go.
 */
public final class PerSeed {

    private static final List<Map<Long, ?>> ALL = new CopyOnWriteArrayList<>();

    private PerSeed() {
    }

    /** A place to keep something of each seed. */
    public static <T> Map<Long, T> map() {
        Map<Long, T> m = new ConcurrentHashMap<>();
        ALL.add(m);
        return m;
    }

    /** Lets go of what is kept of all other seeds. Whoever still uses it has it as long as they hold it. */
    public static void keepOnly(long seed) {
        for (Map<Long, ?> m : ALL) {
            m.keySet().removeIf(s -> s != seed);
        }
    }
}
