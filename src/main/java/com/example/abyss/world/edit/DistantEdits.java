package com.example.abyss.world.edit;

import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.LongArray;
import com.badlogic.gdx.utils.LongMap;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.gen.LayerGenerator;
import com.example.abyss.world.lod.LodLayout;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.List;

/**
 * What was changed in the world, for distant terrain. A coarse chunk is sampled from the
 * generator, which knows nothing of edits, on a worker thread, which may not read
 * {@link WorldEdits}; so its job takes along a {@link Patch}, a copy of the edits it can see, and
 * lays them over its samples. Also keeps which coarse chunks have changed since they were built.
 * Main thread only, apart from patches.
 */
public final class DistantEdits {

    /** The edits in and just around one chunk, as they were when it was made. Never changes. */
    public static final class Patch {
        private final int[] at;
        private final byte[] types;

        private Patch(int[] at, byte[] types) {
            this.at = at;
            this.types = types;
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
            for (int i = 0; i < types.length; i++) {
                int a = at[3 * i] - ox;
                int c = at[3 * i + 1] - oy;
                int b = at[3 * i + 2] - oz;
                if (a < 0 || b < 0 || c < 0 || a % stride != 0 || b % stride != 0 || c % stride != 0
                        || a / stride >= n || b / stride >= n || c / stride >= n) {
                    continue; // between the samples
                }
                int s = (c / stride * n + b / stride) * n + a / stride;
                more += (VoxelType.isVisible(types[i]) ? 1 : 0) - (VoxelType.isVisible(samples[s]) ? 1 : 0);
                samples[s] = types[i];
            }
            return more;
        }
    }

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

    /** The edits a chunk of a level (0 the normal chunks) can see, or null if there are none. */
    public Patch patch(int level, long pos) {
        int size = LodLayout.chunkSize(level);
        int margin = 2 << level;
        int x0 = ChunkPos.x(pos) * size - margin;
        int y0 = ChunkPos.y(pos) * size - margin;
        int z0 = ChunkPos.z(pos) * size - margin;
        int reach = size + 2 * margin;
        List<int[]> found = null;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    LongArray list = inside[level].get(ChunkPos.pack(ChunkPos.x(pos) + dx, ChunkPos.y(pos) + dy,
                            ChunkPos.z(pos) + dz));
                    for (int i = 0; list != null && i < list.size; i++) {
                        long chunk = list.get(i);
                        IntMap<WorldEdits.Edit> in = edits.in(chunk);
                        if (in == null) {
                            continue; // put back as it was
                        }
                        for (IntMap.Entry<WorldEdits.Edit> e : new IntMap.Entries<WorldEdits.Edit>(in)) {
                            int x = ChunkPos.x(chunk) * Chunk.SIZE + (e.key & Chunk.MASK);
                            int y = ChunkPos.y(chunk) * Chunk.SIZE + (e.key >> 10);
                            int z = ChunkPos.z(chunk) * Chunk.SIZE + (e.key >> Chunk.SHIFT & Chunk.MASK);
                            if (x >= x0 && y >= y0 && z >= z0 && x < x0 + reach && y < y0 + reach && z < z0 + reach) {
                                found = found == null ? new ArrayList<>() : found;
                                found.add(new int[]{x, y, z, WorldEdits.fromAfar(e.value)});
                            }
                        }
                    }
                }
            }
        }
        if (found == null) {
            return null;
        }
        int[] at = new int[found.size() * 3];
        byte[] types = new byte[found.size()];
        for (int i = 0; i < types.length; i++) {
            int[] f = found.get(i);
            at[3 * i] = f[0];
            at[3 * i + 1] = f[1];
            at[3 * i + 2] = f[2];
            types[i] = (byte) f[3];
        }
        return new Patch(at, types);
    }
}
