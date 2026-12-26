package com.example.abyss.item;

import com.example.abyss.world.gen.Layer;

/**
 * A shelter that people keep up below, as the knowledge book has it ({@code docs/game/knowledge.md}), one to a layer: coming to it gives the drawing and the
 * name, going in the note. What a note says is so of the house itself, whoever lives there, and still when nobody does any more. Kept by name.
 */
public enum Haven {
    STOVEPIPE(Layer.THE_EDGE, "The Stovepipe", "The town's. Bunks and a stove. Follow the red rags."),
    LOW_LAMP(Layer.FOREST_DEPTHS, "The Low Lamp", "The town's. An inn on posts. No mule goes deeper."),
    TETHERED_HOUSE(Layer.HANGING_GARDENS, "The Tethered House", "Tied down, or it would drift off."),
    WIND_DOOR(Layer.THE_THROAT, "The Wind Door", "In-breath shuts it, out-breath opens it."),
    RAIN_HOUSE(Layer.CLOUD_FLOOR, "Rain House", "Down a hole in a spire. Its bell hangs far off."),
    BRACKET_CAMP(Layer.THE_SPLINTERS, "Bracket Camp", "Shelves of fungus, roped together. One alone gives way."),
    HANGERS(Layer.UPSIDE_DOWN_FOREST, "The Hangers", "Baskets under a limb. In through the floor."),
    TIDE_HOUSE(Layer.OCEANIA, "The Tide House", "Its bell rings when the water is about to turn."),
    WAITING_BELL(Layer.THE_DRAIN, "The Waiting Bell", "Dive under the rim. Air inside. Sit out the eruption."),
    LAST_HOUSE(Layer.THE_BOILER, "The Last House", "Water in its walls keeps the heat off.");

    public final Layer layer;
    public final String label;
    public final String note;

    Haven(Layer layer, String label, String note) {
        this.layer = layer;
        this.label = label;
        this.note = note;
    }

    /** The one in a layer, or null. */
    public static Haven in(Layer l) {
        for (Haven h : values()) {
            if (h.layer == l) {
                return h;
            }
        }
        return null;
    }
}
