package com.example.abyss.play;

/**
 * What a player looks at and can reach.
 *
 * @param of   the thing itself
 * @param name what it is called, by someone who knows no more than they do
 * @param does what the interact key does with it, or null for nothing
 */
public record Aim(What what, Object of, String name, String does) {

    /** What there is to look at. */
    public enum What {LOOSE, FIND, DEVICE, SLOT, CELL, SPOT, LAID, HOLDER, HEAP, PERSON, DOOR, FALLEN, WORK, LEDGER, RELIC, BAG, LEFT, WILD}
}
