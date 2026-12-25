package com.example.abyss.mob;

import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;
import static com.example.abyss.mob.Anatomy.mott;
import static com.example.abyss.mob.Inks.*;

import com.example.abyss.life.Hide;
import com.example.abyss.life.Sculpt.Paint;
import com.example.abyss.mob.Anatomy.Draft;

/** The bodies of what lives among the Splinters and in the great dead tree, after the drawings of the design workshop. */
final class SplinterBodies {

    private static final float CUBE = ThroatBodies.CUBE;

    private SplinterBodies() {
    }

    // The seamsnake: a head and a belt of pieces behind it, each drawn round its own middle and hung on nothing, for it follows its way.
    static final int SEAM_HEAD = 0, SEAM = 1, SEAMS = 13;
    /** How long a piece of it is, in units. */
    static final float SEAM_PIECE = 11.5f;

    static Anatomy seamsnake() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.HEAD, Hide.FLESH, 0, 0, 0);
        for (int i = 0; i < SEAMS; i++) {
            d.joint(i == 0 ? SEAM_HEAD : SEAM + i - 1, i < 7 ? Hurtable.TRUNK : Hurtable.TAIL, Hide.FLESH, 0, 0, -SEAM_PIECE * (i + 0.5f));
        }
        d.on(SEAM_HEAD).put(egg(0, 0.4f, 3, 5.6f, 2.3f, 7), SNAKE).put(egg(-0.2f, -1.2f, 3.6f, 4.6f, 1.4f, 6), SNAKE2);
        for (int i = 0; i < 4; i++) {
            d.put(ball(-4.5f + i * 3, 1.5f, 8.4f - Math.abs(i - 1.5f) * 1.2f, 0.95f), DARK);
        }
        d.put(rod(0, -0.8f, 9, 0.6f, -1, 13, 0.5f, 0.4f), ROSE).put(rod(0.6f, -1, 13, 2, -0.8f, 15, 0.4f), ROSE).put(rod(0.6f, -1, 13, -1, -0.8f, 15, 0.4f), ROSE);
        for (int i = 0; i < SEAMS; i++) {
            float t = i / (float) SEAMS;
            float w0 = 5 * (1 - t * 0.62f);
            float w1 = 5 * (1 - (i + 1f) / SEAMS * 0.62f) - (i == SEAMS - 1 ? 1.4f : 0);
            float to = -SEAM_PIECE * i + 1;
            float from = -SEAM_PIECE * (i + 1) - 1;
            d.on(SEAM + i).put(field(-6, -3, from, 6, 3, to, (x, y, z) -> {
                float k = (to - z) / (to - from);
                float w = w0 + (w1 - w0) * k;
                float h = w * 0.4f;
                return (x * x) / (w * w) + (y * y) / (h * h) < 1;
            }), (x, y, z) -> Math.floorMod((int) Math.floor(z * 0.42f + Math.abs(x) * 0.25f), 6) < 2 ? SNAKE2 : SNAKE);
        }
        return d.done(CUBE);
    }

    // The false shelf: the bracket it wears on its back, legs that hold to the wood behind it, and two claws under the rim. Its middle is where a shelf grows out of the wall.
    static final int SHELF = 0, CLAW = 1, NIP = 3, EYES = 5, CRAB_LEG = 7;
    static final float SHELF_X = 19, SHELF_Z = 24;

    static Anatomy falseshelf() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.TRUNK, Hide.HORN, 0, 0, 6);
        for (int s = 1; s >= -1; s -= 2) {
            d.joint(SHELF, Hurtable.LEGS + (s > 0 ? 0 : 1), Hide.HORN, s * 9, -3, 16);
        }
        for (int s = 1; s >= -1; s -= 2) {
            d.joint(s > 0 ? CLAW : CLAW + 1, Hurtable.LEGS + (s > 0 ? 0 : 1), Hide.HORN, s * 7, -10, 31);
        }
        for (int s = 1; s >= -1; s -= 2) {
            d.joint(SHELF, Hurtable.HEAD, Hide.FLESH, s * 5, -1, 19);
        }
        for (int k = 0; k < 6; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            d.joint(SHELF, Hurtable.LEGS + 2 + k, Hide.HORN, s * (8 + k / 2 * 2), -3, 12 - k / 2 * 5);
        }
        d.on(SHELF).put(egg(0, 0, 0, SHELF_X, 5.4f, SHELF_Z).where((x, y, z) -> z > -2), (x, y, z) -> {
            double r = Math.hypot(x / SHELF_X, z / SHELF_Z);
            return y < -1 ? FUNGRIM : r > 0.86 ? FUNGRIM : Math.floorMod((int) Math.floor(r * 6), 2) == 1 ? FUNG_A : FUNG_B;
        });
        d.put(egg(0, -4.5f, 9, 10, 3.6f, 9), mott(FUNG_B, FUNGRIM, 0.3f)).paint(box(-3, -7, 16, 3, -5, 19), DARK);
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            d.on(CLAW + i).tube(2.2f, 2.6f, FUNG_B, s * 9, -3, 16, s * 15, -8, 24, s * 7, -10, 31).put(rod(s * 7, -10, 31, s * 2, -8.6f, 35, 2.6f, 0.7f), FUNGRIM);
            d.on(NIP + i).put(rod(s * 7, -11.6f, 31, s * 2.6f, -11.6f, 34.6f, 1.6f, 0.6f), FUNGRIM);
            d.on(EYES + i).put(rod(s * 5, -1, 19, s * 5.6f, -0.6f, 23.6f, 0.8f), FUNG_A).put(ball(s * 5.7f, -0.5f, 24.4f, 1.35f), DARK);
        }
        for (int k = 0; k < 6; k++) {
            int s = k % 2 == 0 ? 1 : -1;
            int i = k / 2;
            d.on(CRAB_LEG + k).tube(1.7f, 0.7f, FUNG_B, s * (8 + i * 2), -3, 12 - i * 5, s * (16 + i * 3), -9, 13 - i * 5, s * (17 + i * 3), -16, 5 - i * 3);
        }
        return d.done(CUBE);
    }

    // The borer: a grub as thick as a barrel, with a head as hard as what it eats; its pieces go after each other along the way it ate.
    static final int BORE_HEAD = 0, MANDIBLE = 1, BORE = 3, BORES = 6;
    static final float BORE_PIECE = 10.5f;

    static Anatomy borer() {
        Draft d = new Draft();
        d.joint(-1, Hurtable.HEAD, Hide.SHELL, 0, 0, 0);
        for (int s = 1; s >= -1; s -= 2) {
            d.joint(BORE_HEAD, Hurtable.HEAD, Hide.HORN, s * 5, -1, 7);
        }
        for (int i = 0; i < BORES; i++) {
            d.joint(i == 0 ? BORE_HEAD : BORE + i - 1, i < 4 ? Hurtable.TRUNK : Hurtable.TAIL, Hide.FLESH, 0, 0, -BORE_PIECE * (i + 0.5f));
        }
        d.on(BORE_HEAD).put(egg(0, 0, 2, 8, 7.4f, 7), mott(RUST, MAROON, 0.4f)).put(egg(0, 2, 6, 5.4f, 4, 4), MAROON);
        Paint soft = (x, y, z) -> noise(x * 0.3f, y * 0.3f, z * 0.3f) > 0.62f ? PROOT2 : WORM;
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            d.on(BORE_HEAD).put(ball(s * 5.4f, 3.6f, 6, 1.1f), DARK);
            d.on(MANDIBLE + i).tube(2.8f, 1, OBS, s * 5, -1, 7, s * 7.6f, -1, 13, s * 2.6f, -1, 19);
        }
        for (int i = 0; i < BORES; i++) {
            float t = 1 - i / (float) BORES;
            float k = 10.6f * (0.7f + 0.34f * (float) Math.sin(Math.PI * Math.min(1, t * 0.9 + 0.16)));
            float z = -BORE_PIECE * i;
            d.on(BORE + i).put(rod(0, 0, z - k * 0.55f + 2, 0, 0, z - BORE_PIECE + 1, k, i == BORES - 1 ? k * 0.6f : k), soft).put(egg(0, 0, z - 0.6f, k * 0.86f, k * 0.86f, k * 0.5f), PROOT2);
            if (i < 3) {
                for (int s = -1; s <= 1; s += 2) {
                    d.put(rod(s * 5, -6, z - 5, s * 6.4f, -10.6f, z - 4, 1.4f, 0.7f), MAROON);
                }
            }
        }
        return d.done(CUBE);
    }
}
