package com.example.abyss.life;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;

import static com.example.abyss.life.Delver.len;
import static com.example.abyss.life.Look.ELBOW_L;
import static com.example.abyss.life.Look.ELBOW_R;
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
import static com.example.abyss.life.Pairs.since;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.hash;

/**
 * What of the {@link Pairs} never keeps still: loose cubes that rise, fall and circle, and what hangs on somebody without being fast to them. Where each is
 * follows from the time and from how the body stands, nothing is kept. Main thread only.
 */
final class PairsMotes {

    /** The sacs, as {@link Delver} puts them: where, and how big. */
    static final float[][] SACS = {{-4.2f, 47.5f, -8.6f, 4.2f}, {4.6f, 46, -9, 4.6f}, {0.3f, 52.5f, -10, 3.8f}};

    /** The slabs of Loose Stone: where each hangs, which way is out there, how wide and how thick it is, the joint it goes with and the one that holds it back. */
    static final float[][] SLABS = slabs();

    /** The Bone Organ's pipes on one side: how far out each is, and how high. */
    static final float[][] PIPES = {{2.8f, 52.4f}, {5.5f, 50.2f}, {8.1f, 48}};

    private static final int CUBES = 24;
    private static final float C = Look.CUBE;
    /** Cubes that each have a colour of their own, by number. */
    private static final Figure LOOSE = loose();
    private static final Affine[] AT = many(CUBES);
    private static final Affine[] ONE = many(1);

    private PairsMotes() {
    }

    /** Has the figures made that are needed for it, which is better not done between two frames. */
    static void ready() {
        // They are made when this class is first used.
    }

    private static Affine[] many(int n) {
        Affine[] a = new Affine[n];
        for (int i = 0; i < n; i++) {
            a[i] = new Affine();
        }
        return a;
    }

    private static Figure loose() {
        Sculpt s = new Sculpt();
        for (int i = 0; i < CUBES; i++) {
            s.joint(C / 2, C / 2, C / 2);
            s.put(Sculpt.box(0, 0, 0, C, C, C), i + 1);
        }
        return s.finish(C);
    }

    /** The colours of all cubes, these over and over. */
    private static int[] colours(int... some) {
        int[] all = new int[CUBES];
        for (int i = 0; i < CUBES; i++) {
            all[i] = some[i % some.length];
        }
        return all;
    }

    private static final int[] SPARKS = colours(glow(0xffb347, 1), glow(0xffe296, 1), glow(0xff8232, 1)), DRIPS = colours(glow(0xffb347, 1), glow(0xff6a2a, 1), 0x3c3a40),
            LIGHTNING = colours(glow(0xe6f4ff, 1), glow(0xbfe4ff, 1)), FLAMES = colours(glow(0x93a6ff, 1), glow(0xbfe4ff, 1), glow(0x7f93ff, 1)),
                    WISPS = colours(glow(0xe2ece8, 0.3f)),
            DUST = colours(0xecd4a0, 0xc8aa78), PETALS = colours(0xbe323e, 0x962432), DROPS = colours(glow(0xcdf0fa, 0.6f)), WATER = colours(glow(0x8cc3de, 0.2f)),
            GLINTS = colours(glow(0xffd678, 1)), LIGHTS = colours(glow(0x78d7cd, 0.8f)), CRUMBS = colours(0x716b60, 0x878072, 0x6f8f3d, 0x716b60),
            BUBBLES = colours(glow(0xc8f0ff, 0.6f)), FISH = fish();

    private static int[] fish() {
        int[] all = new int[CUBES];
        int[][] kinds = {{glow(0xff9a3c, 0.35f), 0xefe3c8}, {glow(0xffe08a, 0.35f), 0xc98f3a}, {glow(0xff9a3c, 0.35f), 0xefe3c8}, {glow(0xffe08a, 0.35f), 0xc98f3a}};
        for (int i = 0; i < CUBES; i++) {
            all[i] = kinds[i / 6][i % 6 == 3 ? 1 : 0];
        }
        return all;
    }

    // ------------------------------------------------------------------ whom it is on

    private static Stage stage;
    private static Look look;
    private static Affine[] at;
    private static float seconds;
    private static float px;
    private static float py;
    private static float pz;
    private static float open;
    /** How much of it all there may be: less of each, the more of them somebody has. */
    private static float share;
    /** How many cubes are used so far. */
    private static int n;

    static void show(Stage to, Look who, Affine[] joints, Extras.Doing doing, int lod, float x, float y, float z, float light) {
        Outfit o = who.outfit;
        stage = to;
        look = who;
        at = joints;
        seconds = doing.seconds % 3600;
        px = x;
        py = y;
        pz = z;
        open = light;
        float stone = Pairs.come(o, Kind.BOULDER, Kind.FLOATER_SACS);
        if (stone >= 0) {
            slabs(o, stone, doing, lod);
        }
        float goat = Pairs.come(o, Kind.SPRING_SHINS, Kind.RAM_BROW);
        if (goat > 0.12f && o.body == null && o.grown(Kind.STING) == 0) { // one tail is enough
            tail(goat, doing, lod);
        }
        float driver = Pairs.come(o, Kind.PASSENGER, Kind.SPARE_HANDS);
        if (driver >= 0 && doing.little != null) {
            little(doing.little, driver, o.body != Kind.CAPE && Pairs.wrapped(o), lod); // a cape is only over the other shoulder
        }
        if (lod == 0) {
            loose(o, doing, stone);
        }
    }

    private interface Few {
        void show(float t);
    }

    private static void loose(Outfit o, Extras.Doing doing, float stone) {
        float[] come = {Pairs.come(o, Kind.SMALL_WEATHER, Kind.STORM_VEIN), Pairs.come(o, Kind.QUILLS, Kind.STORM_VEIN), Pairs.come(o, Kind.EMBER_HEART, Kind.BOULDER),
                Pairs.come(o, Kind.HOLLOW_CHEST, Kind.BELL_THROAT), Pairs.come(o, Kind.FEELERS, Kind.GLIDER_MEMBRANE), Pairs.come(o, Kind.QUILLS, Kind.HEARTWOOD),
                Pairs.come(o, Kind.TIDAL_BLOOD, Kind.BRINE_GILLS), Pairs.come(o, Kind.BOULDER, Kind.LIMPET_GRIP), stone, Pairs.come(o, Kind.SPINNERET, Kind.GLIDER_MEMBRANE),
                Pairs.come(o, Kind.SWARM, Kind.HOLLOW_CHEST), Pairs.come(o, Kind.MENDING_HANDS, Kind.BOULDER), Pairs.come(o, Kind.FLOATER_SACS, Kind.BRINE_GILLS),
                Pairs.come(o, Kind.EMBER_HEART, Kind.SWARM)};
        int pairs = 0;
        for (float c : come) {
            pairs += c >= 0 ? 1 : 0;
        }
        if (pairs == 0) {
            return;
        }
        share = Math.min(1, 2.5f / pairs);
        boolean bare = o.body == null; // what is worn over it keeps the rest in
        few(Pairs.wrapped(o) ? -1 : come[0], t -> thunder(t, doing.charge));
        few(bare ? come[1] : -1, t -> elmo(o, t, doing.charge));
        few(bare ? come[2] : -1, PairsMotes::crust);
        few(bare ? come[3] : -1, t -> organ(o, t));
        few(bare ? come[4] : -1, t -> falls(DUST, t, 10, 20, 0.16f, 0.8f, 0.6f, 9, 15, 28));
        few(bare ? come[5] : -1, PairsMotes::petals);
        few(bare ? come[6] : -1, PairsMotes::aquarium);
        few(bare ? come[7] : -1, t -> falls(WATER, t, 8, 22, 0.4f, 0.75f, 0, 3, 9, 25));
        few(bare ? come[8] : -1, PairsMotes::crumbs);
        few(bare ? come[9] : -1, t -> falls(DROPS, t, 8, 22, 0.3f, 0.7f, 0, 8, 15, 24));
        few(bare ? come[10] : -1, t -> undertow(o, t));
        few(bare ? come[11] : -1, t -> rises(GLINTS, t, 8, WAIST, SEAMS, 8, 0.2f, 0.6f, 6));
        few(bare ? come[12] : -1, t -> jellyfish(o, t));
        few(bare ? come[13] : -1, PairsMotes::cinders);
    }

    private static void few(float come, Few f) {
        if (come >= 0) {
            f.show(come);
        }
    }

    // ------------------------------------------------------------------ cubes

    private static final Affine SPOT = new Affine();

    /** Goes to a place on the body, given as it was sculpted, on one of its joints; false if that is gone. */
    private static boolean spot(int joint, float x, float y, float z) {
        SPOT.set(Cloth.near(at[joint], x, y, z)).move(x - pivot(joint, 0), y - pivot(joint, 1), z - pivot(joint, 2));
        return SPOT.bx * SPOT.bx + SPOT.by * SPOT.by + SPOT.bz * SPOT.bz > 1e-9f;
    }

    /** Where a joint is, as {@link Look#finish} has it. */
    private static float pivot(int joint, int axis) {
        int s = joint == SHOULDER_L || joint == ELBOW_L || joint == HIP_L || joint == KNEE_L ? 1 : -1;
        return switch (joint) {
            case WAIST, PACK -> axis == 1 ? 30 : 0;
            case NECK -> axis == 1 ? 45.5f : axis == 2 ? 0.4f : 0;
            case SHOULDER_L, SHOULDER_R -> axis == 0 ? s * 6.8f * look.wide : axis == 1 ? 43 : 0;
            case ELBOW_L, ELBOW_R -> axis == 0 ? s * 8.6f * look.wide : axis == 1 ? 34 : 0.4f;
            case HIP_L, HIP_R -> axis == 0 ? s * 3.1f : axis == 1 ? 27 : 0;
            case KNEE_L, KNEE_R -> axis == 0 ? s * 3.4f : axis == 1 ? 15 : 0.6f;
            default -> axis == 1 ? 28 : 0;
        };
    }

    private static float unit() {
        return Look.UNIT * look.tall;
    }

    /** Puts a cube so many units over the spot, whichever way that lies, and aside of it. */
    private static void cube(float aside, float up, float ahead, float big, float turn) {
        if (n < CUBES) {
            float u = unit();
            AT[n++].stand(SPOT.x + aside * u, SPOT.y + up * u, SPOT.z + ahead * u, turn, u * big / C);
        }
    }

    private static void cube(float big) {
        cube(0, 0, 0, big, 0);
    }

    /** Leaves one out, whose colour isn't wanted. */
    private static void none() {
        if (n < CUBES) {
            AT[n++].stand(px, py + 0.9f, pz, 0, 0);
        }
    }

    private static void begin() {
        n = 0;
    }

    private static void done(int[] colours) {
        while (n < CUBES) {
            none();
        }
        stage.add(LOOSE, colours, 0, AT, open, px, py + 0.9f, pz, 2);
    }

    private static int count(float most, float t) {
        return Math.round(most * share * (0.35f + 0.65f * t));
    }

    /** How far each is on its way: it begins again and again, each at its own time. */
    private static float life(int i, float often, int salt) {
        float f = seconds * often * (0.8f + 0.4f * hash(i, 4, salt)) + hash(i, 1, salt);
        return f - (float) Math.floor(f);
    }

    /** How often it has begun again. */
    private static int round(int i, float often, int salt) {
        return (int) Math.floor(seconds * often * (0.8f + 0.4f * hash(i, 4, salt)) + hash(i, 1, salt));
    }

    private static float swell(float u) {
        return (float) Math.sin(Math.PI * u);
    }

    /** Some rise from places on the body and are gone. */
    private static void rises(int[] colours, float t, int most, int joint, float[][] from, float high, float often, float big, float wide) {
        begin();
        for (int i = 0; i < count(most, t); i++) {
            float u = life(i, often, 5);
            int r = round(i, often, 5);
            float[] p = from[Math.floorMod(i + r, from.length)];
            if (spot(joint, p[0] + (hash(i, r, 2) - 0.5f) * wide, p[1], p[2] + (hash(i, r, 3) - 0.5f) * wide * 0.4f)) {
                cube((float) Math.sin(seconds * 1.5f + i) * u * 1.5f, high * u, 0, big * (1 - 0.5f * u) * (float) Math.sqrt(swell(u)), i);
            }
        }
        done(colours);
    }

    /** Some fall from both sides, so far out from the middle, and sway as much as they are light. */
    private static void falls(int[] colours, float t, int most, float deep, float often, float big, float light, float wide, float out, float from) {
        begin();
        for (int i = 0; i < count(most, t); i++) {
            float u = life(i, often, 7);
            int r = round(i, often, 7);
            if (spot(WAIST, (i % 2 == 0 ? 1 : -1) * (out + (hash(i, r, 2) - 0.5f) * wide), from + (hash(i, r, 3) - 0.5f) * wide, (hash(i, r, 6) - 0.5f) * 3)) {
                float s = light * (float) Math.sin(seconds * 2.2f + i * 1.9f) * 1.5f;
                cube(s, -deep * (light > 0 ? u : u * u), s * 0.7f, big * Math.min(1, 4 * swell(u)), i + light * seconds);
            }
        }
        done(colours);
    }

    private static final float[][] SEAMS = {{-5, 41, 4}, {5, 42, 3.6f}, {0, 34, 5}, {-3, 30, 5}};

    // ------------------------------------------------------------------ lightning

    /** Where bolts go: from a joint and a place on it to another. The first two stay in the cloud. */
    private static final float[][] BOLTS = {{PACK, -9.4f, 52, -4, PACK, -6.4f, 60, -6.4f}, {PACK, 9.8f, 53, -4, PACK, 6.6f, 61.6f, -7}, {PACK, 7.4f, 58.4f, -5, WAIST, 9.6f, 47, 2},
            {PACK, -7, 53, -4.6f, ELBOW_R, -11, 28, 3},
            {PACK, 7, 54, -4.6f, ELBOW_L, 11, 28, 3}, {WAIST, 9, 46, 2, HIP_L, 7, 19, 4}, {WAIST, -9, 46, 2, HIP_R, -7, 19, 4}};
    private static final float[][] HOPS = {{SHOULDER_L, 12, 52, -5, PACK, 6, 45, -14}, {SHOULDER_R, -12, 52, -5, PACK, -6, 45, -14}, {ELBOW_L, 12, 34, -4, SHOULDER_L,
            11, 51, -5}, {ELBOW_R, -12, 34, -4, SHOULDER_R, -11, 51, -5}};

    /** Once in a long while something flickers in the cloud; the more they are charged the more there is, down to their hands. */
    private static void thunder(float t, float charge) {
        begin();
        int now = (int) (seconds * 7);
        int bolts = charge < 0.08f ? hash(now, 1, 31) < 0.035f ? 1 : 0 : hash(now, 1, 31) < 0.15f + 0.6f * charge ? charge > 0.6f ? 2 : 1 : 0;
        int among = Math.min(BOLTS.length, 2 + Math.round(5 * charge * t));
        for (int b = 0; b < bolts; b++) {
            float[] way = BOLTS[(int) (hash(now, 2 + b, 31) * among)];
            if (t < 0.3f && way[2] > 50) {
                continue; // the cloud isn't there yet
            }
            bolt(way, charge < 0.08f ? 7 : 12, 0.9f + 0.35f * charge, 3, now * 7 + b);
        }
        if (n > 0) {
            done(LIGHTNING);
        }
    }

    /** A crooked line of cubes. */
    private static void bolt(float[] way, int cubes, float big, float crooked, int salt) {
        if (!spot((int) way[0], way[1], way[2], way[3])) {
            return;
        }
        float ax = SPOT.x;
        float ay = SPOT.y;
        float az = SPOT.z;
        if (!spot((int) way[4], way[5], way[6], way[7])) {
            return;
        }
        float dx = SPOT.x - ax;
        float dy = SPOT.y - ay;
        float dz = SPOT.z - az;
        for (int i = 0; i < cubes; i++) {
            float u = i / (cubes - 1f);
            float off = (i == 0 || i == cubes - 1 ? 0 : crooked) * unit();
            SPOT.x = ax + dx * u + (hash(i / 2, salt, 1) - 0.5f) * off;
            SPOT.y = ay + dy * u + (hash(i / 2, salt, 2) - 0.5f) * off;
            SPOT.z = az + dz * u + (hash(i / 2, salt, 3) - 0.5f) * off;
            cube(big);
        }
    }

    /** Small blue flames at the points of the quills: a few while they are calm, one on every other quill when they are charged; then sparks hop between them. */
    private static void elmo(Outfit o, float t, float charge) {
        begin();
        float g = o.grown(Kind.QUILLS);
        int most = 2 * Math.round((1.5f + 10.5f * charge) * (0.6f + 0.4f * t) * (0.5f + 0.5f * share));
        int slow = (int) (seconds * 0.7f);
        for (int i = 0; i < 45 && n < most; i++) {
            // Which quills they are on changes now and then.
            int k = Math.floorMod(i * 17 + slow * 5, 45);
            float[] c = Pairs.quill(k < 32 ? k % 16 : k - 32, k < 16 ? 1 : k < 32 ? -1 : 0, g);
            if (c != null && spot((int) c[0], c[4], c[5], c[6])) {
                float lick = 0.5f + 0.5f * (float) Math.sin(seconds * 9 + k * 2.3f);
                cube(0, 0.3f, 0, 1.05f + 0.25f * charge, 0);
                cube(0.3f * lick - 0.15f, 1.2f + 0.7f * lick, 0, 0.55f + 0.3f * lick, 0);
            }
        }
        int now = (int) (seconds * 8);
        if (hash(now, 4, 17) < 0.6f * charge * charge) {
            n = Math.min(n, CUBES - 6);
            bolt(HOPS[(int) (hash(now, 5, 17) * HOPS.length)], 6, 0.8f, 2.4f, now);
        }
        done(FLAMES);
    }

    // ------------------------------------------------------------------ fire and stone

    private static final float[][] VENTS = {{-7, 47, 0}, {7, 47, 0}, {0, 58, -1}, {3, 31, 4.6f}};

    /** Sparks from the cracks; and from the hands it drips, and is stone before it lands. */
    private static void crust(float t) {
        begin();
        for (int i = 0; i < 12; i++) { // four drops, of which each is one of three cubes, by how hot it still is
            int drop = i / 3;
            float u = life(drop, 0.45f, 9);
            boolean now = i % 3 == (u < 0.3f ? 0 : u < 0.7f ? 1 : 2) && t > 0.35f && drop < 4 * share + 0.5f;
            int s = drop % 2 == 0 ? 1 : -1;
            if (now && spot(s > 0 ? ELBOW_L : ELBOW_R, s * 9.6f, 18, 2.6f)) {
                cube(0, -15 * u * u, 0, 0.85f * Math.min(1, (1 - u) * 6), i);
            } else {
                none();
            }
        }
        done(DRIPS);
        rises(SPARKS, t, 9, WAIST, VENTS, 13, 0.4f, 0.8f, 4);
    }

    private static void crumbs(float t) {
        begin();
        for (int i = 0; i < count(12, t); i++) {
            float u = life(i, 0.12f, 2);
            int r = round(i, 0.12f, 2);
            float way = hash(i, r, 5) * 6.283f;
            float out = 7.5f + hash(i, r, 3) * 3;
            if (spot(HIPS, (float) Math.cos(way) * out, 14 + hash(i, r, 2) * 28, (float) Math.sin(way) * out * 0.75f - 1)) {
                cube(0, 12 * u, 0, (0.6f + hash(i, 4, 2) * 0.7f) * Math.min(1, 2 * swell(u)), i + seconds * 0.4f);
            }
        }
        done(CRUMBS);
    }

    /** They come off all over, and stream away behind. */
    private static void cinders(float t) {
        begin();
        for (int i = 0; i < count(18, t); i++) {
            float u = life(i, 0.55f, 4);
            int r = round(i, 0.55f, 4);
            int side = i % 3 - 1;
            boolean low = hash(i, r, 6) < 0.4f;
            if (spot(side == 0 ? low ? SKIRT : WAIST : side > 0 ? ELBOW_L : ELBOW_R, side * 9 + (hash(i, r, 2) - 0.5f) * 4, side == 0 ? low ? 13 + 8 * hash(i, r, 3)
                    : 40 + 14 * hash(i, r, 3) : 22 + 11 * hash(i, r, 3),
                    side == 0 ? -4 : 0)) {
                SPOT.move((float) Math.sin(seconds * 3 + i) * u, 0, -2 - u * 16);
                cube(0, 8 * u, 0, 1.2f * (1 - 0.75f * u), i);
            }
        }
        done(SPARKS);
    }

    // ------------------------------------------------------------------ breath and water

    private static void organ(Outfit o, float t) {
        begin();
        float back = PairsLooks.behind(o) - 0.4f;
        for (int i = 0; i < count(10, t); i++) {
            float u = life(i, 0.3f, 8);
            int k = i % 6;
            int s = k < 3 ? 1 : -1;
            float[] pipe = PIPES[k % 3];
            if (since(t, 0.15f + k % 3 * 0.15f, 0.5f) == 1 && spot(o.pack < 0 ? WAIST : PACK, s * pipe[0], pipe[1] + 0.4f, back + k % 3 * 0.9f)) {
                cube((float) Math.sin(seconds + i) * u, 5.5f * u, 0, 0.75f * swell(u), i);
            }
        }
        done(WISPS);
    }

    private static void petals(float t) {
        if (t > 0.45f) { // there is a rose to lose them
            falls(PETALS, t, 7, 40, 0.11f, 0.95f, 1, 5, 12, 45);
        }
    }

    /** Small fish swim round the arm that is a sea, now and then round all of them; and bubbles go up in it. */
    private static void aquarium(float t) {
        begin();
        int fish = Math.max(1, Math.round((1 + 2 * t) * Math.min(1, share * 1.5f)));
        for (int i = 0; i < fish; i++) {
            float a = seconds * (0.9f + i * 0.2f) + i * 2.1f;
            boolean far = i == 2;
            float wide = far ? 11.5f : 3.6f;
            float x = far ? 0 : i == 0 ? -9 : -8;
            float y = far ? 33 : i == 0 ? 29.5f : 39;
            for (int j = 0; j < 6; j++) {
                float b = a - FISHES[j][0] / wide;
                float up = FISHES[j][1] + (j > 3 ? 0.3f * (float) Math.sin(seconds * 9 + i) : 0);
                if (spot(far ? WAIST : i == 0 ? ELBOW_R : SHOULDER_R, x + (float) Math.cos(b) * wide, y + up + (float) Math.sin(a * 0.7f + i) * 1.6f, (far ? 0
                        : 0.8f) + (float) Math.sin(b) * wide * (far ? 0.8f : 1))) {
                    cube(0, 0, 0, 0.8f, -b);
                } else {
                    none();
                }
            }
        }
        done(FISH);
        rises(BUBBLES, t, 6, WAIST, SEA, 9, 0.35f, 0.65f, 2);
    }

    /** The cubes of a fish: how far behind its nose, and how high. The last two are the tail. */
    private static final float[][] FISHES = {{0, 0.35f}, {0.75f, 0}, {0.75f, 0.75f}, {1.5f, 0.35f}, {2.2f, 0}, {2.2f, 0.75f}};
    private static final float[][] SEA = {{-8, 41, 2.4f}, {-4.6f, 36, 5}, {-5.5f, 40, 4.4f}};

    private static void jellyfish(Outfit o, float t) {
        begin();
        float back = Math.min(PairsLooks.behind(o) - 1.4f, -9.4f);
        for (int i = 0; i < count(9, t); i++) {
            float[] c = SACS[i % 3];
            float u = life(i, 0.3f, 9);
            if (spot(PACK, c[0] * 0.8f + (float) Math.cos(i / 3 * 1.57f + i % 3) * c[3] * 0.45f, c[1] - c[3] * 0.6f - 20 * u, back)) {
                cube(0.8f * (1 - 0.4f * u) * swell(u));
            }
        }
        done(LIGHTS);
    }

    /** From the cuffs and the hem, up over the coat, once round the hole and in. */
    private static void undertow(Outfit o, float t) {
        begin();
        float[][] from = {{9.4f, 25, 3}, {-9.4f, 25, 3}, {8, 14, 4}, {-8, 14, 4}, {5, 13, 5}, {-5, 13, 5}};
        for (int i = 0; i < count(20, t); i++) {
            float u = life(i, 0.14f, 6);
            float[] p = from[i % 6];
            float a0 = (float) Math.atan2(p[1] - 37.6f, p[0]);
            float r0 = (float) Math.hypot(p[0], p[1] - 37.6f);
            float r = r0 + (Pairs.hole(o) * 0.6f - r0) * u;
            float a = a0 + (i % 2 == 0 ? -1 : 1) * 0.3f * hash(i, 3, 6) * Math.min(1, u * 4) + 3.2f * u * u;
            float z = p[2] + (5.8f - p[2]) * Math.min(1, u * 2) + 0.8f * swell(u);
            if (spot(WAIST, (float) Math.cos(a) * r, 37.6f + (float) Math.sin(a) * r, u > 0.9f ? z - (u - 0.9f) * 60 : z)) {
                cube(0, 0, 0, (1.05f - 0.4f * u) * Math.min(1, u * 8), a);
            }
        }
        done(bits(o));
    }

    /** What those bits are of: their own coat, which is one of few colours. */
    private static int[] bits(Outfit o) {
        return COATS.computeIfAbsent(Delver.fade(o.coat, o.wear * 0.55f), c -> colours(c, c, Look.LEATHER, 0x8c68b0));
    }

    private static final java.util.Map<Integer, int[]> COATS = new java.util.HashMap<>();

    // ------------------------------------------------------------------ what hangs loose on them

    private static final int WIDE = 6, THICK = 7, JOINT = 8, HOLD = 9;

    private static float[][] slabs() {
        float[][] all = new float[17][];
        int k = 0;
        for (int s = 1; s >= -1; s -= 2) {
            boolean l = s > 0;
            all[k++] = slab(s * 13, 47.6f, 0.4f, s * 0.85f, 0.6f, 0.1f, 4.6f, 1.6f, l ? SHOULDER_L : SHOULDER_R, WAIST);
            all[k++] = slab(s * 14, 39.6f, 1.2f, s, 0.05f, 0.2f, 3.8f, 1.5f, l ? SHOULDER_L : SHOULDER_R, WAIST);
            all[k++] = slab(s * 14.4f, 30.4f, 2, s, -0.05f, 0.3f, 3.6f, 1.5f, l ? ELBOW_L : ELBOW_R, WAIST);
            all[k++] = slab(s * 6, 41, 8.4f, s * 0.35f, 0.1f, 1, 3.7f, 1.4f, WAIST, HIPS);
            all[k++] = slab(s * 9.2f, 21, 5.8f, s * 0.6f, 0, 0.9f, 3.8f, 1.5f, l ? HIP_L : HIP_R, HIPS);
            all[k++] = slab(s * 7, 9.6f, 4.8f, s * 0.6f, 0, 0.9f, 3.1f, 1.4f, l ? KNEE_L : KNEE_R, HIPS);
            all[k++] = l ? slab(4.2f, 61, 0.2f, 0.4f, 1, 0.1f, 3.2f, 1.3f, NECK, WAIST) : slab(-3.6f, 61.4f, -0.8f, -0.35f, 1, 0.1f, 3.6f, 1.4f, NECK, WAIST);
        }
        all[k++] = slab(0.4f, 31.4f, 9.2f, 0, 0, 1, 3.2f, 1.3f, WAIST, HIPS);
        all[k++] = slab(-10.4f, 53, -2.4f, -0.6f, 0.85f, -0.2f, 3, 1.4f, WAIST, HIPS);
        all[k] = slab(0, 59, -7.4f, 0, 0.8f, -0.7f, 3.3f, 1.4f, NECK, WAIST);
        return all;
    }

    private static float[] slab(float x, float y, float z, float nx, float ny, float nz, float wide, float thick, int joint, int hold) {
        float l = len(nx, ny, nz);
        return new float[]{x, y, z, nx / l, ny / l, nz / l, wide, thick, joint, hold};
    }

    private static final int STONE = 0x878072, STONEDARK = 0x716b60, MOSS = 0x557330;
    private static final Figure STONES = stones();
    /** The same where the stone on them has become something else: with fire under it, or been mended. */
    private static final int[] BASALT = instead(0x3c3a40, 0x312f35, 0x2b1a14), MARBLE = instead(0xe8e3d6, 0xcdc6b5, 0xd9cba6);
    private static final Affine[] OFF = many(SLABS.length);

    private static int[] instead(int stone, int dark, int moss) {
        int[] all = STONES.colours().clone();
        for (int i = 0; i < all.length; i++) {
            all[i] = all[i] == STONE ? stone : all[i] == STONEDARK ? dark : all[i] == MOSS ? moss : all[i];
        }
        return all;
    }

    private static Figure stones() {
        Sculpt q = new Sculpt();
        for (int i = 0; i < SLABS.length; i++) {
            float[] c = SLABS[i];
            q.joint(c[0], c[1], c[2]);
            boolean flat = Math.abs(c[4]) > 0.8f;
            // One way along it, square to the way out; and the other.
            float vx = (flat ? 1 : 0) - c[3] * (flat ? c[3] : c[4]);
            float vy = (flat ? 0 : 1) - c[4] * (flat ? c[3] : c[4]);
            float vz = -c[5] * (flat ? c[3] : c[4]);
            float l = len(vx, vy, vz);
            float reach = c[WIDE] + 1.5f;
            int k = i;
            q.put(Sculpt.field(c[0] - reach, c[1] - reach, c[2] - reach, c[0] + reach, c[1] + reach, c[2] + reach, (x, y, z) -> {
                float dx = x - c[0];
                float dy = y - c[1];
                float dz = z - c[2];
                float h = dx * c[3] + dy * c[4] + dz * c[5];
                float v = (dx * vx + dy * vy + dz * vz) / l;
                float side = dx * (c[4] * vz - c[5] * vy) + dy * (c[5] * vx - c[3] * vz) + dz * (c[3] * vy - c[4] * vx);
                float w = (float) Math.sqrt(Math.max(0, dx * dx + dy * dy + dz * dz - h * h - v * v)) * Math.signum(side);
                double a = Math.atan2(w, v);
                double r = c[WIDE] * (0.82 + 0.2 * Math.cos(a * 3 + k) + 0.1 * Math.cos(a * 5 + k * 2));
                return Math.abs(h) < c[THICK] && Math.hypot(v, w) + h * h * 0.12f < r - Math.max(0, h) * 0.5f;
            }), (x, y, z) -> {
                float h = (x - c[0]) * c[3] + (y - c[1]) * c[4] + (z - c[2]) * c[5];
                return Sculpt.noise(x * 0.5f, y * 0.5f, z * 0.5f) > (h > c[THICK] - 0.8f ? 0.55f : 0.68f) ? MOSS : Sculpt.noise(x * 0.3f + 3, y * 0.3f,
                        z * 0.3f) > 0.5f ? STONE : STONEDARK;
            });
        }
        return q.finish(C);
    }

    /** How far a slab has come off, 0 to 1: one after the other. */
    static float off(int i, float t) {
        return since(t, i * 5 % SLABS.length * 0.04f, 0.3f);
    }

    /** They hang a hand's breadth off, and don't quite follow what they came off when that moves. */
    private static void slabs(Outfit o, float t, Extras.Doing doing, int lod) {
        for (int i = 0; i < SLABS.length; i++) {
            float[] c = SLABS[i];
            Affine a = OFF[i];
            float off = off(i, t);
            int j = (int) c[JOINT];
            boolean covered = j == NECK ? o.head != null : o.body != null;
            boolean there = spot((int) c[HOLD], c[0], c[1], c[2]);
            float hx = SPOT.x;
            float hy = SPOT.y;
            float hz = SPOT.z;
            if (off <= 0 || covered || !spot(j, c[0], c[1], c[2]) || !there) {
                a.stand(px, py + 0.9f, pz, 0, 0);
                continue;
            }
            float in = 3 * (1 - off);
            float bob = 0.4f * (float) Math.sin(seconds * 0.8f + i * 1.9f);
            a.set(SPOT);
            float dx = hx - a.x;
            float dy = hy - a.y;
            float dz = hz - a.z;
            float late = 0.3f * Math.min(1, 9 * unit() / Math.max(1e-6f, len(dx, dy, dz)));
            a.x += dx * late;
            a.y += dy * late + bob * unit();
            a.z += dz * late;
            a.move(-c[3] * in, -c[4] * in, -c[5] * in);
            a.pitch(0.06f * (float) Math.sin(seconds * 0.6f + i)).roll(0.06f * (float) Math.sin(seconds * 0.5f + i * 2)).scale(0.6f + 0.4f * off);
        }
        boolean hot = Pairs.come(o, Kind.EMBER_HEART, Kind.BOULDER) > 0.3f;
        boolean mended = Pairs.come(o, Kind.MENDING_HANDS, Kind.BOULDER) > 0.3f;
        stage.add(STONES, hot ? BASALT : mended ? MARBLE : STONES.colours(), lod, OFF, open, px, py + 0.9f, pz, 2.2f);
    }

    private static final Figure TAIL = tail();

    private static Figure tail() {
        Sculpt q = new Sculpt();
        q.joint(0, 27.6f, -3.4f);
        Sculpt.Paint fur = (x, y, z) -> {
            float f = Sculpt.noise(x * 1.1f, y * 0.35f, z * 1.1f);
            return f > 0.62f ? 0x84614a : f > 0.38f ? 0x7d5f43 : 0x634a34;
        };
        q.put(Sculpt.rod(0, 27.6f, -3.4f, 0, 28.6f, -7.6f, 1.9f, 1.6f), fur);
        q.put(Sculpt.rod(0, 28.6f, -7.6f, 0, 31.4f, -10.4f, 1.6f, 0.8f), fur);
        return q.finish(C);
    }

    /** It wags in fits. */
    private static void tail(float t, Extras.Doing doing, int lod) {
        if (!spot(HIPS, 0, 27.6f, -3.4f)) {
            return;
        }
        float fit = Math.max(0.12f, (float) Math.sin(seconds * 0.9f) * (float) Math.sin(seconds * 0.37f + 1));
        ONE[0].set(SPOT).turn(0.5f * fit * (float) Math.sin(seconds * 13)).scale(0.5f + 0.5f * since(t, 0.1f, 0.6f));
        stage.add(TAIL, TAIL.colours(), lod, ONE, open, px, py + 0.9f, pz, 1.2f);
    }

    /** Where it holds something out of a coat that is closed over it: over the collar. */
    private static final float[] OUT = {11.4f, 57.6f, 3.4f};
    private static final Figure ARM = arm();

    private static Figure arm() {
        Sculpt q = new Sculpt();
        q.joint(5.6f, 51, 1);
        q.put(Sculpt.rod(5.6f, 51, 1, 9.4f, 53.4f, 2.4f, 1, 0.9f), 0x7a6470);
        q.put(Sculpt.rod(9.4f, 53.4f, 2.4f, OUT[0], OUT[1] - 0.6f, OUT[2], 0.9f, 0.75f), 0x7a6470);
        q.put(Sculpt.ball(OUT[0], OUT[1], OUT[2], 1.05f), Look.SKIN);
        return q.finish(C);
    }

    /** What the passenger's hand holds: small, upright, whichever way they turn. */
    private static void little(Item i, float t, boolean coat, int lod) {
        if (coat && spot(WAIST, 5.6f, 51, 1)) {
            ONE[0].set(SPOT);
            stage.add(ARM, ARM.colours(), lod, ONE, open, px, py + 1.6f, pz, 0.6f);
        }
        float[] h = coat ? OUT : Pairs.hand(Pairs.HOLDS, Pairs.arms(t));
        if (!spot(WAIST, h[0], h[1] + 0.6f, h[2])) {
            return;
        }
        Things.Thing thing = Things.of(i);
        float size = Math.min(0.6f, 0.2f / Math.max(0.05f, thing.reach()));
        ONE[0].set(SPOT).scale(size);
        stage.add(thing.figure(), thing.figure().colours(), lod, ONE, open, px, py + 1.6f, pz, 0.6f);
        if (lod == 0) {
            Flames.of(stage, i.kind(), ONE[0], thing, 23);
        }
    }
}
