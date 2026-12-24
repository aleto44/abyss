package com.example.abyss.item;

import com.example.abyss.world.gen.Layer;

/**
 * What lives in the abyss and has a page in the knowledge book: seeing it gives the drawing and the name, seeing it do something the note. What lives in the
 * first two layers is in the world ({@code mob/}). The rest, each layer's own ({@code docs/game/ecology.md}), isn't yet: older delvers have drawn them
 * in the master ledger, and from there they are copied. Kept by name.
 */
public enum Creature {
    GOAT(Layer.THE_EDGE, "Goat", ""),
    BONEDROPPER(Layer.THE_EDGE, "Bonedropper", ""),
    STAIRGOAT(Layer.THE_EDGE, "Stairgoat", "Runs, if you leave it a way to."),
    CLIFF_TERN(Layer.THE_EDGE, "Cliff tern", "Goes for whatever is highest. Hold up a pick."),
    SNUFFER(Layer.THE_EDGE, "Snuffer", "Wants the lamp, not you. Hit it and it gives it back."),
    PACKWEARER(Layer.THE_EDGE, "Packwearer", "A pack with toes isn't a pack."),
    GLIM(Layer.THE_EDGE, "Glims", "Go dark at a noise. If it wasn't you, it was something."),
    MOSS_OX(Layer.FOREST_DEPTHS, "Moss ox", "Paws, then charges. Straight. Have a wall behind you."),
    CURTAIN_CAT(Layer.FOREST_DEPTHS, "Curtain cat", "Won't pounce while you look at it."),
    LAMPMOTH(Layer.FOREST_DEPTHS, "Lampmoths", "Come to any open light. So does what eats them."),
    STUMP(Layer.FOREST_DEPTHS, "The stump", "Walks only in the dark. Comes to what it hears."),
    FOLLOWER(Layer.FOREST_DEPTHS, "The follower", "Goes where you went. Not over water. Stops for meat."),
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
        return layer == Layer.THE_EDGE || layer == Layer.FOREST_DEPTHS;
    }

    /** Whether anybody who met one was in a state to draw it afterwards. */
    public boolean drawn() {
        return this != STUMP && this != FOLLOWER;
    }
}
