package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;

import java.util.List;
import java.util.concurrent.locks.LockSupport;

/**
 * The shelters and abandoned places round somebody who goes about. They are looked up on a thread of its own, on ground of its own, so that whoever draws
 * what is in them, opens it or stands on it never waits. While there is nothing to look up, the thread finds the places of the layers further down, so that
 * they are known before anybody gets there.
 */
public final class Nearby {

    /** How near the way into a place has to be, in blocks. */
    public static final double WITHIN = 220;
    /** They have to have gone so far before it is looked up again. */
    private static final double STEP = 16;
    /** Going faster than this, in blocks a second, nobody has eyes for what they pass. */
    private static final double FAST = 120;

    private final long seed;
    private final Thread thread;
    private volatile List<Place> found = List.of();
    /** Where they were last looked up from, and where they are to be. */
    private volatile double[] known;
    private volatile double[] wanted;
    private volatile Throwable failed;
    private volatile boolean closed;

    public Nearby(long seed) {
        this.seed = seed;
        thread = Thread.ofPlatform().name("nearby").daemon().priority(Thread.MIN_PRIORITY).unstarted(() -> {
            try {
                work();
            } catch (Throwable e) {
                failed = e;
            }
        });
        thread.start();
    }

    private void work() {
        ProceduralGenerator ground = new ProceduralGenerator(seed);
        Places places = Places.of(seed);
        int ahead = 0;
        while (!closed) {
            double[] at = wanted;
            if (at != known) {
                found = List.copyOf(places.near(ground, at[0], at[1], at[2], WITHIN));
                known = at;
            } else if (ahead < Layer.values().length) {
                places.find(Layer.values()[ahead++], ground);
            } else {
                LockSupport.park(this);
            }
        }
    }

    /** Nobody goes about any more. */
    public void close() {
        closed = true;
        LockSupport.unpark(thread);
    }

    /**
     * They are here now.
     *
     * @param speed how fast they go, in blocks a second
     */
    public void at(double x, double y, double z, double speed) {
        check();
        double[] was = wanted;
        if (was != null && (speed > FAST || Math.hypot(Math.hypot(x - was[0], z - was[2]), y - was[1]) < STEP)) {
            return;
        }
        wanted = new double[]{x, y, z};
        LockSupport.unpark(thread);
    }

    /** What stands near where they last were looked up from: the same list until they are looked up again. */
    public List<Place> all() {
        return found;
    }

    /** Whether all is known round where they are: for pictures. */
    public boolean settled() {
        check();
        return known != null && known == wanted;
    }

    /** Throws what went wrong on the thread that looks, if anything did. */
    private void check() {
        if (failed != null) {
            throw new IllegalStateException("the places round here can't be looked up", failed);
        }
    }

    /** Whether a block is part of a shelter that people keep up, so that nothing grows there. */
    public boolean keeps(int x, int y, int z) {
        return Places.of(seed).keeps(x, y, z);
    }

    /** Whether a place does somebody good who is here: whether there is air in it, whether it stays cool. */
    public Place in(double x, double y, double z) {
        for (Place p : found) {
            for (Place.Refuge r : p.refuges) {
                if (r.has(x, y, z)) {
                    return p;
                }
            }
        }
        return null;
    }

    public boolean has(Place.Good good, double x, double y, double z) {
        for (Place p : found) {
            for (Place.Refuge r : p.refuges) {
                if (r.good() == good && r.has(x, y, z)) {
                    return true;
                }
            }
        }
        return false;
    }
}
