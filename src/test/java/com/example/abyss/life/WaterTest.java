package com.example.abyss.life;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The water out of the upward bucket, where it begins and ends. */
class WaterTest {

    /** Between which heights a slice is seen, or null. */
    private static float[] spans(Affine a, int slice) {
        float tall = Water.LENGTH / 8;
        return a.by == 0 ? null : new float[]{a.y + a.by / Look.UNIT * slice * tall, a.y + a.by / Look.UNIT * (slice + 1) * tall};
    }

    @Test
    void whatComesOutAtTheBottomMovesAsSoonAsItIsSeen() {
        Affine[] at = new Affine[8];
        for (int i = 0; i < at.length; i++) {
            at[i] = new Affine();
        }
        float[] was = new float[8];
        for (float y = -1.9f; y < 0.5f; y += 0.1f) {
            Water.cut(at, 0, y, 0, 0, 10);
            for (int i = 0; i < 8; i++) {
                float[] s = spans(at[i], i);
                float top = y + (i + 1) * Water.LENGTH / 8;
                if (s == null) {
                    assertTrue(top < 0.01f, "hidden, and yet it is over the bottom");
                    continue;
                }
                assertTrue(s[0] > -1e-3f, "nothing under where it comes out");
                assertEquals(top, s[1], 1e-3f, "and its upper end is where it has got to, not held back");
                assertTrue(s[1] > was[i], "so it is higher every time");
                was[i] = s[1];
            }
        }
    }

    @Test
    void nothingStandsOverTheTop() {
        Affine[] at = new Affine[8];
        for (int i = 0; i < at.length; i++) {
            at[i] = new Affine();
        }
        Water.cut(at, 0, 9.1f, 0, 0, 10);
        for (int i = 0; i < 8; i++) {
            float[] s = spans(at[i], i);
            assertTrue(s == null || s[1] < 10.001f);
        }
    }
}
