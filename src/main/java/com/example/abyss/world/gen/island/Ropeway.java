package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.island.IslandSites.Spot;
import com.example.abyss.world.gen.island.IslandSites.Tower;
import com.example.abyss.world.gen.island.TownGround.Site;
import com.example.abyss.world.gen.island.TownPlan.Plot;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The ropeway from the port over the crater wall to the town: an endless rope round a wheel in each
 * station, held up by timber towers, one side running each way, with crates hung on it. People turn it, by
 * walking the bars under the wheels round. {@link TownPlan} says where the towers stand, once it knows where
 * the stations are.
 * <p>
 * The towers are {@link Site}s, stamped like buildings; the rope is quarter-block
 * cubes, kept by the chunk they are in, with the ropes of the {@link Lift}s among them. The crates move, and are no part of the world's
 * blocks: where each is, is a matter of the time ({@link Line}). Read-only once made.
 */
final class Ropeway implements java.io.Serializable {

    /** From the middle of the line to each side of the rope: the radius of the wheels. */
    static final float SIDE = 3.5f;
    /** How much higher it leaves a station than it goes round the wheel there: over what is in the street. */
    static final float RISE = 1;
    /** Blocks of rope between crates, about. */
    static final int CRATES = 46;
    /** Blocks a second between two stops: as fast as the crew walks the bars round. */
    static final float SPEED = 2.2f;
    /** Blocks between the points of the {@link #loop}. */
    private static final float POINTS = 1.5f;
    /** How far a tower's legs go into the ground, which may be steep. */
    private static final int ROOTS = 8;
    /** Blocks a tower's model is across, and the directions it is drawn in. */
    private static final int ACROSS = 12;
    private static final int TURNS = 16;

    /** Towers, as sites of their own: over the ground they stop at it. */
    final List<Site> towers = new ArrayList<>();
    /** By chunk ({@link #key}): block index << 6 | cube in the block, and 21 bits up, the material. */
    private final Map<Long, int[]> cubes = new HashMap<>();
    private final Map<Long, Integer> used = new HashMap<>();

    /** The lowest the crates hang by squares of {@value #SQUARE} blocks, wherever a tree could reach them. */
    private final Map<Long, Float> lowest = new HashMap<>();
    private static final int SQUARE = 4;
    /** Blocks from the ground to a tall tree's top, and out from its trunk to where its crown ends with a crate's half beside it. */
    private static final int TREE = 24;
    private static final int CROWN = 7;

    /** The rope as crates go round on it, or null without a ropeway. */
    Line line;

    /** From the town's station to the port's; without them, or a way between, there is only what the lifts have. */
    Ropeway(TownPlan.Plan plan, TownGround town, TownGround port, List<Lift> lifts) {
        for (Lift l : lifts) {
            towers.addAll(l.stations);
            hang(l);
        }
        join(plan, town, port);
        cubes.replaceAll((k, list) -> Arrays.copyOf(list, used.get(k)));
    }

    private void join(TownPlan.Plan plan, TownGround town, TownGround port) {
        Site a = station(town);
        Site b = station(port);
        if (line(plan).isEmpty() || a == null || b == null) {
            return;
        }
        List<Tower> line = line(plan);
        // Along the middle: a wheel, the end of its roof, the towers, the other roof, the other wheel.
        List<float[]> middle = new ArrayList<>();
        Spot pass = plan.site().pass();
        middle.add(wheel(a));
        middle.add(roof(a, pass));
        for (Tower t : line) {
            middle.add(new float[]{t.foot().x() + 0.5f, t.top(), t.foot().z() + 0.5f});
        }
        middle.add(roof(b, pass));
        middle.add(wheel(b));
        float[][] left = side(middle, 1);
        float[][] right = side(middle, -1);
        for (int i = 0; i < line.size(); i++) {
            float[] l = left[i + 2];
            float[] r = right[i + 2];
            towers.add(tower(line.get(i), Math.atan2(l[2] - r[2], l[0] - r[0])));
        }
        List<float[]> loop = new ArrayList<>();
        // Up from the port on the right, round the town's wheel, and back down on the left.
        List<float[]> up = hang(right).reversed();
        loop.addAll(up);
        round(loop, middle.getFirst(), right[0]);
        int turned = loop.size();
        loop.addAll(hang(left));
        round(loop, middle.getLast(), left[left.length - 1]);
        this.line = new Line(loop, up.size(), turned);
        for (float[] p : loop) {
            for (int j = -CROWN; j <= CROWN; j += SQUARE - 1) {
                for (int i = -CROWN; i <= CROWN; i += SQUARE - 1) {
                    lowest.merge(square(p[0] + i, p[2] + j), p[1] - 6, Math::min);
                }
            }
        }
    }

    private static long square(double x, double z) {
        return Math.floorDiv((int) Math.floor(x), SQUARE) * 0x100000000L + Math.floorDiv((int) Math.floor(z), SQUARE);
    }

    /** Whether a tree on the ground here would grow into the way of the crates: they are cut down all along it. */
    boolean over(int x, int y, int z) {
        Float low = lowest.get(square(x, z));
        return low != null && y + TREE > low;
    }

    /** Half way round a wheel from a point on its rim, away from the line. */
    private static void round(List<float[]> loop, float[] wheel, float[] from) {
        float[] before = loop.get(loop.size() - 2);
        double a = Math.atan2(from[2] - wheel[2], from[0] - wheel[0]);
        // On in the direction it came.
        int way = (from[0] - wheel[0]) * (from[2] - before[2]) - (from[2] - wheel[2]) * (from[0] - before[0]) > 0 ? 1 : -1;
        for (int k = 1; k < 8; k++) {
            double b = a + way * Math.PI * k / 8;
            loop.add(new float[]{wheel[0] + SIDE * (float) Math.cos(b), wheel[1], wheel[2] + SIDE * (float) Math.sin(b)});
        }
    }

    /** The ropes of a lift, round both its wheels. */
    private void hang(Lift l) {
        for (int side = -1; side <= 1; side += 2) {
            float to = l.length - Lift.CAPSTAN;
            for (float s = Lift.CAPSTAN; s <= to; s += 0.1f) {
                cube(Math.floor(l.x(s, side * Lift.SIDE) * 4), Math.floor(l.rope(s) * 4), Math.floor(l.z(s, side * Lift.SIDE) * 4), VoxelType.DEADWOOD);
            }
        }
        for (int k = 0; k <= 120; k++) {
            double b = Math.PI * k / 120;
            for (int end = 0; end < 2; end++) {
                double s = end == 0 ? Lift.CAPSTAN - Lift.SIDE * Math.sin(b) : l.length - Lift.CAPSTAN + Lift.SIDE * Math.sin(b);
                double side = Lift.SIDE * Math.cos(b);
                cube(Math.floor(l.x(s, side) * 4), Math.floor(l.rope(s) * 4), Math.floor(l.z(s, side) * 4), VoxelType.DEADWOOD);
            }
        }
    }

    /**
     * The rope from end to end and back: points on it, and the crates that go round with it. They go up to the town first, then
     * back to the port.
     */
    static final class Line implements java.io.Serializable {
        final float[] x;
        final float[] y;
        final float[] z;
        /** How far along each point is, and last, how long the whole loop. */
        final float[] at;
        /** Where the way up to the town ends, and where the way back starts. */
        final float top;
        final float back;

        private Line(List<float[]> loop, int up, int turned) {
            int n = loop.size();
            x = new float[n + 1];
            y = new float[n + 1];
            z = new float[n + 1];
            at = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float[] p = loop.get(i % n);
                x[i] = p[0];
                y[i] = p[1];
                z[i] = p[2];
                at[i] = i == 0 ? 0 : at[i - 1] + (float) Math.sqrt((x[i] - x[i - 1]) * (x[i] - x[i - 1])
                        + (y[i] - y[i - 1]) * (y[i] - y[i - 1]) + (z[i] - z[i - 1]) * (z[i] - z[i - 1]));
            }
            top = at[up - 1];
            back = at[turned];
        }

        float length() {
            return at[at.length - 1];
        }

        /** The rope at a distance along: x, y, z, and the way it goes there, level. */
        void point(double s, double[] out) {
            int i = Arrays.binarySearch(at, (float) s);
            i = Math.clamp(i < 0 ? -i - 2 : i, 0, at.length - 2);
            double t = (s - at[i]) / Math.max(1e-3, at[i + 1] - at[i]);
            out[0] = x[i] + (x[i + 1] - x[i]) * t;
            out[1] = y[i] + (y[i + 1] - y[i]) * t;
            out[2] = z[i] + (z[i + 1] - z[i]) * t;
            out[3] = Math.atan2(z[i + 1] - z[i], x[i + 1] - x[i]);
        }
    }

    /** The towers from the town to the port, without the stations' ends; empty if either side has none. */
    static List<Tower> line(TownPlan.Plan plan) {
        List<Tower> up = plan.town().rope();
        List<Tower> down = plan.port().rope();
        if (up.isEmpty() || down.isEmpty()) {
            return List.of();
        }
        List<Tower> line = new ArrayList<>(up.subList(1, up.size() - 1));
        line.add(up.getLast().height() > down.getLast().height() ? up.getLast() : down.getLast());
        line.addAll(down.reversed().subList(1, down.size() - 1));
        return line;
    }

    private static Site station(TownGround g) {
        return g.sites.stream().filter(s -> s.plot().kind() == TownPlan.Kind.ROPE_STATION).findFirst().orElse(null);
    }

    private static float[] wheel(Site s) {
        return new float[]{(float) s.plot().middleX(), s.floor() + TownPlan.STATION_ROPE, (float) s.plot().middleZ()};
    }

    private static float[] roof(Site s, Spot towards) {
        Spot at = TownPlan.exit(s.plot(), towards, s.floor());
        return new float[]{at.x(), s.floor() + TownPlan.STATION_ROPE + RISE, at.z()};
    }

    /** One side of the rope: every point moved off the middle, square to the way through it. */
    private static float[][] side(List<float[]> middle, int sign) {
        float[][] out = new float[middle.size()][];
        for (int i = 0; i < out.length; i++) {
            float[] at = middle.get(i);
            // At a roof's end it still runs straight out of the station.
            float[] from = middle.get(i == 0 ? 0 : i == out.length - 2 ? i : i - 1);
            float[] to = middle.get(i == out.length - 1 ? i : i == 1 ? 1 : i + 1);
            double dx = to[0] - from[0];
            double dz = to[2] - from[2];
            if (i > 1 && i < out.length - 2) {
                double la = Math.hypot(at[0] - from[0], at[2] - from[2]);
                double lb = Math.hypot(to[0] - at[0], to[2] - at[2]);
                dx = (at[0] - from[0]) / la + (to[0] - at[0]) / lb;
                dz = (at[2] - from[2]) / la + (to[2] - at[2]) / lb;
            }
            double l = Math.hypot(dx, dz);
            out[i] = new float[]{(float) (at[0] - dz / l * SIDE * sign), at[1], (float) (at[2] + dx / l * SIDE * sign)};
        }
        return out;
    }

    /** Draws one side of the rope, sagging between the towers, and gives points along it. */
    private List<float[]> hang(float[][] line) {
        List<float[]> points = new ArrayList<>();
        points.add(line[0]);
        for (int i = 1; i < line.length; i++) {
            float[] a = line[i - 1];
            float[] b = line[i];
            float span = (float) Math.hypot(b[0] - a[0], b[2] - a[2]);
            float sag = i == 1 || i == line.length - 1 ? 0 : Math.min(3, span / 70);
            float length = (float) Math.hypot(span, b[1] - a[1]);
            int steps = (int) Math.ceil(length * 8);
            for (int k = 0; k <= steps; k++) {
                float t = k / (float) steps;
                float x = a[0] + (b[0] - a[0]) * t;
                float z = a[2] + (b[2] - a[2]) * t;
                float y = a[1] + (b[1] - a[1]) * t - 4 * sag * t * (1 - t);
                cube(Math.floor(x * 4), Math.floor(y * 4), Math.floor(z * 4), VoxelType.DEADWOOD);
            }
            int n = Math.max(1, Math.round(length / POINTS));
            for (int k = 1; k <= n; k++) {
                float t = k / (float) n;
                points.add(new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t - 4 * sag * t * (1 - t), a[2] + (b[2] - a[2]) * t});
            }
        }
        return points;
    }

    private void cube(double x, double y, double z, VoxelType type) {
        int cx = (int) x;
        int cy = (int) y;
        int cz = (int) z;
        int bx = cx >> 2;
        int by = cy >> 2;
        int bz = cz >> 2;
        long key = key(bx >> 5, by >> 5, bz >> 5);
        int packed = type.id() << 21 | ((by & 31) << 10 | (bz & 31) << 5 | bx & 31) << 6 | (cy & 3) << 4 | (cz & 3) << 2 | cx & 3;
        int[] list = cubes.computeIfAbsent(key, k -> new int[256]);
        int n = used.getOrDefault(key, 0);
        if (n > 0 && list[n - 1] == packed) {
            return;
        }
        if (n == list.length) {
            list = Arrays.copyOf(list, 2 * n);
            cubes.put(key, list);
        }
        list[n] = packed;
        used.put(key, n + 1);
    }

    static long key(int x, int y, int z) {
        return (x & 0x1FFFFFL) << 42 | (z & 0x1FFFFFL) << 21 | y & 0x1FFFFFL;
    }

    /** The chunk a key is of: x, y, z. */
    static int[] at(long key) {
        return new int[]{(int) (key << 1 >> 43), (int) (key << 43 >> 43), (int) (key << 22 >> 43)};
    }

    Map<Long, int[]> chunks() {
        return cubes;
    }

    /** The cubes of a chunk, or null. */
    int[] chunk(int x, int y, int z) {
        return cubes.get(key(x, y, z));
    }

    // ------------------------------------------------------------------ towers

    private static final Map<Integer, Model> DRAWN = new java.util.concurrent.ConcurrentHashMap<>();

    /** A tower whose arm points along an angle. */
    private static Site tower(Tower t, double arm) {
        int turn = Math.floorMod((int) Math.round(arm / Math.PI * TURNS), TURNS);
        Model m = DRAWN.computeIfAbsent(t.height() * TURNS + turn, k -> draw(t.height(), turn * Math.PI / TURNS));
        Plot p = new Plot(null, TownPlan.Age.PLANK, t.foot().x() - ACROSS / 2, t.foot().z() - ACROSS / 2, ACROSS, ACROSS,
                t.foot().y(), t.foot().y(), t.foot().y(), 0, -1);
        return new Site(p, t.foot().y() - 1 - ROOTS, 0, m, false);
    }

    /** Four legs leaning together, braced on every side, and an arm across the top with a roller under each rope. */
    private static Model draw(int height, double arm) {
        Model m = new Model(ACROSS, ACROSS, ROOTS + height + 2);
        int foot = ROOTS * 4;
        int top = foot + height * 4;
        float mid = ACROSS * 2 + 1.5f;
        float ax = (float) Math.cos(arm);
        float az = (float) Math.sin(arm);
        float wide = 5 + height * 0.18f;
        int bays = Math.max(1, Math.round(height / 6f));
        float[][] corner = new float[4][2];
        for (int k = 0; k < 4; k++) {
            float u = k == 0 || k == 3 ? 1 : -1;
            float v = k < 2 ? 1 : -1;
            corner[k] = new float[]{u * ax - v * az, u * az + v * ax};
        }
        for (int k = 0; k < 4; k++) {
            float[] c = corner[k];
            float[] d = corner[(k + 1) % 4];
            float under = wide + (wide - 3) * ROOTS / height;
            m.beam(mid + c[0] * under, 0, mid + c[1] * under, mid + c[0] * 3, top - 3, mid + c[1] * 3, 1.3f, VoxelType.TIMBER);
            for (int b = 0; b < bays; b++) {
                float y0 = foot + 3 + (top - 6f - foot) * b / bays;
                float y1 = foot + 3 + (top - 6f - foot) * (b + 1) / bays;
                float r0 = wide + (3 - wide) * (y0 - foot) / (top - foot);
                float r1 = wide + (3 - wide) * (y1 - foot) / (top - foot);
                // One brace a side, turned about from bay to bay, and a rail over it.
                float[] e = (b & 1) == 0 ? c : d;
                float[] f = (b & 1) == 0 ? d : c;
                m.beam(mid + e[0] * r0, y0, mid + e[1] * r0, mid + f[0] * r1, y1, mid + f[1] * r1, 0.8f, VoxelType.TIMBER);
                m.beam(mid + c[0] * r1, y1, mid + c[1] * r1, mid + d[0] * r1, y1, mid + d[1] * r1, 0.8f, VoxelType.TIMBER);
            }
        }
        float reach = SIDE * 4;
        m.beam(mid - ax * (reach + 2), top - 3, mid - az * (reach + 2), mid + ax * (reach + 2), top - 3, mid + az * (reach + 2), 1.3f, VoxelType.TIMBER);
        for (int s = -1; s <= 1; s += 2) {
            m.beam(mid + s * ax * 3, top - 11, mid + s * az * 3, mid + s * ax * 10, top - 4, mid + s * az * 10, 0.8f, VoxelType.TIMBER);
            m.beam(mid + s * ax * reach - az * 1.5f, top - 1, mid + s * az * reach + ax * 1.5f,
                    mid + s * ax * reach + az * 1.5f, top - 1, mid + s * az * reach - ax * 1.5f, 1f, VoxelType.IRON);
        }
        return m.finish();
    }
}
