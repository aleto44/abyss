package com.example.abyss.world.gen.source;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.voxel.VoxelType;

/**
 * The Source: the core itself, a white-hot ball of unfinished creation {@value #CORE_RADIUS}
 * blocks in radius, hanging in a cavern under the Boiler's pit. The core never cools, however
 * much water reaches it; everything else follows real physics:
 * <ul>
 *   <li>Around it, a bubble of superheated steam that water never crosses (the Leidenfrost
 *       effect): open air for {@value #STEAM_RADIUS} blocks all round.</li>
 *   <li>The cavern's floor is a lake of lava, and lava runs down its walls in streaks.</li>
 *   <li>Its walls are a crust of obsidian (lava cooled fast) over basalt.</li>
 * </ul>
 * Below the cavern, and below {@link Layer#BOTTOM}, is solid basalt.
 */
public final class SourceGenerator extends GridGenerator {

    public static final int TOP = Layer.THE_SOURCE.getYStart();
    public static final int CENTRE_Y = TOP - 300;
    public static final float CAVERN_RADIUS = 300f;
    static final float CAVERN_HEIGHT = 290f;
    public static final float CORE_RADIUS = 70f;
    public static final int CORE_Y = TOP - 325;
    static final float STEAM_RADIUS = 170f;
    static final int LAVA_LEVEL = TOP - 480;

    private final FastNoiseLite rough;
    private final FastNoiseLite streaks;
    private final FastNoiseLite coreNoise;

    public SourceGenerator(long seed) {
        rough = noise(seed ^ 0x50C1L, 1f / 40f, 2);
        streaks = noise(seed ^ 0x50C2L, 1f, 1);
        coreNoise = noise(seed ^ 0x50C3L, 1f / 14f, 2);
    }

    public static float meanRadius(int y) {
        return CAVERN_RADIUS;
    }

    /** How far inside the cavern's surface (x, y, z) is, in blocks (negative: in the rock). */
    private float open(int x, int y, int z, float r) {
        float dy = (y - CENTRE_Y) / CAVERN_HEIGHT;
        float dr = r / CAVERN_RADIUS;
        float d = (float) Math.sqrt(dr * dr + dy * dy);
        float cavern = (1f - d) * CAVERN_RADIUS + 18f * rough.GetNoise(x, y, z);
        // The Boiler's pit coming down to meet the cavern's roof.
        float pit = (260f - r) + 10f * rough.GetNoise(x, y, z);
        if (y < CENTRE_Y + 100) {
            pit = -1e9f;
        }
        return Math.max(cavern, pit);
    }

    @Override
    protected VoxelType block(int col, int x, int y, int z, int stride) {
        float r = colR[col];
        if (y < Layer.BOTTOM || r > CAVERN_RADIUS + 40f) {
            return VoxelType.BASALT;
        }
        float dy = y - CORE_Y;
        float core = (float) Math.sqrt(r * r + dy * dy);
        if (core < CORE_RADIUS + 6f * coreNoise.GetNoise(x, y, z)) {
            return VoxelType.CORE;
        }
        float open = open(x, y, z, r);
        if (open > 0f) {
            if (y < LAVA_LEVEL && core > STEAM_RADIUS) {
                return VoxelType.LAVA;
            }
            return VoxelType.AIR;
        }
        if (open > -Math.max(4f, 1.6f * stride)) {
            // Lava running down the walls in streaks.
            float s = streaks.GetNoise((float) Math.atan2(z, x) * 40f, y / 60f);
            return s > 0.55f && y < CENTRE_Y + 200 ? VoxelType.LAVA : VoxelType.OBSIDIAN;
        }
        return VoxelType.BASALT;
    }
}
