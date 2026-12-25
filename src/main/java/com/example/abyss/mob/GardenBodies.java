package com.example.abyss.mob;

import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;
import static com.example.abyss.mob.Anatomy.mott;
import static com.example.abyss.mob.Inks.*;

import com.example.abyss.life.Hide;
import com.example.abyss.life.Sculpt.Paint;
import com.example.abyss.mob.Anatomy.Draft;

/** The bodies of what lives among the floating islands, and of the Knocker, after the drawings of the design workshop. */
final class GardenBodies {

    private static final float CUBE = ThroatBodies.CUBE;

    private GardenBodies() {
    }

    // The islehopper: long legs under a small body, and a head on a neck.
    static final int BODY = 0, NECK = 1, HEAD = 2, TAIL = 3, LEG = 4;
    static final float[][] HOPS = {{6.6f, 0.4f, 12}, {-6.6f, 0.4f, 12}, {7.6f, 0.4f, -14}, {-7.6f, 0.4f, -14}};

    static Anatomy hopper() {
        Draft d = new Draft();
        Paint coat = (x, y, z) -> noise(x * 0.5f, y * 0.5f, z * 0.5f) > 0.66f ? CREAM : Inks.HIDE;
        d.joint(-1, Hurtable.TRUNK, Hide.FUR, 0, 72, 0);
        d.joint(BODY, Hurtable.HEAD, Hide.FUR, 0, 75, 10);
        d.joint(NECK, Hurtable.HEAD, Hide.FUR, 0, 96, 19);
        d.joint(BODY, Hurtable.TAIL, Hide.FEATHERS, 0, 73, -12);
        for (int k = 0; k < 4; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            boolean front = k < 2;
            int up = d.joint(BODY, Hurtable.LEGS + k, Hide.FUR, s * (front ? 3.6f : 4), front ? 70 : 69, front ? 8 : -9);
            d.joint(up, Hurtable.LEGS + k, Hide.FUR, s * (front ? 7 : 8.6f), front ? 45 : 49, front ? 13 : -18);
        }
        d.on(BODY).put(egg(0, 72, 0, 5.6f, 6.4f, 12.6f), coat);
        d.on(NECK).tube(3.4f, 2, coat, 0, 75, 10, 0, 86, 16, 0, 96, 19);
        d.on(HEAD).put(egg(0, 98, 22, 2.6f, 2.6f, 4.6f), coat).put(egg(0, 97.2f, 26, 1.5f, 1.4f, 1.6f), HIDE2);
        for (int s = -1; s <= 1; s += 2) {
            d.put(ball(s * 2.3f, 99, 23.4f, 0.9f), EYE);
            d.put(field(s > 0 ? 1 : -15, 96, 14, s > 0 ? 15 : -1, 113, 21, (x, y, z) -> {
                float u = (Math.abs(x) - 8) * 0.75f + (y - 104.6f) * 0.6f;
                float v = -(Math.abs(x) - 8) * 0.6f + (y - 104.6f) * 0.8f;
                return (u / 7.4f) * (u / 7.4f) + (v / 3.4f) * (v / 3.4f) < 1 && Math.abs(z - 18 + u * 0.2f) < 0.75f;
            }), MEMBRANE);
        }
        d.on(TAIL);
        for (int i = 0; i < 9; i++) {
            float a = (i - 4) * 0.2f;
            float s = (float) Math.sin(a);
            d.tube(1.2f, 1.6f, i % 2 == 1 ? CREAM : HIDE2, 0, 73, -12, s * 10, 80, -22, s * 19, 80 + (float) Math.cos(a) * 8, -34);
        }
        for (int k = 0; k < 4; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            boolean front = k < 2;
            float kx = s * (front ? 7 : 8.6f);
            float ky = front ? 45 : 49;
            float kz = front ? 13 : -18;
            d.on(LEG + k * 2).put(rod(s * (front ? 3.6f : 4), front ? 70 : 69, front ? 8 : -9, kx, ky, kz, front ? 2.2f : 2.8f, 1.7f), Inks.HIDE);
            d.on(LEG + k * 2 + 1).tube(front ? 1.7f : 2, 0.9f, Inks.HIDE, kx, ky, kz, s * (front ? 6 : 7), front ? 22 : 24, front ? 9 : -9, HOPS[k][0], 1.4f, HOPS[k][2]);
            d.put(egg(HOPS[k][0], 1, HOPS[k][2] + 1, 2.4f, 1, 3), HOOF);
        }
        return d.done(CUBE);
    }

    // The tumbler: wool all the way round, and a face in it.
    static final int WOOL_BALL = 0, FACE = 1, FOOT = 2;

    static Anatomy tumbler() {
        Draft d = new Draft();
        float r = 19;
        d.joint(-1, Hurtable.TRUNK, Hide.QUILT, 0, r, 0);
        d.joint(WOOL_BALL, Hurtable.HEAD, Hide.FUR, 0, r - 3, r * 0.6f);
        for (int k = 0; k < 4; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            float z = k < 2 ? 0.4f : -0.4f;
            d.joint(WOOL_BALL, Hurtable.LEGS + k, Hide.FUR, s * r * 0.42f, r * 0.3f, z * r);
        }
        d.on(WOOL_BALL).put(field(-r - 3, -3, -r - 3, r + 3, 2 * r + 3, r + 3, (x, y, z) -> Math.sqrt(x * x + (y - r) * (y - r) + z * z) - r - (noise(x * 0.55f + 1, y * 0.55f, z * 0.55f) - 0.5f) * 5 < 0), mott(WOOL, WOOL2, 0.8f));
        for (int i = 0; i < 32; i++) {
            float a = hash(i, 1, 1) * 6.28f;
            float u = hash(i, 1, 2) * 2 - 1;
            float w = (float) Math.sqrt(1 - u * u) * (r + 1.6f);
            float z = (float) Math.sin(a) * w;
            if (z < r * 0.7f) {
                d.put(ball((float) Math.cos(a) * w, r + u * (r + 1.6f), z, 1.1f), i % 3 == 0 ? CROP2 : BEARD);
            }
        }
        d.on(FACE).put(egg(0, r * 0.84f, r * 0.88f, r * 0.36f, r * 0.33f, r * 0.3f), FUR_B);
        for (int s = -1; s <= 1; s += 2) {
            d.put(ball(s * r * 0.17f, r * 0.94f, r * 1.14f, r * 0.07f), WHITE).put(ball(s * r * 0.17f, r * 0.94f, r * 1.19f, r * 0.05f), EYE);
            d.put(rod(s * r * 0.34f, r * 1.05f, r * 0.86f, s * r * 0.62f, r * 0.94f, r * 0.92f, r * 0.09f), FUR_B);
        }
        for (int k = 0; k < 4; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            float z = k < 2 ? 0.4f : -0.4f;
            d.on(FOOT + k).put(rod(s * r * 0.42f, r * 0.2f, z * r, s * r * 0.48f, -r * 0.24f, z * r * 1.1f, r * 0.09f), FUR_B);
        }
        return d.done(CUBE);
    }

    // The Knocker: its hammer is on its right arm.
    static final int KNOCK_HEAD = 1, EAR_L = 2, EAR_R = 3, HAMMER_UP = 4, HAMMER = 5, ARM_UP = 6, ARM = 7, KNOCK_LEG = 8, KNOCK_TAIL = 10;

    static Anatomy knocker() {
        Draft d = new Draft();
        Paint fur = (x, y, z) -> {
            float n = noise(x * 0.35f, y * 0.14f, z * 0.35f);
            return n > 0.62f ? KNK3 : n > 0.34f ? KNK : KNK2;
        };
        d.joint(-1, Hurtable.TRUNK, Hide.THICK, 0, 17, -9);
        d.joint(0, Hurtable.HEAD, Hide.THICK, 0, 42, 5);
        d.joint(KNOCK_HEAD, Hurtable.HEAD, Hide.FLESH, 6, 53, 13);
        d.joint(KNOCK_HEAD, Hurtable.HEAD, Hide.FLESH, -6, 53, 13);
        d.joint(0, Hurtable.LEGS + 2, Hide.THICK, 9, 38, 5);
        d.joint(HAMMER_UP, Hurtable.LEGS + 2, Hide.HORN, 25, 29, 15);
        d.joint(0, Hurtable.LEGS + 3, Hide.THICK, -9, 38, 5);
        d.joint(ARM_UP, Hurtable.LEGS + 3, Hide.THICK, -19, 22, 14);
        d.joint(0, Hurtable.LEGS, Hide.THICK, 10, 12, -2);
        d.joint(0, Hurtable.LEGS + 1, Hide.THICK, -10, 12, -2);
        d.joint(0, Hurtable.TAIL, Hide.THICK, 0, 12, -20);
        d.on(0).put(egg(0, 17, -9, 13, 14, 13), fur).put(rod(0, 20, -7, 0, 40, 3, 12.4f, 10), fur);
        for (int i = 0; i < 70; i++) {
            float a = hash(i, 1, 2) * 6.28f;
            float t = hash(i, 2, 2);
            float y = 14 + t * 28;
            float r = 13.4f - t * 2.6f;
            float cz = -9 + t * 12;
            float x = (float) Math.cos(a) * r;
            float z = cz + (float) Math.sin(a) * r;
            d.put(rod(x * 0.94f, y, z, x * 1.1f, y - 7 - hash(i, 3, 2) * 5, z + (z - cz) * 0.12f, 1.1f, 0.35f), i % 3 == 0 ? KNK3 : KNK2);
        }
        float hx = 0;
        float hy = 50;
        float hz = 15;
        d.on(KNOCK_HEAD).put(rod(0, 40, 3, hx, hy, hz, 8.4f, 7), fur).put(egg(hx, hy, hz, 9, 8.2f, 9), fur).put(egg(hx, hy - 2.6f, hz + 8, 5.4f, 4.8f, 5.4f), mott(FLESH, FLESH2, 0.5f));
        d.put(egg(hx, hy - 0.8f, hz + 13, 1.8f, 1.4f, 1.2f), DARK).paint(box(hx - 4, hy - 6, hz + 8, hx + 4, hy - 4.8f, hz + 14), DARK);
        for (int s = -1; s <= 1; s += 2) {
            d.put(rod(hx + s * 0.8f, hy - 5, hz + 12.2f, hx + s * 0.8f, hy - 8.4f, hz + 12.4f, 0.75f, 0.55f), Inks.HORN).put(ball(hx + s * 4.6f, hy + 2.2f, hz + 7, 1.5f), BLIND);
        }
        for (int k = 1; k >= -1; k -= 2) {
            float ex = hx + k * 15;
            float ey = hy + 10;
            float ez = hz - 2;
            d.on(k > 0 ? EAR_L : EAR_R).dish(ex, ey, ez, k * 0.45f, 0.25f, 0.9f, 16, (x, y, z) -> {
                double far = Math.sqrt((x - ex) * (x - ex) + (y - ey) * (y - ey) + (z - ez) * (z - ez)) / 16;
                return far > 0.88 ? KNK : Math.floorMod((int) (far * 6), 2) == 1 ? Inks.EAR : FLESH3;
            }, 0.02f, 0.8f);
            d.put(rod(hx + k * 6, hy + 5, hz, ex, ey - 0.4f, ez - 1, 2.6f, 1.6f), KNK);
        }
        d.on(HAMMER_UP).put(rod(9, 38, 5, 25, 29, 15, 4.4f, 3.4f), fur);
        d.on(HAMMER).put(rod(25, 29, 15, 22, 31, 29, 3.4f, 2.6f), fur).put(rod(22, 31, 29, 17, 37, 40, 1.5f, 1.7f), Inks.HORN).put(egg(17, 37, 40, 3.9f, 3.6f, 3.9f), mott(Inks.BONE, BONE2, 0.6f));
        for (int s = -1; s <= 1; s += 2) {
            d.put(rod(22, 31, 29, 22 + s * 3, 34, 32, 1, 0.5f), KNK3);
        }
        d.on(ARM_UP).put(rod(-9, 38, 5, -19, 22, 14, 4.4f, 3.5f), fur);
        d.on(ARM).put(rod(-19, 22, 14, -14, 4, 24, 3.5f, 2.6f), fur);
        for (int i = -1; i < 2; i++) {
            d.put(rod(-14, 3, 24, -14 + i * 2.6f, 1.4f, 30, 1.1f, 0.6f), KNK3);
        }
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? 1 : -1;
            d.on(KNOCK_LEG + k).put(egg(s * 10, 10, -2, 6, 9, 10), fur).put(egg(s * 11, 2.4f, 8, 3.6f, 2.4f, 7), KNK2);
            for (int i = -1; i < 2; i++) {
                d.put(rod(s * 11 + i * 2, 1.4f, 13, s * 11 + i * 2.4f, 0.8f, 17, 0.9f, 0.4f), Inks.HORN);
            }
        }
        d.on(KNOCK_TAIL);
        float[] p = {0, 12, -20};
        for (int i = 1; i < 12; i++) {
            float t = i / 11f;
            float[] n = {(float) Math.sin(t * 2.6) * 22, 6 + (float) Math.sin(t * 3) * 6, -20 - t * 30 + t * t * 8};
            d.put(rod(p[0], p[1], p[2], n[0], n[1], n[2], 4 + (float) Math.sin(t * 3) * 3), mott(KNK, KNK2, 0.7f));
            p = n;
        }
        return d.done(CUBE);
    }
}
