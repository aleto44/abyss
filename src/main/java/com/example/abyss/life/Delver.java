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
import static com.example.abyss.life.Look.JOINTS;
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
 * The delver of the design workshop ({@code docs/game/mockups/delver.html}), in the joints everybody has: the relic helmet every one of
 * them is given, which feeds them and never comes off, a long coat, a pack; over that whatever has grown into them, as far as it has; and
 * over that what they wear ({@link Clothes}). Each augment says at every point how grown it has to be to be there.
 */
final class Delver {

    private static final int SOLE = 0x19130f, CANVAS = 0x7d6e50, PACKDARK = 0x5e523a, BEDROLL = 0x9b5b3b, GLOVE = 0x4a3426, GLASS = 0xa9e7ee, FADED = 0x8c8474,
            EMBER = glow(0xfff0b8, 1), VEIN = glow(0xff7a22, 0.8f), CHAR = 0x2b1a14, GILL = glow(0x46e6cf, 0.45f), STEAM = glow(0xf4fff8, 0.8f), SHELL = 0x8d9088, RIDGE = 0xc9c3b1,
            SUCKER = 0xd98d8f, BARK = 0x6a4a2f, BARKDARK = 0x4b3320, ROOT = 0xdcd1b6, MOSS = 0x6f8f3d, LEAF = 0x8fb24a, BONE = 0xeadfc8, SAC = glow(0xdccaf2, 0.2f), SACVEIN = 0x9f78c9,
            MEMBRANE = 0xf0b39a, MEMBVEIN = 0xc8806a, FIN = 0x2f7480, VOID = 0x1d1836, STAR = glow(0xe6e0ff, 0.9f), OLDHOOD = 0x7a6470, MIST = 0xcdd8de, RAIN = 0x7fb6d8, EYEGLOW = glow(0xffe9a8, 1),
            HELM = 0x7d7a68, HELMSEAM = 0x5a594d, HELMTRIM = 0xa98b4c, HELMDARK = 0x25241f, HOSE = 0x2e2a27, HELMGLOW = glow(0xc9f5cf, 0.7f);

    private static final int[] ALL = {HIPS, WAIST, NECK, SHOULDER_L, ELBOW_L, SHOULDER_R, ELBOW_R, HIP_L, KNEE_L, HIP_R, KNEE_R, SKIRT, PACK, CALF_L, CALF_R, FOOT_L, FOOT_R};

    private final Sculpt q;
    private final Outfit o;
    private final int coat;
    private final int scarf;

    private Delver(Sculpt q, Outfit o) {
        this.q = q;
        this.o = o;
        coat = fade(o.coat, o.wear * 0.55f);
        scarf = fade(o.scarf, o.wear * 0.4f);
    }

    /** Dresses the joints of a figure being made. */
    static void dress(Sculpt q, Look l) {
        Delver d = new Delver(q, l.outfit);
        for (int s = 1; s >= -1; s -= 2) {
            d.leg(s);
            d.arm(s);
        }
        d.torso(l);
        d.head(l);
        d.pack(0);
        d.grown();
        Clothes.over(q, l.outfit, () -> d.pack(1.8f));
        Wounds.over(q, l.outfit.wounds, l.outfit.bound, l.outfit.felt);
        Wounds.thread(q, l.outfit.thread);
    }

    /** Only what lasts: the helmet, the pack and the belt. */
    static void lasting(Sculpt q, Look l) {
        Delver d = new Delver(q, l.outfit);
        d.head(l);
        d.pack(0);
        d.belt();
    }

    /** A figure's colours with the lights of its helmet out. */
    static int[] dark(Figure f, int... others) {
        int[] pairs = java.util.Arrays.copyOf(others, others.length + 4);
        pairs[others.length] = HELMGLOW;
        pairs[others.length + 1] = HELMDARK;
        pairs[others.length + 2] = GLASS;
        pairs[others.length + 3] = 0x5d7472;
        return f.dyed(pairs);
    }

    /** Whether it is for their own eyes, from close by. */
    private boolean near;

    /** The forearms and what is on them, each on a joint at its elbow: the left, then the right. */
    static Figure arms(Look l) {
        return arms(l, false);
    }

    /** The upper arms, each on a joint at its elbow; they go on past the shoulder, which nobody sees of themselves. */
    static Figure uppers(Look l) {
        return arms(l, true);
    }

    private static Figure arms(Look l, boolean upper) {
        Sculpt q = new Sculpt();
        Sculpt whole = new Sculpt();
        for (int j = 0; j < JOINTS; j++) {
            whole.joint(0, 0, 0);
        }
        Delver d = new Delver(whole, l.outfit);
        d.near = true;
        d.arm(1);
        d.arm(-1);
        d.grown();
        Clothes.arms(whole, l.outfit);
        Wounds.over(whole, l.outfit.wounds, l.outfit.bound, false);
        Wounds.thread(whole, l.outfit.thread);
        q.joint(8.6f, 34, 0.4f);
        q.joint(-8.6f, 34, 0.4f);
        for (Sculpt.Put p : whole.puts) {
            int left = upper ? SHOULDER_L : ELBOW_L;
            if (p.joint() == left || p.joint() == (upper ? SHOULDER_R : ELBOW_R)) {
                q.puts.add(new Sculpt.Put(p.joint() == left ? 0 : 1, p.form(), p.paint(), p.mode()));
            }
        }
        for (int s = -1; upper && s <= 1; s += 2) {
            q.on(s > 0 ? 0 : 1).put(rod(s * 6.8f, 43, 0, s * 5, 52, -0.4f, 2.3f), l.outfit.body == Kind.GREATCOAT || l.outfit.body == Kind.ROBE ? Clothes.sleeve(l.outfit.body) : d.coat);
        }
        return q.finish(Look.CUBE);
    }

    /** The helmet by itself, new, on one joint under its middle. */
    static Figure helmet(float cube) {
        Outfit o = new Outfit();
        o.wear = 0;
        Sculpt whole = new Sculpt();
        for (int j = 0; j < JOINTS; j++) {
            whole.joint(0, 0, 0);
        }
        new Delver(whole, o).head(null);
        for (int s = -1; s <= 1; s += 2) { // in fine cubes the rims come out round, and past the glass
            whole.paint(rod(s * 1.45f, 52.4f, 5, s * 1.45f, 52.4f, 7, 1.15f), GLASS);
        }
        Sculpt q = new Sculpt();
        q.joint(0, 46, 0);
        for (Sculpt.Put p : whole.puts) {
            q.puts.add(new Sculpt.Put(0, p.form(), p.paint(), p.mode()));
        }
        return q.finish(cube);
    }

    /** The lining, and the brass round what one looks out through. */
    private static final int LINING = 0x3a2c22, LININGDARK = 0x2a2019;

    /**
     * The same from within, with nothing in it and two round holes to look out through, on the same joint. Its cubes have to be fine: it is seen from
     * a hand's breadth off.
     */
    static Figure within(float cube) {
        Sculpt q = new Sculpt();
        q.joint(0, 46, 0);
        // Wider outwards: what is before the glasses stands in nobody's sight.
        Where out = (x, y, z) -> z < 2 || Math.hypot(Math.abs(x) - 1.5f, y - 52.2f) > 2.3f + Math.max(0, z - 3.3f) * 0.95f;
        q.put(egg(0, 52.3f, 0.1f, 5.1f, 5.8f, 5.3f).shell(0.8f).where((x, y, z) -> y > 47.4f && out.at(x, y, z)),
                (x, y, z) -> Math.abs(x) < 0.3f && z < 1 || Math.abs(y - 53.4f) < 0.22f && z < 2 ? HELMSEAM : hashed(x, y, z) ? LININGDARK : LINING);
        // The rim that comes down past one's eyes.
        q.put(field(-6, 46, -6, 6, 48.2f, 6, (x, y, z) -> {
            double d = Math.hypot(x, z - 0.1);
            return y < 48 && d > 3.9 && d < 4.9;
        }), (x, y, z) -> y < 46.7f || y > 47.5f ? HELMTRIM : HELMDARK);
        // Brass round the glasses, and a nose between them.
        q.put(field(-5, 48, 3.2f, 5, 56, 4.7f, (x, y, z) -> {
            double d = Math.hypot(Math.abs(x) - 1.5f, y - 52.2f);
            return z > 3.3f && z < 3.65f && d > 2.3f && d < 2.62f;
        }), (x, y, z) -> hashed(x * 2, y * 2, z) ? 0x6e5a34 : 0x8a7040);
        return q.finish(cube);
    }

    private static boolean hashed(float x, float y, float z) {
        return ((int) Math.floor(x * 1.4f) * 73 ^ (int) Math.floor(y * 1.4f) * 151 ^ (int) Math.floor(z * 1.4f) * 283) % 5 == 0;
    }

    /** The bag by itself, standing on the ground, on one joint where it stands; its back is what looks along +z. */
    static Figure bag(float cube) {
        Outfit o = new Outfit();
        o.wear = 0.1f;
        o.pack = 0.35f;
        Sculpt whole = new Sculpt();
        for (int j = 0; j < 32; j++) {
            whole.joint(0, 0, 0);
        }
        new Delver(whole, o).pack(0.01f);
        for (int s = -1; s <= 1; s += 2) { // its straps hang loose
            whole.put(rod(s * 2.6f, 44, -1.6f, s * 3.4f, 39, 0.2f, 0.6f), Look.LEATHER);
            whole.put(rod(s * 3.4f, 39, 0.2f, s * 2.8f, 32.6f, -1.8f, 0.6f), Look.LEATHER);
        }
        Sculpt q = new Sculpt();
        q.joint(0, 31, -5);
        for (Sculpt.Put p : whole.puts) {
            q.puts.add(new Sculpt.Put(0, p.form(), p.paint(), p.mode()));
        }
        return q.finish(cube);
    }

    static int fade(int c, float how) {
        int r = 0;
        for (int k = 0; k <= 16; k += 8) {
            r |= Math.round((c >> k & 255) * (1 - how) + (FADED >> k & 255) * how) << k;
        }
        return r;
    }

    // ------------------------------------------------------------------ what everybody wears

    private void leg(int s) {
        q.on(s > 0 ? HIP_L : HIP_R);
        q.put(rod(s * 3.1f, 27, 0, s * 3.4f, 15, 0.8f, 2.9f, 2.3f), Look.TROUSER);
        q.on(s > 0 ? KNEE_L : KNEE_R);
        q.put(rod(s * 3.4f, 15, 0.8f, s * 3.5f, 5, 0, 2.3f, 1.8f), Look.TROUSER);
        q.put(rod(s * 3.5f, 10, 0.1f, s * 3.5f, 2.2f, 0.2f, 2.3f, 2.4f), Look.BOOT);
        q.put(rod(s * 3.5f, 10.4f, 0.1f, s * 3.5f, 9.2f, 0.1f, 2.7f), Look.LEATHER);
        q.on(s > 0 ? FOOT_L : FOOT_R).put(egg(s * 3.5f, 1.8f, 1.7f, 2.3f, 1.8f, 3.6f), Look.BOOT);
        q.paint(box(s * 3.5f - 2.6f, 0, -2.6f, s * 3.5f + 2.6f, 0.4f, 6), SOLE);
        if (o.wear > 0.6f) {
            // A patch on the knee.
            q.on(s > 0 ? HIP_L : HIP_R).paint(box(s * 3.4f - 1.6f, 15, 1.4f, s * 3.4f + 1.6f, 18.4f, 5), s > 0 ? Look.LEATHER2 : 0x5a5f4a);
        }
    }

    private void arm(int s) {
        q.on(s > 0 ? SHOULDER_L : SHOULDER_R);
        q.put(rod(s * 6.8f, 43, 0, s * 8.6f, 34, 0.4f, 2.1f, 1.8f), coat);
        if (o.wear > 0.45f && s == ((o.dice & 1) == 0 ? 1 : -1)) {
            q.paint(rod(s * 8.4f, 37.4f, 0.2f, s * 8.6f, 34.6f, 0.4f, 2.6f), Look.LEATHER2);
        }
        q.on(s > 0 ? ELBOW_L : ELBOW_R);
        q.put(rod(s * 8.6f, 34, 0.4f, s * 9.2f, 25.6f, 1.6f, 1.8f, 1.5f), coat);
        q.put(rod(s * 9.08f, 27.3f, 1.36f, s * 9.2f, 25.6f, 1.6f, 2), Look.LEATHER);
        q.put(egg(s * 9.4f, 23.4f, 2, 1.4f, 2.2f, 1.7f), GLOVE);
        q.put(rod(s * 8.6f, 24.2f, 2.8f, s * 8.3f, 22.7f, 3.4f, 0.65f), GLOVE);
    }

    private void torso(Look l) {
        q.on(HIPS).put(egg(0, 28.5f, 0, 5.4f, 3.6f, 3.5f), Look.TROUSER);
        q.on(WAIST).put(egg(0, 37, 0.3f, 6.2f, 7.6f, 3.9f), Look.SHIRT);
        q.put(rod(0, 44, 0.3f, 0, 48.5f, 0.6f, 1.8f, 1.6f), l.skin);
        Where open = (x, y, z) -> z > 2.2f && Math.abs(x) < 1.2f + (45 - y) * 0.06f && y < 44.5f && y > 28;
        q.put(egg(0, 37, 0.2f, 7, 8.6f, 4.7f).where((x, y, z) -> y >= 28.5f && !open.at(x, y, z)), coat);
        q.put(rod(-6.8f, 43.2f, 0, 6.8f, 43.2f, 0, 2.5f).where((x, y, z) -> !open.at(x, y, z)), coat);
        // The skirt of it, more ragged the longer it has been worn.
        float rags = 0.8f + 5.5f * o.wear;
        float hem = 11 + (o.wear > 0.7f ? 1.4f : 0);
        q.on(SKIRT).put(new Form((x, y, z) -> {
            if (y > 29.5f || y < hem) {
                return 1;
            }
            float t = 29 - y;
            float rx = 5.9f + t * 0.16f;
            float rz = 4.2f + t * 0.13f;
            if (z > 0 && Math.abs(x) < Math.max(0, t - 3) * 0.22f || z < 0 && Math.abs(x) < 0.6f && y < 20 || y < hem + 1.3f + noise(x * 0.5f, 0, z * 0.5f) * rags - 0.6f) {
                return 1;
            }
            return Math.abs((float) Math.hypot(x / rx, (z - 0.2f) / rz) - 1) * Math.min(rx, rz) - 0.75f;
        }, -11, 11, -9, 11, 30, 9), (x, y, z) -> o.wear > 0.5f && hash((int) Math.floor(Math.atan2(z, x) * 3), (int) Math.floor(y / 4), o.dice) < (o.wear - 0.45f) * 0.35f ? Look.LEATHER2 : coat);
        belt();
        q.put(new Form((x, y, z) -> (float) Math.hypot(Math.hypot(x / 1.1f, z - 0.4f) - 2.9f, (y - 45.8f) / 0.9f) - 1.5f, -6, 43, -5, 6, 48.5f, 6), scarf);
        q.put(rod(1.6f, 45, 3.6f, 2.6f, 37.5f + 2 * o.wear, 5.2f, 1.2f, 1), scarf);
    }

    private void belt() {
        q.on(WAIST).put(egg(0, 30.5f, 0.2f, 7.3f, 4, 5).where((x, y, z) -> y > 29.6f && y < 31.4f), Look.LEATHER);
        q.put(box(-1, 29.3f, 4.4f, 1, 31.7f, 5.6f), Look.BRASS);
        for (int s = -1; s <= 1; s += 2) {
            q.put(egg(s * 5.4f, 28.2f, 3.5f, 1.7f, 2, 1.4f), Look.LEATHER2);
            q.put(egg(s * 5.4f, 29.4f, 3.7f, 1.9f, 0.8f, 1.6f), Look.LEATHER);
        }
    }

    /** The helmet: a dome with a ridge, a grille to breathe through, goggles, a lamp at each ear, and hoses from the flask at the nape that keeps them alive. */
    private void head(Look l) {
        int dome = fade(HELM, o.wear * 0.3f);
        Where face = (x, y, z) -> z > 1.2f && y > 47 && y < 56 && x / 3.1f * (x / 3.1f) + (y - 51.6f) / 3.4f * ((y - 51.6f) / 3.4f) < 1;
        q.on(NECK).put(egg(0, 51.5f, 0.7f, 3.4f, 4.2f, 2.6f), HELMDARK);
        q.put(egg(0, 52.3f, 0.1f, 4.4f, 5.1f, 4.6f).shell(0.7f).where((x, y, z) -> !face.at(x, y, z)), (x, y, z) -> y < 48.2f ? HELMTRIM : Math.abs(Math.abs(x) - 2.6f) < 0.34f && z < 2 ? HELMSEAM : dome);
        q.fill(rod(0, 49.5f, -1.2f, 0, 46.6f, -1.6f, 4.2f, 4.6f).where((x, y, z) -> !face.at(x, y, z)), HELMSEAM);
        q.put(egg(0, 52.3f, 0.1f, 5.2f, 5.9f, 5.4f).shell(0.5f).where((x, y, z) -> Math.abs(x) < 0.75f && y > 52 && !(z > 3 && y < 55)), HELMTRIM);
        q.put(field(-4, 47, 1, 4, 56, 6, (x, y, z) -> z > 1.6f && z < 4 && x / 3.2f * (x / 3.2f) + (y - 51.6f) / 3.5f * ((y - 51.6f) / 3.5f) < 1), HELMSEAM);
        q.put(box(-1.9f, 47.4f, 3.4f, 1.9f, 50, 4.9f), (x, y, z) -> Math.round(Math.abs(x) * 1.5f) % 2 == 1 ? HELMDARK : HELMTRIM);
        for (int s = -1; s <= 1; s += 2) {
            q.put(rod(s * 4.6f, 51.6f, 0.2f, s * 5.3f, 51.6f, 0.2f, 1.5f), HELMTRIM);
            q.put(rod(s * 5.3f, 51.6f, 0.2f, s * 5.7f, 51.6f, 0.2f, 0.75f), HELMGLOW);
            q.put(rod(s * 2.2f, 48.4f, 4.2f, s * 4.9f, 47, 2, 0.6f), HOSE);
            q.put(rod(s * 4.9f, 47, 2, s * 5, 47.4f, -2.6f, 0.6f), HOSE);
            q.put(rod(s * 5, 47.4f, -2.6f, s * 2.6f, 49.3f, -5.4f, 0.6f), HOSE);
        }
        q.put(rod(-2.4f, 49.4f, -5.6f, 2.4f, 49.4f, -5.6f, 1.35f), (x, y, z) -> Math.abs(x) < 0.9f ? HELMGLOW : HELMTRIM);
        for (int s = -1; s <= 1; s += 2) {
            q.put(rod(s * 1.45f, 52.4f, 3.6f, s * 1.45f, 52.4f, 4.9f, 1.75f), Look.BRASS);
            q.put(rod(s * 1.45f, 52.4f, 3.8f, s * 1.45f, 52.4f, 5.2f, 1.2f), GLASS);
        }
        q.put(box(-0.4f, 52.1f, 4.1f, 0.4f, 52.8f, 4.7f), Look.BRASS);
    }

    /** @param back how much further out than on their own coat */
    private void pack(float back) {
        if (o.pack < 0) {
            return; // they left it behind
        }
        q.on(PACK);
        float big = 0.72f + 0.55f * o.pack;
        float at = -back;
        q.put(egg(0, 37.5f, at - 3.6f - 2.8f * big, 5 * (0.8f + 0.2f * big), 6.8f, 2.9f * big), CANVAS);
        q.put(egg(0, 43, at - 3.4f - 2.6f * big, 5.3f * (0.8f + 0.2f * big), 2.2f, 3.3f * big).where((x, y, z) -> y >= 41.5f), PACKDARK);
        q.put(egg(0, 33.8f, at - 4 - 5 * big, 3, 2.6f, 1.1f), PACKDARK);
        if (o.wear > 0.5f) {
            q.paint(box(-4.4f, 36, -18, -1, 39.6f, -5), 0x84603a);
        }
        float top = at - 4 - 2.4f * big;
        if (o.bedroll) {
            q.put(rod(-6.2f, 46.2f, top, 6.2f, 46.2f, top, 1.9f), BEDROLL);
            for (int s = -1; s <= 1; s += 2) {
                q.put(rod(s * 3.5f - 0.5f, 46.2f, top, s * 3.5f + 0.5f, 46.2f, top, 2.25f), Look.LEATHER);
            }
        }
        if (back > 0) {
            return; // its straps are under the coat
        }
        q.on(WAIST);
        for (int s = -1; s <= 1; s += 2) {
            q.put(rod(s * 3.6f, 44.6f, -3.6f, s * 3.8f, 45.2f, 1.8f, 0.75f), Look.LEATHER);
            q.put(rod(s * 3.8f, 44.6f, 3, s * 3.9f, 33, 4.5f, 0.7f), Look.LEATHER);
        }
    }

    // ------------------------------------------------------------------ what grows into them

    /** How grown something must be to be at a point. */
    private interface Grows {
        float at(float x, float y, float z);
    }

    private static Form upTo(Form f, float how, Grows g) {
        return f.where((x, y, z) -> g.at(x, y, z) <= how);
    }

    private static float len(float x, float y, float z) {
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    /** Lines where a smooth noise crosses its middle, so thick: veins and roots. */
    static Where lines(float kx, float ky, float kz, float wide) {
        return (x, y, z) -> {
            float e = 0.35f;
            float n = noise(x * kx, y * ky, z * kz) - 0.5f;
            float gx = noise((x + e) * kx, y * ky, z * kz) - noise((x - e) * kx, y * ky, z * kz);
            float gy = noise(x * kx, (y + e) * ky, z * kz) - noise(x * kx, (y - e) * ky, z * kz);
            float gz = noise(x * kx, y * ky, (z + e) * kz) - noise(x * kx, y * ky, (z - e) * kz);
            return Math.abs(n) < wide * len(gx, gy, gz) / (2 * e);
        };
    }

    private void everywhere(Where w, int colour) {
        for (int j : ALL) {
            q.on(j).paint(field(-15, 0, -14, 15, 60, 9, w), colour);
        }
    }

    private void grown() {
        float ember = o.grown(Kind.EMBER_HEART);
        float sacs = o.grown(Kind.FLOATER_SACS);
        float glide = o.grown(Kind.GLIDER_MEMBRANE);
        float grip = o.grown(Kind.LIMPET_GRIP);
        float wood = o.grown(Kind.HEARTWOOD);
        float gills = o.grown(Kind.BRINE_GILLS);
        if (wood > 0) {
            wood(wood);
        }
        if (grip > 0) {
            grip(grip);
        }
        if (glide > 0) {
            glide(glide);
        }
        if (sacs > 0) {
            sacs(sacs);
        }
        if (gills > 0) {
            gills(gills, joined(ember, gills) > 0);
        }
        if (ember > 0) {
            ember(ember);
        }
        // What grows where two meet.
        if (joined(sacs, glide) > 0) {
            sails(joined(sacs, glide));
        }
        if (joined(ember, wood) > 0) {
            smoulder(joined(ember, wood));
        }
        if (joined(grip, wood) > 0) {
            rootGrip(joined(grip, wood));
        }
        if (o.grown(Kind.HOLLOW_CHEST) > 0) {
            hollow(o.grown(Kind.HOLLOW_CHEST));
        }
        if (o.grown(Kind.PASSENGER) > 0) {
            passenger(o.grown(Kind.PASSENGER));
        }
        if (o.grown(Kind.SMALL_WEATHER) > 0) {
            weather(o.grown(Kind.SMALL_WEATHER));
        }
        if (o.grown(Kind.QUILLS) > 0) {
            quills(o.grown(Kind.QUILLS));
        }
        if (o.grown(Kind.MENDING_HANDS) > 0) {
            mending(o.grown(Kind.MENDING_HANDS));
        }
        if (o.grown(Kind.SWARM) > 0) {
            swarm(o.grown(Kind.SWARM));
        }
    }

    /** Pale threads that creep from the fingertips and wind up both arms, a loose fringe of them, and here and there a knot that glows. */
    private void mending(float g) {
        float thick = near ? 0.34f : 0.42f;
        for (int s = -1; s <= 1; s += 2) {
            q.on(s > 0 ? ELBOW_L : ELBOW_R);
            float[] hand = {s * 9.4f, 22.6f, 2.2f};
            float[] elbow = {s * 8.6f, 34, 0.4f};
            for (int k = 0; k < 4; k++) {
                float[] was = null;
                for (int i = 0; i <= 26; i++) {
                    float t = i / 26f;
                    float a = k * 1.571f + t * (k % 2 == 1 ? 7.5f : -6.5f);
                    float r = 2.75f + 0.25f * (float) Math.sin(i * 1.7f + k);
                    float[] at = {hand[0] + (elbow[0] - hand[0]) * t * 1.15f + (float) Math.cos(a) * r, hand[1] + (elbow[1] - hand[1]) * t * 1.15f, hand[2] + (elbow[2] - hand[2]) * t * 1.15f + (float) Math.sin(a) * r};
                    if (was != null && 0.08f + t * 0.75f <= g) {
                        q.put(rod(was[0], was[1], was[2], at[0], at[1], at[2], thick), k == 1 ? MEND : k == 2 ? THREAD2 : THREAD);
                    }
                    was = at;
                }
            }
            for (int i = 0; i < 6 && !near; i++) { // before their own eyes the loose ends would hide the hands
                if (0.3f + i * 0.1f > g) {
                    continue;
                }
                float x = hand[0] + (i - 2.5f) * 0.75f;
                float z = hand[2] + 0.6f + (float) Math.sin(i * 2) * 0.9f;
                int c = i == 2 ? MEND : i % 2 == 1 ? THREAD2 : THREAD;
                float mx = x + s * 0.5f + (float) Math.sin(i) * 0.6f;
                q.put(rod(x, 21.6f, z, mx, 18.6f, z + 1.4f, 0.5f, 0.42f), c);
                q.put(rod(mx, 18.6f, z + 1.4f, x + (float) Math.sin(i * 1.8f) * 1.3f, 15.4f - i % 3 * 1.2f, z + 2.6f + i % 2, 0.42f, 0.3f), c);
            }
            float[][] knots = {{0.1f, 0.4f}, {0.45f, 2.2f}, {0.8f, 0.9f}};
            for (float[] k : knots) {
                if (0.45f + k[0] * 0.5f <= g && !near) {
                    q.put(ball(hand[0] + (elbow[0] - hand[0]) * k[0] + (float) Math.cos(k[1]) * 3, hand[1] + (elbow[1] - hand[1]) * k[0], hand[2] + (elbow[2] - hand[2]) * k[0] + (float) Math.sin(k[1]) * 3, 1.15f), MEND);
                }
            }
        }
    }

    private static final int THREAD = 0xefe3bd, THREAD2 = 0xcdb988, MEND = glow(0xe8b45c, 0.2f);

    private void ember(float g) {
        float hx = 1.3f;
        float hy = 38.5f;
        float hz = 4.7f;
        q.on(WAIST).put(ball(hx, hy, hz, 2.9f).where((x, y, z) -> z > 3.3f && z < hz + 1.4f && len(x - hx, y - hy, z - hz) > 1.9f), CHAR);
        q.put(ball(hx, hy, hz, 1.9f), EMBER);
        Where vein = lines(0.17f, 0.13f, 0.17f, 0.5f);
        everywhere((x, y, z) -> len(x - hx, (y - hy) * 0.9f, z - hz) / 29 + noise(x * 0.3f, y * 0.3f, z * 0.3f) * 0.12f - 0.04f <= g && vein.at(x, y, z), VEIN);
        if (g > 0.93f) {
            for (int s = -1; s <= 1; s += 2) {
                q.on(NECK).paint(rod(s * 1.45f, 52.4f, 3.8f, s * 1.45f, 52.4f, 5.2f, 1.2f), EMBER);
            }
        }
    }

    private void sacs(float g) {
        float[][] all = {{-4.2f, 47.5f, -7.2f, 4.2f}, {4.6f, 46, -7.6f, 4.6f}, {0.3f, 52.5f, -8.6f, 3.8f}};
        q.on(WAIST);
        for (float[] c : all) {
            float r = c[3] * Math.min(1, 0.12f + g);
            float a = c[0];
            float b = c[1];
            float e = c[2] - 1.4f;
            q.fill(ball(a, b, e, r).where((x, y, z) -> !(Math.abs(x - a) < 0.4f || Math.abs(z - e) < 0.4f)), SAC);
            q.fill(ball(a, b, e, r), SACVEIN);
            q.fill(rod(Math.signum(a) * 1.8f, 44, -3.4f, a * 0.6f, b - 0.5f, e * 0.7f, 0.6f), SACVEIN);
        }
    }

    /** Skin from wrist to hip on spars, on the forearm and the upper arm each its part. */
    private void glide(float g) {
        for (int k = -1; k <= 1; k += 2) {
            int s = k;
            q.on(s > 0 ? ELBOW_L : ELBOW_R);
            q.fill(upTo(rod(s * 8.6f, 34, 0.4f, s * 15.5f, 31, -0.5f, 0.65f, 0.3f), g, (x, y, z) -> Math.max(0, Math.abs(x) - 8.6f) / 7.5f * 0.85f), BONE);
            q.fill(upTo(rod(s * 9.2f, 25.6f, 1.6f, s * 15, 22.5f, 0.5f, 0.6f, 0.3f), g, (x, y, z) -> Math.max(0, Math.abs(x) - 9.2f) / 6.5f * 0.85f), BONE);
            q.fill(upTo(wing(s, false, true), g, (x, y, z) -> Math.max(0, Math.abs(x) - 7.2f) / 8.6f + noise(x * 0.4f, y * 0.4f, 1) * 0.08f), MEMBRANE);
            q.paint(wing(s, false, true).where((x, y, z) -> Math.abs(Math.atan2(y - 29, Math.abs(x) - 8.6f) * 5 / Math.PI % 1) < 0.14), MEMBVEIN);
            q.on(s > 0 ? SHOULDER_L : SHOULDER_R).fill(upTo(wing(s, false, false), g, (x, y, z) -> 0.2f), MEMBRANE);
        }
    }

    private static final float[][] WING = {{6.8f, 43}, {8.6f, 34}, {15.5f, 31}, {15, 22.5f}, {9.2f, 25.6f}, {6, 28}};
    private static final float[][] SAIL = {{6, 28}, {9.2f, 25.6f}, {15, 22.5f}, {12.5f, 13}, {5.6f, 17}};

    private static Form wing(int s, boolean sail, boolean lower) {
        float[][] pts = sail ? SAIL : WING;
        return field(s > 0 ? 5 : -17, 12, -1, s > 0 ? 17 : -5, 44, 1, (x, y, z) -> {
            if (Math.abs(z - 0.3f) >= 0.6f || !sail && lower != y < 34.5f) {
                return false;
            }
            float ax = Math.abs(x);
            boolean in = false;
            for (int i = 0, j = pts.length - 1; i < pts.length; j = i++) {
                if (pts[i][1] > y != pts[j][1] > y && ax < (pts[j][0] - pts[i][0]) * (y - pts[i][1]) / (pts[j][1] - pts[i][1]) + pts[i][0]) {
                    in = !in;
                }
            }
            return in;
        });
    }

    private void sails(float g) {
        for (int s = -1; s <= 1; s += 2) {
            q.on(s > 0 ? ELBOW_L : ELBOW_R).paint(wing(s, false, true), SAC);
            q.on(SKIRT).fill(upTo(wing(s, true, false), g, (x, y, z) -> 0.45f + Math.max(0, Math.abs(x) - 6) / 9 * 0.5f), SAC);
            q.paint(wing(s, true, false).where((x, y, z) -> Math.floorMod((int) Math.floor(y), 4) == 0), SACVEIN);
        }
    }

    private void grip(float g) {
        for (int k = -1; k <= 1; k += 2) {
            int s = k;
            q.on(s > 0 ? ELBOW_L : ELBOW_R);
            for (int i = 0; i < 4 && i * 0.2f <= g; i++) {
                float t = 0.12f + i * 0.23f;
                float px = s * (8.6f + 0.6f * t);
                float py = 34 - 8.4f * t;
                float pz = 0.4f + 1.2f * t;
                q.put(egg(px + s * 1.1f, py, pz - 0.3f, 1.7f, 2.1f, 2.2f).where((x, y, z) -> s * (x - px) > -0.2f),
                        (x, y, z) -> Math.floorMod((int) Math.floor(y * 1.4f), 3) == 0 ? RIDGE : SHELL);
            }
            int i = 0;
            for (float dy = -1.3f; dy < 1.4f; dy += 1.3f) {
                for (float dz = -0.8f; dz < 1; dz += 1.6f) {
                    if (0.1f + i++ * 0.07f <= g) {
                        q.fill(ball(s * 8, 23.4f + dy, 2 + dz, 0.7f), SUCKER);
                    }
                }
            }
            if (g > 0.5f) {
                q.fill(ball(s * 9.4f, 21.1f, 2.2f, 0.85f), SUCKER);
            }
            if (g > 0.62f) {
                q.on(s > 0 ? KNEE_L : KNEE_R).put(egg(s * 3.5f, 15.5f, 2.7f, 2.2f, 2.6f, 1.5f).where((x, y, z) -> z > 2.2f),
                        (x, y, z) -> Math.floorMod((int) Math.floor(y * 1.4f), 3) == 0 ? RIDGE : SHELL);
            }
        }
    }

    private void wood(float g) {
        Where root = lines(0.3f, 0.06f, 0.3f, 0.55f);
        everywhere((x, y, z) -> Math.min(len(x - 7, y - 44, z), len(x + 7, y - 44, z)) / 36 + 0.12f + noise(x * 0.2f, y * 0.2f, z * 0.2f) * 0.1f <= g && root.at(x, y, z), ROOT);
        for (int s = -1; s <= 1; s += 2) {
            float cx = s * 7;
            Grows from = (x, y, z) -> len(x - cx, (y - 46) * 1.5f, z) / 5 * 0.35f;
            Paint bark = (x, y, z) -> y > 45.6f && g > 0.5f + noise(x * 0.7f, y, z * 0.7f) * 0.15f ? MOSS : noise(x * 0.6f, y * 0.3f, z * 0.6f) > 0.56f ? BARKDARK : BARK;
            q.on(WAIST).put(upTo(egg(cx, 44, 0, 3.6f, 3, 3.7f), g, from), bark);
            q.on(s > 0 ? SHOULDER_L : SHOULDER_R).put(upTo(egg(cx, 44, 0, 3.4f, 2.8f, 3.5f), g, from), bark);
            q.on(WAIST);
            if (g > 0.8f) {
                q.put(rod(s * 7.6f, 46, -0.5f, s * 9.6f, 51.5f, -1.5f, 0.6f, 0.3f), BARK);
            }
            if (g > 0.88f) {
                q.fill(egg(s * 9.9f, 52.2f, -1.6f, 1.6f, 1, 1.6f), LEAF);
            }
            q.on(NECK);
            if (g > 0.9f) {
                q.fill(rod(s * 2, 55.5f, -2.5f, s * 4.6f, 59.8f, -4.2f, 0.6f, 0.35f), BARK);
                q.fill(rod(s * 3.7f, 58.2f, -3.6f, s * 5.8f, 59.3f, -2.2f, 0.42f, 0.25f), BARK);
                q.fill(egg(s * 5.9f, 59.6f, -2.1f, 1, 0.7f, 1), LEAF);
            }
        }
    }

    private void gills(float g, boolean steam) {
        for (int k = -1; k <= 1; k += 2) {
            int s = k;
            q.on(NECK).fill(upTo(field(s > 0 ? 3 : -7.5f, 43, -5, s > 0 ? 7.5f : -3, 53, 3, (x, y, z) -> {
                double r = Math.hypot(y - 48.5, z - 0.2);
                return r <= 4.3 && z - 0.2f <= 1.6f && Math.abs(Math.abs(x) - (3.9 + r * 0.33)) < 0.6;
            }), g, (x, y, z) -> (float) Math.hypot(y - 48.5, z - 0.2) / 4.3f * 0.85f), steam ? STEAM : GILL);
            q.paint(field(s > 0 ? 4 : -7.5f, 43, -5, s > 0 ? 7.5f : -4, 53, 3, (x, y, z) -> Math.abs(Math.abs(x) - (3.9 + Math.hypot(y - 48.5, z - 0.2) * 0.33)) < 0.7
                    && Math.floorMod((int) Math.floor(Math.atan2(y - 48.5, z - 0.2) * 10 / Math.PI + 20), 2) == 0), FIN);
            q.on(s > 0 ? CALF_L : CALF_R).fill(upTo(field(s > 0 ? 2.5f : -4.5f, 5, -7, s > 0 ? 4.5f : -2.5f, 15, 0, (x, y, z) -> {
                double h = 3.6 * Math.sin(Math.PI * (y - 5.5) / 9.5);
                return Math.abs(Math.abs(x) - 3.5f) < 0.6f && y > 5.5f && y < 15 && z <= -1.4f && z >= -2 - h;
            }), g, (x, y, z) -> 0.35f + (-z - 2) / 3.6f * 0.5f), steam ? STEAM : GILL);
            if (g > 0.72f) {
                q.on(s > 0 ? ELBOW_L : ELBOW_R).paint(rod(s * 8.93f, 29.4f, 1.06f, s * 9.1f, 26.9f, 1.4f, 2.4f).where((x, y, z) -> Math.floorMod(Math.round(y), 2) == 0), GILL);
            }
        }
    }

    private void smoulder(float g) {
        Where root = lines(0.3f, 0.06f, 0.3f, 0.3f);
        everywhere((x, y, z) -> 0.45f + Math.abs(y - 40) / 60 <= g && noise(x * 0.25f, y * 0.25f, z * 0.25f) > 0.62f && root.at(x, y, z), VEIN);
        Where crack = lines(0.45f, 0.45f, 0.45f, 0.22f);
        for (int s = -1; s <= 1; s += 2) {
            float cx = s * 7;
            for (int j : new int[]{WAIST, s > 0 ? SHOULDER_L : SHOULDER_R}) {
                q.on(j).paint(egg(cx, 44, 0, 3.7f, 3.1f, 3.8f).where(crack), VEIN);
            }
        }
    }

    private void rootGrip(float g) {
        for (int s = -1; s <= 1; s += 2) {
            q.on(s > 0 ? ELBOW_L : ELBOW_R);
            float[][] ends = {{0, 0}, {-0.9f, 0.6f}, {0.9f, -0.5f}};
            for (int i = 0; i < 3 && 0.35f + i * 0.15f <= g; i++) {
                q.fill(rod(s * (9.4f + ends[i][0] * 0.5f), 21.5f, 2 + ends[i][1] * 0.5f, s * (9.6f + ends[i][0] * 1.6f), 14.5f - i * 1.5f, 2.4f + ends[i][1] * 1.8f, 0.55f, 0.25f), ROOT);
            }
            if (g > 0.6f) {
                q.on(s > 0 ? KNEE_L : KNEE_R).fill(rod(s * 3.6f, 13.5f, 3.2f, s * 3.9f, 5.5f, 3.9f, 0.55f, 0.3f), ROOT);
            }
        }
    }

    /** A hole right through chest and pack, its wall dark with stars in it. */
    private void hollow(float g) {
        Grows r = (x, y, z) -> (float) Math.hypot(x, y - 37.6f) + (noise(x * 0.8f, y * 0.8f, 3) - 0.5f) * 0.5f;
        float wide = 1.1f + 2.8f * g;
        for (int j : new int[]{WAIST, PACK}) {
            q.on(j).paint(field(-6, 31, -14, 6, 44, 8, (x, y, z) -> r.at(x, y, z) < wide + 1), (x, y, z) -> hash(Math.round(x * 1.5f), Math.round(y * 1.5f), Math.round(z * 1.5f)) < 0.09f ? STAR : VOID);
            q.cut(field(-6, 31, -14, 6, 44, 8, (x, y, z) -> r.at(x, y, z) < wide));
        }
    }

    /** A second, smaller hooded head growing out of the shoulder. It turns with the first. */
    private void passenger(float g) {
        float cx = 9;
        float cy = 50.2f;
        float cz = 0.5f;
        q.on(WAIST).put(upTo(egg(7.9f, 46.2f, 0, 2.6f, 3, 2.7f), g, (x, y, z) -> 0.08f + Math.max(0, len(x - 7.2f, y - 44.6f, z) - 1.6f) / 3 * 0.24f), coat);
        if (g < 0.55f) {
            return;
        }
        q.put(rod(7.2f, 44.6f, 0, 8.8f, 48, 0.3f, 2.7f, 1.7f), coat);
        q.put(egg(8.8f, 47.6f, 0.4f, 2.5f, 1.1f, 2.4f), scarf);
        q.put(egg(cx, cy, cz, 2.3f, 2.6f, 2.3f), 0x2a2422);
        q.put(egg(cx, cy + 0.2f, cz - 0.2f, 3.2f, 3.5f, 3.2f).where((x, y, z) -> !(z > 1.3f && Math.pow((x - cx) / 1.8, 2) + Math.pow((y - cy + 0.1) / 2, 2) < 1)), OLDHOOD);
        q.put(rod(9.1f, 53, -0.6f, 9.5f, 54.6f, -2.2f, 1.1f, 0.4f), OLDHOOD);
        if (g > 0.8f) {
            for (int s = -1; s <= 1; s += 2) {
                q.put(ball(cx + s * 0.85f, cy + 0.2f, 2.7f, 0.6f), EYEGLOW);
            }
        }
        q.put(rod(7.4f, 45.6f, 2.4f, 4.6f, 43.4f, 4.6f, 0.75f, 0.6f), OLDHOOD);
        q.put(ball(4.3f, 43.1f, 4.9f, 0.8f), Look.SKIN);
    }

    private void weather(float g) {
        float[][] puffs = {{-8.5f, 46.5f, -1, 3.3f}, {8.6f, 46, -1.6f, 3.4f}, {0, 46.5f, -9.6f, 3.6f}, {-5.4f, 48, -7.2f, 3.5f}, {5.6f, 47.6f, -7.4f, 3.3f}, {-9.6f, 43.6f, 2.4f, 2.4f}, {9.4f, 43.2f, 2.6f, 2.5f},
                {-5.6f, 44.2f, 5, 2.1f}, {5.4f, 43.8f, 5.2f, 2}};
        for (int i = 0; i < puffs.length; i++) {
            float[] c = puffs[i];
            float how = Math.clamp((g - i * 0.05f) / 0.45f, 0, 1);
            if (how > 0) {
                q.on(c[2] < -5 ? PACK : WAIST).fill(ball(c[0], c[1], c[2], c[3] + 0.4f).where((x, y, z) -> len(x - c[0], y - c[1], z - c[2]) < (c[3] - 0.6f + noise(x * 0.7f, y * 0.7f, z * 0.7f) * 1.3f) * how), MIST);
            }
        }
        if (g > 0.55f) {
            // It holds off under a roof, over a table.
            q.on(PACK).fill(field(-13, 20, -13, 13, 43, 8, (x, y, z) -> {
                int cx = Math.round(x * 1.5f);
                int cy = Math.round(y * 1.5f);
                int cz = Math.round(z * 1.5f);
                return Math.hypot(x / 12, (z + 2) / 10) < 1 && Math.hypot(x / 9, (z + 2) / 7) > 1 && 0.55f + (43 - y) / 27 * 0.4f <= g && hash(cx, 3, cz) < 0.07f
                        && Math.floorMod(cy + (int) (hash(cx, 5, cz) * 30), 15) < 3;
            }), RAIN);
        }
    }

    /** So far two of them have to have grown in for it to show that they grow into each other. */
    private static final float JOINS = 0.35f;

    /** How far two that have an affinity have grown together, 0 to 1. It only shows; it does nothing. */
    private static float joined(float a, float b) {
        return a > JOINS && b > JOINS ? Math.min(a, b) : 0;
    }

    /** Banded quills along the arms and over the shoulders and down the back, laid backwards; the longest come last. */
    private void quills(float g) {
        for (int k = -1; k <= 1; k += 2) {
            int s = k;
            for (int i = 0; i < 16; i++) {
                float when = 0.1f + i * 0.045f;
                if (g < when) {
                    break;
                }
                float how = Math.min(1, (g - when) * 3 + 0.35f);
                float a = hash(i, 11, s);
                float b = hash(i, 12, s);
                if (i % 2 == 0) {
                    // On the shoulder, up and back.
                    q.on(s > 0 ? SHOULDER_L : SHOULDER_R);
                    float x0 = s * (6.4f + a * 2.4f);
                    float z0 = -2.6f + b * 3.4f;
                    quill(x0, 45, z0, x0 + s * (1 + a * 2.4f) * how, 45 + (5.6f + b * 2.6f) * how, z0 - (3.4f + a * 2) * how);
                } else {
                    // Along the forearm, towards the elbow.
                    q.on(s > 0 ? ELBOW_L : ELBOW_R);
                    float t = a;
                    quill(s * 9.2f, 26 + 7.5f * t, -0.2f - b, s * (11 + b * 1.6f), 26 + 7.5f * t + 4.2f * how, -1.4f - (3.4f + b * 2) * how);
                }
            }
        }
        for (int i = 0; i < 13; i++) {
            float when = 0.3f + i * 0.045f;
            if (g < when) {
                return;
            }
            float how = Math.min(1, (g - when) * 3 + 0.35f);
            float x0 = -4.6f + 9.2f * hash(i, 21, 5);
            float y0 = 37 + 8 * hash(i, 22, 5);
            q.on(PACK);
            quill(x0, y0, -8, x0 * 1.35f, y0 + 4.6f * how, -8 - 5.4f * how);
        }
    }

    /** One of them: pale, dark in a band and at its point. */
    private void quill(float x0, float y0, float z0, float x1, float y1, float z1) {
        float[] cut = {0, 0.36f, 0.52f, 0.76f, 1};
        for (int i = 0; i < 4; i++) {
            float a = cut[i];
            float b = cut[i + 1];
            q.fill(rod(x0 + (x1 - x0) * a, y0 + (y1 - y0) * a, z0 + (z1 - z0) * a, x0 + (x1 - x0) * b, y0 + (y1 - y0) * b, z0 + (z1 - z0) * b, 0.52f - 0.22f * a, 0.52f - 0.22f * b), i % 2 == 0 ? 0xe6dcc4 : 0x2a2325);
        }
    }

    /** Gaps eaten out of the limbs and the hem, and loose cubes trailing behind. */
    private void swarm(float g) {
        Grows gone = (x, y, z) -> {
            float ax = Math.abs(x);
            float w = y > 54 ? 0.75f : ax > 7 && y > 20 && y < 45 ? 0.25f + (45 - y) / 28 : y < 10 ? 0.22f : y < 29 ? 0.3f + (29 - y) / 26 : 0.14f;
            return (noise(x * 0.75f, y * 0.75f, z * 0.75f) * 0.65f + hash(Math.round(x * 1.5f), Math.round(y * 1.5f), Math.round(z * 1.5f)) * 0.35f) / (w * 0.62f);
        };
        for (int j : ALL) {
            q.on(j).cut(field(-13, 0, -10, 13, 60, 8, (x, y, z) -> gone.at(x, y, z) < g));
            float reach = 4 + 7 * g;
            float x0 = j == ELBOW_L || j == SHOULDER_L ? 7 : j == ELBOW_R || j == SHOULDER_R ? -11 : j == HIP_L || j == KNEE_L ? 1 : j == HIP_R || j == KNEE_R ? -6 : -6;
            float x1 = j == ELBOW_L || j == SHOULDER_L ? 11 : j == ELBOW_R || j == SHOULDER_R ? -7 : j == HIP_L || j == KNEE_L ? 6 : j == HIP_R || j == KNEE_R ? -1 : 6;
            float y0 = j == NECK ? 50 : j == SKIRT ? 12 : j == ELBOW_L || j == ELBOW_R ? 22 : j == KNEE_L || j == KNEE_R ? 2 : j == SHOULDER_L || j == SHOULDER_R ? 34 : 99;
            float y1 = j == NECK ? 58 : j == SKIRT ? 26 : j == ELBOW_L || j == ELBOW_R ? 34 : j == KNEE_L || j == KNEE_R ? 12 : j == SHOULDER_L || j == SHOULDER_R ? 43 : 99;
            if (y0 < 99) {
                q.on(j == KNEE_L ? CALF_L : j == KNEE_R ? CALF_R : j).fill(field(x0, y0, -4 - reach, x1, y1, -2, (x, y, z) -> hash(Math.round(x * 1.5f) + 7, Math.round(y * 1.5f), Math.round(z * 1.5f)) < 0.13f * Math.pow(Math.max(0, 1 + (z + 2) / reach), 1.4)),
                        j == NECK ? HELM : j == KNEE_L || j == KNEE_R ? Look.BOOT : coat);
            }
        }
    }
}
