package com.example.abyss.render;

import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.example.abyss.world.gen.island.Waterfalls;
import com.example.abyss.world.voxel.VoxelType;
import org.lwjgl.BufferUtils;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.List;

import static org.lwjgl.opengl.GL33.*;

/**
 * The pit's waterfalls, each drawn as one smooth curved ribbon instead of its blocks (whose
 * {@code WATERFALL} type has no faces). The ribbon follows the same arc the generator fills
 * ({@link Waterfalls.Sheet}): out over the lip, bending down, thickening and spreading as it
 * falls. It has a back (wall side) and a front (pit side) surface, a grid of rows closer
 * together near the lip where it curves, and columns across.
 * <p>
 * Built once; drawn whole every frame near and far, so it looks the same from across the pit as
 * up close. In the fragment shader:
 * <ul>
 *   <li>streaks run down it, thick and thin, speeding up as the water falls (their pattern runs
 *       on the square root of the drop, as a falling body's time does);</li>
 *   <li>its sides are ragged, and it turns whiter with turbulence lower down;</li>
 *   <li>a sheet that frays breaks into holes over its last {@value Waterfalls#FRAY} blocks
 *       until nothing is left;</li>
 *   <li>light, shadows and air are the terrain's ({@link WorldShaders#COMMON}).</li>
 * </ul>
 */
final class WaterfallRenderer {

    /** Rows down a sheet, bunched towards the lip, and the spacing of columns across it. */
    static final int ROWS = 72;
    static final float COLUMN_SPACING = 1.5f;
    /** Blocks the ribbon reaches past the sheet's sides, for the ragged edge to fade over. */
    static final float EDGE_MARGIN = 1.5f;
    private static final int FLOATS = 10;

    private static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec3 a_pos;
            layout(location = 1) in vec3 a_normal;
            layout(location = 2) in vec4 a_sheet;

            uniform mat4 u_viewProj;
            uniform vec3 u_camera;

            out vec3 v_rel;
            out vec3 v_world;
            out vec3 v_normal;
            out vec4 v_sheet;
            out float v_dist;

            void main() {
                vec3 rel = a_pos - u_camera;
                gl_Position = u_viewProj * vec4(rel, 1.0);
                v_rel = rel;
                v_world = a_pos;
                v_normal = a_normal;
                v_sheet = a_sheet;
                v_dist = length(rel);
            }
            """;

    private static final String FRAGMENT = WorldShaders.COMMON + """
            in vec3 v_rel;
            in vec3 v_world;
            in vec3 v_normal;
            in vec4 v_sheet;
            in float v_dist;

            uniform vec3 u_color;
            out vec4 fragColor;

            void main() {
                // x: blocks across from the middle, y: half the sheet's width there,
                // z: blocks fallen, w: how much of the sheet is left (1, or less where it frays).
                float across = v_sheet.x;
                float halfWidth = v_sheet.y;
                float drop = max(v_sheet.z, 0.0);
                float left = v_sheet.w;
                float flow = 5.0 * sqrt(drop) - u_time * 3.0;
                float streak = 0.6 * vnoise(vec2(across * 1.1, flow * 0.9))
                        + 0.4 * vnoise(vec2(across * 2.9, flow * 2.6));
                // Ragged sides that wander as the water falls.
                float rag = vnoise(vec2(across * 0.7 + 13.0, flow * 1.3));
                float side = smoothstep(0.0, 1.4, halfWidth - abs(across) + 1.4 * (rag - 0.5));
                // Fraying: holes open up until nothing is left.
                float holes = vnoise(vec2(across * 0.55, flow * 1.6) + 7.0);
                float kept = smoothstep(1.0 - left - 0.12, 1.0 - left + 0.12, holes);
                float alpha = mix(0.40, 0.90, streak) * side * kept;
                // Clear and glassy where it leaves the lip.
                alpha *= mix(0.65, 1.0, smoothstep(0.0, 8.0, drop));
                if (alpha < 0.01) {
                    discard;
                }
                vec3 albedo = u_color * (0.80 + 0.45 * streak);
                albedo = mix(albedo, vec3(0.93, 0.95, 0.97), clamp(drop / 220.0, 0.0, 0.5) * streak);
                // Lit on the side the camera sees.
                vec3 n = normalize(v_normal);
                if (dot(n, v_rel) > 0.0) {
                    n = -n;
                }
                vec3 light = lightAt(v_world, n, 1.0, 1.0, shadowsAt(v_rel, n, v_dist));
                fragColor = vec4(throughAir(albedo * light, v_world, v_rel, v_dist), alpha);
            }
            """;

    private final GlShader shader = new GlShader(VERTEX, FRAGMENT);
    private final WorldUniforms uniforms = new WorldUniforms(shader);
    private final int uViewProj = shader.uniform("u_viewProj");
    private final int uCamera = shader.uniform("u_camera");
    private final int uColor = shader.uniform("u_color");
    private final int vao = glGenVertexArrays();
    private final int vbo = glGenBuffers();
    private final int ibo = glGenBuffers();
    private final int indexCount;
    /** The box round all the sheets, to skip them when they are nowhere in view. */
    private final float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE,
            -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};

    WaterfallRenderer(List<Waterfalls.Sheet> sheets) {
        FloatArray vertices = new FloatArray(1 << 16);
        IntArray indices = new IntArray(1 << 16);
        for (Waterfalls.Sheet sheet : sheets) {
            build(sheet, vertices, indices);
        }
        indexCount = indices.size;
        FloatBuffer v = BufferUtils.createFloatBuffer(Math.max(1, vertices.size));
        v.put(vertices.items, 0, vertices.size).flip();
        IntBuffer i = BufferUtils.createIntBuffer(Math.max(1, indices.size));
        i.put(indices.items, 0, indices.size).flip();
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, v, GL_STATIC_DRAW);
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo);
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, i, GL_STATIC_DRAW);
        int stride = FLOATS * Float.BYTES;
        glVertexAttribPointer(0, 3, GL_FLOAT, false, stride, 0L);
        glVertexAttribPointer(1, 3, GL_FLOAT, false, stride, 3L * Float.BYTES);
        glVertexAttribPointer(2, 4, GL_FLOAT, false, stride, 6L * Float.BYTES);
        for (int a = 0; a < 3; a++) {
            glEnableVertexAttribArray(a);
        }
        glBindVertexArray(0);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
    }

    /** Appends a sheet's back and front surfaces. */
    private void build(Waterfalls.Sheet s, FloatArray out, IntArray indices) {
        float lip = s.top() + 1f; // the stream's surface
        float height = lip - s.bottom();
        float widest = s.halfWidth(height) + EDGE_MARGIN;
        int columns = Math.max(2, (int) Math.ceil(2f * widest / COLUMN_SPACING));
        for (int face = 0; face < 2; face++) {
            int first = out.size / FLOATS;
            for (int row = 0; row <= ROWS; row++) {
                float t = row / (float) ROWS;
                float drop = height * (float) Math.pow(t, 1.7);
                float y = lip - drop;
                float a = face == 0 ? s.inner(drop) : s.outer(drop);
                float slope = s.slope(drop);
                // Normal of the curve (out, down) = (slope, -1) turned a quarter: (1, slope) out and up.
                float len = (float) Math.sqrt(1f + slope * slope);
                float sign = face == 0 ? -1f : 1f;
                float nx = sign * s.ux() / len;
                float ny = sign * slope / len;
                float nz = sign * s.uz() / len;
                float half = s.halfWidth(drop);
                float reach = half + EDGE_MARGIN;
                float left = s.frays() ? Math.min(1f, (y - s.bottom()) / Waterfalls.FRAY) : 1f;
                for (int c = 0; c <= columns; c++) {
                    float l = -reach + 2f * reach * c / columns;
                    float x = s.ox() + s.ux() * a + s.px() * l;
                    float z = s.oz() + s.uz() * a + s.pz() * l;
                    out.addAll(x, y, z, nx, ny, nz, l, half, drop, left);
                    grow(x, y, z);
                }
            }
            for (int row = 0; row < ROWS; row++) {
                for (int c = 0; c < columns; c++) {
                    int i0 = first + row * (columns + 1) + c;
                    int i1 = i0 + 1;
                    int i2 = i0 + columns + 1;
                    int i3 = i2 + 1;
                    indices.addAll(i0, i2, i1, i1, i2, i3);
                }
            }
        }
    }

    private void grow(float x, float y, float z) {
        bounds[0] = Math.min(bounds[0], x);
        bounds[1] = Math.min(bounds[1], y);
        bounds[2] = Math.min(bounds[2], z);
        bounds[3] = Math.max(bounds[3], x);
        bounds[4] = Math.max(bounds[4], y);
        bounds[5] = Math.max(bounds[5], z);
    }

    /**
     * Draws the sheets, see-through, over what is drawn so far. The caller has set up blending,
     * depth testing without writing depth, and no face culling.
     */
    void draw(Camera camera, Atmosphere atmosphere, float seconds, ShadowMap shadows, boolean shadowsDrawn) {
        if (indexCount == 0) {
            return;
        }
        float hx = (bounds[3] - bounds[0]) / 2f;
        float hy = (bounds[4] - bounds[1]) / 2f;
        float hz = (bounds[5] - bounds[2]) / 2f;
        if (!camera.frustum.boundsInFrustum(bounds[0] + hx - camera.position.x, bounds[1] + hy - camera.position.y,
                bounds[2] + hz - camera.position.z, hx, hy, hz)) {
            return;
        }
        shader.use();
        glUniformMatrix4fv(uViewProj, false, camera.viewProjection.val);
        glUniform3f(uCamera, camera.position.x, camera.position.y, camera.position.z);
        var c = VoxelType.WATERFALL.getBaseColor();
        glUniform3f(uColor, c.r, c.g, c.b);
        uniforms.set(atmosphere, seconds, shadows, shadowsDrawn);
        glBindVertexArray(vao);
        glDrawElements(GL_TRIANGLES, indexCount, GL_UNSIGNED_INT, 0L);
        glBindVertexArray(0);
    }

    void dispose() {
        glDeleteBuffers(vbo);
        glDeleteBuffers(ibo);
        glDeleteVertexArrays(vao);
        shader.dispose();
    }
}
