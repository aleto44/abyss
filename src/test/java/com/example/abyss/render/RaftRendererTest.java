package com.example.abyss.render;

import com.example.abyss.model.FineModel;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RaftRendererTest {

    @Test
    void radiiAndLengthsComeInSteps() {
        assertEquals(0, RaftRenderer.radiusIndex(2.5f));
        assertEquals(RaftRenderer.RADII - 1, RaftRenderer.radiusIndex(6f));
        assertEquals(60, RaftRenderer.length(40f));
        assertEquals(130, RaftRenderer.length(127f));
        assertEquals(200, RaftRenderer.length(260f));
    }

    @Test
    void aSmoothLogsPiecesMeetWithoutGaps() {
        for (int ri = 0; ri < RaftRenderer.RADII; ri++) {
            FineModel piece = RaftRenderer.buildPiece(ri, 40);
            FineModel end = RaftRenderer.buildEnd(ri, true);
            int d = piece.sizeY / 2;
            // The axis runs through wood along the piece, and the end's ball starts where it stops.
            assertEquals(VoxelType.WOOD.ordinal(), piece.cube(0, d, d));
            assertEquals(VoxelType.WOOD.ordinal(), piece.cube(piece.sizeX - 1, d, d));
            assertEquals(VoxelType.WOOD.ordinal(), end.cube(0, d, d));
            assertEquals(piece.sizeY, end.sizeY);
        }
    }

    @Test
    void mushroomsStandOnTopOfTheLogNotInIt() {
        for (int ri = 0; ri < RaftRenderer.RADII; ri++) {
            FineModel clump = RaftRenderer.buildClump(ri, 1);
            assertTrue(clump.filled() > 50, "a clump: " + clump.filled());
            float r = RaftRenderer.radius(ri);
            int mid = clump.sizeZ / 2;
            // Straight above the axis nothing is below the log's top.
            int below = (int) Math.floor(r * 4f) - 1;
            for (int y = 0; y <= below; y++) {
                assertEquals(VoxelType.AIR.ordinal(), clump.cube(mid, y, mid), "inside the log at " + y);
            }
        }
    }
}
