package com.example.abyss.art;

import com.example.abyss.build.Stair;
import com.example.abyss.build.Work;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Puppet;
import com.example.abyss.life.Relics;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Things;

/**
 * A Folding Stair on its way out: it flies from the hands that threw it, and then what is still folded of it goes over and over along the way, end over end, and leaves a
 * step behind each time. Only something to see: the steps themselves are {@link Stair}'s.
 */
public final class Unfolds implements Going {

    /** Seconds it flies until its first step is down. */
    public static final float FLIES = 0.09f;
    /** How thick one is that is folded on the others, in blocks, and how many of them are seen at most. */
    private static final float THICK = 0.075f;
    private static final int SEEN = 9;

    private final Work w;
    private final double[] from;
    private int out;
    private double t;
    /** Seconds since the last step was laid down; and since it was the last one. */
    private double since;
    private double over;

    public Unfolds(User by, Work w) {
        this.w = w;
        double[] looks = {by.looks()[0], by.looks()[2]};
        double level = Math.max(1e-3, Math.hypot(looks[0], looks[1]));
        // Out before them, where both arms have it by then.
        from = new double[]{by.x() + looks[0] / level * 0.65, by.y() + by.eyes() * 0.85, by.z() + looks[1] / level * 0.65};
        out = Stair.out(w);
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        since += dt;
        if (Stair.out(w) != out) {
            out = Stair.out(w);
            since = 0;
        }
        over = since > 0.3 ? over + dt : 0;
        return out < Stair.STEPS && over < 0.2;
    }

    private final Affine[] one = {new Affine()};

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        int left = Math.min(SEEN, Stair.STEPS - out);
        double fly = Math.min(1, t / FLIES);
        double[] a = Stair.at(w, out - 1);
        double[] b = Stair.at(w, Math.min(out, Stair.STEPS - 1));
        double q = fly < 1 ? 0 : Math.min(1, since / Stair.UNFOLDS);
        double c = Math.cos(w.yaw);
        double s = Math.sin(w.yaw);
        // Over the edge the last one lies with against the next: from on top of the one to where the other will be.
        double hx = (a[0] + b[0]) / 2;
        double hy = Math.max(a[1], b[1]) + 0.05;
        double hz = (a[2] + b[2]) / 2;
        double half = Math.hypot(b[0] - a[0], b[2] - a[2]) / 2;
        double round = q * Math.PI;
        double drop = b[1] - a[1];
        Things.Thing step = Relics.part(Relics.Part.STEP);
        float[] p = step.figure().pivot(0);
        double shrinks = Math.max(0, 1 - over / 0.2);
        for (int i = 0; i < left; i++) {
            // How far out from the hinge, and over it, before it is turned.
            double up = (i + 0.5) * THICK;
            double on = -half * Math.cos(round) + up * Math.sin(round);
            double high = half * Math.sin(round) + up * Math.cos(round) * (q < 0.5 ? 1 : -0.2) + drop * Math.max(0, q - 0.5);
            double x = hx + c * on;
            double y = hy + high;
            double z = hz + s * on;
            float turned = (float) -round;
            if (fly < 1) {
                // From the hands, turning as it goes.
                double k = fly;
                x = from[0] + (x - from[0]) * k;
                y = from[1] + (y - from[1]) * k + 0.5 * k * (1 - k);
                z = from[2] + (z - from[2]) * k;
                turned += (float) ((1 - k) * 2.4);
            }
            float vx = (float) (x - cx);
            float vy = (float) (y - cy);
            float vz = (float) (z - cz);
            one[0].stand(vx, vy, vz, w.yaw, (float) (Puppet.UNIT * (0.8 + 0.2 * fly) * shrinks)).pitch(turned).move(-p[0], -p[1], -p[2]);
            stage.add(step.figure(), step.figure().colours(), 0, one, 1, vx, vy, vz, 1.2f);
        }
    }
}
