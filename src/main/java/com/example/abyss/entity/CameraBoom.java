package com.example.abyss.entity;

import com.example.abyss.world.World;

/**
 * The spring arm of the third-person camera ({@link CameraRig}): how far along the way from the point
 * it hangs from to where it wants to stand the camera gets, before a small box around it would overlap
 * a solid block or a solid cube of a fine block. That keeps the near plane out of rock beside
 * the line of sight, not just on it. Rock coming between pulls the camera in at once; once it
 * clears, the camera eases back out instead of jumping.
 * <p>
 * When it hangs from inside rock (noclip), there is nothing sensible to keep clear of,
 * so the camera goes all the way.
 */
public final class CameraBoom {

    /** Half the size of the box kept clear round the camera: under the 0.18 from eyes to head top. */
    static final double RADIUS = 0.15;
    /** Steps the box is swept in: well under its size, so no rock is stepped over. */
    private static final double STEP = 0.05;
    /** How fast the boom grows back once clear, per second. */
    private static final float EASE_OUT = 6f;

    private double reached = 1;

    /**
     * How much of the way from (x, y, z) by (dx, dy, dz) the camera goes this frame, 0 to 1,
     * {@code dt} seconds after the last.
     */
    public double update(World world, double x, double y, double z, double dx, double dy, double dz, float dt) {
        double free = clear(world, x, y, z, dx, dy, dz);
        if (free < reached) {
            reached = free;
        } else {
            reached += (free - reached) * (1 - Math.exp(-dt * EASE_OUT));
        }
        return reached;
    }

    /** Starts the next {@link #update} at full length, as after switching view. */
    public void reset() {
        reached = 1;
    }

    /** How much of the way from (x, y, z) by (dx, dy, dz) the camera's box can go, 0 to 1. */
    static double clear(World world, double x, double y, double z, double dx, double dy, double dz) {
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1e-6 || blocked(world, x, y, z)) {
            return 1;
        }
        double t = 0;
        while (t < length) {
            double next = Math.min(length, t + STEP);
            double at = next / length;
            if (blocked(world, x + dx * at, y + dy * at, z + dz * at)) {
                return t / length;
            }
            t = next;
        }
        return 1;
    }

    private static boolean blocked(World world, double x, double y, double z) {
        return Body.overlapsSolid(world, x - RADIUS, y - RADIUS, z - RADIUS, x + RADIUS, y + RADIUS, z + RADIUS);
    }
}
