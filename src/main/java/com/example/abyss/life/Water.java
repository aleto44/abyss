package com.example.abyss.life;

import static com.example.abyss.life.Sculpt.field;
import static com.example.abyss.life.Sculpt.hash;

/** What is drawn in lengths: the endless rope, and the column of water out of the upward bucket. Each length goes on where the last ends. */
public final class Water {

    /** How long a length is, in blocks. */
    public static final float LENGTH = 2;
    private static final float TALL = LENGTH / Look.UNIT;

    private static Figure rope;
    private static Figure column;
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

    private static Figure column() {
        if (column == null) {
            Sculpt s = new Sculpt();
            s.joint(0, 0, 0);
            float r = 1.15f / Look.UNIT;
            // Streaks of it, winding up; the pattern comes round again at the end of a length.
            s.put(field(-r, 0, -r, r, TALL, r, (x, y, z) -> {
                double q = Math.hypot(x, z);
                double a = Math.atan2(z, x) + y / TALL * 2 * Math.PI / 3;
                int strand = (int) Math.floor((a + 12) * 12 / Math.PI) % 8;
                float ragged = (float) (0.7 + 0.24 * Math.sin(y / TALL * 2 * Math.PI + strand * 1.7));
                return Math.abs(q - r * ragged) < 0.8 && hash(strand, (int) (y / TALL * 9), 3) < 0.5f;
            }), (x, y, z) -> hash((int) Math.floor(x * 0.8f), (int) Math.floor(y * 0.3f), (int) Math.floor(z * 0.8f)) < 0.2f ? 0xd8ecf2 : 0x4d93b8);
            column = s.finish(Look.CUBE * 2);
        }
        return column;
    }

    /** A rope from {@code top} down to {@code bottom}, both from the camera; only what is near is drawn. */
    public static void rope(Stage stage, float x, float top, float bottom, float z, float open) {
        lengths(stage, rope(), x, top, bottom, z, 0, open, 0.2f, 60);
    }

    /** Water falling up between two heights. */
    public static void column(Stage stage, float x, float top, float bottom, float z, double time, float open) {
        lengths(stage, column(), x, top, bottom, z, (float) (time * 6 % LENGTH), open, 1.3f, 110);
    }

    private static void lengths(Stage stage, Figure f, float x, float top, float bottom, float z, float shift, float open, float wide, float seen) {
        for (float y = top - LENGTH + shift; y > bottom - LENGTH; y -= LENGTH) {
            float d = (float) Math.sqrt(x * x + y * y + z * z);
            if (y < -seen) {
                break;
            }
            if (d < seen && y + LENGTH <= top + 0.01f + shift) {
                ONE[0].stand(x, Math.max(y, bottom), z, 0, Look.UNIT);
                stage.add(f, f.colours(), d < 12 ? 0 : d < 30 ? 1 : 2, ONE, open, x, y + 1, z, wide + 1);
            }
        }
    }
}
