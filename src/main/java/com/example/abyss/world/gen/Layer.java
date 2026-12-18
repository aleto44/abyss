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
    CLOUD_FLOOR(-4000, -4800),
    THE_SPLINTERS(-4800, -5800),
    UPSIDE_DOWN_FOREST(-5800, -6600),
    OCEANIA(-6600, -7400),
    THE_DRAIN(-7400, -8400),
    THE_BOILER(-8400, -9400),
    THE_SOURCE(-9400, -10000);

    /** The bottom of the world: solid rock below. */
    public static final int BOTTOM = -10000;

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
        for (Layer l : values()) {
            if (worldY <= l.yStart && worldY > l.yEnd) {
                return l;
            }
        }
        if (worldY > values()[0].yStart) {
            return values()[0];
        }
        return values()[values().length - 1];
    }
}
