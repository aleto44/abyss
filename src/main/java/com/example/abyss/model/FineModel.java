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
public final class FineModel implements Cubes {

    /** Most cubes along an axis: positions must fit a vertex byte. */
    public static final int MAX_CUBES = 252;

    public final String name;
    public final int sizeX;
    public final int sizeY;
    public final int sizeZ;
    private final byte[] cubes;
    private volatile int[] mesh;

    private FineModel(String name, int sizeX, int sizeY, int sizeZ, byte[] cubes) {
        this.name = name;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.cubes = cubes;
    }

    /** Its quads ({@link ModelMesher}), worked out the first time they are asked for; any thread may. */
    public int[] mesh() {
        int[] m = mesh;
        if (m == null) {
            mesh = m = ModelMesher.mesh(this);
        }
        return m;
    }

    /** Material of cube (x, y, z), air outside the model. */
    @Override
    public int cube(int x, int y, int z) {
        if (x < 0 || y < 0 || z < 0 || x >= sizeX || y >= sizeY || z >= sizeZ) {
            return VoxelType.AIR.ordinal();
        }
        return cubes[(y * sizeZ + z) * sizeX + x] & 0xFF;
    }

    @Override
    public int sizeX() {
        return sizeX;
    }

    @Override
    public int sizeY() {
        return sizeY;
    }

    @Override
    public int sizeZ() {
        return sizeZ;
    }

    @Override
    public boolean visible(int cube) {
        return VoxelType.isVisible(cube);
    }

    @Override
    public boolean opaque(int cube) {
        return VoxelType.isOpaque(cube);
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

    /**
     * Starts a model {@code sizeX} by {@code sizeY} by {@code sizeZ} cubes, for building cube by
     * cube with {@link Builder#box}. For a model drawn at another size than quarter blocks.
     */
    public static Builder builderInCubes(String name, int sizeX, int sizeY, int sizeZ) {
        return new Builder(name, checked(sizeX), checked(sizeY), checked(sizeZ));
    }

    private static int checked(int cubes) {
        if (cubes < 1 || cubes > MAX_CUBES) {
            throw new IllegalArgumentException("a model is 1 to " + MAX_CUBES + " cubes along each axis: " + cubes);
        }
        return cubes;
    }

    /** Fills a model's cubes from shapes, in order: a later shape covers an earlier one. */
    public static final class Builder {
        private final String name;
        private final int sx;
        private final int sy;
        private final int sz;
        private final byte[] cubes;

        private Builder(String name, float width, float height, float depth) {
            this(name, cubes(width), cubes(height), cubes(depth));
        }

        private Builder(String name, int sx, int sy, int sz) {
            this.name = name;
            this.sx = sx;
            this.sy = sy;
            this.sz = sz;
            cubes = new byte[sx * sy * sz];
        }

        private static int cubes(float blocks) {
            int n = Math.round(blocks * FineBlocks.N);
            if (n < 1 || n > MAX_CUBES) {
                throw new IllegalArgumentException("a model is 0.25 to 63 blocks along each axis: " + blocks);
            }
            return n;
        }

        /**
         * Sets the cubes from (x0, y0, z0) up to but not including (x1, y1, z1), in cubes from
         * the model's corner, to {@code type}; any part outside the model is left out.
         */
        public Builder box(int x0, int y0, int z0, int x1, int y1, int z1, VoxelType type) {
            for (int y = Math.max(0, y0); y < Math.min(sy, y1); y++) {
                for (int z = Math.max(0, z0); z < Math.min(sz, z1); z++) {
                    for (int x = Math.max(0, x0); x < Math.min(sx, x1); x++) {
                        cubes[(y * sz + z) * sx + x] = type.id();
                    }
                }
            }
            return this;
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
