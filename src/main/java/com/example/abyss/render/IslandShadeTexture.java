package com.example.abyss.render;

import com.example.abyss.world.gen.gardens.IslandShade;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;

import static org.lwjgl.opengl.GL33.*;

/**
 * The shade of the Hanging Gardens' floating islands ({@link IslandShade}) on the graphics card: one small texture for the whole
 * world, worked out once, in the background, and read by {@code islesLight} in {@link WorldShaders}.
 */
final class IslandShadeTexture {

    private final CompletableFuture<byte[]> working;
    private int texture;

    IslandShadeTexture(long seed) {
        CompletableFuture<byte[]> done = new CompletableFuture<>();
        Thread.ofPlatform().name("island-shade").daemon().priority(Thread.MIN_PRIORITY).start(() -> {
            try {
                float[] up = ShadowMap.OVERHEAD;
                done.complete(IslandShade.work(seed, up[0] / up[1], up[2] / up[1]));
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        working = done;
    }

    /** Whether it can be used, once it has been worked out: puts it on the card the first time. */
    boolean ready() {
        if (texture == 0 && working.isDone()) {
            byte[] cells = working.join();
            ByteBuffer data = MemoryUtil.memAlloc(cells.length);
            data.put(cells).flip();
            texture = glGenTextures();
            glBindTexture(GL_TEXTURE_3D, texture);
            glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
            glTexImage3D(GL_TEXTURE_3D, 0, GL_R8, IslandShade.WIDE, IslandShade.WIDE, IslandShade.HIGH, 0, GL_RED, GL_UNSIGNED_BYTE, data);
            glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
            glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_WRAP_R, GL_CLAMP_TO_EDGE);
            glBindTexture(GL_TEXTURE_3D, 0);
            MemoryUtil.memFree(data);
        }
        return texture != 0;
    }

    void bind(int unit) {
        glActiveTexture(GL_TEXTURE0 + unit);
        glBindTexture(GL_TEXTURE_3D, texture);
        glActiveTexture(GL_TEXTURE0);
    }

    void dispose() {
        if (texture != 0) {
            glDeleteTextures(texture);
        }
    }
}
