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
    DIRT     (true,  false, new Color(0.45f, 0.3f, 0.15f, 1f)),
    GRASS    (true,  false, new Color(0.2f, 0.7f, 0.25f, 1f)),
    WOOD     (true,  false, new Color(0.55f, 0.35f, 0.15f, 1f)),
    VINE     (true,  true,  new Color(0.1f, 0.55f, 0.15f, 0.85f)),
    MUSHROOM (true,  false, new Color(0.7f, 0.2f, 0.55f, 1f)),
    CORAL    (true,  false, new Color(0.9f, 0.45f, 0.3f, 1f)),
    CRYSTAL  (true,  true,  new Color(0.6f, 0.85f, 0.95f, 0.9f)),
    OBSIDIAN (true,  false, new Color(0.1f, 0.05f, 0.15f, 1f));

    private static final VoxelType[] BY_ID = values();
    private static final boolean[] OPAQUE = new boolean[256];
    private static final boolean[] SOLID = new boolean[256];
    private static final boolean[] VISIBLE = new boolean[256];

    static {
        for (VoxelType type : BY_ID) {
            OPAQUE[type.ordinal()] = type.solid && !type.transparent;
            SOLID[type.ordinal()] = type.solid;
            VISIBLE[type.ordinal()] = type != AIR;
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

    public boolean isTransparent() {
        return transparent;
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

    /** Has any geometry at all. */
    public static boolean isVisible(int id) {
        return VISIBLE[id & 0xFF];
    }
}
