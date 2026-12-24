package com.example.abyss.life;

import com.example.abyss.life.Actor.Doing;
import com.example.abyss.life.Look.Held;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.TownMap.Building;
import com.example.abyss.world.gen.island.TownPlan.Kind;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import com.badlogic.gdx.utils.IntMap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Puts back what was broken of the town, block by block from the lowest up, as it was built. Builders and whoever else has their
 * hands free fetch stone and boards from the piles that are there, and stand waiting when there are none. Where nobody looks on it
 * goes ahead by the clock, and uses up as much. The plan is the world as it was generated; what is broken is what the world's
 * edits say differs from it, so nothing of this is saved. Main thread only, but for the plans.
 */
final class Repairs {

    /** Told of each block put back. */
    interface Listener {
        void mended(int x, int y, int z);
    }

    /** Whether somebody stands in a block. */
    interface Occupied {
        boolean at(int x, int y, int z);
    }

    private static final int UNDER = 12;
    private static final int OVER = 60;
    /** How far out from their walls people see to the ground. */
    private static final int AROUND = 7;
    /** Seconds from the breaking until they begin, from one block to the next, and for one where nobody looks on. */
    private static final double BEGINS = 45;
    private static final double EACH = 1.1;
    private static final double UNSEEN = 7;
    /** How long it takes to cut a load where there is none lying ready. */
    private static final double MAKES = 14;
    /** How many blocks one load is good for. */
    private static final int LOAD = 20;
    /** How near to one they go. */
    private static final double CLOSE = 3.2;
    /** How many layers over the lowest that is missing they go on if they have nothing for it. */
    private static final int AHEAD = 3;
    /** Most who work at one building, and in the whole town: the others see to it that there is something to eat. */
    private static final int MOST = 6;
    private static final int ALL = 18;
    private static final double SEEN = 130;
    private static final int PLANS = 48;

    private static final List<String> BUILDERS = List.of("mason", "carpenter", "master builder", "stone porter", "board carrier", "boat builder", "stone cutter", "yard hand");
    private static final List<String> HELPERS = List.of("townsperson", "lumberjack", "docker", "log carrier", "delver");

    /** One building with something missing. */
    private static final class Site {
        final Building of;
        /** Lowest first. */
        final TreeSet<Long> broken = new TreeSet<>(Comparator.comparingInt((Long k) -> y(k)).thenComparingLong(k -> k));
        final List<Person> workers = new ArrayList<>();
        /** Those somebody is at. */
        final Set<Long> claimed = new HashSet<>();
        final List<Job> jobs = new ArrayList<>();
        /** Those that can't be put back yet because something is in the way, and until when they are let be. */
        final Map<Long, Double> later = new HashMap<>();

        /** The height of the lowest that can be put back now. */
        int low(double t) {
            later.values().removeIf(until -> until < t);
            for (long k : broken) {
                if (!later.containsKey(k)) {
                    return y(k);
                }
            }
            return y(broken.first());
        }
        double begins;
        double next;
        /** What is left of the last load where nobody looks on. */
        int stone;
        int boards;

        Site(Building of) {
            this.of = of;
        }
    }

    private final Folk folk;
    private final World world;
    private final WorldEdits edits;
    private final long seed;
    private final TownMap map;
    private final List<Place> places = new ArrayList<>();
    /** Those somebody didn't get to, and when it is worth another try. */
    private final Map<Place, Double> beyond = new HashMap<>();
    private final Map<Building, Site> sites = new LinkedHashMap<>();
    private final Map<Long, List<Building>> cells = new HashMap<>();
    /** The world as it was built, a chunk at a time. */
    private final Map<Long, CompletableFuture<Chunk>> plans = new LinkedHashMap<>();
    private ExecutorService thread;
    Listener listener = (x, y, z) -> { };
    Occupied occupied = (x, y, z) -> false;
    private int ticks;
    private final List<Building> kept = new ArrayList<>();

    Repairs(Folk folk, World world, TownMap map, long seed) {
        this.folk = folk;
        this.world = world;
        this.seed = seed;
        this.map = map;
        edits = world.edits();
        for (Building b : map.buildings) {
            if (b.kind().rough()) {
                continue;
            }
            kept.add(b);
            for (int cx = b.x() - AROUND >> 5; cx <= b.x() + b.width() - 1 + AROUND >> 5; cx++) {
                for (int cz = b.z() - AROUND >> 5; cz <= b.z() + b.depth() - 1 + AROUND >> 5; cz++) {
                    cells.computeIfAbsent(ChunkPos.pack(cx, 0, cz), k -> new ArrayList<>()).add(b);
                }
            }
        }
        if (edits != null) {
            kept.forEach(this::survey);
        }
    }

    private static long key(int x, int y, int z) {
        return (long) (x + (1 << 20)) << 42 | (long) (y + (1 << 20)) << 21 | z + (1 << 20);
    }

    private static int x(long k) {
        return (int) (k >>> 42) - (1 << 20);
    }

    private static int y(long k) {
        return (int) (k >>> 21 & 0x1FFFFF) - (1 << 20);
    }

    private static int z(long k) {
        return (int) (k & 0x1FFFFF) - (1 << 20);
    }

    /** The building whose ground a block is on, under its floor and over its roof too; null for none. */
    Building at(int x, int y, int z) {
        Building by = null;
        for (Building b : cells.getOrDefault(ChunkPos.pack(x >> 5, 0, z >> 5), List.of())) {
            int out = Math.max(Math.max(b.x() - x, x - b.x() - b.width() + 1), Math.max(b.z() - z, z - b.z() - b.depth() + 1));
            if (out <= AROUND && y >= b.y() - UNDER && y < b.y() + OVER) {
                if (out <= 0) {
                    return b;
                }
                by = b;
            }
        }
        return by;
    }

    /** How many blocks are out of place in all. */
    int broken() {
        int n = 0;
        for (Site s : sites.values()) {
            n += s.broken.size();
        }
        return n;
    }

    @Override
    public String toString() {
        StringBuilder b = new StringBuilder();
        for (Site s : sites.values()) {
            b.append(String.format("%n  %s at %d %d %d: %d broken, %d at it", s.of.kind(), s.of.x(), s.of.y(), s.of.z(), s.broken.size(), s.workers.size()));
            for (long k : s.broken.stream().limit(4).toList()) {
                b.append(String.format(", %d %d %d", x(k), y(k), z(k)));
            }
        }
        return b.toString();
    }

    /** Finds what a save says is broken of a building. */
    private void survey(Building b) {
        for (int cx = b.x() - AROUND >> 5; cx <= b.x() + b.width() - 1 + AROUND >> 5; cx++) {
            for (int cz = b.z() - AROUND >> 5; cz <= b.z() + b.depth() - 1 + AROUND >> 5; cz++) {
                for (int cy = b.y() - UNDER >> 5; cy <= b.y() + OVER >> 5; cy++) {
                    IntMap<WorldEdits.Edit> in = edits.in(ChunkPos.pack(cx, cy, cz));
                    if (in == null) {
                        continue;
                    }
                    for (IntMap.Entry<WorldEdits.Edit> e : new IntMap.Entries<WorldEdits.Edit>(in)) {
                        changed(cx * 32 + (e.key & Chunk.MASK), cy * 32 + (e.key >> 10), cz * 32 + (e.key >> Chunk.SHIFT & Chunk.MASK));
                    }
                }
            }
        }
    }

    /** Something changed at a block. */
    void changed(int x, int y, int z) {
        Building b = edits == null ? null : at(x, y, z);
        if (b == null) {
            return;
        }
        Site s = sites.get(b);
        if (edits.get(x, y, z) == null) {
            if (s != null) {
                s.broken.remove(key(x, y, z));
            }
            return;
        }
        if (s == null) {
            sites.put(b, s = new Site(b));
        }
        if (s.broken.isEmpty()) {
            s.begins = folk.time() + BEGINS;
        }
        s.broken.add(key(x, y, z));
    }

    // ------------------------------------------------------------------ the plan

    void close() {
        if (thread != null) {
            thread.shutdownNow();
        }
    }

    /** What belongs at a block: its cubes, or null for a whole one; {@code what[0]} is its type. False while that isn't known yet. */
    private boolean plan(int x, int y, int z, VoxelType[] what, byte[][] cubes) {
        long pos = ChunkPos.pack(x >> 5, y >> 5, z >> 5);
        CompletableFuture<Chunk> f = plans.get(pos);
        if (f == null) {
            if (thread == null) {
                thread = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("plans").daemon().priority(Thread.MIN_PRIORITY).factory());
            }
            if (plans.size() >= PLANS) {
                plans.remove(plans.keySet().iterator().next());
            }
            int cx = x >> 5;
            int cy = y >> 5;
            int cz = z >> 5;
            plans.put(pos, f = CompletableFuture.supplyAsync(() -> {
                VoxelData d = new ProceduralGenerator(seed).generateChunk(cx, cy, cz);
                return Chunk.fromBlocks(cx, cy, cz, d.getBlocks(), d.fine().finish(d.getBlocks()));
            }, thread));
        }
        if (!folk.patient && !f.isDone()) {
            return false;
        }
        Chunk c = f.join();
        what[0] = VoxelType.byId(c.get(x & 31, y & 31, z & 31));
        cubes[0] = null;
        if (what[0] == VoxelType.FINE) {
            cubes[0] = new byte[FineBlocks.CUBES];
            for (int k = 0; k < FineBlocks.CUBES; k++) {
                cubes[0][k] = (byte) c.cubeAt(x & 31, y & 31, z & 31, k);
            }
        }
        return true;
    }

    /** What it takes to put something back: stone, boards, or nothing at all. */
    private static Held stuff(VoxelType what, byte[] cubes) {
        if (what == VoxelType.AIR) {
            return null;
        }
        VoxelType t = what;
        if (cubes != null) {
            int[] n = new int[256];
            int most = 0;
            for (byte c : cubes) {
                if (c != 0 && ++n[c & 0xFF] > n[most]) {
                    most = c & 0xFF;
                }
            }
            t = VoxelType.byId(most);
        }
        return switch (t) {
            case AIR -> null;
            case PLANK, TIMBER, WOOD, BARK, THATCH, CLOTH, CANVAS, DEADWOOD, ROTWOOD, LEAVES, MOSS, OCHRE, LAMP -> Held.BOARDS;
            default -> Held.STONE;
        };
    }

    // ------------------------------------------------------------------ the work

    void tick(double t) {
        if (++ticks % 30 != 0 || edits == null || kept.isEmpty()) {
            return;
        }
        if (places.isEmpty()) {
            gather();
        }
        // Rubble comes down where nobody is told of it, so every plot is looked over now and then.
        survey(kept.get(ticks / 30 % kept.size()));
        for (Site s : List.copyOf(sites.values())) {
            if (s.workers.removeIf(p -> !p.off() || p.soul.mode != Soul.Mode.WORK)) {
                s.claimed.clear();
                s.jobs.removeIf(j -> !s.workers.contains(j.who));
            }
            if (s.broken.isEmpty()) {
                if (s.workers.isEmpty()) {
                    sites.remove(s.of);
                }
                continue;
            }
            if (t < s.begins) {
                continue;
            }
            double cx = s.of.x() + s.of.width() / 2.0;
            double cz = s.of.z() + s.of.depth() / 2.0;
            if (folk.watched(cx, s.of.y(), cz, SEEN)) {
                int want = Math.min(MOST, 1 + s.broken.size() / 12);
                if (s.workers.size() < want && sites.values().stream().mapToInt(o -> o.workers.size()).sum() < ALL) {
                    Person p = folk.hire(cx, s.of.y(), cz, BUILDERS, 350);
                    p = p == null ? folk.hire(cx, s.of.y(), cz, HELPERS, 200) : p;
                    if (p != null) {
                        s.workers.add(p);
                        Job job = new Job(s, p);
                        s.jobs.add(job);
                        folk.send(p, job);
                    }
                }
            } else if (t > s.next) {
                s.next = t + UNSEEN / Math.min(MOST, 1 + s.broken.size() / 12);
                unseen(s, t);
            }
        }
    }

    /** One block goes back where nobody looks on. */
    private void unseen(Site s, double t) {
        s.low(t);
        long k = s.broken.stream().filter(o -> !s.later.containsKey(o)).findFirst().orElse(s.broken.first());
        VoxelType[] what = new VoxelType[1];
        byte[][] cubes = new byte[1][];
        if (!plan(x(k), y(k), z(k), what, cubes)) {
            return;
        }
        Held stuff = stuff(what[0], cubes[0]);
        if (stuff == Held.STONE && s.stone == 0 || stuff == Held.BOARDS && s.boards == 0) {
            Place from = place(stuff, s.of.x(), s.of.z());
            if (from == null || from.pile != null && !folk.piles.take(from.pile, from.pile.parts(), t)) {
                s.next = t + 60; // none to be had
                return;
            }
            s.next += from.far(s.of.x(), s.of.z()) / 6 + (from.pile == null ? MAKES : 0);
            if (stuff == Held.STONE) {
                s.stone = LOAD;
            } else {
                s.boards = LOAD;
            }
        }
        if (put(s, k, what[0], cubes[0])) {
            s.stone -= stuff == Held.STONE ? 1 : 0;
            s.boards -= stuff == Held.BOARDS ? 1 : 0;
        }
    }

    /**
     * Where something to build with is to be had: a pile, or where it is made, the sawmill's stack or the quarry's face.
     *
     * @param pile null where it is made: there is always more there for who takes the trouble
     */
    private record Place(Held what, Stock pile, double x, double y, double z, double toX, double toZ) {

        double far(double x, double z) {
            return Math.hypot(this.x - x, this.z - z);
        }
    }

    private Place place(Held what, double x, double z) {
        return places.stream().filter(p -> p.what == what && beyond.getOrDefault(p, 0.0) < folk.time() && (p.pile == null || p.pile.left(Piles.hour(folk.time())) >= p.pile.parts()))
                .min(Comparator.comparingDouble(p -> p.far(x, z) + (p.pile == null && what == Held.STONE ? MAKES * 2 : 0))).orElse(null);
    }

    private void gather() {
        for (Stock s : folk.piles.all()) {
            if (s.what == Held.STONE || s.what == Held.BOARDS) {
                places.add(new Place(s.what, s, s.x, s.y, s.z, s.x, s.z));
            }
        }
        for (Building b : map.buildings) {
            boolean mill = b.kind() == Kind.SAWMILL;
            if (mill || b.kind() == Kind.QUARRY) {
                double[] at = mill ? b.at(28.5, 36) : b.at(b.front() / 2.0, 18);
                double[] to = mill ? b.at(20, 36) : b.at(b.front() / 2.0, 24);
                places.add(new Place(mill ? Held.BOARDS : Held.STONE, null, at[0], b.y(), at[1], to[0], to[1]));
            }
        }
    }

    /** Whether something stands under a block or beside it. */
    private boolean held(long k) {
        return solid(x(k), y(k) - 1, z(k)) || solid(x(k) - 1, y(k), z(k)) || solid(x(k) + 1, y(k), z(k)) || solid(x(k), y(k), z(k) - 1) || solid(x(k), y(k), z(k) + 1);
    }

    private boolean solid(int x, int y, int z) {
        int id = world.getBlock(x, y, z);
        return id == VoxelType.FINE.id() || id != World.UNLOADED && VoxelType.isSolid(id);
    }

    private boolean put(Site s, long k, VoxelType what, byte[] cubes) {
        int x = x(k);
        int y = y(k);
        int z = z(k);
        if (what != VoxelType.AIR && occupied.at(x, y, z)) {
            s.later.put(k, folk.time() + 12);
            return false;
        }
        s.broken.remove(k);
        world.restore(x, y, z, what, cubes);
        listener.mended(x, y, z);
        if (what != VoxelType.AIR) {
            folk.makeWay(x, y, z);
        }
        return true;
    }

    /** One person's part in it: to a pile, back with a load, up on the wall with it, and again until all is as it was. */
    private final class Job implements Soul.Errand {

        private final Site site;
        private final Person who;
        private Place from;
        private Held load;
        private int left;
        private double next;
        private double given;
        /** The block they are at or on their way to, or -1, and by which one they last went and stood. */
        private long target = -1;
        private double wentX = 1e9;
        private double wentZ = 1e9;
        private boolean outside;
        /** Climbing out of a hole. */
        private boolean out;
        /** When they give up getting there. */
        private double set;
        /** Until when they are at work on a load of their own, or 0. */
        private double making;
        private final VoxelType[] what = new VoxelType[1];
        private final byte[][] cubes = new byte[1][];

        Job(Site site, Person who) {
            this.site = site;
            this.who = who;
        }

        @Override
        public boolean go(Person p, Soul s, float dt, double t) {
            if (site.broken.isEmpty()) {
                s.carried = Piles.goods(s.carried) ? null : s.carried;
                return false;
            }
            if (!folk.watched(s.x, s.y, s.z, SEEN + 30)) {
                drop();
                return false; // the clock does it from here
            }
            if (left == 0) {
                return fetch(p, s, dt, t);
            }
            if (target < 0 || !site.broken.contains(target)) {
                drop();
                target = next(s);
                if (target < 0) {
                    left = 0; // what comes next takes the other
                    return true;
                }
                site.claimed.add(target);
            }
            int x = x(target);
            int z = z(target);
            double d = Math.hypot(x + 0.5 - s.x, z + 0.5 - s.z);
            if (d > CLOSE && Math.hypot(x - wentX, z - wentZ) > 2.5) {
                // Onto the floor over or under it; if nobody gets there, in front of the door.
                double[] to = outside ? site.of.at(site.of.front() / 2.0, -8) : new double[]{x + 0.5, z + 0.5};
                boolean there = folk.travel(s, to[0], site.of.y(), to[1], 1.7, dt);
                if (there || t - given > 160) {
                    wentX = x;
                    wentZ = z;
                } else if (s.nowhere) {
                    if (outside || d < 16) {
                        wentX = x;
                        wentZ = z;
                    }
                    outside = !outside;
                }
                return true;
            }
            s.carried = Held.HAMMER;
            s.way = null;
            s.stance.doing = Doing.HAMMER;
            s.turn(Math.atan2(z + 0.5 - s.z, x + 0.5 - s.x), dt * 6);
            if (t < next) {
                return true;
            }
            next = t + EACH;
            if (!plan(x, y(target), z, what, cubes)) {
                return true;
            }
            if (put(site, target, what[0], cubes[0])) {
                left -= stuff(what[0], cubes[0]) == null ? 0 : 1;
            }
            given = t;
            drop();
            return true;
        }

        private void drop() {
            site.claimed.remove(target);
            target = -1;
        }

        /** The one to put back next with what they have: low down, near, held by something, and nobody else at it; or -1. */
        private long next(Soul s) {
            long best = -1;
            double least = Double.POSITIVE_INFINITY;
            int low = site.low(folk.time());
            int n = 0;
            for (long k : site.broken) {
                if (y(k) > low + AHEAD || ++n > 500) {
                    break;
                }
                double d = Math.hypot(x(k) + 0.5 - s.x, z(k) + 0.5 - s.z) + (y(k) - low) * 8;
                if (d >= least || site.claimed.contains(k) || site.later.containsKey(k) || !plan(x(k), y(k), z(k), what, cubes)) {
                    continue;
                }
                Held stuff = stuff(what[0], cubes[0]);
                if (stuff == null || stuff == load && held(k)) {
                    least = d;
                    best = k;
                }
            }
            return best;
        }

        /** What is wanted most of what comes next, but for what others are bringing; null if there is only rubble to clear, or it isn't known yet. */
        private Held wanted() {
            int low = site.low(folk.time());
            int stone = 0;
            int boards = 0;
            int n = 0;
            for (long k : site.broken) {
                if (y(k) > low + AHEAD && stone + boards > 0 || ++n > 500) {
                    break;
                }
                if (plan(x(k), y(k), z(k), what, cubes)) {
                    Held stuff = stuff(what[0], cubes[0]);
                    stone += stuff == Held.STONE ? 1 : 0;
                    boards += stuff == Held.BOARDS ? 1 : 0;
                }
            }
            if (stone + boards == 0) {
                return null;
            }
            boolean both = stone > 0 && boards > 0;
            for (Job o : site.jobs) {
                if (o != this && both) {
                    stone -= o.load == Held.STONE ? LOAD : 0;
                    boards -= o.load == Held.BOARDS ? LOAD : 0;
                }
            }
            return stone >= boards && (stone > 0 || both) || boards == 0 ? Held.STONE : Held.BOARDS;
        }

        private void begin(double t) {
            given = t;
            wentX = 1e9;
            outside = false;
        }

        private boolean fetch(Person p, Soul s, float dt, double t) {
            if (t < next) {
                s.stance.doing = Doing.STAND;
                return true;
            }
            if (from == null) {
                long k = site.broken.first();
                if (!plan(x(k), y(k), z(k), what, cubes)) {
                    return true;
                }
                load = null;
                load = wanted();
                if (load == null) {
                    left = LOAD; // only to be cleared away
                    begin(t);
                    return true;
                }
                from = place(load, s.x, s.z);
                making = 0;
                if (from == null) {
                    folk.say(p, "There's no " + Words.thing(load) + " left to build with.");
                    next = t + 25;
                    return true;
                }
                s.carried = null;
                s.way = null;
                set = t + 60 + 1.5 * from.far(s.x, s.z);
            }
            if (out) {
                double[] to = site.of.at(site.of.front() / 2.0, -8);
                if (!folk.scramble(s, to[0], site.of.y(), to[1], dt)) {
                    return true;
                }
                out = false;
                s.found = -9;
            }
            double d = from.far(s.x, s.z);
            boolean there = making > 0 || d < 1.7 || folk.travel(s, from.x, from.y, from.z, 1.9, dt);
            boolean ended = !there && s.nowhere;
            if (there || ended && d < 6) {
                s.way = null;
                if (from.pile == null && making == 0) {
                    making = t + (load == Held.STONE ? MAKES : 2.5);
                }
                if (t < making) {
                    s.stance.doing = load == Held.STONE ? Doing.PICK : Doing.LIFT;
                    s.carried = load == Held.STONE ? Held.PICK : null;
                    s.turn(Math.atan2(from.toZ - s.z, from.toX - s.x), dt * 6);
                    return true;
                }
                if (from.pile == null || folk.piles.take(from.pile, from.pile.parts(), t)) {
                    s.carried = load;
                    left = LOAD;
                    begin(t);
                    next = t + 1;
                }
                from = null;
            } else if (ended && !out && at((int) Math.floor(s.x), (int) Math.floor(s.y), (int) Math.floor(s.z)) == site.of) {
                out = true; // from down in the hole there is no way: out of it first
            } else if (ended || t > set) {
                beyond.put(from, t + 120);
                from = null;
                s.way = null;
            }
            return true;
        }
    }
}
