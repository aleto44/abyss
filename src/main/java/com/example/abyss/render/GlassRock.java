package com.example.abyss.render;

import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.chunk.ChunkPos;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;
import org.lwjgl.BufferUtils;

import java.nio.ByteBuffer;
import java.util.List;

import static org.lwjgl.opengl.GL33.*;

/**
 * Rock that turns to glass in the light of a Rock-sight Lantern, wherever one burns ({@link Atmosphere#glass}).
 * <p>
 * The world is drawn as ever. Then what lies right behind the surfaces in front is drawn into a picture of its own ({@link #behind}): the walls and floors of
 * caves, people, creatures and things, lit by the lantern straight through the rock. Last, the rock's faces within its reach are drawn once more
 * over themselves ({@link #faces}): each pixel follows its ray into the rock, block by block, through a box of the blocks round the lantern. Where the ray comes out
 * into a hollow the face is faint and the picture behind shows; where all is rock as far as the light goes, the face stays, a little darker.
 * <p>
 * Nothing is meshed again for it, and with no such lantern about nothing of it runs.
 */
final class GlassRock implements World.Watcher {

    /** A side of the box of blocks round each lantern. More than twice what any of them reaches. */
    private static final int WIDE = 32;
    /** The see-through pass uses the first two later on in the frame. */
    private static final int BEHIND_UNIT = 4;
    private static final int FIRST_UNIT = 5;
    private static final int BLOCKS_UNIT = 1;
    private static final float[] COLOUR = {1.02f, 0.88f, 0.62f};

    /**
     * What a shader needs that draws what is behind the glass (with {@code PEEL} defined): {@code behindGlass}, whether a point is to be drawn at all, and
     * {@code glassLight}, the light that goes through rock.
     */
    static final String GLSL = """
            // Where the lanterns are and how far each reaches; and the camera.
            uniform vec4 u_glass[%1$d];
            uniform int u_glassCount;
            uniform vec3 u_glassColour;
            uniform vec3 u_glassEye;
            // How far off the surfaces in front are, as depth.
            uniform sampler2D u_first;

            vec3 glassLight(vec3 world, vec3 n) {
                vec3 sum = vec3(0.0);
                for (int i = 0; i < u_glassCount; i++) {
                    vec3 to = u_glass[i].xyz - world;
                    float d = length(to);
                    float left = 1.0 - smoothstep(0.9, 2.4, d / u_glass[i].w);
                    float facing = 0.42 + 0.58 * max(dot(n, to) / max(d, 0.3), 0.0);
                    sum += u_glassColour * left * facing / (0.85 + 0.022 * d);
                }
                return sum;
            }

            // Whether a point (rel from the camera) is behind the surface in front, and that near enough to a lantern to be glass.
            bool behindGlass(vec3 rel) {
                float dist = length(rel);
                float slope = fwidth(dist);
                float first = texelFetch(u_first, ivec2(gl_FragCoord.xy), 0).r;
                float share = gl_FragCoord.z / max(first, 1e-9);
                if (dist * (1.0 - share) < 0.03 + slope) {
                    return false;
                }
                vec3 at = u_glassEye + rel * share;
                for (int i = 0; i < u_glassCount; i++) {
                    if (distance(at, u_glass[i].xyz) < u_glass[i].w + 1.5) {
                        return true;
                    }
                }
                return false;
            }
            """.formatted(Atmosphere.GLASSES);

    /** What of the rock's own face is left where there is a hollow behind it, and where there is none. */
    private static final String FACE = """
            centroid in vec4 v_color;
            centroid in float v_ao;
            centroid in float v_open;
            flat in int v_material;
            centroid in vec3 v_local;
            flat in vec3 v_normal;
            centroid in float v_dist;
            centroid in vec3 v_rel;
            flat in vec3 v_origin;
            flat in float v_scale;
            uniform sampler2D u_behind;
            // The blocks round each lantern, one box after another: what each is made of, 0 for nothing.
            uniform usampler3D u_blocks;
            uniform ivec3 u_corner[%1$d];
            // Whether whoever looks is where the lantern is: then what it lights without going through rock is nothing new to them.
            uniform int u_same[%1$d];
            const int WIDE = %2$d;
            const float KEPT_HOLLOW = 0.15;
            const float KEPT_ROCK = 0.46;
            out vec4 fragColor;

            %3$s

            // Thin lines along the edges of blocks, for a place on a face: 1 on one, 0 off it. They come and go, as they do in real glass.
            float edges(vec3 at, vec3 n, float dist) {
                vec3 f = min(fract(at), 1.0 - fract(at)) + abs(n);
                float near = min(f.x, min(f.y, f.z));
                float foot = 0.0011 * dist;
                float some = smoothstep(0.30, 0.62, vnoise(at.xz * 0.9 + at.y * vec2(0.7, 1.1)));
                return (1.0 - smoothstep(0.012, 0.028 + foot, near)) * min(1.0, 0.02 / foot) * (0.25 + 0.75 * some);
            }

            // What the blocks round a lantern are made of.
            int blockAt(ivec3 at, int which) {
                ivec3 cell = at - u_corner[which];
                if (any(lessThan(cell, ivec3(0))) || any(greaterThanEqual(cell, ivec3(WIDE)))) {
                    return -1;
                }
                return int(texelFetch(u_blocks, ivec3(cell.xy, cell.z + which * WIDE), 0).r);
            }

            // Whether the lantern's light gets to a place without going through any rock.
            bool litAnyway(vec3 from, int which) {
                vec3 to = u_glass[which].xyz - from;
                int steps = int(length(to) * 3.0);
                for (int i = 1; i < steps; i++) {
                    if (blockAt(ivec3(floor(from + to * float(i) / float(steps))), which) > 0) {
                        return false;
                    }
                }
                return true;
            }

            // A speck of something in the glass, one in some blocks: how much of it a ray through that block meets.
            float speck(ivec3 at, vec3 from, vec3 way) {
                vec3 b = vec3(at);
                float h = hash(b + 0.37);
                if (h > 0.45) {
                    return 0.0;
                }
                vec3 where = b + 0.15 + 0.7 * vec3(hash(b.yzx + 1.7), hash(b.zxy + 4.1), hash(b + 7.9));
                vec3 off = where - from;
                vec3 miss = abs(off - way * dot(off, way));
                float size = 0.012 + 0.28 * h * h;
                return step(max(miss.x, max(miss.y, miss.z)), size) * (0.4 + 0.6 * hash(b.zyx + 3.3));
            }

            // How bright the sky is on a face, 0 to 1: as with any glass, one sees less through it the brighter it is on this side.
            float skyOn(vec3 world) {
                float under = dot(shaftLight(world, v_normal, v_ao, v_open, 0.6), vec3(0.33)) * u_light;
                float sky = mix(under, 0.9 * v_open, smoothstep(SUN_GONE_Y, SUN_FULL_Y, world.y)) * u_daylight.g;
                return smoothstep(0.22, 0.60, sky);
            }

            // What the picture of what is behind has here. Along edges it can be a pixel off from where the blocks say.
            vec4 pictured() {
                ivec2 at = ivec2(gl_FragCoord.xy);
                vec4 there = texelFetch(u_behind, at, 0);
                for (int i = 0; i < 4 && there.a < 0.5; i++) {
                    there = texelFetch(u_behind, at + ivec2(i == 0 ? 1 : i == 1 ? -1 : 0, i == 2 ? 1 : i == 3 ? -1 : 0), 0);
                }
                return there;
            }

            void main() {
                if (!isGlassy(v_material)) {
                    discard;
                }
                vec3 world = (v_local + v_origin) * v_scale;
                vec3 inside = world - v_normal * 0.01;
                // The light gives out here sooner and there later, a small cube at a time.
                float rough = 3.0 * (vnoise(inside.xz * 0.45 + inside.y * vec2(0.31, 0.17)) - 0.5) + 1.7 * (hash(floor(inside * 4.0)) - 0.5);
                float clear = 0.0;
                int which = 0;
                for (int i = 0; i < u_glassCount; i++) {
                    float c = 1.0 - smoothstep(0.66, 1.0, (distance(world, u_glass[i].xyz) + rough) / u_glass[i].w);
                    if (c > clear) {
                        clear = c;
                        which = i;
                    }
                }
                if (clear < 0.01) {
                    discard;
                }

                // Along the ray, block by block, until it has come out of the rock and met something, or the light ends.
                vec3 way = v_rel / v_dist;
                ivec3 at = ivec3(floor(inside));
                ivec3 goes = ivec3(sign(way));
                vec3 each = 1.0 / max(abs(way), 1e-5);
                vec3 next = (step(0.0, way) - sign(way) * (inside - floor(inside))) * each;
                float t = 0.0;
                float through = 0.0;
                float wet = 0.0;
                float leaves = -1.0;
                int met = 0;
                float inIt = 0.0;
                vec3 side = vec3(0.0);
                for (int i = 0; i < 72; i++) {
                    int of = blockAt(at, which);
                    if (of < 0) {
                        break;
                    }
                    float to = min(next.x, min(next.y, next.z));
                    if (leaves < 0.0) {
                        if (of == 0 || of == WATER) {
                            leaves = t;
                        } else if (!isGlassy(of)) {
                            met = of;
                            leaves = t;
                            break;
                        } else {
                            through += to - t;
                            if (through > 0.4) {
                                inIt += speck(at, inside, way) * exp(-0.35 * through);
                            }
                        }
                    }
                    if (leaves >= 0.0) {
                        if (of == WATER) {
                            wet += to - t;
                        } else if (of != 0) {
                            break;
                        }
                    }
                    t = to;
                    if (next.x <= next.y && next.x <= next.z) {
                        at.x += goes.x;
                        next.x += each.x;
                        side = vec3(1.0, 0.0, 0.0);
                    } else if (next.y <= next.z) {
                        at.y += goes.y;
                        next.y += each.y;
                        side = vec3(0.0, 1.0, 0.0);
                    } else {
                        at.z += goes.z;
                        next.z += each.z;
                        side = vec3(0.0, 0.0, 1.0);
                    }
                }

                float seen = 0.0;
                vec3 behind = vec3(0.0);
                if (leaves >= 0.0) {
                    vec3 out_ = inside + way * leaves;
                    seen = 1.0 - smoothstep(0.80, 1.12, (distance(out_, u_glass[which].xyz) + 0.5 * rough) / u_glass[which].w);
                    if (met == LAVA) {
                        vec3 at_ = floor(out_ * 4.0 + way * 0.1);
                        behind = u_materials[LAVA].rgb * (0.55 + 0.35 * hash(at_) + 0.45 * vnoise(at_.xz * 0.31 + at_.y * 0.23));
                    } else if (met != 0) {
                        behind = u_materials[met].rgb * glassLight(out_, -way) * (0.8 + 0.3 * hash(floor(out_ * 4.0)));
                    } else {
                        vec4 there = pictured();
                        behind = mix(u_fogColor, there.rgb, there.a);
                        vec3 water = u_materials[WATER].rgb * vec3(0.7, 0.85, 0.65) * (0.15 + 0.8 * glassLight(out_, -way));
                        behind = mix(water, behind, exp(-wet * vec3(0.55, 0.30, 0.18)));
                    }
                    // Through a mere corner one sees next to nothing one doesn't see past it.
                    seen *= smoothstep(0.2, 1.0, through);
                    if (u_same[which] == 1 && met == 0 && litAnyway(out_ + way * 0.1, which)) {
                        seen *= 0.2;
                    }
                    // The far side of the glass has its edges too.
                    behind += 0.05 * edges(out_, side, v_dist + leaves) * glassLight(out_, way);
                    behind *= vec3(0.90, 0.98, 1.0) * exp(-0.05 * through);
                }
                float bright = skyOn(world);
                float kept = mix(mix(KEPT_ROCK, 0.86, bright), mix(KEPT_HOLLOW, 0.30, bright), seen);
                vec3 on = glassLight(world, v_normal);
                vec3 colour = behind * seen + on * vec3(0.020, 0.030, 0.033) + 0.17 * inIt * glassLight(world, -way) * (1.0 - 0.5 * seen);
                if (!litAnyway(world + v_normal * 0.05, which)) {
                    // Rock throws no shadow in this light.
                    colour += kept * on * v_color.rgb * (0.40 + 0.35 * hash(floor(inside * 16.0)));
                }
                colour += (0.06 + 0.04 * seen) * edges(world, v_normal, v_dist) * on * vec3(0.85, 0.97, 1.0);
                fragColor = vec4(colour, 1.0 - kept) * clear;
            }
            """;

    private static final boolean[] GLASSY = new boolean[256];

    static {
        for (VoxelType t : List.of(VoxelType.STONE, VoxelType.DIRT, VoxelType.GRASS, VoxelType.OBSIDIAN, VoxelType.SAND, VoxelType.SANDSTONE, VoxelType.OCHRE, VoxelType.WINDSTONE,
                VoxelType.BASALT, VoxelType.SALT, VoxelType.SHALE, VoxelType.RUBBLE, VoxelType.MOSS, VoxelType.COBBLE, VoxelType.SLATE, VoxelType.MARBLE)) {
            GLASSY[t.ordinal()] = true;
        }
    }

    /** Whether a material turns to glass: rock, and the ground that lies on it. */
    static boolean glassy(int id) {
        return GLASSY[id & 0xFF];
    }

    private static String glassyTest() {
        StringBuilder test = new StringBuilder("bool isGlassy(int m) {\n    return false");
        for (int id = 0; id < VoxelType.count(); id++) {
            if (GLASSY[id]) {
                test.append(" || m == ").append(id);
            }
        }
        return test.append(";\n}").toString();
    }

    /** A program and where it takes what is said of the lanterns. */
    static final class Program {
        final GlShader shader;
        final WorldUniforms uniforms;
        final int viewProj;
        final int scale;
        final int model;
        final int camera;
        private final int glass;
        private final int count;
        private final int colour;
        private final int eye;
        private final int first;
        private final int behind;
        private final int blocks;
        private final int corner;
        private final int same;

        Program(String vertex, String fragment) {
            shader = new GlShader(vertex, fragment);
            uniforms = new WorldUniforms(shader);
            viewProj = shader.uniform("u_viewProj");
            scale = shader.uniform("u_scale");
            model = shader.uniform("u_model");
            camera = shader.uniform("u_camera");
            glass = shader.uniform("u_glass");
            count = shader.uniform("u_glassCount");
            colour = shader.uniform("u_glassColour");
            eye = shader.uniform("u_glassEye");
            first = shader.uniform("u_first");
            behind = shader.uniform("u_behind");
            blocks = shader.uniform("u_blocks");
            corner = shader.uniform("u_corner");
            same = shader.uniform("u_same");
            MeshPool.link(shader);
            Movers.link(shader);
        }
    }

    /** The same shader for what is behind: it leaves out all that isn't. */
    static String peeled(String fragment) {
        return fragment.replaceFirst("#version 330 core\n", "#version 330 core\n#define PEEL\n");
    }

    /** Made with the world, like all others: the first lantern somebody lights is not to hold up the picture. */
    private final Program behind = new Program(WorldShaders.VERTEX, peeled(WorldShaders.FRAGMENT));
    private final Program faces = new Program(WorldShaders.VERTEX, peeled(WorldShaders.COMMON) + FACE.formatted(Atmosphere.GLASSES, WIDE, glassyTest()));
    private int framebuffer;
    private int colour;
    private int depth;
    private int width;
    private int height;
    private int blocks;
    private final ByteBuffer box = BufferUtils.createByteBuffer(WIDE * WIDE * WIDE);
    private final byte[] cells = new byte[WIDE * WIDE * WIDE];
    private final int[] corners = new int[3 * Atmosphere.GLASSES];
    private final boolean[] stale = new boolean[Atmosphere.GLASSES];
    /** Whether nothing solid is between the camera and each lantern: 1, or 0. */
    private final int[] same = new int[Atmosphere.GLASSES];
    /** This frame's. */
    private Atmosphere air;
    private int first;

    GlassRock(World world) {
        java.util.Arrays.fill(stale, true);
        world.watch(this);
    }

    @Override
    public void loaded(Chunk chunk) {
        java.util.Arrays.fill(stale, true);
    }

    @Override
    public void changed(int x, int y, int z) {
        java.util.Arrays.fill(stale, true);
    }

    /** Whether any lantern burns whose glass can be in view. */
    boolean any(Camera camera, Atmosphere atmosphere) {
        for (int i = 0; i < atmosphere.glasses; i++) {
            float[] g = atmosphere.glass;
            float r = g[i * 4 + 3];
            if (r > 0.5f && camera.frustum.sphereInFrustum(g[i * 4] - camera.position.x, g[i * 4 + 1] - camera.position.y, g[i * 4 + 2] - camera.position.z, r)) {
                return true;
            }
        }
        return false;
    }

    /** Whether a cube of blocks, by its middle and half a side, is within so many blocks more than a lantern reaches. */
    boolean reaches(float x, float y, float z, float half, float more) {
        for (int i = 0; i < air.glasses; i++) {
            float dx = Math.max(0, Math.abs(air.glass[i * 4] - x) - half);
            float dy = Math.max(0, Math.abs(air.glass[i * 4 + 1] - y) - half);
            float dz = Math.max(0, Math.abs(air.glass[i * 4 + 2] - z) - half);
            float r = air.glass[i * 4 + 3] + more;
            if (dx * dx + dy * dy + dz * dz < r * r) {
                return true;
            }
        }
        return false;
    }

    /**
     * Begins the picture of what is behind: binds it, empty, and says which program draws terrain and models into it. {@code depth} is the scene's so far.
     */
    Program behind(World world, Camera camera, Atmosphere atmosphere, int depthSoFar, int wide, int high, float time, ShadowMap shadows, boolean shadowsDrawn) {
        air = atmosphere;
        first = depthSoFar;
        size(wide, high);
        look(world);
        for (int i = 0; i < air.glasses; i++) {
            same[i] = clear(world, camera.position.x, camera.position.y, camera.position.z, air.glass[i * 4], air.glass[i * 4 + 1], air.glass[i * 4 + 2]) ? 1 : 0;
        }
        glBindFramebuffer(GL_FRAMEBUFFER, framebuffer);
        glDepthMask(true);
        glClearColor(0, 0, 0, 0);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        use(behind, camera, time, shadows, shadowsDrawn);
        return behind;
    }

    /** The program that draws the rock's own faces over what is behind them. The scene is bound again. */
    Program faces(Camera camera, float time, ShadowMap shadows, boolean shadowsDrawn) {
        use(faces, camera, time, shadows, shadowsDrawn);
        glUniform1i(faces.behind, BEHIND_UNIT);
        glUniform1i(faces.blocks, BLOCKS_UNIT);
        glUniform3iv(faces.corner, corners);
        glUniform1iv(faces.same, same);
        glActiveTexture(GL_TEXTURE0 + BEHIND_UNIT);
        glBindTexture(GL_TEXTURE_2D, colour);
        glActiveTexture(GL_TEXTURE0 + BLOCKS_UNIT);
        glBindTexture(GL_TEXTURE_3D, blocks);
        glActiveTexture(GL_TEXTURE0);
        return faces;
    }

    private void use(Program p, Camera camera, float time, ShadowMap shadows, boolean shadowsDrawn) {
        p.shader.use();
        glUniformMatrix4fv(p.viewProj, false, camera.viewProjection.val);
        glUniform3f(p.camera, camera.position.x, camera.position.y, camera.position.z);
        glUniform1f(p.scale, 1f);
        glUniform1i(p.model, 0);
        p.uniforms.set(air, time, shadows, shadowsDrawn);
        say(p, camera);
    }

    /** Tells a program where the lanterns are, and what is in front. */
    void say(Program p, Camera camera) {
        glUniform4fv(p.glass, air.glass);
        glUniform1i(p.count, air.glasses);
        glUniform3f(p.colour, COLOUR[0], COLOUR[1], COLOUR[2]);
        glUniform3f(p.eye, camera.position.x, camera.position.y, camera.position.z);
        glUniform1i(p.first, FIRST_UNIT);
        glActiveTexture(GL_TEXTURE0 + FIRST_UNIT);
        glBindTexture(GL_TEXTURE_2D, first);
        glActiveTexture(GL_TEXTURE0);
    }

    // ------------------------------------------------------------------ the blocks round them

    /** Sends the blocks round each lantern that has moved on by a block, or near which something changed. */
    private void look(World world) {
        if (blocks == 0) {
            blocks = glGenTextures();
            glBindTexture(GL_TEXTURE_3D, blocks);
            glTexImage3D(GL_TEXTURE_3D, 0, GL_R8UI, WIDE, WIDE, WIDE * Atmosphere.GLASSES, 0, GL_RED_INTEGER, GL_UNSIGNED_BYTE, (ByteBuffer) null);
            glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
            glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        }
        glBindTexture(GL_TEXTURE_3D, blocks);
        for (int i = 0; i < air.glasses; i++) {
            int x = (int) Math.floor(air.glass[i * 4]) - WIDE / 2;
            int y = (int) Math.floor(air.glass[i * 4 + 1]) - WIDE / 2;
            int z = (int) Math.floor(air.glass[i * 4 + 2]) - WIDE / 2;
            if (!stale[i] && corners[i * 3] == x && corners[i * 3 + 1] == y && corners[i * 3 + 2] == z) {
                continue;
            }
            stale[i] = false;
            corners[i * 3] = x;
            corners[i * 3 + 1] = y;
            corners[i * 3 + 2] = z;
            fill(world, x, y, z, cells);
            box.clear();
            box.put(cells).flip();
            glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
            glTexSubImage3D(GL_TEXTURE_3D, 0, 0, 0, i * WIDE, WIDE, WIDE, WIDE, GL_RED_INTEGER, GL_UNSIGNED_BYTE, box);
            glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
        }
        glBindTexture(GL_TEXTURE_3D, 0);
    }

    /** What the blocks of a box are made of, from its lowest corner, x before y before z; 0 for what one sees through. */
    static void fill(World world, int x0, int y0, int z0, byte[] to) {
        for (int cz = z0 >> Chunk.SHIFT; cz <= z0 + WIDE - 1 >> Chunk.SHIFT; cz++) {
            for (int cy = y0 >> Chunk.SHIFT; cy <= y0 + WIDE - 1 >> Chunk.SHIFT; cy++) {
                for (int cx = x0 >> Chunk.SHIFT; cx <= x0 + WIDE - 1 >> Chunk.SHIFT; cx++) {
                    Chunk chunk = world.getChunk(ChunkPos.pack(cx, cy, cz));
                    int x1 = Math.max(x0, cx << Chunk.SHIFT);
                    int x2 = Math.min(x0 + WIDE, cx + 1 << Chunk.SHIFT);
                    for (int z = Math.max(z0, cz << Chunk.SHIFT); z < Math.min(z0 + WIDE, cz + 1 << Chunk.SHIFT); z++) {
                        for (int y = Math.max(y0, cy << Chunk.SHIFT); y < Math.min(y0 + WIDE, cy + 1 << Chunk.SHIFT); y++) {
                            int i = ((z - z0) * WIDE + y - y0) * WIDE + x1 - x0;
                            for (int x = x1; x < x2; x++) {
                                to[i++] = chunk == null ? VoxelType.STONE.id() : cell(chunk, x & Chunk.MASK, y & Chunk.MASK, z & Chunk.MASK);
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean clear(World world, float x, float y, float z, float x2, float y2, float z2) {
        int steps = (int) Math.ceil(Math.sqrt((x2 - x) * (x2 - x) + (y2 - y) * (y2 - y) + (z2 - z) * (z2 - z)) * 4);
        for (int i = 1; i < steps; i++) {
            float t = i / (float) steps;
            if (VoxelType.isOpaque(Math.max(0, world.getBlock((int) Math.floor(x + (x2 - x) * t), (int) Math.floor(y + (y2 - y) * t), (int) Math.floor(z + (z2 - z) * t))))) {
                return false;
            }
        }
        return true;
    }

    private static byte cell(Chunk chunk, int x, int y, int z) {
        VoxelType t = VoxelType.byId(chunk.get(x, y, z));
        return switch (t) {
            case AIR, CLOUD, VINE, SILK, GLASS, FALLING_WATER, WATERFALL -> 0;
            case WATER, SEA, BRINE -> VoxelType.WATER.id();
            case FINE -> mostly(chunk, x, y, z);
            default -> t.id();
        };
    }

    /** What a block of small cubes counts as: nothing, unless more than half of it is filled. */
    private static byte mostly(Chunk chunk, int x, int y, int z) {
        int full = 0;
        byte of = 0;
        for (int sub = 0; sub < FineBlocks.CUBES; sub++) {
            int id = chunk.cubeAt(x, y, z, sub);
            if (VoxelType.isSolid(id)) {
                full++;
                of = of == 0 || GLASSY[id] ? (byte) id : of;
            }
        }
        return full > FineBlocks.CUBES / 2 ? of : 0;
    }

    // ------------------------------------------------------------------ the picture

    private void size(int w, int h) {
        if (framebuffer != 0 && w == width && h == height) {
            return;
        }
        release();
        width = w;
        height = h;
        colour = glGenTextures();
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, colour);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA16F, w, h, 0, GL_RGBA, GL_FLOAT, (ByteBuffer) null);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        glBindTexture(GL_TEXTURE_2D, 0);
        depth = glGenRenderbuffers();
        glBindRenderbuffer(GL_RENDERBUFFER, depth);
        glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT32F, w, h);
        glBindRenderbuffer(GL_RENDERBUFFER, 0);
        framebuffer = glGenFramebuffers();
        glBindFramebuffer(GL_FRAMEBUFFER, framebuffer);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, colour, 0);
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, depth);
        int status = glCheckFramebufferStatus(GL_FRAMEBUFFER);
        if (status != GL_FRAMEBUFFER_COMPLETE) {
            throw new IllegalStateException("Glass framebuffer incomplete: 0x" + Integer.toHexString(status));
        }
    }

    private void release() {
        if (framebuffer != 0) {
            glDeleteFramebuffers(framebuffer);
            glDeleteTextures(colour);
            glDeleteRenderbuffers(depth);
            framebuffer = 0;
        }
    }

    void dispose() {
        release();
        if (blocks != 0) {
            glDeleteTextures(blocks);
        }
        behind.shader.dispose();
        faces.shader.dispose();
    }
}
