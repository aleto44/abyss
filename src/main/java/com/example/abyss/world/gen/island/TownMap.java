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

    /** The delvers' house. Null where there was no room for one. */
    public Building headquarters() {
        return headquarters;
    }

    /** Where somebody wakes who has just come to the island: beside a bunk in the delvers' house, the ledger before them. x, y, z, and which way they look, in radians. */
    public double[] start() {
        Building home = headquarters();
        if (home == null) {
            return null;
        }
        double[] at = home.at(Buildings.BUNK[0], Buildings.BUNK[1]);
        double[] to = home.at(Buildings.LEDGER[0], Buildings.LEDGER[1]);
        return new double[]{at[0], home.y(), at[1], Math.atan2(to[1] - at[1], to[0] - at[0])};
    }

    /**
     * Where the town's blood relic stands: in the chamber behind the delvers' house, looking out through the arch; on the square where there is none. x, y, z
     * and which way it looks, in radians.
     */
    public double[] relic() {
        Building home = headquarters();
        if (home != null) {
            double[] at = home.at(Buildings.SHRINE[0], Buildings.SHRINE[1]);
            return new double[]{at[0], home.y() + Buildings.SHRINE[2] / 4, at[1], home.facing(0, 1) + Math.PI};
        }
        List<Building> squares = all(Kind.SQUARE);
        if (squares.isEmpty()) {
            return null;
        }
        Building b = squares.getFirst();
        double[] at = b.at(b.front() / 2.0 + 9, b.deep() / 2.0 + 23);
        return new double[]{at[0], b.y(), at[1], b.facing(0, 1) + Math.PI};
    }

    /** Furniture with something in it or on it, a box in the world. */
    public record Fixture(Building in, Buildings.Store what, double x0, double y0, double z0, double x1, double y1, double z1) {

        public double x() {
            return (x0 + x1) / 2;
        }

        public double z() {
            return (z0 + z1) / 2;
        }

        /** A number for it that stays the same whatever else is built. */
        public long key() {
            return Math.round(x() * 4) << 40 ^ (Math.round(z() * 4) & 0xFFFFFL) << 20 ^ Math.round(y0 * 4) & 0xFFFFFL;
        }
    }

    /**
     * Something that burns, or could: where its light comes from, and the box all of what glows is in, in the world.
     *
     * @param in  the building it is in or on; null for one along a way
     * @param way for those along a way: which, and how far along that; else null
     */
    public record Flame(Building in, Buildings.Flame what, Along way, double x, double y, double z, double x0, double y0, double z0, double x1, double y1, double z1) {
    }

    /** Where along the ways of the town a lantern stands: 0 for the town's streets, 1 for the port's, 2 for the path between them, 3 for a lift's, 4 for a lift's stations; which of them; and how many blocks along. */
    public record Along(int way, int number, double along) {
    }

    private static Flame flame(Building b, Model.Burning f) {
        double[] at = b.at(f.x(), f.z());
        double[] p = b.at(f.x0(), f.z0());
        double[] q = b.at(f.x1() + 1, f.z1() + 1);
        return new Flame(b, f.what(), null, at[0], b.y + f.y() / 4, at[1], Math.min(p[0], q[0]), b.y + f.y0() / 4.0, Math.min(p[1], q[1]), Math.max(p[0], q[0]), b.y + (f.y1() + 1) / 4.0, Math.max(p[1], q[1]));
    }

    /** Of what stands by itself, looking along no way in particular. */
    private static void flames(List<Flame> to, Site s, Along way) {
        double x = s.plot().x();
        double y = s.floor() + 1;
        double z = s.plot().z();
        for (Model.Burning f : s.model().flames) {
            to.add(new Flame(null, f.what(), way, x + f.x() / 4, y + f.y() / 4, z + f.z() / 4, x + f.x0() / 4.0, y + f.y0() / 4.0, z + f.z0() / 4.0,
                    x + (f.x1() + 1) / 4.0, y + (f.y1() + 1) / 4.0, z + (f.z1() + 1) / 4.0));
        }
    }

    /** How wide and how high a door is, in quarter blocks. */
    public static final int DOOR_WIDE = 5;
    public static final int DOOR_HIGH = 10;

    /**
     * A door: where it is hinged, at the inner edge of the wall and level with the floor; the way from there along the wall to its other edge, and
     * the way out of the house, each of length 1; whether people come there to buy or to work, not to live; and whether it is locked.
     */
    public record Door(Building in, double x, double y, double z, double alongX, double alongZ, double outX, double outZ, boolean trade, boolean locked) {
    }

    private static Door door(Building b, int[] at) {
        double[] hinge = b.at(at[0] + 3, at[1] + 2);
        double[] edge = b.at(at[0] - 2, at[1] + 2);
        double[] outside = b.at(at[0] + 3, at[1] - 2);
        double wide = DOOR_WIDE / 4.0;
        return new Door(b, hinge[0], b.y + at[2] / 4.0, hinge[1], (edge[0] - hinge[0]) / wide, (edge[1] - hinge[1]) / wide, outside[0] - hinge[0], outside[1] - hinge[1],
                at[3] == 0 && !b.kind.home() && b.kind != Kind.HEADQUARTERS && b.kind != Kind.LODGE && b.kind != Kind.LIGHTHOUSE, at[3] == 1);
    }

    /** A bed: the middle of it, at the top of what one lies on, and which way the head is from the feet. */
    public record Bed(Building in, double x, double y, double z, double yaw) {
    }

    /** Somewhere to sit indoors: its middle, the floor it stands on, and which way the table is. */
    public record Seat(Building in, double x, double y, double z, double yaw) {
    }

    private static void furnish(List<Bed> beds, List<Seat> seats, Building b, Model m) {
        for (int[] f : m.beds) {
            double[] at = b.at(f[0] + 2, f[2] + 4);
            beds.add(new Bed(b, at[0], b.y + f[1] / 4.0, at[1], b.facing(0, 1)));
        }
        for (float[] s : m.seats) {
            Model.Stored table = null;
            double least = 16;
            for (Model.Stored t : m.stored) {
                double off = Math.hypot(s[0] - Math.clamp(s[0], t.x0(), t.x1() + 1), s[1] - Math.clamp(s[1], t.z0(), t.z1() + 1));
                if (t.what() == Buildings.Store.TABLE && off < least) {
                    least = off;
                    table = t;
                }
            }
            if (table != null) {
                double[] at = b.at(s[0], s[1]);
                double[] to = b.at(Math.clamp(s[0], table.x0(), table.x1() + 1), Math.clamp(s[1], table.z0(), table.z1() + 1));
                // Straight at the table.
                boolean across = Math.abs(to[0] - at[0]) >= Math.abs(to[1] - at[1]);
                double ux = across ? Math.signum(to[0] - at[0]) : 0;
                double uz = across ? 0 : Math.signum(to[1] - at[1]);
                seats.add(new Seat(b, at[0], b.y, at[1], Math.atan2(uz, ux)));
            }
        }
    }

    /** A path: x, the surface and z, a block or so between points. */
    public record Way(float[] x, float[] y, float[] z) {
    }

    /**
     * The rope between town and port, and the crates that go round with it for ever: goods up to the town, boards back. It stops
     * each time a crate has come to where it is unloaded, which is at both ends at once, and goes on when that is done.
     */
    public static final class Rope {
        /** Seconds a crate is at least at a station's end, and those the crew needs to get the rope going, or to stop it. */
        private static final double STAND = 14;
        private static final double EASE = 3;

        private final Ropeway.Line line;
        private final int crates;
        private final double spacing;
        private final double every;
        private final double travel;
        /** Radians the wheels turn for every block of rope. */
        private final double turn;
        /** Where on the loop a crate stands in the town's station and in the port's: furthest round the wheel, or a step from there. */
        private final double town;
        private final double port;

        private Rope(Ropeway.Line line) {
            this.line = line;
            double length = line.length();
            // An even number, so that there is one at each end at the same time.
            crates = 2 * (int) Math.max(1, Math.rint(length / Ropeway.CRATES / 2));
            spacing = length / crates;
            double way = spacing / Ropeway.SPEED + EASE;
            // Those who turn it come for twelve hours, and find the wheel as the ones before them left it.
            double shift = com.example.abyss.WorldConstants.DAY_SECONDS / 2.0;
            int stops = (int) Math.max(1, Math.floor(shift / (way + STAND)));
            every = shift / stops;
            travel = Math.min(every - STAND, Math.max(way, every * 0.6));
            double far = stops * spacing;
            turn = Math.rint(far / (2 * Math.PI * Ropeway.SIDE)) * 2 * Math.PI / far;
            double top = (line.top + line.back) / 2.0;
            double foot = length - Math.PI * Ropeway.SIDE / 2;
            town = top + (foot - top - length / 2) / 2;
            port = town + length / 2;
        }

        public int crates() {
            return crates;
        }

        /** Seconds from one stop to the next. The clock starts with one. */
        public double every() {
            return every;
        }

        /** Seconds the rope stands still each time. */
        public double stands() {
            return every - travel;
        }

        /** Blocks the rope has moved since the clock's start. */
        private double moved(double seconds) {
            double k = Math.floor(seconds / every);
            double t = (seconds - k * every - stands()) / travel;
            return (k + (t <= 0 ? 0 : eased(t, EASE / travel))) * spacing;
        }

        /** From 0 to 1, getting up to speed over the first {@code a} of the way and slower again over the last. */
        private static double eased(double t, double a) {
            double v = 1 / (1 - a);
            return t < a ? v * t * t / (2 * a) : t > 1 - a ? 1 - v * (1 - t) * (1 - t) / (2 * a) : v * (t - a / 2);
        }

        /** Radians that the wheels have turned since the clock's start. */
        public double turned(double seconds) {
            return moved(seconds) * turn;
        }

        /** Where crates stand at a station, and the way the rope goes there: x, y, z, radians. */
        public double[] end(boolean atPort) {
            double[] out = new double[4];
            line.point(atPort ? port : town, out);
            return out;
        }

        /** What a crate is about. */
        public enum Leg {UP, AT_TOWN, DOWN, AT_PORT}

        /** Where a crate hangs from the rope: x, y, z and the way it goes in radians. */
        public Leg at(int crate, double seconds, double[] out) {
            double from = crate * spacing + moved(seconds);
            double s = (town + from) % line.length();
            line.point(s < 0 ? s + line.length() : s, out);
            long k = Math.floorMod((long) Math.floor(seconds / every) + crate, (long) crates);
            boolean stands = seconds - Math.floor(seconds / every) * every < stands();
            return k == 0 && stands ? Leg.AT_TOWN : k == crates / 2 && stands ? Leg.AT_PORT : k < crates / 2 ? Leg.DOWN : Leg.UP;
        }
    }

    public final Settlement site;
    public final List<Building> buildings;
    private final Building headquarters;
    public final List<Fixture> fixtures;
    /** All that burns in the town, the port and between, or could. */
    public final List<Flame> flames;
    public final List<Door> doors;
    public final List<Bed> beds;
    public final List<Seat> seats;
    /** Where eyes have opened in the leader's body behind the hall: x, y and z of each. */
    public final List<double[]> eyes;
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
        List<Fixture> stored = new ArrayList<>();
        List<double[]> opened = new ArrayList<>();
        List<Flame> burning = new ArrayList<>();
        List<Bed> lie = new ArrayList<>();
        List<Door> hung = new ArrayList<>();
        List<Seat> sit = new ArrayList<>();
        for (int k = 0; k < 2; k++) {
            for (Site s : t.grounds().get(k).sites) {
                Plot p = s.plot();
                Building b = new Building(p.kind(), p.age(), p.x(), s.floor() + 1, p.z(), p.width(), p.depth(), p.faceX(), p.faceZ(), s.mirrored(), k == 1);
                all.add(b);
                s.model().flames.forEach(f -> burning.add(flame(b, f)));
                s.model().doors.forEach(d -> hung.add(door(b, d)));
                furnish(lie, sit, b, s.model());
                for (Model.Stored m : s.model().stored) {
                    double[] a = b.at(m.x0(), m.z0());
                    double[] c = b.at(m.x1() + 1, m.z1() + 1);
                    if (m.what() == Buildings.Store.EYE) {
                        opened.add(new double[]{(a[0] + c[0]) / 2, b.y() + (m.y0() + m.y1() + 1) / 8.0, (a[1] + c[1]) / 2});
                        continue;
                    }
                    stored.add(new Fixture(b, m.what(), Math.min(a[0], c[0]), b.y() + m.y0() / 4.0, Math.min(a[1], c[1]), Math.max(a[0], c[0]), b.y() + (m.y1() + 1) / 4.0, Math.max(a[1], c[1])));
                }
            }
        }
        // Fields and the cutting follow the slope: nothing stands on them.
        for (Plot p : plan.town().plots()) {
            if (p.kind().rough()) {
                all.add(new Building(p.kind(), p.age(), p.x(), p.floor() + 1, p.z(), p.width(), p.depth(), p.faceX(), p.faceZ(), false, false));
            }
        }
        buildings = List.copyOf(all);
        headquarters = all(Kind.HEADQUARTERS).stream().findFirst().orElse(null);
        fixtures = List.copyOf(stored);
        eyes = List.copyOf(opened);
        townStreets = plan.town().streets();
        portStreets = plan.port().streets();
        portRoad = way(t.road());
        lifts = Town.lifts(seed);
        for (StreetLamps.Post p : t.lamps().posts) {
            flames(burning, p.site(), new Along(p.way().ordinal(), p.street(), p.along()));
        }
        for (int k = 0; k < lifts.size(); k++) {
            for (Site s : lifts.get(k).stations) {
                flames(burning, s, new Along(4, k, 0));
            }
        }
        flames = List.copyOf(burning);
        beds = List.copyOf(lie);
        doors = List.copyOf(hung);
        seats = List.copyOf(sit);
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
