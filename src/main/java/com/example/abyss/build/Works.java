package com.example.abyss.build;

import com.badlogic.gdx.utils.LongArray;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.World;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everything delvers have built. Each {@link Work} is a thing of its own that knows its quarter cubes; those are put into the
 * world's {@code FINE} blocks, so that collision, light, looking at them and saving need to know nothing about it. What was in such a
 * block before is kept here and comes back when the last work is gone from it.
 * <p>
 * All of it has to reach rock: works that touch hold each other, and those that no longer have a way to anything solid that
 * isn't built fall ({@link #tick}). Main thread only.
 */
public final class Works {

    /** What the rest of the game has to do about it. */
    public interface Events {
        /** A block isn't what it was. */
        void changed(int x, int y, int z);

        /** Something fell or was broken, and is gone. */
        void fell(Work w);

        /** Whether somebody or something is in the way of a cube, so that a door can't move there. */
        boolean inTheWay(double x, double y, double z);

        /** A lift goes up or down by a quarter block: whoever is on it goes along. */
        void rides(Work lift, int up);
    }

    /** One of the world's blocks with something built in it. */
    private static final class Under {
        /** Its cubes before anything was. */
        final byte[] base;
        final List<Work> works = new ArrayList<>(2);
        /** Its chunk wasn't there to be changed. */
        boolean late;

        Under(byte[] base) {
            this.base = base;
        }
    }

    /** What holds a work: whether it touches something that isn't built, and which others it touches. */
    private static final class Ties {
        boolean rock;
        final Set<Work> to = new HashSet<>();
    }

    /** What somebody looks at: a cube, how far off, the face it is met at, and the work it is part of, or null. */
    public record Look(long cube, double far, int nx, int ny, int nz, Work work) {
    }

    /** Less than this much of it left, and it falls apart. */
    private static final double HOLDS_TOGETHER = 0.6;
    /** Seconds a door takes for a quarter of its way. */
    private static final float SWINGS = 0.09f;
    static final int OPEN = 4;
    /** And a lift for a quarter block, by hand. */
    private static final float CRANKS = 0.18f;

    final World world;
    private final Events events;
    private final Map<Integer, Work> all = new LinkedHashMap<>();
    private final LongMap<Under> blocks = new LongMap<>();
    private final Map<Work, Ties> ties = new HashMap<>();
    /** Whose ties have to be looked at again. */
    private final Set<Work> loose = new HashSet<>();
    private final List<Work> swinging = new ArrayList<>();
    private final List<Work> doors = new ArrayList<>();
    private final LongArray late = new LongArray();
    private final LongMap<Long> barred = new LongMap<>();
    private int next = 1;
    private float since;
    /** They are changing blocks themselves. */
    private boolean busy;
    private int changes;

    public Works(World world, Events events) {
        this.world = world;
        this.events = events;
    }

    public Collection<Work> all() {
        return all.values();
    }

    public Work byId(int id) {
        return all.get(id);
    }

    // ------------------------------------------------------------------ what is where

    /** Another number whenever something built has come, gone or got another shape. */
    int changes() {
        return changes;
    }

    /** Whether anything built is in a block ({@link Cubes#key} of it). */
    boolean at(long block) {
        return blocks.containsKey(block);
    }

    public boolean at(int x, int y, int z) {
        return blocks.containsKey(Cubes.key(x, y, z));
    }

    /** What a cube is part of, or null. */
    public Work of(long cube) {
        Under u = blocks.get(Cubes.block(cube));
        if (u != null) {
            for (Work w : u.works) {
                if (w.cubes.has(cube)) {
                    return w;
                }
            }
        }
        return null;
    }

    /** What is built in a block. */
    List<Work> in(int x, int y, int z) {
        Under u = blocks.get(Cubes.key(x, y, z));
        return u == null ? List.of() : u.works;
    }

    /** The open cubes of a block that nothing bigger than a hand gets through: a window's, between its bars. */
    long shut(long block) {
        return barred.get(block, 0L);
    }

    /** Works out again which doors there are, and which openings have bars in them: a block may have nothing else in it. */
    private void bars() {
        changes++;
        barred.clear();
        doors.clear();
        for (Work w : all.values()) {
            if (w.sort == Work.Sort.DOOR) {
                doors.add(w);
            }
            for (int i = 0; w.sort == Work.Sort.WINDOW && i < w.hole.size(); i++) {
                long c = w.hole.at.get(i);
                long b = Cubes.block(c);
                barred.put(b, barred.get(b, 0L) | 1L << FineBlocks.sub(Cubes.x(c) & 3, Cubes.y(c) & 3, Cubes.z(c) & 3));
            }
        }
    }

    static long cube(long block, int sub) {
        return Cubes.key(Cubes.x(block) * 4 + (sub & 3), Cubes.y(block) * 4 + (sub >> 4), Cubes.z(block) * 4 + (sub >> 2 & 3));
    }

    /** What the world has at a cube. */
    int world(long cube) {
        return world(Cubes.x(cube), Cubes.y(cube), Cubes.z(cube));
    }

    int world(int x, int y, int z) {
        return world.getCube(x >> 2, y >> 2, z >> 2, FineBlocks.sub(x & 3, y & 3, z & 3));
    }

    /** Whether something can be put where a cube is: it is air, in a block that can be made of cubes. */
    boolean free(int x, int y, int z) {
        int id = world.getBlock(x >> 2, y >> 2, z >> 2);
        return id == VoxelType.AIR.id() || id == VoxelType.FINE.ordinal() && world(x, y, z) == VoxelType.AIR.id();
    }

    /** The first solid cube along a look, up to so many blocks off; null if there is none. */
    public Look look(double x, double y, double z, double dx, double dy, double dz, double reach) {
        double[] o = {x * 4, y * 4, z * 4};
        double[] d = {dx, dy, dz};
        int[] c = new int[3];
        int[] step = new int[3];
        double[] next = new double[3];
        double[] each = new double[3];
        for (int k = 0; k < 3; k++) {
            c[k] = (int) Math.floor(o[k]);
            step[k] = d[k] > 0 ? 1 : -1;
            each[k] = d[k] == 0 ? Double.MAX_VALUE : Math.abs(1 / d[k]);
            next[k] = d[k] == 0 ? Double.MAX_VALUE : (d[k] > 0 ? c[k] + 1 - o[k] : o[k] - c[k]) * each[k];
        }
        int by = -1;
        double t = 0;
        while (t <= reach * 4) {
            int id = world(c[0], c[1], c[2]);
            if (id == World.UNLOADED) {
                return null;
            }
            if (by >= 0 && VoxelType.isSolid(id)) {
                long cube = Cubes.key(c[0], c[1], c[2]);
                return new Look(cube, t / 4, by == 0 ? -step[0] : 0, by == 1 ? -step[1] : 0, by == 2 ? -step[2] : 0, of(cube));
            }
            by = next[0] < next[1] && next[0] < next[2] ? 0 : next[1] < next[2] ? 1 : 2;
            t = next[by];
            next[by] += each[by];
            c[by] += step[by];
        }
        return null;
    }

    /** All the doors, hatches and shutters. */
    public List<Work> doors() {
        return doors;
    }

    /** The door to walk through whose opening a point is in, however it stands; null for none. */
    public Work doorway(double x, double y, double z) {
        for (Work w : doors) {
            if (Math.abs(w.ax - x) < 16 && Math.abs(w.az - z) < 16 && w.upright() && w.hole.has(Cubes.key((int) Math.floor(x * 4), (int) Math.floor(y * 4), (int) Math.floor(z * 4)))) {
                return w;
            }
        }
        return null;
    }

    /** The open door or window's hole a look goes through, nearer than so far; null for none. */
    public Work through(double x, double y, double z, double dx, double dy, double dz, double reach) {
        for (Work w : all.values()) {
            if (w.sort == Work.Sort.DOOR && Math.abs(w.ax - x) + Math.abs(w.az - z) < 60) {
                double t = w.plane.meets(x, y, z, dx, dy, dz);
                if (t < Math.min(reach, 3.6) && Shapes.within(w, Cubes.key((int) Math.floor((x + dx * t) * 4), (int) Math.floor((y + dy * t) * 4), (int) Math.floor((z + dz * t) * 4)))) {
                    return w;
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ building and taking down

    /** Puts something up. It has to have been made for how the world is now ({@link Shapes}). */
    public Work add(Work w) {
        w.id = next++;
        w.whole = w.cubes.size();
        w.tended = world.age();
        all.put(w.id, w);
        enter(w, touched(w));
        bars();
        if (w.sort == Work.Sort.STAIR && w.wants != w.swing) {
            swinging.add(w);
        }
        return w;
    }

    /** Takes something down, and what is cut into it or grows on it with it. All that went. */
    public List<Work> remove(Work w) {
        return remove(w, true);
    }

    private List<Work> remove(Work w, boolean closes) {
        List<Work> gone = new ArrayList<>();
        for (Work o : List.copyOf(all.values())) {
            if (o.sort.on() && o.in == w.id) {
                gone.addAll(remove(o, false));
            }
        }
        gone.add(w);
        leave(w);
        Work in = closes && w.sort.opens() ? all.get(w.in) : null;
        if (in != null) { // the wall closes again
            Shapes.close(this, in, w);
        }
        return gone;
    }

    private void leave(Work w) {
        all.remove(w.id);
        Ties t = ties.remove(w);
        if (t != null) {
            for (Work o : t.to) {
                loose.add(o);
            }
        }
        loose.remove(w);
        swinging.remove(w);
        bars();
        LongArray in = touched(w);
        for (int i = 0; i < in.size; i++) {
            Under u = blocks.get(in.get(i));
            if (u != null) {
                u.works.remove(w);
                compose(in.get(i), u);
            }
        }
        since = 1;
    }

    /** Something's cubes are about to be others. What is to be done with them is done in between. */
    void reshape(Work w, Runnable how) {
        LongArray before = touched(w);
        how.run();
        LongArray after = touched(w);
        for (int i = 0; i < before.size; i++) {
            Under u = blocks.get(before.get(i));
            if (u != null) {
                u.works.remove(w);
            }
        }
        enter(w, after);
        for (int i = 0; i < before.size; i++) {
            Under u = blocks.get(before.get(i));
            if (u != null && !u.works.contains(w)) {
                compose(before.get(i), u);
            }
        }
    }

    private void enter(Work w, LongArray in) {
        for (int i = 0; i < in.size; i++) {
            long b = in.get(i);
            Under u = blocks.get(b);
            if (u == null) {
                u = new Under(cubes(b));
                blocks.put(b, u);
            }
            if (!u.works.contains(w)) {
                u.works.add(w);
            }
            compose(b, u);
        }
        loose.add(w);
        since = 1;
    }

    /** The blocks something has cubes in. */
    private static LongArray touched(Work w) {
        LongArray out = new LongArray();
        LongMap<Boolean> seen = new LongMap<>();
        for (int i = 0; i < w.cubes.size(); i++) {
            long b = Cubes.block(w.cubes.at.get(i));
            if (seen.put(b, Boolean.TRUE) == null) {
                out.add(b);
            }
        }
        return out;
    }

    private byte[] cubes(long block) {
        byte[] c = new byte[64];
        for (int s = 0; s < 64; s++) {
            int id = world.getCube(Cubes.x(block), Cubes.y(block), Cubes.z(block), s);
            c[s] = id == World.UNLOADED ? 0 : (byte) id;
        }
        return c;
    }

    /** Puts a block together from what was there and what is built in it. */
    private void compose(long block, Under u) {
        changes++;
        byte[] c = u.base.clone();
        for (Work w : u.works) {
            for (int s = 0; s < 64; s++) {
                long k = cube(block, s);
                if (w.cubes.has(k) && !VoxelType.isSolid(c[s])) {
                    c[s] = w.cubes.type(k);
                }
            }
        }
        boolean empty = true;
        for (byte b : c) {
            empty &= b == 0;
        }
        int x = Cubes.x(block);
        int y = Cubes.y(block);
        int z = Cubes.z(block);
        if (u.works.isEmpty()) {
            blocks.remove(block);
        }
        if (world.getBlock(x, y, z) == World.UNLOADED) {
            if (!u.late) {
                u.late = true;
                late.add(block);
            }
            if (u.works.isEmpty()) {
                blocks.put(block, u); // until it can be put back
            }
            return;
        }
        u.late = false;
        busy = true;
        boolean other = empty ? world.setBlock(x, y, z, VoxelType.AIR) : world.change(x, y, z, VoxelType.FINE, c, WorldEdits.BY_HAND, world.age());
        if (other) {
            events.changed(x, y, z);
        }
        busy = false;
    }

    // ------------------------------------------------------------------ what happens to it

    /** Somebody changed a block: it may have been part of something, or held it. */
    public void changed(int x, int y, int z) {
        if (busy) {
            return;
        }
        long block = Cubes.key(x, y, z);
        Under u = blocks.get(block);
        if (u != null && world.getBlock(x, y, z) != World.UNLOADED) {
            blocks.remove(block);
            changes++;
            // What is still there of it stays part of it: a thin cut through a wall is a cut, and not a hole as big as a block.
            byte[] now = cubes(block);
            List<Work> still = new ArrayList<>();
            for (Work w : List.copyOf(u.works)) {
                boolean some = false;
                for (int s = 0; s < 64; s++) {
                    long k = cube(block, s);
                    if (!w.cubes.has(k)) {
                        continue;
                    }
                    if (now[s] != 0 && now[s] == w.cubes.type(k)) {
                        some = true;
                    } else {
                        w.cubes.remove(k);
                    }
                }
                if (some) {
                    still.add(w);
                }
                loose.add(w);
            }
            if (!still.isEmpty()) {
                for (int s = 0; s < 64; s++) {
                    for (Work w : still) {
                        if (w.cubes.has(cube(block, s))) {
                            now[s] = 0; // that isn't what was there before it
                        }
                    }
                }
                Under left = new Under(now);
                left.works.addAll(still);
                blocks.put(block, left);
            }
        }
        for (int k = 0; k < 27; k++) {
            loose.addAll(in(x + k % 3 - 1, y + k / 3 % 3 - 1, z + k / 9 - 1));
        }
    }

    public void tick(float dt) {
        for (int i = late.size - 1; i >= 0; i--) {
            long b = late.get(i);
            if (world.getBlock(Cubes.x(b), Cubes.y(b), Cubes.z(b)) != World.UNLOADED) {
                late.removeIndex(i);
                Under u = blocks.get(b);
                if (u != null) {
                    compose(b, u);
                }
            }
        }
        swing(dt);
        since += dt;
        if (!loose.isEmpty() && since > 0.1f) {
            since = 0;
            settle();
        }
    }

    Events events() {
        return events;
    }

    /** Its ties aren't what they were. */
    void loosen(Work w) {
        loose.add(w);
    }

    /** Whether something has a way to rock. */
    public boolean held(Work w) {
        return !together(w, null, new HashSet<>());
    }

    /** What would fall if something were gone. */
    public List<Work> hangs(Work w) {
        List<Work> out = new ArrayList<>();
        Set<Work> held = new HashSet<>();
        for (Work o : ties.computeIfAbsent(w, this::tie).to) {
            if (held.contains(o) || out.contains(o)) {
                continue;
            }
            Set<Work> with = new HashSet<>();
            if (together(o, w, with)) {
                out.addAll(with);
            } else {
                held.addAll(with);
            }
        }
        return out;
    }

    /** All that holds each other with something, but for one of them. Whether none of it touches rock. */
    private boolean together(Work from, Work without, Set<Work> out) {
        ArrayDeque<Work> todo = new ArrayDeque<>(List.of(from));
        boolean rock = false;
        while (!todo.isEmpty()) {
            Work o = todo.pop();
            if (o == without || all.get(o.id) != o || !out.add(o)) {
                continue;
            }
            Ties t = ties.computeIfAbsent(o, this::tie);
            rock |= t.rock;
            todo.addAll(t.to);
        }
        return !rock;
    }

    /** Looks at the ties of what changed. What has none to rock any more falls, and so does what is mostly gone. */
    public void settle() {
        Set<Work> check = new HashSet<>();
        for (Work w : List.copyOf(loose)) {
            if (all.get(w.id) != w) {
                continue;
            }
            if (w.sort == Work.Sort.GROWTH ? w.cubes.size() == 0 : w.cubes.size() < w.whole * HOLDS_TOGETHER) {
                fall(w);
                continue;
            }
            Ties old = ties.get(w);
            if (old != null) {
                for (Work o : old.to) {
                    Ties t = ties.get(o);
                    if (t != null) {
                        t.to.remove(w);
                    }
                    check.add(o);
                }
            }
            Ties now = tie(w);
            ties.put(w, now);
            for (Work o : now.to) {
                ties.computeIfAbsent(o, this::tie).to.add(w);
            }
            check.add(w);
        }
        loose.clear();
        Set<Work> held = new HashSet<>();
        for (Work w : check) {
            if (all.get(w.id) != w || held.contains(w)) {
                continue;
            }
            Set<Work> with = new HashSet<>();
            if (together(w, null, with)) {
                with.forEach(this::fall);
            } else {
                held.addAll(with);
            }
        }
    }

    private void fall(Work w) {
        if (all.get(w.id) == w) {
            for (Work o : List.copyOf(all.values())) {
                if (o.sort.on() && o.in == w.id) {
                    fall(o);
                }
            }
            leave(w);
            events.fell(w);
        }
    }

    private Ties tie(Work w) {
        Ties t = new Ties();
        for (int i = 0; i < w.cubes.size(); i++) {
            long c = w.cubes.at.get(i);
            for (int s = 0; s < 6; s++) {
                long n = beside(c, s);
                if (w.cubes.has(n)) {
                    continue;
                }
                Work o = of(n);
                if (o != null && o.sort == Work.Sort.GROWTH) {
                    continue; // that holds nothing
                }
                if (o != null) {
                    t.to.add(o);
                } else if (!t.rock) {
                    int id = world(n);
                    t.rock = id == World.UNLOADED || bears(id);
                }
            }
        }
        if (w.sort.on()) {
            Work in = all.get(w.in);
            t.rock = false;
            t.to.clear();
            if (in != null) {
                t.to.add(in);
            }
        }
        if (w.carried) {
            t.rock = false;
        }
        return t;
    }

    /** Whether something can be tied to what is at a cube, built or not. */
    boolean bearing(long cube) {
        int id = world(cube);
        return id != World.UNLOADED && bears(id);
    }

    /** Whether something can be tied to what isn't built. */
    private static boolean bears(int id) {
        return VoxelType.isSolid(id) && switch (VoxelType.byId(id)) {
            case LEAVES, VINE, MOSS, CROP, FUNGUS -> false;
            default -> true;
        };
    }

    static long beside(long cube, int side) {
        int d = (side & 1) * 2 - 1;
        return Cubes.key(Cubes.x(cube) + (side >> 1 == 0 ? d : 0), Cubes.y(cube) + (side >> 1 == 1 ? d : 0), Cubes.z(cube) + (side >> 1 == 2 ? d : 0));
    }

    // ------------------------------------------------------------------ doors

    /** Cranks a lift to its other end; or if it is on its way, back. */
    public void crank(Work lift) {
        int top = lift.c1 - lift.c0;
        lift.wants = lift.wants == top ? 0 : top;
        if (!swinging.contains(lift)) {
            swinging.add(lift);
        }
    }

    /** Stops a lift where it is. */
    public void halt(Work lift) {
        lift.wants = lift.swing;
        swinging.remove(lift);
    }

    /** Whether something is moving. */
    public boolean moves(Work w) {
        return swinging.contains(w);
    }

    private void lifts(Work w) {
        int step = Integer.signum(w.wants - w.swing);
        Cubes there = Furnish.lift(w, w.swing + step);
        for (int k = 0; k < there.size(); k++) {
            long c = there.at.get(k);
            double y = (Cubes.y(c) + 0.5) / 4;
            if (!w.cubes.has(c) && (!free(Cubes.x(c), Cubes.y(c), Cubes.z(c)) || step < 0 && events.inTheWay((Cubes.x(c) + 0.5) / 4, y, (Cubes.z(c) + 0.5) / 4))) {
                halt(w);
                return;
            }
        }
        events.rides(w, step);
        w.swing += step;
        reshape(w, () -> w.cubes = there);
        if (w.swing == w.wants) {
            swinging.remove(w);
        }
    }

    /** Opens a door, or closes it. */
    public void swing(Work door) {
        door.wants = door.wants > 0 ? 0 : OPEN;
        if (!swinging.contains(door)) {
            swinging.add(door);
        }
    }

    private void swing(float dt) {
        for (int i = swinging.size() - 1; i >= 0; i--) {
            Work w = swinging.get(i);
            w.swings += dt;
            if (w.swings < (w.sort == Work.Sort.LIFT ? CRANKS : w.sort == Work.Sort.STAIR ? Stair.UNFOLDS : SWINGS)) {
                continue;
            }
            w.swings = 0;
            if (w.sort == Work.Sort.STAIR) {
                if (!Stair.unfolds(this, w)) {
                    w.wants = w.swing;
                    swinging.remove(i);
                }
                continue;
            }
            if (w.sort == Work.Sort.LIFT) {
                lifts(w);
                continue;
            }
            int to = w.swing + Integer.signum(w.wants - w.swing);
            Cubes there = Shapes.leaf(w, to);
            boolean blocked = false;
            for (int k = 0; k < there.size() && !blocked; k++) {
                long c = there.at.get(k);
                blocked = !w.cubes.has(c) && events.inTheWay((Cubes.x(c) + 0.5) / 4, (Cubes.y(c) + 0.5) / 4, (Cubes.z(c) + 0.5) / 4);
            }
            if (blocked) {
                continue; // it waits until they are out of the way
            }
            w.swing = to;
            for (int k = there.size() - 1; k >= 0; k--) {
                long c = there.at.get(k);
                Work o = of(c);
                if (o != w && VoxelType.isSolid(Math.max(0, world(c)))) {
                    there.remove(c); // it goes into the rock there, as far as anyone sees
                }
            }
            reshape(w, () -> w.cubes = there);
            if (w.swing == w.wants) {
                swinging.remove(i);
            }
        }
    }

    /** Everything that is moving is where it is going: for pictures and tests. */
    public void still() {
        for (int i = 0; i < 20; i++) {
            swing(SWINGS);
        }
        settle();
    }

    // ------------------------------------------------------------------ keeping

    public void write(DataOutput out) throws IOException {
        out.writeInt(next);
        out.writeInt(all.size());
        for (Work w : all.values()) {
            w.write(out);
        }
        out.writeInt(blocks.size);
        for (LongMap.Entry<Under> e : new LongMap.Entries<Under>(blocks)) {
            out.writeLong(e.key);
            boolean plain = true;
            for (byte b : e.value.base) {
                plain &= b == 0;
            }
            out.writeBoolean(plain);
            if (!plain) {
                out.write(e.value.base);
            }
            out.writeBoolean(e.value.late);
        }
    }

    public void read(DataInput in) throws IOException {
        next = in.readInt();
        for (int n = in.readInt(); n > 0; n--) {
            Work w = Work.read(in);
            all.put(w.id, w);
            if (w.swing != w.wants) {
                swinging.add(w);
            }
        }
        for (int n = in.readInt(); n > 0; n--) {
            long key = in.readLong();
            byte[] base = new byte[64];
            if (!in.readBoolean()) {
                in.readFully(base);
            }
            Under u = new Under(base);
            u.late = in.readBoolean();
            if (u.late) {
                late.add(key);
            }
            blocks.put(key, u);
        }
        for (Work w : all.values()) {
            LongArray at = touched(w);
            for (int i = 0; i < at.size; i++) {
                Under u = blocks.get(at.get(i));
                if (u != null) {
                    u.works.add(w);
                }
            }
        }
        bars();
    }
}
