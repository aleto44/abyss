package com.example.abyss.art;

import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;

/** Loose tiny cubes, all of one colour, many at a time: what a line, a glow or a wind is made of. */
public final class Dots {

    private static final int MANY = 32;
    private static final float C = com.example.abyss.life.Puppet.CUBE;
    private static Figure cubes;

    private final Affine[] at = new Affine[MANY];
    private final int[] colour;
    private Stage stage;
    private int n;
    private float x0, y0, z0, x1, y1, z1;

    /** @param glow how much they shine by themselves, 0 to 1 */
    public Dots(int rgb, float glow) {
        colour = new int[]{Sculpt.glow(rgb, glow)};
        for (int i = 0; i < MANY; i++) {
            at[i] = new Affine();
        }
    }

    private static synchronized Figure cubes() {
        if (cubes == null) {
            Sculpt s = new Sculpt();
            for (int i = 0; i < MANY; i++) {
                s.joint(C / 2, C / 2, C / 2);
                s.put(Sculpt.box(0, 0, 0, C, C, C), Sculpt.glow(0xffffff, 1));
            }
            cubes = s.finish(C);
        }
        return cubes;
    }

    public Dots begin(Stage to) {
        stage = to;
        n = 0;
        x0 = y0 = z0 = Float.MAX_VALUE;
        x1 = y1 = z1 = -Float.MAX_VALUE;
        return this;
    }

    /** One, as big as {@code size} blocks, seen from the camera, turned a little so that no two lie alike. */
    public void dot(double x, double y, double z, float size) {
        dot(x, y, z, size, (float) (x * 7 + z * 3));
    }

    public void dot(double x, double y, double z, float size, float yaw) {
        if (size <= 0.002f) {
            return;
        }
        if (n == MANY) {
            flush();
        }
        at[n++].stand((float) x, (float) y, (float) z, yaw, size / C);
        x0 = Math.min(x0, (float) x);
        y0 = Math.min(y0, (float) y);
        z0 = Math.min(z0, (float) z);
        x1 = Math.max(x1, (float) x);
        y1 = Math.max(y1, (float) y);
        z1 = Math.max(z1, (float) z);
    }

    /** A line of them, so far from one to the next. */
    public void line(double ax, double ay, double az, double bx, double by, double bz, float size, double every) {
        double d = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        int many = Math.max(1, (int) Math.ceil(d / every));
        for (int i = 0; i <= many; i++) {
            double k = i / (double) many;
            dot(ax + (bx - ax) * k, ay + (by - ay) * k, az + (bz - az) * k, size, 0);
        }
    }

    public void end() {
        flush();
        stage = null;
    }

    private void flush() {
        if (n == 0) {
            return;
        }
        for (int i = n; i < MANY; i++) {
            at[i].hide();
        }
        float x = (x0 + x1) / 2;
        float y = (y0 + y1) / 2;
        float z = (z0 + z1) / 2;
        float r = (float) Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0)) / 2 + 0.3f;
        stage.add(cubes(), colour, 0, at, 1, x, y, z, r);
        n = 0;
        x0 = y0 = z0 = Float.MAX_VALUE;
        x1 = y1 = z1 = -Float.MAX_VALUE;
    }
}
