package com.example.abyss.debug;

import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The audit measures how thick thin things look, whatever they are, down to quarter blocks. */
class DistantThicknessTest {

    private static final int BOX = DistantAudit.BOX;

    @Test
    void aLatticeDrawnInWholeVoxelsIsTooThick() {
        // Wires a quarter block thick every 16 blocks, against the same ones two blocks thick.
        double times = DistantAudit.timesAsThick(wires(1, true), wires(2, false), VoxelType.SILK);
        assertEquals(8.0, times, 0.8);
        assertTrue(times > DistantAudit.THICKER[0]);
    }

    @Test
    void theSameLatticeIsNot() {
        assertEquals(1.0, DistantAudit.timesAsThick(wires(1, true), wires(1, true), VoxelType.SILK), 0.001);
    }

    private static DistantAudit.Box wires(int width, boolean quarter) {
        byte[] blocks = new byte[BOX * BOX * BOX];
        DistantAudit.Cubes cubes = new DistantAudit.Cubes();
        cubes.clear(1);
        for (int z = 8; z < BOX; z += 16) {
            for (int dz = 0; dz < width; dz++) {
                for (int dy = 0; dy < width; dy++) {
                    for (int x = 0; x < BOX; x++) {
                        int i = ((100 + dy) * BOX + z + dz) * BOX + x;
                        blocks[i] = quarter ? VoxelType.FINE.id() : VoxelType.SILK.id();
                        if (quarter) {
                            int to = cubes.add(x, 100, z);
                            for (int k = 0; k < FineBlocks.N; k++) {
                                cubes.set(to + FineBlocks.sub(k, 0, 0), VoxelType.SILK);
                            }
                        }
                    }
                }
            }
        }
        return new DistantAudit.Box(blocks, cubes);
    }
}
