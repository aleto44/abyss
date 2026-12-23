package com.example.abyss.item;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.stream.IntStream;

/**
 * Writes down the numbers the balance simulator works from ({@code docs/game/balance.md}), taken from the game's own code so the two
 * can't drift apart: {@code balance/game.json} is what {@link Numbers} and {@link Finds} say, {@code balance/measured.json} is what really
 * lies in the abyss, counted on several seeds. The first takes a moment, the second a few minutes, so it is only written when asked for.
 */
public final class BalanceData {

    private static final long[] SEEDS = {42, 1749940626, -1155869325};
    /** Cells looked at in each layer on each seed. */
    private static final int CELLS = 110;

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
        if (List.of(args).contains("measure")) {
            Files.writeString(dir.resolve("measured.json"), measured());
            System.out.println("Wrote " + dir.resolve("measured.json"));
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
            double[] s = Finds.shares((l.getYStart() + l.getYEnd()) / 2.0 / Layer.BOTTOM);
            layers.add("    {\"id\": \"%s\", \"name\": \"%s\", \"top\": %d, \"end\": %d, \"artifacts\": %s, \"small\": %s, \"shares\": [%s, %s, %s]}".formatted(
                    l.name(), l.displayName(), l.getYStart(), l.getYEnd(), num(Finds.artifacts(l)), num(Finds.small(l)), num(s[0]), num(s[1]), num(s[2])));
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
                    worth.add(Integer.toString(Numbers.worth(k)));
                    one = k;
                    break;
                }
            }
        }
        Item dear = new Item(one);
        double whole = Numbers.worth(one);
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
                  "soldOn": %s,
                  "firstCoins": %d,
                  "bag": %d
                }
                """.formatted(layers, kinds, worth, Numbers.worth(Kind.FIND), Kind.FIND.stack, num(Numbers.leaderPays(dear, true) / whole),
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
