package com.example.abyss.render;

import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL45C;
import org.lwjgl.opengl.GLCapabilities;

import static org.lwjgl.opengl.GL33.*;

/**
 * Where the 3D world is drawn. With clip control (OpenGL 4.5 or ARB_clip_control, which
 * nearly every desktop driver has) the world goes into an offscreen framebuffer with a 32-bit
 * float depth buffer and reversed depth, then gets copied to the window. That keeps depth
 * precise from the near plane out to the end of distant terrain, so far-away surfaces don't
 * flicker through each other.
 * <p>
 * Without clip control it draws straight to the window with an ordinary depth buffer.
 */
public final class SceneTarget {

    private final boolean reversedZ;
    private int framebuffer;
    private int colorBuffer;
    private int depthBuffer;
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

    /** Copies the world to the window and restores the state 2D drawing expects. */
    public void end() {
        if (!reversedZ) {
            return;
        }
        GL45C.glClipControl(GL_LOWER_LEFT, GL45C.GL_NEGATIVE_ONE_TO_ONE);
        glClearDepth(1.0);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, framebuffer);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, 0);
        glBlitFramebuffer(0, 0, width, height, 0, 0, width, height, GL_COLOR_BUFFER_BIT, GL_NEAREST);
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
    }

    private void ensureSize(int w, int h) {
        if (framebuffer != 0 && w == width && h == height) {
            return;
        }
        dispose();
        width = Math.max(1, w);
        height = Math.max(1, h);
        framebuffer = glGenFramebuffers();
        colorBuffer = glGenRenderbuffers();
        depthBuffer = glGenRenderbuffers();
        glBindRenderbuffer(GL_RENDERBUFFER, colorBuffer);
        glRenderbufferStorage(GL_RENDERBUFFER, GL_RGBA8, width, height);
        glBindRenderbuffer(GL_RENDERBUFFER, depthBuffer);
        glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT32F, width, height);
        glBindRenderbuffer(GL_RENDERBUFFER, 0);
        glBindFramebuffer(GL_FRAMEBUFFER, framebuffer);
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, colorBuffer);
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, depthBuffer);
        int status = glCheckFramebufferStatus(GL_FRAMEBUFFER);
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        if (status != GL_FRAMEBUFFER_COMPLETE) {
            throw new IllegalStateException("Scene framebuffer incomplete: 0x" + Integer.toHexString(status));
        }
    }

    public void dispose() {
        if (framebuffer != 0) {
            glDeleteFramebuffers(framebuffer);
            glDeleteRenderbuffers(colorBuffer);
            glDeleteRenderbuffers(depthBuffer);
            framebuffer = 0;
        }
    }
}
