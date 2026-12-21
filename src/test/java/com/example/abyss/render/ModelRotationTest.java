package com.example.abyss.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ModelRotationTest {

    /** The column-major matrix m times (x, y, z). */
    private static float[] apply(float[] m, float x, float y, float z) {
        return new float[]{
                m[0] * x + m[3] * y + m[6] * z,
                m[1] * x + m[4] * y + m[7] * z,
                m[2] * x + m[5] * y + m[8] * z};
    }

    @Test
    void yawTurnsPlusXTowardsPlusZ() {
        float[] v = apply(ModelRenderer.rotation(90, 0, new float[9]), 1, 0, 0);
        assertArrayEquals(new float[]{0, 0, 1}, v, 1e-6f);
    }

    @Test
    void tiltSwingsWhatHangsBelowForward() {
        // A foot one below the pivot, tilted 90 degrees, comes up level in front (+x).
        float[] v = apply(ModelRenderer.rotation(0, 90, new float[9]), 0, -1, 0);
        assertArrayEquals(new float[]{1, 0, 0}, v, 1e-6f);
        // Facing +z, forward is +z.
        v = apply(ModelRenderer.rotation(90, 90, new float[9]), 0, -1, 0);
        assertArrayEquals(new float[]{0, 0, 1}, v, 1e-6f);
    }

    @Test
    void tiltLeavesTheSideAxisAlone() {
        float[] v = apply(ModelRenderer.rotation(0, 40, new float[9]), 0, 0, 1);
        assertArrayEquals(new float[]{0, 0, 1}, v, 1e-6f);
    }
}
