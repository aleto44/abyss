package com.example.abyss.life;

import com.example.abyss.item.Kind;

import static com.example.abyss.life.Sculpt.glow;

/**
 * What licks up from something that burns near by: tiny cubes that rise, shrink and are gone, and now and then a spark that gets further. Only seen, never
 * kept: where each cube is follows from the time. Main thread only.
 */
public final class Flames {

    private static final int CUBES = 12;
    private static final float C = Look.CUBE;
    private static final Figure LICKS = licks();
    private static final int[] OUTER = {glow(0xff7a26, 1)};
    private static final int[] INNER = {glow(0xffd070, 1)};
    private static final int[] WHITE = {glow(0xfff3dc, 1)};
    private static final int[] RED = {glow(0xff5a48, 1)};
    private static final Affine[] AT = new Affine[CUBES];

    static {
        for (int i = 0; i < CUBES; i++) {
            AT[i] = new Affine();
        }
    }

    /** The time they are drawn at, in seconds. */
    static double time;

    private Flames() {
    }

    public static void at(double seconds) {
        time = seconds;
    }

    private static Figure licks() {
        Sculpt s = new Sculpt();
        for (int i = 0; i < CUBES; i++) {
            s.joint(C / 2, C / 2, C / 2);
            s.put(Sculpt.box(0, 0, 0, C, C, C), glow(0xffffff, 1));
        }
        return s.finish(C);
    }

    /** Lets a thing burn where it is drawn, if it is one that does. {@code a} is how it was put there. */
    public static void of(Stage stage, Kind k, Affine a, Things.Thing t, int salt) {
        float[] p = t.figure().pivot(0);
        switch (k) {
            case TORCH -> burn(stage, a, 0.4f - p[0], 21.5f - p[1], 0.2f - p[2], 1, INNER, OUTER, salt);
            case CANDLE -> burn(stage, a, -p[0], 4.8f - p[1], -p[2], 0.26f, WHITE, INNER, salt);
            default -> {
            }
        }
    }

    /** A fire on something that burns, there, so many times as big as a torch's. */
    public static void fire(Stage stage, float x, float y, float z, float size, int salt) {
        lick(stage, x, y, z, Look.UNIT * size, 0.5, 5, 9, 2.6f, OUTER, salt);
        lick(stage, x, y, z, Look.UNIT * size, 0.36, 2.6f, 6, 2.2f, INNER, salt + 5);
    }

    /** The end of a lamplighter's pole, in the hand of whoever is put there. */
    static void taper(Stage stage, Affine elbow, Figure who, float wide, int salt) {
        float[] p = who.pivot(Look.ELBOW_L);
        burn(stage, elbow, 9.9f * wide - p[0], 24 - p[1], 52 - p[2], 0.42f, INNER, OUTER, salt);
    }

    /** A flare that lies there and burns off, so tall from its place. */
    public static void flare(Stage stage, float x, float y, float z, int salt) {
        AT[0].stand(x, y, z, 0, Look.UNIT);
        Affine a = new Affine().set(AT[0]);
        burn(stage, a, 0.4f, 8, 0, 1.5f, WHITE, RED, salt);
    }

    private static void burn(Stage stage, Affine a, float px, float py, float pz, float size, int[] inner, int[] outer, int salt) {
        float x = a.x + a.ax * px + a.bx * py + a.cx * pz;
        float y = a.y + a.ay * px + a.by * py + a.cy * pz;
        float z = a.z + a.az * px + a.bz * py + a.cz * pz;
        float u = (float) Math.sqrt(a.ax * a.ax + a.ay * a.ay + a.az * a.az) * size;
        lick(stage, x, y, z, u, 0.42, 1.5f, 7, 2.5f, outer, salt);
        lick(stage, x, y, z, u, 0.33, 0.7f, 4.5f, 2.2f, inner, salt + 5);
    }

    /** Cubes that go up from round a point: how long each lasts, how far from the middle, how far up, how big. */
    private static void lick(Stage stage, float x, float y, float z, float u, double life, float wide, float tall, float big, int[] colour, int salt) {
        for (int i = 0; i < CUBES; i++) {
            double turn = time / life * (0.8 + 0.4 * Sculpt.hash(i, 3, salt)) + i * 0.6180339;
            int n = (int) Math.floor(turn);
            float f = (float) (turn - n);
            float way = Sculpt.hash(i, n, salt) * 6.2832f;
            float q = wide * Sculpt.hash(i, n, salt + 3) * (1 - 0.7f * f);
            // One in a dozen is a spark: small, and off to one side.
            boolean spark = Sculpt.hash(i, n, salt + 7) > 0.92f;
            float up = (spark ? 2.2f : 0.6f + 0.6f * Sculpt.hash(i, n, salt + 5)) * tall * f;
            float s = (spark ? 0.3f : 1) * big * (1 - f) * (0.5f + 0.5f * Sculpt.hash(i, n, salt + 9)) / C;
            float aside = spark ? 3 * f : 0.5f * (float) Math.sin(time * 7 + salt) * f;
            AT[i].stand(x + ((float) Math.cos(way) * q + aside) * u, y + up * u, z + (float) Math.sin(way) * q * u, way, u * C * s);
        }
        stage.add(LICKS, colour, 0, AT, 1, x, y, z, 0.2f + 18 * u);
    }
}
