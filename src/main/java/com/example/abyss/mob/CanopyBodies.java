package com.example.abyss.mob;

import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;
import static com.example.abyss.mob.Anatomy.mott;
import static com.example.abyss.mob.Inks.*;

import com.example.abyss.life.Hide;
import com.example.abyss.life.Sculpt.Paint;
import com.example.abyss.mob.Anatomy.Draft;

/** The bodies of what lives in the Upside-Down Forest, after the drawings of the design workshop. */
final class CanopyBodies {

    private static final float CUBE = ThroatBodies.CUBE;

    private CanopyBodies() {
    }

    // The underswinger: two long arms over its head with hooks at their ends, two short legs with hooks as well.
    static final int SWING_BODY = 0, SWING_HEAD = 1, ARM = 2, SHIN = 6;
    /** Where the hooks of its hands close, over a limb; and of its feet. */
    static final float[][] HOOKS = {{13, 95.6f, 0}, {-13, 95.6f, 0}};
    static final float[][] SOLES = {{13, 8, 17}, {-13, 8, 17}};

    static Anatomy swinger() {
        Draft d = new Draft();
        Paint f = mott(FUR_A, FUR_B, 0.5f);
        d.joint(-1, Hurtable.TRUNK, Hide.FUR, 0, 50, 0);
        d.joint(SWING_BODY, Hurtable.HEAD, Hide.FUR, 0, 58, 2);
        for (int s = 1; s >= -1; s -= 2) {
            int up = d.joint(SWING_BODY, Hurtable.LEGS + (s > 0 ? 0 : 1), Hide.FUR, s * 6, 54, 0);
            d.joint(up, Hurtable.LEGS + (s > 0 ? 0 : 1), Hide.FUR, s * 15, 74, 1);
        }
        for (int s = 1; s >= -1; s -= 2) {
            int up = d.joint(SWING_BODY, Hurtable.LEGS + (s > 0 ? 2 : 3), Hide.FUR, s * 6, 34, 2);
            d.joint(up, Hurtable.LEGS + (s > 0 ? 2 : 3), Hide.FUR, s * 14, 22, 8);
        }
        d.on(SWING_BODY).put(egg(0, 44, 0, 9.6f, 15, 7.6f), f).put(egg(0, 42, 5, 6.4f, 10, 3.6f), Inks.HIDE);
        d.on(SWING_HEAD).put(egg(0, 63, 4, 7, 7, 6.4f), f).put(egg(0, 62.4f, 8.6f, 5.4f, 4.8f, 2.8f), CREAM);
        for (int s = -1; s <= 1; s += 2) {
            d.put(ball(s * 2.6f, 63.6f, 10.6f, 1.75f), WHITE).put(ball(s * 2.6f, 63.6f, 11.7f, 1.15f), EYE).put(ball(s * 7, 66, 3, 1.9f), Inks.HIDE);
        }
        d.put(rod(-1.4f, 59.6f, 11.4f, 1.4f, 59.6f, 11.4f, 0.45f), DARK);
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            d.on(ARM + i * 2).put(rod(s * 6, 54, 0, s * 15, 74, 1, 3.4f, 2.6f), f);
            d.on(ARM + i * 2 + 1).put(rod(s * 15, 74, 1, s * 13, 94, 1, 2.6f, 2), f).put(field(s * 13 - 4, 92, -8, s * 13 + 4, 112, 9, (x, y, z) ->
                    Math.abs(Math.hypot(y - 102.4, z) - 6.8) < 1.3 && y > 96 - (z > 0 ? 0 : -4) && Math.abs(x - s * 13) < 2.6), HIDE2);
            d.on(SHIN + i * 2).put(rod(s * 6, 34, 2, s * 14, 22, 8, 3.4f, 2.6f), f);
            d.on(SHIN + i * 2 + 1).put(rod(s * 14, 22, 8, s * 13, 13, 17, 2.6f, 1.8f), f);
            for (int k = -1; k < 2; k++) {
                d.put(rod(s * 13 + k * 1.3f, 12, 17, s * 13 + k * 1.6f, 8, 19, 0.8f, 0.5f), HIDE2);
            }
        }
        return d.done(CUBE);
    }

    // The podfall: a pod in five seams that open from below, hung on four legs; and the two that hang beside it and are nothing but pods.
    static final int POD_TOP = 0, SEGMENT = 1, SEGMENTS = 5, POD_LEG = 6, POD_LEGS = 4, REAL = 10;

    private static float pod(float y, float top, float r) {
        float t = (y - (top - r * 2.1f)) / (r * 3.4f);
        return t <= 0 || t >= 1 ? 0 : r * (float) Math.sin(Math.PI * Math.pow(t, 0.72));
    }

    static Anatomy podfall() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.HEAD, Hide.THICK, 0, 62, 0);
        for (int i = 0; i < SEGMENTS; i++) {
            double a = i / 5.0 * 2 * Math.PI;
            d.joint(POD_TOP, Hurtable.TRUNK, Hide.THICK, (float) Math.cos(a) * 6, 58, (float) Math.sin(a) * 6);
        }
        for (int i = 0; i < POD_LEGS; i++) {
            double a = i * 1.57 + 0.7;
            d.joint(POD_TOP, Hurtable.LEGS + i, Hide.THICK, (float) Math.cos(a) * 3, 60, (float) Math.sin(a) * 3);
        }
        d.joint(-1, Hurtable.TAIL, Hide.THICK, -28, 84, 0);
        d.joint(-1, Hurtable.TAIL, Hide.THICK, 30, 84, 0);
        Paint skin = (x, y, z) -> Math.floorMod((int) Math.floor((Math.atan2(z, x) + 4) * 3.4), 2) == 1 ? POD : MOSS_A;
        d.on(POD_TOP).put(field(-14, 54, -14, 14, 64, 14, (x, y, z) -> Math.hypot(x, z) < pod(y, 46, 13) * (1 + 0.07 * Math.cos(Math.atan2(z, x) * 7))), skin);
        for (int s = -1; s <= 1; s += 2) {
            d.put(ball(s * 4.6f, 57, 8.6f, 0.9f), glow(EYEGLOW2, 0.4f));
        }
        for (int i = 0; i < SEGMENTS; i++) {
            double mid = i / 5.0 * 2 * Math.PI;
            d.on(SEGMENT + i).put(field(-15, 18, -15, 15, 54, 15, (x, y, z) -> {
                double r = Math.hypot(x, z);
                double w = pod(y, 46, 13) * (1 + 0.07 * Math.cos(Math.atan2(z, x) * 7));
                return r < w && r > w - 3.4 && Math.abs(Math.IEEEremainder(Math.atan2(z, x) - mid, 2 * Math.PI)) < Math.PI / 5;
            }), (x, y, z) -> {
                double w = pod(y, 46, 13);
                double off = Math.abs(Math.IEEEremainder(Math.atan2(z, x) - mid, 2 * Math.PI));
                return Math.hypot(x, z) < w - 1.6 ? PODIN : off > Math.PI / 5 - 0.1 ? DARK : skin.at(x, y, z);
            });
            // Teeth along both its edges, folded inwards as long as it is shut.
            for (int k = 0; k < 6; k++) {
                float y = 26 + k * 4.4f;
                float w = pod(y, 46, 13) - 1.4f;
                for (int s = -1; s <= 1; s += 2) {
                    double a = mid + s * (Math.PI / 5 - 0.16);
                    double b = mid + s * (Math.PI / 5 - 0.02);
                    d.put(rod((float) Math.cos(a) * w, y, (float) Math.sin(a) * w, (float) Math.cos(b) * (w - 2.6f), y + 1, (float) Math.sin(b) * (w - 2.6f), 0.7f, 0.35f), WHITE);
                }
            }
        }
        for (int i = 0; i < POD_LEGS; i++) {
            double a = i * 1.57 + 0.7;
            float c = (float) Math.cos(a);
            float s = (float) Math.sin(a);
            d.on(POD_LEG + i).tube(2.1f, 1, MOSS_B, c * 3, 60, s * 3, c * 9, 72, s * 8, c * 5, 82, s * 6, c, 90, s * 6);
        }
        for (int i = 0; i < 2; i++) {
            float px = i == 0 ? -28 : 30;
            float r = i == 0 ? 8 : 7;
            d.on(REAL + i).put(rod(px, 86, 0, px, 58 + r, 0, 1.1f), MOSS_B).put(field(px - 9, 28, -9, px + 9, 64, 9, (x, y, z) -> Math.hypot(x - px, z) < pod(y, 50, r) * (1 + 0.07 * Math.cos(Math.atan2(z, x - px) * 7))),
                    (x, y, z) -> Math.floorMod((int) Math.floor((Math.atan2(z, x - px) + 4) * 3.4), 2) == 1 ? POD : MOSS_A);
            for (int s = -1; s <= 1; s += 2) {
                d.put(egg(px + s * 6, 68, 1, 5.6f, 1, 2.6f), LEAF);
            }
        }
        return d.done(CUBE);
    }

    // The undershadow: a ray whose back is a wood seen from above, and whose mouth is in that.
    static final int RAY = 0, RAY_WING = 1, JAW = 5, GRAB = 7, RAY_TAIL = 9, RAY_TAILS = 3;

    private static int top(float x, float y, float z) {
        float n = noise(x * 0.13f, 1, z * 0.13f);
        float m = noise(x * 0.34f + 9, 2, z * 0.34f);
        return m > 0.7f ? UD2 : n > 0.6f ? SUN1 : n > 0.36f ? SUN2 : SUN3;
    }

    private static double bow(double a, double z) {
        return 34 - (a / 78) * (a / 78) * 15 + Math.sin(a * 0.06) * 3 - Math.max(0, -z - 10) * 0.08;
    }

    private static boolean wing(float x, float y, float z, double from, double to) {
        double a = Math.abs(x);
        if (a > 78 || a < from || a >= to || Math.abs(y - bow(a, z)) > 1.3 + 2.4 * (1 - a / 78)) {
            return false;
        }
        double f = 25 + Math.sin(a * 0.045) * 9 - (a > 46 ? (a - 46) * 0.95 : 0);
        double b = -34 + a * 0.12 - Math.abs(Math.sin(a * 0.17)) * 5 + (a > 52 ? (a - 52) * 0.55 : 0);
        return z < f && z > b;
    }

    static Anatomy undershadow() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.TRUNK, Hide.THICK, 0, 35, 0);
        for (int s = 1; s >= -1; s -= 2) {
            int in = d.joint(RAY, Hurtable.WINGS + (s > 0 ? 0 : 1), Hide.THICK, s * 12, 34, 0);
            d.joint(in, Hurtable.WINGS + (s > 0 ? 0 : 1), Hide.THICK, s * 44, 29, 0);
        }
        for (int s = 1; s >= -1; s -= 2) {
            d.joint(RAY, Hurtable.HEAD, Hide.FLESH, 0, 38, 32 - s * 5.6f);
        }
        for (int s = 1; s >= -1; s -= 2) {
            d.joint(RAY, Hurtable.LEGS + (s > 0 ? 0 : 1), Hide.HORN, s * 30, 33, 24);
        }
        for (int i = 0; i < RAY_TAILS; i++) {
            d.joint(i == 0 ? RAY : RAY_TAIL + i - 1, Hurtable.TAIL, Hide.THICK, 0, 33 - i * 1.3f, -32 - i * 21);
        }
        Paint skin = (x, y, z) -> y > bow(Math.abs(x), z) - 0.2 ? top(x, y, z) : Math.abs((Math.abs(x) * 0.2 + z * 0.04) % 2 - 1) < 0.16 ? UD2 : UD1;
        d.on(RAY).put(field(-12, 12, -48, 12, 44, 40, (x, y, z) -> wing(x, y, z, 0, 12.4)), skin);
        d.put(egg(0, 35, -2, 11, 8, 32), (x, y, z) -> y > 33 ? top(x, y, z) : UD1).put(egg(0, 36, 28, 15, 7.6f, 13), (x, y, z) -> y > 35 ? top(x, y, z) : UD1);
        d.paint(field(-11, 36, 26, 11, 46, 40, (x, y, z) -> y > 38 && x * x / 100 + (z - 32) * (z - 32) / 29 < 1), DARK);
        for (int s = -1; s <= 1; s += 2) {
            d.put(ball(s * 8, 43, 21, 2.7f), UD1).put(ball(s * 8, 44.6f, 21.6f, 1.9f), glow(EYEGLOW2, 0.4f));
        }
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            d.on(RAY_WING + i * 2).put(field(s > 0 ? 11 : -45, 12, -48, s > 0 ? 45 : -11, 44, 40, (x, y, z) -> wing(x, y, z, 11.4, 44.6)), skin);
            d.on(RAY_WING + i * 2 + 1).put(field(s > 0 ? 43 : -80, 8, -48, s > 0 ? 80 : -43, 44, 40, (x, y, z) -> wing(x, y, z, 43.6, 79)), skin);
            d.on(GRAB + i).tube(2.4f, 1.4f, UD2, s * 30, 33, 24, s * 40, 36, 34, s * 37, 43, 40);
            for (int k = -1; k < 2; k++) {
                d.put(rod(s * 37 + k * 2, 43, 40, s * 36 + k * 2.6f, 50, 37, 1.1f, 0.45f), HORN);
            }
            // Both rows of its teeth, before and behind the hole that is its mouth.
            d.on(JAW + i);
            for (int k = 0; k < 9; k++) {
                float x = -8 + k * 2;
                float z = 32 - s * 4.8f * (float) Math.sqrt(Math.max(0, 1 - x * x / 100));
                d.put(rod(x, 40, z, x, 45.4f, z + s * 1.6f, 0.9f, 0.35f), WHITE);
            }
            d.put(field(-10, 38, s > 0 ? 24 : 34, 10, 41.4f, s > 0 ? 30 : 40, (x, y, z) -> {
                double r = x * x / 100 + (z - 32) * (z - 32) / 27;
                return r > 0.8 && r < 1.5 && (z - 32) * s < 0;
            }), UD1);
        }
        for (int i = 0; i < RAY_TAILS; i++) {
            float z = -32 - i * 21;
            d.on(RAY_TAIL + i).put(rod(0, 33 - i * 1.3f, z, 0, 31.7f - i * 1.3f, z - 22, 2.6f - i * 0.6f, 2 - i * 0.6f), UD2);
        }
        d.put(field(-14, 26, -106, 14, 33, -88, (x, y, z) -> Math.abs(y - 29.4f) < 1 && Math.abs(x) < (z + 108) * 0.6), (x, y, z) -> top(x, y, z));
        return d.done(CUBE);
    }
}
