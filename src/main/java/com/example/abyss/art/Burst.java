package com.example.abyss.art;

import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;

/** All the blows The Grudge has kept, leaving it at once: glowing bits of iron fly off the way it was pushed, and a wave of dust runs along the ground before it. */
public final class Burst implements Going {

    private static final double LASTS = 0.9;
    private static final Dots HOT = new Dots(0xffb04a, 1);
    private static final Dots WHITE = new Dots(0xfff1cf, 1);
    private static final Dots ASH = new Dots(0x57504a, 0.1f);
    private static final Dots DUST = new Dots(0xa89a84, 0.04f);

    private final double[][] bits;
    private final double[][] dust;
    private double t;

    /** @param many how many blows it had kept */
    public Burst(Field field, double x, double y, double z, float[] ray, int many) {
        double yaw = Math.atan2(ray[2], ray[0]);
        bits = new double[24 + 18 * many][];
        for (int i = 0; i < bits.length; i++) {
            double a = yaw + (Sculpt.hash(i, 1, 57) + Sculpt.hash(i, 2, 57) - 1) * 0.9;
            double up = ray[1] + (Sculpt.hash(i, 3, 57) - 0.4) * 0.9;
            double fast = (5 + 1.1 * many) * (0.35 + 0.9 * Sculpt.hash(i, 4, 57));
            bits[i] = new double[]{x, y + (Sculpt.hash(i, 5, 57) - 0.5) * 0.5, z, Math.cos(a) * fast, up * fast * 0.7, Math.sin(a) * fast, 0.4 + 0.6 * Sculpt.hash(i, 6, 57)};
        }
        double under = y - field.free(x, y, z, new float[]{0, -1, 0}, 3);
        dust = new double[60 + 26 * many][];
        double reach = 1.6 + 0.3 * many;
        for (int i = 0; i < dust.length; i++) {
            double a = yaw + (Sculpt.hash(i, 1, 58) - 0.5) * 1.7;
            double from = 0.2 + 0.5 * Sculpt.hash(i, 2, 58);
            double to = from + reach * Math.sqrt(Sculpt.hash(i, 3, 58));
            double ex = x + Math.cos(a) * to;
            double ez = z + Math.sin(a) * to;
            dust[i] = new double[]{x + Math.cos(a) * from, under, z + Math.sin(a) * from, ex, under + 1.2 - field.free(ex, under + 1.2, ez, new float[]{0, -1, 0}, 3), ez, Sculpt.hash(i, 4, 58)};
        }
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        return t < LASTS;
    }

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        HOT.begin(stage);
        WHITE.begin(stage);
        ASH.begin(stage);
        DUST.begin(stage);
        for (int i = 0; i < bits.length; i++) {
            double[] b = bits[i];
            double u = t / (LASTS * b[6]);
            if (u >= 1) {
                continue;
            }
            double on = (1 - Math.exp(-5 * t)) / 5; // the air stops what is so small
            float size = (float) ((0.03 + 0.05 * Sculpt.hash(i, 7, 57)) * Math.min(1, (1 - u) * 2.5));
            (u < 0.16 ? WHITE : u < 0.62 ? HOT : ASH).dot(b[0] + b[3] * on - cx, b[1] + b[4] * on - 3.5 * t * t - cy, b[2] + b[5] * on - cz, size, (float) (i + t * 11));
        }
        for (int i = 0; i < dust.length; i++) {
            double[] d = dust[i];
            double u = t / (LASTS * (0.45 + 0.5 * d[6]));
            if (u >= 1) {
                continue;
            }
            double on = 1 - (1 - u) * (1 - u) * (1 - u);
            float size = (float) ((0.03 + 0.06 * Sculpt.hash(i, 5, 58)) * Math.min(1, (1 - u) * 3));
            DUST.dot(d[0] + (d[3] - d[0]) * on - cx, d[1] + (d[4] - d[1]) * on + 2.2 * u * (1 - u) * d[6] - cy, d[2] + (d[5] - d[2]) * on - cz, size, (float) (i + t * 7));
        }
        HOT.end();
        WHITE.end();
        ASH.end();
        DUST.end();
    }
}
