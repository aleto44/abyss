package com.example.abyss.settings;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * How somebody likes the game: how loud it is, how it looks and which key does what. Set in the settings book on the shelf, a few also in a world (F11,
 * {@code /sound volume}); kept in {@code settings.properties} in the game's folder. Main thread only.
 */
public final class Settings {

    private static final String FILE = "settings.properties";

    /** What there is more or less of. */
    public enum Level {
        /** All that is heard; of that, what goes on by itself, as wind and water do; and what happens, as steps and blows do. */
        VOLUME(0, 1, 0.8f, 100), LASTING(0, 1, 1, 100), SUDDEN(0, 1, 1, 100),
        /** How many chunks out there are blocks; beyond is distant terrain. */
        FAR(4, 16, 10, 1),
        /** How much one sees at once, up and down, in degrees, through one's own eyes; from behind it changes by as much. */
        WIDE(55, 100, 75, 1),
        /** How far the view turns with the mouse: this many times as far as usual. */
        MOUSE(0.2f, 3, 1, 20),
        /** How big what is laid out and written on the screen is, and how big what people say; this many times as big as usual. */
        SIZE(0.6f, 1.5f, 1, 20), TALK(0.6f, 2, 1, 20);

        public final float least;
        public final float most;
        public final float usual;
        /** How many steps there are to one. */
        private final float steps;

        Level(float least, float most, float usual, float steps) {
            this.least = least;
            this.most = most;
            this.usual = usual;
            this.steps = steps;
        }

        float near(float v) {
            return Float.isFinite(v) ? Math.clamp(Math.round(v * steps) / steps, least, most) : usual;
        }
    }

    /** What there is or isn't. */
    public enum Switch {
        MUTED(false), FILLS(false), WAITS(true), SMOOTH(true), SHADOWS(true), GLOW(true), PLANTS(true);

        public final boolean usual;

        Switch(boolean usual) {
            this.usual = usual;
        }
    }

    private final float[] levels = new float[Level.values().length];
    private final boolean[] switches = new boolean[Switch.values().length];
    public final Keys keys = new Keys();
    /** Null to keep nothing. */
    private final Path folder;

    /** The usual ones, which nothing keeps: for pictures, films and timings. */
    public Settings() {
        this(null);
    }

    /** Those that are kept in the game's folder. */
    public Settings(Path folder) {
        this.folder = folder;
        for (Level l : Level.values()) {
            levels[l.ordinal()] = l.usual;
        }
        for (Switch s : Switch.values()) {
            switches[s.ordinal()] = s.usual;
        }
        read();
    }

    public float get(Level l) {
        return levels[l.ordinal()];
    }

    /** Isn't kept until {@link #keep} is called: it may go through many on the way to one. */
    public void set(Level l, float v) {
        levels[l.ordinal()] = l.near(v);
    }

    public boolean on(Switch s) {
        return switches[s.ordinal()];
    }

    public void set(Switch s, boolean on) {
        switches[s.ordinal()] = on;
        keep();
    }

    public List<Float> levels() {
        List<Float> out = new ArrayList<>();
        for (float l : levels) {
            out.add(l);
        }
        return out;
    }

    public List<Boolean> switches() {
        List<Boolean> out = new ArrayList<>();
        for (boolean s : switches) {
            out.add(s);
        }
        return out;
    }

    private void read() {
        if (folder == null || !Files.isRegularFile(folder.resolve(FILE))) {
            return;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(folder.resolve(FILE))) {
            p.load(in);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("[Abyss] The settings can't be read, so they are the usual ones: " + e.getMessage());
            return;
        }
        for (Level l : Level.values()) {
            String v = p.getProperty(name(l));
            try {
                levels[l.ordinal()] = v == null ? l.usual : l.near(Float.parseFloat(v.strip()));
            } catch (NumberFormatException e) {
                System.err.println("[Abyss] In the settings " + name(l) + " is no number: " + v);
            }
        }
        for (Switch s : Switch.values()) {
            String v = p.getProperty(name(s));
            switches[s.ordinal()] = v == null ? s.usual : Boolean.parseBoolean(v.strip());
        }
        Map<Keys.Action, Integer> kept = new EnumMap<>(Keys.Action.class);
        for (Keys.Action a : Keys.Action.values()) {
            String v = p.getProperty("key." + name(a));
            if (v != null) {
                try {
                    kept.put(a, Integer.parseInt(v.strip()));
                } catch (NumberFormatException e) {
                    System.err.println("[Abyss] In the settings the key for " + name(a) + " is no number: " + v);
                }
            }
        }
        if (!keys.take(kept)) {
            System.err.println("[Abyss] In the settings two things have the same key, so all keys are the usual ones");
        }
    }

    /** Writes them down. */
    public void keep() {
        if (folder == null) {
            return;
        }
        Properties p = new Properties();
        Arrays.stream(Level.values()).forEach(l -> p.setProperty(name(l), String.valueOf(get(l))));
        Arrays.stream(Switch.values()).forEach(s -> p.setProperty(name(s), String.valueOf(on(s))));
        keys.changed().forEach((a, c) -> p.setProperty("key." + name(a), String.valueOf(c)));
        try {
            Files.createDirectories(folder);
            try (OutputStream to = Files.newOutputStream(folder.resolve(FILE))) {
                p.store(to, "What is set in the settings book");
            }
        } catch (IOException e) {
            System.err.println("[Abyss] The settings can't be kept: " + e.getMessage());
        }
    }

    private static String name(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT);
    }
}
