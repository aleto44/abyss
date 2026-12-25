package com.example.abyss.mob;

import com.example.abyss.life.Hide;
import com.example.abyss.life.Touch;

import java.util.List;

/**
 * All that a creature has to say about being fought: what each piece of it is made of, what comes off and what breaks, how it flinches, staggers, limps and dies, whether
 * it has noticed somebody, and how its own attacks are stopped. Nothing here has a default, so a new creature doesn't compile until all of it is answered, and
 * {@code WeaponInteractionTest} then hits every piece of it with every weapon there is and says what is missing. The steps are in {@code docs/engine/adding.md}.
 */
interface Hurtable {

    /** The parts a blow tells apart: the first leg is {@code LEGS}, and the others come after it; wings are counted from {@code WINGS}. */
    int HEAD = 0, TRUNK = 1, TAIL = 2, LEGS = 3, WINGS = 12;

    /** What it is made of where a blow meets it. What each weapon does to that is in {@link Hide}. */
    Hide hide(Touch.Spot s);

    /** Which part of it a joint is. */
    int part(int joint);

    /** What comes off with a joint, itself first; or null for what never comes off. */
    int[] hangs(int joint);

    /** Which joint one hangs on: 0 is its body. What hangs on something else is a limb's lower end, which is thin, and hangs loose when it is broken. */
    int holds(int joint);

    /** It flinches: a blow throws the part it met to its left and ahead, and how hard. */
    void thrown(int part, float left, float ahead, float how);

    /** It staggers: how it looks, tick by tick, while it can't find its feet. */
    void reels();

    /** It limps: how fast it still gets on, of how fast it would, 1 for as ever. */
    float lame();

    /** It lost a limb or the use of one, and lives: what does it do now? */
    void maimed(Quarry by);

    /** It dies: what it lets go of. */
    void dies(Quarry by);

    /** Whether it has noticed somebody. Who hits it while it hasn't goes far deeper. */
    boolean knows(Quarry q);

    /** Everything it attacks with. Empty for what never does. */
    List<Attack> attacks();
}
