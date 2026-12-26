package com.example.abyss.entity;

import com.example.abyss.world.World;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

/**
 * What rock under a body and over it leaves of a wind that blows up at it. No air comes up through a floor, so on stone, and in the air not far over it, it is calm;
 * only by an edge with a drop under it does the wind come round, and hardest at the lip, where all that runs up the wall is squeezed past. Under a roof it turns
 * aside. A net is no floor: the wind goes through it.
 */
final class Lee {

    /** From the edge, in blocks: up to here all of the wind is there, and from here on in none. */
    private static final double LIP = 0.6;
    private static final double CALM = 2.6;
    private static final double LOOKS = 0.4;
    /** How far down there must be nothing for it to be an edge. */
    private static final int DROP = 6;
    /** So far over the floor it still shelters them; it does less and less from the first to the second. */
    private static final double SHELTERS = 6;
    private static final double OPEN = 10;
    /** The lip's own rush of air is spent so far over it. */
    private static final double RUSHES = 8;
    /** So near under a roof the wind begins to turn aside. */
    private static final double ROOF = 3;

    /** How much of the wind gets to them, 0 to 1. */
    float open = 1;
    /** How much of the rush at a lip does, 0 to 1. */
    float lip;

    /** Out in the open, with nothing near. */
    void none() {
        open = 1;
        lip = 0;
    }

    void look(World world, Body b) {
        none();
        double floor = Double.NaN;
        for (int i = 0; i < 5 && Double.isNaN(floor); i++) {
            double cx = i == 0 ? b.x : b.x + (i % 2 == 0 ? 0.9 : -0.9) * b.halfWidth;
            double cz = i == 0 ? b.z : b.z + (i < 3 ? 0.9 : -0.9) * b.halfWidth;
            floor = floor(world, cx, b.y, cz, (int) OPEN);
        }
        if (Double.isNaN(floor)) {
            return;
        }
        double over = Math.max(0, b.y - floor);
        double near = 1 - smooth((edge(world, b.x, floor, b.z) - LIP) / (CALM - LIP));
        double roof = 1;
        for (double up = 0; up < ROOF; up += 0.25) {
            if (rock(world, b.x, b.y + b.height + up, b.z)) {
                roof = up / ROOF;
                break;
            }
        }
        open = (float) ((near + (1 - near) * smooth((over - SHELTERS) / (OPEN - SHELTERS))) * roof);
        lip = (float) (near * Math.max(0, 1 - over / RUSHES) * roof);
    }

    /** How far it is to the nearest edge, as far as that matters. */
    private static double edge(World world, double x, double floor, double z) {
        double nearest = CALM;
        for (int i = 0; i < 16; i++) {
            double dx = Math.cos(i * Math.PI / 8);
            double dz = Math.sin(i * Math.PI / 8);
            for (double far = 0; far < nearest; far += LOOKS) {
                double px = x + dx * far;
                double pz = z + dz * far;
                if (rock(world, px, floor + 1.2, pz)) {
                    break; // a wall is no edge
                }
                if (Double.isNaN(floor(world, px, floor + 1.1, pz, DROP + 1))) {
                    nearest = far;
                }
            }
        }
        return nearest;
    }

    /** How high the rock is that is under a point, at most so far down; NaN for none. */
    private static double floor(World world, double x, double y, double z, int down) {
        int top = (int) Math.floor(y - 0.01);
        for (int by = top; by > top - down; by--) {
            for (double in = 0.875; in > 0; in -= 0.25) {
                if (rock(world, x, by + in, z)) {
                    return by + in + 0.125;
                }
            }
        }
        return Double.NaN;
    }

    private static boolean rock(World world, double x, double y, double z) {
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        int id = world.getBlock(bx, by, bz);
        if (id == VoxelType.FINE.ordinal()) {
            id = world.getCube(bx, by, bz, FineBlocks.sub((int) ((x - bx) * 4), (int) ((y - by) * 4), (int) ((z - bz) * 4)));
        }
        return id == World.UNLOADED || id > 0 && id != VoxelType.SILK.ordinal() && VoxelType.isSolid(id);
    }

    private static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
