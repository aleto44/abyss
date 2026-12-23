package com.example.abyss.sound;

import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Arrays;

/**
 * Where water and lava are near someone, for their sound: looks through one loaded chunk around them a tick, and remembers in
 * each the nearest that falls, runs or lies still. Water runs where its surface isn't level.
 */
final class Waters {

    enum Kind {FALLS, RUNS, LIES, SEA, LAVA}

    private static final int KINDS = Kind.values().length;
    /** Chunks looked through to each side, and up and down. */
    private static final int WIDE = 1;
    private static final int SPAN = 2 * WIDE + 1;
    private static final int CHUNKS = SPAN * SPAN * SPAN;

    /** Per place in the box around them and kind: x, y, z and whether there is any. */
    private final double[][][] at = new double[CHUNKS][KINDS][3];
    private final boolean[][] any = new boolean[CHUNKS][KINDS];
    private int next;
    private final int[] highest = new int[Chunk.SIZE * Chunk.SIZE];

    void tick(World world, double x, double y, double z) {
        int i = next;
        next = (next + 1) % CHUNKS;
        int cx = ((int) Math.floor(x) >> Chunk.SHIFT) + i % SPAN - WIDE;
        int cy = ((int) Math.floor(y) >> Chunk.SHIFT) + i / SPAN % SPAN - WIDE;
        int cz = ((int) Math.floor(z) >> Chunk.SHIFT) + i / SPAN / SPAN - WIDE;
        // A place in the box always holds the same chunk while they stay near: by its own number, not by where it is from them.
        int slot = Math.floorMod(cx, SPAN) + SPAN * (Math.floorMod(cy, SPAN) + SPAN * Math.floorMod(cz, SPAN));
        Arrays.fill(any[slot], false);
        Chunk chunk = world.getChunk(cx, cy, cz);
        if (chunk != null) {
            look(chunk, slot, cx << Chunk.SHIFT, cy << Chunk.SHIFT, cz << Chunk.SHIFT, x, y, z);
        }
    }

    private void look(Chunk chunk, int slot, int bx, int by, int bz, double x, double y, double z) {
        byte[] blocks = chunk.blocksOrNull();
        if (blocks == null) {
            int id = chunk.uniformBlock();
            Kind k = kind(id);
            if (k != null) {
                // Nothing but water: as near as it comes, and it lies still.
                put(slot, k, Math.clamp(x, bx, bx + Chunk.SIZE), Math.clamp(y, by, by + Chunk.SIZE), Math.clamp(z, bz, bz + Chunk.SIZE), x, y, z);
            }
            return;
        }
        Arrays.fill(highest, -1);
        for (int i = 0; i < blocks.length; i++) {
            Kind k = kind(blocks[i]);
            if (k == null) {
                continue;
            }
            int ix = i & Chunk.MASK;
            int iz = i >> 5 & Chunk.MASK;
            int iy = i >> 10;
            if (k == Kind.LIES) {
                highest[i & 1023] = iy; // the layers come from the bottom up
            }
            put(slot, k, bx + ix + 0.5, by + iy + 1, bz + iz + 0.5, x, y, z);
        }
        boolean runs = any[slot][Kind.FALLS.ordinal()];
        for (int i = 0; i < highest.length && !runs; i++) {
            if (highest[i] < 0) {
                continue;
            }
            int right = (i & 31) < 31 ? highest[i + 1] : -1;
            int down = i < 992 ? highest[i + 32] : -1;
            runs = right >= 0 && right != highest[i] || down >= 0 && down != highest[i];
        }
        if (runs && any[slot][Kind.LIES.ordinal()]) {
            any[slot][Kind.LIES.ordinal()] = false;
            any[slot][Kind.RUNS.ordinal()] = true;
            System.arraycopy(at[slot][Kind.LIES.ordinal()], 0, at[slot][Kind.RUNS.ordinal()], 0, 3);
        }
    }

    private static final Kind[] KIND = new Kind[256];

    static {
        KIND[VoxelType.FALLING_WATER.ordinal()] = Kind.FALLS;
        KIND[VoxelType.WATER.ordinal()] = Kind.LIES;
        KIND[VoxelType.BRINE.ordinal()] = Kind.LIES;
        KIND[VoxelType.SEA.ordinal()] = Kind.SEA;
        KIND[VoxelType.LAVA.ordinal()] = Kind.LAVA;
    }

    private static Kind kind(int id) {
        return KIND[id & 255];
    }

    private void put(int slot, Kind kind, double wx, double wy, double wz, double x, double y, double z) {
        int k = kind.ordinal();
        double[] p = at[slot][k];
        if (!any[slot][k] || away(wx, wy, wz, x, y, z) < away(p[0], p[1], p[2], x, y, z)) {
            any[slot][k] = true;
            p[0] = wx;
            p[1] = wy;
            p[2] = wz;
        }
    }

    private static double away(double ax, double ay, double az, double x, double y, double z) {
        return (ax - x) * (ax - x) + (ay - y) * (ay - y) + (az - z) * (az - z);
    }

    /** The nearest of a kind that is known of, into {@code out}. False for none. */
    boolean nearest(Kind kind, double x, double y, double z, double[] out) {
        double best = Double.MAX_VALUE;
        for (int s = 0; s < CHUNKS; s++) {
            double[] p = at[s][kind.ordinal()];
            if (any[s][kind.ordinal()]) {
                double d = away(p[0], p[1], p[2], x, y, z);
                if (d < best) {
                    best = d;
                    System.arraycopy(p, 0, out, 0, 3);
                }
            }
        }
        return best < 100 * 100;
    }
}
