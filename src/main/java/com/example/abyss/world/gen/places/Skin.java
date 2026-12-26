package com.example.abyss.world.gen.places;

import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * What a house is made of where nobody carries boards and sailcloth down: the same furniture and walls, but of what grows and lies about in its layer. The deeper a lamp is kept, the less of it is from
 * above ({@code docs/game/keepers.md}).
 */
interface Skin {

    /** What to take for something, at a spot in fine cubes of the world. */
    VoxelType of(VoxelType type, int x, int y, int z);

    private static double patch(int which, int x, int y, int z, double wide) {
        return Dice.patch(7919L * which, x / wide / 4, y / wide / 4, z / wide / 4);
    }

    /** One strand over the other, a hand wide. */
    private static boolean over(int x, int y, int z) {
        return (Math.floorDiv(x + z, 2) + y & 1) == 0;
    }

    /** Half canvas still, and half vine woven to look like it. */
    static Skin vine() {
        return (t, x, y, z) -> switch (t) {
            case CANVAS, PLASTER -> patch(1, x, y, z, 2.6) < 0.5 ? t : over(x, y, z) ? WICKER : patch(2, x, y, z, 0.9) < 0.42 ? LEAVES : LASHING;
            case CLOTH -> over(x, y, z) ? LASHING : MOSS;
            case THATCH -> LASHING;
            default -> t;
        };
    }

    /** Old stone and limpets, and the net that the spinners leave. */
    static Skin wind() {
        return (t, x, y, z) -> switch (t) {
            case PLANK, DEADWOOD, ROTWOOD -> patch(3, x, y, z, 0.8) < 0.3 ? SHELL : WINDSTONE;
            case TIMBER, WOOD -> SHELL;
            case CANVAS, CLOTH, THATCH, BARK -> SILK;
            default -> t;
        };
    }

    /** Slate, the wood of roots, and moss where there was cloth. */
    static Skin rain() {
        return (t, x, y, z) -> switch (t) {
            case PLANK -> patch(4, x, y, z, 1.8) > 0.66 ? MOSS : ROTWOOD;
            case TIMBER -> BARK;
            case STONE, COBBLE, RUBBLE -> SLATE;
            case CANVAS, CLOTH -> patch(5, x, y, z, 0.5) < 0.3 ? LEAVES : MOSS;
            default -> t;
        };
    }

    /** The skin of the shelves, scraped and dried; the boards are from above, and nobody says from where. */
    static Skin fungus() {
        return (t, x, y, z) -> switch (t) {
            case CANVAS -> patch(6, x, y, z, 1.1) < 0.36 ? STEM : patch(7, x, y, z, 1.7) < 0.4 ? OCHRE : FUNGUS;
            case CLOTH -> CAP;
            case THATCH -> LASHING;
            default -> t;
        };
    }

    /** Bark woven while it was still on the limb, and wood that goes on growing. */
    static Skin grown() {
        return (t, x, y, z) -> switch (t) {
            case PLANK, DEADWOOD -> over(x, y, z) || patch(8, x, y, z, 1.4) < 0.5 ? WICKER : BARK;
            case TIMBER -> WOOD;
            case CANVAS -> over(x, y, z) ? WICKER : LASHING;
            case CLOTH -> MOSS;
            case THATCH -> patch(9, x, y, z, 1.5) > 0.56 ? LEAVES : over(x, y, z) ? WICKER : LASHING;
            default -> t;
        };
    }

    /** What the sea leaves on the beach: grey wood, bones, nets. */
    static Skin drift() {
        return (t, x, y, z) -> switch (t) {
            case PLANK -> DEADWOOD;
            case TIMBER -> patch(10, x, y, z, 1.5) < 0.55 ? PLASTER : DEADWOOD;
            case CANVAS -> over(x, y, z) ? LASHING : SHELL;
            case CLOTH -> over(x, y, z) ? LASHING : MOSS;
            case THATCH -> LASHING;
            default -> t;
        };
    }

    /** Nothing that burns. */
    static Skin glass() {
        return (t, x, y, z) -> switch (t) {
            case PLANK, TIMBER, WOOD, DEADWOOD -> patch(11, x, y, z, 0.7) < 0.3 ? OBSIDIAN : BASALT;
            case CANVAS -> SALT;
            case CLOTH -> SHELL;
            default -> t;
        };
    }
}
