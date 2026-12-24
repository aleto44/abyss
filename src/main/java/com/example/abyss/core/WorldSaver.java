package com.example.abyss.core;

import com.badlogic.gdx.Gdx;
import com.example.abyss.entity.Player;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.edit.Habit;
import com.example.abyss.world.edit.SaveFile;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.water.WaterFlow;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Keeps the world being played in its save file: loads it at the start, saves it every
 * {@value #EVERY_SECONDS} s and on closing. What it is at one moment is put together on the main thread, most of it bit by bit in the frames
 * before ({@link WorldEdits#pack}), and compressed and written on a thread of its own.
 */
final class WorldSaver {

    /** A game day, in seconds of play. */
    static final double DAY = Habit.DAY;
    private static final float EVERY_SECONDS = 60f;
    /** For so many seconds before that, what changed is packed, so many nanoseconds a frame. */
    private static final float AHEAD_SECONDS = 20f;
    private static final long AHEAD_NANOS = 100_000;
    /** The section with the time of day: how far it is from the world's age. */
    private static final String HOUR = "hour";

    private final Path file;
    /** Only looked at, never saved or set aside: for pictures of a saved world. */
    private final boolean readOnly;
    private final ExecutorService writer = Executors.newSingleThreadExecutor();
    private SaveFile.Loaded loaded;
    /** The sections of the save by name; those nobody here knows are written back as they were. */
    private final Map<String, byte[]> sections = new LinkedHashMap<>();
    private float sinceSave;

    WorldSaver(Path file, boolean readOnly) {
        this.readOnly = readOnly;
        this.file = file;
    }

    /**
     * Reads the save if there is one, and says which seed the world is of: the save's own, else the one given. One that can't be read
     * is set aside, never written over.
     */
    long load(long seed) {
        if (readOnly && !Files.exists(file)) {
            throw new IllegalArgumentException("No saved world " + file);
        }
        if (!Files.exists(file)) {
            return seed;
        }
        try {
            SaveFile.Loaded read = SaveFile.read(file);
            loaded = read;
            read.edits().pack(Long.MAX_VALUE / 2); // now, while nobody sees a frame wait for it
            sections.putAll(read.sections());
            Gdx.app.log("Abyss", "Loaded " + file + ": " + read.edits().size() + " blocks changed");
            return read.state().seed();
        } catch (IOException | RuntimeException e) {
            if (readOnly) {
                throw new IllegalStateException("Can't read the saved world " + file, e);
            }
            Path aside = file.resolveSibling(file.getFileName() + ".unreadable-" + System.currentTimeMillis());
            try {
                Files.move(file, aside);
            } catch (IOException moving) {
                throw new UncheckedIOException("Can't read or set aside the save " + file, moving);
            }
            Gdx.app.error("Abyss", "Couldn't read the save, so this is a new world. The old file is " + aside, e);
            return seed;
        }
    }

    /** The loaded world's edits, or none in a new world. */
    WorldEdits edits() {
        return loaded == null ? new WorldEdits() : loaded.edits();
    }

    /** Whether nothing was loaded, or it has been put back already. */
    boolean isNew() {
        return loaded == null;
    }

    /** What was kept in named sections; empty in a new world. */
    Map<String, byte[]> sections() {
        return sections;
    }

    /**
     * Puts the clock, the player, the water and the rubble in the air back as they were saved, and
     * returns what was lying about.
     */
    List<SaveFile.Lying> restore(Air air, Player player, WaterFlow water, Powers powers) {
        if (loaded == null) {
            return List.of();
        }
        SaveFile.State s = loaded.state();
        air.setAge(s.age());
        air.setTime(s.clock());
        byte[] hour = sections.get(HOUR);
        if (hour == null) {
            air.day.set(Day.STARTS, s.age()); // from before there were days: a morning
        } else {
            air.day.setShift(ByteBuffer.wrap(hour).getDouble());
        }
        player.teleport(s.x(), s.y(), s.z());
        player.yaw = s.yaw();
        player.pitch = s.pitch();
        player.flying = s.flying();
        water.levels().putAll(loaded.water());
        powers.restore(loaded.falling());
        List<SaveFile.Lying> lying = loaded.lying();
        loaded = null;
        return lying;
    }

    /** Whether it is time to save again. Asked every frame: when it soon will be, some of the work is done already. */
    boolean isDue(float dt, WorldEdits edits) {
        sinceSave += dt;
        if (sinceSave >= EVERY_SECONDS - AHEAD_SECONDS && !readOnly) {
            edits.pack(AHEAD_NANOS);
        }
        return sinceSave >= EVERY_SECONDS;
    }

    void save(long seed, Air air, Player player, WaterFlow water, WorldEdits edits, List<SaveFile.Lying> lying,
              Powers powers, Map<String, byte[]> kept) {
        sinceSave = 0;
        if (readOnly) {
            return;
        }
        sections.putAll(kept);
        sections.put(HOUR, ByteBuffer.allocate(Double.BYTES).putDouble(air.day.shift()).array());
        SaveFile.Encoded save = SaveFile.encode(new SaveFile.State(seed, air.age(), air.time(), player.x, player.y,
                player.z, player.yaw, player.pitch, player.flying), edits, water.levels(), lying,
                powers.falling(), sections);
        writer.execute(() -> {
            try {
                SaveFile.write(file, save);
            } catch (IOException e) {
                Gdx.app.error("Abyss", "Couldn't save the world to " + file, e);
            }
        });
    }

    /** Waits for the last save to reach the disk. */
    void close() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(30, TimeUnit.SECONDS)) {
                Gdx.app.error("Abyss", "The last save didn't finish");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
