package com.example.abyss.item;

/**
 * Two augments that grow into each other in one body ({@code docs/game/character_design.md}, "Synergies"), once both are far enough: it shows
 * on them, and does something neither does alone. Nothing lists them; the knowledge book has one from when it has grown. Kept by name.
 */
public enum Pair {
    ROOT_GRIP(Kind.LIMPET_GRIP, Kind.HEARTWOOD, Rarity.RARE, "Root Grip", "Hold any wall for a whole breath."),
    GAS_SAILS(Kind.FLOATER_SACS, Kind.GLIDER_MEMBRANE, Rarity.UNIQUE, "Gas Sails", "Climb on the out-breath."),
    STEAM_GILLS(Kind.EMBER_HEART, Kind.BRINE_GILLS, Rarity.UNIQUE, "Steam Gills", "Breathe steam. Jets under water."),
    SMOULDERING_BARK(Kind.EMBER_HEART, Kind.HEARTWOOD, Rarity.UNIQUE, "Smouldering Bark", "Bark that can't burn. Glows warm.");

    /** So far both have to have grown in. */
    public static final float JOINS = 0.35f;

    public final Kind a;
    public final Kind b;
    public final Rarity rarity;
    public final String label;
    /** What the book says of it. */
    public final String does;

    Pair(Kind a, Kind b, Rarity rarity, String label, String does) {
        this.a = a;
        this.b = b;
        this.rarity = rarity;
        this.label = label;
        this.does = does;
    }

    /** How far they have grown together in somebody, from 0 to 1, by how far each has grown in; 0 for not at all. */
    public static float joined(float a, float b) {
        return a > JOINS && b > JOINS ? Math.min(a, b) : 0;
    }
}
