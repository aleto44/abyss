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
        return body == Kind.GREATCOAT ? COAT : body == Kind.OTHERS_COAT ? RelicsCoat.FUR : body == Kind.ROBE ? ROBE : coat;
    }

    static float hem(Kind body) {
        return body == Kind.GREATCOAT || body == Kind.OTHERS_COAT ? 6 : body == Kind.ROBE ? 1.5f : 11.5f; // under iron it is their own
    }

    /** How much further out than on somebody's own coat something at their side hangs, by side: to the right (-1) or left (1); and at their back. */
    static float out(Kind body, int side) {
        return body == null || body == Kind.CAPE && side > 0 ? 0 : body == Kind.PLATES || body == Kind.BOILED ? 3 : body == Kind.QUILT ? 3.4f : 4.2f;
    }

    static float behind(Kind body) {
        return body == null ? 0 : body == Kind.GREATCOAT || body == Kind.OTHERS_COAT || body == Kind.PLATES || body == Kind.BOILED || body == Kind.QUILT ? 2 : 3.4f;
    }

    /** How far down an armor reaches. */
    static float low(Kind armor) {
        return armor == Kind.QUILT ? QUILTED_TO : armor == Kind.BOILED ? SCALES_TO : FAULD;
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
        if (o.body == Kind.PLATES) {
            plates(q, o, pack);
        } else if (o.body == Kind.QUILT) {
            quilt(q, o, pack);
        } else if (o.body == Kind.BOILED) {
            boiled(q, o, pack);
        } else if (o.body != null) {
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
        } else if (o.body == Kind.OTHERS_COAT) {
            Relics.coat(q, true);
        } else if (o.body == Kind.PLATES || o.body == Kind.QUILT || o.body == Kind.BOILED) {
            for (int s = -1; s <= 1; s += 2) {
                if (o.body == Kind.PLATES) {
                    lames(q, o, s, 0.86f);
                } else if (o.body == Kind.QUILT) {
                    padded(q, o, s, 0.84f);
                } else {
                    flaps(q, o, s, 0.86f);
                }
            }
        }
    }

    /** The colour of its sleeves. */
    static int sleeve(Kind k) {
        return k == Kind.GREATCOAT ? COAT : k == Kind.OTHERS_COAT ? RelicsCoat.FUR : ROBELIGHT;
    }

    /** The colour of what glows under there, or -1. */
    private static int leak(Outfit o) {
        return o.grown(Kind.EMBER_HEART) > 0.2f ? glow(0xff7a22, 0.8f) : o.grown(Kind.BRINE_GILLS) > 0.2f ? glow(0x46e6cf, 0.6f) : o.grown(Kind.HOLLOW_CHEST) > 0.2f ? glow(0xe6e0ff, 0.8f) : -1;
    }

    // ------------------------------------------------------------------ over the body

    private static void body(Sculpt q, Kind k, int leak, Runnable pack) {
        Form shape = k == Kind.GREATCOAT || k == Kind.OTHERS_COAT ? COATED : k == Kind.ROBE ? ROBED : k == Kind.MANTLE ? MANTLED : CAPED;
        Where hides = switch (k) {
            case GREATCOAT, OTHERS_COAT -> (x, y, z) -> y > 4 && (y < 46 || Math.hypot(x, z) > 6.4);
            case ROBE -> (x, y, z) -> y < 46 || Math.hypot(x, z) > 6.4;
            case MANTLE -> (x, y, z) -> y > 14 && (y < 46 || Math.hypot(x, z) > 6.4) && !(z > 3 && Math.abs(x) < 4);
            default -> (x, y, z) -> x < -1 && y > 7 && (y < 46 || Math.hypot(x, z) > 6.4);
        };
        for (int j : UNDER) {
            q.on(j).cut(field(-20, 0, -20, 20, j == NECK ? 57 : 64, 14, (x, y, z) -> hides.at(x, y, z) && (y > 46.4f || shape.solid().at(x, y, z) > -0.6f)));
        }
        if (k == Kind.ROBE || k == Kind.GREATCOAT || k == Kind.OTHERS_COAT) {
            q.on(SKIRT).cut(box(-20, 0, -20, 20, 30.5f, 20)); // their own is shorter, and would come through where the two are folded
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
            case OTHERS_COAT -> {
                Relics.coat(q, false);
                pack.run();
            }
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

    // ------------------------------------------------------------------ iron

    static final int IRON = 0x74746f, IRONDARK = 0x666662, IRONEDGE = 0xa3a29a, IRONDEEP = 0x2c2c2b, RUST = 0x6b4c39;
    /** How far down the iron round their hips reaches. */
    static final float FAULD = 23.4f;
    private static final float TOP = 45.4f;
    private static final float HIP = 29.8f;

    /** How wide a cuirass is to the side at a height, and to the front or back: drawn in at the waist, and up to the throat. */
    private static float side(float y) {
        return (6.5f + 1.7f * ease((y - 30.5f) / 8)) * in(y, 41.5f, 6.4f);
    }

    private static float deep(float x, float y, boolean front) {
        // Before the chest it comes out to an edge down the middle, where blows slide off to either side.
        return (front ? 4.9f + 2.2f * ease((y - 30) / 6) * (1 - 0.5f * ease((y - 38) / 7)) - Math.abs(x) * 0.13f : 4.7f + 0.9f * ease((y - 31) / 8)) * in(y, 41.8f, 6.6f);
    }

    private static float ease(float t) {
        float k = Math.clamp(t, 0, 1);
        return k * k * (3 - 2 * k);
    }

    private static final Form CUIRASS = new Form((x, y, z) -> {
        if (y < HIP || y > TOP) {
            return 9;
        }
        float a = side(y);
        float b = deep(x, y, z > 0.2f);
        return ((float) Math.hypot(x / a, (z - 0.2f) / b) - 1) * Math.min(a, b);
    }, -11, HIP, -9, 11, TOP, 10);

    /** Which of the three hoops round the hips, from the top; each stands out a little under the one above. */
    private static float hoop(float y) {
        return Math.clamp((float) Math.floor((HIP + 0.6f - y) / 2.4f), 0, 2);
    }

    private static final Form HOOPS = new Form((x, y, z) -> {
        if (y < FAULD || y > HIP + 0.6f) {
            return 9;
        }
        float out = 0.75f * hoop(y) + 0.1f * (HIP + 0.6f - y);
        float a = 6.7f + out;
        float b = 4.9f + out;
        return ((float) Math.hypot(x / a, (z - 0.2f) / b) - 1) * Math.min(a, b);
    }, -11, FAULD, -9, 11, HIP + 0.6f, 9);

    /** Forged by hand: no two hand's breadths of it are the same, and where water stands it has begun to rust. */
    private static int iron(float x, float y, float z, float low) {
        float n = noise(x * 0.22f + 3, y * 0.22f, z * 0.22f);
        float r = noise(x * 0.3f + 40, y * 0.3f, z * 0.3f);
        return low > 0 && r > 0.7f ? RUST : n < 0.42f ? IRONDARK : IRON;
    }

    /** Where it was hit, one after the other: on the breast and the back to the side and up, and on a shoulder round it and up. */
    private static final float[][] CHEST = {{2.6f, 39.6f}, {-3.4f, 36.2f}, {-1.4f, 42}, {4.4f, 34.6f}, {-4.6f, 40.4f}, {1.2f, 34.4f}, {5.2f, 38.6f}, {-2.2f, 32.2f}};
    private static final float[][] SHOULDER = {{1.2f, 43.4f}, {0.3f, 39}, {2.2f, 41.4f}, {1.5f, 36.8f}, {0.7f, 45.2f}, {-0.3f, 41.8f}, {2.5f, 38.6f}, {1.1f, 41}};

    /** A dent with a bright rim, or a hole: in whatever is on the joint now. */
    private static void beaten(Sculpt q, float x, float y, float z, float nx, float nz, boolean hole, int nr) {
        float r = (hole ? 1.5f : 1.25f) + 0.45f * hash(nr, 3, 8);
        q.paint(ball(x, y, z, r + 0.75f), hole ? IRONDARK : IRONEDGE);
        q.paint(egg(x - nx * 0.4f, y, z - nz * 0.4f, r + 0.25f, r * 0.9f, r + 0.25f), IRONDEEP);
        q.cut(egg(x + nx * (hole ? -0.1f : 0.75f), y, z + nz * (hole ? -0.1f : 0.75f), r, r * 0.85f, r));
        if (hole) {
            // One edge of it stands out.
            q.put(rod(x + nz * r, y - 0.6f, z - nx * r, x + nz * r + nx * 0.9f, y + 0.9f, z - nx * r + nz * 0.9f, 0.45f), IRONEDGE);
        }
    }

    /** What is over an arm down to the elbow: a cap on the shoulder, and three hoops that slide over one another. */
    private static void lames(Sculpt q, Outfit o, int s, float wide) {
        q.on(s > 0 ? SHOULDER_L : SHOULDER_R);
        for (int i = 1; i >= 0; i--) {
            // Flat hoops, each a step in from the one above, with a dark line between.
            float top = 40.6f - i * 2.9f;
            float r = (3.15f - i * 0.4f) * wide;
            q.put(field(s > 0 ? 3 : -14, top - 2.9f, -5, s > 0 ? 14 : -3, top, 5, (x, y, z) -> Math.hypot(x - s * (6.9f + (43 - y) * 0.2f), z - 0.2f) < (y < top - 2.2f ? r - 0.8f : r)), (x, y, z) -> y < top - 2.2f ? IRONDEEP : y < top - 1.4f ? IRONEDGE : iron(x + 30 * s, y, z, 0));
        }
        q.put(egg(s * 7.5f, 41.4f, 0, 4.1f * wide, 4.3f * wide, 4.3f * wide).where((x, y, z) -> y > 40.6f), (x, y, z) -> y < 41.5f ? IRONEDGE : iron(x + 30 * s, y, z, 0));
        for (int c = -1; c <= 1; c += 2) {
            q.put(ball(s * (7.5f + 3.1f * wide), 42.3f, c * 2.6f * wide, 0.5f), Look.BRASS);
        }
        int many = o.dents(s > 0 ? Armor.Place.LEFT : Armor.Place.RIGHT);
        for (int i = 0; i < many; i++) {
            float round = SHOULDER[i][0];
            float y = SHOULDER[i][1];
            float r = (y > 40.6f ? 4.1f : 3) * wide * (y > 44 ? 0.75f : 1);
            float nx = s * (float) Math.cos(round - 1.2f);
            float nz = (float) Math.sin(round - 1.2f);
            beaten(q, s * (6.9f + (43 - Math.min(43, y)) * 0.2f) + nx * r, y, nz * r, nx, nz, i >= Outfit.HOLED, i + 20 * s);
        }
    }

    /** A breastplate and a backplate, strapped together at the sides, hoops round the hips and over the arms; their own coat is under it, and hangs out below. */
    private static void plates(Sculpt q, Outfit o, Runnable pack) {
        for (int part : new int[]{HIPS, WAIST, SHOULDER_L, SHOULDER_R, PACK}) {
            boolean arm = part == SHOULDER_L || part == SHOULDER_R;
            q.on(part).cut(field(-20, FAULD, -20, 20, 64, 14, (x, y, z) -> y < TOP && (y < HIP ? HOOPS : CUIRASS).solid().at(x, y, z) > -0.4f && (!arm || Math.abs(x) > 12 || Math.abs(z) > 5)));
        }
        for (int s = -1; s <= 1; s += 2) {
            lames(q, o, s, 1);
        }
        q.on(SKIRT).put(HOOPS.shell(0.7f), (x, y, z) -> {
            float in = (HIP + 0.6f - y) - 2.4f * hoop(y);
            return in > 1.8f ? IRONDEEP : in > 1 ? IRONEDGE : iron(x, y, z, 1);
        });
        // Two plates, and at the sides, where they don't meet, a hand's breadth of quilting.
        q.on(WAIST).put(CUIRASS.shell(0.3f), (x, y, z) -> Math.floorMod((int) Math.floor(y * 0.6f), 2) == 0 ? 0x57503f : 0x494334);
        q.put(CUIRASS.shell(0.95f).where((x, y, z) -> z > 1.7f || z < -1.5f), (x, y, z) -> {
            boolean edge = z > 0 ? z < 2.6f : z > -2.4f;
            return edge || y > TOP - 1.1f || y < HIP + 0.9f || z > 0 && Math.abs(x) < 0.55f ? IRONEDGE : iron(x, y, z, y < 33 ? 1 : 0);
        });
        for (int s = -1; s <= 1; s += 2) {
            // Straps at the sides, and over the shoulders.
            for (float y : new float[]{32.8f, 37.4f}) {
                float x = s * (side(y) + 0.5f);
                q.put(box(Math.min(x - 0.4f, x + 0.5f), y - 0.8f, -2.4f, Math.max(x - 0.4f, x + 0.5f), y + 0.8f, 2.6f), Look.LEATHER);
                q.put(box(Math.min(x, x + s * 0.8f), y - 0.8f, 1.2f, Math.max(x, x + s * 0.8f), y + 0.8f, 2.2f), Look.BRASS);
            }
            q.put(rod(s * 4.6f, TOP - 0.9f, 3.6f, s * 5, TOP + 1, 0, 0.9f), Look.LEATHER);
            q.put(rod(s * 4.6f, TOP - 0.9f, -3.4f, s * 5, TOP + 1, 0, 0.9f), Look.LEATHER);
            q.put(ball(s * 4.5f, TOP - 1.4f, 4, 0.75f), Look.BRASS);
        }
        for (int back = 0; back < 2; back++) {
            int many = o.dents(back == 0 ? Armor.Place.FRONT : Armor.Place.BACK);
            for (int i = 0; i < many; i++) {
                float x = CHEST[i][0] * (back == 0 ? 1 : -1);
                float y = CHEST[i][1];
                float b = deep(x, y, back == 0);
                float z = (float) Math.sqrt(Math.max(0, 1 - x * x / side(y) / side(y))) * b;
                float nx = x / side(y) / side(y);
                float nz = z / b / b;
                float n = (float) Math.hypot(nx, nz);
                beaten(q, x, y, 0.2f + (back == 0 ? z : -z), nx / n, (back == 0 ? nz : -nz) / n, i >= Outfit.HOLED, i + 40 * back);
            }
        }
        pack.run();
    }

    // ------------------------------------------------------------------ quilting

    static final int LINEN = 0xb99f69, LINENDARK = 0x7f6c47, LINENLIGHT = 0xc7af78, WOOL = 0xcbbd9c, TIES = 0x6b3a26;
    static final float QUILTED_TO = 15;

    /** Which way round a point is, in ribs of the quilting; and how far from the seam beside it, 0 to 0.5. */
    private static float ribs(float x, float z) {
        return (float) (Math.atan2(x, z) / Math.PI * 11);
    }

    private static float seam(float round) {
        float t = round - (float) Math.floor(round);
        return Math.min(t, 1 - t);
    }

    /** A thick coat to the middle of the thighs, sewn in ribs that stand out between the seams, and belted. */
    private static final Form QUILTED = new Form((x, y, z) -> {
        if (y < QUILTED_TO || y > 46.4f) {
            return 9;
        }
        float down = Math.max(0, 31 - y) / 16;
        float belt = 0.7f * (1 - ease(Math.abs(y - 30.4f) / 3.4f));
        float puff = 0.55f * ease(seam(ribs(x, z)) * 3.4f);
        float a = (8.5f + 2.6f * down - belt + puff) * in(y, 41.5f, 6);
        float b = (6.5f + 2.7f * down - belt + puff) * in(y, 42, 6);
        return ((float) Math.hypot(x / a, (z + 0.1f) / b) - 1) * Math.min(a, b);
    }, -14, QUILTED_TO, -12, 14, 46.4f, 12);

    /** Unbleached, with the seams dark in it, and dirty where it is worn. */
    private static int linen(float x, float y, float z, float off) {
        float n = noise(x * 0.2f + 11, y * 0.2f, z * 0.2f);
        return off < 0.13f ? LINENDARK : n > 0.68f ? 0x97835a : n < 0.3f ? LINENLIGHT : LINEN;
    }

    /** A sleeve down to the elbow, in rings. */
    private static void padded(Sculpt q, Outfit o, int s, float wide) {
        q.on(s > 0 ? SHOULDER_L : SHOULDER_R);
        q.put(field(s > 0 ? 2.5f : -15, 33.2f, -6, s > 0 ? 15 : -2.5f, 46.4f, 6, (x, y, z) -> {
            float r = (3.55f + 0.45f * ease(seam(y / 2.7f) * 3.4f)) * wide * in(y, 42.4f, 4.4f);
            return Math.hypot(x - s * (6.9f + (43 - y) * 0.2f), z - 0.2f) < r;
        }), (x, y, z) -> y < 34.2f ? TIES : linen(x + 30 * s, y, z, seam(y / 2.7f)));
        int many = o.dents(s > 0 ? Armor.Place.LEFT : Armor.Place.RIGHT);
        for (int i = 0; i < many; i++) {
            float y = SHOULDER[i][1];
            float nx = s * (float) Math.cos(SHOULDER[i][0] - 1.2f);
            float nz = (float) Math.sin(SHOULDER[i][0] - 1.2f);
            float r = 3.8f * wide * in(y, 42.4f, 4.4f);
            torn(q, s * (6.9f + (43 - y) * 0.2f) + nx * r, y, 0.2f + nz * r, nx, nz, i >= Outfit.HOLED, i + 20 * s);
        }
    }

    /** A cut with a little wool in it, or a hole the stuffing hangs out of. */
    private static void torn(Sculpt q, float x, float y, float z, float nx, float nz, boolean open, int nr) {
        float lean = hash(nr, 5, 2) * 1.6f - 0.8f;
        float l = (open ? 2.1f : 1.7f) + hash(nr, 1, 4);
        float w = open ? 1.05f : 0.55f;
        float ax = -nz * l * lean;
        float az = nx * l * lean;
        q.paint(rod(x + ax, y + l, z + az, x - ax, y - l, z - az, w + 0.6f), LINENDARK);
        q.cut(rod(x + ax + nx * 0.3f, y + l, z + az + nz * 0.3f, x - ax + nx * 0.3f, y - l, z - az + nz * 0.3f, w));
        q.fill(rod(x + ax * 0.8f, y + l * 0.8f, z + az * 0.8f, x - ax * 0.8f, y - l * 0.8f, z - az * 0.8f, w), WOOL);
        for (int i = 0; i < (open ? 4 : 1); i++) {
            float t = hash(nr, i, 9) * 1.6f - 0.8f;
            q.put(egg(x + ax * t + nx * 0.7f, y - l * t - 0.4f, z + az * t + nz * 0.7f, 0.8f, 0.7f + 0.7f * hash(nr, i, 3), 0.8f), WOOL);
        }
    }

    private static void quilt(Sculpt q, Outfit o, Runnable pack) {
        for (int part : UNDER) {
            boolean arm = part == SHOULDER_L || part == SHOULDER_R;
            if (part != ELBOW_L && part != ELBOW_R) {
                q.on(part).cut(field(-20, QUILTED_TO, -20, 20, 64, 14, (x, y, z) -> y < 46.4f && QUILTED.solid().at(x, y, z) > -0.6f && (!arm || Math.abs(x) > 12 || Math.abs(z) > 5)));
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            padded(q, o, s, 1);
        }
        // It opens in front, and is slit there and behind, to walk in.
        Where slit = (x, y, z) -> y < 25 && Math.abs(x) < 0.35f + (25 - y) * 0.1f;
        Paint cloth = (x, y, z) -> y < QUILTED_TO + 1.1f || y < 26 && Math.abs(x) < 1.6f + (25 - y) * 0.1f || z > 0 && y >= 25 && Math.abs(x) < 0.5f ? TIES : linen(x, y, z, seam(ribs(x, z)));
        Form shell = QUILTED.shell(1.1f).where((x, y, z) -> !slit.at(x, y, z));
        q.on(WAIST).put(shell.where((x, y, z) -> y >= 28.6f), cloth);
        q.on(SKIRT).put(shell.where((x, y, z) -> y <= 30), cloth);
        q.on(WAIST);
        // A collar that stands, a belt, and what it is tied with.
        q.put(bell(43.4f, 49.4f, y -> 6.1f, y -> 6, -0.3f).shell(1.2f).where((x, y, z) -> !(z > 1 && Math.abs(x) < 2.2f)), (x, y, z) -> y > 48.4f ? TIES : linen(x, y, z, seam(ribs(x, z))));
        q.put(QUILTED.where((x, y, z) -> y > 29.4f && y < 31.6f).shell(0.2f), Look.LEATHER);
        q.put(bell(29.4f, 31.6f, y -> 8.5f, y -> 6.7f, -0.1f).shell(0.9f), (x, y, z) -> Look.LEATHER);
        q.put(box(-1.4f, 29.2f, 6, 1.4f, 31.8f, 7.4f), Look.BRASS);
        for (int i = 0; i < 4; i++) {
            float y = 42.6f - i * 3.1f;
            float z = 6.9f * in(y, 42, 6);
            q.put(rod(-2, y, z, 2, y, z, 0.5f), TIES);
            q.put(rod(0.4f, y, z + 0.4f, 1, y - 1.5f, z + 0.7f, 0.4f), TIES);
        }
        for (int back = 0; back < 2; back++) {
            int many = o.dents(back == 0 ? Armor.Place.FRONT : Armor.Place.BACK);
            for (int i = 0; i < many; i++) {
                float x = CHEST[i][0] * (back == 0 ? 1.15f : -1.15f);
                float y = CHEST[i][1];
                float a = 8.9f * in(y, 41.5f, 6);
                float b = 6.9f * in(y, 42, 6);
                float z = (float) Math.sqrt(Math.max(0, 1 - x * x / a / a)) * b * (back == 0 ? 1 : -1);
                float n = (float) Math.hypot(x / a / a, z / b / b);
                torn(q, x, y, z - 0.1f, x / a / a / n, z / b / b / n, i >= Outfit.HOLED, i + 40 * back);
            }
        }
        pack.run();
    }

    // ------------------------------------------------------------------ boiled hide

    static final int BOIL = 0x64422a, BOILDARK = 0x3c281a, BOILEDGE = 0x8a6340, BOILLIGHT = 0x6e4b30, RAW = 0xc29a6c;
    static final float SCALES_TO = 20.6f;

    /** Pressed over a form while it was hot: smooth, darker where it is worn, and lighter where it stands out. */
    private static int hide(float x, float y, float z) {
        float n = noise(x * 0.13f + 21, y * 0.13f, z * 0.13f);
        return n < 0.3f ? 0x573822 : n > 0.68f ? BOILLIGHT : BOIL;
    }

    /** Along an edge: the rim, and a hand's breadth inside it a row of stitches. */
    private static int stitched(float in, float along, int inside) {
        return in < 0.8f ? BOILEDGE : in > 1.5f && in < 2.4f && Math.floorMod((int) Math.floor(along * 0.62f), 2) == 0 ? RAW : inside;
    }

    /** What hangs round the hips and over the thighs: broad tongues, side by side. */
    private static final int TONGUES = 5;
    private static final Form SKIRTS = new Form((x, y, z) -> {
        if (y < SCALES_TO || y > HIP + 0.8f) {
            return 9;
        }
        float down = (HIP + 0.8f - y) / 10;
        float a = 7 + 2.1f * down;
        float b = 5.4f + 2.1f * down;
        return ((float) Math.hypot(x / a, (z - 0.2f) / b) - 1) * Math.min(a, b);
    }, -11, SCALES_TO, -9, 11, HIP + 0.8f, 9);

    private static float tongue(float x, float z) {
        return (float) (Math.atan2(x, z) / Math.PI * TONGUES);
    }

    /** Two broad pieces over an arm, the upper over the lower, down to the elbow. */
    private static void flaps(Sculpt q, Outfit o, int s, float wide) {
        q.on(s > 0 ? SHOULDER_L : SHOULDER_R);
        for (int i = 1; i >= 0; i--) {
            float top = i == 0 ? TOP : 40.6f;
            float low = i == 0 ? 39.2f : 34.6f;
            float r = (i == 0 ? 3.9f : 3.35f) * wide;
            q.put(field(s > 0 ? 3 : -15, low, -6, s > 0 ? 15 : -3, top, 6, (x, y, z) ->
                    Math.hypot(x - s * (7 + (43 - y) * 0.21f), z - 0.2f) < (r + 0.12f * (top - y)) * in(y, 42, 4.6f)),
                    (x, y, z) -> stitched(y - low, z, hide(x + 30 * s, y, z)));
        }
        int many = o.dents(s > 0 ? Armor.Place.LEFT : Armor.Place.RIGHT);
        for (int i = 0; i < many; i++) {
            float y = SHOULDER[i][1];
            float nx = s * (float) Math.cos(SHOULDER[i][0] - 1.2f);
            float nz = (float) Math.sin(SHOULDER[i][0] - 1.2f);
            float r = (y > 39.2f ? 4.1f : 3.8f) * wide * in(y, 42, 4.6f);
            split(q, s * (7 + (43 - y) * 0.21f) + nx * r, y, 0.2f + nz * r, nx, nz, i >= Outfit.HOLED, i + 20 * s);
        }
    }

    /** A crack with pale leather in it, or a piece that is broken out. */
    private static void split(Sculpt q, float x, float y, float z, float nx, float nz, boolean out, int nr) {
        float lean = hash(nr, 5, 2) - 0.5f;
        float l = 1.5f + 1.1f * hash(nr, 1, 4);
        float ax = -nz * l * lean * 1.5f;
        float az = nx * l * lean * 1.5f;
        if (out) {
            q.paint(egg(x, y, z, 2, 2.3f, 2), RAW);
            q.paint(egg(x - nx * 0.3f, y, z - nz * 0.3f, 1.5f, 1.8f, 1.5f), 0x2a2018);
            q.cut(egg(x + nx * 0.4f, y, z + nz * 0.4f, 1.3f, 1.6f, 1.3f));
            q.put(rod(x - nz, y - 1.5f, z + nx, x - nz + nx * 1.1f, y - 2.6f, z + nx + nz * 1.1f, 0.5f), BOILEDGE);
            return;
        }
        q.paint(rod(x + ax, y + l, z + az, x - ax, y - l, z - az, 0.95f), RAW);
        q.paint(rod(x + ax * 0.9f, y + l * 0.9f, z + az * 0.9f, x - ax * 0.9f, y - l * 0.9f, z - az * 0.9f, 0.5f), 0x2a2018);
        q.cut(rod(x + ax * 0.7f + nx * 0.5f, y + l * 0.7f, z + az * 0.7f + nz * 0.5f, x - ax * 0.7f + nx * 0.5f, y - l * 0.7f, z - az * 0.7f + nz * 0.5f, 0.5f));
    }

    private static void boiled(Sculpt q, Outfit o, Runnable pack) {
        for (int part : UNDER) {
            boolean arm = part == SHOULDER_L || part == SHOULDER_R;
            if (part != ELBOW_L && part != ELBOW_R) {
                q.on(part).cut(field(-20, SCALES_TO, -20, 20, 64, 14, (x, y, z) -> y < TOP && (y < HIP ? SKIRTS : CUIRASS).solid().at(x, y, z) > -0.4f && (!arm || Math.abs(x) > 12 || Math.abs(z) > 5)));
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            flaps(q, o, s, 1);
        }
        q.on(SKIRT).put(SKIRTS.shell(0.9f).where((x, y, z) -> {
            // Round at the bottom, and apart from each other, so that the legs have room.
            float side = seam(tongue(x, z));
            return !(y < 27.6f && side < 0.06f) && y > SCALES_TO + 2.2f - 6 * side;
        }), (x, y, z) -> {
            float side = seam(tongue(x, z));
            return Math.min(side * 9 - 0.3f, y - SCALES_TO - Math.max(0, 2.2f - 6 * side)) < 0.7f ? BOILEDGE : hide(x, y, z);
        });
        // A breast and a back, pressed in one piece each and laced together down the sides.
        q.on(WAIST).put(CUIRASS.shell(0.3f), BOILDARK);
        q.put(CUIRASS.shell(0.95f).where((x, y, z) -> z > 1 || z < -0.7f), (x, y, z) -> {
            float in = Math.min(z > 0 ? z - 1 : -0.7f - z, Math.min(TOP - y, y - HIP));
            return stitched(in, in == TOP - y || in == y - HIP ? x : y, Math.abs(x) < 0.4f && z > 0 ? BOILDARK : hide(x, y, z));
        });
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 4; i++) {
                float y = 32.6f + i * 2.1f;
                float x = s * (side(y) + 0.3f);
                q.put(rod(x, y, -1.4f, x, y + 1.2f, 1.7f, 0.42f), RAW);
            }
        }
        q.put(bell(29.2f, 31.4f, y -> 7.7f, y -> 6.3f, 0.2f).shell(0.9f), Look.LEATHER2);
        q.put(box(-1.3f, 29, 6, 1.3f, 31.6f, 7.2f), Look.BRASS);
        for (int s = -1; s <= 1; s += 2) {
            q.put(rod(s * 4.5f, TOP - 1, 3.8f, s * 5, TOP + 1, 0, 1), Look.LEATHER2);
            q.put(rod(s * 4.5f, TOP - 1, -3.4f, s * 5, TOP + 1, 0, 1), Look.LEATHER2);
            q.put(ball(s * 4.4f, TOP - 1.6f, 4.3f, 0.8f), Look.BONE);
        }
        for (int back = 0; back < 2; back++) {
            int many = o.dents(back == 0 ? Armor.Place.FRONT : Armor.Place.BACK);
            for (int i = 0; i < many; i++) {
                float x = CHEST[i][0] * (back == 0 ? 1 : -1);
                float y = CHEST[i][1];
                float b = deep(x, y, back == 0);
                float z = (float) Math.sqrt(Math.max(0, 1 - x * x / side(y) / side(y))) * b * (back == 0 ? 1 : -1);
                float a = side(y);
                float n = (float) Math.hypot(x / a / a, z / b / b);
                split(q, x, y, 0.2f + z, x / a / a / n, z / b / b / n, i >= Outfit.HOLED, i + 40 * back);
            }
        }
        pack.run();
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
            case PLATES -> {
                // It doesn't fold: it stands there, and the caps for the shoulders lie before it.
                Form stands = new Form((x, y, z) -> CUIRASS.solid().at(x, y + HIP, z), -11, 0, -9, 11, TOP - HIP, 10);
                q.put(stands.shell(0.75f), (x, y, z) -> Math.abs(z - 0.2f) < 0.75f ? IRONDEEP : y > TOP - HIP - 1.2f || y < 1 || z > 0 && Math.abs(x) < 0.55f ? IRONEDGE : iron(x, y + HIP, z, y < 4 ? 1 : 0));
                for (int s : new int[]{-1, 1}) {
                    q.put(box(s > 0 ? 7.6f : -8.8f, 2.2f, -2.4f, s > 0 ? 8.8f : -7.6f, 3.8f, 2.6f), Look.LEATHER);
                    q.put(rod(s * 4.6f, TOP - HIP - 0.9f, 3.4f, s * 5, TOP - HIP + 1, 0, 0.9f), Look.LEATHER);
                    q.put(rod(s * 4.6f, TOP - HIP - 0.9f, -3.2f, s * 5, TOP - HIP + 1, 0, 0.9f), Look.LEATHER);
                    q.put(egg(s * 4.6f, 0, 9.4f, 3.9f, 3.4f, 4.2f).shell(0.6f).where((x, y, z) -> y > 0), (x, y, z) -> y < 1 ? IRONEDGE : iron(x + 30 * s, y, z, 0));
                }
            }
            case QUILT -> {
                fold(q, 9.4f, 7.2f, 7.4f, (x, y, z) -> y % 2.4f < 0.5f || seam(x / 2.4f) < 0.12f ? LINENDARK : linen(x, y, z, 1));
                q.put(box(-1.1f, 6.4f, -7.2f, 1.1f, 7.7f, 7.4f), Look.LEATHER);
                q.put(box(-1.5f, 7, 1, 1.5f, 8.2f, 3.4f), Look.BRASS);
            }
            case BOILED -> {
                // Hard as it is, it stands by itself.
                Form stands = new Form((x, y, z) -> CUIRASS.solid().at(x, y + HIP, z), -11, 0, -9, 11, TOP - HIP, 10);
                q.put(stands.shell(0.8f), (x, y, z) -> Math.abs(z - 0.1f) < 0.8f ? BOILDARK : stitched(Math.min(Math.abs(z - 0.1f) - 0.8f, Math.min(TOP - HIP - y, y)), y < 3 || y > TOP - HIP - 3 ? x : y, hide(x, y + HIP, z)));
                for (int s : new int[]{-1, 1}) {
                    q.put(rod(s * 4.5f, TOP - HIP - 1, 3.6f, s * 5, TOP - HIP + 1, 0, 1), Look.LEATHER2);
                    q.put(rod(s * 4.5f, TOP - HIP - 1, -3.2f, s * 5, TOP - HIP + 1, 0, 1), Look.LEATHER2);
                    q.put(egg(s * 4.6f, 0, 9.4f, 3.9f, 3.4f, 4.2f).shell(0.7f).where((x, y, z) -> y > 0), (x, y, z) -> stitched(y, z, hide(x + 30 * s, y, z)));
                }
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
