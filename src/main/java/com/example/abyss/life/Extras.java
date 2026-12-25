package com.example.abyss.life;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;

/**
 * What has grown into somebody and moves by itself: spare hands, blades that fold out of the forearms, a tail with a sting, antennae, a tail that won't keep
 * still. Each is a figure of its own that is put on the body wherever that is; the rest is part of the body ({@link Growths}).
 */
public final class Extras {

    /** What they do just now. Whoever moves somebody fills it in; what isn't filled in rests. */
    public static final class Doing {
        /** The time, in seconds, for what sways and flickers. */
        public float seconds;
        /** What each spare hand holds: the left one, the right one; null for nothing. */
        public final Item[] holds = new Item[2];
        /** How far the spare hands are up at a ledge above, 0 to 1. */
        public float clings;
        /** What the passenger's small hand holds, or null. */
        public Item little;
        /** How far the blade of each forearm is folded out, left and right, 0 to 1, and which way it points then: along the world's axes, of length one. */
        public final float[] blades = new float[2];
        public final float[][] points = {{1, 0, 0}, {1, 0, 0}};
        /** How far through a strike the tail is, 0 to 1, or -1; and where its point goes, from the feet along the world's axes, in blocks. */
        public float sting = -1;
        public final float[] stung = new float[3];
        /** Which way the feelers bend: along the world's axes, longer the nearer it is, 0 to 1. */
        public final float[] feels = new float[3];
        /** How charged a storm vein is, 0 to 1. */
        public float charge;
        /** How far the shins are pressed together for a leap, 0 to 1. */
        public float coils;

        private float was = Float.NaN;
        private float sway;
        private float sways;

        /** How far their arms are into a swing, from -1 to 1 with the left one ahead: a moment late, as what hangs loose has it. */
        float sways() {
            return sway;
        }

        /** Has what hangs loose follow the arms, once a frame. In a picture by itself, with no time gone by, it hangs still where they are. */
        private void follow(Affine[] at) {
            float to = swing(at);
            float dt = seconds - was;
            if (!(dt >= 0 && dt < 0.5f) || seconds == 0) {
                sway = to;
                sways = 0;
            } else {
                for (float left = dt; left > 0; left -= 0.02f) {
                    float d = Math.min(0.02f, left);
                    sways += ((to - sway) * 70 - sways * 9.5f) * d;
                    sway += sways * d;
                }
            }
            was = seconds;
        }

        private static float swing(Affine[] at) {
            if (!ExtrasRig.there(at[Look.ELBOW_L]) || !ExtrasRig.there(at[Look.ELBOW_R])) {
                return 0;
            }
            float[] d = ExtrasRig.minus(ExtrasRig.onForearm(at, 1, 9.2f, 25.6f, 1.6f), ExtrasRig.onForearm(at, -1, -9.2f, 25.6f, 1.6f));
            return Math.clamp(ExtrasRig.as(at[Look.WAIST], d[0], d[1], d[2])[2] / 14, -1f, 1f);
        }
    }

    private Extras() {
    }

    /**
     * Puts them on somebody seen from outside.
     *
     * @param at    how the joints of their body are, as {@link Look} numbers them
     * @param x     where their feet are from the camera
     * @param doing never null
     */
    static void show(Stage stage, Look look, Affine[] at, Doing doing, int lod, float x, float y, float z, float open) {
        Outfit o = look.outfit;
        doing.follow(at);
        if (o.grown(Kind.GLIDER_MEMBRANE) > 0) {
            ExtrasWings.show(stage, look, at, doing, lod, x, y, z, open);
        }
        if (o.grown(Kind.STING) > 0) {
            ExtrasTail.show(stage, o, at, doing, lod, x, y, z, open);
        }
        if (o.grown(Kind.SPARE_HANDS) > 0) {
            ExtrasHands.show(stage, o, at, doing, lod, x, y, z, open);
        }
        if (o.grown(Kind.MANTIS_ARMS) > 0) {
            ExtrasBlades.show(stage, o, at[Look.ELBOW_L], at[Look.ELBOW_R], doing, lod, x, y + 0.9f, z, open);
        }
        if (o.grown(Kind.FEELERS) > 0) {
            ExtrasFeelers.show(stage, o, at[Look.NECK], doing, lod, x, y + 1.8f, z, open);
        }
        if (o.grown(Kind.STORM_VEIN) > 0 && doing.charge > 0) {
            ExtrasSparks.show(stage, o, at, doing, lod, x, y + 0.9f, z, open);
        }
    }

    /**
     * The same as they see them themselves, beside and over their own arms.
     *
     * @param arms their forearms, the left and the right: how each is, about its elbow, from the eyes; one below y -4 isn't to be seen
     * @param yaw  which way they look, radians, and how far up
     */
    static void eyes(Stage stage, Outfit o, Affine[] arms, float yaw, float pitch, Doing doing, float open) {
        if (o == null || o.grown.isEmpty()) {
            return;
        }
        for (int k = 0; k < 2; k++) {
            FORE[k].set(arms[k]);
            if (arms[k].y < -4) {
                FORE[k].hide();
            }
        }
        if (o.grown(Kind.MANTIS_ARMS) > 0) {
            ExtrasBlades.show(stage, o, FORE[0], FORE[1], doing, 0, 0, 0, 0, open);
        }
        if (o.grown(Kind.SPARE_HANDS) > 0) {
            ExtrasHands.eyes(stage, o, yaw, pitch, doing, open);
        }
        if (o.grown(Kind.FEELERS) > 0) {
            ExtrasFeelers.eyes(stage, o, yaw, pitch, doing, open);
        }
        if (o.grown(Kind.STORM_VEIN) > 0 && doing.charge > 0) {
            ExtrasSparks.eyes(stage, o, FORE[0], FORE[1], doing, open);
        }
    }

    private static final Affine[] FORE = {new Affine(), new Affine()};

    /** How grown something is, in steps: there is a figure for each. */
    static int step(float g) {
        return Math.clamp(Math.round(g * Outfit.STEPS), 1, Outfit.STEPS);
    }

    /** Makes what somebody will need, off the main thread, where their body is being made. */
    static void ready(Outfit o) {
        if (o.grown(Kind.GLIDER_MEMBRANE) > 0) {
            ExtrasWings.figure(o);
        }
        if (o.grown(Kind.STING) > 0) {
            ExtrasTail.figure(o);
        }
        if (o.grown(Kind.SPARE_HANDS) > 0) {
            ExtrasHands.figure(o);
        }
        if (o.grown(Kind.MANTIS_ARMS) > 0) {
            ExtrasBlades.figure(o);
        }
        if (o.grown(Kind.FEELERS) > 0) {
            ExtrasFeelers.figure(o);
        }
        if (o.grown(Kind.STORM_VEIN) > 0) {
            ExtrasSparks.ready(o);
        }
    }

    static Affine[] places(int n) {
        Affine[] at = new Affine[n];
        for (int i = 0; i < n; i++) {
            at[i] = new Affine();
        }
        return at;
    }
}
