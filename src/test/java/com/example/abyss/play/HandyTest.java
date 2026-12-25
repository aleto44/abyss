package com.example.abyss.play;

import com.example.abyss.build.Stair;
import com.example.abyss.build.Work;
import com.example.abyss.entity.Gifts;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Effort;
import com.example.abyss.mob.Pit;
import com.example.abyss.sound.Noises;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What each of the artifacts does that isn't a weapon, and each of the small ones: one rule each, by the buttons a player has. */
class HandyTest {

    private static final float TICK = 1 / 60f;
    /** Rock up to here where x is below 0, and thirty-two blocks lower beyond. */
    private static final int TOP = 32;

    private World world;
    private Air air;
    private Player player;
    private Play play;
    private Noises noises;
    private final PlayerInput input = new PlayerInput();

    @BeforeEach
    void make() {
        world = new World();
        air = new Air(42);
        WorldEdits edits = new WorldEdits();
        world.keepEdits(edits, air::age);
        Regrowth regrowth = new Regrowth(world, edits, (x, y, z) -> false, (x, y, z) -> { });
        Powers powers = new Powers(world, air, regrowth, (x, y, z) -> false, regrowth::changed);
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                for (int cy = -2; cy <= 3; cy++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, cy < 0 || cy < 1 && cx < 0 ? VoxelType.STONE : VoxelType.AIR));
                }
            }
        }
        player = new Player(-4.5, TOP, 0.5);
        player.yaw = 0;
        play = new Play(world, player, air, powers, 42);
        noises = new Noises();
        play.meets(new Pit(42, noises));
        play.ears = (s, x, y, z, loud, pitch) -> noises.add(s, x, y, z, loud, air.age());
        run(0.1);
    }

    /** Nobody looks for what lies about there any more. */
    @AfterEach
    void leave() {
        play.finds.close();
    }

    private void run(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            air.tick(TICK);
            player.tick(world, input, TICK);
            play.tick(TICK);
        }
    }

    private float[] dir() {
        double y = Math.toRadians(player.yaw);
        double p = Math.toRadians(player.pitch);
        return new float[]{(float) (Math.cos(p) * Math.cos(y)), (float) Math.sin(p), (float) (Math.cos(p) * Math.sin(y))};
    }

    private void look(float yaw, float pitch) {
        player.yaw = yaw;
        player.pitch = pitch;
        float[] d = dir();
        play.look(player.x, player.y + Player.EYE_HEIGHT, player.z, d[0], d[1], d[2]);
    }

    private void right() {
        right(true);
    }

    private void right(boolean just) {
        float[] d = dir();
        play.use(true, just, player.x, player.y + Player.EYE_HEIGHT, player.z, d[0], d[1], d[2], TICK);
    }

    private void left() {
        play.press(true);
        run(0.05);
        play.press(false);
        run(0.05);
    }

    private Item hold(Kind k) {
        play.own.hand = new Item(k);
        run(0.05);
        return play.own.hand;
    }

    private Loose only(Kind k) {
        List<Loose> all = play.lying.all().stream().filter(l -> l.item.kind() == k).toList();
        assertEquals(1, all.size(), "one of them lies there: " + play.lying.all().stream().map(l -> l.item.kind()).toList());
        return all.getFirst();
    }

    private List<Sound> heard(double within) {
        List<Sound> out = new ArrayList<>();
        noises.since(air.age(), within).forEach(n -> out.add(n.sound()));
        return out;
    }

    // ------------------------------------------------------------------ the umbrella

    @Test
    void underAnUmbrellaTheyLandUnhurtAndWithoutItTheyDoNot() {
        hold(Kind.UMBRELLA);
        player.teleport(4.5, TOP, 0.5);
        run(0.4);
        assertTrue(player.vy < -6, "they fall");
        right();
        assertTrue(play.own.open);
        run(1);
        assertEquals(-2.6, player.vy, 1.5, "slowly, but for what wind there is");
        assertEquals(Gifts.Way.FLOAT, player.gifts.way);
        assertEquals(1, play.arts.seen().marks(), "it is seen open");
        run(14);
        assertTrue(player.onGround);
        assertFalse(play.down());
        for (com.example.abyss.item.Injuries.Part p : com.example.abyss.item.Injuries.Part.values()) {
            assertEquals(com.example.abyss.item.Injuries.State.FINE, play.own.injuries.of(p), "not a scratch");
        }
        left();
        assertFalse(play.own.open, "the left button shuts it");
        assertFalse(play.blade.swing().on(), "and doesn't strike as well");
    }

    @Test
    void anUmbrellaNeedsRoomAndShutsInWaterAndWhenItLeavesTheHand() {
        hold(Kind.UMBRELLA);
        world.setBlock(-5, TOP + 2, 0, VoxelType.STONE);
        right();
        assertFalse(play.own.open, "there is a rock right over their head");
        world.setBlock(-5, TOP + 2, 0, VoxelType.AIR);
        right();
        assertTrue(play.own.open);
        play.own.hand = null;
        run(0.05);
        assertFalse(play.own.open);
        assertFalse(player.gifts.umbrella);
        hold(Kind.UMBRELLA);
        right();
        for (int y = 0; y < 3; y++) {
            for (int x = -6; x < -2; x++) {
                for (int z = -2; z < 3; z++) {
                    world.setBlock(x, TOP + y, z, VoxelType.WATER);
                }
            }
        }
        run(0.5);
        assertFalse(play.own.open, "not under water");
    }

    @Test
    void nothingThatFallsGetsPastAnOpenUmbrella() {
        hold(Kind.UMBRELLA);
        right();
        run(0.1);
        Loose stone = play.lying.drop(new Item(Kind.HAMMER), player.x + 0.2, TOP + 7, player.z, 0, 0, 0, 0, air.age());
        for (int i = 0; i < 90; i++) {
            run(TICK);
            assertFalse(stone.y < TOP + 2 && Math.hypot(stone.x - player.x, stone.z - player.z) < 0.3, "it came through");
        }
        assertTrue(stone.y < TOP + 0.5, "it slid off and lies beside them");
        double at = play.arts.handy.lid(player.x - 3, TOP + 5.3, player.z, 0.7071, -0.7071, 0, 8);
        assertTrue(at > 0, "an arrow from above");
        assertEquals(-1, play.arts.handy.lid(player.x - 3, TOP + 1.5, player.z, 1, 0, 0, 8), "but not one from in front");
        left();
        assertEquals(-1, play.arts.handy.lid(player.x - 3, TOP + 5.3, player.z, 0.7071, -0.7071, 0, 8));
    }

    // ------------------------------------------------------------------ the candle

    @Test
    void whatIsInTheCandlesLightTakesFourTimesAsLongButNotWhoeverLitIt() {
        hold(Kind.SLOW_CANDLE);
        left();
        assertEquals("lit", play.own.hand.blood());
        run(0.2);
        assertEquals(0.25f, play.arts.art.at(new Object(), player.x + 2, player.y + 1, player.z, 5), 0.06f);
        assertEquals(1, play.arts.art.at(play, player.x, player.y + 1, player.z, 5), 1e-6);
        // Two apples fall from as high up, one in the light and one far from it.
        Loose near = play.lying.drop(new Item(Kind.APPLE), player.x + 2, TOP + 3, player.z, 0, 0, 0, 0, air.age());
        Loose far = play.lying.drop(new Item(Kind.APPLE), player.x - 18, TOP + 3, player.z, 0, 0, 0, 0, air.age());
        run(0.4);
        assertTrue(TOP + 3 - near.y < 0.35 * (TOP + 3 - far.y), "it hangs in the air as if there were time: " + near.y + ", " + far.y);
        left();
        assertEquals("", play.own.hand.blood(), "pinched out, to be lit again");
        run(0.1);
        assertEquals(1, play.arts.art.at(new Object(), player.x + 2, player.y + 1, player.z, 5), 1e-6);
    }

    @Test
    void aCandleBurnsDownOnlyWhileItIsLitAlsoWhereItWasSetDown() {
        hold(Kind.SLOW_CANDLE);
        run(5);
        assertEquals(0, play.own.hand.marks());
        play.cover();
        run(5.2);
        assertEquals(5, play.own.hand.marks(), 1);
        player.pitch = -50;
        right();
        assertNull(play.own.hand);
        run(12);
        Loose l = only(Kind.SLOW_CANDLE);
        assertEquals("lit", l.item.blood());
        assertTrue(l.item.marks() >= 9, "it burnt on: " + l.item.marks());
        assertEquals(0.25f, play.arts.art.at(new Object(), l.x, l.y + 1, l.z + 1, 5), 0.06f, "and slows what is near it");
        Loose last = play.lying.drop(new Item(Kind.SLOW_CANDLE).keeping("lit").keeping(Numbers.CANDLE_LASTS - 2), l.x + 1, l.y, l.z, 0, 0, 0, 0, air.age());
        run(3);
        assertFalse(play.lying.all().contains(last));
        assertEquals(1, play.lying.all().size(), "one has burnt down, and one hasn't");
    }

    // ------------------------------------------------------------------ thick air

    @Test
    void whatComesFastIsSlowedWhileTheRingIsHeldUp() {
        hold(Kind.THICK_AIR);
        assertEquals(1, play.arts.art.at(new Object(), player.x + 1, player.y + 1, player.z, 30), 1e-6);
        for (int i = 0; i < 30; i++) {
            right(i == 0);
            run(TICK);
        }
        assertTrue(play.arts.art.at(new Object(), player.x + 1, player.y + 1, player.z, 30) < 0.5, "an arrow");
        assertEquals(1, play.arts.art.at(new Object(), player.x + 1, player.y + 1, player.z, 1.2), 0.05, "somebody who walks up");
        run(1);
        assertEquals(1, play.arts.art.at(new Object(), player.x + 1, player.y + 1, player.z, 30), 1e-6, "no longer than that");
        play.press(true);
        run(0.4);
        assertTrue(play.arts.art.at(new Object(), player.x + 1, player.y + 1, player.z, 30) < 0.5, "the left button does it too");
        assertFalse(play.blade.swing().on());
    }

    // ------------------------------------------------------------------ the bottle

    @Test
    void theBottleFillsAsTheyFallAndLetsAllOfItOutAtOnce() {
        hold(Kind.BOTTLE_OF_BREATH);
        left();
        assertTrue(play.arts.art.all().stream().noneMatch(g -> g instanceof com.example.abyss.art.Gale), "there is nothing in it");
        play.becomes(play.own.hand, play.own.hand.keeping(0));
        player.teleport(4.5, TOP + 20, 0.5);
        run(1.1);
        int full = play.own.hand.marks();
        assertTrue(full >= 8, "a fall is wind enough: " + full);
        play.becomes(play.own.hand, play.own.hand.keeping(80));
        Loose apple = play.lying.drop(new Item(Kind.APPLE), player.x + 2.5, player.y + 1.5, player.z, 0, 0, 0, 0, air.age());
        player.pitch = 0;
        left();
        run(0.3);
        assertTrue(play.own.hand.marks() < 25, "it is empty again, but for what they have fallen since: " + play.own.hand.marks());
        assertTrue(apple.x > player.x + 3.2 || apple.vx > 2, "what was before them flies off: " + apple.vx);
        assertTrue(player.vx < -1, "and it throws them back a little: " + player.vx);
    }

    // ------------------------------------------------------------------ the shell

    @Test
    void theShellMakesTheSoundTheyHeardWhereItLiesUntilItIsPickedUp() {
        noises.add(Sound.BLAST, 200, TOP, 0, 1, air.age()); // too far for a splash, near enough for powder
        noises.add(Sound.SPLASH, 200, TOP, 0, 1, air.age());
        run(0.6);
        assertEquals("BLAST", play.own.sounds.getFirst());
        assertFalse(play.own.sounds.contains("SPLASH"), "they never heard that one");
        hold(Kind.ECHO_SHELL);
        left();
        assertEquals("BLAST", play.own.hand.blood());
        left();
        assertEquals("STEP_STONE", play.own.hand.blood(), "footsteps everybody has heard");
        run(3);
        assertEquals("STEP_STONE", play.own.hand.blood());
        player.pitch = -50;
        right();
        run(3);
        Loose l = only(Kind.ECHO_SHELL);
        assertTrue(heard(2).stream().filter(s -> s == Sound.STEP_STONE).count() >= 3, "it walks up and down there");
        play.lying.take(l);
        play.own.hand = l.item;
        run(3);
        assertFalse(heard(2).contains(Sound.STEP_STONE), "in the hand it is still");
    }

    // ------------------------------------------------------------------ the stair

    private Work stair() {
        return play.works.all().stream().filter(w -> w.sort == Work.Sort.STAIR).findFirst().orElse(null);
    }

    @Test
    void theStairSpansAGapSoThatTheyCanWalkAcross() {
        for (int x = 10; x < 14; x++) { // an island, ten blocks out
            for (int z = -4; z < 5; z++) {
                world.setBlock(x, TOP - 1, z, VoxelType.STONE);
            }
        }
        player.teleport(-1.2, TOP, 0.5);
        run(0.2);
        hold(Kind.FOLDING_STAIR);
        player.pitch = (float) -Math.toDegrees(Math.atan2(Player.EYE_HEIGHT + 0.2, 11.5));
        right();
        assertNotNull(play.own.hand, "they swing it back first, and still have it");
        assertNull(stair());
        run(Effort.GATHERS + 0.05);
        assertNull(play.own.hand);
        assertNotNull(stair());
        assertTrue(Stair.out(stair()) < 5, "one step after another");
        run(2);
        input.forward = 1;
        for (int i = 0; i < 60 * 8 && player.x < 10.8; i++) {
            run(TICK);
            assertTrue(player.y > TOP - 0.8, "they are still up there at " + player.x + ": " + player.y);
        }
        input.forward = 0;
        assertTrue(player.x > 10.5, "they are across: " + player.x);
    }

    @Test
    void aStairThrownInAJumpStandsOnTheGroundUnderIt() {
        run(0.2);
        hold(Kind.FOLDING_STAIR);
        look(180, 20);
        input.jump = true;
        run(0.1);
        input.jump = false;
        assertFalse(player.onGround);
        right();
        run(Effort.GATHERS + 0.05);
        assertNotNull(stair());
        assertEquals(TOP, stair().ay, 0.05);
        run(1);
        assertTrue(player.onGround && player.y >= TOP - 0.01, "and they come down as ever: " + player.y);
    }

    @Test
    void highOverTheGroundThereIsNothingForAStairToStandOn() {
        player.teleport(0.5, TOP + 30, 0.5);
        hold(Kind.FOLDING_STAIR);
        right();
        run(Effort.GATHERS + 0.05);
        assertNull(stair());
        assertNotNull(play.own.hand);
    }

    @Test
    void aStairThatIsPutAwayWhileItIsSwungBackIsntThrown() {
        run(0.2);
        hold(Kind.FOLDING_STAIR);
        right();
        run(0.1);
        Item it = play.own.hand;
        play.own.hand = null;
        run(1);
        assertNull(stair());
        play.own.hand = it;
        run(1);
        assertNull(stair(), "and nothing of it comes later");
        assertEquals(it, play.own.hand);
    }

    @Test
    void theStairEndsAtAnEdgeTheyLookAtOrJustOver() {
        for (int y = TOP; y < TOP + 6; y++) {
            for (int z = -6; z < 7; z++) {
                for (int x = -16; x < -11; x++) {
                    world.setBlock(x, y, z, VoxelType.STONE);
                }
            }
        }
        for (double over : new double[]{-0.7, 0.9}) {
            if (stair() != null) {
                play.works.remove(stair());
            }
            player.teleport(-3.5, TOP, 0.5);
            run(0.2);
            hold(Kind.FOLDING_STAIR);
            look(180, (float) Math.toDegrees(Math.atan2(6 + over - Player.EYE_HEIGHT, 7.5)));
            right();
            run(2);
            double[] end = Stair.at(stair(), Stair.out(stair()) - 1);
            assertEquals(TOP + 6, end[1], 0.3, "it ends at the top, looked at " + over + " over the edge");
            input.forward = 1;
            for (int i = 0; i < 60 * 8 && player.x > -13; i++) {
                run(TICK);
            }
            input.forward = 0;
            assertTrue(player.x < -12.5 && player.y > TOP + 5.9, "they walk up and are on it: " + player.x + ", " + player.y);
        }
    }

    @Test
    void theStairGoesUpToWhatTheyLookAtAndFoldsUpWithItsLastStep() {
        for (int y = TOP; y < TOP + 6; y++) {
            for (int z = -6; z < 7; z++) {
                for (int x = 3 - 16; x < 5 - 16; x++) {
                    world.setBlock(x, y, z, VoxelType.STONE);
                }
            }
        }
        player.teleport(-3.5, TOP, 0.5);
        run(0.2);
        hold(Kind.FOLDING_STAIR);
        look(180, (float) Math.toDegrees(Math.atan2(6 - Player.EYE_HEIGHT, 7.5)));
        right();
        run(2);
        Work w = stair();
        assertNotNull(w);
        double[] end = Stair.at(w, Stair.out(w) - 1);
        assertTrue(end[1] > TOP + 4.5, "it gets up there: " + end[1]);
        input.forward = 1;
        for (int i = 0; i < 60 * 8 && player.y < TOP + 5.2; i++) {
            run(TICK);
        }
        input.forward = 0;
        assertTrue(player.y > TOP + 4.5, "and they climb it: " + player.y);
        run(0.3);
        for (float p = -89; p < 0 && stair() != null; p += 4) {
            for (float yaw = 0; yaw < 360 && stair() != null; yaw += 45) {
                look(yaw, p);
                if (play.aim != null && "fold it up".equals(play.aim.does())) {
                    play.interact();
                }
            }
        }
        assertNull(stair(), "folded");
        assertEquals(Kind.FOLDING_STAIR, play.own.hand.kind());
    }

    @Test
    void theStairFoldsByTheFirstStepThatIsOutOfTheGround() {
        player.teleport(-3.2, TOP, 0.5);
        run(0.2);
        hold(Kind.FOLDING_STAIR);
        look(0, 0);
        right();
        run(Effort.GATHERS + 0.05);
        assertNotNull(stair());
        run(2);
        player.teleport(-0.5, TOP, 0.5);
        run(0.1);
        for (float p = -89; p < 0 && stair() != null; p += 4) {
            look(0, p);
            if (play.aim != null && "fold it up".equals(play.aim.does())) {
                play.interact();
            }
        }
        assertNull(stair(), "folded");
    }

    @Test
    void theStairIsStillThereWhenTheWorldIsReadAgain() throws Exception {
        player.teleport(-1.2, TOP, 0.5);
        run(0.2);
        hold(Kind.FOLDING_STAIR);
        right();
        run(Effort.GATHERS + 0.05);
        assertNotNull(stair());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        play.works.write(new DataOutputStream(bytes));
        for (Work w : List.copyOf(play.works.all())) {
            play.works.remove(w);
        }
        play.works.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        run(2);
        Work w = stair();
        assertNotNull(w);
        assertEquals(Kind.FOLDING_STAIR, w.shown.kind());
        assertEquals(Stair.STEPS, Stair.out(w), "it goes on unfolding, too");
    }

    // ------------------------------------------------------------------ the compass, and the coat

    @Test
    void theCompassPointsToWhereItWasSetDown() {
        hold(Kind.HOMESICK_COMPASS);
        assertEquals(0, play.arts.seen().marks(), "it has no home yet");
        look(90, -50);
        right();
        run(0.5);
        Loose l = only(Kind.HOMESICK_COMPASS);
        play.lying.take(l);
        play.own.hand = l.item;
        player.teleport(l.x - 10, TOP, l.z);
        run(0.1);
        assertEquals(1000, play.arts.seen().marks(), 1, "straight along x");
        player.teleport(l.x, TOP, l.z + 10);
        assertEquals(1270, play.arts.seen().marks(), 1);
    }

    @Test
    void theCoatFoolsEyesUntilTheyStrike() {
        assertFalse(play.prey.disguised());
        play.own.clothe(new Item(Kind.OTHERS_COAT));
        run(0.1);
        assertTrue(play.prey.disguised());
        play.arts.handy.struck();
        assertFalse(play.prey.disguised(), "none of its own does that");
        run(9);
        assertTrue(play.prey.disguised());
    }

    // ------------------------------------------------------------------ the small ones

    @Test
    void aWarmSpoonKeepsTheirHandsFromGettingStiff() {
        play.body.chill.cold = 1;
        assertTrue(play.body.chill.shakes() > 0.5 && play.body.chill.hands() < 1);
        hold(Kind.WARM_SPOON);
        run(1);
        play.body.chill.cold = 1;
        assertEquals(0, play.body.chill.shakes());
        assertEquals(1, play.body.chill.hands());
        assertTrue(play.body.chill.slows() < 1, "their legs are as cold as ever");
    }

    @Test
    void theMarbleRollsDownOverTheEdge() {
        hold(Kind.DOWNHILL_MARBLE);
        player.yaw = 180; // away from it: the marble knows better
        right();
        assertNull(play.own.hand);
        run(9);
        Loose l = only(Kind.DOWNHILL_MARBLE);
        assertTrue(l.y < 1, "it lies at the bottom: " + l.x + ", " + l.y);
    }

    @Test
    void theMatchBurnsWhenItIsWet() {
        hold(Kind.WET_MATCH);
        run(0.2);
        assertEquals("", play.arts.seen().blood());
        play.body.chill.wet = 1;
        run(0.1);
        assertEquals("lit", play.arts.seen().blood());
    }

    @Test
    void theCoinClinksWhereItIsThrownAndComesBack() {
        hold(Kind.LOYAL_COIN);
        player.yaw = 180;
        player.pitch = 5;
        right();
        assertNull(play.own.hand);
        run(1.2);
        Loose l = only(Kind.LOYAL_COIN);
        assertTrue(player.x - l.x > 4, "it is out there: " + l.x);
        run(2.5);
        assertTrue(play.lying.all().isEmpty());
        assertEquals(Kind.LOYAL_COIN, play.own.hand.kind(), "and back");
    }

    @Test
    void theSockDriesThem() {
        play.body.chill.wet = 0.9f;
        hold(Kind.DRY_SOCK);
        right();
        assertEquals(0, play.body.chill.wet);
    }

    @Test
    void onlyWhoSatByAFireWithThemIsAFriendAndThatIsKept() throws Exception {
        play.arts.handy.sits("smith#0", 12);
        assertTrue(play.own.friends.isEmpty());
        play.arts.handy.sits("smith#0", 9);
        assertTrue(play.own.friends.containsKey("smith#0"));
        hold(Kind.FRIENDS_WHISTLE);
        right();
        assertFalse(play.own.friends.get("smith#0").isEmpty(), "they know from where");
        assertNotNull(play.arts.handy.called);
        play.own.sounds.add("BLAST");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        play.own.write(new DataOutputStream(bytes));
        play.own.anew();
        assertTrue(play.own.friends.isEmpty());
        play.own.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        assertTrue(play.own.friends.containsKey("smith#0"));
        assertTrue(play.own.sounds.contains("BLAST"));
    }
}
