package com.example.abyss.delve;

import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

/**
 * The world round somebody as they were there to see it, for {@link Wayfinder} to look for a way through on a thread of its own: the chunks are only pointed at, so this
 * costs nothing, and what is dug meanwhile is seen or not. Heights are in quarters of a block, as small as anything solid is, and a column of a block is as high as the
 * highest of what stands in it: whoever stands in the middle of it touches all of it.
 */
final class Ground {

    /** Quarters of a block that somebody who stands takes up. */
    static final int TALL = 8;
    /** There is no floor. */
    static final int NONE = Integer.MIN_VALUE;

    private final Chunk[] chunks;
    private final int cx0;
    private final int cy0;
    private final int cz0;
    private final int wide;
    private final int high;

    private Ground(Chunk[] chunks, int cx0, int cy0, int cz0, int wide, int high) {
        this.chunks = chunks;
        this.cx0 = cx0;
        this.cy0 = cy0;
        this.cz0 = cz0;
        this.wide = wide;
        this.high = high;
    }

    /** So many chunks to each side of a place, and up and down from it. Main thread only. */
    static Ground round(World world, double x, double y, double z, int out, int up, int down) {
        int cx0 = Math.floorDiv((int) Math.floor(x), Chunk.SIZE) - out;
        int cy0 = Math.floorDiv((int) Math.floor(y), Chunk.SIZE) - down;
        int cz0 = Math.floorDiv((int) Math.floor(z), Chunk.SIZE) - out;
        int wide = 2 * out + 1;
        int high = up + down + 1;
        Chunk[] chunks = new Chunk[wide * wide * high];
        for (int i = 0; i < wide; i++) {
            for (int j = 0; j < high; j++) {
                for (int k = 0; k < wide; k++) {
                    chunks[(i * high + j) * wide + k] = world.getChunk(cx0 + i, cy0 + j, cz0 + k);
                }
            }
        }
        return new Ground(chunks, cx0, cy0, cz0, wide, high);
    }

    private Chunk chunk(int x, int y, int z) {
        int i = (x >> Chunk.SHIFT) - cx0;
        int j = (y >> Chunk.SHIFT) - cy0;
        int k = (z >> Chunk.SHIFT) - cz0;
        return i < 0 || j < 0 || k < 0 || i >= wide || j >= high || k >= wide ? null : chunks[(i * high + j) * wide + k];
    }

    /** What is at a block, or {@link World#UNLOADED}. */
    int block(int x, int y, int z) {
        Chunk c = chunk(x, y, z);
        return c == null ? World.UNLOADED : c.get(x & Chunk.MASK, y & Chunk.MASK, z & Chunk.MASK);
    }

    /** What a small cube is of, or the block if it isn't of small ones. */
    int cube(int x, int y, int z, int sub) {
        Chunk c = chunk(x, y, z);
        return c == null ? World.UNLOADED : c.cubeAt(x & Chunk.MASK, y & Chunk.MASK, z & Chunk.MASK, sub);
    }

    boolean known(int x, int y, int z) {
        return chunk(x, y, z) != null;
    }

    /** Whether there is water there that holds a body up. */
    boolean water(int x, int y, int z) {
        int id = block(x, y, z);
        return id == VoxelType.WATER.id() || id == VoxelType.SEA.id() || id == VoxelType.BRINE.id();
    }

    /** How a block is filled, from the lowest solid quarter of it to the top of the highest: 4 times 8 for nothing at all, 4 for a whole one. What isn't there is rock. */
    private int filled(int x, int y, int z) {
        Chunk c = chunk(x, y, z);
        if (c == null) {
            return 4;
        }
        int id = c.get(x & Chunk.MASK, y & Chunk.MASK, z & Chunk.MASK);
        if (id != VoxelType.FINE.ordinal()) {
            return VoxelType.isSolid(id) ? 4 : EMPTY;
        }
        int lo = 4;
        int hi = 0;
        for (int sy = 0; sy < FineBlocks.N; sy++) {
            boolean any = false;
            for (int sx = 0; sx < FineBlocks.N && !any; sx++) {
                for (int sz = 0; sz < FineBlocks.N && !any; sz++) {
                    int m = c.cubeAt(x & Chunk.MASK, y & Chunk.MASK, z & Chunk.MASK, FineBlocks.sub(sx, sy, sz));
                    any = VoxelType.isSolid(m);
                }
            }
            if (any) {
                lo = Math.min(lo, sy);
                hi = sy + 1;
            }
        }
        return hi == 0 ? EMPTY : lo * 8 + hi;
    }

    private static final int EMPTY = 32;

    /** Whether nothing solid is in a column from one height up to another, in quarters. */
    boolean clear(int x, int z, int from, int to) {
        for (int y = from >> 2; y <= to - 1 >> 2; y++) {
            int f = filled(x, y, z);
            if (f != EMPTY && y * 4 + f / 8 < to && y * 4 + f % 8 > from) {
                return false;
            }
        }
        return true;
    }

    /** The highest floor in a column that somebody can stand on, at most so high and no lower than that; or {@link #NONE}. */
    int floor(int x, int z, int most, int least) {
        for (int y = most >> 2; y >= least - 4 >> 2; y--) {
            int f = filled(x, y, z);
            if (f == EMPTY) {
                continue;
            }
            int top = y * 4 + f % 8;
            if (top <= most && top >= least && clear(x, z, top, top + TALL)) {
                return top;
            }
        }
        return NONE;
    }

    /** Whether there is rock, or whatever else is solid, for a hand to hold between two heights at the side of a column that faces that way. */
    boolean wall(int x, int z, int dx, int dz, int from, int to, boolean wood) {
        for (int q = from; q < to; q++) {
            int y = q >> 2;
            int id = block(x + dx, y, z + dz);
            if (id == VoxelType.FINE.ordinal()) {
                // Only what is right at the side of it.
                boolean any = false;
                for (int k = 1; k < 3 && !any; k++) {
                    int sx = dx == 0 ? k : dx > 0 ? 0 : 3;
                    int sz = dz == 0 ? k : dz > 0 ? 0 : 3;
                    id = cube(x + dx, y, z + dz, FineBlocks.sub(sx, q & 3, sz));
                    any = id > 0 && VoxelType.isSolid(id) && (!wood || com.example.abyss.entity.Gifts.wood(id));
                }
                if (!any) {
                    return false;
                }
            } else if (id <= 0 || !VoxelType.isSolid(id) || wood && !com.example.abyss.entity.Gifts.wood(id)) {
                return false;
            }
        }
        return true;
    }

    /** Whether lava or the like is in a block or right by it: nobody goes there who can help it. */
    boolean burns(int x, int y, int z) {
        for (int k = 0; k < 7; k++) {
            int id = block(x + (k == 1 ? 1 : k == 2 ? -1 : 0), y + (k == 5 ? 1 : k == 6 ? -1 : 0), z + (k == 3 ? 1 : k == 4 ? -1 : 0));
            if (id == VoxelType.LAVA.id() || id == VoxelType.CORE.id()) {
                return true;
            }
        }
        return false;
    }

    /** Whether a body that stands with its feet at a place, given in blocks, touches nothing. */
    boolean free(double x, double y, double z) {
        int x0 = (int) Math.floor((x - 0.3) * 4 + 1e-4);
        int x1 = (int) Math.floor((x + 0.3) * 4 - 1e-4);
        int z0 = (int) Math.floor((z - 0.3) * 4 + 1e-4);
        int z1 = (int) Math.floor((z + 0.3) * 4 - 1e-4);
        int y0 = (int) Math.floor(y * 4 + 0.01);
        int y1 = (int) Math.floor((y + 1.8) * 4 - 0.01);
        for (int qx = x0; qx <= x1; qx++) {
            for (int qz = z0; qz <= z1; qz++) {
                for (int qy = y0; qy <= y1; qy++) {
                    int id = cube(qx >> 2, qy >> 2, qz >> 2, FineBlocks.sub(qx & 3, qy & 3, qz & 3));
                    if (id == World.UNLOADED || VoxelType.isSolid(id)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * What a body is held up by there that comes from about that height, in quarters: the highest of what is under it, if that is no more than a step up or two down, and
     * there is ground under all of its corners; or {@link #NONE}.
     */
    int under(double x, double z, int q) {
        int x0 = (int) Math.floor(x - 0.3);
        int x1 = (int) Math.floor(x + 0.3);
        int z0 = (int) Math.floor(z - 0.3);
        int z1 = (int) Math.floor(z + 0.3);
        int best = NONE;
        for (int bx = x0; bx <= x1; bx++) {
            for (int bz = z0; bz <= z1; bz++) {
                int f = floor(bx, bz, q + 4, q - 6);
                if (f == NONE) {
                    return NONE;
                }
                best = Math.max(best, f);
            }
        }
        for (int bx = x0; bx <= x1; bx++) {
            for (int bz = z0; bz <= z1; bz++) {
                if (!clear(bx, bz, best, Math.max(best, q) + TALL)) {
                    return NONE;
                }
            }
        }
        return best;
    }

    /**
     * Where somebody can stand near a place: the nearest there is within so many blocks along the ground and up or down, with room round it, or null.
     */
    double[] stand(double x, double y, double z, int out, int over) {
        double[] best = null;
        double least = Double.MAX_VALUE;
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int q = (int) Math.round(y * 4);
        for (int i = -out; i <= out; i++) {
            for (int j = -out; j <= out; j++) {
                double flat = Math.hypot(i, j);
                if (flat > out + 0.5 || flat >= least) {
                    continue;
                }
                // Every floor of the column, from the top.
                for (int f = floor(bx + i, bz + j, q + over * 4, q - over * 4); f != NONE; f = floor(bx + i, bz + j, f - 1, q - over * 4)) {
                    double far = flat + Math.abs(f - q) / 4.0 * 0.7;
                    if (far < least && !water(bx + i, f >> 2, bz + j) && !burns(bx + i, f >> 2, bz + j) && room(bx + i, bz + j, f)) {
                        least = far;
                        best = new double[]{bx + i + 0.5, f / 4.0, bz + j + 0.5};
                    }
                }
            }
        }
        return best;
    }

    /** Whether there is ground all round it, to turn about on. */
    boolean room(int x, int z, int q) {
        for (int k = 0; k < 4; k++) {
            if (floor(x + (k == 0 ? 1 : k == 1 ? -1 : 0), z + (k == 2 ? 1 : k == 3 ? -1 : 0), q + 4, q - 4) == NONE) {
                return false;
            }
        }
        return true;
    }
}
