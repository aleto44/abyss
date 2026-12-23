package com.example.abyss.life;

/**
 * How somebody walks, runs and stands: functions of where in their stride they are and how fast they go, or of the time, with nothing
 * remembered, so whoever goes by the clock alone moves like everybody else.
 * <p>
 * A foot on the ground goes back exactly as fast as the body goes ahead, so it stays where it was set down. It comes down on the heel,
 * lies flat, and rolls off over its ball; in between it swings, and the shin with it. The hips ride over that: they turn with the leg that goes
 * ahead, sink on the side that has none under it, and are as high as the legs let them. The chest turns the other way and the
 * arms swing from it, the hands a little late. All of it goes over from a walk into a run as they get faster.
 */
final class Gait {

    private Gait() {
    }

    /** What makes one person's way of moving their own. */
    record Style(float bounce, float swing, float sway, float stoop, float splay, float late, float length) {

        /** Nobody's in particular. */
        static final Style PLAIN = new Style(1, 1, 1, 0, 0.12f, 0, 1);

        /** Somebody's, by a number of theirs. */
        static Style of(int dice, boolean old, boolean heavy, boolean child) {
            return new Style(0.75f + 0.5f * part(dice, 1) + (child ? 0.5f : 0), (0.7f + 0.65f * part(dice, 2)) * (old ? 0.7f : 1), 0.65f + 0.7f * part(dice, 3) + (heavy ? 0.6f : 0),
                    -0.03f + 0.07f * part(dice, 4) + (old ? 0.13f : 0), 0.04f + 0.2f * part(dice, 5) + (heavy ? 0.08f : 0), 40 * part(dice, 6), (0.93f + 0.14f * part(dice, 7)) * (old ? 0.88f : 1));
        }

        private static float part(int dice, int which) {
            int h = (dice * 31 + which) * 0x9E3779B1;
            return ((h ^ h >>> 15) & 1023) / 1023f;
        }
    }

    /** From the ankle to where a foot turns on the ground: the ball of it, and the heel. */
    private static final float BALL = 4.2f;
    private static final float HEEL = -1.9f;

    /**
     * Has them walk or run.
     *
     * @param step  where in the stride they are, in radians: the left foot comes down at a quarter turn, the right at three quarters
     * @param speed blocks a second
     * @param cycle how far a whole stride takes them, two steps, in units
     * @param off   which way they go, counted from the way they face to the left: 0 for ahead, half a turn for backwards
     * @param much  how much of it shows: 0 has their feet under them
     */
    static void go(Pose p, float step, float speed, float cycle, float off, float much, Style style) {
        float run = Pose.ramp(speed, 1.9f, 3.6f);
        float fast = Pose.ramp(speed, 4.7f, 7f);
        float s = Pose.sin(step);
        float c = Pose.cos(step);
        float along = Pose.cos(off);
        float aside = Pose.sin(off);
        // How much of a stride a foot is on the ground.
        float down = Pose.mix(Pose.mix(0.62f, 0.35f, run), 0.27f, fast);
        float left = part(step / (2 * (float) Math.PI) - 0.25f);
        float narrow = Pose.mix(3.1f, 2.3f, run);
        foot(p, 1, left, down, cycle * much, run, fast, along, aside, narrow, style);
        foot(p, -1, part(left + 0.5f), down, cycle * much, run, fast, along, aside, narrow, style);

        float ahead = along * much;
        p.hipTurn = -s * Pose.mix(0.13f, 0.2f, run) * ahead * style.sway();
        p.hipRoll = -c * Pose.mix(0.055f, 0.045f, run) * much * style.sway();
        p.swayX = -Pose.cos(step - 0.35f) * Pose.mix(1.15f, 0.55f, run) * much * style.sway();
        // A walk is lowest with both feet down, a run with its one foot under it.
        float walks = 0.9f + 0.45f * Pose.cos(4 * Math.PI * (left - 0.06f));
        float runs = 1.5f + 1.5f * style.bounce() * Pose.cos(4 * Math.PI * (left - down / 2));
        p.drop = Pose.mix(walks, runs, run) * much;
        p.reach(planted(left, down), planted(part(left + 0.5f), down));

        float chest = s * Pose.mix(Pose.mix(0.1f, 0.2f, run), 0.3f, fast) * ahead * style.swing();
        p.twist = chest - p.hipTurn;
        p.lean = -p.hipRoll * 1.35f;
        p.hipPitch = Pose.mix(Pose.mix(0.02f, 0.07f, run), 0.15f, fast) * ahead;
        p.bend = (Pose.mix(Pose.mix(0.035f, 0.11f, run), 0.2f, fast) + 0.02f * Pose.cos(2 * step - 0.6f)) * ahead + style.stoop();
        // The head stays level and looks where they go, whatever is under it does.
        p.look = -chest * 0.9f;
        p.nod = -p.hipPitch - p.bend * 0.35f + 0.018f * Pose.cos(2 * step) * much;
        p.pack = -0.45f * Pose.cos(2 * step - 1.9f) * Pose.mix(0.5f, 1.2f, run) * much;
        p.hem = (Pose.mix(0.03f, 0.13f, run) + 0.12f * fast + 0.05f * Pose.cos(2 * step + 0.8f)) * ahead;
        p.hemSide = -c * 0.05f * much;

        for (int k = 1; k >= -1; k -= 2) {
            // Against the leg on that side; the forearm follows a little after.
            float a = -k * Pose.sin(step - 0.15f) * ahead;
            float after = 0.5f - 0.5f * k * Pose.sin(step - 0.75f) * ahead;
            float reach = Pose.mix(Pose.mix(0.36f, 0.6f, run), 0.95f, fast) * style.swing();
            float bent = Pose.mix(0.16f + 0.3f * after, Pose.mix(1.2f, 1.35f, fast) + 0.45f * after, run);
            float forward = Pose.mix(0.02f, -0.2f, run) + a * reach;
            float inward = Math.max(0, Pose.sin(forward + bent)) * Pose.mix(1, 3.4f, run);
            p.arm(k, forward * much, Pose.mix(0.2f, bent, much), Math.abs((k > 0 ? p.left : p.right)[0]) - inward * much);
        }
    }

    private static float part(float c) {
        return c - (float) Math.floor(c);
    }

    /** How much a leg has to reach its foot: always while it is on the ground, and hardly in the middle of a swing. */
    private static float planted(float c, float down) {
        return c < down ? 1 : 1 - Pose.ramp(c, down, down + 0.1f) + Pose.ramp(c, 0.9f, 1);
    }

    /** One foot, {@code c} of a stride after it came down. */
    private static void foot(Pose p, int side, float c, float down, float cycle, float run, float fast, float along, float aside, float narrow, Style style) {
        float much = Math.min(1, cycle / 20);
        float strike = Pose.mix(0.34f, -0.04f, run) * along * much;
        float push = Pose.mix(0.95f, 1.1f, run) * (along > 0 ? along : 0.3f * along) * much;
        float still = Pose.mix(0.52f, 0.42f, run);
        float lands = down * cycle * Pose.mix(0.45f, 0.4f, run);
        float pitch;
        float z;
        float y;
        float free = 0;
        if (c < down) {
            float u = c / down;
            float x = Math.max(0, (u - still) / (1 - still));
            pitch = u < 0.2f ? -strike * (1 - Pose.ease(u / 0.2f)) : push * x * x;
            z = lands - cycle * c + slide(pitch);
            y = up(pitch);
        } else {
            float w = (c - down) / (1 - down);
            // Off as it left the ground, and down as it meets it again: as fast as the ground goes by.
            float quick = 2 * push / (1 - still) * (1 - down) / down;
            float from = -cycle * (1 - down);
            float pivot = push > 0 ? BALL : HEEL;
            z = curve(w, lands - cycle * down + slide(push), from + quick * (pivot * Pose.sin(push) + 3 * Pose.cos(push)), lands + slide(-strike), from);
            y = curve(w, up(push), quick * (pivot * Pose.cos(push) - 3 * Pose.sin(push)), up(-strike), 0);
            float high = Pose.mix(Pose.mix(0.9f, 5.5f, run), 9.5f, fast) * Pose.mix(1, style.bounce(), 0.6f) * much;
            y += high * 6.75f * w * (1 - w) * (1 - w);
            pitch = curve(w, push, Math.min(quick, 2.5f), -strike, 0);
            float swing = Pose.sin(Math.PI * w);
            free = Pose.mix(0.75f, 0.95f, run) * swing * swing * Math.max(0, along) * much;
            pitch = pitch * (1 - free) + 0.1f * free;
        }
        float[] f = side > 0 ? p.footL : p.footR;
        Pose.set(f, side * narrow + z * aside, y, z * along);
        if (side > 0) {
            p.toeL = pitch;
            p.freeL = free;
            p.turnL = style.splay() * (1 - 0.6f * run);
        } else {
            p.toeR = pitch;
            p.freeR = free;
            p.turnR = -style.splay() * (1 - 0.6f * run);
        }
    }

    /** From one value to another as {@code w} goes from 0 to 1, leaving and arriving at given rates. */
    private static float curve(float w, float a, float ra, float b, float rb) {
        float w2 = w * w;
        float w3 = w2 * w;
        return a * (2 * w3 - 3 * w2 + 1) + ra * (w3 - 2 * w2 + w) + b * (3 * w2 - 2 * w3) + rb * (w3 - w2);
    }

    /** How high the ankle is with the foot pitched so far, on its ball or its heel; and how far ahead that brings it. */
    static float up(float pitch) {
        return 3 * Pose.cos(pitch) + (pitch > 0 ? BALL : HEEL) * Pose.sin(pitch);
    }

    static float slide(float pitch) {
        return (pitch > 0 ? BALL : HEEL) * (1 - Pose.cos(pitch)) + 3 * Pose.sin(pitch);
    }

    /** Has them stand: they breathe, and have their weight on the one leg for a while and then on the other. {@code t} in seconds. */
    static void stand(Pose p, float t, Style style) {
        float o = style.late();
        float w = Math.clamp(1.7f * (Pose.sin(t * 0.33 + o) + 0.35f * Pose.sin(t * 0.79 + 2 * o)), -1, 1);
        w = w * (1.5f - 0.5f * w * w);
        float breath = Pose.sin(t * 1.6 + o);
        Pose.set(p.footL, 3.9f, 3, 0.9f);
        Pose.set(p.footR, -3.9f, 3, -0.9f);
        p.turnL = style.splay() + 0.06f;
        p.turnR = -style.splay() - 0.06f;
        p.swayX = 1.7f * w * style.sway();
        p.hipRoll = 0.055f * w * style.sway();
        p.hipTurn = 0.05f * w;
        p.lean = -p.hipRoll * 1.5f + 0.008f * Pose.sin(t * 0.7 + o);
        p.twist = -0.07f * w;
        p.bend = 0.02f + style.stoop() + 0.013f * breath;
        p.nod = -0.4f * p.bend;
        p.drop = 0.45f - 0.12f * breath;
        p.reach(1, 1);
        p.look = Pose.sin(t * 0.31 + o) * Pose.sin(t * 0.13 + 1 + o) * 0.7f;
        for (int k = 1; k >= -1; k -= 2) {
            float hangs = 0.05f + 0.035f * Pose.sin(t * 0.61 + o + k) - 0.03f * k * w;
            p.arm(k, hangs, 0.24f + 0.04f * breath, Math.abs((k > 0 ? p.left : p.right)[0]) + 0.35f - 0.2f * breath);
        }
    }
}
