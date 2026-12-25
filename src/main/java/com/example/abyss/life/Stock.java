package com.example.abyss.life;

import com.example.abyss.life.Look.Held;
import com.example.abyss.model.FineModel;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.example.abyss.world.voxel.VoxelType.*;

/**
 * Things of one kind that lie together somewhere: it grows when somebody puts one down there and shrinks when somebody takes one.
 * Who does so is found out once everybody's day is known ({@link #settle}): whoever picks up or puts down that thing next to it.
 * All of them repeat within the hour, so how much lies there is a pure function of the time like everything that moves.
 */
final class Stock extends Mover {

    /** Blocks from it within which a hand is at it. */
    private static final double NEAR = 1.9;
    /** Cubes that one takes up: along, up, across. */
    private static final Map<Held, int[]> SIZES = Map.ofEntries(Map.entry(Held.CRATE, new int[]{3, 3, 3}), Map.entry(Held.SACK, new int[]{4, 2, 3}), Map.entry(Held.FLOUR, new int[]{4, 2, 3}),
            Map.entry(Held.BOARDS, new int[]{7, 1, 3}), Map.entry(Held.LOG, new int[]{6, 2, 2}), Map.entry(Held.STONE, new int[]{3, 2, 2}), Map.entry(Held.SHEAF, new int[]{3, 4, 3}),
            Map.entry(Held.CATCH, new int[]{4, 2, 3}), Map.entry(Held.MEAT, new int[]{4, 2, 3}), Map.entry(Held.BASKET, new int[]{4, 2, 3}), Map.entry(Held.CASE, new int[]{4, 3, 3}),
            Map.entry(Held.KEG, new int[]{3, 3, 3}), Map.entry(Held.GAME, new int[]{4, 1, 2}), Map.entry(Held.HIDE, new int[]{5, 1, 3}), Map.entry(Held.LOAF, new int[]{4, 1, 3}),
            Map.entry(Held.TRAY, new int[]{3, 2, 2}), Map.entry(Held.CLOTH, new int[]{4, 1, 1}), Map.entry(Held.BARS, new int[]{6, 1, 1}), Map.entry(Held.COIL, new int[]{3, 1, 3}));

    private record Way(Held what, int across, int deep, int many) {
    }

    private static final Map<Way, FineModel> MODELS = new ConcurrentHashMap<>();

    final Held what;
    final double x;
    final double y;
    final double z;
    private final double yaw;
    private final int across;
    private final int deep;
    /** As many as there is room for. */
    final int most;
    /** What somebody has in their hands who has just been given one. */
    private final Held as;
    /** How many times somebody can have some of one before it is used up. */
    private final int parts;
    /** There are always this many: for what has more of it in the back. */
    private final int least;
    private double[] when = {};
    /** How many parts there are from each of those times on, by everybody's day. */
    private int[] left = {1};
    /** How many there really are since somebody upset it, or -1 while it is as it should be. */
    int live = -1;
    private int brought;
    private int taken;
    /** What it looks like with so many in it. */
    private FineModel shown;
    private int shows;

    /**
     * @param x      the middle of where they lie, y the floor
     * @param yaw    which way their longer side lies
     * @param across how many lie side by side along that, {@code deep} how many rows, before there is a next layer
     */
    Stock(Held what, double x, double y, double z, double yaw, int across, int deep, int most) {
        this(what, what, 1, x, y, z, yaw, across, deep, most, 0);
    }

    /** One that is given away in small: whoever goes off with an {@code as} has a part of one. */
    Stock(Held what, Held as, int parts, double x, double y, double z, double yaw, int across, int deep, int most, int least) {
        super(model(new Way(what, across, deep, most)), across * step(what, 0) / 2f, 0, deep * step(what, 2) / 2f);
        this.what = what;
        this.as = as;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.across = across;
        this.deep = deep;
        this.most = most;
        this.parts = parts;
        this.least = least;
        left[0] = most / 2 * parts;
    }

    private static int step(Held what, int axis) {
        int n = SIZES.get(what)[axis];
        return n + (axis != 1 && n > 2 && what != Held.BOARDS && what != Held.SHEAF && (axis != 2 || what != Held.SACK && what != Held.FLOUR) ? 1 : 0);
    }

    /** Somebody's hands change what they hold, some seconds into the hour. */
    record Hand(double time, double x, double y, double z, Held from, Held to) {
    }

    /** How many parts more or fewer there are after somebody's hands did something: 0 if it was nothing here. */
    int change(Hand h) {
        if (Math.hypot(h.x - x, h.z - z) > NEAR || Math.abs(h.y - y) > 1.6) {
            return 0;
        }
        return h.from == what ? h.to == what ? 0 : parts : h.to == what ? -parts : h.to == as ? -1 : 0;
    }

    /** Works out how much lies there all through the hour, from all that is picked up and put down anywhere. */
    void settle(List<Hand> hands) {
        List<double[]> all = new ArrayList<>();
        for (Hand h : hands) {
            int change = change(h);
            if (change != 0) {
                brought += change > 0 ? 1 : 0;
                taken += change < 0 ? 1 : 0;
                all.add(new double[]{h.time, change});
            }
        }
        all.sort((a, b) -> Double.compare(a[0], b[0]));
        when = new double[all.size()];
        left = new int[all.size() + 1];
        // Round until it comes out where it began: more than there is room for goes on somewhere else, and there is always one more in the back.
        int n = most * parts / 2;
        for (int round = 0; round < 3; round++) {
            left[0] = n;
            for (int i = 0; i < when.length; i++) {
                when[i] = all.get(i)[0];
                n = Math.clamp(n + (int) all.get(i)[1], least * parts, most * parts);
                left[i + 1] = n;
            }
        }
    }

    /** How often in the hour somebody puts one there. */
    int brought() {
        return brought;
    }

    /** How often somebody takes one, or some of one. */
    int taken() {
        return taken;
    }

    int fewest() {
        return Math.ceilDiv(Arrays.stream(left).min().orElse(0), parts);
    }

    int fullest() {
        return Math.ceilDiv(Arrays.stream(left).max().orElse(0), parts);
    }

    /** How many lie there at a time in the hour. */
    int left(double seconds) {
        return Math.ceilDiv(live >= 0 ? live : planned(seconds), parts);
    }

    /** How many parts there should be, if everybody has done their work. */
    int planned(double seconds) {
        int i = Arrays.binarySearch(when, seconds);
        return left[i < 0 ? -i - 1 : i + 1];
    }

    int parts() {
        return parts;
    }

    int least() {
        return least;
    }

    /** What somebody goes off with who takes a part of one. */
    Held as() {
        return as;
    }

    /** Its box in the world, for whoever looks at it: how far it reaches along its longer side and across, and how high it is now. */
    float[] size(double seconds) {
        int layer = across * deep;
        return new float[]{across * step(what, 0) / 4f, deep * step(what, 2) / 4f, Math.max(1, Math.ceilDiv(left(seconds), layer)) * SIZES.get(what)[1] / 4f};
    }

    double yaw() {
        return yaw;
    }

    /** A number for it that stays the same whatever else there is. */
    long key() {
        return Math.round(x * 4) << 40 ^ (Math.round(z * 4) & 0xFFFFFL) << 20 ^ Math.round(y * 4) & 0xFFFFFL;
    }

    @Override
    void at(double seconds, Pose out) {
        int n = left(seconds);
        out.x = x;
        out.y = y;
        out.z = z;
        out.yaw = yaw;
        out.gone = n == 0;
        if (shown == null || shows != Math.max(1, n)) {
            shows = Math.max(1, n);
            shown = model(new Way(what, across, deep, shows));
        }
        out.model = shown;
    }

    // ------------------------------------------------------------------ what they look like

    private static FineModel model(Way way) {
        return MODELS.computeIfAbsent(way, w -> {
            int[] size = SIZES.get(w.what);
            int layer = w.across * w.deep;
            int layers = (w.many + layer - 1) / layer;
            FineModel.Builder b = FineModel.builderInCubes("stock of " + w.what, w.across * step(w.what, 0), layers * size[1] + 1, w.deep * step(w.what, 2));
            for (int k = 0; k < w.many; k++) {
                int in = k % layer;
                // A little out of line, as they were put down.
                int off = (k * 7 + k / layer) % 3 == 0 && step(w.what, 0) > size[0] ? 1 : 0;
                one(b, w.what, in % w.across * step(w.what, 0) + off, k / layer * size[1], in / w.across * step(w.what, 2), k);
            }
            return b.build();
        });
    }

    private static void one(FineModel.Builder b, Held what, int x, int y, int z, int k) {
        switch (what) {
            case CRATE -> {
                b.box(x, y, z, x + 3, y + 3, z + 3, TIMBER);
                b.box(x + 1, y, z, x + 2, y + 3, z + 3, PLANK).box(x, y + 1, z, x + 3, y + 2, z + 3, PLANK).box(x, y, z + 1, x + 3, y + 3, z + 2, PLANK);
            }
            case SACK, FLOUR -> {
                // Slumped where it was put, its neck tied to one side or the other.
                int neck = k * 5 % 3 == 0 ? x : x + 3;
                int in = neck == x ? x + 1 : x;
                int c = z + (k * 3 + k / 2) % 2;
                VoxelType bag = what == Held.FLOUR ? k % 3 == 1 ? SALT : PLASTER : k % 3 == 1 ? SANDSTONE : CANVAS;
                b.box(in, y, c, in + 3, y + 2, c + 2, bag).box(neck, y + k % 2, c + k / 3 % 2, neck + 1, y + k % 2 + 1, c + k / 3 % 2 + 1, what == Held.FLOUR ? CLOTH : THATCH);
            }
            case BOARDS -> b.box(x, y, z, x + 7, y + 1, z + 3, k % 3 == 1 ? DEADWOOD : PLANK).box(x, y, z + 1, x + 7, y + 1, z + 2, k % 3 == 1 ? PLANK : DEADWOOD);
            case LOG -> b.box(x, y, z, x + 6, y + 2, z + 2, WOOD).box(x, y, z, x + 1, y + 2, z + 2, PLANK);
            case STONE -> b.box(x, y, z, x + 3, y + 2, z + 2, k % 3 == 0 ? RUBBLE : STONE);
            case SHEAF -> {
                // Spread at the foot and the ears, tied between.
                b.box(x, y, z + k % 2, x + 2, y + 1, z + k % 2 + 2, THATCH).box(x + k % 2, y + 1, z, x + k % 2 + 1, y + 3, z + 1, THATCH).box(x, y + 1, z, x + 2, y + 2, z + 2, THATCH);
                b.box(x, y + 3, z + k % 2, x + 2, y + 4, z + k % 2 + 1, CROP).box(x + k % 2, y + 3, z, x + k % 2 + 1, y + 4, z + 2, CROP);
            }
            case CATCH, MEAT, BASKET -> {
                b.box(x, y, z, x + 4, y + 1, z + 3, THATCH);
                for (int i = 0; i < 6; i++) {
                    int c = (i + k) % 3;
                    b.box(x + i % 3 + (i % 3 == 2 ? 1 : 0), y + 1, z + i / 3 * 2, x + i % 3 + 1 + (i % 3 == 2 ? 1 : 0), y + 2, z + i / 3 * 2 + 1,
                            what == Held.CATCH ? c == 0 ? SLATE : SHALE : what == Held.MEAT ? c == 0 ? STEM : CAP : c == 0 ? MOSS : c == 1 ? OCHRE : CAP);
                }
            }
            case CASE -> b.box(x, y, z, x + 4, y + 3, z + 3, TIMBER).box(x + 1, y, z, x + 3, y + 3, z + 3, BARK).box(x + 1, y + 1, z, x + 3, y + 2, z + 3, IRON)
                    .box(x + 2, y + 1, z + 2, x + 3, y + 2, z + 3, GOLD);
            case KEG -> b.box(x, y, z, x + 3, y + 3, z + 3, PLANK).box(x, y + 1, z, x + 3, y + 2, z + 3, IRON).box(x + 1, y + 2, z + 1, x + 2, y + 3, z + 2, WOOD);
            case GAME -> b.box(x, y, z, x + 3, y + 1, z + 2, k % 2 == 0 ? DEADWOOD : BARK).box(x + 3, y, z, x + 4, y + 1, z + 1, STEM);
            case HIDE -> b.box(x, y, z, x + 5, y + 1, z + 3, k % 2 == 0 ? OCHRE : STEM);
            case LOAF -> {
                b.box(x, y, z, x + 4, y + 1, z + 3, OCHRE);
                b.box(x + 1, y, z, x + 2, y + 1, z + 3, SANDSTONE).box(x + 3, y, z, x + 4, y + 1, z + 3, SANDSTONE);
            }
            case CLOTH -> b.box(x, y, z, x + 4, y + 1, z + 1, k % 3 == 0 ? CLOTH : k % 3 == 1 ? SLATE : OCHRE);
            case TRAY -> b.box(x, y, z, x + 3, y + 1, z + 2, WOOD).box(x + k % 3, y + 1, z, x + k % 3 + 1, y + 2, z + 1, GOLD).box(x + (k + 1) % 3, y + 1, z + 1, x + (k + 1) % 3 + 1, y + 2, z + 2, CRYSTAL);
            case BARS -> b.box(x, y, z, x + 6, y + 1, z + 1, IRON);
            default -> b.box(x, y, z, x + 3, y + 1, z + 3, THATCH).box(x + 1, y, z + 1, x + 2, y + 1, z + 2, AIR);
        }
    }
}
