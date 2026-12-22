package com.example.abyss.model;

/** A box of cubes {@link ModelMesher} can build a mesh of; outside it there is nothing. */
public interface Cubes {
    int sizeX();

    int sizeY();

    int sizeZ();

    int cube(int x, int y, int z);

    boolean visible(int cube);

    /** Whether it hides the faces behind it and shades the corners beside it. */
    boolean opaque(int cube);
}
