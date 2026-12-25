package com.example.abyss.mob;

import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;
import static com.example.abyss.mob.Anatomy.mott;
import static com.example.abyss.mob.Anatomy.vein;
import static com.example.abyss.mob.Inks.*;

import com.example.abyss.life.Hide;
import com.example.abyss.life.Sculpt.Paint;
import com.example.abyss.mob.Anatomy.Draft;

/** The bodies of what lives in the Boiler, after the drawings of the design workshop. */
final class BoilerBodies {

    private BoilerBodies() {
    }

    // The vent worms: a small vent with four chimneys, and round it tubes with a plume in each. Sixteen units are a block.
    static final int MOUND = 0, TUBES = 1, RINGS = 6;
    /** The chimneys: where each is, how high and how thick. */
    static final float[][] CHIMNEYS = {{-10, -8, 78, 8}, {8, -12, 58, 7}, {16, 4, 40, 6}, {-14, 10, 30, 6}};

    /** How high the mound is there, in its units. */
    static float mound(float x, float z) {
        float e = 1 - x * x / (52 * 52f) - z * z / (46 * 46f);
        return e <= 0.15f ? Float.NaN : -6 + 16 * (float) Math.sqrt(e);
    }

    static Anatomy ventworms() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.TRUNK, Hide.SHELL, 0, 0, 0);
        for (int k = 0; k < RINGS; k++) {
            int tube = d.joint(MOUND, Hurtable.LEGS + k, Hide.HORN, (float) Math.cos(k * Math.PI / 3) * 28, 4, (float) Math.sin(k * Math.PI / 3) * 26);
            d.joint(tube, Hurtable.LEGS + k, Hide.FLESH, (float) Math.cos(k * Math.PI / 3) * 28, 20, (float) Math.sin(k * Math.PI / 3) * 26);
        }
        Paint rock = (x, y, z) -> {
            float n = noise(x * 0.15f, y * 0.12f, z * 0.15f);
            return n > 0.68f ? MINERAL : n > 0.4f ? BASALT : BASALT2;
        };
        d.on(MOUND).put(field(-52, -8, -46, 52, 11, 46, (x, y, z) -> x * x / (52 * 52) + (y + 6) * (y + 6) / 256 + z * z / (46 * 46) < 1), rock);
        for (float[] c : CHIMNEYS) {
            float[] p = {c[0], 0, c[1]};
            for (int i = 1; i < 7; i++) {
                float[] n = {c[0] + (float) Math.sin(i * 1.4 + c[0]) * 3, c[2] * i / 6, c[1] + (float) Math.cos(i + c[0]) * 2};
                d.put(rod(p[0], p[1], p[2], n[0], n[1], n[2], c[3] * (1.3f - i * 0.09f) + i % 2 * 1.4f, c[3] * (1.25f - i * 0.09f)), rock);
                p = n;
            }
            d.put(ball(p[0], p[1] + c[3] * 0.6f, p[2], c[3] * 0.55f), glow(LAVA, 0.5f));
        }
        for (int i = 0; i < 72; i++) {
            double a = (i % RINGS + hash(i, 1, 7) - 0.5) * Math.PI / 3;
            float r = 22 + hash(i, 2, 7) * 22;
            float x = (float) Math.cos(a) * r;
            float z = (float) Math.sin(a) * r * 0.9f;
            float h = 12 + hash(i, 3, 7) * 26 * (1 - r / 64);
            float tx = x + (hash(i, 4, 7) - 0.5f) * 8;
            float tz = z + (hash(i, 5, 7) - 0.5f) * 8;
            d.on(TUBES + i % RINGS * 2).put(rod(x, 0, z, tx, h, tz, 1.5f, 1.8f), WORM).put(ball(tx, h + 0.8f, tz, 1.4f), DARK);
            d.on(TUBES + i % RINGS * 2 + 1).put(egg(tx, h + 3.6f, tz, 1.7f, 3.8f, 1.7f), i % 3 != 0 ? PLUME : RED2);
        }
        return d.done(0.85f);
    }

    // The glass crab.
    static final int CRAB = 0, CRAB_EYES = 1, CRAB_LEG = 2, CLAW = 8, GLASS_COAT = 10;

    static Anatomy crab() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.TRUNK, Hide.SHELL, 0, 9, 0);
        d.joint(CRAB, Hurtable.HEAD, Hide.HORN, 0, 11, 10);
        for (int i = 0; i < 6; i++) {
            int s = i % 2 == 0 ? 1 : -1;
            d.joint(CRAB, Hurtable.LEGS + i, Hide.HORN, s * 11, 8, 4 - i / 2 * 6);
        }
        for (int s = 1; s >= -1; s -= 2) {
            d.joint(CRAB, Hurtable.LEGS + (s > 0 ? 6 : 7), Hide.SHELL, s * 10, 8, 9);
        }
        d.joint(CRAB, Hurtable.TRUNK, Hide.SHELL, 0, 11, 0);
        Paint shell = mott(RUST, MAROON, 0.3f);
        d.on(CRAB).put(egg(0, 9, 2, 13, 5.4f, 10), (x, y, z) -> vein(x, y, z, 0.2f, 0.5f) ? glow(LAVA, 0.35f) : shell.at(x, y, z));
        d.on(GLASS_COAT);
        for (int i = 0; i < 26; i++) {
            double a = hash(i, 1, 1) * 6.28;
            float r = hash(i, 2, 1) * 11;
            float x = (float) Math.cos(a) * r;
            float z = -2 + (float) Math.sin(a) * r * 0.8f;
            float h = 22 - r * 0.95f + hash(i, 3, 1) * 7;
            int c = i % 2 == 0 ? OBS2 : OBS;
            d.put(rod(x, 9, z, x * 1.5f, h, z * 1.5f - 1, 3.4f - r * 0.1f, 0.5f), (p, y, s) -> hash((int) Math.floor(p) >> 1, (int) Math.floor(y) >> 2, (int) Math.floor(s) >> 1) < 0.2f ? ICEGLASS : c);
        }
        d.on(CRAB_EYES);
        for (int s = -1; s <= 1; s += 2) {
            d.put(rod(s * 4, 11, 11, s * 4.6f, 16, 14, 0.8f), RUST).put(ball(s * 4.7f, 17, 14.4f, 1.4f), glow(LAMPRED, 0.4f));
        }
        for (int i = 0; i < 6; i++) {
            int s = i % 2 == 0 ? 1 : -1;
            int k = i / 2;
            d.on(CRAB_LEG + i).tube(2, 0.9f, RUST, s * 11, 8, 4 - k * 6, s * 21, 14 - k, 5 - k * 8, s * 27, 1, 7 - k * 10);
        }
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            d.on(CLAW + i).tube(2.6f, 3.4f, RUST, s * 10, 8, 9, s * 18, 9, 16, s * 13, 8, 25);
            d.put(rod(s * 12, 9.6f, 27, s * 6, 10.4f, 33, 3.2f, 0.8f), OBS2).put(rod(s * 12, 5.6f, 27, s * 7, 5.2f, 32, 2.2f, 0.7f), OBS2);
        }
        return d.done(0.7f);
    }

    // The kettleback: three blocks are sixteen units.
    static final int BOILER = 0, KETTLE_NECK = 1, KETTLE_HEAD = 2, KETTLE_TAIL = 3, KETTLE_LEG = 4, CHIMNEY = 16;
    static final int FLUES = 7;
    static final float[][] KETTLE_FEET = {{31, 1, 28}, {-31, 1, 28}, {31, 1, 4}, {-31, 1, 4}, {31, 1, -20}, {-31, 1, -20}};

    /** Where the steam comes out of one of its chimneys. */
    static float[] flue(int i) {
        float z = (i - 3) * 11;
        return new float[]{0, 34 + 24 * (float) Math.sqrt(Math.max(0, 1 - z / 42 * (z / 42))) + 12, z - 1};
    }

    static Anatomy kettle() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.TRUNK, Hide.SHELL, 0, 30, 0);
        d.joint(BOILER, Hurtable.HEAD, Hide.SHELL, 0, 29, 38);
        d.joint(KETTLE_NECK, Hurtable.HEAD, Hide.SHELL, 0, 23, 56);
        d.joint(BOILER, Hurtable.TAIL, Hide.SHELL, 0, 28, -40);
        for (int k = 0; k < 6; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            float z = 24 - k / 2 * 24;
            int up = d.joint(BOILER, Hurtable.LEGS + k, Hide.SHELL, s * 18, 24, z);
            d.joint(up, Hurtable.LEGS + k, Hide.SHELL, s * 30, 20, z + 3);
        }
        d.joint(BOILER, Hurtable.TRUNK, Hide.SHELL, 0, 44, 0);
        Paint skin = (x, y, z) -> {
            float n = noise(x * 0.14f, y * 0.14f, z * 0.14f);
            return n > 0.66f ? RUST : n > 0.35f ? BASALT : BASALT2;
        };
        d.on(BOILER).put(egg(0, 34, 0, 27, 24, 42), (x, y, z) -> y < 44 && y > 24 && Math.floorMod((int) Math.floor((z + 60) / 7), 2) == 0 && vein(x, y, z, 0.1f, 0.6f) && Math.hypot(Math.hypot(x / 27, (y - 34) / 24), z / 42) > 0.94
                ? glow(LAVA, 0.4f) : skin.at(x, y, z));
        d.on(CHIMNEY);
        for (int i = 0; i < FLUES; i++) {
            float[] f = flue(i);
            float h = f[1] - 12;
            float z = f[2] + 1;
            int k = Math.abs(i - 3);
            d.put(rod(0, h - 3, z, 0, h + 6, z - 1, 7.4f - k * 0.8f, 4.6f - k * 0.4f), OBS2).cut(rod(0, h + 5, z - 1, 0, h + 13, z - 1, 3 - k * 0.3f)).put(ball(0, h + 4.4f, z - 1, 2.8f - k * 0.3f), DARK);
            d.put(egg(0, h + 10.6f, z - 7, 5, 1.4f, 5.4f), OBS);
            for (int s = -1; s <= 1; s += 2) {
                d.put(rod(s * 8, h - 2, z, s * 13, h + 3, z - 3, 3, 0.8f), OBS2);
            }
        }
        d.on(KETTLE_NECK).put(rod(0, 30, 36, 0, 24, 52, 17, 12), (x, y, z) -> Math.floorMod((int) Math.floor(z / 3), 2) == 1 ? RUST : BASALT);
        d.on(KETTLE_HEAD).put(egg(0, 22, 62, 13, 10, 12), skin).put(rod(0, 17, 70, 0, 13, 78, 7, 4.4f), OBS2).put(ball(0, 12.4f, 81, 2.8f), DARK);
        for (int s = -1; s <= 1; s += 2) {
            d.put(ball(s * 10.4f, 27, 67, 1.9f), glow(EYEGLOW2, 0.4f)).put(rod(s * 7, 30, 62, s * 12, 38, 58, 2.4f, 0.7f), OBS2);
        }
        d.on(KETTLE_TAIL).put(rod(0, 30, -40, 0, 12, -66, 10, 2.4f), skin);
        for (int k = 0; k < 6; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            float z = 24 - k / 2 * 24;
            d.on(KETTLE_LEG + k * 2).put(rod(s * 18, 24, z, s * 30, 20, z + 3, 9, 7.8f), skin);
            d.on(KETTLE_LEG + k * 2 + 1).put(rod(s * 30, 20, z + 3, s * 31, 5, z + 4, 7.8f, 6.6f), skin).put(field(s * 31 - 8, 0, z - 4, s * 31 + 8, 7, z + 16, (x, y, w) ->
                    (x - s * 31) * (x - s * 31) / 64 + (y - 2) * (y - 2) / 25 + (w - z - 6) * (w - z - 6) / 100 < 1), OBS);
        }
        return d.done(0.7f);
    }
}
