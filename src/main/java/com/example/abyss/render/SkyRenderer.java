package com.example.abyss.render;

import static org.lwjgl.opengl.GL33.*;

/**
 * The sky behind the world: a gradient from a pale hazy horizon to blue overhead, with the sun
 * and its glow, and at night the stars, which are squares, and a moon of blocks with as much of it lit as there is ({@link Heavens}). It fades away as the camera goes down the pit ({@link Atmosphere#skyAmount}),
 * leaving the force field: the layer's haze looking across, the glow of the shaft's light
 * looking up ({@link Atmosphere#veilUp}) and darkness looking down ({@link Atmosphere#veilDown}),
 * exactly as terrain at the end of the drawn distance would show, glow through the shaft and all.
 * Drawn first, over the whole screen, without depth.
 */
public final class SkyRenderer {

    /** The sky's colour in a direction, {@code skyColor(d)}, with its uniforms. */
    private static final String SKY_FUNCTION = """
            uniform vec3 u_sun; // where it is, under the horizon at night
            uniform vec3 u_disc; // its light, black once it has set
            uniform vec3 u_glow; // the colour round it on the horizon while it sets and rises
            uniform vec3 u_moon;
            uniform vec4 u_moonLight; // its glow, and how far it is through its days
            uniform vec3 u_horizon;
            uniform vec3 u_zenith;

            vec3 skyColor(vec3 d) {
                float up = clamp(d.y, -1.0, 1.0);
                vec3 c = mix(u_horizon, u_zenith, pow(max(up, 0.0), 0.5));
                c = mix(c, u_horizon, clamp(-up * 6.0, 0.0, 1.0));
                float side = dot(normalize(d.xz + 1e-5), normalize(u_sun.xz + 1e-5)) * 0.5 + 0.5;
                c += u_glow * pow(side, 3.0) * exp(-abs(up) * 5.5);
                float s = max(dot(d, u_sun), 0.0);
                c += u_disc * (0.18 * pow(s, 5.0) + 0.45 * pow(s, 60.0));
                float m = max(dot(d, u_moon), 0.0);
                c += u_moonLight.rgb * (0.10 * pow(m, 12.0) + 0.30 * pow(m, 260.0));
                return c;
            }
            """;

    /** Sky colour in a direction, with its uniforms and those of the light that shines on the sea; shared with the sea's reflections. */
    static final String SKY_GLSL = """
            uniform vec3 u_sunDir;
            uniform vec3 u_sunColor;
            uniform vec3 u_daylight;
            """ + SKY_FUNCTION;

    private static final String VERTEX = """
            #version 330 core
            out vec2 v_ndc;
            void main() {
                vec2 p = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2) * 2.0 - 1.0;
                v_ndc = p;
                gl_Position = vec4(p, 0.0, 1.0);
            }
            """;

    /**
     * Over the abyss the sky is what the air shows where no terrain is drawn: the same as terrain
     * at the end of the drawn distance, fully faded into the haze and lit by the shaft's glow and
     * the veil a ray picks up on the way ({@code throughAir}), so the edge of drawn terrain
     * doesn't show against it.
     */
    private static final String FRAGMENT = WorldShaders.COMMON + """
            in vec2 v_ndc;
            uniform vec3 u_forward;
            uniform vec3 u_right;
            uniform vec3 u_up;
            uniform vec3 u_camera;
            uniform float u_skyAmount;
            uniform float u_stars;
            uniform mat3 u_turn; // of the sky round the pole
            out vec4 fragColor;
            """ + SKY_FUNCTION + """

            // Small squares in the cells of a cube round the world, more of them along a band across the sky.
            vec3 starsAt(vec3 d) {
                vec3 e = u_turn * d;
                vec3 a = abs(e);
                float most = max(a.x, max(a.y, a.z));
                vec2 on = most == a.x ? e.yz / e.x : most == a.y ? e.xz / e.y + 7.0 : e.xy / e.z + 13.0;
                on += most == a.x ? step(0.0, e.x) * 3.0 : most == a.y ? step(0.0, e.y) * 3.0 : step(0.0, e.z) * 3.0;
                float band = exp(-22.0 * pow(dot(e, vec3(0.48, 0.60, 0.64)), 2.0));
                vec2 grid = on * 90.0;
                vec2 cell = floor(grid);
                float r = hash2(cell + 3.7);
                vec3 light = vec3(0.0);
                if (r < 0.055 + 0.16 * band) {
                    vec2 at = 0.15 + 0.7 * vec2(hash2(cell + 11.3), hash2(cell + 29.1));
                    float big = pow(hash2(cell + 51.9), 7.0);
                    float half_ = mix(0.055, 0.13, big);
                    vec2 off = abs(fract(grid) - at);
                    // Never smaller than a pixel: it would come and go as the view turns.
                    float px = fwidth(grid.x) < 0.5 ? max(fwidth(grid.x), fwidth(grid.y)) : 0.06;
                    float shows = clamp((half_ + 0.5 * px - max(off.x, off.y)) / px, 0.0, 1.0) * min(1.0, 2.0 * half_ / px);
                    float twinkle = 0.82 + 0.18 * sin(u_time * (1.0 + 3.0 * hash2(cell + 5.0)) + 40.0 * r);
                    vec3 hue = mix(vec3(0.72, 0.82, 1.0), vec3(1.0, 0.86, 0.68), hash2(cell + 71.0));
                    light = hue * shows * twinkle * mix(0.30, 1.0, big);
                }
                // The band's own faint light, in steps.
                float dust = vnoise(on * 9.0) * 0.6 + vnoise(on * 23.0) * 0.4;
                light += vec3(0.055, 0.065, 0.10) * band * floor(smoothstep(0.25, 0.85, dust) * 5.0) / 5.0;
                return light;
            }

            // The moon, of blocks: a ball lit from the side the sun is on. w is how much of the sky it covers here.
            vec4 moonAt(vec3 d) {
                const float WIDE = 0.034;
                const float BLOCKS = 9.0;
                float ahead = dot(d, u_moon);
                if (ahead < 0.99) {
                    return vec4(0.0);
                }
                vec3 right = normalize(vec3(-u_moon.z, 0.0, u_moon.x));
                vec3 up = cross(u_moon, right);
                vec2 at = vec2(dot(d, right), dot(d, up)) / (ahead * WIDE);
                vec2 block = (floor(at * BLOCKS) + 0.5) / BLOCKS;
                float r2 = dot(block, block);
                if (r2 > 1.0) {
                    return vec4(0.0);
                }
                float age = u_moonLight.w * 6.2831853;
                vec3 n = vec3(block, sqrt(1.0 - r2));
                float lit = smoothstep(-0.05, 0.16, dot(n, vec3(-sin(age), 0.0, -cos(age))));
                float spots = 0.80 + 0.20 * step(0.38, vnoise(block * 2.6 + 4.0)) - 0.10 * hash2(floor(at * BLOCKS));
                return vec4(vec3(1.05, 1.03, 0.95) * spots * lit * 1.1, 1.0);
            }

            void main() {
                vec3 d = normalize(u_forward + v_ndc.x * u_right + v_ndc.y * u_up);
                vec3 c = skyColor(d);
                float clear = smoothstep(0.0, 0.22, d.y);
                vec4 moon = moonAt(d);
                if (u_stars > 0.0 && d.y > 0.0) {
                    c += starsAt(d) * u_stars * clear * (1.0 - moon.w);
                }
                c += moon.rgb * smoothstep(-0.02, 0.06, d.y) * mix(0.35, 1.0, u_stars);
                float s = dot(d, u_sun);
                c += u_disc * smoothstep(0.99955, 0.99975, s) * 2.5;
                vec3 rel = d * u_fadeEnd;
                vec3 field = throughAir(u_fogColor, u_camera + rel, rel, u_fadeEnd);
                fragColor = vec4(mix(field, c, u_skyAmount), 1.0);
            }
            """;

    private final GlShader shader = new GlShader(VERTEX, FRAGMENT);
    private final int vao = glGenVertexArrays();
    private final int uForward = shader.uniform("u_forward");
    private final int uRight = shader.uniform("u_right");
    private final int uUp = shader.uniform("u_up");
    private final int uCamera = shader.uniform("u_camera");
    private final int uSkyAmount = shader.uniform("u_skyAmount");
    private final int uStars = shader.uniform("u_stars");
    private final int uTurn = shader.uniform("u_turn");
    private final float[] turn = new float[9];
    private final WorldUniforms world = new WorldUniforms(shader);
    private final SunUniforms sun = new SunUniforms(shader);

    public void render(Camera camera, Atmosphere atmosphere) {
        float tanY = (float) Math.tan(Math.toRadians(camera.fovYDegrees) / 2.0);
        float tanX = tanY * camera.viewportWidth / (float) Math.max(1, camera.viewportHeight);
        float fx = camera.direction.x, fy = camera.direction.y, fz = camera.direction.z;
        // right = forward × worldUp, up = right × forward
        float rx = -fz, ry = 0f, rz = fx;
        float rl = (float) Math.sqrt(rx * rx + rz * rz);
        if (rl < 1e-5f) {
            rx = 1f;
            rz = 0f;
            rl = 1f;
        }
        rx /= rl;
        rz /= rl;
        float ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx;

        shader.use();
        glUniform3f(uForward, fx, fy, fz);
        glUniform3f(uRight, rx * tanX, ry * tanX, rz * tanX);
        glUniform3f(uUp, ux * tanY, uy * tanY, uz * tanY);
        glUniform3f(uCamera, camera.position.x, camera.position.y, camera.position.z);
        glUniform1f(uSkyAmount, atmosphere.skyAmount);
        world.set(atmosphere, 0f, null, false);
        sun.set(atmosphere);
        glUniform1f(uStars, atmosphere.heavens.stars);
        turn(atmosphere.heavens.turned);
        glDisable(GL_DEPTH_TEST);
        glDepthMask(false);
        glDisable(GL_BLEND);
        glDisable(GL_CULL_FACE);
        glBindVertexArray(vao);
        glDrawArrays(GL_TRIANGLES, 0, 3);
        glBindVertexArray(0);
        glDepthMask(true);
        glUseProgram(0);
    }

    /** Turns the stars round the pole, which stands in the north (-z), as far as the day has gone. */
    private void turn(float angle) {
        float x = 0.10f, y = 0.52f, z = -0.848f;
        float c = (float) Math.cos(angle), s = (float) Math.sin(angle), k = 1 - c;
        turn[0] = c + x * x * k;
        turn[1] = y * x * k + z * s;
        turn[2] = z * x * k - y * s;
        turn[3] = x * y * k - z * s;
        turn[4] = c + y * y * k;
        turn[5] = z * y * k + x * s;
        turn[6] = x * z * k + y * s;
        turn[7] = y * z * k - x * s;
        turn[8] = c + z * z * k;
        glUniformMatrix3fv(uTurn, false, turn);
    }

    public void dispose() {
        glDeleteVertexArrays(vao);
        shader.dispose();
    }

    /** The uniforms of {@link #SKY_GLSL} in one program. */
    static final class SunUniforms {
        private final int sunDir;
        private final int sunColor;
        private final int daylight;
        private final int sun;
        private final int disc;
        private final int glow;
        private final int moon;
        private final int moonLight;
        private final int horizon;
        private final int zenith;

        SunUniforms(GlShader shader) {
            sunDir = shader.uniform("u_sunDir");
            sunColor = shader.uniform("u_sunColor");
            daylight = shader.uniform("u_daylight");
            sun = shader.uniform("u_sun");
            disc = shader.uniform("u_disc");
            glow = shader.uniform("u_glow");
            moon = shader.uniform("u_moon");
            moonLight = shader.uniform("u_moonLight");
            horizon = shader.uniform("u_horizon");
            zenith = shader.uniform("u_zenith");
        }

        void set(Atmosphere atmosphere) {
            Heavens h = atmosphere.heavens;
            put(sunDir, h.key);
            put(sunColor, h.keyColor);
            put(daylight, atmosphere.daylight);
            put(sun, h.sun);
            put(disc, h.disc);
            put(glow, h.glow);
            put(moon, h.moon);
            float shines = h.moonLit * h.night;
            glUniform4f(moonLight, 0.50f * shines, 0.62f * shines, 0.85f * shines, h.moonAge);
            put(horizon, h.horizon);
            put(zenith, h.zenith);
        }

        private static void put(int uniform, float[] c) {
            glUniform3f(uniform, c[0], c[1], c[2]);
        }
    }
}
