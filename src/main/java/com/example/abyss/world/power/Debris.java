package com.example.abyss.world.power;

import com.example.abyss.entity.Body;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.edit.SaveFile;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.gardens.Floaters;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * What destruction throws into the air: tumbling voxel cubes of all sizes that fly, fall and drift the
 * way things do in the layer they are in. Rubble turns square, fills out and becomes a block again
 * where it comes to rest; chips bounce, lie a while and shrink away; dust sinks. In the Hanging
 * Gardens, where gravity is thin, rubble hangs a few seconds, then drifts back to where it broke off
 * and settles there.
 * <p>
 * Rubble that leaves the loaded world, down the shaft most of all, goes on by the same rules through
 * {@link FarBlocks} and becomes a block wherever it lands, seen or not. It is saved while it is in the
 * air; chips and dust aren't, and are gone once out of the loaded world. Main thread only.
 */
public final class Debris {

    /** What a piece is. */
    enum Kind { RUBBLE, CHIP, DUST }

    /** One cube in the air. */
    public static final class Piece {
        public double x;
        public double y;
        public double z;
        float vx;
        float vy;
        float vz;
        /** Half its width now, in blocks. */
        public float half;
        private float fullHalf;
        /** How it is turned: a unit quaternion. */
        public float qx;
        public float qy;
        public float qz;
        public float qw = 1f;
        /** How it spins, radians a second about each axis. */
        private float wx;
        private float wy;
        private float wz;
        /** Texels across, so its texture is as coarse as a block's. */
        public int texels;
        /** Picks its part of the texture. */
        public int seed;
        /** How open the place it broke off was, 0..1: how much of the layer's light gets to it. */
        public float open;
        public VoxelType type;
        Kind kind;
        float age;
        float life;
        /** Seconds it hangs before it goes back, where gravity is thin. */
        private float hangs;
        /** Seconds left of settling into its block, or -1 while it flies. */
        private float settling = -1f;
        private double fromX;
        private double fromY;
        private double fromZ;
        /** Outside the loaded world: the world's age it has got to. It waits for its blocks to be made. */
        private double time;
        private boolean wet;

        /** Whether it is a whole piece of rubble that flies or falls, and not one that turns into its block. */
        public boolean falls() {
            return kind == Kind.RUBBLE && settling < 0;
        }

        /** In blocks a second. */
        public float speed() {
            return (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
        }
    }

    /** Puts a block where rubble came to rest; false if it can't be there. */
    interface Settler {
        boolean settle(int x, int y, int z, VoxelType type);
    }

    private static final int MOST = 3000;
    /** The most time a tick spends on what is outside the loaded world, in nanoseconds. */
    private static final long BEYOND_NANOS = 1_000_000L;
    /** Seconds rubble takes to turn square and fill out into a block. */
    private static final float SETTLES = 0.35f;
    /** How fast floating rubble drifts back, at most. */
    private static final float RETURNS = 5f;
    /** Rubble that comes down slower than this isn't heard, in blocks a second; at the second it is as loud as it gets. */
    private static final float HEARD = 2.5f;
    private static final float LOUDEST = 22;
    /** So long after it broke off a piece only knocks against what it came out of. */
    private static final float LEAVES = 0.15f;
    /** Only the hardest blow of so many seconds is told of, and chips are told of together. */
    private static final float BLOWS = 0.04f;
    private static final float PATTERS = 0.18f;
    /** So many chips at once are as many as can be told apart. */
    private static final float MANY = 12;
    /** Every way a cube can lie square, as quaternions. */
    private static final float[][] SQUARE = square();

    private final World world;
    private final Air air;
    private final Settler settler;
    private final List<Piece> pieces = new ArrayList<>();
    /** Rubble outside the loaded world. */
    private final List<Piece> beyond = new ArrayList<>();
    /** The blocks out there, or null: then rubble is gone when it leaves. */
    private FarBlocks far;
    /** Whether the piece being moved is out there. */
    private boolean out;
    /** Where in {@link #beyond} the next tick begins, so that all get their turn. */
    private int turn;
    private final Random random = new Random(7);
    private final float[] wind = new float[3];
    private float open = 1f;
    private final Crash crash;
    /** The hardest blow since one was told of, how hard it was, and whether it was into water. */
    private Piece hardest;
    private float hard;
    private boolean plunged;
    private float since;
    /** The chips that came down since they were told of, and the last of them. */
    private int chips;
    private Piece chip;
    private float sinceChips;

    Debris(World world, Air air, Settler settler, Crash crash) {
        this.crash = crash;
        this.world = world;
        this.air = air;
        this.settler = settler;
    }

    /** Something held up that rubble glances off, open like an umbrella: the middle of its edge, and how wide it is from there; 0 for none. */
    public final double[] lid = new double[4];

    private void glances(Piece p, float dt) {
        if (lid[3] <= 0 || p.vy >= 0 || p.kind == Kind.DUST || p.y - p.half > lid[1] + 0.25 || p.y - p.half - p.vy * dt < lid[1] - 0.2) {
            return;
        }
        double dx = p.x - lid[0];
        double dz = p.z - lid[2];
        double off = Math.sqrt(dx * dx + dz * dz);
        if (off < lid[3] + p.half) {
            p.vy = 0.6f - 0.18f * p.vy;
            p.vx += (float) (dx / Math.max(0.1, off) * 2.4);
            p.vz += (float) (dz / Math.max(0.1, off) * 2.4);
        }
    }

    /** How fast the fastest rubble comes down that meets a body right now, in blocks per second; 0 if none does. */
    public float strikes(com.example.abyss.entity.Body b) {
        return strikes(b.x, b.y, b.z, b.halfWidth, b.height);
    }

    /** Whether there is any rubble in the air. */
    public boolean falls() {
        for (Piece p : pieces) {
            if (p.kind == Kind.RUBBLE && p.settling < 0) {
                return true;
            }
        }
        return false;
    }

    /** The same for anybody who stands there, so wide from their middle and so tall. */
    public float strikes(double x, double y, double z, double wide, double tall) {
        float most = 0;
        for (Piece p : pieces) {
            if (p.kind == Kind.RUBBLE && -p.vy > most && p.settling < 0 && Math.abs(p.x - x) < wide + p.half && Math.abs(p.z - z) < wide + p.half
                    && p.y + p.half > y && p.y - p.half < y + tall) {
                most = -p.vy;
            }
        }
        return most;
    }

    /** The cubes in the air. Read only. */
    public List<Piece> pieces() {
        return pieces;
    }

    /** Rubble still falling outside the loaded world. Read only. */
    public List<Piece> beyond() {
        return beyond;
    }

    /** Lets rubble go on outside the loaded world. */
    void setFar(FarBlocks far) {
        this.far = far;
    }

    /** The rubble in the air, for the save. */
    List<SaveFile.Falling> falling() {
        List<SaveFile.Falling> all = new ArrayList<>();
        for (Piece p : pieces) {
            if (p.kind == Kind.RUBBLE) {
                all.add(saved(p, world.age()));
            }
        }
        for (Piece p : beyond) {
            all.add(saved(p, p.time));
        }
        return all;
    }

    private static SaveFile.Falling saved(Piece p, double time) {
        return new SaveFile.Falling(p.type, p.x, p.y, p.z, p.vx, p.vy, p.vz, p.fromX, p.fromY, p.fromZ,
                p.texels, p.seed, p.open, p.age, p.hangs, time);
    }

    /** Puts rubble from a save back in the air. It is handed to the loaded world once that is there. */
    void restore(List<SaveFile.Falling> falling) {
        for (SaveFile.Falling f : falling) {
            Piece p = piece(Kind.RUBBLE, f.type(), f.x(), f.y(), f.z(), f.vx(), f.vy(), f.vz());
            p.fromX = f.fromX();
            p.fromY = f.fromY();
            p.fromZ = f.fromZ();
            p.texels = f.texels();
            p.half = p.fullHalf = p.texels / 32f;
            p.seed = f.seed();
            p.open = f.open();
            p.age = f.age();
            p.hangs = f.hangs();
            p.time = f.time();
            beyond.add(p);
        }
    }

    int dice(int n) {
        return random.nextInt(n);
    }

    /** Sets how open the place is that the next pieces come from, 0..1. */
    void openness(float open) {
        this.open = open;
    }

    /** Throws a cube from (x, y, z), its middle. */
    void add(Kind kind, VoxelType type, double x, double y, double z, float vx, float vy, float vz) {
        if (pieces.size() >= MOST || type == VoxelType.AIR || type == VoxelType.FINE) {
            return;
        }
        pieces.add(piece(kind, type, x, y, z, vx, vy, vz));
    }

    /** Throws a small tuft or flake of something that grew. */
    void shred(VoxelType type, double x, double y, double z, float vx, float vy, float vz) {
        if (pieces.size() < MOST) {
            Piece p = piece(Kind.CHIP, type, x, y, z, vx, vy, vz);
            p.texels = random.nextInt(4) == 0 ? 2 : 1;
            p.half = p.fullHalf = p.texels / 32f;
            pieces.add(p);
        }
    }

    /** Drops a whole quarter cube of something built. */
    void piece(VoxelType type, double x, double y, double z, float vx, float vy, float vz) {
        if (pieces.size() < MOST) {
            Piece p = piece(Kind.CHIP, type, x, y, z, vx, vy, vz);
            p.texels = 4;
            p.half = p.fullHalf = 0.125f;
            p.life = 3 + 4 * random.nextFloat();
            pieces.add(p);
        }
    }

    private Piece piece(Kind kind, VoxelType type, double x, double y, double z, float vx, float vy, float vz) {
        Piece p = new Piece();
        p.kind = kind;
        p.type = type;
        p.x = p.fromX = x;
        p.y = p.fromY = y;
        p.z = p.fromZ = z;
        p.vx = vx;
        p.vy = vy;
        p.vz = vz;
        p.open = open;
        p.seed = random.nextInt(4096);
        // Whole texels across. Mostly small, a few big.
        float big = random.nextFloat() * random.nextFloat();
        p.texels = switch (kind) {
            case RUBBLE -> 9 + random.nextInt(6);
            case CHIP -> 1 + Math.round(7 * big * big + 1.2f * random.nextFloat());
            case DUST -> random.nextInt(5) == 0 ? 2 : 1;
        };
        p.half = p.fullHalf = p.texels / 32f;
        p.life = switch (kind) {
            case RUBBLE -> 600f; // time to fall from the top to the bottom
            case CHIP -> 2f + 5f * random.nextFloat() * random.nextFloat() + 0.3f * p.texels;
            case DUST -> 1.2f + 5f * random.nextFloat() * random.nextFloat();
        };
        p.hangs = 2.5f + 4f * random.nextFloat();
        float[] turn = SQUARE[random.nextInt(SQUARE.length)];
        p.qx = turn[0];
        p.qy = turn[1];
        p.qz = turn[2];
        p.qw = turn[3];
        float spin = kind == Kind.RUBBLE ? 5f : 14f;
        p.wx = spin * (random.nextFloat() - 0.5f);
        p.wy = spin * (random.nextFloat() - 0.5f);
        p.wz = spin * (random.nextFloat() - 0.5f);
        return p;
    }

    /** What a broken block is as loose stuff. */
    static VoxelType loose(VoxelType type) {
        return switch (type) {
            case STONE, WINDSTONE, SHALE, SANDSTONE, OCHRE, BASALT -> VoxelType.RUBBLE;
            case GRASS -> VoxelType.DIRT;
            default -> type;
        };
    }

    /** How strongly things fall at a height, 1 being the surface. */
    static float weight(double y) {
        return Layer.forY((int) Math.floor(y)) == Layer.HANGING_GARDENS
                ? 1f - 0.98f * Floaters.lift((float) y) : 1f;
    }

    /** How fast time goes by for a piece. */
    Powers.Paced paced = (who, x, y, z, fast) -> 1;

    void tick(float dt) {
        for (int i = pieces.size() - 1; i >= 0; i--) {
            Piece p = pieces.get(i);
            if (!move(p, dt * paced.at(p, p.x, p.y, p.z, 0))) {
                remove(pieces, i);
                if (p.kind == Kind.RUBBLE && far != null && !loaded(p)) {
                    p.time = world.age();
                    beyond.add(p);
                }
            }
        }
        tells(dt);
        if (far != null) {
            far.tick();
            out = true;
            moveBeyond(dt);
            out = false;
        }
    }

    /** A piece meets something at a speed. */
    private void hits(Piece p, float speed, boolean water) {
        if (out || p.kind == Kind.DUST || speed < HEARD || p.age < LEAVES) {
            return;
        }
        if (p.kind == Kind.CHIP) {
            chips++;
            chip = p;
            return;
        }
        float how = Math.min(1, speed / LOUDEST) * (0.55f + 0.45f * p.texels / 14f);
        if (how > hard) {
            hard = how;
            hardest = p;
            plunged = water;
        }
    }

    /** Tells what came down lately. */
    private void tells(float dt) {
        since += dt;
        sinceChips += dt;
        if (hardest != null && since >= BLOWS) {
            crash.heard(plunged ? Crash.What.PLUNGES : Crash.What.LANDS, hardest.type, hardest.x, hardest.y, hardest.z, hard);
            since = 0;
            hard = 0;
            hardest = null;
        }
        if (chips > 0 && sinceChips >= PATTERS) {
            crash.heard(Crash.What.PATTERS, chip.type, chip.x, chip.y, chip.z, (float) Math.sqrt(Math.min(1, chips / MANY)));
            sinceChips = 0;
            chips = 0;
            chip = null;
        }
    }

    /** Brings what is outside the loaded world up to now, as far as its blocks are made and time allows. */
    private void moveBeyond(float dt) {
        double now = world.age() - 0.5 * dt;
        long until = System.nanoTime() + BEYOND_NANOS;
        for (int left = beyond.size(); left > 0; left--) {
            turn = turn <= 0 || turn > beyond.size() ? beyond.size() - 1 : turn - 1;
            Piece p = beyond.get(turn);
            if (loaded(p)) {
                remove(beyond, turn);
                pieces.add(p);
                continue;
            }
            while (p.time < now && !loaded(p) && far.ready(p.x, p.y, p.z)) {
                if (System.nanoTime() > until) {
                    return;
                }
                p.time += dt;
                if (!move(p, dt)) {
                    remove(beyond, turn);
                    break;
                }
            }
        }
    }

    private static void remove(List<Piece> from, int i) {
        from.set(i, from.getLast());
        from.removeLast();
    }

    private boolean loaded(Piece p) {
        return world.getBlock((int) Math.floor(p.x), (int) Math.floor(p.y), (int) Math.floor(p.z)) != World.UNLOADED;
    }

    private int block(int x, int y, int z) {
        return out ? far.block(x, y, z) : world.getBlock(x, y, z);
    }

    private int cube(int x, int y, int z, int sub) {
        return out ? far.cube(x, y, z, sub) : world.getCube(x, y, z, sub);
    }

    /** One tick of a piece; false when it is gone. */
    private boolean move(Piece p, float dt) {
        if (p.settling >= 0f) {
            return settle(p, dt);
        }
        p.age += dt;
        if (p.age > p.life) {
            return false;
        }
        if (p.kind != Kind.RUBBLE) {
            // Whole for most of its life, then it shrinks away.
            float left = (p.life - p.age) / (p.life * (p.kind == Kind.DUST ? 0.5f : 0.25f));
            p.half = p.fullHalf * Math.min(1f, left);
        }
        turn(p, dt);
        float weight = weight(p.y);
        // What broke off where things have weight falls on through; only the Gardens' own rubble hangs.
        boolean floats = weight < 0.5f && weight(p.fromY) < 0.5f;
        boolean returning = floats && p.kind == Kind.RUBBLE && p.age > p.hangs;
        if (returning) {
            weight = 0; // what draws it back holds it up too, or it would hang under its place where gravity is only half gone
        }
        air.wind((float) p.x, (float) p.y, (float) p.z, wind);
        // How soon it moves with the air: dust at once, big pieces hardly.
        float drag = p.kind == Kind.DUST ? 2.5f : p.kind == Kind.CHIP ? 0.15f + 0.9f / p.texels : floats ? 0.6f : 0.03f;
        float blown = p.kind == Kind.RUBBLE && floats ? 0.1f : 1f;
        float k = 1f - (float) Math.exp(-drag * dt);
        p.vx += (wind[0] * blown - p.vx) * k;
        p.vy += (wind[1] * blown - p.vy) * k;
        p.vz += (wind[2] * blown - p.vz) * k;
        float falls = p.kind == Kind.DUST ? 0.05f + 0.07f * (p.seed & 7) / 7f : 1f;
        p.vy = Math.max(p.vy - Body.GRAVITY * weight * falls * dt, -Body.TERMINAL_VELOCITY);
        glances(p, dt);
        if (p.kind == Kind.DUST) {
            // Eddies, so it curls instead of coming down in sheets.
            p.vx += 3f * dt * (float) Math.sin(1.7 * p.y + 2.1 * p.age + p.seed);
            p.vz += 3f * dt * (float) Math.cos(1.9 * p.y + 1.7 * p.age + p.seed);
        }
        if (returning) {
            double dx = p.fromX - p.x;
            double dy = p.fromY - p.y;
            double dz = p.fromZ - p.z;
            double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (far < 0.3) {
                p.settling = 0f;
                return true;
            }
            // Slowly at first, and slower again as it gets there.
            double fast = Math.min(Math.min(RETURNS, 0.6 + 0.8 * far), 1.2 * (p.age - p.hangs)) / far;
            float steer = 1f - (float) Math.exp(-2f * dt);
            p.vx += ((float) (dx * fast) - p.vx) * steer;
            p.vy += ((float) (dy * fast) - p.vy) * steer;
            p.vz += ((float) (dz * fast) - p.vz) * steer;
            p.wx *= 1f - 0.5f * dt;
            p.wy *= 1f - 0.5f * dt;
            p.wz *= 1f - 0.5f * dt;
        }
        if (p.kind == Kind.RUBBLE && stops(p.x, p.y, p.z)) {
            p.y = Math.floor(p.y) + 1.4; // another piece came to rest right here: onto it
        }
        // At most half a block at a time, so nothing goes through a wall.
        double far = Math.max(Math.abs(p.vx), Math.max(Math.abs(p.vy), Math.abs(p.vz))) * dt;
        int steps = Math.max(1, (int) Math.ceil(far * 2));
        float step = dt / steps;
        for (int s = 0; s < steps; s++) {
            boolean landed = false;
            double nx = p.x + p.vx * step;
            if (stops(nx, p.y, p.z)) {
                hits(p, Math.abs(p.vx), false);
                p.vx *= -0.3f;
            } else {
                p.x = nx;
            }
            double nz = p.z + p.vz * step;
            if (stops(p.x, p.y, nz)) {
                hits(p, Math.abs(p.vz), false);
                p.vz *= -0.3f;
            } else {
                p.z = nz;
            }
            double ny = p.y + p.vy * step;
            if (stops(p.x, p.vy > 0 ? ny : ny - p.half, p.z)) {
                hits(p, Math.abs(p.vy), false);
                // A bounce or two, then it lies still.
                landed = p.vy <= 0 && p.vy > -5f;
                p.vy = p.vy > -2f ? 0f : p.vy * -0.3f;
                p.vx *= 0.6f;
                p.vz *= 0.6f;
                float keeps = landed ? 0.6f : 0.9f;
                p.wx *= keeps;
                p.wy *= keeps;
                p.wz *= keeps;
            } else {
                p.y = ny;
            }
            int bx = (int) Math.floor(p.x);
            int by = (int) Math.floor(p.y);
            int bz = (int) Math.floor(p.z);
            int in = block(bx, by, bz);
            if (in == World.UNLOADED) {
                return false;
            }
            if (p.kind == Kind.RUBBLE) {
                boolean water = VoxelType.isWater(in) || in == VoxelType.BRINE.id();
                if (water && !p.wet && p.age > 0.1f) {
                    hits(p, p.speed(), true);
                }
                p.wet = water;
            }
            if (p.kind == Kind.RUBBLE && landed && !floats && (roll(p, bx, by, bz) || slips(p, bx, by, bz))) {
                return true;
            }
            if (p.kind == Kind.RUBBLE && (landed && !floats || returning && touches(bx, by, bz))) {
                p.settling = 0f;
                return true;
            }
        }
        return true;
    }

    /** Whether rubble can come to rest in a block: in the open, and at the bottom of water, brine and lava. */
    static boolean givesWay(int block) {
        return block == VoxelType.AIR.id() || VoxelType.isWater(block) || block == VoxelType.BRINE.id() || block == VoxelType.LAVA.id();
    }

    /** Turns a piece square and grows it to fill the block it lies in, then makes it that block. */
    private boolean settle(Piece p, float dt) {
        int bx = (int) Math.floor(p.x);
        int by = (int) Math.floor(p.y);
        int bz = (int) Math.floor(p.z);
        for (int up = 1; up <= 3 && !givesWay(block(bx, by, bz)); up++) {
            if (givesWay(block(bx, by + up, bz))) {
                by += up; // on a slab or the like, which has this block to itself: it lies on top
            }
        }
        p.settling += dt;
        float left = SETTLES - p.settling;
        if (left <= 0f) {
            if (out ? far.settle(bx, by, bz, loose(p.type), p.time) : settler.settle(bx, by, bz, loose(p.type))) {
                return false;
            }
            p.settling = -1f; // something else is there by now: on it goes
            p.y += 0.5;
            p.fromY += 1;
            return true;
        }
        float k = Math.min(1f, dt / left);
        p.x += (bx + 0.5 - p.x) * k;
        p.y += (by + 0.5 - p.y) * k;
        p.z += (bz + 0.5 - p.z) * k;
        p.half += (0.5f - p.half) * k;
        float[] best = SQUARE[0];
        float most = 0f;
        for (float[] q : SQUARE) {
            float dot = q[0] * p.qx + q[1] * p.qy + q[2] * p.qz + q[3] * p.qw;
            if (Math.abs(dot) > Math.abs(most)) {
                most = dot;
                best = q;
            }
        }
        float sign = Math.signum(most);
        p.qx += (sign * best[0] - p.qx) * k;
        p.qy += (sign * best[1] - p.qy) * k;
        p.qz += (sign * best[2] - p.qz) * k;
        p.qw += (sign * best[3] - p.qw) * k;
        normalize(p);
        return true;
    }

    private static void turn(Piece p, float dt) {
        float h = 0.5f * dt;
        float x = p.qx;
        float y = p.qy;
        float z = p.qz;
        float w = p.qw;
        p.qx += h * (p.wx * w + p.wy * z - p.wz * y);
        p.qy += h * (p.wy * w + p.wz * x - p.wx * z);
        p.qz += h * (p.wz * w + p.wx * y - p.wy * x);
        p.qw -= h * (p.wx * x + p.wy * y + p.wz * z);
        normalize(p);
    }

    private static void normalize(Piece p) {
        float n = 1f / (float) Math.sqrt(p.qx * p.qx + p.qy * p.qy + p.qz * p.qz + p.qw * p.qw);
        p.qx *= n;
        p.qy *= n;
        p.qz *= n;
        p.qw *= n;
    }

    /** The 24 turns that leave a cube square: every unit quaternion made of 0s and equal parts. */
    private static float[][] square() {
        List<float[]> out = new ArrayList<>();
        for (int i = 0; i < 81; i++) {
            float[] q = {i % 3 - 1, i / 3 % 3 - 1, i / 9 % 3 - 1, i / 27 - 1};
            int parts = 0;
            float first = 0f;
            for (float v : q) {
                parts += v != 0f ? 1 : 0;
                first = first == 0f ? v : first;
            }
            if (parts == 0 || parts == 3 || first < 0f) {
                continue; // not one of them, or the same turn as its opposite
            }
            float n = 1f / (float) Math.sqrt(parts);
            out.add(new float[]{q[0] * n, q[1] * n, q[2] * n, q[3] * n});
        }
        return out.toArray(new float[0][]);
    }

    /** Rolls rubble that landed on a heap's edge off it, so rubble lies in heaps and not in pillars. */
    private boolean roll(Piece p, int x, int y, int z) {
        int first = random.nextInt(4);
        for (int i = 0; i < 4; i++) {
            int side = (first + i) % 4;
            int dx = side == 0 ? 1 : side == 1 ? -1 : 0;
            int dz = side == 2 ? 1 : side == 3 ? -1 : 0;
            if (open(x + dx, y, z + dz) && open(x + dx, y - 1, z + dz)) {
                p.x = x + dx + 0.5;
                p.y = y - 0.01 + p.half;
                p.z = z + dz + 0.5;
                p.vx = dx * 1.5f;
                p.vz = dz * 1.5f;
                return true;
            }
        }
        return false;
    }

    /** Among strands taller than a block there is nowhere to lie: rubble slips out from between them to a side. */
    private boolean slips(Piece p, int x, int y, int z) {
        if (givesWay(block(x, y, z)) || givesWay(block(x, y + 1, z))) {
            return false;
        }
        int first = random.nextInt(4);
        for (int i = 0; i < 4; i++) {
            int side = (first + i) % 4;
            int dx = side == 0 ? 1 : side == 1 ? -1 : 0;
            int dz = side == 2 ? 1 : side == 3 ? -1 : 0;
            if (givesWay(block(x + dx, y, z + dz))) {
                p.x = x + dx + 0.5;
                p.z = z + dz + 0.5;
                p.vx = dx;
                p.vz = dz;
                return true;
            }
        }
        return false;
    }

    /** Whether rubble falls all the way through the middle of a block: a slab or a step built of small cubes holds it as well as a whole block. */
    private boolean open(int x, int y, int z) {
        for (int k = 0; k < FineBlocks.N; k++) {
            if (stops(x + 0.5, y + (k + 0.5) * FineBlocks.CUBE, z + 0.5)) {
                return false;
            }
        }
        return true;
    }

    /** Whether something is in the way here; in a fine block, one of its cubes. */
    private boolean stops(double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        int block = block(bx, by, bz);
        if (block == VoxelType.FINE.id()) {
            return cube(bx, by, bz, FineBlocks.sub((int) ((x - bx) * 4), (int) ((y - by) * 4),
                    (int) ((z - bz) * 4))) != VoxelType.AIR.id();
        }
        return block != World.UNLOADED && VoxelType.isSolid(block);
    }

    private boolean touches(int x, int y, int z) {
        return blocked(x + 1, y, z) || blocked(x - 1, y, z) || blocked(x, y + 1, z) || blocked(x, y - 1, z)
                || blocked(x, y, z + 1) || blocked(x, y, z - 1);
    }

    private boolean blocked(int x, int y, int z) {
        int block = block(x, y, z);
        return block != World.UNLOADED && VoxelType.isSolid(block);
    }
}
