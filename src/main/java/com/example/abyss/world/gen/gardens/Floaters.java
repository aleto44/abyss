package com.example.abyss.world.gen.gardens;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.Strands;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;

/**
 * The floating islands: the Hanging Gardens' one impossible thing. The core rested here long
 * enough to wear gravity thin, and rock that broke from the walls never came down.
 * <p>
 * How thin gravity is at a height is its {@link #lift}: nothing above {@value #LIFT_START}, a
 * little in the bottom of Forest Depths (boulders hovering over the funnel's terraces, the first
 * sign of what is below), full in the gardens' hall, and less again at its foot, where gravity
 * comes back.
 * <p>
 * Each island is a flat, grassy top over a body of rock tapering down to a point, like a
 * mountain upside down, with vines hanging from its underside. Islands come in two sizes: a
 * dense field on a grid of {@value #CELL_A}-block cells, from boulders to islands about 80 blocks
 * across, and a few giants up to 370 across in the hall on a grid of {@value #CELL_B}. Bigger
 * islands carry trees, tall and thin with wide flat crowns, since they hold up little weight;
 * the biggest also have trees hanging upside down from underneath.
 * <p>
 * Both the island's generator (lower Forest Depths) and the gardens' stamp them, each into its
 * own rows, so an island across the boundary comes out whole. Not thread-safe: one per generator.
 */
public final class Floaters {

    /** Nothing floats above this height. */
    public static final int LIFT_START = -1080;
    static final int LIFT_FULL = -1690;

    static final int CELL_A = 96;
    static final int CELL_AY = 80;
    static final int CELL_B = 380;
    static final int CELL_BY = 300;
    /** Giants have their centres between these heights, in the hall. */
    static final int GIANT_TOP = -1650;
    static final int GIANT_BOTTOM = -2280;

    /** One floating island. */
    record Isle(float x, float y, float z, float radius, float depth, float dome, float lift, int hash) {

        /** Furthest any of its blocks is from its centre sideways. */
        float reach() {
            return radius * 1.3f + 8f;
        }

        /** Highest any of its blocks (trees included) is above its centre. */
        float up() {
            return dome + 3f + TREE_MAX;
        }

        /** Lowest any of its blocks (vines and hanging trees included) is below its centre. */
        float down() {
            return depth * 1.15f + 3f + Math.max(vineMax(depth), HANGING_MAX);
        }
    }

    private static final float TREE_MAX = 38f;
    /** Coarsest distant terrain with trees; past it a crown is smaller than a voxel. */
    static final int TREE_MAX_STRIDE = 16;
    private static final float HANGING_MAX = 28f;

    static float vineMax(float depth) {
        return Math.min(120f, 6f + 0.7f * depth);
    }

    private final int seed;
    private final FastNoiseLite edge;
    private final FastNoiseLite lumps;
    private final FastNoiseLite fine;
    private final List<Isle> found = new ArrayList<>();
    private final float[] column = new float[2];

    public Floaters(long seed) {
        this.seed = (int) (seed ^ 0x466C6F61L);
        edge = noise(seed ^ 0x6A4E0L, FastNoiseLite.FractalType.FBm, 2);
        lumps = noise(seed ^ 0x6A4E1L, null, 1);
        fine = noise(seed ^ 0x6A4E2L, null, 1);
        fine.SetFrequency(1f / 9f);
    }

    private static FastNoiseLite noise(long seed, FastNoiseLite.FractalType fractal, int octaves) {
        FastNoiseLite n = new FastNoiseLite((int) seed);
        n.SetNoiseType(FastNoiseLite.NoiseType.OpenSimplex2);
        n.SetFrequency(1f);
        if (fractal != null) {
            n.SetFractalType(fractal);
            n.SetFractalOctaves(octaves);
        }
        return n;
    }

    /** How thin gravity is at height y, 0..1. */
    public static float lift(float y) {
        return GardensShape.smoothstep(LIFT_START, LIFT_FULL, y)
                * (1f - 0.6f * GardensShape.smoothstep(GardensShape.FOOT_TOP, GardensShape.BOTTOM + 20, y));
    }

    /**
     * How far from the axis an island's centre may be at height y: in Forest Depths only over
     * the funnel's open middle, clear of most of the terraces; in the gardens, the hall.
     */
    static float room(float y) {
        if (y > GardensShape.TOP) {
            return 0.55f * IslandShape.wallRadius((int) y, IslandShape.PIT_RADIUS);
        }
        return GardensShape.meanRadius((int) y);
    }

    // ------------------------------------------------------------------ placement

    /** The island of cell (i, j, k) of the given size, or null if the cell is empty. */
    Isle isle(boolean giant, int i, int j, int k) {
        int cell = giant ? CELL_B : CELL_A;
        int cellY = giant ? CELL_BY : CELL_AY;
        int h = mix(mix(mix(seed, i), mix(j, giant ? 0x61 : 0x17)), k);
        int h2 = mix(h, 0x2F);
        float x = (i + 0.1f + 0.8f * unit(h, 0)) * cell;
        float y = (j + 0.15f + 0.7f * unit(h, 10)) * cellY;
        float z = (k + 0.1f + 0.8f * unit(h, 20)) * cell;
        float lift = lift(y);
        if (lift <= 0f) {
            return null;
        }
        float roll = unit(h2, 0);
        float size = unit(h2, 10);
        float radius;
        if (giant) {
            if (y > GIANT_TOP || y < GIANT_BOTTOM || roll >= 0.85f) {
                return null;
            }
            radius = 85f + 100f * size;
        } else {
            if (roll >= 0.35f + 0.6f * lift) {
                return null;
            }
            radius = 4f + (10f + 45f * lift) * (float) Math.pow(size, 1.8);
        }
        float rc = (float) Math.sqrt(x * x + z * z);
        if (rc + 0.75f * radius > room(y)) {
            return null;
        }
        float depth = radius * (giant ? 1.1f + 0.9f * unit(h2, 20) : 0.7f + 0.8f * unit(h2, 20));
        return new Isle(x, y, z, radius, depth, radius * 0.05f, lift, h);
    }

    /** Collects the islands that may have blocks in the box into {@link #found}. */
    private void collect(float x0, float y0, float z0, float x1, float y1, float z1) {
        found.clear();
        if (y0 > LIFT_START + TREE_MAX + 10f) {
            return;
        }
        collect(false, x0, y0, z0, x1, y1, z1, 90f, 230f);
        collect(true, x0, y0, z0, x1, y1, z1, 260f, 600f);
    }

    private void collect(boolean giant, float x0, float y0, float z0, float x1, float y1, float z1,
                         float maxReach, float maxDown) {
        int cell = giant ? CELL_B : CELL_A;
        int cellY = giant ? CELL_BY : CELL_AY;
        int i0 = Math.floorDiv((int) Math.floor(x0 - maxReach), cell);
        int i1 = Math.floorDiv((int) Math.ceil(x1 + maxReach), cell);
        int k0 = Math.floorDiv((int) Math.floor(z0 - maxReach), cell);
        int k1 = Math.floorDiv((int) Math.ceil(z1 + maxReach), cell);
        int j0 = Math.floorDiv((int) Math.floor(y0 - TREE_MAX - 20f), cellY);
        int j1 = Math.floorDiv((int) Math.ceil(y1 + maxDown), cellY);
        for (int j = j0; j <= j1; j++) {
            for (int k = k0; k <= k1; k++) {
                for (int i = i0; i <= i1; i++) {
                    Isle s = isle(giant, i, j, k);
                    if (s == null) {
                        continue;
                    }
                    float reach = s.reach();
                    if (s.x + reach < x0 || s.x - reach > x1 || s.z + reach < z0 || s.z - reach > z1
                            || s.y + s.up() < y0 || s.y - s.down() > y1) {
                        continue;
                    }
                    found.add(s);
                }
            }
        }
    }

    // ------------------------------------------------------------------ shape

    /**
     * The island's extent in the column at (wx, wz): writes the height of its top to
     * {@code column[0]} and of its underside to {@code column[1]}, and returns how far out the
     * column is (0 at the centre, 1 at the rim), or -1 if the column misses it.
     */
    private float column(Isle s, float wx, float wz) {
        float dx = wx - s.x;
        float dz = wz - s.z;
        float d = (float) Math.sqrt(dx * dx + dz * dz);
        if (d > s.radius * 1.3f) {
            return -1f;
        }
        float inv = 1f / s.radius;
        float off = (s.hash >>> 4 & 1023) * 0.37f;
        float q = d / rim(s, dx, dz);
        if (q >= 1f) {
            return -1f;
        }
        column[0] = s.y + s.dome * (1f - q * q) + 1.2f * fine.GetNoise(wx, wz);
        float lump = lumps.GetNoise(dx * inv * 4f + off, dz * inv * 4f + off);
        column[1] = s.y - s.depth * (float) Math.pow(1f - q, 1.35) * (0.85f + 0.3f * lump) - 2.5f;
        return q;
    }

    /** A floating island as whoever looks for a place on one sees it: its middle, the height of its top there, and how far out it goes. */
    public record Island(float x, float top, float z, float radius) {
    }

    /** All islands with a radius between two, from the top down. */
    public List<Island> islands(float least, float most) {
        List<Island> out = new ArrayList<>();
        for (int size = 0; size < 2; size++) {
            boolean giant = size == 1;
            int cell = giant ? CELL_B : CELL_A;
            int cellY = giant ? CELL_BY : CELL_AY;
            int wide = (int) Math.ceil(IslandShape.PIT_RADIUS / cell);
            for (int j = Math.floorDiv(LIFT_START, cellY); j >= Math.floorDiv(GardensShape.BOTTOM, cellY); j--) {
                for (int k = -wide; k < wide; k++) {
                    for (int i = -wide; i < wide; i++) {
                        Isle s = isle(giant, i, j, k);
                        if (s != null && s.radius >= least && s.radius <= most && column(s, s.x, s.z) >= 0) {
                            out.add(new Island(s.x, column[0], s.z, s.radius));
                        }
                    }
                }
            }
        }
        return out;
    }

    /** How far out its rim is in the direction of (dx, dz) from its centre. */
    private float rim(Isle s, float dx, float dz) {
        float inv = 1f / s.radius;
        float off = (s.hash >>> 4 & 1023) * 0.37f;
        return s.radius * (1f + 0.25f * edge.GetNoise(dx * inv * 1.6f + off, dz * inv * 1.6f - off));
    }

    /** How far inside its rim a column (dx, dz) from its centre is, in blocks; less than 0 outside. */
    float inside(Isle s, float dx, float dz) {
        return rim(s, dx, dz) - (float) Math.sqrt(dx * dx + dz * dz);
    }

    /** How far its underside is below its centre so far inside its rim, but for its lumps. */
    float thick(Isle s, float inside) {
        return s.depth * (float) Math.pow(Math.clamp(inside / s.radius, 0f, 1f), 1.35);
    }

    /** All of them whose centres are within the box from {@code from} to {@code to} along x and z, and between two heights. */
    List<Isle> all(int from, int bottom, int to, int top) {
        List<Isle> out = new ArrayList<>();
        for (boolean giant : new boolean[]{false, true}) {
            int cell = giant ? CELL_B : CELL_A;
            int cellY = giant ? CELL_BY : CELL_AY;
            for (int j = Math.floorDiv(bottom, cellY); j <= Math.floorDiv(top, cellY); j++) {
                for (int k = Math.floorDiv(from, cell); k <= Math.floorDiv(to, cell); k++) {
                    for (int i = Math.floorDiv(from, cell); i <= Math.floorDiv(to, cell); i++) {
                        Isle s = isle(giant, i, j, k);
                        if (s != null) {
                            out.add(s);
                        }
                    }
                }
            }
        }
        return out;
    }

    /** Whether a floating island's rock is at block (x, y, z). */
    public boolean isSolid(int x, int y, int z) {
        collect(x, y, z, x, y, z);
        for (Isle s : found) {
            if (column(s, x, z) >= 0f && y <= (int) Math.floor(column[0]) && y >= (int) Math.ceil(column[1])) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ stamping

    /**
     * Stamps the islands into rows {@code fromRow} to {@code toRow} (exclusive) of an
     * {@code n}³ grid of block ids (x fastest, then z, then y) whose sample (a, b, c) is the
     * block at {@code (ox + a * stride, oy + c * stride, oz + b * stride)}, only where it is air.
     * Trees are drawn up to a stride of {@value #TREE_MAX_STRIDE}, so a forest still reads as one from afar.
     */
    public void stamp(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        if (fromRow >= toRow) {
            return;
        }
        int last = (n - 1) * stride;
        collect(ox, oy + fromRow * stride, oz, ox + last, oy + (toRow - 1) * stride, oz + last);
        for (Isle s : found) {
            stampIsle(s, out, ox, oy, oz, stride, n, fromRow, toRow);
        }
        if (stride <= TREE_MAX_STRIDE) {
            for (Isle s : found) {
                trees(s, out, ox, oy, oz, stride, n, fromRow, toRow);
            }
        }
    }

    /** Depth of an island's grass and the soil under it. */
    private static final int SOIL = 4;

    private void stampIsle(Isle s, byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        float reach = s.reach();
        int a0 = Math.max(0, (int) Math.ceil((s.x - reach - ox) / stride));
        int a1 = Math.min(n - 1, (int) Math.floor((s.x + reach - ox) / stride));
        int b0 = Math.max(0, (int) Math.ceil((s.z - reach - oz) / stride));
        int b1 = Math.min(n - 1, (int) Math.floor((s.z + reach - oz) / stride));
        byte air = VoxelType.AIR.id();
        float vineMax = vineMax(s.depth) * (0.4f + 0.6f * s.lift);
        for (int b = b0; b <= b1; b++) {
            int wz = oz + b * stride;
            for (int a = a0; a <= a1; a++) {
                int wx = ox + a * stride;
                float q = column(s, wx, wz);
                if (q < 0f) {
                    continue;
                }
                int top = (int) Math.floor(column[0]);
                int bot = (int) Math.ceil(column[1]);
                int hv = mix(mix(s.hash, wx), wz);
                int vine = q < 0.95f
                        ? Strands.longest(wx, wz, stride, (x, z) -> vine(mix(mix(s.hash, x), z), vineMax)) : 0;
                boolean moss = (hv >>> 28 & 3) != 0;
                int c0 = Math.max(fromRow, ceilDiv(bot - vine - oy, stride));
                int c1 = Math.min(toRow - 1, Math.floorDiv(top - oy, stride));
                int cTop = Math.floorDiv(top - oy, stride);
                if (stride > 1 && q < 0.9f) {
                    // Never a single voxel, all grass: from below that is grass hanging in the air.
                    c0 = Math.max(fromRow, Math.min(c0, cTop - 1));
                }
                int c0Rock = vine == 0 ? Math.min(cTop - 1, ceilDiv(bot - oy, stride)) : -1;
                for (int c = c0; c <= c1; c++) {
                    int i = (c * n + b) * n + a;
                    if (out[i] != air) {
                        continue;
                    }
                    int y = oy + c * stride;
                    VoxelType type;
                    if (c == cTop) {
                        type = VoxelType.GRASS;
                    } else if (stride > 1 && c == c0Rock && top - bot < SOIL && vine == 0) {
                        type = VoxelType.DIRT; // so thin that its underside is bare soil
                    } else if (y < bot) {
                        type = vine == 0 && !moss ? VoxelType.STONE : VoxelType.VINE;
                    } else {
                        int depth = top - y;
                        if (depth < stride) {
                            type = VoxelType.GRASS;
                        } else if (stride == 1 && depth < SOIL) {
                            type = VoxelType.DIRT;
                        } else if (y - bot < stride && moss) {
                            type = VoxelType.VINE;
                        } else {
                            type = VoxelType.STONE;
                        }
                    }
                    out[i] = type.id();
                }
            }
        }
    }

    /** Length of the vine hanging from an island's underside in the column with hash {@code h}, 0 for none. */
    private static int vine(int h, float vineMax) {
        return unit(h, 0) < 0.24f ? 2 + (int) (vineMax * unit(h, 10) * unit(h, 20)) : 0;
    }

    /** Trees on the island's top, and on the biggest, hanging from its underside. */
    private void trees(Isle s, byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        if (s.radius < 9f) {
            return;
        }
        int count = Math.min(32, (int) (s.radius * s.radius / 110f));
        int hanging = s.radius >= 25f ? 1 + (int) (s.radius / 35f) : 0;
        for (int t = 0; t < count + hanging; t++) {
            int h = mix(s.hash, 0x7E0 + t);
            boolean down = t >= count;
            float ang = unit(h, 0) * 6.2832f;
            float rr = (float) Math.sqrt(unit(h, 10)) * (down ? 0.45f : 0.75f) * s.radius;
            int px = Math.round(s.x + rr * (float) Math.cos(ang));
            int pz = Math.round(s.z + rr * (float) Math.sin(ang));
            if (column(s, px, pz) < 0f) {
                continue;
            }
            float u = unit(h, 20);
            int thick = s.radius > 40f && u > 0.7f ? 2 : 1;
            float radius = 2.5f + 3.5f * u;
            if (down) {
                int start = (int) Math.ceil(column[1]) - 1;
                int trunk = 6 + (int) (14f * u);
                tree(out, ox, oy, oz, stride, n, fromRow, toRow, px, start, pz, -1, trunk, thick, radius, h);
            } else {
                int ground = (int) Math.floor(column[0]);
                int trunk = (int) ((7f + 18f * u) * (0.6f + 0.4f * s.lift));
                tree(out, ox, oy, oz, stride, n, fromRow, toRow, px, ground, pz, 1, trunk, thick, radius, h);
            }
        }
    }

    private static void tree(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow,
                             int px, int ground, int pz, int dir, int trunk, int thick, float radius, int hash) {
        if (stride == 1) {
            drawTree(out, ox, oy, oz, n, fromRow, toRow, px, ground, pz, dir, trunk, thick, radius, hash);
        } else {
            coarseTree(out, ox, oy, oz, stride, n, fromRow, toRow, px, ground, pz, dir, trunk, thick, radius, hash);
        }
    }

    /**
     * {@link #drawTree} for distant terrain: leaves at the grid points inside the crown, ragged
     * like a near one's; where voxels are as big as crowns, a tree gets the one nearest its
     * centre as often as its crown would fill one seen from above, so the forest is as thick from
     * afar as it is. Trunks likewise: as many as cover what the near ones do.
     */
    private static void coarseTree(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow,
                                   int px, int ground, int pz, int dir, int trunk, int thick, float radius, int hash) {
        int crownY = ground + dir * trunk;
        float ry = radius * 0.45f;
        int a0 = Math.max(0, (int) Math.ceil((px - radius - ox) / stride));
        int a1 = Math.min(n - 1, (int) Math.floor((px + radius - ox) / stride));
        int b0 = Math.max(0, (int) Math.ceil((pz - radius - oz) / stride));
        int b1 = Math.min(n - 1, (int) Math.floor((pz + radius - oz) / stride));
        int c0 = Math.max(fromRow, (int) Math.ceil((crownY - ry - oy) / stride));
        int c1 = Math.min(toRow - 1, (int) Math.floor((crownY + ry - oy) / stride));
        for (int c = c0; c <= c1; c++) {
            float dy = oy + c * stride - crownY;
            for (int b = b0; b <= b1; b++) {
                float dz = oz + b * stride - pz;
                for (int a = a0; a <= a1; a++) {
                    float dx = ox + a * stride - px;
                    float d = (dx * dx + dz * dz) / (radius * radius) + dy * dy / (ry * ry);
                    if (d <= 1f && (d <= 0.4f || (mix(mix(hash, a * 31 + b), c) & 3) != 0)) {
                        setCell(out, n, fromRow, toRow, a, b, c, VoxelType.LEAVES, false);
                    }
                }
            }
        }
        int an = Math.round((px - ox) / (float) stride);
        int bn = Math.round((pz - oz) / (float) stride);
        if (unit(mix(hash, 0xC0), 0) * stride * stride < 3.14159f * radius * radius) {
            setCell(out, n, fromRow, toRow, an, bn, Math.round((crownY - oy) / (float) stride), VoxelType.LEAVES, false);
        }
        if (unit(mix(hash, 0xC1), 0) * stride < 1.3f * thick) {
            int lo = Math.min(ground + dir, crownY - dir);
            int hi = Math.max(ground + dir, crownY - dir);
            int t0 = Math.max(fromRow, (int) Math.ceil((lo - oy) / (float) stride));
            int t1 = Math.min(toRow - 1, Math.floorDiv(hi - oy, stride));
            for (int c = t0; c <= t1; c++) {
                setCell(out, n, fromRow, toRow, an, bn, c, VoxelType.WOOD, true);
            }
        }
    }

    /** Sets grid cell (a, b, c) to {@code type} if it is in the grid and air (or leaves, when allowed). */
    private static void setCell(byte[] out, int n, int fromRow, int toRow, int a, int b, int c,
                                VoxelType type, boolean overwriteLeaves) {
        if (a < 0 || a >= n || b < 0 || b >= n || c < fromRow || c >= toRow) {
            return;
        }
        int i = (c * n + b) * n + a;
        byte cur = out[i];
        if (cur == VoxelType.AIR.id() || overwriteLeaves && cur == VoxelType.LEAVES.id()) {
            out[i] = type.id();
        }
    }

    /**
     * A tree rooted on the block at {@code ground}, growing up ({@code dir} 1) or hanging down
     * (-1): a thin trunk and a wide, flat crown.
     */
    private static void drawTree(byte[] out, int ox, int oy, int oz, int n, int fromRow, int toRow,
                                 int px, int ground, int pz, int dir, int trunk, int thick, float radius, int hash) {
        int crownY = ground + dir * trunk;
        int lo = Math.min(ground, crownY) - (int) radius - 1;
        int hi = Math.max(ground, crownY) + (int) radius + 1;
        if (hi < oy + fromRow || lo > oy + toRow - 1) {
            return;
        }
        for (int k = 1; k < trunk; k++) {
            int y = ground + dir * k;
            for (int tz = 0; tz < thick; tz++) {
                for (int tx = 0; tx < thick; tx++) {
                    set(out, ox, oy, oz, n, fromRow, toRow, px + tx, y, pz + tz, VoxelType.WOOD, true);
                }
            }
        }
        int ri = (int) Math.ceil(radius);
        float ry = radius * 0.45f;
        int ryi = (int) Math.ceil(ry);
        for (int dy = -ryi; dy <= ryi; dy++) {
            for (int dz = -ri; dz <= ri; dz++) {
                for (int dx = -ri; dx <= ri; dx++) {
                    float d = (dx * dx + dz * dz) / (radius * radius) + (dy * dy) / (ry * ry);
                    if (d > 1f) {
                        continue;
                    }
                    if (d > 0.55f && (mix(mix(hash, dx * 31 + dz), dy) & 3) == 0) {
                        continue;
                    }
                    set(out, ox, oy, oz, n, fromRow, toRow, px + dx, crownY + dy, pz + dz, VoxelType.LEAVES, false);
                }
            }
        }
    }

    private static void set(byte[] out, int ox, int oy, int oz, int n, int fromRow, int toRow,
                            int x, int y, int z, VoxelType type, boolean overwriteLeaves) {
        int a = x - ox;
        int b = z - oz;
        int c = y - oy;
        if (a < 0 || a >= n || b < 0 || b >= n || c < fromRow || c >= toRow) {
            return;
        }
        int i = (c * n + b) * n + a;
        byte cur = out[i];
        if (cur == VoxelType.AIR.id() || overwriteLeaves && cur == VoxelType.LEAVES.id()) {
            out[i] = type.id();
        }
    }

    // ------------------------------------------------------------------ hashing

    private static int ceilDiv(int a, int b) {
        return -Math.floorDiv(-a, b);
    }

    /** Ten bits of h from bit {@code shift}, as 0..1. */
    static float unit(int h, int shift) {
        return (h >>> shift & 1023) / 1023f;
    }

    static int mix(int a, int b) {
        int h = a * 0x27d4eb2d ^ b * 0x165667b1;
        h ^= h >>> 15;
        h *= 0x85ebca6b;
        h ^= h >>> 13;
        return h;
    }
}
