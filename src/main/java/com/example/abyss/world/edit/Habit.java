package com.example.abyss.world.edit;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.voxel.VoxelType;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static com.example.abyss.world.edit.GrowthShapes.Kind.*;
import static com.example.abyss.world.edit.Habit.Trait.*;
import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * How a layer takes back what was changed in it: what it grows, what counts as alive there (growth
 * only ever spreads from that), and how fast. The design is in
 * {@code docs/game/destruction_and_regrowth.md}. All speeds are first guesses, to be tuned once
 * trips have a length: {@link #DAY} moves everything at once, a layer's {@code pace} just it.
 *
 * @param stain  what creeps over bare rock beside a hole, or null
 * @param tendril what first fills a hole
 * @param leaf   what grows among the tendrils
 * @param shape  how the tendrils fill it
 * @param body   what that thickens into, one picked per patch; dirt under open air becomes grass
 * @param living what growth spreads from
 * @param pace   how long everything takes, 1 being the forest
 * @param traits what else the layer does
 */
public record Habit(VoxelType stain, VoxelType tendril, VoxelType leaf, GrowthShapes.Kind shape, VoxelType[] body,
                    Set<VoxelType> living, double pace, Set<Trait> traits) {

    /** What only some layers do. */
    enum Trait {
        /** Growth slows where rock stands between it and the shaft's light. */
        TOWARD_LIGHT,
        /** Holes full of water fill too. */
        WET,
        /** The wind wears away blocks put down where they stick out. */
        SCOURS,
        /** Animals move into hollows. */
        LIMPETS,
        /** Roots under the ground lift what is built on it. */
        HEAVES,
        /** Live roots split stone as easily as anything else. */
        SPLITS,
        /** Limbs reach for what is built and grow into it, and hold it. */
        GRAFTS,
        /** What is put down turns into something else, again and again. */
        REWRITES
    }

    /** A game day in seconds of play. */
    public static final double DAY = 20 * 60;

    // Days for each step, before the layer's pace.
    static final double STAIN = 0.25;
    static final double TENDRIL = 2;
    static final double BODY = 5;
    /** A hole with nothing alive beside it, seeded from the open air at its mouth. */
    static final double SEED = 4;
    /** Taking a soft block the player put down. */
    static final double TAKE = 3;
    static final double SCOUR = 1.5;
    /** Stone holds this many times as long as something soft. */
    static final double STONE_HOLDS = 5;
    /** How much slower growth is out of the light, where it follows the light. */
    static final double DARK = 4;
    /** Of the time tendrils take to become ground, how much they spend thin. */
    static final double THIN_SHARE = 0.4;
    /** A limpet finding a new hollow, whatever the layer's pace. */
    static final double TENANT = 2;
    /** A root lifting what stands on it by a block. */
    static final double HEAVE = 3;
    /** A limb growing a block nearer to what it reaches for. */
    static final double REACH = 0.7;
    static final double REWRITE = 1.5;
    /** Growth closing round something left lying. */
    static final double BURY = 2.5;

    private static final Map<Layer, Habit> OF = new EnumMap<>(Layer.class);

    static {
        Set<VoxelType> green = EnumSet.of(GRASS, DIRT, VINE, MOSS, LEAVES, BARK, FUNGUS, MUSHROOM);
        Habit forest = plants(1, green, Set.of(TOWARD_LIGHT), DIRT, MOSS, LEAVES);
        OF.put(Layer.SURFACE, plants(1, green, Set.of(), DIRT, DIRT, LEAVES));
        OF.put(Layer.THE_EDGE, forest);
        OF.put(Layer.FOREST_DEPTHS, forest);
        OF.put(Layer.HANGING_GARDENS, plants(0.6, green, Set.of(), DIRT, MOSS, LEAVES));
        // No plants: grit packs into hollows and is polished into the wall.
        OF.put(Layer.THE_THROAT, new Habit(null, RUBBLE, RUBBLE, CRUST, new VoxelType[]{WINDSTONE},
                EnumSet.of(RUBBLE, WINDSTONE), 4, Set.of(SCOURS, LIMPETS)));
        OF.put(Layer.CLOUD_FLOOR, plants(1.5, green, Set.of(HEAVES), BARK, BARK, MOSS));
        OF.put(Layer.THE_SPLINTERS, plants(1.5, green, Set.of(HEAVES, SPLITS), BARK, BARK, MOSS));
        OF.put(Layer.UPSIDE_DOWN_FOREST, plants(0.6, green, Set.of(GRAFTS), BARK, LEAVES));
        OF.put(Layer.OCEANIA, new Habit(SALT, SALT, SALT, CRUST, new VoxelType[]{SALT},
                EnumSet.of(SALT, CORAL, WATER, BRINE), 2, Set.of(WET)));
        Habit crystal = new Habit(null, CRYSTAL, CRYSTAL, SHARDS, new VoxelType[]{CRYSTAL},
                EnumSet.of(CRYSTAL, WATER, BRINE), 4, Set.of(WET));
        OF.put(Layer.THE_DRAIN, crystal);
        OF.put(Layer.THE_BOILER, crystal);
        // Nothing grows here. What is brought here is rewritten.
        OF.put(Layer.THE_SOURCE, new Habit(null, null, null, CRUST, new VoxelType[]{CRYSTAL, CORAL, GRASS, SALT, BASALT,
                MUSHROOM, OBSIDIAN, BARK, AIR}, Set.of(), 1, Set.of(REWRITES)));
    }

    private static Habit plants(double pace, Set<VoxelType> living, Set<Trait> traits, VoxelType... body) {
        return new Habit(MOSS, VINE, LEAVES, STRANDS, body, living, pace, traits);
    }

    boolean has(Trait trait) {
        return traits.contains(trait);
    }

    /** The layer's habit, or null where nothing grows. */
    static Habit of(Layer layer) {
        return OF.get(layer);
    }

    boolean isLiving(int block) {
        return living.contains(VoxelType.byId(block));
    }

    /** Whether a block is a place growth can fill, given that it is one the player opened. */
    boolean isOpen(int block) {
        return block == AIR.id() || (has(WET) && (VoxelType.isWater(block) || block == BRINE.id()));
    }

    /** Bare rock, which a stain can creep over. */
    static boolean isRock(int block) {
        return switch (VoxelType.byId(block)) {
            case STONE, SANDSTONE, OCHRE, SHALE, RUBBLE, WINDSTONE, BASALT -> true;
            default -> false;
        };
    }

    /** How long a block the player put down holds, 1 being something soft; 0 for ever. */
    double holds(int block) {
        return switch (VoxelType.byId(block)) {
            case OBSIDIAN, CORE -> 0;
            default -> has(SPLITS) ? 1 : isRock(block) || block == CRYSTAL.id() || block == SALT.id() ? STONE_HOLDS : 1;
        };
    }
}
