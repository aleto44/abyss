package com.example.abyss.world.edit;

import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.edit.Habit.Trait;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;

/**
 * The world growing back over what was dug and built, each layer by its {@link Habit}.
 * <p>
 * Each block that will change has a moment it changes at, worked out from the times its own and its
 * neighbours' last changes happened ({@link #next}). Changes are carried out in order of those
 * moments and recorded at them, not at the time the work is done. So a place left behind needs
 * nothing until it loads again; then it runs through what it missed, and comes out as if it
 * had been growing all along.
 * <p>
 * Only edited blocks and the blocks right beside them are ever looked at, and those round something
 * left lying ({@link #lay}). Main thread only.
 */
public final class Regrowth {

    /** Seconds between rounds of growth, so nearby chunks aren't remeshed for every block. */
    private static final double ROUND = 2;
    /** Most blocks looked at in one frame. */
    private static final int BUDGET = 3000;
    /** Longest it works in one frame; the rest goes on in the next. */
    private static final long BUDGET_NANOS = 2_000_000L;
    /** How far growth looks for rock between it and the light. */
    private static final int LIGHT_LOOK = 24;
    /** How far limbs reach, animals come in and roots are felt: nothing else looks further off. */
    private static final int REACH = 8;
    /** Tallest thing a root lifts. */
    private static final int HEAVE_MAX = 24;
    /** Longest a young vine hangs. */
    private static final int VINE = 6;
    private static final int[][] SIDES = GrowthShapes.SIDES;
    private static final int UP = 2;
    private static final int DOWN = 3;

    /** Where growth must wait: somebody stands there. */
    public interface Occupied {
        boolean at(int x, int y, int z);
    }

    /** Told of each block growth changed. */
    public interface Listener {
        void grown(int x, int y, int z);
    }

    /**
     * How a layer covers somebody who lies in it.
     *
     * @param mat     what creeps over them, {@code vine} what winds across it and {@code leaf} what stands out of it
     * @param seconds until they are covered altogether; the ground closes over them after that ({@link #bury})
     */
    public record Cover(Way way, VoxelType mat, VoxelType vine, VoxelType leaf, double seconds) {

        public enum Way {
            /** Moss, leaves and vines; a layer that settles; crystals. */
            STRANDS, CRUST, SHARDS
        }
    }

    /** What growth does to a block. */
    enum Act {
        /** Becomes the type, whole. */
        BECOME,
        /** The first and the second stage of young growth. */
        THIN, THICK,
        /** An animal settles, on the side given. */
        SETTLE,
        /** A limb passes through, along the sides given. */
        REACH,
        /** A root lifts the column of built blocks that starts here. */
        HEAVE
    }

    /**
     * One change to come, to block (x, y, z), which may be a neighbour of the one it was worked
     * out for.
     *
     * @param sides a side, or a bit per side, for the acts that need one
     */
    record Change(int x, int y, int z, Act act, VoxelType type, int sides, double time) {
    }

    private record Event(int x, int y, int z, long key, double time) {
    }

    /** A block to look at; nothing that follows from why can happen before {@code from}. */
    private record Look(int x, int y, int z, double from) {
    }

    private final World world;
    private final WorldEdits edits;
    private final Occupied occupied;
    private final Listener listener;
    private final PriorityQueue<Event> queue = new PriorityQueue<>((a, b) -> Double.compare(a.time, b.time));
    /** When each waiting block is next due; an event at any other time is out of date. */
    private final LongMap<Double> due = new LongMap<>();
    private final ArrayDeque<Look> toLookAt = new ArrayDeque<>();
    private final ArrayDeque<Long> loaded = new ArrayDeque<>();
    /** Blocks round things left lying, and when growth reaches them. */
    private final LongMap<Double> mounds = new LongMap<>();
    /** The mounds as they were when somebody last looked ahead. Never written to again, so another thread may read it. */
    private volatile LongMap<Double> moundsNow = new LongMap<>(1);
    /** Where people keep growth off. */
    private Occupied kept = (x, y, z) -> false;
    private double nextRound;
    private double lastNow;
    private boolean behind;

    public Regrowth(World world, WorldEdits edits, Occupied occupied, Listener listener) {
        this.world = world;
        this.edits = edits;
        this.occupied = occupied;
        this.listener = listener;
    }

    /** Nothing grows from now on where somebody sees to it that it doesn't: there either. */
    public void keepOff(Occupied where) {
        Occupied before = kept;
        kept = (x, y, z) -> before.at(x, y, z) || where.at(x, y, z);
    }

    /** A chunk arrived: what was changed in it, or right beside it, may have growing to do. */
    public void chunkLoaded(long pos) {
        loaded.add(pos);
    }

    /** A block changed by any hand: it and its neighbours are worked out again. */
    public void changed(int x, int y, int z) {
        changed(x, y, z, lastNow);
    }

    private void changed(int x, int y, int z, double from) {
        toLookAt.add(new Look(x, y, z, from));
        for (int[] s : SIDES) {
            toLookAt.add(new Look(x + s[0], y + s[1], z + s[2], from));
        }
    }

    /**
     * Something came to rest, its box {@code width} wide and {@code height} tall on (x, y, z), when
     * the world was {@code since} seconds old: growth closes round it and over it, but not in it.
     */
    public void lay(double x, double y, double z, double width, double height, double since) {
        moundAround(x, y, z, width, height, since, true);
    }

    /** What lay there was moved. What grew round it stays. */
    public void takeUp(double x, double y, double z, double width, double height) {
        moundAround(x, y, z, width, height, 0, false);
    }

    /** How the layer covers whoever lies in a block, or null where nothing grows. */
    public Cover covers(int x, int y, int z) {
        Habit habit = Habit.of(Layer.forY(y));
        if (habit == null || habit.tendril() == null || kept.at(x, y, z)) {
            return null;
        }
        return new Cover(Cover.Way.valueOf(habit.shape().name()), habit.stain() == null ? habit.tendril() : habit.stain(), habit.tendril(), habit.leaf(),
                Habit.BURY * habit.pace() * Habit.DAY);
    }

    /** Growth fills these blocks ({@link #key}) too from a moment on, though something lies in them, where there is ground under them. */
    public void bury(long[] blocks, double since) {
        for (long b : blocks) {
            mounds.put(b, since);
            toLookAt.add(new Look(keyX(b), keyY(b), keyZ(b), since));
        }
    }

    /** It no longer does. What grew there stays. */
    public void unbury(long[] blocks) {
        for (long b : blocks) {
            mounds.remove(b);
        }
    }

    private void moundAround(double x, double y, double z, double width, double height, double since, boolean put) {
        int x0 = (int) Math.floor(x - width / 2);
        int x1 = (int) Math.floor(x + width / 2 - 1e-6);
        int z0 = (int) Math.floor(z - width / 2);
        int z1 = (int) Math.floor(z + width / 2 - 1e-6);
        int y0 = (int) Math.floor(y + 1e-3);
        int top = (int) Math.floor(y + height - 1e-6) + 1;
        for (int by = y0; by <= top; by++) {
            // Over it the mound draws in to a cap.
            int ring = by == top ? 0 : 1;
            for (int bx = x0 - ring; bx <= x1 + ring; bx++) {
                for (int bz = z0 - ring; bz <= z1 + ring; bz++) {
                    boolean inside = by < top && bx >= x0 && bx <= x1 && bz >= z0 && bz <= z1;
                    if (inside) {
                        continue;
                    }
                    long key = key(bx, by, bz);
                    if (!put) {
                        mounds.remove(key);
                    } else {
                        mounds.put(key, since);
                        toLookAt.add(new Look(bx, by, bz, since));
                    }
                }
            }
        }
    }

    /** Lets everything within {@code radius} of a point live through {@code seconds} at once. */
    public void hurry(int x, int y, int z, int radius, double seconds) {
        for (int dy = -radius; dy <= radius; dy++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    WorldEdits.Edit edit = dx * dx + dy * dy + dz * dz > radius * radius ? null
                            : edits.get(x + dx, y + dy, z + dz);
                    if (edit != null) {
                        edit.time -= seconds;
                        changed(x + dx, y + dy, z + dz, lastNow - seconds);
                    }
                }
            }
        }
    }

    /** The same rules for a copy of part of the world: with what lies about in it, and what is kept off, as they are here ({@link Foresight}). Nobody stands in its way. */
    Regrowth onCopy(World copy, WorldEdits copied, double now, Listener listener) {
        Regrowth r = new Regrowth(copy, copied, (x, y, z) -> false, listener);
        r.kept = kept;
        r.lastNow = now;
        for (LongMap.Entry<Double> m : new LongMap.Entries<Double>(moundsNow)) {
            r.mounds.put(m.key, m.value);
            r.toLookAt.add(new Look(keyX(m.key), keyY(m.key), keyZ(m.key), m.value));
        }
        return r;
    }

    /** Grows everything due by then without a pause, or until so many nanoseconds are up. */
    void finish(double then, long until) {
        do {
            update(then);
        } while (behind && System.nanoTime() < until);
    }

    /** What growth will have made of a place some days from now ({@link Foresight}), within {@code reach} of a block. */
    public Foresight foresee(int x, int y, int z, int reach) {
        LongMap<Double> lying = new LongMap<>(Math.max(1, mounds.size * 2));
        lying.putAll(mounds);
        moundsNow = lying;
        return Foresight.of(world, edits, this, x, y, z, reach);
    }

    /** Blocks waiting to change. */
    public int waiting() {
        return due.size;
    }

    /** Grows everything due by {@code now}, the world's age, or as much as fits in a frame. */
    public void update(double now) {
        lastNow = now;
        if (!behind && now < nextRound) {
            return;
        }
        nextRound = now + ROUND;
        int budget = BUDGET;
        long until = System.nanoTime() + BUDGET_NANOS;
        while (budget > 0 && ((budget & 15) != 0 || System.nanoTime() < until)) {
            if (!toLookAt.isEmpty()) {
                schedule(toLookAt.poll());
                budget--;
            } else if (!loaded.isEmpty()) {
                lookOver(loaded.poll());
                budget--;
            } else if (!queue.isEmpty() && queue.peek().time <= now) {
                run(queue.poll(), now);
                budget--;
            } else {
                behind = false;
                return;
            }
        }
        behind = true;
    }

    private void run(Event e, double now) {
        Double when = due.get(e.key);
        if (when == null || when != e.time) {
            return;
        }
        due.remove(e.key);
        Change change = next(e.x, e.y, e.z);
        if (change == null) {
            return;
        }
        if (change.time > e.time) {
            put(e.x, e.y, e.z, change.time); // not yet, or others go first
        } else if (blocked(change)) {
            put(e.x, e.y, e.z, now + ROUND);
        } else {
            carryOut(change, e.time);
            toLookAt.add(new Look(e.x, e.y, e.z, e.time));
        }
    }

    /** Whether somebody stands where a change would put something. */
    private boolean blocked(Change c) {
        if (c.act != Act.HEAVE) {
            return c.type != VoxelType.AIR && occupied.at(c.x, c.y, c.z);
        }
        for (int y = c.y; y <= columnTop(c.x, c.y, c.z) + 1; y++) {
            if (occupied.at(c.x, y, c.z)) {
                return true;
            }
        }
        return false;
    }

    private void carryOut(Change c, double time) {
        Habit habit = Habit.of(Layer.forY(c.y));
        switch (c.act) {
            case BECOME -> set(c.x, c.y, c.z, c.type, null,
                    habit.has(Trait.GRAFTS) && c.type == VoxelType.BARK ? WorldEdits.GRAFTED : WorldEdits.GROWN, time);
            case THIN -> set(c.x, c.y, c.z, c.type,
                    GrowthShapes.growth(habit, c.x, c.y, c.z, heldBy(c.x, c.y, c.z), hasRoof(c.x, c.y, c.z), false), WorldEdits.THIN, time);
            case THICK -> set(c.x, c.y, c.z, c.type,
                    GrowthShapes.growth(habit, c.x, c.y, c.z, heldBy(c.x, c.y, c.z), hasRoof(c.x, c.y, c.z), true), WorldEdits.THICK, time);
            case SETTLE -> set(c.x, c.y, c.z, c.type, GrowthShapes.limpet(c.x, c.y, c.z, c.sides), WorldEdits.TENANT, time);
            case REACH -> set(c.x, c.y, c.z, c.type, GrowthShapes.limb(c.type, c.x, c.y, c.z, c.sides, 0.3f),
                    WorldEdits.GRAFTED, time);
            case HEAVE -> {
                for (int y = columnTop(c.x, c.y, c.z); y >= c.y; y--) {
                    WorldEdits.Edit moved = edits.get(c.x, y, c.z);
                    set(c.x, y + 1, c.z, VoxelType.byId(moved.now), moved.cubes, moved.stage, time);
                }
                set(c.x, c.y, c.z, VoxelType.BARK, null, WorldEdits.HEAVED, time);
            }
        }
    }

    private void set(int x, int y, int z, VoxelType type, byte[] cubes, int stage, double time) {
        if (world.change(x, y, z, type, cubes, stage, time)) {
            changed(x, y, z, time);
            listener.grown(x, y, z);
        } else {
            edits.restamp(x, y, z, stage, time); // already that block: only what it counts as changes
        }
    }

    /** Bit per side with something to hold on to. */
    private int heldBy(int x, int y, int z) {
        int held = 0;
        for (int s = 0; s < 6; s++) {
            int block = world.getBlock(x + SIDES[s][0], y + SIDES[s][1], z + SIDES[s][2]);
            held |= block != World.UNLOADED && VoxelType.isSolid(block) ? 1 << s : 0;
        }
        return held;
    }

    /** Whether something solid is close enough above for a vine to hang from. */
    private boolean hasRoof(int x, int y, int z) {
        for (int k = 1; k <= VINE; k++) {
            int block = world.getBlock(x, y + k, z);
            if (block != World.UNLOADED && VoxelType.isSolid(block)) {
                return true;
            }
        }
        return false;
    }

    private void schedule(Look look) {
        Change change = next(look.x, look.y, look.z);
        if (change != null) {
            double time = Math.max(change.time, look.from);
            Double when = due.get(key(look.x, look.y, look.z));
            if (when == null || time < when) {
                put(look.x, look.y, look.z, time);
            }
        }
    }

    private void put(int x, int y, int z, double time) {
        long key = key(x, y, z);
        due.put(key, time);
        queue.add(new Event(x, y, z, key, time));
    }

    /** Looks at a loaded chunk's edits, and at its neighbours' edits near the side they share. */
    private void lookOver(long pos) {
        int cx = ChunkPos.x(pos);
        int cy = ChunkPos.y(pos);
        int cz = ChunkPos.z(pos);
        for (int sy = -1; sy <= 1; sy++) {
            for (int sz = -1; sz <= 1; sz++) {
                for (int sx = -1; sx <= 1; sx++) {
                    lookOver(cx + sx, cy + sy, cz + sz, sx, sy, sz);
                }
            }
        }
    }

    private void lookOver(int cx, int cy, int cz, int sx, int sy, int sz) {
        long pos = ChunkPos.pack(cx, cy, cz);
        IntMap<WorldEdits.Edit> list = edits.in(pos);
        if (list == null || world.getChunk(pos) == null) {
            return;
        }
        for (IntMap.Entry<WorldEdits.Edit> e : new IntMap.Entries<WorldEdits.Edit>(list)) {
            int x = e.key & Chunk.MASK;
            int y = e.key >> 10;
            int z = (e.key >> Chunk.SHIFT) & Chunk.MASK;
            if (nearFace(x, sx) && nearFace(y, sy) && nearFace(z, sz)) {
                changed(cx * Chunk.SIZE + x, cy * Chunk.SIZE + y, cz * Chunk.SIZE + z, 0);
            }
        }
    }

    /** Near enough to the face a neighbour on side {@code s} shares with the chunk that loaded to look into it. */
    private static boolean nearFace(int local, int s) {
        return s == 0 || (s > 0 ? local <= REACH : local >= Chunk.MASK - REACH);
    }

    /**
     * What a block does next and when, as things stand, or null if it stays as it is. Depends only
     * on what is within {@value #REACH} blocks and, in some layers, on the way to the light.
     */
    Change next(int x, int y, int z) {
        Habit habit = Habit.of(Layer.forY(y));
        int block = world.getBlock(x, y, z);
        if (habit == null || block == World.UNLOADED || kept.at(x, y, z)) {
            return null;
        }
        WorldEdits.Edit edit = edits.get(x, y, z);
        if (edit != null && edit.was == VoxelType.FINE.id() && Layer.forY(y) == Layer.THE_THROAT) {
            return null; // a strand of a net, out in the air: only who spun it mends it
        }
        if (habit.has(Trait.REWRITES)) {
            return edit == null || !edit.wasOpen() || !VoxelType.isSolid(edit.now) ? null : rewrite(habit, edit, x, y, z);
        }
        Double lying = mounds.size == 0 ? null : mounds.get(key(x, y, z));
        boolean air = block == VoxelType.AIR.id();
        if (edit == null && !air && (habit.stain() == null || !Habit.isRock(block))) {
            return null;
        }
        double alive = Double.POSITIVE_INFINITY;
        double aliveEdit = Double.POSITIVE_INFINITY;
        double hole = Double.POSITIVE_INFINITY;
        boolean mouth = false;
        int openSides = 0;
        for (int[] s : SIDES) {
            int nx = x + s[0];
            int ny = y + s[1];
            int nz = z + s[2];
            int n = world.getBlock(nx, ny, nz);
            if (n == World.UNLOADED) {
                return null; // looked at again when it loads
            }
            WorldEdits.Edit ne = edits.get(nx, ny, nz);
            if (isLiving(habit, n, ne, nx, ny, nz)) {
                alive = Math.min(alive, ne == null ? 0 : ne.time);
                aliveEdit = Math.min(aliveEdit, ne == null ? Double.POSITIVE_INFINITY : ne.time);
            }
            if (ne != null && isHole(habit, ne)) {
                hole = Math.min(hole, ne.time);
            }
            mouth |= ne == null && n == VoxelType.AIR.id();
            openSides += VoxelType.isSolid(n) || n == VoxelType.FINE.id() ? 0 : 1;
        }
        boolean fed = alive != Double.POSITIVE_INFINITY;

        // Air that was always open: only round something lying there, or inside what was built.
        if (air && (edit == null || edit.wasOpen())) {
            double cleared = edit == null ? Double.NEGATIVE_INFINITY : edit.time; // some lay there before the world began
            if (lying != null && (world.getBlock(x, y - 1, z) != VoxelType.AIR.id() || occupied.at(x, y - 1, z))) {
                return new Change(x, y, z, Act.THIN, habit.tendril(), 0,
                        Math.max(lying, cleared) + days(habit, Habit.BURY, x, y, z, 15));
            }
            if (aliveEdit != Double.POSITIVE_INFINITY && isRoom(x, y, z)) {
                return new Change(x, y, z, Act.THIN, habit.tendril(), 0,
                        Math.max(aliveEdit, cleared) + days(habit, Habit.TENDRIL * dark(habit, x, y, z), x, y, z, 2));
            }
            return null;
        }
        if (edit == null) {
            return fed && hole != Double.POSITIVE_INFINITY
                    ? become(x, y, z, habit.stain(), Math.max(alive, hole) + days(habit, Habit.STAIN, x, y, z, 1))
                    : null;
        }
        if (isHole(habit, edit)) {
            double dark = fed || mouth ? dark(habit, x, y, z) : 1;
            double time = Double.POSITIVE_INFINITY;
            if (fed) {
                time = Math.max(alive, edit.time) + days(habit, Habit.TENDRIL * dark, x, y, z, 2);
            }
            if (mouth) {
                time = Math.min(time, edit.time + days(habit, Habit.SEED * dark, x, y, z, 3));
            }
            if (air && lying != null && world.getBlock(x, y - 1, z) != VoxelType.AIR.id()) {
                time = Math.min(time, Math.max(lying, edit.time) + days(habit, Habit.BURY, x, y, z, 15)); // round what lies in a hole too
            }
            if (air && habit.has(Trait.LIMPETS) && chance(x, y, z, 13) < 0.3) {
                double settles = edit.time + Habit.TENANT * Habit.DAY * (0.5 + chance(x, y, z, 14));
                int side = settles < time ? sideToSettleOn(x, y, z) : -1;
                if (side >= 0) {
                    return new Change(x, y, z, Act.SETTLE, VoxelType.SHELL, side, settles);
                }
            }
            // Young growth is made of small cubes, which can't stand in water: there it is whole blocks.
            return time == Double.POSITIVE_INFINITY ? null
                    : new Change(x, y, z, air ? Act.THIN : Act.BECOME, habit.tendril(), 0, time);
        }
        if (edit.stage == WorldEdits.THIN) {
            return new Change(x, y, z, Act.THICK, habit.tendril(), 0,
                    edit.time + days(habit, Habit.BODY * Habit.THIN_SHARE, x, y, z, 4));
        }
        if (edit.stage == WorldEdits.THICK) {
            return become(x, y, z, body(habit, x, y, z),
                    edit.time + days(habit, Habit.BODY * (1 - Habit.THIN_SHARE), x, y, z, 5));
        }
        if (edit.stage == WorldEdits.GRAFTED && edit.cubes != null) {
            return become(x, y, z, VoxelType.BARK, edit.time + days(habit, Habit.BODY, x, y, z, 5));
        }
        if (edit.now == habit.tendril().id()) {
            VoxelType body = body(habit, x, y, z);
            return body == habit.tendril() ? null
                    : become(x, y, z, body, edit.time + days(habit, Habit.BODY, x, y, z, 5));
        }
        if (edit.stage != WorldEdits.BY_HAND || !VoxelType.isSolid(edit.now)) {
            return null;
        }
        return built(habit, edit, x, y, z, fed, alive, openSides);
    }

    /** What happens to a block somebody put down. */
    private Change built(Habit habit, WorldEdits.Edit edit, int x, int y, int z, boolean fed, double alive, int openSides) {
        double holds = habit.holds(edit.now);
        Change heave = habit.has(Trait.HEAVES) && edit.wasOpen() ? heave(habit, edit, x, y, z) : null;
        if (holds == 0) {
            return heave; // nothing eats it, but a root can still lift it
        }
        // What has packed itself round somebody lying there is out of the wind.
        if (habit.has(Trait.SCOURS) && edit.wasOpen() && openSides >= 3 && mounds.get(key(x, y, z)) == null) {
            return become(x, y, z, VoxelType.byId(edit.was), edit.time + days(habit, Habit.SCOUR * holds, x, y, z, 6));
        }
        if (habit.isLiving(edit.now)) {
            return heave;
        }
        if (habit.has(Trait.GRAFTS) && edit.wasOpen()) {
            return fed ? become(x, y, z, VoxelType.BARK, Math.max(alive, edit.time) + days(habit, Habit.TAKE, x, y, z, 7))
                    : reach(habit, edit, x, y, z);
        }
        if (!fed) {
            return heave;
        }
        double taken = Math.max(alive, edit.time) + days(habit, Habit.TAKE * holds, x, y, z, 7);
        return heave != null && heave.time < taken ? heave : new Change(x, y, z, Act.THIN, habit.tendril(), 0, taken);
    }

    private static Change become(int x, int y, int z, VoxelType type, double time) {
        return new Change(x, y, z, Act.BECOME, type, 0, time);
    }

    /** Whatever is put down in the Source turns into something else, and in the end into nothing. */
    private Change rewrite(Habit habit, WorldEdits.Edit edit, int x, int y, int z) {
        VoxelType[] into = habit.body();
        int pick = (int) (chance(x, y, z, 1000 + (int) (edit.time % 1e6)) * into.length);
        if (into[pick].id() == edit.now) {
            pick = (pick + 1) % into.length;
        }
        return become(x, y, z, into[pick], edit.time + days(habit, Habit.REWRITE, x, y, z, 6));
    }

    /**
     * A root under the ground lifting what was built on it: this block and everything built on top
     * of it go up by one, in patches, so floors tilt and walls crack. Each patch lifts one to three times.
     */
    private Change heave(Habit habit, WorldEdits.Edit edit, int x, int y, int z) {
        int px = Math.floorDiv(x, 3);
        int pz = Math.floorDiv(z, 3);
        if (chance(px, 0, pz, 12) > 0.6) {
            return null;
        }
        int lifted = 0;
        WorldEdits.Edit below = edits.get(x, y - 1, z);
        double time = edit.time;
        while (below != null && below.stage == WorldEdits.HEAVED) {
            time = Math.max(time, below.time);
            lifted++;
            below = edits.get(x, y - 1 - lifted, z);
        }
        if (below != null && below.wasOpen() || lifted >= 1 + (int) (chance(px, 1, pz, 12) * 3)) {
            return null; // it stands on something built, or this root has done what it will
        }
        boolean root = lifted > 0;
        for (int k = 1; k <= REACH && !root; k++) {
            int ground = world.getBlock(x, y - k, z);
            if (ground == World.UNLOADED || !VoxelType.isSolid(ground) && ground != VoxelType.FINE.id()) {
                return null;
            }
            root = ground == VoxelType.BARK.id();
        }
        if (!root || world.getBlock(x, columnTop(x, y, z) + 1, z) != VoxelType.AIR.id()) {
            return null;
        }
        return new Change(x, y, z, Act.HEAVE, VoxelType.BARK, 0, time + days(habit, Habit.HEAVE, px, lifted, pz, 16));
    }

    /** The highest of the blocks built one on another from (x, y, z) up. */
    private int columnTop(int x, int y, int z) {
        int top = y;
        while (top < y + HEAVE_MAX) {
            WorldEdits.Edit edit = edits.get(x, top + 1, z);
            if (edit == null || edit.now == VoxelType.AIR.id() || !edit.wasOpen()) {
                break;
            }
            top++;
        }
        return top;
    }

    /**
     * A limb growing towards a block that was built in the open: from the nearest living thing in a
     * clear line within {@value #REACH} blocks, a block at a time. A limb on its way is itself the
     * nearest living thing. Only some blocks are reached for, so a platform gets a limb here and there.
     */
    private Change reach(Habit habit, WorldEdits.Edit edit, int x, int y, int z) {
        if (chance(x, y, z, 11) > 0.25) {
            return null;
        }
        List<int[]> best = null;
        for (int d = 0; d < 27; d++) {
            List<int[]> way = d == 13 ? null
                    : wayToLiving(habit, x, y, z, new int[]{d % 3 - 1, d / 9 - 1, d / 3 % 3 - 1});
            if (way != null && (best == null || way.size() < best.size())) {
                best = way;
            }
        }
        if (best == null) {
            return null;
        }
        // From the living end: the way runs from the block to it, both ends included.
        int[] from = best.getLast();
        int[] tip = best.get(best.size() - 2);
        int[] on = best.get(best.size() - 3);
        WorldEdits.Edit root = edits.get(from[0], from[1], from[2]);
        WorldEdits.Edit cleared = edits.get(tip[0], tip[1], tip[2]);
        double time = Math.max(edit.time, Math.max(root == null ? 0 : root.time, cleared == null ? 0 : cleared.time));
        return new Change(tip[0], tip[1], tip[2], Act.REACH, VoxelType.BARK, 1 << side(tip, from) | 1 << side(tip, on),
                time + days(habit, Habit.REACH, tip[0], tip[1], tip[2], 17));
    }

    /** Blocks from (x, y, z), touching side to side, to the first living one that way, or null. */
    private List<int[]> wayToLiving(Habit habit, int x, int y, int z, int[] step) {
        List<int[]> way = new ArrayList<>();
        int[] at = {x, y, z};
        way.add(at.clone());
        for (int k = 0; k < REACH; k++) {
            for (int axis = 0; axis < 3; axis++) {
                if (step[axis] == 0) {
                    continue;
                }
                at[axis] += step[axis];
                way.add(at.clone());
                int block = world.getBlock(at[0], at[1], at[2]);
                if (block == World.UNLOADED) {
                    return null;
                }
                if (isLiving(habit, block, edits.get(at[0], at[1], at[2]), at[0], at[1], at[2])) {
                    return way.size() < 3 ? null : way;
                }
                if (block != VoxelType.AIR.id()) {
                    return null;
                }
            }
        }
        return null;
    }

    private static int side(int[] from, int[] to) {
        for (int s = 0; s < 6; s++) {
            if (from[0] + SIDES[s][0] == to[0] && from[1] + SIDES[s][1] == to[1] && from[2] + SIDES[s][2] == to[2]) {
                return s;
            }
        }
        throw new IllegalArgumentException("Not side by side");
    }

    /** Where a limpet could sit in a hollow it can get into, or -1. */
    private int sideToSettleOn(int x, int y, int z) {
        int held = heldBy(x, y, z);
        if (held == 0) {
            return -1;
        }
        boolean open = false;
        for (int s = 0; s < 6 && !open; s++) {
            for (int k = 1; k <= REACH; k++) {
                int bx = x + SIDES[s][0] * k;
                int by = y + SIDES[s][1] * k;
                int bz = z + SIDES[s][2] * k;
                if (world.getBlock(bx, by, bz) != VoxelType.AIR.id()) {
                    break;
                }
                if (edits.get(bx, by, bz) == null) {
                    open = true;
                    break;
                }
            }
        }
        if (!open) {
            return -1;
        }
        int pick = (int) (chance(x, y, z, 18) * Integer.bitCount(held));
        for (int s = 0; s < 6; s++) {
            if ((held & 1 << s) != 0 && pick-- == 0) {
                return s;
            }
        }
        return -1;
    }

    /**
     * Whether open air is inside something built: a built roof over it, and something on at least
     * three of its four sides.
     */
    private boolean isRoom(int x, int y, int z) {
        int[] roof = firstBlock(x, y, z, UP);
        WorldEdits.Edit edit = roof == null ? null : edits.get(roof[0], roof[1], roof[2]);
        if (edit == null || !edit.wasOpen() || !VoxelType.isSolid(edit.now)) { // what delvers build is overgrown from outside (build/)
            return false;
        }
        int walls = 0;
        for (int s = 0; s < 6; s++) {
            walls += s != UP && s != DOWN && firstBlock(x, y, z, s) != null ? 1 : 0;
        }
        return walls >= 3;
    }

    /** The first block that isn't air on a side, within {@value #REACH}, or null. */
    private int[] firstBlock(int x, int y, int z, int side) {
        for (int k = 1; k <= REACH; k++) {
            int bx = x + SIDES[side][0] * k;
            int by = y + SIDES[side][1] * k;
            int bz = z + SIDES[side][2] * k;
            int block = world.getBlock(bx, by, bz);
            if (block == World.UNLOADED) {
                return null;
            }
            if (block != VoxelType.AIR.id()) {
                return new int[]{bx, by, bz};
            }
        }
        return null;
    }

    /** Whether growth can spread from a block. Of fine ones, those with something living in them. */
    private boolean isLiving(Habit habit, int block, WorldEdits.Edit edit, int x, int y, int z) {
        if (block != VoxelType.FINE.id()) {
            return habit.isLiving(block);
        }
        if (edit != null) {
            return edit.stage != WorldEdits.TENANT;
        }
        for (int sub = 0; sub < FineBlocks.CUBES; sub++) {
            if (habit.isLiving(world.getCube(x, y, z, sub))) {
                return true;
            }
        }
        return false;
    }

    private double dark(Habit habit, int x, int y, int z) {
        return habit.has(Trait.TOWARD_LIGHT) && !seesShaft(x, y, z) ? Habit.DARK : 1;
    }

    /** What a tendril thickens into: the same in patches a few blocks across, and grass on open soil. */
    private VoxelType body(Habit habit, int x, int y, int z) {
        // Each block strays up to two blocks before it picks its patch, so patches have ragged edges.
        int px = Math.floorDiv(x + (int) (chance(x, y, z, 8) * 3), 5);
        int py = Math.floorDiv(y + (int) (chance(x, y, z, 9) * 3), 4);
        int pz = Math.floorDiv(z + (int) (chance(x, y, z, 10) * 3), 5);
        VoxelType body = habit.body()[(int) (chance(px, py, pz, 4) * habit.body().length)];
        boolean underSky = world.getBlock(x, y + 1, z) == VoxelType.AIR.id();
        return body == VoxelType.DIRT && underSky ? VoxelType.GRASS : body;
    }

    /** Ground that was dug or blasted out and is still open. */
    private static boolean isHole(Habit habit, WorldEdits.Edit edit) {
        return habit.isOpen(edit.now) && !edit.wasOpen();
    }

    /** Whether light from the shaft gets here: level from its middle, or slanting down from above it. */
    private boolean seesShaft(int x, int y, int z) {
        return clearTowardsShaft(x, y, z, 0) || clearTowardsShaft(x, y, z, 1);
    }

    private boolean clearTowardsShaft(int x, int y, int z, int rise) {
        double length = Math.sqrt((double) x * x + (double) z * z);
        for (int i = 1; i <= Math.min(LIGHT_LOOK, length); i++) {
            int block = world.getBlock((int) Math.floor(x + 0.5 - x / length * i), y + rise * i,
                    (int) Math.floor(z + 0.5 - z / length * i));
            if (block == World.UNLOADED) {
                return true;
            }
            if (VoxelType.isOpaque(block)) {
                return false;
            }
        }
        return true;
    }

    /** Seconds a step takes here: the layer's pace, and half to one and a half times as long by chance. */
    private static double days(Habit habit, double days, int x, int y, int z, int step) {
        return days * habit.pace() * Habit.DAY * (0.5 + chance(x, y, z, step));
    }

    /** 0 to 1, the same every time for a block and step. */
    static double chance(int x, int y, int z, int step) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L ^ step * 0xD6E8FEB86659FD93L;
        h = (h ^ (h >>> 32)) * 0xD6E8FEB86659FD93L;
        h = (h ^ (h >>> 32)) * 0xD6E8FEB86659FD93L;
        return ((h ^ (h >>> 32)) >>> 11) * 0x1p-53;
    }

    /** A block as one number, for {@link #bury}. */
    public static long key(int x, int y, int z) {
        return ((long) (x & 0x1FFFFF) << 42) | ((long) (y & 0x1FFFFF) << 21) | (z & 0x1FFFFF);
    }

    public static int keyX(long key) {
        return (int) (key << 1 >> 43);
    }

    public static int keyY(long key) {
        return (int) (key << 22 >> 43);
    }

    public static int keyZ(long key) {
        return (int) (key << 43 >> 43);
    }
}
