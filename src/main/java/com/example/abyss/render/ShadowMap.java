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
 * <p>
 * <b>What stands still is drawn once</b>, and kept until the camera has gone
 * further than the square has room for ({@link #ROOM}) or some of the terrain changes ({@link #touch}). The sun and the moon do move, a
 * little every frame: each cascade follows them in small steps of its own ({@link #TURN}), one cascade in a frame, so there is never more
 * than one to draw again for it. The light on the faces themselves goes by where the sun is. It is kept in a map of its own, and
 * each frame's map is that with whatever moves drawn over it: only where something was drawn over it last frame is it copied afresh
 * ({@link #over}). Terrain that changes far off waits a few frames for its shadow ({@link #WAIT}), so that a cascade isn't drawn again for each
 * chunk that arrives.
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

    /**
     * How far the camera may go from the middle of a cascade's square before it is placed anew, of its radius. The shader asks a cascade
     * about what is within 0.92 of its radius ({@code shadowAt}), and a few texels round that.
     */
    private static final double ROOM = 0.07;
    /** A new place for the square is so much further on, of the way the camera has come since the last: it is likely to go on. */
    private static final double AHEAD = 0.7;
    /**
     * The same towards the light, in blocks. The sun's shadows come from so far away that it makes no difference; the other lights' end at
     * a height over the camera, which must be the same for all cascades.
     */
    private static final double SUN_DEPTH_ROOM = 100;
    private static final double NEAR_DEPTH_ROOM = 2;
    /** Seconds from one drawing of a cascade's terrain to the next, when it is only that some of it has changed. */
    private static final float[] WAIT = {0f, 0f, 0.03f, 0.06f};

    /**
     * Seconds from one turning of a cascade after the sun to the next. The sun goes an eighth of a degree in a second, the moon a little more:
     * by such steps a shadow's edge moves by less than its own softness, which nobody sees.
     */
    private static final float[] TURN = {0.2f, 0.25f, 0.5f, 1f};
    /** The cosine of more than the sun goes in a few seconds: somebody set the clock, or the moon has taken over. */
    private static final float FAR_OFF = 0.9997f;

    static final int SUN = 0;
    static final int SHAFT = 1;
    static final int DECK = 2;
    /** Towards the shaft's key light, and the light breaking through the deck (as in {@link WorldShaders}). */
    static final float[] SHAFT_KEY_DIR = normalize(0.52f, 0.74f, 0.29f);
    static final float[] BREAK_DIR = normalize(0.48f, 0.80f, 0.36f);

    /** Squares along a side of a cascade's map: what was drawn over is known by these. */
    private static final int TILES = 16;
    /** Blocks further than it is said to reach that something may be found to be drawn: limbs and rounding. */
    private static final float SPARE = 0.75f;
    /** The texture unit the map of what stands still is read from. */
    private static final int STILL_UNIT = 11;

    private static final String VERTEX = ("""
            #version 330 core
            layout(location = 0) in vec4 a_pos;
            layout(location = 1) in vec4 a_data;
            uniform mat4 u_lightMat;
            uniform vec3 u_camera;
            uniform float u_scale;
            """ + MeshPool.GLSL + """
            void main() {
                vec3 origin;
                vec4 place = placeOf(u_scale, origin);
                gl_Position = u_lightMat * vec4(a_pos.xyz * place.w + place.xyz, 1.0);
                // Cloud is drawn with the opaque quads but casts no shadow: all its corners go to one point.
                if (int(a_data.x) == %d) {
                    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
                }
            }
            """).formatted(com.example.abyss.world.voxel.VoxelType.CLOUD.ordinal());
    private static final String FRAGMENT = """
            #version 330 core
            void main() {
            }
            """;
    private static final String MOVER_VERTEX = """
            #version 330 core
            layout(location = 0) in vec4 a_pos;
            layout(location = 1) in vec4 a_data;
            uniform mat4 u_lightMat;
            """ + Movers.GLSL + """
            void main() {
                gl_Position = u_lightMat * vec4(moved(a_pos.xyz, a_data.z), 1.0);
            }
            """;
    /** Those of a map's squares whose bits are set. */
    private static final String TILE_VERTEX = """
            #version 330 core
            const int TILES = %d;
            uniform uint u_tiles[TILES * TILES / 32];
            void main() {
                int tile = gl_VertexID / 6;
                int corner = gl_VertexID %% 6;
                ivec2 at = ivec2(tile %% TILES, tile / TILES) + ivec2(corner == 1 || corner == 2 || corner == 4, corner >= 2 && corner != 3);
                bool wanted = (u_tiles[tile >> 5] >> uint(tile & 31) & 1u) == 1u;
                gl_Position = wanted ? vec4(vec2(at) * 2.0 / float(TILES) - 1.0, 0.0, 1.0) : vec4(2.0, 2.0, 2.0, 1.0);
            }
            """.formatted(TILES);
    private static final String TILE_FRAGMENT = """
            #version 330 core
            uniform sampler2DArray u_still;
            uniform int u_cascade;
            void main() {
                gl_FragDepth = texelFetch(u_still, ivec3(gl_FragCoord.xy, u_cascade), 0).r;
            }
            """;

    private final GlShader shader = new GlShader(VERTEX, FRAGMENT);
    private final int uLightMat = shader.uniform("u_lightMat");
    private final int uCamera = shader.uniform("u_camera");
    /** For terrain: what everything drawn is scaled by. */
    final int uScale = shader.uniform("u_scale");
    private final GlShader moverShader = new GlShader(MOVER_VERTEX, FRAGMENT);
    private final int uMoverLightMat = moverShader.uniform("u_lightMat");
    private final GlShader tileShader = new GlShader(TILE_VERTEX, TILE_FRAGMENT);
    private final int uTiles = tileShader.uniform("u_tiles");
    private final int uCascade = tileShader.uniform("u_cascade");
    /** Without any vertices: those of the squares go by their number. */
    private final int noVertices = glGenVertexArrays();
    /** The map of the frame, and the one of what stands still; a layer for each cascade, and a framebuffer for each layer. */
    private final int texture;
    private final int[] framebuffers = new int[CASCADES];
    private final int still;
    private final int[] stillFramebuffers = new int[CASCADES];
    private final Matrix4[] matrices = new Matrix4[CASCADES];
    private final FloatBuffer matrixData = BufferUtils.createFloatBuffer(16 * CASCADES);
    /** Per cascade, the light's axes its map is drawn along: x and y across it, d towards the light. */
    private final float[][] ax = new float[CASCADES][3];
    private final float[][] ay = new float[CASCADES][3];
    private final float[][] dir = new float[CASCADES][3];
    /** Towards the sun or the moon, as the sky has it now. */
    private float[] key = {0f, 1f, 0f};
    /** Per cascade: when it was last turned after the sun. */
    private final float[] turnedAt = new float[CASCADES];
    /** Per cascade: the middle of its square in the world, along the light's axes. */
    private final double[] middleX = new double[CASCADES];
    private final double[] middleY = new double[CASCADES];
    private final double[] middleD = new double[CASCADES];
    /** Per cascade: where the camera is from there. */
    private final float[] camX = new float[CASCADES];
    private final float[] camY = new float[CASCADES];
    private final float[] camD = new float[CASCADES];
    /** Per cascade: whether its square lies elsewhere than its terrain was drawn for, whether some of that has changed, and when it was drawn. */
    private final boolean[] turned = new boolean[CASCADES];
    private final boolean[] moved = new boolean[CASCADES];
    private final boolean[] changed = new boolean[CASCADES];
    private final float[] drawnAt = new float[CASCADES];
    /** Per cascade, a bit for each square: where the frame's map is other than what stands still, and where it will be once this frame's is drawn. */
    private final int[][] drawnOver = new int[CASCADES][TILES * TILES / 32];
    private final int[][] over = new int[CASCADES][TILES * TILES / 32];
    /** Whether changes far off may wait. */
    private boolean patient = true;
    private int light = -1;
    /** Null until there is a world with islands. */
    private IslandShadeTexture isles;
    private final float[] eye = new float[3];

    ShadowMap() {
        for (int i = 0; i < CASCADES; i++) {
            matrices[i] = new Matrix4();
        }
        texture = layers(framebuffers);
        still = layers(stillFramebuffers);
        glBindTexture(GL_TEXTURE_2D_ARRAY, still);
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_COMPARE_MODE, GL_NONE);
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        glBindTexture(GL_TEXTURE_2D_ARRAY, 0);
        MeshPool.link(shader);
        Movers.link(moverShader);
        tileShader.use();
        glUniform1i(tileShader.uniform("u_still"), STILL_UNIT);
        glUseProgram(0);
    }

    /** A depth texture with a layer for each cascade, and framebuffers to draw to each. */
    private static int layers(int[] framebuffers) {
        int texture = glGenTextures();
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
        for (int i = 0; i < CASCADES; i++) {
            framebuffers[i] = glGenFramebuffers();
            glBindFramebuffer(GL_FRAMEBUFFER, framebuffers[i]);
            glFramebufferTextureLayer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, texture, 0, i);
            glDrawBuffer(GL_NONE);
            glReadBuffer(GL_NONE);
        }
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        return texture;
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

    /** The direction towards the light that casts shadows with the camera at (x, y, z). */
    float[] towardsLight(float x, float y, float z) {
        return lightFor(x, y, z) == SUN ? key : OVERHEAD;
    }

    /** Whether terrain that changes far off may wait some frames for its shadow; not in pictures, which stand for themselves. */
    void setPatient(boolean patient) {
        this.patient = patient;
    }

    /** Cascades in use for the current light. */
    int cascades() {
        return light == SUN ? CASCADES : NEAR_CASCADES;
    }

    /**
     * Places the cascades round the camera, if they aren't well placed still, and picks the light.
     *
     * @param heavens where the sun or the moon stands
     * @param now     seconds on the renderer's clock
     */
    void update(Camera camera, Heavens heavens, float now) {
        float px = camera.position.x, py = camera.position.y, pz = camera.position.z;
        eye[0] = px;
        eye[1] = py;
        eye[2] = pz;
        int before = light;
        light = lightFor(px, py, pz);
        boolean anew = light != before;
        key = heavens.key;
        // One cascade at most is turned after the sun in a frame: drawing one again costs little, all of them would be felt.
        int turns = -1;
        for (int i = 0; i < CASCADES; i++) {
            float late = now - turnedAt[i];
            if (light == SUN && (late >= TURN[i] || late < 0) && !same(dir[i], key) && (turns < 0 || late / TURN[i] > (now - turnedAt[turns]) / TURN[turns])) {
                turns = i;
            }
        }
        for (int i = 0; i < CASCADES; i++) {
            boolean jumped = dir[i][0] * key[0] + dir[i][1] * key[1] + dir[i][2] * key[2] < FAR_OFF;
            if (anew || light == SUN && (i == turns || jumped || !patient && !same(dir[i], key))) {
                turn(i, light == SUN ? key : OVERHEAD);
                turnedAt[i] = now;
                turned[i] = true;
            }
        }
        double nearD = px * (double) dir[0][0] + py * (double) dir[0][1] + pz * (double) dir[0][2];
        // The lights from overhead stop at one height for all cascades: they are all placed anew together when it is another.
        boolean every = anew || light != SUN && Math.abs(nearD - middleD[0]) > NEAR_DEPTH_ROOM;
        matrixData.clear();
        for (int i = 0; i < CASCADES; i++) {
            float r = RADIUS[i];
            float[] ax = this.ax[i], ay = this.ay[i], d = dir[i];
            double camAlongX = (double) px * ax[0] + (double) py * ax[1] + (double) pz * ax[2];
            double camAlongY = (double) px * ay[0] + (double) py * ay[1] + (double) pz * ay[2];
            double camAlongD = (double) px * d[0] + (double) py * d[1] + (double) pz * d[2];
            boolean all = every || turned[i];
            turned[i] = false;
            double texel = 2.0 * r / SIZE;
            double goneX = camAlongX - middleX[i];
            double goneY = camAlongY - middleY[i];
            double gone = Math.max(Math.abs(goneX), Math.abs(goneY));
            if (all || gone > ROOM * r || light == SUN && Math.abs(camAlongD - middleD[i]) > SUN_DEPTH_ROOM) {
                // The square's centre, snapped to whole texels in world space.
                double on = !all && gone <= ROOM / AHEAD * r ? AHEAD : 0;
                middleX[i] = Math.floor((camAlongX + on * goneX) / texel) * texel;
                middleY[i] = Math.floor((camAlongY + on * goneY) / texel) * texel;
                if (all || light == SUN) {
                    middleD[i] = camAlongD;
                }
                moved[i] = true;
            }
            camX[i] = (float) (camAlongX - middleX[i]);
            camY[i] = (float) (camAlongY - middleY[i]);
            camD[i] = (float) (camAlongD - middleD[i]);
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
            m[Matrix4.M23] = -camD[i] / hd;
            m[Matrix4.M33] = 1f;
            matrixData.put(m);
        }
        matrixData.flip();
    }

    private static boolean same(float[] a, float[] b) {
        return a[0] == b[0] && a[1] == b[1] && a[2] == b[2];
    }

    /** Has cascade {@code i} look along {@code d}: x = up × d, y = d × x. */
    private void turn(int i, float[] d) {
        System.arraycopy(d, 0, dir[i], 0, 3);
        float[] x = ax[i], y = ay[i];
        float lx = d[2], lz = -d[0];
        float len = (float) Math.sqrt(lx * lx + lz * lz);
        x[0] = lx / len;
        x[1] = 0f;
        x[2] = lz / len;
        y[0] = d[1] * x[2] - d[2] * x[1];
        y[1] = d[2] * x[0] - d[0] * x[2];
        y[2] = d[0] * x[1] - d[1] * x[0];
    }

    /**
     * Whether a box centred {@code (cx, cy, cz)} from the camera, {@code radius} round, can cast
     * a shadow in cascade {@code i}: it lies over the cascade's square, and not wholly past its
     * sphere on the side away from the light.
     */
    boolean touches(int i, float cx, float cy, float cz, float radius) {
        float r = RADIUS[i] + radius;
        float x = cx * ax[i][0] + cy * ax[i][1] + cz * ax[i][2] + camX[i];
        if (Math.abs(x) > r) {
            return false;
        }
        float y = cx * ay[i][0] + cy * ay[i][1] + cz * ay[i][2] + camY[i];
        if (Math.abs(y) > r) {
            return false;
        }
        float depth = cx * dir[i][0] + cy * dir[i][1] + cz * dir[i][2] + camD[i];
        return depth >= -r && depth <= r + reach[i];
    }

    /** Terrain in a box centred there in the world, {@code radius} round, is other than it was: what it casts shadows into is drawn again. */
    void touch(double x, double y, double z, float radius) {
        if (light < 0) {
            return;
        }
        float cx = (float) (x - eye[0]);
        float cy = (float) (y - eye[1]);
        float cz = (float) (z - eye[2]);
        for (int i = 0; i < cascades(); i++) {
            changed[i] |= touches(i, cx, cy, cz, radius);
        }
    }

    /** Whether the terrain of cascade {@code i} is to be drawn again now, {@code now} in seconds on the renderer's clock. */
    boolean stale(int i, float now) {
        return moved[i] || changed[i] && (!patient || now - drawnAt[i] >= WAIT[i] || now < drawnAt[i]);
    }

    /** Something that moves, centred there from the camera and {@code radius} round, is about to be drawn into cascade {@code i} this frame. */
    void over(int i, float cx, float cy, float cz, float radius) {
        float r = RADIUS[i];
        float x = cx * ax[i][0] + cy * ax[i][1] + cz * ax[i][2] + camX[i] + r;
        float y = cx * ay[i][0] + cy * ay[i][1] + cz * ay[i][2] + camY[i] + r;
        float reach = radius * 1.1f + SPARE + 4f * r / SIZE;
        float tiles = TILES / (2f * r);
        int x0 = Math.max(0, (int) ((x - reach) * tiles));
        int x1 = Math.min(TILES - 1, (int) Math.floor((x + reach) * tiles));
        int y1 = Math.min(TILES - 1, (int) Math.floor((y + reach) * tiles));
        for (int ty = Math.max(0, (int) ((y - reach) * tiles)); ty <= y1; ty++) {
            for (int tx = x0; tx <= x1; tx++) {
                int tile = ty * TILES + tx;
                over[i][tile >> 5] |= 1 << (tile & 31);
            }
        }
    }

    /** Starts the shadow pass: how it draws. */
    void begin() {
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
    }

    /** Draws the terrain of cascade {@code i} from here on, all of it: into the map of what stands still, over nothing. */
    void beginStill(int i, float now) {
        glBindFramebuffer(GL_FRAMEBUFFER, stillFramebuffers[i]);
        glClear(GL_DEPTH_BUFFER_BIT);
        shader.use();
        glUniform3f(uCamera, eye[0], eye[1], eye[2]);
        glUniformMatrix4fv(uLightMat, false, matrices[i].val);
        moved[i] = changed[i] = false;
        java.util.Arrays.fill(drawnOver[i], -1);
        drawnAt[i] = now;
    }

    /**
     * Makes the frame's cascade {@code i} what stands still again where it isn't, and draws what moves into it from here on.
     *
     * @param any whether anything does; where was said before ({@link #over})
     */
    void beginMoving(int i, boolean any) {
        int[] tiles = drawnOver[i];
        int some = 0;
        for (int t : tiles) {
            some |= t;
        }
        if (some == 0 && !any) {
            return;
        }
        glBindFramebuffer(GL_FRAMEBUFFER, framebuffers[i]);
        if (some != 0) {
            tileShader.use();
            glUniform1i(uCascade, i);
            glUniform1uiv(uTiles, tiles);
            glActiveTexture(GL_TEXTURE0 + STILL_UNIT);
            glBindTexture(GL_TEXTURE_2D_ARRAY, still);
            glActiveTexture(GL_TEXTURE0);
            glDepthFunc(GL_ALWAYS);
            glBindVertexArray(noVertices);
            glDrawArrays(GL_TRIANGLES, 0, TILES * TILES * 6);
            glDepthFunc(GL_LEQUAL);
        }
        System.arraycopy(over[i], 0, tiles, 0, tiles.length);
        java.util.Arrays.fill(over[i], 0);
        if (any) {
            moverShader.use();
            glUniformMatrix4fv(uMoverLightMat, false, matrices[i].val);
        }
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

    FloatBuffer matrices() {
        return matrixData;
    }

    void dispose() {
        if (isles != null) {
            isles.dispose();
        }
        glDeleteFramebuffers(framebuffers);
        glDeleteFramebuffers(stillFramebuffers);
        glDeleteTextures(texture);
        glDeleteTextures(still);
        glDeleteVertexArrays(noVertices);
        shader.dispose();
        moverShader.dispose();
        tileShader.dispose();
    }

    private static float[] normalize(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[]{x / l, y / l, z / l};
    }
}
