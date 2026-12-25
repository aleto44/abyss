package com.example.abyss.art;

import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;

/** A blow a Patient Hammer had kept lands at last: the small light it left there goes out all at once, along the way the blow went. */
public final class Lands implements Going {

    private static final double LASTS = 0.5;
    private static final Dots WHITE = new Dots(0xfff2d4, 1);
    private static final Dots HOT = new Dots(0xffb457, 1);
    private static final Dots ASH = new Dots(0x6b6055, 0.1f);

    private final double x;
    private final double y;
    private final double z;
    private final float[] way;
    private final int many;
    private double t;

    /** @param way which way the blow went, one long */
    public Lands(double x, double y, double z, float[] way, boolean heavy) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.way = way.clone();
        many = heavy ? 46 : 30;
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        return t < LASTS;
    }

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        WHITE.begin(stage);
        HOT.begin(stage);
        ASH.begin(stage);
        double on = 0.02 + (1 - Math.exp(-7 * t)) / 7; // never all of them in one place
        for (int i = 0; i < many; i++) {
            double u = t / (LASTS * (0.45 + 0.55 * Sculpt.hash(i, 1, 63)));
            if (u >= 1) {
                continue;
            }
            double a = Sculpt.hash(i, 2, 63) * 6.283;
            double up = Sculpt.hash(i, 3, 63) * 2 - 1;
            double flat = Math.sqrt(1 - up * up);
            double fast = 2.5 + 4 * Sculpt.hash(i, 4, 63);
            double after = 5 * Sculpt.hash(i, 5, 63);
            float size = (float) ((0.022 + 0.04 * Sculpt.hash(i, 6, 63)) * Math.min(1, (1 - u) * 2.5));
            (u < 0.2 ? WHITE : u < 0.65 ? HOT : ASH).dot(x + (Math.cos(a) * flat * fast + way[0] * after) * on - cx, y + (up * fast + way[1] * after) * on - 3 * t * t - cy,
                    z + (Math.sin(a) * flat * fast + way[2] * after) * on - cz, size, (float) (i + t * 12));
        }
        WHITE.end();
        HOT.end();
        ASH.end();
    }
}
