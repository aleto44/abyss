package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.Kept;
import com.example.abyss.world.gen.PerSeed;
import com.example.abyss.world.gen.island.IslandSites.Settlement;
import com.example.abyss.world.gen.island.IslandSites.Spot;
import com.example.abyss.world.gen.island.IslandSites.Tower;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * The streets and building plots of the town and the port that {@link IslandSites} found places for,
 * worked out once per seed. {@link Town} builds it.
 * <p>
 * The town hangs on one line: goods come in at the yard on top, artifacts at the pit gate below, and
 * High Street joins them through the square, where the town hall stands. Lip Row runs along the lip on
 * the dry side, Hoist Lane to the falls on the other; lanes leave High Street along the contours, with
 * steps between them. Then every building takes the free plot that suits it best, the pickiest first,
 * and houses fill what is left, their age going with how good the ground is: the first farmers took
 * the driest, the newcomers have the rest.
 */
public final class TownPlan {

    /** What a building is made of, by when it was built. */
    public enum Age {FIELD_STONE, PLASTER, PLANK, CANVAS}

    /** What stands on a plot, with its size: along the street, and back from it. */
    public enum Kind {
        TOWN_HALL(36, 56), SQUARE(28, 22, true), YARD(26, 20, true), ROPE_STATION(16, 18),
        HOIST_HOUSE(8, 8), WALL_OF_NAMES(18, 10), INN(16, 14), OUTFITTER(12, 11), ASSAYER(11, 10), MAP_HOUSE(13, 12),
        SMITHY(10, 9), SAWMILL(18, 14), WASH_HOUSE(8, 6), BAKERY(11, 11), GRANARY(10, 12), FARM(14, 10), FIELD(28, 18), CUTTING(22, 16),
        HOUSE(10, 10), LONG_HOUSE(13, 10), SMALL_HOUSE(9, 9), TENT(7, 7),
        WAREHOUSE(12, 14), HARBOUR_OFFICE(12, 11), TAVERN(15, 13), CHANDLER(12, 11), BOAT_SHED(12, 18),
        FISH_RACKS(12, 8), LIGHTHOUSE(10, 10),
        MARKET(22, 16), WELL(6, 6), MILL(18, 12), LODGE(11, 11), BUILDING_SITE(12, 13), QUARRY(14, 12),
        /** The delvers' own house: their ledger, their beds, and the relic they are made again in. */
        HEADQUARTERS(28, 26);

        final int front;
        final int deep;
        /** Open ground that streets may cross. */
        public final boolean open;

        Kind(int front, int deep) {
            this(front, deep, false);
        }

        Kind(int front, int deep, boolean open) {
            this.front = front;
            this.deep = deep;
            this.open = open;
        }

        /** Ground that is used as it lies, slope and all. */
        public boolean rough() {
            return this == FIELD || this == CUTTING;
        }

        boolean home() {
            return this == HOUSE || this == LONG_HOUSE || this == SMALL_HOUSE || this == TENT;
        }
    }

    /** A street's middle line, a few blocks between points; y is the ground there. */
    public record Street(String name, int width, List<Spot> path) implements Serializable {
        public Street {
            path = List.copyOf(path); // a view of another list can't be kept in a file
        }
    }

    /**
     * A building's ground: blocks x to x + width, z to z + depth.
     *
     * @param floor the ground at the door; footings or legs go down to {@code low}, and the ground is cut
     *              back from {@code high}
     * @param faceX with faceZ, the direction the door looks in
     */
    public record Plot(Kind kind, Age age, int x, int z, int width, int depth, int floor, int low, int high,
                       int faceX, int faceZ) implements Serializable {
        double middleX() {
            return x + width / 2.0;
        }

        double middleZ() {
            return z + depth / 2.0;
        }

        /** How many blocks back from the front a column is. */
        double depthAt(int atX, int atZ) {
            return faceZ < 0 ? atZ - z : faceZ > 0 ? z + depth - 1 - atZ : faceX < 0 ? atX - x : x + width - 1 - atX;
        }

        Spot door() {
            return new Spot((int) middleX() + faceX * (width / 2 + 2), floor, (int) middleZ() + faceZ * (depth / 2 + 2));
        }
    }

    /**
     * @param rope what holds the ropeway up from here to the pass: the end of the station's roof first, the tower on
     *             the pass last (as high as the higher of the two sides needs it); empty if there is none
     */
    public record Place(List<Street> streets, List<Plot> plots, List<Tower> rope) implements Serializable {
    }

    public record Plan(Settlement site, Place town, Place port) implements Serializable {
    }

    /** Between lanes, along High Street. */
    private static final int LANE_EVERY = 44;
    private static final int LANE_LENGTH = 125;

    private static final Map<Long, Plan> BY_SEED = PerSeed.map();

    private final int seed;
    private final IslandShape shape;
    private final IslandWater.Hydrology water;
    private final Settlement site;

    private TownPlan(long seed, Settlement site) {
        this.seed = (int) seed;
        this.site = site;
        shape = new IslandShape(seed);
        water = IslandWater.forSeed(seed);
    }

    /** The plan for the island with this seed, worked out on first use. */
    public static Plan forSeed(long seed) {
        return BY_SEED.computeIfAbsent(seed, s -> Kept.of("plan", s, Plan.class, () -> plan(s, IslandSites.forSeed(s)), TownPlan.class));
    }

    /** Works a plan out afresh. */
    static Plan plan(long seed, Settlement site) {
        TownPlan p = new TownPlan(seed, site);
        CompletableFuture<Place> port = CompletableFuture.supplyAsync(p::port);
        return new Plan(site, p.town(), port.join());
    }

    private static Place done(Layout l, List<Tower> rope) {
        return new Place(List.copyOf(l.streets), List.copyOf(l.plots), List.copyOf(rope));
    }

    /** How high the rope runs through a station, over its floor, and how high the tower on the pass may hold it. */
    static final int STATION_ROPE = 6;
    private static final int[] PASS_ROPE = {20, 30, 45, 60};

    /** A station on one of these streets, its ends towards the pass, and the ropeway from it to there. */
    private List<Tower> ropeway(Layout l, List<Street> best, List<Street> all, Layout.Wish wish) {
        Spot pass = site.pass();
        if (pass == null) {
            l.place(Kind.ROPE_STATION, Age.PLANK, all, 9, wish);
            return List.of();
        }
        List<Plot> tried = new ArrayList<>();
        Layout.PlotWish facing = p -> {
            double dx = pass.x() - p.middleX();
            double dz = pass.z() - p.middleZ();
            double off = turned(p, pass);
            // The rope has to come out over the ground there, not into it.
            Spot out = exit(p, pass, p.floor());
            double into = 0;
            for (int d = 4; d <= 28; d += 6) {
                double away = Math.hypot(dx, dz);
                into = Math.max(into, shape.height((float) (out.x() + dx / away * d), (float) (out.z() + dz / away * d)) - p.floor() - 1 - 0.6 * d);
            }
            return wish.at(p.middleX(), p.middleZ()) + 4 * Math.max(0, off - 25) + 40 * into + (off > TURNED || again(tried, p) ? 5000 : 0);
        };
        // On any street before one that is turned away from the pass: from there the rope would run back along the station's own wall,
        // and both its sides in one line.
        Layout.PlotWish straight = p -> turned(p, pass) > TURNED || again(tried, p) ? Double.POSITIVE_INFINITY : facing.at(p);
        List<Tower> rope = List.of();
        for (int i = 0; i < STATIONS && rope.isEmpty(); i++) {
            Plot station = station(l, i % 2 == 0 ? best : List.of(), all, straight);
            if (station == null) {
                break;
            }
            rope = rope(l, new Tower(exit(station, pass, station.floor()), STATION_ROPE), pass);
            tried.add(station);
            if (rope.isEmpty()) {
                l.giveUp(station);
            }
        }
        for (int i = 0; i < STATIONS && rope.isEmpty(); i++) {
            Plot station = station(l, i % 2 == 0 ? best : List.of(), all, facing);
            if (station == null) {
                return List.of();
            }
            rope = rope(l, new Tower(exit(station, pass, station.floor()), STATION_ROPE), pass);
            tried.add(station);
            if (rope.isEmpty() && i < STATIONS - 1) {
                l.giveUp(station);
            }
        }
        for (int i = 1; i < rope.size(); i++) {
            l.keepClear(rope.get(i - 1).foot(), rope.get(i).foot(), 9);
            l.keepOff(rope.get(i).foot(), 6);
        }
        return rope;
    }

    /** The best plot for a station, on the best streets if it can be, and on steeper ground only if there is no other; or null. */
    private static Plot station(Layout l, List<Street> best, List<Street> all, Layout.PlotWish wish) {
        Plot p = l.placeFacing(Kind.ROPE_STATION, Age.PLANK, best, 9, wish);
        p = p == null ? l.placeFacing(Kind.ROPE_STATION, Age.PLANK, all, 9, wish) : p;
        return p == null ? l.placeFacing(Kind.ROPE_STATION, Age.PLANK, all, 14, wish) : p;
    }

    /** Degrees between the way a station's ends point and the way to the pass. */
    static double turned(Plot station, Spot pass) {
        double dx = pass.x() - station.middleX();
        double dz = pass.z() - station.middleZ();
        return Math.toDegrees(Math.acos(Math.min(1, Math.abs(dx * station.faceX() + dz * station.faceZ()) / Math.hypot(dx, dz))));
    }

    /** The most of that with which the rope still comes out of a station clear of it. */
    static final int TURNED = 50;

    private static boolean again(List<Plot> tried, Plot p) {
        return tried.stream().anyMatch(t -> Math.hypot(t.middleX() - p.middleX(), t.middleZ() - p.middleZ()) < 14);
    }

    /** Whether a place is where the path to the other end goes on from the streets. */
    private static boolean leaving(Layout l, int x, int z) {
        return l.streets.stream().anyMatch(s -> s.name().equals("Port Road")
                && Math.hypot(s.path().getLast().x() - x, s.path().getLast().z() - z) < 24);
    }

    /** Places tried for a station that a rope can be hung from. */
    private static final int STATIONS = 20;

    /** Towers from a station's end to the pass; empty if the ground doesn't allow any. */
    private List<Tower> rope(Layout l, Tower end, Spot pass) {
        // Best well clear of the ground and no steeper than it must be; crates still pass over it, where the rope sags most too.
        for (float slope = 1; slope < 1.7f; slope += 0.3f) {
            for (int clearance = 12; clearance >= 8; clearance -= 2) {
                for (int height : PASS_ROPE) {
                    List<Tower> rope = IslandSites.towers(shape::height, end, new Tower(pass, height), clearance, slope, true,
                            (x, z) -> l.standing(x, z, 5) || leaving(l, x, z) || water.touches(x, (int) Math.floor(shape.height(x, z)), z));
                    if (!rope.isEmpty()) {
                        return rope;
                    }
                }
            }
        }
        return List.of();
    }

    /** Where the rope leaves a station: the end of its roof on the side of a place. */
    static Spot exit(Plot station, Spot towards, int floor) {
        int side = (towards.x() - station.middleX()) * station.faceX() + (towards.z() - station.middleZ()) * station.faceZ() > 0 ? 1 : -1;
        int out = side * (Kind.ROPE_STATION.deep / 2 + 1);
        return new Spot((int) station.middleX() + station.faceX() * out, floor, (int) station.middleZ() + station.faceZ() * out);
    }

    // ------------------------------------------------------------------ the town

    private Place town() {
        Spot gate = site.gate();
        double r = Math.hypot(gate.x(), gate.z());
        double outX = gate.x() / r;
        double outZ = gate.z() / r;
        Layout l = new Layout(shape, water, (int) (gate.x() + outX * 130), (int) (gate.z() + outZ * 130));
        // Which way along the lip is away from the hoist's stream: +1 or -1 on (-outZ, outX).
        int dry = -outZ * (site.hoist().x() - gate.x()) + outX * (site.hoist().z() - gate.z()) > 0 ? -1 : 1;
        double dryX = -outZ * dry;
        double dryZ = outX * dry;
        // How far a place is along the lip from the gate, towards the dry side.
        Layout.Wish along = (x, z) -> (x - gate.x()) * dryX + (z - gate.z()) * dryZ;

        Plot yard = l.placeNear(Kind.YARD, Age.PLANK, site.yard().x(), site.yard().z(), 40, 14,
                (x, z) -> Math.hypot(x - site.yard().x(), z - site.yard().z()) / 4);
        Spot top = yard == null ? site.yard() : middle(yard);
        Plot square = squareAndHall(l, outX, outZ);
        Spot heart = square == null ? gate : middle(square);
        l.from(heart);

        l.street("High Street", 5, top, heart, 0.16f, false, 0);
        Street high = l.streets.isEmpty() ? null : l.streets.getFirst();
        l.street("Gate Street", 5, heart, gate, 0.16f, false, 0);
        way(l, "Port Road", top, site.road());
        hoist(l, heart, along);
        for (int reach = 150; reach >= 60; reach -= 30) {
            // Round the pit, whose lip bends away from a straight line.
            double angle = Math.atan2(gate.z(), gate.x()) + dry * reach / r;
            Spot end = level(l, Math.cos(angle) * (r + 12), Math.sin(angle) * (r + 12), 24, gate.y() + 4, 40);
            if (end != null && l.street("Lip Row", 5, heart, end, 0.1f, false, 0)) {
                break;
            }
        }
        lanes(l, high, "Lane", dryX, dryZ, 1000);

        List<Street> all = List.copyOf(l.streets);
        List<Street> lip = named(all, "Lip Row", "Gate Street");
        List<Tower> rope = ropeway(l, named(all, "High Street", "Port Road"), all, near(top));
        // The delvers' house, as near to the pit as there is room for it: nobody goes down without passing it.
        Layout.Wish brink = (x, z) -> near(gate).at(x, z) + l.back(x, z) / 2;
        for (int steepest = 9; steepest <= 21 && l.plots.stream().noneMatch(p -> p.kind() == Kind.HEADQUARTERS); steepest += 6) {
            if (l.place(Kind.HEADQUARTERS, Age.FIELD_STONE, lip, steepest, brink) == null) {
                l.place(Kind.HEADQUARTERS, Age.FIELD_STONE, all, steepest, brink);
            }
        }
        // Where everybody comes: what the ships bring is given out by the square, and water drawn near it and near the yard.
        first(l, Kind.MARKET, Age.PLANK, all, all, 9, near(heart));
        first(l, Kind.WELL, Age.FIELD_STONE, all, all, 6, near(heart));
        first(l, Kind.WELL, Age.FIELD_STONE, all, all, 6, near(top));
        first(l, Kind.INN, Age.PLASTER, lip, all, 8, near(gate));
        l.place(Kind.ASSAYER, Age.PLASTER, all, 7, near(heart));
        l.place(Kind.MAP_HOUSE, Age.FIELD_STONE, all, 7, near(heart));
        first(l, Kind.OUTFITTER, Age.PLASTER, lip, all, 7, near(gate));
        first(l, Kind.OUTFITTER, Age.PLANK, lip, all, 7, near(gate));
        first(l, Kind.INN, Age.PLANK, lip, all, 8, near(gate));
        // On a stream, for the wheel; the washing above the smoke.
        l.place(Kind.SMITHY, Age.FIELD_STONE, all, 8, (x, z) -> 3 * l.toWater(x, z) + near(heart).at(x, z) / 2);
        // Logs come down from the woods to it, and its boards go on by the rope.
        Plot saws = l.place(Kind.SAWMILL, Age.PLANK, all, 8, near(top));
        saws = saws == null ? l.place(Kind.SAWMILL, Age.PLANK, all, 13, near(top)) : saws;
        cutting(l, saws == null ? top : saws.door(), heart);
        // The hunter lives where the wood begins.
        Plot wood = l.plots.stream().filter(p -> p.kind() == Kind.CUTTING).findFirst().orElse(null);
        first(l, Kind.LODGE, Age.PLANK, named(l.streets, "Wood Path"), all, 9, near(wood == null ? top : wood.door()));
        l.place(Kind.WASH_HOUSE, Age.PLASTER, all, 7, (x, z) -> 3 * l.toWater(x, z) - l.back(x, z) / 2);
        first(l, Kind.BAKERY, Age.PLASTER, named(all, "High Street"), all, 8, near(heart));
        l.place(Kind.GRANARY, Age.FIELD_STONE, all, 8, near(top));
        first(l, Kind.MILL, Age.PLANK, all, all, 9, near(l.plots.getLast().kind() == Kind.GRANARY ? middle(l.plots.getLast()) : top));
        first(l, Kind.BUILDING_SITE, Age.PLANK, all, all, 8, near(saws == null ? top : middle(saws)));
        Plot rock = quarry(l, all, heart, top);
        for (int i = 0; i < 4; i++) {
            l.place(Kind.FARM, Age.FIELD_STONE, all, 7,
                    (x, z) -> along.at(x, z) < 25 ? Double.POSITIVE_INFINITY : near(heart).at(x, z) / 2 - Math.min(80, l.toWater(x, z)) - l.back(x, z) / 3);
        }
        for (Street s : all) {
            houses(l, s, (x, z) -> rock != null && near(middle(rock)).at(x, z) < 26 ? null : age(l, along.at(x, z), near(heart).at(x, z), near(top).at(x, z), x, z));
        }
        // The top of the slope: gentle, sunny, above the smoke, by the old farms.
        for (int i = 0; i < 7; i++) {
            l.placeNear(Kind.FIELD, Age.FIELD_STONE, top.x() + dryX * 60 + outX * 15, top.z() + dryZ * 60 + outZ * 15, 130, 8,
                    (x, z) -> l.back(x, z) < 190 ? Double.POSITIVE_INFINITY
                            : Math.hypot(x - top.x() - dryX * 60, z - top.z() - dryZ * 60) / 5);
        }
        return done(l, rope);
    }

    /** The square a little above the gate, and the town hall on its uphill side, where the ground takes both. */
    private Plot squareAndHall(Layout l, double outX, double outZ) {
        int ux = Math.abs(outX) >= Math.abs(outZ) ? (int) Math.signum(outX) : 0;
        int uz = ux == 0 ? (int) Math.signum(outZ) : 0;
        Plot bestSquare = null;
        Plot bestHall = null;
        double least = Double.POSITIVE_INFINITY;
        Spot gate = site.gate();
        for (int dz = -110; dz <= 110; dz += 4) {
            for (int dx = -110; dx <= 110; dx += 4) {
                int x = gate.x() + dx;
                int z = gate.z() + dz;
                double away = Math.hypot(dx, dz);
                if (away > 110 || away >= least) {
                    continue;
                }
                Plot square = l.plot(Kind.SQUARE, Age.PLASTER, x, z, ux, uz);
                Plot hall = l.plot(Kind.TOWN_HALL, Age.PLASTER, x + ux * (Kind.SQUARE.deep + 1),
                        z + uz * (Kind.SQUARE.deep + 1), ux, uz);
                if (!l.fits(square, 12, false) || !l.fits(hall, 30, false)) {
                    continue;
                }
                double w = away + 4 * (square.high() - square.low()) + 2 * (hall.high() - hall.low())
                        + 8 * Math.max(0, square.floor() - Math.min(square.low(), hall.low()) - TownGround.FOOTING);
                if (w < least) {
                    least = w;
                    bestSquare = square;
                    bestHall = hall;
                }
            }
        }
        l.take(bestHall);
        return l.take(bestSquare);
    }

    /** The hoist's wheel house by the falls, a lane to it, and the Wall of Names on the far bank. */
    private void hoist(Layout l, Spot heart, Layout.Wish along) {
        Spot fall = site.hoist();
        double wheel = along.at(fall.x(), fall.z());
        Plot house = l.placeNear(Kind.HOIST_HOUSE, Age.FIELD_STONE, fall.x(), fall.z(), 44, 12,
                (x, z) -> (along.at(x, z) < wheel ? 20 : 0) + 2 * l.toWater(x, z) + l.back(x, z));
        if (house == null) {
            return;
        }
        l.street("Hoist Lane", 4, heart, house.door(), 0.14f, false, 0);
        l.from(house.door());
        // It can stand in its own way: then a little further on.
        for (int beyond = 12; beyond <= 48; beyond += 12) {
            int past = beyond;
            Plot wall = l.placeNear(Kind.WALL_OF_NAMES, Age.FIELD_STONE, fall.x(), fall.z(), 70, 8,
                    (x, z) -> along.at(x, z) > wheel - past ? Double.POSITIVE_INFINITY
                            : Math.hypot(x - fall.x(), z - fall.z()) + l.back(x, z));
            if (wall == null || l.street("Wall Path", 3, house.door(), wall.door(), 0.2f, false, 0)) {
                return;
            }
            l.giveUp(wall);
        }
    }

    /** Where the town fells its timber: at the edge of the nearest wood, with a path from the saws. */
    /** Where stone is broken: with the hill behind it, the higher the better, and not under anybody's windows. */
    private Plot quarry(Layout l, List<Street> all, Spot heart, Spot top) {
        for (int steepest : new int[]{14, 18, 9}) {
            Plot found = l.placeFacing(Kind.QUARRY, Age.FIELD_STONE, all, steepest, p -> {
                double away = near(heart).at(p.middleX(), p.middleZ());
                int behind = p.high() - p.floor();
                return away < 60 || behind < 3 ? Double.POSITIVE_INFINITY : near(top).at(p.middleX(), p.middleZ()) / 5 - 7 * Math.min(8, behind);
            });
            if (found != null) {
                return found;
            }
        }
        first(l, Kind.QUARRY, Age.FIELD_STONE, all, all, 14, near(top));
        return l.plots.getLast().kind() == Kind.QUARRY ? l.plots.getLast() : null;
    }

    private void cutting(Layout l, Spot saws, Spot heart) {
        List<Plot> cutOff = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Plot cut = l.placeNear(Kind.CUTTING, Age.PLANK, saws.x(), saws.z(), 200, 11, (x, z) -> {
                double away = Math.hypot(x - saws.x(), z - saws.z());
                if (away < 45 || Math.hypot(x - heart.x(), z - heart.z()) < 70 || l.back(x, z) < 45
                        || cutOff.stream().anyMatch(p -> Math.hypot(p.middleX() - x, p.middleZ() - z) < 40)) {
                    return Double.POSITIVE_INFINITY;
                }
                double open = 0;
                for (int k = 0; k < 8; k++) {
                    double far = k % 2 == 0 ? 15 : 24;
                    double tx = x + far * Math.cos(k * Math.PI / 4);
                    double tz = z + far * Math.sin(k * Math.PI / 4);
                    // No tree stands by a street or in the water.
                    open += l.standing((int) tx, (int) tz, 4) ? 0.8 : Math.max(0, 0.8 - shape.forest((float) tx, (float) tz, l.back(x, z) < IslandShape.RING_WIDTH));
                }
                return open > 3.6 ? Double.POSITIVE_INFINITY : away / 3 + 16 * open;
            });
            if (cut == null) {
                return;
            }
            if (l.street("Wood Path", 3, saws, cut.door(), 0.2f, false, 0)) {
                // Homes keep away, or the wood would be felled for them.
                l.keepClear(middle(cut), middle(cut), 30);
                return;
            }
            l.giveUp(cut);
            cutOff.add(cut);
        }
    }

    /** Stone round the first farms, plaster near the hall and the yard, then planks, and canvas at the wet edge; null for no house. */
    private Age age(Layout l, double along, double fromHeart, double fromTop, double x, double z) {
        if (fromHeart > 150 && fromTop > 150) {
            return null;
        }
        // Nobody's neighbourhood ends at a line.
        double blur = 24 * (chance((int) x, (int) z, 1) - 0.5);
        double farm = l.plots.stream().filter(p -> p.kind() == Kind.FARM)
                .mapToDouble(p -> Math.hypot(p.middleX() - x, p.middleZ() - z)).min().orElse(1000);
        if (farm + blur < 34) {
            return Age.FIELD_STONE;
        }
        if (along + blur < -75) {
            return Age.CANVAS;
        }
        // Between the hall and the yard is where the first money went.
        return Math.min(fromHeart, 1.4 * fromTop) + blur < 88 && along + blur > -48 ? Age.PLASTER : Age.PLANK;
    }

    // ------------------------------------------------------------------ the port

    private Place port() {
        Spot quay = site.quay();
        Spot mooring = site.mooring();
        double r = Math.max(1, quay.distance(mooring));
        double inX = (quay.x() - mooring.x()) / r;
        double inZ = (quay.z() - mooring.z()) / r;
        Layout l = new Layout(shape, water, (int) (quay.x() + inX * 60), (int) (quay.z() + inZ * 60));
        way(l, "Port Road", quay, site.road().reversed());
        Street up = l.streets.isEmpty() ? null : l.streets.getFirst();
        l.from(quay);
        for (int side = -1; side <= 1; side += 2) {
            for (int reach = 120; reach >= 40; reach -= 20) {
                Spot end = shore(l, quay, -inZ * side, inX * side, reach);
                if (end != null && l.street("Quay Street", 6, quay, end, 0.12f, true, 0)) {
                    break;
                }
            }
        }
        lanes(l, up, "Back Lane", -inZ, inX, 150);
        l.pave(new Street("Jetty", 6, List.of(new Spot(quay.x(), 2, quay.z()), new Spot(mooring.x(), 2, mooring.z()))));

        List<Street> all = l.streets.stream().filter(s -> !s.name().equals("Jetty")).toList();
        List<Street> front = named(all, "Quay Street");
        List<Tower> rope = ropeway(l, all, all, near(quay));
        for (int i = 0; i < 4; i++) {
            l.place(Kind.WAREHOUSE, Age.PLANK, all, 9, near(quay));
        }
        first(l, Kind.WELL, Age.FIELD_STONE, all, all, 6, near(quay));
        l.place(Kind.HARBOUR_OFFICE, Age.PLASTER, all, 7, near(quay));
        first(l, Kind.TAVERN, Age.PLASTER, all, all, 8, near(quay));
        first(l, Kind.CHANDLER, Age.PLASTER, all, all, 7, near(quay));
        // Off to the side, on the water: boats are hauled out and fish dried away from the cranes.
        Layout.Wish aside = (x, z) -> 2 * l.toSea(x, z) + Math.abs(near(quay).at(x, z) - 80);
        first(l, Kind.BOAT_SHED, Age.PLANK, front, all, 9, aside);
        first(l, Kind.FISH_RACKS, Age.PLANK, front, all, 7, aside);
        l.place(Kind.FISH_RACKS, Age.PLANK, front, 7, aside);
        l.place(Kind.FISH_RACKS, Age.PLANK, front, 7, aside);
        // As far out as the land goes on either side.
        Plot light = l.placeNear(Kind.LIGHTHOUSE, Age.FIELD_STONE, mooring.x(), mooring.z(), 130, 12, (x, z) ->
                l.toSea(x, z) > 24 || l.toSea(x, z) < 8 ? Double.POSITIVE_INFINITY
                        : (x - quay.x()) * inX + (z - quay.z()) * inZ + near(quay).at(x, z) / 3);
        if (light != null) {
            l.street("Light Path", 3, quay, light.door(), 0.25f, false, 1);
        }
        for (Street s : all) {
            houses(l, s, (x, z) -> near(quay).at(x, z) > 170 ? null : near(quay).at(x, z) > 125 ? Age.FIELD_STONE
                    : chance((int) x, (int) z, 3) < 0.5 ? Age.PLASTER : Age.PLANK);
        }
        return done(l, rope);
    }

    /** A place by the sea about this far along the shore in a direction, or null. */
    private static Spot shore(Layout l, Spot from, double dx, double dz, int reach) {
        Spot best = null;
        double least = Double.POSITIVE_INFINITY;
        for (int z = from.z() - reach; z <= from.z() + reach; z += 2) {
            for (int x = from.x() - reach; x <= from.x() + reach; x += 2) {
                double along = (x - from.x()) * dx + (z - from.z()) * dz;
                if (along < reach / 3.0 || !l.dry(x, z)) {
                    continue;
                }
                double w = Math.abs(Math.hypot(x - from.x(), z - from.z()) - reach) + 2 * Math.abs(l.toSea(x, z) - 10)
                        - along / 4;
                if (w < least) {
                    least = w;
                    best = l.spot(x, z);
                }
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ both

    /** Lanes off a street's first {@code until} blocks on both sides, along the contours, and steps from each to the one below. */
    private void lanes(Layout l, Street from, String name, double sideX, double sideZ, int until) {
        if (from == null) {
            return;
        }
        List<Spot> ends = new ArrayList<>();
        double run = 0;
        double next = LANE_EVERY * 0.6;
        List<Spot> path = from.path();
        Spot[] below = new Spot[2];
        for (int i = 1; i < path.size(); i++) {
            run += path.get(i).distance(path.get(i - 1));
            Spot at = path.get(i);
            if (run > until) {
                break;
            }
            // Not at the far end, where the street is about to arrive somewhere.
            if (run < next || at.distance(path.getLast()) < 40 || !l.inside(at.x(), at.z(), 60)) {
                continue;
            }
            next = run + LANE_EVERY;
            for (int side = 0; side < 2; side++) {
                int s = side == 0 ? 1 : -1;
                for (int reach = LANE_LENGTH; reach >= 45; reach -= 20) {
                    Spot end = level(l, at.x() + sideX * s * reach, at.z() + sideZ * s * reach, -1, at.y(), 34);
                    // One lane to a stretch of slope, however the street winds.
                    if (end == null || ends.stream().anyMatch(e -> e.distance(end) < 30)) {
                        continue;
                    }
                    if (!l.street(name, 4, at, end, 0.08f, false, 6)) {
                        continue;
                    }
                    ends.add(end);
                    List<Spot> lane = l.streets.getLast().path();
                    Spot half = lane.get(lane.size() * 3 / 5);
                    if (below[side] != null && below[side].distance(half) < 90) {
                        l.street("Steps", 3, below[side], half, 0.35f, false, 6);
                    }
                    below[side] = half;
                    break;
                }
            }
        }
    }

    /** The dry spot near a place that is nearest a height, and this far back from the lip if that is given. */
    private static Spot level(Layout l, double x, double z, int back, int y, int within) {
        Spot best = null;
        double least = Double.POSITIVE_INFINITY;
        for (int dz = -within; dz <= within; dz += 2) {
            for (int dx = -within; dx <= within; dx += 2) {
                if (!l.inside(x + dx, z + dz, 10) || !l.dry(x + dx, z + dz)) {
                    continue;
                }
                Spot s = l.spot(x + dx, z + dz);
                double w = 2 * Math.abs(s.y() - y) + Math.hypot(dx, dz) / 4
                        + (back < 0 ? 0 : 2 * Math.abs(l.back(s.x(), s.z()) - back));
                if (w < least) {
                    least = w;
                    best = s;
                }
            }
        }
        return best;
    }

    /** The part of the road between town and port that is on this ground, laid afresh in finer steps. */
    private static void way(Layout l, String name, Spot from, List<Spot> road) {
        Spot last = null;
        for (Spot s : road) {
            if (!l.inside(s.x(), s.z(), 12)) {
                break;
            }
            last = s;
        }
        if (last != null) {
            l.street(name, 5, from, last, 0.16f, false, 0);
        }
    }

    /** A place on the streets a building belongs on, or on any if there is none, on steeper ground if it must. */
    private static void first(Layout l, Kind kind, Age age, List<Street> best, List<Street> all, int steepest, Layout.Wish wish) {
        if (l.place(kind, age, best, steepest, wish) == null && l.place(kind, age, all, steepest, wish) == null) {
            l.place(kind, age, all, steepest + 5, wish);
        }
    }

    /** How old a home would be somewhere, or null where there would be none. */
    private interface Ages {
        Age at(double x, double z);
    }

    /** Fills both sides of a street with homes, with gaps, some long and some small. */
    private void houses(Layout l, Street s, Ages ages) {
        for (int side = -1; side <= 1; side += 2) {
            double free = 0;
            double run = 0;
            for (int i = 0; i < s.path().size(); i++) {
                Spot p = s.path().get(i);
                run += i == 0 ? 0 : p.distance(s.path().get(i - 1));
                if (run < free) {
                    continue;
                }
                Age age = ages.at(p.x(), p.z());
                if (age == null) {
                    continue;
                }
                double dice = chance(p.x(), p.z(), 2 + side);
                Kind kind = age == Age.CANVAS ? Kind.TENT
                        : dice < 0.25 ? Kind.LONG_HOUSE : dice < 0.6 ? Kind.HOUSE : Kind.SMALL_HOUSE;
                Plot plot = l.beside(s, i, side, kind, age, 7);
                if (plot == null && age == Age.FIELD_STONE) {
                    // Too steep for stone: someone came later, with timber.
                    plot = l.beside(s, i, side, kind, Age.PLANK, 7);
                }
                if (plot != null) {
                    l.take(plot);
                    free = run + kind.front + 1 + (chance(p.x(), p.z(), 7) < 0.2 ? 7 : 0);
                }
            }
        }
    }

    private float chance(int x, int z, int salt) {
        int h = IslandShape.mix(IslandShape.mix(seed, x, z), salt, 0x7091);
        return (h >>> 8 & 1023) / 1024f;
    }

    private static Layout.Wish near(Spot s) {
        return (x, z) -> Math.hypot(x - s.x(), z - s.z());
    }

    private static Spot middle(Plot p) {
        return new Spot((int) p.middleX(), p.floor(), (int) p.middleZ());
    }

    private static List<Street> named(List<Street> streets, String... names) {
        return streets.stream().filter(s -> List.of(names).contains(s.name())).toList();
    }
}
