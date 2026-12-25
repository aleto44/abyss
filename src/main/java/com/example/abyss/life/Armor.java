package com.example.abyss.life;

import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;

/**
 * What is worn against blows ({@code docs/game/fighting.md}): in the place of a coat, over the body and the upper arms. Head, forearms and legs are open. What a blow does to it is asked of the same table as
 * for everybody else, {@link Hide}. It never wears out: what a blow leaves on it stays, and is only to be seen ({@link Item#marks}).
 */
public enum Armor {

    /** Layers of cloth: warm, cheap, best against what is heavy, and it drinks water. */
    QUILT(Kind.QUILT, Hide.QUILT),
    /** Hard leather: some help and no trouble. */
    BOILED(Kind.BOILED, Hide.BOILED),
    PLATES(Kind.PLATES, Hide.PLATE);

    /** Where the marks of a blow are to be seen. */
    public enum Place {FRONT, BACK, LEFT, RIGHT}

    /** One blow in so many at the body finds a gap: at the throat, under an arm, between two plates. A thrust finds one more often. */
    private static final int GAPS = 14;
    private static final int THRUSTS = 6;

    public final Kind kind;
    public final Hide of;

    Armor(Kind kind, Hide of) {
        this.kind = kind;
        this.of = of;
    }

    public static Armor of(Kind k) {
        for (Armor a : values()) {
            if (a.kind == k) {
                return a;
            }
        }
        return null;
    }

    public static Armor of(Item i) {
        return i == null ? null : of(i.kind());
    }

    /**
     * A blow that met it.
     *
     * @param felt    how much of it gets through, 1 for all
     * @param bounces whether what hit it is thrown back
     * @param trace   what is to be seen on it
     * @param after   the same armor, with the mark of it
     */
    public record Met(Armor armor, Place place, float felt, boolean bounces, Hide.Trace trace, Item after) {
    }

    /**
     * What becomes of a blow at somebody who wears something.
     *
     * @param worn   what they wear, or null
     * @param behind whether it comes from behind them
     * @param dice   any number, another for every blow: whether it lands on what is covered
     * @param heft   how much weight an edge has behind it, 0 to 1
     * @return null if it is nothing against that, or it doesn't cover them there
     */
    public static Met meets(Item worn, Injuries.Part at, boolean behind, int dice, Cut.Way way, boolean heavy, float heft) {
        Armor a = of(worn);
        return a == null || !a.covers(at, dice, way) ? null : a.met(worn, at, behind, a.of.answer(way, heavy, heft), heavy);
    }

    /**
     * The same for teeth and claws, which are many and small where a blade is one: a thing that a thrust goes through still stops them.
     *
     * @param big  whether it is a big animal's
     * @param jaws whether they are of the biggest, and close on what they get
     */
    public static Met bitten(Item worn, Injuries.Part at, boolean behind, int dice, boolean big, boolean jaws) {
        Armor a = of(worn);
        if (a == null || !a.covers(at, dice, Cut.Way.EDGE)) {
            return null;
        }
        return a.met(worn, at, behind, switch (a) {
            case QUILT -> new Hide.Answer(false, jaws ? 0.75f : big ? 0.55f : 0.12f, Hide.Trace.TEAR);
            case BOILED -> new Hide.Answer(false, jaws ? 0.65f : big ? 0.4f : 0.06f, big ? Hide.Trace.SPLIT : Hide.Trace.SCRATCH);
            case PLATES -> a.of.answer(jaws ? Cut.Way.AXE : Cut.Way.EDGE, big, big ? 0.3f : 0);
        }, big);
    }

    private Met met(Item worn, Injuries.Part at, boolean behind, Hide.Answer answer, boolean heavy) {
        Place place = at == Injuries.Part.LEFT_ARM ? Place.LEFT : at == Injuries.Part.RIGHT_ARM ? Place.RIGHT : behind ? Place.BACK : Place.FRONT;
        return new Met(this, place, answer.felt(), answer.bounces(), answer.trace(), worn.marked(place.ordinal(), marks(answer.trace(), heavy)));
    }

    /** The body but for its gaps, and an arm down to the elbow: that is half of it. A coat has no gaps, but anything pointed goes through it anyway. */
    private boolean covers(Injuries.Part at, int dice, Cut.Way way) {
        int d = dice & 0xFFFF;
        return at.arm() ? d % 2 == 0 : at == Injuries.Part.BODY && (this == QUILT || way.breaks() || d % (way == Cut.Way.POINT || way == Cut.Way.PICK ? THRUSTS : GAPS) != 0);
    }

    /** How much of a place one blow marks. */
    private float marks(Hide.Trace t, boolean heavy) {
        return switch (t) {
            case NONE -> 0;
            case SCRATCH -> this == PLATES ? 0.012f : 0.03f;
            case DENT -> heavy ? 0.12f : 0.06f;
            case PUNCHED -> 0.14f;
            case SPLIT, OPEN -> this == PLATES || heavy ? 0.2f : 0.12f;
            case TEAR -> heavy ? 0.15f : 0.08f;
            default -> 0.05f;
        };
    }

    // ------------------------------------------------------------------ what else comes of it

    /** How much of a push moves them that would move somebody without it. */
    public float pushed() {
        return this == PLATES ? 0.65f : 1;
    }

    /** How much longer and slower a roll is, 0 for as ever. */
    public float stiff() {
        return this == PLATES ? 1 : 0;
    }

    /** How much of what holds a swimmer up is lost, 0 to 1. */
    public float sinks() {
        return this == PLATES ? 0.45f : 0;
    }

    /** Whether it fills with water, and is a weight on whoever swims in it. */
    public boolean drinks() {
        return this == QUILT;
    }

    /** How many times as far their steps are heard at a run, and otherwise; softly set down it is only what the straps let. */
    public float heard(boolean runs, boolean softly) {
        return switch (this) {
            case PLATES -> runs ? 2.4f : softly ? 1.3f : 1.7f;
            case BOILED -> softly ? 1.05f : 1.2f; // it creaks
            case QUILT -> 1;
        };
    }

    /** How many times as fast heat gets to them. */
    public float hot() {
        return switch (this) {
            case PLATES -> 1.35f;
            case QUILT -> 1.6f;
            case BOILED -> 1;
        };
    }
}
