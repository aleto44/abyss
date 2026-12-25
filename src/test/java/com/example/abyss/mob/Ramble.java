package com.example.abyss.mob;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Lying;
import com.example.abyss.life.Footing;
import com.example.abyss.life.Life;
import com.example.abyss.sound.Noises;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.island.IslandShape;
import com.example.abyss.world.voxel.VoxelData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.IntStream;

/**
 * Somebody walks along one ledge of the real abyss for hours, lamp in hand, and looks at nothing: whatever lives there meets them as it would. It counts
 * what must not happen (creatures in the rock, on air, stuck, falling to their deaths by themselves) and what does.
 */
public final class Ramble implements Keeper {

    private static final int S = Chunk.SIZE;
    private static final int WIDE = 5;
    private static final int HIGH = 2;

    private final World world = new World();
    private final Noises noises = new Noises();
    public final Pit pit;
    private final Arena.Somebody one = new Arena.Somebody();
    private final Lying lying = new Lying(k -> new double[]{0.3, 0.3});
    private final Set<Long> there = new HashSet<>();
    private final ThreadLocal<ProceduralGenerator> generators;
    private final IslandShape shape;
    private final Map<Long, Float> open = new HashMap<>();
    private double now;
    private double age;

    public final Map<String, Integer> odd = new TreeMap<>();
    public final Map<String, Integer> seen = new TreeMap<>();
    public final Map<String, Integer> hits = new TreeMap<>();
    public final List<String> told = new ArrayList<>();
    /** What those within 30 of the walker did, in half seconds. */
    public final Map<String, Integer> does = new TreeMap<>();
    /** Where they were, once a minute. */
    public final List<String> path = new ArrayList<>();
    public float hurt;
    public int most;
    /** ... within 30 blocks of them. */
    public int mostNear;
    public double worked;
    private final Map<String, double[]> where = new HashMap<>();

    public Ramble(long seed) {
        generators = ThreadLocal.withInitial(() -> new ProceduralGenerator(seed));
        generators.get(); // the seed's water is worked out before all threads want it: they would wait for it, and it for a free thread
        shape = new IslandShape(seed);
        pit = new Pit(seed, noises);
        pit.keep(world, this);
        pit.joins(one);
    }

    /** Chunks as far as creatures are about; what is behind goes. */
    private void loads() {
        int cx = Math.floorDiv((int) one.x, S);
        int cy = Math.floorDiv((int) one.y, S);
        int cz = Math.floorDiv((int) one.z, S);
        List<int[]> need = new ArrayList<>();
        for (int x = cx - WIDE; x <= cx + WIDE; x++) {
            for (int z = cz - WIDE; z <= cz + WIDE; z++) {
                for (int y = cy - HIGH; y <= cy + HIGH; y++) {
                    if (there.add((long) x << 42 ^ (long) (y & 0xFFFFF) << 21 ^ z & 0x1FFFFF)) {
                        need.add(new int[]{x, y, z});
                    }
                }
            }
        }
        IntStream.range(0, need.size()).parallel().mapToObj(i -> {
            int[] c = need.get(i);
            VoxelData made = generators.get().generateChunk(c[0], c[1], c[2]);
            return Chunk.fromBlocks(c[0], c[1], c[2], made.getBlocks(), made.fine().finish(made.getBlocks()));
        }).toList().forEach(world::putChunk);
    }

    /**
     * @param level   which ledge, from the top
     * @param at      where on it, radians
     * @param seconds for how long
     * @param from    the hour it is at first
     */
    public void walk(int level, double at, double seconds, double from) {
        float[] ledge = new float[2];
        at = there(level, at, ledge);
        double[] p = place(level, at, ledge);
        one.x = p[0];
        one.y = p[1];
        one.z = p[2];
        for (double t = 0; t < 2400; t += 5) {
            if (Math.abs(Day.hourOf(t) - from) < 0.06) {
                now = t;
            }
        }
        loads();
        double g = Footing.ground(world, one.x, one.y, one.z, 12, 40);
        one.y = Double.isNaN(g) ? one.y : g;
        double a = at;
        double step = 0;
        double[] to = place(level, a, ledge);
        int stuck = 0;
        long steps = Math.round(seconds * 60);
        for (long i = 0; i < steps; i++) {
            age += 1 / 60.0;
            now += 1 / 60.0;
            boolean pause = (int) (age / 23) % 4 == 3;
            boolean run = (int) (age / 31) % 5 == 2;
            double far = Math.hypot(to[0] - one.x, to[2] - one.z);
            if (!pause) {
                stuck++;
            }
            if (far < 2) {
                a += 7 / Math.hypot(one.x, one.z);
                double on = there(level, a, ledge);
                to = place(level, on, ledge);
                if (on != a) { // the ledge ends here: on to the next stretch of it
                    a = on;
                    one.x = to[0];
                    one.z = to[2];
                    loads();
                    double under = Footing.ground(world, one.x, to[1], one.z, 14, 40);
                    one.y = Double.isNaN(under) ? to[1] : under;
                }
                stuck = 0;
            }
            double yaw = Math.atan2(to[2] - one.z, to[0] - one.x);
            double fast = pause ? 0 : run ? 7 : 4.3;
            one.vx = one.vz = 0;
            if (!pause) {
                for (double off : new double[]{0, 0.5, -0.5, 1, -1, 1.6, -1.6}) {
                    double nx = one.x + Math.cos(yaw + off) * fast / 60;
                    double nz = one.z + Math.sin(yaw + off) * fast / 60;
                    double h = Footing.ground(world, nx + Math.cos(yaw + off) * 0.4, one.y, nz + Math.sin(yaw + off) * 0.4, 1, 3);
                    if (!Double.isNaN(h)) {
                        one.vx = Math.cos(yaw + off) * fast;
                        one.vz = Math.sin(yaw + off) * fast;
                        one.x = nx;
                        one.z = nz;
                        double under = Footing.ground(world, nx, one.y, nz, 1, 3);
                        one.y = Double.isNaN(under) ? one.y : under;
                        break;
                    }
                }
                if (stuck > 240) { // over whatever is in the way
                    stuck = 0;
                    one.x = to[0];
                    one.z = to[2];
                    double under = Footing.ground(world, one.x, to[1], one.z, 14, 40);
                    one.y = Double.isNaN(under) ? to[1] : under;
                }
                one.yaw = yaw;
                step += fast / 60;
                if (step > 1.6) {
                    step = 0;
                    noises.add(Sound.STEP_STONE, one.x, one.y, one.z, run ? 0.85f : 0.6f, age);
                }
            }
            if (i % 60 == 0) {
                loads();
                open.clear();
            }
            float day = Day.light(now);
            one.glare = Day.isNight(now) ? 30 : 0;
            one.lit = Math.min(1, day + 0.5f);
            if ((int) (age / 97) % 3 == 2) {
                one.hand = null; // now and then without a light
            } else if (one.hand == null && i % 1800 == 0) {
                one.hand = new Item(Kind.LAMP);
            }
            one.glare = one.hand == null ? 0 : one.glare;
            float was = one.hurt;
            lying.tick(world, 1 / 60f, one.x, one.y, one.z, null, 0);
            long t0 = System.nanoTime();
            pit.tick(1 / 60f, now, age);
            worked += (System.nanoTime() - t0) / 1e6;
            if (one.hurt > was) {
                hurt += one.hurt - was;
                Mob by = null;
                for (Mob m : pit.mobs()) {
                    by = by == null || m.away(one) < by.away(one) ? m : by;
                }
                String who = by == null ? "?" : by.home.kind().name();
                hits.merge(who, 1, Integer::sum);
                told.add(String.format(Locale.ROOT, "%.0fs %.1fh %s %.2f", age, Day.hourOf(now), who, one.hurt - was));
            }
            if (i % 3600 == 0) {
                path.add(String.format(Locale.ROOT, "%.0f/%.0f/%.0f", one.x, one.y, one.z));
            }
            if (i % 30 == 0) {
                looks();
            }
        }
    }

    /** The next place on from there where the ledge is one: it comes and goes. */
    private double there(int level, double a, float[] ledge) {
        for (int i = 0; i < 700; i++) {
            place(level, a, ledge);
            if (ledge[0] >= 12) {
                return a;
            }
            a += 0.02;
        }
        throw new IllegalStateException("no ledge at level " + level);
    }

    private double[] place(int level, double a, float[] ledge) {
        float dx = (float) Math.cos(a);
        float dz = (float) Math.sin(a);
        float p = shape.pitRadius(dx, dz);
        shape.ledge(level, (float) a, dx, dz, p, ledge);
        double r = IslandShape.wallRadius((int) ledge[1], p) - ledge[0] * 0.45;
        return new double[]{dx * r, ledge[1] + 1, dz * r};
    }

    private void looks() {
        most = Math.max(most, pit.mobs().size());
        mostNear = Math.max(mostNear, (int) pit.mobs().stream().filter(m -> m.away(one) < 30).count());
        for (Mob m : pit.mobs()) {
            String k = m.home.kind().name();
            String id = m.home.key() + "/" + m.slot;
            if (where.putIfAbsent(id, new double[]{m.x, m.y, m.z, 0}) == null) {
                seen.merge(k, 1, Integer::sum);
            }
            if (pit.missing(m.x, m.y, m.z)) {
                continue;
            }
            if (m.dead) {
                if (where.get(id)[3] == 0) {
                    where.get(id)[3] = 1;
                    note(k + " died", m);
                }
                continue;
            }
            if (m.y > 0) {
                note(k + " in town", m);
            }
            if (m.away(one) < 30) {
                does.merge(k + " " + m.doing(), 1, Integer::sum);
            }
            if (m.wings) {
                continue;
            }
            if (pit.blocked(m.x, m.y + 1.05, m.z)) {
                note(k + " in the rock", m);
            }
            if (!m.falls && Double.isNaN(Footing.ground(world, m.x, m.y, m.z, 1, 1))) {
                note(k + " on air", m);
            }
            if (m.stuckFor > 5) {
                note(k + " stuck", m);
            }
            if (Math.abs(m.y - m.home.y()) > 14) {
                note(k + " far below", m);
            }
        }
    }

    private void note(String what, Mob m) {
        if (odd.merge(what, 1, Integer::sum) <= 2) {
            StringBuilder round = new StringBuilder();
            for (int dy = 3; dy >= -2; dy--) {
                round.append(' ').append(world.getBlock((int) Math.floor(m.x), (int) Math.floor(m.y) + dy, (int) Math.floor(m.z)));
            }
            told.add(String.format(Locale.ROOT, "%.0fs %s at %.2f %.2f %.2f (%s), home %.0f %.0f %.0f, falls %b hurt %.0f, column%s", age, what, m.x, m.y, m.z, m.doing(),
                    m.home.x(), m.home.y(), m.home.z(), m.falls, m.hurt, round));
        }
    }

    @Override
    public float lit(double x, double y, double z) {
        long key = (long) x << 40 ^ (long) y << 20 ^ (long) z;
        float sky = open.computeIfAbsent(key, k -> Life.open(world, x, y, z));
        float near = one.hand != null && Math.hypot(x - one.x, z - one.z) < 12 && Math.abs(y - one.y) < 6 ? 0.4f : 0;
        return Math.min(1, Day.light(now) * (0.25f + 0.75f * sky) + near);
    }

    @Override
    public boolean kept(double x, double y, double z) {
        return false;
    }

    @Override
    public boolean safe(double x, double y, double z) {
        return false;
    }

    @Override
    public boolean roped(double x, double y, double z) {
        return false;
    }

    @Override
    public void sound(Sound s, double x, double y, double z, float loud, float pitch) {
        noises.add(s, x, y, z, loud, age);
    }

    @Override
    public Loose drop(Item item, double x, double y, double z, float vx, float vy, float vz) {
        return lying.drop(item, x, y, z, 0, vx, vy, vz, age);
    }

    @Override
    public List<Loose> lying() {
        return lying.all();
    }

    @Override
    public boolean take(Loose l) {
        return lying.take(l);
    }

    @Override
    public List<Bait> burning(double x, double y, double z, double within) {
        return List.of();
    }
}
