package com.example.abyss.life;

import com.example.abyss.item.Kind;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ThingsTest {

    /** What is as wide as it is deep fills a slot as well either way round: it has to stay with one of them. */
    @Test
    void nothingTurnsRoundInItsSlotWhenTheSlotIsAHairBigger() {
        float[] right = {1, 0, 0};
        float[] up = {0, 1, 0};
        for (Kind k : Kind.values()) {
            float[] was = null;
            for (int i = 0; i < 200; i++) {
                float side = 0.01f * (1 + i * 1.3e-6f);
                Affine a = new Affine();
                Things.of(k).slot(a, 0, 0, -0.2f, right, up, k.wide * side, k.high * side, 15 * side, 0.75f * side, false, 0.22f);
                float[] is = {a.ax, a.ay, a.az, a.bx, a.by, a.bz, a.cx, a.cy, a.cz};
                for (int n = 0; was != null && n < 9; n++) {
                    assertTrue(Math.abs(is[n] - was[n]) < 1e-6f, k + " turned round");
                }
                was = is;
            }
        }
    }
}
