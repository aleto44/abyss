package com.example.abyss.render;

import com.example.abyss.world.gen.island.IslandShape;

import static org.lwjgl.opengl.GL33.*;

/**
 * The sea's surface: one flat plane just under sea level ({@link #SURFACE}) centred under the camera, reaching far past the
 * end of distant terrain so its edge sits on the horizon, drawn after the opaque terrain and before see-through blocks. Sea blocks
 * themselves have no faces.
 * <p>
 * Everything else happens per pixel:
 * <ul>
 *   <li>Waves: eight travelling sine waves of 2 to 70 blocks, the short ones fading out with
 *       distance, bend the surface normal.</li>
 *   <li>Reflection of the sky, weighted by Fresnel (little straight down, nearly all at a
 *       grazing angle), and the sun's glitter.</li>
 *   <li>Depth: the scene's depth buffer (copied, see {@link SceneTarget#copyDepth}) gives how far
 *       the sea floor lies below each pixel. Shallows are turquoise and let the sand show
 *       through; deep water is dark blue; foam laps where the water is under a block deep.</li>
 *   <li>The same haze as the terrain.</li>
 * </ul>
 * There is no sea within {@link IslandShape#DRY_RADIUS} of the centre, so the plane is cut away
 * there (the pit would otherwise get a floor of water at y = 0). Seen from below, the surface is
 * a bright murky ceiling.
 */
public final class OceanRenderer {

    private static final String VERTEX = """
            #version 330 core
            uniform mat4 u_viewProj;
            uniform vec3 u_camPos;
            uniform float u_extent;
            uniform float u_seaY;
            out vec3 v_rel;
            const vec2 CORNERS[6] = vec2[](vec2(-1, -1), vec2(1, -1), vec2(1, 1),
                                           vec2(-1, -1), vec2(1, 1), vec2(-1, 1));
            void main() {
                vec2 c = CORNERS[gl_VertexID] * u_extent;
                v_rel = vec3(c.x, u_seaY - u_camPos.y, c.y);
                gl_Position = u_viewProj * vec4(v_rel, 1.0);
            }
            """;

    private static final String FRAGMENT = """
            #version 330 core
            in vec3 v_rel;
            uniform vec3 u_camPos;
            uniform vec3 u_camForward;
            uniform float u_near;
            uniform float u_time;
            uniform sampler2D u_depth;
            uniform int u_hasDepth;
            uniform vec2 u_viewport;
            uniform float u_dryRadius;
            uniform vec3 u_fogColor;
            uniform float u_fogDensity;
            uniform float u_light;
            out vec4 fragColor;
            """ + SkyRenderer.SKY_GLSL + WorldShaders.WATER_HAZE + LampTextures.GLSL + """

            const vec3 SHALLOW = vec3(0.16, 0.58, 0.58);
            const vec3 DEEP = vec3(0.025, 0.14, 0.26);

            // One travelling wave's slope: direction, wavelength, height, phase offset.
            vec2 wave(vec2 p, vec2 dir, float len, float amp, float off, float fade) {
                float k = 6.2831853 / len;
                float w = sqrt(9.8 * k);
                return dir * (amp * k * cos(k * dot(dir, p) - w * u_time + off) * fade);
            }

            vec2 slope(vec2 p, float dist) {
                vec2 s = vec2(0.0);
                const float L[8] = float[](71.0, 43.0, 29.0, 17.0, 11.0, 6.7, 4.1, 2.3);
                const float A[8] = float[](0.70, 0.45, 0.32, 0.20, 0.13, 0.08, 0.05, 0.03);
                const vec2 D[8] = vec2[](vec2(0.82, 0.57), vec2(0.35, 0.94), vec2(0.96, -0.28),
                                         vec2(-0.45, 0.89), vec2(0.70, 0.71), vec2(0.13, -0.99),
                                         vec2(-0.86, 0.51), vec2(0.99, 0.10));
                for (int i = 0; i < 8; i++) {
                    float fade = clamp(1.0 - dist / (L[i] * 90.0), 0.0, 1.0);
                    if (fade > 0.0) {
                        s += wave(p, D[i], L[i], A[i], float(i) * 1.7, fade);
                    }
                }
                return s;
            }

            void main() {
                vec2 world = v_rel.xz + u_camPos.xz;
                if (dot(world, world) < u_dryRadius * u_dryRadius) {
                    discard;
                }
                float dist = length(v_rel);
                vec3 view = v_rel / dist;

                // How far below the surface the scene behind this pixel is.
                float floorDepth = 1000.0;
                float thickness = 1000.0;
                if (u_hasDepth == 1) {
                    float d = texture(u_depth, gl_FragCoord.xy / u_viewport).r;
                    if (d > 1e-7) {
                        float ratio = (u_near / d) / max(dot(v_rel, u_camForward), 1e-4);
                        thickness = max(dist * (ratio - 1.0), 0.0);
                        floorDepth = max(-(v_rel.y * ratio) + v_rel.y, 0.0);
                    }
                }

                vec2 sl = slope(world, dist);
                vec3 n = normalize(vec3(-sl.x, 1.0, -sl.y));
                // Haze only: the sea goes on past the end of distant terrain, to the horizon.
                float fog = 1.0 - exp(-dist * u_fogDensity);

                if (v_rel.y > 0.0) {
                    // Under the sea, looking up at the surface.
                    vec3 c = mix(DEEP * 1.8, vec3(0.45, 0.66, 0.70), pow(max(-view.y, 0.0), 2.0));
                    fragColor = vec4(throughWater(c * u_light * u_daylight, u_fogColor, u_fogDensity, v_rel, dist), 0.92);
                    return;
                }

                float cosTheta = max(dot(n, -view), 0.0);
                float fresnel = 0.02 + 0.98 * pow(1.0 - cosTheta, 5.0);
                vec3 r = reflect(view, n);
                r.y = abs(r.y);
                vec3 sky = skyColor(r);
                float spec = pow(max(dot(r, u_sunDir), 0.0), 350.0) * 6.0;

                float sunUp = max(u_sun.y, 0.0);
                vec3 body = mix(SHALLOW, DEEP, smoothstep(0.0, 35.0, floorDepth)) * (0.55 + 0.6 * sunUp) * u_daylight;
                float alpha = 1.0 - exp(-thickness * 0.10);

                vec3 color = mix(body, sky, fresnel);
                alpha = mix(alpha, 1.0, fresnel);

                // Foam where the sea floor comes within a block of the surface.
                float lap = 0.35 * sin(dot(world, vec2(0.21, 0.17)) + u_time * 1.4)
                          + 0.25 * sin(dot(world, vec2(-0.37, 0.29)) - u_time * 1.1);
                float foam = (1.0 - smoothstep(0.0, 1.3, floorDepth + lap)) * step(floorDepth, 3.0);
                color = mix(color, vec3(0.93, 0.96, 0.95) * u_daylight, foam * 0.85);
                alpha = max(alpha, foam * 0.85);

                if (dist < 900.0) {
                    // Lamps on the jetty and the shore: the water gives some of it back, more where a wave leans towards it.
                    vec3 lamp = lampLight(vec3(world.x, v_rel.y + u_camPos.y, world.y), normalize(vec3(-sl.x * 5.0, 1.0, -sl.y * 5.0)));
                    float gives = max(lamp.r, max(lamp.g, lamp.b));
                    color += lamp * (0.12 + 0.55 * pow(1.0 - cosTheta, 2.0));
                    alpha = min(1.0, alpha + 0.25 * gives);
                }
                color += u_sunColor * spec;
                alpha = min(1.0, alpha + spec);

                color *= u_light;
                fragColor = vec4(mix(color, u_fogColor, fog), mix(alpha, 1.0, fog));
            }
            """;

    private final GlShader shader = new GlShader(VERTEX, FRAGMENT);
    private final int vao = glGenVertexArrays();
    private final int uViewProj = shader.uniform("u_viewProj");
    private final int uCamPos = shader.uniform("u_camPos");
    private final int uCamForward = shader.uniform("u_camForward");
    private final int uNear = shader.uniform("u_near");
    private final int uExtent = shader.uniform("u_extent");
    private final int uSeaY = shader.uniform("u_seaY");
    private final int uTime = shader.uniform("u_time");
    private final int uDepth = shader.uniform("u_depth");
    private final int uHasDepth = shader.uniform("u_hasDepth");
    private final int uViewport = shader.uniform("u_viewport");
    private final int uDryRadius = shader.uniform("u_dryRadius");
    private final int uFogColor = shader.uniform("u_fogColor");
    private final int uFogDensity = shader.uniform("u_fogDensity");
    private final int uLight = shader.uniform("u_light");
    private final SkyRenderer.SunUniforms sun = new SkyRenderer.SunUniforms(shader);
    private final LampTextures.Uniforms lamps = new LampTextures.Uniforms(shader);
    private float time;
    /** Half the side of the sea plane: far enough that its edge sits on the horizon. */
    private static final float SEA_EXTENT = 80_000f;
    /**
     * The plane's height: a little under the sea blocks' top. Shore rocks and beaches have tops exactly at sea level, and a
     * plane level with them flickered through them with every turn of the camera. A tenth is off the quarter-block grid
     * that fine blocks stand on, so nothing built in the water is level with it either.
     */
    private static final float SURFACE = IslandShape.SEA_LEVEL - 0.1f;

    /** Sets the waves' time: the world's ({@link com.example.abyss.world.air.Air}). */
    public void setTime(float seconds) {
        time = seconds;
    }

    /** Whether any of it may be in view. */
    boolean inView(Camera camera) {
        // Nothing to see from deep in the pit; the plane is hidden behind rock anyway.
        return camera.position.y >= SURFACE - 1200f && camera.seesLevel(SURFACE - camera.position.y);
    }

    /**
     * Draws the sea surface into the bound scene with depth testing.
     *
     * @param depthTexture copy of the scene's depth so far, or 0 when there is none
     */
    void draw(Camera camera, Atmosphere atmosphere, int depthTexture) {
        float seaY = SURFACE;
        shader.use();
        glUniformMatrix4fv(uViewProj, false, camera.viewProjection.val);
        glUniform3f(uCamPos, camera.position.x, camera.position.y, camera.position.z);
        glUniform3f(uCamForward, camera.direction.x, camera.direction.y, camera.direction.z);
        glUniform1f(uNear, camera.near);
        glUniform1f(uExtent, SEA_EXTENT);
        glUniform1f(uSeaY, seaY);
        glUniform1f(uTime, time);
        glUniform1i(uHasDepth, depthTexture != 0 ? 1 : 0);
        glUniform2f(uViewport, camera.viewportWidth, camera.viewportHeight);
        glUniform1f(uDryRadius, IslandShape.DRY_RADIUS);
        glUniform3f(uFogColor, atmosphere.fogColor.r, atmosphere.fogColor.g, atmosphere.fogColor.b);
        glUniform1f(uFogDensity, atmosphere.fogDensity);
        glUniform1f(uLight, atmosphere.light);
        sun.set(atmosphere);
        lamps.set(atmosphere.lamps, time);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, depthTexture);
        glUniform1i(uDepth, 0);

        glEnable(GL_DEPTH_TEST);
        glDepthFunc(camera.depthFunc());
        glDepthMask(true);
        glDisable(GL_CULL_FACE);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glBindVertexArray(vao);
        glDrawArrays(GL_TRIANGLES, 0, 6);
        glBindVertexArray(0);
        glBindTexture(GL_TEXTURE_2D, 0);
        glDisable(GL_BLEND);
    }

    public void dispose() {
        glDeleteVertexArrays(vao);
        shader.dispose();
    }
}
