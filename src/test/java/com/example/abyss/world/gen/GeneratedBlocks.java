package com.example.abyss.world.gen;

import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The world as generated, for tests that look at single blocks: each chunk is kept once made, and several threads may ask. */
public final class GeneratedBlocks {

    private static final int SIZE = VoxelData.SIZE;

    private final Map<Long, byte[]> chunks = new ConcurrentHashMap<>();
    private final ThreadLocal<ProceduralGenerator> generators;

    public GeneratedBlocks(long seed) {
        generators = ThreadLocal.withInitial(() -> new ProceduralGenerator(seed));
        generators.get(); // the seed's water is worked out before all threads want it: they would wait for it, and it for a free thread
    }

    public VoxelType at(int x, int y, int z) {
        byte[] blocks = chunk(x, y, z);
        return VoxelType.byId(blocks[(Math.floorMod(y, SIZE) * SIZE + Math.floorMod(z, SIZE)) * SIZE + Math.floorMod(x, SIZE)]);
    }

    /** The blocks of the chunk a block is in. */
    public byte[] chunk(int x, int y, int z) {
        int cx = Math.floorDiv(x, SIZE);
        int cy = Math.floorDiv(y, SIZE);
        int cz = Math.floorDiv(z, SIZE);
        long key = (cx & 0xFFFFFL) << 40 | (cy & 0xFFFFFL) << 20 | cz & 0xFFFFFL;
        byte[] blocks = chunks.get(key);
        if (blocks == null) {
            blocks = generators.get().generateChunk(cx, cy, cz).getBlocks().clone();
            chunks.put(key, blocks);
        }
        return blocks;
    }
}
