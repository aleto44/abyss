package com.example.abyss.life;

import com.example.abyss.item.Kind;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.hash;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/** What is to be seen of a storm vein's charge: the veins light up and more of them come to the surface, and tiny sparks jump along the arms. */
final class ExtrasSparks {

    private static final int BRIGHT = glow(0x86c8ff, 0.6f), BLUE = glow(0x4a8fe0, 0.5f), DIM = glow(0x5c9cd6, 0.4f), WHITE = glow(0xf2faff, 1);
    private static final int LEVELS = 4, SPARKS = 12;
    private static final int[] JOINTS = {Look.SHOULDER_L, Look.ELBOW_L, Look.SHOULDER_R, Look.ELBOW_R};
    /** What is not in {@link #JOINTS} stays empty: the veins are made on the same joints as the body. */
    private static final int BODY = Look.JOINTS;

    private static final Map<Integer, Figure> MADE = new ConcurrentHashMap<>();
    private static final Affine[] AT = Extras.places(BODY);
    private static final Affine[] JUMPS = Extras.places(SPARKS);

    private ExtrasSparks() {
    }

    static void ready(Outfit o) {
        for (int i = 1; i <= LEVELS; i++) {
            veins(Extras.step(o.grown(Kind.STORM_VEIN)), i);
        }
    }

    private static Figure veins(int step, int level) {
        return MADE.computeIfAbsent(step * 8 + level, k -> {
            Sculpt q = new Sculpt();
            for (int j = 0; j < BODY; j++) {
                int s = j == Look.SHOULDER_L || j == Look.ELBOW_L ? 1 : -1;
                boolean upper = j == Look.SHOULDER_L || j == Look.SHOULDER_R;
                q.joint(s * (upper ? 6.8f : 8.6f), upper ? 43 : 34, upper ? 0 : 0.4f);
            }
            float charge = level / (float) LEVELS;
            Growths.veins(q, step / (float) Outfit.STEPS, false, charge, 0.1f,
                    (x, y, z) -> noise(x * 0.8f, y * 0.8f, z * 0.8f) > 1 - 0.62f * charge ? BRIGHT : level == 1 ? DIM : BLUE);
            return q.finish(Look.CUBE);
        });
    }

    private static final Figure JAGS = jags();

    /** Each a few cubes, bent once, no two alike. */
    private static Figure jags() {
        Sculpt q = new Sculpt();
        for (int i = 0; i < SPARKS; i++) {
            q.joint(0, 0, 0);
            float a = 1 + hash(i, 1, 9) * 1.6f;
            float b = 1 + hash(i, 2, 9) * 1.8f;
            float x = (hash(i, 3, 9) - 0.5f) * 2.6f;
            q.put(rod(-x, -a, 0, x * 0.6f, 0, 0.6f, 0.44f), i % 3 == 0 ? WHITE : BRIGHT);
            q.put(rod(x * 0.6f, 0, 0.6f, -x * 0.4f, b, -0.5f, 0.44f), BRIGHT);
        }
        return q.finish(Look.CUBE);
    }

    static void show(Stage stage, Outfit o, Affine[] at, Extras.Doing doing, int lod, float x, float y, float z, float open) {
        for (int j = 0; j < BODY; j++) {
            AT[j].set(at[j]);
        }
        lights(stage, o, doing, lod, x, y, z, open);
        jump(stage, o, doing, lod, x, y, z, open, false);
    }

    static void eyes(Stage stage, Outfit o, Affine left, Affine right, Extras.Doing doing, float open) {
        for (int j = 0; j < BODY; j++) {
            AT[j].set(left).hide();
        }
        AT[Look.ELBOW_L].set(left);
        AT[Look.ELBOW_R].set(right);
        lights(stage, o, doing, 0, 0, 0, 0, open);
        jump(stage, o, doing, 0, 0, 0, 0, open, true);
    }

    private static void lights(Stage stage, Outfit o, Extras.Doing doing, int lod, float x, float y, float z, float open) {
        // It flickers between two steps of brightness, never all at once from dark to bright.
        float flick = 0.12f * (noise(doing.seconds * 7, 3, 1) - 0.5f) * Math.min(1, doing.charge * 3);
        int level = Math.clamp(Math.round((doing.charge + flick) * LEVELS), 0, LEVELS);
        if (level > 0) {
            Figure f = veins(Extras.step(o.grown(Kind.STORM_VEIN)), level);
            stage.add(f, f.colours(), lod, AT, open, x, y, z, 1.6f);
        }
    }

    private static void jump(Stage stage, Outfit o, Extras.Doing doing, int lod, float x, float y, float z, float open, boolean near) {
        int n = Math.round(SPARKS * doing.charge * (0.3f + 0.7f * o.grown(Kind.STORM_VEIN)));
        if (lod > 1 || n == 0) {
            return;
        }
        for (int i = 0; i < SPARKS; i++) {
            int beat = (int) Math.floor(doing.seconds * 7 + i * 0.37f);
            float along = hash(beat, i, 2);
            int s = i % 2 == 0 ? 1 : -1;
            boolean upper = along < 0.36f && !near;
            Affine on = AT[JOINTS[(s > 0 ? 0 : 2) + (upper ? 0 : 1)]];
            Affine a = JUMPS[i].set(on);
            if (i >= n || hash(beat, i, 1) < 0.45f || !ExtrasRig.there(on)) {
                a.hide();
                continue;
            }
            float t = upper ? along / 0.72f : 0.5f + 0.5f * (near ? along : (along - 0.36f) / 0.64f);
            float[] p = Growths.arm(s, t);
            double round = hash(beat, i, 3) * Math.PI * 2;
            float out = 2.7f + hash(beat, i, 4) * 1.5f;
            float px = upper ? 6.8f : 8.6f;
            a.move(p[0] - s * px + out * (float) Math.cos(round), p[1] - (upper ? 43 : 34), p[2] - (upper ? 0 : 0.4f) + out * (float) Math.sin(round));
            a.turn((float) round).roll(hash(beat, i, 5) * 3).scale(0.5f + 0.25f * hash(beat, i, 6));
        }
        stage.add(JAGS, JAGS.colours(), lod, JUMPS, open, x, y, z, 1.6f);
    }
}
