package com.example.abyss.world.gen.island;

import com.badlogic.gdx.utils.IntArray;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.LayerGenerator;
import com.example.abyss.world.gen.gardens.Floaters;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.gen.FineShapes;
import com.example.abyss.world.voxel.VoxelType;

/**
 * Fills every block above {@link IslandShape#FLOOR_Y} from the {@link IslandShape}: ground,
 * pit, sea and trees: the generator of the Surface, The Edge and Forest Depths. Chunks come from
 * {@link #generate}, distant terrain from {@link #sample}, which calls {@link #typeAt} at a
 * coarse stride.
 * <p>
 * Each block of ground gets its material from its column's height and slope:
 * <ul>
 *   <li>in the pit: open air, ledges (grass over dirt over rock, see
 *       {@link IslandShape#ledge}), caves in the wall behind them ({@link IslandShape#cave})
 *       and, in Forest Depths, vines down the wall;</li>
 *   <li>under the sea: sand in the shallows, rock deeper down;</li>
 *   <li>steep or high ground: bare rock (tan and ochre bands);</li>
 *   <li>low, gentle ground by the sea: sand;</li>
 *   <li>anywhere else: grass over three blocks of dirt over rock.</li>
 * </ul>
 * Not thread-safe: one per generator.
 */
public final class IslandProcessor implements LayerGenerator {

    private static final int SIZE = VoxelData.SIZE;
    private static final int PAD = SIZE + 2;
    private static final int TREE_CELL = 7;
    private static final float TREE_MAX_CHANCE = 0.55f;
    /** Furthest behind the pit's mean wall that the pit changes anything: its grottos. */
    private static final float PIT_REACH = IslandShape.GROTTO_MAX_DEPTH + 10f;

    /** One column's values; reused. */
    public static final class Column {
        int x;
        int z;
        float h;
        int top;
        float slope;
        float r;
        float pitR;
        float trees;
        boolean rocky;
        /** Unit direction from the axis, and its angle in radians. */
        float dx;
        float dz;
        float angle;
        /** Ledge reach and top per ledge level, filled in when first needed (bit k of ledgesKnown). */
        final float[] ledgeReach = new float[IslandShape.LEDGES];
        final float[] ledgeTop = new float[IslandShape.LEDGES];
        int ledgesKnown;
        float ledgeSurface;

        /** Ground height: the top of the highest solid block is at floor(height). */
        public float height() {
            return h;
        }
    }

    private final IslandShape shape;
    private final Floaters floaters;
    private final int seed;

    /** Heights of the chunk's columns plus a one-block border, for slopes. */
    private final float[] heights = new float[PAD * PAD];
    private final Column[] columns = new Column[SIZE * SIZE];
    private final Column scratch = new Column();

    /** Small direct-mapped cache of chunk column heights: a column of chunks shares them. */
    private static final int CACHE_SLOTS = 64;
    private final long[] cacheKeys = new long[CACHE_SLOTS];
    private final float[][] cacheHeights = new float[CACHE_SLOTS][];

    /** The island's water (lakes, streams, waterfalls), stamped in after the ground; null while working it out. */
    private final IslandWater.Hydrology water;

    public IslandProcessor(long seed) {
        this(seed, true);
    }

    /** @param withWater false only while {@link IslandWater} works out the water from the bare island */
    IslandProcessor(long seed, boolean withWater) {
        this.water = withWater ? IslandWater.forSeed(seed) : null;
        this.shape = new IslandShape(seed);
        this.floaters = new Floaters(seed);
        this.seed = shape.seed();
        for (int i = 0; i < columns.length; i++) {
            columns[i] = new Column();
        }
        java.util.Arrays.fill(cacheKeys, Long.MIN_VALUE);
    }

    public IslandShape shape() {
        return shape;
    }

    // ------------------------------------------------------------------ chunks

    @Override
    public void generate(VoxelData data, int baseX, int baseY, int baseZ, int fromRow, int toRow) {
        int yStart = Math.max(fromRow, IslandShape.FLOOR_Y + 1 - baseY);
        if (yStart >= toRow) {
            return;
        }
        fillHeights(baseX, baseZ);
        byte[] blocks = data.getBlocks();
        for (int lz = 0; lz < SIZE; lz++) {
            for (int lx = 0; lx < SIZE; lx++) {
                Column c = columns[lz * SIZE + lx];
                int p = (lz + 1) * PAD + (lx + 1);
                describe(c, baseX + lx, baseZ + lz, heights[p],
                        heights[p - 1], heights[p + 1], heights[p - PAD], heights[p + PAD], 1f);
                for (int ly = yStart; ly < toRow; ly++) {
                    blocks[(ly << 10) | (lz << 5) | lx] = typeAt(c, baseY + ly, 1).id();
                }
            }
        }
        placeTrees(blocks, baseX, baseY, baseZ);
        floaters.stamp(blocks, baseX, baseY, baseZ, 1, SIZE, yStart, toRow);
        if (water != null) {
            IslandWater.stamp(water, shape, blocks, baseX, baseY, baseZ, yStart, toRow);
        }
    }

    private void fillHeights(int baseX, int baseZ) {
        long key = ((long) baseX << 32) ^ (baseZ & 0xFFFFFFFFL);
        int slot = (int) ((baseX / SIZE * 31L + baseZ / SIZE) & (CACHE_SLOTS - 1));
        if (cacheKeys[slot] == key) {
            System.arraycopy(cacheHeights[slot], 0, heights, 0, heights.length);
            return;
        }
        for (int j = 0; j < PAD; j++) {
            for (int i = 0; i < PAD; i++) {
                heights[j * PAD + i] = shape.height(baseX - 1 + i, baseZ - 1 + j);
            }
        }
        if (cacheHeights[slot] == null) {
            cacheHeights[slot] = new float[heights.length];
        }
        System.arraycopy(heights, 0, cacheHeights[slot], 0, heights.length);
        cacheKeys[slot] = key;
    }

    /** Columns for {@link #sample}, reused between calls. */
    private final Column[] sampleColumns = new Column[34 * 34];

    @Override
    public int sample(int baseX, int baseY, int baseZ, int stride, int n, int fromRow, int toRow, byte[] out) {
        fillColumns(sampleColumns, LayerGenerator.sampleCoord(baseX, stride, 0),
                LayerGenerator.sampleCoord(baseZ, stride, 0), stride, n);
        for (int ry = fromRow; ry < toRow; ry++) {
            int wy = LayerGenerator.sampleCoord(baseY, stride, ry);
            int i = ry * n * n;
            for (int col = 0; col < n * n; col++, i++) {
                out[i] = typeAt(sampleColumns[col], wy, stride).id();
            }
        }
        floaters.stamp(out, LayerGenerator.sampleCoord(baseX, stride, 0), LayerGenerator.sampleCoord(baseY, stride, 0),
                LayerGenerator.sampleCoord(baseZ, stride, 0), stride, n, fromRow, toRow);
        if (water != null) {
            for (int col = 0; col < n * n; col++) {
                Column c = sampleColumns[col];
                sampleStreams(c, col, baseY, stride, n, fromRow, toRow, out);
                int top = water.lakeTop(c.x, c.z);
                if (top == Integer.MIN_VALUE || top <= c.top) {
                    continue;
                }
                for (int ry = fromRow; ry < toRow; ry++) {
                    int wy = LayerGenerator.sampleCoord(baseY, stride, ry);
                    if (wy > c.top && wy <= top) {
                        out[ry * n * n + col] = VoxelType.WATER.id();
                    }
                }
            }
        }
        int visible = 0;
        for (int i = fromRow * n * n; i < toRow * n * n; i++) {
            if (VoxelType.isVisible(out[i])) {
                visible++;
            }
        }
        return visible;
    }

    /** Turns the ground of a distant column to water where a stream runs over it, so streams don't appear only close by. */
    private void sampleStreams(Column c, int col, int baseY, int stride, int n, int fromRow, int toRow, byte[] out) {
        IntArray levels = water.streamsAt(c.x, c.z, stride);
        if (levels == null) {
            return;
        }
        // The voxel's middle can stand well above or below the stream in it on a slope.
        int near = 6 + 2 * stride;
        for (int i = 0; i < levels.size; i++) {
            for (int ry = toRow - 1; ry >= fromRow; ry--) {
                int wy = LayerGenerator.sampleCoord(baseY, stride, ry);
                if (Math.abs(wy - levels.get(i)) <= near && VoxelType.isSolid(typeAt(c, wy, stride).id())
                        && !VoxelType.isSolid(typeAt(c, wy + stride, stride).id())) {
                    out[ry * n * n + col] = VoxelType.WATER.id();
                    break;
                }
            }
        }
    }

    // ------------------------------------------------------------------ columns

    /**
     * The column at (x, z) for distant terrain, with its slope measured over {@code stride}
     * blocks. The returned object is reused by the next call.
     */
    public Column column(int x, int z, int stride) {
        int s = Math.max(1, stride / 2);
        describe(scratch, x, z, shape.height(x, z),
                shape.height(x - s, z), shape.height(x + s, z),
                shape.height(x, z - s), shape.height(x, z + s), s);
        Column copy = new Column();
        copyInto(scratch, copy);
        return copy;
    }

    private float[] gridHeights = new float[0];

    /**
     * Fills {@code out} with the n × n columns at {@code (x0 + i * stride, z0 + j * stride)}
     * (index j * n + i), for distant terrain: one height per column, slopes from the
     * neighbours. Allocates the columns that are missing.
     */
    public void fillColumns(Column[] out, int x0, int z0, int stride, int n) {
        int m = n + 2;
        if (gridHeights.length < m * m) {
            gridHeights = new float[m * m];
        }
        for (int j = 0; j < m; j++) {
            for (int i = 0; i < m; i++) {
                gridHeights[j * m + i] = shape.height(x0 + (i - 1) * stride, z0 + (j - 1) * stride);
            }
        }
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                Column c = out[j * n + i];
                if (c == null) {
                    c = out[j * n + i] = new Column();
                }
                int p = (j + 1) * m + (i + 1);
                describe(c, x0 + i * stride, z0 + j * stride, gridHeights[p],
                        gridHeights[p - 1], gridHeights[p + 1], gridHeights[p - m], gridHeights[p + m], stride);
            }
        }
    }

    private static void copyInto(Column a, Column b) {
        b.x = a.x;
        b.z = a.z;
        b.h = a.h;
        b.top = a.top;
        b.slope = a.slope;
        b.r = a.r;
        b.pitR = a.pitR;
        b.trees = a.trees;
        b.rocky = a.rocky;
        b.dx = a.dx;
        b.dz = a.dz;
        b.angle = a.angle;
        b.ledgesKnown = a.ledgesKnown;
        b.ledgeSurface = a.ledgeSurface;
        System.arraycopy(a.ledgeReach, 0, b.ledgeReach, 0, a.ledgeReach.length);
        System.arraycopy(a.ledgeTop, 0, b.ledgeTop, 0, a.ledgeTop.length);
    }

    private void describe(Column c, int x, int z, float h, float hxm, float hxp, float hzm, float hzp, float spacing) {
        c.x = x;
        c.z = z;
        c.h = h;
        c.top = (int) Math.floor(h);
        float gx = (hxp - hxm) / (2f * spacing);
        float gz = (hzp - hzm) / (2f * spacing);
        c.slope = (float) Math.sqrt(gx * gx + gz * gz);
        c.r = (float) Math.sqrt((double) x * x + (double) z * z);
        float inv = 1f / Math.max(c.r, 1f);
        c.dx = x * inv;
        c.dz = z * inv;
        c.angle = (float) Math.atan2(z, x);
        c.pitR = shape.pitRadius(c.dx, c.dz);
        c.ledgesKnown = 0;
        c.ledgeSurface = c.r < c.pitR + 40f ? shape.ledgeSurface(x, z) : 0f;
        c.rocky = c.top >= IslandShape.SEA_LEVEL && (c.slope > 1.25f || c.top > 560);
        float trees = 0f;
        boolean land = c.top >= IslandShape.SEA_LEVEL + 3 && !c.rocky;
        if (land && c.r > c.pitR + 25f) {
            trees = shape.forest(x, z)
                    * (1f - IslandShape.smoothstep(0.35f, 0.6f, c.slope))
                    * IslandShape.smoothstep(3f, 9f, c.top)
                    * (1f - IslandShape.smoothstep(420f, 520f, c.top));
            if (c.r < c.pitR + IslandShape.RING_WIDTH) {
                trees *= 0.35f; // the ring stays fairly open for the town
            }
        }
        c.trees = trees;
    }

    /**
     * The block at height {@code y} of column {@code c}. {@code stride} is the size of a
     * distant-terrain voxel (1 for chunks): the top {@code stride} blocks count as the surface,
     * and from 2 up, forest shows as leaves on the ground.
     */
    public VoxelType typeAt(Column c, int y, int stride) {
        if (y > c.top) {
            return y < IslandShape.SEA_LEVEL ? VoxelType.SEA : VoxelType.AIR;
        }
        if (c.r < c.pitR + PIT_REACH) {
            VoxelType pit = pitBlock(c, y, stride);
            if (pit != null) {
                return pit;
            }
        }
        int depth = c.top - y;
        if (c.top < IslandShape.SEA_LEVEL) {
            if (depth < Math.max(3, stride)) {
                return c.top >= -45 ? VoxelType.SAND : shape.rock(c.x, y, c.z);
            }
            return shape.rock(c.x, y, c.z);
        }
        if (c.rocky) {
            return shape.rock(c.x, y, c.z);
        }
        if (c.top <= IslandShape.SEA_LEVEL + 2 && c.slope < 0.5f) {
            return depth < Math.max(4, stride) ? VoxelType.SAND : shape.rock(c.x, y, c.z);
        }
        if (depth < stride || depth == 0) {
            return stride > 1 && c.trees > 0.3f ? VoxelType.LEAVES : VoxelType.GRASS;
        }
        if (depth < 4) {
            return VoxelType.DIRT;
        }
        return shape.rock(c.x, y, c.z);
    }

    // ------------------------------------------------------------------ the pit

    /**
     * The block at height {@code y} of a column near the pit: air, a ledge's block or a vine; or
     * null where it is the wall's rock, which the ground rules below decide.
     */
    private VoxelType pitBlock(Column c, int y, int stride) {
        float edge = IslandShape.wallRadius(y, c.pitR);
        if (c.r > edge + PIT_REACH) {
            return null;
        }
        float out = c.r < edge - 40f ? -40f : c.r > edge + 40f ? 40f : shape.wallDepth(c.x, y, c.z, c.r, c.pitR);
        if (out >= 0f) {
            // Caves are too small to show in distant terrain.
            if (stride == 1 && wallCave(c, y, c.r - edge)) {
                return VoxelType.AIR;
            }
            if (out < Math.max(1.5f, stride) && shape.vineCurtain(c.dx, c.dz, y)) {
                return VoxelType.VINE;
            }
            return null;
        }
        VoxelType ledge = ledgeBlock(c, y, edge - c.r, stride);
        if (ledge != null) {
            return ledge;
        }
        return stride == 1 ? hanging(c, y, edge - c.r) : VoxelType.AIR;
    }

    /** Share of columns under a ledge in Forest Depths with a vine or root hanging from it. */
    private static final float HANGING_SHARE = 0.2f;

    /**
     * A vine or root hanging from the underside of a ledge in Forest Depths, at height y of a
     * column {@code s} blocks in from the mean wall, or open air. They get longer with depth,
     * from a few blocks under the top terraces to about 50 at the funnel's foot, so going down
     * the forest the hanging growth of the gardens below sets in.
     */
    private VoxelType hanging(Column c, int y, float s) {
        if (y > Layer.FOREST_DEPTHS.getYStart() + 40 || s < 0f) {
            return VoxelType.AIR;
        }
        int h = IslandShape.mix(IslandShape.mix(seed, c.x, 0x4A6), c.z);
        if (((h >>> 4) & 1023) >= HANGING_SHARE * 1023f) {
            return VoxelType.AIR;
        }
        float u = ((h >>> 14) & 1023) / 1023f;
        int kFirst = Math.max(0, (int) Math.ceil((IslandShape.LEDGE_FIRST - (y + 260f)) / IslandShape.LEDGE_SPACING));
        int kLast = Math.min(IslandShape.LEDGES - 1, Math.floorDiv(IslandShape.LEDGE_FIRST + 60 - y, IslandShape.LEDGE_SPACING));
        for (int k = kFirst; k <= kLast; k++) {
            knowLedge(c, k);
            float reach = c.ledgeReach[k];
            if (reach < 20f || s > 0.8f * reach) {
                continue;
            }
            float top = ledgeTopAt(c, k, s);
            float underside = top - IslandShape.ledgeThickness(reach) * (float) Math.sqrt(1f - s / reach);
            float deep = IslandShape.smoothstep(Layer.FOREST_DEPTHS.getYStart() + 40, IslandShape.FLOOR_Y + 60, top);
            float length = 3f + u * (5f + 45f * deep);
            if (y < underside + 6f && y >= underside - length) {
                return (h >>> 28) == 0 ? VoxelType.WOOD : VoxelType.VINE;
            }
        }
        return VoxelType.AIR;
    }

    /** First and last ledge levels whose rock can reach height y. */
    private static int firstLedge(int y) {
        int k = (int) Math.ceil((IslandShape.LEDGE_FIRST - (y + IslandShape.LEDGE_MAX_DROP + 3f)) / IslandShape.LEDGE_SPACING);
        return Math.max(0, k);
    }

    private static int lastLedge(int y) {
        if (y > IslandShape.LEDGE_FIRST + IslandShape.LEDGE_MAX_RISE + 3f) {
            return -1;
        }
        int k = Math.floorDiv(IslandShape.LEDGE_FIRST + (int) IslandShape.LEDGE_TILT + 15 - y, IslandShape.LEDGE_SPACING);
        return Math.min(IslandShape.LEDGES - 1, Math.max(0, k));
    }

    private final float[] ledgeOut = new float[2];

    private void knowLedge(Column c, int k) {
        if ((c.ledgesKnown & (1 << k)) == 0) {
            shape.ledge(k, c.angle, c.dx, c.dz, c.pitR, ledgeOut);
            c.ledgeReach[k] = ledgeOut[0];
            c.ledgeTop[k] = ledgeOut[1] + c.ledgeSurface;
            c.ledgesKnown |= 1 << k;
        }
    }

    /**
     * Whether a grotto or a cave has cut the wall's rock at height y of column c, {@code into}
     * blocks behind the wall's mean surface. Tunnels are widened just above a ledge's top, so
     * more of them open onto the ledges.
     */
    private boolean wallCave(Column c, int y, float into) {
        int last = lastLedge(y);
        float boost = 0f;
        for (int k = Math.max(0, last - 2); k <= last; k++) {
            knowLedge(c, k);
            if (shape.grotto(k, c.angle, c.r, into, y, c.ledgeTop[k])) {
                return true;
            }
            float above = y - c.ledgeTop[k];
            if (c.ledgeReach[k] > 20f && above > -2f && above < 14f) {
                boost = 1f;
            }
        }
        return shape.cave(c.x, y, c.z, into, boost);
    }

    /** Height of ledge k's top at a column {@code s} blocks in from the wall. */
    private static float ledgeTopAt(Column c, int k, float s) {
        return c.ledgeTop[k] - 0.04f * Math.max(s, 0f);
    }

    /** The ledge block at height y, {@code s} blocks in from the mean wall, or null. */
    private VoxelType ledgeBlock(Column c, int y, float s, int stride) {
        if (s > IslandShape.LEDGE_MAX_REACH + 12f) {
            return null;
        }
        int last = lastLedge(y);
        for (int k = firstLedge(y); k <= last; k++) {
            knowLedge(c, k);
            float reach = c.ledgeReach[k];
            if (reach <= 1f || s > reach + 12f) {
                continue;
            }
            float top = ledgeTopAt(c, k, s);
            float d = top - y;
            float lim = IslandShape.ledgeProfile(reach, d);
            if (lim < 0f) {
                continue;
            }
            if (Math.abs(s - lim) < 10f) {
                lim += 9f * shape.ledgeRoughness(c.x, y, c.z);
            }
            if (s >= lim) {
                continue;
            }
            int depth = (int) Math.floor(top) - y;
            if (depth < Math.max(1, stride)) {
                return stride > 1 && y < Layer.FOREST_DEPTHS.getYStart() ? VoxelType.LEAVES : VoxelType.GRASS;
            }
            if (depth < 4) {
                return VoxelType.DIRT;
            }
            return shape.rock(c.x, y, c.z);
        }
        return null;
    }

    // ------------------------------------------------------------------ trees

    private void placeTrees(byte[] blocks, int baseX, int baseY, int baseZ) {
        int reach = 4;
        int c0x = Math.floorDiv(baseX - reach, TREE_CELL);
        int c1x = Math.floorDiv(baseX + SIZE - 1 + reach, TREE_CELL);
        int c0z = Math.floorDiv(baseZ - reach, TREE_CELL);
        int c1z = Math.floorDiv(baseZ + SIZE - 1 + reach, TREE_CELL);
        for (int cz = c0z; cz <= c1z; cz++) {
            for (int cx = c0x; cx <= c1x; cx++) {
                int hash = IslandShape.mix(seed, cx, cz);
                float chance = ((hash >>> 20) & 1023) / 1023f;
                if (chance >= TREE_MAX_CHANCE) {
                    continue;
                }
                int px = cx * TREE_CELL + (hash >>> 4) % TREE_CELL;
                int pz = cz * TREE_CELL + (hash >>> 12) % TREE_CELL;
                Column c = treeColumn(px, pz, baseX, baseZ);
                if (chance >= c.trees * TREE_MAX_CHANCE) {
                    continue;
                }
                if (water != null && water.touches(px, c.top, pz)) {
                    continue; // in the water or on its bank
                }
                int trunk = 4 + (hash >>> 25) % 4;
                float radius = 2.3f + ((hash >>> 28) & 3) * 0.45f;
                drawTree(blocks, baseX, baseY, baseZ, px, c.top, pz, trunk, 1, radius, hash);
            }
        }
        placeLedgeTrees(blocks, baseX, baseY, baseZ);
    }

    /**
     * Trees on the pit's ledges: a few on The Edge's, and a dense forest of big trees with
     * thick trunks on those of Forest Depths.
     */
    private void placeLedgeTrees(byte[] blocks, int baseX, int baseY, int baseZ) {
        int reach = 12;
        int c0x = Math.floorDiv(baseX - reach, TREE_CELL);
        int c1x = Math.floorDiv(baseX + SIZE - 1 + reach, TREE_CELL);
        int c0z = Math.floorDiv(baseZ - reach, TREE_CELL);
        int c1z = Math.floorDiv(baseZ + SIZE - 1 + reach, TREE_CELL);
        // Ledge tops that could hold a tree reaching into this chunk.
        int kFirst = firstLedge(baseY + SIZE + 20);
        int kLast = lastLedge(baseY - 50);
        if (kFirst > kLast) {
            return;
        }
        for (int cz = c0z; cz <= c1z; cz++) {
            for (int cx = c0x; cx <= c1x; cx++) {
                int hash = IslandShape.mix(IslandShape.mix(seed, 0x1ED6E), cx, cz);
                int px = cx * TREE_CELL + (hash >>> 4) % TREE_CELL;
                int pz = cz * TREE_CELL + (hash >>> 12) % TREE_CELL;
                float r = (float) Math.sqrt((double) px * px + (double) pz * pz);
                if (r > IslandShape.PIT_RADIUS * 1.1f) {
                    continue;
                }
                Column c = treeColumn(px, pz, baseX, baseZ);
                float chanceRoll = ((hash >>> 20) & 1023) / 1023f;
                for (int k = kFirst; k <= kLast; k++) {
                    knowLedge(c, k);
                    float ledge = c.ledgeReach[k];
                    if (ledge < 20f) {
                        continue;
                    }
                    int level = IslandShape.ledgeLevel(k);
                    float s = IslandShape.wallRadius(level, c.pitR) - c.r;
                    if (s < 0f || s > ledge * 0.85f - 8f) {
                        continue;
                    }
                    int ground = (int) Math.floor(ledgeTopAt(c, k, s));
                    boolean forest = ground < Layer.FOREST_DEPTHS.getYStart();
                    if (chanceRoll >= (forest ? 0.75f : 0.2f)) {
                        continue;
                    }
                    if (shape.wallDepth(px, ground + 1, pz, c.r, c.pitR) >= 0f) {
                        continue; // under the wall's overhang
                    }
                    if (water != null && (water.touches(px, ground, pz) || water.touches(px + 2, ground, pz + 2))) {
                        continue; // in the water or on its bank
                    }
                    int trunk;
                    int thick;
                    float radius;
                    if (forest) {
                        // The deeper, the bigger: towards the funnel's foot gravity starts to thin
                        // (see Floaters) and the trees grow tall and broad.
                        float deep = IslandShape.smoothstep(Layer.FOREST_DEPTHS.getYStart(), IslandShape.FLOOR_Y + 60, ground);
                        trunk = 9 + (hash >>> 25) % 10 + (int) (16f * deep);
                        thick = deep > 0.55f ? 3 : (hash & 1) == 0 ? 2 : 1;
                        radius = 3.8f + ((hash >>> 28) & 3) * 0.8f + 2.5f * deep;
                    } else {
                        trunk = 4 + (hash >>> 25) % 4;
                        thick = 1;
                        radius = 2.3f + ((hash >>> 28) & 3) * 0.45f;
                    }
                    drawTree(blocks, baseX, baseY, baseZ, px, ground, pz, trunk, thick, radius, hash);
                }
            }
        }
    }

    /**
     * A tree standing on the block at {@code ground}: a round trunk about {@code thick} blocks
     * across, flaring at its foot, with buttress roots when thick, built of quarter-block cubes
     * ({@link FineShapes}); and a ragged round crown.
     */
    private static void drawTree(byte[] blocks, int baseX, int baseY, int baseZ, int px, int ground, int pz,
                                 int trunk, int thick, float radius, int hash) {
        int crownY = ground + trunk;
        if (ground - 2 > baseY + SIZE - 1 || crownY + radius + 1 < baseY) {
            return;
        }
        float tx = px + thick * 0.5f;
        float tz = pz + thick * 0.5f;
        float rt = 0.36f + 0.48f * (thick - 1) + 0.06f * ((hash >>> 8) & 3);
        float foot = ground + 1f;
        float flare = Math.min(1.6f, 0.9f + 0.25f * thick);
        FineShapes.fill(blocks, baseX, baseY, baseZ, 1, SIZE, 0, SIZE,
                tx - rt * 2.2f, foot - 0.5f, tz - rt * 2.2f, tx + rt * 2.2f, crownY, tz + rt * 2.2f,
                (x, y, z) -> {
                    // Thicker at the foot, a little thinner up the trunk.
                    float up = Math.max(0f, y - foot);
                    float r = rt * (1f + flare * (float) Math.exp(-up / (0.6f + 0.35f * thick)) - 0.15f * up / trunk);
                    return Math.max((float) Math.hypot(x - tx, z - tz) - r, Math.max(foot - 0.5f - y, y - crownY));
                },
                VoxelType.WOOD, FineShapes.OVER_LEAVES);
        if (thick > 1) {
            // Buttress roots running out and down into the ground.
            int roots = 3 + ((hash >>> 6) & 1);
            float turn = ((hash >>> 14) & 255) / 255f * 6.283f;
            for (int k = 0; k < roots; k++) {
                float a = turn + k * 6.283f / roots + 0.4f * (((hash >>> (k * 3)) & 7) / 7f - 0.5f);
                float out = rt * (2.0f + 0.5f * (((hash >>> (k * 5 + 2)) & 3) / 3f));
                float ex = tx + (float) Math.cos(a) * out;
                float ez = tz + (float) Math.sin(a) * out;
                float sx = tx + (float) Math.cos(a) * rt * 0.6f;
                float sz = tz + (float) Math.sin(a) * rt * 0.6f;
                float top = foot + rt * 1.3f;
                float ra = rt * 0.42f;
                FineShapes.fill(blocks, baseX, baseY, baseZ, 1, SIZE, 0, SIZE,
                        Math.min(sx, ex) - ra, foot - 1f, Math.min(sz, ez) - ra,
                        Math.max(sx, ex) + ra, top + ra, Math.max(sz, ez) + ra,
                        (x, y, z) -> FineShapes.rod(x, y, z, sx, top, sz, ra, ex, foot - 0.6f, ez, 0.15f),
                        VoxelType.WOOD, FineShapes.OVER_LEAVES);
            }
        }
        int ri = (int) Math.ceil(radius);
        float ry = radius * 0.85f;
        for (int dy = -ri; dy <= ri; dy++) {
            for (int dz = -ri; dz <= ri; dz++) {
                for (int dx = -ri; dx <= ri; dx++) {
                    float d = (dx * dx + dz * dz) / (radius * radius) + (dy * dy) / (ry * ry);
                    if (d > 1f) {
                        continue;
                    }
                    if (d > 0.6f && (IslandShape.mix(hash, dx * 31 + dz, dy) & 3) == 0) {
                        continue; // ragged edge
                    }
                    set(blocks, px + dx - baseX, crownY + dy - baseY, pz + dz - baseZ, VoxelType.LEAVES, false);
                }
            }
        }
    }

    /** The column under a tree, from the chunk's own columns when it is inside the chunk. */
    private Column treeColumn(int x, int z, int baseX, int baseZ) {
        int lx = x - baseX;
        int lz = z - baseZ;
        if (lx >= 0 && lx < SIZE && lz >= 0 && lz < SIZE) {
            return columns[lz * SIZE + lx];
        }
        describe(scratch, x, z, shape.height(x, z),
                shape.height(x - 1, z), shape.height(x + 1, z),
                shape.height(x, z - 1), shape.height(x, z + 1), 1f);
        return scratch;
    }

    private static void set(byte[] blocks, int lx, int ly, int lz, VoxelType type, boolean overwrite) {
        if (lx < 0 || lx >= SIZE || ly < 0 || ly >= SIZE || lz < 0 || lz >= SIZE) {
            return;
        }
        int i = (ly << 10) | (lz << 5) | lx;
        byte cur = blocks[i];
        if (overwrite ? cur == VoxelType.AIR.id() || cur == VoxelType.LEAVES.id() : cur == VoxelType.AIR.id()) {
            blocks[i] = type.id();
        }
    }
}
