package com.example.abyss.world.gen.island;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.voxel.VoxelType;

/**
 * The island at the top of the Abyss, as a height field plus the pit cut through it.
 * <p>
 * Seen from the centre outwards:
 * <ol>
 *   <li><b>The pit</b>, about {@value #PIT_RADIUS} blocks in radius, going down through The Edge
 *       and Forest Depths to {@link #FLOOR_Y}. Its wall is cliffs broken by overhanging ledges
 *       that wind down it as staircases ({@link #ledge}), with caves in the wall ({@link #cave}); from {@value #FUNNEL_TOP} down it narrows into a funnel that meets
 *       the Hanging Gardens' shaft. It is the biggest thing on the island.</li>
 *   <li><b>The ring</b>: a rolling slope about {@value #RING_WIDTH} blocks wide, rising from
 *       about 70 blocks above the sea at the pit's lip to about 230 at the foot of the crater
 *       wall, where the town stands. A few vales wind down it, with lakes in them ({@link Vales}).</li>
 *   <li><b>The crater wall</b>, rising steeply to a crest of separate spires 450–750 high.</li>
 *   <li><b>The outer slopes</b>, running down to a ragged coast about
 *       {@value #COAST_RADIUS} blocks out, cut by ridges and gullies.</li>
 *   <li><b>The sea</b>: a shallow shelf off the beaches, then the island's flank drops steeply
 *       to the sea bed at {@value #SEA_BED}, so the island is the top of a cone standing in deep
 *       water, with a few sea stacks.</li>
 * </ol>
 * The island owns every block above {@link #FLOOR_Y} (the Surface, The Edge and Forest Depths); below
 * that the layer generators take over. Not thread-safe (the noise objects are shared): one per
 * generator.
 */
public final class IslandShape {

    /** Sea fills every open block below this y, so the sea's surface is the plane y = 0. */
    public static final int SEA_LEVEL = 0;
    /** The island decides every block above this y. */
    public static final int FLOOR_Y = Layer.FOREST_DEPTHS.getYEnd();
    /** The open sea's floor, away from the island. */
    public static final int SEA_BED = -1400;
    public static final float PIT_RADIUS = 1000f;
    /** The pit narrows from here down to {@link #FLOOR_Y}. */
    static final int FUNNEL_TOP = -1000;
    /** The pit's radius at {@link #FLOOR_Y}, where it meets the Hanging Gardens' shaft. */
    public static final float FUNNEL_RADIUS = 350f;

    /** Ledges: the first top, the spacing between ledge levels, and how many there are. */
    static final int LEDGE_FIRST = -55;
    static final int LEDGE_SPACING = 80;
    public static final int LEDGES = (LEDGE_FIRST - FLOOR_Y - 60) / LEDGE_SPACING + 1;
    /** Furthest a ledge reaches out from the wall, before the funnel limit. */
    static final float LEDGE_MAX_REACH = 230f;
    /** Ledge tops vary this much up and down around the pit. */
    static final float LEDGE_TILT = 14f;
    /** The staircases of ledges down the pit (see {@link #ledge}). */
    static final int STAIRS = 4;
    /** Half the width of a staircase's promontory, in radians, at the least. */
    static final float STAIR_HALF_WIDTH = 0.30f;
    /** The share of a promontory's half-width taken by the ramp down to the next level. */
    static final float RAMP_FRACTION = 0.75f;
    /** How far round the pit a staircase moves per level, in radians: the promontories overlap
     *  just enough that each ramp lands on the next level's promontory. */
    static final float STAIR_ADVANCE = (2f - RAMP_FRACTION) * STAIR_HALF_WIDTH;
    /** Length of the ramp down from the town slope, in half-widths. */
    static final float ENTRY_LENGTH = 1.3f;
    /** Where a promontory tapers off past its ends, in half-widths. */
    static final float STAIR_TIP = 0.08f;
    /** How far a ramp reaches out from the wall. */
    static final float RAMP_REACH = 44f;
    /** Caves: the height band, how far behind the wall face they reach, and their noise width. */
    static final int CAVE_TOP = 20;
    static final int CAVE_BOTTOM = FUNNEL_TOP;
    static final float CAVE_DEPTH = 40f;
    static final float CAVE_WIDTH = 0.13f;
    /** Furthest a grotto goes into the wall. */
    static final float GROTTO_MAX_DEPTH = 60f;
    /** There is no sea anywhere within this distance of the centre. */
    public static final float DRY_RADIUS = 1350f;
    /** No terrain is higher than this. */
    public static final int MAX_HEIGHT = 1000;

    static final float RING_WIDTH = 620f;
    static final float CREST_OFFSET = 300f;
    static final float COAST_RADIUS = 3300f;

    private final FastNoiseLite around;
    private final FastNoiseLite warpX;
    private final FastNoiseLite warpZ;
    private final FastNoiseLite hills;
    private final FastNoiseLite crestRidges;
    private final FastNoiseLite gullies;
    private final FastNoiseLite fine;
    private final FastNoiseLite islets;
    private final FastNoiseLite pitWall;
    private final FastNoiseLite forest;
    private final FastNoiseLite glades;
    private final FastNoiseLite strata;
    private final int seed;

    public IslandShape(long seed) {
        this.seed = (int) seed;
        around = noise(seed ^ 0x1A11L, 1f, FastNoiseLite.FractalType.FBm, 1);
        warpX = noise(seed ^ 0x2B22L, 1f / 1300f, FastNoiseLite.FractalType.FBm, 3);
        warpZ = noise(seed ^ 0x3C33L, 1f / 1300f, FastNoiseLite.FractalType.FBm, 3);
        hills = noise(seed ^ 0x4D44L, 1f / 320f, FastNoiseLite.FractalType.FBm, 3);
        crestRidges = noise(seed ^ 0x5E55L, 1f / 150f, FastNoiseLite.FractalType.Ridged, 3);
        gullies = noise(seed ^ 0x6F66L, 1f, FastNoiseLite.FractalType.Ridged, 1);
        fine = noise(seed ^ 0x7077L, 1f / 28f, FastNoiseLite.FractalType.FBm, 2);
        islets = noise(seed ^ 0x8188L, 1f / 520f, FastNoiseLite.FractalType.FBm, 3);
        pitWall = noise(seed ^ 0x9299L, 1f / 38f, FastNoiseLite.FractalType.FBm, 3);
        forest = noise(seed ^ 0xA3AAL, 1f / 420f, FastNoiseLite.FractalType.FBm, 3);
        glades = noise(seed ^ 0xA3ABL, 1f / 46f, null, 1);
        strata = noise(seed ^ 0xB4BBL, 1f / 380f, null, 1);
        curtains = noise(seed ^ 0xC5CCL, 1f, FastNoiseLite.FractalType.FBm, 2);
        caveA = noise(seed ^ 0xD6DDL, 1f / 64f, null, 1);
        caveB = noise(seed ^ 0xE7EEL, 1f / 64f, null, 1);
        caveRegion = noise(seed ^ 0xF8FFL, 1f / 260f, null, 1);
        float spin = (mix(this.seed, 0x57A1) >>> 8 & 1023) / 1023f * (float) (2 * Math.PI);
        for (int i = 0; i < STAIRS; i++) {
            int h = mix(this.seed, i, 0x57A2);
            stairPhase[i] = spin + i * (float) (2 * Math.PI) / STAIRS + 0.4f * (((h >>> 8) & 1023) / 1023f - 0.5f);
            for (int k = 0; k < LEDGES; k++) {
                int hk = mix(this.seed, i * 64 + k, 0x57A3);
                // Never narrower than STAIR_HALF_WIDTH, so each ramp still lands on the next level.
                stairHalfWidth[i][k] = STAIR_HALF_WIDTH * (1f + 0.25f * ((hk >>> 8) & 1023) / 1023f);
                stairReach[i][k] = 110f + 110f * ((hk >>> 18) & 1023) / 1023f;
            }
        }
        for (int k = 0; k < LEDGES; k++) {
            java.util.List<Float> g = new java.util.ArrayList<>();
            for (int i = 0; i < STAIRS; i++) {
                int h = mix(this.seed, i * 64 + k, 0x6A07);
                int n = 1 + (h & 1) + ((h >>> 1) & 1);
                for (int j = 0; j < n; j++) {
                    int hj = mix(h, j, 0x6A08);
                    // Spread along the promontory's flat part, clear of the ramp.
                    float u = RAMP_FRACTION - 0.9f + (1.75f - RAMP_FRACTION) * (j + 0.5f + 0.6f * (((hj >>> 4) & 255) / 255f - 0.5f)) / n;
                    g.add(stairCentre(i, k) + u * stairHalfWidth[i][k]);
                    g.add(6f + 6f * ((hj >>> 12) & 255) / 255f);
                    g.add(8f + 7f * ((hj >>> 20) & 255) / 255f);
                    g.add(25f + (GROTTO_MAX_DEPTH - 25f) * ((hj >>> 24) & 255) / 255f);
                    g.add(6.28f * (hj & 15) / 16f);
                }
            }
            grottos[k] = new float[g.size()];
            for (int j = 0; j < g.size(); j++) {
                grottos[k][j] = g.get(j);
            }
        }
        double[] heads = new double[STAIRS];
        for (int i = 0; i < STAIRS; i++) {
            heads[i] = stairHead(i);
        }
        vales = new Vales(this.seed, heads, this::natural, this::ledgeSurface, (dx, dz) -> {
            float pitR = pitRadius(dx, dz);
            return new float[]{pitR, wallFoot(dx, dz, pitR)};
        });
    }

    /** The valleys and lake basins of the ring. */
    private final Vales vales;
    private final FastNoiseLite curtains;
    private final FastNoiseLite caveA;
    private final FastNoiseLite caveB;
    private final FastNoiseLite caveRegion;
    private final float[] stairPhase = new float[STAIRS];
    private final float[][] stairHalfWidth = new float[STAIRS][LEDGES];
    private final float[][] stairReach = new float[STAIRS][LEDGES];
    /** Per ledge level, its grottos: angle, half-width, height, depth and meander phase each. */
    private final float[][] grottos = new float[LEDGES][];

    private static FastNoiseLite noise(long seed, float frequency, FastNoiseLite.FractalType fractal, int octaves) {
        FastNoiseLite n = new FastNoiseLite((int) seed);
        n.SetNoiseType(FastNoiseLite.NoiseType.OpenSimplex2);
        n.SetFrequency(frequency);
        if (fractal != null) {
            n.SetFractalType(fractal);
            n.SetFractalOctaves(octaves);
        }
        return n;
    }

    /**
     * Noise that varies only with the direction from the centre: sampled on a circle of
     * radius {@code scale}, so roughly {@code scale} bumps go round the island.
     */
    private float around(float dx, float dz, float scale, float offset) {
        return around.GetNoise(dx * scale + offset, dz * scale - offset);
    }

    /** Pit radius in the direction (dx, dz) (a unit vector), at the top of the pit. */
    public float pitRadius(float dx, float dz) {
        return PIT_RADIUS * (1f + 0.05f * around(dx, dz, 3f, 101f) + 0.025f * around(dx, dz, 9f, 131f));
    }

    /** How far out the crater wall's foot is in a direction whose pit radius is {@code pitR}. */
    float wallFoot(float dx, float dz, float pitR) {
        return pitR + RING_WIDTH + 70f * around(dx, dz, 3f, 11f);
    }

    /** Ground height at a column: the top of the highest solid block is at floor(height). */
    public float height(float x, float z) {
        return vales.shape(x, z, (float) Math.sqrt(x * x + z * z), natural(x, z));
    }

    /** The middles of the lake basins on the ring, x and z of each. */
    public java.util.List<float[]> lakeBasins() {
        return vales.lakes();
    }

    /** {@link #height} without the vales. */
    float natural(float x, float z) {
        float r = (float) Math.sqrt(x * x + z * z);
        float inv = 1f / Math.max(r, 1f);
        float dx = x * inv;
        float dz = z * inv;

        float pitR = pitRadius(dx, dz);
        float ringOuter = wallFoot(dx, dz, pitR);
        float crestR = ringOuter + CREST_OFFSET + 50f * around(dx, dz, 4f, 23f);
        // Crest height: a broad swell around the circle plus finer variation, which belongs to the
        // crest only (carried down the outer slopes it draws streaks along the fall line).
        float crestBase = 540f + 110f * around(dx, dz, 7f, 37f);
        float crestH = crestBase + 45f * around(dx, dz, 17f, 53f);

        // The town slope: gentle at the lip, steepening towards the crater wall.
        float u = clamp01((r - pitR) / (ringOuter - pitR));
        float ringH = 70f + 160f * (float) Math.pow(u, 1.5) + 12f * hills.GetNoise(x, z);
        float h;
        if (r <= ringOuter) {
            float lip = 1f - clamp01((r - pitR) / 30f);
            h = ringH - 6f * lip * lip;
        } else if (r <= crestR) {
            float s = (r - ringOuter) / (crestR - ringOuter);
            float e = (float) Math.pow(s * s * (3f - 2f * s), 1.8);
            h = ringH + (crestH - ringH) * e;
        } else {
            // Warp the outer island so the coast is ragged; the warp fades in past the crest
            // so the crest itself stays where the crater wall put it.
            float warp = 430f * smoothstep(crestR, crestR + 700f, r);
            float wx = x + warp * warpX.GetNoise(x, z);
            float wz = z + warp * warpZ.GetNoise(x, z);
            float rw = (float) Math.sqrt(wx * wx + wz * wz);
            float winv = 1f / Math.max(rw, 1f);
            float coastR = COAST_RADIUS * (1f + 0.15f * around(wx * winv, wz * winv, 2.2f, 71f)
                    + 0.07f * around(wx * winv, wz * winv, 6f, 89f));
            float t = Math.max(0f, (rw - crestR) / (coastR - crestR));
            if (t < 1f) {
                float fineFade = clamp01(1f - (rw - crestR) / 200f);
                h = (crestBase + (crestH - crestBase) * fineFade) * (float) Math.pow(1f - t, 1.6);
                // Spurs and valleys on the slopes, from ridged noise in world space (stretching
                // it along the radius made the slopes look combed).
                float g = gullies.GetNoise(x / 260f, z / 260f);
                float bump = 4f * t * (1f - t);
                float gullyStrength = 0.55f + 0.45f * around(dx, dz, 3f, 151f);
                h += (70f * g * gullyStrength + 40f * hills.GetNoise(x * 0.6f, z * 0.6f)) * bump;
            } else {
                // A shallow shelf off the beaches, then the island's flank drops to the sea bed.
                float d = rw - coastR;
                h = -(0.04f * d + 28f * (1f - (float) Math.exp(-d / 260f)));
                float drop = smoothstep(380f, 2100f, d);
                float g = gullies.GetNoise(x / 340f, z / 340f);
                h += (SEA_BED + 60f - h) * drop + (110f * g) * 4f * drop * (1f - drop);
                h += (6f + 20f * drop) * hills.GetNoise(x, z);
                if (d > 250f && d < 1800f) {
                    // Sea stacks: steep-sided, standing up from wherever the floor is.
                    float n = islets.GetNoise(x * 1.5f, z * 1.5f);
                    float stack = -40f + 150f * smoothstep(0.78f, 0.95f, n);
                    float k = smoothstep(0.74f, 0.79f, n);
                    h = Math.max(h, h + (stack - h) * k);
                }
            }
        }
        // Separate peaks and saddles along the crest: ridged noise, sharpened so the tops are
        // spires and the gaps between them stay low.
        float crestBand = 1f - clamp01(Math.abs(r - crestR) / 240f);
        if (crestBand > 0f) {
            float ridge = 0.5f + 0.5f * crestRidges.GetNoise(x, z);
            float peaks = 0.5f + 0.5f * hills.GetNoise(x * 2.5f + 900f, z * 2.5f - 900f);
            h += (260f * ridge * ridge * (0.4f + 0.6f * peaks) - 70f) * crestBand * crestBand;
        }
        h += 2.2f * fine.GetNoise(x, z);
        return Math.min(h, MAX_HEIGHT);
    }

    /**
     * The pit wall's mean distance from the axis at height {@code y}, for a column whose pit
     * radius at the top is {@code pitR}: it leans in slightly down to {@value #FUNNEL_TOP}, then
     * narrows into the funnel.
     */
    public static float wallRadius(int y, float pitR) {
        float edge = pitR * (1f - 0.08f * clamp01(-y / (float) -FUNNEL_TOP));
        if (y < FUNNEL_TOP) {
            float f = smoothstep(FUNNEL_TOP, FLOOR_Y, y);
            edge += (FUNNEL_RADIUS * pitR / PIT_RADIUS - edge) * f;
        }
        return edge;
    }

    /**
     * Whether the pit has cut away the block at (x, y, z), ledges aside; only meaningful below
     * the ground. The wall is rough on the scale of tens of blocks.
     */
    public boolean inPit(float x, int y, float z, float r, float pitR) {
        float edge = wallRadius(y, pitR);
        if (r < edge - 40f) {
            return true;
        }
        if (r > edge + 40f) {
            return false;
        }
        return r < edge + wallRoughness(x, y, z, r, edge);
    }

    /**
     * How far the rough pit wall stands back from its mean radius {@code edge}, about ±22, in the
     * direction of (x, z), which is {@code r} from the axis. It is the same all along that direction,
     * so behind the wall's face there is only rock: were it to change on the way in, pieces of rock
     * would hang in the air before the wall. The Hanging Gardens' wall uses it too, so the two meet
     * without a seam.
     */
    public float wallRoughness(float x, int y, float z, float r, float edge) {
        float k = edge / r;
        return 22f * pitWall.GetNoise(x * k, y * 1.5f, z * k);
    }

    /** Distance outwards from the rough pit wall at (x, y, z) (negative inside the pit). */
    public float wallDepth(float x, int y, float z, float r, float pitR) {
        float edge = wallRadius(y, pitR);
        return r - edge - wallRoughness(x, y, z, r, edge);
    }

    // ------------------------------------------------------------------ ledges

    /**
     * Ledges are shelves of rock standing out from the pit wall, flat and grassy on top with a
     * cliff below that curves back into the wall, so they overhang. They come in levels
     * {@value #LEDGE_SPACING} blocks apart, and Ledge {@code k}'s top is near {@link #ledgeLevel}.
     * <p>
     * They make {@value #STAIRS} staircases that wind down the pit, so it can be walked: on
     * each, the promontory of one level (about {@code 2 * STAIR_HALF_WIDTH} radians wide) ends in
     * a ramp down to the next level's, which carries on round the pit from there. At the top
     * each staircase starts with a ramp down from the town slope at the pit's lip.
     */
    public static int ledgeLevel(int k) {
        return LEDGE_FIRST - k * LEDGE_SPACING;
    }

    /** Height of ledge {@code k}'s level in direction (dx, dz), before ramps. */
    private float levelTop(int k, float dx, float dz) {
        int hash = mix(seed, k, 0x51ED);
        float jitter = ((hash >>> 8) & 255) / 255f - 0.5f;
        return ledgeLevel(k) + 22f * jitter + LEDGE_TILT * around(dx, dz, 1.2f, 500f + k * 53f);
    }

    /**
     * Ledge {@code k} in the direction at {@code angle} radians ((dx, dz) is its unit vector):
     * writes how far it reaches out from the wall (0 for a gap) to {@code out[0]} and the
     * height of its top at the wall to {@code out[1]}.
     */
    public void ledge(int k, float angle, float dx, float dz, float pitR, float[] out) {
        float base = levelTop(k, dx, dz);
        float reach = 0f;
        float top = base;
        for (int i = 0; i < STAIRS; i++) {
            float hw = stairHalfWidth[i][k];
            float u = wrapAngle(angle - stairCentre(i, k)) / hw;
            float end = k == 0 ? 1f + ENTRY_LENGTH : 1f;
            if (u < -1f - STAIR_TIP || u > end + STAIR_TIP) {
                continue;
            }
            float r = stairReach[i][k] * (0.8f + 0.2f * around(dx, dz, 5f, 900f + k * 17f + i * 5f));
            float t = base;
            if (u < RAMP_FRACTION - 1f && k + 1 < LEDGES) {
                // The ramp down to the next level, narrowing to a path.
                float ramp = clamp01((RAMP_FRACTION - 1f - u) / RAMP_FRACTION);
                t = base + (levelTop(k + 1, dx, dz) - base) * ramp;
                r += (RAMP_REACH - r) * smoothstep(0f, 0.3f, ramp);
            } else if (k == 0 && u > 1f) {
                // The way in from the town slope.
                float ramp = clamp01((u - 1f) / ENTRY_LENGTH);
                float lip = height((pitR + 10f) * dx, (pitR + 10f) * dz);
                t = base + (lip - base) * ramp;
                r += (RAMP_REACH - r) * smoothstep(0f, 0.3f, ramp);
            }
            r *= smoothstep(-1f - STAIR_TIP, -1f, u) * smoothstep(end + STAIR_TIP, end, u);
            if (r > reach) {
                reach = r;
                top = t;
            }
        }
        // The funnel is terraced all the way round.
        float funnel = smoothstep(FUNNEL_TOP + 60f, FUNNEL_TOP - 160f, ledgeLevel(k));
        if (funnel > 0f) {
            float size = 0.55f + 0.45f * (0.5f + 0.5f * around(dx, dz, 0.7f, 700f + k * 11f));
            reach = Math.max(reach, LEDGE_MAX_REACH * size * funnel);
        }
        // In the funnel, keep the middle open down to the shaft below; and the lowest ledges are
        // thin enough to end above the floor, so none is cut off flat by it.
        float floorFit = Math.max(0f, (top - FLOOR_Y - 32f) / 0.45f);
        out[0] = Math.min(Math.min(reach, floorFit), 0.45f * wallRadius(ledgeLevel(k), pitR));
        out[1] = top;
    }

    /** The angle at which staircase {@code i} leaves the pit's lip: the top of its first ramp. */
    double stairHead(int i) {
        return stairPhase[i] + stairHalfWidth[i][0] * (1f + ENTRY_LENGTH);
    }

    /** Centre angle of staircase {@code i}'s promontory at level {@code k}. */
    private float stairCentre(int i, int k) {
        return stairPhase[i] - k * STAIR_ADVANCE;
    }

    // For whoever looks for a place on one ({@code world.gen.places}).

    /** How many levels of ledges there are. */
    public static int ledges() {
        return LEDGES;
    }

    /** About how high a level of ledges is, before its ramps: {@link #ledge} has it exactly. */
    public static int ledgeHeight(int k) {
        return ledgeLevel(k);
    }

    /** How many staircases wind down the pit. */
    public static int stairs() {
        return STAIRS;
    }

    /** The direction in which staircase {@code i}'s ramp down from level {@code k} has come so far down, 0 at its head to 1 at its foot. */
    public double rampAt(int i, int k, double down) {
        return stairCentre(i, k) + (RAMP_FRACTION - 1f - down * RAMP_FRACTION) * stairHalfWidth[i][k];
    }

    /** The caves at the back of a level's ledges: for each its direction, half its width, its height and its depth. */
    public float[][] grottosAt(int k) {
        float[][] out = new float[grottos[k].length / 5][];
        for (int j = 0; j < out.length; j++) {
            out[j] = java.util.Arrays.copyOfRange(grottos[k], j * 5, j * 5 + 4);
        }
        return out;
    }

    /** {@code a} wrapped into −π..π. */
    static float wrapAngle(float a) {
        float twoPi = (float) (2 * Math.PI);
        a %= twoPi;
        if (a > Math.PI) {
            a -= twoPi;
        } else if (a < -Math.PI) {
            a += twoPi;
        }
        return a;
    }

    /** Thickness of a ledge at the wall, for its reach. */
    static float ledgeThickness(float reach) {
        return 30f + 0.45f * reach;
    }

    /** Deepest a ledge's rock can hang below its level: a ramp's foot is a level lower. */
    static final float LEDGE_MAX_DROP = 2 * LEDGE_TILT + 22f + LEDGE_SPACING + 30f + 0.45f * LEDGE_MAX_REACH;
    /** Highest a ledge's top can be above its level: the ramps up to the town slope. */
    static final float LEDGE_MAX_RISE = 110f - LEDGE_FIRST;

    // ------------------------------------------------------------------ caves

    /**
     * Whether one of ledge {@code k}'s grottos has cut the wall's rock at height {@code y}, in
     * the direction at {@code angle}, {@code r} blocks from the axis and {@code into} blocks
     * behind the pit wall's mean surface. Grottos are caves at the back of the staircases'
     * promontories, 12–24 blocks wide and 25–{@value #GROTTO_MAX_DEPTH} deep, with an arched
     * roof and a floor level with the ledge's top ({@code floor}), so they can be walked into.
     * They narrow and wind as they go in.
     */
    public boolean grotto(int k, float angle, float r, float into, int y, float floor) {
        float v = y - floor;
        if (v <= 0f || v > 16f) {
            return false;
        }
        float d = Math.max(into, 0f);
        float[] g = grottos[k];
        for (int j = 0; j < g.length; j += 5) {
            float depth = g[j + 3];
            if (d >= depth) {
                continue;
            }
            float l = wrapAngle(angle - g[j]) * r;
            if (Math.abs(l) > g[j + 1] + 8f) {
                continue;
            }
            float f = d / depth;
            float lat = l - 6f * f * (float) Math.sin(d / 9f + g[j + 4]);
            float w = g[j + 1] * (1f - 0.45f * f) * (float) Math.sqrt(1f - smoothstep(0.75f, 1f, f));
            if (Math.abs(lat) >= w) {
                continue;
            }
            float q = lat / w;
            if (v < g[j + 2] * (1f - 0.35f * f) * (float) Math.sqrt(1f - q * q)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a cave has cut the wall's rock at (x, y, z), {@code into} blocks behind the pit
     * wall's mean surface. Caves are winding tunnels a few blocks across that start at the wall
     * face (so their mouths open onto the cliffs and the ledges) and die out within
     * {@value #CAVE_DEPTH} blocks of it; {@code boost} (0..1) widens them, where they open onto
     * a ledge.
     */
    public boolean cave(float x, int y, float z, float into, float boost) {
        if (y > CAVE_TOP || y < CAVE_BOTTOM || into > CAVE_DEPTH) {
            return false;
        }
        float fade = smoothstep(CAVE_DEPTH, CAVE_DEPTH * 0.45f, into)
                * smoothstep(CAVE_TOP, CAVE_TOP - 40f, y) * smoothstep(CAVE_BOTTOM, CAVE_BOTTOM + 60f, y);
        float w = CAVE_WIDTH * (1f + 0.6f * boost) * fade;
        if (w <= 0f) {
            return false;
        }
        float ys = y * 1.8f;
        if (Math.abs(caveA.GetNoise(x, ys, z)) >= w || Math.abs(caveB.GetNoise(x, ys, z)) >= w) {
            return false;
        }
        // Caves come in clusters, with plain cliff between.
        return caveRegion.GetNoise(x, y * 0.5f, z) > -0.35f + 0.3f * (1f - boost);
    }

    /**
     * How far out from the wall ledge {@code k} reaches at {@code d} blocks below its top
     * (before roughness): full reach near the top, curving back into the wall underneath.
     */
    public static float ledgeProfile(float reach, float d) {
        float t = d / ledgeThickness(reach);
        if (t < 0f || t > 1f) {
            return -1f;
        }
        return reach * (1f - t * t);
    }

    /** Roughness of a ledge's edge at (x, y, z), ±1. To be asked on the edge itself, like {@link #wallRoughness}. */
    public float ledgeRoughness(float x, int y, float z) {
        return pitWall.GetNoise(x * 1.3f + 517f, y * 1.2f, z * 1.3f - 211f);
    }

    /** Fine height variation of ledge tops at a column, about ±2. */
    public float ledgeSurface(float x, float z) {
        return 2.2f * fine.GetNoise(x, z);
    }

    /**
     * Vines hanging down the pit wall in Forest Depths: true where a curtain hangs at the
     * column's direction and height.
     */
    public boolean vineCurtain(float dx, float dz, int y) {
        if (y > Layer.FOREST_DEPTHS.getYStart() + 60) {
            return false;
        }
        float fadeIn = smoothstep(Layer.FOREST_DEPTHS.getYStart() + 60, Layer.FOREST_DEPTHS.getYStart() - 120, y);
        float n = curtains.GetNoise(dx * 45f, y / 120f, dz * 45f);
        return n > 0.55f - 0.35f * fadeIn;
    }

    /**
     * How much forest grows at a column, 0..1, before slope and height limits: woods with glades in them, and between the woods
     * only a tree here and there. By the pit there are fewer of them, for the town and its fields.
     */
    public float forest(float x, float z, boolean byThePit) {
        float n = forest.GetNoise(x, z);
        float wood = byThePit ? smoothstep(0.04f, 0.2f, n) : smoothstep(-0.08f, 0.12f, n);
        float glade = wood > 0 ? smoothstep(0.42f, 0.62f, glades.GetNoise(x, z)) : 0;
        return 0.045f + 0.955f * wood * (1 - 0.94f * glade);
    }

    /** Rock of the island: tan and ochre bands, fading into grey stone from about y = 40 down. */
    public VoxelType rock(int x, int y, int z) {
        return rock(y, bandShift(x, z));
    }

    /** How far up the bands of {@link #rock} are shifted at a column. */
    float bandShift(int x, int z) {
        return 16f * strata.GetNoise(x, z);
    }

    /** {@link #rock} at a column whose {@link #bandShift} is known. */
    VoxelType rock(int y, float bandShift) {
        float yy = y + bandShift;
        int band = Math.floorDiv((int) Math.floor(yy), 5);
        int hash = mix(seed, band);
        if (y < 40 && ((hash >>> 8) & 255) < Math.min(255, (40 - y) * 255 / 260)) {
            return VoxelType.STONE;
        }
        return (hash & 3) == 0 ? VoxelType.OCHRE : VoxelType.SANDSTONE;
    }

    /** Small deterministic hash of two ints. */
    static int mix(int a, int b) {
        int h = a * 0x27d4eb2d ^ b * 0x165667b1;
        h ^= h >>> 15;
        h *= 0x85ebca6b;
        h ^= h >>> 13;
        return h;
    }

    static int mix(int a, int b, int c) {
        return mix(mix(a, b), c);
    }

    int seed() {
        return seed;
    }

    static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    static float smoothstep(float e0, float e1, float x) {
        float t = clamp01((x - e0) / (e1 - e0));
        return t * t * (3f - 2f * t);
    }
}
