package com.example.abyss.world.gen.places;

import com.example.abyss.world.voxel.VoxelType;

/** A shape and what it is made of: the material at a spot of the frame it is drawn in, in blocks, or null for none of it there. */
interface Paint {

    VoxelType at(double x, double y, double z);

    /** This only where a shape says so. */
    default Paint in(Shape shape) {
        return (x, y, z) -> shape.has(x, y, z) ? at(x, y, z) : null;
    }

    /** Whether a spot is inside. */
    interface Shape {
        boolean has(double x, double y, double z);
    }

    static Paint of(VoxelType type) {
        return (x, y, z) -> type;
    }
}
