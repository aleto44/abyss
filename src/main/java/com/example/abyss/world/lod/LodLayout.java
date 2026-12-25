package com.example.abyss.world.lod;

import com.example.abyss.world.chunk.Chunk;

import java.util.Arrays;

/**
 * Where each level of detail lives around the player.
 * <p>
 * Level 0 is the normal chunk range (full detail, streamed by the chunk streamer). Level L
 * (1..{@link #LEVELS}) uses chunks of 32³ coarse voxels, each voxel {@code 2^L} blocks wide, so
 * one level-L chunk covers exactly 2×2×2 level L-1 chunks. Each level has an ellipsoid region
 * around the player measured in its own chunks, like the normal render range.
 * <p>
 * A level-L chunk whose eight children all lie in level L-1's region is a <em>hole</em>: the
 * finer level covers it, so it is not loaded, unless it lies within {@link #HOLE_RIM} of the hole's
 * edge (see {@link #isWanted}). Everything else in the region is loaded. The
 * regions are nested, so together the levels cover everything out to the coarsest radius,
 * with detail falling off with distance.
 * <p>
 * Main thread only.
 */
public final class LodLayout {

    /** Number of coarse levels. Level 5 voxels are 32 blocks; level 5 chunks are 1024 blocks. */
    public static final int LEVELS = 5;
    /** Region radius of each coarse level in its own chunks (horizontal, vertical). */
    public static final int RADIUS_H = 8;
    public static final int RADIUS_V = 5;
    /** How deep into a level's hole, in the finer level's chunks, chunks are loaded anyway. */
    public static final int HOLE_RIM = 3;

    private final int[] centerX = new int[LEVELS + 1];
    private final int[] centerY = new int[LEVELS + 1];
    private final int[] centerZ = new int[LEVELS + 1];
    private final int[] radiusH = new int[LEVELS + 1];
    private final int[] radiusV = new int[LEVELS + 1];
    private final float[] yScale = new float[LEVELS + 1];
    private boolean initialised;
    private int version;
    /** The chunks that are drawn near though they are far from the middle, from the first of x, y and z to the last; or null. */
    private int[] also;
    private final int[] versions = new int[LEVELS + 1];

    /** Chunk edge length in blocks at a level. */
    public static int chunkSize(int level) {
        return Chunk.SIZE << level;
    }

    /**
     * Recentres every level on a position, with the normal chunk range given by
     * {@code l0RadiusH} and {@code l0RadiusV}.
     *
     * @return whether any level's centre or radius changed
     */
    public boolean update(float px, float py, float pz, int l0RadiusH, int l0RadiusV) {
        boolean changed = !initialised;
        initialised = true;
        int bx = (int) Math.floor(px);
        int by = (int) Math.floor(py);
        int bz = (int) Math.floor(pz);
        for (int level = 0; level <= LEVELS; level++) {
            int size = chunkSize(level);
            int cx = Math.floorDiv(bx, size);
            int cy = Math.floorDiv(by, size);
            int cz = Math.floorDiv(bz, size);
            int rh;
            int rv;
            if (level == 0) {
                rh = l0RadiusH;
                rv = l0RadiusV;
            } else {
                // Each region must reach well past the finer one, or coarse chunks at its rim
                // would be only partly covered and overlap the finer level.
                rh = Math.max(RADIUS_H, (radiusH[level - 1] + 1) / 2 + 2);
                rv = Math.max(RADIUS_V, (radiusV[level - 1] + 1) / 2 + 2);
            }
            if (cx != centerX[level] || cy != centerY[level] || cz != centerZ[level]
                    || rh != radiusH[level] || rv != radiusV[level]) {
                changed = true;
                versions[level]++;
            }
            centerX[level] = cx;
            centerY[level] = cy;
            centerZ[level] = cz;
            radiusH[level] = rh;
            radiusV[level] = rv;
            yScale[level] = rh / (float) rv;
        }
        version += changed ? 1 : 0;
        return changed;
    }

    /** From now on these chunks are drawn near wherever the middle is: what is behind a door that leads somewhere else. Null for none. */
    public void also(int[] chunks) {
        if (!Arrays.equals(also, chunks)) {
            also = chunks;
            version++;
            versions[0]++;
        }
    }

    /** Whether a chunk is one of those. */
    public boolean isAlso(int x, int y, int z) {
        int[] a = also;
        return a != null && x >= a[0] && x <= a[3] && y >= a[1] && y <= a[4] && z >= a[2] && z <= a[5];
    }

    /** Another number whenever a level's centre or radius has changed. */
    public int version() {
        return version;
    }

    /** Another number whenever this level's centre or radius has changed. */
    public int version(int level) {
        return versions[level];
    }

    public int centerX(int level) {
        return centerX[level];
    }

    public int centerY(int level) {
        return centerY[level];
    }

    public int centerZ(int level) {
        return centerZ[level];
    }

    public int radiusH(int level) {
        return radiusH[level];
    }

    public int radiusV(int level) {
        return radiusV[level];
    }

    /**
     * Whether a chunk is inside a level's region. For level 0 this is exactly the chunk
     * streamer's render range.
     */
    public boolean inRegion(int level, int x, int y, int z) {
        return inRegion(level, x, y, z, 0) || level == 0 && isAlso(x, y, z);
    }

    /** {@link #inRegion} with the radius grown by {@code margin} chunks. */
    public boolean inRegion(int level, int x, int y, int z, int margin) {
        int dx = x - centerX[level];
        int dz = z - centerZ[level];
        float sy = (y - centerY[level]) * yScale[level];
        int r = radiusH[level] + margin;
        return dx * dx + dz * dz + sy * sy <= r * r + 0.5f;
    }

    /** Whether a coarse chunk is fully covered by the next finer level's region. */
    public boolean inHole(int level, int x, int y, int z) {
        return inHole(level, x, y, z, 0);
    }

    /**
     * Whether a coarse chunk is covered by the next finer level's region shrunk by
     * {@code rim} of its chunks: deep enough inside the hole that moving a little can't
     * uncover it.
     */
    public boolean inHole(int level, int x, int y, int z, int rim) {
        int finer = level - 1;
        // All eight chunks in it are, if the one furthest out is.
        return inRegion(finer, further(x * 2, centerX[finer]), further(y * 2, centerY[finer]), further(z * 2, centerZ[finer]), -rim);
    }

    /** Of this and the next, the one further from the centre. */
    private static int further(int at, int center) {
        return at >= center ? at + 1 : at;
    }

    /**
     * Whether a coarse chunk should be loaded: in its level's region and not deep in the hole.
     * The hole's rim ({@link #HOLE_RIM}) is loaded too though finer terrain covers it, so that
     * when the player moves and the finer region pulls back, the coarse chunk taking over is
     * already there.
     */
    public boolean isWanted(int level, int x, int y, int z) {
        return inRegion(level, x, y, z) && !inHole(level, x, y, z, HOLE_RIM);
    }

    /** How far the coarsest level reaches horizontally, in blocks. */
    public float reachBlocks() {
        return radiusH[LEVELS] * (float) chunkSize(LEVELS);
    }
}
