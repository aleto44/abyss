package com.example.abyss.render;

import com.badlogic.gdx.math.Matrix4;
import com.example.abyss.life.Stage;
import com.example.abyss.light.Lights;

import java.util.Arrays;

import static org.lwjgl.opengl.GL33.*;

/**
 * The shadows people, animals and what they carry throw from lamps and from lights that move. Blocks stop those lights in another way
 * ({@link LampTextures}); this is only about figures.
 * <p>
 * The {@value #SLOTS} lights that matter most to what is seen each have a cube of {@value #FACE} texels a side, laid out as a row of one depth
 * texture, and the figures near them are drawn into it anew every frame, seen from the flame: only into the sides they are on. A pixel that finds a figure
 * between itself and a light loses that light: one that moves isn't added, and a lamp that stays, which is in the boxes with all the others, is taken off
 * again ({@code lampLight}). Lights further down the list give way slowly, and so do figures far off.
 * <p>
 * Whoever carries a light throws no shadow from that one: it hangs at their side, and half the street would be dark.
 */
final class LampShadows {

    /** Lights that have shadows at once. */
    static final int SLOTS = 12;
    /** Texels along a side of a cube. */
    static final int FACE = 256;
    static final int UNIT = 15;
    /** Blocks from the flame to where figures begin to be in its way. */
    static final float NEAR = 0.15f;
    /** Blocks from the camera to the last figure that throws one, and to where they begin to be fainter. */
    private static final float SEEN = 44f;
    private static final float WHOLE = 30f;
    /** A light nearer to the middle of somebody than this, level, and no higher than they are, is their own. */
    private static final float OWN = 0.9f;
    /** Further than this a lamp's shadows aren't looked for, in blocks from the camera. */
    private static final double LAMPS = 70;
    /** How strongly somebody must be lit for their shadow to be all there. */
    private static final float FAINT = 0.03f;

    private static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec4 a_pos;
            layout(location = 1) in vec4 a_data;
            uniform mat4 u_lightMat;
            """ + Movers.GLSL + """
            void main() {
                gl_Position = u_lightMat * vec4(moved(a_pos.xyz, a_data.z), 1.0);
            }
            """;
    private static final String FRAGMENT = """
            #version 330 core
            void main() {
            }
            """;

    private final GlShader shader = new GlShader(VERTEX, FRAGMENT);
    private final int uLightMat = shader.uniform("u_lightMat");
    private final int texture = glGenTextures();
    private final int framebuffer = glGenFramebuffers();
    private final Matrix4 matrix = new Matrix4();

    /** Of each slot: where the light is from the camera and how far it reaches; how much of its shadows there is; and a bit for each side anybody is on. */
    private final float[] from = new float[4 * SLOTS];
    final float[] weights = new float[SLOTS];
    final int[] sides = new int[SLOTS];
    /** Which of the movers' orders draw a side: from this one to the next. */
    private final int[] orders = new int[SLOTS * 6 + 1];
    private int slots;
    /** The slot of each light that moves, or -1. */
    final int[] moverSlots = new int[Lights.MOVING];
    /** Lamps that stay, among the slots: where in the world and how far, their colours, and their slots. */
    final float[] places = new float[4 * SLOTS];
    final float[] colours = new float[3 * SLOTS];
    final int[] stillSlots = new int[SLOTS];
    int stills;
    /** Whether any light burns so near that there could be shadows. */
    boolean near;

    /** The figures that throw any, from the camera: x, y, z, reach. */
    private float[] figures = new float[4 * 64];
    /** Of each of them: which of the stage's batches it is in, which of the frame's movers it is, and a bit for each side of the light at hand it is on. */
    private int[] batch = new int[64];
    private int[] number = new int[64];
    private int[] on = new int[64];
    private int figureCount;

    /** Lights to choose from: from the camera and reach, colour, strength of the best lit figure, which mover it is or -1. */
    private static final int FIELDS = 9;
    private float[] found = new float[FIELDS * 64];
    private int foundCount;
    private final int[] chosen = new int[SLOTS + 1];

    LampShadows() {
        Movers.link(shader);
        glBindTexture(GL_TEXTURE_2D, texture);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_DEPTH_COMPONENT24, FACE * 6, FACE * SLOTS, 0, GL_DEPTH_COMPONENT, GL_FLOAT, (java.nio.ByteBuffer) null);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_MODE, GL_COMPARE_REF_TO_TEXTURE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_FUNC, GL_LEQUAL);
        glBindTexture(GL_TEXTURE_2D, 0);
        glBindFramebuffer(GL_FRAMEBUFFER, framebuffer);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, texture, 0);
        glDrawBuffer(GL_NONE);
        glReadBuffer(GL_NONE);
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        clear();
    }

    /** No shadows this frame. */
    void clear() {
        slots = 0;
        stills = 0;
        near = false;
        Arrays.fill(moverSlots, -1);
        Arrays.fill(sides, 0);
    }

    // ------------------------------------------------------------------ which lights

    /** Picks the lights of the frame, and has the figures near them drawn. After the lights that move were chosen, and the figures gathered. */
    void gather(Stage stage, LifeRenderer life, LampTextures lamps, Camera camera, Movers movers) {
        clear();
        Lights lights = lamps.lights();
        gatherFigures(stage, life.first());
        foundCount = 0;
        float px = camera.position.x;
        float py = camera.position.y;
        float pz = camera.position.z;
        for (int i = 0; i < lamps.moving(); i++) {
            if (lights.places[i * 4 + 3] < 0) {
                continue; // too far off for anybody to see what shades what
            }
            consider(lights.places[i * 4] - px, lights.places[i * 4 + 1] - py, lights.places[i * 4 + 2] - pz, lights.places[i * 4 + 3],
                    lights.colours[i * 3], lights.colours[i * 3 + 1], lights.colours[i * 3 + 2], i);
        }
        lights.burning(px, py, pz, LAMPS, (x, y, z, far, r, g, b) -> consider((float) (x - px), (float) (y - py), (float) (z - pz), far, r, g, b, -1));
        int n = choose(lights, px, py, pz);
        // Those that are nearly outdone by one that has no room fade, or they would go out at once.
        float limit = n > SLOTS ? found[chosen[SLOTS] * FIELDS + 7] : 0;
        slots = Math.min(n, SLOTS);
        for (int s = 0; s < slots; s++) {
            int f = chosen[s] * FIELDS;
            System.arraycopy(found, f, from, s * 4, 4);
            float strong = found[f + 7];
            weights[s] = Math.clamp((strong - limit) / (0.3f * strong), 0, 1) * Math.clamp(strong / FAINT, 0, 1);
            int mover = (int) found[f + 8];
            if (mover >= 0) {
                moverSlots[mover] = s;
            } else {
                places[stills * 4] = found[f] + px;
                places[stills * 4 + 1] = found[f + 1] + py;
                places[stills * 4 + 2] = found[f + 2] + pz;
                places[stills * 4 + 3] = found[f + 3];
                System.arraycopy(found, f + 4, colours, stills * 3, 3);
                stillSlots[stills++] = s;
            }
            int any = 0;
            for (int i = 0; i < figureCount; i++) {
                on[i] = sidesOf(s, i * 4);
                any |= on[i];
            }
            for (int side = 0; side < 6; side++) {
                orders[s * 6 + side] = movers.orders();
                if ((any >> side & 1) != 0) { // most sides have nobody on them
                    throwFrom(stage, life, side);
                }
                if (movers.orders() > orders[s * 6 + side]) {
                    sides[s] |= 1 << side;
                }
            }
        }
        orders[slots * 6] = movers.orders();
    }

    /** Has those drawn that are on a side of the light at hand, and nobody else: whoever carries it may stand among them. */
    private void throwFrom(Stage stage, LifeRenderer life, int side) {
        for (int i = 0; i < figureCount; ) {
            if ((on[i] >> side & 1) == 0) {
                i++;
                continue;
            }
            int from = i++;
            while (i < figureCount && (on[i] >> side & 1) != 0 && batch[i] == batch[from] && number[i] == number[from] + i - from) {
                i++;
            }
            life.order(stage.batches().get(batch[from]), number[from], i - from);
        }
    }

    /** @param first the number of the stage's first figure among the frame's movers */
    private void gatherFigures(Stage stage, int first) {
        figureCount = 0;
        for (int k = 0; k < stage.batches().size(); k++) {
            Stage.Batch b = stage.batches().get(k);
            for (int i = 0; i < b.count; i++) {
                if (throwsAny(b, i * 4)) {
                    if (batch.length == figureCount) {
                        figures = Arrays.copyOf(figures, figures.length * 2);
                        batch = Arrays.copyOf(batch, batch.length * 2);
                        number = Arrays.copyOf(number, batch.length);
                        on = new int[batch.length];
                    }
                    System.arraycopy(b.at, i * 4, figures, figureCount * 4, 4);
                    batch[figureCount] = k;
                    number[figureCount++] = first + i;
                }
            }
            first += b.count;
        }
    }

    /** Whether a figure throws shadows from lamps at all: not what is held before the eyes, nor what is far off or a mere spark. */
    static boolean throwsAny(Stage.Batch b, int i) {
        float x = b.at[i];
        float y = b.at[i + 1];
        float z = b.at[i + 2];
        return b.members[i + 3] <= 0 && b.members[i + 3] > -1.5f && b.at[i + 3] > 0.25f && x * x + y * y + z * z < SEEN * SEEN;
    }

    /** How strongly a light shines on a figure so far from it, 0 if it is their own. */
    private static float shines(float dx, float dy, float dz, float reach, float far) {
        if (dx * dx + dz * dz < OWN * OWN && Math.abs(dy) < reach) {
            return 0;
        }
        return Lights.falloff(dx * dx + dy * dy + dz * dz, far);
    }

    private void consider(float x, float y, float z, float far, float r, float g, float b, int mover) {
        near = true;
        float most = 0;
        for (int i = 0; i < figureCount * 4; i += 4) {
            float fx = figures[i];
            float fy = figures[i + 1];
            float fz = figures[i + 2];
            float light = shines(fx - x, fy - y, fz - z, figures[i + 3], far);
            if (light > 0) {
                float away = (float) Math.sqrt(fx * fx + fy * fy + fz * fz);
                most = Math.max(most, light * Math.clamp((SEEN - away) / (SEEN - WHOLE), 0, 1) / (1 + away / 12));
            }
        }
        most *= Math.max(r, Math.max(g, b));
        if (most < 0.002f) {
            return;
        }
        if (found.length < (foundCount + 1) * FIELDS) {
            found = Arrays.copyOf(found, found.length * 2);
        }
        int f = foundCount++ * FIELDS;
        found[f] = x;
        found[f + 1] = y;
        found[f + 2] = z;
        found[f + 3] = far;
        found[f + 4] = r;
        found[f + 5] = g;
        found[f + 6] = b;
        found[f + 7] = most;
        found[f + 8] = mover;
    }

    /** The strongest of those found that shine on somebody without a wall between, into {@link #chosen}: one more than there is room for, if there are so many. */
    private int choose(Lights lights, float px, float py, float pz) {
        int n = 0;
        float last = Float.MAX_VALUE;
        int lastAt = -1;
        while (n <= SLOTS) {
            int best = -1;
            for (int i = 0; i < foundCount; i++) {
                float s = found[i * FIELDS + 7];
                if ((s < last || s == last && i > lastAt) && (best < 0 || s > found[best * FIELDS + 7])) {
                    best = i;
                }
            }
            if (best < 0) {
                break;
            }
            last = found[best * FIELDS + 7];
            lastAt = best;
            if (lightsAnybody(lights, best * FIELDS, px, py, pz)) {
                chosen[n++] = best;
            }
        }
        return n;
    }

    private boolean lightsAnybody(Lights lights, int f, float px, float py, float pz) {
        double x = (double) found[f] + px;
        double y = (double) found[f + 1] + py;
        double z = (double) found[f + 2] + pz;
        for (int i = 0; i < figureCount * 4; i += 4) {
            if (shines(figures[i] - found[f], figures[i + 1] - found[f + 1], figures[i + 2] - found[f + 2], figures[i + 3], found[f + 3]) > 0
                    && lights.clear((double) figures[i] + px, (double) figures[i + 1] + py + 0.4, (double) figures[i + 2] + pz, x, y, z)) {
                return true;
            }
        }
        return false;
    }

    /** A bit for each side of the cube round a slot's light through which a figure may be seen from there; none if it isn't lit by it. */
    private int sidesOf(int slot, int figure) {
        int s = slot * 4;
        float dx = figures[figure] - from[s];
        float dy = figures[figure + 1] - from[s + 1];
        float dz = figures[figure + 2] - from[s + 2];
        float reach = figures[figure + 3];
        if (shines(dx, dy, dz, reach, from[s + 3]) <= 0) {
            return 0;
        }
        int bits = 0;
        for (int side = 0; side < 6; side++) {
            bits |= onSide(side, dx, dy, dz, reach * 1.1f + 0.2f) ? 1 << side : 0;
        }
        return bits;
    }

    /** Whether any of a ball so far from the light is on a side of its cube: 0 and 1 are +x and -x, then y, then z. */
    static boolean onSide(int side, float dx, float dy, float dz, float reach) {
        float ahead = side < 2 ? dx : side < 4 ? dy : dz;
        float a = side < 2 ? dz : dx;
        float b = side == 2 || side == 3 ? dz : dy;
        ahead = (side & 1) == 0 ? ahead : -ahead;
        float room = reach * 1.4143f;
        return ahead > -reach && Math.abs(a) - ahead < room && Math.abs(b) - ahead < room;
    }

    // ------------------------------------------------------------------ drawing

    /** Draws them all, as the other shadows are drawn: after {@link ShadowMap#begin}. */
    void draw(Movers movers) {
        if (slots == 0) {
            return;
        }
        glBindFramebuffer(GL_FRAMEBUFFER, framebuffer);
        glViewport(0, 0, FACE * 6, FACE * SLOTS);
        glClear(GL_DEPTH_BUFFER_BIT);
        shader.use();
        movers.bind();
        for (int s = 0; s < slots; s++) {
            for (int side = 0; side < 6; side++) {
                if ((sides[s] >> side & 1) == 0) {
                    continue;
                }
                glViewport(side * FACE, s * FACE, FACE, FACE);
                glUniformMatrix4fv(uLightMat, false, look(matrix, side, from, s * 4).val);
                movers.run(orders[s * 6 + side], orders[s * 6 + side + 1]);
            }
        }
        movers.unbind();
    }

    /** What maps a place from the camera to a side of the cube round a light: across it one of the axes and another, as {@code figureShade} in {@link LampTextures} has them. */
    static Matrix4 look(Matrix4 m, int side, float[] light, int at) {
        float[] v = m.val;
        Arrays.fill(v, 0);
        float far = light[at + 3];
        float sign = (side & 1) == 0 ? 1 : -1;
        int ahead = side / 2;
        int a = ahead == 0 ? 2 : 0;
        int b = ahead == 1 ? 2 : 1;
        float scale = (far + NEAR) / (far - NEAR);
        // Column by column: of row r, column c is at c * 4 + r.
        v[a * 4] = 1;
        v[12] = -light[at + a];
        v[b * 4 + 1] = 1;
        v[13] = -light[at + b];
        v[ahead * 4 + 2] = sign * scale;
        v[14] = -light[at + ahead] * sign * scale - 2 * far * NEAR / (far - NEAR);
        v[ahead * 4 + 3] = sign;
        v[15] = -light[at + ahead] * sign;
        return m;
    }

    void bind() {
        glActiveTexture(GL_TEXTURE0 + UNIT);
        glBindTexture(GL_TEXTURE_2D, texture);
        glActiveTexture(GL_TEXTURE0);
    }

    /** Lights that throw shadows this frame. */
    int count() {
        return slots;
    }

    void dispose() {
        glDeleteFramebuffers(framebuffer);
        glDeleteTextures(texture);
        shader.dispose();
    }
}
