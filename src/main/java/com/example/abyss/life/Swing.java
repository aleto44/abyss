package com.example.abyss.life;

import static com.example.abyss.life.Pose.ease;
import static com.example.abyss.life.Pose.ramp;

/**
 * A blow with a weapon, or with a fist, from the moment it is drawn back until the arm hangs again. What it looks like in either view and when it meets something come from
 * the same numbers, so the blade does what it is seen to do. It goes round in an arc through the middle, whichever way it was meant to go, or straight ahead.
 * How long each part of it takes, how far it is drawn back and how it pulls whoever swings it along is a matter of the weapon ({@link Weapon}); the numbers here
 * are the sword's, and every other weapon's are taken from them by what it weighs and how slow it is.
 * It runs in ticks; {@link #pose} says how it is between two of them.
 */
public final class Swing {

    enum Phase {REST, DRAW, HOLD, TURN, CUT, AFTER, WARD}

    /** How far round it is drawn back and carried through, in radians from straight ahead. */
    private static final float BACK = -1.75f;
    private static final float FAR_BACK = -2.1f;
    private static final float THROUGH = 1.4f;
    /** How far a flail is bent at most when it lands. */
    private static final float BENT = 0.05f;
    /** Ticks whoever is hit stays as they were, so that what hit them is seen to be on them before they are thrown back. */
    public static final int HOLDS = 3;

    /** What {@link #pose} gives, all for a body that looks along z: where the hand is, x to the left. */
    static final int HAND = 0;
    /** Which way the blade points, and its back. */
    static final int BLADE = 3;
    static final int SPINE = 6;
    static final int TWIST = 9, BEND = 10, LEAN = 11, HIPS = 12, AHEAD = 13, DROP = 14, STEP = 15;
    /** The other hand, which keeps the balance. */
    static final int OTHER = 16;
    /** How much of all this there is, from 0 for how they held themselves before to 1. */
    static final int SHARE = 19;
    /** How far they have gone for the spot it lands on, 0 to 1: all the way when it is there. */
    static final int INTO = 20;
    /** How far it is pushed on through the hands for a thrust, 0 to 1 ({@link Weapon.Grip#push}). */
    static final int PUSH = 21;
    static final int SIZE = 22;

    /** A sword's quick blow takes so long, and its heavy one: everything below is measured against that. */
    private static final float QUICK = 0.5f;
    private static final float HEAVY = 1.05f;

    private Weapon with = Weapon.SWORD;
    /** It is swung with the other hand: all of it the other way round. */
    private boolean left;
    /** Where the end of a flail is, which comes after its handle, and how fast it goes. */
    private float tail;
    private float wasTail;
    private float whips;
    /** Seconds what a blow drove into something stays there, and has to be wrenched out. */
    private float sticks;

    private Phase phase = Phase.REST;
    private float since;
    private float dx;
    private float dy;
    private boolean stab;
    private boolean heavy;
    private boolean aimed;
    private boolean missed;
    private boolean bounced;
    /** Whether what they hold up is held out against what comes, and how far it is lowered for that, 0 to 1. */
    private boolean braced;
    private float levels;
    private boolean soft;
    private boolean pitches;
    private boolean shoves;
    private float phi;
    private float wasPhi;
    /** Where a blade that was stopped began to go back. */
    private float turned;
    /** Seconds it is held up by what it is in. */
    private float stops;
    private float share;
    private double t;

    private final float[] now = new float[SIZE];
    private final float[] was = new float[SIZE];
    private final float[] want = new float[SIZE];
    private final float[] off = new float[SIZE];
    private boolean jumps;

    /** The spot in the world it is going to land on, or landed on, as far as is known; and how far round it is there. */
    private double[] goal;
    private float at;
    private float into;
    private float intoFrom;

    // ------------------------------------------------------------------ what is done with it

    /** Whether another blow can begin: the last one is through, or far enough on its way back. */
    public boolean ready() { // a miss carries them a step too far
        return phase == Phase.REST || phase == Phase.WARD || phase == Phase.AFTER && since > (bounced ? 0.3f : heavy ? missed ? 0.4f : 0.24f : missed ? 0.18f : 0.11f) * slow() + (bounced ? 0 : sticks);
    }

    /** How long its blows take against a sword's. */
    private float slow() {
        return heavy ? with.heavy / HEAVY : with.quick / QUICK;
    }

    /** From now on it is this that is swung, in the right hand or in the left one. Nothing changes in the middle of a blow. */
    public void with(Weapon w, boolean leftly) {
        if (!coming()) {
            with = w;
            left = leftly;
        }
    }

    public Weapon with() {
        return with;
    }

    public boolean leftly() {
        return left;
    }

    /** Whether there is anything of it to be seen. */
    public boolean on() {
        return phase != Phase.REST;
    }

    /** Whether it is still to land. */
    public boolean coming() {
        return phase == Phase.DRAW || phase == Phase.HOLD || phase == Phase.TURN || phase == Phase.CUT;
    }

    public boolean holds() {
        return phase == Phase.HOLD;
    }

    /** Whether the blade is on its way through, now or since the last tick. */
    public boolean cuts() {
        return phase == Phase.CUT;
    }

    /** Whether it is settled which way it goes. */
    public boolean aimed() {
        return aimed;
    }

    public boolean stabs() {
        return stab;
    }

    public boolean heavy() {
        return heavy;
    }

    /** How far round it was at the last tick, and is now: below 0 before the middle. */
    public float from() {
        return loosely() ? wasTail : wasPhi;
    }

    public float to() {
        return loosely() ? tail : phi;
    }

    /** Whether it is the end of a flail that hits, and not its handle. */
    private boolean loosely() {
        return with.roundabout() && !stab;
    }

    /** How far the end of a flail is behind its handle, in radians, between the last tick and this one. */
    float trails(float alpha) {
        return with.roundabout() ? wasTail + (tail - wasTail) * alpha - wasPhi - (phi - wasPhi) * alpha : 0;
    }

    /** How long it can be waited with, at least, before a heavy blow is let go: what is heavy has to be got up there first. */
    private float lift() {
        return Math.max(0, with.heavy - HEAVY) * 0.9f;
    }

    /** To the left and up: which way the blade goes. */
    public float left() {
        return dx;
    }

    public float up() {
        return dy;
    }

    /** Whether it was drawn back so long that it can be let go. */
    public boolean lifted() {
        return phase == Phase.HOLD && since >= lift();
    }

    /** It is drawn back; which way it will go isn't known yet. */
    public void draw() {
        begin(Phase.DRAW);
        heavy = false;
        aimed = false;
        missed = true;
        bounced = false;
        soft = pitches = shoves = false;
        stab = false;
        sticks = 0;
        goal = null;
        dx = 0.45f;
        dy = -0.89f;
        phi = wasPhi = tail = wasTail = -0.9f;
        whips = 0;
    }

    /** It will go to the left and up so far; or straight ahead for null. */
    public void aim(float[] way) {
        if (aimed) {
            return;
        }
        aimed = true;
        jumps = true;
        stab = false;
        Weapon.Goes g = with.goes(way);
        stab = g.stab();
        dx = g.left();
        dy = g.up();
    }

    /** It is drawn back further, and stays there until {@link #let}. */
    public void hold() {
        if (phase == Phase.DRAW) {
            begin(Phase.HOLD);
            heavy = true;
            aimed = false;
            // What is long and mostly thrust is held ready level, and only goes up if it is swung after all.
            stab = with.still == Weapon.Still.STABS && with.grip.both();
            dx = stab ? 0 : 0.45f;
            dy = stab ? 0 : -0.89f;
        }
    }

    /** What they hold goes up over their shoulder to be thrown, and stays there until {@link #let}. */
    public void pitch() {
        begin(Phase.DRAW);
        hold();
        pitches = true;
    }

    /** Whether this is a throw. */
    public boolean pitches() {
        return pitches && coming();
    }

    /** With both hands, straight ahead: nothing is swung. */
    public void shove() {
        if (phase == Phase.DRAW) {
            aimed = stab = shoves = true;
            jumps = true;
        }
    }

    public boolean shoves() {
        return shoves;
    }

    /** It came to rest in somebody who doesn't let it through: a fist, a hammer. */
    public void rests() {
        missed = false;
        bounced = true;
        soft = true;
        turned = phi;
        begin(Phase.AFTER);
        stops = 0.05f; // it is seen to be there
    }

    /** Lets a blow go that was held, that way. */
    public void let(float[] way) {
        if (phase == Phase.HOLD) {
            aim(way);
            begin(Phase.TURN);
        }
    }

    /** A push with both hands that is seen coming. */
    void heave() {
        draw();
        heavy = true;
        shove();
    }

    /** A whole quick or heavy blow at once, for whoever has no mouse. */
    void strike(float[] way, boolean heavily) {
        draw();
        heavy = heavily;
        aim(way);
    }

    /**
     * What it is going to land on, so that whoever swings it goes for that spot ({@link Actor}): the end of what they hold is on it when it gets there, and
     * not somewhere before it.
     *
     * @param round how far round it is there; 0 for what goes straight ahead
     */
    public void goesFor(double x, double y, double z, float round) {
        goal = new double[]{x, y, z};
        at = round;
    }

    /** Nothing is in its way any more. */
    public void goesForNothing() {
        goal = null;
    }

    /** The spot in the world it goes for, or null. */
    double[] goal() {
        return goal;
    }

    /** It is there, and no further round than that: it is seen to land where it lands. */
    public void arrives(double x, double y, double z, float round) {
        goesFor(x, y, z, round);
        if (phase != Phase.CUT) {
            return;
        }
        if (loosely()) {
            tail = round;
            whips = 0;
            phi = Math.min(phi, round + BENT); // what its end is stopped by, its handle feels
        } else {
            phi = round;
            // From there it goes on as if it had come there by itself.
            float from = heavy ? FAR_BACK : back();
            since = lastsCut() * (float) Math.pow(Math.clamp((phi - from) / (through() - from), 0f, 1f), 1 / hurries());
        }
        into = 1;
        path(want);
        java.util.Arrays.fill(off, 0);
        System.arraycopy(want, 0, now, 0, SHARE);
        now[PUSH] = want[PUSH];
        now[SHARE] = share = 1;
        now[INTO] = 1;
    }

    boolean bounced() {
        return bounced && !soft;
    }

    /** Whether it is held up by what it is in. */
    public boolean stands() {
        return stops > 0;
    }

    /** Whether it has landed or missed, and is on its way back. */
    boolean over() {
        return !coming() && stops <= 0;
    }

    /** How it is at the moment it gets to its {@link #goal}. */
    void contact(float[] out) {
        float p = phi;
        phi = loosely() ? Math.min(at + BENT, through()) : at;
        path(out);
        phi = p;
        out[SHARE] = out[INTO] = 1;
        turned(out);
    }

    /** Which way the loose end of a flail points when it gets there: to the left, up and ahead of where they aim. */
    float[] loose() {
        float s = Pose.sin(at);
        return new float[]{dx * s, dy * s, Pose.cos(at)};
    }

    /** It went through something, which takes some of its way. */
    public void met(float hard) {
        missed = false;
        stops = Math.max(stops, 0.035f + 0.075f * hard);
    }

    /** It is stuck in something, and takes so long to wrench out. */
    public void sticks(float seconds) {
        missed = false;
        sticks = seconds;
        begin(Phase.AFTER);
        jumps = false;
        bounced = false;
    }

    /** Whether it is stuck now. */
    public boolean stuck() {
        return phase == Phase.AFTER && since < sticks;
    }

    /** It was stopped by something it doesn't go through, and jumps back. */
    public void bounces() {
        missed = false;
        bounced = true;
        soft = false;
        turned = phi;
        begin(Phase.AFTER);
        stops = 0.03f;
    }

    /** Holds it up before them, so that a blow meets it and not them; or lets it down again. */
    public void ward(boolean up) {
        if (up && phase != Phase.WARD && ready()) {
            begin(Phase.WARD);
            levels = 0;
            braced = false;
            heavy = stab = aimed = missed = bounced = false;
            sticks = 0;
        } else if (!up && phase == Phase.WARD) {
            begin(Phase.AFTER);
            dx = 0.3f;
            dy = 0.95f;
            phi = wasPhi = tail = wasTail = 0.4f;
            since = 0.4f * lasts();
        }
    }

    public boolean wards() {
        return phase == Phase.WARD;
    }

    /** Whether they stand still behind what they hold up: a spear goes down then with its point ahead, for whatever comes to run onto. */
    public void braces(boolean still) {
        braced = still && with.braces();
    }

    /** What they hold up was hit: it gives, and by a heavy blow it is knocked aside, and for a moment they are open. */
    public void knocked(boolean hard) {
        if (phase != Phase.WARD) {
            return;
        }
        off[HAND + 2] -= hard ? 8 : 4;
        off[HAND + 1] -= hard ? 4 : 1.5f;
        off[BEND] -= hard ? 0.2f : 0.08f;
        off[AHEAD] -= hard ? 4 : 1.5f;
        if (hard) {
            heavy = false;
            bounced = true;
            turned = phi = 0;
            dx = 0.8f;
            dy = -0.6f;
            begin(Phase.AFTER);
        }
    }

    public void drop() {
        phase = Phase.REST;
        share = into = 0;
        goal = null;
        now[SHARE] = was[SHARE] = now[INTO] = was[INTO] = 0;
    }

    private void begin(Phase p) {
        phase = p;
        since = 0;
        jumps = true;
        intoFrom = into;
    }

    /** Seconds it takes on its way through. */
    private float lastsCut() {
        return (heavy ? 0.19f : 0.155f) * (0.35f + 0.65f * slow());
    }

    private double hurries() {
        return 1.55 + 0.5 * Math.max(0, with.lug);
    }

    // ------------------------------------------------------------------ time

    /** @param dt seconds; fewer than went by for whoever is hurt */
    public void tick(float dt) {
        System.arraycopy(now, 0, was, 0, SIZE);
        t += dt;
        wasPhi = phi;
        wasTail = tail;
        if (phase == Phase.REST) {
            return;
        }
        if (stops > 0) {
            stops -= dt;
            return; // in it
        }
        since += dt;
        switch (phase) {
            case DRAW -> {
                float k = since / ((heavy ? 0.42f : 0.17f) * slow());
                phi = -0.9f + ((heavy ? FAR_BACK : back()) + 0.9f) * ramp(k, 0, 1);
                if (k >= 1 && aimed) {
                    begin(Phase.CUT);
                }
            }
            case HOLD -> phi = back() + (FAR_BACK - back()) * ease(since * 3 / (1 + 2 * lift())) + 0.02f * (float) Math.sin(t * 31) * Math.min(1, since * 0.6f);
            case TURN -> {
                phi = FAR_BACK;
                if (since >= 0.11f * slow()) {
                    begin(Phase.CUT);
                    wasPhi = phi;
                }
            }
            case CUT -> {
                // What is heavy gets going slowly, and is the faster at the end.
                float k = Math.min(1, since / lastsCut());
                float from = heavy ? FAR_BACK : back();
                phi = from + (through() - from) * (float) Math.pow(k, hurries());
                // The handle of a flail stops, and its end comes over.
                if (k >= 1 && (!with.roundabout() || stab || tail > 1 || since > 2 * lastsCut())) {
                    begin(Phase.AFTER);
                    jumps = false;
                }
            }
            case WARD -> levels = Math.clamp(levels + (braced ? 5 : -5) * dt, 0f, 1f);
            default -> {
                float lasts = lasts();
                if (since < sticks) {
                    phi += 0.012f * (float) Math.sin(since * 46) * ramp(since / sticks, 0.3f, 1); // they wrench at it
                } else {
                    float s = since - sticks;
                    phi = sticks > 0 ? phi + (-0.7f - phi) * Math.min(1, dt * 9) : bounced ? soft ? turned - 0.4f * ease(s / 0.3f) : turned + (-1.1f - turned) * ease(s / 0.16f)
                            : through() + (missed ? 0.42f + 0.25f * Math.max(0, with.lug) : 0.16f) * ease(s / 0.18f);
                }
                if (since >= lasts) {
                    phase = Phase.REST;
                }
            }
        }
        if (with.roundabout()) {
            whips += ((phi - tail) * 330 - whips * (phase == Phase.CUT ? 16 : 11)) * dt;
            tail += whips * dt;
        }
        share = phase == Phase.AFTER ? 1 - ramp((since - sticks) / (lasts() - sticks), 0.32f, 1) : phase == Phase.REST ? 0 : Math.min(1, share + dt / 0.1f);
        float in = switch (phase) {
            // They begin to step in while it is still drawn back, and are there when it is.
            case DRAW -> aimed ? 0.4f * ramp(since / ((heavy ? 0.42f : 0.17f) * slow()), 0.2f, 1.1f) : 0;
            case TURN -> 0.4f * ramp(since / (0.11f * slow()), 0, 1.1f);
            case CUT -> Math.max(into, 0.4f + 0.6f * ramp(loosely() ? tail : phi, heavy ? FAR_BACK : back(), at));
            case AFTER -> intoFrom * (1 - ramp((since - sticks) / (lasts() - sticks), 0.08f, 1));
            default -> 0;
        };
        into = Math.max(in, into - dt / 0.12f);
        path(want);
        float quick = phase == Phase.CUT ? 34 : 21;
        float e = (float) Math.exp(-quick * dt);
        off[PUSH] = 0;
        now[PUSH] += (want[PUSH] - now[PUSH]) * (1 - (float) Math.exp(-14 * dt));
        for (int i = 0; i < SHARE; i++) {
            // Where it goes on from another place than it was, what is between them dies away.
            off[i] = was[SHARE] <= 0 ? 0 : jumps ? now[i] - want[i] : off[i] * e;
            now[i] = want[i] + off[i];
        }
        jumps = false;
        now[SHARE] = share;
        now[INTO] = into;
    }

    private float lasts() {
        return (heavy ? missed ? 0.72f : 0.52f : missed ? 0.4f : 0.32f) * slow() + sticks;
    }

    /** A knife is only drawn back a little. */
    private float back() {
        return BACK + 0.55f * Math.max(0, -with.lug);
    }

    private float through() {
        return with.roundabout() && !stab ? 0.4f : THROUGH + 0.6f * Math.min(0, with.lug);
    }

    /** How it is between the last tick and this one. */
    void pose(float alpha, float[] out) {
        for (int i = 0; i < SIZE; i++) {
            out[i] = was[SHARE] <= 0 && i < SHARE ? now[i] : was[i] + (now[i] - was[i]) * alpha;
        }
        turned(out);
    }

    private void turned(float[] out) {
        square(out);
        if (left) {
            for (int i : ACROSS) {
                out[i] = -out[i];
            }
        }
    }

    /** What is the other way round for whoever swings with the left hand. */
    private static final int[] ACROSS = {HAND, BLADE, SPINE, TWIST, LEAN, HIPS, OTHER};

    /** Makes the blade and its back of length one, and square to each other. */
    private static void square(float[] p) {
        float n = length(p, BLADE);
        for (int k = 0; k < 3; k++) {
            p[BLADE + k] /= n;
        }
        float dot = p[BLADE] * p[SPINE] + p[BLADE + 1] * p[SPINE + 1] + p[BLADE + 2] * p[SPINE + 2];
        for (int k = 0; k < 3; k++) {
            p[SPINE + k] -= dot * p[BLADE + k];
        }
        n = length(p, SPINE);
        for (int k = 0; k < 3; k++) {
            p[SPINE + k] /= n;
        }
    }

    private static float length(float[] p, int at) {
        return Math.max(1e-4f, (float) Math.sqrt(p[at] * p[at] + p[at + 1] * p[at + 1] + p[at + 2] * p[at + 2]));
    }

    // ------------------------------------------------------------------ the way it goes

    private void path(float[] p) {
        float dx = left ? -this.dx : this.dx;
        p[PUSH] = stab && !shoves && !pitches ? 1 : 0;
        if (phase == Phase.WARD) {
            wards(p);
            return;
        }
        if (shoves) {
            push(p);
            return;
        }
        if (pitches) {
            hurl(p);
            return;
        }
        if (stab) {
            if (with == Weapon.FISTS) {
                punch(p);
            } else if (with.grip.both()) {
                lunge(p);
            } else {
                thrust(p);
            }
            return;
        }
        // The hand goes first, and the blade comes after it.
        float h = 0.7f * phi + 0.14f;
        float sh = Pose.sin(h);
        float ch = Pose.cos(h);
        float s = Pose.sin(phi);
        float c = Pose.cos(phi);
        float wide = Math.abs(dx);
        p[HAND] = -4 + dx * 12.5f * sh;
        p[HAND + 1] = 40 + dy * (dy * sh > 0 ? 17 : 12) * sh;
        // An arm across the chest is held out before it.
        p[HAND + 2] = 2.5f + 10.5f * ch + 5 * ramp(p[HAND], -5, 5);
        // Drawn back to the side it stands up a little, clear of them.
        float lift = 0.55f * wide * Math.max(0, -s);
        p[BLADE] = dx * s;
        p[BLADE + 1] = dy * s + lift;
        p[BLADE + 2] = c;
        p[SPINE] = -dx * c;
        p[SPINE + 1] = -dy * c;
        p[SPINE + 2] = s;
        p[TWIST] = (dx * 0.62f + Math.abs(dy) * 0.3f) * sh;
        p[BEND] = 0.08f - dy * 0.34f * sh;
        p[LEAN] = -dx * 0.12f * sh;
        if (with == Weapon.FISTS) {
            // A fist goes round nearer to them, and the arm stays bent.
            p[HAND] = -3 + dx * 11 * sh;
            p[HAND + 1] = 43 + dy * 11 * sh;
            p[HAND + 2] = 5 + 14 * ch;
        } else if (with.grip.both()) {
            // Two hands keep it nearer to the middle, and higher over them when it comes down.
            p[HAND] = -2.5f + dx * 10.5f * sh;
            p[HAND + 1] = 39 + dy * (dy * sh > 0 ? 19 : 11) * sh;
            p[HAND + 2] = 5 + 9.5f * ch;
        }
        body(p, sh, ramp(phi, -1.3f, 0.2f));
    }

    /** Up before them, across the way a blow comes; or with the point out ahead, the other end at the hip and the legs apart. */
    private void wards(float[] p) {
        across(p);
        if (levels <= 0) {
            return;
        }
        float k = levels * levels * (3 - 2 * levels);
        float[] b = new float[SIZE];
        b[HAND] = -7;
        b[HAND + 1] = 29 + 0.3f * (float) Math.sin(t * 2.1);
        b[HAND + 2] = -1;
        b[BLADE] = 0.17f;
        b[BLADE + 1] = 0.1f;
        b[BLADE + 2] = 1;
        b[SPINE + 1] = 1;
        b[TWIST] = -0.4f;
        b[BEND] = 0.2f;
        body(b, 0, 0.9f);
        b[STEP] += 3;
        b[DROP] += 2;
        b[PUSH] = 1;
        for (int i = 0; i < SHARE; i++) {
            p[i] += (b[i] - p[i]) * k;
        }
        p[PUSH] += (b[PUSH] - p[PUSH]) * k;
    }

    private void across(float[] p) {
        boolean both = with.grip.both();
        boolean across = both && with.grip.other() > 0;
        float breathes = 0.4f * (float) Math.sin(t * 2.1);
        p[HAND] = with == Weapon.FISTS ? -4 : across ? -9 : -6.5f;
        p[HAND + 1] = (with == Weapon.FISTS ? 47 : across ? 45.5f : 40) + breathes;
        p[HAND + 2] = with == Weapon.FISTS ? 10 : 13;
        p[BLADE] = across ? 1 : 0.6f;
        p[BLADE + 1] = across ? 0.22f : 0.78f;
        p[BLADE + 2] = across ? 0.06f : 0.22f;
        p[SPINE] = 0.1f;
        p[SPINE + 1] = -0.25f;
        p[SPINE + 2] = -1;
        p[TWIST] = across ? 0 : -0.16f;
        p[BEND] = 0.1f;
        p[LEAN] = 0;
        body(p, 0, 0.25f);
        if (with == Weapon.FISTS) {
            p[OTHER] = 4;
            p[OTHER + 1] = 46.5f - breathes;
            p[OTHER + 2] = 11;
        }
    }

    /** Both hands flat before them, and all their weight after them. What the one holds is held across. */
    private void push(float[] p) {
        float q = ramp(phi, -1.2f, 0);
        p[HAND] = -5.5f;
        p[HAND + 1] = 38 + 4 * q;
        p[HAND + 2] = 5 + 15 * q;
        p[BLADE] = 0.35f;
        p[BLADE + 1] = 1;
        p[BLADE + 2] = 0.1f;
        p[SPINE] = 0;
        p[SPINE + 1] = 0;
        p[SPINE + 2] = -1;
        p[TWIST] = 0;
        p[BEND] = -0.05f + 0.3f * q;
        p[LEAN] = 0;
        body(p, 0, q);
        p[OTHER] = 5.5f;
        p[OTHER + 1] = 38 + 4 * q;
        p[OTHER + 2] = 5 + 15 * q;
    }

    /** Over the shoulder, the other arm out before them; then all of it goes round after the hand. */
    private void hurl(float[] p) {
        float q = ramp(phi, -1.9f, 0.4f);
        float s = Pose.sin(Math.clamp(phi, -1.4f, 1.3f) * 0.9f);
        boolean point = with.flies == Weapon.Flies.STRAIGHT;
        p[HAND] = -11 + 8 * q;
        p[HAND + 1] = 50 + 5 * (1 - Math.abs(s)) - 9 * Math.max(0, s);
        p[HAND + 2] = -7 + 23 * q;
        p[BLADE] = point ? 0.08f : 0.12f;
        p[BLADE + 1] = point ? 0.12f - 0.5f * Math.max(0, s) : (float) Math.cos(phi * 0.8f + 0.5f);
        p[BLADE + 2] = point ? 1 : Pose.sin(phi * 0.8f + 0.5f);
        p[SPINE] = 0;
        p[SPINE + 1] = point ? 1 : -p[BLADE + 2];
        p[SPINE + 2] = point ? 0 : p[BLADE + 1];
        p[TWIST] = -0.75f + 1.2f * q;
        p[BEND] = -0.14f + 0.42f * q;
        p[LEAN] = 0;
        body(p, 2 * q - 1, q);
        p[OTHER] = 7 + 3 * q;
        p[OTHER + 1] = 45 - 12 * q;
        p[OTHER + 2] = 14 - 15 * q;
    }

    /** Straight from the shoulder, the other fist before the chin. */
    private void punch(float[] p) {
        float q = ramp(phi, -1.2f, 0.1f);
        p[HAND] = -8 + 6.5f * q;
        p[HAND + 1] = 41 + 4.5f * q;
        p[HAND + 2] = 3 + 18 * q;
        p[BLADE] = 0;
        p[BLADE + 1] = 0.1f;
        p[BLADE + 2] = 1;
        p[SPINE] = 0.3f;
        p[SPINE + 1] = 1;
        p[SPINE + 2] = 0;
        p[TWIST] = -0.5f + 1.05f * q;
        p[BEND] = 0.06f + 0.12f * q;
        p[LEAN] = 0;
        body(p, 2 * q - 1, q);
    }

    /** With both hands on a long haft: the one behind pushes it through the one before. From over the shoulder, or from below, if it was meant so. */
    private void lunge(float[] p) {
        float q = ramp(phi, -1.5f, 0.1f);
        float high = dy < -0.3f ? 1 : dy > 0.3f ? -1 : 0;
        p[HAND] = -8.5f + 2.5f * q;
        p[HAND + 1] = 32 + 11 * high + (5 - 6 * high) * q;
        p[HAND + 2] = -9 + (heavy ? 23 : 20) * q;
        p[BLADE] = 0.2f - 0.08f * q;
        p[BLADE + 1] = (0.12f - 0.34f * high) * (1 - 0.8f * q); // it comes from there, and goes for the spot
        p[BLADE + 2] = 1;
        p[SPINE] = 0;
        p[SPINE + 1] = 1;
        p[SPINE + 2] = 0;
        p[TWIST] = -0.62f + 0.85f * q;
        p[BEND] = 0.03f + 0.2f * q;
        p[LEAN] = 0;
        body(p, 2 * q - 1, q);
        if (heavy) {
            p[STEP] += 3 * q;
            p[AHEAD] += 2 * q;
        }
    }

    private void thrust(float[] p) {
        float q = ramp(phi, -1.5f, 0.1f);
        p[HAND] = -10 + 7 * q;
        p[HAND + 1] = 35 + 6 * q;
        p[HAND + 2] = -5 + 21.5f * q;
        p[BLADE] = 0.12f * (1 - q);
        p[BLADE + 1] = 0.1f * (1 - q);
        p[BLADE + 2] = 1;
        p[SPINE] = 0.5f;
        p[SPINE + 1] = 1;
        p[SPINE + 2] = 0;
        p[TWIST] = -0.55f + 1.05f * q;
        p[BEND] = 0.02f + 0.24f * q;
        p[LEAN] = 0;
        body(p, 2 * q - 1, q);
    }

    /** The rest of them: the hips go before the shoulders, the weight comes onto the left foot, and the other arm goes the other way. */
    private void body(float[] p, float round, float into) {
        // What is heavy pulls them after it, and what is light leaves them where they stand.
        float more = (heavy ? 1.35f : 1) * (1 + 0.38f * with.lug);
        p[TWIST] *= more;
        p[BEND] *= more;
        p[HIPS] = 0.42f * p[TWIST];
        p[AHEAD] = 5.5f * more * into - 1.5f * (1 - into);
        p[DROP] = (1 + 2.2f * into) * more;
        p[STEP] = 7.5f * more * into;
        p[OTHER] = 8 + 2 * into;
        p[OTHER + 1] = 36 - 3 * into;
        p[OTHER + 2] = 6 - 7 * round;
        if (with == Weapon.FISTS) {
            p[OTHER] = 5; // before the chin
            p[OTHER + 1] = 45;
            p[OTHER + 2] = 10 - 3 * into;
        }
    }
}
