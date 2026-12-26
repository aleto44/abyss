package com.example.abyss.world.gen.dome;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.Strands;
import com.example.abyss.world.gen.drain.DrainGenerator;
import com.example.abyss.world.gen.roots.Canopy;
import com.example.abyss.world.gen.roots.HollowTree;
import com.example.abyss.world.gen.roots.RootedForest;
import com.example.abyss.world.voxel.VoxelType;
import com.example.abyss.world.water.OceaniaSea;

/**
 * The biggest open space in the abyss, {@code 2 * RADIUS} across round the forest and flaring
 * out to {@code 2 * SEA_RADIUS} round the sea: the Upside-Down Forest hanging from its ceiling
 * and, some 800 blocks under its canopy, Oceania's sea on its floor. One generator for both
 * layers, since they are one chamber.
 * <p>
 * <b>The forest</b> hangs from the ceiling, the underside of the Splinters' stone. It grew
 * while the core rested below it and took the core for its sun, so it grows down towards the
 * light, leaning in towards the axis, and its roots go up into the stone for the rain that falls
 * on top of it. The trees, trunks to root tips, are one model ({@link RootedForest}), shared
 * with the Splinters and the Cloud Floor above:
 * <ul>
 *   <li>two dozen giants, trunks 84–150 thick hanging 500–670 blocks, with limbs spreading out
 *       and down to crowns some 500 across, their lateral roots snaking along the ceiling;</li>
 *   <li>a forest between them in groves and glades, trunks 26–60 thick, of several kinds, and
 *       young trees in the gaps; neighbours joined by grafted limbs and by roots arching off
 *       the ceiling into each other's trunks;</li>
 *   <li>their crowns grown together into one canopy ({@link Canopy}), which hides the sea;</li>
 *   <li>bushes on the ground, vines, and moss hanging from the canopy.</li>
 * </ul>
 * In the middle hangs the dead, hollow trunk of the first tree ({@link HollowTree}), the way
 * down from the Splinters, with its great dead roots and broken limbs; nothing grows within
 * {@value #CLEARING} of it.
 * <p>
 * <b>The sea</b> ({@link #SEA}): the place where the abyss's water collects, 800 deep. Fresh
 * water on top, and below {@value #HALOCLINE} a hot, heavy brine that stays at the bottom, with
 * a second surface between the two. Fallen trunks float on top as log rafts, with fungus on
 * them, riding the waves ({@link Rafts}: models, not terrain); others have sunk to the bed.
 * The walls carry old shorelines: shelves at four levels, one at the sea's surface (a beach),
 * one above it and two drowned, with the ruins of the
 * people who lived beside the core when it rested here. In the middle the sea drains away in a
 * whirlpool whose hollow air core goes down to the Drain.
 */
public final class DomeGenerator extends GridGenerator {

    public static final int TOP = Layer.UPSIDE_DOWN_FOREST.getYStart();
    /** The sea's surface: Oceania's air is the 600 blocks between the canopy and it. */
    public static final int SEA = Layer.OCEANIA.getYStart() - 1300;
    public static final int BOTTOM = Layer.OCEANIA.getYEnd();
    /** The forest's half of the chamber: its wall, where the ceiling has curved down to meet it. */
    public static final float RADIUS = 4000f;
    /** Under the canopy the wall flares out to this, so the sea is far wider than the forest. */
    public static final float SEA_RADIUS = 5600f;
    /** The ceiling is flat out to here, then curves {@value #CURVE_DROP} down to the wall. */
    public static final float FLAT = 2600f;
    static final float CURVE_DROP = 450f;
    /** Below the canopy the wall flares out, from {@link #RADIUS} here to {@link #SEA_RADIUS} at {@link #FLARE_BOTTOM}. */
    public static final int FLARE_TOP = Layer.UPSIDE_DOWN_FOREST.getYEnd() + 100;
    public static final int FLARE_BOTTOM = SEA + 150;
    /** Below this the sea is brine. */
    public static final int HALOCLINE = SEA - 480;
    /** The ceiling round the dead tree on the axis is bare within this distance. */
    public static final float CLEARING = 900f;
    /** The whirlpool's surface: {@code SEA - VORTEX / r²}, reaching the bed at the Drain's radius. */
    static final float DRAIN_RADIUS = DrainGenerator.RADIUS;
    static final float VORTEX = (SEA - BOTTOM) * DRAIN_RADIUS * DRAIN_RADIUS;
    /** The sea's top this many blocks are SEA, which has no faces, and more on the funnel's steep sides. */
    static final float SURFACE_BAND = OceaniaSea.TIDE + 5f;
    /** The sea's own beach: how high it is at its back, which the highest tide doesn't reach, and how far it goes down from there, to under the lowest. */
    public static final int BEACH = SEA + 8;
    private static final float BEACH_FALLS = 17f;
    /** What part of it is level, at the foot of the wall. */
    private static final float BEACH_LEVEL = 0.4f;
    /** Old shorelines: shelf tops. The second is the sea's own beach. */
    static final int[] SHORES = {SEA + 140, BEACH, SEA - 160, SEA - 320};


    private final int seed;
    private final FastNoiseLite bulge;
    private final FastNoiseLite rough;
    private final FastNoiseLite bed;
    private final FastNoiseLite waves;
    private final FastNoiseLite fungus;
    private final RootedForest roots;
    private final RootedForest.Stamper forest;
    private final float[] heave = new float[2];
    private final Canopy canopy;
    private final HollowTree hollow;
    private final SeaBed sea;

    private final float[] colCeiling = new float[34 * 34];
    private final float[] colBed = new float[34 * 34];
    private final float[] colSurface = new float[34 * 34];
    /** How many blocks under the surface are SEA (no faces), per column. */
    private final float[] colBand = new float[34 * 34];
    private final float[] colHalo = new float[34 * 34];
    private final int[] colVine = new int[34 * 34];
    private final float[] colCanopyTop = new float[34 * 34];
    private final float[] colCanopyBottom = new float[34 * 34];
    private final int[] colMoss = new int[34 * 34];

    public DomeGenerator(long seed) {
        this.seed = raftSeed(seed);
        bulge = noise(seed ^ 0xD0BFL, 1f, 2);
        rough = noise(seed ^ 0xD0C0L, 1f / 35f, 2);
        bed = noise(seed ^ 0xD0C1L, 1f / 160f, 3);
        waves = noise(seed ^ 0xD0C2L, 1f / 40f, 1);
        fungus = noise(seed ^ 0xD0C3L, 1f / 22f, 1);
        roots = RootedForest.forSeed(seed);
        forest = new RootedForest.Stamper(roots);
        canopy = new Canopy(seed);
        hollow = new HollowTree(seed);
        sea = new SeaBed(this.seed);
    }

    /** The chamber's radius: light falls everywhere in it. */
    public static float meanRadius(int y) {
        return wallRadius(y);
    }

    /**
     * The wall's distance from the axis at height y (before roughness): {@link #RADIUS} round
     * the forest and the canopy, flaring out underneath to {@link #SEA_RADIUS} round the sea.
     */
    public static float wallRadius(float y) {
        if (y >= FLARE_TOP) {
            return RADIUS;
        }
        if (y <= FLARE_BOTTOM) {
            return SEA_RADIUS;
        }
        float t = (FLARE_TOP - y) / (FLARE_TOP - FLARE_BOTTOM);
        return RADIUS + (SEA_RADIUS - RADIUS) * (1f - (1f - t) * (1f - t));
    }

    /**
     * Height of the ceiling's underside at distance r from the axis (before roughness): flat,
     * curving down to the forest's wall, and past it the underside of the flare over the sea.
     */
    public static float ceiling(float r) {
        if (r <= FLAT) {
            return TOP + 1;
        }
        if (r <= RADIUS) {
            float t = (r - FLAT) / (RADIUS - FLAT);
            return TOP + 1 - CURVE_DROP * t * t;
        }
        float u = clamp01((r - RADIUS) / (SEA_RADIUS - RADIUS));
        float t = 1f - (float) Math.sqrt(1f - u);
        return FLARE_TOP - (FLARE_TOP - FLARE_BOTTOM) * t;
    }

    // ------------------------------------------------------------------ columns

    @Override
    protected void columns(int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        for (int col = 0; col < n * n; col++) {
            int x = colX[col];
            int z = colZ[col];
            float r = colR[col];
            float c = ceiling(r);
            // Pushed down into slabs along the roots hanging from it, cracked between them.
            roots.ceilingHeave(x, z, c, heave);
            c += 6f * smoothstep(FLAT, FLAT + 150f, r) * rough.GetNoise(x, z) - heave[0];
            if (heave[1] > 0f) {
                c = Math.min(TOP + 1, c + heave[1]);
            }
            colCeiling[col] = c;
            colBed[col] = bedAt(x, z, r);
            colSurface[col] = SEA - VORTEX / Math.max(r * r, 1f);
            colBand[col] = SURFACE_BAND + 2.5f * (2f * VORTEX / Math.max(r * r * r, 1f));
            colHalo[col] = HALOCLINE + 2.5f * waves.GetNoise(x, z);
            colVine[col] = r > CLEARING ? Strands.longest(x, z, stride, Math.clamp(stride / 2, 2, 6), this::vine) : 0;
            if (r > RADIUS + 80f || canopy.hole(x, z)) {
                colCanopyTop[col] = Float.NEGATIVE_INFINITY;
                colCanopyBottom[col] = 0f;
            } else {
                float m = canopy.mid(x, z);
                colCanopyTop[col] = canopy.top(x, z, m);
                colCanopyBottom[col] = canopy.bottom(x, z, m);
            }
            // Moss and vines hanging from the canopy's underside, over the sea.
            colMoss[col] = Strands.longest(x, z, stride, Math.clamp(stride / 2, 2, 6), this::moss);
        }
    }

    /** How high the sea's bed is at a column, {@code r} from the axis. */
    public float bedAt(float x, float z, float r) {
        float rise = smoothstep(SEA_RADIUS - 400f, SEA_RADIUS - 10f, r);
        float b = BOTTOM + 4 + 22f * (0.5f + 0.5f * bed.GetNoise(x, z)) + 520f * rise * rise;
        // Worn away round the whirlpool, and heaped with what the forest has dropped further out.
        b += sea.heave(x, z, r);
        // A lip round the Drain.
        return b + 30f * smoothstep(DRAIN_RADIUS + 120f, DRAIN_RADIUS + 10f, r);
    }

    private int vine(int x, int z) {
        int h = mix(seed, x, z);
        return unit(h, 0) < 0.012f ? 4 + (int) (30f * unit(h, 10) * unit(h, 20)) : 0;
    }

    private int moss(int x, int z) {
        int h = mix(seed, x, z);
        return unit(h, 20) < 0.06f ? 3 + (int) (40f * unit(mix(h, 3), 0) * unit(mix(h, 3), 10)) : 0;
    }

    // ------------------------------------------------------------------ blocks

    @Override
    protected VoxelType fineCube(int col, float x, float y, float z, int stride) {
        return hollow.cube(x, y, z, stride);
    }

    @Override
    protected VoxelType block(int col, int x, int y, int z, int stride) {
        float r = colR[col];
        float ceil = colCeiling[col];
        if (y > ceil) {
            // Only outside the Splinters' disc is the ceiling in this layer.
            float d = y - ceil;
            if (d < Math.max(1f, stride)) {
                return VoxelType.GRASS;
            }
            return d < 4f && stride <= 2 ? VoxelType.DIRT : VoxelType.STONE;
        }
        if (r < HollowTree.reach()) {
            VoxelType h = hollow.block(x, y, z, r, colDx[col], colDz[col], stride);
            if (h != null) {
                return h;
            }
        }
        // Noise is only asked for where it can matter: it moves the wall by some 60 blocks and the whirlpool's core by 3.
        float mean = wallRadius(y);
        if (r > mean - 200f) {
            float wall = mean + 60f * bulge.GetNoise(colDx[col] * 3f, y / 400f, colDz[col] * 3f);
            VoxelType w = r > wall - 120f ? wallBlock(col, x, y, z, r, wall, stride) : null;
            if (w != null) {
                return w;
            }
        }
        if (y < SEA && r < DRAIN_RADIUS + 5f && r < DRAIN_RADIUS + 3f * rough.GetNoise(x, z)) {
            return VoxelType.AIR; // the whirlpool's hollow core, down to the Drain
        }
        float bedY = colBed[col];
        if (y > bedY && sea.nearCrown(x, y, z)) {
            VoxelType wood = sea.crown(x, y, z, colHalo[col], stride);
            if (wood != null) {
                return wood;
            }
        }
        if (y <= bedY) {
            float d = bedY - y;
            VoxelType ground = sea.ground(x, z, r, d, Math.max(1f, stride), y < colHalo[col]);
            if (ground != null) {
                return ground;
            }
            // On level ground a coarse voxel is higher than the band is wide: there the bed's own height counts, or it would be far too broad from afar.
            if (d < Math.max(2f, stride) && (stride > 2 ? mussels(x, (int) Math.floor(bedY), z, colHalo[col], 1) : mussels(x, y, z, colHalo[col], stride))) {
                return VoxelType.SHELL;
            }
            if (d < Math.max(1f, stride)) {
                if (y < colHalo[col]) {
                    return VoxelType.SALT;
                }
                return fungus.GetNoise(x, z) > 0.55f ? VoxelType.MUSHROOM : VoxelType.SAND;
            }
            // From afar a voxel of it under the skin, or steep slopes would show basalt.
            return d < (stride <= 2 ? 5f : 2f * stride) ? VoxelType.DIRT : VoxelType.BASALT;
        }
        if (y <= colSurface[col]) {
            if (y < colHalo[col]) {
                return VoxelType.BRINE;
            }
            // The top few blocks (more where the funnel is steep) are SEA, which has no faces:
            // the surface is drawn moving by the renderer (world/water/OceaniaSea).
            // They reach down past where the lowest tide leaves them dry.
            return colSurface[col] - y < Math.max(colBand[col], 2f * stride) ? VoxelType.SEA : VoxelType.WATER;
        }
        if (y <= colCanopyTop[col]) {
            float under = colCanopyBottom[col];
            if (y >= under) {
                return VoxelType.LEAVES;
            }
            if (y > under - colMoss[col]) {
                return VoxelType.VINE;
            }
        }
        if (colVine[col] > 0 && y > ceil - colVine[col]) {
            return VoxelType.VINE;
        }
        return VoxelType.AIR;
    }

    /** Along the line where the sea lies on the brine, wherever there is something to hold on to: as neat as a tide line, but for a gap here and there. */
    private boolean mussels(int x, int y, int z, float line, int stride) {
        float d = y - line;
        return d > -Math.max(2.5f, stride * 0.5f) && d < Math.max(1.5f, stride * 0.5f) && (stride > 2 || rough.GetNoise(x * 3f, z * 3f) > -0.42f);
    }

    /** The wall's rock, its old shorelines and their ruins; or null where it is open. */
    private VoxelType wallBlock(int col, int x, int y, int z, float r, float wall, int stride) {
        float into = r - wall - 18f * rough.GetNoise(x, y, z);
        if (into >= 0f) {
            return VoxelType.STONE;
        }
        for (int level : SHORES) {
            float d = level - y;
            if (d < -30f || d > (level == BEACH ? 34f + BEACH_FALLS : 34f) + stride) {
                continue;
            }
            float width = width(level, colDx[col], colDz[col]);
            float s = -into; // how far out from the wall
            if (level == BEACH) {
                d -= falls(s / width);
            }
            // From afar never a single voxel: that would be all grass or sand, seen from below too.
            float deep = Math.max(0f, d - 2f * stride) / 30f;
            if (d >= 0f && d < Math.max(30f, 2f * stride) && s < width * (1f - (stride == 1 ? d * d / 900f : deep * deep))) {
                if (level == BEACH && stride >= 16 && s > width - 0.6f * stride) {
                    return VoxelType.STONE; // its outermost voxel hangs over the water, and would show sand from below
                }
                if (d < Math.max(1f, stride)) {
                    return level > BEACH ? VoxelType.GRASS : VoxelType.SAND;
                }
                return level == BEACH && d < 4f && stride <= 2 ? VoxelType.SAND : VoxelType.STONE;
            }
            if (d < 0f) {
                VoxelType ruin = ruin(col, level, -d, s, width, stride);
                if (ruin != null) {
                    return ruin;
                }
            }
        }
        return null;
    }

    /** How far a shelf reaches out from the wall in a direction. The beach goes further, for it slopes. */
    private float width(int level, float dx, float dz) {
        float w = 45f + 25f * bulge.GetNoise(dx * 9f + level, 0f, dz * 9f);
        return level == BEACH ? 1.5f * w : w;
    }

    /** How far the beach has gone down at a part of the way from the wall to its edge. */
    private static float falls(float part) {
        return BEACH_FALLS * clamp01((part - BEACH_LEVEL) / (1f - BEACH_LEVEL));
    }

    /** The levels the sea once stood at, and stands at: how high the shelves are that it cut, from the top down. */
    public static int[] shores() {
        return SHORES.clone();
    }

    /** One of those shelves in a direction: how far from the axis the wall behind it is, about, and how far it reaches out from there. */
    public float[] shore(int level, float angle) {
        float dx = (float) Math.cos(angle);
        float dz = (float) Math.sin(angle);
        return new float[]{wallRadius(level) + 60f * bulge.GetNoise(dx * 3f, level / 400f, dz * 3f), width(level, dx, dz)};
    }

    /** A ruin standing {@code above} blocks over shelf {@code level}, {@code s} out from the wall. */
    private VoxelType ruin(int col, int level, float above, float s, float width, int stride) {
        float angle = colAngle[col];
        float cell = 55f / SEA_RADIUS;
        int i = (int) Math.floor((angle + Math.PI) / cell);
        int h = mix(seed, level, i);
        if (unit(h, 0) >= 0.5f) {
            return null;
        }
        float a0 = (float) (-Math.PI + (i + 0.5f) * cell);
        float t = wrapAngle(angle - a0) * SEA_RADIUS;
        int h2 = mix(h, 9);
        if (unit(h2, 0) < 0.3f) {
            // A lone pillar.
            float s0 = width * (0.3f + 0.4f * unit(h2, 10));
            float height = 10f + 18f * unit(h2, 20);
            boolean in = t * t + (s - s0) * (s - s0) < 2.3f * 2.3f;
            return in && above <= height ? VoxelType.SANDSTONE : null;
        }
        float half = 4f + 7f * unit(h, 10);
        float s0 = 6f + 6f * unit(h, 20);
        float s1 = Math.min(width - 6f, s0 + 8f + 12f * unit(h2, 10));
        if (s1 <= s0 + 4f || Math.abs(t) > half || s < s0 || s > s1) {
            return null;
        }
        // Walls a block thick, a voxel from afar, or most of them would fall between the grid's columns.
        float thick = stride;
        boolean edge = Math.abs(t) > half - thick || s < s0 + thick || s > s1 - thick;
        if (!edge) {
            return null;
        }
        // Broken tops, and a doorway in the side facing the sea.
        int hc = mix(h2, (int) Math.floor(t), (int) Math.floor(s));
        float height = (4f + 9f * unit(h2, 20)) * (0.45f + 0.55f * unit(hc, 0));
        if (s > s1 - 1f && Math.abs(t) < 1.5f && above < 4f) {
            return null;
        }
        return above <= height ? VoxelType.SANDSTONE : null;
    }

    // ------------------------------------------------------------------ trees and rafts

    @Override
    protected void stamp(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        int last = (n - 1) * stride;
        float y0 = oy + fromRow * stride;
        float y1 = oy + (toRow - 1) * stride;
        sea.stamp(out, ox, oy, oz, stride, n, fromRow, toRow, (x, z) -> bedAt(x, z, (float) Math.sqrt(x * x + z * z)));
        if (y0 < SEA + 30 && y1 > SEA - 20) {
            driftwood(out, ox, oy, oz, stride, n, fromRow, toRow, last);
        }
        if (y1 < SEA + 30) {
            return;
        }
        forest.stamp(out, ox, oy, oz, stride, n, fromRow, toRow);
        hollow.stamp(out, ox, oy, oz, stride, n, fromRow, toRow);
        if (stride <= 16) {
            shrubs(out, ox, oy, oz, stride, n, fromRow, toRow, last, y1);
        }
    }

    /**
     * The forest's undergrowth, on its ground (the ceiling): bushes hanging in clumps, thicker
     * where the trees are thinner.
     */
    private void shrubs(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow, int last, float y1) {
        if (y1 < TOP - 700) {
            return;
        }
        int cell = 26;
        int i0 = Math.floorDiv(ox - 12, cell);
        int i1 = Math.floorDiv(ox + last + 12, cell);
        int k0 = Math.floorDiv(oz - 12, cell);
        int k1 = Math.floorDiv(oz + last + 12, cell);
        for (int k = k0; k <= k1; k++) {
            for (int i = i0; i <= i1; i++) {
                int h = mix(seed, i, k, 0x5B4B);
                if (unit(h, 0) >= 0.45f) {
                    continue;
                }
                float x = (i + 0.1f + 0.8f * unit(h, 10)) * cell;
                float z = (k + 0.1f + 0.8f * unit(h, 20)) * cell;
                float r = (float) Math.sqrt(x * x + z * z);
                if (r < CLEARING || r > RADIUS - 80f) {
                    continue;
                }
                int h2 = mix(h, 1);
                float br = 3.5f + 6f * unit(h2, 0);
                if (br < 0.5f * stride) {
                    // As many bushes a voxel wide as cover what they do.
                    float share = br / (0.5f * stride);
                    if (unit(h2, 20) >= share * share) {
                        continue;
                    }
                    br = 0.5f * stride;
                }
                float c = ceiling(r);
                ball(out, ox, oy, oz, stride, n, fromRow, toRow, x, c - br * 0.45f, z, br, 0.7f, VoxelType.LEAVES, 0);
                if (unit(h2, 10) < 0.5f) {
                    ball(out, ox, oy, oz, stride, n, fromRow, toRow, x + br * 0.8f, c - br * 0.6f, z - br * 0.3f,
                            br * 0.7f, 0.7f, VoxelType.LEAVES, 0);
                }
            }
        }
    }

    /**
     * What the highest tides have left along the back of the beach: heaps of it, silver and dry, with long gaps between them.
     */
    private void driftwood(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow, int last) {
        float far = (float) Math.hypot(Math.max(Math.abs(ox), Math.abs(ox + last)), Math.max(Math.abs(oz), Math.abs(oz + last)));
        if (far < SEA_RADIUS - 260f || stride > 8) {
            return;
        }
        float cx = ox + last * 0.5f;
        float cz = oz + last * 0.5f;
        float middle = (float) Math.atan2(cz, cx);
        float each = 13f / SEA_RADIUS;
        int slots = Math.round((float) (2 * Math.PI) / each);
        int reach = (int) Math.ceil((last * 0.75f + 40f) / 13f);
        int here = Math.round(middle / each);
        for (int i = here - reach; i <= here + reach; i++) {
            float[] d = washed(Math.floorMod(i, slots), each);
            if (d != null) {
                rod(out, ox, oy, oz, stride, n, fromRow, toRow, d[0], d[1], d[2], d[3], d[4], d[5], d[6], VoxelType.DEADWOOD, 1);
            }
        }
    }

    /** Where the most driftwood lies on the beach: a place in the middle of it, x, y and z. For pictures. */
    public float[] driftwood() {
        float each = 13f / SEA_RADIUS;
        int slots = Math.round((float) (2 * Math.PI) / each);
        float[] best = null;
        int most = 0;
        for (int i = 0; i < slots; i++) {
            float[] here = washed(i, each);
            int many = 0;
            for (int k = i - 3; here != null && k <= i + 3; k++) {
                many += washed(Math.floorMod(k, slots), each) != null ? 1 : 0;
            }
            if (many > most) {
                most = many;
                best = here;
            }
        }
        return best;
    }

    /** One piece of driftwood, from end to end and how thick; null if none lies there. */
    private float[] washed(int i, float each) {
        int h = mix(seed, i, 0xD21F);
        float a = i * each;
        float dx = (float) Math.cos(a);
        float dz = (float) Math.sin(a);
        if (unit(h, 0) > 0.1f + 1.1f * bulge.GetNoise(dx * 31f, 5f, dz * 31f)) {
            return null;
        }
        // Where the tide turns: where the beach begins to fall.
        float width = width(BEACH, dx, dz);
        float s = width * (BEACH_LEVEL + 0.04f + 0.3f * unit(h, 10) * unit(h, 20));
        float wall = wallRadius(SEA) + 60f * bulge.GetNoise(dx * 3f, SEA / 400f, dz * 3f);
        int h2 = mix(h, 1);
        float half = 3f + 11f * unit(h2, 0) * unit(h2, 10);
        float radius = 0.45f + 1.5f * unit(h2, 20) * unit(h2, 5);
        float turn = a + 1.5708f + 1.1f * (unit(mix(h, 2), 0) - 0.5f);
        float r = wall - s;
        float[] y = new float[2];
        for (int e = 0; e < 2; e++) {
            float x = r * dx + (2 * e - 1) * half * (float) Math.cos(turn);
            float z = r * dz + (2 * e - 1) * half * (float) Math.sin(turn);
            y[e] = sand(x, z) + 1f + radius * (0.5f + 1.2f * unit(mix(h, 3 + e), 0));
        }
        return new float[]{r * dx - half * (float) Math.cos(turn), y[0], r * dz - half * (float) Math.sin(turn),
                r * dx + half * (float) Math.cos(turn), y[1], r * dz + half * (float) Math.sin(turn), radius};
    }

    /** How high the sand of the beach is at a place. */
    private float sand(float x, float z) {
        float r = (float) Math.sqrt(x * x + z * z);
        float dx = x / r;
        float dz = z / r;
        float y = BEACH;
        for (int i = 0; i < 3; i++) {
            float wall = wallRadius(y) + 60f * bulge.GetNoise(dx * 3f, y / 400f, dz * 3f);
            y = BEACH - falls((wall + 18f * rough.GetNoise(x, y, z) - r) / width(BEACH, dx, dz));
        }
        return y;
    }

    /** For pictures and checks: the mother tree's crown's torn end (x, y, z and which way it lies) and the drowned grove nearest to a place (x, z). */
    public float[] crownEnd() {
        return sea.crownEnd();
    }

    public float[] grove(float x, float z) {
        return sea.grove(x, z);
    }

    /** Where the most timber hangs on the brine, x and z. */
    public float[] timber() {
        return sea.timber();
    }

    /** The seed the rafts are placed with, for {@link Rafts} to find the same ones. */
    public static int raftSeed(long worldSeed) {
        return (int) (worldSeed ^ 0xD0BEL);
    }
}
