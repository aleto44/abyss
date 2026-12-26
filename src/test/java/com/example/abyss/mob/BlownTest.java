package com.example.abyss.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

/** Birds put up in the Throat while the breath blows. */
class BlownTest {

    private static final int S = Chunk.SIZE;

    /** On a floor in the Throat, in a wind. */
    private static Arena in(float wx, float wy) {
        Arena a = new Arena(Math.floorDiv(-3700, S), 3);
        a.wind[0] = wx;
        a.wind[1] = wy;
        return a;
    }

    private static Blown birds(Arena a, int n) {
        Blown b = new Blown();
        for (int i = 0; i < n; i++) {
            b.add(i % 10 - 5, a.floor, i / 10 - 5, 0, 0, 1, 0, 1, 0.01f);
        }
        return b;
    }

    private static void run(Arena a, Blown b, double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            b.tick(a.pit, 1 / 60f, i / 60.0);
        }
    }

    @Test
    void theWindTakesThemUpWithIt() {
        Arena a = in(0, 40);
        Blown b = birds(a, 100);
        run(a, b, 1.2);
        assertEquals(100, b.all.size());
        assertTrue(b.all.stream().allMatch(o -> o.taken), "all of them are taken");
        assertTrue(b.middle()[1] > a.floor + 20, "up by " + (b.middle()[1] - a.floor));
        assertTrue(b.all.stream().filter(o -> o.dead).count() < 10, "nothing is in their way");
    }

    @Test
    void itKillsThemOnTheRockAndDropsThemOnceItIsOver() {
        Arena a = in(35, 0);
        for (int cz = -3; cz < 3; cz++) {
            for (int up = 1; up < 3; up++) {
                a.world.putChunk(Chunk.uniform(1, Math.floorDiv(a.floor, S) - 1 + up, cz, VoxelType.STONE));
            }
        }
        Blown b = birds(a, 100);
        run(a, b, 3);
        assertTrue(b.all.stream().filter(o -> o.dead).count() > 70, "dead: " + b.all.stream().filter(o -> o.dead).count());
        a.wind[0] = 0;
        run(a, b, 12);
        assertTrue(b.all.stream().filter(o -> o.dead).allMatch(o -> o.lies && o.y < a.floor + 0.5), "they lie on the ground");
    }

    @Test
    void inStillAirTheyFlyAndNoneOfThemDies() {
        Arena a = in(0, 0);
        Blown b = birds(a, 60);
        run(a, b, 8);
        assertTrue(b.all.stream().noneMatch(o -> o.dead));
    }

    /** A party is gone for the rest of its round once the breath had it, and is itself again some time later. */
    @Test
    void aPartyTheBreathTookComesBackByAndBy() {
        Wheels w = new Wilds(42).pit.swarms().wheels;
        w.ready();
        Wheels.Flock f = w.all().stream().filter(Wheels::braces).findFirst().orElseThrow();
        assertEquals(0, w.lost(f.nr(), 0, 1000));
        w.loses(f.nr(), 0, 1000);
        assertEquals(0, w.lost(f.nr(), 1, 1001));
        assertEquals(1, w.lost(f.nr(), 0, 1001));
        assertEquals(0, w.lost(f.nr(), 0, 1400));
    }
}
