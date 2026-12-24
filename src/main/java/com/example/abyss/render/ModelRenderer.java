package com.example.abyss.render;

import com.example.abyss.model.FineModel;
import com.example.abyss.world.voxel.FineBlocks;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@link FineModel}s placed in the world ({@link Instance}), drawn with the world's shader: each
 * model's mesh goes to the GPU the first time it is drawn, and every instance is one of the {@link Movers},
 * turned about the model's foot. They take the world's light and shadows and cast shadows.
 */
public final class ModelRenderer {

    /**
     * A model in the world. Its pivot, a point in the model's own cubes (by default the middle of
     * its bottom, its foot), stands at (x, y, z). About the pivot it is tilted {@code tilt}
     * degrees about its own z axis (positive swings what is below the pivot towards +x), then
     * turned {@code yaw} degrees about +y (0 faces +x, 90 +z), and each cube is {@code scale}
     * blocks across (a quarter block unless set).
     */
    public static final class Instance {
        public final FineModel model;
        public double x;
        public double y;
        public double z;
        public float yaw;
        public float tilt;
        public float pivotX;
        public float pivotY;
        public float pivotZ;
        public float scale = FineBlocks.CUBE;

        public Instance(FineModel model, double x, double y, double z, float yaw) {
            this.model = model;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            pivotX = model.sizeX * 0.5f;
            pivotZ = model.sizeZ * 0.5f;
        }
    }

    private final Movers movers;
    private final Map<FineModel, Movers.Mesh> meshes = new IdentityHashMap<>();
    private final List<Instance> instances = new ArrayList<>();
    /** Those that somebody else sets anew each frame ({@code life.Life}). */
    final List<Instance> moving = new ArrayList<>();
    private final float[] rotation = new float[9];
    private final float[] matrix = new float[Movers.MATRIX_FLOATS];
    /** The number of the first among the movers of the frame, and where each is from the camera and how far it reaches: four each. */
    private int first;
    private float[] at = new float[64];
    /** Instances drawn last frame. */
    int drawn;

    ModelRenderer(Movers movers) {
        this.movers = movers;
    }

    /** The instances drawn each frame: add, move and remove them freely. Main thread only. */
    public List<Instance> instances() {
        return instances;
    }

    private Movers.Mesh mesh(FineModel model) {
        Movers.Mesh mesh = meshes.get(model);
        if (mesh == null) {
            mesh = movers.put(model.mesh());
            meshes.put(model, mesh);
        }
        return mesh;
    }

    /**
     * Column-major turn: a tilt of {@code tilt} degrees about z (+x towards +y, so what hangs below
     * the pivot swings towards +x), then a turn about +y by {@code yaw} degrees, the same way the
     * camera's yaw turns (+x towards +z).
     */
    static float[] rotation(float yaw, float tilt, float[] rotation) {
        double a = Math.toRadians(yaw);
        float c = (float) Math.cos(a);
        float s = (float) Math.sin(a);
        double b = Math.toRadians(tilt);
        float ct = (float) Math.cos(b);
        float st = (float) Math.sin(b);
        // Turn * tilt, column by column: the tilt's columns (ct, st, 0), (-st, ct, 0), (0, 0, 1)
        // turned by x' = c x - s z, z' = s x + c z.
        rotation[0] = c * ct;
        rotation[1] = st;
        rotation[2] = s * ct;
        rotation[3] = -c * st;
        rotation[4] = ct;
        rotation[5] = -s * st;
        rotation[6] = -s;
        rotation[7] = 0;
        rotation[8] = c;
        return rotation;
    }

    private int count() {
        return instances.size() + moving.size();
    }

    private Instance instance(int i) {
        return i < instances.size() ? instances.get(i) : moving.get(i - instances.size());
    }

    /** Adds every instance to the movers of the frame, seen from the camera. */
    void gather(Camera camera) {
        first = movers.next();
        if (at.length < count() * 4) {
            at = new float[Integer.highestOneBit(count() * 4) * 2];
        }
        for (int i = 0; i < count(); i++) {
            Instance in = instance(i);
            float x = (float) (in.x - camera.position.x);
            float y = (float) (in.y - camera.position.y);
            float z = (float) (in.z - camera.position.z);
            float[] r = rotation(in.yaw, in.tilt, rotation);
            for (int row = 0; row < 3; row++) {
                matrix[row * 4] = r[row];
                matrix[row * 4 + 1] = r[row + 3];
                matrix[row * 4 + 2] = r[row + 6];
            }
            matrix[3] = x;
            matrix[7] = y;
            matrix[11] = z;
            movers.someone(movers.matrices(matrix, 1), 0f, 0f, 0f, -in.pivotX * in.scale, -in.pivotY * in.scale, -in.pivotZ * in.scale, in.scale);
            float dx = Math.max(Math.abs(in.pivotX), Math.abs(in.model.sizeX - in.pivotX));
            float dy = Math.max(Math.abs(in.pivotY), Math.abs(in.model.sizeY - in.pivotY));
            float dz = Math.max(Math.abs(in.pivotZ), Math.abs(in.model.sizeZ - in.pivotZ));
            at[i * 4] = x;
            at[i * 4 + 1] = y;
            at[i * 4 + 2] = z;
            at[i * 4 + 3] = in.scale * (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }

    private boolean within(int i, float distance) {
        float x = at[i * 4];
        float y = at[i * 4 + 1];
        float z = at[i * 4 + 2];
        return x * x + y * y + z * z <= distance * distance;
    }

    /** Has those within so many blocks cast their shadows into a cascade. */
    void cast(ShadowMap shadows, int cascade, float distance) {
        for (int i = 0; i < count(); i++) {
            int a = i * 4;
            if (within(i, distance) && shadows.touches(cascade, at[a], at[a + 1], at[a + 2], at[a + 3])) {
                movers.order(mesh(instance(i).model), first + i, 1);
                shadows.over(cascade, at[a], at[a + 1], at[a + 2], at[a + 3]);
            }
        }
    }

    /** Has those in view drawn, but for what is further than that. */
    void show(Camera camera, float distance) {
        drawn = 0;
        for (int i = 0; i < count(); i++) {
            int a = i * 4;
            // Whoever moves them leaves out what is too far.
            if ((i >= instances.size() || within(i, distance))
                    && camera.frustum.sphereInFrustum(at[a], at[a + 1], at[a + 2], at[a + 3] + 0.1f)) {
                movers.order(mesh(instance(i).model), first + i, 1);
                drawn++;
            }
        }
    }
}
