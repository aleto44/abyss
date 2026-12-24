package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.places.Story.Maker;

import java.util.EnumSet;
import java.util.Set;

import static com.example.abyss.world.gen.places.Hollow.Shape.ALCOVE;
import static com.example.abyss.world.gen.places.Hollow.Shape.CAVERN;
import static com.example.abyss.world.gen.places.Hollow.Shape.CLEFT;
import static com.example.abyss.world.gen.places.Hollow.Shape.SINK;
import static com.example.abyss.world.gen.places.Hollow.Shape.UNDERCUT;

/**
 * The sorts of places people left behind, how much room each may take ({@link Sort}), and whose work it is. Where each turns up and how often is in
 * {@link Rates}.
 */
enum Kind {
    /** Somebody who died there, alone in a nook. */
    ALONE("lone delver", 14, 8, 10, 4, Camps::alone, in(3, 3, 2.6, CAVERN, CLEFT, ALCOVE, SINK), Maker.TOWN, Maker.COMPANY, Maker.FIRST),
    GRAVES("graves", 24, 8, 12, 4, Stones::graves, in(7, 4.5, 3.2, ALCOVE, CAVERN, SINK), Maker.TOWN, Maker.COMPANY, Maker.FIRST),
    /** One scraped into a sheer wall over a drop. */
    HOLE("sleeping hole", 24, 16, 10, 4, Works::hole, null, Maker.TOWN, Maker.COMPANY),
    CAMP("camp", 24, 12, 12, 4, Camps::camp, in(7.6, 7.6, 4, ALCOVE, CAVERN, SINK), Maker.TOWN),
    LEAN_TO("lean-to", 19, 10, 12, 4, Camps::leanTo, in(5.5, 6, 3.4, ALCOVE, CAVERN, SINK), Maker.TOWN),
    BOAT("boat", 28, 10, 12, 4, Works::boat, in(8.5, 5, 3.2, UNDERCUT), Maker.TOWN),
    HUT("hut", 26, 16, 14, 8, Huts::hut, in(6.6, 6.8, 4.8, ALCOVE, CAVERN, SINK), Maker.TOWN, Maker.COMPANY),
    STATION("way station", 34, 16, 14, 8, Huts::station, in(12.6, 7.4, 4.8, ALCOVE, CAVERN), Maker.COMPANY),
    /** Hung under a limb of the forest. */
    BASKET("basket", 20, 10, 14, 4, Works::basket, null, Maker.COMPANY),
    CELL("rock room", 34, 14, 14, 4, Cells::cell, in(5, 4, 3.4, ALCOVE, CAVERN, CLEFT), Maker.COMPANY, Maker.FIRST),
    WALLED("walled cave", 30, 16, 14, 4, Cells::walled, new Hollow.Want(7, 7, 4.2, true, CAVERN), Maker.COMPANY, Maker.FIRST),
    /** Rooms of laid stone along the back of a cave. */
    CLIFF_HOUSE("cliff house", 26, 14, 10, 8, Cliffs::house, in(13, 6.5, 5.4, ALCOVE), Maker.FIRST, Maker.COMPANY),
    /** A front of timber across one. */
    CAVE_HOUSE("cave house", 24, 14, 10, 4, Cliffs::front, in(7, 8, 4.2, ALCOVE, CAVERN), Maker.TOWN, Maker.COMPANY),
    /** A floor wedged between the sides of a cleft. */
    LOFT("loft", 20, 16, 10, 4, Cliffs::loft, in(3.2, 7, 6, CLEFT), Maker.TOWN, Maker.COMPANY),
    /** A gallery dug after something that lay in the rock. */
    DIGGING("digging", 28, 14, 10, 4, Digs::digging, in(6, 4.5, 3.4, ALCOVE, CAVERN), Maker.TOWN, Maker.COMPANY),
    /** Niches for their dead in the walls of a cave. */
    NICHES("burial cave", 24, 12, 10, 4, Digs::niches, in(6.5, 6, 3.6, CAVERN, SINK), Maker.COMPANY, Maker.FIRST),
    STONE_HUTS("stone huts", 30, 12, 14, 8, Stones::huts, in(11, 7.5, 4.4, ALCOVE, CAVERN, SINK), Maker.FIRST),
    RING("ring", 32, 20, 14, 8, Elders::ring, in(8, 5, 6.4, ALCOVE, CAVERN), Maker.ELDER),
    /** A round hall in the rock behind a ring one steps through. */
    HALL("hall", 34, 14, 14, 4, Digs::hall, in(6.6, 4, 5.4, ALCOVE, CAVERN), Maker.ELDER),
    SUNK_HOUSE("round house", 32, 14, 14, 4, Elders::house, in(8.6, 8.6, 4.2, ALCOVE, CAVERN, SINK), Maker.ELDER),
    STAIR("stair", 32, 16, 14, 8, Elders::stair, in(10.4, 6, 8.4, ALCOVE, CAVERN), Maker.ELDER),
    /** One house of the town round the whirlpool's mouth. */
    ABOUT("town house", 28, 14, 20, 4, Elders::about, null, Maker.ELDER),
    /** Stores left behind, to be fetched later. */
    CACHE("cache", 14, 8, 10, 4, Camps::cache, in(3.6, 3.2, 2.8, CAVERN, CLEFT, ALCOVE, SINK), Maker.TOWN, Maker.COMPANY, Maker.FIRST);

    final Sort sort;
    final Set<Maker> makers;

    Kind(String label, int side, int up, int down, int seen, Work.Builder builder, Hollow.Want want, Maker first, Maker... more) {
        sort = new Sort(label, side, up, down, seen, builder, want).within(Sort.REACH);
        makers = EnumSet.of(first, more);
    }

    private static Hollow.Want in(double wide, double deep, double high, Hollow.Shape... shapes) {
        return new Hollow.Want(wide, deep, high, shapes);
    }
}
