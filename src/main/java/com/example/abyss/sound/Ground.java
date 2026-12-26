package com.example.abyss.sound;

import com.example.abyss.world.voxel.VoxelType;

/** What a block sounds like under a foot or a pick, and which sounds those are. */
enum Ground {

    STONE(Sound.STEP_STONE, Sound.DIG_STONE, Sound.PLACE_STONE),
    RUBBLE(Sound.STEP_RUBBLE, Sound.DIG_RUBBLE, Sound.PLACE_RUBBLE),
    EARTH(Sound.STEP_EARTH, Sound.DIG_EARTH, Sound.PLACE_EARTH),
    SAND(Sound.STEP_SAND, Sound.DIG_SAND, Sound.PLACE_SAND),
    WOOD(Sound.STEP_WOOD, Sound.DIG_WOOD, Sound.PLACE_WOOD),
    LEAVES(Sound.STEP_LEAVES, Sound.DIG_LEAVES, Sound.PLACE_LEAVES),
    SOFT(Sound.STEP_SOFT, Sound.DIG_SOFT, Sound.PLACE_SOFT),
    GLASS(Sound.STEP_GLASS, Sound.DIG_GLASS, Sound.PLACE_GLASS),
    METAL(Sound.STEP_METAL, Sound.DIG_METAL, Sound.PLACE_METAL),
    WATER(Sound.STEP_WATER, Sound.SPLASH, Sound.SPLASH);

    final Sound step;
    final Sound dig;
    final Sound place;

    Ground(Sound step, Sound dig, Sound place) {
        this.step = step;
        this.dig = dig;
        this.place = place;
    }

    /** Null for what makes no sound: air, cloud. */
    static Ground of(VoxelType type) {
        return switch (type) {
            case AIR, CLOUD, FINE -> null;
            case WATER, SEA, FALLING_WATER, WATERFALL, BRINE, LAVA -> WATER;
            case STONE, SANDSTONE, OCHRE, WINDSTONE, BASALT, OBSIDIAN, SHALE, COBBLE, SLATE, TILE, MARBLE, PLASTER, CORE -> STONE;
            case RUBBLE, SHELL, CORAL -> RUBBLE;
            case DIRT, GRASS, CROP, MUD -> EARTH;
            case SAND, SALT -> SAND;
            case WOOD, BARK, DEADWOOD, PLANK, TIMBER, WICKER -> WOOD;
            case LEAVES, VINE, MOSS, THATCH -> LEAVES;
            case MUSHROOM, ROTWOOD, FUNGUS, STEM, CAP, SILK, CANVAS, CLOTH, LASHING, FLESH, BRUISE -> SOFT;
            case CRYSTAL, GLASS, LAMP -> GLASS;
            case GOLD, IRON -> METAL;
        };
    }
}
