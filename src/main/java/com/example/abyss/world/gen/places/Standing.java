package com.example.abyss.world.gen.places;

import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelData;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * How much of a hut still stands as it was built. With the frame of its door gone, or half of the hut round it, there is no door there any more, only what is
 * left of a hut.
 */
public final class Standing {

    /** Less of the doorway than this, or of the whole hut, and it isn't one. */
    static final double DOORWAY = 0.55;
    static final double HUT = 0.5;

    /** Quarter cubes: the block's x, y and z and the cube's number in it, four each. */
    private final int[] doorway;
    private final int[] hut;

    private Standing(int[] doorway, int[] hut) {
        this.doorway = doorway;
        this.hut = hut;
    }

    /** What there is to stand of a hut. */
    public static Standing of(Place hut) {
        Place.Moving gate = Elsewhere.gate(hut);
        double c = Math.cos(gate.facing());
        double s = Math.sin(gate.facing());
        List<int[]> frame = new ArrayList<>();
        List<int[]> all = new ArrayList<>();
        for (Canvas.Piece p : hut.pieces) {
            int fine = 0;
            for (int k = 0; k < p.keys().length; k++) {
                boolean parts = p.ids()[k] == VoxelType.FINE.id();
                int from = parts ? fine++ * FineBlocks.CUBES : 0;
                int x = p.cx() * VoxelData.SIZE + (p.keys()[k] & Chunk.MASK);
                int y = p.cy() * VoxelData.SIZE + (p.keys()[k] >> 10);
                int z = p.cz() * VoxelData.SIZE + (p.keys()[k] >> 5 & Chunk.MASK);
                for (int i = 0; i < FineBlocks.CUBES; i++) {
                    if (!VoxelType.isSolid(parts ? p.cubes()[from + i] : p.ids()[k])) {
                        continue;
                    }
                    double ox = x + ((i & 3) + 0.5) / 4 - gate.x();
                    double oy = y + ((i >> 4) + 0.5) / 4 - gate.y();
                    double oz = z + ((i >> 2 & 3) + 0.5) / 4 - gate.z();
                    double in = -(ox * c + oz * s);
                    double right = Math.abs(ox * s - oz * c);
                    // From over the floor to the turf, and as far back as the hut goes. What lies against it outside isn't of it.
                    if (oy < 0.3 || oy > 4 || right > 2.4 || in < -0.6 || in > 3.8) {
                        continue;
                    }
                    int[] cube = {x, y, z, i};
                    all.add(cube);
                    if (in < 0.35 && right < OldHut.HALF + 0.55 && oy < OldHut.TALL + 0.6) {
                        frame.add(cube);
                    }
                }
            }
        }
        return new Standing(flat(frame), flat(all));
    }

    private static int[] flat(List<int[]> cubes) {
        return cubes.stream().flatMapToInt(Arrays::stream).toArray();
    }

    /** Whether there is so little left of it that its door is gone. While it isn't all loaded nobody can tell, and it isn't. */
    public boolean ruined(World world) {
        double frame = left(world, doorway);
        double all = left(world, hut);
        return frame >= 0 && all >= 0 && (frame < DOORWAY || all < HUT);
    }

    /** The share of some cubes that is there, whatever they are of by now, or -1 if not all of the place is loaded. */
    private static double left(World world, int[] cubes) {
        int n = 0;
        for (int k = 0; k < cubes.length; k += 4) {
            int id = world.getCube(cubes[k], cubes[k + 1], cubes[k + 2], cubes[k + 3]);
            if (id == World.UNLOADED) {
                return -1;
            }
            n += VoxelType.isSolid(id) ? 1 : 0;
        }
        return cubes.length == 0 ? -1 : 4.0 * n / cubes.length;
    }
}
