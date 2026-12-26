package com.example.abyss.mob;

import com.example.abyss.sound.Sound;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.gen.Layer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Those below the forest: what they do about each other, and that what can be read from them is true every time. */
class DeepLifeTest {

    /** A floor with somebody on it who is far enough away to be nobody's business. */
    private static Arena arena() {
        Arena a = new Arena(-20, 3);
        a.pit.empty();
        a.one.x = a.one.z = 80;
        return a;
    }

    private static <T extends Deep> List<T> put(Arena a, Home.Kind kind, Class<T> of, double x, double up, double z) {
        int was = a.pit.mobs().size();
        a.pit.put(kind.name(), x, a.floor + up, z, 0, 5);
        return a.pit.mobs().subList(was, a.pit.mobs().size()).stream().map(of::cast).toList();
    }

    // ------------------------------------------------------------------ each other

    @ParameterizedTest
    @CsvSource({"KETTLEBACK, GLASSCRABS, 0", "HEELERS, TUMBLERS, 0", "HEELERS, LISTENER, 1", "GLIDERS, TUMBLERS, 0", "EELS, CLIMBERS, 1"})
    void whoIsHungryGoesForWhatItEatsAndWhoIsFullDoesNot(Home.Kind hunter, Home.Kind prey, double up) {
        for (boolean hungry : new boolean[]{true, false}) {
            Arena a = arena();
            put(a, prey, Deep.class, 7, up, 0);
            List<Deep> of = put(a, hunter, Deep.class, 0, up, 0);
            boolean goes = false;
            for (int i = 0; i < 40; i++) {
                for (Deep d : of) {
                    d.food = hungry ? 0.1f : 1;
                }
                a.run(0.25);
                goes |= of.stream().anyMatch(d -> d.prey != null && d.prey.home.kind() == prey);
            }
            assertEquals(hungry, goes, hunter + " and " + prey);
        }
    }

    @ParameterizedTest
    @CsvSource({"LISTENER, GLIDERS, 5", "KETTLEBACK, GLASSCRABS, 0"})
    void whatIsHuntedMindsWhoeverHuntsIt(Home.Kind hunter, Home.Kind prey, double up) {
        Arena a = arena();
        List<Deep> of = put(a, prey, Deep.class, 6, up, 0);
        a.run(1);
        List<Deep> by = put(a, hunter, Deep.class, 0, up, 0);
        boolean minds = false;
        for (int i = 0; i < 48; i++) {
            by.forEach(d -> d.food = 0.1f);
            a.run(0.25);
            minds |= of.stream().anyMatch(d -> d.afraid > 0);
        }
        assertTrue(minds, prey + " before " + hunter);
    }

    /** On a thin plank it sees them against the light; with a broad limb under them, leaves. */
    @ParameterizedTest
    @CsvSource({"0, true", "9, false"})
    void theUndershadowSeesWhoeverHasNoLimbUnderThem(int wide, boolean rises) {
        Arena a = arena();
        for (int x = -9; x <= 9; x++) {
            for (int z = -wide; z <= wide; z++) {
                a.world.setBlock(x, a.floor + 54, z, com.example.abyss.world.voxel.VoxelType.PLANK);
            }
        }
        Undershadow it = put(a, Home.Kind.UNDERSHADOW, Undershadow.class, 0, -3, 0).getFirst(); // one that is put somewhere is there, not far below
        it.food = 1;
        a.one.x = 0.5;
        a.one.z = 0.82;
        a.one.y = a.floor + 55;
        boolean did = false;
        for (int i = 0; i < 240 && !did; i++) {
            a.one.vx = i % 2 == 0 ? 1 : -1; // to and fro
            a.run(0.25);
            did = it.doing().equals("RISES");
        }
        assertEquals(rises, did);
    }

    @Test
    void aCarcassDrawsThoseWhoEatOne() {
        Arena a = arena();
        Deep dead = put(a, Home.Kind.LISTENER, Deep.class, 9, 1, 0).getFirst();
        dead.hurt(9999, 1, 0, null);
        List<Deep> pack = put(a, Home.Kind.HEELERS, Deep.class, 0, 0, 0);
        boolean eats = false;
        for (int i = 0; i < 160 && !eats; i++) {
            pack.forEach(d -> d.food = Math.min(d.food, 0.2f));
            a.run(0.25);
            eats = pack.stream().anyMatch(d -> d.doing().equals("EATS"));
        }
        assertTrue(eats);
    }

    @Test
    void aHerdOnTheLedgesRunsFromWhatComesOutOfTheRock() {
        Arena a = arena();
        a.pit.put("GOATS", 9, a.floor, 0, 0, 5);
        a.run(2);
        double was = a.pit.mobs().stream().filter(m -> m instanceof Goat).mapToDouble(m -> Math.hypot(m.x, m.z)).average().orElseThrow();
        put(a, Home.Kind.KNOCKER, Deep.class, 2, 0, 0);
        boolean flees = false;
        for (int i = 0; i < 20; i++) {
            a.run(0.25);
            flees |= a.pit.all().stream().anyMatch(s -> s.kind().equals("GOATS") && s.does().equals("FLEE"));
        }
        double now = a.pit.mobs().stream().filter(m -> m instanceof Goat).mapToDouble(m -> Math.hypot(m.x, m.z)).average().orElseThrow();
        assertTrue(flees && now > was + 4, was + " to " + now);
    }

    @Test
    void whenTheWhalesHaveFledTheEelsAreThere() {
        Wilds w = new Wilds(42);
        w.time(11);
        Home whales = w.homes(Layer.OCEANIA).get(Home.Kind.LEAFWHALE).get(20);
        w.visit(whales, 30, 2);
        assertTrue(w.pit.all().stream().noneMatch(s -> s.kind().equals("EELS") && !s.does().equals("ABROAD")), "they are at home, and keep them away");
        for (Mob m : w.pit.mobs()) {
            if (m instanceof Leafwhale l) {
                l.fled = 150;
            }
        }
        boolean came = false;
        for (int i = 0; i < 60 && !came; i++) {
            w.run(0.5);
            came = w.pit.all().stream().anyMatch(s -> s.kind().equals("EELS") && !s.does().equals("ABROAD"));
        }
        assertTrue(came, () -> w.pit.all().toString() + w.pit.homes(whales.x(), whales.y(), whales.z(), 260, 100));
    }

    @ParameterizedTest
    @CsvSource({"FLOATERS, 14, sinks", "PODFALL, 14, HANGS", "UNDERSHADOW, 14, SINKS", "KETTLEBACK, 0, goes", "SWINGERS, 14, FLEES", "HEELERS, 0, goes", "LOGBACK, 3, DIVES"})
    void aBlastIsNothingToThemAllAndToEachSomethingElse(String kind, double up, String then) {
        Arena a = arena();
        List<Deep> of = put(a, Home.Kind.valueOf(kind.equals("SWINGERS") ? "UNDERSWINGERS" : kind), Deep.class, 0, up, 0);
        a.run(2);
        double was = of.stream().mapToDouble(m -> Math.hypot(m.x - 6, m.z)).average().orElseThrow();
        double high = of.getFirst().y;
        a.noises.add(Sound.BLAST, 6, a.floor + 1, 0, 1, a.age);
        a.run(1);
        if (then.equals(then.toUpperCase())) {
            assertEquals(then, of.getFirst().doing());
            return;
        }
        a.run(kind.equals("KETTLEBACK") ? 12 : 5); // that one takes its time to turn round
        double now = of.stream().mapToDouble(m -> Math.hypot(m.x - 6, m.z)).average().orElseThrow();
        assertTrue(then.equals("sinks") ? of.getFirst().y < high - 1 : now > was + 0.7, kind + " " + was + " to " + now + ", " + high + " to " + of.getFirst().y + " " + of.getFirst().doing());
    }

    // ------------------------------------------------------------------ whoever stands there

    /** What is said to have hurt them, a jaw or a claw or a hammer, was on them when it did. */
    @ParameterizedTest
    @CsvSource({"KNOCKER", "SEAMSNAKE", "FALSESHELF", "EELS", "LISTENER", "VENTWORMS"})
    void whatHurtsSomebodyIsOnThem(Home.Kind kind) {
        Arena a = arena();
        a.one.x = a.one.z = 0.5;
        Deep it = put(a, kind, Deep.class, kind == Home.Kind.FALSESHELF ? 0 : 4, 0, 0).getFirst();
        for (int i = 0; i < 160; i++) {
            if (it instanceof FalseShelf f) {
                a.one.x = f.x + Math.cos(f.yaw) * 1.2;
                a.one.z = f.z + Math.sin(f.yaw) * 1.2;
                a.one.y = f.y + f.back(0, 1.2);
            }
            it.food = 0.1f;
            a.one.vx = i % 8 < 4 ? 1.5 : -1.5;
            if (i % 8 == 0) {
                a.noises.add(Sound.STEP_STONE, a.one.x, a.one.y, a.one.z, 1, a.age);
            }
            a.run(0.25);
        }
        assertTrue(a.one.hits > 0, "it never got them");
        assertEquals(List.of(), a.one.apart);
    }

    /** They are thieves: a light goes out of the hand of whoever looks away from them, and not of whoever looks at them. */
    @ParameterizedTest
    @CsvSource({"true", "false"})
    void anUnderswingerTakesTheLampOfWhoeverLooksAway(boolean away) {
        Arena a = arena();
        for (int x = -9; x <= 9; x++) {
            for (int z = -4; z <= 4; z++) {
                a.world.setBlock(x, a.floor + 8, z, com.example.abyss.world.voxel.VoxelType.PLANK);
            }
        }
        List<Swinger> all = new java.util.ArrayList<>(put(a, Home.Kind.UNDERSWINGERS, Swinger.class, 0, 4, 0));
        while (!away && all.size() > 1) { // or another comes from behind
            all.removeLast().hurt(9999, 1, 0, null);
        }
        a.one.x = a.one.z = 0.5;
        a.one.hand = new com.example.abyss.item.Item(com.example.abyss.item.Kind.LAMP);
        a.one.glare = 9;
        for (int i = 0; i < 400 && a.one.hand != null; i++) {
            Swinger near = all.stream().min(java.util.Comparator.comparingDouble(s -> s.away(a.one))).orElseThrow();
            a.one.yaw = Math.atan2(near.z - a.one.z, near.x - a.one.x) + (away ? Math.PI : 0);
            a.one.pitch = away ? 0 : Math.atan2(near.y - a.one.y - 1.3, Math.hypot(near.x - a.one.x, near.z - a.one.z));
            a.run(0.1);
        }
        assertEquals(away, a.one.hand == null, () -> all.stream().map(Mob::doing).toList().toString());
    }

    // ------------------------------------------------------------------ what they tell

    @Test
    void limpetsAreShutWellBeforeTheWindTurnsAndOpenWhileItBlows() {
        Arena a = arena();
        a.breath = 60;
        List<Limpet> all = put(a, Home.Kind.LIMPETS, Limpet.class, 0, 0, 0);
        a.run(20);
        assertTrue(all.stream().filter(l -> !l.isShut()).count() > all.size() / 2, "they feed while it blows");
        // Half a minute before it turns, at the end of both ways it blows.
        for (float turn : new float[]{150, 300}) {
            a.breath = turn - 24;
            a.run(6);
            assertTrue(all.stream().allMatch(Limpet::isShut), "before " + turn);
        }
    }

    @Test
    void theBirdsLeaveBeforeTheWindTurnsAndNotLongBefore() {
        Sweeps s = new Sweeps(42);
        for (int i = 20; i < 40; i++) {
            double turns = i * Breath.PERIOD / 2;
            assertTrue(s.flying(turns - 12, 1200).isEmpty(), "too soon");
            assertFalse(s.flying(turns - 4, 1200).isEmpty(), "too late");
        }
    }

    /** In the Throat, and in the jet that comes out of it, they cling to the wall until the worst of the out-breath is over; and they are up there before it goes down again. */
    @Test
    void noFlockIsUnderWayInTheThroatWhenTheOutBreathHitsIt() {
        Sweeps s = new Sweeps(42);
        for (int i = 10; i < 16; i++) {
            double erupts = i * Breath.PERIOD;
            for (double t = 0; t < 70; t += 2) {
                assertTrue(s.flying(erupts + t, 1200).stream().noneMatch(f -> f.seed == 2 || f.seed == 3), "out in it after " + t);
            }
            assertEquals(2, s.flying(erupts + 90, 1200).stream().filter(f -> f.seed == 2 || f.seed == 3).count());
            for (Sweeps.Stream f : s.flying(erupts + 140, 1200)) {
                assertTrue(f.seed != 2 && f.seed != 3, "not there yet");
            }
        }
    }

    /** All of them leave in the same moment, and finding a way takes long: nobody may have to wait for it then. */
    @Test
    void theBirdsKnowTheirWayBeforeTheyLeave() throws InterruptedException {
        Sweeps s = new Sweeps(42);
        double period = com.example.abyss.world.air.Breath.PERIOD / 2.0;
        for (int leg = 3; leg < 7; leg++) {
            s.flying(leg * period + 20, 600);
            for (int i = 0; i < 400 && !s.knows(leg + 1); i++) {
                Thread.sleep(10);
            }
            assertTrue(s.knows(leg + 1), "the way of leg " + (leg + 1));
        }
    }

    @Test
    void wormsAreInBeforeTheirVentBlows() {
        Arena a = arena();
        a.breath = -1;
        Worms w = put(a, Home.Kind.VENTWORMS, Worms.class, 0, 0, 0).getFirst();
        double in = 0;
        int blows = 0;
        boolean was = false;
        for (int i = 0; i < 60 * 240; i++) {
            a.run(1 / 60.0);
            in = w.out() ? 0 : in + 1 / 60.0;
            if (w.blows() && !was) {
                blows++;
                assertTrue(in > 2, "in for only " + in);
            }
            was = w.blows();
        }
        assertTrue(blows >= 3, blows + " times in four minutes");
    }

    @Test
    void liliesFoldFromTheBottomUpBeforeAnEruption() {
        double top = Layer.THE_DRAIN.getYStart() - 60;
        double low = Layer.THE_DRAIN.getYEnd() + 60;
        boolean wave = false;
        for (float t = 0; t < 300; t += 0.5f) {
            float below = Lily.folded(low, t, 0);
            float above = Lily.folded(top, t, 0);
            if (t > 150) {
                assertTrue(below >= above, "at " + t);
                wave |= below > 0.9 && above < 0.1;
            }
            if (t > 100 && t < 220) {
                assertEquals(0, below, 1e-3, "open at " + t);
            }
        }
        assertTrue(wave);
        assertEquals(1, Lily.folded(top, 299, 0), 0.05);
    }

    @Test
    void aKettleWhistlesLongEnoughToWalkAway() {
        Arena a = arena();
        a.one.x = a.one.z = 60;
        Kettleback k = put(a, Home.Kind.KETTLEBACK, Kettleback.class, 0, 0, 0).getFirst();
        double whistles = 0;
        boolean blew = false;
        for (int n = 0; n < 3; n++) {
            k.full = 1;
            for (int i = 0; i < 60 * 40; i++) {
                a.run(1 / 60.0);
                if (k.does == Kettleback.Does.WHISTLES) {
                    whistles += 1 / 60.0;
                } else if (k.does == Kettleback.Does.BLOWS) {
                    if (whistles > 0) {
                        assertTrue(whistles > 5.5, "only " + whistles);
                        blew = true;
                    }
                    whistles = 0;
                }
            }
        }
        assertTrue(blew);
    }

    @Test
    void aLogbackIsAwakeAndDownBeforeAnEruption() {
        Arena a = arena();
        a.breath = 60;
        put(a, Home.Kind.LOGBACK, Logback.class, 0, 4, 0);
        a.run(2);
        assertEquals("SLEEPS", a.pit.all().getFirst().does());
        Wilds w = new Wilds(42);
        w.time(11);
        w.age = 300 * 3 + 240;
        Home h = w.homes(Layer.OCEANIA).get(Home.Kind.LOGBACK).get(9);
        w.visit(h, 40, 1);
        Logback l = (Logback) w.pit.mobs().stream().filter(m -> m.home.key() == h.key()).findFirst().orElseThrow();
        double top = l.y;
        assertEquals("SLEEPS", l.doing());
        w.run(30);
        assertTrue(!l.doing().equals("SLEEPS"), "awake");
        w.run(26);
        assertTrue(l.y < top - 6, "down before it: " + top + " to " + l.y);
    }

    @Test
    void islehoppersOnlyLandWhereItHolds() {
        for (long seed : new long[]{42, 7}) {
            Wilds w = new Wilds(seed);
            w.time(11);
            List<Home> herds = w.homes(Layer.HANGING_GARDENS).get(Home.Kind.ISLEHOPPERS);
            int leaps = 0;
            for (int n = 0; n < 3; n++) {
                w.pit.empty();
                w.pit.natural();
                w.visit(herds.get((int) ((n + 0.5) * herds.size() / 3)), 9, 3);
                for (int i = 0; i < 24; i++) {
                    if (i % 6 == 0) {
                        w.noises.add(Sound.LAND_HARD, w.one.x, w.one.y, w.one.z, 1, w.age);
                    }
                    w.run(0.5);
                    leaps += (int) w.pit.all().stream().filter(s -> s.does().equals("LEAP")).count();
                }
                w.run(6);
                for (Mob m : w.pit.mobs()) {
                    assertFalse(m instanceof Hopper && (m.dead || m.falls || m.y < m.home.y() - 90), "one fell");
                }
            }
            assertTrue(leaps > 0, "nobody leapt");
        }
    }

    @Test
    void aListenerGoesByNothingButWhatItHears() {
        Arena a = arena();
        a.one.x = 9;
        a.one.z = 0;
        put(a, Home.Kind.LISTENER, Listener.class, 0, 2, 0);
        a.run(12);
        StringBuilder told = new StringBuilder();
        assertEquals(0, a.one.hits, "whoever is still isn't there for it");
        for (int i = 0; i < 40 && a.one.hits == 0; i++) {
            a.noise(a.one.x, a.one.z, 1);
            a.run(0.5);
            told.append(a.pit.all()).append('\n');
        }
        assertTrue(a.one.hits > 0, "and whoever stamps is: " + told);
    }

    /** The hiss is the warning: whoever steps back then isn't there any more when its head comes. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aSeamsnakeStrikesAtWhereSomebodyStood(boolean stays) {
        Arena a = arena();
        a.one.x = a.one.z = 0.5;
        Seamsnake s = put(a, Home.Kind.SEAMSNAKE, Seamsnake.class, 4, 0, 0).getFirst();
        boolean struck = false;
        for (int i = 0; i < 900 && !(struck && !s.isStriking()); i++) {
            a.one.vx = struck ? 0 : i % 40 < 20 ? 1.5 : -1.5;
            a.run(0.05);
            if (s.isStriking() && !struck) {
                struck = true;
                double d = Math.max(0.1, Math.hypot(a.one.x - s.x, a.one.z - s.z));
                a.one.x += stays ? 0 : (a.one.x - s.x) / d * 1.6;
                a.one.z += stays ? 0 : (a.one.z - s.z) / d * 1.6;
            }
        }
        assertTrue(struck, "it never struck");
        assertEquals(stays ? 1 : 0, a.one.hits);
    }

    /** Out of their sight, or dead: then a pack goes back to what it was at. */
    @Test
    void heelersLetGoOfWhoeverIsGone() {
        Arena a = arena();
        a.one.x = 10;
        a.one.z = 0;
        List<Heeler> pack = put(a, Home.Kind.HEELERS, Heeler.class, 0, 0, 0);
        for (int i = 0; i < 8; i++) { // at every stage of it
            a.one.there = true;
            a.run(3 + i * 3);
            assertTrue(pack.stream().anyMatch(h -> !h.doing().equals("ROAMS")), "they are after them");
            a.one.there = false;
            a.run(9);
            assertTrue(pack.stream().allMatch(h -> h.doing().equals("ROAMS") || h.doing().equals("LOOKS_DOWN")), pack.stream().map(Mob::doing).toList().toString());
        }
    }

    /**
     * Any of them together, on a floor or in water, and the worst that can be done to them at any moment: whoever they are after is gone, comes from the sky, has a light or
     * none, hits them, kills them; the ground goes from under them, the wind turns, it bangs. None of it may throw the game out, or leave one of them nowhere.
     */
    @Test
    void nothingThatIsDoneToThemBreaksThem() {
        List<String> broken = java.util.stream.IntStream.range(0, 150).parallel().mapToObj(DeepLifeTest::handledRoughly).filter(java.util.Objects::nonNull).toList();
        assertTrue(broken.isEmpty(), broken.size() + " broke:\n" + String.join("\n", broken));
    }

    private static String handledRoughly(int seed) {
        java.util.Random r = new java.util.Random(seed);
        Arena a = new Arena(-20, 3);
        a.pit.empty();
        if (r.nextInt(3) == 0) {
            for (int cx = -3; cx < 3; cx++) {
                for (int cz = -3; cz < 3; cz++) {
                    a.world.putChunk(com.example.abyss.world.chunk.Chunk.uniform(cx, -19, cz, com.example.abyss.world.voxel.VoxelType.WATER));
                }
            }
        }
        Home.Kind[] kinds = Home.Kind.values();
        List<Home.Kind> put = new java.util.ArrayList<>();
        String last = "";
        try {
            for (int i = 0; i < 5; i++) {
                Home.Kind k = i == 0 ? kinds[seed % kinds.length] : kinds[r.nextInt(kinds.length)];
                put.add(k);
                a.pit.put(k.name(), r.nextInt(30) - 15, a.floor + (r.nextBoolean() ? 0 : r.nextInt(20)), r.nextInt(30) - 15, r.nextDouble() * 6, seed * 31L + i);
            }
            for (int i = 0; i < 400; i++) {
                List<Mob> all = a.pit.mobs();
                Mob m = all.isEmpty() ? null : all.get(r.nextInt(all.size()));
                int what = r.nextInt(24);
                last = "deed " + what + (m == null ? "" : " on " + m.home.kind() + " " + m.doing()) + " at " + i;
                switch (what) {
                    case 0 -> a.one.there = false;
                    case 1, 2, 3 -> a.one.there = true;
                    case 4, 5, 6, 7 -> {
                        if (m != null) {
                            a.one.x = m.x + r.nextGaussian() * 3;
                            a.one.z = m.z + r.nextGaussian() * 3;
                            a.one.y = r.nextBoolean() ? a.floor : m.y;
                        }
                    }
                    case 8 -> a.one.way = Quarry.Way.values()[r.nextInt(4)];
                    case 9 -> a.one.glare = r.nextBoolean() ? 0 : r.nextInt(30);
                    case 10 -> a.time(r.nextInt(24));
                    case 11 -> a.breath = r.nextInt(300);
                    case 12 -> {
                        a.one.vx = r.nextGaussian() * 4;
                        a.one.vz = r.nextGaussian() * 4;
                    }
                    case 13 -> a.one.vx = a.one.vz = 0;
                    case 14, 15 -> all.forEach(o -> {
                        if (o instanceof Deep d) {
                            d.food = r.nextBoolean() ? 0.05f : 1;
                        }
                    });
                    case 16, 17 -> {
                        if (m != null) {
                            m.hurt(r.nextInt(4) == 0 ? 9999 : r.nextInt(30), r.nextGaussian(), r.nextGaussian(), r.nextBoolean() ? a.one : null);
                        }
                    }
                    case 18 -> a.noise(r.nextInt(40) - 20, r.nextInt(40) - 20, 1);
                    case 19 -> {
                        double x = r.nextInt(30) - 15;
                        double z = r.nextInt(30) - 15;
                        a.noises.add(Sound.BLAST, x, a.floor + 1, z, 1, a.age);
                        a.pit.blast(x, a.floor + 1, z, 4);
                    }
                    case 20 -> {
                        if (m != null) {
                            for (int x = -2; x <= 2; x++) {
                                for (int z = -2; z <= 2; z++) {
                                    a.world.setBlock((int) Math.floor(m.x) + x, a.floor - 1 - r.nextInt(3), (int) Math.floor(m.z) + z, com.example.abyss.world.voxel.VoxelType.AIR);
                                }
                            }
                        }
                    }
                    case 21 -> a.wind[r.nextInt(3)] = (float) r.nextGaussian() * 20;
                    case 22 -> {
                        a.baits.clear();
                        if (r.nextBoolean()) {
                            a.baits.add(new Keeper.Bait(r.nextInt(30) - 15, a.floor + 1, r.nextInt(30) - 15, 14, () -> null));
                        }
                    }
                    default -> a.one.quiet = r.nextBoolean();
                }
                a.run(0.1 + r.nextFloat() * (r.nextInt(8) == 0 ? 6 : 0.6));
                for (Mob o : a.pit.mobs()) {
                    if (!Double.isFinite(o.x + o.y + o.z + o.yaw)) {
                        return seed + " " + put + ": " + o.home.kind() + " " + o.doing() + " is nowhere after " + last;
                    }
                }
            }
        } catch (RuntimeException | StackOverflowError e) {
            StackTraceElement[] t = e.getStackTrace();
            return seed + " " + put + ": " + e + " after " + last + " < " + (t.length > 0 ? t[0] : "") + " < " + (t.length > 1 ? t[1] : "") + " < " + (t.length > 2 ? t[2] : "");
        }
        return null;
    }
}
