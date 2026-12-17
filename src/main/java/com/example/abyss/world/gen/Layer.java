package com.example.abyss.world.gen;

import com.example.abyss.world.voxel.VoxelType;

/**
 * The distinct layers of the Abyss, ordered from the surface down to the deepest reaches.
 * <p>
 * Depth uses the Y axis: the overworld surface sits above y = 0, and abyss depth increases
 * negatively.  Each layer owns a fixed depth range plus a {@link LayerGenConfig} that drives
 * procedural generation. Haze and light per layer live in {@code render/Atmosphere}.
 * </p>
 */
public enum Layer {

    SURFACE(512, 0,
            new LayerGenConfig(
                    0.12f,   // threshold – lower than before so the bottom of SURFACE blends toward Edge openness
                    0.0045f, // broad, sweeping mountain shapes around the abyss
                    0.90f,   // amplitude – reduced to narrow the gap with THE_EDGE for smoother blending
                    600f,    // very wide opening at the surface
                    new VoxelType[]{VoxelType.STONE, VoxelType.DIRT, VoxelType.GRASS}
            )),

    THE_EDGE(0, -800,
            new LayerGenConfig(
                    0.05f,   // baseDensityThreshold – denser solid baseline for thick terrain
                    0.020f,  // noiseFrequency – higher frequency for chunkier, more varied formations
                    0.85f,   // noiseAmplitude – more dramatic variation creates thick protruding chunks
                    1880f,    // shaftDiameter – unused: the island owns The Edge
                    new VoxelType[]{VoxelType.GRASS, VoxelType.DIRT, VoxelType.STONE}
            )),

    FOREST_DEPTHS(-800, -1500,
            new LayerGenConfig(
                    0.28f,   // raised threshold – dense solid terrain with cave corridors
                    0.009f,  // lower frequency – wide cave-friendly formations
                    0.7f,
                    700f,    // the island owns Forest Depths; this only shapes the transition below, matching the pit's funnel (IslandShape.FUNNEL_RADIUS)
                    new VoxelType[]{VoxelType.WOOD, VoxelType.VINE, VoxelType.DIRT, VoxelType.STONE}
            )),

    HANGING_GARDENS(-1500, -2500,
            new LayerGenConfig(
                    0.20f,   // moderate threshold – floating shelves with traversable gaps
                    0.010f,  // lower frequency – large platform-scale formations
                    0.75f,   // amplitude – dramatic but not fully disconnected
                    700f,    // wide shaft through floating islands, carrying on from the pit's funnel
                    new VoxelType[]{VoxelType.STONE, VoxelType.VINE, VoxelType.GRASS}
            )),

    SKY_WALLS(-2500, -3500,
            new LayerGenConfig(
                    0.45f,   // very high threshold – vast emptiness
                    0.008f,  // low frequency – giant wall features
                    0.5f,
                    400f,    // very wide shaft in the open air
                    new VoxelType[]{VoxelType.STONE, VoxelType.OBSIDIAN}
            )),

    MYCELIUM(-3500, -4500,
            new LayerGenConfig(
                    0.08f,   // fairly dense – packed fungal growth
                    0.025f,  // high frequency – fine organic detail
                    0.65f,
                    120f,    // narrow shaft – claustrophobic
                    new VoxelType[]{VoxelType.MUSHROOM, VoxelType.DIRT, VoxelType.STONE}
            )),

    OCEANIA(-4500, -5500,
            new LayerGenConfig(
                    0.25f,   // moderate – sparse islands in water
                    0.010f,  // low frequency – large ocean features
                    0.4f,
                    350f,    // wide shaft through the ocean
                    new VoxelType[]{VoxelType.CORAL, VoxelType.STONE, VoxelType.DIRT}
            )),

    DEEP_EXTREMES(-5500, -7000,
            new LayerGenConfig(
                    0.32f,   // raised threshold – solid dangerous terrain with cave corridors
                    0.008f,  // lower frequency – large chaotic passages
                    0.85f,   // high amplitude – chaotic terrain
                    150f,    // narrow, dangerous shaft
                    new VoxelType[]{VoxelType.OBSIDIAN, VoxelType.CRYSTAL, VoxelType.STONE}
            ));

    /** Inclusive upper bound (closer to the surface, higher / less negative). */
    private final int yStart;
    /** Inclusive lower bound (deeper, more negative). */
    private final int yEnd;
    private final LayerGenConfig genConfig;

    /** Width of the transition blend zone in voxels (centred on each boundary). */
    public static final int TRANSITION_SIZE = 192;

    Layer(int yStart, int yEnd, LayerGenConfig genConfig) {
        this.yStart    = yStart;
        this.yEnd      = yEnd;
        this.genConfig = genConfig;
    }

    public int getYStart() {
        return yStart;
    }

    public int getYEnd() {
        return yEnd;
    }

    /** Generation parameters for this layer (density thresholds, noise, shaft size, etc.). */
    public LayerGenConfig getGenConfig() {
        return genConfig;
    }

    // ---- lookup helpers ----

    /**
     * Returns the primary layer for a given world Y-coordinate.
     * If {@code worldY} is above {@link #SURFACE} it returns {@link #SURFACE};
     * if below {@link #DEEP_EXTREMES} it returns {@link #DEEP_EXTREMES}.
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

    /**
     * If {@code worldY} falls within a transition zone, returns the two layers
     * and the blend factor.  Otherwise returns {@code null}.
     */
    public static TransitionInfo getTransition(int worldY) {
        Layer[] layers = values();
        for (int i = 0; i < layers.length - 1; i++) {
            int boundary = layers[i].yEnd; // == layers[i+1].yStart
            int halfZone = TRANSITION_SIZE / 2;
            int upper = boundary + halfZone;
            int lower = boundary - halfZone;
            if (worldY <= upper && worldY > lower) {
                float t = 1f - (float) (worldY - lower) / (float) (upper - lower); // 0 = shallow, 1 = deep
                return new TransitionInfo(layers[i], layers[i + 1], t);
            }
        }
        return null;
    }

    /**
     * Describes a position inside a transition zone between two layers.
     *
     * @param upper       the shallower layer
     * @param lower       the deeper layer
     * @param blendFactor 0.0 = fully upper, 1.0 = fully lower
     */
    public record TransitionInfo(Layer upper, Layer lower, float blendFactor) {

        /** Interpolated generation config at this blend position. */
        public LayerGenConfig blendedGenConfig() {
            return LayerGenConfig.lerp(upper.genConfig, lower.genConfig, blendFactor);
        }
    }
}