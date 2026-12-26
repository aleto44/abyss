package com.example.abyss.world.gen.island;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Trees stand on the ground as it is once the town, the port and the path are dug into it. */
@Tag("slow")
class TownTreesTest {

    /** On 562013805 the cutting for the crates of the ropeway goes deep into a wood. */
    @ParameterizedTest
    @ValueSource(longs = {562013805, 42, 1749940626})
    void noTreeStandsWhereTheGroundWasDugAwayOrHeapedUp(long seed) {
        List<String> wrong = new ArrayList<>();
        int trees = 0;
        Town town = Town.forSeed(seed);
        Set<TownGround> grounds = new LinkedHashSet<>(town.grounds());
        Road road = town.road();
        for (int i = 0; i < road.x.length; i++) {
            grounds.add(road.tile((int) Math.floor(road.x[i]), (int) Math.floor(road.z[i])));
        }
        for (TownGround g : grounds) {
            for (int[] tree : IslandProcessor.trees(seed, g.fromX, g.fromZ, g.toX - 1, g.toZ - 1)) {
                trees++;
                int c = g.column(tree[0], tree[2]);
                if (g.kind(c) != TownGround.WILD && g.top(c) != tree[1]) {
                    wrong.add("a tree at " + tree[0] + " " + tree[2] + " stands at " + tree[1] + ", the ground is at " + g.top(c));
                }
            }
        }
        assertTrue(trees > 20, "hardly a tree round the town: " + trees);
        assertEquals(List.of(), wrong, wrong.size() + " of " + trees + " trees, seed " + seed);
    }
}
