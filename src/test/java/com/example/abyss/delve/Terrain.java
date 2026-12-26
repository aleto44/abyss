package com.example.abyss.delve;

import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/** The real world of a seed round a place, for somebody to walk about in. */
public final class Terrain {

    public final World world = new World();
    final long seed;
    private final ThreadLocal<ProceduralGenerator> generators;
    private final Set<Long> there = new HashSet<>();

    public Terrain(long seed) {
        this.seed = seed;
        generators = ThreadLocal.withInitial(() -> new ProceduralGenerator(seed));
        generators.get();
    }

    public ProceduralGenerator generator() {
        return generators.get();
    }

    /** Loads so many chunks round a place, and up and down. */
    public void round(double x, double y, double z, int out, int up, int down) {
        int cx = Math.floorDiv((int) Math.floor(x), Chunk.SIZE);
        int cy = Math.floorDiv((int) Math.floor(y), Chunk.SIZE);
        int cz = Math.floorDiv((int) Math.floor(z), Chunk.SIZE);
        List<int[]> need = new ArrayList<>();
        for (int i = cx - out; i <= cx + out; i++) {
            for (int j = cy - down; j <= cy + up; j++) {
                for (int k = cz - out; k <= cz + out; k++) {
                    if (there.add((long) i << 42 ^ (long) (j & 0xFFFFF) << 21 ^ k & 0x1FFFFF)) {
                        need.add(new int[]{i, j, k});
                    }
                }
            }
        }
        IntStream.range(0, need.size()).parallel().mapToObj(n -> {
            int[] c = need.get(n);
            VoxelData made = generators.get().generateChunk(c[0], c[1], c[2]);
            return Chunk.fromBlocks(c[0], c[1], c[2], made.getBlocks(), made.fine().finish(made.getBlocks()));
        }).toList().forEach(world::putChunk);
    }
}
