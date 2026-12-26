package com.example.abyss.play;

import com.example.abyss.delve.Who.Temper;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Person;
import com.example.abyss.mob.Pit;
import com.example.abyss.sound.Noises;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the other delvers are like, and that they get after somebody over whatever is between. */
class TemperTest extends Floor {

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

    private Other with(Temper t, int rank, double ahead, Kind... has) {
        assertTrue(play.others.asks(t, rank, player.x + ahead, Y, player.z));
        Other o = play.others.near.getFirst();
        if (has.length > 0) {
            List<Item> hooks = o.self.person().hooks();
            hooks.clear();
            for (Kind k : has) {
                hooks.add(new Item(k));
            }
        }
        return o;
    }

    private boolean does(Other o, String what, double most) {
        return until(most, () -> o.state().contains(": " + what));
    }

    private void looksAt(Person p) {
        player.yaw = (float) Math.toDegrees(Math.atan2(p.z() - player.z, p.x() - player.x));
    }

    private void picks(String part) {
        Town.Choice found = town.talk.choices.stream().filter(c -> c.label().contains(part)).findFirst().orElse(null);
        assertTrue(found != null, () -> part + " isn't there: " + town.talk.choices.stream().map(Town.Choice::label).toList());
        found.act().run();
    }

    private void talks(Other o) {
        player.teleport(o.self.person().x() - 1.8, o.self.person().y(), o.self.person().z());
        looksAt(o.self.person());
        run(0.1);
        town.meet(o.self.person());
        assertTrue(town.talk != null, o::state);
    }

    @Test
    void whoIsWaryWarmsToEmptyHandsAndPatience() {
        Other o = with(Temper.WARY, 2, 13);
        assertFalse(o.lamp());
        assertTrue(until(20, () -> {
            if (o.away() > 15) { // they have strolled out of earshot, as anybody may
                player.teleport(o.self.person().x() - 13, Y, o.self.person().z());
            }
            return o.state().contains(": MEASURES");
        }), o::state);
        assertTrue(does(o, "WAITS", 12), o::state);
        assertTrue(o.past.trusts);
        assertTrue(o.lamp());
    }

    @Test
    void whoIsWaryGoesFromWhoeverComesOnWithSteelInHand() {
        Other o = with(Temper.WARY, 1, 13);
        play.own.hand = new Item(Kind.SWORD);
        assertTrue(does(o, "MEASURES", 20), o::state);
        run(1);
        player.teleport(o.self.person().x() - 4, Y, o.self.person().z());
        assertTrue(does(o, "LEAVES", 4), o::state);
        run(10);
        assertTrue(o.away() > 14, o::state);
    }

    @Test
    void whoIsHurtIsHelpedAndIsGoodForSomething() {
        Other o = with(Temper.NEEDY, 1, 9);
        assertTrue(o.self.person().health() < 0.7f);
        assertTrue(does(o, "WAITS", 25), o::state);
        play.own.bag.put(new Item(Kind.DRESSING));
        player.teleport(o.self.person().x() - 1.8, Y, o.self.person().z());
        looksAt(o.self.person());
        run(0.2);
        talks(o);
        picks("Hold still");
        assertTrue(o.past.helped);
        assertTrue(o.self.person().health() > 0.9f);
        assertTrue(play.others.liked() > 1);
        assertFalse(play.own.all().stream().anyMatch(i -> i.kind() == Kind.DRESSING));
    }

    @Test
    void whoIsFalseWaitsForABack() {
        Other o = with(Temper.FALSE, 2, 8);
        assertEquals(3, o.self.person().hooks().stream().filter(i -> i.kind() == Kind.LAMP).count());
        assertTrue(does(o, "WAITS", 25), o::state);
        for (int i = 0; i < 12; i++) {
            looksAt(o.self.person());
            run(1);
        }
        assertFalse(o.bad(), "not while somebody looks");
        player.teleport(o.self.person().x() - 3, Y, o.self.person().z());
        player.yaw = 180;
        assertTrue(until(8, o::bad), o::state);
        assertTrue(until(12, () -> o.self.fights() || play.down()), o::state);
    }

    @Test
    void whoGoesAlongHangsARopeWhereThereIsNoWay() {
        box(-12, -8, 0, 6, 8, 8, VoxelType.STONE);
        player.teleport(at[0], Y + 9, at[2]);
        run(0.1);
        assertTrue(play.others.asks(Temper.FRIEND, 3, player.x + 3, Y + 9, player.z));
        Other o = play.others.near.getFirst();
        o.self.person().hooks().clear();
        o.self.person().hooks().addAll(List.of(new Item(Kind.LAMP), new Item(Kind.SPEAR), new Item(Kind.ENDLESS_ROPE)));
        assertTrue(does(o, "WAITS", 20), o::state);
        talks(o);
        picks("Come with me");
        assertTrue(does(o, "ALONG", 1), o::state);
        player.teleport(at[0] + 14, Y, at[2]);
        boolean[] hung = {false};
        assertTrue(until(60, () -> {
            hung[0] |= play.devices.stream().anyMatch(d -> d.kind() == Kind.ENDLESS_ROPE);
            return o.away() < 7 && o.self.person().y() < Y + 1;
        }), o::state);
        assertTrue(hung[0], "they came down without");
        assertTrue(o.self.person().health() > 0.9f);
        run(8);
        assertTrue(o.craft.has(Kind.ENDLESS_ROPE), "they left it there");
    }

    @Test
    void aRobberComesAfterWhoeverGetsOffDownACliff() {
        box(-12, -8, 0, 6, 8, 8, VoxelType.STONE);
        player.teleport(at[0], Y + 9, at[2]);
        run(0.1);
        assertTrue(play.others.asks(Temper.ROBBER, 3, player.x - 4, Y + 9, player.z));
        Other o = play.others.near.getFirst();
        o.self.person().hooks().clear();
        o.self.person().hooks().addAll(List.of(new Item(Kind.LAMP), new Item(Kind.SPEAR), new Item(Kind.UMBRELLA)));
        o.struck(town, false);
        run(0.3);
        player.teleport(at[0] + 16, Y, at[2]);
        assertTrue(until(30, () -> o.self.person().y() < Y + 1 && (o.self.fights() || play.own.injuries.any())), o::state);
        assertTrue(o.self.person().health() > 0.7f);
    }

    @Test
    void whoDiesLiesThereWithWhatTheyHad() {
        Other o = with(Temper.ROBBER, 2, 6, Kind.LAMP, Kind.SPEAR, Kind.DRESSING);
        Person p = o.self.person();
        assertTrue(until(5, () -> {
            folk.strike(town, p, 40, 1, 0);
            return p.dead();
        }));
        run(1);
        assertTrue(o.past.dead);
        o.leaves();
        int hooks = o.past.hooks.size();
        play.others.natural();
        Other again = new Other(play, o.who, o.past, com.example.abyss.life.Stranger.make(o.who.dice(), 2, g -> List.of()), o.past.at);
        run(1);
        assertTrue(again.self.person().dead());
        assertEquals(hooks, again.self.person().hooks().size());
        assertTrue(hooks >= 1);
        assertEquals(o.past.at[0], again.self.person().x(), 0.6);
        folk.goes(again.self);
    }

    @Test
    void wordGetsAboutOfWhoeverStrikesTheFriendly() {
        Other o = with(Temper.FRIEND, 1, 8);
        assertTrue(does(o, "WAITS", 25), o::state);
        o.struck(town, false);
        assertEquals(0, play.others.liked());
        play.others.natural(); // they got away
        assertTrue(play.others.liked() < -3);
        play.others.speaks(-3);
        Other next = with(Temper.FRIEND, 1, 12);
        assertTrue(until(25, () -> {
            if (next.away() > 14) {
                player.teleport(next.self.person().x() - 12, Y, next.self.person().z());
            }
            return next.state().contains(": LEAVES");
        }), next::state);
    }

    @Test
    void whoeverIsKnockedOutBelowWakesWhereTheyFell() {
        Other o = with(Temper.ROBBER, 2, 3, Kind.LAMP, Kind.SPEAR);
        play.own.bag.put(new Item(Kind.DRESSING));
        o.struck(town, false);
        double x = player.x;
        double z = player.z;
        for (int i = 0; i < 40 && !town.knockedOut(); i++) {
            town.hurt(new com.example.abyss.life.Hit(Kind.SPEAR, com.example.abyss.life.Cut.Way.BLUNT, false, 60, com.example.abyss.item.Injuries.Part.BODY, x + 1, z, o.self.person()));
        }
        assertTrue(town.knockedOut());
        assertTrue(until(12, () -> !play.down()), o::state);
        assertTrue(Math.hypot(player.x - x, player.z - z) < 6, "they woke somewhere else: " + player.x + " " + player.z);
        assertEquals(0, play.own.bag.count(Kind.DRESSING), "nobody took the bag: " + o.state());
        assertTrue(until(6, () -> o.state().contains(": LEAVES") || !play.others.near.contains(o)), o::state);
    }

    // ------------------------------------------------------------------ whoever has seen somebody first

    @Test
    void aRobberGetsBehindSomethingAndLooksOutFromThere() {
        box(11, 3, 0, 11, 7, 3, VoxelType.STONE); // beside them, and nothing between
        player.yaw = 180;
        Other o = with(Temper.ROBBER, 2, 13, Kind.LAMP, Kind.SPEAR);
        assertTrue(does(o, "HIDES", 20), o::state);
        assertTrue(until(12, () -> o.scout.behind()), o::state);
        run(0.4);
        Person p = o.self.person();
        assertFalse(folk.sees(p.x(), p.y() + 1, p.z(), player.x, player.y + 1.5, player.z), "they can be seen: " + o.state());
        assertTrue(until(8, () -> o.scout.out() && folk.sees(p.x(), p.y() + 1.5, p.z(), player.x, player.y + 1.5, player.z)), () -> "they never look: " + o.state() + " " + o.scout + ", player " + player.x + " " + player.z);
        assertTrue(until(40, () -> !o.state().contains("HIDES")), "they never make up their mind: " + o.state());
    }

    @Test
    void whoeverLooksTooStrongIsLeftAloneAndKeptInMind() {
        for (int i = 0; i < 12; i++) {
            play.own.hooks.add(new Item(Kind.DOWNSTROKE));
        }
        play.own.hand = new Item(Kind.SWORD);
        player.yaw = 180;
        Other o = with(Temper.ROBBER, 1, 16, Kind.LAMP, Kind.KNIFE);
        assertTrue(does(o, "LEAVES", 60), o::state);
        assertTrue(o.past.shied > 0);
        assertFalse(o.past.met, "not a word was said");
        assertTrue(until(20, () -> o.away() > 24), o::state);
    }

    @Test
    void someStrikeWithoutAWord() {
        player.yaw = 180;
        Other o = with(Temper.ROBBER, 2, 16, Kind.LAMP, Kind.SPEAR);
        o.scout.will = Scout.Mind.STRIKES;
        assertTrue(until(60, () -> {
            assertFalse(o.state().contains("DEMANDS"), "they asked");
            return o.self.fights();
        }), o::state);
        assertTrue(folk.said().stream().noneMatch(s -> s.who() == o.self.person()), "they said something");
        assertTrue(until(12, () -> play.own.injuries.any() || play.down()), o::state);
    }

    @Test
    void notAllOfThemGoAboutItTheSameWay() {
        play.own.hand = new Item(Kind.SWORD);
        java.util.Set<Scout.Mind> all = java.util.EnumSet.noneOf(Scout.Mind.class);
        for (int i = 0; i < 24; i++) {
            assertTrue(play.others.asks(Temper.ROBBER, 1, i, player.x + 20, Y, player.z, false));
            all.add(play.others.near.getFirst().scout.judges());
        }
        assertTrue(all.contains(Scout.Mind.ASKS) && all.contains(Scout.Mind.STRIKES), "only " + all);
    }

    @Test
    void whoeverSeesNothingFromWhereTheyAreComesNearer() {
        player.yaw = 180;
        Other o = with(Temper.ROBBER, 2, 24, Kind.LAMP, Kind.SPEAR);
        assertTrue(does(o, "HIDES", 40), o::state);
        box(17, -12, 0, 17, 12, 5, VoxelType.STONE); // and now there is a wall between
        assertTrue(until(35, () -> !o.state().contains("HIDES")), () -> "they sit there: " + o.state() + " " + o.scout);
    }
}
