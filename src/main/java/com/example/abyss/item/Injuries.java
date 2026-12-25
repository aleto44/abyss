package com.example.abyss.item;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;

/**
 * What is wrong with somebody's body: six parts, each fine, hurt or broken ({@code docs/game/injuries.md}). There is no health
 * besides. Harm comes in steps: 1 takes a part from fine to hurt or from hurt to broken, less than that is a knock, and enough
 * knocks make a step. A step of healing takes it back. How long and how hard anything is, is in {@link Numbers}.
 */
public final class Injuries {

    public enum Part {
        HEAD("Head"), BODY("Body"), LEFT_ARM("Left arm"), RIGHT_ARM("Right arm"), LEFT_LEG("Left leg"), RIGHT_LEG("Right leg");

        public final String label;

        Part(String label) {
            this.label = label;
        }

        public boolean arm() {
            return this == LEFT_ARM || this == RIGHT_ARM;
        }

        public boolean leg() {
            return this == LEFT_LEG || this == RIGHT_LEG;
        }

        /** Broken arms and legs never kill. */
        public boolean vital() {
            return this == HEAD || this == BODY;
        }
    }

    /** Only an arm or a leg can be gone. It grows back a step at a time as everything heals: from gone to broken, to hurt, to fine. */
    public enum State {FINE, HURT, BROKEN, GONE}

    private static final Part[] PARTS = Part.values();
    /** Which part is worst to go on with: what a bandage goes to first. */
    private static final Part[] FIRST = {Part.BODY, Part.HEAD, Part.RIGHT_ARM, Part.LEFT_ARM, Part.RIGHT_LEG, Part.LEFT_LEG};

    private final int[] level = new int[PARTS.length];
    private final float[] knocks = new float[PARTS.length];
    private final float[] mended = new float[PARTS.length];
    private final boolean[] bound = new boolean[PARTS.length];
    /** Seconds until Mending Thread has sewn a part together, or 0 for none in it. */
    private final float[] thread = new float[PARTS.length];

    public State of(Part p) {
        return State.values()[level[p.ordinal()]];
    }

    /** Whether it is splinted or bandaged. */
    public boolean bound(Part p) {
        return bound[p.ordinal()];
    }

    /** How much of the Mending Thread wound round it is still to be seen, from 1 to 0. */
    public float thread(Part p) {
        return thread[p.ordinal()] / Numbers.THREAD_SEWS;
    }

    /** How far the next step of healing has come, from 0 to 1. */
    public float mended(Part p) {
        return mended[p.ordinal()];
    }

    public boolean any() {
        return Arrays.stream(level).anyMatch(l -> l > 0);
    }

    /** How many of the arms, or the legs, are at least so bad. */
    public int arms(State least) {
        return count(Part.LEFT_ARM, Part.RIGHT_ARM, least);
    }

    public int legs(State least) {
        return count(Part.LEFT_LEG, Part.RIGHT_LEG, least);
    }

    private int count(Part a, Part b, State least) {
        return (of(a).compareTo(least) >= 0 ? 1 : 0) + (of(b).compareTo(least) >= 0 ? 1 : 0);
    }

    // ------------------------------------------------------------------ harm

    /**
     * Harms a part, so many steps.
     *
     * @return whether it kills: more harm to a head or a body that is broken already
     */
    public boolean harm(Part p, float steps) {
        int i = p.ordinal();
        knocks[i] += Math.max(0, steps);
        while (knocks[i] >= 1) {
            knocks[i]--;
            if (level[i] >= 2) {
                knocks[i] = 0;
                return p.vital();
            }
            level[i]++;
            mended[i] = 0;
            bound[i] = false;
        }
        return false;
    }

    /** An arm or a leg comes off. False if it can't, or is gone already. */
    public boolean lose(Part p) {
        int i = p.ordinal();
        if (p.vital() || level[i] == 3) {
            return false;
        }
        level[i] = 3;
        knocks[i] = mended[i] = thread[i] = 0;
        bound[i] = false;
        return true;
    }

    public boolean gone(Part p) {
        return level[p.ordinal()] == 3;
    }

    /**
     * What a fall does: legs first, then the body. What broken legs can't take any more goes on to the body.
     *
     * @param speed how fast they came down, in blocks per second
     * @param left  whether they come down on the left leg first
     * @return whether it kills
     */
    public boolean fall(float speed, boolean left) {
        float far = height(speed);
        float[] from = Numbers.FALLS;
        if (far < from[0]) {
            return false;
        }
        if (far >= from[4]) {
            return true;
        }
        Part first = left ? Part.LEFT_LEG : Part.RIGHT_LEG;
        Part other = left ? Part.RIGHT_LEG : Part.LEFT_LEG;
        boolean dead = false;
        if (far >= from[3]) {
            dead = harm(Part.BODY, 2);
            harm(left ? Part.LEFT_ARM : Part.RIGHT_ARM, 1);
        } else if (far >= from[2]) {
            dead = harm(Part.BODY, 1);
        }
        dead |= leg(first, far >= from[1] ? 2 : 1);
        if (far >= from[1]) {
            dead |= leg(other, far >= from[2] ? 2 : 1);
        }
        return dead;
    }

    /** A leg takes what it can, and the body the rest. */
    private boolean leg(Part leg, int steps) {
        int takes = Math.max(0, Math.min(steps, 2 - level[leg.ordinal()]));
        harm(leg, takes);
        // Half of it: a second fall on broken legs hurts, and only then breaks something in them.
        return steps > takes && harm(Part.BODY, (steps - takes) * 0.5f);
    }

    /** How far somebody falls to come down so fast, in blocks. */
    public static float height(float speed) {
        return speed * speed / (2 * com.example.abyss.entity.Body.GRAVITY);
    }

    // ------------------------------------------------------------------ getting well

    /** Heals every part, so many steps. */
    public void heal(float steps) {
        for (Part p : PARTS) {
            heal(p, steps);
        }
    }

    public void heal(Part p, float steps) {
        int i = p.ordinal();
        if (level[i] == 0) {
            knocks[i] = Math.max(0, knocks[i] - steps);
            return;
        }
        mended[i] += steps;
        while (mended[i] >= 1 && level[i] > 0) {
            mended[i]--;
            level[i]--;
            knocks[i] = 0;
            bound[i] &= level[i] < 2; // a splint is for what is there
        }
        if (level[i] == 0) {
            mended[i] = 0;
            bound[i] = false;
            thread[i] = 0;
        }
    }

    /** Winds Mending Thread round a part. False if nothing is wrong with it, or there is some in it already. */
    public boolean wind(Part p) {
        int i = p.ordinal();
        if (level[i] == 0 || thread[i] > 0) {
            return false;
        }
        thread[i] = Numbers.THREAD_SEWS;
        return true;
    }

    /** Thread sews for so many seconds: however bad a part is, it is whole when the time is up. The last that became whole, or null. */
    public Part sews(float seconds) {
        Part whole = null;
        for (Part p : PARTS) {
            int i = p.ordinal();
            if (thread[i] > 0) {
                float left = thread[i];
                thread[i] = Math.max(0, left - seconds);
                heal(p, thread[i] == 0 ? 3 : (level[i] - mended[i]) * seconds / left);
                whole = level[i] == 0 ? p : whole;
            }
        }
        return whole;
    }

    /** What is worst to go on with of all that is hurt, the broken first, and hasn't got thread in it; or null. */
    public Part needs(boolean broken) {
        Part p = broken ? first(State.GONE) : null;
        p = p == null && broken ? first(State.BROKEN) : p;
        return p != null ? p : first(State.HURT);
    }

    private Part first(State s) {
        for (Part p : FIRST) {
            if (of(p) == s && thread[p.ordinal()] == 0) {
                return p;
            }
        }
        return null;
    }

    /** Knocks that did nothing are forgotten, wherever one is. */
    public void forget(float steps) {
        for (int i = 0; i < knocks.length; i++) {
            knocks[i] = Math.max(0, knocks[i] - steps);
        }
    }

    /** The part a splint or a bandage is needed for most, or null: a broken one, or a stump that is still open. */
    public Part worst() {
        for (Part p : FIRST) {
            if (of(p) == State.BROKEN || of(p) == State.GONE && !bound(p)) {
                return p;
            }
        }
        return null;
    }

    /** Splints or bandages a part: broken, it is only hurt from now on, and a stump is closed, which grows nothing. False if there is nothing to bind. */
    public boolean bind(Part p) {
        int i = p.ordinal();
        if (level[i] < 2 || level[i] == 3 && bound[i]) {
            return false;
        }
        if (level[i] == 3) {
            bound[i] = true;
            return true;
        }
        level[i] = 1;
        mended[i] = 0;
        knocks[i] = 0;
        bound[i] = true;
        return true;
    }

    /** Whole again. */
    public void clear() {
        Arrays.fill(level, 0);
        Arrays.fill(knocks, 0);
        Arrays.fill(mended, 0);
        Arrays.fill(bound, false);
        Arrays.fill(thread, 0);
    }

    // ------------------------------------------------------------------ what it does to them

    /** How it feels, and what can't be done with it; "" for a part that is fine. */
    public String says(Part p) {
        State s = of(p);
        if (s == State.FINE) {
            return "";
        }
        if (s == State.GONE) {
            return p.label + (bound(p) ? ": gone, and bandaged. " : ": gone. ") + (thread(p) > 0 ? "Thread is growing it back. " : "")
                    + (p.arm() ? "No climbing, no bow, and nothing that takes two hands. It grows back, somewhere safe." : "You hop with something to lean on, or crawl. It grows back, somewhere safe.");
        }
        boolean broken = s == State.BROKEN;
        return p.label + (broken ? ": broken. " : bound(p) ? ": bound up, still hurt. " : ": hurt. ") + (thread(p) > 0 ? "Thread is sewing it together. " : "") + switch (p) {
            case HEAD -> broken ? "Everything sways, and you black out for moments." : "Your glass is cracked, and everything sounds dull.";
            case BODY -> broken ? "You can't run or climb for long." : "You are out of breath sooner.";
            case LEFT_ARM, RIGHT_ARM -> broken ? "You can't climb with it, or hold anything big." : "A weaker grip, and slower work.";
            case LEFT_LEG, RIGHT_LEG -> broken ? "You can't run or jump." : "You are slower, and don't jump as high.";
        };
    }

    /** How fast they walk, of what they could. Without a leg it is a hop, or a crawl: {@link #hops}. */
    public float pace() {
        return factor(Part.LEFT_LEG, 0.86f, 0.62f) * factor(Part.RIGHT_LEG, 0.86f, 0.62f);
    }

    /** How fast they jump up, of what they could. */
    public float leap() {
        return legs(State.BROKEN) > 0 ? 0 : factor(Part.LEFT_LEG, 0.88f, 0) * factor(Part.RIGHT_LEG, 0.88f, 0);
    }

    /** How fast they climb, of what they could; 0 with a broken arm. */
    public float climb() {
        return arms(State.BROKEN) > 0 ? 0 : factor(Part.LEFT_ARM, 0.75f, 0) * factor(Part.RIGHT_ARM, 0.75f, 0);
    }

    /** How well their hands work, of what they could. */
    public float work() {
        return factor(Part.LEFT_ARM, 0.85f, 0.6f) * factor(Part.RIGHT_ARM, 0.75f, 0.5f);
    }

    /** How dull everything sounds to them, 0 to 1. */
    public float dulls() {
        return switch (of(Part.HEAD)) {
            case FINE -> 0;
            case HURT -> 0.4f;
            case BROKEN, GONE -> 0.7f;
        };
    }

    /** How many seconds they can run or climb before they have to get their breath back. */
    public float breath() {
        return switch (of(Part.BODY)) {
            case FINE -> Float.POSITIVE_INFINITY;
            case HURT -> Numbers.BREATH_HURT;
            case BROKEN, GONE -> Numbers.BREATH_BROKEN;
        };
    }

    private float factor(Part p, float hurt, float broken) {
        return switch (of(p)) {
            case FINE -> 1;
            case HURT -> hurt;
            case BROKEN -> broken;
            case GONE -> p.leg() ? broken * 0.6f : broken;
        };
    }

    // ------------------------------------------------------------------ keeping

    void write(DataOutput out) throws IOException {
        out.writeInt(PARTS.length);
        for (int i = 0; i < PARTS.length; i++) {
            out.writeByte(level[i]);
            out.writeFloat(knocks[i]);
            out.writeFloat(mended[i]);
            out.writeBoolean(bound[i]);
        }
    }

    void read(DataInput in) throws IOException {
        clear();
        int n = in.readInt();
        for (int i = 0; i < n; i++) {
            int l = Math.clamp(in.readByte(), 0, i < PARTS.length && !PARTS[i].vital() ? 3 : 2);
            float k = in.readFloat();
            float m = in.readFloat();
            boolean b = in.readBoolean();
            if (i < PARTS.length) {
                level[i] = l;
                knocks[i] = k;
                mended[i] = m;
                bound[i] = b;
            }
        }
    }

    /** The thread there is in each part: kept apart, since a save from before there was any has none. */
    public void writeThread(DataOutput out) throws IOException {
        out.writeInt(PARTS.length);
        for (float t : thread) {
            out.writeFloat(t);
        }
    }

    public void readThread(DataInput in) throws IOException {
        for (int n = in.readInt(), i = 0; i < n; i++) {
            float t = in.readFloat();
            if (i < PARTS.length) {
                thread[i] = level[i] == 0 ? 0 : Math.clamp(t, 0, Numbers.THREAD_SEWS);
            }
        }
    }

    /** What the health of a save from before there were injuries comes to: of 100. */
    void were(float health) {
        clear();
        if (health < 30) {
            level[Part.BODY.ordinal()] = 2;
        } else if (health < 70) {
            level[Part.BODY.ordinal()] = 1;
        }
    }
}
