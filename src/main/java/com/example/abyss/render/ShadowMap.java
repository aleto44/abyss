package com.example.abyss.render;

import com.badlogic.gdx.math.Matrix4;
import com.example.abyss.world.gen.ShaftLight;
import org.lwjgl.BufferUtils;

import java.nio.FloatBuffer;

import static org.lwjgl.opengl.GL33.*;

/**
 * Shadows of the key light: depth seen from the light, in {@value #CASCADES} cascades around
 * the camera, each a square {@value #SIZE} texels across covering a sphere of
 * {@link #RADIUS} blocks round the camera, so near shadows are sharp (2 cm a texel) and the
 * last reaches across the pit (1.5 m a texel).
 * <p>
 * Which light casts them depends on where the camera is ({@link #lightFor}): the sun near the
 * surface, the light breaking through the Cloud Floor's deck under it, and the shaft's light
 * everywhere else. The sun's shadows come from up to {@value #SUN_REACH} blocks away along its direction, in
 * every cascade; the other two fall from nearly straight above, from what is up to {@value #NEAR_REACH} blocks over the camera, and
 * only in the {@value #NEAR_CASCADES} near cascades (out to 96 blocks). Terrain shaded by another light gets no shadows from this one
 * ({@code u_shadowKind} in {@link WorldShaders}).
 * <p>
 * What the floating islands shade further off and further down is not in here: {@link IslandShadeTexture}.
 * <p>
 * Each cascade's square is snapped to whole texels in world space, so shadow edges hold still
 * while the camera moves. Matrices are camera-relative, like everything else drawn: they take a
 * position minus the camera's. Depth uses OpenGL's default clip range, so the shadow pass runs
 * before {@link SceneTarget#begin} switches it.
 */
final class ShadowMap {

    static final int CASCADES = 4;
    static final int SIZE = 2048;
    /** Blocks round the camera each cascade covers. */
    static final float[] RADIUS = {24f, 96f, 384f, 1536f};
    /**
     * How far from the camera every cascade looks towards the sun for things casting shadows. The
     * same for all: if a near one looked less far, a mountain's shadow would stop at its edge and
     * leave a circle of sunlight round the camera.
     */
    private static final float SUN_REACH = 2536f;
    /**
     * The same for the shaft's light and the deck's, and for the same reason: a nearer cascade that looked less far up left a
     * circle of light round whoever stood under an island. Those lights don't shine from far away (the force
     * field carries the shaft's down, the cloud spreads the deck's), so their shadows fall from
     * nearly straight above ({@link #OVERHEAD}) and only what is near casts them: overhangs,
     * floating islands, roots, not the pit's walls above every ledge.
     */
    private static final float NEAR_REACH = 120f;
    /**
     * Cascades the shaft's and the deck's shadows use: the outer ones' texels are bigger than a
     * block, and with light from above a wall would shadow the one-block ledge beside it.
     */
    static final int NEAR_CASCADES = 2;
    /** Where the shaft's and the deck's shadows fall from: nearly straight up. */
    static final float[] OVERHEAD = normalize(0.06f, 1f, 0.04f);
    private final float[] reach = new float[CASCADES];

    static final int SUN = 0;
    static final int SHAFT = 1;
    static final int DECK = 2;
    /** Towards the shaft's key light, and the light breaking through the deck (as in {@link WorldShaders}). */
    static final float[] SHAFT_KEY_DIR = normalize(0.52f, 0.74f, 0.29f);
    static final float[] BREAK_DIR = normalize(0.48f, 0.80f, 0.36f);

    private static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec4 a_pos;
            layout(location = 1) in vec4 a_data;
            uniform mat4 u_lightMat;
            uniform vec3 u_chunkOffset;
            uniform float u_scale;
            uniform mat3 u_rotation;
            uniform vec3 u_pivot;
            void main() {
                gl_Position = u_lightMat * vec4(u_rotation * ((a_pos.xyz - u_pivot) * u_scale) + u_chunkOffset, 1.0);
                // Cloud is drawn with the opaque quads but casts no shadow: all its corners go to one point.
                if (int(a_data.x) == %d) {
                    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
                }
            }
            """.formatted(com.example.abyss.world.voxel.VoxelType.CLOUD.ordinal());
    private static final String FRAGMENT = """
            #version 330 core
            void main() {
            }
            """;

    final GlShader shader = new GlShader(VERTEX, FRAGMENT);
    final int uLightMat = shader.uniform("u_lightMat");
    final int uChunkOffset = shader.uniform("u_chunkOffset");
    final int uScale = shader.uniform("u_scale");
    final int uRotation = shader.uniform("u_rotation");
    final int uPivot = shader.uniform("u_pivot");
    private final int texture;
    private final int framebuffer;
    private final Matrix4[] matrices = new Matrix4[CASCADES];
    private final FloatBuffer matrixData = BufferUtils.createFloatBuffer(16 * CASCADES);
    /** The light's axes: x and y across the map, d towards the light. */
    private final float[] ax = new float[3];
    private final float[] ay = new float[3];
    private float[] dir = Atmosphere.SUN_DIR;
    /** Per cascade: where the camera sits in the map's x, y and depth, in blocks. */
    private final float[] camX = new float[CASCADES];
    private final float[] camY = new float[CASCADES];
    private int light = SUN;
    /** Null until there is a world with islands. */
    private IslandShadeTexture isles;
    private final float[] eye = new float[3];

    ShadowMap() {
        for (int i = 0; i < CASCADES; i++) {
            matrices[i] = new Matrix4();
        }
        texture = glGenTextures();
        glBindTexture(GL_TEXTURE_2D_ARRAY, texture);
        glTexImage3D(GL_TEXTURE_2D_ARRAY, 0, GL_DEPTH_COMPONENT24, SIZE, SIZE, CASCADES, 0,
                GL_DEPTH_COMPONENT, GL_FLOAT, (java.nio.ByteBuffer) null);
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_COMPARE_MODE, GL_COMPARE_REF_TO_TEXTURE);
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_COMPARE_FUNC, GL_LEQUAL);
        glBindTexture(GL_TEXTURE_2D_ARRAY, 0);
        framebuffer = glGenFramebuffers();
    }

    /** Which light casts shadows with the camera at (x, y, z). */
    static int lightFor(float x, float y, float z) {
        if (y > (ShaftLight.SUN_FULL_Y + ShaftLight.SUN_GONE_Y) / 2f) {
            return SUN;
        }
        boolean underDeck = y < -4385f && y > -7190f && x * x + z * z > 260f * 260f;
        return underDeck ? DECK : SHAFT;
    }

    int light() {
        return light;
    }

    /** Cascades in use for the current light. */
    int cascades() {
        return light == SUN ? CASCADES : NEAR_CASCADES;
    }

    /** Places the cascades round the camera and picks the light. */
    void update(Camera camera) {
        float px = camera.position.x, py = camera.position.y, pz = camera.position.z;
        eye[0] = px;
        eye[1] = py;
        eye[2] = pz;
        light = lightFor(px, py, pz);
        dir = light == SUN ? Atmosphere.SUN_DIR : OVERHEAD;
        // x = up × d, y = d × x.
        float[] d = dir;
        float lx = d[2], lz = -d[0];
        float len = (float) Math.sqrt(lx * lx + lz * lz);
        ax[0] = lx / len;
        ax[1] = 0f;
        ax[2] = lz / len;
        ay[0] = d[1] * ax[2] - d[2] * ax[1];
        ay[1] = d[2] * ax[0] - d[0] * ax[2];
        ay[2] = d[0] * ax[1] - d[1] * ax[0];
        double camAlongX = (double) px * ax[0] + (double) py * ax[1] + (double) pz * ax[2];
        double camAlongY = (double) px * ay[0] + (double) py * ay[1] + (double) pz * ay[2];
        matrixData.clear();
        for (int i = 0; i < CASCADES; i++) {
            float r = RADIUS[i];
            double texel = 2.0 * r / SIZE;
            // The square's centre, snapped to whole texels in world space; the camera's offset from it.
            camX[i] = (float) (camAlongX - Math.floor(camAlongX / texel) * texel);
            camY[i] = (float) (camAlongY - Math.floor(camAlongY / texel) * texel);
            reach[i] = (light == SUN ? SUN_REACH : NEAR_REACH) - r;
            float hd = r + reach[i];
            float[] m = matrices[i].val;
            java.util.Arrays.fill(m, 0f);
            m[Matrix4.M00] = ax[0] / r;
            m[Matrix4.M01] = ax[1] / r;
            m[Matrix4.M02] = ax[2] / r;
            m[Matrix4.M03] = camX[i] / r;
            m[Matrix4.M10] = ay[0] / r;
            m[Matrix4.M11] = ay[1] / r;
            m[Matrix4.M12] = ay[2] / r;
            m[Matrix4.M13] = camY[i] / r;
            // Nearer the light is smaller depth.
            m[Matrix4.M20] = -d[0] / hd;
            m[Matrix4.M21] = -d[1] / hd;
            m[Matrix4.M22] = -d[2] / hd;
            m[Matrix4.M33] = 1f;
            matrixData.put(m);
        }
        matrixData.flip();
    }

    /**
     * Whether a box centred {@code (cx, cy, cz)} from the camera, {@code radius} round, can cast
     * a shadow in cascade {@code i}: it lies over the cascade's square, and not wholly past its
     * sphere on the side away from the light.
     */
    boolean touches(int i, float cx, float cy, float cz, float radius) {
        float r = RADIUS[i] + radius;
        float x = cx * ax[0] + cy * ax[1] + cz * ax[2] + camX[i];
        if (Math.abs(x) > r) {
            return false;
        }
        float y = cx * ay[0] + cy * ay[1] + cz * ay[2] + camY[i];
        if (Math.abs(y) > r) {
            return false;
        }
        float depth = cx * dir[0] + cy * dir[1] + cz * dir[2];
        return depth >= -r && depth <= r + reach[i];
    }

    /** Starts the shadow pass: binds the map and the depth-only shader. */
    void begin() {
        glBindFramebuffer(GL_FRAMEBUFFER, framebuffer);
        glDrawBuffer(GL_NONE);
        glReadBuffer(GL_NONE);
        glViewport(0, 0, SIZE, SIZE);
        glEnable(GL_DEPTH_TEST);
        glDepthFunc(GL_LEQUAL);
        glDepthMask(true);
        glClearDepth(1.0);
        glDisable(GL_BLEND);
        // Both sides: chunk meshes only have faces towards open space.
        glDisable(GL_CULL_FACE);
        glEnable(GL_POLYGON_OFFSET_FILL);
        glPolygonOffset(1.5f, 2f);
        shader.use();
        glUniformMatrix3fv(uRotation, false, IDENTITY);
        glUniform3f(uPivot, 0f, 0f, 0f);
    }

    /** No turn: for terrain. */
    static final float[] IDENTITY = {1, 0, 0, 0, 1, 0, 0, 0, 1};

    /** Draws into cascade {@code i} from here on. */
    void beginCascade(int i) {
        glFramebufferTextureLayer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, texture, 0, i);
        glClear(GL_DEPTH_BUFFER_BIT);
        glUniformMatrix4fv(uLightMat, false, matrices[i].val);
    }

    void end() {
        glDisable(GL_POLYGON_OFFSET_FILL);
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        glDrawBuffer(GL_BACK);
        glReadBuffer(GL_BACK);
        glBindVertexArray(0);
        glUseProgram(0);
    }

    /** Binds the map to texture unit {@code unit} for the terrain shader. */
    void bind(int unit) {
        glActiveTexture(GL_TEXTURE0 + unit);
        glBindTexture(GL_TEXTURE_2D_ARRAY, texture);
        glActiveTexture(GL_TEXTURE0);
    }

    /** The islands' shade for the world with this seed. */
    void setIsles(long seed) {
        if (isles != null) {
            isles.dispose();
        }
        isles = new IslandShadeTexture(seed);
    }

    /** Whether the islands' shade is still being worked out. */
    boolean waits() {
        return isles != null && !isles.ready();
    }

    /** Binds it, and says whether it is there. */
    boolean bindIsles(int unit) {
        if (isles == null || !isles.ready()) {
            return false;
        }
        isles.bind(unit);
        return true;
    }

    /** Where the camera was at the last {@link #update}. */
    float[] eye() {
        return eye;
    }

    /** A cascade's, for a program of someone else's. */
    float[] matrix(int i) {
        return matrices[i].val;
    }

    FloatBuffer matrices() {
        return matrixData;
    }

    void dispose() {
        if (isles != null) {
            isles.dispose();
        }
        glDeleteFramebuffers(framebuffer);
        glDeleteTextures(texture);
        shader.dispose();
    }

    private static float[] normalize(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[]{x / l, y / l, z / l};
    }
}
