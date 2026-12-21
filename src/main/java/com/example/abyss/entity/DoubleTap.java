package com.example.abyss.entity;

/** Spots a key pressed twice in quick succession. A third press starts a new pair. */
public final class DoubleTap {

    /** Longest gap between the two presses, in seconds. */
    public static final double WINDOW = 0.3;

    private double lastPress = Double.NEGATIVE_INFINITY;

    /** Records a press at {@code seconds}; true if it completes a double tap. */
    public boolean press(double seconds) {
        boolean twice = seconds - lastPress <= WINDOW;
        lastPress = twice ? Double.NEGATIVE_INFINITY : seconds;
        return twice;
    }
}
