package com.example.abyss.render;

import static org.lwjgl.opengl.GL33.*;

/**
 * The sky behind the world: a gradient from a pale hazy horizon to blue overhead, with the sun
 * and its glow. It fades away as the camera goes down the pit ({@link Atmosphere#skyAmount}),
 * leaving the force field: the layer's haze looking across, the glow of the shaft's light
 * looking up ({@link Atmosphere#veilUp}) and darkness looking down ({@link Atmosphere#veilDown}),
 * exactly as terrain at the end of the drawn distance would show, glow through the shaft and all.
 * Drawn first, over the whole screen, without depth.
 */
public final class SkyRenderer {

    /** The sky's colour in a direction, {@code skyColor(d)}: needs the sun and sky uniforms. */
    private static final String SKY_FUNCTION = """

            vec3 skyColor(vec3 d) {
                float up = clamp(d.y, -1.0, 1.0);
                vec3 c = mix(u_horizon, u_zenith, pow(max(up, 0.0), 0.5));
                c = mix(c, u_horizon, clamp(-up * 6.0, 0.0, 1.0));
                float s = max(dot(d, u_sunDir), 0.0);
                c += u_sunColor * (0.18 * pow(s, 5.0) + 0.45 * pow(s, 60.0));
                return c;
            }
            """;

    /** Sky colour in a direction, with its uniforms; shared with the sea's reflections. */
    static final String SKY_GLSL = """
            uniform vec3 u_sunDir;
            uniform vec3 u_sunColor;
            uniform vec3 u_horizon;
            uniform vec3 u_zenith;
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
            uniform vec3 u_horizon;
            uniform vec3 u_zenith;
            out vec4 fragColor;
            """ + SKY_FUNCTION + """

            void main() {
                vec3 d = normalize(u_forward + v_ndc.x * u_right + v_ndc.y * u_up);
                vec3 c = skyColor(d);
                float s = dot(d, u_sunDir);
                c += u_sunColor * smoothstep(0.99955, 0.99975, s) * 2.5;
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
        sun.set();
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

    public void dispose() {
        glDeleteVertexArrays(vao);
        shader.dispose();
    }

    /** The sun and sky colour uniforms of {@link #SKY_GLSL} in one program. */
    static final class SunUniforms {
        private final int sunDir;
        private final int sunColor;
        private final int horizon;
        private final int zenith;

        SunUniforms(GlShader shader) {
            sunDir = shader.uniform("u_sunDir");
            sunColor = shader.uniform("u_sunColor");
            horizon = shader.uniform("u_horizon");
            zenith = shader.uniform("u_zenith");
        }

        void set() {
            float[] d = Atmosphere.SUN_DIR, c = Atmosphere.SUN_COLOR, h = Atmosphere.HORIZON, z = Atmosphere.ZENITH;
            glUniform3f(sunDir, d[0], d[1], d[2]);
            glUniform3f(sunColor, c[0], c[1], c[2]);
            glUniform3f(horizon, h[0], h[1], h[2]);
            glUniform3f(zenith, z[0], z[1], z[2]);
        }
    }
}
