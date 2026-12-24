package com.example.abyss.render;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.GLOnlyTextureData;
import org.lwjgl.opengl.GL;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

import static org.lwjgl.opengl.GL33.*;
import static org.lwjgl.opengl.GL42.glTexStorage2D;

/**
 * Pictures on pieces of paper in the world, lit like all else there ({@link SheetRenderer}): the pages of an open book, a notice on a wall. They are put here anew for every
 * frame, those that lie on others after them.
 */
public final class Sheets {

    /** Numbers to a corner: where it is from the camera, which way the paper looks there, where in the picture, and its colour. */
    static final int CORNER = 12;

    record Sheet(Texture picture, int from, int to, float least, float most, float open) {
    }

    final List<Sheet> sheets = new ArrayList<>();
    float[] corners = new float[CORNER * 6 * 64];
    int count;
    /** How bright the next ones are at the least, and at the most: paper is there to be read, in the dark and in the sun. */
    private float least;
    private float most = 1;
    /** How open the sky is there, as for figures. */
    private float open = 1;

    /**
     * A painted picture as a texture, with the smaller ones of it for further off. As {@code new Texture(picture, true)}, but with room for all of them from the start: without, the driver
     * takes 8 ms to make those of three million pixels, and next to nothing with it.
     */
    public static Texture texture(Pixmap picture) {
        int width = picture.getWidth();
        int height = picture.getHeight();
        return new Texture(new GLOnlyTextureData(width, height, 0, GL_RGBA8, GL_RGBA, GL_UNSIGNED_BYTE) {
            @Override
            public void consumeCustomData(int target) {
                int sizes = 32 - Integer.numberOfLeadingZeros(Math.max(width, height));
                if (GL.getCapabilities().glTexStorage2D != 0) {
                    glTexStorage2D(target, sizes, GL_RGBA8, width, height);
                } else {
                    for (int i = 0; i < sizes; i++) {
                        glTexImage2D(target, i, GL_RGBA8, Math.max(1, width >> i), Math.max(1, height >> i), 0, GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
                    }
                }
                glTexSubImage2D(target, 0, 0, 0, width, height, GL_RGBA, GL_UNSIGNED_BYTE, picture.getPixels());
                glGenerateMipmap(target);
            }
        });
    }

    public void clear() {
        sheets.clear();
        count = 0;
    }

    /** For the sheets from now on. */
    public void light(float least, float most, float open) {
        this.least = least;
        this.most = most;
        this.open = open;
    }

    /** Begins a sheet: corners follow, three to a triangle. */
    public void sheet(Texture picture) {
        end();
        sheets.add(new Sheet(picture, count, count, least, most, open));
    }

    private void end() {
        if (!sheets.isEmpty()) {
            Sheet s = sheets.removeLast();
            sheets.add(new Sheet(s.picture, s.from, count, s.least, s.most, s.open));
        }
    }

    public void corner(float x, float y, float z, float nx, float ny, float nz, float u, float v, float r, float g, float b, float a) {
        int o = count++ * CORNER;
        if (o + CORNER > corners.length) {
            corners = java.util.Arrays.copyOf(corners, corners.length * 2);
        }
        corners[o] = x;
        corners[o + 1] = y;
        corners[o + 2] = z;
        corners[o + 3] = nx;
        corners[o + 4] = ny;
        corners[o + 5] = nz;
        corners[o + 6] = u;
        corners[o + 7] = v;
        corners[o + 8] = r;
        corners[o + 9] = g;
        corners[o + 10] = b;
        corners[o + 11] = a;
    }

    List<Sheet> all() {
        end();
        return sheets;
    }
}
