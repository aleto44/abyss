package com.example.abyss.art;

import com.example.abyss.life.Stage;

/** A handful of tiny cubes that fly off from somewhere and are gone in a moment: drops, dust, smoke from a wick. */
public final class Motes implements Going {

    private final double[] at;
    private final float[] goes;
    private final float falls;
    private final float lasts;
    private final float size;
    private final Dots dots;
    private float t;

    /**
     * @param spread how far about the place they begin, and {@code fast} how fast they fly from there, in blocks and blocks a second
     * @param falls  how they gain speed downwards; below 0 they rise
     */
    public Motes(int colour, float glows, double x, double y, double z, int many, double spread, double fast, float falls, float lasts, float size) {
        dots = new Dots(colour, glows);
        this.falls = falls;
        this.lasts = lasts;
        this.size = size;
        at = new double[many * 3];
        goes = new float[many * 3];
        for (int i = 0; i < many; i++) {
            double a = Math.random() * 2 * Math.PI;
            double up = Math.random() * 2 - 1;
            double flat = Math.sqrt(1 - up * up);
            double r = spread * Math.cbrt(Math.random());
            double v = fast * (0.4 + 0.6 * Math.random());
            at[i * 3] = x + Math.cos(a) * flat * r;
            at[i * 3 + 1] = y + up * r;
            at[i * 3 + 2] = z + Math.sin(a) * flat * r;
            goes[i * 3] = (float) (Math.cos(a) * flat * v);
            goes[i * 3 + 1] = (float) (up * v);
            goes[i * 3 + 2] = (float) (Math.sin(a) * flat * v);
        }
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        for (int i = 0; i < at.length; i += 3) {
            goes[i] *= 1 - 1.5f * dt;
            goes[i + 1] -= falls * dt;
            goes[i + 2] *= 1 - 1.5f * dt;
            for (int k = 0; k < 3; k++) {
                at[i + k] += goes[i + k] * dt;
            }
        }
        return t < lasts;
    }

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        dots.begin(stage);
        for (int i = 0; i < at.length; i += 3) {
            double left = 1 - t / (lasts * (0.6 + 0.4 * ((i * 7 % 10) / 9.0)));
            if (left > 0) {
                dots.dot(at[i] - cx, at[i + 1] - cy, at[i + 2] - cz, size * (float) Math.min(1, left * 2.5));
            }
        }
        dots.end();
    }
}
