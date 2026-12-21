package com.example.abyss.world.mesh;

/**
 * CPU-side mesh for one chunk, built on a worker thread. Each vertex is two ints (8 bytes):
 * <pre>
 *   int 0: x | y &lt;&lt; 8 | z &lt;&lt; 16 | face &lt;&lt; 24     (local position 0..32, face 0..5)
 *   int 1: material | ao &lt;&lt; 8 | dark &lt;&lt; 16 | lift &lt;&lt; 24
 *                                                 (block id, ambient occlusion 0..3,
 *                                                  darkness 0..252 from how closed in the
 *                                                  corner is, 0 for fully lit; lift, a signed
 *                                                  byte, moves the vertex up in quarter blocks:
 *                                                  the corners of sloping water surfaces)
 * </pre>
 * Four vertices per quad. Opaque quads come first, then the border of each side (see
 * {@code GreedyMesher}; side d spans quads {@code borderStart[d]} to {@code borderStart[d + 1]},
 * and {@code borderStart[0] == opaqueQuads}), then transparent quads, then the quads of the
 * chunk's fine blocks ({@code fineQuads}), in one array. Fine quads count positions in quarter
 * blocks (0..128) and are drawn with the opaque ones.
 * <p>
 * {@code plants} lists the small plants growing on the chunk's blocks ({@link Plants}).
 */
public record ChunkMeshData(int[] vertices, int opaqueQuads, int[] borderStart, int transparentQuads, int fineQuads,
                            int[] plants) {

    public static final int INTS_PER_VERTEX = 2;
    public static final int BYTES_PER_VERTEX = INTS_PER_VERTEX * Integer.BYTES;
    public static final int INTS_PER_QUAD = 4 * INTS_PER_VERTEX;

    public static final ChunkMeshData EMPTY = new ChunkMeshData(new int[0], 0, new int[7], 0, 0, new int[0]);

    public boolean isEmpty() {
        return borderStart[6] == 0 && transparentQuads == 0 && fineQuads == 0;
    }

    public int totalQuads() {
        return borderStart[6] + transparentQuads + fineQuads;
    }

    /** Where the fine quads start. */
    public int fineStart() {
        return borderStart[6] + transparentQuads;
    }

    /** Opaque quads including borders: where the transparent quads start. */
    public int allOpaqueQuads() {
        return borderStart[6];
    }

    public int byteSize() {
        return vertices.length * Integer.BYTES;
    }
}
