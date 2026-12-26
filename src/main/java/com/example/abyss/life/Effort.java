package com.example.abyss.life;

import static com.example.abyss.life.Pose.ease;
import static com.example.abyss.life.Pose.mix;
import static com.example.abyss.life.Pose.ramp;
import static com.example.abyss.life.Pose.sin;
import static com.example.abyss.life.Pose.toward;

/**
 * What somebody's whole body does while they use something that takes all of them, over and above the arm that holds it: they lean back against a weight that circles them,
 * haul a line in hand over hand, are thrown back by a wind they let go. Whoever moves them says what goes on ({@link #begins}, {@link #keeps}); how it looks from outside is
 * here, and down their own arms in {@link Puppet}.
 */
public final class Effort {

    /** What they are at. */
    public enum Does {
        /** Something heavy goes round them on a chain, and they round with it. */
        WHIRLS,
        /** It has left their hands, and has them half after it. */
        HURLED,
        /** They pull something in along a line. */
        HAULS,
        /** A rope is taken in, pull after pull, into the coil in their other hand. */
        SPOOLS,
        /** The line pulls them. */
        YANKED,
        /** An empty hand straight out at somebody. */
        POINTS,
        /** Something light is flung off the fingers, out to the side. */
        FLICKS,
        /** A hand is held out for what is coming back to it. */
        REACHES,
        /** It is in the hand, and swings the arm back. */
        CAUGHT,
        /** What they threw has turned them right round. */
        SPINS,
        /** A whole wind goes out between their hands. */
        BLOWS,
        /** Before a charge: a foot scrapes at the ground, the head goes down. */
        PAWS,
        /** Head first, and nothing held back. */
        RAMS,
        /** What they ran into didn't give. */
        STUNNED,
        /** Something that takes both arms is thrown down before them. */
        HEAVES,
        /** What they hold trembles with what it has kept. */
        SHAKES,
        /** A hook goes round beside them on a short length of rope. */
        TWIRLS,
        /** It is let go, up and away from under the hand. */
        LOBS,
        /** Both hands go down into something that has grown over the ground, and wrench it loose. */
        TEARS
    }

    private static final Does[] ALL = Does.values();
    private static final int MANY = ALL.length;
    /** Seconds each of them lasts that begins once and is over by itself; 0 for those that go on for as long as they are kept up. */
    private static final float[] LASTS = new float[MANY];
    private static final float TURN = 2 * (float) Math.PI;
    /** How fast it has to go round them until they go round with it, 0 to 1. */
    private static final float CATCHES = 0.24f;
    /** How long somebody goes on round who has let go of a Crescent, and how long the wind in a bottle blows, as long as {@code art.Gale} does. */
    private static final float ROUND = 0.62f;
    public static final float BLOWS = 0.95f;
    /** How long they gather themselves to throw something down with both arms, before it leaves them. */
    public static final float GATHERS = 0.24f;
    /** How long their hands take down into what has grown there, before it gives. */
    public static final float GRIPS = 0.26f;

    static {
        LASTS[Does.HURLED.ordinal()] = 1.1f;
        LASTS[Does.POINTS.ordinal()] = 0.7f;
        LASTS[Does.FLICKS.ordinal()] = 0.42f;
        LASTS[Does.CAUGHT.ordinal()] = 0.6f;
        LASTS[Does.SPINS.ordinal()] = ROUND;
        LASTS[Does.BLOWS.ordinal()] = BLOWS + 0.55f;
        LASTS[Does.STUNNED.ordinal()] = 1.3f;
        LASTS[Does.HEAVES.ordinal()] = GATHERS + 0.6f;
        LASTS[Does.LOBS.ordinal()] = 0.95f;
        LASTS[Does.TEARS.ordinal()] = GRIPS + 0.5f;
    }

    private final float[] how = new float[MANY];
    private final float[] since = new float[MANY];
    private final boolean[] kept = new boolean[MANY];

    /** Where what circles them is, radians as the world has it, how fast it goes, radians a second and below 0 for round to the left, and how far it has been got up, 0 to 1. */
    private float round;
    private float fast;
    private float charge;
    /** How far they are turned from where they are looking, radians; and how far it is that they go round with it. */
    private float spun;
    private float locks;
    /** How far what circled them has gone since the chain came tight, in seconds; or -1. */
    private float tight = -1;

    /** Which way their line goes, in the world, one long; how much of it has gone through their hands, in handfuls; and whether they are pulled off their feet. */
    private final float[] line = {1, 0, 0};
    private float hauled;
    private float lifted;
    private boolean air;
    /** Which side the last one was flung off to: 1 for the left. */
    private int flicked = -1;
    private float shakes;
    /** How full what they let blow was, 0 to 1. */
    private float full = 1;
    private float t;

    public Effort() {
        java.util.Arrays.fill(since, -1);
    }

    // ------------------------------------------------------------------ what goes on

    /** It begins now, and is over by itself. */
    public void begins(Does d) {
        since[d.ordinal()] = 0;
        if (d == Does.FLICKS) {
            flicked = -flicked;
        } else if (d == Does.HURLED) {
            tight = -1;
        }
    }

    /** It goes on for as long as this is said every tick. */
    public void keeps(Does d) {
        kept[d.ordinal()] = true;
    }

    /** What goes round them is there by now, that fast, and so far got up. */
    public void circles(double at, double fast, float charge) {
        keeps(Does.WHIRLS);
        round = (float) at;
        this.fast = (float) fast;
        this.charge = charge;
    }

    /** Where a hook is on its way round beside them, radians, 0 straight ahead and up a quarter on, and how fast it has got, 0 to 1. */
    public void twirls(double at, float fast) {
        keeps(Does.TWIRLS);
        round = (float) at;
        charge = fast;
    }

    /** How far ahead and how far up of where it is held the hand is that swings it, each -1 to 1: it goes a little before the hook. */
    float[] leads() {
        float a = round + 0.7f;
        return new float[]{Pose.cos(a), sin(a)};
    }

    /** How far through its throw the arm is, 0 to 1. */
    float lobs() {
        float at = since(Does.LOBS);
        return at < 0 ? 0 : ease(at / 0.2f);
    }

    /** What they let go of has come to the end of its chain, and jerks them after it. */
    public void jerks() {
        tight = 0;
    }

    /** They have hold of a line that goes that way, and have pulled so much more of it in, in blocks; or it has pulled them. */
    public void hauls(double dx, double dy, double dz, double blocks, boolean yanked, boolean air) {
        keeps(yanked ? Does.YANKED : Does.HAULS);
        line[0] = (float) dx;
        line[1] = (float) dy;
        line[2] = (float) dz;
        hauled += (float) blocks / 0.62f;
        this.air = air;
    }

    /** The part of a pull in which the hand comes in with the rope. */
    public static final float PULLS = 0.6f;
    /** Where in a pull the hand is, 0 to 1, how much weight there is on the rope, and how much of that they have leant back against by now. */
    private float stroke;
    private float load;
    private float leans;

    /** They take in a rope that goes that way: where in a pull they are, 0 to 1, and how hard it is, 0 to 1. */
    public void spools(double dx, double dy, double dz, double stroke, double load) {
        keeps(Does.SPOOLS);
        line[0] = (float) dx;
        line[1] = (float) dy;
        line[2] = (float) dz;
        this.stroke = (float) stroke;
        this.load = (float) load;
    }

    /** How far out along the rope the hand is that pulls, 0 to 1, and how far off it on its way out, 0 to 1. */
    float[] strokes() {
        if (stroke < PULLS) {
            return new float[]{1 - ease(stroke / PULLS), 0};
        }
        float u = (stroke - PULLS) / (1 - PULLS);
        return new float[]{ease(u), sin(u * Math.PI)};
    }

    public void blows(float full) {
        this.full = full;
        begins(Does.BLOWS);
    }

    /** How much of what they hold wants out, 0 to 1. */
    public void shakes(float much) {
        shakes = much;
        if (much > 0) {
            keeps(Does.SHAKES);
        }
    }

    /** Whether they are at any of it, but for what only trembles in their hand. */
    boolean busy() {
        for (int i = 0; i < MANY; i++) {
            if (i != Does.SHAKES.ordinal() && since[i] >= 0) {
                return true;
            }
        }
        return false;
    }

    /** They have to stop at once, whatever it is. */
    public void stops() {
        java.util.Arrays.fill(how, 0);
        java.util.Arrays.fill(since, -1);
        java.util.Arrays.fill(kept, false);
        spun = locks = lifted = 0;
        tight = -1;
    }

    public void tick(float dt) {
        t += dt;
        for (int i = 0; i < MANY; i++) {
            if (LASTS[i] > 0) {
                if (since[i] >= 0 && (since[i] += dt) >= LASTS[i]) {
                    since[i] = -1;
                }
            } else {
                boolean on = kept[i];
                how[i] = Math.clamp(how[i] + (on ? dt / 0.16f : -dt / 0.26f), 0, 1);
                since[i] = on || how[i] > 0 ? Math.max(0, since[i]) + dt : -1; // it goes on while it fades
            }
        }
        tight = tight < 0 || since[Does.HURLED.ordinal()] < 0 ? -1 : tight + dt;
        lifted = Math.clamp(lifted + (kept[Does.YANKED.ordinal()] && air ? dt / 0.14f : -dt / 0.22f), 0, 1);
        leans += ((kept[Does.SPOOLS.ordinal()] ? load : 0) - leans) * (1 - (float) Math.exp(-dt * 8));
        turns(dt);
        java.util.Arrays.fill(kept, false);
    }

    /** They are caught up by what circles them, and go round as fast as it does; and when it is gone they come round to where they look. */
    private void turns(float dt) {
        boolean goes = kept[Does.WHIRLS.ordinal()] && charge > CATCHES;
        locks = Math.clamp(locks + (goes ? dt / 0.7f : -dt / 0.12f), 0, 1);
        if (!goes) {
            float to = (float) Math.floor((spun + 0.6f) / TURN) * TURN; // on round, and never back the other way
            spun += (to - spun) * Math.min(1, dt * 13);
            if (Math.abs(to - spun) < 0.004f) {
                spun = 0;
            }
        }
    }

    /** The same while it goes: {@code yaw} is where they look, radians. */
    public void follows(double yaw, float dt) {
        if (locks <= 0 || how[Does.WHIRLS.ordinal()] <= 0 || charge <= CATCHES) {
            return;
        }
        float k = ease(locks);
        float off = (float) Math.IEEEremainder(round - yaw - spun, TURN);
        spun += fast * k * dt + off * Math.min(1, 9 * k * k * dt);
    }

    // ------------------------------------------------------------------ how much of it there is

    /** How much of something there is just now, 0 to 1. */
    public float of(Does d) {
        int i = d.ordinal();
        if (LASTS[i] <= 0) {
            return ease(how[i]);
        }
        return since[i] < 0 ? 0 : ease(since[i] / 0.07f) * (1 - ramp(since[i] / LASTS[i], 0.6f, 1));
    }

    /** How much of them it takes, whatever it is, 0 to 1: something that only trembles in a hand takes none of them. */
    float works() {
        float most = 0;
        for (Does d : ALL) {
            most = Math.max(most, d == Does.SHAKES || d == Does.STUNNED ? 0 : of(d));
        }
        return most;
    }

    /** Seconds since it began, or -1. */
    public float since(Does d) {
        return since[d.ordinal()];
    }

    /** How far they are turned from where they look, radians: to the right. */
    public float spun() {
        float s = since[Does.SPINS.ordinal()];
        float on = s < 0 ? 0 : -wheels * TURN * ease(s / ROUND);
        float line = kept(Does.HAULS) + kept(Does.YANKED) + kept(Does.SPOOLS);
        return spun + on + (line > 0 ? aside * Math.min(1, line) : 0);
    }

    private float kept(Does d) {
        return ease(how[d.ordinal()]);
    }

    /** Which way what they threw turns them round: 1 for to the left. */
    private int wheels = 1;

    public void wheels(boolean left) {
        wheels = left ? 1 : -1;
        begins(Does.SPINS);
    }

    /** How far off where they look their line goes: they stand along it. */
    private float aside;

    /** {@code yaw}: where they look, radians. */
    public void along(double yaw) {
        aside = Math.hypot(line[0], line[2]) < 0.25 ? 0 : Math.clamp((float) Math.IEEEremainder(Math.atan2(line[2], line[0]) - yaw, TURN), -1.5f, 1.5f);
    }

    /** Which way their line goes. */
    float[] line() {
        return line;
    }

    /** How far out along the line a hand is that takes its turn, 0 to 1, and how far off the line, 0 to 1: it is pulled in slowly, and is quickly out again. */
    float[] grabs(int hand) {
        float u = hauled + (hand > 0 ? 0 : 0.5f);
        u -= (float) Math.floor(u);
        return u < 0.62f ? new float[]{1 - u / 0.62f, 0} : new float[]{ease((u - 0.62f) / 0.38f), sin((u - 0.62f) / 0.38f * Math.PI)};
    }

    /** How hard the wind is that goes out between their hands, 0 to 1. */
    float gale() {
        float s = since[Does.BLOWS.ordinal()];
        return s < 0 || s > BLOWS ? 0 : Math.min(1, s / 0.04f) * (1 - ramp(s / BLOWS, 0.45f, 1)) * (0.4f + 0.6f * full);
    }

    float full() {
        return full;
    }

    float shaking() {
        return of(Does.SHAKES) * shakes;
    }

    int flicked() {
        return flicked;
    }

    /** How hard the chain jerks them just now, 0 to 1. */
    float jerked() {
        return tight < 0 ? 0 : Math.min(1, tight / 0.05f) * (float) Math.exp(-tight * 5);
    }

    /** How far they go round with what circles them, 0 to 1. */
    public float spins() {
        return ease(locks) * of(Does.WHIRLS);
    }

    // ------------------------------------------------------------------ the arm that holds it

    /** Turns what a swing says of the hand and what is in it, for somebody who goes round with it: it is ahead of them then, and both hands are on it. */
    void holds(float[] p) {
        float k = spins();
        if (k <= 0) {
            return;
        }
        for (int i = Swing.HAND; i <= Swing.SPINE; i += 3) {
            float c = Pose.cos(spun);
            float s = sin(spun);
            float x = p[i];
            float z = p[i + 2];
            p[i] = x * c + z * s;
            p[i + 2] = z * c - x * s;
        }
        float low = 1.5f * charge;
        to(p, Swing.HAND, -1.5f, 45 - low, 19.5f, k);
        to(p, Swing.BLADE, 0, 0.06f, 1, k);
        to(p, Swing.SPINE, 0, 1, 0, k);
        to(p, Swing.OTHER, 3, 44.5f - low, 17.5f, k);
        p[Swing.TWIST] *= 1 - k;
    }

    private static void to(float[] p, int at, float x, float y, float z, float k) {
        p[at] += (x - p[at]) * k;
        p[at + 1] += (y - p[at + 1]) * k;
        p[at + 2] += (z - p[at + 2]) * k;
    }

    // ------------------------------------------------------------------ the body

    /** All of it, on how they stand otherwise. {@code foot}: whether they are on their feet, and {@code still} that they walk nowhere of themselves. */
    void shapes(Pose p, Stance s, boolean foot, boolean still) {
        facing = s.yaw;
        whirls(p, foot, still);
        hurled(p, s, foot);
        spooled(p, foot, still);
        hauls(p, foot, still);
        yanked(p, foot);
        points(p, s, still);
        flicks(p);
        reaches(p, still);
        spins(p, foot);
        blows(p, foot);
        paws(p, still);
        rams(p);
        stunned(p, foot);
        heaves(p, s, still);
        twirled(p, s, still);
        lobbed(p, s, still);
        tears(p, still);
        float j = shaking();
        if (j > 0) {
            for (int i = 0; i < 3; i++) {
                p.right[i] += 0.9f * j * Stance.tremble(t, i);
                p.left[i] += 0.5f * j * Stance.tremble(t, i + 5);
            }
            p.lean += 0.012f * j * Stance.tremble(t, 11);
        }
    }

    /** At first they only sway against it; and then they hang off it backwards, both arms out, and go round on their heels. */
    private void whirls(Pose p, boolean foot, boolean still) {
        float k = of(Does.WHIRLS);
        if (k <= 0) {
            return;
        }
        float goes = spins();
        float sways = k * (1 - goes) * (0.45f + charge);
        float a = round - facing;
        // Away from where it is, hips first.
        p.lean -= 0.16f * sin(a) * sways;
        p.bend -= 0.17f * Pose.cos(a) * sways;
        p.swayX += 2.6f * sin(a) * sways;
        p.swayZ -= 2 * Pose.cos(a) * sways;
        if (still) {
            p.drop += 2.4f * k;
            toward(p.footL, 6.2f, p.footL[1], 3.5f, k * (1 - goes));
            toward(p.footR, -6.4f, p.footR[1], -3.5f, k * (1 - goes));
        }
        if (goes <= 0) {
            if (still) {
                p.reach(1, 1);
            }
            return;
        }
        float hard = 0.55f + 0.45f * charge;
        p.bend = mix(p.bend, -0.52f * hard, goes);
        p.lean = mix(p.lean, 0.06f * sin(spun), goes);
        p.nod += 0.34f * hard * goes; // the eyes stay on it
        p.look *= 1 - goes;
        p.hem += 0.42f * hard * goes;
        p.pack += 0.9f * hard * goes;
        if (!foot) {
            legs(p, 4, 9, 6 * hard, -4.4f, 6, 9 * hard, goes); // out from under them, towards what they hang off
        }
        if (!still) {
            return;
        }
        // The one foot is what they turn on, and the other comes round after it, once each time.
        float up = Math.max(0, sin(spun + 0.6f));
        p.swayZ = mix(p.swayZ, 4.5f * hard, goes);
        p.drop = mix(p.drop, 8.5f * hard, goes);
        toward(p.footL, 3.4f, 2.6f, 8.5f * hard, goes);
        toward(p.footR, -4.6f - 1.5f * up, 2.6f + 4.2f * up, 4 - 4 * up, goes);
        p.toeL = mix(p.toeL, -0.3f, goes);
        p.toeR = mix(p.toeR, 0.35f * up, goes);
        p.reach(1, 1);
    }

    /** Where they look, radians, as they are shown. */
    private float facing;

    /** After it with everything; and when the chain comes tight it has them another step along. */
    private void hurled(Pose p, Stance s, boolean foot) {
        float at = since(Does.HURLED);
        if (at < 0) {
            return;
        }
        float k = ease(at / 0.08f) * (1 - ramp(at, 0.45f, 1.1f));
        float j = jerked();
        p.bend += 0.2f * k + 0.5f * j;
        p.nod -= 0.12f * k + 0.35f * j;
        p.twist += 0.3f * j;
        p.hem -= 0.3f * k;
        toward(p.right, 0.5f, 47, 21, 0.9f * j);
        toward(p.left, 7.5f, 49, 13, 0.7f * j);
        if (foot) {
            float step = tight < 0 ? 0 : ease(tight / 0.16f) * (1 - ramp(tight, 0.32f, 0.7f));
            // The leg that is behind comes off the ground, and then has to catch them.
            float back = k * (1 - step);
            p.footR[1] += 7 * back * (1 - 0.7f * s.low);
            p.footR[2] -= 5 * back;
            p.toeR += 0.7f * back;
            toward(p.footR, -4.5f, 2.6f + 3 * sin(step * Math.PI), 17, step);
            p.swayZ += 5 * step;
            p.drop += 3.5f * step + 1.5f * k;
            p.reach(1, 1);
        } else {
            // Nothing holds them: the whole of them goes after it.
            p.tip += 0.16f * k + 0.3f * j;
            legs(p, 3.4f, 7, -8, -3.8f, 10, -11, k);
        }
    }

    /** In the air their legs are free to go along with it: there and there. */
    private static void legs(Pose p, float lx, float ly, float lz, float rx, float ry, float rz, float k) {
        float low = 0.7f * Math.max(0, p.drop - 3); // as far under their hips when they have pulled themselves together
        toward(p.footL, lx, ly - low, lz, k);
        toward(p.footR, rx, ry - low, rz, k);
    }

    /** Heels dug in, sat back against it, and hand over hand: their back goes with each pull. */
    private void hauls(Pose p, boolean foot, boolean still) {
        float k = of(Does.HAULS);
        if (k <= 0) {
            return;
        }
        float a = grabs(1)[0] - grabs(-1)[0];
        float pull = sin(hauled * 2 * TURN);
        p.bend = mix(p.bend, -0.42f - 0.1f * pull, k);
        p.twist = mix(p.twist, 0.3f * -a, k);
        p.nod += 0.26f * k;
        p.look += 0.18f * a * k;
        if (still) {
            p.swayZ = mix(p.swayZ, -7.5f - 1.2f * pull, k);
            p.drop = mix(p.drop, 9.5f + 1.2f * pull, k);
            toward(p.footL, 5.6f, 3, 12.5f, k);
            toward(p.footR, -5.8f, 2.6f, 4.5f, k);
            p.toeL = mix(p.toeL, -0.42f, k);
            p.toeR = mix(p.toeR, -0.12f, k);
            p.turnL = mix(p.turnL, 0.25f, k);
            p.turnR = mix(p.turnR, -0.45f, k);
            p.reach(1, 1);
        } else if (!foot) {
            // There is nothing to dig their heels into: each pull has their knees up.
            legs(p, 4.2f, 12 + 1.5f * pull, 10 + pull, -4.4f, 9.5f + 1.5f * pull, 7 + pull, k);
        }
    }

    /** Upright and unhurried, their shoulders going out after the rope and back with it; only against a weight do they sit back. */
    private void spooled(Pose p, boolean foot, boolean still) {
        float k = of(Does.SPOOLS);
        if (k <= 0) {
            return;
        }
        float out = 2 * strokes()[0] - 1;
        p.bend = mix(p.bend, -0.05f - 0.3f * leans + 0.05f * out, k);
        p.twist = mix(p.twist, 0.17f * out, k);
        p.look -= 0.1f * out * k;
        p.nod += 0.2f * leans * k;
        if (still) {
            p.swayZ = mix(p.swayZ, -1 - 5.5f * leans + 0.7f * out, k);
            p.drop = mix(p.drop, 1.6f + 7 * leans - 0.4f * out, k);
            toward(p.footL, 5.2f, p.footL[1], 5 + 6.5f * leans, k);
            toward(p.footR, -5.4f, p.footR[1], -4 + 7 * leans, k);
            p.toeL = mix(p.toeL, -0.36f * leans, k);
            p.reach(1, 1);
        } else if (!foot) {
            legs(p, 4.2f, 8, 6, -4.4f, 5.5f, 1, 0.6f * k);
        }
    }

    /** It has them: along the ground on their heels, and through the air behind their own two hands. */
    private void yanked(Pose p, boolean still) {
        float k = of(Does.YANKED);
        if (k <= 0) {
            return;
        }
        float fly = ease(lifted) * k;
        float slide = k - fly;
        p.bend = mix(p.bend, -0.5f, slide);
        p.bend = mix(p.bend, 0.16f, fly);
        p.nod = mix(p.nod, -0.55f, fly);
        p.tip += (0.85f - 0.75f * line[1]) * fly;
        p.twist *= 1 - k;
        p.hem = mix(p.hem, 0.2f, fly);
        p.pack -= 0.8f * fly;
        toward(p.footL, 4, 5 + 2.5f * sin(t * 11), -9, fly);
        toward(p.footR, -4, 9 - 2.5f * sin(t * 11), -13, fly);
        p.freeL = mix(p.freeL, 1, fly);
        p.freeR = mix(p.freeR, 1, fly);
        p.toeL = mix(p.toeL, 0.8f, fly);
        p.toeR = mix(p.toeR, 0.8f, fly);
        if (slide > 0) {
            p.swayZ = mix(p.swayZ, -7, slide);
            p.drop = mix(p.drop, 9, slide);
            toward(p.footL, 4.6f, 2.8f, 12.5f, slide);
            toward(p.footR, -4.6f, 2.8f, 8.5f, slide);
            p.toeL = mix(p.toeL, -0.45f, slide);
            p.toeR = mix(p.toeR, -0.45f, slide);
            p.reach(1, 1);
        }
    }

    /** All of them goes into the arm: there, that one. */
    private void points(Pose p, Stance s, boolean still) {
        float at = since(Does.POINTS);
        if (at < 0) {
            return;
        }
        float back = at < 0.09f ? sin(at / 0.09f * Math.PI) : 0;
        float k = ease((at - 0.05f) / 0.09f) * (1 - ramp(at, 0.42f, 0.7f));
        float side = s.leftly ? -1 : 1;
        p.twist += side * (0.55f * k - 0.3f * back);
        p.look -= side * 0.5f * k;
        p.bend += 0.14f * k;
        p.lean -= side * 0.05f * k;
        toward(s.leftly ? p.right : p.left, side * 9.5f, 33, -7, k);
        if (still) {
            toward(s.leftly ? p.footR : p.footL, side * 4.6f, 2.6f, 9, k);
            toward(s.leftly ? p.footL : p.footR, -side * 5, 3.4f, -8, k);
            p.swayZ += 3 * k;
            p.drop += 2.6f * k;
            p.reach(1, 1);
        }
    }

    /** How far through its way a flick of the hand is, 0 to 1. */
    float flicks() {
        float at = since(Does.FLICKS);
        return at < 0 ? 0 : ease(at / 0.2f);
    }

    /** From across them out to the side, and the fingers open. */
    private void flicks(Pose p) {
        float at = since(Does.FLICKS);
        if (at < 0) {
            return;
        }
        float q = flicks();
        float k = ease(at / 0.05f) * (1 - ramp(at, 0.22f, 0.42f));
        float to = flicked;
        toward(p.right, mix(to > 0 ? -12 : 5, to > 0 ? 5 : -15, q), mix(37, 50, q), mix(9, 13, q), k);
        toward(p.left, 9, 35, -2, 0.6f * k);
        p.twist += to * mix(-0.4f, 0.45f, q) * k;
        p.look -= to * mix(-0.25f, 0.3f, q) * k;
        p.lean -= to * 0.08f * q * k;
    }

    /** A hand up for it, and then it is there and has the arm right round behind them. */
    private void reaches(Pose p, boolean still) {
        float r = of(Does.REACHES);
        float at = since(Does.CAUGHT);
        float c = at < 0 ? 0 : ease(at / 0.13f) * (1 - ramp(at, 0.24f, 0.6f));
        r *= 1 - (at < 0 ? 0 : ease(at / 0.08f));
        if (r > 0) {
            toward(p.right, -9.5f, 50, 14.5f, r);
            p.twist += 0.28f * r;
            p.bend += 0.05f * r;
        }
        if (c > 0) {
            toward(p.right, -13.5f, 42, -8, c);
            toward(p.left, 9, 40, 9, 0.7f * c);
            p.twist -= 0.85f * c;
            p.look += 0.6f * c;
            p.bend -= 0.12f * c;
            if (still) {
                p.hipTurn -= 0.35f * c;
                p.swayZ -= 3.5f * c;
                p.drop += 2.5f * c;
                toward(p.footR, -5.6f, 2.6f + 3 * sin(Math.PI * Math.min(1, at / 0.16f)), -9.5f, c);
                p.reach(1, 1);
            }
        }
    }

    /** On round after the arm, on the ball of one foot. */
    private void spins(Pose p, boolean still) {
        float at = since(Does.SPINS);
        if (at < 0) {
            return;
        }
        float k = ease(at / 0.1f) * (1 - ramp(at, 0.42f, ROUND));
        p.hem += 0.4f * k;
        p.lean -= 0.1f * k;
        if (still) {
            toward(p.footL, 2.6f, 4, 1.5f, k);
            toward(p.footR, -5, 10 + 2 * sin(at * 9), -6.5f, k);
            p.toeL = mix(p.toeL, 0.35f, k);
            p.toeR = mix(p.toeR, 0.7f, k);
            p.drop += 1.2f * k;
            p.reach(1, 0);
        }
    }

    /** Both hands round it and all their weight behind them, and even so it drives them back and has them trembling; then there is nothing to lean on any more. */
    private void blows(Pose p, boolean still) {
        float at = since(Does.BLOWS);
        if (at < 0) {
            return;
        }
        float hard = gale();
        float k = ease(at / 0.07f) * (1 - ramp(at, BLOWS - 0.12f, BLOWS + 0.2f));
        float falls = ramp(at, BLOWS - 0.25f, BLOWS) * (1 - ramp(at, BLOWS + 0.12f, BLOWS + 0.55f));
        float kick = Math.min(1, at / 0.04f) * (float) Math.exp(-at * 9) * full;
        p.bend = mix(p.bend, 0.36f - 0.55f * kick, k);
        p.bend += 0.34f * falls;
        p.nod += (0.1f - 0.3f * kick) * k;
        p.lean += 0.02f * hard * Stance.tremble(t, 3);
        p.look += 0.03f * hard * Stance.tremble(t, 4);
        // What they wear goes back with what rushes past them.
        p.hem += (0.5f + 0.1f * sin(t * 34)) * hard;
        p.pack += 0.5f * hard * sin(t * 29);
        if (still) {
            p.swayZ = mix(p.swayZ, 3.5f - 8 * kick, k);
            p.swayZ += 4 * falls;
            p.drop = mix(p.drop, 8 + 0.3f * hard * Stance.tremble(t, 5), k);
            toward(p.footL, 5.6f, 2.6f, 9.5f, k);
            toward(p.footR, -6.4f, 3.4f, -12, k);
            p.turnR = mix(p.turnR, -0.7f, k);
            p.toeR = mix(p.toeR, 0.25f, k);
            p.reach(1, 1);
        } else {
            p.tip -= 0.35f * hard; // nothing under them holds against it
            float flaps = hard * sin(t * 23);
            legs(p, 4.6f, 8 + flaps, 11, -5, 5.5f - flaps, 7, k * Math.min(1, 2 * hard));
        }
    }

    /** How far through one scrape with the foot they are, 0 to 1. */
    private float scrapes() {
        float u = Math.max(0, since(Does.PAWS)) / 0.34f;
        return u - (float) Math.floor(u);
    }

    /** Head down, and a foot that rakes the ground back, again and again. */
    private void paws(Pose p, boolean still) {
        float k = of(Does.PAWS);
        if (k <= 0) {
            return;
        }
        float u = scrapes();
        float rake = u < 0.45f ? ease(u / 0.45f) : 1 - ease((u - 0.45f) / 0.55f); // back along the ground, and forward over it
        p.bend = mix(p.bend, 0.82f + 0.07f * rake, k);
        p.nod += 0.2f * k;
        p.lean += 0.05f * sin(u * TURN) * k;
        toward(p.left, 11.5f, 33, -5, k);
        toward(p.right, -11.5f, 33, -5, k);
        if (still) {
            p.drop = mix(p.drop, 7 + rake, k);
            p.swayZ = mix(p.swayZ, -3 - 1.5f * rake, k);
            toward(p.footL, 5, 2.6f, 5, k);
            toward(p.footR, -4.8f, u < 0.45f ? 2.9f : 3 + 4 * sin((u - 0.45f) / 0.55f * Math.PI), mix(5, -12, rake), k);
            p.toeR = mix(p.toeR, 0.55f * rake, k);
            p.reach(1, 1);
        }
    }

    /** Bent so low that the brow goes first, both arms thrown back out of its way. */
    private void rams(Pose p) {
        float k = of(Does.RAMS);
        if (k <= 0) {
            return;
        }
        p.bend = mix(p.bend, 0.98f, k);
        p.nod += 0.12f * k;
        p.twist *= 1 - 0.4f * k;
        p.drop += 3.5f * k;
        p.hem += 0.3f * k;
        toward(p.left, 12.5f, 38 + sin(t * 13), -13, k);
        toward(p.right, -12.5f, 38 - sin(t * 13), -13, k);
    }

    /** Flung upright off it, back a step and another, arms anywhere; and then they shake their head. */
    private void stunned(Pose p, boolean still) {
        float at = since(Does.STUNNED);
        if (at < 0) {
            return;
        }
        float back = ease(at / 0.09f) * (1 - ramp(at, 0.3f, 0.75f));
        float reels = ramp(at, 0.12f, 0.3f) * (1 - ramp(at, 0.8f, 1.3f));
        p.bend += -0.62f * back + 0.24f * reels;
        p.nod += -0.5f * back + 0.3f * reels;
        p.look += 0.42f * sin(at * 21) * reels * ramp(at, 0.5f, 0.65f);
        p.lean += (0.2f * sin(at * 7.5f)) * reels;
        p.swayX += 2.6f * sin(at * 7.5f) * reels;
        toward(p.left, 15, 50 + 4 * sin(at * 17), 5, 0.95f * back);
        toward(p.right, -14, 46 - 4 * sin(at * 15), 8, 0.95f * back);
        toward(p.right, -2.5f, 52, 7.5f, reels * ramp(at, 0.45f, 0.65f)); // a hand to where it hurts
        if (still) {
            float one = sin(Math.PI * Math.clamp(at / 0.2f, 0f, 1f));
            float two = sin(Math.PI * Math.clamp((at - 0.2f) / 0.2f, 0f, 1f));
            p.footR[1] += 4.5f * one;
            p.footL[1] += 4 * two;
            p.footR[2] -= 9 * back;
            p.footL[2] += 5 * back;
            p.swayZ -= 5 * back;
            p.drop += 2.5f * back + 3 * reels;
            p.reach(1, 1);
        }
    }

    /** Down beside the hip with it, and up and out before them with back, legs and both arms. */
    private void heaves(Pose p, Stance s, boolean still) {
        float at = since(Does.HEAVES);
        if (at < 0) {
            return;
        }
        float k = ease(at / 0.07f) * (1 - ramp(at, GATHERS + 0.26f, GATHERS + 0.6f));
        float q = ramp(at, 0.12f, GATHERS + 0.08f); // from down there to out there
        float side = s.leftly ? -1 : 1;
        float x = -side * mix(8.5f, 0, q);
        float y = mix(27, 47, q) + 5 * sin(q * Math.PI) * (1 - q);
        float z = mix(-1, 20, q);
        toward(p.right, x - 3.4f, y, z, k);
        toward(p.left, x + 3.4f, y, z, k);
        p.twist += side * mix(-0.75f, 0.1f, q) * k;
        p.look += side * mix(0.55f, 0, q) * k;
        p.bend += mix(0.5f, 0.12f, q) * k;
        p.nod -= 0.12f * k;
        if (still) {
            p.drop += mix(8, 2.5f, q) * k;
            p.swayZ += mix(-3, 6.5f, q) * k;
            toward(p.footL, 4.8f, 2.6f + 3 * sin(q * Math.PI), 11, k * q);
            p.footR[1] += 2.5f * q * k;
            p.toeR += 0.45f * q * k;
            toward(p.footR, -5, p.footR[1], -6.5f, k);
            p.reach(1, 1);
        }
    }

    /** How far what they have hold of has come loose, 0 to 1: it holds, and then gives all at once. */
    float loose() {
        float at = since(Does.TEARS);
        return at < 0 ? 0 : ease((at - GRIPS) / 0.17f);
    }

    /** Down over it on bent knees with both hands in it; and back up with it, their weight thrown away from it and a shoulder going first. */
    private void tears(Pose p, boolean still) {
        float at = since(Does.TEARS);
        if (at < 0) {
            return;
        }
        float k = ease(at / 0.14f) * (1 - ramp(at, GRIPS + 0.2f, GRIPS + 0.5f));
        float q = loose();
        float strains = ramp(at, 0.14f, GRIPS) * (1 - q);
        toward(p.right, mix(-3.5f, -9, q), mix(13, 30, q), mix(17, 10, q), k);
        toward(p.left, mix(3.5f, 1.5f, q), mix(12, 27, q), mix(18, 13, q), k);
        p.bend += mix(0.95f, 0.22f, q) * k;
        p.nod -= mix(0.25f, 0.02f, q) * k;
        p.twist -= 0.4f * q * k;
        if (still) {
            p.drop += (mix(9.5f, 3.5f, q) - 1.2f * strains) * k;
            p.swayZ += (mix(-2.5f, -4.5f, q) - 1.2f * strains) * k;
            toward(p.footL, 5, 2.6f, 7, k);
            toward(p.footR, -5.4f, 2.6f, -5, k);
            p.reach(1, 1);
        }
    }

    /** The one hand makes small rounds a little ahead of the hook, the other has the coil; they give with the knees each time it comes down. */
    private void twirled(Pose p, Stance s, boolean still) {
        float k = of(Does.TWIRLS);
        if (k <= 0) {
            return;
        }
        float[] a = leads();
        float hard = 0.5f + 0.5f * charge;
        float side = s.leftly ? -1 : 1;
        toward(s.leftly ? p.left : p.right, -side * 11.5f, 37.5f + 2.6f * hard * a[1], 9.5f + 3 * hard * a[0], k);
        toward(s.leftly ? p.right : p.left, side * 6.5f, 34 + 0.5f * a[1], 11, k);
        p.twist += side * (-0.2f + 0.06f * a[0]) * hard * k;
        p.look += side * 0.18f * hard * k;
        p.lean += side * 0.07f * hard * k;
        p.bend += (0.05f + 0.03f * a[0]) * hard * k;
        p.hem += 0.05f * hard * a[0] * k;
        if (still) {
            p.drop += (2.2f - 0.9f * a[1]) * hard * k;
            p.swayZ += 0.9f * a[0] * hard * k;
            toward(p.footL, 5.2f, p.footL[1], side > 0 ? 6 : -5, k);
            toward(p.footR, -5.2f, p.footR[1], side > 0 ? -5 : 6, k);
            p.reach(1, 1);
        }
    }

    /** Up after it with the arm and the whole side, on the toes of the foot that is behind, and the rope runs out through the other hand. */
    private void lobbed(Pose p, Stance s, boolean still) {
        float at = since(Does.LOBS);
        if (at < 0) {
            return;
        }
        float k = ease(at / 0.05f) * (1 - ramp(at, 0.5f, 0.95f));
        float q = lobs();
        float side = s.leftly ? -1 : 1;
        toward(s.leftly ? p.left : p.right, -side * mix(11, 5.5f, q), mix(33, 60, q), mix(6, 17, sin(Math.min(1, q * 1.15f) * Math.PI / 2)), k);
        toward(s.leftly ? p.right : p.left, side * 6.5f, mix(34, 38, q) + 0.8f * sin(at * 31) * k, 13, k);
        p.twist += side * mix(-0.4f, 0.42f, q) * k;
        p.look -= side * mix(-0.25f, 0.28f, q) * k;
        p.bend += mix(0.16f, -0.16f, q) * k;
        p.nod -= 0.16f * q * k; // their eyes go with it
        p.lean -= side * 0.05f * q * k;
        p.hem += 0.12f * q * k;
        if (still) {
            p.drop += mix(5, 0.4f, q) * k;
            p.swayZ += mix(-2, 4.5f, q) * k;
            float[] front = side > 0 ? p.footL : p.footR;
            float[] behind = side > 0 ? p.footR : p.footL;
            toward(front, side * 4.8f, 2.6f + 2.5f * sin(q * Math.PI), mix(5, 9, q), k);
            toward(behind, -side * 5, 2.6f + 2.4f * q, -6.5f, k);
            if (side > 0) {
                p.toeR += 0.5f * q * k;
            } else {
                p.toeL += 0.5f * q * k;
            }
            p.reach(1, 1);
        }
    }
}
