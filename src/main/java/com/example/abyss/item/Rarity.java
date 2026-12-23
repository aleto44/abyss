package com.example.abyss.item;

/** How many of an artifact there are, and the colour its mark drifts up in ({@code docs/game/artifacts.md}). */
public enum Rarity {
    COMMON("common", 0xe6ece6),
    RARE("rare", 0x68d662),
    UNIQUE("unique", 0xbe5cff),
    /** There is one of it in the world. */
    LEGENDARY("the only one there is", 0xffd654);

    public final String says;
    public final int colour;

    Rarity(String says, int colour) {
        this.says = says;
        this.colour = colour;
    }
}
