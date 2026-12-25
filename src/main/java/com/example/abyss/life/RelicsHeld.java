package com.example.abyss.life;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;

/** What moves on an artifact in somebody's hand, or burns there: a blade of light, blows a shield has kept, a compass's needle, a flame on a wick. */
public final class RelicsHeld {

    private static final ThreadLocal<Affine[]> ONE = ThreadLocal.withInitial(() -> new Affine[]{new Affine()});
    /** How long First Light's blade is, in blocks from its beam's beginning. */
    static final float LIGHT = 2.15f;
    /** Added to what a compass keeps by whoever shows it, when it has somewhere to point to: the way there, in degrees round the world. */
    public static final int POINTS = 1000;

    private RelicsHeld() {
    }

    /** Shows what belongs on a thing that was put there with {@code a}. */
    static void show(Stage stage, Item i, Affine a, Things.Thing t, float open, int salt) {
        float[] p = t.figure().pivot(0);
        switch (i.kind()) {
            case FIRST_LIGHT -> {
                if (i.marks() != 0) {
                    float shakes = 1 + 0.012f * (float) Math.sin(Flames.time * 47);
                    Affine l = on(a, p, 0, 0, 5.4f).stretch(LIGHT * shakes);
                    add(stage, Relics.part(Relics.Part.LIGHT), l, open, LIGHT + 0.3f);
                }
            }
            case GLUTTON -> {
                Jaws j = Jaws.shown;
                if (j != null && i.blood().equals(Relics.JAWS)) {
                    maw(stage, Math.clamp(i.marks(), 0, 8), j, a, p, open);
                }
            }
            case GRUDGE -> {
                for (int k = 0; k < Math.min(i.marks() - 1, RelicsArms.DENTS.length); k++) {
                    float[] d = RelicsArms.DENTS[k];
                    add(stage, Relics.part(Relics.Part.DENT), on(a, p, d[0], d[1], RelicsArms.dish((float) Math.hypot(d[0], d[1]))), open, 0.4f);
                }
            }
            case HOMESICK_COMPASS -> {
                Affine n = on(a, p, 0, RelicsGear.PIN, 0);
                double way = i.marks() >= POINTS ? Math.toRadians(i.marks() - POINTS) + 0.03 * Math.sin(Flames.time * 6) : Flames.time * 0.7 + Math.sin(Flames.time * 1.7);
                float scale = (float) Math.sqrt(a.ax * a.ax + a.ay * a.ay + a.az * a.az);
                n.stand(n.x, n.y, n.z, (float) way, scale);
                add(stage, Relics.part(Relics.Part.NEEDLE), n, open, 0.4f);
            }
            case SLOW_CANDLE -> {
                if (i.blood().equals("lit")) {
                    int step = Math.clamp(i.marks() * 6 / com.example.abyss.item.Numbers.CANDLE_LASTS, 0, 5);
                    flame(stage, a, p, 0.34f, 13 - 1.68f * step, 0.34f, 0.42f, salt);
                }
            }
            case WET_MATCH -> {
                if (i.blood().equals("lit")) {
                    flame(stage, a, p, 0, 10.6f, 0, 0.36f, salt);
                }
            }
            default -> {
            }
        }
    }

    /** The Glutton's jaws on its haft, each turned about its hinge, its tongue between them, and what it has in its mouth or in its throat. */
    private static void maw(Stage stage, int meals, Jaws j, Affine a, float[] p, float open) {
        float k = RelicsArms.grown(meals);
        float wide = -0.36f + 0.86f * j.open;
        for (int s = -1; s <= 1; s += 2) {
            Affine l = head(a, p, k, j).pitch(-s * wide * (s > 0 ? 1.1f : 0.9f));
            add(stage, Relics.jaws(meals, s > 0 ? RelicsArms.Maw.UPPER : RelicsArms.Maw.LOWER), l, open, 1.2f);
        }
        if (j.tongue > 0.02f || j.open > 0.3f) {
            float out = Math.max(j.tongue, 0.25f);
            Affine l = head(a, p, k, j).turn(0.35f * j.wags).pitch(0.16f * j.wags + 0.3f * (1 - j.open)).scale(0.45f + 0.62f * out);
            add(stage, Relics.jaws(meals, RelicsArms.Maw.TONGUE), l, open, 1);
        }
        if (j.chunk > 0) {
            Affine l = head(a, p, k, j).move(0, 0, 12.5f * k);
            add(stage, Relics.part(Relics.Part.CHUNK), l.scale(1.75f * j.chunk), open, 0.6f);
        }
        if (j.gulp > 0.2f) {
            float down = (j.gulp - 0.2f) / 0.8f;
            Affine l = on(a, p, 0, (30 - 25 * down) * k, 0);
            add(stage, Relics.part(Relics.Part.LUMP), l.scale((0.13f + 0.05f * k) * (float) Math.sin(Math.PI * Math.min(1, down * 1.05f + 0.12f)) * (0.6f + 0.6f * k)), open, 0.5f);
        }
    }

    /** Where its jaws hang on it, turned as it holds its head. */
    private static Affine head(Affine a, float[] p, float k, Jaws j) {
        return on(a, p, 0, RelicsArms.HINGE_Y * k, 0).turn(j.turn).move(0, 0, RelicsArms.HINGE_Z * k).roll(j.roll);
    }

    /** What burns on a thing that lies or stands somewhere, there. */
    public static void lies(Stage stage, Item i, Affine a, float open, int salt) {
        show(stage, i, a, Things.of(i), open, salt);
    }

    private static void flame(Stage stage, Affine a, float[] p, float x, float y, float z, float size, int salt) {
        Affine f = on(a, p, x, y, z);
        Flames.fire(stage, f.x, f.y, f.z, size, salt);
    }

    private static Affine on(Affine a, float[] p, float x, float y, float z) {
        return ONE.get()[0].set(a).move(x - p[0], y - p[1], z - p[2]);
    }

    private static void add(Stage stage, Things.Thing t, Affine a, float open, float reach) {
        stage.add(t.figure(), t.figure().colours(), 0, ONE.get(), open, a.x, a.y, a.z, reach);
    }

    /** Where what flies from a thing comes out of it or hangs from it, in the thing's own units; null for the hand itself. */
    static float[] tip(Kind k) {
        return switch (k) {
            case SMALL_MOON -> new float[]{0, 0, 8.4f};
            case BACKBONE -> new float[]{0, 0, 5};
            case LAST_WORD, FAR_FIST -> new float[]{0, 0, 12};
            default -> null;
        };
    }
}
