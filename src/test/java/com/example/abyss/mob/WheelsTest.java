package com.example.abyss.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.throat.ThroatGenerator;
import com.example.abyss.world.water.OceaniaSea;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The flocks that stay where they live. */
class WheelsTest {

    private static final double NOON = hour(12);

    private static double hour(double hour) {
        for (double t = 0; t < 2400; t += 1) {
            if (Math.abs(com.example.abyss.world.air.Day.hourOf(t) - hour) < 0.011) {
                return t;
            }
        }
        throw new IllegalArgumentException(hour + "");
    }

    private static Wheels wheels(long seed) {
        Wheels w = new Wheels(seed);
        w.old = a -> new double[]{1000, 0};
        w.ready();
        return w;
    }

    private static List<Sweeps.Stream> all(Wheels w, double age, double now) {
        List<Sweeps.Stream> out = new ArrayList<>();
        w.flying(out, age, now, 0, -6000, 0, 1e9, false);
        return out;
    }

    @ParameterizedTest
    @ValueSource(longs = {42, 7, 99})
    void theyLiveInTheThroatOverTheSplintersAndOverTheSeaAndNotInTheClouds(long seed) {
        Wheels w = wheels(seed);
        int[] n = new int[3];
        for (Wheels.Flock f : w.all()) {
            Layer at = Layer.forY((int) (f.y() + f.up()));
            boolean land = at == Layer.THE_SPLINTERS || at == Layer.CLOUD_FLOOR && f.y() < Layer.CLOUD_FLOOR.getYEnd() + 900;
            assertTrue(at == Layer.THE_THROAT || land || at == Layer.OCEANIA, f + " in " + at);
            n[at == Layer.THE_THROAT ? 0 : land ? 1 : 2]++;
        }
        assertEquals(4, n[0]);
        assertTrue(n[1] >= 7, n[1] + " over the land");
        assertTrue(n[2] >= 10, n[2] + " over the sea");
    }

    /**
     * From one picture to the next none of them is suddenly somewhere else: not when a kite comes down on them again and again, not when they are put up twice, and not
     * those far off, whose ways are worked out less often.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void nobodyJumps(boolean far) {
        Wheels w = wheels(42);
        double dt = 1 / 60.0;
        double worst = 0;
        String where = "";
        for (int nr : new int[]{Wheels.GUEST + 1, Wheels.GUEST + 2, Wheels.GUEST + 7, Wheels.GUEST + 16}) {
            Wheels.Flock f = w.flock(nr);
            double[][] was = new double[2][18 * 3];
            double[] p = new double[4];
            int seen = 0;
            for (double age = 5000; age < 5330; age += dt) {
                int frame = (int) Math.round((age - 5000) / dt);
                if (frame % (21 * 60) == 600) {
                    w.stooped(nr, 1, -2, 0.5, age);
                }
                if (frame % (47 * 60) == 900) {
                    w.blast(f.x() + 40, f.y() + f.up(), f.z(), age, NOON);
                }
                List<Sweeps.Stream> out = new ArrayList<>();
                w.flying(out, age, NOON, f.x() + (far ? 1200 : 0), f.y() + f.up(), f.z(), 1500, far);
                double[] is = new double[18 * 3];
                for (Sweeps.Stream s : out) {
                    if (s.seed == nr) {
                        for (int o = 0; o < 3; o++) {
                            s.place(s.at(o / 2.0), p);
                            System.arraycopy(p, 0, is, (s.party * 3 + o) * 3, 3);
                        }
                    }
                }
                if (++seen > 2) {
                    for (int i = 0; i < is.length; i += 3) {
                        double jerk = Deep.far(is[i] - 2 * was[0][i] + was[1][i], is[i + 1] - 2 * was[0][i + 1] + was[1][i + 1], is[i + 2] - 2 * was[0][i + 2] + was[1][i + 2]);
                        if (jerk > worst) {
                            worst = jerk;
                            where = "flock " + nr + ", party " + i / 9 + ", " + i / 3 % 3 + " at " + (age - 5000);
                        }
                    }
                }
                was[1] = was[0];
                was[0] = is;
            }
        }
        System.out.printf("[flocks] the worst jump %.3f blocks, %s%n", worst, where);
        assertTrue(worst < 0.6, worst + ": " + where);
    }

    /** Neither through the wall of the Throat, nor under the water; and nowhere at more than a bird's pace. */
    @ParameterizedTest
    @ValueSource(longs = {42, 7, 99})
    void theyKeepClearOfWallAndWaterAndFlyNoFasterThanBirds(long seed) {
        Wheels w = wheels(seed);
        double fastest = 0;
        for (double age = 1000; age < 1900; age += 3.7) {
            for (Sweeps.Stream s : all(w, age, NOON)) {
                for (int i = 0; i < Sweeps.POINTS; i++) {
                    double x = s.way[i * 4];
                    double y = s.way[i * 4 + 1];
                    double z = s.way[i * 4 + 2];
                    double wide = s.way[i * 4 + 3];
                    if (Layer.forY((int) y) == Layer.THE_THROAT) {
                        double wall = ThroatGenerator.wallAt((int) y, (float) Math.atan2(z, x));
                        assertTrue(Math.hypot(x, z) + wide * 0.6 < wall, s.seed + " at " + Math.hypot(x, z) + ", " + wide + " wide, of " + wall);
                    } else if (Layer.forY((int) y) == Layer.OCEANIA) {
                        assertTrue(y - wide * 0.7 > OceaniaSea.LEVEL, s.seed + " at " + (y - OceaniaSea.LEVEL) + ", " + wide + " wide");
                    }
                    if (i > 0) {
                        fastest = Math.max(fastest, Deep.far(x - s.way[i * 4 - 4], y - s.way[i * 4 - 3], z - s.way[i * 4 - 2]) / (s.flies / (Sweeps.POINTS - 1)));
                    }
                }
            }
        }
        System.out.printf("[flocks] fastest %.1f blocks a second%n", fastest);
        assertTrue(fastest < 42, fastest + "");
    }

    @Test
    void theySleepAtNightAndComeThroughTheCloudsTwiceADay() {
        Wheels w = wheels(42);
        assertTrue(all(w, 1000, hour(23)).isEmpty());
        assertEquals(w.all().size() * Wheels.PARTIES.length, all(w, 1000, NOON).size());
        int through = 0;
        for (double now = 0; now < 2400; now += 10) {
            through += all(w, 5000 + now, now).stream().anyMatch(s -> s.seed >= Wheels.COMING) ? 10 : 0;
        }
        assertTrue(through > 200 && through < 400, through + " seconds of a day in the clouds");
    }

    @Test
    void aBlastDrivesThemOffAndTheyComeBack() {
        Wheels w = wheels(42);
        Wheels.Flock f = w.all().stream().filter(o -> o.log() != null).findFirst().orElseThrow();
        java.util.function.ToDoubleFunction<Double> off = age -> {
            Sweeps.Stream s = all(w, age, NOON).stream().filter(o -> o.seed == f.nr()).findFirst().orElseThrow();
            int i = Sweeps.POINTS / 2 * 4;
            return Deep.far(s.way[i] - f.x(), s.way[i + 1] - f.y(), s.way[i + 2] - f.z());
        };
        double at = 1000; // while the first of them are where the flock is
        while (!w.together(f, 0, at, NOON) || !w.together(f, 0, at + 8, NOON) || !w.together(f, 0, at + 100, NOON)) {
            at += 10;
        }
        double before = off.applyAsDouble(at + 100);
        double calm = off.applyAsDouble(at + 8);
        w.blast(f.x(), f.y(), f.z(), at, NOON);
        double scared = off.applyAsDouble(at + 8);
        assertTrue(scared > calm + 30, calm + " and " + scared);
        assertEquals(before, off.applyAsDouble(at + 100), 0.05);
    }

    private static double[] middle(Sweeps.Stream s) {
        double[] p = new double[4];
        s.place(0.5, p);
        return p;
    }

    /** A flock isn't one thing: now all of it flies together, now it is in several places, now it sits; and by evening all are back. */
    @Test
    void theyComeApartAndSitDownAndComeTogether() {
        Wheels w = wheels(42);
        List<List<Sweeps.Stream>> hours = new ArrayList<>();
        for (double age = 12000; age < 12000 + 10 * Wheels.ROUND; age += 6) {
            hours.add(all(w, age, NOON));
        }
        for (Wheels.Flock f : w.all().stream().filter(o -> o.nr() != Wheels.GUEST).toList()) {
            int together = 0;
            int apart = 0;
            int some = 0;
            int all = 0;
            int n = 0;
            StringBuilder when = new StringBuilder();
            for (List<Sweeps.Stream> then : hours) {
                double age = 12000 + 6 * n++;
                List<Sweeps.Stream> mine = then.stream().filter(s -> s.seed == f.nr()).toList();
                assertEquals(Wheels.PARTIES.length, mine.size());
                double far = 0;
                for (Sweeps.Stream s : mine) {
                    double[] a = middle(mine.getFirst());
                    double[] b = middle(s);
                    far = Math.max(far, Deep.far(a[0] - b[0], a[1] - b[1], a[2] - b[2]));
                }
                long sit = mine.stream().filter(Sweeps.Stream::sits).count();
                together += sit == 0 && far < 75 ? 1 : 0;
                apart += far > 90 ? 1 : 0;
                some += sit > 0 ? 1 : 0;
                all += sit == mine.size() ? 1 : 0;
                if (sit == mine.size() && when.length() < 60) {
                    when.append(String.format(" %.0f", age - 12000));
                }
            }
            if (f.nr() % 5 == 1 || Layer.forY((int) (f.y() + f.up())) == Layer.THE_THROAT) {
                System.out.printf("[flock %d in %s] together %d%%, apart %d%%, some sit %d%%, all sit %d%%:%s%n", f.nr(), Layer.forY((int) (f.y() + f.up())), 100 * together / n, 100 * apart / n, 100 * some / n, 100 * all / n, when);
            }
            assertTrue(f.sites().size() >= 1, f + "");
            assertTrue(together > 0.1 * n && some > 0.12 * n && apart > 0, f.nr() + ": " + together + ", " + apart + ", " + some + " of " + n);
        }
        for (double age = 12000; age < 14000; age += 40) {
            assertTrue(all(w, age, hour(18.3)).stream().noneMatch(s -> s.site != null), "some still sit at dusk");
        }
    }

    /** Those of the Throat are on the wall whenever it blows too hard to fly in, the last of them before the front comes, at any hour; and in between they are out. */
    @Test
    void inTheThroatTheyAreOnTheWallBeforeTheWindComes() {
        Wheels w = wheels(42);
        List<Wheels.Flock> throat = w.all().stream().filter(Wheels::braces).toList();
        assertEquals(4, throat.size());
        for (double from : new double[]{hour(5), hour(7), hour(12), hour(16), hour(19)}) {
            int out = 0;
            int looks = 0;
            for (double t = 0; t < 600; t += 1) {
                double age = 30000 + t;
                double now = from + t;
                for (Wheels.Flock f : throat) {
                    float up = (float) (f.y() - ThroatGenerator.BOTTOM) / (ThroatGenerator.TOP - ThroatGenerator.BOTTOM);
                    boolean blows = com.example.abyss.world.air.Breath.gale((float) age, up, 0);
                    double awake = Wheels.up(f, age, com.example.abyss.world.air.Day.hourOf(now));
                    if (awake <= 0) {
                        continue;
                    }
                    for (Sweeps.Stream s : all(w, age, now)) {
                        if (s.seed == f.nr()) {
                            looks++;
                            out += s.sits() ? 0 : 1;
                            assertTrue(!blows || s.sits(), "flock " + f.nr() + ", party " + s.party + " flies in it, at " + age % 300 + " of the breath, hour " + com.example.abyss.world.air.Day.hourOf(now));
                        }
                    }
                }
            }
            System.out.printf("[throat] from hour %.0f: out %d%% of the time%n", com.example.abyss.world.air.Day.hourOf(from), 100 * out / Math.max(1, looks));
        }
    }

    /** Whoever walks up to those that sit puts them up, and the party is off to the others. */
    @Test
    void thoseThatSitArePutUp() {
        Wheels w = wheels(42);
        double age = 12000;
        Sweeps.Stream sits = null;
        while (sits == null) {
            age += 5;
            sits = all(w, age, NOON).stream().filter(s -> s.sits() && s.landed() < 20 && s.seed != Wheels.GUEST).findFirst().orElse(null);
        }
        int nr = sits.seed;
        int party = sits.party;
        w.puts(sits, age);
        Sweeps.Stream then = all(w, age + 0.5, NOON).stream().filter(s -> s.seed == nr && s.party == party).findFirst().orElseThrow();
        assertTrue(!then.sits() && then.up() > 0.3 && then.up() < 0.7, then.up() + "");
        Sweeps.Stream later = all(w, age + 12, NOON).stream().filter(s -> s.seed == nr && s.party == party).findFirst().orElseThrow();
        assertTrue(later.site == null, "still there");
    }
}
