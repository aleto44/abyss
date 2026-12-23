package com.example.abyss.item;

import com.example.abyss.world.voxel.VoxelType;

/** What bases are built of: raw, by weight of nothing, in the {@link Pouch}. */
public enum Stuff {
    WOOD("wood", 160), STONE("stone", 160), FIBRE("fibre", 80), METAL("metal", 30);

    public final String label;
    /** How much of it the pouch holds. */
    public final int most;

    Stuff(String label, int most) {
        this.label = label;
        this.most = most;
    }

    /** What taking a block apart gives, or null for nothing one can build with. */
    public static Stuff of(VoxelType t) {
        return switch (t) {
            case WOOD, BARK, DEADWOOD, ROTWOOD, PLANK, TIMBER, STEM -> WOOD;
            case STONE, SANDSTONE, OCHRE, WINDSTONE, BASALT, OBSIDIAN, SHALE, RUBBLE, COBBLE, SLATE, MARBLE, SALT, SHELL, TILE, CORAL -> STONE;
            case VINE, LEAVES, SILK, THATCH, CANVAS, CLOTH, CROP, WICKER, LASHING, FUNGUS -> FIBRE;
            case IRON, GOLD -> METAL;
            default -> null;
        };
    }

    /** What is in a thing that is carried, if it can be put into the pouch: which stuff; {@link #in} says how much. Null if it can't. */
    public static Stuff of(Kind k) {
        return switch (k) {
            case BOARDS, LOG -> WOOD;
            case STONE -> STONE;
            case SHEAF, CLOTH, COIL -> FIBRE;
            case BARS -> METAL;
            default -> null;
        };
    }

    public static int in(Kind k) {
        return switch (k) {
            case BOARDS, LOG, STONE -> 40;
            case SHEAF -> 20;
            case CLOTH -> 60;
            case COIL -> 30;
            case BARS -> 12;
            default -> 0;
        };
    }
}
