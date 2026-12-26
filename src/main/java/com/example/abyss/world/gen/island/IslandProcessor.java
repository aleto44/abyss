package com.example.abyss.world.gen.island;

import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.IntSet;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.LayerGenerator;
import com.example.abyss.world.gen.Strands;
import com.example.abyss.world.gen.gardens.Floaters;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.gen.FineShapes;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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
    private static final int TREE_CELL = 7;
    private static final float TREE_MAX_CHANCE = 0.88f;
    /** The coarsest voxels single trees show in; past it a forest is a canopy in whole voxels. */
    private static final int TREE_MAX_STRIDE = 16;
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
        /** What hangs here (see strand), for voxels of size strandStride; 0: not looked up. */
        int strand;
        int strandStride;
        float ledgeSurface;
        /** How far the rock's bands are shifted here; NaN until first needed. */
        float bandShift;

        /** Sets the position, height and slope and what follows from them, and forgets what was looked up. */
        void place(int x, int z, float h, float slope) {
            this.x = x;
            this.z = z;
            this.h = h;
            this.slope = slope;
            top = (int) Math.floor(h);
            r = (float) Math.sqrt((double) x * x + (double) z * z);
            float inv = 1f / Math.max(r, 1f);
            dx = x * inv;
            dz = z * inv;
            rocky = top >= IslandShape.SEA_LEVEL && (slope > 1.25f || top > 560);
            ledgesKnown = 0;
            strandStride = 0;
            bandShift = Float.NaN;
        }

        /** Ground height: the top of the highest solid block is at floor(height). */
        public float height() {
            return h;
        }
    }

    private final IslandShape shape;
    private final Floaters floaters;
    private final int seed;
    private final long worldSeed;

    private final Column[] columns = new Column[SIZE * SIZE];
    private final Column scratch = new Column();

    /** The grid of the columns last filled, which also keeps the columns just outside it. */
    private ColumnGrid grid;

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
        this.worldSeed = seed;
        for (int i = 0; i < columns.length; i++) {
            columns[i] = new Column();
        }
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
        fillColumns(columns, baseX, baseZ, 1, SIZE);
        byte[] blocks = data.getBlocks();
        for (int lz = 0; lz < SIZE; lz++) {
            for (int lx = 0; lx < SIZE; lx++) {
                Column c = columns[lz * SIZE + lx];
                for (int ly = yStart; ly < toRow; ly++) {
                    blocks[(ly << 10) | (lz << 5) | lx] = typeAt(c, baseY + ly, 1).id();
                }
            }
        }
        if (water != null) {
            // Before the trees, for what the streams cut off falls away; and again after them, over the trees.
            IslandWater.stampStreams(water, shape, blocks, baseX, baseY, baseZ, yStart, toRow, false);
        }
        dropCrumbs(blocks, baseX, baseY, baseZ, yStart, toRow, null);
        placeTrees(blocks, baseX, baseY, baseZ);
        floaters.stamp(blocks, baseX, baseY, baseZ, 1, SIZE, yStart, toRow);
        if (water != null) {
            IslandWater.stamp(water, shape, blocks, baseX, baseY, baseZ, yStart, toRow);
            if (Town.possible(worldSeed, baseX, baseY + yStart, baseZ, SIZE, baseY + toRow)) {
                System.arraycopy(blocks, 0, natural, 0, blocks.length);
                Town.forSeed(worldSeed).stamp(blocks, baseX, baseY, baseZ, yStart, toRow, bareIsland(columns));
                if (baseY > ROCKS_FLOAT && !Arrays.equals(blocks, natural)) {
                    dropCrumbs(blocks, baseX, baseY, baseZ, yStart, toRow, natural);
                }
            }
        }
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
        if (stride > 1) { // at full detail only chunks grow trees, in fine blocks
            sampleTrees(out, LayerGenerator.sampleCoord(baseX, stride, 0), LayerGenerator.sampleCoord(baseY, stride, 0),
                    LayerGenerator.sampleCoord(baseZ, stride, 0), stride, n, fromRow, toRow);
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
                    // The voxel at the surface is water even where the bed fills most of it: else lakes shrink from afar.
                    if (wy <= top && (wy > c.top || wy + stride > top)) {
                        out[ry * n * n + col] = VoxelType.WATER.id();
                    }
                }
            }
        }
        if (water != null && townNear(baseX, baseY, baseZ, stride, n)) {
            Town.forSeed(worldSeed).sample(out, LayerGenerator.sampleCoord(baseX, stride, 0), LayerGenerator.sampleCoord(baseY, stride, 0),
                    LayerGenerator.sampleCoord(baseZ, stride, 0), stride, n, fromRow, toRow, bareIsland(sampleColumns));
        }
        int visible = 0;
        for (int i = fromRow * n * n; i < toRow * n * n; i++) {
            if (VoxelType.isVisible(out[i])) {
                visible++;
            }
        }
        return visible;
    }

    private static Town.Ground bareIsland(Column[] of) {
        return new Town.Ground() {
            @Override
            public int top(int column) {
                return of[column].top;
            }

            @Override
            public boolean bare(int column) {
                return of[column].rocky;
            }
        };
    }

    private boolean townNear(int baseX, int baseY, int baseZ, int stride, int n) {
        return Town.possible(worldSeed, baseX - stride, baseY - stride, baseZ - stride, n * stride, baseY + n * stride);
    }

    /** Whether the town or the port has cleared a tree away. */
    private boolean felled(int x, int ground, int z) {
        return water != null && Town.possible(worldSeed, x, ground, z, 1, ground) && Town.forSeed(worldSeed).clear(x, ground, z);
    }

    /** Whether a tree on a ledge gave way to a station or a rope. */
    private boolean cleared(int x, int ground, int z) {
        return water != null && Town.possible(worldSeed, x, ground, z, 1, ground + 40) && Town.forSeed(worldSeed).inTheWay(x, ground, z);
    }

    /** The bare island's column at a place, for {@link #typeAt}. */
    Column column(int x, int z) {
        Column c = new Column();
        describe(c, x, z, shape.height(x, z), shape.height(x - 1, z), shape.height(x + 1, z), shape.height(x, z - 1), shape.height(x, z + 1), 1);
        return c;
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
     * (index j * n + i): one height per column, slopes from the neighbours. Allocates the
     * columns that are missing. Chunks above and below share them through {@link ColumnGrid}.
     */
    public void fillColumns(Column[] out, int x0, int z0, int stride, int n) {
        grid = ColumnGrid.find(worldSeed, x0, z0, stride, n);
        if (grid != null) {
            for (int i = 0; i < n * n; i++) {
                if (out[i] == null) {
                    out[i] = new Column();
                }
                grid.restore(i, out[i]);
            }
            return;
        }
        grid = new ColumnGrid(worldSeed, x0, z0, stride, n);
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
                grid.keep(j * n + i, c);
            }
        }
        grid.publish();
    }

    /** {@link #scratch} as the column at (x, z), just outside the grid last filled, whose spacing is {@code stride}. */
    private Column outsideColumn(int x, int z, int stride) {
        if (!grid.restoreOutside(x, z, scratch)) {
            describe(scratch, x, z, shape.height(x, z),
                    shape.height(x - stride, z), shape.height(x + stride, z),
                    shape.height(x, z - stride), shape.height(x, z + stride), stride);
            grid.keepOutside(scratch);
        }
        return scratch;
    }

    private VoxelType rock(Column c, int y) {
        if (Float.isNaN(c.bandShift)) {
            c.bandShift = shape.bandShift(c.x, c.z);
        }
        return shape.rock(y, c.bandShift);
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
        b.bandShift = a.bandShift;
        System.arraycopy(a.ledgeReach, 0, b.ledgeReach, 0, a.ledgeReach.length);
        System.arraycopy(a.ledgeTop, 0, b.ledgeTop, 0, a.ledgeTop.length);
    }

    private void describe(Column c, int x, int z, float h, float hxm, float hxp, float hzm, float hzp, float spacing) {
        float gx = (hxp - hxm) / (2f * spacing);
        float gz = (hzp - hzm) / (2f * spacing);
        c.place(x, z, h, (float) Math.sqrt(gx * gx + gz * gz));
        c.angle = (float) Math.atan2(z, x);
        c.pitR = shape.pitRadius(c.dx, c.dz);
        c.ledgeSurface = c.r < c.pitR + 40f ? shape.ledgeSurface(x, z) : 0f;
        float trees = 0f;
        boolean land = c.top >= IslandShape.SEA_LEVEL + 3 && !c.rocky;
        if (land && c.r > c.pitR + 25f) {
            trees = shape.forest(x, z, c.r < c.pitR + IslandShape.RING_WIDTH)
                    * (1f - IslandShape.smoothstep(0.35f, 0.6f, c.slope))
                    * IslandShape.smoothstep(3f, 9f, c.top)
                    * (1f - IslandShape.smoothstep(420f, 520f, c.top));
        }
        c.trees = trees;
    }

    /**
     * The block at height {@code y} of column {@code c}. {@code stride} is the size of a
     * distant-terrain voxel (1 for chunks): the top {@code stride} blocks count as the surface,
     * and where voxels are too big for trees ({@link #sampleTrees}), forest shows as leaves on the ground.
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
                return c.top >= -45 ? VoxelType.SAND : rock(c, y);
            }
            return rock(c, y);
        }
        if (c.rocky) {
            return rock(c, y);
        }
        if (c.top <= IslandShape.SEA_LEVEL + 2 && c.slope < 0.5f) {
            return depth < Math.max(4, stride) ? VoxelType.SAND : rock(c, y);
        }
        if (depth < stride || depth == 0) {
            return stride > TREE_MAX_STRIDE && c.trees > 0.3f ? VoxelType.LEAVES : VoxelType.GRASS;
        }
        if (depth < 4) {
            return VoxelType.DIRT;
        }
        return rock(c, y);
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
            // Further off they are too small to show.
            if (stride <= 2 && wallCave(c, y, c.r - edge, out)) {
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
        return hanging(c, y, edge - c.r, stride);
    }

    /** Share of columns under a ledge in Forest Depths with a vine or root hanging from it. */
    private static final float HANGING_SHARE = 0.2f;

    /**
     * A vine or root hanging from the underside of a ledge in Forest Depths, at height y of a
     * column {@code s} blocks in from the mean wall, or open air. They get longer with depth,
     * from a few blocks under the top terraces to about 50 at the funnel's foot, so going down
     * the forest the hanging growth of the gardens below sets in.
     */
    private VoxelType hanging(Column c, int y, float s, int stride) {
        if (y > Layer.FOREST_DEPTHS.getYStart() + 40 || s < 0f) {
            return VoxelType.AIR;
        }
        if (c.strandStride != stride) {
            c.strandStride = stride;
            c.strand = Strands.longest(c.x, c.z, stride, this::strand);
        }
        if (c.strand == 0) {
            return VoxelType.AIR;
        }
        float u = (c.strand - 1) / 1023f;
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
                return (hangingHash(c.x, c.z) >>> 28) == 0 ? VoxelType.WOOD : VoxelType.VINE;
            }
        }
        return VoxelType.AIR;
    }

    private int hangingHash(int x, int z) {
        return IslandShape.mix(IslandShape.mix(seed, x, 0x4A6), z);
    }

    /** What hangs in the column at (x, z): 0 for nothing, else 1 to 1024 for short to long. */
    private int strand(int x, int z) {
        int h = hangingHash(x, z);
        return ((h >>> 4) & 1023) >= HANGING_SHARE * 1023f ? 0 : 1 + ((h >>> 14) & 1023);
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
     * more of them open onto the ledges. One that comes within {@value #SKIN} blocks of the rough face,
     * {@code out} blocks away, goes on through it: else what is before it could be cut off all round and hang in the air.
     */
    private boolean wallCave(Column c, int y, float into, float out) {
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
        float deeper = Math.max(0f, SKIN - out);
        return shape.cave(c.x + c.dx * deeper, y, c.z + c.dz * deeper, into, boost);
    }

    private static final float SKIN = 5f;

    // ------------------------------------------------------------------ crumbs

    /** Rock by the pit that hangs together in fewer blocks than this and touches nothing else is left out. */
    private static final int CRUMB = 4000;
    /** What of a piece is known so far, as packed places from the chunk's corner: in it, and beyond it. */
    private final IntArray inside = new IntArray();
    private final IntArray outside = new IntArray();
    private final IntSet known = new IntSet();
    /** The chunk before anything is built in it. */
    private final byte[] natural = new byte[SIZE * SIZE * SIZE];
    /** The chunk's rock not looked at yet, a bit a block and a row along x in each; and the piece being looked at, with its rows and size. */
    private final int[] rock = new int[SIZE * SIZE];
    private final int[] piece = new int[SIZE * SIZE];
    private final IntArray rows = new IntArray();
    private int pieceSize;
    /** Rows the piece goes on in, and where it came into them. */
    private final IntArray next = new IntArray();
    private final int[] reached = new int[SIZE * SIZE];
    /** So far behind the pit's wall, and so deep, no cave cuts rock off. */
    private static final int SOLID = 48;
    /** Blocks of the chunk that are known to hold. */
    private final int[] holds = new int[SIZE * SIZE];

    /**
     * Takes out the pieces of rock that the pit's rough wall and its caves leave in the air. Whole pieces are looked
     * at, also what of them is in the next chunks, so every chunk with a part of one comes to the same answer.
     *
     * @param before the blocks as they were before streets and platforms cut into the rock and were built on it, or null if they
     *               haven't yet: after them only what lies wholly in this chunk is known, and nothing goes that was built
     */
    private void dropCrumbs(byte[] blocks, int baseX, int baseY, int baseZ, int fromRow, int toRow, byte[] before) {
        boolean near = false;
        for (Column c : columns) {
            near |= c.r < c.pitR + PIT_REACH && c.r > 0.3f * c.pitR;
        }
        if (!near) {
            return;
        }
        Arrays.fill(holds, 0);
        for (int row = fromRow * SIZE; row < toRow * SIZE; row++) {
            int bits = 0;
            for (int x = 0; x < SIZE; x++) {
                bits |= rockId(blocks[row << 5 | x]) ? 1 << x : 0;
            }
            rock[row] = bits;
        }
        for (int first = fromRow * SIZE; first < toRow * SIZE; first++) {
            while (rock[first] != 0) {
                int start = first << 5 | Integer.numberOfTrailingZeros(rock[first]);
                boolean leaves = piece(start, fromRow, toRow);
                boolean held = pieceSize >= CRUMB || leaves && (before != null || held(blocks, baseX, baseY, baseZ, start, fromRow, toRow));
                for (int k = 0; k < rows.size && before != null && !held; k++) {
                    int row = rows.get(k);
                    for (int bits = piece[row]; bits != 0 && !held; bits &= bits - 1) {
                        int at = row << 5 | Integer.numberOfTrailingZeros(bits);
                        int id = blocks[at];
                        held = id != before[at] || id == VoxelType.FINE.id() || id == VoxelType.WOOD.id() || id == VoxelType.LEAVES.id();
                    }
                }
                for (int k = 0; k < rows.size; k++) {
                    int row = rows.get(k);
                    if (held) {
                        holds[row] |= piece[row];
                    }
                    for (int bits = held ? 0 : piece[row]; bits != 0; bits &= bits - 1) {
                        blocks[row << 5 | Integer.numberOfTrailingZeros(bits)] = VoxelType.AIR.id();
                    }
                    piece[row] = 0;
                }
            }
        }
    }

    /**
     * Moves what hangs together with a block, inside the chunk alone, from {@link #rock} to {@link #piece}, a row of 32 blocks at a
     * time, and tells whether it reaches the chunk's side.
     */
    private boolean piece(int start, int fromRow, int toRow) {
        rows.clear();
        pieceSize = 0;
        next.clear();
        reached[start >> 5] = 1 << start;
        next.add(start >> 5);
        boolean leaves = false;
        while (next.size > 0) {
            int row = next.pop();
            int bits = reached[row];
            reached[row] = 0;
            for (int more = 0; more != bits; ) {
                more = bits;
                bits |= (bits << 1 | bits >>> 1) & rock[row];
            }
            bits &= rock[row];
            if (bits == 0) {
                continue;
            }
            if (piece[row] == 0) {
                rows.add(row);
            }
            piece[row] |= bits;
            rock[row] &= ~bits;
            pieceSize += Integer.bitCount(bits);
            int z = row & 31;
            int y = row >> 5;
            leaves |= (bits & 0x80000001) != 0 || z == 0 || z == 31 || y == fromRow || y == toRow - 1;
            if (z > 0) reach(row - 1, bits);
            if (z < 31) reach(row + 1, bits);
            if (y > fromRow) reach(row - SIZE, bits);
            if (y < toRow - 1) reach(row + SIZE, bits);
        }
        return leaves;
    }

    private void reach(int row, int bits) {
        bits &= rock[row];
        if (bits != 0) {
            if (reached[row] == 0) {
                next.add(row);
            }
            reached[row] |= bits;
        }
    }

    private boolean holds(int at) {
        return (holds[at >> 5] >>> at & 1) != 0;
    }

    /**
     * Whether a block of the chunk hangs together with more than a crumb. Beyond the chunk every block has to be worked out, so it
     * goes on from the last one found, and away from the pit first: most rock is soon in the solid mass behind the wall.
     */
    private boolean held(byte[] blocks, int baseX, int baseY, int baseZ, int start, int fromRow, int toRow) {
        inside.clear();
        outside.clear();
        known.clear();
        inside.add(start);
        int in = 0;
        int beyond = 0;
        Column middle = columns[SIZE / 2 * SIZE + SIZE / 2];
        boolean alongX = Math.abs(middle.dx) > Math.abs(middle.dz);
        int outwards = alongX ? middle.dx > 0 ? 1 : 0 : middle.dz > 0 ? 5 : 4;
        while (in < inside.size || outside.size > 0) {
            // What is in the chunk first: beyond it every block has to be worked out.
            int x;
            int y;
            int z;
            if (in < inside.size) {
                int p = inside.get(in++);
                x = p & 31;
                z = p >> 5 & 31;
                y = p >> 10;
            } else {
                int p = outside.pop();
                x = (p & 1023) - FAR;
                z = (p >> 10 & 1023) - FAR;
                y = (p >> 20) - FAR;
            }
            for (int k = 1; k <= 6; k++) {
                int side = (outwards + k) % 6;
                int d = (side & 1) * 2 - 1;
                int nx = x + (side < 2 ? d : 0);
                int ny = y + (side >> 1 == 1 ? d : 0);
                int nz = z + (side >= 4 ? d : 0);
                boolean column = ((nx | nz) & ~31) == 0;
                boolean here = column && ny >= fromRow && ny < toRow;
                if (here ? !rockId(blocks[ny << 10 | nz << 5 | nx]) : known.contains(far(nx, ny, nz))) {
                    continue;
                }
                if (!known.add(far(nx, ny, nz)) || here && (ny << 10 | nz << 5 | nx) == start) {
                    continue;
                }
                if (here) {
                    int p = ny << 10 | nz << 5 | nx;
                    if (holds(p)) {
                        return true;
                    }
                    inside.add(p);
                } else if (baseY + ny <= IslandShape.FLOOR_Y) {
                    return true;
                } else {
                    Column c = column ? columns[nz << 5 | nx] : beyond(baseX + nx, baseZ + nz);
                    if (bareRock(c, baseY + ny)) {
                        if (c.r - shape.wallRadius(baseY + ny, c.pitR) > SOLID && baseY + ny < c.top - SOLID) {
                            return true;
                        }
                        outside.add(far(nx, ny, nz));
                        beyond++;
                    }
                }
                if (inside.size + beyond >= CRUMB || Math.abs(nx) > FAR - 2 || Math.abs(ny) > FAR - 2 || Math.abs(nz) > FAR - 2) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Below this the gardens' rocks float, and are meant to. */
    private static final int ROCKS_FLOAT = -1040;
    private static final int FAR = 500;

    private static int far(int x, int y, int z) {
        return x + FAR | z + FAR << 10 | y + FAR << 20;
    }

    private boolean bareRock(Column c, int y) {
        int cut = water == null ? -1 : IslandWater.cut(water, c.x, y, c.z);
        return cut < 0 ? rockId(typeAt(c, y, 1).id()) : cut > 0;
    }

    private static boolean rockId(byte id) {
        return VoxelType.isSolid(id) && id != VoxelType.VINE.id() && id != VoxelType.WOOD.id(); // roots hang from rock, not the other way round
    }

    /** Columns of the next chunks that a crumb was followed into. */
    private final LongMap<Column> beyond = new LongMap<>();

    private Column beyond(int x, int z) {
        long key = (long) x << 32 | z & 0xFFFFFFFFL;
        Column c = beyond.get(key);
        if (c == null) {
            if (beyond.size > 4096) {
                beyond.clear();
            }
            c = column(x, z);
            beyond.put(key, c);
        }
        return c;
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
                float at = c.r + s - lim;
                lim += 9f * shape.ledgeRoughness(c.dx * at, y, c.dz * at);
            }
            if (s >= lim) {
                continue;
            }
            // By the lip the uppermost ledges reach over the slope that runs down into the pit, and nothing stands over that
            // (typeAt): there the slope is their top, with its grass and trees.
            int depth = Math.min((int) Math.floor(top), c.top) - y;
            if (depth < Math.max(1, stride)) {
                return stride > TREE_MAX_STRIDE && y < Layer.FOREST_DEPTHS.getYStart() ? VoxelType.LEAVES : VoxelType.GRASS;
            }
            if (depth < 4) {
                return VoxelType.DIRT;
            }
            return rock(c, y);
        }
        return null;
    }

    // ------------------------------------------------------------------ trees

    private void placeTrees(byte[] blocks, int baseX, int baseY, int baseZ) {
        int reach = 7;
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
                if (water != null && water.touches(px, c.top, pz) || felled(px, c.top, pz)) {
                    continue; // in the water or on its bank, or in town
                }
                boolean fir = fir(hash, px, c.top, pz);
                drawTree(blocks, baseX, baseY, baseZ, px, c.top, pz, woodTrunk(hash, c.trees, fir), woodThickness(hash, c.trees, fir),
                        woodCrown(hash, c.trees, fir), fir, hash);
            }
        }
        placeLedgeTrees(blocks, baseX, baseY, baseZ);
    }

    /** Whether a tree of the surface is a fir: up where it is cold, sooner in some places than in others. */
    private boolean fir(int hash, int x, int ground, int z) {
        int patch = IslandShape.mix(seed, Math.floorDiv(x, 48), Math.floorDiv(z, 48)) >>> 9 & 63;
        return IslandShape.smoothstep(120f, 230f, ground + patch - 32) > (hash >>> 7 & 63) / 64f;
    }

    /** How far into a wood a tree stands, 0 at the edge and out in the open: they crowd each other up in there. */
    private static float crowded(float trees) {
        return IslandShape.smoothstep(0.3f, 0.95f, trees);
    }

    /** One of the few in a wood that are far older than the rest. */
    private static boolean old(int hash, float trees, boolean fir) {
        return !fir && trees > 0.6f && (hash >>> 2 & 31) == 0;
    }

    private static int woodTrunk(int hash, float trees, boolean fir) {
        int by = Math.round(5 * crowded(trees));
        return fir ? 9 + (hash >>> 25) % 6 + by : 4 + (hash >>> 25) % 4 + (old(hash, trees, false) ? 8 : by);
    }

    private static int woodThickness(int hash, float trees, boolean fir) {
        return old(hash, trees, fir) ? 2 : 1;
    }

    private static float woodCrown(int hash, float trees, boolean fir) {
        float more = ((hash >>> 28) & 3) * 0.45f;
        return fir ? 2.3f + 0.6f * more + 0.6f * crowded(trees) : 2.3f + more + (old(hash, trees, false) ? 2.6f : 0.9f * crowded(trees));
    }

    /** Where a fir's branches start and end over the ground. */
    private static final int SKIRT = 3;

    /** How wide a fir is at a height over the ground, for how tall it is, in tiers that hang over the ones below. */
    private static float firWidth(float up, int trunk, float radius, boolean tiers) {
        float t = (up - SKIRT) / (trunk + 2f - SKIRT);
        if (t < 0 || t > 1) {
            return 0;
        }
        float tier = (up - SKIRT) / 2.7f;
        float wide = radius * (1 - t) * (tiers ? 1.12f - 0.4f * (tier - (float) Math.floor(tier)) : 0.95f) + 0.3f;
        return up <= trunk ? Math.max(wide, 1.05f) : wide; // no bare trunk under the tip
    }

    /** Every tree of the surface that stands within a square: x, the ground it is on, z, how tall its trunk is, how thick. */
    public static List<int[]> trees(long seed, int x0, int z0, int x1, int z1) {
        IslandProcessor p = new IslandProcessor(seed);
        List<int[]> out = new ArrayList<>();
        for (int cz = Math.floorDiv(z0, TREE_CELL); cz <= Math.floorDiv(z1, TREE_CELL); cz++) {
            for (int cx = Math.floorDiv(x0, TREE_CELL); cx <= Math.floorDiv(x1, TREE_CELL); cx++) {
                int hash = IslandShape.mix(p.seed, cx, cz);
                int px = cx * TREE_CELL + (hash >>> 4) % TREE_CELL;
                int pz = cz * TREE_CELL + (hash >>> 12) % TREE_CELL;
                if (px < x0 || pz < z0 || px > x1 || pz > z1) {
                    continue;
                }
                Column c = p.column(px, pz);
                float chance = ((hash >>> 20) & 1023) / 1023f;
                if (chance < c.trees * TREE_MAX_CHANCE && !p.water.touches(px, c.top, pz) && !p.felled(px, c.top, pz)) {
                    boolean fir = p.fir(hash, px, c.top, pz);
                    out.add(new int[]{px, c.top, pz, woodTrunk(hash, c.trees, fir), woodThickness(hash, c.trees, fir)});
                }
            }
        }
        return out;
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
                    int ground = ledgeTreeGround(c, k);
                    if (ground == Integer.MIN_VALUE) {
                        continue;
                    }
                    boolean forest = ground < Layer.FOREST_DEPTHS.getYStart();
                    if (chanceRoll >= (forest ? FOREST_CHANCE : LEDGE_CHANCE)) {
                        continue;
                    }
                    if (!ledgeTreeStands(c, ground)) {
                        continue; // under the wall's overhang, or over a cave
                    }
                    if (water != null && (water.touches(px, ground, pz) || water.touches(px + 2, ground, pz + 2))) {
                        continue; // in the water or on its bank
                    }
                    if (cleared(px, ground, pz)) {
                        continue;
                    }
                    float deep = depthInForest(ground);
                    drawTree(blocks, baseX, baseY, baseZ, px, ground, pz, ledgeTrunk(hash, forest, deep),
                            ledgeThickness(hash, forest, deep), ledgeCrown(hash, forest, deep), false, hash);
                }
            }
        }
    }

    /** The share of cells with a tree on a ledge of Forest Depths, and on one of The Edge. */
    private static final float FOREST_CHANCE = 0.75f;
    private static final float LEDGE_CHANCE = 0.2f;

    /** The block a tree at column c would stand on on ledge k, or MIN_VALUE where none can. */
    int ledgeTreeGround(Column c, int k) {
        knowLedge(c, k);
        float ledge = c.ledgeReach[k];
        if (ledge < 20f) {
            return Integer.MIN_VALUE;
        }
        float s = IslandShape.wallRadius(IslandShape.ledgeLevel(k), c.pitR) - c.r;
        if (s < 0f || s > ledge * 0.85f - 8f) {
            return Integer.MIN_VALUE;
        }
        // Each of the ledge's blocks is measured from the wall at its own height, which may put the top one a block higher or lower.
        int y = (int) Math.floor(ledgeTopAt(c, k, s)) + 2;
        while (ledgeTopAt(c, k, IslandShape.wallRadius(y, c.pitR) - c.r) < y) {
            y--;
        }
        return Math.min(y, c.top);
    }

    /** Whether there is room for a tree over the ground of a ledge, and ground there: at the wall's foot a cave may open in it. */
    boolean ledgeTreeStands(Column c, int ground) {
        return shape.wallDepth(c.x, ground + 1, c.z, c.r, c.pitR) < 0f && VoxelType.isSolid(typeAt(c, ground, 1).id());
    }

    /**
     * How deep in Forest Depths, 0 to 1. The deeper, the bigger the trees: towards the funnel's
     * foot gravity starts to thin (see Floaters) and they grow tall and broad.
     */
    private static float depthInForest(int ground) {
        return IslandShape.smoothstep(Layer.FOREST_DEPTHS.getYStart(), IslandShape.FLOOR_Y + 60, ground);
    }

    private static int ledgeTrunk(int hash, boolean forest, float deep) {
        return forest ? 9 + (hash >>> 25) % 10 + (int) (16f * deep) : 4 + (hash >>> 25) % 4;
    }

    private static int ledgeThickness(int hash, boolean forest, float deep) {
        return !forest ? 1 : deep > 0.55f ? 3 : (hash & 1) == 0 ? 2 : 1;
    }

    private static float ledgeCrown(int hash, boolean forest, float deep) {
        return forest ? 3.8f + ((hash >>> 28) & 3) * 0.8f + 2.5f * deep : 2.3f + ((hash >>> 28) & 3) * 0.45f;
    }

    /**
     * A tree standing on the block at {@code ground}: a round trunk about {@code thick} blocks
     * across, flaring at its foot, with buttress roots when thick, built of quarter-block cubes
     * ({@link FineShapes}); and a ragged round crown.
     */
    private static void drawTree(byte[] blocks, int baseX, int baseY, int baseZ, int px, int ground, int pz,
                                 int trunk, int thick, float radius, boolean fir, int hash) {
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
        if (fir) {
            for (int up = SKIRT; up <= trunk + 2; up++) {
                float wide = firWidth(up, trunk, radius, true);
                for (int dz = -ri; dz <= ri; dz++) {
                    for (int dx = -ri; dx <= ri; dx++) {
                        float d = (float) Math.sqrt(dx * dx + dz * dz) / wide;
                        if (d <= 1f && !(d > 0.7f && wide > 1.4f && up <= trunk && (IslandShape.mix(hash, dx * 31 + dz, up) & 3) == 0)) {
                            set(blocks, px + dx - baseX, ground + up - baseY, pz + dz - baseZ, VoxelType.LEAVES, false);
                        }
                    }
                }
            }
            return;
        }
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

    /**
     * The trees for distant terrain, the same ones {@link #placeTrees} grows, so a forest seen
     * from across the pit is the one you walk into, up to {@value #TREE_MAX_STRIDE}-block voxels; past
     * that a broken canopy over the forested ledges. (ox, oy, oz) is the grid's first voxel. A tree stands on the ground the
     * voxel column it is in shows, which also saves working out the exact ground.
     */
    private void sampleTrees(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        int y0 = oy + fromRow * stride;
        int y1 = oy + (toRow - 1) * stride;
        // Ledge tops with trees reaching into these rows.
        int kFirst = firstLedge(y1 + stride + 20);
        int kLast = lastLedge(y0 - stride - 50);
        if (stride > TREE_MAX_STRIDE) {
            sampleCanopy(out, oy, stride, n, fromRow, toRow, kFirst, kLast);
            return;
        }
        int reach = 12;
        int c0x = Math.floorDiv(ox - stride - reach, TREE_CELL);
        int c1x = Math.floorDiv(ox + n * stride + reach, TREE_CELL);
        int c0z = Math.floorDiv(oz - stride - reach, TREE_CELL);
        int c1z = Math.floorDiv(oz + n * stride + reach, TREE_CELL);
        for (int cz = c0z; cz <= c1z; cz++) {
            for (int cx = c0x; cx <= c1x; cx++) {
                int hash = IslandShape.mix(seed, cx, cz);
                int ledgeHash = IslandShape.mix(IslandShape.mix(seed, 0x1ED6E), cx, cz);
                float chance = ((hash >>> 20) & 1023) / 1023f;
                if (chance < TREE_MAX_CHANCE) {
                    int px = cx * TREE_CELL + (hash >>> 4) % TREE_CELL;
                    int pz = cz * TREE_CELL + (hash >>> 12) % TREE_CELL;
                    Column c = distantColumn(px, pz, ox, oz, stride, n);
                    if (chance < c.trees * TREE_MAX_CHANCE && c.top <= y1 + stride && c.top >= y0 - stride - 30
                            && (water == null || !water.touches(px, c.top, pz)) && !felled(px, c.top, pz)) {
                        boolean fir = fir(hash, px, c.top, pz);
                        distantTree(out, ox, oy, oz, stride, n, fromRow, toRow, px, c.top, pz, woodTrunk(hash, c.trees, fir),
                                woodThickness(hash, c.trees, fir), woodCrown(hash, c.trees, fir), fir, IslandShape.mix(hash, 1));
                    }
                }
                float roll = ((ledgeHash >>> 20) & 1023) / 1023f;
                if (kFirst > kLast || roll >= FOREST_CHANCE) {
                    continue;
                }
                int px = cx * TREE_CELL + (ledgeHash >>> 4) % TREE_CELL;
                int pz = cz * TREE_CELL + (ledgeHash >>> 12) % TREE_CELL;
                if ((double) px * px + (double) pz * pz > IslandShape.PIT_RADIUS * 1.1 * IslandShape.PIT_RADIUS * 1.1) {
                    continue;
                }
                Column c = distantColumn(px, pz, ox, oz, stride, n);
                for (int k = kFirst; k <= kLast; k++) {
                    int ground = ledgeTreeGround(c, k);
                    if (ground == Integer.MIN_VALUE) {
                        continue;
                    }
                    boolean forest = ground < Layer.FOREST_DEPTHS.getYStart();
                    if (roll >= (forest ? FOREST_CHANCE : LEDGE_CHANCE)
                            || !ledgeTreeStands(c, ground)
                            || water != null && (water.touches(px, ground, pz) || water.touches(px + 2, ground, pz + 2))
                            || cleared(px, ground, pz)) {
                        continue;
                    }
                    float deep = depthInForest(ground);
                    distantTree(out, ox, oy, oz, stride, n, fromRow, toRow, px, ground, pz, ledgeTrunk(ledgeHash, forest, deep),
                            ledgeThickness(ledgeHash, forest, deep), ledgeCrown(ledgeHash, forest, deep), false,
                            IslandShape.mix(ledgeHash, 1));
                }
            }
        }
    }

    /** Forest in voxels too big for a tree: leaves over most of the forested ledges, as high as the trees there. */
    private void sampleCanopy(byte[] out, int oy, int stride, int n, int fromRow, int toRow, int kFirst, int kLast) {
        for (int k = kFirst; k <= kLast; k++) {
            for (int col = 0; col < n * n; col++) {
                Column c = sampleColumns[col];
                if (c.r > IslandShape.PIT_RADIUS * 1.1f) {
                    continue;
                }
                int ground = ledgeTreeGround(c, k);
                if (ground == Integer.MIN_VALUE || ground >= Layer.FOREST_DEPTHS.getYStart()
                        || ((IslandShape.mix(seed, c.x, c.z) >>> 9) & 1023) / 1023f >= FOREST_CHANCE) {
                    continue;
                }
                float deep = depthInForest(ground);
                float top = ground + 17f + 18f * deep;
                for (int row = fromRow; row < toRow; row++) {
                    int y = oy + row * stride;
                    int i = row * n * n + col;
                    if (y > ground && y <= top && out[i] == VoxelType.AIR.id()) {
                        out[i] = VoxelType.LEAVES.id();
                    }
                }
            }
        }
    }

    /** The distant column holding (x, z): the grid's own, or for one outside it the one a neighbour's grid has there. */
    private Column distantColumn(int x, int z, int ox, int oz, int stride, int n) {
        int half = stride / 2;
        int i = Math.floorDiv(x - (ox - half), stride);
        int j = Math.floorDiv(z - (oz - half), stride);
        if (i >= 0 && i < n && j >= 0 && j < n) {
            return sampleColumns[j * n + i];
        }
        return outsideColumn(ox + i * stride, oz + j * stride, stride);
    }

    /** One tree in distant voxels. */
    private static void distantTree(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow,
                                    int px, int ground, int pz, int trunk, int thick, float radius, boolean fir, int hash) {
        // A fir's crown is a cone from its skirt to its tip; its middle is lower down than a round one's.
        float ry = fir ? (trunk + 2f - SKIRT) / 2 : radius * 0.85f;
        float crownY = fir ? ground + SKIRT + ry : ground + trunk;
        float r = radius;
        int nn = n * n;
        int half = stride / 2;
        int an = Math.floorDiv(px - (ox - half), stride);
        int bn = Math.floorDiv(pz - (oz - half), stride);
        boolean inGrid = an >= 0 && an < n && bn >= 0 && bn < n;
        int row0 = Math.max(fromRow, (int) Math.ceil((crownY - ry - oy) / stride));
        int row1 = Math.min(toRow - 1, (int) Math.floor((crownY + ry - oy) / stride));
        int b0 = Math.max(0, (int) Math.ceil((pz - r - oz) / stride));
        int b1 = Math.min(n - 1, (int) Math.floor((pz + r - oz) / stride));
        int a0 = Math.max(0, (int) Math.ceil((px - r - ox) / stride));
        int a1 = Math.min(n - 1, (int) Math.floor((px + r - ox) / stride));
        byte air = VoxelType.AIR.id();
        int gridX = Math.floorDiv(ox, stride);
        int gridY = Math.floorDiv(oy, stride);
        int gridZ = Math.floorDiv(oz, stride);
        for (int row = row0; row <= row1; row++) {
            float dy = (oy + row * stride - crownY) / ry;
            for (int b = b0; b <= b1; b++) {
                float dz = (oz + b * stride - pz) / r;
                for (int a = a0; a <= a1; a++) {
                    float dx = (ox + a * stride - px) / r;
                    int i = row * nn + b * n + a;
                    float d = dx * dx + dy * dy + dz * dz;
                    if (fir) {
                        // Its narrow top would fall between the voxels' middles.
                        float wide = Math.max(firWidth(oy + row * stride - ground, trunk, radius, false), Math.min(2, stride / 2)) / r;
                        d = (dx * dx + dz * dz) / Math.max(1e-4f, wide * wide);
                    }
                    // Ragged by the voxel's place in the world, not in the grid: the grids of two chunks that
                    // meet in a crown must have the same leaves, or it has holes along their border.
                    if (d <= 1f && (d <= 0.45f || (IslandShape.mix(hash, (gridX + a) * 31 + gridZ + b, gridY + row) & 3) != 0)
                            && out[i] == air) {
                        out[i] = VoxelType.LEAVES.id();
                    }
                }
            }
        }
        if (!inGrid) {
            return;
        }
        // The upper half of a fir is thinner than a voxel, and lies between their middles.
        for (int row = row0; fir && row <= row1; row++) {
            int i = row * nn + bn * n + an;
            if (out[i] == air && 4 * firWidth(oy + row * stride - ground, trunk, radius, false) >= stride) {
                out[i] = VoxelType.LEAVES.id();
            }
        }
        // Voxels about as big as crowns: a tree has the one its crown's middle is in as often as the
        // crown would fill it seen from above, so there is as much forest and as many gaps in it.
        if (((hash >>> 3) & 1023) / 1023f * stride * stride < 3.14159f * radius * radius) {
            int row = Math.floorDiv(Math.round(crownY) - (oy - half), stride);
            if (row >= fromRow && row < toRow) {
                int i = row * nn + bn * n + an;
                if (out[i] == air || out[i] == VoxelType.GRASS.id()) {
                    out[i] = VoxelType.LEAVES.id();
                }
            }
        }
        // And as many trunks as cover what the trees' do.
        if (((hash >>> 13) & 1023) / 1023f * stride > 1.6f * thick) {
            return;
        }
        for (int row = fromRow; row < toRow; row++) {
            int y = oy + row * stride;
            int i = row * nn + bn * n + an;
            if (y > ground && y <= crownY - ry && out[i] == air) {
                out[i] = VoxelType.WOOD.id();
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
        return outsideColumn(x, z, 1);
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
