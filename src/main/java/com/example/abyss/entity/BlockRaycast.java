package com.example.abyss.entity;

import com.example.abyss.world.World;
import com.example.abyss.world.voxel.VoxelType;

/**
 * Finds the first targetable block along a ray (voxel traversal, Amanatides &amp; Woo).
 * Air and water are passed through.
 */
public final class BlockRaycast {

    /** The block hit and the face it was entered through. */
    public record Hit(int x, int y, int z, int normalX, int normalY, int normalZ, int blockId) {
    }

    private BlockRaycast() {
    }

    public static Hit cast(World world, double ox, double oy, double oz,
                           float dirX, float dirY, float dirZ, float maxDistance) {
        int bx = (int) Math.floor(ox);
        int by = (int) Math.floor(oy);
        int bz = (int) Math.floor(oz);
        int stepX = dirX > 0 ? 1 : -1;
        int stepY = dirY > 0 ? 1 : -1;
        int stepZ = dirZ > 0 ? 1 : -1;
        double tDeltaX = dirX == 0 ? Double.MAX_VALUE : Math.abs(1.0 / dirX);
        double tDeltaY = dirY == 0 ? Double.MAX_VALUE : Math.abs(1.0 / dirY);
        double tDeltaZ = dirZ == 0 ? Double.MAX_VALUE : Math.abs(1.0 / dirZ);
        double tMaxX = dirX == 0 ? Double.MAX_VALUE : boundaryDistance(ox, dirX) * tDeltaX;
        double tMaxY = dirY == 0 ? Double.MAX_VALUE : boundaryDistance(oy, dirY) * tDeltaY;
        double tMaxZ = dirZ == 0 ? Double.MAX_VALUE : boundaryDistance(oz, dirZ) * tDeltaZ;
        int nx = 0;
        int ny = 0;
        int nz = 0;
        double t = 0;
        while (t <= maxDistance) {
            int id = world.getBlock(bx, by, bz);
            if (id == World.UNLOADED) {
                return null;
            }
            boolean targetable = id != VoxelType.AIR.id() && id != VoxelType.WATER.id();
            if (targetable) {
                return new Hit(bx, by, bz, nx, ny, nz, id);
            }
            if (tMaxX < tMaxY && tMaxX < tMaxZ) {
                t = tMaxX;
                tMaxX += tDeltaX;
                bx += stepX;
                nx = -stepX;
                ny = 0;
                nz = 0;
            } else if (tMaxY < tMaxZ) {
                t = tMaxY;
                tMaxY += tDeltaY;
                by += stepY;
                nx = 0;
                ny = -stepY;
                nz = 0;
            } else {
                t = tMaxZ;
                tMaxZ += tDeltaZ;
                bz += stepZ;
                nx = 0;
                ny = 0;
                nz = -stepZ;
            }
        }
        return null;
    }

    private static double boundaryDistance(double origin, float dir) {
        double frac = origin - Math.floor(origin);
        return dir > 0 ? 1.0 - frac : frac;
    }
}
