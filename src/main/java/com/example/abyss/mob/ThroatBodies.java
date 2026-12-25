package com.example.abyss.mob;

import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.rod;
import static com.example.abyss.mob.Anatomy.mott;

import com.example.abyss.life.Hide;
import com.example.abyss.mob.Anatomy.Draft;

/** The bodies of what lives in the Throat and of what goes up and down the whole shaft, after the drawings of the design workshop. */
final class ThroatBodies {

    /** Blocks a unit of most drawings, and of the big ones; and the finest cube, in units. */
    static final float SMALL = 1 / 32f;
    static final float BIG = 1 / 16f;
    static final float CUBE = 0.667f;
    /** And of the net-spinner: large enough to stand on several turns of its net at once. */
    static final float SPUN = 0.152f;

    private ThroatBodies() {
    }

    // The limpet looks out of the wall along z: its shell, and what it puts out from under it.
    static final int SHELL = 0, RIM = 1;

    static Anatomy limpet() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.TRUNK, Hide.SHELL, 0, 5, 0);
        d.joint(SHELL, Hurtable.HEAD, Hide.FLESH, 0, 5, 0);
        d.on(SHELL).put(egg(0, 5, 0, 7.4f, 7, 6.4f).where((x, y, z) -> z >= -0.4f), (x, y, z) -> Math.floorMod((int) Math.floor((Math.atan2(y - 5, x) + 4) * 5), 2) == 0 ? 0x8f8470 : 0xb8ab90);
        d.put(ball(0, 5, 6.2f, 1.5f), 0x8f8470); // worn at the top
        d.on(RIM).put(egg(0, 5, 0, 7.9f, 7.5f, 1.3f).where((x, y, z) -> z >= -1.2f && z < 0.9f), 0xd68a7e);
        for (int s = -1; s <= 1; s += 2) {
            d.put(rod(s * 2.4f, -0.8f, 1, s * 3.2f, -2.8f, 4.4f, 0.5f), 0xd68a7e).put(ball(s * 3.2f, -2.9f, 4.8f, 0.75f), glow(0xffd257, 0.4f));
        }
        return d.done(CUBE);
    }

    static final int TRUNK = 0, HEAD = 1, ARM_L = 2, HAND_L = 3, ARM_R = 4, HAND_R = 5, RUDDER = 6;

    static Anatomy glider() {
        Draft d = new Draft();
        int body = 0xa39a86;
        int dark = 0x6e6656;
        int skin = 0xd9b48c;
        d.joint(-1, Hurtable.TRUNK, Hide.FUR, 0, 8, 0);
        d.joint(TRUNK, Hurtable.HEAD, Hide.FUR, 0, 8.6f, 6);
        for (int s = 1; s >= -1; s -= 2) {
            int arm = d.joint(TRUNK, Hurtable.WINGS + (s > 0 ? 0 : 1), Hide.FLESH, s * 1.5f, 8.3f, 1);
            d.joint(arm, Hurtable.WINGS + (s > 0 ? 0 : 1), Hide.FLESH, s * 12, 7.5f, 1);
        }
        d.joint(TRUNK, Hurtable.TAIL, Hide.FUR, 0, 8, -7);
        d.on(TRUNK).put(rod(0, 8, -7, 0, 8, 6, 2.2f, 1.7f), (x, y, z) -> Math.floorMod((int) Math.floor(z), 4) == 0 && y > 8.5f ? dark : body);
        d.on(HEAD).put(egg(0, 8.6f, 8, 2.2f, 1.8f, 2.6f), body).put(rod(0, 8.1f, 10, 0, 7.9f, 11.4f, 0.8f, 0.5f), dark);
        for (int s = -1; s <= 1; s += 2) {
            d.put(ball(s * 1.4f, 9.4f, 9.6f, 0.7f), glow(0xff9e4a, 0.45f)).put(rod(s * 1.4f, 10, 6.6f, s * 2.2f, 12, 5.8f, 0.7f, 0.4f), dark);
        }
        for (int s = 1; s >= -1; s -= 2) {
            for (int far = 0; far < 2; far++) {
                boolean tip = far == 1;
                int side = s;
                float from = tip ? 12 : 1.2f;
                float to = tip ? 24 : 12.4f;
                d.on((s > 0 ? ARM_L : ARM_R) + far);
                d.put(field(s > 0 ? from : -to, 4, -12, s > 0 ? to : -from, 11, 8, (x, y, z) -> {
                    float ax = x * side;
                    float high = 8.3f - (ax / 24) * (ax / 24) * 3.2f;
                    double front = 7.5 - ax * 0.22 + Math.sin(ax * 0.9) * 0.6;
                    double back = -9 + ax * 0.2 - Math.abs(Math.sin(ax * 0.45)) * 2.2;
                    return Math.abs(y - high) < 0.6f && z <= front && z >= back;
                }), (x, y, z) -> {
                    float ax = x * side;
                    return Math.abs(z - (4 - ax * 0.15f)) < 0.6f || Math.abs(z - (-2.5f - ax * 0.03f)) < 0.6f ? dark : skin;
                });
            }
            d.put(rod(s * 22, 5.4f, 1.2f, s * 23.4f, 4.2f, 3.6f, 0.6f, 0.3f), dark);
        }
        d.on(RUDDER).put(rod(0, 8, -7, 0, 7, -20, 1.2f, 0.5f), body).put(field(-3, 6, -22, 3, 8, -17, (x, y, z) -> Math.abs(y - 7) < 0.6f && Math.abs(x) < (z + 22) * 0.55f), skin);
        return d.done(CUBE);
    }

    static final int KITE = 0x7a4a30;
    static final int KITE_DARK = 0x3b2a24;

    /** The kite: joints as the glider's, long wings that end in fingers, and a forked tail to steer with. Seen from below there is a pale patch in each wing. */
    static Anatomy kite() {
        Draft d = new Draft();
        int pale = 0xd9cdb4;
        int red = 0xa35a34;
        d.joint(-1, Hurtable.TRUNK, Hide.FEATHERS, 0, 8, 0);
        d.joint(TRUNK, Hurtable.HEAD, Hide.FEATHERS, 0, 8.8f, 6);
        for (int s = 1; s >= -1; s -= 2) {
            int arm = d.joint(TRUNK, Hurtable.WINGS + (s > 0 ? 0 : 1), Hide.FEATHERS, s * 1.8f, 9, 2);
            d.joint(arm, Hurtable.WINGS + (s > 0 ? 0 : 1), Hide.FEATHERS, s * 13, 9.6f, 3);
        }
        d.joint(TRUNK, Hurtable.TAIL, Hide.FEATHERS, 0, 8, -6);
        d.on(TRUNK).put(egg(0, 8, 0.4f, 2.3f, 2.2f, 7.6f), (x, y, z) -> y < 7.6f ? pale : Math.floorMod((int) Math.floor(z * 0.9f + x), 3) == 0 ? KITE_DARK : KITE);
        for (int s = -1; s <= 1; s += 2) {
            d.put(rod(s * 1, 6, -1.6f, s * 1.1f, 5.2f, -4.4f, 0.6f, 0.4f), 0xd8a83a); // its feet, drawn up
        }
        d.on(HEAD).put(egg(0, 9.2f, 8.4f, 1.9f, 1.8f, 2.5f), (x, y, z) -> Math.floorMod((int) Math.floor(x * 1.3f + z), 3) == 0 ? 0xb8ab90 : pale);
        d.put(rod(0, 9, 10.6f, 0, 8.7f, 12, 0.8f, 0.6f), 0xd8a83a).put(rod(0, 8.5f, 12.2f, 0, 7.7f, 12.5f, 0.5f, 0.3f), 0x2a2422);
        for (int s = -1; s <= 1; s += 2) {
            d.put(ball(s * 1.5f, 9.6f, 9.7f, 0.5f), 0x1c1614);
        }
        for (int s = 1; s >= -1; s -= 2) {
            for (int far = 0; far < 2; far++) {
                boolean tip = far == 1;
                int side = s;
                float from = tip ? 13 : 1.4f;
                float to = tip ? 30 : 13.4f;
                d.on((s > 0 ? ARM_L : ARM_R) + far);
                d.put(field(s > 0 ? from : -to, 8, -9, s > 0 ? to : -from, 12, 8, (x, y, z) -> {
                    float ax = x * side;
                    float high = 9 + (ax < 13 ? ax * 0.05f : 0.65f + (ax - 13) * 0.02f);
                    // Forward to the wrist, and back from there; out at the end single feathers with air between them.
                    double front = ax < 13 ? 5 + ax * 0.13 : 6.7 - (ax - 13) * 0.33;
                    double back = ax < 13 ? -5.2 + ax * 0.08 - 0.5 * Math.abs(Math.sin(ax * 0.8)) : -4.2 + (ax - 13) * 0.12 - 0.4 * Math.abs(Math.sin(ax * 0.9));
                    boolean finger = ax < 22 || Math.floorMod((int) Math.floor(z + ax * 0.45f), 3) != 0;
                    float thick = ax < 22 ? 1 : 0.55f;
                    return Math.abs(y - high) < thick && z <= front && z >= back && finger;
                }), (x, y, z) -> {
                    float ax = x * side;
                    if (ax > 21) {
                        return KITE_DARK;
                    }
                    // Pale below but for the long feathers, like so many that soar: that is what is seen of it from far off.
                    boolean below = y < 9 + (ax < 13 ? ax * 0.05f : 0.65f + (ax - 13) * 0.02f);
                    if (below ? z > -2.6f + ax * 0.05f : ax > 13.5f && ax < 19 && z < 2.5f) {
                        return pale;
                    }
                    return z < -2.6f + ax * 0.05f ? KITE_DARK : z > 2.5f ? red : Math.floorMod((int) Math.floor(ax * 0.7f), 3) == 0 ? 0x64402c : KITE;
                });
            }
        }
        d.on(RUDDER).put(field(-5, 7, -17, 5, 9, -5, (x, y, z) -> {
            float back = -z - 5.5f;
            float ax = Math.abs(x);
            return Math.abs(y - 8) < 0.55f && ax < 1.1f + back * 0.36f && back < 6.2f + ax * 1.15f;
        }), (x, y, z) -> Math.floorMod((int) Math.floor(z), 3) == 0 ? 0x8a4a2c : red);
        return d.done(CUBE);
    }

    /** The net-spinner's body, its head, and eight legs of two pieces: left and right in turn, from behind to the front. */
    static final int SPIN_LEG = 2;

    static float spinX(int k) {
        return (k % 2 == 0 ? 1 : -1) * (22 + k / 2 % 2 * 7);
    }

    static float spinZ(int k) {
        return (-3 + k / 2 * 5) * 2.6f - 9;
    }

    static Anatomy spinner() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.TRUNK, Hide.SHELL, 0, 8, 4);
        d.joint(TRUNK, Hurtable.HEAD, Hide.SHELL, 0, 8, 12);
        for (int k = 0; k < 8; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            float z = -3 + k / 2 * 5;
            int up = d.joint(TRUNK, Hurtable.LEGS + k, Hide.HORN, s * 7, 8, z);
            d.joint(up, Hurtable.LEGS + k, Hide.HORN, s * 17, 20 - k / 2, z * 1.7f - 3);
        }
        d.on(TRUNK).put(egg(0, 8, 1, 9, 7.4f, 11), mott(0xb8ab90, 0x8f8470, 0.4f));
        for (int i = 0; i < 5; i++) {
            d.paint(egg(0, 14 - i * 0.5f, 7 - i * 4, 4.6f - i * 0.5f, 3, 1), 0x6e6656);
        }
        d.on(HEAD).put(egg(0, 8.4f, 16, 6, 4.6f, 5), 0x8a6d4c);
        for (int i = 0; i < 4; i++) {
            d.put(ball(-3.6f + i * 2.4f, 11, 20 - Math.abs(i - 1.5f) * 0.5f, 0.95f), glow(0xff8f3a, 0.35f));
        }
        for (int s = -1; s <= 1; s += 2) {
            d.tube(1.3f, 0.5f, 0x5c3b25, s * 2.6f, 7, 19, s * 3.6f, 4.4f, 22.5f, s * 1.4f, 2.4f, 23.5f);
        }
        for (int k = 0; k < 8; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            float z = -3 + k / 2 * 5;
            float ky = 20 - k / 2;
            float kz = z * 1.7f - 3;
            int up = SPIN_LEG + k * 2;
            d.on(up).put(rod(s * 7, 8, z, s * 17, ky, kz, 1.9f, 1.4f), 0xa98a63);
            d.on(up + 1).put(rod(s * 17, ky, kz, spinX(k), 0.6f, spinZ(k), 1.4f, 0.75f), (x, y, zz) -> Math.floorMod((int) Math.floor(y), 7) < 2 ? 0x8a6d4c : 0xa98a63);
        }
        return d.done(CUBE);
    }

    /** One of the big ones among the Risers: its bell, what is lit inside it, and its threads. */
    static Anatomy bell() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.TRUNK, Hide.FLESH, 0, 0, 0);
        int threads = d.joint(TRUNK, Hurtable.TAIL, Hide.FLESH, 0, -3, 0);
        int pale = glow(0xbfe6df, 0.35f);
        d.on(TRUNK).put(egg(0, 0, 0, 7, 8, 7).shell(0.7f).where((x, y, z) -> y > -3 && (Math.floorMod((int) Math.floor(Math.atan2(z, x) * 4), 2) == 0 || y > 4)), pale);
        d.put(egg(0, 1.6f, 0, 2.2f, 3.4f, 2.2f), glow(0x78d6e2, 0.9f)).put(ball(0, -2, 0, 1.3f), glow(0x7fe8ff, 1));
        for (int i = 0; i < 4; i++) {
            float c = (float) Math.cos(i * 1.57);
            float s = (float) Math.sin(i * 1.57);
            d.put(rod(c * 5, 3, s * 5, c * 10, 1, s * 10, 0.6f, 0.4f), pale);
        }
        d.on(threads);
        for (int i = 0; i < 7; i++) {
            float b = i * 0.9f;
            d.put(rod((float) Math.cos(b) * 5.4f, -3, (float) Math.sin(b) * 5.4f, (float) (Math.cos(b) * 4.6 + Math.sin(i)), -13 - com.example.abyss.life.Sculpt.hash(i, 1, 1) * 8, (float) Math.sin(b) * 4.6f, 0.5f, 0.4f), glow(0xe4f1f2, 0.3f));
        }
        return d.done(CUBE);
    }
}
