package com.example.abyss.engine.profile;

import org.lwjgl.opengl.ARBPipelineStatisticsQuery;
import org.lwjgl.opengl.GL;

import static org.lwjgl.opengl.GL33.*;

/**
 * What each {@link Part} of a frame takes on the graphics card: the card notes the time where one part ends and the next begins, and the notes are
 * read some frames later, so that nothing waits for them.
 * <p>
 * A card that is faster than the thread feeding it stands idle in between, and that would count as part of whatever came last. With a
 * {@linkplain #ballast ballast} each frame first gives it so much else to do that all of the frame is there when it comes to it. Then the notes tell what
 * the drawing costs, whatever the processor was doing; the frames themselves take far longer. Without one only the whole frame is timed: each note makes
 * the driver hand over what it has, and thirty of them a frame cost most of a millisecond while other programs use the card.
 */
final class GpuParts {

    /** Frames that may be on their way at once. */
    private static final int RING = 8;
    /** Most parts in a frame: some come once for each cascade of the shadows. */
    private static final int MOST = 96;
    /** Side of the ballast's textures, and how long it should keep the card busy, in milliseconds. */
    private static final int BALLAST_SIZE = 2048;
    private static final double BALLAST_MS = 16;

    /** Gets a frame's times: a part's milliseconds, and how many pixels it shaded in thousands, by its number. */
    interface Sink {
        void accept(long frame, float[] ms, float[] pixels);
    }

    private final int[][] stamps = new int[RING][MOST];
    /** How many pixels each part shaded, counted only with a ballast: counting costs a little. */
    private final int[][] shaded = new int[RING][MOST];
    private final Part[][] parts = new Part[RING][MOST];
    private final int[] used = new int[RING];
    private final long[] frames = new long[RING];
    private int slot;
    private final boolean counts;
    private boolean counting;
    private final float[] ms = new float[Part.ALL.length];
    private final float[] pixels = new float[Part.ALL.length];
    private final Sink sink;

    private final boolean ballast;
    private int copies = 40;
    private int from;
    private int to;

    GpuParts(boolean ballast, Sink sink) {
        this.ballast = ballast;
        this.sink = sink;
        counts = ballast && GL.getCapabilities().GL_ARB_pipeline_statistics_query;
        for (int i = 0; i < RING; i++) {
            glGenQueries(stamps[i]);
            glGenQueries(shaded[i]);
        }
        if (ballast) {
            from = target();
            to = target();
        }
    }

    private static int target() {
        int texture = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, texture);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA16F, BALLAST_SIZE, BALLAST_SIZE, 0, GL_RGBA, GL_FLOAT, (java.nio.ByteBuffer) null);
        glBindTexture(GL_TEXTURE_2D, 0);
        int buffer = glGenFramebuffers();
        glBindFramebuffer(GL_FRAMEBUFFER, buffer);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, texture, 0);
        glClear(GL_COLOR_BUFFER_BIT);
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        return buffer;
    }

    /** A new frame, by its number: hands over those that are done. */
    void begin(long frame) {
        slot = (slot + 1) % RING;
        for (int i = 0; i < RING; i++) {
            collect((slot + i) % RING, i == 0);
        }
        frames[slot] = frame;
        used[slot] = 0;
        if (ballast) {
            mark(Part.BALLAST);
            glBindFramebuffer(GL_READ_FRAMEBUFFER, from);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER, to);
            for (int i = 0; i < copies; i++) {
                glBlitFramebuffer(0, 0, BALLAST_SIZE, BALLAST_SIZE, 0, 0, BALLAST_SIZE, BALLAST_SIZE, GL_COLOR_BUFFER_BIT, GL_NEAREST);
            }
            glBindFramebuffer(GL_FRAMEBUFFER, 0);
        }
    }

    void mark(Part part) {
        int n = used[slot];
        if (n == MOST || !ballast && n > 0 && part != Part.SWAP) {
            return;
        }
        if (counting) {
            glEndQuery(ARBPipelineStatisticsQuery.GL_FRAGMENT_SHADER_INVOCATIONS_ARB);
        }
        glQueryCounter(stamps[slot][n], GL_TIMESTAMP);
        counting = counts && part != Part.SWAP;
        if (counting) {
            glBeginQuery(ARBPipelineStatisticsQuery.GL_FRAGMENT_SHADER_INVOCATIONS_ARB, shaded[slot][n]);
        }
        parts[slot][n] = part;
        used[slot] = n + 1;
    }

    /** Reads a frame if it is done; one that must make room and isn't is lost. */
    private void collect(int i, boolean last) {
        int n = used[i];
        if (n == 0) {
            return;
        }
        if (glGetQueryObjecti(stamps[i][n - 1], GL_QUERY_RESULT_AVAILABLE) != GL_TRUE) {
            if (last) {
                used[i] = 0;
            }
            return;
        }
        java.util.Arrays.fill(ms, 0);
        java.util.Arrays.fill(pixels, 0);
        long start = glGetQueryObjecti64(stamps[i][0], GL_QUERY_RESULT);
        for (int k = 0; k < n - 1; k++) {
            long end = glGetQueryObjecti64(stamps[i][k + 1], GL_QUERY_RESULT);
            int p = parts[i][k].ordinal();
            ms[p] += (end - start) / 1e6f;
            if (counts && parts[i][k] != Part.SWAP) {
                pixels[p] += glGetQueryObjecti64(shaded[i][k], GL_QUERY_RESULT) / 1e3f;
            }
            start = end;
        }
        used[i] = 0;
        if (ballast) {
            double each = ms[Part.BALLAST.ordinal()] / copies;
            copies = (int) Math.clamp(0.8 * copies + 0.2 * BALLAST_MS / Math.max(1e-3, each), 4, 2000);
        }
        sink.accept(frames[i], ms, pixels);
    }
}
