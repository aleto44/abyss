package com.example.abyss.world.gen.roots;

import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The great trees and the stone they heaved, across the three layers that draw them. */
@Tag("slow")
class RootedForestTest {

    private static final long SEED = 42L;
    private static final int SIZE = VoxelData.SIZE;
    private final ProceduralGenerator generator = new ProceduralGenerator(SEED);

    private VoxelType at(int x, int y, int z) {
        VoxelData c = generator.generateChunk(Math.floorDiv(x, SIZE), Math.floorDiv(y, SIZE), Math.floorDiv(z, SIZE));
        return c.getType(Math.floorMod(x, SIZE), Math.floorMod(y, SIZE), Math.floorMod(z, SIZE));
    }

    @Test
    void builtOncePerSeedAndTheSameEachTime() {
        assertSame(RootedForest.forSeed(SEED), RootedForest.forSeed(SEED));
        assertTrue(RootedForest.forSeed(SEED).giants().size() >= 6, "giants: " + RootedForest.forSeed(SEED).giants().size());
    }

    @Test
    void everyGiantsTrunkRunsOnIntoTheStoneAsRoots() {
        for (RootedForest.Tree g : RootedForest.forSeed(SEED).giants()) {
            int x = Math.round(g.x());
            int z = Math.round(g.z());
            float ceil = com.example.abyss.world.gen.dome.DomeGenerator.ceiling((float) Math.hypot(x, z));
            assertTrue(wood(at(x, (int) ceil - 20, z)), "trunk below the ceiling at " + x + ", " + z);
            assertTrue(wood(at(x, (int) ceil + 8, z)), "root flare in the stone at " + x + ", " + z);
        }
    }

    @Test
    void theOldestGiantRaisedAMountainUnderTheCloud() {
        RootedForest f = RootedForest.forSeed(SEED);
        RootedForest.Tree elder = f.giants().stream().max((a, b) -> Float.compare(a.domeHeight(), b.domeHeight())).orElseThrow();
        int x = Math.round(elder.x());
        int z = Math.round(elder.z());
        int ground = com.example.abyss.world.gen.cloud.CloudFloorGenerator.DECK_BASE - 5;
        while (!at(x, ground, z).isSolid() || at(x, ground, z) == VoxelType.CLOUD) {
            ground--;
        }
        assertTrue(ground > RootedForest.GROUND + 350, "ground over the oldest giant at " + ground);
    }

    /** Living or rotten wood: roots crossing the trunk's foot have moss and rot on their skins. */
    private static boolean wood(VoxelType t) {
        return t == VoxelType.BARK || t == VoxelType.ROTWOOD || t == VoxelType.MOSS || t == VoxelType.DEADWOOD;
    }
}
