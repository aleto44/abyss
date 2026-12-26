package com.example.abyss.play;

import com.example.abyss.delve.Who.Temper;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Person;
import com.example.abyss.mob.Pit;
import com.example.abyss.sound.Noises;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Other delvers in a fight: with what they have found, with what lives below, and with each other. */
class CraftTest extends Floor {

    @BeforeEach
    void wild() {
        play.meets(new Pit(42, new Noises()));
        play.prey.pit.empty();
    }

    private Other other(int nr) {
        return play.others.near.get(nr);
    }

    /** One stands so far ahead with just these on their hooks. */
    private Other with(Temper t, int rank, double ahead, Kind... has) {
        assertTrue(play.others.asks(t, rank, player.x + ahead, Y, player.z));
        Other o = other(0);
        List<Item> hooks = o.self.person().hooks();
        hooks.clear();
        for (Kind k : has) {
            hooks.add(k == Kind.HOUND_KNIVES ? new Item(k, 3, "") : new Item(k));
        }
        return o;
    }

    @AfterEach
    void alone() {
        play.others.natural();
        if (play.prey != null) {
            play.prey.pit.natural();
        }
    }

    @ParameterizedTest
    @EnumSource(value = Kind.class, names = {"CRESCENT", "GIVE_AND_TAKE", "BACKBONE", "SMALL_MOON", "STANDING_CUT", "FAR_FIST", "HOUND_KNIVES", "DOWNSTROKE", "SPEAR"})
    void whatTheyHaveFoundIsUsedOnWhoeverTheyFight(Kind k) {
        Other o = with(Temper.ROBBER, 3, 9, Kind.LAMP, k);
        o.struck(town, false);
        assertTrue(o.self.fights());
        Set<String> seen = new HashSet<>();
        boolean hurt = until(25, () -> {
            play.arts.art.all().forEach(g -> seen.add(g.getClass().getSimpleName()));
            return play.own.injuries.any() || play.down();
        });
        assertTrue(hurt, () -> k + " did nothing: " + play.others.state());
        String as = switch (k) {
            case CRESCENT -> "Crescent";
            case GIVE_AND_TAKE -> "Line";
            case BACKBONE -> "Whip";
            case SMALL_MOON -> "Moon";
            case STANDING_CUT -> "HangingCut";
            case FAR_FIST -> "FarBlow";
            case HOUND_KNIVES -> "Knives";
            default -> null;
        };
        assertTrue(as == null || seen.contains(as), () -> k + " was not used, only " + seen);
    }

    @Test
    void theWindIsLetOutAtWhoeverStandsBeforeADrop() {
        box(-9, -3, -8, -2, 3, -1, com.example.abyss.world.voxel.VoxelType.AIR); // right behind them
        Other o = with(Temper.ROBBER, 3, 4, Kind.LAMP, Kind.SWORD, Kind.BOTTLE_OF_BREATH);
        o.struck(town, false);
        assertTrue(until(20, () -> player.y < Y - 1.5 || play.down()), () -> "still there: " + play.others.state());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CAT", "FOLLOWER", "OXEN", "GOATS"})
    void theyAndWhatLivesThereMindEachOther(String kind) {
        Other o = with(Temper.FRIEND, 3, 30, Kind.LAMP, Kind.BACKBONE, Kind.BONE_OF_CONTENTION);
        Person p = o.self.person();
        int n = play.prey.pit.put(kind, p.x() + 7, Y, p.z(), Math.PI, 77);
        assertTrue(n > 0);
        Set<String> did = new HashSet<>();
        for (int i = 0; i < 400; i++) {
            run(0.1);
            did.add(o.state().replaceAll(".*: ([A-Z]+[a-z ]*) at.*", "$1"));
        }
        if (kind.equals("CAT")) {
            assertTrue(did.stream().anyMatch(d -> d.contains("fighting")), () -> "it was let be: " + did);
        }
        if (kind.equals("GOATS")) {
            assertFalse(did.stream().anyMatch(d -> d.contains("fighting")), "nobody goes for goats");
        }
    }

    @Test
    void aFriendStandsByWhoeverIsRobbed() {
        Other friend = with(Temper.FRIEND, 3, 5, Kind.LAMP, Kind.SWORD);
        friend.past.met = true;
        assertTrue(play.others.asks(Temper.ROBBER, 2, 1, player.x - 8, Y, player.z, true));
        Other robber = other(1);
        robber.struck(town, false);
        assertTrue(until(6, () -> friend.self.fights()), () -> "they look on: " + play.others.state());
        float was = robber.self.person().health();
        assertTrue(until(20, () -> robber.self.person().health() < was || robber.self.person().dead()), () -> "nobody was hit: " + play.others.state());
    }

    @ParameterizedTest
    @EnumSource(value = Kind.class, names = {"SMALL_MOON", "CRESCENT", "BACKBONE", "FAR_FIST"})
    void aLedgeBetweenDoesntStopThem(Kind k) {
        box(-3, -6, 0, 3, 6, 0, com.example.abyss.world.voxel.VoxelType.STONE); // the player stands a block higher
        player.teleport(player.x, Y + 1, player.z);
        Other o = with(Temper.ROBBER, 3, 9, Kind.LAMP, k);
        o.struck(town, false);
        double x = 0;
        double z = 0;
        double still = 0;
        double most = 0;
        for (int i = 0; i < 90; i++) {
            run(0.25);
            play.own.injuries.heal(9);
            Person p = o.self.person();
            still = Math.hypot(p.x() - x, p.z() - z) < 0.02 && o.self.fights() ? still + 0.25 : 0;
            most = Math.max(most, still);
            x = p.x();
            z = p.z();
        }
        assertTrue(most < 4, k + " stood still for " + most);
    }

    @ParameterizedTest
    @EnumSource(value = Kind.class, names = {"STORM_VEIN", "RAM_BROW", "STING"})
    void whatHasGrownIntoThemIsUsed(Kind k) {
        Other o = null;
        for (int dice = 0; dice < 400 && o == null; dice++) {
            assertTrue(play.others.asks(Temper.ROBBER, 4, dice, player.x + 8, Y, player.z, false));
            o = other(0).self.grown(k) > 0.3f ? other(0) : null;
        }
        assertTrue(o != null, "nobody has one");
        Other them = o;
        them.self.person().hooks().clear();
        them.self.person().hooks().addAll(List.of(new Item(Kind.LAMP), new Item(Kind.KNIFE)));
        them.struck(town, false);
        int[] ticks = {0};
        assertTrue(until(60, () -> {
            play.own.injuries.heal(9);
            if (play.down()) {
                return true;
            }
            if (k == Kind.STING && them.away() < 4 || ticks[0]++ % 120 == 119) { // now behind them, and now further off
                double yaw = them.self.person().yaw() + (k == Kind.STING ? Math.PI : 0);
                double far = k == Kind.STING ? 1.3 : k == Kind.RAM_BROW ? 6.5 : 1.8;
                player.teleport(them.self.person().x() + Math.cos(yaw) * far, Y, them.self.person().z() + Math.sin(yaw) * far);
            }
            return them.craft.used.contains(k);
        }), () -> them.state() + " " + them.craft);
        assertTrue(them.craft.used.contains(k), () -> "they were down before: " + them.craft.used);
    }

    /** What bites there can't be got at, and nobody stays for it. */
    @Test
    void whoeverIsBittenOutOfTheWaterGetsAway() {
        Other o = with(Temper.FRIEND, 3, 5, Kind.LAMP, Kind.KNIFE);
        o.past.met = true;
        o.goesAlong();
        Person p = o.self.person();
        int x = (int) Math.floor(p.x() - player.x);
        box(x - 7, -5, -7, x + 7, -1, 7, com.example.abyss.world.voxel.VoxelType.WATER);
        player.teleport(player.x - 14, Y, player.z);
        run(0.5);
        double was = p.x();
        double wasZ = p.z();
        for (int i = 0; i < 3; i++) {
            o.struck(null, false);
        }
        assertTrue(until(20, () -> !o.wet() && Math.hypot(p.x() - was, p.z() - wasZ) > 10 && o.state().contains("WAITS")), () -> "still there: " + o.state());
    }

    /** They stack: whoever has a sword and all of those besides is worse than with the sword alone, but nobody is down before they know it. */
    @Test
    void aStackOfKnivesLeavesTimeToDoSomething() {
        Other o = with(Temper.ROBBER, 4, 7, Kind.LAMP, Kind.SWORD);
        o.self.person().hooks().add(new Item(Kind.HOUND_KNIVES, 6, ""));
        o.struck(town, false);
        assertTrue(until(10, () -> play.own.injuries.any()), () -> "nothing came: " + o.state());
        run(1);
        assertFalse(play.down(), "a second after the first of them they are down");
    }

    /** What breaks the ground in the player's hands breaks it in theirs. */
    @ParameterizedTest
    @EnumSource(value = Kind.class, names = {"SMALL_MOON", "DOWNSTROKE", "THIN_EDGE"})
    void whatTheyFightWithBreaksTheGround(Kind k) {
        if (k == Kind.THIN_EDGE) {
            box(0, 1, 0, 1, 1, 2, com.example.abyss.world.voxel.VoxelType.STONE); // rock to both sides of the player, for it to go through
            box(0, -1, 0, 1, -1, 2, com.example.abyss.world.voxel.VoxelType.STONE);
        }
        int were = cubes(-20, -20, -4, 20, 20, 3);
        Other o = with(Temper.ROBBER, 3, 7, Kind.LAMP, k);
        o.struck(town, false);
        boolean broke = until(30, () -> {
            play.own.injuries.heal(9);
            return cubes(-20, -20, -4, 20, 20, 3) < were;
        });
        assertTrue(broke, () -> "all of it is whole: " + o.state() + " " + o.craft);
    }

    /** Whoever steps aside from an old brow has a hole in the wall that was behind them. */
    @Test
    void anOldBrowGoesThroughTheWallBehindWhoeverStepsAside() {
        Other o = null;
        for (int dice = 0; dice < 900 && o == null; dice++) {
            assertTrue(play.others.asks(Temper.ROBBER, 4, dice, player.x + 7, Y, player.z, false));
            o = other(0).self.grown(Kind.RAM_BROW) > 0.82f ? other(0) : null;
        }
        assertTrue(o != null, "nobody has one that old");
        Other them = o;
        them.self.person().hooks().clear();
        them.self.person().hooks().addAll(List.of(new Item(Kind.LAMP), new Item(Kind.KNIFE)));
        box(-2, -6, 0, -2, 6, 3, com.example.abyss.world.voxel.VoxelType.STONE);
        int were = cubes(-2, -6, 0, -2, 6, 3);
        double x = player.x;
        double z = player.z;
        them.struck(town, false);
        assertTrue(until(60, () -> {
            play.own.injuries.heal(9);
            player.teleport(x, Y, them.craft.ramming() ? z + 5 : z);
            return cubes(-2, -6, 0, -2, 6, 3) < were || play.down();
        }));
        assertFalse(play.down());
    }

    /** They leave the ground with a Downstroke, come down on whoever stayed there, and dig deeper than from where they stand. */
    @Test
    void theyLeapWithADownstroke() {
        Other o = with(Temper.ROBBER, 3, 5, Kind.LAMP, Kind.DOWNSTROKE);
        int were = cubes(-20, -20, -4, 20, 20, -1);
        o.struck(town, false);
        double[] high = {0};
        assertTrue(until(12, () -> {
            high[0] = Math.max(high[0], o.self.person().y() - Y);
            return high[0] > 1 && o.self.person().y() < Y + 0.1 && cubes(-20, -20, -4, 20, 20, -1) < were - 60;
        }), () -> "as high as " + high[0] + ", " + (were - cubes(-20, -20, -4, 20, 20, -1)) + " gone: " + o.state() + " " + o.craft);
        assertTrue(play.own.injuries.any() || play.down(), "it came down on whoever stood there");
        run(2);
        assertFalse(o.self.person().dead(), "and they are none the worse for it");
        assertTrue(o.self.person().y() > Y - 4, "and on the ground: " + o.state());
    }

    /** A blade is out of its sheath in a fight, and a moon that circles isn't on its haft as well. */
    @Test
    void whatTheyHoldLooksAsItIsUsed() {
        assertEquals(1, with(Temper.ROBBER, 3, 5, Kind.LAMP, Kind.THIN_EDGE).seen(Kind.THIN_EDGE).marks());
        Other o = with(Temper.ROBBER, 3, 9, Kind.LAMP, Kind.SMALL_MOON);
        assertEquals(0, o.seen(Kind.SMALL_MOON).marks(), "it hangs on its haft");
        o.struck(town, false);
        assertTrue(until(5, () -> o.seen(Kind.SMALL_MOON).marks() == 1), "it is off its haft");
    }

    /** A Thin Edge takes off what it goes through, from the player as from anybody. */
    @Test
    void aThinEdgeTakesALimbOffThePlayer() {
        Other o = with(Temper.ROBBER, 3, 4, Kind.LAMP, Kind.THIN_EDGE);
        o.struck(town, false);
        var limbs = java.util.Arrays.stream(com.example.abyss.item.Injuries.Part.values()).filter(p -> !p.vital()).toList();
        assertTrue(until(20, () -> {
            play.own.injuries.heal(com.example.abyss.item.Injuries.Part.BODY, 9);
            play.own.injuries.heal(com.example.abyss.item.Injuries.Part.HEAD, 9);
            return limbs.stream().anyMatch(play.own.injuries::gone);
        }), () -> "they are whole: " + o.state());
    }
}
