package com.example.abyss.core;

import com.example.abyss.item.Party;
import com.example.abyss.world.edit.SaveFile;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * The worlds there are to play. Each is a save ({@link SaveFile}) in one folder, with a few lines of text beside it that say what it is called and what
 * can be told of it without opening it: {@code NAME.abyss} and {@code NAME.about}. A save that has no such lines yet, from before there was
 * more than one world, is listed all the same, before all others; it is copied to {@value #KEPT} first, and never moved.
 */
public final class Worlds {

    /** Where a save from before there were several worlds is copied to, untouched. */
    static final String KEPT = "as-they-were";
    private static final String SAVE = ".abyss";
    private static final String ABOUT = ".about";
    /** Seeds left to chance are at most so many digits long, to be read out to somebody. */
    private static final int MOST = 1_000_000_000;

    /** One of them. What it says of its state is as of when it was last left. */
    public static final class World {
        final String id;
        String name;
        /** Which abyss it is: the same number makes the same one again. */
        long seed;
        /** Whether whoever dies there is gone for good. */
        boolean hard;
        /** How many people it was made for. */
        Party party = Party.ALONE;
        /** When it was made, in milliseconds; 0 for one from before that was written down. */
        long made;
        /** Its age, in seconds of play. */
        double age;
        /** Who is down there now, if anybody has been; and how many before them are dead. */
        String delver = "";
        int dead;
        /** Whether somebody sits in the delvers' house there and has yet to get their helmet, or soon will: the town's people have to be there for it. */
        boolean sits;

        World(String id) {
            this.id = id;
        }

        public String name() {
            return name;
        }

        public long seed() {
            return seed;
        }

        public boolean hard() {
            return hard;
        }

        public double days() {
            return age / WorldSaver.DAY;
        }

        public String delver() {
            return delver;
        }

        public int dead() {
            return dead;
        }
    }

    private final Path folder;
    private final List<World> all = new ArrayList<>();

    /** Reads what there is. */
    public Worlds(Path folder) {
        this.folder = folder;
        if (!Files.isDirectory(folder)) {
            return;
        }
        List<Path> files;
        try (var in = Files.list(folder)) {
            files = in.sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Can't read the worlds in " + folder, e);
        }
        for (Path f : files) {
            String file = f.getFileName().toString();
            if (file.endsWith(ABOUT)) {
                add(f, file.substring(0, file.length() - ABOUT.length()));
            }
        }
        for (Path f : files) {
            String file = f.getFileName().toString();
            String id = file.endsWith(SAVE) ? file.substring(0, file.length() - SAVE.length()) : "";
            if (!id.isEmpty() && all.stream().noneMatch(w -> w.id.equals(id))) {
                adopt(f, id);
            }
        }
        all.sort(Comparator.comparingLong((World w) -> w.made).thenComparing(w -> !w.id.equals("world")).thenComparing(w -> w.id));
    }

    public List<World> all() {
        return List.copyOf(all);
    }

    private void add(Path about, String id) {
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(about, StandardCharsets.UTF_8)) {
            p.load(in);
            World w = new World(id);
            w.name = p.getProperty("name", titled(id));
            w.seed = Long.parseLong(p.getProperty("seed", String.valueOf(AbyssGame.SEED)));
            w.hard = Boolean.parseBoolean(p.getProperty("hard"));
            w.party = Party.named(p.getProperty("party"));
            w.made = Long.parseLong(p.getProperty("made", "0"));
            w.age = Double.parseDouble(p.getProperty("age", "0"));
            w.delver = p.getProperty("delver", "");
            w.dead = Integer.parseInt(p.getProperty("dead", "0"));
            w.sits = Boolean.parseBoolean(p.getProperty("sits"));
            all.add(w);
        } catch (IOException | IllegalArgumentException e) {
            // Its lines can't be read, but the save beside them may be fine: it is taken in as if it had none.
            System.err.println("Can't read " + about + ": " + e);
        }
    }

    /** Takes in a save that nothing is written about: one from before there were several, or put there by hand. */
    private void adopt(Path save, String id) {
        World w = new World(id);
        w.name = titled(id);
        try {
            SaveFile.Loaded read = SaveFile.read(save);
            SaveFile.State s = read.state();
            w.party = Party.of(read.sections().get("party"));
            w.seed = s.seed();
            w.age = s.age();
        } catch (IOException | RuntimeException e) {
            System.err.println("Can't read the saved world " + save + ": " + e);
            return; // it stays where it is
        }
        try {
            Path kept = folder.resolve(KEPT).resolve(save.getFileName());
            if (!Files.exists(kept)) {
                Files.createDirectories(kept.getParent());
                Files.copy(save, kept, StandardCopyOption.COPY_ATTRIBUTES);
                if (Files.mismatch(save, kept) != -1) {
                    throw new IOException("The copy differs");
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Can't copy " + save + " before it is played on", e);
        }
        all.add(w);
        write(w);
    }

    private static String titled(String id) {
        if (id.equals("world")) {
            return "The first way down";
        }
        String s = id.replaceAll("[-_]+", " ").strip();
        return s.isEmpty() ? "Another way down" : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    /** The file it is saved in. */
    public Path save(World w) {
        return folder.resolve(w.id + SAVE);
    }

    /**
     * Makes a world.
     *
     * @param name what it is called; empty for a name out of its seed
     * @param seed what was written for a seed: a number, any word, or nothing for one left to chance
     * @param party how many it is made for, which is never changed
     */
    public World make(String name, String seed, boolean hard, Party party) {
        World w = new World(free());
        w.seed = seed.isBlank() ? chance() : seed(seed.strip());
        w.name = name.isBlank() ? "Abyss " + w.seed : name.strip();
        w.hard = hard;
        w.party = party;
        w.sits = true;
        w.made = Math.max(System.currentTimeMillis(), all.stream().mapToLong(o -> o.made + 1).max().orElse(0));
        all.add(w);
        write(w);
        return w;
    }

    /** A seed nobody has chosen. */
    static long chance() {
        return 1 + new SecureRandom().nextInt(MOST - 1);
    }

    /** The seed that something written stands for. */
    static long seed(String written) {
        try {
            return Long.parseLong(written);
        } catch (NumberFormatException e) {
            long h = 0;
            for (char c : written.toLowerCase(Locale.ROOT).toCharArray()) {
                h = h * 31 + c;
            }
            h = (h ^ h >>> 32) * 0x9E3779B97F4A7C15L;
            return 1 + Math.floorMod(h ^ h >>> 29, MOST - 1);
        }
    }

    /** The one whose save is called that; made if there is none, with the seed all worlds had before they had their own. */
    World named(String id, Party party) {
        return all.stream().filter(w -> w.id.equals(id)).findFirst().orElseGet(() -> {
            World w = new World(id);
            w.name = titled(id);
            w.seed = AbyssGame.SEED;
            w.party = party;
            w.made = System.currentTimeMillis();
            all.add(w);
            write(w);
            return w;
        });
    }

    private String free() {
        for (int i = all.size() + 1; ; i++) {
            String id = "world-" + i;
            if (all.stream().noneMatch(w -> w.id.equals(id)) && !Files.exists(folder.resolve(id + SAVE))) {
                return id;
            }
        }
    }

    public void rename(World w, String name) {
        if (!name.isBlank() && !name.strip().equals(w.name)) {
            w.name = name.strip();
            write(w);
        }
    }

    /** Writes down how it was left. */
    void left(World w, double age, String delver, int dead, boolean sits) {
        w.age = age;
        w.delver = delver;
        w.dead = dead;
        w.sits = sits;
        write(w);
    }

    /** Throws one away for good, with all that was saved of it. */
    public void delete(World w) {
        try {
            Files.deleteIfExists(save(w));
            Files.deleteIfExists(WorldSaver.beforeCrash(save(w)));
            Files.deleteIfExists(folder.resolve(w.id + ABOUT));
        } catch (IOException e) {
            throw new UncheckedIOException("Can't delete " + save(w), e);
        }
        all.remove(w);
    }

    private void write(World w) {
        Properties p = new Properties();
        p.setProperty("name", w.name);
        p.setProperty("seed", String.valueOf(w.seed));
        p.setProperty("hard", String.valueOf(w.hard));
        p.setProperty("party", w.party.name());
        p.setProperty("made", String.valueOf(w.made));
        p.setProperty("age", String.valueOf(w.age));
        p.setProperty("delver", w.delver);
        p.setProperty("dead", String.valueOf(w.dead));
        p.setProperty("sits", String.valueOf(w.sits));
        Path to = folder.resolve(w.id + ABOUT);
        Path next = folder.resolve(w.id + ABOUT + ".new");
        try {
            Files.createDirectories(folder);
            try (Writer out = Files.newBufferedWriter(next, StandardCharsets.UTF_8)) {
                p.store(out, "A world of the abyss; the save is beside this");
            }
            Files.move(next, to, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Can't write " + to, e);
        }
    }
}
