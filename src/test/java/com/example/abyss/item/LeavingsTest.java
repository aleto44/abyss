package com.example.abyss.item;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.BuiltPlaces;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.gen.places.Story.Maker;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What people left behind below: the same for everybody, no better than the depth allows, richer the deeper it is, and often nothing at all. */
@Order(Integer.MAX_VALUE) // PlacesTest has built what it looks at by then
class LeavingsTest {

    /** How many places of a layer are looked into, at most. */
    private static final int SOME = 30;

    /** What a layer's places hold. */
    private static final class Sum {
        int boxes;
        int empty;
        int bags;
        int artifacts;
        double worth;
    }

    /** What somebody could think it worth: an artifact by how rare it is, anything else little. */
    private static double worth(Item i) {
        return i.kind().artifact() ? switch (i.kind().rarity) {
            case COMMON -> 30;
            case RARE -> 80;
            case UNIQUE -> 250;
            case LEGENDARY -> 1000;
        } : i.kind() == Kind.FIND ? 8 * i.count() : i.kind() == Kind.COINS ? i.count() : 3;
    }

    /** The same ruins hold more for more people: what was in them for one is still there. */
    @Test
    @Tag("slow")
    void moreForMore() {
        ProceduralGenerator generator = new ProceduralGenerator(42);
        int[] sum = new int[Party.values().length];
        for (Layer layer : List.of(Layer.HANGING_GARDENS, Layer.THE_SPLINTERS, Layer.THE_DRAIN)) {
            for (Place p : BuiltPlaces.some(42, layer, generator, SOME)) {
                for (int again = 0; again < 20; again++) { // the same ruin as other dice would have filled it
                    for (Place.Holder o : p.holders) {
                        Place.Holder h = new Place.Holder(o.what(), o.x(), o.y(), o.z(), o.halfWidth(), o.halfHeight(), o.halfDepth(), o.facing(), o.hash() + again, o.worth());
                        for (Party party : Party.values()) {
                            sum[party.ordinal()] += artifacts(Leavings.in(p, h, party));
                            assertTrue(artifacts(Leavings.in(p, h, party)) >= artifacts(Leavings.in(p, h)));
                        }
                    }
                    for (Place.Dead o : p.dead) {
                        Place.Dead d = new Place.Dead(o.x(), o.y(), o.z(), o.facing(), o.pose(), o.hash() + again);
                        for (Party party : Party.values()) {
                            sum[party.ordinal()] += artifacts(Leavings.on(p, d, party));
                        }
                    }
                }
            }
        }
        assertTrue(sum[0] > 100, "too few to tell: " + sum[0]);
        assertTrue(sum[1] > sum[0] * 1.4 && sum[1] < sum[0] * 2.8 && sum[2] > sum[0] * 2.4 && sum[2] < sum[0] * 5, java.util.Arrays.toString(sum));
    }

    private static int artifacts(Bag bag) {
        return (int) bag.items().stream().filter(i -> i.kind().artifact()).count();
    }

    @ParameterizedTest
    @ValueSource(longs = {42, 1749940626L, -1155869325L, 431529176L})
    @Tag("slow")
    void neverBetterThanItsDepthAndRicherFurtherDown(long seed) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        Sum[] sums = new Sum[Layer.values().length];
        for (Layer layer : Layer.values()) {
            Sum sum = sums[layer.ordinal()] = new Sum();
            for (Place p : BuiltPlaces.some(seed, layer, generator, SOME)) {
                Rarity best = Leavings.best(Leavings.depth(p));
                String at = p.name + " " + p.story + " at " + p.x + " " + p.y + " " + p.z;
                for (Place.Holder h : p.holders) {
                    Bag bag = Leavings.in(p, h);
                    assertEquals(bag.places(), Leavings.in(p, h).places(), at);
                    look(p, bag, best, at);
                    if (p.kept()) {
                        assertTrue(bag.items().stream().allMatch(i -> i.stolen() && !i.kind().artifact()), at + ": it is their house, and nobody hangs treasure on a shelf");
                        continue;
                    }
                    sum.boxes++;
                    sum.empty += bag.isEmpty() ? 1 : 0;
                    count(bag, sum);
                }
                for (Place.Dead d : p.dead) {
                    Bag bag = Leavings.on(p, d);
                    assertEquals(bag.places(), Leavings.on(p, d).places(), at);
                    look(p, bag, best, at);
                    assertTrue(bag.items().stream().noneMatch(Item::stolen), at + ": they need it no more");
                    sum.bags++;
                    count(bag, sum);
                }
                for (Place.Loose l : p.loose) {
                    Kind k = Leavings.lies(p, l);
                    assertEquals(k, Leavings.lies(p, l), at);
                    if (k != null) {
                        fits(k, best, at);
                        assertFalse(p.kept(), at + ": nobody who lives there leaves things lying");
                    }
                }
            }
        }
        double[] each = new double[2];
        int[] many = new int[2];
        for (Layer layer : Layer.values()) {
            Sum s = sums[layer.ordinal()];
            int n = s.boxes + s.bags;
            if (n == 0) {
                continue;
            }
            System.out.printf(Locale.ROOT, "seed %d %-20s %3d boxes, %2d empty; %2d bags; %4.1f artifacts, %5.0f altogether, %3.0f each%n", seed, layer, s.boxes, s.empty, s.bags,
                    (double) s.artifacts, s.worth, s.worth / n);
            int half = layer.ordinal() < Layer.CLOUD_FLOOR.ordinal() ? 0 : 1;
            each[half] += s.worth;
            many[half] += n;
        }
        assertTrue(each[1] / many[1] > 1.4 * each[0] / many[0], "a box from the Cloud Floor down holds " + each[1] / many[1] + ", one above it " + each[0] / many[0]);
        int boxes = java.util.Arrays.stream(sums).mapToInt(s -> s.boxes).sum();
        int empty = java.util.Arrays.stream(sums).mapToInt(s -> s.empty).sum();
        assertTrue(empty > 0.08 * boxes && empty < 0.6 * boxes, empty + " of " + boxes + " boxes are empty");
    }

    private static void count(Bag bag, Sum sum) {
        for (Item i : bag.items()) {
            sum.worth += worth(i);
            sum.artifacts += i.kind().artifact() ? 1 : 0;
        }
    }

    private static void look(Place p, Bag bag, Rarity best, String at) {
        int high = bag.high;
        assertTrue(bag.rows() <= high, at + ": more than fits");
        for (Item i : bag.items()) {
            int most = i.kind() == Kind.HALF_DOOR ? 2 : Math.max(1, i.kind().stack);
            assertTrue(i.count() > 0 && (i.kind().heaps() || i.count() <= most), at + ": " + i);
            fits(i.kind(), best, at);
            if (p.story.maker() == Maker.ELDER && !p.kept()) {
                assertTrue(i.kind().artifact() || i.kind() == Kind.FIND, at + ": they had nothing that was made in a town: " + i);
            }
        }
    }

    private static void fits(Kind k, Rarity best, String at) {
        if (k.artifact()) {
            assertTrue(k.rarity != Rarity.LEGENDARY && k.rarity.compareTo(best) <= 0, at + ": " + k);
        }
    }

    /** What the best can be goes by the depth alone. */
    @Test
    void theBestThereCanBeGoesByDepth() {
        assertEquals(Rarity.COMMON, Leavings.best(depth(Layer.THE_EDGE)));
        assertEquals(Rarity.RARE, Leavings.best(depth(Layer.FOREST_DEPTHS)));
        assertEquals(Rarity.RARE, Leavings.best(depth(Layer.THE_THROAT)));
        assertEquals(Rarity.UNIQUE, Leavings.best(depth(Layer.CLOUD_FLOOR)));
        assertEquals(Rarity.UNIQUE, Leavings.best(depth(Layer.THE_BOILER)));
        for (Place.What w : Place.What.values()) {
            for (Maker by : Maker.values()) {
                assertTrue(Leavings.artifacts(w, by, 0) < Leavings.artifacts(w, by, 1) && Leavings.artifacts(w, by, 1) < 0.5);
            }
        }
    }

    private static double depth(Layer layer) {
        return (layer.getYStart() + layer.getYEnd()) / 2.0 / Layer.BOTTOM;
    }
}
