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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How quick other delvers are on their feet; and that whatever one of them had is there for whoever goes through it. */
class SpryTest extends Floor {

    @BeforeEach
    void wild() {
        play.meets(new Pit(42, new Noises()));
        play.prey.pit.empty();
    }

    @AfterEach
    void alone() {
        play.others.natural();
        play.prey.pit.natural();
    }

    private Other with(Temper t, int rank, int dice, double ahead, Kind... has) {
        assertTrue(play.others.asks(t, rank, dice, player.x + ahead, Y, player.z, false));
        Other o = play.others.near.get(0);
        if (has.length > 0) {
            o.self.person().hooks().clear();
            for (Kind k : has) {
                o.self.person().hooks().add(k == Kind.HOUND_KNIVES ? new Item(k, 3, "") : new Item(k));
            }
        }
        return o;
    }

    /** One with that grown into them, or with none of what helps getting about if it is null. */
    private Other grown(Temper t, int rank, double ahead, Kind k) {
        for (int dice = 0; dice < 600; dice++) {
            Other o = with(t, rank, dice, ahead);
            if (k == null ? !o.spry.gifted() && !o.legs.flies() : o.self.grown(k) > 0.3f) {
                o.self.person().hooks().clear();
                o.self.person().hooks().addAll(List.of(new Item(Kind.LAMP), new Item(Kind.SPEAR)));
                return o;
            }
        }
        throw new AssertionError("nobody has " + k);
    }

    private void kills(Other o) {
        Person p = o.self.person();
        assertTrue(until(8, () -> {
            folk.strike(town, p, 60, 1, 0);
            return p.dead();
        }));
    }

    /** So many of a kind can be had: off them, out of what they have, or off the ground. */
    private int there(Person p, Kind k) {
        int n = 0;
        for (Item i : p.hooks()) {
            n += i.kind() == k ? i.count() : 0;
        }
        return n + folk.pockets(p).count(k) + play.lying.all().stream().filter(l -> l.item.kind() == k).mapToInt(l -> l.item.count()).sum();
    }

    /** Killed with it in their hand, in the air, or round their head: it is still there. */
    @ParameterizedTest
    @EnumSource(value = Kind.class, names = {"CRESCENT", "GIVE_AND_TAKE", "SMALL_MOON", "HOUND_KNIVES", "BACKBONE", "STANDING_CUT", "FAR_FIST", "THICK_AIR", "DOWNSTROKE", "SWORD"})
    void nothingTheyHadIsLost(Kind k) {
        int many = k == Kind.HOUND_KNIVES ? 3 : 1;
        for (double after : new double[]{0.2, 1.3, 2.1, 3.4}) {
            play.lying.all().stream().toList().forEach(play.lying::take);
            box(-6, -5, -9, 20, -1, 9, com.example.abyss.world.voxel.VoxelType.STONE);
            player.teleport(at[0], Y, at[2]);
            Other o = with(Temper.ROBBER, 3, 0, 8, Kind.LAMP, k);
            Person p = o.self.person();
            int before = there(p, k);
            assertTrue(before >= many);
            o.struck(town, false);
            for (double t = 0; t < after; t += 0.1) {
                run(0.1);
                play.own.injuries.heal(9);
            }
            kills(o);
            run(4);
            assertEquals(before, there(p, k), () -> k + " killed after " + after + ": " + p.hooks() + " and " + play.lying.all().stream().map(l -> l.item.toString()).toList());
        }
    }

    @Test
    void allOfItCanBeTakenAndIsNobodysThen() throws java.io.IOException {
        Other o = null;
        for (int dice = 0; dice < 400 && (o == null || o.self.person().worn(Kind.Part.HEAD) == null || o.self.person().worn(Kind.Part.BODY) == null); dice++) {
            o = with(Temper.ROBBER, 4, dice, 3);
        }
        Person p = o.self.person();
        assertNotNull(p.worn(Kind.Part.BODY));
        kills(o);
        run(1);
        double[] at = {p.x(), p.y(), p.z()};
        play.lay(play.open(Spread.Of.PERSON, "", p));
        int left = 60;
        while (left-- > 0) {
            Item i = play.spread.slots.stream().filter(s -> !s.own() && s.item() != null).map(Spread.Slot::item).findFirst().orElse(null);
            if (i == null) {
                break;
            }
            Item got = town.takes(play.spread, i, i.count());
            assertNotNull(got, () -> i + " can't be had");
            assertFalse(got.stolen(), () -> got + " is said to be stolen");
            play.relay();
        }
        assertTrue(left > 0);
        assertTrue(p.hooks().isEmpty() && folk.pockets(p).isEmpty());
        assertEquals(null, p.worn(Kind.Part.BODY));
        play.close();
        o.leaves();
        assertTrue(o.past.bare != 0);
        play.others.natural();
        Other again = new Other(play, o.who, o.past, com.example.abyss.life.Stranger.make(o.who.dice(), 4, g -> List.of()), at);
        assertEquals(null, again.self.person().worn(Kind.Part.BODY), "it doesn't come back");
        assertEquals(null, again.self.person().worn(Kind.Part.HEAD));
        folk.goes(again.self);
    }

    /** Whoever comes after them as fast as anybody runs doesn't get nearer. */
    @ParameterizedTest
    @ValueSource(strings = {"NOTHING", "SPRING_SHINS", "SPINNERET"})
    void whoeverHasHadEnoughGetsAway(String has) {
        box(6, 0, -5, 7, 9, -3, com.example.abyss.world.voxel.VoxelType.STONE);
        box(16, 0, 2, 18, 14, 5, com.example.abyss.world.voxel.VoxelType.STONE);
        box(28, 0, -4, 30, 14, 0, com.example.abyss.world.voxel.VoxelType.STONE);
        Kind k = has.equals("NOTHING") ? null : Kind.valueOf(has);
        Other o = grown(Temper.ROBBER, k == null ? 2 : 4, 2.2, k);
        Person p = o.self.person();
        o.struck(town, false);
        run(0.5);
        o.self.hurt(0.2f);
        double[] still = {0, 0};
        double[] was = {p.x(), p.z()};
        assertTrue(until(4, () -> o.state().contains("LEAVES")), o::state);
        double began = o.away();
        for (int i = 0; i < 40; i++) {
            // After them, at a run.
            double d = Math.max(0.1, Math.hypot(p.x() - player.x, p.z() - player.z));
            player.teleport(player.x + (p.x() - player.x) / d * Math.min(d, 0.72), Y, player.z + (p.z() - player.z) / d * Math.min(d, 0.72));
            run(0.1);
            still[0] = Math.hypot(p.x() - was[0], p.z() - was[1]) < 0.15 ? still[0] + 0.1 : 0;
            still[1] = Math.max(still[1], still[0]);
            was[0] = p.x();
            was[1] = p.z();
        }
        System.out.println(has + " began " + began + " now " + o.away() + " stood " + still[1] + " did " + o.spry.did);
        assertFalse(p.dead() || p.yields(), o::state);
        assertTrue(o.away() > began + (k == null ? -2 : 1), () -> "caught: " + began + " to " + o.away() + " " + o.spry.did + " " + o.state());
        assertTrue(still[1] < 0.8, "they stood there for " + still[1]);
        assertTrue(k == null || o.spry.did.contains(k == Kind.SPINNERET ? Spry.How.SWING : Spry.How.BOUND), () -> "" + o.spry.did);
    }

    /** Off the ledges in the bark of a trunk one could jump all the way up it. Nobody with nothing but legs does. */
    @Test
    void nobodyRunsUpATree() {
        for (int up = 0; up < 9; up++) {
            box(7 + up / 3, up, -9, 12, up, 9, com.example.abyss.world.voxel.VoxelType.STONE);
        }
        Other o = grown(Temper.ROBBER, 2, 3, null);
        o.struck(town, false);
        run(0.3);
        o.self.hurt(0.2f);
        double was = o.self.person().y();
        double least = was;
        for (int i = 0; i < 300; i++) {
            run(1 / 60.0);
            double y = o.self.person().y();
            least = o.self.free() && !o.spry.on() ? y : Math.min(least, y);
            assertTrue(y < Math.max(was, least) + 1.9, o::state);
        }
    }

    /** They look before they leap: with a hole on every side but one, that is where they go. */
    @Test
    void nobodyRunsIntoAHole() {
        box(-3, -12, -12, 14, -1, -3, com.example.abyss.world.voxel.VoxelType.AIR);
        box(-3, -12, 3, 14, -1, 12, com.example.abyss.world.voxel.VoxelType.AIR);
        for (int dice = 0; dice < 5; dice++) {
            Other o = with(Temper.ROBBER, 1, dice, 3, Kind.LAMP, Kind.SPEAR);
            o.struck(town, false);
            run(0.3);
            o.self.hurt(0.2f);
            for (int i = 0; i < 40; i++) {
                run(0.1);
                assertTrue(o.self.person().y() > Y - 5, o::state);
            }
        }
    }

    @Test
    void theyHopOutOfTheWayOfABlow() {
        Other o = with(Temper.ROBBER, 4, 0, 2, Kind.LAMP, Kind.SPEAR);
        o.struck(town, false);
        player.yaw = 0;
        takes(new Item(Kind.SWORD));
        assertTrue(until(40, () -> {
            play.own.injuries.heal(9);
            o.self.hurt(1);
            double d = Math.max(0.1, o.away());
            Person p = o.self.person();
            player.yaw = (float) Math.toDegrees(Math.atan2(p.z() - player.z, p.x() - player.x));
            if (d > 2.6) {
                player.teleport(p.x() + (player.x - p.x()) / d * 2, Y, p.z() + (player.z - p.z()) / d * 2);
            }
            left(0.02, new float[]{1, 0});
            return o.spry.did.contains(Spry.How.HOP) || play.down();
        }), () -> o.state() + o.spry.did);
        assertTrue(o.spry.did.contains(Spry.How.HOP), "never");
    }
}
