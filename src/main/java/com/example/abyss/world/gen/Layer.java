package com.example.abyss.world.gen;

/**
 * The layers of the Abyss, ordered from the surface down to the core.
 * <p>
 * Depth uses the Y axis: the island's surface sits above y = 0, and the abyss goes down to
 * y = {@value #BOTTOM}. Each layer owns a fixed depth range and has its own
 * {@link LayerGenerator} ({@link ProceduralGenerator#generatorFor}); why each looks the way it
 * does is in {@code docs/game/lore.md}. Haze and light per layer live in
 * {@code render/Atmosphere}.
 */
public enum Layer {

    SURFACE(512, 0),
    THE_EDGE(0, -800),
    FOREST_DEPTHS(-800, -1500),
    HANGING_GARDENS(-1500, -2500),
    THE_THROAT(-2500, -4000),
    CLOUD_FLOOR(-4000, -6600),
    THE_SPLINTERS(-6600, -7200),
    UPSIDE_DOWN_FOREST(-7200, -8100),
    OCEANIA(-8100, -10300),
    THE_DRAIN(-10300, -11300),
    THE_BOILER(-11300, -12300),
    THE_SOURCE(-12300, -12900);

    /** The bottom of the world: solid rock below. */
    public static final int BOTTOM = -12900;

    /** {@link #values} makes a new list each time it is asked. */
    private static final Layer[] ALL = values();

    /** Inclusive upper bound (closer to the surface, higher / less negative). */
    private final int yStart;
    /** Exclusive lower bound (deeper, more negative): the next layer's start. */
    private final int yEnd;

    Layer(int yStart, int yEnd) {
        this.yStart = yStart;
        this.yEnd = yEnd;
    }

    public int getYStart() {
        return yStart;
    }

    public int getYEnd() {
        return yEnd;
    }

    /**
     * The layer a world Y-coordinate is in. Above {@link #SURFACE} it returns
     * {@link #SURFACE}; below the bottom, {@link #THE_SOURCE}.
     */
    public static Layer forY(int worldY) {
        for (Layer l : ALL) {
            if (worldY <= l.yStart && worldY > l.yEnd) {
                return l;
            }
        }
        return worldY > ALL[0].yStart ? ALL[0] : ALL[ALL.length - 1];
    }

    /** The layer's name as a player would write it: "Hanging Gardens", "The Edge". */
    public String displayName() {
        StringBuilder out = new StringBuilder();
        for (String word : name().split("_")) {
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(word.charAt(0)).append(word.substring(1).toLowerCase(java.util.Locale.ROOT));
        }
        return out.toString();
    }

    /**
     * The layers a player's words could mean, ignoring case, spaces, underscores, dashes and a
     * leading "the": an exact name first ("the edge", "hanging_gardens"), else every layer whose
     * name starts with the words ("forest", "cloud"), else every one that contains them
     * ("gardens", "down"). Several layers back means the words were ambiguous; none,
     * that nothing matched. A number 1–12 is the layer's position from the top.
     */
    public static java.util.List<Layer> find(String words) {
        String want = squash(words);
        java.util.List<Layer> out = new java.util.ArrayList<>();
        if (want.isEmpty()) {
            return out;
        }
        if (want.chars().allMatch(Character::isDigit) && want.length() <= 2) {
            int index = Integer.parseInt(want) - 1;
            if (index >= 0 && index < values().length) {
                out.add(values()[index]);
            }
            return out;
        }
        for (Layer l : values()) {
            if (squash(l.name()).equals(want)) {
                return java.util.List.of(l);
            }
        }
        for (Layer l : values()) {
            if (squash(l.name()).startsWith(want)) {
                out.add(l);
            }
        }
        if (out.isEmpty()) {
            for (Layer l : values()) {
                if (squash(l.name()).contains(want)) {
                    out.add(l);
                }
            }
        }
        return out;
    }

    private static String squash(String words) {
        String s = words.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return s.startsWith("the") && s.length() > 3 ? s.substring(3) : s;
    }
}
