package com.example.abyss.art;

import com.example.abyss.life.Affine;
import com.example.abyss.life.Puppet;
import com.example.abyss.life.Relics;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Things;

/** The steps of a Folding Stair on their way back into the hand that pulled it, the farthest last: only something to see. */
public final class Folds implements Going {

    private static final double FLIES = 0.22;
    private static final double EACH = 0.022;

    private final User by;
    /** Where each step was: its place and the way it lay, the nearest to the hand first. */
    private final double[][] steps;
    private final float yaw;
    private double t;

    public Folds(User by, double[][] steps, float yaw) {
        this.by = by;
        this.steps = steps;
        this.yaw = yaw;
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        return t < FLIES + EACH * steps.length;
    }

    private static final ThreadLocal<Affine[]> ONE = ThreadLocal.withInitial(() -> new Affine[]{new Affine()});

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        Things.Thing step = Relics.part(Relics.Part.STEP);
        Affine[] one = ONE.get();
        double[] hand = by.hand();
        for (int i = 0; i < steps.length; i++) {
            double k = Math.clamp((t - EACH * i) / FLIES, 0, 1);
            if (k >= 1) {
                continue;
            }
            k *= k;
            float x = (float) (steps[i][0] + (hand[0] - steps[i][0]) * k - cx);
            float y = (float) (steps[i][1] + (hand[1] - steps[i][1]) * k - cy);
            float z = (float) (steps[i][2] + (hand[2] - steps[i][2]) * k - cz);
            float[] p = step.figure().pivot(0);
            one[0].stand(x, y, z, yaw, Puppet.UNIT * (float) (1 - 0.8 * k)).pitch((float) k * 4).move(-p[0], -p[1], -p[2]);
            stage.add(step.figure(), step.figure().colours(), 0, one, 1, x, y, z, 1);
        }
    }
}
