package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.Kept;
import com.example.abyss.world.gen.LayerGenerator;
import com.example.abyss.world.gen.PerSeed;
import com.example.abyss.world.gen.island.IslandSites.Settlement;
import com.example.abyss.world.gen.island.IslandSites.Spot;
import com.example.abyss.world.gen.island.TownGround.Site;
import com.example.abyss.world.gen.island.TownPlan.Plan;
import com.example.abyss.world.gen.island.TownPlan.Plot;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.FineGrid;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.stream.Stream;

/**
 * The town and the port as they stand in the world, with the path ({@link Road}) and the ropeway
 * ({@link Ropeway}) between them: what {@link TownPlan} planned, on the ground
 * {@link TownGround} made for it, built of {@link Buildings}. {@link IslandProcessor} stamps it over the
 * finished island, into chunks ({@link #stamp}) and into distant terrain ({@link #sample}).
 * <p>
 * Worked out once per seed, on a few quiet threads of its own, and shared read-only. {@link #prepare} starts it early.
 */
public final class Town implements Serializable {

    private static final int SIZE = VoxelData.SIZE;
    private static final byte AIR = VoxelType.AIR.id();
    private static final byte FINE = VoxelType.FINE.id();
    /** Up to this voxel size, distant buildings are drawn in quarters of a voxel. */
    private static final int FINE_STRIDE = 4;

    /** Nothing is built below this: the lowest ledge a lift goes to, and what holds its station up. */
    private static final int LOWEST = -340;

    /** Blocks from a tunnel's floor to its beams. */
    private static final int ROOF = 4;

    /** Furthest anything built is from the gate or the quay: the plan's square lies a little off them. */
    private static final int REACH = 800;

    /** How near the rough way the path and the ropeway keep, with what they need beside them. */
    private static final int BESIDE = Road.ASIDE + 40;
    private static final int CELL = 64;

    /** A town being worked out: first where it, the port and the ways between are, then the rest. */
    private record Making(CompletableFuture<Near> near, CompletableFuture<Town> town) {
    }

    /** Where any of it could be: the two places, and squares of {@value #CELL} blocks along the ways. */
    private record Near(Settlement site, Set<Long> cells) {

        static Near of(Settlement s) {
            Set<Long> cells = new HashSet<>();
            along(cells, s.road());
            // The stations aren't at the rough line's ends: near the places every chunk counts anyway.
            along(cells, s.ropeway().stream().map(t -> t.foot()).toList());
            return new Near(s, cells);
        }

        private static void along(Set<Long> cells, List<Spot> way) {
            for (int i = 1; i < way.size(); i++) {
                Spot a = way.get(i - 1);
                Spot b = way.get(i);
                int steps = Math.max(1, (int) (a.distance(b) / 16));
                for (int k = 0; k <= steps; k++) {
                    int x = a.x() + (b.x() - a.x()) * k / steps;
                    int z = a.z() + (b.z() - a.z()) * k / steps;
                    for (int j = Math.floorDiv(z - BESIDE, CELL); j <= Math.floorDiv(z + BESIDE, CELL); j++) {
                        for (int c = Math.floorDiv(x - BESIDE, CELL); c <= Math.floorDiv(x + BESIDE, CELL); c++) {
                            cells.add((long) c << 32 | j & 0xFFFFFFFFL);
                        }
                    }
                }
            }
        }

        boolean touches(int x, int z, int size) {
            if (within(site.gate(), x, z, size) || within(site.quay(), x, z, size)) {
                return true;
            }
            for (int j = Math.floorDiv(z, CELL); j <= Math.floorDiv(z + size - 1, CELL); j++) {
                for (int c = Math.floorDiv(x, CELL); c <= Math.floorDiv(x + size - 1, CELL); c++) {
                    if (cells.contains((long) c << 32 | j & 0xFFFFFFFFL)) {
                        return true;
                    }
                }
            }
            return false;
        }
    }

    private static final Map<Long, Making> BY_SEED = PerSeed.map();

    private final TownGround town;
    private final TownGround port;
    private final List<TownGround> grounds;
    private final Road road;
    /** The path to the port, and those to the lifts. */
    private final List<Road> roads;
    private final Ropeway ropeway;
    private final List<Lift> lifts;
    private final StreetLamps lamps;

    private Town(long seed) {
        Plan plan = TownPlan.forSeed(seed);
        CompletableFuture<TownGround> other = CompletableFuture.supplyAsync(() -> new TownGround(seed, plan.port()), pool());
        town = new TownGround(seed, plan.town());
        port = other.join();
        grounds = List.of(town, port);
        CompletableFuture<List<Lift>> rim = CompletableFuture.supplyAsync(() -> Lift.all(seed, plan, town), pool());
        road = Road.between(seed, plan.site().road(), plan, town, port, Stream.concat(plan.town().rope().stream(), plan.port().rope().stream())
                .map(IslandSites.Tower::foot).toList());
        lifts = rim.join();
        ropeway = new Ropeway(plan, town, port, lifts);
        roads = Stream.concat(Stream.of(road), lifts.stream().map(l -> l.road)).toList();
        lamps = new StreetLamps(plan, road, lifts, this::foot);
    }

    /**
     * A few threads that give way to everything else. What is worked out in parallel from one of them stays on them,
     * and off the cores the game draws and loads with.
     */
    private static final class Quiet {
        private static final ForkJoinPool POOL = new ForkJoinPool(4, pool -> {
            ForkJoinWorkerThread t = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(pool);
            t.setName("town-" + t.getPoolIndex());
            t.setPriority(Thread.MIN_PRIORITY + 1);
            return t;
        }, null, false);
    }

    private static Executor pool() {
        return Quiet.POOL;
    }

    /** Starts working out the town of a seed, so that it is ready when the first chunk needs it. */
    public static void prepare(long seed) {
        BY_SEED.computeIfAbsent(seed, s -> {
            Executor own = work -> Thread.ofPlatform().name("town").daemon().start(work);
            CompletableFuture<Near> near = CompletableFuture.supplyAsync(() -> Near.of(IslandSites.forSeed(s)), own);
            return new Making(near, near.thenApplyAsync(at -> Kept.of("town", s, Town.class, () -> new Town(s), Town.class), pool()));
        });
    }

    static Town forSeed(long seed) {
        prepare(seed);
        return BY_SEED.get(seed).town.join();
    }

    /**
     * Whether a box could hold any of the town, the port or the ways between: worth asking before waiting for them, since where
     * they are is known well before what they look like.
     */
    public static boolean possible(long seed, int x, int y0, int z, int size, int y1) {
        double nearest = Math.hypot(x + size / 2.0, z + size / 2.0) - size * 0.71;
        double furthest = Math.hypot(x + size / 2.0, z + size / 2.0) + size * 0.71;
        if (y1 < LOWEST || y0 > 800 || furthest < IslandShape.PIT_RADIUS * 0.4 || nearest > 4200 || y1 < -40 && nearest > IslandShape.PIT_RADIUS * 1.1) {
            return false;
        }
        prepare(seed);
        Near near = BY_SEED.get(seed).near.join();
        // In the pit there is only what the lifts go down to.
        return y1 < -40 || furthest < IslandShape.PIT_RADIUS * 0.8 ? within(near.site.gate(), x, z, size) : near.touches(x, z, size);
    }

    private static boolean within(Spot s, int x, int z, int size) {
        return x <= s.x() + REACH && x + size >= s.x() - REACH && z <= s.z() + REACH && z + size >= s.z() - REACH;
    }

    /** The middle of each building of a kind, for whoever wants to look at one: x, floor, z. */
    public static List<int[]> places(long seed, TownPlan.Kind kind) {
        Town t = forSeed(seed);
        return Stream.concat(t.town.sites.stream(), t.port.sites.stream()).filter(s -> s.plot().kind() == kind)
                .map(s -> new int[]{(int) s.plot().middleX(), s.floor() + 1, (int) s.plot().middleZ(), s.plot().faceX(), s.plot().faceZ()})
                .toList();
    }

    /**
     * Buildings on legs, the longest legs first, with which way is downhill from each: x, floor, z, and the
     * direction to the lowest ground under it.
     */
    public static List<int[]> onLegs(long seed, boolean stone) {
        return forSeed(seed).grounds.stream().flatMap(g -> g.legs.stream()
                        .filter(s -> stone == Buildings.onArches(s.plot().kind(), s.plot().age()))
                        .sorted(java.util.Comparator.comparingInt((Site s) -> -s.model().height)).limit(3)
                        .map(s -> {
                            Plot p = s.plot();
                            int best = Integer.MAX_VALUE;
                            int[] way = {0, 0};
                            for (int k = 0; k < 4; k++) {
                                int dx = (k & 1) == 0 ? 1 - k : 0;
                                int dz = (k & 1) == 0 ? 0 : 2 - k;
                                int c = g.column((int) (p.middleX() + dx * (p.width() / 2.0 - 1)), (int) (p.middleZ() + dz * (p.depth() / 2.0 - 1)));
                                if (g.under(c) < best) {
                                    best = g.under(c);
                                    way = new int[]{dx, dz};
                                }
                            }
                            return new int[]{(int) p.middleX(), s.floor() + 1 + s.model().height / 4, (int) p.middleZ(), way[0], way[1]};
                        })).toList();
    }

    /** Whether a tree would stand in the way here. */
    boolean clear(int x, int y, int z) {
        if (town.clear(x, z) || port.clear(x, z)) {
            return true;
        }
        for (Road r : roads) {
            TownGround tile = r.tile(x, z);
            if (tile != null && tile.clear(x, z)) {
                return true;
            }
        }
        return ropeway.over(x, y, z) || inTheWay(x, y, z);
    }

    /** Whether a tree on a ledge would stand in a lift's way. */
    boolean inTheWay(int x, int y, int z) {
        for (Lift l : lifts) {
            if (l.clears(x, y, z)) {
                return true;
            }
        }
        return false;
    }

    /** The ropeways down from the lip. */
    public static List<Lift> lifts(long seed) {
        return forSeed(seed).lifts;
    }

    /** The path between the town and the port: x, the surface's height and z, a block or so apart. */
    public static List<float[]> way(long seed) {
        Road r = forSeed(seed).road;
        return java.util.stream.IntStream.range(0, r.x.length).mapToObj(i -> new float[]{r.x[i], r.surface[i], r.z[i], r.bridge[i] ? 1 : r.tunnel[i] ? 2 : 0}).toList();
    }

    /** The ropeway's towers: x, the foot's height, z, and how tall. */
    public static List<int[]> towers(long seed) {
        return Ropeway.line(TownPlan.forSeed(seed)).stream()
                .map(t -> new int[]{t.foot().x(), t.foot().y(), t.foot().z(), t.height()}).toList();
    }

    /** Where the lanterns stand that light the streets and the ways out of town: x, the foot's height, z. */
    public static List<int[]> lanterns(long seed) {
        return forSeed(seed).lamps.posts.stream().map(p -> new int[]{p.site().plot().x(), Math.floorDiv(p.site().floor(), 4), p.site().plot().z()}).toList();
    }

    /** The surface one stands on in a column that a street or its bank has, in quarter blocks; {@link TownGround#NONE} anywhere else. */
    private int foot(int x, int z) {
        for (TownGround g : grounds(x, z, 1)) {
            int c = g.column(x, z);
            if (c < 0 || g.kind(c) == TownGround.WILD || !owns(g, c, x, z)) {
                continue;
            }
            return switch (g.kind(c)) {
                case TownGround.PAVED, TownGround.DECK, TownGround.PILE -> g.level(c);
                case TownGround.BANK -> (g.top(c) + 1) * 4;
                default -> TownGround.NONE;
            };
        }
        return TownGround.NONE;
    }

    StreetLamps lamps() {
        return lamps;
    }

    Road road() {
        return road;
    }

    Ropeway ropeway() {
        return ropeway;
    }

    /** Whether a column is for this ground to build where it meets another: what is built before banks, the places before the path. */
    private boolean owns(TownGround g, int c, int x, int z) {
        int mine = rank(g, c);
        boolean before = true;
        for (int k = 0; k < 2 + roads.size(); k++) {
            TownGround o = k == 0 ? town : k == 1 ? port : roads.get(k - 2).tile(x, z);
            if (o == g) {
                before = false;
                continue;
            }
            int d = o == null ? -1 : o.column(x, z);
            int other = d < 0 ? 0 : rank(o, d);
            if (other > mine || before && other == mine) {
                return false;
            }
        }
        return true;
    }

    private static int rank(TownGround g, int c) {
        if (g.kind(c) == TownGround.WILD || g.kind(c) == TownGround.BANK) {
            return g.kind(c);
        }
        // The edge of a street, over part of a block, gives way to one that covers all of it.
        return g.paved(c) && !g.whole(c) ? 2 : 3;
    }

    /** All grounds with anything in a box. */
    private List<TownGround> grounds(int x, int z, int span) {
        List<TownGround> out = new ArrayList<>(2);
        for (TownGround g : grounds) {
            if (x + span >= g.fromX && z + span >= g.fromZ && x < g.toX && z < g.toZ) {
                out.add(g);
            }
        }
        for (int j = Math.floorDiv(z, Road.TILE); j <= Math.floorDiv(z + span - 1, Road.TILE); j++) {
            for (int i = Math.floorDiv(x, Road.TILE); i <= Math.floorDiv(x + span - 1, Road.TILE); i++) {
                for (Road r : roads) {
                    TownGround g = r.tile(i * Road.TILE, j * Road.TILE);
                    if (g != null) {
                        out.add(g);
                    }
                }
            }
        }
        return out;
    }

    List<TownGround> grounds() {
        return grounds;
    }

    /** The bare island at a column of what is being filled. */
    interface Ground {
        /** Its highest block. */
        int top(int column);

        /** Whether that is naked rock. */
        boolean bare(int column);
    }

    // ------------------------------------------------------------------ chunks

    /** Builds what of the town is in rows {@code fromRow} to {@code toRow} of a chunk. */
    void stamp(byte[] blocks, int baseX, int baseY, int baseZ, int fromRow, int toRow, Ground ground) {
        FineGrid fine = FineGrid.active();
        for (TownGround g : grounds(baseX, baseZ, SIZE)) {
            if (baseY + toRow < g.lowest || baseY + fromRow > g.highest) {
                continue;
            }
            for (int lz = Math.max(0, g.fromZ - baseZ); lz < Math.min(SIZE, g.toZ - baseZ); lz++) {
                for (int lx = Math.max(0, g.fromX - baseX); lx < Math.min(SIZE, g.toX - baseX); lx++) {
                    int c = g.column(baseX + lx, baseZ + lz);
                    if (g.kind(c) != TownGround.WILD && owns(g, c, baseX + lx, baseZ + lz)) {
                        column(g, c, blocks, lz << 5 | lx, baseX + lx, baseY, baseZ + lz, fromRow, toRow, ground.top(lz * SIZE + lx),
                                ground.bare(lz * SIZE + lx), fine);
                    }
                }
            }
            for (Site s : g.sites) {
                build(g, s, false, blocks, baseX, baseY, baseZ, fromRow, toRow, fine);
            }
            for (Site s : g.legs) {
                build(g, s, true, blocks, baseX, baseY, baseZ, fromRow, toRow, fine);
            }
        }
        for (Site s : ropeway.towers) {
            build(null, s, true, blocks, baseX, baseY, baseZ, fromRow, toRow, fine);
        }
        for (Site s : lamps.in(baseX, baseZ, SIZE)) {
            build(null, s, true, blocks, baseX, baseY, baseZ, fromRow, toRow, fine);
        }
        int[] rope = ropeway.chunk(baseX >> 5, baseY >> 5, baseZ >> 5);
        for (int k = 0; rope != null && k < rope.length; k++) {
            int i = rope[k] >> 6 & 0x7FFF;
            if (i >> 10 >= fromRow && i >> 10 < toRow && (blocks[i] == AIR || blocks[i] == FINE)) {
                fine.set(fine.edit(blocks, i), rope[k] & 63, (byte) (rope[k] >> 21));
            }
        }
    }

    private static void column(TownGround g, int c, byte[] blocks, int at, int x, int baseY, int z, int fromRow, int toRow,
                               int was, boolean bare, FineGrid fine) {
        byte kind = g.kind(c);
        switch (kind) {
            case TownGround.BANK, TownGround.PLOT -> {
                int top = g.top(c);
                for (int ly = Math.max(fromRow, Math.min(top - 3, was) - baseY); ly < toRow && baseY + ly <= Math.max(top, was); ly++) {
                    int y = baseY + ly;
                    // Naked rock is only cut, and a bank against it is what fell out of the cutting.
                    VoxelType type = y > top ? VoxelType.AIR
                            : bare && kind == TownGround.BANK ? y > was ? VoxelType.RUBBLE : null
                            : kind == TownGround.PLOT && top > was ? VoxelType.COBBLE
                            : y == top ? soil(top) : y > top - 3 || y > was ? VoxelType.DIRT : null;
                    if (type != null) {
                        blocks[ly << 10 | at] = type.id();
                    }
                }
            }
            case TownGround.RAISED -> {
                int top = g.top(c);
                int under = g.under(c);
                for (int ly = Math.max(fromRow, Math.min(under, was) - baseY); ly < toRow && baseY + ly <= Math.max(top, was); ly++) {
                    int y = baseY + ly;
                    // Too dry and dark for grass down there.
                    blocks[ly << 10 | at] = (y == top ? g.cover(c) : y > under ? VoxelType.AIR : VoxelType.DIRT).id();
                }
            }
            case TownGround.FIELD, TownGround.FIELD_WALL -> {
                int ly = was - baseY;
                if (ly >= fromRow && ly < toRow && kind == TownGround.FIELD) {
                    blocks[ly << 10 | at] = VoxelType.DIRT.id();
                }
                if (ly + 1 >= fromRow && ly + 1 < toRow) {
                    int slot = fine.fresh(blocks, ly + 1 << 10 | at);
                    for (int k = 0; k < FineBlocks.CUBES; k++) {
                        int cx = x * 4 + (k & 3);
                        int cz = z * 4 + (k >> 2 & 3);
                        int cy = k >> 4;
                        int h = IslandShape.mix(cx, cz, 77) >>> 8 & 15;
                        boolean crop = (cz & 1) == 0 && h > 3 && cy < 2 + (h & 1);
                        boolean stone = cy < 3 - (h == 0 ? 1 : 0);
                        if (kind == TownGround.FIELD ? crop : stone) {
                            fine.set(slot, k, (kind == TownGround.FIELD ? VoxelType.CROP : h < 6 ? VoxelType.RUBBLE : VoxelType.COBBLE).id());
                        }
                    }
                }
            }
            case TownGround.STUMPS -> stumps(blocks, at, x, baseY, z, fromRow, toRow, was, fine);
            case TownGround.PAVED -> pave(g, c, blocks, at, baseY, fromRow, toRow, was, bare, fine);
            default -> deck(g, c, blocks, at, x, baseY, z, fromRow, toRow, was, fine);
        }
    }

    /** What feet, dragged logs and chips have left of the forest floor. */
    private static VoxelType trodden(int x, int z) {
        int patch = IslandShape.mix(Math.floorDiv(x + z, 5), Math.floorDiv(x - z, 5), 12) >>> 9 & 1023;
        int h = IslandShape.mix(x, z, 78) >>> 9 & 1023;
        return h < 60 ? VoxelType.PLANK : h < 200 + patch / 2 ? VoxelType.DIRT : VoxelType.GRASS;
    }

    /** Blocks between stumps, about. */
    private static final int FELLED = 6;

    private static void stumps(byte[] blocks, int at, int x, int baseY, int z, int fromRow, int toRow, int was, FineGrid fine) {
        int ly = was - baseY;
        if (ly >= fromRow && ly < toRow) {
            blocks[ly << 10 | at] = trodden(x, z).id();
        }
        int h = IslandShape.mix(Math.floorDiv(x, FELLED), Math.floorDiv(z, FELLED), 79) >>> 7;
        if (++ly < fromRow || ly >= toRow || Math.floorMod(x, FELLED) != h % (FELLED - 1) || Math.floorMod(z, FELLED) != (h >> 6) % (FELLED - 1) || (h >> 12) % 4 == 0) {
            return;
        }
        int slot = fine.fresh(blocks, ly << 10 | at);
        int tall = 2 + (h >> 14 & 1);
        for (int k = 0; k < FineBlocks.CUBES; k++) {
            boolean corner = ((k & 3) == 0 || (k & 3) == 3) && ((k >> 2 & 3) == 0 || (k >> 2 & 3) == 3);
            int y = k >> 4;
            if (y < tall && !(corner && y > 0)) {
                fine.set(slot, k, (y == tall - 1 ? VoxelType.PLANK : VoxelType.WOOD).id());
            }
        }
    }

    /** What bare ground at a height is: grass, or the beach's sand. */
    private static VoxelType soil(int top) {
        return top <= IslandShape.SEA_LEVEL + 2 ? VoxelType.SAND : VoxelType.GRASS;
    }

    private static void pave(TownGround g, int c, byte[] blocks, int at, int baseY, int fromRow, int toRow, int was, boolean bare, FineGrid fine) {
        int low = g.level(c);
        int high = low;
        for (int k = 0; k < 16; k++) {
            high = Math.max(high, g.quarter(c, k));
        }
        // Nothing grows on naked rock, or in a tunnel.
        VoxelType top = g.cover(c);
        byte cover = (top == VoxelType.GRASS && (bare || g.bored(c) != 0) ? VoxelType.DIRT : top).id();
        // In a tunnel, up to its roof, with a beam across here and there.
        int roof = g.bored(c) == 0 ? Integer.MAX_VALUE : Math.floorDiv(high, 4) + ROOF;
        for (int ly = Math.max(fromRow, Math.min(Math.floorDiv(low, 4) - 1, was) - baseY); ly < toRow; ly++) {
            int y = baseY + ly;
            int q = y * 4;
            int i = ly << 10 | at;
            if (q >= high) {
                if (y > was || y > roof) {
                    break;
                }
                blocks[i] = y == roof && g.bored(c) == 2 ? VoxelType.TIMBER.id() : AIR;
            } else if (q + 4 <= low) {
                if (q + 8 > low) {
                    blocks[i] = cover;
                } else if (y > was) {
                    blocks[i] = VoxelType.COBBLE.id();
                }
            } else {
                int slot = fine.fresh(blocks, i);
                for (int k = 0; k < FineBlocks.CUBES; k++) {
                    int s = g.quarter(c, k & 15);
                    boolean street = s != TownGround.NONE;
                    if (q + (k >> 4) < (street ? s : low)) {
                        fine.set(slot, k, street ? cover : bare ? VoxelType.RUBBLE.id() : soil(Math.floorDiv(low, 4) - 1).id());
                    }
                }
            }
        }
    }

    /** A bridge or the jetty: boards on beams, rails along a bridge, and piles here and there. */
    private static void deck(TownGround g, int c, byte[] blocks, int at, int x, int baseY, int z, int fromRow, int toRow, int was, FineGrid fine) {
        int low = g.level(c);
        int under = Math.floorDiv(low - 3, 4);
        boolean rails = false;
        for (int k = 0; k < 16; k++) {
            rails |= g.rail(c, k);
        }
        for (int ly = fromRow; ly < toRow; ly++) {
            int y = baseY + ly;
            int q = y * 4;
            int i = ly << 10 | at;
            if (y > was && y < under && g.kind(c) == TownGround.PILE) {
                blocks[i] = VoxelType.TIMBER.id();
            }
            if (y < under || q > low + 12) {
                continue;
            }
            byte now = blocks[i];
            int slot = -1;
            for (int k = 0; k < FineBlocks.CUBES; k++) {
                int s = g.quarter(c, k & 15);
                if (s == TownGround.NONE) {
                    continue;
                }
                int d = q + (k >> 4) - s;
                // A post every other block.
                boolean post = (k & 3) == 1 && (k >> 2 & 3) == 1 && ((x + z & 1) == 0);
                VoxelType type = d < -3 ? null : d == -3 ? ((k & 3) == 1 ? VoxelType.TIMBER : null) : d < 0 ? VoxelType.PLANK
                        : g.rail(c, k & 15) && d == 4 || rails && post && d < 4 ? VoxelType.TIMBER : y <= was ? VoxelType.AIR : null;
                if (type != null && (type != VoxelType.AIR || now != AIR)) {
                    slot = slot < 0 ? fine.edit(blocks, i) : slot;
                    fine.set(slot, k, type.id());
                }
            }
        }
    }

    /** The cube of a site's model at an offset in cubes from its plot's corner: how far along the front. */
    private static int across(Site s, int cx, int cz) {
        Plot p = s.plot();
        int u = p.faceZ() < 0 ? cx : p.faceZ() > 0 ? p.width() * 4 - 1 - cx : cz;
        return s.mirrored() ? s.model().width - 1 - u : u;
    }

    /** And how far back from it. */
    private static int back(Site s, int cx, int cz) {
        Plot p = s.plot();
        return p.faceZ() < 0 ? cz : p.faceZ() > 0 ? p.depth() * 4 - 1 - cz : p.faceX() < 0 ? cx : p.width() * 4 - 1 - cx;
    }

    private static void build(TownGround g, Site s, boolean legs, byte[] blocks, int baseX, int baseY, int baseZ, int fromRow, int toRow, FineGrid fine) {
        Plot p = s.plot();
        Model m = s.model();
        int margin = Model.MARGIN / 4;
        int xa = Math.max(baseX, p.x() - margin);
        int xb = Math.min(baseX + SIZE - 1, p.x() + p.width() + margin - 1);
        int za = Math.max(baseZ, p.z() - margin);
        int zb = Math.min(baseZ + SIZE - 1, p.z() + p.depth() + margin - 1);
        int ya = Math.max(baseY + fromRow, s.floor());
        int yb = Math.min(baseY + toRow - 1, s.floor() + m.height / 4);
        for (int y = ya; y <= yb && xa <= xb; y++) {
            int my = (y - s.floor() - 1) * 4;
            for (int z = za; z <= zb; z++) {
                for (int x = xa; x <= xb; x++) {
                    int cx = (x - p.x()) * 4;
                    int cz = (z - p.z()) * 4;
                    byte whole = m.block(across(s, cx, cz) & ~3, my, back(s, cx, cz) & ~3);
                    if (whole == Model.NONE) {
                        continue;
                    }
                    int i = y - baseY << 10 | z - baseZ << 5 | x - baseX;
                    byte now = blocks[i];
                    boolean own = !legs && x >= p.x() && z >= p.z() && x < p.x() + p.width() && z < p.z() + p.depth();
                    if (!own && (VoxelType.isWater(now) || VoxelType.isOpaque(now) && now != VoxelType.LEAVES.id())) {
                        continue; // eaves and signs stop at a bank, and legs in the ground
                    }
                    int c = legs && g != null ? g.column(x, z) : -1;
                    boolean foot = c >= 0 && g.kind(c) == TownGround.RAISED && y == g.under(c) + 1;
                    if (whole >= 0 && !foot) {
                        blocks[i] = whole;
                        continue;
                    }
                    int slot = -1;
                    for (int k = 0; k < FineBlocks.CUBES; k++) {
                        int qx = cx + (k & 3);
                        int qz = cz + (k >> 2 & 3);
                        byte cube = m.at(across(s, qx, qz), my + (k >> 4), back(s, qx, qz));
                        if (cube != Model.NONE) {
                            slot = slot < 0 ? fine.edit(blocks, i) : slot;
                            // Timber stands on a stone, out of the wet.
                            fine.set(slot, k, foot && k < 32 && cube == VoxelType.TIMBER.id() ? VoxelType.STONE.id() : cube);
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ distant terrain

    /**
     * The same in distant voxels: grid as in {@link LayerGenerator#sample}, (ox, oy, oz) its first
     * sample. Houses are solid there, and in the smaller voxels drawn in quarters.
     */
    void sample(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow, Ground ground) {
        int span = n * stride;
        FineGrid fine = stride > 1 && stride <= FINE_STRIDE && n == SIZE + 2 ? FineGrid.active() : null;
        for (TownGround g : grounds(ox - stride, oz - stride, span + 2 * stride)) {
            if (oy + toRow * stride < g.lowest || oy + (fromRow - 1) * stride > g.highest) {
                continue;
            }
            int a0 = Math.max(0, Math.ceilDiv(g.fromX - ox, stride));
            int a1 = Math.min(n - 1, Math.floorDiv(g.toX - 1 - ox, stride));
            int b1 = Math.min(n - 1, Math.floorDiv(g.toZ - 1 - oz, stride));
            for (int b = Math.max(0, Math.ceilDiv(g.fromZ - oz, stride)); b <= b1; b++) {
                for (int a = a0; a <= a1; a++) {
                    int x = ox + a * stride;
                    int z = oz + b * stride;
                    int c = g.column(x, z);
                    if (g.kind(c) != TownGround.WILD && owns(g, c, x, z)) {
                        far(g, c, out, b * n + a, oy, stride, n, fromRow, toRow, ground.top(b * n + a), ground.bare(b * n + a));
                    }
                }
            }
            for (Site s : g.sites) {
                far(s, false, out, ox, oy, oz, stride, n, fromRow, toRow, fine);
            }
            for (Site s : g.legs) {
                far(s, true, out, ox, oy, oz, stride, n, fromRow, toRow, fine);
            }
        }
        for (Site s : ropeway.towers) {
            far(s, true, out, ox, oy, oz, stride, n, fromRow, toRow, fine);
        }
        if (stride <= FINE_STRIDE) {
            for (Site s : lamps.in(ox, oz, span)) {
                far(s, true, out, ox, oy, oz, stride, n, fromRow, toRow, fine);
            }
        }
        if (stride == 2 && fine != null) {
            rope(out, ox, oy, oz, stride, n, fromRow, toRow, fine);
        }
    }

    /** The rope in the smallest distant voxels: in bigger ones they would be many times too thick. */
    private void rope(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow, FineGrid fine) {
        int half = stride / 2;
        int span = n * stride;
        Map<Integer, Integer> slots = new HashMap<>();
        for (int cy = Math.floorDiv(oy - half, SIZE); cy <= Math.floorDiv(oy + span, SIZE); cy++) {
            for (int cz = Math.floorDiv(oz - half, SIZE); cz <= Math.floorDiv(oz + span, SIZE); cz++) {
                for (int cx = Math.floorDiv(ox - half, SIZE); cx <= Math.floorDiv(ox + span, SIZE); cx++) {
                    int[] cubes = ropeway.chunk(cx, cy, cz);
                    for (int q = 0; cubes != null && q < cubes.length; q++) {
                        int i = cubes[q] >> 6 & 0x7FFF;
                        int x = (cx * SIZE + (i & 31) - ox + half) * 4 + (cubes[q] & 3);
                        int z = (cz * SIZE + (i >> 5 & 31) - oz + half) * 4 + (cubes[q] >> 2 & 3);
                        int y = (cy * SIZE + (i >> 10) - oy + half) * 4 + (cubes[q] >> 4 & 3);
                        int a = Math.floorDiv(x, 4 * stride);
                        int b = Math.floorDiv(z, 4 * stride);
                        int c = Math.floorDiv(y, 4 * stride);
                        if (a < 1 || b < 1 || c < Math.max(1, fromRow) || a >= n - 1 || b >= n - 1 || c >= Math.min(n - 1, toRow)) {
                            continue;
                        }
                        int at = (c * n + b) * n + a;
                        if (out[at] == AIR) {
                            slots.put(at, fine.freshSample(out, at, c - 1 << 10 | b - 1 << 5 | a - 1));
                        }
                        Integer slot = slots.get(at);
                        if (slot != null) {
                            fine.set(slot, y / stride % 4 << 4 | z / stride % 4 << 2 | x / stride % 4, (byte) (cubes[q] >> 21));
                        }
                    }
                }
            }
        }
    }

    private static void far(TownGround g, int c, byte[] out, int col, int oy, int stride, int n, int fromRow, int toRow, int was, boolean bare) {
        byte kind = g.kind(c);
        boolean raised = kind == TownGround.RAISED;
        boolean deck = kind == TownGround.DECK || kind == TownGround.PILE;
        int top = kind == TownGround.PAVED || deck ? Math.floorDiv(g.level(c) - 1, 4) : g.top(c);
        VoxelType cover = switch (kind) {
            case TownGround.BANK -> bare ? VoxelType.RUBBLE : soil(top);
            case TownGround.PLOT -> top > was ? VoxelType.COBBLE : soil(top);
            // Rows with bare earth between them: as much of each as near by.
            case TownGround.FIELD -> (IslandShape.mix(c, 31) >>> 9 & 7) < 3 ? VoxelType.CROP : VoxelType.DIRT;
            case TownGround.FIELD_WALL -> VoxelType.COBBLE;
            case TownGround.STUMPS -> trodden(g.x0 + c % g.width, g.z0 + c / g.width);
            default -> g.cover(c);
        };
        for (int row = fromRow; row < toRow; row++) {
            int y = oy + row * stride;
            int i = row * n * n + col;
            if (deck) {
                if (y <= top && y + stride > top) {
                    out[i] = cover.id();
                }
            } else if (y > top) {
                if (y <= was && (g.bored(c) == 0 || y <= top + ROOF)) {
                    out[i] = AIR;
                }
            } else if (y + stride > top) {
                out[i] = bare && kind == TownGround.BANK && top <= was ? out[i] : cover.id();
            } else if (raised) {
                if (y > was && y <= g.under(c)) {
                    out[i] = VoxelType.DIRT.id();
                }
            } else if (y > was) {
                out[i] = (kind != TownGround.BANK ? VoxelType.COBBLE : bare ? VoxelType.RUBBLE : VoxelType.DIRT).id();
            }
        }
    }

    private static void far(Site s, boolean legs, byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow, FineGrid fine) {
        Plot p = s.plot();
        Model m = s.model();
        int half = stride / 2;
        int margin = Model.MARGIN / 4;
        int a0 = Math.max(0, Math.floorDiv(p.x() - margin - ox + half, stride));
        int a1 = Math.min(n - 1, Math.floorDiv(p.x() + p.width() + margin - 1 - ox + half, stride));
        int b0 = Math.max(0, Math.floorDiv(p.z() - margin - oz + half, stride));
        int b1 = Math.min(n - 1, Math.floorDiv(p.z() + p.depth() + margin - 1 - oz + half, stride));
        int c0 = Math.max(fromRow, Math.floorDiv(s.floor() - oy + half, stride));
        int c1 = Math.min(toRow - 1, Math.floorDiv(s.floor() + m.height / 4 - oy + half, stride));
        if (a0 > a1 || b0 > b1) {
            return;
        }
        int[] counts = new int[VoxelType.count()];
        byte[] parts = new byte[FineBlocks.CUBES];
        for (int c = c0; c <= c1; c++) {
            int my = (oy + c * stride - half - s.floor() - 1) * 4;
            for (int b = b0; b <= b1; b++) {
                int cz = (oz + b * stride - half - p.z()) * 4;
                for (int a = a0; a <= a1; a++) {
                    int cx = (ox + a * stride - half - p.x()) * 4;
                    int i = (c * n + b) * n + a;
                    byte now = out[i];
                    if (now == FINE) {
                        continue; // where two buildings meet, the first has it
                    }
                    boolean open = !VoxelType.isOpaque(now) || now == VoxelType.LEAVES.id();
                    if (legs && !open) {
                        continue;
                    }
                    boolean inner = a > 0 && b > 0 && c > 0 && a < n - 1 && b < n - 1 && c < n - 1;
                    if (fine == null || !inner || !open) {
                        byte type = mostly(s, cx, my, cz, stride * 4, counts);
                        if (type != Model.NONE) {
                            out[i] = type;
                        } else if (now == VoxelType.PLANK.id() && stride > 2
                                && mostly(s, cx, my + stride * 4, cz, stride * 4, counts) == Model.NONE) {
                            // A floor on legs, a block thick, with too little of the house over it to be drawn:
                            // from above that is the roof, not a platform.
                            out[i] = roof(s, cx, cz, stride * 4, counts, now);
                        }
                        continue;
                    }
                    boolean any = false;
                    boolean same = true;
                    for (int k = 0; k < FineBlocks.CUBES; k++) {
                        parts[k] = mostly(s, cx + (k & 3) * stride, my + (k >> 4) * stride, cz + (k >> 2 & 3) * stride, stride, counts);
                        any |= parts[k] != Model.NONE;
                        same &= parts[k] == parts[0];
                    }
                    if (any && same) {
                        out[i] = parts[0];
                    } else if (any) {
                        int slot = fine.freshSample(out, i, c - 1 << 10 | b - 1 << 5 | a - 1);
                        for (int k = 0; k < FineBlocks.CUBES; k++) {
                            fine.set(slot, k, parts[k] == Model.NONE ? AIR : parts[k]);
                        }
                    }
                }
            }
        }
    }

    /** What shows of a model from above in a square {@code size} small cubes wide: its commonest material, or {@code none}. */
    private static byte roof(Site s, int cx, int cz, int size, int[] counts, byte none) {
        Model m = s.model();
        java.util.Arrays.fill(counts, 0);
        int step = size / 8 | 1;
        int best = none;
        for (int z = cz; z < cz + size; z += step) {
            for (int x = cx; x < cx + size; x += step) {
                int u = across(s, x, z);
                int v = back(s, x, z);
                int y = m.height + Model.MARGIN;
                while (y >= 0 && (m.at(u, y, v) == Model.NONE || m.at(u, y, v) == AIR)) {
                    y--;
                }
                if (y >= 0) {
                    int type = m.at(u, y, v);
                    counts[type]++;
                    best = counts[type] > counts[best] ? type : best;
                }
            }
        }
        return (byte) best;
    }

    /**
     * What a cube of a model {@code size} small cubes wide looks like from outside, or NONE if it is mostly open:
     * its commonest material, or in cubes too big for a beam or a window one picked by how much of it there is,
     * so that a wall of them has as much of each as the wall near by.
     */
    private static byte mostly(Site s, int cx, int cy, int cz, int size, int[] counts) {
        Model m = s.model();
        // Odd, or every sample would fall on the same quarter of a block.
        int step = size < 16 ? 1 : size / 8 | 1;
        int filled = 0;
        int all = 0;
        int best = -1;
        java.util.Arrays.fill(counts, 0);
        for (int z = cz; z < cz + size; z += step) {
            for (int x = cx; x < cx + size; x += step) {
                int u = across(s, x, z);
                int v = back(s, x, z);
                for (int y = cy; y < cy + size; y += step) {
                    all++;
                    byte cube = m.at(u, y, v);
                    if (cube == Model.NONE) {
                        continue;
                    }
                    filled++;
                    if (cube != AIR) {
                        // Panes show the dark behind them.
                        int type = cube == VoxelType.GLASS.id() ? VoxelType.SLATE.id() : cube;
                        counts[type] += m.outer(u, y, v) ? 64 : 1;
                        best = best < 0 || counts[type] > counts[best] ? type : best;
                    }
                }
            }
        }
        // A house is less than half of the biggest voxels: then as many of them stand as fill what the houses do.
        float share = filled / (float) all;
        boolean stands = size < 32 ? share >= 0.5f
                : share * 2 > (IslandShape.mix(IslandShape.mix(cx, cz, 5), cy, size) >>> 8 & 1023) / 1024f;
        if (!stands || best < 0 && m.hollow) {
            return Model.NONE;
        }
        if (best >= 0 && size >= 4) {
            int sum = 0;
            for (int count : counts) {
                sum += count;
            }
            int pick = (int) ((IslandShape.mix(IslandShape.mix(cx, cy, cz), size) >>> 8 & 1023) / 1024f * sum);
            for (int type = 0; type < counts.length; type++) {
                pick -= counts[type];
                if (pick < 0) {
                    return (byte) type;
                }
            }
        }
        return best < 0 ? VoxelType.PLANK.id() : (byte) best;
    }
}
