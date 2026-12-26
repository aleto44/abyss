package com.example.abyss.world.gen.places;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.dome.DomeGenerator;
import com.example.abyss.world.gen.gardens.Floaters.Island;
import com.example.abyss.world.gen.places.Spot.Lie;
import com.example.abyss.world.gen.roots.HollowTree;
import com.example.abyss.world.gen.roots.HollowTree.Shelf;
import com.example.abyss.world.gen.roots.RootedForest;
import com.example.abyss.world.gen.splinters.SplintersShape;
import com.example.abyss.world.gen.throat.ThroatGenerator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.PriorityQueue;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;

/**
 * Where each of the ten shelters would like to stand: the spots with what it can't do without, those that also have what it only wishes for first
 * ({@code docs/game/ecology.md}, "Placing them on any seed"). Whether the ground there takes it is found out by building it.
 */
final class Shelters {

    /** How far down the camp in the Edge is at least, at most, and best: the lifts' feet are about 310 down. */
    private static final double[] CAMP = {-420, -730, -540};
    /** So many spots are tried before a world does without. */
    private static final int TRIES = 24;

    private Shelters() {
    }

    static Iterable<Spot> wanted(Shelter shelter, long seed, List<Spot> spots, ProceduralGenerator generator) {
        return switch (shelter) {
            // A day's walk with a load under where the lifts end, on ground that has rock over it, by a way down if there is one.
            case STOVEPIPE -> {
                List<Spot> ramps = spots.stream().filter(s -> s.lie() == Lie.TERRACE).toList();
                List<Spot> out = new ArrayList<>(best(spots, s -> {
                    if (s.lie() != Lie.TERRACE || s.y() > CAMP[0] || s.y() < CAMP[1]) {
                        return Double.NaN;
                    }
                    double over = over(s, generator, 40);
                    return (over >= 8 && over < 24 ? 1 : over < 40 ? 0.5 : 0) - 0.002 * Math.abs(s.y() - CAMP[2]);
                }));
                out.addAll(best(spots, s -> s.lie() != Lie.WALL && s.lie() != Lie.CAVE || s.y() > CAMP[0] || s.y() < CAMP[1] ? Double.NaN
                        : -0.01 * ramps.stream().mapToDouble(r -> Math.hypot(Math.hypot(r.x() - s.x(), r.z() - s.z()), 3 * (r.y() - s.y()))).min().orElse(500)));
                yield out;
            }
            // Where the ramp from the level above passes over this one: a roof of rock, near enough to hang the lamp from. Not too far down, so that
            // the mule can go home.
            case LOW_LAMP -> {
                List<Spot> out = new ArrayList<>(best(spots, s -> {
                    if (s.lie() != Lie.TERRACE) {
                        return Double.NaN;
                    }
                    double over = over(s, generator, 40);
                    return 0.002 * s.y() + (over >= 14 && over < 26 ? 1 : over >= 11 && over < 40 ? 0.4 : 0);
                }));
                // Where no ramp passes over ground that will do, against the wall as near a staircase as can be: who comes down must still find it.
                List<Spot> ramps = spots.stream().filter(s -> s.lie() == Lie.TERRACE).toList();
                out.addAll(best(spots, s -> s.lie() != Lie.WALL ? Double.NaN
                        : -0.01 * ramps.stream().mapToDouble(r -> Math.hypot(Math.hypot(r.x() - s.x(), r.z() - s.z()), 3 * (r.y() - s.y()))).min().orElse(500)));
                yield out;
            }
            // On an island one can see all of, with others a leap away, and not at the far edge of the Gardens.
            case TETHERED_HOUSE -> {
                List<Island> isles = spots.stream().filter(s -> s.of() instanceof Island).map(s -> (Island) s.of()).distinct().toList();
                yield best(spots, s -> {
                    if (!(s.of() instanceof Island i) || i.radius() < 13) {
                        return Double.NaN;
                    }
                    long near = isles.stream().filter(o -> o != i && Math.abs(o.top() - i.top()) < 45
                            && Math.hypot(o.x() - i.x(), o.z() - i.z()) < i.radius() + o.radius() + 40).count();
                    return (i.radius() >= 18 && i.radius() < 45 ? 1 : i.radius() < 70 ? 0.4 : 0) + 0.25 * Math.min(near, 3) - 0.0006 * Math.hypot(i.x(), i.z());
                });
            }
            case RAIN_HOUSE -> tops(spots, new SplintersShape(seed));
            // On either ledge, at any turn.
            case WAITING_BELL -> best(spots, s -> s.lie() == Lie.WINDING ? 0 : Double.NaN);
            // Nearer the pit, where the way down is; that there is no fire near by is seen when it is built.
            case LAST_HOUSE -> best(spots, s -> s.lie() == Lie.OBSIDIAN ? -0.006 * Math.abs(Math.hypot(s.x(), s.z()) - 330) : Double.NaN);
            // Any of the caves will do: they all bend out of the wind.
            case WIND_DOOR -> best(spots, s -> s.of() instanceof ThroatGenerator.Cave ? 0 : Double.NaN);
            // At the back of a beach, where the waves have cut into the foot of the wall, and where it isn't far to the water.
            case TIDE_HOUSE -> {
                DomeGenerator dome = (DomeGenerator) generator.generatorFor(Layer.OCEANIA);
                yield best(spots, s -> s.lie() == Lie.BEACH ? -0.02 * dome.shore(DomeGenerator.BEACH, (float) Math.atan2(s.z(), s.x()))[1] : Double.NaN).stream().map(s -> {
                    double a = Math.atan2(s.z(), s.x());
                    double r = dome.shore((int) s.y() - 1, (float) a)[0] - 7;
                    return s.moved(r * Math.cos(a), s.y(), r * Math.sin(a), s.facing());
                }).toList();
            }
            case BRACKET_CAMP -> brackets(seed, new HollowTree(seed).shelves());
            // Wood that will hold it, long and level enough for all three, and near the way down: in the thick of its leaves if there is such a one.
            case HANGERS -> {
                List<Spot> limbs = best(spots, 2 * TRIES, s -> {
                    if (s.lie() != Lie.LIMB || !(s.of() instanceof RootedForest.Span limb) || limb.radius() < 3.6 || s.room() < 15) {
                        return Double.NaN;
                    }
                    double slope = Math.abs(limb.y1() - limb.y0()) / (2 * s.room());
                    return (limb.radius() >= 4.5 && limb.radius() < 9 ? 1 : 0.4) - 3 * slope - 0.0005 * Math.hypot(s.x(), s.z());
                });
                yield Stream.of(0.6, 0.4, 0.2).flatMap(leaves -> limbs.stream().map(s -> s.on(new Slung.Crown((RootedForest.Span) s.of(), leaves)))).toList();
            }
        };
    }

    // ------------------------------------------------------------------ the spire of Rain House

    /** How far its hole goes to each side of the way in and how far in, with the rock it has round it, in blocks. */
    private static final int WIDE = 11;
    private static final int LONG = 25;
    /** How much lower than the hole's edge the top of the spire may be anywhere round it, and how much higher where the hole is open to the sky. */
    private static final int DIP = 2;
    private static final int HILL = 9;
    /** How many spots of a spire are looked at, and how many of those that will do. */
    private static final int LOOKS = 900;
    private static final int HOLD = 4;
    /** How much further from the way down it may be for a ledge across a gap for the bell to hang on, and for any bell at all, in blocks. */
    private static final double FOR_A_GAP = 400;
    private static final double FOR_A_BELL = 3000;
    /** And to try another spire first. */
    private static final double ANOTHER = 300;

    /**
     * Where a spire that stands well over the floods is broad enough for a hole with a house in it: the edge one climbs in over, looking out. Those nearest the way down
     * come first, and sooner still those with a ledge across a gap for the bell to hang on. There are hundreds of spires, so each is only looked at once it is asked
     * for a hole that could be on it.
     */
    private static Iterable<Spot> tops(List<Spot> spots, SplintersShape land) {
        List<Spot> spires = new ArrayList<>();
        for (Spot s : spots) {
            if (s.lie() == Lie.SPIRE && (spires.isEmpty() || spires.getLast().of() != s.of())) {
                spires.add(s); // one for each: its ledges come one after another
            }
        }
        spires.sort(Comparator.comparingDouble(Shelters::nearest));
        return () -> new Iterator<>() {
            private final PriorityQueue<Hole> holes = new PriorityQueue<>(Comparator.comparingDouble(Hole::far));
            private int looked;
            private int given;

            @Override
            public boolean hasNext() {
                while (looked < spires.size() && (holes.isEmpty() || holes.peek().far > nearest(spires.get(looked)))) {
                    holes.addAll(holes(spires.get(looked++), land));
                }
                return given < 2 * TRIES && !holes.isEmpty();
            }

            @Override
            public Spot next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                given++;
                return holes.remove().spot;
            }
        };
    }

    /** Where a hole for a house could be, and how far that is from the way down, with what it lacks added. */
    private record Hole(Spot spot, double far) {
    }

    /** No hole on a spire is less far than this. */
    private static double nearest(Spot s) {
        float[] spire = (float[]) s.of();
        return Math.hypot(spire[0], spire[1]) - Math.max(spire[2], spire[3]) - 1;
    }

    private static List<Hole> holes(Spot s, SplintersShape land) {
        List<Hole> holes = new ArrayList<>();
        float[] spire = (float[]) s.of();
        // Over the land the spire stands on, not only over its own foot.
        double foot = land.ground((int) (spire[0] + 1.5 * spire[2]), (int) spire[1]) ? land.top : -1e9;
        Dice d = new Dice(Dice.of(s.hash(), 0x7095, 0, 0));
        for (int k = 0, held = 0; k < LOOKS && held < HOLD; k++) {
            double r = Math.max(spire[2], spire[3]) * Math.sqrt(d.unit());
            double a = d.unit() * 2 * Math.PI;
            double facing = d.unit() * 2 * Math.PI;
            double x = Math.floor(spire[0] + r * Math.cos(a)) + 0.5;
            double z = Math.floor(spire[1] + r * Math.sin(a)) + 0.5;
            double y = top(land, x, z);
            if (y - 1 - foot < 40 || y - 1 - foot > 420 || land.gorge((int) x, (int) z, (float) Math.hypot(x, z)) != 0 || !holds(land, x, y, z, facing)) {
                continue;
            }
            Lodges.Bell[] b = bells(land, x - 14 * Math.cos(facing), y, z - 14 * Math.sin(facing), d.unit() * 6);
            Object bell = b[0] != null ? b[0] : b[1] != null ? b[1] : spire;
            holes.add(new Hole(new Spot(Lie.SPIRE, s.layer(), x, y, z, facing, s.room(), Dice.of(s.hash(), 0x7095, held, 1), bell),
                    Math.hypot(x, z) + ANOTHER * held++ + (b[0] != null ? 0 : b[1] != null ? FOR_A_GAP : FOR_A_BELL)));
        }
        return holes;
    }

    /** How high one stands on a spire there; far down where there is none. */
    private static double top(SplintersShape land, double x, double z) {
        return land.ground((int) Math.floor(x), (int) Math.floor(z)) ? Math.floor(land.top) + 1 : -1e9;
    }

    /** Whether there is rock enough for a hole that one climbs into there, coming from where it faces, and a way to its edge. */
    private static boolean holds(SplintersShape land, double x, double y, double z, double facing) {
        double c = Math.cos(facing);
        double s = Math.sin(facing);
        double last = y;
        for (int k = 3; k < 10; k++) {
            double h = top(land, x + k * c, z + k * s);
            if (Math.abs(h - last) > (k == 3 ? 2 : 1)) {
                return false;
            }
            last = h;
        }
        for (int in = LONG; in >= 0; in -= 4) {
            for (int b = -WIDE; b <= WIDE; b += 4) {
                double h = top(land, x - in * c - b * s, z - in * s + b * c);
                if (h < y - DIP || h > y + HILL && Math.abs(b) < 7 && Math.abs(in - 14) < 7) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Where a bell could hang so that a line can be slung to it from here: on another ledge about as high as this one, with a drop between them; and on this one, as far
     * off as it goes and well down. Null for what there isn't.
     */
    private static Lodges.Bell[] bells(SplintersShape land, double x0, double y0, double z0, double turn) {
        Lodges.Bell[] best = new Lodges.Bell[2];
        double least = 1e9;
        double most = 0;
        for (int k = 0; k < 16; k++) {
            double a = turn + k * Math.PI / 8;
            double low = y0;
            for (int far = 14; far <= 46; far += 2) {
                double x = x0 + far * Math.cos(a);
                double z = z0 + far * Math.sin(a);
                double y = top(land, x, z);
                if (y > y0 + 3) {
                    break; // the line would run into it
                }
                double off = Math.abs(far - 32) + Math.abs(y - y0);
                if (far >= 20 && y > y0 - 9 && low < y - 8 && off < least && flat(land, x, z, y)) {
                    least = off;
                    best[0] = new Lodges.Bell(Math.floor(x) + 0.5, y, Math.floor(z) + 0.5);
                }
                if (far >= 30 && y > y0 - 14 && far + y0 - y > most && flat(land, x, z, y)) {
                    most = far + y0 - y;
                    best[1] = new Lodges.Bell(Math.floor(x) + 0.5, y, Math.floor(z) + 0.5);
                }
                low = Math.min(low, y);
            }
        }
        return best;
    }

    private static boolean flat(SplintersShape land, double x, double z, double y) {
        for (int k = 0; k < 4; k++) {
            if (!land.ground((int) Math.floor(x + 1.5 * Math.cos(k * Math.PI / 2)), (int) Math.floor(z + 1.5 * Math.sin(k * Math.PI / 2)))
                    || Math.abs(Math.floor(land.top) + 1 - y) > 1) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ the shelves of Bracket camp

    /** A spot on a shelf that a bridge could go out from. */
    private record End(double x, double y, double z) {

        double level(End o) {
            return Math.hypot(x - o.x, z - o.z);
        }
    }

    /**
     * Two shelves ropes could join, and where.
     *
     * @param gap whether there is nothing under the way across, or it only climbs from one to the next
     */
    private record Link(int a, int b, End from, End to, double cost, boolean gap) {

        boolean ends(int shelf) {
            return a == shelf || b == shelf;
        }

        End on(int shelf) {
            return a == shelf ? from : to;
        }

        End off(int shelf) {
            return a == shelf ? to : from;
        }
    }

    /** Furthest apart the ends of its bridges may be, along x or z, and from the highest to the lowest: the tents go on beyond them. */
    private static final double SPAN = 88;
    private static final double RISE = 34;

    /**
     * Where three of the Hollow's shelves come near enough to each other to be tied together, best with nothing under the ropes; where none do, two have to
     * do. Each spot has the ends of the bridges with it ({@link Slung.Shelves}).
     */
    private static List<Spot> brackets(long seed, List<Shelf> hollow) {
        List<Shelf> in = hollow.stream().filter(s -> Layer.forY((int) s.y()) == Layer.THE_SPLINTERS && s.reach() > 9 && s.half() > 8).toList();
        List<List<End>> tops = in.stream().map(s -> tops(near(hollow, s), s)).toList();
        List<Link> links = new ArrayList<>();
        for (int i = 0; i < in.size(); i++) {
            for (int j = i + 1; j < in.size(); j++) {
                Shelf s = in.get(i);
                Shelf t = in.get(j);
                if (Math.hypot(s.x() - t.x(), s.z() - t.z()) < 160 && Math.abs(s.y() - t.y()) < 28) {
                    links(near(hollow, s), s, t, i, j, tops.get(i), tops.get(j), links);
                }
            }
        }
        record Camp(List<End> ends, double cost) {
        }
        List<Camp> camps = new ArrayList<>();
        for (Link l : links) {
            if (l.gap) {
                camps.add(new Camp(List.of(l.from, l.to), 100 + l.cost));
            }
            for (Link m : links) {
                int shared = m.ends(l.a) ? l.a : l.b;
                if (l == m || !m.ends(shared) || l.a == m.a && l.b == m.b) {
                    continue;
                }
                double walk = l.on(shared).level(m.on(shared));
                if (walk > 3 && walk < 80) {
                    camps.add(new Camp(List.of(l.off(shared), l.on(shared), m.on(shared), m.off(shared)),
                            l.cost + m.cost + walk / 2 + (l.gap && m.gap ? 0 : l.gap || m.gap ? 40 : 200)));
                }
            }
        }
        camps.sort(Comparator.comparingDouble(Camp::cost));
        // Of the best of them those first that lie in the shade of other shelves, and not in sight of all that goes down the middle.
        camps = camps.subList(0, Math.min(camps.size(), CAMPS)).stream().map(c -> new Camp(c.ends, c.cost + 250 * open(hollow, c.ends)))
                .sorted(Comparator.comparingDouble(Camp::cost)).toList();
        List<Spot> out = new ArrayList<>();
        for (Camp c : camps) {
            double[] lo = {1e9, 1e9, 1e9};
            double[] hi = {-1e9, -1e9, -1e9};
            for (End e : c.ends) {
                lo = new double[]{Math.min(lo[0], e.x), Math.min(lo[1], e.y), Math.min(lo[2], e.z)};
                hi = new double[]{Math.max(hi[0], e.x), Math.max(hi[1], e.y), Math.max(hi[2], e.z)};
            }
            if (hi[0] - lo[0] > SPAN || hi[2] - lo[2] > SPAN || hi[1] - lo[1] > RISE) {
                continue;
            }
            double x = (lo[0] + hi[0]) / 2;
            double y = (lo[1] + hi[1]) / 2;
            double z = (lo[2] + hi[2]) / 2;
            out.add(new Spot(Lie.SHELF, Layer.THE_SPLINTERS, x, y, z, Math.atan2(-z, -x), 10, Dice.of(seed, 0xB4AC, Math.round(x * 4), Math.round(z * 4)),
                    new Slung.Shelves(c.ends.stream().map(e -> new double[]{e.x, e.y, e.z}).toArray(double[][]::new))));
            if (out.size() == HANGING) {
                break;
            }
        }
        return out;
    }

    /** How many of the ways three shelves can be joined are looked at for how hidden they are. */
    private static final int CAMPS = 400;
    /** How many of those are tried: many turn out too steep or too narrow once the blocks are there. */
    private static final int HANGING = 90;

    /** How open the ends of some bridges lie, on the average: other shelves are in the way, and the Hollow's wall. */
    private static double open(List<Shelf> hollow, List<End> ends) {
        double sum = 0;
        for (End e : ends) {
            List<Shelf> near = hollow.stream().filter(o -> Math.abs(o.y() - e.y) < 60 && Math.hypot(o.x() - e.x, o.z() - e.z) < 120).toList();
            double wall = near.stream().mapToDouble(o -> Math.hypot(o.x(), o.z())).max().orElse(170);
            sum += Cover.open((x, y, z) -> Math.hypot(x, z) > wall || flesh(near, null, x, y, z), e.x, e.y + 2, e.z, 48, 24);
        }
        return sum / ends.size();
    }

    private static List<Shelf> near(List<Shelf> hollow, Shelf s) {
        return hollow.stream().filter(o -> Math.abs(o.y() - s.y()) < 45).toList();
    }

    /** Spots on a shelf, out to its lip, with nothing of another over them. */
    private static List<End> tops(List<Shelf> near, Shelf s) {
        double c = Math.cos(s.out());
        double e = Math.sin(s.out());
        List<End> out = new ArrayList<>();
        // Rings about where it grows from, the outermost on the lip itself.
        for (double t : new double[]{0.99, 0.9, 0.8, 0.65, 0.5}) {
            double wide = t * s.half();
            double deep = t * s.reach();
            int n = (int) Math.clamp((wide + deep) / 3, 6, 60);
            for (int k = 0; k <= n; k++) {
                double a = Math.PI * k / n;
                double far = deep * Math.sin(a);
                double along = wide * Math.cos(a);
                double y = Math.floor(top(s, t)) + 1;
                double x = s.x() + c * far - e * along;
                double z = s.z() + e * far + c * along;
                if (far > 3 && !flesh(near, s, x, y + 0.5, z) && !flesh(near, s, x, y + 2.5, z) && !flesh(near, s, x, y + 4, z)) {
                    out.add(new End(x, y, z));
                }
            }
        }
        return out;
    }

    /** How high the top of a shelf is, so far out towards its lip (1). */
    private static double top(Shelf s, double t) {
        return s.y() + s.thick() * (0.75 * (1 - t * t) - 0.35 * t);
    }

    /** The shortest way from one shelf to another over a gap, and the shortest that climbs, if there are any that aren't too steep and have nothing in them. */
    private static void links(List<Shelf> near, Shelf s, Shelf t, int i, int j, List<End> from, List<End> to, List<Link> out) {
        Link gap = null;
        Link climb = null;
        for (End p : from) {
            for (End q : to) {
                double dx = q.x - p.x;
                double dy = q.y - p.y;
                double dz = q.z - p.z;
                double far2 = dx * dx + dz * dz;
                if (far2 < 49 || far2 > 34 * 34 || dy * dy > 0.8 * far2) {
                    continue;
                }
                double cost = Math.sqrt(far2) + 1.5 * Math.abs(dy);
                boolean over = gap == null || cost < gap.cost;
                boolean up = Math.abs(dy) > 3.5 && (climb == null || cost < climb.cost);
                boolean clear = over || up;
                for (double k = 0.1; k < 0.95 && clear; k += 0.1) {
                    // The lip it starts from and the one it ends on are looked at when it is built: they are never just where they should be.
                    Shelf own = k < 0.3 ? s : k > 0.7 ? t : null;
                    for (double high = 0.6; high < 3.2 && clear; high += 0.8) {
                        clear = !flesh(near, own, p.x + dx * k, p.y + dy * k + high, p.z + dz * k);
                    }
                }
                if (!clear) {
                    continue;
                }
                boolean empty = true;
                for (double k = 0.3; k < 0.75 && empty; k += 0.1) {
                    for (double down = 0.5; down < 5.5 && empty; down++) {
                        empty = !flesh(near, null, p.x + dx * k, p.y + dy * k - down, p.z + dz * k);
                    }
                }
                if (empty && over) {
                    gap = new Link(i, j, p, q, cost, true);
                } else if (up) {
                    climb = new Link(i, j, p, q, cost, false);
                }
            }
        }
        if (gap != null) {
            out.add(gap);
        }
        if (climb != null) {
            out.add(climb);
        }
    }

    /** Whether a spot is inside a shelf other than {@code not}. */
    private static boolean flesh(List<Shelf> near, Shelf not, double x, double y, double z) {
        for (Shelf s : near) {
            if (s == not || y > s.y() + 0.75 * s.thick() + 1 || y < s.y() - 0.35 * s.thick() - 1.6) {
                continue;
            }
            double dx = x - s.x();
            double dz = z - s.z();
            double far = dx * Math.cos(s.out()) + dz * Math.sin(s.out());
            if (far < -6) {
                continue;
            }
            double o = Math.max(0, far) / s.reach();
            double w = (dz * Math.cos(s.out()) - dx * Math.sin(s.out())) / s.half();
            double t = Math.sqrt(o * o + w * w);
            if (t < 1.02 && y < Math.floor(top(s, Math.min(1, t))) + 1) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------

    /** How high the rock is over a spot, up to {@code most} blocks. */
    private static double over(Spot s, ProceduralGenerator generator, int most) {
        int x = (int) Math.floor(s.x());
        int y = (int) Math.floor(s.y());
        int z = (int) Math.floor(s.z());
        Canvas on = new Canvas(generator::ground, generator.scratch(), x - 1, y - 12, z - 1, x + 2, y + most + 12, z + 2);
        double g = on.floor(s.x(), s.z(), s.y(), 7, 9);
        return Double.isNaN(g) ? 0 : on.over(s.x(), g, s.z(), most);
    }

    /** The spots something thinks best, the best first; those it makes NaN of won't do. */
    private static List<Spot> best(List<Spot> spots, ToDoubleFunction<Spot> how) {
        return best(spots, TRIES, how);
    }

    private static List<Spot> best(List<Spot> spots, int most, ToDoubleFunction<Spot> how) {
        record Rated(Spot spot, double how) {
        }
        List<Rated> all = new ArrayList<>();
        for (Spot s : spots) {
            double h = how.applyAsDouble(s);
            if (!Double.isNaN(h)) {
                all.add(new Rated(s, h + 0.3 * new Dice(Dice.of(s.hash(), 0x5E17E, 0, 0)).unit()));
            }
        }
        all.sort(Comparator.comparingDouble(Rated::how).reversed().thenComparingLong(r -> r.spot.hash()));
        return all.stream().limit(most).map(Rated::spot).toList();
    }
}
