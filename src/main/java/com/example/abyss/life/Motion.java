package com.example.abyss.life;

import com.example.abyss.life.Stance.Way;

/**
 * What a body that moves by itself carries over from one frame to the next, so that it moves as one thing: how fast it was going, where its feet stand,
 * what a landing left in its knees, and how it held itself. Each way of moving is worked out as it is; going from one to another
 * takes what is still between them along and lets it die away, so nothing jumps. All of it runs on seconds, not frames.
 * <p>
 * It is about looks alone: nothing that happens in the world may read it. Main thread only.
 */
final class Motion {

    /** Not drawn for longer than this, they start afresh. */
    private static final float FORGETS = 0.4f;
    /** How far a foot may be from where it should stand before it takes a step, in units and radians; and how long a step takes. */
    private static final float STRAYS = 2.6f;
    private static final float TWISTS = 0.5f;
    private static final float STEP = 0.24f;
    /** In the air for no longer than this they are still walking: down a step. */
    private static final float DROPS = 0.16f;
    private static final float GRAVITY = 30;
    /** In the air for longer than this they have trouble staying upright, and after that all of it. */
    private static final float WOBBLES = 0.9f;
    private static final float FLAILS = 2.2f;
    /** From this fast on, blocks a second, the air begins to bear them, and at the second they lie on it. */
    private static final float BEARS = 11;
    private static final float LIES = 21;
    /** Seconds it takes them to lie down on the air; to come upright, when their hands have something to do; and how long they stay so after it. */
    private static final float LAYS = 0.95f;
    private static final float RIGHTS = 0.3f;
    private static final float STAYS = 0.45f;
    /** How far over they lie then, radians. */
    private static final float LEVEL = 1.5f;
    /** From this speed upwards on, blocks a second, somebody who didn't jump is hurled, and so they are altogether; and how far over they are then. */
    private static final float LIFTS = 9;
    private static final float HURLS = 17;
    private static final float SLUNG = 1.12f;
    /** How near its shoulder a hand comes on its way from one thing to another, in units. */
    private static final float CLEAR = 9;

    private final float[] shown = new float[Pose.SIZE];
    private final float[] speeds = new float[Pose.SIZE];
    private final float[] wanted = new float[Pose.SIZE];
    private final float[] off = new float[Pose.SIZE];
    private final float[] offSpeeds = new float[Pose.SIZE];
    private final float[] flat = new float[Pose.SIZE];
    private boolean known;
    private boolean fresh;
    private int key;
    private float quick = 12;
    /** Whether what is taken along has yet to learn how fast it goes against what is wanted now. */
    private boolean learns;

    /** Which way they are on now, as far as it shows; and the last one. */
    private Way way = Way.FOOT;
    private boolean goes;
    /** Whether their feet are where they stood already. */
    private boolean stands;
    private float airborne;
    /** How hard they are at it to stay upright as they fall, 0 to 1, and how far they have come with that. */
    private float balances;
    private float flails;
    /** How far they lie on the air as somebody does who falls free, 0 to 1; whether they have been at that in this fall; and for how long yet they stay upright. */
    private float free;
    /** How far they are hurled up, limbs after the body, 0 to 1. */
    private float hurled;
    /** Whether they have just been, and are still as far over as that left them. */
    private boolean slung;
    private boolean lay;
    private float upright;
    private float yaw;
    private float height;
    private float raised;
    private float raisedSpeed;
    /** How fast they go, along the axes: as it is, nearly, and as it was a moment ago. */
    private final float[] v = new float[3];
    private final float[] slow = new float[3];
    private float turns;
    private float fell;
    private int lead = 1;
    private float phase;
    /** How far they are into climbing or swimming on, from hanging there. */
    private float going;
    private float crawls;
    /** The speed they walk or run as for; and how they fly: what {@link Moves#fly} is told, following what they do as a body can. */
    private float paced;
    private float lies;
    private float both;
    private float flares;
    private float sunk;
    private float backed;
    private float tip;
    private float tipSpeed;
    private float bank;
    private float bankSpeed;
    private float squash;
    private float squashSpeed;
    private float nod;
    private float head;

    // The feet of somebody who stands: 0 the left one, 1 the right.
    private final float[] fx = new float[2];
    private final float[] fz = new float[2];
    private final float[] turned = new float[2];
    private final float[] fromX = new float[2];
    private final float[] fromZ = new float[2];
    private final float[] fromTurn = new float[2];
    /** How far through a step each is, or 1. */
    private final float[] steps = {1, 1};

    /** The way they are on, as far as it shows. */
    Way way() {
        return way;
    }

    /** What they were at before they moved by themselves: they go on from there. */
    void from(Pose p, float yaw) {
        p.read(shown);
        Pose.arms(shown);
        java.util.Arrays.fill(speeds, 0);
        java.util.Arrays.fill(off, 0);
        java.util.Arrays.fill(offSpeeds, 0);
        head = p.look;
        nod = p.nod;
        this.yaw = yaw;
        known = true;
        fresh = false;
        goes = false;
        stands = true;
        key = -1;
        way = Way.FOOT;
        for (int i = 0; i < 2; i++) {
            float[] f = i == 0 ? p.footL : p.footR;
            fx[i] = f[0];
            fz[i] = f[2];
            turned[i] = i == 0 ? p.turnL : p.turnR;
            steps[i] = 1;
        }
    }

    /** Forgets it all. */
    void forget() {
        known = false;
    }

    /** How far up a rope they were that they swing on. */
    private double slungAt = Double.NaN;

    /**
     * Has somebody hold themselves the way they move: all but what their hands do besides.
     *
     * @param unit blocks one of their units is
     */
    void move(Pose p, Stance s, float unit) {
        if (s.sling == null) {
            slungAt = Double.NaN;
        }
        float dt = s.dt;
        fresh = !known || dt <= 0 || dt > FORGETS;
        if (fresh) {
            v[0] = slow[0] = s.vx;
            v[1] = slow[1] = s.vy;
            v[2] = slow[2] = s.vz;
            turns = 0;
            yaw = s.yaw;
            height = s.y;
            raised = raisedSpeed = 0;
            squash = squashSpeed = 0;
            airborne = s.way == Way.AIR ? 1 : 0;
            balances = 0;
            free = upright = hurled = 0;
            lay = slung = false;
            flails = s.t * 6;
            goes = false;
            phase = s.t * 2;
            dt = 0;
        }
        dt = Math.min(dt, 0.1f);
        float turn = turn(s.yaw - yaw);
        yaw = s.yaw;
        if (dt > 0) {
            follow(v, s, 1 - (float) Math.exp(-dt * 18));
            follow(slow, s, 1 - (float) Math.exp(-dt * 5));
            turns += (Math.clamp(turn / dt, -9, 9) - turns) * (1 - (float) Math.exp(-dt * 7));
        }
        float c = Pose.cos(s.yaw);
        float n = Pose.sin(s.yaw);
        float ahead = v[0] * c + v[2] * n;
        float left = v[0] * n - v[2] * c;
        float up = v[1];
        float speed = (float) Math.hypot(ahead, left);
        // How hard they pull away or brake.
        float pullsAhead = (v[0] - slow[0]) * c + (v[2] - slow[2]) * n;
        float pullsLeft = (v[0] - slow[0]) * n - (v[2] - slow[2]) * c;

        Way was = way;
        way = s.way;
        if (way == Way.AIR) {
            if (airborne == 0) {
                lead = Pose.cos(s.step) < 0 ? -1 : 1;
            }
            airborne += dt;
            if (airborne < DROPS && was == Way.FOOT && s.vy < 2.5f && s.vy > -7) {
                way = Way.FOOT;
            }
        } else {
            airborne = 0;
            balances = free = upright = hurled = 0;
            slung = false;
            lay = false;
        }
        if (way == Way.FOOT || way == Way.YIELD || way == Way.COWER) {
            if (was != Way.FOOT && was != Way.YIELD && was != Way.COWER && !fresh) {
                squashSpeed += Math.clamp(-fell * 14, 0, 290);
            }
            fell = 0;
        } else {
            fell = Math.min(s.vy, fell * (float) Math.exp(-dt * 12));
        }
        step(s, dt, unit);
        for (float left_ = dt; left_ > 0; left_ -= 1 / 120f) {
            float h = Math.min(left_, 1 / 120f);
            squashSpeed += (-150 * squash - 18 * squashSpeed) * h;
            squash += squashSpeed * h;
        }

        float cycle = Math.max(8, s.cycle / unit);
        float total = (float) Math.sqrt(speed * speed + up * up);
        float wantsTip = 0;
        float wantsBank = 0;
        float eager = 7;
        boolean walked = goes;
        goes = false;
        boolean stand = false;
        switch (way) {
            case FOOT, YIELD, COWER -> {
                goes = way == Way.FOOT && s.fallen == 0 && (speed > (walked ? 0.3f : 0.55f) || fresh && s.pace > 0.02f);
                float t = s.fallen > 0 ? 0 : s.t;
                if (goes) {
                    float much = Pose.ramp(speed, 0, 1.1f);
                    if (fresh && speed < 0.5f) {
                        speed = 1.4f * s.pace;
                        ahead = speed;
                        much = 1;
                    }
                    // Out of a run they get into a walk within a step, and don't drop into it.
                    paced = fresh || !walked ? speed : paced + (speed - paced) * (1 - (float) Math.exp(-dt * 9));
                    Gait.go(p, s.step, paced, cycle, (float) Math.atan2(left, ahead), much, s.style);
                    // Into it as they set off, back against it as they stop, and over into a turn.
                    float pull = Math.clamp(pullsAhead * 0.06f, -0.32f, 0.3f);
                    p.hipPitch += pull * 0.55f;
                    p.bend += pull * 0.45f;
                    p.nod -= pull * 0.6f;
                    p.swayZ += pull * 5;
                    float round = Math.clamp(speed * turns * 0.012f + -pullsLeft * 0.03f, -0.26f, 0.26f);
                    p.hipRoll += round * 0.5f;
                    p.lean += round * 0.6f;
                    p.swayX -= round * 7;
                } else {
                    Gait.stand(p, t, s.style);
                    if (s.fallen == 0) {
                        feet(p, walked, dt, ahead / unit, left / unit, turn);
                        stand = true;
                    }
                }
                wantsTip = 0;
            }
            case AIR -> {
                Moves.air(p, up, ahead, lead, s.t);
                // Whoever hangs from something open, or is wound in, does neither.
                boolean loose = s.hand != com.example.abyss.item.Kind.UMBRELLA && s.wound <= 0.3f && s.hauls == null;
                upright = s.busy() ? STAYS : Math.max(0, upright - dt);
                float bears = Pose.ramp(airborne, 0.5f, 1.3f) * Pose.ramp(Math.abs(up), BEARS, LIES);
                // What throws them up has them by the body, and the air comes from above: arms and legs are left behind, until they are as slow as those.
                boolean thrown = loose && !s.leaps && upright <= 0;
                float hurls = thrown ? Math.max(Pose.ramp(s.vy, LIFTS, HURLS), hurled > 0.3f ? Pose.ramp(s.vy, -3, 7) : 0) : 0;
                hurled = fresh ? hurls : hurled + Math.clamp(hurls - hurled, -dt / (upright > 0 ? RIGHTS : 0.7f), dt / 0.3f);
                lay = loose && (lay || bears > 0.5f && up < 0 || hurled > 0.6f);
                // Once they lie they stay so for as long as they fall; for whatever their hands are to do they come upright, and lie down again after it.
                boolean lies = lay && upright <= 0 && s.vy < 2;
                free = fresh ? lies ? 1 : 0 : Math.clamp(free + (lies ? dt / LAYS : -dt / RIGHTS), 0, 1);
                float falls = loose ? Pose.ramp(airborne, WOBBLES, FLAILS) * (1 - free) * (1 - hurled) * (lies ? 0 : 1) : 0;
                balances += (falls - balances) * (1 - (float) Math.exp(-dt * 6));
                flails += dt * Pose.mix(3.4f, 5, Pose.ramp(Math.abs(up), 5, 40));
                if (balances > 0.002f) {
                    // Over this way and that, never the same way twice, and caught again.
                    float over = 0.62f * Pose.sin(flails * 0.31) + 0.38f * Pose.sin(flails * 0.53 + 2);
                    float aside = 0.6f * Pose.sin(flails * 0.37 + 1) + 0.4f * Pose.sin(flails * 0.67 + 4);
                    Moves.balance(p, balances, flails, over, aside);
                    wantsTip = 0.14f * over * balances;
                    wantsBank = 0.12f * aside * balances;
                }
                slung = (slung || hurled > 0.6f) && upright <= 0 && free < 1;
                if (hurled > 0 || slung) {
                    // Slung about by it: over further and back, and round to one side and the other.
                    float over = slung ? 1 : Pose.ease(hurled);
                    Moves.hurled(p, Pose.ease(hurled), Pose.ramp(up, HURLS, 55), s.t);
                    wantsTip = Pose.mix(wantsTip, SLUNG + 0.24f * Pose.sin(s.t * 1.9), over);
                    wantsBank = Pose.mix(wantsBank, 0.3f * Pose.sin(s.t * 1.4 + 1) + 0.1f * Pose.sin(s.t * 3.7), over);
                }
                if (free > 0) {
                    // They steer with it, a little to one side and to the other, and never lie quite still.
                    float steers = 0.6f * Pose.sin(s.t * 0.9) + 0.4f * Pose.sin(s.t * 1.7 + 2);
                    float over = Pose.ease(Pose.ramp(free, 0.12f, 1));
                    Moves.free(p, free, steers, Pose.ramp(Math.abs(up), BEARS, 60), s.t);
                    wantsTip = Pose.mix(wantsTip, LEVEL + 0.06f * Pose.sin(s.t * 1.3 + 1), over);
                    wantsBank = Pose.mix(wantsBank, 0.13f * steers + Math.clamp(-turns * 0.12f, -0.4f, 0.4f), over);
                }
                eager = hurled > 0.05f ? 9 : lay ? 14 : 7;
            }
            case ROLL -> Moves.roll(p, s.rolled, s.stumbles);
            case CLIMB -> {
                phase += up * dt / Moves.ROPE * 2 * (float) Math.PI;
                Moves.rope(p, phase, gets(Math.abs(up), dt), Pose.ramp(-up, 4, 6.5f), Moves.ROPE / unit, s.t);
                p.ahead = s.holds / unit - 8; // their hands are on it, wherever it is
            }
            case OVER -> Moves.over(p, s.heaves, s.edgeUp / unit, s.edgeAhead / unit, s.holds / unit);
            case CLING -> {
                float along = Math.max(0.05f, (float) Math.hypot(left, up));
                phase += along * dt / Moves.WALL * 2 * (float) Math.PI;
                Moves.wall(p, phase, gets(along, dt), left / along, up / along, Moves.WALL / unit, s.t);
                // Over rubble rather than up a wall: on all fours.
                wantsTip = 0.75f * Pose.ramp(ahead, 0.7f, 1.4f);
            }
            case HANG -> {
                if (s.sling != null) {
                    // All of them hangs along it, whichever way it goes, and they go up it hand over hand.
                    float went = Double.isNaN(slungAt) || fresh || Math.abs(s.slungAt - slungAt) > 1 ? 0 : (float) (s.slungAt - slungAt);
                    slungAt = s.slungAt;
                    phase += went / Moves.ROPE * 2 * (float) Math.PI;
                    float rate = dt > 0 ? went / dt : 0;
                    Moves.rope(p, phase, gets(Math.abs(rate), dt), Pose.ramp(-rate, 4, 6.5f), Moves.ROPE / unit, s.t);
                    float over = s.sling[0] * c + s.sling[2] * n;
                    float aside = s.sling[0] * n - s.sling[2] * c;
                    wantsTip = (float) Math.asin(Math.clamp(over, -1, 1));
                    wantsBank = (float) Math.atan2(-aside, Math.max(0.05f, s.sling[1]));
                    // Their legs trail behind them a little, and swing out ahead as they come up.
                    float trails = Math.clamp(-ahead * 0.35f, -5, 5);
                    for (float[] foot : new float[][]{p.footL, p.footR}) {
                        foot[2] += trails;
                    }
                    eager = 13;
                    break;
                }
                phase += speed * dt / Moves.ROPE * 2 * (float) Math.PI;
                Moves.hang(p, phase, gets(speed, dt), Moves.ROPE / unit, s.t);
            }
            case FLY -> {
                float stretched = 1 - (float) Math.exp(-total * total / 60);
                float sinks = Pose.ramp(-up / Math.max(1, total), 0.72f, 0.95f) * (1 - Pose.ramp(total, 17, 27));
                float backs = Pose.ramp(-ahead / Math.max(1, total), 0.1f, 0.6f);
                float angle = (float) Math.atan2(Math.max(0, ahead) + 0.35f * Math.abs(left), up);
                if (up < 0 && ahead <= 0) {
                    angle = Math.min(angle, (float) Math.PI);
                }
                wantsTip = (1 - (float) Math.exp(-total / 8.5f)) * angle * (1 - sinks) * (1 - backs) - 0.42f * backs * stretched;
                wantsBank = Math.clamp((float) Math.atan(speed * turns / GRAVITY * 1.4f), -1.15f, 1.15f) - 0.3f * Math.clamp(left / 10, -1, 1);
                eager = 6;
                float was3 = (float) Math.sqrt(slow[0] * slow[0] + slow[1] * slow[1] + slow[2] * slow[2]);
                float brakes = Pose.ramp(was3 - total, 1.5f, 8) * Pose.ramp(was3, 3, 9) * (1 - backs);
                wantsTip -= 0.45f * brakes;
                float k = fresh || was != Way.FLY ? 1 : 1 - (float) Math.exp(-dt * 6.5f);
                lies += (stretched * (1 - sinks) * (1 - backs) - lies) * k;
                both += (Pose.ramp(total, 26, 48) * (1 - sinks) - both) * k;
                flares += (brakes - flares) * k;
                sunk += (sinks - sunk) * k;
                backed += (backs * stretched - backed) * k;
                Moves.fly(p, lies, Math.max(0, tip), both, flares, sunk, backed,
                        s.hand != null || s.rightHeld ? 1 : -1, s.t);
            }
            case GLIDE -> {
                float fast = Pose.ramp(total, 17, 40);
                Moves.glide(p, tip, fast, s.t);
                // They lie along their wing: nose down in a dive, and all but upright to brake.
                wantsTip = (Float.isNaN(s.nose) ? (float) Math.atan2(Math.max(2, ahead), up + 2) : (float) Math.PI / 2 - s.nose) - 0.08f;
                wantsBank = Math.clamp((float) Math.atan(speed * turns / GRAVITY * 1.3f), -1, 1);
                eager = 5;
            }
            case SWIM -> {
                float swims = s.sinks ? 0 : gets(total - 0.4f, dt); // who sinks goes down feet first, whatever their arms do
                float crawl = Pose.ramp(speed, 3.7f, 4.6f);
                // From the one stroke to the other in a stroke or so, however soon they lose their speed in the water.
                crawls = fresh || was != Way.SWIM ? crawl : crawls + (crawl - crawls) * (1 - (float) Math.exp(-dt * 4));
                crawl = crawls;
                phase += dt * (Pose.mix(5, 6.3f, crawl) + Math.clamp(total - 5, 0, 3)) * swims;
                p.bank = 0;
                Moves.swim(p, swims, crawl, tip, phase, s.t);
                wantsTip = swims * Math.clamp((float) Math.atan2(Math.max(0, ahead) + 0.4f * Math.abs(left), up) - 0.12f, 0, 2.7f) + 0.1f;
                wantsBank = Math.clamp(turns * 0.12f, -0.5f, 0.5f);
                // Lying in it they are at the top of it, where standing in it only their head was.
                float deep = s.depth / unit;
                p.rise += Math.clamp(deep - 31, 0, 22) * swims * (1 - Pose.ramp(deep, 58, 72)) * Pose.ramp(tip, 0.4f, 1.1f);
                eager = 5;
            }
        }
        stands = stand;
        if (fresh) {
            tip = wantsTip;
            bank = wantsBank;
            tipSpeed = bankSpeed = 0;
            if (way == Way.FLY || way == Way.GLIDE || way == Way.SWIM) {
                p.nod = -Math.min(1.15f, Math.max(0, tip) * 0.8f);
            }
        } else if (dt > 0) {
            // Coming out of a dive or into one they go over smoothly.
            float e = (float) Math.exp(-eager * dt);
            float d = tip - wantsTip;
            float j = (tipSpeed + eager * d) * dt;
            tip = wantsTip + (d + j) * e;
            tipSpeed = (tipSpeed - eager * j) * e;
            d = bank - wantsBank;
            j = (bankSpeed + eager * d) * dt;
            bank = wantsBank + (d + j) * e;
            bankSpeed = (bankSpeed - eager * j) * e;
        }
        p.tip += tip;
        p.bank += bank;
        p.rise += raised;
        if (way == Way.FOOT || way == Way.YIELD || way == Way.COWER) {
            float q = Math.clamp(squash, -1.5f, 11);
            p.drop += q;
            p.bend += 0.03f * q;
            p.nod -= 0.012f * q;
            p.swayZ -= 0.25f * Math.max(0, q);
            float out = Math.max(0, q);
            p.left[0] += 0.45f * out;
            p.right[0] -= 0.45f * out;
            p.left[1] += 0.5f * out;
            p.right[1] += 0.5f * out;
            p.left[2] += 0.35f * out;
            p.right[2] += 0.35f * out;
            p.pack += 0.12f * squashSpeed / 13;
        }
    }

    /** Lets them get into it, and out of it again. */
    private float gets(float speed, float dt) {
        float to = Pose.ramp(speed, 0.1f, 1.1f);
        going = fresh ? to : going + (to - going) * (1 - (float) Math.exp(-dt * 8));
        return going;
    }

    private void follow(float[] v, Stance s, float k) {
        v[0] += (s.vx - v[0]) * k;
        v[1] += (s.vy - v[1]) * k;
        v[2] += (s.vz - v[2]) * k;
    }

    static float turn(float a) {
        return (float) Math.IEEEremainder(a, 2 * Math.PI);
    }

    /** Up or down a step at once their feet are where they are; the body follows. */
    private void step(Stance s, float dt, float unit) {
        float by = s.y - height - s.vy * dt;
        height = s.y;
        if (dt > 0 && way == Way.FOOT && Math.abs(by) > Math.max(0.05f, 4 * dt) && Math.abs(by) < 1.6f) {
            raised = Math.clamp(raised - by / unit, -36, 36);
        }
        float e = (float) Math.exp(-19 * dt);
        float j = (raisedSpeed + 19 * raised) * dt;
        raised = (raised + j) * e;
        raisedSpeed = (raisedSpeed - 19 * j) * e;
    }

    /**
     * Has the feet of somebody who stands stay where they are, and step after when that is no longer under them: one at a time.
     *
     * @param walked whether they have only just stopped
     * @param ahead  how fast the body goes, units a second; and to the {@code left}; and how far it has turned
     */
    private void feet(Pose p, boolean walked, float dt, float ahead, float left, float turn) {
        if (fresh) {
            for (int i = 0; i < 2; i++) {
                float[] f = i == 0 ? p.footL : p.footR;
                fx[i] = f[0];
                fz[i] = f[2];
                turned[i] = i == 0 ? p.turnL : p.turnR;
                steps[i] = 1;
            }
            return;
        }
        if (!stands) {
            // They come to stand: with their feet where those are, but not further off than one can stand.
            for (int i = 0; i < 2; i++) {
                float[] f = i == 0 ? p.footL : p.footR;
                int at = Pose.FEET + 3 * i;
                fx[i] = f[0] + Math.clamp(shown[at] - f[0], -4, 4);
                fz[i] = f[2] + Math.clamp(shown[at + 2] - f[2], -11, 11);
                turned[i] = Math.clamp(shown[14 + i], -0.7f, 0.7f);
                steps[i] = 1;
                if (walked && shown[at + 1] > 4.6f) {
                    begin(i);
                }
            }
        }
        float c = Pose.cos(turn);
        float s = Pose.sin(turn);
        for (int i = 0; i < 2; i++) {
            // The ground goes by under them.
            float x = fx[i] - left * dt;
            float z = fz[i] - ahead * dt;
            fx[i] = x * c + z * s;
            fz[i] = z * c - x * s;
            turned[i] += turn;
            x = fromX[i] - left * dt;
            z = fromZ[i] - ahead * dt;
            fromX[i] = x * c + z * s;
            fromZ[i] = z * c - x * s;
            fromTurn[i] += turn;
        }
        if (steps[0] >= 1 && steps[1] >= 1) {
            float l = strays(p, 0);
            float r = strays(p, 1);
            if (Math.max(l, r) > 1) {
                begin(l > r ? 0 : 1);
            }
        }
        for (int i = 0; i < 2; i++) {
            float[] f = i == 0 ? p.footL : p.footR;
            float turnTo = i == 0 ? p.turnL : p.turnR;
            float y = 3;
            float toe = 0;
            if (steps[i] < 1) {
                steps[i] = Math.min(1, steps[i] + dt / STEP);
                float w = steps[i];
                float k = Pose.ease(w);
                float dx = f[0] - fromX[i];
                float dz = f[2] - fromZ[i];
                fx[i] = fromX[i] + dx * k;
                fz[i] = fromZ[i] + dz * k;
                turned[i] = fromTurn[i] + (turnTo - fromTurn[i]) * k;
                float arc = Pose.sin(Math.PI * w);
                y += arc * (1.2f + Math.min(3, 0.2f * (float) Math.hypot(dx, dz)));
                toe = 0.4f * Pose.sin(2 * Math.PI * w) * (1 - w);
            }
            f[0] = fx[i];
            f[1] = y;
            f[2] = fz[i];
            if (i == 0) {
                p.turnL = turned[i];
                p.toeL = toe;
            } else {
                p.turnR = turned[i];
                p.toeR = toe;
            }
        }
        p.reach(1, 1);
    }

    private void begin(int i) {
        steps[i] = 0;
        fromX[i] = fx[i];
        fromZ[i] = fz[i];
        fromTurn[i] = turned[i];
    }

    /** How far a foot is from where it should be, over 1 for too far. */
    private float strays(Pose p, int i) {
        float[] f = i == 0 ? p.footL : p.footR;
        return Math.max((float) Math.hypot(f[0] - fx[i], f[2] - fz[i]) / STRAYS, Math.abs(turned[i] - (i == 0 ? p.turnL : p.turnR)) / TWISTS);
    }

    /** Whether they are walking or running, and not on their way to standing. */
    boolean goes() {
        return goes;
    }

    /**
     * Brings what is wanted now together with what was shown last. Whenever they begin something else, what is between the two is taken along
     * and dies away, as fast as suits what they begin.
     */
    void blend(Pose p, Stance s) {
        boolean blow = s.blow >= 0 && s.blow < 1;
        int on = way.ordinal() | (goes ? 1 : 0) << 8 | (way == Way.FOOT && !goes ? 1 : 0) << 9 | (s.doing == null ? 0 : 1 + s.doing.ordinal()) << 10;
        on |= (s.hand == null ? 0 : 1 + s.hand.ordinal()) << 17;
        on |= s.down > 0 ? 1 << 16 : 0;
        on |= (blow ? 1 : 0) << 27 | (s.leftHeld ? 1 : 0) << 28 | (s.rightHeld ? 1 : 0) << 29;
        p.nod += nod(s);
        p.look += head;
        mix(p, on, quick(on, blow), Math.min(s.dt, 0.1f));
    }

    /** The head follows what they look at, a little late. */
    private float nod(Stance s) {
        float k = fresh ? 1 : 1 - (float) Math.exp(-Math.min(s.dt, 0.1f) * 16);
        nod += (s.nod - nod) * k;
        head += (s.head - head) * k;
        return nod;
    }

    private float quick(int on, boolean blow) {
        int was = key & 255;
        if (blow || key >> 27 != on >> 27) {
            return blow ? 27 : 13;
        }
        return switch (way) {
            case AIR -> 17;
            case ROLL -> 26;
            case FLY -> was == Way.AIR.ordinal() || was == Way.FOOT.ordinal() ? 6.5f : 8;
            case GLIDE, SWIM -> 7;
            case HANG -> 8;
            case CLIMB, CLING -> 11;
            case OVER -> 20;
            case FOOT -> was == Way.FLY.ordinal() || was == Way.GLIDE.ordinal() || was == Way.SWIM.ordinal() ? 10 : was == Way.AIR.ordinal() ? 19 : goes ? 14 : 12;
            default -> 11;
        };
    }

    /** The same for a pose of a timetable's, after somebody has gone back to theirs. {@code on}: a number for what they do. */
    void ease(Pose p, int on, float dt) {
        fresh = !known || dt <= 0 || dt > FORGETS;
        mix(p, on | 1 << 30, 9, Math.min(dt, 0.1f));
    }

    /** How far one of the numbers went: an arm that has swung right round is where it was. */
    private static float went(int i, float from, float to) {
        return i == 1 || i == 4 ? turn(to - from) : to - from;
    }

    private void mix(Pose p, int on, float quicker, float dt) {
        p.read(flat);
        Pose.arms(flat);
        if (fresh) {
            java.util.Arrays.fill(off, 0);
            java.util.Arrays.fill(offSpeeds, 0);
            java.util.Arrays.fill(speeds, 0);
            learns = false;
        } else if (on != key) {
            for (int i = 0; i < Pose.SIZE; i++) {
                off[i] = shown[i] + speeds[i] * dt - flat[i];
                offSpeeds[i] = 0;
            }
            quick = quicker;
            learns = true;
        } else if (dt > 0) {
            if (learns) {
                // What is wanted moves too: only the rest is taken along.
                for (int i = 0; i < Pose.SIZE; i++) {
                    float most = i < Pose.FEET ? 14 : i < Pose.FEET + 6 ? 130 : 6;
                    offSpeeds[i] = Math.clamp(speeds[i] - went(i, wanted[i], flat[i]) / dt, -most, most);
                }
                learns = false;
            }
            float e = (float) Math.exp(-quick * dt);
            for (int i = 0; i < Pose.SIZE; i++) {
                float j = (offSpeeds[i] + quick * off[i]) * dt;
                off[i] = (off[i] + j) * e;
                offSpeeds[i] = (offSpeeds[i] - quick * j) * e;
            }
        }
        key = on;
        for (int i = 0; i < Pose.SIZE; i++) {
            wanted[i] = flat[i];
            float now = flat[i] + off[i];
            if (!fresh && (i == 2 || i == 5)) {
                // On its way past the shoulder a hand keeps clear of it, or the elbow would flip over.
                now = Math.max(now, Math.min(flat[i], CLEAR));
            }
            if (dt > 0 && !fresh) {
                speeds[i] = went(i, shown[i], now) / dt;
            }
            shown[i] = now;
        }
        known = true;
        if (!fresh) {
            System.arraycopy(shown, 0, flat, 0, Pose.SIZE);
            Pose.hands(flat);
            p.write(flat);
        }
    }
}
