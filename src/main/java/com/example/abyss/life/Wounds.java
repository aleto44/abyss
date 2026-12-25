package com.example.abyss.life;

import com.example.abyss.item.Injuries;
import com.example.abyss.item.Injuries.Part;
import com.example.abyss.item.Injuries.State;
import com.example.abyss.life.Sculpt.Paint;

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
import static com.example.abyss.life.Look.SHOULDER_L;
import static com.example.abyss.life.Look.SHOULDER_R;
import static com.example.abyss.life.Look.SKIRT;
import static com.example.abyss.life.Look.WAIST;
import static com.example.abyss.life.Sculpt.NONE;
import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.glow;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/**
 * What is hurt, on the body itself ({@code docs/game/injuries.md}): the parts red for whoever looks at their own, a broken one darker and with
 * a jagged break through it; and the splints and bandages on them, which everybody sees.
 */
final class Wounds {

    private static final int HURT = 0x8c3d38, HURT2 = 0x702f30, BROKEN = 0x5e0f16, BROKEN2 = 0x450b12, BREAK = 0x14060a, EDGE = glow(0xff5a44, 0.55f), SPLINT = 0x9a7446, SPLINT2 = 0x7c5a34, LINEN = 0xd9cfb8, LINEN2 = 0xbdb198;

    /** Per part: the joints it is on; and where the break goes through it, as a height, and which way it leans. */
    private static final int[][] JOINTS = {{NECK}, {WAIST, HIPS}, {SHOULDER_L, ELBOW_L}, {SHOULDER_R, ELBOW_R}, {HIP_L, KNEE_L, CALF_L, FOOT_L, SKIRT}, {HIP_R, KNEE_R, CALF_R, FOOT_R, SKIRT}};
    private static final float[] AT = {53, 38, 33.5f, 33.5f, 12.5f, 12.5f};

    private Wounds() {
    }

    /** Puts them over all the rest. {@code felt}: with the red. */
    static void over(Sculpt q, int[] levels, boolean[] bound, boolean felt) {
        for (Part p : Part.values()) {
            int i = p.ordinal();
            if (felt && levels[i] > 0) {
                red(q, p, levels[i] == State.BROKEN.ordinal());
            }
            if (bound[i]) {
                if (levels[i] == State.GONE.ordinal()) {
                    stump(q, p);
                } else {
                    binding(q, p);
                }
            }
        }
    }

    private static void red(Sculpt q, Part p, boolean broken) {
        float at = AT[p.ordinal()];
        float side = p == Part.LEFT_ARM || p == Part.LEFT_LEG ? 1 : -1;
        Paint red = (x, y, z) -> {
            if (p.leg() && x * side < 0) {
                return NONE; // the other half of the coat
            }
            if (broken) {
                // A crack that zigzags round it, with splinters off it.
                float a = (float) Math.atan2(z, x - (p.arm() ? side * 8.6f : p.leg() ? side * 3.4f : 0));
                float zig = Math.abs((a * 1.6f % 1 + 1) % 1 - 0.5f) * 5;
                float off = Math.abs(y - at - zig + 1.2f - noise(x * 0.7f, y * 0.7f, z * 0.7f) * 1.6f);
                if (off < 0.55f) {
                    return BREAK;
                }
                if (off < 1.15f) {
                    return EDGE;
                }
                return noise(x * 0.6f, y * 0.6f, z * 0.6f) > 0.5f ? BROKEN : BROKEN2;
            }
            float n = noise(x * 0.55f, y * 0.55f, z * 0.55f);
            return n < 0.22f ? NONE : n > 0.52f ? HURT : HURT2;
        };
        for (int j : JOINTS[p.ordinal()]) {
            q.on(j).paint(field(-24, 0, -24, 24, 66, 24, (x, y, z) -> true), red);
        }
    }

    private static final Paint WRAP = (x, y, z) -> Math.floorMod((int) Math.floor(y * 1.1f + x * 0.25f), 3) == 0 ? LINEN2 : LINEN;

    private static void binding(Sculpt q, Part p) {
        float s = p == Part.LEFT_ARM || p == Part.LEFT_LEG ? 1 : -1;
        switch (p) {
            case HEAD -> q.on(NECK).put(Sculpt.egg(0, 52.3f, 0.1f, 5.1f, 5.9f, 5.4f).shell(0.6f).where((x, y, z) -> Math.abs(y - 55.2f - x * 0.22f) < 1.1f), WRAP);
            case BODY -> q.on(WAIST).put(Sculpt.egg(0, 37, 0.2f, 7.4f, 9, 5.2f).shell(0.6f).where((x, y, z) -> y > 32.6f && y < 40 && Math.floorMod((int) Math.floor((y + x * 0.2f) * 0.8f), 4) != 0), WRAP);
            case LEFT_ARM, RIGHT_ARM -> {
                q.on(s > 0 ? ELBOW_L : ELBOW_R);
                for (int k = -1; k <= 1; k += 2) {
                    q.put(rod(s * 8.6f, 34.6f, 0.4f + k * 2.2f, s * 9.2f, 25.4f, 1.6f + k * 2.1f, 0.62f), k > 0 ? SPLINT : SPLINT2);
                }
                q.put(rod(s * (8.6f + 2), 34.4f, 0.4f, s * (9.2f + 1.9f), 25.6f, 1.6f, 0.55f), SPLINT);
                for (float y : new float[]{33, 29.7f, 26.6f}) {
                    float t = (34 - y) / 8.4f;
                    float cx = s * (8.6f + 0.6f * t);
                    float cz = 0.4f + 1.2f * t;
                    q.put(box(cx - 3.1f, y - 0.75f, cz - 3.2f, cx + 3.1f, y + 0.75f, cz + 3.2f).where((x, yy, z) -> Math.hypot(x - cx, z - cz) < 2.95), WRAP);
                }
            }
            case LEFT_LEG, RIGHT_LEG -> {
                q.on(s > 0 ? KNEE_L : KNEE_R);
                for (int k = -1; k <= 1; k += 2) {
                    q.put(rod(s * 3.45f + k * 2.9f, 16.4f, 0.8f, s * 3.5f + k * 2.8f, 4.4f, 0.2f, 0.65f), k > 0 ? SPLINT : SPLINT2);
                }
                q.put(rod(s * 3.45f, 16, 3.5f, s * 3.5f, 5, 3, 0.6f), SPLINT);
                for (float y : new float[]{14.6f, 10.8f, 6.8f}) {
                    q.put(box(s * 3.45f - 3.7f, y - 0.8f, -3.2f, s * 3.45f + 3.7f, y + 0.8f, 4.2f).where((x, yy, z) -> Math.hypot(x - s * 3.45f, z - 0.4f) < 3.45), WRAP);
                }
            }
        }
    }

    /** Linen round what is left of an arm or a leg. */
    private static void stump(Sculpt q, Part p) {
        float s = p == Part.LEFT_ARM || p == Part.LEFT_LEG ? 1 : -1;
        if (p.arm()) {
            q.on(s > 0 ? SHOULDER_L : SHOULDER_R).put(Sculpt.egg(s * 8.6f, 35, 0.4f, 3.3f, 3, 3.3f), WRAP);
        } else {
            q.on(s > 0 ? HIP_L : HIP_R).put(Sculpt.egg(s * 3.45f, 16.6f, 0.6f, 3.8f, 3.2f, 3.8f), WRAP);
        }
    }

    /** Mending Thread wound round a part, pale with a strand of gold in it; it sinks in as it sews, until there is none. */
    static void thread(Sculpt q, int[] left) {
        for (Part p : Part.values()) {
            int n = left[p.ordinal()];
            if (n == 0) {
                continue;
            }
            float s = p == Part.LEFT_ARM || p == Part.LEFT_LEG ? 1 : -1;
            switch (p) {
                case HEAD -> q.on(NECK).put(Sculpt.egg(0, 52.3f, 0.1f, 5.3f, 6.1f, 5.6f).shell(0.55f).where(wound(0, 0.1f, n)), STRANDS);
                case BODY -> q.on(WAIST).put(Sculpt.egg(0, 37, 0.2f, 7.6f, 9.2f, 5.4f).shell(0.55f).where((x, y, z) -> y > 32 && y < 41 && wound(0, 0.2f, n).at(x, y, z)), STRANDS);
                case LEFT_ARM, RIGHT_ARM -> q.on(s > 0 ? ELBOW_L : ELBOW_R).put(rod(s * 8.65f, 33.4f, 0.5f, s * 9.1f, 27, 1.4f, 2.7f, 2.4f).where(wound(s * 8.9f, 1, n)), STRANDS);
                case LEFT_LEG, RIGHT_LEG -> q.on(s > 0 ? KNEE_L : KNEE_R).put(rod(s * 3.45f, 14.4f, 0.8f, s * 3.5f, 6.4f, 0.3f, 3.2f, 3).where(wound(s * 3.5f, 0.5f, n)), STRANDS);
            }
        }
    }

    /** Turn upon turn about an axis upright through a point, a gap between each and the next; the fewer quarters are left the more of it is gone. */
    private static Sculpt.Where wound(float cx, float cz, int quarters) {
        return (x, y, z) -> {
            float turn = (float) (Math.atan2(z - cz, x - cx) / (2 * Math.PI));
            float along = y * 0.52f + turn + noise(x * 0.4f, y * 0.4f, z * 0.4f) * 0.35f;
            return along - Math.floor(along) < 0.56f && noise(x * 0.33f + 9, y * 0.33f, z * 0.33f) < 0.32f + 0.17f * quarters;
        };
    }

    private static final int THREAD = 0xefe3bd, THREAD2 = 0xcdb988, MEND = glow(0xe8b45c, 0.2f);
    private static final Paint STRANDS = (x, y, z) -> {
        int row = Math.floorMod((int) Math.floor(y * 0.52f + Math.atan2(z, x) / (2 * Math.PI)), 4);
        return row == 0 ? MEND : row == 2 ? THREAD2 : THREAD;
    };

    /** How bad each part is, for {@link #over}. */
    static int[] levels(Injuries i) {
        int[] out = new int[Part.values().length];
        for (Part p : Part.values()) {
            out[p.ordinal()] = i.of(p).ordinal();
        }
        return out;
    }

    static boolean[] bound(Injuries i) {
        boolean[] out = new boolean[Part.values().length];
        for (Part p : Part.values()) {
            out[p.ordinal()] = i.bound(p);
        }
        return out;
    }
}
