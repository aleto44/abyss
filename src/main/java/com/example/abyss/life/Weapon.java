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
    JOINT_PICK(Kind.JOINT_PICK, Way.JOINT, Way.BLUNT, 2.3f, 0.85f, 1.5f, 0.85f, 1, Grip.both(0, -5.5f), Still.FALLS, Flies.TURNING),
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

    // Artifacts ({@code docs/game/artifacts.md}). What more they do than hit is in {@code art/}.
    /** It weighs nothing, and nothing stops it. */
    THIN_EDGE(Kind.THIN_EDGE, Way.KEEN, Way.KEEN, 2.7f, 0.42f, 0.9f, -0.3f, 0, Grip.HAND, Still.STABS, Flies.TURNING),
    /** A ray as long as a sword. */
    FIRST_LIGHT(Kind.FIRST_LIGHT, Way.BURN, Way.BURN, 2.6f, 0.44f, 0.92f, -0.35f, 0, Grip.HAND, Still.STABS, Flies.TURNING),
    HOUND_KNIFE(Kind.HOUND_KNIVES, Way.EDGE, Way.POINT, 1.9f, 0.4f, 0.8f, -0.45f, 0, Grip.HAND, Still.STABS, Flies.TURNING),
    STANDING_CUT(Kind.STANDING_CUT, Way.EDGE, Way.POINT, 2.6f, 0.5f, 1.05f, 0, 0, Grip.HAND, Still.STABS, Flies.TURNING),
    BACKBONE(Kind.BACKBONE, Way.EDGE, Way.POINT, 2.5f, 0.5f, 1.05f, -0.05f, 0, Grip.HAND, Still.STABS, Flies.TURNING),
    /** Small, as it is found; and what becomes of it as it eats. */
    GLUTTON(Kind.GLUTTON, Way.AXE, Way.BLUNT, 2.0f, 0.55f, 1.05f, 0.25f, 0.8f, Grip.HAND, Still.FALLS, Flies.TURNING),
    GLUTTON_FED(null, Way.AXE, Way.BLUNT, 2.35f, 0.72f, 1.3f, 0.55f, 1, Grip.both(0, -5.5f), Still.FALLS, Flies.TURNING),
    GLUTTON_FAT(null, Way.AXE, Way.BLUNT, 2.55f, 0.9f, 1.6f, 0.8f, 1, Grip.both(0, -8), Still.FALLS, Flies.TURNING),
    GLUTTON_HUGE(null, Way.AXE, Way.BLUNT, 2.8f, 1.1f, 1.95f, 1, 1, Grip.both(0, -11), Still.FALLS, Flies.TURNING),
    HARPOON(Kind.GIVE_AND_TAKE, Way.BLUNT, Way.POINT, 2.6f, 0.65f, 1.25f, 0.1f, 0, Grip.HAND, Still.STABS, Flies.STRAIGHT),
    CRESCENT(Kind.CRESCENT, Way.EDGE, Way.EDGE, 2.1f, 0.5f, 1.0f, -0.1f, 0.4f, Grip.HAND, Still.HOOKS, Flies.TURNING),
    GRUDGE(Kind.GRUDGE, Way.BLUNT, Way.BLUNT, 1.9f, 0.65f, 1.2f, 0.3f, 0.5f, Grip.HAND, Still.STABS, Flies.TURNING),
    /** Light to lift. */
    DOWNSTROKE(Kind.DOWNSTROKE, Way.WEIGHT, Way.BLUNT, 3.0f, 0.85f, 1.45f, 0.35f, 1, Grip.both(0, -11), Still.FALLS, Flies.TURNING),
    PATIENT_HAMMER(Kind.PATIENT_HAMMER, Way.WEIGHT, Way.BLUNT, 2.4f, 0.7f, 1.35f, 0.5f, 1, Grip.both(0, -7), Still.FALLS, Flies.TURNING),
    /** The moon itself, on its chain or at the end of it. */
    SMALL_MOON(Kind.SMALL_MOON, Way.WEIGHT, Way.WEIGHT, 1.9f, 0.6f, 1.2f, 0.4f, 1, Grip.HAND, Still.FALLS, Flies.TURNING),
    /** A fist as big as a cart, somewhere else. */
    FAR_FIST(Kind.FAR_FIST, Way.WEIGHT, Way.WEIGHT, 1.8f, 0.55f, 1.05f, 0, 0.6f, Grip.HAND, Still.STABS, Flies.TURNING),
    LAST_WORD(Kind.LAST_WORD, Way.BLUNT, Way.BLUNT, 1.9f, 0.8f, 1.4f, 0.6f, 1, Grip.HAND, Still.STABS, Flies.TURNING),
    UMBRELLA(Kind.UMBRELLA, Way.BLUNT, Way.BLUNT, 2.4f, 0.5f, 1.0f, 0, 0, Grip.HAND, Still.STABS, Flies.TURNING),
    WET_MATCH(Kind.WET_MATCH, Way.BLUNT, Way.BLUNT, 1.8f, 0.4f, 0.8f, -0.45f, 0, Grip.HAND, Still.STABS, Flies.TURNING),
    // What somebody strikes with who has nothing in their hand, but something grown into it.
    MANTIS(Kind.MANTIS_ARMS, Way.EDGE, Way.POINT, 1.85f, 0.4f, 0.85f, -0.15f, 0, Grip.HAND, Still.STABS, Flies.NOT),
    WOODEN_FIST(Kind.HEARTWOOD, Way.BLUNT, Way.BLUNT, 1.9f, 0.45f, 0.9f, 0.05f, 0, Grip.HAND, Still.STABS, Flies.NOT),
    STING(Kind.STING, Way.POINT, Way.POINT, 2.2f, 0.5f, 1, 0, 0, Grip.HAND, Still.STABS, Flies.NOT),
    BROW(Kind.RAM_BROW, Way.WEIGHT, Way.WEIGHT, 1.7f, 0.5f, 1, 0, 1, Grip.HAND, Still.STABS, Flies.NOT),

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

    /** The same for that very thing: some grow. */
    public static Weapon of(com.example.abyss.item.Item i) {
        return i == null ? FISTS : i.kind() == Kind.GLUTTON ? glutton(i.marks()) : of(i.kind());
    }

    /** What The Glutton is after so many meals. */
    public static Weapon glutton(int meals) {
        return meals < 2 ? GLUTTON : meals < 4 ? GLUTTON_FED : meals < 7 ? GLUTTON_FAT : GLUTTON_HUGE;
    }

    /** Whether it is one of {@link Kind#GLUTTON The Glutton}'s sizes. */
    public boolean eats() {
        return this == GLUTTON || this == GLUTTON_FED || this == GLUTTON_FAT || this == GLUTTON_HUGE;
    }

    /** Whether it is a part of them, and not something they hold. */
    public boolean grown() {
        return this == MANTIS || this == WOODEN_FIST || this == STING || this == BROW;
    }

    /** Whether it is worn round the arm: they strike with the hand in it. */
    boolean worn() {
        return this == FAR_FIST || this == LAST_WORD;
    }

    private com.example.abyss.item.Item item;

    /** The thing itself, as large as that; null for what isn't one. */
    public com.example.abyss.item.Item item() {
        if (item == null && !grown() && this != FISTS && this != LUMP) {
            item = eats() ? new com.example.abyss.item.Item(Kind.GLUTTON).keeping(this == GLUTTON ? 0 : this == GLUTTON_FED ? 2 : this == GLUTTON_FAT ? 4 : 7) : kind == null ? null : new com.example.abyss.item.Item(kind);
        }
        return item;
    }

    /** Whether nothing stops it: what is worn, what is held up. */
    public boolean through() {
        return swung.through();
    }

    /** Whether it is in both hands, and they take turns: fists, and what has grown into them. */
    public boolean paired() {
        return this == FISTS || this == MANTIS || this == WOODEN_FIST;
    }

    /** Whether it can be held up against a blow: that takes something long enough to be in its way, which a knife isn't. */
    public boolean guards() {
        return eats() || this == MANTIS || Steel.is(kind) && !through() && this != SMALL_MOON && this != FAR_FIST && this != LAST_WORD && this != HOUND_KNIFE && this != QUILL && this != FEATHER && this != SPOON && this != CANDLE && this != WET_MATCH && this != ARROW;
    }

    /** Whether a hard enough blow with it, or on it, breaks it. */
    public boolean brittle() {
        return this == HOE || this == BROOM || this == PADDLE || this == ROD || this == SPOON;
    }

    /** How big a piece it bites out of what it gets between its teeth, in blocks to each side; 0 for what has none. */
    public float bites() {
        return switch (this) {
            case GLUTTON -> 0.09f;
            case GLUTTON_FED -> 0.135f;
            case GLUTTON_FAT -> 0.2f;
            case GLUTTON_HUGE -> 0.25f;
            default -> 0;
        };
    }

    /** Whether what it takes off somebody is gone at once, and doesn't fall down. */
    public boolean swallows() {
        return this == GLUTTON_FAT || this == GLUTTON_HUGE;
    }

    /** How much something may weigh, 1 being a person, that it swallows whole. */
    public double gulps() {
        return this == GLUTTON ? 0.12 : this == GLUTTON_FED ? 0.25 : this == GLUTTON_FAT ? 0.45 : this == GLUTTON_HUGE ? 0.7 : 0;
    }

    /** Whether nothing that is held up stops it: its end goes round that. */
    public boolean roundabout() {
        return this == FLAIL;
    }

    /** Whether it stays in what a heavy blow drove it into, and has to be wrenched out. */
    public boolean sticks() {
        return this == AXE || this == PICK || this == JOINT_PICK || eats();
    }

    /** Whether whoever it beats is only knocked out. */
    public boolean spares() {
        return swung == Way.BLUNT && thrust == Way.BLUNT;
    }

    /** Whether something that comes running can run onto it. */
    public boolean braces() {
        return this == SPEAR || this == HARPOON;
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
        if ((this == SPEAR || this == HARPOON) && Math.abs(flick[1]) > Math.abs(flick[0]) * 0.8f) {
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
            case SPEAR, HARPOON, NAIL, ARROW -> new float[][]{null, null, null, {0, -1}, {1, 0}};
            case STAFF, BROOM, ROD -> new float[][]{null, null, {1, 0}, {-1, 0}, {0, -1}};
            case DOWNSTROKE -> new float[][]{null, null, {0, -1}};
            case AXE, GLUTTON, GLUTTON_FED, GLUTTON_FAT, GLUTTON_HUGE, PATIENT_HAMMER, HAMMER, PICK, JOINT_PICK, FLAIL, CLEAVER, HOE, ANCHOR -> new float[][]{null, null, {0, -1}, {ASLANT, -ASLANT}, {1, 0}};
            case SICKLE -> new float[][]{null, null, {1, 0}, {ASLANT, -ASLANT}};
            default -> new float[][]{null, {1, 0}, {-1, 0}, {0, -1}, {ASLANT, -ASLANT}};
        };
    }
}
