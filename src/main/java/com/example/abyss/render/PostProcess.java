package com.example.abyss.render;

import com.example.abyss.engine.profile.Part;

import static org.lwjgl.opengl.GL33.*;

/**
 * Turns the scene, drawn in floating point so light can go past white, into the picture:
 * <ul>
 *   <li><b>Bloom</b>: what is brighter than {@value #THRESHOLD} (the sun, sunlit faces at their
 *       brightest, lava, the core) is halved {@value #LEVELS} times, then added back up level by
 *       level with a tent filter, which spreads a soft glow round it; {@value #STRENGTH} of it is
 *       added to the scene.</li>
 *   <li><b>Tone curve</b>: unchanged up to {@value #KNEE}, above that rolling off smoothly
 *       towards 1, so bright light keeps its colour and shape instead of clipping flat. The
 *       scene's colours were made for the screen, so the curve leaves everything below the knee
 *       as it was.</li>
 *   <li><b>Grade</b>: a little more saturation, highlights a touch warmer and shadows a touch
 *       cooler, and a faint vignette.</li>
 * </ul>
 */
final class PostProcess {

    static final int LEVELS = 6;
    static final String THRESHOLD = "0.95";
    static final String STRENGTH = "0.10";
    static final String KNEE = "0.90";

    private static final String VERTEX = """
            #version 330 core
            out vec2 v_uv;
            void main() {
                vec2 p = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
                v_uv = p;
                gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
            }
            """;

    /** Halves: the average of 16 texels by four bilinear taps; the first pass keeps only what is bright. */
    private static final String DOWN = """
            #version 330 core
            in vec2 v_uv;
            uniform sampler2D u_src;
            uniform vec2 u_texel;
            uniform float u_first;
            out vec4 fragColor;
            void main() {
                vec3 c = 0.25 * (texture(u_src, v_uv + u_texel * vec2(-1, -1)).rgb
                        + texture(u_src, v_uv + u_texel * vec2(1, -1)).rgb
                        + texture(u_src, v_uv + u_texel * vec2(-1, 1)).rgb
                        + texture(u_src, v_uv + u_texel * vec2(1, 1)).rgb);
                if (u_first > 0.5) {
                    // One broken pixel would be smeared over a square of the picture.
                    if (any(isnan(c)) || any(isinf(c))) {
                        c = vec3(0.0);
                    }
                    float lum = max(c.r, max(c.g, c.b));
                    // Soft knee: what is just over the threshold glows a little.
                    float soft = clamp(lum - %s + 0.25, 0.0, 0.5);
                    float over = max(soft * soft, lum - %s);
                    c *= over / max(lum, 1e-4);
                }
                fragColor = vec4(c, 1.0);
            }
            """.formatted(THRESHOLD, THRESHOLD);

    /** Doubles: a 3 × 3 tent filter of the smaller level, added onto the larger one. */
    private static final String UP = """
            #version 330 core
            in vec2 v_uv;
            uniform sampler2D u_src;
            uniform vec2 u_texel;
            out vec4 fragColor;
            void main() {
                vec3 c = 4.0 * texture(u_src, v_uv).rgb;
                c += 2.0 * (texture(u_src, v_uv + vec2(u_texel.x, 0)).rgb + texture(u_src, v_uv - vec2(u_texel.x, 0)).rgb
                        + texture(u_src, v_uv + vec2(0, u_texel.y)).rgb + texture(u_src, v_uv - vec2(0, u_texel.y)).rgb);
                c += texture(u_src, v_uv + u_texel).rgb + texture(u_src, v_uv - u_texel).rgb
                        + texture(u_src, v_uv + vec2(u_texel.x, -u_texel.y)).rgb
                        + texture(u_src, v_uv + vec2(-u_texel.x, u_texel.y)).rgb;
                fragColor = vec4(c / 16.0, 1.0);
            }
            """;

    private static final String FINAL = """
            #version 330 core
            in vec2 v_uv;
            uniform sampler2D u_scene;
            uniform sampler2D u_bloom;
            uniform float u_bloomOn;
            uniform float u_night;
            out vec4 fragColor;
            const float KNEE = %s;

            // Identity below the knee, then a smooth roll-off towards 1 (same slope at the knee).
            vec3 toneCurve(vec3 x) {
                vec3 over = max(x - KNEE, 0.0);
                vec3 rolled = KNEE + (1.0 - KNEE) * (1.0 - exp(-over / (1.0 - KNEE)));
                return mix(x, rolled, step(KNEE, x));
            }

            void main() {
                vec3 c = texture(u_scene, v_uv).rgb;
                c += u_bloomOn * %s * texture(u_bloom, v_uv).rgb;
                c = toneCurve(max(c, 0.0));
                float lum = dot(c, vec3(0.299, 0.587, 0.114));
                c = mix(vec3(lum), c, 1.10);
                // In the dark eyes see little colour, and what there is looks blue; what a lamp lights keeps its own.
                float dim = u_night * (1.0 - smoothstep(0.04, 0.30, lum));
                c = mix(c, lum * vec3(0.80, 0.98, 1.30), 0.62 * dim);
                // Warm highlights, cool shadows.
                c *= mix(vec3(0.97, 0.99, 1.04), vec3(1.03, 1.0, 0.96), smoothstep(0.15, 0.75, lum));
                vec2 d = v_uv - 0.5;
                c *= 1.0 - 0.22 * dot(d, d);
                // Half a step of the screen's 256 either way, always the same at a pixel: else a night sky is bands of one colour each.
                c += (fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5) / 255.0;
                fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
            }
            """.formatted(KNEE, STRENGTH);

    private final GlShader down = new GlShader(VERTEX, DOWN);
    private final GlShader up = new GlShader(VERTEX, UP);
    private final GlShader last = new GlShader(VERTEX, FINAL);
    private final int downSrc = down.uniform("u_src");
    private final int downTexel = down.uniform("u_texel");
    private final int downFirst = down.uniform("u_first");
    private final int upSrc = up.uniform("u_src");
    private final int upTexel = up.uniform("u_texel");
    private final int lastScene = last.uniform("u_scene");
    private final int lastBloom = last.uniform("u_bloom");
    private final int lastBloomOn = last.uniform("u_bloomOn");
    private final int lastNight = last.uniform("u_night");
    private final int vao = glGenVertexArrays();
    private final int[] textures = new int[LEVELS];
    private final int[] framebuffers = new int[LEVELS];
    private final int[] widths = new int[LEVELS];
    private final int[] heights = new int[LEVELS];
    private int width;
    private int height;
    private boolean bloomOn = true;

    void setBloom(boolean on) {
        bloomOn = on;
    }

    boolean isBloom() {
        return bloomOn;
    }

    /** Draws {@code scene} ({@code w} × {@code h}) to the window's framebuffer; {@code night} is 0 by day and 1 when it is dark. */
    void apply(int scene, int w, int h, float night) {
        glDisable(GL_DEPTH_TEST);
        glDepthMask(false);
        glDisable(GL_CULL_FACE);
        glDisable(GL_BLEND);
        glBindVertexArray(vao);
        Part.BLOOM.begins();
        if (bloomOn) {
            ensureSize(w, h);
            bloom(scene, w, h);
        }
        Part.PICTURE.begins();
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        glViewport(0, 0, w, h);
        last.use();
        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_2D, bloomOn ? textures[0] : 0);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, scene);
        glUniform1i(lastScene, 0);
        glUniform1i(lastBloom, 1);
        glUniform1f(lastNight, night);
        glUniform1f(lastBloomOn, bloomOn ? 1f : 0f);
        glDrawArrays(GL_TRIANGLES, 0, 3);
        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_2D, 0);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, 0);
        glBindVertexArray(0);
        glUseProgram(0);
        glDepthMask(true);
    }

    private void bloom(int scene, int w, int h) {
        down.use();
        glUniform1i(downSrc, 0);
        glActiveTexture(GL_TEXTURE0);
        int source = scene;
        int sourceW = w;
        int sourceH = h;
        for (int i = 0; i < LEVELS; i++) {
            glBindFramebuffer(GL_FRAMEBUFFER, framebuffers[i]);
            glViewport(0, 0, widths[i], heights[i]);
            glBindTexture(GL_TEXTURE_2D, source);
            glUniform2f(downTexel, 1f / sourceW, 1f / sourceH);
            glUniform1f(downFirst, i == 0 ? 1f : 0f);
            glDrawArrays(GL_TRIANGLES, 0, 3);
            source = textures[i];
            sourceW = widths[i];
            sourceH = heights[i];
        }
        up.use();
        glUniform1i(upSrc, 0);
        glEnable(GL_BLEND);
        glBlendFunc(GL_ONE, GL_ONE);
        for (int i = LEVELS - 1; i > 0; i--) {
            glBindFramebuffer(GL_FRAMEBUFFER, framebuffers[i - 1]);
            glViewport(0, 0, widths[i - 1], heights[i - 1]);
            glBindTexture(GL_TEXTURE_2D, textures[i]);
            glUniform2f(upTexel, 1f / widths[i], 1f / heights[i]);
            glDrawArrays(GL_TRIANGLES, 0, 3);
        }
        glDisable(GL_BLEND);
        glBindTexture(GL_TEXTURE_2D, 0);
    }

    private void ensureSize(int w, int h) {
        if (w == width && h == height && textures[0] != 0) {
            return;
        }
        deleteTargets();
        width = w;
        height = h;
        int lw = w, lh = h;
        for (int i = 0; i < LEVELS; i++) {
            lw = Math.max(1, lw / 2);
            lh = Math.max(1, lh / 2);
            widths[i] = lw;
            heights[i] = lh;
            textures[i] = glGenTextures();
            glBindTexture(GL_TEXTURE_2D, textures[i]);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_R11F_G11F_B10F, lw, lh, 0, GL_RGB, GL_FLOAT, (java.nio.ByteBuffer) null);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
            framebuffers[i] = glGenFramebuffers();
            glBindFramebuffer(GL_FRAMEBUFFER, framebuffers[i]);
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, textures[i], 0);
        }
        glBindTexture(GL_TEXTURE_2D, 0);
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
    }

    private void deleteTargets() {
        for (int i = 0; i < LEVELS; i++) {
            if (textures[i] != 0) {
                glDeleteTextures(textures[i]);
                glDeleteFramebuffers(framebuffers[i]);
                textures[i] = 0;
            }
        }
    }

    void dispose() {
        deleteTargets();
        glDeleteVertexArrays(vao);
        down.dispose();
        up.dispose();
        last.dispose();
    }
}
