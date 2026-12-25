package com.example.abyss.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The edge of a Dark Lantern's dark, as whoever stands outside sees it. */
class DarkBallTest {

    private final SmallCubes cubes = new SmallCubes();

    private void from(double x) {
        cubes.clear();
        DarkBall.fill(cubes, 0, 0, 0, 6, x, 0.5, 0, 3);
    }

    @Test
    void itIsAShellOfTinyCubes() {
        from(16);
        assertTrue(cubes.count() > 200, "only " + cubes.count());
        for (int i = 0; i < cubes.count(); i++) {
            double off = Math.sqrt(Math.pow(cubes.at(i, 0) + 16, 2) + Math.pow(cubes.at(i, 1) + 0.5, 2) + Math.pow(cubes.at(i, 2), 2));
            assertTrue(off > 4.9 && off < 6.2, "one is " + off + " off");
            assertTrue(cubes.at(i, 3) < 0.07);
        }
    }

    @Test
    void whoStandsInItIsSeen() {
        from(16);
        for (int i = 0; i < cubes.count(); i++) {
            if (cubes.at(i, 0) > -16) { // this side of them
                assertTrue(Math.hypot(cubes.at(i, 1) + 0.5 * -cubes.at(i, 0) / 16, cubes.at(i, 2)) > 0.6, "one is before them");
            }
        }
    }

    @Test
    void aCameraInItHasNoneBeforeItAndMoreTheFurtherOutItIs() {
        from(5.5);
        assertEquals(0, cubes.count());
        from(7);
        int near = cubes.count();
        from(16);
        assertTrue(near > 0 && near < cubes.count(), near + " of " + cubes.count());
    }
}
