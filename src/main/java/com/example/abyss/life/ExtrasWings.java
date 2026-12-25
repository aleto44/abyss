package com.example.abyss.life;

import com.example.abyss.item.Kind;
import com.example.abyss.life.Sculpt.Paint;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.example.abyss.life.ExtrasRig.go;
import static com.example.abyss.life.ExtrasRig.mix;
import static com.example.abyss.life.ExtrasRig.onChest;
import static com.example.abyss.life.ExtrasRig.onForearm;
import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/**
 * The wings of a Glider Membrane: bones that fan out from the wrists, and a skin between those, the arms and the hips. Folded they hang at the sides as the workshop
 * drew them; with the arms held out they are as wide as a person is tall. Each patch of the skin is stretched between three places that move.
 */
final class ExtrasWings {

    /** What the skin has become: itself; a moth's, a web, or full of gas, where it has met another augment. */
    enum Hide {SKIN, MOTH, WEB, GAS}

    static final int MEMBRANE = 0xe6a88f, FAINT = 0xd6977e, VEIN = 0xb87058, BONE = 0xeadfc8, KNUCKLE = 0xd8ccb0, MOTHDARK = 0x6e553c,
            MOTHMID = 0xa88c66, MOTHLIGHT = 0xc9ae84, INK = 0x1d1b22, CREAM = 0xefe3c8, EYE = Sculpt.glow(0xff9e4a, 0.5f), FRINGE = 0xefe3c4, SILK = 0xe9efe9,
            FINE = 0xb9c6c6, DROP = Sculpt.glow(0xb9f3ff, 0.6f), GAS = Sculpt.glow(0xd0bdec, 0.12f), GASVEIN = 0x9f78c9;

    /** Where the points of the bones are at the sides, and with the arms out: from the left wrist, to the left and up; the first of them grows from the elbow. */
    private static final float[][] FOLDED = {{11.9f, 5.5f, -1.4f}, {13.8f, 1.9f, -1.6f}, {8.8f, -12.1f, -1.2f}, {1.4f, -11.6f, -0.9f}};
    private static final float[][] SPREAD = {{14.4f, 9.4f, -2.4f}, {18.4f, -4.6f, -2.4f}, {13.4f, -21.6f, -2}, {1.4f, -31, -1.4f}};
    private static final float[][] WRIST = {{9.2f, 25.6f}, {22.6f, 46.6f}};
    private static final float[][] ELBOW = {{8.6f, 34}, {14.8f, 44.6f}};

    /** The corners of the skin: shoulder, elbow, wrist, the four points, its lowest place at the side, the hip. */
    private static final int S = 0, E = 1, W = 2, T = 3, L = 7, H = 8, CORNERS = 9;
    /** Its patches. Those whose number is below {@link #EDGES} end in the open between their second corner and their third, and hang in a curve there. */
    private static final int[][] PATCHES = {{W, T, T + 1}, {W, T + 1, T + 2}, {W, T + 2, T + 3}, {W, T + 3, L}, {E, W, T}, {S, E, T}, {W, L, H}, {W, H, E}, {E, H, S}};
    private static final int EDGES = 4;
    private static final int BONES = 4;
    private static final int SIDE = PATCHES.length + BONES;

    private record Key(int step, Hide hide) {
    }

    private static final Map<Key, Figure> MADE = new ConcurrentHashMap<>();

    private ExtrasWings() {
    }

    static Hide hide(Outfit o) {
        float g = o.grown(Kind.GLIDER_MEMBRANE);
        return Delver.joined(o.grown(Kind.FEELERS), g) > 0 ? Hide.MOTH : Delver.joined(o.grown(Kind.SPINNERET), g) > 0 ? Hide.WEB
                : Delver.joined(o.grown(Kind.FLOATER_SACS), g) > 0 ? Hide.GAS : Hide.SKIN;
    }

    static Figure figure(Outfit o) {
        return MADE.computeIfAbsent(new Key(Extras.step(o.grown(Kind.GLIDER_MEMBRANE)), hide(o)), ExtrasWings::make);
    }

    /** How long the bones are by then, of what they come to. */
    private static float long_(float g) {
        return 0.16f + 0.84f * (float) Math.pow(g, 0.85);
    }

    /** One corner as it was drawn, folded ({@code k} 0) or spread (1), on the left side. */
    private static float[] corner(int i, int k, float g) {
        float[] w = WRIST[k];
        float n = long_(g);
        return switch (i) {
            case S -> new float[]{6.8f, 38 + 5 * n};
            case E -> ELBOW[k];
            case W -> w;
            case L -> new float[]{5.4f, 26 - 14 * n};
            case H -> new float[]{5.4f, 28};
            default -> {
                float[] to = (k == 0 ? FOLDED : SPREAD)[i - T];
                float[] from = i == T && k == 0 ? ELBOW[0] : w;
                yield new float[]{from[0] + to[0] * n, from[1] + to[1] * n};
            }
        };
    }

    /** How a patch is made: how long its first side is, and where its third corner is then; halfway between folded and spread. */
    private static float[] cut(int[] patch, float g) {
        float ab = side(patch[0], patch[1], g);
        float ac = side(patch[0], patch[2], g);
        float bc = side(patch[1], patch[2], g);
        float x = (ab * ab + ac * ac - bc * bc) / (2 * ab);
        return new float[]{ab, x, (float) Math.sqrt(Math.max(0.5f, ac * ac - x * x))};
    }

    private static float side(int i, int j, float g) {
        float n = 0;
        for (int k = 0; k < 2; k++) {
            float[] a = corner(i, k, g);
            float[] b = corner(j, k, g);
            n += (float) Math.hypot(a[0] - b[0], a[1] - b[1]) / 2;
        }
        return Math.max(1, n);
    }

    private static float bone(int i, float g) {
        return i == 0 ? (float) (Math.hypot(FOLDED[0][0], FOLDED[0][1]) + Math.hypot(SPREAD[0][0], SPREAD[0][1])) / 2 * long_(g) : side(W, T + i, g);
    }

    private static Figure make(Key key) {
        float g = Math.max(0.05f, key.step / (float) Outfit.STEPS);
        Sculpt q = new Sculpt();
        for (int s = 1; s >= -1; s -= 2) {
            for (int i = 0; i < PATCHES.length; i++) {
                q.joint(0, 0, Look.CUBE / 2);
                patch(q, i, g, key.hide, s);
            }
            for (int i = 0; i < BONES; i++) {
                q.joint(0, 0, 0);
                float n = bone(i, g);
                float r = 0.5f + 0.45f * g;
                int c = key.hide == Hide.MOTH ? MOTHDARK : BONE;
                float bows = (0.6f - 0.35f * i) * g;
                q.put(rod(0, 0, 0, 0, n * 0.5f, bows, r, 0.8f * r), c);
                q.put(rod(0, n * 0.5f, bows, 0, n, 0, 0.8f * r, 0.45f), c);
                if (g > 0.3f) {
                    q.put(ball(0, n * 0.5f, bows, r * 1.05f), key.hide == Hide.MOTH ? MOTHDARK : KNUCKLE);
                    q.put(ball(0, n, 0, 0.8f), key.hide == Hide.MOTH ? MOTHDARK : KNUCKLE);
                }
            }
        }
        return q.finish(Look.CUBE);
    }

    private static void patch(Sculpt q, int i, float g, Hide hide, int s) {
        int[] c = PATCHES[i];
        float[] cut = cut(c, g);
        float[] a = corner(c[0], 0, g);
        float[] b = corner(c[1], 0, g);
        float[] d = corner(c[2], 0, g);
        float hangs = i == 0 ? 0.17f : i == 1 ? 0.2f : i == 2 ? 0.16f : 0.22f;
        // How far a cube may be over the edge: half its own size, so that no gap stays between two patches.
        float ea = 0.3f / cut[2];
        Paint paint = (x, y, z) -> {
            float wd = y / cut[2];
            float wb = (x - cut[1] * wd) / cut[0];
            float wa = 1 - wb - wd;
            return colour(hide, (a[0] * wa + b[0] * wb + d[0] * wd), a[1] * wa + b[1] * wb + d[1] * wd, i < EDGES ? wa - hangs * edge(wb, wd) : 1, s);
        };
        q.put(ExtrasRig.sheet(Math.min(0, cut[1]) - 0.4f, -0.3f, Math.max(cut[0], cut[1]) + 0.4f, cut[2] + 0.3f, (x, y, z) -> {
            float wd = y / cut[2];
            float wb = (x - cut[1] * wd) / cut[0];
            float wa = 1 - wb - wd;
            float over = i < EDGES ? hangs * edge(wb, wd) : -ea;
            return wd > -ea && wb > -ea && wa > over;
        }), paint);
    }

    /** How deep the hem hangs in between two bones, 0 at either. */
    private static float edge(float wb, float wd) {
        float u = Math.clamp(wd / Math.max(1e-3f, wb + wd), 0f, 1f);
        return (float) Math.sin(Math.PI * u);
    }

    /** Its colour at a place as it hangs folded; {@code in} is how far in from the hem that is, 0 at it. */
    private static int colour(Hide hide, float x, float y, float in, int s) {
        double r = Math.hypot(x - 9.2, y - 26);
        double a = Math.atan2(y - 26, x - 9.2);
        boolean vein = Math.abs(Math.sin(a * 6 + r * 0.05)) < 0.13;
        return switch (hide) {
            case SKIN -> vein || noise(x * 0.5f, y * 0.5f, 2) > 0.8f ? VEIN : in < 0.05f || noise(x * 0.35f + 5, y * 0.35f, s) > 0.58f ? FAINT : MEMBRANE;
            case GAS -> Math.abs(Math.sin(a * 6 + r * 0.05)) < 0.16 ? GASVEIN : GAS;
            case MOTH -> moth(x, y, r, in);
            case WEB -> {
                double k = Math.abs((a * 6.4 / Math.PI + 40) % 1 - 0.5) * 2;
                double d = r + Math.abs(Math.sin(a * 6.4)) * 1.1;
                boolean thread = k > 0.84 || r < 1.3 || d % 2.7 < 0.75;
                float h = hash(Math.round(x * 1.5f), Math.round(y * 1.5f), 4 + s);
                yield thread ? h < 0.05f ? DROP : SILK : h < 0.1f ? FINE : Sculpt.NONE;
            }
        };
    }

    /** Brown scales with two eyes on them, and a fringe. */
    private static int moth(float x, float y, double r, float in) {
        double d = Math.hypot(x - 15.2, y - 31);
        double e = Math.hypot(x - 12.4, (y - 19) * 1.1);
        if (in < 0.07f) {
            return hash(Math.round(x * 2), Math.round(y * 2), 3) > 0.5f ? FRINGE : MOTHLIGHT;
        }
        return d < 1.1 ? CREAM : d < 2.5 ? INK : d < 3.5 ? EYE : d < 4.4 ? MOTHDARK : e < 1.1 ? INK : e < 2.1 ? EYE : e < 2.9 ? MOTHDARK
                : Math.abs(Math.sin((r * 0.75 + noise(x * 0.4f, y * 0.4f, 1) * 2))) < 0.28 ? MOTHDARK : noise(x * 0.5f, y * 0.2f, 3) > 0.5f ? MOTHMID : MOTHLIGHT;
    }

    private static final Affine[] AT = new Affine[SIDE * 2];

    static {
        for (int i = 0; i < AT.length; i++) {
            AT[i] = new Affine();
        }
    }

    static void show(Stage stage, Look look, Affine[] at, Extras.Doing doing, int lod, float x, float y, float z, float open) {
        Outfit o = look.outfit;
        Figure f = figure(o);
        float g = Math.max(0.05f, Extras.step(o.grown(Kind.GLIDER_MEMBRANE)) / (float) Outfit.STEPS);
        Affine body = at[Look.WAIST];
        float unit = Wield.scale(body);
        boolean any = false;
        for (int s = 1; s >= -1; s -= 2) {
            int first = s > 0 ? 0 : SIDE;
            float spread = ExtrasRig.there(at[s > 0 ? Look.ELBOW_L : Look.ELBOW_R]) ? spread(at, s) : -1;
            // Folded they are under whatever is worn; to fly they come out of it.
            boolean covered = o.body != null && !(o.body == Kind.CAPE && s > 0) && spread < 0.3f;
            if (spread < 0 || covered) {
                for (int i = 0; i < SIDE; i++) {
                    AT[first + i].set(body).hide();
                }
                continue;
            }
            any = true;
            side(at, doing, s, g, spread, unit, first);
        }
        if (any) {
            stage.add(f, f.colours(), lod, AT, open, x, y + 0.9f, z, 2.2f);
        }
    }

    /** How far an arm is held out to the side, 0 to 1. */
    static float spread(Affine[] at, int s) {
        float[] d = ExtrasRig.unit(ExtrasRig.minus(onForearm(at, s, s * 9.2f, 25.6f, 1.6f), onChest(at, s * 6.8f, 43, 0)));
        Affine b = at[Look.WAIST];
        return ExtrasRig.ramp((d[0] * b.ax + d[1] * b.ay + d[2] * b.az) * s / Wield.scale(b), 0.5f, 0.95f);
    }

    private static void side(Affine[] at, Extras.Doing doing, int s, float g, float spread, float unit, int first) {
        Affine body = at[Look.WAIST];
        float n = long_(g);
        float[][] p = new float[CORNERS][];
        p[S] = onChest(at, s * 6.8f, 38 + 5 * n, -0.6f);
        p[E] = onForearm(at, s, s * 8.8f, 34, -0.6f);
        p[W] = onForearm(at, s, s * 9.4f, 25.6f, 0.4f);
        // Low down it is fast to the coat, and to the legs once those trail behind.
        float[] calm = ExtrasRig.spot(at[Look.SKIRT], 0, 28, 0, s * (6.4f + 1.2f * n), 26 - 14 * n, -0.6f);
        float[] leg = ExtrasRig.spot(at[s > 0 ? Look.HIP_L : Look.HIP_R], s * 3.1f, 27, 0, s * 5.2f, 26 - 12 * n, 0);
        p[L] = ExtrasRig.there(at[s > 0 ? Look.HIP_L : Look.HIP_R]) ? mix(calm, leg, spread) : calm;
        p[H] = ExtrasRig.onHips(at, s * 5.8f, 28, -0.4f);
        float lag = doing.sways();
        for (int i = 0; i < BONES; i++) {
            float[] a = FOLDED[i];
            float[] b = SPREAD[i];
            float beats = (float) Math.sin(doing.seconds * (1.3f + 5.5f * spread) + i * 1.1f + s) * (0.35f + 0.65f * spread) * n;
            float ox = s * (a[0] + (b[0] - a[0]) * spread) * n;
            float oy = (a[1] + (b[1] - a[1]) * spread) * n + 0.3f * beats;
            float oz = (a[2] + (b[2] - a[2]) * spread) * n + beats - s * lag * 3 * (1 - spread);
            float[] from = i == 0 ? mix(p[E], p[W], spread) : p[W];
            p[T + i] = go(from, body, ox, oy, oz);
            ExtrasRig.bone(AT[first + PATCHES.length + i], from, p[T + i], bone(i, g), unit, ExtrasRig.way(body, 0, 0, -1));
        }
        for (int i = 0; i < PATCHES.length; i++) {
            int[] c = PATCHES[i];
            float[] cut = cut(c, g);
            ExtrasRig.skin(AT[first + i], p[c[0]], p[c[1]], p[c[2]], cut[0], cut[1], cut[2], unit);
        }
    }
}
