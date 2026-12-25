package com.example.abyss.mob;

import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import java.util.ArrayDeque;
import java.util.Random;

/** Small cubes in the air: tufts, chips of bark, dust, sparks; and eyes that give a light back. */
final class Bits {

    private static final int MOST = 160;
    private static final int STEAM = 2200;

    static final int[] FUR = {0xcfc3aa, 0x8a7763, 0x6d4a35};
    static final int[] FEATHER = {0xe9ebe6, 0xa9b3b8, 0x1d1b22};
    static final int[] BARK = {0x8a7763, 0x6f5d4b, 0x533728};
    static final int[] SLIME = {0x4d6470, 0x2c3440, 0x6d8890};
    static final int[] PLATES = {0x71828b, 0x55656f, 0xc5cfd0};
    static final int[] SHELL = {0x8a4f33, 0x6a2f2f, 0x7d6e50};
    static final int[] SKIN = {0xb3a79d, 0x988b84, 0x6d605c};
    static final int[] LEAF = {0x557330, 0x6b8c3b, 0x3e692c};
    static final int[] DUST = {0x9a8a72, 0x8a7b66, 0xa89a80};
    static final int[] SPARK = {Sculpt.glow(0xffd98a, 1), Sculpt.glow(0xffb04a, 1), Sculpt.glow(0xfff0c0, 1)};
    static final int[] THORN = {0x5c3b25, 0x6b8c3b, 0xcbb78f};
    static final int[] STORM = {Sculpt.glow(0xbfe4ff, 1), Sculpt.glow(0x9cc9e6, 0.8f), 0x6d7f8c};
    private static final int[] SHINE = {Sculpt.glow(0xd8f0a0, 1)};

    private static final class Bit {
        double x;
        double y;
        double z;
        float vx;
        float vy;
        float vz;
        float left;
        float size;
        float sinks;
        int[] colour;
    }

    private static Figure cube;
    private final ArrayDeque<Bit> all = new ArrayDeque<>();
    private final ArrayDeque<Bit> steam = new ArrayDeque<>();
    private final Affine[] at = {new Affine()};
    private static final java.util.Map<Integer, int[]> COLOURS = new java.util.concurrent.ConcurrentHashMap<>();

    static synchronized Figure cube() {
        if (cube == null) {
            Sculpt q = new Sculpt();
            q.joint(0, 0, 0);
            q.put(Sculpt.box(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f), 0xffffff);
            cube = q.finish(1);
        }
        return cube;
    }

    /** Throws some from a place to all sides. */
    void burst(double x, double y, double z, int[] colours, int many, float fast, Random random) {
        for (int i = 0; i < many; i++) {
            Bit b = add(x + (random.nextDouble() - 0.5) * 0.4, y + (random.nextDouble() - 0.5) * 0.4, z + (random.nextDouble() - 0.5) * 0.4, colours[random.nextInt(colours.length)]);
            b.vx = (random.nextFloat() - 0.5f) * 2 * fast;
            b.vy = random.nextFloat() * fast;
            b.vz = (random.nextFloat() - 0.5f) * 2 * fast;
            b.left = 0.5f + random.nextFloat() * 0.8f;
            b.size = 0.02f + random.nextFloat() * 0.035f;
            b.sinks = colours == FEATHER || colours == DUST ? 3 : colours == SPARK ? 4 : 11;
        }
    }

    /** One that goes from one place to another in so many seconds. */
    void draw(double x, double y, double z, double tx, double ty, double tz, float seconds, int colour) {
        Bit b = add(x, y, z, colour);
        b.vx = (float) (tx - x) / seconds;
        b.vy = (float) (ty - y) / seconds;
        b.vz = (float) (tz - z) / seconds;
        b.left = seconds;
        b.size = 0.035f;
        b.sinks = 0;
    }

    /** What a boiler lets out: it shoots off, slows down and comes apart into larger and larger cubes; seen from far. */
    void puff(double x, double y, double z, double tx, double ty, double tz, float seconds, int colour, float size) {
        Bit b = steam.size() >= STEAM ? steam.removeFirst() : new Bit();
        b.x = x;
        b.y = y;
        b.z = z;
        b.vx = (float) (tx - x) / seconds * 2;
        b.vy = (float) (ty - y) / seconds * 2;
        b.vz = (float) (tz - z) / seconds * 2;
        b.left = b.sinks = seconds;
        b.size = size;
        b.colour = COLOURS.computeIfAbsent(colour, c -> new int[]{c});
        steam.add(b);
    }

    private Bit add(double x, double y, double z, int colour) {
        Bit b = all.size() >= MOST ? all.removeFirst() : new Bit();
        b.x = x;
        b.y = y;
        b.z = z;
        b.colour = COLOURS.computeIfAbsent(colour, c -> new int[]{c});
        all.add(b);
        return b;
    }

    void tick(float dt) {
        for (Bit b : steam) {
            // Its whole way in the time it has, slower and slower.
            float k = Math.max(0, b.left / b.sinks);
            b.left -= dt;
            b.x += b.vx * k * dt;
            b.y += b.vy * k * dt;
            b.z += b.vz * k * dt;
        }
        steam.removeIf(b -> b.left <= 0);
        if (all.isEmpty()) {
            return;
        }
        for (Bit b : all) {
            b.left -= dt;
            b.vy -= b.sinks * dt;
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            b.z += b.vz * dt;
            float k = 1 - Math.min(1, dt * (b.sinks < 5 && b.sinks > 0 ? 3 : 0.6f));
            b.vx *= k;
            b.vz *= k;
        }
        all.removeIf(b -> b.left <= 0);
    }

    void show(Stage stage, double cx, double cy, double cz) {
        for (Bit b : steam) {
            float x = (float) (b.x - cx);
            float y = (float) (b.y - cy);
            float z = (float) (b.z - cz);
            float k = b.left / b.sinks;
            if (x * x + y * y + z * z < 320 * 320) {
                at[0].stand(x, y, z, b.sinks * 40, b.size * (1.5f - k) * Math.min(1, k * 5));
                stage.add(cube(), b.colour, 0, at, 1, x, y, z, 0.3f);
            }
        }
        for (Bit b : all) {
            float x = (float) (b.x - cx);
            float y = (float) (b.y - cy);
            float z = (float) (b.z - cz);
            if (x * x + y * y + z * z > 60 * 60) {
                continue;
            }
            at[0].stand(x, y, z, b.left * 3, b.size * Math.min(1, b.left * 4));
            stage.add(cube(), b.colour, 0, at, 1, x, y, z, 0.1f);
        }
    }

    /** An eye that a light falls into. */
    void shine(Stage stage, float x, float y, float z, float far) {
        // It grows a little with how far off it is, or nobody would see it.
        at[0].stand(x, y, z, 0, 0.022f + far * 0.0016f);
        stage.add(cube(), SHINE, 0, at, 1, x, y, z, 0.3f);
    }
}
