package com.example.abyss.item;

import com.example.abyss.world.gen.Layer;

/**
 * What the light about an artifact means, which anybody in the town can tell; and what a layer is like, as the knowledge book puts it once somebody has seen it happen there ({@code docs/game/knowledge.md}). In the order they
 * stand on the page; how it grows back comes last. Kept by name.
 */
public enum Hint {
    LIGHT_WHITE(Rarity.COMMON, "White: common."),
    LIGHT_GREEN(Rarity.RARE, "Green: rare."),
    LIGHT_PURPLE(Rarity.UNIQUE, "Purple: epic."),
    LIGHT_GOLD(Rarity.LEGENDARY, "Gold: legendary."),
    LIGHT_BLUE((Rarity) null, "Blue, sinking in: it helps and it harms. Think first."),
    EDGE_FALLS(Layer.THE_EDGE, "Falling kills most."),
    EDGE_GROWS(Layer.THE_EDGE, "Vines grow to the light. Dark doorways stay clear.", true),
    DEPTHS_GROWS(Layer.FOREST_DEPTHS, "Overgrows fast, from the light side.", true),
    GARDENS_LEAPS(Layer.HANGING_GARDENS, "Long jumps. Broken rock floats."),
    GARDENS_GROWS(Layer.HANGING_GARDENS, "Grows in from every side, floor too.", true),
    THROAT_BREATHES(Layer.THE_THROAT, "Out-breath up, in-breath down."),
    THROAT_GROWS(Layer.THE_THROAT, "Wind scours off what sticks out. Limpets take the holes.", true),
    CLOUD_GROWS(Layer.CLOUD_FLOOR, "Roots tip slabs. Spires stay put.", true),
    SPLINTERS_GROWS(Layer.THE_SPLINTERS, "Cracks spread along live roots.", true),
    UPSIDE_LIT(Layer.UPSIDE_DOWN_FOREST, "Light from below. Don't drop things."),
    UPSIDE_GROWS(Layer.UPSIDE_DOWN_FOREST, "Branches graft onto anything solid.", true),
    OCEANIA_COOKS(Layer.OCEANIA, "Below the line, the water cooks."),
    OCEANIA_GROWS(Layer.OCEANIA, "What the tide covers gets crusted over.", true),
    DRAIN_RUNS(Layer.THE_DRAIN, "Air down the middle, water round it."),
    DRAIN_ERUPTS(Layer.THE_DRAIN, "It erupts. Be out of the shaft by then."),
    DRAIN_GROWS(Layer.THE_DRAIN, "Crystal grows wherever the water runs.", true),
    BOILER_HEAT(Layer.THE_BOILER, "Heat kills before anything else does."),
    BOILER_GROWS(Layer.THE_BOILER, "Obsidian holds. Little else does.", true),
    SOURCE_IS(Layer.THE_SOURCE, "Nothing here is finished."),
    SOURCE_GROWS(Layer.THE_SOURCE, "What stays here changes.", true);

    /** Where it is so; the ground above for what isn't about a layer: the lights. */
    public final Layer layer;
    public final String text;
    /** Whether it is how the layer grows back. */
    public final boolean grows;
    /** Whose light it is about; null for the blue, and for whatever isn't about a light. */
    public final Rarity rarity;

    Hint(Layer layer, String text) {
        this(layer, text, false);
    }

    Hint(Rarity rarity, String text) {
        this(Layer.SURFACE, text, false, rarity);
    }

    Hint(Layer layer, String text, boolean grows) {
        this(layer, text, grows, null);
    }

    Hint(Layer layer, String text, boolean grows, Rarity rarity) {
        this.rarity = rarity;
        this.layer = layer;
        this.text = text;
        this.grows = grows;
    }

    /** Whether it is about the light of an artifact, and not about a layer. */
    public boolean light() {
        return layer == Layer.SURFACE;
    }

    /** How a layer grows back; null for the ground above, which has no page. */
    public static Hint grows(Layer l) {
        for (Hint h : values()) {
            if (h.layer == l && h.grows) {
                return h;
            }
        }
        return null;
    }
}
