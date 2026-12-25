package com.example.abyss.art;

import com.example.abyss.life.Flames;
import com.example.abyss.life.Stage;
import com.example.abyss.light.Lights;

/** A Slow Candle that burns: in its light everything but whoever lit it takes four times as long. */
public final class SlowLight implements Going {

    public static final double FAR = 8;
    public static final float SLOW = 0.25f;

    /** Where it stands or is held. */
    public interface Where {
        /** Puts its flame's place there; false once it is out. */
        boolean at(double[] flame);
    }

    private final Field field;
    private final Object whose;
    private final Where where;
    private final double[] at = new double[3];
    private boolean lit = true;
    /** How far it has spread since it was lit, 0 to 1. */
    private double spread;
    /** The skin of its globe, for whoever wants to know how far it reaches: for each cube of it the way there, and how well it shows, 0 where a wall is. */
    private static final int SKIN = 620;
    private static final double[][] WAYS = ways();
    private final float[] shows = new float[SKIN];
    /** Where that skin meets the ground, all round: how far down it is there, as an angle, or NaN; and how well that shows. */
    private static final int ROUND = 200;
    private final double[] meets = new double[ROUND];
    private final float[] ring = new float[ROUND];
    private int looked;

    public SlowLight(Field field, Object whose, Where where) {
        this.field = field;
        this.whose = whose;
        this.where = where;
        lit = where.at(at);
        for (int i = 0; i < SKIN; i++) {
            look(i, i % ROUND);
        }
    }

    @Override
    public boolean tick(float dt) {
        lit = where.at(at);
        spread = Math.min(1, spread + dt / 0.5);
        for (int k = 0; k < 30; k++, looked++) { // a little of it at a time
            look(looked % SKIN, looked % ROUND);
        }
        return lit;
    }

    @Override
    public float pace(Object who, double x, double y, double z, double fast) {
        if (!lit || who == whose) {
            return 1;
        }
        double dx = x - at[0];
        double dy = y - at[1];
        double dz = z - at[2];
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d > FAR || d > 0.6 && field.free(at[0], at[1], at[2], new float[]{(float) (dx / d), (float) (dy / d), (float) (dz / d)}, d) < d - 0.7) {
            return 1; // its light doesn't get there
        }
        return SLOW + (1 - SLOW) * (float) Math.clamp((d - FAR + 1.5) / 1.5, 0, 1);
    }

    private static double[][] ways() {
        double[][] to = new double[SKIN][];
        for (int i = 0; i < SKIN; i++) {
            double up = 1 - 2 * (i + 0.5) / SKIN;
            double flat = Math.sqrt(1 - up * up);
            double a = i * 2.399963;
            to[i] = new double[]{Math.cos(a) * flat, up, Math.sin(a) * flat};
        }
        return to;
    }

    /** Whether it reaches as far as it can that way: not through a wall. */
    private boolean open(double x, double y, double z) {
        return field.free(at[0], at[1], at[2], new float[]{(float) x, (float) y, (float) z}, FAR) >= FAR - 0.05;
    }

    private void look(int skin, int round) {
        double[] w = WAYS[skin];
        shows[skin] += ((open(w[0], w[1], w[2]) ? 1 : 0) - shows[skin]) * 0.6f;
        // Down along the skin on that side, until there is ground.
        double a = round * 2 * Math.PI / ROUND;
        double was = 0.5;
        for (double down = 0.4; down > -1.5; down -= 0.1) {
            if (solid(a, down)) {
                double lo = down;
                double hi = was;
                for (int k = 0; k < 6; k++) {
                    double m = (lo + hi) / 2;
                    if (solid(a, m)) {
                        lo = m;
                    } else {
                        hi = m;
                    }
                }
                boolean free = down < 0.35 && open(Math.cos(a) * Math.cos(hi + 0.03), Math.sin(hi + 0.03), Math.sin(a) * Math.cos(hi + 0.03));
                meets[round] = hi;
                ring[round] += ((free ? 1 : 0) - ring[round]) * 0.6f;
                return;
            }
            was = down;
        }
        ring[round] *= 0.4f;
    }

    private boolean solid(double a, double up) {
        double x = at[0] + Math.cos(a) * Math.cos(up) * FAR;
        double y = at[1] + Math.sin(up) * FAR;
        double z = at[2] + Math.sin(a) * Math.cos(up) * FAR;
        return com.example.abyss.entity.Body.overlapsSolid(field.world(), x - 0.01, y - 0.01, z - 0.01, x + 0.01, y + 0.01, z + 0.01);
    }

    private static final Dots RING = new Dots(0xff8f2a, 1);
    private static final Dots GLOBE = new Dots(0xffb45a, 0.9f);
    private static final Dots MOTES = new Dots(0xffdf9a, 0.8f);

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        if (!lit) {
            return;
        }
        // Dust hangs in its light, and hardly moves.
        MOTES.begin(stage);
        for (int i = 0; i < 46; i++) {
            double a = com.example.abyss.life.Sculpt.hash(i, 1, 8) * 6.283 + time * 0.02;
            double r = 0.7 + (FAR - 1.4) * Math.sqrt(com.example.abyss.life.Sculpt.hash(i, 2, 8));
            double up = (com.example.abyss.life.Sculpt.hash(i, 3, 8) - 0.35) * 4 + 0.05 * Math.sin(time * 0.3 + i);
            MOTES.dot(at[0] + Math.cos(a) * r - cx, at[1] + up - cy, at[2] + Math.sin(a) * r - cz, 0.022f);
        }
        MOTES.end();
        double r = FAR * (1 - (1 - spread) * (1 - spread));
        // Its skin, faint as a bubble's: seen best where one looks along it, and hardly at all where one looks through it.
        GLOBE.begin(stage);
        for (int i = 0; i < SKIN; i++) {
            if (shows[i] < 0.05f) {
                continue;
            }
            double[] w = WAYS[i];
            double x = at[0] + w[0] * r - cx;
            double y = at[1] + w[1] * r - cy;
            double z = at[2] + w[2] * r - cz;
            double d = Math.max(0.3, Math.sqrt(x * x + y * y + z * z));
            double along = 1 - Math.abs((x * w[0] + y * w[1] + z * w[2]) / d);
            double breathes = 0.85 + 0.15 * Math.sin(time * 0.8 + i * 0.37);
            GLOBE.dot(x, y, z, (float) ((0.024 + 0.085 * along * along) * breathes) * shows[i]);
        }
        GLOBE.end();
        // And a ring where it stands on the ground.
        RING.begin(stage);
        for (int i = 0; i < ROUND; i++) {
            if (ring[i] > 0.05f) {
                double a = i * 2 * Math.PI / ROUND;
                double flat = Math.cos(meets[i]) * r;
                RING.dot(at[0] + Math.cos(a) * flat - cx, at[1] + Math.sin(meets[i]) * r + 0.03 - cy, at[2] + Math.sin(a) * flat - cz,
                        (i % 3 == 0 ? 0.11f : 0.065f) * ring[i], (float) -a);
            }
        }
        RING.end();
    }

    @Override
    public void lights(Lights to) {
        if (lit) {
            to.moving(at[0], at[1] + 0.1, at[2], 1, 0.72f, 0.36f, (float) FAR + 2, this);
        }
    }
}
