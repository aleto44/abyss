package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.places.Story.Maker;
import com.example.abyss.world.voxel.VoxelType;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * What a place is built of, by who built it, how old it is and the layer it stands in: paints that know their boards, stones and rust. The
 * same board is grey along its whole length, a rotten one is broken off, and damp comes in patches.
 */
final class Stuff {

    /** One of a frame's directions. */
    enum Way {
        X, Y, Z;

        double of(double x, double y, double z) {
            return this == X ? x : this == Y ? y : z;
        }
    }

    private static final double BOARD = 0.5;

    private final Maker maker;
    private final double old;
    private final long seed;
    private Layer layer = Layer.THE_EDGE;

    Stuff(Story story, long seed) {
        maker = story.maker();
        old = story.old();
        this.seed = seed;
    }

    Stuff in(Layer layer) {
        this.layer = layer;
        return this;
    }

    /** Where things grow: old wood and stone there have moss on them. */
    static boolean green(Layer l) {
        return switch (l) {
            case SURFACE, THE_EDGE, FOREST_DEPTHS, HANGING_GARDENS, CLOUD_FLOOR, THE_SPLINTERS, UPSIDE_DOWN_FOREST -> true;
            default -> false;
        };
    }

    double old() {
        return old;
    }

    private double speck(int a, int b, int c) {
        return Dice.speck(seed, a, b, c);
    }

    private double grain(double x, double y, double z) {
        return Dice.speck(seed + 5, (int) Math.floor(x * 4), (int) Math.floor(y * 4), (int) Math.floor(z * 4));
    }

    private double patch(int which, double x, double y, double z, double wide) {
        return Dice.patch(seed + which, x / wide, y / wide, z / wide);
    }

    /** Whether moss sits on something old here. */
    private boolean mossy(double x, double y, double z, double much) {
        return green(layer) && patch(11, x, y, z, 1.6) + 0.25 * grain(x, y, z) > 1.15 - 0.55 * old * much;
    }

    // ------------------------------------------------------------------ wood

    /** What one board or beam is of. */
    private VoxelType wood(double h, double x, double y, double z) {
        if (old > 0.45 && mossy(x, y, z, 0.8)) {
            return MOSS;
        }
        if (old < 0.25) {
            return h < 0.78 ? PLANK : DEADWOOD;
        }
        if (old < 0.55) {
            return h < 0.28 ? PLANK : h < 0.9 ? DEADWOOD : ROTWOOD;
        }
        return h < 0.6 ? DEADWOOD : ROTWOOD;
    }

    /**
     * Boards side by side. Old ones are broken off or gone.
     *
     * @param across the way from one to the next
     * @param along  the way they run, from 0 to {@code length}
     */
    Paint boards(Way across, Way along, double length) {
        double gone = 0.45 * Math.max(0, old - 0.25);
        double broken = 0.6 * Math.max(0, old - 0.2);
        return (x, y, z) -> {
            int i = (int) Math.floor(across.of(x, y, z) / BOARD + 1e-6);
            if (speck(i, 1, across.ordinal()) < gone) {
                return null;
            }
            if (speck(i, 2, across.ordinal()) < broken) {
                double cut = length * (0.25 + 0.65 * speck(i, 3, 0));
                if (along.of(x, y, z) > cut + 0.25 * grain(x, 0, z)) {
                    return null;
                }
            }
            return wood(speck(i, 4, across.ordinal()), x, y, z);
        };
    }

    /** The same boards, all of them there: a floor that is walked on, a door. */
    Paint sound(Way across) {
        return (x, y, z) -> wood(speck((int) Math.floor(across.of(x, y, z) / BOARD + 1e-6), 4, across.ordinal()), x, y, z);
    }

    /** Posts and beams: what stands longest. */
    Paint beams() {
        return (x, y, z) -> old > 0.45 && mossy(x, y, z, 0.6) ? MOSS : old < 0.35 ? TIMBER : old < 0.6 ? (patch(3, x, y, z, 2) < 0.5 ? TIMBER : DEADWOOD) : DEADWOOD;
    }

    /** Round logs with the bark on. */
    Paint logs() {
        return (x, y, z) -> old > 0.4 && mossy(x, y, z, 0.8) ? MOSS : old < 0.4 ? WOOD : DEADWOOD;
    }

    // ------------------------------------------------------------------ stone

    /** What lies about in a layer to build with, the commonest first. */
    static VoxelType[] rock(Layer layer) {
        return switch (layer) {
            case SURFACE, THE_EDGE, FOREST_DEPTHS, HANGING_GARDENS -> new VoxelType[]{COBBLE, STONE, RUBBLE};
            case THE_THROAT -> new VoxelType[]{WINDSTONE, WINDSTONE, RUBBLE};
            case CLOUD_FLOOR, THE_SPLINTERS -> new VoxelType[]{SHALE, STONE, RUBBLE};
            case UPSIDE_DOWN_FOREST -> new VoxelType[]{DEADWOOD, ROTWOOD, BARK};
            case OCEANIA -> new VoxelType[]{COBBLE, STONE, SALT};
            case THE_DRAIN -> new VoxelType[]{BASALT, SHALE, BASALT};
            case THE_BOILER, THE_SOURCE -> new VoxelType[]{BASALT, OBSIDIAN, BASALT};
        };
    }

    /** Stones laid on one another: each about half a block, in courses that don't line up. */
    Paint stones() {
        VoxelType[] rock = rock(layer);
        return (x, y, z) -> {
            if (old > 0.3 && mossy(x, y, z, 1)) {
                return MOSS;
            }
            int course = (int) Math.floor(y / 0.5 + 1e-6);
            double shift = 0.37 * course;
            double h = speck((int) Math.floor((x + shift) / 0.75), course, (int) Math.floor((z + shift) / 0.75));
            return h < 0.5 ? rock[0] : h < 0.8 ? rock[1] : rock[2];
        };
    }

    /** The older people's yellow stone, the same in every layer: they took it with them. */
    Paint dressed() {
        return (x, y, z) -> {
            if (green(layer) && mossy(x, y, z, 1.2)) {
                return MOSS;
            }
            return old > 0.55 && patch(6, x, y, z, 1.1) > 0.78 ? OCHRE : SANDSTONE;
        };
    }

    // ------------------------------------------------------------------ the rest

    /** Iron: red with rust when it is old. */
    Paint iron() {
        return (x, y, z) -> old < 0.2 ? IRON : iron(x, y, z);
    }

    VoxelType iron(double x, double y, double z) {
        double h = 0.6 * patch(8, x, y, z, 0.8) + 0.4 * grain(x, y, z);
        return h < 0.75 - 0.75 * old ? IRON : h < 0.62 ? BARK : TILE;
    }

    /** Sailcloth, with the holes that time and wind made. */
    Paint canvas() {
        return cloth(CANVAS);
    }

    Paint cloth(VoxelType colour) {
        double holes = 0.75 * Math.max(0, old - 0.12);
        return (x, y, z) -> {
            double h = patch(9, x, y, z, 1.2) * 0.8 + 0.2 * grain(x, y, z);
            if (h < holes) {
                return null;
            }
            return old > 0.35 && mossy(x, y, z, 1) ? MOSS : colour;
        };
    }

    /** What a roof is covered with: whole patches of it have come off. */
    Paint roofing(VoxelType colour) {
        double holes = 0.95 * Math.max(0, old - 0.2);
        return (x, y, z) -> {
            if (patch(10, x, y, z, 1.7) * 0.85 + 0.15 * grain(x, y, z) < holes) {
                return null;
            }
            return old > 0.3 && mossy(x, y, z, 1.3) ? MOSS : colour == PLANK ? wood(speck((int) Math.floor(x / BOARD), 5, 0), x, y, z) : colour;
        };
    }

    /** Broken stone and rotten wood where something came down. */
    Paint wreckage(double woodShare) {
        VoxelType[] rock = rock(layer);
        return (x, deep, z) -> {
            double h = Dice.speck(seed + 21, (int) Math.floor(x * 2.5), (int) Math.floor(deep * 2), (int) Math.floor(z * 2.5));
            return h < woodShare ? (h < woodShare * 0.6 ? DEADWOOD : ROTWOOD) : h < 0.8 ? RUBBLE : rock[0];
        };
    }

    /** What the ground on a layer's floor is where it drifts and settles. */
    static VoxelType drift(Layer l) {
        return switch (l) {
            case SURFACE, THE_EDGE, FOREST_DEPTHS, HANGING_GARDENS, UPSIDE_DOWN_FOREST -> DIRT;
            case THE_THROAT, CLOUD_FLOOR, THE_SPLINTERS -> RUBBLE;
            case OCEANIA -> SAND;
            case THE_DRAIN, THE_BOILER, THE_SOURCE -> SALT;
        };
    }

    Maker maker() {
        return maker;
    }

    Layer layer() {
        return layer;
    }
}
