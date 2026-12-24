package com.example.abyss.life;

import com.example.abyss.world.gen.places.Place;

import static com.example.abyss.life.Look.ELBOW_L;
import static com.example.abyss.life.Look.ELBOW_R;
import static com.example.abyss.life.Look.HIPS;
import static com.example.abyss.life.Look.HIP_L;
import static com.example.abyss.life.Look.HIP_R;
import static com.example.abyss.life.Look.JOINTS;
import static com.example.abyss.life.Look.LAP_L;
import static com.example.abyss.life.Look.KNEE_L;
import static com.example.abyss.life.Look.KNEE_R;
import static com.example.abyss.life.Look.LAP_R;
import static com.example.abyss.life.Look.NECK;
import static com.example.abyss.life.Look.SEAT;
import static com.example.abyss.life.Look.SHIN_L;
import static com.example.abyss.life.Look.SHIN_R;
import static com.example.abyss.life.Look.SHOULDER_L;
import static com.example.abyss.life.Look.SHOULDER_R;
import static com.example.abyss.life.Look.SKIRT;
import static com.example.abyss.life.Look.WAIST;

/**
 * Turns a person's joints to what they are doing at a moment. Hands and feet are put where the work needs them and the
 * elbows and knees follow. One is shared by everyone, main thread only.
 */
final class Actor {

    /** What there is to do. */
    enum Doing {
        WALK, STAND, TALK, LISTEN, LEAN, SIT, SIT_EAT, HAMMER, SAW, PUSH, SWEEP, HOE, KNEAD, SCRUB, FISH, WRITE, READ, WEIGH, STIR, LIFT, PLACE,
        CRANK, PLANE, MEND, HAUL, DRINK, PRAY, PLAY, WAVE, PICK, POUR, LOOK_OUT,
        CHOP, SAW_OVER, SAW_UNDER,
        SOW, REAP, THRESH, AIM, SIT_FISH,
        WIND, UNWIND, TIP, CLEAVE,
        NAIL, SCRAPE, MILK, HAUL_IN, PUMP;

        /**
         * How far before them the thing has to begin that they do it to, in blocks, or 0 for what is done to nothing, or to
         * something that has its own place: see {@link Cast}.
         */
        double reach() {
            return switch (this) {
                case KNEAD, SCRUB, PLANE, STIR, CLEAVE -> 0.26;
                case HAMMER, NAIL, SCRAPE -> 0.34;
                case CHOP, PICK -> 0.62;
                default -> 0;
            };
        }

        /** From how high to how high over their feet they can do it, in blocks. */
        double low() {
            return this == NAIL || this == SCRAPE ? 0.9 : 0.3;
        }

        double high() {
            return this == NAIL ? 1.7 : this == SCRAPE ? 1.4 : 1;
        }

        /** Whether it is done sitting on something. */
        boolean sits() {
            return this == SIT || this == SIT_EAT || this == WRITE || this == MEND || this == SIT_FISH;
        }
    }

    /** How high two people have the ends of a long saw, one over and one under the log, how far it goes up and down, and how fast. */
    static final float OVER = 33;
    static final float UNDER = 51;
    static final float STROKE = 6;
    static final double SAWING = 2 * Math.PI * 18 / 46;
    /** Radians a second that a well's crank is turned: a turn in two seconds. */
    static final double WINDS = Math.PI;

    /** How far up and down a bellows goes, and how fast. */
    static final float PUMPED = 5;
    static final double PUMPS = 2.4;

    /** How high every bench, stool and chair is, in blocks. */
    static final float HIGH = 0.5f;
    /** How far behind a seat's front edge their hips are, in blocks: any further and their thighs would go down through it. */
    static final float BACK = 0.09f;
    /** From the seat up to the hips' joint, in units: what is between is them. */
    private static final float PADDING = 5;

    final Affine[] at = new Affine[32];
    // What this moment asks for: hands in units from the hips' rest, forward z, left x.
    private final float[] left = new float[3];
    private final float[] right = new float[3];
    private float bend;
    private float twist;
    private float lean;
    private float drop;
    /** How far down the hips are when they rest on a seat. */
    private float seated;
    private float nod;
    private float look;
    private final float[] footL = new float[3];
    private final float[] footR = new float[3];

    Actor() {
        for (int i = 0; i < at.length; i++) {
            at[i] = new Affine();
        }
    }

    // The same of what they were at before, while they change over.
    private final float[] was = new float[18];

    /**
     * Works out every joint's matrix into {@link #at}.
     *
     * @param look how they are built
     * @param x    the feet, from the camera
     * @param m    what they are at
     * @param head how far the head is turned to the left on top of the work, radians
     */
    void pose(Look look, float x, float y, float z, Timeline.Moment m, float head) {
        if (m.into < 1) {
            want(look, m.before, m.beforeSince, m.beforeStep, m.beforePace, m.held);
            wants(false, 0);
        }
        want(look, m.doing, m.since, m.step, m.pace, m.held);
        if (m.into < 1) {
            wants(true, m.into);
        }
        this.look += head;
        solve(look, x, y, z, (float) m.yaw);
        hold(look, m.held);
    }

    /** As {@link #pose}, for somebody who moves by themselves. */
    void free(Look look, float x, float y, float z, Stance s) {
        rest(look);
        if (s.doing != null) {
            want(look, s.doing, s.t, s.step, s.pace, null);
        } else if (s.pace > 0.02f) {
            walk(s.step, s.pace);
        } else {
            stand(Doing.STAND, s.t);
            this.look = 0;
        }
        switch (s.way) {
            case AIR -> {
                set(left, 11.5f, 30, 4);
                set(right, -11.5f, 30, 4);
                set(footL, 3.8f, 5, 4);
                set(footR, -3.8f, 3.4f, -4);
            }
            case CLIMB, CLING -> {
                boolean wall = s.way == Stance.Way.CLING;
                float a = sin(s.step);
                set(left, wall ? 8 : 1, 51 + 6 * a, wall ? 8.5f : 7);
                set(right, wall ? -8 : -1, 51 - 6 * a, wall ? 8.5f : 7);
                set(footL, 4, 9 - 4 * a, 6);
                set(footR, -4, 9 + 4 * a, 6);
                bend = wall ? 0.05f : 0.1f;
                nod = -0.2f;
            }
            case GLIDE -> {
                float flap = 0.6f * sin(s.t * 5);
                set(left, 21, 45 + flap, -1);
                set(right, -21, 45 + flap, -1);
                set(footL, 3, 5, -9);
                set(footR, -3, 5.6f, -11);
                bend = 0.85f;
                nod = -0.7f;
            }
            case SWIM -> {
                float a = s.t * 2.4f;
                set(left, 9 + 5 * sin(a), 41 + 3 * cos(a), 10 - 4 * sin(a));
                set(right, -9 - 5 * sin(a), 41 + 3 * cos(a), 10 - 4 * sin(a));
                set(footL, 4, 4 + 2 * sin(a), -5 + 3 * cos(a));
                set(footR, -4, 4 - 2 * sin(a), -5 - 3 * cos(a));
                bend = 0.35f;
                nod = -0.25f;
            }
            case YIELD -> {
                set(left, 9.5f, 56 + 0.5f * sin(s.t * 6), 4);
                set(right, -9.5f, 56 + 0.5f * sin(s.t * 6 + 1), 4);
                nod = 0.18f;
                bend = 0.05f;
            }
            case COWER -> {
                drop = 12;
                bend = 0.7f;
                nod = 0.5f;
                set(left, 4, 49 + 0.6f * sin(s.t * 13), 5);
                set(right, -4, 49 + 0.6f * sin(s.t * 13 + 1), 5);
                set(footR, -4.5f, 3, -4);
                set(footL, 4.5f, 3, 4);
            }
            default -> {
            }
        }
        Look.Held load = s.hand == null || Things.of(s.hand).grip() != Things.Grip.ARMS ? null : Things.held(s.hand);
        Things.Grip grip = s.hand == null ? null : Things.of(s.hand).grip();
        if (load != null) {
            carry(load, s.pace > 0.02f ? Doing.WALK : Doing.STAND, s.t);
        } else if (grip != null && s.way != Stance.Way.CLIMB && s.way != Stance.Way.CLING && s.way != Stance.Way.GLIDE) {
            switch (grip) {
                case HANG -> set(right, -10, 37, 9.5f);
                case PALM -> set(right, -6.4f, 34, 10);
                case HAFT -> set(right, -9.4f, 30, 8 + right[2] * 0.25f);
                case ARMS -> {
                    set(left, 6, 31, 10.6f);
                    set(right, -6, 31, 10.6f);
                }
            }
        }
        if (s.blow >= 0 && s.blow < 1) {
            // Back over the shoulder, then through and down.
            float back = s.blow < 0.35f ? ease(s.blow / 0.35f) : 1 - ease((s.blow - 0.35f) / 0.18f);
            float after = s.blow < 0.53f ? 0 : ease((s.blow - 0.53f) / 0.47f);
            float hx = -8 - 3 * back + 3 * (1 - back) * (1 - after);
            float hy = 34 + 19 * back;
            float hz = 14 - 13 * back;
            set(right, hx + (right[0] - hx) * after, hy + (right[1] - hy) * after, hz + (right[2] - hz) * after);
            twist -= 0.35f * back - 0.18f * (1 - back) * (1 - after);
            bend += 0.16f * (1 - back) * (1 - after);
        }
        if (s.chest > 0) {
            set(right, right[0] + (-1 - right[0]) * s.chest, right[1] + (38 - right[1]) * s.chest, right[2] + (7 - right[2]) * s.chest);
            set(left, left[0] + (3 - left[0]) * s.chest, left[1] + (38 - left[1]) * s.chest, left[2] + (7 - left[2]) * s.chest);
            nod += 0.35f * s.chest;
        }
        if (s.close > 0) {
            set(right, right[0] + (-3 - right[0]) * s.close, right[1] + (46 - right[1]) * s.close, right[2] + (11 - right[2]) * s.close);
        }
        nod += s.nod;
        this.look += s.head;
        fallen = s.fallen;
        solve(look, x, y, z, s.yaw);
        fallen = 0;
        hold(look, null);
    }

    /** How far over onto their back, while a figure is worked out. */
    private float fallen;

    /**
     * Works out every joint of somebody who won't get up again. Their pack is on them still if they lie on their side, in their arms or beside them otherwise.
     *
     * @param x   the ground under their hips, from the camera
     * @param yaw which way they looked where they sat, or their feet point
     * @param a   0 to 1, and {@code b}: how their limbs came to lie
     */
    void lie(Look look, float x, float y, float z, float yaw, Place.Pose pose, float a, float b) {
        rest(look);
        float u = Look.UNIT * look.tall;
        float turned = 0;
        float side = a < 0.5f ? 1 : -1;
        boolean arms = b < 0.55f;
        switch (pose) {
            case BACK -> {
                set(left, arms ? 3.5f : 12 + 5 * a, arms ? 36 : 29 + 8 * a, arms ? 12 : -1.5f);
                set(right, arms ? -3 : -11 - 6 * b, arms ? 33 : 27 + 10 * b, arms ? 12 : -1.5f);
                set(footL, 5 + 2 * a, 3 + (a > 0.6f ? 8 : 0), -1);
                set(footR, -4.5f - 2 * b, 3 + (a < 0.3f ? 7 : 0), -1);
                this.look = (a - 0.5f) * 1.5f;
                nod = arms ? 0.25f : -0.05f;
                fallen = 1;
            }
            case SIDE -> {
                turned = side * 1.45f;
                bend = 0.25f + 0.3f * b;
                set(left, 5, 36 + 6 * a, 13);
                set(right, -4, 32 + 4 * b, 11);
                set(footL, 3.5f, 8 + 7 * a, 5 + 5 * b);
                set(footR, -3.5f, 6 + 9 * b, 2 + 5 * a);
                nod = 0.35f;
                fallen = 1;
            }
            case SAT -> {
                drop = 23.4f;
                bend = -0.16f;
                lean = (a - 0.5f) * 0.24f;
                nod = 0.62f;
                this.look = (b - 0.5f) * 0.9f;
                set(left, arms ? 4 : 10.5f, arms ? 33 : 25.5f, arms ? 13 : 4);
                set(right, arms ? -4 : -3.5f, arms ? 31 : 28.5f, arms ? 13 : 8);
                set(footL, 4 + 3 * a, 2.4f, 23.5f);
                set(footR, -4.5f - 2 * b, 2.4f, a > 0.45f ? 12 : 23);
            }
        }
        solve(look, x, y + (pose == Place.Pose.SIDE ? 1.8f * u : 0), z, yaw);
        fallen = 0;
        if (turned != 0) {
            roll(look, turned);
        }
        Affine pack = at[Look.PACK];
        if (pose != Place.Pose.SIDE && arms) {
            // Before their chest, in their arms.
            pack.set(at[WAIST]).move(0, -4.5f, 6.4f).turn((float) Math.PI).move(0, 0, 1.5f);
        } else if (pose != Place.Pose.SIDE) {
            float c = (float) Math.cos(yaw);
            float s = (float) Math.sin(yaw);
            float out = side * 13 * u;
            float back = (pose == Place.Pose.SAT ? -1 : -24) * u;
            pack.stand(x + c * back + s * out, y - 0.7f * u, z + s * back - c * out, yaw + side * (0.5f + b), u).pitch(-0.12f).move(0, 0, 6);
        }
        hold(look, null);
    }

    /** Turns a figure that lies on its back over onto a side: all its joints about the line from its hips to its head. */
    private void roll(Look look, float by) {
        Affine was = new Affine().set(at[HIPS]);
        Affine now = new Affine().set(was).turn(by);
        for (Affine a : at) {
            a.along(was, now, Look.UNIT * look.tall);
        }
    }

    /** Turns {@code a} to where something in the right hand (or the left) is held: at the grip, its forward along the fist. */
    Affine hand(Look l, Affine a, boolean leftHand) {
        float s = leftHand ? 1 : -1;
        return a.set(at[leftHand ? ELBOW_L : ELBOW_R]).move(s * (9.4f - 8.6f) * l.wide, 23.8f - 34, 2 - 0.4f);
    }

    /** Puts what is wanted aside, or mixes what was put aside in. */
    private void wants(boolean mix, float into) {
        float[] flat = {bend, twist, lean, drop, nod, look};
        for (int i = 0; i < 18; i++) {
            float[] from = i < 3 ? left : i < 6 ? right : i < 9 ? footL : i < 12 ? footR : flat;
            int k = i < 12 ? i % 3 : i - 12;
            if (mix) {
                from[k] = was[i] + (from[k] - was[i]) * into;
            } else {
                was[i] = from[k];
            }
        }
        bend = flat[0];
        twist = flat[1];
        lean = flat[2];
        drop = flat[3];
        nod = flat[4];
        look = flat[5];
    }

    private void want(Look look, Doing doing, float t, float step, float pace, Look.Held held) {
        rest(look);
        switch (doing) {
            case WALK -> walk(step, pace);
            case STAND, LISTEN, LEAN, LOOK_OUT -> stand(doing, t);
            case TALK, WAVE, PRAY, PLAY -> talk(doing, t);
            default -> work(doing, t, step, pace);
        }
        if (held != null) {
            carry(held, doing, t);
        }
    }

    private void rest(Look l) {
        float w = l.wide;
        set(left, 9.2f * w, 25.6f, 1.6f);
        set(right, -9.2f * w, 25.6f, 1.6f);
        set(footL, 3.5f, 3, 0);
        set(footR, -3.5f, 3, 0);
        seated = 28 - PADDING - HIGH / (Look.UNIT * l.tall);
        bend = 0;
        twist = 0;
        lean = 0;
        drop = 0;
        nod = 0;
        this.look = 0;
    }

    private static void set(float[] p, float x, float y, float z) {
        p[0] = x;
        p[1] = y;
        p[2] = z;
    }

    private static float sin(double a) {
        return (float) Math.sin(a);
    }

    private static float cos(double a) {
        return (float) Math.cos(a);
    }

    private void walk(float step, float pace) {
        float reach = 11 * pace;
        float lift = 4 * pace;
        footL[2] = sin(step) * reach;
        footL[1] = 3 + Math.max(0, cos(step)) * lift;
        footR[2] = -sin(step) * reach;
        footR[1] = 3 + Math.max(0, -cos(step)) * lift;
        drop = Math.abs(sin(step)) * 1.3f * pace;
        left[2] = 1.6f - sin(step) * 6.5f * pace;
        left[1] = 25.6f + Math.abs(sin(step)) * 1.4f * pace;
        right[2] = 1.6f + sin(step) * 6.5f * pace;
        right[1] = left[1];
        twist = -sin(step) * 0.07f * pace;
        bend = 0.05f * pace;
    }

    private void stand(Doing doing, float t) {
        float sway = sin(t * 0.7);
        lean = sway * 0.018f;
        drop = 0.15f + 0.15f * sin(t * 1.9);
        look = sin(t * 0.31) * sin(t * 0.13 + 1) * 0.7f;
        if (doing == Doing.LEAN) {
            set(left, 3, 33, 6.4f);
            set(right, -3, 32, 7);
            lean = 0.05f;
        } else if (doing == Doing.LOOK_OUT) {
            set(right, -3.6f, 50.5f, 8.4f);
            set(left, 8.2f, 29, 1);
            look = sin(t * 0.24) * 0.9f;
        } else if (doing == Doing.LISTEN) {
            look *= 0.3f;
            nod = Math.max(0, sin(t * 1.7) * sin(t * 0.4)) * 0.2f;
        }
    }

    private void talk(Doing doing, float t) {
        stand(Doing.LISTEN, t);
        switch (doing) {
            case WAVE -> {
                set(right, -13 + 3 * sin(t * 7), 55, 4);
                look = 0;
            }
            case PRAY -> {
                set(left, 1, 38, 8);
                set(right, -1, 38, 8);
                nod = 0.45f;
                bend = 0.12f;
            }
            case PLAY -> {
                float hop = Math.abs(sin(t * 4.4));
                drop = -5 * hop;
                footL[1] = 3;
                footR[1] = 3 + 6 * Math.max(0, sin(t * 2.2));
                set(left, 13, 38 + 9 * hop, 2);
                set(right, -13, 38 + 9 * hop, 2);
            }
            default -> {
                float say = 0.5f + 0.5f * sin(t * 0.9);
                set(right, -7 + 2 * sin(t * 2.3), 32 + 5 * say + 1.6f * sin(t * 4.1), 9);
                set(left, 8, 29 + 3 * say * sin(t * 1.3), 7);
                nod = 0.06f * sin(t * 3.1);
            }
        }
    }

    private void work(Doing doing, float t, float step, float pace) {
        switch (doing) {
            case SIT, SIT_EAT, WRITE, MEND, SIT_FISH -> {
                drop = seated;
                set(footL, 4, 3, 11.5f);
                set(footR, -4, 3, 11.5f);
                set(left, 5, 29, 9);
                set(right, -5, 29, 9);
                look = sin(t * 0.27) * 0.5f;
                if (doing == Doing.SIT_EAT) {
                    float up = Math.max(0, sin(t * 0.8));
                    set(right, -3 - 2 * (1 - up), 33 + 13 * up, 9 - 1.4f * up);
                } else if (doing == Doing.WRITE) {
                    set(right, -2 + 2.4f * sin(t * 1.1) + 0.5f * sin(t * 9), 33.5f, 12);
                    set(left, 5, 33.5f, 11);
                    nod = 0.4f;
                    look = 0.05f;
                    bend = 0.1f;
                } else if (doing == Doing.SIT_FISH) {
                    float jig = 0.8f * sin(t * 1.3) + 0.5f * sin(t * 3.7);
                    set(right, -4, 31, 7);
                    set(left, 1, 35 + jig, 14);
                    look = 0.15f * sin(t * 0.4);
                    nod = 0.12f;
                    // Their feet hang over the water, and swing.
                    footL[2] = 9 + 1.6f * sin(t * 1.1);
                    footR[2] = 9 + 1.6f * sin(t * 1.1 + 2);
                } else if (doing == Doing.MEND) {
                    set(right, -2 - 5 * Math.max(0, sin(t * 2)), 33 + 5 * Math.max(0, sin(t * 2)), 11);
                    set(left, 2.4f, 32, 11);
                    nod = 0.4f;
                    look = 0;
                }
            }
            case HAMMER -> {
                // Up slowly, down fast.
                float p = t * 0.75f % 1;
                float up = p < 0.7f ? ease(p / 0.7f) : 1 - ease((p - 0.7f) / 0.12f);
                set(right, -7.5f, 29 + 21 * up, 13 - 7 * up);
                set(left, 6, 31, 12);
                bend = 0.28f - 0.2f * up;
                nod = 0.25f;
                twist = 0.1f * up;
                set(footR, -4.5f, 3, -4);
                set(footL, 4, 3, 5);
            }
            case NAIL -> {
                // Into something upright, as high as their face.
                float p = t * 0.9f % 1;
                float up = p < 0.65f ? ease(p / 0.65f) : 1 - ease((p - 0.65f) / 0.12f);
                set(right, -6 - 3 * up, 53 + 4 * up, 15 - 10 * up);
                set(left, 4, 51, 15);
                twist = -0.16f * up;
                bend = 0.05f;
                nod = -0.05f;
                set(footR, -4.5f, 3, -4);
                set(footL, 4, 3, 4);
            }
            case SCRAPE -> {
                // Both hands on the blade, down over the skin and up again.
                float s = sin(t * 2.6);
                set(right, -4, 46 + 8 * s, 14);
                set(left, 4, 46 + 8 * s, 14);
                bend = 0.14f - 0.09f * s;
                nod = 0.1f - 0.12f * s;
                set(footR, -4.5f, 3, -4);
                set(footL, 4, 3, 4);
            }
            case MILK -> {
                // Down on their heels, one hand and then the other.
                float s = sin(t * 5.2);
                drop = 13;
                set(right, -2.2f, 17 + 1.6f * s, 14);
                set(left, 2.2f, 17 - 1.6f * s, 14);
                bend = 0.42f;
                nod = 0.1f;
                set(footR, -5.5f, 3, -4);
                set(footL, 5.5f, 3, 5);
            }
            case PUMP -> {
                // Down and up with the end of the bellows' board: see Machines.Bellows.
                float s = PUMPED * sin(t * PUMPS);
                set(right, -3, 37 + s, 13);
                set(left, 3, 37 + s, 13);
                bend = 0.24f - 0.03f * s;
                nod = 0.15f;
                set(footR, -4.5f, 3, -5);
                set(footL, 4, 3, 4);
            }
            case HAUL_IN -> {
                // Hand over hand: one comes in with it while the other goes out for more.
                float a = t * 2.1f;
                set(right, -3, 38 + 3 * sin(a), 12 + 5.5f * cos(a));
                set(left, 3, 38 - 3 * sin(a), 12 - 5.5f * cos(a));
                bend = 0.24f + 0.08f * cos(a);
                twist = 0.12f * cos(a);
                nod = 0.25f;
                set(footR, -4.5f, 3, -5);
                set(footL, 4, 3, 4);
            }
            case SAW, PLANE, SCRUB, KNEAD -> {
                float push = sin(t * (doing == Doing.KNEAD ? 2.6 : 3.4));
                float low = doing == Doing.SAW ? 29 : doing == Doing.SCRUB ? 24 : 28;
                set(right, -4, low, 12 + 4 * push);
                set(left, 4, low + (doing == Doing.KNEAD ? 1.4f * push : 0), 12 + (doing == Doing.SCRUB ? -4 : 4) * push);
                bend = (doing == Doing.SCRUB ? 0.5f : 0.3f) + 0.06f * push;
                nod = 0.3f;
                set(footR, -4.5f, 3, -5);
                set(footL, 4, 3, 5);
            }
            case PUSH, HAUL -> {
                walk(step, pace);
                set(right, -7, 34, 13);
                set(left, 7, 34, 13);
                bend = 0.35f;
            }
            case CRANK -> {
                float a = t * 3.4f;
                set(right, -4, 34 + 6 * sin(a), 12 + 5 * cos(a));
                set(left, 4, 34 + 6 * sin(a), 12 + 5 * cos(a));
                bend = 0.2f - 0.08f * sin(a);
                set(footR, -4.5f, 3, -4);
                set(footL, 4, 3, 5);
            }
            case WIND, UNWIND -> {
                // Both hands go round with the handle: see Machines.Windlass.
                double a = (doing == Doing.WIND ? 1 : -1) * WINDS * t;
                float up = 6.4f * sin(a);
                float on = 6.4f * cos(a);
                set(right, -3.4f, 40 + up, 12 + on);
                set(left, 3.4f, 40 + up, 12 + on);
                bend = 0.12f - 0.012f * up + 0.01f * on;
                nod = 0.15f;
                set(footR, -4.5f, 3, -4);
                set(footL, 4, 3, 4);
            }
            case TIP -> {
                // Lifted over the edge, and let run out.
                float out = ease(t / 0.8f);
                set(right, -2, 27 + 8 * out, 12 + 2 * out);
                set(left, 2.5f, 25 + 5 * out, 14);
                bend = 0.25f + 0.2f * out;
                nod = 0.3f;
            }
            case CLEAVE -> {
                // Short strokes, straight down on the block; the other hand holds what is cut.
                float p = t * 0.8f % 1;
                float up = p < 0.6f ? ease(p / 0.6f) : 1 - ease((p - 0.6f) / 0.12f);
                set(right, -3.5f, 33 + 14 * up, 15 - 5 * up);
                set(left, 5.5f, 33.5f, 15);
                bend = 0.34f - 0.12f * up;
                nod = 0.3f;
                set(footR, -4.5f, 3, -3);
                set(footL, 4, 3, 3);
            }
            case SWEEP, HOE -> {
                float s = sin(t * (doing == Doing.HOE ? 2 : 2.8));
                if (doing == Doing.HOE) {
                    float up = Math.max(0, s);
                    set(right, -2, 38 + 12 * up, 9 - 3 * up);
                    set(left, 3, 29 + 9 * up, 14);
                    bend = 0.32f - 0.22f * up;
                } else {
                    set(right, -2 + s, 39, 7);
                    set(left, 3 + 5 * s, 28, 12);
                    twist = 0.16f * s;
                    bend = 0.14f;
                }
                nod = 0.25f;
            }
            case PICK -> {
                float up = ease(0.5f + 0.5f * sin(t * 2.4));
                set(right, -3, 38 + 16 * up, 8);
                set(left, 3, 27 + 12 * up, 13 - 4 * up);
                bend = 0.4f - 0.35f * up;
            }
            case CHOP -> {
                // From over the right shoulder into the trunk, and a moment to get it out again.
                float p = t * 0.55f % 1;
                float up = p < 0.62f ? ease(p / 0.62f) : 1 - ease((p - 0.62f) / 0.1f);
                set(right, 1 - 9 * up, 31 + 14 * up, 14 - 10 * up);
                set(left, 4 - 6 * up, 28 + 8 * up, 8 - 1 * up);
                bend = 0.3f - 0.25f * up;
                twist = -0.3f * up;
                nod = 0.1f;
                set(footR, -5, 3, -5);
                set(footL, 5, 3, 5);
            }
            case SAW_OVER, SAW_UNDER -> {
                // The two of them have the same saw between them: see Machines.PitSaw.
                float up = STROKE * sin(t * SAWING);
                boolean over = doing == Doing.SAW_OVER;
                float high = (over ? OVER : UNDER) + up;
                set(right, -3.4f, high, over ? 12 : 9);
                set(left, 3.4f, high, over ? 12 : 9);
                nod = over ? 0.45f : -0.3f;
                set(footR, -5, 3, over ? 0 : -4);
                set(footL, 5, 3, over ? 0 : 3);
            }
            case SOW -> {
                // A handful out of the basket, and wide over the furrows.
                float p = t * 0.5f % 1;
                float out = p < 0.35f ? 0 : p < 0.7f ? ease((p - 0.35f) / 0.35f) : 1 - ease((p - 0.7f) / 0.3f);
                set(right, -2 - 11 * out, 33 + 6 * sin(out * Math.PI), 9 + 4 * sin(out * Math.PI));
                set(left, 6, 31, 9);
                twist = 0.2f - 0.45f * out;
                nod = 0.2f;
            }
            case REAP -> {
                // Bent low, a handful of stalks in one hand, the other draws the blade through them.
                float s = sin(t * 2.2);
                set(right, -5 + 5 * s, 17 + s, 13 - 2 * s);
                set(left, 4, 20, 14);
                bend = 0.85f + 0.05f * s;
                drop = 5;
                twist = 0.12f * s;
                nod = -0.1f;
                set(footR, -4.5f, 3, -5);
                set(footL, 4.5f, 3, 6);
            }
            case THRESH -> {
                float p = t * 0.6f % 1;
                float up = p < 0.6f ? ease(p / 0.6f) : 1 - ease((p - 0.6f) / 0.12f);
                set(right, -3 - 2 * up, 34 + 17 * up, 12 - 7 * up);
                set(left, 3 + up, 27 + 12 * up, 10 - 2 * up);
                bend = 0.35f - 0.3f * up;
                nod = 0.2f;
                set(footR, -4.5f, 3, -5);
                set(footL, 4.5f, 3, 5);
            }
            case AIM -> {
                // Still, half crouched; then up, drawn, held, and let go.
                float p = t % 9;
                float up = p < 4 ? 0 : p < 5 ? ease(p - 4) : p < 7.6f ? 1 : 1 - ease((p - 7.6f) / 1.2f);
                float draw = p < 4.6f ? 0 : p < 5.8f ? ease((p - 4.6f) / 1.2f) : p < 7 ? 1 : 0;
                set(left, 6 - 3 * up, 32 + 11 * up, 11 + 5 * up);
                set(right, 3 - 6 * draw - 3 * (1 - up), 32 + 11 * up, 11 - 8 * draw);
                drop = 5 * (1 - up) + 1;
                bend = 0.3f * (1 - up);
                twist = -0.5f * up;
                look = 0.45f * up + (1 - up) * 0.5f * sin(t * 0.8);
                set(footR, -4.5f, 3, -6);
                set(footL, 4.5f, 3, 6);
            }
            case FISH -> {
                float jig = 0.8f * sin(t * 1.3) + 0.5f * sin(t * 3.7);
                set(right, -4, 29, 5);
                set(left, 1, 34 + jig, 13);
                look = 0.1f * sin(t * 0.4);
                nod = 0.12f;
            }
            case READ, WEIGH, STIR, POUR -> {
                set(left, 5.4f, 34.5f, 10);
                set(right, -5.4f, 34.5f, 10);
                nod = 0.35f;
                if (doing == Doing.WEIGH) {
                    set(right, -3.4f + 1.4f * sin(t * 0.9), 36 + 2 * sin(t * 1.4), 12);
                } else if (doing == Doing.STIR) {
                    set(right, -4 + 2.6f * cos(t * 2.6), 33, 12 + 2.6f * sin(t * 2.6));
                    bend = 0.15f;
                } else if (doing == Doing.READ && t % 9 < 1.2f) {
                    float p = t % 9 / 1.2f;
                    set(right, -5 + 9 * p, 36 + 3 * sin(p * Math.PI), 12);
                }
            }
            case DRINK -> {
                stand(Doing.STAND, t);
                float up = Math.max(0, sin(t * 0.6) * 2 - 1);
                set(right, -6 + 3.6f * up, 33 + 13 * up, 9 - 1.6f * up);
                nod = -0.2f * up;
            }
            case LIFT, PLACE -> {
                float down = Math.abs(sin(t * 2.62));
                bend = 0.2f + 0.7f * down;
                drop = 4 * down;
                set(left, 6, 32 - 12 * down, 11);
                set(right, -6, 32 - 12 * down, 11);
                nod = -0.2f * down;
            }
            default -> stand(Doing.STAND, t);
        }
    }

    private static float ease(float t) {
        t = Math.clamp(t, 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    /** Hands where a load needs them, whatever the feet do. */
    private void carry(Look.Held held, Doing doing, float t) {
        switch (held) {
            case CRATE, CHEST, BASKET, LOAF, TRAY, FIND, CATCH, MEAT, HIDE, STONE, CASE, KEG, CLOTH -> {
                if (doing == Doing.LIFT || doing == Doing.PLACE || doing == Doing.SOW) {
                    return; // the hands go down with it
                }
                float up = held == Look.Held.TRAY ? 35 : held == Look.Held.FIND ? 33.5f : held == Look.Held.BASKET ? 31 : 30.5f;
                float out = held == Look.Held.FIND ? 2.4f : 7;
                set(left, out, up, 10.6f);
                set(right, -out, up, 10.6f);
                if (held == Look.Held.CRATE || held == Look.Held.CHEST || held == Look.Held.STONE || held == Look.Held.CASE || held == Look.Held.KEG) {
                    bend -= 0.07f;
                }
            }
            case BOOK -> {
                set(left, 5.4f, 34.5f, 11);
                if (doing == Doing.WALK) {
                    set(right, -5.4f, 34.5f, 11);
                }
            }
            case SACK, BOARDS, LOG, FLOUR, BARS -> {
                set(right, -7, 44, 7.6f);
                bend += 0.12f;
            }
            case SHEAF -> {
                set(right, -5.6f, 36, 7);
                set(left, -2, 41, 7);
            }
            case GAME -> {
                set(right, -3.4f, 40, 6.4f);
                set(left, 3.4f, 40, 6.4f);
                bend += 0.16f;
                nod -= 0.1f;
            }
            case NET -> set(right, -8.4f, 41, 4);
            case PACK -> {
                set(left, 4.6f, 38, 5.6f);
                set(right, -4.6f, 38, 5.6f);
                bend += 0.2f;
                nod -= 0.12f;
            }
            case YOKE, PAILS -> {
                set(left, 13, 43.4f, 0);
                set(right, -13, 43.4f, 0);
            }
            case STAFF, SPEAR -> {
                if (doing == Doing.WALK || doing == Doing.STAND || doing == Doing.LISTEN || doing == Doing.LOOK_OUT) {
                    set(left, 10, 33, 8 + left[2] * 0.2f);
                }
            }
            case FISH, LEDGER -> set(left, 6.6f, 33, 9);
            case MUG -> {
                if (doing != Doing.DRINK && doing != Doing.SIT_EAT) {
                    set(right, -7, 33, 9);
                }
            }
            case BROOM, HOE, PICK, PADDLE, AXE, FLAIL -> {
                if (doing == Doing.WALK || doing == Doing.STAND || doing == Doing.LISTEN || doing == Doing.TALK) {
                    set(right, -8, 41, 4);
                    set(left, -5.6f, 30, 7);
                }
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ the joints

    private void solve(Look l, float x, float y, float z, float yaw) {
        Affine root = at[HIPS].stand(x, y, z, yaw, Look.UNIT * l.tall);
        root.move(0, 28 - drop, 0);
        if (fallen > 0) {
            // Over backwards, down to lie on the ground.
            root.move(0, -(24 - drop) * fallen, 0).pitch(-fallen * 1.5f);
        }
        Affine waist = at[WAIST].set(root).move(0, 2, 0).turn(twist).roll(lean).pitch(bend);
        boolean sits = drop > seated * 0.55f;
        at[SKIRT].set(root);
        at[SEAT].set(root);
        (sits ? at[SKIRT] : at[SEAT]).hide();
        at[NECK].set(waist).move(0, 15.5f, 0.4f).turn(Math.clamp(look, -1.1f, 1.1f)).pitch(nod - bend * 0.5f);
        float w = l.wide;
        // The hands' places are for an upright chest; they go with it when it bends.
        limb(waist, SHOULDER_L, ELBOW_L, 6.8f * w, 13, 0, 8.6f * w, 4, 0.4f, 9.2f * w, -4.4f, 1.6f, left[0], left[1] - 30, left[2], 0.5f, -0.3f, -1);
        limb(waist, SHOULDER_R, ELBOW_R, -6.8f * w, 13, 0, -8.6f * w, 4, 0.4f, -9.2f * w, -4.4f, 1.6f, right[0], right[1] - 30, right[2], -0.5f, -0.3f, -1);
        limb(root, HIP_L, KNEE_L, 3.1f, -1, 0, 3.4f, -13, 0.6f, 3.5f, -25, 0, footL[0], footL[1] - 28 + drop, footL[2], 0.1f, 0, 1);
        limb(root, HIP_R, KNEE_R, -3.1f, -1, 0, -3.4f, -13, 0.6f, -3.5f, -25, 0, footR[0], footR[1] - 28 + drop, footR[2], -0.1f, 0, 1);
        at[LAP_L].set(at[HIP_L]);
        at[SHIN_L].set(at[KNEE_L]);
        at[LAP_R].set(at[HIP_R]);
        at[SHIN_R].set(at[KNEE_R]);
        for (int j = LAP_L; j <= SHIN_R && !sits; j++) {
            at[j].hide();
        }
        at[Look.PACK].set(waist);
        at[Look.CALF_L].set(at[KNEE_L]);
        at[Look.CALF_R].set(at[KNEE_R]);
        for (int j = Look.PACK; j <= Look.CALF_R && sits; j++) {
            at[j].hide();
        }
    }

    /**
     * Two bones from a socket to a place, bending towards a side. All points are in the space of {@code on}.
     *
     * @param sx the socket at rest; e the middle joint at rest; h the end at rest; t where the end should be
     */
    private void limb(Affine on, int upper, int lower, float sx, float sy, float sz, float ex, float ey, float ez, float hx, float hy, float hz,
                      float tx, float ty, float tz, float px, float py, float pz) {
        float a = length(ex - sx, ey - sy, ez - sz);
        float b = length(hx - ex, hy - ey, hz - ez);
        float dx = tx - sx;
        float dy = ty - sy;
        float dz = tz - sz;
        float d = length(dx, dy, dz);
        float reach = Math.clamp(d, Math.abs(a - b) + 0.5f, a + b - 0.05f);
        dx /= d;
        dy /= d;
        dz /= d;
        float along = (a * a - b * b + reach * reach) / (2 * reach);
        float out = (float) Math.sqrt(Math.max(0, a * a - along * along));
        // The side it bends to, square to the way to the hand.
        float dot = px * dx + py * dy + pz * dz;
        px -= dot * dx;
        py -= dot * dy;
        pz -= dot * dz;
        float n = Math.max(1e-4f, length(px, py, pz));
        float mx = sx + dx * along + px / n * out;
        float my = sy + dy * along + py / n * out;
        float mz = sz + dz * along + pz / n * out;
        float kx = sx + dx * reach;
        float ky = sy + dy * reach;
        float kz = sz + dz * reach;
        at[upper].set(on).move(sx, sy, sz).swing((ex - sx) / a, (ey - sy) / a, (ez - sz) / a, (mx - sx) / a, (my - sy) / a, (mz - sz) / a);
        at[lower].set(on).move(mx, my, mz).swing((hx - ex) / b, (hy - ey) / b, (hz - ez) / b, (kx - mx) / b, (ky - my) / b, (kz - mz) / b);
    }

    private static float length(float x, float y, float z) {
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    /** Shows what is held and nothing else. */
    private void hold(Look l, Look.Held held) {
        for (int i = 0; i < l.holds.length; i++) {
            Look.Held h = l.holds[i];
            Affine a = at[JOINTS + i];
            // Tongs go with the hammer.
            boolean shown = h == held || held == Look.Held.HAMMER && h == Look.Held.TONGS || held == Look.Held.LEDGER && h == Look.Held.QUILL;
            if (!shown) {
                a.set(at[WAIST]).hide();
            } else if (h.on >= 0) {
                a.set(at[h.on]);
            } else {
                float dx = right[0] - left[0];
                float dy = right[1] - left[1];
                float dz = right[2] - left[2];
                float n = Math.max(1e-3f, length(dx, dy, dz));
                if (h == Look.Held.ROD) {
                    n = -n;
                }
                a.set(at[WAIST]).move(right[0], right[1] - 30, right[2]).swing(0, 1, 0, dx / n, dy / n, dz / n);
            }
        }
    }
}
