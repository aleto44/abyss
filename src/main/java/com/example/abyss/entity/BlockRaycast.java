package com.example.abyss.entity;

import com.example.abyss.world.World;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

/**
 * Finds the first targetable block along a ray (voxel traversal, Amanatides &amp; Woo).
 * Air and water are passed through, and so are the gaps between a {@code FINE} block's cubes: it
 * is hit only where the ray meets one of them, through that cube's face.
 */
public final class BlockRaycast {

    /** The block hit and the face it was entered through. */
    public record Hit(int x, int y, int z, int normalX, int normalY, int normalZ, int blockId) {
    }

    private BlockRaycast() {
    }

    /** How far along a ray, whose direction has length 1, the first targetable block or cube is met; {@code maxDistance} if none is. */
    public static double distance(World world, double ox, double oy, double oz,
                                  float dirX, float dirY, float dirZ, float maxDistance) {
        Hit hit = cast(world, ox, oy, oz, dirX, dirY, dirZ, maxDistance);
        if (hit == null) {
            return maxDistance;
        }
        double c = FineBlocks.CUBE;
        if (hit.blockId() != VoxelType.FINE.ordinal()) {
            return Math.min(maxDistance, enters(hit.x(), hit.y(), hit.z(), 1, ox, oy, oz, dirX, dirY, dirZ));
        }
        double best = maxDistance;
        for (int sy = 0; sy < FineBlocks.N; sy++) {
            for (int sz = 0; sz < FineBlocks.N; sz++) {
                for (int sx = 0; sx < FineBlocks.N; sx++) {
                    int m = world.getCube(hit.x(), hit.y(), hit.z(), FineBlocks.sub(sx, sy, sz));
                    if (m != World.UNLOADED && m != VoxelType.AIR.id() && !VoxelType.isWater(m)) {
                        best = Math.min(best, enters(hit.x() + sx * c, hit.y() + sy * c, hit.z() + sz * c, c, ox, oy, oz, dirX, dirY, dirZ));
                    }
                }
            }
        }
        return best;
    }

    /** How far along a ray it enters a box with sides of a length: 0 from inside it, infinitely far if it passes it by. */
    private static double enters(double x, double y, double z, double side, double ox, double oy, double oz,
                                 float dirX, float dirY, float dirZ) {
        double[] lo = {x - ox, y - oy, z - oz};
        float[] d = {dirX, dirY, dirZ};
        double near = 0;
        double far = Double.POSITIVE_INFINITY;
        for (int k = 0; k < 3; k++) {
            if (d[k] == 0) {
                if (lo[k] > 0 || lo[k] + side < 0) {
                    return Double.POSITIVE_INFINITY;
                }
                continue;
            }
            double a = lo[k] / d[k];
            double b = (lo[k] + side) / d[k];
            near = Math.max(near, Math.min(a, b));
            far = Math.min(far, Math.max(a, b));
        }
        return near <= far ? near : Double.POSITIVE_INFINITY;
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
            if (id == VoxelType.FINE.ordinal()) {
                Hit hit = hitCube(world, bx, by, bz, ox, oy, oz, dirX, dirY, dirZ, maxDistance);
                if (hit != null) {
                    return hit;
                }
            } else if (id != VoxelType.AIR.id() && !VoxelType.isWater(id)) {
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

    /** The nearest cube of the fine block at (bx, by, bz) the ray meets within reach, or null. */
    private static Hit hitCube(World world, int bx, int by, int bz, double ox, double oy, double oz,
                               float dirX, float dirY, float dirZ, float maxDistance) {
        double best = maxDistance;
        int axis = -1;
        double c = FineBlocks.CUBE;
        for (int sy = 0; sy < FineBlocks.N; sy++) {
            for (int sz = 0; sz < FineBlocks.N; sz++) {
                for (int sx = 0; sx < FineBlocks.N; sx++) {
                    int m = world.getCube(bx, by, bz, FineBlocks.sub(sx, sy, sz));
                    if (m == World.UNLOADED || m == VoxelType.AIR.id() || VoxelType.isWater(m)) {
                        continue;
                    }
                    // Slab test against the cube's box.
                    double[] lo = {bx + sx * c, by + sy * c, bz + sz * c};
                    double[] o = {ox, oy, oz};
                    double[] d = {dirX, dirY, dirZ};
                    double near = 0;
                    double far = best;
                    int enter = -1;
                    for (int k = 0; k < 3 && near <= far; k++) {
                        if (d[k] == 0) {
                            if (o[k] < lo[k] || o[k] > lo[k] + c) {
                                near = far + 1;
                            }
                            continue;
                        }
                        double t0 = (lo[k] - o[k]) / d[k];
                        double t1 = (lo[k] + c - o[k]) / d[k];
                        if (t0 > t1) {
                            double t = t0;
                            t0 = t1;
                            t1 = t;
                        }
                        if (t0 > near) {
                            near = t0;
                            enter = k;
                        }
                        far = Math.min(far, t1);
                    }
                    if (near <= far && near < best) {
                        best = near;
                        axis = enter;
                    }
                }
            }
        }
        if (best >= maxDistance && axis < 0) {
            return null;
        }
        int nx = axis == 0 ? (dirX > 0 ? -1 : 1) : 0;
        int ny = axis == 1 ? (dirY > 0 ? -1 : 1) : 0;
        int nz = axis == 2 ? (dirZ > 0 ? -1 : 1) : 0;
        return new Hit(bx, by, bz, nx, ny, nz, VoxelType.FINE.ordinal());
    }

    private static double boundaryDistance(double origin, float dir) {
        double frac = origin - Math.floor(origin);
        return dir > 0 ? 1.0 - frac : frac;
    }
}
