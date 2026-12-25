package com.example.abyss.art;

import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.light.Lights;

import java.util.ArrayList;
import java.util.List;

/** What is left standing round something that burnt its way through: the cut rock glows, white at first, then red, and goes dark cube by cube. */
public final class Hot implements Going {

    private static final double LASTS = 9;
    private static final int MOST = 2600;
    private static final Dots[] HEAT = {new Dots(0x6e1c10, 0.45f), new Dots(0xc23a14, 0.8f), new Dots(0xff8a2c, 1), new Dots(0xffe2a8, 1)};

    /** Where each is, and how long it takes to go dark. */
    private final List<double[]> at = new ArrayList<>();
    private double t;

    /** Feels for what is left all round a piece of a line, about so far off it. */
    void feels(Field field, double x, double y, double z, float[] ray, double from, double to, double r) {
        double n = Math.max(1e-3, Math.hypot(ray[0], ray[2]));
        double ux = -ray[2] / n;
        double uz = ray[0] / n;
        double vx = -uz * ray[1];
        double vy = uz * ray[0] - ux * ray[2];
        double vz = ux * ray[1];
        for (double a = from; a < to && at.size() < MOST; a += 0.03) {
            int i = (int) Math.round(a / 0.03);
            double w = Sculpt.hash(i, 5, 9) * 2 * Math.PI;
            double c = Math.cos(w);
            double s = Math.sin(w);
            float[] out = {(float) (ux * c + vx * s), (float) (vy * s), (float) (uz * c + vz * s)};
            double px = x + ray[0] * a;
            double py = y + ray[1] * a;
            double pz = z + ray[2] * a;
            double far = field.free(px, py, pz, out, r + 0.5);
            if (far > r * 0.6 && far < r + 0.45) {
                at.add(new double[]{px + out[0] * far, py + out[1] * far, pz + out[2] * far, LASTS * (0.35 + 0.65 * Sculpt.hash(i, 6, 9)), t});
            }
        }
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        return t < LASTS + 1;
    }

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        for (int h = 0; h < HEAT.length; h++) {
            HEAT[h].begin(stage);
            for (double[] p : at) {
                double heat = 1 - (t - p[4]) / p[3];
                if (heat > 0 && Math.min(HEAT.length - 1, (int) (heat * heat * 5)) == h) {
                    HEAT[h].dot(p[0] - cx, p[1] - cy, p[2] - cz, 0.15f * (float) Math.min(1, heat * 4), 0);
                }
            }
            HEAT[h].end();
        }
    }

    @Override
    public void lights(Lights to) {
        float k = (float) Math.max(0, 1 - t / (LASTS * 0.7));
        for (int i = 0; i < at.size() && k > 0; i += 260) {
            double[] p = at.get(i);
            to.moving(p[0], p[1], p[2], 0.9f * k, 0.38f * k, 0.12f * k, 7, p);
        }
    }
}
