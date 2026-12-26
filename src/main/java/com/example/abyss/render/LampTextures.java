package com.example.abyss.render;

import com.example.abyss.light.Lights;
import org.lwjgl.BufferUtils;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

import static org.lwjgl.opengl.GL33.*;

/**
 * What {@link Lights} knows, on the graphics card, and the GLSL that lights a point by it ({@link #GLSL}: {@code lampLight}).
 * <p>
 * The three boxes round the camera lie one after another in one texture, along its depth, and wrap round: a brick stays where it is while the
 * camera moves on. Along the width and height the texture itself repeats; along the depth each box has one more slice at either end with what
 * the other end shows. A second texture says where the light comes from. A cell that is solid counts for nothing between its neighbours, so
 * light doesn't seep through a wall one block thick, nor does the wall darken the floor beside it.
 * <p>
 * What figures shade is another matter ({@link LampShadows}).
 */
public final class LampTextures implements Lights.Sink {

    private static final int COLOUR_UNIT = 12;
    private static final int WAY_UNIT = 13;
    private static final int SOLID_UNIT = 14;
    private static final int B = Lights.BRICK;
    /** Slices of a box: its cells, and one more at either end. */
    private static final int DEEP = Lights.WIDE + 2;
    private static final int SOLID = Lights.SOLID_CHUNKS * 32;

    static final String GLSL = """
            uniform sampler3D u_lampColour;
            uniform sampler3D u_lampWay;
            uniform usampler3D u_solid;
            // The middle of each box, and whether any lamp burns.
            uniform vec3 u_lampBox[3];
            uniform int u_lampsOn;
            // Lights that move: where in the world and how far each reaches; and their colours.
            uniform vec4 u_movers[%1$d];
            uniform vec3 u_moverColours[%1$d];
            uniform int u_moverCount;
            uniform float u_flicker;
            // Figures as the lights near them see them (LampShadows): a row for each such light, a square for each side of the cube round it.
            uniform sampler2DShadow u_figures;
            uniform float u_figureWeight[%8$d];
            uniform int u_figureSides[%8$d];
            // Which row is a moving light's, or -1; and the lamps that have one: where and how far, colour, row.
            uniform int u_moverRow[%1$d];
            uniform vec4 u_stills[%8$d];
            uniform vec3 u_stillColours[%8$d];
            uniform int u_stillRow[%8$d];
            uniform int u_stillCount;
            const float FIGURE_FACE = %9$d.0;
            const float FIGURE_NEAR = %10$s;
            const vec3 LAMP_HALF = vec3(%2$d.0, %3$d.0, %2$d.0) * 0.5;

            vec3 lampBox(int level, float cell, vec3 world, vec3 n) {
                vec3 t = (world / cell + n * 0.5) / (2.0 * LAMP_HALF);
                vec3 at = vec3(t.xy, (float(level * %4$d + 1) + fract(t.z) * %2$d.0) / %5$d.0);
                vec4 c = textureLod(u_lampColour, at, 0.0);
                if (max(c.r, max(c.g, c.b)) < 0.002 || c.a < 0.01) {
                    return vec3(0.0);
                }
                vec3 way = textureLod(u_lampWay, at, 0.0).xyz;
                float facing = clamp(dot(way, n) / max(c.r, max(c.g, c.b)), 0.0, 1.0);
                vec3 s = c.rgb / c.a;
                return s * s * %6$s * (0.22 + 0.78 * facing);
            }

            // Whether a flame that is part of the world's blocks burns: a lamp nobody has lit is only glass.
            float lampBurns(vec3 world) {
                float cell = 1.0;
                for (int level = 0; level < 3; level++) {
                    vec3 out_ = abs(world - u_lampBox[level]) / (cell * (LAMP_HALF - 2.0));
                    if (max(out_.x, max(out_.y, out_.z)) < 1.0) {
                        ivec3 at = ivec3(floor(world / cell));
                        ivec3 size = ivec3(2.0 * LAMP_HALF);
                        at -= size * ivec3(floor((vec3(at) + 0.5) / vec3(size)));
                        return u_lampsOn == 0 ? 0.0 : step(0.5, texelFetch(u_lampWay, ivec3(at.xy, level * %4$d + 1 + at.z), 0).w);
                    }
                    cell *= 4.0;
                }
                return 1.0;
            }

            bool lampStopped(ivec3 at) {
                ivec3 w = at & %7$d;
                return ((texelFetch(u_solid, ivec3(w.x >> 5, w.y, w.z), 0).r >> uint(w.x & 31)) & 1u) == 1u;
            }

            // Whether nothing stands between a point and a light, both given from the corner of the block the point is in.
            bool lampSeen(ivec3 at, vec3 from, vec3 to) {
                vec3 d = to - from;
                ivec3 goes = ivec3(sign(d));
                vec3 step_ = 1.0 / max(abs(d), 1e-5);
                vec3 next = (vec3(greaterThan(d, vec3(0.0))) + -sign(d) * from) * step_;
                ivec3 last = at + ivec3(floor(to));
                for (int i = 0; i < 80; i++) {
                    if (min(next.x, min(next.y, next.z)) >= 1.0) {
                        return true;
                    }
                    if (next.x < next.y && next.x < next.z) {
                        at.x += goes.x;
                        next.x += step_.x;
                    } else if (next.y < next.z) {
                        at.y += goes.y;
                        next.y += step_.y;
                    } else {
                        at.z += goes.z;
                        next.z += step_.z;
                    }
                    if (at == last) {
                        return true;
                    }
                    if (lampStopped(at)) {
                        return false;
                    }
                }
                return true;
            }

            // How much of a light figures keep from a point, given from the light.
            float figureShade(int row, vec3 v, float far) {
                vec3 a = abs(v);
                float ahead;
                vec2 across;
                int side;
                if (a.x >= a.y && a.x >= a.z) {
                    ahead = a.x;
                    across = v.zy;
                    side = v.x > 0.0 ? 0 : 1;
                } else if (a.y >= a.z) {
                    ahead = a.y;
                    across = v.xz;
                    side = v.y > 0.0 ? 2 : 3;
                } else {
                    ahead = a.z;
                    across = v.xy;
                    side = v.z > 0.0 ? 4 : 5;
                }
                if (((u_figureSides[row] >> side) & 1) == 0 || ahead <= FIGURE_NEAR) {
                    return 0.0;
                }
                float depth = far * (ahead - FIGURE_NEAR) / (ahead * (far - FIGURE_NEAR));
                vec2 at = clamp((across / ahead * 0.5 + 0.5) * FIGURE_FACE, 2.5, FIGURE_FACE - 2.5) + vec2(side, row) * FIGURE_FACE;
                const vec2 TAPS[4] = vec2[](vec2(-0.5, -1.5), vec2(1.5, -0.5), vec2(0.5, 1.5), vec2(-1.5, 0.5));
                float lit = 0.0;
                for (int k = 0; k < 4; k++) {
                    lit += textureLod(u_figures, vec3((at + TAPS[k]) / (FIGURE_FACE * vec2(6.0, %8$d.0)), depth), 0.0);
                }
                return (1.0 - 0.25 * lit) * u_figureWeight[row];
            }

            // What a light of this colour gives a point it is so far from, as Reach has it.
            vec3 lampShare(vec3 colour, vec3 to, float d2, float left, vec3 n) {
                float facing = max(dot(n, to) / max(0.3, sqrt(d2)), 0.0);
                return colour * left * left * (0.22 + 0.78 * facing) * 1.25 / (0.85 + 0.035 * d2);
            }

            // The same of one far off, whose reach is below 0: a lantern's glow drawn larger, on all sides of what stands in it.
            vec3 farShare(vec3 colour, vec3 to, float d2, float reach2, float left, vec3 n) {
                float facing = 0.5 + 0.5 * dot(n, to) / max(0.3, sqrt(d2));
                return colour * left * left * (0.45 + 0.55 * facing) * 0.75 / (0.85 + 5.0 * d2 / reach2);
            }

            // Light that isn't the sky's on a point with this normal: lamps', and that of lights that move.
            vec3 lampLight(vec3 world, vec3 n) {
                vec3 sum = vec3(0.0);
                if (u_lampsOn == 1) {
                    float left = 1.0;
                    float cell = 1.0;
                    for (int level = 0; level < 3 && left > 0.0; level++) {
                        // A brick less than the box: the camera isn't always in its middle.
                        vec3 out_ = abs(world - u_lampBox[level]) / (cell * (LAMP_HALF - 2.0));
                        float in_ = left * (1.0 - smoothstep(0.80, 1.0, max(out_.x, max(out_.y, out_.z))));
                        if (in_ > 0.0) {
                            sum += in_ * lampBox(level, cell, world, n);
                            left -= in_;
                        }
                        cell *= 4.0;
                    }
                    // The boxes have all lamps added up: what a figure keeps off is taken away again, all but what comes round it.
                    vec3 kept = vec3(0.0);
                    for (int i = 0; i < u_stillCount; i++) {
                        vec3 to = u_stills[i].xyz - world;
                        float d2 = dot(to, to);
                        float left = 1.0 - d2 / (u_stills[i].w * u_stills[i].w);
                        if (left > 0.0) {
                            float shade = figureShade(u_stillRow[i], n * 0.05 - to, u_stills[i].w);
                            if (shade > 0.004) {
                                vec3 off = world + n * 0.02;
                                vec3 block = floor(off);
                                if (lampSeen(ivec3(block), off - block, u_stills[i].xyz - block)) {
                                    kept += shade * lampShare(u_stillColours[i], to, d2, left, n);
                                }
                            }
                        }
                    }
                    sum = max(sum - kept, 0.15 * sum);
                    sum *= u_flicker;
                }
                for (int i = 0; i < u_moverCount; i++) {
                    vec3 to = u_movers[i].xyz - world;
                    float d2 = dot(to, to);
                    float reach2 = u_movers[i].w * u_movers[i].w;
                    float left = 1.0 - d2 / reach2;
                    if (left > 0.0) {
                        vec3 light = u_movers[i].w < 0.0 ? farShare(u_moverColours[i], to, d2, reach2, left, n) : lampShare(u_moverColours[i], to, d2, left, n);
                        if (max(light.r, max(light.g, light.b)) > 0.003) {
                            vec3 off = world + n * 0.02;
                            vec3 block = floor(off);
                            if (d2 < 0.5 || u_movers[i].w < 0.0 || lampSeen(ivec3(block), off - block, u_movers[i].xyz - block)) {
                                sum += u_moverRow[i] < 0 ? light : light * (1.0 - figureShade(u_moverRow[i], n * 0.05 - to, abs(u_movers[i].w)));
                            }
                        }
                    }
                }
                return sum;
            }
            """.formatted(Lights.MOVING, Lights.WIDE, Lights.HIGH, DEEP, DEEP * Lights.LEVELS, Lights.BRIGHTEST, SOLID - 1, LampShadows.SLOTS, LampShadows.FACE, LampShadows.NEAR);

    /** The uniforms of {@link #GLSL} in one program. */
    static final class Uniforms {
        private final int colour;
        private final int way;
        private final int solid;
        private final int box;
        private final int on;
        private final int movers;
        private final int moverColours;
        private final int moverCount;
        private final int flicker;
        private final int figures;
        private final int figureWeight;
        private final int figureSides;
        private final int moverRow;
        private final int stills;
        private final int stillColours;
        private final int stillRow;
        private final int stillCount;

        Uniforms(GlShader shader) {
            colour = shader.uniform("u_lampColour");
            way = shader.uniform("u_lampWay");
            solid = shader.uniform("u_solid");
            box = shader.uniform("u_lampBox");
            on = shader.uniform("u_lampsOn");
            movers = shader.uniform("u_movers");
            moverColours = shader.uniform("u_moverColours");
            moverCount = shader.uniform("u_moverCount");
            flicker = shader.uniform("u_flicker");
            figures = shader.uniform("u_figures");
            figureWeight = shader.uniform("u_figureWeight");
            figureSides = shader.uniform("u_figureSides");
            moverRow = shader.uniform("u_moverRow");
            stills = shader.uniform("u_stills");
            stillColours = shader.uniform("u_stillColours");
            stillRow = shader.uniform("u_stillRow");
            stillCount = shader.uniform("u_stillCount");
        }

        void set(LampTextures lamps, float seconds) {
            // Samplers of different kinds may never be on one unit, used or not.
            glUniform1i(colour, COLOUR_UNIT);
            glUniform1i(way, WAY_UNIT);
            glUniform1i(solid, SOLID_UNIT);
            glUniform1i(figures, LampShadows.UNIT);
            glUniform1i(on, lamps != null && lamps.lights.any() ? 1 : 0);
            glUniform1i(moverCount, lamps == null ? 0 : lamps.moving);
            if (lamps == null) {
                return;
            }
            glUniform3fv(box, lamps.boxes);
            glUniform4fv(movers, lamps.lights.places);
            glUniform3fv(moverColours, lamps.lights.colours);
            LampShadows s = lamps.shadows;
            glUniform1i(stillCount, s == null ? 0 : s.stills);
            glUniform1iv(moverRow, s == null ? NO_ROWS : s.moverSlots);
            if (s != null && s.count() > 0) {
                s.bind();
                glUniform1fv(figureWeight, s.weights);
                glUniform1iv(figureSides, s.sides);
                glUniform4fv(stills, s.places);
                glUniform3fv(stillColours, s.colours);
                glUniform1iv(stillRow, s.stillSlots);
            }
            glUniform1f(flicker, 1 + 0.018f * (float) (Math.sin(seconds * 7.1) + Math.sin(seconds * 11.9 + 1)));
        }
    }

    private static final int[] NO_ROWS = new int[Lights.MOVING];

    static {
        java.util.Arrays.fill(NO_ROWS, -1);
    }

    private final Lights lights;
    /** What figures shade, or null where nobody draws that. */
    LampShadows shadows;
    private final int colour = glGenTextures();
    private final int way = glGenTextures();
    private final int solid = glGenTextures();
    private final ByteBuffer brick = BufferUtils.createByteBuffer(B * B * B * 4);
    private final ByteBuffer slice = BufferUtils.createByteBuffer(B * B * 4);
    private static final byte[] DARK = new byte[B * B * B * 4];
    private final byte[] turned = new byte[B * B * B * 4];
    /** The chunk's bits as the texture has them: z after y after x. */
    private final IntBuffer bits = BufferUtils.createIntBuffer(32 * 32);
    private final float[] boxes = new float[3 * Lights.LEVELS];
    private int moving;
    private final boolean lamps;

    public LampTextures(Lights lights) {
        this(lights, true);
    }

    /** @param lamps whether there are any that stay where they are; else only what moves shines, and most of the memory isn't needed */
    LampTextures(Lights lights, boolean lamps) {
        this.lights = lights;
        this.lamps = lamps;
        box(colour, GL_RGBA8, GL_UNSIGNED_BYTE, lamps);
        box(way, GL_RGBA8_SNORM, GL_BYTE, lamps);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_3D, solid);
        glTexImage3D(GL_TEXTURE_3D, 0, GL_R32UI, Lights.SOLID_CHUNKS, SOLID, SOLID, 0, GL_RED_INTEGER, GL_UNSIGNED_INT, BufferUtils.createIntBuffer(Lights.SOLID_CHUNKS * SOLID * SOLID));
        glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        glBindTexture(GL_TEXTURE_3D, 0);
    }

    /** What shines here. */
    public Lights lights() {
        return lights;
    }

    /** How many lights that move shine this frame. */
    int moving() {
        return moving;
    }

    private static void box(int texture, int format, int type, boolean whole) {
        int wide = whole ? Lights.WIDE : 1;
        int high = whole ? Lights.HIGH : 1;
        int deep = whole ? DEEP * Lights.LEVELS : 1;
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_3D, texture);
        glTexImage3D(GL_TEXTURE_3D, 0, format, wide, high, deep, 0, GL_RGBA, type, BufferUtils.createByteBuffer(wide * high * deep * 4));
        glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_WRAP_S, GL_REPEAT);
        glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_WRAP_T, GL_REPEAT);
        glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_WRAP_R, GL_CLAMP_TO_EDGE);
        glBindTexture(GL_TEXTURE_3D, 0);
    }

    /** Takes in what is new for a camera there, picks the moving lights to draw, and binds it all for the frame. */
    public void update(float x, float y, float z) {
        lights.update(x, y, z, this);
        moving = lights.chosen(x, y, z);
        for (int level = 0; level < Lights.LEVELS; level++) {
            for (int axis = 0; axis < 3; axis++) {
                boxes[level * 3 + axis] = lights.middle(level, axis);
            }
        }
        glActiveTexture(GL_TEXTURE0 + COLOUR_UNIT);
        glBindTexture(GL_TEXTURE_3D, colour);
        glActiveTexture(GL_TEXTURE0 + WAY_UNIT);
        glBindTexture(GL_TEXTURE_3D, way);
        glActiveTexture(GL_TEXTURE0 + SOLID_UNIT);
        glBindTexture(GL_TEXTURE_3D, solid);
        glActiveTexture(GL_TEXTURE0);
    }

    @Override
    public void brick(int level, int x, int y, int z, byte[] colours, byte[] ways) {
        if (!lamps) {
            return;
        }
        send(colour, GL_UNSIGNED_BYTE, level, x, y, z, colours);
        send(way, GL_BYTE, level, x, y, z, ways);
    }

    private void send(int texture, int type, int level, int x, int y, int z, byte[] cells) {
        // They come with z before y.
        byte[] from = DARK;
        if (cells != null) {
            from = turned;
            int row = B * 4;
            for (int k = 0; k < B; k++) {
                for (int j = 0; j < B; j++) {
                    System.arraycopy(cells, (k * B + j) * row, turned, (j * B + k) * row, row);
                }
            }
        }
        brick.clear();
        brick.put(from).flip();
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_3D, texture);
        int first = level * DEEP + 1;
        glTexSubImage3D(GL_TEXTURE_3D, 0, x * B, y * B, first + z * B, B, B, B, GL_RGBA, type, brick);
        if (z == 0 || z == Lights.WIDE / B - 1) { // what the box's other end borders on
            slice.clear();
            slice.put(from, z == 0 ? 0 : B * B * 4 * (B - 1), B * B * 4).flip();
            glTexSubImage3D(GL_TEXTURE_3D, 0, x * B, y * B, z == 0 ? first + Lights.WIDE : first - 1, B, B, 1, GL_RGBA, type, slice);
        }
        glBindTexture(GL_TEXTURE_3D, 0);
    }

    @Override
    public void solids(int x, int y, int z, int[] of) {
        bits.clear();
        for (int j = 0; j < 32; j++) {
            for (int k = 0; k < 32; k++) {
                bits.put(of[k << 5 | j]);
            }
        }
        bits.flip();
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_3D, solid);
        glTexSubImage3D(GL_TEXTURE_3D, 0, x, y * 32, z * 32, 1, 32, 32, GL_RED_INTEGER, GL_UNSIGNED_INT, bits);
        glBindTexture(GL_TEXTURE_3D, 0);
    }

    public void dispose() {
        glDeleteTextures(colour);
        glDeleteTextures(way);
        glDeleteTextures(solid);
    }
}
