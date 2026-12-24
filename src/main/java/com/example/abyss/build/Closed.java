package com.example.abyss.build;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.LongArray;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

/**
 * Whether a place is closed all round: the air there is followed from cube to cube until it ends everywhere, or goes on for
 * too long. What follows it is half a block big each way, so a chink a quarter wide, as rock and beams leave them, is no way
 * out. A block's 64 cubes are the bits of a long, so a room takes about a millisecond, and air that goes on for too long
 * four: what was found is kept until something changes there ({@link Found}).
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
        return new Found(world, works, x, y, z).air;
    }

    /**
     * What there is to find round a place. It holds until something changes in a chunk that was looked at, and for whoever is in the same air: nobody
     * has to follow that again before.
     */
    public static final class Found {
        /** What {@link Closed#air} gives. */
        public final LongMap<Long> air;
        private final Air round;
        /** The blocks the air was followed into, and which cubes of them. */
        private final LongMap<Long> seen = new LongMap<>();
        /** It was followed to its ends, and not given up before. */
        private boolean ends;
        /** The half blocks of air at the place are one piece, so all that was seen is. */
        private final boolean one;
        /** One of them, where it was asked for last. */
        private int[] last;

        public Found(World world, Works works, double x, double y, double z) {
            round = new Air(world, works);
            air = follow(this, x, y, z);
            int open = round.corners(x, y, z, null);
            int piece = open & -open;
            for (int i = 0; i < 7; i++) {
                piece |= open & ((piece & 0x55) << 1 | piece >>> 1 & 0x55 | (piece & 0x33) << 2 | piece >>> 2 & 0x33 | piece << 4 | piece >>> 4);
            }
            one = open > 0 && piece == open;
            last = corner(x, y, z, open);
        }

        /** Whether somebody at a place would find the same now. */
        public boolean holds(double x, double y, double z) {
            if (!one || !round.still()) {
                return false;
            }
            int open = round.corners(x, y, z, null);
            int known = round.corners(x, y, z, seen);
            if (ends) {
                return known != 0 && known == open;
            }
            // Too much air is too much from anywhere in it. Who moves about is soon beyond what was seen, but mostly a straight way leads there from where they were.
            int[] here = corner(x, y, z, known != 0 ? known : open);
            if (known == 0 && (open <= 0 || !round.leads(last, here))) {
                return false;
            }
            last = here;
            return true;
        }

        /** The first of the half blocks at a place that has its bit. */
        private static int[] corner(double x, double y, double z, int bits) {
            int k = Integer.numberOfTrailingZeros(bits);
            return new int[]{(int) Math.floor(x * 4) - (k & 1), (int) Math.floor(y * 4) - (k >> 1 & 1), (int) Math.floor(z * 4) - (k >> 2 & 1)};
        }
    }

    private static LongMap<Long> follow(Found f, double x, double y, double z) {
        int qx = (int) Math.floor(x * 4);
        int qy = (int) Math.floor(y * 4);
        int qz = (int) Math.floor(z * 4);
        Air air = f.round;
        LongMap<Long> seen = f.seen;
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
            Chunk chunk = air.chunk(bx, by, bz);
            if (chunk == null) {
                return null;
            }
            built |= chunk.get(bx & Chunk.MASK, by & Chunk.MASK, bz & Chunk.MASK) == VoxelType.FINE.ordinal() && air.works.at(at);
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
        f.ends = true;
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
        /** The chunks that were looked at, null for one that wasn't loaded, and how often each had been changed by then. */
        private final LongArray at = new LongArray();
        private final Array<Chunk> chunks = new Array<>();
        private final IntArray versions = new IntArray();
        private final int changes;
        private int last = -1;
        private static final int WAY = 100;

        Air(World world, Works works) {
            this.world = world;
            this.works = works;
            changes = works.changes();
        }

        /** The chunk a block is in, or null if that isn't loaded. */
        Chunk chunk(int x, int y, int z) {
            long pos = ChunkPos.pack(x >> Chunk.SHIFT, y >> Chunk.SHIFT, z >> Chunk.SHIFT);
            if (last < 0 || at.get(last) != pos) {
                last = at.indexOf(pos);
                if (last < 0) {
                    last = at.size;
                    at.add(pos);
                    Chunk chunk = world.getChunk(pos);
                    chunks.add(chunk);
                    versions.add(chunk == null ? 0 : chunk.version());
                }
            }
            return chunks.get(last);
        }

        /** Whether all that was looked at is still as it was. */
        boolean still() {
            boolean same = changes == works.changes();
            for (int i = 0; i < at.size && same; i++) {
                Chunk chunk = world.getChunk(at.get(i));
                same = chunk == chunks.get(i) && (chunk == null || chunk.version() == versions.get(i));
            }
            return same;
        }

        /** Which of the eight half blocks that have a place in them are air, one bit each: of those that were seen, or of all for null, and then -1 if one is in a chunk that isn't loaded. */
        int corners(double x, double y, double z, LongMap<Long> seen) {
            int bits = 0;
            for (int k = 0; k < 8; k++) {
                int cx = (int) Math.floor(x * 4) - (k & 1);
                int cy = (int) Math.floor(y * 4) - (k >> 1 & 1);
                int cz = (int) Math.floor(z * 4) - (k >> 2);
                if (seen == null && chunk(cx >> 2, cy >> 2, cz >> 2) == null) {
                    return -1;
                }
                long in = seen == null ? wide(cx >> 2, cy >> 2, cz >> 2) : seen.get(Cubes.key(cx >> 2, cy >> 2, cz >> 2), 0L);
                bits |= (int) (in >>> FineBlocks.sub(cx & 3, cy & 3, cz & 3) & 1) << k;
            }
            return bits;
        }

        /** Whether half blocks of air lead from one to another in a straight line, up to {@link #WAY} quarter blocks long. */
        boolean leads(int[] from, int[] to) {
            int n = 0;
            for (int i = 0; i < 3; i++) {
                n = Math.max(n, Math.abs(to[i] - from[i]));
            }
            int[] at = from.clone();
            for (int s = 1; s <= n && n <= WAY; s++) {
                for (int i = 0; i < 3; i++) {
                    int next = from[i] + Math.round((to[i] - from[i]) * (float) s / n);
                    if (next != at[i]) {
                        at[i] = next;
                        if ((wide(at[0] >> 2, at[1] >> 2, at[2] >> 2) >>> FineBlocks.sub(at[0] & 3, at[1] & 3, at[2] & 3) & 1) == 0) {
                            return false;
                        }
                    }
                }
            }
            return n <= WAY;
        }

        /** The cubes of a block that are open. What isn't loaded counts as open: whoever gets there finds out. */
        private long open(int x, int y, int z) {
            long at = Cubes.key(x, y, z);
            Long known = open.get(at);
            if (known != null) {
                return known;
            }
            Chunk chunk = chunk(x, y, z);
            int id = chunk == null ? World.UNLOADED : chunk.get(x & Chunk.MASK, y & Chunk.MASK, z & Chunk.MASK);
            long m = -1L;
            if (id == VoxelType.FINE.ordinal()) {
                m = 0;
                for (int s = 0; s < 64; s++) {
                    if (!VoxelType.isSolid(chunk.cubeAt(x & Chunk.MASK, y & Chunk.MASK, z & Chunk.MASK, s))) {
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
