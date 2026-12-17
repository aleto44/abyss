package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class IslandWaterTest {

    private static final int SIZE = VoxelData.SIZE;

    @Test
    void thePitHasWaterfallsWithStreamsAboveThem() {
        List<IslandWater.Fall> falls = IslandWater.forSeed(42L);
        assertTrue(falls.size() >= 8, "only " + falls.size() + " waterfalls");
        for (IslandWater.Fall f : falls) {
            assertTrue(f.waterCount > 50, "a waterfall without a stream feeding it");
            assertTrue(f.top - f.bottom >= 6, "a waterfall that hardly falls");
        }
    }

    @Test
    void chunksAndDistantTerrainBothShowTheSheet() {
        IslandWater.Fall f = IslandWater.forSeed(42L).get(0);
        int y = f.top - 20;
        float out = IslandWater.Fall.arc(20) + IslandWater.Fall.thickness(20) / 2f;
        int x = Math.round(f.ox + f.ux * out);
        int z = Math.round(f.oz + f.uz * out);
        ProceduralGenerator generator = new ProceduralGenerator(42L);
        VoxelData chunk = generator.generateChunk(Math.floorDiv(x, SIZE), Math.floorDiv(y, SIZE), Math.floorDiv(z, SIZE));
        assertTrue(count(chunk.getBlocks(), VoxelType.FALLING_WATER) > 20, "no falling water in the chunk the sheet passes through");

        byte[] coarse = new byte[34 * 34 * 34];
        int stride = 4;
        int size = SIZE * stride;
        generator.sampleCoarse(Math.floorDiv(x, size) * size, Math.floorDiv(y, size) * size,
                Math.floorDiv(z, size) * size, stride, coarse);
        assertTrue(count(coarse, VoxelType.FALLING_WATER) > 0, "distant terrain lost the sheet");
    }

    @Test
    void streamsAreStillWaterOnTheLedge() {
        IslandWater.Fall f = IslandWater.forSeed(42L).get(0);
        int x = f.water[0];
        int y = f.water[1];
        int z = f.water[2];
        VoxelData chunk = new ProceduralGenerator(42L).generateChunk(Math.floorDiv(x, SIZE), Math.floorDiv(y, SIZE), Math.floorDiv(z, SIZE));
        assertTrue(chunk.getType(Math.floorMod(x, SIZE), Math.floorMod(y, SIZE), Math.floorMod(z, SIZE)) == VoxelType.WATER);
    }

    private static int count(byte[] blocks, VoxelType type) {
        int n = 0;
        for (byte b : blocks) {
            n += b == type.id() ? 1 : 0;
        }
        return n;
    }
}
