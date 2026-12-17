package com.example.abyss.entity;

import com.badlogic.gdx.math.MathUtils;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;

/**
 * The player body: an axis-aligned box moved by a fixed-rate tick. Position is the centre
 * of the feet, in doubles so collision stays exact far from the origin.
 * <p>
 * Movement is resolved one axis at a time (Y, then X, then Z), clipping against every
 * solid block the box would sweep through. Walking into a one-block step lifts the body onto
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

    /** Returns how far the box can move along one axis (0 = x, 1 = y, 2 = z) before hitting a block. */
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
        if (delta > 0) {
            int from = (int) Math.floor(max[axis] - EPSILON) + 1;
            int to = (int) Math.floor(max[axis] + delta);
            for (int a = from; a <= to; a++) {
                if (anySolidInLayer(world, block, axis, a, u, uFrom, uTo, v, vFrom, vTo)) {
                    return Math.min(delta, a - max[axis]);
                }
            }
            return delta;
        }
        int from = (int) Math.floor(min[axis] + EPSILON) - 1;
        int to = (int) Math.floor(min[axis] + delta);
        for (int a = from; a >= to; a--) {
            if (anySolidInLayer(world, block, axis, a, u, uFrom, uTo, v, vFrom, vTo)) {
                return Math.max(delta, (a + 1) - min[axis]);
            }
        }
        return delta;
    }

    private static boolean anySolidInLayer(World world, int[] block, int axis, int a,
                                           int u, int uFrom, int uTo, int v, int vFrom, int vTo) {
        block[axis] = a;
        for (int bu = uFrom; bu <= uTo; bu++) {
            block[u] = bu;
            for (int bv = vFrom; bv <= vTo; bv++) {
                block[v] = bv;
                if (world.isSolidOrUnloaded(block[0], block[1], block[2])) {
                    return true;
                }
            }
        }
        return false;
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
