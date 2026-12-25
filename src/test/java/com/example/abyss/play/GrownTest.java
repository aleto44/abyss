package com.example.abyss.play;

import com.example.abyss.entity.Gifts;
import com.example.abyss.item.Injuries.Part;
import com.example.abyss.item.Injuries.State;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Effort;
import com.example.abyss.life.Person;
import com.example.abyss.life.Weapon;
import com.example.abyss.sound.Noises;
import com.example.abyss.mob.Pit;
import com.example.abyss.sound.Sound;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Tag;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the augments do that have grown into the player, with the keys a player has. */
@Tag("slow")
class GrownTest extends Floor {

    private static final double LONG_AGO = -1000 * 86400.0;

    private void grows(Kind... kinds) {
        for (Kind k : kinds) {
            play.own.putOn(k, LONG_AGO);
        }
        run(0.1);
        assertEquals(1, play.own.growth(kinds[0], air.age()), 1e-4);
    }

    /** The key goes down, and they look where they look. */
    private void press() {
        double yaw = Math.toRadians(player.yaw);
        double pitch = Math.toRadians(player.pitch);
        play.gift(player.x, player.y + player.eyes(), player.z, (float) (Math.cos(pitch) * Math.cos(yaw)), (float) Math.sin(pitch), (float) (Math.cos(pitch) * Math.sin(yaw)));
    }

    private void holds(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            play.holds();
            run(1 / 60.0);
        }
    }

    private void lets() {
        play.grown.key(false);
    }

    private void falls(double from) {
        player.teleport(at[0], Y + from, at[2]);
        run(0.2);
        lands();
        run(0.1);
    }

    private void lands() {
        assertTrue(until(12, () -> player.onGround && player.y < Y + 0.5), "they came down");
    }

    private boolean whole() {
        return !play.own.injuries.any() && !play.body.away();
    }

    private List<Sound> ears() {
        List<Sound> heard = new ArrayList<>();
        play.ears = (s, x, y, z, loud, pitch) -> heard.add(s);
        return heard;
    }

    // ------------------------------------------------------------------ Spare Hands

    @Test
    void spareHandsHaveSlotsOfTheirOwnAndWhatTheyHoldShines() throws IOException {
        assertFalse(play.grown.hands());
        grows(Kind.SPARE_HANDS);
        assertTrue(play.grown.hands());
        play.layOut();
        assertEquals(2, play.spread.spots.stream().filter(s -> s.what() == Spread.Beside.SPARE).count(), "two more places in the bag");
        play.close();
        assertTrue(com.example.abyss.item.Belongings.spares(Kind.LAMP) && com.example.abyss.item.Belongings.spares(Kind.CANDLE));
        assertFalse(com.example.abyss.item.Belongings.spares(Kind.SWORD), "they don't swing");
        play.own.spare[0] = new Item(Kind.LAMP);
        run(0.2);
        assertTrue(play.glow.has(Kind.LAMP), "it is held, and works");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        play.own.gift = Kind.BOULDER;
        play.own.write(new DataOutputStream(out));
        var again = new com.example.abyss.item.Belongings();
        again.read(new DataInputStream(new ByteArrayInputStream(out.toByteArray())));
        assertNotNull(again.spare[0]);
        assertEquals(Kind.LAMP, again.spare[0].kind());
        assertEquals(Kind.BOULDER, again.gift);
    }

    @Test
    void anOpenSpareHandGetsTheEdgeAndFullOnesDont() {
        box(-6, -3, 0, -1, 3, 7, VoxelType.STONE); // a high block behind them
        box(0, -3, -1, 0, 3, -1, VoxelType.STONE);
        grows(Kind.SPARE_HANDS);
        assertTrue(hangs(), "one hand is enough");
        run(1);
        double y = player.y;
        assertTrue(y > Y + 5.5, "and holds: " + (y - Y));
        run(1);
        assertEquals(y, player.y, 0.05);
        input.jump = true;
        run(1.2);
        input.jump = false;
        assertTrue(until(2, () -> player.onGround && player.y > Y + 7.9), "up they get: " + (player.y - Y));
        play.own.spare[0] = new Item(Kind.LAMP);
        assertTrue(hangs(), "the other one still can");
        play.own.spare[1] = new Item(Kind.LAMP);
        player.teleport(at[0], Y, at[2]);
        run(0.3);
        assertFalse(hangs(), "both full");
    }

    @Test
    void anotherHandOpensTheUmbrellaWhenTheyFall() {
        grows(Kind.SPARE_HANDS);
        play.own.spare[1] = new Item(Kind.UMBRELLA);
        play.own.hand = new Item(Kind.SWORD);
        run(0.5);
        assertFalse(play.own.open, "not while they stand");
        player.teleport(at[0], Y + 45, at[2]);
        run(2.5);
        assertTrue(play.own.open, "it opens it");
        assertEquals(1, play.grown.doing(0, 0, 0, 1).holds[1].marks(), "and is seen to");
        assertTrue(player.vy > -7, "it carries them: " + player.vy);
        assertTrue(until(30, () -> player.onGround));
        assertTrue(whole(), "and they come down softly");
        run(1.5);
        assertFalse(play.own.open, "and it is folded");
        play.own.spare[0] = new Item(Kind.THICK_AIR);
        run(0.3);
        assertEquals(1, play.grown.doing(0, 0, 0, 1).holds[0].marks(), "the ring is held up by itself");
        assertEquals(Kind.SWORD, play.own.hand.kind(), "their own hand had nothing to do with it");
    }

    @Test
    void whatOtherHandsHeldStaysWithTheBody() {
        play.own.spare[0] = new Item(Kind.LAMP);
        play.own.little = new Item(Kind.CANDLE);
        var r = com.example.abyss.item.Remains.of(play.own, 0, 0, 0, 0, 0, "");
        assertTrue(play.own.spare[0] == null && play.own.little == null);
        assertTrue(r.bag.has(Kind.LAMP) || r.hooks.stream().anyMatch(i -> i.kind() == Kind.LAMP));
        assertTrue(r.bag.has(Kind.CANDLE) || r.hooks.stream().anyMatch(i -> i.kind() == Kind.CANDLE));
    }

    /** They come down past the edge of the block behind them. */
    private boolean hangs() {
        player.teleport(bx + 0.35, Y + 10.5, at[2]);
        for (int i = 0; i < 90; i++) {
            run(1 / 60.0);
            if (player.gifts.way == Gifts.Way.HANG) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ Bell Throat

    @Test
    void theBellIsHeardAndSendsWhoeverStandsBeforeItReeling() {
        grows(Kind.BELL_THROAT);
        Person p = partner("person", null);
        stand(p.x(), p.z(), 2);
        List<Sound> heard = ears();
        double was = Math.hypot(p.x() - player.x, p.z() - player.z);
        press();
        holds(0.3);
        assertFalse(heard.contains(Sound.TOWN_BELL), "first they draw breath");
        holds(0.6);
        lets();
        assertTrue(heard.contains(Sound.TOWN_BELL));
        run(1);
        assertTrue(Math.hypot(p.x() - player.x, p.z() - player.z) > was + 0.5, "it pushes them back");
        heard.clear();
        press();
        holds(0.1);
        lets();
        assertFalse(heard.contains(Sound.OX_LOW) && play.grown.keyDown(), "not again at once");
    }

    // ------------------------------------------------------------------ Boulder

    @Test
    void nothingHurtsAStoneAndItFallsHard() {
        grows(Kind.BOULDER);
        player.teleport(at[0], Y + 40, at[2]);
        run(0.2);
        press();
        assertTrue(player.gifts.stone);
        lands();
        run(0.3);
        assertTrue(whole(), "stone falls and is whole");
        assertFalse(play.fights(), "and does nothing else");
        lets();
        assertFalse(player.gifts.stone);
        run(0.3);
        falls(14);
        assertFalse(whole(), "flesh isn't");
    }

    @Test
    void aSwordRingsOffAStone() {
        grows(Kind.BOULDER);
        partner("fight", Kind.SWORD);
        press();
        run(12);
        assertTrue(whole(), "their sword rings off it");
    }

    @Test
    void aBoulderRollsOnAndKnocksOverWhoIsInTheWay() {
        grows(Kind.BOULDER);
        Person p = partner("person", null);
        stand(p.x(), p.z(), 5);
        press();
        player.vx = 13;
        float was = p.health();
        String how = "";
        for (int i = 0; i < 12; i++) {
            run(0.1);
            how += String.format(" %.1f@%.1f/%.1f(%.1f)", player.x, p.x(), p.z() - player.z, player.vx);
        }
        assertTrue(p.health() < was, "it hurts them:" + how);
        assertTrue(whole());
        assertTrue(player.x > at[0] - 1, "and it went on");
        assertTrue(player.gifts.turned != 0, "round and round");
    }

    // ------------------------------------------------------------------ Spring Shins

    @Test
    void springShinsLeapByHowLongTheyAreHeld() {
        grows(Kind.SPRING_SHINS);
        double tap = leaps(0.05);
        double half = leaps(0.4);
        double full = leaps(1);
        assertTrue(tap < 2, "a tap is a jump: " + tap);
        assertTrue(half > tap + 2 && half < full - 2, tap + " " + half + " " + full);
        assertEquals(15, full, 2);
        assertTrue(whole(), "landing from there is nothing to them");
        falls(60);
        assertFalse(whole(), "but there is an end to it");
    }

    private double leaps(double held) {
        player.teleport(at[0], Y, at[2]);
        run(0.3);
        input.jump = true;
        run(held);
        input.jump = false;
        double[] top = {0};
        until(8, () -> {
            top[0] = Math.max(top[0], player.y - Y);
            return player.onGround && top[0] > 0.5;
        });
        run(0.2);
        return top[0];
    }

    // ------------------------------------------------------------------ Spinneret

    @Test
    void aLineCatchesThemAndTheySwingFromIt() {
        grows(Kind.SPINNERET);
        box(0, -4, 20, 9, 4, 21, VoxelType.STONE); // a slab overhead
        player.teleport(at[0], Y + 14, at[2]);
        player.pitch = 40;
        press();
        holds(0.4);
        assertTrue(player.gifts.line, "it holds");
        double least = 99;
        double most = player.x;
        for (int i = 0; i < 240; i++) {
            holds(1 / 60.0);
            least = Math.min(least, player.y - Y);
            most = Math.max(most, player.x);
        }
        assertTrue(least > 1, "they hang: " + least);
        assertTrue(most > at[0] + 3, "and swing: " + (most - at[0]));
        double y = player.y;
        input.jump = true;
        holds(1.5);
        input.jump = false;
        assertTrue(player.y > y + 2 || player.y > Y + 16, "they reel themselves up: " + (player.y - y));
        lets();
        assertFalse(player.gifts.line);
        assertTrue(until(6, () -> player.onGround), "let go of, they fall");
    }

    @Test
    void whereThereIsNothingTheLineFindsNoHold() {
        grows(Kind.SPINNERET);
        player.pitch = 60;
        press();
        holds(1);
        assertFalse(player.gifts.line);
        lets();
    }

    // ------------------------------------------------------------------ Tidal Blood

    @Test
    void whatTheyWeighGoesWithTheBreath() {
        assertEquals(1, Grown.weighs(1, 0), 1e-4);
        assertTrue(Grown.weighs(1, 1) < 0.35, "breathing out");
        assertTrue(Grown.weighs(1, -1) > 1.6, "breathing in");
        assertTrue(Grown.weighs(0.2f, 1) > Grown.weighs(1, 1));
        grows(Kind.TIDAL_BLOOD);
        player.gifts.weight = 1;
        run(0.02);
        assertEquals(Grown.weighs(1, com.example.abyss.world.air.Breath.flow(air.time())), player.gifts.weight, 0.02);
    }

    // ------------------------------------------------------------------ Ram Brow

    @Test
    void headFirstTheyKnockSomebodyOver() {
        grows(Kind.RAM_BROW);
        Person p = partner("person", null);
        stand(p.x(), p.z(), 7);
        press();
        assertTrue(player.gifts.rams <= 0, "from standing it isn't at once");
        run(0.3);
        lets();
        run(1);
        assertTrue(player.gifts.rams <= 0, "and nothing if they let go of it before");
        input.forward = 1;
        input.sprint = true;
        run(0.7);
        double was = p.x();
        float health = p.health();
        press();
        assertTrue(player.gifts.rams > 0);
        run(1.2);
        input.forward = 0;
        input.sprint = false;
        assertTrue(p.health() < health);
        assertTrue(p.x() > was + 1.5, "off their feet: " + (p.x() - was));
    }

    @Test
    void fromWhereTheyStandTheyScrapeAtTheGroundFirst() {
        grows(Kind.RAM_BROW);
        press();
        double x = player.x;
        run(0.5);
        assertTrue(play.arts.effort.of(Effort.Does.PAWS) > 0.9f);
        assertEquals(x, player.x, 0.05, "with their feet where they were");
        run(0.5);
        assertTrue(player.gifts.rams > 0 || player.x > x + 1, "and then they go");
        assertTrue(play.arts.effort.of(Effort.Does.PAWS) < 1);
        lets();
        run(1);
        assertTrue(player.x > x + 2.5, "a good way: " + (player.x - x));
    }

    @Test
    void aRamBegunInAJumpGoesOnceTheyLand() {
        grows(Kind.RAM_BROW);
        run(0.2);
        input.jump = true;
        run(0.15);
        input.jump = false;
        assertFalse(player.onGround);
        double x = player.x;
        press();
        run(0.1);
        assertTrue(play.arts.effort.of(Effort.Does.PAWS) < 0.01f, "there is nothing to scrape at up there");
        run(1);
        assertTrue(play.arts.effort.of(Effort.Does.PAWS) > 0.5f || player.x > x + 0.5);
        run(1.5);
        lets();
        assertTrue(player.x > x + 2.5, "a good way: " + (player.x - x));
    }

    @Test
    void whatIsTooThickThrowsThemBack() {
        play.grown.puts(Kind.RAM_BROW, 0.6f); // half grown it breaks nothing yet
        run(0.1);
        box(6, -2, 0, 9, 2, 4, VoxelType.STONE);
        press();
        boolean reels = false;
        for (int i = 0; i < 150; i++) {
            run(1 / 60.0);
            reels |= play.arts.effort.since(Effort.Does.STUNNED) >= 0;
        }
        lets();
        assertTrue(reels);
        assertTrue(player.x < bx + 6, "it is still before them");
    }

    @Test
    void grownInTheyGoThroughABlockOfRock() {
        grows(Kind.RAM_BROW);
        box(8, -2, 0, 8, 2, 2, VoxelType.STONE);
        int whole = cubes(8, -2, 0, 8, 2, 2);
        input.forward = 1;
        input.sprint = true;
        run(0.8);
        press();
        run(1.5);
        input.forward = 0;
        input.sprint = false;
        assertTrue(cubes(8, -2, 0, 8, 2, 2) < whole - 64, "there is a hole");
        assertTrue(player.x > bx + 9, "and they are through: " + (player.x - bx));
        assertTrue(whole());
    }

    // ------------------------------------------------------------------ Storm Vein

    @Test
    void fallingChargesThemAndTheNextThingTheyTouchHasIt() {
        grows(Kind.STORM_VEIN, Kind.FLOATER_SACS);
        run(1);
        assertEquals(0, play.grown.charge, 1e-4, "standing about does nothing");
        play.own.shed();
        grows(Kind.STORM_VEIN);
        player.teleport(at[0], Y + 80, at[2]);
        run(1.6);
        float half = play.grown.charge;
        assertTrue(half > 0.05, "" + half);
        run(0.6);
        assertTrue(play.grown.charge > half);
        player.teleport(at[0], Y, at[2]);
        play.own.injuries.clear();
        run(0.3);
        play.grown.charge = 1;
        Person p = partner("person", null);
        stand(p.x(), p.z(), 1);
        List<Sound> heard = ears();
        float was = p.health();
        play.shoves();
        run(1);
        assertTrue(p.health() < was - 0.5, "a shove is enough: " + was + " " + p.health());
        assertTrue(heard.contains(Sound.THUNDER));
        assertEquals(0, play.grown.charge, 1e-4, "all of it");
    }

    @Test
    void waterTakesTheCharge() {
        grows(Kind.STORM_VEIN);
        play.grown.charge = 0.8f;
        box(-1, -1, 0, 1, 1, 1, VoxelType.WATER);
        run(0.5);
        assertEquals(0, play.grown.charge, 1e-4);
    }

    // ------------------------------------------------------------------ Feelers

    @Test
    void feelersBendToWhoeverIsNearThroughRock() {
        grows(Kind.FEELERS);
        Person p = partner("person", null);
        stand(p.x(), p.z(), 6);
        box((int) Math.floor(player.x) - bx + 2, -4, 0, (int) Math.floor(player.x) - bx + 2, 4, 4, VoxelType.STONE);
        run(2);
        float[] f = play.grown.doing(0, 0, 0, 1).feels;
        assertTrue(f[0] > 0.4 && Math.abs(f[2]) < 0.3, f[0] + ", " + f[1] + ", " + f[2]);
    }

    // ------------------------------------------------------------------ Moult

    @Test
    void theSkinStaysAndTakesTheirScratchesWithIt() {
        grows(Kind.MOULT);
        play.own.injuries.harm(Part.LEFT_ARM, 1);
        play.own.injuries.harm(Part.RIGHT_LEG, 2);
        press();
        lets();
        Skin s = play.grown.left();
        assertNotNull(s);
        assertTrue(s.stands() && s.there());
        assertTrue(play.hidden(), "nothing knows them");
        assertEquals(State.FINE, play.own.injuries.of(Part.LEFT_ARM), "a wound of the skin");
        assertEquals(State.BROKEN, play.own.injuries.of(Part.RIGHT_LEG), "a bone is a bone");
        run(1);
        press();
        lets();
        assertEquals(s, play.grown.left(), "a new one takes a while");
        assertTrue(s.stands());
        run(8);
        assertFalse(play.hidden());
        run(50);
        assertFalse(s.stands(), "at last it falls in on itself");
    }

    @Test
    void whoeverIsAfterThemGoesForTheSkin() {
        grows(Kind.MOULT);
        Person p = partner("fight", Kind.SWORD);
        press();
        lets();
        Skin s = play.grown.left();
        player.teleport(at[0] - 12, Y, at[2] - 6);
        assertTrue(until(12, () -> !s.stands()), "they tear it: " + Math.hypot(p.x() - s.x(), p.z() - s.z()));
        assertTrue(whole());
    }

    // ------------------------------------------------------------------ Mantis Arms, Sting, Heartwood

    @Test
    void anEmptyHandStrikesWithTheBlade() {
        grows(Kind.MANTIS_ARMS);
        Person p = partner("person", null);
        stand(p.x(), p.z(), 1.7);
        player.pitch = -10;
        float was = p.health();
        play.blade.act(new float[]{1, 0}, false);
        assertEquals(Weapon.MANTIS, play.blade.swing().with());
        run(0.15);
        var d = play.grown.doing(0, 0, 0, 1);
        assertTrue(d.blades[0] > 0.9 && d.blades[1] > 0.9, "they are out");
        run(0.6);
        assertTrue(p.health() < was - 0.2, was + " " + p.health());
        run(4);
        assertEquals(0, play.grown.doing(0, 0, 0, 1).blades[0], 1e-4, "and fold in again");
    }

    @Test
    void aFistOfWoodHitsLikeAStaff() {
        grows(Kind.HEARTWOOD);
        play.blade.act(new float[]{1, 0}, false);
        assertEquals(Weapon.WOODEN_FIST, play.blade.swing().with());
    }

    @Test
    void theTailStrikesByItselfAtWhoeverMeansThemHarmAndNobodyElse() {
        grows(Kind.STING);
        Person p = partner("person", null);
        stand(p.x(), p.z(), 1.5);
        player.yaw = 180; // they have their back to them
        float was = p.health();
        run(3);
        assertEquals(was, p.health(), 1e-4, "that one does nothing");
        play.spar("none", false);
        Person q = partner("fight", Kind.SWORD);
        float before = q.health();
        assertTrue(until(12, () -> {
            player.yaw = (float) Math.toDegrees(Math.atan2(q.z() - player.z, q.x() - player.x)) + 180;
            return q.health() < before;
        }), "it goes for a swordsman");
    }

    @Test
    void theTailStrikesNothingFartherThanItReachesIfTheyAreGoneMeanwhile() {
        grows(Kind.STING);
        Person q = partner("fight", Kind.SWORD);
        assertTrue(until(12, () -> {
            player.yaw = (float) Math.toDegrees(Math.atan2(q.z() - player.z, q.x() - player.x)) + 180;
            return play.grown.doing(0, 0, 0, 1).sting >= 0;
        }), "it goes for a swordsman");
        player.teleport(player.x + 40, player.y, player.z); // as far from each other as if they had gone home
        while (play.grown.doing(0, 0, 0, 1).sting >= 0) {
            float[] to = play.grown.doing(0, 0, 0, 1).stung;
            assertTrue(Math.hypot(Math.hypot(to[0], to[1]), to[2]) < 4, "it doesn't stretch after them");
            run(1 / 60.0);
        }
    }

    // ------------------------------------------------------------------ the key

    @Test
    void theKeyDoesWhatTheyChoseAndWhatIsThereToDoComesFirst() {
        grows(Kind.BOULDER, Kind.BELL_THROAT, Kind.SPINNERET, Kind.RAM_BROW);
        assertEquals(Kind.SPINNERET, play.grown.which(player.x, player.y + 1.6, player.z, 1, 0, 0), "the first of them");
        assertFalse(play.grown.wheel(1), "the wheel is the camera's");
        press();
        assertTrue(play.grown.wheel(1), "while the key is down it goes through them");
        lets();
        assertEquals(Kind.BOULDER, play.own.gift);
        assertFalse(player.gifts.stone, "choosing isn't doing");
        press();
        assertTrue(player.gifts.stone);
        assertTrue(play.grown.wheel(1));
        assertFalse(player.gifts.stone, "and choosing ends it");
        assertEquals(Kind.BELL_THROAT, play.own.gift);
        lets();
        input.forward = 1;
        input.sprint = true;
        run(0.8);
        assertEquals(Kind.RAM_BROW, play.grown.which(player.x, player.y + 1.6, player.z, 1, 0, 0), "running, it is the head");
        input.forward = 0;
        input.sprint = false;
        run(0.5);
        assertEquals(Kind.BELL_THROAT, play.grown.which(player.x, player.y + 1.6, player.z, 1, 0, 0));
    }

    // ------------------------------------------------------------------ the two pairs that do something

    @Test
    void theLittleOneHoldsOneThingAndTheLodgerKeepsTheWindOut() {
        grows(Kind.PASSENGER);
        assertFalse(play.grown.driver());
        grows(Kind.SPARE_HANDS);
        assertTrue(play.grown.driver());
        play.own.little = new Item(Kind.LAMP);
        run(0.1);
        assertTrue(play.glow.has(Kind.LAMP));
        assertEquals(play.own.little, play.grown.doing(0, 0, 0, 1).little);
        play.own.shed();
        run(1);
        assertNull(play.own.little, "nobody is there to hold it");
        assertTrue(play.own.bag.items().stream().anyMatch(i -> i.kind() == Kind.LAMP), "it is in the bag");
        grows(Kind.HOLLOW_CHEST);
        assertFalse(play.grown.lodger());
        List<Sound> heard = ears();
        air.setTime(0); // as the breath sets in
        run(90);
        assertTrue(heard.contains(Sound.FOLLOWER_CALL), "the breath whistles through it");
        grows(Kind.PASSENGER);
        assertTrue(play.grown.lodger());
        heard.clear();
        air.setTime(0); // as the breath sets in
        run(90);
        assertFalse(heard.contains(Sound.FOLLOWER_CALL), "somebody lives there");
    }

    @Test
    void rainWashesTheirScentAway() {
        play.meets(new Pit(SEED, new Noises()));
        grows(Kind.SMALL_WEATHER);
        assertTrue(play.prey.leavesTrail());
        press();
        lets();
        run(0.2);
        assertTrue(play.mist.on);
        assertTrue(play.prey.leavesTrail(), "a mist wets nobody");
        press();
        run(1);
        assertTrue(play.grown.rains(), "held, it rains");
        assertFalse(play.prey.leavesTrail());
        lets();
        run(0.2);
        assertFalse(play.grown.rains(), "and not a moment longer");
        assertTrue(play.mist.on, "the mist is as it was");
    }
}
