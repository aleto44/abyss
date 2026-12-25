package com.example.abyss.mob;

import com.example.abyss.life.Cut;

/**
 * One way a creature has of hurting somebody, and what a weapon that is held in its way makes of it. All of them go through {@link Pit#hit}.
 *
 * @param name    for checks
 * @param way     what it does to whoever it hits: teeth go in, claws open, a brow breaks
 * @param takes   whether it closes on what it gets, and has an arm or a leg off that is broken already
 * @param joint   what it does it with: gone, it can't do it any more, and hurt it does it weakly. A weapon in the way hurts that
 * @param steps   how much it hurts, in steps of an injury
 * @param high    whether it goes for the head, the arms and the body, or for what is low
 * @param push    how hard it throws whoever it hits, in blocks a second
 * @param stopped what a weapon in the way does to it
 * @param big     whether it is the slow, heavy kind that can be seen coming: it can knock a weapon out of a hand, and somebody off their feet
 * @param words   what is said should it kill somebody
 */
public record Attack(String name, Cut.Way way, boolean takes, int joint, float steps, boolean high, float push, Stopped stopped, boolean big, String words) {

    public enum Stopped {
        /** Teeth, a beak, a claw: they close on the weapon or are knocked aside, and nobody is hurt but them. */
        TURNED,
        /** There is too much weight behind it: half of it still arrives. A spear that is braced stops it. */
        SLOWED
    }
}
