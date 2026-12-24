package com.example.abyss.life;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FigureTest {

    /** As many classes have them: a figure that is a constant, made of what is written in the same class. */
    private static final class Constant {
        static final Figure FIGURE = sculpt().finish(1);

        static Sculpt sculpt() {
            Sculpt s = new Sculpt();
            for (int j = 0; j < 8; j++) {
                int x0 = 4 * j;
                int colour = 0x204060 + j;
                s.joint(x0, 0, 0);
                s.put(new Sculpt.Form((x, y, z) -> Math.abs(y - 2.5f) - 2.5f, x0, 0, 0, x0 + 3, 5, 3), (x, y, z) -> (int) (x + y) % 2 == 0 ? 0x806040 : colour);
            }
            return s;
        }
    }

    /** Other threads that help would wait for the class, and the class for them. */
    @Test
    void aClassCanMakeAFigureWhileItIsSetUp() throws InterruptedException {
        // On a thread that may hang for ever without keeping the tests from ending.
        Thread t = Thread.ofPlatform().daemon().start(() -> Constant.FIGURE.mesh(0));
        assertTrue(t.join(Duration.ofSeconds(20)), "it waits for itself");
    }

    /** Of the town's people, whose classes are set up by then. */
    @Test
    void helpedOrNotItIsTheSame() {
        assertTrue(Constant.FIGURE.joints() > 0); // the class is set up now
        Figure alone = new Figure(Constant.sculpt(), 1, false);
        Figure helped = new Figure(Constant.sculpt(), 1, true);
        assertArrayEquals(alone.colours(), helped.colours());
        for (int l = 0; l < Figure.LODS; l++) {
            assertArrayEquals(alone.mesh(l).vertices(), helped.mesh(l).vertices());
        }
    }
}
