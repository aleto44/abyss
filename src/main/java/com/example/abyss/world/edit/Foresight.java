package com.example.abyss.world.edit;

import com.badlogic.gdx.utils.LongArray;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * What {@link Regrowth} will have made of a place some days from now: a copy of the world round it is taken on the main thread, and the same rules are run on
 * the copy, on any thread. The world itself is never written to. Growth depends only on what is there and when it changed, so what is foreseen is what comes,
 * unless somebody changes something, stands in the way, or lays something down there.
 */
public final class Foresight {

    /** Days it looks ahead in the forest: by then a hole has closed and is ground again, but for the darkest ones. Slower layers take longer in the same measure. */
    private static final double DAYS = 12;
    /** How far round the place the copy goes: growth looks for the light so far off. */
    private static final int MORE = 24;
    /** Nanoseconds it works at most: what isn't done by then is left out. */
    private static final long LONGEST = 3_000_000_000L;

    /**
     * A block that will be another. {@code wasCubes} and {@code cubes} are its small cubes where it is made of such, else null.
     *
     * @param built whether somebody put there what stands there now
     */
    public record Change(int x, int y, int z, VoxelType was, byte[] wasCubes, VoxelType then, byte[] cubes, boolean built) {
    }

    /** One chunk as it was when the copy was taken. */
    private record Copied(int cx, int cy, int cz, byte[] blocks, int uniform, FineBlocks fine, byte[] edits) {
    }

    private final List<Copied> chunks = new ArrayList<>();
    private final Regrowth rules;
    private final double now;
    private final int x;
    private final int y;
    private final int z;
    private final int reach;
    private World then;

    private Foresight(Regrowth rules, double now, int x, int y, int z, int reach) {
        this.rules = rules;
        this.now = now;
        this.x = x;
        this.y = y;
        this.z = z;
        this.reach = reach;
    }

    /** Takes a copy of what is round a block, as far as growth there can depend on it. Main thread only. */
    static Foresight of(World world, WorldEdits edits, Regrowth rules, int x, int y, int z, int reach) {
        Foresight f = new Foresight(rules, world.age(), x, y, z, reach);
        int far = reach + MORE;
        for (int cy = y - far >> Chunk.SHIFT; cy <= y + far >> Chunk.SHIFT; cy++) {
            for (int cz = z - far >> Chunk.SHIFT; cz <= z + far >> Chunk.SHIFT; cz++) {
                for (int cx = x - far >> Chunk.SHIFT; cx <= x + far >> Chunk.SHIFT; cx++) {
                    Chunk c = world.getChunk(cx, cy, cz);
                    if (c != null) {
                        byte[] blocks = c.blocksOrNull();
                        f.chunks.add(new Copied(cx, cy, cz, blocks == null ? null : blocks.clone(), c.uniformBlock(), c.fine(), edits.packed(c.pos())));
                    }
                }
            }
        }
        return f;
    }

    /** Seconds it looks ahead there. */
    public double ahead() {
        return ahead(y);
    }

    /** Seconds it looks ahead at a height. */
    public static double ahead(int y) {
        Habit habit = Habit.of(Layer.forY(y));
        return DAYS * Habit.DAY * (habit == null ? 1 : habit.pace());
    }

    /** Lets the copy live until then, and says what will be otherwise within reach. Once, on any thread. */
    public List<Change> changes() {
        World before = new World();
        then = new World();
        WorldEdits edits = new WorldEdits();
        then.keepEdits(edits, () -> now);
        LongMap<Boolean> grown = new LongMap<>();
        LongArray order = new LongArray();
        Regrowth copy = rules.onCopy(then, edits, now, (bx, by, bz) -> {
            long key = Regrowth.key(bx, by, bz);
            if (near(bx, by, bz) && grown.put(key, true) == null) {
                order.add(key);
            }
        });
        for (Copied c : chunks) {
            if (c.edits != null) {
                unpack(c.edits, edits);
            }
        }
        for (Copied c : chunks) {
            before.putChunk(chunk(c));
            then.putChunk(chunk(c));
        }
        for (Copied c : chunks) {
            copy.chunkLoaded(ChunkPos.pack(c.cx, c.cy, c.cz));
        }
        copy.finish(now + ahead(), System.nanoTime() + LONGEST);
        List<Change> out = new ArrayList<>();
        for (int i = 0; i < order.size; i++) {
            long key = order.get(i);
            int bx = Regrowth.keyX(key);
            int by = Regrowth.keyY(key);
            int bz = Regrowth.keyZ(key);
            byte[] had = cubes(before, bx, by, bz);
            byte[] has = cubes(then, bx, by, bz);
            VoxelType was = VoxelType.byId(before.getBlock(bx, by, bz));
            VoxelType is = VoxelType.byId(then.getBlock(bx, by, bz));
            if (was != is || !java.util.Arrays.equals(had, has)) {
                WorldEdits.Edit edit = edits.get(bx, by, bz);
                out.add(new Change(bx, by, bz, was, had, is, has, was.isSolid() && (edit == null || edit.wasOpen())));
            }
        }
        return out;
    }

    /** A block of the copy, once it has lived until then, or {@link World#UNLOADED}. */
    public int block(int bx, int by, int bz) {
        return then.getBlock(bx, by, bz);
    }

    private boolean near(int bx, int by, int bz) {
        return (bx - x) * (bx - x) + (by - y) * (by - y) + (bz - z) * (bz - z) <= reach * reach;
    }

    private static Chunk chunk(Copied c) {
        return c.blocks == null ? Chunk.uniform(c.cx, c.cy, c.cz, VoxelType.byId(c.uniform)) : Chunk.fromBlocks(c.cx, c.cy, c.cz, c.blocks, c.fine);
    }

    /** The small cubes of a block, or null if it is whole. */
    private static byte[] cubes(World world, int x, int y, int z) {
        if (world.getBlock(x, y, z) != (VoxelType.FINE.id() & 0xFF)) {
            return null;
        }
        byte[] out = new byte[FineBlocks.CUBES];
        for (int sub = 0; sub < out.length; sub++) {
            out[sub] = (byte) world.getCube(x, y, z, sub);
        }
        return out;
    }

    /** Reads one chunk's edits as {@link WorldEdits#packed} wrote them. */
    private static void unpack(byte[] from, WorldEdits to) {
        ByteBuffer in = ByteBuffer.wrap(from);
        long pos = in.getLong();
        int count = in.getInt();
        for (int i = 0; i < count; i++) {
            int index = in.getShort();
            byte was = in.get();
            byte is = in.get();
            double time = in.getDouble();
            byte stage = in.get();
            byte[] cubes = null;
            if (is == VoxelType.FINE.id()) {
                cubes = new byte[FineBlocks.CUBES];
                in.get(cubes);
            }
            to.put(pos, index, new WorldEdits.Edit(was, is, cubes, stage, time));
        }
    }
}
