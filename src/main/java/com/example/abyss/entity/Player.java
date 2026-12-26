package com.example.abyss.entity;

import com.badlogic.gdx.math.MathUtils;
import com.example.abyss.world.MovingGround;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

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
 * Ctrl on the ground crouches ({@link #low}): lower, slower and hardly heard, and it stays down for as long as there is no room
 * to stand up in. {@link PlayerInput#roll} throws it into a roll the way it goes ({@link #rolling}): nothing that is swung,
 * thrown or snapped at it touches it for the first part of that ({@link #untouchable}).
 * <p>
 * Walking, the body also keeps a stride ({@link #stridePhase}) that advances with the ground it
 * covers: the camera bobs with it ({@link #bobUp}, {@link #bobSide}) and a third-person figure
 * swings its limbs with it. A hard landing dips the eyes and lets them spring back.
 */
public final class Player extends Body {

    public static final double HALF_WIDTH = 0.3;
    public static final double HEIGHT = 1.8;
    public static final double EYE_HEIGHT = 1.62;
    /** The same, crouched or rolled up: it goes under what is five quarter blocks up. */
    public static final double LOW_HEIGHT = 1.2;
    static final double LOW_EYES = 1.04;
    /** How fast they go down and get up again, per second. */
    private static final float LOWERS = 15f;
    /** Further down than this they go softly, whether they want to or not: under a low roof. */
    private static final float STOOPS = 0.4f;

    /** How long a roll takes, and from when to when in it nothing touches them, in seconds. */
    static final float ROLL = 0.62f;
    static final float SAFE_FROM = 0.03f;
    static final float SAFE_TO = 0.36f;
    /** How fast it carries them until it is half over, and what is left of that at its end. */
    private static final float ROLL_SPEED = 8.4f;
    private static final float ROLL_ENDS = 0.4f;
    /** How much slower it is in iron. It takes longer as well, and keeps less off. */
    private static final float HEAVY_ROLLS = 0.42f;
    /** Another begun sooner than this after the last is one more in a row. The third of those is a stumble, slower and shorter, that keeps nothing off. */
    static final float ROLL_REST = 0.9f;
    static final int ROLLS = 3;
    static final float STUMBLE = 0.85f;
    private static final float STUMBLES = 0.5f;
    /** The first of the two taps is a hop: so long after it they can still turn it into a roll, and come down at least this fast. */
    private static final float HOP = 0.4f;
    private static final float HOP_ENDS = 3f;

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
    /** With so much of what holds them up lost all their strokes don't keep them from going down, so fast. */
    private static final float SINKS = 0.4f;
    private static final float STILL_SINKS = -0.7f;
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
    /** How far down they are, 0 standing to 1 crouched. */
    private float low;
    private float prevLow;
    /** Whether they are in a roll, how many seconds, which way, and whether it is only a stumble. */
    private boolean rolling;
    private boolean stumbles;
    private float rolled;
    private float prevRolled;
    private float rollX;
    private float rollZ;
    /** Whether they threw themselves into one this tick: it takes breath, and is heard. */
    public boolean tumbled;
    /** How many in a row, and how long since the last ended, and since they jumped. */
    private int rolls;
    private float sinceRoll = 99;
    private float sinceJump = 99;
    /** Space is still down from the tap that made them roll: it is no jump. */
    private boolean spent;
    /** The world's clock and wind, for the sea's waves and currents; null without them. */
    public Air air;
    /** Ground that moves on its own (Oceania's floating logs), to stand on and ride; null for none. */
    public MovingGround ground;
    private final Riding riding = new Riding();
    private final Anchor anchor = new Anchor();
    /** What the artifacts they have let them do; {@code play/Play} keeps it up to date. */
    public final Gifts gifts = new Gifts();
    /** Falling with sacs grown in, and climbing, in blocks per second. */
    private static final float SACS_FALL = 6.5f;
    /** How much of what they weigh is left to a wing by sacs that hold them up. */
    private static final float SACS_LIFT = 0.4f;
    private final Wings wings = new Wings();
    /** How fast they were before anything else had a hand in it this tick: a wing goes on from there. */
    private final double[] flight = new double[3];
    /** Whether they glided in the last tick, and whether they came down out of it so fast that they skid. */
    private boolean soared;
    private boolean skids;
    /** What a wing that is all grown in takes off a landing, or off what they fly into, in blocks a second: anybody throws it open at the last moment. Half of it from the start. */
    static final float FLARES = 14;
    /** How soon it is spread for that, and how soon it no longer helps whoever folds it, per second. */
    private static final float SPREADS = 2.5f;
    private static final float FOLDS = 1.5f;
    /** How far it is spread, 0 to 1. */
    private float spread;
    /** Slower than this nobody skids, and how soon it stops them, per second. */
    private static final float SKIDS = 8;
    private static final float SKID_STOPS = 2.6f;
    /** Going up they only spread it when they are faster than they can run: a jump is a jump. */
    private static final float SOARS = 9;
    private static final float CLIMB_SPEED = 3f;
    private static final float CLING_SPEED = 2.1f;
    /** How fast they come over the top of what they climbed, onto it. */
    private static final float HEAVE = 1.8f;
    /** How far out of the water an edge can be, and how far over their feet, to be pulled up onto. */
    private static final double PULLS_OVER = 0.7;
    private static final double PULLS = 2.1;
    private boolean pulling;
    /** The edge at the top of a rope that they get up onto. */
    private final Ledge ledge = new Ledge();
    /** How high over their feet the hands are that climb: not over the end of a rope. */
    private static final double GRASPS = 1.75;
    /** Seconds until springs are pressed all the way together, and up to where that is only a jump like anybody's. */
    static final float COILS = 0.75f;
    private static final float TAP = 0.16f;
    /** Running head first: how fast, and how far round they can still turn, radians a second. */
    static final float RAMS = 11.5f;
    private static final float RAM_TURNS = 1.1f;
    /** On a line: how hard they can swing themselves, blocks a second squared, and up to how fast. */
    private static final float PUMPS = 9;
    private static final float SWINGS = 19;
    /** Falling faster than this no hand holds on to an edge; and with ground nearer than this below none tries to. */
    private static final float TEARS_OFF = 26;
    private static final double DEEP = 5;
    /** How high the edge is that a hand of theirs holds, or NaN; and seconds since they let go of one, and for which they still pull themselves over one. */
    private double edge = Double.NaN;
    private float sinceEdge = 99;
    private float hoists;
    /** From this wind up or down on, blocks a second, what it does to them is more than nothing. */
    private static final float FELT = 3;
    /** Much heavier in iron: how much faster they fall. */
    private static final float IRON_FALLS = 0.17f;
    /** How hard the wind snatches at what is spread out in it, at most, in blocks a second squared. */
    private static final float SNATCH = 90;
    /** Silk gives: so much is left of how hard they come into a net. */
    private static final float NET_GIVES = 0.3f;
    /** Seconds for which it was still the wind or a blast that threw them where they go. */
    private static final float THROWS = 1.5f;
    private float sinceBlown = 99;
    /** Whether they are in the air because they jumped, and nothing has had hold of them since. */
    private boolean leapt;
    /** The wind at the body, x, y, z. */
    private final float[] wind = new float[3];
    /** What the rock about them leaves of a wind from below, looked for once a tick. */
    private final Lee lee = new Lee();
    /** How hard the breath rushes round an edge, of how hard it blows in the middle of the Throat; and how much faster than they fall it takes anybody up there, at most. */
    private static final float RUSH = 1.3f;
    private static final float LIFTS_BY = 9;
    /** How much of the body is in water: 0 to 1. */
    public float submerged;
    /** Whether they swim up, of their own will. */
    public boolean strokes;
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
    /** Whether they try to get anywhere, whatever comes of it. */
    public boolean tries;
    /** Which way aside they want to go: 1 to their right, -1 to their left; what holds them they twist against with that. */
    public float twists;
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
        soft = false;
        tumbled = false;
        prevLow = low;
        prevRolled = rolled;
        if (!beginTick(world, collides)) {
            return;
        }
        spent &= input.jump;
        gifts.sprang = 0;
        sinceEdge += dt;
        tries = input.forward != 0 || input.strafe != 0 || input.jump;
        twists = Math.signum(input.strafe);
        sinceRoll += dt;
        sinceJump += dt;
        sinceBlown += dt;
        leapt &= !onGround && sinceBlown > 0.1f;
        soared = gifts.way == Gifts.Way.GLIDE;
        spread = MathUtils.clamp(spread + (soared ? SPREADS : -FOLDS) * dt, 0, 1);
        gifts.way = Gifts.Way.FOOT;
        shelter(world, collides && !flying);
        boolean fast = gifts.anchored && !flying && !noclip && !gifts.streaming && !gifts.stone;
        anchor.begins(this, fast);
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
        boolean held = !flying && !noclip && gifts.grips != null && gifts.grips.at(x, y + HEIGHT * 0.5, z, gifts.rope);
        boolean swims = submerged > 0.25f && !held;
        strokes = swims && input.jump && !spent;
        boolean free = flying || noclip;
        gifts.stone &= !free;
        gifts.thrown &= !onGround && !swims && !free;
        if (swims || free || gifts.stone) {
            rolling = false;
        } else if (input.roll) {
            roll(input);
        }
        if (swims || free || gifts.stone || rolling || !input.jump && !onGround) {
            gifts.coil = 0;
        }
        if (swims || free || gifts.stone || !gifts.catches) {
            edge = Double.NaN;
        }
        if (swims || free || gifts.stone || rolling || gifts.anchored || gifts.climb <= 0) {
            ledge.ends();
        }
        if (gifts.tied) {
            hangsOn(input, swims || free || gifts.stone || rolling || gifts.anchored);
        }
        if (gifts.stone) {
            lies(world, dt);
        } else if (pullsOut(world, input, swims)) {
            pulling = true;
        } else if (swims) {
            swim(input, dt);
        } else if (rolling) {
            tumble(dt);
        } else if (ledge.on() && climbsOver(input, dt)) {
            onGround = false;
        } else if (!Double.isNaN(edge)) {
            hangs(world, input, dt);
        } else if (gifts.rams > 0 && !free) {
            rams(dt);
        } else if (gifts.line && !onGround && !free) {
            swings(world, input, dt);
        } else {
            flight[0] = vx;
            flight[1] = vy;
            flight[2] = vz;
            applyInput(input, dt);
            if (!free) {
                takeHold(world, input, dt);
                if (gifts.umbrella && !gifts.anchored && (gifts.way == Gifts.Way.FOOT || gifts.way == Gifts.Way.FLOAT)) {
                    drifts(input, dt);
                }
            }
        }
        if (gifts.line && !free) {
            tether(dt);
        }
        if (hoists > 0) {
            hoists -= dt;
            vx += gifts.wallX * 14 * dt;
            vz += gifts.wallZ * 14 * dt;
        }
        // Anywhere but on their feet Ctrl is down, and not crouching.
        crouch(world, rolling || gifts.stone || input.descend && !swims && !flying && !noclip && gifts.way == Gifts.Way.FOOT, collides, dt);
        if (feelsWater && water.falling && !fast && !held) {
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
                sinceBlown = blast[1] * blast[3] > 8 ? 0 : sinceBlown;
            }
        }
        boolean hung = anchor.hangs();
        if (anchor.holds(world, this, fast, !onGround && !swims && !rolling && Double.isNaN(edge) && gifts.way != Gifts.Way.CLING && (gifts.way != Gifts.Way.CLIMB || gifts.rope[4] > 0))) {
            if (!hung) {
                landed = (float) Math.sqrt(vx * vx + vy * vy + vz * vz); // to stop is to land
            }
            vx = vy = vz = 0;
            gifts.way = Gifts.Way.HELD;
        }
        if (collides) {
            brakeBeforeUnloaded(world);
        }
        move(world, dt, collides, !flying && !gifts.stone);
        anchor.ends(this, fast);
        if (rides) {
            riding.settle(world, this, ground, seconds, dt, wasOnGround);
        }
        stride(world, dt, wasOnGround);
        face(input, dt);
    }

    /** Goes down, or gets up again as far as there is room. */
    private void crouch(World world, boolean down, boolean collides, float dt) {
        float to = down || gifts.crawls && onGround ? 1 : 0.75f * gifts.coil;
        float next = low + (to - low) * (1f - (float) Math.exp(-dt * LOWERS));
        if (Math.abs(to - next) < 0.01f) {
            next = to;
        }
        double tall = HEIGHT - next * (HEIGHT - LOW_HEIGHT);
        if (next < low && collides && overlapsSolid(world, x - halfWidth, y + height, z - halfWidth, x + halfWidth, y + tall, z + halfWidth)) {
            return;
        }
        low = next;
        height = tall;
    }

    /** Throws them into a roll the way they are steering, or facing if they aren't: off the ground, or out of the hop they have just made. */
    private void roll(PlayerInput input) {
        if (rolling || gifts.leap <= 0 || !onGround && sinceJump > HOP) {
            return;
        }
        rolls = sinceRoll < ROLL_REST ? rolls + 1 : 1;
        stumbles = rolls >= ROLLS || gifts.breathless;
        if (stumbles) {
            rolls = 0;
        }
        rolling = true;
        tumbled = true;
        spent = true;
        rolled = prevRolled = 0;
        double way = Math.toRadians(facing(1));
        if (input.forward != 0 || input.strafe != 0) {
            way = Math.toRadians(yaw) + Math.atan2(input.strafe, input.forward);
        }
        rollX = (float) Math.cos(way);
        rollZ = (float) Math.sin(way);
        if (!onGround) {
            vy = Math.min(vy, -HOP_ENDS);
        }
    }

    /** One tick of a roll: they go where it takes them, and over an edge too. */
    private void tumble(float dt) {
        steers = false;
        rolled += dt;
        float through = rolled / rollLasts();
        float speed = ROLL_SPEED * MathUtils.lerp(1, ROLL_ENDS, MathUtils.clamp(through * 2 - 1, 0, 1)) * (stumbles ? STUMBLES : 1) * (1 - HEAVY_ROLLS * gifts.heavy) * gifts.pace;
        float blend = 1f - (float) Math.exp(-dt * 25);
        vx += (rollX * speed - vx) * blend;
        vz += (rollZ * speed - vz) * blend;
        drops(dt);
        if (through >= 1) {
            rolling = false;
            sinceRoll = 0;
        }
    }

    private float rollLasts() {
        return (stumbles ? STUMBLE : ROLL) * (1 + 0.25f * gifts.heavy);
    }

    // ------------------------------------------------------------------ what has grown into them

    /** How fast they come to fall in still air, as they are now: iron makes them heavier, sacs hold them up. */
    private float falls() {
        float w = gifts.weight;
        float most = (w < 1 ? 6 + (TERMINAL_VELOCITY - 6) * w * w : TERMINAL_VELOCITY * (float) Math.sqrt(w)) * (1 + IRON_FALLS * gifts.heavy);
        return gifts.sacs > 0 ? Math.min(most, SACS_FALL + (1 - gifts.sacs) * 24) : most;
    }

    /** What the breath makes of what holds or climbs: times as fast up as in still air. */
    private float lifted() {
        breeze();
        float k = wind[1] / TERMINAL_VELOCITY;
        return gifts.anchored ? 1 : MathUtils.clamp(1 + k * Math.abs(k), 0.4f, 1.9f);
    }

    /**
     * Gravity, by what they weigh now, and the wind: one rule for whoever is in it. It drags at them as the air drags at whoever falls, and who falls more slowly than it blows goes up.
     */
    private void drops(float dt) {
        breeze();
        float falls = falls();
        float up = wind[1] < 0 ? wind[1] : Math.max(wind[1], rush(falls));
        if (Math.abs(up) < FELT || gifts.anchored || gifts.umbrella) {
            sinks(dt);
            return;
        }
        // A little wind only takes something off a fall, and in still air they fall as ever.
        float k = MathUtils.clamp((Math.abs(up) - FELT) / Math.max(4, 0.35f * falls - FELT), 0, 1);
        float to = blown(vy, up, falls, dt);
        to = MathUtils.clamp(to, vy - SNATCH * dt, vy + SNATCH * dt);
        sinks(dt);
        vy += (to - vy) * k;
        if (k >= 1) {
            sinceBlown = 0;
            if (vy > 0 && up > falls) {
                onGround = false;
                gifts.way = gifts.sacs > 0 ? Gifts.Way.FLOAT : gifts.way;
            }
        }
    }

    private void sinks(float dt) {
        float w = gifts.weight;
        if (w == 1) {
            fall(dt);
            return;
        }
        float least = w < 1 ? -(6 + (TERMINAL_VELOCITY - 6) * w * w) : -TERMINAL_VELOCITY;
        float to = Math.max(vy - GRAVITY * w * dt, least);
        vy = vy < least ? Math.min(vy + GRAVITY * dt, least) : to;
    }

    /** Whether it was their own legs that sent them up where they are. */
    public boolean leapt() {
        return leapt;
    }

    /** How fast springs throw them that are pressed so far together, 0 to 1: up to a tap a jump like anybody's. */
    private float springs(float coil) {
        float high = (float) Math.sqrt(2 * GRAVITY * gifts.springs);
        return coil <= TAP ? JUMP_VELOCITY : MathUtils.lerp(JUMP_VELOCITY, Math.max(JUMP_VELOCITY, high), (coil - TAP) / (1 - TAP));
    }

    /** A boulder: it lies where it lies, but where the ground goes down under it, it rolls, and faster and faster. */
    private void lies(World world, float dt) {
        steers = false;
        fall(dt);
        if (submerged > 0.25f) {
            vy = Math.max(vy, -7);
            float drag = (float) Math.exp(-dt * 2.5f);
            vx *= drag;
            vz *= drag;
        }
        double fast = Math.hypot(vx, vz);
        if (onGround) {
            double east = rise(world, 0.7, 0) - rise(world, -0.7, 0);
            double south = rise(world, 0, 0.7) - rise(world, 0, -0.7);
            double steep = Math.hypot(east, south) / 1.4;
            boolean rolls = steep > (fast > 1 ? 0.15 : 0.5);
            if (rolls) {
                vx -= (float) (east / 1.4 * GRAVITY * 0.42 * dt);
                vz -= (float) (south / 1.4 * GRAVITY * 0.42 * dt);
            }
            float drag = (float) Math.exp(-dt * (rolls ? 0.25 : fast > 1 ? 1.1 : 6));
            vx *= drag;
            vz *= drag;
            fast = Math.hypot(vx, vz);
            if (fast > 21) {
                vx *= (float) (21 / fast);
                vz *= (float) (21 / fast);
            }
        }
        gifts.turned += (float) (fast * dt / 0.68);
    }

    /** How high the ground is beside them against their feet, in blocks: no more than one up, and two down. */
    private double rise(World world, double dx, double dz) {
        for (double up = 1; up > -2; up -= 0.25) {
            if (overlapsSolid(world, x + dx - 0.1, y + up - 0.25, z + dz - 0.1, x + dx + 0.1, y + up - 0.02, z + dz + 0.1)) {
                return up;
            }
        }
        return -2;
    }

    /** Head down and on: whatever is there had better not be. They hardly turn. */
    private void rams(float dt) {
        steers = false;
        running = true;
        gifts.rams -= dt;
        float off = shortWay(yaw - MathUtils.atan2(gifts.ramZ, gifts.ramX) * MathUtils.radiansToDegrees) * MathUtils.degreesToRadians;
        float a = MathUtils.atan2(gifts.ramZ, gifts.ramX) + MathUtils.clamp(off, -RAM_TURNS * dt, RAM_TURNS * dt);
        gifts.ramX = MathUtils.cos(a);
        gifts.ramZ = MathUtils.sin(a);
        float blend = 1f - (float) Math.exp(-dt * 9);
        vx += (gifts.ramX * RAMS * gifts.pace - vx) * blend;
        vz += (gifts.ramZ * RAMS * gifts.pace - vz) * blend;
        drops(dt);
    }

    /** On a line, off the ground: they swing on it, pump with their legs the way they steer, reel themselves in with a jump and let out line with Ctrl. */
    private void swings(World world, PlayerInput input, float dt) {
        steers = false;
        gifts.way = Gifts.Way.SWING;
        boolean up = input.jump && !spent && gifts.climb > 0 && !(gifts.tied && gifts.breathless);
        if (gifts.tied && up && gifts.lineLong < 1.1 && ledge.begins(world, this, gifts.lineY, gifts.tiedX, gifts.tiedZ, yaw)) {
            gifts.line = false;
            climbsOver(input, dt);
            return;
        }
        drops(dt);
        float yawRad = yaw * MathUtils.degreesToRadians;
        float mx = MathUtils.cos(yawRad) * input.forward - MathUtils.sin(yawRad) * input.strafe;
        float mz = MathUtils.sin(yawRad) * input.forward + MathUtils.cos(yawRad) * input.strafe;
        float n = Math.max(1, (float) Math.hypot(mx, mz));
        mx /= n;
        mz /= n;
        if (vx * mx + vz * mz < SWINGS) {
            vx += mx * PUMPS * dt;
            vz += mz * PUMPS * dt;
        }
        float drag = (float) Math.exp(-dt * (mx == 0 && mz == 0 ? 0.35f : 0.05f));
        vx *= drag;
        vz *= drag;
        climbing = gifts.tied && up;
        if (gifts.tied && up) {
            gifts.lineLong = Math.max(0.12, gifts.lineLong - CLIMB_SPEED * gifts.climb * lifted() * dt);
        } else if (up) {
            gifts.lineLong = Math.max(0.6, gifts.lineLong - gifts.reels * gifts.climb * dt);
            if (gifts.lineLong < 2.4 && input.forward > 0) {
                double top = gifts.edge(world, this, 1.2, 2.9);
                if (!Double.isNaN(top)) {
                    hoist(top); // it ends at an edge: over they go
                }
            }
        }
        if (input.descend) {
            gifts.lineLong = Math.min(gifts.lineMost, gifts.lineLong + (gifts.tied ? CLIMB_SPEED * 2.2 : gifts.reels * 1.3) * dt);
        }
        gifts.thrown = true;
    }

    /** With a rope in their hands that holds up there: off the ground they hang on it as soon as it is tight, or they pull themselves up on it. */
    private void hangsOn(PlayerInput input, boolean busy) {
        if (busy || onGround || ledge.on() || hoists > 0) {
            gifts.line = false;
            return;
        }
        if (gifts.line) {
            return;
        }
        double dx = gifts.lineX - x;
        double dy = gifts.lineY - y - HEIGHT * 0.86;
        double dz = gifts.lineZ - z;
        double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (far > gifts.lineLong - 0.15 || input.jump && !spent && dy > 0.4) {
            gifts.line = true;
            gifts.lineLong = Math.min(gifts.lineLong, far);
        }
    }

    /** The line lets them go no further than it is long, and draws them in as it gets shorter. */
    private void tether(float dt) {
        double dx = gifts.lineX - x;
        double dy = gifts.lineY - y - HEIGHT * 0.86;
        double dz = gifts.lineZ - z;
        double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (far <= gifts.lineLong || far < 0.05) {
            return;
        }
        dx /= far;
        dy /= far;
        dz /= far;
        double in = vx * dx + vy * dy + vz * dz;
        double wants = Math.min(14, (far - gifts.lineLong) * 10);
        if (in < wants) {
            vx += (float) (dx * (wants - in));
            vy += (float) (dy * (wants - in));
            vz += (float) (dz * (wants - in));
            if (vy > 0.5f) {
                onGround = false;
            }
        }
    }

    /** They hang from an edge by a hand that caught it: up with a jump, down with Ctrl or by going away from it. */
    private void hangs(World world, PlayerInput input, float dt) {
        steers = false;
        gifts.way = Gifts.Way.HANG;
        float yawRad = yaw * MathUtils.degreesToRadians;
        float mx = MathUtils.cos(yawRad) * input.forward - MathUtils.sin(yawRad) * input.strafe;
        float mz = MathUtils.sin(yawRad) * input.forward + MathUtils.cos(yawRad) * input.strafe;
        double at = gifts.edge(world, this, 1.5, 2.6);
        if (Double.isNaN(at) || input.descend || mx * gifts.wallX + mz * gifts.wallZ < -0.6f || onGround) {
            edge = Double.NaN;
            sinceEdge = 0;
            return;
        }
        edge = at;
        if (input.jump && !spent) {
            hoist(at);
            return;
        }
        vx = gifts.wallX * 0.4f;
        vz = gifts.wallZ * 0.4f;
        vy = (float) ((edge - Gifts.HANDS - y) * 12);
    }

    /** Over an edge that is so high, by their arms. */
    private void hoist(double top) {
        vy = (float) Math.sqrt(2 * GRAVITY * gifts.weight * Math.max(0.5, top - y + 0.35));
        hoists = 0.75f;
        gifts.line = false;
        gifts.thrown = false;
        edge = Double.NaN;
        sinceEdge = 0;
        spent = true;
        onGround = false;
    }

    /** A hand that is free catches the edge they fall past, if it is deep below it. */
    private boolean catches(World world, PlayerInput input) {
        if (!gifts.catches || input.descend || vy > -3.5f || vy < -TEARS_OFF || sinceEdge < 1) {
            return false;
        }
        double at = gifts.edge(world, this, 1.5, 2.6);
        if (Double.isNaN(at) || overlapsSolid(world, x - 0.3, y - DEEP, z - 0.3, x + 0.3, y, z + 0.3)) {
            return false;
        }
        edge = at;
        gifts.way = Gifts.Way.HANG;
        vx = vz = 0;
        vy *= 0.2f;
        return true;
    }

    /** Whether they are in a roll, and so can do nothing else. */
    public boolean rolling() {
        return rolling;
    }

    /** Whether the roll they are in is one too many. */
    public boolean stumbling() {
        return rolling && stumbles;
    }

    /** How far through a roll they are between the last tick and this one, 0 to 1; -1 when they aren't in one. */
    public float rolled(float alpha) {
        return rolling ? MathUtils.lerp(prevRolled, rolled, alpha) / rollLasts() : -1;
    }

    /**
     * Whether whatever is swung, thrown or snapped at them misses: they are in the first part of a roll. It is no help against heat, a
     * blast, falling rock or a fall.
     */
    public boolean untouchable() {
        return rolling && !stumbles && rolled >= SAFE_FROM && rolled <= SAFE_TO * (1 - 0.35f * gifts.heavy);
    }

    /** How far down they are between the last tick and this one, 0 standing to 1 crouched or rolled up. */
    public float low(float alpha) {
        return MathUtils.lerp(prevLow, low, alpha);
    }

    /** How high their eyes are over their feet between the last tick and this one. */
    public double eyes(float alpha) {
        return EYE_HEIGHT - low(alpha) * (EYE_HEIGHT - LOW_EYES);
    }

    /** How high their eyes are over their feet now. */
    public double eyes() {
        return eyes(1);
    }

    /** Turns the body to the way it goes. Standing still it stays as it is, even with its face to the camera. */
    private void face(PlayerInput input, float dt) {
        if (!turnsWithMoves) {
            return;
        }
        facesAim = Math.max(0, facesAim - dt);
        float to;
        if (rolling) {
            to = MathUtils.atan2(rollZ, rollX) * MathUtils.radiansToDegrees;
            facing += shortWay(to - facing) * (1f - (float) Math.exp(-dt * TURN * 2));
            return;
        }
        if (facesAim > 0) {
            to = aimYaw();
        } else if (gifts.way == Gifts.Way.STREAM) {
            to = MathUtils.atan2(gifts.streamZ, gifts.streamX) * MathUtils.radiansToDegrees;
        } else if (gifts.way == Gifts.Way.GLIDE) {
            to = (float) Math.toDegrees(wings.heading); // the look steers it, and it comes round after that
        } else if (gifts.way == Gifts.Way.SWING) {
            if (!gifts.tied && vx * vx + vz * vz < 4) {
                return;
            }
            to = gifts.tied ? yaw : MathUtils.atan2(vz, vx) * MathUtils.radiansToDegrees;
        } else if (gifts.stone) {
            return;
        } else if (gifts.way == Gifts.Way.CLIMB && (gifts.rope[5] != 0 || gifts.rope[6] != 0)) {
            to = (float) Math.toDegrees(Math.atan2(gifts.rope[6], gifts.rope[5]));
        } else if (gifts.way == Gifts.Way.CLING || gifts.way == Gifts.Way.HANG || gifts.way == Gifts.Way.OVER) {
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
            rolling = false;
            edge = Double.NaN;
            hoists = 0;
            gifts.line = gifts.stone = gifts.thrown = false;
            gifts.rams = gifts.coil = 0;
        }
    }

    /** Whether what they came against so high is a net and nothing harder. */
    private boolean netted(World world, double at) {
        boolean silk = false;
        for (double dx = -halfWidth; dx < halfWidth + 0.1; dx += 0.15) {
            for (double dz = -halfWidth; dz < halfWidth + 0.1; dz += 0.15) {
                int bx = (int) Math.floor(x + dx);
                int by = (int) Math.floor(at);
                int bz = (int) Math.floor(z + dz);
                int id = world.getBlock(bx, by, bz);
                if (id == VoxelType.FINE.ordinal()) {
                    id = world.getCube(bx, by, bz, FineBlocks.sub((int) ((x + dx - bx) * 4), (int) ((at - by) * 4), (int) ((z + dz - bz) * 4)));
                }
                if (id == VoxelType.SILK.ordinal()) {
                    silk = true;
                } else if (id > 0 && VoxelType.isSolid(id)) {
                    return false;
                }
            }
        }
        return silk;
    }

    /** Advances the stride by the ground covered, and dips the eyes after a hard landing. */
    private void stride(World world, float dt, boolean wasOnGround) {
        prevStridePhase = stridePhase;
        prevStrideAmount = strideAmount;
        airborne = onGround ? 0 : airborne + dt;
        boolean steps = onGround || airborne < STEPS_DOWN && vy < 2 && gifts.way == Gifts.Way.FOOT;
        boolean walking = steps && !flying && !noclip && !rolling && !gifts.stone && (submerged < 0.5f || gifts.sinks > 0);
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
        if (soared && onGround) {
            skids = true;
            spent = true; // what held the wing open is no jump
        }
        if (onGround && !wasOnGround && !flying && !noclip) {
            lastImpactSpeed = flared(lastImpactSpeed);
            landed = lastImpactSpeed * (netted(world, y - 0.12) ? NET_GIVES : 1);
        } else if ((sinceBlown < THROWS || soared) && struck > 0 && !onGround && !flying && !noclip && gifts.way != Gifts.Way.CLIMB && gifts.way != Gifts.Way.CLING) {
            // Thrown against the roof or the wall by the wind or a blast, or flown into it: rock is as hard there as it is below.
            landed = flared(struck) * (netted(world, y + height + 0.12) ? NET_GIVES : 1);
        }
        if (onGround && !wasOnGround && lastImpactSpeed > LANDING_DIP_FROM) {
            stepOffset -= Math.min(LANDING_DIP_MAX, (lastImpactSpeed - LANDING_DIP_FROM) * LANDING_DIP_PER_SPEED);
        }
    }

    /** What is left of how hard they come against something, if they have a wing to brake with. */
    private float flared(float speed) {
        return gifts.membrane <= 0 ? speed : Math.max(0, speed - FLARES * (0.5f + 0.5f * gifts.membrane) * spread);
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
     * Switches between flying and walking ({@code /fly}). Walking means gravity and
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
        float speed = (running ? SWIM_FAST_SPEED : SWIM_SPEED) * gifts.pace * (1 - 0.5f * gifts.sinks) * (1 - 0.32f * gifts.drags);
        float blend = 1f - (float) Math.exp(-dt * 4f);
        float along = gifts.anchored ? 0 : submerged;
        // Whoever floats goes as fast as the water a giant drags along: that is how it takes them with it.
        float dragged = gifts.anchored ? 0 : Math.min(1, submerged / Swimming.FLOATS_AT);
        float wells = water.wash[1] * dragged;
        vx += (moveX * speed + water.cx * along + water.wash[0] * dragged - vx) * blend;
        vz += (moveZ * speed + water.cz * along + water.wash[2] * dragged - vz) * blend;
        boolean up = input.jump && !spent;
        if (up != input.descend) {
            // A stroke up or down beats floating.
            float target = up ? MathUtils.lerp(SWIM_UP_SPEED * (1 - 0.45f * gifts.drags), STILL_SINKS, Math.min(1, gifts.sinks / SINKS)) : -SWIM_UP_SPEED;
            vy += (target + wells - vy) * blend;
        } else if (gifts.anchored) {
            vy -= vy * blend;
        } else {
            // The water slows them to its own speed, not to a stop.
            vy = wells + Swimming.vertical(vy - wells, submerged, 1 - Math.max(gifts.sinks, 0.3f * gifts.drags), dt);
        }
        // Out of the water at the edge: a kick up onto the bank.
        // Who sinks walks on the bottom, and gets off it no higher than onto the next ledge.
        if (up && onGround && (submerged < 0.6f || gifts.sinks > 0)) {
            vy = riding.groundVy() + JUMP_VELOCITY * (submerged < 0.6f ? 0.8f : 0.72f);
            onGround = false;
        }
    }

    /**
     * Out of water too deep to stand in, at an edge about level with it: held onto and pushing off, they pull themselves up onto it. An edge further up is a wall like any
     * other.
     *
     * @return whether they are at it: then nothing else moves them
     */
    private boolean pullsOut(World world, PlayerInput input, boolean swims) {
        boolean was = pulling;
        pulling = false;
        if (!swims && !was || !input.jump || spent || input.forward <= 0 || gifts.climb <= 0 || onGround || flying || noclip) {
            return false;
        }
        float yawRad = yaw * MathUtils.degreesToRadians;
        double ox = MathUtils.cos(yawRad) * 0.4;
        double oz = MathUtils.sin(yawRad) * 0.4;
        double up = 0.05;
        while (up < PULLS && overlapsSolid(world, x + ox - halfWidth, y + up, z + oz - halfWidth, x + ox + halfWidth, y + up + height, z + oz + halfWidth)) {
            up += 0.125;
        }
        if (up < 0.1 || up >= PULLS || swims && y + up > water.surface + PULLS_OVER || overlapsSolid(world, x - halfWidth, y + up, z - halfWidth, x + halfWidth, y + up + height, z + halfWidth)) {
            return false;
        }
        climbing = true;
        vx = (float) ox * HEAVE / 0.4f;
        vz = (float) oz * HEAVE / 0.4f;
        vy = CLING_SPEED * gifts.climb;
        return true;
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
        soft = onGround && (input.descend || low > STOOPS && gifts.coil <= 0);
        running = input.sprint && gifts.runs && length > 0 && !soft;
        float speed = (running ? SPRINT_SPEED : soft ? WALK_SPEED * SOFT : WALK_SPEED) * gifts.pace;
        skids &= onGround && vx * vx + vz * vz > SKIDS * SKIDS;
        float responsiveness = skids ? SKID_STOPS : !onGround ? gifts.thrown ? length > 0 ? 0.9f : 0.12f : 3f : length > 0 ? 20f / (1 + gifts.stiff) : 20f;
        float blend = 1f - (float) Math.exp(-dt * responsiveness);
        vx += (moveX * speed - vx) * blend;
        vz += (moveZ * speed - vz) * blend;
        drops(dt);
        // The breath carries them, or holds them down.
        float lifts = gifts.leap * (gifts.weight < 1 ? 1 + 0.45f * (1 - gifts.weight) : 1 - 0.35f * Math.min(1, gifts.weight - 1));
        boolean jumps = input.jump && !spent && onGround && gifts.leap > 0;
        if (gifts.springs > 0 && !gifts.line) {
            // What is a spring is pressed first, and let go.
            if (jumps) {
                gifts.coil = Math.min(1, gifts.coil + dt / COILS);
            } else if (gifts.coil > 0 && onGround) {
                vy = riding.groundVy() + springs(gifts.coil) * lifts;
                gifts.sprang = gifts.coil > TAP ? gifts.coil : 0;
                if (gifts.sprang > 0 && length > 0) {
                    vx += moveX * 5 * gifts.sprang;
                    vz += moveZ * 5 * gifts.sprang;
                    gifts.thrown = true;
                }
                gifts.coil = 0;
                onGround = false;
                leapt = true;
                sinceJump = 0;
            }
        } else if (jumps) {
            vy = riding.groundVy() + JUMP_VELOCITY * lifts; // off a rising log, higher
            onGround = false;
            leapt = true;
            sinceJump = 0;
        }
    }

    /** Up over the edge at the top of what they climbed. Down, or a step back from it, and they hang there again. */
    private boolean climbsOver(PlayerInput input, float dt) {
        float yawRad = yaw * MathUtils.degreesToRadians;
        float mx = MathUtils.cos(yawRad) * input.forward - MathUtils.sin(yawRad) * input.strafe;
        float mz = MathUtils.sin(yawRad) * input.forward + MathUtils.cos(yawRad) * input.strafe;
        boolean turns = mx * ledge.wx + mz * ledge.wz < -0.6f && !input.jump;
        if (input.descend || turns || !ledge.tick(this, dt, gifts.climb)) {
            ledge.ends();
            return false;
        }
        steers = false;
        gifts.way = Gifts.Way.OVER;
        gifts.wallX = ledge.wx;
        gifts.wallZ = ledge.wz;
        gifts.thrown = false;
        climbing = ledge.through() < 0.8f;
        spent = true; // it is no jump, once they stand there
        if (!ledge.on()) {
            vx = ledge.wx * 1.2f;
            vz = ledge.wz * 1.2f;
            vy = 0;
        }
        return true;
    }

    /** How far through getting up over an edge they are, 0 to 1. */
    public float over() {
        return ledge.through();
    }

    /** How high over their feet that edge is, so high as they are shown, and how far before their middle, in blocks. */
    public float edgeUp(double shownY) {
        return (float) (ledge.top - shownY);
    }

    public float edgeAhead(double shownX, double shownZ) {
        return (float) ((ledge.edgeX() - shownX) * ledge.wx + (ledge.edgeZ() - shownZ) * ledge.wz);
    }

    /** Climbs, clings, glides or floats, if they have what it takes and there is something to do it on. */
    private void takeHold(World world, PlayerInput input, float dt) {
        float yawRad = yaw * MathUtils.degreesToRadians;
        float fx = MathUtils.cos(yawRad);
        float fz = MathUtils.sin(yawRad);
        if (gifts.climbs != null && gifts.climbs.at(x, y + HEIGHT * 0.5, z, gifts.rope)) {
            double[] rope = gifts.rope;
            // With no arm to climb with, one can still hang on and slide down.
            boolean up = input.jump && !spent && gifts.climb > 0 && !gifts.breathless;
            boolean moves = up || input.descend || rope[4] > 0;
            float lifted = lifted();
            if (up && rope[4] == 0 && !onGround && ledge.begins(world, this, rope[2], rope[5], rope[6], yaw)) {
                climbsOver(input, dt);
                return;
            }
            if (moves || !onGround) {
                gifts.way = Gifts.Way.CLIMB;
                climbing = up && rope[4] == 0;
                vy = (float) rope[4] + (up ? CLIMB_SPEED * gifts.climb * lifted : 0) - (input.descend ? CLIMB_SPEED * 2.2f : 0);
                if (rope[4] == 0 && y + HEIGHT * 0.5 > rope[2]) {
                    vy = Math.min(vy, up ? JUMP_VELOCITY * 0.62f : 0); // off the top, onto the edge
                } else if (rope[4] == 0 && up && y + GRASPS > rope[2] && input.forward == 0 && input.strafe == 0) {
                    vy = Math.min(vy, 0); // there is no more of it to take hold of
                }
                // Near it, unless they push off.
                float hold = input.forward == 0 && input.strafe == 0 ? 6 : 1.2f;
                vx = vx * 0.5f + (float) (rope[0] - x) * hold * 0.5f + (fx * input.forward - fz * input.strafe) * 0.8f;
                vz = vz * 0.5f + (float) (rope[1] - z) * hold * 0.5f + (fz * input.forward + fx * input.strafe) * 0.8f;
                onGround = false;
                return;
            }
        }
        if (!onGround && catches(world, input)) {
            return;
        }
        if (onGround || !input.jump || spent) {
            floating(dt);
            return;
        }
        if (gifts.climb > 0 && input.forward > 0 && !gifts.breathless && pitch >= -35 && (gifts.grip > 0 && gifts.brink(world, this, yaw, false) || gifts.roots > 0 && gifts.brink(world, this, yaw, true))) {
            // Nothing left for the hands but the edge: up over it.
            gifts.way = Gifts.Way.CLING;
            climbing = true;
            vy = Math.max(vy, CLING_SPEED * gifts.climb);
            vx = gifts.wallX * HEAVE;
            vz = gifts.wallZ * HEAVE;
            return;
        }
        if (gifts.climb > 0 && (gifts.grip > 0 && gifts.holds(world, this, yaw, false) || gifts.roots > 0 && gifts.holds(world, this, yaw, true))) {
            gifts.way = Gifts.Way.CLING;
            climbing = input.forward > 0 && !gifts.breathless;
            float strong = Math.max(gifts.grip, gifts.roots);
            float up = (gifts.breathless ? Math.min(0, input.forward) : input.forward) * gifts.climb * CLING_SPEED * (0.4f + 0.6f * strong) * (pitch < -35 ? -1 : 1) * lifted();
            vy = input.descend ? -CLING_SPEED * 1.6f : up;
            float side = input.strafe * CLING_SPEED * 0.8f;
            vx = -fz * side + gifts.wallX * 0.6f;
            vz = fx * side + gifts.wallZ * 0.6f;
            return;
        }
        breeze();
        if (gifts.membrane > 0 && (soared || vy < 0 || wind[1] > FELT || vx * vx + vz * vz > SOARS * SOARS)) {
            gifts.way = Gifts.Way.GLIDE;
            float heavy = 1 + IRON_FALLS * gifts.heavy;
            wings.fly(flight, wind, yawRad, pitch * MathUtils.degreesToRadians, gifts.membrane, gifts.weight * heavy * heavy * (1 - SACS_LIFT * gifts.sacs), dt);
            vx = (float) flight[0];
            vy = (float) flight[1];
            vz = (float) flight[2];
            sinceBlown = Math.abs(wind[1]) > 20 ? 0 : sinceBlown;
            return;
        }
        floating(dt);
    }

    /** Where their nose points as they glide, up from level, radians. */
    public float nose() {
        return (float) wings.nose;
    }

    /** The wind snatches at what is spread out in it, but no harder than so much; what brakes a fall may. */
    private float snatched(float dv, float dt) {
        return Math.abs(wind[1]) < 20 ? dv : MathUtils.clamp(dv, -SNATCH * dt, vy < 0 ? 4 * SNATCH * dt : SNATCH * dt);
    }

    /** Sacs that hold a body up: slower down, and up where the air rises faster. */
    private void floating(float dt) {
        if (gifts.sacs <= 0 || onGround || vy >= 0) {
            return;
        }
        breeze();
        float down = wind[1] - falls();
        if (vy < down) {
            gifts.way = Gifts.Way.FLOAT;
            vy += (down - vy) * (1 - (float) Math.exp(-dt * 6));
        }
    }

    /** Falls no faster than this under an umbrella, blocks a second, with no wind; on the ground a wind slower than {@code LEANS} doesn't move them. */
    private static final float UMBRELLA_FALL = 2.6f;
    private static final float LEANS = 7;

    /** Under an umbrella: slowly down, and wherever the wind goes, also up. */
    private void drifts(PlayerInput input, float dt) {
        breeze();
        if (air != null && air.push((float) x, (float) (y + HEIGHT * 0.5), (float) z, blast)) {
            for (int i = 0; i < 3; i++) {
                wind[i] += blast[i] * blast[3];
            }
        }
        float up = wind[1] - UMBRELLA_FALL * (float) Math.sqrt(gifts.weight) * (1 + 0.7f * gifts.heavy);
        float blows = (float) Math.sqrt(wind[0] * wind[0] + wind[2] * wind[2]);
        if (onGround && up < 0.8f) {
            if (blows > LEANS) {
                float k = 7 * dt * (blows - LEANS) / blows;
                vx += wind[0] * k;
                vz += wind[2] * k;
            }
            return;
        }
        onGround = false;
        gifts.thrown = true; // the air has them: they steer a little, and no more
        if (vy < up || vy < 0) {
            gifts.way = Gifts.Way.FLOAT;
            float before = vy + GRAVITY * gifts.weight * dt; // it hangs from the cloth, whatever it weighs
            vy = before + snatched((up - before) * (1 - (float) Math.exp(-dt * 6)), dt);
            sinceBlown = Math.abs(wind[1]) > 20 ? 0 : sinceBlown;
        }
        float yawRad = yaw * MathUtils.degreesToRadians;
        float fx = MathUtils.cos(yawRad);
        float fz = MathUtils.sin(yawRad);
        float grip = 1 - (float) Math.exp(-dt * (0.9f + 0.12f * blows));
        vx += (wind[0] + (fx * input.forward - fz * input.strafe) * 3.2f - vx) * grip;
        vz += (wind[2] + (fz * input.forward + fx * input.strafe) * 3.2f - vz) * grip;
    }

    private void breeze() {
        wind[0] = wind[1] = wind[2] = 0;
        if (air != null) {
            air.wind((float) x, (float) (y + HEIGHT * 0.5), (float) z, wind);
            if (wind[1] > 0) {
                wind[1] *= ironed() ? 0 : lee.open;
            }
        }
    }

    /** In iron, on their feet: no wind from below takes them off the ground. */
    private boolean ironed() {
        return onGround && gifts.heavy > 0;
    }

    /** Looks what rock keeps the wind off them, if it blows up at them at all. */
    private void shelter(World world, boolean feels) {
        lee.none();
        if (feels && air != null) {
            air.wind((float) x, (float) (y + HEIGHT * 0.5), (float) z, wind);
            if (wind[1] > FELT) {
                lee.look(world, this);
            }
        }
    }

    /** How hard the breath comes up round the edge they stand at: enough to lift whoever wears no iron, and no more than that. */
    private float rush(float falls) {
        return lee.lip <= 0 || gifts.heavy > 0 || gifts.braced ? 0 : Math.min(falls + LIFTS_BY, RUSH * lee.lip * air.wind.throat((float) y, air.time()));
    }
}
