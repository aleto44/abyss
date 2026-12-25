package com.example.abyss.mob;

import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

import com.example.abyss.life.Figure;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Sculpt.Form;
import com.example.abyss.life.Sculpt.Paint;

/**
 * The bodies of what lives in the two uppermost layers, after the drawings of the design workshop: about 32 units to a block, y up, looking along z.
 * Each says in constants which joint is which; what hangs on what is with whoever moves it ({@link Rig}).
 */
public final class Bodies {

    /** Blocks a unit, and the edge of the finest cube in units: a 48th of a block, as for people. */
    static final float UNIT = 1.8f / 58;
    private static final float CUBE = 1 / 48f / UNIT;

    static final int HORN = 0xcbb78f;
    private static final int DARK = 0x17130f, EYE = 0x1b1512, HOOF = 0x3a3029;

    private Bodies() {
    }

    private static Paint mottled(int a, int b, float size) {
        return (x, y, z) -> noise(x * size, y * size, z * size) > 0.5f ? a : b;
    }

    /** Rods from point to point, getting thinner or thicker. */
    private static void tube(Sculpt q, float r0, float r1, Paint p, float... points) {
        int n = points.length / 3 - 1;
        for (int i = 0; i < n; i++) {
            int o = i * 3;
            q.put(rod(points[o], points[o + 1], points[o + 2], points[o + 3], points[o + 4], points[o + 5], r0 + (r1 - r0) * i / n, r0 + (r1 - r0) * (i + 1) / n), p);
        }
    }

    // ------------------------------------------------------------------ four legs

    /** Body, neck, head, tail, then per leg what is above the knee and what is below it: front left, front right, hind left, hind right. */
    static final int BODY = 0, NECK = 1, HEAD = 2, TAIL = 3, LEG = 4, FOUR_LEGGED = 12;
    static final int[] ON_FOUR = {-1, 0, 1, 0, 0, 4, 0, 6, 0, 8, 0, 10};

    static final int WOOL = 0xe6dcc6, WOOL2 = 0xcfc3aa;

    /** One of them standing as it was made, for a drawing. */
    public static Figure of(com.example.abyss.item.Creature c) {
        return switch (c) {
            case STAIRGOAT -> goat();
            case CLIFF_TERN -> tern();
            case SNUFFER -> snuffer();
            case PACKWEARER -> packwearer();
            case GLIM -> glim();
            case MOSS_OX -> ox();
            case CURTAIN_CAT -> cat();
            case LAMPMOTH -> moth();
            case STUMP -> stump();
            case FOLLOWER -> follower();
            default -> throw new IllegalArgumentException("not one of these: " + c);
        };
    }

    /** The goat of the stairs: small feet close together under it, and horns that go right round. */
    static Figure goat() {
        Sculpt q = new Sculpt();
        q.joint(0, 26, 0);
        q.joint(0, 31, 11);
        q.joint(0, 41, 17.6f);
        q.joint(0, 31, -14);
        for (int k = 0; k < 4; k++) {
            float s = k % 2 == 0 ? 1 : -1;
            q.joint(s * 3.9f, 23, k < 2 ? 8 : -8.6f);
            q.joint(s * 3.9f, 12.6f, k < 2 ? 7 : -10.4f);
        }
        Paint coat = mottled(WOOL, WOOL2, 0.6f);
        q.on(BODY).put(egg(0, 26, -1, 7.4f, 8.4f, 14), coat).put(egg(0, 30, 8, 6.6f, 7.6f, 7), coat);
        for (int i = 0; i < 22; i++) {
            // Shaggy underneath.
            float a = hash(i, 1, 3) * 6.28f;
            float x = (float) Math.cos(a) * 6.2f;
            float z = -1 + (float) Math.sin(a) * 12;
            q.put(rod(x, 23, z, x * 1.04f, 17.4f - hash(i, 2, 3) * 3.4f, z, 1.2f, 0.4f), WOOL2);
        }
        q.on(NECK).put(rod(0, 31, 11, 0, 40, 17, 4.8f, 3.2f), coat);
        for (int i = 0; i < 6; i++) {
            q.put(rod((i % 3 - 1) * 2.2f, 34 + i, 14 + i * 0.6f, (i % 3 - 1) * 2.4f, 28.6f + i, 15 + i * 0.6f, 1.1f, 0.4f), WOOL2);
        }
        q.on(HEAD).put(egg(0, 42, 20, 3.2f, 3.3f, 5), 0xefe3c8).put(egg(0, 40.6f, 24.4f, 2, 1.9f, 2.2f), 0xa98a63);
        for (int i = 0; i < 4; i++) {
            q.put(rod((float) Math.sin(i * 2) * 1.2f, 39, 21 + i, (float) Math.sin(i * 2) * 1.4f, 33, 20 + i, 0.9f, 0.3f), 0xefe3c8);
        }
        for (int s = -1; s <= 1; s += 2) {
            float px = s * 1.9f, py = 44.6f, pz = 18;
            for (int i = 1; i < 9; i++) {
                double a = i * 0.42;
                float rx = s * (1.9f + i * 1.05f);
                float ry = 44 + (float) Math.sin(a) * 8.6f;
                float rz = 18 - (1 - (float) Math.cos(a)) * 8.4f;
                q.put(rod(px, py, pz, rx, ry, rz, 2.1f - i * 0.17f, 1.95f - i * 0.17f), i % 2 == 0 ? 0x8a6d4c : HORN);
                px = rx;
                py = ry;
                pz = rz;
            }
            q.put(ball(s * 2.9f, 42.8f, 20.8f, 0.75f), EYE).put(rod(s * 3, 43, 17, s * 6.4f, 42, 15.6f, 1.1f, 0.6f), WOOL2);
        }
        q.on(TAIL).put(rod(0, 31, -14, 0, 33.4f, -17.6f, 1.8f, 0.8f), WOOL);
        for (int k = 0; k < 4; k++) {
            float s = k % 2 == 0 ? 1 : -1;
            float z = k < 2 ? 8 : -8.6f;
            float kz = k < 2 ? 7 : -10.4f;
            float foot = k < 2 ? 7 : -8;
            q.on(LEG + k * 2).put(rod(s * 3.9f, 23, z, s * 3.9f, 12.6f, kz, k < 2 ? 2.7f : 3.7f, 1.5f), WOOL2);
            q.on(LEG + k * 2 + 1).put(rod(s * 3.9f, 12.6f, kz, s * 3.9f, 1.6f, foot, 1.45f, 1.1f), WOOL2);
            for (int c = -1; c <= 1; c += 2) {
                q.put(rod(s * 3.9f + c, 1.1f, foot + 0.6f, s * 3.9f + c * 1.2f, 0.8f, foot + 2.2f, 1.1f, 0.8f), HOOF);
            }
        }
        return q.finish(CUBE);
    }

    static final int FUR_A = 0x6d4a35, FUR_B = 0x533728;

    /** A hill that walks: moss and small plants on its back, a skirt of the same down its sides, and horns to keep others off. */
    static Figure ox() {
        Sculpt q = new Sculpt();
        q.joint(0, 46, 0);
        q.joint(0, 48, 28);
        q.joint(0, 36, 46);
        q.joint(0, 46, -40);
        for (int k = 0; k < 4; k++) {
            float s = k % 2 == 0 ? 1 : -1;
            q.joint(s * 14, 36, k < 2 ? 20 : -24);
            q.joint(s * 14.6f, 17, k < 2 ? 20 : -26);
        }
        Paint fur = mottled(FUR_A, FUR_B, 0.3f);
        Paint moss = (x, y, z) -> {
            float n = noise(x * 0.25f, y * 0.25f, z * 0.25f);
            return n > 0.62f ? 0x6b8c3b : n > 0.3f ? 0x557330 : 0x3e692c;
        };
        q.on(BODY).put(egg(0, 44, -4, 24, 21, 38), fur).put(egg(0, 56, 14, 20, 16, 20), fur);
        q.put(egg(0, 44, -4, 24.6f, 21.6f, 38.6f).shell(1.4f).where((x, y, z) -> y > 46 - noise(x * 0.15f, 1, z * 0.15f) * 12), moss);
        q.put(egg(0, 56, 14, 20.6f, 16.6f, 20.6f).shell(1.4f).where((x, y, z) -> y > 50), moss);
        for (int i = 0; i < 64; i++) {
            float a = hash(i, 1, 1) * 6.28f;
            float x = (float) Math.cos(a) * 23.6f;
            float z = -4 + (float) Math.sin(a) * 37;
            if (z < 30) {
                float l = 7 + hash(i, 2, 1) * 15;
                q.put(rod(x, 42, z, x * 1.03f, 42 - l, z, 1.3f, 0.4f), i % 3 == 0 ? 0x6b8c3b : 0x557330);
            }
        }
        for (int i = 0; i < 26; i++) {
            float x = (hash(i, 3, 1) - 0.5f) * 32;
            float z = -30 + hash(i, 4, 1) * 46;
            float y = 62 + (z > 0 ? 8 : 0) - x * x * 0.022f - (z + 4) * (z + 4) * 0.004f;
            q.put(rod(x, y - 6, z, x + 1, y + 4 + hash(i, 5, 1) * 5, z, 0.8f, 0.5f), 0x4f7f35);
            if (i % 4 == 0) {
                q.put(egg(x + 1, y + 7, z, 2.4f, 1.3f, 2.4f), i % 8 == 0 ? 0xd3b48a : 0xc77f86);
            } else {
                q.put(egg(x + 1, y + 7, z, 2.2f, 1.7f, 1.4f), 0x8fb24a);
            }
        }
        // A little fir that has taken root over its shoulders.
        q.put(rod(5, 70, 8, 6, 88, 7, 1, 0.5f), 0x5f4630);
        for (int i = 0; i < 4; i++) {
            q.put(egg(5.6f, 75 + i * 4, 7.6f, 5 - i * 1.1f, 1.6f, 5 - i * 1.1f), i % 2 == 0 ? 0x3e692c : 0x4f7f35);
        }
        q.on(NECK).put(rod(0, 48, 28, 0, 36, 46, 14.6f, 11), fur).put(rod(0, 48, 28, 0, 36, 46, 15, 11.6f).shell(1.2f).where((x, y, z) -> y > 45), moss);
        for (int i = 0; i < 14; i++) {
            float x = (hash(i, 6, 1) - 0.5f) * 17;
            q.put(rod(x, 31, 36 + i % 4 * 2, x, 20 - hash(i, 7, 1) * 6, 37 + i % 4 * 2, 1.4f, 0.5f), FUR_B);
        }
        q.on(HEAD).put(egg(0, 33, 50, 10, 9.4f, 11), fur).put(egg(0, 27, 57, 9.4f, 7.6f, 9), mottled(0xa98a63, 0x8a6d4c, 0.4f)).put(egg(0, 24, 63, 8.6f, 6, 5), 0x8a6d4c);
        for (int s = -1; s <= 1; s += 2) {
            q.put(ball(s * 4, 26.4f, 67, 1.3f), DARK).put(ball(s * 9, 35, 55, 1.7f), EYE).put(rod(s * 11, 38, 45, s * 21, 34, 43, 3, 1.4f), FUR_B);
            tube(q, 4.2f, 1.2f, (x, y, z) -> (int) Math.floor(Math.abs(x) * 0.6f) % 3 == 0 ? 0xb39f79 : HORN, s * 8, 42, 47, s * 19, 45, 50, s * 28, 43, 58, s * 31, 49, 65);
        }
        q.on(TAIL).put(rod(0, 46, -40, 0, 22, -46, 2, 1), FUR_B).put(egg(0, 18, -46, 2.6f, 5, 2.6f), 0x557330);
        for (int k = 0; k < 4; k++) {
            float s = k % 2 == 0 ? 1 : -1;
            float z = k < 2 ? 20 : -24;
            float kz = k < 2 ? 20 : -26;
            q.on(LEG + k * 2).put(rod(s * 14, 36, z, s * 14.6f, 17, kz, 9.4f, 6.6f), fur);
            q.on(LEG + k * 2 + 1).put(rod(s * 14.6f, 17, kz, s * 14.6f, 5, z, 6.4f, 6.6f), fur);
            q.put(rod(s * 14.6f, 3, z, s * 14.6f, 3, z + 2, 7.4f).where((x, y, zz) -> y < 4.6f && y > 0), HOOF);
        }
        return q.finish(CUBE);
    }

    /** The cat of the curtains, striped like hanging moss: the same bones and a tail in three parts that it hangs by. */
    static final int TAIL2 = 12, TAIL3 = 13, CAT = 14;
    static final int[] ON_CAT = {-1, 0, 1, 0, 0, 4, 0, 6, 0, 8, 0, 10, 3, 12};

    static Figure cat() {
        Sculpt q = new Sculpt();
        q.joint(0, 25, 0);
        q.joint(0, 26, 16);
        q.joint(0, 27, 25);
        q.joint(0, 27, -19);
        for (int k = 0; k < 4; k++) {
            float s = k % 2 == 0 ? 1 : -1;
            q.joint(s * 5, 24, k < 2 ? 13 : -15);
            q.joint(s * 5.6f, 12.6f, k < 2 ? 10 : -20);
        }
        q.joint(0, 27, -34);
        q.joint(0, 27, -49);
        Paint fur = (x, y, z) -> Math.sin(z * 0.55f + noise(x * 0.2f, y * 0.2f, z * 0.1f) * 5) > 0.35 ? 0x557330 : noise(x * 0.4f, y * 0.4f, z * 0.2f) > 0.5f ? 0x634a34 : 0x6b8c3b;
        q.on(BODY).put(rod(0, 25.6f, -16, 0, 24.6f, 0, 7, 5.8f), fur).put(rod(0, 24.6f, 0, 0, 25, 14, 5.8f, 7.6f), fur);
        for (int i = 0; i < 60; i++) {
            // Strands of moss hanging from it, longest along the back and the flanks.
            float z = -20 + hash(i, 1, 7) * 38;
            float a = (hash(i, 2, 7) - 0.5f) * 3.4f;
            float x = (float) Math.sin(a) * 6.8f;
            float y = 25 + (float) Math.cos(a) * 6.8f;
            float l = 5 + hash(i, 3, 7) * 7;
            q.put(rod(x, y, z, x * 1.16f, y - l, z - 1.6f, 0.95f, 0.35f), i % 3 == 0 ? 0x4f7f35 : i % 3 == 1 ? 0x557330 : 0x3e692c);
            if (i % 9 == 0) {
                q.put(egg(x * 1.2f, y - l, z - 1.6f, 1.8f, 0.8f, 1.4f), 0x8fb24a);
            }
        }
        q.on(NECK).put(rod(0, 26, 14, 0, 27, 25, 6, 5), fur);
        q.on(HEAD).put(egg(0, 28, 29, 6, 5, 5.8f), fur).put(egg(0, 25.8f, 33.4f, 3.7f, 2.6f, 2.8f), 0x634a34).put(egg(0, 27, 35.8f, 1.2f, 0.8f, 0.8f), DARK);
        for (int s = -1; s <= 1; s += 2) {
            q.put(ball(s * 3.1f, 29.4f, 33.2f, 1.4f), glow(0xffe36b, 0.8f)).put(box(s * 3.1f - 0.4f, 28.2f, 34, s * 3.1f + 0.4f, 30.8f, 35.2f), DARK);
            q.put(rod(s * 4.4f, 32, 27, s * 7.6f, 35, 24.6f, 1.9f, 0.4f), fur).put(rod(s * 7.6f, 35, 24.6f, s * 9.6f, 32, 22, 0.8f, 0.3f), 0x4f7f35);
            q.put(rod(s * 1.7f, 24.2f, 35, s * 1.8f, 21.8f, 35.2f, 0.7f, 0.35f), 0xe8e4da);
        }
        q.on(TAIL).put(rod(0, 27, -19, 0, 27, -34, 3.4f, 2.4f), fur);
        q.on(TAIL2).put(rod(0, 27, -34, 0, 27, -49, 2.4f, 1.8f), fur);
        q.on(TAIL3).put(rod(0, 27, -49, 0, 27, -64, 1.8f, 1.2f), fur).put(egg(1.6f, 27, -60, 2.4f, 0.9f, 1.8f), 0x8fb24a).put(egg(-1.6f, 27, -64, 2.2f, 0.9f, 1.8f), 0x4f7f35);
        for (int k = 0; k < 4; k++) {
            float s = k % 2 == 0 ? 1 : -1;
            float kz = k < 2 ? 10 : -20;
            float foot = k < 2 ? 14 : -14;
            q.on(LEG + k * 2).put(rod(s * 5, 24, k < 2 ? 13 : -15, s * 5.6f, 12.6f, kz, k < 2 ? 3.8f : 4.8f, 2.4f), fur);
            q.on(LEG + k * 2 + 1).put(rod(s * 5.6f, 12.6f, kz, s * 5.6f, 2, foot, 2.3f, 1.9f), fur).put(egg(s * 5.6f, 1.6f, foot + 1.6f, 2.6f, 1.6f, 3.2f), 0x634a34);
            for (int c = -1; c <= 1; c++) {
                q.put(rod(s * 5.6f + c * 1.5f, 1.2f, foot + 4, s * 5.6f + c * 1.7f, 0.7f, foot + 6, 0.7f, 0.35f), HORN);
            }
        }
        return q.finish(CUBE);
    }

    /** What follows: long, hairless and pale, its hind end lower than its shoulders, and where a face would be a nose like a folded leaf. The arms end in fingers. */
    static final int HAND = 12, FOLLOWER = 16;
    static final int[] ON_FOLLOWER = {-1, 0, 1, 0, 0, 4, 0, 6, 0, 8, 0, 10, 5, 7, 9, 11};
    static final int PALE = 0xb3a79d, PALE2 = 0x988b84, PALE3 = 0x6d605c;

    static Figure follower() {
        Sculpt q = new Sculpt();
        q.joint(0, 36, 0);
        q.joint(0, 36, 19);
        q.joint(0, 24, 36);
        q.joint(0, 33, -28);
        for (int k = 0; k < 4; k++) {
            float s = k % 2 == 0 ? 1 : -1;
            q.joint(s * 7, k < 2 ? 36 : 32, k < 2 ? 15 : -23);
            q.joint(s * (k < 2 ? 15 : 13), k < 2 ? 23 : 21, k < 2 ? 5 : -10);
        }
        for (int k = 0; k < 4; k++) {
            float s = k % 2 == 0 ? 1 : -1;
            q.joint(s * 10.6f, 3, k < 2 ? 25 : -27);
        }
        Paint skin = (x, y, z) -> Math.sin(z * 0.8f + Math.abs(x) * 0.25f) > 0.72 && Math.abs(x) > 3.4f && z > -8 && z < 16 ? PALE3 : noise(x * 0.3f, y * 0.3f, z * 0.3f) > 0.55f ? PALE : PALE2;
        q.on(BODY);
        tube(q, 6, 8.4f, skin, 0, 30, -26, 0, 35, -12, 0, 37, 4, 0, 35, 18);
        q.put(egg(0, 32, -23, 7.4f, 6.4f, 7.6f), skin);
        for (int i = 0; i < 13; i++) {
            float t = i / 12f;
            float z = -27 + t * 46;
            float y = 37 + (float) Math.sin(t * 3) * 6;
            q.put(rod(0, y, z, 0, y + 3.7f, z - 1.6f, 1.5f, 0.6f), PALE3);
        }
        q.on(NECK);
        tube(q, 5.4f, 3.8f, skin, 0, 35, 17, 0, 32, 28, 0, 25, 37);
        for (int i = 0; i < 5; i++) {
            q.put(rod(0, 40.4f - i * 2.6f, 21 + i * 3.4f, 0, 43 - i * 2.6f, 21.6f + i * 3.4f, 1, 0.5f), PALE3);
        }
        q.on(HEAD).put(egg(0, 23, 42, 5.8f, 5, 9), skin);
        // The leaf: folds round a hole.
        q.put(egg(0, 24, 50.6f, 7.6f, 7.4f, 2.1f), (x, y, z) -> (int) Math.floor((Math.atan2(y - 24, x) + 4) * 4.2) % 2 == 0 ? 0xc77f86 : 0xa97f70);
        q.put(egg(0, 24.4f, 52.4f, 2.2f, 2.8f, 1.2f), DARK).cut(field(-5, 18, 45, 5, 20.4f, 52, (x, y, z) -> Math.abs(y - 19.4f) < 0.8f));
        for (int i = 0; i < 6; i++) {
            q.put(rod((i - 2.5f) * 1.4f, 20.4f, 48.4f, (i - 2.5f) * 1.5f, 18.4f, 48.8f, 0.5f, 0.3f), 0xe8e4da);
        }
        for (int s = -1; s <= 1; s += 2) {
            q.put(ball(s * 5, 26, 44.6f, 1.2f), EYE).put(ball(s * 5.5f, 26.3f, 45, 0.55f), glow(0xff9e4a, 0.5f)).put(rod(s * 4.2f, 26.6f, 37, s * 7.4f, 29, 32, 1.7f, 0.5f), PALE3);
        }
        q.on(TAIL).put(rod(0, 32, -28, 0, 26, -34, 2.2f, 0.8f), skin);
        for (int k = 0; k < 4; k++) {
            float s = k % 2 == 0 ? 1 : -1;
            float kx = s * (k < 2 ? 15 : 13);
            float ky = k < 2 ? 23 : 21;
            float kz = k < 2 ? 5 : -10;
            float fz = k < 2 ? 25 : -27;
            q.on(LEG + k * 2).put(rod(s * 7, k < 2 ? 36 : 32, k < 2 ? 15 : -23, kx, ky, kz, 4.2f, 2.5f), skin);
            q.on(LEG + k * 2 + 1).put(rod(kx, ky, kz, s * 10.6f, 3, fz, 2.5f, 1.7f), skin).put(ball(kx, ky, kz, 2.9f), PALE2);
            q.on(HAND + k).put(egg(s * 10.6f, 2, fz + 1.6f, 2.7f, 1.6f, 3), PALE2);
            for (int c = -1; c <= 2; c++) {
                float x = s * 10.6f + (c - 0.5f) * 1.9f;
                q.put(rod(x, 1.6f, fz + 3, x + (c - 0.5f) * 0.9f, 2.4f, fz + 7, 0.95f, 0.75f), PALE2).put(rod(x + (c - 0.5f) * 0.9f, 2.4f, fz + 7, x + (c - 0.5f) * 1.1f, 0.6f, fz + 11, 0.75f, 0.35f), k < 2 ? HOOF : PALE3);
            }
        }
        return q.finish(CUBE);
    }

    // ------------------------------------------------------------------ the one that swallows lamps

    /** Body, lower jaw, what it has in its throat, tail, two eyes, then the four legs. */
    static final int JAW = 1, THROAT = 2, SNUFF_TAIL = 3, LID = 4, SNUFF_LEG = 6, SNUFFER = 14;
    static final int[] ON_SNUFFER = {-1, 0, 1, 0, 0, 0, 0, 6, 0, 8, 0, 10, 0, 12};
    static final int THROAT_A = 0x5a3a38, THROAT_B = 0x4a3436, THROAT_C = 0x3a2c30;

    /** Wide, slow and damp: more mouth than anything else. */
    static Figure snuffer() {
        Sculpt q = new Sculpt();
        q.joint(0, 17, -10);
        q.joint(0, 17, 2);
        q.joint(0, 12, 10);
        q.joint(0, 14, -34);
        q.joint(11, 31, 12);
        q.joint(-11, 31, 12);
        for (int k = 0; k < 4; k++) {
            float s = k % 2 == 0 ? 1 : -1;
            q.joint(s * 14, k < 2 ? 13 : 15, k < 2 ? 3 : -25);
            q.joint(s * (k < 2 ? 26 : 28), k < 2 ? 13 : 17, k < 2 ? 5 : -22);
        }
        Paint skin = (x, y, z) -> {
            float n = noise(x * 0.24f, y * 0.24f, z * 0.24f);
            return n > 0.7f ? 0x4d6470 : n > 0.42f ? 0x2c3440 : 0x1f2530;
        };
        q.on(BODY).put(egg(0, 17, -14, 20, 15, 25), skin).put(egg(0, 22, -10, 14, 13, 18), skin).put(egg(0, 24, 13, 20.4f, 9.6f, 17.4f), skin);
        q.cut(egg(0, 17.6f, 20, 18, 7.8f, 16)).cut(field(-24, 0, -2, 24, 17, 34, (x, y, z) -> z > 1));
        q.paint(egg(0, 17.6f, 20, 19.6f, 9.4f, 17.6f), (x, y, z) -> y < 26 && z < 27 ? 0x7e4a4c : Sculpt.NONE);
        for (int i = 0; i < 26; i++) {
            // Warts down the back.
            float x = (hash(i, 1, 5) - 0.5f) * 28;
            float z = -34 + hash(i, 2, 5) * 44;
            float y = 17 + 14.6f * (float) Math.sqrt(Math.max(0, 1 - x * x / 400 - (z + 14) * (z + 14) / 625)) + (z > -26 && z < 6 && Math.abs(x) < 12 ? 3 : 0);
            q.put(ball(x, y, z, 1.2f + hash(i, 3, 5) * 1.4f), i % 3 == 0 ? 0x6d8890 : 0x4d6470);
        }
        q.on(JAW).put(egg(0, 10, 14, 19.4f, 9.6f, 17.4f), (x, y, z) -> y > 13 ? skin.at(x, y, z) : THROAT_B);
        q.cut(egg(0, 17, 19, 17, 8.4f, 16.4f)).cut(field(-24, 17, -6, 24, 30, 36, (x, y, z) -> true));
        q.paint(egg(0, 17, 19, 18.4f, 9.8f, 18), (x, y, z) -> z < 27 ? 0x7e4a4c : Sculpt.NONE);
        q.on(THROAT).put(egg(0, 11, 13, 17.6f, 8.6f, 15.4f).where((x, y, z) -> y < 14.4f), (x, y, z) -> {
            double d = Math.sqrt(x * x + (y - 9) * (y - 9) + (z - 22) * (z - 22) * 0.6);
            return Math.abs(noise(x * 0.16f, y * 0.16f, z * 0.16f) - 0.5f) < 0.045f ? THROAT_C : d < 9 ? THROAT_A : THROAT_B;
        });
        q.on(SNUFF_TAIL).put(rod(0, 14, -34, 0, 6, -54, 10, 3), skin).put(field(-1, 3, -58, 1, 19, -32, (x, y, z) -> y < 15 + (z + 34) * 0.3f + 4), 0x4d6470);
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? 1 : -1;
            q.on(LID + k).put(ball(s * 11, 31, 13, 4.8f), skin).put(ball(s * 12.4f, 32, 15.4f, 3.5f), glow(0xc9a24a, 0.18f)).put(box(s * 12.4f - 3, 31.4f, 17, s * 12.4f + 3, 32.8f, 20), DARK);
        }
        for (int k = 0; k < 4; k++) {
            float s = k % 2 == 0 ? 1 : -1;
            float kx = s * (k < 2 ? 26 : 28);
            float ky = k < 2 ? 13 : 17;
            float kz = k < 2 ? 5 : -22;
            float fx = s * (k < 2 ? 25 : 27);
            float fz = k < 2 ? 13 : -13;
            q.on(SNUFF_LEG + k * 2).put(rod(s * 14, k < 2 ? 13 : 15, k < 2 ? 3 : -25, kx, ky, kz, k < 2 ? 5 : 7, k < 2 ? 3.4f : 4), skin);
            q.on(SNUFF_LEG + k * 2 + 1).put(rod(kx, ky, kz, fx, 3, fz, k < 2 ? 3.4f : 4, 2.5f), skin);
            for (int c = -1; c <= 1; c++) {
                float ex = fx + c * 3.6f;
                float ez = fz + 8 - Math.abs(c) * 2;
                q.put(rod(fx, 1.7f, fz, ex, 1.2f, ez, 1.6f, 1.1f), 0x2c3440).put(ball(ex, 1.5f, ez, 1.7f), 0x4d6470);
            }
        }
        return q.finish(CUBE);
    }

    // ------------------------------------------------------------------ the stump that isn't

    /** Body, head, lower jaw, the two wings that are its bark when they are shut, the feet, and the crest that is the broken top. */
    static final int STUMP_HEAD = 1, STUMP_JAW = 2, WING = 3, STUMP_LEG = 5, STUMP = 9;
    static final int[] ON_STUMP = {-1, 0, 1, 0, 0, 0, 5, 0, 7};
    /** Where its toes are when it stands. */
    static final float STUMP_FOOT_X = 6, STUMP_FOOT_Z = 5;

    /** Bark. */
    private static int bark(float x, float y, float z) {
        float n = noise(x * 0.36f, y * 0.05f, z * 0.36f);
        return n > 0.66f ? 0x8f8a7e : n > 0.5f ? 0x8a7763 : n > 0.33f ? 0x6f5d4b : 0x533728;
    }

    /** How far the bark stands from the middle at a height and an angle. */
    private static float girth(float y, double a) {
        float r = 14.6f * (1 - y / 64 * 0.24f) + (float) Math.sin(a * 5 + 5) * 1.1f + (float) Math.sin(a * 11 + 5) * 0.6f;
        return r + (y < 9 ? (9 - y) * (9 - y) * 0.085f * (1 + 0.7f * (float) Math.sin(a * 4 + 5)) : 0);
    }

    static Figure stump() {
        Sculpt q = new Sculpt();
        Paint bark = Bodies::bark;
        q.joint(0, 30, 0);
        q.joint(0, 44, 2);
        q.joint(0, 42, 4);
        q.joint(9, 34, -11);
        q.joint(-9, 34, -11);
        for (int s = 1; s >= -1; s -= 2) {
            q.joint(s * STUMP_FOOT_X, 17, -3);
            q.joint(s * STUMP_FOOT_X, 9, -6);
        }
        q.on(BODY).put(rod(0, 17, -4, 0, 40, 0, 9.6f, 10), bark);
        for (int i = 0; i < 40; i++) {
            // Feathers that hang like loose bark.
            float a = hash(i, 1, 9) * 6.28f;
            float y = 14 + hash(i, 2, 9) * 24;
            float x = (float) Math.cos(a) * 9.6f;
            float z = -2 + (float) Math.sin(a) * 9.6f;
            q.put(rod(x, y, z, x * 1.12f, y - 6, z * 1.12f, 1.5f, 0.5f), i % 2 == 0 ? 0x6f5d4b : 0x533728);
        }
        q.on(STUMP_HEAD).put(egg(0, 49, 4, 13, 10, 11), bark).put(egg(0, 45, 9, 12, 7, 10.6f), bark);
        q.cut(egg(0, 41.6f, 13, 10.6f, 6.6f, 11)).cut(field(-20, 30, 0, 20, 42.4f, 26, (x, y, z) -> z > 3));
        q.paint(egg(0, 41.6f, 13, 11.8f, 7.8f, 12), (x, y, z) -> z < 17 ? 0x7e2430 : Sculpt.NONE);
        // The crest: a broken top.
        for (int i = 0; i < 9; i++) {
            float a = i * 0.7f;
            float x = (float) Math.cos(a) * 9;
            float z = (float) Math.sin(a) * 6 + 1;
            q.put(rod(x * 0.8f, 54, z, x * 1.05f, 60 + hash(i, 4, 9) * 9, z - 1, 2.3f, 0.6f), bark);
        }
        for (int s = -1; s <= 1; s += 2) {
            q.put(ball(s * 7, 50.4f, 11.4f, 5.4f), 0x6f5d4b).put(ball(s * 7.3f, 50.8f, 13.4f, 4.4f), glow(0xffe36b, 0.75f)).put(ball(s * 7.6f, 51, 16.4f, 2.3f), DARK);
        }
        q.put(rod(0, 49, 15, 0, 45.4f, 20, 2.1f, 0.6f), HORN);
        q.on(STUMP_JAW).put(egg(0, 41, 9, 11.4f, 6.6f, 10), bark).cut(egg(0, 44, 11, 9.6f, 6.4f, 9.6f)).cut(field(-20, 42.4f, -6, 20, 52, 26, (x, y, z) -> true));
        q.paint(egg(0, 44, 11, 10.8f, 7.6f, 10.8f), 0x6a2f2f).put(rod(0, 38, 18, 0, 41, 20.4f, 1.6f, 0.6f), HORN);
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? 1 : -1;
            // Half of a hollow trunk; its top is broken off, and it goes over at the front.
            q.on(WING + k).put(field(-26, 0, -26, 26, 72, 26, (x, y, z) -> {
                if (s * x < -0.6f || y < 2) {
                    return false;
                }
                double a = Math.atan2(z, x);
                float r = (float) Math.sqrt(x * x + z * z);
                float out = girth(y, a);
                float top = 57 + noise(x * 0.42f + 5, 1, z * 0.42f) * 15 - 5 - (z > 8 ? (z - 8) * 0.5f : 0);
                return r < out && r > out - 2.6f && y < top;
            }), (x, y, z) -> {
                float r = (float) Math.sqrt(x * x + z * z);
                return r < girth(y, Math.atan2(z, x)) - 1.7f ? (Math.floorMod((int) Math.floor(y / 5 + Math.abs(x) * 0.12f), 2) == 0 ? 0x4b3320 : 0x3a2a1e) : bark(x, y, z);
            });
            // A bracket fungus and some moss: it has stood there for years, has it not.
            if (k == 0) {
                q.put(egg(13.6f, 33, 8, 5, 1.2f, 4.6f), 0xd3b48a).put(egg(14, 27, 5, 4, 1.1f, 3.8f), 0xb98f5e);
            } else {
                for (int i = 0; i < 24; i++) {
                    float y = 4 + hash(i, 7, 9) * 26;
                    double a = 2.4 + hash(i, 8, 9) * 1.3;
                    float r = girth(y, a) + 0.2f;
                    q.put(ball((float) Math.cos(a) * r, y, (float) Math.sin(a) * r, 1.3f), i % 2 == 0 ? 0x6b8c3b : 0x557330);
                }
            }
            q.on(STUMP_LEG + k * 2).put(rod(s * STUMP_FOOT_X, 17, -3, s * STUMP_FOOT_X, 9, -6, 3.8f, 2.2f), 0x533728);
            q.on(STUMP_LEG + k * 2 + 1).put(rod(s * STUMP_FOOT_X, 9, -6, s * STUMP_FOOT_X, 2, 1, 2.2f, 1.8f), 0x6f5d4b);
            for (int i = -1; i <= 1; i++) {
                float x = s * STUMP_FOOT_X + i * 2.2f;
                q.put(rod(x, 1.9f, 1, x + i * 1.8f, 1.5f, 9, 1.7f, 1.1f), 0x6f5d4b).put(rod(x + i * 1.8f, 1.7f, 9, x + i * 2.2f, 0.7f, 13, 1, 0.4f), HORN);
            }
        }
        return q.finish(CUBE);
    }

    // ------------------------------------------------------------------ the crab in the luggage

    /** Crab, the pack it wears, two claws of an arm and a hand, then six legs. */
    static final int PACK = 1, CLAW = 2, CRAB_LEG = 6, STALKS = 18, PACKWEARER = 19;
    static final int[] ON_PACKWEARER = {-1, 0, 0, 2, 0, 4, 0, 6, 0, 8, 0, 10, 0, 12, 0, 14, 0, 16, 0};
    static final int PACK_A = 0x7d6e50, PACK_B = 0x5e523a;

    static float crabFootX(int i) {
        return 25 + i * 3;
    }

    static float crabFootZ(int i) {
        return i == 0 ? 11 : i == 1 ? -1 : -13;
    }

    static Figure packwearer() {
        Sculpt q = new Sculpt();
        q.joint(0, 14, 0);
        q.joint(0, 15, -4);
        for (int s = 1; s >= -1; s -= 2) {
            q.joint(s * 8, 15, 8);
            q.joint(s * 16, 14, 17);
        }
        for (int s = 1; s >= -1; s -= 2) {
            for (int i = 0; i < 3; i++) {
                q.joint(s * 7, 14, 5 - i * 6);
                q.joint(s * (18 + i * 2), 23 - i * 2, 8 - i * 9);
            }
        }
        q.joint(0, 17, 8);
        Paint shell = mottled(0x8a4f33, 0x6a2f2f, 0.4f);
        Paint cloth = (x, y, z) -> noise(x * 0.35f, y * 0.35f, z * 0.35f) > 0.58f ? PACK_B : PACK_A;
        q.on(BODY).put(egg(0, 14, 5, 9, 5, 8), shell);
        for (int i = -2; i <= 2; i++) {
            q.put(rod(i * 1.5f, 12.6f, 11.6f, i * 1.7f, 9, 13, 0.75f, 0.4f), 0x6a2f2f);
        }
        q.on(STALKS);
        for (int s = -1; s <= 1; s += 2) {
            tube(q, 1, 0.8f, shell, s * 3, 17, 9, s * 4, 22, 14, s * 4.8f, 25, 16);
            q.put(ball(s * 5, 26.4f, 16.6f, 1.9f), DARK).put(ball(s * 5.2f, 27.1f, 17.9f, 0.6f), 0xe8e4da).put(rod(s * 2, 16, 11, s * 9, 23, 30, 0.5f, 0.35f), 0xc77f86);
        }
        // Somebody's pack: lid, buckle, bedroll, a tin cup and an old helmet.
        q.on(PACK).put(egg(0, 25, -5, 12.4f, 14.6f, 10), cloth).cut(field(-20, 4, -20, 20, 14, 12, (x, y, z) -> true)).put(egg(0, 36, -5, 13, 5.6f, 11).where((x, y, z) -> y > 33), PACK_B);
        q.put(rod(0, 35, 5.4f, 0, 26, 5.8f, 1.5f), 0x5c3b25).put(box(-1.8f, 25.6f, 4.6f, 1.8f, 28.4f, 7.4f), 0xc9a24a).put(egg(0, 20, 3.4f, 7, 5, 4.2f), cloth).put(rod(-6, 24, 5.8f, 6, 24, 5.8f, 0.9f), PACK_B);
        q.put(rod(-13, 42, -5, 13, 42, -5, 4.3f), (x, y, z) -> Math.abs(x) > 12.4f && Math.abs(Math.hypot(y - 42, z + 5) - 2.4) < 0.6 ? PACK_B : 0x9b5b3b);
        for (int s = -1; s <= 1; s += 2) {
            q.put(rod(s * 7 - 0.6f, 42, -5, s * 7 + 0.6f, 42, -5, 4.9f), 0x5c3b25);
            tube(q, 1.1f, 0.9f, (x, y, z) -> 0x5c3b25, s * 6, 35, 4.8f, s * 12.6f, 28, 3, s * 11.6f, 17, 1);
        }
        q.put(Sculpt.disc(14, -1, 2.7f, 19, 24), 0x6f747a).put(rod(14, 24, -1, 12.6f, 29, -1, 0.5f), 0xb79a63);
        q.put(egg(-13.4f, 27, -1, 4, 4.6f, 4.4f), 0x7d7a68).cut(egg(-15.4f, 25, 1, 2.8f, 3.2f, 3.4f));
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? 1 : -1;
            q.on(CLAW + k * 2).put(rod(s * 8, 15, 8, s * 16, 14, 17, 2.9f, 3.2f), shell);
            q.on(CLAW + k * 2 + 1).put(rod(s * 16, 14, 17, s * 12.6f, 15, 27, 2.9f, 3.4f), shell).put(egg(s * 11.6f, 15.2f, 29, 4.7f, 4.1f, 6), shell);
            q.put(rod(s * 12.6f, 17.6f, 32, s * 7.6f, 16.8f, 42, 2.5f, 0.7f), 0xefe3c8).put(rod(s * 12.6f, 12.4f, 32, s * 8.6f, 11.6f, 40, 2, 0.6f), 0xefe3c8);
        }
        for (int k = 0; k < 6; k++) {
            int s = k < 3 ? 1 : -1;
            int i = k % 3;
            Paint banded = (x, y, z) -> (int) Math.floor(y * 0.5f) % 3 == 0 ? 0x6a2f2f : 0x8a4f33;
            q.on(CRAB_LEG + k * 2).put(rod(s * 7, 14, 5 - i * 6, s * (18 + i * 2), 23 - i * 2, 8 - i * 9, 2.7f, 2), banded);
            q.on(CRAB_LEG + k * 2 + 1).put(rod(s * (18 + i * 2), 23 - i * 2, 8 - i * 9, s * crabFootX(i), 0.8f, crabFootZ(i), 2, 0.7f), banded);
        }
        return q.finish(CUBE);
    }

    // ------------------------------------------------------------------ wings

    /** Body, head, then per side the arm of the wing, its hand; and the wings folded. */
    static final int BIRD_HEAD = 1, ARM = 2, TIP = 4, FOLDED = 6, TERN = 7;
    static final int[] ON_TERN = {-1, 0, 0, 0, 2, 3, 0};

    /** Small, neat and furious. */
    static Figure tern() {
        Sculpt q = new Sculpt();
        q.joint(0, 9, 0);
        q.joint(0, 11, 9);
        q.joint(3, 11, 3);
        q.joint(-3, 11, 3);
        q.joint(20, 11, 5);
        q.joint(-20, 11, 5);
        q.joint(0, 10, 0);
        Paint body = (x, y, z) -> y < 9.4f ? 0xe9ebe6 : 0xa9b3b8;
        q.on(BODY).put(rod(0, 9, -9, 0, 10, 8, 4.4f, 3.8f), body);
        for (int s = -1; s <= 1; s += 2) {
            tube(q, 1.8f, 0.6f, (x, y, z) -> 0xe9ebe6, s * 1.6f, 9.4f, -10, s * 4, 9.6f, -20, s * 8, 10, -34);
            q.put(rod(s * 1.6f, 5.6f, 0, s * 1.8f, 1, 0.4f, 0.6f), 0xa5323b).put(rod(s * 1.8f, 0.8f, 0, s * 1.8f, 0.8f, 3, 0.8f), 0xa5323b);
        }
        q.on(BIRD_HEAD).put(egg(0, 13, 13, 3.8f, 3.6f, 4.6f), (x, y, z) -> y > 13.4f ? 0x1d1b22 : 0xe9ebe6).put(rod(0, 12.6f, 17, 0, 11.4f, 27, 1.5f, 0.4f), 0xa5323b);
        for (int s = -1; s <= 1; s += 2) {
            q.put(ball(s * 2.9f, 13.2f, 15.4f, 0.75f), 0xe8e4da);
        }
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? 1 : -1;
            for (int part = 0; part < 2; part++) {
                float ax = part == 0 ? 3 : 20, az = part == 0 ? 3 : 5, bx = part == 0 ? 21 : 46, bz = part == 0 ? 5.4f : -12;
                q.on(part == 0 ? ARM + k : TIP + k);
                for (int i = 0; i <= 14; i++) {
                    float u = i / 14f;
                    float x = ax + (bx - ax) * u;
                    float z = az + (bz - az) * u;
                    float d = part == 0 ? 13 - u * 2.6f : 10.4f - u * 6.4f;
                    q.put(rod(s * x, 11, z, s * (x + 1.4f), 10.8f, z - d, 1.1f, 0.7f), part == 1 && i > 6 ? 0x1d1b22 : i % 3 == 0 ? 0xe9ebe6 : 0xa9b3b8);
                }
                q.put(rod(s * ax, 11.2f, az, s * bx, 11.2f, bz, part == 0 ? 1.7f : 1.4f, part == 0 ? 1.4f : 0.8f), 0xe9ebe6);
            }
        }
        q.on(FOLDED);
        for (int s = -1; s <= 1; s += 2) {
            q.put(egg(s * 4, 10, -3, 2.2f, 3.6f, 11), 0xa9b3b8).put(rod(s * 4, 11, -10, s * 2.4f, 11.4f, -25, 1.4f, 0.5f), 0x1d1b22);
        }
        return q.finish(CUBE);
    }

    /** Body and two wings with eyes on them. */
    static final int MOTH = 3;
    static final int[] ON_MOTH = {-1, 0, 0};

    static Figure moth() {
        Sculpt q = new Sculpt();
        q.joint(0, 1, 0);
        q.joint(0.8f, 1.4f, 0);
        q.joint(-0.8f, 1.4f, 0);
        q.on(BODY).put(rod(0, 0.8f, -6, 0, 1.2f, 3, 1.8f, 2.1f), mottled(0x8a7763, 0xefe3c8, 0.9f)).put(ball(0, 1.6f, 5, 1.7f), 0x6f5d4b);
        for (int s = -1; s <= 1; s += 2) {
            tube(q, 0.6f, 0.5f, (x, y, z) -> 0xefe3c8, s * 0.6f, 2.4f, 6, s * 3, 4, 9, s * 5.4f, 4.4f, 10);
        }
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? 1 : -1;
            q.on(1 + k).put(field(s > 0 ? 0.8f : -18, 0.8f, -16, s > 0 ? 18 : -0.8f, 2, 9, (x, y, z) -> {
                float a = Math.abs(x);
                return z < 7 - (a - 8) * (a - 8) * 0.045f && z > -1.6f - a * 0.2f && a < 17.4f || Math.hypot((a - 5.4f) / 6.4f, (z + 6.4f) / 7) < 1;
            }), (x, y, z) -> {
                float a = Math.abs(x);
                double eye = Math.hypot(a - 9.6f, z - 1.4f);
                if (z < -1.6f - a * 0.2f) {
                    return Math.hypot(a - 6, z + 7) < 2 ? DARK : 0xf0a24a;
                }
                return eye < 1.4 ? DARK : eye < 2.7 ? 0xf0c27a : (int) Math.floor(a * 0.5f + z * 0.4f + 20) % 3 != 0 ? 0x8a7763 : 0x6f5d4b;
            });
        }
        return q.finish(CUBE);
    }

    // ------------------------------------------------------------------ the snail that is a lamp

    /** Foot with horns, and the shell. */
    static final int GLIM = 2;
    static final int[] ON_GLIM = {-1, 0};
    static final int GLIM_A = glow(0xffd98a, 0.75f), GLIM_B = glow(0xffb75e, 0.6f);

    static Figure glim() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.joint(0, 3, -1);
        q.on(BODY).put(egg(0, 1.4f, 0, 3.2f, 1.7f, 7.4f), 0xd6b8a0).put(egg(0, 2.6f, 5.6f, 2.2f, 1.8f, 2.6f), 0xc19c86);
        for (int s = -1; s <= 1; s += 2) {
            q.put(rod(s * 1.1f, 3.6f, 6.6f, s * 2.4f, 7.4f, 8.6f, 0.6f, 0.5f), 0xc19c86).put(ball(s * 2.4f, 7.8f, 8.8f, 0.8f), EYE);
        }
        q.on(1).put(egg(0, 6.4f, -1.4f, 4.6f, 5, 5), (x, y, z) -> (int) Math.floor(Math.hypot(y - 6, z + 1) * 0.9 + Math.atan2(y - 6, z + 1) * 0.5 + 9) % 3 != 0 ? GLIM_A : GLIM_B);
        q.put(egg(0, 6.4f, -1.4f, 5.4f, 5.8f, 5.8f).shell(0.5f).where((x, y, z) -> y < 4.6f || Math.floorMod((int) Math.floor(Math.atan2(y - 6, z + 1) * 2.2), 3) == 0), 0x8d8a78);
        return q.finish(CUBE);
    }
}
