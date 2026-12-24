package com.example.abyss.world.gen.cloud;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.Strands;
import com.example.abyss.world.gen.roots.HollowTree;
import com.example.abyss.world.gen.roots.RootedForest;
import com.example.abyss.world.gen.splinters.SplintersShape;
import com.example.abyss.world.voxel.VoxelType;

/**
 * The Cloud Floor: where the Throat opens out, the air spreads and cools, and its moisture
 * condenses into cloud, as fog forms in a bottle when the pressure drops; and the cooler it
 * gets on the way down, the more of it condenses, bank under bank.
 * <ul>
 *   <li><b>The hall</b>: the Throat's mouth in the middle of a nearly flat ceiling, which runs
 *       out to a wall about {@value #WALL_RADIUS} from the axis, some 2,600 blocks above the land.</li>
 *   <li><b>The land</b>: the top of the Splinters' stone, with the forest's roots sprawling
 *       over it, braided and branching, the stone heaved into broken slabs along every one and
 *       into a hill over each great tree ({@link SplintersShape}, {@link RootedForest}). In the
 *       middle the Hollow's root lifted the highest mountain of all, and broke off at its
 *       summit; its dead roots pour down the mountain's flanks.</li>
 *   <li><b>The deck</b>: {@code CLOUD} from about {@value #DECK_BASE} up to
 *       {@value #DECK_TOP}, its top billowing and torn in places. Above it the light is
 *       bright; inside you see almost nothing; below it is grey.</li>
 *   <li><b>The banks</b>: under the deck, {@value #BANKS} layers of separate cumulus clouds
 *       ({@link Cumulus}), flat underneath and heaped up in rounded puffs, with clear air
 *       between them; the lowest drift among the spires. Falling, you go in and out of them and lose sight of where you were going.</li>
 *   <li><b>Rain</b>: thin streams of falling water from the deck's underside to the floor.</li>
 * </ul>
 */
public final class CloudFloorGenerator extends GridGenerator {

    public static final int TOP = Layer.CLOUD_FLOOR.getYStart();
    public static final int BOTTOM = Layer.CLOUD_FLOOR.getYEnd();
    public static final float WALL_RADIUS = 3200f;
    public static final int DECK_TOP = TOP - 330;
    public static final int DECK_BASE = TOP - 385;
    /** The cloud banks under the deck: how many, and the height of each one's flat underside. */
    public static final int BANKS = 5;
    public static final int[] BANK_BASE = {TOP - 700, TOP - 1060, TOP - 1420, TOP - 1780, TOP - 2140};
    /** Blocks below the top over which the ceiling runs out from the Throat to the wall. */
    static final int FLARE = 250;
    private final int seed;
    private final FastNoiseLite bulge;
    private final FastNoiseLite rough;
    private final FastNoiseLite billow;
    private final FastNoiseLite billowFine;
    private final SplintersShape land;
    private final RootedForest.Stamper forest;

    /** Per grid column: the deck's top and underside, and the land. */
    private final float[] deckTop = new float[34 * 34];
    private final float[] deckBase = new float[34 * 34];
    private final boolean[] colRain = new boolean[34 * 34];
    /** Per grid column and bank: the cloud's underside and top, or top below base where there is none. */
    private static final int SPANS = 10;
    private final float[] cloudSpan = new float[34 * 34 * SPANS * 2];
    private final int[] cloudSpans = new int[34 * 34];
    private final float[] spanAt = new float[SPANS * 2];
    private final Cumulus cumulus;
    private final boolean[] colGround = new boolean[34 * 34];
    private final float[] colRock = new float[34 * 34];
    private final float[] colTop = new float[34 * 34];
    private final float[] colLift = new float[34 * 34];
    /** Per grid column: the heaved blocks of the stone that may reach into it. */
    private final int[] colJoints = new int[34 * 34 * 6];
    private final int[] colJointCount = new int[34 * 34];

    public CloudFloorGenerator(long seed) {
        this.seed = (int) (seed ^ 0xC10DL);
        bulge = noise(seed ^ 0xC10EL, 1f, 2);
        rough = noise(seed ^ 0xC10FL, 1f / 30f, 2);
        billow = noise(seed ^ 0xC110L, 1f / 140f, 3);
        billowFine = noise(seed ^ 0xC111L, 1f / 26f, 1);
        cumulus = new Cumulus(seed, BANK_BASE, WALL_RADIUS);
        land = new SplintersShape(seed);
        forest = new RootedForest.Stamper(land.forest());
    }

    /** The hall's mean radius at height y: the Throat's at the top, running out to the wall. */
    public static float meanRadius(int y) {
        float t = clamp01((TOP - y) / (float) FLARE);
        float e = 1f - (1f - t) * (1f - t) * (1f - t);
        return 60f + (WALL_RADIUS - 60f) * e;
    }

    @Override
    protected void columns(int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        for (int col = 0; col < n * n; col++) {
            int x = colX[col];
            int z = colZ[col];
            colRain[col] = stride <= 2 && Strands.longest(x, z, stride, this::rain) > 0;
            float b = billow.GetNoise(x, z);
            float f = billowFine.GetNoise(x, z);
            // Its top a sea of cloud, heaped in soft rounded swells.
            float swell = 0.5f + 0.5f * b;
            deckTop[col] = DECK_TOP - 8f + 30f * swell * swell + 3f * f;
            // Torn: where the billow is lowest the deck thins to nothing.
            // Its underside hangs in broad soft bulges (stratocumulus), lightly knobbled.
            float sag = 0.5f + 0.5f * billow.GetNoise(x * 1.9f + 900f, z * 1.9f - 300f);
            deckBase[col] = DECK_BASE - 34f * sag * sag + 3f * billowFine.GetNoise(x + 500f, z - 500f)
                    + 40f * smoothstep(-0.45f, -0.75f, b);
            // The banks' separate clouds, cumulus heaps (Cumulus).
            int spans = cumulus.spans(x, z, spanAt);
            cloudSpans[col] = spans;
            System.arraycopy(spanAt, 0, cloudSpan, col * SPANS * 2, 2 * spans);
            int[] near = colR[col] < WALL_RADIUS ? land.joints().near(x, z) : null;
            int c = 0;
            if (near != null) {
                for (int m : near) {
                    if (c < 6 && land.joints().covers(m, x, z)) {
                        colJoints[col * 6 + c++] = m;
                    }
                }
            }
            colJointCount[col] = c;
            boolean g = colR[col] < WALL_RADIUS + 60f && land.ground(x, z);
            colGround[col] = g;
            if (g) {
                colRock[col] = land.rock;
                colTop[col] = land.top;
                colLift[col] = land.lift;
            }
        }
    }

    @Override
    protected VoxelType fineCube(int col, float x, float y, float z, int stride) {
        return land.hollow().cube(x, y, z, stride);
    }

    @Override
    protected VoxelType block(int col, int x, int y, int z, int stride) {
        float r = colR[col];
        float wall = meanRadius(y);
        float hall = smoothstep(TOP, TOP - FLARE, y);
        if (r > wall - 90f) {
            float w = wall + 55f * hall * bulge.GetNoise(colDx[col] * 3f, y / 300f, colDz[col] * 3f);
            float into = r - w - (r > w + 30f ? 0f : 14f * rough.GetNoise(x, y, z));
            if (into >= 0f) {
                return y < deckBase[col] ? VoxelType.BASALT : VoxelType.STONE;
            }
        }
        if (r < HollowTree.reach()) {
            VoxelType h = land.hollow().block(x, y, z, r, colDx[col], colDz[col], stride);
            if (h != null) {
                return h;
            }
        }
        // Heaved blocks of the stone: not looked for deep in the ground, where all is stone anyway.
        int heaved = colJointCount[col];
        if (heaved > 0 && !(colGround[col] && y < colRock[col] - 3f)) {
            for (int c = 0; c < heaved; c++) {
                int m = colJoints[col * 6 + c];
                if (y >= land.joints().minY(m) && y <= land.joints().maxY(m)) {
                    VoxelType t = land.jointBlock(m, x, y, z, stride);
                    if (t != null) {
                        return t;
                    }
                }
            }
        }
        if (colGround[col] && y <= colTop[col]) {
            return land.material(x, y, z, colRock[col], colTop[col], colLift[col], stride);
        }
        if (y <= deckTop[col] && y >= deckBase[col] && y < TOP - 40) {
            return VoxelType.CLOUD;
        }
        if (y < deckBase[col]) {
            for (int k = 0, i = col * SPANS * 2; k < cloudSpans[col]; k++, i += 2) {
                if (y >= cloudSpan[i] && y <= cloudSpan[i + 1]) {
                    return VoxelType.CLOUD;
                }
            }
        }
        if (y < deckBase[col] && colRain[col]) {
            return VoxelType.FALLING_WATER;
        }
        return VoxelType.AIR;
    }

    @Override
    protected void stamp(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        if (oy + fromRow * stride > TOP - 40) {
            return;
        }
        land.boulders(out, ox, oy, oz, stride, n, fromRow, toRow);
        forest.stamp(out, ox, oy, oz, stride, n, fromRow, toRow);
        land.hollow().stamp(out, ox, oy, oz, stride, n, fromRow, toRow);
    }

    /** 1 where a thin stream of rain falls in the column at (x, z). */
    private int rain(int x, int z) {
        return (mix(seed ^ 0x2A1, x, z) & 32767) < 2 ? 1 : 0;
    }
}
