package com.example.abyss.world.gen;

import com.example.abyss.world.gen.throat.ThroatGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThroatCavesTest {

    private static final long SEED = 42;
    private final ProceduralGenerator generator = new ProceduralGenerator(SEED);
    private final Map<List<Integer>, VoxelData> chunks = new HashMap<>();

    private VoxelType at(int x, int y, int z) {
        List<Integer> c = List.of(x >> 5, y >> 5, z >> 5);
        return chunks.computeIfAbsent(c, k -> generator.generateChunk(k.get(0), k.get(1), k.get(2)))
                .getType(x & 31, y & 31, z & 31);
    }

    /** A standing player, one block wide and two high, walks from each cave's mouth to its room. */
    @Test
    void everyCaveCanBeWalkedIntoFromItsMouth() {
        List<ThroatGenerator.Cave> caves = new ThroatGenerator(SEED).caves();
        assertEquals(5, caves.size());
        for (ThroatGenerator.Cave cave : caves) {
            assertTrue(cave.floor() < ThroatGenerator.TOP - 100 && cave.floor() > ThroatGenerator.BOTTOM + 60);
            int gx = (int) Math.floor(cave.x(ThroatGenerator.ROOM_IN, cave.roomSide()));
            int gz = (int) Math.floor(cave.z(ThroatGenerator.ROOM_IN, cave.roomSide()));
            ArrayDeque<int[]> open = new ArrayDeque<>();
            Set<List<Integer>> seen = new HashSet<>();
            open.add(new int[]{(int) Math.floor(cave.x(3, 0)), cave.floor(), (int) Math.floor(cave.z(3, 0))});
            boolean reached = false;
            while (!open.isEmpty() && !reached) {
                int[] p = open.poll();
                if (seen.size() > 20_000 || !seen.add(List.of(p[0], p[1], p[2]))
                        || at(p[0], p[1], p[2]).isSolid() || at(p[0], p[1] + 1, p[2]).isSolid()
                        || !at(p[0], p[1] - 1, p[2]).isSolid()) {
                    continue;
                }
                reached = Math.abs(p[0] - gx) <= 1 && Math.abs(p[2] - gz) <= 1;
                for (int dy = -1; dy <= 1; dy++) {
                    open.add(new int[]{p[0] + 1, p[1] + dy, p[2]});
                    open.add(new int[]{p[0] - 1, p[1] + dy, p[2]});
                    open.add(new int[]{p[0], p[1] + dy, p[2] + 1});
                    open.add(new int[]{p[0], p[1] + dy, p[2] - 1});
                }
            }
            assertTrue(reached, "no way into the cave at " + cave);
        }
    }
}
