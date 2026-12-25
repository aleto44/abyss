package com.example.abyss.mob;

import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;
import static com.example.abyss.mob.Anatomy.mott;
import static com.example.abyss.mob.Inks.*;

import com.example.abyss.life.Hide;
import com.example.abyss.life.Sculpt.Paint;
import com.example.abyss.mob.Anatomy.Draft;

/** The bodies of what lives under the clouds, after the drawings of the design workshop. */
final class CloudBodies {

    private static final float CUBE = ThroatBodies.CUBE;

    private CloudBodies() {
    }

    // The listener: a head with two dishes for ears, and a body that gets thinner over five pieces with a veil along both sides.
    static final int LISTEN_HEAD = 0, JAW = 1, DISH_L = 2, DISH_R = 3, SPINE = 4, SPINES = 5;

    private static float[] spine(float t) {
        return new float[]{(float) Math.sin(t * 2.6) * 2 * t, 30 + (float) Math.sin(t * 3) * 4, 26 - t * 92};
    }

    static Anatomy listener() {
        Draft d = new Draft();
        Paint skin = mott(BLIND, BLIND2, 0.18f);
        d.joint(-1, Hurtable.HEAD, Hide.THICK, 0, 30, 22);
        d.joint(LISTEN_HEAD, Hurtable.HEAD, Hide.FLESH, 0, 26, 24);
        d.joint(LISTEN_HEAD, Hurtable.HEAD, Hide.FLESH, 6, 33, 20);
        d.joint(LISTEN_HEAD, Hurtable.HEAD, Hide.FLESH, -6, 33, 20);
        for (int i = 0; i < SPINES; i++) {
            float[] p = spine(i == 0 ? 0.1f : i / (float) SPINES);
            d.joint(i == 0 ? LISTEN_HEAD : SPINE + i - 1, i < 3 ? Hurtable.TRUNK : Hurtable.TAIL, i < 3 ? Hide.THICK : Hide.FLESH, p[0], p[1], p[2]);
        }
        d.on(LISTEN_HEAD).put(egg(0, 30.4f, 31, 9.6f, 5.6f, 12).where((x, y, z) -> y > 25.6f + Math.abs(x) * 0.12f), skin).put(egg(0, 30, 22, 9.6f, 7.8f, 8), skin);
        d.on(JAW).put(egg(0, 25.6f, 31, 9, 3.4f, 11.6f).where((x, y, z) -> y < 25.3f + Math.abs(x) * 0.12f), skin).paint(box(-7, 24.4f, 24, 7, 27, 42), DARK);
        d.on(LISTEN_HEAD).paint(field(-8, 24, 22, 8, 27.4f, 42, (x, y, z) -> y < 26.8f + Math.abs(x) * 0.12f), DARK);
        for (int i = -3; i < 4; i++) {
            d.put(rod(i * 2.1f, 26.6f, 41 - Math.abs(i) * 1.1f, i * 2.1f, 24, 41.4f - Math.abs(i) * 1.1f, 0.5f, 0.25f), WHITE);
        }
        for (int s = 1; s >= -1; s -= 2) {
            float cx = s * 17;
            float cy = 40;
            float cz = 20;
            d.on(s > 0 ? DISH_L : DISH_R).dish(cx, cy, cz, s * 0.62f, 0.34f, 0.7f, 16, (x, y, z) -> {
                double r = Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy) + (z - cz) * (z - cz));
                return r > 14.4 ? BLIND2 : Math.floorMod((int) (r / 2.3), 2) == 1 ? Inks.EAR : BLIND;
            }, 0.028f, 0.95f);
            d.put(rod(s * 6, 33, 20, cx - s * 0.62f, cy - 0.34f, cz - 0.7f, 3, 1.4f), skin);
        }
        for (int i = 0; i < SPINES; i++) {
            float t0 = i / (float) SPINES;
            float t1 = (i + 1f) / SPINES;
            d.on(SPINE + i);
            for (int k = 0; k < 5; k++) {
                float a = t0 + (t1 - t0) * k / 5;
                float b = t0 + (t1 - t0) * (k + 1) / 5;
                float[] p = spine(a);
                float[] r = spine(Math.min(1, b + 0.02f));
                d.put(rod(p[0], p[1], p[2], r[0], r[1], r[2], 10.4f * (float) Math.pow(1 - a + 0.045, 0.62) * (a < 0.12f ? 0.86f : 1), 10.4f * (float) Math.pow(Math.max(0, 1 - b) + 0.03, 0.62)), skin);
            }
            for (int s = -1; s <= 1; s += 2) {
                int side = s;
                float zTop = 26 - t0 * 92;
                float zEnd = 26 - t1 * 92;
                d.q.fill(field(side > 0 ? 2 : -40, 18, zEnd, side > 0 ? 40 : -2, 42, zTop, (x, y, z) -> {
                    float t = (26 - z) / 92;
                    if (t < 0.08f || t > 0.92f || z < zEnd || z >= zTop) {
                        return false;
                    }
                    float[] m = spine(t);
                    float a = (x - m[0]) * side;
                    double w = 22 * Math.sin(Math.PI * Math.min(1, t * 1.1)) + 3;
                    return a > 3 && a < w && Math.abs(y - (m[1] + Math.sin(z * 0.24 + a * 0.12) * 2.4 * (a / w))) < 0.65;
                }), VEIL);
            }
        }
        return d.done(CUBE);
    }

    // The heeler: wading legs, a neck and a fan of quills.
    static final int HEEL_BODY = 0, HEEL_NECK = 1, HEEL_HEAD = 2, FAN = 3, FOLDED = 4, HEEL_TAIL = 5, HEEL_LEG = 6;
    static final float[][] HEEL_FEET = {{5.4f, 0.4f, 9}, {-5.4f, 0.4f, 9}, {6, 0.4f, -20}, {-6, 0.4f, -20}};

    static Anatomy heeler() {
        Draft d = new Draft();
        Paint coat = (x, y, z) -> y < 39 && z > -10 ? HEEL3 : noise(x * 0.3f, y * 0.2f, z * 0.2f) > 0.55f ? HEEL1 : HEEL2;
        d.joint(-1, Hurtable.TRUNK, Hide.FEATHERS, 0, 44, -4);
        d.joint(HEEL_BODY, Hurtable.HEAD, Hide.FEATHERS, 0, 46, 11);
        d.joint(HEEL_NECK, Hurtable.HEAD, Hide.FEATHERS, 0, 59, 21);
        d.joint(HEEL_NECK, Hurtable.HEAD, Hide.FEATHERS, 0, 58, 19);
        d.joint(HEEL_NECK, Hurtable.HEAD, Hide.FEATHERS, 0, 58, 19);
        d.joint(HEEL_BODY, Hurtable.TAIL, Hide.FEATHERS, 0, 48, -23);
        for (int k = 0; k < 4; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            boolean front = k < 2;
            int up = d.joint(HEEL_BODY, Hurtable.LEGS + k, Hide.FEATHERS, s * 5, front ? 42 : 44, front ? 10 : -18);
            d.joint(up, Hurtable.LEGS + k, Hide.HORN, s * (front ? 6.4f : 7.4f), front ? 24 : 24, front ? 13 : -17);
        }
        d.on(HEEL_BODY).put(egg(0, 44, 2, 7, 8.6f, 15), coat).put(egg(0, 46, -14, 6, 6.6f, 10), coat);
        d.on(HEEL_NECK).tube(5.4f, 3.4f, coat, 0, 46, 12, 0, 56, 15, 0, 60, 22);
        d.on(HEEL_HEAD).put(egg(0, 61, 27, 4, 3.8f, 6), coat).put(rod(0, 60, 31, 0, 58.4f, 41, 2.4f, 1), HEEL2).paint(box(-2, 57.6f, 31, 2, 58.8f, 42), DARK);
        for (int s = -1; s <= 1; s += 2) {
            d.put(ball(s * 3.4f, 62.6f, 29, 1.1f), glow(0xff9e4a, 0.45f));
        }
        d.on(FAN).dish(0, 59, 19, 0, 0.12f, 1, 23, (x, y, z) -> {
            double r = Math.sqrt(x * x + (y - 59) * (y - 59)) / 23;
            int a = Math.floorMod((int) Math.floor((Math.atan2(y - 59, x) + 4) * 5.2), 2);
            return r > 0.9 ? DARK : r < 0.24 ? HEEL2 : a == 1 ? CREST_B : BONE2;
        }, 0.012f, 0.8f).cut(field(-25, 34, 15, 25, 84, 28, (x, y, z) -> {
            double r = Math.sqrt(x * x + (y - 59) * (y - 59)) / 23;
            int a = Math.floorMod((int) Math.floor((Math.atan2(y - 59, x) + 4) * 5.2), 2);
            return r > 0.9 && a == 0 || y < 59 - 23 * 0.72f;
        }));
        d.on(FOLDED);
        for (int i = 0; i < 11; i++) {
            double a = -0.4 + i / 10.0 * 3.94;
            float c = (float) Math.cos(a);
            float s = (float) Math.sin(a);
            d.put(rod(c * 3.4f, 59 + s * 3, 19, c * 7, 53 + s * 4, 1, 0.9f, 0.4f), i % 2 == 1 ? CREST_B : BONE2);
        }
        d.on(HEEL_TAIL).tube(1.6f, 0.8f, HEEL2, 0, 48, -23, 0, 46, -33, 0, 47, -42);
        for (int i = 0; i < 7; i++) {
            d.put(rod(0, 47, -42, (i - 3) * 2.2f, 48, -52 + Math.abs(i - 3) * 0.8f, 0.6f, 0.3f), i % 2 == 1 ? BONE2 : DARK);
        }
        for (int k = 0; k < 4; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            boolean front = k < 2;
            float[] f = HEEL_FEET[k];
            if (front) {
                d.on(HEEL_LEG + k * 2).put(rod(s * 5, 42, 10, s * 6.4f, 24, 13, 2.4f, 1.7f), HEEL2);
                d.on(HEEL_LEG + k * 2 + 1).put(rod(s * 6.4f, 24, 13, f[0], 3, f[2], 1.7f, 1.2f), HEEL2);
            } else {
                d.on(HEEL_LEG + k * 2).tube(3.4f, 1.9f, HEEL2, s * 5, 44, -18, s * 7.6f, 32, -12, s * 7.4f, 24, -17);
                d.on(HEEL_LEG + k * 2 + 1).tube(1.8f, 1.2f, HEEL2, s * 7.4f, 24, -17, s * 6, 16, -25, f[0], 3, f[2]);
            }
            for (int i = -1; i < 2; i++) {
                d.put(rod(f[0], 2, f[2], f[0] + i * 4, 0.8f, f[2] + 6 - Math.abs(i) * 1.6f, 1, 0.55f), HOOF);
            }
        }
        return d.done(CUBE);
    }

    // The trundler: seven pieces, each with a slice of one ball on its back. Straight, they lie over each other; shut, they are that ball.
    static final int TRUN_MID = 0, TRUN_HEAD = 3, TRUN_LEG = 7, TRUN_FEEL = 21, TRUN_PIECES = 7;
    /** How large the ball is, how high its middle is over the ground while it walks, how far apart the pieces are, and how far each turns to shut. */
    static final float TRUN_ROUND = 16, TRUN_HIGH = 4.5f, TRUN_LONG = 7.8f, TRUN_SHUTS = 0.8976f;

    static Anatomy trundler() {
        Draft d = new Draft();
        float hinge = TRUN_HIGH + 8.1f;
        d.joint(-1, Hurtable.TRUNK, Hide.SHELL, 0, TRUN_HIGH, 0);
        for (int k = 1; k <= 3; k++) {
            d.joint(k == 1 ? TRUN_MID : k - 1, k == 3 ? Hurtable.HEAD : Hurtable.TRUNK, Hide.SHELL, 0, hinge, (k - 0.5f) * TRUN_LONG);
        }
        for (int k = 1; k <= 3; k++) {
            d.joint(k == 1 ? TRUN_MID : k + 2, Hurtable.TRUNK, Hide.SHELL, 0, hinge, -(k - 0.5f) * TRUN_LONG);
        }
        for (int p = 0; p < TRUN_PIECES; p++) {
            for (int s = 1; s >= -1; s -= 2) {
                d.joint(p, Hurtable.TRUNK, Hide.THICK, s * 8, TRUN_HIGH + 2.5f, middle(p));
            }
        }
        for (int s = 1; s >= -1; s -= 2) {
            d.joint(TRUN_HEAD, Hurtable.HEAD, Hide.THICK, s * 2.4f, TRUN_HIGH + 5, middle(TRUN_HEAD) + 8);
        }
        for (int p = 0; p < TRUN_PIECES; p++) {
            float mz = middle(p);
            int salt = p * 3;
            float out = TRUN_ROUND - (p == 0 || p == 2 || p == 5 ? 0 : 0.9f);
            boolean end = p == TRUN_HEAD || p == 6;
            Paint back = (x, y, z) -> {
                double t = Math.abs(Math.atan2(z - mz, y - TRUN_HIGH));
                if (t > 0.47) {
                    return noise(x * 0.5f, y * 0.4f, z * 0.4f) > 0.6f ? 0xa9b6b9 : 0xc5cfd0; // the rim of each is worn pale
                }
                float n = noise(x * 0.21f, y * 0.3f, z * 0.24f + salt);
                return y > TRUN_HIGH + 13 && n > 0.57f ? 0x7f9a86 : n > 0.5f ? 0x71828b : 0x55656f; // and lichen grows where nothing rubs
            };
            d.on(p).put(field(-17, TRUN_HIGH, mz - 12, 17, TRUN_HIGH + 17, mz + 12, (x, y, z) -> {
                float dy = y - TRUN_HIGH;
                float dz = z - mz;
                double r = Math.sqrt(x * x + dy * dy + dz * dz);
                return dy > 0 && r < out && r > out - 2.6f && Math.abs(Math.atan2(dz, dy)) < (end ? 0.56 : 0.6);
            }), back);
            d.put(egg(0, TRUN_HIGH + 5, mz, 9.5f, 5.2f, 5.6f), (x, y, z) -> noise(x * 0.4f, y * 0.4f, z * 0.6f) > 0.55f ? 0xd3b3a8 : 0xc19c94);
            for (int s = 1; s >= -1; s -= 2) {
                int leg = TRUN_LEG + p * 2 + (s > 0 ? 0 : 1);
                d.on(leg).put(rod(s * 7.5f, TRUN_HIGH + 2.5f, mz, s * 9.6f, 0.6f, mz + 0.8f, 1.5f, 0.9f), 0x8d6f68);
            }
        }
        float hz = middle(TRUN_HEAD);
        d.on(TRUN_HEAD).put(egg(0, TRUN_HIGH + 3.4f, hz + 5.4f, 5, 3.8f, 4.2f), 0x8a736e).put(egg(0, TRUN_HIGH + 1.2f, hz + 7.6f, 3, 1.8f, 2.4f), 0x6d5852);
        for (int s = 1; s >= -1; s -= 2) {
            d.put(ball(s * 3.6f, TRUN_HIGH + 5, hz + 8, 1.15f), DARK);
            d.on(TRUN_FEEL + (s > 0 ? 0 : 1)).tube(0.8f, 0.45f, 0x9a807a, s * 2.4f, TRUN_HIGH + 5, hz + 8, s * 5, TRUN_HIGH + 6.5f, hz + 13, s * 8, TRUN_HIGH + 1, hz + 17);
        }
        return d.done(CUBE);
    }

    /** Where the middle of a piece is, from the middle one. */
    static float middle(int p) {
        return p == 0 ? 0 : p <= 3 ? p * TRUN_LONG : (3 - p) * TRUN_LONG;
    }

    // The floater: three sacs of gas over a small body, and seven threads in three pieces each.
    static final int SACS = 0, THREAD = 1, THREADS = 7;

    static Anatomy floater() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.TRUNK, Hide.FLESH, 0, 22, 0);
        for (int t = 0; t < THREADS; t++) {
            double a = t * 0.9;
            for (int p = 0; p < 3; p++) {
                d.joint(p == 0 ? SACS : THREAD + t * 3 + p - 1, Hurtable.LEGS + t, Hide.FLESH, (float) Math.cos(a) * (2 + p * 0.9f), 14 - p * 8, (float) Math.sin(a) * (2 + p * 0.9f));
            }
        }
        float[][] sacs = {{0, 26, 0, 8}, {-6.6f, 22, 2, 5}, {6.2f, 22.5f, -2.5f, 5.5f}};
        d.on(SACS);
        for (float[] s : sacs) {
            d.put(ball(s[0], s[1], s[2], s[3]), SAC);
        }
        for (float[] s : sacs) {
            d.paint(ball(s[0], s[1], s[2], s[3] + 0.3f).where((x, y, z) -> Math.abs(x - s[0]) < 0.5f || Math.abs(z - s[2]) < 0.5f), SACVEIN);
        }
        d.put(egg(0, 15.5f, 0, 3.2f, 2.6f, 3.2f), FLOATERBODY).put(ball(0, 14.8f, 2.8f, 0.85f), glow(0xffe36b, 0.6f));
        for (int t = 0; t < THREADS; t++) {
            double a = t * 0.9;
            float px = (float) Math.cos(a) * 2;
            float py = 14;
            float pz = (float) Math.sin(a) * 2;
            for (int i = 1; i <= 9; i++) {
                float qx = (float) (Math.cos(a) * (2 + i * 0.35) + Math.sin(i * 0.9 + a) * 0.9);
                float qy = 14 - i * 2.7f;
                float qz = (float) (Math.sin(a) * (2 + i * 0.35) + Math.cos(i * 0.8 + a) * 0.9);
                d.on(THREAD + t * 3 + (i - 1) / 3).put(rod(px, py, pz, qx, qy, qz, 0.62f - i * 0.03f, 0.58f - i * 0.03f), i % 3 == 0 ? glow(0xb9f3ff, 0.7f) : glow(0x8b6a8e, 0.12f));
                px = qx;
                py = qy;
                pz = qz;
            }
            d.put(ball(px, py, pz, 0.95f), glow(0xb9f3ff, 1));
        }
        return d.done(CUBE);
    }

    // The Stiltwalker: six legs, a back like a dish with a pond in it, and three trees.
    static final int STILT_BODY = 0, STILT_NECK = 1, STILT_HEAD = 2, STILT_LEG = 3, STILT_FOOT = 15;
    /** How high its ankles are over its soles, in the drawing's units. */
    static final float ANKLE = 9;
    /** Its feet as they stand: left and right, from the front to the back. */
    static final float[][] STILTS = {{66, 0, 102}, {-71, 0, 74}, {76, 0, -14}, {-81, 0, 16}, {71, 0, -72}, {-76, 0, -104}};
    /** How high its back is, where one can walk, and how wide: in the drawing's units. */
    static final float BACK = 334, BACK_X = 56, BACK_Z = 70;
    /** The pond on it: where its middle is and how wide it is. */
    static final float[] PONDS = {6, 14, 32, 38};

    static Anatomy stilt() {
        Draft d = new Draft();
        Paint rock = (x, y, z) -> noise(x * 0.05f, y * 0.05f, z * 0.05f) > 0.55f ? GREYR : MOSS_B;
        Paint leg = mott(GREYR2, GREYR, 0.1f);
        d.joint(-1, Hurtable.TRUNK, Hide.PLATE, 0, 300, 0);
        d.joint(STILT_BODY, Hurtable.HEAD, Hide.PLATE, 0, 304, 60);
        d.joint(STILT_NECK, Hurtable.HEAD, Hide.PLATE, 4, 280, 112);
        for (int k = 0; k < 6; k++) {
            float s = Math.signum(STILTS[k][0]);
            float b = k < 2 ? 1 : k < 4 ? 0 : -1;
            int up = d.joint(STILT_BODY, Hurtable.LEGS + k, Hide.PLATE, s * 26, 288, b * 36);
            d.joint(up, Hurtable.LEGS + k, Hide.PLATE, s * (97 + k * 2), 215, b * 62 + k * 3 - 6);
        }
        for (int k = 0; k < 6; k++) {
            d.joint(STILT_LEG + k * 2 + 1, Hurtable.LEGS + k, Hide.PLATE, STILTS[k][0], ANKLE, STILTS[k][2]);
        }
        d.on(STILT_BODY).put(egg(0, 300, 0, 44, 30, 62), rock).put(egg(0, 286, 8, 34, 24, 46), leg);
        d.put(egg(0, 336, -4, 58, 30, 72).where((x, y, z) -> y < BACK), (x, y, z) -> y > BACK - 4 ? noise(x * 0.09f, 7, z * 0.09f) > 0.6f ? G2 : MOSS_A : noise(x * 0.06f, y * 0.06f, z * 0.06f) > 0.45f ? MOSS_A : GREYR);
        d.cut(egg(PONDS[0], BACK + 2, PONDS[1], PONDS[2] * 1.05f, 7, PONDS[3] * 1.05f)).put(egg(PONDS[0], BACK - 1.6f, PONDS[1], PONDS[2], 4, PONDS[3]).where((x, y, z) -> y < BACK - 1.6f), (x, y, z) -> y > BACK - 3.4f ? SEA2 : MOSS_B);
        for (int i = 0; i < 40; i++) {
            float a = hash(i, 1, 1) * 6.28f;
            float x = (float) Math.cos(a) * 55;
            float z = -4 + (float) Math.sin(a) * 69;
            d.put(rod(x, 331, z, x, 323 - hash(i, 2, 1) * 26, z, 2.2f, 0.8f), i % 2 == 1 ? MOSS_A : MOSS_B);
        }
        float[][] trees = {{-38, 24, 26}, {32, -40, 32}, {4, -54, 20}};
        for (float[] t : trees) {
            d.put(rod(t[0], 316, t[1], t[0], 334 + t[2], t[1], 2.6f, 1.6f), TRUNK).put(egg(t[0], 338 + t[2], t[1], 13, 8, 13), mott(LEAF_A, LEAF_B, 0.3f));
        }
        d.on(STILT_NECK).tube(15, 12, rock, 0, 300, 54, 0, 306, 88, 4, 280, 112);
        d.on(STILT_HEAD).tube(12, 5, rock, 4, 280, 112, 10, 236, 124, 14, 196, 128, 18, 170, 140).put(egg(19, 166, 144, 9, 7, 12), leg);
        d.on(STILT_NECK);
        for (int s = -1; s <= 1; s += 2) {
            d.put(ball(s * 13, 308, 84, 3), glow(0xffe08a, 0.8f));
        }
        for (int k = 0; k < 6; k++) {
            float s = Math.signum(STILTS[k][0]);
            float b = k < 2 ? 1 : k < 4 ? 0 : -1;
            float kx = s * (97 + k * 2);
            float kz = b * 62 + k * 3 - 6;
            d.on(STILT_LEG + k * 2).put(rod(s * 26, 288, b * 36, kx, 215, kz, 8, 6.4f), leg);
            d.on(STILT_LEG + k * 2 + 1).put(ball(kx, 215, kz, 8.4f), rock).put(rod(kx, 215, kz, STILTS[k][0], ANKLE, STILTS[k][2], 6.2f, 3.8f), leg);
            // Four toes, spread wide: it stands on whatever there is.
            float fx = STILTS[k][0];
            float fz = STILTS[k][2];
            d.on(STILT_FOOT + k).put(ball(fx, ANKLE, fz, 4.8f), rock);
            float[][] toes = {{0, 17}, {13, 8}, {-13, 8}, {0, -12}};
            for (float[] toe : toes) {
                d.put(rod(fx, ANKLE - 1, fz, fx + toe[0] * 0.6f, 5, fz + toe[1] * 0.6f, 4, 3.4f), leg).put(rod(fx + toe[0] * 0.6f, 5, fz + toe[1] * 0.6f, fx + toe[0], 1.6f, fz + toe[1], 3.4f, 2), GREYR2);
            }
        }
        return d.done(1.6f);
    }
}
