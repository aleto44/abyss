package com.example.abyss.item;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.stream.IntStream;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FindsTest {

    @Test
    void thePlaceSaysWhatLiesThereOnEverySeed() {
        for (long seed : new long[]{42, 7, 991}) {
            Finds one = new Finds(seed);
            Finds other = new Finds(seed);
            Finds.Find a = one.nearest(300, -2000, 0, 7, f -> f.kind().artifact());
            Finds.Find b = other.nearest(300, -2000, 0, 7, f -> f.kind().artifact());
            one.close();
            other.close();
            assertNotNull(a, "seed " + seed);
            assertEquals(a, b);
            assertTrue(a.kind().rarity != Rarity.LEGENDARY, "those aren't left to the cells");
        }
    }

    @Test
    void deeperIsRarerAndEveryKindTurnsUp() {
        Map<Rarity, Integer> high = new EnumMap<>(Rarity.class);
        Map<Rarity, Integer> low = new EnumMap<>(Rarity.class);
        Set<Kind> seen = new HashSet<>();
        for (int i = 0; i < 4000; i++) {
            Kind a = Finds.artifact(i * 0x9E3779B97F4A7C15L, 0.05);
            Kind b = Finds.artifact(i * 0x9E3779B97F4A7C15L, 0.95);
            high.merge(a.rarity, 1, Integer::sum);
            low.merge(b.rarity, 1, Integer::sum);
            seen.add(a);
        }
        assertTrue(high.get(Rarity.COMMON) > low.get(Rarity.COMMON) * 2, high + " against " + low);
        assertTrue(high.get(Rarity.UNIQUE) * 1.5 < low.get(Rarity.UNIQUE), high + " against " + low);
        for (Kind k : Kind.values()) {
            assertEquals(k.artifact() && k.rarity != Rarity.LEGENDARY, seen.contains(k), k.name());
        }
    }

    @Test
    void whatIsTakenStaysTaken() throws Exception {
        Finds finds = new Finds(42);
        Finds.Find f = finds.nearest(300, -2000, 0, 7, i -> true);
        assertTrue(finds.take(f));
        assertFalse(finds.take(f), "somebody has it already");
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        finds.write(new java.io.DataOutputStream(bytes));
        Finds again = new Finds(42);
        again.read(new java.io.DataInputStream(new java.io.ByteArrayInputStream(bytes.toByteArray())));
        Finds.Find next = again.nearest(300, -2000, 0, 7, i -> true);
        assertTrue(next == null || next.key() != f.key());
        finds.close();
        again.close();
    }

    /** What lies in the cells of a layer, a slab of it, for a party. */
    private static List<Finds.Find> some(Party party, Layer layer) {
        Finds finds = new Finds(42, party);
        ThreadLocal<ProceduralGenerator> generators = ThreadLocal.withInitial(() -> new ProceduralGenerator(42));
        generators.get(); // the seed's water is worked out before all threads want it: they would wait for it, and it for a free thread
        ThreadLocal<VoxelData> data = ThreadLocal.withInitial(VoxelData::new);
        int cy = Math.floorDiv((layer.getYStart() + layer.getYEnd()) / 2, Finds.TALL * Finds.CHUNK);
        int out = 9;
        int wide = 2 * out;
        return IntStream.range(0, wide * wide * 4).parallel().boxed().flatMap(i ->
                finds.search(i % wide - out, cy + i / (wide * wide), i / wide % wide - out, generators.get(), data.get()).stream()).toList();
    }

    /** A world for more people has all that the same world has for one, and more of it in proportion, also where there is most already. */
    @ParameterizedTest
    @EnumSource(value = Layer.class, names = {"HANGING_GARDENS", "THE_SPLINTERS", "THE_BOILER"})
    @Tag("slow")
    void moreForMore(Layer layer) {
        List<Finds.Find> alone = some(Party.ALONE, layer);
        List<Finds.Find> few = some(Party.FEW, layer);
        List<Finds.Find> many = some(Party.MANY, layer);
        assertTrue(alone.size() > 20, "too few to tell: " + alone.size());
        assertTrue(few.containsAll(alone) && many.containsAll(few));
        assertEquals(Party.FEW.more, few.size() / (double) alone.size(), 0.6);
        assertEquals(Party.MANY.more, many.size() / (double) alone.size(), 1);
        assertEquals(many.size(), many.stream().map(Finds.Find::key).distinct().count(), "each is taken by itself");
    }

    private static Finds settled(Party party) throws InterruptedException {
        Finds finds = new Finds(42, party);
        for (int i = 0; i < 6000 && !finds.ready(); i++) {
            Thread.sleep(10);
        }
        assertTrue(finds.ready());
        return finds;
    }

    /** There are as many legendary ones as were meant from the start, and one that is taken is gone. */
    @ParameterizedTest
    @EnumSource(Party.class)
    @Tag("slow")
    void legendaryOnesHaveTheirPlaces(Party party) throws Exception {
        assertTrue(party.gold >= party.most, "one for each");
        Finds finds = settled(party);
        for (Kind k : Kind.values()) {
            List<Finds.Find> its = finds.gold().stream().filter(f -> f.kind() == k).toList();
            assertEquals(k.artifact() && k.rarity == Rarity.LEGENDARY ? party.gold : 0, its.size(), k.name());
            for (Finds.Find a : its) {
                for (Finds.Find b : its) {
                    assertTrue(a == b || a.key() != b.key() && Math.hypot(Math.hypot(a.x() - b.x(), a.y() - b.y()), a.z() - b.z()) >= Finds.APART);
                }
            }
        }
        int all = finds.gold().size();
        Finds.Find nail = finds.gold().getFirst();
        assertEquals(-1 - nail.kind().name().hashCode() & Long.MAX_VALUE | 1L << 62, nail.key(), "worlds from before know the first one by this");
        assertTrue(finds.near(nail.x(), nail.y(), nail.z(), 0).contains(nail));
        assertTrue(finds.take(nail));
        assertFalse(finds.take(nail));
        assertFalse(finds.near(nail.x(), nail.y(), nail.z(), 0).contains(nail));
        assertEquals(all - 1, finds.gold().size());
        finds.close();
    }
}
