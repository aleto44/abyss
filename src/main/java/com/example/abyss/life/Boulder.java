package com.example.abyss.life;

import java.util.concurrent.CompletableFuture;

import static com.example.abyss.life.Sculpt.ball;
import static com.example.abyss.life.Sculpt.box;
import static com.example.abyss.life.Sculpt.egg;
import static com.example.abyss.life.Sculpt.noise;
import static com.example.abyss.life.Sculpt.rod;

/** Somebody curled up and turned to stone: a boulder, unless one looks twice and sees the back, the helmet, the knees. */
public final class Boulder {

    private static final int STONE = 0x878072, STONE2 = 0x716b60, STONE3 = 0x5c574e, MOSS = 0x6f8f3d, MOSS2 = 0x57743a, CRACK = 0x3d3932;
    /** How high its middle lies over the ground, in units. */
    private static final float UP = 17.5f;
    private static final CompletableFuture<Figure> MADE = new CompletableFuture<>();
    private static final Affine[] AT = {new Affine()};
    private static boolean begun;

    private Boulder() {
    }

    /** Makes it, off the main thread, before it is needed. */
    public static boolean ready() {
        if (!begun) {
            begun = true;
            CompletableFuture.runAsync(() -> MADE.complete(make()));
        }
        return MADE.isDone();
    }

    /** Waits until it is made: for pictures. */
    public static void now() {
        ready();
        MADE.join();
    }

    private static Figure make() {
        Sculpt q = new Sculpt();
        q.joint(0, 0, 0);
        int[] of = {STONE, STONE2};
        Sculpt.Paint rock = (x, y, z) -> {
            float n = noise(x * 0.16f + 3, y * 0.16f, z * 0.16f);
            float fine = Sculpt.hash(Math.round(x * 2), Math.round(y * 2), Math.round(z * 2));
            return n > 0.62f ? of[0] : n > 0.4f ? fine > 0.8f ? STONE : STONE2 : fine > 0.75f ? STONE2 : STONE3;
        };
        // The back and the pack on it, round and broad; then what is drawn in before it.
        q.put(egg(0, 0.5f, -1.5f, 15.2f, 15.6f, 14.8f), rock);
        q.put(egg(0, 5, -9, 11.5f, 10.5f, 8), rock);
        q.put(ball(0, 9.4f, 7.2f, 8.2f), rock);
        q.put(rod(-2.7f, 8.4f, 14.2f, 2.7f, 8.4f, 14.2f, 2), rock);
        for (int s = 1; s >= -1; s -= 2) {
            q.put(rod(s * 12, 7.5f, -1, s * 14.6f, -2.5f, 4, 5.2f, 4.6f), rock);
            q.put(rod(s * 14.6f, -2.5f, 4, s * 4.4f, -3.8f, 15, 4.4f, 3.7f), rock);
            q.put(rod(s * 7.4f, -9, -3, s * 6.4f, 1.6f, 11, 6.4f, 5.6f), rock);
            q.put(rod(s * 6.2f, 1.6f, 11, s * 5.6f, -13.2f, 7.6f, 4.8f, 4), rock);
            q.put(egg(s * 5.8f, -14.2f, 10, 3.8f, 3, 5.6f), rock);
        }
        q.fill(egg(0, -3, 2, 14, 13.5f, 13.5f), STONE3); // no light goes through between them
        // Weathered: corners off, cracks in.
        for (int i = 0; i < 9; i++) {
            float a = 6.28f * Sculpt.hash(i, 3, 8);
            float up = -11 + 24 * Sculpt.hash(i, 5, 8);
            float r = 16.8f + 1.6f * Sculpt.hash(i, 7, 8);
            q.cut(ball(r * (float) Math.cos(a), up, r * (float) Math.sin(a), 2.2f + 2.4f * Sculpt.hash(i, 9, 8)));
        }
        q.paint(box(-22, -20, -22, 22, 22, 22), (x, y, z) -> {
            float c = noise(x * 0.21f, y * 0.13f + 7, z * 0.21f);
            float d = noise(x * 0.12f + 5, y * 0.24f, z * 0.12f + 2);
            if (Math.abs(c - 0.5f) < 0.014f || Math.abs(d - 0.46f) < 0.01f) {
                return CRACK;
            }
            float up = y * 0.045f + 0.95f * noise(x * 0.2f, y * 0.2f + 4, z * 0.2f + 9);
            return up > 0.98f ? Sculpt.hash(Math.round(x * 2), 7, Math.round(z * 2)) > 0.6f ? MOSS2 : MOSS : Sculpt.NONE;
        });
        return q.finish(Look.CUBE);
    }

    /**
     * Shows it.
     *
     * @param yaw    which way they faced, or roll, radians; {@code turned} how far round it has rolled that way
     * @param closed how far it has closed over them, 0 to 1
     */
    public static void show(Stage stage, float x, float y, float z, float yaw, float turned, float closed, float open) {
        ready();
        if (!MADE.isDone()) {
            return;
        }
        Figure f = MADE.join();
        float k = 0.86f + 0.14f * closed;
        // Uneven as it is, it lies a little lower or higher as it goes round.
        float lift = UP + 0.8f * (float) Math.cos(turned * 2);
        AT[0].stand(x, y + lift * Look.UNIT * k, z, yaw, Look.UNIT * k).pitch(turned);
        stage.add(f, f.colours(), 0, AT, open, x, y + 0.55f, z, 0.9f);
    }
}
