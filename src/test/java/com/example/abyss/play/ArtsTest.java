package com.example.abyss.play;

import com.example.abyss.art.Beam;
import com.example.abyss.item.Injuries.Part;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Effort;
import com.example.abyss.life.Person;
import com.example.abyss.life.Weapon;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the artifacts one fights with do besides hitting, with the buttons a player has. */
@Tag("slow")
class ArtsTest extends Floor {

    private static final float[] LEFT = {1, 0};
    private static final float[] RIGHT = {-1, 0};
    private static final float[] DOWN = {0, -1};

    private long loose(Kind k) {
        return play.lying.all().stream().filter(l -> l.item.kind() == k).count();
    }

    private boolean holds(Kind k) {
        return play.own.hand != null && play.own.hand.kind() == k;
    }

    // ------------------------------------------------------------------ The Thin Edge

    @Test
    void theThinEdgeLeavesACutInRockAndWhatItFreesFalls() {
        takes(new Item(Kind.THIN_EDGE));
        box(2, 0, 0, 2, 0, 3, VoxelType.STONE); // a pillar
        play.blade.act(RIGHT, false);
        run(0.6);
        int left = cubes(2, 0, 0, 2, 0, 3);
        assertTrue(left < 4 * 64, "it cut something: " + left + " of 256 cubes are left");
        run(4);
        assertTrue(cubes(2, 0, 2, 2, 0, 3) == 0, "and what was over the cut came down");
        assertTrue(cubes(2, 0, 0, 2, 0, 0) == 64, "what was under it stands");
    }

    @Test
    void theThinEdgeCutsAThinSlitInAWall() {
        takes(new Item(Kind.THIN_EDGE));
        box(2, -4, 0, 5, 4, 5, VoxelType.STONE);
        int whole = cubes(2, -4, 0, 5, 4, 5);
        play.blade.act(LEFT, false);
        run(0.6);
        int gone = whole - cubes(2, -4, 0, 5, 4, 5);
        assertTrue(gone > 8 && gone < 160, "a slit and no hole: " + gone);
    }

    @Test
    void theSlitOpensAsTheBladeGoesThrough() {
        takes(new Item(Kind.THIN_EDGE));
        box(2, -4, 0, 5, 4, 5, VoxelType.STONE);
        java.util.Set<Integer> were = new java.util.TreeSet<>();
        play.blade.act(LEFT, false);
        for (int i = 0; i < 40; i++) {
            run(1 / 60.0);
            were.add(cubes(2, -4, 0, 5, 4, 5));
        }
        assertTrue(were.size() > 3, "it is cut a bit at a time, where the blade is, and not all at once afterwards: " + were);
    }

    @Test
    void theThinEdgeTakesOffWhateverItGoesThroughAndNothingStopsIt() {
        takes(new Item(Kind.THIN_EDGE));
        Person p = partner("guard", null); // in plates
        player.pitch = -4;
        play.blade.act(LEFT, false);
        run(0.7);
        assertTrue(p.wound(Part.LEFT_ARM) == 3 || p.wound(Part.RIGHT_ARM) == 3 || p.dead(), "through plates and all: arms " + p.wound(Part.LEFT_ARM) + ", " + p.wound(Part.RIGHT_ARM));
    }

    @Test
    void theThinEdgePartsARaisedSword() {
        takes(new Item(Kind.THIN_EDGE));
        Person p = partner("guards", Kind.SWORD);
        assertTrue(until(8, () -> {
            if (play.blade.swing().ready() && Math.hypot(p.x() - player.x, p.z() - player.z) < 2.4) {
                player.yaw = (float) Math.toDegrees(Math.atan2(p.z() - player.z, p.x() - player.x));
                play.blade.act(LEFT, false);
            }
            return p.weapon() == null || p.dead();
        }), "they still have a " + p.weapon());
    }

    @Test
    void aRopeInTheWayIsParted() {
        world.setBlock((int) Math.floor(player.x + 1.2), (int) Math.floor(Y + 3.5), (int) Math.floor(player.z), VoxelType.WOOD); // it is tied to a beam
        var rope = new com.example.abyss.item.Device(new Item(Kind.COIL), player.x + 1.2, Y + 3.5, player.z, 0, 0, Y);
        play.devices.add(rope);
        takes(new Item(Kind.THIN_EDGE));
        play.blade.act(LEFT, false);
        run(0.7);
        assertTrue(rope.extent > Y + 0.7 && rope.extent < Y + 2.3, "it still hangs down to " + (rope.extent - Y));
        assertEquals(1, loose(Kind.COIL), "and the rest of it lies there");
    }

    @Test
    void aHouseDoorIsCutDown() {
        var door = play.town.folk.doors.all().getFirst();
        double[] l = door.leaf();
        float push = 0;
        var cut = new com.example.abyss.art.Fan(l[0] + l[3] * l[5] / 2 - 1.2 * l[4], l[1] + 1, l[2] + l[4] * l[5] / 2 + 1.2 * l[3], new float[]{(float) l[4], 0, (float) -l[3]}, new float[]{(float) l[3], 0, (float) l[4]}, -1, 1, 0.3, 2.2);
        play.arts.ground.severs(cut, new float[]{push, push});
        assertEquals(null, door.leaf(), "it still hangs there");
    }

    @Test
    void whatWasBuiltIsCutDownAndWhatWasInItLiesThere() {
        var shelf = new com.example.abyss.build.Work(com.example.abyss.build.Work.Sort.SHELF);
        shelf.ax = player.x + 1.4;
        shelf.ay = Y + 1.1;
        shelf.az = player.z;
        shelf.shown = new Item(Kind.LAMP);
        play.works.add(shelf);
        takes(new Item(Kind.THIN_EDGE));
        play.blade.act(LEFT, false);
        run(0.7);
        assertEquals(0, play.works.all().size(), "it still stands there");
        assertEquals(1, loose(Kind.LAMP), "and what it held lies there");
    }

    @Test
    void laidDownBareTheThinEdgeGoesDownThroughTheFloor() {
        takes(new Item(Kind.THIN_EDGE).keeping(0));
        play.toss(play.own.hand, 1);
        play.own.hand = null;
        run(3);
        var l = play.lying.all().stream().filter(o -> o.item.kind() == Kind.THIN_EDGE).findFirst().orElseThrow();
        assertEquals(Y, l.y, 0.2, "in its sheath it lies there");
        play.lying.all().clear();
        takes(new Item(Kind.THIN_EDGE));
        play.blade.act(LEFT, false);
        run(0.8);
        play.drop();
        run(4);
        l = play.lying.all().stream().filter(o -> o.item.kind() == Kind.THIN_EDGE).findFirst().orElseThrow();
        assertTrue(l.y < Y - 0.6, "bare it sinks: " + (l.y - Y));
    }

    // ------------------------------------------------------------------ what flies

    @Test
    void houndKnivesHoverGoForWhoTheyFightAndComeBackOneByOne() {
        takes(new Item(Kind.HOUND_KNIVES, 3, ""));
        right();
        run(0.3);
        right();
        assertEquals(1, play.own.hand.count());
        right();
        assertNull(play.own.hand, "all of them are out");
        run(1);
        Person p = partner("person", null);
        float was = p.health();
        run(2);
        assertEquals(was, p.health(), 1e-4f, "they do nothing by themselves");
        player.teleport(p.x() - 6, player.y, p.z());
        player.yaw = 0;
        player.pitch = -4;
        left(0.05, null); // points
        assertTrue(until(6, () -> p.health() < was), "they go for whoever is pointed at");
        play.press(true);
        run(4);
        play.press(false);
        assertTrue(holds(Kind.HOUND_KNIVES), "held long, they come back into the hand, whoever stands or lies before them");
        assertEquals(3, play.own.hand.count(), "all of them, one by one");
    }

    @Test
    void theSmallMoonIsLetGoAndComesBack() {
        takes(new Item(Kind.SMALL_MOON));
        Person p = partner("person", null);
        stand(p.x(), p.z(), 7);
        run(0.3);
        play.press(true);
        run(2.4);
        assertTrue(play.arts.ring()[0] > 0.9f, "it goes round as fast as it gets");
        play.press(false);
        assertTrue(until(3, () -> p.health() < 1), "it meets whoever they look at");
        assertTrue(until(6, () -> play.arts.frees()), "and hangs by them again");
        assertTrue(holds(Kind.SMALL_MOON));
    }

    @Test
    void theCrescentFliesRoundAndFindsTheHand() {
        takes(new Item(Kind.CRESCENT));
        Person p = partner("person", null);
        stand(p.x(), p.z(), 8);
        left(0.7, LEFT);
        run(0.4);
        assertNull(play.own.hand, "it is out there");
        assertTrue(until(4, () -> p.health() < 1), "it meets whoever they look at");
        assertTrue(until(6, () -> holds(Kind.CRESCENT)), "and comes back by itself: loose " + loose(Kind.CRESCENT));
    }

    @Test
    void giveAndTakePullsWhatIsLighterAndIsPulledToWhatIsHeavier() {
        takes(new Item(Kind.GIVE_AND_TAKE));
        Person p = partner("person", null);
        stand(p.x(), p.z(), 8);
        left(0.8, null);
        assertTrue(until(3, () -> p.health() < 1), "it stays in them");
        double far = p.x() - player.x;
        play.press(true);
        run(1.5);
        play.press(false);
        assertTrue(p.x() - player.x < far - 2, "they come nearer to each other: " + (p.x() - player.x) + " after " + far);
        assertTrue(p.x() - player.x > 1.3, "and stand at arm's length, not in each other: " + (p.x() - player.x));
        right();
        assertTrue(until(4, () -> holds(Kind.GIVE_AND_TAKE)), "it is wrenched out and comes back");
        // And a wall doesn't come.
        play.spar("none", false);
        player.teleport(at[0], Y, at[2]);
        player.yaw = player.pitch = 0;
        box(12, -2, 0, 13, 2, 4, VoxelType.STONE);
        run(1);
        left(0.8, null);
        run(1);
        play.press(true);
        run(1.5);
        play.press(false);
        assertTrue(player.x > at[0] + 4, "they are pulled to it: " + (player.x - at[0]));
    }

    @Test
    void theBackboneIsABladeOrAWhipAsTheyTellIt() {
        takes(new Item(Kind.BACKBONE));
        Person p = partner("person", null);
        stand(p.x(), p.z(), 4.5);
        left(0.05, LEFT);
        run(0.8);
        left(0.7, LEFT);
        run(1);
        assertEquals(1, p.health(), 1e-4f, "as a blade it doesn't get there, however hard it is swung");
        assertTrue(play.arts.covers());
        assertTrue(play.arts.lashes());
        run(0.5);
        left(0.05, LEFT);
        run(0.8);
        assertTrue(p.health() < 1, "as a whip it does");
    }

    @Test
    void theBackboneWindsItselfRoundThemAndComesOffAtOnce() {
        takes(new Item(Kind.BACKBONE));
        play.arts.covers();
        assertTrue(until(12, () -> play.arts.coils.winds()), "left alone it winds itself round them");
        play.press(true);
        run(0.25);
        assertFalse(play.arts.coils.winds(), "it comes off them as soon as they mean to strike");
        play.press(false);
        run(1.2);
        assertTrue(play.arts.lashes(), "and is a whip still");
        assertTrue(until(12, () -> play.arts.coils.winds()));
        play.arts.covers();
        run(1);
        assertFalse(play.arts.coils.shows(), "told to, it is a blade again");
        assertEquals(0, play.own.hand.marks());
    }

    @Test
    void aWhipHeldUpAgainstABlowIsABladeAgain() {
        takes(new Item(Kind.BACKBONE));
        play.arts.covers();
        run(0.5);
        play.blade.keeps(true);
        run(0.4);
        assertFalse(play.arts.lashes());
        play.blade.keeps(false);
    }

    // ------------------------------------------------------------------ what stays, what is kept

    @Test
    void aStandingCutHangsInTheAirAndTakesWhoeverWalksIntoIt() {
        takes(new Item(Kind.STANDING_CUT));
        player.pitch = -14; // at a chest, not over a head
        play.blade.act(LEFT, false);
        run(0.8);
        player.teleport(at[0] + 3.4, Y, at[2]);
        Person p = partner("fight", null);
        player.teleport(at[0] - 1.6, Y, at[2]);
        assertTrue(until(4, () -> p.health() < 1), "it is still there for whoever comes through");
    }

    @Test
    void thePatientHammerKeepsItsBlowsUntilTheRingIsFull() {
        takes(new Item(Kind.PATIENT_HAMMER));
        Person p = partner("person", null);
        player.pitch = -10;
        play.blade.act(LEFT, false);
        run(1);
        play.blade.act(RIGHT, false);
        run(1);
        assertEquals(1, p.health(), 1e-4f, "they feel nothing of it yet");
        play.press(true);
        run(0.9);
        assertTrue(play.arts.ring() != null && play.arts.ring()[0] > 0.3f);
        assertTrue(play.arts.effort.of(Effort.Does.SHAKES) > 0, "it trembles with what it has kept");
        float before = p.health();
        for (int i = 0; i < 90 && !play.blade.swing().pounding(); i++) {
            run(1 / 60.0);
            assertEquals(before, p.health(), 1e-4f, "not while it is still in the air");
        }
        assertTrue(play.blade.swing().pounding(), "it goes into the ground");
        run(0.6);
        play.press(false);
        assertTrue(p.health() < 0.9f, "and then all of it at once: " + p.health());
        assertEquals(0, play.arts.effort.of(Effort.Does.SHAKES), 0.01f, "it has none left");
    }

    @Test
    void thePatientHammerWaitsForTheGroundUnderWhoeverFalls() {
        takes(new Item(Kind.PATIENT_HAMMER));
        Person p = partner("person", null);
        player.pitch = -10;
        play.blade.act(LEFT, false);
        run(1);
        play.press(true);
        run(1.1);
        player.teleport(player.x, player.y + 9, player.z); // they are thrown high up while the ring fills
        player.onGround = false;
        boolean pounded = false;
        for (int i = 0; i < 180 && !player.onGround; i++) {
            run(1 / 60.0);
            pounded |= play.blade.swing().pounding();
            if (player.y > Y + 1.5) {
                assertEquals(1, p.health(), 1e-4f, "not while the ground is so far under them");
            }
        }
        assertTrue(pounded, "it is over their head on the way down");
        run(0.5);
        play.press(false);
        assertTrue(p.health() < 1, "and lands when they do: " + p.health());
    }

    @Test
    void theFarFistStrikesWhereTheyLook() {
        takes(new Item(Kind.FAR_FIST));
        Person p = partner("person", null);
        stand(p.x(), p.z(), 9);
        double x = p.x();
        left(0.7, null);
        run(1.2);
        assertTrue(p.health() < 1, "far off");
        assertTrue(p.x() > x + 0.8, "and it throws them: " + (p.x() - x));
    }

    @Test
    void theGluttonEatsWhatItKillsAndGrows() {
        takes(new Item(Kind.GLUTTON));
        assertEquals(Weapon.GLUTTON, play.arts.weapon());
        for (int i = 0; i < 2; i++) {
            Person p = partner("person", null);
            for (int k = 0; k < 12 && !p.dead(); k++) {
                player.pitch = -4;
                player.teleport(p.x() - 1.3, player.y, p.z());
                left(0.8, DOWN);
                run(0.8);
            }
            assertTrue(p.dead() || p.y() < -999);
            assertEquals(i + 1, play.own.hand.marks(), "one meal more");
        }
        assertEquals(Weapon.GLUTTON_FED, play.arts.weapon());
    }

    @Test
    void theBiggerTheGluttonTheMoreItBitesOutOfThem() {
        for (int meals : new int[]{0, 8}) {
            takes(new Item(Kind.GLUTTON).keeping(meals));
            Person p = partner("guard", null);
            player.pitch = -4;
            play.blade.act(DOWN, true);
            run(1.4);
            assertEquals(meals == 0 ? 0 : 1, play.town.folk.bitten(p), "it only takes a piece out of them once it has grown, and this has had " + meals + " meals");
        }
        takes(new Item(Kind.GLUTTON).keeping(4));
        Person p = partner("person", null);
        player.pitch = -4;
        play.blade.act(LEFT, false);
        run(1.2);
        assertTrue(play.town.folk.bitten(p) > 0 || p.wound(Part.LEFT_ARM) == 3 || p.wound(Part.RIGHT_ARM) == 3, "out of somebody without any it takes a piece at every blow");
    }

    @Test
    void anotherCreatureComesAfterOneWasKilled() {
        if (play.prey == null) {
            play.meets(new com.example.abyss.mob.Pit(SEED, new com.example.abyss.sound.Noises()));
        }
        takes(new Item(Kind.GLUTTON).keeping(12));
        for (String what : new String[]{"goats", "crab", "goats"}) {
            assertNull(play.spar(what, true), what);
            assertFalse(play.prey.pit.all().getFirst().dead(), what);
            play.prey.pit.hurt(0, 5, 1, 0, null);
            run(0.2);
        }
    }

    @Test
    void theDownstrokeIsHeavyOnlyOnItsWayDown() {
        takes(new Item(Kind.DOWNSTROKE));
        Person p = partner("person", null);
        player.pitch = -4;
        play.blade.act(LEFT, false);
        run(1);
        float across = 1 - p.health();
        Person q = partner("person", null);
        run(0.3);
        play.blade.act(DOWN, false);
        run(1);
        float down = 1 - q.health();
        assertTrue(down > across * 1.8f, "down " + down + ", across " + across);
    }

    @Test
    void heldBackTheDownstrokeTakesThemUpAndComesDownBeforeThem() {
        takes(new Item(Kind.DOWNSTROKE));
        player.pitch = -10;
        double was = deep(1.9);
        play.blade.act(DOWN, false);
        run(1.4);
        double stood = deep(1.75) - was;
        player.teleport(at[0], Y, at[2] + 6);
        run(0.3);
        play.blade.act(DOWN, true);
        double[] top = {Y};
        assertTrue(until(3, () -> {
            top[0] = Math.max(top[0], player.y);
            return top[0] > Y + 0.5 && player.onGround;
        }), "they leap with it, and it brings them down");
        assertTrue(top[0] > Y + 1.2, "as high as a good leap: " + (top[0] - Y));
        run(0.6);
        double leapt = deep(1.9) - was;
        assertTrue(leapt > stood + 0.4, "out of a leap " + leapt + " deep, from standing " + stood);
        assertEquals(0, deep(0) - was, 0.05, "the ground they stand on themselves is whole");
        assertFalse(play.own.injuries.any(), "and their legs are too");
    }

    /** How far down the ground is, so far before them. */
    private double deep(double before) {
        double yaw = Math.toRadians(player.yaw);
        return play.arts.ground.free(player.x + Math.cos(yaw) * before, Y + 1, player.z + Math.sin(yaw) * before, new float[]{0, -1, 0}, 6);
    }

    @Test
    void theGrudgeGivesBackWhatItTook() {
        takes(new Item(Kind.GRUDGE));
        Person p = partner("fight", Kind.SWORD);
        play.blade.keeps(true);
        assertTrue(until(60, () -> { // they don't often strike at what is held up against them
            player.yaw = (float) Math.toDegrees(Math.atan2(p.z() - player.z, p.x() - player.x));
            return play.arts.grudges() > 0;
        }), "it keeps what lands on it");
        float was = p.health();
        play.blade.keeps(false);
        assertTrue(until(6, () -> {
            player.yaw = (float) Math.toDegrees(Math.atan2(p.z() - player.z, p.x() - player.x));
            if (Math.hypot(p.x() - player.x, p.z() - player.z) > 1.4) {
                stand(p.x(), p.z(), 1.2); // after them, wherever they went
            }
            play.shoves();
            return play.arts.grudges() == 0;
        }), "it gives them back with a shove");
        assertEquals(0, play.arts.grudges(), 1e-6);
        assertTrue(p.health() < was || p.out(), "and gives it back: " + p.health());
    }

    @Test
    void firstLightGoesThroughWoodAndSetsNothingOnFire() {
        takes(new Item(Kind.FIRST_LIGHT));
        box(1, -2, 0, 1, 2, 3, VoxelType.PLANK);
        int whole = cubes(1, -2, 0, 1, 2, 3);
        for (int i = 0; i < 3; i++) {
            play.blade.act(LEFT, false);
            run(0.8);
        }
        run(4);
        assertEquals(whole, cubes(1, -2, 0, 1, 2, 3), "nothing burns, and nothing is cut");
    }

    @Test
    void firstLightIsDrawnAndPutOut() {
        takes(new Item(Kind.FIRST_LIGHT));
        Person p = partner("guard", Kind.STAFF);
        player.pitch = -4;
        play.blade.act(LEFT, false);
        run(0.7);
        assertTrue(p.health() < 1, "through plates");
        assertEquals(1, play.arts.seen().marks(), "it is lit");
        right();
        assertEquals(0, play.arts.seen().marks(), "and out");
    }

    @Test
    void whatTheLastWordSpeaksToIsGoneForGood() {
        takes(new Item(Kind.LAST_WORD));
        box(8, -3, 0, 12, 3, 5, VoxelType.STONE);
        int whole = cubes(8, -3, 0, 12, 3, 5);
        Person p = partner("person", null);
        stand(p.x(), p.z(), 5);
        play.press(true);
        run(1);
        play.press(false);
        run(1);
        assertEquals(whole, cubes(8, -3, 0, 12, 3, 5), "let go too early it says nothing");
        assertEquals(1, p.health(), 1e-4f);
        double stood = player.x;
        play.press(true);
        run(3.3);
        assertTrue(play.arts.brace.how > 0.9f, "they brace themselves");
        play.press(false);
        run(2);
        assertTrue(player.x < stood - 0.4, "it pushes them back: " + (player.x - stood));
        int left = cubes(8, -3, 0, 12, 3, 5);
        assertTrue(left < whole - 5 * 64 * 2, "a hole right through: " + (whole - left));
        assertTrue(p.y() < -999, "and nobody is left there");
        assertNotNull(play.own.hand);
        play.press(true);
        run(3.3);
        play.press(false);
        run(1);
        assertEquals(left, cubes(8, -3, 0, 12, 3, 5), "it has to rest for a day");
    }

    @Test
    void whatTheySayInAJumpStillComesOutOfTheirHand() {
        takes(new Item(Kind.LAST_WORD));
        Beam beam = new Beam(play.arts.ground, play.arts.ground.me, play.arts.ground.me.hand(), new float[]{1, 0, 0});
        input.jump = true;
        for (int i = 0; i < 40; i++) {
            run(TICK);
            beam.tick(TICK);
            input.jump = i < 4;
            assertTrue(beam.off(play.arts.ground.me.hand()) < 0.3, "after " + i + " ticks it is " + beam.off(play.arts.ground.me.hand()) + " from it");
        }
        input.jump = false;
    }

    /** Somebody with a sword is after them, who are some way off; how near that one has come after four seconds. */
    private double hunted() {
        takes(null);
        Person p = partner("fight", Kind.SWORD);
        player.teleport(p.x() - 7, Y, p.z() + 3);
        double least = 99;
        for (int i = 0; i < 40; i++) {
            run(0.1);
            least = Math.min(least, Math.hypot(p.x() - player.x, p.z() - player.z));
        }
        return least;
    }

    @Test
    void whoeverHuntsThemIsUponThemAtOnce() {
        double near = hunted();
        assertTrue(near < 2.5, "no nearer than " + near);
    }

    /** The one who hunts them sees one of their own, and thinks nothing of the steps. */
    @Test
    void whoeverHuntsThemLosesThemInTheCoat() {
        play.own.clothe(new Item(Kind.OTHERS_COAT));
        double near = hunted();
        assertFalse(play.own.injuries.any(), "came as near as " + near);
        assertTrue(near > 1.2, "came as near as " + near);
    }

    /** Whoever is after them and has lost sight of them goes by what they hear. */
    @Test
    void whoeverHuntsThemGoesAfterAShell() {
        takes(null);
        Person p = partner("fight", Kind.SWORD);
        play.own.clothe(new Item(Kind.OTHERS_COAT));
        player.teleport(p.x() - 5, Y, p.z() + 25);
        run(1);
        double x = p.x() + 11;
        double z = p.z() - 4;
        play.lying.drop(new Item(Kind.ECHO_SHELL).keeping(com.example.abyss.sound.Sound.STEP_STONE.name()), x, Y + 0.1, z, 0, 0, 0, 0, air.age());
        assertTrue(until(8, () -> Math.hypot(p.x() - x, p.z() - z) < 2.2), "they stay " + Math.hypot(p.x() - x, p.z() - z) + " off");
    }

    /** What is out there when the world is saved isn't lost, and not there twice either. */
    @Test
    void whatIsOutThereIsSavedAsLyingAtTheirFeet() throws java.io.IOException {
        takes(new Item(Kind.HOUND_KNIVES, 2, ""));
        right();
        right();
        run(0.5);
        var bytes = new java.io.ByteArrayOutputStream();
        play.writeWorld(new java.io.DataOutputStream(bytes));
        assertEquals(0, loose(Kind.HOUND_KNIVES), "here they still hover");
        Play again = new Play(world, new com.example.abyss.entity.Player(0, 0, 0), air, powers, SEED);
        again.finds.close();
        again.readWorld(new java.io.DataInputStream(new java.io.ByteArrayInputStream(bytes.toByteArray())));
        assertEquals(2, again.lying.all().stream().filter(l -> l.item.kind() == Kind.HOUND_KNIVES).mapToInt(l -> l.item.count()).sum());
    }

    /** Whoever opens their bag has their hands in it. */
    @Test
    void theLineIsntPulledWhileTheyAreInTheirBag() {
        takes(new Item(Kind.GIVE_AND_TAKE));
        Person p = partner("person", null);
        stand(p.x(), p.z(), 8);
        left(0.8, null);
        assertTrue(until(3, () -> p.health() < 1), "it stays in them");
        play.press(true);
        run(0.2);
        play.layOut();
        run(0.4);
        double far = p.x() - player.x;
        run(1);
        assertEquals(far, p.x() - player.x, 0.3);
    }

    @Test
    void theLastWordIsntSpokenOutOfABag() {
        takes(new Item(Kind.LAST_WORD));
        play.press(true);
        run(1);
        play.layOut();
        run(4);
        play.close();
        play.press(false);
        run(0.2);
        assertEquals(0, play.own.hand.marks(), "nothing was let go");
    }

    /** Through a door that leads elsewhere they go in one step, and what is theirs with them. */
    @Test
    void whatIsOutOfTheHandGoesWithThemThroughADoor() {
        takes(new Item(Kind.HOUND_KNIVES, 1, ""));
        right();
        run(0.5);
        takes(new Item(Kind.CRESCENT));
        left(0.6, null);
        run(0.3);
        assertNull(play.own.hand, "it flies");
        player.teleport(player.x + 40, Y, player.z);
        run(0.05);
        assertTrue(holds(Kind.CRESCENT), "it finds the hand wherever that is");
        assertEquals(1, play.arts.out().size(), "and the knife hovers");
        play.dies("You fell.");
        run(1);
        var knife = play.lying.all().stream().filter(l -> l.item.kind() == Kind.HOUND_KNIVES).findAny().orElseThrow();
        assertEquals(player.x, knife.x, 4);
    }

    /** Nothing goes after them to where they wake: it lies where it was. */
    @Test
    void whatIsOutOfTheHandFallsWhenTheyDie() {
        takes(new Item(Kind.HOUND_KNIVES, 2, ""));
        right();
        right();
        run(0.5);
        assertEquals(0, loose(Kind.HOUND_KNIVES));
        play.dies("You fell.");
        run(1);
        assertTrue(play.arts.out().isEmpty());
        assertEquals(2, loose(Kind.HOUND_KNIVES));
    }

    /** One that sticks in a wall as well. */
    @Test
    void aHarpoonFallsWhenTheyDie() {
        box(6, -2, 0, 7, 2, 4, VoxelType.STONE);
        takes(new Item(Kind.GIVE_AND_TAKE));
        left(0.8, null);
        run(0.7);
        assertEquals(1, play.arts.out().size(), "it is out there");
        play.dies("You fell.");
        run(1);
        assertTrue(play.arts.out().isEmpty());
        assertEquals(1, loose(Kind.GIVE_AND_TAKE));
    }

    @Test
    void whatWasCutFallsOnWhoeverStandsThere() {
        takes(new Item(Kind.THIN_EDGE));
        Person p = partner("person", null);
        // It falls the way the blade went, and away from whoever cut it.
        int x = (int) Math.floor(p.x() - 1.8);
        int z = (int) Math.floor(p.z() - 3.6);
        for (int u = 0; u < 8; u++) {
            world.setBlock(x, Y + u, z, VoxelType.WOOD);
        }
        stand(x + 0.5, z + 0.5, 1.6);
        run(0.2);
        play.blade.act(RIGHT, false);
        assertTrue(until(6, () -> p.health() < 1), "the tree comes down on whoever stands there");
    }

    @Test
    void oneCutFellsATreeWithAllItsLeaves() {
        takes(new Item(Kind.THIN_EDGE));
        box(1, 0, 0, 1, 0, 6, VoxelType.WOOD);
        for (int a = -2; a <= 2; a++) {
            for (int r = -2; r <= 2; r++) {
                for (int u = 5; u <= 8; u++) {
                    if ((a != 0 || r != 0 || u > 6) && a * a + r * r + (u - 6.5) * (u - 6.5) < 6.5) {
                        world.setBlock(bx + 1 + a, Y + u, bz + r, VoxelType.LEAVES);
                    }
                }
            }
        }
        player.teleport(at[0] - 0.7, Y, at[2]);
        player.pitch = -14;
        play.blade.act(RIGHT, false);
        run(6);
        assertEquals(0, cubes(1, 0, 3, 1, 0, 6), "it lies there");
        assertTrue(cubes(-12, -12, 0, 14, 12, 3) > 6 * 64, "and is all world again");
    }
}
