package com.example.abyss.item;

import com.example.abyss.world.gen.dome.Islands;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Elsewhere;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * What lies in the abyss for whoever comes by, on any seed. The world is cut into cells; a hash of the cell says whether it
 * has a find and which, and the first floor found in it says where, on the terrain as it was made. So the same seed
 * always has the same finds, nothing is worked out for places nobody goes near, and what is kept is only what was taken.
 * <p>
 * How often there is one and how rare it is goes by depth. No kind belongs to a layer. The legendary ones
 * ({@link Rarity#LEGENDARY}) aren't left to the cells: each kind has a few places in the world.
 * <p>
 * How much there is goes by how many people the world was made for ({@link Party}), and by nothing that happens later. More of it means that a cell is thrown
 * for more than once, so what lies in a world for one lies in the same world for many too, and other things besides.
 */
public final class Finds {

    /** Something lying in the abyss. */
    public record Find(long key, Kind kind, double x, double y, double z, float yaw) {
    }

    /** A cell's size, in chunks. */
    static final int WIDE = 3;
    static final int TALL = 2;
    /** Chunks tried in a cell before it has none, and for the places of a legendary one. */
    private static final int TRIES = 5;
    private static final int MANY_TRIES = 1200;
    static final int CHUNK = 32;
    /** How far the places of a legendary kind are from each other at least, in blocks. */
    static final double APART = 600;
    /** Faster than this, in blocks a second, nobody sees what lies about. */
    private static final double FAST = 90;
    private static final int KEPT = 6000;

    private final long seed;
    /** What lies in the roots of Oceania's islands. */
    private final List<float[]> caught;
    private final Party party;
    private final Thread thread;
    private final Map<Long, List<Find>> cells = new HashMap<>();
    private final ArrayDeque<Long> order = new ArrayDeque<>();
    private final Set<Long> asked = new HashSet<>();
    private final Map<Long, List<Find>> done = new ConcurrentHashMap<>();
    private final LinkedBlockingDeque<long[]> wanted = new LinkedBlockingDeque<>();
    /** Where the legendary ones lie; empty until it is worked out. */
    private volatile List<Find> gold = List.of();
    private final Set<Long> taken = new HashSet<>();
    private final List<Find> near = new ArrayList<>();
    /** What somebody else knows to lie about, and what that was last. */
    private Supplier<List<Find>> also = List::of;
    private List<Find> others = List.of();
    private double lastX = Double.NaN;
    private double lastY;
    private double lastZ;
    private int lastSize = -1;

    public Finds(long seed) {
        this(seed, Party.ALONE);
    }

    public Finds(long seed, Party party) {
        caught = Islands.caught(seed);
        this.seed = seed;
        this.party = party;
        thread = Thread.ofPlatform().name("finds").daemon().priority(Thread.MIN_PRIORITY).unstarted(this::work);
        thread.start();
    }

    /** Nobody looks for anything any more. */
    public void close() {
        thread.interrupt();
    }

    /**
     * From now on there is more than this knows of itself: it is seen, taken and remembered like all the rest. The keys of it have bit 61 set and none above, which
     * no cell's has.
     *
     * @param more what there is of it round about: the same list as long as nothing in it changes
     */
    public void also(Supplier<List<Find>> more) {
        also = more;
    }

    /**
     * How likely a cell of a layer has an artifact when one is alone, and how likely, if not, a small find; roughly one in five cells has a floor at all. The numbers
     * come from the balance simulator ({@code docs/game/balance.md}).
     */
    static double artifacts(Layer l) {
        return switch (l) {
            case SURFACE -> 0;
            case THE_EDGE -> 0.033;
            case FOREST_DEPTHS -> 0.06;
            case HANGING_GARDENS -> 0.13;
            case THE_THROAT, OCEANIA -> 0.18;
            case CLOUD_FLOOR -> 0.098;
            case THE_SPLINTERS -> 0.089;
            case UPSIDE_DOWN_FOREST -> 0.2;
            case THE_DRAIN, THE_BOILER -> 0.26;
            case THE_SOURCE -> 0.5;
        };
    }

    static double small(Layer l) {
        return l == Layer.SURFACE ? 0 : l == Layer.THE_EDGE ? 0.3 : 0.22;
    }

    private void work() {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        VoxelData data = new VoxelData();
        List<Find> all = new ArrayList<>();
        for (Kind k : Kind.values()) {
            if (k.rarity == Rarity.LEGENDARY && !Thread.currentThread().isInterrupted()) {
                all.addAll(places(k, generator, data));
            }
        }
        gold = List.copyOf(all);
        try {
            while (true) {
                look(wanted.takeLast(), generator, data); // the newest first: where the player is now
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void look(long[] cell, ProceduralGenerator generator, VoxelData data) {
        done.put(key((int) cell[0], (int) cell[1], (int) cell[2]), search((int) cell[0], (int) cell[1], (int) cell[2], generator, data));
    }

    /** Whether the legendary ones have their places yet. */
    public boolean ready() {
        return !gold.isEmpty();
    }

    private static long key(int x, int y, int z) {
        return (x & 0xFFFFFL) << 40 | (z & 0xFFFFFL) << 20 | y & 0xFFFFFL;
    }

    private static long mix(long h) {
        h = (h ^ h >>> 33) * 0xff51afd7ed558ccdL;
        h = (h ^ h >>> 33) * 0xc4ceb9fe1a85ec53L;
        return h ^ h >>> 33;
    }

    private static double unit(long h) {
        return (h >>> 11) * 0x1.0p-53;
    }

    /** What a cell has, on the terrain as it was made: often nothing. */
    List<Find> search(int cx, int cy, int cz, ProceduralGenerator generator, VoxelData data) {
        List<Find> out = new ArrayList<>(1);
        for (int nr = 0; nr < party.throwsFor(); nr++) {
            Find f = search(cx, cy, cz, nr, generator, data);
            if (f != null) {
                out.add(f);
            }
        }
        return out;
    }

    private Find search(int cx, int cy, int cz, int nr, ProceduralGenerator generator, VoxelData data) {
        // No cell lies so high or deep that it needs these bits; the first has the key a cell's only one always had.
        long key = key(cx, cy, cz) ^ (long) nr << 18;
        long h = mix(seed * 31 + key);
        int middle = (cy * TALL + TALL / 2) * CHUNK;
        Layer layer = Layer.forY(middle);
        double dice = unit(h);
        double rich = artifacts(layer) * party.share(nr);
        if (nr == 0 && layer == Layer.OCEANIA) {
            for (float[] c : caught) { // an island's roots have held on to something
                if (Math.floor(c[0] / (WIDE * CHUNK)) == cx && Math.floor(c[1] / (TALL * CHUNK)) == cy && Math.floor(c[2] / (WIDE * CHUNK)) == cz) {
                    int x = (int) Math.floor(c[0]);
                    int y = (int) Math.floor(c[1]);
                    int z = (int) Math.floor(c[2]);
                    generator.generateInto(data, Math.floorDiv(x, CHUNK), Math.floorDiv(y, CHUNK), Math.floorDiv(z, CHUNK));
                    while (Math.floorMod(y, CHUNK) < CHUNK - 1 && VoxelType.isSolid(data.getBlocks()[Math.floorMod(y, CHUNK) << 10 | Math.floorMod(z, CHUNK) << 5 | Math.floorMod(x, CHUNK)] & 0xFF)) {
                        y++; // a root runs over it: then it lies on that
                    }
                    return new Find(key, artifact(mix(h + 1), -middle / (double) -Layer.BOTTOM), c[0], y, c[2], (float) (unit(mix(h + 2)) * 2 * Math.PI));
                }
            }
        }
        if (middle > 0 || middle < Layer.BOTTOM || dice > rich + small(layer) * party.share(nr) || Elsewhere.in(cx * (double) WIDE * CHUNK)) {
            return null;
        }
        Kind kind = dice > rich ? (layer == Layer.THE_SPLINTERS || layer == Layer.HANGING_GARDENS) && unit(mix(h + 3)) < 0.3 ? Kind.GLOWCAP : Kind.trinket(mix(h + 5) >>> 7) : artifact(mix(h + 1), -middle / (double) -Layer.BOTTOM);
        double[] p = place(cx, cy, cz, h, generator, data);
        return p == null ? null : new Find(key, kind, p[0], p[1], p[2], (float) p[3]);
    }

    /** Where in a cell its find would lie and which way it would be turned, whether it has one or not: null if no floor turns up. */
    static double[] place(int cx, int cy, int cz, long h, ProceduralGenerator generator, VoxelData data) {
        for (int k = 0; k < TRIES; k++) {
            long c = mix(h + 100 + k);
            double[] p = floor(cx * WIDE + (int) Math.floorMod(c, (long) WIDE), cy * TALL + (int) Math.floorMod(c >> 8, (long) TALL),
                    cz * WIDE + (int) Math.floorMod(c >> 16, (long) WIDE), c, generator, data);
            if (p != null) {
                return new double[]{p[0], p[1], p[2], unit(c >> 3) * 2 * Math.PI};
            }
        }
        return null;
    }

    /**
     * The nearest cell's find to a place that will do, looking further and further out; null if there is none within
     * {@code rings} cells. Works it out here and now, so it is for a command, a test or a picture.
     */
    public Find nearest(double x, double y, double z, int rings, Predicate<Find> will) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        VoxelData data = new VoxelData();
        int cx = (int) Math.floor(x / (WIDE * CHUNK));
        int cy = (int) Math.floor(y / (TALL * CHUNK));
        int cz = (int) Math.floor(z / (WIDE * CHUNK));
        for (int r = 0; r <= rings; r++) {
            Find best = null;
            double d = Double.MAX_VALUE;
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    for (int dx = -r; dx <= r; dx++) {
                        if (Math.max(Math.abs(dy), Math.max(Math.abs(dx), Math.abs(dz))) != r) {
                            continue;
                        }
                        for (Find f : search(cx + dx, cy + dy, cz + dz, generator, data)) {
                            double away = Math.abs(f.x - x) + Math.abs(f.y - y) + Math.abs(f.z - z);
                            if (away < d && !taken.contains(f.key) && will.test(f)) {
                                best = f;
                                d = away;
                            }
                        }
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    /** How likely an artifact is to be common, rare and unique, by how deep it lies: 0 at the top of the abyss, 1 at its bottom. */
    static double[] shares(double depth) {
        double common = 0.75 - 0.5 * depth;
        double unique = 0.03 + 0.042 * depth;
        return new double[]{common, 1 - unique - common, unique};
    }

    /** Which artifact, by how deep: rarer ones further down, each as likely as the others of its rarity. */
    static Kind artifact(long h, double depth) {
        double[] shares = shares(depth);
        double common = shares[0];
        double unique = shares[2];
        double d = unit(h);
        Rarity r = d < common ? Rarity.COMMON : d < 1 - unique ? Rarity.RARE : Rarity.UNIQUE;
        List<Kind> all = new ArrayList<>();
        for (Kind k : Kind.values()) {
            if (k.artifact() && k.rarity == r) {
                all.add(k);
            }
        }
        return all.get((int) Math.floorMod(mix(h + 7), (long) all.size()));
    }

    /** The places of a legendary kind: somewhere below the first three layers, far from each other. */
    private List<Find> places(Kind kind, ProceduralGenerator generator, VoxelData data) {
        long h = mix(seed * 131 + kind.name().hashCode());
        int top = Layer.THE_THROAT.getYStart();
        List<Find> out = new ArrayList<>();
        for (int k = 0; k < MANY_TRIES && out.size() < party.gold && !Thread.currentThread().isInterrupted(); k++) {
            // What is round the player doesn't wait for this.
            for (long[] cell = wanted.pollLast(); cell != null; cell = wanted.pollLast()) {
                look(cell, generator, data);
            }

            long c = mix(h + k);
            int y = top - (int) (unit(c) * (top - Layer.BOTTOM - 100));
            double r = 1400 * Math.sqrt(unit(mix(c + 1)));
            double a = 2 * Math.PI * unit(mix(c + 2));
            double[] p = floor((int) Math.floor(Math.cos(a) * r / CHUNK), Math.floorDiv(y, CHUNK), (int) Math.floor(Math.sin(a) * r / CHUNK), c, generator, data);
            if (p != null && out.stream().allMatch(f -> Math.hypot(Math.hypot(f.x - p[0], f.y - p[1]), f.z - p[2]) >= APART)) {
                // The first one's key is what it was when there was no other: worlds have it in their saves.
                long key = (-1 - kind.name().hashCode() & Long.MAX_VALUE | 1L << 62) ^ (long) out.size() << 40;
                out.add(new Find(key, kind, p[0], p[1], p[2], (float) a));
            }
        }
        return out;
    }

    /** A place on a floor in a chunk with room over it, or null. */
    private static double[] floor(int cx, int cy, int cz, long h, ProceduralGenerator generator, VoxelData data) {
        generator.generateInto(data, cx, cy, cz);
        byte[] blocks = data.getBlocks();
        byte first = blocks[0];
        boolean all = true;
        for (int i = 1; i < blocks.length && all; i += 37) {
            all = blocks[i] == first;
        }
        if (all) {
            return null;
        }
        for (int k = 0; k < 60; k++) {
            long c = mix(h + 1000 + k);
            int x = (int) (c & 31);
            int z = (int) (c >> 5 & 31);
            int from = 2 + (int) Math.floorMod(c >> 10, 26L);
            for (int n = 0; n < 27; n++) {
                int y = 2 + (from - 2 + n) % 27;
                int at = blocks[(y - 1) << 10 | z << 5 | x] & 0xFF;
                int over = blocks[y << 10 | z << 5 | x] & 0xFF;
                int above = blocks[(y + 1) << 10 | z << 5 | x] & 0xFF;
                if (VoxelType.isSolid(at) && lies(at) && over == above && (over == VoxelType.AIR.id() || VoxelType.isWater(over) && over != VoxelType.FALLING_WATER.id())) {
                    return new double[]{cx * CHUNK + x + 0.5, cy * CHUNK + y, cz * CHUNK + z + 0.5};
                }
            }
        }
        return null;
    }

    static boolean lies(int id) {
        return id != VoxelType.FINE.ordinal() && id != VoxelType.LEAVES.id() && id != VoxelType.VINE.id() && id != VoxelType.SILK.id() && id != VoxelType.CORE.id();
    }

    /**
     * What lies near a place and hasn't been taken, as far as it is known yet. Asks for what isn't.
     *
     * @param speed how fast whoever asks is moving, in blocks a second
     */
    public List<Find> near(double x, double y, double z, double speed) {
        List<Find> more = also.get();
        boolean news = !done.isEmpty() || more != others;
        others = more;
        done.entrySet().removeIf(e -> {
            cells.put(e.getKey(), e.getValue());
            order.add(e.getKey());
            asked.remove(e.getKey());
            return true;
        });
        while (order.size() > KEPT) {
            cells.remove(order.poll());
        }
        boolean moved = !(Math.abs(x - lastX) + Math.abs(y - lastY) + Math.abs(z - lastZ) < 2);
        if (!moved && !news && lastSize == taken.size() + gold.size()) {
            return near;
        }
        lastX = x;
        lastY = y;
        lastZ = z;
        lastSize = taken.size() + gold.size();
        near.clear();
        int w = WIDE * CHUNK;
        int t = TALL * CHUNK;
        int cx = (int) Math.floor(x / w);
        int cy = (int) Math.floor(y / t);
        int cz = (int) Math.floor(z / w);
        for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    long key = key(cx + dx, cy + dy, cz + dz);
                    List<Find> all = cells.get(key);
                    if (all == null) {
                        if (speed < FAST && asked.add(key)) {
                            wanted.addLast(new long[]{cx + dx, cy + dy, cz + dz});
                        }
                    } else {
                        for (Find f : all) {
                            if (!taken.contains(f.key)) {
                                near.add(f);
                            }
                        }
                    }
                }
            }
        }
        // What was passed at speed isn't worth looking up any more.
        while (wanted.size() > 200) {
            long[] old = wanted.pollFirst();
            if (old != null) {
                asked.remove(key((int) old[0], (int) old[1], (int) old[2]));
            }
        }
        for (Find f : gold) {
            if (!taken.contains(f.key) && Math.abs(f.x - x) < w && Math.abs(f.y - y) < w && Math.abs(f.z - z) < w) {
                near.add(f);
            }
        }
        for (Find f : others) {
            if (!taken.contains(f.key) && Math.abs(f.x - x) < w && Math.abs(f.y - y) < w && Math.abs(f.z - z) < w) {
                near.add(f);
            }
        }
        return near;
    }

    /** Whether what was asked for is all known: for pictures. */
    public boolean settled() {
        return asked.isEmpty() && done.isEmpty();
    }

    /** The legendary ones that nobody has taken. */
    public List<Find> gold() {
        return gold.stream().filter(f -> !taken.contains(f.key)).toList();
    }

    /** Takes one for good. False if somebody has it already. */
    public boolean take(Find f) {
        return taken.add(f.key);
    }

    public void write(DataOutput out) throws IOException {
        out.writeInt(taken.size());
        for (long k : taken) {
            out.writeLong(k);
        }
    }

    public void read(DataInput in) throws IOException {
        for (int n = in.readInt(); n > 0; n--) {
            taken.add(in.readLong());
        }
    }
}
