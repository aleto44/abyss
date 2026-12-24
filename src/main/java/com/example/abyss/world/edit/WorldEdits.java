package com.example.abyss.world.edit;

import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Every block that differs from what the generators make, with what was there first, the
 * world's age when it last changed and what changed it. It outlives the chunks: a chunk that
 * loads again gets its edits back ({@link #applyTo}), and saving the world is saving this.
 * Regrowth works from it, and distant terrain shows it ({@link DistantEdits}). Main thread only.
 */
public final class WorldEdits {

    // How a block came to be what it is. Saved, so only add at the end.
    /** Dug, placed or blasted by a player, or run there as water. */
    public static final byte BY_HAND = 0;
    /** Growth's first thin strands. */
    public static final byte THIN = 1;
    /** Strands grown thick. */
    public static final byte THICK = 2;
    /** Growth that has become ground. */
    public static final byte GROWN = 3;
    /** An animal living in a hollow. */
    public static final byte TENANT = 4;
    /** A root that lifted what stood on it. */
    public static final byte HEAVED = 5;
    /** A limb grown out to something, or something a limb has grown into. */
    public static final byte GRAFTED = 6;

    /** One changed block. Only read it: what changes one also has to tell what is saved ({@link #restamp}). */
    public static final class Edit {
        /** What the generators made here. */
        public final byte was;
        /** What is here now. */
        public byte now;
        /** Its small cubes when {@link #now} is {@code FINE}, else null. Never written to. */
        public byte[] cubes;
        /** What made it that: one of the stages above. */
        public byte stage;
        /** The world's age, in seconds, when it became that. */
        public double time;

        Edit(byte was, byte now, byte[] cubes, byte stage, double time) {
            this.was = was;
            this.now = now;
            this.cubes = cubes;
            this.stage = stage;
            this.time = time;
        }

        /** Whether there was nothing solid here when the world was made. */
        boolean wasOpen() {
            return !VoxelType.isSolid(was) && was != VoxelType.FINE.id();
        }
    }

    private final LongMap<IntMap<Edit>> chunks = new LongMap<>();
    private int size;
    /** Chunks as {@link SaveFile} writes them and jobs read them, which are never written to again, and those that changed since: every chunk is in one of the two. */
    private final LongMap<byte[]> packed = new LongMap<>();
    private final LinkedHashSet<Long> stale = new LinkedHashSet<>();
    private ByteBuffer room = ByteBuffer.allocate(1 << 12);
    private Listener listener = (x, y, z) -> { };

    /** Told of every change noted. */
    interface Listener {
        void edited(int x, int y, int z);
    }

    void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * Notes that a block changed. A block put back to what the generators made is forgotten,
     * except a {@code FINE} one, whose cubes a plain block can't bring back, and one a player
     * cleared growth from: it is kept so the growth starts its time again.
     */
    public void record(int x, int y, int z, int from, int to, byte[] cubes, int stage, double time) {
        long pos = ChunkPos.pack(x >> Chunk.SHIFT, y >> Chunk.SHIFT, z >> Chunk.SHIFT);
        int index = Chunk.index(x & Chunk.MASK, y & Chunk.MASK, z & Chunk.MASK);
        IntMap<Edit> edits = chunks.get(pos);
        Edit edit = edits == null ? null : edits.get(index);
        if (edit == null) {
            put(pos, index, new Edit((byte) from, (byte) to, cubes, (byte) stage, time));
        } else if (edit.was == (byte) to && to != VoxelType.FINE.id()
                && !(stage == BY_HAND && edit.stage != BY_HAND)) {
            remove(pos, edits, index);
        } else {
            edit.now = (byte) to;
            edit.cubes = cubes;
            edit.stage = (byte) stage;
            edit.time = time;
            touch(pos);
        }
        listener.edited(x, y, z);
    }

    /** A block is as it was made again. */
    public void forget(int x, int y, int z) {
        long pos = ChunkPos.pack(x >> Chunk.SHIFT, y >> Chunk.SHIFT, z >> Chunk.SHIFT);
        IntMap<Edit> edits = chunks.get(pos);
        int index = Chunk.index(x & Chunk.MASK, y & Chunk.MASK, z & Chunk.MASK);
        if (edits != null && edits.containsKey(index)) {
            remove(pos, edits, index);
            listener.edited(x, y, z);
        }
    }

    /** A changed block stays what it is, but came to be so another way, or at another time. */
    void restamp(int x, int y, int z, int stage, double time) {
        Edit edit = get(x, y, z);
        if (edit != null) {
            edit.stage = (byte) stage;
            edit.time = time;
            touch(ChunkPos.pack(x >> Chunk.SHIFT, y >> Chunk.SHIFT, z >> Chunk.SHIFT));
        }
    }

    private void remove(long pos, IntMap<Edit> edits, int index) {
        edits.remove(index);
        size--;
        if (edits.size == 0) {
            chunks.remove(pos);
            packed.remove(pos);
        } else {
            touch(pos);
        }
    }

    /** What is packed of a chunk no longer holds. */
    private void touch(long pos) {
        if (packed.remove(pos) != null) {
            stale.add(pos);
        }
    }

    /** Puts one edit in directly: for loading a save. */
    void put(long pos, int index, Edit edit) {
        IntMap<Edit> edits = chunks.get(pos);
        if (edits == null) {
            edits = new IntMap<>();
            chunks.put(pos, edits);
            stale.add(pos);
        }
        if (edits.put(index, edit) == null) {
            size++;
        }
        touch(pos);
    }

    // ------------------------------------------------------------------ packed, for saving and for jobs

    /** In a packed chunk: where its edits begin, after its place and their number, and how long each is, without the cubes of a fine one. */
    static final int HEAD = Long.BYTES + Integer.BYTES;
    static final int EACH = 13;

    /**
     * Packs what changed since it was last packed, for so many nanoseconds, a chunk at least: done a little every frame before the world is saved, there is hardly
     * anything left to do in the one that saves it.
     */
    public void pack(long nanos) {
        long until = System.nanoTime() + nanos;
        while (!stale.isEmpty()) {
            if (packed(stale.getFirst()) != null && System.nanoTime() >= until) {
                return;
            }
        }
    }

    /** One chunk's edits as a save has them, as of now, or null if it has none. Nothing that changes later shows in them, so any thread may read them. */
    byte[] packed(long pos) {
        byte[] there = packed.get(pos);
        if (there == null) {
            stale.remove(pos);
            IntMap<Edit> edits = chunks.get(pos);
            if (edits != null) {
                packed.put(pos, there = pack(pos, edits));
            }
        }
        return there;
    }

    /** Every chunk's edits as a save has them ({@link SaveFile}), as of now: nothing that changes later shows in them. */
    List<byte[]> packed() {
        pack(Long.MAX_VALUE / 2);
        List<byte[]> out = new ArrayList<>(packed.size);
        for (byte[] b : new LongMap.Values<byte[]>(packed)) {
            out.add(b);
        }
        return out;
    }

    private byte[] pack(long pos, IntMap<Edit> edits) {
        room.clear();
        room.putLong(pos).putInt(edits.size);
        for (IntMap.Entry<Edit> e : new IntMap.Entries<Edit>(edits)) {
            if (room.remaining() < EACH + FineBlocks.CUBES) {
                room = ByteBuffer.allocate(room.capacity() * 2).put(room.flip());
            }
            Edit edit = e.value;
            room.putShort((short) e.key).put(edit.was).put(edit.now).putDouble(edit.time).put(edit.stage);
            if (edit.now == VoxelType.FINE.id()) {
                room.put(edit.cubes);
            }
        }
        return Arrays.copyOf(room.array(), room.position());
    }

    /** The edit at a block, or null if it is as generated. */
    public Edit get(int x, int y, int z) {
        IntMap<Edit> edits = chunks.get(ChunkPos.pack(x >> Chunk.SHIFT, y >> Chunk.SHIFT, z >> Chunk.SHIFT));
        return edits == null ? null : edits.get(Chunk.index(x & Chunk.MASK, y & Chunk.MASK, z & Chunk.MASK));
    }

    /** A chunk's edits by block index ({@link Chunk#index}), or null if it has none. */
    public IntMap<Edit> in(long chunkPos) {
        return chunks.get(chunkPos);
    }

    /** Puts a freshly generated chunk's edits back into it. */
    public void applyTo(Chunk chunk) {
        IntMap<Edit> edits = chunks.get(chunk.pos());
        if (edits == null) {
            return;
        }
        IntMap<byte[]> fine = new IntMap<>();
        for (IntMap.Entry<Edit> e : new IntMap.Entries<Edit>(edits)) {
            int i = e.key;
            if (e.value.cubes != null) {
                fine.put(i, e.value.cubes);
            } else {
                chunk.set(i & Chunk.MASK, i >> 10, (i >> Chunk.SHIFT) & Chunk.MASK, e.value.now & 0xFF);
            }
        }
        chunk.setFine(fine);
    }

    /** What a fine block looks like from far off: one block, or air if mostly empty. Its cubes begin at {@code from}. */
    static byte fromAfar(byte stage, byte[] cubes, int from) {
        int filled = 0;
        byte any = VoxelType.AIR.id();
        for (int i = from; i < from + FineBlocks.CUBES; i++) {
            if (cubes[i] != VoxelType.AIR.id()) {
                filled++;
                any = cubes[i];
            }
        }
        // What delvers build is thin, a beam or a sheet of planks is a quarter of a block, and is to be seen from afar.
        return filled * (stage == BY_HAND ? 5 : 2) >= FineBlocks.CUBES ? any : VoxelType.AIR.id();
    }

    LongMap<IntMap<Edit>> chunks() {
        return chunks;
    }

    /** How many blocks differ from what was generated. */
    public int size() {
        return size;
    }
}
