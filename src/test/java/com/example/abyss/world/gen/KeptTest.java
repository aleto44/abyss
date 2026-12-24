package com.example.abyss.world.gen;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A file that isn't exactly what was kept is as good as none. */
class KeptTest {

    private static final Class<?> CODE = PerSeed.class;

    @TempDir
    Path dir;
    private Kept kept;
    private final int[] thing = {3, 1, 4, 1, 5, 9, 2, 6};

    @BeforeEach
    void keepsSomething() {
        kept = new Kept(dir.resolve("kept"));
        assertNull(look(7), "nothing yet");
        kept.keep("thing", 7, thing, CODE);
        assertTrue(Kept.settle(20));
        assertArrayEquals(thing, look(7));
    }

    private int[] look(long seed) {
        return kept.look("thing", seed, int[].class, CODE);
    }

    private Path file(long seed) {
        return dir.resolve("kept").resolve(seed + "-thing.kept");
    }

    @Test
    void aDamagedOneIsNone() throws Exception {
        byte[] whole = Files.readAllBytes(file(7));
        for (int i = 0; i < whole.length; i++) {
            byte[] broken = whole.clone();
            broken[i] ^= 0x10;
            Files.write(file(7), broken);
            assertNull(look(7), "byte " + i);
        }
        for (int length = 0; length < whole.length; length++) {
            Files.write(file(7), Arrays.copyOf(whole, length));
            assertNull(look(7), "only " + length + " bytes");
        }
        Files.write(file(7), Arrays.copyOf(whole, whole.length + 1));
        assertNull(look(7), "one byte more");
        kept.keep("thing", 7, thing, CODE); // written again
        assertTrue(Kept.settle(20));
        assertArrayEquals(whole, Files.readAllBytes(file(7)));
    }

    @Test
    void oneOfAnotherSeedOrOtherCodeIsNone() throws Exception {
        Files.copy(file(7), file(8));
        assertNull(look(8));
        assertNull(kept.look("thing", 7, int[].class, Kept.class));
        assertNull(kept.look("thing", 7, String.class, CODE), "not what was asked for");
    }

    @Test
    void whatCantBeWrittenIsWorkedOutEveryTime() throws Exception {
        kept.keep("thing", 7, List.of(new Object()), CODE);
        assertTrue(Kept.settle(20));
        assertArrayEquals(thing, look(7), "what was there stays");
        assertEquals(1, Files.list(dir.resolve("kept")).count(), "nothing half written");
        Kept nowhere = new Kept(null);
        assertFalse(nowhere.on());
        nowhere.keep("thing", 7, thing, CODE);
        assertNull(nowhere.look("thing", 7, int[].class, CODE));
    }

    @Test
    void onlyTheLastFewSeedsStay() throws Exception {
        Path mine = dir.resolve("kept/notes.txt");
        Files.writeString(mine, "not one of these files");
        Path half = dir.resolve("kept/7-thing.kept.1234.new");
        Files.writeString(half, "left by a game that was killed");
        Files.setLastModifiedTime(half, FileTime.fromMillis(1));
        for (int seed = -4; seed < 7; seed++) {
            Files.setLastModifiedTime(file(7), FileTime.fromMillis(System.currentTimeMillis() + 5000)); // still played
            kept.keep("thing", seed, thing, CODE);
            assertTrue(Kept.settle(20));
            assertArrayEquals(thing, look(seed));
        }
        assertArrayEquals(thing, look(7));
        assertNull(look(-4));
        assertTrue(Files.exists(mine));
        assertFalse(Files.exists(half));
        assertEquals(6, Files.list(dir.resolve("kept")).count(), "five seeds, and what isn't ours");
    }
}
