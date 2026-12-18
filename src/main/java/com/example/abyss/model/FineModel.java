package com.example.abyss.model;

import com.example.abyss.world.gen.FineShapes;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;

/**
 * A shape built from quarter-block cubes, the size of a fine block's, that is not part of the
 * world: a creature, a thing that moves. It is meshed once ({@link ModelMesher}) and drawn
 * anywhere, turned about its foot ({@code render.ModelRenderer}), with the world's materials,
 * patterns and light.
 * <p>
 * Cubes are indexed x fastest, then z, then y; air is empty. The model's origin, where it
 * stands, is the middle of its bottom: cube coordinates ({@link #sizeX} / 2, 0, {@link #sizeZ} / 2).
 * Up to 63 blocks along each axis (252 cubes).
 */
public final class FineModel {

    /** Most cubes along an axis: positions must fit a vertex byte. */
    public static final int MAX_CUBES = 252;

    public final String name;
    public final int sizeX;
    public final int sizeY;
    public final int sizeZ;
    private final byte[] cubes;

    private FineModel(String name, int sizeX, int sizeY, int sizeZ, byte[] cubes) {
        this.name = name;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.cubes = cubes;
    }

    /** Material of cube (x, y, z), air outside the model. */
    public int cube(int x, int y, int z) {
        if (x < 0 || y < 0 || z < 0 || x >= sizeX || y >= sizeY || z >= sizeZ) {
            return VoxelType.AIR.ordinal();
        }
        return cubes[(y * sizeZ + z) * sizeX + x] & 0xFF;
    }

    /** Cubes that aren't air. */
    public int filled() {
        int n = 0;
        for (byte c : cubes) {
            n += c != VoxelType.AIR.id() ? 1 : 0;
        }
        return n;
    }

    /**
     * Starts a model {@code width} by {@code height} by {@code depth} blocks (x, y, z). Shapes
     * are given in blocks from its origin: x and z from the middle, y up from the bottom.
     */
    public static Builder builder(String name, float width, float height, float depth) {
        return new Builder(name, width, height, depth);
    }

    /** Fills a model's cubes from shapes, in order: a later shape covers an earlier one. */
    public static final class Builder {
        private final String name;
        private final int sx;
        private final int sy;
        private final int sz;
        private final byte[] cubes;

        private Builder(String name, float width, float height, float depth) {
            this.name = name;
            sx = cubes(width);
            sy = cubes(height);
            sz = cubes(depth);
            cubes = new byte[sx * sy * sz];
        }

        private static int cubes(float blocks) {
            int n = Math.round(blocks * FineBlocks.N);
            if (n < 1 || n > MAX_CUBES) {
                throw new IllegalArgumentException("a model is 0.25 to 63 blocks along each axis: " + blocks);
            }
            return n;
        }

        /** Sets every cube whose centre is inside {@code shape} to {@code type}. */
        public Builder fill(FineShapes.Sdf shape, VoxelType type) {
            return fill(shape, type, false);
        }

        /** As {@link #fill(FineShapes.Sdf, VoxelType)}, only over air when {@code overAirOnly}. */
        public Builder fill(FineShapes.Sdf shape, VoxelType type, boolean overAirOnly) {
            byte id = type.id();
            for (int y = 0; y < sy; y++) {
                float py = (y + 0.5f) * FineBlocks.CUBE;
                for (int z = 0; z < sz; z++) {
                    float pz = (z + 0.5f - sz * 0.5f) * FineBlocks.CUBE;
                    for (int x = 0; x < sx; x++) {
                        float px = (x + 0.5f - sx * 0.5f) * FineBlocks.CUBE;
                        int i = (y * sz + z) * sx + x;
                        if (overAirOnly && cubes[i] != VoxelType.AIR.id()) {
                            continue;
                        }
                        if (shape.at(px, py, pz) < 0f) {
                            cubes[i] = id;
                        }
                    }
                }
            }
            return this;
        }

        /** Sets one cube by its position in blocks from the origin. */
        public Builder cube(float x, float y, float z, VoxelType type) {
            int cx = (int) Math.floor(x * FineBlocks.N + sx * 0.5f);
            int cy = (int) Math.floor(y * FineBlocks.N);
            int cz = (int) Math.floor(z * FineBlocks.N + sz * 0.5f);
            if (cx >= 0 && cy >= 0 && cz >= 0 && cx < sx && cy < sy && cz < sz) {
                cubes[(cy * sz + cz) * sx + cx] = type.id();
            }
            return this;
        }

        public FineModel build() {
            return new FineModel(name, sx, sy, sz, cubes.clone());
        }
    }
}
