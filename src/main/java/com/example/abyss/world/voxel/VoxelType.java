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
    FALLING_WATER(false, true, new Color(0.62f, 0.78f, 0.88f, 0.72f)),
    /** Pale rock polished smooth by wind: the Throat's walls. */
    WINDSTONE(true,  false, new Color(0.72f, 0.70f, 0.66f, 1f)),
    /** Strands of the nets strung across the Throat. Climbable, see-through. */
    SILK     (true,  true,  new Color(0.92f, 0.92f, 0.86f, 0.80f)),
    /** The Cloud Floor's cloud deck: soft, nothing to stand on. */
    CLOUD    (false, true,  new Color(0.93f, 0.94f, 0.96f, 0.55f)),
    BASALT   (true,  false, new Color(0.21f, 0.20f, 0.22f, 1f)),
    /** Molten rock: glows by itself, and doesn't hold you up. */
    LAVA     (false, false, new Color(1.00f, 0.45f, 0.10f, 1f)),
    /** Heavy, hot, salty water under Oceania's fresh water; a second surface between the two. */
    BRINE    (false, true,  new Color(0.12f, 0.32f, 0.30f, 0.78f)),
    SALT     (true,  false, new Color(0.88f, 0.86f, 0.80f, 1f)),
    /** The core: unfinished creation, white-hot. Glows by itself. */
    CORE     (true,  false, new Color(1.00f, 0.97f, 0.90f, 1f)),
    /** The great trees' bark, trunks and roots alike: reddish brown, like an old sequoia's. */
    BARK     (true,  false, new Color(0.40f, 0.25f, 0.17f, 1f)),
    /** Darker bands in the Splinters' stone: they show how the roots bent the layers. */
    SHALE    (true,  false, new Color(0.37f, 0.38f, 0.41f, 1f)),
    /** Broken stone settled into slopes and cracks. */
    RUBBLE   (true,  false, new Color(0.52f, 0.49f, 0.45f, 1f)),
    /** Weathered bark of dead trees: silvered brown. */
    DEADWOOD (true,  false, new Color(0.50f, 0.41f, 0.31f, 1f)),
    /** Wood rotted soft from the inside: pale, punky brown. */
    ROTWOOD  (true,  false, new Color(0.58f, 0.46f, 0.32f, 1f)),
    /** Bracket fungus growing in shelves out of dead wood. */
    FUNGUS   (true,  false, new Color(0.82f, 0.72f, 0.55f, 1f)),
    /** Moss on old wood and rock, where the rain keeps it wet. */
    MOSS     (true,  false, new Color(0.28f, 0.40f, 0.16f, 1f)),
    /**
     * A block built from 4×4×4 small cubes, a quarter block each, with a material of their own
     * ({@code FineBlocks}): thin strands, round trunks, mushroom caps. Not a material: its faces
     * come from its cubes, and it hides nothing behind it as a whole, so neighbours keep theirs.
     * Movement and aiming go by its cubes.
     */
    FINE     (false, true,  new Color(0.5f, 0.5f, 0.5f, 1f)),
    /** Pale mushroom flesh: stems and the gills under caps. */
    STEM     (true,  false, new Color(0.86f, 0.80f, 0.70f, 1f)),
    /** A red mushroom cap. */
    CAP      (true,  false, new Color(0.62f, 0.17f, 0.11f, 1f)),
    /**
     * The pit's waterfall sheets: water falling through the air, like {@link #FALLING_WATER},
     * but with no faces of its own. The renderer draws each sheet as one smooth curved ribbon
     * ({@code WaterfallRenderer}) along the arc these blocks fill.
     */
    WATERFALL(false, true, new Color(0.62f, 0.78f, 0.88f, 0.72f)),
    /** The ridged shell of the Throat's limpets. */
    SHELL    (true,  false, new Color(0.55f, 0.45f, 0.40f, 1f)),

    // What people build with (world/gen/island/Buildings).
    /** Lime plaster, gone a little yellow. */
    PLASTER  (true,  false, new Color(0.80f, 0.74f, 0.62f, 1f)),
    /** Sawn boards, weathered. */
    PLANK    (true,  false, new Color(0.56f, 0.43f, 0.29f, 1f)),
    /** Dark squared beams: frames, posts, sills. */
    TIMBER   (true,  false, new Color(0.27f, 0.19f, 0.13f, 1f)),
    /** Rounded grey stones laid close: streets, foundations, the oldest walls. */
    COBBLE   (true,  false, new Color(0.47f, 0.46f, 0.44f, 1f)),
    /** Fired clay roof tiles. */
    TILE     (true,  false, new Color(0.56f, 0.27f, 0.18f, 1f)),
    /** Split slate, for roofs. */
    SLATE    (true,  false, new Color(0.29f, 0.32f, 0.38f, 1f)),
    THATCH   (true,  false, new Color(0.62f, 0.51f, 0.29f, 1f)),
    /** Sailcloth: tents, awnings, sacks. */
    CANVAS   (true,  false, new Color(0.79f, 0.73f, 0.58f, 1f)),
    /** Dyed cloth. */
    CLOTH    (true,  false, new Color(0.55f, 0.15f, 0.13f, 1f)),
    /** Window panes: light comes through. */
    GLASS    (true,  true,  new Color(0.52f, 0.66f, 0.70f, 0.45f)),
    /** A lamp's flame or a bed of coals: glows by itself. */
    LAMP     (true,  false, new Color(1.00f, 0.72f, 0.34f, 1f)),
    MARBLE   (true,  false, new Color(0.84f, 0.82f, 0.78f, 1f)),
    GOLD     (true,  false, new Color(0.83f, 0.62f, 0.20f, 1f)),
    IRON     (true,  false, new Color(0.25f, 0.25f, 0.27f, 1f)),
    /** Ripening grain. */
    CROP     (true,  false, new Color(0.67f, 0.58f, 0.24f, 1f)),

    // What delvers build with in the abyss (build/).
    /** Bent branches, woven. */
    WICKER   (true,  false, new Color(0.47f, 0.33f, 0.19f, 1f)),
    /** Rope wound round where two beams meet. */
    LASHING  (true,  false, new Color(0.70f, 0.60f, 0.42f, 1f)),

    // What there is of the town's leader behind the curtain (world/gen/island/Buildings).
    FLESH    (true,  false, new Color(0.80f, 0.67f, 0.58f, 1f)),
    /** Where it is veined, folded, or has gone dark. */
    BRUISE   (true,  false, new Color(0.56f, 0.38f, 0.40f, 1f)),
    /** What the forest's leaves have gone to on the bed of the sea under it: deep, soft and nearly black. */
    MUD      (true,  false, new Color(0.15f, 0.12f, 0.10f, 1f));

    private static final VoxelType[] BY_ID = values();
    private static final boolean[] OPAQUE = new boolean[256];
    private static final boolean[] SOLID = new boolean[256];
    private static final boolean[] VISIBLE = new boolean[256];
    private static final boolean[] WATERS = new boolean[256];

    static {
        for (VoxelType type : BY_ID) {
            OPAQUE[type.ordinal()] = type.solid && !type.transparent;
            SOLID[type.ordinal()] = type.solid;
            VISIBLE[type.ordinal()] = type != AIR && type != SEA && type != WATERFALL;
            WATERS[type.ordinal()] = type == WATER || type == SEA || type == FALLING_WATER || type == WATERFALL;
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

    /** Lights itself: drawn at full brightness whatever light falls on it. */
    public static boolean isGlowing(int id) {
        int i = id & 0xFF;
        return i == LAVA.ordinal() || i == CORE.ordinal() || i == LAMP.ordinal();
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
