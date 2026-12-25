package com.example.abyss.life;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Sculpt.Paint;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.example.abyss.life.ExtrasRig.mix;
import static com.example.abyss.life.ExtrasRig.onChest;
import static com.example.abyss.life.ExtrasRig.plus;
import static com.example.abyss.life.ExtrasRig.way;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.rod;

/**
 * Spare hands: a second, thinner pair of arms out of the sides of the chest, in sleeves of the coat's cloth. Where a Spinneret has grown in as well they are a
 * spider's: dark and hairy, with web in the crooks, and thread between them while they have nothing to hold.
 */
final class ExtrasHands {

    private static final int FLESH = 0xd6b8a0, TIP = 0xc19c86, DARK = 0x3a3429, INK = 0x1d1b22, BAND = 0x6b4c33, SILK = 0xe9efe9, FINE = 0xb9c6c6;
    /** How long the two bones of an arm are that has grown in, in units; and how far past the wrist the middle of the hand is. */
    private static final float UPPER = 8.6f, FORE = 8.4f, PALM = 2.3f;
    /** The threads between the hands were made this long. */
    private static final float APART = 12;
    private static final int PIECES = 3;

    private record Key(int step, boolean spins, int cloth) {
    }

    private static final Map<Key, Figure> MADE = new ConcurrentHashMap<>();
    private static final Affine[] AT = Extras.places(PIECES * 2);
    private static final Affine[] ONE = Extras.places(1);

    private ExtrasHands() {
    }

    static boolean spins(Outfit o) {
        return Delver.joined(o.grown(Kind.SPARE_HANDS), o.grown(Kind.SPINNERET)) > 0;
    }

    static Figure figure(Outfit o) {
        int cloth = o.body == Kind.GREATCOAT || o.body == Kind.ROBE ? Clothes.sleeve(o.body) : Delver.fade(o.coat, o.wear * 0.55f);
        return MADE.computeIfAbsent(new Key(Extras.step(o.grown(Kind.SPARE_HANDS)), spins(o), cloth), ExtrasHands::make);
    }

    private static float grown(Outfit o) {
        return Extras.step(o.grown(Kind.SPARE_HANDS)) / (float) Outfit.STEPS;
    }

    /** How long the arms are by then: from the first they are whole ones, only small. */
    private static float long_(float g) {
        return 0.24f + 0.76f * (float) Math.pow(g, 0.9);
    }

    private static Figure make(Key key) {
        if (key.spins) {
            cradle();
        }
        float g = key.step / (float) Outfit.STEPS;
        Sculpt q = new Sculpt();
        for (int s = 1; s >= -1; s -= 2) {
            arm(q, s, g, key);
        }
        return q.finish(Look.CUBE);
    }

    private static void arm(Sculpt q, int s, float g, Key key) {
        float k = long_(g);
        float thick = (key.spins ? 0.84f : 1) * (0.52f + 0.48f * g);
        float u = UPPER * k;
        float f = FORE * k;
        Paint dark = (x, y, z) -> Math.floorMod((int) Math.floor((x + y * 1.3f + z) * 0.42f + 60), 3) == 0 ? BAND : DARK;
        Paint cloth = key.spins ? dark : (x, y, z) -> key.cloth;
        Paint skin = key.spins ? (x, y, z) -> y > f + 4.4f * k ? INK : dark.at(x, y, z) : (x, y, z) -> y > f + 4 * k ? TIP : FLESH;
        q.joint(0, 0, 0);
        q.put(rod(0, -1.2f * k, 0, 0, u, 0, 1.95f * thick, 1.5f * thick), cloth);
        q.joint(0, 0, 0);
        q.put(rod(0, 0, 0, 0, f, 0, 1.5f * thick, 1.05f * thick), key.spins ? dark : skin);
        if (!key.spins) {
            float cuff = f * (0.45f + 0.35f * g);
            q.put(rod(0, 0, 0, 0, cuff, 0, 1.55f * thick, 1.5f * thick), cloth);
            q.put(rod(0, cuff - 0.5f, 0, 0, cuff + 0.1f, 0, 1.7f * thick), (x, y, z) -> dim(key.cloth));
        }
        hand(q, s, f, k, skin);
        if (key.spins) {
            hairs(q, f, thick, k);
        }
        web(q, u, f, key.spins);
    }

    private static int dim(int c) {
        return (c >> 1 & 0x7f7f7f) + (c >> 2 & 0x3f3f3f);
    }

    /** The palm looks along +z, and the thumb is on the inner side. */
    private static void hand(Sculpt q, int s, float f, float k, Paint skin) {
        float r = Math.max(0.46f, 0.55f * k);
        q.put(egg(0, f + 1.5f * k, 0, 1.55f * k, 1.9f * k, 0.95f * k), skin);
        for (int i = -1; i <= 1; i++) {
            float x = i * 1.15f * k;
            q.put(rod(x, f + 2.8f * k, 0, x * 1.2f, f + 4.4f * k, 0.5f * k, r), skin);
            q.put(rod(x * 1.2f, f + 4.4f * k, 0.5f * k, x * 1.1f, f + 5.3f * k - Math.abs(i) * 0.4f, 1.9f * k, r, 0.45f), skin);
        }
        q.put(rod(s * 1.2f * k, f + 1.2f * k, 0.4f * k, s * 2.2f * k, f + 2.6f * k, 1.5f * k, r, 0.45f), skin);
    }

    private static void hairs(Sculpt q, float f, float thick, float k) {
        for (int i = 0; i < 6; i++) {
            float y = f * (0.08f + i * 0.14f);
            double a = i * 2.4;
            float r = 1.2f * thick;
            float far = r + 1.9f * k;
            q.fill(rod(r * (float) Math.cos(a), y, r * (float) Math.sin(a), far * (float) Math.cos(a), y + 1.2f * k, far * (float) Math.sin(a), 0.46f, 0.42f), INK);
        }
    }

    /** Between the two bones, in the crook: made as if they stood at a right angle, along x and y. */
    private static void web(Sculpt q, float u, float f, boolean spins) {
        q.joint(0, 0, Look.CUBE / 2);
        float n = 0.72f * Math.min(u, f);
        if (!spins || n < 2.5f) {
            return;
        }
        q.put(ExtrasRig.sheet(0, 0, n, n, (x, y, z) -> {
            double a = Math.atan2(y, x) / (Math.PI / 2) * 2;
            float d = x + y;
            double ray = Math.abs(a - Math.round(a)) * Math.hypot(x, y) * 0.78;
            return d < n && d > 0.8f && (ray < 0.34f || d % 2.6f < 0.6f && d > 2);
        }), FINE);
    }

    private static Figure cradle;

    /** Threads wound between the two hands, crossed in the middle, with a few across. */
    private static synchronized Figure cradle() {
        if (cradle == null) {
            Sculpt q = new Sculpt();
            q.joint(0, 0, 0);
            for (int i = 0; i < 4; i++) {
                float o = (i - 1.5f) * 1.6f;
                float[] p = null;
                for (int j = 0; j <= 8; j++) {
                    float u = j / 8f;
                    float[] e = {o * (1 - 2 * u), u * APART, (float) Math.sin(u * Math.PI) * 1.6f};
                    if (p != null) {
                        q.put(rod(p[0], p[1], p[2], e[0], e[1], e[2], 0.42f), i % 2 == 0 ? SILK : FINE);
                    }
                    p = e;
                }
            }
            for (int j = 0; j < 4; j++) {
                float u = 0.14f + j * 0.24f;
                float h = 2.4f * Math.abs(1 - 2 * u) + 0.2f;
                q.put(rod(-h, u * APART, 1.5f, h, u * APART, 1.5f, 0.42f), SILK);
            }
            cradle = q.finish(Look.CUBE);
        }
        return cradle;
    }

    static void show(Stage stage, Outfit o, Affine[] at, Extras.Doing doing, int lod, float x, float y, float z, float open) {
        Affine body = at[Look.WAIST];
        float unit = Wield.scale(body);
        float k = long_(grown(o));
        boolean winds = spins(o) && doing.holds[0] == null && doing.holds[1] == null && doing.clings < 0.1f;
        float[][] palms = new float[2][];
        float lap = Math.max(lap(body, at[Look.HIP_L]), lap(body, at[Look.HIP_R])) * (1 - doing.clings);
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            float[] from = {s * 6, 37.4f, 2};
            float[] to = goes(s, doing, doing.holds[i] != null, winds);
            // Over the lap, not into it.
            to[0] += s * 3.4f * lap;
            to[1] += 5.5f * lap;
            // A small arm goes the same way, not as far.
            float reach = Math.min(1, k + 0.25f * doing.clings);
            to = plus(from, ExtrasRig.minus(to, from), reach);
            palms[i] = arm(i * PIECES, s, onChest(at, from[0], from[1], from[2]), onChest(at, to[0], to[1], to[2]), k, 1 + 0.55f * doing.clings, unit,
                    way(body, s, -0.75f, -0.1f), palm(body, s, doing.clings));
        }
        Figure f = figure(o);
        stage.add(f, f.colours(), lod, AT, open, x, y + 1.2f, z, 1.6f);
        if (winds && lod < 2) {
            cradle(stage, palms, unit, way(body, 0, 0, 1), lod, open, x, y + 1, z);
        }
        float yaw = (float) Math.atan2(body.cz, body.cx);
        for (int i = 0; i < 2; i++) {
            if (doing.holds[i] != null) {
                holds(stage, doing.holds[i], palms[i], yaw, unit, i, lod, open, x, y + 1, z);
            }
        }
    }

    /** How far a thigh is raised before the belly. */
    private static float lap(Affine body, Affine thigh) {
        float n = Wield.scale(body) * Wield.scale(thigh);
        return n < 1e-9f ? 0 : ExtrasRig.ramp(-(thigh.bx * body.cx + thigh.by * body.cy + thigh.bz * body.cz) / n, 0.55f, 0.95f);
    }

    private static float[] palm(Affine body, int s, float clings) {
        return way(body, -s * (1 - clings), -0.2f * (1 - clings), -0.4f + 1.4f * clings);
    }

    /** Where a wrist is, as the chest has it: half bent before them; out to the side with something to hold; at the thread; up at an edge. */
    private static float[] goes(int s, Extras.Doing doing, boolean holds, boolean winds) {
        float t = doing.seconds;
        float breath = 0.25f * (float) Math.sin(t * 1.4f + s * 0.6f);
        float lag = doing.sways();
        float round = t * 2.1f;
        float[] p = holds ? new float[]{s * 12.4f, 33.4f + breath, 9.6f + s * lag * 1.2f}
                : winds ? new float[]{s * (9 + 0.5f * (float) Math.sin(round)), 31.6f + 0.8f * (float) Math.sin(round + s * 1.6f), 10.6f + 0.8f * (float) Math.cos(round + s * 1.6f)}
                : new float[]{s * 5.9f, 27.8f + breath + 0.8f * Math.abs(lag), 10.4f + s * lag * 3.4f};
        Item i = doing.holds[s > 0 ? 0 : 1];
        if (holds && Puppet.raised(i)) {
            p = i.kind() == com.example.abyss.item.Kind.UMBRELLA ? new float[]{s * 8.6f, 47 + breath, 8.4f} : new float[]{s * 9.4f, 45 + breath, 14};
        }
        if (doing.clings <= 0) {
            return p;
        }
        p = mix(p, new float[]{s * 8.4f, 62, 6.4f}, ExtrasRig.ease(doing.clings));
        float past = (float) Math.sin(Math.PI * doing.clings);
        return new float[]{p[0] + s * 5 * past, p[1], p[2] + 5 * past}; // past their face, not before it
    }

    /** Lays one arm out. Returns where the middle of its palm is. */
    private static float[] arm(int first, int s, float[] from, float[] to, float k, float stretched, float unit, float[] aside, float[] palm) {
        float u = UPPER * k;
        float f = FORE * k;
        float[][] e = ExtrasRig.elbow(from, to, u * unit * stretched, f * unit * stretched, ExtrasRig.unit(aside));
        ExtrasRig.bone(AT[first], from, e[0], u, unit, palm);
        ExtrasRig.bone(AT[first + 1], e[0], e[1], f, unit, palm);
        float n = 0.72f * Math.min(u, f);
        ExtrasRig.skin(AT[first + 2], e[0], mix(e[0], from, 0.72f), mix(e[0], e[1], 0.72f), n, 0, n, unit);
        float[] d = ExtrasRig.unit(ExtrasRig.minus(e[1], e[0]));
        return plus(plus(e[1], d, PALM * k * unit), ExtrasRig.unit(palm), 0.9f * k * unit);
    }

    private static void cradle(Stage stage, float[][] palms, float unit, float[] ahead, int lod, float open, float x, float y, float z) {
        Figure f = cradle();
        ExtrasRig.bone(ONE[0], palms[0], palms[1], APART, unit, ahead);
        stage.add(f, f.colours(), lod, ONE, open, x, y, z, 1);
    }

    /** What a hand holds is upright in it, or points ahead and a little up. */
    private static void holds(Stage stage, Item i, float[] p, float yaw, float unit, int hand, int lod, float open, float x, float y, float z) {
        Things.Thing t = Things.of(i);
        Affine a = ONE[0].stand(p[0], p[1], p[2], yaw, unit);
        switch (t.grip()) {
            case HAFT -> {
                a.pitch(t.upright() || !Wield.along(t) ? -0.75f : -0.35f);
                Wield.turn(a, t, i.kind(), null, null);
            }
            case PALM -> a.move(0, 1.2f, 0.4f);
            case ARMS -> a.scale(Math.min(1, 0.3f / Math.max(0.05f, t.reach())));
            default -> {
            }
        }
        stage.add(t.figure(), t.figure().colours(), lod, ONE, open, x, y, z, 1.5f + t.reach());
        if (lod == 0) {
            Flames.of(stage, i.kind(), a, t, 41 + hand);
        }
    }

    /** From their own eyes: they come up at the lower corners with what they hold, or at the upper ones to an edge. */
    static void eyes(Stage stage, Outfit o, float yaw, float pitch, Extras.Doing doing, float open) {
        boolean any = doing.clings > 0.02f || doing.holds[0] != null || doing.holds[1] != null;
        if (!any) {
            return;
        }
        float k = long_(grown(o));
        Affine eye = EYE.stand(0, 0, 0, yaw, 1).pitch(-pitch);
        float[][] palms = new float[2][];
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            float up = ExtrasRig.ease(doing.clings);
            boolean holds = doing.holds[i] != null;
            float bob = 0.006f * (float) Math.sin(doing.seconds * 1.4f + s);
            // What hangs from a hand is higher up, or they wouldn't see it.
            boolean hangs = holds && Things.of(doing.holds[i]).grip() == Things.Grip.HANG;
            float[] rest = holds ? new float[]{s * (hangs ? 0.55f : 0.6f), (hangs ? -0.1f : -0.5f) + bob, 0.64f} : new float[]{s * 0.5f, -0.8f, 0.4f};
            if (holds && Puppet.raised(doing.holds[i])) {
                rest = doing.holds[i].kind() == com.example.abyss.item.Kind.UMBRELLA ? new float[]{s * 0.44f, -0.3f + bob, 0.52f} : new float[]{s * 0.44f, -0.06f + bob, 0.64f};
            }
            float[] to = mix(rest, new float[]{s * 0.34f, 0.27f, 0.56f}, up);
            float[] from = mix(new float[]{s * 0.42f, -0.72f, 0.12f}, new float[]{s * 0.34f, -0.4f, 0.1f}, up);
            float[] on = ExtrasRig.minus(from, to);
            from = plus(to, on, Math.min(1, 0.92f * (UPPER + FORE) * k * Look.UNIT * (1 + 0.4f * up) / ExtrasRig.far(on))); // small arms are all held out
            float[] a = way(eye, from[0], from[1], from[2]);
            float[] b = way(eye, to[0], to[1], to[2]);
            palms[i] = arm(i * PIECES, s, a, b, k, 1 + 0.4f * up, Look.UNIT, way(eye, s, -0.6f, 0), way(eye, -s * (1 - up), 0, 0.3f + up));
            if (!holds && up < 0.02f) {
                for (int j = 0; j < PIECES; j++) {
                    AT[i * PIECES + j].hide();
                }
            }
        }
        Figure f = figure(o);
        stage.add(f, f.colours(), 0, AT, open, 0, 0, 0, 1.6f);
        for (int i = 0; i < 2; i++) {
            if (doing.holds[i] != null) {
                holds(stage, doing.holds[i], palms[i], yaw, Look.UNIT, i, 0, open, 0, 0, 0);
            }
        }
    }

    private static final Affine EYE = new Affine();
}
