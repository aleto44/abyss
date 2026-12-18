package com.example.abyss.world.gen.dome;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.FineShapes;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.roots.Canopy;
import com.example.abyss.world.gen.roots.HollowTree;
import com.example.abyss.world.gen.roots.RootedForest;
import com.example.abyss.world.voxel.VoxelType;

/**
 * The biggest open space in the abyss, {@code 2 * RADIUS} across: the Upside-Down Forest
 * hanging from its ceiling and, 800 blocks below, Oceania's sea on its floor. One generator for
 * both layers, since they are one chamber.
 * <p>
 * <b>The forest</b> hangs from the ceiling, the underside of the Splinters' stone. It grew
 * while the core rested below it and took the core for its sun, so it grows down towards the
 * light, leaning in towards the axis, and its roots go up into the stone for the rain that falls
 * on top of it. The trees, trunks to root tips, are one model ({@link RootedForest}), shared
 * with the Splinters and the Cloud Floor above:
 * <ul>
 *   <li>about ten giants, trunks 84–150 thick hanging 500–630 blocks, with limbs spreading out
 *       and down to crowns some 500 across, their lateral roots snaking along the ceiling;</li>
 *   <li>a forest between them in groves and glades, trunks 26–60 thick, of several kinds, and
 *       young trees in the gaps;</li>
 *   <li>their crowns grown together into one canopy ({@link Canopy}), which hides the sea;</li>
 *   <li>bushes on the ground, vines, and moss hanging from the canopy.</li>
 * </ul>
 * In the middle hangs the dead, hollow trunk of the first tree ({@link HollowTree}), the way
 * down from the Splinters; nothing grows within {@value #CLEARING} of it.
 * <p>
 * <b>The sea</b> ({@link #SEA}): the place where the abyss's water collects, 800 deep. Fresh
 * water on top, and below {@value #HALOCLINE} a hot, heavy brine that stays at the bottom, with
 * a second surface between the two. Fallen trunks float on top as log rafts, with fungus on
 * them; others have sunk to the bed. The walls carry old shorelines: shelves at four levels,
 * one at the sea's surface (a beach), one above it and two drowned, with the ruins of the
 * people who lived beside the core when it rested here. In the middle the sea drains away in a
 * whirlpool whose hollow air core goes down to the Drain.
 */
public final class DomeGenerator extends GridGenerator {

    public static final int TOP = Layer.UPSIDE_DOWN_FOREST.getYStart();
    public static final int SEA = Layer.OCEANIA.getYStart();
    public static final int BOTTOM = Layer.OCEANIA.getYEnd();
    public static final float RADIUS = 2000f;
    /** Below this the sea is brine. */
    public static final int HALOCLINE = -7080;
    /** The ceiling over the geyser is bare within this distance of the axis. */
    public static final float CLEARING = 300f;
    /** The whirlpool's surface: {@code SEA - VORTEX / r²}, reaching the bed at the Drain's radius. */
    static final float DRAIN_RADIUS = 150f;
    static final float VORTEX = (SEA - BOTTOM) * DRAIN_RADIUS * DRAIN_RADIUS;
    /** Old shorelines: shelf tops. The second is the sea's own beach. */
    static final int[] SHORES = {-6440, SEA + 2, -6760, -6920};

    private static final int RAFT_CELL = 170;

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

    private final float[] colCeiling = new float[34 * 34];
    private final float[] colBed = new float[34 * 34];
    private final float[] colSurface = new float[34 * 34];
    private final float[] colHalo = new float[34 * 34];
    private final int[] colVine = new int[34 * 34];
    private final float[] colCanopyTop = new float[34 * 34];
    private final float[] colCanopyBottom = new float[34 * 34];
    private final int[] colMoss = new int[34 * 34];

    public DomeGenerator(long seed) {
        this.seed = (int) (seed ^ 0xD0BEL);
        bulge = noise(seed ^ 0xD0BFL, 1f, 2);
        rough = noise(seed ^ 0xD0C0L, 1f / 35f, 2);
        bed = noise(seed ^ 0xD0C1L, 1f / 160f, 3);
        waves = noise(seed ^ 0xD0C2L, 1f / 40f, 1);
        fungus = noise(seed ^ 0xD0C3L, 1f / 22f, 1);
        roots = RootedForest.forSeed(seed);
        forest = new RootedForest.Stamper(roots);
        canopy = new Canopy(seed);
        hollow = new HollowTree(seed);
    }

    /** The chamber's radius: light falls everywhere in it. */
    public static float meanRadius(int y) {
        return RADIUS;
    }

    /** Height of the ceiling's underside at distance r from the axis (before roughness). */
    public static float ceiling(float r) {
        if (r <= 1100f) {
            return TOP + 1;
        }
        float t = (r - 1100f) / 900f;
        return TOP + 1 - 520f * t * t;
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
            c += 6f * smoothstep(1100f, 1250f, r) * rough.GetNoise(x, z) - heave[0];
            if (heave[1] > 0f) {
                c = Math.min(TOP + 1, c + heave[1]);
            }
            colCeiling[col] = c;
            float rise = smoothstep(1600f, 1990f, r);
            float b = BOTTOM + 4 + 22f * (0.5f + 0.5f * bed.GetNoise(x, z)) + 520f * rise * rise;
            // A lip round the Drain.
            b += 30f * smoothstep(DRAIN_RADIUS + 120f, DRAIN_RADIUS + 10f, r);
            colBed[col] = b;
            colSurface[col] = SEA - VORTEX / Math.max(r * r, 1f);
            colHalo[col] = HALOCLINE + 2.5f * waves.GetNoise(x, z);
            int h = mix(seed, x, z);
            colVine[col] = r > CLEARING && unit(h, 0) < 0.012f ? 4 + (int) (30f * unit(h, 10) * unit(h, 20)) : 0;
            if (canopy.hole(x, z)) {
                colCanopyTop[col] = Float.NEGATIVE_INFINITY;
                colCanopyBottom[col] = 0f;
            } else {
                float m = canopy.mid(x, z);
                colCanopyTop[col] = canopy.top(x, z, m);
                colCanopyBottom[col] = canopy.bottom(x, z, m);
            }
            // Moss and vines hanging from the canopy's underside, over the sea.
            colMoss[col] = unit(h, 20) < 0.06f ? 3 + (int) (40f * unit(mix(h, 3), 0) * unit(mix(h, 3), 10)) : 0;
        }
    }

    // ------------------------------------------------------------------ blocks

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
            return d < 4f && stride == 1 ? VoxelType.DIRT : VoxelType.STONE;
        }
        if (r < HollowTree.reach()) {
            VoxelType h = hollow.block(x, y, z, r, colDx[col], colDz[col], stride);
            if (h != null) {
                return h;
            }
        }
        float wall = RADIUS + 60f * bulge.GetNoise(colDx[col] * 3f, y / 400f, colDz[col] * 3f);
        if (r > wall - 120f) {
            VoxelType w = wallBlock(col, x, y, z, r, wall, stride);
            if (w != null) {
                return w;
            }
        }
        if (r < DRAIN_RADIUS + 3f * rough.GetNoise(x, z) && y < SEA) {
            return VoxelType.AIR; // the whirlpool's hollow core, down to the Drain
        }
        float bedY = colBed[col];
        if (y <= bedY) {
            float d = bedY - y;
            if (d < Math.max(1f, stride)) {
                if (y < colHalo[col]) {
                    return VoxelType.SALT;
                }
                return fungus.GetNoise(x, z) > 0.55f ? VoxelType.MUSHROOM : VoxelType.SAND;
            }
            return d < 5f && stride == 1 ? VoxelType.DIRT : VoxelType.BASALT;
        }
        if (y <= colSurface[col]) {
            return y < colHalo[col] ? VoxelType.BRINE : VoxelType.WATER;
        }
        if (y <= colCanopyTop[col]) {
            float under = colCanopyBottom[col];
            if (y >= under) {
                return VoxelType.LEAVES;
            }
            if (stride == 1 && y > under - colMoss[col]) {
                return VoxelType.VINE;
            }
        }
        if (stride == 1 && colVine[col] > 0 && y > ceil - colVine[col]) {
            return VoxelType.VINE;
        }
        return VoxelType.AIR;
    }

    /** The wall's rock, its old shorelines and their ruins; or null where it is open. */
    private VoxelType wallBlock(int col, int x, int y, int z, float r, float wall, int stride) {
        float into = r - wall - 18f * rough.GetNoise(x, y, z);
        if (into >= 0f) {
            return VoxelType.STONE;
        }
        for (int level : SHORES) {
            float d = level - y;
            if (d < -30f || d > 34f) {
                continue;
            }
            float width = 45f + 25f * bulge.GetNoise(colDx[col] * 9f + level, 0f, colDz[col] * 9f);
            float s = -into; // how far out from the wall
            if (d >= 0f && d < 30f && s < width * (1f - (d / 30f) * (d / 30f))) {
                if (d < Math.max(1f, stride)) {
                    if (level == SEA + 2) {
                        return VoxelType.SAND;
                    }
                    return level > SEA ? VoxelType.GRASS : VoxelType.SAND;
                }
                return VoxelType.STONE;
            }
            if (d < 0f && stride <= 2) {
                VoxelType ruin = ruin(col, level, -d, s, width, stride);
                if (ruin != null) {
                    return ruin;
                }
            }
        }
        return null;
    }

    /** A ruin standing {@code above} blocks over shelf {@code level}, {@code s} out from the wall. */
    private VoxelType ruin(int col, int level, float above, float s, float width, int stride) {
        float angle = colAngle[col];
        float cell = 55f / RADIUS;
        int i = (int) Math.floor((angle + Math.PI) / cell);
        int h = mix(seed, level, i);
        if (unit(h, 0) >= 0.5f) {
            return null;
        }
        float a0 = (float) (-Math.PI + (i + 0.5f) * cell);
        float t = wrapAngle(angle - a0) * RADIUS;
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
        boolean edge = Math.abs(t) > half - 1f || s < s0 + 1f || s > s1 - 1f;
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
        if (y0 < SEA + 40 && y1 > SEA - 30 || y0 < BOTTOM + 600) {
            rafts(out, ox, oy, oz, stride, n, fromRow, toRow, last);
        }
        if (y1 < SEA + 30) {
            return;
        }
        forest.stamp(out, ox, oy, oz, stride, n, fromRow, toRow);
        if (stride <= 4) {
            shrubs(out, ox, oy, oz, stride, n, fromRow, toRow, last, y1);
        }
    }

    /**
     * The forest's undergrowth, on its ground (the ceiling): bushes hanging in clumps, thicker
     * where the trees are thinner.
     */
    private void shrubs(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow, int last, float y1) {
        if (y1 < TOP - 620) {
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
                    continue;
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

    /** Log rafts on the sea and sunken logs on the bed, with fungus on the rafts. */
    private void rafts(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow, int last) {
        float reach = 120f;
        int i0 = Math.floorDiv(ox - (int) reach, RAFT_CELL);
        int i1 = Math.floorDiv(ox + last + (int) reach, RAFT_CELL);
        int k0 = Math.floorDiv(oz - (int) reach, RAFT_CELL);
        int k1 = Math.floorDiv(oz + last + (int) reach, RAFT_CELL);
        for (int k = k0; k <= k1; k++) {
            for (int i = i0; i <= i1; i++) {
                int h = mix(seed, i, k, 0x4AF7);
                if (unit(h, 0) >= 0.55f) {
                    continue;
                }
                float x = (i + 0.2f + 0.6f * unit(h, 10)) * RAFT_CELL;
                float z = (k + 0.2f + 0.6f * unit(h, 20)) * RAFT_CELL;
                float r = (float) Math.sqrt(x * x + z * z);
                if (r < 520f || r > RADIUS - 200f) {
                    continue;
                }
                int h2 = mix(h, 1);
                boolean sunk = unit(h2, 0) < 0.25f;
                float a = unit(h2, 10) * 3.1416f;
                float ca = (float) Math.cos(a);
                float sa = (float) Math.sin(a);
                int logs = 1 + (h2 >>> 30);
                for (int l = 0; l < logs; l++) {
                    int hl = mix(h2, l + 5);
                    float len = 60f + 140f * unit(hl, 0);
                    float rad = 2.5f + 3.5f * unit(hl, 10);
                    float off = (l - (logs - 1) * 0.5f) * 13f;
                    float cx = x - sa * off;
                    float cz = z + ca * off;
                    float cy = sunk ? BOTTOM + 30f + rad : SEA + 0.5f;
                    float ex = 0.5f * len * ca;
                    float ez = 0.5f * len * sa;
                    rod(out, ox, oy, oz, stride, n, fromRow, toRow, cx - ex, cy, cz - ez, cx + ex, cy, cz + ez,
                            rad, VoxelType.WOOD, 1);
                    if (!sunk && stride <= 2) {
                        // Mushrooms feeding on the log: a few big ones, each with small ones round it.
                        for (int m = 0; m < 4; m++) {
                            int hm = mix(hl, m);
                            if (unit(hm, 0) < 0.4f) {
                                continue;
                            }
                            float t = unit(hm, 10) - 0.5f;
                            float mx = cx + 2f * ex * t;
                            float mz = cz + 2f * ez * t;
                            float cap = 1.5f + 2f * unit(hm, 20);
                            FineShapes.mushroom(out, ox, oy, oz, stride, n, fromRow, toRow, mx, cy + rad - 0.4f, mz,
                                    cap * 1.6f, cap, VoxelType.MUSHROOM);
                            for (int s = 0; s < 5 && stride == 1; s++) {
                                int hk = mix(hm, s + 9);
                                float turn = unit(hk, 0) * 6.283f;
                                float d = cap * (0.9f + 0.9f * unit(hk, 10));
                                float sx = mx + (float) Math.cos(turn) * d;
                                float sz = mz + (float) Math.sin(turn) * d;
                                // On the log's top, where it is still under the small one.
                                float across = Math.abs(-(sx - cx) * sa + (sz - cz) * ca);
                                if (across > rad * 0.8f) {
                                    continue;
                                }
                                float top = cy + (float) Math.sqrt(rad * rad - across * across) - 0.3f;
                                float small = 0.25f + 0.5f * unit(hk, 20);
                                FineShapes.mushroom(out, ox, oy, oz, stride, n, fromRow, toRow, sx, top, sz,
                                        small * (1.4f + unit(hk, 4)), small, VoxelType.MUSHROOM);
                            }
                        }
                    }
                }
            }
        }
    }
}
