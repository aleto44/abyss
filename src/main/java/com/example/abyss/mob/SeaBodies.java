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

/** The bodies of what lives in Oceania and climbs the Drain to it, after the drawings of the design workshop. */
final class SeaBodies {

    private SeaBodies() {
    }

    private static int wood(float x, float y, float z) {
        return noise(x * 0.3f, y * 0.06f, z * 0.3f) > 0.5f ? TRUNK : BARK;
    }

    // The logback: a turtle with wrecked logs and saplings on its shell. Eight of its units are a block; the water stands at 4.
    static final int SHELLED = 0, LOG_HEAD = 1, FLIPPER = 2, LOG_TAIL = 6;
    static final float LOG_WATER = 4;

    /** How high its shell is over a place on it, in its units; or none. */
    static float shell(float x, float z) {
        float e = 1 - x * x / (62 * 62f) - z * z / (82 * 82f);
        return e <= 0.02f ? Float.NaN : 14 + 30 * (float) Math.sqrt(e) + 5;
    }

    static Anatomy logback() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.TRUNK, Hide.SHELL, 0, 14, 0);
        d.joint(SHELLED, Hurtable.HEAD, Hide.THICK, 0, 16, 78);
        for (int k = 0; k < 4; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            d.joint(SHELLED, Hurtable.LEGS + k, Hide.THICK, s * 47, k < 2 ? 7 : 6, k < 2 ? 42 : -50);
        }
        d.joint(SHELLED, Hurtable.TAIL, Hide.THICK, 0, 8, -78);
        Paint shell = (x, y, z) -> vein(x, y, z, 0.05f, 0.7f) ? FUR_B : mott(HIDE2, FUR_B, 0.12f, 0.36f).at(x, y, z);
        d.on(SHELLED).put(field(-63, 4, -83, 63, 46, 83, (x, y, z) -> x * x / (62 * 62) + (y - 14) * (y - 14) / 900 + z * z / (82 * 82) < 1), shell);
        for (int i = 0; i < 13; i++) {
            float x = -50 + i * 8.4f;
            float h = (float) Math.sqrt(Math.max(0, 1 - x / 62 * (x / 62)));
            float l = 76 * h * (0.84f + hash(i, 1, 1) * 0.2f);
            float z0 = (hash(i, 2, 1) - 0.5f) * 12;
            for (int k = 0; k < 8; k++) {
                float a = -l + k / 8f * 2 * l;
                float b = -l + (k + 1) / 8f * 2 * l;
                d.put(rod(x, ridge(x, a), a + z0, x + 0.6f, ridge(x, b), b + z0, 4.3f, 4.1f), (p, y, z) -> y > ridge(x, z) + 1.6f && noise(p * 0.12f, 1, z * 0.12f) > 0.42f
                        ? noise(p * 0.3f, 2, z * 0.3f) > 0.5f ? MOSS_A : MOSS_B : wood(z, p, y));
            }
        }
        float[][] trees = {{-18, -20, 26}, {22, 14, 32}, {4, -44, 20}, {-6, 30, 18}};
        for (float[] t : trees) {
            d.put(rod(t[0], 42, t[1], t[0] + 2, 46 + t[2], t[1], 1.8f, 1.1f), TRUNK).put(egg(t[0] + 2, 49 + t[2], t[1], 10, 6, 10), mott(LEAF_A, LEAF_B, 0.3f));
        }
        Paint skin = mott(Inks.HIDE, HIDE2, 0.2f);
        d.on(LOG_HEAD).put(rod(0, 14, 76, 0, 20, 100, 13, 10), skin).put(egg(0, 22, 112, 12, 10, 15), skin).put(rod(0, 20, 124, 0, 16, 129, 5, 2), HORN);
        for (int s = -1; s <= 1; s += 2) {
            d.put(ball(s * 9.6f, 27, 115, 2.2f), EYE);
        }
        for (int k = 0; k < 4; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            d.on(FLIPPER + k).put(k < 2 ? egg(s * 72, 6, 44, 30, 4, 14) : egg(s * 62, 5, -52, 20, 3.6f, 11), mott(HIDE2, Inks.HIDE, 0.16f, 0.4f));
        }
        d.on(LOG_TAIL).put(rod(0, 8, -80, 0, 5, -98, 7, 2), HIDE2);
        return d.done(1);
    }

    private static float ridge(float x, float z) {
        return 14 + 30 * (float) Math.sqrt(Math.max(0.02, 1 - x / 62 * (x / 62) - z / 82 * (z / 82))) + 2.4f;
    }

    // The leafwhale: eight units a block, looking along z, with its mouth in two halves; and the drift of leaves it feeds under, which is a piece of its own.
    static final int WHALE_BODY = 0, LIP = 1, WHALE_FIN = 3, WHALE_TAIL = 5, WHALE_TAILS = 3, DRIFT = 8;
    static final float WHALE_AXIS = 34;

    private static float girth(float z) {
        float t = Math.clamp((42 - z) / 108, 0, 1);
        return 18 * (float) Math.pow(1 - t + 0.04, 0.8);
    }

    static Anatomy leafwhale() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.TRUNK, Hide.THICK, 0, WHALE_AXIS, 10);
        d.joint(WHALE_BODY, Hurtable.HEAD, Hide.THICK, 0, 40, 26);
        d.joint(WHALE_BODY, Hurtable.HEAD, Hide.THICK, 0, 27, 26);
        for (int s = 1; s >= -1; s -= 2) {
            d.joint(WHALE_BODY, Hurtable.LEGS + (s > 0 ? 0 : 1), Hide.THICK, s * 14, 29, 20);
        }
        for (int i = 0; i < WHALE_TAILS; i++) {
            d.joint(i == 0 ? WHALE_BODY : WHALE_TAIL + i - 1, Hurtable.TAIL, Hide.THICK, 0, WHALE_AXIS, -14 - i * 19);
        }
        d.joint(-1, Hurtable.LEGS + 2, Hide.THICK, 0, 0, 0);
        Paint skin = (x, y, z) -> y < 26 + noise(x * 0.08f, 1, z * 0.08f) * 5 ? Math.floorMod((int) Math.floor(x / 2.2), 2) == 1 && z > 0 ? WHALE : WHALE2 : noise(x * 0.1f, y * 0.1f, z * 0.1f) > 0.7f ? MOSS_B : WHALE;
        d.on(WHALE_BODY).put(field(-20, 14, -15, 20, 54, 33, (x, y, z) -> Math.hypot(x, y - WHALE_AXIS) < girth(z)), skin);
        for (int k = 0; k < 2; k++) {
            boolean up = k == 0;
            d.on(LIP + k).put(field(-22, 15, 28, 22, 53, 73, (x, y, z) -> up == y >= WHALE_AXIS - 1 && (x / 21) * (x / 21) + (y - 34) / 18 * ((y - 34) / 18) + (z - 46) / 26 * ((z - 46) / 26) < 1
                    && (x / 16.5) * (x / 16.5) + (y - 31) / 12.5 * ((y - 31) / 12.5) + (z - 62) / 30 * ((z - 62) / 30) >= 1), skin);
            for (int i = 0; i < 34; i++) {
                float a = i / 34f * 6.283f;
                float c = (float) Math.cos(a);
                float s = (float) Math.sin(a);
                if (up == 31 + s * 13.6f >= WHALE_AXIS - 1) {
                    d.put(rod(c * 17.4f, 31 + s * 13.6f, 60 - Math.abs(c) * 3, c * 12, 31 + s * 8.6f, 50, 0.7f, 0.5f), CREAM);
                }
            }
        }
        d.on(LIP);
        for (int s = -1; s <= 1; s += 2) {
            d.put(ball(s * 19.6f, 37, 44, 2), glow(BIOLUM, 0.7f));
        }
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            d.on(WHALE_FIN + i).put(field(s > 0 ? 13 : -62, 14, -4, s > 0 ? 62 : -13, 38, 36, (x, y, z) -> {
                double a = (Math.abs(x) - 14) / 48;
                double c = 20 - a * 26;
                double w = 12 * Math.sqrt(Math.max(0, 1 - a)) + 1;
                return a > 0 && a < 1 && Math.abs(z - c) < w && Math.abs(y - (29 - a * 13 + Math.sin(a * 3) * 4)) < 1.7;
            }), WHALE);
        }
        for (int i = 0; i < WHALE_TAILS; i++) {
            float z1 = -13 - i * 19;
            float z0 = i == WHALE_TAILS - 1 ? -67 : z1 - 20;
            d.on(WHALE_TAIL + i).put(field(-16, 18, z0, 16, 50, z1, (x, y, z) -> Math.hypot(x, y - WHALE_AXIS) < girth(z)), skin);
        }
        d.put(field(-27, 30, -86, 27, 42, -56, (x, y, z) -> {
            double a = Math.abs(x);
            return Math.abs(y - 34 - a * 0.1) < 1.3 && a < 26 && z > -82 + a * 0.5 + (a < 4 ? 6 : 0) && z < -56 - a * 0.34;
        }), WHALE);
        // The lights along it, that its young go by.
        for (int i = 0; i < 12; i++) {
            float z = 30 - i * 8;
            float r = girth(z);
            float a = 0.5f + 0.5f * (float) Math.sin(i * 1.7f) * 0.6f;
            d.on(z > -13 ? WHALE_BODY : WHALE_TAIL + Math.min(WHALE_TAILS - 1, (int) ((-13 - z) / 19)));
            for (int s = -1; s <= 1; s += 2) {
                d.put(ball(s * r * (float) Math.cos(a), WHALE_AXIS + r * (float) Math.sin(a), z, 1.3f), glow(BIOLUM, 0.75f));
            }
        }
        d.on(DRIFT);
        int[] leaves = {LEAF_A, LEAF, CROP1, BEARD};
        for (int i = 0; i < 150; i++) {
            float a = hash(i, 1, 1) * 6.283f;
            float r = 44 * (float) Math.sqrt(hash(i, 3, 1)) * (0.75f + 0.25f * (float) Math.sin(a * 3 + 1));
            d.put(egg((float) Math.cos(a) * r, 0.5f * (hash(i, 6, 1) - 0.5f), (float) Math.sin(a) * r, 1.4f + hash(i, 5, 1), 0.7f, 1.2f + hash(i, 7, 1)), leaves[i % 4]);
        }
        return d.done(1);
    }

    // The brine eel: a long body with a head that has next to no eyes; and the clump of mussels and plumes it lives in.
    static final int EEL_HEAD = 0, EEL_JAW = 1, EEL = 2, EEL_PIECES = 10, CLUMP = 12;
    static final float EEL_PIECE = 8;

    static Anatomy eel() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.HEAD, Hide.FLESH, 0, 0, 0);
        d.joint(EEL_HEAD, Hurtable.HEAD, Hide.FLESH, 0, -0.6f, 0);
        for (int i = 0; i < EEL_PIECES; i++) {
            d.joint(-1, i < 4 ? Hurtable.TRUNK : Hurtable.TAIL, Hide.FLESH, 0, 0, -4 - i * EEL_PIECE);
        }
        d.joint(-1, Hurtable.LEGS, Hide.SHELL, 0, 0, 0);
        d.on(EEL_HEAD).put(field(-4, -3.2f, -5, 4, 3.4f, 8, (x, y, z) -> x * x / 13 + y * y / 8.4 + z * z / (z > 0 ? 42 : 20) < 1 && (y > -0.7 || z < 0.5)), BLIND2);
        d.on(EEL_JAW).put(field(-4, -3.2f, 0, 4, 0, 8, (x, y, z) -> x * x / 11 + y * y / 7.4 + z * z / 36 < 1 && y <= -0.7), BLIND2);
        for (int s = -1; s <= 1; s += 2) {
            d.on(EEL_HEAD).put(ball(s * 2.9f, 1, 3, 0.7f), EYE);
            for (int k = 0; k < 4; k++) {
                float z = 1.4f + k * 1.35f;
                float x = s * 2.9f * (float) Math.sqrt(1 - z * z / 42);
                d.on(EEL_HEAD).put(rod(x, -0.5f, z, x * 0.94f, -2.1f, z + 0.2f, 0.42f, 0.2f), WHITE);
                d.on(EEL_JAW).put(rod(x * 0.86f, -0.9f, z + 0.5f, x * 0.82f, 0.6f, z + 0.6f, 0.4f, 0.2f), WHITE);
            }
        }
        for (int i = 0; i < EEL_PIECES; i++) {
            float z = -4 - i * EEL_PIECE;
            float r0 = i < 5 ? 3 : 3 - (i - 5) * 0.5f;
            float r1 = i < 5 ? i == 4 ? 2.8f : 3 : Math.max(0.6f, 2.8f - (i - 4) * 0.5f);
            d.on(EEL + i).put(rod(0, 0, z + 2, 0, 0, z - EEL_PIECE + 0.6f, r0, r1), i % 2 == 0 ? BLIND2 : ROSE);
            d.put(field(-0.7f, 1, z - EEL_PIECE, 0.7f, 6, z + 2, (x, y, w) -> y < r0 + 1.7 + 0.4 * Math.sin(w * 1.3)), ROSE);
        }
        d.on(CLUMP);
        for (int i = 0; i < 90; i++) {
            float x = (hash(i, 1, 6) - 0.5f) * 104;
            float z = (float) Math.sin(x * 0.07) * 8 + (hash(i, 2, 6) - 0.5f) * 19;
            float l = 2.6f + hash(i, 3, 6) * 2.2f;
            int c = i % 2 == 0 ? MUSSEL_B : MUSSEL_A;
            d.put(egg(x, l * 0.55f, z, 1.5f, l, 2.4f), (a, b, e) -> b > l * 1.1f ? WORM : c);
        }
        for (int i = 0; i < 8; i++) {
            float x = -48 + i * 13;
            float z = -14 + hash(i, 5, 6) * 28;
            float h = 8 + hash(i, 6, 6) * 8;
            d.put(rod(x, 0, z, x + 2, h, z, 1.1f, 0.5f), PLUME).put(egg(x + 2, h + 5, z, 3, 1.4f, 3), ROSE);
        }
        return d.done(0.75f);
    }

    // The Old One: a unit is a block, and the sea stands at 36.
    static final int OLD_BODY = 0, OLD_HEAD = 1, OLD_FIN = 2, OLD_FINS = 5, OLD_TAIL = 12;
    static final float OLD_SEA = 36;

    private static float along(float z) {
        return (112 - z) / 236;
    }

    private static float half(float t) {
        return 5 + 27 * (float) Math.pow(Math.max(0, Math.sin(Math.PI * Math.pow(Math.min(1, t * 0.93 + 0.05), 0.75))), 0.8);
    }

    private static float middle(float t) {
        return 10 + (float) Math.sin(t * 3) * 4;
    }

    /** How high its back is there, in blocks over the bottom of its drawing; or none. */
    static float old(float x, float z) {
        float t = along(z);
        if (t < 0 || t > 1) {
            return Float.NaN;
        }
        float w = half(t);
        float e = 1 - x / w * (x / w);
        return e < 0.05f ? Float.NaN : middle(t) + w * 0.86f * (float) Math.sqrt(e);
    }

    /** How wide it is a little under the water, where what floats meets it. */
    static float beam(float z) {
        float t = along(z);
        if (t < 0 || t > 1) {
            return 0;
        }
        float w = half(t);
        float u = (OLD_SEA - 4 - middle(t)) / (w * 0.86f);
        return Math.abs(u) >= 1 ? 0 : w * (float) Math.sqrt(1 - u * u);
    }

    /** @param wooded with a wood painted on it, for its likeness in a book; the living one carries a real one ({@link Grove}) */
    static Anatomy oldone(boolean wooded) {
        Draft d = new Draft();
        d.joint(-1, Hurtable.TRUNK, Hide.THICK, 0, 12, 0);
        d.joint(OLD_BODY, Hurtable.HEAD, Hide.THICK, 0, 12, 90);
        for (int i = 0; i < OLD_FINS; i++) {
            for (int s = 1; s >= -1; s -= 2) {
                d.joint(OLD_BODY, (s > 0 ? Hurtable.LEGS + i : Hurtable.WINGS + Math.min(i, 3)), Hide.THICK, s * 14, 4, 54 - i * 33);
            }
        }
        d.joint(OLD_BODY, Hurtable.TAIL, Hide.THICK, 0, 13, -112);
        Paint skin = (x, y, z) -> {
            float n = noise(x * 0.09f, y * 0.09f, z * 0.09f);
            int r = (int) Math.floor(z / 9 + Math.sin(x * 0.2) * 0.6);
            return y > OLD_SEA + 1 && noise(x * 0.16f, 3, z * 0.16f) > 0.38f ? n > 0.5f ? MOSS_A : MOSS_B : y < 4 && n > 0.3f ? WHALE2 : n > 0.7f ? LIMPETSHELL : (z % 9 + 9) % 9 < 1.1 ? OLD3 : r % 2 != 0 ? OLD1 : OLD2;
        };
        d.on(OLD_BODY).put(field(-36, -24, -124, 36, 46, 112, (x, y, z) -> {
            float t = along(z);
            if (t < 0 || t > 1) {
                return false;
            }
            float w = half(t);
            return Math.hypot(x / w, (y - middle(t)) / (w * 0.86)) < 1;
        }), skin);
        for (int i = 0; wooded && i < 150; i++) {
            float z = 80 - hash(i, 1, 1) * 130;
            float x = (hash(i, 2, 1) - 0.5f) * 30;
            float y = old(x, z);
            if (Float.isNaN(y) || y < OLD_SEA - 1) {
                continue;
            }
            if (i % 3 != 0) {
                d.put(egg(x, y, z, 3, 1.2f, 3.6f), i % 2 == 0 ? MOSS_A : MOSS_B);
            } else {
                float h = hash(i, 3, 1) * 5;
                d.put(rod(x, y - 1, z, x + 0.6f, y + 5 + h, z, 0.8f, 0.6f), TRUNK).put(egg(x + 0.6f, y + 8 + h, z, 3.4f, 2.6f, 3.4f), mott(LEAF_A, LEAF_B, 0.4f));
            }
        }
        if (wooded) { // The boats of those who tried.
            boat(d, -13, -8, 0.5f);
            boat(d, 11, 34, -0.4f);
        }
        // Along its sides, just under the water: what is seen of it by night.
        for (int i = 0; i < 17; i++) {
            float z = 92 - i * 12;
            float t = along(z);
            float w = half(t);
            float y = Math.min(OLD_SEA - 4, middle(t) + w * 0.5f);
            float x = w * (float) Math.sqrt(Math.max(0, 1 - Math.pow((y - middle(t)) / (w * 0.86), 2)));
            for (int s = -1; s <= 1; s += 2) {
                d.put(ball(s * (x + 0.2f), y, z, 1.5f), glow(LAMPGLOW, 0.8f));
            }
        }
        d.on(OLD_HEAD).put(egg(0, 12, 100, 17, 13, 24), skin).paint(field(-18, 0, 96, 18, 10, 128, (x, y, z) -> Math.abs(y - 6 - Math.abs(x) * 0.12) < 0.8), DARK);
        for (int s = -1; s <= 1; s += 2) {
            d.put(ball(s * 15.6f, 15, 104, 2.4f), DARK).put(ball(s * 16.6f, 15.4f, 105, 1.1f), glow(LAMPGLOW, 0.7f));
            for (int i = 0; i < 3; i++) {
                d.tube(1.5f, 0.5f, WEED, s * (5 + i * 4), 2, 116 - i * 7, s * (9 + i * 6), -14, 120 - i * 8, s * (6 + i * 8), -32, 112 - i * 10);
            }
        }
        for (int i = 0; i < OLD_FINS; i++) {
            float z0 = 62 - i * 33;
            float l = 44 - i * 5;
            for (int k = 0; k < 2; k++) {
                int s = k == 0 ? 1 : -1;
                d.on(OLD_FIN + i * 2 + k).put(field(s > 0 ? 10 : -80, -34, z0 - 34, s > 0 ? 80 : -10, 20, z0 + 16, (x, y, z) -> {
                    double a = (Math.abs(x) - 14) / l;
                    return a > -0.3 && a < 1 && Math.abs(y - (4 - a * 20)) < 2.6 - a && Math.abs(z - (z0 - a * 22)) < 10 * Math.sqrt(1 - Math.max(0, a)) + 1;
                }), skin);
            }
        }
        d.on(OLD_TAIL).put(field(-44, 0, -162, 44, 26, -110, (x, y, z) -> {
            double a = Math.abs(x);
            return Math.abs(y - 13) < 2 && z > -160 + a * 0.4 + (a < 5 ? 14 : 0) && z < -112 - a * 0.55 && a < 43;
        }), skin);
        return d.done(1.2f); // no piece of a figure may be more than 255 cubes from another
    }

    /** What is left of a boat, on its side and half grown in. */
    private static void boat(Draft d, float bx, float bz, float lean) {
        float by = old(bx, bz) - 0.6f;
        d.put(field(bx - 5, by - 1, bz - 8, bx + 5, by + 5, bz + 8, (x, y, z) -> {
            double e = 1 - Math.pow((z - bz) / 7.4, 2);
            double w = 2.9 * Math.sqrt(Math.max(0, e));
            double u = x - bx - (y - by) * lean;
            double h = y - by;
            boolean hull = h >= 0 && h < 3.4 && Math.abs(u) < w * (0.5 + h * 0.15);
            boolean in = h >= 1 && Math.abs(u) < w * (0.5 + h * 0.15) - 1;
            return e > 0 && hull && !in && !(z > bz + 1 && noise(x * 0.4f, y * 0.4f, z * 0.4f) > 0.52f);
        }), (x, y, z) -> noise(x * 0.3f, 4, z * 0.3f) > 0.6f ? MOSS_B : Math.floorMod((int) Math.floor(y), 2) == 0 ? PLANK3 : DEADWOOD);
        d.put(rod(bx + lean, by + 1, bz - 1, bx + lean * 9, by + 9, bz - 2, 0.6f, 0.5f), DEADWOOD2);
    }

    // The climber: a long fish. Its fins are what it holds on with.
    static final int FISH = 0, FISH_HEAD = 1, FISH_FIN = 2, FISH_TAIL = 4, FISH_TAILS = 6;
    static final float FISH_LONG = 100;
    static final float FISH_PIECE = 11;

    private static float slim(float z) {
        return 9 * (float) Math.pow(Math.max(0, 1 - (30 - z) / FISH_LONG), 0.55) + 1.2f;
    }

    static Anatomy climber() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.TRUNK, Hide.THICK, 0, 0, 10);
        d.joint(FISH, Hurtable.HEAD, Hide.THICK, 0, 0, 28);
        for (int s = 1; s >= -1; s -= 2) {
            d.joint(FISH, Hurtable.LEGS + (s > 0 ? 0 : 1), Hide.THICK, s * 7, -3, 22);
        }
        for (int i = 0; i < FISH_TAILS; i++) {
            d.joint(i == 0 ? FISH : FISH_TAIL + i - 1, Hurtable.TAIL, Hide.THICK, 0, 0, -3 - i * FISH_PIECE);
        }
        Paint skin = (x, y, z) -> y < -1.6f ? ROSE : Math.sin(z * 0.34 + Math.abs(x) * 0.3) > 0.55 ? CLM2 : CLM1;
        d.on(FISH).put(field(-11, -11, -4, 11, 11, 31, (x, y, z) -> Math.hypot(x, y) < slim(Math.min(30, z))), skin);
        for (int s = -1; s <= 1; s += 2) {
            d.put(egg(s * 5, -7, 12, 5, 2.4f, 6), FLESH3);
        }
        sail(d, -4, 21);
        d.on(FISH_HEAD).put(egg(0, 1, 36, 10, 7.6f, 11), skin).put(egg(0, -3, 46, 7.6f, 5, 3), FLESH3).put(egg(0, -3, 48.4f, 4.4f, 2.8f, 1.4f), DARK);
        for (int s = -1; s <= 1; s += 2) {
            d.put(ball(s * 7.4f, 5.4f, 39, 2.2f), CREAM).put(ball(s * 8, 6.2f, 40, 1.3f), DARK);
        }
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            d.on(FISH_FIN + i).put(field(s > 0 ? 7 : -31, -9, 4, s > 0 ? 31 : -7, 3, 36, (x, y, z) -> {
                double a = (Math.abs(x) - 7) / 23;
                return a > 0 && a < 1 && Math.abs(y + 3 + a * 3.6) < 1.1 && Math.abs(z - 22 + a * 7) < 3 + a * 9;
            }), (x, y, z) -> Math.floorMod((int) Math.floor((z - 22) / 2.2 + 40), 2) == 1 ? CLM2 : FIN2X);
        }
        for (int i = 0; i < FISH_TAILS; i++) {
            float z1 = -2 - i * FISH_PIECE;
            float z0 = z1 - FISH_PIECE - 1;
            d.on(FISH_TAIL + i).put(field(-9, -9, z0, 9, 9, z1, (x, y, z) -> Math.hypot(x, y) < slim(z)), skin);
            if (i < 5) {
                sail(d, z0 + 1, z1);
            } else {
                d.put(field(-1.2f, -9, z0 - 8, 1.2f, 9, z0 + 4, (x, y, z) -> Math.abs(y) < 2 + (z0 + 4 - z) * 0.6), FIN2X);
            }
        }
        return d.done(0.8f);
    }

    /** The fin along its back. */
    private static void sail(Draft d, float from, float to) {
        d.put(field(-1.2f, 1, from, 1.2f, 20, to, (x, y, z) -> y < 13 - Math.abs(z + 18) * 0.16 + Math.sin(z * 0.9)), FIN2X);
    }

    // The holdfast lily: it grows out of the rock along y, and folds its arms over what is in the middle of them.
    static final int LILY = 0, STALK = 1, STALKS = 2, CROWN = 3, LILY_ARM = 4, LILY_ARMS = 13;

    static Anatomy lily() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.TRUNK, Hide.THICK, 0, 0, 0);
        d.joint(LILY, Hurtable.TRUNK, Hide.THICK, 0, 6, 0);
        d.joint(STALK, Hurtable.TRUNK, Hide.THICK, 0, 19, 0);
        d.joint(STALK + 1, Hurtable.HEAD, Hide.FLESH, 0, 31, 0);
        for (int i = 0; i < LILY_ARMS; i++) {
            double a = i / 13.0 * 6.283;
            d.joint(CROWN, i < 9 ? Hurtable.LEGS + i : Hurtable.WINGS + i - 9, Hide.FLESH, (float) Math.cos(a) * 2.6f, 32, (float) Math.sin(a) * 2.6f);
        }
        d.on(LILY).put(rod(0, -2, 0, 0, 7, 0, 3.4f, 2.4f), CREAM);
        for (int i = 0; i < 7; i++) {
            double a = i * 0.9;
            d.put(rod(0, 1, 0, (float) Math.cos(a) * 7, -2, (float) Math.sin(a) * 7, 2.2f, 1), WORM);
        }
        for (int i = 0; i < 4; i++) {
            float y = 6 + i * 6.4f;
            d.on(STALK + i / 2).put(rod(0, y - 0.5f, 0, 0, y + 6.4f, 0, 2.2f - 0.1f * i, 2.1f - 0.1f * i), i % 2 == 0 ? CREAM : HORN);
        }
        d.on(CROWN).put(ball(0, 32, 0, 3.6f), ROSE);
        for (int i = 0; i < LILY_ARMS; i++) {
            double a = i / 13.0 * 6.283;
            float c = (float) Math.cos(a);
            float s = (float) Math.sin(a);
            d.on(LILY_ARM + i);
            float[] was = {c * 2.4f, 32, s * 2.4f};
            for (int j = 1; j < 7; j++) {
                float u = j / 6f;
                float r = 3 + 17 * (float) Math.sin(u * 1.7);
                float[] n = {c * r, 32 + u * 14, s * r};
                d.put(rod(was[0], was[1], was[2], n[0], n[1], n[2], 1, 0.75f), i % 2 == 0 ? ROSE : PLUME);
                if (j > 1) {
                    for (int e = -1; e <= 1; e += 2) {
                        d.put(rod(n[0], n[1], n[2], n[0] - s * 3.4f * e, n[1] + 1, n[2] + c * 3.4f * e, 0.55f), CREAM);
                    }
                }
                was = n;
            }
        }
        return d.done(0.7f);
    }
}
