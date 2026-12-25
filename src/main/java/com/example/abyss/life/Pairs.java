package com.example.abyss.life;

import com.example.abyss.item.Kind;

/**
 * What grows where two augments that have an affinity meet, once both have grown in far enough. Only looks: none of it does anything, but that somebody's
 * passenger holds a thing in its small hand. What is part of the body is in {@link PairsLooks}, what moves by itself in {@link PairsMotes}.
 */
final class Pairs {

    private Pairs() {
    }

    /** Puts them on the joints of a figure that is being made, over the augments themselves and before what is worn. */
    static void over(Sculpt q, Outfit o, int coat, int scarf, boolean near) {
        new PairsLooks(q, o, coat, scarf, near).all();
    }

    /** What of them never keeps still: tiny cubes that rise, circle, flicker; each frame anew, from the time alone. */
    static void motes(Stage stage, Look look, Affine[] at, Extras.Doing doing, int lod, float x, float y, float z, float open) {
        PairsMotes.show(stage, look, at, doing, lod, x, y, z, open);
    }

    /** How grown both have to be for a pair to begin. */
    private static final float FROM = 0.35f;

    /** How far a pair has come, from 0 when it begins to show to 1 when both have grown in; below 0 while there is none. */
    static float come(Outfit o, Kind a, Kind b) {
        float j = Delver.joined(o.grown(a), o.grown(b));
        return j > 0 ? (j - FROM) / (1 - FROM) : -1;
    }

    /** How far something is that begins at a time and takes so long, 0 to 1. */
    static float since(float t, float when, float takes) {
        return Math.clamp((t - when) / takes, 0f, 1f);
    }

    /** Whether what they wear takes in everything behind and beside their neck. */
    static boolean wrapped(Outfit o) {
        return o.body == Kind.GREATCOAT || o.body == Kind.ROBE || o.body == Kind.MANTLE || o.body == Kind.CAPE;
    }

    /** How wide the hole is through a hollow chest. */
    static float hole(Outfit o) {
        return 1.1f + 2.8f * o.grown(Kind.HOLLOW_CHEST);
    }

    /** The passenger's small arms: from its shoulders up to the helmet, and up to where it holds something. */
    static final float[][] STEERS = {{8.2f, 47.6f, 2}, {6.8f, 50.4f, 4.6f}, {5.6f, 54.2f, 3}}, HOLDS = {{9.6f, 47.6f, 1.6f}, {12.6f, 50, 3.6f}, {12.4f, 57, 5}};

    /** Where the hand of an arm is that has grown so far along its way. */
    static float[] hand(float[][] way, float how) {
        float left = how * (way.length - 1);
        int i = Math.min(way.length - 2, (int) left);
        float f = left - i;
        float[] p = new float[3];
        for (int k = 0; k < 3; k++) {
            p[k] = way[i][k] + (way[i + 1][k] - way[i][k]) * f;
        }
        return p;
    }

    /** How far those arms have grown. */
    static float arms(float t) {
        return 0.3f + 0.7f * since(t, 0, 0.7f);
    }

    /**
     * One of the quills as {@link Delver} lays them: its joint, its root and its point. Null if it hasn't come yet.
     *
     * @param s 1 for the left arm, -1 for the right, with 16 each; 0 for the 13 on the back
     */
    static float[] quill(int i, int s, float g) {
        float when = s == 0 ? 0.3f + i * 0.045f : 0.1f + i * 0.045f;
        if (g < when) {
            return null;
        }
        float how = Math.min(1, (g - when) * 3 + 0.35f);
        if (s == 0) {
            float x = -4.6f + 9.2f * Sculpt.hash(i, 21, 5);
            float y = 37 + 8 * Sculpt.hash(i, 22, 5);
            return new float[]{Look.PACK, x, y, -8, x * 1.35f, y + 4.6f * how, -8 - 5.4f * how};
        }
        float a = Sculpt.hash(i, 11, s);
        float b = Sculpt.hash(i, 12, s);
        if (i % 2 == 0) {
            float x = s * (6.4f + a * 2.4f);
            float z = -2.6f + b * 3.4f;
            return new float[]{s > 0 ? Look.SHOULDER_L : Look.SHOULDER_R, x, 45, z, x + s * (1 + a * 2.4f) * how, 45 + (5.6f + b * 2.6f) * how, z - (3.4f + a * 2) * how};
        }
        return new float[]{s > 0 ? Look.ELBOW_L : Look.ELBOW_R, s * 9.2f, 26 + 7.5f * a, -0.2f - b, s * (11 + b * 1.6f), 26 + 7.5f * a + 4.2f * how,
                -1.4f - (3.4f + b * 2) * how};
    }
}
