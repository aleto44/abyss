package com.example.abyss.life;

import com.example.abyss.world.gen.island.Buildings;
import com.example.abyss.world.gen.island.Lift;
import com.example.abyss.world.gen.island.TownMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The town's day and night: who works when, and that everybody else gets to sleep. */
@Tag("slow") // all of it is in gather(), so no test looks slow by itself
class NightsTest {

    private static final TownMap MAP = TownMap.of(42);
    /** With all the ways about town they looked at, which is much to keep: only as long as these tests run. */
    private static Cast cast;

    @BeforeAll
    static void gather() {
        cast = Life.cast(42, new ArrayList<>(), new Clock());
    }

    @AfterAll
    static void letGo() {
        cast = null;
    }

    /** Town time in the middle of so many half hours of its second day. */
    private static double half(int k) {
        return Clock.DAY * (1 + (k + 0.5) / 48);
    }

    private static List<Person> atWork(double t) {
        return cast.people.stream().filter(p -> !(p.doings instanceof Workday w) || w.since(t) < w.secs).toList();
    }

    @Test
    void theLiftsAreWorkedAtEveryHour() {
        Timeline.Moment m = new Timeline.Moment();
        for (int k = 0; k < 48; k++) {
            double t = half(k);
            List<Person> crew = atWork(t).stream().filter(p -> p.role.equals("capstan hand")).toList();
            for (Lift l : MAP.lifts) {
                long here = crew.stream().filter(p -> {
                    p.doings.at(t, m);
                    return Math.hypot(m.x - l.topX, m.z - l.topZ) < 30 && Math.abs(m.y - l.topY) < 12;
                }).count();
                assertTrue(here >= 2, "at " + k / 2.0 + " o'clock only " + here + " turn the lift at " + (int) l.topX + ", " + (int) l.topZ);
            }
        }
    }

    @Test
    void whatAPlayerNeedsIsThereAtEveryHour() {
        for (int k = 0; k < 48; k++) {
            List<String> there = atWork(half(k)).stream().map(p -> p.role).toList();
            assertTrue(there.contains("leader") && there.contains("scribe"), "nobody to deal with in the hall at " + k / 2.0);
        }
    }

    @Test
    void whoeverHasHoursSleepsAndMostDoSoAtNight() {
        assertTrue(cast.homeless.isEmpty(), () -> "without a bed: " + cast.homeless);
        Timeline.Moment m = new Timeline.Moment();
        int[] asleep = new int[24];
        int all = 0;
        for (Person p : cast.people) {
            if (!(p.doings instanceof Workday w) || w.every > Clock.DAY) {
                continue; // a long haul goes round every other day
            }
            all++;
            int own = 0;
            for (int h = 0; h < 48; h++) {
                p.doings.at(half(h), m);
                if (m.doing == Actor.Doing.SLEEP) {
                    own++;
                    asleep[h / 2]++;
                }
            }
            // Whoever lives far from their work gets under four hours, of which half hours may miss some.
            assertTrue(own >= 5, p.id + " sleeps " + own / 2.0 + " hours");
        }
        assertTrue(asleep[1] > all, "of " + all + " only " + asleep[1] / 2 + " sleep at one in the morning");
        assertTrue(asleep[12] < all, "of " + all + ", " + asleep[12] / 2 + " sleep at noon");
        assertTrue(asleep[12] > 0, "nobody who worked through the night sleeps at noon");
    }

    /** Where ten sleep rough already, the eleventh finds a place too. */
    @Test
    void thereIsRoomForOneMoreBlanket() {
        Nights nights = new Nights(cast);
        double[] by = MAP.start();
        List<Nights.Place> first = nights.camp(by);
        assertEquals(10, first.size());
        first.forEach(p -> p.take(0, 600));
        List<Nights.Place> then = nights.camp(by);
        assertTrue(then.stream().anyMatch(p -> p.free(100, 300)), "all of " + then.size() + " are taken");
    }

    /** Those of the watch go about, among the houses: not one spot, nor up the road over the pass. */
    @Test
    void theWatchGoesRoundTheStreets() {
        Timeline.Moment m = new Timeline.Moment();
        int watch = 0;
        for (Person p : cast.people) {
            if (!p.role.equals("guard") || !(p.doings instanceof Workday w) || w.every > Clock.DAY) {
                continue;
            }
            List<double[]> stops = new ArrayList<>();
            for (double u = 0; u < w.secs; u++) {
                w.work.at(w.from + u, m);
                if (m.doing != Actor.Doing.WALK && stops.stream().noneMatch(s -> Math.hypot(s[0] - m.x, s[1] - m.z) < 8)) {
                    stops.add(new double[]{m.x, m.z});
                }
            }
            watch += stops.size() >= 4 ? 1 : 0;
            for (double[] s : stops) {
                double house = MAP.buildings.stream().mapToDouble(b -> Math.hypot(b.x() + b.width() / 2.0 - s[0], b.z() + b.depth() / 2.0 - s[1])).min().orElseThrow();
                assertTrue(house < 60, p.id + " stands " + (int) house + " blocks from any house");
            }
        }
        assertTrue(watch >= 7, "only " + watch + " of the watch have a round");
    }

    @Test
    void aDayJoinsUpWithTheNext() {
        Timeline.Moment a = new Timeline.Moment();
        Timeline.Moment b = new Timeline.Moment();
        for (Person p : cast.people) {
            if (p.doings instanceof Workday w && w.every == Clock.DAY) {
                p.doings.at(Clock.DAY + 777, a);
                p.doings.at(2 * Clock.DAY + 777, b);
                assertEquals(a.doing == Actor.Doing.SLEEP, b.doing == Actor.Doing.SLEEP, p.id);
                assertTrue(w.since(Clock.DAY + 777) < w.secs || Math.hypot(a.x - b.x, a.z - b.z) < 0.01, p.id + " is somewhere else at home");
            }
        }
    }

    @Test
    void somebodyLightsTheStreets() {
        List<TownMap.Flame> posts = MAP.flames.stream().filter(f -> f.what() == Buildings.Flame.POST && f.way() != null && f.way().way() < 2).toList(); // on the road and at the lifts whoever works there sees to it
        assertTrue(posts.size() > 60, posts.size() + " lanterns");
        long lit = posts.stream().filter(cast.rounds::containsKey).count();
        assertTrue(lit > posts.size() * 0.6, "somebody comes to " + lit + " of " + posts.size());
        for (TownMap.Flame f : posts) {
            double[] both = cast.rounds.get(f);
            if (both != null && !Double.isNaN(both[0])) {
                assertTrue(both[0] > 17.5 && both[0] < 22, "lit at " + both[0]);
            }
        }
    }

    @Test
    void theLiftsHaveLightToWorkBy() {
        for (int k = 0; k < MAP.lifts.size(); k++) {
            int lift = k;
            List<TownMap.Flame> over = MAP.flames.stream().filter(f -> f.what() == Buildings.Flame.HANGING && f.way() != null && f.way().number() == lift).toList();
            assertTrue(over.size() >= 2, "lift " + k + " has " + over.size() + " lamps");
            for (TownMap.Flame f : over) {
                double[] h = TownLamps.hours(f, null, List.of());
                assertTrue(h.length == 2 && Clock.within(23, h[0], h[1]) && Clock.within(4, h[0], h[1]) && !Clock.within(12, h[0], h[1]), "a lamp at lift " + lift);
            }
        }
    }
}
