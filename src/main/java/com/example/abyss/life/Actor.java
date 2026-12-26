package com.example.abyss.life;

import com.example.abyss.world.gen.places.Place;

import static com.example.abyss.life.Look.ELBOW_L;
import static com.example.abyss.life.Look.ELBOW_R;
import static com.example.abyss.life.Look.FOOT_L;
import static com.example.abyss.life.Look.FOOT_R;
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
final class Actor extends Pose {

    /** What there is to do. */
    enum Doing {
        WALK, STAND, TALK, LISTEN, LEAN, SIT, SIT_EAT, HAMMER, SAW, PUSH, SWEEP, HOE, KNEAD, SCRUB, FISH, WRITE, READ, WEIGH, STIR, LIFT, PLACE,
        CRANK, PLANE, MEND, HAUL, DRINK, PRAY, PLAY, WAVE, PICK, POUR, LOOK_OUT,
        CHOP, SAW_OVER, SAW_UNDER,
        SOW, REAP, THRESH, AIM, SIT_FISH,
        WIND, UNWIND, TIP, CLEAVE,
        NAIL, SCRAPE, MILK, HAUL_IN, PUMP,
        /** Stands with something to be seen, and keeps an eye on who is about. */
        SHOW,
        /** Holds up a pole with a flame on it. */
        LIGHT,
        /** Sits asleep, their chin on their chest. */
        DOZE,
        /** Stands with what is in their hand held up before them, for somebody to see. */
        HOLDS_UP,
        /** Lies in their bed: which way they look is where their feet are. */
        SLEEP;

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
            return this == SIT || this == SIT_EAT || this == DOZE || this == WRITE || this == MEND || this == SIT_FISH;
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
    private final Cloth cloth = new Cloth();
    /** How far they are on a seat, 0 to 1; and whether there is ground under them. */
    private float seat;
    private boolean grounded = true;
    /** Where the cloth of whoever is posed next was {@code dt} seconds ago, if somebody keeps that. */
    private Cloth.Was hung;
    private float dt;
    private float far;
    /** How far down the hips are when they rest on a seat. */
    private float seated;
    private float tall = 1;
    /** Whether they are at something, now or a moment ago, that they may be so low down for that what grows out of their calves is in the way, and a pack is off. */
    private boolean settles;
    /** They only squat or kneel for a moment, and have on their back what they had. */
    private boolean squats;
    /** What the ground they are on is to their joints, lying over or not; and how their hips and chest are turned against it, in units. */
    private final Affine body = new Affine();
    private final Affine turned = new Affine();
    private final float[] spot = new float[3];

    Actor() {
        for (int i = 0; i < at.length; i++) {
            at[i] = i == SKIRT ? cloth : new Affine();
        }
    }

    /** The same of what they were at before, while they change over; and room for mixing. */
    private final float[] was = new float[SIZE];
    private final float[] flat = new float[SIZE];

    /**
     * Works out every joint's matrix into {@link #at}.
     *
     * @param look how they are built
     * @param x    the feet, from the camera
     * @param m    what they are at
     * @param head how far the head is turned to the left on top of the work, radians
     */
    void pose(Look look, float x, float y, float z, Timeline.Moment m, float head) {
        pose(look, x, y, z, m, head, null, 0);
    }

    /** Has the cloth of whoever is posed next come after them, from where it was. */
    void follows(Cloth.Was was, float dt, float far) {
        hung = was;
        this.dt = dt;
        this.far = far;
    }

    /** The same for somebody who was off their day until just now: what is left of how they moved then goes with it. */
    void pose(Look look, float x, float y, float z, Timeline.Moment m, float head, Motion before, float dt) {
        holds(look, m, head);
        if (before != null) {
            before.ease(this, m.doing.ordinal(), dt);
        }
        float down = m.doing == Doing.SLEEP ? m.before == Doing.SLEEP ? 1 : m.into : m.before == Doing.SLEEP && m.into < 1 ? 1 - m.into : 0;
        if (down == 0) {
            solve(look, x, y, z, (float) m.yaw);
            hold(look, m.held);
            return;
        }
        boolean side = sideways(look);
        fallen = ease(down);
        solve(look, x, y + (side ? 1.8f * Look.UNIT * look.tall * fallen : 0), z, (float) m.yaw);
        if (side) {
            roll(look, (nature(look, 2) < 0.5f ? 1 : -1) * 1.45f * ease(down * 2 - 1));
        }
        fallen = 0;
        hold(look, down < 0.5f ? m.held : null);
    }

    /** How somebody holds themselves at a moment of their day, before the joints are worked out. */
    void holds(Look look, Timeline.Moment m, float head) {
        settles = squats = false;
        float sat = 0;
        if (m.into < 1) {
            want(look, m, m.before, m.beforeSince, m.beforeStep, m.beforePace);
            read(was);
            arms(was);
            sat = seat;
        }
        want(look, m, m.doing, m.since, m.step, m.pace);
        if (m.into < 1) {
            over(m.into);
            seat = mix(sat, seat, ease(m.into));
        }
        this.look += head;
    }

    /** Mixes in what they were at before. The feet go one after the other, and are lifted on the way. */
    private void over(float into) {
        read(flat);
        arms(flat);
        for (int i = 0; i < SIZE; i++) {
            int f = foot(i);
            float k = f < 0 ? into : steps(into, f);
            flat[i] = was[i] + (flat[i] - was[i]) * k;
        }
        for (int f = 0; f < 2; f++) {
            float k = steps(into, f);
            float[] to = f == 0 ? footL : footR;
            float far = length(to[0] - was[FEET + 3 * f], 0, to[2] - was[FEET + 3 * f + 2]);
            flat[FEET + 3 * f + 1] += 4 * k * (1 - k) * Math.min(3, far * 0.35f);
        }
        hands(flat);
        write(flat);
        if (drop < 9) {
            reach(1, 1);
        }
    }

    /** How far the one foot is by then, and the other, which follows it. */
    private static float steps(float into, int foot) {
        return ease(foot == 0 ? into * 1.7f : into * 1.7f - 0.7f);
    }

    private final float[] blade = new float[Swing.SIZE];
    /** Which way over they fall: to their left from backwards, radians. */
    private float fallsTo;

    /** How long an arm is that isn't quite straight, from the shoulder to the fist, in units; and how near to the shoulder a fist is that still does something. */
    private static final float ARM = 18.6f;
    private static final float NEAR = 9;
    /** How far they go for something at most, or back from it, in units. */
    private static final float LUNGE = 31;
    private static final float FAR_LUNGE = 36;
    private static final float BACKS = 7;

    private final float[] before = new float[SIZE];
    private final float[] want = new float[6];
    private final Affine aims = new Affine();

    /**
     * A blow is meant for a spot, and there it is seen to land. How somebody swings is the same wherever that is; what is still missing from there to the spot at
     * the moment they hit it they go for it: as far as the arm goes with the hand, and beyond that with a step, or down on their knees. That is worked out here from
     * where the end of what they hold would be, and {@link #goes} has them do it by and by.
     */
    private void meets(Look l, Stance s, Stance.Way way) {
        Swing w = s.swing;
        if (w.over()) {
            return; // what they did for it they undo
        }
        if (!s.meets) {
            float k = (float) Math.exp(-14 * s.dt);
            for (int i = 0; i < 6; i++) {
                s.goes[i] *= k;
            }
            return;
        }
        read(before);
        java.util.Arrays.fill(want, 0);
        float u = Look.UNIT * l.tall;
        float n = 1 / (u * u);
        float[] part = Steel.strikes(s.hand, w.with(), w, w.bounced());
        boolean flail = w.with().roundabout() && !w.stabs();
        for (int i = 0; i < 7; i++) {
            write(before);
            w.contact(blade);
            swings(s, way, blade);
            goes(s, way, want, 1);
            solve(l, 0, 0, 0, s.yaw);
            hand(l, fist, w.leftly());
            aims.stand(0, 0, 0, s.yaw, 1).pitch(-s.aims);
            // Where the hand has to be for what it holds to be on the spot.
            float[] d = along(blade[Swing.BLADE], blade[Swing.BLADE + 1], blade[Swing.BLADE + 2]);
            float x = s.spot[0];
            float y = s.spot[1];
            float z = s.spot[2];
            if (flail) {
                float[] e = w.loose();
                e = along(e[0], e[1], e[2]);
                x -= e[0] * Wield.LOOSE * u;
                y -= e[1] * Wield.LOOSE * u;
                z -= e[2] * Wield.LOOSE * u;
                part = new float[]{Wield.TIED + 6, Wield.TIED + 6, Wield.TIED + 6};
            } else if (w.shoves()) {
                x += body.ax * blade[Swing.HAND];
                y += body.ay * blade[Swing.HAND];
                z += body.az * blade[Swing.HAND]; // one hand on either side of it
            }
            Affine from = at[w.leftly() ? SHOULDER_L : SHOULDER_R];
            float best = Float.MAX_VALUE;
            float bx = 0;
            float by = 0;
            float bz = 0;
            float hx = 0;
            float hy = 0;
            float hz = 0;
            for (int k = 0; k < 5; k++) {
                float on = k == 0 ? part[1] : k == 1 ? (part[1] + part[2]) / 2 : k == 2 ? part[2] : k == 3 ? (part[1] + part[0]) / 2 : part[0];
                float px = x - d[0] * on * u;
                float py = y - d[1] * on * u;
                float pz = z - d[2] * on * u;
                float far = length(px - from.x, py - from.y, pz - from.z) / u;
                float miss = far > ARM ? 1 - ARM / far : far < NEAR ? 1 - NEAR / Math.max(1, far) : 0;
                if (Math.abs(miss) * far < best - 0.3f) {
                    best = Math.abs(miss) * far;
                    bx = (px - from.x) * miss;
                    by = (py - from.y) * miss;
                    bz = (pz - from.z) * miss;
                    hx = px - fist.x;
                    hy = py - fist.y;
                    hz = pz - fist.z;
                }
            }
            float left = Math.clamp(want[3] + (body.ax * bx + body.ay * by + body.az * bz) * n, -9, 9) - want[3];
            float down = Math.clamp(want[4] - (body.bx * bx + body.by * by + body.bz * bz) * n, -3, 14) - want[4];
            float on = Math.clamp(want[5] + (body.cx * bx + body.cy * by + body.cz * bz) * n, -BACKS, w.heavy() ? FAR_LUNGE : LUNGE) - want[5];
            want[3] += left;
            want[4] += down;
            want[5] += on;
            // The rest the hand does, as the chest has it.
            hx -= body.ax * left - body.bx * down + body.cx * on;
            hy -= body.ay * left - body.by * down + body.cy * on;
            hz -= body.az * left - body.bz * down + body.cz * on;
            Affine chest = at[WAIST];
            float[] hand = w.leftly() ? this.left : right;
            float side = (w.leftly() ? 6.8f : -6.8f) * l.wide;
            float tx = hand[0] + (chest.ax * hx + chest.ay * hy + chest.az * hz) * n - side;
            float ty = hand[1] + (chest.bx * hx + chest.by * hy + chest.bz * hz) * n - 43;
            float tz = hand[2] + (chest.cx * hx + chest.cy * hy + chest.cz * hz) * n;
            float most = Math.min(1, 17.7f / Math.max(1, length(tx, ty, tz)));
            want[0] += tx * most + side - hand[0];
            want[1] += ty * most + 43 - hand[1];
            want[2] += tz * most - hand[2];
        }
        write(before);
        // Whoever they go for moves; but when it lands it is there.
        s.swing.pose(s.alpha, blade);
        float k = s.dt <= 0 || !w.coming() || w.stands() || blade[Swing.INTO] < 0.06f ? 1 : 1 - (float) Math.exp(-30 * s.dt);
        for (int i = 0; i < 6; i++) {
            s.goes[i] += (want[i] - s.goes[i]) * k;
        }
    }

    /** What is so far to the left, up and ahead of where they aim. */
    private float[] along(float x, float y, float z) {
        return new float[]{aims.ax * x + aims.bx * y + aims.cx * z, aims.ay * x + aims.by * y + aims.cy * z, aims.az * x + aims.bz * y + aims.cz * z};
    }

    /** They go for what they hit, {@code k} of the way: with the hand, and with all of them. */
    private void goes(Stance s, Stance.Way way, float[] go, float k) {
        if (k <= 0) {
            return;
        }
        float[] hand = s.swing.leftly() ? left : right;
        float[] other = s.swing.leftly() ? right : left;
        for (int i = 0; i < 3; i++) {
            hand[i] += go[i] * k;
            if (s.swing.shoves()) {
                other[i] += go[i] * k;
            }
        }
        float on = go[5] * k;
        swayX += go[3] * k;
        if (way != Stance.Way.FOOT) {
            ahead += on;
            return;
        }
        drop += go[4] * k;
        if (s.motion.goes()) {
            ahead += on; // in their stride
            return;
        }
        // The one foot goes with them, and if it is far the other one comes after.
        swayZ += on;
        float step = Math.max(0, on);
        float trails = Math.max(0, step - 6);
        float lifts = 4 * k * (1 - k);
        footL[2] += 1.12f * step;
        footL[1] += lifts * Math.min(2.5f, 0.2f * step);
        footR[2] += 0.9f * trails;
        footR[1] += lifts * Math.min(1.5f, 0.1f * trails) + Math.min(1.6f, 0.2f * step);
        toeR += Math.min(0.45f, 0.05f * step);
        footL[0] += 0.7f * go[3] * k;
        footR[0] += 0.4f * go[3] * k;
        reach(1, 1);
    }

    /** What is more than {@code from} comes to less and less more, and never to more than {@code more}. */
    private static float levels(float v, float from, float more) {
        return v <= from ? v : from + more * (1 - (float) Math.exp(-(v - from) / more));
    }

    /** How far down the hips of somebody are who kneels on one knee, and how far down they go at the most. */
    private static final float KNEELS = 12.5f;
    private static final float LOWEST = 13.5f;

    /** How much of them is at something that takes their back and both feet, 0 to 1: nobody does that doubled up. */
    private float works(Stance s) {
        float k = s.draws >= 0 ? Math.min(1, s.draws * 4 + 0.35f) : 0;
        if (s.brace != null) {
            k = Math.max(k, ease(s.brace.how));
        }
        if (s.effort != null) {
            k = Math.max(k, s.effort.works());
        }
        if (s.swing != null && s.swing.on()) {
            s.swing.pose(s.alpha, blade);
            k = Math.max(k, blade[Swing.SHARE]);
        }
        return k;
    }

    /** Down on bent knees, their weight over their feet and their eyes ahead; and to strike or throw something from there they straighten their back and go down on one knee. */
    private void crouches(Stance s, Stance.Way way, float low, float works) {
        drop += mix(11.5f, KNEELS, works) * low;
        bend += mix(0.72f, 0.1f, works) * low;
        nod -= mix(0.5f, 0.06f, works) * low;
        swayZ -= mix(4.5f, 1, works) * low;
        toward(left, 7.5f, 33, 9, 0.6f * low * (1 - works));
        toward(right, -7.5f, 33, 9, 0.6f * low * (1 - works));
        squats = way == Stance.Way.FOOT && low > 0.5f && !settles;
        settles |= squats;
        if (way == Stance.Way.FOOT && !s.motion.goes()) {
            float k = low * works;
            boolean braced = s.brace != null && s.brace.how > 0; // their feet are where they have to be
            if (!braced) {
                toward(footL, 5, footL[1], 7.5f, k);
                toward(footR, -5.2f, 4, -13, k);
            }
            float[] behind = braced && s.leftly ? footL : footR;
            behind[1] += k;
            if (behind == footR) {
                toeR = mix(toeR, 0.85f, k);
            } else {
                toeL = mix(toeL, 0.85f, k);
            }
        }
    }

    /**
     * With nothing under them the one half of a body can only go one way if the other half goes the other: they fold and unfold about their hips, and wring themselves round.
     *
     * @param bends  how much further they bend forward for what they do, and {@code turns} how much further their chest is turned to the right
     */
    private void counters(Stance s, float bends, float turns) {
        float k = s.swing != null && s.swing.on() && s.swing.leaping() ? 0 : s.effort == null ? 1 : 1 - s.effort.of(Effort.Does.YANKED);
        float folds = Math.clamp(bends, -0.6f, 0.9f) * k;
        float wrings = Math.clamp(turns, -1.1f, 1.1f) * k;
        float ahead = Math.max(0, folds);
        float behind = Math.max(0, -folds);
        // Forward and up when they come down on something; and trailing, heels up, when they lean back for it.
        for (int side = 1; side >= -1; side -= 2) {
            float[] f = side > 0 ? footL : footR;
            f[2] += 11 * ahead - 15 * behind;
            f[1] += 5 * ahead + 8 * behind;
            f[2] -= side * 6 * wrings; // and the legs go apart as they are wrung
        }
        hipTurn -= 0.4f * wrings;
        twist += 0.4f * wrings;
        toeL += 0.5f * behind;
        toeR += 0.5f * behind;
    }

    /** With all of their body, from the feet up. */
    private void swings(Stance s, Stance.Way way, float[] blade) {
        float k = blade[Swing.SHARE];
        boolean foot = way == Stance.Way.FOOT;
        // Aimed low they go for it with their back and their knees, and not with the arm alone.
        float low = -s.aims;
        float[] hand = s.swing.leftly() ? left : right;
        float[] other = s.swing.leftly() ? right : left;
        // A fist goes straight at who is meant, however far they lean after it.
        float level = s.swing.straight() ? Math.max(0, blade[Swing.HAND + 2] * sin(blade[Swing.BEND]) + 0.7f * blade[Swing.DROP]) : 0;
        if (s.swing.straight() && foot) {
            // And whichever way their hips turn under it.
            float c = cos(blade[Swing.HIPS] * k);
            float n = sin(blade[Swing.HIPS] * k);
            float x = blade[Swing.HAND];
            float z = blade[Swing.HAND + 2];
            blade[Swing.HAND] = x * c - z * n;
            blade[Swing.HAND + 2] = z * c + x * n;
        }
        toward(hand, blade[Swing.HAND], blade[Swing.HAND + 1] + level - 9 * low, blade[Swing.HAND + 2] - 1.5f * Math.abs(low), k);
        if (!(s.swing.leftly() ? s.rightHeld : s.leftHeld)) {
            toward(other, blade[Swing.OTHER], blade[Swing.OTHER + 1], blade[Swing.OTHER + 2], 0.85f * k);
        }
        twist += (blade[Swing.TWIST] - twist) * k;
        bend += (blade[Swing.BEND] * (1 - 0.45f * s.low) + 0.45f * Math.max(0, low)) * k; // on one knee there isn't so far to go
        lean += blade[Swing.LEAN] * k;
        nod -= 0.5f * blade[Swing.BEND] * k;
        look -= 0.8f * blade[Swing.TWIST] * k; // the eyes stay on it
        if (foot) {
            hipTurn += blade[Swing.HIPS] * k;
            look -= 0.8f * blade[Swing.HIPS] * k;
            float still = s.motion.goes() ? 0.35f : 1;
            swayZ += blade[Swing.AHEAD] * k * still;
            drop += (blade[Swing.DROP] + 5 * Math.max(0, low)) * k;
            if (!s.motion.goes()) {
                float step = blade[Swing.STEP] / 7.5f;
                footL[2] += blade[Swing.STEP] * k;
                footL[1] += 2.2f * sin(Math.PI * Math.clamp(step, 0f, 1f)) * k;
                footR[2] -= 3 * k * step;
                reach(1, 1);
            }
        }
    }

    /** What the rest of them does while The Downstroke takes them up and brings them down: {@link Swing#flight}. */
    private void leaps(Stance s, Stance.Way way, float fly, float k) {
        if (fly <= 0) {
            return;
        }
        if (fly < 3) {
            settles = false;
            float up = ramp(fly, 0, 0.45f);
            float top = ramp(fly, 0.55f, 1);
            float down = ramp(fly, 1, 1.5f);
            float lands = ramp(fly, 1.62f, 2);
            // The one knee goes up and the other leg pushes off; at the top both heels are drawn in behind them, and they bend like a bow; then all of it goes after what they hold.
            toward(footL, 4, mix(mix(14, 12, top), 11, down), mix(mix(8, -6, top), -11, down), up * (1 - lands));
            toward(footR, -4, mix(mix(1.5f, 10, top), 15, down), mix(mix(-7, -11, top), -16, down), up * (1 - lands));
            toward(footL, 5.4f, 2.5f, 10, lands);
            toward(footR, -5.6f, 5, -9, lands);
            freeL = freeR = 1 - lands;
            toeL = toeR = 0.7f * (1 - lands);
            tip += (-0.16f * up - 0.14f * top + 0.86f * down - 0.5f * lands) * k;
            hem += (-0.12f * up + 0.35f * top + 0.5f * down) * k;
            pack += 1.2f * down * k;
            reach(1, 1);
            return;
        }
        if (way != Stance.Way.FOOT || s.motion.goes()) {
            return;
        }
        // Down on one knee behind it.
        toward(footL, 5.8f, footL[1], 11, k);
        toward(footR, -6, 3.4f, -11.5f, k);
        toeR = mix(toeR, 0.75f, k);
        drop += 2.5f * k;
        squats |= !settles;
        settles = true;
        reach(1, 1);
    }

    /** They stand sideways behind a bow, that arm out before them, and the other hand comes back to their cheek as they draw it. */
    private void draws(Stance s) {
        float k = Math.min(1, s.draws * 4 + 0.35f);
        twist += (-0.85f - twist) * k;
        look += 0.75f * k;
        bend += (0.04f - bend) * k;
        // It is meant for where they look, whichever way their chest is turned.
        float up = Pose.sin(s.aims);
        toward(left, 8, 44 + 17 * up, 17 * Pose.cos(s.aims), k);
        toward(right, -6, 45 + 4 * up, 6, k);
        if (!s.motion.goes() && s.way == Stance.Way.FOOT) {
            footL[2] += 5 * k;
            footR[2] -= 3 * k;
            drop += 0.8f * k;
        }
    }

    /** Set against what they hold, and what is about to come out of it: {@link Brace}. Where the hands are is seen to in {@link Puppet}, which knows where it points. */
    private void braces(Stance s, Stance.Way way) {
        Brace b = s.brace;
        float k = ease(b.how);
        float side = s.leftly ? -1 : 1; // 1: it is on their right arm
        float full = b.charge;
        float struck = b.struck();
        float flung = b.flung();
        float spent = b.spent();
        float shakes = b.shakes();
        float holds = Math.max(0, 1 - flung - spent);
        // Half sideways behind it, that shoulder first, and the eyes along the arm.
        twist = mix(twist, side * (0.42f * holds - 0.55f * flung + 0.12f * spent), k);
        look -= side * (0.34f * holds - 0.4f * flung) * k;
        bend += (0.2f + 0.14f * full * holds - 0.42f * struck - 0.5f * flung + 0.55f * spent) * k;
        nod += (0.1f * holds * full + 0.35f * spent - 0.25f * flung) * k;
        lean -= side * 0.06f * holds * k;
        lean += 0.016f * shakes * Stance.tremble(s.t, 11);
        look += 0.02f * shakes * Stance.tremble(s.t, 9);
        // Clothes go where the light goes; and then right back.
        hem += k * (b.speaks() ? 0.55f + 0.12f * sin(s.t * 31) : -0.16f * full * holds + 0.05f * full * sin(s.t * 17));
        toward(right, s.leftly ? -8.5f : -7, 36 + 10 * flung, 8, k * (s.leftly ? 0.6f : 0));
        toward(left, s.leftly ? 7 : 9.5f, 33 + 8 * flung, 6, k * (s.leftly ? 0 : 0.6f));
        boolean planted = way == Stance.Way.FOOT && (!s.motion.goes() || b.since >= 0);
        if (!planted) {
            return;
        }
        float wide = 1 + 0.25f * full;
        float[] front = s.leftly ? footR : footL;
        float[] behind = s.leftly ? footL : footR;
        float slides = b.speaks() ? 1.5f * struck : 0;
        toward(front, side * 5.6f, front[1], 9.5f * wide + 2 * slides, k);
        toward(behind, -side * 7.4f, behind[1] + 0.6f, -11.5f * wide - slides, k);
        if (s.leftly) {
            turnL = mix(turnL, 0.75f, k);
            turnR = mix(turnR, -0.1f, k);
        } else {
            turnR = mix(turnR, -0.75f, k);
            turnL = mix(turnL, 0.1f, k);
        }
        drop += (4.2f + 3.4f * full * holds + 2 * struck - 1.5f * flung + 1.5f * spent) * k;
        drop += 0.25f * shakes * Stance.tremble(s.t, 12);
        swayZ += (1.5f + 2 * full * holds - 6 * struck - 3 * flung) * k;
        reach(1, 1);
    }

    /** What a blow just did to them: the part it met goes with it, and the rest follows; and they hold on to what hurts. */
    private void suffers(Stance s) {
        if (s.clutch > 0 && s.clutches != null && s.fallen < 0.2f) {
            switch (s.clutches) {
                case RIGHT_ARM -> {
                    toward(right, -8.4f, 33, 5.5f, s.clutch);
                    toward(left, -5.6f, 35.5f, 8.2f, s.clutch);
                }
                case LEFT_ARM -> {
                    toward(left, 8.4f, 33, 5.5f, s.clutch);
                    toward(right, 5.6f, 35.5f, 8.2f, s.clutch);
                }
                case BODY -> {
                    toward(left, 1.5f, 36, 7, s.clutch);
                    bend += 0.2f * s.clutch;
                }
                case HEAD -> toward(left, 3.5f, 52, 6, s.clutch);
                default -> {
                }
            }
        }
        if (s.limp) {
            float k = Math.min(1, s.fallen * 1.6f);
            toward(this.left, 13.5f, 43, -3, 0.9f * k);
            toward(right, -12.5f, 34, -3, 0.9f * k);
        }
        if (s.jolted == null || s.jolt > 1.2f) {
            return;
        }
        float e = s.joltBy * Math.min(1, s.jolt * 22) * (float) Math.exp(-5.2f * Math.max(0, s.jolt - 0.05f));
        float left = s.joltLeft * e;
        float ahead = s.joltAhead * e;
        swayX += 2.6f * left;
        swayZ += 2.6f * ahead;
        switch (s.jolted) {
            case HEAD -> {
                look += 1.05f * left;
                nod += 0.8f * ahead;
                twist += 0.4f * left;
                bend += 0.2f * ahead;
                lean -= 0.18f * left;
            }
            case BODY -> {
                bend += 0.42f * ahead + 0.16f * e;
                lean -= 0.34f * left;
                twist += 0.4f * left;
                nod += 0.3f * e;
                drop += 2.4f * e;
            }
            case LEFT_ARM -> {
                twist += -0.7f * ahead + 0.3f * left;
                lean -= 0.12f * left;
                toward(this.left, this.left[0] + 7 * left, this.left[1] + 7 * e, this.left[2] + 9 * ahead, 1);
            }
            case RIGHT_ARM -> {
                twist += 0.7f * ahead + 0.3f * left;
                lean -= 0.12f * left;
                toward(right, right[0] + 7 * left, right[1] + 7 * e, right[2] + 9 * ahead, 1);
            }
            case LEFT_LEG, RIGHT_LEG -> {
                float side = s.jolted == com.example.abyss.item.Injuries.Part.LEFT_LEG ? 1 : -1;
                drop += 6.5f * e;
                bend += 0.4f * e;
                lean -= side * 0.26f * e;
                float[] f = side > 0 ? footL : footR;
                f[0] += 3 * left;
                f[2] += 5 * ahead;
            }
        }
        // Nobody is thrown further than their legs are long.
        if (s.fallen == 0 && s.down == 0 && s.way == Stance.Way.FOOT) {
            reach(1, 1);
        }
    }

    /** Down on the ground, a leg out before them: they push themselves away backwards, with their hands and the foot they have. */
    private void sits(Stance s) {
        float k = s.down;
        float push = Math.min(1, s.pace * 3);
        float c = sin(s.step);
        settles |= k > 0.4f;
        boolean leftGone = s.clutches == com.example.abyss.item.Injuries.Part.LEFT_LEG;
        drop = mix(drop, 22.6f, k);
        bend = mix(bend, -0.3f - 0.06f * c * push, k);
        twist = mix(twist, 0.12f * c * push, k);
        nod += 0.35f * k;
        toward(leftGone ? footR : footL, leftGone ? -4.6f : 4.6f, 3 + 1.2f * Math.max(0, c) * push, 17.5f - 3 * c * push, k);
        toward(leftGone ? footL : footR, leftGone ? 5 : -5, 7.5f + sin(s.t * 9) * 0.4f, 21, k);
        // One hand behind them on the ground, the other at the leg.
        toward(leftGone ? right : left, leftGone ? -11.5f : 11.5f, 25, -9 + 2.5f * c * push, k);
        toward(leftGone ? left : right, leftGone ? 5.5f : -5.5f, 30.5f, 12.5f, k);
    }

    /** As {@link #pose}, for somebody who moves by themselves. */
    void free(Look look, float x, float y, float z, Stance s) {
        squats = false;
        squats = s.way == Stance.Way.COWER || s.way == Stance.Way.ROLL;
        settles = squats || s.seat > 0.35f;
        rest(look);
        if (s.doing != null) {
            // Their hands are at it; what the rest of them does goes by what is under their feet.
            work(look, s);
        } else {
            s.motion.move(this, s, Look.UNIT * look.tall);
        }
        Stance.Way way = s.doing != null ? Stance.Way.FOOT : s.motion.way();
        if (way == Stance.Way.YIELD) {
            set(left, 9.5f, 56 + 0.5f * sin(s.t * 6), 4);
            set(right, -9.5f, 56 + 0.5f * sin(s.t * 6 + 1), 4);
            nod = 0.18f;
            bend = 0.05f;
        } else if (way == Stance.Way.COWER) {
            drop = 12;
            bend = 0.7f;
            nod = 0.5f;
            set(left, 4, 49 + 0.6f * sin(s.t * 13), 5);
            set(right, -4, 49 + 0.6f * sin(s.t * 13 + 1), 5);
            set(footR, -4.5f, 3, -4);
            set(footL, 4.5f, 3, 4);
        }
        boolean hangs = way == Stance.Way.CLIMB || way == Stance.Way.OVER || way == Stance.Way.CLING || way == Stance.Way.HANG && s.hauls == null;
        if (s.hauls != null && way == Stance.Way.HANG) {
            // One hand has them, the other is free.
            set(right, -11.5f - 1.2f * sin(s.t * 1.3), 31 + sin(s.t * 1.7), 3.5f + 1.5f * sin(s.t * 1.1));
        }
        Look.Held load = s.hand == null || Things.of(s.hand).grip() != Things.Grip.ARMS ? null : Things.held(s.hand);
        Things.Grip grip = s.hand == null ? null : Things.of(s.hand).grip();
        if (load != null) {
            carry(load, s.motion.goes() ? Doing.WALK : Doing.STAND, s.t);
        } else if (grip != null && !hangs && way != Stance.Way.GLIDE) {
            switch (grip) {
                case HANG -> set(right, -10, 37, 9.5f);
                case PALM -> set(right, -6.4f, 34, 10);
                case HAFT -> {
                    if (s.doing != Doing.HOLDS_UP) {
                        set(right, -9.4f, 30, 8 + (right[2] - 1.6f) * 0.25f);
                    }
                }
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
            toward(right, hx, hy, hz, 1 - after);
            twist -= 0.35f * back - 0.18f * (1 - back) * (1 - after);
            bend += 0.16f * (1 - back) * (1 - after);
        }
        if (s.leftly && load == null && grip != null) {
            // All of that with the other hand.
            for (int k = 0; k < 3; k++) {
                float l = left[k];
                left[k] = k == 0 ? -right[k] : right[k];
                right[k] = k == 0 ? -l : l;
            }
        }
        if (s.draws >= 0) {
            draws(s);
        }
        if (s.brace != null && s.brace.how > 0) {
            braces(s, way);
        }
        if (s.bent > 0 && (way == Stance.Way.FOOT || way == Stance.Way.AIR)) {
            bend += 0.24f * s.bent;
            nod += 0.1f * s.bent;
        }
        boolean upright = way == Stance.Way.FOOT || way == Stance.Way.AIR;
        float low = upright ? s.low : 0;
        float works = low > 0 ? works(s) : 0;
        if (low > 0) {
            crouches(s, way, low, works);
        }
        float bent = bend;
        float turnedBy = twist;
        if (s.swing != null && s.swing.on()) {
            meets(look, s, way);
            s.swing.pose(s.alpha, blade);
            if (s.effort != null) {
                s.effort.holds(blade);
            }
            swings(s, way, blade);
            goes(s, way, s.goes, blade[Swing.INTO]);
            leaps(s, way, s.swing.flight(s.alpha), blade[Swing.SHARE]);
        }
        if (s.effort != null && upright) {
            s.effort.shapes(this, s, way == Stance.Way.FOOT, way == Stance.Way.FOOT && !s.motion.goes());
        }
        if (low > 0 && way == Stance.Way.FOOT) {
            // Whatever they do down there, they don't get up for it, and don't sink into the ground.
            drop = Math.clamp(drop, mix(11.5f, KNEELS, works) * low, mix(Math.max(drop, LOWEST), LOWEST, low));
        }
        if (way == Stance.Way.AIR) {
            counters(s, bend - bent, twist - turnedBy);
        }
        if (s.chest > 0) {
            toward(right, -1, 38, 7, s.chest);
            toward(left, 3, 38, 7, s.chest);
            nod += 0.35f * s.chest;
        }
        if (s.close > 0) {
            toward(right, -3, 46, 11, s.close);
        }
        if (way == Stance.Way.FOOT && s.limpLeft + s.limpRight > 0) {
            // Down and over while that foot bears them: it is on the ground while it goes back.
            float much = s.doing == null && s.motion.goes() ? 1 : 0;
            float l = s.limpLeft * Math.max(0, -cos(s.step)) * much;
            float r = s.limpRight * Math.max(0, cos(s.step)) * much;
            drop += 3.2f * (l + r) + 0.8f * Math.max(s.limpLeft, s.limpRight);
            lean += 0.16f * (r - l) + 0.05f * (s.limpLeft - s.limpRight);
            bend += 0.1f * (l + r);
        }
        if (s.seat > 0 && way == Stance.Way.FOOT) {
            drop += (seated - drop) * s.seat;
            toward(footL, 4, 3, 11.5f, s.seat);
            toward(footR, -4, 3, 11.5f, s.seat);
            toward(left, 5, 29, 9, s.seat);
            toward(right, -5, 29, 9, s.seat);
            // Up off a bench one goes over one's feet first.
            bend += 1.3f * s.seat * (1 - s.seat);
        }
        if (s.reach > 0) {
            toward(left, s.toLeft[0], s.toLeft[1], s.toLeft[2], s.reach);
            toward(right, s.toRight[0], s.toRight[1], s.toRight[2], s.reach);
            this.grip = Math.max(this.grip, s.reach);
        }
        if (load == null && s.leftHeld && !(s.leftly && s.hand != null)) {
            set(left, 1.6f, 36, 6.6f);
        }
        if (load == null && s.rightHeld) {
            set(right, -1.6f, 36, 6.6f);
        }
        if (s.down > 0) {
            sits(s);
        }
        if (s.tends > 0 && s.tended != null) {
            tends(s);
        }
        if (s.shiver > 0.2f && s.tends == 0 && s.down == 0 && way == Stance.Way.FOOT && s.hand == null && s.blow < 0 && s.chest + s.close + s.reach == 0 && s.doing == null && s.seat == 0) {
            // Arms about themselves, and bent over them.
            float hugs = Math.min(1, (s.shiver - 0.2f) * 2.5f) * (s.motion.goes() ? 0.6f : 1);
            if (!s.leftHeld) {
                toward(left, -2.6f, 36.4f, 6.6f, hugs);
            }
            if (!s.rightHeld) {
                toward(right, 2.8f, 34, 7.4f, hugs);
            }
            bend += 0.14f * hugs;
            nod += 0.16f * hugs;
        }
        if (s.wound > 0.3f && s.blow < 0) {
            // Their arms are fast to their sides, and their legs one to the other.
            float fast = Math.min(1, (s.wound - 0.3f) * 2.2f);
            toward(left, 6.2f, 27, 1.2f, fast);
            toward(right, -6.2f, 27, 1.2f, fast);
            toward(footL, 2.1f, 0, 0, fast);
            toward(footR, -2.1f, 0, 0, fast);
        }
        if (s.twists != 0) {
            lean += 0.2f * s.twists;
            bend += 0.1f * Math.abs(s.twists);
            this.look -= 0.35f * s.twists;
        }
        float sinks = drop;
        s.motion.blend(this, s);
        if (way == Stance.Way.FOOT && s.seat == 0 && s.down == 0) {
            // A blow that goes down with a landing goes hardly further down than either: there is ground.
            float lands = ramp(drop - sinks, 0, 3);
            drop = mix(drop, levels(drop, 12, 3.5f), lands);
            bend = s.swing != null && s.swing.on() ? mix(bend, levels(bend, 0.9f, 0.2f), lands) : bend;
        }
        suffers(s);
        if (s.shiver > 0) {
            for (int k = 0; k < 3; k++) {
                left[k] += 0.75f * s.shiver * Stance.tremble(s.t, k);
                right[k] += 0.75f * s.shiver * Stance.tremble(s.t, k + 5);
            }
            this.look += 0.03f * s.shiver * Stance.tremble(s.t, 9);
            lean += 0.012f * s.shiver * Stance.tremble(s.t, 11);
        }
        fallen = Math.max(s.fallen, s.laid * s.laid * (3 - 2 * s.laid) * 0.95f);
        fallsTo = s.over;
        writhes = 0.5f * s.twists * s.laid;
        y += s.slung * fallen;
        over = way == Stance.Way.ROLL && !s.stumbles ? 2 * (float) Math.PI * ease(Math.clamp((s.rolled - 0.06f) / 0.76f, 0f, 1f)) : 0;
        if (s.splat >= 0) {
            y += splat(s.splat);
        } else if (s.crash != null && s.crash.on() && fallen == 0) {
            fallen = s.crash.shapes(this, s.alpha, s.swing != null && s.swing.on() || s.blow >= 0 && s.blow < 1 || s.draws >= 0);
            fallsTo = fallen > 0 ? (float) Math.PI : fallsTo;
            squats |= !settles; // what is on their back stays there
            settles = true;
        }
        seat = Math.max(seat, s.seat);
        grounded = (way == Stance.Way.FOOT || way == Stance.Way.COWER || way == Stance.Way.YIELD) && s.splat < 0;
        follows(s.hung, s.dt, 0);
        solve(look, x, y, z, s.turned());
        grounded = true;
        fallen = over = fallsTo = writhes = 0;
        hold(look, null);
        if (s.headless) {
            at[NECK].hide();
        }
    }

    /**
     * Somebody who fell too far, from the moment they meet the ground: flat on their front, and nothing of them holds. Arms and legs come down after the rest and are thrown
     * up off it once more, all of them leaves the ground by a hand, and then they lie as no living person does.
     *
     * @param t seconds since then
     * @return how much higher than the ground that is, in blocks
     */
    private float splat(float t) {
        fallen = 1;
        fallsTo = (float) Math.PI;
        float lies = 1 - (float) Math.exp(-t * 11);
        // Down with a slap, up, and down for good. The ground is before them.
        float whips = t < 0.05f ? -9 * (1 - t / 0.05f) : -7.5f * sin((float) Math.PI * Math.min(1, (t - 0.05f) / 0.3f));
        set(left, mix(20, 14.5f, lies), mix(47, 53, lies), 1.5f + whips);
        set(right, mix(-20, -17, lies), mix(47, 33, lies), 1.5f + 0.7f * whips);
        elbowL = 1;
        elbowR = 0.2f;
        set(footL, mix(7, 13, lies), mix(11, 13, lies), 1 + 1.3f * whips);
        set(footR, mix(-7, -4.5f, lies), mix(11, 3.2f, lies), 1 + whips);
        kneeL = 1;
        kneeR = 0.3f;
        freeL = freeR = 1;
        toeL = 0.9f;
        toeR = 0.5f;
        turnL = 0.8f * lies;
        drop = tip = bank = rise = ahead = 0;
        bend = -0.24f * (1 - lies) + 0.02f * whips;
        hipPitch = 0;
        hipTurn = 0.3f * lies;
        twist = -0.42f * lies;
        lean = 0.2f * lies;
        look = 1.15f * lies;
        nod = -0.62f * (1 - lies) - 0.12f;
        hem = hemSide = 0;
        float once = Math.clamp((t - 0.04f) / 0.32f, 0, 1);
        float again = Math.clamp((t - 0.36f) / 0.15f, 0, 1);
        return 0.95f * once * (1 - once) + 0.2f * again * (1 - again);
    }

    /** Lays a hand on a part of theirs, the other one if it is an arm; for a leg they bend down. */
    private void tends(Stance s) {
        boolean byLeft = s.tended == com.example.abyss.item.Injuries.Part.RIGHT_ARM || s.rightHeld;
        float[] hand = byLeft ? left : right;
        switch (s.tended) {
            case HEAD -> toward(hand, byLeft ? 4 : -4, 49, 6.4f, s.tends);
            case BODY -> toward(hand, byLeft ? 1.5f : -1.5f, 36, 7.2f, s.tends);
            case LEFT_ARM -> toward(hand, 6.4f, 33, 5, s.tends);
            case RIGHT_ARM -> toward(hand, -6.4f, 33, 5, s.tends);
            case LEFT_LEG, RIGHT_LEG -> {
                toward(hand, s.tended == com.example.abyss.item.Injuries.Part.LEFT_LEG ? 3 : -3, 19, 8.5f, s.tends);
                bend += 0.75f * s.tends;
                drop += 5 * s.tends;
            }
        }
        nod += 0.3f * s.tends;
    }

    /** What somebody off their day does with their hands, standing or on their way. */
    private void work(Look look, Stance s) {
        s.motion.move(this, s, Look.UNIT * look.tall);
        if (s.motion.goes()) {
            return;
        }
        // Their feet stay where they stepped to, unless the work wants them somewhere.
        read(flat);
        style = s.style;
        act(look, s.doing, s.t);
        style = Gait.Style.PLAIN;
        tip = flat[24];
        bank = flat[25];
        rise = flat[26];
        if (s.doing == Doing.STAND || s.doing == Doing.TALK || s.doing == Doing.LISTEN) {
            for (int k = 0; k < 3; k++) {
                footL[k] = flat[FEET + k];
                footR[k] = flat[FEET + 3 + k];
            }
            toeL = flat[12];
            toeR = flat[13];
            turnL = flat[14];
            turnR = flat[15];
            drop = flat[21];
        }
    }

    /** How far over they have rolled, while a figure is worked out: radians, forward. */
    private float over;
    /** How high over the ground the middle of somebody is who is rolled up. */
    private static final float BALL = 14;
    /** How far over onto their back, while a figure is worked out. */
    private float fallen;
    /** And how far round about themselves, as they lie. */
    private float writhes;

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

    private final Affine fist = new Affine();

    /**
     * Brings a hand to a place, as those of the camera are, once everything else is where it is: what it holds there belongs to the other hand.
     *
     * @return how far short of it the arm is, in units
     */
    float grips(Look l, boolean leftHand, float x, float y, float z, float k) {
        return grips(l, leftHand, x, y, z, k, leftHand ? 1 : -1, -0.6f, -0.35f);
    }

    /** Holds up a hand from where it is, and further out before them, as one does what is heavy or long: the elbow stays on the side it is on. */
    void lifts(Look l, boolean leftHand, float by) {
        Affine on = at[WAIST];
        Affine shoulder = at[leftHand ? SHOULDER_L : SHOULDER_R];
        Affine elbow = at[leftHand ? ELBOW_L : ELBOW_R];
        hand(l, fist, leftHand);
        float x = elbow.x - (shoulder.x + fist.x) / 2;
        float y = elbow.y - (shoulder.y + fist.y) / 2;
        float z = elbow.z - (shoulder.z + fist.z) / 2;
        float n = 1 / (on.bx * on.bx + on.by * on.by + on.bz * on.bz);
        // Of a straight arm there is no telling which side that is, and nor is there of one that has gone far: then out, down and back, as always.
        float out = 1.5f + 24 * by;
        float level = 0.8f * by / Math.max(1e-4f, (float) Math.hypot(on.cx, on.cz));
        grips(l, leftHand, fist.x + on.cx * level, fist.y + by, fist.z + on.cz * level, 1, (on.ax * x + on.ay * y + on.az * z) * n + (leftHand ? out : -out), (on.bx * x + on.by * y + on.bz * z) * n - 0.6f * out,
                (on.cx * x + on.cy * y + on.cz * z) * n - 0.35f * out);
    }

    private float grips(Look l, boolean leftHand, float x, float y, float z, float k, float px, float py, float pz) {
        Affine on = at[WAIST];
        float n = 1 / (on.bx * on.bx + on.by * on.by + on.bz * on.bz);
        hand(l, fist, leftHand);
        x = fist.x + (x - fist.x) * k;
        y = fist.y + (y - fist.y) * k;
        z = fist.z + (z - fist.z) * k;
        float s = leftHand ? 1 : -1;
        float w = l.wide;
        float dx = x - on.x;
        float dy = y - on.y;
        float dz = z - on.z;
        float tx = (on.ax * dx + on.ay * dy + on.az * dz) * n;
        float ty = (on.bx * dx + on.by * dy + on.bz * dz) * n;
        float tz = (on.cx * dx + on.cy * dy + on.cz * dz) * n;
        // No hand gets into its own shoulder: what goes past there goes past before it.
        float near = Math.max(0, 9 - length(tx - s * 6.8f * w, ty - 13, tz));
        tz += near;
        x += on.cx * near;
        y += on.cy * near;
        z += on.cz * near;
        float gap = 0;
        for (int i = 0; i < 3; i++) {
            limb(on, leftHand ? SHOULDER_L : SHOULDER_R, leftHand ? ELBOW_L : ELBOW_R, s * 6.8f * w, 13, 0, s * 8.6f * w, 4, 0.4f, s * 9.2f * w, -4.4f, 1.6f, tx, ty, tz, px, py, pz);
            hand(l, fist, leftHand);
            dx = x - fist.x;
            dy = y - fist.y;
            dz = z - fist.z;
            tx += (on.ax * dx + on.ay * dy + on.az * dz) * n;
            ty += (on.bx * dx + on.by * dy + on.bz * dz) * n;
            tz += (on.cx * dx + on.cy * dy + on.cz * dz) * n;
            gap = length(dx, dy, dz) * (float) Math.sqrt(n);
        }
        return gap;
    }

    private void want(Look look, Timeline.Moment m, Doing doing, float t, float step, float pace) {
        if (doing == Doing.WALK || doing == Doing.PUSH || doing == Doing.HAUL) {
            rest(look);
            style = m.style;
            Gait.go(this, step, m.speed, (float) (m.cycle / (Look.UNIT * look.tall)), 0, Math.min(1, pace * 1.7f), m.style);
            if (doing != Doing.WALK) {
                leans(pace);
            }
        } else {
            style = m.style;
            act(look, doing, t);
        }
        style = Gait.Style.PLAIN;
        if (m.held != null) {
            carry(m.held, doing, t);
        }
    }

    /** Against what they push or pull: their hands stay on it, whatever the rest of them does. */
    private void leans(float pace) {
        bend = 0.35f + 0.25f * (bend - style.stoop());
        twist *= 0.3f;
        lean *= 0.3f;
        nod = -0.12f;
        look = 0;
        grip = 1;
        elbowL = elbowR = 0.3f;
        set(left, 7, 29.3f, 13.6f);
        set(right, -7, 29.3f, 13.6f);
    }

    /** Whose standing about it is, while a figure is worked out. */
    private Gait.Style style = Gait.Style.PLAIN;

    /** What they do where they are. */
    private void act(Look look, Doing doing, float t) {
        rest(look);
        settles = true;
        switch (doing) {
            case STAND, LISTEN, LEAN, LOOK_OUT, SHOW, HOLDS_UP -> stand(doing, t);
            case TALK, WAVE, PRAY, PLAY -> talk(doing, t);
            case SLEEP -> sleeps(look, t);
            default -> work(doing, t);
        }
        if (doing.sits() && look.outfit != null && look.outfit.grown(com.example.abyss.item.Kind.SPRING_SHINS) > 0.5f) {
            // Shins that bend the other way want room behind: out with the feet, on their toes, or their heels would be in the bench.
            footL[1] += 0.7f;
            footR[1] += 0.7f;
            footL[2] += 2;
            footR[2] += 2;
        }
    }

    /** How somebody lies who sleeps, before they are laid down: on their back or on a side, each always the same. */
    private void sleeps(Look l, float t) {
        float b = nature(l, 3);
        if (sideways(l)) {
            bend = 0.2f + 0.25f * b;
            set(left, 5, 38 + 5 * b, 12);
            set(right, -4, 33 + 4 * b, 11);
            set(footL, 3.5f, 8 + 6 * b, 6 + 4 * b);
            set(footR, -3.5f, 6 + 7 * b, 3 + 4 * b);
            nod = 0.3f;
        } else {
            boolean arms = b < 0.6f;
            set(left, arms ? 3.5f : 11, arms ? 36 : 31, arms ? 9 + 0.5f * sin(t * 1.4) : 0);
            set(right, arms ? -3 : -11, arms ? 34 : 29, arms ? 9 + 0.5f * sin(t * 1.4) : 0);
            set(footL, 4.5f, 3 + (b > 0.8f ? 7 : 0), 0);
            set(footR, -4.5f, 3, 0);
            look = (b - 0.5f) * 1.2f;
            nod = 0.12f;
        }
        bend += 0.012f * sin(t * 1.4);
    }

    /** A number of their own from 0 to 1. */
    private static float nature(Look l, int salt) {
        int h = (l.skin * 31 ^ l.top) * 31 + l.hair + (int) (l.tall * 977) * 131 + salt * 7919;
        h ^= h >>> 15;
        return (h * 0x2c1b3c6d >>> 8 & 1023) / 1023f;
    }

    static boolean sideways(Look l) {
        return nature(l, 1) < 0.55f;
    }

    private void rest(Look l) {
        float w = l.wide;
        set(left, 9.2f * w, 25.6f, 1.6f);
        set(right, -9.2f * w, 25.6f, 1.6f);
        set(footL, 3.5f, 3, 0);
        set(footR, -3.5f, 3, 0);
        tall = l.tall;
        seat = 0;
        seated = 28 - PADDING - HIGH / (Look.UNIT * l.tall);
        straight();
    }

    private void stand(Doing doing, float t) {
        Gait.stand(this, t, style);
        if (doing == Doing.LEAN) {
            set(left, 3, 33, 6.4f);
            set(right, -3, 32, 7);
            lean += 0.03f;
        } else if (doing == Doing.LOOK_OUT) {
            set(right, -3.6f, 50.5f, 8.4f);
            set(left, 8.2f, 29, 1);
            look = sin(t * 0.24) * 0.9f;
        } else if (doing == Doing.HOLDS_UP) {
            set(right, -8.5f, 35, 11);
            set(left, 9, 30, 4);
            look = 0;
            lean += 0.05f;
        } else if (doing == Doing.SHOW) {
            set(right, -3.6f, 34, 8.6f);
            look = sin(t * 0.5) * sin(t * 0.19 + 2) * 0.9f;
        } else if (doing == Doing.LISTEN) {
            look *= 0.3f;
            nod += Math.max(0, sin(t * 1.7) * sin(t * 0.4)) * 0.2f;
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
                nod += 0.06f * sin(t * 3.1);
                twist += 0.05f * sin(t * 0.9);
            }
        }
    }

    private void work(Doing doing, float t) {
        switch (doing) {
            case SIT, SIT_EAT, WRITE, MEND, SIT_FISH, DOZE -> {
                drop = seated;
                seat = 1;
                // A child's feet don't get to the floor.
                float hang = tall < 0.85f ? Math.max(3, 28 - seated - 12) : 3;
                set(footL, 4, hang, 11.5f);
                set(footR, -4, hang, 11.5f);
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
                } else if (doing == Doing.DOZE) {
                    look = 0.2f;
                    nod = 0.62f + 0.04f * sin(t * 1.5);
                    bend = 0.16f + 0.02f * sin(t * 1.5);
                    set(left, 3, 30, 10);
                    set(right, -3, 30, 10);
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
            case PUSH, HAUL -> leans(0);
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
                float down = sin(t * 2.62) * sin(t * 2.62);
                bend = 0.2f + 0.7f * down;
                drop = 4 * down;
                set(left, 6, 32 - 12 * down, 11);
                set(right, -6, 32 - 12 * down, 11);
                nod = -0.2f * down;
            }
            default -> stand(Doing.STAND, t);
        }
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
            case WARES -> set(left, 16.4f, 30, 4.6f);
            case LIDDED -> {
                set(left, 13, 23, 10);
                bend += 0.1f;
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
            case TAPER -> {
                if (doing == Doing.LIGHT) {
                    set(left, 6, 47 + 1.5f * sin(t * 2.2), 9);
                    nod = -0.35f;
                } else {
                    set(left, 10, 33, 8 + (left[2] - 1.6f) * 0.2f);
                }
            }
            case STAFF, SPEAR -> {
                if (doing == Doing.WALK || doing == Doing.STAND || doing == Doing.LISTEN || doing == Doing.LOOK_OUT) {
                    set(left, 10, 33, 8 + (left[2] - 1.6f) * 0.2f);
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
        body.stand(x, y, z, yaw, Look.UNIT * l.tall);
        if (rise != 0 || ahead != 0) {
            body.move(0, rise, ahead);
        }
        if (tip != 0 || bank != 0) {
            body.move(0, MIDDLE, 0).roll(bank).pitch(tip).move(0, -MIDDLE, 0);
        }
        if (over > 0) {
            body.move(0, BALL, 0).pitch(over).move(0, -BALL, 0);
        }
        if (fallen > 0) {
            // Over backwards, down to lie on the ground.
            float aside = Math.abs(sin(fallsTo));
            body.move(0, 28 - drop - (24 - 3.5f * aside - drop) * fallen, 0).turn(fallsTo).pitch(-fallen * 1.5f).turn(-fallsTo + writhes).move(0, drop - 28, 0);
        }
        boolean askew = hipTurn != 0 || hipRoll != 0 || hipPitch != 0;
        Affine root = at[HIPS].set(body).move(swayX, 28 - drop, swayZ);
        if (askew) {
            root.turn(hipTurn).roll(hipRoll).pitch(hipPitch);
        }
        Affine waist = at[WAIST].set(root).move(0, 2, 0).turn(twist).roll(lean).pitch(bend);
        boolean sits = settles && drop > seated * 0.55f;
        Affine skirt = at[SKIRT].set(root);
        if (hem != 0 || hemSide != 0) {
            skirt.roll(-hemSide).pitch(hem);
        }
        at[SEAT].set(root);
        at[NECK].set(waist).move(0, 15.5f, 0.4f).turn(Math.clamp(look, -1.1f, 1.1f)).pitch(nod - bend * 0.5f);
        float w = l.wide;
        // The hands' places are for an upright chest; they go with it when it bends. But not those on something that doesn't.
        if (grip > 0) {
            turned.set(LEVEL).move(swayX, 28 - drop, swayZ).turn(hipTurn).roll(hipRoll).pitch(hipPitch).move(0, 2, 0).turn(twist).roll(lean).pitch(bend);
        }
        for (int s = 1; s >= -1; s -= 2) {
            float[] h = s > 0 ? left : right;
            spot[0] = h[0];
            spot[1] = h[1] - 30;
            spot[2] = h[2];
            if (grip > 0) {
                against(h[0], h[1], h[2], grip);
            }
            // Elbows point back from a hand that hangs, and out to the side from one held out before them or up: straight behind it they could go either way.
            float dx = spot[0] - s * 6.8f * w;
            float dy = spot[1] - 13;
            float far = Math.max(1, length(dx, dy, spot[2]));
            float on = ramp((spot[2] + 0.9f * dy) / far, -0.45f, 0.6f);
            float out = Math.max(on, s > 0 ? elbowL : elbowR) * (1 - ramp(s * dx / far, 0.45f, 0.95f));
            limb(waist, s > 0 ? SHOULDER_L : SHOULDER_R, s > 0 ? ELBOW_L : ELBOW_R, s * 6.8f * w, 13, 0, s * 8.6f * w, 4, 0.4f, s * 9.2f * w, -4.4f, 1.6f, spot[0], spot[1], spot[2],
                    s * mix(0.5f, 1.2f, out), mix(-0.3f, -0.6f, on), mix(-1, -0.15f, out));
        }
        if (askew) {
            turned.set(LEVEL).move(swayX, 28 - drop, swayZ).turn(hipTurn).roll(hipRoll).pitch(hipPitch);
        }
        for (int s = 1; s >= -1; s -= 2) {
            float[] f = s > 0 ? footL : footR;
            spot[0] = f[0] - swayX;
            spot[1] = f[1] - 28 + drop;
            spot[2] = f[2] - swayZ;
            if (askew) {
                against(f[0], f[1], f[2], 1);
            }
            float out = s > 0 ? kneeL : kneeR;
            int knee = s > 0 ? KNEE_L : KNEE_R;
            limb(root, s > 0 ? HIP_L : HIP_R, knee, s * 3.1f, -1, 0, s * 3.4f, -13, 0.6f, s * 3.5f, -25, 0, spot[0], spot[1], spot[2], s * mix(0.1f, 1.1f, out), 0, mix(1, 0.3f, out));
            // The foot is at the end of the shin, and lies on the ground or hangs from it.
            Affine shin = at[knee];
            float free = s > 0 ? freeL : freeR;
            float toe = s > 0 ? toeL : toeR;
            Affine foot = at[s > 0 ? FOOT_L : FOOT_R].set(body);
            foot.x = shin.x + shin.ax * s * 0.1f + shin.bx * -12 + shin.cx * -0.6f;
            foot.y = shin.y + shin.ay * s * 0.1f + shin.by * -12 + shin.cy * -0.6f;
            foot.z = shin.z + shin.az * s * 0.1f + shin.bz * -12 + shin.cz * -0.6f;
            foot.turn(s > 0 ? turnL : turnR);
            if (free > 0) {
                // How far the shin is turned, as the body sees it.
                float n = 1 / (body.by * body.by + body.bx * body.bx + body.bz * body.bz);
                float up = (shin.bx * body.bx + shin.by * body.by + shin.bz * body.bz) * n;
                float on = (shin.bx * body.cx + shin.by * body.cy + shin.bz * body.cz) * n;
                float side = (shin.bx * body.ax + shin.by * body.ay + shin.bz * body.az) * n;
                foot.roll(-free * (float) Math.asin(Math.clamp(side, -1f, 1f))).pitch(toe + free * (float) Math.atan2(on, up));
            } else {
                foot.pitch(toe);
            }
        }
        at[LAP_L].set(at[HIP_L]);
        at[SHIN_L].set(at[KNEE_L]);
        at[LAP_R].set(at[HIP_R]);
        at[SHIN_R].set(at[KNEE_R]);
        cloth.hang(body, at, l.hem(), l.girth(), Math.max(0, cos(over)) * (1 - fallen) * Math.clamp(1.4f - Math.abs(tip), 0, 1), over > 0, grounded && over == 0 && fallen < 0.5f, seat, hung, dt, far);
        far = 0;
        hung = null;
        at[Look.PACK].set(waist).move(0, pack, 0);
        at[Look.CALF_L].set(at[KNEE_L]);
        at[Look.CALF_R].set(at[KNEE_R]);
        for (int j = squats ? Look.CALF_L : Look.PACK; j <= Look.CALF_R && sits; j++) {
            at[j].hide();
        }
    }

    /** How high the middle of them is, about which they lie over. */
    static final float MIDDLE = 29;
    private static final Affine LEVEL = new Affine();

    /** Where a place in the body's space is in the one {@link #turned} is, {@code k} of the way there from {@link #spot}. */
    private void against(float x, float y, float z, float k) {
        float dx = x - turned.x;
        float dy = y - turned.y;
        float dz = z - turned.z;
        spot[0] += (turned.ax * dx + turned.ay * dy + turned.az * dz - spot[0]) * k;
        spot[1] += (turned.bx * dx + turned.by * dy + turned.bz * dz - spot[1]) * k;
        spot[2] += (turned.cx * dx + turned.cy * dy + turned.cz * dz - spot[2]) * k;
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
