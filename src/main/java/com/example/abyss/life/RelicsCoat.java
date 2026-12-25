package com.example.abyss.life;

import com.example.abyss.life.Relics.Held;
import com.example.abyss.life.Sculpt.Form;
import com.example.abyss.life.Things.Grip;

import static com.example.abyss.life.Look.ELBOW_L;
import static com.example.abyss.life.Look.ELBOW_R;
import static com.example.abyss.life.Look.SHOULDER_L;
import static com.example.abyss.life.Look.SHOULDER_R;
import static com.example.abyss.life.Look.SKIRT;
import static com.example.abyss.life.Look.WAIST;
import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/** Somebody Else's Coat: fur, feathers, scales, wool and skins that never belonged together, with eyes that open here and there in it. */
final class RelicsCoat {

    static final int FUR = 0x6d4a35, FUR2 = 0x533728, FEATHER = 0x5d5148, FEATHER2 = 0x8b7a68, SNAKE = 0x6f7568, SNAKE2 = 0xa9ab93, FLESH = 0xc19c86,
            FLESH2 = 0xa97f70, WOOL = 0xe6dcc6, WOOL2 = 0xcfc3aa;
    /** Where its eyes are, seen from before; those on its sides are far enough round not to need more. */
    private static final float[][] EYES = {{-6.2f, 33}, {6.8f, 25}, {-8, 17}, {5.4f, 38.4f}, {9.2f, 13.5f}};

    private RelicsCoat() {
    }

    /** Which piece of it a place is in, of five kinds, in slanting strips with ragged edges. */
    private static int piece(float x, float y, float z) {
        return Math.floorMod((int) Math.floor((Math.atan2(x, z) + 3.15) * 1.6 + noise(x * 0.12f, y * 0.12f, z * 0.12f) * 3 + y * 0.07), 5);
    }

    private static int patch(float x, float y, float z) {
        return hair(piece(x, y, z), x, y, z);
    }

    private static int hair(int piece, float x, float y, float z) {
        return switch (piece) {
            case 0 -> noise(x * 0.9f, y * 0.2f, z * 0.9f) > 0.5f ? FUR : FUR2;
            // Feathers lie over one another like tiles.
            case 1 -> Math.floorMod((int) Math.floor(y * 0.6 + Math.abs(Math.atan2(x, z) * 5) % 1.4), 2) == 0 ? FEATHER : FEATHER2;
            case 2 -> noise(x * 0.4f, y * 0.4f, z * 0.4f) > 0.5f ? SNAKE : SNAKE2;
            case 3 -> noise(x * 0.5f, y * 0.5f, z * 0.5f) > 0.5f ? FLESH : FLESH2;
            default -> noise(x * 0.7f, y * 0.2f, z * 0.7f) > 0.5f ? WOOL : WOOL2;
        };
    }

    private static float wide(float y) {
        return (9.8f + (46.5f - y) / 41 * 4.4f) * in(y, 41, 6.2f);
    }

    private static float deep(float y) {
        return (6.1f + (46.5f - y) / 41 * 4.8f) * in(y, 42, 6);
    }

    private static float in(float y, float from, float over) {
        float t = (y - from) / over;
        return y <= from ? 1 : (float) Math.sqrt(Math.max(0.04f, 1 - t * t));
    }

    /** What hangs from the shoulders, lumpier than a coat of one cloth. Its hem hangs in tatters. */
    private static final Form HANGS = new Form((x, y, z) -> {
        if (y < 5.4f + 2.6f * noise(x * 0.5f, 3, z * 0.5f) || y > 46.5f) {
            return 9;
        }
        float a = wide(y);
        float b = deep(y);
        return ((float) Math.hypot(x / a, (z + 0.4f) / b) - 1) * Math.min(a, b) - noise(x * 0.4f, y * 0.4f, z * 0.4f) * 1.2f;
    }, -20, 5, -18, 20, 46.5f, 16);

    static void worn(Sculpt q, boolean arms) {
        sleeves(q, arms ? 0.8f : 1);
        if (arms) {
            return;
        }
        Form cloth = HANGS.shell(0.85f).where((x, y, z) -> !(z > 0 && Math.abs(x) < 0.7f + Math.max(0, 30 - y) * 0.12f));
        q.on(WAIST).put(cloth.where((x, y, z) -> y >= 28.6f), RelicsCoat::patch);
        eyes(q, 28.6f, 60);
        // A ruff of wool and fur, open in front.
        q.put(egg(0, 45.4f, -0.4f, 7.8f, 5.4f, 7.3f).shell(1.2f).where((x, y, z) -> y > 43.4f && y < 49.4f && !(z > 2 && Math.abs(x) < 3)),
                (x, y, z) -> noise(x * 0.9f, y * 0.4f, z * 0.9f) > 0.5f ? WOOL : FUR);
        q.on(SKIRT).put(cloth.where((x, y, z) -> y <= 30), RelicsCoat::patch);
        eyes(q, 0, 28.6f);
    }

    private static void eyes(Sculpt q, float from, float to) {
        for (float[] e : EYES) {
            if (e[1] >= from && e[1] < to) {
                float along = e[0] / (wide(e[1]) + 0.8f);
                eye(q, e[0], e[1], (float) Math.sqrt(Math.max(0.1f, 1 - along * along)) * (deep(e[1]) + 0.7f) - 0.4f, along);
            }
        }
    }

    /** An eye between two folds, as large as a fist, that looks out along the way the cloth faces there. */
    private static void eye(Sculpt q, float x, float y, float z, float aside) {
        q.put(egg(x, y, z, 2.2f, 1.8f, 1.1f), FLESH2);
        q.put(egg(x + aside * 0.4f, y, z + 0.4f, 1.7f, 1.15f, 1.1f), Look.WHITE);
        q.put(ball(x + aside * 0.9f, y, z + 1.1f, 0.85f), Look.EYE);
    }

    /** Sleeves of whatever was at hand: one is fur to the elbow, the other one feathers. */
    private static void sleeves(Sculpt q, float wide) {
        for (int s = -1; s <= 1; s += 2) {
            int side = s;
            q.on(s > 0 ? SHOULDER_L : SHOULDER_R).put(rod(s * 6.8f, 43, 0, s * 8.6f, 34, 0.4f, 3.5f * wide, 3 * wide),
                    (x, y, z) -> hair(y + noise(x * 0.6f, 1, z * 0.6f) * 3 > 39 ? 4 : side > 0 ? 0 : 1, x, y, z));
            q.on(s > 0 ? ELBOW_L : ELBOW_R).cut(field(s > 0 ? 4 : -20, 26, -8, s > 0 ? 20 : -4, 38, 10, (x, y, z) -> true));
            q.put(rod(s * 8.6f, 34, 0.4f, s * 9.1f, 27.4f, 1.4f, 3 * wide, 2.9f * wide),
                    (x, y, z) -> hair(y + noise(x * 0.6f, 5, z * 0.6f) * 3 > 32 ? side > 0 ? 2 : 3 : side > 0 ? 3 : 0, x, y, z));
            q.put(rod(s * 9.05f, 27.8f, 1.3f, s * 9.15f, 26.6f, 1.5f, 3.2f * wide), (x, y, z) -> noise(x * 0.9f, y, z * 0.9f) > 0.5f ? WOOL : WOOL2);
        }
    }

    /** Folded, one of its eyes open. */
    static Held folded(Sculpt q) {
        q.joint(0, 0, 0);
        q.put(field(-8.6f, 0, -8.8f, 8.6f, 6.4f, 8.8f, (x, y, z) -> {
            double in = 0.5 * Math.abs(y % 2.1 - 1.05) + noise(x * 0.4f, y * 0.4f, z * 0.4f) * 0.9;
            return Math.pow(Math.abs(x) / (8.6 - in), 6) + Math.pow(Math.abs(z) / (8.8 - in), 6) < 1 && y < 5.6 + noise(x * 0.3f, 4, z * 0.3f) * 0.8;
        }), (x, y, z) -> hair(Math.floorMod((int) Math.floor(x * 0.16f + z * 0.11f + y / 2.1f * 1.7f + noise(x * 0.3f, y * 0.3f, z * 0.3f) * 2 + 20), 5), x, z, y));
        q.put(rod(-5, 6, -5.6f, 5, 6, -5.6f, 1.8f), (x, y, z) -> noise(x * 0.9f, y * 0.4f, z * 0.9f) > 0.5f ? WOOL : FUR);
        lidded(q, 2.6f, 6, 2.4f);
        lidded(q, -4.4f, 5.9f, 5);
        return new Held(Grip.PALM, false);
    }

    private static void lidded(Sculpt q, float x, float y, float z) {
        q.put(egg(x, y, z, 2.3f, 0.9f, 1.8f), FLESH2);
        q.put(egg(x, y + 0.4f, z, 1.7f, 0.9f, 1.2f), Look.WHITE);
        q.paint(ball(x, y + 0.9f, z, 0.75f), Look.EYE);
    }
}
