package com.example.abyss.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.abyss.world.gen.Layer;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The large birds that soar in the Throat. */
class KiteTest {

    private static List<Kite> of(Wilds w) {
        return w.pit.mobs().stream().filter(m -> m instanceof Kite).map(m -> (Kite) m).toList();
    }

    /** They are in the air nearly all day, on wings that hardly beat, near no wall and in no net; they fall through the flocks; and at night they sit. */
    @ParameterizedTest
    @ValueSource(ints = {1, 4, 8})
    void theySoarByDayAndSitByNight(int nr) {
        Wilds w = new Wilds(42);
        Home home = w.homes(Layer.THE_THROAT).get(Home.Kind.KITES).get(nr);
        w.time(9);
        w.one.x = w.one.z = 0;
        w.one.y = home.y() + 12;
        w.one.way = Quarry.Way.AIR;
        w.visit(new Home(home.key(), home.kind(), 0.01, home.y() + 9, 0, 0, home.seed()), 0, 1);
        List<Kite> all = of(w).stream().filter(k -> k.home.key() == home.key()).toList();
        assertTrue(all.size() >= 2, all.size() + " of them");
        Map<String, Integer> does = new TreeMap<>();
        double fastest = 0;
        double least = 1e9;
        double most = -1e9;
        int looks = 0;
        int still = 0;
        int calm = 0;
        for (int i = 0; i < 360; i++) {
            w.run(0.5);
            for (Kite k : all) {
                calm += k.braces() ? 0 : 1;
                assertTrue(!com.example.abyss.world.air.Breath.gale(w.seconds(), k.tube(), 0) || k.doing().equals("PERCHES"), k.doing() + " in the gale, " + w.seconds() % 300 + " into the breath");
                does.merge(k.doing(), 1, Integer::sum);
                fastest = Math.max(fastest, Deep.far(k.vx, k.vy, k.vz));
                least = Math.min(least, k.y - home.y());
                most = Math.max(most, k.y - home.y());
                if (!k.doing().equals("PERCHES")) {
                    looks++;
                    still += k.glides() ? 1 : 0;
                    assertTrue(!w.pit.blocked(k.x, k.y, k.z), k.doing() + " in the wall");
                }
            }
        }
        System.out.printf("[kites] %d of home %d at %.0f: %s, fastest %.1f, from %.0f to %.0f, on still wings %d%%%n", all.size(), nr, home.y(), does, fastest, least, most, 100 * still / looks);
        assertTrue(looks > 0.6 * calm, does + "");
        assertTrue(still > 0.6 * looks, still + " of " + looks);
        assertTrue(does.getOrDefault("SOARS", 0) > 0.35 * looks, does + "");
        assertTrue(fastest < 26 && least > -115 && most < 58, fastest + ", " + least + ", " + most); // higher than it soars only as it comes up out of a stoop
        w.time(21);
        w.run(100);
        assertEquals(all.size(), (int) all.stream().filter(k -> k.doing().equals("PERCHES")).count(), "still up at night");
    }

    /** Put up while it blows, it is carried off by that, and turned over and over; whether it lives through it or not, it isn't where it was. */
    @org.junit.jupiter.api.Test
    void whoeverIsFrightenedOffTheWallInTheGaleIsBlownAway() {
        Wilds w = new Wilds(42);
        Home home = w.homes(Layer.THE_THROAT).get(Home.Kind.KITES).get(4);
        w.time(11);
        w.breath = 50;
        w.visit(home, 30, 3);
        List<Kite> all = of(w).stream().filter(k -> k.home.key() == home.key()).toList();
        assertTrue(!all.isEmpty() && all.stream().allMatch(k -> k.doing().equals("PERCHES")), "they sit it out");
        double[] was = all.stream().mapToDouble(k -> k.y).toArray();
        w.wind[1] = 45;
        for (Kite k : all) {
            k.scared(w.one.x, w.one.y, w.one.z, 6);
        }
        w.run(2.6);
        for (int i = 0; i < was.length; i++) {
            assertTrue(all.get(i).y > was[i] + 15, "up by " + (all.get(i).y - was[i]) + ", " + all.get(i).doing());
        }
    }

    /** Whoever hangs in silk can look up and see them wait. */
    @org.junit.jupiter.api.Test
    void theyWaitOverWhoeverIsCaught() {
        Wilds w = new Wilds(42);
        Home home = w.homes(Layer.THE_THROAT).get(Home.Kind.KITES).get(5);
        w.time(11);
        w.visit(new Home(home.key(), home.kind(), 0.01, home.y(), 0, 0, home.seed()), 0, 20);
        w.one.silk = 1;
        double near = 1e9;
        for (int i = 0; i < 100; i++) {
            w.run(0.25);
            near = Math.min(near, of(w).stream().filter(k -> k.doing().equals("WAITS")).mapToDouble(k -> Math.hypot(k.x - w.one.x, k.z - w.one.z)).min().orElse(1e9));
        }
        assertTrue(near < 14, near + "");
        assertEquals(0, w.one.hits);
    }
}
