package com.example.abyss.life;

/** What every delver is given, with nobody in it: the helmet, as it is handed to somebody, stands about or comes down over one's eyes; and the bag. */
public final class Helmet {

    /** Its lowest and highest, from what it stands on, and half its width, in units ({@link Look#UNIT}). */
    public static final float TALL = 12.4f, WIDE = 5.7f;
    /** How far the eyes of whoever wears it are over its underside, in units. */
    public static final float EYES = 6.2f;
    /** Within it the cubes are this much finer than everybody's bodies are made of. */
    private static final int FINER = 7;
    private static Figure one;
    private static Figure within;
    private static Figure bag;

    private Helmet() {
    }

    /** Works all of them out, which takes too long for whoever draws. */
    static void all() {
        figure();
        bag();
        within();
    }

    /** In cubes as large as those of everybody's bodies. */
    public static synchronized Figure figure() {
        return one == null ? one = figure(Look.CUBE) : one;
    }

    /** Its joint is in the middle of its underside, and it looks along +z. */
    public static Figure figure(float cube) {
        return Delver.helmet(cube);
    }

    /** Its colours with nobody in it: its lights are out. */
    public static int[] dark(Figure f) {
        return Delver.dark(f);
    }

    /** What whoever has it on sees of it, on the same joint and looking the same way. */
    public static synchronized Figure within() {
        return within == null ? within = Delver.within(Look.CUBE / FINER) : within;
    }

    /** The bag, standing by itself. */
    public static synchronized Figure bag() {
        return bag == null ? bag = Delver.bag(Look.CUBE) : bag;
    }
}
