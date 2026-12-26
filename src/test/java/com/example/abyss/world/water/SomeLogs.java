package com.example.abyss.world.water;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Logs to stand on in tests. */
public final class SomeLogs {

    private SomeLogs() {
    }

    /** A trunk one can walk along for a stretch about its middle, and that floats over deep water far from the whirlpool. */
    public static Rafts.Log trunk(Rafts rafts) {
        List<Rafts.Log> logs = new ArrayList<>();
        rafts.floatingNear(0f, -3000f, 1900f, logs);
        return logs.stream().filter(l -> l.looks().kind == Drift.Kind.TRUNK && l.looks().clear(-13, 13)).min(Comparator.comparingDouble(l -> Math.hypot(l.x(), l.z() + 3000))).orElseThrow();
    }
}
