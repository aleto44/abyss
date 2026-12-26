package com.example.abyss.life;

import com.example.abyss.entity.Stride;
import com.example.abyss.item.Kind;

/** What somebody is at who follows no timetable: the player, or a townsman who has been startled out of theirs. */
public final class Stance {

    /** On foot, or how else they hold on or hold themselves: hanging from something overhead, and flying, last but for rolling on the ground. */
    public enum Way {FOOT, AIR, CLIMB, CLING, GLIDE, SWIM, YIELD, COWER, HANG, FLY, ROLL, OVER}

    public Way way = Way.FOOT;
    /** Radians, 0 along +x. */
    public float yaw;
    /** The walk: where in it they are, in radians, and how much of it shows. */
    public float step;
    public float pace;
    /** Blocks a whole stride takes them: two steps. */
    public float cycle = Stride.length(1.4f);
    /** How fast they go, blocks a second along the axes, over whatever they stand on; and how high they are, in blocks. */
    public float vx;
    public float vy;
    public float vz;
    /** How far up they hold what they have, so that it isn't in the ground, in blocks. */
    float lifts;
    public float y;
    /** How far they are wound in, 0 to 1, and how far over they throw themselves against that, -1 to their left to 1. */
    public float wound;
    public float twists;
    /** How far they have gone over and lie, bound, in whatever holds them, 0 to 1; and how much higher than on the ground, in blocks. */
    public float laid;
    public float slung;
    /** Whether they see themselves so, down along their own body: without a head. */
    public boolean headless;
    /** How far under the water's surface their feet are, in blocks. */
    public float depth;
    /** They go down in water, whatever they do. */
    public boolean sinks;
    /** What they climb on is so far before their middle, in blocks. */
    public float holds = 0.05f;
    /** How far through getting up over an edge they are, 0 to 1; how high that is over their feet, and how far before their middle, in blocks. */
    public float heaves;
    public float edgeUp;
    public float edgeAhead;
    /** Seconds since they were last shown; 0 for a picture by itself, with nothing before it. */
    public float dt;
    /** Seconds, for what sways. */
    public float t;
    /** Which way the head is turned: to the left, and down, radians. */
    public float head;
    public float nod;
    /** What is in their hands, or null. */
    public Kind hand;
    /** How far through a blow they are, from 0 to 1; anything else for none. */
    public float blow = -1;
    /** A blow with a blade, or null; how far between two ticks it is shown; and how far up they aim, radians. */
    public Swing swing;
    public float alpha = 1;
    public float aims;
    /** Whether that blow goes for something, where that is from their feet along the world's axes, in blocks, and what it takes them to get there ({@link Actor}). */
    boolean meets;
    final float[] spot = new float[3];
    final float[] goes = new float[6];
    /** Whether they hold things in their left hand, because the other one can't. */
    public boolean leftly;
    /** How far a bow is drawn that they hold up, 0 to 1; below 0 for none. */
    public float draws = -1;
    /** How they hold The Last Word at something, or null. */
    public Brace brace;
    /** What their whole body does while they use something, over and above the arm; or null. */
    public Effort effort;
    /** How The Backbone they hold winds itself about; null if they hold none, or it isn't a whip. */
    public Coils coils;
    /** What is tied to the arrow on it, or null. */
    public Kind ties;
    /** What of what has grown into them moves by itself, and how; or null. */
    public Extras.Doing extras;
    /** What is wrong with them as blows left it, or null. */
    public Flesh flesh;
    /** What a blow just did: which part it threw, how hard, which way (to their left, and ahead), and how many seconds ago. */
    com.example.abyss.item.Injuries.Part jolted;
    float joltBy;
    float joltLeft;
    float joltAhead;
    float jolt;
    /** How far they are down on the ground, because a leg doesn't carry them, 0 to 1; and which part they hold. */
    float down;
    com.example.abyss.item.Injuries.Part clutches;
    float clutch;
    /** Which way over they fall, radians round to their left from on their back; and whether they fall like somebody who can't help it. */
    float over;
    boolean limp;
    /** How far something is held to the chest, 0 to 1; and before the eyes. */
    public float chest;
    public float close;
    /** How far they sit, 0 to 1, on something as high as every bench is. */
    public float seat;
    /** How far their hands are on something, 0 to 1, and where that is as their feet see it: to the left, up and ahead, in units. */
    public float reach;
    public final float[] toLeft = new float[3];
    public final float[] toRight = new float[3];
    /** What they do while they stand, or null. */
    Actor.Doing doing;
    /** How far crouched, from 0 to 1. */
    public float low;
    /** How far through a roll, 0 to 1; -1 for none. And whether it is a stumble: they go down on all fours and don't get over. */
    public float rolled = -1;
    public boolean stumbles;
    /** How far fallen over, from 0 to 1. */
    public float fallen;
    /** How much they limp on the left leg, and on the right; 0 to 1. */
    public float limpLeft;
    public float limpRight;
    /** Whether an arm is held close, because it is broken; and how bent over they go. */
    public boolean leftHeld;
    public boolean rightHeld;
    public float bent;
    /** How much they tremble with cold, 0 to 1. */
    public float shiver;
    /** How far a hand of theirs lies on a part of them that is being mended, 0 to 1, and which part. */
    public float tends;
    /** The way the line goes that they hang on by their left hand, in the world, one long; or null. */
    public float[] hauls;
    /** The way up a rope they hang on with both hands and swing with, in the world, one long; or null. And how far up it they are, in blocks from anywhere. */
    public float[] sling;
    public float slungAt;
    /** Whether they have only one arm that is good for anything. */
    public boolean oneHand;
    public com.example.abyss.item.Injuries.Part tended;
    /** Whether they are using something in a way that nothing else here tells of: they want to be upright for it. */
    public boolean uses;
    /** Whether it was their own legs that sent them up: then nothing hurls them. */
    public boolean leaps;
    /** Seconds since they came down on the ground out of a long fall, and it killed them; below 0 if nothing of the kind. */
    public float splat = -1;
    /** How a fall that they lived through has thrown them down, and they get up again; or null. */
    public Crash crash;
    /** Gliding: where their nose points, up from level, radians. NaN for the way they go. */
    public float nose = Float.NaN;
    /** How they move, as nobody else does. */
    Gait.Style style = Gait.Style.PLAIN;
    /** What goes on from one frame to the next. */
    final Motion motion = new Motion();
    /** Where what hangs from their hips was. */
    final Cloth.Was hung = new Cloth.Was();

    /** How far a hand that trembles is off its place at a time, -1 to 1: quick, and in fits. */
    static float tremble(float t, int salt) {
        double fits = 0.55 + 0.45 * Math.sin(t * 2.3 + salt * 0.2) * Math.sin(t * 0.9 + 1);
        return (float) (fits * (0.6 * Math.sin(t * 57 + salt * 1.7) + 0.4 * Math.sin(t * 83 + salt * 2.9)));
    }

    /** Has them go for what their blow is going to land on. {@code x}: where their feet are in the world, as they are shown. */
    public void goesFor(double x, double y, double z) {
        double[] g = swing == null || !swing.on() ? null : swing.goal();
        meets = g != null;
        if (meets) {
            spot[0] = (float) (g[0] - x);
            spot[1] = (float) (g[1] - y);
            spot[2] = (float) (g[2] - z);
        }
    }

    /** Whether their hands or their whole body are at something, so that they can't just lie on the air. */
    boolean busy() {
        return uses || blow >= 0 && blow < 1 || swing != null && swing.on() || draws >= 0 || brace != null && brace.how > 0 || effort != null && effort.busy()
                || tends > 0 || chest > 0 || close > 0 || reach > 0 || low > 0.1f || extras != null && (extras.sting >= 0 || extras.coils > 0.1f);
    }

    /** What they climb on, and the edge they get up over, are where that body has them, whose feet are shown there. */
    public void climbs(com.example.abyss.entity.Player b, double x, double y, double z) {
        holds = b.gifts.rope[5] == 0 && b.gifts.rope[6] == 0 ? 0.05f : (float) b.gifts.rope[7];
        heaves = b.over();
        edgeUp = b.edgeUp(y);
        edgeAhead = b.edgeAhead(x, z);
    }

    /** Which way their body is turned, radians: not where they look, if something has them round. */
    float turned() {
        return effort == null ? yaw : yaw + effort.spun();
    }

    /** They were out of sight: how they held themselves until then is of no matter any more. */
    public void forget() {
        motion.forget();
    }
}
