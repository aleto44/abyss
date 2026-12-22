package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.island.IslandSites.Settlement;
import com.example.abyss.world.gen.island.IslandSites.Spot;
import com.example.abyss.world.gen.island.IslandSites.Tower;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("slow")
class IslandSitesTest {

    @ParameterizedTest
    @ValueSource(longs = {42, 7, -1155869325, 431529176, 1761283695, 26273138})
    void everySeedHasATownAPortAndWaysBetweenThem(long seed) {
        IslandShape shape = new IslandShape(seed);
        Settlement s = IslandSites.forSeed(seed);
        String on = " on seed " + seed + ": " + s.gate() + " to " + s.quay();
        assertTrue(s.buildable() > 0.75f, "too little ground to build on, " + s.buildable() + on);
        assertTrue(s.gate().distance(s.hoist()) < 350, "no stream near the town" + on);
        assertTrue(shape.height(s.mooring().x(), s.mooring().z()) < -IslandSites.MOORING, "shallow mooring" + on);
        assertTrue(s.quay().y() >= 1 && s.quay().distance(s.mooring()) <= 100, "a quay away from its water" + on);
        assertTrue(s.shelter() >= 0.6f, "an open harbour" + on);
        road(s, shape, on);
        ropeway(s, shape, on);
    }

    private static void road(Settlement s, IslandShape shape, String on) {
        List<Spot> road = s.road();
        assertTrue(road.getFirst().distance(s.yard()) < 16, "the road starts outside the yard" + on);
        assertEquals(s.quay(), road.getLast());
        for (int i = 1; i < road.size(); i++) {
            Spot p = road.get(i);
            assertTrue(p.distance(road.get(i - 1)) < 40, "a gap in the road" + on);
            double r = Math.hypot(p.x(), p.z());
            assertTrue(p.y() >= 1 && r > shape.pitRadius((float) (p.x() / r), (float) (p.z() / r)),
                    "the road leaves the land at " + p + on);
        }
    }

    private static void ropeway(Settlement s, IslandShape shape, String on) {
        List<Tower> towers = s.ropeway();
        assertTrue(towers.size() > 2, "no ropeway" + on);
        assertTrue(s.pass().y() > 300, "it doesn't cross the crater wall" + on);
        for (int i = 1; i < towers.size(); i++) {
            Tower a = towers.get(i - 1);
            Tower b = towers.get(i);
            double span = a.foot().distance(b.foot());
            assertTrue(span >= IslandSites.SPAN_MIN - 2 && span <= IslandSites.SPAN_MAX + 2, "a span of " + span + on);
            assertTrue(Math.abs(b.top() - a.top()) <= span * IslandSites.ROPE_SLOPE * 1.1, "too steep a rope" + on);
            for (double t = 0; t <= 1; t += 2 / span) {
                double x = a.foot().x() + (b.foot().x() - a.foot().x()) * t;
                double z = a.foot().z() + (b.foot().z() - a.foot().z()) * t;
                double clear = a.top() + (b.top() - a.top()) * t - shape.height((float) x, (float) z);
                // Looked for every 4 blocks, so a little may poke up in between.
                assertTrue(clear > IslandSites.ROPE_CLEARANCE - 4, "the rope is " + clear + " over the ground at " + t + " of the way from " + a + " to " + b + on);
            }
        }
    }

    @Test
    void theSameSeedGivesTheSameSettlement() {
        assertEquals(IslandSites.forSeed(42L), IslandSites.find(42L));
    }
}
