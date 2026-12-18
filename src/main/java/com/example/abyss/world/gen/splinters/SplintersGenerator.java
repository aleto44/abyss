package com.example.abyss.world.gen.splinters;

import com.example.abyss.world.gen.GridGenerator;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.roots.HollowTree;
import com.example.abyss.world.gen.roots.RootedForest;
import com.example.abyss.world.voxel.VoxelType;

/**
 * The Splinters: a kilometre of solid stone the core laid down on its way, then broken up from
 * below by the roots of the forest it grew next. The roots climbed through it to the rain on
 * top, thickened over ages, split it and heaved its top into hills (the Cloud Floor's
 * floor, {@link SplintersShape}). Everything here is that one story:
 * <ul>
 *   <li><b>The stone</b>, in layers ({@code STONE} with bands of {@code SHALE}), flat deep down
 *       and bent up under the hills, so a cliff shows how far it was pushed.</li>
 *   <li><b>Roots</b> ({@code BARK}) from the giant trees below, from 60 thick down to a few
 *       blocks, rising through the stone; round each, the stone has split away in places and
 *       cracks run out from it ({@link RootedForest.Stamper}). The way down is along them,
 *       squeezing through the cracks, or down the hollow tree.</li>
 *   <li><b>The shaft</b>: the hollow taproot of the dead tree on the axis ({@link HollowTree}),
 *       about 200 across, which the geyser's steam rotted out. It is how the breath gets up to
 *       the Cloud Floor, and how the shaft's light gets through.</li>
 *   <li><b>The underside</b>: the forest's ground, facing down; grass and soil, scorched bare
 *       over the geyser.</li>
 * </ul>
 */
public final class SplintersGenerator extends GridGenerator {

    public static final int TOP = Layer.THE_SPLINTERS.getYStart();
    public static final int BOTTOM = Layer.THE_SPLINTERS.getYEnd();
    /** Beyond this the stone runs on under the Cloud Floor's wall. */
    static final float HALL = 1385f;

    private final SplintersShape shape;
    private final RootedForest.Stamper forest;

    private final boolean[] colGround = new boolean[34 * 34];
    private final float[] colRock = new float[34 * 34];
    private final float[] colTop = new float[34 * 34];
    private final float[] colLift = new float[34 * 34];

    public SplintersGenerator(long seed) {
        shape = new SplintersShape(seed);
        forest = new RootedForest.Stamper(shape.forest());
    }

    /** The light gets through by the hollow tree. */
    public static float meanRadius(int y) {
        return HollowTree.INNER;
    }

    @Override
    protected void columns(int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        for (int col = 0; col < n * n; col++) {
            boolean g = colR[col] < HALL && shape.ground(colX[col], colZ[col]);
            colGround[col] = g;
            if (g) {
                colRock[col] = shape.rock;
                colTop[col] = shape.top;
                colLift[col] = shape.lift;
            } else {
                colLift[col] = colR[col] < HALL ? 0f : shape.forest().surfaceBase(colX[col], colZ[col]) - RootedForest.GROUND;
            }
        }
    }

    @Override
    protected VoxelType block(int col, int x, int y, int z, int stride) {
        float r = colR[col];
        if (r < HollowTree.reach()) {
            VoxelType h = shape.hollow().block(x, y, z, r, colDx[col], colDz[col], stride);
            if (h != null) {
                return h;
            }
        }
        if (y <= BOTTOM + 4 && r < 1100f) {
            // The forest's ground, facing down.
            if (r < 300f) {
                return (mix(x, z) & 3) == 0 ? VoxelType.OBSIDIAN : VoxelType.BASALT;
            }
            if (y <= BOTTOM + Math.max(1, stride)) {
                return VoxelType.GRASS;
            }
            return stride == 1 ? VoxelType.DIRT : VoxelType.GRASS;
        }
        if (colGround[col]) {
            VoxelType m = shape.material(x, y, z, colRock[col], colTop[col], colLift[col], stride);
            return m == null ? VoxelType.AIR : m;
        }
        return shape.stone(x, y, z, colLift[col]);
    }

    @Override
    protected void stamp(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        shape.boulders(out, ox, oy, oz, stride, n, fromRow, toRow);
        forest.stamp(out, ox, oy, oz, stride, n, fromRow, toRow);
    }
}
