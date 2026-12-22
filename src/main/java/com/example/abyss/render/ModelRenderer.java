package com.example.abyss.render;

import com.example.abyss.model.FineModel;
import com.example.abyss.world.mesh.ChunkMeshData;
import com.example.abyss.world.voxel.FineBlocks;
import org.lwjgl.BufferUtils;

import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import static org.lwjgl.opengl.GL33.*;

/**
 * Draws {@link FineModel}s placed in the world ({@link Instance}) with the world's shader: each
 * model's mesh goes to the GPU the first time it is drawn, and every instance is one draw call,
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

    private static final class Gpu {
        int vao;
        int vbo;
        int quads;
    }

    private final int indexBuffer;
    private final Map<FineModel, Gpu> meshes = new IdentityHashMap<>();
    private final List<Instance> instances = new ArrayList<>();
    /** Those that somebody else sets anew each frame ({@code life.Life}). */
    final List<Instance> moving = new ArrayList<>();
    private final float[] rotation = new float[9];
    /** Instances drawn last frame. */
    int drawn;

    ModelRenderer(int indexBuffer) {
        this.indexBuffer = indexBuffer;
    }

    /** The instances drawn each frame: add, move and remove them freely. Main thread only. */
    public List<Instance> instances() {
        return instances;
    }

    private Gpu gpu(FineModel model) {
        Gpu gpu = meshes.get(model);
        if (gpu != null) {
            return gpu;
        }
        int[] vertices = model.mesh();
        gpu = new Gpu();
        gpu.quads = vertices.length / ChunkMeshData.INTS_PER_QUAD;
        gpu.vao = glGenVertexArrays();
        gpu.vbo = glGenBuffers();
        glBindVertexArray(gpu.vao);
        glBindBuffer(GL_ARRAY_BUFFER, gpu.vbo);
        IntBuffer data = BufferUtils.createIntBuffer(Math.max(1, vertices.length));
        data.put(vertices).flip();
        glBufferData(GL_ARRAY_BUFFER, data, GL_STATIC_DRAW);
        glVertexAttribPointer(0, 4, GL_UNSIGNED_BYTE, false, ChunkMeshData.BYTES_PER_VERTEX, 0L);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 4, GL_UNSIGNED_BYTE, false, ChunkMeshData.BYTES_PER_VERTEX, 4L);
        glEnableVertexAttribArray(1);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, indexBuffer);
        glBindVertexArray(0);
        meshes.put(model, gpu);
        return gpu;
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

    /**
     * Draws every instance with the bound program, whose uniforms are given; the caller binds
     * the program and restores rotation, pivot and the rest afterwards.
     *
     * @param uModel the shader's {@code u_model}, or -1 when it has none (the shadow pass)
     */
    void draw(Camera camera, int uChunkOffset, int uChunkOrigin, int uScale, int uRotation, int uPivot, int uModel,
              float maxDistance) {
        drawn = 0;
        if (instances.isEmpty() && moving.isEmpty()) {
            return;
        }
        if (uChunkOrigin >= 0) {
            glUniform3f(uChunkOrigin, 0f, 0f, 0f);
        }
        if (uModel >= 0) {
            glUniform1i(uModel, 1);
        }
        for (int i = 0; i < instances.size() + moving.size(); i++) {
            Instance in = i < instances.size() ? instances.get(i) : moving.get(i - instances.size());
            float ox = (float) (in.x - camera.position.x);
            float oy = (float) (in.y - camera.position.y);
            float oz = (float) (in.z - camera.position.z);
            // Whoever moves them leaves out what is too far; that a shadow needn't be cast they don't know.
            if ((i < instances.size() || uModel < 0) && ox * ox + oy * oy + oz * oz > maxDistance * maxDistance) {
                continue;
            }
            Gpu gpu = gpu(in.model);
            if (gpu.quads == 0) {
                continue;
            }
            glBindVertexArray(gpu.vao);
            glUniform3f(uChunkOffset, ox, oy, oz);
            glUniform3f(uPivot, in.pivotX, in.pivotY, in.pivotZ);
            glUniformMatrix3fv(uRotation, false, rotation(in.yaw, in.tilt, rotation));
            glUniform1f(uScale, in.scale);
            glDrawElements(GL_TRIANGLES, gpu.quads * 6, GL_UNSIGNED_INT, 0L);
            drawn++;
        }
        if (uModel >= 0) {
            glUniform1i(uModel, 0);
        }
        glUniformMatrix3fv(uRotation, false, ShadowMap.IDENTITY);
        glUniform3f(uPivot, 0f, 0f, 0f);
        glUniform1f(uScale, 1f);
    }

    void dispose() {
        for (Gpu gpu : meshes.values()) {
            glDeleteVertexArrays(gpu.vao);
            glDeleteBuffers(gpu.vbo);
        }
        meshes.clear();
    }
}
