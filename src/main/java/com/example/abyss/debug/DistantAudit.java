package com.example.abyss.debug;

import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.dome.Islands;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.ShaftLight;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.gen.island.Lift;
import com.example.abyss.world.gen.island.Town;
import com.example.abyss.world.gen.island.TownPlan;
import com.example.abyss.world.gen.places.Elsewhere;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.gen.places.Places;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.FineGrid;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import com.badlogic.gdx.utils.IntIntMap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.IntStream;

/**
 * Checks that whatever is built of blocks also shows in distant terrain, without being told what
 * there is: it looks at the same places twice, once at the blocks a player finds there and once
 * at the voxels drawn from afar, and compares what is seen.
 * <p>
 * Each {@link Spot} is a box of {@value #BOX}³ blocks. Through it go parallel rays from all six sides,
 * one per block, each stopping at the first surface it meets: they start at the box's side, or in its
 * middle where the side lies in rock, so caves that open nowhere in sight don't count. Three
 * things are compared, for every distant voxel size:
 * <ul>
 *   <li><b>Materials</b>: how much of what is seen from above, from below and from the sides is
 *       made of each. Vines that hang near but not far show up here, and so does a forest
 *       that is twice as thick from afar.</li>
 *   <li><b>Shapes</b>: patches of rays that hit something near by and go past it, or stop
 *       well short of it, in the distant voxels: something missing (or put up) in a material
 *       that is common all around, like a stone tower on rock.</li>
 *   <li><b>Thickness</b>: where a material covers little of a patch of the view (a net, a pole, a rail, a shelf seen
 *       from the side), how many times as much of it is covered from afar, and whether it is there at all.
 *       Blocks made of quarter cubes count for just what their cubes cover.</li>
 * </ul>
 * The spots are {@link #NAMED} ones, places picked by hash in every layer, and what
 * {@link #placed} adds; the check also fails if a material exists that none of them shows
 * ({@link #UNSEEN}), so new blocks have to come with a place to look at them.
 * <p>
 * Run by {@code DistantTerrainTest}; {@code ./gradlew distant} prints the whole table.
 */
public final class DistantAudit {

    /** Edge of the box looked at, in blocks. */
    public static final int BOX = 256;
    private static final int SIZE = VoxelData.SIZE;
    private static final int CHUNKS = BOX / SIZE;
    /** The voxel sizes compared. At 32 a box is only eight voxels across, too few to say anything. */
    static final int[] STRIDES = {2, 4, 8, 16};
    /** Spots picked by hash in each layer. */
    private static final int PER_LAYER = 3;

    /** A material covering less of a view than this isn't asked for, per voxel size: what is small is lost from afar near by, too. */
    private static final float[] SMALL = {0.02f, 0.02f, 0.035f, 0.06f};
    /** Least share of a material's near cover it must keep in distant voxels, per voxel size. */
    private static final float[] KEEP = {0.45f, 0.40f, 0.30f, 0.15f};
    /** Most it may grow to, and how much of a view on top of that. */
    private static final float GROW = 2.2f;
    private static final float[] GROW_SLACK = {0.10f, 0.15f, 0.18f, 0.25f};
    /**
     * How many times as much of a view a thin thing may cover from afar, per voxel size, looking only at
     * patches it fills less than a third of near by. A line one block wide drawn a voxel wide is 2, 4,
     * 8 or 16 times as thick: sizes that begin at about 320, 510, 1,020 and 2,050 blocks off, where it would be
     * some 4 pixels instead of 1 or 2.
     */
    static final float[] THICKER = {2.2f, 2.5f, 3.8f, 6.5f};
    /** The least it may cover, if it isn't just another material there but open; none from 8 on, where a block is about half a pixel. */
    private static final float[] THINNER = {0.35f, 0.3f, 0f, 0f};
    /** Thin things covering less of a view than these aren't measured, and aren't missed. */
    private static final float THIN_SEEN = 0.003f;
    private static final float THIN_MISSED = 0.005f;
    /** Largest share of patches that may show another shape. */
    private static final float[] PATCHES = {0.03f, 0.05f, 0.08f, 0.14f};

    /** A box to look at: the block in its middle. */
    public record Spot(String name, int x, int y, int z) {
    }

    /** Places with something in them that is easily missed. New landmarks and structures go in here. */
    static final List<Spot> NAMED = List.of(
            new Spot("town slope", 1150, 110, 200),
            new Spot("coast", 2900, 0, 300),
            new Spot("edge ledges", 0, -380, 820),
            new Spot("forest ledges", 0, -1080, 620),
            new Spot("under a forest ledge", 420, -1240, 300),
            new Spot("floating rocks over the funnel", 60, -1400, -60),
            new Spot("gardens dome", 380, -1600, 120),
            new Spot("gardens hall", 0, -1950, 0),
            new Spot("gardens wall", 520, -2000, 0),
            new Spot("gardens foot", 150, -2350, -150),
            new Spot("throat", 0, -3456, 0),
            new Spot("cloud deck", 300, -4350, 200),
            new Spot("spires", 1900, -6480, 480),
            new Spot("stump", -205, -6050, 400),
            new Spot("splinters", -120, -6950, 0),
            new Spot("forest ceiling", -600, -7280, 600),
            new Spot("forest canopy", 1400, -7780, -800),
            new Spot("oceania shore", 0, -9385, -5450),
            new Spot("oceania shelf", 0, -8900, -5250),
            new Spot("oceania brine", 1500, -9880, 900),
            new Spot("oceania bed", 1500, -10180, 900),
            new Spot("oceania bed by the shore", 2768, -9842, 4784),
            new Spot("drain", 0, -10800, 0),
            new Spot("boiler floor", 200, -12150, -300),
            new Spot("source", 0, -12600, -150));

    /**
     * Materials no spot needs to show, and why not. Everything else must turn up somewhere, or
     * nothing would notice it missing from distant terrain.
     */
    static final Map<VoxelType, String> UNSEEN = Map.ofEntries(
            Map.entry(VoxelType.AIR, "nothing to see"),
            Map.entry(VoxelType.SEA, "no faces: the sea is drawn as one plane"),
            Map.entry(VoxelType.WATERFALL, "no faces: falls are drawn whole at any distance (WaterfallRenderer)"),
            Map.entry(VoxelType.FINE, "stands for its cubes' materials"),
            Map.entry(VoxelType.CORAL, "only in models"),
            Map.entry(VoxelType.SHELL, "only in models, and indoors with FLESH"),
            Map.entry(VoxelType.LAMP, "a flame a quarter block wide"),
            Map.entry(VoxelType.FLESH, "only indoors, behind the curtain in the town hall"),
            Map.entry(VoxelType.BRUISE, "only indoors, behind the curtain in the town hall"),
            Map.entry(VoxelType.WICKER, "only in what players build, thinner than a block"),
            Map.entry(VoxelType.LASHING, "only in what players build, thinner than a block"));

    /** Something missing or wrong at a spot. */
    public record Finding(Spot spot, int stride, String what) {
        @Override
        public String toString() {
            return String.format(Locale.ROOT, "%-32s (%d, %d, %d) at %2d-block voxels: %s", spot.name, spot.x, spot.y, spot.z,
                    stride, what);
        }

        /** What is wrong, without how much. */
        String kind() {
            return stride + " " + what.replaceAll("[0-9.]+", "");
        }
    }

    /** What all the spots showed. */
    public record Report(List<Finding> findings, Set<VoxelType> seen, String table) {
    }

    /** What is allowed to be missing at a voxel size and up, where it covers no more of a view than {@code upTo}, and why. */
    private record Waiver(VoxelType type, int fromStride, float upTo, String why) {
    }

    private static final List<Waiver> WAIVERS = List.of(
            new Waiver(VoxelType.DIRT, 2, 0.04f, "soil shows a block high at steps in the ground"),
            new Waiver(VoxelType.DIRT, 4, 1f, "soil is three blocks deep under its grass, bared at steps and undersides: less than a voxel"),
            new Waiver(VoxelType.FALLING_WATER, 4, 1f, "rain is a block wide: from 500 blocks a hair, and a pole if drawn a voxel wide"),
            new Waiver(VoxelType.SAND, 4, 0.07f, "a strip of beach under a steep shore, whose slope is measured over a voxel"),
            new Waiver(VoxelType.SHALE, 16, 1f, "bands of a few blocks in the stone"),
            new Waiver(VoxelType.BRINE, 8, 1f, "under clear water, waving by less than a voxel"),
            new Waiver(VoxelType.SILK, 8, 1f, "a strand is half a block wide or less: well under a pixel from 700 blocks"));

    private final long seed;
    private ProceduralGenerator generator;
    private final VoxelData data = new VoxelData();
    private final byte[] near = new byte[BOX * BOX * BOX];
    private final byte[] far = new byte[BOX * BOX * BOX];
    private final byte[] grid = new byte[34 * 34 * 34];
    private final FineGrid cubes = new FineGrid();
    private final Cubes nearCubes = new Cubes();
    private final Cubes farCubes = new Cubes();

    private DistantAudit(long seed) {
        this.seed = seed;
        this.generator = new ProceduralGenerator(seed);
    }

    public static void main(String[] args) {
        long seed = args.length > 0 ? Long.parseLong(args[0]) : 42L;
        Report report = run(seed, args.length > 1 ? args[1] : "");
        System.out.println(report.table);
        System.out.println(report.findings.size() + " findings");
        report.findings.forEach(System.out::println);
        System.out.println("materials nowhere seen: " + unseen(report));
    }

    /** Materials no spot showed that aren't listed as {@link #UNSEEN}. */
    public static Set<VoxelType> unseen(Report report) {
        Set<VoxelType> missing = EnumSet.allOf(VoxelType.class);
        missing.removeAll(report.seen);
        missing.removeAll(UNSEEN.keySet());
        return missing;
    }

    /** Looks at every spot, a few at a time. */
    public static Report run(long seed) {
        return run(seed, "");
    }

    /** Looks only at the spots whose name contains {@code only}. */
    static Report run(long seed, String only) {
        List<Spot> spots = new ArrayList<>(NAMED);
        spots.addAll(placed(seed));
        spots.addAll(new DistantAudit(seed).picked());
        spots.removeIf(spot -> !spot.name.contains(only));
        Set<Spot> below = Set.copyOf(below(seed));
        ThreadLocal<DistantAudit> audits = ThreadLocal.withInitial(() -> new DistantAudit(seed));
        List<Report> each = IntStream.range(0, spots.size()).parallel()
                .mapToObj(i -> below.contains(spots.get(i)) ? audits.get().changed(spots.get(i)) : audits.get().look(spots.get(i))).toList();
        List<Finding> findings = new ArrayList<>();
        Set<VoxelType> seen = EnumSet.noneOf(VoxelType.class);
        StringBuilder table = new StringBuilder();
        for (Report r : each) {
            findings.addAll(r.findings);
            seen.addAll(r.seen);
            table.append(r.table);
        }
        return new Report(findings, seen, table.toString());
    }

    /**
     * Where the generators put things that stand in one place only: each structure adds a spot per
     * thing it builds here, so the audit looks right at it: of the town, the buildings that stand out and
     * enough of the rest to see everything it is built of.
     */
    static List<Spot> placed(long seed) {
        List<Spot> spots = new ArrayList<>();
        for (TownPlan.Kind kind : List.of(TownPlan.Kind.TOWN_HALL, TownPlan.Kind.YARD, TownPlan.Kind.FARM, TownPlan.Kind.FIELD,
                TownPlan.Kind.TENT, TownPlan.Kind.WAREHOUSE, TownPlan.Kind.LIGHTHOUSE, TownPlan.Kind.SAWMILL, TownPlan.Kind.MARKET, TownPlan.Kind.WELL,
                TownPlan.Kind.MILL, TownPlan.Kind.LODGE, TownPlan.Kind.BUILDING_SITE, TownPlan.Kind.QUARRY, TownPlan.Kind.HEADQUARTERS)) {
            Town.places(seed, kind).stream().limit(1).forEach(p ->
                    spots.add(new Spot(kind.name().toLowerCase(Locale.ROOT).replace('_', ' '), p[0], p[1], p[2])));
        }
        for (boolean stone : new boolean[]{false, true}) {
            Town.onLegs(seed, stone).stream().limit(1).forEach(p ->
                    spots.add(new Spot(stone ? "on arches" : "on posts", p[0], p[1], p[2])));
        }
        // A lake on the town slope, and the stream out of it.
        new IslandShape(seed).lakeBasins().stream().limit(1).forEach(p ->
                spots.add(new Spot("lake", (int) p[0], (int) new IslandShape(seed).height(p[0], p[1]), (int) p[1])));
        // The path between the town and the port: in the open, on a bridge, at a tunnel; and the ropeway over it.
        List<float[]> way = Town.way(seed);
        for (int kind = 0; kind < 3; kind++) {
            int k = kind;
            way.stream().skip(way.size() / 4).filter(p -> p[3] == k).findFirst().ifPresent(p -> spots.add(new Spot(
                    k == 0 ? "path" : k == 1 ? "path bridge" : "path tunnel", (int) p[0], (int) p[1], (int) p[2])));
        }
        // A lantern on its post, on the path to the port.
        Town.lanterns(seed).stream().skip(Town.lanterns(seed).size() / 2).limit(1).forEach(p -> spots.add(new Spot("street lamp", p[0], p[1], p[2])));
        List<int[]> towers = Town.towers(seed);
        if (!towers.isEmpty()) {
            int[] t = towers.get(towers.size() / 2);
            spots.add(new Spot("ropeway", t[0], t[1] + t[3] / 2, t[2]));
        }
        // The stations on the pit's lip, and the ones on the ledges under them.
        for (Lift l : Town.lifts(seed).stream().limit(1).toList()) {
            spots.add(new Spot("rim station", (int) l.topX, (int) l.topY, (int) l.topZ));
            spots.add(new Spot("ledge station", (int) l.footX, (int) l.footY, (int) l.footZ));
        }
        spots.addAll(below(seed));
        // What lies on Oceania's bed, and what stands up from it to the surface.
        DomeGenerator dome = new DomeGenerator(seed);
        float[] crown = dome.crownEnd();
        spots.add(new Spot("mother tree's crown", (int) (crown[0] + 230 * Math.cos(crown[3])), (int) crown[1], (int) (crown[2] + 230 * Math.sin(crown[3]))));
        float[] grove = dome.grove(0, -2500);
        spots.add(new Spot("drowned grove", (int) grove[0], (int) dome.bedAt(grove[0], grove[1], (float) Math.hypot(grove[0], grove[1])) + 80, (int) grove[1]));
        spots.add(new Spot("leaf mud", 1540, (int) dome.bedAt(1540, 1940, (float) Math.hypot(1540, 1940)) + 10, 1940));
        float[] timber = dome.timber();
        spots.add(new Spot("timber on the brine", (int) timber[0], (int) DomeGenerator.HALOCLINE, (int) timber[1]));
        Islands.of(DomeGenerator.raftSeed(seed)).stream().limit(1).forEach(i -> spots.add(new Spot("island", (int) i.x(), (int) i.top() - 20, (int) i.z())));
        float[] wood = dome.driftwood();
        spots.add(new Spot("driftwood", (int) wood[0], (int) wood[1], (int) wood[2]));
        return spots;
    }

    /**
     * The shelters below, and one of every kind of place left there that shows from afar. How much of each one does is counted one by one ({@code PlacesTest}),
     * for in a view so wide nobody would miss a hut. So here only what they change is asked about ({@link #changed}): they stand all over the lower layers,
     * and the ground there has spots of its own.
     */
    private static List<Spot> below(long seed) {
        List<Spot> spots = new ArrayList<>();
        for (Place p : Places.of(seed).some(new ProceduralGenerator(seed), 8)) {
            spots.add(new Spot(p.name.toLowerCase(Locale.ROOT), (int) p.x, (int) p.y, (int) p.z));
        }
        // The old hut under turf and under boards, and a deep puddle: what is inside them is nowhere that one sees from afar.
        ProceduralGenerator generator = new ProceduralGenerator(seed);
        for (Layer layer : List.of(Layer.FOREST_DEPTHS, Layer.THE_THROAT)) {
            Elsewhere.huts(seed, layer, generator).stream().limit(1).forEach(p -> spots.add(new Spot(p.name.toLowerCase(Locale.ROOT), (int) p.x, (int) p.y, (int) p.z)));
        }
        Elsewhere.puddles(seed, Layer.FOREST_DEPTHS, generator).forEach(p -> spots.add(new Spot(p.name.toLowerCase(Locale.ROOT), (int) p.x, (int) p.y, (int) p.z)));
        return spots;
    }

    /** The spots the pictures are taken at ({@code core/DistantCapture}): all but the second and third picked in a layer. */
    public static List<Spot> pictured(long seed) {
        List<Spot> spots = new ArrayList<>(NAMED);
        spots.addAll(placed(seed));
        spots.addAll(new DistantAudit(seed).picked().stream().filter(s -> s.name.endsWith(" 1")).toList());
        return spots;
    }

    /** Boxes in every layer with both ground and open space in them, picked by hash. */
    private List<Spot> picked() {
        List<Spot> out = new ArrayList<>();
        Set<List<Integer>> taken = new HashSet<>();
        for (Spot s : NAMED) {
            taken.add(List.of(low(s.x), low(s.y), low(s.z)));
        }
        for (Layer layer : Layer.values()) {
            java.util.Random random = new java.util.Random(seed * 31 + layer.ordinal());
            int found = 0;
            for (int attempt = 0; attempt < 400 && found < PER_LAYER; attempt++) {
                int y = layer.getYEnd() + 100 + random.nextInt(layer.getYStart() - layer.getYEnd() - 199);
                double reach = layer == Layer.SURFACE ? 3500 : ShaftLight.radius(y) + 60;
                double r = reach * Math.sqrt(random.nextDouble());
                double a = random.nextDouble() * 2 * Math.PI;
                Spot spot = new Spot(layer.name().toLowerCase(Locale.ROOT).replace('_', ' ') + " " + (found + 1),
                        (int) (r * Math.cos(a)), y, (int) (r * Math.sin(a)));
                int visible = generator.sampleCoarse(low(spot.x), low(spot.y), low(spot.z), BOX / 32, grid);
                float share = visible / (float) grid.length;
                boolean tall = layer.getYStart() - layer.getYEnd() > 3 * BOX;
                boolean inside = low(spot.y) > layer.getYEnd() && low(spot.y) + BOX <= layer.getYStart();
                if (share > 0.04f && share < 0.85f && (inside || !tall) && taken.add(List.of(low(spot.x), low(spot.y), low(spot.z)))) {
                    out.add(spot);
                    found++;
                }
            }
        }
        return out;
    }

    /**
     * The largest distant voxels anyone can see at a height: a layer that is closed in is never looked
     * at from further off than it is big, and larger voxels start further off (LodLayout).
     */
    private static int coarsest(Spot spot) {
        if (Math.hypot(spot.x, spot.z) < 260 && spot.y < -6200 && spot.y > -7300) {
            return 8; // inside the Hollow, a tube 1,300 blocks tall
        }
        return switch (Layer.forY(spot.y)) {
            case THE_THROAT, THE_DRAIN, THE_BOILER -> 8; // up to ~2,000 blocks
            case THE_SOURCE -> 4; // 600 across: up to ~1,000 blocks
            default -> 16;
        };
    }

    /** The box's lowest block, on the grid of the largest distant chunk that fits it. */
    private static int low(int middle) {
        return Math.round((middle - BOX / 2) / (float) BOX) * BOX;
    }

    /** A box of blocks and what its {@code FINE} ones are made of. */
    record Box(byte[] blocks, Cubes cubes) {
    }

    /** How many times as much of the view from above a thin material covers in one box as in another. */
    static double timesAsThick(Box near, Box far, VoxelType type) {
        short[][] starts = Seen.starts(near.blocks);
        Seen a = new Seen(near.blocks, near.cubes, near.blocks, starts);
        return new Seen(far.blocks, far.cubes, near.blocks, starts).thin(a, 0, type, 8).times();
    }

    private static boolean waived(VoxelType t, int stride, int view, float share) {
        boolean waived = t == VoxelType.DIRT && view == 2; // the edge of the soil under grass: at most a line from afar
        for (Waiver w : WAIVERS) {
            waived |= w.type == t && stride >= w.fromStride && share <= w.upTo;
        }
        return waived;
    }

    /** Strands of a net, at sizes no net is drawn in any more (see its waiver): where a net was near by there is nothing, which is as it should be. */
    private static boolean undrawn(byte type, int stride) {
        return VoxelType.byId(type) == VoxelType.SILK && waived(VoxelType.SILK, stride, 0, 1);
    }

    /** What there is to say about a spot that wouldn't be said of the bare ground there as well. That goes in the table only. */
    private Report changed(Spot spot) {
        Report built = look(spot);
        if (built.findings.isEmpty()) {
            return built;
        }
        ProceduralGenerator all = generator;
        generator = ProceduralGenerator.bare(seed);
        Set<String> ground = new HashSet<>();
        look(spot).findings.forEach(f -> ground.add(f.kind()));
        generator = all;
        StringBuilder table = new StringBuilder(built.table);
        built.findings.stream().filter(f -> ground.contains(f.kind())).forEach(f -> table.append("    the ground's own, without it as well: ").append(f).append('\n'));
        return new Report(built.findings.stream().filter(f -> !ground.contains(f.kind())).toList(), built.seen, table.toString());
    }

    private Report look(Spot spot) {
        int x0 = low(spot.x);
        int y0 = low(spot.y);
        int z0 = low(spot.z);
        fillNear(x0, y0, z0);
        short[][] starts = Seen.starts(near);
        Seen a = new Seen(near, nearCubes, near, starts);
        List<Finding> findings = new ArrayList<>();
        Set<VoxelType> seen = EnumSet.noneOf(VoxelType.class);
        for (VoxelType t : VoxelType.values()) {
            for (int view = 0; view < 3; view++) {
                if (a.share(view, t) > 0.0005f) {
                    seen.add(t);
                }
            }
        }
        Map<String, String> rows = new TreeMap<>();
        Map<String, String> thin = new TreeMap<>();
        StringBuilder patches = new StringBuilder();
        for (int s = 0; s < STRIDES.length; s++) {
            int stride = STRIDES[s];
            if (stride > coarsest(spot)) {
                break;
            }
            fillFar(x0, y0, z0, stride);
            Seen b = new Seen(far, farCubes, near, starts);
            for (int view = 0; view < 3; view++) {
                for (VoxelType t : VoxelType.values()) {
                    float n = a.share(view, t);
                    float d = b.share(view, t);
                    boolean waived = waived(t, stride, view, n);
                    if (n < SMALL[0] && d < SMALL[0] + GROW_SLACK[0]) {
                        continue;
                    }
                    rows.merge(VIEWS[view] + " " + t, String.format(Locale.ROOT, " %5.1f%%", 100 * d), String::concat);
                    if (!waived && n >= SMALL[s] && d < KEEP[s] * n) {
                        findings.add(new Finding(spot, stride, String.format(Locale.ROOT, "%s covers %.1f%% of the view %s near by, %.1f%% from afar",
                                t, 100 * n, VIEWS[view], 100 * d)));
                    } else if (d > GROW * n + GROW_SLACK[s]) {
                        findings.add(new Finding(spot, stride, String.format(Locale.ROOT, "%s covers %.1f%% of the view %s from afar, only %.1f%% near by",
                                t, 100 * d, VIEWS[view], 100 * n)));
                    }
                }
            }
            for (int view = 0; view < 3; view++) {
                for (VoxelType t : VoxelType.values()) {
                    Thin c = b.thin(a, view, t, 2 * stride + 4);
                    boolean waived = waived(t, stride, view, a.share(view, t));
                    if (c.near >= THIN_SEEN) {
                        thin.merge(VIEWS[view] + " " + t, String.format(Locale.ROOT, " %5.2fx", c.times()), String::concat);
                    }
                    if (c.near >= THIN_SEEN && c.times() > THICKER[s]) {
                        findings.add(new Finding(spot, stride, String.format(Locale.ROOT, "%s looks %.1f times as thick %s from afar, where it is thin",
                                t, c.times(), VIEWS[view])));
                    } else if (!waived && c.near >= THIN_MISSED && c.times() < THINNER[s] && c.gone > 0.5f) {
                        findings.add(new Finding(spot, stride, String.format(Locale.ROOT, "%.0f%% of the thin %s seen %s is gone from afar",
                                100 * c.gone, t, VIEWS[view])));
                    }
                }
            }
            String[] worst = new String[1];
            float off = a.patchesUnlike(b, stride, worst, x0, y0, z0);
            patches.append(String.format(Locale.ROOT, " %5.1f%%", 100 * off));
            if (off > PATCHES[s]) {
                findings.add(new Finding(spot, stride, String.format(Locale.ROOT, "%.1f%% of patches show another shape, such as %s", 100 * off, worst[0])));
            }
        }
        StringBuilder table = new StringBuilder(String.format(Locale.ROOT, "%n%s (%d, %d, %d)%n    %-28s   near |     2      4      8     16%n",
                spot.name, spot.x, spot.y, spot.z, ""));
        rows.forEach((key, cells) -> {
            int view = Arrays.asList(VIEWS).indexOf(key.substring(0, key.lastIndexOf(' ')));
            VoxelType t = VoxelType.valueOf(key.substring(key.lastIndexOf(' ') + 1));
            table.append(String.format(Locale.ROOT, "    %-28s %5.1f%% |%s%n", key, 100 * a.share(view, t), cells));
        });
        thin.forEach((key, cells) -> table.append(String.format(Locale.ROOT, "    %-28s  thin  |%s%n", key, cells)));
        table.append(String.format(Locale.ROOT, "    %-28s        |%s%n", "patches of another shape", patches));
        return new Report(findings, seen, table.toString());
    }

    // ------------------------------------------------------------------ the two boxes

    private static int at(int x, int y, int z) {
        return (y * BOX + z) * BOX + x;
    }

    /** The quarter cubes of a box's {@code FINE} voxels. */
    static final class Cubes {
        private final IntIntMap slots = new IntIntMap();
        private byte[] cubes = new byte[1024 * FineBlocks.CUBES];
        private int stride;

        void clear(int stride) {
            slots.clear(4096);
            this.stride = stride;
        }

        /** Room for the cubes of the voxel whose lowest block is (x, y, z) in the box: where its first goes. */
        int add(int x, int y, int z) {
            int slot = slots.size;
            slots.put(at(x, y, z), slot);
            if ((slot + 1) * FineBlocks.CUBES > cubes.length) {
                cubes = Arrays.copyOf(cubes, cubes.length * 2);
            }
            return slot * FineBlocks.CUBES;
        }

        void set(int i, VoxelType type) {
            cubes[i] = type.id();
        }

        /** Where the cubes of the voxel round the quarter block (x, y, z) start, or -1 if it has none; counted in quarter blocks from the box's corner. */
        int voxel(int x, int y, int z) {
            int size = 4 * stride;
            int slot = slots.get(at(x / size * stride, y / size * stride, z / size * stride), -1);
            return slot < 0 ? -1 : slot * FineBlocks.CUBES;
        }

        /** What fills the quarter block (x, y, z) of a {@link #voxel}. */
        byte get(int voxel, int x, int y, int z) {
            int size = 4 * stride;
            return voxel < 0 ? VoxelType.AIR.id() : cubes[voxel + FineBlocks.sub(x % size / stride, y % size / stride, z % size / stride)];
        }
    }

    private void fillNear(int x0, int y0, int z0) {
        nearCubes.clear(1);
        for (int cy = 0; cy < CHUNKS; cy++) {
            for (int cz = 0; cz < CHUNKS; cz++) {
                for (int cx = 0; cx < CHUNKS; cx++) {
                    generator.generateInto(data, x0 / SIZE + cx, y0 / SIZE + cy, z0 / SIZE + cz);
                    byte[] blocks = data.getBlocks();
                    FineBlocks fine = data.fine().finish(blocks);
                    for (int i = 0; i < fine.count(); i++) {
                        int key = fine.key(i);
                        int to = nearCubes.add(cx * SIZE + (key & 31), cy * SIZE + (key >> 10), cz * SIZE + (key >> 5 & 31));
                        for (int sub = 0; sub < FineBlocks.CUBES; sub++) {
                            nearCubes.cubes[to + sub] = (byte) fine.cube(i, sub);
                        }
                    }
                    for (int y = 0; y < SIZE; y++) {
                        for (int z = 0; z < SIZE; z++) {
                            System.arraycopy(blocks, (y << 10) | (z << 5), near,
                                    at(cx * SIZE, cy * SIZE + y, cz * SIZE + z), SIZE);
                        }
                    }
                }
            }
        }
    }

    /** The same box out of distant voxels, each filling the blocks it stands for. */
    private void fillFar(int x0, int y0, int z0, int stride) {
        farCubes.clear(stride);
        int size = SIZE * stride;
        int step = Math.min(size, BOX);
        for (int by = 0; by < BOX; by += step) {
            for (int bz = 0; bz < BOX; bz += step) {
                for (int bx = 0; bx < BOX; bx += step) {
                    int cx = Math.floorDiv(x0 + bx, size) * size;
                    int cy = Math.floorDiv(y0 + by, size) * size;
                    int cz = Math.floorDiv(z0 + bz, size) * size;
                    generator.sampleCoarse(cx, cy, cz, stride, grid, cubes);
                    for (int slot = 0; slot < cubes.count(); slot++) {
                        int key = cubes.key(slot);
                        int x = cx - x0 + (key & 31) * stride;
                        int y = cy - y0 + (key >> 10) * stride;
                        int z = cz - z0 + (key >> 5 & 31) * stride;
                        if ((x | y | z) < 0 || x >= BOX || y >= BOX || z >= BOX) {
                            continue;
                        }
                        int to = farCubes.add(x, y, z);
                        for (int sub = 0; sub < FineBlocks.CUBES; sub++) {
                            farCubes.cubes[to + sub] = (byte) cubes.cube(slot, sub);
                        }
                    }
                    for (int y = 0; y < step; y++) {
                        int c = (y0 + by + y - cy) / stride + 1;
                        for (int z = 0; z < step; z++) {
                            int row = (c * 34 + (z0 + bz + z - cz) / stride + 1) * 34 + 1;
                            int to = at(bx, by + y, bz + z);
                            for (int x = 0; x < step; x++) {
                                far[to + x] = grid[row + (x0 + bx + x - cx) / stride];
                            }
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ looking

    private static final String[] VIEWS = {"from above", "from below", "from the side"};
    /** Per direction: which view it counts for. */
    private static final int[] VIEW_OF = {0, 1, 2, 2, 2, 2};
    private static final short NOTHING = -1;
    private static final byte FINE = VoxelType.FINE.id();
    /** Edge of the patches of a view that thickness is measured in, in blocks. */
    private static final int PATCH = 32;
    private static final int PER_VIEW = BOX / PATCH;

    /** What a material covers of a view near by and from afar where it is thin, and the share of its rays that go on past it from afar. */
    private record Thin(float near, float far, float gone) {
        float times() {
            return far / near;
        }
    }

    /** What the rays through a box hit. */
    private static final class Seen {
        /** Per direction and ray: the material hit and how deep in. */
        final byte[][] material = new byte[6][BOX * BOX];
        final short[][] depth = new short[6][BOX * BOX];
        /** Sixteenths of rays, as each ray is a bundle of 4 × 4 through the quarter cubes. */
        final int[][] hits = new int[3][256];
        final int[] all = new int[3];
        /** The same per direction, patch of {@value #PATCH}² rays and material. */
        final int[][][] patches = new int[6][PER_VIEW * PER_VIEW][256];

        /**
         * @param box   the blocks to look at
         * @param cubes what its {@code FINE} ones are made of
         * @param near  the near blocks: the rays start from the same places whichever box is looked at
         * @param from  how deep in each ray starts, from {@link #starts} of the near blocks
         */
        Seen(byte[] box, Cubes cubes, byte[] near, short[][] from) {
            for (int dir = 0; dir < 6; dir++) {
                Arrays.fill(depth[dir], NOTHING);
                byte[] inside = new byte[BOX * BOX];
                for (int ray = 0; ray < BOX * BOX; ray++) {
                    if (from[dir][ray] != NOTHING) {
                        inside[ray] = near[first(dir, ray) + from[dir][ray] * STEP[dir]];
                    }
                }
                // Along x a ray's blocks lie next to each other in memory. Along y and z those of all rays at one depth do.
                if (STEP[dir] == 1 || STEP[dir] == -1) {
                    for (int ray = 0; ray < BOX * BOX; ray++) {
                        int open = from[dir][ray] == NOTHING ? 0 : 0xFFFF;
                        int i = first(dir, ray) + from[dir][ray] * STEP[dir];
                        for (int d = from[dir][ray]; d < BOX && open != 0; d++, i += STEP[dir]) {
                            if (VoxelType.isVisible(box[i]) && box[i] != inside[ray]) {
                                open = pass(box, cubes, dir, ray, d, i, open);
                            }
                        }
                    }
                    continue;
                }
                char[] open = new char[BOX * BOX];
                int left = 0;
                for (int ray = 0; ray < BOX * BOX; ray++) {
                    if (from[dir][ray] != NOTHING) {
                        open[ray] = 0xFFFF;
                        left++;
                    }
                }
                for (int d = 0; d < BOX && left > 0; d++) {
                    for (int v = 0; v < BOX; v++) {
                        int row = v * BOX;
                        int i = first(dir, row) + d * STEP[dir];
                        for (int u = 0; u < BOX; u++) {
                            byte id = box[i + u];
                            int ray = row + u;
                            if (!VoxelType.isVisible(id) || open[ray] == 0 || from[dir][ray] > d || id == inside[ray]) {
                                continue;
                            }
                            open[ray] = (char) pass(box, cubes, dir, ray, d, i + u, open[ray]);
                            left -= open[ray] == 0 ? 1 : 0;
                        }
                    }
                }
            }
        }

        /** From one block of a ray to the next, per direction. */
        private static final int[] STEP = {-BOX * BOX, BOX * BOX, 1, -1, BOX, -BOX};

        /** The block a ray meets first. */
        private static int first(int dir, int ray) {
            int u = ray % BOX;
            int v = ray / BOX;
            return switch (dir) {
                case 0 -> at(u, BOX - 1, v);
                case 1 -> at(u, 0, v);
                case 2 -> at(0, v, u);
                case 3 -> at(BOX - 1, v, u);
                case 4 -> at(u, v, 0);
                default -> at(u, v, BOX - 1);
            };
        }

        /** How deep in each ray starts, per direction: at the box's side, in its middle, or {@link #NOTHING} for nowhere. */
        static short[][] starts(byte[] near) {
            short[][] from = new short[6][BOX * BOX];
            for (int dir = 0; dir < 6; dir++) {
                for (int ray = 0; ray < BOX * BOX; ray++) {
                    int i = first(dir, ray);
                    from[dir][ray] = open(near, i, dir) ? 0 : open(near, i + BOX / 2 * STEP[dir], dir) ? BOX / 2 : NOTHING;
                }
            }
            return from;
        }

        /** Whether a ray can start at block i: in the open, with open space round it, not in a crack in the rock. */
        private static boolean open(byte[] near, int i, int dir) {
            if (solid(near[i])) {
                return false;
            }
            int du = dir == 2 || dir == 3 ? BOX : 1;
            int dv = dir < 2 ? BOX : BOX * BOX;
            int u = i / du % BOX;
            int v = i / dv % BOX;
            int seen = 0;
            int clear = 0;
            for (int b = Math.max(0, v - 10); b <= Math.min(BOX - 1, v + 10); b += 4) {
                for (int a = Math.max(0, u - 10); a <= Math.min(BOX - 1, u + 10); a += 4) {
                    seen++;
                    clear += solid(near[i + (a - u) * du + (b - v) * dv]) ? 0 : 1;
                }
            }
            return clear * 4 >= seen * 3;
        }

        /** Anything a ray doesn't start in; water it does, and looks out from it. */
        private static boolean solid(byte id) {
            return VoxelType.isVisible(id) && id != VoxelType.WATER.id() && id != VoxelType.BRINE.id();
        }

        /** Takes a ray through a block with something in it: which of its sixteenths, of those in {@code open}, go on past that. */
        private int pass(byte[] box, Cubes cubes, int dir, int ray, int d, int i, int open) {
            if (box[i] != FINE) {
                meet(dir, ray, d, box[i], Integer.bitCount(open));
                return 0;
            }
            int x = 4 * (i % BOX);
            int z = 4 * (i / BOX % BOX);
            int y = 4 * (i / BOX / BOX);
            int voxel = cubes.voxel(x, y, z);
            for (int bit = 0; bit < 16; bit++) {
                for (int k = 0; k < 4 && (open >> bit & 1) != 0; k++) {
                    int deep = STEP[dir] > 0 ? k : 3 - k;
                    int u = bit & 3;
                    int v = bit >> 2;
                    byte cube = switch (dir) {
                        case 0, 1 -> cubes.get(voxel, x + u, y + deep, z + v);
                        case 2, 3 -> cubes.get(voxel, x + deep, y + v, z + u);
                        default -> cubes.get(voxel, x + u, y + v, z + deep);
                    };
                    if (VoxelType.isVisible(cube)) {
                        open &= ~(1 << bit);
                        meet(dir, ray, d, cube, 1);
                    }
                }
            }
            return open;
        }

        /** Counts sixteenths of a ray that meet a material at a depth; the ray's own is the first it meets. */
        private void meet(int dir, int ray, int d, byte id, int sixteenths) {
            if (depth[dir][ray] == NOTHING) {
                depth[dir][ray] = (short) d;
                material[dir][ray] = id;
            }
            int view = VIEW_OF[dir];
            hits[view][id & 0xFF] += sixteenths;
            all[view] += sixteenths;
            patches[dir][ray / BOX / PATCH * PER_VIEW + ray % BOX / PATCH][id & 0xFF] += sixteenths;
        }

        /**
         * How thick a material looks here where it is thin in {@code real}: over the patches it covers less than
         * a third of there. {@code tolerance} is how much deeper a ray may go and still count as meeting the same thing.
         */
        Thin thin(Seen real, int view, VoxelType type, int tolerance) {
            long there = 0;
            long here = 0;
            int rays = 0;
            int gone = 0;
            byte id = type.id();
            for (int dir = 0; dir < 6; dir++) {
                for (int p = 0; p < PER_VIEW * PER_VIEW && VIEW_OF[dir] == view; p++) {
                    int n = real.patches[dir][p][type.ordinal()];
                    if (n == 0 || n >= 16 * PATCH * PATCH / 3) {
                        continue;
                    }
                    there += n;
                    here += patches[dir][p][type.ordinal()];
                    int from = p / PER_VIEW * PATCH * BOX + p % PER_VIEW * PATCH;
                    for (int k = 0; k < PATCH * PATCH; k++) {
                        int ray = from + k / PATCH * BOX + k % PATCH;
                        if (real.material[dir][ray] == id && real.depth[dir][ray] != NOTHING) {
                            rays++;
                            gone += depth[dir][ray] == NOTHING || depth[dir][ray] > real.depth[dir][ray] + tolerance ? 1 : 0;
                        }
                    }
                }
            }
            float all = (view == 2 ? 4f : 1f) * 16 * BOX * BOX;
            return new Thin(there / all, here / all, gone / (float) Math.max(1, rays));
        }

        /** How much of what is seen in a view (0 from above, 1 from below, 2 from the side) is made of a material. */
        float share(int view, VoxelType type) {
            // Of the rays that meet a surface at all, but at least of a tenth of the view: a few stray blocks aren't all of it.
            int whole = Math.max(all[view], 16 * (view == 2 ? 4 : 1) * BOX * BOX / 10);
            return hits[view][type.ordinal()] / (float) whole;
        }

        /** The share of patches of rays that mostly hit something here and nothing like it, near enough, in {@code other}. */
        float patchesUnlike(Seen other, int stride, String[] worst, int x0, int y0, int z0) {
            int size = Math.max(16, 2 * stride);
            int near = 2 * stride + 4;
            int patches = 0;
            int off = 0;
            int most = 0;
            for (int dir = 0; dir < 6; dir++) {
                for (int pv = 0; pv < BOX; pv += size) {
                    for (int pu = 0; pu < BOX; pu += size) {
                        int hit = 0;
                        int same = 0;
                        int ray = -1;
                        for (int v = pv; v < pv + size; v++) {
                            for (int u = pu; u < pu + size; u++) {
                                int d = depth[dir][v * BOX + u];
                                if (d == NOTHING || undrawn(material[dir][v * BOX + u], stride)) {
                                    continue;
                                }
                                hit++;
                                boolean like = false;
                                for (int k = 0; k < 9 && !like; k++) {
                                    int ou = Math.clamp(u + (k % 3 - 1) * stride, 0, BOX - 1);
                                    int ov = Math.clamp(v + (k / 3 - 1) * stride, 0, BOX - 1);
                                    int od = other.depth[dir][ov * BOX + ou];
                                    like = od != NOTHING && Math.abs(od - d) <= near;
                                }
                                if (like) {
                                    same++;
                                } else {
                                    ray = v * BOX + u;
                                }
                            }
                        }
                        if (hit < size * size / 2) {
                            continue;
                        }
                        patches++;
                        if (same < 0.4f * hit) {
                            off++;
                            if (hit - same > most) {
                                most = hit - same;
                                worst[0] = where(dir, ray, x0, y0, z0);
                            }
                        }
                    }
                }
            }
            return patches < 40 ? 0f : off / (float) patches;
        }

        private String where(int dir, int ray, int x0, int y0, int z0) {
            int u = ray % BOX;
            int v = ray / BOX;
            int d = depth[dir][ray];
            int back = BOX - 1 - d;
            int[] p = switch (dir) {
                case 0 -> new int[]{u, back, v};
                case 1 -> new int[]{u, d, v};
                case 2 -> new int[]{d, v, u};
                case 3 -> new int[]{back, v, u};
                case 4 -> new int[]{u, v, d};
                default -> new int[]{u, v, back};
            };
            return VoxelType.byId(material[dir][ray]) + " at (" + (x0 + p[0]) + ", " + (y0 + p[1]) + ", " + (z0 + p[2]) + ")";
        }
    }
}
