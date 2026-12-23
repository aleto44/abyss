package com.example.abyss.life;

import com.example.abyss.item.Kind;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What delvers have on, by how far they have come. */
class LooksTest {

    @Test
    void aboutHalfOfTheMostExperiencedHaveCoveredWhatTheyAre() {
        for (int rank = 0; rank < 5; rank++) {
            int covered = 0;
            int bare = 0;
            for (int dice = 0; dice < 1000; dice++) {
                Outfit o = Looks.delver(dice * 7919, rank).outfit;
                covered += o.body != null ? 1 : 0;
                bare += o.body == null && o.head == null ? 1 : 0;
                assertTrue(o.head == null || o.head.part == Kind.Part.HEAD);
                assertTrue(o.body == null || o.body.part == Kind.Part.BODY);
            }
            if (rank < 3) {
                assertEquals(0, covered, "nothing to hide yet at rank " + rank);
            } else {
                assertTrue(covered > 420 && covered < 580, covered + " at rank " + rank);
                assertTrue(bare > 250, bare + " at rank " + rank);
            }
        }
    }
}
