package com.example.abyss.item;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Dice;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.gen.places.Places;
import com.example.abyss.world.gen.places.Trips;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * Writes down the numbers the balance simulator works from ({@code docs/game/balance.md}), taken from the game's own code so the two
 * can't drift apart: {@code balance/game.json} is what {@link Numbers} and {@link Finds} say, {@code balance/measured.json} is what really
 * lies in the abyss and {@code balance/ruins.json} what people left behind there, counted on several seeds. The first takes a moment, the others
 * some minutes, so they are only written when asked for.
 */
public final class BalanceData {

    private static final long[] SEEDS = {42, 1749940626, -1155869325};
    /** Cells looked at in each layer on each seed. */
    private static final int CELLS = 110;
    /** Seeds whose ruins are counted, the ones {@code docs/game/shelters.md} goes by: a narrow layer has only a handful of them in a world. */
    private static final long[] RUINED = {42, 7, 1749940626, -1155869325, 431529176, 1, 2, 3, 4, 5, 6, 8};
    /** How many ruins of each layer are looked into on each of them, from all over it, and how often what is in one is drawn anew: no lucky box weighs much then. */
    private static final int LOOKED = 10;
    private static final int DRAWS = 60;

    /** How far from the middle of the shaft to look, in blocks: about as far as somebody on the way down strays. */
    private static int out(Layer l) {
        return l == Layer.THE_THROAT || l == Layer.THE_DRAIN ? 300 : 1200;
    }

    private BalanceData() {
    }

    public static void main(String[] args) throws IOException {
        Path dir = Path.of(args[0]);
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("game.json"), game());
        System.out.println("Wrote " + dir.resolve("game.json"));
        String measure = args.length > 1 ? args[1] : "";
        if (!List.of("", "all", "floor", "ruins").contains(measure)) {
            throw new IllegalArgumentException("Nothing to measure called \"" + measure + "\": floor, ruins, or neither for both");
        }
        if (measure.equals("all") || measure.equals("floor")) {
            Files.writeString(dir.resolve("measured.json"), measured());
            System.out.println("Wrote " + dir.resolve("measured.json"));
        }
        if (measure.equals("all") || measure.equals("ruins")) {
            Files.writeString(dir.resolve("ruins.json"), ruins());
            System.out.println("Wrote " + dir.resolve("ruins.json"));
        }
    }

    private static List<Layer> layers() {
        List<Layer> out = new ArrayList<>(List.of(Layer.values()));
        out.remove(Layer.SURFACE);
        return out;
    }

    private static String num(double d) {
        String s = String.format(Locale.ROOT, "%.6f", d);
        return s.replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    /** What the game's code says now. */
    static String game() {
        StringJoiner layers = new StringJoiner(",\n");
        for (Layer l : layers()) {
            double middle = (l.getYStart() + l.getYEnd()) / 2.0 / Layer.BOTTOM;
            double[] s = Finds.shares(middle);
            layers.add("    {\"id\": \"%s\", \"name\": \"%s\", \"top\": %d, \"end\": %d, \"artifacts\": %s, \"small\": %s, \"shares\": [%s, %s, %s], \"ruinsBest\": %d}".formatted(
                    l.name(), l.displayName(), l.getYStart(), l.getYEnd(), num(Finds.artifacts(l)), num(Finds.small(l)), num(s[0]), num(s[1]), num(s[2]),
                    Leavings.best(middle).ordinal()));
        }
        StringJoiner kinds = new StringJoiner(",\n");
        for (Kind k : Kind.values()) {
            if (k.artifact()) {
                kinds.add("    {\"id\": \"%s\", \"name\": \"%s\", \"sort\": \"%s\", \"rarity\": \"%s\", \"slots\": %d}".formatted(
                        k.name(), k.label, k.sort, k.rarity, k.slots()));
            }
        }
        StringJoiner worth = new StringJoiner(", ");
        Kind one = null;
        for (Rarity r : Rarity.values()) {
            for (Kind k : Kind.values()) {
                if (k.artifact() && k.rarity == r) {
                    worth.add(Integer.toString(Numbers.leaderPays(new Item(k), false)));
                    one = k;
                    break;
                }
            }
        }
        Item dear = new Item(one);
        double whole = Numbers.leaderPays(dear, false);
        return """
                {
                  "layers": [
                %s
                  ],
                  "kinds": [
                %s
                  ],
                  "worth": [%s],
                  "small": {"worth": %d, "stack": %d},
                  "known": %s,
                  "newToHim": %s,
                  "soldOn": %s,
                  "firstCoins": %d,
                  "bag": %d
                }
                """.formatted(layers, kinds, worth, Numbers.worth(Kind.FIND), Kind.FIND.stack, num(Numbers.leaderPays(dear, true) / whole), num(Numbers.newToHim(dear) / whole),
                num(Numbers.leaderWants(dear) / whole), Numbers.FIRST_COINS, Numbers.BAG_WIDE * Numbers.BAG_HIGH);
    }

    /** One cell: how much of it is floor something could lie on, and whether {@link Finds} would find a place in it. */
    private record Cell(int floor, boolean place) {
    }

    /**
     * Counts, near the shaft, how much floor there is in each layer and in how many cells there is a place for a find. How likely such a cell is to
     * have one is a number of the game's, so it isn't counted: it can then be changed in the simulator without counting again.
     */
    private static String measured() {
        StringJoiner out = new StringJoiner(",\n");
        for (Layer l : layers()) {
            long floor = 0;
            int places = 0;
            for (long seed : SEEDS) {
                ThreadLocal<ProceduralGenerator> generators = ThreadLocal.withInitial(() -> new ProceduralGenerator(seed));
                List<Cell> each = IntStream.range(0, CELLS).parallel().mapToObj(i -> look(generators.get(), l, seed * 7919 + i)).toList();
                for (Cell c : each) {
                    floor += c.floor;
                    places += c.place ? 1 : 0;
                }
            }
            int cells = CELLS * SEEDS.length;
            double wide = Finds.WIDE * Finds.CHUNK;
            double all = Math.PI * out(l) * out(l) / (wide * wide) * (l.getYStart() - l.getYEnd()) / (Finds.TALL * Finds.CHUNK);
            out.add("  \"%s\": {\"out\": %d, \"cells\": %d, \"floor\": %d, \"places\": %d, \"floorNear\": %d, \"placesNear\": %d}".formatted(
                    l.name(), out(l), cells, floor, places, Math.round(all * floor / cells), Math.round(all * places / cells)));
            System.out.printf(Locale.ROOT, "%-20s %8d blocks of floor, a place in %3d of %d cells%n", l.displayName(), floor, places, cells);
        }
        return "{\n" + out + "\n}\n";
    }

    // ------------------------------------------------------------------ what people left behind

    /** The ruins of a layer, added up over the seeds. */
    private static final class Ruins {
        private int ways;
        private int met;
        private double all;
        private double near;
        private int looked;
        private double artifacts;
        private double finds;
        private double coins;
        private double gear;
        private double slots;

        /** Something in a box or a bag, or lying about: one of so many draws. */
        private void add(Item i) {
            Kind k = i.kind();
            if (k.artifact()) {
                artifacts += i.count();
            } else if (k.small()) {
                finds += i.count();
            } else if (k == Kind.COINS) {
                coins += i.count();
            } else {
                gear += Numbers.traderPays(new Item(k)) * i.count();
                slots += k.slots();
            }
        }

        private void add(Ruins o) {
            ways += o.ways;
            met += o.met;
            all += o.all;
            near += o.near;
            looked += o.looked;
            artifacts += o.artifacts;
            finds += o.finds;
            coins += o.coins;
            gear += o.gear;
            slots += o.slots;
        }
    }

    /**
     * Counts how many ruins there are in each layer, how many somebody passes on one way down through it, and what one of them holds. The shelters aren't
     * among them: what is on their shelves is somebody's. How rare the artifacts are isn't counted: that goes by the depth, as for all others, but for the
     * best there can be ({@link Leavings#best}).
     */
    private static String ruins() {
        Map<Layer, Ruins> all = new EnumMap<>(Layer.class);
        for (long seed : RUINED) {
            ThreadLocal<ProceduralGenerator> generators = ThreadLocal.withInitial(() -> new ProceduralGenerator(seed));
            for (Layer l : layers()) {
                all.computeIfAbsent(l, k -> new Ruins()).add(ruins(seed, l, generators::get));
            }
            System.out.println("Counted the ruins of seed " + seed);
        }
        StringJoiner out = new StringJoiner(",\n");
        all.forEach((l, r) -> {
            double drawn = Math.max(1, r.looked) * (double) DRAWS;
            double met = r.ways == 0 ? 0 : (double) r.met / r.ways;
            out.add("  \"%s\": {\"ruins\": %s, \"near\": %s, \"met\": %s, \"artifacts\": %s, \"finds\": %s, \"coins\": %s, \"gear\": %s, \"slots\": %s}".formatted(
                    l.name(), few(r.all / RUINED.length), few(r.near / RUINED.length), few(met),
                    few(r.artifacts / drawn), few(r.finds / drawn), few(r.coins / drawn), few(r.gear / drawn), few(r.slots / drawn)));
            System.out.printf(Locale.ROOT, "%-20s %5.1f ruins, %4.2f near a way; in one %.3f artifacts, %.1f small finds, %.1f coins, gear for %.1f in %.0f slots%n", l.displayName(),
                    r.all / RUINED.length, met, r.artifacts / drawn, r.finds / drawn, r.coins / drawn, r.gear / drawn, r.slots / drawn);
        });
        return "{\n" + out + "\n}\n";
    }

    private static String few(double d) {
        return num(Math.rint(d * 1000) / 1000);
    }

    private static Ruins ruins(long seed, Layer l, Supplier<ProceduralGenerator> generators) {
        Ruins r = new Ruins();
        Places places = Places.of(seed);
        List<double[]> spots = places.spots(l, generators.get());
        // A place takes a good while to build, so only those are built that somebody might pass, and some from all over. To go by the spots alone
        // would be quicker and wrong by half in some layers: where one gets in lies away from the spot, and not every spot comes to something.
        List<Trips.Trip> trips = Trips.of(seed, l, generators.get());
        List<Integer> passed = IntStream.range(0, spots.size()).filter(i -> trips.stream().anyMatch(t -> beside(t, spots.get(i)))).boxed().toList();
        List<Place> there = places.these(l, passed, generators);
        for (Trips.Trip t : trips) {
            r.ways++;
            r.met += (int) there.stream().filter(p -> p != null && !p.kept() && t.passes(p)).count();
        }
        int n = Math.min(LOOKED, spots.size());
        List<Place> some = places.these(l, IntStream.range(0, n).map(k -> (int) ((k + 0.5) * spots.size() / n)).boxed().toList(), generators);
        List<Place> left = some.stream().filter(p -> p != null && !p.kept()).toList();
        double share = n == 0 ? 0 : left.size() / (double) n; // the others came to nothing, or are somebody's
        r.all = spots.size() * share;
        r.near = spots.stream().filter(s -> Math.hypot(s[0], s[2]) < out(l)).count() * share;
        for (Place p : left) {
            r.looked++;
            Dice d = new Dice(p.key);
            for (int i = 0; i < DRAWS; i++) {
                for (Place.Holder h : p.holders) {
                    Leavings.in(p, new Place.Holder(h.what(), h.x(), h.y(), h.z(), h.halfWidth(), h.halfHeight(), h.halfDepth(), h.facing(), d.next(), h.worth())).items().forEach(r::add);
                }
                for (Place.Dead w : p.dead) {
                    Leavings.on(p, new Place.Dead(w.x(), w.y(), w.z(), w.facing(), w.pose(), d.next())).items().forEach(r::add);
                }
                for (Place.Loose o : p.loose) {
                    Kind k = Leavings.lies(p, new Place.Loose(o.role(), o.x(), o.y(), o.z(), o.yaw(), d.next()));
                    if (k != null) {
                        r.add(new Item(k));
                    }
                }
            }
        }
        return r;
    }

    /** Whether what stands at a spot could be near a way: where one gets in is some blocks from the spot. */
    private static boolean beside(Trips.Trip t, double[] spot) {
        return t.way().stream().anyMatch(at -> Math.hypot(at[0] - spot[0], at[2] - spot[2]) < Trips.NEAR + 32 && Math.abs(at[1] - spot[1]) < Trips.OVER + 24);
    }

    // ------------------------------------------------------------------ what lies there of itself

    private static Cell look(ProceduralGenerator generator, Layer l, long nr) {
        java.util.SplittableRandom dice = new java.util.SplittableRandom(nr * 31 + l.ordinal());
        double r = out(l) * Math.sqrt(dice.nextDouble());
        double a = 2 * Math.PI * dice.nextDouble();
        int tall = Finds.TALL * Finds.CHUNK;
        int cx = (int) Math.floor(Math.cos(a) * r / (Finds.WIDE * Finds.CHUNK));
        int cz = (int) Math.floor(Math.sin(a) * r / (Finds.WIDE * Finds.CHUNK));
        // A cell belongs to the layer its middle is in, as it does for Finds.
        int low = Math.ceilDiv(l.getYEnd() - tall / 2 + 1, tall);
        int high = Math.floorDiv(l.getYStart() - tall / 2, tall);
        int cy = dice.nextInt(low, high + 1);
        VoxelData data = new VoxelData();
        int floor = 0;
        for (int y = 0; y < Finds.TALL; y++) {
            for (int z = 0; z < Finds.WIDE; z++) {
                for (int x = 0; x < Finds.WIDE; x++) {
                    generator.generateInto(data, cx * Finds.WIDE + x, cy * Finds.TALL + y, cz * Finds.WIDE + z);
                    floor += floor(data.getBlocks());
                }
            }
        }
        return new Cell(floor, Finds.place(cx, cy, cz, dice.nextLong(), generator, data) != null);
    }

    /** Places in a chunk where something could lie, by the rule {@link Finds} goes by. */
    private static int floor(byte[] blocks) {
        int n = 0;
        for (int y = 1; y < Finds.CHUNK - 1; y++) {
            for (int i = 0; i < 1024; i++) {
                int over = blocks[y << 10 | i] & 0xFF;
                if (over != VoxelType.AIR.id() && !(VoxelType.isWater(over) && over != VoxelType.FALLING_WATER.id())) {
                    continue;
                }
                int at = blocks[y - 1 << 10 | i] & 0xFF;
                if (VoxelType.isSolid(at) && Finds.lies(at) && over == (blocks[y + 1 << 10 | i] & 0xFF)) {
                    n++;
                }
            }
        }
        return n;
    }
}
