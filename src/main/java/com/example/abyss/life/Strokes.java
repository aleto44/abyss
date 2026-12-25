package com.example.abyss.life;

/**
 * Blows that aren't like any other: the whole body's way through them, one row for each moment that matters, and smoothly from one to the next. {@link Swing} asks for
 * the one that fits what is held; it is for a right hand, as everything there.
 */
final class Strokes {

    /**
     * How far round it is ({@link Swing#to}); the hand, to the left, up and ahead; the way the thing in it points; twist, bend, lean, hips, ahead, drop and step; and
     * the other hand.
     */
    private static final int WIDE = 17;

    /** A Far Fist, held back and let go: the feet planted, all of them wound up behind it, the open hand at who is meant; and then hips, shoulder and arm, one after another. */
    static final float[][] PUNCH = {
            {-2.1f, -10.5f, 37, -10, 0.12f, 0.1f, 1, -1.05f, 0.16f, 0.1f, -0.5f, -4.5f, 6.5f, 5, 3, 46, 18},
            {-1.3f, -10.5f, 39, -7, 0.1f, 0.05f, 1, -0.95f, 0.2f, 0.06f, -0.05f, 1, 7, 11, 3.5f, 45.5f, 17},
            {-0.6f, -8, 43, 6.5f, 0.03f, 0, 1, -0.2f, 0.3f, 0, 0.5f, 6, 6, 14, 8, 41, 5},
            {0.1f, -1.5f, 45.5f, 21, 0, 0, 1, 0.75f, 0.36f, -0.06f, 0.62f, 9.5f, 5, 15, 10, 35, -6},
            {0.6f, 0.5f, 45.5f, 21.5f, -0.04f, 0.02f, 1, 0.95f, 0.42f, -0.08f, 0.6f, 11, 5.5f, 15, 10.5f, 33, -9},
            {1.4f, -0.5f, 46, 19, 0, 0.16f, 1, 0.75f, 0.24f, -0.04f, 0.5f, 7, 4, 13, 10, 35, -6},
            {2, -5, 41, 14, 0.05f, 0.1f, 1, 0.2f, 0.1f, 0, 0.2f, 3, 2.5f, 8, 8, 36, 2},
    };

    /** The same without waiting: a jab, that is out there before one sees it begin. */
    static final float[][] JAB = {
            {-1.75f, -9, 39, -3, 0.08f, 0.05f, 1, -0.6f, 0.08f, 0, -0.2f, -1, 3, 2, 4, 45, 13},
            {-0.7f, -6, 42.5f, 8, 0.03f, 0, 1, -0.05f, 0.14f, 0, 0.25f, 4, 3.5f, 6, 7, 43, 6},
            {-0.1f, -2, 45, 21, 0, 0, 1, 0.55f, 0.22f, 0, 0.35f, 6, 3, 8, 8, 40, 0},
            {0.8f, -2, 45, 20, 0, 0.05f, 1, 0.5f, 0.2f, 0, 0.3f, 5, 3, 8, 8, 39, 0},
            {2, -6, 40, 13, 0.05f, 0.1f, 1, 0.1f, 0.06f, 0, 0.1f, 2, 1.5f, 4, 8, 36, 4},
    };

    /** What hangs on a chain and has been swung round is let go: both hands go round after it, and then the whole of them does. */
    static final float[][] SLING = {
            {-2.1f, -10, 46, -6, -0.8f, 0.1f, -0.6f, -0.95f, -0.12f, -0.1f, -0.4f, -2, 5, 2, -4, 45, 3},
            {-1.1f, -12, 46, 6, -0.9f, 0.1f, 0.35f, -0.4f, -0.04f, -0.08f, 0, 2, 6, 8, -3, 44, 13},
            {-0.35f, -5, 47, 19, -0.15f, 0.15f, 1, 0.3f, 0.2f, 0, 0.3f, 7, 6, 13, 1, 45, 17},
            {0.5f, 2.5f, 46, 20.5f, 0.2f, 0.1f, 1, 0.8f, 0.55f, 0.06f, 0.5f, 12, 7, 16, 6.5f, 43, 17},
            {1.4f, 3, 43, 20, 0.2f, 0, 1, 0.8f, 0.6f, 0.06f, 0.5f, 12, 7, 16, 7, 41, 16},
            {2, -2, 39, 15, 0.1f, 0.1f, 1, 0.3f, 0.3f, 0, 0.2f, 6, 4, 9, 8, 36, 5},
    };

    /** A harpoon thrown as far as it goes: laid right back behind it, over the front leg, and down after it. */
    static final float[][] JAVELIN = {
            {-2.1f, -12, 50, -12, 0.12f, 0.16f, 1, -1.1f, -0.3f, 0.1f, -0.5f, -5.5f, 5, 4, 5, 50, 16},
            {-1.25f, -12.5f, 51.5f, -10, 0.1f, 0.14f, 1, -1, -0.26f, 0.08f, -0.05f, 1, 6, 13, 6, 48, 14},
            {-0.6f, -9, 57, 2, 0.04f, 0.1f, 1, -0.2f, 0, 0, 0.42f, 7, 5, 15, 9, 41, 4},
            {-0.15f, -4, 54, 16, 0, -0.05f, 1, 0.5f, 0.36f, -0.06f, 0.58f, 10, 5, 16, 10, 37, -5},
            {0.7f, 4, 38, 15, 0.2f, -0.7f, 0.75f, 0.95f, 0.72f, -0.08f, 0.6f, 13, 6, 17, 10, 34, -10},
            {1.4f, 4, 33, 12, 0.2f, -0.8f, 0.6f, 0.8f, 0.66f, -0.05f, 0.5f, 11, 5.5f, 16, 9.5f, 34, -8},
            {2, -4, 32, 10, 0.1f, -0.4f, 0.9f, 0.25f, 0.28f, 0, 0.2f, 5, 3, 9, 8.5f, 34, 0},
    };

    /** A Crescent, thrown as a discus is: low and wound right round behind them, and let go on the way past. */
    static final float[][] DISCUS = {
            {-2.1f, -11, 39, -12, -0.7f, -0.1f, -0.7f, -1.2f, 0.24f, -0.12f, -0.55f, -3, 8.5f, 1, -1, 44, 15},
            {-1.2f, -14, 40, -3, -1, 0, 0, -0.75f, 0.2f, -0.14f, -0.1f, 0, 8, 7, 4, 43, 14},
            {-0.5f, -12, 43, 12, -0.6f, 0.05f, 0.8f, -0.05f, 0.14f, -0.08f, 0.3f, 4, 5, 10, 9, 41, 5},
            {-0.1f, -4, 45, 20, 0.1f, 0.08f, 1, 0.45f, 0.12f, 0, 0.5f, 6, 3, 11, 11, 40, -3},
            {0.7f, 9, 49, 11, 1, 0.2f, 0.2f, 1.05f, 0.06f, 0.1f, 0.6f, 6, 2, 11, 12, 37, -9},
            {1.4f, 11, 50, 4, 0.9f, 0.3f, -0.4f, 1.15f, 0.04f, 0.1f, 0.55f, 5, 2, 10, 12, 36, -10},
            {2, 2, 43, 11, 0.6f, 0.2f, 0.7f, 0.4f, 0.04f, 0.03f, 0.2f, 2, 1.5f, 5, 9.5f, 36, 0},
    };

    /** A hammer brought down as if to drive the ground in: up on their toes under it, and then down on bent knees after it. */
    static final float[][] POUND = {
            {-2.1f, -3.5f, 60, -3, 0, 0.75f, -0.66f, -0.12f, -0.42f, 0, -0.1f, -3.5f, -0.5f, 2, 5, 57, -1},
            {-1.4f, -2.5f, 62, 6, 0, 0.98f, 0.17f, -0.05f, -0.2f, 0, 0, 0, 0, 7, 5, 59, 7},
            {-0.6f, -1.5f, 54, 13, 0, 0.56f, 0.83f, 0, 0.36f, 0, 0.02f, 4, 4, 11, 5, 51, 14},
            {0.1f, -1.5f, 46, 16, 0, -0.1f, 1, 0, 0.74f, 0, 0.04f, 7, 8, 13, 5, 43, 17},
            {0.45f, -1.5f, 44, 16, 0, -0.44f, 0.9f, 0, 0.92f, 0, 0.05f, 8, 11, 14, 5, 40, 18},
            {2, -1.5f, 44, 16, 0, -0.3f, 0.95f, 0, 0.8f, 0, 0.05f, 6, 9, 13, 5, 40, 18},
    };

    /** Where {@link #POUND} ends: its head is on the ground there. */
    static final float GROUND = 0.45f;

    private Strokes() {
    }

    /**
     * Fills in how it is so far round.
     *
     * @param over below 0 for a blow that goes the other way: from across them, out to their right
     */
    static void at(float[][] rows, float round, float over, float[] p) {
        int i = 0;
        while (i < rows.length - 2 && round > rows[i + 1][0]) {
            i++;
        }
        float[] a = rows[Math.max(0, i - 1)];
        float[] b = rows[i];
        float[] c = rows[i + 1];
        float[] d = rows[Math.min(rows.length - 1, i + 2)];
        float w = c[0] - b[0];
        float u = Math.clamp((round - b[0]) / w, 0f, 1f);
        float u2 = u * u;
        float u3 = u2 * u;
        float[] at = new float[WIDE];
        for (int k = 1; k < WIDE; k++) {
            // Through all of them without a corner.
            float in = (c[k] - a[k]) / (c[0] - a[0]) * w;
            float out = (d[k] - b[k]) / (d[0] - b[0]) * w;
            at[k] = (2 * u3 - 3 * u2 + 1) * b[k] + (u3 - 2 * u2 + u) * in + (3 * u2 - 2 * u3) * c[k] + (u3 - u2) * out;
        }
        System.arraycopy(at, 1, p, Swing.HAND, 6);
        // Its back is up, or towards them where it stands on end.
        p[Swing.SPINE] = 0;
        p[Swing.SPINE + 1] = Math.max(0.05f, Math.abs(at[6]));
        p[Swing.SPINE + 2] = at[5] * -Math.signum(at[6] == 0 ? 1 : at[6]);
        System.arraycopy(at, 7, p, Swing.TWIST, 7);
        System.arraycopy(at, 14, p, Swing.OTHER, 3);
        if (over < 0) {
            // The arm begins across the chest, where it doesn't get so far behind them, and ends out at its own side.
            p[Swing.HAND] = -p[Swing.HAND] * 0.75f - 2;
            p[Swing.HAND + 2] = Math.max(p[Swing.HAND + 2], 7);
            for (int k : new int[]{Swing.BLADE, Swing.TWIST, Swing.LEAN, Swing.HIPS}) {
                p[k] = -p[k];
            }
            p[Swing.OTHER] = Math.max(6, p[Swing.OTHER]);
        }
    }
}
