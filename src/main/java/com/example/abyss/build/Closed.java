package com.example.abyss.build;

import com.badlogic.gdx.utils.LongArray;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.World;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

/**
 * Whether a place is closed all round: the air there is followed from cube to cube until it ends everywhere, or goes on for
 * too long. What follows it is half a block big each way, so a chink a quarter wide, as rock and beams leave them, is no way
 * out. A block's 64 cubes are the bits of a long, so a room takes about a millisecond.
 */
public final class Closed {

    /** Blocks of air a base can have in one piece. */
    static final int MOST = 6000;

    private static final long X0 = 0x1111111111111111L;
    private static final long X3 = X0 << 3;
    private static final long Z0 = 0x000F000F000F000FL;
    private static final long Z3 = Z0 << 12;
    private static final long Y0 = 0xFFFFL;
    private static final long Y3 = Y0 << 48;

    private Closed() {
    }

    /** The number a block has in {@link #air}. */
    public static long block(int x, int y, int z) {
        return Cubes.key(x, y, z);
    }

    /** Whether the air at a place is shut in, and something built has a part in that. */
    static boolean at(World world, Works works, double x, double y, double z) {
        return air(world, works, x, y, z) != null;
    }

    /** The open cubes of every block of the air round a place, if it is shut in and something built has a part in that; else null. */
    public static LongMap<Long> air(World world, Works works, double x, double y, double z) {
        int qx = (int) Math.floor(x * 4);
        int qy = (int) Math.floor(y * 4);
        int qz = (int) Math.floor(z * 4);
        Air air = new Air(world, works);
        LongMap<Long> seen = new LongMap<>();
        LongArray todo = new LongArray();
        LongMap<Long> waiting = new LongMap<>();
        for (int k = 0; k < 8; k++) { // whatever half block of air has this place in it
            int cx = qx - (k & 1);
            int cy = qy - (k >> 1 & 1);
            int cz = qz - (k >> 2);
            pass(waiting, todo, cx >> 2, cy >> 2, cz >> 2, 1L << FineBlocks.sub(cx & 3, cy & 3, cz & 3));
        }
        boolean built = false;
        while (todo.size > 0) {
            long at = todo.pop();
            Long in = waiting.remove(at);
            if (in == null) {
                continue;
            }
            int bx = Cubes.x(at);
            int by = Cubes.y(at);
            int bz = Cubes.z(at);
            long before = seen.get(at, 0L);
            int id = world.getBlock(bx, by, bz);
            if (id == World.UNLOADED) {
                return null;
            }
            built |= id == VoxelType.FINE.ordinal() && works.at(at);
            long wide = air.wide(bx, by, bz);
            long now = flood(in & wide | before, wide);
            if (now == before) {
                continue;
            }
            seen.put(at, now);
            if (seen.size > MOST) {
                return null;
            }
            pass(waiting, todo, bx + 1, by, bz, (now & X3) >>> 3);
            pass(waiting, todo, bx - 1, by, bz, (now & X0) << 3);
            pass(waiting, todo, bx, by, bz + 1, (now & Z3) >>> 12);
            pass(waiting, todo, bx, by, bz - 1, (now & Z0) << 12);
            pass(waiting, todo, bx, by + 1, bz, (now & Y3) >>> 48);
            pass(waiting, todo, bx, by - 1, bz, (now & Y0) << 48);
        }
        return built && seen.size > 0 ? whole(seen) : null;
    }

    /** The cubes there are in the half blocks of air whose lowest corners these are. */
    private static LongMap<Long> whole(LongMap<Long> corners) {
        LongMap<Long> now = corners;
        for (int way = 0; way < 3; way++) {
            LongMap<Long> next = new LongMap<>(now.size);
            for (LongMap.Entry<Long> e : now) {
                long m = e.value;
                int x = Cubes.x(e.key);
                int y = Cubes.y(e.key);
                int z = Cubes.z(e.key);
                add(next, e.key, m | (way == 0 ? (m & ~X3) << 1 : way == 1 ? (m & ~Z3) << 4 : m << 16));
                long over = way == 0 ? (m & X3) >>> 3 : way == 1 ? (m & Z3) >>> 12 : (m & Y3) >>> 48;
                if (over != 0) {
                    add(next, Cubes.key(way == 0 ? x + 1 : x, way == 2 ? y + 1 : y, way == 1 ? z + 1 : z), over);
                }
            }
            now = next;
        }
        return now;
    }

    private static void add(LongMap<Long> to, long at, long bits) {
        to.put(at, to.get(at, 0L) | bits);
    }

    /** The air of blocks, each looked at once. */
    private static final class Air {
        private final World world;
        private final Works works;
        private final LongMap<Long> open = new LongMap<>();

        Air(World world, Works works) {
            this.world = world;
            this.works = works;
        }

        /** The cubes of a block that are open. What isn't loaded counts as open: whoever gets there finds out. */
        private long open(int x, int y, int z) {
            long at = Cubes.key(x, y, z);
            Long known = open.get(at);
            if (known != null) {
                return known;
            }
            int id = world.getBlock(x, y, z);
            long m = -1L;
            if (id == VoxelType.FINE.ordinal()) {
                m = 0;
                for (int s = 0; s < 64; s++) {
                    if (!VoxelType.isSolid(world.getCube(x, y, z, s))) {
                        m |= 1L << s;
                    }
                }
            } else if (id != World.UNLOADED && VoxelType.isSolid(id)) {
                m = 0;
            }
            m &= ~works.shut(at);
            open.put(at, m);
            return m;
        }

        /** The cubes of a block that are the lowest corner of a half block of air. */
        long wide(int x, int y, int z) {
            long a = flat(x, y, z);
            return a == 0 ? 0 : a & (a >>> 16 | (flat(x, y + 1, z) & Y0) << 48);
        }

        private long flat(int x, int y, int z) {
            long a = pair(x, y, z);
            return a == 0 ? 0 : a & ((a & ~Z0) >>> 4 | (pair(x, y, z + 1) & Z0) << 12);
        }

        private long pair(int x, int y, int z) {
            long a = open(x, y, z);
            return a == 0 ? 0 : a & ((a & ~X0) >>> 1 | (open(x + 1, y, z) & X0) << 3);
        }
    }

    private static void pass(LongMap<Long> waiting, LongArray todo, int x, int y, int z, long bits) {
        if (bits == 0) {
            return;
        }
        long key = Cubes.key(x, y, z);
        Long was = waiting.get(key);
        waiting.put(key, was == null ? bits : was | bits);
        if (was == null) {
            todo.add(key);
        }
    }

    /** All of the open cubes of a block that are reached from some of them. */
    private static long flood(long from, long open) {
        if (open == -1L) {
            return from == 0 ? 0 : -1L;
        }
        long m = from;
        while (true) {
            long n = m | (m & ~X3) << 1 | (m & ~X0) >>> 1 | (m & ~Z3) << 4 | (m & ~Z0) >>> 4 | m << 16 | m >>> 16;
            n &= open;
            if (n == m) {
                return m;
            }
            m = n;
        }
    }
}
