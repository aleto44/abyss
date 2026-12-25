package com.example.abyss.world.gen.drain;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.voxel.VoxelType;

/**
 * The Drain: a whirlpool in Oceania's sea bed. Water corkscrews down the wall of a shaft
 * {@value #RADIUS} blocks in radius, and the whirlpool's hollow air core is an open chimney
 * down the middle; you go down inside the spiral.
 * <p>
 * Two helical ledges wind down the wall, one turn every {@value #PITCH} blocks, carrying a
 * stream of water each ({@code WATER} on the ledge, a sheet of {@code FALLING_WATER} spilling
 * off its edge), so from inside the shaft looks like a screw of water. Distant terrain keeps
 * both, a voxel thick, up to 8-block voxels. The rock is wet basalt.
 * (The eruptions from below, which make the Drain deadly at the wrong moment, are not modelled:
 * the world doesn't change over time yet.)
 */
public final class DrainGenerator extends GridGenerator {

    public static final int TOP = Layer.THE_DRAIN.getYStart();
    public static final int BOTTOM = Layer.THE_DRAIN.getYEnd();
    /** The shaft's radius; the whirlpool above narrows to it and the Boiler's ceiling opens at it. */
    public static final float RADIUS = 48f;
    /** One turn of each ledge: steeper than in a wider shaft would look, so the screw stays a screw. */
    public static final float PITCH = 140f;
    public static final float LEDGE_REACH = 11f;
    /** Coarsest distant terrain with the water; coarser, a voxel is as big as the ledge. */
    static final int WATER_MAX_STRIDE = 8;

    private final FastNoiseLite rough;

    public DrainGenerator(long seed) {
        rough = noise(seed ^ 0xD8A1L, 1f / 28f, 2);
    }

    public static float meanRadius(int y) {
        return RADIUS;
    }

    /** The height of a winding ledge's rock in a direction: one of the two arms, some whole turns down from the top. The stream on it is 3 deep. */
    public static float ledge(int arm, int turn, float angle) {
        return (float) (Math.floor(TOP / PITCH) - (angle + Math.PI) / (2 * Math.PI) - turn - arm * 0.5) * PITCH;
    }

    /** How often a ledge winds round between top and bottom. */
    public static int turns() {
        return (int) ((TOP - BOTTOM) / PITCH);
    }

    @Override
    protected VoxelType block(int col, int x, int y, int z, int stride) {
        float r = colR[col];
        if (r < RADIUS - LEDGE_REACH - 8f) {
            return VoxelType.AIR;
        }
        if (r > RADIUS + 20f) {
            return VoxelType.BASALT;
        }
        float into = r - RADIUS - 6f * rough.GetNoise(x, y, z);
        if (into >= 0f) {
            return VoxelType.BASALT;
        }
        float out = -into;
        // Where along the helix this point is: 0..PITCH, the ledge's top at 0, for each arm.
        float turn = (float) ((colAngle[col] + Math.PI) / (2 * Math.PI)) * PITCH;
        for (int arm = 0; arm < 2; arm++) {
            float phase = y + turn + arm * PITCH * 0.5f;
            phase -= PITCH * (float) Math.floor(phase / PITCH);
            // Ledge rock just below phase 0 (phase near PITCH), the stream on top of it.
            float below = PITCH - phase;
            float reach = LEDGE_REACH * (1f - 0.5f * clamp01(below / 9f));
            if (below <= 9f && out < reach) {
                return VoxelType.BASALT;
            }
            // The stream on top, at least a voxel deep in distant terrain so every grid column
            // along the ledge catches it.
            if (phase < Math.max(3f, stride) && out < LEDGE_REACH - 1f) {
                return stride <= WATER_MAX_STRIDE ? VoxelType.WATER : VoxelType.AIR;
            }
            // Spilling off the ledge's rim and falling a way before it frays: a block thick,
            // a voxel in distant terrain, so the screw of water shows from afar.
            if (stride <= WATER_MAX_STRIDE && out >= LEDGE_REACH && out < LEDGE_REACH + Math.max(1f, stride)
                    && below < 45f) {
                return VoxelType.FALLING_WATER;
            }
        }
        return VoxelType.AIR;
    }
}
