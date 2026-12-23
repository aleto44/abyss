package com.example.abyss.sound;

/** What plays the sounds the {@link Mixer} has picked: the speakers, or in a test something that keeps count. Main thread only. */
interface SoundOut {

    /** Starts a sound, silent until it is {@link #set}, and returns a number for it; below 0 if it can't be played now. */
    int start(Sound sound);

    /**
     * How one that plays sounds from now on.
     *
     * @param gain  0 to 1
     * @param pitch 1 for as it was made
     * @param x     the way to it from the ears, in the world's directions; all 0 for all round
     * @param dull  how much of its high notes is gone, 0 to 1
     * @param echo  how much of it comes back from the walls, 0 to 1
     */
    void set(int playing, float gain, float pitch, float x, float y, float z, float dull, float echo);

    /** Whether it still plays: one that happens once is over at some time. */
    boolean plays(int playing);

    void stop(int playing);

    /** Which way the ears are turned: forward and up. */
    void face(float fx, float fy, float fz, float ux, float uy, float uz);

    /** Once a frame, after everything is set. */
    default void frame() {
    }

    /** Lets nothing through from now on, though all of it is played. */
    default void silence() {
    }

    default void dispose() {
    }
}
