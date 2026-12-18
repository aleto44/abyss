package com.example.abyss.world.gen;

import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.FineGrid;
import com.example.abyss.world.voxel.VoxelType;

/**
 * Stamps solid shapes, given by a signed distance (negative inside), onto a generator's grid
 * (see {@link GridGenerator}). In a chunk, a block the surface passes through becomes a
 * {@link VoxelType#FINE} block whose quarter-block cubes follow it, so a 1.3-block root is round
 * and a 0.2-block strand is there at all; deeper inside it is a whole block. In distant terrain
 * (stride above 1) a sample is filled when its centre is inside, as before.
 * <p>
 * {@code over} says what may be replaced, as in {@link GridGenerator#put}: air only (0), air and
 * water (1), anything not glowing (2), and air or leaves ({@link #OVER_LEAVES}). It is judged
 * cube by cube.
 */
public final class FineShapes {

    /** Signed distance in blocks: negative inside the shape. */
    @FunctionalInterface
    public interface Sdf {
        float at(float x, float y, float z);
    }

    /** Rule for {@code over}: air or leaves may be replaced (a trunk growing through its crown). */
    public static final int OVER_LEAVES = 3;

    /** Half a block's diagonal: a block whose centre is further from the surface is all in or all out. */
    private static final float HALF_DIAGONAL = 0.8661f;

    private static final float[] OFFSET = new float[FineBlocks.N];

    static {
        for (int k = 0; k < FineBlocks.N; k++) {
            OFFSET[k] = (k + 0.5f) * FineBlocks.CUBE;
        }
    }

    private FineShapes() {
    }

    /**
     * Fills the shape {@code sdf} within the world box (x0..x1, y0..y1, z0..z1) with
     * {@code type}. Blocks are tested at their centres; samples of a coarse grid at the grid
     * point ({@link LayerGenerator#sampleCoord}).
     */
    public static void fill(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow,
                            float x0, float y0, float z0, float x1, float y1, float z1,
                            Sdf sdf, VoxelType type, int over) {
        fill(out, ox, oy, oz, stride, n, fromRow, toRow, x0, y0, z0, x1, y1, z1, sdf, type, over, true);
    }

    /**
     * As {@link #fill(byte[], int, int, int, int, int, int, int, float, float, float, float, float, float, Sdf, VoxelType, int)},
     * with whole blocks only (block centres inside) when {@code smooth} is off: for shapes big
     * enough that a block's step doesn't show.
     */
    public static void fill(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow,
                            float x0, float y0, float z0, float x1, float y1, float z1,
                            Sdf sdf, VoxelType type, int over, boolean smooth) {
        float pad = stride == 1 ? 1f : 0.5f * stride;
        int a0 = Math.max(0, (int) Math.floor((x0 - pad - ox) / stride));
        int a1 = Math.min(n - 1, (int) Math.ceil((x1 + pad - ox) / stride));
        int b0 = Math.max(0, (int) Math.floor((z0 - pad - oz) / stride));
        int b1 = Math.min(n - 1, (int) Math.ceil((z1 + pad - oz) / stride));
        int c0 = Math.max(fromRow, (int) Math.floor((y0 - pad - oy) / stride));
        int c1 = Math.min(toRow - 1, (int) Math.ceil((y1 + pad - oy) / stride));
        if (a0 > a1 || b0 > b1 || c0 > c1) {
            return;
        }
        FineGrid fine = stride == 1 ? FineGrid.active() : null;
        byte id = type.id();
        float centre = stride == 1 ? 0.5f : 0f;
        for (int c = c0; c <= c1; c++) {
            float y = oy + c * stride;
            for (int b = b0; b <= b1; b++) {
                float z = oz + b * stride;
                for (int a = a0; a <= a1; a++) {
                    float x = ox + a * stride;
                    float d = sdf.at(x + centre, y + centre, z + centre);
                    int i = (c * n + b) * n + a;
                    // The surface passes through the block, or it is fine already: cube by cube.
                    boolean surface = smooth && d < HALF_DIAGONAL && d > -HALF_DIAGONAL;
                    if (fine != null && (surface || d < 0f && out[i] == VoxelType.FINE.id())) {
                        cubes(out, i, fine, x, y, z, sdf, id, over);
                    } else if (d < 0f && replaces(out[i], over)) {
                        out[i] = id;
                    }
                }
            }
        }
    }

    /** Sets the cubes of block {@code i} (lowest corner x, y, z) that are inside {@code sdf}. */
    private static void cubes(byte[] out, int i, FineGrid fine, float x, float y, float z,
                              Sdf sdf, byte id, int over) {
        if (out[i] != VoxelType.FINE.id() && !replaces(out[i], over)) {
            return;
        }
        int slot = -1;
        for (int sy = 0; sy < FineBlocks.N; sy++) {
            for (int sz = 0; sz < FineBlocks.N; sz++) {
                for (int sx = 0; sx < FineBlocks.N; sx++) {
                    if (sdf.at(x + OFFSET[sx], y + OFFSET[sy], z + OFFSET[sz]) >= 0f) {
                        continue;
                    }
                    int sub = FineBlocks.sub(sx, sy, sz);
                    if (slot < 0) {
                        slot = fine.edit(out, i);
                    }
                    if (replaces((byte) fine.cube(slot, sub), over)) {
                        fine.set(slot, sub, id);
                    }
                }
            }
        }
    }

    /** Whether a block or cube of material {@code cur} may be replaced under rule {@code over}. */
    public static boolean replaces(byte cur, int over) {
        return switch (over) {
            case 0 -> cur == VoxelType.AIR.id();
            case 1 -> cur == VoxelType.AIR.id() || VoxelType.isWater(cur) || cur == VoxelType.BRINE.id();
            case OVER_LEAVES -> cur == VoxelType.AIR.id() || cur == VoxelType.LEAVES.id();
            default -> !VoxelType.isGlowing(cur) && cur != VoxelType.FINE.id();
        };
    }

    /**
     * A mushroom standing at (x, base, z), {@code height} tall to the top of its cap: a pale
     * {@code STEM}, a domed cap {@code capRadius} across of {@code cap}, and pale gills under
     * the cap. Fills air only. Needs a chunk to be finer than blocks; in distant terrain it is
     * a squashed ball of cap where the cap is.
     */
    public static void mushroom(byte[] out, int ox, int oy, int oz, int stride, int n, int fromRow, int toRow,
                                float x, float base, float z, float height, float capRadius, VoxelType cap) {
        float capTall = Math.min(capRadius * 0.6f, height * 0.5f);
        float capBase = base + height - capTall;
        float stemR = Math.max(0.13f, capRadius * 0.22f);
        if (stride > 1) {
            GridGenerator.ball(out, ox, oy, oz, stride, n, fromRow, toRow, x, capBase, z, capRadius,
                    capTall / capRadius, cap, 0);
            return;
        }
        // The cap: the top of an ellipsoid, its rim curling a little under.
        fill(out, ox, oy, oz, stride, n, fromRow, toRow,
                x - capRadius, capBase - 0.3f, z - capRadius, x + capRadius, capBase + capTall, z + capRadius,
                (px, py, pz) -> Math.max(ellipsoid(px, py, pz, x, capBase, z, capRadius, capTall / capRadius),
                        capBase - 0.25f - py),
                cap, 0);
        // Gills: a thin pale disc under it.
        float gillR = capRadius * 0.82f;
        fill(out, ox, oy, oz, stride, n, fromRow, toRow,
                x - gillR, capBase - 0.4f, z - gillR, x + gillR, capBase, z + gillR,
                (px, py, pz) -> Math.max((float) Math.hypot(px - x, pz - z) - gillR, Math.abs(py - capBase + 0.15f) - 0.15f),
                VoxelType.STEM, 0);
        // The stem, a little thicker at the foot.
        fill(out, ox, oy, oz, stride, n, fromRow, toRow,
                x - stemR * 1.4f, base - 0.3f, z - stemR * 1.4f, x + stemR * 1.4f, capBase, z + stemR * 1.4f,
                (px, py, pz) -> rod(px, py, pz, x, base - 0.3f, z, stemR * 1.35f, x, capBase, z, stemR),
                VoxelType.STEM, 0);
    }

    // ------------------------------------------------------------------ distances

    /** Distance from (px, py, pz) to a rod from a (radius ra) to b (radius rb), tapering between. */
    public static float rod(float px, float py, float pz, float ax, float ay, float az, float ra,
                            float bx, float by, float bz, float rb) {
        float dx = bx - ax;
        float dy = by - ay;
        float dz = bz - az;
        float l2 = Math.max(1e-6f, dx * dx + dy * dy + dz * dz);
        float qx = px - ax;
        float qy = py - ay;
        float qz = pz - az;
        float t = GridGenerator.clamp01((qx * dx + qy * dy + qz * dz) / l2);
        qx -= dx * t;
        qy -= dy * t;
        qz -= dz * t;
        return (float) Math.sqrt(qx * qx + qy * qy + qz * qz) - (ra + (rb - ra) * t);
    }

    /**
     * Roughly the distance from (px, py, pz) to an ellipsoid at (cx, cy, cz), radius r across
     * and {@code r * squashY} tall: exact on the axes, close enough for stamping.
     */
    public static float ellipsoid(float px, float py, float pz, float cx, float cy, float cz, float r, float squashY) {
        float dx = (px - cx) / r;
        float dy = (py - cy) / (r * squashY);
        float dz = (pz - cz) / r;
        float k = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        return (k - 1f) * r * Math.min(1f, squashY);
    }
}
