package com.example.abyss.life;

import com.example.abyss.life.Sculpt.Paint;

import static com.example.abyss.life.Sculpt.disc;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/**
 * The blood relics delvers are made again in ({@code docs/game/modes_and_death.md}), as the design workshop drew them: the town's, a pool of
 * blood in a stone ring with ribs over it, as high as whoever steps out of it.
 */
public final class Relic {

    private static final int STONE = 0x8b8476, STONE2 = 0x6f695e, BASE = 0x57524a, BLOOD = 0x8c1420, GLOWS = glow(0xff3a44, 0.75f);
    /** What grows in the pool starts here: so many units over the ground. */
    public static final float POOL = 1;

    private static Figure big;
    /** The one that is carried: asleep, on its way, and rooted. */
    public static final int STEPS = 8;
    private static final Figure[] SMALL = new Figure[STEPS + 1];

    private Relic() {
    }

    /** Makes them all, so that no frame has to. */
    static void all() {
        big();
        for (int i = 0; i <= STEPS; i++) {
            small(i);
        }
    }

    public static synchronized Figure big() {
        if (big == null) {
            Sculpt q = new Sculpt();
            q.joint(0, 0, 0);
            q.put(disc(0, 0, 17, -3, 0), BASE);
            q.put(disc(0, 0, 15.4f, 0, 2).where((x, y, z) -> Math.hypot(x, z) > 10.6), (x, y, z) -> Math.floorMod((int) Math.floor((Math.atan2(z, x) + 4) * 5), 2) == 0 ? BASE : STONE2);
            q.put(disc(0, 0, 10.6f, 0, POOL), (x, y, z) -> noise(x * 0.4f, 1, z * 0.4f) > 0.52f ? GLOWS : BLOOD);
            ribs(q, new float[][]{{14.4f, 1}, {18, 14}, {17.4f, 32}, {12.6f, 49}, {6.6f, 60}}, 2.3f, 0.8f, true);
            big = q.finish(Look.CUBE);
        }
        return big;
    }

    /** The one that is carried, so far rooted: 0 asleep in a bag, {@link #STEPS} grown fast to the ground and glowing. */
    public static synchronized Figure small(int step) {
        if (SMALL[step] == null) {
            Sculpt q = new Sculpt();
            q.joint(0, 0, 0);
            small(q, step);
            SMALL[step] = q.finish(Look.CUBE);
        }
        return SMALL[step];
    }

    static void small(Sculpt q, int step) {
        float far = (float) step / STEPS;
        q.put(disc(0, 0, 7.4f, 0, 2), BASE);
        float full = 3 + 13 * far; // how high it glows
        Paint blood = (x, y, z) -> step > 0 && y < full && noise(x * 0.5f, y * 0.5f, z * 0.5f) > 0.62f - 0.3f * far ? GLOWS : BLOOD;
        q.put(rod(0, 5, 0, 0, 14, 0, 3), blood);
        ribs(q, new float[][]{{6.4f, 1}, {8.4f, 8}, {7, 15}, {2.4f, 21}}, 1.6f, 0.9f, step == STEPS);
        q.put(disc(0, 0, 8.6f, 9, 11).where((x, y, z) -> Math.hypot(x, z) > 6.9), Look.LEATHER);
        // Its legs, out over the ground and into it.
        for (int i = 0; step > 0 && i < 9; i++) {
            float a = i * 0.698f + 0.2f;
            float bend = 0.5f * (float) Math.sin(i * 2.3f);
            float long_ = (8 + noise(i * 7.3f, 3, 3) * 6) * far;
            float[] p = {(float) Math.cos(a) * 6.4f, 1.2f, (float) Math.sin(a) * 6.4f};
            for (int j = 1; j <= 4; j++) {
                float r = 6.4f + long_ * j / 4;
                float b = a + bend * j / 4 * 0.6f;
                float[] n = {(float) Math.cos(b) * r, 0.9f - j * 0.25f, (float) Math.sin(b) * r};
                q.put(rod(p[0], p[1], p[2], n[0], n[1], n[2], 1.4f - j * 0.18f, 1.25f - j * 0.18f), j % 2 == 0 ? STONE2 : STONE);
                if (far > 0.8f || j < 4 * far) {
                    q.put(rod(p[0], p[1] + 0.9f, p[2], n[0], n[1] + 0.8f, n[2], 0.45f), GLOWS);
                }
                p = n;
            }
        }
    }

    /** Six ribs round the middle, each through points so far out and up, with a vein of blood down the inside. */
    private static void ribs(Sculpt q, float[][] at, float from, float to, boolean awake) {
        Paint bone = (x, y, z) -> Math.floorMod((int) Math.floor(y * 0.55f), 3) == 0 ? STONE2 : STONE;
        int n = at.length - 1;
        for (int i = 0; i < 6; i++) {
            double a = i / 6.0 * 2 * Math.PI + 0.52;
            float c = (float) Math.cos(a);
            float s = (float) Math.sin(a);
            for (int k = 0; k < n; k++) {
                float ra = from + (to - from) * k / n;
                float rb = from + (to - from) * (k + 1) / n;
                float[] p = at[k];
                float[] r = at[k + 1];
                q.put(rod(c * p[0], p[1], s * p[0], c * r[0], r[1], s * r[0], ra, rb), bone);
                q.put(rod(c * (p[0] - ra * 0.8f), p[1], s * (p[0] - ra * 0.8f), c * (r[0] - rb * 0.8f), r[1], s * (r[0] - rb * 0.8f), 0.5f), awake ? GLOWS : BLOOD);
            }
        }
    }
}
