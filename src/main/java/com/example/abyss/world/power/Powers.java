package com.example.abyss.world.power;

import com.example.abyss.entity.BlockRaycast;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.edit.Foresight;
import com.example.abyss.world.edit.Habit;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.SaveFile;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Set;

/**
 * The five ways powerful things act on the world, each by its own rule and leaving its own scar
 * ({@code docs/game/destruction_and_regrowth.md}). Artifacts will do these once there are any;
 * until then {@code /power} puts one in the hand. Harder rock stands up to them better, and the core
 * to all of them. Main thread only.
 */
public final class Powers {

    /** What it does to the world. */
    public enum Power {
        /** A clean round tunnel, no rubble. */
        CUT("cuts a clean tunnel"),
        /** A ragged crater, the rubble thrown out. */
        BLAST("blows out a crater"),
        /** Matter crumbling to dust from the touch outwards. */
        DISSOLVE("crumbles what it touches to dust"),
        /** Tears a boulder loose to put down somewhere else. */
        LIFT("tears a boulder loose; again puts it down"),
        /** Growth hurried on; aimed far off, a root that comes from there to your feet. */
        GROW("hurries growth, or grows a root bridge from far off");

        public final String does;

        Power(String does) {
            this.does = does;
        }
    }

    /** Told of every block a power changed. */
    public interface Changed {
        void at(int x, int y, int z);
    }

    /** A block of the boulder being carried, from its middle. */
    public record Carried(int dx, int dy, int dz, VoxelType type, byte[] cubes) {
    }

    private record Later(double at, Power power, int x, int y, int z) {
    }

    /** How far off a power that needn't touch reaches, and one that must. */
    public static final float FAR = 48f;
    public static final float TOUCH = 7f;
    private static final float CUT_RADIUS = 1.7f;
    /** Blocks of plain stone a cut goes through. */
    private static final float CUT_DEPTH = 28f;
    public static final float BLAST_RADIUS = 6f;
    private static final float DISSOLVE_RADIUS = 4.5f;
    private static final float LIFT_RADIUS = 2.8f;
    /** How far away a boulder is held. */
    private static final float HELD_AT = 7f;
    private static final int GROW_RADIUS = 6;
    private static final double GROW_DAYS = 4;

    private final World world;
    private final Regrowth regrowth;
    private final Regrowth.Occupied occupied;
    private final Changed changed;
    private final Debris debris;
    private final Random random = new Random(11);
    private final PriorityQueue<Later> later = new PriorityQueue<>((a, b) -> Double.compare(a.at, b.at));
    private double clock;
    private final List<Carried> carried = new ArrayList<>();
    private Crash crash = (what, type, x, y, z, big) -> { };
    /** Where the boulder came from, and where it hangs now. */
    private int fromX;
    private int fromY;
    private int fromZ;
    private float heldX;
    private float heldY;
    private float heldZ;

    public Powers(World world, Air air, Regrowth regrowth, Regrowth.Occupied occupied, Changed changed) {
        this.world = world;
        this.regrowth = regrowth;
        this.occupied = occupied;
        this.changed = changed;
        slice = new Slice(world, this);
        debris = new Debris(world, air, this::settle, (what, type, x, y, z, big) -> crash.heard(what, type, x, y, z, big));
    }

    /** Who hears what they do to the world. */
    public void setCrash(Crash crash) {
        this.crash = crash;
    }

    /** Somebody else changed a block: tells whoever is told of what powers change. */
    public void changed(int x, int y, int z) {
        changed.at(x, y, z);
    }

    /** Growth keeps off where somebody sees to the place. */
    public void keepOff(Regrowth.Occupied where) {
        regrowth.keepOff(where);
    }

    /** How the layer covers whoever lies in a block, or null where nothing grows. */
    public Regrowth.Cover covers(int x, int y, int z) {
        return regrowth.covers(x, y, z);
    }

    /** The ground closes over these blocks too, from a moment on; and no longer. */
    public void buries(long[] blocks, double since) {
        regrowth.bury(blocks, since);
    }

    public void unburies(long[] blocks) {
        regrowth.unbury(blocks);
    }

    /** What growth will have made of the place round a block some days from now. The world is only looked at. */
    public Foresight foresee(int x, int y, int z, int reach) {
        return regrowth.foresee(x, y, z, reach);
    }

    /** Lets rubble that leaves the loaded world go on falling. */
    public void setFar(FarBlocks far) {
        debris.setFar(far);
    }

    /** The rubble in the air, for the save; what comes down in one piece is as good as rubble by the time it is read. */
    public List<SaveFile.Falling> falling() {
        for (Fell f : fell) {
            f.crumbles(debris, 200);
        }
        fell.clear();
        return debris.falling();
    }

    private final List<Fell> fell = new ArrayList<>();
    private final Slice slice;

    /** What cuts right through things. */
    public Slice slice() {
        return slice;
    }

    /** What was cut loose and comes down in one piece. Read only. */
    public List<Fell> fell() {
        return fell;
    }

    /** A piece came loose. */
    Fell loose(Fell f) {
        fell.add(f);
        VoxelType of = f.blocks.getFirst().whole();
        crash.heard(Crash.What.TEARS, of == null ? VoxelType.BARK : of, f.x, f.y, f.z, (float) Math.min(1, 0.25 + f.blocks.size() / 400.0));
        return f;
    }

    /** One has met the ground. */
    void comesDown(VoxelType type, double x, double y, double z, float big) {
        crash.heard(Crash.What.SET_DOWN, type, x, y, z, big);
        crash.heard(Crash.What.LANDS, type, x, y, z, big);
    }

    /** Whether somebody or something is in the way of a block there. */
    boolean taken(int x, int y, int z) {
        return occupied.at(x, y, z);
    }

    /** How fast the fastest of what comes down, rubble or a tree, meets a body right now, in blocks per second; 0 if nothing does. */
    public float strikes(com.example.abyss.entity.Body b) {
        return Math.max(debris.strikes(b), strikes(b.x, b.y, b.z, b.height));
    }

    /** The same for somebody so tall, of what comes down in one piece. */
    public float strikes(double x, double y, double z, double tall) {
        double most = 0;
        for (Fell f : fell) {
            for (double up = 0.2; up < tall; up += 0.45) {
                most = Math.max(most, f.strikes(x, y + up, z));
            }
        }
        return (float) most;
    }

    /** Puts rubble from a save back in the air. */
    public void restore(List<SaveFile.Falling> falling) {
        debris.restore(falling);
    }

    public Debris debris() {
        return debris;
    }

    public List<Carried> carried() {
        return carried;
    }

    public float heldX() {
        return heldX;
    }

    public float heldY() {
        return heldY;
    }

    public float heldZ() {
        return heldZ;
    }

    /**
     * Uses a power from the eyes at (x, y, z) looking along a unit direction.
     *
     * @param feetY height of the ground the user stands on, for a root to come to
     * @return false if there was nothing for it to act on
     */
    public boolean use(Power power, float x, float y, float z, float dx, float dy, float dz, double feetY) {
        if (!carried.isEmpty()) {
            return putDown();
        }
        boolean touch = power == Power.DISSOLVE || power == Power.LIFT;
        BlockRaycast.Hit hit = BlockRaycast.cast(world, x, y, z, dx, dy, dz, touch ? TOUCH : FAR);
        if (hit == null || hit.blockId() == VoxelType.CORE.id()) {
            return false;
        }
        debris.openness(openAt(hit.x() + hit.normalX(), hit.y() + hit.normalY(), hit.z() + hit.normalZ()));
        switch (power) {
            case CUT -> cut(x, y, z, dx, dy, dz, hit);
            case BLAST -> blast(hit.x(), hit.y(), hit.z(), BLAST_RADIUS);
            case DISSOLVE -> dissolve(hit.x(), hit.y(), hit.z());
            case LIFT -> {
                // Its middle a little way in, or the block touched where the wall is thin.
                int mx = hit.x() + Math.round(1.6f * dx);
                int my = hit.y() + Math.round(1.6f * dy);
                int mz = hit.z() + Math.round(1.6f * dz);
                if (isMatter(world.getBlock(mx, my, mz))) {
                    lift(mx, my, mz);
                } else {
                    lift(hit.x(), hit.y(), hit.z());
                }
                return !carried.isEmpty();
            }
            case GROW -> grow(x, z, feetY, hit);
        }
        return true;
    }

    /** How fast time goes by for something somewhere, 1 as ever: some things slow it. */
    public interface Paced {
        float at(Object who, double x, double y, double z, double fast);
    }

    private Paced paced = (who, x, y, z, fast) -> 1;

    public void paces(Paced by) {
        paced = by;
        debris.paced = by;
    }

    /** Moves what is in the air and what is still happening on by one tick. */
    public void tick(float dt) {
        clock += dt;
        while (!later.isEmpty() && later.peek().at <= clock) {
            Later l = later.poll();
            switch (l.power) {
                case CUT -> breakAt(l.x, l.y, l.z, random.nextInt(3) == 0 ? random.nextInt(4) : 0);
                case DISSOLVE -> breakAt(l.x, l.y, l.z, (int) (16 * random.nextFloat() * random.nextFloat()));
                case GROW -> {
                    if (world.getBlock(l.x, l.y, l.z) == VoxelType.AIR.id() && !occupied.at(l.x, l.y, l.z)
                            && world.setBlock(l.x, l.y, l.z, VoxelType.BARK)) {
                        changed.at(l.x, l.y, l.z);
                    }
                }
                default -> throw new IllegalStateException(l.power + " happens at once");
            }
        }
        fell.removeIf(f -> !f.tick(dt * paced.at(f, f.x, f.y, f.z, 0), this, debris));
        debris.tick(dt);
    }

    /** Holds the boulder being carried in front of the eyes. */
    public void hold(float x, float y, float z, float dx, float dy, float dz) {
        heldX = x + dx * HELD_AT;
        heldY = y + dy * HELD_AT;
        heldZ = z + dz * HELD_AT;
    }

    // ------------------------------------------------------------------ the five

    private void cut(float x, float y, float z, float dx, float dy, float dz, BlockRaycast.Hit hit) {
        float start = (float) Math.sqrt(sq(hit.x() + 0.5f - x) + sq(hit.y() + 0.5f - y) + sq(hit.z() + 0.5f - z));
        float left = CUT_DEPTH;
        crash.heard(Crash.What.SPLITS, typeAt(hit.x(), hit.y(), hit.z()), hit.x() + 0.5, hit.y() + 0.5, hit.z() + 0.5, 1);
        Set<Long> done = new HashSet<>();
        int r = (int) Math.ceil(CUT_RADIUS);
        for (float t = start - 1f; left > 0f && t < start + CUT_DEPTH * 3f; t += 0.5f) {
            float cx = x + dx * t;
            float cy = y + dy * t;
            float cz = z + dz * t;
            int bx = (int) Math.floor(cx);
            int by = (int) Math.floor(cy);
            int bz = (int) Math.floor(cz);
            int middle = world.getBlock(bx, by, bz);
            if (middle == World.UNLOADED || middle == VoxelType.CORE.id()) {
                return;
            }
            left -= 0.5f * (isMatter(middle) ? Hardness.of(middle) : 0.2f);
            for (int oy = -r; oy <= r; oy++) {
                for (int oz = -r; oz <= r; oz++) {
                    for (int ox = -r; ox <= r; ox++) {
                        float px = bx + ox + 0.5f - x;
                        float py = by + oy + 0.5f - y;
                        float pz = bz + oz + 0.5f - z;
                        float along = px * dx + py * dy + pz * dz;
                        float off = px * px + py * py + pz * pz - along * along;
                        if (off < CUT_RADIUS * CUT_RADIUS && isMatter(world.getBlock(bx + ox, by + oy, bz + oz))
                                && done.add(key(bx + ox, by + oy, bz + oz))) {
                            later.add(new Later(clock + Math.max(0f, along - start) * 0.02, Power.CUT, bx + ox, by + oy, bz + oz));
                        }
                    }
                }
            }
        }
    }

    /** Blows a crater round (x, y, z), smaller in harder rock. Returns how many blocks it broke. */
    public int blast(int x, int y, int z, float radius) {
        crash.heard(Crash.What.BLAST, typeAt(x, y, z), x + 0.5, y + 0.5, z + 0.5, Math.min(1, radius / BLAST_RADIUS));
        int r = (int) Math.ceil(radius * 1.2f);
        List<int[]> broken = new ArrayList<>();
        for (int oy = -r; oy <= r; oy++) {
            for (int oz = -r; oz <= r; oz++) {
                for (int ox = -r; ox <= r; ox++) {
                    int block = world.getBlock(x + ox, y + oy, z + oz);
                    if (!isMatter(block)) {
                        continue;
                    }
                    double d = Math.sqrt(ox * ox + oy * oy + oz * oz) * (0.7 + 0.3 * Hardness.of(block));
                    if (d * (0.85 + 0.3 * random.nextDouble()) < radius) {
                        broken.add(new int[]{x + ox, y + oy, z + oz});
                    }
                }
            }
        }
        // Everything goes the way the rock isn't: away from the middle of what broke.
        double mx = 0;
        double my = 0;
        double mz = 0;
        for (int[] b : broken) {
            mx += b[0] - x;
            my += b[1] - y;
            mz += b[2] - z;
        }
        double m = Math.max(1, Math.sqrt(mx * mx + my * my + mz * mz));
        for (int[] b : broken) {
            VoxelType type = typeAt(b[0], b[1], b[2]);
            if (!clear(b[0], b[1], b[2])) {
                continue;
            }
            boolean soft = type == VoxelType.LEAVES || type == VoxelType.VINE || type == VoxelType.SILK
                    || type == VoxelType.MOSS || type == VoxelType.SHELL;
            double near = 1.2 - 0.7 * Math.min(1, Math.sqrt(sq(b[0] - x) + sq(b[1] - y) + sq(b[2] - z)) / radius);
            // Not a piece per block: most of it is gone, some comes off in bits, a little stays whole.
            int bits = (int) (7 * random.nextFloat() * random.nextFloat());
            boolean rubble = !soft && random.nextFloat() < 0.14f;
            for (int i = rubble ? -1 : 0; i < bits; i++) {
                Debris.Kind kind = i < 0 ? Debris.Kind.RUBBLE : i < 3 ? Debris.Kind.CHIP : Debris.Kind.DUST;
                // Its own way out within a wide cone, a few fast and most of them slow.
                double wx = (b[0] - x) / (double) radius * 0.6 - mx / m + 0.35 * random.nextGaussian();
                double wy = (b[1] - y) / (double) radius * 0.6 - my / m + 0.35 * random.nextGaussian();
                double wz = (b[2] - z) / (double) radius * 0.6 - mz / m + 0.35 * random.nextGaussian();
                double fast = random.nextDouble();
                double push = radius * near * (0.5 + 2.6 * fast * fast) * (i < 0 ? 0.9 : 1.3);
                debris.add(kind, i < 0 || random.nextInt(4) > 0 ? Debris.loose(type) : type,
                        b[0] + random.nextDouble(), b[1] + random.nextDouble(), b[2] + random.nextDouble(),
                        (float) (wx * push), (float) (wy * push + 5 * random.nextDouble()), (float) (wz * push));
            }
        }
        return broken.size();
    }

    private void dissolve(int x, int y, int z) {
        crash.heard(Crash.What.CRUMBLES, typeAt(x, y, z), x + 0.5, y + 0.5, z + 0.5, 1);
        for (int[] c : joined(x, y, z, DISSOLVE_RADIUS)) {
            double d = Math.sqrt(sq(c[0] - x) + sq(c[1] - y) + sq(c[2] - z));
            double stubborn = Hardness.of(world.getBlock(c[0], c[1], c[2]));
            later.add(new Later(clock + d * (0.25 + 0.2 * stubborn) + 0.4 * random.nextDouble(), Power.DISSOLVE, c[0], c[1], c[2]));
        }
    }

    private void lift(int x, int y, int z) {
        fromX = x;
        fromY = y;
        fromZ = z;
        crash.heard(Crash.What.TEARS, typeAt(x, y, z), x + 0.5, y + 0.5, z + 0.5, 1);
        for (int[] c : joined(x, y, z, LIFT_RADIUS)) {
            VoxelType type = typeAt(c[0], c[1], c[2]);
            byte[] cubes = cubesAt(c[0], c[1], c[2]);
            if (clear(c[0], c[1], c[2])) {
                carried.add(new Carried(c[0] - x, c[1] - y, c[2] - z, type, cubes));
                if (random.nextInt(3) == 0) {
                    debris.add(Debris.Kind.CHIP, type, c[0] + 0.5, c[1] + 0.5, c[2] + 0.5, spread(), spread(), spread());
                }
            }
        }
    }

    /**
     * Puts the boulder down where it hangs. What there is no room for crumbles off it. False, and
     * it stays in the air, if less than half of it fits.
     */
    private boolean putDown() {
        int x = (int) Math.floor(heldX);
        int y = (int) Math.floor(heldY);
        int z = (int) Math.floor(heldZ);
        int fits = 0;
        for (Carried c : carried) {
            fits += hasRoom(x + c.dx, y + c.dy, z + c.dz) ? 1 : 0;
        }
        if (fits * 2 < carried.size()) {
            return false;
        }
        crash.heard(Crash.What.SET_DOWN, carried.getFirst().type, x + 0.5, y + 0.5, z + 0.5, 1);
        place(x, y, z);
        return true;
    }

    /** Puts a boulder being carried back where it came from, so that it can't be lost. */
    public void putBack() {
        if (!carried.isEmpty()) {
            place(fromX, fromY, fromZ);
        }
    }

    /** Tears the boulder round a block loose, to be carried. False if there is none. */
    public boolean liftAt(int x, int y, int z) {
        if (carried.isEmpty() && isMatter(world.getBlock(x, y, z))) {
            lift(x, y, z);
        }
        return !carried.isEmpty();
    }

    /** Lets go of the boulder being carried: it comes apart and falls. */
    public void letGo() {
        for (Carried c : carried) {
            debris.add(Debris.Kind.RUBBLE, c.type, heldX + c.dx + 0.5, heldY + c.dy + 0.5, heldZ + c.dz + 0.5, spread() * 0.3f, 0, spread() * 0.3f);
        }
        carried.clear();
    }

    /** Told of a block that is struck or broken by a blow, and what it was. */
    public interface Heard {
        void at(int block, int x, int y, int z);
    }

    private Heard struck = (block, x, y, z) -> {
    };
    private Heard broken = struck;

    /** Who hears a tool strike a block that holds, and break one. */
    public void setHeard(Heard struck, Heard broken) {
        this.struck = struck;
        this.broken = broken;
    }

    /** Breaks off one block, with chips and dust flying: what a blow with a good tool does. False if there is nothing to break. */
    public boolean chip(int x, int y, int z) {
        if (!isMatter(world.getBlock(x, y, z)) || world.getBlock(x, y, z) == VoxelType.CORE.id()) {
            return false;
        }
        broken.at(world.getBlock(x, y, z), x, y, z);
        float open = openAt(x, y, z); // nothing where it was; what flies off it flies out of a side that is free
        for (int d = 0; d < 3; d++) {
            for (int s = -1; s <= 1; s += 2) {
                open = Math.max(open, openAt(x + (d == 0 ? s : 0), y + (d == 1 ? s : 0), z + (d == 2 ? s : 0)));
            }
        }
        debris.openness(open);
        breakAt(x, y, z, 8);
        return true;
    }

    /** Something built comes down: its quarter cubes fly, as many as there is room for. */
    public void crumble(com.example.abyss.build.Cubes c) {
        int every = 1 + c.size() / 260;
        for (int i = random.nextInt(every); i < c.size(); i += every) {
            long k = c.at.get(i);
            debris.piece(VoxelType.byId(c.what.get(i) & 0xFF), (com.example.abyss.build.Cubes.x(k) + 0.5) / 4, (com.example.abyss.build.Cubes.y(k) + 0.5) / 4,
                    (com.example.abyss.build.Cubes.z(k) + 0.5) / 4, spread() * 0.12f, 0.6f * random.nextFloat(), spread() * 0.12f);
        }
    }

    /** Loose pieces of something come down round a place. */
    public void rubble(double x, double y, double z, VoxelType type, int many, double within) {
        for (int i = 0; i < many; i++) {
            debris.piece(type, x + spread() * within, y + spread() * within, z + spread() * within, spread() * 0.8f, 0.8f * random.nextFloat(), spread() * 0.8f);
        }
    }

    /** Shreds of what somebody tears loose, thrown the way it is pulled. */
    public void shreds(double x, double y, double z, VoxelType type, int many, double within, double vx, double vz) {
        for (int i = 0; i < many; i++) {
            debris.shred(type, x + spread() * within, y + 0.3 * random.nextFloat(), z + spread() * within,
                    (float) vx * random.nextFloat() + spread() * 0.7f, 1 + 1.6f * random.nextFloat(), (float) vz * random.nextFloat() + spread() * 0.7f);
        }
    }

    /** Dust and chips fly from a place where something struck. */
    public void dusts(double x, double y, double z, VoxelType type, int many, float fast) {
        for (int i = 0; i < many; i++) {
            debris.add(i % 3 == 0 ? Debris.Kind.CHIP : Debris.Kind.DUST, type, x, y, z, spread() * fast, fast * 0.7f * random.nextFloat(), spread() * fast);
        }
    }

    /** A few chips off a block that holds. */
    public void spark(int x, int y, int z, double px, double py, double pz) {
        VoxelType type = typeAt(x, y, z);
        if (isMatter(type.id())) {
            struck.at(type.id(), x, y, z);
            for (int i = 0; i < 4; i++) {
                debris.add(i == 0 ? Debris.Kind.CHIP : Debris.Kind.DUST, type, px, py, pz, spread() * 0.4f, 1.5f * random.nextFloat(), spread() * 0.4f);
            }
        }
    }

    private void place(int x, int y, int z) {
        for (Carried c : carried) {
            int bx = x + c.dx;
            int by = y + c.dy;
            int bz = z + c.dz;
            if (!hasRoom(bx, by, bz)) {
                debris.add(Debris.Kind.CHIP, c.type, bx + 0.5, by + 0.5, bz + 0.5, spread(), spread(), spread());
            } else if (world.change(bx, by, bz, c.type, c.cubes, WorldEdits.BY_HAND, world.age())) {
                changed.at(bx, by, bz);
            }
        }
        carried.clear();
    }

    private void grow(float x, float z, double feetY, BlockRaycast.Hit hit) {
        double tx = hit.x() + hit.normalX() + 0.5;
        double ty = hit.y() + hit.normalY() + 0.5;
        double tz = hit.z() + hit.normalZ() + 0.5;
        double flat = Math.sqrt(sq(tx - x) + sq(tz - z));
        double ey = Math.floor(feetY) - 0.5;
        double length = Math.sqrt(flat * flat + sq(ty - ey));
        if (length < TOUCH + 1) {
            regrowth.hurry(hit.x(), hit.y(), hit.z(), GROW_RADIUS, GROW_DAYS * Habit.DAY);
            crash.heard(Crash.What.GROWS, VoxelType.LEAVES, tx, ty, tz, 0.7f);
            return;
        }
        crash.heard(Crash.What.GROWS, VoxelType.BARK, (tx + x) / 2, (ty + ey) / 2, (tz + z) / 2, 1);
        // Two blocks wide, sagging like a root that has hung there for years.
        double sideX = flat < 0.1 ? 1 : -(tz - z) / flat;
        double sideZ = flat < 0.1 ? 0 : (tx - x) / flat;
        Set<Long> done = new HashSet<>();
        int steps = (int) Math.ceil(length * 2);
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double sag = Math.min(3, length * 0.08) * 4 * t * (1 - t);
            for (double w = -0.5; w <= 0.5; w += 1) {
                int bx = (int) Math.floor(tx + (x - tx) * t + sideX * w);
                int by = (int) Math.floor(ty + (ey - ty) * t - sag);
                int bz = (int) Math.floor(tz + (z - tz) * t + sideZ * w);
                if (done.add(key(bx, by, bz))) {
                    later.add(new Later(clock + t * length * 0.05, Power.GROW, bx, by, bz));
                }
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    /** Breaks a block and lets {@code dust} specks of it drift off. */
    private void breakAt(int x, int y, int z, int dust) {
        if (!isMatter(world.getBlock(x, y, z))) {
            return;
        }
        VoxelType type = typeAt(x, y, z);
        if (clear(x, y, z)) {
            // From one spot on the block, not all over it, so it comes off in wisps.
            double sx = random.nextDouble();
            double sy = random.nextDouble();
            double sz = random.nextDouble();
            for (int i = 0; i < dust; i++) {
                debris.add(random.nextInt(12) == 0 ? Debris.Kind.CHIP : Debris.Kind.DUST,
                        random.nextInt(4) > 0 ? Debris.loose(type) : type,
                        x + sx + 0.3 * random.nextGaussian(), y + sy + 0.3 * random.nextGaussian(),
                        z + sz + 0.3 * random.nextGaussian(), spread() * 0.25f, 0.8f * random.nextFloat(), spread() * 0.25f);
            }
        }
    }

    /** How open the space at a block is, 0..1: how many ways out of it go 16 blocks without hitting anything. */
    private float openAt(int x, int y, int z) {
        int ways = 0;
        int free = 0;
        for (int d = 0; d < 27; d++) {
            float dx = d % 3 - 1;
            float dy = d / 3 % 3 - 1;
            float dz = d / 9 - 1;
            float n = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (n > 0) {
                ways++;
                free += BlockRaycast.cast(world, x + 0.5f, y + 0.5f, z + 0.5f, dx / n, dy / n, dz / n, 16) == null ? 1 : 0;
            }
        }
        return Math.min(1f, 2.2f * free / ways); // open ground sees half of everything
    }

    private boolean clear(int x, int y, int z) {
        if (!world.setBlock(x, y, z, VoxelType.AIR)) {
            return false;
        }
        changed.at(x, y, z);
        return true;
    }

    private boolean settle(int x, int y, int z, VoxelType type) {
        if (!Debris.givesWay(world.getBlock(x, y, z)) || occupied.at(x, y, z) || !world.setBlock(x, y, z, type)) {
            return false;
        }
        changed.at(x, y, z);
        return true;
    }

    private boolean hasRoom(int x, int y, int z) {
        int block = world.getBlock(x, y, z);
        return (block == VoxelType.AIR.id() || VoxelType.isWater(block) || block == VoxelType.BRINE.id()) && !occupied.at(x, y, z);
    }

    /** Blocks within {@code radius} of one that hang together with it, side to side. */
    private List<int[]> joined(int x, int y, int z, float radius) {
        List<int[]> out = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> open = new ArrayDeque<>();
        open.add(new int[]{x, y, z});
        seen.add(key(x, y, z));
        while (!open.isEmpty()) {
            int[] c = open.poll();
            double d = Math.sqrt(sq(c[0] - x) + sq(c[1] - y) + sq(c[2] - z));
            if (d + 0.8 * random.nextDouble() > radius || !isMatter(world.getBlock(c[0], c[1], c[2]))) {
                continue;
            }
            out.add(c);
            for (int s = 0; s < 6; s++) {
                int[] n = c.clone();
                n[s / 2] += s % 2 == 0 ? 1 : -1;
                if (seen.add(key(n[0], n[1], n[2]))) {
                    open.add(n);
                }
            }
        }
        return out;
    }

    private static boolean isMatter(int block) {
        return block != World.UNLOADED && block != VoxelType.CORE.id()
                && (VoxelType.isSolid(block) || block == VoxelType.FINE.id());
    }

    /** A block's material; for a fine one, that of one of its cubes. */
    private VoxelType typeAt(int x, int y, int z) {
        int block = world.getBlock(x, y, z);
        for (int sub = 0; block == VoxelType.FINE.id() && sub < FineBlocks.CUBES; sub++) {
            int cube = world.getCube(x, y, z, sub);
            if (cube != VoxelType.AIR.id()) {
                return VoxelType.byId(cube);
            }
        }
        return VoxelType.byId(block);
    }

    private byte[] cubesAt(int x, int y, int z) {
        if (world.getBlock(x, y, z) != VoxelType.FINE.id()) {
            return null;
        }
        byte[] cubes = new byte[FineBlocks.CUBES];
        for (int sub = 0; sub < cubes.length; sub++) {
            cubes[sub] = (byte) world.getCube(x, y, z, sub);
        }
        return cubes;
    }

    private float spread() {
        return 5f * (random.nextFloat() - 0.5f);
    }

    private static double sq(double v) {
        return v * v;
    }

    private static long key(int x, int y, int z) {
        return ((long) (x & 0x1FFFFF) << 42) | ((long) (y & 0x1FFFFF) << 21) | (z & 0x1FFFFF);
    }
}
