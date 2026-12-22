package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IslandWaterTest {

    private static final int SIZE = VoxelData.SIZE;

    @Test
    void rainMakesWaterfallsLakesAndSprings() {
        IslandWater.Hydrology water = IslandWater.forSeed(42L);
        System.out.println("seed 42: " + water);
        assertTrue(water.falls.size() >= 8, "only " + water.falls.size() + " waterfalls");
        assertTrue(water.falls.stream().anyMatch(f -> f.level < 0), "no waterfall over the pit's lip");
        assertTrue(water.lakes > 0, "no lakes on the town slope");
        for (IslandWater.Fall f : water.falls) {
            assertTrue(f.flow >= IslandWater.FALL_MIN, "a waterfall without the water for it");
            assertTrue(f.top - f.bottom >= 6, "a waterfall that hardly falls");
        }
    }

    @Test
    void everyWaterfallHasAStreamBehindIt() {
        IslandWater.Hydrology water = IslandWater.forSeed(42L);
        for (IslandWater.Fall f : water.falls) {
            // Water within a few blocks behind the lip: a stream can come in at an angle.
            boolean found = false;
            for (int back = 1; back <= 4 && !found; back++) {
                for (int side = -3; side <= 3 && !found; side++) {
                    int x = (int) Math.floor(f.ox - f.ux * back + f.px * side);
                    int z = (int) Math.floor(f.oz - f.uz * back + f.pz * side);
                    for (int dy = -2; dy <= 2 && !found; dy++) {
                        found = water.isWater(x, f.top + dy, z);
                    }
                }
            }
            assertTrue(found, "no stream behind the fall at " + f.ox + ", " + f.top + ", " + f.oz);
        }
    }

    @Tag("slow")
    @Test
    void aFewLakesFeedAllTheStreamsOfTheTownSlope() {
        for (long seed : new long[]{42L, 7L, -1155869325L}) {
            IslandWater.Hydrology water = IslandWater.forSeed(seed);
            IslandShape shape = new IslandShape(seed);
            assertTrue(water.lakes >= 5 && water.lakes <= 16, "seed " + seed + " has " + water.lakes + " lakes");
            for (float[] at : shape.lakeBasins()) {
                assertTrue(water.lakeTop((int) at[0], (int) at[1]) != Integer.MIN_VALUE,
                        "seed " + seed + ": no lake in the basin at " + at[0] + ", " + at[1]);
            }
            // Every stretch of stream, in cells of two blocks, joins up with a lake.
            int n = 1950;
            boolean[] wet = new boolean[n * n];
            for (int c = 0; c < n * n; c++) {
                int x = 2 * (c % n) - n;
                int z = 2 * (c / n) - n;
                float r = (float) Math.hypot(x, z);
                wet[c] = r > shape.pitRadius(x / r, z / r) + 6f && water.streamsAt(x, z, 2) != null;
            }
            boolean[] seen = new boolean[n * n];
            for (int s = 0; s < n * n; s++) {
                if (!wet[s] || seen[s]) {
                    continue;
                }
                java.util.ArrayDeque<Integer> next = new java.util.ArrayDeque<>(List.of(s));
                seen[s] = true;
                boolean fed = false;
                while (!next.isEmpty()) {
                    int c = next.poll();
                    for (int k = 0; k < 9; k++) {
                        int m = c + k % 3 - 1 + (k / 3 - 1) * n;
                        fed |= water.lakeTop(2 * (m % n) - n, 2 * (m / n) - n) != Integer.MIN_VALUE;
                        if (wet[m] && !seen[m]) {
                            seen[m] = true;
                            next.add(m);
                        }
                    }
                }
                assertTrue(fed, "seed " + seed + ": a stream from nothing at " + (2 * (s % n) - n) + ", " + (2 * (s / n) - n));
            }
        }
    }

    /** The chunks round a fall, by position. */
    private static java.util.Map<String, VoxelData> chunksRound(IslandWater.Fall f, int reach, ProceduralGenerator generator) {
        java.util.Map<String, VoxelData> chunks = new java.util.HashMap<>();
        for (int cy = Math.floorDiv(f.bottom - 8, SIZE); cy <= Math.floorDiv(f.top + 24, SIZE); cy++) {
            for (int cz = Math.floorDiv((int) f.oz - reach, SIZE); cz <= Math.floorDiv((int) f.oz + reach, SIZE); cz++) {
                for (int cx = Math.floorDiv((int) f.ox - reach, SIZE); cx <= Math.floorDiv((int) f.ox + reach, SIZE); cx++) {
                    chunks.put(cx + "," + cy + "," + cz, generator.generateChunk(cx, cy, cz));
                }
            }
        }
        return chunks;
    }

    private static VoxelType at(java.util.Map<String, VoxelData> chunks, int x, int y, int z) {
        VoxelData c = chunks.get(Math.floorDiv(x, SIZE) + "," + Math.floorDiv(y, SIZE) + "," + Math.floorDiv(z, SIZE));
        return c == null ? null : c.getType(Math.floorMod(x, SIZE), Math.floorMod(y, SIZE), Math.floorMod(z, SIZE));
    }

    @Tag("slow")
    @Test
    void waterNeverStandsWithItsSideBare() {
        ProceduralGenerator generator = new ProceduralGenerator(42L);
        int wet = 0;
        int bare = 0;
        StringBuilder where = new StringBuilder();
        for (IslandWater.Fall f : IslandWater.falls(42L).stream().filter(f -> f.level < 0).limit(12).toList()) {
            java.util.Map<String, VoxelData> chunks = chunksRound(f, 48, generator);
            for (int y = f.top - 20; y <= f.top + 20; y++) {
                for (int z = (int) f.oz - 40; z <= f.oz + 40; z++) {
                    for (int x = (int) f.ox - 40; x <= f.ox + 40; x++) {
                        if (at(chunks, x, y, z) != VoxelType.WATER) {
                            continue;
                        }
                        wet++;
                        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                            // Open beside it, with no water at most two down (a step, which the mesher slopes over).
                            if (at(chunks, x + d[0], y, z + d[1]) == VoxelType.AIR
                                    && at(chunks, x + d[0], y - 1, z + d[1]) != VoxelType.WATER
                                    && at(chunks, x + d[0], y - 2, z + d[1]) != VoxelType.WATER
                                    && !underSheet(chunks, x, y, z)) {
                                bare++;
                                if (where.length() < 1500) {
                                    where.append(String.format("%d,%d,%d by fall %.0f,%d,%.0f u %.2f,%.2f%n", x, y, z, f.ox, f.top, f.oz, f.ux, f.uz));
                                }
                            }
                        }
                    }
                }
            }
        }
        System.out.printf("%d of %d water blocks near lips have a bare side%n%s", bare, wet, where);
        // What is left is the corners of lips.
        assertTrue(bare < wet * 3 / 100, bare + " bare sides on " + wet + " blocks");
    }

    /** Whether a sheet comes down within a few blocks: it hides the back of the pool it lands in. */
    private static boolean underSheet(java.util.Map<String, VoxelData> chunks, int x, int y, int z) {
        for (int k = 0; k < 49; k++) {
            if (at(chunks, x + k % 7 - 3, y + 3, z + k / 7 - 3) == VoxelType.WATERFALL) {
                return true;
            }
        }
        return false;
    }

    @Test
    void streamsShowInDistantTerrain() {
        IslandWater.Hydrology water = IslandWater.forSeed(42L);
        IslandWater.Fall f = water.falls.stream().filter(q -> q.level < 0).findFirst().orElseThrow();
        ProceduralGenerator generator = new ProceduralGenerator(42L);
        for (int stride : new int[]{2, 4, 8}) {
            int size = SIZE * stride;
            int bx = Math.floorDiv((int) (f.ox - f.ux * 20), size) * size;
            int by = Math.floorDiv(f.top, size) * size;
            int bz = Math.floorDiv((int) (f.oz - f.uz * 20), size) * size;
            byte[] out = new byte[34 * 34 * 34];
            new IslandProcessor(42L).sample(bx, by, bz, stride, 34, 0, 34, out);
            assertTrue(count(out, VoxelType.WATER) > 3, "no stream at stride " + stride);
        }
    }

    @Test
    void chunksHoldTheSheet() {
        IslandWater.Fall f = IslandWater.falls(42L).get(0);
        int y = f.top - 20;
        float out = IslandWater.Fall.arc(20) + IslandWater.Fall.thickness(20) / 2f;
        int x = Math.round(f.ox + f.ux * out);
        int z = Math.round(f.oz + f.uz * out);
        ProceduralGenerator generator = new ProceduralGenerator(42L);
        VoxelData chunk = generator.generateChunk(Math.floorDiv(x, SIZE), Math.floorDiv(y, SIZE), Math.floorDiv(z, SIZE));
        assertTrue(count(chunk.getBlocks(), VoxelType.WATERFALL) > 20, "no waterfall in the chunk the sheet passes through");
    }

    @Test
    void theRendererSeesTheSameSheets() {
        List<IslandWater.Fall> falls = IslandWater.falls(42L);
        List<Waterfalls.Sheet> sheets = Waterfalls.forSeed(42L).stream().filter(s -> !s.rapid()).toList();
        assertEquals(falls.size(), sheets.size());
        IslandWater.Fall f = falls.get(0);
        Waterfalls.Sheet s = sheets.get(0);
        assertEquals(f.top, s.top());
        assertEquals(IslandWater.Fall.arc(50) + IslandWater.Fall.thickness(50), s.outer(50), 1e-5f);
        assertEquals(f.spread(50), s.halfWidth(50), 1e-5f);
    }

    @Test
    void streamsAreStillWaterInTheChunks() {
        ProceduralGenerator generator = new ProceduralGenerator(42L);
        int found = 0;
        for (int k = 0; k < 40; k++) {
            IslandWater.Fall f = IslandWater.falls(42L).get(k);
            int x = (int) Math.floor(f.ox - f.ux * 2);
            int z = (int) Math.floor(f.oz - f.uz * 2);
            boolean water = false;
            // A stream may come down a step or two on its last blocks before the lip.
            for (int y = f.top - 1; y <= f.top + 4 && !water; y++) {
                VoxelData chunk = generator.generateChunk(Math.floorDiv(x, SIZE), Math.floorDiv(y, SIZE), Math.floorDiv(z, SIZE));
                water = chunk.getType(Math.floorMod(x, SIZE), Math.floorMod(y, SIZE), Math.floorMod(z, SIZE)) == VoxelType.WATER;
            }
            found += water ? 1 : 0;
        }
        // Behind a few of them it bends away sooner.
        assertTrue(found >= 36, "water just behind the lip of only " + found + " of 40 falls");
    }

    private static int count(byte[] blocks, VoxelType type) {
        int n = 0;
        for (byte b : blocks) {
            n += b == type.id() ? 1 : 0;
        }
        return n;
    }
}
