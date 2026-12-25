package com.example.abyss.art;

import com.example.abyss.item.Item;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Water;
import com.example.abyss.sound.Sound;

import java.util.List;

/** The water as it comes out of an upward bucket: narrow at the rim, wide a man's height over it, and falling off to all sides at the top. */
public final class Jet {

    /** How far over the bucket's foot the water is as wide as it gets, in blocks: from there on it is {@link Water#column}. */
    public static final double OPENS = 2.1;
    private static final double WIDE = 1.1;
    private static final double MOUTH = 0.24;
    private static final int STREAKS = 260;
    private static final Dots DEEP = new Dots(0x4d93b8, 0.12f);
    private static final Dots WHITE = new Dots(0xd8ecf2, 0.3f);

    private Jet() {
    }

    /** @param tall how high it goes from the bucket's foot */
    public static void show(Stage stage, double x, double y, double z, double tall, double time) {
        double rim = Water.RIM * 0.8;
        double top = Math.min(tall, OPENS + 0.5);
        DEEP.begin(stage);
        WHITE.begin(stage);
        for (int i = 0; i < STREAKS; i++) {
            double t = time * (2.7 + 0.6 * Sculpt.hash(i, 1, 57)) + Sculpt.hash(i, 2, 57); // as fast as the water over it
            double u = t - Math.floor(t);
            int n = (int) Math.floor(t) % 97;
            double h = rim + (top - rim) * u;
            double k = Math.clamp((h - rim) / (OPENS - rim), 0, 1);
            double r = MOUTH + (WIDE - MOUTH) * k * k * (3 - 2 * k);
            double a = Sculpt.hash(i, n, 58) * 6.283 + h * 1.1;
            double out = r * Math.sqrt(0.15 + 0.85 * Sculpt.hash(i, n, 59));
            boolean white = Sculpt.hash(i, n, 60) < 0.3f;
            (white ? WHITE : DEEP).dot(x + Math.cos(a) * out, y + h, z + Math.sin(a) * out, (float) ((white ? 0.06 : 0.1) + 0.05 * k), 0);
        }
        // What misses goes over the rim, like any other water; and up there it falls off to all sides.
        for (int i = 0; i < 26; i++) {
            spills(i, time, 1.5, x, y + rim + 0.1, z, 0.22, 0.9 + 0.7 * Sculpt.hash(i, 3, 61), 1.6, rim + 0.1, 0.035f);
        }
        for (int i = 0; i < 90; i++) {
            spills(i + 40, time, 1.1, x, y + tall - 0.1, z, 0.5, 1.4 + 1.8 * Sculpt.hash(i, 4, 61), 2.6, 4, 0.075f);
        }
        DEEP.end();
        WHITE.end();
    }

    private static void spills(int i, double time, double often, double x, double y, double z, double from, double out, double up, double falls, float size) {
        double t = time * often + Sculpt.hash(i, 5, 62);
        double u = (t - Math.floor(t)) / often;
        int n = (int) Math.floor(t) % 97;
        double a = Sculpt.hash(i, n, 63) * 6.283;
        double v = up * (0.6 + 0.8 * Sculpt.hash(i, n, 64));
        double h = v * u - 9 * u * u;
        if (h > -falls) {
            (i % 3 == 0 ? WHITE : DEEP).dot(x + Math.cos(a) * (from + out * u), y + h, z + Math.sin(a) * (from + out * u), size * (float) Math.min(1, (falls + h) * 6 + 0.4));
        }
    }

    /** The bucket on its way up to whoever drew it after them. */
    public static final class Comes implements Going {

        private final Field field;
        private final User whose;
        private final Item item;
        private double x;
        private double y;
        private double z;
        private final float yaw;
        private double fast = 3;
        private double t;
        private boolean done;

        public Comes(Field field, User whose, Item item, double x, double y, double z, float yaw) {
            this.field = field;
            this.whose = whose;
            this.item = item;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
        }

        @Override
        public boolean tick(float dt) {
            t += dt;
            fast = Math.min(40, fast + 45 * dt);
            double[] h = whose.hand();
            double up = Math.min(fast * dt, Math.max(0, h[1] - 0.3 - y));
            y += up;
            double d = Math.sqrt((h[0] - x) * (h[0] - x) + (h[1] - y) * (h[1] - y) + (h[2] - z) * (h[2] - z));
            if (h[1] - y < 2.5 || t > 4) {
                double k = Math.min(1, fast * dt / Math.max(0.01, d));
                x += (h[0] - x) * k;
                y += (h[1] - y) * k;
                z += (h[2] - z) * k;
            }
            if (d < 0.5 || t > 6 || !whose.there()) {
                done = true;
                if (!whose.there() || !whose.gets(item)) {
                    field.drop(item, x, y, z, 0, 0, 0);
                }
                field.heard(Sound.PLOP, x, y, z, 0.7f, 1);
                return false;
            }
            return true;
        }

        @Override
        public void show(Stage stage, double cx, double cy, double cz, double time) {
            Water.bucket(stage, (float) (x - cx), (float) (y - cy), (float) (z - cz), yaw + (float) t * 5, 0, 1);
            WHITE.begin(stage);
            for (int i = 0; i < 24; i++) {
                double a = i * 2.4 + t * 6;
                double r = 0.15 + 0.2 * Sculpt.hash(i, 1, 65);
                WHITE.dot(x + Math.cos(a) * r - cx, y - 0.05 - i * 0.07 - cy, z + Math.sin(a) * r - cz, 0.05f * (1 - i / 26f));
            }
            WHITE.end();
        }

        @Override
        public void ends() {
            if (!done) {
                field.drop(item, x, y, z, 0, 0, 0);
            }
        }

        @Override
        public List<Item> out() {
            return done ? List.of() : List.of(item);
        }
    }
}
