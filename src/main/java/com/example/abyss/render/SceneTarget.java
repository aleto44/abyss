package com.example.abyss.render;

import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL45C;
import org.lwjgl.opengl.GLCapabilities;

import static org.lwjgl.opengl.GL33.*;

/**
 * Where the 3D world is drawn. With clip control (OpenGL 4.5 or ARB_clip_control, which
 * nearly every desktop driver has) the world goes into an offscreen framebuffer with a 32-bit
 * float depth buffer and reversed depth. That keeps depth precise from the near plane out to
 * the end of distant terrain, so far-away surfaces don't flicker through each other. Colour is
 * 16-bit float, so light can go past white; {@link #end} turns it into the picture in the window
 * ({@link PostProcess}: bloom, tone curve, grade).
 * <p>
 * Without clip control it draws straight to the window with an ordinary depth buffer, and
 * without post-processing.
 * <p>
 * {@link #copyDepth} copies the depth so far into a texture, for the sea to see how deep the
 * water under each pixel is.
 */
public final class SceneTarget {

    private final boolean reversedZ;
    private int framebuffer;
    private int colorTexture;
    private final PostProcess post = new PostProcess();
    private int depthBuffer;
    private int depthCopy;
    private int depthCopyFramebuffer;
    private int colorCopy;
    private int colorCopyFramebuffer;
    private int width;
    private int height;

    public SceneTarget() {
        GLCapabilities caps = GL.getCapabilities();
        reversedZ = caps.glClipControl != 0L;
    }

    /** Whether depth is reversed; the camera must match. */
    public boolean isReversedZ() {
        return reversedZ;
    }

    /** Binds the target and clears it to {@code (r, g, b)} with the far depth. */
    public void begin(int w, int h, float r, float g, float b) {
        if (reversedZ) {
            ensureSize(w, h);
            glBindFramebuffer(GL_FRAMEBUFFER, framebuffer);
            GL45C.glClipControl(GL_LOWER_LEFT, GL45C.GL_ZERO_TO_ONE);
            glClearDepth(0.0);
        } else {
            glClearDepth(1.0);
        }
        glViewport(0, 0, w, h);
        glClearColor(r, g, b, 1f);
        glDepthMask(true);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
    }

    /**
     * Draws the world into the window (through {@link PostProcess}) and restores the state 2D
     * drawing expects. The window's framebuffer is bound afterwards, so the finished frame can be
     * read from it.
     */
    public void end(Atmosphere atmosphere) {
        float night = atmosphere.heavens.night;
        if (!reversedZ) {
            return;
        }
        GL45C.glClipControl(GL_LOWER_LEFT, GL45C.GL_NEGATIVE_ONE_TO_ONE);
        glClearDepth(1.0);
        post.apply(colorTexture, width, height, night);
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
    }

    public void setBloom(boolean on) {
        post.setBloom(on);
    }

    public boolean isBloom() {
        return post.isBloom();
    }

    /**
     * Copies the scene's depth so far into a texture and returns it (the target stays bound),
     * or 0 when drawing straight to the window.
     */
    public int copyDepth() {
        if (!reversedZ) {
            return 0;
        }
        glBindFramebuffer(GL_READ_FRAMEBUFFER, framebuffer);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, depthCopyFramebuffer);
        glBlitFramebuffer(0, 0, width, height, 0, 0, width, height, GL_DEPTH_BUFFER_BIT, GL_NEAREST);
        glBindFramebuffer(GL_FRAMEBUFFER, framebuffer);
        return depthCopy;
    }

    /**
     * Copies the scene's colour so far into a texture and returns it (the target stays bound),
     * or 0 when drawing straight to the window: water shows what is behind it from this.
     */
    public int copyColor() {
        if (!reversedZ) {
            return 0;
        }
        glBindFramebuffer(GL_READ_FRAMEBUFFER, framebuffer);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, colorCopyFramebuffer);
        glBlitFramebuffer(0, 0, width, height, 0, 0, width, height, GL_COLOR_BUFFER_BIT, GL_NEAREST);
        glBindFramebuffer(GL_FRAMEBUFFER, framebuffer);
        return colorCopy;
    }

    private void ensureSize(int w, int h) {
        if (framebuffer != 0 && w == width && h == height) {
            return;
        }
        release();
        width = Math.max(1, w);
        height = Math.max(1, h);
        framebuffer = glGenFramebuffers();
        colorTexture = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, colorTexture);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA16F, width, height, 0, GL_RGBA, GL_FLOAT, (java.nio.ByteBuffer) null);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glBindTexture(GL_TEXTURE_2D, 0);
        depthBuffer = glGenRenderbuffers();
        glBindRenderbuffer(GL_RENDERBUFFER, depthBuffer);
        glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT32F, width, height);
        glBindRenderbuffer(GL_RENDERBUFFER, 0);
        glBindFramebuffer(GL_FRAMEBUFFER, framebuffer);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, colorTexture, 0);
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, depthBuffer);
        int status = glCheckFramebufferStatus(GL_FRAMEBUFFER);
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        if (status != GL_FRAMEBUFFER_COMPLETE) {
            throw new IllegalStateException("Scene framebuffer incomplete: 0x" + Integer.toHexString(status));
        }

        depthCopy = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, depthCopy);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_DEPTH_COMPONENT32F, width, height, 0, GL_DEPTH_COMPONENT, GL_FLOAT, (java.nio.ByteBuffer) null);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_MODE, GL_NONE);
        glBindTexture(GL_TEXTURE_2D, 0);
        depthCopyFramebuffer = glGenFramebuffers();
        glBindFramebuffer(GL_FRAMEBUFFER, depthCopyFramebuffer);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, depthCopy, 0);
        glDrawBuffer(GL_NONE);
        glReadBuffer(GL_NONE);
        status = glCheckFramebufferStatus(GL_FRAMEBUFFER);
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        if (status != GL_FRAMEBUFFER_COMPLETE) {
            throw new IllegalStateException("Depth copy framebuffer incomplete: 0x" + Integer.toHexString(status));
        }

        colorCopy = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, colorCopy);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA16F, width, height, 0, GL_RGBA, GL_FLOAT, (java.nio.ByteBuffer) null);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glBindTexture(GL_TEXTURE_2D, 0);
        colorCopyFramebuffer = glGenFramebuffers();
        glBindFramebuffer(GL_FRAMEBUFFER, colorCopyFramebuffer);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, colorCopy, 0);
        status = glCheckFramebufferStatus(GL_FRAMEBUFFER);
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        if (status != GL_FRAMEBUFFER_COMPLETE) {
            throw new IllegalStateException("Colour copy framebuffer incomplete: 0x" + Integer.toHexString(status));
        }
    }

    public void dispose() {
        release();
        post.dispose();
    }

    private void release() {
        if (framebuffer != 0) {
            glDeleteFramebuffers(framebuffer);
            glDeleteTextures(colorTexture);
            glDeleteRenderbuffers(depthBuffer);
            glDeleteFramebuffers(depthCopyFramebuffer);
            glDeleteTextures(depthCopy);
            glDeleteFramebuffers(colorCopyFramebuffer);
            glDeleteTextures(colorCopy);
            framebuffer = 0;
        }
    }
}
