package com.example.abyss.world.gen.gardens;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IslandShadeTest {

    private static final long SEED = 42;
    private static final byte[] GRID = IslandShade.work(SEED, 0, 0);
    private static final List<Floaters.Isle> ISLES = new Floaters(SEED).all(IslandShade.FROM, IslandShade.BOTTOM, -IslandShade.FROM, Floaters.LIFT_START);

    private static float at(double x, double y, double z) {
        int a = (int) (x - IslandShade.FROM) / IslandShade.CELL;
        int b = (int) (z - IslandShade.FROM) / IslandShade.CELL;
        int c = (int) (y - IslandShade.BOTTOM) / IslandShade.CELL;
        return (GRID[(c * IslandShade.WIDE + b) * IslandShade.WIDE + a] & 255) / 255f;
    }

    private static boolean open(double x, double y, double z) {
        return ISLES.stream().noneMatch(s -> s.y() > y && Math.hypot(s.x() - x, s.z() - z) < 1.35 * s.radius() + 4 + 0.12 * (s.y() - y));
    }

    @Test
    void whatHasNothingOverItIsInFullLight() {
        int seen = 0;
        for (Floaters.Isle s : ISLES) {
            if (s.radius() > 20 && open(s.x(), s.y() + 1, s.z())) {
                assertEquals(1f, at(s.x(), s.y() + s.dome() + 2, s.z()), 0.01f, "an island's own top is not in its shade: " + s);
                seen++;
            }
        }
        assertTrue(seen > 10, seen + " islands under the open shaft");
    }

    @Test
    void underAnIslandItIsDarkAndLighterFurtherDown() {
        int seen = 0;
        for (Floaters.Isle s : ISLES) {
            if (s.radius() > 40 && s.y() - s.depth() - 6 * s.radius() > IslandShade.BOTTOM + 150 && open(s.x(), s.y() + 1, s.z())) {
                float under = at(s.x(), s.y() - s.depth() - 30, s.z());
                assertTrue(under < 0.3f, under + " of the light right under " + s);
                assertTrue(IslandShade.left(6 * s.radius(), s.radius()) > 0.6f);
                seen++;
            }
        }
        assertTrue(seen > 3, seen + " islands");
        assertTrue(IslandShade.left(200, 30) > IslandShade.left(200, 150), "a small one's shade ends sooner");
    }

    /** The shade doesn't make the gardens a cave: most of the light still gets to most of the islands. */
    @Test
    void theGardensStayLight() {
        double sum = 0;
        double low = 0;
        int n = 0;
        int lows = 0;
        for (Floaters.Isle s : ISLES) {
            if (s.radius() > 15) {
                float l = at(s.x(), s.y() + s.dome() + 2, s.z());
                sum += l;
                n++;
                if (s.y() < -2150) {
                    low += l;
                    lows++;
                }
            }
        }
        System.out.printf("Light on the islands' tops: %.2f of it, in the lowest part %.2f%n", sum / n, low / lows);
        assertTrue(sum / n > 0.5, sum / n + " on average");
        assertTrue(low / lows > 0.25, low / lows + " low down");
    }
}
