package com.example.abyss.world.gen.places;

import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.PerSeed;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.island.Lift;
import com.example.abyss.world.gen.island.Town;
import com.example.abyss.world.gen.places.Canvas.Far;
import com.example.abyss.world.gen.places.Canvas.Piece;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.FineGrid;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Every shelter and every abandoned place of a seed's world: where they are, what they look like, and putting them into the ground.
 * <p>
 * Where they are is known for a whole layer at once, the first time anything asks about it ({@link Lies} finds the spots, {@link Rates} says
 * which have something): some thousands of spots, a few milliseconds. What stands at one is worked out when a chunk near it, or distant terrain,
 * needs it: whoever asks builds it, on the ground as their own generator makes it, and whoever asks meanwhile waits. It is then shared by all threads,
 * never changed, and kept while it is in use, so it is the same for every chunk and every voxel size and doesn't depend on which came first.
 */
public final class Places {

    private static final Map<Long, Places> BY_SEED = PerSeed.map();
    /** How many places are kept once they are built, those last asked for. */
    private static final int KEPT = 300;
    /** Spots are looked up in cells so wide, in blocks. */
    private static final int CELL = 128;
    /** How far a place may be built from its spot, where the spot itself is inside rock. */
    private static final int WALK = 36;
    /** Furthest anything may reach from its spot: what looks for places near a chunk looks so far. */
    static final int REACH = Sort.REACH + WALK;
    /** How many of the ways round a spot in a cave may go on into the open. */
    private static final double COVERED = 0.3;
    /** At how many blocks of what they built it is looked whether they are in view from the middle of the abyss, and how many of those may be. */
    static final int LOOKS = 80;
    static final int SHOWN = 2;
    /** The same of a shelter: they keep a lamp burning, so they are no secret, but nobody has all of theirs in view. */
    private static final int CORNER = LOOKS / 6;
    /** So far over a chunk there may be a ledge of The Edge with a tree that hangs down into it, and what comes down from the town is asked for up there. */
    private static final int LEDGES = 360;
    /** As high as {@link Town#possible} asks for the lifts alone: over that, for all of the town. */
    private static final int IN_THE_PIT = -41;
    private static final byte AIR = VoxelType.AIR.id();
    private static final byte FINE = VoxelType.FINE.id();
    private static final int CUBES = FineBlocks.CUBES;

    /** A spot with something at it. */
    private static final class Slot {
        final Spot spot;
        /** What to try to build there, in turn. */
        final List<Rates.Choice> choices;
        final int seen;
        /** Whether a lift comes down there; null while nobody has asked. */
        private volatile Boolean taken;
        private boolean nothing;
        private Place place;
        /** The others that it is one of, if only the first few that can be built are there; or null. And whether something else stands so near that they could meet. */
        Few few;
        boolean close;

        Slot(Spot spot, List<Rates.Choice> choices, int seen) {
            this.spot = spot;
            this.choices = choices;
            this.seen = seen;
        }
    }

    /** Of some spots for the same thing, the first so many where it can be built. */
    private static final class Few {
        final Sort sort;
        final int many;
        final List<Slot> tried = new ArrayList<>();
        /** Those it is; null while nobody has asked. */
        private volatile List<Slot> chosen;

        Few(Sort sort, int many) {
            this.sort = sort;
            this.many = many;
        }
    }

    /** What is known of a layer. */
    private static final class Known {
        final List<Slot> slots = new ArrayList<>();
        /** What leads elsewhere, and where it leads ({@link Elsewhere}): not among the slots, for nobody left it there. */
        final List<Few> elsewhere = new ArrayList<>();
        final LongMap<List<Slot>> cells = new LongMap<>();
        /** The shelter that is kept up there, if there is one. */
        Place shelter;
    }

    private final long seed;
    private final AtomicReferenceArray<Known> layers = new AtomicReferenceArray<>(Layer.values().length);
    private final Object[] locks = new Object[layers.length()];
    /** The places built, the one longest not asked for first. */
    private final LinkedHashMap<Slot, Boolean> built = new LinkedHashMap<>(64, 0.75f, true);

    /** One of its own, for whoever has to know that two come out the same; {@link #of} is the one that everybody shares. */
    Places(long seed) {
        this.seed = seed;
        for (int i = 0; i < locks.length; i++) {
            locks[i] = new Object();
        }
    }

    public static Places of(long seed) {
        return BY_SEED.computeIfAbsent(seed, Places::new);
    }

    /** Finds the places of a layer, if nothing has asked for them yet. */
    void find(Layer layer, ProceduralGenerator generator) {
        known(layer, generator);
    }

    // ------------------------------------------------------------------ where they are

    private Known known(Layer layer, ProceduralGenerator generator) {
        int l = layer.ordinal();
        Known known = layers.get(l);
        if (known == null) {
            if (layer == Layer.THE_EDGE) {
                // Its shelter keeps away from the lifts, so the search needs the town. The town is worked out with the help of threads that may be on their way to this very
                // lock, and nobody would ever get on: so it is waited for out here.
                Town.lifts(seed);
            }
            synchronized (locks[l]) {
                known = layers.get(l);
                if (known == null) {
                    known = search(layer, generator);
                    layers.set(l, known);
                }
            }
        }
        return known;
    }

    /**
     * Whether one of the town's lifts comes down close by a spot. May have to wait for the town, so it is never asked with anything locked, and only for
     * spots where the town could have one.
     */
    private boolean taken(Slot slot) {
        Boolean taken = slot.taken;
        if (taken == null) {
            Spot s = slot.spot;
            // As far as the ground under a place is looked at, and up to the ledges whose trees may hang down into that, for those ask the town whether they are in
            // its way: so nothing has to wait for the town later, with the spot locked.
            int top = (int) s.y() + REACH + 40 + LEDGES;
            taken = s.layer() == Layer.THE_EDGE && (town(s, Math.min(top, IN_THE_PIT)) || town(s, top)) && Town.lifts(seed).stream().anyMatch(l -> near(l, s.x(), s.y(), s.z()));
            slot.taken = taken;
        }
        return taken;
    }

    /** Whether the town could have anything round a spot, up to some height. */
    private boolean town(Spot s, int top) {
        int r = REACH + 40;
        return Town.possible(seed, (int) s.x() - r, (int) s.y() - r, (int) s.z() - r, 2 * r, top);
    }

    private static boolean near(Lift l, double x, double y, double z) {
        double a = Math.clamp((x - l.topX) * l.dirX + (z - l.topZ) * l.dirZ, 0, l.length);
        double ly = l.topY + (l.footY - l.topY) * a / l.length;
        return Math.hypot(x - l.topX - l.dirX * a, z - l.topZ - l.dirZ * a) < 60 && y > ly - 50 && y < ly + 60;
    }

    private Known search(Layer layer, ProceduralGenerator generator) {
        Known out = new Known();
        List<Spot> spots = Lies.of(seed, layer, generator);
        // The shelter first, for what was left behind keeps away from it.
        for (Shelter shelter : Shelter.values()) {
            if (shelter.layer == layer) {
                Slot at = settle(shelter, spots, generator);
                if (at != null) {
                    add(out, at);
                    out.shelter = at.place;
                }
            }
        }
        int kept = out.slots.size();
        List<Spot> some = new ArrayList<>();
        for (Spot s : spots) {
            if (new Dice(Dice.of(s.hash(), 0x5A4EL, 0, 0)).unit() < Rates.share(layer, s.lie(), Math.hypot(s.x(), s.z()))) {
                some.add(s);
            }
        }
        // Where two would be too close, the one with the higher number stays.
        some.sort(Comparator.comparingLong(Spot::hash).reversed());
        for (Spot s : some) {
            if (out.slots.subList(0, kept).stream().anyMatch(k -> apart(k.spot, s) < Rates.FROM_SHELTERS)) {
                continue;
            }
            // The town round the hole is one place: its houses stand side by side.
            if (s.lie() == Spot.Lie.BED || !near(out, s.x(), s.y(), s.z(), Rates.APART)) {
                List<Rates.Choice> choices = Rates.choices(s);
                if (!choices.isEmpty()) {
                    add(out, new Slot(s, choices, choices.stream().mapToInt(c -> c.sort().seen()).max().orElse(4)));
                }
            }
        }
        // What leads elsewhere comes last, so all that was there before is where it was.
        List<Slot> shelters = List.copyOf(out.slots.subList(0, kept));
        for (Elsewhere.Want w : Elsewhere.wants(seed, layer, spots)) {
            few(out, w, shelters);
        }
        for (Elsewhere.Want w : Elsewhere.insides(seed, layer)) {
            few(out, w, List.of());
        }
        return out;
    }

    /** Files the spots for something that leads elsewhere: first those as far from all else as anything is, then, for a layer that is full, some nearer by. */
    private static void few(Known out, Elsewhere.Want want, List<Slot> shelters) {
        Few few = new Few(want.sort(), want.many());
        for (double apart : new double[]{Rates.APART, Rates.APART / 2}) {
            for (Spot s : want.spots()) {
                if (few.tried.size() >= Elsewhere.tries(want)) {
                    break;
                }
                if (near(out, s.x(), s.y(), s.z(), apart) || shelters.stream().anyMatch(k -> apart(k.spot, s) < Rates.FROM_SHELTERS)
                        || Stream.concat(out.elsewhere.stream(), Stream.of(few)).flatMap(f -> f.tried.stream()).anyMatch(k -> apart(k.spot, s) < Rates.APART)) {
                    continue;
                }
                Slot slot = new Slot(s, List.of(new Rates.Choice(want.sort(), want.story())), want.sort().seen());
                slot.few = few;
                slot.close = apart < Rates.APART;
                few.tried.add(slot);
                file(out, slot);
            }
        }
        out.elsewhere.add(few);
    }

    private static double apart(Spot a, Spot b) {
        return Math.hypot(Math.hypot(a.x() - b.x(), a.z() - b.z()), a.y() - b.y());
    }

    /**
     * Where a shelter stands, already built: the best of the spots it could that takes it and doesn't show it to the middle of the abyss, but for a corner. If
     * all of them do, the one that shows least of it; null if none takes it.
     */
    private Slot settle(Shelter shelter, List<Spot> spots, ProceduralGenerator generator) {
        Slot out = null;
        int least = Integer.MAX_VALUE;
        for (Spot s : Shelters.wanted(shelter, seed, spots, generator)) {
            Slot slot = new Slot(s, List.of(new Rates.Choice(shelter.sort, shelter.story)), shelter.sort.seen());
            Place p = place(slot, generator);
            if (p == null) {
                continue;
            }
            // Bracket camp hangs out over the Hollow wherever it is, each part of it on a shelf of its own.
            int shown = shelter == Shelter.BRACKET_CAMP ? 0 : Cover.shown(p, generator, LOOKS);
            if (shown < least) {
                least = shown;
                out = slot;
            }
            if (shown <= CORNER) {
                break;
            }
        }
        return out;
    }

    private static void add(Known to, Slot slot) {
        to.slots.add(slot);
        file(to, slot);
    }

    private static void file(Known to, Slot slot) {
        long key = key(Math.floorDiv((int) slot.spot.x(), CELL), Math.floorDiv((int) slot.spot.y(), CELL), Math.floorDiv((int) slot.spot.z(), CELL));
        List<Slot> cell = to.cells.get(key);
        if (cell == null) {
            cell = new ArrayList<>(2);
            to.cells.put(key, cell);
        }
        cell.add(slot);
    }

    private static boolean near(Known in, double x, double y, double z, double within) {
        int r = (int) Math.ceil(within / CELL);
        int cx = Math.floorDiv((int) x, CELL);
        int cy = Math.floorDiv((int) y, CELL);
        int cz = Math.floorDiv((int) z, CELL);
        for (int j = -r; j <= r; j++) {
            for (int k = -r; k <= r; k++) {
                for (int i = -r; i <= r; i++) {
                    List<Slot> cell = in.cells.get(key(cx + i, cy + j, cz + k));
                    if (cell == null) {
                        continue;
                    }
                    for (Slot s : cell) {
                        double dx = s.spot.x() - x;
                        double dy = s.spot.y() - y;
                        double dz = s.spot.z() - z;
                        if (dx * dx + dy * dy + dz * dz < within * within) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static long key(int x, int y, int z) {
        return (x & 0xFFFFFL) << 40 | (y & 0xFFFFFL) << 20 | z & 0xFFFFFL;
    }

    /** Whether anything could stand between two heights: below the town, above the bottom. */
    private static boolean possible(int y0, int y1) {
        return y0 <= 0 && y1 > Layer.BOTTOM;
    }

    /** Calls back with every spot whose place may reach into a box of blocks, both corners included. */
    private void around(ProceduralGenerator generator, int x0, int y0, int z0, int x1, int y1, int z1, Consumer<Slot> each) {
        int r = REACH;
        if (!possible(y0 - r, y1 + r)) {
            return;
        }
        int top = Layer.forY(Math.min(y1 + r, 0)).ordinal();
        int bottom = Layer.forY(y0 - r).ordinal();
        for (int l = top; l <= bottom; l++) {
            Known in = known(Layer.values()[l], generator);
            if (in.slots.isEmpty()) {
                continue;
            }
            for (int cy = Math.floorDiv(y0 - r, CELL); cy <= Math.floorDiv(y1 + r, CELL); cy++) {
                for (int cz = Math.floorDiv(z0 - r, CELL); cz <= Math.floorDiv(z1 + r, CELL); cz++) {
                    for (int cx = Math.floorDiv(x0 - r, CELL); cx <= Math.floorDiv(x1 + r, CELL); cx++) {
                        List<Slot> cell = in.cells.get(key(cx, cy, cz));
                        if (cell == null) {
                            continue;
                        }
                        for (Slot s : cell) {
                            Spot at = s.spot;
                            if (at.x() > x0 - r && at.x() < x1 + r + 1 && at.y() > y0 - r && at.y() < y1 + r + 1 && at.z() > z0 - r && at.z() < z1 + r + 1) {
                                each.accept(s);
                            }
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ what stands there

    /** What stands at a spot, built on the ground as {@code generator} makes it if it isn't built yet; null if the ground wouldn't take anything. */
    private Place place(Slot slot, ProceduralGenerator generator) {
        return slot.few != null && !chosen(slot.few, generator).contains(slot) ? null : stands(slot, generator);
    }

    /** Which of some spots have what they are for: whoever asks first tries them in turn. */
    private List<Slot> chosen(Few few, ProceduralGenerator generator) {
        List<Slot> out = few.chosen;
        if (out == null) {
            few.tried.forEach(this::taken); // before anything is locked
            synchronized (few) {
                out = few.chosen;
                if (out == null) {
                    out = new ArrayList<>();
                    for (Slot s : few.tried) {
                        if (out.size() < few.many && stands(s, generator) != null && (!s.close || clear(s, generator))) {
                            out.add(s);
                        }
                    }
                    few.chosen = out;
                }
            }
        }
        return out;
    }

    /** Whether nothing else that people left is in any chunk that something is in. */
    private boolean clear(Slot slot, ProceduralGenerator generator) {
        Place p = stands(slot, generator);
        boolean[] clear = {true};
        around(generator, p.box[0], p.box[1], p.box[2], p.box[3], p.box[4], p.box[5], other -> {
            // What else leads elsewhere is far enough off, and isn't to be asked about from here.
            Place q = other.few != null || !clear[0] ? null : stands(other, generator);
            clear[0] &= q == null || q.pieces.stream().noneMatch(a -> p.pieces.stream().anyMatch(b -> a.cx() == b.cx() && a.cy() == b.cy() && a.cz() == b.cz()));
        });
        return clear[0];
    }

    private Place stands(Slot slot, ProceduralGenerator generator) {
        if (taken(slot)) {
            return null;
        }
        Place p;
        synchronized (slot) {
            if (slot.nothing) {
                return null;
            }
            if (slot.place == null) {
                slot.place = build(slot, generator);
                slot.nothing = slot.place == null;
            }
            p = slot.place;
        }
        if (p != null) {
            keep(slot);
        }
        return p;
    }

    /** Remembers that a place was asked for, and lets go of the one longest not asked for if there are too many. */
    private void keep(Slot slot) {
        Slot old = null;
        synchronized (built) {
            built.put(slot, true);
            if (built.size() > KEPT) {
                old = built.keySet().iterator().next();
                built.remove(old);
            }
        }
        if (old != null) {
            synchronized (old) {
                old.place = null;
            }
        }
    }

    private static Place build(Slot slot, ProceduralGenerator generator) {
        Spot s = slot.spot;
        Canvas ground = ground(s, generator);
        for (Rates.Choice c : slot.choices) {
            Place p = build(s, c.sort(), c.story(), ground.fresh());
            if (p != null) {
                return p;
            }
        }
        return null;
    }

    /**
     * The spot itself, or if that is inside rock, as where a ramp comes down right over it, the nearest one in the open the way it faces.
     */
    static Spot open(Spot s, Canvas on) {
        switch (s.lie()) {
            case WALL, TERRACE, SHELF, SHORE, BEACH, DROWNED, BED, WINDING -> {
                for (int far = 0; far <= WALK; far += 3) {
                    double x = s.x() + far * Math.cos(s.facing());
                    double z = s.z() + far * Math.sin(s.facing());
                    double y = on.floor(x, z, s.y(), 7, 9);
                    if (!Double.isNaN(y) && on.over(x, y, z, 4) >= 4) {
                        return s.moved(x, y, z, s.facing());
                    }
                }
            }
            default -> {
            }
        }
        return s;
    }

    static Place build(Spot at, Sort sort, Story story, ProceduralGenerator generator) {
        return build(at, sort, story, ground(at, generator));
    }

    /** All the ground round a spot that anything there could be built in. */
    private static Canvas ground(Spot at, ProceduralGenerator generator) {
        int x = (int) Math.floor(at.x());
        int y = (int) Math.floor(at.y());
        int z = (int) Math.floor(at.z());
        return new Canvas(generator::ground, generator.scratch(), x - REACH, y - REACH, z - REACH, x + REACH, y + REACH, z + REACH);
    }

    private static Place build(Spot at, Sort sort, Story story, Canvas seen) {
        Spot s = story.kept() ? at : open(at, seen);
        // Whoever stayed did so out of sight: in a cave if there is one, else in a hollow that is cut out for it now.
        Hollow in = null;
        if (sort.want() != null && Hollow.missing(s)) {
            in = Hollow.near(seen, s, sort.want());
            if (in == null) {
                return null;
            }
            s = in.spot(s);
        }
        if (in == null && (s.lie() == Spot.Lie.CAVE || s.lie() == Spot.Lie.TUNNEL) && !story.kept()) {
            Cover.Rock rock = (x, y, z) -> seen.bare(4 * x + 2, 4 * y + 2, 4 * z + 2);
            if (Cover.open(rock, s.x(), s.y() + 1.5, s.z(), 40, 24) > COVERED || Cover.shown(rock, s.x(), s.y() + 1.5, s.z())) {
                return null; // the mouth of a cave, and not in it
            }
        }
        int bx = (int) Math.floor(s.x());
        int by = (int) Math.floor(s.y());
        int bz = (int) Math.floor(s.z());
        // It may take all the room it needs, but no more than REACH from where its spot was.
        int side = in == null ? sort.side() : Math.min(REACH - (int) Math.ceil(Math.max(Math.abs(s.x() - at.x()), Math.abs(s.z() - at.z()))), Math.max(sort.side(), in.side()));
        int up = in == null ? Math.max(sort.up(), sort.want() == null ? 0 : (int) Work.ROOF + 2) : Math.min(REACH - (int) Math.ceil(Math.abs(s.y() - at.y())), Math.max(sort.up(), in.up()));
        Canvas on = seen.over(bx - side, by - sort.down(), bz - side, bx + side, by + up, bz + side);
        if (in != null && !in.cut(on)) {
            return null;
        }
        Work w = new Work(on, s, story, in, sort.want() != null && (in == null || !in.open()));
        w.seen = sort.seen();
        if (!sort.builder().build(w)) {
            return null;
        }
        if (!story.kept()) {
            Damage.of(w);
            on.settle(14);
            Reclaim.of(w);
            Rest.of(w);
            on.settle(0);
        }
        if (!w.sealed && !Rest.enter(w)) {
            return null;
        }
        if (!story.kept()) {
            on.flood(s.layer() == Layer.OCEANIA ? DomeGenerator.SEA << 2 : Integer.MIN_VALUE);
        }
        List<Piece> pieces = on.blocks();
        int[] box = on.box();
        if (box == null) {
            return null;
        }
        Place.Mouth mouth = in == null ? w.mouth : in.before();
        // Whoever meant to stay didn't settle where all that hunts in the shaft would see it.
        if (!story.kept() && Cover.shown(pieces, mouth, seen, (x, y, z) -> !seen.open(4 * x + 2, 4 * y + 2, 4 * z + 2), LOOKS) > SHOWN) {
            return null;
        }
        List<Far> far = new ArrayList<>();
        for (int stride = 2; stride <= w.seen; stride *= 2) {
            far.add(on.far(stride));
        }
        return new Place(s.hash(), sort.label(), s.layer(), story, w.door, w.facing, mouth, w.holders, w.dead, w.loose, w.moving, w.refuges, w.lit, w.posts, box, pieces, far);
    }

    // ------------------------------------------------------------------ into the ground

    /** Builds what stands in a chunk into it, once its ground is there and while its small cubes are still open. */
    public void build(ProceduralGenerator generator, VoxelData data, int cx, int cy, int cz) {
        int size = VoxelData.SIZE;
        int x0 = cx * size;
        int y0 = cy * size;
        int z0 = cz * size;
        around(generator, x0, y0, z0, x0 + size - 1, y0 + size - 1, z0 + size - 1, slot -> {
            Place p = place(slot, generator);
            if (p == null) {
                return;
            }
            for (Piece piece : p.pieces) {
                if (piece.cx() == cx && piece.cy() == cy && piece.cz() == cz) {
                    stamp(piece, data);
                }
            }
        });
    }

    private static void stamp(Piece piece, VoxelData data) {
        byte[] blocks = data.getBlocks();
        FineGrid fine = data.fine();
        int from = 0;
        for (int k = 0; k < piece.keys().length; k++) {
            int i = piece.keys()[k];
            byte id = piece.ids()[k];
            if (id != FINE) {
                blocks[i] = id;
                continue;
            }
            int slot = fine.fresh(blocks, i);
            for (int s = 0; s < CUBES; s++) {
                fine.set(slot, s, piece.cubes()[from + s]);
            }
            from += CUBES;
        }
    }

    /**
     * The same in the voxels of distant terrain: {@code n}³ of them, {@code stride} blocks wide, the first one voxel before block (baseX, baseY, baseZ).
     *
     * @return how many more of them can be seen now
     */
    public int sample(ProceduralGenerator generator, int baseX, int baseY, int baseZ, int stride, int n, byte[] out) {
        int x0 = baseX - stride;
        int y0 = baseY - stride;
        int z0 = baseZ - stride;
        int wide = n * stride;
        int[] more = {0};
        around(generator, x0, y0, z0, x0 + wide - 1, y0 + wide - 1, z0 + wide - 1, slot -> {
            if (slot.seen < stride) {
                return;
            }
            Place p = place(slot, generator);
            if (p == null) {
                return;
            }
            for (Far f : p.far) {
                if (f.stride() == stride) {
                    more[0] += stamp(f, x0 / stride, y0 / stride, z0 / stride, n, out);
                }
            }
        });
        return more[0];
    }

    /** @param ax where the first sample is, in voxels */
    private static int stamp(Far f, int ax, int ay, int az, int n, byte[] out) {
        FineGrid fine = n == VoxelData.SIZE + 2 ? FineGrid.active() : null;
        int more = 0;
        for (int k = 0; k < f.x().length; k++) {
            int a = f.x()[k] - ax;
            int b = f.z()[k] - az;
            int c = f.y()[k] - ay;
            if (a < 0 || b < 0 || c < 0 || a >= n || b >= n || c >= n) {
                continue;
            }
            int i = (c * n + b) * n + a;
            byte was = out[i];
            byte whole = f.whole()[k];
            if (whole != Canvas.KEEP) {
                out[i] = whole;
            } else if (fine != null && !VoxelType.isWater(was)) {
                if (a == 0 || b == 0 || c == 0 || a == n - 1 || b == n - 1 || c == n - 1) {
                    out[i] = FINE;
                } else {
                    int index = (c - 1) << 10 | (b - 1) << 5 | a - 1;
                    int s = was == FINE && fine.find(index) >= 0 ? fine.find(index) : fresh(fine, out, i, index, was == FINE ? AIR : was);
                    for (int j = 0; j < CUBES; j++) {
                        byte part = f.parts()[k * CUBES + j];
                        if (part != Canvas.KEEP) {
                            fine.set(s, j, part);
                        }
                    }
                }
            } else {
                out[i] = mostly(f.parts(), k * CUBES, was);
            }
            more += (VoxelType.isVisible(out[i]) ? 1 : 0) - (VoxelType.isVisible(was) ? 1 : 0);
        }
        return more;
    }

    /** Makes a sample small cubes, all of what it was. */
    private static int fresh(FineGrid fine, byte[] out, int i, int index, byte was) {
        int s = fine.freshSample(out, i, index);
        for (int j = 0; j < CUBES; j++) {
            fine.set(s, j, was);
        }
        return s;
    }

    /** What most of a voxel's parts are, or what it was if few of them changed. */
    private static byte mostly(byte[] parts, int from, byte was) {
        int solid = 0;
        int gone = 0;
        for (int j = 0; j < CUBES; j++) {
            byte p = parts[from + j];
            solid += p != Canvas.KEEP && VoxelType.isSolid(p) ? 1 : 0;
            gone += p == AIR ? 1 : 0;
        }
        if (solid < CUBES / 2) {
            return gone >= CUBES / 2 ? AIR : was;
        }
        byte best = was;
        int most = 0;
        for (int j = 0; j < CUBES; j++) {
            byte p = parts[from + j];
            if (p == Canvas.KEEP || !VoxelType.isSolid(p) || p == best) {
                continue;
            }
            int same = 0;
            for (int m = 0; m < CUBES; m++) {
                same += parts[from + m] == p ? 1 : 0;
            }
            if (same > most) {
                most = same;
                best = p;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ for whoever asks

    /** Everything that stands with its spot within some blocks of here, built if it isn't yet. */
    public List<Place> near(ProceduralGenerator generator, double x, double y, double z, double within) {
        List<Place> out = new ArrayList<>();
        int r = (int) Math.max(0, within - REACH);
        around(generator, (int) x - r, (int) y - r, (int) z - r, (int) x + r, (int) y + r, (int) z + r, slot -> {
            Place p = place(slot, generator);
            if (p != null && Math.hypot(Math.hypot(p.x - x, p.z - z), p.y - y) <= within) {
                out.add(p);
            }
        });
        return out;
    }

    /** The shelter people keep up in a layer, or null if it has none. */
    public Place shelter(Layer layer, ProceduralGenerator generator) {
        return known(layer, generator).shelter;
    }

    /** What of a sort there is in a layer that leads elsewhere, or that such leads to, built if it isn't yet ({@link Elsewhere}). */
    List<Place> elsewhere(Layer layer, Sort sort, ProceduralGenerator generator) {
        List<Place> out = new ArrayList<>();
        for (Few few : known(layer, generator).elsewhere) {
            if (few.sort == sort) {
                chosen(few, generator).forEach(s -> out.add(stands(s, generator)));
            }
        }
        return out;
    }

    /** Whether a block is part of a shelter that people keep up. Nothing is looked for: where a chunk was ever made, the shelters of its layer are known. */
    public boolean keeps(int x, int y, int z) {
        if (!possible(y, y)) {
            return false;
        }
        // One close to the end of its layer reaches into the next.
        for (int l = Layer.forY(y + REACH).ordinal(); l <= Layer.forY(y - REACH).ordinal(); l++) {
            Known known = layers.get(l);
            if (known != null && known.shelter != null && known.shelter.built(x, y, z)) {
                return true;
            }
        }
        return false;
    }

    /** All of a layer, built one by one, its shelter first. */
    public List<Place> in(Layer layer, ProceduralGenerator generator) {
        return in(layer, generator, Integer.MAX_VALUE);
    }

    /** The same of so many spots at most, from all over the layer; no other is built. */
    public List<Place> in(Layer layer, ProceduralGenerator generator, int most) {
        List<Slot> slots = known(layer, generator).slots;
        int n = Math.min(most, slots.size());
        List<Place> out = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            Place p = place(slots.get((int) ((long) k * slots.size() / n)), generator);
            if (p != null) {
                out.add(p);
            }
        }
        return out;
    }

    /**
     * Some of them by their numbers in {@link #spots}, built side by side; null for a spot where it came to nothing.
     *
     * @param generators one for each thread
     */
    public List<Place> these(Layer layer, List<Integer> which, Supplier<ProceduralGenerator> generators) {
        List<Slot> slots = known(layer, generators.get()).slots;
        return Arrays.asList(which.parallelStream().map(i -> place(slots.get(i), generators.get())).toArray(Place[]::new));
    }

    /**
     * Something of everything, to look at: the shelters, and one of each kind of place that was left, out of as many layers as there are.
     *
     * @param seen only what shows in voxels of at least so many blocks
     */
    public List<Place> some(ProceduralGenerator generator, int seen) {
        List<Place> out = new ArrayList<>();
        Set<String> had = new HashSet<>();
        for (Layer layer : Layer.values()) {
            Place shelter = shelter(layer, generator);
            if (shelter != null) {
                out.add(shelter);
            }
        }
        // Every layer in turn, from the bottom up, gives one of a kind nobody has given yet, until none has any.
        for (boolean more = true; more; ) {
            more = false;
            for (int l = layers.length() - 1; l >= 0; l--) {
                for (Slot s : known(Layer.values()[l], generator).slots) {
                    Rates.Choice first = s.choices.getFirst();
                    if (first.story().kept() || first.sort().seen() < seen || had.contains(first.sort().label())) {
                        continue;
                    }
                    Place p = place(s, generator);
                    if (p != null && !p.far.isEmpty() && p.far.getLast().stride() >= seen && had.add(p.name)) {
                        out.add(p);
                        more = true;
                        break;
                    }
                }
            }
        }
        return out;
    }

    /** Where the spots of a layer that have something are, without building it: x, y, z each. */
    public List<double[]> spots(Layer layer, ProceduralGenerator generator) {
        return known(layer, generator).slots.stream().map(s -> new double[]{s.spot.x(), s.spot.y(), s.spot.z()}).toList();
    }
}
