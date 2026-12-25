package com.example.abyss.art;

import com.example.abyss.life.Stage;

/** Rain out of somebody's own cloud: it gathers over their head, and as long as they want it to it rains on them and on whoever stands close by. */
public final class Rain implements Going {

    /** How far round them it falls. */
    public static final double WIDE = 1.5;
    private static final double OVER = 2.75;
    private static final double GATHERS = 0.45;
    private static final double FALLS = 8.5;
    private static final int EACH_SECOND = 210;
    private static final int PUFFS = 150;
    private static final Dots DROPS = new Dots(0x5fa9d6, 0.3f);
    private static final Dots SPLASHES = new Dots(0xcfe8f4, 0.3f);
    private static final Dots CLOUD = new Dots(0x9aa8b2, 0.12f);
    private static final Dots BELLY = new Dots(0x6b7a87, 0.05f);

    private final Field field;
    private final User whose;
    /** For each drop on its way: where it falls, how far down it is by now, where the ground is, and how long ago it got there. */
    private final double[][] drops = new double[240][5];
    private double due;
    private int next;
    private double gathered;
    private boolean wanted = true;
    private double x;
    private double y;
    private double z;

    public Rain(Field field, User whose) {
        this.field = field;
        this.whose = whose;
        x = whose.x();
        y = whose.y();
        z = whose.z();
        for (double[] d : drops) {
            d[4] = 9;
        }
    }

    /** They have enough of it: what is on its way still comes down. */
    public void stops() {
        wanted = false;
    }

    /** Whether it rains by now. */
    public boolean pours() {
        return wanted && gathered >= 1;
    }

    @Override
    public boolean tick(float dt) {
        if (!whose.there()) {
            wanted = false;
        }
        gathered = Math.clamp(gathered + (wanted ? dt : -dt * 0.6) / GATHERS, 0, 1);
        // The cloud comes after them, and isn't quite as quick as they are.
        double k = 1 - Math.exp(-9 * dt);
        x += (whose.x() - x) * k;
        y += (whose.y() - y) * k;
        z += (whose.z() - z) * k;
        boolean falling = false;
        for (double[] d : drops) {
            if (d[4] < 0) {
                falling = true;
                d[1] -= FALLS * dt;
                if (d[1] <= d[3]) {
                    d[1] = d[3];
                    d[4] = 0;
                }
            } else {
                d[4] += dt;
            }
        }
        if (pours()) {
            for (due += dt * EACH_SECOND; due >= 1; due--) {
                falls(drops[next++ % drops.length]);
            }
        }
        return wanted || gathered > 0 || falling;
    }

    private void falls(double[] d) {
        double a = Math.random() * 2 * Math.PI;
        double r = WIDE * Math.sqrt(Math.random());
        double from = y + OVER - 0.1 - 0.2 * Math.random();
        d[0] = x + Math.cos(a) * r;
        d[1] = from;
        d[2] = z + Math.sin(a) * r;
        d[3] = from - field.free(d[0], from, d[2], new float[]{0, -1, 0}, 14);
        if (Math.hypot(d[0] - whose.x(), d[2] - whose.z()) < 0.28) {
            d[3] = Math.max(d[3], whose.y() + whose.eyes() + 0.2 - 0.9 * Math.random()); // on their head and shoulders
        }
        d[4] = -1;
    }

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        float g = (float) (gathered * gathered * (3 - 2 * gathered));
        CLOUD.begin(stage);
        BELLY.begin(stage);
        for (int i = 0; i < PUFFS; i++) {
            float a = i * 2.399963f + (float) time * 0.12f;
            float r = (float) Math.sqrt((i + 0.5) / PUFFS);
            float up = com.example.abyss.life.Sculpt.hash(i, 6, 41);
            double tall = 0.5 * Math.sqrt(1 - r * r * 0.9);
            double out = r * (WIDE - 0.1) * (0.35 + 0.65 * g);
            (up < 0.4f ? BELLY : CLOUD).dot(x + Math.cos(a) * out - cx, y + OVER - 0.9 * (1 - g) + (up - 0.2) * tall + 0.03 * Math.sin(time * 1.3 + i) - cy, z + Math.sin(a) * out - cz,
                    g * (0.1f + 0.12f * com.example.abyss.life.Sculpt.hash(i, 7, 41)), a);
        }
        CLOUD.end();
        BELLY.end();
        DROPS.begin(stage);
        for (double[] d : drops) {
            if (d[4] < 0) {
                for (int k = 0; k < 4; k++) { // drawn long, as it falls
                    DROPS.dot(d[0] - cx, d[1] + k * 0.055 - cy, d[2] - cz, 0.042f - 0.007f * k, 0);
                }
            }
        }
        DROPS.end();
        SPLASHES.begin(stage);
        for (int i = 0; i < drops.length; i++) {
            double[] d = drops[i];
            if (d[4] >= 0 && d[4] < 0.22) {
                for (int k = 0; k < 3; k++) {
                    double a = i * 1.7 + k * 2.09;
                    double out = d[4] * 0.75;
                    SPLASHES.dot(d[0] + Math.cos(a) * out - cx, d[3] + 0.02 + d[4] * 1.2 - 5.5 * d[4] * d[4] - cy, d[2] + Math.sin(a) * out - cz, 0.03f * (float) (1 - d[4] / 0.3));
                }
            }
        }
        SPLASHES.end();
    }

    @Override
    public void moved() {
        x = whose.x();
        y = whose.y();
        z = whose.z();
    }
}
