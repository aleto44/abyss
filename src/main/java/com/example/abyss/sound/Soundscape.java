package com.example.abyss.sound;

import com.example.abyss.entity.Player;
import com.example.abyss.life.Life;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.Waterfalls;
import com.example.abyss.world.power.Crash;
import com.example.abyss.world.power.Debris;
import com.example.abyss.world.voxel.VoxelType;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.function.Consumer;

/**
 * All that is heard: the one thing of this package the game talks to. It is told what goes on, each tick and each frame, and
 * looks at the world for the rest. With no speakers it only keeps the {@link Noises}. Main thread only.
 */
public final class Soundscape {

    private static final String SETTINGS = "sound.properties";

    private final long seed;
    /** Where the volume is kept and own sounds are looked for; null for neither. */
    private final Path folder;
    private final Consumer<String> log;
    private final Mixer mixer = new Mixer();
    private final Library library;
    private final SoundOut out;
    private final SoundFilm film;
    private final Noises noises = new Noises();
    private final Enclosure enclosure = new Enclosure();
    private final Waters waters = new Waters();
    private final Ambience ambience;
    /** Told of what the player makes heard, and how far that carries: whatever lives near by hears it too. */
    public interface Startles {
        void heard(double x, double y, double z, double carries);
    }

    private Startles startles = (x, y, z, carries) -> { };
    private final PlayerSounds player = new PlayerSounds(this::told);
    private final TownSounds town = new TownSounds(mixer, (s, x, y, z, loud, pitch) -> noise(s, x, y, z, loud, pitch));
    private final CrashSounds crash = new CrashSounds(this::told);
    /** Within so many blocks, along all three ways, nothing is heard while somebody has the quiet out of its jar ({@code mob/Pit} goes by the same). */
    private static final double STILL = 9;
    private boolean still;
    private double stillX;
    private double stillY;
    private double stillZ;
    private boolean mapped;
    private double now;
    private double earX;
    private double earY;
    private double earZ;
    private float volume = 0.8f;
    private boolean muted;
    /** The window is away. */
    private boolean away;
    /** One that was asked for by name, and how long it is still held. */
    private Sound asked;
    private float askedFor;

    /**
     * @param audible whether to look for speakers at all: not for pictures and films
     * @param folder  the game's own folder, or null when nothing is to be kept
     */
    public Soundscape(long seed, boolean audible, Path folder, Consumer<String> log) {
        this(seed, audible, folder, log, null);
    }

    /** The same, played into a film; {@code film} null for the speakers. */
    public Soundscape(long seed, boolean audible, Path folder, Consumer<String> log, SoundFilm film) {
        this.film = film;
        this.seed = seed;
        this.folder = folder;
        this.log = log;
        library = new Library(folder == null ? null : folder.resolve("sounds"), log);
        out = audible ? SpeakerOut.open(library) : null;
        ambience = out == null ? null : new Ambience(Waterfalls.forSeed(seed));
        if (out != null) {
            readSettings();
            library.load();
            if (film != null) {
                ((SpeakerOut) out).film = film;
                ((SpeakerOut) out).loads();
            }
            log.accept("Sound: " + Sound.values().length + " sounds" + (((SpeakerOut) out).effects() ? "" : ", no echoes on this device"));
        } else if (audible) {
            log.accept("No sound: there is no device to play it on.");
        }
    }

    /** Each tick, after the bodies have moved. */
    public void tick(World world, Player p, Air air, float dt) {
        now = air.age();
        player.tick(world, p, dt);
        if (out != null) {
            enclosure.tick(world, earX, earY, earZ);
            waters.tick(world, earX, earY, earZ);
        }
    }

    /** Before {@link Life#frame} this frame: where the ears are, which are the camera's. */
    public void listen(Life life, double x, double y, double z) {
        if (out == null) {
            return;
        }
        if (Math.abs(x - earX) + Math.abs(y - earY) + Math.abs(z - earZ) > 200) {
            enclosure.moved();
        }
        earX = x;
        earY = y;
        earZ = z;
        life.din.setEar(town);
        town.begin(x, y, z);
        if (!mapped && life.ready()) {
            mapped = true;
            town.setMap(TownMap.of(seed)); // worked out by then
        }
    }

    /**
     * After it: works out what is heard and plays it.
     *
     * @param fx where the camera looks, and which way is up for it
     */
    public void frame(Air air, float fx, float fy, float fz, float ux, float uy, float uz, boolean underWater, float dt) {
        if (out == null) {
            return;
        }
        town.end();
        float closed = enclosure.closed();
        ambience.frame(mixer, noises, air, waters, earX, earY, earZ, closed, underWater);
        float rush = player.rush();
        mixer.hold(Sound.FALLING, rush, 0.75f + 0.55f * rush);
        if (asked != null) {
            mixer.hold(asked, -2, earX + fx * 2, earY + fy * 2, earZ + fz * 2, 1, 1);
            askedFor -= dt;
            asked = askedFor > 0 ? asked : null;
        }
        mixer.volume = muted || away ? 0 : volume;
        mixer.dull = 1 - (1 - (underWater ? 0.9f : 0.35f * closed)) * (1 - deaf);
        mixer.echo = underWater ? 0 : closed;
        out.face(fx, fy, fz, ux, uy, uz);
        mixer.frame(dt, earX, earY, earZ, out);
        if (film != null) {
            film.plays(mixer.playing());
            film.frame(dt);
        }
    }

    /** Plays everything as ever, but so that nothing comes out: to measure what it costs. */
    public void silence() {
        if (out != null) {
            out.silence();
        }
    }

    /** How near something is that hunts, 0 to 1: the birds stop for it. */
    public void hush(float dread) {
        if (ambience != null) {
            ambience.dread += (dread - ambience.dread) * 0.02f;
        }
    }

    /** Something was heard to happen somewhere: it is played, and remembered. */
    private void noise(Sound s, double x, double y, double z, float loud, float pitch) {
        noises.add(s, x, y, z, loud, now);
        if (out != null && !hushed(x, y, z)) {
            mixer.once(s, x, y, z, loud, pitch);
        }
    }

    /** The same, and whatever lives near by is frightened by it. */
    private void told(Sound s, double x, double y, double z, float loud, float pitch) {
        noise(s, x, y, z, loud, pitch);
        if (!hushed(x, y, z)) {
            startles.heard(x, y, z, s.far * Math.min(1, loud));
        }
    }

    private boolean hushed(double x, double y, double z) {
        return still && Math.abs(x - stillX) + Math.abs(y - stillY) + Math.abs(z - stillZ) < STILL;
    }

    /** Somebody has the quiet out of its jar there, or hasn't: every frame. */
    public void still(boolean on, double x, double y, double z) {
        still = on;
        stillX = x;
        stillY = y;
        stillZ = z;
    }

    /** What powers and powder do to the world, for whoever they tell. */
    public Crash crash() {
        return crash;
    }

    /** Rubble in the air: every frame, before {@link #frame}. */
    public void passes(Debris debris) {
        if (out != null) {
            CrashSounds.passes(mixer, debris, earX, earY, earZ);
        }
    }

    /** Something a player does is heard. */
    public void heard(Sound s, double x, double y, double z, float loud, float pitch) {
        noise(s, x, y, z, loud, pitch);
    }

    private float deaf;

    /** How dull everything is to whoever listens, 0 to 1, besides what the place does: their head is hurt. */
    public void deafen(float much) {
        deaf = much;
    }

    /** A block was dug out. */
    public void dug(int block, int x, int y, int z) {
        block(block, x, y, z, 1, 0);
    }

    /** One was put there. */
    public void placed(int block, int x, int y, int z) {
        block(block, x, y, z, 1, 1);
    }

    /** One was struck, and held. */
    public void struck(int block, int x, int y, int z) {
        if (block > 0) {
            noise(Sound.STRIKE, x + 0.5, y + 0.5, z + 0.5, 0.8f, 1);
            block(block, x, y, z, 0.4f, 0);
        }
    }

    private void block(int id, int x, int y, int z, float loud, int how) {
        Ground g = id <= 0 ? null : id == VoxelType.FINE.ordinal() ? Ground.WOOD : Ground.of(VoxelType.byId(id));
        if (g != null) {
            told(how == 0 ? g.dig : g.place, x + 0.5, y + 0.5, z + 0.5, loud, 0.95f + 0.1f * (float) Math.random());
        }
    }

    public void tell(Startles to) {
        startles = to;
    }

    /** The player did something that is heard, where they are or somewhere. */
    public void made(Sound s, double x, double y, double z) {
        told(s, x, y, z, 1, 0.95f + 0.1f * (float) Math.random());
    }

    /** Something of theirs burns there, or goes on: every frame, before {@link #frame}. */
    public void burns(Sound s, int which, double x, double y, double z) {
        if (out != null && !hushed(x, y, z)) {
            mixer.hold(s, which, x, y, z, 1, 1);
        }
    }

    /** What was heard lately. */
    public Noises noises() {
        return noises;
    }

    // ------------------------------------------------------------------ for the console

    public boolean audible() {
        return out != null;
    }

    /** Plays one by itself, right before the ears: once, or for {@code seconds} if it goes on. */
    public void play(Sound s, float seconds) {
        if (s.loops) {
            asked = s;
            askedFor = seconds;
        } else if (out != null) {
            mixer.once(s, earX, earY - 0.5, earZ, 1, 1);
        }
    }

    /** Whether one goes on until it is stopped. */
    public static boolean goesOn(Sound s) {
        return s.loops;
    }

    public void stop() {
        asked = null;
    }

    /** What plays now, the loudest first. */
    public List<String> playing() {
        return mixer.playing();
    }

    /** Whether there is nothing of it to be heard until somebody records it. */
    public boolean silent(Sound s) {
        return s.recipe == null && from(s) == null;
    }

    /** The file one comes from, or null for its placeholder. */
    public String from(Sound s) {
        return library.from(s);
    }

    /** Looks for files again. */
    public void reload() {
        if (out != null) {
            library.load();
        }
    }

    public float volume() {
        return volume;
    }

    public void setVolume(float v) {
        volume = Math.clamp(v, 0, 1);
        writeSettings();
    }

    public boolean muted() {
        return muted;
    }

    public void setMuted(boolean on) {
        muted = on;
        writeSettings();
    }

    /** The window is away, or back. Nothing calls {@link #frame} meanwhile, so it is done at once. */
    public void hush(boolean on) {
        away = on;
        if (on && out != null) {
            mixer.clear(out);
        }
    }

    private void readSettings() {
        if (folder == null || !Files.isRegularFile(folder.resolve(SETTINGS))) {
            return;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(folder.resolve(SETTINGS))) {
            p.load(in);
            volume = Math.clamp(Float.parseFloat(p.getProperty("volume", "0.8")), 0, 1);
            muted = Boolean.parseBoolean(p.getProperty("muted", "false"));
        } catch (IOException | NumberFormatException e) {
            log.accept("The volume can't be read: " + e.getMessage());
        }
    }

    private void writeSettings() {
        if (folder == null) {
            return;
        }
        Properties p = new Properties();
        p.setProperty("volume", String.valueOf(volume));
        p.setProperty("muted", String.valueOf(muted));
        try {
            Files.createDirectories(folder);
            try (OutputStream to = Files.newOutputStream(folder.resolve(SETTINGS))) {
                p.store(to, "How loud the game is: /sound volume and /sound mute");
            }
        } catch (IOException e) {
            log.accept("The volume can't be kept: " + e.getMessage());
        }
    }

    public void dispose() {
        if (out != null) {
            mixer.clear(out);
            out.dispose();
        }
        if (film != null) {
            film.close();
        }
    }
}
