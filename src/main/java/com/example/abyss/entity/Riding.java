package com.example.abyss.entity;

import com.example.abyss.world.MovingGround;
import com.example.abyss.world.World;

import java.util.Objects;

/**
 * How a body stands on ground that moves on its own ({@link MovingGround}, Oceania's floating
 * logs), done the way character controllers do it ("based movement"):
 * <ol>
 *   <li>The body remembers what it stands on. Before it moves ({@link #carry}), the ground's
 *       own speed under its feet, worked out from where that spot is now and was a tick ago,
 *       becomes the body's speed at rest. So gravity never builds up while standing, and the
 *       body moves with the log in the same tick instead of being dragged after it a tick late.</li>
 *   <li>The body moves as usual: walking, jumping (a jump adds to the ground's speed,
 *       {@link #groundVy}), the world's blocks.</li>
 *   <li>After it moves ({@link #settle}), it stands on the highest top under its whole
 *       footprint. It steps up onto a top within {@link #STEP_UP}, sticks to one dropping away
 *       by up to {@link #SNAP_DOWN} while it stands, and lands on one it fell through during the
 *       tick, so no fall is fast enough to pass through. Then it is pushed out of any log it
 *       overlaps and doesn't stand on: out of the side, or down from under it.</li>
 *   <li>Walking off or jumping keeps the ground's speed, so leaving a rising log throws the
 *       body up, as it should.</li>
 * </ol>
 * The ground and the clock are the simulation's ({@code Air.time}), advanced in fixed ticks, and
 * the logs are drawn at the same in-between moment as the body, so feet stay on the drawn
 * wood at any frame rate.
 */
public final class Riding {

    /** A top this far above the feet is stepped up onto. */
    static final double STEP_UP = 0.6;
    /** A top dropping away this far under the feet in a tick is followed down, while standing. */
    static final double SNAP_DOWN = 0.6;
    /** Steps up larger than this ease the eyes up, as {@link Body#move} does for blocks. */
    private static final double SMOOTH_FROM = 0.05;
    /** No ground moves faster than this; the clock starting over must not fling anyone. */
    private static final float MAX_GROUND_SPEED = 20f;
    /** Rising faster than the ground by this much is leaving it (a jump, a push, buoyancy). */
    private static final float LEAVING = 0.01f;

    private Object piece;
    private float groundVy;
    private final MovingGround.Contact contact = new MovingGround.Contact();
    private final double[] push = new double[3];
    private final double[] way = new double[2];
    /** The level speed of the ground last stood on: kept in the air, until the body lands. */
    private double driftX;
    private double driftZ;

    /** Whether the body stands on moving ground. */
    public boolean riding() {
        return piece != null;
    }

    /** What it stands on, or null. */
    public Object piece() {
        return piece;
    }

    /** The upward speed of the ground under the body: 0 off moving ground. */
    public float groundVy() {
        return groundVy;
    }

    /** Lets go: after a teleport, or while flying. */
    public void clear() {
        letGo();
        driftX = 0;
        driftZ = 0;
    }

    private void letGo() {
        piece = null;
        groundVy = 0f;
    }

    /** Before the body moves: what it stands on carries it, at that spot's speed. */
    public void carry(World world, Body body, MovingGround ground, float seconds, float dt) {
        if (piece == null) {
            groundVy = 0f;
            if (body.onGround) {
                driftX = 0;
                driftZ = 0;
            }
            shift(world, body, driftX * dt, driftZ * dt);
            return;
        }
        double before = ground.top(piece, body.x, body.z, body.halfWidth, seconds - dt);
        way[0] = 0;
        way[1] = 0;
        if (seconds >= dt) {
            ground.carried(piece, body.x, body.z, seconds - dt, seconds, way);
        }
        double now = ground.top(piece, body.x + way[0], body.z + way[1], body.halfWidth, seconds);
        if (Double.isNaN(now) || Double.isNaN(before) || Math.hypot(way[0], way[1]) > MAX_GROUND_SPEED * dt) {
            clear();
            return;
        }
        driftX = way[0] / dt;
        driftZ = way[1] / dt;
        shift(world, body, way[0], way[1]);
        if (seconds >= dt) {
            groundVy = clampSpeed((float) ((now - before) / dt));
        }
        body.vy = groundVy;
    }

    /** Moves the body level, unless something is in the way. */
    private void shift(World world, Body body, double dx, double dz) {
        double hw = body.halfWidth;
        double nx = body.x + dx;
        double nz = body.z + dz;
        // A little off the floor: it may be on its way up or down.
        if ((dx != 0 || dz != 0) && !Body.overlapsSolid(world, nx - hw, body.y + 0.3, nz - hw, nx + hw, body.y + body.height, nz + hw)) {
            body.x = nx;
            body.z = nz;
        } else if (dx != 0 || dz != 0) {
            driftX = 0;
            driftZ = 0;
        }
    }

    /**
     * After the body moves: stands it on moving ground, or lets go, then pushes it out of the
     * ground's other pieces. {@code wasOnGround} is whether it stood on anything before this tick.
     */
    public void settle(World world, Body body, MovingGround ground, float seconds, float dt, boolean wasOnGround) {
        boolean onBlocks = body.onGround;
        double hw = body.halfWidth;
        // Sticking down only while riding and not held up by blocks; otherwise only a top the
        // feet reached or passed this tick.
        double minTop = body.y - (piece != null && !onBlocks ? SNAP_DOWN : Body.EPSILON);
        double maxTop = Math.max(body.y, body.prevY) + STEP_UP;
        Object stood = null;
        if (body.vy - groundVy <= LEAVING
                && ground.floor(body.x, body.z, hw, minTop, maxTop, seconds, contact)
                && !Body.overlapsSolid(world, body.x - hw, contact.top, body.z - hw,
                        body.x + hw, contact.top + body.height, body.z + hw)) {
            double top = contact.top;
            float vy = Objects.equals(contact.piece, piece) ? groundVy : speedAt(ground, contact.piece, body, top, seconds, dt);
            if (!wasOnGround) {
                body.lastImpactSpeed = Math.max(0f, vy - body.vy);
            }
            double rise = top - body.y;
            if (wasOnGround && rise > SMOOTH_FROM) {
                body.stepOffset -= (float) rise;
                body.prevStepOffset -= (float) rise;
                body.prevY += rise;
            }
            body.y = top;
            body.vy = vy;
            body.onGround = true;
            piece = contact.piece;
            groundVy = vy;
            stood = piece;
        } else {
            letGo();
        }
        if (ground.pushOut(body.x, body.y, body.z, hw, body.height, stood, seconds, push)) {
            double nx = body.x + push[0];
            double ny = body.y + push[1];
            double nz = body.z + push[2];
            if (!Body.overlapsSolid(world, nx - hw, ny, nz - hw, nx + hw, ny + body.height, nz + hw)) {
                body.x = nx;
                body.y = ny;
                body.z = nz;
                double length = Math.sqrt(push[0] * push[0] + push[1] * push[1] + push[2] * push[2]);
                double ux = push[0] / length;
                double uy = push[1] / length;
                double uz = push[2] / length;
                double into = body.vx * ux + body.vy * uy + body.vz * uz;
                if (into < 0) {
                    body.vx -= (float) (into * ux);
                    body.vy -= (float) (into * uy);
                    body.vz -= (float) (into * uz);
                }
            }
        }
    }

    /** The upward speed of a piece at the body's spot, from its top now and a tick ago. */
    private float speedAt(MovingGround ground, Object piece, Body body, double top, float seconds, float dt) {
        if (seconds < dt) {
            return 0f;
        }
        // Where the spot now underfoot was.
        ground.carried(piece, body.x, body.z, seconds, seconds - dt, way);
        double before = ground.top(piece, body.x + way[0], body.z + way[1], body.halfWidth, seconds - dt);
        return Double.isNaN(before) ? 0f : clampSpeed((float) ((top - before) / dt));
    }

    private static float clampSpeed(float v) {
        return Math.max(-MAX_GROUND_SPEED, Math.min(MAX_GROUND_SPEED, v));
    }
}
