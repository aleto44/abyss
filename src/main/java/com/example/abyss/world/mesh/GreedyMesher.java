package com.example.abyss.world.mesh;

import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Arrays;

/**
 * Builds a chunk mesh from the chunk and its 26 neighbours. Faces between a visible block
 * and a non-opaque neighbour are emitted, and coplanar faces with the same material and
 * the same ambient occlusion are merged into larger quads.
 * <p>
 * Not thread-safe: use one instance per worker thread.
 */
public final class GreedyMesher {

    private static final int S = Chunk.SIZE;
    private static final int P = S + 2;

    private final byte[] padded = new byte[P * P * P];
    private final int[] mask = new int[S * S];
    private final IntList opaque = new IntList(1 << 14);
    private final IntList transparent = new IntList(1 << 10);
    /** All four corners unoccluded (3 each). */
    private static final int FULL_LIGHT_AO = 0xFF;
    /** Distant-terrain mode: no ambient occlusion, and every solid block counts as opaque. */
    private boolean coarse;

    /**
     * @param neighbours the 27 chunks around and including the centre, indexed
     *                   {@code (dx + 1) + (dz + 1) * 3 + (dy + 1) * 9}; missing ones count as air
     */
    public ChunkMeshData mesh(Chunk[] neighbours) {
        coarse = false;
        Chunk center = neighbours[13];
        if (center.isEmpty()) {
            return ChunkMeshData.EMPTY;
        }
        if (isBuriedSolid(neighbours)) {
            return ChunkMeshData.EMPTY;
        }
        fillPadded(neighbours);
        opaque.clear();
        transparent.clear();
        meshRegion(0, 0, 0, S);
        int opaqueQuads = opaque.size / ChunkMeshData.INTS_PER_QUAD;
        int transparentQuads = transparent.size / ChunkMeshData.INTS_PER_QUAD;
        if (opaqueQuads + transparentQuads == 0) {
            return ChunkMeshData.EMPTY;
        }
        int[] out = new int[opaque.size + transparent.size];
        System.arraycopy(opaque.data, 0, out, 0, opaque.size);
        System.arraycopy(transparent.data, 0, out, opaque.size, transparent.size);
        return new ChunkMeshData(out, opaqueQuads, transparentQuads);
    }

    /**
     * The 34³ buffer {@link #meshOctants} reads: block ids with a one-voxel border, x fastest,
     * then z, then y. Fill it (for example from a coarse terrain sample), then mesh it.
     */
    public byte[] borderedBuffer() {
        return padded;
    }

    /**
     * Meshes {@link #borderedBuffer()} as eight independent 16³ octants, so a renderer can
     * draw any subset of them. Octant o covers x half {@code o & 1}, y half
     * {@code (o >> 1) & 1} and z half {@code (o >> 2) & 1}.
     * <p>
     * Coarse rules: no ambient occlusion (invisible at a distance, and without it about half
     * the quads on mountain slopes merge), and every solid block is treated as opaque, so
     * see-through blocks such as vines buried in rock emit no faces.
     */
    public SectionedMeshData meshOctants() {
        coarse = true;
        opaque.clear();
        transparent.clear();
        int half = S / 2;
        int[] opaqueStart = new int[9];
        int[] transparentStart = new int[9];
        for (int o = 0; o < 8; o++) {
            opaqueStart[o] = opaque.size / ChunkMeshData.INTS_PER_QUAD;
            transparentStart[o] = transparent.size / ChunkMeshData.INTS_PER_QUAD;
            meshRegion((o & 1) * half, ((o >> 1) & 1) * half, ((o >> 2) & 1) * half, half);
        }
        int opaqueQuads = opaque.size / ChunkMeshData.INTS_PER_QUAD;
        int transparentQuads = transparent.size / ChunkMeshData.INTS_PER_QUAD;
        opaqueStart[8] = opaqueQuads;
        transparentStart[8] = transparentQuads;
        if (opaqueQuads + transparentQuads == 0) {
            return SectionedMeshData.EMPTY;
        }
        int[] out = new int[opaque.size + transparent.size];
        System.arraycopy(opaque.data, 0, out, 0, opaque.size);
        System.arraycopy(transparent.data, 0, out, opaque.size, transparent.size);
        return new SectionedMeshData(out, opaqueStart, transparentStart);
    }

    private void meshRegion(int x0, int y0, int z0, int n) {
        int[] lo = {x0, y0, z0};
        for (int face = 0; face < 6; face++) {
            meshFace(face, lo, n);
        }
    }

    /** A uniform opaque chunk whose six neighbouring border planes are all opaque has no faces. */
    private static boolean isBuriedSolid(Chunk[] n) {
        Chunk center = n[13];
        if (!center.isUniform() || !VoxelType.isOpaque(center.uniformBlock())) {
            return false;
        }
        return isPlaneOpaque(n[14], 0, -1, -1) && isPlaneOpaque(n[12], S - 1, -1, -1)
                && isPlaneOpaque(n[22], -1, 0, -1) && isPlaneOpaque(n[4], -1, S - 1, -1)
                && isPlaneOpaque(n[16], -1, -1, 0) && isPlaneOpaque(n[10], -1, -1, S - 1);
    }

    /** Checks the plane where exactly one of x, y, z is fixed (the others are -1). */
    private static boolean isPlaneOpaque(Chunk chunk, int fx, int fy, int fz) {
        if (chunk == null) {
            return false;
        }
        if (chunk.isUniform()) {
            return VoxelType.isOpaque(chunk.uniformBlock());
        }
        for (int a = 0; a < S; a++) {
            for (int b = 0; b < S; b++) {
                int x = fx >= 0 ? fx : a;
                int y = fy >= 0 ? fy : (fx >= 0 ? a : b);
                int z = fz >= 0 ? fz : b;
                if (!VoxelType.isOpaque(chunk.get(x, y, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static int pidx(int x, int y, int z) {
        return ((y + 1) * P + (z + 1)) * P + (x + 1);
    }

    private void fillPadded(Chunk[] n) {
        for (int y = -1; y <= S; y++) {
            int dy = y < 0 ? -1 : (y >= S ? 1 : 0);
            int ly = y & Chunk.MASK;
            for (int z = -1; z <= S; z++) {
                int dz = z < 0 ? -1 : (z >= S ? 1 : 0);
                int lz = z & Chunk.MASK;
                int base = (dz + 1) * 3 + (dy + 1) * 9;
                int row = pidx(0, y, z);
                padded[row - 1] = blockOf(n[base], S - 1, ly, lz);
                copyRow(n[base + 1], ly, lz, row);
                padded[row + S] = blockOf(n[base + 2], 0, ly, lz);
            }
        }
    }

    private void copyRow(Chunk chunk, int ly, int lz, int dest) {
        if (chunk == null) {
            Arrays.fill(padded, dest, dest + S, VoxelType.AIR.id());
            return;
        }
        byte[] blocks = chunk.blocksOrNull();
        if (blocks == null) {
            Arrays.fill(padded, dest, dest + S, (byte) chunk.uniformBlock());
            return;
        }
        System.arraycopy(blocks, Chunk.index(0, ly, lz), padded, dest, S);
    }

    private static byte blockOf(Chunk chunk, int x, int y, int z) {
        if (chunk == null) {
            return VoxelType.AIR.id();
        }
        return (byte) chunk.get(x, y, z);
    }

    /**
     * Meshes all faces pointing one way. face = axis * 2 + (negative ? 1 : 0), matching
     * {@link com.example.abyss.world.chunk.ChunkConnectivity}.
     */
    private void meshFace(int face, int[] lo, int n) {
        int axis = face >> 1;
        int dir = (face & 1) == 0 ? 1 : -1;
        int uAxis = (axis + 1) % 3;
        int vAxis = (axis + 2) % 3;
        int axisStride = stride(axis);
        int uStride = stride(uAxis);
        int vStride = stride(vAxis);
        int neighbourOffset = dir * axisStride;
        int u0 = lo[uAxis];
        int v0 = lo[vAxis];

        int[] pos = new int[3];
        for (int slice = lo[axis]; slice < lo[axis] + n; slice++) {
            pos[axis] = slice;
            boolean any = false;
            for (int v = 0; v < n; v++) {
                pos[vAxis] = v0 + v;
                for (int u = 0; u < n; u++) {
                    pos[uAxis] = u0 + u;
                    int i = pidx(pos[0], pos[1], pos[2]);
                    int key = faceKey(i, i + neighbourOffset, uStride, vStride);
                    mask[u + v * n] = key;
                    any |= key != 0;
                }
            }
            if (any) {
                mergeSlice(face, axis, uAxis, vAxis, dir, slice, u0, v0, n);
            }
        }
    }

    private static int stride(int axis) {
        if (axis == 0) {
            return 1;
        }
        if (axis == 2) {
            return P;
        }
        return P * P;
    }

    /**
     * 0 when no face; otherwise (material + 1) | ao corners &lt;&lt; 8, with corners ordered
     * (u-,v-), (u+,v-), (u+,v+), (u-,v+) at 2 bits each.
     */
    private int faceKey(int i, int ni, int uStride, int vStride) {
        int block = padded[i] & 0xFF;
        if (!VoxelType.isVisible(block)) {
            return 0;
        }
        int neighbour = padded[ni] & 0xFF;
        if (coarse) {
            // At a distance every solid block hides what is behind it; only water and air
            // are see-through. Otherwise vine or crystal buried in rock would emit faces.
            if (VoxelType.isSolid(neighbour) || neighbour == block) {
                return 0;
            }
            return (block + 1) | (FULL_LIGHT_AO << 8);
        }
        if (VoxelType.isOpaque(neighbour)) {
            return 0;
        }
        boolean transparentBlock = !VoxelType.isOpaque(block);
        if (transparentBlock && neighbour == block) {
            return 0;
        }
        int ao0 = ao(ni, -uStride, -vStride);
        int ao1 = ao(ni, uStride, -vStride);
        int ao2 = ao(ni, uStride, vStride);
        int ao3 = ao(ni, -uStride, vStride);
        int aoBits = ao0 | (ao1 << 2) | (ao2 << 4) | (ao3 << 6);
        return (block + 1) | (aoBits << 8);
    }

    private int ao(int n, int du, int dv) {
        int side1 = VoxelType.isOpaque(padded[n + du]) ? 1 : 0;
        int side2 = VoxelType.isOpaque(padded[n + dv]) ? 1 : 0;
        if (side1 == 1 && side2 == 1) {
            return 0;
        }
        int corner = VoxelType.isOpaque(padded[n + du + dv]) ? 1 : 0;
        return 3 - side1 - side2 - corner;
    }

    private void mergeSlice(int face, int axis, int uAxis, int vAxis, int dir, int slice, int u0, int v0, int n) {
        int plane = dir > 0 ? slice + 1 : slice;
        for (int v = 0; v < n; v++) {
            int u = 0;
            while (u < n) {
                int key = mask[u + v * n];
                if (key == 0) {
                    u++;
                    continue;
                }
                int w = 1;
                while (u + w < n && mask[u + w + v * n] == key) {
                    w++;
                }
                int h = 1;
                while (v + h < n && rowMatches(key, u, w, v + h, n)) {
                    h++;
                }
                for (int dv = 0; dv < h; dv++) {
                    Arrays.fill(mask, u + (v + dv) * n, u + w + (v + dv) * n, 0);
                }
                emitQuad(key, face, axis, uAxis, vAxis, dir, plane, u0 + u, v0 + v, w, h);
                u += w;
            }
        }
    }

    private boolean rowMatches(int key, int u, int w, int v, int n) {
        int rowStart = u + v * n;
        for (int k = 0; k < w; k++) {
            if (mask[rowStart + k] != key) {
                return false;
            }
        }
        return true;
    }

    private void emitQuad(int key, int face, int axis, int uAxis, int vAxis, int dir,
                          int plane, int u, int v, int w, int h) {
        int material = (key & 0xFF) - 1;
        int aoBits = key >>> 8;
        int[] cornerU = {u, u + w, u + w, u};
        int[] cornerV = {v, v, v + h, v + h};
        int[] cornerAo = {aoBits & 3, (aoBits >> 2) & 3, (aoBits >> 4) & 3, (aoBits >> 6) & 3};

        // Corners 0..3 run counter-clockwise around +axis; negative faces go the other way.
        int[] order = dir > 0 ? new int[]{0, 1, 2, 3} : new int[]{0, 3, 2, 1};
        // Split the quad along the brighter diagonal so AO interpolates evenly.
        boolean flip = cornerAo[0] + cornerAo[2] < cornerAo[1] + cornerAo[3];
        int startAt = flip ? 1 : 0;

        boolean drawnOpaque = coarse ? VoxelType.isSolid(material) : VoxelType.isOpaque(material);
        IntList out = drawnOpaque ? opaque : transparent;
        int[] p = new int[3];
        for (int k = 0; k < 4; k++) {
            int c = order[(k + startAt) & 3];
            p[axis] = plane;
            p[uAxis] = cornerU[c];
            p[vAxis] = cornerV[c];
            out.add(p[0] | (p[1] << 8) | (p[2] << 16) | (face << 24));
            out.add(material | (cornerAo[c] << 8));
        }
    }

    /** Minimal growable int array. */
    private static final class IntList {
        int[] data;
        int size;

        IntList(int capacity) {
            data = new int[capacity];
        }

        void clear() {
            size = 0;
        }

        void add(int value) {
            if (size == data.length) {
                data = Arrays.copyOf(data, data.length * 2);
            }
            data[size++] = value;
        }
    }
}
