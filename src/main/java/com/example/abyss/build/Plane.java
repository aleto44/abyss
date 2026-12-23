package com.example.abyss.build;

/**
 * A flat sheet of quarter cubes at any angle: for each cell of a grid along two of the world's axes one cube along the third,
 * the one it is steepest to. Nothing gets through such a sheet from cube to cube. For anything but a floor the grid's second
 * way is up.
 *
 * @param axis  the third: 0 for x, 1 for y, 2 for z
 * @param at    where it is on that axis at the grid's zero, in cubes, and how much further with each cell along and up
 */
public record Plane(int axis, double at, double along, double up) {

    /** Through a point (in blocks), square to a direction. */
    static Plane through(double x, double y, double z, double nx, double ny, double nz) {
        double ax = Math.abs(nx);
        double ay = Math.abs(ny);
        double az = Math.abs(nz);
        int axis = ay >= ax && ay >= az ? 1 : ax >= az ? 0 : 2;
        double n = axis == 0 ? nx : axis == 1 ? ny : nz;
        double nb = axis == 0 ? nz : nx;
        double nc = axis == 1 ? nz : ny;
        double b = 4 * (axis == 0 ? z : x);
        double c = 4 * (axis == 1 ? z : y);
        double a = 4 * (axis == 0 ? x : axis == 1 ? y : z);
        double along = -nb / n;
        double up = -nc / n;
        return new Plane(axis, a - along * b - up * c, along, up);
    }

    /** The cube at a cell, on the third axis. */
    int a(int b, int c) {
        return (int) Math.floor(at + along * (b + 0.5) + up * (c + 0.5) + 1e-6);
    }

    /** The cube at a cell, so many cubes off the sheet. */
    long cube(int b, int c, int off) {
        return key(a(b, c) + off, b, c);
    }

    /** The cube so far along the third axis at a cell. */
    long key(int a, int b, int c) {
        return axis == 0 ? Cubes.key(a, c, b) : axis == 1 ? Cubes.key(b, a, c) : Cubes.key(b, c, a);
    }

    int bOf(long cube) {
        return axis == 0 ? Cubes.z(cube) : Cubes.x(cube);
    }

    int cOf(long cube) {
        return axis == 1 ? Cubes.z(cube) : Cubes.y(cube);
    }

    int aOf(long cube) {
        return axis == 0 ? Cubes.x(cube) : axis == 1 ? Cubes.y(cube) : Cubes.z(cube);
    }

    boolean floor() {
        return axis == 1;
    }

    /** How far along a look it is met, in blocks; not a number if it never is. */
    double meets(double x, double y, double z, double dx, double dy, double dz) {
        double a = 4 * (axis == 0 ? x : axis == 1 ? y : z);
        double b = 4 * (axis == 0 ? z : x);
        double c = 4 * (axis == 1 ? z : y);
        double da = 4 * (axis == 0 ? dx : axis == 1 ? dy : dz);
        double db = 4 * (axis == 0 ? dz : dx);
        double dc = 4 * (axis == 1 ? dz : dy);
        double fall = da - along * db - up * dc;
        double t = (at + along * b + up * c - a) / fall;
        return Math.abs(fall) < 0.2 || t < 0 ? Double.NaN : t;
    }

    /** How big a cell really is, in square blocks: a sheet that leans has more of it. */
    double area() {
        return Math.sqrt(1 + along * along + up * up) / 16;
    }
}
