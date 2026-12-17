package com.example.abyss.world.voxel;

import com.badlogic.gdx.graphics.Color;

/**
 * Block materials. A block is stored as one byte: its ordinal, so the order of the
 * constants is part of the storage format. Append new materials at the end.
 */
public enum VoxelType {

    AIR      (false, true,  new Color(0, 0, 0, 0)),
    WATER    (false, true,  new Color(0.15f, 0.35f, 0.85f, 0.6f)),
    STONE    (true,  false, new Color(0.5f, 0.5f, 0.5f, 1f)),
    DIRT     (true,  false, new Color(0.46f, 0.33f, 0.21f, 1f)),
    GRASS    (true,  false, new Color(0.37f, 0.54f, 0.21f, 1f)),
    WOOD     (true,  false, new Color(0.55f, 0.35f, 0.15f, 1f)),
    VINE     (true,  true,  new Color(0.1f, 0.55f, 0.15f, 0.85f)),
    MUSHROOM (true,  false, new Color(0.7f, 0.2f, 0.55f, 1f)),
    CORAL    (true,  false, new Color(0.9f, 0.45f, 0.3f, 1f)),
    CRYSTAL  (true,  true,  new Color(0.6f, 0.85f, 0.95f, 0.9f)),
    OBSIDIAN (true,  false, new Color(0.1f, 0.05f, 0.15f, 1f)),
    SAND     (true,  false, new Color(0.87f, 0.79f, 0.60f, 1f)),
    SANDSTONE(true,  false, new Color(0.74f, 0.58f, 0.40f, 1f)),
    OCHRE    (true,  false, new Color(0.63f, 0.40f, 0.25f, 1f)),
    LEAVES   (true,  false, new Color(0.21f, 0.40f, 0.14f, 1f)),
    /**
     * Open sea at the surface. Has no faces of its own: the renderer draws the sea's surface
     * as one animated plane at sea level ({@code OceanRenderer}).
     */
    SEA      (false, true,  new Color(0.05f, 0.30f, 0.40f, 0.85f)),
    /**
     * Water falling through the air: waterfall sheets. See-through like {@link #WATER}, and drawn
     * with streaks running down it.
     */
    FALLING_WATER(false, true, new Color(0.62f, 0.78f, 0.88f, 0.72f));

    private static final VoxelType[] BY_ID = values();
    private static final boolean[] OPAQUE = new boolean[256];
    private static final boolean[] SOLID = new boolean[256];
    private static final boolean[] VISIBLE = new boolean[256];
    private static final boolean[] WATERS = new boolean[256];

    static {
        for (VoxelType type : BY_ID) {
            OPAQUE[type.ordinal()] = type.solid && !type.transparent;
            SOLID[type.ordinal()] = type.solid;
            VISIBLE[type.ordinal()] = type != AIR && type != SEA;
            WATERS[type.ordinal()] = type == WATER || type == SEA || type == FALLING_WATER;
        }
    }

    private final boolean solid;
    private final boolean transparent;
    private final Color baseColor;

    VoxelType(boolean solid, boolean transparent, Color baseColor) {
        this.solid = solid;
        this.transparent = transparent;
        this.baseColor = baseColor;
    }

    public boolean isSolid() {
        return solid;
    }

    public Color getBaseColor() {
        return baseColor;
    }

    /** Storage id of this material. */
    public byte id() {
        return (byte) ordinal();
    }

    public static VoxelType byId(int id) {
        return BY_ID[id & 0xFF];
    }

    public static int count() {
        return BY_ID.length;
    }

    /** Hides whatever is behind it: solid and not see-through. */
    public static boolean isOpaque(int id) {
        return OPAQUE[id & 0xFF];
    }

    /** Blocks movement. */
    public static boolean isSolid(int id) {
        return SOLID[id & 0xFF];
    }

    /** Any kind of water: no faces are drawn between two of them. */
    public static boolean isWater(int id) {
        return WATERS[id & 0xFF];
    }

    /** Has any geometry at all. */
    public static boolean isVisible(int id) {
        return VISIBLE[id & 0xFF];
    }
}
