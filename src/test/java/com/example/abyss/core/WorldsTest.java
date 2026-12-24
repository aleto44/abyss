package com.example.abyss.core;

import com.example.abyss.core.Worlds.World;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.item.Party;
import com.example.abyss.world.edit.SaveFile;
import com.example.abyss.world.edit.WorldEdits;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The worlds on the shelf: made, named and thrown away; and one from before there were several, which must come through as it was. */
class WorldsTest {

    @TempDir
    Path saves;

    private static byte[] save(Path to, long seed, double age) throws IOException {
        SaveFile.write(to, SaveFile.encode(new SaveFile.State(seed, age, 0, 1, 2, 3, 4, 5, false), new WorldEdits(), new LongMap<>(), List.of(), List.of()));
        return Files.readAllBytes(to);
    }

    @Test
    void theWorldFromBeforeComesFirstAndIsCopiedUntouched() throws IOException {
        byte[] was = save(saves.resolve("world.abyss"), 42, 3600);
        save(saves.resolve("another-one.abyss"), 42, 60);
        Files.writeString(saves.resolve("torn.abyss"), "not a save");
        Worlds worlds = new Worlds(saves);
        assertEquals(List.of("The first way down", "Another one"), worlds.all().stream().map(World::name).toList());
        World first = worlds.all().getFirst();
        assertEquals(42, first.seed());
        assertFalse(first.hard());
        assertArrayEquals(was, Files.readAllBytes(worlds.save(first)));
        assertArrayEquals(was, Files.readAllBytes(saves.resolve(Worlds.KEPT).resolve("world.abyss")));
        assertTrue(Files.exists(saves.resolve("torn.abyss")), "what can't be read stays where it is");
        // Played on, the copy stays what it was; and new ones come after it.
        save(worlds.save(first), 42, 7200);
        worlds.make("Deep end", "7", true, Party.MANY);
        Worlds again = new Worlds(saves);
        assertEquals(List.of("The first way down", "Another one", "Deep end"), again.all().stream().map(World::name).toList());
        assertArrayEquals(was, Files.readAllBytes(saves.resolve(Worlds.KEPT).resolve("world.abyss")));
    }

    @Test
    void aWorldKeepsItsNameSeedAndWhatDyingTakesUntilItIsThrownAway() {
        Worlds worlds = new Worlds(saves);
        World a = worlds.make("  Fog  ", "fog", false, Party.ALONE);
        World b = worlds.make("", "", true, Party.FEW);
        assertEquals("Fog", a.name());
        assertEquals(Worlds.seed("Fog"), a.seed(), "a word is the same seed however it is written");
        assertEquals(-12, Worlds.seed("-12"));
        assertNotEquals(a.seed(), b.seed());
        assertNotEquals(worlds.save(a), worlds.save(b));
        worlds.rename(a, "Mist");
        worlds.rename(a, "  ");
        worlds.left(b, 2 * WorldSaver.DAY, "Rowan", 3, false);
        Worlds again = new Worlds(saves);
        World c = again.all().getLast();
        assertTrue(again.all().getFirst().sits && !c.sits, "in a new world somebody has yet to get their helmet");
        assertEquals("Mist", again.all().getFirst().name());
        assertTrue(c.party == Party.FEW && again.all().getFirst().party == Party.ALONE);
        assertTrue(c.hard() && c.dead() == 3 && c.delver().equals("Rowan") && c.days() == 2 && c.seed() == b.seed());
        again.delete(c);
        assertEquals(1, new Worlds(saves).all().size());
        assertFalse(Files.exists(again.save(c)));
        assertTrue(Files.exists(saves));
    }
}
