package com.example.abyss.life;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What creatures and guards make of the dark, and of a light in it. */
class NatureTest {

    @Test
    void everyAnimalHasItsHours() {
        for (Beasts.Kind k : List.of(Beasts.goat(), Beasts.sheep(), Beasts.hare(), Beasts.dog(), Beasts.cat(), Beasts.hen(), Beasts.crab())) {
            assertNotEquals(Nature.of("nothing at all"), Nature.of(k.name()), k.name() + " has none of its own");
        }
        for (double own = 0; own <= 1; own += 0.25) {
            assertTrue(Nature.Up.DAY.at(12, own) && !Nature.Up.DAY.at(0, own));
            assertTrue(Nature.Up.NIGHT.at(0, own) && !Nature.Up.NIGHT.at(12, own));
            assertTrue(Nature.Up.ALWAYS.at(0, own) && Nature.Up.ALWAYS.at(12, own));
        }
    }

    @Test
    void oneIsHardToSeeInTheDarkAndEasyInALight() {
        assertEquals(1, Senses.seen(1, 0));
        assertTrue(Senses.seen(0, 0) < 0.25f);
        assertTrue(Senses.seen(0.2f, 0) > Senses.seen(0.05f, 0));
        assertTrue(Senses.seen(0, 0.8f) >= 0.8f, "for whoever sees in the dark it makes little odds");
    }

    @Test
    void aLightShowsMuchFurtherThanItLightsAndNotByDay() {
        assertTrue(Senses.shows(20, 0.05f) > 40);
        assertEquals(0, Senses.glimmers(1), "by day no lamp shines across the abyss");
        assertEquals(1, Senses.glimmers(com.example.abyss.WorldConstants.FULL_MOON_LIGHT), "but it does under a full moon");
        assertEquals(0, Senses.shows(20, 1));
        assertTrue(Senses.steps(0) == 0 && Senses.steps(2) < Senses.steps(4) && Senses.steps(4) < Senses.steps(7));
        assertTrue(Senses.shows(20, 0.05f) > Senses.steps(7), "a light gives one away before one's steps do");
    }
}
