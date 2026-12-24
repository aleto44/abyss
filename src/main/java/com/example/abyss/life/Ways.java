package com.example.abyss.life;

import com.example.abyss.life.Walks.Route;
import com.example.abyss.world.gen.island.TownMap;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Finds long ways through the town for those who are off their day, on a thread of its own: by the streets, through the world as it
 * was built. What has been dug or put in the way since is seen when they get there.
 */
final class Ways {

    /** Chunks kept before all is let go, about 80 MB of them. */
    private static final int MANY = 600;

    private final long seed;
    private final TownMap map;
    private final Map<List<Long>, CompletableFuture<Route>> asked = new HashMap<>();
    private ExecutorService thread;
    private Walks walks;

    Ways(long seed, TownMap map) {
        this.seed = seed;
        this.map = map;
    }

    private static final Route NONE = new Route(new float[]{0, 0}, new float[2], new float[2]);

    /** The way from one place to another; null while it is being looked for. One that isn't there has no length. Main thread only. */
    Route find(double[] from, double[] to, boolean wait) {
        List<Long> key = List.of(Math.round(from[0]), Math.round(from[1]), Math.round(from[2]), Math.round(to[0] / 2), Math.round(to[1] / 2), Math.round(to[2] / 2));
        CompletableFuture<Route> f = asked.get(key);
        if (f == null) {
            if (thread == null) {
                thread = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("ways").daemon().priority(Thread.MIN_PRIORITY).factory());
            }
            if (asked.size() > 200) {
                asked.values().removeIf(CompletableFuture::isDone);
            }
            asked.put(key, f = CompletableFuture.supplyAsync(() -> search(from, to), thread));
        }
        if (!wait && !f.isDone()) {
            return null;
        }
        asked.remove(key);
        return f.join();
    }

    void close() {
        if (thread != null) {
            thread.shutdownNow();
        }
    }

    private Route search(double[] from, double[] to) {
        if (walks == null || walks.blocks.chunks() > MANY) {
            walks = new Walks(new Walks.Blocks(seed)).round(map);
            for (var streets : List.of(map.townStreets, map.portStreets)) {
                streets.forEach(s -> walks.street(TownMap.along(s, 3)));
            }
            map.liftPaths.forEach(walks::street);
            walks.street(map.portRoad);
        }
        Route r = walks.find(from, to);
        return r == null ? NONE : r;
    }
}
