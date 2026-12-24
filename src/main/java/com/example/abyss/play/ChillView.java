package com.example.abyss.play;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector3;
import com.example.abyss.entity.Player;
import com.example.abyss.life.Marks;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;

/**
 * What shows that the player is cold, or wet ({@link Chill}): their breath, a few tiny white cubes at a time; drops that fall off them; and
 * white squares that close in from the edges of the view. Where each is follows from the time. That hands tremble is up to whoever moves them.
 */
final class ChillView {

    /** Seconds from one breath to the next, how long a cube of it is seen at most, and how many there are. */
    private static final double BREATHES = 3.3;
    private static final float SEEN = 2.1f;
    private static final int PUFF = 13;
    private static final int DROPS = 14;

    private final Play play;
    private final float[] to = new float[4 * Math.max(PUFF, DROPS)];
    private final float[] wind = new float[3];
    private int n;

    ChillView(Play play) {
        this.play = play;
    }

    /**
     * @param eye  where their eyes are
     * @param yaw  which way their head looks, radians, and {@code pitch}, up
     * @param feet how high the eyes are over the ground they stand on
     */
    void show(Stage stage, Marks marks, Vector3 camera, Vector3 eye, float yaw, float pitch, float feet, boolean third, double time, float open) {
        Player p = play.player;
        float x = eye.x - camera.x;
        float y = eye.y - camera.y;
        float z = eye.z - camera.z;
        float much = play.body.chill.breath();
        if (much > 0 && p.submerged < 0.8f) {
            n = 0;
            play.air.wind(eye.x, eye.y, eye.z, wind);
            float dx = (float) (Math.cos(yaw) * Math.cos(pitch));
            float dz = (float) (Math.sin(yaw) * Math.cos(pitch));
            float dy = (float) Math.sin(pitch) - 0.1f;
            double turn = time / BREATHES + 0.27;
            int nr = (int) Math.floor(turn);
            float speed = (float) Math.hypot(p.wentX, p.wentZ);
            float into = (float) ((turn - nr) * BREATHES);
            for (int i = 0; i < PUFF; i++) {
                float age = into - 0.75f * Sculpt.hash(i, nr, 1);
                float f = age / (SEEN * (0.6f + 0.4f * Sculpt.hash(i, nr, 2)) * (1 - 0.45f * Math.min(1, speed / 6)));
                if (f <= 0 || f >= 1 || Sculpt.hash(i, nr, 7) > 0.35f + 0.65f * much) {
                    continue;
                }
                // Out of the grille, soon slower, and then where the wind takes it. It goes along with whoever goes on, streaming back a little, and never past their face.
                float out = 0.2f + 0.5f * (1 - (float) Math.exp(-2.4f * age));
                float wide = 0.03f + 0.13f * f;
                float drift = Math.min(1, age) * age * 0.05f * (1 - Math.min(1, speed / 3));
                float back = speed < 0.1f ? 0 : Math.min(0.45f * out, speed * age * 0.12f) / speed;
                put(x + dx * out + (Sculpt.hash(i, nr, 3) - 0.5f) * 2 * wide + wind[0] * drift - p.wentX * back,
                        y - 0.13f + dy * out + 0.1f * age + (Sculpt.hash(i, nr, 4) - 0.5f) * 1.4f * wide + wind[1] * drift,
                        z + dz * out + (Sculpt.hash(i, nr, 5) - 0.5f) * 2 * wide + wind[2] * drift - p.wentZ * back,
                        (0.55f + 0.75f * Sculpt.hash(i, nr, 6)) * (float) Math.sin(Math.PI * Math.sqrt(f)), third);
            }
            if (n > 0) {
                marks.breath(stage, to, n, open);
            }
        }
        float wet = play.body.chill.wet;
        if (wet > 0.15f && p.submerged < 0.3f) {
            n = 0;
            for (int i = 0; i < DROPS; i++) {
                double turn = time / 0.95 + i * 0.6180339;
                int nr = (int) Math.floor(turn);
                float t = (float) (turn - nr) * 0.95f;
                float from = 0.35f + 1.05f * Sculpt.hash(i, nr, 21);
                float down = 6 * t * t;
                if (Sculpt.hash(i, nr, 22) > wet * 0.8f || down > from) {
                    continue;
                }
                float a = 6.2832f * Sculpt.hash(i, nr, 23);
                float q = 0.24f + 0.14f * Sculpt.hash(i, nr, 24);
                put(x + q * (float) Math.cos(a), y - feet + from - down, z + q * (float) Math.sin(a), 0.5f + 0.3f * Sculpt.hash(i, nr, 25), third);
            }
            if (n > 0) {
                marks.drops(stage, to, n, open);
            }
        }
    }

    private void put(float x, float y, float z, float size, boolean third) {
        if (!third) { // right before the eyes even a tiny one would be a brick
            size *= Math.clamp(((float) Math.sqrt(x * x + y * y + z * z) - 0.22f) * 1.5f, 0f, 1f);
        }
        int o = n++ * 4;
        to[o] = x;
        to[o + 1] = y;
        to[o + 2] = z;
        to[o + 3] = size;
    }

    /** White squares close in from the edges, like frost on a pane: more of them the colder it is, thick here and thin there. */
    void rime(ShapeRenderer shapes, int width, int height, int cell, float seconds) {
        float how = Math.clamp((play.body.chill.cold - 0.5f) / 0.45f, 0, 1);
        if (how <= 0) {
            return;
        }
        int cols = width / cell + 1;
        int rows = height / cell + 1;
        float most = (0.008f + 0.022f * how) * rows;
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < cols; x++) {
                int edge = Math.min(Math.min(x, cols - 1 - x), Math.min(y, rows - 1 - y));
                if (edge > most * 1.35f) {
                    x = Math.max(x, cols - 1 - edge); // on to the other side
                    continue;
                }
                float reach = most * (0.45f + 0.9f * Sculpt.noise(x * 0.11f, y * 0.11f, 3));
                if (edge > reach) {
                    continue;
                }
                float in = 1 - edge / reach;
                float n = Sculpt.hash(x, y, 17);
                // It doesn't flicker as heat does: a glint goes over it now and then.
                float glint = Sculpt.hash(x, y, 40 + (int) (seconds * 1.5f + n * 7)) > 0.985f ? 0.25f : 0;
                float a = in * (0.25f + 0.75f * n) * (0.3f + 0.25f * how) + glint * in;
                shapes.setColor(0.84f + 0.12f * n, 0.92f + 0.05f * n, 0.97f, Math.min(0.9f, a));
                shapes.rect(x * cell, y * cell, cell, cell);
            }
        }
    }
}
