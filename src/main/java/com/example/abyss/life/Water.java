package com.example.abyss.life;

import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.hash;

/** What is drawn in lengths: the endless rope, and the column of water out of the upward bucket. Each length goes on where the last ends. */
public final class Water {

    /** How long a length is, in blocks. */
    public static final float LENGTH = 2;
    private static final float TALL = LENGTH / Look.UNIT;
    /** How fast water falls up, in blocks a second, and from how far off it is seen. */
    private static final double RISES = 6;
    private static final float SEEN = 110;

    /** How long a piece of a rope that lies on the ground is. */
    public static final float SHORT = 0.25f;

    private static Figure rope;
    private static Figure half;
    private static Figure mark;
    private static Figure column;
    private static Figure sliced;
    private static final int SLICES = 8;
    private static final Affine[] CUT = new Affine[SLICES];

    static {
        for (int i = 0; i < SLICES; i++) {
            CUT[i] = new Affine();
        }
    }
    private static Figure bucket;
    /** How much bigger an upward bucket is once it stands and the water is in it than in a hand. */
    private static final float SWELLS = 2.3f;
    /** How far over the ground its rim is then, in blocks. */
    public static final float RIM = 8 * Look.UNIT * SWELLS;
    private static final Affine[] ONE = {new Affine()};

    private Water() {
    }

    private static Figure rope() {
        if (rope == null) {
            Sculpt s = new Sculpt();
            s.joint(0, 0, 0);
            s.put(field(-1, 0, -1, 1, TALL, 1, (x, y, z) -> x * x + z * z < 0.9f),
                    (x, y, z) -> Math.floorMod((int) Math.floor(y * 0.9f + Math.atan2(z, x) * 1.2f), 3) == 0 ? 0x8f7647 : Look.ROPE);
            rope = s.finish(Look.CUBE);
        }
        return rope;
    }

    private static Figure half() {
        if (half == null) {
            Sculpt s = new Sculpt();
            s.joint(0, 0, 0);
            s.put(field(-1, 0, -1, 1, SHORT / 2 / Look.UNIT, 1, (x, y, z) -> x * x + z * z < 0.9f),
                    (x, y, z) -> Math.floorMod((int) Math.floor(y * 0.9f + Math.atan2(z, x) * 1.2f), 3) == 0 ? 0x8f7647 : Look.ROPE);
            half = s.finish(Look.CUBE);
        }
        return half;
    }

    /** Half a piece with a band of tarred twine about it: the marks a rope is paid out by. */
    private static Figure mark() {
        if (mark == null) {
            Sculpt s = new Sculpt();
            s.joint(0, 0, 0);
            s.put(field(-1.6f, 0, -1.6f, 1.6f, SHORT / 2 / Look.UNIT, 1.6f, (x, y, z) -> x * x + z * z < 1.9f), 0x4a3524);
            mark = s.finish(Look.CUBE);
        }
        return mark;
    }

    /**
     * A piece of rope from one place to another, both from the camera, that are half of {@link #SHORT} apart or a little more or less: it is stretched to go all the way.
     *
     * @param marked with a band about it
     */
    public static void piece(Stage stage, float x, float y, float z, float toX, float toY, float toZ, boolean marked, float open) {
        float dx = toX - x;
        float dy = toY - y;
        float dz = toZ - z;
        float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d < 1e-4f || x * x + y * y + z * z > 60 * 60) {
            return;
        }
        Affine a = ONE[0].stand(x, y, z, 0, Look.UNIT);
        a.swing(0, 1, 0, -dz / d, dy / d, dx / d); // as it stands its left is -z, and ahead of it x
        Figure f = marked ? mark() : half();
        float k = d * 1.08f / (SHORT / 2);
        a.bx *= k;
        a.by *= k;
        a.bz *= k;
        stage.add(f, f.colours(), 0, ONE, open, x, y, z, 0.6f);
    }

    /** A line of pieces through some places, from the camera, each three numbers of {@code at}. */
    public static void through(Stage stage, float[] at, int many, boolean marks, float open) {
        double along = 0;
        for (int i = 0; i + 1 < many; i++) {
            float dx = at[3 * i + 3] - at[3 * i];
            float dy = at[3 * i + 4] - at[3 * i + 1];
            float dz = at[3 * i + 5] - at[3 * i + 2];
            float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            int n = Math.clamp(Math.round(d / (SHORT / 2)), 1, 400);
            for (int k = 0; k < n; k++) {
                float a = k / (float) n;
                float b = (k + 1) / (float) n;
                boolean m = marks && Math.floor(along + d * b) > Math.floor(along + d * a);
                piece(stage, at[3 * i] + dx * a, at[3 * i + 1] + dy * a, at[3 * i + 2] + dz * a, at[3 * i] + dx * b, at[3 * i + 1] + dy * b, at[3 * i + 2] + dz * b, m, open);
            }
            along += d;
        }
    }

    private static Figure column() {
        if (column == null) {
            Sculpt s = new Sculpt();
            s.joint(0, 0, 0);
            streaks(s, 0, TALL);
            column = s.finish(Look.CUBE * 2);
        }
        return column;
    }

    /** The same length in slices, each a piece of its own, for where the water begins and ends. */
    private static Figure sliced() {
        if (sliced == null) {
            Sculpt s = new Sculpt();
            for (int i = 0; i < SLICES; i++) {
                s.joint(0, 0, 0);
                streaks(s, TALL * i / SLICES, TALL * (i + 1) / SLICES);
            }
            sliced = s.finish(Look.CUBE * 2);
        }
        return sliced;
    }

    /** Streaks of water, winding up, from one height in a length to another; the pattern comes round again at the end of a length. */
    private static void streaks(Sculpt s, float from, float to) {
        float r = 1.15f / Look.UNIT;
        s.put(field(-r, from, -r, r, to, r, (x, y, z) -> {
            double q = Math.hypot(x, z);
            double a = Math.atan2(z, x) + y / TALL * 2 * Math.PI / 3;
            int strand = (int) Math.floor((a + 12) * 12 / Math.PI) % 8;
            float ragged = (float) (0.7 + 0.24 * Math.sin(y / TALL * 2 * Math.PI + strand * 1.7));
            return y >= from && y < to && Math.abs(q - r * ragged) < 0.8 && hash(strand, (int) (y / TALL * 9), 3) < 0.5f;
        }), (x, y, z) -> hash((int) Math.floor(x * 0.8f), (int) Math.floor(y * 0.3f), (int) Math.floor(z * 0.8f)) < 0.2f ? 0xd8ecf2 : 0x4d93b8);
    }

    private static Figure bucket() {
        if (bucket == null) {
            Sculpt s = new Sculpt();
            s.joint(0, 0, 0);
            s.put(field(-5.4f, 0, -5.4f, 5.4f, 8, 5.4f, (x, y, z) -> {
                double r = Math.hypot(x, z) - 3.4f - y * 0.12f;
                return r < 0 && (r > -1.1 || y < 1);
            }), (x, y, z) -> Math.abs(y - 2) < 0.6f || Math.abs(y - 6.4f) < 0.6f ? Look.IRON : Math.floorMod((int) Math.floor((Math.atan2(z, x) + 4) * 3), 2) == 0 ? Look.PLANK : 0x84603a);
            s.put(field(-4, 5, -4, 4, 6.6f, 4, (x, y, z) -> Math.hypot(x, z) < 3), (x, y, z) -> hash(Math.round(x * 1.5f), 2, Math.round(z * 1.5f)) < 0.35f ? 0xd8ecf2 : 0x4d93b8);
            // Its handle has fallen over to one side.
            float[] was = {-4.7f, 7, 0};
            for (int i = 1; i <= 10; i++) {
                double a = Math.PI * i / 10;
                float[] to = {(float) (-4.7 * Math.cos(a)), (float) (7 - 3.4 * Math.sin(a)), (float) (5.6 * Math.sin(a))};
                s.put(Sculpt.rod(was[0], was[1], was[2], to[0], to[1], to[2], 0.45f), Look.IRON);
                was = to;
            }
            bucket = s.finish(Look.CUBE);
        }
        return bucket;
    }

    /** The upward bucket as it stands on the ground. */
    public static void bucket(Stage stage, float x, float y, float z, float yaw, int lod, float open) {
        ONE[0].stand(x, y, z, yaw, Look.UNIT * SWELLS);
        stage.add(bucket(), bucket().colours(), lod, ONE, open, x, y + 0.25f, z, 0.6f);
    }

    /** A rope from {@code top} down to {@code bottom}, both from the camera; only what is near is drawn. */
    public static void rope(Stage stage, float x, float top, float bottom, float z, float open) {
        lengths(stage, rope(), x, top, bottom, z, open, 0.2f, 60);
    }

    /** Water falling up between two heights: it comes out at the lower one and is gone at the upper one, and all of it moves all the time. */
    public static void column(Stage stage, float x, float top, float bottom, float z, double time, float open) {
        for (float y = top - LENGTH + (float) (time * RISES % LENGTH); y > bottom - LENGTH; y -= LENGTH) {
            float d = (float) Math.sqrt(x * x + y * y + z * z);
            if (d >= SEEN) {
                continue;
            }
            int lod = d < 12 ? 0 : d < 30 ? 1 : 2;
            if (y >= bottom && y + LENGTH <= top) {
                ONE[0].stand(x, y, z, 0, Look.UNIT);
                stage.add(column(), column().colours(), lod, ONE, open, x, y + 1, z, 2.3f);
            } else {
                stage.add(sliced(), sliced().colours(), lod, cut(CUT, x, y, z, bottom, top), open, x, y + 1, z, 2.3f);
            }
        }
    }

    /** Where the slices of a length are that begins at {@code y}, when nothing of it may be under {@code bottom} or over {@code top}: whatever is only partly between them is pressed together, so it grows out of the one and shrinks into the other. */
    static Affine[] cut(Affine[] at, float x, float y, float z, float bottom, float top) {
        float tall = LENGTH / SLICES;
        for (int i = 0; i < SLICES; i++) {
            float low = Math.max(bottom, y + i * tall);
            float high = Math.min(top, y + (i + 1) * tall);
            at[i].stand(x, y, z, 0, Look.UNIT);
            if (high - low < 0.005f) {
                at[i].hide();
                continue;
            }
            float k = (high - low) / tall;
            at[i].by *= k;
            at[i].y = low - i * tall * k;
        }
        return at;
    }

    private static void lengths(Stage stage, Figure f, float x, float top, float bottom, float z, float open, float wide, float seen) {
        for (float y = top - LENGTH; y > bottom - LENGTH; y -= LENGTH) {
            float d = (float) Math.sqrt(x * x + y * y + z * z);
            if (y < -seen) {
                break;
            }
            if (d < seen) {
                ONE[0].stand(x, Math.max(y, bottom), z, 0, Look.UNIT);
                // A rope is one cube thick, and nothing is left of it in bigger ones.
                stage.add(f, f.colours(), 0, ONE, open, x, y + 1, z, wide + 1);
            }
        }
    }
}
