package com.example.abyss.life;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What is left of a figure when something has been bitten out of it. */
class BittenTest {

    private final Figure whole = Look.of(58, 27).finish(false);

    /** How far in one gets at them from before, at a height. */
    private static float in(Figure f, float x, float y) {
        Affine[] at = new Affine[f.joints()];
        for (int j = 0; j < at.length; j++) {
            float[] p = f.pivot(j);
            at[j] = new Affine().move(p[0], p[1], p[2]);
            if (j >= Look.SEAT && j <= Look.SHIN_R || j == Look.PACK) {
                at[j].hide();
            }
        }
        Touch.Spot s = Touch.of(f, at, at.length, x, y, 30, 0, 0, -1, 60);
        return s == null ? 60 : s.far();
    }

    @Test
    void aPieceIsGoneAndTheRestIsAsItWas() {
        float was = in(whole, 2, 38);
        Figure bitten = Bitten.of(whole, List.of(new Bitten.Bite(Look.WAIST, 2, 38, 30 - was - 1, 5, new float[]{0, 0, 1})));
        assertTrue(in(bitten, 2, 38) > was + 3, "a hole: " + in(bitten, 2, 38) + " in, and " + was + " before");
        assertEquals(in(whole, 0, 52), in(bitten, 0, 52), 1e-4f, "the face is whole");
        assertEquals(whole.joints(), bitten.joints());
        assertTrue(bitten.colours().length > whole.colours().length, "what is inside has colours of its own");
    }

    @Test
    void aMeshIsTheSameAgainWhenNothingWasBittenOff() {
        Figure far = Bitten.of(whole, List.of(new Bitten.Bite(Look.WAIST, 200, 200, 200, 5, new float[]{0, 0, 1})));
        for (int l = 0; l < Figure.LODS; l++) {
            assertArrayEquals(whole.mesh(l).vertices(), far.mesh(l).vertices());
        }
    }
}
