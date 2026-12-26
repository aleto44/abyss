package com.example.abyss.life;

import com.example.abyss.item.Numbers;

/**
 * How somebody comes down out of a fall that hurts them and doesn't kill, and gets up from it. How far down it throws them goes by how far they fell: a leg that is only sore gives
 * under them and they catch themselves with a hand; one that breaks folds, and they are down on that knee; without either of them they pitch forward onto their hands and are
 * a while on their knees; and out of a fall that breaks more than legs they slap down flat, lie there, and push themselves up. Nothing here holds anybody: they can go on
 * at any moment, only no faster than a body can that is still on the ground, and get up the sooner for it.
 */
public final class Crash {

    /** What of them it brings down. */
    enum Grade {SORE, LEG, LEGS, BODY}

    /** A way to hold themselves on the way: when, how, how far down their eyes are then, 0 to 1, and how far they lie on their front. */
    private record Key(float at, float[] pose, float low, float lies) {
    }

    /** All as they would be without it: at both ends. */
    private static final float[] SELVES = null;
    private static final int[] TURNS = {19, 20, 23, 25, 28, 30, 31, 38};
    /** How soon it lets go of somebody who jumps up, rolls or goes over an edge, seconds; and how much sooner somebody is up who tries to go on. */
    private static final float LETS_GO = 0.25f;
    private static final float SCRAMBLES = 1.6f;
    /** What is left of their pace right down on the ground. */
    private static final float CRAWLS = 0.25f;
    /** How far the eyes come down who lie flat, in blocks. */
    private static final float DOWN = 1.3f;

    private static final Key[][] WAYS = new Key[Grade.values().length][];

    static {
        float[] gives = crouched(13.5f, 0.62f, 0.16f);
        float[] sags = crouched(9, 0.42f, 0.1f);
        WAYS[Grade.SORE.ordinal()] = new Key[]{new Key(0, SELVES, 0, 0), new Key(0.09f, gives, 0.42f, 0), new Key(0.3f, gives, 0.42f, 0), new Key(0.62f, sags, 0.24f, 0), new Key(1, SELVES, 0, 0)};

        float[] folds = kneeling(15.5f, 1.02f, 0.3f, true);
        float[] kneels = kneeling(12.6f, 0.72f, 0.14f, true);
        float[] pushes = kneeling(10, 0.5f, 0.1f, false);
        WAYS[Grade.LEG.ordinal()] = new Key[]{new Key(0, SELVES, 0, 0), new Key(0.11f, folds, 0.62f, 0), new Key(0.34f, kneels, 0.54f, 0), new Key(0.95f, kneels, 0.54f, 0), new Key(1.35f, pushes, 0.36f, 0),
                new Key(1.9f, SELVES, 0, 0)};

        float[] buckles = fours(18, 0.75f, 0.2f, 14);
        float[] pitches = fours(15.5f, 1.42f, 0.45f, 17);
        float[] hangs = fours(14.5f, 1.22f, 0.6f, 16);
        float[] heels = heels();
        WAYS[Grade.LEGS.ordinal()] = new Key[]{new Key(0, SELVES, 0, 0), new Key(0.09f, buckles, 0.6f, 0), new Key(0.26f, pitches, 0.8f, 0), new Key(0.5f, hangs, 0.74f, 0), new Key(1.35f, hangs, 0.74f, 0),
                new Key(1.9f, heels, 0.5f, 0), new Key(2.2f, pushes, 0.36f, 0), new Key(2.8f, SELVES, 0, 0)};

        float[] slaps = flat(-3, 0);
        float[] thrown = flat(-6.5f, 0.4f);
        float[] lies = flat(0.5f, 1);
        float[] lifts = flat(3, 0.6f);
        WAYS[Grade.BODY.ordinal()] = new Key[]{new Key(0, SELVES, 0, 0), new Key(0.1f, slaps, 0.97f, 0.97f), new Key(0.24f, thrown, 0.95f, 0.98f), new Key(0.42f, lies, 1, 1), new Key(1.75f, lies, 1, 1),
                new Key(2.15f, lifts, 0.93f, 0.9f), new Key(2.75f, hangs, 0.74f, 0), new Key(3.05f, hangs, 0.74f, 0), new Key(3.5f, heels, 0.5f, 0), new Key(3.8f, pushes, 0.36f, 0), new Key(4.4f, SELVES, 0, 0)};
    }

    private Grade grade;
    private boolean left;
    private float t = -1;
    private float was = -1;
    private float holds;
    private float held;
    private final float[] now = new float[Pose.SIZE];

    // ------------------------------------------------------------------ what goes on

    /**
     * They have come down.
     *
     * @param far  how many blocks a fall is that ends as hard
     * @param left whether they came down on the left leg first
     */
    public void begins(float far, boolean left) {
        float[] from = Numbers.FALLS;
        if (far < from[0]) {
            return;
        }
        grade = far < from[1] ? Grade.SORE : far < from[2] ? Grade.LEG : far < from[3] ? Grade.LEGS : Grade.BODY;
        this.left = left;
        t = was = 0;
        holds = held = 1;
    }

    /** @param tries whether they want to be off, and {@code leaves} whether they are: in the air, in a roll, in water */
    public void tick(float dt, boolean tries, boolean leaves) {
        if (!on()) {
            return;
        }
        was = t;
        held = holds;
        // What it does to them it does; how soon they get up from it is theirs.
        t += tries && t > 0.4f ? dt * SCRAMBLES : dt;
        holds = leaves ? holds - dt / LETS_GO : holds;
        if (t >= lasts() || holds <= 0) {
            over();
        }
    }

    public void over() {
        t = was = -1;
    }

    public boolean on() {
        return t >= 0;
    }

    /** Whether it is more than legs that gave. */
    public boolean flat() {
        return grade == Grade.BODY;
    }

    /** Whether something broke. */
    public boolean breaks() {
        return grade != Grade.SORE;
    }

    float lasts() {
        return WAYS[grade.ordinal()][WAYS[grade.ordinal()].length - 1].at;
    }

    // ------------------------------------------------------------------ what comes of it

    /** How far down they are, 0 to 1. */
    public float low(float alpha) {
        if (!on()) {
            return 0;
        }
        float at = Pose.mix(was, t, alpha);
        Key[] all = WAYS[grade.ordinal()];
        int i = key(all, at);
        return Pose.mix(all[i].low, all[i + 1].low, along(all, i, at)) * Pose.ease(Pose.mix(held, holds, alpha));
    }

    /** How fast they can get on, of what they could. */
    public float pace() {
        return on() ? Pose.mix(1, CRAWLS, Math.min(1, low(1) * 1.3f)) : 1;
    }

    /** How far down their eyes are, in blocks. */
    public float dips(float alpha) {
        return DOWN * low(alpha);
    }

    /** How far down the blow throws their head, for a moment, in degrees: worse the further they fell. */
    public float nods(float alpha) {
        if (!on()) {
            return 0;
        }
        float at = Pose.mix(was, t, alpha);
        float hard = 9 + 9 * grade.ordinal();
        return hard * Math.min(1, at / 0.07f) * (float) Math.exp(-4.5f * Math.max(0, at - 0.07f)) * Pose.mix(held, holds, alpha) + 10 * low(alpha) * (grade == Grade.SORE ? 0 : 1);
    }

    // ------------------------------------------------------------------ how it looks

    private static int key(Key[] all, float at) {
        int i = 0;
        while (i < all.length - 2 && at >= all[i + 1].at) {
            i++;
        }
        return i;
    }

    private static float along(Key[] all, int i, float at) {
        float k = Math.clamp((at - all[i].at) / (all[i + 1].at - all[i].at), 0, 1);
        return i == 0 ? 1 - (1 - k) * (1 - k) : Pose.ease(k); // down with a blow, and from then on as somebody moves
    }

    /**
     * Has them hold themselves so, whatever they were at.
     *
     * @param busy whether their hands have something to do that can't wait
     * @return how far they lie on their front, 0 to 1
     */
    float shapes(Pose p, float alpha, boolean busy) {
        if (!on()) {
            return 0;
        }
        float at = Pose.mix(was, t, alpha);
        Key[] all = WAYS[grade.ordinal()];
        int i = key(all, at);
        float k = along(all, i, at);
        float much = Pose.ease(Pose.mix(held, holds, alpha));
        p.read(now);
        for (int n = busy ? Pose.FEET : 0; n < Pose.SIZE; n++) {
            float self = now[n];
            float to = Pose.mix(value(all[i].pose, n, self), value(all[i + 1].pose, n, self), k);
            now[n] = Pose.mix(self, to, much);
        }
        // It goes through all of them once more after they are down, and they breathe hard.
        float rings = (1.6f + grade.ordinal()) * (float) Math.exp(-8 * at) * Pose.sin(at * 34) * much;
        float low = low(alpha);
        now[21] = Math.max(0, now[21] + rings * (1 - lies(all, i, k)));
        now[18] += (0.05f * rings + 0.03f * Pose.sin(at * 7.5) * low) * (1 - lies(all, i, k));
        p.write(now);
        return lies(all, i, k) * much;
    }

    private static float lies(Key[] all, int i, float k) {
        return Pose.mix(all[i].lies, all[i + 1].lies, k);
    }

    /** One of a pose's numbers; the poses are made for the left leg, and are the other way round for the right. */
    private float value(float[] pose, int n, float self) {
        if (pose == null) {
            return self;
        }
        if (left) {
            return pose[n];
        }
        int from = n < 3 ? n + 3 : n < 6 ? n - 3 : n < 9 ? n + 3 : n < 12 ? n - 3 : n >= 12 && n < 18 || n >= 33 && n < 37 ? n + ((n & 1) == (n < 18 ? 0 : 1) ? 1 : -1) : n;
        boolean turned = n < 12 && n % 3 == 0 || n == 14 || n == 15;
        for (int o : TURNS) {
            turned |= n == o;
        }
        return turned ? -pose[from] : pose[from];
    }

    /** Begins one: standing, their hands where the ground has them. */
    private static Pose begin() {
        Pose p = new Pose();
        Pose.set(p.left, 9.2f, 25.6f, 1.6f);
        Pose.set(p.right, -9.2f, 25.6f, 1.6f);
        Pose.set(p.footL, 3.5f, 3, 0);
        Pose.set(p.footR, -3.5f, 3, 0);
        p.grip = 1;
        return p;
    }

    private static float[] end(Pose p) {
        float[] all = new float[Pose.SIZE];
        p.read(all);
        return all;
    }

    /** The left leg gives: down over the other one, a hand to the ground, the other at the leg. */
    private static float[] crouched(float drop, float bend, float lean) {
        Pose p = begin();
        float k = drop / 13.5f;
        p.drop = drop;
        p.bend = bend;
        p.lean = -lean;
        p.swayX = -2.4f * k;
        p.swayZ = -2 * k;
        p.hipPitch = 0.12f;
        p.nod = 0.25f * k;
        p.twist = -0.2f * k;
        Pose.set(p.footL, 5.5f, 3, 5.5f * k);
        Pose.set(p.footR, -4.2f, 3, -2.5f * k);
        p.kneeL = 0.3f;
        p.kneeR = 0.45f;
        Pose.set(p.right, -11, Pose.mix(20, 3.2f, k * k), 11);
        Pose.set(p.left, 6.8f, 33 - 1.45f * drop, 7.5f);
        p.elbowR = 0.6f;
        p.hem = 0.1f;
        return end(p);
    }

    /** On the left knee, the shin of it out behind them the way it shouldn't be, the other foot under them. */
    private static float[] kneeling(float drop, float bend, float lean, boolean down) {
        Pose p = begin();
        p.drop = drop;
        p.bend = bend;
        p.lean = -lean * 0.6f;
        p.hipRoll = -lean * 0.5f;
        p.nod = down ? 0.42f : 0.15f;
        p.look = down ? 0.2f : 0;
        p.twist = 0.12f;
        Pose.set(p.footL, 6.5f, 3, down ? -12.5f : -8);
        p.toeL = 0.9f;
        p.turnL = 0.5f;
        p.kneeL = 0.25f;
        Pose.set(p.footR, -4.6f, 3, 8);
        p.kneeR = 0.25f;
        if (down) {
            Pose.set(p.left, 9.5f, 2.8f, 13);
            Pose.set(p.right, -5.2f, 17.5f, 11.5f);
        } else {
            // Up over the knee that holds, by the hand on it.
            Pose.set(p.left, 7.5f, 21, 3);
            Pose.set(p.right, -5.2f, 19.5f, 11);
        }
        p.elbowL = 0.5f;
        p.elbowR = 0.5f;
        p.hem = 0.12f;
        return end(p);
    }

    /** On both knees, and forward onto their hands. */
    private static float[] fours(float drop, float bend, float nod, float ahead) {
        Pose p = begin();
        p.drop = drop;
        p.bend = bend;
        p.nod = nod;
        p.hipPitch = 0.15f;
        p.lean = 0.06f;
        p.look = 0.16f;
        p.swayZ = 1.5f;
        Pose.set(p.footL, 5.4f, 3, -11);
        Pose.set(p.footR, -4.2f, 3, -10);
        p.toeL = p.toeR = 1;
        p.turnL = 0.55f;
        p.turnR = 0.1f;
        p.kneeL = 0.22f;
        p.kneeR = 0.12f;
        Pose.set(p.left, 8.8f, 2.8f, ahead);
        Pose.set(p.right, -7.6f, 2.8f, ahead + 2.5f);
        p.elbowL = 0.8f;
        p.elbowR = 0.6f;
        p.hem = 0.2f;
        p.pack = 0.8f;
        return end(p);
    }

    /** Back on their heels, bent over their legs, both hands at them. */
    private static float[] heels() {
        Pose p = begin();
        p.drop = 17.5f;
        p.bend = 0.42f;
        p.nod = 0.35f;
        p.swayZ = -4;
        Pose.set(p.footL, 5, 3, -9.5f);
        Pose.set(p.footR, -4, 3, -9);
        p.toeL = p.toeR = 1;
        p.turnL = 0.4f;
        p.kneeL = p.kneeR = 0.2f;
        Pose.set(p.left, 6, 13.5f, 7);
        Pose.set(p.right, -6, 13.5f, 7);
        p.elbowL = p.elbowR = 0.6f;
        return end(p);
    }

    /**
     * Along the ground on their front; the ground is before them.
     *
     * @param off    how far their limbs are off it, below 0, or pressed against it
     * @param settle how far they have come to lie still, 0 to 1
     */
    private static float[] flat(float off, float settle) {
        Pose p = begin();
        p.grip = 0;
        Pose.set(p.left, Pose.mix(19, 12.5f, settle), Pose.mix(47, 49, settle), 1.5f + off);
        Pose.set(p.right, Pose.mix(-19, -14, settle), Pose.mix(46, 39, settle), 1.5f + 0.8f * off);
        p.elbowL = 1;
        p.elbowR = 1;
        Pose.set(p.footL, Pose.mix(6.5f, 8.5f, settle), Pose.mix(7, 8.5f, settle), 1 + Math.min(0, off));
        Pose.set(p.footR, -4.2f, 3.2f, 1 + Math.min(0, 0.8f * off));
        p.kneeL = 1;
        p.freeL = p.freeR = 1;
        p.toeL = 0.9f;
        p.toeR = 0.7f;
        p.bend = Pose.mix(-0.26f, off > 1 ? -0.3f : -0.04f, settle);
        p.nod = Pose.mix(-0.5f, -0.14f, settle);
        p.look = 0.95f * settle;
        p.twist = -0.12f * settle;
        return end(p);
    }
}
