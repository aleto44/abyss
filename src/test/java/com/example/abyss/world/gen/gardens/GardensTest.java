package com.example.abyss.world.gen.gardens;

import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.ShaftLight;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GardensTest {

    private static final int SIZE = VoxelData.SIZE;
    private final ProceduralGenerator generator = new ProceduralGenerator(42L);

    @Test
    void chamberMeetsTheForestFunnelAndTheShaftBelow() {
        assertEquals(IslandShape.FUNNEL_RADIUS, GardensShape.meanRadius(GardensShape.TOP), 0.01f);
        assertEquals(GardensShape.footRadius(), GardensShape.meanRadius(GardensShape.BOTTOM), 0.01f);
        assertTrue(GardensShape.meanRadius(-2000) > 1.5f * IslandShape.FUNNEL_RADIUS, "the hall is wider than the neck");
        assertEquals(GardensShape.meanRadius(-2000), ShaftLight.radius(-2000), 15f, "the shaft's light fills the hall");
    }

    @Test
    void nothingFloatsAboveTheLowerForest() {
        Floaters floaters = new Floaters(42L);
        for (int j = -40; j <= 10; j++) {
            for (int k = -12; k <= 12; k++) {
                for (int i = -12; i <= 12; i++) {
                    for (boolean giant : new boolean[]{false, true}) {
                        Floaters.Isle s = floaters.isle(giant, i, j, k);
                        if (s != null) {
                            assertTrue(s.y() < Floaters.LIFT_START, "island at y=" + s.y());
                            float rc = (float) Math.hypot(s.x(), s.z());
                            assertTrue(rc + 0.75f * s.radius() <= Floaters.room(s.y()) + 0.01f, "island outside the room: " + s);
                        }
                    }
                }
            }
        }
    }

    @Test
    void theHallIsMostlyOpenDownTheAxis() {
        // A column of chunks down the axis through the hall, where the player falls.
        int solid = 0;
        int total = 0;
        for (int y = -1650; y > -2300; y -= SIZE) {
            VoxelData chunk = generator.generateChunk(0, Math.floorDiv(y, SIZE), 0);
            for (byte b : chunk.getBlocks()) {
                solid += VoxelType.isVisible(b) ? 1 : 0;
                total++;
            }
        }
        float share = solid / (float) total;
        assertTrue(share < 0.25f, "hall too full: " + share);
    }

    @Test
    void outsideTheWallIsRock() {
        VoxelData chunk = generator.generateChunk(1200 / SIZE, -2000 / SIZE, 0);
        for (byte b : chunk.getBlocks()) {
            assertEquals(VoxelType.STONE.id(), b);
        }
    }
}
