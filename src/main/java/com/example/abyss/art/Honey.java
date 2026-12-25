package com.example.abyss.art;

import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;

/** Thick Air, held up: whatever comes at whoever holds it fast goes on as if through honey. What walks up slowly doesn't notice. */
public final class Honey implements Going {

    public static final double FAR = 4.2;
    public static final float SLOW = 0.3f;
    /** What goes slower than this isn't held. */
    private static final double FAST = 2.6;

    private final User by;
    private boolean up = true;
    private double t;
    /** How thick it is just now where something is held, and which way that is: seen, and gone soon after. */
    private double held;
    private final double[] where = new double[3];

    public Honey(User by) {
        this.by = by;
    }

    public void up(boolean is) {
        up = is;
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        held = Math.max(0, held - dt * 1.6);
        return up && by.there();
    }

    @Override
    public float pace(Object who, double x, double y, double z, double fast) {
        if (!up || who == by.self() || fast < FAST) {
            return 1;
        }
        double dx = x - by.x();
        double dy = y - by.y() - 1;
        double dz = z - by.z();
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d > FAR) {
            return 1;
        }
        held = 1;
        where[0] = x;
        where[1] = y;
        where[2] = z;
        return SLOW + (1 - SLOW) * (float) Math.clamp((d - FAR + 0.8) / 0.8, 0, 1);
    }

    private static final Dots GOLD = new Dots(0xe8a83c, 0.45f);

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        if (held <= 0) {
            return;
        }
        // Threads of it are drawn out behind what it has.
        GOLD.begin(stage);
        for (int i = 0; i < 26; i++) {
            double a = Sculpt.hash(i, 1, 3) * 6.283;
            double b = Sculpt.hash(i, 2, 3) * 2 - 1;
            double r = 0.25 + 0.55 * Sculpt.hash(i, 3, 3);
            double q = Math.sqrt(1 - b * b) * r;
            GOLD.dot(where[0] + Math.cos(a) * q - cx, where[1] + b * r - 0.25 * (1 - held) - cy, where[2] + Math.sin(a) * q - cz, 0.03f * (float) held);
        }
        GOLD.end();
    }
}
