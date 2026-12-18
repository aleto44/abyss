package com.example.abyss.world.gen.cloud;

import com.example.abyss.lib.FastNoiseLite;
import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.roots.HollowTree;
import com.example.abyss.world.gen.roots.RootedForest;
import com.example.abyss.world.gen.splinters.SplintersShape;
import com.example.abyss.world.voxel.VoxelType;

/**
 * The Cloud Floor: where the Throat opens out, the air spreads and cools, and its moisture
 * condenses into a flat cloud deck, as fog forms in a bottle when the pressure drops.
 * <ul>
 *   <li><b>The hall</b>: the Throat's mouth in the middle of a nearly flat ceiling, which runs
 *       out to a wall about {@value #WALL_RADIUS} from the axis.</li>
 *   <li><b>The land</b>: the top of the Splinters' stone, with the forest's roots sprawling
 *       over it, braided and branching, the stone heaved into broken slabs along every one and
 *       into a hill over each great tree ({@link SplintersShape}, {@link RootedForest}). In the
 *       middle is the crater round the hollow tree's stump, where the breath comes up, its dead
 *       roots pouring out of it.</li>
 *   <li><b>The deck</b>: {@code CLOUD} from about {@value #DECK_BASE} up to
 *       {@value #DECK_TOP}, its top billowing and torn in places. Above it the light is
 *       bright; inside you see almost nothing; below it is grey.</li>
 *   <li><b>Rain</b>: thin streams of falling water from the deck's underside to the floor.</li>
 * </ul>
 */
public final class CloudFloorGenerator extends GridGenerator {

    public static final int TOP = Layer.CLOUD_FLOOR.getYStart();
    public static final int BOTTOM = Layer.CLOUD_FLOOR.getYEnd();
    public static final float WALL_RADIUS = 1400f;
    public static final int DECK_TOP = -4150;
    public static final int DECK_BASE = -4205;
    /** Blocks below the top over which the ceiling runs out from the Throat to the wall. */
    static final int FLARE = 150;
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
            float b = billow.GetNoise(x, z);
            float f = billowFine.GetNoise(x, z);
            deckTop[col] = DECK_TOP + 14f * b + 5f * f;
            // Torn: where the billow is lowest the deck thins to nothing.
            deckBase[col] = DECK_BASE + 9f * billowFine.GetNoise(x + 500f, z - 500f) + 40f * smoothstep(-0.45f, -0.75f, b);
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
        if (stride == 1 && y < deckBase[col] && rain(x, z)) {
            return VoxelType.FALLING_WATER;
        }
        return VoxelType.AIR;
    }

    @Override
    protected void stamp(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        if (oy + fromRow * stride > -4040) {
            return;
        }
        land.boulders(out, ox, oy, oz, stride, n, fromRow, toRow);
        forest.stamp(out, ox, oy, oz, stride, n, fromRow, toRow);
    }

    /** Whether a thin stream of rain falls in the column at (x, z). */
    private boolean rain(int x, int z) {
        return (mix(seed ^ 0x2A1, x, z) & 32767) < 2;
    }
}
