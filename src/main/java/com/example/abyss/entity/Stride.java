package com.example.abyss.entity;

/** How far a stride takes a body: two steps, left and right. Everybody's are alike, the player's and the townspeople's. */
public final class Stride {

    private Stride() {
    }

    /**
     * Blocks for a whole stride of somebody of the usual height. The faster they go the longer their strides: whoever took only quicker ones
     * would patter, whoever took only longer ones would leap.
     *
     * @param speed blocks a second
     */
    public static float length(float speed) {
        float v = Math.min(speed, 9);
        return Math.max(0.8f, 0.6f + 0.52f * v - 0.016f * v * v);
    }
}
