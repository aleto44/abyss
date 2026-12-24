package com.example.abyss.world.edit;

import com.badlogic.gdx.utils.LongArray;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.gen.LayerGenerator;
import com.example.abyss.world.lod.LodLayout;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * What was changed in the world, for distant terrain. A coarse chunk is sampled from the
 * generator, which knows nothing of edits, on a worker thread, which may not read
 * {@link WorldEdits}; so its job takes along a {@link Patch}, the packed edits of the chunks it can see
 * ({@link WorldEdits#packed}), and lays them over its samples. Also keeps which coarse chunks have changed since they were built.
 * Main thread only, apart from patches.
 */
public final class DistantEdits {

    /** The edits in and just around one chunk, as they were when it was made. Never changes. */
    public static final class Patch {
        private final List<byte[]> chunks;
        /** The lowest corner of what the chunk can see, and how far that reaches. */
        private final int x0;
        private final int y0;
        private final int z0;
        private final int reach;

        private Patch(List<byte[]> chunks, int x0, int y0, int z0, int reach) {
            this.chunks = chunks;
            this.x0 = x0;
            this.y0 = y0;
            this.z0 = z0;
            this.reach = reach;
        }

        /**
         * Lays the edits over an {@code n}³ grid of samples ({@link LayerGenerator#sample}), and
         * returns how many more of them are visible than before.
         */
        public int applyTo(int baseX, int baseY, int baseZ, int stride, int n, byte[] samples) {
            int ox = LayerGenerator.sampleCoord(baseX, stride, 0);
            int oy = LayerGenerator.sampleCoord(baseY, stride, 0);
            int oz = LayerGenerator.sampleCoord(baseZ, stride, 0);
            int more = 0;
            for (byte[] chunk : chunks) {
                ByteBuffer in = ByteBuffer.wrap(chunk);
                long pos = in.getLong(0);
                int cx = ChunkPos.x(pos) * Chunk.SIZE;
                int cy = ChunkPos.y(pos) * Chunk.SIZE;
                int cz = ChunkPos.z(pos) * Chunk.SIZE;
                boolean fine;
                for (int at = WorldEdits.HEAD; at < chunk.length; at += WorldEdits.EACH + (fine ? FineBlocks.CUBES : 0)) {
                    int index = in.getShort(at);
                    byte now = chunk[at + 3];
                    fine = now == FINE;
                    int x = cx + (index & Chunk.MASK);
                    int y = cy + (index >> 10);
                    int z = cz + (index >> Chunk.SHIFT & Chunk.MASK);
                    int a = x - ox;
                    int c = y - oy;
                    int b = z - oz;
                    if (a < 0 || b < 0 || c < 0 || a % stride != 0 || b % stride != 0 || c % stride != 0
                            || a / stride >= n || b / stride >= n || c / stride >= n) {
                        continue; // between the samples
                    }
                    if (x < x0 || y < y0 || z < z0 || x >= x0 + reach || y >= y0 + reach || z >= z0 + reach) {
                        continue;
                    }
                    byte type = fine ? WorldEdits.fromAfar(chunk[at + WorldEdits.EACH - 1], chunk, at + WorldEdits.EACH) : now;
                    int s = (c / stride * n + b / stride) * n + a / stride;
                    more += (VoxelType.isVisible(type) ? 1 : 0) - (VoxelType.isVisible(samples[s]) ? 1 : 0);
                    samples[s] = type;
                }
            }
            return more;
        }
    }

    private static final byte FINE = VoxelType.FINE.id();

    private final WorldEdits edits;
    /** Per level, the edited chunks inside each coarse chunk that has any. */
    @SuppressWarnings("unchecked")
    private final LongMap<LongArray>[] inside = new LongMap[LodLayout.LEVELS + 1];
    private final LongMap<Boolean> known = new LongMap<>();
    @SuppressWarnings("unchecked")
    private final LongMap<Boolean>[] changed = new LongMap[LodLayout.LEVELS + 1];

    public DistantEdits(WorldEdits edits) {
        this.edits = edits;
        for (int level = 0; level <= LodLayout.LEVELS; level++) {
            inside[level] = new LongMap<>();
            changed[level] = new LongMap<>();
        }
        for (LongMap.Keys keys = edits.chunks().keys(); keys.hasNext; ) {
            index(keys.next());
        }
        edits.setListener(this::edited);
    }

    private void index(long chunk) {
        if (known.put(chunk, Boolean.TRUE) != null) {
            return;
        }
        for (int level = 0; level <= LodLayout.LEVELS; level++) {
            long pos = ChunkPos.pack(ChunkPos.x(chunk) >> level, ChunkPos.y(chunk) >> level, ChunkPos.z(chunk) >> level);
            LongArray list = inside[level].get(pos);
            if (list == null) {
                list = new LongArray(4);
                inside[level].put(pos, list);
            }
            list.add(chunk);
        }
    }

    private void edited(int x, int y, int z) {
        index(ChunkPos.pack(x >> Chunk.SHIFT, y >> Chunk.SHIFT, z >> Chunk.SHIFT));
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            // A chunk also sees two of its voxels past its own edge.
            int shift = Chunk.SHIFT + level;
            int margin = 2 << level;
            for (int cy = y - margin >> shift; cy <= y + margin >> shift; cy++) {
                for (int cz = z - margin >> shift; cz <= z + margin >> shift; cz++) {
                    for (int cx = x - margin >> shift; cx <= x + margin >> shift; cx++) {
                        changed[level].put(ChunkPos.pack(cx, cy, cz), Boolean.TRUE);
                    }
                }
            }
        }
    }

    /** The coarse chunks of a level changed since this was last asked, and forgets them. */
    public LongArray takeChanged(int level) {
        LongArray out = changed[level].keys().toArray();
        changed[level].clear();
        return out;
    }

    /** The edits a chunk of a level (0 the normal chunks) can see, or null if there are none near it. Only gathers them: a world can have a million. */
    public Patch patch(int level, long pos) {
        int size = LodLayout.chunkSize(level);
        int margin = 2 << level;
        int x0 = ChunkPos.x(pos) * size - margin;
        int y0 = ChunkPos.y(pos) * size - margin;
        int z0 = ChunkPos.z(pos) * size - margin;
        int reach = size + 2 * margin;
        List<byte[]> found = new ArrayList<>();
        for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    LongArray list = inside[level].get(ChunkPos.pack(ChunkPos.x(pos) + dx, ChunkPos.y(pos) + dy,
                            ChunkPos.z(pos) + dz));
                    for (int i = 0; list != null && i < list.size; i++) {
                        long chunk = list.get(i);
                        if (!sees(ChunkPos.x(chunk), x0, reach) || !sees(ChunkPos.y(chunk), y0, reach) || !sees(ChunkPos.z(chunk), z0, reach)) {
                            continue;
                        }
                        byte[] in = edits.packed(chunk);
                        if (in != null) { // else it was put back as it was
                            found.add(in);
                        }
                    }
                }
            }
        }
        return found.isEmpty() ? null : new Patch(found, x0, y0, z0, reach);
    }

    /** Whether a chunk has blocks, along one axis, from {@code from} on and so far. */
    private static boolean sees(int chunk, int from, int reach) {
        return (chunk + 1) * Chunk.SIZE > from && chunk * Chunk.SIZE < from + reach;
    }
}
