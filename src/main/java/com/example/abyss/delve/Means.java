package com.example.abyss.delve;

import com.example.abyss.item.Belongings;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Armor;

/**
 * What somebody can get about with, as it really is in their bag and in their body: a way is only ever looked for with this, so nobody goes where they couldn't.
 *
 * @param drop     how far they can let themselves fall and not be hurt, in blocks
 * @param leaps    whether they can jump, and {@code runs} whether they can run
 * @param grip     how far a limpet's grip has grown into their hands, 0 to 1; {@code roots} the same of Heartwood, for wood alone
 * @param sacs     floater sacs, and {@code membrane} a glider's
 * @param swims    whether water holds them up
 * @param dives    whether they breathe in it
 * @param rope     whether they have a rope that is as long as it has to be, and gets it back
 * @param coils    how many coils of rope they could tie somewhere and leave
 * @param drives   whether they have a peg and a hammer to tie one to
 * @param column   whether they have water that falls up
 * @param through  through how many blocks of wall they go as a swarm; 0 for none
 * @param splits   whether they can open rock with one blow
 */
record Means(double drop, boolean leaps, boolean runs, float grip, float roots, float sacs, float membrane, boolean swims, boolean dives, boolean rope, int coils, boolean drives,
             boolean column, int through, boolean splits) {

    /** From how far grown on each is of use for getting about: before that they would only hurt themselves with it. */
    static final float GLIDES = 0.6f;
    static final float FLOATS = 0.55f;
    static final float GRIPS = 0.1f;
    static final float DIVES = 0.34f;

    /** Somebody with nothing but their legs. */
    static final Means LEGS = new Means(4.5, true, true, 0, 0, 0, 0, true, false, false, 0, false, false, 0, false);

    static Means of(Belongings own, double age) {
        Injuries hurt = own.injuries;
        float climb = hurt.climb();
        float sacs = own.growth(Kind.FLOATER_SACS, age);
        float membrane = own.growth(Kind.GLIDER_MEMBRANE, age);
        float grip = climb > 0.4f ? own.growth(Kind.LIMPET_GRIP, age) : 0;
        float roots = climb > 0.4f ? own.growth(Kind.HEARTWOOD, age) : 0;
        Armor worn = Armor.of(own.clothed(Kind.Part.BODY));
        boolean legs = hurt.legs(Injuries.State.BROKEN) == 0;
        float swarm = own.growth(Kind.SWARM, age);
        return new Means(sacs >= FLOATS ? 999 : legs ? 4.5 : 1.5, legs && hurt.leap() > 0.7f, legs, grip >= GRIPS ? grip : 0, roots >= GRIPS ? roots : 0, sacs, legs && membrane >= GLIDES ? membrane : 0,
                worn == null || worn.sinks() < 0.3f, own.growth(Kind.BRINE_GILLS, age) >= DIVES, climb > 0.4f && has(own, Kind.ENDLESS_ROPE) > 0, climb > 0.4f ? has(own, Kind.COIL) : 0,
                has(own, Kind.PEG) > 0 && has(own, Kind.HAMMER) > 0, has(own, Kind.UPWARD_BUCKET) > 0, swarm > 0 ? 2 + (int) (swarm * 5) : 0, has(own, Kind.JOINT_PICK) > 0);
    }

    /** How many of a kind they have, wherever they have it. */
    static int has(Belongings own, Kind k) {
        int n = 0;
        for (Item i : own.all()) {
            n += i.kind() == k ? i.count() : 0;
        }
        return n;
    }

    /** With no more than legs and hands, for a place where anything else would be a waste. */
    Means plain() {
        return new Means(drop, leaps, runs, grip, roots, sacs, membrane, swims, dives, false, 0, false, false, 0, false);
    }

    boolean clings() {
        return grip > 0 || roots > 0;
    }

    /** Whether falling is no danger to them. */
    boolean floats() {
        return sacs >= FLOATS;
    }

    /** What a body's fall is to a leg: under this nothing happens to it, in blocks. */
    static double harmless() {
        return Numbers.FALLS[0] - 0.8;
    }
}
