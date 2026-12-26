package com.example.abyss.life;

import com.example.abyss.life.Relics.Held;
import com.example.abyss.life.Sculpt.Form;
import com.example.abyss.life.Things.Grip;

import static com.example.abyss.life.Relics.HALF;
import static com.example.abyss.life.Relics.band;
import static com.example.abyss.life.Relics.path;
import static com.example.abyss.life.Relics.wood;
import static com.example.abyss.life.RelicsArms.CRACK;
import static com.example.abyss.life.RelicsArms.DARK;
import static com.example.abyss.life.RelicsArms.GILT;
import static com.example.abyss.life.RelicsArms.PLATE;
import static com.example.abyss.life.RelicsArms.PLATE2;
import static com.example.abyss.life.RelicsArms.SILVER;
import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.disc;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/** The later artifacts that are carried and used, and the trinkets. Made as large as they are, though the workshop drew the small ones large. */
final class RelicsGear {

    private static final int CLOTH = 0x7c3b46, CLOTH2 = 0x94505a, HONEY = glow(0xe9ab45, 0.18f), HONEY2 = glow(0xffd07a, 0.55f), GLASS = 0xbfe0e2, FOAM = 0xe4f1f2,
            SILK = 0xe9efe9, CORK = 0xa07a52, WAX = 0xefe3c8,
            WAX2 = 0xe8e4da, SHELL = 0xd3b48a, ROSE = 0xc77f86, PLANK2 = 0x84603a, PLANK3 = 0xad8653, SLATE = 0x5c656f, WARM = glow(0xd98a4a, 0.35f);

    private RelicsGear() {
    }

    // ------------------------------------------------------------------ the umbrella

    /** Shut: the cloth lies wound round the stick, a hook for the hand at the one end. */
    static Held shut(Sculpt q) {
        q.joint(0, 3.4f, 0);
        stick(q, 36);
        q.put(field(-3, 8, -3, 3, 35, 3, (x, y, z) -> {
            double fold = 0.35 * Math.sin(Math.atan2(z, x) * 4 + y * 0.35);
            return Math.hypot(x, z) < 0.75 + Math.min(1.35, (y - 7.4) * 0.5) * Math.min(1, (35.6 - y) / 16) + fold * 0.8;
        }), (x, y, z) -> Math.abs(y - 11.4f) < 0.7f ? Look.LEATHER : Math.sin(Math.atan2(z, x) * 4 + y * 0.35) > 0 ? CLOTH2 : CLOTH);
        return new Held(Grip.HAFT, true);
    }

    /** Put up. The hand is as far under it as an arm needs to hold it over the head. */
    static Held open(Sculpt q) {
        q.joint(0, 3.4f, 0);
        float top = 41;
        stick(q, top - 1);
        q.put(field(-18.6f, top - 13, -18.6f, 18.6f, top + 2, 18.6f, (x, y, z) -> {
            double r = Math.hypot(x, z);
            double high = top - r * r * 0.03 - (1 - Math.abs(Math.cos(Math.atan2(z, x) * 4))) * 1.2 * r / 18;
            return r < 18.4 && Math.abs(y - high) < 0.62;
        }), (x, y, z) -> Math.floorMod((int) Math.floor((Math.atan2(z, x) + Math.PI) / 0.7854), 2) == 0 ? CLOTH : CLOTH2);
        for (int i = 0; i < 8; i++) {
            float c = (float) Math.cos(i * 0.7854f);
            float n = (float) Math.sin(i * 0.7854f);
            float[][] rib = new float[7][];
            for (int k = 0; k < rib.length; k++) {
                float r = 17.6f * k / (rib.length - 1);
                rib[k] = new float[]{c * r, top - r * r * 0.03f - 0.9f, n * r};
            }
            path(q, rib, 0.45f, 0.42f, Look.IRON);
            q.put(rod(0, top - 8, 0, c * 8.6f, top - 3, n * 8.6f, 0.42f), Look.IRON);
        }
        q.put(rod(0, top - 9, 0, 0, top - 7.4f, 0, 1.15f), Look.BRASS);
        return new Held(Grip.PALM, false);
    }

    private static void stick(Sculpt q, float to) {
        q.put(rod(0, 2, 0, 0, to, 0, 0.75f), PLANK2);
        q.put(rod(0, to, 0, 0, to + 3.4f, 0, 0.85f, 0.4f), Look.BRASS);
        path(q, new float[][]{{0, 5, 0}, {0, 1, 0}, {0, -0.6f, 0.7f}, {0, -1.3f, 2.1f}, {0, -0.8f, 3.6f}, {0, 0.5f, 4.1f}}, 0.95f, 0.85f, Look.LEATHER2);
    }

    // ------------------------------------------------------------------ hammer, fist, ring

    /** The Patient Hammer: its blows are counted on the side of its head, and a ring on the haft holds them back. */
    static Held hammer(Sculpt q) {
        q.joint(0, 7.6f, 0);
        q.put(rod(0, -0.6f, 0, 0, 24, 0, 1.2f, 1.05f), (x, y, z) -> y < 11 ? band(y) : wood(x, y, z));
        q.put(box(-3.1f, 21, -7.4f, 3.1f, 27.8f, 7.4f), (x, y, z) -> {
            float a = Math.abs(z);
            return a > 5.9f ? PLATE : a > 5.2f ? GILT : noise(x * 0.5f, y * 0.5f, z * 0.5f) > 0.55f ? Look.IRON : PLATE2;
        });
        q.put(field(-3, 12.6f, -3, 3, 15, 3, (x, y, z) -> Math.abs(Math.hypot(x, z) - 2) < 0.85), Look.GOLD);
        for (int i = 0; i < 7; i++) {
            float z = (i - 3) * 4 * HALF + HALF; // a cube each, and one between
            for (int s = -1; s <= 1; s += 2) {
                q.put(box(s > 0 ? 2.8f : -3.6f, 22.8f, z - 0.3f, s > 0 ? 3.6f : -2.8f, 26.2f, z + 0.3f), i < 5 ? CRACK : DARK);
            }
        }
        return new Held(Grip.HAFT, true);
    }

    /** The Far Fist: a glove of plates, worn: the hand is in its fist, and its cuff goes back along the forearm. */
    static Held gauntlet(Sculpt q) {
        q.joint(0, 0, 0);
        fist(q, 0.46f, 9.4f, true);
        return new Held(Grip.HAFT, false);
    }

    /** The same as large as a cart. */
    static void fist(Sculpt q) {
        q.joint(0, 0, 0);
        fist(q, 3.1f, 22, false);
    }

    /**
     * A left fist or a right one is the same: its knuckles ahead, its fingers closed under it, and on its back a dial. {@code from}: how far along the glove its
     * place is.
     */
    private static void fist(Sculpt q, float k, float from, boolean cuff) {
        float f = from; // everything is given so far along the glove, up from its palm, and across, as the workshop had it
        if (cuff) {
            q.put(rod(0, 0, -f, 0, 0, 16 * k - f, 8 * k, 6.2f * k).where((x, y, z) -> z > -f),
                    (x, y, z) -> Math.floorMod((int) Math.floor((z + f) / k / 3.6f), 2) == 0 ? PLATE2 : PLATE);
            q.put(field(-9.2f * k, -9.2f * k, -f - k, 9.2f * k, 9.2f * k, -f + 2 * k, (x, y, z) -> Math.hypot(x, y) < 9.2 * k), GILT);
            q.cut(field(-6 * k, -6 * k, -f - 9 * k, 6 * k, 6 * k, 3 * k - f, (x, y, z) -> Math.hypot(x, y) < 5.4 * k));
        } else {
            q.put(rod(0, 0, 9 * k - f, 0, 0, 16 * k - f, 6.6f * k, 6.2f * k).where((x, y, z) -> z > 9 * k - f), PLATE2);
        }
        float fine = 0.4f / k;
        q.put(egg(0, 0, 24 * k - f, 8.4f * k, 6.6f * k, 7.6f * k), (x, y, z) -> noise(x * fine * 0.7f, y * fine * 0.7f, z * fine * 0.7f) > 0.64f ? PLATE2 : PLATE);
        for (int i = 0; i < 4; i++) {
            float x = (-6 + i * 4) * k;
            int plate = i % 2 == 0 ? PLATE2 : 0x8f979d;
            q.put(rod(x, -3 * k, 28 * k - f, x, -9.6f * k, 26.6f * k - f, 2.3f * k), plate);
            q.put(rod(x, -9.6f * k, 26.6f * k - f, x, -9.4f * k, 20 * k - f, 2.1f * k), plate);
            q.put(ball(x, -3.4f * k, 30.2f * k - f, 1.8f * k), GILT);
        }
        q.put(rod(8.6f * k, -3 * k, 22 * k - f, 4 * k, -10.4f * k, 18.6f * k - f, 2.3f * k, 2 * k), PLATE);
        q.put(field(-6 * k, 5 * k, 17 * k - f, 6 * k, 9.4f * k, 29 * k - f, (x, y, z) -> Math.hypot(x, z - (23 * k - f)) < 5.6 * k && y < 8.6 * k), Look.BRASS);
        q.put(field(-4 * k, 6 * k, 19 * k - f, 4 * k, 10 * k, 27 * k - f, (x, y, z) -> Math.hypot(x, z - (23 * k - f)) < 3 * k
                && y < 8.2 * k + (k > 1 ? 1 : 2 * HALF)), RelicsArms.TEAL);
    }

    /** Thick Air: a ring with something like honey stretched across it, that sags into strings and is seen through. */
    static Held ring(Sculpt q) {
        q.joint(0, 3, 0);
        float mid = 13.2f;
        q.put(field(-7.4f, mid - 7.4f, -1, 7.4f, mid + 7.4f, 1, (x, y, z) -> Math.hypot(Math.hypot(x, y - mid) - 6.3, z) < 0.92),
                (x, y, z) -> Math.floorMod((int) Math.floor((Math.atan2(y - mid, x) + 4) * 4), 3) == 0 ? GILT : Look.BRASS);
        // It hangs down from the rim in strings, of which some reach across, and lies in it below.
        q.put(field(-6, mid - 6, -HALF * 2, 6, mid + 6, 0, (x, y, z) -> {
            int string = (int) Math.floor(x / (2 * HALF));
            double half = Math.sqrt(Math.max(0, 5.5 * 5.5 - x * x));
            double down = mid + half - y;
            boolean hangs = Math.floorMod(string, 2) == 0 && down < half * (0.35 + 2.1 * hash(string, 3, 1));
            return z < 0 && z > -2 * HALF && Math.hypot(x, y - mid) < 5.5
                    && (hangs || down < 0.8 + 1.6 * hash(string, 1, 8) || 2 * half - down < 0.9 + noise(x * 0.7f, 2, 2));
        }), (x, y, z) -> noise(x * 0.9f, y * 0.35f, 4) > 0.55f ? HONEY2 : HONEY);
        q.put(rod(0, 0.6f, 0, 0, 6.2f, 0, 0.95f), (x, y, z) -> band(y));
        q.put(ball(0, 0, 0, 1.25f), Look.BRASS);
        q.put(rod(-1.4f, 6.7f, 0, 1.4f, 6.7f, 0, 0.9f), Look.BRASS);
        return new Held(Grip.PALM, false);
    }

    // ------------------------------------------------------------------ candle, bottle, shell

    /** How tall what is left of a Slow Candle is above its dish: its flame sits on the wick, 1.6 over that. */
    static float tall(float burnt) {
        return 10.6f - 8.4f * burnt;
    }

    /** A white candle in a brass dish; the more has burnt, the more of it has run down. */
    static Held candle(Sculpt q, float burnt) {
        q.joint(0, 0, 0);
        float top = 0.7f + tall(burnt);
        q.put(disc(0, 0, 3.4f, 0, 0.7f), Look.BRASS);
        q.put(field(-3.7f, 0.6f, -3.7f, 3.7f, 1.5f, 3.7f, (x, y, z) -> Math.abs(Math.hypot(x, z) - 3.2) < 0.45), Look.BRASS);
        path(q, new float[][]{{3.2f, 1, 0}, {4.6f, 1, 0}, {5.4f, 1.9f, 0}, {4.8f, 2.9f, 0}, {3.6f, 2.4f, 0}}, 0.5f, 0.45f, Look.BRASS);
        q.put(disc(0, 0, 1.75f, 0.7f, top), WAX);
        int runs = 5 + Math.round(burnt * 4);
        for (int i = 0; i < runs; i++) {
            float a = i * 2.4f + 0.4f;
            float c = (float) Math.cos(a);
            float n = (float) Math.sin(a);
            float down = Math.max(0.9f, top - 0.4f - tall(0) * (0.25f + 0.55f * hash(i, 4, 1)) * (0.6f + burnt));
            q.put(rod(c * 1.7f, Math.max(0.9f, top - 0.8f - i % 3 * 0.5f), n * 1.7f, c * 1.95f, down, n * 1.95f, 0.5f, 0.66f), WAX2);
        }
        if (burnt > 0) {
            // It lies in the dish, and higher round the foot; where the flame is, it has melted hollow.
            float wide = 1.8f + 1.5f * Math.min(1, burnt * 1.4f);
            q.put(field(-3, 0.6f, -3, 3, 3.4f, 3, (x, y, z) -> Math.hypot(x, z) < 2.9
                    && Math.hypot(x, z) + noise(x * 0.8f, 1, z * 0.8f) * 0.9f < wide + 0.5f - Math.max(0, y - 1) * 1.1f / (0.5f + burnt) && y < 1 + 1.4f * burnt), WAX2);
            q.cut(egg(HALF, top + 0.4f, HALF, 1.5f, 1.1f, 1.5f));
            q.cut(box(-2.7f, top, -2.7f, 2.7f, 14, 2.7f));
        }
        q.put(box(0, top - 1, 0, 2 * HALF, top + 1.7f, 2 * HALF), DARK);
        return new Held(Grip.PALM, false);
    }

    /** A bottle with nothing in it but what light catches on the glass; or with so much wind wound up in it, from 0 to 5. */
    static Held bottle(Sculpt q, int full) {
        q.joint(0, 0, 0);
        Form belly = egg(0, 4.9f, 0, 4, 4.9f, 4);
        for (int s = 0; s < 2 && full > 0; s++) {
            // One strand goes up along the glass, turn over turn, as high as it is full; another the other way round within it.
            float[][] wind = new float[4 + full * 6][];
            for (int i = 0; i < wind.length; i++) {
                float a = i * (s == 0 ? 0.62f : -0.8f) + s;
                float y = 1.3f + i * 0.215f;
                float r = (s == 0 ? 3 : 1.3f) * (float) Math.sqrt(Math.max(0.08f, 1 - (y - 4.8f) * (y - 4.8f) / 21));
                wind[i] = new float[]{(float) Math.cos(a) * r, y, (float) Math.sin(a) * r};
            }
            path(q, wind, 0.5f, 0.45f, s == 0 ? glow(FOAM, 0.35f) : glow(0x9fc9d4, 0.25f));
        }
        // Only its outline: it is seen through.
        q.fill(belly.shell(0.5f).where((x, y, z) -> y > 0 && y < 9.2f && (y < 1 || Math.abs(y - 8.4f) < 0.5f || rib(x) || rib(z))), GLASS);
        q.put(disc(0, 0, 2, 0, 0.7f), GLASS);
        q.put(field(-2, 8.8f, -2, 2, 12, 2, (x, y, z) -> Math.hypot(x, z) < 1.6), GLASS);
        q.put(field(-2.6f, 9.6f, -2.6f, 2.6f, 10.6f, 2.6f, (x, y, z) -> Math.hypot(x, z) < 2.1), Look.LEATHER2);
        path(q, new float[][]{{1.9f, 10, 0}, {3.1f, 9, 0.4f}, {4, 7, 0.8f}, {4.2f, 5.4f, 0.6f}}, 0.45f, 0.45f, Look.LEATHER2);
        q.put(disc(0, 0, 1.35f, 12, 14), CORK);
        return new Held(Grip.PALM, false);
    }

    /** Whether a place is on the one row of cubes that a rib of glass is. */
    static boolean rib(float x) {
        return x > 0 && x < 2 * HALF;
    }

    /** A shell wound up on itself, a rose-coloured mouth at the end. */
    static Held shell(Sculpt q) {
        q.joint(0, 0, 0);
        float k = 0.46f;
        float[] was = null;
        for (int i = 45; i >= 0; i--) { // from the inside out, so that the wider turns lie over the narrower
            float a = i * 0.34f;
            float r = turn(i) * k;
            float[] at = {(float) Math.cos(a) * r - k, 11 * k + (float) Math.sin(a) * r, -i * 0.05f * k, 6.2f * (float) Math.pow(1 - i / 48f, 1.05f) * k};
            if (was != null) {
                q.put(rod(was[0], was[1], was[2], at[0], at[1], at[2], was[3], at[3]), (x, y, z) -> wound((x + k) / k, y / k - 11));
            }
            was = at;
        }
        q.put(egg(9 * k, 13.8f * k, 1.6f * k, 4.4f * k, 5.6f * k, 5 * k), ROSE);
        q.paint(egg(9.6f * k, 13.8f * k, 6 * k, 3 * k, 4 * k, 3 * k), DARK);
        q.cut(egg(9.8f * k, 13.8f * k, 7 * k, 2.4f * k, 3.4f * k, 2.2f * k));
        return new Held(Grip.PALM, false);
    }

    /** How far from its middle the shell's tube is, so many steps of 0.34 radians in from the mouth. */
    private static float turn(float i) {
        return 9.54f * (float) Math.pow(Math.max(0, 1 - i / 47), 1.1);
    }

    /** The colour of the shell at a place about its middle: darker in the seam between its turns, with a pale stripe across now and then. */
    private static int wound(float x, float y) {
        double a = Math.atan2(y, x);
        double r = Math.hypot(x, y);
        double least = 9;
        float at = 0;
        for (int n = 0; n < 4; n++) {
            float i = (float) ((a + (n + (a < 0 ? 1 : 0)) * 2 * Math.PI) / 0.34);
            double off = Math.abs(r - turn(i)) / Math.max(0.8, turn(i) - turn(i + 18.48f)) * 2;
            if (off < least) {
                least = off;
                at = i;
            }
        }
        boolean outmost = at < 18.48f && r > turn(at);
        return least > 0.72 && !outmost ? 0x96694a : Math.floorMod((int) Math.floor(at * 0.7f), 4) == 0 ? Look.CREAM : SHELL;
    }

    // ------------------------------------------------------------------ the stair and the compass

    /** Folded: its steps lie on one another between brass hinges, a strap round them. */
    static Held stair(Sculpt q) {
        q.joint(0, 0, 0);
        for (int i = 0; i < 7; i++) {
            float y = i * 4 * HALF;
            float in = 0.35f * (i % 2);
            q.put(box(-6.4f + in, y, -3.6f, 6.4f - in, y + 2 * HALF, 3.6f), i % 2 == 0 ? Look.PLANK : PLANK3);
            q.put(box(-5.2f, y + 2 * HALF, -2.6f, 5.2f, y + 4 * HALF, 2.6f), 0x5c412a);
        }
        q.cut(box(-8, 13.1f, -5, 8, 14, 5));
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 3; i++) {
                float y = 0.7f + i * 4;
                // Crossed bars, as they are when it is shut.
                q.put(rod(s * 6.7f, y, -2.4f, s * 6.7f, Math.min(8.8f, y + 4), 2.4f, 0.48f), Look.BRASS);
                q.put(rod(s * 6.9f, y, 2.4f, s * 6.9f, Math.min(8.8f, y + 4), -2.4f, 0.48f), Look.BRASS);
                q.put(ball(s * 7, Math.min(8, y + 2), 0, 0.8f), Look.GOLD2);
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            q.put(field(s * 3 - 0.67f, -0.1f, -4.3f, s * 3 + 0.67f, 10, 4.3f, (x, y, z) -> Math.abs(z) > 3.5f || y > 8.8f), Look.LEATHER2);
        }
        path(q, new float[][]{{-3, 9.4f, 0}, {-2, 11.2f, 0}, {2, 11.2f, 0}, {3, 9.4f, 0}}, 0.8f, 0.8f, Look.LEATHER);
        return new Held(Grip.PALM, false);
    }

    /** One step, of two boards on brass arms that go on to the next at either end. */
    static void step(Sculpt q) {
        q.joint(0, 0, 0);
        float wide = 18.8f;
        q.put(field(-wide, -1.7f, -6.4f, wide, 0, 6.4f, (x, y, z) -> !(Math.abs(z) < HALF && y > -1)), (x, y, z) -> noise(x * 0.13f, z > 0 ? 3 : 1, z * 0.9f) > 0.56f
                ? PLANK3 : z > 0 ? Look.PLANK : PLANK2);
        for (int s = -1; s <= 1; s += 2) {
            q.put(box(s > 0 ? 11 : -12.6f, -2.8f, -5.8f, s > 0 ? 12.6f : -11, -1.6f, 5.8f), 0x5c412a);
            q.put(rod(s * (wide + 0.6f), -0.9f, -5.6f, s * (wide + 0.6f), -0.9f, 5.6f, 0.95f), Look.BRASS);
            for (int e = -1; e <= 1; e += 2) {
                q.put(ball(s * (wide + 0.8f), -0.9f, e * 5.8f, 1.5f), Look.GOLD2);
            }
        }
    }

    /** A brass case with a card in it. Its needle is a {@link Relics.Part#NEEDLE part}. */
    static Held compass(Sculpt q) {
        q.joint(0, 0, 0);
        q.put(disc(0, 0, 4.8f, 0, 2), (x, y, z) -> {
            double r = Math.hypot(x, z);
            if (y < 1.4f || r > 4) {
                return y < 0.6f ? Look.GOLD2 : Look.BRASS;
            }
            boolean cross = Math.min(Math.abs(x), Math.abs(z)) < 0.5f;
            return r > 2.3 && cross ? Look.RED : r > 3.2 && Math.abs(Math.abs(x) - Math.abs(z)) < 0.5f ? Look.LEATHER2 : Look.CREAM;
        });
        q.put(field(-4.9f, 2, -4.9f, 4.9f, 2.65f, 4.9f, (x, y, z) -> Math.abs(Math.hypot(x, z) - 4.4) < 0.42), Look.GOLD);
        q.put(rod(0, 1, -5, 0, 1, -6, 0.9f), Look.BRASS);
        return new Held(Grip.PALM, false);
    }

    /** What {@link #compass} has its needle on: how high over its foot. */
    static final float PIN = 2.7f;

    /** A needle with a small house at its end. */
    static void needle(Sculpt q) {
        q.joint(HALF, 0, 0);
        q.put(rod(HALF, 0, -3, HALF, 0, 1.4f, 0.4f, 0.55f), Look.IRON);
        q.put(ball(HALF, 0, 0, 0.75f), Look.BRASS);
        q.put(box(-2 * HALF, -HALF, 1, 4 * HALF, 5 * HALF, 3), Look.RED);
        q.put(field(-1.1f, 1.7f, 0.9f, 1.8f, 3.4f, 3.1f, (x, y, z) -> y > 1.7f && y < 3.4f - Math.abs(x - HALF)), SLATE);
        q.put(box(0, 0, 0.6f, 2 * HALF, 2 * HALF, 1.5f), glow(0xffd27a, 0.8f));
    }

    // ------------------------------------------------------------------ trinkets

    static Held spoon(Sculpt q) {
        q.joint(0, 1, -3);
        q.put(egg(0, 1.6f, 4.2f, 2.1f, 1.5f, 2.6f).shell(0.42f).where((x, y, z) -> y < 1.7f), (x, y, z) -> y > 1.2f ? SILVER : PLATE);
        q.put(egg(0, 1.5f, 4.2f, 1.6f, 0.75f, 2.1f).where((x, y, z) -> y < 1.35f), WARM);
        q.put(rod(0, 1.5f, 2, 0, 1.9f, -4.6f, 0.5f, 0.55f), (x, y, z) -> noise(x, y, z * 0.7f) > 0.6f ? SILVER : PLATE);
        q.put(egg(0, 1.9f, -5.4f, 1, 0.5f, 1.4f), SILVER);
        return new Held(Grip.PALM, false);
    }

    static Held marble(Sculpt q) {
        q.joint(0, 0, 0);
        float r = 2.7f;
        q.put(ball(0, r, 0, r), (x, y, z) -> {
            double turn = Math.sin(Math.atan2(z, x) + (y - r) * 0.75);
            return turn > 0.72 ? Look.RED : turn > 0.3 ? Look.CREAM : turn < -0.86 ? 0xf0cf5a : Look.BLUE;
        });
        q.put(ball(-0.9f, r * 1.62f, 1.4f, 0.6f), FOAM);
        return new Held(Grip.PALM, false);
    }

    /** A match with drops on it. What it burns with is a flame like any other, about 9.6 up. */
    static Held match(Sculpt q) {
        q.joint(0, 2.6f, 0);
        q.put(box(-0.7f, 0, -0.7f, 0.7f, 8.4f, 0.7f), (x, y, z) -> noise(x, y * 0.4f, z) > 0.55f ? Look.PLANK : PLANK3);
        q.put(egg(0, 8.9f, 0, 1.25f, 1.7f, 1.25f), (x, y, z) -> y > 9.6f ? Look.RED : 0x7e2430);
        q.put(ball(0.9f, 5.6f, 0.4f, 0.55f), 0x58b7d8);
        q.put(ball(-0.7f, 3.6f, 0.8f, 0.5f), 0x58b7d8);
        q.put(ball(0.3f, 7, -0.9f, 0.5f), FOAM);
        return new Held(Grip.HAFT, true);
    }

    /** A coin with a face that is glad to be back. */
    static Held coin(Sculpt q) {
        q.joint(0, 0, 0);
        q.put(disc(0, 0, 3.9f, 0, 1.3f), (x, y, z) -> {
            boolean eye = Math.abs(Math.abs(x) - 3 * HALF) < HALF && z > 0.5f && z < 1.9f;
            boolean smile = Math.abs(x) < 2.2f && Math.abs(z + 1.75f - x * x * 0.26f) < 0.4f;
            return eye || smile ? 0x7a5a1c : Math.hypot(x, z) > 3.2 ? Look.GOLD2 : Look.GOLD;
        });
        return new Held(Grip.PALM, false);
    }

    static Held sock(Sculpt q) {
        q.joint(0, 0, 0);
        q.put(rod(0, 9.4f, 0, 0, 2.6f, 0, 1.75f), (x, y, z) -> y > 8.7f ? Look.RED : Math.floorMod((int) Math.floor(y / 1.35f), 2) == 0 ? 0xcfc3aa : Look.WOOL);
        q.put(rod(0, 1.75f, 0.2f, 0, 1.55f, 3.6f, 1.75f, 1.5f), (x, y, z) -> z > 3.6f ? Look.RED : Look.WOOL);
        q.put(ball(0, 1.4f, -0.8f, 1.35f), Look.RED);
        q.cut(egg(0, 11.4f, 0, 1.2f, 1.3f, 1.2f));
        q.put(box(0.4f, 5, 1.3f, 1.4f, 6.4f, 2.1f), Look.BLUE);
        return new Held(Grip.PALM, false);
    }

    static Held whistle(Sculpt q) {
        q.joint(0, 0, 0);
        q.put(field(-2.8f, 0, -1.4f, 2.8f, 5.6f, 1.4f, (x, y, z) -> Math.hypot(x, y - 2.7f) < 2.7), (x, y, z) -> noise(x * 0.9f, y * 0.9f, z * 0.9f) > 0.6f
                ? RelicsArms.BONE2 : Look.BONE);
        q.put(box(0, 3.4f, -1.4f, 6.4f, 5.4f, 1.4f), Look.BONE);
        q.put(box(1, 4.6f, -0.8f, 2.4f, 5.7f, 0.8f), DARK);
        q.put(box(6, 4, -0.7f, 6.8f, 4.7f, 0.7f), DARK);
        q.put(field(-1, 1.8f, 1, 1, 3.6f, 1.5f, (x, y, z) -> Math.hypot(x, y - 2.7f) < 0.8), DARK);
        float[][] string = new float[11][];
        for (int i = 0; i < string.length; i++) {
            float t = i / 10f;
            string[i] = new float[]{-2.6f - (float) Math.sin(t * 2.9f) * 3.4f, Math.max(0.5f, 3.2f - t * 5), t * 4.4f - 0.2f};
        }
        path(q, string, 0.45f, 0.45f, Look.RED);
        return new Held(Grip.PALM, false);
    }

    /** Four claws forged onto a shank, a ring at its other end, and a coil of rope on that; or only the one, or the other. It hangs by its ring. */
    static Held grapnel(Sculpt q, boolean iron, boolean rope) {
        q.joint(0, 16, 0);
        if (iron) {
            Sculpt.Paint metal = (x, y, z) -> noise(x * 0.55f, y * 0.45f, z * 0.55f) > 0.62f ? 0x7a4a30 : Look.IRON;
            q.put(rod(0, 1.6f, 0, 0, 13.6f, 0, 0.95f, 0.8f), metal);
            q.put(ball(0, 1.8f, 0, 1.5f), metal);
            float[][] claw = {{0, 1.6f}, {2.5f, 0.5f}, {4.7f, 1.6f}, {5.9f, 4.2f}, {5.7f, 7}};
            for (int i = 0; i < 4; i++) {
                float c = (float) Math.cos(i * Math.PI / 2 + 0.6);
                float s = (float) Math.sin(i * Math.PI / 2 + 0.6);
                for (int k = 0; k + 1 < claw.length; k++) {
                    q.put(rod(c * claw[k][0], claw[k][1], s * claw[k][0], c * claw[k + 1][0], claw[k + 1][1], s * claw[k + 1][0], 0.95f - k * 0.12f, 0.88f - k * 0.16f), k == 3 ? (x, y, z) -> 0x9aa0a6 : metal);
                }
            }
            q.put(new Sculpt.Form((x, y, z) -> (float) Math.hypot(Math.hypot(x, y - 15) - 1.7f, z) - 0.6f, -3, 12, -1, 3, 18, 1), metal);
        }
        if (rope) {
            Sculpt.Paint laid = (x, y, z) -> Math.floorMod((int) Math.floor((Math.atan2(y - 9, z) + 4) * 4 + x), 2) == 0 ? Look.ROPE : 0x8f7647;
            for (int turn = 0; turn < 3; turn++) {
                float off = (iron ? 1.9f : 0) + (turn - 1) * 1.15f;
                float wide = (iron ? 5.2f : 3.7f) - 0.5f * (turn % 2);
                float low = (iron ? 9.4f : 11) - 0.5f * turn;
                q.put(new Sculpt.Form((x, y, z) -> (float) Math.hypot(Math.hypot(z, (y - low) * 0.78f) - wide, x - off - 0.05f * z) - 0.75f, -4, -2, -8, 6, 20, 8), laid);
            }
            q.put(rod(iron ? 1.9f : 0, 14.4f, 0, iron ? 1.9f : 0, 16.8f, 0, 2), 0x8f7647); // the turns that keep it together
            q.put(rod(1.2f, iron ? 5 : 9, iron ? 5 : 3.4f, 1.6f, -0.6f, 5.8f, 0.6f), Look.ROPE);
        }
        return new Held(Grip.HANG, false);
    }
}
