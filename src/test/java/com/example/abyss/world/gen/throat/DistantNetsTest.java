package com.example.abyss.world.gen.throat;

import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.mesh.GreedyMesher;
import com.example.abyss.world.mesh.SectionedMeshData;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.FineGrid;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Throat's nets are the same thin webs in distant terrain, not lattices of whole voxels. */
class DistantNetsTest {

    /** A stretch of the tube with nets in it on seed 42: 256 blocks down to here, 128 either side of the axis. */
    private static final int LOW = -2816;

    private final ProceduralGenerator generator = new ProceduralGenerator(42L);

    @Test
    void netsAreAboutAsThickFromAfar() {
        double near = near();
        assertTrue(near > 100, "no net where the test looks: " + near);
        for (int stride : new int[]{2, 4}) {
            double ratio = distant(stride) / near;
            // 2.6 times the volume is 1.6 times the width: under a pixel where these voxels start.
            assertTrue(ratio > 0.6 && ratio < (stride == 2 ? 2.6 : 4.5),
                    "silk at " + stride + "-block voxels is " + ratio + " times what is there");
        }
    }

    @Test
    void aNetsVoxelsAreMeshedInQuarters() {
        GreedyMesher mesher = new GreedyMesher();
        int quads = 0;
        for (int y = LOW; y < LOW + 256; y += 64) {
            generator.sampleCoarse(0, y, 0, 2, mesher.borderedBuffer(), mesher.distantCubes());
            SectionedMeshData mesh = mesher.meshOctants();
            quads += mesh.fineQuads();
            assertEquals(mesh.vertices().length, (mesh.fineBase() + mesh.fineQuads()) * 8);
        }
        assertTrue(quads > 100, "only " + quads + " quads of silk");
        assertEquals(0, mesher.distantCubes().count(), "cubes left over for the next chunk");
    }

    /** Blocks of silk in chunks. */
    private double near() {
        VoxelData data = new VoxelData();
        long cubes = 0;
        for (int y = LOW; y < LOW + 256; y += 32) {
            for (int z = -128; z < 128; z += 32) {
                for (int x = -128; x < 128; x += 32) {
                    generator.generateInto(data, x / 32, y / 32, z / 32);
                    FineBlocks fine = data.fine().finish(data.getBlocks());
                    for (int i = 0; i < fine.count(); i++) {
                        for (int k = 0; k < FineBlocks.CUBES; k++) {
                            cubes += fine.cube(i, k) == VoxelType.SILK.ordinal() ? 1 : 0;
                        }
                    }
                }
            }
        }
        return cubes / 64.0;
    }

    /** Blocks of silk in distant voxels, whole ones and their cubes. */
    private double distant(int stride) {
        FineGrid grid = new FineGrid();
        byte[] samples = new byte[34 * 34 * 34];
        int size = 32 * stride;
        double cubes = 0;
        for (int y = LOW; y < LOW + 256; y += size) {
            for (int z = -128; z < 128; z += size) {
                for (int x = -128; x < 128; x += size) {
                    generator.sampleCoarse(x, y, z, stride, samples, grid);
                    for (byte id : samples) {
                        cubes += id == VoxelType.SILK.id() ? 64 : 0;
                    }
                    for (int slot = 0; slot < grid.count(); slot++) {
                        for (int k = 0; k < FineBlocks.CUBES; k++) {
                            cubes += grid.cube(slot, k) == VoxelType.SILK.ordinal() ? 1 : 0;
                        }
                    }
                }
            }
        }
        return cubes / 64.0 * stride * stride * stride;
    }
}
