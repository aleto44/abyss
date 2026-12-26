package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.island.IslandSites.Spot;
import com.example.abyss.world.gen.island.TownPlan.Age;
import com.example.abyss.world.gen.island.TownPlan.Kind;
import com.example.abyss.world.gen.island.TownPlan.Place;
import com.example.abyss.world.gen.island.TownPlan.Plot;
import com.example.abyss.world.gen.island.TownPlan.Street;
import com.example.abyss.world.voxel.VoxelType;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The ground of the town or the port, made fit to build on: for every column, how high it now is and
 * what covers it. Streets are ramps in quarter blocks, never steeper than a person can walk; they and
 * the buildings are cut into the slope or banked up out of it, and the ground beside them is drawn
 * after. Streams are bridged, and the jetty stands on piles. Where the ground falls away under a building,
 * it stands on legs with the slope running on below, and where it falls too far, no home is built.
 * <p>
 * Read-only once made.
 */
final class TownGround implements Serializable {

    static final short NONE = Short.MIN_VALUE;

    /** What a column has become. */
    static final byte WILD = 0;
    /** Ground cut or raised to meet what is beside it. */
    static final byte BANK = 1;
    static final byte PAVED = 2;
    /** A deck over whatever is below. */
    static final byte DECK = 3;
    /** A deck, and a pile under it. */
    static final byte PILE = 4;
    static final byte PLOT = 5;
    static final byte FIELD = 6;
    static final byte FIELD_WALL = 7;
    /** The floor of a building on legs, over the open slope. */
    static final byte RAISED = 8;
    /** Where trees were felled: the ground as it lies, trodden, with their stumps. */
    static final byte STUMPS = 9;

    /** The most blocks of solid stone a building stands on; above that it has legs. */
    static final int FOOTING = 2;
    /** The longest legs a home has, in blocks. */
    private static final int LEGS = 5;

    /** How far from a street or a wall the ground is drawn after it, and how steeply. */
    private static final int BANKS = 8;
    private static final float BANK_SLOPE = 1.2f;
    /** The most a street climbs a block. */
    private static final float STEEPEST = 0.75f;
    /** No tree within this of anything built. */
    private static final int CLEAR = 4;
    /** Nor this near ground that was cut or raised: what grew there went with the earth, or it would hang over the hole. */
    private static final int CLEAR_BANK = 1;

    /** A building as it stands: its floor is the block its door opens at, a little off the plan's where the street is. */
    record Site(Plot plot, int floor, int rise, Model model, boolean mirrored) implements Serializable {
    }

    final int x0;
    final int z0;
    final int width;
    final int depth;
    /** The part of it that is its own to build: all of it, but for a tile of the {@link Road}. */
    final int fromX;
    final int fromZ;
    final int toX;
    final int toZ;
    int lowest = Integer.MAX_VALUE;
    int highest = Integer.MIN_VALUE;

    /** Per column: what it is, its new top block, and where its quarters are in {@link #quarters}, or -1. */
    private final byte[] kind;
    private final short[] top;
    private final int[] at;
    private final byte[] cover;
    /** The ground below a {@link #RAISED} floor. */
    private final short[] under;
    private final boolean[] clear;
    /** 1 where a street is in a tunnel, 2 under one of its props. */
    private final byte[] bored;
    /** In a square or a yard. */
    private final boolean[] open;
    /** 16 to a column, x first: the surface's height in quarter blocks, or {@link #NONE} beside the street. */
    private short[] quarters = new short[1 << 16];
    private boolean[] rail = new boolean[1 << 16];
    private int used;

    final List<Site> sites = new ArrayList<>();
    /** What stands under those that are {@link #RAISED}, each as a site of its own. */
    final List<Site> legs = new ArrayList<>();

    /** Only for the making: not there in one that comes out of a file ({@link com.example.abyss.world.gen.Kept}). */
    private final transient IslandShape shape;
    private final transient IslandWater.Hydrology water;
    private final int salt;
    private float[] height;
    /** The highest the ground may be where the crates of the ropeway come out of the station; null without one. */
    private float[] lane;

    TownGround(long seed, Place place) {
        this(seed, box(place));
        int n = width * depth;
        for (Plot p : place.plots()) {
            for (int z = p.z(); z < p.z() + p.depth(); z++) {
                for (int x = p.x(); x < p.x() + p.width(); x++) {
                    int c = column(x, z);
                    open[c] = p.kind().open;
                    boolean edge = x == p.x() || z == p.z() || x == p.x() + p.width() - 1 || z == p.z() + p.depth() - 1;
                    kind[c] = p.kind() == Kind.FIELD ? edge ? FIELD_WALL : FIELD : p.kind() == Kind.CUTTING ? STUMPS : PLOT;
                    top[c] = p.kind().rough() ? (short) Math.floor(ground(x, z)) : (short) p.floor();
                }
            }
        }
        for (Street s : place.streets()) {
            pave(s);
        }
        openRails(place);
        level();
        // The square and the yard first: other doors open onto them.
        for (boolean open : new boolean[]{true, false}) {
            for (Plot p : place.plots()) {
                if (!p.kind().rough() && p.kind().open == open) {
                    stand(p);
                }
            }
        }
        lane(place);
        banks();
        for (Site s : sites) {
            legs(s);
        }
        settle();
        for (Site s : sites) {
            lowest = Math.min(lowest, s.floor);
            highest = Math.max(highest, s.floor + s.model.height / 4 + 2);
        }
    }

    /** A tile of the road: {@link Road#TILE} blocks from (x, z), worked out with what lies just past it. */
    TownGround(long seed, Road road, int x, int z) {
        this(seed, x - Road.MARGIN, z - Road.MARGIN, Road.TILE + 2 * Road.MARGIN, Road.TILE + 2 * Road.MARGIN, Road.MARGIN);
        for (int i = 0; i < road.x.length; i++) {
            if (road.x[i] > x0 - Road.WIDTH && road.z[i] > z0 - Road.WIDTH && road.x[i] < x0 + width + Road.WIDTH && road.z[i] < z0 + depth + Road.WIDTH) {
                lay(road.x[i], road.z[i], Road.WIDTH / 2f, road.surface[i], road.bridge[i], false, i, VoxelType.DIRT, 0);
            }
        }
        for (int c = 0; c < kind.length; c++) {
            if (kind[c] == PAVED) {
                cover[c] = trodden(x0 + c % width, z0 + c / width).id();
            }
        }
        for (int i = 0; i < road.x.length; i++) {
            for (int k = 0; k < 25 && road.tunnel[i]; k++) {
                int cx = (int) Math.floor(road.x[i]) + k % 5 - 2;
                int cz = (int) Math.floor(road.z[i]) + k / 5 - 2;
                int c = column(cx, cz);
                double d = Math.hypot(cx + 0.5 - road.x[i], cz + 0.5 - road.z[i]);
                if (c >= 0 && at[c] >= 0 && d < 2.5) {
                    // Only where there is rock enough for a roof.
                    boolean roof = ground(cx, cz) - level(c) / 4f > 5;
                    bored[c] = (byte) (roof ? Math.max(bored[c], i % 7 == 0 ? 2 : 1) : 0);
                }
            }
        }
        banks();
        settle();
    }

    /** What a path through the open is made of: bare earth, in places with the stones in it showing, or grass coming back. */
    private VoxelType trodden(int x, int z) {
        int patch = IslandShape.mix(salt, Math.floorDiv(x + z, 9), Math.floorDiv(x - z, 9)) >>> 9 & 1023;
        int h = IslandShape.mix(salt, x, z) >>> 9 & 1023;
        return h < (patch < 300 ? 480 : 90) ? VoxelType.RUBBLE : h > (patch > 760 ? 720 : 990) ? VoxelType.GRASS : VoxelType.DIRT;
    }

    private TownGround(long seed, int[] box) {
        this(seed, box[0] - 16, box[1] - 16, box[2] - box[0] + 32, box[3] - box[1] + 32, 0);
    }

    private TownGround(long seed, int x0, int z0, int width, int depth, int margin) {
        shape = new IslandShape(seed);
        water = IslandWater.forSeed(seed);
        salt = (int) seed;
        this.x0 = x0;
        this.z0 = z0;
        this.width = width;
        this.depth = depth;
        fromX = x0 + margin;
        fromZ = z0 + margin;
        toX = x0 + width - margin;
        toZ = z0 + depth - margin;
        int n = width * depth;
        kind = new byte[n];
        top = new short[n];
        at = new int[n];
        cover = new byte[n];
        under = new short[n];
        clear = new boolean[n];
        bored = new byte[n];
        open = new boolean[n];
        height = new float[n];
        Arrays.fill(height, Float.NaN);
        Arrays.fill(top, NONE);
        Arrays.fill(at, -1);
    }

    private static int[] box(Place place) {
        int[] box = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (Street s : place.streets()) {
            for (Spot p : s.path()) {
                grow(box, p.x(), p.z(), p.x(), p.z());
            }
        }
        for (Plot p : place.plots()) {
            grow(box, p.x(), p.z(), p.x() + p.width(), p.z() + p.depth());
        }
        if (place.rope().size() > 1) {
            Spot out = place.rope().getFirst().foot();
            Spot next = place.rope().get(1).foot();
            double t = Math.min(1, LANE / Math.max(1, out.distance(next)));
            int x = (int) (out.x() + (next.x() - out.x()) * t);
            int z = (int) (out.z() + (next.z() - out.z()) * t);
            grow(box, x, z, x, z);
        }
        return box;
    }

    /** Once every column is decided: how high and low it all reaches, and where no trees stand. What only the making needed goes. */
    private void settle() {
        int n = width * depth;
        for (int c = 0; c < n; c++) {
            if (kind[c] == WILD) {
                continue;
            }
            int h = at[c] < 0 ? top[c] : Math.floorDiv(level(c), 4);
            lowest = Math.min(lowest, Math.min(h, (int) ground(x0 + c % width, z0 + c / width)) - 2);
            highest = Math.max(highest, Math.max(h, (int) ground(x0 + c % width, z0 + c / width)) + 3);
            int off = kind[c] == BANK ? CLEAR_BANK : CLEAR;
            for (int j = -off; j <= off; j++) {
                for (int i = -off; i <= off; i++) {
                    int x = c % width + i;
                    int z = c / width + j;
                    if (x >= 0 && z >= 0 && x < width && z < depth) {
                        clear[z * width + x] = true;
                    }
                }
            }
        }
        height = null;
        lane = null;
        distances = null;
        quarters = Arrays.copyOf(quarters, used);
        rail = Arrays.copyOf(rail, used);
    }

    private static void grow(int[] box, int xa, int za, int xb, int zb) {
        box[0] = Math.min(box[0], xa);
        box[1] = Math.min(box[1], za);
        box[2] = Math.max(box[2], xb);
        box[3] = Math.max(box[3], zb);
    }

    // ------------------------------------------------------------------ reading

    /** The index of a column, or -1 off this ground. */
    int column(int x, int z) {
        int a = x - x0;
        int b = z - z0;
        return a < 0 || b < 0 || a >= width || b >= depth ? -1 : b * width + a;
    }

    byte kind(int column) {
        return kind[column];
    }

    /** The highest block of ground there now, for a column that isn't {@link #WILD} or a street. */
    int top(int column) {
        return top[column];
    }

    /** Whether a street's column is covered all over. */
    boolean whole(int column) {
        for (int k = 0; k < 16; k++) {
            if (quarter(column, k) == NONE) {
                return false;
            }
        }
        return true;
    }

    /** The highest block of ground under a {@link #RAISED} floor. */
    int under(int column) {
        return under[column];
    }

    /** What a street's column is surfaced with, or a {@link #RAISED} floor made of. */
    VoxelType cover(int column) {
        return VoxelType.byId(cover[column]);
    }

    /** The height of a street's surface at a quarter of a column (z * 4 + x) in quarter blocks, or {@link #NONE}. */
    int quarter(int column, int k) {
        return quarters[at[column] + k];
    }

    /** Whether a bridge's rail stands on that quarter. */
    boolean rail(int column, int k) {
        return rail[at[column] + k];
    }

    /** Whether a column is a street or a bridge. */
    boolean paved(int column) {
        return at[column] >= 0;
    }

    /** The lowest a street's surface is in a column, in quarter blocks. */
    int level(int column) {
        int low = Short.MAX_VALUE;
        for (int k = 0; k < 16; k++) {
            int q = quarter(column, k);
            low = q == NONE ? low : Math.min(low, q);
        }
        return low;
    }

    /** 0 for a street in the open, 1 in a tunnel, 2 under one of its props. */
    byte bored(int column) {
        return bored[column];
    }

    /** Whether trees keep away from here. */
    boolean clear(int x, int z) {
        int c = column(x, z);
        return c >= 0 && clear[c];
    }

    // ------------------------------------------------------------------ making

    private float ground(int x, int z) {
        int c = column(x, z);
        if (c < 0) {
            return shape.height(x, z);
        }
        if (Float.isNaN(height[c])) {
            height[c] = shape.height(x, z);
        }
        return height[c];
    }

    private float around(int x, int z) {
        return (ground(x, z) + ground(x - 3, z) + ground(x + 3, z) + ground(x, z - 3) + ground(x, z + 3)) / 5;
    }

    /** The water's top block near the ground of a column, or MIN_VALUE where it is dry. */
    private int waterAt(int x, int z) {
        return waterAt(water, x, (int) Math.floor(ground(x, z)), z);
    }

    static int waterAt(IslandShape shape, IslandWater.Hydrology water, int x, int z) {
        return waterAt(water, x, (int) Math.floor(shape.height(x, z)), z);
    }

    private static int waterAt(IslandWater.Hydrology water, int x, int g, int z) {
        if (g < 0) {
            return -1;
        }
        for (int y = g + 4; y >= g - 5; y--) {
            if (water.isWater(x, y, z)) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    private boolean wet(int x, int z) {
        int g = (int) Math.floor(ground(x, z));
        return water.touches(x, g, z) || waterAt(x, z) != Integer.MIN_VALUE || water.lakeTop(x, z) != Integer.MIN_VALUE;
    }

    /** Works out how high a street runs and lays it, joining what is there already at its height. */
    private void pave(Street street) {
        boolean jetty = street.name().equals("Jetty");
        List<double[]> points = new ArrayList<>();
        for (int i = 1; i < street.path().size(); i++) {
            Spot a = street.path().get(i - 1);
            Spot b = street.path().get(i);
            int steps = Math.max(1, (int) Math.ceil(a.distance(b)));
            for (int k = i == 1 ? 0 : 1; k <= steps; k++) {
                points.add(new double[]{a.x() + 1 + (b.x() - a.x()) * k / (double) steps, a.z() + 1 + (b.z() - a.z()) * k / (double) steps});
            }
        }
        int n = points.size();
        if (n == 0) {
            return;
        }
        float[] want = new float[n];
        float[] least = new float[n];
        boolean[] fixed = new boolean[n];
        boolean[] over = new boolean[n];
        for (int i = 0; i < n; i++) {
            int x = (int) Math.floor(points.get(i)[0]);
            int z = (int) Math.floor(points.get(i)[1]);
            int c = column(x, z);
            want[i] = around(x, z) + 1;
            least[i] = 2;
            if (at[c] >= 0) {
                want[i] = level(c) / 4f;
                fixed[i] = true;
            } else if (jetty) {
                want[i] = 2;
                over[i] = ground(x, z) < 1;
            } else if (kind[c] == PLOT) {
                want[i] = top[c] + 1;
                fixed[i] = true;
            } else {
                for (int k = 0; k < 9 && ground(x, z) > 1; k++) {
                    int w = waterAt(x + k % 3 - 1, z + k / 3 - 1);
                    if (w != Integer.MIN_VALUE) {
                        over[i] = true;
                        least[i] = Math.max(least[i], w + 2.5f);
                    }
                }
            }
        }
        // Over water the ground says nothing: from bank to bank.
        for (int i = 0; i < n; i++) {
            if (over[i] && !fixed[i] && !jetty) {
                int a = i;
                int b = i;
                while (a > 0 && over[a] && !fixed[a]) {
                    a--;
                }
                while (b < n - 1 && over[b] && !fixed[b]) {
                    b++;
                }
                least[i] = Math.max(least[i], want[a] + (want[b] - want[a]) * (i - a) / Math.max(1f, b - a) - 1);
            }
        }
        // The ramps up to a bridge start early enough.
        for (int i = 1; i < n; i++) {
            least[i] = Math.max(least[i], least[i - 1] - STEEPEST);
        }
        for (int i = n - 2; i >= 0; i--) {
            least[i] = Math.max(least[i], least[i + 1] - STEEPEST);
        }
        float[] s = want.clone();
        for (int i = 0; i < n; i++) {
            s[i] = fixed[i] ? s[i] : Math.max(s[i], least[i]);
        }
        for (int pass = 0; pass < 60 && !jetty; pass++) {
            for (int i = 1; i < n - 1; i++) {
                if (!fixed[i]) {
                    float even = (s[i - 1] + s[i + 1]) / 2;
                    s[i] = Math.max(least[i], over[i] ? even : Math.clamp(even, want[i] - 2.5f, want[i] + 2.5f));
                }
            }
        }
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 1; i < n; i++) {
                s[i] = fixed[i] ? s[i] : climb(points, s, i, -1);
            }
            for (int i = n - 2; i >= 0; i--) {
                s[i] = fixed[i] ? s[i] : climb(points, s, i, 1);
            }
        }
        // Where two places it has to meet are too far apart in height for that: evenly, as steps.
        for (int a = 0, i = 1; i < n; i++) {
            if (fixed[i]) {
                if (fixed[a] && Math.abs(s[i] - s[a]) > STEEPEST * (i - a)) {
                    for (int k = a + 1; k < i; k++) {
                        s[k] = s[a] + (s[i] - s[a]) * (k - a) / (i - a);
                    }
                }
                a = i;
            }
        }
        float half = street.width() / 2f;
        VoxelType cover = switch (street.name()) {
            case "Lane", "Back Lane" -> VoxelType.RUBBLE;
            case "Steps" -> VoxelType.STONE;
            case "Wall Path", "Light Path" -> VoxelType.DIRT;
            default -> VoxelType.COBBLE;
        };
        int from = used;
        for (int i = 0; i < n; i++) {
            // What was there before a street came through stays: a square, or another street.
            lay(points.get(i)[0], points.get(i)[1], half, s[i], over[i], jetty, i, cover, from);
        }
    }

    /**
     * The height of point i of a street, no further from the points on one side of it than one can climb: by
     * how far off they are, not how far along, since a street that winds gets nowhere on the way.
     */
    private static float climb(List<double[]> points, float[] s, int i, int way) {
        float lo = -Float.MAX_VALUE;
        float hi = Float.MAX_VALUE;
        for (int k = i + way; k >= 0 && k < s.length && Math.abs(k - i) <= 10; k += way) {
            float reach = STEEPEST * (float) Math.max(0.3, Math.hypot(points.get(i)[0] - points.get(k)[0], points.get(i)[1] - points.get(k)[1]));
            float l = s[k] - reach;
            float h = s[k] + reach;
            if (l > hi || h < lo) {
                break; // two it has to meet disagree: the nearer one counts
            }
            lo = Math.max(lo, l);
            hi = Math.min(hi, h);
        }
        return Math.clamp(s[i], lo, hi);
    }

    /** A disc of street at a height, on every quarter that no earlier street and no nearer disc of this one covers. */
    private void lay(double px, double pz, float half, float surface, boolean over, boolean jetty, int step, VoxelType cover, int from) {
        int q0x = (int) Math.floor((px - half) * 4);
        int q0z = (int) Math.floor((pz - half) * 4);
        int reach = (int) Math.ceil(half * 8);
        for (int j = q0z; j <= q0z + reach; j++) {
            for (int i = q0x; i <= q0x + reach; i++) {
                float d = (float) Math.hypot((i + 0.5) / 4 - px, (j + 0.5) / 4 - pz);
                int x = Math.floorDiv(i, 4);
                int z = Math.floorDiv(j, 4);
                int c = column(x, z);
                // Of a column an earlier street has, only the quarters it left: or there would be a gap between the two.
                if (d > half || c < 0 || kind[c] == PLOT || kind[c] == RAISED || kind[c] == FIELD || kind[c] == FIELD_WALL || kind[c] == STUMPS
                        || at[c] >= 0 && at[c] < from && quarters[at[c] + (j - z * 4) * 4 + i - x * 4] != NONE) {
                    continue;
                }
                if (at[c] < 0) {
                    at[c] = used;
                    used += 16;
                    if (used > quarters.length) {
                        quarters = Arrays.copyOf(quarters, quarters.length * 2);
                        rail = Arrays.copyOf(rail, rail.length * 2);
                    }
                    Arrays.fill(quarters, at[c], used, NONE);
                    kind[c] = over ? DECK : PAVED;
                    int h = IslandShape.mix(salt, x, z) >>> 9 & 1023;
                    VoxelType laid = over ? VoxelType.PLANK : cover == VoxelType.COBBLE && h < 130 ? VoxelType.STONE
                            : cover == VoxelType.RUBBLE && h < 260 ? VoxelType.COBBLE
                            : cover == VoxelType.RUBBLE && h < 420 ? VoxelType.DIRT : cover;
                    this.cover[c] = laid.id();
                }
                int k = at[c] + (j - z * 4) * 4 + i - x * 4;
                if (quarters[k] != NONE && near(k) <= d) {
                    continue;
                }
                near(k, d);
                quarters[k] = (short) Math.round(surface * 4);
                boolean edge = d > half - 0.3f;
                rail[k] = over && !jetty && edge;
                if (over && edge && step % 6 == 0) {
                    kind[c] = PILE;
                }
            }
        }
    }

    /** No rail stands across where another street comes onto a bridge. */
    private void openRails(Place place) {
        for (int c = 0; c < at.length; c++) {
            for (int k = 0; at[c] >= 0 && k < 16; k++) {
                if (!rail[at[c] + k]) {
                    continue;
                }
                double x = x0 + c % width + (k % 4 + 0.5) / 4;
                double z = z0 + c / width + (k / 4 + 0.5) / 4;
                int here = 0;
                for (Street s : place.streets()) {
                    here += beside(s, x, z) < s.width() / 2f + 0.4f ? 1 : 0;
                }
                rail[at[c] + k] = here < 2;
            }
        }
    }

    /** How far a place is from the middle of a street. */
    private static double beside(Street s, double x, double z) {
        double least = Double.MAX_VALUE;
        for (int i = 1; i < s.path().size(); i++) {
            double ax = s.path().get(i - 1).x() + 1;
            double az = s.path().get(i - 1).z() + 1;
            double dx = s.path().get(i).x() + 1 - ax;
            double dz = s.path().get(i).z() + 1 - az;
            double t = Math.clamp(((x - ax) * dx + (z - az) * dz) / Math.max(1e-6, dx * dx + dz * dz), 0, 1);
            least = Math.min(least, Math.hypot(x - ax - dx * t, z - az - dz * t));
        }
        return least;
    }

    /** Takes out what steps are left where streets meet side by side, so that every one can be walked onto from the next. */
    private void level() {
        float most = 0.8f;
        float[] level = new float[kind.length];
        List<Integer> streets = new ArrayList<>();
        for (int c = 0; c < kind.length; c++) {
            if (at[c] >= 0) {
                streets.add(c);
                level[c] = level(c) / 4f;
            } else if (kind[c] == PLOT) {
                level[c] = top[c] + 1;
            }
        }
        boolean moved = true;
        for (int pass = 0; pass < 400 && moved; pass++) {
            moved = false;
            for (int c : streets) {
                for (int way = 0; way < 4; way++) {
                    int o = c + (way == 0 ? 1 : way == 1 ? -1 : way == 2 ? width : -width);
                    boolean square = at[o] < 0 && kind[o] == PLOT && open[o];
                    float step = level[o] - level[c];
                    if ((at[o] >= 0 || square) && Math.abs(step) > most + 0.01f) {
                        float by = (step - Math.copySign(most, step)) / (square ? 1 : 2);
                        level[c] += by;
                        level[o] -= square ? 0 : by;
                        moved = true;
                    }
                }
            }
        }
        for (int c : streets) {
            int by = Math.round(level[c] * 4) - level(c);
            for (int k = at[c]; k < at[c] + 16 && by != 0; k++) {
                quarters[k] = quarters[k] == NONE ? NONE : (short) (quarters[k] + by);
            }
        }
    }

    private float[] distances = new float[1 << 16];

    private float near(int k) {
        return k < distances.length ? distances[k] : Float.MAX_VALUE;
    }

    private void near(int k, float d) {
        if (k >= distances.length) {
            distances = Arrays.copyOf(distances, Math.max(k + 1, distances.length * 2));
        }
        distances[k] = d;
    }

    /** How far above the lowest ground under it a home may be when planned. */
    static int legs(Age age) {
        return age == Age.FIELD_STONE ? FOOTING : LEGS;
    }

    /** Whether a kind can stand on legs: not open ground, nor what is too heavy or is a wall itself. */
    private static boolean lifts(Kind kind) {
        return !kind.open && kind != Kind.TOWN_HALL && kind != Kind.WALL_OF_NAMES && kind != Kind.LIGHTHOUSE;
    }

    /** The legs under a building that has any, down to the lowest ground there. */
    private void legs(Site s) {
        Plot p = s.plot;
        int low = s.floor;
        for (int z = p.z(); z < p.z() + p.depth(); z++) {
            for (int x = p.x(); x < p.x() + p.width(); x++) {
                int c = column(x, z);
                if (kind[c] != RAISED) {
                    return;
                }
                low = Math.min(low, under[c]);
            }
        }
        int tall = s.floor - 1 - low;
        if (tall > 0) {
            legs.add(new Site(p, low, 0, Buildings.legs(p.kind(), p.age(), tall), false));
        }
    }

    /** Puts a building up at the height of the street its door is on, with a path to it; a home not where that is too high up, or
     * the street too deep in a cutting to get to it from. */
    private void stand(Plot p) {
        int floor = p.floor();
        double doorX = p.middleX() + p.faceX() * (p.width() / 2.0 + 0.5);
        double doorZ = p.middleZ() + p.faceZ() * (p.depth() / 2.0 + 0.5);
        int street = -1;
        if (!p.kind().open) {
            double least = 9;
            for (int z = (int) doorZ - 9; z <= doorZ + 9; z++) {
                for (int x = (int) doorX - 9; x <= doorX + 9; x++) {
                    int c = column(x, z);
                    boolean street0 = c >= 0 && (at[c] >= 0 || kind[c] == PLOT && open[c]);
                    double d = Math.hypot(x + 0.5 - doorX, z + 0.5 - doorZ);
                    if (street0 && d < least) {
                        least = d;
                        street = c;
                    }
                }
            }
        }
        if (street >= 0) {
            float s = at[street] >= 0 ? level(street) / 4f : top[street] + 1;
            int most = at[street] >= 0 ? 6 : 12;
            floor = Math.clamp(Math.round(s) - 1, p.floor() - most, p.floor() + most);
        }
        floor = Math.max(1, floor);
        boolean cutOff = false;
        if (street >= 0) {
            float s = at[street] >= 0 ? level(street) / 4f : top[street] + 1;
            cutOff = Math.abs(s - floor - 1) > 1 + Math.hypot(x0 + street % width + 0.5 - doorX, z0 + street / width + 0.5 - doorZ);
        }
        int drop = 0;
        for (int z = p.z(); z < p.z() + p.depth(); z++) {
            for (int x = p.x(); x < p.x() + p.width(); x++) {
                drop = Math.max(drop, floor - (int) Math.floor(ground(x, z)));
            }
        }
        if (p.kind().home() && (drop > LEGS || cutOff)) {
            for (int z = p.z(); z < p.z() + p.depth(); z++) {
                for (int x = p.x(); x < p.x() + p.width(); x++) {
                    kind[column(x, z)] = WILD;
                    top[column(x, z)] = NONE;
                }
            }
            return;
        }
        boolean raised = drop > FOOTING && lifts(p.kind());
        int rise = 0;
        if (p.kind() == Kind.TOWN_HALL) {
            double back = 0;
            for (int k = 0; k < 9; k++) {
                back += ground((int) (p.middleX() - p.faceX() * (4 + k % 3 * 8) + (p.faceX() == 0 ? (k / 3 - 1) * 12 : 0)),
                        (int) (p.middleZ() - p.faceZ() * (4 + k % 3 * 8) + (p.faceZ() == 0 ? (k / 3 - 1) * 12 : 0))) / 9;
            }
            rise = (int) Math.clamp(back - floor - 2, 0, 7);
        }
        int dice = IslandShape.mix(salt, p.x(), p.z()) >>> 7;
        sites.add(new Site(p, floor, rise, Buildings.of(p.kind(), p.age(), dice, rise * 4, raised), (dice & 64) != 0 && p.kind() != Kind.TOWN_HALL));
        for (int z = p.z(); z < p.z() + p.depth(); z++) {
            for (int x = p.x(); x < p.x() + p.width(); x++) {
                double back = p.depthAt(x, z);
                int c = column(x, z);
                top[c] = (short) (back >= 25 ? floor + rise : floor);
                if (raised) {
                    kind[c] = RAISED;
                    cover[c] = (Buildings.onArches(p.kind(), p.age()) ? VoxelType.COBBLE : VoxelType.PLANK).id();
                    under[c] = (short) Math.min(floor - 1, (int) Math.floor(ground(x, z)));
                }
            }
        }
        if (street >= 0) {
            double toX = x0 + street % width + 0.5;
            double toZ = z0 + street / width + 0.5;
            float s = at[street] >= 0 ? level(street) / 4f : top[street] + 1;
            int from = used;
            int steps = (int) Math.ceil(2 * Math.hypot(toX - doorX, toZ - doorZ));
            for (int i = 0; i <= steps; i++) {
                double t = i / (double) Math.max(1, steps);
                lay(doorX + (toX - doorX) * t, doorZ + (toZ - doorZ) * t, 1.1f, (float) (floor + 1 + (s - floor - 1) * t),
                        false, false, i, VoxelType.COBBLE, from);
            }
        }
    }

    /** How far from a station the ground is dug off for the crates, how wide, and how far they hang under the rope with room to spare. */
    private static final double LANE = 34;
    private static final double LANE_WIDE = 6;
    private static final double HANGS = 5.5;

    /** Where a station stands with its back to a slope, the crates of the ropeway come out through a cutting. */
    private void lane(Place place) {
        Site station = sites.stream().filter(s -> s.plot().kind() == Kind.ROPE_STATION).findFirst().orElse(null);
        if (place.rope().size() < 2 || station == null) {
            return;
        }
        lane = new float[kind.length];
        Arrays.fill(lane, Float.MAX_VALUE);
        IslandSites.Tower out = place.rope().getFirst();
        IslandSites.Tower next = place.rope().get(1);
        double far = Math.max(1, out.foot().distance(next.foot()));
        // It may stand a step lower than was planned.
        double from = station.floor() + TownPlan.STATION_ROPE + Ropeway.RISE;
        double steep = (next.top() - from) / far;
        double ux = (next.foot().x() - out.foot().x()) / far;
        double uz = (next.foot().z() - out.foot().z()) / far;
        // Where it leaves the station at an angle, one side of it is that much further back.
        double back = 1.8 + Ropeway.SIDE * Math.abs(ux * station.plot().faceZ() - uz * station.plot().faceX());
        for (int c = 0; c < lane.length; c++) {
            double x = x0 + c % width + 0.5 - out.foot().x();
            double z = z0 + c / width + 0.5 - out.foot().z();
            double along = x * ux + z * uz;
            double aside = Math.abs(-x * uz + z * ux);
            if (along > -6 && along < Math.min(LANE, far) && aside < LANE_WIDE + BANKS) {
                double rope = from + steep * Math.max(0, along - back);
                lane[c] = (float) (rope - HANGS - 0.5 + Math.max(0, aside - LANE_WIDE) * BANK_SLOPE);
            }
        }
    }

    /** The columns with a street or a building within {@link #BANKS} blocks along x and z: beside a path through the open, few of them all. */
    private boolean[] beside() {
        boolean[] along = new boolean[kind.length];
        boolean[] out = new boolean[kind.length];
        for (int c = 0; c < kind.length; c++) {
            if (kind[c] == PAVED || kind[c] == PLOT || kind[c] == RAISED) {
                int row = c - c % width;
                Arrays.fill(along, Math.max(row, c - BANKS), Math.min(row + width, c + BANKS + 1), true);
            }
        }
        for (int c = 0; c < kind.length; c++) {
            for (int o = Math.max(c % width, c - BANKS * width); along[c] && o < Math.min(kind.length, c + (BANKS + 1) * width); o += width) {
                out[o] = true;
            }
        }
        return out;
    }

    /** Draws the ground beside streets and buildings up or down to them. */
    private void banks() {
        // How far off each column around one is, worked out once: this runs for every column of a town.
        int across = 2 * BANKS + 1;
        float[] far = new float[across * across];
        for (int k = 0; k < far.length; k++) {
            far[k] = (float) Math.hypot(k % across - BANKS, k / across - BANKS) - 1;
        }
        boolean[] beside = beside();
        for (int c = 0; c < kind.length; c++) {
            if (kind[c] != WILD && kind[c] != RAISED || !beside[c] && (lane == null || lane[c] == Float.MAX_VALUE)) {
                continue;
            }
            int cx = c % width;
            int cz = c / width;
            float lo = -Float.MAX_VALUE;
            float hi = lane == null ? Float.MAX_VALUE : lane[c];
            for (int j = Math.max(0, cz - BANKS); j <= Math.min(depth - 1, cz + BANKS); j++) {
                for (int i = Math.max(0, cx - BANKS); i <= Math.min(width - 1, cx + BANKS); i++) {
                    int o = j * width + i;
                    if (kind[o] != PAVED && kind[o] != PLOT && kind[o] != RAISED || bored[o] != 0) {
                        continue;
                    }
                    float d = far[(j - cz + BANKS) * across + i - cx + BANKS];
                    if (d > BANKS - 1) {
                        continue;
                    }
                    float f = kind[o] == PAVED ? level(o) / 4f - 1 : top[o];
                    hi = Math.min(hi, f + d * BANK_SLOPE);
                    if (kind[o] == PAVED) {
                        lo = Math.max(lo, f - d * BANK_SLOPE);
                    }
                }
            }
            if (kind[c] == RAISED) {
                // The street's bank runs on below the floor.
                under[c] = (short) Math.max(under[c], Math.min(Math.round(lo), top[c] - 1));
                continue;
            }
            if (hi == Float.MAX_VALUE) {
                continue;
            }
            int x = x0 + cx;
            int z = z0 + cz;
            int g = (int) Math.floor(ground(x, z));
            int made = Math.round(Math.max(Math.min(g, hi), Math.min(lo, hi)));
            if (made != g && g >= 1 && !wet(x, z) && !Lift.cut(shape, x, z, 0)) {
                kind[c] = BANK;
                top[c] = (short) made;
            }
        }
    }
}
