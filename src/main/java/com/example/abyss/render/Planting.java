package com.example.abyss.render;

/** Takes small plants ({@link com.example.abyss.world.mesh.Plants}) that grow on something that moves, for one frame. */
public interface Planting {

    /** A plant with its foot at (x, y, z) in the world. */
    void plant(double x, double y, double z, int kind, int dark, int seed);
}
