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
 * What the later augments look like as they grow into somebody, as far as it moves with their body; what moves by itself is in {@link Extras}.
 * <p>
 * The wings of a Glider Membrane are not here but in {@link ExtrasWings}: their skin is stretched anew each frame between arms, spars and hips. So what becomes
 * of that skin where it meets another augment (a moth's scales, a spider's web, a sac full of gas) is there as well, and nothing painted on the body reaches it.
 * The same goes for spare hands that spin ({@link ExtrasHands}).
 */
final class Growths {

    static final int FLESH = 0xd6b8a0, FLESHDARK = 0xa97f70, CREAM = 0xefe3c8, BONE = 0xeadfc8, BONEDARK = 0xd8ccb0, DARK = 0x17130f;
    private static final int EAR = 0xc99aa0, CRACK = 0x4a443c, STONE = 0x878072, STONEDARK = 0x716b60, LICHEN = 0x557330, MOSS = 0x6b8c3b, ROSE = 0xc77f86,
            HIDE = 0xa98a63, HIDEDARK = 0x8a6d4c, HOOF = 0x3a3029, HORN = 0xcbb78f, SILK = 0xe9efe9, FINE = 0xb9c6c6, SPINNER = 0xb9a9b0, EYES = glow(0xff9e4a, 0.5f), SEA = 0x3b8ea3,
            DEEP = 0x256f8b, FOAM = 0xe4f1f2, CLEAR = 0x9cc4c0, SPECK = glow(0x7fe8ff, 0.8f),
            HUSK = 0xcfc09c, SHELL = 0xb8ab90, SHELLDARK = 0x8f8470, RIDGE = 0xc9c3b1, MANTLE = 0xd68a7e, SUCKER = 0xd98d8f, FUR = 0xe6dcc6, FURDARK = 0xd3b48a;
    /** A storm vein that isn't charged. */
    static final int VEIN = glow(0x8fbedd, 0.3f);

    private static final int[] BODY = {HIPS, WAIST, NECK, SHOULDER_L, ELBOW_L, SHOULDER_R, ELBOW_R, HIP_L, KNEE_L, HIP_R, KNEE_R, SKIRT, PACK, CALF_L, CALF_R, FOOT_L, FOOT_R};

    private final Sculpt q;
    private final int coat;
    private final boolean near;

    private Growths(Sculpt q, int coat, boolean near) {
        this.q = q;
        this.coat = coat;
        this.near = near;
    }

    /**
     * Puts them on the joints of a figure that is being made, over the body and before what is worn.
     *
     * @param near whether it is for their own eyes, which see only their forearms and upper arms, from close by
     */
    static void over(Sculpt q, Outfit o, int coat, int scarf, boolean near) {
        Growths g = new Growths(q, coat, near);
        g.each(o, Kind.BOULDER, g::boulder);
        g.each(o, Kind.TIDAL_BLOOD, g::tide);
        g.each(o, Kind.STORM_VEIN, h -> veins(q, h, near, 0, 0, (x, y, z) -> VEIN));
        g.each(o, Kind.MOULT, g::moult);
        g.each(o, Kind.SPRING_SHINS, g::shins);
        g.each(o, Kind.SPINNERET, g::spinner);
        g.each(o, Kind.LIMPET_GRIP, h -> g.limpets(h, o.grown(Kind.SPRING_SHINS) >= BARE));
        g.each(o, Kind.GLIDER_MEMBRANE, g::folds);
        g.each(o, Kind.SPARE_HANDS, g::seams);
        g.each(o, Kind.BELL_THROAT, g::bell);
        g.each(o, Kind.RAM_BROW, g::brow);
        g.each(o, Kind.FEELERS, g::ruff);
        g.each(o, Kind.STING, g::root);
        Extras.ready(o);
    }

    private interface Grows {
        void to(float g);
    }

    private void each(Outfit o, Kind k, Grows what) {
        float g = o.grown(k);
        if (g > 0) {
            what.to(g);
        }
    }

    // ------------------------------------------------------------------ helpers

    static float[] at(float x, float y, float z) {
        return new float[]{x, y, z};
    }

    static float[] mix(float[] a, float[] b, float t) {
        return ExtrasRig.mix(a, b, t);
    }

    static Form rod3(float[] a, float[] b, float ra, float rb) {
        return rod(a[0], a[1], a[2], b[0], b[1], b[2], ra, rb);
    }

    /** How far something is that begins at one time and is done by another, 0 to 1. */
    private static float since(float g, float from, float to) {
        return Math.clamp((g - from) / (to - from), 0f, 1f);
    }

    /** Something long that grows from its root to its end between two times, thinner towards the end. */
    private void shoot(float g, float from, float to, float r0, float r1, int colour, float[]... way) {
        int n = way.length - 1;
        float far = since(g, from, to) * n;
        for (int i = 0; i < n && i < far; i++) {
            float part = Math.min(1, far - i);
            float[] end = mix(way[i], way[i + 1], part);
            float a = r0 + (r1 - r0) * i / n;
            q.put(rod3(way[i], end, a, a + (r1 - r0) * part / n), colour);
        }
    }

    private static int elbow(int s) {
        return s > 0 ? ELBOW_L : ELBOW_R;
    }

    private static int shoulder(int s) {
        return s > 0 ? SHOULDER_L : SHOULDER_R;
    }

    /** A place on an arm hanging down, 0 at the shoulder, a half at the elbow, 1 at the wrist. */
    static float[] arm(int s, float t) {
        float[] elbow = at(s * 8.6f, 34, 0.4f);
        return t < 0.5f ? mix(at(s * 6.8f, 43, 0), elbow, t * 2) : mix(elbow, at(s * 9.2f, 25.6f, 1.6f), t * 2 - 1);
    }

    private static int darker(int c, float by) {
        int r = 0;
        for (int k = 0; k <= 16; k += 8) {
            r |= Math.round((c >> k & 255) * by) << k;
        }
        return r;
    }

    // ------------------------------------------------------------------ spare hands, sting: where they come out

    /** At the sides of the chest the cloth swells over a seam, and opens when there is an arm to let out. */
    private void seams(float g) {
        int dark = darker(coat, 0.72f);
        float big = 0.45f + 0.55f * since(g, 0, 0.5f);
        for (int s = -1; s <= 1; s += 2) {
            float x0 = s * 6.2f;
            q.on(WAIST).put(egg(x0, 37.4f, 1.8f, 2.1f * big, 3.4f * big, 2.5f * big), coat);
            // A seam with stitches, that has begun to part.
            float open = 0.35f + 1.3f * since(g, 0.05f, 0.4f);
            q.paint(field(s > 0 ? 3 : -10, 37.4f - 3.2f * big, -2, s > 0 ? 10 : -3, 37.4f + 3.2f * big, 6,
                    (x, y, z) -> Math.abs(x) > 5.6f && Math.abs(z - 2.2f - (y - 37.4f) * 0.18f) < open * 0.5f + 0.2f), g < 0.3f ? FLESHDARK : dark);
            for (int i = -1; i <= 1 && g < 0.75f; i++) {
                float y = 37.4f + i * 1.9f * big;
                q.paint(box(s > 0 ? 3 : -10, y - 0.3f, 1.5f, s > 0 ? 10 : -3, y + 0.3f, 2.9f), darker(HUSK, 0.85f));
            }
        }
    }

    /** Under the pack the coat is cut open round what comes out of the small of the back. */
    private void root(float g) {
        float r = 1.6f + 2.6f * g;
        for (int j : new int[]{WAIST, SKIRT, HIPS}) {
            q.on(j).paint(ball(0, 27.6f, -4.4f, r + 0.9f), darker(coat, 0.6f));
        }
        q.on(HIPS).put(ball(0, 27.8f, -3.6f, r), (x, y, z) -> noise(x * 0.6f, y * 0.6f, z * 0.6f) > 0.55f ? 0x6a2f2f : 0x7e2430);
    }

    // ------------------------------------------------------------------ bell throat, feelers' ruff

    /** The throat opens into a horn of bone with ribs in it, braced across the chest. */
    private void bell(float g) {
        float n = 1 + 10 * (float) Math.pow(g, 0.9);
        float dy = -0.18f;
        float dz = 0.984f;
        float ay = 45;
        float az = 3.2f;
        q.on(WAIST);
        q.put(egg(0, 45, 4.2f, 2.2f, 2.2f, 1.6f), BONEDARK);
        q.put(field(-10, 34, 2, 10, 54, 18, (x, y, z) -> {
            float t = (y - ay) * dy + (z - az) * dz;
            return t > 0 && t < n + 0.8f && out(x, y - ay, z - az, t) < wide(t);
        }), (x, y, z) -> {
            float t = (y - ay) * dy + (z - az) * dz;
            boolean lip = t > n - 0.6f && g > 0.6f;
            return lip ? EAR : Math.floorMod((int) Math.floor(t * 1.1f), 3) == 0 ? BONEDARK : BONE;
        });
        q.cut(field(-10, 34, 2, 10, 54, 18, (x, y, z) -> {
            float t = (y - ay) * dy + (z - az) * dz;
            return t > 1.6f && t < n + 2 && out(x, y - ay, z - az, t) < wide(t) - 1.05f;
        }));
        q.put(ball(0, 44.8f, 4.9f, 1.25f), DARK);
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 4; i++) {
                shoot(g, 0.3f + i * 0.12f, 0.5f + i * 0.14f, 0.75f, 0.55f, BONEDARK,
                        at(s * 2, 42.6f - i * 3, 4.7f), at(s * 5.2f, 41.6f - i * 3, 4.1f), at(s * 6.9f, 40 - i * 3, 1.6f));
            }
        }
    }

    private static float out(float x, float y, float z, float t) {
        return (float) Math.sqrt(Math.max(0, x * x + y * y + z * z - t * t));
    }

    private static float wide(float t) {
        return 2.3f + (float) Math.pow(Math.max(0, t) / 11, 2.1) * 6.4f;
    }

    /** Moth's fur round the collar. */
    private void ruff(float g) {
        q.on(WAIST).fill(egg(0, 46, -0.4f, 7.6f, 3.2f, 5.6f).shell(1.1f).where((x, y, z) -> hash(Math.round(x * 1.5f), Math.round(y * 1.5f), Math.round(z * 1.5f)) < 0.85f
                && 0.3f + hash(Math.round(x * 1.5f), 3, Math.round(z * 1.5f)) * 0.6f <= g), FUR);
        q.paint(egg(0, 46, -0.4f, 7.6f, 3.2f, 5.6f).shell(1.3f).where((x, y, z) -> 0.3f + hash(Math.round(x * 1.5f), 3, Math.round(z * 1.5f)) * 0.6f <= g),
                (x, y, z) -> hash(Math.round(x * 1.5f), 1, Math.round(z * 1.5f)) < 0.5f ? FUR : FURDARK);
    }

    // ------------------------------------------------------------------ boulder

    /** Stone in two shades, cracked; with moss, mostly where rain would lie: on the head, the shoulders and the forearms. */
    static int stone(float x, float y, float z) {
        float wet = y > 42 || y > 29 && y < 34 && Math.abs(x) > 7.5f ? 0.63f : 0.76f;
        float n = noise(x * 0.3f + 3, y * 0.3f, z * 0.3f);
        if (noise(x * 0.5f, y * 0.5f, z * 0.5f) > wet) {
            return LICHEN;
        }
        return Math.abs(noise(x * 0.42f + 9, y * 0.42f, z * 0.42f) - 0.5f) < 0.016f ? CRACK : n > 0.62f ? 0xa09889 : n > 0.46f ? STONE : STONEDARK;
    }

    /** Patches of stone that spread and join, with lumps where the weather has left most of it; at last moss grows on it, and flowers. */
    private void boulder(float g) {
        Where patch = (x, y, z) -> {
            float n = noise(x * 0.26f + 2, y * 0.2f, z * 0.26f);
            return n > 0.4f && (1 - n) * 1.45f <= g + 0.1f && !(y > 49 && z > 1.5f);
        };
        for (int j : BODY) {
            q.on(j).paint(field(-15, 0, -14, 15, 60, 9, patch), Growths::stone);
        }
        // Where most of it has gathered it is thick.
        Where thick = (x, y, z) -> patch.at(x, y, z) && noise(x * 0.4f + 5, y * 0.33f, z * 0.4f) > 0.52f - 0.1f * g;
        for (int s = -1; s <= 1; s += 2) {
            q.on(shoulder(s)).put(rod(s * 6.8f, 43, 0, s * 8.6f, 34, 0.4f, 2.9f, 2.7f).where(thick), Growths::stone);
            q.on(elbow(s)).put(rod(s * 8.6f, 34, 0.4f, s * 9.2f, 26, 1.6f, near ? 2.2f : 2.6f, near ? 2 : 2.4f).where(thick), Growths::stone);
            q.on(s > 0 ? KNEE_L : KNEE_R).put(rod(s * 3.4f, 13, 0.8f, s * 3.5f, 4, 0.2f, 3, 3).where(thick), Growths::stone);
        }
        lump(g, 0.4f, WAIST, -7.4f, 44.6f, 0, 3.8f, 3, 3.8f);
        lump(g, 0.55f, WAIST, 7.6f, 44.2f, -0.4f, 3.4f, 2.6f, 3.6f);
        float k = near ? 0.8f : 1;
        lump(g, 0.5f, ELBOW_R, -9.3f, 28.6f, 1.2f, 2.8f * k, 3.8f, 2.8f * k);
        lump(g, 0.7f, ELBOW_L, 9.2f, 30, 1, 2.7f * k, 3.4f, 2.7f * k);
        lump(g, 0.75f, NECK, 0, 55.4f, -1.6f, 4.4f, 2.4f, 4);
        lump(g, 0.6f, SKIRT, -5.2f, 20, 3.6f, 2.9f, 3.6f, 2.2f);
        lump(g, 0.8f, KNEE_L, 3.6f, 13, 1.6f, 2.8f, 3.2f, 2.4f);
        for (float[] c : new float[][]{{-8.6f, 47, 0, WAIST}, {1.4f, 57.4f, -2, NECK}}) {
            q.on((int) c[3]);
            shoot(g, 0.85f, 0.95f, 0.5f, 0.45f, MOSS, at(c[0], c[1], c[2]), at(c[0] + 0.4f, c[1] + 2.6f, c[2]));
            if (g > 0.95f) {
                q.put(ball(c[0] + 0.4f, c[1] + 3.2f, c[2], 1), ROSE);
            }
        }
    }

    private void lump(float g, float when, int joint, float x, float y, float z, float rx, float ry, float rz) {
        float k = since(g, when * 0.45f, when);
        if (k > 0) {
            k = 0.45f + 0.55f * k;
            q.on(joint).put(egg(x, y, z, rx * k, ry * k, rz * k).where((a, b, c) -> noise(a * 0.8f, b * 0.8f, c * 0.8f) > 0.16f), Growths::stone);
        }
    }

    // ------------------------------------------------------------------ tidal blood

    /** One side of them turns clear, and there is a sea in it: the right one, whose arm they have before their eyes. */
    private void tide(float g) {
        Paint sea = (x, y, z) -> {
            float level = 34 + (float) Math.sin(x * 0.5f + z * 0.4f) * 0.9f;
            float n = noise(x * 0.7f, y * 0.7f, z * 0.7f);
            return y > level + 0.6f ? n > 0.72f ? FOAM : CLEAR : y > level - 0.6f ? FOAM : n > 0.74f ? SPECK : y + (n - 0.5f) * 8 < 22 ? DEEP : SEA;
        };
        Where side = (x, y, z) -> z > -4.5f && (x < -6.2f && y > 19 && y < 46 || Math.hypot((x + 2.5f) / 6.4f, (y - 37) / 9.4f) < 1 && z > -2 || x < -0.4f && y < 30 && y > 2);
        for (int j : new int[]{WAIST, HIPS, SKIRT, SHOULDER_R, ELBOW_R, HIP_R, KNEE_R, FOOT_R}) {
            q.on(j).paint(field(-14, 0, -9, 6, 47, 9, (x, y, z) -> side.at(x, y, z)
                    && Delver.len((x + 8) / 9, (y - 32) / 22, z / 9) + (noise(x * 0.4f, y * 0.4f, z * 0.4f) - 0.5f) * 0.3f <= 0.15f + g * 0.97f), sea);
        }
        // Drops that have come out of it, and stay on it.
        for (int i = 0; i < 6; i++) {
            if (0.55f + i * 0.06f <= g) {
                float[] c = arm(-1, 0.3f + i * 0.11f);
                double a = i * 2.4;
                Form drop = ball(c[0] + 2.1f * (float) Math.cos(a), c[1], c[2] + 2.1f * (float) Math.sin(a), near ? 0.55f : 0.8f);
                q.on(0.3f + i * 0.11f < 0.5f ? SHOULDER_R : ELBOW_R).fill(drop, i % 3 == 0 ? FOAM : 0x58b7d8);
            }
        }
    }

    // ------------------------------------------------------------------ storm vein

    /**
     * Veins that wind up both arms from the fingers, with short forks; the same on any figure that has the joints of a body's arms.
     *
     * @param charge how charged they are: calm, they come to the surface only here and there
     * @param more   how much thicker they are than they were
     */
    static void veins(Sculpt q, float g, boolean near, float charge, float more, Paint paint) {
        int n = 22;
        float hidden = 0.45f * (float) Math.pow(1 - charge, 0.6);
        for (int s = -1; s <= 1; s += 2) {
            for (int k = 0; k < 3; k++) {
                float salt = k;
                for (int i = n - 1; i >= 0; i--) {
                    float t = i / (float) n;
                    // From the wrists up, one a little behind the other.
                    if (1 - t > 0.12f + g * 1.05f - k * 0.1f) {
                        break;
                    }
                    q.on(t < 0.5f ? shoulder(s) : elbow(s));
                    float[] a = vein(s, k, t);
                    float[] b = vein(s, k, (i + 1) / (float) n);
                    float r = 0.44f + more;
                    Where calm = (x, y, z) -> noise(x * 0.22f, y * 0.16f + salt, z * 0.22f) > hidden;
                    q.fill(rod3(a, b, r, r).where(calm), 0);
                    q.paint(rod3(a, b, r, r).where(calm), paint);
                    if (i % 7 == 3) {
                        q.put(rod(a[0], a[1], a[2], a[0] + s * (near ? 1 : 1.8f), a[1] - 2, a[2] + 1, r - 0.04f).where(calm), paint);
                    }
                }
            }
            q.on(elbow(s));
            for (int i = -1; i <= 1; i += 2) {
                Form f = rod(s * 9.4f + i, 24.8f, 3.2f, s * 9.4f + i * 0.9f, 22.4f + 0.5f * i, 3.4f, 0.4f);
                if (more > 0) {
                    q.put(f, paint);
                } else {
                    q.paint(f, paint);
                }
            }
        }
    }

    private static float[] vein(int s, int k, float t) {
        float[] p = arm(s, t);
        double a = k * 2.1 + t * 3 + Math.sin(t * 17 + k * 2.1) * 0.7;
        float r = 2.45f - t * 0.55f + (t > 0.86f ? 0.35f : 0);
        return at(p[0] + (float) Math.cos(a) * r, p[1], p[2] + (float) Math.sin(a) * r);
    }

    // ------------------------------------------------------------------ moult

    /** Dry sheets of skin that lift off the back and the shoulders, always half shed. */
    private void moult(float g) {
        Where dry = (x, y, z) -> {
            float n = noise(x * 0.32f + 7, y * 0.24f, z * 0.32f);
            return n > 0.42f && (1 - n) * 1.3f <= 0.13f + g * 0.85f;
        };
        Paint husk = (x, y, z) -> noise(x * 0.32f + 7, y * 0.24f, z * 0.32f) < 0.47f || noise(x * 0.9f, y * 0.9f, z * 0.9f) > 0.68f ? CREAM : HUSK;
        for (int s = -1; s <= 1; s += 2) {
            q.on(shoulder(s)).fill(rod(s * 6.8f, 43, 0, s * 8.6f, 34, 0.4f, 2.9f, 2.6f).where(dry), 0);
            q.paint(rod(s * 6.8f, 43, 0, s * 8.6f, 34, 0.4f, 2.9f, 2.6f).where((x, y, z) -> dry.at(x, y, z)), husk);
            q.on(elbow(s)).fill(rod(s * 8.6f, 34, 0.4f, s * 9.2f, 26.4f, 1.6f, near ? 2.3f : 2.6f, near ? 2.1f : 2.4f).where(dry), 0);
            q.paint(rod(s * 8.6f, 34, 0.4f, s * 9.2f, 26.4f, 1.6f, 2.6f, 2.4f).where(dry), husk);
        }
        if (near) {
            return;
        }
        Form chest = egg(0, 37.4f, 0, 8.2f, 9.4f, 5.9f).where((x, y, z) -> z < 3.4f && y > 30);
        q.on(WAIST).fill(chest.where(dry), 0).paint(chest.where(dry), husk);
        Form crown = egg(0, 52.4f, -0.1f, 5.9f, 6.5f, 6).where((x, y, z) -> z < 1.4f && y > 49.6f);
        q.on(NECK).fill(crown.where(dry), 0).paint(crown.where(dry), husk);
        q.on(SKIRT).paint(field(-13, 9, -14, 13, 31, 2, dry), husk);
        // Whole sheets of it, curling away.
        sheet(g, 0.2f, WAIST, at(-7, 46, -1), at(-11.5f, 49.4f, -3), at(-14.6f, 46.6f, -5));
        sheet(g, 0.35f, WAIST, at(7, 45, -2), at(12, 47, -5.6f), at(13.4f, 42, -8.4f));
        sheet(g, 0.5f, NECK, at(2, 57, -3), at(3.4f, 60.4f, -7), at(2, 59.6f, -11));
        sheet(g, 0.45f, SKIRT, at(-5, 15, -6), at(-8, 10.8f, -8.4f), at(-9.8f, 10.4f, -11.4f));
        sheet(g, 0.6f, SKIRT, at(6.6f, 16, 2.6f), at(9.2f, 11.6f, 4), at(10.4f, 10.6f, 6.8f));
    }

    private void sheet(float g, float when, int joint, float[] a, float[] b, float[] c) {
        q.on(joint);
        float far = since(g, when, when + 0.45f);
        for (int i = -2; i <= 2 && far > 0; i++) {
            float[] p = at(a[0] + i * 0.62f, a[1], a[2] + i * 0.55f);
            float[] m = at(b[0] + i * 0.92f, b[1] - Math.abs(i) * 0.3f, b[2] + i * 0.85f);
            float[] e = at(c[0] + i * 0.6f, c[1] - Math.abs(i) * 0.4f, c[2] + i * 0.6f);
            shoot(far, -0.2f - 0.1f * Math.abs(i % 2), 1.05f + 0.12f * hash(i, 4, joint), 0.62f, 0.46f, Math.abs(i) == 2 ? CREAM : HUSK,
                    p, mix(mix(p, m, 0.55f), mix(m, e, 0.1f), 0.4f), m, e);
        }
    }

    // ------------------------------------------------------------------ spring shins

    /** How grown spring shins are when the boots are gone. */
    private static final float BARE = 0.28f;

    /** The boots go. Under the knee the leg bends back on itself, with a coil of tendon behind it, and stands on a hoof. */
    private void shins(float g) {
        float k = ExtrasRig.ramp(g, 0.02f, 0.75f);
        boolean boots = g < BARE;
        for (int s = -1; s <= 1; s += 2) {
            float x = s * 3.5f;
            float[] knee = at(s * 3.4f, 15, 0.7f);
            float[] hock = at(x * (1.04f + 0.08f * k), 8.8f, -1.2f - 5.4f * k);
            float[] ankle = at(x * 1.05f, 3, 0.4f);
            q.on(s > 0 ? KNEE_L : KNEE_R);
            q.cut(field(x - 4, -1, -5, x + 4, 12.8f, 8, (a, y, z) -> true));
            q.put(rod3(knee, at(x * 1.04f, 13, 0.8f + 1.2f * k), 2.5f, 2.4f), HIDE);
            Paint fur = (a, y, z) -> boots && y < 9.4f ? y > 8.2f ? Look.LEATHER : Look.BOOT : noise(a * 0.9f, y * 0.35f, z * 0.9f) > 0.6f ? HIDEDARK : HIDE;
            q.put(rod3(at(x * 1.04f, 13, 0.8f + 1.2f * k), hock, 2.4f, 1.75f), fur);
            q.put(rod3(hock, ankle, 1.75f, boots ? 1.9f : 1.5f), fur);
            // The tendon behind, coil by coil.
            float[] heel = at(ankle[0], ankle[1] + 0.8f, ankle[2] - 2 - 0.6f * k);
            for (int i = 0; i < 7 && g > 0.3f + i * 0.07f; i++) {
                float[] c = mix(at(hock[0], hock[1] - 0.5f, hock[2] - 1.5f), heel, i / 6f);
                float bows = 0.9f * (float) Math.sin(Math.PI * i / 6);
                q.put(rod(c[0] - 0.9f, c[1] + 0.25f, c[2] - bows, c[0] + 0.9f, c[1] - 0.25f, c[2] - bows, 0.72f + 0.12f * k), i % 2 == 0 ? ROSE : FLESH);
            }
            shoot(g, 0.6f, 0.95f, 1.1f, 0.45f, HORN, at(hock[0], hock[1] + 0.2f, hock[2] - 0.9f), at(hock[0] * 1.02f, hock[1] + 2.4f, hock[2] - 4));
            q.on(s > 0 ? FOOT_L : FOOT_R);
            if (boots) {
                // The toe of the boot has burst.
                q.cut(field(x - 4, -1, 3.4f, x + 4, 5, 8, (a, y, z) -> true));
            } else {
                q.cut(field(x - 4, -1, -5, x + 4, 5, 9, (a, y, z) -> true));
                q.put(rod(x * 1.05f, 3, 0.2f, x * 1.05f, 1.5f, 4.6f, 1.6f, 1.45f), HIDEDARK);
            }
            for (int e = -1; e <= 1; e += 2) {
                q.put(rod(x * 1.05f + e * 1.15f, 1.35f, 4, x * 1.05f + e * 1.6f, 0.95f, 5.4f + 2.4f * k, 1.1f, 0.75f), HOOF);
            }
            q.on(s > 0 ? HIP_L : HIP_R).paint(rod(s * 3.3f, 18, 0.6f, s * 3.4f, 14, 0.8f, 3.4f)
                    .where((a, y, z) -> y < 14.6f + 3.4f * g + (hash(Math.round(a * 1.5f), 7, Math.round(z * 1.5f)) - 0.5f) * 2.4f), HIDE);
            // What grows on the calves of others has no place here.
            q.on(s > 0 ? CALF_L : CALF_R).cut(field(x - 4, 3, -9, x + 4, 15.5f, 3, (a, y, z) -> true));
        }
    }

    // ------------------------------------------------------------------ spinneret

    /** Silk winds round the forearms, a spinner opens at each wrist, and there are more eyes in the helmet than there were. */
    private void spinner(float g) {
        for (int s = -1; s <= 1; s += 2) {
            q.on(elbow(s));
            for (int i = 0; i < 6; i++) {
                if (0.12f + (5 - i) * 0.09f <= g) {
                    float[] c = arm(s, 0.55f + i * 0.066f);
                    float lean = (i % 2 == 0 ? 0.16f : -0.13f) * s;
                    float r = near ? 2.15f : 2.35f;
                    q.put(field(c[0] - 3, c[1] - 1.6f, c[2] - 3, c[0] + 3, c[1] + 1.6f, c[2] + 3,
                            (x, y, z) -> Math.hypot(x - c[0], z - c[2]) < r && Math.abs(y - c[1] - (x - c[0]) * lean - (z - c[2]) * 0.1f) < 0.42f), i % 3 == 1 ? FINE : SILK);
                }
            }
            // On the outside of the wrist, out of the way of the hand.
            float k = 0.45f + 0.55f * since(g, 0.05f, 0.5f);
            float wx = s * 10.3f;
            float wy = 26.4f;
            float wz = 3.2f;
            q.put(egg(wx, wy, wz, 1.6f * k, 2.2f * k, 1.7f * k), (x, y, z) -> y < wy - 1.2f * k ? FLESHDARK : noise(x, y, z) > 0.6f ? 0xd9cfd0 : SPINNER);
            for (int i = -1; i <= 1 && g > 0.3f; i++) {
                q.put(rod(wx + i * 0.7f, wy - 1.6f * k, wz + 0.5f, wx + i * 0.95f, wy - 2.5f * k, wz + 1.1f, 0.46f), DARK);
            }
            // A loose end of thread.
            shoot(g, 0.5f, 0.9f, 0.45f, 0.42f, SILK, at(wx, wy - 2.4f, wz + 1), at(wx + s * 0.5f, wy - 5, wz + 1.6f), at(wx + s * 0.2f, wy - 7.4f, wz + 1.2f));
        }
        if (near) {
            return;
        }
        // Threads across the shoulders.
        q.on(WAIST);
        for (int i = 0; i < 7; i++) {
            float x = -6 + i * 2;
            shoot(g, 0.5f + i % 3 * 0.12f, 0.75f + i % 3 * 0.12f, 0.46f, 0.44f, i % 2 == 0 ? FINE : SILK,
                    at(x, 45 - Math.abs(x) * 0.12f, 0.6f), at(x * 0.96f, 43.4f, 3.6f - Math.abs(x) * 0.12f), at(x * 0.86f + 0.5f, 39.6f - i % 3 * 1.3f, 5 - Math.abs(x) * 0.18f));
        }
        q.on(NECK);
        float[][] eyes = {{-1.3f, 56.1f}, {1.3f, 56.1f}, {-3.3f, 55}, {3.3f, 55}};
        for (int i = 0; i < 4; i++) {
            if (g > 0.62f + i * 0.08f) {
                float x = eyes[i][0];
                float z = 3.8f - Math.abs(x) * 0.32f;
                q.put(ball(x, eyes[i][1], z, 1.25f), DARK);
                q.put(ball(x, eyes[i][1], z + 0.95f, 0.62f), EYES);
            }
        }
    }

    // ------------------------------------------------------------------ limpets

    /** Big shells, one on each forearm, shoulder and knee, with a foot of flesh round them; and suckers on the palms and the toes. */
    private void limpets(float g, boolean hooves) {
        for (int s = -1; s <= 1; s += 2) {
            q.on(elbow(s));
            if (near) {
                // They look along the arm: on its back, where they see it.
                limpet(since(g, 0, 0.55f), s * 9.9f, 30.4f, 2.1f, s * 0.75f, 0, 0.8f, 3.2f, 3.2f);
            } else {
                limpet(since(g, 0, 0.55f), s * 10.2f, 30.6f, 0.5f, s, 0.12f, 0.1f, 4.5f, 4.6f);
            }
            palm(g, s);
            q.on(shoulder(s));
            limpet(since(g, 0.3f, 0.75f), s * 8.4f, 41.4f, -0.4f, s * 0.8f, 0.6f, -0.05f, 3.6f, 3.4f);
            q.on(s > 0 ? KNEE_L : KNEE_R);
            limpet(since(g, 0.45f, 0.9f), s * 3.7f, hooves ? 13.4f : 8.4f, hooves ? 3.4f : 1.9f, s * 0.2f, 0.12f, 1, 2.9f, 3);
            q.on(s > 0 ? FOOT_L : FOOT_R);
            for (int i = -1; i <= 1 && g > 0.7f && !hooves; i++) {
                q.put(ball(s * 3.5f + i * 1.5f, 1.1f, 5.1f - Math.abs(i) * 0.5f, 0.95f), SUCKER);
            }
        }
    }

    private void palm(float g, int s) {
        if (near) {
            return; // the palm is turned away from their eyes
        }
        float k = 0.6f + 0.4f * since(g, 0.05f, 0.4f);
        q.put(egg(s * 9.6f, 22.6f, 3.4f, 2.5f * k, 2.8f * k, 1), MANTLE);
        for (int i = 0; i < 7; i++) {
            double a = i * 1.047;
            float r = i == 0 ? 0 : 1.75f * k;
            if (0.12f + i * 0.05f <= g) {
                q.put(ball(s * 9.6f + (float) Math.cos(a) * r, 22.6f + (float) Math.sin(a) * r, 4.2f, i == 0 ? 0.95f : 0.75f), SUCKER);
            }
        }
        for (int i = -1; i <= 1 && g > 0.5f; i++) {
            q.put(ball(s * 9.6f + i * 1.4f, 19.6f, 3.4f, 0.85f), SUCKER);
        }
    }

    /** One of them sitting on a place, its point that way: a ribbed cone, with a worn pale top. */
    private void limpet(float how, float cx, float cy, float cz, float nx, float ny, float nz, float wide, float high) {
        if (how <= 0) {
            return;
        }
        float k = 0.5f + 0.5f * how;
        float r0 = wide * k;
        float h0 = high * k;
        float l = Delver.len(nx, ny, nz);
        float[] n = {nx / l, ny / l, nz / l};
        float[] u = Math.abs(n[1]) > 0.8f ? new float[]{1, 0, 0} : new float[]{0, 1, 0};
        float[] e1 = ExtrasRig.cross(u, n);
        float[] e2 = ExtrasRig.cross(n, e1);
        float m = r0 + h0 + 1.6f;
        Where shell = (x, y, z) -> {
            float[] p = {x - cx, y - cy, z - cz};
            float h = ExtrasRig.dot(p, n);
            float a = (float) Math.atan2(ExtrasRig.dot(p, e2), ExtrasRig.dot(p, e1));
            return h >= 0 && h <= h0 && out(p[0], p[1], p[2], h) <= r0 * Math.pow(1 - h / h0, 0.75) + (h < 1 && Math.cos(a * 8) > 0 ? 0.4f : 0);
        };
        q.put(field(cx - m, cy - m, cz - m, cx + m, cy + m, cz + m, (x, y, z) -> {
            float[] p = {x - cx, y - cy, z - cz};
            float h = ExtrasRig.dot(p, n);
            float a = (float) Math.atan2(ExtrasRig.dot(p, e2), ExtrasRig.dot(p, e1));
            return h > -0.9f && h < 0.15f && out(p[0], p[1], p[2], h) < r0 + 0.8f + 0.6f * Math.cos(a * 7);
        }), MANTLE);
        q.put(field(cx - m, cy - m, cz - m, cx + m, cy + m, cz + m, shell), (x, y, z) -> {
            float[] p = {x - cx, y - cy, z - cz};
            float h = ExtrasRig.dot(p, n);
            float a = (float) Math.atan2(ExtrasRig.dot(p, e2), ExtrasRig.dot(p, e1));
            float up = h / h0;
            return up > 0.8f ? CREAM : up < 0.13f || up > 0.4f && up < 0.54f ? SHELLDARK : Math.cos(a * 8) > 0.1 ? RIDGE : SHELL;
        });
    }

    // ------------------------------------------------------------------ glider membrane

    /** As they see it themselves: the skin gathered along the outside of the forearms. From outside the whole wing is seen ({@link ExtrasWings}). */
    private void folds(float g) {
        if (!near) {
            return;
        }
        for (int s = -1; s <= 1; s += 2) {
            q.on(elbow(s));
            float wide = 1 + 1.6f * g;
            for (int i = 0; i < 2; i++) {
                float out = i == 0 ? 0.88f : 1;
                float ahead = i == 0 ? 0.47f : -0.1f;
                for (int j = 0; j < 12; j++) {
                    float[] a = arm(s, 0.5f + j * 0.04f);
                    float w = wide * (0.55f + 0.45f * (float) Math.sin(j * 1.1f + i * 2 + 1)) * Math.min(1, Math.min(j + 1, 12 - j) / 4f);
                    int c = (j + i) % 4 == 3 ? ExtrasWings.VEIN : i == 0 ? ExtrasWings.MEMBRANE : ExtrasWings.FAINT;
                    q.fill(rod(a[0], a[1], a[2], a[0] + s * (1.8f + w) * out, a[1] - 0.3f, a[2] + (1.8f + w) * ahead, 0.46f), c);
                }
            }
        }
    }

    // ------------------------------------------------------------------ ram brow

    /** A plate of horn over the brow, two horns that curl back round the ears, and more of it over the shoulders. */
    private void brow(float g) {
        Paint horn = (x, y, z) -> noise(x * 0.6f, y * 0.6f, z * 0.6f) > 0.6f ? HIDEDARK : HORN;
        q.on(NECK);
        float down = 58.4f - 4.4f * since(g, 0, 0.6f);
        q.put(egg(0, 52.6f, 0.6f, 5.5f, 5.9f, 5.7f).shell(0.7f).where((x, y, z) -> z > 0.4f && y > down + Math.abs(x) * 0.1f && y < 60 && Math.abs(x) < 4.8f), horn);
        shoot(g, 0.05f, 0.5f, 1.35f, 0.9f, HORN, at(0, 57.6f, 2.8f), at(0, 56, 4.8f), at(0, 54.4f, 5.9f));
        float far = 1.2f + 9.8f * since(g, 0.05f, 1);
        float thick = 0.62f + 0.38f * g;
        for (int s = -1; s <= 1; s += 2) {
            float[] p = at(s * 4, 56.6f, 1.6f);
            for (int i = 1; i <= far + 1 && i < 12; i++) {
                float part = Math.min(1, far - i + 1);
                double a = (i - 1 + part) * 0.44;
                float at = i - 1 + part;
                float[] r = at(s * (4.4f + at * 0.62f), 56.4f + (float) Math.sin(a) * 5.4f, 1.6f - (1 - (float) Math.cos(a)) * 5);
                // The last piece of it is always a point.
                float tip = Math.clamp((far - i + 1) / 2.5f, 0.3f, 1);
                q.put(rod3(p, r, (2.3f - i * 0.14f) * thick * Math.min(1, tip + 0.2f), (2.2f - i * 0.14f) * thick * tip), i % 2 == 1 ? HORN : HIDEDARK);
                p = r;
            }
            for (int i = 0; i < 3 && g > 0.4f + i * 0.17f; i++) {
                q.on(WAIST).put(egg(s * (7 - i * 0.3f), 44 - i * 1.6f, 0.4f, 2.8f, 1.3f, 3), i % 2 == 0 ? BONEDARK : HORN);
                q.on(NECK);
            }
        }
    }
}
