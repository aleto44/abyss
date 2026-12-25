package com.example.abyss.art;

import com.example.abyss.light.Lights;
import com.example.abyss.life.Stage;

import java.util.Random;

/** Lightning from one place to another: a crooked line of tiny bright cubes with a few twigs, there for the blink of an eye, and again. The stronger, the thicker and the more of them. */
public final class Bolt implements Going {

    private static final float LASTS = 0.3f;

    private final double[] from;
    private final double[] to;
    private final float strong;
    private final Dots dots = new Dots(0xe4f4ff, 1);
    private final long salt;
    private float t;

    /** @param strong 0 to 1 */
    public Bolt(double[] from, double[] to, float strong) {
        this.from = from;
        this.to = to;
        this.strong = strong;
        salt = Double.doubleToLongBits(from[0] * 13 + to[2] * 7);
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        return t < LASTS;
    }

    /** Whether it shines just then: twice, and shorter the second time. */
    private boolean on() {
        return t < 0.11f || t > 0.17f && t < 0.17f + 0.09f * strong + 0.02f;
    }

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        if (!on()) {
            return;
        }
        Random r = new Random(salt + (t < 0.11f ? 0 : 1));
        dots.begin(stage);
        double[] a = {from[0] - cx, from[1] - cy, from[2] - cz};
        double[] b = {to[0] - cx, to[1] - cy, to[2] - cz};
        way(r, a, b, 0.018f + 0.03f * strong, 0.2 + 0.1 * strong);
        int twigs = Math.round(1 + 4 * strong);
        double far = Math.sqrt(square(b[0] - a[0]) + square(b[1] - a[1]) + square(b[2] - a[2]));
        for (int i = 0; i < twigs; i++) {
            double k = 0.25 + 0.75 * r.nextDouble();
            double out = 0.25 + (0.3 + 0.3 * far) * strong * r.nextDouble();
            double[] c = {a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k};
            way(r, c, new double[]{c[0] + (r.nextDouble() - 0.5) * 2 * out, c[1] + (r.nextDouble() - 0.6) * 2 * out, c[2] + (r.nextDouble() - 0.5) * 2 * out}, 0.012f + 0.014f * strong, 0.12);
        }
        dots.end();
    }

    private void way(Random r, double[] a, double[] b, float size, double wild) {
        double far = Math.sqrt(square(b[0] - a[0]) + square(b[1] - a[1]) + square(b[2] - a[2]));
        int n = Math.clamp((int) Math.ceil(far / 0.22), 2, 60);
        double[] p = a;
        for (int i = 1; i <= n; i++) {
            double k = i / (double) n;
            double w = i == n ? 0 : wild * Math.min(1, far);
            double[] q = {a[0] + (b[0] - a[0]) * k + (r.nextDouble() - 0.5) * w, a[1] + (b[1] - a[1]) * k + (r.nextDouble() - 0.5) * w, a[2] + (b[2] - a[2]) * k + (r.nextDouble() - 0.5) * w};
            dots.line(p[0], p[1], p[2], q[0], q[1], q[2], size, size * 1.15);
            p = q;
        }
    }

    private static double square(double d) {
        return d * d;
    }

    @Override
    public void lights(Lights to) {
        if (on()) {
            float k = 0.5f + strong;
            to.moving(this.to[0], this.to[1], this.to[2], 0.75f * k, 0.9f * k, 1.1f * k, 6 + 12 * strong, this);
        }
    }
}
