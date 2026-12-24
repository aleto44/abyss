package com.example.abyss.render;

import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.example.abyss.world.gen.island.Waterfalls;
import org.lwjgl.BufferUtils;
import org.lwjgl.PointerBuffer;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.List;

import static org.lwjgl.opengl.GL33.*;

/**
 * The pit's waterfalls and rapids, each drawn as one closed body of water instead of its blocks
 * (whose {@code WATERFALL} type has no faces), along the arc the generator fills
 * ({@link Waterfalls.Sheet}): level over the lip on top of the stream's surface, then bending
 * down, swelling and spreading as it falls. It has a back (wall side), two sides and a front, and a
 * patch of foam on the pool where it lands.
 * <p>
 * Built once; every one in view is drawn whole, near and far, so it looks the same from across the pit as
 * up close. In the fragment shader:
 * <ul>
 *   <li>its pattern is in sixteenths of a block like the terrain's faces, in a few flat tones from
 *       the stream's blue to white;</li>
 *   <li>streaks run down it, stretching and speeding up as the water falls (they run on the
 *       square root of the drop, as a falling body's time does), whiter lower down, at the sides
 *       and where it lands;</li>
 *   <li>where a sheet's water thins out ({@link Waterfalls.Sheet#left}) it parts into strands, the
 *       strands into separate clots, fewer and smaller, until nothing is left;</li>
 *   <li>light, shadows and air are the terrain's ({@link WorldShaders#COMMON}).</li>
 * </ul>
 */
final class WaterfallRenderer {

    /** Most rows down a sheet, bunched towards the lip, and the spacing of columns across it. */
    static final int ROWS = 72;
    static final float COLUMN_SPACING = 1.5f;
    /** Rows on the level stretch over the lip, and how far upstream it starts. */
    private static final int CREST_ROWS = 3;
    private static final float CREST = 1.5f;
    /** How far above the stream's and the pool's surface the water lies, so they don't fight. */
    private static final float ABOVE = 0.05f;
    /** {@code a_sheet.w} of a patch of foam. */
    private static final float FOAM = -1f;
    private static final int FLOATS = 11;

    private static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec3 a_pos;
            layout(location = 1) in vec3 a_normal;
            layout(location = 2) in vec4 a_sheet;
            layout(location = 3) in float a_left;

            uniform mat4 u_viewProj;
            uniform vec3 u_camera;

            out vec3 v_rel;
            out vec3 v_world;
            out vec3 v_normal;
            out vec4 v_sheet;
            out float v_left;
            out float v_dist;

            void main() {
                vec3 rel = a_pos - u_camera;
                gl_Position = u_viewProj * vec4(rel, 1.0);
                v_rel = rel;
                v_world = a_pos;
                v_normal = a_normal;
                v_sheet = a_sheet;
                v_left = a_left;
                v_dist = length(rel);
            }
            """;

    private static final String FRAGMENT = WorldShaders.COMMON + """
            in vec3 v_rel;
            in vec3 v_world;
            in vec3 v_normal;
            in vec4 v_sheet;
            in float v_left;
            in float v_dist;

            out vec4 fragColor;

            // Noise that gives way to its mean once its grain is finer than a pixel.
            float grain(vec2 p, float cellsPerPixel) {
                return mix(vnoise(p), 0.5, smoothstep(0.35, 1.0, cellsPerPixel));
            }

            // How far in from its full width the water's sides wander (the same as ragged() in Java).
            float raggedness(float halfWidth, float fallen) {
                return min(0.9, 0.3 * halfWidth + 0.02 * fallen) * smoothstep(0.0, 3.0, fallen);
            }

            void main() {
                // x: blocks across from the middle, y: half the water's width there, z: blocks
                // fallen (negative on the level stretch upstream of the lip), w: blocks left to
                // where it lands, or FOAM on the pool (z is then blocks out from where it lands).
                // v_left: how much of the water is left, 1 down to 0.
                float halfWidth = v_sheet.y;
                float px = max(fwidth(v_sheet.x), 1e-4);
                // In texels, as long as they are bigger than a pixel.
                float across = px < 0.06 ? (floor(v_sheet.x * 16.0) + 0.5) / 16.0 : v_sheet.x;
                float drop = px < 0.06 ? (floor(v_sheet.z * 16.0) + 0.5) / 16.0 : v_sheet.z;
                float foam;
                float alpha;
                if (v_sheet.w < -0.5) {
                    // Churning on the pool, spreading from where the water comes down.
                    float d = length(vec2(across / (halfWidth + 0.4), drop / 1.9));
                    float churn = 0.6 * grain(vec2(across * 1.7 + 5.0, d * 3.0 - u_time * 1.1), px * 1.7)
                            + 0.4 * grain(vec2(across * 4.3, drop * 4.3 + u_time * 0.9), px * 4.3);
                    foam = 0.55 + churn * 0.7;
                    if (churn < d * 0.95 - 0.15) {
                        discard;
                    }
                    alpha = 0.92;
                } else {
                    float left = v_left;
                    float toLanding = v_sheet.w;
                    float fallen = max(drop, 0.0);
                    float along = drop < 0.0 ? drop * 1.2 : 2.4 * (sqrt(1.0 + drop) - 1.0);
                    float flow = along - u_time * 3.0;
                    float streak = 0.50 * grain(vec2(across * 1.3 + 3.0, flow * 0.8), px * 1.3)
                            + 0.32 * grain(vec2(across * 3.3, flow * 1.5), px * 3.3)
                            + 0.18 * grain(vec2(across * 7.0, flow * 2.6), px * 7.0);
                    // Ragged sides, more so the further it has fallen.
                    float rag = 0.7 * grain(vec2(across * 0.9 + 13.0, flow * 1.3), px)
                            + 0.3 * grain(vec2(across * 4.0 + 29.0, flow * 2.9), px * 4.0);
                    float inside = halfWidth - abs(v_sheet.x) - rag * raggedness(halfWidth, fallen);
                    if (inside < 0.0) {
                        discard;
                    }
                    // Thinning out: it parts into strands, and those into clots that come apart
                    // further down, some long before others.
                    if (left < 1.0) {
                        float strands = 0.62 * vnoise(vec2(across * 1.1 + 7.0, flow * 0.45))
                                + 0.38 * vnoise(vec2(across * 3.3, flow * 1.3));
                        float clots = 0.6 * vnoise(vec2(across * 0.7 + 31.0, flow * 1.9))
                                + 0.4 * vnoise(vec2(across * 2.6 + 3.0, flow * 4.7));
                        float torn = mix(clots, strands, smoothstep(0.15, 0.75, left));
                        // Which stretches of the fall go first.
                        torn += 0.25 * (vnoise(vec2(v_world.x * 0.05 + v_world.z * 0.07, flow * 0.17)) - 0.5);
                        if (torn > 0.10 + 0.95 * pow(left, 0.75)) {
                            discard;
                        }
                    }
                    foam = 0.15 + 1.25 * (streak - 0.28)
                            + 0.22 * smoothstep(0.0, 60.0, fallen)
                            + 0.30 * (1.0 - smoothstep(0.0, 0.45, inside))
                            + 0.55 * (1.0 - smoothstep(0.0, 1.0 + 0.05 * fallen, toLanding))
                            + 0.35 * (1.0 - left);
                    alpha = mix(0.80, 0.97, clamp(foam, 0.0, 1.0));
                    // Upstream of the lip it is only streaks gathering on the stream.
                    alpha *= drop < 0.0 ? smoothstep(-2.2, -0.4, drop + 0.9 * (streak - 0.5)) : 1.0;
                }
                foam = clamp(foam, 0.0, 1.0);
                // A few flat tones up close, where texels show.
                foam = px < 0.06 ? floor(foam * 6.0 + 0.5) / 6.0 : foam;
                vec3 albedo = foam < 0.5 ? mix(vec3(0.10, 0.30, 0.64), vec3(0.40, 0.62, 0.83), foam * 2.0)
                        : mix(vec3(0.40, 0.62, 0.83), vec3(0.87, 0.91, 0.94), foam * 2.0 - 1.0);
                // Lit on the side the camera sees; light goes through it, so it is never lit by its
                // face alone.
                vec3 n = normalize(v_normal);
                if (dot(n, v_rel) > 0.0) {
                    n = -n;
                }
                vec3 lit = normalize(n + vec3(0.0, 0.8, 0.0));
                vec3 light = lightAt(v_world, lit, 1.0, 1.0, shadowsAt(v_rel, n, v_dist));
                fragColor = vec4(throughAir(albedo * light, v_world, v_rel, v_dist), alpha);
            }
            """;

    private final GlShader shader = new GlShader(VERTEX, FRAGMENT);
    private final WorldUniforms uniforms = new WorldUniforms(shader);
    private final int uViewProj = shader.uniform("u_viewProj");
    private final int uCamera = shader.uniform("u_camera");
    private final int vao = glGenVertexArrays();
    private final int vbo = glGenBuffers();
    private final int ibo = glGenBuffers();
    /** Where each sheet's indices begin, and at last where they end. */
    private final int[] starts;
    /** The box round each: its lowest corner and its highest. */
    private final float[] bounds;
    /** Those in view, as the card is told of them. */
    private final IntBuffer counts;
    private final PointerBuffer offsets;

    WaterfallRenderer(List<Waterfalls.Sheet> sheets) {
        FloatArray vertices = new FloatArray(1 << 16);
        IntArray indices = new IntArray(1 << 16);
        starts = new int[sheets.size() + 1];
        bounds = new float[sheets.size() * 6];
        for (int s = 0; s < sheets.size(); s++) {
            int from = vertices.size;
            build(sheets.get(s), vertices, indices);
            starts[s + 1] = indices.size;
            for (int c = 0; c < 3; c++) {
                float low = Float.MAX_VALUE;
                float high = -Float.MAX_VALUE;
                for (int v = from + c; v < vertices.size; v += FLOATS) {
                    low = Math.min(low, vertices.items[v]);
                    high = Math.max(high, vertices.items[v]);
                }
                bounds[s * 6 + c] = low;
                bounds[s * 6 + 3 + c] = high;
            }
        }
        counts = BufferUtils.createIntBuffer(sheets.size() + 1);
        offsets = BufferUtils.createPointerBuffer(sheets.size() + 1);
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
        glVertexAttribPointer(3, 1, GL_FLOAT, false, stride, 10L * Float.BYTES);
        for (int a = 0; a < 4; a++) {
            glEnableVertexAttribArray(a);
        }
        glBindVertexArray(0);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
    }

    /** Appends a sheet: its back, its sides, its front with the level stretch over the lip, and its foam. */
    private void build(Waterfalls.Sheet s, FloatArray out, IntArray indices) {
        float lip = s.top() + 1f + ABOVE; // on the stream's surface
        float height = lip - s.bottom();
        int columns = Math.max(1, (int) Math.ceil(2f * s.halfWidth(height) / COLUMN_SPACING));
        int rows = Math.min(ROWS, 6 + (int) (height * 0.6f));
        // The back first and the front last: blended in that order from the pit's side.
        surface(s, out, indices, lip, height, rows, columns, 0);
        surface(s, out, indices, lip, height, rows, 1, 1);
        surface(s, out, indices, lip, height, rows, 1, 2);
        surface(s, out, indices, lip, height, rows, columns, 3);
        if (!s.frays()) {
            foam(s, out, indices, height);
        }
    }

    /** One surface of a sheet: {@code face} 0 the back, 1 and 2 the sides, 3 the front. */
    private void surface(Waterfalls.Sheet s, FloatArray out, IntArray indices, float lip, float height, int rows,
                         int columns, int face) {
        int first = out.size / FLOATS;
        int crest = face == 3 ? CREST_ROWS : 0;
        for (int row = -crest; row <= rows; row++) {
            float drop = row <= 0 ? 0f : height * (float) Math.pow(row / (float) rows, 1.7);
            float y = lip - drop;
            float back = s.back(drop);
            float front = s.front(drop);
            float a = face == 3 ? front : back;
            float ahead = Math.max(0.05f, 0.02f * drop);
            float slope = ((face == 3 ? s.front(drop + ahead) : s.back(drop + ahead)) - a) / ahead;
            // Normal of the curve (out, down) = (slope, -1) turned a quarter: (1, slope) out and up.
            float len = (float) Math.sqrt(1f + slope * slope);
            float sign = face == 0 ? -1f : 1f;
            float nx = sign * s.ux() / len;
            float ny = sign * slope / len;
            float nz = sign * s.uz() / len;
            float fallen = drop;
            if (row < 0) {
                // Upstream, level with the stream.
                float t = row / (float) crest;
                a += t * (front + CREST);
                fallen = t * (front + CREST);
                nx = nz = 0f;
                ny = 1f;
            }
            float half = s.halfWidth(drop);
            float left = s.left(y);
            float toLanding = s.frays() ? 1000f : Math.max(0f, y - s.bottom());
            for (int c = 0; c <= columns; c++) {
                float l = -half + 2f * half * c / columns;
                float at = a;
                if (face == 1 || face == 2) {
                    // As far out as the ragged edges of the front and back never come in.
                    float side = face == 1 ? -1f : 1f;
                    l = side * (half - ragged(half, drop));
                    at = back + (front - back) * c;
                    nx = side * s.px();
                    ny = 0f;
                    nz = side * s.pz();
                }
                float x = s.ox() + s.ux() * at + s.px() * l;
                float z = s.oz() + s.uz() * at + s.pz() * l;
                // The sides go on with the pattern round the corner.
                float across = face == 1 ? l + 0.45f * half * c : face == 2 ? l - 0.45f * half * c : l;
                // The sides themselves are whole: as if far from any edge.
                out.addAll(x, y, z, nx, ny, nz, across, face == 1 || face == 2 ? half + 10f : half, fallen, toLanding, left);
            }
        }
        grid(indices, first, rows + crest, columns);
    }

    /** How far in from its full width a sheet's sides wander after falling {@code drop} blocks. */
    private static float ragged(float half, float drop) {
        float t = Math.min(1f, drop / 3f);
        return Math.min(0.9f, 0.3f * half + 0.02f * drop) * t * t * (3f - 2f * t);
    }

    /** The churning patch on the pool where a sheet lands. */
    private void foam(Waterfalls.Sheet s, FloatArray out, IntArray indices, float height) {
        int first = out.size / FLOATS;
        float half = s.halfWidth(height);
        float from = s.back(height) - 0.4f;
        float to = s.front(height) + (s.rapid() ? 0.5f : 1.8f);
        float middle = 0.5f * (s.back(height) + s.front(height));
        float y = s.bottom() + ABOVE;
        for (int row = 0; row <= 1; row++) {
            float a = row == 0 ? from : to;
            // Counted so that the patch's rim comes out at 1.9 (see the shader).
            float z0 = row == 0 ? (from - middle) : 1.9f;
            for (int c = 0; c <= 1; c++) {
                float l = -half + 2f * half * c;
                float x = s.ox() + s.ux() * a + s.px() * l;
                float z = s.oz() + s.uz() * a + s.pz() * l;
                out.addAll(x, y, z, 0f, 1f, 0f, l, half, z0, FOAM, 1f);
            }
        }
        grid(indices, first, 1, 1);
    }

    private static void grid(IntArray indices, int first, int rows, int columns) {
        for (int row = 0; row < rows; row++) {
            for (int c = 0; c < columns; c++) {
                int i0 = first + row * (columns + 1) + c;
                int i2 = i0 + columns + 1;
                indices.addAll(i0, i2, i0 + 1, i0 + 1, i2, i2 + 1);
            }
        }
    }

    /** Lists the sheets in view, in the order they were built in; those that follow one another as one piece. */
    private void gather(Camera camera) {
        counts.clear();
        offsets.clear();
        int from = -1;
        for (int s = 0; s < starts.length; s++) {
            boolean seen = false;
            if (s < starts.length - 1) {
                int b = s * 6;
                float hx = (bounds[b + 3] - bounds[b]) / 2f;
                float hy = (bounds[b + 4] - bounds[b + 1]) / 2f;
                float hz = (bounds[b + 5] - bounds[b + 2]) / 2f;
                seen = camera.seesFar(bounds[b] + hx - camera.position.x, bounds[b + 1] + hy - camera.position.y,
                        bounds[b + 2] + hz - camera.position.z, hx, hy, hz);
            }
            if (seen && from < 0) {
                from = starts[s];
            } else if (!seen && from >= 0) {
                counts.put(starts[s] - from);
                offsets.put((long) from * Integer.BYTES);
                from = -1;
            }
        }
        counts.flip();
        offsets.flip();
    }

    /**
     * Draws the sheets, see-through, over what is drawn so far. The caller has set up blending,
     * depth testing without writing depth, and no face culling.
     */
    void draw(Camera camera, Atmosphere atmosphere, float seconds, ShadowMap shadows, boolean shadowsDrawn) {
        gather(camera);
        if (!counts.hasRemaining()) {
            return;
        }
        shader.use();
        glUniformMatrix4fv(uViewProj, false, camera.viewProjection.val);
        glUniform3f(uCamera, camera.position.x, camera.position.y, camera.position.z);
        uniforms.set(atmosphere, seconds, shadows, shadowsDrawn);
        glBindVertexArray(vao);
        glMultiDrawElements(GL_TRIANGLES, counts, GL_UNSIGNED_INT, offsets);
        glBindVertexArray(0);
    }

    void dispose() {
        glDeleteBuffers(vbo);
        glDeleteBuffers(ibo);
        glDeleteVertexArrays(vao);
        shader.dispose();
    }
}
