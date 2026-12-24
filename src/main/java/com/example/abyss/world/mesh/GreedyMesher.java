package com.example.abyss.world.mesh;

import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.gen.ShaftLight;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.FineGrid;
import com.example.abyss.world.voxel.VoxelType;

import java.util.Arrays;
import java.util.BitSet;

/**
 * Builds a chunk mesh from the chunk and its 26 neighbours. Faces between a visible block
 * and a non-opaque neighbour are emitted, and coplanar faces with the same material, ambient
 * occlusion and openness are merged into larger quads.
 * <p>
 * <b>Openness.</b> Each corner of a near chunk's face also gets how open the space in front of
 * it is ({@link Openness}, averaged over the same four blocks as ambient occlusion), turned
 * into light 0..1 ({@link #opennessLight}) and stored as one of {@value #DARK_LEVELS} levels of
 * darkness, so caves darken as they go in and closed pockets are dark. Distant faces of voxels up to
 * {@value #DARK_MAX_STRIDE} blocks have it too, one of {@value #DISTANT_SHADES} shades a face ({@link #setAround}).
 * Larger voxels, border faces and chunks no light can reach ({@link ShaftLight#reaches}) are fully open.
 * <p>
 * <b>Borders.</b> Given the next coarser level of detail around the chunk
 * ({@link #setCoarser}), the mesh also gets, for each of its six sides, the faces needed where
 * that side meets the coarser level: a <em>lid</em> where the chunk has rock and the coarser
 * level open space (the rock's face, which the chunk's own neighbour data would hide), and a
 * <em>cap</em> where the chunk has open space and the coarser level rock on both sides (the coarser
 * rock's face, looking into the chunk, which the coarser level's own data hides; where it is open
 * inside, the coarser level draws that face itself). They come after the other opaque quads, side by side, and the
 * renderer draws a side's border only when the coarser level is what is drawn beyond it. The
 * levels disagree in detail (distant terrain leaves small caves out, and its surfaces sit up
 * to a coarse voxel off); without borders you could look out of a cave or past a step into
 * rock that has no faces and see straight through it.
 * <p>
 * <b>Fine blocks.</b> A {@link VoxelType#FINE} block has no faces of its own and hides nothing;
 * its quarter-block cubes ({@link FineBlocks}) are meshed separately at four times the
 * resolution, with ambient occlusion from the cubes around them (across into the neighbouring
 * blocks) and the block's own darkness. Their faces are gathered over the whole chunk and then
 * merged, so a trunk's side or a strand runs on across blocks in one quad. Their quads count
 * positions in quarter blocks and come last in the mesh. Water and cloud in a fine block aren't drawn (fine quads are
 * drawn with the opaque ones), but one that stands in water all through ({@link FineBlocks#water}) also counts as a block of
 * that water ({@link #soak}): so a lake runs on round a post or a drowned wall, instead of ending in a hole with sides. Against a
 * fine block water has a face only where it has open space against it, cube by cube ({@link #isShutIn}).
 * <p>
 * <b>Water surfaces.</b> In near chunks a {@code WATER} block's top is not held to the block
 * grid: each corner sits at the mean surface height of the water columns around it (or just above the highest one's bed) that are
 * within {@value #WATER_STEP} blocks of each other ({@link #waterCorner}), so a stream stepping
 * down a ledge, or the whirlpool's terraces, become one sloping surface; but not water across the
 * corner of a wall, which is other water. The step faces that
 * slope covers are left out. Every corner is worked out from the blocks round it alone, the
 * same way from whichever face or chunk asks, so neighbouring faces meet without cracks. Such a
 * corner is off the block's top by whole quarters of a block, carried in the vertex's last byte
 * (see {@link ChunkMeshData}); sloping tops are one quad per block, level ones merge as usual.
 * Distant terrain does the same in its own voxels, looking no further than its bordered buffer.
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
    private final IntList plants = new IntList(256);
    private final IntList fine = new IntList(1 << 12);
    /** The chunk being meshed and its neighbours, for looking further than {@link #padded} reaches. */
    private Chunk[] hood;
    /** Water tops that slope, emitted after the rest: padded index, face key, corner offsets. */
    private final IntList slopedTops = new IntList(256);
    /** Water columns whose surfaces are at most this far apart join into one sloping surface. */
    static final int WATER_STEP = 2;
    /** How far up or down a column's surface is looked for; at least 3 × {@link #WATER_STEP}. */
    static final int WATER_REACH = 3 * WATER_STEP;
    private static final int NO_SURFACE = Integer.MIN_VALUE;
    private final int[] cornerSurfaces = new int[4];
    private final int[] columnSurfaces = new int[9];
    /** Set while fine cubes are merged: quads go to {@link #fine}. */
    private boolean emittingFine;
    /** The cubes of the fine block being meshed and of its neighbours: 6³, x fastest, then z, then y. */
    private final byte[] micro = new byte[M * M * M];
    private static final int M = FineBlocks.N + 2;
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
     * As {@link #setCoarser} for the next {@link #meshOctants}, from the wider grid of
     * {@code ProceduralGenerator.sampleAround}, which light is worked out from too.
     *
     * @param margin how many of its voxels lie past each side of the chunk
     * @param stride the chunk's own voxels' width, and (x, y, z) its lowest block
     */
    public void setAround(byte[] around, int margin, int stride, int x, int y, int z) {
        int wide = 16 + 2 * margin;
        for (int cy = 0; cy < C; cy++) {
            for (int cz = 0; cz < C; cz++) {
                System.arraycopy(around, ((cy + margin - 1) * wide + cz + margin - 1) * wide + margin - 1,
                        ownCoarser, (cy * C + cz) * C, C);
            }
        }
        coarser = ownCoarser;
        int size = S * stride;
        int m = LIGHT_REACH;
        withOpenness = stride <= DARK_MAX_STRIDE && ShaftLight.reaches(x - m, y - m, z - m, x + size + m, y + size + m, z + size + m);
        if (withOpenness) {
            openness.reset(padded, around, margin, stride);
        }
    }

    private final byte[] ownCoarser = new byte[C * C * C];
    /** Largest distant voxels that darken where they are closed in: past that, cracks and caves are gone anyway. */
    public static final int DARK_MAX_STRIDE = 4;
    /** Shades a distant face can have, fewer than near by so that more faces merge. */
    private static final int DISTANT_SHADES = 4;

    /** The darkness bits, the same in all four corners, of a distant face or cube with voxel {@code n} in front of it. */
    private int distantDark(int n) {
        if (!withOpenness) {
            return 0;
        }
        float light = opennessLight(openness.at(n, OPEN_ENOUGH));
        int shade = DISTANT_SHADES - 1 - Math.round(light * (DISTANT_SHADES - 1));
        int level = (shade * (DARK_LEVELS - 1) + (DISTANT_SHADES - 1) / 2) / (DISTANT_SHADES - 1);
        return (level | level << 3 | level << 6 | level << 9) << 16;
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
        soak(neighbours);
        hood = neighbours;
        openness.reset(neighbours);
        withOpenness = lit(center.pos());
        opaque.clear();
        transparent.clear();
        slopedTops.clear();
        if (!faceless) {
            meshRegion(new int[]{0, 0, 0}, S);
            emitSlopedTops();
        }
        int[] borderStart = meshBorders();
        int transparentQuads = transparent.size / ChunkMeshData.INTS_PER_QUAD;
        fine.clear();
        if (!faceless && !center.fine().isEmpty()) {
            meshFine(neighbours);
        }
        int fineQuads = fine.size / ChunkMeshData.INTS_PER_QUAD;
        if (borderStart[6] + transparentQuads + fineQuads == 0) {
            return ChunkMeshData.EMPTY;
        }
        int[] out = new int[opaque.size + transparent.size + fine.size];
        System.arraycopy(opaque.data, 0, out, 0, opaque.size);
        System.arraycopy(transparent.data, 0, out, opaque.size, transparent.size);
        System.arraycopy(fine.data, 0, out, opaque.size + transparent.size, fine.size);
        int[] plants = faceless ? NO_PLANTS : collectPlants(center.pos());
        return new ChunkMeshData(out, borderStart[0], borderStart, transparentQuads, fineQuads, plants);
    }

    private static final int[] NO_PLANTS = new int[0];
    /** Blocks plants grow on. */
    private static final boolean[] GROWS = new boolean[256];

    static {
        GROWS[VoxelType.GRASS.ordinal()] = true;
        GROWS[VoxelType.MOSS.ordinal()] = true;
    }

    /**
     * The small plants on the chunk ({@link Plants}): one on each block that grows one and has air
     * above it, with the darkness of the air it stands in.
     */
    private int[] collectPlants(long pos) {
        int baseX = ChunkPos.x(pos) * S;
        int baseY = ChunkPos.y(pos) * S;
        int baseZ = ChunkPos.z(pos) * S;
        plants.clear();
        for (int y = 0; y < S; y++) {
            for (int z = 0; z < S; z++) {
                int i = ((y + 1) * P + (z + 1)) * P + 1;
                for (int x = 0; x < S; x++, i++) {
                    int block = padded[i] & 0xFF;
                    if (!GROWS[block] || padded[i + P * P] != 0) {
                        continue;
                    }
                    int wx = baseX + x, wy = baseY + y, wz = baseZ + z;
                    int kind = Plants.kindFor(block, wx, wy, wz);
                    if (kind < 0) {
                        continue;
                    }
                    int dark = 0;
                    if (withOpenness) {
                        float light = opennessLight(openness.at(i + P * P, OPEN_ENOUGH));
                        dark = DARK_LEVELS - 1 - Math.round(light * (DARK_LEVELS - 1));
                    }
                    plants.add(Plants.pack(x, y, z, kind, dark, Plants.seedFor(wx, wy, wz)));
                }
            }
        }
        if (plants.size == 0) {
            return NO_PLANTS;
        }
        return java.util.Arrays.copyOf(plants.data, plants.size);
    }

    /**
     * The 34³ buffer {@link #meshOctants} reads: block ids with a one-voxel border, x fastest,
     * then z, then y. Fill it (for example from a coarse terrain sample), then mesh it.
     */
    public byte[] borderedBuffer() {
        return padded;
    }

    /**
     * The cubes of the buffer's {@code FINE} voxels, for {@code ProceduralGenerator.sampleCoarse} to fill along
     * with it. Emptied by {@link #meshOctants}.
     */
    public FineGrid distantCubes() {
        return distantCubes;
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
        hood = null; // only the bordered buffer is known
        opaque.clear();
        transparent.clear();
        int half = S / 2;
        int[] opaqueStart = new int[9];
        int[] transparentStart = new int[9];
        for (int o = 0; o < 8; o++) {
            opaqueStart[o] = opaque.size / ChunkMeshData.INTS_PER_QUAD;
            transparentStart[o] = transparent.size / ChunkMeshData.INTS_PER_QUAD;
            slopedTops.clear();
            meshRegion(new int[]{(o & 1) * half, ((o >> 1) & 1) * half, ((o >> 2) & 1) * half}, half);
            emitSlopedTops();
        }
        opaqueStart[8] = opaque.size / ChunkMeshData.INTS_PER_QUAD;
        int[] borderStart = meshBorders();
        int transparentQuads = transparent.size / ChunkMeshData.INTS_PER_QUAD;
        transparentStart[8] = transparentQuads;
        fine.clear();
        int[] fineStart = meshDistantCubes();
        withOpenness = false; // until the next chunk's setAround
        if (borderStart[6] + transparentQuads + fineStart[8] == 0) {
            return SectionedMeshData.EMPTY;
        }
        int[] out = new int[opaque.size + transparent.size + fine.size];
        System.arraycopy(opaque.data, 0, out, 0, opaque.size);
        System.arraycopy(transparent.data, 0, out, opaque.size, transparent.size);
        System.arraycopy(fine.data, 0, out, opaque.size + transparent.size, fine.size);
        return new SectionedMeshData(out, opaqueStart, borderStart, transparentStart, fineStart);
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

    private static boolean isCloud(int block) {
        return block == VoxelType.CLOUD.ordinal();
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
                // Cloud is drawn opaque, so its seams need closing as rock's do.
                boolean coarseSolid = VoxelType.isSolid(coarse) || isCloud(coarse);
                int lid = 0;
                int cap = 0;
                if (isOwnSolid(block) || isCloud(block)) {
                    int neighbour = padded[i + neighbourOffset] & 0xFF;
                    // Only where the block has no face of its own on this side.
                    boolean hidden = isOwnSolid(neighbour) || isCloud(block) && isCloud(neighbour);
                    if (!coarseSolid && hidden) {
                        lid = (block + 1) | (FULL_LIGHT_AO << 8);
                    }
                } else if (coarseSolid) {
                    // Only where the coarser level leaves the face out (as faceKey does). Where it draws it
                    // itself, a cap in the same plane, lit differently, would flicker against it.
                    int coarseInside = coarser[coarserIndex(pos[0], pos[1], pos[2])] & 0xFF;
                    if (VoxelType.isSolid(coarseInside) || coarseInside == coarse) {
                        cap = (coarse + 1) | (FULL_LIGHT_AO << 8);
                    }
                } else if (axis != 1) {
                    // The side of water standing higher on one side of the border than on the other. Not on top
                    // or below: a sheet right on a surface would pass for its bed, and be drawn as foam.
                    if (block == WATER && !VoxelType.isWater(coarse) && VoxelType.isWater(padded[i + neighbourOffset] & 0xFF)) {
                        lid = (block + 1) | (FULL_LIGHT_AO << 8);
                    } else if (coarse == WATER && !VoxelType.isWater(block)) {
                        cap = (coarse + 1) | (FULL_LIGHT_AO << 8);
                    }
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

    /** Fine blocks in {@link #padded} that count as the water they stand in. */
    private final BitSet soaked = new BitSet(P * P * P);
    private boolean anySoaked;

    /** Makes the fine blocks that stand in water that water in {@link #padded}; their cubes are found by {@link #soaked}. */
    private void soak(Chunk[] n) {
        if (anySoaked) {
            soaked.clear();
            anySoaked = false;
        }
        for (int c = 0; c < n.length; c++) {
            if (n[c] == null || !n[c].fine().anyInWater()) {
                continue;
            }
            FineBlocks blocks = n[c].fine();
            for (int k = 0; k < blocks.count(); k++) {
                int key = blocks.key(k);
                int x = (key & Chunk.MASK) + (c % 3 - 1) * S;
                int z = ((key >> Chunk.SHIFT) & Chunk.MASK) + (c / 3 % 3 - 1) * S;
                int y = (key >> (2 * Chunk.SHIFT)) + (c / 9 - 1) * S;
                if (x < -1 || x > S || y < -1 || y > S || z < -1 || z > S) {
                    continue;
                }
                int i = pidx(x, y, z);
                byte water = blocks.water(k);
                if (water != VoxelType.AIR.id() && padded[i] == FINE) {
                    padded[i] = water;
                    soaked.set(i);
                    anySoaked = true;
                }
            }
        }
    }

    /**
     * Whether the water of block i is shut in on its side towards ni, where one of the two is a fine block: no water in it has open space
     * against it there, cube by cube. A face there would lie on whatever shuts it in, and show on the outside of a pool's wall.
     */
    private boolean isShutIn(int i, int ni) {
        int water = padded[i] & 0xFF;
        int by = ni - i;
        int axis = Math.abs(by) == 1 ? 0 : Math.abs(by) == P ? 2 : 1;
        int near = by > 0 ? FineBlocks.N - 1 : 0;
        int far = FineBlocks.N - 1 - near;
        FineBlocks own = anySoaked && soaked.get(i) ? fineAt(i) : null;
        int ownSlot = slotThere;
        FineBlocks next = padded[ni] == FINE ? fineAt(ni) : null;
        int nextSlot = slotThere;
        for (int a = 0; a < FineBlocks.N; a++) {
            for (int b = 0; b < FineBlocks.N; b++) {
                int there = next == null ? padded[ni] & 0xFF : next.cube(nextSlot, side(axis, far, a, b));
                // Small cubes are all drawn opaque, glass too.
                boolean shut = next == null ? VoxelType.isOpaque(there) : VoxelType.isSolid(there);
                boolean joined = there == water || VoxelType.isWater(there) && VoxelType.isWater(water);
                if (!shut && !joined && (own == null || !VoxelType.isSolid(own.cube(ownSlot, side(axis, near, a, b))))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The cube at (a, b) of a side of a block, {@code edge} along the axis it faces. */
    private static int side(int axis, int edge, int a, int b) {
        return axis == 0 ? FineBlocks.sub(edge, a, b) : axis == 1 ? FineBlocks.sub(a, edge, b) : FineBlocks.sub(a, b, edge);
    }

    /** Which of those {@link #fineAt} gave the block it was asked for is. */
    private int slotThere;

    /** The fine blocks among which is the one at padded index p, as number {@link #slotThere}; null if it isn't one. */
    private FineBlocks fineAt(int p) {
        int x = p % P - 1;
        int z = p / P % P - 1;
        int y = p / (P * P) - 1;
        Chunk c = hood[(x >> Chunk.SHIFT) + 1 + ((z >> Chunk.SHIFT) + 1) * 3 + ((y >> Chunk.SHIFT) + 1) * 9];
        // Taken once: the main thread may give the chunk others in between.
        FineBlocks fine = c == null ? null : c.fine();
        slotThere = fine == null ? -1 : fine.find(Chunk.index(x & Chunk.MASK, y & Chunk.MASK, z & Chunk.MASK));
        return slotThere < 0 ? null : fine;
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
        if (!VoxelType.isVisible(block) || block == (FINE & 0xFF)) {
            return 0; // a fine block's faces are its cubes' (meshFine)
        }
        int neighbour = padded[ni] & 0xFF;
        if (coarse) {
            // At a distance every solid block hides what is behind it; only water and air
            // are see-through. Otherwise vine or crystal buried in rock would emit faces.
            if (VoxelType.isSolid(neighbour) || neighbour == block
                    || VoxelType.isWater(block) && VoxelType.isWater(neighbour)) {
                return 0;
            }
            int key = (block + 1) | (FULL_LIGHT_AO << 8) | distantDark(ni);
            if (block == WATER && !VoxelType.isWater(neighbour)) {
                int up = ni - i;
                if (up == P * P) {
                    return waterTopKey(i, key);
                }
                if (up != -P * P && isCoveredStep(i, ni)) {
                    return 0;
                }
            }
            return key;
        }
        if (VoxelType.isOpaque(neighbour)) {
            return 0;
        }
        boolean transparentBlock = !VoxelType.isOpaque(block);
        if (transparentBlock && (neighbour == block || VoxelType.isWater(block) && VoxelType.isWater(neighbour))) {
            return 0;
        }
        if ((VoxelType.isWater(block) || block == BRINE) && (neighbour == (FINE & 0xFF) || anySoaked && soaked.get(i)) && isShutIn(i, ni)) {
            return 0;
        }
        boolean waterTop = false;
        if (block == WATER && !VoxelType.isWater(neighbour)) {
            int up = ni - i;
            if (up == P * P) {
                waterTop = true;
            } else if (up != -P * P && isCoveredStep(i, ni)) {
                return 0; // under the slope down to the next column's lower surface
            }
        }
        int ao0 = ao(ni, -uStride, -vStride);
        int ao1 = ao(ni, uStride, -vStride);
        int ao2 = ao(ni, uStride, vStride);
        int ao3 = ao(ni, -uStride, vStride);
        int aoBits = ao0 | (ao1 << 2) | (ao2 << 4) | (ao3 << 6);
        if (!withOpenness) {
            int key = (block + 1) | (aoBits << 8);
            return waterTop ? waterTopKey(i, key) : key;
        }
        int dark0 = dark(ni, -uStride, -vStride);
        int dark1 = dark(ni, uStride, -vStride);
        int dark2 = dark(ni, uStride, vStride);
        int dark3 = dark(ni, -uStride, vStride);
        int darkBits = dark0 | (dark1 << 3) | (dark2 << 6) | (dark3 << 9);
        int key = (block + 1) | (aoBits << 8) | (darkBits << 16);
        return waterTop ? waterTopKey(i, key) : key;
    }

    // ------------------------------------------------------------------ water surfaces

    private static final int WATER = VoxelType.WATER.id() & 0xFF;
    private static final int BRINE = VoxelType.BRINE.id() & 0xFF;

    /**
     * The key for a water top at padded index i: {@code key} itself when it is level, so it
     * merges with its neighbours; otherwise 0, and it is kept for {@link #emitSlopedTops}.
     */
    private int waterTopKey(int i, int key) {
        int x = i % P - 1;
        int z = i / P % P - 1;
        int y = i / (P * P) - 1;
        // Surfaces of the 3 × 3 columns round this one, looked for from this block's level.
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                columnSurfaces[(dx + 1) + (dz + 1) * 3] = surface(x + dx, y, z + dz);
            }
        }
        int top = y + 1;
        int offsets = 0;
        // Corners as faceKey orders them for the top face (u = z, v = x): (z-,x-), (z+,x-), (z+,x+), (z-,x+).
        int[] cx = {0, 0, 1, 1};
        int[] cz = {0, 1, 1, 0};
        for (int c = 0; c < 4; c++) {
            for (int k = 0; k < 4; k++) {
                int col = (cx[c] + (k & 1)) + (cz[c] + (k >> 1)) * 3;
                cornerSurfaces[k] = columnSurfaces[col];
                // Water across the corner of a wall is other water, unless it comes round one side of it.
                if (col % 2 == 0 && col != 4 && columnSurfaces[2 * cx[c] + 3] == NO_SURFACE && columnSurfaces[1 + 6 * cz[c]] == NO_SURFACE) {
                    cornerSurfaces[k] = NO_SURFACE;
                }
            }
            int quarters = waterCorner(cornerSurfaces, top) - 4 * top;
            offsets |= (quarters & 0xFF) << (8 * c);
        }
        if (offsets == 0) {
            return key;
        }
        slopedTops.add(i);
        slopedTops.add(key);
        slopedTops.add(offsets);
        return 0;
    }

    /**
     * Height of a water surface's corner, in quarter blocks: the mean of the four columns'
     * surfaces round it ({@code surfaces}, {@link #NO_SURFACE} for none) that are joined to
     * {@code own}'s by steps of at most {@value #WATER_STEP}, rounded to a quarter; but never more
     * than three quarters under the highest of them, whose water may be only one deep: any lower
     * and the bed's corner would stick out of the water, so it is the lower water that rises to meet it.
     */
    static int waterCorner(int[] surfaces, int own) {
        int[] sorted = surfaces.clone();
        Arrays.sort(sorted);
        // The run of sorted surfaces, with no gap over WATER_STEP, that holds own.
        int lo = own;
        int hi = own;
        boolean grew = true;
        while (grew) {
            grew = false;
            for (int s : sorted) {
                if (s == NO_SURFACE) {
                    continue;
                }
                if (s < lo && lo - s <= WATER_STEP) {
                    lo = s;
                    grew = true;
                } else if (s > hi && s - hi <= WATER_STEP) {
                    hi = s;
                    grew = true;
                }
            }
        }
        int sum = 0;
        int count = 0;
        for (int s : surfaces) {
            if (s != NO_SURFACE && s >= lo && s <= hi) {
                sum += s;
                count++;
            }
        }
        return Math.max(Math.round(4f * sum / count), 4 * hi - 3);
    }

    /**
     * The water surface of the column at (x, z) nearest level y, in chunk-local blocks (the top
     * of its topmost water block), or {@link #NO_SURFACE}: up from y if (x, y, z) is water,
     * up through the ground if it is solid (water lying on it), else down through open space;
     * none past {@value #WATER_REACH}. Asked from any level near it, a column gives the same
     * answer, which is what keeps neighbouring faces' corners together. In distant terrain a
     * search reaching past the bordered buffer guesses (the water ends, or lies just below), so
     * where chunks meet one above the other the two sides can still differ a little.
     */
    private int surface(int x, int y, int z) {
        int b = at(x, y, z);
        if (b == UNKNOWN) {
            return NO_SURFACE;
        }
        if (VoxelType.isWater(b)) {
            for (int k = 1; k <= WATER_REACH; k++) {
                int above = at(x, y + k, z);
                // Past the buffer, guess the water ends there: a step of one is the likeliest.
                if (above == UNKNOWN || !VoxelType.isWater(above)) {
                    return y + k;
                }
            }
            return NO_SURFACE;
        }
        if (VoxelType.isSolid(b)) {
            // Ground: water may lie on it a little higher up.
            for (int k = 1; k <= WATER_REACH; k++) {
                int above = at(x, y + k, z);
                if (above == UNKNOWN) {
                    return NO_SURFACE;
                }
                if (VoxelType.isWater(above)) {
                    for (int j = k + 1; j <= WATER_REACH; j++) {
                        int top = at(x, y + j, z);
                        if (top == UNKNOWN) {
                            return NO_SURFACE;
                        }
                        if (!VoxelType.isWater(top)) {
                            return y + j;
                        }
                    }
                    return NO_SURFACE;
                }
                if (!VoxelType.isSolid(above)) {
                    return NO_SURFACE;
                }
            }
            return NO_SURFACE;
        }
        for (int k = 1; k <= WATER_REACH; k++) {
            int below = at(x, y - k, z);
            // Past the buffer, guess water lies just under it, as it does where the buffer ends.
            if (below == UNKNOWN || VoxelType.isWater(below)) {
                return y - k + 1;
            }
            if (VoxelType.isSolid(below)) {
                return NO_SURFACE;
            }
        }
        return NO_SURFACE;
    }

    /**
     * Whether the side of the water block at padded index i facing open space at ni lies under
     * the slope down to that column's water: its surface is at most {@value #WATER_STEP} below
     * this column's.
     */
    private boolean isCoveredStep(int i, int ni) {
        int x = ni % P - 1;
        int z = ni / P % P - 1;
        int y = ni / (P * P) - 1;
        int lower = surface(x, y, z);
        if (lower == NO_SURFACE) {
            return false;
        }
        int own = surface(i % P - 1, y, i / P % P - 1);
        return own != NO_SURFACE && own - lower <= WATER_STEP;
    }

    /** What {@link #at} gives past what is known: the bordered buffer alone, in distant terrain. */
    private static final int UNKNOWN = -1;

    /**
     * Block id at chunk-local (x, y, z), anywhere within the chunk's neighbours; in distant
     * terrain only within the bordered buffer, {@link #UNKNOWN} past it.
     */
    private int at(int x, int y, int z) {
        if (x >= -1 && x <= S && y >= -1 && y <= S && z >= -1 && z <= S) {
            return padded[pidx(x, y, z)] & 0xFF;
        }
        if (hood == null) {
            return UNKNOWN;
        }
        int dx = Math.floorDiv(x, S);
        int dy = Math.floorDiv(y, S);
        int dz = Math.floorDiv(z, S);
        if (dx < -1 || dx > 1 || dy < -1 || dy > 1 || dz < -1 || dz > 1) {
            return UNKNOWN;
        }
        Chunk c = hood[(dx + 1) + (dz + 1) * 3 + (dy + 1) * 9];
        if (c == null) {
            return VoxelType.AIR.id();
        }
        int id = c.get(x & Chunk.MASK, y & Chunk.MASK, z & Chunk.MASK);
        FineBlocks fine = id == FINE ? c.fine() : null; // once, as in fineAt
        if (fine != null && fine.anyInWater()) { // as soak has it within the buffer
            int k = fine.find(Chunk.index(x & Chunk.MASK, y & Chunk.MASK, z & Chunk.MASK));
            int water = k < 0 ? 0 : fine.water(k);
            return water == 0 ? id : water;
        }
        return id;
    }

    /** The sloping water tops, one quad a block. */
    private void emitSlopedTops() {
        for (int k = 0; k < slopedTops.size; k += 3) {
            int i = slopedTops.data[k];
            int x = i % P - 1;
            int z = i / P % P - 1;
            int y = i / (P * P) - 1;
            int key = slopedTops.data[k + 1];
            int offsets = slopedTops.data[k + 2];
            int material = (key & 0xFF) - 1;
            int aoBits = (key >>> 8) & 0xFF;
            int darkBits = key >>> 16;
            int[] cornerZ = {z, z + 1, z + 1, z};
            int[] cornerX = {x, x, x + 1, x + 1};
            int[] off = new int[4];
            for (int c = 0; c < 4; c++) {
                off[c] = (byte) (offsets >>> (8 * c));
            }
            // Split along the diagonal whose ends are nearer in height, so the fold follows the slope.
            int startAt = Math.abs(off[0] - off[2]) > Math.abs(off[1] - off[3]) ? 1 : 0;
            for (int n = 0; n < 4; n++) {
                int c = (n + startAt) & 3;
                transparent.add(cornerX[c] | ((y + 1) << 8) | (cornerZ[c] << 16) | (2 << 24));
                int ao = (aoBits >> (2 * c)) & 3;
                int dark = (darkBits >> (3 * c)) & 7;
                transparent.add(material | (ao << 8) | (dark * DARK_STEP << 16) | ((off[c] & 0xFF) << 24));
            }
        }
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

        // Cloud hides nothing from the mesher, but is drawn with the opaque quads: only the depth
        // test keeps far cloud behind near cloud whatever order the quads come in.
        boolean drawnOpaque = emittingBorder || isCloud(material) || (coarse ? VoxelType.isSolid(material) : VoxelType.isOpaque(material));
        IntList out = emittingFine ? fine : drawnOpaque ? opaque : transparent;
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

    // ------------------------------------------------------------------ fine blocks

    private static final byte FINE = VoxelType.FINE.id();

    /** Meshes the cubes of every fine block of the centre chunk into {@link #fine}. */
    private void meshFine(Chunk[] neighbours) {
        FineBlocks blocks = neighbours[13].fine();
        emittingFine = true;
        cells.clear();
        cellKeys.clear();
        int[] base = new int[3];
        int[] pos = new int[3];
        for (int k = 0; k < blocks.count(); k++) {
            int key = blocks.key(k);
            base[0] = key & Chunk.MASK;
            base[2] = (key >> Chunk.SHIFT) & Chunk.MASK;
            base[1] = key >> (2 * Chunk.SHIFT);
            fillMicro(neighbours, base[0], base[1], base[2]);
            int darkBits = 0;
            if (withOpenness) {
                float light = opennessLight(openness.at(pidx(base[0], base[1], base[2]), OPEN_ENOUGH));
                int level = DARK_LEVELS - 1 - Math.round(light * (DARK_LEVELS - 1));
                darkBits = level | (level << 3) | (level << 6) | (level << 9);
            }
            for (int face = 0; face < 6; face++) {
                int axis = face >> 1;
                int dir = (face & 1) == 0 ? 1 : -1;
                int uAxis = (axis + 1) % 3;
                int vAxis = (axis + 2) % 3;
                int uStride = microStride(uAxis);
                int vStride = microStride(vAxis);
                int offset = dir * microStride(axis);
                for (int s = 0; s < FineBlocks.N; s++) {
                    pos[axis] = s;
                    boolean any = false;
                    for (int v = 0; v < FineBlocks.N; v++) {
                        pos[vAxis] = v;
                        for (int u = 0; u < FineBlocks.N; u++) {
                            pos[uAxis] = u;
                            int mi = midx(pos[0], pos[1], pos[2]);
                            int key2 = cubeKey(mi, mi + offset, uStride, vStride, darkBits);
                            mask[u + v * FineBlocks.N] = key2;
                            any |= key2 != 0;
                        }
                    }
                    if (any) {
                        gatherCells(face, base[axis] * FineBlocks.N + s, base[uAxis] * FineBlocks.N,
                                base[vAxis] * FineBlocks.N);
                    }
                }
            }
        }
        mergeCells();
        emittingFine = false;
    }

    private final FineGrid distantCubes = new FineGrid();

    /**
     * Meshes the cubes of a distant chunk's {@code FINE} voxels into {@link #fine}, octant by octant: only
     * faces to the open, as dark as the voxel they are in. Voxels since changed by an edit are
     * no longer {@code FINE} and are passed over.
     *
     * @return the octants' quad offsets, and the total
     */
    private int[] meshDistantCubes() {
        int[] start = new int[9];
        int[] at = new int[3];
        emittingFine = true;
        for (int o = 0; o < 8 && distantCubes.count() > 0; o++) {
            start[o] = fine.size / ChunkMeshData.INTS_PER_QUAD;
            cells.clear();
            cellKeys.clear();
            for (int slot = 0; slot < distantCubes.count(); slot++) {
                int key = distantCubes.key(slot);
                int x = key & Chunk.MASK;
                int z = (key >> Chunk.SHIFT) & Chunk.MASK;
                int y = key >> (2 * Chunk.SHIFT);
                int half = S / 2;
                int dark = distantDark(pidx(x, y, z));
                if (padded[pidx(x, y, z)] != FINE || (x / half | (y / half) << 1 | (z / half) << 2) != o) {
                    continue;
                }
                for (int sub = 0; sub < FineBlocks.CUBES; sub++) {
                    int cube = distantCubes.cube(slot, sub);
                    if (!VoxelType.isVisible(cube)) {
                        continue;
                    }
                    at[0] = x * FineBlocks.N + (sub & 3);
                    at[1] = y * FineBlocks.N + (sub >> 4);
                    at[2] = z * FineBlocks.N + (sub >> 2 & 3);
                    for (int face = 0; face < 6; face++) {
                        int axis = face >> 1;
                        int dir = (face & 1) == 0 ? 1 : -1;
                        at[axis] += dir;
                        boolean hidden = isDistantCubeSolid(at[0], at[1], at[2]);
                        at[axis] -= dir;
                        if (!hidden) {
                            long cell = ((long) face << 24 | (long) at[axis] << 16
                                    | (long) at[(axis + 2) % 3] << 8 | at[(axis + 1) % 3]) << 24;
                            cells.add(cell | cellKeys.size);
                            cellKeys.add((cube + 1) | (FULL_LIGHT_AO << 8) | dark);
                        }
                    }
                }
            }
            mergeCells();
        }
        emittingFine = false;
        distantCubes.clear();
        Arrays.fill(start, 8, 9, fine.size / ChunkMeshData.INTS_PER_QUAD);
        return start;
    }

    /** Whether the cube at (x, y, z), in quarters of a distant voxel, is filled. */
    private boolean isDistantCubeSolid(int x, int y, int z) {
        int vx = x >> 2;
        int vy = y >> 2;
        int vz = z >> 2;
        byte id = padded[pidx(vx, vy, vz)];
        if (id != FINE) {
            return VoxelType.isSolid(id);
        }
        if ((vx | vy | vz) < 0 || vx >= S || vy >= S || vz >= S) {
            return false;
        }
        int slot = distantCubes.find(Chunk.index(vx, vy, vz));
        return slot >= 0 && VoxelType.isSolid(distantCubes.cube(slot, FineBlocks.sub(x & 3, y & 3, z & 3)));
    }

    /** Fine faces gathered over the chunk: face, slice, v, u packed high to low, then the index of its key. */
    private final LongList cells = new LongList(1 << 12);
    private final IntList cellKeys = new IntList(1 << 12);
    private final int[] cellMask = new int[S * FineBlocks.N * S * FineBlocks.N];

    /** Adds the faces in {@link #mask} (a 4×4 slice of one fine block) to {@link #cells}. */
    private void gatherCells(int face, int slice, int u0, int v0) {
        for (int v = 0; v < FineBlocks.N; v++) {
            for (int u = 0; u < FineBlocks.N; u++) {
                int key = mask[u + v * FineBlocks.N];
                if (key == 0) {
                    continue;
                }
                long cell = ((long) face << 24 | (long) slice << 16 | (long) (v0 + v) << 8 | (u0 + u)) << 24;
                cells.add(cell | cellKeys.size);
                cellKeys.add(key);
            }
        }
    }

    /** Merges the gathered fine faces plane by plane into quads. */
    private void mergeCells() {
        long[] sorted = java.util.Arrays.copyOf(cells.data, cells.size);
        java.util.Arrays.sort(sorted);
        int i = 0;
        while (i < sorted.length) {
            long plane = sorted[i] >>> 40;
            int j = i;
            int uMin = Integer.MAX_VALUE, uMax = -1, vMin = Integer.MAX_VALUE, vMax = -1;
            while (j < sorted.length && sorted[j] >>> 40 == plane) {
                int u = (int) (sorted[j] >>> 24) & 0xFF;
                int v = (int) (sorted[j] >>> 32) & 0xFF;
                uMin = Math.min(uMin, u);
                uMax = Math.max(uMax, u);
                vMin = Math.min(vMin, v);
                vMax = Math.max(vMax, v);
                j++;
            }
            int nu = uMax - uMin + 1;
            int nv = vMax - vMin + 1;
            java.util.Arrays.fill(cellMask, 0, nu * nv, 0);
            for (int k = i; k < j; k++) {
                int u = (int) (sorted[k] >>> 24) & 0xFF;
                int v = (int) (sorted[k] >>> 32) & 0xFF;
                cellMask[(u - uMin) + (v - vMin) * nu] = cellKeys.data[(int) (sorted[k] & 0xFFFFFF)];
            }
            int face = (int) (plane >>> 8);
            int slice = (int) (plane & 0xFF);
            int axis = face >> 1;
            int dir = (face & 1) == 0 ? 1 : -1;
            mergeRect(face, axis, (axis + 1) % 3, (axis + 2) % 3, dir, dir > 0 ? slice + 1 : slice,
                    uMin, vMin, nu, nv);
            i = j;
        }
    }

    /** Greedy merge of {@link #cellMask} ({@code nu} by {@code nv}, at u0, v0), as {@link #mergeSlice}. */
    private void mergeRect(int face, int axis, int uAxis, int vAxis, int dir, int plane, int u0, int v0,
                           int nu, int nv) {
        int[] m = cellMask;
        for (int v = 0; v < nv; v++) {
            int u = 0;
            while (u < nu) {
                int key = m[u + v * nu];
                if (key == 0) {
                    u++;
                    continue;
                }
                int w = 1;
                while (u + w < nu && m[u + w + v * nu] == key) {
                    w++;
                }
                int h = 1;
                grow:
                while (v + h < nv) {
                    for (int k = 0; k < w; k++) {
                        if (m[u + k + (v + h) * nu] != key) {
                            break grow;
                        }
                    }
                    h++;
                }
                for (int dv = 0; dv < h; dv++) {
                    Arrays.fill(m, u + (v + dv) * nu, u + w + (v + dv) * nu, 0);
                }
                emitQuad(key, face, axis, uAxis, vAxis, dir, plane, u0 + u, v0 + v, w, h);
                u += w;
            }
        }
    }

    private static int midx(int x, int y, int z) {
        return ((y + 1) * M + (z + 1)) * M + (x + 1);
    }

    private static int microStride(int axis) {
        return axis == 0 ? 1 : axis == 2 ? M : M * M;
    }

    /**
     * Fills {@link #micro} with the cubes of the fine block at local (x, y, z) and the layer of
     * cubes around it from its 26 neighbours: their own cubes if fine, else the whole block.
     */
    private void fillMicro(Chunk[] neighbours, int x, int y, int z) {
        for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int bx = x + dx;
                    int by = y + dy;
                    int bz = z + dz;
                    int i = pidx(bx, by, bz);
                    byte id = padded[i];
                    FineBlocks cubes = null;
                    int slot = -1;
                    if (id == FINE || anySoaked && soaked.get(i)) {
                        int cx = bx < 0 ? -1 : bx >= S ? 1 : 0;
                        int cy = by < 0 ? -1 : by >= S ? 1 : 0;
                        int cz = bz < 0 ? -1 : bz >= S ? 1 : 0;
                        Chunk chunk = neighbours[(cx + 1) + (cz + 1) * 3 + (cy + 1) * 9];
                        if (chunk != null) {
                            cubes = chunk.fine();
                            slot = cubes.find(Chunk.index(bx & Chunk.MASK, by & Chunk.MASK, bz & Chunk.MASK));
                        }
                        if (slot < 0) {
                            id = VoxelType.AIR.id();
                        }
                    }
                    // The cubes of this block that fall in the 6³ window.
                    int sx0 = dx < 0 ? FineBlocks.N - 1 : 0;
                    int sx1 = dx > 0 ? 0 : FineBlocks.N - 1;
                    int sy0 = dy < 0 ? FineBlocks.N - 1 : 0;
                    int sy1 = dy > 0 ? 0 : FineBlocks.N - 1;
                    int sz0 = dz < 0 ? FineBlocks.N - 1 : 0;
                    int sz1 = dz > 0 ? 0 : FineBlocks.N - 1;
                    for (int sy = sy0; sy <= sy1; sy++) {
                        for (int sz = sz0; sz <= sz1; sz++) {
                            for (int sx = sx0; sx <= sx1; sx++) {
                                byte m = slot >= 0 ? (byte) cubes.cube(slot, FineBlocks.sub(sx, sy, sz)) : id;
                                micro[midx(dx * FineBlocks.N + sx, dy * FineBlocks.N + sy, dz * FineBlocks.N + sz)] = m;
                            }
                        }
                    }
                }
            }
        }
    }

    /** As {@link #faceKey}, for a cube of {@link #micro}, with the fine block's darkness. */
    private int cubeKey(int i, int ni, int uStride, int vStride, int darkBits) {
        int cube = micro[i] & 0xFF;
        if (!VoxelType.isVisible(cube) || VoxelType.isWater(cube)) {
            return 0;
        }
        int neighbour = micro[ni] & 0xFF;
        if (VoxelType.isOpaque(neighbour)) {
            return 0;
        }
        if (!VoxelType.isOpaque(cube) && (neighbour == cube || cube == VoxelType.CLOUD.ordinal())) {
            return 0;
        }
        int ao0 = microAo(ni, -uStride, -vStride);
        int ao1 = microAo(ni, uStride, -vStride);
        int ao2 = microAo(ni, uStride, vStride);
        int ao3 = microAo(ni, -uStride, vStride);
        return (cube + 1) | ((ao0 | (ao1 << 2) | (ao2 << 4) | (ao3 << 6)) << 8) | (darkBits << 16);
    }

    private int microAo(int n, int du, int dv) {
        int side1 = VoxelType.isOpaque(micro[n + du]) ? 1 : 0;
        int side2 = VoxelType.isOpaque(micro[n + dv]) ? 1 : 0;
        if (side1 == 1 && side2 == 1) {
            return 0;
        }
        int corner = VoxelType.isOpaque(micro[n + du + dv]) ? 1 : 0;
        return 3 - side1 - side2 - corner;
    }

    /** Minimal growable long array. */
    private static final class LongList {
        long[] data;
        int size;

        LongList(int capacity) {
            data = new long[capacity];
        }

        void clear() {
            size = 0;
        }

        void add(long value) {
            if (size == data.length) {
                data = Arrays.copyOf(data, data.length * 2);
            }
            data[size++] = value;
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
