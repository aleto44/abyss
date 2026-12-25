package com.example.abyss.life;

import com.example.abyss.item.Kind;
import com.example.abyss.life.Relics.Held;
import com.example.abyss.life.Sculpt.Paint;
import com.example.abyss.life.Things.Grip;

import static com.example.abyss.life.Relics.HALF;
import static com.example.abyss.life.Relics.path;
import static com.example.abyss.life.RelicsArms.BONE2;
import static com.example.abyss.life.RelicsArms.DARK;
import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.disc;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/** The later augments as they are found, before they are in anybody: each a small thing with something of what it does to it. */
final class RelicsFound {

    private static final int HORN = 0xcbb78f, HIDE = 0xa98a63, HIDE2 = 0x8a6d4c, MANTLE = 0xd68a7e, RIDGE = 0x8f8470, HOOF = 0x3a3029, FUR = 0x533728, SILK = 0xe9efe9,
            SPARK = glow(0xbfe4ff, 1), CHARGED = glow(0x9cc9e6, 0.4f);

    private RelicsFound() {
    }

    /** Null if it isn't one of these. */
    static Held shape(Sculpt q, Kind k) {
        q.joint(0, 0, 0);
        switch (k) {
            case SPARE_HANDS -> glove(q);
            case BELL_THROAT -> bell(q);
            case BOULDER -> pebble(q);
            case SPRING_SHINS -> hoof(q);
            case SPINNERET -> spool(q);
            case TIDAL_BLOOD -> sea(q);
            case RAM_BROW -> brow(q);
            case STORM_VEIN -> vein(q);
            case FEELERS -> feelers(q);
            case MOULT -> skin(q);
            case MANTIS_ARMS -> arm(q);
            case STING -> tail(q);
            default -> {
                return null;
            }
        }
        return new Held(Grip.PALM, false);
    }

    /** A leather glove with a hand still in it: the fingertips are out of it, and it holds itself out to be shaken. */
    private static void glove(Sculpt q) {
        q.put(disc(0, 0, 1.6f, 0, 1), 0xa9775a);
        q.put(rod(0, 0.6f, 0, 0, 4.4f, 0, 2.2f, 1.9f).where((x, y, z) -> y > 0.7f), Look.LEATHER2);
        q.put(disc(0, 0, 2.7f, 1.3f, 2.4f), Look.LEATHER);
        q.put(box(-0.8f, 1.4f, 2, 0.8f, 2.5f, 3), Look.BRASS);
        q.put(egg(0, 6.2f, 0, 3.2f, 3.2f, 1.6f), Look.LEATHER2);
        float[] tall = {4, 5.2f, 5, 3.6f};
        for (int i = 0; i < 4; i++) {
            float x = (i - 1.5f) * 6 * HALF; // two cubes each, and one between
            q.put(rod(x * 0.86f, 7, 0, x, 8.2f + tall[i] * 0.55f, 0.4f, 0.72f), Look.LEATHER2);
            q.put(rod(x, 8.4f + tall[i] * 0.55f, 0.4f, x, 8.2f + tall[i], 1.1f, 0.7f), Look.SKIN);
        }
        q.put(rod(2.6f, 4.6f, 0.4f, 4.8f, 6.4f, 1.4f, 0.95f), Look.LEATHER2);
        q.put(rod(4.8f, 6.4f, 1.4f, 5.5f, 8.2f, 1.9f, 0.85f, 0.75f), Look.SKIN);
    }

    /** A bell of bone. What hangs in it is a tongue, and a wet one. */
    private static void bell(Sculpt q) {
        float k = 0.42f;
        q.put(field(-17 * k, 4 * k, -17 * k, 17 * k, 29 * k, 17 * k, (x, y, z) -> {
            double r = Math.hypot(x, z) / k;
            double w = around(y / k);
            return r < w && (r > w - 2.3 || y > 26.4f * k);
        }), (x, y, z) -> Math.abs(y / k - 7) < 1.4f || Math.abs(y / k - 19) < 1 ? RIDGE : noise(x * 1.1f, y * 0.3f, z * 1.1f) > 0.6f ? Look.CANVAS : HORN);
        q.put(field(-2.4f, 11, -1, 2.4f, 16, 1, (x, y, z) -> Math.hypot(Math.hypot(x, y - 13.4f) - 1.5, z) < 0.62), HORN);
        path(q, new float[][]{{0, 8.4f, 0}, {0, 4.2f, 0}, {0.3f, 1.8f, 0.6f}, {0.7f, 0.4f, 2.2f}}, 1.1f, 1.55f, MANTLE);
    }

    private static double around(float y) {
        return y > 21 ? Math.sqrt(Math.max(0, 64 - (y - 21) * (y - 21) * 1.1)) : 8 + Math.pow((21 - y) / 17, 2.2) * 7;
    }

    /** A pebble that nobody would look at twice, if the ground had not cracked under it. */
    private static void pebble(Sculpt q) {
        q.put(field(-3.4f, 0, -3, 3.4f, 4.8f, 3, (x, y, z) -> {
            double r = Math.sqrt(x * x / 10.6 + (y - 2.2) * (y - 2.2) / 5.4 + z * z / 7.8);
            return r < 1.02 - noise(x * 0.55f, y * 0.55f, z * 0.55f) * 0.2;
        }), (x, y, z) -> Math.abs(noise(x * 0.4f + 3, y * 0.4f, z * 0.4f) - 0.5f) < 0.045f ? 0xa7a49b : noise(x * 0.8f, y * 0.8f, z * 0.8f) > 0.55f ? 0x6a6961
                : 0x7c7a72);
    }

    /** A goat's foot as far as the shin, a coil of horn round it like a spring. */
    private static void hoof(Sculpt q) {
        float k = 0.42f;
        q.put(field(-8 * k, 0, -7 * k, 8 * k, 9 * k, 10 * k, (x, y, z) -> {
            float t = y / k / 9;
            return Math.hypot(x / k / (6.6 - t * 1.8), (z / k - 1.6 + t * 1.4) / (7.6 - t * 2.2)) < 1 && !(Math.abs(x - HALF) < HALF && z > 0.6f);
        }), HOOF);
        q.put(egg(0, 10 * k, -0.2f, 5.4f * k, 2.6f * k, 5 * k), FUR);
        Paint hair = (x, y, z) -> noise(x * 1.1f, y * 0.5f, z * 1.1f) > 0.55f ? HIDE2 : HIDE;
        q.put(rod(0, 11 * k, -0.6f * k, 0, 25 * k, -3.4f * k, 3 * k, 3.6f * k), hair);
        q.put(rod(0, 25 * k, -3.4f * k, 0, 33 * k, k, 3.8f * k, 4.4f * k), (x, y, z) -> y > 33.4f * k ? MANTLE : hair.at(x, y, z));
        q.put(ball(0, 34.8f * k, 1.6f * k, 1), HORN);
        float[][] coil = new float[33][];
        for (int i = 0; i < coil.length; i++) {
            float a = i * 0.62f;
            coil[i] = new float[]{(float) Math.cos(a) * 2.75f, 4.6f + i * 0.2f, (float) Math.sin(a) * 2.75f - 0.6f - i * 0.018f};
        }
        path(q, coil, 0.52f, 0.52f, Look.CREAM);
    }

    /** A spool wound with silk. Its end goes up and is not to be found. */
    private static void spool(Sculpt q) {
        for (int s = -1; s <= 1; s += 2) {
            q.put(field(s * 3.9f - 0.67f, 0, -3.5f, s * 3.9f + 0.67f, 7, 3.5f, (x, y, z) -> Math.hypot(y - 3.4f, z) < 3.35),
                    (x, y, z) -> Math.hypot(y - 3.4f, z) > 2.4 ? 0x4b3320 : 0x6a4a2f);
        }
        q.put(field(-3.4f, 0.6f, -3, 3.4f, 6.4f, 3, (x, y, z) -> Math.hypot(y - 3.4f, z) < 2.45 + Math.sin(x * 1.3) * 0.22),
                (x, y, z) -> Math.floorMod((int) Math.floor(x * 1.5f + Math.atan2(z, y - 3.4f) * 0.4f + 40), 2) == 0 ? SILK : Look.CANVAS);
        q.put(rod(-5.2f, 3.4f, 0, 5.2f, 3.4f, 0, 0.7f), 0x4b3320);
        path(q, new float[][]{{1.4f, 5.6f, 1}, {2, 8.4f, 1.8f}, {1.6f, 11.4f, 1}, {2.4f, 15, 1.4f}}, 0.5f, 0.45f, SILK);
    }

    /** A glass of sea, sealed with wax. The water in it stands aslant, for it has a tide. */
    private static void sea(Sculpt q) {
        float r = 5;
        float mid = 5.6f;
        q.put(ball(0, mid, 0, r - 0.7f).where((x, y, z) -> y < level(x, z)), (x, y, z) -> y > level(x, z) - 0.45f ? 0xe4f1f2
                : noise(x * 0.5f, y * 0.5f, z * 0.5f) > 0.55f ? 0x58b7d8 : 0x3b8ea3);
        // The glass over the water is seen by its outline only.
        q.fill(ball(0, mid, 0, r).shell(0.5f).where((x, y, z) -> y > level(x, z) && (RelicsGear.rib(x) || RelicsGear.rib(z))), 0xbfe0e2);
        q.put(field(-2, 10, -2, 2, 12.6f, 2, (x, y, z) -> Math.hypot(x, z) < 1.65), 0xbfe0e2);
        q.put(disc(0, 0, 2, 11.8f, 13.4f), Look.MAROON);
        q.put(egg(0, 13.4f, 0, 1.8f, 0.8f, 1.8f), Look.MAROON);
        float[][] drops = {{0.4f, 2.4f}, {2.2f, 1.2f}, {3.9f, 2.9f}};
        for (float[] d : drops) {
            float c = (float) Math.cos(d[0]) * 1.95f;
            float n = (float) Math.sin(d[0]) * 1.95f;
            q.put(rod(c, 12.2f, n, c, 12.2f - d[1], n, 0.5f), Look.MAROON);
        }
        q.put(field(-3.2f, 0, -3.2f, 3.2f, 1.4f, 3.2f, (x, y, z) -> Math.abs(Math.hypot(x, z) - 2.6) < 0.62), Look.LEATHER2);
    }

    private static float level(float x, float z) {
        return 5.9f + x * 0.36f + (float) Math.sin(x * 1.6f + z * 0.7f) * 0.4f;
    }

    /** The brow of a ram: a plate of horn with the two horns on it, curled right round. */
    private static void brow(Sculpt q) {
        q.put(egg(0, 4.6f, -1.2f, 3.6f, 4.5f, 2.6f).where((x, y, z) -> z > -1.6f && y > 0.4f), (x, y, z) -> noise(x * 0.6f, y * 0.6f, z * 0.6f) > 0.6f ? HIDE2 : HORN);
        q.put(rod(0, 7.6f, 0.6f, 0, 2.4f, 1.6f, 1.2f, 0.8f), HORN);
        for (int s = -1; s <= 1; s += 2) {
            float[] was = {s * 2, 7.2f, -0.6f};
            for (int i = 1; i < 14; i++) {
                float a = i * 0.46f;
                float[] at = {s * (2.3f + i * 0.36f), 6.6f + (float) Math.sin(a) * 3, -0.6f - (1 - (float) Math.cos(a)) * 2.6f};
                q.put(rod(was[0], was[1], was[2], at[0], at[1], at[2], 1.45f - i * 0.07f, 1.38f - i * 0.07f), i % 3 == 0 ? HIDE2 : HORN);
                was = at;
            }
            q.put(egg(s * 1.7f, 3.8f, 0.9f, 0.7f, 0.5f, 0.7f), DARK);
        }
    }

    /** What lightning left in the sand: a branched pipe of glass, some of it still charged. */
    private static void vein(Sculpt q) {
        Paint glass = (x, y, z) -> noise(x * 0.9f, y * 0.9f, z * 0.9f) > 0.66f ? SPARK : noise(x * 0.7f + 4, y * 0.7f, z * 0.7f) > 0.6f ? CHARGED
                : noise(x * 0.5f, y * 0.5f, z * 0.5f) > 0.45f ? 0xc9b48a : 0x6a6961;
        path(q, new float[][]{{0, 0, 0}, {0.6f, 3.4f, 0.3f}, {-0.3f, 6.4f, -0.2f}, {0.3f, 9, 0}}, 1.35f, 1, glass);
        path(q, new float[][]{{0.3f, 9, 0}, {-1.6f, 12, 0.6f}, {-1.4f, 14.4f, 0.2f}, {-3, 18.6f, 0.9f}}, 0.95f, 0.5f, glass);
        path(q, new float[][]{{0.3f, 9, 0}, {2, 11, -0.6f}, {2.3f, 14, -0.2f}, {4, 16.6f, -0.8f}}, 0.95f, 0.5f, glass);
        path(q, new float[][]{{-1.4f, 14.4f, 0.2f}, {-0.2f, 17, -0.6f}, {-0.4f, 20.4f, -0.3f}}, 0.7f, 0.45f, glass);
        path(q, new float[][]{{0.4f, 5, 0}, {2.6f, 6.6f, 1}, {3.2f, 8.4f, 1.4f}}, 0.75f, 0.45f, glass);
        q.put(egg(0, 0, 0, 2.3f, 0.9f, 2.3f).where((x, y, z) -> y > -0.4f), 0xc9b48a);
    }

    /** A pair of a moth's feelers, combed, each bending its own way. */
    private static void feelers(Sculpt q) {
        for (int e = -1; e <= 1; e += 2) {
            float[][] p = new float[9][];
            for (int i = 0; i < p.length; i++) {
                float t = i / 8f;
                p[i] = new float[]{e * (1.1f + t * 1.5f + t * t * 4), 0.6f + t * 14 - t * t * 2, (float) Math.sin(t * 2.6f) * 1.6f};
            }
            path(q, p, 0.62f, 0.45f, HIDE2);
            // The comb: far enough apart that each tooth is seen, and swept towards the end.
            for (int i = 1; i < 8; i++) {
                float t = i / 8f;
                float far = 2.9f * (float) Math.sin(Math.min(1, t + 0.1f) * 2.8f) + 0.4f;
                for (int s = -1; s <= 1; s += 2) {
                    q.fill(rod(p[i][0], p[i][1], p[i][2], p[i][0] + s * far * (s == e ? 0.95f : 0.5f), p[i][1] + far * 0.55f, p[i][2] + 0.3f, 0.45f, 0.42f),
                            i % 3 == 0 ? HIDE2 : 0xd3b48a);
                }
            }
        }
        q.put(egg(0, 0.6f, 0, 1.9f, 1.1f, 1.4f), FUR);
    }

    /** Somebody's whole skin, standing empty, open down the back it was left by. */
    private static void skin(Sculpt q) {
        Paint husk = (x, y, z) -> noise(x, y * 0.6f, z) > 0.6f ? HORN : noise(x * 0.5f, y * 1.2f, z * 0.5f) > 0.62f ? 0xb58a5e : Look.CANVAS;
        q.put(egg(0, 16.4f, -0.1f, 1.3f, 1.6f, 1.2f), DARK);
        q.put(rod(0, 8.4f, -0.2f, 0, 12.6f, -0.2f, 1.6f, 1.9f), DARK);
        husk(q, egg(0, 16.4f, 0, 2, 2.4f, 2), husk);
        husk(q, rod(0, 8.4f, 0, 0, 12.6f, 0, 2.2f, 2.6f), husk);
        for (int e = -1; e <= 1; e += 2) {
            q.put(rod(e * 3, 12.8f, 0, e * 4.3f, 8.6f, 0.6f, 1, 0.8f), husk);
            q.put(rod(e * 4.3f, 8.6f, 0.6f, e * 4, 4.8f, 1.7f, 0.8f, 0.62f), husk);
            q.put(rod(e * 1.25f, 7.4f, 0, e * 1.5f, 1.4f, 0.3f, 1.15f, 0.9f), husk);
            q.put(egg(e * 1.55f, 0.5f, 0.9f, 1.1f, 0.65f, 1.7f), husk);
        }
        // Eyes that are only holes.
        for (int e = -1; e <= 1; e += 2) {
            q.put(box(e > 0 ? 0.35f : -1.3f, 16.2f, 1.2f, e > 0 ? 1.3f : -0.35f, 17.2f, 2.3f), DARK);
        }
        for (int i = 0; i < 5; i++) {
            q.put(egg((float) Math.cos(i * 1.3f) * 3.6f, 0.3f, (float) Math.sin(i * 1.3f) * 2.8f, 1, 0.45f, 0.7f), husk);
        }
    }

    /** Leaves out the slit down the back, and a hole here and there. */
    private static void husk(Sculpt q, Sculpt.Form f, Paint paint) {
        q.put(f.where((x, y, z) -> !(z < 0 && y > 6.4f && Math.abs(x + Math.sin(y * 1.5) * 0.4) < 0.75 + (y > 9 && y < 13 ? 0.5 : 0))
                && hash((int) Math.floor(x / 1.4f), (int) Math.floor(y / 1.4f), (int) Math.floor(z / 1.4f)) > 0.05f), paint);
    }

    /** A mantis's foreleg, folded shut on its teeth. */
    private static void arm(Sculpt q) {
        Paint chitin = (x, y, z) -> noise(x * 0.5f, y * 0.4f, z * 0.5f) > 0.55f ? RelicsArms.CHITIN2 : RelicsArms.CHITIN;
        q.put(rod(-1.2f, 0, 0, 2.6f, 11.4f, 0, 1.2f, 2), chitin);
        q.put(ball(2.8f, 12.2f, 0, 1.9f), RelicsArms.CHITIN2);
        path(q, new float[][]{{2.8f, 12.2f, 0}, {6, 10, 0}, {6.6f, 6, 0}, {5, 2.4f, 0}, {2.6f, 0, 0}}, 1.5f, 0.55f, (x, y, z) -> y < 3 ? BONE2 : Look.CREAM);
        path(q, new float[][]{{3.8f, 13, 0}, {7, 10.8f, 0}, {7.7f, 6.4f, 0}, {6.4f, 3.2f, 0}}, 0.95f, 0.6f, chitin);
        for (int i = 0; i < 4; i++) {
            q.put(rod(5.4f - i * 0.25f, 8.8f - i * 1.9f, 0, 3.4f - i * 0.35f, 8 - i * 1.9f, 0, 0.7f, 0.4f), Look.CREAM);
        }
        q.put(egg(-1.4f, -0.2f, 0, 1.6f, 1.1f, 1.5f), 0xa8434f);
    }

    /** The end of a tail, that curls up over itself to a sting, with a drop on it. */
    private static void tail(Sculpt q) {
        float[][] p = {{-3.6f, 1.6f, 0}, {-0.4f, 1.6f, 0}, {2.8f, 2.4f, 0}, {5.2f, 4.8f, 0}, {5.8f, 8.2f, 0}, {4.2f, 11.2f, 0}, {1.4f, 12.6f, 0}};
        for (int i = 0; i < p.length - 1; i++) {
            float r = 2 - i * 0.16f;
            float[] a = p[i];
            float[] b = p[i + 1];
            q.put(rod(a[0], a[1], 0, b[0], b[1], 0, r, r - 0.3f), i % 2 == 0 ? Look.MAROON : 0x7e2430);
            q.put(ball(b[0], b[1], 0, r - 0.05f).where((x, y, z) -> Math.abs((x - b[0]) * (b[0] - a[0]) + (y - b[1]) * (b[1] - a[1])) < 1.3f), 0x1d1b22);
        }
        q.put(egg(-0.8f, 12.6f, 0, 2.5f, 2, 2), (x, y, z) -> noise(x * 0.8f, y * 0.8f, z * 0.8f) > 0.6f ? Look.RED : Look.MAROON);
        path(q, new float[][]{{-2.6f, 12.2f, 0}, {-4.4f, 11, 0}, {-5.2f, 8.6f, 0}}, 1, 0.42f, (x, y, z) -> y < 10.4f ? Look.CREAM : 0x1d1b22);
        q.put(ball(-5.3f, 8, 0, 0.6f), glow(0xd8ff7a, 0.7f));
    }
}
