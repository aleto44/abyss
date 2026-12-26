package com.example.abyss.life;

import com.example.abyss.life.Sculpt.Form;
import com.example.abyss.life.Sculpt.Paint;

import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.rod;

/**
 * The animals' figures, in the people's units (32 to a block), and how they hold themselves. Four-legged ones share a skeleton:
 * body, neck, four legs with a knee each, tail. So do birds: body, head, two wings of two parts, two legs, and a pair of folded
 * wings shown in place of the spread ones when they sit.
 */
final class Beasts {

    private Beasts() {
    }

    // The four-legged: which joint is which.
    static final int BODY = 0, NECK = 1, LEG = 2, KNEE = 6, TAIL = 10, FOUR_LEGGED = 11;
    // Birds.
    private static final int HEAD = 1, WING = 2, TIP = 4, FOOT = 6, FOLDED = 8, BIRD = 9;

    private static final int EYE = 0x1b1512;

    /** Two colours in patches. */
    private static Paint mottled(int a, int b, float size) {
        return (x, y, z) -> Sculpt.noise(x * size, y * size, z * size) > 0.5f ? a : b;
    }

    // ------------------------------------------------------------------ four legs

    /**
     * One of a kind: its figure and how it moves.
     *
     * @param stride blocks a whole step takes
     * @param walk   blocks a second, and {@code run} when it flees
     * @param shy    how near the player may come, in blocks
     * @param reach  how far down the neck goes to graze, radians
     */
    record Kind(String name, Figure figure, float scale, float stride, float walk, float run, float shy, float reach, boolean hops, int[]... coats) {
    }

    /** Where legs are and how long: x and z of the front pair and the back pair, hip and knee heights. */
    private static void skeleton(Sculpt q, float y, float neckY, float neckZ, float fx, float fz, float bx, float bz, float hip, float knee, float tailY, float tailZ) {
        q.joint(0, y, 0);
        q.joint(0, neckY, neckZ);
        for (int pass = 0; pass < 2; pass++) {
            for (int k = 0; k < 4; k++) {
                float x = (k < 2 ? fx : bx) * (k % 2 == 0 ? 1 : -1);
                q.joint(x, pass == 0 ? hip : knee, k < 2 ? fz : bz);
            }
        }
        q.joint(0, tailY, tailZ);
    }

    private static void legs(Sculpt q, float fx, float fz, float bx, float bz, float hip, float knee, float thick, float thin, int coat, int hoof) {
        for (int k = 0; k < 4; k++) {
            float x = (k < 2 ? fx : bx) * (k % 2 == 0 ? 1 : -1);
            float z = k < 2 ? fz : bz;
            float more = k < 2 ? 1 : 1.35f;
            q.on(LEG + k).put(rod(x, hip, z, x, knee, z, thick * more, thin * 1.1f), coat);
            q.on(KNEE + k).put(rod(x, knee, z, x, 1.4f, z, thin * 1.1f, thin), coat);
            q.put(rod(x, 1, z, x, 1, z + 0.8f, thin * 1.05f), hoof);
        }
    }

    private static Kind goat;
    private static Kind sheep;
    private static Kind mule;
    private static Kind hare;
    private static Kind dog;
    private static Kind cat;
    private static Kind hen;
    private static Kind crab;

    /** Two-toed, narrow, with horns that go right round: the goats of the ledges. */
    /** Makes them all, so that nobody has to wait for one later. */
    static void all() {
        java.util.List.of(goat(), sheep(), hare(), dog(), cat(), hen(), crab(), gull(), swallow(), bonedropper());
    }

    static Kind goat() {
        if (goat == null) {
            Sculpt q = new Sculpt();
            skeleton(q, 26, 31, 11, 3.8f, 8, 4.2f, -9, 22, 12, 31, -14);
            int wool = 0xe6dcc6;
            int wool2 = 0xcfc3aa;
            legs(q, 3.8f, 8, 4.2f, -9, 22, 12, 2.4f, 1.2f, wool2, 0x3a3029);
            Paint coat = mottled(wool, wool2, 0.6f);
            q.on(BODY).put(egg(0, 26, -1, 7.2f, 8.2f, 14), coat).put(egg(0, 30, 8, 6.4f, 7.4f, 7), coat);
            q.on(NECK).put(rod(0, 31, 11, 0, 40, 17, 4.6f, 3.2f), coat).put(egg(0, 42, 20, 3.2f, 3.3f, 5), 0xefe3c8).put(egg(0, 40.6f, 24.4f, 2, 1.9f, 2.2f), 0xa98a63);
            q.put(rod(0, 38.6f, 22, 0.4f, 33, 21, 1.3f, 0.4f), 0xefe3c8);
            for (int s = -1; s <= 1; s += 2) {
                float px = s * 1.9f;
                float py = 44.6f;
                float pz = 18;
                for (int i = 1; i < 8; i++) {
                    double a = i * 0.42;
                    float rx = s * (1.9f + i * 1.05f);
                    float ry = 44 + (float) Math.sin(a) * 8.6f;
                    float rz = 18 - (1 - (float) Math.cos(a)) * 8.4f;
                    q.put(rod(px, py, pz, rx, ry, rz, 2 - i * 0.17f, 1.85f - i * 0.17f), i % 2 == 0 ? 0x8a6d4c : 0xcbb78f);
                    px = rx;
                    py = ry;
                    pz = rz;
                }
                q.put(ball(s * 2.9f, 42.8f, 20.8f, 0.75f), EYE).put(rod(s * 3, 43, 17, s * 6.4f, 42, 15.6f, 1.1f, 0.6f), wool2);
            }
            q.on(TAIL).put(rod(0, 31, -14, 0, 33, -17.6f, 1.8f, 0.8f), wool);
            goat = new Kind("goat", q.finish(Look.CUBE), Look.UNIT * 0.9f, 1.1f, 0.9f, 4.6f, 5, 1.55f, false,
                    new int[0], new int[]{wool, 0xb79f7c, wool2, 0x94795a}, new int[]{wool, 0x7a5f47, wool2, 0x5f4937}, new int[]{wool, 0xd8d2c8, wool2, 0x8b8680});
        }
        return goat;
    }

    /** The Low Lamp's: long ears, a mane cropped short, a pale nose, and a pack saddle that is only taken off at night. */
    static Kind mule() {
        if (mule == null) {
            Sculpt q = new Sculpt();
            skeleton(q, 31, 36, 13, 3.8f, 10.5f, 4, -11, 26, 13, 35, -17);
            int brown = 0x5a4331;
            int dark = 0x443226;
            int pale = 0xc9b594;
            legs(q, 3.8f, 10.5f, 4, -11, 26, 13, 2.8f, 1.5f, dark, 0x2a211c);
            Paint coat = mottled(brown, 0x503b2b, 0.5f);
            q.on(BODY).put(egg(0, 31, -1, 7.2f, 7.8f, 16), coat).put(egg(0, 33, 10, 6, 7.2f, 6.4f), coat).put(egg(0, 33, -11, 6.8f, 7.4f, 6.6f), coat).put(egg(0, 25.6f, 0, 5, 3, 11), pale);
            // The saddle: a blanket, two crossed trees, a strap under the belly.
            q.put(egg(0, 32.4f, -0.5f, 7.9f, 8.2f, 6), 0x8c2f28);
            for (int k = -1; k <= 1; k += 2) {
                q.put(rod(-4, 37, k * 3.6f, 3, 45, k * 3.6f, 0.9f, 0.9f), 0x8a6d4c).put(rod(4, 37, k * 3.6f, -3, 45, k * 3.6f, 0.9f, 0.9f), 0x8a6d4c);
                q.put(rod(k * 5, 39.4f, -5, k * 5, 39.4f, 5, 1.1f, 1.1f), 0xa07f56);
            }
            q.on(NECK).put(rod(0, 35, 12, 0, 47, 20, 5, 3.6f), coat).put(rod(0, 48.6f, 21, 0, 43, 29, 3.7f, 2.6f), coat).put(egg(0, 42, 30, 2.7f, 2.5f, 2.8f), pale);
            for (int i = 0; i < 6; i++) {
                q.put(rod(0, 40.4f + 1.9f * i, 11 + 1.35f * i, 0, 43 + 1.9f * i, 10 + 1.35f * i, 0.9f, 0.7f), dark);
            }
            for (int s = -1; s <= 1; s += 2) {
                q.put(rod(s * 1.9f, 51, 18.6f, s * 4, 60, 17, 1.7f, 0.7f), brown).put(rod(s * 2.2f, 52.4f, 19.6f, s * 3.8f, 57.6f, 18.2f, 0.7f, 0.4f), pale);
                q.put(ball(s * 3.2f, 48.6f, 24, 0.8f), EYE).put(ball(s * 1.3f, 42.4f, 32.4f, 0.6f), EYE);
            }
            q.on(TAIL).put(rod(0, 35, -17, 0, 25, -19, 1, 0.9f), dark).put(rod(0, 25, -19, 0, 16, -19, 1.9f, 1), dark);
            mule = new Kind("mule", q.finish(Look.CUBE), Look.UNIT * 1.02f, 1.2f, 0.9f, 4, 3.5f, 1.9f, false, new int[0]);
        }
        return mule;
    }

    static Kind sheep() {
        if (sheep == null) {
            Sculpt q = new Sculpt();
            skeleton(q, 22, 26, 11, 4, 7, 4, -7, 16, 9, 24, -13);
            legs(q, 4, 7, 4, -7, 16, 9, 2, 1.3f, 0x4a3b30, 0x2a211c);
            int wool = 0xe9e2d2;
            int wool2 = 0xd6ccb6;
            // Curls: the fleece is lumpy.
            Form fleece = new Form((x, y, z) -> ((float) Math.sqrt(x * x / 90 + (y - 22) * (y - 22) / 82 + z * z / 200) - 1) * 9
                    - (Sculpt.noise(x * 0.45f, y * 0.45f, z * 0.45f) - 0.5f) * 3.4f, -12, 11, -17, 12, 34, 17);
            q.on(BODY).put(fleece, mottled(wool, wool2, 0.5f));
            q.on(NECK).put(rod(0, 26, 11, 0, 30, 15, 5, 3.8f), wool2).put(egg(0, 31, 18.4f, 3, 3.6f, 5), 0x4a3b30).put(egg(0, 34, 15.4f, 3.6f, 2.4f, 3), wool);
            for (int s = -1; s <= 1; s += 2) {
                q.put(rod(s * 2.8f, 32.6f, 16, s * 7, 31, 15, 1.3f, 0.7f), 0x4a3b30).put(ball(s * 2.7f, 32, 19.4f, 0.7f), 0xefe3c8);
            }
            q.on(TAIL).put(rod(0, 24, -13, 0, 17, -15, 1.8f, 1), wool2);
            sheep = new Kind("sheep", q.finish(Look.CUBE), Look.UNIT, 0.9f, 0.7f, 3.6f, 4, 1.35f, false,
                    new int[0], new int[0], new int[]{wool, 0x6a5747, wool2, 0x54443a});
        }
        return sheep;
    }

    static Kind hare() {
        if (hare == null) {
            Sculpt q = new Sculpt();
            skeleton(q, 8, 11, 5, 2, 4.6f, 2.6f, -4, 6, 3, 9, -7);
            Paint fur = mottled(0x9a7a56, 0x83664a, 0.7f);
            q.on(BODY).put(egg(0, 8.4f, -1, 4, 4.4f, 7), fur).put(egg(0, 6, 0, 3, 2.6f, 5.6f), 0xe6dcc6);
            for (int k = 0; k < 4; k++) {
                float x = (k < 2 ? 2 : 2.8f) * (k % 2 == 0 ? 1 : -1);
                float z = k < 2 ? 4.6f : -4;
                q.on(LEG + k).put(rod(x, 6, z, x, 3, z, k < 2 ? 1.3f : 2.4f, 1.1f), 0x83664a);
                q.on(KNEE + k).put(rod(x, 3, z, x, 0.9f, z, 1.1f, 0.9f), 0x83664a).put(egg(x, 0.8f, z + 1.4f, 1.1f, 0.8f, k < 2 ? 1.6f : 3), 0xc9b48a);
            }
            q.on(NECK).put(egg(0, 13.4f, 7.4f, 2.8f, 2.8f, 3.6f), fur);
            for (int s = -1; s <= 1; s += 2) {
                q.put(rod(s * 1.2f, 15.4f, 6, s * 2, 24, 3.4f, 1.2f, 0.7f), s > 0 ? 0x9a7a56 : 0x83664a).put(ball(s * 2.4f, 14, 8.6f, 0.7f), EYE);
            }
            q.on(TAIL).put(ball(0, 9.6f, -8, 1.7f), 0xe8e4da);
            hare = new Kind("hare", q.finish(Look.CUBE), Look.UNIT * 1.05f, 0.9f, 1.4f, 8, 11, 0.7f, true, new int[0], new int[]{0x9a7a56, 0xb0a292, 0x83664a, 0x948676});
        }
        return hare;
    }

    static Kind dog() {
        if (dog == null) {
            Sculpt q = new Sculpt();
            skeleton(q, 18, 21, 10, 3, 7.4f, 3, -8, 15, 8, 20, -12);
            int coat = 0x3a332e;
            legs(q, 3, 7.4f, 3, -8, 15, 8, 2, 1.2f, coat, 0xe6dcc6);
            q.on(BODY).put(rod(0, 18, 6, 0, 18.4f, -8, 5, 4), coat).put(egg(0, 17, 9, 3.4f, 4.4f, 3.6f), 0xe6dcc6);
            q.on(NECK).put(rod(0, 21, 10, 0, 26, 13, 3.4f, 3), 0xe6dcc6).put(egg(0, 28, 15, 3.6f, 3.5f, 4), coat).put(rod(0, 27, 17.6f, 0, 26.4f, 21, 1.9f, 1.4f), 0xe6dcc6)
                    .put(ball(0, 27, 22, 0.8f), EYE);
            for (int s = -1; s <= 1; s += 2) {
                q.put(rod(s * 2.8f, 31, 14, s * 4.4f, 28.4f, 14.4f, 1.3f, 0.8f), 0x2a2420).put(ball(s * 1.9f, 29, 18, 0.7f), 0x8a5a2a);
            }
            q.on(TAIL).put(rod(0, 20, -12, 0, 26, -19, 1.7f, 1.2f), coat).put(ball(0, 26.6f, -19.6f, 1.5f), 0xe6dcc6);
            dog = new Kind("dog", q.finish(Look.CUBE), Look.UNIT * 0.95f, 0.9f, 1.5f, 5, 0, 0.9f, false, new int[0]);
        }
        return dog;
    }

    static Kind cat() {
        if (cat == null) {
            Sculpt q = new Sculpt();
            skeleton(q, 11, 13, 6, 1.9f, 5, 1.9f, -5, 9, 5, 12.6f, -7);
            int coat = 0xc77f3c;
            legs(q, 1.9f, 5, 1.9f, -5, 9, 5, 1.3f, 0.9f, coat, 0xf0e6d6);
            q.on(BODY).put(rod(0, 11, 5, 0, 11, -5.6f, 3, 3), (x, y, z) -> Math.floorMod((int) Math.floor(z * 0.6f), 3) == 0 ? 0x9a5a26 : coat);
            q.on(NECK).put(rod(0, 13, 6, 0, 15, 8, 2.2f), coat).put(egg(0, 16.4f, 9.4f, 2.9f, 2.6f, 2.8f), coat).put(egg(0, 15.6f, 11.8f, 1.4f, 1, 1), 0xf0e6d6);
            for (int s = -1; s <= 1; s += 2) {
                q.put(rod(s * 1.7f, 18, 9, s * 2.2f, 20.6f, 8.8f, 1.1f, 0.3f), coat).put(ball(s * 1.3f, 16.8f, 11.8f, 0.55f), 0x7fae4a);
            }
            q.on(TAIL).put(rod(0, 12.6f, -7, 0, 18, -10, 1, 0.9f), coat).put(rod(0, 18, -10, 0, 23, -9, 0.9f, 0.7f), 0x9a5a26);
            cat = new Kind("cat", q.finish(Look.CUBE), Look.UNIT, 0.6f, 0.8f, 6, 2.2f, 0.8f, false, new int[0], new int[]{coat, 0x4a4644, 0x9a5a26, 0x35312f});
        }
        return cat;
    }

    static Kind hen() {
        if (hen == null) {
            Sculpt q = new Sculpt();
            skeleton(q, 8, 10, 4, 1.6f, 0, 1.6f, 0, 6, 3, 10, -5);
            int coat = 0xb06a3a;
            q.on(BODY).put(egg(0, 8.6f, 0, 3.8f, 3.8f, 5.6f), mottled(coat, 0x8f5230, 0.8f));
            for (int s = -1; s <= 1; s += 2) {
                q.put(egg(s * 3.4f, 9, -0.6f, 1, 2.6f, 4), 0x8f5230);
            }
            for (int k = 0; k < 2; k++) {
                float x = k == 0 ? 1.6f : -1.6f;
                q.on(LEG + k).put(rod(x, 6, 0, x, 3, 0, 1.1f, 0.6f), 0xd9a23c);
                q.on(KNEE + k).put(rod(x, 3, 0, x, 0.6f, 0, 0.5f), 0xd9a23c).put(rod(x, 0.5f, -0.6f, x, 0.5f, 2.2f, 0.6f), 0xd9a23c);
            }
            q.on(NECK).put(rod(0, 10, 4, 0, 14.6f, 5.4f, 2.2f, 1.6f), coat).put(ball(0, 15.6f, 5.8f, 1.9f), coat).put(rod(0, 15.4f, 7.4f, 0, 15, 9.2f, 0.7f, 0.3f), 0xd9a23c)
                    .put(box(-0.5f, 17, 4.4f, 0.5f, 19, 7.4f), 0xc0302c).put(ball(0, 13.8f, 7.4f, 0.8f), 0xc0302c).put(ball(1.5f, 16, 6.8f, 0.5f), EYE).put(ball(-1.5f, 16, 6.8f, 0.5f), EYE);
            q.on(TAIL).put(rod(0, 10, -4.6f, 0, 15, -8, 1.9f, 1.1f), 0x5a3524);
            hen = new Kind("hen", q.finish(Look.CUBE), Look.UNIT, 0.35f, 0.5f, 2.6f, 2.2f, 1.7f, false, new int[0], new int[]{coat, 0xe8e0d0, 0x8f5230, 0xd2c8b4, 0x5a3524, 0x8d8a85},
                    new int[]{coat, 0x4a4240, 0x8f5230, 0x35302f});
        }
        return hen;
    }

    static Kind crab() {
        if (crab == null) {
            Sculpt q = new Sculpt();
            skeleton(q, 4, 5, 4, 5, 1.6f, 5, -2, 4, 2, 4, -3);
            int shell = 0xc2563a;
            q.on(BODY).put(egg(0, 4.4f, 0, 6, 2.5f, 4.4f), mottled(shell, 0xa2432e, 0.7f));
            for (int k = 0; k < 4; k++) {
                float s = k % 2 == 0 ? 1 : -1;
                float z = k < 2 ? 1.6f : -2;
                q.on(LEG + k).put(rod(s * 5, 4, z, s * 8.6f, 5.4f, z * 1.4f, 0.8f, 0.7f), shell).put(rod(s * 8.6f, 5.4f, z * 1.4f, s * 10.4f, 0.6f, z * 1.7f, 0.7f, 0.4f), 0xa2432e);
            }
            q.on(NECK);
            for (int s = -1; s <= 1; s += 2) {
                q.put(rod(s * 4.4f, 4.4f, 3, s * 6.4f, 5, 6.4f, 1), shell).put(egg(s * 5.6f, 5.4f, 8.4f, 1.8f, 1.6f, 2.6f), 0xd8704c).put(rod(s * 1.4f, 6, 3.4f, s * 1.5f, 8, 3.8f, 0.4f), shell)
                        .put(ball(s * 1.5f, 8.4f, 3.8f, 0.7f), EYE);
            }
            crab = new Kind("crab", q.finish(Look.CUBE), Look.UNIT, 0.3f, 0.5f, 2.4f, 4, 0, false, new int[0], new int[]{shell, 0x8a6a4a, 0xa2432e, 0x6f5338, 0xd8704c, 0xa98a63});
        }
        return crab;
    }

    /**
     * Holds a four-legged one's joints.
     *
     * @param step  how far through a stride, radians
     * @param pace  how much of one it is, 0 when it stands
     * @param down  how far its head is down to the grass, 0 to 1
     * @param t     its own time, for chewing and a twitch of the tail
     */
    static void pose(Kind kind, Affine[] at, float x, float y, float z, float yaw, float step, float pace, float down, float t, float lies) {
        Figure f = kind.figure;
        float hop = kind.hops ? Math.max(0, (float) Math.sin(step)) * pace : 0;
        Affine body = at[BODY].stand(x, y + hop * 0.35f, z, yaw, kind.scale);
        float bob = kind.hops ? 0 : (float) Math.abs(Math.sin(step)) * 0.7f * pace;
        // Lying: the legs are folded under, and the head goes down on them.
        float hip = f.pivot(LEG)[1];
        down = Math.max(down * (1 - lies), lies * 0.42f);
        body.move(0, f.pivot(BODY)[1] + bob - lies * hip * 0.72f + lies * 0.15f * (float) Math.sin(t * 1.3), 0).pitch(kind.hops ? -(float) Math.cos(step) * 0.3f * pace : 0);
        float chew = down > 0.5f && lies < 0.1f ? 0.06f * (float) Math.sin(t * 5.2) : 0;
        float look = (1 - down) * (1 - pace) * (float) (Math.sin(t * 0.37) * Math.sin(t * 0.21 + 1)) * 0.8f;
        joint(at, f, NECK, BODY).turn(look).pitch(down * kind.reach + chew + pace * 0.12f);
        for (int k = 0; k < 4; k++) {
            float phase = kind.hops ? (k < 2 ? 0.5f : 0) : k == 0 || k == 3 ? 0 : (float) Math.PI;
            float swing = (float) Math.sin(step + phase) * 0.55f * pace;
            float bend = Math.max(0, (float) Math.cos(step + phase)) * 0.7f * pace;
            joint(at, f, LEG + k, BODY).pitch(-swing - (kind.hops ? hop * 0.5f : 0) - lies * (k < 2 ? 1.35f : 1.2f));
            Affine upper = at[LEG + k];
            float[] a = f.pivot(LEG + k);
            float[] b = f.pivot(KNEE + k);
            at[KNEE + k].set(upper).move(b[0] - a[0], b[1] - a[1], b[2] - a[2]).pitch(bend + lies * 2.55f);
        }
        float wag = lies > 0.5f ? 0 : kind.name.equals("dog") ? 0.6f * (float) Math.sin(t * 9) : t % 7 < 0.8f ? 0.5f * (float) Math.sin(t * 22) : 0;
        joint(at, f, TAIL, BODY).turn(wag);
    }

    /** A joint where it is on another, unturned. */
    private static Affine joint(Affine[] at, Figure f, int joint, int on) {
        float[] a = f.pivot(on);
        float[] b = f.pivot(joint);
        return at[joint].set(at[on]).move(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
    }

    /** Where a kind's eyes are, from where its neck turns: how far to each side, up and ahead, in its own units. */
    static float[] eyes(String name) {
        return switch (name) {
            case "goat" -> new float[]{3.4f, 11.8f, 10.4f};
            case "sheep" -> new float[]{3.3f, 6, 8.9f};
            case "hare" -> new float[]{2.9f, 3, 3.9f};
            case "dog" -> new float[]{2.2f, 8, 8.7f};
            default -> new float[]{1.5f, 3.8f, 6.3f};
        };
    }

    // ------------------------------------------------------------------ birds

    /**
     * A kind of bird.
     *
     * @param span  blocks from wing tip to wing tip, about
     * @param speed blocks a second
     * @param beat  wing beats a second
     * @param glide the share of the time it doesn't beat them
     */
    record Bird(String name, Figure figure, float scale, float span, float speed, float beat, float glide) {
    }

    private static Bird gull;
    private static Bird swallow;
    private static Bird bonedropper;

    private record Plumage(int back, int belly, int tips, int head, int bill, int legs) {
    }

    /** @param half length of a wing; {@code deep} is how broad it is at the shoulder */
    private static Figure bird(float half, float deep, float fork, Plumage p, boolean bearded) {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        q.joint(0, 1.6f, 6);
        float elbow = half * 0.45f;
        for (float x : new float[]{2, elbow}) {
            q.joint(x, 1, 1);
            q.joint(-x, 1, 1);
        }
        q.joint(1.4f, -2, -1);
        q.joint(-1.4f, -2, -1);
        q.joint(0, 1, 0);
        q.on(BODY).put(egg(0, 0, 0, 2.9f, 2.9f, 7.4f), (x, y, z) -> y > 0.6f ? p.back : p.belly);
        q.put(field(-5, -0.4f, -15, 5, 0.8f, -5, (x, y, z) -> Math.abs(x) < 1.3f + (-5 - z) * 0.28f && z > -14 + (3 - Math.abs(x)) * fork), (x, y, z) -> z < -12 ? p.tips : p.belly);
        q.on(HEAD).put(egg(0, 2.6f, 7.4f, 2.2f, 2.2f, 2.8f), p.head).put(rod(0, 2.3f, 9.8f, 0, 1.6f, 12.4f, 0.8f, 0.4f), p.bill);
        if (bearded) {
            q.put(rod(0, 0.6f, 8, 0, -2, 8.6f, 1, 0.4f), 0x1d1a19).put(rod(0, 0.8f, 3, 0, 2, 7, 2.6f, 2), 0xc9763a);
        }
        for (int s = -1; s <= 1; s += 2) {
            q.put(ball(s * 1.8f, 3.2f, 8.6f, 0.55f), bearded ? 0xc0302c : EYE);
        }
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? 1 : -1;
            Paint feathers = (x, y, z) -> z < -deep * 0.55f + Math.abs(x) * 0.05f ? p.belly : p.back;
            q.on(WING + k).put(wing(s, 1.4f, elbow + 0.6f, half, deep), feathers);
            q.on(TIP + k).put(wing(s, elbow - 0.4f, half, half, deep), (x, y, z) -> Math.abs(x) > half * 0.8f ? p.tips : feathers.at(x, y, z));
            q.on(FOOT + k).put(rod(s * 1.4f, -2, -1, s * 1.4f, -5.6f, -0.4f, 0.5f), p.legs).put(rod(s * 1.4f, -5.8f, -1, s * 1.4f, -5.8f, 1.6f, 0.6f), p.legs);
        }
        q.on(FOLDED);
        for (int s = -1; s <= 1; s += 2) {
            q.put(rod(s * 2.5f, 1.2f, 3.4f, s * 1.2f, 1.6f, -10, 1.7f, 0.7f), (x, y, z) -> z < -7 ? p.tips : p.back);
        }
        return q.finish(Look.CUBE);
    }

    /** Swept back towards the tip, narrower there, its hind edge in fingers. */
    private static Form wing(int s, float from, float to, float half, float deep) {
        return field(s > 0 ? from : -to, 0.2f, -deep - half * 0.2f, s > 0 ? to : -from, 1.7f, deep * 0.6f + 1, (x, y, z) -> {
            float a = Math.abs(x) / half;
            float lead = deep * 0.45f + (a < 0.45f ? a * deep * 0.3f : deep * 0.135f - (a - 0.45f) * half * 0.3f);
            float broad = deep * (1.1f - 0.75f * a * a) - (a > 0.7f && Math.floorMod((int) Math.floor(Math.abs(x) / 1.4f), 2) == 0 ? deep * 0.12f : 0);
            return z < lead && z > lead - broad;
        });
    }

    static Bird gull() {
        if (gull == null) {
            gull = new Bird("gull", bird(20, 7, 0.1f, new Plumage(0xa9b1b8, 0xf2f0ea, 0x26262a, 0xf4f2ec, 0xe0a030, 0xd98a4a), false), Look.UNIT, 1.3f, 6.5f, 2.6f, 0.6f);
        }
        return gull;
    }

    static Bird swallow() {
        if (swallow == null) {
            swallow = new Bird("swallow", bird(17, 5, 1.8f, new Plumage(0x26365a, 0xe8d8c0, 0x1a2236, 0x26365a, 0x1d1a19, 0x3a3029), false), Look.UNIT * 0.62f, 0.7f, 10, 7, 0.35f);
        }
        return swallow;
    }

    /** The vulture of the pit's rim, that eats bones. */
    static Bird bonedropper() {
        if (bonedropper == null) {
            bonedropper = new Bird("bonedropper", bird(30, 11, 0.6f, new Plumage(0x5d5148, 0xb07a4a, 0x35302b, 0xefe3c8, 0x8a8478, 0x8a7a5a), true), Look.UNIT * 1.7f, 3.2f, 8, 1.1f, 0.9f);
        }
        return bonedropper;
    }

    /**
     * Holds a bird's joints.
     *
     * @param bank   radians it leans to its right
     * @param climb  radians its bill points up
     * @param beat   where in a wing beat it is, radians
     * @param power  how much it beats them, 0 to glide
     * @param spread 1 on the wing, 0 sitting
     */
    static void pose(Bird bird, Affine[] at, float x, float y, float z, float yaw, float bank, float climb, float beat, float power, boolean spread, float head) {
        Figure f = bird.figure;
        float up = spread ? 0 : 6.2f * bird.scale;
        at[BODY].stand(x, y + up, z, yaw, bird.scale).pitch(-climb).roll(bank);
        joint(at, f, HEAD, BODY).pitch(climb * 0.6f - (spread ? 0 : 0.15f)).turn(head);
        float lift = 0.12f + (float) Math.sin(beat) * 0.75f * power;
        float tip = -0.16f + (float) Math.sin(beat - 0.9f) * 0.7f * power;
        for (int k = 0; k < 2; k++) {
            int s = k == 0 ? 1 : -1;
            joint(at, f, WING + k, BODY).roll(s * lift);
            float[] a = f.pivot(WING + k);
            float[] b = f.pivot(TIP + k);
            at[TIP + k].set(at[WING + k]).move(b[0] - a[0], b[1] - a[1], b[2] - a[2]).roll(s * tip);
            joint(at, f, FOOT + k, BODY);
            if (spread) {
                at[FOOT + k].pitch(1.4f);
            } else {
                at[WING + k].hide();
                at[TIP + k].hide();
            }
        }
        joint(at, f, FOLDED, BODY);
        if (spread) {
            at[FOLDED].hide();
        }
    }

    static int joints(boolean bird) {
        return bird ? BIRD : FOUR_LEGGED;
    }
}
