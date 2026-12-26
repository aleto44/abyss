package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Canvas.Far;
import com.example.abyss.world.gen.places.Canvas.Piece;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shelters and the abandoned places of a world: the same for everybody, all there, standing on something, and somebody can walk into them. */
@Tag("slow")
class PlacesTest {

    private static final long[] SEEDS = {42, 1749940626L, -1155869325L, 431529176L};
    /** How many places of a layer are looked at, at most. */
    private static final int SOME = 40;
    /** How open the least hidden place may stand, and how open a layer's do between them. */
    private static final double BARE = 0.5;
    private static final double COVERED = 0.2;
    /** At how many blocks of what was left behind it is looked whether the middle of the abyss sees them, and how many of those it may. */
    private static final int LOOKS = 240;
    private static final int SHOWN = 14;
    /** How many cubes may hang about a place in the Gardens. */
    private static final int ADRIFT = 150;

    /** The places of a seed once more, each built in another order than those everybody shares. */
    private static final Map<Long, Places> AGAIN = new ConcurrentHashMap<>();

    static Stream<Arguments> layers() {
        return LongStream.of(SEEDS).boxed().flatMap(seed -> Stream.of(Layer.values()).filter(PlacesTest::has).map(layer -> Arguments.of(seed, layer)));
    }

    private static boolean has(Layer layer) {
        return layer != Layer.SURFACE && layer != Layer.THE_SOURCE;
    }

    private static String at(Place p) {
        return String.format(Locale.ROOT, "%s %s at %.1f %.1f %.1f", p.name, p.story, p.x, p.y, p.z);
    }

    // ------------------------------------------------------------------ from afar

    /** What only people make down there, so that none of it is taken for the ground. */
    private static final Set<VoxelType> MADE = EnumSet.of(VoxelType.PLANK, VoxelType.TIMBER, VoxelType.COBBLE, VoxelType.THATCH, VoxelType.CANVAS, VoxelType.CLOTH,
            VoxelType.IRON, VoxelType.PLASTER, VoxelType.SLATE, VoxelType.TILE, VoxelType.GLASS, VoxelType.MARBLE, VoxelType.OCHRE, VoxelType.WICKER);

    /** The older people's stone, which is only theirs where the ground has none of it. */
    private static final Set<VoxelType> CARRIED = EnumSet.of(VoxelType.SANDSTONE, MADE.toArray(VoxelType[]::new));

    /**
     * Each place covers about as much of the view in distant terrain as it does near by. {@code DistantTerrainTest} looks at everything in a view 256 blocks
     * wide, where a hut could be missing without anybody noticing; this looks at nothing but what somebody built.
     */
    @ParameterizedTest
    @MethodSource("layers")
    void asThickAsItIsFromAfar(long seed, Layer layer) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        double near = 0;
        double[] far = new double[3];
        Set<VoxelType> made = layer == Layer.THE_EDGE || layer == Layer.OCEANIA ? MADE : CARRIED;
        for (Place p : BuiltPlaces.some(seed, layer, generator, 100)) {
            Outline own = new Outline(1, made);
            for (Piece piece : p.pieces) {
                own.add(piece);
            }
            near += own.size();
            for (Far f : p.far) {
                Outline o = new Outline(f.stride(), made);
                o.add(f);
                if (f.stride() <= 4) {
                    far[f.stride() / 4] += o.size();
                } else if (f.stride() == 8 && p.kept()) {
                    // Some are made of the stone they stand on: then it is enough that there is something.
                    assertTrue(f.x().length > 0 && o.size() < 2 * own.size() + 192, at(p) + ": " + own.size() + " near by, " + o.size() + " at 8-block voxels");
                }
            }
        }
        if (near > 60) { // small things on ledges and in caves are lost further off, as they should be
            assertTrue(far[0] > 0.6 * near && far[0] < 1.3 * near, near + " near by, " + far[0] + " at 2-block voxels");
            assertTrue(far[1] > 0.4 * near && far[1] < 1.5 * near, near + " near by, " + far[1] + " at 4-block voxels");
        }
    }

    /** How much something covers, seen from above, from the front and from the side together, in square blocks. */
    private static final class Outline {
        private final int stride;
        private final Set<VoxelType> made;
        private final Set<Long> seen = new HashSet<>();

        Outline(int stride, Set<VoxelType> made) {
            this.stride = stride;
            this.made = made;
        }

        double size() {
            return seen.size() * stride * stride / 16.0;
        }

        private void add(int x, int y, int z, byte id) {
            if (id != Canvas.KEEP && made.contains(VoxelType.byId(id))) {
                long a = x & 0xFFFFFFFL;
                long b = y & 0xFFFFFFFL;
                long c = z & 0xFFFFFFFL;
                seen.add(b << 28 | c);
                seen.add(1L << 60 | a << 28 | c);
                seen.add(2L << 60 | a << 28 | b);
            }
        }

        void add(Piece p) {
            int from = 0;
            for (int k = 0; k < p.keys().length; k++) {
                int i = p.keys()[k];
                boolean fine = p.ids()[k] == VoxelType.FINE.id();
                for (int s = 0; s < FineBlocks.CUBES; s++) {
                    add((p.cx() << 5 | i & 31) << 2 | s & 3, (p.cy() << 5 | i >> 10) << 2 | s >> 4, (p.cz() << 5 | i >> 5 & 31) << 2 | s >> 2 & 3,
                            fine ? p.cubes()[from + s] : p.ids()[k]);
                }
                from += fine ? FineBlocks.CUBES : 0;
            }
        }

        void add(Far f) {
            for (int k = 0; k < f.x().length; k++) {
                for (int s = 0; s < FineBlocks.CUBES; s++) {
                    boolean whole = f.whole()[k] != Canvas.KEEP || f.parts().length == 0;
                    add(f.x()[k] << 2 | s & 3, f.y()[k] << 2 | s >> 4, f.z()[k] << 2 | s >> 2 & 3, whole ? f.whole()[k] : f.parts()[k * FineBlocks.CUBES + s]);
                }
            }
        }
    }

    // ------------------------------------------------------------------ the same for everybody

    @ParameterizedTest
    @MethodSource("layers")
    void sameWhateverIsBuiltFirst(long seed, Layer layer) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        ProceduralGenerator other = new ProceduralGenerator(seed);
        Places again = AGAIN.computeIfAbsent(seed, Places::new);
        List<double[]> spots = again.spots(layer, other);
        // The other way round, and only every so many.
        int step = Math.max(1, spots.size() / 12);
        for (int k = spots.size() - 1; k >= 0; k -= step) {
            double[] s = spots.get(k);
            for (Place p : again.near(other, s[0], s[1], s[2], 12)) {
                same(Places.of(seed).near(generator, s[0], s[1], s[2], 12).stream().filter(q -> q.key == p.key).findFirst().orElseThrow(), p);
            }
        }
    }

    private static void same(Place a, Place b) {
        String at = at(a);
        assertEquals(at, at(b));
        assertArrayEquals(a.box, b.box, at);
        assertEquals(a.mouth, b.mouth, at);
        assertEquals(a.holders, b.holders, at);
        assertEquals(a.dead, b.dead, at);
        assertEquals(a.loose, b.loose, at);
        assertEquals(a.moving, b.moving, at);
        assertEquals(a.refuges, b.refuges, at);
        assertEquals(a.pieces.size(), b.pieces.size(), at);
        for (Piece p : a.pieces) {
            Piece q = b.pieces.stream().filter(o -> o.cx() == p.cx() && o.cy() == p.cy() && o.cz() == p.cz()).findFirst().orElseThrow();
            assertArrayEquals(p.keys(), q.keys(), at);
            assertArrayEquals(p.ids(), q.ids(), at);
            assertArrayEquals(p.cubes(), q.cubes(), at);
        }
        for (int k = 0; k < a.far.size(); k++) {
            Far p = a.far.get(k);
            Far q = b.far.get(k);
            assertArrayEquals(p.whole(), q.whole(), at);
            assertArrayEquals(p.parts(), q.parts(), at);
        }
    }

    // ------------------------------------------------------------------ all of it there

    /** Every chunk a place reaches into has its part of it: nothing is cut off at a chunk's edge, or by how far a chunk looks for places. */
    @ParameterizedTest
    @MethodSource("layers")
    void everyChunkHasItsPart(long seed, Layer layer) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        VoxelData data = new VoxelData();
        for (Place p : BuiltPlaces.some(seed, layer, generator, 12)) {
            // Those houses stand so close that one may stand in another's yard.
            if (p.name.equals(Kind.ABOUT.sort.label())) {
                continue;
            }
            for (Piece piece : p.pieces) {
                generator.generateInto(data, piece.cx(), piece.cy(), piece.cz());
                int from = 0;
                for (int k = 0; k < piece.keys().length; k++) {
                    int i = piece.keys()[k];
                    assertEquals(piece.ids()[k], data.getBlocks()[i], at(p));
                    if (piece.ids()[k] != VoxelType.FINE.id()) {
                        continue;
                    }
                    int slot = data.fine().find(i);
                    assertTrue(slot >= 0, at(p));
                    for (int s = 0; s < FineBlocks.CUBES; s++) {
                        assertEquals(piece.cubes()[from + s], (byte) data.fine().cube(slot, s), at(p));
                    }
                    from += FineBlocks.CUBES;
                }
            }
        }
    }

    /** A ruin isn't tight: none keeps air where there is standing water, nor in what was dug under it, or a drowned house would be somewhere to breathe. */
    @ParameterizedTest
    @ValueSource(longs = {42, 1749940626L, -1155869325L, 431529176L})
    void theSeaIsInWhatItDrowned(long seed) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        VoxelData ground = new VoxelData();
        int wet = 0;
        int drowned = 0;
        for (Place p : Places.of(seed).in(Layer.OCEANIA, generator, SOME)) {
            if (p.kept()) {
                continue;
            }
            int[] door = {(int) Math.floor(p.x), (int) Math.floor(p.y + 0.5), (int) Math.floor(p.z)};
            generator.generateInto(ground, door[0] >> 5, door[1] >> 5, door[2] >> 5);
            boolean under = standing(ground.getBlocks()[(door[1] & 31) << 10 | (door[2] & 31) << 5 | door[0] & 31]);
            drowned += under ? 1 : 0;
            int air = 0;
            for (Piece piece : p.pieces) {
                generator.ground(ground, piece.cx(), piece.cy(), piece.cz());
                int from = 0;
                for (int k = 0; k < piece.keys().length; k++) {
                    boolean water = under || standing(ground.getBlocks()[piece.keys()[k]]);
                    wet += water ? 1 : 0;
                    if (piece.ids()[k] != VoxelType.FINE.id()) {
                        assertFalse(water && piece.ids()[k] == VoxelType.AIR.id(), at(p));
                        continue;
                    }
                    for (int s = 0; s < FineBlocks.CUBES && water; s++) {
                        air += piece.cubes()[from + s] == VoxelType.AIR.id() ? 1 : 0;
                    }
                    from += FineBlocks.CUBES;
                }
            }
            // A few cubes may be shut in between stones: no room for a head.
            assertTrue(air < FineBlocks.CUBES, at(p) + " has " + air + " cubes of air under water");
        }
        assertTrue(drowned > 1 && wet > 500, "only " + wet + " blocks of them in the water, and " + drowned + " all under it");
    }

    private static boolean standing(byte id) {
        return id == VoxelType.WATER.id() || id == VoxelType.SEA.id() || id == VoxelType.BRINE.id();
    }

    // ------------------------------------------------------------------ on foot

    /** Nothing hangs in the air, somebody can walk into each and back out, and gets at what is in it, but for the odd box under what came down on it. */
    @ParameterizedTest
    @MethodSource("layers")
    void standsAndCanBeEntered(long seed, Layer layer) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        StringBuilder wrong = new StringBuilder();
        int things = 0;
        int shut = 0;
        for (Place p : BuiltPlaces.some(seed, layer, generator, SOME)) {
            Finished land = Finished.round(p, generator);
            int floating = land.floating(p);
            // In the Gardens what breaks off doesn't fall.
            if (floating > (layer == Layer.HANGING_GARDENS && !p.kept() ? ADRIFT : 0)) {
                wrong.append(at(p)).append(": ").append(floating).append(" cubes hang in the air\n");
            }
            // Got to on a rope or in the air: nobody walks off from there, but once they are in they get to all of it as well.
            boolean climbed = p.name.equals(Kind.HOLE.sort.label()) || p.name.equals(Kind.BASKET.sort.label());
            List<Place.Holder> boxes = new ArrayList<>(p.holders);
            List<Place.Dead> dead = new ArrayList<>(p.name.equals(Kind.GRAVES.sort.label()) ? List.of() : p.dead);
            List<Place.Refuge> rooms = new ArrayList<>(p.refuges);
            things += boxes.size() + dead.size();
            boolean[] away = {climbed};
            Ways ways = land.from(p);
            ways.walk((x, y, z) -> {
                double px = (x + 0.5) / 4;
                double py = y / 4.0;
                double pz = (z + 0.5) / 4;
                // Right out of the hollow it is in, not only about in there.
                away[0] |= Math.hypot(px - p.x, pz - p.z) > 6 && (p.mouth == null || p.mouth.outside(px, py, pz));
                rooms.removeIf(r -> r.holds(px, py, pz));
                boxes.removeIf(h -> land.gets(px, py, pz, h));
                dead.removeIf(d -> land.gets(px, py, pz, d));
                return !away[0] || !rooms.isEmpty() || !boxes.isEmpty() || !dead.isEmpty();
            });
            if (!away[0] || !rooms.isEmpty()) {
                wrong.append(at(p)).append(": ").append(away[0] ? "a room nobody gets into\n" : "nobody gets in there\n");
            }
            shut += boxes.size() + dead.size();
            if (p.kept() && !boxes.isEmpty()) {
                wrong.append(at(p)).append(": out of reach ").append(boxes).append('\n');
            }
        }
        System.out.printf(Locale.ROOT, "seed %d %s: %d boxes and bodies, %d out of reach%n", seed, layer, things, shut);
        assertTrue(wrong.isEmpty(), wrong.toString());
        assertTrue(shut <= 2 + 0.06 * things, shut + " of " + things + " boxes and bodies are out of reach");
    }

    // ------------------------------------------------------------------ out of sight

    /**
     * People lived where the rock covers them: in caves, in hollows cut into the walls and in holes in the ground. Nothing stands where all the shaft sees it.
     * What this measures is how many of the ways round a place and over it run on for 56 blocks; a hut on a ledge has 60 to 80 in a hundred. And from the
     * middle of the abyss, where whatever hunts there comes by, next to nothing of a place is in view, from well under it to well over it.
     */
    @ParameterizedTest
    @MethodSource("layers")
    void keepsOutOfSight(long seed, Layer layer) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        StringBuilder bare = new StringBuilder();
        double sum = 0;
        int many = 0;
        for (Place p : BuiltPlaces.some(seed, layer, generator, SOME)) {
            double open = Cover.open(p, generator, 8, 32);
            if (open > BARE) {
                bare.append(String.format(Locale.ROOT, "%s: %.0f %%%n", at(p), 100 * open));
            }
            if (!p.kept()) {
                sum += open;
                many++;
                int shown = Cover.shown(p, generator, LOOKS);
                if (shown > SHOWN) {
                    bare.append(String.format(Locale.ROOT, "%s: %d of %d blocks in view from the middle%n", at(p), shown, LOOKS));
                }
            }
        }
        System.out.printf(Locale.ROOT, "seed %d, %s: %.0f %% in the open, of %d%n", seed, layer.displayName(), 100 * sum / Math.max(1, many), many);
        assertTrue(bare.isEmpty(), bare.toString());
        assertTrue(sum <= COVERED * many, layer + ": " + sum / many);
    }

    // ------------------------------------------------------------------ how many

    @ParameterizedTest
    @ValueSource(longs = {42, 1749940626L, -1155869325L, 431529176L})
    void notRareAndNotEverywhere(long seed) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        for (Layer layer : Layer.values()) {
            List<double[]> spots = Places.of(seed).spots(layer, generator);
            if (!has(layer)) {
                assertTrue(spots.isEmpty(), layer.name());
                continue;
            }
            assertTrue(spots.size() >= (layer == Layer.THE_DRAIN || layer == Layer.THE_THROAT ? 1 : 3) && spots.size() <= 400, layer + ": " + spots.size());
        }
    }

    /** Nearly every world has all ten, each in its own layer, with what makes it what it is. */
    @ParameterizedTest
    @ValueSource(longs = {42, 1749940626L, -1155869325L, 431529176L})
    void theTenShelters(long seed) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        int many = 0;
        List<String> wrong = new ArrayList<>();
        for (Shelter shelter : Shelter.values()) {
            Place p = Places.of(seed).shelter(shelter.layer, generator);
            if (p == null) {
                System.out.println("seed " + seed + " has no " + shelter.sort.label());
                continue;
            }
            many++;
            assertEquals(shelter.sort.label(), p.name);
            assertTrue(p.kept() && p.y <= shelter.layer.getYStart() && p.y > shelter.layer.getYEnd(), at(p));
            assertFalse(p.lit.isEmpty(), at(p) + " has a lamp burning");
            assertFalse(p.holders.isEmpty(), at(p) + " has stores");
            assertTrue(p.dead.isEmpty(), at(p));
            assertTrue(p.refuges.stream().anyMatch(r -> r.good() == Place.Good.ROOF), at(p));
            lived(p, generator, wrong);
            List<Place.Works> moves = p.moving.stream().map(Place.Moving::what).toList();
            switch (shelter) {
                case WIND_DOOR -> assertTrue(moves.contains(Place.Works.WIND_DOOR), at(p));
                case TIDE_HOUSE -> assertTrue(moves.containsAll(List.of(Place.Works.TIDE_HAMMER, Place.Works.BELL)), at(p));
                case RAIN_HOUSE -> assertTrue(moves.containsAll(List.of(Place.Works.PULL, Place.Works.BELL)), at(p));
                case WAITING_BELL -> {
                    assertTrue(dry(p, generator), at(p) + " holds its air");
                    passes(p, generator);
                    assertEquals(0, bare(p, generator), at(p) + " has water that stands with a side open to the air");
                }
                case LAST_HOUSE -> assertTrue(p.refuges.stream().anyMatch(r -> r.good() == Place.Good.COOL), at(p));
                case LOW_LAMP -> assertTrue(moves.contains(Place.Works.MULE), at(p));
                default -> assertTrue(moves.isEmpty(), at(p));
            }
        }
        assertTrue(many >= Shelter.values().length - 1, "only " + many + " shelters");
        assertTrue(wrong.isEmpty(), () -> String.join("\n", wrong));
    }

    /** Whoever lives there gets on foot to every spot they have something to do at; into an upper bunk they climb from beside it. */
    private static void lived(Place p, ProceduralGenerator generator, List<String> wrong) {
        assertTrue(p.posts.stream().anyMatch(o -> o.who() == 0), at(p) + " has somewhere to be for whoever keeps it");
        Finished land = Finished.round(p, generator);
        List<Place.Post> left = new ArrayList<>(p.posts.stream().filter(o -> o.task() != Place.Task.RELIC).toList());
        land.from(p).walk((x, y, z) -> {
            left.removeIf(o -> Math.hypot((x + 0.5) / 4 - o.x(), (z + 0.5) / 4 - o.z()) < 1.3 && Math.abs(y / 4.0 - o.y()) < (o.task() == Place.Task.SLEEPS ? 2.2 : 1.3));
            return !left.isEmpty();
        });
        if (!left.isEmpty()) {
            wrong.add(at(p) + ": nobody gets from its door to where they " + left.stream().map(o -> o.who() + " " + o.task() + String.format(java.util.Locale.ROOT, " %.1f %.1f %.1f", o.x(), o.y(), o.z())).toList());
        }
    }

    /** The bell stands on the only way down there is: one gets past it on foot, up and down, and into it and out of it again from either side. */
    private static void passes(Place p, ProceduralGenerator generator) {
        Finished land = Finished.round(p, generator);
        Place.Refuge air = p.refuges.stream().filter(r -> r.good() == Place.Good.AIR).findFirst().orElseThrow();
        for (Ways ways : List.of(land.from(p), land.from(air.x(), air.y() - 1, air.z()))) {
            double[] far = {0, 0};
            boolean[] in = new boolean[1];
            ways.walk((x, y, z) -> {
                in[0] |= air.has((x + 0.5) / 4, y / 4.0 + 0.4, (z + 0.5) / 4);
                far[0] = Math.min(far[0], y / 4.0 - air.y());
                far[1] = Math.max(far[1], y / 4.0 - air.y());
                return true;
            });
            assertTrue(in[0] && far[0] < -6 && far[1] > 6, at(p) + ": into the bell " + in[0] + ", down " + far[0] + ", up " + far[1]);
        }
    }

    /** Nothing grows over a shelter: all that is built of it is known for a part of it, over the end of its layer too. */
    @ParameterizedTest
    @ValueSource(longs = {42, 1749940626L, -1155869325L, 431529176L})
    void whatIsKeptIsKeptToItsLastBlock(long seed) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        Places places = Places.of(seed);
        for (Shelter shelter : Shelter.values()) {
            Place p = places.shelter(shelter.layer, generator);
            for (Piece piece : p == null ? List.<Piece>of() : p.pieces) {
                for (int key : piece.keys()) {
                    int x = piece.cx() << 5 | key & 31;
                    int y = piece.cy() << 5 | key >> 10;
                    int z = piece.cz() << 5 | key >> 5 & 31;
                    assertTrue(places.keeps(x, y, z), at(p) + ": " + x + " " + y + " " + z);
                }
            }
        }
    }

    /** How often water borders on open air sideways where one of the two is its doing: there it should fall. */
    private static int bare(Place p, ProceduralGenerator generator) {
        VoxelData data = new VoxelData();
        int bare = 0;
        for (Piece piece : p.pieces) {
            generator.generateInto(data, piece.cx(), piece.cy(), piece.cz());
            byte[] blocks = data.getBlocks();
            for (int i : piece.keys()) {
                for (int side : new int[]{-1, 1, -VoxelData.SIZE, VoxelData.SIZE}) {
                    int k = i + side;
                    boolean here = k >> 10 == i >> 10 && k >= 0 && ((k & 31) == (i & 31) || k >> 5 == i >> 5);
                    bare += here && Math.min(blocks[i], blocks[k]) == Math.min(VoxelType.AIR.id(), VoxelType.WATER.id())
                            && Math.max(blocks[i], blocks[k]) == Math.max(VoxelType.AIR.id(), VoxelType.WATER.id()) ? 1 : 0;
                }
            }
        }
        return bare;
    }

    /** Whether there is air in the bell and water round it. */
    private static boolean dry(Place p, ProceduralGenerator generator) {
        Place.Refuge air = p.refuges.stream().filter(r -> r.good() == Place.Good.AIR).findFirst().orElse(null);
        assertNotNull(air, at(p));
        Finished land = Finished.round(p, generator);
        int in = 0;
        int wet = 0;
        for (int y = 1; y < 8; y++) {
            int cx = Canvas.cube(air.x());
            int cy = Canvas.cube(air.y()) + y;
            int cz = Canvas.cube(air.z());
            in += land.solid(cx, cy, cz) || land.wet(cx, cy, cz) ? 0 : 1;
        }
        // Under its rim there is water, all the way out.
        for (int k = 0; k < 16; k++) {
            double a = 2 * Math.PI * k / 16;
            double r = air.halfWidth() + 1.5;
            wet += land.wet(Canvas.cube(air.x() + r * Math.cos(a)), Canvas.cube(air.y()) - 3, Canvas.cube(air.z() + r * Math.sin(a))) ? 1 : 0;
        }
        return in == 7 && wet >= 10;
    }

    /** The town keeps its ground, and the way down stays open: nothing is built above the wall under the town, or where a lift comes down. */
    @ParameterizedTest
    @ValueSource(longs = {42, 431529176L})
    void nothingUnderTheTown(long seed) {
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        for (double[] s : Places.of(seed).spots(Layer.THE_EDGE, generator)) {
            assertTrue(s[1] < 0, Arrays.toString(s));
        }
    }
}
