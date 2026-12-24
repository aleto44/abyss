package com.example.abyss.world.gen.island;

import com.example.abyss.world.gen.island.IslandSites.Spot;
import com.example.abyss.world.gen.island.TownPlan.Kind;
import com.example.abyss.world.gen.island.TownPlan.Place;
import com.example.abyss.world.gen.island.TownPlan.Plan;
import com.example.abyss.world.gen.island.TownPlan.Plot;
import com.example.abyss.world.gen.island.TownPlan.Street;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("slow")
class TownPlanTest {

    /** What a town or a port isn't itself without. */
    private static final Set<Kind> TOWN = EnumSet.of(Kind.TOWN_HALL, Kind.SQUARE, Kind.YARD, Kind.ROPE_STATION,
            Kind.HOIST_HOUSE, Kind.INN, Kind.OUTFITTER, Kind.ASSAYER, Kind.MAP_HOUSE, Kind.SMITHY, Kind.FARM, Kind.FIELD,
            Kind.SAWMILL, Kind.CUTTING, Kind.BAKERY, Kind.GRANARY, Kind.MARKET, Kind.WELL, Kind.MILL, Kind.LODGE, Kind.BUILDING_SITE, Kind.QUARRY, Kind.HEADQUARTERS);
    private static final Set<Kind> PORT = EnumSet.of(Kind.WAREHOUSE, Kind.HARBOUR_OFFICE, Kind.ROPE_STATION, Kind.TAVERN, Kind.WELL, Kind.FISH_RACKS);

    @ParameterizedTest
    @ValueSource(longs = {42, 1749940626, -1155869325, 431529176, 1761283695, -953841937})
    void everySeedHasATownAndAPortThatWork(long seed) {
        assertEquals(List.of(), problems(seed));
    }

    static List<String> problems(long seed) {
        Plan plan = TownPlan.forSeed(seed);
        List<String> wrong = new ArrayList<>();
        check(wrong, seed, "town", plan.town(), TOWN, 50);
        check(wrong, seed, "port", plan.port(), PORT, 8);
        return wrong;
    }

    /** Turned further, the rope runs back along the station's own wall, and its two sides through one another. On seed 3 the nearest street has only such plots. */
    @ParameterizedTest
    @ValueSource(longs = {3, 42, 1749940626, -1155869325, 431529176})
    void theRopeLeavesItsStationsTowardsThePass(long seed) {
        Plan plan = TownPlan.forSeed(seed);
        for (Place place : List.of(plan.town(), plan.port())) {
            Plot station = place.plots().stream().filter(p -> p.kind() == Kind.ROPE_STATION).findFirst().orElseThrow();
            double off = TownPlan.turned(station, plan.site().pass());
            assertTrue(off <= TownPlan.TURNED, () -> station + " is turned " + off + " degrees away");
        }
    }

    private static void expect(List<String> wrong, boolean right, String message) {
        if (!right) {
            wrong.add(message);
        }
    }

    private static void check(List<String> wrong, long seed, String name, Place place, Set<Kind> needed, int homes) {
        String on = " in the " + name + " of seed " + seed;
        for (Kind k : needed) {
            expect(wrong, place.plots().stream().anyMatch(p -> p.kind() == k), "no " + k + on);
        }
        long houses = place.plots().stream().filter(p -> p.kind().home()).count();
        expect(wrong, houses >= homes, "only " + houses + " homes" + on);
        connected(wrong, place.streets(), on);

        IslandShape shape = new IslandShape(seed);
        for (int i = 0; i < place.plots().size(); i++) {
            Plot p = place.plots().get(i);
            for (Plot q : place.plots().subList(0, i)) {
                expect(wrong, p.x() >= q.x() + q.width() || q.x() >= p.x() + p.width()
                        || p.z() >= q.z() + q.depth() || q.z() >= p.z() + p.depth(), p + " stands on " + q + on);
            }
            boolean land = true;
            boolean dry = true;
            for (int z = p.z(); z < p.z() + p.depth(); z++) {
                for (int x = p.x(); x < p.x() + p.width(); x++) {
                    double r = Math.hypot(x, z);
                    float h = shape.height(x, z);
                    land &= h > 0 && r > shape.pitRadius((float) (x / r), (float) (z / r));
                    dry &= !IslandWater.forSeed(seed).isWater(x, (int) Math.floor(h), z);
                }
            }
            expect(wrong, land, p + " is off the land" + on);
            expect(wrong, dry, p + " stands in water" + on);
            if (!p.kind().open && p.kind() != Kind.FIELD) {
                double door = place.streets().stream().mapToDouble(s -> distance(s, p.door().x(), p.door().z())).min().orElse(1000);
                boolean onSquare = place.plots().stream().anyMatch(q -> q.kind().open && p.door().x() >= q.x() && p.door().z() >= q.z()
                        && p.door().x() < q.x() + q.width() && p.door().z() < q.z() + q.depth());
                expect(wrong, onSquare || door <= 9, "no street comes to the door of " + p + ", nearest " + door + on);
                for (Street s : place.streets()) {
                    expect(wrong, s.path().stream().noneMatch(t -> t.x() >= p.x() && t.z() >= p.z()
                            && t.x() < p.x() + p.width() && t.z() < p.z() + p.depth()), s.name() + " runs through " + p + on);
                }
            }
        }
    }

    /** Every street can be walked to from the first. */
    private static void connected(List<String> wrong, List<Street> streets, String on) {
        List<Street> reached = new ArrayList<>(List.of(streets.getFirst()));
        List<Street> left = new ArrayList<>(streets.subList(1, streets.size()));
        for (int i = 0; i < reached.size(); i++) {
            Street from = reached.get(i);
            List<Street> joined = left.stream().filter(s -> meet(s, from)).toList();
            reached.addAll(joined);
            left.removeAll(joined);
        }
        left.forEach(s -> wrong.add(s.name() + " is cut off, from " + s.path().getFirst() + on));
    }

    private static boolean meet(Street a, Street b) {
        double near = (a.width() + b.width()) / 2.0 + 1;
        return a.path().stream().anyMatch(p -> distance(b, p.x(), p.z()) <= near)
                || b.path().stream().anyMatch(p -> distance(a, p.x(), p.z()) <= near);
    }

    private static double distance(Street s, double x, double z) {
        double least = Double.MAX_VALUE;
        for (int i = 1; i < s.path().size(); i++) {
            Spot a = s.path().get(i - 1);
            Spot b = s.path().get(i);
            double dx = b.x() - a.x();
            double dz = b.z() - a.z();
            double t = Math.clamp(((x - a.x()) * dx + (z - a.z()) * dz) / (dx * dx + dz * dz), 0.0, 1.0);
            least = Math.min(least, Math.hypot(a.x() + dx * t - x, a.z() + dz * t - z));
        }
        return least;
    }

    @Test
    void theSameSeedGivesTheSamePlan() {
        assertEquals(TownPlan.forSeed(42L), TownPlan.plan(42L, IslandSites.forSeed(42L)));
    }
}
