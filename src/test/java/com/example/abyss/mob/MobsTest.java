package com.example.abyss.mob;

import com.example.abyss.item.Creature;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Numbers;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What each of them does, on a bare floor. */
class MobsTest {

    private static final int EDGE = -20, FOREST = -60;

    private final List<Arena> arenas = new ArrayList<>();

    private Arena arena(int chunk) {
        Arena a = new Arena(chunk, 4);
        arenas.add(a);
        return a;
    }

    /** Whatever it was that hurt somebody in any of these, it was on them. */
    @AfterEach
    void whatHurtTouched() {
        assertEquals(List.of(), arenas.stream().flatMap(a -> a.one.apart.stream()).toList());
    }

    /** @return its number */
    private static int put(Arena a, String kind, double x, double z) {
        a.pit.put(kind, x, a.floor, z, 0, 3);
        return a.pit.all().size() - 1;
    }

    /** Powder is heard by whatever lives within sight of it, a hammer only near by. */
    @Test
    void aBlastSendsAHerdOffFromAfarAndRubbleDoesNot() {
        for (Sound s : new Sound[]{Sound.BLAST_ROLLS, Sound.ROCK_LANDS}) {
            Arena a = arena(FOREST);
            put(a, "OXEN", 20, 0);
            a.one.there = false;
            a.run(1);
            double x = a.seen(0).x();
            double z = a.seen(0).z();
            a.noises.add(s, x + 110, a.floor, z, 1, a.age);
            a.run(4);
            double went = Math.hypot(a.seen(0).x() - x, a.seen(0).z() - z);
            assertTrue(s == Sound.BLAST_ROLLS ? went > 10 : went < 8, s + ": went " + went + " " + a.seen(0).does());
        }
    }

    // ------------------------------------------------------------------ The Edge

    @Test
    void aGoatRunsFromWhoeverRunsAtItAndNotFromWhoeverCreeps() {
        Arena a = arena(EDGE);
        put(a, "GOATS", 14, 0);
        a.one.quiet = true;
        a.one.x = 0;
        a.run(3);
        double far = a.far(0);
        a.one.vx = 7;
        a.run(1.5);
        a.one.vx = 0;
        a.run(2);
        assertTrue(a.far(0) > 8, "it is off: " + far + " -> " + a.far(0) + " " + a.seen(0).does());
        assertEquals(0, a.one.hits);
    }

    @Test
    void aSnufferComesForALightAndNotForACoveredOne() {
        for (boolean open : new boolean[]{true, false}) {
            Arena a = arena(EDGE);
            a.time(0);
            put(a, "SNUFFER", 14, 0);
            a.one.glare = open ? 30 : 0;
            a.one.hand = new Item(Kind.LAMP);
            a.run(20);
            if (open) {
                assertNull(a.one.hand, "swallowed: " + a.seen(0).does());
                a.run(25);
                assertTrue(a.lying.all().stream().anyMatch(l -> l.item.kind() == Kind.LAMP && Math.hypot(l.x - 14, l.z) < 5), "it lies in its hoard");
            } else {
                assertEquals(Kind.LAMP, a.one.hand.kind());
                assertTrue(a.far(0) > 6);
            }
            assertEquals(0, a.one.hits, "it means no harm");
        }
    }

    @Test
    void aSnufferThatIsHitGivesTheLightBack() {
        Arena a = arena(EDGE);
        a.time(0);
        put(a, "SNUFFER", 8, 0);
        a.one.glare = 30;
        a.one.hand = new Item(Kind.LAMP);
        for (int i = 0; i < 40 && a.one.hand != null; i++) {
            a.run(0.5);
        }
        assertNull(a.one.hand);
        a.one.glare = 0;
        a.pit.hurt(0, 20, 1, 0, a.one);
        a.run(1);
        assertTrue(a.lying.all().stream().anyMatch(l -> l.item.kind() == Kind.LAMP));
    }

    @Test
    void ternsScreamBeforeTheyComeAndMeetWhatIsHeldOverTheHead() {
        for (boolean covered : new boolean[]{false, true}) {
            Arena a = arena(EDGE);
            put(a, "TERNS", 7, 0);
            a.one.covered = covered;
            a.run(2);
            assertTrue(a.heard.contains(com.example.abyss.sound.Sound.TERN_SCREAM), "a warning first");
            a.run(22);
            assertEquals(covered, a.one.hurt == 0, "hurt " + a.one.hurt);
            assertTrue(a.one.hurt < 1.6, "no more than a nuisance: " + a.one.hurt);
        }
    }

    @Test
    void aLostPackGetsUpWhenItIsStoodOnAndDropsWhatItHas() {
        Arena a = arena(EDGE);
        put(a, "PACKWEARER", 6, 0);
        a.one.there = false;
        a.run(3);
        a.one.there = true;
        a.run(3);
        assertEquals("SHUT", a.seen(0).does());
        Pit.Found f = a.pit.look(3, a.floor + 1.2, 0, 1, -0.25f, 0, 4, c -> false);
        assertEquals("Somebody's pack", f == null ? null : f.title(), "nobody can tell");
        a.pit.take(f, a.one);
        a.run(1);
        assertFalse(a.seen(0).does().equals("SHUT"));
        a.pit.hurt(0, 10, 1, 0, a.one);
        a.run(1);
        assertFalse(a.lying.all().isEmpty());
        assertEquals(Boolean.TRUE, a.one.met.get(Creature.PACKWEARER));
    }

    // ------------------------------------------------------------------ the Forest Depths

    @Test
    void anOxWarnsBeforeItChargesAndLeavesWhoeverBacksOffAlone() {
        Arena a = arena(FOREST);
        put(a, "OXEN", 9, 0);
        double t = 0;
        a.one.x = a.seen(0).x() - 5;
        a.one.z = a.seen(0).z();
        while (!a.seen(0).does().equals("WARN") && t < 6) {
            a.run(0.1);
            t += 0.1;
        }
        assertEquals("WARN", a.seen(0).does());
        a.one.vx = -5;
        a.run(2.2);
        a.one.vx = 0;
        a.run(4);
        assertEquals(0, a.one.hits, "that was all it wanted");
        // Whoever stays is run down.
        a = arena(FOREST);
        put(a, "OXEN", 9, 0);
        a.one.x = a.seen(0).x() - 5;
        a.one.z = a.seen(0).z();
        a.run(9);
        assertTrue(a.one.hits > 0);
    }

    @Test
    void aCatNeverPouncesWhileItIsLookedAt() {
        Arena a = arena(FOREST);
        a.time(0);
        put(a, "CAT", 12, 0);
        a.one.lit = 0.6f;
        for (int i = 0; i < 60 * 60; i++) {
            Pit.Seen s = a.seen(0);
            a.one.yaw = Math.atan2(s.z() - a.one.z, s.x() - a.one.x);
            a.run(1 / 60.0);
        }
        assertEquals(0, a.one.hits);
    }

    @Test
    void aCatPouncesOnABackAndGivesUpAfterThree() {
        Arena a = arena(FOREST);
        a.time(0);
        put(a, "CAT", 12, 0);
        a.one.lit = 0.6f;
        for (int i = 0; i < 45 * 60; i++) {
            Pit.Seen s = a.seen(0);
            a.one.yaw = Math.atan2(a.one.z - s.z(), a.one.x - s.x());
            a.run(1 / 60.0);
        }
        assertTrue(a.one.hits > 0 && a.one.hits <= 3, "hits " + a.one.hits + " " + a.seen(0));
    }

    @Test
    void aCatComesDownOnItsFeetAndOneThatIsKnockedDownIsStillThere() {
        for (boolean struck : new boolean[]{false, true}) {
            Arena a = arena(FOREST);
            a.time(0);
            for (int x = -24; x < 24; x++) {
                for (int z = -24; z < 24; z++) {
                    a.world.setBlock(x, a.floor + 11, z, VoxelType.STONE);
                }
            }
            put(a, "CAT", 0, 0);
            assertEquals("HANG", a.seen(0).does());
            a.one.x = a.seen(0).x() + 1;
            a.one.z = a.seen(0).z();
            a.one.lit = 0.6f;
            if (struck) {
                a.pit.hurt(0, 1, 1, 0, a.one);
            }
            a.run(4);
            assertTrue(a.seen(0).hurt() <= 1, a.seen(0).toString());
            assertEquals(a.floor, a.seen(0).y(), 1.5);
        }
    }

    @Test
    void aStumpStandsStillInLightAndComesToNoiseInTheDark() {
        Arena a = arena(FOREST);
        a.time(0);
        a.one.there = true;
        int nr = put(a, "STUMP", 12, 0);
        a.light = 0.5f;
        for (int i = 0; i < 10; i++) {
            a.noise(0, 0, 1);
            a.run(1);
        }
        assertTrue(a.far(nr) > 11, "lit, it is a stump");
        a.light = 0;
        for (int i = 0; i < 12 && a.one.hits == 0; i++) {
            a.noise(a.one.x, a.one.z, 0.6f);
            a.run(1);
        }
        assertTrue(a.one.hits > 0, "it came: " + a.seen(nr));
    }

    @Test
    void aStumpFindsNobodyWhoIsStill() {
        Arena a = arena(FOREST);
        a.time(0);
        int nr = put(a, "STUMP", 10, 0);
        a.light = 0;
        a.noise(0, 0, 1);
        a.run(60);
        assertEquals(0, a.one.hits, a.seen(nr).toString());
    }

    @Test
    void aFollowerComesAlongATrailAndEndsWhereItDoes() {
        Arena a = arena(FOREST);
        a.time(0);
        int nr = put(a, "FOLLOWER", -30, 0);
        a.one.x = -28;
        a.one.z = 6;
        a.one.vx = 4;
        a.run(12);
        a.one.vx = 0;
        a.one.vz = 0;
        double t = 0;
        while (a.one.hits == 0 && t < 90) {
            a.run(0.5);
            t += 0.5;
        }
        assertTrue(a.one.hits > 0, "it got there: " + a.seen(nr));
        assertTrue(t > 5, "in its own time: " + t);
    }

    @Test
    void aFollowerLosesWhoeverLeavesTheGround() {
        Arena a = arena(FOREST);
        a.time(0);
        int nr = put(a, "FOLLOWER", -30, 0);
        a.one.x = -28;
        a.one.z = 6;
        a.one.vx = 4;
        a.run(6);
        a.one.way = Quarry.Way.WATER;
        a.run(8);
        a.one.vx = 0;
        a.run(60);
        assertEquals(0, a.one.hits, a.seen(nr).toString());
    }

    @Test
    void aFollowerStopsForMeat() {
        Arena a = arena(FOREST);
        a.time(0);
        int nr = put(a, "FOLLOWER", -20, 0);
        a.one.x = -10;
        a.one.z = 5;
        a.one.vx = 4;
        a.run(4);
        a.drop(new Item(Kind.MEAT), a.one.x, a.floor + 0.3, 5, 0, 0, 0);
        a.run(3);
        a.one.vx = 0;
        boolean ate = false;
        for (int i = 0; i < 80 && !ate; i++) {
            a.run(0.5);
            ate = a.seen(nr).does().equals("EATS");
        }
        assertTrue(ate, a.seen(nr).toString());
        assertEquals(0, a.one.hits);
    }

    // ------------------------------------------------------------------ what one has against them

    private static Loose thrown(Arena a, Kind k, double x, float vx) {
        Loose l = a.drop(new Item(k), x, a.floor + 1.2, 0, vx, 1, 0);
        a.pit.thrown(l, a.one);
        return l;
    }

    @Test
    void thornsHoldWhatRunsIntoThemAndGoAgain() {
        Arena a = arena(FOREST);
        thrown(a, Kind.QUICKTHORN, 0, 0);
        a.run(2);
        assertEquals(Numbers.THORN_PACE, a.pit.pace(0, a.floor, 0));
        assertEquals(1, a.pit.pace(6, a.floor, 0));
        a.run(Numbers.THORN_LASTS + 3);
        assertEquals(1, a.pit.pace(0, a.floor, 0));
        assertEquals(1, a.lying.all().size(), "the seed is left");
    }

    @Test
    void aStoneSkipsFromOneToTheNextAndHitsHarder() {
        Arena a = arena(FOREST);
        a.one.there = false;
        for (int i = 0; i < 3; i++) {
            put(a, "CAT", 5 + i * 3, i % 2);
        }
        thrown(a, Kind.SKIPSTONE, 1, 15);
        a.run(6);
        float first = a.seen(0).hurt();
        float all = 0;
        for (Pit.Seen s : a.pit.all()) {
            all += s.hurt();
        }
        assertTrue(first > 0, "the first is met");
        assertTrue(all > 30, "and others after it: " + all);
        long skips = a.heard.stream().filter(s -> s == com.example.abyss.sound.Sound.STONE_SKIPS).count();
        assertEquals(Numbers.SKIPS + 1, skips);
    }

    @Test
    void theyFightOverABoneAndEachFallsForItOnce() {
        Arena a = arena(FOREST);
        a.one.there = false;
        put(a, "CAT", 5, 0);
        put(a, "FOLLOWER", -5, 0);
        Loose bone = a.drop(new Item(Kind.BONE_OF_CONTENTION), 0, a.floor + 0.2, 0, 0, 0, 0);
        a.run(12);
        assertTrue(a.seen(0).hurt() > 10 && a.seen(1).hurt() > 10, a.pit.all().toString());
        a.run(20);
        float was = a.seen(0).hurt() + a.seen(1).hurt();
        a.run(20);
        assertTrue(a.lying.all().contains(bone));
        assertTrue(a.seen(0).hurt() + a.seen(1).hurt() <= was, "nobody is had twice");
    }

    @Test
    void whatIsFlungFliesAndIsNotHurtByThat() {
        Arena a = arena(FOREST);
        a.one.there = false;
        put(a, "CAT", 5, 0);
        put(a, "CAT", -5, 0);
        a.run(1);
        a.pit.around(a.seen(0).x(), a.floor + 0.5, a.seen(0).z(), 1).forEach(w -> w.flings(12, 3, 0, 1)); // as a Bottle of Breath does
        a.run(1.5);
        assertTrue(a.seen(0).x() > 8, a.seen(0).toString());
        assertTrue(a.seen(1).x() > -8, "the other one is left alone");
        assertEquals(0, a.seen(0).hurt());
        assertEquals(0, a.seen(1).hurt());
    }

    @Test
    void quillsAnswer() {
        Arena a = arena(FOREST);
        a.one.quills = 30;
        put(a, "OXEN", 9, 0);
        a.one.x = a.seen(0).x() - 5;
        a.one.z = a.seen(0).z();
        a.run(9);
        assertTrue(a.one.hits > 0 && a.pit.all().stream().anyMatch(s -> s.hurt() >= 30));
    }

    // ------------------------------------------------------------------ being kept

    @Test
    void whoDiedStaysDeadAWhileAndIsSaved() throws IOException {
        Arena a = arena(EDGE);
        a.pit.natural();
        a.pit.empty();
        put(a, "GOATS", 8, 0);
        a.pit.hurt(0, 500, 1, 0, a.one);
        a.run(1);
        assertTrue(a.seen(0).dead());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        a.pit.write(new DataOutputStream(out));
        Arena b = arena(EDGE);
        b.age = a.age;
        b.pit.read(new DataInputStream(new ByteArrayInputStream(out.toByteArray())));
        ByteArrayOutputStream again = new ByteArrayOutputStream();
        b.pit.write(new DataOutputStream(again));
        assertEquals(out.size(), again.size());
    }

    @Test
    void theyDieOnceAndLeaveSomethingOnce() {
        Arena a = arena(EDGE);
        put(a, "GOATS", 3, 0);
        a.one.x = a.seen(0).x() - 1.5;
        a.one.z = a.seen(0).z();
        a.pit.hurt(0, 500, 0, 0, a.one);
        a.run(2);
        Pit.Found f = a.pit.look(a.one.x, a.floor + 1.6, a.one.z, 0.7f, -0.7f, 0, 4, c -> true);
        assertEquals("Dead stairgoat", f.title());
        assertEquals(Kind.HIDE, a.pit.take(f, a.one).getFirst().kind());
        assertTrue(a.pit.take(f, a.one).isEmpty());
    }

    @Test
    void nobodyWalksIntoAWallForLong() {
        Arena a = arena(EDGE);
        for (int y = 0; y < 6; y++) {
            for (int z = -30; z < 30; z++) {
                a.world.setBlock(20, a.floor + y, z, VoxelType.STONE);
            }
        }
        put(a, "GOATS", 12, 0);
        a.one.vx = 3;
        a.run(4);
        a.one.vx = 0;
        a.run(4);
        for (Pit.Seen s : a.pit.all()) {
            assertTrue(s.x() < 20 && Math.abs(s.y() - a.floor) < 2.1, s.toString());
        }
    }

    // ------------------------------------------------------------------ a blast

    private static void goesOff(Arena a, double x, double z) {
        a.noises.add(Sound.BLAST, x, a.floor + 1, z, 1, a.age);
    }

    @Test
    void aBlastMakesAStumpDeafAndDoesNotCallIt() {
        Arena a = arena(FOREST);
        a.time(0);
        put(a, "STUMP", 12, 0);
        a.one.there = false;
        a.run(3);
        double x = a.seen(0).x();
        goesOff(a, x - 25, 0);
        a.run(2);
        assertEquals("STANDS", a.seen(0).does());
        for (int i = 0; i < 12; i++) {
            a.noise(x - 8, 0, 1);
            a.run(1);
        }
        assertEquals(x, a.seen(0).x(), 1.5, "it hears nothing");
    }

    @Test
    void aBlastBringsACatDownFromItsPerchOrSendsItOff() {
        Arena a = arena(FOREST);
        a.time(0);
        put(a, "CAT", 5, 0);
        a.one.there = false;
        a.run(1);
        double x = a.seen(0).x();
        goesOff(a, x - 14, 0);
        a.run(6);
        assertTrue(a.seen(0).x() > x + 3, "away from it: " + a.seen(0).does() + " " + (a.seen(0).x() - x));
    }

    @Test
    void aFollowerGivesUpWhoItIsAfter() {
        Arena a = arena(FOREST);
        a.time(0);
        put(a, "FOLLOWER", -5, 0);
        a.one.x = 4;
        a.run(4);
        goesOff(a, 8, 0);
        a.run(1.5);
        assertTrue(a.seen(0).does().equals("OFF") || a.seen(0).does().equals("SLEEPS"), a.seen(0).does());
    }

    @Test
    void ternsGoUpAndLeavePeopleAloneAndComeBack() {
        Arena a = arena(EDGE);
        a.time(12);
        put(a, "TERNS", 7, 0);
        a.one.x = 0;
        a.run(2);
        goesOff(a, 25, 0);
        a.run(1.2);
        int hits = a.one.hits;
        assertTrue(a.pit.all().stream().filter(s -> !s.dead()).noneMatch(s -> s.does().equals("SITS")), "all of them are up");
        a.run(6);
        assertEquals(hits, a.one.hits, "they have no mind for anybody");
        a.one.there = false;
        a.run(90);
        assertTrue(a.pit.all().stream().anyMatch(s -> s.does().equals("SITS")), "and back on their nests");
    }

    @Test
    void aSnufferDropsWhatItHasInItsMouth() {
        Arena a = arena(EDGE);
        a.time(0);
        put(a, "SNUFFER", 14, 0);
        a.one.glare = 30;
        a.one.hand = new Item(Kind.LAMP);
        for (int i = 0; i < 60 && a.one.hand != null; i++) {
            a.run(0.5);
        }
        assertNull(a.one.hand, "swallowed");
        a.lying.all().clear();
        goesOff(a, -30, 0);
        a.run(1);
        assertTrue(a.lying.all().stream().anyMatch(l -> l.item.kind() == Kind.LAMP), a.seen(0).does());
    }

    @Test
    void aPackwearerIsAPackAgainAndWhoeverIsCloseReels() {
        Arena a = arena(FOREST);
        put(a, "PACKWEARER", 6, 0);
        a.one.there = false;
        a.run(1);
        goesOff(a, -10, 0);
        a.run(2);
        assertEquals("SHUT", a.seen(0).does());
        Arena b = arena(FOREST);
        put(b, "OXEN", 20, 0);
        b.one.there = false;
        b.run(0.5);
        b.pit.blast(b.seen(0).x() - 5, b.floor, b.seen(0).z(), 4);
        double x = b.seen(0).x();
        b.run(0.4);
        assertTrue(Math.abs(b.seen(0).x() - x) < 2, "it doesn't know where it is");
    }
}
