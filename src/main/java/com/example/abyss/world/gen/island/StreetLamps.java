package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.island.IslandSites.Spot;
import com.example.abyss.world.gen.island.TownGround.Site;
import com.example.abyss.world.gen.island.TownPlan.Plot;
import com.example.abyss.world.gen.island.TownPlan.Street;
import com.example.abyss.world.voxel.VoxelType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lanterns on posts along every street of the town and the port, the path between them and the paths to the lifts, now on one side, now on the
 * other. Somebody goes round and lights them ({@code life.TownLamps}); here they are only put up. Read-only once made.
 */
final class StreetLamps implements java.io.Serializable {

    /** Which way a lantern stands on: whoever lights them has a round for each. */
    enum Way {TOWN, PORT, ROAD, LIFT}

    /** A post, and which street it is on, by number among those of its way, and how far along. */
    record Post(Way way, int street, double along, Site site) implements java.io.Serializable {
    }

    /** Blocks from one to the next, by {@link Way}; and the least there are between any two. */
    private static final double[] EVERY = {21, 20, 34, 24};
    private static final double APART = 13;
    /** Cubes of the post that are in the ground. */
    private static final int ROOTS = 2;

    private static final Map<Integer, Model> DRAWN = new ConcurrentHashMap<>();

    final List<Post> posts = new ArrayList<>();
    /** The same by the chunk column they stand in, and those round it. */
    private final Map<Long, List<Site>> near = new HashMap<>();

    /** Finds the surface somebody stands on in a column, in quarter blocks, or {@link TownGround#NONE} where no post may be. */
    interface Foot {
        int at(int x, int z);
    }

    StreetLamps(TownPlan.Plan plan, Road road, List<Lift> lifts, Foot foot) {
        int k = 0;
        for (Street s : plan.town().streets()) {
            line(Way.TOWN, k++, points(s.path()), s.width(), foot);
        }
        k = 0;
        for (Street s : plan.port().streets()) {
            line(Way.PORT, k++, points(s.path()), s.width(), foot);
        }
        k = 0;
        for (Lift l : lifts) {
            line(Way.LIFT, k++, points(l.road), Road.WIDTH, foot);
        }
        line(Way.ROAD, 0, points(road), Road.WIDTH, foot);
        for (Post p : posts) {
            Plot at = p.site.plot();
            for (int j = at.z() - 2 >> 5; j <= at.z() + 2 >> 5; j++) {
                for (int i = at.x() - 2 >> 5; i <= at.x() + 2 >> 5; i++) {
                    near.computeIfAbsent(key(i, j), q -> new ArrayList<>()).add(p.site);
                }
            }
        }
    }

    private static long key(int cx, int cz) {
        return (long) cx << 32 | cz & 0xFFFFFFFFL;
    }

    /** Those that may reach into a square of blocks. */
    List<Site> in(int x, int z, int span) {
        if (span <= 32 && (x & 31) == 0 && (z & 31) == 0) {
            return near.getOrDefault(key(x >> 5, z >> 5), List.of());
        }
        List<Site> out = new ArrayList<>();
        for (Post p : posts) {
            Plot at = p.site.plot();
            if (at.x() + 3 >= x && at.z() + 3 >= z && at.x() - 3 <= x + span && at.z() - 3 <= z + span) {
                out.add(p.site);
            }
        }
        return out;
    }

    private static List<double[]> points(List<Spot> path) {
        return path.stream().map(s -> new double[]{s.x() + 0.5, s.z() + 0.5}).toList();
    }

    private static List<double[]> points(Road r) {
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < r.x.length; i++) {
            out.add(new double[]{r.x[i], r.z[i]});
        }
        return out;
    }

    private void line(Way way, int number, List<double[]> path, int width, Foot foot) {
        double every = EVERY[way.ordinal()];
        double next = every * 0.4;
        double run = 0;
        int side = (number & 1) == 0 ? 1 : -1;
        for (int i = 1; i < path.size(); i++) {
            double[] a = path.get(i - 1);
            double[] b = path.get(i);
            double d = Math.hypot(b[0] - a[0], b[1] - a[1]);
            if (d < 1e-6) {
                continue;
            }
            double ux = (b[0] - a[0]) / d;
            double uz = (b[1] - a[1]) / d;
            while (next <= run + d) {
                double t = next - run;
                // Where one can't stand another may, a step or two on, or across.
                if (stand(way, number, next, a[0] + ux * t, a[1] + uz * t, ux, uz, side, width, foot, path)
                        || stand(way, number, next, a[0] + ux * t, a[1] + uz * t, ux, uz, -side, width, foot, path)) {
                    side = -side;
                    next += every;
                } else {
                    next += 2;
                }
            }
            run += d;
        }
    }

    private boolean stand(Way way, int number, double along, double x, double z, double ux, double uz, int side, int width, Foot foot, List<double[]> path) {
        for (double off = width / 2.0 + 1; off >= width / 2.0 - 0.5; off -= 0.5) {
            int px = (int) Math.floor(x - uz * side * off);
            int pz = (int) Math.floor(z + ux * side * off);
            int at = foot.at(px, pz);
            int street = foot.at((int) Math.floor(x), (int) Math.floor(z));
            if (at == TownGround.NONE || street == TownGround.NONE || Math.abs(at - street) > 6) {
                continue;
            }
            for (Post p : posts) {
                if (Math.hypot(p.site.plot().x() - px, p.site.plot().z() - pz) < APART) {
                    return false;
                }
            }
            // Its arm reaches over the way.
            double ax = uz * side;
            double az = -ux * side;
            int arm = Math.abs(ax) > Math.abs(az) ? ax > 0 ? 0 : 2 : az > 0 ? 1 : 3;
            // Neither the post nor what hangs from it in the middle of the way, where that bends back round it.
            double lampX = px + 0.4 + (arm == 0 ? 0.75 : arm == 2 ? -0.75 : 0);
            double lampZ = pz + 0.4 + (arm == 1 ? 0.75 : arm == 3 ? -0.75 : 0);
            if (path.stream().anyMatch(q -> Math.hypot(q[0] - lampX, q[1] - lampZ) < 1.1 || Math.hypot(q[0] - px - 0.4, q[1] - pz - 0.4) < 1.3)) {
                continue;
            }
            int h = IslandShape.mix(px, pz, 53) >>> 7;
            int look = arm | (h & 3) << 2;
            int floor = Math.floorDiv(at, 4) - 1 - ROOTS;
            Plot plot = new Plot(null, TownPlan.Age.PLANK, px, pz, 1, 1, floor, floor, floor, 0, -1);
            posts.add(new Post(way, number, along, new Site(plot, floor, 0, DRAWN.computeIfAbsent(look << 2 | Math.floorMod(at, 4), StreetLamps::draw), false)));
            return true;
        }
        return false;
    }

    /** A post with an arm, a lantern of iron hung from it with the flame inside. Some are taller, some lean on a stone. */
    private static Model draw(int look) {
        int up = look & 3;
        int arm = look >> 2 & 3;
        int kind = look >> 4 & 3;
        Model m = new Model(1, 1, ROOTS + 5);
        int dx = arm == 0 ? 1 : arm == 2 ? -1 : 0;
        int dz = arm == 1 ? 1 : arm == 3 ? -1 : 0;
        int foot = ROOTS * 4 + up;
        int top = foot + 12 + (kind == 1 ? 1 : 0);
        int x = 1;
        int z = 1;
        m.box(x, 0, z, x, top, z, VoxelType.TIMBER);
        if (kind != 2) {
            m.box(x, 0, z, x + 1, foot + (kind == 0 ? 1 : 0), z + 1, kind == 3 ? VoxelType.COBBLE : VoxelType.TIMBER);
        }
        m.box(Math.min(x, x + 3 * dx), top, Math.min(z, z + 3 * dz), Math.max(x, x + 3 * dx), top, Math.max(z, z + 3 * dz), VoxelType.TIMBER);
        m.set(x + dx, top - 1, z + dz, VoxelType.TIMBER);
        int cx = x + 3 * dx;
        int cz = z + 3 * dz;
        m.box(cx - 1, top - 1, cz - 1, cx + 1, top - 1, cz + 1, VoxelType.IRON);
        m.box(cx, top - 3, cz, cx, top - 2, cz, VoxelType.LAMP);
        m.box(cx - 1, top - 4, cz - 1, cx + 1, top - 4, cz + 1, (a, y, c) -> a == cx || c == cz ? VoxelType.IRON : null);
        m.burn(Buildings.Flame.POST, cx, top - 3, cz, cx, top - 2, cz);
        return m.finish();
    }
}
