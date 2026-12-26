package com.example.abyss.mob;

import com.example.abyss.world.water.OceaniaSea;
import com.example.abyss.world.water.Wash;

/**
 * The water the Old One takes along. Like where it is, that follows from the clock alone.
 * <ul>
 *   <li><b>It has to get out of the way:</b> water flows off its bow, ahead and to both sides, back past its middle and in again behind it. That is the flow round
 *       any long body: sources along its middle, as strong as it grows wider there, sinks where it grows narrower, and all of them mirrored in the surface.</li>
 *   <li><b>It clings to it:</b> along its overgrown sides the water goes with it, in a layer that is a few blocks thick at its head and many at its tail.</li>
 *   <li><b>It follows it:</b> that layer closes behind the tail into a stream that goes after it, wider and slower the further behind, and turns in eddies.</li>
 *   <li><b>Its fins</b> push the water up and down as they beat. That is felt by who dives there, not at the surface.</li>
 * </ul>
 */
final class Tow implements Wash {

    private static final float NOSE = 112;
    private static final int PIECES = 24;
    /** The sources: how far ahead they are, how high, how strong for a speed of 1 and how large what they stand for is. */
    private static final double[] SOURCE = sources();
    /** How deep under the surface the stream behind it still goes along whole, and where nothing does any more. */
    private static final double DEEP = 34;
    private static final double DEEPEST = 60;
    /** The water never goes faster than this along with it, but for its fins. */
    private static final double MOST = 1.05;

    private static float[] map;

    private final Parting parting;

    Tow(Parting parting) {
        this.parting = parting;
    }

    private static double[] sources() {
        double[] out = new double[PIECES * 4];
        double each = 236.0 / PIECES;
        for (int i = 0; i < PIECES; i++) {
            float t0 = (float) i / PIECES;
            float t1 = (i + 1f) / PIECES;
            double a = i == 0 ? 0 : SeaBodies.half(t0);
            double b = i == PIECES - 1 ? 0 : SeaBodies.half(t1);
            out[i * 4] = NOSE - (i + 0.5) * each;
            out[i * 4 + 1] = SeaBodies.middle((t0 + t1) / 2);
            out[i * 4 + 2] = Math.PI * 0.86 * (b * b - a * a) / (4 * Math.PI);
            out[i * 4 + 3] = SeaBodies.half((t0 + t1) / 2);
        }
        return out;
    }

    private static double smooth(double from, double to, double v) {
        double u = Math.clamp((v - from) / (to - from), 0, 1);
        return u * u * (3 - 2 * u);
    }

    /**
     * How the water goes round it for a speed of 1, without the eddies and the fins: along with it, to its left and up, then how much it foams and how strong the eddies
     * are. Places are in its own blocks, the sea at {@link SeaBodies#OLD_SEA}.
     */
    static void round(double ahead, double left, double high, double[] out) {
        double go = 0;
        double aside = 0;
        double up = 0;
        for (int i = 0; i < PIECES; i++) {
            double da = ahead - SOURCE[i * 4];
            double size = SOURCE[i * 4 + 3] * 0.8;
            for (int k = 0; k < 2; k++) {
                double dy = high - (k == 0 ? SOURCE[i * 4 + 1] : 2 * SeaBodies.OLD_SEA - SOURCE[i * 4 + 1]);
                double r2 = da * da + left * left + dy * dy + size * size;
                double f = SOURCE[i * 4 + 2] / (r2 * Math.sqrt(r2));
                go += da * f;
                aside += left * f;
                up += dy * f;
            }
        }
        // How far it is from its skin.
        float t = (float) Math.clamp((NOSE - ahead) / 236, 0, 1);
        double w = SeaBodies.half(t);
        double tall = w * 0.86;
        double e = Math.hypot(left / w, (Math.min(high, SeaBodies.OLD_SEA) - SeaBodies.middle(t)) / tall);
        double off = Math.max(0, e - 1) * w;
        off = Math.hypot(off, Math.max(0, Math.max(ahead - NOSE - 12, -TAIL - 6 - ahead)));
        double clings = 0.95 * Math.exp(-Math.pow(off / (16 + 12 * t), 1.5)); // its fins reach far out and stir it that wide
        double behind = Math.max(0, -TAIL - ahead);
        double wide = 28 * Math.cbrt(1 + behind / 90);
        double middle = Math.exp(-left * left / (wide * wide));
        double depth = 1 - smooth(DEEP, DEEPEST, SeaBodies.OLD_SEA - high);
        double follows = 0.95 * Math.pow(1 + behind / 90, -2 / 3.0) * middle * depth * smooth(-TAIL + 60, -TAIL, ahead);
        double along = Math.max(clings, follows);
        // What is dragged along doesn't also stream past it.
        go = along + go * (1 - along);
        aside = aside * (1 - 0.6 * clings) - 0.12 * follows * left / wide - 0.1 * clings * Math.signum(left) * Math.min(1, off / 3);
        double fast = Math.sqrt(go * go + aside * aside + up * up);
        double k = fast > MOST ? MOST / fast : 1;
        // Nothing ends with a jump.
        k *= (1 - smooth(AHEAD - 90, AHEAD, ahead)) * (1 - smooth(BEHIND - 200, BEHIND, -ahead)) * (1 - smooth(ASIDE - 45, ASIDE, Math.abs(left)));
        out[0] = go * k;
        out[1] = aside * k;
        out[2] = up * k;
        double beside = Math.exp(-off / 3.5) * smooth(NOSE + 14, NOSE - 10, ahead) * smooth(-TAIL - 30, -TAIL, ahead);
        out[3] = Math.max(0.75 * beside, 0.7 * Math.exp(-behind / 190) * middle * smooth(-TAIL + 60, -TAIL - 10, ahead)) * k;
        out[4] = follows * k;
    }

    /** How far on its fins are in their beat: which one, and 0 for its left or 1 for its right. */
    static double beat(double age, int fin, int side) {
        return age * 0.42 - fin * 0.55 + side * 0.4;
    }

    /** How fast the fins push the water there up, blocks a second. */
    static double fins(double ahead, double left, double high, double age) {
        double up = 0;
        int side = left > 0 ? 0 : 1;
        double far = Math.abs(left) - 14;
        for (int i = 0; i < SeaBodies.OLD_FINS; i++) {
            double l = 44 - i * 5;
            double a = far / l;
            if (a < 0 || a > 1.3) {
                continue;
            }
            double w = beat(age, i, side);
            double roll = 0.26 * Math.sin(w) - 0.05;
            double dy = high - (4 - a * 20 + far * roll);
            double da = ahead - (62 - i * 33 - a * 22);
            up += 0.7 * 0.26 * 0.42 * Math.cos(w) * far * Math.exp(-dy * dy / 90 - da * da / 170) * (1 - smooth(1, 1.3, a));
        }
        return up;
    }

    @Override
    public boolean where(float seconds, double[] out) {
        Roams.Round way = parting.way();
        if (way == null) {
            return false;
        }
        double come = way.along(parting.age(seconds));
        double[] p = new double[4];
        way.place(come, p);
        // The tide carries it and the water it has stirred in and out, as it does all that floats.
        double k = Parting.drifts(p[0], p[2], seconds);
        out[X] = p[0] * k;
        out[Z] = p[2] * k;
        out[COS] = Math.cos(p[3]);
        out[SIN] = Math.sin(p[3]);
        out[SPEED] = way.speed();
        way.place(come - TAIL - 300, p);
        k = Parting.drifts(p[0], p[2], seconds);
        double dx = p[0] * k - out[X];
        double dz = p[2] * k - out[Z];
        double past = dx * out[COS] + dz * out[SIN] + TAIL;
        out[BEND] = past < -100 ? (dx * out[SIN] - dz * out[COS]) / (past * past) : 0;
        out[COME] = come % (EDDY * 1000); // small enough for a shader, and the eddies don't notice
        return true;
    }

    @Override
    public boolean at(double x, double y, double z, float seconds, float[] out) {
        double under = OceaniaSea.LEVEL + OceaniaSea.tide(seconds) - y;
        if (under > 90 || under < -10) {
            return false;
        }
        double[] g = new double[SIZE];
        if (!where(seconds, g)) {
            return false;
        }
        double dx = x - g[X];
        double dz = z - g[Z];
        if (dx * dx + dz * dz > BEHIND * BEHIND * 1.1) {
            return false;
        }
        double ahead = dx * g[COS] + dz * g[SIN];
        double past = Math.min(0, ahead + TAIL);
        double left = dx * g[SIN] - dz * g[COS] - g[BEND] * past * past;
        if (ahead > AHEAD || ahead < -BEHIND || Math.abs(left) > ASIDE) {
            return false;
        }
        double high = SeaBodies.OLD_SEA - under;
        double[] r = new double[5];
        round(ahead, left, Math.min(high, SeaBodies.OLD_SEA), r);
        double turn = 2 * Math.PI * (g[COME] + ahead) / EDDY;
        double go = r[0] + r[4] * TURNS * Math.cos(turn) * left / 20;
        double aside = r[1] + r[4] * TURNS * Math.sin(turn);
        aside += go * 2 * g[BEND] * past;
        double v = g[SPEED];
        out[3] = (float) Math.clamp(r[0], 0, 1);
        out[0] += (float) (v * (go * g[COS] + aside * g[SIN]));
        out[1] += (float) (v * r[2] + fins(ahead, left, high, parting.age(seconds)));
        out[2] += (float) (v * (go * g[SIN] - aside * g[COS]));
        return true;
    }

    @Override
    public float[] map() {
        synchronized (Tow.class) {
            if (map == null) {
                float[] m = new float[LONG * WIDE * 4];
                double[] r = new double[5];
                for (int j = 0; j < WIDE; j++) {
                    for (int i = 0; i < LONG; i++) {
                        round(i * STEP - BEHIND, j * STEP - ASIDE, SeaBodies.OLD_SEA - 0.8, r);
                        int o = (j * LONG + i) * 4;
                        m[o] = (float) r[0];
                        m[o + 1] = (float) r[1];
                        m[o + 2] = (float) r[3];
                        m[o + 3] = (float) r[4];
                    }
                }
                map = m;
            }
            return map;
        }
    }
}
