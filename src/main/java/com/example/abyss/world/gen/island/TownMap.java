package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.island.IslandSites.Settlement;
import com.example.abyss.world.gen.island.IslandSites.Spot;
import com.example.abyss.world.gen.island.TownGround.Site;
import com.example.abyss.world.gen.island.TownPlan.Age;
import com.example.abyss.world.gen.island.TownPlan.Kind;
import com.example.abyss.world.gen.island.TownPlan.Plot;
import com.example.abyss.world.gen.island.TownPlan.Street;

import java.util.ArrayList;
import java.util.List;

/**
 * What those who live in the {@link Town} need to know of it: which buildings stand where and where in them the work is
 * done, the streets, the paths, and the ropeways with all that moves on them. Read-only.
 */
public final class TownMap {

    /**
     * A building or an open place. {@link #at} finds a spot in it by the measure it was drawn with ({@link Buildings}): quarter blocks along
     * its front, and back from it.
     *
     * @param y      what one stands on inside
     * @param inPort whether it is one of the port's
     */
    public record Building(Kind kind, Age age, int x, int y, int z, int width, int depth, int faceX, int faceZ, boolean mirrored, boolean inPort) {

        /** How long the front is, and how deep it goes, in quarter blocks. */
        public int front() {
            return (faceZ != 0 ? width : depth) * 4;
        }

        public int deep() {
            return (faceZ != 0 ? depth : width) * 4;
        }

        /** Where a spot is in the world: x and z. */
        public double[] at(double along, double back) {
            double u = mirrored ? front() - along : along;
            double cx = faceZ < 0 ? u : faceZ > 0 ? width * 4 - u : faceX < 0 ? back : width * 4 - back;
            double cz = faceZ < 0 ? back : faceZ > 0 ? depth * 4 - back : faceX < 0 ? u : u;
            return new double[]{x + cx / 4, z + cz / 4};
        }

        /** Which way one looks who faces along the front, or into the back, there: radians. */
        public double facing(double along, double back) {
            double[] a = at(0, 0);
            double[] b = at(along, back);
            return Math.atan2(b[1] - a[1], b[0] - a[0]);
        }

        /** Just outside the middle of the front. */
        public double[] door() {
            return at(front() / 2.0, -6);
        }
    }

    /** A path: x, the surface and z, a block or so between points. */
    public record Way(float[] x, float[] y, float[] z) {
    }

    /** The rope between town and port, and the crates that go round on it for ever: full up to the town, empty back. */
    public static final class Rope {
        private final Ropeway.Line line;
        private final int crates;
        private final double speed;
        /** Where on the loop a crate is furthest round the wheel, in the town's station and in the port's. */
        private final double town;
        private final double port;

        private Rope(Ropeway.Line line) {
            this.line = line;
            crates = line.crates;
            // The clock starts over every hour, and by then every crate must have come back to where it was.
            speed = Math.max(1, Math.round(3600 * Ropeway.SPEED / line.length())) * (double) line.length() / 3600;
            town = (line.top + line.back) / 2.0;
            port = line.length() - Math.PI * Ropeway.SIDE / 2;
        }

        public int crates() {
            return crates;
        }

        /** Seconds between one crate and the next. */
        public double every() {
            return line.length() / crates / speed;
        }

        /** Radians a second that the wheels turn. */
        public double turning() {
            return speed / Ropeway.SIDE;
        }

        /** Seconds until, after the clock's start, the first crate is furthest round the wheel of a station. */
        public double first(boolean atPort) {
            return (atPort ? port : town) % (line.length() / crates) / speed;
        }

        /** That place on the rope, and the way it goes there: x, y, z, radians. */
        public double[] end(boolean atPort) {
            double[] out = new double[4];
            line.point(atPort ? port : town, out);
            return out;
        }

        /** Where a crate hangs from the rope: x, y, z, the way it goes in radians, and whether it is full (1) or empty (0). */
        public void at(int crate, double seconds, double[] out) {
            double s = (crate * (double) line.length() / crates + seconds * speed) % line.length();
            s = s < 0 ? s + line.length() : s;
            line.point(s, out);
            out[4] = s < town || s >= port ? 1 : 0;
        }
    }

    public final Settlement site;
    public final List<Building> buildings;
    public final List<Street> townStreets;
    public final List<Street> portStreets;
    public final Way portRoad;
    public final List<Lift> lifts;
    /** The path to each lift, from the street it leaves. */
    public final List<Way> liftPaths;
    /** Null if the town has no ropeway to the port. */
    public final Rope rope;

    private TownMap(long seed) {
        Town t = Town.forSeed(seed);
        TownPlan.Plan plan = TownPlan.forSeed(seed);
        site = plan.site();
        List<Building> all = new ArrayList<>();
        for (int k = 0; k < 2; k++) {
            for (Site s : t.grounds().get(k).sites) {
                Plot p = s.plot();
                all.add(new Building(p.kind(), p.age(), p.x(), s.floor() + 1, p.z(), p.width(), p.depth(), p.faceX(), p.faceZ(), s.mirrored(), k == 1));
            }
        }
        // Fields follow the slope: nothing stands on them.
        for (Plot p : plan.town().plots()) {
            if (p.kind() == Kind.FIELD) {
                all.add(new Building(p.kind(), p.age(), p.x(), p.floor() + 1, p.z(), p.width(), p.depth(), p.faceX(), p.faceZ(), false, false));
            }
        }
        buildings = List.copyOf(all);
        townStreets = plan.town().streets();
        portStreets = plan.port().streets();
        portRoad = way(t.road());
        lifts = Town.lifts(seed);
        liftPaths = lifts.stream().map(l -> way(l.road)).toList();
        rope = t.ropeway().line == null ? null : new Rope(t.ropeway().line);
    }

    /** The town of a seed: waits until it is worked out. */
    public static TownMap of(long seed) {
        return new TownMap(seed);
    }

    private static Way way(Road r) {
        return new Way(r.x, r.surface, r.z);
    }

    public List<Building> all(Kind... kinds) {
        List<Kind> wanted = List.of(kinds);
        return buildings.stream().filter(b -> wanted.contains(b.kind())).toList();
    }

    /** The street that starts with a name, or null. */
    public static Street street(List<Street> streets, String name) {
        return streets.stream().filter(s -> s.name().startsWith(name)).findFirst().orElse(null);
    }

    /** Points along a street every so many blocks, on its middle: x, y, z. */
    public static List<double[]> along(Street s, double every) {
        List<double[]> out = new ArrayList<>();
        double next = every / 2;
        double run = 0;
        for (int i = 1; i < s.path().size(); i++) {
            Spot a = s.path().get(i - 1);
            Spot b = s.path().get(i);
            double d = a.distance(b);
            while (next <= run + d && d > 0) {
                double t = (next - run) / d;
                out.add(new double[]{a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t, a.z() + (b.z() - a.z()) * t, Math.atan2(b.z() - a.z(), b.x() - a.x())});
                next += every;
            }
            run += d;
        }
        return out;
    }

}
