package com.example.abyss.core;

import com.example.abyss.mob.Called;
import com.example.abyss.mob.Pit;
import com.example.abyss.sound.Noises;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreatureCommandTest {

    @Test
    void eachIsFoundByWhatSomebodyWouldCallIt() {
        assertEquals("STILTWALKER", Called.kind("stilt"));
        assertEquals("STILTWALKER", Called.kind("Stiltwalkers"));
        assertEquals("FALSESHELF", Called.kind("falseshelf"));
        assertEquals("FALSESHELF", Called.kind("false_shelf"));
        assertEquals("HOLDFASTS", Called.kind("lilies"));
        assertEquals("EELS", Called.kind("eels"));
        assertEquals("OLDONE", Called.kind("oldone"));
        assertNull(Called.kind("dragon"));
    }

    @Test
    void thereIsAWayToSeeEachOfThem() {
        Pit pit = new Pit(42, new Noises());
        List<String> wrong = new ArrayList<>();
        Called.NAMES.forEach((name, kind) -> {
            if (kind.equals("-") || List.of("GLIMS", "MOTHS").contains(kind)) {
                return;
            }
            GameCommands.Spot s = CreatureCommand.home(pit, kind, 0, 0, 0, false, 42);
            if (s == null) {
                wrong.add(name);
            }
        });
        assertTrue(wrong.isEmpty(), "none of these: " + wrong);
    }
}
