package com.example.abyss.world.mesh;

/**
 * A mesh split into eight sections (the octants of a distant-terrain chunk), in the same
 * vertex format as {@link ChunkMeshData}. All opaque quads come first, section by section,
 * then the border of each side of the chunk (see {@code GreedyMesher}), then all transparent
 * quads. Section s spans quads {@code opaqueStart[s]} to {@code opaqueStart[s + 1]} of the
 * opaque part, and likewise for the transparent part. Side d's border spans
 * {@code borderStart[d]} to {@code borderStart[d + 1]}, with {@code borderStart[0] ==
 * opaqueStart[8]}; transparent quads start after {@code borderStart[6]}. Last come the quads of voxels
 * made of smaller cubes (nets), section by section by {@code fineStart}, their positions in
 * quarters of a voxel.
 */
public record SectionedMeshData(int[] vertices, int[] opaqueStart, int[] borderStart, int[] transparentStart,
                                int[] fineStart) {

    public static final SectionedMeshData EMPTY =
            new SectionedMeshData(new int[0], new int[9], new int[7], new int[9], new int[9]);

    /** All opaque quads, borders included. */
    public int opaqueQuads() {
        return borderStart[6];
    }

    public int transparentQuads() {
        return transparentStart[8];
    }

    /** Where the fine quads begin. */
    public int fineBase() {
        return opaqueQuads() + transparentQuads();
    }

    public int fineQuads() {
        return fineStart[8];
    }

    public boolean isEmpty() {
        return opaqueQuads() + transparentQuads() + fineQuads() == 0;
    }

    public int byteSize() {
        return vertices.length * Integer.BYTES;
    }
}
