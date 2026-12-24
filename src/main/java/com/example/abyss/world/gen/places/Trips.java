package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.island.IslandProcessor;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.gen.places.Spot.Lie;

import java.util.ArrayList;
import java.util.List;

/**
 * Ways down through a layer, to see what a delver comes across on them: down the pit's staircases, and below those from one spot to another that is lower or
 * further on, the way somebody goes who can glide, climb and swim. Only {@code ./gradlew places} asks: it counts the places near them, which is what
 * the numbers in {@link Rates} are set by.
 */
public final class Trips {

    /** How near a way something has to be to count as come across, in blocks: along the ground, and up or down. */
    public static final double NEAR = 45;
    public static final double OVER = 30;
    /** Nobody walks further than this through one layer without looking for the way down. */
    public static final double LONGEST = 2500;

    private Trips() {
    }

    /** One way through a layer. */
    public record Trip(List<double[]> way, double length) {

        /** Whether one comes across a place on it. */
        public boolean passes(Place p) {
            for (double[] at : way) {
                if (Math.hypot(at[0] - p.x, at[2] - p.z) < NEAR && Math.abs(at[1] - p.y) < OVER) {
                    return true;
                }
            }
            return false;
        }
    }

    /** Some ways down a layer: always the same for a seed. */
    public static List<Trip> of(long seed, Layer layer, ProceduralGenerator generator) {
        List<Trip> out = new ArrayList<>();
        if (layer == Layer.THE_EDGE || layer == Layer.FOREST_DEPTHS) {
            IslandShape shape = ((IslandProcessor) generator.generatorFor(layer)).shape();
            for (int i = 0; i < IslandShape.stairs(); i++) {
                out.add(trip(stairs(shape, layer, i)));
            }
            return out;
        }
        List<Spot> spots = Lies.of(seed, layer, generator);
        for (int i = 0; i < 8; i++) {
            Dice d = new Dice(Dice.of(seed, 0x7219, layer.ordinal(), i));
            List<double[]> way = chain(spots, layer, i % 2 == 0, d);
            if (way.size() > 1) {
                out.add(trip(way));
            }
        }
        return out;
    }

    /** With points on it every few blocks. */
    private static Trip trip(List<double[]> corners) {
        List<double[]> way = new ArrayList<>();
        double length = 0;
        for (int i = 1; i < corners.size(); i++) {
            double[] a = corners.get(i - 1);
            double[] b = corners.get(i);
            double far = Math.hypot(b[0] - a[0], b[2] - a[2]);
            int n = Math.max(1, (int) (Math.max(far, Math.abs(b[1] - a[1])) / 12));
            for (int k = 0; k < n; k++) {
                double t = k / (double) n;
                way.add(new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t});
            }
            length += far;
        }
        way.add(corners.getLast());
        return new Trip(way, length);
    }

    /** One of the pit's staircases as far as it goes through a layer: along each level, and down the ramp at its end. */
    private static List<double[]> stairs(IslandShape shape, Layer layer, int i) {
        List<double[]> way = new ArrayList<>();
        for (int k = 0; k < IslandShape.ledges(); k++) {
            int level = IslandShape.ledgeHeight(k);
            if (Layer.forY(level) != layer) {
                continue;
            }
            double from = k == 0 ? shape.rampAt(i, k, -1) : shape.rampAt(i, k - 1, 1);
            double to = shape.rampAt(i, k, 0);
            for (int t = 0; t <= 8; t++) {
                double a = from + (to - from) * t / 8;
                double r = IslandShape.wallRadius(level, IslandShape.PIT_RADIUS) - 45;
                way.add(new double[]{r * Math.cos(a), level, r * Math.sin(a)});
            }
        }
        return way;
    }

    /** From spot to spot: in a layer that goes down always lower, in one that lies flat a round near its middle, or along the shore of the sea. */
    private static List<double[]> chain(List<Spot> spots, Layer layer, boolean middle, Dice d) {
        boolean flat = layer == Layer.CLOUD_FLOOR || layer == Layer.OCEANIA && !middle || layer == Layer.THE_BOILER;
        List<Spot> some = spots.stream().filter(s -> layer != Layer.OCEANIA || (middle ? s.lie() != Lie.SHORE : s.lie() == Lie.SHORE)).toList();
        if (some.isEmpty()) {
            return List.of();
        }
        double high = some.stream().mapToDouble(Spot::y).max().orElseThrow();
        double low = some.stream().mapToDouble(Spot::y).min().orElseThrow();
        // One comes in near the middle, and high up.
        List<Spot> first = new ArrayList<>();
        for (double near = 500; first.size() < 5 && near < 8000; near *= 1.3) {
            first.clear();
            for (Spot s : some) {
                if (Math.hypot(s.x(), s.z()) < near && (flat || s.y() > high - 0.25 * (high - low))) {
                    first.add(s);
                }
            }
        }
        if (first.isEmpty()) {
            return List.of();
        }
        Spot at = first.get(d.below(first.size()));
        List<double[]> way = new ArrayList<>();
        List<Spot> been = new ArrayList<>();
        double gone = 0;
        while (at != null && gone < LONGEST) {
            way.add(new double[]{at.x(), at.y(), at.z()});
            been.add(at);
            Spot next = null;
            double least = Double.MAX_VALUE;
            for (Spot s : some) {
                double far = Math.hypot(s.x() - at.x(), s.z() - at.z());
                double down = at.y() - s.y();
                if (been.contains(s) || far > 450 || !flat && (down < -8 || down > 700)) {
                    continue;
                }
                // Not the very nearest every time, and not straight back; rather lower where there is a down.
                double back = 0;
                for (Spot b : been) {
                    back += Math.max(0, 1 - Math.hypot(s.x() - b.x(), s.z() - b.z()) / 150);
                }
                double cost = (far + (flat ? 0 : 0.3 * Math.max(0, down))) * d.between(0.5, 1.5) + 80 * back + (flat && layer != Layer.OCEANIA ? 0.1 * Math.hypot(s.x(), s.z()) : 0);
                if (cost < least) {
                    least = cost;
                    next = s;
                }
            }
            gone += next == null ? 0 : Math.hypot(next.x() - at.x(), next.z() - at.z());
            at = next;
        }
        return way;
    }
}
