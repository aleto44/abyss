package com.example.abyss.life;

import com.example.abyss.life.Sculpt.Form;
import com.example.abyss.life.Sculpt.Solid;

import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.disc;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.rod;

/**
 * How someone of the island looks: the design workshop's people, 58 units tall, with a joint at each hip, knee, shoulder
 * and elbow, the waist and the neck. Set what they wear, then {@link #finish}. What they may hold ({@link Held}) is made
 * with them and shown when their work calls for it.
 */
final class Look {

    static final int SKIN = 0xc18f6a, SKIN_DARK = 0x7a5138, SKIN_LIGHT = 0xe0b594, SKIN_TAN = 0xa9775a;
    static final int HAIR = 0x3a2a1e, HAIR_GREY = 0xc9c6bf, HAIR_RED = 0xc9763a, HAIR_WHITE = 0xe8e4da;
    static final int TROUSER = 0x4b443a, SHIRT = 0xcdb98f, COAT = 0x4a6662, LEATHER = 0x5c3b25, LEATHER2 = 0x74502f, BOOT = 0x2f2622,
            WHITE = 0xe8e4da, NAVY = 0x2c3a52, GREY = 0x8d8a85, BLACK = 0x1d1a19, CREAM = 0xefe3c8, MAROON = 0x6a2f2f, GOLD = 0xdcb044,
            GOLD2 = 0xa97f26, VEIL = 0xcfc5b8, PURPLE = 0x7a5590, OCHRE = 0xc98f3a, GREEN = 0x5b7f4a, HIDE = 0x8a6d4c, THATCH = 0xbd9d58,
            WOOL = 0xe6dcc6, RED = 0xa5323b, SCARF = 0x93432c, HOOD = 0xa87e47, BLUE = 0x3f6f9a, WOOD = 0x8a6440, TIMBER = 0x5c412a,
            IRON = 0x6f747a, BRASS = 0xc9a24a, ROPE = 0xb79a63, CANVAS = 0xc9b48a, BONE = 0xeadfc8, FISH = 0x8fa5a6, EYE = 0x1b1512,
            PLANK = 0x9a7246;

    /** What the joints are, in order. */
    static final int HIPS = 0, WAIST = 1, NECK = 2, SHOULDER_L = 3, ELBOW_L = 4, SHOULDER_R = 5, ELBOW_R = 6, HIP_L = 7, KNEE_L = 8,
            HIP_R = 9, KNEE_R = 10;
    /** What hangs from the hips while they stand; and in its place, when they sit, what lies round the hips, on the thighs and over the shins. */
    static final int SKIRT = 11, SEAT = 12, LAP_L = 13, SHIN_L = 14, LAP_R = 15, SHIN_R = 16;
    /** What would be in the way of a seat, and is there only while they stand: a pack, and what grows out of the calves. */
    static final int PACK = 17, CALF_L = 18, CALF_R = 19;
    /** Their feet, which turn at the ankles. */
    static final int FOOT_L = 20, FOOT_R = 21, JOINTS = 22;
    /** Blocks a unit: 58 are 1.8 blocks. */
    static final float UNIT = 1.8f / 58;
    /** Edge of the finest cube, in units: a 48th of a block. */
    static final float CUBE = 1 / 48f / UNIT;

    /** Things held or worn for work: on the right hand, the left, the chest, or between both hands with its foot at the lower one. */
    enum Held {
        HAMMER(ELBOW_R), MUG(ELBOW_R), QUILL(ELBOW_R), SPOON(ELBOW_R), TONGS(ELBOW_L), LEDGER(ELBOW_L), FISH(ELBOW_L), STAFF(ELBOW_L), SPEAR(ELBOW_L),
        CRATE(WAIST), CHEST(WAIST), BOARDS(WAIST), LOG(WAIST), SACK(WAIST), TRAY(WAIST), FIND(WAIST), BASKET(WAIST), BOOK(WAIST), PACK(WAIST), YOKE(WAIST), LOAF(WAIST), NET(WAIST),
        /** Two empty pails on a yoke; a basket of fish, one of meat; a white sack of flour; what a hunter brings home, over the shoulders; and an iron-bound chest, shut. */
        PAILS(WAIST), CATCH(WAIST), MEAT(WAIST), FLOUR(WAIST), GAME(WAIST), HIDE(WAIST), SHEAF(WAIST), STONE(WAIST), CASE(WAIST), KEG(WAIST), CLOTH(WAIST), BARS(WAIST), COIL(WAIST),
        SICKLE(ELBOW_R), CLEAVER(ELBOW_R), PAIL(ELBOW_R), BOW(ELBOW_L),
        /** The coat held open, with what hangs in it; a crate at their feet, its lid lifted. */
        WARES(WAIST), LIDDED(HIPS),
        /** A long pole with a small flame at its end, to light lanterns with. */
        TAPER(ELBOW_L),
        FLAIL(-1), BROOM(-1), HOE(-1), ROD(-1), SAW(-1), PICK(-1), PADDLE(-1), AXE(-1);

        final int on;

        Held(int on) {
            this.on = on;
        }

        /** Whether it is only for show, and nothing one could take out of their hands. */
        boolean shown() {
            return this == WARES || this == LIDDED || this == TAPER;
        }
    }

    float wide = 1;
    float tall = 1;
    int skin = SKIN;
    int nose = SKIN_TAN;
    int hair = HAIR;
    /** short, bald, long, bob, bun, braid. */
    String cut = "short";
    int beard = -1;
    float beardLong;
    int top = SHIRT;
    int sleeve = -1;
    boolean bare;
    int leg = TROUSER;
    int boot = BOOT;
    boolean high;
    int glove = -1;
    int cuff = -1;
    int robe = -1;
    float flare = 0.13f;
    boolean belly;
    int apron = -1;
    float apronTo = 15;
    int belt = LEATHER;
    int coat = -1;
    float coatTo = 14;
    int scarf = -1;
    int shawl = -1;
    /** A guard's breastplate and what covers their shoulders, and the trim on it; -1 for none. */
    int plate = -1;
    int trim;
    /** flat, wide, tri, kerchief, woolly, hood, iron; null for none. */
    String hat;
    int hatColour;
    boolean veiled;
    boolean goggles;
    Held[] holds = {};
    /** What a delver wears over it all, or null for everybody else. */
    Outfit outfit;
    /** How much time has left of what a dead delver wore, 1 for all to 0 ({@link Bones}); below 0 for the living. */
    float left = -1;
    /** How far a delver has come, from 0; -1 for everybody else. */
    int rank = -1;
    /** Whether they are the leader ({@link Leader}), whom nothing here says anything about. */
    boolean throned;
    /** Which of the town's guards they are, from 0 for the watch; -1 for nobody's. */
    int guard = -1;
    /** What hangs on them, to be seen. */
    final java.util.List<com.example.abyss.item.Item> hooks = new java.util.ArrayList<>();

    static Look of(int top, int leg) {
        Look l = new Look();
        l.top = top;
        l.leg = leg;
        return l;
    }

    Look size(float w, float t) {
        wide = w;
        tall = t;
        return this;
    }

    Look skin(int s) {
        skin = s;
        nose = s == SKIN ? SKIN_TAN : darker(s);
        return this;
    }

    private static int darker(int c) {
        return (c >> 16 & 255) * 88 / 100 << 16 | (c >> 8 & 255) * 84 / 100 << 8 | (c & 255) * 80 / 100;
    }

    Look hair(int colour, String how) {
        hair = colour;
        cut = how;
        return this;
    }

    Look beard(int colour, float length) {
        beard = colour;
        beardLong = length;
        return this;
    }

    Look coat(int colour, float to) {
        coat = colour;
        coatTo = to;
        return this;
    }

    Look apron(int colour, float to) {
        apron = colour;
        apronTo = to;
        return this;
    }

    Look robe(int colour, float f) {
        robe = colour;
        flare = f;
        return this;
    }

    Look hat(String kind, int colour) {
        hat = kind;
        hatColour = colour;
        return this;
    }

    Look plate(int colour, int edge) {
        plate = colour;
        trim = edge;
        return this;
    }

    Look boots(int colour, boolean tallOnes) {
        boot = colour;
        high = tallOnes;
        return this;
    }

    Look shortSleeves() {
        bare = true;
        return this;
    }

    Look goggles() {
        goggles = true;
        return this;
    }

    Look belly() {
        belly = true;
        return this;
    }

    Look veiled() {
        veiled = true;
        return this;
    }

    Look gloves(int colour) {
        glove = colour;
        return this;
    }

    Look scarf(int colour) {
        scarf = colour;
        return this;
    }

    Look shawl(int colour) {
        shawl = colour;
        return this;
    }

    Look belt(int colour) {
        belt = colour;
        return this;
    }

    Look holds(Held... what) {
        holds = what;
        return this;
    }

    // ------------------------------------------------------------------ the sculpture

    private Sculpt q;

    Figure finish() {
        return finish(false);
    }

    /** @param helped whether other threads may help, see {@link Figure} */
    Figure finish(boolean helped) {
        if (throned) {
            return Leader.figure();
        }
        q = new Sculpt();
        float w = wide;
        q.joint(0, 28, 0);
        q.joint(0, 30, 0);
        q.joint(0, 45.5f, 0.4f);
        for (int s = 1; s >= -1; s -= 2) {
            q.joint(s * 6.8f * w, 43, 0);
            q.joint(s * 8.6f * w, 34, 0.4f);
        }
        for (int s = 1; s >= -1; s -= 2) {
            q.joint(s * 3.1f, 27, 0);
            q.joint(s * 3.4f, 15, 0.6f);
        }
        q.joint(0, 28, 0);
        q.joint(0, 28, 0);
        for (int s = 1; s >= -1; s -= 2) {
            q.joint(s * 3.1f, 27, 0);
            q.joint(s * 3.4f, 15, 0.6f);
        }
        q.joint(0, 30, 0);
        for (int s = 1; s >= -1; s -= 2) {
            q.joint(s * 3.4f, 15, 0.6f);
        }
        for (int s = 1; s >= -1; s -= 2) {
            q.joint(s * 3.5f, 3, 0);
        }
        for (int s = 1; s >= -1; s -= 2) {
            if (outfit == null) {
                leg(s);
                arm(s, w);
            }
            lap(s, w);
        }
        if (outfit == null) {
            body(w);
            head();
        } else if (left >= 0) {
            Bones.dress(q, this);
        } else {
            Delver.dress(q, this);
        }
        for (Held h : holds) {
            float[] p = h.on < 0 ? new float[3] : q.joints.get(h.on);
            q.joint(p[0], p[1], p[2]);
            held(h);
        }
        return new Figure(q, CUBE, helped);
    }

    /** One thing by itself, as somebody of the usual build would have it, turning about a point. */
    static Sculpt alone(Held h, float x, float y, float z) {
        Look l = new Look();
        l.q = new Sculpt();
        l.q.joint(x, y, z);
        l.held(h);
        return l.q;
    }

    private void leg(int s) {
        if (robe < 0) {
            q.on(s > 0 ? HIP_L : HIP_R);
            q.put(rod(s * 3.1f, 27, 0, s * 3.4f, 15, 0.6f, 2.9f, 2.3f), leg);
            q.on(s > 0 ? KNEE_L : KNEE_R);
            q.put(rod(s * 3.4f, 15, 0.6f, s * 3.5f, 3, 0, 2.2f, 1.9f), leg);
            q.put(rod(s * 3.5f, high ? 9 : 4, 0.1f, s * 3.5f, 2.2f, 0.2f, 2.3f, 2.4f), boot);
        }
        q.on(s > 0 ? FOOT_L : FOOT_R);
        q.put(egg(s * 3.5f, 1.8f, 1.7f, 2.3f, 1.8f, 3.6f), boot);
    }

    /**
     * What they wear, as it lies when they sit: along the thighs, whose backs are on the seat (nothing hangs below those), and down
     * the shins as far as it reaches.
     */
    private void lap(int s, float w) {
        int cloth = robe >= 0 ? robe : coat;
        if (cloth >= 0) {
            float to = robe >= 0 ? 1.2f : coatTo;
            float r = robe >= 0 ? 3.5f : 3.4f;
            boolean open = robe < 0;
            q.on(s > 0 ? LAP_L : LAP_R);
            q.put(rod(s * 3.2f, 27, 0.2f, s * 3.4f, Math.max(15, to), 0.7f, r, r - 0.4f)
                    .where((x, y, z) -> z > -2.7f && x * s > (open ? 1.8f : -0.4f)), cloth);
            if (to < 13) {
                q.on(s > 0 ? SHIN_L : SHIN_R);
                q.put(rod(s * 3.4f, 15, 0.7f, s * 3.4f, Math.max(6, to), 0.4f, r - 0.4f, r + 0.3f)
                        .where((x, y, z) -> z > -2.4f && x * s > (open ? 1.8f : -0.4f)), cloth);
            }
        }
        if (apron >= 0) {
            float to = Math.max(15, apronTo);
            q.on(s > 0 ? LAP_L : LAP_R);
            q.put(box(s > 0 ? -0.3f : -5.4f * w, to, 2.6f, s > 0 ? 5.4f * w : 0.3f, 26, 4.2f), apron);
            if (apronTo < 13) {
                q.on(s > 0 ? SHIN_L : SHIN_R);
                q.put(box(s > 0 ? -0.3f : -5.2f * w, apronTo + 2, 3, s > 0 ? 5.2f * w : 0.3f, 15.6f, 4.4f), apron);
            }
        }
        if (robe >= 0) {
            // Its legs, which nobody sees while they stand.
            q.on(s > 0 ? SHIN_L : SHIN_R).put(rod(s * 3.4f, 9, 0.5f, s * 3.5f, 3, 0.2f, 2, 1.8f), boot);
        }
        if (s > 0 && cloth >= 0) {
            q.on(SEAT).put(egg(0, 29, 0, 5.9f * w, 3.6f, 4.1f * w).where((x, y, z) -> y > 26 && (robe >= 0 || !(z > 2 && Math.abs(x) < 1.6f))), cloth);
        }
    }

    private void arm(int s, float w) {
        int cloth = sleeve >= 0 ? sleeve : coat >= 0 ? coat : top;
        float ex = s * 8.6f * w;
        float wx = s * 9.2f * w;
        q.on(s > 0 ? SHOULDER_L : SHOULDER_R);
        q.put(rod(s * 6.6f * w, 43, 0, ex, 34, 0.4f, 2.1f, 1.8f), cloth);
        q.on(s > 0 ? ELBOW_L : ELBOW_R);
        q.put(rod(ex, 34, 0.4f, wx, 25.6f, 1.6f, 1.75f, 1.45f), bare ? skin : cloth);
        if (cuff >= 0) {
            q.put(rod(ex + (wx - ex) * 0.7f, 28.1f, 1.2f, wx, 25.6f, 1.6f, 1.95f), cuff);
        }
        q.put(ball(wx * 1.01f, 24.3f, 1.8f, 1.75f), glove >= 0 ? glove : skin);
        if (plate >= 0) {
            q.on(s > 0 ? SHOULDER_L : SHOULDER_R).put(egg(s * 7.4f * w, 42.4f, 0.1f, 3.1f, 3.2f, 3.3f).where((x, y, z) -> y > 40.6f), (x, y, z) -> y < 41.5f ? trim : plate);
            q.on(s > 0 ? ELBOW_L : ELBOW_R).put(rod(ex + (wx - ex) * 0.25f, 31.8f, 0.8f, ex + (wx - ex) * 0.8f, 27.4f, 1.4f, 2.05f, 1.85f), plate);
        }
    }

    private void body(float w) {
        q.on(HIPS);
        q.put(egg(0, 28.5f, 0, 5.4f * w, 3.6f, 3.5f * w), robe >= 0 ? robe : leg);
        if (robe >= 0) {
            float f = flare;
            q.on(SKIRT).put(new Form((x, y, z) -> {
                if (y > 31 || y < 1.2f) {
                    return 1;
                }
                float t = 31 - y;
                float rx = 5.6f * w + t * f;
                float rz = 4 * w + t * f;
                float folds = Sculpt.hash(Math.round((float) Math.atan2(z, x) * 4), 1, 1) - 0.5f;
                return ((float) Math.sqrt(x / rx * (x / rx) + z / rz * (z / rz)) - 1) * Math.min(rx, rz) + folds * 0.8f;
            }, -13, 1, -12, 13, 32, 12), robe);
        }
        q.on(WAIST);
        q.put(egg(0, 37, 0.3f, 6.2f * w, 7.6f, 3.9f * w), top);
        if (belly) {
            q.put(egg(0, 32.5f, 1.6f, 6.4f * w, 5.6f, 5 * w), top);
        }
        q.put(rod(0, 44, 0.3f, 0, 48.5f, 0.6f, 1.8f, 1.6f), skin);
        if (apron >= 0) {
            apron(w);
        }
        if (belt >= 0) {
            q.on(WAIST).put(egg(0, 30.5f, 0.2f, 6.9f * w, 4, 4.6f * w).where((x, y, z) -> y > 29.6f && y < 31.2f), belt);
        }
        if (coat >= 0) {
            q.on(WAIST).put(egg(0, 37, 0.2f, 7 * w, 8.6f, 4.7f * w)
                    .where((x, y, z) -> y > 29 && !(z > 2 && Math.abs(x) < 1.3f + (45 - y) * 0.05f)), coat);
            q.on(SKIRT).put(new Form((x, y, z) -> {
                float t = 30 - y;
                if (t < 0 || y < coatTo) {
                    return 1;
                }
                float rx = 5.9f * w + t * 0.12f;
                float rz = 4.3f * w + t * 0.1f;
                if (z > 0 && Math.abs(x) < 1.2f + t * 0.12f) {
                    return 1;
                }
                return Math.abs((float) Math.hypot(x / rx, z / rz) - 1) * Math.min(rx, rz) - 0.75f;
            }, -11, coatTo, -9, 11, 30, 9), coat);
        }
        q.on(WAIST);
        if (plate >= 0) {
            // Down to the belt before and behind, with a ridge down the front.
            q.put(egg(0, 37.4f, 0.4f, 7.3f * w, 7.8f, 5.1f * w).where((x, y, z) -> y > 31.4f && y < 44 && Math.abs(x) < 6.6f * w), (x, y, z) -> y < 32.4f || y > 42.6f || z > 0 && Math.abs(x) < 0.6f ? trim : plate);
        }
        if (scarf >= 0) {
            q.put(new Form((x, y, z) -> (float) Math.hypot(Math.hypot(x / 1.1f, z - 0.4f) - 2.8f, (y - 45.5f) / 0.9f) - 1.3f,
                    -6, 43, -5, 6, 48, 6), scarf);
        }
        if (shawl >= 0) {
            q.put(egg(0, 39, 0, 8.4f * w, 9, 6.2f * w).shell(0.8f).where((x, y, z) -> y > 36.5f + Math.abs(x) * 0.25f), shawl);
        }
    }

    private void apron(float w) {
        float rx = belly ? 7.2f * w : 6.7f * w;
        float rz = belly ? 6.7f * w : 4.5f * w;
        float to = apronTo;
        Solid front = (x, y, z) -> {
            if (y < to || z < 1 || Math.abs(x) > (y > 34 ? 3.4f : 5.2f) * w) {
                return 1;
            }
            float t = Math.max(0, 31 - y) * (robe >= 0 ? flare : 0.05f);
            float b = belly && y < 39 ? (float) Math.sqrt(Math.max(0.25f, 1 - (y - 32.5f) / 9 * ((y - 32.5f) / 9))) : 1;
            float ex = rx + t;
            float ez = (y > 31 ? Math.max(4.4f * w, rz * b) : rz) + t + 0.5f;
            return Math.abs(z - ez * (float) Math.sqrt(Math.max(0, 1 - x / ex * (x / ex)))) - 0.85f;
        };
        q.on(SKIRT).put(new Form(front, -6 * w, to, 0, 6 * w, 30, 12), apron);
        q.on(WAIST).put(new Form(front, -6 * w, 30, 0, 6 * w, 40.5f, 12), apron);
        for (int s = -1; s <= 1; s += 2) {
            q.put(rod(s * 3 * w, 40, 4 * w, s * 2, 46.4f, 1, 0.5f), apron);
        }
    }

    private void head() {
        q.on(NECK);
        q.put(egg(0, 51.5f, 0.7f, 3.4f, 4.2f, 3.7f), skin);
        if (veiled) {
            q.put(egg(0, 50.5f, 1.2f, 3.6f, 5, 3.9f).where((x, y, z) -> z > 1.4f), VEIL);
        } else {
            for (int s = -1; s <= 1; s += 2) {
                q.put(ball(s * 1.35f, 52, 4, 0.6f), EYE);
                q.put(box(s * 1.35f - 1, 53, 3.8f, s * 1.35f + 1, 53.5f, 4.4f), hair);
                q.put(egg(s * 3.4f, 51.6f, 0.4f, 0.7f, 1.2f, 0.9f), skin);
            }
            q.put(rod(0, 51.7f, 4.1f, 0, 50.4f, 4.8f, 0.6f), nose);
        }
        if (!cut.equals("bald")) {
            float down = switch (cut) {
                case "long" -> 43;
                case "bob" -> 47.5f;
                default -> 49.5f;
            };
            q.put(egg(0, 52.1f, 0.4f, 3.9f, 4.5f, 4.2f).where((x, y, z) -> y > 53.6f || z < -0.2f && y > down), hair);
            if (cut.equals("bun")) {
                q.put(ball(0, 54.6f, -3.8f, 1.9f), hair);
            } else if (cut.equals("braid")) {
                float px = 0;
                for (int i = 1; i < 6; i++) {
                    float x = 0.6f * (float) Math.sin(i);
                    q.put(rod(px, 49 - (i - 1) * 2.4f, -3.6f, x, 49 - i * 2.4f, -3.8f, 1.3f), hair);
                    px = x;
                }
            }
        }
        if (beard >= 0) {
            float l = beardLong / 2;
            q.put(egg(0, 48.6f - l, 1.6f, 3.2f, 3.2f + l, 3.2f).where((x, y, z) -> z > 1 && y < 50.6f), beard);
        }
        if (goggles) {
            for (int s = -1; s <= 1; s += 2) {
                q.put(rod(s * 1.45f, 52.2f, 4, s * 1.45f, 52.2f, 4.9f, 1.3f), BRASS);
                q.put(rod(s * 1.45f, 52.2f, 4.4f, s * 1.45f, 52.2f, 5.3f, 0.8f), 0xa9e7ee);
            }
        }
        if (hat == null) {
            return;
        }
        int c = hatColour;
        switch (hat) {
            case "flat" -> {
                q.put(egg(0, 53.2f, 0.4f, 3.9f, 2.7f, 4.1f).where((x, y, z) -> y >= 53), c);
                q.put(egg(0, 53.4f, 3.8f, 2.9f, 0.55f, 1.9f), c);
            }
            case "wide" -> {
                q.put(disc(0, 0.3f, 7.4f, 53.4f, 54.4f), c);
                q.put(rod(0, 54.6f, 0.3f, 0, 57.2f, 0.2f, 3.6f, 3), c);
                q.put(disc(0, 0.3f, 3.9f, 54.4f, 55.3f), LEATHER);
            }
            case "iron" -> {
                q.put(egg(0, 53, 0.4f, 4.3f, 4.6f, 4.5f).where((x, y, z) -> y >= 53.3f || y > 49 && z < 0.4f), (x, y, z) -> Math.abs(x) < 0.6f && y > 54 ? trim : c);
                q.put(disc(0, 0.4f, 5.6f, 53.3f, 54.2f), trim);
            }
            case "tri" -> {
                q.put(egg(0, 55, 0.3f, 6.4f, 3, 6.2f).shell(0.7f).where((x, y, z) -> y < 56.4f && y > 53.8f), c);
                q.put(rod(0, 54.5f, 0.3f, 0, 56.4f, 0.3f, 3.7f), c);
            }
            case "kerchief" -> {
                q.put(egg(0, 52.4f, 0.3f, 4.1f, 4.6f, 4.3f).where((x, y, z) -> y > 53.2f || z < -1.4f && y > 48.6f), c);
                q.put(rod(0, 49.6f, -4, 0, 47, -5, 1.1f, 0.6f), c);
            }
            case "woolly" -> {
                q.put(egg(0, 53.2f, 0.4f, 4.1f, 4.4f, 4.3f).where((x, y, z) -> y >= 53), c);
                q.put(ball(0, 58, 0, 1.2f), c);
            }
            default -> q.put(egg(0, 52.3f, 0.1f, 4.4f, 5.1f, 4.6f).shell(0.7f)
                    .where((x, y, z) -> !(z > 1.2f && x / 3.1f * (x / 3.1f) + (y - 51.4f) / 3.6f * ((y - 51.4f) / 3.6f) < 1)), c);
        }
    }

    // ------------------------------------------------------------------ what they hold

    private void crate(float x, float y, float z, float hx, float hy, float hz) {
        q.put(box(x - hx, y - hy, z - hz, x + hx, y + hy, z + hz), (px, py, pz) -> {
            int edges = (Math.abs(px - x) > hx - 1.1f ? 1 : 0) + (Math.abs(py - y) > hy - 1.1f ? 1 : 0) + (Math.abs(pz - z) > hz - 1.1f ? 1 : 0);
            return edges > 1 ? TIMBER : Sculpt.hash((int) Math.floor(py / 2.2f), 1, 1) < 0.5f ? PLANK : 0x84603a;
        });
    }

    /** Something brought up: no two people carry the same. */
    private void find(float x, float y, float z, int which) {
        int shine = new int[]{0x5ff0dc, 0xff9e4a, 0xb48cf2, 0x9ef7ff}[which & 3];
        q.put(ball(x, y, z, 1.9f), glow(shine, 0.9f));
        for (int k = 0; k < 4; k++) {
            float a = k * 1.6f + which;
            q.put(rod(x + (float) Math.cos(a) * 2, y - 2, z + (float) Math.sin(a) * 2, x + (float) Math.cos(a + 1) * 1.6f, y + 2.6f,
                    z + (float) Math.sin(a + 1) * 1.6f, 0.55f), which % 2 == 0 ? BONE : 0x2b2633);
        }
    }

    /** A bow by its grip, standing across the forearm, the string towards the elbow. */
    private void bow(float x, float y, float z) {
        for (int s = -1; s <= 1; s += 2) {
            q.put(rod(x, y, z, x, y + s * 9, z - 1.6f, 0.8f, 0.6f), WOOD);
            q.put(rod(x, y + s * 9, z - 1.6f, x, y + s * 15, z - 5, 0.6f, 0.4f), WOOD);
            q.put(rod(x, y, z - 5.4f, x, y + s * 15, z - 5, 0.3f), WHITE);
        }
        q.put(rod(x, y - 1.6f, z, x, y + 1.6f, z, 1), LEATHER);
    }

    private void held(Held h) {
        float hx = 9.3f * wide;
        switch (h) {
            case HAMMER -> {
                q.put(rod(-hx, 24.2f, -1, -hx, 24.2f, 12, 0.7f), WOOD);
                q.put(box(-hx - 1.5f, 20.6f, 10.4f, -hx + 1.5f, 27.6f, 13.6f), IRON);
            }
            case MUG -> {
                q.put(disc(-hx, 4.6f, 1.6f, 22.4f, 26.2f), PLANK);
                q.put(disc(-hx, 4.6f, 1.2f, 25.6f, 26.4f), WHITE);
            }
            case QUILL -> q.put(rod(-hx + 1, 22, 4, -hx - 1.6f, 27.6f, 3, 0.4f), WHITE);
            case SPOON -> {
                q.put(rod(-hx, 23, 1, -hx, 21, 12, 0.5f), WOOD);
                q.put(egg(-hx, 20.7f, 13, 1.2f, 0.8f, 1.7f), WOOD);
            }
            case TONGS -> {
                for (int s = -1; s <= 1; s += 2) {
                    q.put(rod(hx + s * 0.6f, 24.2f, 1, hx + s * 0.4f, 24.2f, 13, 0.45f), IRON);
                }
                q.put(box(hx - 1, 23.2f, 12.6f, hx + 1, 25.2f, 17), glow(0xff8a2c, 1));
            }
            case LEDGER -> {
                q.put(box(hx - 7, 22.6f, 1.6f, hx + 1.4f, 23.4f, 12), LEATHER);
                q.put(box(hx - 6.6f, 23.4f, 2.2f, hx + 1, 24.2f, 11.4f), (x, y, z) ->
                        (int) Math.floor(z * 1.2f) % 2 == 0 && Sculpt.hash((int) Math.floor(x), (int) Math.floor(z * 1.2f), 3) < 0.6f ? 0x8d8a85 : CREAM);
            }
            case FISH -> {
                for (int i = 0; i < 3; i++) {
                    q.put(egg(hx - 1.6f + i * 1.6f, 17.6f - i, 2, 0.9f, 5, 1.9f), i % 2 == 0 ? FISH : GREY);
                    q.put(rod(hx - 1.6f + i * 1.6f, 12.6f - i, 2, hx - 1.6f + i * 1.6f, 10.6f - i, 2, 1.3f, 0.6f), GREY);
                }
            }
            case STAFF -> {
                q.put(rod(hx + 0.6f, 24, -23, hx + 0.6f, 24, 30, 0.7f), WOOD);
                q.put(rod(hx + 0.6f, 24, 30, hx + 0.6f, 21, 33, 0.7f), WOOD);
                q.put(rod(hx + 0.6f, 21, 33, hx + 0.6f, 17.6f, 31, 0.6f), WOOD);
            }
            case TAPER -> {
                q.put(rod(hx + 0.6f, 24, -20, hx + 0.6f, 24, 46, 0.6f), WOOD);
                q.put(rod(hx + 0.6f, 24, 46, hx + 0.6f, 24, 49, 0.9f), IRON);
                q.put(egg(hx + 0.6f, 24, 51, 1.1f, 1.1f, 2.2f), glow(0xffb457, 1));
            }
            case SPEAR -> {
                q.put(rod(hx + 0.6f, 24, -23, hx + 0.6f, 24, 36, 0.7f), WOOD);
                q.put(rod(hx + 0.6f, 24, 34, hx + 0.6f, 24, 36.4f, 1.1f), GOLD2);
                q.put(egg(hx + 0.6f, 24, 41, 0.5f, 1.9f, 5.4f), 0xaeb4ba);
            }
            case CRATE -> crate(0, 34, 12, 7, 5, 5);
            case CHEST -> {
                // Open, with what came up out of the pit on straw.
                crate(0, 33, 12, 7, 4, 5);
                q.put(box(-5.8f, 36, 8, 5.8f, 37.4f, 16), THATCH);
                find(-3, 38.6f, 12.6f, 0);
                find(3, 38.4f, 11.4f, 1);
            }
            case BOARDS -> {
                for (int k = 0; k < 3; k++) {
                    q.put(box(-8.6f + k * 0.4f, 46.4f + k * 1.3f, -22, -3.4f + k * 0.4f, 47.4f + k * 1.3f, 24), k == 1 ? 0x84603a : PLANK);
                }
            }
            case LOG -> {
                q.put(rod(-6.6f, 48.6f, -20, -6.6f, 48, 24, 3.2f), TIMBER);
                q.put(rod(-6.6f, 48.6f, -20.6f, -6.6f, 48.6f, -20, 2.5f), PLANK);
                q.put(rod(-6.6f, 48, 24, -6.6f, 48, 24.6f, 2.5f), PLANK);
            }
            case SACK -> {
                q.put(egg(-6, 46.6f, -1.4f, 4.2f, 3.6f, 8), CANVAS);
                q.put(rod(-6, 46, 6, -6, 46, 8.4f, 1.6f, 2.2f), CANVAS);
                q.put(rod(-7.4f, 46.4f, 6.4f, -4.6f, 46.4f, 6.4f, 1.3f), ROPE);
            }
            case TRAY -> {
                q.put(disc(0, 12, 7.4f, 34.4f, 35.4f), GOLD);
                q.put(disc(0, 12, 6.6f, 35.4f, 36), MAROON);
                find(-2.4f, 38, 12.4f, skin >> 4);
                find(3, 38, 10.6f, (skin >> 4) + 1);
            }
            case FIND -> find(0, 35, 11, top >> 3);
            case BASKET -> {
                q.put(new Form((x, y, z) -> (float) Math.hypot(x / 7.4f, (z - 11.6f) / 5) - 0.82f - (y - 28) * 0.02f, -8, 28, 5, 8, 35, 18),
                        (x, y, z) -> (Math.floorMod((int) Math.floor(y), 2) + Math.floorMod((int) Math.floor(x + z), 2)) % 2 == 0 ? THATCH : HIDE);
                for (int k = 0; k < 7; k++) {
                    q.put(ball(-4.6f + k * 1.5f, 35.4f, 10.4f + k % 3 * 1.4f, 1.7f), k % 3 == 0 ? RED : k % 3 == 1 ? OCHRE : GREEN);
                }
            }
            case LOAF -> {
                q.put(box(-8, 32.6f, 6, 8, 33.6f, 17), PLANK);
                for (int k = 0; k < 5; k++) {
                    q.put(egg(-5.8f + k * 2.9f, 34.6f, 11.5f, 1.4f, 1.5f, 4), k % 2 == 0 ? 0xc98f4a : 0xb57a3a);
                }
            }
            case BOOK -> {
                q.put(box(-6, 34, 8.6f, 6, 34.8f, 17), LEATHER);
                q.put(box(-5.4f, 34.8f, 9.2f, 5.4f, 35.8f, 16.4f), CREAM);
                q.put(box(-0.3f, 34.8f, 9, 0.3f, 36.2f, 16.6f), LEATHER2);
            }
            case PACK -> {
                // A frame taller than its bearer's head, stacked and roped.
                for (int s = -1; s <= 1; s += 2) {
                    q.put(rod(s * 5.4f, 27, -5.4f, s * 5.4f, 60, -6.4f, 0.7f), WOOD);
                    q.put(rod(s * 3.6f, 44.6f, 3.4f, s * 4.2f, 33, 4.6f, 0.8f), LEATHER);
                    q.put(rod(s * 3.6f, 44.6f, 3.4f, s * 4, 46, -4, 0.8f), LEATHER);
                }
                crate(0, 34, -10.4f, 6.4f, 5, 4.2f);
                q.put(egg(0, 43.4f, -10, 6.6f, 4.4f, 4.4f), CANVAS);
                q.put(rod(-5.6f, 50.6f, -10, 5.6f, 50.6f, -10, 3), 0x9b5b3b);
                for (int s = -1; s <= 1; s += 2) {
                    q.put(rod(s * 3.4f, 50.6f, -10, s * 3.5f, 50.6f, -10, 3.4f), ROPE);
                    q.put(rod(s * 6.2f, 29.4f, -14, s * 6.2f, 52, -11, 0.5f), ROPE);
                }
            }
            case YOKE -> {
                q.put(rod(-17, 46.4f, -2.6f, 17, 46.4f, -2.6f, 1.1f), WOOD);
                for (int side = -1; side <= 1; side += 2) {
                    int s = side;
                    q.put(rod(s * 16, 46, -2.6f, s * 16, 24, -2.6f, 0.4f), ROPE);
                    q.put(new Form((x, y, z) -> (float) Math.hypot(x - s * 16, z + 2.6f) - 3 - (y - 14) * 0.08f, s * 16 - 5, 13, -8, s * 16 + 5, 22, 3),
                            (x, y, z) -> y > 20.8f && Math.hypot(x - s * 16, z + 2.6f) < 2.8f ? 0x3f7fa8 : Math.abs(y - 16) < 0.6f ? IRON : PLANK);
                }
            }
            case PAILS -> {
                q.put(rod(-17, 46.4f, -2.6f, 17, 46.4f, -2.6f, 1.1f), WOOD);
                for (int side = -1; side <= 1; side += 2) {
                    int s = side;
                    q.put(rod(s * 16, 46, -2.6f, s * 16, 24, -2.6f, 0.4f), ROPE);
                    q.put(new Form((x, y, z) -> Math.max((float) Math.hypot(x - s * 16, z + 2.6f) - 3 - (y - 14) * 0.08f, y > 15 ? 2.2f - (float) Math.hypot(x - s * 16, z + 2.6f) : -1),
                            s * 16 - 5, 13, -8, s * 16 + 5, 22, 3), (x, y, z) -> Math.abs(y - 16) < 0.6f ? IRON : PLANK);
                }
            }
            case CATCH, MEAT -> {
                q.put(new Form((x, y, z) -> (float) Math.hypot(x / 7.6f, (z - 11.6f) / 5) - 0.84f - (y - 28) * 0.02f, -8, 28, 5, 8, 34, 18),
                        (x, y, z) -> (Math.floorMod((int) Math.floor(y), 2) + Math.floorMod((int) Math.floor(x + z), 2)) % 2 == 0 ? HIDE : LEATHER2);
                for (int k = 0; k < 6; k++) {
                    float x = -4.8f + k * 1.9f;
                    if (h == Held.CATCH) {
                        q.put(egg(x, 34.8f + k % 2, 11.6f, 1.1f, 1.2f, 4.6f), k % 3 == 1 ? GREY : FISH);
                        q.put(rod(x, 35 + k % 2, 15.6f, x, 35.6f + k % 2, 17.6f, 0.4f, 1.2f), GREY);
                    } else {
                        q.put(egg(x, 34.8f + k % 2 * 0.8f, 10.4f + k % 3, 2, 1.6f, 2.6f), k % 3 == 1 ? 0xd9b9a0 : 0x9c3f3a);
                    }
                }
            }
            case FLOUR -> {
                q.put(egg(-6, 46.6f, -1.4f, 4.2f, 3.6f, 8), WHITE);
                q.put(rod(-6, 46, 6, -6, 46, 8.4f, 1.6f, 2.2f), WHITE);
                q.put(rod(-7.4f, 46.4f, 6.4f, -4.6f, 46.4f, 6.4f, 1.3f), RED);
            }
            case GAME -> {
                // A wild goat across the shoulders, its feet tied in front, and the bow slung behind it.
                q.put(rod(-9, 46.6f, -4.2f, 9, 46.6f, -4.2f, 3.6f, 3.2f), 0x8a7458);
                q.put(rod(9, 46.4f, -3.6f, 13, 43, -1, 2, 1.7f), 0x7a654a);
                q.put(rod(12.4f, 44, -1, 14, 47.6f, -4, 0.7f, 0.4f), BONE);
                for (int s = -1; s <= 1; s += 2) {
                    q.put(rod(s * 7, 45.4f, -2, s * 3.4f, 40, 5.4f, 0.9f, 0.7f), 0x6a573f);
                    q.put(rod(s * 9, 45.4f, -3, s * 3, 39.4f, 5.8f, 0.9f, 0.7f), 0x6a573f);
                }
                q.put(ball(0, 39.6f, 5.8f, 1.2f), ROPE);
                bow(-3, 40, -8.6f);
            }
            case HIDE -> {
                q.put(rod(-10, 33, 11, 10, 33, 11, 3.2f), (x, y, z) -> Sculpt.noise(x * 0.5f, y * 0.5f, z * 0.5f) > 0.55f ? CREAM : 0x8a6d4c);
                q.put(rod(-4, 33, 11, -3, 33, 11, 3.6f), ROPE);
                q.put(rod(3, 33, 11, 4, 33, 11, 3.6f), ROPE);
            }
            case SHEAF -> {
                // Tied in the middle, the ears up over the shoulder.
                q.put(rod(-5.6f, 34, 6, -7.6f, 58, -4, 3, 1.8f), THATCH);
                q.put(rod(-7.4f, 55, -3, -8.4f, 64, -7, 2.6f, 3.8f), (x, y, z) -> Sculpt.hash((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)) < 0.4f ? THATCH : 0xd2b04c);
                q.put(rod(-6.3f, 43, 2.2f, -6.6f, 45, 1.4f, 3), LEATHER2);
            }
            case STONE -> q.put(box(-5.6f, 28.6f, 6.4f, 5.6f, 36.4f, 15.6f), (x, y, z) -> Sculpt.noise(x * 0.4f, y * 0.4f, z * 0.4f) > 0.5f ? 0x8b8984 : 0x77746e);
            case CASE -> {
                q.put(box(-7, 29, 7, 7, 38.6f, 17), (x, y, z) -> Math.abs(Math.abs(x) - 4.4f) < 0.9f || y < 30 || y > 37.6f || Math.abs(y - 35) < 0.5f ? IRON : 0x5a2f2a);
                q.put(box(-1.4f, 33.4f, 16.6f, 1.4f, 36.4f, 18), GOLD);
            }
            case KEG -> {
                q.put(rod(-6.4f, 34, 11.6f, 6.4f, 34, 11.6f, 5), (x, y, z) -> Math.abs(Math.abs(x) - 4.4f) < 0.8f ? IRON : Sculpt.hash((int) Math.floor(y * 0.7f), (int) Math.floor(z * 0.7f), 2) < 0.5f ? PLANK : WOOD);
                q.put(rod(0, 38.6f, 11.6f, 0, 39.8f, 11.6f, 1), TIMBER);
            }
            case CLOTH -> {
                int[] dyes = {RED, 0x3f6f9a, OCHRE};
                for (int k = 0; k < 3; k++) {
                    q.put(rod(-9 + k, 30.4f + (k == 2 ? 4 : 0), k == 1 ? 14 : 9 + k, 9 - k, 30.4f + (k == 2 ? 4 : 0), k == 1 ? 14 : 9 + k, 2.4f), dyes[(k + top) % 3]);
                }
            }
            case BARS -> {
                for (int k = 0; k < 4; k++) {
                    q.put(box(-9.4f + k % 2 * 1.6f, 47 + k / 2 * 1.6f, -16 + k, -7.8f + k % 2 * 1.6f, 48.4f + k / 2 * 1.6f, 17 - k), k == 2 ? 0x8a8f96 : IRON);
                }
                q.put(box(-9.8f, 46.6f, 5, -5.8f, 50.4f, 6.4f), ROPE);
            }
            case COIL -> {
                // Over the shoulder and across the chest.
                q.put(new Form((x, y, z) -> {
                    float a = (x * 0.8f + (y - 37) * 0.6f);
                    float b = (-x * 0.6f + (y - 37) * 0.8f);
                    return (float) Math.hypot(Math.hypot(a / 0.92f, b * 0.78f) - 10, (Math.abs(z) - 5) * 0.8f) - 1.7f;
                }, -14, 22, -8, 14, 52, 8), (x, y, z) -> Math.floorMod((int) Math.floor(x + y * 1.3f), 3) == 0 ? LEATHER2 : ROPE);
            }
            case SICKLE -> {
                q.put(rod(-hx, 24.2f, 1, -hx, 24.2f, 6, 0.8f), WOOD);
                for (int k = 0; k < 7; k++) {
                    double a = -0.6 + k * 0.42;
                    double b = a + 0.42;
                    q.put(rod(-hx + 5 - 5 * (float) Math.cos(a), 24.2f, 8.4f + 5 * (float) Math.sin(a), -hx + 5 - 5 * (float) Math.cos(b), 24.2f, 8.4f + 5 * (float) Math.sin(b), 0.6f), IRON);
                }
            }
            case CLEAVER -> {
                q.put(rod(-hx, 24.2f, 1, -hx, 24.2f, 5, 0.8f), WOOD);
                q.put(box(-hx - 0.5f, 21.6f, 5, -hx + 0.5f, 25.4f, 11.4f), 0x9aa0a6);
            }
            case PAIL -> {
                q.put(new Form((x, y, z) -> (float) Math.hypot(x + hx, z - 1.6f) - 2.8f - (y - 13) * 0.09f, -hx - 5, 12.6f, -4, -hx + 5, 19.4f, 7),
                        (x, y, z) -> y > 18.2f && Math.hypot(x + hx, z - 1.6f) < 2.6f ? WHITE : Math.abs(y - 15) < 0.6f ? IRON : PLANK);
                for (int s = -1; s <= 1; s += 2) {
                    q.put(rod(-hx, 23.4f, 1.6f, -hx, 19, 1.6f + s * 3.2f, 0.4f), IRON);
                }
            }
            case BOW -> {
                bow(hx, 24.2f, 1.8f);
                q.put(rod(hx, 24.2f, -10, hx, 24.2f, 6, 0.35f), WOOD);
                q.put(rod(hx, 24.2f, 6, hx, 24.2f, 8, 0.7f, 0.2f), IRON);
            }
            case FLAIL -> {
                q.put(rod(0, -26, 0, 0, 12, 0, 0.7f), WOOD);
                q.put(rod(0, 12, 0, 0, 14, 1.6f, 0.5f), LEATHER);
                q.put(rod(0, 14, 1.6f, 0, 12, 14, 1.2f), TIMBER);
            }
            case NET -> {
                q.put(egg(-7.4f, 44, -3, 4.4f, 6.6f, 5), (x, y, z) -> {
                    int a = Math.floorMod(Math.round(x * 1.5f + y * 1.5f), 3);
                    int b = Math.floorMod(Math.round(z * 1.5f - y * 1.5f), 3);
                    return a == 0 || b == 0 ? ROPE : 0x6d5a43;
                });
                for (int k = 0; k < 4; k++) {
                    q.put(ball(-10.4f + k * 0.6f, 40 + k * 2.6f, 0.6f - k, 1), 0xa07a52);
                }
            }
            // Between the hands: up is from the lower hand to the upper one, which is at 0.
            case BROOM -> {
                q.put(rod(0, -34, 0, 0, 5, 0, 0.6f), WOOD);
                q.put(rod(0, -34, 0, 0, -40, 0, 1.6f, 3), THATCH);
                q.put(rod(-1, -34, 0, 1, -34, 0, 1.4f), ROPE);
            }
            case HOE -> {
                q.put(rod(0, -34, 0, 0, 6, 0, 0.6f), WOOD);
                q.put(box(-2.4f, -36, 0, 2.4f, -34.8f, 6), IRON);
            }
            case ROD -> {
                q.put(rod(0, -10, 0, 0, 66, 0, 0.7f, 0.4f), WOOD);
                q.put(rod(0, 66, 0, 0, 20, 40, 0.3f), WHITE);
                q.put(ball(0, 20, 40, 1), RED);
            }
            case SAW -> {
                q.put(box(-0.5f, -12, -5, 0.5f, 30, 0), IRON);
                q.put(rod(0, -12, -2, 0, -12, 3, 0.8f), WOOD);
                q.put(rod(0, 0, -2, 0, 0, 3, 0.8f), WOOD);
            }
            case PICK -> {
                q.put(rod(0, -20, 0, 0, 14, 0, 0.7f), WOOD);
                q.put(rod(0, 14, -8, 0, 16, 0, 0.6f, 1.3f), IRON);
                q.put(rod(0, 16, 0, 0, 14, 8, 1.3f, 0.6f), IRON);
            }
            case AXE -> {
                q.put(rod(0, -14, 0, 0, 12, 0, 0.7f), WOOD);
                q.put(box(-0.7f, 7.6f, -1, 0.7f, 11.6f, 3), IRON);
                q.put(box(-0.5f, 6.8f, 3, 0.5f, 12.4f, 5.4f), GREY);
            }
            case WARES -> {
                // As far out as their left hand holds it, and what hangs on the lining.
                q.put(Sculpt.field(5.2f, 8, 1.4f, 18, 42, 6.6f, (x, y, z) -> x < 5.6f + Math.min(11.6f, (42 - y) * 0.95f + 3) && Math.abs(z - (2.2f + (x - 5) * 0.2f)) < 0.85f),
                        (x, y, z) -> z > 2.4f + (x - 5) * 0.2f ? MAROON : coat);
                float[][] at = {{8.6f, 31, 4.4f}, {12.4f, 27, 5}, {8.8f, 22.6f, 4.4f}, {13, 18.4f, 5}, {9.4f, 14.4f, 4.6f}};
                int[] what = {GOLD, glow(0xe0525c, 0.7f), glow(0x9fd8ff, 0.7f), PURPLE, glow(0xfff0b8, 0.9f)};
                for (int i = 0; i < at.length; i++) {
                    float[] p = at[i];
                    q.put(rod(p[0], p[1] + 2.8f, p[2], p[0], p[1], p[2], 0.35f), ROPE);
                    q.put(i % 2 == 1 ? ball(p[0], p[1], p[2], 1.35f) : egg(p[0], p[1], p[2], 1, 1.8f, 1), what[i]);
                }
            }
            case LIDDED -> {
                float x0 = 11;
                float x1 = 27;
                q.put(box(x0, 0, -1, x1, 14, 14).where((x, y, z) -> x < x0 + 1.6f || x > x1 - 1.6f || z < 0.6f || z > 12.4f || y < 1.6f),
                        (x, y, z) -> (x < x0 + 1.6f || x > x1 - 1.6f) && (z < 0.6f || z > 12.4f) ? TIMBER : Math.floorMod((int) (y / 3), 2) == 0 ? PLANK : WOOD);
                q.put(box(x0 + 1.6f, 1.6f, 0.6f, x1 - 1.6f, 8, 12.4f), (x, y, z) -> Sculpt.noise(x * 0.8f, y * 0.8f, z * 0.8f) > 0.5f ? THATCH : ROPE);
                q.put(egg(19, 10, 6.6f, 3.2f, 3.4f, 2.8f), PURPLE);
                q.put(ball(19, 12.6f, 7.4f, 1.6f), glow(0xffe9a8, 1));
                q.put(Sculpt.field(x0 - 1, 13, -3, x1 + 1, 25, 15, (x, y, z) -> Math.abs(y - 14.6f - (14 - z) * 0.62f) < 0.9f), (x, y, z) -> Math.floorMod((int) (x / 4), 3) == 0 ? PLANK : WOOD);
            }
            case PADDLE -> {
                q.put(rod(0, -26, 0, 0, 8, 0, 0.7f), WOOD);
                q.put(egg(0, -30, 0, 2.6f, 7, 0.8f), PLANK);
            }
        }
    }
}
