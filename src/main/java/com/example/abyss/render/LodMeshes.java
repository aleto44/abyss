package com.example.abyss.render;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.LongMap;
import com.badlogic.gdx.utils.Queue;
import com.example.abyss.world.chunk.ChunkConnectivity;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.lod.LodLayout;
import com.example.abyss.world.mesh.SectionedMeshData;

import java.util.Arrays;
import java.util.Comparator;
import java.util.function.LongPredicate;

import static org.lwjgl.opengl.GL33.*;

/**
 * GPU side of distant terrain: a mesh per coarse chunk, out of shared buffers ({@link MeshPool}), uploaded within a time budget,
 * and drawn octant by octant so nothing overlaps finer terrain.
 * <p>
 * Each coarse chunk is meshed as eight octants, and each octant covers exactly one chunk of
 * the next finer level. An octant is skipped when that finer chunk is <em>displayed</em>:
 * <ul>
 *   <li>level 0: the normal chunk is in render range, meshed and uploaded;</li>
 *   <li>coarser: the chunk is built and uploaded (it then draws its own octants), or it is a
 *       hole whose eight children are all displayed.</li>
 * </ul>
 * So while finer terrain is still loading, the coarse version fills the gap, and once it has
 * loaded the coarse octant gives way to it.
 * <p>
 * <b>Swaps fade.</b> The finer mesh doesn't replace the coarse one in a single frame: for
 * {@link WorldRenderer#FADE_SECONDS} the finer mesh shows a growing share of pixels and the
 * coarse octant the rest (the fade shader, {@code WorldShaders.FRAGMENT_FADE}). A chunk fades
 * in when it first gets geometry; an octant fades out when finer terrain covers it, which is
 * seen as an octant drawn one frame and not the next; a chunk unloaded while some of it is
 * drawn fades out before its memory is freed. The other way round, an octant fades in when the
 * finer terrain under it stops drawing (it left its level's region).
 * <p>
 * <b>Nothing leaves before its replacement is there.</b> A chunk outside its level's region keeps
 * drawing until the next coarser chunk over it has arrived (built and uploaded), and only then
 * hands over, with a fade; the near renderer does the same for normal chunks.
 * <p>
 * A side of a chunk whose neighbour is drawn by a coarser level also draws its border (see
 * {@code GreedyMesher}), so rock and caves meet the coarser terrain with faces and no holes.
 */
final class LodMeshes {

    private static final long UPLOAD_BUDGET_NANOS = 1_500_000L;
    /** With more chunks in doubt than this, all are looked through. */
    private static final int MOST_DOUBTED = 1024;

    static final class GpuLod {
        final int level;
        final long pos;
        final int originX;
        final int originY;
        final int originZ;
        /** Where its mesh lies; null while it has none. */
        MeshPool.Place place;
        int[] opaqueStart;
        int[] borderStart;
        int[] transparentStart;
        /** Quads of voxels made of smaller cubes, per octant, after {@code fineBase}. */
        int[] fineStart;
        int fineBase;
        int bytes;
        int drawMask;
        /** Where it is in its level's {@link Row}, or -1. */
        int at = -1;
        /** {@link #uncoveredOctants} and {@link #coarserSides}, right as long as they are of the layout now ({@link LodMeshes#layouts}). */
        int mask;
        int maskOf = -1;
        int sides;
        int sidesOf = -1;
        /** When it first got geometry, on the renderer's clock; long ago when it shouldn't fade in. */
        float appearAt = -1e9f;
        /** The octants drawn in frame {@link #trackFrame}, to see which ones finer terrain took over. */
        int trackMask;
        int trackFrame = -10;
        /** Octants fading out, and when each began to. */
        int fadingOut;
        final float[] fadeOutAt = new float[8];
        /** Octants fading in because coarser terrain stopped being covered, and when each began to. */
        int fadingInOctants;
        final float[] fadeInAt = new float[8];
        /** The octants that cast shadows, as far as the shadow map was told ({@link #tellCasters}), and whether their mesh is another since. */
        int casts;
        boolean remeshed;
        /** How far from the camera its middle is, squared, if it is seen through. */
        float away;

        GpuLod(int level, long pos) {
            this.level = level;
            this.pos = pos;
            int size = LodLayout.chunkSize(level);
            this.originX = ChunkPos.x(pos) * size;
            this.originY = ChunkPos.y(pos) * size;
            this.originZ = ChunkPos.z(pos) * size;
        }

        boolean hasGeometry() {
            return place != null;
        }
    }

    /**
     * The chunks of one level that have a mesh, in no order, and beside them where the middle of each is: every frame asks of all of them which
     * are in view, and that is all it wants of most.
     */
    private static final class Row {
        final float half;
        GpuLod[] lods = new GpuLod[256];
        float[] middles = new float[3 * 256];
        int size;

        Row(int level) {
            half = LodLayout.chunkSize(level) / 2f;
        }

        void add(GpuLod lod) {
            if (size == lods.length) {
                lods = Arrays.copyOf(lods, size * 2);
                middles = Arrays.copyOf(middles, size * 6);
            }
            lod.at = size;
            lods[size] = lod;
            middles[3 * size] = lod.originX + half;
            middles[3 * size + 1] = lod.originY + half;
            middles[3 * size + 2] = lod.originZ + half;
            size++;
        }

        void drop(GpuLod lod) {
            GpuLod last = lods[--size];
            lods[lod.at] = last;
            System.arraycopy(middles, 3 * size, middles, 3 * lod.at, 3);
            last.at = lod.at;
            lods[size] = null;
            lod.at = -1;
        }
    }

    private final MeshPool pool;
    private final ShadowMap shadows;
    @SuppressWarnings("unchecked")
    private final LongMap<GpuLod>[] slots = new LongMap[LodLayout.LEVELS + 1];
    @SuppressWarnings("unchecked")
    private final LongMap<SectionedMeshData>[] pending = new LongMap[LodLayout.LEVELS + 1];
    @SuppressWarnings("unchecked")
    private final Queue<Long>[] uploadOrder = new Queue[LodLayout.LEVELS + 1];
    private final Row[] rows = new Row[LodLayout.LEVELS + 1];
    private final Array<GpuLod> visible = new Array<>(false, 2048);
    /** Those of them that are seen through in part, the furthest first. */
    private final Array<GpuLod> clear = new Array<>(true, 256);
    /** Visible chunks still fading in, and chunks with octants fading out (unloaded ones too). */
    private final Array<GpuLod> fadingIn = new Array<>(false, 256);
    private final Array<GpuLod> fadingOut = new Array<>(false, 256);
    /** Unloaded chunks whose octants are still fading out; freed once they have. */
    private final Array<GpuLod> dying = new Array<>(false, 256);
    private boolean fades = true;
    /** The renderer's clock this frame, in seconds. */
    private float now;
    private LongPredicate l0Displayed = pos -> false;
    private LongPredicate l0Uploaded = pos -> false;
    private LodLayout layout;
    private int layoutVersion;
    /** Counts them. */
    private int layouts;
    private int frame;
    /** Counts what may change which octants are drawn: a mesh that came or went, here or among the normal chunks, and another layout. */
    private int changes;
    /** Chunks of which others may be drawn than the shadow map was told, or gone since; or all of them. */
    private final Array<GpuLod> doubted = new Array<>(false, 256);
    private boolean allDoubted = true;

    /** Counted into {@code WorldRenderer.events}. */
    final int[] events = new int[16];
    long gpuBytes;
    final long[] gpuBytesByLevel = new long[LodLayout.LEVELS + 1];
    int gpuChunks;
    int drawnChunks;
    int shadowDrawCalls;
    long shadowQuads;
    int uploadsThisFrame;

    /** @param indexBuffer of quads */
    LodMeshes(int indexBuffer, ShadowMap shadows) {
        pool = new MeshPool(indexBuffer);
        this.shadows = shadows;
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            slots[level] = new LongMap<>(2048);
            rows[level] = new Row(level);
            pending[level] = new LongMap<>();
            uploadOrder[level] = new Queue<>();
        }
    }

    void setLayout(LodLayout layout) {
        if (layout != this.layout || layout.version() != layoutVersion) {
            layoutVersion = layout.version();
            layouts++;
            changes++;
            allDoubted = true;
        }
        this.layout = layout;
    }

    /**
     * A mesh has come or gone at a place, here or (at level 0) among the normal chunks. Which octants of a chunk are drawn, and at which of its
     * sides coarser terrain begins, takes many lookups to work out, so it is kept, and only forgotten for those that this mesh has a say in:
     * itself, the coarser chunks over it up to the first that is there itself, whatever is in it, the finer ones in it, which make way for it, and those beside any of these.
     */
    void changed(int level, long pos) {
        changes++;
        int x = ChunkPos.x(pos);
        int y = ChunkPos.y(pos);
        int z = ChunkPos.z(pos);
        if (level > 0) {
            GpuLod itself = slots[level].get(pos);
            if (itself != null) {
                doubt(itself);
            }
            doubtBeside(level, x, y, z);
        }
        for (int o = 0; level > 1 && o < 8; o++) {
            int cx = 2 * x + (o & 1);
            int cy = 2 * y + ((o >> 1) & 1);
            int cz = 2 * z + ((o >> 2) & 1);
            GpuLod in = slots[level - 1].get(ChunkPos.pack(cx, cy, cz));
            if (in != null) {
                doubt(in);
                doubtBeside(level - 1, cx, cy, cz);
            }
        }
        for (int over = level + 1; over <= LodLayout.LEVELS; over++) {
            x = Math.floorDiv(x, 2);
            y = Math.floorDiv(y, 2);
            z = Math.floorDiv(z, 2);
            GpuLod lod = slots[over].get(ChunkPos.pack(x, y, z));
            if (lod != null) {
                doubt(lod);
                break;
            }
            doubtBeside(over, x, y, z);
        }
    }

    private void doubt(GpuLod lod) {
        lod.maskOf = -1;
        if (!allDoubted) {
            doubted.add(lod);
            allDoubted = doubted.size > MOST_DOUBTED;
        }
    }

    private void doubtBeside(int level, int x, int y, int z) {
        for (int[] step : ChunkConnectivity.FACE_DIRS) {
            GpuLod lod = slots[level].get(ChunkPos.pack(x + step[0], y + step[1], z + step[2]));
            if (lod != null) {
                lod.sidesOf = -1;
            }
        }
    }

    /** Another number whenever what is drawn at which level may be other than before. */
    int changes() {
        return changes;
    }

    /** Tells the shadow map where what casts the sun's shadows is other than it was. */
    void tellCasters() {
        if (allDoubted) {
            for (int level = 1; level <= LodLayout.LEVELS; level++) {
                for (int i = 0; i < rows[level].size; i++) {
                    tellCaster(rows[level].lods[i]);
                }
            }
        } else {
            for (int i = 0; i < doubted.size; i++) {
                if (doubted.get(i).at >= 0) {
                    tellCaster(doubted.get(i));
                }
            }
        }
        allDoubted = false;
        doubted.clear();
    }

    private void tellCaster(GpuLod lod) {
        int casts = lod.opaqueStart[8] > 0 ? drawnOctants(lod) : 0;
        if (casts != lod.casts || lod.remeshed && casts != 0) {
            touch(lod);
        }
        lod.casts = casts;
        lod.remeshed = false;
    }

    private void touch(GpuLod lod) {
        if (shadows.light() == ShadowMap.SUN) {
            float half = LodLayout.chunkSize(lod.level) / 2f;
            shadows.touch(lod.originX + half, lod.originY + half, lod.originZ + half, half * 1.7321f);
        }
    }

    /** Whether swaps fade; off for captured pictures, which must not catch one halfway. */
    void setFades(boolean fades) {
        this.fades = fades;
    }

    /** Whether any swap was still fading in the last frame drawn. */
    boolean hasFades() {
        return fadingIn.size > 0 || fadingOut.size > 0 || dying.size > 0;
    }

    void setL0Displayed(LongPredicate l0Displayed) {
        this.l0Displayed = l0Displayed;
    }

    /** Whether a normal chunk has a mesh on the GPU, in range or not. */
    void setL0Uploaded(LongPredicate l0Uploaded) {
        this.l0Uploaded = l0Uploaded;
    }

    int pendingCount() {
        int total = 0;
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            total += pending[level].size;
        }
        return total;
    }

    // ------------------------------------------------------------------
    // Mesh arrival
    // ------------------------------------------------------------------

    void accept(int level, long pos, SectionedMeshData mesh) {
        if (mesh.isEmpty()) {
            events[12]++;
            pending[level].remove(pos);
            delete(level, pos);
            slots[level].put(pos, new GpuLod(level, pos));
            changed(level, pos);
            return;
        }
        boolean alreadyQueued = pending[level].put(pos, mesh) != null;
        if (!alreadyQueued) {
            uploadOrder[level].addLast(pos);
        }
    }

    void remove(int level, long pos) {
        pending[level].remove(pos);
        GpuLod lod = slots[level].remove(pos);
        if (lod == null) {
            return;
        }
        gone(lod);
        lod.fadingInOctants = 0;
        // Drawn in the last frame: what was on screen fades out instead of vanishing.
        if (fades && lod.hasGeometry() && lod.trackFrame >= frame - 1) {
            startFadeOut(lod, lod.trackMask & ~lod.fadingOut);
        }
        if (lod.fadingOut != 0) {
            dying.add(lod);
            events[8]++;
        } else {
            release(lod);
            events[9]++;
        }
    }

    private void delete(int level, long pos) {
        GpuLod lod = slots[level].remove(pos);
        if (lod != null) {
            gone(lod);
            release(lod);
        }
    }

    private void gone(GpuLod lod) {
        changed(lod.level, lod.pos);
        if (lod.at >= 0) {
            rows[lod.level].drop(lod);
        }
        if (lod.casts != 0) {
            touch(lod);
            lod.casts = 0;
        }
    }

    private void release(GpuLod lod) {
        if (lod.hasGeometry()) {
            pool.free(lod.place);
            gpuBytes -= lod.bytes;
            gpuBytesByLevel[lod.level] -= lod.bytes;
            gpuChunks--;
            lod.place = null;
        }
    }

    private void startFadeOut(GpuLod lod, int octants) {
        for (int o = 0; o < 8; o++) {
            if ((octants & (1 << o)) != 0) {
                lod.fadeOutAt[o] = now;
            }
        }
        lod.fadingOut |= octants;
        events[11] += Integer.bitCount(octants);
    }

    private void startFadeIn(GpuLod lod, int octants) {
        for (int o = 0; o < 8; o++) {
            if ((octants & (1 << o)) != 0) {
                // Taking back an octant still fading out picks up where that fade had got to.
                lod.fadeInAt[o] = (lod.fadingOut & (1 << o)) != 0
                        ? now - (1f - progress(lod.fadeOutAt[o])) * WorldRenderer.FADE_SECONDS
                        : now;
            }
        }
        lod.fadingInOctants |= octants;
        events[10] += Integer.bitCount(octants);
    }

    private void expireFadeIn(GpuLod lod) {
        for (int o = 0; o < 8; o++) {
            if ((lod.fadingInOctants & (1 << o)) != 0 && now - lod.fadeInAt[o] >= WorldRenderer.FADE_SECONDS) {
                lod.fadingInOctants &= ~(1 << o);
            }
        }
    }

    /** Clears the octants that have finished fading out. */
    private void expireFadeOut(GpuLod lod) {
        for (int o = 0; o < 8; o++) {
            if ((lod.fadingOut & (1 << o)) != 0 && now - lod.fadeOutAt[o] >= WorldRenderer.FADE_SECONDS) {
                lod.fadingOut &= ~(1 << o);
            }
        }
    }

    /** Uploads queued meshes, finest level first, until the time budget runs out. */
    void uploadPending(float now) {
        this.now = now;
        uploadsThisFrame = 0;
        long start = System.nanoTime();
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            Queue<Long> order = uploadOrder[level];
            while (!order.isEmpty()) {
                if (System.nanoTime() - start >= UPLOAD_BUDGET_NANOS) {
                    return;
                }
                long pos = order.removeFirst();
                SectionedMeshData mesh = pending[level].remove(pos);
                if (mesh != null) {
                    upload(level, pos, mesh);
                    uploadsThisFrame++;
                }
            }
        }
    }

    private void upload(int level, long pos, SectionedMeshData mesh) {
        GpuLod lod = slots[level].get(pos);
        if (lod == null || !lod.hasGeometry()) {
            lod = new GpuLod(level, pos);
            slots[level].put(pos, lod);
            rows[level].add(lod);
            gpuChunks++;
            lod.appearAt = fades ? now : -1e9f;
            events[6]++;
        } else {
            events[7]++;
            pool.free(lod.place);
        }
        lod.place = pool.put(mesh.vertices(), lod.originX, lod.originY, lod.originZ, 1 << level);
        gpuBytes += mesh.byteSize() - lod.bytes;
        gpuBytesByLevel[level] += mesh.byteSize() - lod.bytes;
        lod.bytes = mesh.byteSize();
        lod.opaqueStart = mesh.opaqueStart();
        lod.borderStart = mesh.borderStart();
        lod.transparentStart = mesh.transparentStart();
        lod.fineStart = mesh.fineStart();
        lod.fineBase = mesh.fineBase();
        lod.remeshed = true;
        changed(level, pos);
    }

    // ------------------------------------------------------------------
    // Coverage
    // ------------------------------------------------------------------

    /** Whether a chunk at {@code level} is fully drawn by itself or finer levels. */
    private boolean isDisplayed(int level, int x, int y, int z) {
        if (level == 0) {
            return l0Displayed.test(ChunkPos.pack(x, y, z));
        }
        if (slots[level].containsKey(ChunkPos.pack(x, y, z))) {
            return true;
        }
        // Before the first frame there is no layout, and nothing is on screen.
        return layout != null && layout.inHole(level, x, y, z) && childrenDisplayed(level, x, y, z);
    }

    private boolean childrenDisplayed(int level, int x, int y, int z) {
        for (int o = 0; o < 8; o++) {
            if (!isDisplayed(level - 1, 2 * x + (o & 1), 2 * y + ((o >> 1) & 1), 2 * z + ((o >> 2) & 1))) {
                return false;
            }
        }
        return true;
    }

    /** Whether everything inside a coarse chunk is drawn by finer levels. */
    boolean isCoveredByFiner(int level, long pos) {
        return childrenDisplayed(level, ChunkPos.x(pos), ChunkPos.y(pos), ChunkPos.z(pos));
    }

    /** Bit o set when octant o is not drawn by the finer level and must be drawn here. */
    private int uncoveredOctants(GpuLod lod) {
        int x = ChunkPos.x(lod.pos) * 2;
        int y = ChunkPos.y(lod.pos) * 2;
        int z = ChunkPos.z(lod.pos) * 2;
        int finer = lod.level - 1;
        int mask = 0;
        for (int o = 0; o < 8; o++) {
            int cx = x + (o & 1);
            int cy = y + ((o >> 1) & 1);
            int cz = z + ((o >> 2) & 1);
            boolean covered = layout.inRegion(finer, cx, cy, cz) && isDisplayed(finer, cx, cy, cz);
            if (!covered) {
                mask |= 1 << o;
            }
        }
        return mask;
    }

    // ------------------------------------------------------------------
    // Drawing
    // ------------------------------------------------------------------

    /** {@link #uncoveredOctants} of a chunk that draws itself, else none. */
    private int drawnOctants(GpuLod lod) {
        if (lod.maskOf != layouts) {
            int x = ChunkPos.x(lod.pos);
            int y = ChunkPos.y(lod.pos);
            int z = ChunkPos.z(lod.pos);
            lod.mask = draws(lod.level, x, y, z) ? uncoveredOctants(lod) : 0;
            lod.maskOf = layouts;
        }
        return lod.mask;
    }

    /**
     * Whether a chunk that is displayed draws itself: inside its level's region always, outside
     * it only until the coarser chunk over it has arrived to take over.
     */
    private boolean draws(int level, int x, int y, int z) {
        if (layout.inRegion(level, x, y, z)) {
            return isDisplayed(level, x, y, z);
        }
        if (level == LodLayout.LEVELS || hasArrived(level + 1, Math.floorDiv(x, 2), Math.floorDiv(y, 2), Math.floorDiv(z, 2))) {
            return false;
        }
        return level == 0 ? l0Uploaded.test(ChunkPos.pack(x, y, z)) : slots[level].containsKey(ChunkPos.pack(x, y, z));
    }

    /** Whether a coarse chunk has been built and uploaded (or turned out empty). */
    boolean hasArrived(int level, int x, int y, int z) {
        return slots[level].containsKey(ChunkPos.pack(x, y, z));
    }

    /** Bit d set when the neighbour on side d is drawn by a coarser level, not by this one. */
    private int coarserSides(GpuLod lod) {
        if (lod.level == LodLayout.LEVELS) {
            return 0;
        }
        if (lod.sidesOf == layouts) {
            return lod.sides;
        }
        int x = ChunkPos.x(lod.pos);
        int y = ChunkPos.y(lod.pos);
        int z = ChunkPos.z(lod.pos);
        int sides = 0;
        for (int d = 0; d < 6; d++) {
            int[] step = ChunkConnectivity.FACE_DIRS[d];
            if (!draws(lod.level, x + step[0], y + step[1], z + step[2])) {
                sides |= 1 << d;
            }
        }
        lod.sides = sides;
        lod.sidesOf = layouts;
        return sides;
    }

    /**
     * Picks the coarse chunks to draw this frame, finest level first: whole ones, ones fading in
     * and ones with octants fading out.
     */
    void collectVisible(Camera camera, float now) {
        this.now = now;
        visible.clear();
        fadingIn.clear();
        fadingOut.clear();
        frame++;
        float x = camera.position.x;
        float y = camera.position.y;
        float z = camera.position.z;
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            Row row = rows[level];
            for (int i = 0; i < row.size; i++) {
                if (camera.sees(row.middles[3 * i] - x, row.middles[3 * i + 1] - y, row.middles[3 * i + 2] - z, row.half)) {
                    collect(row.lods[i]);
                }
            }
        }
        for (int i = dying.size - 1; i >= 0; i--) {
            GpuLod lod = dying.get(i);
            expireFadeOut(lod);
            if (lod.fadingOut == 0) {
                release(lod);
                dying.removeIndex(i);
            } else if (inFrustum(lod, camera)) {
                fadingOut.add(lod);
            }
        }
    }

    /** A chunk in view, to be drawn whole, fading or not at all. */
    private void collect(GpuLod lod) {
        int mask = drawnOctants(lod);
        // Octants drawn last frame and covered now: finer terrain took them over.
        boolean appearing = lod.appearAt > now - WorldRenderer.FADE_SECONDS;
        if (fades && lod.trackFrame == frame - 1) {
            startFadeOut(lod, lod.trackMask & ~mask);
            // Octants uncovered since the last frame: the finer terrain under them left.
            if (!appearing) {
                startFadeIn(lod, mask & ~lod.trackMask);
            }
        }
        lod.fadingOut &= ~mask;
        lod.fadingInOctants &= mask;
        expireFadeOut(lod);
        expireFadeIn(lod);
        lod.trackMask = mask;
        lod.trackFrame = frame;
        if (lod.fadingOut != 0 || lod.fadingInOctants != 0) {
            fadingOut.add(lod);
        }
        if (appearing) {
            lod.drawMask = mask;
            if (mask != 0) {
                fadingIn.add(lod);
            }
            return;
        }
        lod.drawMask = mask & ~lod.fadingInOctants;
        if (lod.drawMask != 0) {
            visible.add(lod);
        }
    }

    private static boolean inFrustum(GpuLod lod, Camera camera) {
        float half = LodLayout.chunkSize(lod.level) / 2f;
        float cx = lod.originX + half - camera.position.x;
        float cy = lod.originY + half - camera.position.y;
        float cz = lod.originZ + half - camera.position.z;
        return camera.sees(cx, cy, cz, half);
    }

    /** How far along a fade that began at {@code start} is, 0..1. */
    private float progress(float start) {
        return Math.min(1f, Math.max(0f, (now - start) / WorldRenderer.FADE_SECONDS));
    }

    /**
     * Draws the fading chunks' and octants' opaque quads (or, with {@code transparent}, their
     * see-through ones) with the fade shader, whose {@code u_fade} is at {@code uFade}.
     */
    void drawFades(int uScale, int uFade, boolean transparent) {
        pool.unbound();
        for (int i = 0; i < fadingIn.size; i++) {
            GpuLod lod = fadingIn.get(i);
            if (transparent && lod.transparentStart[8] == 0) {
                continue;
            }
            glUniform2f(uFade, progress(lod.appearAt), 1f);
            if (transparent) {
                addRuns(lod, lod.drawMask, lod.transparentStart, lod.borderStart[6], true);
            } else {
                addRuns(lod, lod.drawMask, lod.opaqueStart, 0, true);
                addBorders(lod, coarserSides(lod), true);
                drawFineNow(lod, lod.drawMask, uScale);
            }
        }
        for (int i = 0; i < fadingOut.size; i++) {
            GpuLod lod = fadingOut.get(i);
            int[] start = transparent ? lod.transparentStart : lod.opaqueStart;
            boolean cubes = !transparent && lod.fineStart[8] > 0;
            if (start[8] == 0 && !cubes) {
                continue;
            }
            for (int o = 0; o < 8; o++) {
                if (start[o + 1] == start[o] && !(cubes && lod.fineStart[o + 1] > lod.fineStart[o])) {
                    continue;
                }
                if ((lod.fadingOut & (1 << o)) != 0) {
                    glUniform2f(uFade, progress(lod.fadeOutAt[o]), 0f);
                    addRuns(lod, 1 << o, start, transparent ? lod.borderStart[6] : 0, true);
                    if (cubes) {
                        drawFineNow(lod, 1 << o, uScale);
                    }
                } else if ((lod.fadingInOctants & (1 << o)) != 0 && (lod.trackMask & (1 << o)) != 0) {
                    glUniform2f(uFade, progress(lod.fadeInAt[o]), 1f);
                    addRuns(lod, 1 << o, start, transparent ? lod.borderStart[6] : 0, true);
                    if (cubes) {
                        drawFineNow(lod, 1 << o, uScale);
                    }
                }
            }
        }
    }

    /** Draws what is in view with the program in use, which takes meshes out of a pool and has 1 at {@code uScale}. */
    void drawOpaque(int uScale) {
        pool.calls = 0;
        pool.quads = 0;
        drawnChunks = visible.size;
        for (int i = 0; i < visible.size; i++) {
            GpuLod lod = visible.get(i);
            if (i > 0 && lod.level != visible.get(i - 1).level) {
                pool.draw(); // the nearer levels first: they hide much of the others
            }
            addRuns(lod, lod.drawMask, lod.opaqueStart, 0, false);
            addBorders(lod, coarserSides(lod), false);
        }
        pool.draw();
        for (int i = 0; i < visible.size; i++) {
            GpuLod lod = visible.get(i);
            addRuns(lod, lod.drawMask, lod.fineStart, lod.fineBase, false);
        }
        glUniform1f(uScale, WorldRenderer.FINE_SCALE);
        pool.draw();
        glUniform1f(uScale, 1f);
    }

    /** Whether any water in view is to be drawn, whole or fading. */
    boolean seesWater() {
        for (int i = 0; i < visible.size; i++) {
            if (visible.get(i).transparentStart[8] != 0) {
                return true;
            }
        }
        return hasFades();
    }

    /** The same for what is seen through, the furthest first. */
    void drawTransparent(Camera camera) {
        clear.clear();
        for (int i = 0; i < visible.size; i++) {
            GpuLod lod = visible.get(i);
            if (lod.transparentStart[8] != 0) {
                Row row = rows[lod.level];
                lod.away = camera.position.dst2(row.middles[3 * lod.at], row.middles[3 * lod.at + 1], row.middles[3 * lod.at + 2]);
                clear.add(lod);
            }
        }
        clear.sort(FURTHEST_FIRST);
        inTurn = true;
        for (int i = 0; i < clear.size; i++) {
            GpuLod lod = clear.get(i);
            addRuns(lod, lod.drawMask, lod.transparentStart, lod.borderStart[6], false);
        }
        inTurn = false;
        pool.draw();
    }

    /** What is coarser is further off. */
    private static final Comparator<GpuLod> FURTHEST_FIRST = (a, b) -> a.level != b.level ? b.level - a.level : Float.compare(b.away, a.away);

    /** Calls made for the frame so far, but for the shadows', and quads drawn. */
    int drawCalls() {
        return pool.calls;
    }

    long drawnQuads() {
        return pool.quads;
    }

    /**
     * Draws the opaque octants not covered by finer terrain of every
     * coarse chunk that touches shadow cascade {@code cascade}, into the bound shadow map.
     */
    void drawShadowCasters(Camera camera, ShadowMap shadows, int cascade) {
        if (layout == null) {
            return;
        }
        int calls = pool.calls;
        long quads = pool.quads;
        float x = camera.position.x;
        float y = camera.position.y;
        float z = camera.position.z;
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            Row row = rows[level];
            float radius = row.half * 1.7321f;
            for (int i = 0; i < row.size; i++) {
                if (!shadows.touches(cascade, row.middles[3 * i] - x, row.middles[3 * i + 1] - y, row.middles[3 * i + 2] - z, radius)) {
                    continue;
                }
                GpuLod lod = row.lods[i];
                int mask = lod.opaqueStart[8] == 0 ? 0 : drawnOctants(lod);
                if (mask != 0) {
                    addRuns(lod, mask, lod.opaqueStart, 0, false);
                }
            }
        }
        pool.draw();
        shadowDrawCalls += pool.calls - calls;
        shadowQuads += pool.quads - quads;
    }

    /** Adds the borders of the sides set in {@code sides}, merging neighbouring ones. */
    private void addBorders(GpuLod lod, int sides, boolean now) {
        int[] borderStart = lod.borderStart;
        int d = 0;
        while (d < 6) {
            if ((sides & (1 << d)) == 0) {
                d++;
                continue;
            }
            int end = d;
            while (end < 6 && (sides & (1 << end)) != 0) {
                end++;
            }
            add(lod, borderStart[d], borderStart[end], now);
            d = end;
        }
    }

    /** Whether what is added is seen through, and has to be drawn in just that order. */
    private boolean inTurn;

    private void add(GpuLod lod, int start, int end, boolean now) {
        if (now) {
            pool.drawNow(lod.place, start, end);
        } else if (inTurn) {
            pool.addInTurn(lod.place, start, end);
        } else {
            pool.add(lod.place, start, end);
        }
    }

    /** Adds each run of consecutive set octants as one piece, or draws it at once. */
    private void addRuns(GpuLod lod, int mask, int[] start, int quadBase, boolean now) {
        int o = 0;
        while (o < 8) {
            if ((mask & (1 << o)) == 0) {
                o++;
                continue;
            }
            int end = o;
            while (end < 8 && (mask & (1 << end)) != 0) {
                end++;
            }
            add(lod, quadBase + start[o], quadBase + start[end], now);
            o = end;
        }
    }

    /** Draws a chunk's quads counted in quarter voxels at once. */
    private void drawFineNow(GpuLod lod, int mask, int uScale) {
        if (lod.fineStart[8] == 0) {
            return;
        }
        glUniform1f(uScale, WorldRenderer.FINE_SCALE);
        addRuns(lod, mask, lod.fineStart, lod.fineBase, true);
        glUniform1f(uScale, 1f);
    }

    void dispose() {
        dying.clear();
        for (int level = 1; level <= LodLayout.LEVELS; level++) {
            slots[level].clear();
            pending[level].clear();
        }
        pool.dispose();
    }
}
