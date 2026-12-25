package com.example.abyss.play;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;

/**
 * The one ring on the screen for everything a button is held for, whatever tool it is: small squares round the middle that light up one after the other, from the
 * top and round to the right. What is held long enough has them all lit, and they shine for a moment; whatever it is happens when it is let go, or by itself.
 * It is only there while something is held, and round where they aim, so it is also all there is of a crosshair.
 */
final class Ring {

    private static final int SQUARES = 28;
    /** How long it is held before it shows at all, in seconds: a tap has no ring. */
    private static final float WAITS = 0.1f;

    private float shows;
    private float full;
    private float last;
    private float mark = -1;
    private double shone = -9;
    private double t;

    /**
     * @param how what {@link #of} says, or null
     * @param dt  seconds since the last frame, 0 for a picture: then it is there at once
     */
    void draw(ShapeRenderer shapes, int width, int height, float[] how, float dt) {
        t += dt;
        if (how != null) {
            if (how[0] >= 1 && last < 1) {
                shone = t;
            }
            last = full = how[0];
            mark = how[1];
            shows = dt == 0 ? 1 : Math.min(1, shows + dt * 9);
        } else {
            last = 0;
            shows = dt == 0 ? 0 : Math.max(0, shows - dt * 6);
        }
        if (shows <= 0) {
            return;
        }
        float cx = width / 2f;
        float cy = height / 2f;
        float r = height * 0.027f;
        float s = Math.max(2, Math.round(height * 0.0042f));
        float shine = (float) Math.max(0, 1 - (t - shone) * 3.2);
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < SQUARES; i++) {
                float a = MathUtils.PI2 * i / SQUARES;
                boolean marks = mark > 0 && i == Math.round(mark * SQUARES) % SQUARES;
                float out = r + (marks ? s * 1.1f : 0) + shine * s * 0.8f;
                float x = Math.round(cx + MathUtils.sin(a) * out);
                float y = Math.round(cy + MathUtils.cos(a) * out);
                boolean lit = full * SQUARES > i + 0.5f || full >= 1;
                float big = marks ? s * 1.9f : lit ? s * (1.15f + 0.35f * shine) : s;
                if (pass == 0) {
                    shapes.setColor(0.04f, 0.03f, 0.05f, 0.4f * shows);
                    shapes.rect(x - big / 2 - 1, y - big / 2 - 1, big + 2, big + 2);
                } else if (lit) {
                    float w = full >= 1 ? 0.55f + 0.45f * shine : 0;
                    shapes.setColor(0.96f, 0.8f + 0.17f * w, 0.5f + 0.42f * w, 0.95f * shows);
                    shapes.rect(x - big / 2, y - big / 2, big, big);
                } else {
                    shapes.setColor(0.75f, 0.74f, 0.78f, (marks ? 0.6f : 0.26f) * shows);
                    shapes.rect(x - big / 2, y - big / 2, big, big);
                }
            }
        }
    }

    /** What they hold a button for just now: how full, 0 to 1, and where in between something happens as well, or -1; null for nothing. */
    static float[] of(Play play) {
        if (play.putting > 0.15f) {
            return new float[]{Math.min(1, play.putting / Play.PUT_ON), -1};
        }
        float[] grown = play.grown.ring();
        if (grown != null) {
            return grown;
        }
        float[] own = play.arts.ring();
        if (own != null) {
            return own[0] <= 0 ? null : own;
        }
        if (play.aiming.draw() > 0.02f) {
            return new float[]{play.aiming.draw(), -1};
        }
        com.example.abyss.life.Swing s = play.blade.swing();
        if (s.holds() && s.waited() > WAITS) {
            return new float[]{s.raised(), -1};
        }
        return null;
    }
}
