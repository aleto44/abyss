package com.example.abyss.render;

import com.example.abyss.model.FineModel;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.gen.FineShapes;
import com.example.abyss.world.voxel.VoxelType;
import com.example.abyss.world.water.OceaniaSea;
import com.example.abyss.world.water.Rafts;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.example.abyss.world.gen.GridGenerator.mix;
import static com.example.abyss.world.gen.GridGenerator.unit;

/**
 * Oceania's floating log rafts ({@link Rafts}), riding the waves: every frame each log in reach
 * is set at the water's height under it and tipped along its length with the swell
 * ({@link Rafts#pose}), and drawn as models ({@link ModelRenderer}) in the world's light.
 * <p>
 * A log is put together from a few shared shapes rather than a model of its own, so the rafts
 * of a whole sea cost a handful of meshes: radii come in {@value #RADII} sizes and lengths in
 * tens of blocks. Near the camera (within {@value #NEAR} blocks) a log is smooth, in quarter
 * cubes like the terrain's fine blocks: straight lengths of trunk, a rounded end at each side
 * and clumps of mushrooms on top, every piece turned about the log's middle so they move as one.
 * Further off it is one model in whole-block cubes, as distant terrain would draw it.
 */
final class RaftRenderer {

    /** Logs closer than this (to their nearest point) are drawn smooth, with their mushrooms. */
    static final float NEAR = 160f;
    /** Logs further than this are not drawn. */
    static final float FAR = 1500f;
    static final int RADII = Rafts.RADII;
    /** Longest straight piece of a smooth log, blocks. */
    private static final int PIECE = 40;
    /** Mushroom clumps per radius. */
    private static final int CLUMPS = 4;
    /** Half the width of a clump's model, blocks. */
    private static final int CLUMP_HALF = Rafts.CLUMP_HALF;
    private final float[] clumpAlong = new float[Rafts.MAX_CLUMPS];
    private final int[] clumpHash = new int[Rafts.MAX_CLUMPS];
    private static final int QUARTER = 4;
    /** How close to the height of their sea one comes before their shapes are made. */
    private static final float SOON = 6000f;

    private final Rafts rafts;
    private final ModelRenderer models;
    /** Made and meshed by a thread of their own when one comes near their sea, or here if one is wanted before. */
    private final Map<Integer, FineModel> shapes = new ConcurrentHashMap<>();
    private boolean making;
    private final List<Rafts.Log> logs = new ArrayList<>();
    private final float[] pose = new float[2];
    private float gatheredX = Float.NaN;
    private float gatheredZ = Float.NaN;
    private float updatedTime = Float.NaN;
    private float updatedX;
    private float updatedY;
    private float updatedZ;

    RaftRenderer(long seed, Movers movers) {
        rafts = new Rafts(seed);
        models = new ModelRenderer(movers);
    }

    /** What pushes them about. */
    void wake(Rafts.Wake wake) {
        rafts.wake = wake;
    }

    /** Places the rafts for this frame, and adds them to its movers. */
    void gather(Camera camera, Air air) {
        update(camera, air);
        models.gather(camera);
    }

    private void update(Camera camera, Air air) {
        float cx = camera.position.x;
        float cy = camera.position.y;
        float cz = camera.position.z;
        float seconds = air.drawTime();
        if (seconds == updatedTime && cx == updatedX && cy == updatedY && cz == updatedZ) {
            return;
        }
        updatedTime = seconds;
        updatedX = cx;
        updatedY = cy;
        updatedZ = cz;
        List<ModelRenderer.Instance> out = models.instances();
        out.clear();
        if (!making && Math.abs(cy - OceaniaSea.LEVEL) < SOON) {
            making = true;
            Thread maker = new Thread(this::makeShapes, "rafts");
            maker.setDaemon(true);
            maker.setPriority(Thread.MIN_PRIORITY);
            maker.start();
        }
        if (Math.abs(cy - OceaniaSea.LEVEL) > FAR) {
            return;
        }
        if (Float.isNaN(gatheredX) || Math.abs(cx - gatheredX) > 150f || Math.abs(cz - gatheredZ) > 150f) {
            logs.clear();
            rafts.floatingNear(cx, cz, FAR + 300f, logs);
            gatheredX = cx;
            gatheredZ = cz;
        }
        float strength = OceaniaSea.strength(air.wind, seconds);
        for (Rafts.Log place : logs) {
            Rafts.Log log = rafts.now(place, seconds);
            float dx = log.x() - cx;
            float dz = log.z() - cz;
            float centre = (float) Math.sqrt(dx * dx + dz * dz);
            float half = 0.5f * log.length();
            float reach = half + log.radius();
            if (centre - reach > FAR) {
                continue;
            }
            Rafts.pose(log, seconds, strength, pose);
            if (!camera.frustum.sphereInFrustum(dx, pose[0] - cy, dz, reach)) {
                continue;
            }
            float along = Math.max(-half, Math.min(half, -(dx * log.dirX() + dz * log.dirZ())));
            float nx = log.x() + along * log.dirX() - cx;
            float nz = log.z() + along * log.dirZ() - cz;
            float ny = pose[0] + pose[1] * along - cy;
            boolean near = nx * nx + ny * ny + nz * nz < NEAR * NEAR;
            float yaw = (float) Math.toDegrees(log.angle());
            float tilt = (float) Math.toDegrees(Math.atan(pose[1]));
            if (near) {
                addSmooth(out, log, pose[0], yaw, tilt);
            } else {
                addBlocky(out, log, pose[0], yaw, tilt);
            }
        }
    }

    /** Has them drawn. */
    void show(Camera camera) {
        models.show(camera, FAR + 120f);
    }

    /** Has those within so many blocks cast their shadows into a cascade. */
    void cast(ShadowMap shadows, int cascade, float distance) {
        models.cast(shadows, cascade, distance);
    }

    // ------------------------------------------------------------------ placing pieces

    static int radiusIndex(float radius) {
        return Rafts.radiusIndex(radius);
    }

    static float radius(int index) {
        return Rafts.radius(index);
    }

    /** The log's length in whole tens of blocks, 60 to 200. */
    static int length(float length) {
        return Rafts.length(length);
    }

    private ModelRenderer.Instance place(List<ModelRenderer.Instance> out, FineModel model, Rafts.Log log, float y,
                                         float yaw, float tilt, float px, float py, float pz, float scale) {
        ModelRenderer.Instance in = new ModelRenderer.Instance(model, log.x(), y, log.z(), yaw);
        in.tilt = tilt;
        in.pivotX = px;
        in.pivotY = py;
        in.pivotZ = pz;
        in.scale = scale;
        out.add(in);
        return in;
    }

    private void addBlocky(List<ModelRenderer.Instance> out, Rafts.Log log, float y, float yaw, float tilt) {
        int ri = radiusIndex(log.radius());
        int len = length(log.length());
        int d = (int) Math.ceil(radius(ri));
        place(out, blocky(ri, len), log, y, yaw, tilt, d + len * 0.5f, d, d, 1f);
    }

    private void addSmooth(List<ModelRenderer.Instance> out, Rafts.Log log, float y, float yaw, float tilt) {
        int ri = radiusIndex(log.radius());
        int len = length(log.length());
        int d = cubesAcross(ri);
        float scale = 1f / QUARTER;
        // Straight pieces from end to end, each placed by where it starts along the log.
        for (int start = 0; start < len; start += PIECE) {
            int piece = Math.min(PIECE, len - start);
            float x0 = start - len * 0.5f;
            place(out, piece(ri, piece), log, y, yaw, tilt, -x0 * QUARTER, d, d, scale);
        }
        place(out, end(ri, true), log, y, yaw, tilt, -len * 0.5f * QUARTER, d, d, scale);
        place(out, end(ri, false), log, y, yaw, tilt, d + len * 0.5f * QUARTER, d, d, scale);
        // Mushrooms feeding on it: a few clumps along the top.
        int n = Rafts.clumps(log, clumpAlong, clumpHash);
        for (int m = 0; m < n; m++) {
            int hm = clumpHash[m];
            float t = clumpAlong[m];
            int variant = (hm >>> 28) & (CLUMPS - 1);
            float c = CLUMP_HALF * QUARTER;
            place(out, clump(ri, variant), log, y, yaw, tilt, c - t * QUARTER, 0f, c, scale);
        }
    }

    // ------------------------------------------------------------------ the shared shapes

    /** Quarter cubes from a smooth log's axis to its side, rounded up. */
    private static int cubesAcross(int ri) {
        return (int) Math.ceil(radius(ri) * QUARTER);
    }

    private FineModel blocky(int ri, int len) {
        return shape(BLOCKY, ri, len);
    }

    private FineModel piece(int ri, int len) {
        return shape(SMOOTH, ri, len);
    }

    private FineModel end(int ri, boolean plusX) {
        return shape(END, ri, plusX ? 1 : 0);
    }

    private FineModel clump(int ri, int variant) {
        return shape(CLUMP, ri, variant);
    }

    private static final int BLOCKY = 0;
    private static final int SMOOTH = 1;
    private static final int END = 2;
    private static final int CLUMP = 3;

    /** Every shape there is: some hundred, a second's work, most of it for the smooth logs and their mushrooms. */
    private void makeShapes() {
        for (int ri = 0; ri < RADII; ri++) {
            for (int len = length(0f); len <= length(1000f); len += 10) {
                shape(BLOCKY, ri, len);
            }
        }
        for (int ri = 0; ri < RADII; ri++) {
            for (int len = 10; len <= PIECE; len += 10) {
                shape(SMOOTH, ri, len);
            }
            shape(END, ri, 0);
            shape(END, ri, 1);
            for (int variant = 0; variant < CLUMPS; variant++) {
                shape(CLUMP, ri, variant);
            }
        }
    }

    /** Never waits for the other thread: at worst both make the same one. */
    private FineModel shape(int kind, int ri, int n) {
        int key = (kind * RADII + ri) * 1024 + n;
        FineModel shape = shapes.get(key);
        if (shape == null) {
            shape = switch (kind) {
                case BLOCKY -> buildBlocky(ri, n);
                case SMOOTH -> buildPiece(ri, n);
                case END -> buildEnd(ri, n == 1);
                default -> buildClump(ri, n);
            };
            shape.mesh();
            FineModel first = shapes.putIfAbsent(key, shape);
            shape = first == null ? shape : first;
        }
        return shape;
    }

    /** The whole log in block cubes: a rod with rounded ends, its axis along x. */
    static FineModel buildBlocky(int ri, int len) {
        float r = radius(ri);
        int d = (int) Math.ceil(r);
        FineModel.Builder b = FineModel.builderInCubes("raft-log", len + 2 * d, 2 * d, 2 * d);
        for (int y = 0; y < 2 * d; y++) {
            for (int z = 0; z < 2 * d; z++) {
                for (int x = 0; x < len + 2 * d; x++) {
                    float px = x + 0.5f - d;
                    float along = px < 0 ? px : Math.max(0f, px - len);
                    float py = y + 0.5f - d;
                    float pz = z + 0.5f - d;
                    if (along * along + py * py + pz * pz < r * r) {
                        b.box(x, y, z, x + 1, y + 1, z + 1, VoxelType.WOOD);
                    }
                }
            }
        }
        return b.build();
    }

    /** A straight length of smooth log, {@code len} blocks, its axis along x. */
    static FineModel buildPiece(int ri, int len) {
        float r = radius(ri) * QUARTER;
        int d = cubesAcross(ri);
        FineModel.Builder b = FineModel.builderInCubes("raft-piece", len * QUARTER, 2 * d, 2 * d);
        for (int y = 0; y < 2 * d; y++) {
            for (int z = 0; z < 2 * d; z++) {
                float py = y + 0.5f - d;
                float pz = z + 0.5f - d;
                if (py * py + pz * pz < r * r) {
                    b.box(0, y, z, len * QUARTER, y + 1, z + 1, VoxelType.WOOD);
                }
            }
        }
        return b.build();
    }

    /** A smooth log's rounded end: half a ball, out along +x (or -x) from the end of its length. */
    static FineModel buildEnd(int ri, boolean plusX) {
        float r = radius(ri) * QUARTER;
        int d = cubesAcross(ri);
        FineModel.Builder b = FineModel.builderInCubes("raft-end", d, 2 * d, 2 * d);
        for (int y = 0; y < 2 * d; y++) {
            for (int z = 0; z < 2 * d; z++) {
                for (int x = 0; x < d; x++) {
                    float px = plusX ? x + 0.5f : d - (x + 0.5f);
                    float py = y + 0.5f - d;
                    float pz = z + 0.5f - d;
                    if (px * px + py * py + pz * pz < r * r) {
                        b.box(x, y, z, x + 1, y + 1, z + 1, VoxelType.WOOD);
                    }
                }
            }
        }
        return b.build();
    }

    /**
     * A clump of mushrooms on a log's top: a big one with small ones round it, only where they
     * stand above the log (so no cube is both). The model's bottom is the log's axis, its
     * middle the big one's foot.
     */
    static FineModel buildClump(int ri, int variant) {
        float r = radius(ri);
        int h = mix(0x3A5E, ri, variant);
        float cap = 1.5f + 2f * unit(h, 20);
        // Mushrooms: x, base, z, height, cap radius.
        List<float[]> shrooms = new ArrayList<>();
        shrooms.add(new float[]{0f, r - 0.4f, 0f, cap * 1.6f, cap});
        for (int s = 0; s < 5; s++) {
            int hk = mix(h, s + 9);
            float turn = unit(hk, 0) * 6.283f;
            float dist = cap * (0.9f + 0.9f * unit(hk, 10));
            float sx = (float) Math.cos(turn) * dist;
            float sz = (float) Math.sin(turn) * dist;
            float across = Math.abs(sz);
            if (across > r * 0.8f || Math.abs(sx) > CLUMP_HALF - 1f) {
                continue;
            }
            float top = (float) Math.sqrt(r * r - across * across) - 0.3f;
            float small = 0.25f + 0.5f * unit(hk, 20);
            shrooms.add(new float[]{sx, top, sz, small * (1.4f + unit(hk, 4)), small});
        }
        int side = 2 * CLUMP_HALF * QUARTER;
        int tall = (int) Math.ceil((r + cap * 1.6f + 0.5f) * QUARTER);
        FineModel.Builder b = FineModel.builderInCubes("raft-mushrooms", side, tall, side);
        for (int y = 0; y < tall; y++) {
            float py = (y + 0.5f) / QUARTER;
            for (int z = 0; z < side; z++) {
                float pz = (z + 0.5f) / QUARTER - CLUMP_HALF;
                float surface = Math.abs(pz) < r ? (float) Math.sqrt(r * r - pz * pz) : -1f;
                if (py <= surface) {
                    continue;
                }
                for (int x = 0; x < side; x++) {
                    float px = (x + 0.5f) / QUARTER - CLUMP_HALF;
                    VoxelType type = mushroomAt(shrooms, px, py, pz);
                    if (type != null) {
                        b.box(x, y, z, x + 1, y + 1, z + 1, type);
                    }
                }
            }
        }
        return b.build();
    }

    /** What a clump has at a point: cap over gills over stem, as {@link FineShapes#mushroom}. */
    private static VoxelType mushroomAt(List<float[]> shrooms, float px, float py, float pz) {
        VoxelType found = null;
        int rank = 0;
        for (float[] m : shrooms) {
            float x = m[0];
            float base = m[1];
            float z = m[2];
            float height = m[3];
            float capRadius = m[4];
            float capTall = Math.min(capRadius * 0.6f, height * 0.5f);
            float capBase = base + height - capTall;
            if (Math.max(FineShapes.ellipsoid(px, py, pz, x, capBase, z, capRadius, capTall / capRadius),
                    capBase - 0.25f - py) < 0f) {
                return VoxelType.MUSHROOM;
            }
            float gillR = capRadius * 0.82f;
            if (rank < 2 && Math.max((float) Math.hypot(px - x, pz - z) - gillR,
                    Math.abs(py - capBase + 0.15f) - 0.15f) < 0f) {
                found = VoxelType.STEM;
                rank = 2;
            }
            float stemR = Math.max(0.13f, capRadius * 0.22f);
            if (rank < 1 && FineShapes.rod(px, py, pz, x, base - 0.3f, z, stemR * 1.35f, x, capBase, z, stemR) < 0f) {
                found = VoxelType.STEM;
                rank = 1;
            }
        }
        return found;
    }
}
