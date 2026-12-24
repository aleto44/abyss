package com.example.abyss.item;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashSet;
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
            Finds.Find a = new Finds(seed).nearest(300, -2000, 0, 7, f -> f.kind().artifact());
            Finds.Find b = new Finds(seed).nearest(300, -2000, 0, 7, f -> f.kind().artifact());
            assertNotNull(a, "seed " + seed);
            assertEquals(a, b);
            assertTrue(a.kind().rarity != Rarity.LEGENDARY, "there is one of those, and it isn't left to the cells");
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
    }
}
