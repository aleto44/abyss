package com.example.abyss.life;

import com.example.abyss.life.Relics.Held;
import com.example.abyss.life.Things.Grip;

import static com.example.abyss.life.Relics.HALF;
import static com.example.abyss.life.Relics.band;
import static com.example.abyss.life.Relics.path;
import static com.example.abyss.life.Relics.wood;
import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/**
 * The later weapons. What is long and even lies along z with its edge down, as the guard's sword does; what has a head stands up with that towards +z, as an axe
 * does. The fist is at the joint.
 */
final class RelicsArms {

    static final int SILVER = Clothes.SILVER, PLATE = 0x7b8288, PLATE2 = 0x656b71, GILT = Clothes.GILT, DARK = 0x17130f, BONE2 = 0xd8ccb0, HOT = glow(0xffb347, 1),
            CRACK = glow(0xff8a2c, 1),
            TEAL = glow(0x5ff0dc, 0.8f), HAIR = glow(0xc4ecf4, 0.6f), GLINT = glow(0xffffff, 1), WHITEHOT = glow(0xfff6ea, 1), RAY = glow(0xffe9a8, 1),
                    RED = glow(0xff4d63, 1),
            HELMDARK = 0x25241f, CORD = 0x7e2430, THREAD = 0xefe3bd, THREAD2 = 0xcdb988;

    private RelicsArms() {
    }

    // ------------------------------------------------------------------ The Thin Edge

    /** In its sheath: only a hair of it shows, at the mouth. */
    static Held sheathed(Sculpt q) {
        hilt(q);
        q.put(field(0, -2, 3, 2 * HALF, 2, 4.6f, (x, y, z) -> true), HAIR);
        q.put(field(-1, -2.4f, 4, 1.7f, 2.4f, 27, (x, y, z) -> Math.abs(y) < 2.1f - Math.max(0, z - 23) * 0.28f
                && Math.abs(x - HALF) < (Math.abs(y) < 1.4f ? 1.2f : 0.5f)),
                (x, y, z) -> z < 5.4f || z > 24.6f ? SILVER : Math.abs(y) < 0.4f && Math.floorMod((int) Math.floor(z * 1.5f), 3) != 0 && x < HALF * 3
                        && Math.abs(x - HALF) > 1 ? Look.CREAM
                        : noise(x, y * 0.6f, z * 0.3f) > 0.55f ? Look.LEATHER2 : Look.LEATHER);
        q.put(rod(HALF, 2.2f, 7.4f, HALF, 2.2f, 9, 0.7f), Look.BRASS); // where it hangs from
        return new Held(Grip.HAFT, false);
    }

    /** Bare: it has no thickness, and what there is to see of it is the light along its edges. */
    static Held bare(Sculpt q) {
        hilt(q);
        q.put(field(0, -2, 3, 2 * HALF, 2, 27.4f, (x, y, z) -> {
            float wide = 1.4f - Math.max(0, z - 22) * 0.27f;
            int along = Math.round(z / (2 * HALF));
            if (Math.abs(y + 0.1f) > Math.max(0.5f, wide)) {
                return false;
            }
            // The edge is all but whole, its back comes and goes, and between them there is as good as nothing.
            float there = y < -wide + 2 * HALF ? 0.95f : y > wide - 2 * HALF ? noise(z * 1.5f, 3, 1) > 0.36f + z * 0.008f ? 0.95f : 0.1f : 0.07f;
            return hash(along, Math.round(y / (2 * HALF)), 3) < there;
        }), (x, y, z) -> noise(z * 0.4f, y * 0.4f, 9) > 0.56f ? GLINT : HAIR);
        return new Held(Grip.HAFT, false);
    }

    private static void hilt(Sculpt q) {
        q.joint(HALF, 0, 0);
        q.put(rod(HALF, 0, -2.9f, HALF, 0, 2.2f, 0.95f), (x, y, z) -> band(z));
        q.put(ball(HALF, 0, -4.1f, 1.3f), TEAL);
        q.put(rod(HALF, -3.1f, 2.7f, HALF, 3.1f, 2.7f, 0.72f), SILVER);
    }

    // ------------------------------------------------------------------ blades

    /** One of the Hound Knives: broad, with a brass boss before the grip. */
    static Held hound(Sculpt q) {
        q.joint(0, 0, 0);
        q.put(field(-0.6f, -2.1f, 1.4f, 0.6f, 2.1f, 12.2f, (x, y, z) -> Math.abs(y) < 2.05f * (z > 8 ? (12.4f - z) / 4.4f : 1)), (x, y, z) -> y < -0.4f ? SILVER : PLATE);
        q.put(rod(0, 0, -4.4f, 0, 0, 1, 1, 0.85f), (x, y, z) -> noise(x * 2, y * 2, z * 2) > 0.5f ? Look.LEATHER : Look.LEATHER2);
        q.put(ball(0, 0, 1.4f, 1.5f), Look.BRASS);
        q.put(ball(0, 0, -4.9f, 1.1f), Look.BRASS);
        return new Held(Grip.HAFT, false);
    }

    /** The Standing Cut: dark, with an edge on either side as red as what it leaves behind. */
    static Held standing(Sculpt q) {
        q.joint(0, 0, 0);
        q.put(rod(0, 0, -3.4f, 0, 0, 2.6f, 0.9f), (x, y, z) -> band(z));
        q.put(ball(0, 0, -4.2f, 1.2f), GILT);
        q.put(field(-1, -3.7f, 2.6f, 1, 3.7f, 4, (x, y, z) -> Math.abs(y) < 3.6f), GILT);
        q.put(field(-0.6f, -2.1f, 4, 0.6f, 2.1f, 28, (x, y, z) -> Math.abs(y) < 2.05f - Math.max(0, z - 23) * 0.36f),
                (x, y, z) -> Math.abs(y) > 1.35f - Math.max(0, z - 23) * 0.36f ? RED : HELMDARK);
        return new Held(Grip.HAFT, false);
    }

    /** First Light without its light: a handle that opens like a flower. */
    static Held firstLight(Sculpt q) {
        q.joint(0, 0, 0);
        q.put(rod(0, 0, -3.8f, 0, 0, 2.4f, 1.05f), (x, y, z) -> band(z));
        q.put(field(-1.6f, -1.6f, -5.6f, 1.6f, 1.6f, -4, (x, y, z) -> Math.hypot(x, y) < 1.4), GILT);
        q.put(field(-2, -2, 2.2f, 2, 2, 4.8f, (x, y, z) -> Math.hypot(x, y) < 2 - Math.abs(z - 3.4f) * 0.45), GILT);
        for (int i = 0; i < 6; i++) {
            float c = (float) Math.cos(i * 1.047f);
            float n = (float) Math.sin(i * 1.047f);
            q.put(rod(c * 1.4f, n * 1.4f, 4.2f, c * 2.8f, n * 2.8f, 7.4f, 0.65f, 0.35f), Look.GOLD);
        }
        q.put(egg(0, 0, 5, 0.9f, 0.9f, 0.8f), RAY);
        return new Held(Grip.HAFT, false);
    }

    /** A mantis blade: two rows of teeth on a bent bone. */
    static void mantis(Sculpt q) {
        q.joint(0, 0, 0);
        float k = 0.86f;
        q.put(ball(0, 0, 0, 2.1f), CHITIN2);
        q.put(field(-1.2f, -9, 0, 1.2f, 3, 31 * k, (x, y, z) -> {
            float h = z / k;
            float v = -y / k;
            float bend = bend(h);
            float wide = 3 - h * 0.075f;
            return Math.abs(x) < 1.05f - h * 0.018f && v > bend - wide && v < bend + 1.6f - h * 0.03f;
        }), (x, y, z) -> -y / k > bend(z / k) + 0.4f - z / k * 0.03f ? Look.CREAM : z / k > 24 ? BONE2 : noise(z * 0.35f, y * 0.5f, x * 0.5f) > 0.55f ? CHITIN2 : CHITIN);
        for (int i = 0; i < 8; i++) {
            float h = 3 + i * 2.9f;
            float v = bend(h);
            q.put(rod(0, -(v + 1.2f) * k, h * k, 0, -(v + 3.6f - i * 0.16f) * k, (h + 1.2f) * k, 0.7f, 0.35f), Look.CREAM);
        }
    }

    static final int CHITIN = 0x8fa06a, CHITIN2 = 0x6d7d4e;

    private static float bend(float h) {
        return -0.2f + (float) Math.sin(h / 31 * 2.4f) * 4.6f;
    }

    // ------------------------------------------------------------------ the Small Moon

    /** Where the chain is tied, and which way it hangs from there while the haft points up and ahead as it is carried. */
    private static final float TIED = 8.4f;
    private static final float[] PLUMB = {0, -0.9f, -0.436f};
    static final float MOON = 8.6f;

    static Held moon(Sculpt q) {
        haft(q);
        float far = 0;
        for (int i = 0; i < 3; i++) {
            float at = 1.2f + i * 2.3f;
            link(q, 0, PLUMB[1] * at, TIED + PLUMB[2] * at, PLUMB, i % 2 == 0, i % 2 == 0 ? SILVER : Look.IRON);
            far = at + 1.4f;
        }
        moon(q, 0, PLUMB[1] * (far + MOON), TIED + PLUMB[2] * (far + MOON));
        return new Held(Grip.HAFT, false);
    }

    static void haft(Sculpt q) {
        q.joint(0, 0, 0);
        q.put(rod(0, 0, -4.2f, 0, 0, 3.6f, 1.15f), (x, y, z) -> band(z));
        q.put(ball(0, 0, -5, 1.4f), SILVER);
        q.put(rod(0, 0, 4, 0, 0, TIED, 0.9f), SILVER);
        q.put(ball(0, 0, TIED, 1.2f), SILVER);
    }

    /** One link: a ring so long that the next one goes through it, along a way in the plane of y and z, flat in that plane or across it. */
    static void link(Sculpt q, float x0, float y0, float z0, float[] way, boolean flat, int colour) {
        q.put(field(x0 - 2.4f, y0 - 2.4f, z0 - 2.4f, x0 + 2.4f, y0 + 2.4f, z0 + 2.4f, (x, y, z) -> {
            float along = (y - y0) * way[1] + (z - z0) * way[2];
            float aside = (y - y0) * way[2] - (z - z0) * way[1];
            float in = flat ? aside : x - x0;
            float off = flat ? x - x0 : aside;
            double ring = Math.hypot(in, Math.max(0, Math.abs(along) - 0.75)) - 0.95;
            return Math.hypot(ring, off) < 0.52;
        }), colour);
    }

    /** Where its craters are, as directions, and how wide. */
    private static final float[][] CRATERS = {{-0.45f, -0.5f, 0.74f, 0.2f}, {0.5f, 0.25f, 0.83f, 0.13f}, {0.1f, -0.8f, 0.6f, 0.12f}, {0.7f, -0.45f, 0.55f, 0.15f},
            {-0.8f, 0.1f, 0.6f, 0.11f},
            {0.4f, 0.48f, -0.78f, 0.21f}, {-0.56f, 0.2f, -0.8f, 0.13f}, {-0.1f, -0.6f, -0.79f, 0.17f}, {0.91f, -0.1f, -0.4f, 0.14f}, {-0.25f, 0.93f, 0.27f, 0.17f},
                    {-0.93f, -0.3f, -0.22f, 0.18f}, {0.3f, 0.75f, 0.59f, 0.1f}};
    private static final int MOONLIT = glow(0xd9dde2, 0.16f), MOONSEA = glow(0xb4bac3, 0.1f), MOONDARK = 0x8d95a1, MOONGREY = glow(0xa3a9b2, 0.06f);

    /** The moon about a point, with craters that are really hollow. */
    static void moon(Sculpt q, float x0, float y0, float z0) {
        q.put(field(x0 - MOON, y0 - MOON, z0 - MOON, x0 + MOON, y0 + MOON, z0 + MOON, (x, y, z) -> {
            double r = Math.sqrt((x - x0) * (x - x0) + (y - y0) * (y - y0) + (z - z0) * (z - z0));
            return r < MOON - (r > MOON - 1 && crater((x - x0) / MOON, (y - y0) / MOON, (z - z0) / MOON) < 0.62f ? 0.7f : 0);
        }), (x, y, z) -> {
            float a = (x - x0) / MOON;
            float b = (y - y0) / MOON;
            float c = (z - z0) / MOON;
            float in = crater(a, b, c);
            if (in < 1) {
                return in < 0.62f ? MOONSEA : MOONDARK;
            }
            float n = noise(a * 2.1f + 5, b * 2.1f + 2, c * 2.1f + 7);
            return n > 0.6f ? MOONGREY : n > 0.52f || noise(x * 0.9f, y * 0.9f, z * 0.9f) > 0.72f ? MOONSEA : MOONLIT;
        });
    }

    /** How far from the middle of the nearest crater, in widths of that. */
    private static float crater(float a, float b, float c) {
        float least = 9;
        for (float[] p : CRATERS) {
            least = Math.min(least, (float) Math.sqrt((a - p[0]) * (a - p[0]) + (b - p[1]) * (b - p[1]) + (c - p[2]) * (c - p[2])) / p[3]);
        }
        return least;
    }

    // ------------------------------------------------------------------ The Glutton

    private static final int HULL = 0x3a3346, HULL2 = 0x3c3a40, SPIKE = 0x2b2633, GUM = 0xa8434f, TONGUE = 0xc77f86, EYE = glow(0xffe36b, 1);

    /** How large it is after so many meals, against the largest the workshop drew. */
    static float grown(int meals) {
        return 0.42f + 0.066f * Math.clamp(meals, 0, 8);
    }

    /** Which piece of it: all of it as it is held up to be looked at, or what moves by itself. */
    enum Maw {ALL, HAFT, UPPER, LOWER, TONGUE}

    /** Where its jaws hang, up its haft and ahead of that, for one as large as the workshop drew. */
    static final float HINGE_Y = 33.4f;
    static final float HINGE_Z = 2.6f;

    /** Awake: an axe whose edge is a mouth. */
    static Held glutton(Sculpt q, int meals, Maw part) {
        float k = grown(meals);
        float n = (float) Math.sqrt(k);
        if (part == Maw.ALL || part == Maw.HAFT) {
            q.joint(0, meals < 2 ? 2.7f : meals < 4 ? 7.4f : meals < 7 ? 9.9f : 12.9f, 0); // room behind it for the other hand, once it takes two
            q.put(rod(0, 0, 0, 0, 46 * k, 0, 1.4f * n, 1.6f * n), (x, y, z) -> y < 19 * k ? band(y) : wood(x, y, z));
        } else {
            q.joint(0, HINGE_Y * k, HINGE_Z * k);
        }
        float mid = 34;
        if (part != Maw.TONGUE) {
            q.put(field(-3.3f * k, 14 * k, -7 * k, 3.3f * k, 54 * k, 21 * k, (x, y, z) -> {
                float h = z / k;
                float v = y / k - mid;
                if (part == Maw.HAFT ? h > 3.4f : part == Maw.UPPER ? v < -0.6f || h < 1.4f : part == Maw.LOWER && (v > -0.6f || h < 1.4f)) {
                    return false;
                }
                float high = h < 0 ? 6 + h * 0.3f : 6 + h * 0.52f + Math.max(0, h - 15) * 0.4f;
                float thick = (h < 0 ? 3.2f : 3.2f - h * 0.1f) - (part == Maw.HAFT ? 0.3f : 0);
                return Math.abs(v) < high && Math.abs(x) < thick * k && h < 21 - v * v * 0.025f && !(h > 3 && Math.abs(v + 0.6f) < (h - 3) * 0.42f);
            }), (x, y, z) -> z > 3 * k && Math.abs(y / k - mid + 0.6f) < (z / k - 3) * 0.42f + 1.5f / n || part == Maw.HAFT && z > 2.4f * k ? GUM
                    : noise(z * 0.2f, y * 0.2f, x * 0.2f) > 0.6f ? HULL2 : HULL);
        }
        int step = k < 0.62f ? 2 : 1; // small ones have fewer
        for (int i = 0; i < 7; i += step) {
            for (int t = -1; t <= 1; t += 2) {
                if (part != Maw.ALL && part != (t > 0 ? Maw.UPPER : Maw.LOWER)) {
                    continue;
                }
                float h = 7 + i * 2.1f - (t < 0 ? 1.05f * step : 0); // they go in between one another
                float root = mid - 0.6f + t * (h - 3) * 0.42f;
                q.put(rod(0, (root + t * 0.6f) * k, h * k, 0, (root - t * (2.4f + i / step % 2 * 1.1f)) * k, (h - 0.2f) * k, Math.max(0.52f, 1.05f * k), 0.36f),
                        i % 3 == 0 ? Look.BONE : Look.CREAM);
            }
        }
        if (part == Maw.ALL || part == Maw.TONGUE) {
            path(q, new float[][]{{0, (mid - 1) * k, 4 * k}, {0.6f * k, (mid - 1.6f) * k, 11 * k}, {1.6f * k, (mid - 4) * k, 18 * k}, {2 * k, (mid - 9) * k, 21 * k}},
                    Math.max(0.7f, 1.8f * k), Math.max(0.55f, 1.1f * k), TONGUE);
        }
        for (int s = -1; s <= 1 && (part == Maw.ALL || part == Maw.UPPER); s += 2) {
            q.put(ball(s * 2.7f * k, (mid + 5.4f) * k, 4.4f * k, Math.max(1, 1.9f * k)), EYE);
            q.put(egg(s * 4.1f * k, (mid + 5.4f) * k, 5 * k, Math.max(0.8f, 1.1f * k), Math.max(0.7f, 1.3f * k), Math.max(0.36f, 0.6f * k)), DARK);
        }
        for (int i = 0; i < 4 && (part == Maw.ALL || part == Maw.HAFT || part == Maw.UPPER); i++) {
            if (part == Maw.HAFT && i > 1 || part == Maw.UPPER && i < 2) {
                continue;
            }
            q.put(rod(0, (mid + 6 + i * 0.6f) * k, (-5 + i * 3) * k, 0, (mid + 10.4f + i * 0.8f) * k, (-7 + i * 3) * k, Math.max(0.6f, 1.1f * k), 0.35f), SPIKE);
        }
        return new Held(Grip.HAFT, true);
    }

    /** What it has torn out of somebody, about its middle, a block across. */
    static void chunk(Sculpt q) {
        q.put(field(-BLOCK / 2, -BLOCK / 2, -BLOCK / 2, BLOCK / 2, BLOCK / 2, BLOCK / 2, (x, y, z) -> Math.sqrt(x * x + y * y * 1.3f + z * z) < BLOCK * (0.3f + 0.24f * noise(x * 0.16f, y * 0.16f, z * 0.16f + 3))),
                (x, y, z) -> noise(x * 0.15f, y * 0.4f, z * 0.15f) > 0.66f ? Look.BONE : noise(x * 0.2f, y * 0.2f, z * 0.2f) > 0.5f ? Flesh.RED : Flesh.RED2);
    }

    /** A lump that goes down its haft, a block across. */
    static void lump(Sculpt q) {
        q.put(egg(0, 0, 0, BLOCK * 0.42f, BLOCK * 0.5f, BLOCK * 0.42f), (x, y, z) -> noise(x * 0.12f, y * 0.12f, z * 0.12f) > 0.55f ? 0x84603a : Look.PLANK);
    }

    /** Asleep: it has laid its haft round itself like a tail, and its mouth is shut. */
    static Held asleep(Sculpt q) {
        q.joint(0, 1.3f, 0);
        float[][] tail = new float[13][];
        for (int i = 0; i < tail.length; i++) {
            double a = -2.5 + i * 0.41;
            float r = 5.9f + 0.05f * i;
            tail[i] = new float[]{(float) Math.cos(a) * r, 1.1f + (i < 3 ? (3 - i) * 0.5f : 0), (float) Math.sin(a) * r * 0.92f};
        }
        for (int i = 0; i < tail.length - 1; i++) {
            float[] a = tail[i];
            float[] b = tail[i + 1];
            boolean grip = i > 6;
            q.put(rod(a[0], a[1], a[2], b[0], b[1], b[2], grip ? 1.15f : 1), grip ? i % 2 == 0 ? Look.LEATHER : Look.LEATHER2 : i % 3 == 0 ? 0x84603a : Look.PLANK);
        }
        // The head lies on its cheek, the narrow end at the haft.
        q.put(field(-5, 0, -5, 5, 4.6f, 5, (x, y, z) -> {
            float h = x + 4.6f;
            double round = Math.sqrt(Math.clamp(h / 2.4, 0, 1)); // at the back
            return round > 0.45 && Math.abs(z) < (2.3f + h * 0.24f - Math.max(0, h - 7) * 1.1f) * round
                    && y < 4.6f * (0.4 + 0.6 * round) - Math.max(0, h - 4) * 0.2f - Math.abs(z) * 0.22f;
        }), (x, y, z) -> x > 0.4f && Math.abs(z + 0.4f) < 0.5f ? GUM : noise(x * 0.5f, y * 0.5f, z * 0.5f) > 0.6f ? HULL2 : HULL);
        for (int i = 0; i < 4; i++) {
            q.put(rod(1.2f + i * 1.05f, 3.6f - i * 0.2f, -0.9f + i % 2 * 1.2f, 1.2f + i * 1.05f, 3.7f - i * 0.2f, -0.4f + i % 2 * 0.3f, 0.55f, 0.4f), Look.CREAM);
        }
        q.put(rod(-1.9f, 4.2f, 1.5f, -0.4f, 4.1f, 2.1f, 0.42f), DARK); // the eye, shut
        for (int i = 0; i < 4; i++) {
            q.put(rod(-3.6f + i * 1.7f, 2.4f, 2.6f + i * 0.4f, -4.4f + i * 1.7f, 3, 4.4f + i * 0.4f, 0.62f, 0.35f), SPIKE);
        }
        return new Held(Grip.HAFT, false);
    }

    // ------------------------------------------------------------------ The Backbone

    static final int BONES = 10;
    private static final float PITCH = 2.35f;

    static Held backbone(Sculpt q) {
        q.joint(0, 0, 0);
        spineGrip(q, 0);
        q.put(rod(0, 0, 2, 0, 0, 26, 0.6f), CORD);
        for (int i = 0; i < BONES; i++) {
            bone(q, 3.9f + i * PITCH, 0.72f - 0.025f * i, i);
        }
        point(q, 3.4f + BONES * PITCH);
        return new Held(Grip.HAFT, false);
    }

    /** Its grip, with a small skull behind the hand and a hip bone before it. */
    static void spineGrip(Sculpt q, float at) {
        q.put(rod(0, 0, at - 3.6f, 0, 0, at + 1.6f, 1), (x, y, z) -> band(z));
        q.put(egg(0, 0, at - 5.2f, 1.45f, 1.6f, 1.8f), BONE2);
        for (int s = -1; s <= 1; s += 2) {
            q.put(ball(s * 1.3f, 0.4f, at - 5.4f, 0.55f), DARK);
        }
        q.put(field(-1.1f, -3.6f, at + 1.2f, 1.1f, 3.6f, at + 3.4f, (x, y, z) -> Math.abs(y) < 3.5f && z - at - 1.4f < 1.1f + Math.abs(y) * 0.2f
                && z - at - 1.2f > Math.abs(y) * 0.14f), BONE2);
    }

    /** One of its bones about a place along z: a barrel with a waist, a wing to either side and a spine on its back, all swept towards the point. */
    static void bone(Sculpt q, float at, float k, int nr) {
        q.put(field(-2 * k, -2 * k, at - 1.2f * k, 2 * k, 2 * k, at + 1.2f * k, (x, y, z) -> Math.hypot(x, y) < 1.9f * k - (Math.abs(z - at) < 0.6f * k ? 0.45f : 0)),
                (x, y, z) -> noise(z + nr, x * 1.4f, y * 1.4f) > 0.6f ? BONE2 : Look.BONE);
        for (int s = -1; s <= 1; s += 2) {
            q.put(rod(0, s * 1.2f * k, at - 0.2f, 0, s * 4.5f * k, at + 2.4f * k, Math.max(0.6f, 0.95f * k), 0.36f), nr % 2 == 0 ? Look.BONE : Look.CREAM);
        }
        q.put(rod(-k, 0, at, -3.2f * k, 0, at + 1.6f * k, Math.max(0.5f, 0.8f * k), 0.36f), BONE2);
    }

    static void point(Sculpt q, float at) {
        q.put(rod(0, 0, at - 0.6f, 0, 0, at + 6, 1.15f, 0.35f), Look.CREAM);
    }

    // ------------------------------------------------------------------ Give and Take

    /** A harpoon, with its line wound round the end of the shaft. */
    static Held harpoon(Sculpt q) {
        q.joint(0, 0, 0);
        q.put(rod(0, 0, -17, 0, 0, 14, 0.85f), (x, y, z) -> noise(z * 0.3f, x, y) > 0.55f ? 0x84603a : Look.PLANK);
        q.put(rod(0, 0, -3.4f, 0, 0, 3.4f, 1.1f), (x, y, z) -> band(z));
        q.put(rod(0, 0, 13, 0, 0, 16.4f, 1.3f, 1.05f), Look.IRON);
        q.put(field(-0.6f, -2.8f, 16, 0.6f, 2.8f, 27, (x, y, z) -> Math.abs(y) < (z > 21.6f ? (27 - z) * 0.5f : 0.95f + Math.max(0, z - 19.6f) * 0.9f)),
                (x, y, z) -> Math.abs(y) > 1.35f || z > 24.4f ? SILVER : PLATE);
        for (int s = -1; s <= 1; s += 2) {
            q.put(rod(0, s * 2.3f, 21.6f, 0, s * 3.9f, 17.4f, 0.75f, 0.36f), SILVER);
        }
        // Wound so many times round, thicker in the middle; the end is spliced to the shaft behind it.
        q.put(field(-2.3f, -2.3f, -15.2f, 2.3f, 2.3f, -7.6f, (x, y, z) -> Math.hypot(x, y) < 1.35 + 0.85 * Math.sin((z + 15.4) / 8 * Math.PI)), (x, y, z) -> {
            int turn = Math.floorMod((int) Math.floor(z * 1.5f + Math.atan2(y, x) * 0.32f), 9);
            return turn == 0 ? HOT : turn % 2 == 0 ? THREAD : THREAD2;
        });
        path(q, new float[][]{{0, -1.6f, -8.6f}, {0.4f, -2.9f, -11}, {0.6f, -3.4f, -14.2f}, {0.3f, -2.4f, -17}, {0, -0.6f, -17.6f}}, 0.5f, 0.5f, THREAD);
        q.put(rod(0, 0, -17.8f, 0, 0, -16.6f, 1.15f), Look.IRON);
        return new Held(Grip.HAFT, false);
    }

    /** What of the line is still in the hand while the harpoon is out: turns round the fist, and a loop below it. */
    static Held lineEnd(Sculpt q) {
        q.joint(0, 0, 0);
        for (int turn = 0; turn < 3; turn++) {
            hoop(q, 0, 0, -2.2f + turn * 1.7f, 3.5f, 3.3f, 0.9f - 0.7f * turn, turn);
        }
        hoop(q, 0.6f, -5.4f, -2.6f, 2.6f, 4.4f, -0.8f, 3);
        return new Held(Grip.HAFT, false);
    }

    /** A turn of line about a point, so wide and so high, a little askew: it is a hand's work. */
    private static void hoop(Sculpt q, float x, float y, float z, float wide, float high, float askew, int nr) {
        int n = 14;
        for (int i = 0; i < n; i++) {
            double a = i * 2 * Math.PI / n;
            double b = (i + 1) * 2 * Math.PI / n;
            int colour = i == nr * 3 ? HOT : i % 2 == 0 ? THREAD : THREAD2;
            q.put(rod(x + wide * (float) Math.cos(a), y + high * (float) Math.sin(a), z + askew * (float) Math.sin(a + nr), x + wide * (float) Math.cos(b), y + high * (float) Math.sin(b), z + askew * (float) Math.sin(b + nr), 0.6f), colour);
        }
    }

    // ------------------------------------------------------------------ the Crescent

    /** A moon of steel, held by a grip within its thick middle. */
    static Held crescent(Sculpt q) {
        q.joint(HALF, 0, 5.1f);
        q.put(field(-1.4f, -11.4f, -9, 2, 11.4f, 11.4f, (x, y, z) -> {
            double a = Math.hypot(y, z);
            double b = Math.hypot(y, z + 4.75);
            boolean hole = Math.abs(y) < 2.7f && z > 5.8f && z < 8.2f;
            return a < 11.2 && b > 9.3 && !hole && Math.abs(x - HALF) < 0.36 + Math.min(0.7, (11.2 - a) * 0.55);
        }), (x, y, z) -> {
            double a = Math.hypot(y, z);
            return a > 10.45 ? HAIR : a > 9.7 ? SILVER : noise(y * 0.5f, z * 0.5f, 1) > 0.58f ? MOONSEA : MOONDARK;
        });
        q.put(rod(HALF, -2.7f, 5.1f, HALF, 2.7f, 5.1f, 1.1f), (x, y, z) -> band(y));
        for (int s = -1; s <= 1; s += 2) {
            q.put(ball(HALF, s * 3.5f, 5.3f, 1.4f), GILT);
        }
        return new Held(Grip.HAFT, true);
    }

    // ------------------------------------------------------------------ The Grudge

    /** Where on its face the blows it has kept are seen, one after another; and how it is turned there, in radians. */
    static final float[][] DENTS = {{-7.3f, 5.2f, 1}, {6.8f, -5.7f, 2}, {-6.2f, -6.8f, 3}, {7.8f, 3.6f, 4}};
    private static final float SHIELD = 11.6f;

    /** How far forward its boards are, so far from the middle. */
    static float dish(double r) {
        return 5.2f - (float) (r * r) * 0.021f;
    }

    /** A round shield with a scowl, seen from before at +z; the hand is behind it. */
    static Held grudge(Sculpt q) {
        q.joint(0, 0, 0);
        q.put(field(-SHIELD, -SHIELD, 0, SHIELD, SHIELD, 6, (x, y, z) -> {
            double r = Math.hypot(x, y);
            return r < SHIELD && z < dish(r) && z > dish(r) - 1.45f;
        }), (x, y, z) -> Math.hypot(x, y) > SHIELD - 1.5f ? Look.IRON : Math.abs(Math.floorMod((int) Math.floor((x + 40) / (2 * HALF)), 6)) == 0 ? Look.TIMBER
                : noise(x * 1.1f, y * 0.25f, 2) > 0.5f ? 0x84603a : Look.PLANK);
        for (int i = 0; i < 16; i++) {
            float c = (float) Math.cos(i * 0.3927f) * 10.8f;
            float n = (float) Math.sin(i * 0.3927f) * 10.8f;
            q.put(ball(c, n, dish(10.8) + 0.1f, 0.62f), SILVER);
        }
        q.put(egg(0, 0, 4.6f, 6.4f, 7, 2.9f).where((x, y, z) -> z > 3.4f), (x, y, z) -> noise(x * 0.5f, y * 0.5f, z * 0.5f) > 0.62f ? PLATE2 : PLATE);
        for (int s = -1; s <= 1; s += 2) {
            q.put(egg(s * 2.7f, 1.3f, 6.9f, 1.5f, 0.85f, 0.9f), HOT);
            q.put(rod(s * 0.9f, 2, 7.6f, s * 4.7f, 4.1f, 6.3f, 1.05f, 0.8f), PLATE2);
            q.put(ball(s * 2.3f, 1.2f, 7.5f, 0.5f), WHITEHOT);
        }
        q.put(rod(0, 1.6f, 7.4f, 0, -1, 8, 0.8f, 1.1f), PLATE2);
        q.put(field(-3.7f, -5.6f, 5, 3.7f, -2.4f, 7.6f, (x, y, z) -> Math.abs(y + 3.6f + Math.abs(x) * 0.22f) < 0.95f && z < 7.6f - x * x * 0.13f),
                (x, y, z) -> Math.abs(y + 3.6f + Math.abs(x) * 0.22f) < 0.36f
                || Math.floorMod((int) Math.floor(x / (2 * HALF) + 60), 3) == 0 ? DARK : Look.CREAM);
        // What it is held by.
        q.put(rod(0, -3.4f, 0, 0, 3.4f, 0, 0.85f), (x, y, z) -> band(y));
        for (int s = -1; s <= 1; s += 2) {
            q.put(rod(0, s * 3.4f, 0, 0, s * 4.6f, 3.6f, 0.85f), Look.IRON);
        }
        return new Held(Grip.HAFT, false);
    }

    /** A blow it has kept: a dent that glows, with cracks round it. */
    static void dent(Sculpt q) {
        q.joint(0, 0, 0);
        q.put(egg(0, 0, 0, 1.6f, 1.5f, 0.8f), (x, y, z) -> Math.hypot(x, y) < 0.8 ? WHITEHOT : HOT);
        for (int i = 0; i < 4; i++) {
            float a = i * 1.57f + 0.4f + hash(i, 2, 2) * 0.7f;
            float far = 2.4f + hash(i, 5, 1) * 1.1f;
            q.put(rod(0, 0, 0.1f, (float) Math.cos(a) * far, (float) Math.sin(a) * far, 0, 0.5f, 0.36f), CRACK);
        }
    }

    // ------------------------------------------------------------------ The Downstroke

    /** A barrel of a hammer, with feathers tied under its head that say how light it is to lift. */
    static Held downstroke(Sculpt q) {
        q.joint(0, 3, 0);
        q.put(rod(0, -9, 0, 0, 24, 0, 1.35f), (x, y, z) -> y < 9 ? band(y) : noise(y * 0.2f, x, z) > 0.5f ? 0x84603a : Look.PLANK);
        q.put(rod(0, -10.4f, 0, 0, -9.4f, 0, 1.8f), Look.IRON);
        float mid = 31.5f;
        float wide = 11.4f;
        q.put(field(-wide, mid - wide, -17, wide, mid + wide, 17, (x, y, z) -> {
            boolean hoop = Math.abs(Math.abs(z) - 13.6f) < 2 || Math.abs(z) < 1.5f;
            return Math.hypot(x, y - mid) < (hoop ? wide : wide - 0.7f) && !(Math.abs(z) > 16.2f && Math.hypot(x, y - mid) < wide - 2.4f);
        }), (x, y, z) -> {
            double r = Math.hypot(x, y - mid);
            if (Math.abs(Math.abs(z) - 13.6f) < 2 || Math.abs(z) < 1.5f) {
                return Look.IRON;
            }
            if (Math.abs(z) > 15.6f && r > wide - 2.4f) {
                return PLATE2;
            }
            return Math.floorMod((int) Math.floor(Math.atan2(y - mid, x) * 4 + 20), 2) == 0 ? 0x84603a : Look.PLANK;
        });
        for (int i = 0; i < 8; i++) {
            float c = (float) Math.cos(i * 0.785f + 0.2f) * wide;
            float n = (float) Math.sin(i * 0.785f + 0.2f) * wide;
            for (int s = -1; s <= 1; s += 2) {
                q.put(ball(c, mid + n, s * 13.6f, 0.95f), SILVER);
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            q.put(egg(0, mid, s * 16.2f, 3, 3, 1.5f), PLATE);
        }
        q.put(rod(0, 18.2f, 0, 0, 19.6f, 0, 1.75f), 0x8a7146);
        feather(q, 1.4f, 18.4f, 0.8f, 0.34f, 0.12f, 11);
        feather(q, -1.4f, 18, 0.6f, -0.3f, 0.3f, 13);
        feather(q, 0.2f, 18.2f, -1.4f, 0.1f, -0.36f, 9);
        return new Held(Grip.HAFT, true);
    }

    /** A white feather that hangs from a string, so far to the side and ahead for each unit down. */
    private static void feather(Sculpt q, float x0, float y0, float z0, float dx, float dz, float far) {
        float tie = 2.2f;
        q.put(rod(x0, y0, z0, x0 + dx * tie, y0 - tie, z0 + dz * tie, 0.45f), 0x8a7146);
        boolean broad = Math.abs(dx) >= Math.abs(dz);
        q.put(field(x0 - 7, y0 - tie - far, z0 - 7, x0 + 7, y0 - tie, z0 + 7, (x, y, z) -> {
            float down = y0 - y;
            float in = (down - tie) / far;
            float u = x - x0 - dx * down;
            float w = z - z0 - dz * down;
            float side = broad ? w : u;
            float flat = broad ? u : w;
            return Math.abs(flat) < 0.42f && Math.abs(side) < 1.9 * Math.sin(Math.min(3.1,
                    in * 2.7 + 0.35)) - (Math.floorMod((int) Math.floor(y * 1.5f + Math.abs(side)), 5) == 0 && side > 0 ? 0.7 : 0);
        }), (x, y, z) -> {
            float down = y0 - y;
            return Math.abs(broad ? z - z0 - dz * down : x - x0 - dx * down) < 0.36f ? BONE2 : Look.WHITE;
        });
    }

    // ------------------------------------------------------------------ The Last Word

    private static final int STONE = 0x17151d, STONE2 = 0x26232f, STONE3 = 0x393545, SEAM = glow(0x8fc4ff, 0.95f), PALE = glow(0xc9ecff, 1);

    /**
     * A cannon of black stone that an arm goes into as far as the elbow, its mouth at +z.
     *
     * @param open how far the plates round the mouth stand apart, 0 to 1
     */
    static Held lastWord(Sculpt q, float open) {
        q.joint(0, 0, 0);
        double crack = 0.045 + 0.02 * open;
        q.put(field(-6, -6, -9.6f, 6, 6, 5.4f, (x, y, z) -> {
            double r = Math.hypot(x, y);
            return r < 4.2f + Math.max(0, z + 3) * 0.16f && r > (z < 1 ? 2.75f : 0);
        }), (x, y, z) -> Math.abs((z + 30) % 4.6f) < 0.75f ? STONE3 : seam(x, y, z) < crack ? SEAM : stone(x, y, z));
        q.put(field(-8, -8, 5, 8, 8, 17.4f, (x, y, z) -> {
            double r = Math.hypot(x, y);
            return r < 5.6f + Math.sin((z - 5) / 12 * 2.1f) * 1.9f && !(z > 8 && r < 1.4f + (z - 8) * 0.47f);
        }), (x, y, z) -> z > 8 && Math.hypot(x, y) < 2.2f + (z - 8) * 0.47f ? z < 11.5f ? GLINT : z < 14 ? PALE : SEAM : seam(x, y, z) < crack ? open > 0.5f ? PALE
                : SEAM : stone(x, y, z));
        q.put(ball(0, 0, 9.4f, 2.5f), GLINT);
        for (int i = 0; i < 6; i++) {
            float a = i * 1.0472f + 0.26f;
            float c = (float) Math.cos(a);
            float n = (float) Math.sin(a);
            float r2 = 6.6f + open * 5.6f;
            float r3 = 1.7f + open * 11.9f;
            float mid = (r2 + r3) / 2 - 1;
            q.put(rod(c * 7.2f, n * 7.2f, 12, c * (r2 + 0.9f), n * (r2 + 0.9f), 18, 2.1f, 2), STONE2);
            q.put(rod(c * (r2 + 0.9f), n * (r2 + 0.9f), 18, c * r3, n * r3, 27 - open * 3, 2.1f, 0.6f), (x, y, z) -> noise(x * 0.5f, y * 0.5f, z * 0.5f) > 0.55f
                    ? STONE3 : STONE);
            q.put(rod(c * (r2 - 0.8f), n * (r2 - 0.8f), 15, c * mid, n * mid, 24 - open * 2, 0.75f, 0.5f), PALE);
        }
        for (int k = 0; k < 2; k++) {
            for (int i = 0; i < 6; i++) {
                q.put(ball((float) Math.cos(i * 1.047f) * 4.5f, (float) Math.sin(i * 1.047f) * 4.5f, k == 0 ? -7 : -2.5f, 0.85f), STONE3);
            }
        }
        return new Held(Grip.HAFT, false);
    }

    private static int stone(float x, float y, float z) {
        return noise(z * 0.5f, y * 0.5f, x * 0.5f) > 0.55f ? STONE2 : STONE;
    }

    /** How far a place is from a crack that light comes out of. */
    private static double seam(float x, float y, float z) {
        return Math.abs(noise(z * 0.33f + 3, (float) Math.atan2(y, x) * 1.9f + 7, 2) - 0.5f);
    }

    // ------------------------------------------------------------------ light, and what strikes from afar

    /** A block of what First Light throws out. */
    static void light(Sculpt q) {
        q.joint(0, 0, 0);
        q.put(field(-1.4f, -1.4f, 0, 1.4f, 1.4f, BLOCK, (x, y, z) -> Math.hypot(x, y) < 1.35), (x, y, z) -> noise(x * 0.9f, y * 0.9f, z * 0.25f) > 0.58f ? WHITEHOT
                : RAY);
    }

    static final float BLOCK = 1 / Look.UNIT;
    private static final int[] BEAM = {glow(0x9fd2f2, 0.42f), glow(0x5f9fe0, 0.4f), glow(0x4a63cf, 0.42f), glow(0xe27cc6, 0.5f), glow(0xf4fbff, 0.75f)};

    /** A block of the Last Word's beam, a block thick: threads of light that run on from one block into the next, for it ends as it begins. */
    static void beam(Sculpt q) {
        q.joint(0, 0, 0);
        float r0 = BLOCK / 2 - 0.4f;
        q.put(field(-BLOCK / 2, -BLOCK / 2, 0, BLOCK / 2, BLOCK / 2, BLOCK, (x, y, z) -> Math.hypot(x, y) < r0 * (0.955 + 0.045 * Math.sin(Math.atan2(y, x) * 11))), (x, y, z) -> {
            int thread = (int) Math.floor((Math.atan2(y, x) / (2 * Math.PI) + 0.5) * 44);
            float h = Sculpt.hash(thread, 3, 7) + (round(thread * 2.7f, thread * 0.9f, z, 0.03f) - 0.5f) * 0.5f;
            return BEAM[h < 0.1f ? 2 : h < 0.14f ? 3 : h < 0.3f ? 1 : h < 0.55f ? 0 : 4];
        });
    }

    /** Noise that is the same at the end of a block as at its beginning. */
    private static float round(float x, float y, float z, float fine) {
        float t = z / BLOCK;
        return noise(x, y, z * fine) * (1 - t) + noise(x, y, (z - BLOCK) * fine) * t;
    }
}
