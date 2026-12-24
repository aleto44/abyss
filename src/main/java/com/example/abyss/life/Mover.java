package com.example.abyss.life;

import com.example.abyss.model.FineModel;
import com.example.abyss.world.voxel.VoxelType;

/**
 * A thing built of quarter blocks that goes about: a car or a crate on a rope, a ship. Where it is, is a matter of the time
 * alone, so it can be drawn between two ticks and asked where it was a tick ago by whoever stands on it ({@link Decks}).
 */
abstract class Mover {

    /** Where one is: its pivot, and which way its x axis points, in radians. */
    static final class Pose {
        double x;
        double y;
        double z;
        double yaw;
        /** How far its front is tipped up, in radians. */
        double tilt;
        /** What it looks like then: the load comes and goes. */
        FineModel model;
        /** Not there at all. */
        boolean gone;
    }

    /** The cube of its models that is at its place: x and z the middle, y what is level with it. */
    final float pivotX;
    final float pivotY;
    final float pivotZ;
    /** How far any of it is from its place, in blocks. */
    final float reach;

    Mover(FineModel model, float pivotX, float pivotY, float pivotZ) {
        this.pivotX = pivotX;
        this.pivotY = pivotY;
        this.pivotZ = pivotZ;
        float dx = Math.max(pivotX, model.sizeX - pivotX);
        float dy = Math.max(pivotY, model.sizeY - pivotY);
        float dz = Math.max(pivotZ, model.sizeZ - pivotZ);
        reach = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) / 4;
    }

    /** Where it is at a time, in the simulation's seconds. */
    abstract void at(double seconds, Pose out);

    /** Set for what only moves while somebody is there by day to work it. */
    Clock byDay;

    /** Where it is at the town's time. */
    final void now(double t, Pose out) {
        at(byDay == null ? t : byDay.byDay(t), out);
    }

    static boolean solid(FineModel m, int x, int y, int z) {
        return VoxelType.isSolid(m.cube(x, y, z));
    }
}
