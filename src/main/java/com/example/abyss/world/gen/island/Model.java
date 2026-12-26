package com.example.abyss.world.gen.island;

import com.example.abyss.world.voxel.VoxelType;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A building in cubes a quarter block wide, as it stands on its plot: x along the front, z from the
 * front (0) back, y up from the floor (0). It may reach {@link #MARGIN} cubes past the plot, for eaves
 * and signs, and {@link #DOWN} below the floor, the first four of them the floor itself.
 * <p>
 * A cube is a material, {@link VoxelType#AIR} where the building is hollow (which clears whatever
 * was there), or {@link #NONE} where it leaves the world alone. Read-only once {@link #finish}ed.
 */
final class Model implements Serializable {

    static final int MARGIN = 8;
    static final int DOWN = 4;
    static final byte NONE = 127;
    /** Set on a cube of the finished model that can be seen from outside. */
    private static final int OUTER = 64;

    /** Paints a shape: the material of a cube, or null to leave it as it is. */
    interface Paint {
        VoxelType at(int x, int y, int z);
    }

    /** Furniture with something in it or on it: its first cube and its last. */
    record Stored(Buildings.Store what, int x0, int y0, int z0, int x1, int y1, int z1) implements Serializable {
    }

    /** A flame: what sort, the first and last cube of what glows, and where its light comes from, in cubes. */
    record Burning(Buildings.Flame what, int x0, int y0, int z0, int x1, int y1, int z1, float x, float y, float z) implements Serializable {
    }

    final List<Stored> stored = new ArrayList<>();
    final List<Burning> flames = new ArrayList<>();
    /** The first cube of each bed, with its top: three wide and seven long behind it, and whoever lies in it has their head at the far end. */
    final List<int[]> beds = new ArrayList<>();
    /** Where a door hangs: the middle of its opening along the wall, and the wall's outer side, in cubes; how high its foot is; and 1 if it is locked ({@link TownMap.Door}). */
    final List<int[]> doors = new ArrayList<>();
    /** Where one can sit: the middle of a stool or of a place on a bench, in cubes. */
    final List<float[]> seats = new ArrayList<>();

    /** The plot, in cubes. */
    final int width;
    final int depth;
    int height;

    private final int sizeX;
    private final int sizeZ;
    private int sizeY;
    private byte[] cubes;
    /** Per block: its one material, {@link #NONE}, or -1 where its cubes differ. */
    private byte[] whole;

    Model(int widthBlocks, int depthBlocks, int heightBlocks) {
        width = widthBlocks * 4;
        depth = depthBlocks * 4;
        height = heightBlocks * 4;
        sizeX = width + 2 * MARGIN;
        sizeZ = depth + 2 * MARGIN;
        sizeY = height + DOWN;
        cubes = new byte[sizeX * sizeZ * sizeY];
        Arrays.fill(cubes, NONE);
    }

    private int index(int x, int y, int z) {
        int a = x + MARGIN;
        int b = z + MARGIN;
        int c = y + DOWN;
        return a < 0 || b < 0 || c < 0 || a >= sizeX || b >= sizeZ || c >= sizeY ? -1 : (c * sizeZ + b) * sizeX + a;
    }

    // ------------------------------------------------------------------ drawing

    void store(Buildings.Store what, int x0, int y0, int z0, int x1, int y1, int z1) {
        stored.add(new Stored(what, x0, y0, z0, x1, y1, z1));
    }

    /** What of it glows, once somebody has lit it. */
    void burn(Buildings.Flame what, int x0, int y0, int z0, int x1, int y1, int z1) {
        flames.add(new Burning(what, x0, y0, z0, x1, y1, z1, (x0 + x1 + 1) / 2f, (y0 + y1 + 1) / 2f, (z0 + z1 + 1) / 2f));
    }

    void set(int x, int y, int z, VoxelType type) {
        int i = index(x, y, z);
        if (i >= 0 && type != null) {
            cubes[i] = type.id();
        }
    }

    boolean empty(int x, int y, int z) {
        int i = index(x, y, z);
        return i < 0 || cubes[i] == NONE || cubes[i] == VoxelType.AIR.id();
    }

    /** All cubes from the first corner to the second, both included. */
    void box(int x0, int y0, int z0, int x1, int y1, int z1, VoxelType type) {
        box(x0, y0, z0, x1, y1, z1, (x, y, z) -> type);
    }

    void box(int x0, int y0, int z0, int x1, int y1, int z1, Paint paint) {
        for (int y = y0; y <= y1; y++) {
            for (int z = z0; z <= z1; z++) {
                for (int x = x0; x <= x1; x++) {
                    set(x, y, z, paint.at(x, y, z));
                }
            }
        }
    }

    /** A room: air inside, walls {@code thick} cubes thick, no floor and no ceiling. */
    void walls(int x0, int y0, int z0, int x1, int y1, int z1, int thick, Paint wall) {
        box(x0, y0, z0, x1, y1, z1, (x, y, z) -> x < x0 + thick || x > x1 - thick || z < z0 + thick || z > z1 - thick
                ? wall.at(x, y, z) : VoxelType.AIR);
    }

    /** An upright cylinder about the middle (cx, cz), hollow if {@code thick} is above 0. */
    void round(float cx, float cz, float radius, int y0, int y1, float thick, Paint paint) {
        int r = (int) Math.ceil(radius);
        box((int) cx - r, y0, (int) cz - r, (int) cx + r, y1, (int) cz + r, (x, y, z) -> {
            double d = Math.hypot(x - cx, z - cz);
            return d > radius ? null : thick > 0 && d <= radius - thick ? VoxelType.AIR : paint.at(x, y, z);
        });
    }

    /** A straight beam between two points. */
    void beam(float x0, float y0, float z0, float x1, float y1, float z1, float radius, VoxelType type) {
        int r = (int) Math.ceil(radius);
        float l2 = Math.max(0.01f, (x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0));
        box((int) Math.min(x0, x1) - r, (int) Math.min(y0, y1) - r, (int) Math.min(z0, z1) - r,
                (int) Math.max(x0, x1) + r, (int) Math.max(y0, y1) + r, (int) Math.max(z0, z1) + r, (x, y, z) -> {
                    float t = Math.clamp(((x - x0) * (x1 - x0) + (y - y0) * (y1 - y0) + (z - z0) * (z1 - z0)) / l2, 0f, 1f);
                    float dx = x - x0 - t * (x1 - x0);
                    float dy = y - y0 - t * (y1 - y0);
                    float dz = z - z0 - t * (z1 - z0);
                    return dx * dx + dy * dy + dz * dz <= radius * radius ? type : null;
                });
    }

    /** Whether it is a roof on posts, which one looks up into: from afar it isn't filled, as a house is. */
    boolean hollow;

    /**
     * A gable roof over a box, its eaves at {@code y} above the box's edge, with air under it.
     *
     * @param alongX whether the ridge runs along x
     * @param pitch  cubes up per cube in
     * @param over   how far the eaves reach past the box
     * @param gable  the wall under the two ends, or null to leave them open
     * @return the ridge's height
     */
    int gable(int x0, int z0, int x1, int z1, int y, boolean alongX, float pitch, int over, Paint skin, Paint gable) {
        float half = (alongX ? z1 - z0 : x1 - x0) / 2f;
        float mid = alongX ? (z0 + z1) / 2f : (x0 + x1) / 2f;
        int thick = Math.max(2, Math.round(1.6f * (float) Math.sqrt(1 + pitch * pitch)));
        int ridge = y + Math.round(half * pitch);
        box(x0 - over, y - Math.round(over * pitch), z0 - over, x1 + over, ridge + 1, z1 + over, (x, yy, z) -> {
            float in = half - Math.abs((alongX ? z : x) - mid);
            int top = y + Math.round(in * pitch);
            if (yy > top) {
                return null;
            }
            if (yy > top - thick) {
                return skin.at(x, yy, z);
            }
            if (yy <= y - 1 || in < 0) {
                return null;
            }
            int end = alongX ? Math.min(x - x0, x1 - x) : Math.min(z - z0, z1 - z);
            return end < 0 ? null : end < 2 ? (gable == null ? null : gable.at(x, yy, z)) : VoxelType.AIR;
        });
        return ridge;
    }

    // ------------------------------------------------------------------ reading

    /** Ends the drawing: marks what shows from outside, and works out which blocks are all one thing. */
    Model finish() {
        int top = 0;
        for (int i = cubes.length - 1; i >= 0; i--) {
            if (cubes[i] != NONE) {
                top = i / (sizeX * sizeZ) + 1;
                break;
            }
        }
        sizeY = Math.min(sizeY, (top + 3) / 4 * 4);
        height = sizeY - DOWN;
        cubes = Arrays.copyOf(cubes, sizeX * sizeZ * sizeY);
        int layer = sizeX * sizeZ;
        for (int y = 0, i = 0; y < sizeY; y++) {
            for (int z = 0; z < sizeZ; z++) {
                for (int x = 0; x < sizeX; x++, i++) {
                    if (cubes[i] == NONE || cubes[i] == VoxelType.AIR.id()) {
                        continue;
                    }
                    if (x == 0 || x == sizeX - 1 || z == 0 || z == sizeZ - 1 || y == sizeY - 1
                            || cubes[i - 1] == NONE || cubes[i + 1] == NONE || cubes[i - sizeX] == NONE
                            || cubes[i + sizeX] == NONE || cubes[i + layer] == NONE) {
                        cubes[i] |= OUTER;
                    }
                }
            }
        }
        whole = new byte[sizeX / 4 * (sizeZ / 4) * (sizeY / 4)];
        for (int i = 0; i < whole.length; i++) {
            int bx = i % (sizeX / 4) * 4 - MARGIN;
            int bz = i / (sizeX / 4) % (sizeZ / 4) * 4 - MARGIN;
            int by = i / (sizeX / 4 * (sizeZ / 4)) * 4 - DOWN;
            byte first = at(bx, by, bz);
            for (int k = 1; k < 64 && whole[i] == 0; k++) {
                if (at(bx + (k & 3), by + (k >> 4), bz + (k >> 2 & 3)) != first) {
                    whole[i] = -1;
                }
            }
            whole[i] = whole[i] == -1 ? -1 : first;
        }
        return this;
    }

    /** The cube at a place: a material, or {@link #NONE}. */
    byte at(int x, int y, int z) {
        int i = index(x, y, z);
        return i < 0 || cubes[i] == NONE ? NONE : (byte) (cubes[i] & ~OUTER);
    }

    /** Whether a cube that is there shows from outside. */
    boolean outer(int x, int y, int z) {
        int i = index(x, y, z);
        return i >= 0 && cubes[i] != NONE && (cubes[i] & OUTER) != 0;
    }

    /** The block whose lowest cube is (x, y, z), all multiples of 4: its material, {@link #NONE}, or -1 if its cubes differ. */
    byte block(int x, int y, int z) {
        int a = (x + MARGIN) / 4;
        int b = (z + MARGIN) / 4;
        int c = (y + DOWN) / 4;
        if (x < -MARGIN || z < -MARGIN || y < -DOWN || a >= sizeX / 4 || b >= sizeZ / 4 || c >= sizeY / 4) {
            return NONE;
        }
        return whole[(c * (sizeZ / 4) + b) * (sizeX / 4) + a];
    }
}
