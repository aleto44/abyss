package com.example.abyss.entity;

import com.example.abyss.world.World;

/**
 * Where a third-person camera stands behind the player's eyes: up to {@link #LENGTH} blocks
 * back along the view, as far as a small box around the camera can go before it would overlap
 * a solid block or a solid cube of a fine block. That keeps the near plane out of rock beside
 * the line of sight, not just on it. Rock coming between pulls the camera in at once; once it
 * clears, the camera eases back out instead of jumping.
 * <p>
 * When the eyes themselves are in rock (noclip), there is nothing sensible to keep clear of,
 * so the camera stands at full length.
 */
public final class CameraBoom {

    /** Longest the boom gets, in blocks. */
    public static final float LENGTH = 4f;
    /** Half the size of the box kept clear round the camera: under the 0.18 from eyes to head top. */
    static final double RADIUS = 0.15;
    /** Steps the box is swept in: well under its size, so no rock is stepped over. */
    private static final double STEP = 0.05;
    /** How fast the boom grows back once clear, per second. */
    private static final float EASE_OUT = 6f;

    private float length = LENGTH;

    /**
     * The boom's length this frame from the eyes at (ex, ey, ez) back along the unit
     * direction (dx, dy, dz), {@code dt} seconds after the last.
     */
    public float update(World world, double ex, double ey, double ez, float dx, float dy, float dz, float dt) {
        float free = clearLength(world, ex, ey, ez, dx, dy, dz);
        if (free < length) {
            length = free;
        } else {
            length += (free - length) * (1f - (float) Math.exp(-dt * EASE_OUT));
        }
        return length;
    }

    /** Starts the next {@link #update} at full length, as after a teleport or switching view. */
    public void reset() {
        length = LENGTH;
    }

    /** How far the camera's box can go from the eyes along (dx, dy, dz), up to {@link #LENGTH}. */
    static float clearLength(World world, double ex, double ey, double ez, float dx, float dy, float dz) {
        if (blocked(world, ex, ey, ez)) {
            return LENGTH;
        }
        double t = 0;
        while (t < LENGTH) {
            double next = Math.min(LENGTH, t + STEP);
            if (blocked(world, ex + dx * next, ey + dy * next, ez + dz * next)) {
                return (float) t;
            }
            t = next;
        }
        return LENGTH;
    }

    private static boolean blocked(World world, double x, double y, double z) {
        return Body.overlapsSolid(world, x - RADIUS, y - RADIUS, z - RADIUS, x + RADIUS, y + RADIUS, z + RADIUS);
    }
}
