package com.example.abyss.item;

import com.example.abyss.world.gen.Layer;

/**
 * What lives in the abyss and has a page in the knowledge book: seeing it gives the drawing and the name, seeing it do something the note. The first two
 * come down from above and are in the world. The rest, each layer's own ({@code docs/game/ecology.md}), aren't yet: older delvers have drawn them
 * in the master ledger, and from there they are copied. Kept by name.
 */
public enum Creature {
    GOAT(Layer.THE_EDGE, "Goat", ""),
    BONEDROPPER(Layer.THE_EDGE, "Bonedropper", ""),
    STAIRGOAT(Layer.THE_EDGE, "Stairgoat", "Its tracks are safe."),
    MOSS_OX(Layer.FOREST_DEPTHS, "Moss ox", "Paths lead to water. Don't stand between."),
    CURTAIN_CAT(Layer.FOREST_DEPTHS, "Curtain cat", "Won't pounce while you look at it."),
    ISLEHOPPER(Layer.HANGING_GARDENS, "Islehopper", "Only lands where it holds. Follow it."),
    TUMBLER(Layer.HANGING_GARDENS, "Tumblers", "Harmless. Drift on the breath."),
    LIMPET(Layer.THE_THROAT, "Throat limpet", "Clicks shut: wind turns in half a minute."),
    GLIDER(Layer.THE_THROAT, "Throat glider", "All flying: the wind is with you."),
    NET_SPINNER(Layer.THE_THROAT, "Net-spinner", "Its net holds a delver. For a while."),
    FLOATER(Layer.CLOUD_FLOOR, "Cloud floater", "Glowing threads are a lure."),
    LISTENER(Layer.CLOUD_FLOOR, "Listener", "Blind. Strikes at the last sound."),
    STILTWALKER(Layer.CLOUD_FLOOR, "Stiltwalker", "Same loop every year. Can be ridden."),
    SEAMSNAKE(Layer.THE_SPLINTERS, "Seamsnake", "One crack, two ends. Watch the other one."),
    FALSE_SHELF(Layer.THE_SPLINTERS, "False shelf", "No mushrooms on it: not a shelf."),
    UNDERSWINGER(Layer.UPSIDE_DOWN_FOREST, "Underswinger", "Steals what dangles. Will trade."),
    PODFALL(Layer.UPSIDE_DOWN_FOREST, "Podfall", "A pod that turns to follow you."),
    LOGBACK(Layer.OCEANIA, "Logback", "Dives before an eruption. Get off."),
    LEAFWHALE(Layer.OCEANIA, "Leafwhale", "Slow. Can't see you."),
    SECOND_SHORE(Layer.OCEANIA, "Second shore", "Mussels mark the line. Under it you cook."),
    HOLDFAST(Layer.THE_DRAIN, "Holdfast lily", "Folds before an eruption, lowest first."),
    VENT_WORMS(Layer.THE_BOILER, "Vent worms", "Plumes out: cross. In: wait."),
    GLASS_CRAB(Layer.THE_BOILER, "Glass crab", "Its shed coat is very sharp."),
    KETTLEBACK(Layer.THE_BOILER, "Kettleback", "Whistles before it blows.");

    public final Layer layer;
    public final String label;
    /** Empty for as long as there is nothing to be learned from watching it. */
    public final String note;

    Creature(Layer layer, String label, String note) {
        this.layer = layer;
        this.label = label;
        this.note = note;
    }

    /** Whether it can be met. */
    public boolean about() {
        return this == GOAT || this == BONEDROPPER;
    }
}
