package com.example.abyss.core;

import com.example.abyss.entity.Player;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.SaveFile;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.water.WaterFlow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What becomes of a world when the game crashes. */
class WorldSaverTest {

    @TempDir
    Path folder;

    private final World world = new World();
    private final Air air = new Air(42);
    private final WorldEdits edits = new WorldEdits();
    private final Player player = new Player(0, 10, 0);

    private void save(WorldSaver saver, double age) {
        air.setAge(age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        saver.save(42, air, player, new WaterFlow(world), edits, List.of(), new Powers(world, air, regrowth, (x, y, z) -> false, regrowth::changed), Map.of());
    }

    private static double age(Path file) throws IOException {
        return SaveFile.read(file).state().age();
    }

    @Test
    void aCrashSavesTheWorldAndKeepsTheSaveFromBefore() throws IOException {
        Path file = folder.resolve("a.abyss");
        WorldSaver saver = new WorldSaver(file, false);
        save(saver, 100);
        String said = saver.rescue(() -> save(saver, 130));
        assertEquals(130, age(file), said);
        assertEquals(100, age(WorldSaver.beforeCrash(file)), said);
        try (var files = Files.list(folder)) {
            assertEquals(2, files.count(), "nothing else is left lying about");
        }
    }

    @Test
    void aNewWorldIsSavedToo() throws IOException {
        Path file = folder.resolve("a.abyss");
        WorldSaver saver = new WorldSaver(file, false);
        saver.rescue(() -> save(saver, 7));
        assertEquals(7, age(file));
        assertFalse(Files.exists(WorldSaver.beforeCrash(file)));
    }

    @Test
    void aWorldTooBrokenToSaveStaysAsItWasSavedLast() throws IOException {
        Path file = folder.resolve("a.abyss");
        WorldSaver saver = new WorldSaver(file, false);
        save(saver, 100);
        String said = saver.rescue(() -> {
            throw new NullPointerException("half a world");
        });
        assertTrue(said.contains("half a world"), said);
        assertEquals(100, age(file));
        assertFalse(Files.exists(WorldSaver.beforeCrash(file)));
    }

    /** What broke may be in the save: one that crashes each time it is opened must not push out the last good one. */
    @Test
    void aCrashRightAfterOpeningLeavesBothSavesAlone() throws IOException {
        Path file = folder.resolve("a.abyss");
        WorldSaver before = new WorldSaver(file, false);
        save(before, 100);
        before.rescue(() -> save(before, 130));
        byte[] was = Files.readAllBytes(file);
        byte[] older = Files.readAllBytes(WorldSaver.beforeCrash(file));

        WorldSaver again = new WorldSaver(file, false);
        again.isDue(5, edits);
        again.rescue(() -> save(again, 135));
        assertArrayEquals(was, Files.readAllBytes(file));
        assertArrayEquals(older, Files.readAllBytes(WorldSaver.beforeCrash(file)));
    }
}
