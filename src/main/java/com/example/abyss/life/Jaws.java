package com.example.abyss.life;

/** How The Glutton holds its mouth in somebody's hand at a moment. Whoever holds it moves it; {@link RelicsHeld} shows it. */
public final class Jaws {

    /** How far they are open: 0 shut, 1 as wide as they go. */
    public float open = 0.15f;
    /** How far the head is turned to the side on its haft, and rolled about its own snout; radians. */
    public float turn;
    public float roll;
    /** How far the tongue is out and wagging, 0 to 1, and which way it wags. */
    public float tongue;
    public float wags;
    /** How far down the haft what it swallowed is, 0 to 1; below 0 for nothing. */
    public float gulp = -1;
    /** How big a piece is between its teeth, in blocks to each side; 0 for none. */
    public float chunk;

    /** How it is to be shown next in somebody's hand; null for as it was made. */
    public static Jaws shown;

    public void stops() {
        open = 0.15f;
        turn = roll = tongue = wags = chunk = 0;
        gulp = -1;
    }
}
