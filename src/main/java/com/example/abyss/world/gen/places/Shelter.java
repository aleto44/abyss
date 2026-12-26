package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.places.Story.Ending;
import com.example.abyss.world.gen.places.Story.Maker;

/**
 * The ten shelters people keep up below, one of each in a world, each shaped by what its layer does to it ({@code docs/game/ecology.md}). Which spot each
 * takes is in {@link Shelters}; what each looks like is with whoever built it.
 */
enum Shelter {
    /** The first of the town's two camps below: sawn boards, glass and an iron stove, all of it carried down, some way under where the lifts end. */
    STOVEPIPE(Layer.THE_EDGE, new Sort("The Stovepipe", 34, 18, 12, 16, Lodges::stovepipe), Story.KEPT),
    /** The other camp: an inn on posts, for the floods, under an overhang, for what falls; as deep as a mule can go. */
    LOW_LAMP(Layer.FOREST_DEPTHS, new Sort("The Low Lamp", 30, 36, 16, 16, Lodges::lowLamp), Story.KEPT),
    /** Poles and canvas, since nothing weighs much, tied down with rope and iron. */
    TETHERED_HOUSE(Layer.HANGING_GARDENS, new Sort("The Tethered House", 24, 18, 14, 16, Slung::tethered,
            new Hollow.Want(13.6, 13.6, 8.6, false, Hollow.Shape.SINK)), Story.KEPT),
    /** A disc of stone in a wall across a cave, that the in-breath shuts and the out-breath opens. Older than any delver. */
    WIND_DOOR(Layer.THE_THROAT, new Sort("The Wind Door", 40, 14, 6, 8, Wonders::windDoor), elder(0.45)),
    /** In a hole in a spire's top, over the floods, under a roof too steep for the rain, its bell on another ledge for whatever hears it. */
    RAIN_HOUSE(Layer.CLOUD_FLOOR, new Sort("Rain House", 60, 24, 32, 16, Lodges::rainHouse,
            new Hollow.Want(9.5, 8.5, 7.2, true, Hollow.Shape.SINK)), Story.KEPT),
    /** Three shelves of fungus tied to each other, because a shelf gives way all at once. */
    BRACKET_CAMP(Layer.THE_SPLINTERS, new Sort("Bracket Camp", 58, 30, 30, 16, Slung::brackets), Story.KEPT),
    /** Baskets under a limb, with the windows and the door in the floor, where the light is. */
    HANGERS(Layer.UPSIDE_DOWN_FOREST, new Sort("The Hangers", 26, 26, 30, 16, Slung::hangers), Story.KEPT),
    /** A bell over a shaft that the sea comes into, rung by the tide. By the same people as the Wind Door. */
    TIDE_HOUSE(Layer.OCEANIA, new Sort("The Tide House", 70, 16, 18, 16, Wonders::tideHouse,
            new Hollow.Want(17, 16, 8.6, false, Hollow.Shape.ALCOVE, Hollow.Shape.CAVERN)), elder(0.3)),
    /** An iron bell in a pool on a winding ledge: one climbs in from below and sits out the eruption. */
    WAITING_BELL(Layer.THE_DRAIN, new Sort("The Waiting Bell", 40, 18, 14, 4, Deeps::waitingBell), Story.KEPT),
    /** Two domes of obsidian with water between them: while there is any left, it can't get hotter inside than water boils. */
    LAST_HOUSE(Layer.THE_BOILER, new Sort("The Last House", 36, 16, 12, 16, Deeps::lastHouse,
            new Hollow.Want(19, 19, 8.4, false, Hollow.Shape.SINK)), Story.KEPT);

    final Layer layer;
    final Sort sort;
    final Story story;

    Shelter(Layer layer, Sort sort, Story story) {
        this.layer = layer;
        // It is built right at its spot, so all the room there is to look things up in is its own.
        this.sort = sort.within(Places.REACH);
        this.story = story;
    }

    /** One that the older people made and delvers still use. */
    private static Story elder(double old) {
        return new Story(Maker.ELDER, Ending.KEPT, old, 0);
    }
}
