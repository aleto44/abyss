package com.example.abyss.render;

import com.example.abyss.life.Figure;
import com.example.abyss.life.Stage;
import org.lwjgl.BufferUtils;

import java.nio.ByteBuffer;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import static org.lwjgl.opengl.GL33.*;

/**
 * Draws what is on a {@link Stage}: people, animals and what they carry, all of them with one call ({@link Movers}). A vertex knows
 * which joint it moves with, and each joint has a matrix. Colours are flat, from a table with a row per look, each cube a shade off its neighbours; the light, the
 * shadows and the air are the terrain's ({@link WorldShaders#COMMON}), and they cast shadows.
 */
final class LifeRenderer {

    private static final int COLOUR_UNIT = 8;

    /** Of {@code i_who}, y is its row of colours, z how open the sky is, w light of its own or, below 0, how far it has faded. */
    private static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec4 a_pos;
            layout(location = 1) in vec4 a_data;
            """ + Movers.GLSL + """
            uniform mat4 u_viewProj;
            uniform vec3 u_camera;
            centroid out vec3 v_rel;
            centroid out vec3 v_world;
            centroid out vec3 v_normal;
            centroid out vec3 v_cell;
            centroid out float v_ao;
            centroid out float v_open;
            centroid out float v_least;
            centroid out float v_dist;
            flat out ivec2 v_colour;
            flat out vec4 v_mesh;
            const vec3 NORMALS[6] = vec3[](
                vec3(1, 0, 0), vec3(-1, 0, 0), vec3(0, 1, 0),
                vec3(0, -1, 0), vec3(0, 0, 1), vec3(0, 0, -1));
            void main() {
                vec3 rel = moved(a_pos.xyz, a_data.z);
                vec3 n = NORMALS[int(a_pos.w)];
                gl_Position = u_viewProj * vec4(rel, 1.0);
                v_rel = rel;
                v_world = u_camera + rel;
                vec3 way = turned(n);
                v_normal = way / max(1e-6, length(way));
                v_mesh = i_mesh;
                v_cell = a_pos.xyz - 0.5 * n;
                v_ao = a_data.y / 3.0;
                v_open = i_who.z;
                v_least = i_who.w;
                v_dist = length(rel);
                v_colour = ivec2(int(a_data.x), int(i_who.y));
            }
            """;

    private static final String FRAGMENT = WorldShaders.COMMON + """
            centroid in vec3 v_rel;
            centroid in vec3 v_world;
            centroid in vec3 v_normal;
            centroid in vec3 v_cell;
            centroid in float v_ao;
            centroid in float v_open;
            centroid in float v_least;
            centroid in float v_dist;
            flat in ivec2 v_colour;
            uniform sampler2D u_colours;
            out vec4 fragColor;
            void main() {
            #ifdef PEEL
                if (!behindGlass(v_rel)) {
                    discard;
                }
            #endif
                vec4 c = texelFetch(u_colours, v_colour, 0);
                vec3 albedo = c.rgb * (0.82 + 0.3 * c.rgb); // about as bright as the blocks' colours
                // Each cube a shade of its own, until they are too small to tell apart.
                float grain = hash(floor(v_cell)) - 0.5;
                albedo *= 1.0 + 0.16 * grain * (1.0 - smoothstep(10.0, 28.0, v_dist));
                float ao = mix(0.55, 1.0, v_ao);
                vec3 light = lightAt(v_world, normalize(v_normal), ao, v_open, shadowsAt(v_rel, v_normal, v_dist));
                light = max(light, vec3(v_least * ao * (0.45 + 0.55 * abs(dot(normalize(v_normal), normalize(v_rel))))));
                vec3 colour = albedo * mix(light, vec3(2.2 - 1.8 * inDark(v_world)), c.a); // what glows is dim in a Dark Lantern's dark too
                fragColor = vec4(throughAir(colour, v_world, v_rel, v_dist), 1.0);
            }
            """;

    /**
     * The same for who is fading, right before the camera: a screen door, with more holes the further they have. Apart from
     * the other, because a shader that can discard loses the early depth test.
     */
    private static final String FADING = FRAGMENT.replace("out vec4 fragColor;", """
            flat in vec4 v_mesh;
            out vec4 fragColor;""").replace("vec4 c = texelFetch(u_colours, v_colour, 0);", """
            const float DOOR[16] = float[](
                    0.0, 8.0, 2.0, 10.0, 12.0, 4.0, 14.0, 6.0, 3.0, 11.0, 1.0, 9.0, 15.0, 7.0, 13.0, 5.0);
                ivec2 cell = ivec2(gl_FragCoord.xy) & 3;
                if (v_least > -1.5 && -v_least > (DOOR[cell.y * 4 + cell.x] + 0.5) / 16.0) {
                    discard;
                }
                vec4 c = texelFetch(u_colours, v_colour, 0);
                if (v_least < -1.5) {
                    // Made as far as this: cube by cube from the heart outwards, blood where it goes on, and blood in it.
                    float made = -v_least - 2.0;
                    vec3 cube = floor(v_cell);
                    vec3 off = v_mesh.xyz + (cube + 0.5) * v_mesh.w - vec3(0.0, 38.0, 1.0);
                    float g = min(0.97, length(off * vec3(1.25, 1.0, 1.0)) / 41.0 * 0.9 + hash(floor(cube / 3.0)) * 0.1 + hash(cube) * 0.05);
                    float h = hash(cube.yzx + 7.0);
                    vec4 blood = h < 0.45 ? vec4(1.0, 0.23, 0.27, 0.75) : vec4(0.5, 0.06, 0.1, 0.1);
                    if (g > made + 0.13 || g > made && h > 0.13 * (1.0 - (g - made) / 0.13)) {
                        discard;
                    }
                    if (g > made - 0.07 || !gl_FrontFacing) {
                        c = blood;
                    }
                }""");

    /** What figures are drawn with. */
    private static final class Program {
        final GlShader shader;
        final WorldUniforms uniforms;
        final int uViewProj;
        final int uCamera;
        final int uColours;

        Program(String fragment) {
            shader = new GlShader(VERTEX, fragment);
            uniforms = new WorldUniforms(shader);
            uViewProj = shader.uniform("u_viewProj");
            uCamera = shader.uniform("u_camera");
            uColours = shader.uniform("u_colours");
            Movers.link(shader);
        }
    }

    private final Movers movers;
    private final Program solid = new Program(FRAGMENT);
    private final Program fading = new Program(FADING);
    private final Map<Figure, Movers.Mesh[]> meshes = new IdentityHashMap<>();
    /** The number of the first of the frame's among the movers, and which orders draw those in view: the whole ones, then the fading. */
    private int first;
    private int solidFrom;
    private int fadingFrom;
    private int shownTo;
    private final int colourTexture = glGenTextures();
    private int coloursUploaded;
    private int colourRows;
    /** What was drawn last frame. */
    int drawn;
    long quads;

    LifeRenderer(Movers movers) {
        this.movers = movers;
    }

    /**
     * Most meshes sent to the GPU in a frame: a town come to all at once has dozens. Whoever has none yet appears a
     * few frames later.
     */
    int most = Integer.MAX_VALUE;
    private int room;

    /** Adds the figures to the frame's movers. */
    void gather(Stage stage) {
        room = most;
        first = movers.next();
        if (stage.batches().isEmpty()) {
            return;
        }
        colours(stage.palettes());
        int joints = movers.matrices(stage.joints(), stage.jointCount());
        for (Stage.Batch b : stage.batches()) {
            Figure.Mesh m = b.figure.mesh(b.lod);
            for (int i = 0; i < b.count * 4; i += 4) {
                movers.someone(joints + b.members[i], b.members[i + 1], b.members[i + 2], b.members[i + 3],
                        m.originX(), m.originY(), m.originZ(), m.cube());
            }
        }
    }

    private void colours(List<int[]> rows) {
        if (rows.size() == coloursUploaded) {
            return;
        }
        glBindTexture(GL_TEXTURE_2D, colourTexture);
        if (rows.size() > colourRows) {
            colourRows = Math.max(1024, Integer.highestOneBit(rows.size()) * 2);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, Stage.COLOURS, colourRows, 0, GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
            coloursUploaded = 0;
        }
        ByteBuffer data = BufferUtils.createByteBuffer(Stage.COLOURS * (rows.size() - coloursUploaded) * 4);
        for (int r = coloursUploaded; r < rows.size(); r++) {
            int[] row = rows.get(r);
            for (int i = 0; i < row.length; i++) {
                int at = ((r - coloursUploaded) * Stage.COLOURS + i) * 4;
                data.put(at, (byte) (row[i] >> 16)).put(at + 1, (byte) (row[i] >> 8)).put(at + 2, (byte) row[i]);
                data.put(at + 3, (byte) ((row[i] >>> 24) * 2));
            }
        }
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, coloursUploaded, Stage.COLOURS, rows.size() - coloursUploaded, GL_RGBA, GL_UNSIGNED_BYTE, data);
        glBindTexture(GL_TEXTURE_2D, 0);
        coloursUploaded = rows.size();
    }

    /** Its mesh on the GPU, sent there if there is still room for one this frame; else null. */
    private Movers.Mesh mesh(Figure figure, int lod) {
        Movers.Mesh[] mine = meshes.computeIfAbsent(figure, f -> new Movers.Mesh[Figure.LODS]);
        if (mine[lod] == null && room-- > 0) {
            mine[lod] = movers.put(figure.mesh(lod).vertices());
        }
        return mine[lod];
    }

    /** What is laid out before the eyes casts none: it is on the screen, not in the world. */
    private static boolean casts(Stage.Batch b, int i, ShadowMap shadows, int cascade) {
        return b.members[i + 3] <= 0 && b.members[i + 3] > -1.5f && shadows.touches(cascade, b.at[i], b.at[i + 1], b.at[i + 2], b.at[i + 3]);
    }

    /** Has them cast their shadows into a cascade: into the last none do. */
    void cast(Stage stage, ShadowMap shadows, int cascade) {
        if (cascade <= 2) {
            order(stage, (b, i) -> casts(b, i, shadows, cascade), (b, i) -> shadows.over(cascade, b.at[i], b.at[i + 1], b.at[i + 2], b.at[i + 3]));
        }
    }

    /** The number of the stage's first figure among the frame's movers; the others follow it, batch by batch. */
    int first() {
        return first;
    }

    /** Has some of a batch drawn, from this one of the frame's movers on. */
    void order(Stage.Batch b, int number, int count) {
        Movers.Mesh mesh = mesh(b.figure, b.lod);
        if (mesh != null) {
            movers.order(mesh, number, count);
        }
    }

    /** Has those in view drawn. */
    void show(Stage stage, Camera camera) {
        solidFrom = movers.orders();
        quads = order(stage, (b, i) -> !b.fades && inView(b, i, camera), null);
        fadingFrom = movers.orders();
        quads += order(stage, (b, i) -> b.fades && inView(b, i, camera), null);
        shownTo = movers.orders();
        drawn = stage.figures();
        // With the room that is left, a mesh for those who may come into view next.
        while (room > 0 && !stage.about().isEmpty()) {
            Stage.About next = stage.about().remove(stage.about().size() - 1);
            mesh(next.figure(), next.lod());
        }
    }

    private static boolean inView(Stage.Batch b, int i, Camera camera) {
        return camera.frustum.sphereInFrustum(b.at[i], b.at[i + 1], b.at[i + 2], b.at[i + 3]);
    }

    void draw(Stage stage, Camera camera, Atmosphere atmosphere, float seconds, ShadowMap shadows, boolean shadowsDrawn) {
        for (Program p : new Program[]{solid, fading}) {
            boolean fades = p == fading;
            int from = fades ? fadingFrom : solidFrom;
            int to = fades ? shownTo : fadingFrom;
            if (from == to) {
                continue;
            }
            p.shader.use();
            glUniformMatrix4fv(p.uViewProj, false, camera.viewProjection.val);
            glUniform3f(p.uCamera, camera.position.x, camera.position.y, camera.position.z);
            p.uniforms.set(atmosphere, seconds, shadows, shadowsDrawn);
            glUniform1i(p.uColours, COLOUR_UNIT);
            glActiveTexture(GL_TEXTURE0 + COLOUR_UNIT);
            glBindTexture(GL_TEXTURE_2D, colourTexture);
            glActiveTexture(GL_TEXTURE0);
            boolean open = fades && stage.batches().stream().anyMatch(b -> b.fades && b.members[3] < -1.5f); // half made, one sees into them
            if (open) {
                glDisable(GL_CULL_FACE);
            }
            movers.draw(from, to);
            if (open) {
                glEnable(GL_CULL_FACE);
            }
        }
    }

    /** Draws the whole ones in view once more, but only what lies behind rock that has turned to glass. */
    void drawBehind(Camera camera, Atmosphere atmosphere, float seconds, ShadowMap shadows, boolean shadowsDrawn, GlassRock glass) {
        if (solidFrom == fadingFrom) {
            return;
        }
        behind.shader.use();
        glUniformMatrix4fv(behind.viewProj, false, camera.viewProjection.val);
        glUniform3f(behind.camera, camera.position.x, camera.position.y, camera.position.z);
        behind.uniforms.set(atmosphere, seconds, shadows, shadowsDrawn);
        glass.say(behind, camera);
        glUniform1i(behind.shader.uniform("u_colours"), COLOUR_UNIT);
        glActiveTexture(GL_TEXTURE0 + COLOUR_UNIT);
        glBindTexture(GL_TEXTURE_2D, colourTexture);
        glActiveTexture(GL_TEXTURE0);
        movers.draw(solidFrom, fadingFrom);
    }

    /** Draws only what lies behind rock that has turned to glass. */
    private final GlassRock.Program behind = new GlassRock.Program(VERTEX, GlassRock.peeled(FRAGMENT));

    private interface Seen {
        boolean test(Stage.Batch batch, int at);
    }

    private interface Each {
        void take(Stage.Batch batch, int at);
    }

    /** Orders every batch with anyone in it to be seen, and tells of each one drawn. Says how many quads that is. */
    private long order(Stage stage, Seen seen, Each each) {
        int number = first;
        long total = 0;
        for (Stage.Batch b : stage.batches()) {
            // From the first in sight to the last: they were added by whoever stands together, so few are drawn in vain.
            int from = 0;
            int to = b.count;
            while (from < to && !seen.test(b, from * 4)) {
                from++;
            }
            while (to > from && !seen.test(b, (to - 1) * 4)) {
                to--;
            }
            Movers.Mesh mesh = from < to ? mesh(b.figure, b.lod) : null;
            if (mesh != null) {
                movers.order(mesh, number + from, to - from);
                total += (long) mesh.quads() * (to - from);
                for (int i = from; each != null && i < to; i++) {
                    each.take(b, i * 4);
                }
            }
            number += b.count;
        }
        return total;
    }

    void dispose() {
        glDeleteTextures(colourTexture);
        solid.shader.dispose();
        fading.shader.dispose();
        behind.shader.dispose();
    }
}
