package com.example.abyss.world.mesh;

import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.gen.ShaftLight;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Arrays;

/**
 * Builds a chunk mesh from the chunk and its 26 neighbours. Faces between a visible block
 * and a non-opaque neighbour are emitted, and coplanar faces with the same material, ambient
 * occlusion and openness are merged into larger quads.
 * <p>
 * <b>Openness.</b> Each corner of a near chunk's face also gets how open the space in front of
 * it is ({@link Openness}, averaged over the same four blocks as ambient occlusion), turned
 * into light 0..1 ({@link #opennessLight}) and stored as one of {@value #DARK_LEVELS} levels of
 * darkness, so caves darken as they go in and closed pockets are dark. Distant terrain, border
 * faces and chunks no light can reach ({@link ShaftLight#reaches}) are fully open.
 * <p>
 * <b>Borders.</b> Given the next coarser level of detail around the chunk
 * ({@link #setCoarser}), the mesh also gets, for each of its six sides, the faces needed where
 * that side meets the coarser level: a <em>lid</em> where the chunk has rock and the coarser
 * level open space (the rock's face, which the chunk's own neighbour data would hide), and a
 * <em>cap</em> where the chunk has open space and the coarser level rock (the coarser rock's
 * face, looking into the chunk). They come after the other opaque quads, side by side, and the
 * renderer draws a side's border only when the coarser level is what is drawn beyond it. The
 * levels disagree in detail (distant terrain leaves small caves out, and its surfaces sit up
 * to a coarse voxel off); without borders you could look out of a cave or past a step into
 * rock that has no faces and see straight through it.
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
    /** Levels of darkness a corner's openness is stored as: 0 is fully lit. */
    static final int DARK_LEVELS = 8;
    /** Openness at and above which a spot is fully lit: a little under a flat wall's. */
    static final float OPEN_ENOUGH = 0.25f;
    /** The vertex byte for one level of darkness (the top level is 252). */
    static final int DARK_STEP = 36;
    private final Openness openness = new Openness();
    /** Whether the chunk being meshed works out openness: only where some light can fall. */
    private boolean withOpenness;
    /** How far a block change can change the light of faces around it. */
    public static final int LIGHT_REACH = Openness.REACH + 1;
    /** Distant-terrain mode: no ambient occlusion, and every solid block counts as opaque. */
    private boolean coarse;
    /** Set while border faces are merged, which always go with the opaque quads. */
    private boolean emittingBorder;
    /** The next coarser level around the chunk, or null for no borders. */
    private byte[] coarser;
    private static final int C = 18;

    /**
     * Sets the next coarser level around the next chunk meshed: 18³ block ids (x fastest, then
     * z, then y), each voxel two of the chunk's own wide, starting one voxel below the chunk's
     * origin, as {@code ProceduralGenerator.sampleCoarser} gives them. Used by the next
     * {@link #mesh} or {@link #meshOctants} call only.
     */
    public void setCoarser(byte[] coarser) {
        this.coarser = coarser;
    }

    /**
     * @param neighbours the 27 chunks around and including the centre, indexed
     *                   {@code (dx + 1) + (dz + 1) * 3 + (dy + 1) * 9}; missing ones count as air
     */
    public ChunkMeshData mesh(Chunk[] neighbours) {
        coarse = false;
        Chunk center = neighbours[13];
        if (center.isEmpty() && coarser == null) {
            return ChunkMeshData.EMPTY;
        }
        // An all-air chunk has no faces of its own, but may need caps (a cave meeting rock
        // that distant terrain fills in); an all-rock one may need lids.
        boolean faceless = center.isEmpty() || isBuriedSolid(neighbours);
        fillPadded(neighbours);
        openness.reset(neighbours);
        withOpenness = lit(center.pos());
        opaque.clear();
        transparent.clear();
        if (!faceless) {
            meshRegion(new int[]{0, 0, 0}, S);
        }
        int[] borderStart = meshBorders();
        int transparentQuads = transparent.size / ChunkMeshData.INTS_PER_QUAD;
        if (borderStart[6] + transparentQuads == 0) {
            return ChunkMeshData.EMPTY;
        }
        int[] out = new int[opaque.size + transparent.size];
        System.arraycopy(opaque.data, 0, out, 0, opaque.size);
        System.arraycopy(transparent.data, 0, out, opaque.size, transparent.size);
        return new ChunkMeshData(out, borderStart[0], borderStart, transparentQuads);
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
            meshRegion(new int[]{(o & 1) * half, ((o >> 1) & 1) * half, ((o >> 2) & 1) * half}, half);
        }
        opaqueStart[8] = opaque.size / ChunkMeshData.INTS_PER_QUAD;
        int[] borderStart = meshBorders();
        int transparentQuads = transparent.size / ChunkMeshData.INTS_PER_QUAD;
        transparentStart[8] = transparentQuads;
        if (borderStart[6] + transparentQuads == 0) {
            return SectionedMeshData.EMPTY;
        }
        int[] out = new int[opaque.size + transparent.size];
        System.arraycopy(opaque.data, 0, out, 0, opaque.size);
        System.arraycopy(transparent.data, 0, out, opaque.size, transparent.size);
        return new SectionedMeshData(out, opaqueStart, borderStart, transparentStart);
    }

    private void meshRegion(int[] lo, int n) {
        for (int face = 0; face < 6; face++) {
            meshFace(face, lo, n);
        }
    }

    /**
     * Appends the border of each side (face order) to the opaque quads.
     *
     * @return 7 quad offsets: side d's border spans {@code [start[d], start[d + 1])}, and
     *         {@code start[0]} is where borders begin (the end of the other opaque quads)
     */
    private int[] meshBorders() {
        int[] start = new int[7];
        start[0] = opaque.size / ChunkMeshData.INTS_PER_QUAD;
        for (int face = 0; face < 6; face++) {
            if (coarser != null) {
                meshBorder(face);
            }
            start[face + 1] = opaque.size / ChunkMeshData.INTS_PER_QUAD;
        }
        coarser = null;
        return start;
    }

    private boolean isOwnSolid(int block) {
        return coarse ? VoxelType.isSolid(block) : VoxelType.isOpaque(block);
    }

    /** Index into {@link #coarser} of the coarse voxel holding own voxel (x, y, z), -1..32. */
    private static int coarserIndex(int x, int y, int z) {
        int cx = Math.floorDiv(x, 2) + 1;
        int cy = Math.floorDiv(y, 2) + 1;
        int cz = Math.floorDiv(z, 2) + 1;
        return (cy * C + cz) * C + cx;
    }

    /** Lids and caps on one side of the chunk; see the class comment. */
    private void meshBorder(int face) {
        int axis = face >> 1;
        int dir = (face & 1) == 0 ? 1 : -1;
        int uAxis = (axis + 1) % 3;
        int vAxis = (axis + 2) % 3;
        int edge = dir > 0 ? S - 1 : 0;
        int beyond = edge + dir;
        int neighbourOffset = dir * stride(axis);
        int[] pos = new int[3];
        int[] out = new int[3];
        int[] caps = new int[S * S];
        boolean anyLid = false;
        boolean anyCap = false;
        for (int v = 0; v < S; v++) {
            for (int u = 0; u < S; u++) {
                pos[axis] = edge;
                pos[uAxis] = u;
                pos[vAxis] = v;
                out[axis] = beyond;
                out[uAxis] = u;
                out[vAxis] = v;
                int i = pidx(pos[0], pos[1], pos[2]);
                int block = padded[i] & 0xFF;
                int coarse = coarser[coarserIndex(out[0], out[1], out[2])] & 0xFF;
                boolean coarseSolid = VoxelType.isSolid(coarse);
                int lid = 0;
                int cap = 0;
                if (isOwnSolid(block)) {
                    if (!coarseSolid && isOwnSolid(padded[i + neighbourOffset] & 0xFF)) {
                        lid = (block + 1) | (FULL_LIGHT_AO << 8);
                    }
                } else if (coarseSolid) {
                    cap = (coarse + 1) | (FULL_LIGHT_AO << 8);
                }
                mask[u + v * S] = lid;
                caps[u + v * S] = cap;
                anyLid |= lid != 0;
                anyCap |= cap != 0;
            }
        }
        emittingBorder = true;
        if (anyLid) {
            mergeSlice(face, axis, uAxis, vAxis, dir, edge, 0, 0, S);
        }
        if (anyCap) {
            System.arraycopy(caps, 0, mask, 0, caps.length);
            mergeSlice(face ^ 1, axis, uAxis, vAxis, -dir, beyond, 0, 0, S);
        }
        emittingBorder = false;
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
     * 0 when no face; otherwise (material + 1) | ao corners &lt;&lt; 8 | darkness corners &lt;&lt; 16,
     * with corners ordered (u-,v-), (u+,v-), (u+,v+), (u-,v+), at 2 bits each for ambient
     * occlusion and 3 for darkness.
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
            if (VoxelType.isSolid(neighbour) || neighbour == block
                    || VoxelType.isWater(block) && VoxelType.isWater(neighbour)) {
                return 0;
            }
            return (block + 1) | (FULL_LIGHT_AO << 8);
        }
        if (VoxelType.isOpaque(neighbour)) {
            return 0;
        }
        boolean transparentBlock = !VoxelType.isOpaque(block);
        if (transparentBlock && (neighbour == block || VoxelType.isWater(block) && VoxelType.isWater(neighbour))) {
            return 0;
        }
        int ao0 = ao(ni, -uStride, -vStride);
        int ao1 = ao(ni, uStride, -vStride);
        int ao2 = ao(ni, uStride, vStride);
        int ao3 = ao(ni, -uStride, vStride);
        int aoBits = ao0 | (ao1 << 2) | (ao2 << 4) | (ao3 << 6);
        if (!withOpenness) {
            return (block + 1) | (aoBits << 8);
        }
        int dark0 = dark(ni, -uStride, -vStride);
        int dark1 = dark(ni, uStride, -vStride);
        int dark2 = dark(ni, uStride, vStride);
        int dark3 = dark(ni, -uStride, vStride);
        int darkBits = dark0 | (dark1 << 3) | (dark2 << 6) | (dark3 << 9);
        return (block + 1) | (aoBits << 8) | (darkBits << 16);
    }

    /** Whether light can fall anywhere within reach of the chunk at {@code pos}. */
    private static boolean lit(long pos) {
        int x = ChunkPos.x(pos) * S;
        int y = ChunkPos.y(pos) * S;
        int z = ChunkPos.z(pos) * S;
        int m = LIGHT_REACH;
        return ShaftLight.reaches(x - m, y - m, z - m, x + S + m, y + S + m, z + S + m);
    }

    /** Darkness level of a face corner: openness averaged over the open blocks around it. */
    private int dark(int n, int du, int dv) {
        float sum = openness.at(n, OPEN_ENOUGH);
        int count = 1;
        if (!VoxelType.isOpaque(padded[n + du])) {
            sum += openness.at(n + du, OPEN_ENOUGH);
            count++;
        }
        if (!VoxelType.isOpaque(padded[n + dv])) {
            sum += openness.at(n + dv, OPEN_ENOUGH);
            count++;
        }
        if (count > 1 && !VoxelType.isOpaque(padded[n + du + dv])) {
            sum += openness.at(n + du + dv, OPEN_ENOUGH);
            count++;
        }
        float light = opennessLight(sum / count);
        return DARK_LEVELS - 1 - Math.round(light * (DARK_LEVELS - 1));
    }

    /** Light 0..1 for an openness: none in a closed pocket, full from {@link #OPEN_ENOUGH} up. */
    static float opennessLight(float openness) {
        float t = Math.min(1f, Math.max(0f, openness / OPEN_ENOUGH));
        return t * t * (3f - 2f * t);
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
        int aoBits = (key >>> 8) & 0xFF;
        int darkBits = key >>> 16;
        int[] cornerU = {u, u + w, u + w, u};
        int[] cornerV = {v, v, v + h, v + h};
        int[] cornerAo = {aoBits & 3, (aoBits >> 2) & 3, (aoBits >> 4) & 3, (aoBits >> 6) & 3};
        int[] cornerDark = {darkBits & 7, (darkBits >> 3) & 7, (darkBits >> 6) & 7, (darkBits >> 9) & 7};

        // Corners 0..3 run counter-clockwise around +axis; negative faces go the other way.
        int[] order = dir > 0 ? new int[]{0, 1, 2, 3} : new int[]{0, 3, 2, 1};
        // Split the quad along the brighter diagonal so AO and darkness interpolate evenly.
        boolean flip = 2 * (cornerAo[0] + cornerAo[2]) - cornerDark[0] - cornerDark[2]
                < 2 * (cornerAo[1] + cornerAo[3]) - cornerDark[1] - cornerDark[3];
        int startAt = flip ? 1 : 0;

        boolean drawnOpaque = emittingBorder || (coarse ? VoxelType.isSolid(material) : VoxelType.isOpaque(material));
        IntList out = drawnOpaque ? opaque : transparent;
        int[] p = new int[3];
        for (int k = 0; k < 4; k++) {
            int c = order[(k + startAt) & 3];
            p[axis] = plane;
            p[uAxis] = cornerU[c];
            p[vAxis] = cornerV[c];
            out.add(p[0] | (p[1] << 8) | (p[2] << 16) | (face << 24));
            out.add(material | (cornerAo[c] << 8) | (cornerDark[c] * DARK_STEP << 16));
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
