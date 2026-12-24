package com.example.abyss.render;

import com.badlogic.gdx.math.Matrix4;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The cube of depths round a lamp: that a figure is drawn where the shader ({@code figureShade} in {@link LampTextures}) looks for it. */
class LampShadowsTest {

    private static final float FAR = 13;

    private static int side(float[] v) {
        float ax = Math.abs(v[0]);
        float ay = Math.abs(v[1]);
        float az = Math.abs(v[2]);
        return ax >= ay && ax >= az ? v[0] > 0 ? 0 : 1 : ay >= az ? v[1] > 0 ? 2 : 3 : v[2] > 0 ? 4 : 5;
    }

    private static float[] apart(Random random, float most) {
        return new float[]{(random.nextFloat() - 0.5f) * 2 * most, (random.nextFloat() - 0.5f) * 2 * most, (random.nextFloat() - 0.5f) * 2 * most};
    }

    @Test
    void aPointIsDrawnWhereItIsLookedFor() {
        Random random = new Random(1);
        float[] light = {3, -2, 7, FAR};
        for (int k = 0; k < 2000; k++) {
            float[] v = apart(random, 7);
            int side = side(v);
            float ahead = Math.abs(v[side / 2]);
            if (ahead < 0.2f) {
                continue;
            }
            float[] across = side < 2 ? new float[]{v[2], v[1]} : side < 4 ? new float[]{v[0], v[2]} : new float[]{v[0], v[1]};
            float[] m = LampShadows.look(new Matrix4(), side, light, 0).val;
            float[] p = {v[0] + light[0], v[1] + light[1], v[2] + light[2], 1};
            float[] clip = new float[4];
            for (int row = 0; row < 4; row++) {
                for (int c = 0; c < 4; c++) {
                    clip[row] += m[c * 4 + row] * p[c];
                }
            }
            assertEquals(ahead, clip[3], 1e-4);
            assertEquals(across[0] / ahead, clip[0] / clip[3], 1e-3);
            assertEquals(across[1] / ahead, clip[1] / clip[3], 1e-3);
            assertEquals(FAR * (ahead - LampShadows.NEAR) / (ahead * (FAR - LampShadows.NEAR)), clip[2] / clip[3] * 0.5 + 0.5, 1e-3);
        }
    }

    @Test
    void aFigureIsOnEverySideAnyOfItIsSeenThrough() {
        Random random = new Random(2);
        for (int k = 0; k < 5000; k++) {
            float[] middle = apart(random, 8);
            float reach = 0.3f + random.nextFloat() * 1.5f;
            float[] off = apart(random, 1);
            float long_ = (float) Math.sqrt(off[0] * off[0] + off[1] * off[1] + off[2] * off[2]);
            float[] point = {middle[0] + off[0] / long_ * reach, middle[1] + off[1] / long_ * reach, middle[2] + off[2] / long_ * reach};
            assertTrue(LampShadows.onSide(side(point), middle[0], middle[1], middle[2], reach + 1e-3f));
        }
    }
}
