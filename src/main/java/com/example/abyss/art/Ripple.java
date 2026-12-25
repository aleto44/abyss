package com.example.abyss.art;

import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;

/** What is loose on the ground is thrown up in a ring that runs outward from where something heavy came down, and falls back. */
public final class Ripple implements Going {

    private static final double LASTS = 0.75;
    private static final int GRAINS = 420;
    private static final Dots DUST = new Dots(0x9b8d78, 0.04f);
    private static final Dots PALE = new Dots(0xc9bda6, 0.04f);

    private final double[][] at = new double[GRAINS][];
    private double t;

    public Ripple(Field field, double x, double y, double z, double r) {
        for (int i = 0; i < GRAINS; i++) {
            double a = Sculpt.hash(i, 1, 81) * 6.283;
            double from = r * (0.75 + 0.3 * Sculpt.hash(i, 2, 81));
            double to = r + (1.2 + 2.2 * r) * Math.sqrt(Sculpt.hash(i, 3, 81));
            double fx = x + Math.cos(a) * to;
            double fz = z + Math.sin(a) * to;
            double under = field.free(fx, y + 1.2, fz, new float[]{0, -1, 0}, 3);
            at[i] = new double[]{x + Math.cos(a) * from, y, z + Math.sin(a) * from, fx, y + 1.2 - under, fz, 0.25 + 0.75 * Sculpt.hash(i, 4, 81), (to - r) / (1.2 + 2.2 * r)};
        }
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        return t < LASTS + 0.5;
    }

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        DUST.begin(stage);
        PALE.begin(stage);
        for (int i = 0; i < GRAINS; i++) {
            double[] g = at[i];
            double u = t / (LASTS * (0.5 + 0.7 * g[7]));
            if (u >= 1) {
                continue;
            }
            double on = 1 - (1 - u) * (1 - u) * (1 - u); // off like a shot, and slower and slower
            double high = 4 * u * (1 - u) * 0.75 * g[6];
            float size = (float) ((0.035 + 0.075 * Sculpt.hash(i, 5, 81)) * Math.min(1, (1 - u) * 3));
            (i % 3 == 0 ? PALE : DUST).dot(g[0] + (g[3] - g[0]) * on - cx, g[1] + (g[4] - g[1]) * on + high - cy, g[2] + (g[5] - g[2]) * on - cz, size, (float) (i + t * 9 * g[6]));
        }
        DUST.end();
        PALE.end();
    }
}
