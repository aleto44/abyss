package com.example.abyss.play;

import com.badlogic.gdx.math.Vector3;
import com.example.abyss.build.Cubes;
import com.example.abyss.life.Marks;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;

/**
 * What tells that somebody can get well somewhere: tiny green cubes that rise from the floor of a closed room, many of them for a moment when it
 * has just been closed, from where they stand to its walls; and a few that sink into whoever is getting well. Where each is follows from the time.
 */
final class WellView {

    /** Seconds one of them is there, and how far it rises meanwhile, in blocks. */
    private static final double LASTS = 5.5;
    private static final float RISES = 1.3f;
    /** How fast it goes through a room that has just closed, in blocks a second, and how many there are then. */
    private static final float SPREADS = 5;
    private static final int BURST = 160;
    private static final int MOST = 60;
    private static final int MENDS = 16;
    private static final double SEEN = 45;

    private final Play play;
    private final float[] to = new float[4 * (MOST + BURST)];
    private int n;

    WellView(Play play) {
        this.play = play;
    }

    void show(Stage stage, Marks marks, Vector3 camera, double time) {
        for (Homes.Room r : play.homes().rooms()) {
            if (r.glow <= 0 || r.floor.length == 0 || Vector3.dst((float) r.middle[0], (float) r.middle[1], (float) r.middle[2], camera.x, camera.y, camera.z) > SEEN) {
                continue;
            }
            n = 0;
            int few = Math.min(MOST, 16 + r.floor.length);
            for (int i = 0; i < few; i++) {
                double turn = time / LASTS + i * 0.6180339;
                int nr = (int) Math.floor(turn);
                float f = (float) (turn - nr);
                rises(r, i, nr, f * RISES, camera, r.glow * (0.8f + 0.7f * Sculpt.hash(i, nr, 9)) * (float) Math.sin(Math.PI * f));
            }
            if (r.lit < Homes.CLOSES) {
                for (int i = 0; i < BURST; i++) {
                    long b = r.floor[(int) (Sculpt.hash(i, 0, 31) * r.floor.length)];
                    float late = (float) Math.hypot(Cubes.x(b) + 0.5 - r.x, Cubes.z(b) + 0.5 - r.z) / SPREADS + 0.7f * Sculpt.hash(i, 5, 31);
                    float f = (r.lit - late) / 1.9f;
                    if (f > 0 && f < 1) {
                        rises(r, i, 0, f * (1.2f + 1.4f * Sculpt.hash(i, 7, 31)), camera, 1.9f * (float) Math.sin(Math.PI * Math.sqrt(f)));
                    }
                }
            }
            if (n > 0) {
                marks.well(stage, to, n, 0.6f);
            }
        }
        if (play.mends()) {
            n = 0;
            float x = (float) (play.player.x - camera.x);
            float y = (float) (play.player.y - camera.y);
            float z = (float) (play.player.z - camera.z);
            for (int i = 0; i < MENDS; i++) {
                double turn = time / 2.6 + i * 0.6180339;
                int nr = (int) Math.floor(turn);
                float f = (float) (turn - nr);
                float a = 6.2832f * (Sculpt.hash(i, nr, 3) + 0.1f * f);
                float q = 1.15f - 0.95f * f * f;
                put(x + q * (float) Math.cos(a), y + 0.1f + 1.2f * Sculpt.hash(i, nr, 4) + 0.3f * f, z + q * (float) Math.sin(a), 1.3f * (float) Math.sin(Math.PI * f));
            }
            marks.well(stage, to, n, 0.8f);
        }
    }

    /** One that has risen so far from its place on the floor; none where that is out of the room. */
    private void rises(Homes.Room r, int i, int nr, float up, Vector3 camera, float size) {
        long b = r.floor[Math.min(r.floor.length - 1, (int) (Sculpt.hash(i, nr, 31) * r.floor.length))];
        double x = Cubes.x(b) + Sculpt.hash(i, nr, 1);
        double y = Cubes.y(b) + 0.15 + up;
        double z = Cubes.z(b) + Sculpt.hash(i, nr, 2);
        if (r.has(x, y, z)) {
            put((float) (x - camera.x), (float) (y - camera.y), (float) (z - camera.z), size);
        }
    }

    private void put(float x, float y, float z, float size) {
        // Right before the eyes even a tiny one would be a brick.
        size *= Math.clamp((x * x + y * y + z * z - 0.4f) / 3, 0f, 1f);
        int o = n++ * 4;
        to[o] = x;
        to[o + 1] = y;
        to[o + 2] = z;
        to[o + 3] = size;
    }
}
