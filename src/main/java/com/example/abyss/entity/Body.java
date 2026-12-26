package com.example.abyss.entity;

import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

/**
 * Something with weight: an axis-aligned box moved by a fixed-rate tick, pulled down by gravity
 * and stopped by the world. Position is the centre of the box's bottom, in doubles so collision
 * stays exact far from the origin. The {@link Player} is one; so is each model put in the world.
 * <p>
 * Movement is resolved one axis at a time (Y, then X, then Z), clipping against every solid
 * block, and every solid cube of a {@code FINE} block, the box would sweep through. A body that
 * {@linkplain #move steps} and walks into a one-block step is lifted onto it, so slopes and ramps
 * can be walked up without jumping; {@link #stepOffset} smooths the lift for a camera. Unloaded
 * chunks count as solid, and a body does not move at all while the chunks around it are still
 * loading, so nothing falls out of the world while terrain streams in.
 */
public class Body {

    public static final float GRAVITY = 30f;
    public static final float TERMINAL_VELOCITY = 70f;
    /** Below this speed, in blocks per second, missing chunks just stop a body. */
    private static final double BRAKE_FROM = 20;
    /**
     * How far ahead a fast body looks for missing chunks, in seconds of travel. Longer brakes more gently but also more
     * often for nothing: in a turn, how far off the expected way is grows with the square of it.
     */
    private static final double BRAKE_SECONDS = 0.07;
    /** How quickly the turning follows the direction, per second: soon enough for a turn, too slow for a twitch. */
    private static final double TURN_RESPONSE = 12;
    /** Longest move along one axis at a time, in blocks; less than the path loaded beside a fast player is wide. */
    private static final float LONGEST_MOVE = 3f;
    /** Highest step a stepping body walks up without jumping. */
    static final double STEP_HEIGHT = 1.0;
    static final double EPSILON = 1e-5;
    /** How fast the camera catches up with a step, per second. */
    private static final float STEP_SMOOTHING = 14f;
    /** How fast a body that isn't walking stops sliding once it lands, per second. */
    private static final float GROUND_FRICTION = 12f;

    public final double halfWidth;
    /** How tall it is now: somebody who crouches is less so. */
    public double height;

    public double x;
    public double y;
    public double z;
    public double prevX;
    public double prevY;
    public double prevZ;
    public float vx;
    public float vy;
    public float vz;
    /** Whether it steers somewhere, the velocity that would be, and how that turns: an axis as long as the radians per second. */
    boolean steers;
    double aimX;
    double aimY;
    double aimZ;
    double turnX;
    double turnY;
    double turnZ;
    private double lastDirX;
    private double lastDirY;
    private double lastDirZ;
    private final Course course = new Course();
    private final Course lastFree = new Course();
    public boolean onGround;
    public boolean waitingForChunks;
    /** Speed of the last landing, for fall damage later. */
    public float lastImpactSpeed;
    /** How fast it ran into something this tick that wasn't the ground: a ceiling, a wall. */
    float struck;
    /**
     * Added to the eye height: negative just after stepping up, easing back to 0, so the
     * camera glides up a step instead of jumping.
     */
    public float stepOffset;
    public float prevStepOffset;

    public Body(double halfWidth, double height, double x, double y, double z) {
        this.halfWidth = halfWidth;
        this.height = height;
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

    /** One tick of a body nothing steers: it falls, and slides to a stop on the ground. */
    public void tick(World world, float dt) {
        if (!beginTick(world, true)) {
            return;
        }
        fall(dt);
        if (onGround) {
            float keep = (float) Math.exp(-dt * GROUND_FRICTION);
            vx *= keep;
            vz *= keep;
        }
        move(world, dt, true, false);
    }

    /** Position between the last tick and this one, for drawing: {@code alpha} 0 is the last. */
    public double lerpX(float alpha) {
        return prevX + (x - prevX) * alpha;
    }

    public double lerpY(float alpha) {
        return prevY + (y - prevY) * alpha;
    }

    public double lerpZ(float alpha) {
        return prevZ + (z - prevZ) * alpha;
    }

    /**
     * Starts a tick: remembers where the body was, and returns false (it must not move) while
     * a colliding body's surrounding chunks are missing.
     */
    protected final boolean beginTick(World world, boolean collides) {
        prevX = x;
        prevY = y;
        prevZ = z;
        prevStepOffset = stepOffset;
        waitingForChunks = collides && !surroundingsLoaded(world, x, y, z);
        return !waitingForChunks;
    }

    /**
     * Slows a fast body down before it reaches chunks that aren't loaded, so it glides up to them
     * and speeds up again as they arrive instead of stopping dead.
     */
    protected final void brakeBeforeUnloaded(World world) {
        double speed = Math.sqrt((double) vx * vx + (double) vy * vy + (double) vz * vz);
        if (speed <= BRAKE_FROM) {
            return;
        }
        double free = 0;
        double step = Chunk.SIZE / 4.0;
        course.from(this);
        for (double ahead = 0; ahead < BRAKE_SECONDS; ) {
            lastFree.from(course);
            double seconds = step / Math.max(BRAKE_FROM, course.speed());
            course.advance(seconds);
            if (!surroundingsLoaded(world, course.x, course.y, course.z)) {
                if (step > 0.5) { // closer to the edge, in smaller steps
                    course.from(lastFree);
                    step = 0.5;
                    continue;
                }
                float slow = (float) Math.min(1, Math.max(BRAKE_FROM, free / BRAKE_SECONDS) / speed);
                vx *= slow;
                vy *= slow;
                vz *= slow;
                return;
            }
            free += step;
            ahead += seconds;
        }
    }

    /** Takes note of the velocity a body is steering to, and how that turns, for {@link Course}. Once per tick. */
    protected final void steerTo(float toX, float toY, float toZ, float dt) {
        aimX = toX;
        aimY = toY;
        aimZ = toZ;
        double speed = Math.sqrt(aimX * aimX + aimY * aimY + aimZ * aimZ);
        if (speed <= BRAKE_FROM) {
            steers = false;
            turnX = turnY = turnZ = 0;
            return;
        }
        double dirX = aimX / speed;
        double dirY = aimY / speed;
        double dirZ = aimZ / speed;
        if (steers) {
            double blend = 1 - Math.exp(-dt * TURN_RESPONSE);
            turnX += ((lastDirY * dirZ - lastDirZ * dirY) / dt - turnX) * blend;
            turnY += ((lastDirZ * dirX - lastDirX * dirZ) / dt - turnY) * blend;
            turnZ += ((lastDirX * dirY - lastDirY * dirX) / dt - turnZ) * blend;
        }
        steers = true;
        lastDirX = dirX;
        lastDirY = dirY;
        lastDirZ = dirZ;
    }

    /** Gravity for one tick, down to terminal velocity. */
    protected final void fall(float dt) {
        vy = Math.max(vy - GRAVITY * dt, -TERMINAL_VELOCITY);
    }

    /**
     * How fast something goes up after a moment in air that goes up at {@code wind} itself: what falls at {@code falls} in still air comes to go up by so much less than the
     * wind. Drag grows with the square of how fast the air goes past, and is as strong as gravity at {@code falls}.
     */
    static float blown(float vy, float wind, float falls, float dt) {
        float past = wind - vy;
        float rate = past > 0 ? GRAVITY * (past + falls) / (falls * falls) : GRAVITY * (falls * falls + past * past) / (falls * falls * (falls - past));
        return vy + (past - falls) * (1 - (float) Math.exp(-rate * dt));
    }

    /**
     * Moves the body by its velocity for one tick. Without {@code collides} it passes through
     * everything; with {@code steps} it walks up one-block steps while on the ground. The axes go one
     * after another, so a fast move is made in short parts: a slanting one stays close to its straight line.
     */
    protected final void move(World world, float dt, boolean collides, boolean steps) {
        float farthest = Math.max(Math.abs(vx), Math.max(Math.abs(vy), Math.abs(vz))) * dt;
        struck = 0;
        int parts = collides ? Math.max(1, (int) Math.ceil(farthest / LONGEST_MOVE)) : 1;
        boolean landed = false;
        for (int i = 0; i < parts; i++) {
            movePart(world, dt / parts, collides, steps);
            landed |= onGround;
        }
        onGround = landed && vy <= 0;
    }

    private void movePart(World world, float dt, boolean collides, boolean steps) {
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
            } else {
                struck = Math.max(struck, vy);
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
        if (blocked && onGround && steps) {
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
            struck = Math.max(struck, Math.abs(vx));
            vx = 0;
        }
        if (Math.abs(movedZ - dz) > EPSILON) {
            struck = Math.max(struck, Math.abs(vz));
            vz = 0;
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
        double[] min = {x - halfWidth, y, z - halfWidth};
        double[] max = {x + halfWidth, y + height, z + halfWidth};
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

    /**
     * True if the box from (minX, minY, minZ) to (maxX, maxY, maxZ) overlaps a solid block, a
     * solid cube of a {@code FINE} block, or an unloaded chunk. Touching a face is not overlapping.
     */
    public static boolean overlapsSolid(World world, double minX, double minY, double minZ,
                                        double maxX, double maxY, double maxZ) {
        int x0 = (int) Math.floor(minX + EPSILON);
        int x1 = (int) Math.floor(maxX - EPSILON);
        int y0 = (int) Math.floor(minY + EPSILON);
        int y1 = (int) Math.floor(maxY - EPSILON);
        int z0 = (int) Math.floor(minZ + EPSILON);
        int z1 = (int) Math.floor(maxZ - EPSILON);
        for (int by = y0; by <= y1; by++) {
            for (int bz = z0; bz <= z1; bz++) {
                for (int bx = x0; bx <= x1; bx++) {
                    int id = world.getBlock(bx, by, bz);
                    if (id == World.UNLOADED || VoxelType.isSolid(id)) {
                        return true;
                    }
                    if (id == VoxelType.FINE.ordinal()
                            && fineOverlaps(world, bx, by, bz, minX, minY, minZ, maxX, maxY, maxZ)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** As {@link #overlapsSolid}, for the cubes of the fine block at (bx, by, bz). */
    private static boolean fineOverlaps(World world, int bx, int by, int bz, double minX, double minY, double minZ,
                                        double maxX, double maxY, double maxZ) {
        double c = FineBlocks.CUBE;
        for (int sy = 0; sy < FineBlocks.N; sy++) {
            double ly = by + sy * c;
            if (ly + c <= minY + EPSILON || ly >= maxY - EPSILON) {
                continue;
            }
            for (int sz = 0; sz < FineBlocks.N; sz++) {
                double lz = bz + sz * c;
                if (lz + c <= minZ + EPSILON || lz >= maxZ - EPSILON) {
                    continue;
                }
                for (int sx = 0; sx < FineBlocks.N; sx++) {
                    double lx = bx + sx * c;
                    if (lx + c <= minX + EPSILON || lx >= maxX - EPSILON) {
                        continue;
                    }
                    int m = world.getCube(bx, by, bz, FineBlocks.sub(sx, sy, sz));
                    if (m != World.UNLOADED && VoxelType.isSolid(m)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** True if the chunks the body would touch at (x, y, z), and just below, are loaded. */
    private boolean surroundingsLoaded(World world, double x, double y, double z) {
        int cx0 = Math.floorDiv((int) Math.floor(x - halfWidth - 1), Chunk.SIZE);
        int cx1 = Math.floorDiv((int) Math.floor(x + halfWidth + 1), Chunk.SIZE);
        int cy0 = Math.floorDiv((int) Math.floor(y - 2), Chunk.SIZE);
        int cy1 = Math.floorDiv((int) Math.floor(y + height + 1), Chunk.SIZE);
        int cz0 = Math.floorDiv((int) Math.floor(z - halfWidth - 1), Chunk.SIZE);
        int cz1 = Math.floorDiv((int) Math.floor(z + halfWidth + 1), Chunk.SIZE);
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
        return x + halfWidth > bx && x - halfWidth < bx + 1
                && y + height > by && y < by + 1
                && z + halfWidth > bz && z - halfWidth < bz + 1;
    }
}
