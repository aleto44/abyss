package com.example.abyss.life;

import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;
import com.example.abyss.world.World;

/** Where whatever walks can put its feet, on the blocks as they are. */
public final class Footing {

    private Footing() {
    }

    /** The top of the ground nearest to a height, so many blocks up or down; NaN where there is none to stand on, or it isn't loaded. */
    public static double ground(World world, double x, double y, double z, int up, int down) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int from = (int) Math.floor(y + 0.01) + up;
        for (int by = from; by >= from - up - down; by--) {
            int id = world.getBlock(bx, by, bz);
            if (id == World.UNLOADED || VoxelType.isWater(id)) {
                return Double.NaN;
            }
            if (id == VoxelType.FINE.ordinal()) {
                for (int q = 3; q >= 0; q--) {
                    int sub = FineBlocks.sub((int) Math.floor((x - bx) * 4), q, (int) Math.floor((z - bz) * 4));
                    if (VoxelType.isSolid(world.getCube(bx, by, bz, sub))) {
                        double top = by + (q + 1) / 4.0;
                        return top > y + up + 0.05 ? Double.NaN : top; // the side of something, not its top
                    }
                }
            } else if (VoxelType.isSolid(id)) {
                return by == from ? Double.NaN : by + 1;
            }
        }
        return Double.NaN;
    }
}
