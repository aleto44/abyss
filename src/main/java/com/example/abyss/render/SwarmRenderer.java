package com.example.abyss.render;

import static org.lwjgl.opengl.GL33.*;

import com.example.abyss.mob.Seats;
import com.example.abyss.mob.Sweeps;
import com.example.abyss.mob.Swarms;
import com.example.abyss.world.air.Air;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.Random;
import org.lwjgl.BufferUtils;

/**
 * The Risers and the Sweeps ({@link Swarms}): cubes by the ten thousand, each a formula of its number and the clock, so nothing of them is kept or sent anywhere.
 * <ul>
 *   <li><b>Risers</b>: lit cubes in three tiles that repeat round the camera and stay put in the world, a small one full of tiny ones and larger ones of fewer and
 *       bigger, so they look as many far off as near by. How many there are goes by the height.</li>
 *   <li><b>Sweeps</b>: birds of up to five cubes along the way of their flight. The flight is cut into pieces, and what is far off or out of view is drawn with
 *       less or not at all.</li>
 * </ul>
 */
final class SwarmRenderer {

    private static final int NEAR = 7000;
    private static final int MIDDLE = 15000;
    private static final int FAR = 22000;
    private static final int RISERS = NEAR + MIDDLE + FAR;
    /** The most birds of a flight, and into how many pieces it is cut. */
    private static final int BIRDS = 20000;
    private static final int PIECES = 40;
    /** Corners of the three sides of a cube that can be seen. */
    private static final int SIDES = 18;

    private static final String HEAD = """
            #version 330 core
            layout(location = 0) in vec4 i_dice; // four numbers from 0 to 1
            uniform mat4 u_viewProj;
            uniform vec3 u_camera;
            uniform float u_time;
            out vec3 v_rel;
            out vec3 v_world;
            flat out vec3 v_normal;
            flat out vec3 v_colour;
            flat out float v_lit;
            out float v_dist;

            // The three sides of a cube that look at the camera, of which this is a corner.
            vec3 corner(int id, vec3 to, out vec3 normal) {
                int side = id / 6;
                int c = id - side * 6;
                vec2 q = c == 0 || c == 3 ? vec2(-1, -1) : c == 1 ? vec2(1, -1) : c == 2 || c == 4 ? vec2(1, 1) : vec2(-1, 1);
                vec3 s = vec3(to.x > 0.0 ? -1.0 : 1.0, to.y > 0.0 ? -1.0 : 1.0, to.z > 0.0 ? -1.0 : 1.0);
                if (side == 0) {
                    normal = vec3(s.x, 0, 0);
                    return vec3(s.x, q);
                }
                if (side == 1) {
                    normal = vec3(0, s.y, 0);
                    return vec3(q.x, s.y, q.y);
                }
                normal = vec3(0, 0, s.z);
                return vec3(q, s.z);
            }

            void put(vec3 at, float size, vec3 colour, float lit) {
                vec3 n;
                vec3 rel = at - u_camera;
                v_rel = rel + corner(gl_VertexID % 18, rel, n) * size * 0.5;
                v_world = v_rel + u_camera;
                v_normal = n;
                v_colour = colour;
                v_lit = lit;
                v_dist = length(v_rel);
                gl_Position = size <= 0.0 ? vec4(2, 2, 2, 1) : u_viewProj * vec4(v_rel, 1.0);
            }
            """;

    private static final String RISING = HEAD + """
            uniform vec3 u_tile;     // how wide it is, the size of a cube, the inside that a smaller one fills
            uniform vec3 u_corner;   // the camera's place in the tile
            uniform float u_risen;
            uniform float u_thick[HEIGHTS];
            uniform vec4 u_holes[HOLES];
            uniform int u_holed;
            uniform vec4 u_darks[HOLES];
            uniform int u_darkened;
            uniform sampler3D u_open;
            uniform vec4 u_openAt;   // its corner from the camera, and how wide it is
            uniform float u_day;

            void main() {
                vec4 h = i_dice;
                float own = fract(h.w * 17.31);
                vec3 p = h.xyz * u_tile.x;
                p.y += u_risen * (0.75 + 0.5 * own);
                p.x += (0.8 + own) * sin(u_time * (0.11 + 0.2 * h.w) + h.x * 40.0);
                p.z += (0.8 + own) * sin(u_time * (0.13 + 0.2 * own) + h.z * 40.0);
                p.y += 0.3 * sin(u_time * (0.9 + own) + h.y * 30.0);
                vec3 rel = mod(p - u_corner + 0.5 * u_tile.x, u_tile.x) - 0.5 * u_tile.x;
                float d = length(rel);
                float at = clamp((rel.y / REACHES * 0.5 + 0.5) * float(HEIGHTS - 1), 0.0, float(HEIGHTS) - 1.001);
                int i = int(at);
                float thick = mix(u_thick[i], u_thick[min(i + 1, HEIGHTS - 1)], fract(at));
                float size = u_tile.y * (0.55 + 0.9 * own * own);
                size *= step(h.w, thick * 0.8);
                size *= smoothstep(0.7, 2.4, d);                          // none right before the eyes
                size *= 1.0 - smoothstep(0.40, 0.5, d / u_tile.x);        // away to nothing where the tile ends
                size *= u_tile.z > 0.0 ? smoothstep(0.75, 1.0, d / u_tile.z) : 1.0; // and where a finer one has its own
                // Nothing of them is in anybody's room.
                vec3 cell = (rel - u_openAt.xyz) / u_openAt.w;
                if (size > 0.0 && all(greaterThan(cell, vec3(0.0))) && all(lessThan(cell, vec3(1.0)))) {
                    size *= step(0.5, texture(u_open, cell).r);
                }
                // A lamp makes a hole in them, and what would be in it is crowded about it.
                for (int k = 0; k < u_holed; k++) {
                    vec3 off = rel - u_holes[k].xyz;
                    float o = max(length(off), 0.01);
                    float r = u_holes[k].w * (0.85 + 0.3 * h.x);
                    if (o < r * 1.6) {
                        rel += off / o * (r + o * 0.375 - o);
                    }
                }
                float lit = 0.75 + 0.35 * sin(u_time * (1.1 + 1.7 * own) + h.x * 50.0);
                for (int k = 0; k < u_darkened; k++) {
                    vec3 off = rel - u_darks[k].xyz;
                    float o = length(off) / u_darks[k].w;
                    lit *= smoothstep(0.75, 1.35, o);
                }
                size = max(size, step(0.0001, size) * d * 0.0011);
                vec3 colour = mix(vec3(0.33, 0.80, 0.86), vec3(0.72, 0.97, 0.95), step(0.72, own));
                colour = mix(colour, vec3(0.98, 0.90, 0.62), step(0.985, own));
                put(rel + u_camera, size, colour, lit * mix(1.5, 0.55, u_day));
            }
            """;

    private static final String SWEEPING = HEAD + """
            uniform vec4 u_way[POINTS];   // from the camera, and how wide they spread
            uniform vec4 u_flight;        // seconds since the first left, in how many all have, how long one flies, whether it is a round
            uniform float u_over;         // seconds since the first left the round
            uniform vec3 u_piece;         // the first and the last of them of this piece, and how much larger each is, since there are fewer
            uniform int u_first;          // the number of the first of this piece among all of them
            uniform int u_many;
            uniform float u_party;
            uniform samplerBuffer u_seats; // where they sit: a place and the way they look, and which way is out there
            uniform ivec2 u_seated;       // the first of theirs, and how many
            uniform vec3 u_seatsAt;       // from the camera
            uniform bool u_loose;         // whether they keep to their places whichever way the flock goes
            uniform float u_flown;        // how far on along the way they are since that was worked out
            uniform vec2 u_shown;         // how many of this piece there are to see at this distance, and over how many they get smaller
            uniform vec2 u_down;          // seconds since they came down there, and since they were off again

            float hash(float v) {
                return fract(sin(v * 127.1 + u_party * 31.7) * 43758.5);
            }

            vec4 along(float s) {
                bool round = u_flight.w > 0.5;
                float f = clamp(s, 0.0, 1.0) * float(POINTS - 1);
                int i = min(POINTS - 2, int(f));
                f -= float(i);
                vec4 a = u_way[i == 0 ? (round ? POINTS - 2 : 0) : i - 1];
                vec4 b = u_way[i];
                vec4 c = u_way[i + 1];
                vec4 d = u_way[i == POINTS - 2 ? (round ? 1 : POINTS - 1) : i + 2];
                return b + 0.5 * f * (c - a + f * (2.0 * a - 5.0 * b + 4.0 * c - d + f * (3.0 * (b - c) + d - a)));
            }

            void main() {
                vec4 h = i_dice;
                float o = mix(u_piece.x, u_piece.y, h.w);
                float t = u_flight.x - o * u_flight.y;
                float u = t / u_flight.z;
                bool there = t > 0.0 && (u_flight.w > 0.5 ? u_over < o * u_flight.y : u < 1.0);
                u = u_flight.w > 0.5 ? fract(u) : u;
                vec4 p = along(u);
                vec4 q = along(min(1.0, u + (u_loose ? 0.02 : 0.008)));
                vec3 to = normalize(q.xyz - (u_loose ? along(max(0.0, u - 0.02)) : p).xyz + vec3(0.0, 0.0001, 0.0));
                vec3 left = normalize(cross(vec3(0.0, 1.0, 0.0), to) + vec3(0.0001, 0.0, 0.0));
                vec3 up = cross(to, left);
                // Spread round the way, in folds that go through all of them.
                // On a round that has to come out even where it closes.
                float v = u - u_flown;
                float a = h.x * 6.2832 + v * 6.2832 + 0.25 * u_time;
                float r = sqrt(h.y) * p.w;
                float fold = sin(v * 43.9823 - u_time * 1.3 + h.x * 3.0) * 0.35 + sin(o * 61.0 + u_time * 0.7) * 0.3;
                // Where a flock turns about, nobody in it goes over to the other side.
                vec3 aside = u_loose ? vec3(1.0, 0.0, 0.0) : left;
                vec3 over = u_loose ? vec3(0.0, 1.0, 0.0) : up;
                vec3 on_ = u_loose ? vec3(0.0, 0.0, 1.0) : to;
                vec3 off = aside * (cos(a) * r + fold * p.w * 0.8) + over * (sin(a) * r * 0.72 + fold * p.w * 0.5) + on_ * (h.z - 0.5) * 9.0;
                // Each on a way of its own by a little.
                off += 0.7 * vec3(sin(u_time * 2.1 + h.x * 90.0), sin(u_time * 2.7 + h.y * 90.0), sin(u_time * 2.3 + h.z * 90.0));
                // A few always straggle; and now and then a dozen of them go off on a loop of their own, and come back.
                off *= h.z > 0.95 ? 1.9 : 1.0;
                float few = floor(o * float(u_many) / 14.0);
                float turn = u_time / 34.0 + hash(few);
                if (hash(few + 91.0 * floor(turn)) > 0.86) {
                    float w = smoothstep(0.05, 0.4, fract(turn)) * (1.0 - smoothstep(0.6, 0.95, fract(turn)));
                    float side = hash(few + 7.0) - 0.5;
                    float whither = 6.2832 * hash(few + 13.0);
                    vec3 out_ = u_loose ? vec3(cos(whither), 0.0, sin(whither)) : left * sign(side);
                    vec3 own = out_ * (6.0 + 1.1 * p.w) + vec3(0.0, (0.15 + 0.6 * hash(few + 3.0)) * p.w + 3.0, 0.0) + on_ * 8.0 * side;
                    off = mix(off, own + (h.xyz - 0.5) * vec3(6.0, 3.0, 6.0), w);
                }
                vec3 at = p.xyz + off;
                // They beat for a while, and then they glide.
                float glides = smoothstep(0.35, 0.6, sin(u_time * (0.5 + 0.5 * h.x) + h.y * 50.0));
                float beat = mix(sin(u_time * (13.0 + 5.0 * h.z) + h.y * 40.0), 0.25, glides * 0.9);
                float folded = 0.0;
                int seat = u_seated.y == 0 ? 0 : (u_first + gl_InstanceID) * 7919 % u_many;
                if (seat < u_seated.y) {
                    vec4 on = texelFetch(u_seats, (u_seated.x + seat) * 2);
                    vec4 found = texelFetch(u_seats, (u_seated.x + seat) * 2 + 1);
                    vec3 out_ = found.xyz;
                    float comes = smoothstep(0.0, 3.2, u_down.x - max(11.0 * hash(h.x * 9.1), found.w));
                    // Off: those at one side first, and in a moment all of them.
                    float goes = u_down.y < 0.0 ? 0.0 : smoothstep(0.0, 1.5, u_down.y - 1.1 * fract(h.y * 0.3 + (on.x + on.z) * 0.012));
                    float sits = comes * (1.0 - goes);
                    if (sits > 0.0) {
                        vec3 place = u_seatsAt + on.xyz;
                        bool level = out_.y > 0.5;
                        // Now and then one flutters up and down again, or hops aside.
                        float hour = u_time / (9.0 + 14.0 * h.z) + h.y * 13.0;
                        float hop = fract(hour) < 0.09 && hash(floor(hour) + h.x * 77.0) > 0.45 ? fract(hour) / 0.09 : 0.0;
                        float high = sin(3.1416 * hop) * (hash(floor(hour) + h.z * 51.0) > 0.7 ? 2.6 : 0.4);
                        vec3 look = level ? vec3(cos(on.w + 0.5 * sin(floor(hour) * 3.0)), 0.0, sin(on.w + 0.5 * sin(floor(hour) * 3.0))) : normalize(vec3(0.25 * sin(on.w), 1.0, 0.25 * cos(on.w)));
                        vec3 side = normalize(cross(out_, look));
                        place += out_ * (0.11 + high) + side * 0.4 * high * sin(6.2832 * hop);
                        // Down onto it from over it, and up off it before anywhere else.
                        at = mix(at, place + out_ * 3.0 * sits * (1.0 - sits), sits);
                        folded = smoothstep(0.93, 1.0, sits) * (1.0 - step(0.001, hop));
                        float mostly = smoothstep(0.6, 1.0, sits);
                        to = normalize(mix(to, look, mostly) + vec3(0.0, 0.0001, 0.0));
                        up = normalize(mix(up, out_, mostly));
                        left = normalize(cross(up, to));
                        beat = mix(beat, sin(u_time * 22.0 + h.y * 40.0), step(0.02, sits) * (1.0 - folded));
                    }
                }
                int part = gl_VertexID / 18;
                float side = part == 0 ? 0.0 : (part % 2 == 1 ? 1.0 : -1.0);
                float far = part == 0 ? 0.0 : part < 3 ? 1.0 : 2.0;
                vec3 wing = left * side * far * 0.17 + up * beat * far * 0.085 * (1.0 + 0.4 * far) - to * far * 0.06;
                // Folded, two of them are its back, one its head and one its tail.
                vec3 perched = part == 0 ? vec3(0.0) : part < 3 ? left * side * 0.05 + up * 0.04 - to * 0.05 : part == 3 ? to * 0.13 + up * 0.13 : -to * 0.2 + up * 0.01;
                wing = mix(wing, perched, folded);
                float size = (part == 0 ? 0.2 : part < 3 ? 0.17 : 0.12) * u_piece.z * (0.8 + 0.4 * h.z);
                float d = length(at);
                size = max(size, d * 0.0009) * smoothstep(0.8, 2.2, d); // none right before the eyes
                // Nothing of a bird is there or gone from one moment to the next as they come nearer or go off.
                size *= part == 0 ? 1.0 : part < 3 ? 1.0 - smoothstep(130.0, 190.0, d) : 1.0 - smoothstep(50.0, 75.0, d);
                size *= clamp((u_shown.x - float(gl_InstanceID)) / u_shown.y, 0.0, 1.0);
                vec3 colour = h.z > 0.66 ? vec3(0.34, 0.33, 0.345) : vec3(0.227, 0.227, 0.25);
                if (part == 0 && up.y < 0.0) {
                    colour = vec3(0.6, 0.56, 0.5);
                }
                put(at + wing * u_piece.z + u_camera, there ? size : 0.0, colour, 0.0);
            }
            """;

    private static final String FRAGMENT = WorldShaders.COMMON + """
            in vec3 v_rel;
            in vec3 v_world;
            flat in vec3 v_normal;
            flat in vec3 v_colour;
            flat in float v_lit;
            in float v_dist;
            out vec4 fragColor;

            void main() {
                vec3 light = lightAt(v_world, v_normal, 1.0, 1.0, vec3(1.0));
                vec3 colour = v_colour * (light * (v_lit > 0.0 ? 0.3 : 1.0) + v_lit);
                fragColor = vec4(throughAir(colour, v_world, v_rel, v_dist), 1.0);
            }
            """;

    private final GlShader rising = new GlShader(fill(RISING), FRAGMENT);
    private final GlShader sweeping = new GlShader(fill(SWEEPING), FRAGMENT);
    private final WorldUniforms risingAir = new WorldUniforms(rising);
    private final WorldUniforms sweepingAir = new WorldUniforms(sweeping);
    private final int vao = glGenVertexArrays();
    private final int vbo = glGenBuffers();
    private final int open = glGenTextures();
    private final ByteBuffer cells = BufferUtils.createByteBuffer(Swarms.CELLS * Swarms.CELLS * Swarms.CELLS);
    private int openNr = -1;
    private final float[] from = new float[Swarms.HOLES * 4];
    private final float[] way = new float[Sweeps.POINTS * 4];
    /** What those sit on that do; and in each row of it whose that is, and which version. */
    private final int seats = glGenBuffers();
    private final int seatsTable = glGenTextures();
    private final Seats[] rows = new Seats[Seats.ROWS];
    private final int[] versions = new int[Seats.ROWS];
    private final FloatBuffer seating = BufferUtils.createFloatBuffer(Seats.MOST * 8);
    /** The unit the room round the camera is bound to. */
    private static final int OPEN_UNIT = 5;

    private static String fill(String shader) {
        return shader.replace("HEIGHTS", Integer.toString(Swarms.HEIGHTS)).replace("HOLES", Integer.toString(Swarms.HOLES)).replace("REACHES", Swarms.REACHES + "")
                .replace("POINTS", Integer.toString(Sweeps.POINTS));
    }

    SwarmRenderer() {
        Random random = new Random(0x5A3E5L);
        int most = Math.max(RISERS, BIRDS);
        FloatBuffer data = BufferUtils.createFloatBuffer(most * 4);
        for (int i = 0; i < most * 4; i++) {
            data.put(random.nextFloat());
        }
        data.flip();
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, data, GL_STATIC_DRAW);
        glVertexAttribPointer(0, 4, GL_FLOAT, false, 16, 0L);
        glEnableVertexAttribArray(0);
        glVertexAttribDivisor(0, 1);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glBindVertexArray(0);
        glBindBuffer(GL_TEXTURE_BUFFER, seats);
        glBufferData(GL_TEXTURE_BUFFER, (long) Seats.ROWS * Seats.MOST * 32, GL_DYNAMIC_DRAW);
        glBindTexture(GL_TEXTURE_BUFFER, seatsTable);
        glTexBuffer(GL_TEXTURE_BUFFER, GL_RGBA32F, seats);
        glBindTexture(GL_TEXTURE_BUFFER, 0);
        glBindBuffer(GL_TEXTURE_BUFFER, 0);
        glBindTexture(GL_TEXTURE_3D, open);
        glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_WRAP_R, GL_CLAMP_TO_EDGE);
        glBindTexture(GL_TEXTURE_3D, 0);
    }

    /** Draws them among what is solid: they hide each other and are hidden. */
    void draw(Camera camera, Atmosphere atmosphere, Air air, Swarms swarms, ShadowMap shadows, boolean shadowsDrawn) {
        if (atmosphere.underwater || !swarms.rises && swarms.flying.isEmpty()) {
            return;
        }
        boolean culls = glIsEnabled(GL_CULL_FACE);
        glDisable(GL_CULL_FACE);
        glBindVertexArray(vao);
        float seconds = air.drawTime();
        if (swarms.rises) {
            risers(camera, atmosphere, swarms, seconds, shadows, shadowsDrawn);
        }
        if (!swarms.flying.isEmpty()) {
            sweeps(camera, atmosphere, swarms, seconds, shadows, shadowsDrawn);
        }
        glBindVertexArray(0);
        if (culls) {
            glEnable(GL_CULL_FACE);
        }
    }

    private void risers(Camera camera, Atmosphere atmosphere, Swarms swarms, float seconds, ShadowMap shadows, boolean shadowsDrawn) {
        glActiveTexture(GL_TEXTURE0 + OPEN_UNIT);
        glBindTexture(GL_TEXTURE_3D, open);
        if (openNr != swarms.openNr) {
            openNr = swarms.openNr;
            cells.clear();
            cells.put(swarms.open).flip();
            glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
            glTexImage3D(GL_TEXTURE_3D, 0, GL_R8, Swarms.CELLS, Swarms.CELLS, Swarms.CELLS, 0, GL_RED, GL_UNSIGNED_BYTE, cells);
            glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
        }
        glActiveTexture(GL_TEXTURE0);
        rising.use();
        glUniformMatrix4fv(at(rising, "u_viewProj"), false, camera.viewProjection.val);
        glUniform3f(at(rising, "u_camera"), camera.position.x, camera.position.y, camera.position.z);
        risingAir.set(atmosphere, seconds, shadows, shadowsDrawn);
        glUniform1i(at(rising, "u_open"), OPEN_UNIT);
        float wide = Swarms.CELLS * Swarms.CELL;
        glUniform4f(at(rising, "u_openAt"), swarms.openX - camera.position.x, swarms.openY - camera.position.y, swarms.openZ - camera.position.z, openNr > 0 ? wide : -1);
        glUniform1fv(at(rising, "u_thick"), swarms.thick);
        glUniform1f(at(rising, "u_day"), Math.min(1, (atmosphere.daylight[0] + atmosphere.daylight[1] + atmosphere.daylight[2]) / 3));
        places(rising, "u_holes", swarms.holes, swarms.holed, camera);
        glUniform1i(at(rising, "u_holed"), swarms.holed);
        places(rising, "u_darks", swarms.darks, swarms.darkened, camera);
        glUniform1i(at(rising, "u_darkened"), swarms.darkened);
        tile(camera, swarms, 0, NEAR, 52, 0.075f, 0);
        tile(camera, swarms, NEAR, MIDDLE, 160, 0.13f, 26);
        tile(camera, swarms, NEAR + MIDDLE, FAR, 560, 0.4f, 80);
    }

    private final java.util.Map<String, Integer> risingAt = new java.util.HashMap<>();
    private final java.util.Map<String, Integer> sweepingAt = new java.util.HashMap<>();

    private int at(GlShader shader, String name) {
        return (shader == rising ? risingAt : sweepingAt).computeIfAbsent(name, shader::uniform);
    }

    private void places(GlShader shader, String name, float[] all, int many, Camera camera) {
        for (int i = 0; i < many; i++) {
            from[i * 4] = all[i * 4] - camera.position.x;
            from[i * 4 + 1] = all[i * 4 + 1] - camera.position.y;
            from[i * 4 + 2] = all[i * 4 + 2] - camera.position.z;
            from[i * 4 + 3] = all[i * 4 + 3];
        }
        glUniform4fv(at(shader, name), from);
    }

    private void tile(Camera camera, Swarms swarms, int first, int count, float wide, float size, float inside) {
        glUniform3f(at(rising, "u_tile"), wide, size, inside);
        glUniform3f(at(rising, "u_corner"), mod(camera.position.x, wide), mod(camera.position.y, wide), mod(camera.position.z, wide));
        glUniform1f(at(rising, "u_risen"), (float) swarms.risen);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glVertexAttribPointer(0, 4, GL_FLOAT, false, 16, first * 16L);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glDrawArraysInstanced(GL_TRIANGLES, 0, SIDES, count);
    }

    private static float mod(float v, float by) {
        return v - by * (float) Math.floor(v / by);
    }

    private void sweeps(Camera camera, Atmosphere atmosphere, Swarms swarms, float seconds, ShadowMap shadows, boolean shadowsDrawn) {
        sweeping.use();
        glUniformMatrix4fv(at(sweeping, "u_viewProj"), false, camera.viewProjection.val);
        glUniform3f(at(sweeping, "u_camera"), camera.position.x, camera.position.y, camera.position.z);
        sweepingAir.set(atmosphere, seconds, shadows, shadowsDrawn);
        float[] a = new float[4];
        float[] b = new float[4];
        glUniform1i(at(sweeping, "u_seats"), OPEN_UNIT);
        glActiveTexture(GL_TEXTURE0 + OPEN_UNIT);
        glBindTexture(GL_TEXTURE_BUFFER, seatsTable);
        glActiveTexture(GL_TEXTURE0);
        for (Sweeps.Stream s : swarms.flying) {
            if (s.many < 4) {
                continue;
            }
            boolean sent = false;
            int pieces = Math.clamp(s.many / 150, 4, PIECES);
            int each = s.many / pieces;
            float sits = s.seats == null ? 0 : 32; // those that sit are not where their way is
            for (int i = 0; i < pieces; i++) {
                float from = i / (float) pieces;
                float to = (i + 1f) / pieces;
                float ua = part(s, from);
                float ub = part(s, to);
                if (ua < 0 || ub > 1 || s.round && s.over > to * s.leaves) {
                    continue;
                }
                place(s, ua, camera, a);
                place(s, ub, camera, b);
                float mx = (a[0] + b[0]) / 2;
                float my = (a[1] + b[1]) / 2;
                float mz = (a[2] + b[2]) / 2;
                float r = (float) Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2])) / 2 + a[3] * 3 + 6 + sits;
                float d = (float) Math.sqrt(mx * mx + my * my + mz * mz) - r;
                if (d > 1500 || !camera.frustum.boundsInFrustum(mx, my, mz, r, r, r)) {
                    continue;
                }
                if (!sent) {
                    sent = true;
                    for (int k = 0; k < Sweeps.POINTS; k++) {
                        way[k * 4] = s.way[k * 4] - camera.position.x;
                        way[k * 4 + 1] = s.way[k * 4 + 1] - camera.position.y;
                        way[k * 4 + 2] = s.way[k * 4 + 2] - camera.position.z;
                        way[k * 4 + 3] = s.way[k * 4 + 3];
                    }
                    glUniform4fv(at(sweeping, "u_way"), way);
                    glUniform4f(at(sweeping, "u_flight"), (float) s.since, s.leaves, s.flies, s.round ? 1 : 0);
                    seats(s, camera);
                    glUniform1f(at(sweeping, "u_party"), s.party + s.seed * 8 % 97);
                    glUniform1i(at(sweeping, "u_many"), s.many);
                    glUniform1i(at(sweeping, "u_loose"), s.loose ? 1 : 0);
                    glUniform1f(at(sweeping, "u_flown"), (float) (s.flown / s.flies));
                    glUniform1f(at(sweeping, "u_over"), s.round ? (float) Math.max(-1e6, s.over) : -1);
                }
                glUniform1i(at(sweeping, "u_first"), i * each);
                int cubes = d < 75 ? 5 : d < 190 ? 3 : 1;
                float fewer = smooth((d + sits - 140) / 100);
                float few = smooth((d + sits - 420) / 150);
                float share = 1 - 0.4f * fewer - 0.3f * few;
                glUniform3f(at(sweeping, "u_piece"), from, to, 1 + 0.5f * fewer + 1.1f * few);
                float goes = Math.max(1, 0.12f * each); // the last of those that are still drawn are smaller and smaller
                glUniform2f(at(sweeping, "u_shown"), share * each + goes, goes);
                glBindBuffer(GL_ARRAY_BUFFER, vbo);
                glVertexAttribPointer(0, 4, GL_FLOAT, false, 16, (long) (i * each + s.party * 1700) * 16);
                glBindBuffer(GL_ARRAY_BUFFER, 0);
                glDrawArraysInstanced(GL_TRIANGLES, 0, SIDES * cubes, Math.min(each, (int) (share * each + goes)));
            }
        }
    }

    /** Sends what they sit on, if that isn't there already. */
    private void seats(Sweeps.Stream s, Camera camera) {
        Seats on = s.seats;
        if (on == null) {
            glUniform2i(at(sweeping, "u_seated"), 0, 0);
            return;
        }
        if (rows[on.row] != on || versions[on.row] != on.version) {
            rows[on.row] = on;
            versions[on.row] = on.version;
            seating.clear();
            seating.put(on.at, 0, on.many * 8).flip();
            glBindBuffer(GL_TEXTURE_BUFFER, seats);
            glBufferSubData(GL_TEXTURE_BUFFER, (long) on.row * Seats.MOST * 32, seating);
            glBindBuffer(GL_TEXTURE_BUFFER, 0);
        }
        glUniform2i(at(sweeping, "u_seated"), on.row * Seats.MOST, on.many);
        glUniform3f(at(sweeping, "u_seatsAt"), (float) (on.x - camera.position.x), (float) (on.y - camera.position.y), (float) (on.z - camera.position.z));
        glUniform2f(at(sweeping, "u_down"), (float) s.landed(), (float) s.up());
    }

    private static float smooth(float u) {
        u = Math.clamp(u, 0, 1);
        return u * u * (3 - 2 * u);
    }

    /** Which part of the way the o-th of them has behind it; below 0 before it left. */
    private static float part(Sweeps.Stream s, float o) {
        return (float) ((s.since - o * s.leaves) / s.flies);
    }

    private static void place(Sweeps.Stream s, float u, Camera camera, float[] out) {
        u = s.round ? u - (float) Math.floor(u) : Math.clamp(u, 0, 1);
        float f = u * (Sweeps.POINTS - 1);
        int i = Math.min(Sweeps.POINTS - 2, (int) f);
        f -= i;
        for (int k = 0; k < 4; k++) {
            float v = s.way[i * 4 + k] * (1 - f) + s.way[i * 4 + 4 + k] * f;
            out[k] = v - (k == 0 ? camera.position.x : k == 1 ? camera.position.y : k == 2 ? camera.position.z : 0);
        }
    }

    void dispose() {
        glDeleteBuffers(vbo);
        glDeleteBuffers(seats);
        glDeleteTextures(seatsTable);
        glDeleteVertexArrays(vao);
        glDeleteTextures(open);
        rising.dispose();
        sweeping.dispose();
    }
}
