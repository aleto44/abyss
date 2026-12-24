package com.example.abyss.world.edit;

import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** What was dug and built is saved as it is, whatever was packed of it before. */
class SaveFileTest {

    private static final SaveFile.State STATE = new SaveFile.State(42, 1e6, 12f, 1, -2, 3, 4, 5, true);

    @TempDir
    Path dir;

    private final Random random = new Random(5);

    @Test
    void whatChangedAfterItWasPackedIsSavedAsItIsNow() throws Exception {
        WorldEdits edits = new WorldEdits();
        for (int round = 0; round < 60; round++) {
            for (int i = 0; i < 200; i++) {
                change(edits);
            }
            if (round % 3 > 0) {
                edits.pack(round % 2 * 20_000L); // as in the frames before a save
            }
            if (round % 5 == 0) {
                same(edits, saved(edits).edits());
            }
        }
        same(edits, saved(edits).edits());
    }

    /** One of all the things that can happen to a block, in a few chunks, so that they happen to the same ones. */
    private void change(WorldEdits edits) {
        int x = random.nextInt(70) - 35;
        int y = random.nextInt(8) - 304;
        int z = random.nextInt(12);
        WorldEdits.Edit there = edits.get(x, y, z);
        switch (random.nextInt(8)) {
            case 0 -> edits.forget(x, y, z);
            case 1 -> edits.restamp(x, y, z, WorldEdits.THICK, random.nextInt(1000));
            case 2 -> edits.record(x, y, z, 3, there == null ? 0 : there.was, null, WorldEdits.BY_HAND, 5); // back to what it was
            case 3 -> {
                byte[] cubes = new byte[FineBlocks.CUBES];
                random.nextBytes(cubes);
                edits.record(x, y, z, 3, VoxelType.FINE.id(), cubes, WorldEdits.THIN, random.nextInt(1000));
            }
            default -> edits.record(x, y, z, 3, random.nextInt(9), null, random.nextInt(5), random.nextInt(1000));
        }
    }

    @Test
    void aSaveIsOfOneMoment() throws Exception {
        WorldEdits edits = new WorldEdits();
        for (int i = 0; i < 500; i++) {
            change(edits);
        }
        SaveFile.Encoded then = encode(edits);
        SaveFile.write(dir.resolve("then"), then);
        WorldEdits copy = SaveFile.read(dir.resolve("then")).edits();
        for (int i = 0; i < 500; i++) {
            change(edits); // while it is being written
        }
        SaveFile.write(dir.resolve("late"), then);
        same(copy, SaveFile.read(dir.resolve("late")).edits());
    }

    @Test
    void aSaveCutOffInTheMiddleLeavesTheOneBefore() throws Exception {
        WorldEdits edits = new WorldEdits();
        change(edits);
        edits.record(1, 2, 3, 4, 5, null, 0, 6);
        Path file = dir.resolve("world.abyss");
        SaveFile.write(file, encode(edits));
        byte[] whole = Files.readAllBytes(file);
        // What a game that was killed leaves beside it.
        Files.write(dir.resolve("world.abyss.new"), Arrays.copyOf(whole, whole.length / 2));
        same(edits, SaveFile.read(file).edits());
        edits.record(1, 2, 4, 4, 5, null, 0, 6);
        SaveFile.write(file, encode(edits));
        same(edits, SaveFile.read(file).edits());
        assertEquals(1, Files.list(dir).count());
        Files.write(file, Arrays.copyOf(whole, whole.length / 2));
        assertThrows(IOException.class, () -> SaveFile.read(file), "half a file is no world");
    }

    /** Written by the version of 2026-12-24 that put every block into the save anew each time. */
    @Test
    void anOldSaveLoads() throws Exception {
        Path old = Path.of(SaveFileTest.class.getResource("/saves/before-packing.abyss").toURI());
        SaveFile.Loaded read = SaveFile.read(old);
        assertEquals(STATE, read.state());
        assertEquals(5, read.water().get(-77L));
        assertEquals(1, read.lying().size());
        assertEquals(1, read.falling().size());
        assertArrayEquals(new byte[]{1, 2, 3}, read.sections().get("player"));
        WorldEdits expected = new WorldEdits();
        for (int i = 0; i < 3000; i++) {
            byte[] cubes = null;
            int to = i % 7;
            if (i % 50 == 0) {
                cubes = new byte[FineBlocks.CUBES];
                for (int k = 0; k < cubes.length; k++) {
                    cubes[k] = (byte) (k * i % 5);
                }
                to = VoxelType.FINE.id();
            }
            expected.record(i * 37 % 200 - 100, i * 13 % 90 - 300, i * 71 % 160 - 80, 9, to, cubes, i % 7, i * 1.5);
        }
        same(expected, read.edits());
        // And comes out the same once it was saved again.
        same(expected, saved(read.edits()).edits());
    }

    private static SaveFile.Encoded encode(WorldEdits edits) {
        LongMap<Integer> water = new LongMap<>();
        water.put(-77L, 5);
        return SaveFile.encode(STATE, edits, water, List.of(), List.of(), Map.of());
    }

    private SaveFile.Loaded saved(WorldEdits edits) throws IOException {
        Path file = dir.resolve("saved");
        SaveFile.write(file, encode(edits));
        return SaveFile.read(file);
    }

    private static void same(WorldEdits a, WorldEdits b) {
        assertEquals(a.size(), b.size());
        assertEquals(a.chunks().size, b.chunks().size);
        for (LongMap.Entry<IntMap<WorldEdits.Edit>> chunk : new LongMap.Entries<IntMap<WorldEdits.Edit>>(a.chunks())) {
            IntMap<WorldEdits.Edit> other = b.in(chunk.key);
            assertEquals(chunk.value.size, other.size);
            for (IntMap.Entry<WorldEdits.Edit> e : new IntMap.Entries<WorldEdits.Edit>(chunk.value)) {
                WorldEdits.Edit o = other.get(e.key);
                assertEquals(e.value.was, o.was);
                assertEquals(e.value.now, o.now);
                assertEquals(e.value.stage, o.stage);
                assertEquals(e.value.time, o.time);
                assertArrayEquals(e.value.cubes, o.cubes);
            }
        }
    }
}
