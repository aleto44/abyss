package com.example.abyss.entity;

import com.badlogic.gdx.math.MathUtils;
import com.example.abyss.world.MovingGround;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;

/**
 * The player body: a {@link Body} steered by {@link PlayerInput}. Walking, it has weight like
 * everything else: gravity pulls it down, it jumps off the ground and walks up one-block steps.
 * Flying turns gravity off (Space and Ctrl move up and down); noclip flies through blocks too.
 * <p>
 * In water ({@link Swimming}) it floats with its head out, slowed by the water and carried by its
 * current: Space swims up, Ctrl dives, and the swell lifts and drops it. A waterfall's sheet
 * pushes it down. The breath's eruption ({@code world/air/Eruption}) blows it up the steam
 * columns it is caught in. Oceania's floating logs are ground that moves with the swell
 * ({@link #ground}): it stands on them and rides them ({@link Riding}), and is pushed out of
 * their sides.
 * <p>
 * Walking, the body also keeps a stride ({@link #stridePhase}) that advances with the ground it
 * covers: the camera bobs with it ({@link #bobUp}, {@link #bobSide}) and a third-person figure
 * swings its limbs with it. A hard landing dips the eyes and lets them spring back.
 */
public final class Player extends Body {

    public static final double HALF_WIDTH = 0.3;
    public static final double HEIGHT = 1.8;
    public static final double EYE_HEIGHT = 1.62;

    private static final float JUMP_VELOCITY = 8.6f;
    static final float WALK_SPEED = 4.6f;
    static final float SPRINT_SPEED = 7.2f;
    /** Flying speed at the start, and what it can be set to, in blocks per second. */
    public static final float FLY_SPEED = 14f;
    public static final float FLY_SPEED_MIN = 1f;
    public static final float FLY_SPEED_MAX = 3000f;
    /** The fastest flight of all, sprinting: as fast as the quickest layers were measured to load. */
    public static final float FLY_FASTEST = 5000f;
    /** Sprinting flies this much faster: 60 blocks per second from {@link #FLY_SPEED}, up to {@link #FLY_FASTEST}. */
    private static final float FLY_SPRINT = 60f / 14f;
    /** How quickly the velocity follows the steering in flight, per second. */
    static final float FLY_RESPONSE = 10f;
    /** One step up or down in flying speed. */
    private static final float FLY_SPEED_STEP = 1.25f;
    /** How fast somebody goes who goes softly, of a walk. */
    private static final float SOFT = 0.42f;
    private static final float SWIM_SPEED = 3.2f;
    private static final float SWIM_FAST_SPEED = 4.8f;
    private static final float SWIM_UP_SPEED = 4.5f;
    /** Speed a waterfall's sheet pushes down at. */
    private static final float FALL_PUSH = 9f;
    /** In the air for no longer than this, without having jumped, they are still walking: down a step. */
    private static final float STEPS_DOWN = 0.16f;
    /** How far the eyes drop between steps, and sway to each side, at walking speed. */
    private static final float BOB_HEIGHT = 0.06f;
    private static final float BOB_SWAY = 0.035f;
    /** How fast the bob fades in and out, per second. */
    private static final float BOB_EASE = 8f;
    /** Landing faster than this (blocks per second) dips the eyes. */
    private static final float LANDING_DIP_FROM = 5f;
    private static final float LANDING_DIP_PER_SPEED = 0.012f;
    private static final float LANDING_DIP_MAX = 0.35f;

    /** How fast the body turns the way it goes, per second. */
    private static final float TURN = 12f;

    /** The way they look, and seen from outside the camera behind them. Degrees; 0 looks along +X, 90 along +Z. */
    public float yaw;
    /** Degrees; positive looks up. */
    public float pitch;
    /** From the way they look to what they aim at, degrees: seen from outside, the camera isn't at their eyes ({@link CameraRig#aim}). */
    private float aimYaw;
    private float aimPitch;
    /** Seen from outside, the body turns the way it goes and stays as it stopped; through their own eyes it faces where they look. */
    private boolean turnsWithMoves;
    private float facing;
    private float prevFacing;
    /** Seconds it still turns to what they aim at instead. */
    private float facesAim;
    public boolean flying;
    private float flySpeed = FLY_SPEED;
    public boolean noclip;
    /** How hard they came down on something this tick, in blocks per second; 0 if they didn't. */
    public float landed;
    /** Whether they really climbed up something this tick: it takes breath. */
    public boolean climbing;
    /** Whether they really ran, and whether they go softly. */
    public boolean running;
    public boolean soft;
    /** The world's clock and wind, for the sea's waves and currents; null without them. */
    public Air air;
    /** Ground that moves on its own (Oceania's floating logs), to stand on and ride; null for none. */
    public MovingGround ground;
    private final Riding riding = new Riding();
    /** What the artifacts they have let them do; {@code play/Play} keeps it up to date. */
    public final Gifts gifts = new Gifts();
    /** Falling with sacs grown in, and gliding: how fast down, how fast on, and climbing, in blocks per second. */
    private static final float SACS_FALL = 6.5f;
    private static final float GLIDE_FALL = 2.6f;
    private static final float GLIDE_SPEED = 13.5f;
    private static final float CLIMB_SPEED = 3f;
    private static final float CLING_SPEED = 2.1f;
    /** The wind at the body, x, y, z. */
    private final float[] wind = new float[3];
    /** How much of the body is in water: 0 to 1. */
    public float submerged;
    private final Swimming.Water water = new Swimming.Water();
    private final float[] blast = new float[4];
    /** How fast the eruption's push takes hold of the body, per second, at full strength. */
    private static final float BLAST_GRIP = 3f;
    /** Radians, kept in [0, 2π): one cycle is two steps, left and right. */
    public float stridePhase;
    public float prevStridePhase;
    /** How much the stride shows: 0 standing or in the air, 1 walking, more sprinting. */
    public float strideAmount;
    public float prevStrideAmount;
    /** How fast it went in the last tick by itself, over whatever it stands on, in blocks a second. */
    public float wentX;
    public float wentZ;
    private double carriedX;
    private double carriedZ;
    private float airborne;

    public Player(double x, double y, double z) {
        super(HALF_WIDTH, HEIGHT, x, y, z);
    }

    public void tick(World world, PlayerInput input, float dt) {
        boolean collides = !noclip;
        prevFacing = facing;
        landed = 0;
        climbing = false;
        running = false;
        if (!beginTick(world, collides)) {
            return;
        }
        gifts.way = Gifts.Way.FOOT;
        if (gifts.streaming) {
            // As a swarm: through whatever is in the way.
            gifts.way = Gifts.Way.STREAM;
            vx = gifts.streamX;
            vy = gifts.streamY;
            vz = gifts.streamZ;
            move(world, dt, false, false);
            wentX = vx;
            wentZ = vz;
            face(input, dt);
            return;
        }
        boolean wasOnGround = onGround;
        // Moving ground is in the simulation's time, the same moment the water is read at.
        boolean rides = collides && !flying && ground != null && air != null;
        float seconds = air != null ? air.time() : 0f;
        if (rides) {
            riding.carry(world, this, ground, seconds, dt);
        } else {
            riding.clear();
        }
        carriedX = x;
        carriedZ = z;
        boolean feelsWater = collides && !flying;
        boolean wet = feelsWater && Swimming.find(world, air, x, y, z, HEIGHT, water);
        submerged = wet ? Swimming.submersion(water.surface, y, HEIGHT) : 0f;
        if (submerged > 0.25f) {
            swim(input, dt);
        } else {
            applyInput(input, dt);
            if (!flying && !noclip) {
                takeHold(world, input, dt);
            }
        }
        if (feelsWater && water.falling) {
            vy = Math.min(vy, -FALL_PUSH);
        }
        if (collides && air != null && !gifts.anchored && air.push((float) x, (float) (y + HEIGHT * 0.5), (float) z, blast)) {
            // The eruption's blast: steam boiling up carries the body with it.
            float grip = 1f - (float) Math.exp(-dt * BLAST_GRIP * blast[3]);
            vx += (blast[0] - vx) * grip;
            vz += (blast[2] - vz) * grip;
            if (blast[1] > vy) {
                vy += (blast[1] - vy) * grip;
                onGround = false;
            }
        }
        if (collides) {
            brakeBeforeUnloaded(world);
        }
        move(world, dt, collides, !flying);
        if (rides) {
            riding.settle(world, this, ground, seconds, dt, wasOnGround);
        }
        stride(dt, wasOnGround);
        face(input, dt);
    }

    /** Turns the body to the way it goes. Standing still it stays as it is, even with its face to the camera. */
    private void face(PlayerInput input, float dt) {
        if (!turnsWithMoves) {
            return;
        }
        facesAim = Math.max(0, facesAim - dt);
        float to;
        if (facesAim > 0) {
            to = aimYaw();
        } else if (gifts.way == Gifts.Way.STREAM) {
            to = MathUtils.atan2(gifts.streamZ, gifts.streamX) * MathUtils.radiansToDegrees;
        } else if (gifts.way == Gifts.Way.GLIDE) {
            to = yaw; // it steers with the look
        } else if (gifts.way == Gifts.Way.CLING) {
            if (gifts.wallX == 0 && gifts.wallZ == 0) {
                return; // from a branch overhead
            }
            to = MathUtils.atan2(gifts.wallZ, gifts.wallX) * MathUtils.radiansToDegrees;
        } else if (input.forward != 0 || input.strafe != 0) {
            to = yaw + MathUtils.atan2(input.strafe, input.forward) * MathUtils.radiansToDegrees;
        } else {
            return;
        }
        facing += shortWay(to - facing) * (1f - (float) Math.exp(-dt * TURN));
    }

    /** The same turn the short way round: from -180 to 180 degrees. */
    private static float shortWay(float degrees) {
        return degrees - 360f * Math.round(degrees / 360f);
    }

    /** Which way the body faces between the last tick and this one, in degrees like {@link #yaw}. */
    public float facing(float alpha) {
        return turnsWithMoves ? MathUtils.lerp(prevFacing, facing, alpha) : yaw;
    }

    /** Whether the body turns the way it goes, as it does seen from outside, or faces where they look. */
    public void setTurnsWithMoves(boolean on) {
        if (on && !turnsWithMoves) {
            facing = prevFacing = yaw;
            facesAim = 0;
        }
        turnsWithMoves = on;
    }

    /** Whether they are seen from outside. */
    public boolean seen() {
        return turnsWithMoves;
    }

    /** The body turns to what they aim at for so long, whichever way it goes: for what they do with their hands. */
    public void faceAim(float seconds) {
        facesAim = Math.max(facesAim, seconds);
    }

    /** What they aim at is this way from the eyes. */
    public void aimAt(float dx, float dy, float dz) {
        aimYaw = shortWay(MathUtils.atan2(dz, dx) * MathUtils.radiansToDegrees - yaw);
        aimPitch = (float) Math.toDegrees(Math.asin(MathUtils.clamp(dy, -1, 1))) - pitch;
    }

    /** They aim where they look: through their own eyes. */
    public void aimAhead() {
        aimYaw = aimPitch = 0;
    }

    /** The way from the eyes to what they aim at, in degrees like {@link #yaw}. */
    public float aimYaw() {
        return yaw + aimYaw;
    }

    /** The same, up and down, like {@link #pitch}. */
    public float aimPitch() {
        return pitch + aimPitch;
    }

    /** Turns all of them at once, look and body, by so many degrees. */
    public void turn(float degrees) {
        yaw += degrees;
        facing += degrees;
        prevFacing += degrees;
    }

    /** Whether it stands on moving ground (a floating log). */
    public boolean riding() {
        return riding.riding();
    }

    @Override
    public void teleport(double nx, double ny, double nz) {
        super.teleport(nx, ny, nz);
        if (riding != null) { // null while the constructor runs
            riding.clear();
        }
    }

    /** Advances the stride by the ground covered, and dips the eyes after a hard landing. */
    private void stride(float dt, boolean wasOnGround) {
        prevStridePhase = stridePhase;
        prevStrideAmount = strideAmount;
        airborne = onGround ? 0 : airborne + dt;
        boolean steps = onGround || airborne < STEPS_DOWN && vy < 2 && gifts.way == Gifts.Way.FOOT;
        boolean walking = steps && !flying && !noclip && submerged < 0.5f;
        // What carries it takes no steps.
        double dx = x - carriedX;
        double dz = z - carriedZ;
        wentX = (float) (dx / dt);
        wentZ = (float) (dz / dt);
        float covered = (float) Math.sqrt(dx * dx + dz * dz);
        float target = walking ? Math.min(1.5f, covered / dt / WALK_SPEED) : 0f;
        strideAmount += (target - strideAmount) * (1f - (float) Math.exp(-dt * BOB_EASE));
        if (walking) {
            stridePhase += covered * MathUtils.PI2 / strideLength(1);
            if (stridePhase >= MathUtils.PI2) {
                stridePhase -= MathUtils.PI2;
                prevStridePhase -= MathUtils.PI2;
            }
        }
        if (onGround && !wasOnGround && !flying && !noclip) {
            landed = lastImpactSpeed;
        }
        if (onGround && !wasOnGround && lastImpactSpeed > LANDING_DIP_FROM) {
            stepOffset -= Math.min(LANDING_DIP_MAX, (lastImpactSpeed - LANDING_DIP_FROM) * LANDING_DIP_PER_SPEED);
        }
    }

    /** Stride phase between the last tick and this one. */
    public float stridePhase(float alpha) {
        return MathUtils.lerp(prevStridePhase, stridePhase, alpha);
    }

    /** How far a whole stride takes it as it goes now, two steps, in blocks. */
    public float strideLength(float alpha) {
        return Stride.length(strideAmount(alpha) * WALK_SPEED);
    }

    /** How fast the ground under it rises, in blocks a second. */
    public float groundVy() {
        return riding.groundVy();
    }

    /** Stride amount between the last tick and this one. */
    public float strideAmount(float alpha) {
        return MathUtils.lerp(prevStrideAmount, strideAmount, alpha);
    }

    /**
     * Head bob, up (always 0 or below): highest over each planted foot, lowest as the weight
     * passes from one foot to the other.
     */
    public float bobUp(float alpha) {
        float c = MathUtils.cos(stridePhase(alpha));
        return -BOB_HEIGHT * strideAmount(alpha) * c * c;
    }

    /** Head bob, sideways (to the right of the view): over the left foot, then the right. */
    public float bobSide(float alpha) {
        return BOB_SWAY * strideAmount(alpha) * MathUtils.sin(stridePhase(alpha));
    }

    /**
     * Switches between flying and walking (a double tap of Space). Walking means gravity and
     * collision both apply, so it turns noclip off too.
     */
    public void toggleFlying() {
        boolean fly = !(flying || noclip);
        flying = fly;
        if (!fly) {
            noclip = false;
        }
    }

    /** Flying speed without sprinting, in blocks per second. */
    public float flySpeed() {
        return flySpeed;
    }

    /** Sets the flying speed, kept within {@link #FLY_SPEED_MIN} and {@link #FLY_SPEED_MAX}. */
    public void setFlySpeed(float speed) {
        flySpeed = MathUtils.clamp(speed, FLY_SPEED_MIN, FLY_SPEED_MAX);
    }

    /** Flies a quarter faster per step, or slower for negative steps. */
    public void stepFlySpeed(int steps) {
        setFlySpeed(flySpeed * (float) Math.pow(FLY_SPEED_STEP, steps));
    }

    /** Swimming: steered in the water, carried by its current, floating with the head out. */
    private void swim(PlayerInput input, float dt) {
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
        running = input.sprint && gifts.runs && length > 0;
        float speed = (running ? SWIM_FAST_SPEED : SWIM_SPEED) * gifts.pace;
        float blend = 1f - (float) Math.exp(-dt * 4f);
        vx += (moveX * speed + water.cx * submerged - vx) * blend;
        vz += (moveZ * speed + water.cz * submerged - vz) * blend;
        if (input.jump != input.descend) {
            // A stroke up or down beats floating.
            float target = input.jump ? SWIM_UP_SPEED : -SWIM_UP_SPEED;
            vy += (target - vy) * blend;
        } else {
            vy = Swimming.vertical(vy, submerged, dt);
        }
        // Out of the water at the edge: a kick up onto the bank.
        if (input.jump && onGround && submerged < 0.6f) {
            vy = riding.groundVy() + JUMP_VELOCITY * 0.8f;
            onGround = false;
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
            float speed = input.sprint ? Math.min(flySpeed * FLY_SPRINT, FLY_FASTEST) : flySpeed;
            float targetY = (input.jump ? speed : 0) - (input.descend ? speed : 0);
            steerTo(moveX * speed, targetY, moveZ * speed, dt);
            float blend = 1f - (float) Math.exp(-dt * FLY_RESPONSE);
            vx += (moveX * speed - vx) * blend;
            vz += (moveZ * speed - vz) * blend;
            vy += (targetY - vy) * blend;
            return;
        }
        steers = false;
        soft = input.descend && onGround;
        running = input.sprint && gifts.runs && length > 0 && !soft;
        float speed = (running ? SPRINT_SPEED : soft ? WALK_SPEED * SOFT : WALK_SPEED) * gifts.pace;
        float responsiveness = !onGround ? 3f : length > 0 ? 20f / (1 + gifts.stiff) : 20f;
        float blend = 1f - (float) Math.exp(-dt * responsiveness);
        vx += (moveX * speed - vx) * blend;
        vz += (moveZ * speed - vz) * blend;
        fall(dt);
        if (input.jump && onGround && gifts.leap > 0) {
            vy = riding.groundVy() + JUMP_VELOCITY * gifts.leap; // off a rising log, higher
            onGround = false;
        }
    }

    /** Climbs, clings, glides or floats, if they have what it takes and there is something to do it on. */
    private void takeHold(World world, PlayerInput input, float dt) {
        float yawRad = yaw * MathUtils.degreesToRadians;
        float fx = MathUtils.cos(yawRad);
        float fz = MathUtils.sin(yawRad);
        if (gifts.climbs != null && gifts.climbs.at(x, y + HEIGHT * 0.5, z, gifts.rope)) {
            double[] rope = gifts.rope;
            // With no arm to climb with, one can still hang on and slide down.
            boolean up = input.jump && gifts.climb > 0 && !gifts.breathless;
            boolean moves = up || input.descend || rope[4] > 0;
            if (moves || !onGround) {
                gifts.way = Gifts.Way.CLIMB;
                climbing = up && rope[4] == 0;
                vy = (float) rope[4] + (up ? CLIMB_SPEED * gifts.climb : 0) - (input.descend ? CLIMB_SPEED * 2.2f : 0);
                if (rope[4] == 0 && y + HEIGHT * 0.5 > rope[2]) {
                    vy = Math.min(vy, up ? JUMP_VELOCITY * 0.62f : 0); // off the top, onto the edge
                }
                // Near it, unless they push off.
                float hold = input.forward == 0 && input.strafe == 0 ? 6 : 1.2f;
                vx = vx * 0.5f + (float) (rope[0] - x) * hold * 0.5f + (fx * input.forward - fz * input.strafe) * 0.8f;
                vz = vz * 0.5f + (float) (rope[1] - z) * hold * 0.5f + (fz * input.forward + fx * input.strafe) * 0.8f;
                onGround = false;
                return;
            }
        }
        if (onGround || !input.jump) {
            floating(dt);
            return;
        }
        if (gifts.climb > 0 && (gifts.grip > 0 && gifts.holds(world, this, false) || gifts.roots > 0 && gifts.holds(world, this, true))) {
            gifts.way = Gifts.Way.CLING;
            climbing = input.forward > 0 && !gifts.breathless;
            float strong = Math.max(gifts.grip, gifts.roots);
            float up = (gifts.breathless ? Math.min(0, input.forward) : input.forward) * gifts.climb * CLING_SPEED * (0.4f + 0.6f * strong) * (pitch < -35 ? -1 : 1);
            vy = input.descend ? -CLING_SPEED * 1.6f : up;
            float side = input.strafe * CLING_SPEED * 0.8f;
            vx = -fz * side + gifts.wallX * 0.6f;
            vz = fx * side + gifts.wallZ * 0.6f;
            return;
        }
        if (gifts.membrane > 0 && vy < 0) {
            gifts.way = Gifts.Way.GLIDE;
            float m = gifts.membrane;
            float fall = GLIDE_FALL + (1 - m) * 9 - (gifts.sacs > 0 ? 1 : 0);
            // Nose down is faster both ways.
            float dive = MathUtils.clamp(-pitch / 60f, -0.5f, 1);
            breeze();
            float down = -fall * (1 + dive * 1.6f) + wind[1] * m;
            vy += (down - vy) * (1 - (float) Math.exp(-dt * 5));
            float fast = GLIDE_SPEED * (0.55f + 0.45f * m) * (1 + dive * 0.7f);
            float blend = 1 - (float) Math.exp(-dt * 1.6f);
            vx += (fx * fast + wind[0] * m - vx) * blend;
            vz += (fz * fast + wind[2] * m - vz) * blend;
            return;
        }
        floating(dt);
    }

    /** Sacs that hold a body up: slower down, and hanging still where the air rises. */
    private void floating(float dt) {
        if (gifts.sacs <= 0 || onGround || vy >= 0) {
            return;
        }
        breeze();
        float s = gifts.sacs;
        float down = -(SACS_FALL + (1 - s) * 24) + (s >= 1 ? Math.max(0, wind[1]) * 2.2f : 0);
        if (vy < down) {
            gifts.way = Gifts.Way.FLOAT;
            vy += (down - vy) * (1 - (float) Math.exp(-dt * 6));
        }
    }

    private void breeze() {
        wind[0] = wind[1] = wind[2] = 0;
        if (air != null) {
            air.wind((float) x, (float) (y + HEIGHT * 0.5), (float) z, wind);
        }
    }
}
