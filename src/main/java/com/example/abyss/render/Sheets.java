package com.example.abyss.render;

import com.badlogic.gdx.graphics.Texture;

import java.util.ArrayList;
import java.util.List;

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
