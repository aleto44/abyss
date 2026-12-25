package com.example.abyss.life;

import com.example.abyss.item.Kind;
import com.example.abyss.life.Cut.Way;

import java.util.EnumMap;
import java.util.Map;

/**
 * Everything that can be fought with, and how it is: how far it reaches, how long its blows take, what weighs on the arm, how it is held, which way it goes by
 * itself, and what it does where it lands. All that swings, throws, blocks or is hit asks here, so a weapon is made by adding it here and nowhere else
 * ({@code docs/engine/adding.md}). What has a handle and isn't here fails {@code WeaponTest}.
 */
public enum Weapon {

    //            kind            swung       thrust      reach  quick  heavy  lug    heft   grip                          still          flies

    /** Both, and one after the other. */
    FISTS(null, Way.BLUNT, Way.BLUNT, 1.8f, 0.4f, 0.8f, -0.2f, 0, Grip.HAND, Still.STABS, Flies.NOT),
    KNIFE(Kind.KNIFE, Way.EDGE, Way.POINT, 1.9f, 0.4f, 0.8f, -0.45f, 0, Grip.HAND, Still.STABS, Flies.TURNING),
    SWORD(Kind.SWORD, Way.EDGE, Way.POINT, 2.5f, 0.5f, 1.05f, 0, 0, Grip.HAND, Still.STABS, Flies.TURNING),
    CLEAVER(Kind.CLEAVER, Way.EDGE, Way.BLUNT, 2.0f, 0.55f, 1.1f, 0.15f, 1, Grip.HAND, Still.FALLS, Flies.TURNING),
    SICKLE(Kind.SICKLE, Way.EDGE, Way.POINT, 2.1f, 0.55f, 1.1f, -0.1f, 0, Grip.HAND, Still.HOOKS, Flies.TURNING),
    AXE(Kind.AXE, Way.AXE, Way.BLUNT, 2.4f, 0.75f, 1.35f, 0.65f, 1, Grip.both(0, -5.5f), Still.FALLS, Flies.TURNING),
    HAMMER(Kind.HAMMER, Way.WEIGHT, Way.BLUNT, 2.1f, 0.6f, 1.2f, 0.45f, 1, Grip.HAND, Still.FALLS, Flies.TURNING),
    PICK(Kind.PICK, Way.PICK, Way.BLUNT, 2.5f, 0.85f, 1.5f, 0.85f, 1, Grip.both(2, -9), Still.FALLS, Flies.TURNING),
    JOINT_PICK(Kind.JOINT_PICK, Way.PICK, Way.BLUNT, 2.3f, 0.85f, 1.5f, 0.85f, 1, Grip.both(0, -5.5f), Still.FALLS, Flies.TURNING),
    /** With a knocker's knuckle for a point. */
    KNUCKLE_PICK(Kind.KNUCKLE_PICK, Way.PICK, Way.BLUNT, 2.3f, 0.85f, 1.5f, 0.85f, 1, Grip.both(0, -5.5f), Still.FALLS, Flies.TURNING),
    /** A glass crab's, and a hand longer than a knife. */
    GLASS_BLADE(Kind.GLASS_BLADE, Way.EDGE, Way.POINT, 2.2f, 0.42f, 0.85f, -0.35f, 0, Grip.HAND, Still.STABS, Flies.TURNING),
    NAIL(Kind.NAIL, Way.PICK, Way.PICK, 1.9f, 0.6f, 1.15f, 0.1f, 0, Grip.HAND, Still.STABS, Flies.STRAIGHT),
    FLAIL(Kind.FLAIL, Way.WEIGHT, Way.BLUNT, 2.4f, 0.9f, 1.5f, 0.55f, 1, Grip.both(6, -10), Still.FALLS, Flies.TURNING),
    SPEAR(Kind.SPEAR, Way.BLUNT, Way.POINT, 3.5f, 0.65f, 1.25f, 0.1f, 0, Grip.both(4, 14).pushed(11), Still.STABS, Flies.STRAIGHT),
    STAFF(Kind.STAFF, Way.BLUNT, Way.BLUNT, 3.1f, 0.5f, 1.05f, 0.1f, 0, Grip.both(8, 15).pushed(8), Still.STABS, Flies.TURNING),
    /** Held out to be drawn; what it hits with by itself is a stick. */
    BOW(Kind.BOW, Way.BLUNT, Way.BLUNT, 2.1f, 0.55f, 1.1f, 0, 0, Grip.HAND, Still.FALLS, Flies.TURNING),
    /** One in the hand is a very small spear. */
    ARROW(Kind.ARROW, Way.POINT, Way.POINT, 1.95f, 0.4f, 0.8f, -0.45f, 0, Grip.HAND, Still.STABS, Flies.STRAIGHT),

    // Tools, which do as what they are most like, and worse.
    HOE(Kind.HOE, Way.BLUNT, Way.BLUNT, 2.7f, 0.7f, 1.3f, 0.35f, 0.5f, Grip.turned(2, -10), Still.FALLS, Flies.TURNING),
    BROOM(Kind.BROOM, Way.BLUNT, Way.BLUNT, 2.8f, 0.55f, 1.1f, 0, 0, Grip.turned(2, 13), Still.STABS, Flies.TURNING),
    PADDLE(Kind.PADDLE, Way.BLUNT, Way.BLUNT, 2.7f, 0.6f, 1.15f, 0.2f, 0, Grip.turned(2, -10), Still.FALLS, Flies.TURNING),
    ROD(Kind.ROD, Way.BLUNT, Way.BLUNT, 3.2f, 0.55f, 1.1f, -0.1f, 0, Grip.both(0, -8), Still.STABS, Flies.TURNING),
    TONGS(Kind.TONGS, Way.WEIGHT, Way.BLUNT, 2.1f, 0.6f, 1.15f, 0.2f, 0, Grip.HAND, Still.FALLS, Flies.TURNING),
    SAW(Kind.SAW, Way.EDGE, Way.BLUNT, 2.3f, 0.7f, 1.3f, 0.1f, 0, Grip.HAND, Still.FALLS, Flies.TURNING),
    ANCHOR(Kind.BREATH_ANCHOR, Way.WEIGHT, Way.BLUNT, 1.9f, 0.65f, 1.25f, 0.4f, 0.5f, Grip.HAND, Still.FALLS, Flies.TURNING),
    SPOON(Kind.SPOON, Way.BLUNT, Way.BLUNT, 2.0f, 0.45f, 0.9f, -0.4f, 0, Grip.HAND, Still.FALLS, Flies.TURNING),
    QUILL(Kind.QUILL, Way.BLUNT, Way.BLUNT, 1.8f, 0.4f, 0.8f, -0.45f, 0, Grip.HAND, Still.STABS, Flies.STRAIGHT),
    FEATHER(Kind.STUMP_FEATHER, Way.BLUNT, Way.BLUNT, 2.0f, 0.4f, 0.8f, -0.45f, 0, Grip.HAND, Still.STABS, Flies.STRAIGHT),
    TORCH(Kind.TORCH, Way.BLUNT, Way.BLUNT, 2.2f, 0.5f, 1.0f, -0.1f, 0, Grip.HAND, Still.STABS, Flies.TURNING),
    CANDLE(Kind.CANDLE, Way.BLUNT, Way.BLUNT, 1.8f, 0.4f, 0.8f, -0.4f, 0, Grip.HAND, Still.STABS, Flies.TURNING),
    /** What lies on every ground: thrown, for the most part. */
    STONE(Kind.STONE, Way.WEIGHT, Way.WEIGHT, 1.8f, 0.5f, 1.0f, 0.1f, 0, Grip.HAND, Still.FALLS, Flies.TURNING),
    /** Anything else somebody has in their hand. */
    LUMP(null, Way.BLUNT, Way.BLUNT, 1.8f, 0.5f, 1.0f, 0, 0, Grip.HAND, Still.FALLS, Flies.TURNING);

    /** Which way it goes when the mouse doesn't say: straight ahead, down, or round from the side and in. */
    enum Still {STABS, FALLS, HOOKS}

    /** How it flies when it is thrown: over and over, or point first. */
    public enum Flies {NOT, TURNING, STRAIGHT}

    /**
     * How it is held to fight with.
     *
     * @param both   whether it takes two hands
     * @param slide  how far it is pushed on through the hand, in units, from how it is carried
     * @param other  how far ahead of the right hand the left one has it, or behind it
     * @param turned whether it is held by its other end: what sweeps the floor goes first
     * @param push   how much further on it is held for a thrust: by its end, so that all of its length is before them
     */
    public record Grip(boolean both, float slide, float other, boolean turned, float push) {

        static final Grip HAND = new Grip(false, 0, 0, false, 0);

        static Grip both(float slide, float other) {
            return new Grip(true, slide, other, false, 0);
        }

        static Grip turned(float slide, float other) {
            return new Grip(true, slide, other, true, 0);
        }

        Grip pushed(float push) {
            return new Grip(both, slide, other, turned, push);
        }
    }

    public final Kind kind;
    /** What it does swung, and thrust. */
    public final Way swung;
    public final Way thrust;
    /** From the eyes, in blocks. */
    public final float reach;
    /** Seconds from one blow to the next. */
    public final float quick;
    public final float heavy;
    /** What it weighs on whoever swings it: 0 for a sword, below that for what flicks, 1 for what pulls them after it. */
    public final float lug;
    /** How much weight its edge has behind it, 0 to 1. */
    public final float heft;
    public final Grip grip;
    final Still still;
    public final Flies flies;

    Weapon(Kind kind, Way swung, Way thrust, float reach, float quick, float heavy, float lug, float heft, Grip grip, Still still, Flies flies) {
        this.kind = kind;
        this.swung = swung;
        this.thrust = thrust;
        this.reach = reach;
        this.quick = quick;
        this.heavy = heavy;
        this.lug = lug;
        this.heft = heft;
        this.grip = grip;
        this.still = still;
        this.flies = flies;
    }

    private static final Map<Kind, Weapon> BY = new EnumMap<>(Kind.class);

    static {
        for (Weapon w : values()) {
            if (w.kind != null) {
                BY.put(w.kind, w);
            }
        }
    }

    /** What somebody fights with who has that in their hand, or nothing. */
    public static Weapon of(Kind k) {
        return k == null ? FISTS : BY.getOrDefault(k, LUMP);
    }

    /** Whether it can be held up against a blow: that takes something long enough to be in its way, which a knife isn't. */
    public boolean guards() {
        return Steel.is(kind) && this != QUILL && this != FEATHER && this != SPOON && this != CANDLE && this != ARROW;
    }

    /** Whether a hard enough blow with it, or on it, breaks it. */
    public boolean brittle() {
        return this == HOE || this == BROOM || this == PADDLE || this == ROD || this == SPOON;
    }

    /** Whether nothing that is held up stops it: its end goes round that. */
    public boolean roundabout() {
        return this == FLAIL;
    }

    /** Whether it stays in what a heavy blow drove it into, and has to be wrenched out. */
    public boolean sticks() {
        return this == AXE || this == PICK || this == JOINT_PICK;
    }

    /** Whether whoever it beats is only knocked out. */
    public boolean spares() {
        return swung == Way.BLUNT && thrust == Way.BLUNT;
    }

    /** Whether something that comes running can run onto it. */
    public boolean braces() {
        return this == SPEAR;
    }

    /** How far one of its blows reaches: a heavy thrust with a long thing has more of a step in it, and what is held by its end for a thrust is shorter swung. */
    public float reaches(boolean stab, boolean heavily) {
        return stab ? reach + (heavily && grip.both() ? 0.3f : 0) : reach - grip.push() * Look.UNIT;
    }

    public Way way(boolean stab) {
        return stab ? thrust : swung;
    }

    /** One of its blows: which way it goes, to the left and up, and whether that is only from where a thrust comes. */
    public record Goes(float left, float up, boolean stab) {
    }

    private static final float ASLANT = (float) Math.sqrt(0.5);

    /** The blow somebody means who moves the look that way (to the left and up, of length one), or not at all (null). */
    public Goes goes(float[] flick) {
        if (flick == null) {
            return switch (still) {
                case STABS -> new Goes(0, 0, true);
                case FALLS -> new Goes(0.26f, -0.966f, false);
                case HOOKS -> new Goes(0.94f, -0.34f, false);
            };
        }
        if (this == SPEAR && Math.abs(flick[1]) > Math.abs(flick[0]) * 0.8f) {
            return new Goes(0, flick[1], true); // over the hand, or from below
        }
        return new Goes(flick[0], flick[1], false);
    }

    /** The blow somebody without a mouse gives with it for a start: null for a stab. */
    public float[] first() {
        return still == Still.STABS ? null : new float[]{goes(null).left, goes(null).up};
    }

    /** The blows of whoever has no mouse, for them to choose from: null is the one that comes by itself. */
    public float[][] ways() {
        return switch (this) {
            case SPEAR, NAIL, ARROW -> new float[][]{null, null, null, {0, -1}, {1, 0}};
            case STAFF, BROOM, ROD -> new float[][]{null, null, {1, 0}, {-1, 0}, {0, -1}};
            case AXE, HAMMER, PICK, JOINT_PICK, FLAIL, CLEAVER, HOE, ANCHOR -> new float[][]{null, null, {0, -1}, {ASLANT, -ASLANT}, {1, 0}};
            case SICKLE -> new float[][]{null, null, {1, 0}, {ASLANT, -ASLANT}};
            default -> new float[][]{null, {1, 0}, {-1, 0}, {0, -1}, {ASLANT, -ASLANT}};
        };
    }
}
