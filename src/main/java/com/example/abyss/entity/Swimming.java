package com.example.abyss.entity;

import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.voxel.VoxelType;
import com.example.abyss.world.water.OceaniaSea;

/**
 * Where the water's surface is over a body, and what the water does to it.
 * <p>
 * In Oceania's open sea the surface is {@link OceaniaSea}'s: the same waves, tide and funnel that
 * are drawn, so a swimmer rides the swell they see, and its current carries them, with what a
 * giant swimming by adds to it ({@link com.example.abyss.world.water.Wash}). Everywhere
 * else (streams, lakes, the island's sea, water the player let loose) the surface is the top of
 * the water blocks the body is in. A waterfall's sheet ({@code WATERFALL}) is too thin to swim
 * in; it only pushes down.
 */
public final class Swimming {

    /** How much of the body is under water when it floats still: the head is out. */
    static final float FLOATS_AT = 0.72f;
    /** How strongly water slows a body (per second, fully under). */
    static final float DRAG = 2.6f;

    private Swimming() {
    }

    /** The water a body is in: surface height and the current, or {@code null} for none. */
    public static final class Water {
        public float surface;
        /** The current, blocks a second. */
        public float cx;
        public float cz;
        /** What a giant swimming by adds to that, x, y, z ({@link com.example.abyss.world.water.Wash}). */
        public final float[] wash = new float[4];
        /** Falling water on top of the body (a waterfall's sheet). */
        public boolean falling;
        private final float[] current = new float[2];
    }

    /**
     * Fills {@code out} with the water around a body standing with its feet at {@code feetY}, and
     * returns whether there is any.
     */
    public static boolean find(World world, Air air, double x, double feetY, double z, double height, Water out) {
        out.cx = 0f;
        out.cz = 0f;
        out.wash[0] = out.wash[1] = out.wash[2] = out.wash[3] = 0f;
        out.falling = false;
        if (air != null && inOceaniaSea(world, x, feetY, z)) {
            float seconds = air.time();
            float strength = OceaniaSea.strength(air.wind, seconds);
            out.surface = OceaniaSea.height((float) x, (float) z, seconds, strength);
            float[] c = out.current;
            OceaniaSea.current((float) x, (float) z, seconds, c);
            out.cx = c[0];
            out.cz = c[1];
            if (air.wash != null) {
                air.wash.at(x, feetY + height / 2, z, seconds, out.wash);
                out.cx *= 1f - out.wash[3];
                out.cz *= 1f - out.wash[3];
            }
            return feetY < out.surface;
        }
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int from = (int) Math.floor(feetY);
        int to = (int) Math.floor(feetY + height);
        for (int y = from; y <= to; y++) {
            int b = world.getBlock(bx, y, bz);
            if (b == VoxelType.WATERFALL.id() || b == VoxelType.FALLING_WATER.id()) {
                out.falling = true;
                continue;
            }
            if (isSwimmable(b)) {
                // The top of this water: up through the blocks above, a little way.
                int top = y;
                while (top < y + 64 && isSwimmable(world.getBlock(bx, top + 1, bz))) {
                    top++;
                }
                out.surface = top + 1f;
                return true;
            }
        }
        return false;
    }

    /** Whether a body here is in Oceania's open sea, where the surface moves. */
    static boolean inOceaniaSea(World world, double x, double feetY, double z) {
        if (feetY > OceaniaSea.LEVEL + 8f || feetY < OceaniaSea.BOTTOM) {
            return false;
        }
        double r = Math.sqrt(x * x + z * z);
        if (r > DomeGenerator.SEA_RADIUS || r < OceaniaSea.DRAIN_RADIUS) {
            return false;
        }
        // Deep water under the moving surface, not a beach or a shelf.
        float under = OceaniaSea.LEVEL - OceaniaSea.funnel((float) r, 0f) - 6f;
        return isSwimmable(world.getBlock((int) Math.floor(x), (int) Math.floor(under), (int) Math.floor(z)));
    }

    static boolean isSwimmable(int block) {
        return block == VoxelType.WATER.id() || block == VoxelType.SEA.id() || block == VoxelType.BRINE.id();
    }

    /** How much of a body of this height is under the surface: 0 to 1. */
    public static float submersion(float surface, double feetY, double height) {
        return (float) Math.max(0.0, Math.min(1.0, (surface - feetY) / height));
    }

    /**
     * One tick of water on a body's vertical speed: buoyancy that holds it floating at
     * {@link #FLOATS_AT}, and drag.
     */
    static float vertical(float vy, float submerged, float dt) {
        return vertical(vy, submerged, 1, dt);
    }

    /** @param holds how much of what holds a body up is left to it: 1 for all, less in iron */
    static float vertical(float vy, float submerged, float holds, float dt) {
        float lift = Body.GRAVITY * submerged / FLOATS_AT * holds;
        vy += (lift - Body.GRAVITY) * dt;
        return vy * (float) Math.exp(-dt * DRAG * submerged);
    }
}
