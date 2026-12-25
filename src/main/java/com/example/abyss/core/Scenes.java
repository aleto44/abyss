package com.example.abyss.core;

import com.example.abyss.core.ViewCapture.View;

/** Sets something up for a picture of it. */
interface Scenes {

    /** Where to look from while the place loads. */
    View approach(View v);

    /** Does it, once the place is there, and says where to look from. */
    View play(View v);

    /** Whether the picture that is set up is seen from behind the player. */
    boolean behind();

    /** Where whoever plays stands (x, y, z, yaw, pitch) if the picture is taken from somewhere else, by nobody; or null. */
    default double[] films() {
        return null;
    }

    /** Whoever plays has been put there: they are to be as they were again. */
    default void again() {
    }
}
