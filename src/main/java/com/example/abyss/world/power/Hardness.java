package com.example.abyss.world.power;

import com.example.abyss.world.voxel.VoxelType;

/** How hard a block is to break, plain stone being 1. The deep layers' rock is the hardest. */
final class Hardness {

    private Hardness() {
    }

    static float of(int block) {
        return switch (VoxelType.byId(block)) {
            case OBSIDIAN -> 3f;
            case BASALT -> 2f;
            case WINDSTONE -> 1.7f;
            case CRYSTAL -> 1.3f;
            case STONE, SHALE -> 1f;
            case SANDSTONE, OCHRE, SALT, CORAL, SHELL -> 0.8f;
            case WOOD, BARK, DEADWOOD -> 0.7f;
            default -> 0.4f;
        };
    }
}
