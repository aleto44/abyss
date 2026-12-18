package com.example.abyss.entity;

import com.badlogic.gdx.math.MathUtils;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

/**
 * The player body: an axis-aligned box moved by a fixed-rate tick. Position is the centre
 * of the feet, in doubles so collision stays exact far from the origin.
 * <p>
 * Movement is resolved one axis at a time (Y, then X, then Z), clipping against every
 * solid block, and every solid cube of a {@code FINE} block, the box would sweep through. Walking into a one-block step lifts the body onto
 * it, so slopes and ramps can be walked up without jumping; {@link #stepOffset} smooths the
 * lift for the camera. Unloaded chunks count as solid, and the body does not move at all
 * while the chunks around it are still loading.
 */
public final class Player {

    public static final double HALF_WIDTH = 0.3;
    public static final double HEIGHT = 1.8;
    public static final double EYE_HEIGHT = 1.62;

    private static final double EPSILON = 1e-5;
    private static final float GRAVITY = 30f;
    private static final float TERMINAL_VELOCITY = 70f;
    private static final float JUMP_VELOCITY = 8.6f;
    private static final float WALK_SPEED = 4.6f;
    private static final float SPRINT_SPEED = 7.2f;
    private static final float FLY_SPEED = 14f;
    private static final float FLY_FAST_SPEED = 60f;
    /** Highest step the body walks up without jumping. */
    static final double STEP_HEIGHT = 1.0;
    /** How fast the camera catches up with a step, per second. */
    private static final float STEP_SMOOTHING = 14f;

    public double x;
    public double y;
    public double z;
    public double prevX;
    public double prevY;
    public double prevZ;
    public float vx;
    public float vy;
    public float vz;
    /** Degrees; 0 looks along +X, 90 along +Z. */
    public float yaw;
    /** Degrees; positive looks up. */
    public float pitch;
    public boolean onGround;
    public boolean flying;
    public boolean noclip;
    public boolean waitingForChunks;
    /** Speed of the last landing, for fall damage later. */
    public float lastImpactSpeed;
    /**
     * Added to the eye height: negative just after stepping up, easing back to 0, so the
     * camera glides up a step instead of jumping.
     */
    public float stepOffset;
    public float prevStepOffset;

    public Player(double x, double y, double z) {
        teleport(x, y, z);
    }

    public void teleport(double nx, double ny, double nz) {
        x = nx;
        y = ny;
        z = nz;
        prevX = nx;
        prevY = ny;
        prevZ = nz;
        vx = 0;
        vy = 0;
        vz = 0;
        stepOffset = 0;
        prevStepOffset = 0;
    }

    public void tick(World world, PlayerInput input, float dt) {
        prevX = x;
        prevY = y;
        prevZ = z;
        prevStepOffset = stepOffset;
        boolean collides = !noclip;
        waitingForChunks = collides && !surroundingsLoaded(world);
        if (waitingForChunks) {
            return;
        }
        applyInput(input, dt);
        double dx = vx * dt;
        double dy = vy * dt;
        double dz = vz * dt;
        if (!collides) {
            x += dx;
            y += dy;
            z += dz;
            onGround = false;
            return;
        }
        double movedY = clipAxis(world, 1, dy);
        y += movedY;
        boolean hitVertical = Math.abs(movedY - dy) > EPSILON;
        if (hitVertical) {
            if (dy < 0) {
                lastImpactSpeed = -vy;
            }
            vy = 0;
        }
        onGround = hitVertical && dy < 0;
        stepOffset *= (float) Math.exp(-dt * STEP_SMOOTHING);
        double startX = x;
        double startZ = z;
        double movedX = clipAxis(world, 0, dx);
        x += movedX;
        double movedZ = clipAxis(world, 2, dz);
        z += movedZ;
        boolean blocked = Math.abs(movedX - dx) > EPSILON || Math.abs(movedZ - dz) > EPSILON;
        if (blocked && onGround && !flying) {
            // Try the same move from one step higher, then settle back onto the ground.
            double plainX = x;
            double plainY = y;
            double plainZ = z;
            x = startX;
            z = startZ;
            double up = clipAxis(world, 1, STEP_HEIGHT);
            y += up;
            double stepX = clipAxis(world, 0, dx);
            x += stepX;
            double stepZ = clipAxis(world, 2, dz);
            z += stepZ;
            y += clipAxis(world, 1, -up);
            double gained = (stepX * stepX + stepZ * stepZ) - (movedX * movedX + movedZ * movedZ);
            if (gained > EPSILON && y > plainY + EPSILON) {
                // Move the camera's starting point up with the body and let stepOffset
                // carry the difference, so the view eases up instead of snapping.
                stepOffset -= (float) (y - plainY);
                prevStepOffset -= (float) (y - plainY);
                prevY += y - plainY;
                movedX = stepX;
                movedZ = stepZ;
            } else {
                x = plainX;
                y = plainY;
                z = plainZ;
            }
        }
        if (Math.abs(movedX - dx) > EPSILON) {
            vx = 0;
        }
        if (Math.abs(movedZ - dz) > EPSILON) {
            vz = 0;
        }
    }

    private void applyInput(PlayerInput input, float dt) {
        float yawRad = yaw * MathUtils.degreesToRadians;
        float fx = MathUtils.cos(yawRad);
        float fz = MathUtils.sin(yawRad);
        float moveX = fx * input.forward - fz * input.strafe;
        float moveZ = fz * input.forward + fx * input.strafe;
        float length = (float) Math.sqrt(moveX * moveX + moveZ * moveZ);
        if (length > 1f) {
            moveX /= length;
            moveZ /= length;
        }
        if (flying || noclip) {
            float speed = input.sprint ? FLY_FAST_SPEED : FLY_SPEED;
            float targetY = (input.jump ? speed : 0) - (input.descend ? speed : 0);
            float blend = 1f - (float) Math.exp(-dt * 10f);
            vx += (moveX * speed - vx) * blend;
            vz += (moveZ * speed - vz) * blend;
            vy += (targetY - vy) * blend;
            return;
        }
        float speed = input.sprint ? SPRINT_SPEED : WALK_SPEED;
        float responsiveness = onGround ? 20f : 3f;
        float blend = 1f - (float) Math.exp(-dt * responsiveness);
        vx += (moveX * speed - vx) * blend;
        vz += (moveZ * speed - vz) * blend;
        vy = Math.max(vy - GRAVITY * dt, -TERMINAL_VELOCITY);
        if (input.jump && onGround) {
            vy = JUMP_VELOCITY;
            onGround = false;
        }
    }

    /**
     * Returns how far the box can move along one axis (0 = x, 1 = y, 2 = z) before hitting a
     * solid block, or a solid cube of a {@code FINE} block.
     */
    double clipAxis(World world, int axis, double delta) {
        if (delta == 0) {
            return 0;
        }
        double[] min = {x - HALF_WIDTH, y, z - HALF_WIDTH};
        double[] max = {x + HALF_WIDTH, y + HEIGHT, z + HALF_WIDTH};
        int u = (axis + 1) % 3;
        int v = (axis + 2) % 3;
        int uFrom = (int) Math.floor(min[u] + EPSILON);
        int uTo = (int) Math.floor(max[u] - EPSILON);
        int vFrom = (int) Math.floor(min[v] + EPSILON);
        int vTo = (int) Math.floor(max[v] - EPSILON);
        int[] block = new int[3];
        // Layers of blocks along the axis, nearest first. The layer the box's leading side is in
        // can hold a fine block's cubes ahead of it; a whole block there would be inside it.
        if (delta > 0) {
            int inside = (int) Math.floor(max[axis] - EPSILON);
            int to = (int) Math.floor(max[axis] + delta);
            for (int a = inside; a <= to; a++) {
                double hit = layerHit(world, block, axis, a, a > inside, u, uFrom, uTo, v, vFrom, vTo, min, max, true);
                if (hit < Double.MAX_VALUE) {
                    return Math.max(0, Math.min(delta, hit - max[axis]));
                }
            }
            return delta;
        }
        int inside = (int) Math.floor(min[axis] + EPSILON);
        int to = (int) Math.floor(min[axis] + delta);
        for (int a = inside; a >= to; a--) {
            double hit = layerHit(world, block, axis, a, a < inside, u, uFrom, uTo, v, vFrom, vTo, min, max, false);
            if (hit > -Double.MAX_VALUE) {
                return Math.min(0, Math.max(delta, hit - min[axis]));
            }
        }
        return delta;
    }

    /**
     * The nearest face the box would meet in layer {@code a} along the axis, moving forwards
     * ({@code ahead}) or back: a whole solid block's (only when {@code whole}, a layer the box
     * isn't in) or a solid cube's of a fine block. ±MAX_VALUE for none.
     */
    private static double layerHit(World world, int[] block, int axis, int a, boolean whole,
                                   int u, int uFrom, int uTo, int v, int vFrom, int vTo,
                                   double[] min, double[] max, boolean ahead) {
        double best = ahead ? Double.MAX_VALUE : -Double.MAX_VALUE;
        block[axis] = a;
        for (int bu = uFrom; bu <= uTo; bu++) {
            block[u] = bu;
            for (int bv = vFrom; bv <= vTo; bv++) {
                block[v] = bv;
                int id = world.getBlock(block[0], block[1], block[2]);
                if (id == VoxelType.FINE.ordinal()) {
                    double hit = cubeHit(world, block, axis, u, v, min, max, ahead);
                    best = ahead ? Math.min(best, hit) : Math.max(best, hit);
                } else if (whole && (id == World.UNLOADED || VoxelType.isSolid(id))) {
                    best = ahead ? Math.min(best, a) : Math.max(best, a + 1);
                }
            }
        }
        return best;
    }

    /** As {@link #layerHit}, for the solid cubes of the fine block at {@code block}. */
    private static double cubeHit(World world, int[] block, int axis, int u, int v,
                                  double[] min, double[] max, boolean ahead) {
        double best = ahead ? Double.MAX_VALUE : -Double.MAX_VALUE;
        int[] s = new int[3];
        for (s[1] = 0; s[1] < FineBlocks.N; s[1]++) {
            for (s[2] = 0; s[2] < FineBlocks.N; s[2]++) {
                for (s[0] = 0; s[0] < FineBlocks.N; s[0]++) {
                    double lu = block[u] + s[u] * (double) FineBlocks.CUBE;
                    double lv = block[v] + s[v] * (double) FineBlocks.CUBE;
                    if (lu + FineBlocks.CUBE <= min[u] + EPSILON || lu >= max[u] - EPSILON
                            || lv + FineBlocks.CUBE <= min[v] + EPSILON || lv >= max[v] - EPSILON) {
                        continue;
                    }
                    double lo = block[axis] + s[axis] * (double) FineBlocks.CUBE;
                    double hi = lo + FineBlocks.CUBE;
                    if (ahead ? lo < max[axis] - EPSILON : hi > min[axis] + EPSILON) {
                        continue; // beside or behind the box, not ahead of it
                    }
                    int m = world.getCube(block[0], block[1], block[2], FineBlocks.sub(s[0], s[1], s[2]));
                    if (m != World.UNLOADED && VoxelType.isSolid(m)) {
                        best = ahead ? Math.min(best, lo) : Math.max(best, hi);
                    }
                }
            }
        }
        return best;
    }

    /** True if the chunks the body touches, plus one chunk below, are loaded. */
    private boolean surroundingsLoaded(World world) {
        int cx0 = Math.floorDiv((int) Math.floor(x - HALF_WIDTH - 1), Chunk.SIZE);
        int cx1 = Math.floorDiv((int) Math.floor(x + HALF_WIDTH + 1), Chunk.SIZE);
        int cy0 = Math.floorDiv((int) Math.floor(y - 2), Chunk.SIZE);
        int cy1 = Math.floorDiv((int) Math.floor(y + HEIGHT + 1), Chunk.SIZE);
        int cz0 = Math.floorDiv((int) Math.floor(z - HALF_WIDTH - 1), Chunk.SIZE);
        int cz1 = Math.floorDiv((int) Math.floor(z + HALF_WIDTH + 1), Chunk.SIZE);
        for (int cy = cy0; cy <= cy1; cy++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                for (int cx = cx0; cx <= cx1; cx++) {
                    if (world.getChunk(cx, cy, cz) == null) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** True if the body overlaps the given block cell. */
    public boolean intersectsBlock(int bx, int by, int bz) {
        return x + HALF_WIDTH > bx && x - HALF_WIDTH < bx + 1
                && y + HEIGHT > by && y < by + 1
                && z + HALF_WIDTH > bz && z - HALF_WIDTH < bz + 1;
    }
}
