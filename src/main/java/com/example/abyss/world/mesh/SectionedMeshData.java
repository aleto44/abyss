package com.example.abyss.world.mesh;

/**
 * A mesh split into eight sections (the octants of a distant-terrain chunk), in the same
 * vertex format as {@link ChunkMeshData}. All opaque quads come first, section by section,
 * then all transparent quads. Section s spans quads {@code opaqueStart[s]} to
 * {@code opaqueStart[s + 1]} of the opaque part, and likewise for the transparent part.
 */
public record SectionedMeshData(int[] vertices, int[] opaqueStart, int[] transparentStart) {

    public static final SectionedMeshData EMPTY = new SectionedMeshData(new int[0], new int[9], new int[9]);

    public int opaqueQuads() {
        return opaqueStart[8];
    }

    public int transparentQuads() {
        return transparentStart[8];
    }

    public boolean isEmpty() {
        return opaqueQuads() + transparentQuads() == 0;
    }

    public int byteSize() {
        return vertices.length * Integer.BYTES;
    }
}
