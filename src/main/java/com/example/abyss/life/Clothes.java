package com.example.abyss.life;

import com.example.abyss.item.Kind;
import com.example.abyss.life.Sculpt.Form;
import com.example.abyss.life.Sculpt.Paint;
import com.example.abyss.life.Sculpt.Where;

import static com.example.abyss.life.Look.CALF_L;
import static com.example.abyss.life.Look.CALF_R;
import static com.example.abyss.life.Look.ELBOW_L;
import static com.example.abyss.life.Look.ELBOW_R;
import static com.example.abyss.life.Look.FOOT_L;
import static com.example.abyss.life.Look.FOOT_R;
import static com.example.abyss.life.Look.HIPS;
import static com.example.abyss.life.Look.HIP_L;
import static com.example.abyss.life.Look.HIP_R;
import static com.example.abyss.life.Look.KNEE_L;
import static com.example.abyss.life.Look.KNEE_R;
import static com.example.abyss.life.Look.NECK;
import static com.example.abyss.life.Look.PACK;
import static com.example.abyss.life.Look.SHOULDER_L;
import static com.example.abyss.life.Look.SHOULDER_R;
import static com.example.abyss.life.Look.SKIRT;
import static com.example.abyss.life.Look.WAIST;
import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/**
 * What a delver wears over the helmet and over what has grown out of them ({@code docs/game/character_design.md}): a layer of its
 * own, put over a {@link Delver} last. What would stick through it is left out, though it is still there and works; what glows underneath
 * shows at the seams. A coat has sleeves that move with the arms, and hangs down from the hips with the skirt.
 */
final class Clothes {

    static final int COAT = 0x3d4a55, COATDARK = 0x2b343d, GILT = 0xb79b5c, ROBE = 0x5a4666, ROBEDARK = 0x4a3a57, ROBELIGHT = 0x6d587b, SILVER = 0xc4ccd2, CAPE = 0x8f3b2e, CAPEDARK = 0x742e25,
            CRESTDARK = 0xb23a2c, CRESTLIGHT = 0xd8694a, HOOD = 0xa87e47, HAT = 0x5c3b25, BAND = 0x5e523a, FEATHER = 0xe9e6da;
    static final int[] FUR = {0x6d4a35, 0x533728, 0x84614a, 0x3f2b22};
    private static final int[] PLATE = {0x7b8288, 0x656b71};
    private static final int[] UNDER = {HIPS, WAIST, NECK, SHOULDER_L, ELBOW_L, SHOULDER_R, ELBOW_R, HIP_L, KNEE_L, HIP_R, KNEE_R, SKIRT, PACK, CALF_L, CALF_R, FOOT_L, FOOT_R};

    private Clothes() {
    }

    /** The colour somebody in this is in when they sit, and how far down it reaches. */
    static int cloth(Kind body, int coat) {
        return body == Kind.GREATCOAT ? COAT : body == Kind.ROBE ? ROBE : coat;
    }

    static float hem(Kind body) {
        return body == Kind.GREATCOAT ? 6 : body == Kind.ROBE ? 1.5f : 11.5f;
    }

    /** How much further out than on somebody's own coat something at their side hangs, by side: to the right (-1) or left (1); and at their back. */
    static float out(Kind body, int side) {
        return body == null || body == Kind.CAPE && side > 0 ? 0 : 4.2f;
    }

    static float behind(Kind body) {
        return body == null ? 0 : body == Kind.GREATCOAT ? 2 : 3.4f;
    }

    /** How wide something is at a height. */
    private interface Wide {
        float at(float y);
    }

    /** Something that hangs from the shoulders, an ellipse at every height. */
    private static Form bell(float y0, float y1, Wide rx, Wide rz, float cz) {
        return new Form((x, y, z) -> {
            if (y < y0 || y > y1) {
                return 9;
            }
            float a = rx.at(y);
            float b = rz.at(y);
            return ((float) Math.hypot(x / a, (z - cz) / b) - 1) * Math.min(a, b);
        }, -20, y0, -18, 20, y1, 16);
    }

    /** Drawn in at the shoulders, over the last {@code over} of its height from {@code from} up. */
    private static float in(float y, float from, float over) {
        float t = (y - from) / over;
        return y <= from ? 1 : (float) Math.sqrt(Math.max(0.04f, 1 - t * t));
    }

    private static final Form COATED = bell(5, 46.5f, y -> (9.6f + (46.5f - y) / 41 * 4.2f) * in(y, 41, 6.2f), y -> (5.9f + (46.5f - y) / 41 * 4.6f) * in(y, 42, 6), -0.4f);
    private static final Form ROBED = bell(0.4f, 46.5f, y -> (8.4f + tier(y) * 1.5f + down(y) * 2.3f) * in(y, 42, 5.4f), y -> (8.6f + tier(y) * 1.1f + down(y) * 1.9f) * in(y, 43, 5), -2.8f);
    private static final Form CAPED = bell(7, 46.6f, y -> (10.4f + (46.6f - y) / 40 * 5) * in(y, 42, 5.6f), y -> (7 + (46.6f - y) / 40 * 5) * in(y, 42, 5.6f), -1.2f);
    private static final Form MANTLED = new Form((x, y, z) -> {
        int i = strip(x, z);
        float h = hash(i, 2, 7);
        if (y < 13 + h * 11 || y > 49) {
            return 9;
        }
        float t = (47 - y) / 34;
        float r = 1 + (hash(i, (int) Math.floor(y / 2.6f + h * 3), 4) - 0.5f) * 0.13f;
        float a = (9.8f + t * 3.4f) * r * in(y, 43, 6.4f);
        float b = (9.6f + t * 2.4f) * r * in(y, 43, 6.2f);
        return ((float) Math.hypot(x / a, (z + 2.6f) / b) - 1) * Math.min(a, b);
    }, -20, 10, -18, 20, 49, 16);

    /** Which of the robe's four tiers, from the top; and how far down it, from 0 to 1. */
    private static float tier(float y) {
        return Math.min(3, (float) Math.floor((46.5f - y) / 11.5f));
    }

    private static float down(float y) {
        return (46.5f - y) / 11.5f - tier(y);
    }

    private static int strip(float x, float z) {
        return (int) Math.floor((Math.atan2(x, z) + Math.PI) * 4.6);
    }

    /** Which half of a fold a point of cloth is in, so many round. */
    private static float fold(float x, float z, float many) {
        double t = Math.atan2(x, z) * many;
        return (float) Math.abs(t - Math.floor(t) - 0.5);
    }

    /**
     * Dresses somebody who is otherwise done.
     *
     * @param pack puts their pack on, over a coat
     */
    static void over(Sculpt q, Outfit o, Runnable pack) {
        if (o.body != null) {
            body(q, o.body, leak(o), pack);
        }
        if (o.head != null) {
            head(q, o.head);
        }
    }

    /** The sleeves alone, for somebody's own arms before their eyes: tighter there, or they would hide what the hands hold. */
    static void arms(Sculpt q, Outfit o) {
        if (o.body == Kind.GREATCOAT || o.body == Kind.ROBE) {
            sleeves(q, o.body, 0.78f);
        }
    }

    /** The colour of its sleeves. */
    static int sleeve(Kind k) {
        return k == Kind.GREATCOAT ? COAT : ROBELIGHT;
    }

    /** The colour of what glows under there, or -1. */
    private static int leak(Outfit o) {
        return o.grown(Kind.EMBER_HEART) > 0.2f ? glow(0xff7a22, 0.8f) : o.grown(Kind.BRINE_GILLS) > 0.2f ? glow(0x46e6cf, 0.6f) : o.grown(Kind.HOLLOW_CHEST) > 0.2f ? glow(0xe6e0ff, 0.8f) : -1;
    }

    // ------------------------------------------------------------------ over the body

    private static void body(Sculpt q, Kind k, int leak, Runnable pack) {
        Form shape = k == Kind.GREATCOAT ? COATED : k == Kind.ROBE ? ROBED : k == Kind.MANTLE ? MANTLED : CAPED;
        Where hides = switch (k) {
            case GREATCOAT -> (x, y, z) -> y > 4 && (y < 46 || Math.hypot(x, z) > 6.4);
            case ROBE -> (x, y, z) -> y < 46 || Math.hypot(x, z) > 6.4;
            case MANTLE -> (x, y, z) -> y > 14 && (y < 46 || Math.hypot(x, z) > 6.4) && !(z > 3 && Math.abs(x) < 4);
            default -> (x, y, z) -> x < -1 && y > 7 && (y < 46 || Math.hypot(x, z) > 6.4);
        };
        for (int j : UNDER) {
            q.on(j).cut(field(-20, 0, -20, 20, 64, 14, (x, y, z) -> hides.at(x, y, z) && (y > 46.4f || shape.solid().at(x, y, z) > -0.6f)));
        }
        if (k == Kind.ROBE) {
            for (int j : new int[]{HIP_L, HIP_R, KNEE_L, KNEE_R, CALF_L, CALF_R}) {
                q.on(j).cut(box(-9, 3.4f, -14, 9, 30, 14)); // no knee comes through at a walk
            }
        }
        // Light leaks where the cloth folds.
        Where slit = Delver.lines(0.34f, 0.045f, 0.34f, 0.5f);
        Paint seam = (x, y, z) -> leak != -1 && y > 12 && y < 44 && noise(x * 0.16f + 9, y * 0.12f, z * 0.16f) > 0.6f && slit.at(x, y, z) ? leak : -1;
        switch (k) {
            case GREATCOAT -> greatcoat(q, seam, pack);
            case ROBE -> robe(q, seam);
            case MANTLE -> mantle(q, seam);
            default -> cape(q, seam);
        }
    }

    /** Puts a shell on, what is above the hips on the back and the rest on the skirt. */
    private static void hang(Sculpt q, Form shape, float thick, Where but, Paint seam, Paint paint) {
        Paint both = (x, y, z) -> {
            int c = seam.at(x, y, z);
            return c == -1 ? paint.at(x, y, z) : c;
        };
        Form shell = shape.shell(thick).where((x, y, z) -> !but.at(x, y, z));
        q.on(WAIST).put(shell.where((x, y, z) -> y >= 28.6f), both);
        q.on(SKIRT).put(shell.where((x, y, z) -> y <= 30), both);
    }

    private static float front(float y) {
        return -0.4f + (5.9f + (46.5f - y) / 41 * 4.6f) * in(y, 42, 6) + 0.4f;
    }

    /** A coat's or a robe's sleeves, wide enough for whatever is in them. */
    private static void sleeves(Sculpt q, Kind k, float wide) {
        if (k == Kind.GREATCOAT) {
            sleeves(q, COAT, COATDARK, 3 * wide, 2.7f * wide, 2.5f * wide, 27);
        } else {
            sleeves(q, ROBELIGHT, GILT, 3 * wide, 2.7f * wide, 2.9f * wide, 28.8f);
        }
    }

    private static void sleeves(Sculpt q, int cloth, int cuff, float upper, float lower, float end, float to) {
        for (int s = -1; s <= 1; s += 2) {
            q.on(s > 0 ? SHOULDER_L : SHOULDER_R).put(rod(s * 6.8f, 43, 0, s * 8.6f, 34, 0.4f, upper, lower), cloth);
            q.on(s > 0 ? ELBOW_L : ELBOW_R).cut(field(s > 0 ? 4 : -20, 26, -8, s > 0 ? 20 : -4, 38, 10, (x, y, z) -> true));
            float at = (34 - to) / 7;
            q.put(rod(s * 8.6f, 34, 0.4f, s * (8.6f + 0.5f * at), to, 0.4f + at, lower, end), cloth);
            q.put(rod(s * (8.55f + 0.5f * at), to + 0.6f, 0.3f + at, s * (8.65f + 0.5f * at), to - 0.8f, 0.5f + at, end + 0.35f), cuff);
        }
    }

    private static void greatcoat(Sculpt q, Paint seam, Runnable pack) {
        sleeves(q, Kind.GREATCOAT, 1);
        Where gap = (x, y, z) -> z > 0 && Math.abs(x) < 0.9f + Math.max(0, 34 - y) * 0.13f;
        hang(q, COATED, 0.8f, gap, seam, (x, y, z) -> y < 6.8f ? GILT : z > 0 && Math.abs(x) < 2.6f + Math.max(0, 34 - y) * 0.13f || fold(x, z, 3.2f) < 0.06f ? COATDARK : COAT);
        q.on(WAIST);
        for (int s = -1; s <= 1; s += 2) {
            q.put(egg(s * 10, 42.4f, -0.2f, 5.6f, 4.9f, 6.2f), (x, y, z) -> Math.abs(((y - 42) * 0.52f + 20) % 2 - 1) < 0.24f ? COATDARK : COAT);
            q.put(egg(s * 10, 42.4f, -0.2f, 5.7f, 5, 6.3f).shell(0.5f).where((x, y, z) -> y < 39.6f), GILT);
        }
        // A collar up to the ear lamps, open in front.
        q.put(bell(43, 52.6f, y -> 6 + (y - 43) * 0.22f, y -> 6.2f + (y - 43) * 0.2f, -0.4f).shell(0.65f).where((x, y, z) -> y > 43 && y < 52.6f - (z > 0 ? 2.4f : 0) && !(z > 1 && Math.abs(x) < 3.6f)), (x, y, z) -> y > 51.6f ? GILT : COATDARK);
        for (int i = 0; i < 4; i++) {
            float y = 42 - i * 2.8f;
            q.put(rod(-1.8f, y, front(y), 1.8f, y, front(y), 0.7f), GILT);
        }
        pack.run();
    }

    private static void robe(Sculpt q, Paint seam) {
        sleeves(q, Kind.ROBE, 1);
        hang(q, ROBED, 0.85f, (x, y, z) -> false, seam, (x, y, z) -> down(y) > 0.86f ? GILT : (int) tier(y) % 2 == 1 ? ROBEDARK : ROBE);
        q.on(WAIST).put(rod(0, 45.4f, 3.8f, 0, 41, 6.6f, 1.1f), GILT);
        q.put(ball(0, 39.6f, 7.2f, 1.7f), SILVER);
    }

    private static void mantle(Sculpt q, Paint seam) {
        hang(q, MANTLED, 1, (x, y, z) -> z > 0 && Math.abs(x) < 1.6f + Math.max(0, 42 - y) * 0.16f, seam, (x, y, z) -> FUR[(int) (hash(strip(x, z), 5, 1) * 4)]);
        q.on(WAIST);
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 7; i++) {
                q.put(rod(s * (5 + i * 1.2f), 47.4f - i * 0.5f, -4 + i * 1.1f, s * (8 + i * 1.5f), 42 - i * 0.7f, -5.4f + i * 1.6f, 1.9f, 0.8f), FUR[new int[]{1, 3, 0}[i % 3]]);
            }
        }
        q.put(rod(-3.6f, 43.6f, 6.4f, 3.6f, 43.6f, 6.4f, 0.8f), Look.BONE);
        for (int s = -1; s <= 1; s += 2) {
            q.put(ball(s * 3.8f, 43.6f, 6.2f, 1.4f), Look.BONE);
        }
    }

    /** How far over to the open side the half cape reaches. */
    private static float edge(float y, float z) {
        return z > 0 ? -2.2f - Math.max(0, 40 - y) * 0.06f : 3.4f + Math.max(0, 44 - y) * 0.12f;
    }

    private static void cape(Sculpt q, Paint seam) {
        hang(q, CAPED, 0.75f, (x, y, z) -> x >= edge(y, z), seam, (x, y, z) -> y < 9 || Math.abs(x - edge(y, z)) < 1.1f ? GILT : fold(x, z, 3.4f) < 0.1f ? CAPEDARK : CAPE);
        q.on(WAIST);
        for (int i = 0; i < 4; i++) {
            q.put(egg(-9.6f - i * 0.9f, 45.4f - i * 2.5f, -0.2f, 5 - i * 0.3f, 2.6f, 5.4f - i * 0.3f).where((x, y, z) -> x < -4.4f), PLATE[1 - i % 2]);
        }
    }

    // ------------------------------------------------------------------ over the helmet

    private static final Form HEAD = egg(0, 52.3f, 0.1f, 5.7f, 6.5f, 5.9f);

    private static void head(Sculpt q, Kind k) {
        q.on(NECK);
        switch (k) {
            case HOOD -> {
                Where face = drawn(q, HOOD, 3.7f);
                q.fill(rod(0, 49.5f, -1.8f, 0, 45.6f, -2.6f, 5.3f, 6).where((x, y, z) -> !face.at(x, y, z)), HOOD);
                q.put(rod(0, 57.4f, -1.4f, 0, 60.4f, -4.6f, 2, 0.5f), HOOD);
            }
            case COWL -> {
                Where face = drawn(q, ROBE, 3.4f);
                q.fill(rod(0, 49.5f, -1.8f, 0, 45.4f, -2.6f, 5.4f, 6.6f).where((x, y, z) -> !face.at(x, y, z)), ROBE);
                float[][] up = {{0, 56, -1}, {0, 62, -2.6f}, {0, 67, -5.4f}, {0, 69.4f, -9.4f}};
                for (int i = 0; i < 3; i++) {
                    q.put(rod(up[i][0], up[i][1], up[i][2], up[i + 1][0], up[i + 1][1], up[i + 1][2], 4.6f - i * 1.4f, 3.2f - i * 1.2f), i % 2 == 0 ? ROBE : ROBEDARK);
                }
                for (int i = 0; i < 4; i++) {
                    q.put(rod(-1.4f, 58.6f + i * 2.3f, 2.6f - i * 0.9f, 1.4f, 58.6f + i * 2.3f, 2.6f - i * 0.9f, 0.45f), GILT);
                }
            }
            case WIDE_HAT -> hat(q, 0, 0);
            case CAP_LAMP -> cap(q, 0);
            default -> {
                for (int i = 0; i < 11; i++) {
                    float a = -0.55f + i * 0.3f;
                    float y = 52.3f + (float) Math.cos(a) * 5.9f;
                    float z = -(float) Math.sin(a) * 5.4f + 0.1f;
                    float l = 4.6f + (float) Math.sin(i / 10f * Math.PI) * 4.2f;
                    q.put(rod(0, y, z, 0, y + (float) Math.cos(a) * l, z - (float) Math.sin(a) * l - 1.4f, 1.05f, 0.55f), i % 2 == 0 ? CRESTLIGHT : CRESTDARK);
                }
            }
        }
    }

    /** Cloth drawn round the helmet, with nothing sticking through; returns where the face looks out. */
    private static Where drawn(Sculpt q, int colour, float wide) {
        q.cut(field(-12, 50, -12, 12, 66, 4, (x, y, z) -> Math.abs(x) > 5 || y > 57.6f || z < -5.4f));
        Where face = (x, y, z) -> z > 1.4f && x / wide * (x / wide) + (y - 51.2f) / 4.4f * ((y - 51.2f) / 4.4f) < 1;
        q.put(HEAD.shell(0.65f).where((x, y, z) -> !face.at(x, y, z)), colour);
        return face;
    }

    /** The wide hat, moved so far from where it is worn. */
    static void hat(Sculpt q, float dy, float dz) {
        q.put(field(-12.5f, 53 + dy, -12.5f + dz, 12.5f, 59 + dy, 12.5f + dz, (x, y, z) -> {
            double r = Math.hypot(x, z - dz);
            return r < 12.2 + noise(x * 0.3f, 1, z * 0.3f) && Math.abs(y - dy - (56.8 - r / 12 * (r / 12) * 2.6 + Math.sin(Math.atan2(z - dz, x) * 2) * r * 0.06)) < 0.75;
        }), HAT);
        q.put(rod(0, 56 + dy, dz, 0, 60.6f + dy, dz - 0.6f, 5, 3.4f).where((x, y, z) -> y > 56 + dy), (x, y, z) -> y < 58.2f + dy ? BAND : HAT);
        q.put(rod(3.4f, 58 + dy, 3 + dz, 8, 63 + dy, -3 + dz, 0.5f, 0.35f), FEATHER);
    }

    // ------------------------------------------------------------------ taken off

    /** Leather over the crown of the helmet, and a candle in a clip before it, with its own drips down the front. */
    private static void cap(Sculpt q, float up) {
        q.put(egg(0, 53.4f + up, 0, 6.6f, 6.7f, 6.7f).shell(0.9f).where((x, y, z) -> y > 55.2f + up), (x, y, z) -> Math.abs(x) < 0.5f || Math.abs(y - 56 - up) < 0.6f ? Look.LEATHER2 : Look.LEATHER);
        q.put(rod(-1.5f, 56.4f + up, 6.6f, 1.5f, 56.4f + up, 6.6f, 0.8f), Look.BRASS);
        q.put(rod(0, 56.6f + up, 7.4f, 0, 60.4f + up, 7.4f, 0.95f), Look.CREAM);
        q.put(rod(0.5f, 56.2f + up, 7.9f, 0.6f, 58 + up, 7.9f, 0.4f), Look.CREAM);
        q.put(egg(0, 61.6f + up, 7.4f, 0.6f, 1.3f, 0.6f), Sculpt.glow(0xffc46a, 1));
    }

    /** As it lies when nobody wears it: folded. */
    static void folded(Sculpt q, Kind k) {
        q.joint(0, 0, 0);
        switch (k) {
            case HOOD -> {
                q.put(egg(0, 1.6f, 0, 5.6f, 2.2f, 3.4f).where((x, y, z) -> y > 0), HOOD);
                q.put(rod(-4.4f, 3, 0.6f, 3.4f, 3.4f, 0.2f, 1), 0x8a6638);
                q.put(rod(4, 2.4f, 0, 7, 1.2f, -1.4f, 1.5f, 0.5f), HOOD);
            }
            case WIDE_HAT -> hat(q, -54, 0);
            case CAP_LAMP -> cap(q, -53.5f);
            case COWL -> {
                q.put(rod(0, 3.2f, 3, 0, 3.4f, -4, 4.4f, 3).where((x, y, z) -> y > 0), ROBE);
                q.put(rod(0, 3.4f, -4, 1.6f, 3, -9, 3, 1), ROBEDARK);
                for (int i = 0; i < 3; i++) {
                    q.put(rod(-1.4f, 7.2f - i * 0.5f, 2 - i * 2.2f, 1.4f, 7.2f - i * 0.5f, 2 - i * 2.2f, 0.5f), GILT);
                }
            }
            case CREST -> {
                q.put(box(-1.4f, 0, -6, 1.4f, 1.5f, 6), Look.BRASS);
                for (int i = 0; i < 9; i++) {
                    float a = -1.1f + i * 0.275f;
                    float l = 5.5f + (float) Math.cos(a) * 3.5f;
                    q.put(rod(0, 1.4f, i * 1.3f - 5.2f, 0, 1.4f + (float) Math.cos(a) * l, i * 1.3f - 5.2f + (float) Math.sin(a) * l * 0.55f, 1.05f, 0.55f), i % 2 == 0 ? CRESTLIGHT : CRESTDARK);
                }
            }
            case GREATCOAT -> {
                fold(q, 8.4f, 5.4f, 8.6f, (x, y, z) -> Math.floorMod((int) Math.floor(y / 1.8f), 2) == 0 ? COATDARK : COAT);
                q.put(rod(-4.6f, 5.6f, -5.6f, 4.6f, 5.6f, -5.6f, 1.7f), COATDARK);
                for (int i = 0; i < 4; i++) {
                    q.put(ball(0, 5.6f, 5.4f - i * 2.8f, 0.9f), GILT);
                }
                q.put(box(-8, 5, 6.6f, 8, 5.9f, 7.6f), GILT);
            }
            case ROBE -> {
                fold(q, 8, 5.4f, 8.4f, (x, y, z) -> Math.floorMod((int) Math.floor(y / 1.8f), 2) == 0 ? ROBEDARK : ROBE);
                q.put(box(-8, 5, 2.6f, 8, 6, 4), GILT);
                q.put(rod(-3.4f, 5.6f, -5.4f, 3.4f, 5.6f, -5.4f, 1.8f), ROBELIGHT);
                q.put(ball(0, 6.2f, 3.3f, 1.4f), SILVER);
            }
            case MANTLE -> {
                fold(q, 8.4f, 4.4f, 6.4f, (x, y, z) -> FUR[(int) (hash((int) Math.floor(x / 2.2f), (int) Math.floor(y / 1.8f), 1) * 4)]);
                for (int i = 0; i < 7; i++) {
                    q.put(rod(-7 + i * 2.3f, 4.4f, -2, -6.6f + i * 2.2f, 2, 7, 1.5f, 0.7f), FUR[i % 4]);
                }
                q.put(rod(-3, 5.4f, -4, 3, 5.4f, -4, 0.8f), Look.BONE);
            }
            default -> {
                fold(q, 5.6f, 4.4f, 8.4f, (x, y, z) -> Math.floorMod((int) Math.floor(y / 1.5f), 2) == 0 ? CAPEDARK : CAPE);
                q.put(box(-5.4f, 4, -8, -4.2f, 4.9f, 8), GILT);
                for (int i = 0; i < 3; i++) {
                    q.put(egg(1.4f, 4.6f, -5 + i * 3, 3.6f, 1.7f, 2), PLATE[i % 2]);
                }
            }
        }
    }

    /** A folded stack with soft edges. */
    private static void fold(Sculpt q, float rx, float high, float rz, Paint paint) {
        q.put(field(-rx, 0, -rz, rx, high, rz, (x, y, z) -> {
            double in = 0.5 * Math.abs(y % 1.8 - 0.9);
            return Math.pow(Math.abs(x) / (rx - in), 6) + Math.pow(Math.abs(z) / (rz - in), 6) < 1;
        }), paint);
    }
}
