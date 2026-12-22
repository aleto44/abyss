package com.example.abyss.world.gen;

import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.FineGrid;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

/**
 * A layer generator that decides each block from its position ({@link #block}) and then
 * stamps whole structures (trees, crystals, logs) over the result ({@link #stamp}), the same
 * way for chunks and for distant terrain.
 * <p>
 * Both work on a grid: sample (a, b, c) is the block at
 * {@code (ox + a * stride, oy + c * stride, oz + b * stride)}, stored at {@code (c * n + b) * n + a}
 * (x fastest, then z, then y). A chunk is the grid with stride 1 and n = 32 starting at its
 * corner; distant terrain the grid {@link LayerGenerator#sample} describes. Things smaller than
 * a stride may be left out of a coarse grid.
 * <p>
 * Before the blocks, {@link #columns} fills the per-column values every layer needs: distance
 * from the axis and direction. Not thread-safe: one per worker.
 * <p>
 * <b>Fine blocks.</b> In a chunk, {@link #block} may return {@link VoxelType#FINE} for a block
 * that is only partly filled; {@link #fineCube} is then asked for each of its 64 quarter-block
 * cubes. Stamps get the same through {@link FineShapes} ({@link #rod} and {@link #ball} use it).
 * Distant terrain never gets {@code FINE}: a generator returns what the block mostly is.
 */
public abstract class GridGenerator implements LayerGenerator {

    protected static final int SIZE = VoxelData.SIZE;
    private static final int MAX = 34 * 34;

    /** Per grid column (index b * n + a): world x and z, distance from the axis, unit direction, angle. */
    protected final int[] colX = new int[MAX];
    protected final int[] colZ = new int[MAX];
    protected final float[] colR = new float[MAX];
    protected final float[] colDx = new float[MAX];
    protected final float[] colDz = new float[MAX];
    protected final float[] colAngle = new float[MAX];

    @Override
    public void generate(VoxelData data, int baseX, int baseY, int baseZ, int fromRow, int toRow) {
        run(data.getBlocks(), baseX, baseY, baseZ, 1, SIZE, fromRow, toRow);
    }

    @Override
    public int sample(int baseX, int baseY, int baseZ, int stride, int n, int fromRow, int toRow, byte[] out) {
        run(out, LayerGenerator.sampleCoord(baseX, stride, 0), LayerGenerator.sampleCoord(baseY, stride, 0),
                LayerGenerator.sampleCoord(baseZ, stride, 0), stride, n, fromRow, toRow);
        int visible = 0;
        for (int i = fromRow * n * n; i < toRow * n * n; i++) {
            if (VoxelType.isVisible(out[i])) {
                visible++;
            }
        }
        return visible;
    }

    private void run(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
        if (fromRow >= toRow) {
            return;
        }
        for (int b = 0; b < n; b++) {
            for (int a = 0; a < n; a++) {
                int col = b * n + a;
                int x = ox + a * stride;
                int z = oz + b * stride;
                float r = (float) Math.sqrt((double) x * x + (double) z * z);
                float inv = 1f / Math.max(r, 1f);
                colX[col] = x;
                colZ[col] = z;
                colR[col] = r;
                colDx[col] = x * inv;
                colDz[col] = z * inv;
                colAngle[col] = (float) Math.atan2(z, x);
            }
        }
        columns(ox, oy, oz, stride, n, fromRow, toRow);
        FineGrid fine = FineGrid.active();
        byte fineId = VoxelType.FINE.id();
        for (int c = fromRow; c < toRow; c++) {
            int y = oy + c * stride;
            row(y, stride);
            int i = c * n * n;
            for (int col = 0; col < n * n; col++, i++) {
                byte id = block(col, colX[col], y, colZ[col], stride).id();
                if (id == fineId) {
                    if (fine == null || stride > 1 && !inside(c, col, n)) {
                        id = VoxelType.AIR.id();
                    } else if (stride > 1) {
                        int index = (c - 1) << 10 | (col / n - 1) << 5 | (col % n - 1);
                        fillCubes(fine, fine.freshSample(out, i, index), col, colX[col] - stride / 2,
                                y - stride / 2, colZ[col] - stride / 2, stride);
                        continue;
                    } else {
                        fillCubes(fine, fine.fresh(out, i), col, colX[col], y, colZ[col], 1);
                        continue;
                    }
                }
                out[i] = id;
            }
        }
        stamp(out, ox, oy, oz, stride, n, fromRow, toRow);
    }

    /** Called once per grid after the column values are filled: per-column work of the layer's own. */
    protected void columns(int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
    }

    /** Called before the blocks of each row at height y. */
    protected void row(int y, int stride) {
    }

    /** The block at (x, y, z), in grid column {@code col}. */
    protected abstract VoxelType block(int col, int x, int y, int z, int stride);

    /**
     * For a block {@link #block} made {@code FINE}: the material of the quarter-block cube
     * centred at world (x, y, z), in grid column {@code col}; in distant terrain, of the cube a quarter
     * of a voxel wide.
     */
    protected VoxelType fineCube(int col, float x, float y, float z, int stride) {
        return VoxelType.AIR;
    }

    /** Whether a distant sample lies in the chunk itself, not in the border round it. */
    private static boolean inside(int c, int col, int n) {
        int a = col % n;
        int b = col / n;
        return a > 0 && a < n - 1 && b > 0 && b < n - 1 && c > 0 && c < n - 1;
    }

    private void fillCubes(FineGrid fine, int slot, int col, int x, int y, int z, int stride) {
        float cube = stride * FineBlocks.CUBE;
        for (int sy = 0; sy < FineBlocks.N; sy++) {
            float cy = y + (sy + 0.5f) * cube;
            for (int sz = 0; sz < FineBlocks.N; sz++) {
                float cz = z + (sz + 0.5f) * cube;
                for (int sx = 0; sx < FineBlocks.N; sx++) {
                    float cx = x + (sx + 0.5f) * cube;
                    fine.set(slot, FineBlocks.sub(sx, sy, sz), fineCube(col, cx, cy, cz, stride).id());
                }
            }
        }
    }

    /** Stamps structures over the blocks of rows {@code fromRow} to {@code toRow}. */
    protected void stamp(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow) {
    }

    // ------------------------------------------------------------------ helpers for stamps

    /**
     * Sets the grid sample at block (x, y, z) to {@code type}, if that block is on the grid and
     * in rows {@code fromRow} to {@code toRow}, and what is there now is one of the blocks
     * {@code over} allows: air only (0), or air and water (1), or anything not glowing (2).
     */
    public static void put(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow,
                              int x, int y, int z, VoxelType type, int over) {
        int a = x - ox;
        int b = z - oz;
        int c = y - oy;
        if (stride != 1) {
            if (Math.floorMod(a, stride) != 0 || Math.floorMod(b, stride) != 0 || Math.floorMod(c, stride) != 0) {
                return;
            }
            a /= stride;
            b /= stride;
            c /= stride;
        }
        if (a < 0 || a >= n || b < 0 || b >= n || c < fromRow || c >= toRow) {
            return;
        }
        int i = (c * n + b) * n + a;
        byte cur = out[i];
        boolean ok = switch (over) {
            case 0 -> cur == VoxelType.AIR.id();
            case 1 -> cur == VoxelType.AIR.id() || VoxelType.isWater(cur) || cur == VoxelType.BRINE.id();
            default -> !VoxelType.isGlowing(cur);
        };
        if (ok) {
            out[i] = type.id();
        }
    }

    /**
     * Shapes up to this radius get a surface of quarter-block cubes in chunks ({@link FineShapes});
     * bigger ones are whole blocks, where a block's step doesn't show.
     */
    public static final float SMOOTH_MAX_RADIUS = 2.5f;

    /**
     * Fills a ball of the given radius around (cx, cy, cz) on the grid, {@code radius * squashY}
     * tall. In a chunk its surface is made of quarter-block cubes up to
     * {@link #SMOOTH_MAX_RADIUS}; distant terrain samples only grid points, so it costs the
     * same at any stride.
     */
    public static void ball(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow,
                               float cx, float cy, float cz, float radius, float squashY, VoxelType type, int over) {
        if (stride == 1 && FineGrid.active() != null) {
            float ry = radius * squashY;
            FineShapes.fill(out, ox, oy, oz, stride, n, fromRow, toRow,
                    cx - radius, cy - ry, cz - radius, cx + radius, cy + ry, cz + radius,
                    (x, y, z) -> FineShapes.ellipsoid(x, y, z, cx, cy, cz, radius, squashY),
                    type, over, radius <= SMOOTH_MAX_RADIUS);
            return;
        }
        float ry = radius * squashY;
        int a0 = Math.max(0, (int) Math.ceil((cx - radius - ox) / stride));
        int a1 = Math.min(n - 1, (int) Math.floor((cx + radius - ox) / stride));
        int b0 = Math.max(0, (int) Math.ceil((cz - radius - oz) / stride));
        int b1 = Math.min(n - 1, (int) Math.floor((cz + radius - oz) / stride));
        int c0 = Math.max(fromRow, (int) Math.ceil((cy - ry - oy) / stride));
        int c1 = Math.min(toRow - 1, (int) Math.floor((cy + ry - oy) / stride));
        float ir2 = 1f / (radius * radius);
        float iry2 = 1f / (ry * ry);
        for (int c = c0; c <= c1; c++) {
            float dy = oy + c * stride - cy;
            float fy = dy * dy * iry2;
            for (int b = b0; b <= b1; b++) {
                float dz = oz + b * stride - cz;
                for (int a = a0; a <= a1; a++) {
                    float dx = ox + a * stride - cx;
                    if ((dx * dx + dz * dz) * ir2 + fy > 1f) {
                        continue;
                    }
                    int i = (c * n + b) * n + a;
                    byte cur = out[i];
                    boolean ok = switch (over) {
                        case 0 -> cur == VoxelType.AIR.id();
                        case 1 -> cur == VoxelType.AIR.id() || VoxelType.isWater(cur) || cur == VoxelType.BRINE.id();
                        default -> !VoxelType.isGlowing(cur);
                    };
                    if (ok) {
                        out[i] = type.id();
                    }
                }
            }
        }
    }

    /**
     * Fills a round rod of the given radius from (x0, y0, z0) to (x1, y1, z1). In a chunk it is
     * exact, with a surface of quarter-block cubes up to {@link #SMOOTH_MAX_RADIUS}; in distant
     * terrain, balls every half radius (at least every stride) along it.
     */
    public static void rod(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow,
                              float x0, float y0, float z0, float x1, float y1, float z1, float radius,
                              VoxelType type, int over) {
        if (stride == 1 && FineGrid.active() != null) {
            FineShapes.fill(out, ox, oy, oz, stride, n, fromRow, toRow,
                    Math.min(x0, x1) - radius, Math.min(y0, y1) - radius, Math.min(z0, z1) - radius,
                    Math.max(x0, x1) + radius, Math.max(y0, y1) + radius, Math.max(z0, z1) + radius,
                    (x, y, z) -> FineShapes.rod(x, y, z, x0, y0, z0, radius, x1, y1, z1, radius),
                    type, over, radius <= SMOOTH_MAX_RADIUS);
            return;
        }
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        // Skip rods wholly outside the grid.
        float gx0 = ox - radius;
        float gx1 = ox + (n - 1) * stride + radius;
        float gy0 = oy + fromRow * stride - radius;
        float gy1 = oy + (toRow - 1) * stride + radius;
        float gz0 = oz - radius;
        float gz1 = oz + (n - 1) * stride + radius;
        if (Math.max(x0, x1) < gx0 || Math.min(x0, x1) > gx1 || Math.max(y0, y1) < gy0 || Math.min(y0, y1) > gy1
                || Math.max(z0, z1) < gz0 || Math.min(z0, z1) > gz1) {
            return;
        }
        float step = Math.max(Math.max(radius * 0.5f, 0.5f), stride * 0.5f);
        int steps = Math.max(1, (int) Math.ceil(len / step));
        float r = Math.max(radius, stride * 0.5f);
        for (int s = 0; s <= steps; s++) {
            float t = s / (float) steps;
            ball(out, ox, oy, oz, stride, n, fromRow, toRow, x0 + dx * t, y0 + dy * t, z0 + dz * t, r, 1f, type, over);
        }
    }

    // ------------------------------------------------------------------ maths

    public static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    public static float smoothstep(float e0, float e1, float x) {
        float t = clamp01((x - e0) / (e1 - e0));
        return t * t * (3f - 2f * t);
    }

    public static int mix(int a, int b) {
        int h = a * 0x27d4eb2d ^ b * 0x165667b1;
        h ^= h >>> 15;
        h *= 0x85ebca6b;
        h ^= h >>> 13;
        return h;
    }

    public static int mix(int a, int b, int c) {
        return mix(mix(a, b), c);
    }

    public static int mix(int a, int b, int c, int d) {
        return mix(mix(mix(a, b), c), d);
    }

    /** Ten bits of h from bit {@code shift}, as 0..1. */
    public static float unit(int h, int shift) {
        return (h >>> shift & 1023) / 1023f;
    }

    /** {@code a} wrapped into −π..π. */
    public static float wrapAngle(float a) {
        float twoPi = (float) (2 * Math.PI);
        a %= twoPi;
        if (a > Math.PI) {
            a -= twoPi;
        } else if (a < -Math.PI) {
            a += twoPi;
        }
        return a;
    }

    public static com.example.abyss.lib.FastNoiseLite noise(long seed, float frequency, int octaves) {
        com.example.abyss.lib.FastNoiseLite n = new com.example.abyss.lib.FastNoiseLite((int) seed);
        n.SetNoiseType(com.example.abyss.lib.FastNoiseLite.NoiseType.OpenSimplex2);
        n.SetFrequency(frequency);
        if (octaves > 1) {
            n.SetFractalType(com.example.abyss.lib.FastNoiseLite.FractalType.FBm);
            n.SetFractalOctaves(octaves);
        }
        return n;
    }
}
