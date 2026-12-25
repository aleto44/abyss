package com.example.abyss.art;

import com.example.abyss.life.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** What a loud call comes back from: tiny cubes that light up on the walls round whoever called, the near ones first, and on whoever stands there; and go out again. */
public final class Echo implements Going {

    /** How fast it goes out, in blocks a second: far slower than sound, so that it can be seen going. */
    private static final double FAST = 38;
    private static final float STAYS = 5;
    /** How many ways it is listened to every tick, until all of them are. */
    private static final int AT_ONCE = 560;

    private record Spot(double x, double y, double z, double far, float size) {
    }

    private final Field field;
    private final double x;
    private final double y;
    private final double z;
    private final double most;
    private final int ways;
    private final double off;
    private final Random random;
    private int heard;
    /** What it came back from, by how far off that is: the near walls are brighter. */
    private final List<List<Spot>> walls = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
    private final Dots[] pale = {new Dots(0xd8efe6, 0.4f), new Dots(0x8fbfc4, 0.26f), new Dots(0x55899a, 0.2f)};
    private final List<Spot> alive = new ArrayList<>();
    private final Dots warm = new Dots(0xffb765, 0.6f);
    private float t;

    /** @param far how far it carries that anything comes back, in blocks */
    public Echo(Field field, User by, double far) {
        this.field = field;
        x = by.x();
        y = by.y() + by.eyes();
        z = by.z();
        most = far;
        ways = (int) (3400 + far * 130);
        random = new Random(Double.doubleToLongBits(x * 31 + z));
        off = random.nextDouble() * 6;
        for (Being b : field.near(x, y, z, far)) {
            if (b.self() == by.self() || b.dead()) {
                continue;
            }
            for (int i = 0; i < 70; i++) {
                double a = random.nextDouble() * 2 * Math.PI;
                double up = 0.04 + 0.94 * random.nextDouble();
                double wide = b.wide() * (0.75 + 0.35 * random.nextDouble());
                alive.add(new Spot(b.x() + Math.cos(a) * wide, b.y() + up * b.tall(), b.z() + Math.sin(a) * wide, b.distance(x, y, z), 0.035f));
            }
        }
        listens();
    }

    /** Nearly evenly all round, but in no order: what stands there is seen by where the cubes stop. */
    private void listens() {
        double turn = Math.PI * (3 - Math.sqrt(5));
        double apart = Math.sqrt(4 * Math.PI / ways);
        for (int n = Math.min(ways, heard + AT_ONCE); heard < n; heard++) {
            // In leaps, so that some from all round are there at once.
            int i = (int) ((heard * 1597L) % ways);
            double up = Math.clamp(1 - 2 * (i + 0.5) / ways + (random.nextDouble() - 0.5) * 2.4 * apart, -1.0, 1.0);
            double level = Math.sqrt(Math.max(0, 1 - up * up));
            double a = i * turn + off + (random.nextDouble() - 0.5) * 2.4 * apart / Math.max(0.05, level);
            float[] d = {(float) (Math.cos(a) * level), (float) up, (float) (Math.sin(a) * level)};
            double at = field.free(x, y, z, d, most);
            // As many to a block close by as further off, or their own feet would be all there is to see.
            if (at < most - 0.05 && random.nextDouble() < Math.max(0.06, at * at / 36)) {
                walls.get(at < most * 0.28 ? 0 : at < most * 0.6 ? 1 : 2).add(new Spot(x + d[0] * (at - 0.02), y + d[1] * (at - 0.02), z + d[2] * (at - 0.02), at, (float) (0.02 + 0.0026 * at) * (0.7f + 0.6f * random.nextFloat())));
            }
        }
    }

    /** How many places it came back from: walls, and whoever is alive. */
    public int[] found() {
        return new int[]{walls.stream().mapToInt(List::size).sum(), alive.size()};
    }

    @Override
    public boolean tick(float dt) {
        t += dt;
        listens();
        return t < STAYS + most / FAST;
    }

    @Override
    public void show(Stage stage, double cx, double cy, double cz, double time) {
        for (int i = 0; i < pale.length; i++) {
            draw(stage, walls.get(i), pale[i], cx, cy, cz, 1);
        }
        draw(stage, alive, warm, cx, cy, cz, 1.15f);
    }

    private void draw(Stage stage, List<Spot> all, Dots with, double cx, double cy, double cz, float lasts) {
        with.begin(stage);
        for (Spot s : all) {
            double since = t - s.far / FAST;
            if (since <= 0 || since > STAYS * lasts) {
                continue;
            }
            float big = (float) (Math.min(1, since * 9) * (1 + 0.8 * Math.exp(-since * 6)) * Math.min(1, (STAYS * lasts - since) * 0.6));
            with.dot(s.x - cx, s.y - cy, s.z - cz, s.size * big);
        }
        with.end();
    }
}
