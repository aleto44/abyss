package com.example.abyss.world.mesh;

/**
 * CPU-side mesh for one chunk, built on a worker thread. Each vertex is two ints (8 bytes):
 * <pre>
 *   int 0: x | y &lt;&lt; 8 | z &lt;&lt; 16 | face &lt;&lt; 24     (local position 0..32, face 0..5)
 *   int 1: material | ao &lt;&lt; 8                       (block id, ambient occlusion 0..3)
 * </pre>
 * Four vertices per quad. Opaque quads come first, then transparent quads, in one array.
 */
public record ChunkMeshData(int[] vertices, int opaqueQuads, int transparentQuads) {

    public static final int INTS_PER_VERTEX = 2;
    public static final int BYTES_PER_VERTEX = INTS_PER_VERTEX * Integer.BYTES;
    public static final int INTS_PER_QUAD = 4 * INTS_PER_VERTEX;

    public static final ChunkMeshData EMPTY = new ChunkMeshData(new int[0], 0, 0);

    public boolean isEmpty() {
        return opaqueQuads == 0 && transparentQuads == 0;
    }

    public int totalQuads() {
        return opaqueQuads + transparentQuads;
    }

    public int byteSize() {
        return vertices.length * Integer.BYTES;
    }
}
