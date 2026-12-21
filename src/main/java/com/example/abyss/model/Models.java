package com.example.abyss.model;

import com.example.abyss.world.gen.FineShapes;
import com.example.abyss.world.voxel.VoxelType;

/**
 * Models built from quarter-block cubes ({@link FineModel}). Each is built once, on first use.
 */
public final class Models {

    private Models() {
    }

    private static FineModel mushroomWalker;

    /**
     * A mushroom that walks: a pale woody body on four stubby legs under a broad red cap with pale
     * spots and gills, two short arms, glowing eyes and mouth. About 3.7 blocks tall; it faces +x.
     */
    public static synchronized FineModel mushroomWalker() {
        if (mushroomWalker == null) {
            mushroomWalker = buildMushroomWalker();
        }
        return mushroomWalker;
    }

    private static FineModel buildMushroomWalker() {
        FineModel.Builder b = FineModel.builder("mushroom walker", 4f, 4f, 4f);
        // Legs, splayed out round the body.
        for (int k = 0; k < 4; k++) {
            double a = Math.PI / 4 + k * Math.PI / 2;
            float fx = (float) Math.cos(a) * 1.0f;
            float fz = (float) Math.sin(a) * 1.0f;
            b.fill((x, y, z) -> FineShapes.rod(x, y, z, fx * 0.35f, 1.0f, fz * 0.35f, 0.26f, fx, 0.12f, fz, 0.2f),
                    VoxelType.ROTWOOD);
        }
        // The body: thick at the hips, narrowing up under the cap.
        b.fill((x, y, z) -> FineShapes.rod(x, y, z, 0f, 0.7f, 0f, 0.62f, 0f, 2.75f, 0f, 0.44f), VoxelType.ROTWOOD);
        // Arms.
        for (int side = -1; side <= 1; side += 2) {
            float s = side;
            b.fill((x, y, z) -> FineShapes.rod(x, y, z, 0.1f, 2.0f, s * 0.42f, 0.16f, 0.55f, 1.25f, s * 0.95f, 0.13f),
                    VoxelType.ROTWOOD);
        }
        // The cap: the top of a squashed ball, with a rim curling under, and pale gills below.
        b.fill((x, y, z) -> Math.max(FineShapes.ellipsoid(x, y, z, 0f, 2.75f, 0f, 1.85f, 0.55f), 2.6f - y),
                VoxelType.CAP);
        b.fill((x, y, z) -> Math.max((float) Math.hypot(x, z) - 1.55f, Math.abs(y - 2.62f) - 0.13f),
                VoxelType.STEM, true);
        // Pale spots on the cap.
        float[][] spots = {{0.6f, 0.3f}, {-0.7f, 0.5f}, {0.1f, -0.9f}, {-0.3f, -0.1f}, {1.1f, -0.6f}, {-1.1f, -0.7f},
                {0.5f, 1.2f}, {-0.6f, 1.3f}};
        for (float[] s : spots) {
            float sx = s[0];
            float sz = s[1];
            // On the cap's surface over (sx, sz).
            float t = 1f - (sx * sx + sz * sz) / (1.85f * 1.85f);
            float sy = 2.75f + 1.85f * 0.55f * (float) Math.sqrt(Math.max(0f, t));
            b.fill((x, y, z) -> FineShapes.ellipsoid(x, y, z, sx, sy, sz, 0.28f, 0.6f), VoxelType.STEM);
        }
        // Glowing eyes and mouth on the front (+x).
        for (int side = -1; side <= 1; side += 2) {
            float s = side * 0.2f;
            b.fill((x, y, z) -> FineShapes.ellipsoid(x, y, z, 0.5f, 2.3f, s, 0.17f, 1.1f), VoxelType.CORE);
        }
        b.fill((x, y, z) -> Math.max(Math.abs(x - 0.55f) - 0.1f, Math.max(Math.abs(y - 1.85f) - 0.1f, Math.abs(z) - 0.16f)),
                VoxelType.LAVA);
        return b.build();
    }

    /**
     * Cube size of the delver's parts, in blocks: 16 cubes from feet to crown make the player's
     * 1.8 blocks.
     */
    public static final float DELVER_CUBE = 1.8f / 16f;
    /** Where the delver's joints are, in its cubes up from the feet: hips and shoulders. */
    public static final int DELVER_HIP = 6;
    public static final int DELVER_SHOULDER = 12;
    /** How far each leg and arm hangs from the middle, in cubes to the side. */
    public static final int DELVER_LEG_SIDE = 1;
    public static final int DELVER_ARM_SIDE = 3;

    private static FineModel delverBody;
    private static FineModel delverLeg;
    private static FineModel delverArm;

    /**
     * The delver's body: a torso 4 cubes wide and 2 deep from the hips to the shoulders, and a
     * head 4 cubes each way with a dark visor across its front. It faces +x; its pivot belongs
     * at the hips, the middle of its bottom.
     */
    public static synchronized FineModel delverBody() {
        if (delverBody == null) {
            int torso = DELVER_SHOULDER - DELVER_HIP;
            delverBody = FineModel.builderInCubes("delver body", 4, torso + 4, 4)
                    .box(1, 0, 0, 3, torso, 4, VoxelType.CORAL)
                    .box(0, torso, 0, 4, torso + 4, 4, VoxelType.FUNGUS)
                    .box(0, torso + 3, 0, 4, torso + 4, 4, VoxelType.BARK)
                    .box(3, torso + 2, 0, 4, torso + 3, 4, VoxelType.OBSIDIAN)
                    .build();
        }
        return delverBody;
    }

    /** One of the delver's legs, 2 by 6 by 2 cubes with a dark boot; it hangs from its top. */
    public static synchronized FineModel delverLeg() {
        if (delverLeg == null) {
            delverLeg = FineModel.builderInCubes("delver leg", 2, DELVER_HIP, 2)
                    .box(0, 1, 0, 2, DELVER_HIP, 2, VoxelType.BARK)
                    .box(0, 0, 0, 2, 1, 2, VoxelType.OBSIDIAN)
                    .build();
        }
        return delverLeg;
    }

    /** One of the delver's arms, 2 by 6 by 2 cubes, sleeve and hand; it hangs from its top. */
    public static synchronized FineModel delverArm() {
        if (delverArm == null) {
            delverArm = FineModel.builderInCubes("delver arm", 2, DELVER_SHOULDER - DELVER_HIP, 2)
                    .box(0, 1, 0, 2, DELVER_SHOULDER - DELVER_HIP, 2, VoxelType.CORAL)
                    .box(0, 0, 0, 2, 1, 2, VoxelType.FUNGUS)
                    .build();
        }
        return delverArm;
    }
}
