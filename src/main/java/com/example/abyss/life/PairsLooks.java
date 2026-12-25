package com.example.abyss.life;

import com.example.abyss.item.Kind;
import com.example.abyss.life.Sculpt.Form;
import com.example.abyss.life.Sculpt.Paint;
import com.example.abyss.life.Sculpt.Where;

import java.util.List;

import static com.example.abyss.life.Delver.len;
import static com.example.abyss.life.Delver.lines;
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
import static com.example.abyss.life.Pairs.since;
import static com.example.abyss.life.Sculpt.NONE;
import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/**
 * What of the {@link Pairs} is part of the body, as the artifact workshop drew it ({@code docs/game/mockups/artifacts.html}): what is added, and what the two
 * augments' own parts are coloured. Each takes how far the pair has come, from 0 to 1.
 */
final class PairsLooks {

    /** What {@link Delver} makes cloud, bark, sacs and quills of. */
    private static final int MIST = 0xcdd8de, BARK = 0x6a4a2f, BARKDARK = 0x4b3320, SAC = glow(0xdccaf2, 0.2f), SACVEIN = 0x9f78c9, QUILL = 0xe6dcc4, QUILLDARK = 0x2a2325;

    private static final int MOSS = 0x6f8f3d, LEAF = 0x8fb24a, LEAFDARK = 0x4f7f35, STEM = 0x5b7f4a, HOT = glow(0xffb347, 1), LAVA = glow(0xff6a2a, 1), CHAR = 0x2b1a14,
            BASALT = 0x3c3a40, BASALT2 = 0x312f35, BONE = 0xeadfc8, BONE2 = 0xd8ccb0, DARK = 0x17130f, CREAM = 0xefe3c8, CLOUD = 0x8793a0, CLOUD2 = 0x5d6976,
                    CLOUD3 = 0x424c58,
            CORAL = 0xd77a69, PINK = 0xe58fb0, YELLOW = 0xf0cf5a, WEED = 0x4b7a5c, AQUA = 0x4fb3d6, GLASSY = 0xbfe0e2, GLEAM = glow(0xb9f3ff, 1), GILL = glow(0x46e6cf,
                    0.45f),
            FUR = 0x7d5f43, FUR2 = 0x634a34, FUR3 = 0x84614a, WOOL = 0xe6dcc6, WOOL2 = 0xcfc3aa, HOOF = 0x3a3029, CHARGE = glow(0x9cc9e6, 0.4f),
            HOOD = 0x8f3b2e, HOOD2 = 0x742e25, OLDHOOD = 0x7a6470, VOID = 0x1d1836, STAR = glow(0xe6e0ff, 0.9f), EYES = glow(0xffe9a8, 1), LAMP = glow(0xffe08a, 1),
                    SHELL = 0xc9c3b1,
            MUSSEL = 0x2f3350, MUSSEL2 = 0x4b5078, MARBLE = 0xe8e3d6, MARBLE2 = 0xcdc6b5, SEAM = glow(0xffcf5a, 0.6f), GOLD = 0xdcb044, STONE = 0x878072, STONE2 = 0x716b60,
            BELL = 0x8ea7b6, THREAD = 0x527f86;

    private static final int[] ALL = {HIPS, WAIST, NECK, SHOULDER_L, ELBOW_L, SHOULDER_R, ELBOW_R, HIP_L, KNEE_L, HIP_R, KNEE_R, SKIRT, PACK, CALF_L, CALF_R, FOOT_L, FOOT_R};

    private final Sculpt q;
    private final Outfit o;
    private final int coat;
    private final int scarf;
    private final boolean near;
    private int on;

    PairsLooks(Sculpt q, Outfit o, int coat, int scarf, boolean near) {
        this.q = q;
        this.o = o;
        this.coat = coat;
        this.scarf = scarf;
        this.near = near;
    }

    private interface Pair {
        void grow(float t);
    }

    /** What changes a surface comes first, then what stands on it. */
    void all() {
        pair(Kind.EMBER_HEART, Kind.BOULDER, this::crust);
        pair(Kind.MENDING_HANDS, Kind.BOULDER, this::seams);
        pair(Kind.BOULDER, Kind.FLOATER_SACS, this::looseStone);
        pair(Kind.FLOATER_SACS, Kind.GLIDER_MEMBRANE, this::sails);
        pair(Kind.TIDAL_BLOOD, Kind.BRINE_GILLS, this::aquarium);
        pair(Kind.MENDING_HANDS, Kind.MOULT, this::patchwork);
        pair(Kind.SPRING_SHINS, Kind.RAM_BROW, this::billyGoat);
        pair(Kind.RAM_BROW, Kind.HEARTWOOD, this::stag);
        pair(Kind.QUILLS, Kind.STORM_VEIN, this::elmo);
        pair(Kind.QUILLS, Kind.HEARTWOOD, this::briar);
        pair(Kind.SMALL_WEATHER, Kind.STORM_VEIN, this::thunderhead);
        pair(Kind.SMALL_WEATHER, Kind.HEARTWOOD, this::rainGarden);
        pair(Kind.BOULDER, Kind.LIMPET_GRIP, this::tideRock);
        pair(Kind.FLOATER_SACS, Kind.BRINE_GILLS, this::jellyfish);
        pair(Kind.HOLLOW_CHEST, Kind.BELL_THROAT, this::organ);
        pair(Kind.SWARM, Kind.HOLLOW_CHEST, this::undertow);
        pair(Kind.PASSENGER, Kind.HOLLOW_CHEST, this::lodger);
        pair(Kind.PASSENGER, Kind.SPARE_HANDS, this::driver);
        pair(Kind.EMBER_HEART, Kind.SWARM, this::cinders);
    }

    private void pair(Kind a, Kind b, Pair p) {
        float t = Pairs.come(o, a, b);
        if (t >= 0) {
            PairsMotes.ready();
            p.grow(t);
        }
    }

    // ------------------------------------------------------------------ how they are drawn

    private PairsLooks on(int joint) {
        on = joint;
        q.on(joint);
        return this;
    }

    private void fill(Form f, Paint p) {
        q.puts.add(new Sculpt.Put(on, f, p, Sculpt.Mode.FILL));
    }

    /** The colour something gets that was put there with another; the same, or {@link Sculpt#NONE} for as if it had never been put there. */
    private interface Dye {
        int at(float x, float y, float z, int was);
    }

    /** Dyes whatever has one of these colours. */
    private void dye(Dye d, int... colours) {
        for (int i = 0; i < q.puts.size(); i++) {
            dye(i, (x, y, z, was) -> {
                for (int c : colours) {
                    if (c == was) {
                        return d.at(x, y, z, was);
                    }
                }
                return was;
            });
        }
    }

    /** Dyes what one of the {@link Growths} put there: whatever it puts there by itself. */
    private void dye(Kind k, Dye d) {
        Sculpt alone = new Sculpt();
        for (int j = 0; j < Look.JOINTS; j++) {
            alone.joint(0, 0, 0);
        }
        Growths.over(alone, new Outfit().grow(k, o.grown(k)), coat, scarf, near);
        List<Sculpt.Put> its = alone.puts;
        int i = q.puts.size() - 1;
        for (int n = its.size() - 1; n >= 0; n--) {
            int found = i;
            while (found >= 0 && !same(its.get(n), q.puts.get(found))) {
                found--;
            }
            if (found >= 0) {
                dye(found, d);
                i = found - 1;
            }
        }
    }

    private void dye(int put, Dye d) {
        Sculpt.Put p = q.puts.get(put);
        if (p.mode() != Sculpt.Mode.CUT) {
            q.puts.set(put, new Sculpt.Put(p.joint(), p.form(), (x, y, z) -> {
                int was = p.paint().at(x, y, z);
                return was == NONE ? NONE : d.at(x, y, z, was);
            }, p.mode()));
        }
    }

    private static boolean same(Sculpt.Put a, Sculpt.Put b) {
        Form f = a.form();
        Form g = b.form();
        if (a.joint() != b.joint() || a.mode() != b.mode() || f.x0() != g.x0() || f.y0() != g.y0() || f.z0() != g.z0() || f.x1() != g.x1() || f.y1() != g.y1()
                || f.z1() != g.z1()) {
            return false;
        }
        for (int i = 0; i < 60; i++) { // two fields may share their box
            float x = f.x0() + (f.x1() - f.x0()) * hash(i, 1, 1);
            float y = f.y0() + (f.y1() - f.y0()) * hash(i, 2, 1);
            float z = f.z0() + (f.z1() - f.z0()) * hash(i, 3, 1);
            if (f.solid().at(x, y, z) <= 0 != g.solid().at(x, y, z) <= 0) {
                return false;
            }
        }
        return true;
    }

    /** Whether what spreads over a surface in patches has got to a point. */
    private static boolean spread(float x, float y, float z, float t) {
        return noise(x * 0.24f + 5, y * 0.24f, z * 0.24f) < 0.27f + t * 0.75f;
    }

    /** A bent rod through some points, as far as it has grown; each piece gets thinner. */
    private void bent(float[][] way, float how, float r0, float r1, Paint p) {
        int n = way.length - 1;
        for (int i = 0; i < n && how * n > i; i++) {
            float[] a = way[i];
            float[] b = Pairs.hand(way, Math.min(how, (i + 1f) / n - 1e-4f));
            q.put(rod(a[0], a[1], a[2], b[0], b[1], b[2], r0 + (r1 - r0) * i / n, r0 + (r1 - r0) * (i + 1) / n), p);
        }
    }

    private static Paint of(int colour) {
        return (x, y, z) -> colour;
    }

    private static Paint speckled(int often, int seldom, float share) {
        return (x, y, z) -> hash(Math.round(x * 1.5f), Math.round(y * 1.5f), Math.round(z * 1.5f)) < share ? seldom : often;
    }

    private static final Paint BARKS = (x, y, z) -> noise(x * 0.7f, y * 0.3f, z * 0.7f) > 0.55f ? BARKDARK : BARK;
    private static final Paint LEAVES = (x, y, z) -> noise(x, y, z) > 0.5f ? LEAF : LEAFDARK;
    private static final Paint FURS = (x, y, z) -> {
        float n = noise(x * 1.1f, y * 0.35f, z * 1.1f);
        return n > 0.62f ? FUR3 : n > 0.38f ? FUR : FUR2;
    };

    private int arm(int s) {
        return s > 0 ? ELBOW_L : ELBOW_R;
    }

    private int upper(int s) {
        return s > 0 ? SHOULDER_L : SHOULDER_R;
    }

    /** How far back the pack goes, or their coat if they left it behind. */
    static float behind(Outfit o) {
        return o.pack < 0 ? -4.6f : -3.6f - 5.7f * (0.72f + 0.55f * o.pack);
    }

    // ------------------------------------------------------------------ stone

    /** Cooling Crust: the stone is basalt, with lava in its cracks and at the fingers. */
    private void crust(float t) {
        Where hot = lines(0.24f, 0.24f, 0.24f, 0.2f);
        Where lava = lines(0.24f, 0.24f, 0.24f, 0.46f);
        dye(Kind.BOULDER, (x, y, z, was) -> !spread(x, y, z, t) ? was : hot.at(x, y, z) ? HOT : lava.at(x, y, z) ? LAVA : noise(x * 0.6f, y * 0.6f, z * 0.6f) > 0.55f
                ? BASALT : BASALT2);
        if (near || t < 0.35f) {
            return;
        }
        float how = since(t, 0.2f, 0.8f);
        for (int s = -1; s <= 1; s += 2) {
            on(arm(s));
            q.fill(rod(s * 9.4f, 21.8f, 2.4f, s * 9.6f, 21.6f - 2.9f * how, 2.6f, 1, 0.6f), LAVA);
            q.fill(ball(s * 9.6f, 21.4f - 3.4f * how, 2.6f, 0.85f), HOT);
        }
    }

    /** Golden Seams: the stone has been broken and mended, with gold in the cracks and stitches in the newest. */
    private void seams(float t) {
        Where seam = lines(0.14f, 0.14f, 0.14f, 0.26f);
        Where gold = lines(0.14f, 0.14f, 0.14f, 0.5f);
        dye(Kind.BOULDER, (x, y, z, was) -> was == HOT || was == LAVA || was == BASALT || was == BASALT2 || !spread(x, y, z, t) ? was
                : seam.at(x, y, z) ? SEAM : gold.at(x, y, z) ? GOLD : noise(x * 0.5f, y * 0.5f, z * 0.5f) > 0.5f ? MARBLE2 : MARBLE);
        float[][] stitches = {{-3, 41, 4.8f}, {-1.4f, 38.6f, 5.2f}, {0.2f, 36.4f, 5.2f}, {1.8f, 34, 5.2f}};
        on(WAIST);
        for (int i = 0; i < 4 && t > 0.3f + i * 0.15f; i++) {
            float[] p = stitches[i];
            q.put(rod(p[0] - 1.5f, p[1] + 0.7f, p[2], p[0] + 1.5f, p[1] - 0.7f, p[2] + 0.2f, 0.5f), CREAM);
        }
    }

    /** Loose Stone: where a slab has come off ({@link PairsMotes}) there is no stone any more. */
    private void looseStone(float t) {
        dye(Kind.BOULDER, (x, y, z, was) -> {
            for (int i = 0; i < PairsMotes.SLABS.length; i++) {
                float[] c = PairsMotes.SLABS[i];
                float r = c[6] * 0.95f * PairsMotes.off(i, t);
                if (r > 0 && len(x - c[0] + c[3] * 3.5f, y - c[1] + c[4] * 3.5f, z - c[2] + c[5] * 3.5f) < r + noise(x, y, z) - 0.5f) {
                    return NONE;
                }
            }
            return was;
        });
        if (near) {
            for (int s = -1; s <= 1; s += 2) {
                float off = 1.6f * since(t, 0, 0.5f);
                on(arm(s));
                q.put(egg(s * (11.2f + off), 31.4f, 0.4f, 0.8f, 2.6f, 2), (x, y, z) -> noise(x * 0.5f, y * 0.5f, z * 0.5f) > 0.6f ? MOSS : noise(x * 0.3f + 3,
                        y * 0.3f, z * 0.3f) > 0.5f ? STONE : STONE2);
            }
        }
    }

    /** Tide Rock: what the sea leaves on a rock. */
    private void tideRock(float t) {
        float[][] barnacles = {{WAIST, -4.6f, 42.6f, 3.6f, -0.2f, 0.3f, 1, 1.3f}, {WAIST, 4.8f, 33, 4.4f, 0.2f, 0, 1, 1.2f}, {NECK, 0, 58, 1.6f, 0, 1, 0.5f, 1.3f},
                {WAIST, -3, 40.8f, 4.4f, 0, 0, 1, 1},
                {SKIRT, -4, 22, 4, 0, 0, 1, 1.1f}, {WAIST, 6, 31.6f, 4, 0.4f, 0, 1, 0.9f}, {NECK, 2.4f, 57.4f, 0.6f, 0.3f, 1, 0.2f, 1}, {WAIST, -5.4f, 40.4f, 3.4f,
                        -0.3f, 0, 1, 0.9f},
                {KNEE_L, 3, 8, 2.6f, 0, 0.1f, 1, 1}, {NECK, -2.2f, 57.2f, 1, -0.3f, 1, 0.3f, 0.9f}, {SKIRT, -5.4f, 20.4f, 3.6f, -0.2f, 0, 1, 0.9f}};
        for (int i = 0; i < barnacles.length && t > i * 0.07f; i++) {
            float[] b = barnacles[i];
            float r = b[7];
            on((int) b[0]);
            q.put(rod(b[1], b[2], b[3], b[1] + b[4] * r, b[2] + b[5] * r, b[3] + b[6] * r, r, r * 0.6f), SHELL);
            q.put(ball(b[1] + b[4] * r * 1.6f, b[2] + b[5] * r * 1.6f, b[3] + b[6] * r * 1.6f, 0.48f), DARK);
        }
        on(WAIST);
        for (int i = 0; i < 9 && t > 0.1f + i * 0.08f; i++) { // mussels, in a cluster under the collarbone
            int row = i / 3;
            q.put(egg(5.4f + i % 3 * 1.5f - row * 0.6f, 42.4f - row * 1.9f, 3.2f - i % 3 * 0.5f, 0.75f, 1.5f, 0.75f), i % 2 == 0 ? MUSSEL2 : MUSSEL);
        }
        if (t > 0.45f) {
            starfish(since(t, 0.3f, 0.7f));
        }
        for (int k = 0; k < 2 && t > 0.3f + k * 0.3f; k++) {
            anemone(k == 0 ? -7.4f : 4, 47.5f, k == 0 ? 1 : -2.4f, since(t, k * 0.3f, 0.7f));
        }
        weeds(t);
    }

    /** It lies on the coat, bent the way that hangs. */
    private void starfish(float how) {
        on(SKIRT);
        q.put(field(-9, 18, 1, 0, 29, 9, (x, y, z) -> {
            float down = 29 - y;
            float rx = 5.9f + down * 0.16f;
            float rz = 4.2f + down * 0.13f;
            double off = (Math.hypot(x / rx, (z - 0.2f) / rz) - 1) * Math.min(rx, rz);
            float dx = x + 3.9f;
            float dy = y - 23.4f;
            double turn = Math.atan2(dy, dx) - 0.3;
            double arm = Math.abs(Math.IEEEremainder(turn, 2 * Math.PI / 5));
            double r = Math.hypot(dx, dy);
            return off > 0 && off < 1.9 && r < 4.1f * how && r * Math.sin(arm) < 1.45 - r * 0.2;
        }), (x, y, z) -> Math.hypot(x + 3.9f, y - 23.4f) % 1.7 < 0.6 ? YELLOW : Look.OCHRE);
    }

    private void anemone(float x, float y, float z, float how) {
        on(WAIST);
        q.put(rod(x, y - 1, z, x, y + 1.6f * how, z, 1.5f, 1.3f), Look.MAROON);
        for (int i = 0; i < 9; i++) {
            float a = i * 0.7f;
            float c = (float) Math.cos(a);
            float n = (float) Math.sin(a);
            float out = 0.8f + 1.4f * how;
            q.put(rod(x + c, y + 1.6f * how, z + n, x + c * out, y + (1.8f + 1.8f * hash(i, 5, 3)) * how, z + n * out, 0.55f, 0.48f), i % 2 == 0 ? CORAL : PINK);
        }
    }

    /** Weed that hangs from the arms. */
    private void weeds(float t) {
        for (int s = -1; s <= 1; s += 2) {
            for (int j = 0; j < 6; j++) {
                float x = s * (6.8f + j * 0.6f);
                float z = -1.6f + j % 3 * 1.4f;
                float top = 37 - j * 2;
                on(top > 33 ? upper(s) : arm(s));
                int beads = Math.round((near ? 4 : 7 + j * 3 % 5) * since(t, j * 0.06f, 0.6f));
                for (int i = 0; i < beads; i++) {
                    float bx = x + (float) Math.sin(i * 0.7f + j) * 0.6f;
                    float bz = z + (float) Math.cos(i * 0.5f) * 0.4f - (s > 0 ? 1 : 0);
                    q.fill(ball(bx, top - i * 0.95f, bz, 0.6f), (i + j) % 3 == 0 ? MOSS : WEED);
                }
            }
        }
    }

    // ------------------------------------------------------------------ what lives and grows on them

    /** Aquarium: the sea in them is clear, and things live in it. */
    private void aquarium(float t) {
        dye(Kind.TIDAL_BLOOD, (x, y, z, was) -> {
            if (!spread(x, y, z, t)) {
                return was;
            }
            if (y > 34 + (float) Math.sin(x * 0.5f + z * 0.4f) * 0.9f) {
                return GLASSY;
            }
            return noise(x * 0.7f, y * 0.2f, z * 0.7f) > 0.66f ? WEED : noise(x * 0.9f, y * 0.9f, z * 0.9f) > 0.72f ? CORAL
                    : hash(Math.round(x * 1.5f), Math.round(y * 1.5f), Math.round(z * 1.5f)) < 0.03f ? GLEAM : AQUA;
        });
        float[][] corals = {{-7.4f, 45, 1.6f, 4}, {-8.6f, 45, -1, 5.4f}, {-6.4f, 45.4f, -2, 3.4f}};
        on(WAIST);
        for (int i = 0; i < 3; i++) {
            float how = since(t, i * 0.15f, 0.6f);
            if (how > 0.2f) {
                float x = corals[i][0];
                float y = corals[i][1];
                float z = corals[i][2];
                float h = corals[i][3] * how;
                q.put(rod(x, y, z, x - 0.6f, y + h * 0.6f, z, 0.75f, 0.65f), CORAL);
                q.put(rod(x - 0.6f, y + h * 0.6f, z, x - 0.2f, y + h, z, 0.65f, 0.55f), CORAL);
                q.put(rod(x - 0.6f, y + h * 0.6f, z, x - 2, y + h * 0.95f, z + 0.4f, 0.6f), CORAL);
            }
        }
        on(ELBOW_R);
        for (int k = 0; k < 2 && !near; k++) { // from the wrist, clear of the hand
            for (int i = 0; i < Math.round((6 - k) * since(t, 0.2f + k * 0.2f, 0.6f)); i++) {
                q.fill(ball(-10.9f + k * 0.6f - (float) Math.sin(i * 0.8f) * 0.6f, 27 - i, k == 0 ? 2.4f : -0.4f, 0.6f), WEED);
            }
        }
    }

    /** Rain Garden: what comes up on bark that is always wet. */
    private void rainGarden(float t) {
        dye((x, y, z, was) -> y < 52 && spread(x, y, z, t) && noise(x * 0.5f + 3, y * 0.5f, z * 0.5f) > 0.5f ? MOSS : was, BARK, BARKDARK);
        dye((x, y, z, was) -> t > 0.15f && y > 39 && z > -4 && Math.abs(x) < 13 ? NONE : was, MIST);
        for (int s = -1; s <= 1; s += 2) {
            on(WAIST);
            for (int j = 0; j < 7; j++) { // moss creeps down their front
                for (int i = 0; i < Math.round((6 + j * 5 % 6) * since(t, 0, 0.9f)); i++) {
                    q.fill(ball(s * (3.2f + j * 0.75f) + (float) Math.sin(i + j) * 0.3f, 41.6f - i - j % 2, 4.9f - j * 0.32f, 0.62f), (i + j) % 3 == 0 ? LEAF : MOSS);
                }
            }
            shroom(s * 8.2f, 46, 1.4f, 3.4f, 2.8f, CORAL, since(t, 0.05f, 0.5f));
            shroom(s * 5.8f, 46.4f, -1.6f, 4.6f, 2, Look.OCHRE, since(t, 0.2f, 0.5f));
            shroom(s * 10.4f, 45, -1, 2.2f, 1.9f, s > 0 ? Look.OCHRE : CORAL, since(t, 0.35f, 0.5f));
            for (int k = 0; k < 3 && t > 0.15f + k * 0.15f; k++) {
                fern(s, k * 0.9f - 0.7f, since(t, k * 0.15f, 0.7f));
            }
            if (t > 0.6f) {
                flower(s * 6.6f, 47.6f, 4.4f, s > 0 ? PINK : CREAM, YELLOW);
            }
            if (t > 0.75f) {
                flower(s * 9.4f, 43.4f, 3.6f, s > 0 ? CREAM : YELLOW, Look.OCHRE);
            }
        }
        on(NECK);
        shroom(-2.6f, 57, -1, 2.6f, 1.7f, CORAL, since(t, 0.3f, 0.5f));
        shroom(0.4f, 57.8f, -2, 3.6f, 2.2f, Look.OCHRE, since(t, 0.5f, 0.5f));
    }

    private void shroom(float x, float y, float z, float high, float wide, int cap, float how) {
        if (how <= 0) {
            return;
        }
        float h = high * (0.4f + 0.6f * how);
        float r = wide * (0.35f + 0.65f * how);
        q.put(rod(x, y - 0.6f, z, x, y + h, z, 0.75f, 0.6f), CREAM);
        q.put(egg(x, y + h, z, r, r * 0.85f, r).where((a, b, c) -> b > y + h - 0.4f), speckled(cap, CREAM, 0.16f));
    }

    private void flower(float x, float y, float z, int petals, int heart) {
        for (int i = 0; i < 5; i++) {
            float a = i * 1.257f;
            q.put(ball(x + (float) Math.cos(a) * 1.3f, y + (float) Math.sin(a) * 1.3f, z, 0.85f), petals);
        }
        q.put(ball(x, y, z + 0.5f, 0.8f), heart);
    }

    /** A frond that goes up from a shoulder and out, and bends over. */
    private void fern(int s, float to, float how) {
        float c = (float) Math.cos(to);
        float n = (float) Math.sin(to);
        float[] p = {s * 9, 45.6f, -1.5f};
        for (int j = 1; j < 9; j++) {
            float u = j / 8f * (0.4f + 0.6f * how);
            float[] e = {s * (9 + u * 8 * c), 45.6f + (float) Math.sin(u * 2.5f) * 7, -1.5f + u * 8 * n - u * 2};
            q.fill(rod(p[0], p[1], p[2], e[0], e[1], e[2], 0.48f), LEAFDARK);
            for (int w = -1; w <= 1; w += 2) {
                float l = w * 2.2f * (1 - j / 8f * 0.7f) * (0.5f + 0.5f * how);
                q.fill(rod(e[0], e[1], e[2], e[0] + s * n * l, e[1] - 0.7f, e[2] + c * l, 0.5f, 0.42f), j % 2 == 0 ? LEAFDARK : LEAF);
            }
            p = e;
        }
    }

    /** Briar: the quills are canes with roses at their ends, and one winds round the body. */
    private void briar(float t) {
        dye((x, y, z, was) -> y <= 25 || !spread(x, y, z, t) ? was : noise(x * 0.5f, y * 0.5f, 1) > 0.5f ? BARKDARK : STEM, QUILL);
        dye((x, y, z, was) -> y <= 25 || !spread(x, y, z, t) ? was : LEAFDARK, QUILLDARK);
        float g = o.grown(Kind.QUILLS);
        int[][] roses = {{0, 1}, {4, -1}, {7, 1}, {3, -1}, {6, 1}, {8, -1}, {5, 0}, {1, 0}, {11, 1}, {10, -1}, {8, 0}, {2, 1}, {13, -1}};
        for (int i = 0; i < roses.length; i++) {
            float[] c = Pairs.quill(roses[i][0], roses[i][1], g);
            float how = since(t, i * 0.05f, 0.45f);
            if (c == null || how <= 0) {
                continue;
            }
            on((int) c[0]);
            rose(c[4], c[5], c[6], near ? 1.3f : 2.1f - i % 3 * 0.2f, how);
            if (i % 2 == 0 && t > 0.3f) {
                q.fill(egg((c[1] + c[4]) / 2, (c[2] + c[5]) / 2 + 0.5f, (c[3] + c[6]) / 2, 1.4f, 0.6f, 1), LEAFDARK);
            }
        }
        if (near) {
            thorns(t);
        }
        on(WAIST);
        float[] was = null;
        for (int i = 0; i < 46 * since(t, 0, 0.8f); i++) {
            float a = i * 0.3f;
            float[] e = {(float) Math.cos(a) * (7.3f - i * 0.02f), 28.5f + i * 0.37f, (float) Math.sin(a) * 5.3f};
            if (was != null) {
                q.fill(rod(was[0], was[1], was[2], e[0], e[1], e[2], 0.6f), STEM);
            }
            if (i % 5 == 2) {
                q.fill(egg(e[0] * 1.12f, e[1] + 0.4f, e[2] * 1.12f, 1.2f, 0.6f, 1.2f), i % 2 == 0 ? LEAF : LEAFDARK);
            }
            was = e;
        }
        if (t > 0.6f) {
            rose(3.6f, 44.6f, 5.2f, 1.7f, since(t, 0.5f, 0.5f));
        }
    }

    /** What they see of the briar themselves: a stem that winds up each forearm, with thorns on it, and a leaf or two. */
    private void thorns(float t) {
        for (int s = -1; s <= 1; s += 2) {
            on(s > 0 ? ELBOW_L : ELBOW_R);
            float[] was = null;
            for (int i = 0; i <= 30 * since(t, 0, 0.7f); i++) {
                float k = i / 30f;
                float a = s * (0.8f + k * 8.5f);
                float cx = s * (9.3f - 0.6f * k);
                float cz = 1.9f - 1.4f * k;
                float out = 2.65f + 0.25f * (float) Math.sin(i * 1.3f);
                float[] e = {cx + (float) Math.cos(a) * out, 24.6f + 9 * k, cz + (float) Math.sin(a) * out};
                if (was != null) {
                    q.put(rod(was[0], was[1], was[2], e[0], e[1], e[2], 0.42f), STEM);
                }
                if (i % 3 == 1) {
                    q.put(rod(e[0], e[1], e[2], e[0] + (float) Math.cos(a) * 1.25f, e[1] - 0.5f, e[2] + (float) Math.sin(a) * 1.25f, 0.36f, 0.16f), i % 2 == 0 ? BARKDARK : Look.MAROON);
                }
                if (i % 9 == 5) {
                    q.put(egg(e[0] + (float) Math.cos(a) * 0.7f, e[1] + 0.4f, e[2] + (float) Math.sin(a) * 0.7f, 0.8f, 0.35f, 1), LEAFDARK);
                }
                was = e;
            }
        }
    }

    /** First a green bud with a red point, then it opens. */
    private void rose(float x, float y, float z, float wide, float how) {
        float r = wide * (0.5f + 0.5f * how);
        if (how < 0.4f) {
            q.put(ball(x, y, z, r), (a, b, c) -> b > y + r * 0.2f ? Look.RED : LEAFDARK);
            return;
        }
        q.put(egg(x, y - r * 0.8f, z, r * 1.25f, 0.6f, r * 1.25f), LEAFDARK);
        q.put(ball(x, y, z, r), (a, b, c) -> Math.sin(Math.atan2(c - z, a - x) * 2 + len(a - x, b - y, c - z) * 3.2 + (b - y) * 2) > 0.1 ? Look.RED : Look.MAROON);
    }

    /** Stag: the horns are wood and put out short branches. */
    private void stag(float t) {
        dye(Kind.RAM_BROW, (x, y, z, was) -> {
            if (y <= 50) {
                return was;
            }
            float left = 1 - since(t, 0.2f, 0.5f); // how much there still is of the curl
            return Math.abs(x) > 9.2f + 6 * left || y > 61 + 4 * left || z < -5 - 7 * left ? NONE : spread(x, y, z, t * 1.6f) ? BARKS.at(x, y, z) : was;
        });
        on(NECK);
        float how = since(t, 0.15f, 0.7f);
        for (int s = -1; s <= 1 && how > 0; s += 2) {
            // Out of a high collar they go straight up, and branch above it.
            boolean collar = Pairs.wrapped(o);
            float[][] stem = collar ? new float[][]{{s * 4.4f, 59, 0}, {s * 4.7f, 62, -0.8f}, {s * 5.4f, 64.6f, -0.8f}, {s * 7.2f, 67.4f, 0.2f}}
                    : new float[][]{{s * 5, 59, 0}, {s * 7.2f, 61.4f, -1.8f}, {s * 8.7f, 64.2f, -1.4f}, {s * 8.4f, 67, 0.2f}};
            bent(stem, how, 1.35f, 0.6f, BARKS);
            float[][] ends = collar ? new float[][]{{s * 3.6f, 65.6f, 1.2f}, {s * 9.4f, 66, -1}, stem[3]} : new float[][]{{s * 5.8f, 64.8f, 1.6f}, {s * 11.4f, 66.2f,
                    -0.4f}, stem[3]};
            for (int i = 0; i < 3; i++) {
                float out = i == 2 ? how : since(t, 0.4f + i * 0.15f, 0.4f);
                if (out > 0 && i < 2) {
                    bent(new float[][]{stem[i + 1], ends[i]}, out, 0.8f, 0.55f, BARKS);
                }
                if (out == 1 && t > 0.75f) {
                    q.put(egg(ends[i][0], ends[i][1] + 0.6f, ends[i][2], 1.1f, 0.75f, 1.1f), LEAVES);
                }
            }
            for (int i = 0; i < 4 * since(t, 0.4f, 0.4f); i++) {
                q.fill(ball(s * 8.6f, 61.6f - i * 0.85f, -1.8f, 0.6f), i % 2 == 0 ? MOSS : LEAFDARK);
            }
        }
    }

    // ------------------------------------------------------------------ fur and skins

    /** Billy Goat: fur down to the hooves, a mane, a beard. The tail moves by itself ({@link PairsMotes}). */
    private void billyGoat(float t) {
        for (int i = 0; i < 64 * since(t, 0, 0.7f); i++) {
            float u = i * 5 % 8 / 8f;
            float a = i * 2.4f;
            float x = (float) Math.cos(a) * (8.6f - u * 1.5f);
            float z = (float) Math.sin(a) * (5.2f - u * 0.6f) - 0.4f;
            on(WAIST);
            tuft(x, 47.2f - u * 7, z, (float) Math.cos(a) * 0.4f, (float) Math.sin(a) * 0.4f, 3.6f, 1.05f);
        }
        on(NECK);
        for (int i = 0; i < 7; i++) {
            float long_ = 0.35f + 0.65f * since(t, 0, 0.8f);
            q.put(rod((i - 3) * 0.75f, 47.8f, 4, (i - 3) * 0.35f, 47.8f - (6.2f + (3 - Math.abs(i - 3)) * 1.1f) * long_, 4 + 2.6f * long_, 0.8f, 0.45f), i % 2 == 0
                    ? WOOL : WOOL2);
        }
        if (t > 0.12f) {
            goatLegs(t);
        }
    }

    private void tuft(float x, float y, float z, float dx, float dz, float l, float r) {
        q.put(rod(x, y, z, x + dx * l, y - l * 0.9f, z + dz * l, r, 0.4f), FURS);
    }

    private void goatLegs(float t) {
        float hem = 11 + 18 * since(t, 0.1f, 0.75f); // the coat stops where the fur starts, higher and higher
        on(SKIRT);
        q.cut(field(-12, 0, -12, 12, 30, 12, (x, y, z) -> y < hem - 1 || y < hem + 1 && noise(x * 0.8f, 1, z * 0.8f) > 0.5f));
        boolean all = hem > 27;
        if (all) {
            on(HIPS);
            q.put(egg(0, 27.6f, 0, 6.6f, 4, 4.8f), FURS);
        }
        for (int s = -1; s <= 1; s += 2) {
            float[][] leg = {{s * 3.4f, 26, 0}, {s * 4.3f, 16, 2.6f}, {s * 4.3f, 8.6f, -3.4f}, {s * 4.3f, 2.8f, -0.4f}};
            float[][] thick = {{4.2f, 3}, {2.9f, 1.8f}, {1.8f, 1.5f}};
            int[] tufts = {30, 18, 8};
            float[] lengths = {2.8f, 2, 1.2f};
            on(s > 0 ? KNEE_L : KNEE_R);
            q.cut(box(-12, -1, -14, 12, 14, 12));
            on(s > 0 ? FOOT_L : FOOT_R);
            q.cut(box(-12, -1, -12, 12, 12, 12));
            on(s > 0 ? CALF_L : CALF_R);
            q.cut(box(-12, -1, -14, 12, 18, 12));
            for (int k = 0; k < 3; k++) {
                float[] a = leg[k];
                float[] b = leg[k + 1];
                on(k == 0 ? s > 0 ? HIP_L : HIP_R : s > 0 ? KNEE_L : KNEE_R);
                float top = k == 0 && !all ? hem + 1.5f : 99;
                q.put(rod(a[0], a[1], a[2], b[0], b[1], b[2], thick[k][0], thick[k][1]).where((x, y, z) -> y < top), FURS);
                for (int i = 0; i < tufts[k]; i++) {
                    float turn = i * 2.4f;
                    float u = i % 7 / 7f;
                    float r = thick[k][0] - 0.2f + (thick[k][1] - thick[k][0]) * u;
                    float c = (float) Math.cos(turn);
                    float n = (float) Math.sin(turn);
                    float y = a[1] + (b[1] - a[1]) * u;
                    if (y < top) {
                        tuft(a[0] + (b[0] - a[0]) * u + c * r, y, a[2] + (b[2] - a[2]) * u + n * r, c * 0.28f, n * 0.28f, lengths[k], 0.85f);
                    }
                }
            }
            // The knee is whole however it bends.
            on(s > 0 ? KNEE_L : KNEE_R);
            q.put(ball(s * 4.2f, 15.6f, 2.2f, 3.1f), FURS);
            for (int i = 0; i < 8; i++) {
                float c = (float) Math.cos(i * 0.785f);
                float n = (float) Math.sin(i * 0.785f);
                q.put(rod(s * 4.3f + c * 1.3f, 4, -0.4f + n * 1.3f, s * 4.3f + c * 2.3f, 1.9f, -0.4f + n * 2.3f, 0.8f, 0.5f), WOOL2);
            }
            on(s > 0 ? FOOT_L : FOOT_R);
            for (int k = -1; k <= 1; k += 2) {
                q.put(rod(s * 4.3f + k * 1.1f, 1.4f, 0.2f, s * 4.3f + k * 1.25f, 1, 3.4f, 1.35f, 0.95f), HOOF);
            }
        }
    }

    private static final int[] PATCHES = {WOOL2, 0xd3b48a, 0xc4b48c, 0xc19c86, Look.OCHRE, 0x8fa39a, 0xb9857f};

    /** Patchwork: every old skin is sewn onto the next. */
    private void patchwork(float t) {
        dye(Kind.MOULT, (x, y, z, was) -> {
            float u = (float) Math.atan2(x, z) * 2.2f + noise(x * 0.2f, y * 0.2f, z * 0.2f) * 1.6f;
            float v = y * 0.13f + noise(z * 0.2f, x * 0.2f, y * 0.1f) * 1.4f;
            int i = (int) Math.floor(u);
            int j = (int) Math.floor(v);
            if (hash(i, j, 9) > 0.15f + t) {
                return was;
            }
            // Along two of its sides it is sewn on, a stitch here and one there.
            boolean upright = u - i < 0.2f;
            if ((upright || v - j < 0.09f) && Math.floorMod((int) Math.floor((upright ? y : u * 5) * 0.75f), 2) == 0) {
                return HOOD;
            }
            return PATCHES[(int) (hash(i, j, 3) * 7)];
        });
        if (t > 0.4f) { // the needle still hangs in it
            on(WAIST);
            q.fill(rod(-7.6f, 45, -4, -11.6f, 51, -7, 0.5f), CREAM);
            q.fill(rod(-11.6f, 51, -7, -13.6f, 49, -7.6f, 0.65f, 0.45f), 0xc4ccd2);
        }
    }

    // ------------------------------------------------------------------ storm, gas, holes and fire

    /** Thunderhead: the cloud is dark and towers up behind their head. Its lightning goes with the charge ({@link PairsMotes}). */
    private void thunderhead(float t) {
        dye((x, y, z, was) -> {
            float h = y + noise(x * 0.4f, y * 0.4f, z * 0.4f) * 4;
            return !spread(x, y, z, t * 1.4f) ? was : h < 46.5f ? CLOUD3 : y < 50 ? CLOUD2 : CLOUD;
        }, MIST);
        if (Pairs.wrapped(o)) {
            return;
        }
        // Heaps that run into each other, the lower ones first.
        float[][] heaps = {{-6.4f, 51.5f, -8.4f, 4.4f}, {6.6f, 52, -8.6f, 4.7f}, {0.4f, 54, -9.8f, 5}, {-4.4f, 58, -10, 3.7f}, {3.8f, 59.4f, -10.4f, 4.4f}, {1.4f,
                63.6f, -10.8f, 3.3f}, {9.4f, 57.6f, -9.6f, 2.9f}};
        float[] how = new float[heaps.length];
        for (int i = 0; i < heaps.length; i++) {
            how[i] = since(t, i * 0.09f - 0.1f, 0.37f);
        }
        Where cloud = (x, y, z) -> {
            float full = 0;
            for (int i = 0; i < heaps.length; i++) {
                float[] c = heaps[i];
                float r = c[3] * how[i] * 1.5f;
                float d = r <= 0 ? 1 : len(x - c[0], y - c[1], z - c[2]) / r;
                full += d < 1 ? (1 - d * d) * (1 - d * d) : 0;
            }
            return full > 0.1f && full + (noise(x * 0.42f, y * 0.42f, z * 0.42f) - 0.5f) * 0.5f + (noise(x * 0.9f, y * 0.9f, z * 0.9f) - 0.5f) * 0.2f > 0.3f;
        };
        on(PACK);
        fill(field(-15, 46, -18, 16, 73, -4, cloud), (x, y, z) -> {
            // Lit from above, each heap by itself.
            float h = noise(x * 0.3f, y * 0.3f, z * 0.3f) * 5 + (y - 50) * 0.22f + (cloud.at(x, y + 2, z) ? -1.6f : 1);
            return h < 2.4f ? CLOUD3 : h < 4.6f ? CLOUD2 : CLOUD;
        });
    }

    /** Saint Elmo's Fire: here and there a quill's dark part shines a little. The flames at their points go with the charge ({@link PairsMotes}). */
    private void elmo(float t) {
        dye((x, y, z, was) -> y > 25 && hash(Math.round(x / 4), Math.round(y / 5), Math.round(z / 4)) < 0.05f + 0.25f * t ? CHARGE : was, QUILLDARK);
    }

    /** Sails: the sacs blow the wings up through a tube over each shoulder. The wings are in {@link ExtrasWings}. */
    private void sails(float t) {
        float r = 0.55f + 0.4f * t;
        for (int s = -1; s <= 1; s += 2) {
            on(WAIST);
            q.fill(rod(s * 4.4f, 45, -6.5f, s * 6.6f, 43.4f, -3, r), SACVEIN);
            on(upper(s));
            q.fill(ball(s * 6.7f, 43.2f, -2.8f, r + 0.15f), SACVEIN);
            float to = since(t, 0, 0.6f);
            q.fill(rod(s * 6.7f, 43.2f, -2.8f, s * (6.7f + 1.9f * to), 43.2f - 8.6f * to, -2.8f + 1.2f * to, r, r * 0.8f), SACVEIN);
        }
    }

    /** Jellyfish: the sacs are clear bells, and thin threads hang straight down from them. */
    private void jellyfish(float t) {
        float g = Math.min(1, 0.12f + o.grown(Kind.FLOATER_SACS));
        dye((x, y, z, was) -> {
            if (!spread(x, y, z, t * 1.5f)) {
                return was;
            }
            for (float[] c : PairsMotes.SACS) {
                float r = c[3] * g;
                if (len(x - c[0], y - c[1], z - c[2]) < r + 0.5f) {
                    float under = c[1] - r * 0.5f;
                    return y < under ? NONE : y < under + 0.7f ? GILL : Math.abs(Math.sin(Math.atan2(z - c[2], x - c[0]) * 3)) < 0.16 ? GILL : y > c[1] + r * 0.55f
                            ? SAC : BELL;
                }
            }
            return was;
        }, SAC, SACVEIN);
        float back = behind(o);
        for (int k = 0; k < PairsMotes.SACS.length; k++) {
            float[] c = PairsMotes.SACS[k];
            float r = c[3] * g;
            on(WAIST);
            for (int i = 0; i < 12 && t > 0.1f; i++) { // the hem of the bell
                float x = (float) Math.cos(i * 0.5236f) * r;
                float z = (float) Math.sin(i * 0.5236f) * r;
                q.fill(rod(c[0] + x * 0.84f, c[1] - r * 0.45f, c[2] + z * 0.84f, c[0] + x * 0.94f, c[1] - r * 0.5f - (1.2f + i % 2) * since(t, 0, 0.6f),
                        c[2] + z * 0.94f, 0.75f, 0.5f), i % 2 == 0 ? BELL : SAC);
            }
            on(PACK);
            for (int i = 0; i < 4 && o.body == null; i++) { // what is worn is over the threads
                float w = i * 1.57f + k;
                float x = c[0] * 0.8f + (float) Math.cos(w) * r * 0.45f;
                float z = Math.min(back - 0.5f, c[2] + (float) Math.sin(w) * r * 0.5f);
                float l = (15 + hash(i, k, 1) * 13) * since(t, 0, 1);
                float[] p = {x, c[1] - r * 0.4f, z};
                for (int j = 1; j <= 16; j++) {
                    float u = j / 16f;
                    float[] e = {x + (float) Math.sin(u * 7 + i * 2 + k) * 0.75f, c[1] - r * 0.4f - l * u, z - (float) Math.sin(u * 3) * 0.6f};
                    q.put(rod(p[0], p[1], p[2], e[0], e[1], e[2], i == 0 ? 0.9f - 0.4f * u : 0.48f), j == 16 ? GLEAM : i == 0 ? j % 2 == 0 ? BELL : SAC : THREAD);
                    p = e;
                }
            }
        }
    }

    /** Bone Organ: a rim of bone round the hole, with short pipes, and a few more behind the shoulders. */
    private void organ(float t) {
        float wide = Pairs.hole(o);
        float back = behind(o) - 0.4f;
        int behind = o.pack < 0 ? WAIST : PACK;
        for (int k = 0; k < 2; k++) {
            float z0 = k == 0 ? back : 4.6f;
            float round = 6.4f * since(t, -0.2f, 0.7f); // it closes from below, both ways
            on(k == 0 ? behind : WAIST);
            q.put(egg(0, 37.6f, z0, wide + 1.1f, wide + 1.1f, 1.5f).where((x, y, z) -> Math.hypot(x, y - 37.6f) > wide - 0.1f && Math.abs(Math.atan2(x,
                    37.6f - y)) < round), BONE);
        }
        for (int i = 0; i < 8 && t > 0.2f + i * 0.06f; i++) {
            float c = (float) Math.cos(i * 0.785f + 0.39f);
            float n = (float) Math.sin(i * 0.785f + 0.39f);
            q.put(rod(c * (wide + 0.7f), 37.6f + n * (wide + 0.7f), 4.8f, c * (wide + 1.7f), 37.6f + n * (wide + 1.7f), 6.4f, 0.8f, 0.7f), BONE2);
            q.put(ball(c * (wide + 1.85f), 37.6f + n * (wide + 1.85f), 6.9f, 0.55f), DARK);
        }
        on(behind);
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 3; i++) {
                float how = since(t, 0.15f + i * 0.15f, 0.5f);
                if (how <= 0) {
                    continue;
                }
                float x0 = s * PairsMotes.PIPES[i][0];
                float z0 = back + i * 0.9f;
                float h = 43.5f + (PairsMotes.PIPES[i][1] - 43.5f) * how;
                q.put(rod(x0, 43.4f, z0, s * 2.4f, 39.4f, back + 0.2f, 0.8f, 0.65f), BONE2);
                q.put(field(x0 - 2, 42.5f, z0 - 2, x0 + 2, h, z0 + 2, (x, y, z) -> Math.hypot(x - x0, z - z0) < (y > h - 0.8f ? 1.15f : 0.95f)),
                        (x, y, z) -> y > h - 1.4f && Math.hypot(x - x0, z - z0) < 0.6f || z < z0 - 0.3f && Math.abs(x - x0) < 0.4f && Math.abs(y - h + 4.2f) < 0.7f
                                ? DARK : Math.floorMod((int) Math.floor(y + x0), 5) == 0 ? BONE2 : BONE);
            }
        }
    }

    /** Undertow: what comes loose goes round the hole and in; the last of it, close to the coat. */
    private void undertow(float t) {
        float wide = Pairs.hole(o);
        on(WAIST);
        fill(field(-10, 27, 3.5f, 10, 48, 7, (x, y, z) -> {
            float r = (float) Math.hypot(x, y - 37.6f);
            if (r < wide + 0.3f || r > wide + 0.8f + 4.8f * t || Math.abs(z - (5.3f + (r - 4) * 0.06f)) > 0.5f) {
                return false;
            }
            return Math.cos(2 * (Math.atan2(y - 37.6f, x) + Math.log(r) * 2.6)) > 0.5 + r * 0.012 && hash(Math.round(x * 1.5f), Math.round(y * 1.5f),
                    1) < 0.85f - (r - wide) * 0.06f;
        }), (x, y, z) -> {
            float c = hash(Math.round(x * 1.5f) + 5, Math.round(y * 1.5f), 1);
            return c < 0.08f ? STAR : c < 0.55f ? coat : c < 0.75f ? Look.LEATHER : Look.PURPLE;
        });
    }

    /** Lodger: somebody small looks out of the hole, with their hands on its edge. */
    private void lodger(float t) {
        float k = 1.08f * Pairs.hole(o) / 3.9f;
        float y0 = 37.2f;
        float z0 = 1 + 1.2f * since(t, 0, 0.5f); // it comes nearer
        on(WAIST);
        q.put(egg(0, y0, z0, 2.3f * k, 2.6f * k, 2 * k), VOID);
        if (t > 0.12f) {
            q.put(egg(0, y0 + 0.2f, z0 - 0.2f, 3.1f * k, 3.4f * k, 3.1f * k).where((x, y, z) -> !(z > z0 && Math.pow(x / (1.9 * k),
                    2) + Math.pow((y - y0 + 0.1) / (2.1 * k), 2) < 1)), HOOD);
        }
        for (int s = -1; s <= 1; s += 2) {
            q.put(ball(s * 0.95f * k, y0 + 0.2f, z0 + 1.9f * k, 0.62f), EYES);
            if (t > 0.45f) {
                float low = 37.6f - Pairs.hole(o);
                q.put(rod(s * 2.3f * k, low + 0.7f, 2, s * 2.6f * k, low + 0.6f, 5.8f, 0.85f, 0.75f), HOOD2);
                for (int i = -1; i <= 1; i++) {
                    q.put(rod(s * 2.6f * k + i * 0.8f, low + 0.8f, 5.9f, s * 2.6f * k + i * 0.8f, low - 1, 6.3f, 0.52f), Look.SKIN_TAN);
                }
            }
        }
        if (t > 0.75f) { // it has hung up a light
            q.put(rod(2.7f * k, 42, 4.4f, 2.7f * k, 40.6f, 4.4f, 0.4f), 0x8a7146);
            q.put(ball(2.7f * k, 39.9f, 4.5f, 0.85f), LAMP);
        }
    }

    /** Back-seat Driver: the passenger's small arms, one at the helmet, the other for whatever it is given. */
    private void driver(float t) {
        float how = Pairs.arms(t);
        on(WAIST);
        bent(Pairs.HOLDS, how, 0.95f, 0.7f, of(OLDHOOD));
        bent(Pairs.STEERS, how, 0.9f, 0.7f, of(OLDHOOD));
        float[] a = Pairs.hand(Pairs.HOLDS, how);
        float[] b = Pairs.hand(Pairs.STEERS, how);
        q.put(ball(a[0], a[1] + 0.4f, a[2], 1.05f), Look.SKIN);
        q.put(ball(b[0], b[1] + 0.4f, b[2], 1), Look.SKIN);
    }

    /** Cinders: they glow where they come apart, and never burn up. */
    private void cinders(float t) {
        float g = o.grown(Kind.SWARM);
        for (int j : ALL) {
            on(j);
            q.paint(field(-13, 0, -14, 13, 60, 8, (x, y, z) -> frays(x, y, z) < g + 0.05f + 0.2f * t), (x, y, z) -> {
                float c = hash(Math.round(x * 1.5f) + 8, Math.round(y * 1.5f), Math.round(z * 1.5f));
                return c < 0.16f ? HOT : c < 0.42f ? LAVA : CHAR;
            });
        }
        // Of what trails behind, some still glows.
        float reach = 4 + 7 * g;
        for (int j : new int[]{NECK, SHOULDER_L, SHOULDER_R, ELBOW_L, ELBOW_R, SKIRT}) {
            on(j);
            float y0 = j == NECK ? 50 : j == SKIRT ? 12 : j == ELBOW_L || j == ELBOW_R ? 22 : 34;
            int s = j == SHOULDER_L || j == ELBOW_L ? 1 : j == NECK || j == SKIRT ? 0 : -1;
            fill(field(s == 0 ? -6 : s * 9 - 2, y0, -4 - reach, s == 0 ? 6 : s * 9 + 2, y0 + (j == SKIRT ? 14 : j == NECK ? 8 : 11), -2, (x, y, z) ->
                    hash(Math.round(x * 1.5f) + 7, Math.round(y * 1.5f), Math.round(z * 1.5f))
                    < 0.05f * t * Math.pow(Math.max(0, 1 + (z + 2) / reach), 1.4)), (x, y, z) -> z > -6 ? HOT : LAVA);
        }
    }

    /** How grown a swarm has to be for a point to be eaten away, as {@link Delver} has it. */
    private static float frays(float x, float y, float z) {
        float ax = Math.abs(x);
        float w = y > 54 ? 0.75f : ax > 7 && y > 20 && y < 45 ? 0.25f + (45 - y) / 28 : y < 10 ? 0.22f : y < 29 ? 0.3f + (29 - y) / 26 : 0.14f;
        return (noise(x * 0.75f, y * 0.75f, z * 0.75f) * 0.65f + hash(Math.round(x * 1.5f), Math.round(y * 1.5f), Math.round(z * 1.5f)) * 0.35f) / (w * 0.62f);
    }
}
